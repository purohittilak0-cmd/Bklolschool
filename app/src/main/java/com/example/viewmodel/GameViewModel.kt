package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.SoundEngine
import com.example.data.SettingsRepository
import com.example.engine.PlayerSnapshot
import com.example.engine.SchoolGLRenderer
import com.example.engine.SchoolWorldData
import com.example.model.AnimationState
import com.example.model.CampusZone
import com.example.model.ChatMessage
import com.example.model.ConnectionStatus
import com.example.model.EmoteType
import com.example.model.GameSettings
import com.example.model.InteractableObject
import com.example.model.InteractableType
import com.example.model.MiniGameHudState
import com.example.model.MiniGameType
import com.example.model.PlayerNetworkState
import com.example.model.RoomState
import com.example.model.SchoolCharacters
import com.example.model.SchoolPeriod
import com.example.model.ScreenState
import com.example.multiplayer.LocalLanServer
import com.example.multiplayer.MultiplayerClient
import com.example.multiplayer.MultiplayerProtocol
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.sqrt

data class InteractionModalData(
    val title: String,
    val subtitle: String,
    val bodyLines: List<String>,
    val actionLabel: String? = null
)

data class SchoolUiState(
    val screen: ScreenState = ScreenState.START_MENU,
    val connectionStatus: ConnectionStatus = ConnectionStatus.DISCONNECTED,
    val localPlayerId: String = "solo_player",
    val playerDisplayName: String = "Tilak",
    val selectedPreviewCharacterId: String = "tilak",
    val previewAnimState: AnimationState = AnimationState.IDLE,
    val roomState: RoomState = RoomState(),
    val settings: GameSettings = GameSettings(),
    val snapshot: PlayerSnapshot = PlayerSnapshot(
        x = 0f, y = 0f, z = 40f, yaw = 180f,
        animState = AnimationState.IDLE, floorLevel = 0,
        currentZoneName = "Main Gate", nearestInteractable = null, overheadTags = emptyList()
    ),
    val schoolPeriod: SchoolPeriod = SchoolPeriod.MORNING,
    val chatMessages: List<ChatMessage> = emptyList(),
    val mutedPlayerIds: Set<String> = emptySet(),
    val isLocalChatMode: Boolean = false,
    val statusBanner: String? = null,
    val showHowToPlay: Boolean = false,
    val showAbout: Boolean = false,
    val showSettings: Boolean = false,
    val showPauseMenu: Boolean = false,
    val showMapModal: Boolean = false,
    val showChatDrawer: Boolean = false,
    val showEmoteWheel: Boolean = false,
    val showFriendsDrawer: Boolean = false,
    val interactionModal: InteractionModalData? = null,
    val miniGame: MiniGameHudState = MiniGameHudState(),
    val isRunning: Boolean = false,
    val isSitting: Boolean = false,
    val zones: List<CampusZone> = emptyList()
)

class GameViewModel(application: Application) : AndroidViewModel(application) {
    private val settingsRepo = SettingsRepository(application)
    val soundEngine = SoundEngine()
    private val lanServer = LocalLanServer()
    private val multiplayerClient = MultiplayerClient()

    private val _uiState = MutableStateFlow(SchoolUiState())
    val uiState: StateFlow<SchoolUiState> = _uiState.asStateFlow()

    private var worldData: SchoolWorldData? = null
    private var lastNetworkSendMs = 0L
    private var lastLocalChatMs = 0L
    private var miniGameJob: Job? = null
    private var clockJob: Job? = null
    private val pressedKeys = mutableSetOf<Int>()

    val renderer = SchoolGLRenderer(
        soundEngine = soundEngine,
        onWorldBuilt = { world ->
            worldData = world
            _uiState.update { it.copy(zones = world.zones) }
        },
        onSnapshotUpdate = { snap ->
            onRendererSnapshot(snap)
        }
    )

    private val raceCheckpoints = listOf(
        Triple(24f, 34f, "Race Start"),
        Triple(40f, 10f, "Football Midfield"),
        Triple(0f, 27f, "Courtyard Flagpole"),
        Triple(-32f, 24f, "Canteen Pavilion"),
        Triple(24f, 34f, "Finish Arch!")
    )

    private data class QuizItem(val q: String, val options: List<String>, val correctIdx: Int)
    private val quizBank = listOf(
        QuizItem("Which planet is known as the Red Planet?", listOf("Venus", "Mars", "Jupiter", "Saturn"), 1),
        QuizItem("How many players are on a standard cricket team?", listOf("9", "10", "11", "12"), 2),
        QuizItem("What is the capital of India?", listOf("Mumbai", "Kolkata", "New Delhi", "Bengaluru"), 2),
        QuizItem("Which gas do plants absorb for photosynthesis?", listOf("Oxygen", "Nitrogen", "Carbon Dioxide", "Helium"), 2),
        QuizItem("What is 15 x 6?", listOf("80", "90", "95", "105"), 1)
    )

