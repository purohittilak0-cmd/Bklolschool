package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.model.ConnectionStatus
import com.example.model.ControlMode
import com.example.model.GameSettings
import com.example.model.GraphicsQuality
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.MarigoldSecondary

@Composable
fun ConnectionStatusPill(
    status: ConnectionStatus,
    extraLabel: String? = null,
    modifier: Modifier = Modifier
) {
    val dotColor = when (status) {
        ConnectionStatus.CONNECTED -> EmeraldSuccess
        ConnectionStatus.CONNECTING -> MarigoldSecondary
        ConnectionStatus.DISCONNECTED -> CrimsonAlert
    }
    Surface(
        modifier = modifier.testTag("connection_status_pill"),
        shape = RoundedCornerShape(999.dp),
        color = Color(0xCC0F172A)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Spacer(modifier = Modifier.width(7.dp))
            Text(
                text = if (extraLabel != null) "${status.label} • $extraLabel" else status.label,
                style = MaterialTheme.typography.labelMedium,
                color = Color.White
            )
        }
    }
}

@Composable
fun HowToPlayDialog(onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("How To Play", style = MaterialTheme.typography.headlineMedium)
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("close_how_to_play")) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                }
                HorizontalDivider()
                Text("1. Create or Join a Room", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Tap PLAY to enter the Lobby. Host a LAN Room on Wi-Fi, connect to a multiplayer server URL, or explore the campus solo. Up to 7 friends can pick unique characters (Tilak, Shreedhar, Anuj, Chandan, Yuvraj, Ayan, Tejesvini).",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text("2. Controls (Mobile & Keyboard)", style = MaterialTheme.typography.titleMedium)
                Text(
                    "• Mobile: Use the left virtual joystick to move, drag anywhere on the screen to rotate the camera, and tap RUN, JUMP, INTERACT, EMOTE, or CHAT.\n• Keyboard: WASD to move, SHIFT to run, SPACE to jump, E to interact, T for chat, B for emotes, ESC to pause.",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text("3. Explore, Sit & Play Mini-Games", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Walk up stairs to explore all 3 floors and the rooftop terrace. Approach chairs, doors, blackboards, books, the canteen counter, the brass school bell, or the playground sports zones for Cricket, Basketball, Campus Race, School Quiz, and Hide & Seek.",
                    style = MaterialTheme.typography.bodyMedium
                )
                Button(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth().testTag("how_to_play_got_it")
                ) {
                    Text("Got It")
                }
            }
        }
    }
}

@Composable
fun AboutDialog(onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .heightIn(max = 480.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("About School Life RP", style = MaterialTheme.typography.headlineMedium)
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("close_about")) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                }
                HorizontalDivider()
                Text(
                    "SCHOOL LIFE RP is a 3D open-world multiplayer school roleplay game crafted for seven friends: Tilak, Shreedhar, Anuj, Chandan, Yuvraj, Ayan, and Tejesvini.",
                    style = MaterialTheme.typography.bodyLarge
                )
                Text(
                    "Explore Vidya Bhavan Campus across the Main Gate, Courtyard, 3-floor School Building, Classrooms, Canteen, Library, Principal's Office, Rooftop Terrace, Bus Bay, and Sports Playground.",
                    style = MaterialTheme.typography.bodyMedium
                )
                Button(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth().testTag("about_close_btn")
                ) {
                    Text("Close")
                }
            }
        }
    }
}

@Composable
fun SettingsDialog(
    settings: GameSettings,
    onSave: (GameSettings) -> Unit,
    onDismiss: () -> Unit
) {
    var draft by remember(settings) { mutableStateOf(settings) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .heightIn(max = 560.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Settings", style = MaterialTheme.typography.headlineMedium)
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("close_settings")) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                }
                HorizontalDivider()

                Text("Graphics Quality", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GraphicsQuality.entries.forEach { q ->
                        FilterChip(
                            selected = draft.graphicsQuality == q,
                            onClick = { draft = draft.copy(graphicsQuality = q) },
                            label = { Text(q.label) }
                        )
                    }
                }

                ToggleRow("Ground Shadows", draft.shadowsEnabled) {
                    draft = draft.copy(shadowsEnabled = it)
                }
                ToggleRow("Reduced Effects Mode", draft.reducedEffects) {
                    draft = draft.copy(reducedEffects = it)
                }
                ToggleRow("Low-Poly Geometry", draft.lowPolyMode) {
                    draft = draft.copy(lowPolyMode = it)
                }

                HorizontalDivider()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Audio", style = MaterialTheme.typography.titleMedium)
                    IconButton(onClick = { draft = draft.copy(muted = !draft.muted) }) {
                        Icon(
                            if (draft.muted) Icons.Default.VolumeOff else Icons.Default.VolumeUp,
                            contentDescription = "Mute Toggle"
                        )
                    }
                }
                SliderRow("Music Volume", draft.musicVolume) { draft = draft.copy(musicVolume = it) }
                SliderRow("SFX Volume", draft.sfxVolume) { draft = draft.copy(sfxVolume = it) }
                SliderRow("Ambient Volume", draft.ambientVolume) { draft = draft.copy(ambientVolume = it) }

                HorizontalDivider()
                Text("Camera & Controls", style = MaterialTheme.typography.titleMedium)
                SliderRow("Camera Sensitivity", draft.cameraSensitivity, 0.4f..2.0f) {
                    draft = draft.copy(cameraSensitivity = it)
                }
                SliderRow("Camera Distance", draft.cameraDistance, 4.5f..11.5f) {
                    draft = draft.copy(cameraDistance = it)
                }
                ToggleRow("Invert Camera Y", draft.invertCameraY) {
                    draft = draft.copy(invertCameraY = it)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ControlMode.entries.forEach { mode ->
                        FilterChip(
                            selected = draft.controlMode == mode,
                            onClick = { draft = draft.copy(controlMode = mode) },
                            label = { Text(mode.label) }
                        )
                    }
                }

                HorizontalDivider()
                Text("Interface & Network", style = MaterialTheme.typography.titleMedium)
                ToggleRow("Show Chat", draft.showChat) { draft = draft.copy(showChat = it) }
                ToggleRow("Show Minimap", draft.showMinimap) { draft = draft.copy(showMinimap = it) }
                SliderRow("HUD Scale", draft.hudScale, 0.8f..1.25f) {
                    draft = draft.copy(hudScale = it)
                }
                OutlinedTextField(
                    value = draft.serverUrl,
                    onValueChange = { draft = draft.copy(serverUrl = it) },
                    label = { Text("Multiplayer Server URL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("settings_server_url_input")
                )

                Button(
                    onClick = {
                        onSave(draft)
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    modifier = Modifier.fillMaxWidth().testTag("save_settings_button")
                ) {
                    Text("Save Settings")
                }
            }
        }
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun SliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float> = 0f..1f,
    onChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Text(String.format("%.2f", value), style = MaterialTheme.typography.labelMedium)
        }
        Slider(value = value, onValueChange = onChange, valueRange = range)
    }
}
