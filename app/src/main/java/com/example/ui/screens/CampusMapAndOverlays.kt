package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.model.CampusZone
import com.example.model.EmoteType
import com.example.model.MiniGameType
import com.example.model.QuickMessages
import com.example.model.SchoolCharacters
import com.example.ui.theme.CoralTertiary
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.IndigoBright
import com.example.ui.theme.MarigoldSecondary
import com.example.viewmodel.InteractionModalData
import com.example.viewmodel.SchoolUiState

@Composable
fun MiniMapCorner(
    state: SchoolUiState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .size(118.dp)
            .clickable { onClick() }
            .testTag("minimap_corner"),
        shape = RoundedCornerShape(16.dp),
        color = Color(0xCC0F172A)
    ) {
        Box(modifier = Modifier.fillMaxSize().padding(6.dp)) {
            CampusMapCanvas(
                zones = state.zones.filter { it.floor == state.snapshot.floorLevel || it.floor == 0 },
                localX = state.snapshot.x,
                localZ = state.snapshot.z,
                remotePlayers = state.roomState.players.filter { it.playerId != state.localPlayerId }
                    .map { it.x to it.z },
                modifier = Modifier.fillMaxSize()
            )
            Text(
                text = when (state.snapshot.floorLevel) {
                    0 -> "G"
                    1 -> "1F"
                    2 -> "2F"
                    else -> "TERRACE"
                },
                style = MaterialTheme.typography.labelMedium,
                color = Color.White,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .background(Color(0x99000000), RoundedCornerShape(6.dp))
                    .padding(horizontal = 5.dp, vertical = 2.dp)
            )
        }
    }
}

@Composable
fun CampusMapCanvas(
    zones: List<CampusZone>,
    localX: Float,
    localZ: Float,
    remotePlayers: List<Pair<Float, Float>>,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val minWorldX = -52f
        val maxWorldX = 72f
        val minWorldZ = -28f
        val maxWorldZ = 64f
        val spanX = maxWorldX - minWorldX
        val spanZ = maxWorldZ - minWorldZ

        fun mapX(wx: Float): Float = ((wx - minWorldX) / spanX).coerceIn(0f, 1f) * size.width
        fun mapZ(wz: Float): Float = ((wz - minWorldZ) / spanZ).coerceIn(0f, 1f) * size.height

        drawRect(color = Color(0xFF1E3A2F))

        zones.forEach { z ->
            val x0 = mapX(z.minX)
            val x1 = mapX(z.maxX)
            val y0 = mapZ(z.minZ)
            val y1 = mapZ(z.maxZ)
            drawRect(
                color = Color(z.mapColorHex).copy(alpha = 0.65f),
                topLeft = Offset(x0, y0),
                size = Size((x1 - x0).coerceAtLeast(3f), (y1 - y0).coerceAtLeast(3f))
            )
        }

        // Remote friends
        remotePlayers.forEach { (rx, rz) ->
            drawCircle(
                color = MarigoldSecondary,
                radius = 4.5f,
                center = Offset(mapX(rx), mapZ(rz))
            )
        }
        // Local player
        drawCircle(
            color = Color.White,
            radius = 7f,
            center = Offset(mapX(localX), mapZ(localZ))
        )
        drawCircle(
            color = CoralTertiary,
            radius = 4.5f,
            center = Offset(mapX(localX), mapZ(localZ))
        )
    }
}

