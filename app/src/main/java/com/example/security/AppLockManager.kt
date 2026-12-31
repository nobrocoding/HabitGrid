package com.example.security

import android.app.KeyguardManager
import android.content.Context
import android.os.Build
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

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

    fun authenticate(
        activity: FragmentActivity,
        title: String,
        subtitle: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        if (!canAuthenticate(activity)) {
            // Never trap the user if device lock was removed in system settings.
            onSuccess()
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
                    val message = errString.toString().ifBlank { "Authentication canceled" }
                    onError(message)
                }

                override fun onAuthenticationFailed() {
                    super.onAuthenticationFailed()
                    onError("Not recognized. Try again.")
                }
            }
        )

        val builder = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bm = BiometricManager.from(activity)
            val allowed = if (bm.canAuthenticate(STRONG_OR_CREDENTIAL) == BiometricManager.BIOMETRIC_SUCCESS) {
                STRONG_OR_CREDENTIAL
            } else {
                WEAK_OR_CREDENTIAL
            }
            builder.setAllowedAuthenticators(allowed)
        } else {
            @Suppress("DEPRECATION")
            builder.setDeviceCredentialAllowed(true)
        }

        runCatching {
            prompt.authenticate(builder.build())
        }.onFailure { err ->
            onError(err.localizedMessage ?: "Unable to launch unlock prompt")
        }
    }
}