    init {
        viewModelScope.launch {
            settingsRepo.settingsFlow.collect { loaded ->
                renderer.settings = loaded
                soundEngine.updateSettings(loaded)
                _uiState.update { it.copy(settings = loaded) }
            }
        }
        viewModelScope.launch {
            multiplayerClient.connectionStatus.collect { status ->
                _uiState.update { it.copy(connectionStatus = status) }
            }
        }
        viewModelScope.launch {
            multiplayerClient.localPlayerId.collect { pid ->
                if (pid.isNotBlank()) {
                    renderer.localPlayerId = pid
                    _uiState.update { it.copy(localPlayerId = pid) }
                }
            }
        }
        viewModelScope.launch {
            multiplayerClient.roomState.collect { room ->
                if (room.roomCode.isNotBlank()) {
                    val myId = multiplayerClient.localPlayerId.value.ifBlank { _uiState.value.localPlayerId }
                    renderer.syncRemotePlayers(room.players, myId)
                    renderer.openDoors = room.openDoors
                    val me = room.players.firstOrNull { it.playerId == myId }
                    if (me?.characterId != null) {
                        renderer.localCharacterId = me.characterId
                    }
                    renderer.localDisplayName = me?.displayName ?: _uiState.value.playerDisplayName
                    val shouldStart = room.gameStarted && _uiState.value.screen == ScreenState.LOBBY
                    if (shouldStart) {
                        enterGameplayWorld(
                            characterId = me?.characterId ?: _uiState.value.selectedPreviewCharacterId,
                            displayName = me?.displayName ?: _uiState.value.playerDisplayName
                        )
                    }
                    _uiState.update {
                        it.copy(
                            roomState = room,
                            isSitting = me?.sittingSeatId != null
                        )
                    }
                }
            }
        }
        viewModelScope.launch {
            multiplayerClient.chatMessages.collect { msg ->
                if (!_uiState.value.mutedPlayerIds.contains(msg.senderId)) {
                    _uiState.update { state ->
                        state.copy(chatMessages = (state.chatMessages + msg).takeLast(40))
                    }
                }
            }
        }
        viewModelScope.launch {
            multiplayerClient.errors.collect { err ->
                showBanner(err)
            }
        }
        startSchoolClock()
    }

    private fun startSchoolClock() {
        clockJob?.cancel()
        clockJob = viewModelScope.launch {
            val periods = SchoolPeriod.entries
            var idx = 0
            while (isActive) {
                delay(45_000L)
                idx = (idx + 1) % periods.size
                val next = periods[idx]
                renderer.schoolPeriod = next
                _uiState.update { it.copy(schoolPeriod = next) }
                if (_uiState.value.screen == ScreenState.GAMEPLAY) {
                    soundEngine.playSchoolBell()
                    showBanner("${next.label} (${next.timeText}) — ${next.ambientHint}")
                }
            }
        }
    }

    fun navigateToLobby() {
        soundEngine.playUiClick()
        renderer.screenState = ScreenState.LOBBY
        _uiState.update {
            it.copy(
                screen = ScreenState.LOBBY,
                showHowToPlay = false,
                showAbout = false
            )
        }
    }

    fun returnToMainMenu() {
        soundEngine.playUiClick()
        leaveRoomInternal()
        soundEngine.stopBackgroundLoop()
        renderer.screenState = ScreenState.START_MENU
        _uiState.update {
            it.copy(
                screen = ScreenState.START_MENU,
                showPauseMenu = false,
                showMapModal = false,
                showChatDrawer = false,
                showEmoteWheel = false,
                miniGame = MiniGameHudState()
            )
        }
    }

    fun updatePlayerDisplayName(name: String) {
        val clean = name.take(18)
        _uiState.update { it.copy(playerDisplayName = clean) }
    }

    fun previewCharacter(characterId: String) {
        soundEngine.playUiClick()
        renderer.previewCharacterId = characterId
        _uiState.update { it.copy(selectedPreviewCharacterId = characterId) }

        val state = _uiState.value
        if (state.connectionStatus == ConnectionStatus.CONNECTED && state.roomState.roomCode.isNotBlank()) {
            multiplayerClient.selectCharacter(characterId)
        }
    }

    fun setPreviewAnim(animState: AnimationState) {
        soundEngine.playUiClick()
        renderer.previewAnimState = animState
        _uiState.update { it.copy(previewAnimState = animState) }
    }

