package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AudioSourceMode
import com.example.model.DrawerTab
import com.example.model.VisualizerPreset
import com.example.model.VisualizerUiState
import com.example.ui.theme.DeepSpaceSurface
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SolarCoral
import com.example.ui.theme.StarlightText
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioElevated
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PresetBrowserSheet(
    state: VisualizerUiState,
    onDismiss: () -> Unit,
    onSelectTab: (DrawerTab) -> Unit,
    onSearchChange: (String) -> Unit,
    onSelectPreset: (Int) -> Unit,
    onDeleteCustomPreset: (String) -> Unit,
    onAddFiles: () -> Unit,
    onPlayTrack: (Int) -> Unit,
    onRemoveTrack: (Int) -> Unit,
    onTweak: ((VisualizerPreset) -> VisualizerPreset) -> Unit,
    onOpenSaveDialog: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = DeepSpaceSurface,
        contentColor = StarlightText,
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.76f)
                .widthIn(max = 600.dp)
                .align(Alignment.CenterHorizontally)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 8.dp, top = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_brand_logo),
                        contentDescription = stringResource(R.string.app_name),
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(28.dp)
                    )
                    Text(
                        text = "MilkDrop Studio Browser",
                        style = MaterialTheme.typography.titleMedium,
                        color = StarlightText
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cd_close),
                        tint = MutedSlate
                    )
                }
            }

            val tabs = listOf(
                DrawerTab.PRESETS to "Presets (${state.presets.size})",
                DrawerTab.PLAYLIST to "Playlist (${state.playlist.size})",
                DrawerTab.TWEAKER to "Tweaker"
            )
            val selectedTabIdx = DrawerTab.entries.indexOf(state.activeDrawerTab)

            TabRow(
                selectedTabIndex = selectedTabIdx,
                containerColor = Color.Transparent,
                contentColor = NeonCyan,
                indicator = { tabPositions ->
                    TabRowDefaults.SecondaryIndicator(
                        modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTabIdx]),
                        color = NeonCyan
                    )
                }
            ) {
                tabs.forEach { (tab, label) ->
                    Tab(
                        selected = state.activeDrawerTab == tab,
                        onClick = { onSelectTab(tab) },
                        text = {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1
                            )
                        },
                        selectedContentColor = NeonCyan,
                        unselectedContentColor = MutedSlate
                    )
                }
            }

            when (state.activeDrawerTab) {
                DrawerTab.PRESETS -> PresetsTabContent(
                    state = state,
                    onSearchChange = onSearchChange,
                    onSelectPreset = onSelectPreset,
                    onDeleteCustomPreset = onDeleteCustomPreset
                )
                DrawerTab.PLAYLIST -> PlaylistTabContent(
                    state = state,
                    onAddFiles = onAddFiles,
                    onPlayTrack = onPlayTrack,
                    onRemoveTrack = onRemoveTrack
                )
                DrawerTab.TWEAKER -> TweakerTabContent(
                    preset = state.activeParams,
                    onTweak = onTweak,
                    onOpenSaveDialog = onOpenSaveDialog
                )
            }
        }
    }
}

