package com.example.security

import android.app.KeyguardManager
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

/**
 * Safely walks the ContextWrapper chain (e.g. inside ModalBottomSheet / Compose dialogs)
 * to locate the hosting FragmentActivity required by BiometricPrompt.
 */
tailrec fun Context.findFragmentActivity(): FragmentActivity? = when (this) {
    is FragmentActivity -> this
    is ContextWrapper -> baseContext?.findFragmentActivity()
    else -> null
}

sealed class AuthAvailability {
    data object Available : AuthAvailability()
    data object NoDeviceLock : AuthAvailability()
    data object HardwareUnavailable : AuthAvailability()
}

/**
 * Wraps Android's native BiometricPrompt with DEVICE_CREDENTIAL fallback.
 * Strictly zero custom password/PIN storage on disk.
 */
object AppLockManager {

    private const val STRONG_OR_CREDENTIAL =
        BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.DEVICE_CREDENTIAL
    private const val WEAK_OR_CREDENTIAL =
        BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL
    private const val DEVICE_CREDENTIAL_ONLY =
        BiometricManager.Authenticators.DEVICE_CREDENTIAL

    fun checkAvailability(context: Context): AuthAvailability {
        val keyguard = context.getSystemService(KeyguardManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bm = BiometricManager.from(context)
            val strong = bm.canAuthenticate(STRONG_OR_CREDENTIAL)
            if (strong == BiometricManager.BIOMETRIC_SUCCESS) return AuthAvailability.Available
            val weak = bm.canAuthenticate(WEAK_OR_CREDENTIAL)
            if (weak == BiometricManager.BIOMETRIC_SUCCESS) return AuthAvailability.Available
            if (keyguard?.isDeviceSecure == true) return AuthAvailability.Available
            return if (
                strong == BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED ||
                weak == BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED
            ) {
                AuthAvailability.NoDeviceLock
            } else {
                AuthAvailability.HardwareUnavailable
            }
        }
        return if (keyguard?.isDeviceSecure == true) {
            AuthAvailability.Available
        } else {
            AuthAvailability.NoDeviceLock
        }
    }

    fun canAuthenticate(context: Context): Boolean =
        checkAvailability(context) is AuthAvailability.Available

    fun canUseDeviceCredential(context: Context): Boolean =
        context.getSystemService(KeyguardManager::class.java)?.isDeviceSecure == true

    fun authenticate(
        activity: FragmentActivity,
        title: String,
        subtitle: String,
        deviceCredentialOnly: Boolean = false,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        if (!canAuthenticate(activity)) {
            onError("Set up a screen lock (PIN, pattern, or fingerprint) in Android Settings first.")
            return
        }

        val executor = ContextCompat.getMainExecutor(activity)
        val prompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    super.onAuthenticationSucceeded(result)
                    onSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    super.onAuthenticationError(errorCode, errString)
                    val message = when (errorCode) {
                        BiometricPrompt.ERROR_USER_CANCELED,
                        BiometricPrompt.ERROR_NEGATIVE_BUTTON -> "Authentication canceled. Tap Try Again or Use Device PIN."
                        BiometricPrompt.ERROR_LOCKOUT -> "Too many attempts. Use Device PIN or try again shortly."
                        BiometricPrompt.ERROR_LOCKOUT_PERMANENT -> "Biometrics locked. Please use your device PIN."
                        BiometricPrompt.ERROR_NO_BIOMETRICS -> "No fingerprint enrolled. Use your device PIN."
                        else -> errString.toString().ifBlank { "Authentication failed. Try again." }
                    }
                    onError(message)
                }

                override fun onAuthenticationFailed() {
                    super.onAuthenticationFailed()
                    onError("Not recognized. Try again or use your device PIN.")
                }
            }
        )

        fun buildPromptInfo(allowedAuthenticators: Int?): BiometricPrompt.PromptInfo {
            val builder = BiometricPrompt.PromptInfo.Builder()
                .setTitle(title)
                .setSubtitle(subtitle)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && allowedAuthenticators != null) {
                builder.setAllowedAuthenticators(allowedAuthenticators)
            } else {
                @Suppress("DEPRECATION")
                builder.setDeviceCredentialAllowed(true)
            }
            return builder.build()
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bm = BiometricManager.from(activity)
            val keyguardSecure = canUseDeviceCredential(activity)
            val candidateChain = buildList {
                if (deviceCredentialOnly) {
                    if (keyguardSecure) add(DEVICE_CREDENTIAL_ONLY)
                    add(WEAK_OR_CREDENTIAL)
                } else {
                    if (bm.canAuthenticate(STRONG_OR_CREDENTIAL) == BiometricManager.BIOMETRIC_SUCCESS) {
                        add(STRONG_OR_CREDENTIAL)
                    }
                    if (bm.canAuthenticate(WEAK_OR_CREDENTIAL) == BiometricManager.BIOMETRIC_SUCCESS) {
                        add(WEAK_OR_CREDENTIAL)
                    }
                    if (keyguardSecure && DEVICE_CREDENTIAL_ONLY !in this) {
                        add(DEVICE_CREDENTIAL_ONLY)
                    }
                }
            }.distinct()

            var launched = false
            var lastError: Throwable? = null
            for (allowed in candidateChain) {
                val result = runCatching { prompt.authenticate(buildPromptInfo(allowed)) }
                if (result.isSuccess) {
                    launched = true
                    break
                } else {
                    lastError = result.exceptionOrNull()
                }
            }
            if (!launched) {
                onError(lastError?.localizedMessage ?: "Unable to launch unlock prompt.")
            }
        } else {
            runCatching {
                prompt.authenticate(buildPromptInfo(allowedAuthenticators = null))
            }.onFailure { err ->
                onError(err.localizedMessage ?: "Unable to launch unlock prompt.")
            }
        }
    }
}

