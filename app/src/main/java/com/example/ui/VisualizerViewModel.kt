package com.example.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.AudioEngineManager
import com.example.data.PresetRepository
import com.example.gl.VisualizerRenderer
import com.example.model.AudioSourceMode
import com.example.model.DemoTrack
import com.example.model.DrawerTab
import com.example.model.PlaylistTrack
import com.example.model.VisualizerPreset
import com.example.model.VisualizerUiState
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.random.Random

class VisualizerViewModel(application: Application) : AndroidViewModel(application) {

    private val presetRepository = PresetRepository(application)
    private val initialPresets = presetRepository.getAllPresets()

    private val _uiState = MutableStateFlow(
        VisualizerUiState(
            presets = initialPresets,
            currentPresetIndex = 0,
            activeParams = initialPresets.firstOrNull()
        )
    )
    val uiState: StateFlow<VisualizerUiState> = _uiState.asStateFlow()

    val audioManager: AudioEngineManager = AudioEngineManager(
        context = application,
        onDurationReady = { durMs ->
            _uiState.update { it.copy(durationMs = durMs, currentPositionMs = 0L) }
        },
        onProgress = { posMs ->
            _uiState.update { it.copy(currentPositionMs = posMs) }
        },
        onTrackCompleted = {
            viewModelScope.launch {
                val state = _uiState.value
                if (state.audioMode == AudioSourceMode.FILE && state.playlist.isNotEmpty()) {
                    playPlaylistTrack(state.currentTrackIndex + 1)
                }
            }
        },
        onError = { msg ->
            viewModelScope.launch {
                showStatus(msg)
            }
        }
    )

    val renderer: VisualizerRenderer = VisualizerRenderer(
        initialPreset = initialPresets.first(),
        snapshotSupplier = { snapshot ->
            audioManager.fillRendererSnapshot(snapshot)
        }
    )

    private val presetHistory = ArrayDeque<Int>().apply { addLast(0) }
    private var lastPresetSwitchMs = System.currentTimeMillis()
    private var hudHideJob: Job? = null
    private var statusClearJob: Job? = null

    init {
        startTelemetryLoop()
    }

    private fun startTelemetryLoop() {
        viewModelScope.launch {
            while (true) {
                delay(65L)
                val s = _uiState.value
                val telemetry = audioManager.readTelemetry()
                _uiState.update { it.copy(telemetry = telemetry) }

                val now = System.currentTimeMillis()
                if (!s.presetLocked &&
                    s.audioMode != AudioSourceMode.IDLE &&
                    s.isPlaying &&
                    now - lastPresetSwitchMs >= PRESET_CYCLE_MS
                ) {
                    selectPreset((s.currentPresetIndex + 1) % s.presets.size)
                }
            }
        }
    }

    fun startDemoSynth(track: DemoTrack = _uiState.value.demoTrack) {
        val vol = _uiState.value.volume
        audioManager.startSynth(track, vol)
        lastPresetSwitchMs = System.currentTimeMillis()
        _uiState.update {
            it.copy(
                showLaunchOverlay = false,
                audioMode = AudioSourceMode.SYNTH,
                demoTrack = track,
                isPlaying = true,
                durationMs = 0L,
                currentPositionMs = 0L
            )
        }
        scheduleHudAutoHide()
    }

    fun cycleDemoTrack(delta: Int) {
        val all = DemoTrack.entries
        val next = all[( _uiState.value.demoTrack.index + delta + all.size) % all.size]
        startDemoSynth(next)
    }

    fun addLocalFiles(uris: List<Uri>) {
        if (uris.isEmpty()) return
        val resolver = getApplication<Application>().contentResolver
        val newTracks = uris.map { uri ->
            try {
                resolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: SecurityException) {
            }
            val displayName = resolveDisplayName(uri)
            PlaylistTrack(
                id = "${uri}_${System.nanoTime()}",
                uriString = uri.toString(),
                title = displayName
            )
        }
        val currentList = _uiState.value.playlist
        val startIndex = currentList.size
        val updated = currentList + newTracks
        _uiState.update {
            it.copy(
                showLaunchOverlay = false,
                playlist = updated
            )
        }
        showStatus("Added ${newTracks.size} track${if (newTracks.size > 1) "s" else ""} to playlist")
        if (_uiState.value.audioMode != AudioSourceMode.FILE || _uiState.value.currentTrackIndex < 0) {
            playPlaylistTrack(startIndex)
        }
    }

