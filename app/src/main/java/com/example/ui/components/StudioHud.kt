package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.NavigateBefore
import androidx.compose.material.icons.automirrored.rounded.NavigateNext
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AudioSourceMode
import com.example.model.VisualizerUiState
import com.example.ui.theme.ElectricMagenta
import com.example.ui.theme.MintPulse
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.SolarCoral
import com.example.ui.theme.StarlightText
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioGlass

@Composable
fun MilkDropOsd(
    state: VisualizerUiState,
    modifier: Modifier = Modifier
) {
    val presetName = state.mashupTitleOverride
        ?: state.presets.getOrNull(state.currentPresetIndex)?.name
        ?: "Geiss — Cosmic Feedback"

    val subText = when (state.audioMode) {
        AudioSourceMode.SYNTH -> {
            val pausedTag = if (!state.isPlaying) " (Paused)" else ""
            "Demo Synth • ${state.demoTrack.title} (${state.demoTrack.bpm} BPM)$pausedTag"
        }
        AudioSourceMode.FILE -> {
            val title = state.playlist.getOrNull(state.currentTrackIndex)?.title ?: "Local Track"
            val pausedTag = if (!state.isPlaying) " (Paused)" else ""
            "Local File • $title$pausedTag"
        }
        AudioSourceMode.MIC -> "Live Microphone / Line-In"
        AudioSourceMode.IDLE -> stringResource(R.string.osd_idle_sub)
    }

    AnimatedVisibility(
        visible = state.osdVisible && !state.showLaunchOverlay,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = presetName,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = StarlightText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (state.presetLocked) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = SolarCoral.copy(alpha = 0.28f),
                        border = BorderStroke(1.dp, SolarCoral.copy(alpha = 0.7f))
                    ) {
                        Text(
                            text = stringResource(R.string.osd_locked),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFFFD7DF),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            Text(
                text = subText,
                style = MaterialTheme.typography.labelSmall,
                color = StarlightText.copy(alpha = 0.82f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            // Compact live B/M/T audio energy bars
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(top = 2.dp)
            ) {
                EnergyMiniBar("B", state.telemetry.bass, NeonCyan)
                EnergyMiniBar("M", state.telemetry.mid, ElectricMagenta)
                EnergyMiniBar("T", state.telemetry.treb, MintPulse)
            }
        }
    }
}

@Composable
private fun EnergyMiniBar(label: String, value: Float, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MutedSlate
        )
        Box(
            modifier = Modifier
                .width(34.dp)
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(Color.White.copy(alpha = 0.14f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(value.coerceIn(0.04f, 1f))
                    .height(4.dp)
                    .background(color)
            )
        }
    }
}

