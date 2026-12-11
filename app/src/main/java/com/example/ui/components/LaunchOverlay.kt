package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.ElectricMagenta
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.StarlightText
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioGlass

@Composable
fun LaunchOverlay(
    onLaunchSynth: () -> Unit,
    onLaunchFiles: () -> Unit,
    onLaunchMic: () -> Unit,
    onDismissToPreview: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        Color(0x88101426),
                        Color(0xDD05060B)
                    )
                )
            )
            .safeDrawingPadding()
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 580.dp)
                .fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = StudioGlass,
            border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.28f)),
            tonalElevation = 8.dp
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(76.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    listOf(
                                        NeonCyan.copy(alpha = 0.24f),
                                        Color(0xFF040714)
                                    )
                                )
                            )
                            .border(1.5.dp, NeonCyan.copy(alpha = 0.55f), CircleShape)
                            .padding(10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_brand_logo),
                            contentDescription = stringResource(R.string.app_name),
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("launch_brand_logo")
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.headlineMedium,
                            color = StarlightText
                        )
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = NeonCyan.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.40f))
                        ) {
                            Text(
                                text = stringResource(R.string.engine_badge),
                                style = MaterialTheme.typography.labelSmall,
                                color = NeonCyan,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                Text(
                    text = stringResource(R.string.launch_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MutedSlate
                )

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SourceLaunchCard(
                        icon = Icons.Rounded.PlayArrow,
                        title = stringResource(R.string.launch_synth_title),
                        description = stringResource(R.string.launch_synth_desc),
                        highlighted = true,
                        testTag = "launch_synth_button",
                        onClick = onLaunchSynth
                    )
                    SourceLaunchCard(
                        icon = Icons.Rounded.AudioFile,
                        title = stringResource(R.string.launch_files_title),
                        description = stringResource(R.string.launch_files_desc),
                        highlighted = false,
                        testTag = "launch_files_button",
                        onClick = onLaunchFiles
                    )
                    SourceLaunchCard(
                        icon = Icons.Rounded.Mic,
                        title = stringResource(R.string.launch_mic_title),
                        description = stringResource(R.string.launch_mic_desc),
                        highlighted = false,
                        testTag = "launch_mic_button",
                        onClick = onLaunchMic
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            width = 1.dp,
                            color = StudioBorder,
                            shape = RoundedCornerShape(14.dp)
                        )
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = null,
                        tint = ElectricMagenta,
                        modifier = Modifier.size(22.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Touch Gestures",
                            style = MaterialTheme.typography.labelLarge,
                            color = StarlightText
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Swipe left/right to morph presets • Double-tap for Mashup • Single-tap to toggle controls",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MutedSlate
                        )
                    }
                }

                Surface(
                    onClick = onDismissToPreview,
                    shape = RoundedCornerShape(12.dp),
                    color = Color.Transparent,
                    modifier = Modifier
                        .align(Alignment.End)
                        .testTag("dismiss_launch_button")
                ) {
                    Text(
                        text = "Continue in Idle Preview",
                        style = MaterialTheme.typography.labelLarge,
                        color = NeonCyan,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SourceLaunchCard(
    icon: ImageVector,
    title: String,
    description: String,
    highlighted: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val bgBrush = if (highlighted) {
        Brush.linearGradient(
            listOf(
                NeonCyan.copy(alpha = 0.20f),
                ElectricMagenta.copy(alpha = 0.14f)
            )
        )
    } else {
        Brush.linearGradient(
            listOf(
                Color.White.copy(alpha = 0.04f),
                Color.White.copy(alpha = 0.03f)
            )
        )
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = Color.Transparent,
        border = BorderStroke(
            width = 1.dp,
            color = if (highlighted) NeonCyan.copy(alpha = 0.55f) else StudioBorder
        ),
        modifier = Modifier
            .fillMaxWidth()
            .background(bgBrush, RoundedCornerShape(14.dp))
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (highlighted) NeonCyan.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.08f),
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = if (highlighted) NeonCyan else StarlightText,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = StarlightText
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MutedSlate
                )
            }
        }
    }
}