@Composable
fun CampusMapModal(
    state: SchoolUiState,
    onFastTravel: (CampusZone) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedFloor by remember { mutableStateOf(state.snapshot.floorLevel) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = Color(0xF20F172A),
            tonalElevation = 8.dp
        ) {
            Column(
                modifier = Modifier.padding(16.dp).heightIn(max = 560.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("School Campus Map", style = MaterialTheme.typography.headlineMedium, color = Color.White)
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("close_map_modal")) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0 to "Ground", 1 to "1st Floor", 2 to "2nd Floor", 3 to "Terrace").forEach { (fl, lbl) ->
                        FilterChip(
                            selected = selectedFloor == fl,
                            onClick = { selectedFloor = fl },
                            label = { Text(lbl) }
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().height(190.dp)
                ) {
                    CampusMapCanvas(
                        zones = state.zones.filter { it.floor == selectedFloor || (selectedFloor == 0 && it.floor == 0) },
                        localX = state.snapshot.x,
                        localZ = state.snapshot.z,
                        remotePlayers = state.roomState.players.filter { it.playerId != state.localPlayerId }
                            .map { it.x to it.z },
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Text("Tap a campus area to walk/fast-travel there:", style = MaterialTheme.typography.bodyMedium, color = Color(0xFF94A3B8))
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val matching = state.zones.filter { it.floor == selectedFloor }
                    items(matching, key = { it.id }) { zone ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onFastTravel(zone) }
                                .testTag("map_zone_${zone.id}"),
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFF1E293B)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(Color(zone.mapColorHex))
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(zone.name, style = MaterialTheme.typography.titleMedium, color = Color.White)
                                }
                                Text("GO", style = MaterialTheme.typography.labelMedium, color = MarigoldSecondary)
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EmoteWheelOverlay(
    onSelectEmote: (EmoteType) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.padding(16.dp),
        shape = RoundedCornerShape(24.dp),
        color = Color(0xEB0F172A),
        tonalElevation = 8.dp
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Emotes", style = MaterialTheme.typography.titleLarge, color = Color.White)
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close Emotes", tint = Color.White)
                }
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                EmoteType.entries.forEach { emote ->
                    Button(
                        onClick = { onSelectEmote(emote) },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E293B)),
                        modifier = Modifier.testTag("emote_btn_${emote.id}")
                    ) {
                        Text("${emote.label} (${emote.badgeText})", color = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
fun ChatDrawerOverlay(
    state: SchoolUiState,
    onSendChat: (String) -> Unit,
    onToggleLocalMode: () -> Unit,
    onToggleMutePlayer: (String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    var inputText by remember { mutableStateOf("") }

    Surface(
        modifier = modifier.width(340.dp).heightIn(max = 380.dp),
        shape = RoundedCornerShape(20.dp),
        color = Color(0xEB0F172A),
        tonalElevation = 8.dp
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Room Chat", style = MaterialTheme.typography.titleMedium, color = Color.White)
                    FilterChip(
                        selected = state.isLocalChatMode,
                        onClick = onToggleLocalMode,
                        label = { Text(if (state.isLocalChatMode) "Local (15m)" else "Global") }
                    )
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "Close Chat", tint = Color.White)
                }
            }

            // Quick messages
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(QuickMessages.ALL) { qm ->
                    Surface(
                        modifier = Modifier.clickable { onSendChat(qm) },
                        shape = RoundedCornerShape(999.dp),
                        color = IndigoBright.copy(alpha = 0.28f)
                    ) {
                        Text(
                            text = qm,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (state.chatMessages.isEmpty()) {
                    item {
                        Text(
                            "No messages yet. Tap a quick message or say hi!",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFF94A3B8)
                        )
                    }
                } else {
                    items(state.chatMessages, key = { it.id }) { msg ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${if (msg.isLocal) "[Local] " else ""}${msg.characterName}: ${msg.text}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White,
                                modifier = Modifier.weight(1f)
                            )
                            if (msg.senderId != state.localPlayerId) {
                                IconButton(
                                    onClick = { onToggleMutePlayer(msg.senderId) },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.VolumeOff,
                                        contentDescription = "Mute Player",
                                        tint = Color(0xFF94A3B8),
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it.take(160) },
                    placeholder = { Text("Type message...") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = MarigoldSecondary,
                        unfocusedBorderColor = Color(0xFF475569)
                    ),
                    modifier = Modifier.weight(1f).testTag("chat_message_input")
                )
                IconButton(
                    onClick = {
                        if (inputText.isNotBlank()) {
                            onSendChat(inputText)
                            inputText = ""
                        }
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(CoralTertiary)
                        .testTag("chat_send_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send", tint = Color.White)
                }
            }
        }
    }
}

@Composable
fun MiniGameOverlay(
    state: SchoolUiState,
    onCricketSwing: () -> Unit,
    onBasketballShoot: () -> Unit,
    onQuizAnswer: (Int) -> Unit,
    onStopMiniGame: () -> Unit,
    modifier: Modifier = Modifier
) {
    val mg = state.miniGame
    if (mg.activeGame == MiniGameType.NONE) return

    Surface(
        modifier = modifier.width(320.dp),
        shape = RoundedCornerShape(20.dp),
        color = Color(0xEB0F172A),
        tonalElevation = 8.dp
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(mg.activeGame.label, style = MaterialTheme.typography.titleLarge, color = MarigoldSecondary)
                IconButton(onClick = onStopMiniGame, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "Exit Mini-Game", tint = Color.White)
                }
            }
            Text(mg.statusText, style = MaterialTheme.typography.bodyMedium, color = Color.White)

            when (mg.activeGame) {
                MiniGameType.CRICKET -> {
                    Text(
                        "Score: ${mg.score}/${mg.secondaryScore}  •  ${mg.roundInfo}",
                        style = MaterialTheme.typography.titleMedium,
                        color = EmeraldSuccess
                    )
                    LinearProgressIndicator(
                        progress = { mg.cricketTimingWindow },
                        modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(6.dp)),
                        color = if (kotlin.math.abs(mg.cricketTimingWindow - 0.5f) < 0.16f) EmeraldSuccess else MarigoldSecondary
                    )
                    if (!mg.isFinished) {
                        Button(
                            onClick = onCricketSwing,
                            colors = ButtonDefaults.buttonColors(containerColor = CoralTertiary),
                            modifier = Modifier.fillMaxWidth().testTag("cricket_swing_button")
                        ) {
                            Text("SWING BAT!")
                        }
                    }
                }
                MiniGameType.BASKETBALL -> {
                    Text(
                        "Points: ${mg.score}  •  Time: ${mg.timerSeconds}s",
                        style = MaterialTheme.typography.titleMedium,
                        color = EmeraldSuccess
                    )
                    LinearProgressIndicator(
                        progress = { mg.basketballPower },
                        modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(6.dp)),
                        color = if (kotlin.math.abs(mg.basketballPower - 0.52f) < 0.18f) EmeraldSuccess else CoralTertiary
                    )
                    if (!mg.isFinished) {
                        Button(
                            onClick = onBasketballShoot,
                            colors = ButtonDefaults.buttonColors(containerColor = CoralTertiary),
                            modifier = Modifier.fillMaxWidth().testTag("basketball_shoot_button")
                        ) {
                            Text("SHOOT HOOP!")
                        }
                    }
                }
                MiniGameType.RACE -> {
                    Text(
                        "Checkpoint: ${mg.raceCheckpoint}/${mg.raceTotalCheckpoints}  •  Time: ${mg.timerSeconds}s",
                        style = MaterialTheme.typography.titleMedium,
                        color = EmeraldSuccess
                    )
                }
                MiniGameType.QUIZ -> {
                    Text(
                        "${mg.roundInfo} • Score: ${mg.score} • ${mg.timerSeconds}s",
                        style = MaterialTheme.typography.labelMedium,
                        color = MarigoldSecondary
                    )
                    if (!mg.isFinished) {
                        Text(mg.quizQuestion, style = MaterialTheme.typography.titleMedium, color = Color.White)
                        mg.quizOptions.forEachIndexed { idx, opt ->
                            OutlinedButton(
                                onClick = { onQuizAnswer(idx) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(opt, color = Color.White)
                            }
                        }
                    }
                }
                MiniGameType.HIDE_AND_SEEK -> {
                    Text(
                        "Role: ${mg.hideSeekRole}  •  Time Left: ${mg.timerSeconds}s",
                        style = MaterialTheme.typography.titleMedium,
                        color = EmeraldSuccess
                    )
                }
                MiniGameType.NONE -> Unit
            }

            if (mg.isFinished && mg.winnerText.isNotBlank()) {
                Text(mg.winnerText, style = MaterialTheme.typography.titleMedium, color = MarigoldSecondary, fontWeight = FontWeight.Bold)
                Button(onClick = onStopMiniGame, modifier = Modifier.fillMaxWidth()) {
                    Text("Done")
                }
            }
        }
    }
}

