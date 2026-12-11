package com.example.audio

import android.content.Context
import android.net.Uri
import com.example.model.AudioFrameSnapshot
import com.example.model.AudioSourceMode
import com.example.model.AudioTelemetry
import com.example.model.DemoTrack

class AudioEngineManager(
    context: Context,
    private val onDurationReady: (Long) -> Unit,
    private val onProgress: (Long) -> Unit,
    private val onTrackCompleted: () -> Unit,
    private val onError: (String) -> Unit
) {
    val fftProcessor = FftProcessor()
    private val synthEngine = ProceduralSynthEngine(fftProcessor)
    private val localPlayer = LocalAudioDecoderPlayer(
        context = context,
        fftProcessor = fftProcessor,
        onDurationReady = onDurationReady,
        onProgress = onProgress,
        onCompleted = onTrackCompleted,
        onError = onError
    )
    private val micEngine = MicrophoneCaptureEngine(fftProcessor, onError)

    @Volatile
    private var currentMode: AudioSourceMode = AudioSourceMode.IDLE
    private var idleTimeSec: Float = 0f

    fun startSynth(track: DemoTrack, volume: Float) {
        stopAllExcept(AudioSourceMode.SYNTH)
        if (currentMode == AudioSourceMode.SYNTH) {
            synthEngine.setTrack(track)
            synthEngine.setPaused(false)
            synthEngine.setVolume(volume)
        } else {
            currentMode = AudioSourceMode.SYNTH
            synthEngine.start(track, volume)
        }
    }

    fun playLocalFile(uri: Uri, volume: Float) {
        stopAllExcept(AudioSourceMode.FILE)
        currentMode = AudioSourceMode.FILE
        localPlayer.play(uri, volume)
    }

    fun startMic() {
        stopAllExcept(AudioSourceMode.MIC)
        currentMode = AudioSourceMode.MIC
        micEngine.start()
    }

    fun setPaused(paused: Boolean) {
        when (currentMode) {
            AudioSourceMode.SYNTH -> synthEngine.setPaused(paused)
            AudioSourceMode.FILE -> localPlayer.setPaused(paused)
            else -> Unit
        }
    }

    fun setVolume(volume: Float) {
        synthEngine.setVolume(volume)
        localPlayer.setVolume(volume)
    }

    fun seekTo(ms: Long) {
        if (currentMode == AudioSourceMode.FILE) {
            localPlayer.seekTo(ms)
        }
    }

    fun stopAll() {
        currentMode = AudioSourceMode.IDLE
        fftProcessor.isAudioActive = false
        synthEngine.stop()
        localPlayer.stop()
        micEngine.stop()
    }

    private fun stopAllExcept(keep: AudioSourceMode) {
        if (keep != AudioSourceMode.SYNTH) synthEngine.stop()
        if (keep != AudioSourceMode.FILE) localPlayer.stop()
        if (keep != AudioSourceMode.MIC) micEngine.stop()
    }

    fun fillRendererSnapshot(out: AudioFrameSnapshot) {
        idleTimeSec += 1f / 60f
        fftProcessor.fillSnapshot(out, idleTimeSec)
    }

    fun readTelemetry(): AudioTelemetry = fftProcessor.readTelemetry()
}
