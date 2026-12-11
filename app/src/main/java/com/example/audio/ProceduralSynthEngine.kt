package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.example.model.DemoTrack
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.tanh
import kotlin.random.Random

class ProceduralSynthEngine(
    private val fftProcessor: FftProcessor
) {
    @Volatile
    private var running = false

    @Volatile
    private var paused = false

    @Volatile
    private var currentTrack = DemoTrack.NEON_PULSE

    @Volatile
    private var volume = 0.85f

    private var workerThread: Thread? = null

    private class Voice(
        var kind: Int = 0, // 0=kick, 1=snare, 2=hat, 3=bass, 4=lead, 5=pad
        var ageSec: Float = 0f,
        var durSec: Float = 0.2f,
        var freq: Float = 110f,
        var phase: Float = 0f,
        var gain: Float = 0.3f,
        var cutoff: Float = 1000f,
        var resonance: Float = 0.3f,
        var lp1: Float = 0f,
        var lp2: Float = 0f,
        var waveType: Int = 0, // 0=sine, 1=saw, 2=square, 3=triangle
        var active: Boolean = false
    )

    private val voices = Array(20) { Voice() }

    fun start(track: DemoTrack, masterVolume: Float) {
        stop()
        currentTrack = track
        volume = masterVolume
        paused = false
        running = true
        fftProcessor.isAudioActive = true

        workerThread = Thread({ renderLoop() }, "MilkDropSynthThread").apply {
            priority = Thread.MAX_PRIORITY
            start()
        }
    }

    fun setTrack(track: DemoTrack) {
        currentTrack = track
    }

    fun setPaused(isPaused: Boolean) {
        paused = isPaused
        fftProcessor.isAudioActive = running && !isPaused
    }

    fun setVolume(vol: Float) {
        volume = vol.coerceIn(0f, 1f)
    }

    fun stop() {
        running = false
        workerThread?.let { t ->
            try {
                t.join(350)
            } catch (_: InterruptedException) {
            }
        }
        workerThread = null
        voices.forEach { it.active = false }
    }

    private fun allocVoice(): Voice {
        for (v in voices) {
            if (!v.active) return v
        }
        return voices.maxByOrNull { it.ageSec } ?: voices[0]
    }

    private fun mtof(midi: Int): Float = 440f * 2f.pow((midi - 69) / 12f)

    private fun triggerStep(track: DemoTrack, step: Int) {
        val stepDur = 60f / track.bpm.toFloat() / 4f
        when (track) {
            DemoTrack.NEON_PULSE -> {
                val bar = (step / 16) % 4
                val roots = intArrayOf(45, 41, 48, 43) // A2, F2, C3, G2
                val root = roots[bar]
                if (step % 4 == 0) {
                    spawn(kind = 0, dur = 0.30f, freq = 148f, gain = 0.85f)
                }
                if (step % 8 == 4) {
                    spawn(kind = 1, dur = 0.16f, freq = 200f, gain = 0.38f)
                }
                if (step % 2 == 1) {
                    spawn(kind = 2, dur = if (step % 8 == 6) 0.16f else 0.045f, freq = 7000f, gain = if (step % 8 == 6) 0.18f else 0.13f)
                }
                spawn(
                    kind = 3,
                    dur = stepDur * 0.90f,
                    freq = mtof(root - 12),
                    gain = 0.34f,
                    cutoff = 720f + sin(step * 0.22f) * 320f,
                    resonance = 0.35f,
                    waveType = 1
                )
                val arp = intArrayOf(0, 7, 12, 15, 12, 7, 19, 12)
                spawn(
                    kind = 4,
                    dur = stepDur * 1.45f,
                    freq = mtof(root + 12 + arp[step % arp.size]),
                    gain = 0.14f,
                    cutoff = 2800f,
                    waveType = 1
                )
                if (step % 16 == 0) {
                    for (iv in intArrayOf(0, 3, 7, 12)) {
                        spawn(
                            kind = 5,
                            dur = stepDur * 14f,
                            freq = mtof(root + iv),
                            gain = 0.08f,
                            waveType = 0
                        )
                    }
                }
            }

            DemoTrack.ACID_TUNNEL -> {
                if (step % 4 == 0) {
                    spawn(kind = 0, dur = 0.24f, freq = 175f, gain = 0.92f)
                }
                spawn(
                    kind = 2,
                    dur = if (step % 4 == 2) 0.15f else 0.04f,
                    freq = 7500f,
                    gain = if (step % 4 == 2) 0.20f else 0.12f
                )
                if (step % 8 == 4) {
                    spawn(kind = 1, dur = 0.14f, freq = 220f, gain = 0.28f)
                }
                val acidNotes = intArrayOf(36, 36, 48, 36, 39, 36, 43, 41)
                if (step % 4 != 0) {
                    val cut = 520f + (sin(step * 0.16f) + 1f) * 1150f
                    spawn(
                        kind = 3,
                        dur = stepDur * 0.85f,
                        freq = mtof(acidNotes[step % acidNotes.size]),
                        gain = 0.38f,
                        cutoff = cut,
                        resonance = 0.72f,
                        waveType = 1
                    )
                }
                if (step % 3 == 0) {
                    val lead = intArrayOf(60, 63, 67, 70, 72, 67, 63, 58)
                    spawn(
                        kind = 4,
                        dur = stepDur * 1.8f,
                        freq = mtof(lead[(step / 3) % lead.size]),
                        gain = 0.12f,
                        cutoff = 2400f,
                        waveType = 2
                    )
                }
            }

            DemoTrack.COSMIC_DRIFT -> {
                val bar = (step / 16) % 4
                val roots = intArrayOf(38, 43, 41, 45)
                val root = roots[bar]
                if (step % 16 == 0 || step % 16 == 6 || step % 16 == 10) {
                    spawn(kind = 0, dur = 0.40f, freq = 115f, gain = 0.82f)
                }
                if (step % 16 == 4 || step % 16 == 12) {
                    spawn(kind = 1, dur = 0.18f, freq = 180f, gain = 0.26f)
                }
                if (step % 2 == 0) {
                    spawn(kind = 2, dur = if (step % 16 == 14) 0.17f else 0.04f, freq = 6500f, gain = 0.11f)
                }
                if (step % 8 == 0) {
                    spawn(
                        kind = 3,
                        dur = stepDur * 7f,
                        freq = mtof(root - 12),
                        gain = 0.32f,
                        cutoff = 420f,
                        resonance = 0.25f,
                        waveType = 1
                    )
                }
                if (step % 16 == 0) {
                    for (iv in intArrayOf(0, 7, 10, 14)) {
                        spawn(
                            kind = 5,
                            dur = stepDur * 15f,
                            freq = mtof(root + 12 + iv),
                            gain = 0.09f,
                            waveType = 0
                        )
                    }
                }
                if (step % 6 == 2) {
                    val bell = intArrayOf(0, 7, 10, 12, 14, 19)
                    spawn(
                        kind = 4,
                        dur = stepDur * 3.5f,
                        freq = mtof(root + 24 + bell[step % bell.size]),
                        gain = 0.15f,
                        cutoff = 3600f,
                        waveType = 3
                    )
                }
            }
        }
    }

    private fun spawn(
        kind: Int,
        dur: Float,
        freq: Float,
        gain: Float,
        cutoff: Float = 1800f,
        resonance: Float = 0.2f,
        waveType: Int = 0
    ) {
        val v = allocVoice()
        v.kind = kind
        v.ageSec = 0f
        v.durSec = dur
        v.freq = freq
        v.phase = 0f
        v.gain = gain
        v.cutoff = cutoff
        v.resonance = resonance
        v.lp1 = 0f
        v.lp2 = 0f
        v.waveType = waveType
        v.active = true
    }

    private fun renderLoop() {
        val sampleRate = 44100
        val chunkFrames = 512
        val minBufBytes = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(chunkFrames * 4)

        val audioTrack = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(minBufBytes)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()

        audioTrack.play()

        val pcmShort = ShortArray(chunkFrames)
        val pcmFloat = FloatArray(chunkFrames)
        val dt = 1f / sampleRate
        var stepTimer = 0f
        var stepIndex = 0
        var lastTrack = currentTrack

        try {
            while (running) {
                if (paused) {
                    Thread.sleep(25)
                    continue
                }
                val track = currentTrack
                if (track != lastTrack) {
                    lastTrack = track
                    stepIndex = 0
                    stepTimer = 0f
                    voices.forEach { it.active = false }
                }
                val stepDur = 60f / track.bpm.toFloat() / 4f
                val master = volume

                for (i in 0 until chunkFrames) {
                    if (stepTimer <= 0f) {
                        triggerStep(track, stepIndex)
                        stepIndex++
                        stepTimer += stepDur
                    }
                    stepTimer -= dt

                    var mix = 0f
                    for (v in voices) {
                        if (!v.active) continue
                        v.ageSec += dt
                        if (v.ageSec >= v.durSec) {
                            v.active = false
                            continue
                        }
                        val u = v.ageSec / v.durSec
                        val sig = when (v.kind) {
                            0 -> { // Kick
                                val f = 32f + (v.freq - 32f) * exp(-v.ageSec * 28f)
                                v.phase += f * dt
                                val env = exp(-v.ageSec * 11f)
                                sin(v.phase * 2f * PI.toFloat()) * env * v.gain
                            }
                            1 -> { // Snare
                                val noise = Random.nextFloat() * 2f - 1f
                                v.phase += v.freq * dt
                                val body = sin(v.phase * 2f * PI.toFloat()) * exp(-v.ageSec * 24f)
                                val env = exp(-v.ageSec * 18f)
                                (noise * 0.72f + body * 0.35f) * env * v.gain
                            }
                            2 -> { // Hi-hat
                                val noise = Random.nextFloat() * 2f - 1f
                                val hp = noise - v.lp1
                                v.lp1 = v.lp1 * 0.55f + noise * 0.45f
                                val env = exp(-v.ageSec / (v.durSec * 0.35f))
                                hp * env * v.gain
                            }
                            else -> { // Bass, Lead, Pad
                                v.phase = (v.phase + v.freq * dt) % 1f
                                val raw = when (v.waveType) {
                                    0 -> sin(v.phase * 2f * PI.toFloat())
                                    1 -> 2f * v.phase - 1f
                                    2 -> if (v.phase < 0.5f) 1f else -1f
                                    else -> 4f * kotlin.math.abs(v.phase - 0.5f) - 1f
                                }
                                // 2-pole resonant lowpass
                                val cutHz = (v.cutoff * (1.2f - u * 0.65f)).coerceIn(80f, 12000f)
                                val f = (2f * sin(PI.toFloat() * cutHz / sampleRate)).coerceIn(0.01f, 0.85f)
                                val fb = v.resonance * (1f - f)
                                val inp = raw - fb * v.lp2
                                v.lp1 += f * (inp - v.lp1)
                                v.lp2 += f * (v.lp1 - v.lp2)
                                val attack = (v.ageSec / 0.012f).coerceAtMost(1f)
                                val release = exp(-u * 2.6f)
                                v.lp2 * attack * release * v.gain
                            }
                        }
                        mix += sig
                    }

                    val shaped = tanh(mix * 0.85f) * master
                    pcmFloat[i] = shaped
                    pcmShort[i] = (shaped * 32767f).toInt().coerceIn(-32768, 32767).toShort()
                }

                // Feed FFT directly with full-level signal (independent of speaker volume for great visuals at low vol)
                fftProcessor.pushFloatPcm(pcmFloat, chunkFrames)
                audioTrack.write(pcmShort, 0, chunkFrames)
            }
        } catch (_: Throwable) {
        } finally {
            try {
                audioTrack.stop()
                audioTrack.release()
            } catch (_: Throwable) {
            }
        }
    }
}