    fun hostLanRoom() {
        soundEngine.playUiClick()
        val code = MultiplayerProtocol.generateRoomCode()
        val name = MultiplayerProtocol.sanitizeName(_uiState.value.playerDisplayName)
        val startResult = lanServer.start(code)
        startResult.onSuccess { lanUrl ->
            multiplayerClient.markLanHostingInfo(isHosting = true, lanAddress = lanUrl)
            multiplayerClient.connectAndSend(
                serverUrl = "ws://127.0.0.1:${MultiplayerProtocol.DEFAULT_PORT}",
                initialMessage = JSONObject().apply {
                    put("type", "CREATE_ROOM")
                    put("roomCode", code)
                    put("displayName", name)
                }
            )
            showBanner("Hosting LAN room $code at $lanUrl")
        }.onFailure { err ->
            showBanner("Could not host LAN server: ${err.message}")
        }
    }

    fun createRemoteRoom(customServerUrl: String) {
        soundEngine.playUiClick()
        lanServer.stop()
        multiplayerClient.markLanHostingInfo(isHosting = false, lanAddress = "")
        val code = MultiplayerProtocol.generateRoomCode()
        val name = MultiplayerProtocol.sanitizeName(_uiState.value.playerDisplayName)
        updateSettings(_uiState.value.settings.copy(serverUrl = customServerUrl))
        multiplayerClient.connectAndSend(
            serverUrl = customServerUrl,
            initialMessage = JSONObject().apply {
                put("type", "CREATE_ROOM")
                put("roomCode", code)
                put("displayName", name)
            }
        )
    }

    fun joinRoom(roomCodeRaw: String, serverUrl: String) {
        soundEngine.playUiClick()
        val code = MultiplayerProtocol.validateRoomCode(roomCodeRaw)
        if (code.length < 4) {
            showBanner("Enter a valid room code (e.g. VIDYA42).")
            return
        }
        lanServer.stop()
        multiplayerClient.markLanHostingInfo(isHosting = false, lanAddress = "")
        val name = MultiplayerProtocol.sanitizeName(_uiState.value.playerDisplayName)
        updateSettings(_uiState.value.settings.copy(serverUrl = serverUrl))
        multiplayerClient.connectAndSend(
            serverUrl = serverUrl,
            initialMessage = JSONObject().apply {
                put("type", "JOIN_ROOM")
                put("roomCode", code)
                put("displayName", name)
            }
        )
    }

    fun toggleReady() {
        soundEngine.playUiClick()
        multiplayerClient.toggleReady()
    }

    fun startMultiplayerGame() {
        soundEngine.playUiClick()
        multiplayerClient.startGame()
    }

    fun startSoloCampus() {
        soundEngine.playUiClick()
        leaveRoomInternal()
        val charId = _uiState.value.selectedPreviewCharacterId
        val charProfile = SchoolCharacters.byId(charId)
        val name = MultiplayerProtocol.sanitizeName(_uiState.value.playerDisplayName.ifBlank { charProfile.displayName })
        val soloPlayer = PlayerNetworkState(
            playerId = "solo_player",
            displayName = name,
            characterId = charId,
            isHost = true,
            isReady = true
        )
        _uiState.update {
            it.copy(
                localPlayerId = "solo_player",
                roomState = RoomState(
                    roomCode = "SOLO",
                    hostId = "solo_player",
                    maxPlayers = 7,
                    gameStarted = true,
                    isSoloMode = true,
                    players = listOf(soloPlayer)
                )
            )
        }
        enterGameplayWorld(charId, name)
    }

    private fun enterGameplayWorld(characterId: String, displayName: String) {
        renderer.localCharacterId = characterId
        renderer.localDisplayName = displayName
        renderer.teleportTo(0f, 0f, 40f, 180f)
        renderer.screenState = ScreenState.GAMEPLAY
        soundEngine.startBackgroundLoop()
        _uiState.update {
            it.copy(
                screen = ScreenState.GAMEPLAY,
                showPauseMenu = false,
                showHowToPlay = false,
                showAbout = false
            )
        }
    }

    fun leaveRoom() {
        soundEngine.playUiClick()
        leaveRoomInternal()
        renderer.screenState = ScreenState.LOBBY
        _uiState.update { it.copy(screen = ScreenState.LOBBY, showPauseMenu = false) }
    }

    private fun leaveRoomInternal() {
        miniGameJob?.cancel()
        multiplayerClient.disconnect()
        lanServer.stop()
        renderer.syncRemotePlayers(emptyList(), "solo_player")
        renderer.standUp()
        _uiState.update {
            it.copy(
                roomState = RoomState(),
                isSitting = false,
                chatMessages = emptyList(),
                miniGame = MiniGameHudState()
            )
        }
    }

    // Gameplay Controls
    fun setJoystickInput(x: Float, y: Float) {
        renderer.moveInputX = x
        renderer.moveInputY = y
    }

    fun toggleRun() {
        soundEngine.playUiClick()
        val next = !_uiState.value.isRunning
        renderer.isRunning = next
        _uiState.update { it.copy(isRunning = next) }
    }