    fun playPlaylistTrack(index: Int) {
        val list = _uiState.value.playlist
        if (list.isEmpty()) return
        val safeIndex = ((index % list.size) + list.size) % list.size
        val track = list[safeIndex]
        val uri = Uri.parse(track.uriString)
        audioManager.playLocalFile(uri, _uiState.value.volume)
        lastPresetSwitchMs = System.currentTimeMillis()
        _uiState.update {
            it.copy(
                showLaunchOverlay = false,
                audioMode = AudioSourceMode.FILE,
                currentTrackIndex = safeIndex,
                isPlaying = true,
                currentPositionMs = 0L,
                durationMs = 0L
            )
        }
        scheduleHudAutoHide()
    }

    fun removePlaylistTrack(index: Int) {
        val state = _uiState.value
        if (index !in state.playlist.indices) return
        val updated = state.playlist.toMutableList().apply { removeAt(index) }
        var newIdx = state.currentTrackIndex
        if (state.audioMode == AudioSourceMode.FILE) {
            if (updated.isEmpty()) {
                audioManager.stopAll()
                _uiState.update {
                    it.copy(
                        playlist = updated,
                        currentTrackIndex = -1,
                        audioMode = AudioSourceMode.IDLE,
                        isPlaying = false
                    )
                }
                return
            } else if (index == state.currentTrackIndex) {
                val nextIdx = index.coerceAtMost(updated.lastIndex)
                _uiState.update { it.copy(playlist = updated) }
                playPlaylistTrack(nextIdx)
                return
            } else if (index < state.currentTrackIndex) {
                newIdx--
            }
        }
        _uiState.update { it.copy(playlist = updated, currentTrackIndex = newIdx) }
    }

    fun startMicrophone() {
        audioManager.startMic()
        lastPresetSwitchMs = System.currentTimeMillis()
        _uiState.update {
            it.copy(
                showLaunchOverlay = false,
                audioMode = AudioSourceMode.MIC,
                isPlaying = true,
                durationMs = 0L,
                currentPositionMs = 0L
            )
        }
        showStatus("Microphone input active")
        scheduleHudAutoHide()
    }

    fun togglePlayPause() {
        val s = _uiState.value
        when (s.audioMode) {
            AudioSourceMode.IDLE -> startDemoSynth()
            AudioSourceMode.SYNTH, AudioSourceMode.FILE -> {
                val nextPlaying = !s.isPlaying
                audioManager.setPaused(!nextPlaying)
                _uiState.update { it.copy(isPlaying = nextPlaying) }
            }
            AudioSourceMode.MIC -> {
                val nextPlaying = !s.isPlaying
                if (nextPlaying) audioManager.startMic() else audioManager.stopAll()
                _uiState.update {
                    it.copy(
                        isPlaying = nextPlaying,
                        audioMode = if (nextPlaying) AudioSourceMode.MIC else AudioSourceMode.IDLE
                    )
                }
            }
        }
        pokeHud()
    }

    fun prevTrack() {
        val s = _uiState.value
        when (s.audioMode) {
            AudioSourceMode.SYNTH -> cycleDemoTrack(-1)
            AudioSourceMode.FILE -> playPlaylistTrack(s.currentTrackIndex - 1)
            else -> Unit
        }
        pokeHud()
    }

    fun nextTrack() {
        val s = _uiState.value
        when (s.audioMode) {
            AudioSourceMode.SYNTH -> cycleDemoTrack(1)
            AudioSourceMode.FILE -> playPlaylistTrack(s.currentTrackIndex + 1)
            else -> Unit
        }
        pokeHud()
    }

