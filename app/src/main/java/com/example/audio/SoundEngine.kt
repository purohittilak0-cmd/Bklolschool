package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.example.model.GameSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

class SoundEngine {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var settings = GameSettings()
    private var musicJob: Job? = null
    private var lastFootstepAt = 0L
    private var activeTrackCount = 0

    fun updateSettings(newSettings: GameSettings) {
        settings = newSettings
        if (settings.muted || settings.musicVolume <= 0.02f) {
            stopBackgroundLoop()
        }
    }

    fun startBackgroundLoop() {
        if (musicJob?.isActive == true) return
        musicJob = scope.launch {
            val scaleNotes = doubleArrayOf(261.63, 293.66, 329.63, 392.00, 440.00, 523.25)
            var step = 0
            while (isActive) {
                if (!settings.muted && settings.musicVolume > 0.02f) {
                    val freq = scaleNotes[step % scaleNotes.size]
                    playTone(
                        freqHz = freq,
                        durationMs = 260,
                        gain = 0.08f * settings.musicVolume,
                        decay = 5.5f
                    )
                    step = (step + if (step % 3 == 0) 2 else 1) % scaleNotes.size
                }
                delay(900L)
            }
        }
    }

    fun stopBackgroundLoop() {
        musicJob?.cancel()
        musicJob = null
    }

    fun playUiClick() {
        playSfx(freqHz = 660.0, durationMs = 55, baseGain = 0.14f, decay = 18f)
    }

    fun playJump() {
        playSfxSweep(startFreq = 260.0, endFreq = 540.0, durationMs = 120, baseGain = 0.18f)
    }

    fun playLand() {
        playSfxSweep(startFreq = 180.0, endFreq = 85.0, durationMs = 95, baseGain = 0.18f)
    }

    fun playFootstep(running: Boolean) {
        val now = System.currentTimeMillis()
        val interval = if (running) 250L else 420L
        if (now - lastFootstepAt < interval) return
        lastFootstepAt = now
        playSfxSweep(
            startFreq = if (running) 160.0 else 130.0,
            endFreq = 75.0,
            durationMs = 55,
            baseGain = if (running) 0.12f else 0.08f
        )
    }

    fun playDoorToggle() {
        playSfxSweep(startFreq = 210.0, endFreq = 320.0, durationMs = 140, baseGain = 0.16f)
    }

    fun playSchoolBell() {
        if (settings.muted) return
        scope.launch {
            repeat(3) {
                playTone(880.0, 220, 0.22f * settings.sfxVolume, decay = 6f)
                delay(180)
                playTone(1174.66, 280, 0.20f * settings.sfxVolume, decay = 5f)
                delay(240)
            }
        }
    }

    fun playEmoteChime() {
        scope.launch {
            playSfx(523.25, 90, 0.14f, 10f)
            delay(75)
            playSfx(659.25, 130, 0.15f, 9f)
        }
    }

    fun playCricketHit() {
        playSfxSweep(startFreq = 440.0, endFreq = 140.0, durationMs = 110, baseGain = 0.25f)
    }

    fun playBasketballBounce() {
        playSfxSweep(startFreq = 240.0, endFreq = 110.0, durationMs = 115, baseGain = 0.20f)
    }

    fun playScoreSuccess() {
        scope.launch {
            playSfx(587.33, 95, 0.16f, 10f)
            delay(85)
            playSfx(880.0, 180, 0.18f, 7f)
        }
    }

    private fun playSfx(freqHz: Double, durationMs: Int, baseGain: Float, decay: Float) {
        if (settings.muted || settings.sfxVolume <= 0.01f) return
        scope.launch {
            playTone(freqHz, durationMs, baseGain * settings.sfxVolume, decay)
        }
    }

    private fun playSfxSweep(startFreq: Double, endFreq: Double, durationMs: Int, baseGain: Float) {
        if (settings.muted || settings.sfxVolume <= 0.01f) return
        if (activeTrackCount >= 4) return
        scope.launch {
            playSweep(startFreq, endFreq, durationMs, baseGain * settings.sfxVolume)
        }
    }

    private fun playTone(freqHz: Double, durationMs: Int, gain: Float, decay: Float) {
        if (activeTrackCount >= 4) return
        val sampleRate = 22050
        val count = (sampleRate * durationMs) / 1000
        if (count <= 0) return
        val samples = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            val env = exp((-decay * t).toDouble())
            val wave = sin(2.0 * PI * freqHz * t) * env * gain
            samples[i] = (wave.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
        }
        writePcm(samples, sampleRate)
    }

    private fun playSweep(startFreq: Double, endFreq: Double, durationMs: Int, gain: Float) {
        val sampleRate = 22050
        val count = (sampleRate * durationMs) / 1000
        if (count <= 0) return
        val samples = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val progress = i.toDouble() / count
            val freq = startFreq + (endFreq - startFreq) * progress
            val env = (1.0 - progress)
            phase += 2.0 * PI * freq / sampleRate
            val wave = sin(phase) * env * gain
            samples[i] = (wave.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
        }
        writePcm(samples, sampleRate)
    }

    private fun writePcm(samples: ShortArray, sampleRate: Int) {
        activeTrackCount++
        var track: AudioTrack? = null
        try {
            val byteSize = samples.size * 2
            track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(byteSize)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
            track.write(samples, 0, samples.size)
            track.play()
            Thread.sleep((samples.size * 1000L) / sampleRate + 20L)
        } catch (_: Throwable) {
            // Audio fallback: fail silently if audio device unavailable
        } finally {
            runCatching {
                track?.stop()
                track?.release()
            }
            activeTrackCount = (activeTrackCount - 1).coerceAtLeast(0)
        }
    }

    fun release() {
        stopBackgroundLoop()
    }
}