    fun setRunning(running: Boolean) {
        renderer.isRunning = running
        _uiState.update { it.copy(isRunning = running) }
    }

    fun jump() {
        if (_uiState.value.isSitting) {
            standUp()
            return
        }
        renderer.triggerJump()
    }

    fun triggerEmote(emote: EmoteType) {
        if (_uiState.value.isSitting) standUp()
        renderer.triggerLocalEmote(emote)
        if (_uiState.value.connectionStatus == ConnectionStatus.CONNECTED) {
            multiplayerClient.sendEmote(emote)
        }
        _uiState.update { it.copy(showEmoteWheel = false) }
    }

    fun interactWithNearest() {
        if (_uiState.value.isSitting) {
            standUp()
            return
        }
        val target = _uiState.value.snapshot.nearestInteractable ?: return
        when (target.type) {
            InteractableType.DOOR -> {
                soundEngine.playDoorToggle()
                if (_uiState.value.connectionStatus == ConnectionStatus.CONNECTED) {
                    multiplayerClient.toggleDoor(target.id)
                } else {
                    val nextDoors = renderer.openDoors.toMutableSet()
                    if (!nextDoors.add(target.id)) nextDoors.remove(target.id)
                    renderer.openDoors = nextDoors
                    _uiState.update { state ->
                        state.copy(roomState = state.roomState.copy(openDoors = nextDoors))
                    }
                }
            }
            InteractableType.SEAT -> {
                val seat = worldData?.seats?.firstOrNull { it.id == target.id } ?: return
                val occupant = _uiState.value.roomState.occupiedSeats[seat.id]
                if (occupant != null && occupant != _uiState.value.localPlayerId) {
                    showBanner("That seat is already occupied by a friend!")
                    return
                }
                soundEngine.playUiClick()
                renderer.sitAt(seat.x, seat.y, seat.z, seat.yaw)
                _uiState.update { it.copy(isSitting = true) }
                if (_uiState.value.connectionStatus == ConnectionStatus.CONNECTED) {
                    multiplayerClient.claimSeat(seat.id, seat.x, seat.y, seat.z, seat.yaw)
                }
            }
            InteractableType.SCHOOL_BELL -> {
                soundEngine.playSchoolBell()
                showBanner("Ding-dong! You rang the Vidya Bhavan Brass School Bell!")
            }
            InteractableType.NOTICE_BOARD -> {
                soundEngine.playUiClick()
                _uiState.update {
                    it.copy(
                        interactionModal = InteractionModalData(
                            title = "School Notice Board",
                            subtitle = "Vidya Bhavan Senior Secondary",
                            bodyLines = listOf(
                                "• Inter-House Cricket & Basketball trials today on the East Playground!",
                                "• Fresh Masala Chai & Samosas available at the Canteen Counter.",
                                "• Class 10-B Quiz Podium is open — test your score with friends.",
                                "• Rooftop Terrace is accessible via both West & East Staircases."
                            )
                        )
                    )
                }
            }
            InteractableType.BOOK -> {
                soundEngine.playUiClick()
                _uiState.update {
                    it.copy(
                        interactionModal = InteractionModalData(
                            title = target.label,
                            subtitle = "1st Floor School Library",
                            bodyLines = listOf(
                                "Chapter 4: Campus Chronicles",
                                "\"Seven friends — Tilak, Shreedhar, Anuj, Chandan, Yuvraj, Ayan, and Tejesvini — turned every afternoon into an unforgettable adventure across the courtyard, classrooms, and playground.\""
                            )
                        )
                    )
                }
            }
            InteractableType.BLACKBOARD -> {
                soundEngine.playUiClick()
                _uiState.update {
                    it.copy(
                        interactionModal = InteractionModalData(
                            title = "Classroom Blackboard (${target.payload.uppercase()})",
                            subtitle = "Today's Schedule",
                            bodyLines = listOf(
                                "08:30 AM — Courtyard Assembly",
                                "09:15 AM — Science & Mathematics",
                                "12:30 PM — Canteen Lunch Break",
                                "02:00 PM — Cricket, Basketball & Campus Race"
                            )
                        )
                    )
                }
            }
            InteractableType.CANTEEN_COUNTER -> {
                soundEngine.playScoreSuccess()
                _uiState.update {
                    it.copy(
                        interactionModal = InteractionModalData(
                            title = "School Canteen Menu",
                            subtitle = "Served Hot & Fresh",
                            bodyLines = listOf(
                                "• Crispy Aloo Samosa + Tamarind Chutney",
                                "• Masala Chai / Cold Mango Lassi",
                                "• Cheese Vada Pav & Veg Sandwich",
                                "Grab a seat at the Canteen tables with your friends!"
                            )
                        )
                    )
                }
            }
            InteractableType.SCHOOL_BUS -> {
                soundEngine.playUiClick()
                showBanner("Route #04 School Bus — Ready for afternoon dispersal at 03:30 PM.")
            }
            InteractableType.MINIGAME_CRICKET -> startCricketMiniGame()
            InteractableType.MINIGAME_BASKETBALL -> startBasketballMiniGame()
            InteractableType.MINIGAME_RACE -> startRaceMiniGame()
            InteractableType.MINIGAME_QUIZ -> startQuizMiniGame()
            InteractableType.MINIGAME_HIDE_SEEK -> startHideSeekMiniGame()
        }
    }