    fun seekTo(ms: Long) {
        audioManager.seekTo(ms)
        _uiState.update { it.copy(currentPositionMs = ms) }
        pokeHud()
    }

    fun setVolume(vol: Float) {
        val clamped = vol.coerceIn(0f, 1f)
        audioManager.setVolume(clamped)
        _uiState.update { it.copy(volume = clamped) }
        pokeHud()
    }

    fun selectPreset(index: Int, recordHistory: Boolean = true) {
        val list = _uiState.value.presets
        if (list.isEmpty()) return
        val safeIdx = ((index % list.size) + list.size) % list.size
        val preset = list[safeIdx]
        renderer.targetPreset = preset
        lastPresetSwitchMs = System.currentTimeMillis()
        if (recordHistory && presetHistory.lastOrNull() != safeIdx) {
            presetHistory.addLast(safeIdx)
            if (presetHistory.size > 50) presetHistory.removeFirst()
        }
        _uiState.update {
            it.copy(
                currentPresetIndex = safeIdx,
                activeParams = preset,
                mashupTitleOverride = null
            )
        }
        pokeHud()
    }

    fun nextPreset() {
        selectPreset(_uiState.value.currentPresetIndex + 1)
    }

    fun prevPreset() {
        if (presetHistory.size > 1) {
            presetHistory.removeLast()
            selectPreset(presetHistory.last(), recordHistory = false)
        } else {
            selectPreset(_uiState.value.currentPresetIndex - 1, recordHistory = false)
        }
    }

    fun randomPreset() {
        val list = _uiState.value.presets
        if (list.size <= 1) return
        var idx = Random.nextInt(list.size)
        if (idx == _uiState.value.currentPresetIndex) {
            idx = (idx + 1) % list.size
        }
        selectPreset(idx)
    }

    fun mashupPreset() {
        val list = _uiState.value.presets
        if (list.isEmpty()) return
        val a = list[Random.nextInt(list.size)]
        val b = list[Random.nextInt(list.size)]
        val c = list[Random.nextInt(list.size)]
        val left = a.name.substringBefore("—").trim()
        val right = b.name.substringAfter("—", b.name).trim()
        val title = "Mashup: $left × $right"
        val mashed = VisualizerPreset(
            id = "mashup_${System.currentTimeMillis()}",
            name = title,
            author = "Live Mashup",
            zoom = a.zoom,
            rot = a.rot,
            warpAmt = a.warpAmt,
            warpMode = a.warpMode,
            cx = a.cx,
            cy = a.cy,
            decay = (a.decay + b.decay) * 0.5f,
            hueShift = b.hueShift,
            chroma = b.chroma,
            kaleido = b.kaleido,
            shaderStyle = b.shaderStyle,
            glow = b.glow,
            waveMode = c.waveMode,
            waveScale = c.waveScale,
            waveHue = c.waveHue,
            shapeMode = c.shapeMode,
            beatZoom = a.beatZoom
        )
        renderer.targetPreset = mashed
        lastPresetSwitchMs = System.currentTimeMillis()
        _uiState.update {
            it.copy(
                activeParams = mashed,
                mashupTitleOverride = title
            )
        }
        showStatus("Preset Mashup generated!")
        pokeHud()
    }

    fun togglePresetLock() {
        val locked = !_uiState.value.presetLocked
        _uiState.update { it.copy(presetLocked = locked) }
        showStatus(if (locked) "Preset locked" else "Auto-cycling enabled")
        pokeHud()
    }

    fun updateTweak(transform: (VisualizerPreset) -> VisualizerPreset) {
        val current = _uiState.value.activeParams ?: return
        val updated = transform(current)
        renderer.snapImmediate = true
        renderer.targetPreset = updated
        _uiState.update { it.copy(activeParams = updated) }
        pokeHud()
    }

    fun openSavePresetDialog() {
        _uiState.update { it.copy(showSavePresetDialog = true) }
    }

    fun dismissSavePresetDialog() {
        _uiState.update { it.copy(showSavePresetDialog = false) }
    }

