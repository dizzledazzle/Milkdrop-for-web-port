package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import android.opengl.GLSurfaceView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ui.components.HelpDialog
import com.example.ui.components.LaunchOverlay
import com.example.ui.components.MilkDropOsd
import com.example.ui.components.PresetBrowserSheet
import com.example.ui.components.SavePresetDialog
import com.example.ui.components.StudioHud
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.StarlightText
import com.example.ui.theme.StudioGlass

@Composable
fun VisualizerScreen(
    viewModel: VisualizerViewModel
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.addLocalFiles(uris)
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.startMicrophone()
        } else {
            viewModel.showStatus("Microphone permission denied")
        }
    }

    fun requestMicOrStart() {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            viewModel.startMicrophone()
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    // Back button closes dialogs / drawer before exiting app
    BackHandler(
        enabled = state.showSavePresetDialog || state.showHelpDialog || state.drawerOpen
    ) {
        when {
            state.showSavePresetDialog -> viewModel.dismissSavePresetDialog()
            state.showHelpDialog -> viewModel.toggleHelp(false)
            state.drawerOpen -> viewModel.toggleDrawer(false)
        }
    }

    val glSurfaceView = remember {
        GLSurfaceView(context).apply {
            setEGLContextClientVersion(3)
            preserveEGLContextOnPause = true
            setRenderer(viewModel.renderer)
            renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
        }
    }

    DisposableEffect(lifecycleOwner, glSurfaceView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    glSurfaceView.onResume()
                    viewModel.onAppResumed()
                }
                Lifecycle.Event.ON_PAUSE -> {
                    viewModel.onAppPaused()
                    glSurfaceView.onPause()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    var dragAccum by remember { mutableFloatStateOf(0f) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
    ) {
        // 1. Live OpenGL ES 3.0 Feedback Visualizer Canvas
        AndroidView(
            factory = { glSurfaceView },
            modifier = Modifier.fillMaxSize()
        )

        // 2. Touch Gesture Surface (Tap to toggle HUD, Double-tap Mashup, Swipe to switch preset)
        if (!state.showLaunchOverlay) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onTap = { viewModel.toggleHudVisibility() },
                            onDoubleTap = { viewModel.mashupPreset() }
                        )
                    }
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures(
                            onDragStart = { dragAccum = 0f },
                            onHorizontalDrag = { _, dragAmount -> dragAccum += dragAmount },
                            onDragEnd = {
                                if (dragAccum < -90f) {
                                    viewModel.nextPreset()
                                } else if (dragAccum > 90f) {
                                    viewModel.prevPreset()
                                }
                            }
                        )
                    }
            )
        }

        // 3. Top-left MilkDrop OSD (Preset title, audio source & energy bars)
        MilkDropOsd(
            state = state,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(end = 74.dp)
        )

        // 4. Top-right Brand Logo Badge on the live interface
        if (!state.showLaunchOverlay) {
            Surface(
                onClick = { viewModel.toggleDrawer() },
                shape = CircleShape,
                color = StudioGlass.copy(alpha = if (state.hudVisible) 0.85f else 0.45f),
                border = BorderStroke(
                    1.dp,
                    NeonCyan.copy(alpha = if (state.hudVisible) 0.55f else 0.25f)
                ),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(top = 12.dp, end = 16.dp)
                    .size(48.dp)
                    .testTag("interface_brand_logo")
            ) {
                Box(
                    modifier = Modifier.padding(8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_brand_logo),
                        contentDescription = stringResource(R.string.app_name),
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }

        // 5. Status Toast Banner
        AnimatedVisibility(
            visible = state.statusMessage != null && !state.showLaunchOverlay,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(top = 68.dp, start = 20.dp, end = 20.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = StudioGlass,
                border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.45f))
            ) {
                Text(
                    text = state.statusMessage.orEmpty(),
                    style = MaterialTheme.typography.labelSmall,
                    color = StarlightText,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                )
            }
        }

        // 6. Floating Bottom Studio HUD
        StudioHud(
            state = state,
            onSelectSynth = { viewModel.startDemoSynth() },
            onCycleSynthTrack = { viewModel.cycleDemoTrack(1) },
            onPickFiles = { filePickerLauncher.launch(arrayOf("audio/*")) },
            onSelectMic = { requestMicOrStart() },
            onPrevTrack = { viewModel.prevTrack() },
            onPlayPause = { viewModel.togglePlayPause() },
            onNextTrack = { viewModel.nextTrack() },
            onSeekTo = { viewModel.seekTo(it) },
            onVolumeChange = { viewModel.setVolume(it) },
            onPrevPreset = { viewModel.prevPreset() },
            onNextPreset = { viewModel.nextPreset() },
            onRandomPreset = { viewModel.randomPreset() },
            onMashupPreset = { viewModel.mashupPreset() },
            onToggleLock = { viewModel.togglePresetLock() },
            onToggleDrawer = { viewModel.toggleDrawer() },
            onToggleOsd = { viewModel.toggleOsd() },
            onOpenHelp = { viewModel.toggleHelp(true) },
            modifier = Modifier.align(Alignment.BottomCenter)
        )

        // 7. Front Loading / Welcome Screen with Logo
        if (state.showLaunchOverlay) {
            LaunchOverlay(
                onLaunchSynth = { viewModel.startDemoSynth() },
                onLaunchFiles = {
                    viewModel.dismissLaunchOverlay()
                    filePickerLauncher.launch(arrayOf("audio/*"))
                },
                onLaunchMic = { requestMicOrStart() },
                onDismissToPreview = { viewModel.dismissLaunchOverlay() }
            )
        }

        // 8. Preset Browser / Playlist / Live Tweaker Sheet
        if (state.drawerOpen) {
            PresetBrowserSheet(
                state = state,
                onDismiss = { viewModel.toggleDrawer(false) },
                onSelectTab = { viewModel.selectDrawerTab(it) },
                onSearchChange = { viewModel.updateSearchQuery(it) },
                onSelectPreset = { viewModel.selectPreset(it) },
                onDeleteCustomPreset = { viewModel.deleteCustomPreset(it) },
                onAddFiles = { filePickerLauncher.launch(arrayOf("audio/*")) },
                onPlayTrack = { viewModel.playPlaylistTrack(it) },
                onRemoveTrack = { viewModel.removePlaylistTrack(it) },
                onTweak = { viewModel.updateTweak(it) },
                onOpenSaveDialog = { viewModel.openSavePresetDialog() }
            )
        }

        // 9. Save Custom Preset Dialog
        if (state.showSavePresetDialog) {
            val baseName = state.activeParams?.name?.substringBefore("—")?.trim() ?: "Custom"
            SavePresetDialog(
                initialName = "Custom — $baseName Remix",
                onDismiss = { viewModel.dismissSavePresetDialog() },
                onConfirm = { viewModel.saveCurrentAsCustomPreset(it) }
            )
        }

        // 10. Help & Gesture Guide Dialog
        if (state.showHelpDialog) {
            HelpDialog(onDismiss = { viewModel.toggleHelp(false) })
        }
    }
}