    fun standUp() {
        soundEngine.playUiClick()
        renderer.standUp()
        _uiState.update { it.copy(isSitting = false) }
        if (_uiState.value.connectionStatus == ConnectionStatus.CONNECTED) {
            multiplayerClient.releaseSeat()
        }
    }

    // Mini-Games
    fun startCricketMiniGame() {
        miniGameJob?.cancel()
        soundEngine.playScoreSuccess()
        _uiState.update {
            it.copy(
                miniGame = MiniGameHudState(
                    activeGame = MiniGameType.CRICKET,
                    statusText = "Pitch Ready! Time your swing when the meter hits the green zone.",
                    score = 0,
                    secondaryScore = 0,
                    roundInfo = "0/6 Balls",
                    cricketBallIncoming = true
                )
            )
        }
        miniGameJob = viewModelScope.launch {
            var t = 0f
            while (isActive && _uiState.value.miniGame.activeGame == MiniGameType.CRICKET && !_uiState.value.miniGame.isFinished) {
                t += 0.08f
                val window = ((sin(t.toDouble()) + 1.0) * 0.5).toFloat()
                _uiState.update { st ->
                    st.copy(miniGame = st.miniGame.copy(cricketTimingWindow = window))
                }
                delay(32L)
            }
        }
    }

    fun swingCricketBat() {
        val cur = _uiState.value.miniGame
        if (cur.activeGame != MiniGameType.CRICKET || cur.isFinished) return
        soundEngine.playCricketHit()
        val timing = abs(cur.cricketTimingWindow - 0.5f)
        val (runs, outcome, wicketAdd) = when {
            timing < 0.09f -> Triple(6, "SIXER! Smashed over the boundary!", 0)
            timing < 0.18f -> Triple(4, "FOUR! Cracking cover drive!", 0)
            timing < 0.28f -> Triple(2, "Quick 2 runs between the wickets!", 0)
            timing < 0.38f -> Triple(1, "Single taken!", 0)
            else -> Triple(0, "BOWLED! Clean through the gate!", 1)
        }
        val nextBalls = (cur.roundInfo.substringBefore("/").toIntOrNull() ?: 0) + 1
        val nextRuns = cur.score + runs
        val nextWickets = cur.secondaryScore + wicketAdd
        val finished = nextBalls >= 6 || nextWickets >= 3
        if (runs >= 4) soundEngine.playScoreSuccess()
        _uiState.update {
            it.copy(
                miniGame = cur.copy(
                    score = nextRuns,
                    secondaryScore = nextWickets,
                    roundInfo = "$nextBalls/6 Balls",
                    statusText = outcome,
                    isFinished = finished,
                    winnerText = if (finished) "Over Complete! Total: $nextRuns/$nextWickets" else ""
                )
            )
        }
        if (finished) {
            sendSystemOrChatAnnouncement("scored $nextRuns/$nextWickets in Campus Cricket!")
        }
    }

    fun startBasketballMiniGame() {
        miniGameJob?.cancel()
        soundEngine.playBasketballBounce()
        _uiState.update {
            it.copy(
                miniGame = MiniGameHudState(
                    activeGame = MiniGameType.BASKETBALL,
                    statusText = "Hold/Tap SHOOT when the power bar enters the sweet spot!",
                    score = 0,
                    secondaryScore = 0,
                    timerSeconds = 30,
                    basketballHasBall = true
                )
            )
        }
        miniGameJob = viewModelScope.launch {
            var t = 0f
            var ticks = 0
            while (isActive && _uiState.value.miniGame.activeGame == MiniGameType.BASKETBALL && !_uiState.value.miniGame.isFinished) {
                t += 0.10f
                ticks++
                val power = ((sin(t.toDouble()) + 1.0) * 0.5).toFloat()
                val curTimer = _uiState.value.miniGame.timerSeconds
                val nextTimer = if (ticks % 25 == 0) (curTimer - 1).coerceAtLeast(0) else curTimer
                val finished = nextTimer <= 0
                _uiState.update { st ->
                    st.copy(
                        miniGame = st.miniGame.copy(
                            basketballPower = power,
                            timerSeconds = nextTimer,
                            isFinished = finished,
                            winnerText = if (finished) "Final Score: ${st.miniGame.score} pts!" else ""
                        )
                    )
                }
                delay(40L)
            }
        }
    }

