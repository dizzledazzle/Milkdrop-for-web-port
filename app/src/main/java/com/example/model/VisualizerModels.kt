package com.example.model

enum class AudioSourceMode {
    IDLE,
    SYNTH,
    FILE,
    MIC
}

enum class DemoTrack(val index: Int, val title: String, val bpm: Int, val subtitle: String) {
    NEON_PULSE(0, "Neon Pulse", 128, "Synthwave • 128 BPM"),
    ACID_TUNNEL(1, "Acid Tunnel", 138, "Psytrance • 138 BPM"),
    COSMIC_DRIFT(2, "Cosmic Drift", 92, "Ambient Break • 92 BPM")
}

enum class DrawerTab {
    PRESETS,
    PLAYLIST,
    TWEAKER
}

data class VisualizerPreset(
    val id: String,
    val name: String,
    val author: String,
    val zoom: Float,
    val rot: Float,
    val warpAmt: Float,
    val warpMode: Int,
    val cx: Float,
    val cy: Float,
    val decay: Float,
    val hueShift: Float,
    val chroma: Float,
    val kaleido: Int,
    val shaderStyle: Int,
    val glow: Float,
    val waveMode: Int,
    val waveScale: Float,
    val waveHue: Float,
    val shapeMode: Int,
    val beatZoom: Float,
    val isCustom: Boolean = false
)

data class PlaylistTrack(
    val id: String,
    val uriString: String,
    val title: String,
    val durationMs: Long = 0L
)

class AudioFrameSnapshot {
    val waveBytes = ByteArray(512)
    val freqBytes = ByteArray(512)
    var bass: Float = 0f
    var mid: Float = 0f
    var treb: Float = 0f
    var beat: Float = 0f
    var energy: Float = 0f
}

data class AudioTelemetry(
    val bass: Float = 0f,
    val mid: Float = 0f,
    val treb: Float = 0f,
    val beat: Float = 0f,
    val energy: Float = 0f
)

data class VisualizerUiState(
    val showLaunchOverlay: Boolean = true,
    val audioMode: AudioSourceMode = AudioSourceMode.IDLE,
    val demoTrack: DemoTrack = DemoTrack.NEON_PULSE,
    val isPlaying: Boolean = false,
    val volume: Float = 0.85f,
    val currentPositionMs: Long = 0L,
    val durationMs: Long = 0L,
    val presets: List<VisualizerPreset> = emptyList(),
    val currentPresetIndex: Int = 0,
    val activeParams: VisualizerPreset? = null,
    val presetLocked: Boolean = false,
    val osdVisible: Boolean = true,
    val hudVisible: Boolean = true,
    val drawerOpen: Boolean = false,
    val activeDrawerTab: DrawerTab = DrawerTab.PRESETS,
    val presetSearchQuery: String = "",
    val playlist: List<PlaylistTrack> = emptyList(),
    val currentTrackIndex: Int = -1,
    val showHelpDialog: Boolean = false,
    val showSavePresetDialog: Boolean = false,
    val mashupTitleOverride: String? = null,
    val telemetry: AudioTelemetry = AudioTelemetry(),
    val statusMessage: String? = null
)
