package com.example.ui.wrapped

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Lightweight, zero-dependency ringer-mode-aware harmonic chime synthesizer for HabitGrid Wrapped.
 * Produces soft, glassy sine tones with smooth attack/decay envelopes — never harsh or loud.
 * - Normal / Ring mode + unmuted: plays subtle chime / flourish
 * - Vibrate / Silent mode or muted: completely silent
 */
object WrappedSoundEngine {
    private const val SAMPLE_RATE = 44100

    fun isRingerNormal(context: Context): Boolean {
        val audioManager = context.getSystemService(AudioManager::class.java)
        return (audioManager?.ringerMode ?: AudioManager.RINGER_MODE_NORMAL) == AudioManager.RINGER_MODE_NORMAL
    }

    fun isHapticsAllowed(context: Context, userHapticsEnabled: Boolean): Boolean {
        if (!userHapticsEnabled) return false
        val audioManager = context.getSystemService(AudioManager::class.java)
        val mode = audioManager?.ringerMode ?: AudioManager.RINGER_MODE_NORMAL
        return mode != AudioManager.RINGER_MODE_SILENT
    }

    suspend fun playSlideTick(context: Context, soundPrefEnabled: Boolean, userMuted: Boolean) {
        if (!soundPrefEnabled || userMuted || !isRingerNormal(context)) return
        playNotes(
            notes = listOf(
                ToneNote(freqHz = 523.25, startMs = 0, durationMs = 110, gain = 0.08f)
            )
        )
    }

    suspend fun playRevealChime(context: Context, soundPrefEnabled: Boolean, userMuted: Boolean) {
        if (!soundPrefEnabled || userMuted || !isRingerNormal(context)) return
        playNotes(
            notes = listOf(
                ToneNote(freqHz = 587.33, startMs = 0, durationMs = 190, gain = 0.09f),
                ToneNote(freqHz = 880.00, startMs = 65, durationMs = 240, gain = 0.07f)
            )
        )
    }

    suspend fun playFinaleFlourish(context: Context, soundPrefEnabled: Boolean, userMuted: Boolean) {
        if (!soundPrefEnabled || userMuted || !isRingerNormal(context)) return
        playNotes(
            notes = listOf(
                ToneNote(freqHz = 523.25, startMs = 0, durationMs = 460, gain = 0.065f),
                ToneNote(freqHz = 659.25, startMs = 55, durationMs = 440, gain = 0.06f),
                ToneNote(freqHz = 783.99, startMs = 110, durationMs = 430, gain = 0.06f),
                ToneNote(freqHz = 987.77, startMs = 165, durationMs = 420, gain = 0.05f),
                ToneNote(freqHz = 1174.66, startMs = 220, durationMs = 460, gain = 0.045f)
            )
        )
    }

    private data class ToneNote(
        val freqHz: Double,
        val startMs: Int,
        val durationMs: Int,
        val gain: Float
    )

    private suspend fun playNotes(notes: List<ToneNote>) = withContext(Dispatchers.Default) {
        if (notes.isEmpty()) return@withContext
        runCatching {
            val totalMs = notes.maxOf { it.startMs + it.durationMs } + 40
            val totalSamples = (SAMPLE_RATE * totalMs) / 1000
            val buffer = ShortArray(totalSamples)
            val twoPiOverSr = 2.0 * PI / SAMPLE_RATE

            for (note in notes) {
                val startSample = (SAMPLE_RATE * note.startMs) / 1000
                val lengthSamples = (SAMPLE_RATE * note.durationMs) / 1000
                val attackSamples = (SAMPLE_RATE * 14) / 1000
                for (i in 0 until lengthSamples) {
                    val idx = startSample + i
                    if (idx >= totalSamples) break
                    val t = i.toDouble() / lengthSamples.toDouble()
                    val attack = if (i < attackSamples) i.toDouble() / attackSamples.toDouble() else 1.0
                    val decay = exp(-3.4 * t)
                    val fundamental = sin(twoPiOverSr * note.freqHz * i)
                    val shimmer = sin(twoPiOverSr * note.freqHz * 2.0 * i) * 0.16
                    val sample = (fundamental + shimmer) * attack * decay * note.gain
                    val mixed = buffer[idx] + (sample * Short.MAX_VALUE).toInt()
                    buffer[idx] = mixed.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                }
            }

            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(buffer.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
            try {
                track.write(buffer, 0, buffer.size)
                track.play()
                Thread.sleep(totalMs.toLong() + 30L)
            } finally {
                runCatching { track.stop() }
                runCatching { track.release() }
            }
        }
    }
}