    fun shootBasketball() {
        val cur = _uiState.value.miniGame
        if (cur.activeGame != MiniGameType.BASKETBALL || cur.isFinished) return
        val diff = abs(cur.basketballPower - 0.52f)
        val scored = diff < 0.22f
        val pts = if (diff < 0.09f) 3 else if (scored) 2 else 0
        if (scored) soundEngine.playScoreSuccess() else soundEngine.playBasketballBounce()

        // Animate 3D basketball arc toward hoop!
        viewModelScope.launch {
            for (step in 0..14) {
                val u = step / 14f
                val bx = 40f + u * 8.1f
                val by = 1.2f + sin(u * Math.PI).toFloat() * 3.2f
                renderer.basketballInAirPos = floatArrayOf(bx, by, 25f)
                delay(28L)
            }
            renderer.basketballInAirPos = null
        }

        _uiState.update {
            it.copy(
                miniGame = cur.copy(
                    score = cur.score + pts,
                    secondaryScore = cur.secondaryScore + 1,
                    statusText = when (pts) {
                        3 -> "SWISH! 3-Pointer!"
                        2 -> "BUCKET! +2 Points!"
                        else -> "Off the rim! Try again!"
                    }
                )
            )
        }
    }

    fun startRaceMiniGame() {
        miniGameJob?.cancel()
        soundEngine.playSchoolBell()
        _uiState.update {
            it.copy(
                miniGame = MiniGameHudState(
                    activeGame = MiniGameType.RACE,
                    statusText = "Sprint to Checkpoint 1: ${raceCheckpoints[0].third}",
                    raceCheckpoint = 0,
                    raceTotalCheckpoints = raceCheckpoints.size,
                    timerSeconds = 0
                )
            )
        }
        miniGameJob = viewModelScope.launch {
            while (isActive && _uiState.value.miniGame.activeGame == MiniGameType.RACE && !_uiState.value.miniGame.isFinished) {
                delay(1000L)
                _uiState.update { st ->
                    st.copy(miniGame = st.miniGame.copy(timerSeconds = st.miniGame.timerSeconds + 1))
                }
            }
        }
    }

    fun startQuizMiniGame() {
        miniGameJob?.cancel()
        soundEngine.playUiClick()
        val first = quizBank[0]
        _uiState.update {
            it.copy(
                miniGame = MiniGameHudState(
                    activeGame = MiniGameType.QUIZ,
                    statusText = "Answer quickly to top the class!",
                    score = 0,
                    timerSeconds = 15,
                    quizQuestionIndex = 0,
                    quizQuestion = first.q,
                    quizOptions = first.options,
                    roundInfo = "Question 1/${quizBank.size}"
                )
            )
        }
        miniGameJob = viewModelScope.launch {
            while (isActive && _uiState.value.miniGame.activeGame == MiniGameType.QUIZ && !_uiState.value.miniGame.isFinished) {
                delay(1000L)
                val cur = _uiState.value.miniGame
                if (cur.timerSeconds > 1) {
                    _uiState.update { it.copy(miniGame = cur.copy(timerSeconds = cur.timerSeconds - 1)) }
                } else {
                    submitQuizAnswer(-1)
                }
            }
        }
    }

    fun submitQuizAnswer(optionIdx: Int) {
        val cur = _uiState.value.miniGame
        if (cur.activeGame != MiniGameType.QUIZ || cur.isFinished) return
        val q = quizBank.getOrNull(cur.quizQuestionIndex) ?: return
        val correct = optionIdx == q.correctIdx
        val nextScore = cur.score + if (correct) 10 else 0
        if (correct) soundEngine.playScoreSuccess() else soundEngine.playUiClick()

        val nextIdx = cur.quizQuestionIndex + 1
        if (nextIdx >= quizBank.size) {
            _uiState.update {
                it.copy(
                    miniGame = cur.copy(
                        score = nextScore,
                        isFinished = true,
                        statusText = if (correct) "Correct!" else "Time's up / Wrong!",
                        winnerText = "Quiz Complete! Final Score: $nextScore / ${quizBank.size * 10}"
                    )
                )
            }
            sendSystemOrChatAnnouncement("scored $nextScore/${quizBank.size * 10} in the Class 10-B Quiz!")
        } else {
            val nextQ = quizBank[nextIdx]
            _uiState.update {
                it.copy(
                    miniGame = cur.copy(
                        score = nextScore,
                        timerSeconds = 15,
                        quizQuestionIndex = nextIdx,
                        quizQuestion = nextQ.q,
                        quizOptions = nextQ.options,
                        roundInfo = "Question ${nextIdx + 1}/${quizBank.size}",
                        statusText = if (correct) "Correct! +10 pts" else "Missed! Next question..."
                    )
                )
            }
        }
    }