@Composable
fun StudioHud(
    state: VisualizerUiState,
    onSelectSynth: () -> Unit,
    onCycleSynthTrack: () -> Unit,
    onPickFiles: () -> Unit,
    onSelectMic: () -> Unit,
    onPrevTrack: () -> Unit,
    onPlayPause: () -> Unit,
    onNextTrack: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onVolumeChange: (Float) -> Unit,
    onPrevPreset: () -> Unit,
    onNextPreset: () -> Unit,
    onRandomPreset: () -> Unit,
    onMashupPreset: () -> Unit,
    onToggleLock: () -> Unit,
    onToggleDrawer: () -> Unit,
    onToggleOsd: () -> Unit,
    onOpenHelp: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = state.hudVisible && !state.showLaunchOverlay,
        enter = fadeIn() + slideInVertically { it / 2 },
        exit = fadeOut() + slideOutVertically { it / 2 },
        modifier = modifier
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = StudioGlass,
            border = BorderStroke(1.dp, StudioBorder),
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Row 1: Audio Sources + Volume
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HudPillButton(
                        label = "Synth",
                        icon = Icons.Rounded.GraphicEq,
                        active = state.audioMode == AudioSourceMode.SYNTH,
                        testTag = "hud_synth_button",
                        onClick = onSelectSynth
                    )
                    if (state.audioMode == AudioSourceMode.SYNTH) {
                        HudPillButton(
                            label = "${state.demoTrack.index + 1}. ${state.demoTrack.title}",
                            icon = null,
                            active = false,
                            testTag = "hud_cycle_synth_button",
                            onClick = onCycleSynthTrack
                        )
                    }
                    HudPillButton(
                        label = "+ Files",
                        icon = Icons.Rounded.FolderOpen,
                        active = state.audioMode == AudioSourceMode.FILE,
                        testTag = "hud_files_button",
                        onClick = onPickFiles
                    )
                    HudPillButton(
                        label = "Mic",
                        icon = Icons.Rounded.Mic,
                        active = state.audioMode == AudioSourceMode.MIC,
                        testTag = "hud_mic_button",
                        onClick = onSelectMic
                    )
                }

                // Row 2: Transport + Seek + Volume
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(
                        onClick = onPrevTrack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("prev_track_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipPrevious,
                            contentDescription = stringResource(R.string.cd_prev_track),
                            tint = StarlightText
                        )
                    }
                    IconButton(
                        onClick = onPlayPause,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("play_pause_button")
                    ) {
                        Icon(
                            imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = stringResource(R.string.cd_play_pause),
                            tint = NeonCyan
                        )
                    }
                    IconButton(
                        onClick = onNextTrack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("next_track_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipNext,
                            contentDescription = stringResource(R.string.cd_next_track),
                            tint = StarlightText
                        )
                    }

                    val hasSeek = state.audioMode == AudioSourceMode.FILE && state.durationMs > 0L
                    Text(
                        text = if (hasSeek) formatTimeMs(state.currentPositionMs) else if (state.audioMode == AudioSourceMode.IDLE) "0:00" else "LIVE",
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedSlate
                    )
                    Slider(
                        value = if (hasSeek) {
                            (state.currentPositionMs.toFloat() / state.durationMs.toFloat()).coerceIn(0f, 1f)
                        } else 0f,
                        onValueChange = { frac ->
                            if (hasSeek) onSeekTo((frac * state.durationMs).toLong())
                        },
                        enabled = hasSeek,
                        colors = SliderDefaults.colors(
                            thumbColor = NeonCyan,
                            activeTrackColor = NeonCyan,
                            inactiveTrackColor = Color.White.copy(alpha = 0.16f)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("seek_slider")
                    )
                    Text(
                        text = if (hasSeek) formatTimeMs(state.durationMs) else "∞",
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedSlate
                    )

                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = null,
                        tint = MutedSlate,
                        modifier = Modifier.size(18.dp)
                    )
                    Slider(
                        value = state.volume,
                        onValueChange = onVolumeChange,
                        colors = SliderDefaults.colors(
                            thumbColor = NeonCyan,
                            activeTrackColor = NeonCyan,
                            inactiveTrackColor = Color.White.copy(alpha = 0.16f)
                        ),
                        modifier = Modifier
                            .width(72.dp)
                            .testTag("volume_slider")
                    )
                }

                // Row 3: Preset Actions & Drawer
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HudPillButton(
                        label = "Prev",
                        icon = Icons.AutoMirrored.Rounded.NavigateBefore,
                        active = false,
                        testTag = "prev_preset_button",
                        onClick = onPrevPreset
                    )
                    HudPillButton(
                        label = "Next",
                        icon = Icons.AutoMirrored.Rounded.NavigateNext,
                        active = false,
                        testTag = "next_preset_button",
                        onClick = onNextPreset
                    )
                    HudPillButton(
                        label = "Random",
                        icon = Icons.Rounded.Shuffle,
                        active = false,
                        testTag = "random_preset_button",
                        onClick = onRandomPreset
                    )
                    HudPillButton(
                        label = "Mashup",
                        icon = Icons.Rounded.AutoAwesome,
                        active = state.mashupTitleOverride != null,
                        testTag = "mashup_preset_button",
                        onClick = onMashupPreset
                    )
                    HudPillButton(
                        label = if (state.presetLocked) "Locked" else "Auto",
                        icon = if (state.presetLocked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                        active = state.presetLocked,
                        warnColor = state.presetLocked,
                        testTag = "lock_preset_button",
                        onClick = onToggleLock
                    )
                    HudPillButton(
                        label = "Studio",
                        icon = Icons.Rounded.Tune,
                        active = state.drawerOpen,
                        testTag = "open_studio_drawer_button",
                        onClick = onToggleDrawer
                    )
                    IconButton(
                        onClick = onToggleOsd,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("toggle_osd_button")
                    ) {
                        Icon(
                            imageVector = if (state.osdVisible) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                            contentDescription = stringResource(R.string.cd_toggle_osd),
                            tint = if (state.osdVisible) NeonCyan else MutedSlate
                        )
                    }
                    IconButton(
                        onClick = onOpenHelp,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("open_help_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.HelpOutline,
                            contentDescription = stringResource(R.string.cd_help),
                            tint = MutedSlate
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HudPillButton(
    label: String,
    icon: ImageVector?,
    active: Boolean,
    warnColor: Boolean = false,
    testTag: String,
    onClick: () -> Unit
) {
    val accent = if (warnColor) SolarCoral else NeonCyan
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (active) accent.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.06f),
        border = BorderStroke(
            width = 1.dp,
            color = if (active) accent.copy(alpha = 0.7f) else StudioBorder
        ),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = if (active) accent else StarlightText,
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (active) accent else StarlightText,
                maxLines = 1
            )
        }
    }
}

private fun formatTimeMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val m = totalSec / 60L
    val s = totalSec % 60L
    return "$m:${if (s < 10L) "0" else ""}$s"
}