@Composable
fun FriendsDrawerOverlay(
    state: SchoolUiState,
    onToggleMute: (String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.width(260.dp).heightIn(max = 320.dp),
        shape = RoundedCornerShape(18.dp),
        color = Color(0xEB0F172A)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Friends (${state.roomState.players.size}/7)", style = MaterialTheme.typography.titleMedium, color = Color.White)
                IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White)
                }
            }
            HorizontalDivider(color = Color(0xFF334155))
            state.roomState.players.forEach { p ->
                val char = SchoolCharacters.byId(p.characterId)
                val muted = state.mutedPlayerIds.contains(p.playerId)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(char.accentColor))
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text("${p.displayName} (${char.displayName})", style = MaterialTheme.typography.bodyMedium, color = Color.White)
                            Text("Floor ${if (p.floorLevel == 0) "G" else p.floorLevel.toString()}", style = MaterialTheme.typography.labelMedium, color = Color(0xFF94A3B8))
                        }
                    }
                    if (p.playerId != state.localPlayerId) {
                        IconButton(onClick = { onToggleMute(p.playerId) }, modifier = Modifier.size(32.dp)) {
                            Icon(
                                if (muted) Icons.AutoMirrored.Filled.VolumeOff else Icons.Default.VolumeUp,
                                contentDescription = "Mute",
                                tint = if (muted) CrimsonAlert else Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun InteractionInfoDialog(
    data: InteractionModalData,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(22.dp), color = Color(0xF50F172A)) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(data.title, style = MaterialTheme.typography.headlineMedium, color = MarigoldSecondary)
                Text(data.subtitle, style = MaterialTheme.typography.labelMedium, color = Color(0xFF94A3B8))
                HorizontalDivider(color = Color(0xFF334155))
                data.bodyLines.forEach { line ->
                    Text(line, style = MaterialTheme.typography.bodyLarge, color = Color.White)
                }
                Button(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                    Text("Close")
                }
            }
        }
    }
}

@Composable
fun PauseMenuDialog(
    onResume: () -> Unit,
    onHowToPlay: () -> Unit,
    onSettings: () -> Unit,
    onLeaveToLobby: () -> Unit,
    onMainMenu: () -> Unit
) {
    Dialog(onDismissRequest = onResume) {
        Surface(shape = RoundedCornerShape(24.dp), color = Color(0xF50F172A)) {
            Column(
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Game Paused", style = MaterialTheme.typography.headlineMedium, color = Color.White)
                Button(onClick = onResume, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                    Text("Resume")
                }
                OutlinedButton(onClick = onHowToPlay, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                    Text("How To Play", color = Color.White)
                }
                OutlinedButton(onClick = onSettings, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                    Text("Settings", color = Color.White)
                }
                OutlinedButton(onClick = onLeaveToLobby, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                    Text("Back to Lobby", color = MarigoldSecondary)
                }
                OutlinedButton(onClick = onMainMenu, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                    Text("Exit to Start Screen", color = CrimsonAlert)
                }
            }
        }
    }
}
