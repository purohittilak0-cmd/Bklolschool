package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.model.ControlMode
import com.example.model.SchoolCharacters
import com.example.ui.components.ConnectionStatusPill
import com.example.ui.theme.CoralTertiary
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.IndigoBright
import com.example.ui.theme.MarigoldSecondary
import com.example.viewmodel.SchoolUiState
import kotlin.math.roundToInt
import kotlin.math.sqrt

@Composable
fun GameplayHud(
    state: SchoolUiState,
    onJoystickMove: (Float, Float) -> Unit,
    onToggleRun: () -> Unit,
    onJump: () -> Unit,
    onInteract: () -> Unit,
    onStandUp: () -> Unit,
    onToggleEmotes: () -> Unit,
    onToggleChat: () -> Unit,
    onToggleMap: () -> Unit,
    onToggleFriends: () -> Unit,
    onOpenSettings: () -> Unit,
    onTogglePause: () -> Unit,
    onSendChat: (String) -> Unit,
    onToggleLocalChat: () -> Unit,
    onToggleMutePlayer: (String) -> Unit,
    onSelectEmote: (com.example.model.EmoteType) -> Unit,
    onFastTravel: (com.example.model.CampusZone) -> Unit,
    onCricketSwing: () -> Unit,
    onBasketballShoot: () -> Unit,
    onQuizAnswer: (Int) -> Unit,
    onStopMiniGame: () -> Unit
) {
    val density = LocalDensity.current
    val activeChar = remember(state.roomState.players, state.localPlayerId, state.selectedPreviewCharacterId) {
        val self = state.roomState.players.firstOrNull { it.playerId == state.localPlayerId }
        SchoolCharacters.byId(self?.characterId ?: state.selectedPreviewCharacterId)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // 1. 3D-Projected Overhead Nameplates & Emote Bubbles
        state.snapshot.overheadTags.forEach { tag ->
            val offsetX = (tag.screenX - with(density) { 45.dp.toPx() }).roundToInt()
            val offsetY = (tag.screenY - with(density) { 26.dp.toPx() }).roundToInt()
            Column(
                modifier = Modifier.offset { IntOffset(offsetX, offsetY) },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (tag.emoteBadge != null) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MarigoldSecondary
                    ) {
                        Text(
                            text = tag.emoteBadge,
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFF1E1B18),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (tag.isLocal) Color(0xBB1E3A8A) else Color(0xBB0F172A)
                ) {
                    Text(
                        text = tag.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
        }

        // 2. Main Safe-Area HUD Layer
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(12.dp)
        ) {
            // Top-Left: Character Name, Room Code, Connection Status, School Clock & Zone
            Column(
                modifier = Modifier.align(Alignment.TopStart),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xCC0F172A)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(11.dp)
                                .clip(CircleShape)
                                .background(activeChar.accentColor)
                        )
                        Column {
                            Text(
                                text = "${activeChar.displayName} • ${state.snapshot.currentZoneName}",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Room: ${state.roomState.roomCode.ifBlank { "SOLO" }}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MarigoldSecondary
                                )
                                Icon(
                                    Icons.Default.Schedule,
                                    contentDescription = null,
                                    tint = Color(0xFFCBD5E1),
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = "${state.schoolPeriod.timeText} (${state.schoolPeriod.label})",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color(0xFFCBD5E1)
                                )
                            }
                        }
                    }
                }

                ConnectionStatusPill(status = state.connectionStatus)
            }

            // Top-Right: Player Count, Friends, Map, Settings, Pause + Minimap
            Column(
                modifier = Modifier.align(Alignment.TopEnd),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color(0xCC0F172A)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        ) {
                            Icon(Icons.Default.Group, contentDescription = "Players", tint = MarigoldSecondary, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "${state.roomState.players.size}/7",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White
                            )
                        }
                        IconButton(onClick = onToggleFriends, modifier = Modifier.size(48.dp).testTag("hud_friends_button")) {
                            Icon(Icons.Default.Group, contentDescription = "Friends List", tint = Color.White)
                        }
                        IconButton(onClick = onToggleMap, modifier = Modifier.size(48.dp).testTag("hud_map_button")) {
                            Icon(Icons.Default.Map, contentDescription = "School Map", tint = Color.White)
                        }
                        IconButton(onClick = onOpenSettings, modifier = Modifier.size(48.dp).testTag("hud_settings_button")) {
                            Icon(Icons.Default.Settings, contentDescription = "Settings", tint = Color.White)
                        }
                        IconButton(onClick = onTogglePause, modifier = Modifier.size(48.dp).testTag("hud_pause_button")) {
                            Icon(Icons.Default.Pause, contentDescription = "Pause", tint = Color.White)
                        }
                    }
                }

                if (state.settings.showMinimap) {
                    MiniMapCorner(state = state, onClick = onToggleMap)
                }
            }

            // Active Mini-Game HUD (Left-Center)
            MiniGameOverlay(
                state = state,
                onCricketSwing = onCricketSwing,
                onBasketballShoot = onBasketballShoot,
                onQuizAnswer = onQuizAnswer,
                onStopMiniGame = onStopMiniGame,
                modifier = Modifier.align(Alignment.CenterStart)
            )

            // Side Friends Drawer
            if (state.showFriendsDrawer) {
                FriendsDrawerOverlay(
                    state = state,
                    onToggleMute = onToggleMutePlayer,
                    onDismiss = onToggleFriends,
                    modifier = Modifier.align(Alignment.CenterEnd)
                )
            }

            // Chat Drawer
            if (state.showChatDrawer && state.settings.showChat) {
                ChatDrawerOverlay(
                    state = state,
                    onSendChat = onSendChat,
                    onToggleLocalMode = onToggleLocalChat,
                    onToggleMutePlayer = onToggleMutePlayer,
                    onDismiss = onToggleChat,
                    modifier = Modifier.align(Alignment.BottomStart).padding(bottom = 132.dp)
                )
            }

            // Emote Wheel
            if (state.showEmoteWheel) {
                EmoteWheelOverlay(
                    onSelectEmote = onSelectEmote,
                    onDismiss = onToggleEmotes,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(bottom = 132.dp)
                )
            }

            // Bottom-Center: Contextual Interaction Prompt / Stand Up
            Column(
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (state.isSitting) {
                    Button(
                        onClick = onStandUp,
                        colors = ButtonDefaults.buttonColors(containerColor = MarigoldSecondary, contentColor = Color(0xFF1E1B18)),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.height(48.dp).testTag("stand_up_button")
                    ) {
                        Text("STAND UP", fontWeight = FontWeight.Bold)
                    }
                } else if (state.snapshot.nearestInteractable != null) {
                    val item = state.snapshot.nearestInteractable
                    val isKeyboard = state.settings.controlMode == ControlMode.DESKTOP_KEYBOARD
                    val prefix = if (isKeyboard) "[E] INTERACT" else "[INTERACT]"
                    Button(
                        onClick = onInteract,
                        colors = ButtonDefaults.buttonColors(containerColor = CoralTertiary, contentColor = Color.White),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.height(48.dp).testTag("contextual_interact_prompt")
                    ) {
                        Icon(Icons.Default.TouchApp, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("$prefix • ${item.actionVerb}: ${item.label}", fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Bottom-Left: Virtual Joystick (when not forced keyboard-only)
            if (state.settings.controlMode != ControlMode.DESKTOP_KEYBOARD) {
                VirtualJoystick(
                    onMove = onJoystickMove,
                    modifier = Modifier.align(Alignment.BottomStart).padding(6.dp)
                )
            }

            // Bottom-Right: Jump, Run, Interact, Emotes, Chat
            Row(
                modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.End) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (state.settings.showChat) {
                            ActionCircleButton(
                                icon = Icons.AutoMirrored.Filled.Chat,
                                label = "CHAT",
                                containerColor = Color(0xCC0F172A),
                                onClick = onToggleChat,
                                testTag = "hud_chat_button"
                            )
                        }
                        ActionCircleButton(
                            icon = Icons.Default.EmojiEmotions,
                            label = "EMOTE",
                            containerColor = Color(0xCC0F172A),
                            onClick = onToggleEmotes,
                            testTag = "hud_emote_button"
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ActionCircleButton(
                            icon = Icons.Default.DirectionsRun,
                            label = if (state.isRunning) "RUN ON" else "WALK",
                            containerColor = if (state.isRunning) EmeraldSuccess else Color(0xCC0F172A),
                            onClick = onToggleRun,
                            testTag = "hud_run_button"
                        )
                        ActionCircleButton(
                            icon = Icons.Default.TouchApp,
                            label = "USE",
                            containerColor = if (state.snapshot.nearestInteractable != null) CoralTertiary else Color(0x99334155),
                            onClick = onInteract,
                            testTag = "hud_interact_button"
                        )
                    }
                }

                // Large Jump Button
                Surface(
                    onClick = onJump,
                    shape = CircleShape,
                    color = IndigoBright,
                    modifier = Modifier.size(68.dp).testTag("hud_jump_button")
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(Icons.Default.ArrowUpward, contentDescription = "Jump", tint = Color.White)
                        Text("JUMP", style = MaterialTheme.typography.labelMedium, color = Color.White)
                    }
                }
            }
        }

        if (state.showMapModal) {
            CampusMapModal(
                state = state,
                onFastTravel = onFastTravel,
                onDismiss = onToggleMap
            )
        }
    }
}