    fun startHideSeekMiniGame() {
        miniGameJob?.cancel()
        soundEngine.playSchoolBell()
        val isSeeker = _uiState.value.roomState.hostId == _uiState.value.localPlayerId &&
            _uiState.value.roomState.players.size > 1
        val role = if (isSeeker) "Seeker" else "Hider"
        _uiState.update {
            it.copy(
                miniGame = MiniGameHudState(
                    activeGame = MiniGameType.HIDE_AND_SEEK,
                    hideSeekRole = role,
                    timerSeconds = 60,
                    statusText = if (role == "Seeker") "Find your friends anywhere on campus!" else "Hide in classrooms, library, or rooftop!"
                )
            )
        }
        miniGameJob = viewModelScope.launch {
            while (isActive && _uiState.value.miniGame.activeGame == MiniGameType.HIDE_AND_SEEK && !_uiState.value.miniGame.isFinished) {
                delay(1000L)
                val cur = _uiState.value.miniGame
                val nextTime = cur.timerSeconds - 1
                val finished = nextTime <= 0
                _uiState.update {
                    it.copy(
                        miniGame = cur.copy(
                            timerSeconds = nextTime.coerceAtLeast(0),
                            isFinished = finished,
                            winnerText = if (finished) "Round Over! Hiders survived!" else ""
                        )
                    )
                }
            }
        }
    }

    fun stopMiniGame() {
        miniGameJob?.cancel()
        renderer.basketballInAirPos = null
        _uiState.update { it.copy(miniGame = MiniGameHudState()) }
    }

    private fun onRendererSnapshot(snap: PlayerSnapshot) {
        val state = _uiState.value
        var updatedMiniGame = state.miniGame

        // Check Campus Race checkpoint progression
        if (state.miniGame.activeGame == MiniGameType.RACE && !state.miniGame.isFinished) {
            val cpIdx = state.miniGame.raceCheckpoint
            val cp = raceCheckpoints.getOrNull(cpIdx)
            if (cp != null) {
                val dx = snap.x - cp.first
                val dz = snap.z - cp.second
                if (sqrt(dx * dx + dz * dz) <= 4.2f) {
                    soundEngine.playScoreSuccess()
                    val nextCp = cpIdx + 1
                    updatedMiniGame = if (nextCp >= raceCheckpoints.size) {
                        sendSystemOrChatAnnouncement("finished the Campus Race in ${state.miniGame.timerSeconds}s!")
                        state.miniGame.copy(
                            raceCheckpoint = nextCp,
                            isFinished = true,
                            statusText = "Crossed the Finish Line!",
                            winnerText = "Finished in ${state.miniGame.timerSeconds}s!"
                        )
                    } else {
                        state.miniGame.copy(
                            raceCheckpoint = nextCp,
                            statusText = "Next: ${raceCheckpoints[nextCp].third} (${nextCp}/${raceCheckpoints.size})"
                        )
                    }
                }
            }
        }

        _uiState.update { it.copy(snapshot = snap, miniGame = updatedMiniGame) }

        // Throttled multiplayer network transform sync (~15Hz)
        if (state.connectionStatus == ConnectionStatus.CONNECTED && state.screen == ScreenState.GAMEPLAY) {
            val now = System.currentTimeMillis()
            if (now - lastNetworkSendMs >= 66L) {
                lastNetworkSendMs = now
                multiplayerClient.sendPlayerTransform(
                    x = snap.x,
                    y = snap.y,
                    z = snap.z,
                    yaw = snap.yaw,
                    animState = snap.animState,
                    floorLevel = snap.floorLevel
                )
            }
        }
    }

    // Chat
    fun sendChatMessage(rawText: String) {
        val now = System.currentTimeMillis()
        if (now - lastLocalChatMs < 600L) {
            showBanner("Please wait a moment before sending another message.")
            return
        }
        val clean = MultiplayerProtocol.sanitizeChat(rawText)
        if (clean.isEmpty()) return
        lastLocalChatMs = now

        val state = _uiState.value
        if (state.connectionStatus == ConnectionStatus.CONNECTED) {
            multiplayerClient.sendChat(clean, state.isLocalChatMode)
        } else {
            val charName = SchoolCharacters.byId(renderer.localCharacterId).displayName
            val msg = ChatMessage(
                id = "${now}_local",
                senderId = state.localPlayerId,
                senderName = state.playerDisplayName,
                characterName = charName,
                text = clean,
                isLocal = state.isLocalChatMode,
                timestampLabel = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
            )
            _uiState.update { it.copy(chatMessages = (it.chatMessages + msg).takeLast(40)) }
        }
    }

    private fun sendSystemOrChatAnnouncement(actionText: String) {
        if (_uiState.value.connectionStatus == ConnectionStatus.CONNECTED) {
            multiplayerClient.sendChat(actionText, false)
        }
    }

