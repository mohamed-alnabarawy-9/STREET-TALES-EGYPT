package com.example.engine.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.example.data.model.GameSettings
import com.example.data.model.VehicleType
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/**
 * Zero-dependency real-time procedural audio synthesizer using AudioTrack PCM.
 * Generates distinct engine timbres (tuk-tuk sputter, sedan purr, motorcycle rev, bus diesel),
 * Egyptian horn beep, footsteps, ambient breeze/night crickets, and UI feedback with zero copyrighted files.
 */
class ProceduralAudioEngine {

    @Volatile private var running = false
    @Volatile private var engineThread: Thread? = null
    @Volatile private var track: AudioTrack? = null

    @Volatile var settings: GameSettings = GameSettings()
    @Volatile var inVehicleType: VehicleType? = null
    @Volatile var vehicleSpeedRatio: Float = 0f // 0..1
    @Volatile var isNight: Boolean = false
    @Volatile var hornTimer: Float = 0f
    @Volatile var footstepImpulse: Float = 0f

    private val sampleRate = 22050

    fun start() {
        if (running) return
        running = true

        engineThread = Thread({
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(2048)

            val audioTrack = runCatching {
                AudioTrack.Builder()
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
                    .setBufferSizeInBytes(minBuf)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            }.getOrNull() ?: run {
                running = false
                return@Thread
            }

            if (!running) {
                runCatching { audioTrack.release() }
                return@Thread
            }

            track = audioTrack
            runCatching { audioTrack.play() }
            val buf = ShortArray(1024)
            var phase1 = 0.0
            var phase2 = 0.0
            var hornPhase = 0.0
            var noiseState = 0f
            var cricketPhase = 0.0
            var t = 0.0
            val invSr = 1.0 / sampleRate

            while (running) {
                val cfg = settings
                val master = if (cfg.muted) 0f else cfg.masterVolume
                val vehVol = cfg.vehicleVolume * master
                val ambVol = cfg.ambientVolume * master
                val vType = inVehicleType
                val spd = vehicleSpeedRatio.coerceIn(0f, 1.2f)
                val night = isNight

                for (i in buf.indices) {
                    var sample = 0f
                    t += invSr

                    // Gentle ambient Egyptian city breeze (filtered noise)
                    val white = Random.nextFloat() * 2f - 1f
                    noiseState = noiseState * 0.96f + white * 0.04f
                    sample += noiseState * 0.08f * ambVol

                    // Subtle night crickets
                    if (night && ambVol > 0.01f) {
                        cricketPhase += 4200.0 * invSr * 2.0 * PI
                        val chirp = if ((t * 3.0) % 1.0 < 0.16) sin(t * 2.0 * PI * 36.0).coerceAtLeast(0.0) else 0.0
                        sample += (sin(cricketPhase) * chirp * 0.025).toFloat() * ambVol
                    }

                    // Distinct vehicle engine synthesis per type
                    if (vType != null && vehVol > 0.01f) {
                        val baseHz = vType.basePitchHz.toDouble()
                        val freq = baseHz * (1.0 + spd * 1.95)
                        phase1 += freq * invSr * 2.0 * PI
                        phase2 += freq * 2.0 * invSr * 2.0 * PI

                        val engineWave = when (vType) {
                            VehicleType.TUK_TUK -> {
                                // Iconic 2-stroke sputter pulse
                                val pulse = 0.55 + 0.45 * sin(phase1 * 0.5)
                                (sin(phase1) * 0.5 + sin(phase2) * 0.35 + white * 0.12) * pulse
                            }
                            VehicleType.MOTORCYCLE ->
                                sin(phase1) * 0.45 + sin(phase2) * 0.45 + sin(phase1 * 3.0) * 0.2
                            VehicleType.BUS, VehicleType.TRUCK ->
                                sin(phase1) * 0.65 + sin(phase1 * 1.5) * 0.25 + noiseState * 0.25
                            else ->
                                sin(phase1) * 0.55 + sin(phase2) * 0.25
                        }
                        val throttleGain = (0.09f + spd * 0.16f) * vehVol
                        sample += engineWave.toFloat() * throttleGain
                    }

                    // Egyptian dual-tone horn beep!
                    if (hornTimer > 0f) {
                        hornPhase += invSr * 2.0 * PI
                        val hWave = sin(hornPhase * 420.0) * 0.45 + sin(hornPhase * 525.0) * 0.45
                        sample += hWave.toFloat() * 0.28f * master
                        hornTimer = (hornTimer - invSr.toFloat()).coerceAtLeast(0f)
                    }

                    // Soft footstep thud
                    if (footstepImpulse > 0.005f) {
                        sample += (sin(t * 2.0 * PI * 95.0).toFloat() * 0.16f + noiseState * 0.3f) * footstepImpulse * master
                        footstepImpulse *= 0.985f
                    }

                    val clamped = (sample * 32767f).toInt().coerceIn(-32768, 32767)
                    buf[i] = clamped.toShort()
                }

                runCatching {
                    audioTrack.write(buf, 0, buf.size)
                }.onFailure {
                    break
                }
            }
        }, "HekayatAudioEngine").apply {
            isDaemon = true
            start()
        }
    }

    fun triggerHorn() {
        hornTimer = 0.26f
    }

    fun triggerFootstep() {
        footstepImpulse = 0.35f
    }

    fun stop() {
        running = false
        runCatching {
            track?.pause()
            track?.flush()
            track?.release()
        }
        track = null
        engineThread = null
    }
}
