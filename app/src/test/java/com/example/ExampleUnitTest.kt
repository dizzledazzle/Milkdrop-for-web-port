package com.example

import com.example.audio.FftProcessor
import com.example.model.AudioFrameSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class ExampleUnitTest {

    @Test
    fun addition_isCorrect() {
        assertEquals(4, 2 + 2)
    }

    @Test
    fun fftProcessorDetectsBassEnergy() {
        val fft = FftProcessor()
        fft.isAudioActive = true
        val samples = FloatArray(1024) { i ->
            sin(2.0 * PI * 86.0 * i / 44100.0).toFloat()
        }
        fft.pushFloatPcm(samples, samples.size)
        val snapshot = AudioFrameSnapshot()
        fft.fillSnapshot(snapshot, 0f)
        assertTrue("Expected bass energy > 0.1 but was ${snapshot.bass}", snapshot.bass > 0.1f)
        assertTrue("Expected total energy > 0.05 but was ${snapshot.energy}", snapshot.energy > 0.05f)
    }

    @Test
    fun fftProcessorProducesIdleWaveWhenInactive() {
        val fft = FftProcessor()
        fft.isAudioActive = false
        val snapshot = AudioFrameSnapshot()
        fft.fillSnapshot(snapshot, 1.2f)
        assertTrue(snapshot.energy > 0f)
    }
}
