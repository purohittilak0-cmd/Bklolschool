package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AnimationState
import com.example.model.CharacterProfile
import com.example.model.ConnectionStatus
import com.example.model.SchoolCharacters
import com.example.ui.components.ConnectionStatusPill
import com.example.ui.theme.CoralTertiary
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.IndigoBright
import com.example.ui.theme.MarigoldSecondary
import com.example.viewmodel.SchoolUiState

@Composable
fun LobbyAndCharacterScreen(
    state: SchoolUiState,
    onBack: () -> Unit,
    onNameChange: (String) -> Unit,
    onPreviewCharacter: (String) -> Unit,
    onPreviewAnimChange: (AnimationState) -> Unit,
    onHostLanRoom: () -> Unit,
    onCreateRemoteRoom: (String) -> Unit,
    onJoinRoom: (String, String) -> Unit,
    onToggleReady: () -> Unit,
    onStartGame: () -> Unit,
    onLeaveRoom: () -> Unit,
    onExploreSolo: () -> Unit,
    onCopyCodeNotify: (String) -> Unit
) {
    val context = LocalContext.current
    val selectedProfile = remember(state.selectedPreviewCharacterId) {
        SchoolCharacters.byId(state.selectedPreviewCharacterId)
    }
    var joinCodeInput by remember { mutableStateOf("") }
    var serverUrlInput by remember(state.settings.serverUrl) { mutableStateOf(state.settings.serverUrl) }
    var showJoinForm by remember { mutableStateOf(false) }

    val inConnectedRoom = state.connectionStatus == ConnectionStatus.CONNECTED && state.roomState.roomCode.isNotBlank()
    val localPlayer = state.roomState.players.firstOrNull { it.playerId == state.localPlayerId }
    val isHost = state.roomState.hostId == state.localPlayerId && inConnectedRoom

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(12.dp)
    ) {
        val isWide = maxWidth >= 720.dp

        Column(modifier = Modifier.fillMaxSize()) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color(0xCC0F172A)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(end = 14.dp)
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("lobby_back_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                        }
                        Text(
                            text = "Lobby & Character Select",
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White
                        )
                    }
                }

                ConnectionStatusPill(
                    status = state.connectionStatus,
                    extraLabel = if (inConnectedRoom) "${state.roomState.players.size}/${state.roomState.maxPlayers}" else null
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (isWide) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Left spacer lets the live 3D character turntable shine through!
                    Box(
                        modifier = Modifier
                            .weight(1.05f)
                            .fillMaxHeight()
                    ) {
                        TurntableCharacterOverlay(
                            profile = selectedProfile,
                            currentAnim = state.previewAnimState,
                            onAnimSelect = onPreviewAnimChange,
                            modifier = Modifier.align(Alignment.BottomCenter)
                        )
                    }
                    LobbyControlPanel(
                        state = state,
                        inConnectedRoom = inConnectedRoom,
                        isHost = isHost,
                        isReady = localPlayer?.isReady == true,
                        joinCodeInput = joinCodeInput,
                        onJoinCodeChange = { joinCodeInput = it.uppercase().take(10) },
                        serverUrlInput = serverUrlInput,
                        onServerUrlChange = { serverUrlInput = it },
                        showJoinForm = showJoinForm,
                        onToggleJoinForm = { showJoinForm = !showJoinForm },
                        onNameChange = onNameChange,
                        onPreviewCharacter = onPreviewCharacter,
                        onHostLanRoom = onHostLanRoom,
                        onCreateRemoteRoom = { onCreateRemoteRoom(serverUrlInput) },
                        onJoinRoom = { onJoinRoom(joinCodeInput, serverUrlInput) },
                        onToggleReady = onToggleReady,
                        onStartGame = onStartGame,
                        onLeaveRoom = onLeaveRoom,
                        onExploreSolo = onExploreSolo,
                        onCopyCode = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("Room Code", state.roomState.roomCode))
                            onCopyCodeNotify("Copied room code ${state.roomState.roomCode}")
                        },
                        modifier = Modifier
                            .weight(1.15f)
                            .fillMaxHeight()
                    )
                }
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Top 34% exposes the 3D animated character preview
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(0.36f)
                    ) {
                        TurntableCharacterOverlay(
                            profile = selectedProfile,
                            currentAnim = state.previewAnimState,
                            onAnimSelect = onPreviewAnimChange,
                            modifier = Modifier.align(Alignment.BottomCenter)
                        )
                    }
                    LobbyControlPanel(
                        state = state,
                        inConnectedRoom = inConnectedRoom,
                        isHost = isHost,
                        isReady = localPlayer?.isReady == true,
                        joinCodeInput = joinCodeInput,
                        onJoinCodeChange = { joinCodeInput = it.uppercase().take(10) },
                        serverUrlInput = serverUrlInput,
                        onServerUrlChange = { serverUrlInput = it },
                        showJoinForm = showJoinForm,
                        onToggleJoinForm = { showJoinForm = !showJoinForm },
                        onNameChange = onNameChange,
                        onPreviewCharacter = onPreviewCharacter,
                        onHostLanRoom = onHostLanRoom,
                        onCreateRemoteRoom = { onCreateRemoteRoom(serverUrlInput) },
                        onJoinRoom = { onJoinRoom(joinCodeInput, serverUrlInput) },
                        onToggleReady = onToggleReady,
                        onStartGame = onStartGame,
                        onLeaveRoom = onLeaveRoom,
                        onExploreSolo = onExploreSolo,
                        onCopyCode = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("Room Code", state.roomState.roomCode))
                            onCopyCodeNotify("Copied room code ${state.roomState.roomCode}")
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(0.64f)
                    )
                }
            }
        }
    }
}

