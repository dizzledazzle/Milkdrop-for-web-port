package com.example.audio

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder

class MicrophoneCaptureEngine(
    private val fftProcessor: FftProcessor,
    private val onError: (String) -> Unit
) {
    @Volatile
    private var running = false
    private var workerThread: Thread? = null

    @SuppressLint("MissingPermission")
    fun start() {
        stop()
        running = true
        fftProcessor.isAudioActive = true
        workerThread = Thread({ captureLoop() }, "MilkDropMicThread").apply {
            priority = Thread.MAX_PRIORITY
            start()
        }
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
    }

    @SuppressLint("MissingPermission")
    private fun captureLoop() {
        val sampleRate = 44100
        val minBuf = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(2048)

        var recorder: AudioRecord? = null
        try {
            recorder = AudioRecord(
                MediaRecorder.AudioSource.MIC,
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                minBuf * 2
            )
            if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                onError("Microphone unavailable on this device")
                return
            }
            recorder.startRecording()
            val buf = ShortArray(512)
            while (running) {
                val read = recorder.read(buf, 0, buf.size)
                if (read > 0) {
                    fftProcessor.pushPcm16(buf, read, 1)
                }
            }
        } catch (t: Throwable) {
            if (running) {
                onError(t.message ?: "Microphone capture failed")
            }
        } finally {
            try { recorder?.stop() } catch (_: Throwable) {}
            try { recorder?.release() } catch (_: Throwable) {}
        }
    }
}
