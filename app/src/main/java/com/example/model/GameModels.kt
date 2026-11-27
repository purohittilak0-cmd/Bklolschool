package com.example.model

enum class ScreenState {
    START_MENU,
    LOBBY,
    GAMEPLAY
}

enum class ConnectionStatus(val label: String) {
    CONNECTED("CONNECTED"),
    CONNECTING("CONNECTING"),
    DISCONNECTED("DISCONNECTED")
}

enum class AnimationState {
    IDLE,
    WALK,
    RUN,
    JUMP,
    LAND,
    SIT,
    STAND_UP,
    WAVE,
    LAUGH,
    CLAP,
    DANCE,
    POINT,
    THINK,
    CHEER,
    SAD,
    CONFUSED,
    FACEPALM,
    THUMBS_UP
}

enum class EmoteType(
    val id: String,
    val label: String,
    val badgeText: String,
    val animState: AnimationState
) {
    WAVE("wave", "Wave", "Hi!", AnimationState.WAVE),
    LAUGH("laugh", "Laugh", "Haha!", AnimationState.LAUGH),
    CLAP("clap", "Clap", "Bravo!", AnimationState.CLAP),
    DANCE("dance", "Dance", "Vibe!", AnimationState.DANCE),
    POINT("point", "Point", "Look!", AnimationState.POINT),
    CHEER("cheer", "Cheer", "Woo!", AnimationState.CHEER),
    THINK("think", "Think", "Hmm...", AnimationState.THINK),
    SAD("sad", "Sad", "Aw...", AnimationState.SAD),
    CONFUSED("confused", "Confused", "Huh?", AnimationState.CONFUSED),
    FACEPALM("facepalm", "Facepalm", "Oof!", AnimationState.FACEPALM),
    THUMBS_UP("thumbs_up", "Thumbs Up", "Nice!", AnimationState.THUMBS_UP)
}

enum class SchoolPeriod(
    val label: String,
    val timeText: String,
    val ambientHint: String
) {
    MORNING("Morning Arrival", "08:00 AM", "Gates open & buses arriving"),
    ASSEMBLY("Morning Assembly", "08:30 AM", "Gather in the Main Courtyard"),
    CLASS("Class Period", "09:15 AM", "Classes 10-A & 10-B in session"),
    LUNCH("Lunch Break", "12:30 PM", "Canteen & Playground buzzing"),
    AFTERNOON("Afternoon Sports", "02:00 PM", "Cricket, Hoops & Race open"),
    SCHOOL_ENDING("School Dispersal", "03:30 PM", "Golden hour at the bus bay")
}

enum class MiniGameType(val label: String) {
    NONE("None"),
    CRICKET("Cricket"),
    BASKETBALL("Basketball"),
    RACE("Campus Race"),
    QUIZ("School Quiz"),
    HIDE_AND_SEEK("Hide & Seek")
}

enum class GraphicsQuality(val label: String) {
    LOW("Low"),
    MEDIUM("Medium"),
    HIGH("High")
}

enum class ControlMode(val label: String) {
    AUTO("Auto"),
    MOBILE_TOUCH("Mobile Touch"),
    DESKTOP_KEYBOARD("Keyboard")
}

data class GameSettings(
    val graphicsQuality: GraphicsQuality = GraphicsQuality.MEDIUM,
    val shadowsEnabled: Boolean = true,
    val reducedEffects: Boolean = false,
    val lowPolyMode: Boolean = false,
    val musicVolume: Float = 0.55f,
    val sfxVolume: Float = 0.80f,
    val ambientVolume: Float = 0.45f,
    val muted: Boolean = false,
    val cameraSensitivity: Float = 1.0f,
    val cameraDistance: Float = 7.5f,
    val invertCameraY: Boolean = false,
    val controlMode: ControlMode = ControlMode.AUTO,
    val hudScale: Float = 1.0f,
    val showChat: Boolean = true,
    val showMinimap: Boolean = true,
    val serverUrl: String = "ws://10.0.2.2:3001"
)

data class PlayerNetworkState(
    val playerId: String,
    val displayName: String,
    val characterId: String? = null,
    val isHost: Boolean = false,
    val isReady: Boolean = false,
    val x: Float = 0f,
    val y: Float = 0f,
    val z: Float = 38f,
    val yaw: Float = 180f,
    val animState: AnimationState = AnimationState.IDLE,
    val activeEmote: EmoteType? = null,
    val emoteExpiresAt: Long = 0L,
    val sittingSeatId: String? = null,
    val floorLevel: Int = 0
)

data class RoomState(
    val roomCode: String = "",
    val hostId: String = "",
    val maxPlayers: Int = 7,
    val gameStarted: Boolean = false,
    val isSoloMode: Boolean = false,
    val isHostingLan: Boolean = false,
    val lanAddress: String = "",
    val players: List<PlayerNetworkState> = emptyList(),
    val occupiedSeats: Map<String, String> = emptyMap(), // seatId -> playerId
    val openDoors: Set<String> = emptySet()
)

data class ChatMessage(
    val id: String,
    val senderId: String,
    val senderName: String,
    val characterName: String,
    val text: String,
    val isLocal: Boolean,
    val timestampLabel: String
)

enum class InteractableType {
    DOOR,
    SEAT,
    BOOK,
    BLACKBOARD,
    CANTEEN_COUNTER,
    SCHOOL_BELL,
    NOTICE_BOARD,
    SCHOOL_BUS,
    MINIGAME_CRICKET,
    MINIGAME_BASKETBALL,
    MINIGAME_RACE,
    MINIGAME_QUIZ,
    MINIGAME_HIDE_SEEK
}

data class InteractableObject(
    val id: String,
    val label: String,
    val actionVerb: String,
    val type: InteractableType,
    val x: Float,
    val y: Float,
    val z: Float,
    val yaw: Float = 0f,
    val radius: Float = 2.6f,
    val payload: String = ""
)

data class CampusZone(
    val id: String,
    val name: String,
    val floor: Int,
    val minX: Float,
    val maxX: Float,
    val minZ: Float,
    val maxZ: Float,
    val mapColorHex: Long
)

data class MiniGameHudState(
    val activeGame: MiniGameType = MiniGameType.NONE,
    val statusText: String = "",
    val score: Int = 0,
    val secondaryScore: Int = 0,
    val timerSeconds: Int = 0,
    val roundInfo: String = "",
    val isFinished: Boolean = false,
    val winnerText: String = "",
    val quizQuestionIndex: Int = 0,
    val quizQuestion: String = "",
    val quizOptions: List<String> = emptyList(),
    val raceCheckpoint: Int = 0,
    val raceTotalCheckpoints: Int = 5,
    val hideSeekRole: String = "Hider",
    val basketballHasBall: Boolean = false,
    val basketballPower: Float = 0f,
    val cricketBallIncoming: Boolean = false,
    val cricketTimingWindow: Float = 0f
)

object QuickMessages {
    val ALL = listOf(
        "Hi!",
        "Wait!",
        "Come here!",
        "Let's play!",
        "Follow me!",
        "Where are you?",
        "Let's go to class!",
        "Let's play cricket!",
        "Let's go to the canteen!"
    )
}