    fun saveCurrentAsCustomPreset(name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        val current = _uiState.value.activeParams ?: return
        val updatedList = presetRepository.saveCustomPreset(current.copy(name = trimmed))
        val newIdx = updatedList.lastIndex
        renderer.targetPreset = updatedList[newIdx]
        _uiState.update {
            it.copy(
                presets = updatedList,
                currentPresetIndex = newIdx,
                activeParams = updatedList[newIdx],
                mashupTitleOverride = null,
                showSavePresetDialog = false
            )
        }
        showStatus("Saved \"$trimmed\"")
    }

    fun deleteCustomPreset(id: String) {
        val updatedList = presetRepository.deleteCustomPreset(id)
        val newIdx = _uiState.value.currentPresetIndex.coerceIn(0, updatedList.lastIndex)
        renderer.targetPreset = updatedList[newIdx]
        _uiState.update {
            it.copy(
                presets = updatedList,
                currentPresetIndex = newIdx,
                activeParams = updatedList[newIdx]
            )
        }
        showStatus("Deleted custom preset")
    }

    fun toggleDrawer(forceOpen: Boolean? = null) {
        val next = forceOpen ?: !_uiState.value.drawerOpen
        _uiState.update { it.copy(drawerOpen = next, hudVisible = true) }
        if (next) hudHideJob?.cancel() else scheduleHudAutoHide()
    }

    fun selectDrawerTab(tab: DrawerTab) {
        _uiState.update { it.copy(activeDrawerTab = tab) }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(presetSearchQuery = query) }
    }

    fun toggleOsd() {
        _uiState.update { it.copy(osdVisible = !it.osdVisible) }
        pokeHud()
    }

    fun toggleHelp(show: Boolean? = null) {
        val next = show ?: !_uiState.value.showHelpDialog
        _uiState.update { it.copy(showHelpDialog = next) }
    }

    fun dismissLaunchOverlay() {
        _uiState.update { it.copy(showLaunchOverlay = false) }
        scheduleHudAutoHide()
    }

    fun toggleHudVisibility() {
        val next = !_uiState.value.hudVisible
        _uiState.update { it.copy(hudVisible = next) }
        if (next) scheduleHudAutoHide() else hudHideJob?.cancel()
    }

    fun pokeHud() {
        if (!_uiState.value.hudVisible) {
            _uiState.update { it.copy(hudVisible = true) }
        }
        scheduleHudAutoHide()
    }

    private fun scheduleHudAutoHide() {
        hudHideJob?.cancel()
        hudHideJob = viewModelScope.launch {
            delay(4500L)
            val s = _uiState.value
            if (!s.showLaunchOverlay && !s.drawerOpen && !s.showHelpDialog && !s.showSavePresetDialog && s.isPlaying) {
                _uiState.update { it.copy(hudVisible = false) }
            }
        }
    }

    fun showStatus(message: String) {
        _uiState.update { it.copy(statusMessage = message) }
        statusClearJob?.cancel()
        statusClearJob = viewModelScope.launch {
            delay(2500L)
            _uiState.update { it.copy(statusMessage = null) }
        }
    }

    fun onAppPaused() {
        val s = _uiState.value
        if (s.isPlaying) {
            audioManager.setPaused(true)
        }
    }

    fun onAppResumed() {
        val s = _uiState.value
        if (s.isPlaying && (s.audioMode == AudioSourceMode.SYNTH || s.audioMode == AudioSourceMode.FILE)) {
            audioManager.setPaused(false)
        }
    }

    private fun resolveDisplayName(uri: Uri): String {
        val resolver = getApplication<Application>().contentResolver
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) {
                    val raw = cursor.getString(idx)
                    if (!raw.isNullOrBlank()) {
                        return raw.substringBeforeLast('.')
                    }
                }
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/')?.substringBeforeLast('.') ?: "Audio Track"
    }

    override fun onCleared() {
        super.onCleared()
        audioManager.stopAll()
    }

    companion object {
        private const val PRESET_CYCLE_MS = 18_000L
    }
}