@Composable
private fun PresetsTabContent(
    state: VisualizerUiState,
    onSearchChange: (String) -> Unit,
    onSelectPreset: (Int) -> Unit,
    onDeleteCustomPreset: (String) -> Unit
) {
    val query = state.presetSearchQuery.trim().lowercase(Locale.US)
    val filtered = remember(state.presets, query) {
        state.presets.mapIndexed { idx, p -> idx to p }
            .filter { (_, p) -> query.isEmpty() || p.name.lowercase(Locale.US).contains(query) }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        OutlinedTextField(
            value = state.presetSearchQuery,
            onValueChange = onSearchChange,
            singleLine = true,
            leadingIcon = {
                Icon(imageVector = Icons.Rounded.Search, contentDescription = null, tint = MutedSlate)
            },
            placeholder = {
                Text("Search ${state.presets.size} presets...", color = MutedSlate)
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = NeonCyan,
                unfocusedBorderColor = StudioBorder,
                focusedTextColor = StarlightText,
                unfocusedTextColor = StarlightText
            ),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("preset_search_input")
        )

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            itemsIndexed(filtered, key = { _, pair -> pair.second.id }) { _, (index, preset) ->
                val isSelected = index == state.currentPresetIndex && state.mashupTitleOverride == null
                Surface(
                    onClick = { onSelectPreset(index) },
                    shape = RoundedCornerShape(12.dp),
                    color = if (isSelected) NeonCyan.copy(alpha = 0.14f) else StudioElevated.copy(alpha = 0.6f),
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (isSelected) NeonCyan.copy(alpha = 0.55f) else Color.Transparent
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("preset_item_$index")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = preset.name,
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = StarlightText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = preset.author,
                                style = MaterialTheme.typography.labelSmall,
                                color = MutedSlate
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = Color.White.copy(alpha = 0.08f)
                            ) {
                                Text(
                                    text = if (preset.kaleido >= 2) "${preset.kaleido}x" else "free",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = NeonCyan,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }
                            if (preset.isCustom) {
                                IconButton(
                                    onClick = { onDeleteCustomPreset(preset.id) },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = stringResource(R.string.delete),
                                        tint = SolarCoral
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlaylistTabContent(
    state: VisualizerUiState,
    onAddFiles: () -> Unit,
    onPlayTrack: (Int) -> Unit,
    onRemoveTrack: (Int) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Button(
            onClick = onAddFiles,
            colors = ButtonDefaults.buttonColors(
                containerColor = NeonCyan,
                contentColor = ObsidianBg
            ),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("playlist_add_files_button")
        ) {
            Icon(imageVector = Icons.Rounded.Add, contentDescription = null)
            Spacer(modifier = Modifier.size(6.dp))
            Text("Add Audio Files", style = MaterialTheme.typography.labelLarge)
        }

        if (state.playlist.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 36.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.MusicNote,
                    contentDescription = null,
                    tint = MutedSlate,
                    modifier = Modifier.size(42.dp)
                )
                Text(
                    text = "No local audio tracks loaded yet",
                    style = MaterialTheme.typography.titleMedium,
                    color = StarlightText
                )
                Text(
                    text = "Tap Add Audio Files to pick MP3, WAV, OGG, or FLAC tracks from your device.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MutedSlate
                )
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                itemsIndexed(state.playlist, key = { _, tr -> tr.id }) { idx, track ->
                    val active = state.audioMode == AudioSourceMode.FILE && idx == state.currentTrackIndex
                    Surface(
                        onClick = { onPlayTrack(idx) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (active) NeonCyan.copy(alpha = 0.14f) else StudioElevated.copy(alpha = 0.6f),
                        border = BorderStroke(
                            1.dp,
                            if (active) NeonCyan.copy(alpha = 0.55f) else Color.Transparent
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${idx + 1}. ${track.title}",
                                style = MaterialTheme.typography.bodyLarge,
                                color = if (active) NeonCyan else StarlightText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { onRemoveTrack(idx) },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = stringResource(R.string.delete),
                                    tint = MutedSlate
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TweakerTabContent(
    preset: VisualizerPreset?,
    onTweak: ((VisualizerPreset) -> VisualizerPreset) -> Unit,
    onOpenSaveDialog: () -> Unit
) {
    if (preset == null) return

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        TweakSlider("Zoom Speed", preset.zoom, 0.94f..1.08f, 3) { v ->
            onTweak { it.copy(zoom = v) }
        }
        TweakSlider("Rotation", preset.rot, -0.05f..0.05f, 3) { v ->
            onTweak { it.copy(rot = v) }
        }
        TweakSlider("Warp Intensity", preset.warpAmt, 0.0f..0.06f, 3) { v ->
            onTweak { it.copy(warpAmt = v) }
        }
        TweakIntSlider("Warp Equation (0-5)", preset.warpMode, 0..5) { v ->
            onTweak { it.copy(warpMode = v) }
        }
        TweakIntSlider("Kaleidoscope Folds", preset.kaleido, 0..12) { v ->
            onTweak { it.copy(kaleido = v) }
        }
        TweakSlider("Trail Decay", preset.decay, 0.92f..0.992f, 3) { v ->
            onTweak { it.copy(decay = v) }
        }
        TweakSlider("Hue Cycle Speed", preset.hueShift, 0.0f..0.02f, 4) { v ->
            onTweak { it.copy(hueShift = v) }
        }
        TweakSlider("Chromatic Split", preset.chroma, 0.0f..0.025f, 3) { v ->
            onTweak { it.copy(chroma = v) }
        }
        TweakSlider("Bloom Glow", preset.glow, 0.0f..1.2f, 2) { v ->
            onTweak { it.copy(glow = v) }
        }
        TweakIntSlider("Waveform Mode (0-5)", preset.waveMode, 0..5) { v ->
            onTweak { it.copy(waveMode = v) }
        }
        TweakSlider("Waveform Size", preset.waveScale, 0.1f..0.7f, 2) { v ->
            onTweak { it.copy(waveScale = v) }
        }
        TweakSlider("Beat Kick Zoom", preset.beatZoom, -0.05f..0.08f, 3) { v ->
            onTweak { it.copy(beatZoom = v) }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Button(
            onClick = onOpenSaveDialog,
            colors = ButtonDefaults.buttonColors(
                containerColor = NeonCyan,
                contentColor = ObsidianBg
            ),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("save_custom_preset_button")
        ) {
            Icon(imageVector = Icons.Rounded.Save, contentDescription = null)
            Spacer(modifier = Modifier.size(6.dp))
            Text("Save as Preset", style = MaterialTheme.typography.labelLarge)
        }
        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
private fun TweakSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    decimals: Int,
    onValueChange: (Float) -> Unit
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = label, style = MaterialTheme.typography.bodyMedium, color = MutedSlate)
            Text(
                text = String.format(Locale.US, "%.${decimals}f", value),
                style = MaterialTheme.typography.labelSmall,
                color = NeonCyan
            )
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = NeonCyan,
                activeTrackColor = NeonCyan,
                inactiveTrackColor = Color.White.copy(alpha = 0.15f)
            )
        )
    }
}

@Composable
private fun TweakIntSlider(
    label: String,
    value: Int,
    range: IntRange,
    onValueChange: (Int) -> Unit
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = label, style = MaterialTheme.typography.bodyMedium, color = MutedSlate)
            Text(
                text = value.toString(),
                style = MaterialTheme.typography.labelSmall,
                color = NeonCyan
            )
        }
        Slider(
            value = value.coerceIn(range.first, range.last).toFloat(),
            onValueChange = { onValueChange(it.roundToInt().coerceIn(range.first, range.last)) },
            valueRange = range.first.toFloat()..range.last.toFloat(),
            steps = (range.last - range.first - 1).coerceAtLeast(0),
            colors = SliderDefaults.colors(
                thumbColor = NeonCyan,
                activeTrackColor = NeonCyan,
                inactiveTrackColor = Color.White.copy(alpha = 0.15f)
            )
        )
    }
}

@Composable
fun SavePresetDialog(
    initialName: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var text by remember(initialName) { mutableStateOf(initialName) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DeepSpaceSurface,
        titleContentColor = StarlightText,
        textContentColor = StarlightText,
        title = {
            Text(
                text = stringResource(R.string.save_preset_dialog_title),
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                singleLine = true,
                label = { Text(stringResource(R.string.save_preset_hint)) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = NeonCyan,
                    unfocusedBorderColor = StudioBorder,
                    focusedTextColor = StarlightText,
                    unfocusedTextColor = StarlightText
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("save_preset_name_input")
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(text) },
                enabled = text.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = NeonCyan,
                    contentColor = ObsidianBg
                )
            ) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel), color = MutedSlate)
            }
        }
    )
}