    fun toggleLocalChatMode() {
        soundEngine.playUiClick()
        _uiState.update { it.copy(isLocalChatMode = !it.isLocalChatMode) }
    }

    fun toggleMutePlayer(playerId: String) {
        soundEngine.playUiClick()
        _uiState.update { state ->
            val next = state.mutedPlayerIds.toMutableSet()
            if (!next.add(playerId)) next.remove(playerId)
            state.copy(mutedPlayerIds = next)
        }
    }

    // Teleport from Map for quick campus navigation
    fun fastTravelToZone(zone: CampusZone) {
        soundEngine.playUiClick()
        val cx = (zone.minX + zone.maxX) * 0.5f
        val cz = (zone.minZ + zone.maxZ) * 0.5f
        val cy = zone.floor * 4.5f
        // Ensure we don't spawn inside courtyard monument or building wall
        val safeZ = if (zone.id == "courtyard") 32f else cz.coerceAtLeast(-16f)
        renderer.teleportTo(cx, cy, safeZ, 180f)
        _uiState.update { it.copy(showMapModal = false) }
        showBanner("Moved to ${zone.name}")
    }

    // Keyboard Controls
    fun onKeyChanged(keyCode: Int, pressed: Boolean): Boolean {
        if (_uiState.value.screen != ScreenState.GAMEPLAY) return false
        if (pressed) pressedKeys.add(keyCode) else pressedKeys.remove(keyCode)
        var kx = 0f
        var ky = 0f
        if (pressedKeys.contains(android.view.KeyEvent.KEYCODE_A)) kx -= 1f
        if (pressedKeys.contains(android.view.KeyEvent.KEYCODE_D)) kx += 1f
        if (pressedKeys.contains(android.view.KeyEvent.KEYCODE_W)) ky -= 1f
        if (pressedKeys.contains(android.view.KeyEvent.KEYCODE_S)) ky += 1f
        renderer.moveInputX = kx
        renderer.moveInputY = ky

        val shiftDown = pressedKeys.contains(android.view.KeyEvent.KEYCODE_SHIFT_LEFT) ||
            pressedKeys.contains(android.view.KeyEvent.KEYCODE_SHIFT_RIGHT)
        setRunning(shiftDown)

        if (pressed) {
            when (keyCode) {
                android.view.KeyEvent.KEYCODE_SPACE -> jump()
                android.view.KeyEvent.KEYCODE_E -> interactWithNearest()
                android.view.KeyEvent.KEYCODE_T -> toggleChatDrawer()
                android.view.KeyEvent.KEYCODE_B -> toggleEmoteWheel()
                android.view.KeyEvent.KEYCODE_ESCAPE -> togglePauseMenu()
                else -> return false
            }
        }
        return true
    }

    // UI Panels & Settings
    fun setShowHowToPlay(show: Boolean) {
        soundEngine.playUiClick()
        _uiState.update { it.copy(showHowToPlay = show) }
    }

    fun setShowAbout(show: Boolean) {
        soundEngine.playUiClick()
        _uiState.update { it.copy(showAbout = show) }
    }

    fun setShowSettings(show: Boolean) {
        soundEngine.playUiClick()
        _uiState.update { it.copy(showSettings = show) }
    }

    fun togglePauseMenu() {
        soundEngine.playUiClick()
        _uiState.update { it.copy(showPauseMenu = !it.showPauseMenu) }
    }

    fun toggleMapModal() {
        soundEngine.playUiClick()
        _uiState.update { it.copy(showMapModal = !it.showMapModal) }
    }

    fun toggleChatDrawer() {
        soundEngine.playUiClick()
        _uiState.update { it.copy(showChatDrawer = !it.showChatDrawer, showEmoteWheel = false) }
    }

    fun toggleEmoteWheel() {
        soundEngine.playUiClick()
        _uiState.update { it.copy(showEmoteWheel = !it.showEmoteWheel, showChatDrawer = false) }
    }

    fun toggleFriendsDrawer() {
        soundEngine.playUiClick()
        _uiState.update { it.copy(showFriendsDrawer = !it.showFriendsDrawer) }
    }

    fun dismissInteractionModal() {
        soundEngine.playUiClick()
        _uiState.update { it.copy(interactionModal = null) }
    }

    fun updateSettings(newSettings: GameSettings) {
        renderer.settings = newSettings
        soundEngine.updateSettings(newSettings)
        _uiState.update { it.copy(settings = newSettings) }
        viewModelScope.launch {
            settingsRepo.saveSettings(newSettings)
        }
    }

    fun showBanner(message: String) {
        _uiState.update { it.copy(statusBanner = message) }
        viewModelScope.launch {
            delay(3600L)
            _uiState.update { cur ->
                if (cur.statusBanner == message) cur.copy(statusBanner = null) else cur
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        soundEngine.release()
        multiplayerClient.disconnect()
        lanServer.stop()
    }
}