@Composable
private fun TurntableCharacterOverlay(
    profile: CharacterProfile,
    currentAnim: AnimationState,
    onAnimSelect: (AnimationState) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(bottom = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = Color(0xCC0F172A)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(profile.accentColor)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "${profile.displayName} • ${profile.title}",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White
                    )
                }
                Text(
                    text = "${profile.bio} (Drag 3D view to spin)",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFCBD5E1),
                    maxLines = 2
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(
                "Idle" to AnimationState.IDLE,
                "Walk" to AnimationState.WALK,
                "Run" to AnimationState.RUN,
                "Jump" to AnimationState.JUMP,
                "Dance" to AnimationState.DANCE
            ).forEach { (label, anim) ->
                FilterChip(
                    selected = currentAnim == anim,
                    onClick = { onAnimSelect(anim) },
                    label = { Text(label, style = MaterialTheme.typography.labelMedium) }
                )
            }
        }
    }
}

@Composable
private fun LobbyControlPanel(
    state: SchoolUiState,
    inConnectedRoom: Boolean,
    isHost: Boolean,
    isReady: Boolean,
    joinCodeInput: String,
    onJoinCodeChange: (String) -> Unit,
    serverUrlInput: String,
    onServerUrlChange: (String) -> Unit,
    showJoinForm: Boolean,
    onToggleJoinForm: () -> Unit,
    onNameChange: (String) -> Unit,
    onPreviewCharacter: (String) -> Unit,
    onHostLanRoom: () -> Unit,
    onCreateRemoteRoom: () -> Unit,
    onJoinRoom: () -> Unit,
    onToggleReady: () -> Unit,
    onStartGame: () -> Unit,
    onLeaveRoom: () -> Unit,
    onExploreSolo: () -> Unit,
    onCopyCode: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(24.dp),
        color = Color(0xEB0F172A),
        tonalElevation = 8.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 7 Character Picker Strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Select Character (7 Friends)",
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White
                )
                if (inConnectedRoom) {
                    Text(
                        text = "${state.roomState.players.size}/7 Players",
                        style = MaterialTheme.typography.labelMedium,
                        color = MarigoldSecondary
                    )
                }
            }

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(vertical = 2.dp)
            ) {
                items(SchoolCharacters.ALL, key = { it.id }) { char ->
                    val owner = state.roomState.players.firstOrNull { it.characterId == char.id }
                    val isMine = owner?.playerId == state.localPlayerId
                    val isTakenByOther = owner != null && !isMine
                    val isSelected = state.selectedPreviewCharacterId == char.id

                    Surface(
                        modifier = Modifier
                            .width(134.dp)
                            .clickable(enabled = !isTakenByOther) { onPreviewCharacter(char.id) }
                            .testTag("character_card_${char.id}"),
                        shape = RoundedCornerShape(16.dp),
                        color = if (isSelected) char.accentColor.copy(alpha = 0.25f) else Color(0xFF1E293B),
                        border = BorderStroke(
                            width = if (isSelected || isMine) 2.dp else 1.dp,
                            color = when {
                                isTakenByOther -> CrimsonAlert.copy(alpha = 0.6f)
                                isSelected || isMine -> char.accentColor
                                else -> Color(0xFF334155)
                            }
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(char.accentColor)
                                )
                                when {
                                    isTakenByOther -> Icon(
                                        Icons.Default.Lock,
                                        contentDescription = "Locked",
                                        tint = CrimsonAlert,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    owner?.isReady == true -> Icon(
                                        Icons.Default.CheckCircle,
                                        contentDescription = "Ready",
                                        tint = EmeraldSuccess,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            Text(
                                text = char.displayName,
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                maxLines = 1
                            )
                            Text(
                                text = when {
                                    isTakenByOther -> "TAKEN: ${owner?.displayName}"
                                    isMine && owner?.isReady == true -> "READY"
                                    isMine -> "SELECTED"
                                    else -> char.title
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = when {
                                    isTakenByOther -> CrimsonAlert
                                    owner?.isReady == true -> EmeraldSuccess
                                    isSelected -> MarigoldSecondary
                                    else -> Color(0xFF94A3B8)
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            if (!inConnectedRoom) {
                OutlinedTextField(
                    value = state.playerDisplayName,
                    onValueChange = onNameChange,
                    label = { Text("Your Display Name") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = MarigoldSecondary,
                        unfocusedBorderColor = Color(0xFF475569),
                        focusedLabelColor = MarigoldSecondary,
                        unfocusedLabelColor = Color(0xFF94A3B8)
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("player_name_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onHostLanRoom,
                        colors = ButtonDefaults.buttonColors(containerColor = IndigoBright),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("create_lan_room_button")
                    ) {
                        Icon(Icons.Default.Wifi, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("CREATE ROOM (LAN)", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onToggleJoinForm,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MarigoldSecondary),
                        modifier = Modifier.weight(0.9f).height(48.dp).testTag("toggle_join_room_button")
                    ) {
                        Text("JOIN ROOM", color = MarigoldSecondary, maxLines = 1)
                    }
                }

                if (showJoinForm) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xFF1E293B)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = joinCodeInput,
                                onValueChange = onJoinCodeChange,
                                label = { Text("Room Code (e.g. VIDYA42)") },
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White,
                                    focusedBorderColor = MarigoldSecondary,
                                    unfocusedBorderColor = Color(0xFF475569),
                                    focusedLabelColor = MarigoldSecondary,
                                    unfocusedLabelColor = Color(0xFF94A3B8)
                                ),
                                modifier = Modifier.fillMaxWidth().testTag("join_room_code_input")
                            )
                            OutlinedTextField(
                                value = serverUrlInput,
                                onValueChange = onServerUrlChange,
                                label = { Text("Server Address (ws://IP:3001 or wss://...)") },
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White,
                                    focusedBorderColor = IndigoBright,
                                    unfocusedBorderColor = Color(0xFF475569),
                                    focusedLabelColor = IndigoBright,
                                    unfocusedLabelColor = Color(0xFF94A3B8)
                                ),
                                modifier = Modifier.fillMaxWidth().testTag("join_server_url_input")
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = onJoinRoom,
                                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess),
                                    modifier = Modifier.weight(1f).height(48.dp).testTag("confirm_join_room_button")
                                ) {
                                    Text("JOIN NOW")
                                }
                                OutlinedButton(
                                    onClick = onCreateRemoteRoom,
                                    modifier = Modifier.weight(1f).height(48.dp).testTag("create_remote_room_button")
                                ) {
                                    Text("HOST REMOTE", color = Color.White)
                                }
                            }
                        }
                    }
                }

                // Solo exploration entry (honestly marked DISCONNECTED from multiplayer)
                Button(
                    onClick = onExploreSolo,
                    colors = ButtonDefaults.buttonColors(containerColor = CoralTertiary),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(52.dp).testTag("explore_solo_button")
                ) {
                    Icon(Icons.Default.DirectionsRun, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("ENTER SCHOOL SOLO (OFFLINE)", style = MaterialTheme.typography.titleMedium)
                }
            } else {
                // Connected Room Lobby View
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFF1E293B)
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
                            Column {
                                Text("ROOM CODE", style = MaterialTheme.typography.labelMedium, color = Color(0xFF94A3B8))
                                Text(
                                    text = state.roomState.roomCode,
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = MarigoldSecondary,
                                    fontWeight = FontWeight.Bold
                                )
                                if (state.roomState.isHostingLan && state.roomState.lanAddress.isNotBlank()) {
                                    Text(
                                        text = "Friends connect to: ${state.roomState.lanAddress}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = EmeraldSuccess
                                    )
                                }
                            }
                            OutlinedButton(
                                onClick = onCopyCode,
                                modifier = Modifier.testTag("copy_room_code_button")
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = "Copy Code", tint = Color.White, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("COPY", color = Color.White)
                            }
                        }

                        // Player list
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Group, contentDescription = null, tint = Color(0xFF94A3B8), modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Players (${state.roomState.players.size}/${state.roomState.maxPlayers})",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White
                            )
                        }

                        state.roomState.players.forEach { p ->
                            val cName = p.characterId?.let { SchoolCharacters.byId(it).displayName } ?: "Picking..."
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0xFF0F172A))
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (p.isHost) {
                                        Icon(Icons.Default.Star, contentDescription = "Host", tint = MarigoldSecondary, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                    }
                                    Text(
                                        text = "${p.displayName} ($cName)",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = Color.White
                                    )
                                }
                                Text(
                                    text = if (p.isReady) "READY" else "WAITING",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (p.isReady) EmeraldSuccess else MarigoldSecondary
                                )
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onToggleReady,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isReady) EmeraldSuccess else IndigoBright
                        ),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("ready_toggle_button")
                    ) {
                        Text(if (isReady) "READY ✓" else "MARK READY")
                    }
                    if (isHost) {
                        Button(
                            onClick = onStartGame,
                            colors = ButtonDefaults.buttonColors(containerColor = CoralTertiary),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("host_start_game_button")
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("START GAME")
                        }
                    }
                }

                OutlinedButton(
                    onClick = onLeaveRoom,
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("leave_room_button")
                ) {
                    Text("LEAVE ROOM", color = CrimsonAlert)
                }
            }
        }
    }
}
