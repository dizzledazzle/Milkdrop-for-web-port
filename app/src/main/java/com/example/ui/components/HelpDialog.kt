package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.DeepSpaceSurface
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.StarlightText

@Composable
fun HelpDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DeepSpaceSurface,
        titleContentColor = StarlightText,
        textContentColor = StarlightText,
        title = {
            Text(
                text = "Controls & Studio Tips",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                HelpRow("Tap Canvas", "Show or hide the floating studio controls")
                HelpRow("Double-Tap", "Generate a live Preset Mashup")
                HelpRow("Swipe Left / Right", "Transition to next or previous preset")
                HelpRow("Demo Synth", "3 built-in procedural tracks (128, 138, 92 BPM)")
                HelpRow("+ Files", "Play local MP3, WAV, OGG, or FLAC playlists")
                HelpRow("Studio Tweaker", "Edit warp, kaleidoscope, decay, glow & save presets")
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(
                    containerColor = NeonCyan,
                    contentColor = ObsidianBg
                )
            ) {
                Text("Got it")
            }
        }
    )
}

@Composable
private fun HelpRow(gesture: String, description: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = gesture,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = NeonCyan,
            modifier = Modifier.weight(0.42f)
        )
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = MutedSlate,
            modifier = Modifier.weight(0.58f)
        )
    }
}
