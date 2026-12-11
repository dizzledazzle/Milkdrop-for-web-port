package com.example.audio

import com.example.model.AudioFrameSnapshot
import com.example.model.AudioTelemetry
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.sin

class FftProcessor {

    private val lock = Any()
    private val ring = FloatArray(FFT_SIZE)
    private var ringPos = 0

    private val hannWindow = FloatArray(FFT_SIZE) { i ->
        (0.5 * (1.0 - cos(2.0 * PI * i / (FFT_SIZE - 1)))).toFloat()
    }
    private val real = FloatArray(FFT_SIZE)
    private val imag = FloatArray(FFT_SIZE)
    private val smoothFreq = FloatArray(BINS)
    private val latestWaveBytes = ByteArray(BINS) { 128.toByte() }
    private val latestFreqBytes = ByteArray(BINS)

    private var bass = 0f
    private var mid = 0f
    private var treb = 0f
    private var bassAtt = 0.25f
    private var midAtt = 0.25f
    private var trebAtt = 0.25f
    private var beat = 0f
    private var energy = 0f
    private var lastBeatNs = 0L

    @Volatile
    var isAudioActive: Boolean = false

    fun pushPcm16(samples: ShortArray, count: Int, channels: Int = 1) {
        synchronized(lock) {
            var i = 0
            while (i < count) {
                val sample = if (channels >= 2 && i + 1 < count) {
                    (samples[i].toFloat() + samples[i + 1].toFloat()) / 65536f
                } else {
                    samples[i].toFloat() / 32768f
                }
                ring[ringPos] = sample
                ringPos = (ringPos + 1) % FFT_SIZE
                i += channels.coerceAtLeast(1)
            }
            computeSpectrumLocked()
        }
    }

    fun pushFloatPcm(samples: FloatArray, count: Int) {
        synchronized(lock) {
            for (i in 0 until count) {
                ring[ringPos] = samples[i].coerceIn(-1f, 1f)
                ringPos = (ringPos + 1) % FFT_SIZE
            }
            computeSpectrumLocked()
        }
    }

    private fun computeSpectrumLocked() {
        // Copy ring chronologically & apply Hann window
        for (i in 0 until FFT_SIZE) {
            val idx = (ringPos + i) % FFT_SIZE
            val s = ring[idx]
            real[i] = s * hannWindow[i]
            imag[i] = 0f
            if (i < BINS) {
                val wb = (128f + s * 127f).toInt().coerceIn(0, 255)
                latestWaveBytes[i] = wb.toByte()
            }
        }

        fftRadix2(real, imag)

        // Convert complex magnitudes to smoothed dB-scaled 0..255 bins
        for (i in 0 until BINS) {
            val mag = hypot(real[i], imag[i]) / (FFT_SIZE * 0.25f)
            val db = (ln(1f + mag * 18f) / 3.2f).coerceIn(0f, 1f)
            smoothFreq[i] = smoothFreq[i] * 0.52f + db * 0.48f
            latestFreqBytes[i] = (smoothFreq[i] * 255f).toInt().coerceIn(0, 255).toByte()
        }

        updateEnergyAndBeatLocked()
    }

    private fun updateEnergyAndBeatLocked() {
        var bSum = 0f
        var bPeak = 0f
        var mSum = 0f
        var mPeak = 0f
        var tSum = 0f
        var tPeak = 0f
        for (i in 0 until 14) {
            val v = smoothFreq[i]
            bSum += v
            if (v > bPeak) bPeak = v
        }
        for (i in 14 until 75) {
            val v = smoothFreq[i]
            mSum += v
            if (v > mPeak) mPeak = v
        }
        for (i in 75 until 250) {
            val v = smoothFreq[i]
            tSum += v
            if (v > tPeak) tPeak = v
        }
        val b = (bSum / 14f) * 0.55f + bPeak * 0.45f
        val m = (mSum / 61f) * 0.65f + mPeak * 0.35f
        val t = (tSum / 175f) * 0.70f + tPeak * 0.30f

        bass = b
        mid = m
        treb = t
        bassAtt = bassAtt * 0.96f + b * 0.04f
        midAtt = midAtt * 0.96f + m * 0.04f
        trebAtt = trebAtt * 0.96f + t * 0.04f
        val bassRatio = b / bassAtt.coerceAtLeast(0.05f)
        energy = b * 0.5f + m * 0.32f + t * 0.18f

        val nowNs = System.nanoTime()
        if (bassRatio > 1.30f && b > 0.22f && (nowNs - lastBeatNs) > 220_000_000L) {
            beat = 1.0f
            lastBeatNs = nowNs
        } else {
            beat *= 0.87f
        }
    }

    fun fillSnapshot(out: AudioFrameSnapshot, idleTimeSec: Float) {
        if (!isAudioActive) {
            // Gentle breathing wave while idle on launch screen or paused
            for (i in 0 until BINS) {
                val s = sin(i * 0.06f + idleTimeSec * 2.4f) * 0.5f +
                    sin(i * 0.13f - idleTimeSec * 1.5f) * 0.3f
                out.waveBytes[i] = (128f + s * 32f).toInt().coerceIn(0, 255).toByte()
                val f = exp(-i * 0.025f) * (90f + 45f * sin(idleTimeSec * 2.2f))
                out.freqBytes[i] = f.toInt().coerceIn(0, 255).toByte()
            }
            val pulse = 0.24f + 0.10f * sin(idleTimeSec * 2.2f)
            out.bass = pulse
            out.mid = 0.18f
            out.treb = 0.14f
            out.beat = if (sin(idleTimeSec * 2.2f) > 0.92f) 0.5f else 0.05f
            out.energy = pulse
            return
        }

        synchronized(lock) {
            System.arraycopy(latestWaveBytes, 0, out.waveBytes, 0, BINS)
            System.arraycopy(latestFreqBytes, 0, out.freqBytes, 0, BINS)
            out.bass = bass
            out.mid = mid
            out.treb = treb
            out.beat = beat
            out.energy = energy
            // Gently decay beat between audio buffers if frames outpace audio pushes
            beat *= 0.94f
        }
    }

    fun readTelemetry(): AudioTelemetry {
        synchronized(lock) {
            return AudioTelemetry(
                bass = bass,
                mid = mid,
                treb = treb,
                beat = beat,
                energy = energy
            )
        }
    }

    private fun fftRadix2(re: FloatArray, im: FloatArray) {
        val n = re.size
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while (j and bit != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j xor bit
            if (i < j) {
                val tr = re[i]; re[i] = re[j]; re[j] = tr
                val ti = im[i]; im[i] = im[j]; im[j] = ti
            }
        }
        var len = 2
        while (len <= n) {
            val ang = (-2.0 * PI / len)
            val wLenR = cos(ang).toFloat()
            val wLenI = sin(ang).toFloat()
            val half = len shr 1
            var i = 0
            while (i < n) {
                var wR = 1f
                var wI = 0f
                for (k in 0 until half) {
                    val uR = re[i + k]
                    val uI = im[i + k]
                    val idx = i + k + half
                    val vR = re[idx] * wR - im[idx] * wI
                    val vI = re[idx] * wI + im[idx] * wR
                    re[i + k] = uR + vR
                    im[i + k] = uI + vI
                    re[idx] = uR - vR
                    im[idx] = uI - vI
                    val nextWR = wR * wLenR - wI * wLenI
                    wI = wR * wLenI + wI * wLenR
                    wR = nextWR
                }
                i += len
            }
            len = len shl 1
        }
    }

    companion object {
        const val FFT_SIZE = 1024
        const val BINS = 512
    }
}