@Composable
private fun ActionCircleButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    containerColor: Color,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        modifier = Modifier.size(width = 64.dp, height = 54.dp).testTag(testTag)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(20.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, color = Color.White, maxLines = 1)
        }
    }
}

@Composable
fun VirtualJoystick(
    onMove: (Float, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val outerRadiusDp = 56.dp
    val knobRadiusDp = 22.dp
    val maxDragPx = with(LocalDensity.current) { 36.dp.toPx() }
    var knobOffset by remember { mutableStateOf(Offset.Zero) }

    Box(
        modifier = modifier
            .size(outerRadiusDp * 2)
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { },
                    onDragEnd = {
                        knobOffset = Offset.Zero
                        onMove(0f, 0f)
                    },
                    onDragCancel = {
                        knobOffset = Offset.Zero
                        onMove(0f, 0f)
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        val raw = knobOffset + dragAmount
                        val len = sqrt(raw.x * raw.x + raw.y * raw.y)
                        val clamped = if (len > maxDragPx) {
                            Offset(raw.x / len * maxDragPx, raw.y / len * maxDragPx)
                        } else raw
                        knobOffset = clamped
                        onMove(clamped.x / maxDragPx, clamped.y / maxDragPx)
                    }
                )
            }
            .testTag("virtual_joystick"),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                color = Color(0x660F172A),
                radius = size.minDimension * 0.48f
            )
            drawCircle(
                color = Color(0x88FFFFFF),
                radius = size.minDimension * 0.48f,
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 3f)
            )
            drawCircle(
                color = Color(0xE6F8FAFC),
                radius = knobRadiusDp.toPx(),
                center = center + knobOffset
            )
        }
    }
}
