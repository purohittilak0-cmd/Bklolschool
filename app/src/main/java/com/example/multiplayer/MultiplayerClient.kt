package com.example.multiplayer

import com.example.model.AnimationState
import com.example.model.ChatMessage
import com.example.model.ConnectionStatus
import com.example.model.EmoteType
import com.example.model.RoomState
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class MultiplayerClient {
    private val okHttp = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .pingInterval(15, TimeUnit.SECONDS)
        .build()

    private var webSocket: WebSocket? = null
    private var pendingAction: JSONObject? = null

    private val _connectionStatus = MutableStateFlow(ConnectionStatus.DISCONNECTED)
    val connectionStatus: StateFlow<ConnectionStatus> = _connectionStatus.asStateFlow()

    private val _localPlayerId = MutableStateFlow("")
    val localPlayerId: StateFlow<String> = _localPlayerId.asStateFlow()

    private val _roomState = MutableStateFlow(RoomState())
    val roomState: StateFlow<RoomState> = _roomState.asStateFlow()

    private val _chatMessages = MutableSharedFlow<ChatMessage>(extraBufferCapacity = 32)
    val chatMessages: SharedFlow<ChatMessage> = _chatMessages.asSharedFlow()

    private val _errors = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val errors: SharedFlow<String> = _errors.asSharedFlow()

    fun connectAndSend(serverUrl: String, initialMessage: JSONObject) {
        disconnect()
        val normalizedUrl = serverUrl.trim()
        if (!normalizedUrl.startsWith("ws://") && !normalizedUrl.startsWith("wss://")) {
            _errors.tryEmit("Server URL must start with ws:// or wss://")
            _connectionStatus.value = ConnectionStatus.DISCONNECTED
            return
        }
        pendingAction = initialMessage
        _connectionStatus.value = ConnectionStatus.CONNECTING

        val request = runCatching { Request.Builder().url(normalizedUrl).build() }.getOrElse {
            _errors.tryEmit("Invalid server URL: ${it.message}")
            _connectionStatus.value = ConnectionStatus.DISCONNECTED
            return
        }

        webSocket = okHttp.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                _connectionStatus.value = ConnectionStatus.CONNECTED
                pendingAction?.let {
                    webSocket.send(it.toString())
                    pendingAction = null
                }
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                val json = runCatching { JSONObject(text) }.getOrNull() ?: return
                when (json.optString("type")) {
                    "WELCOME" -> {
                        _localPlayerId.value = json.optString("playerId", "")
                    }
                    "ROOM_STATE" -> {
                        val parsed = MultiplayerProtocol.parseRoomState(json)
                        _roomState.value = parsed.copy(
                            isHostingLan = _roomState.value.isHostingLan,
                            lanAddress = _roomState.value.lanAddress
                        )
                    }
                    "CHAT" -> {
                        _chatMessages.tryEmit(MultiplayerProtocol.parseChatMessage(json))
                    }
                    "ERROR" -> {
                        _errors.tryEmit(json.optString("message", "Server rejected action."))
                    }
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                _connectionStatus.value = ConnectionStatus.DISCONNECTED
                _errors.tryEmit("Disconnected from server: ${t.message ?: "Connection failed"}")
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                _connectionStatus.value = ConnectionStatus.DISCONNECTED
                if (reason.isNotBlank()) {
                    _errors.tryEmit(reason)
                }
            }
        })
    }

    fun markLanHostingInfo(isHosting: Boolean, lanAddress: String) {
        _roomState.value = _roomState.value.copy(
            isHostingLan = isHosting,
            lanAddress = lanAddress
        )
    }

    fun selectCharacter(characterId: String) {
        sendJson(JSONObject().apply {
            put("type", "SELECT_CHARACTER")
            put("characterId", characterId)
        })
    }

    fun toggleReady() {
        sendJson(JSONObject().apply {
            put("type", "TOGGLE_READY")
        })
    }

    fun startGame() {
        sendJson(JSONObject().apply {
            put("type", "START_GAME")
        })
    }

    fun sendPlayerTransform(
        x: Float,
        y: Float,
        z: Float,
        yaw: Float,
        animState: AnimationState,
        floorLevel: Int
    ) {
        sendJson(JSONObject().apply {
            put("type", "PLAYER_UPDATE")
            put("x", x.toDouble())
            put("y", y.toDouble())
            put("z", z.toDouble())
            put("yaw", yaw.toDouble())
            put("animState", animState.name)
            put("floorLevel", floorLevel)
        })
    }

    fun sendEmote(emote: EmoteType) {
        sendJson(JSONObject().apply {
            put("type", "EMOTE")
            put("emote", emote.name)
        })
    }

    fun sendChat(text: String, isLocal: Boolean) {
        sendJson(JSONObject().apply {
            put("type", "CHAT")
            put("text", text)
            put("isLocal", isLocal)
        })
    }

    fun claimSeat(seatId: String, x: Float, y: Float, z: Float, yaw: Float) {
        sendJson(JSONObject().apply {
            put("type", "SEAT_CLAIM")
            put("seatId", seatId)
            put("x", x.toDouble())
            put("y", y.toDouble())
            put("z", z.toDouble())
            put("yaw", yaw.toDouble())
        })
    }

    fun releaseSeat() {
        sendJson(JSONObject().apply {
            put("type", "SEAT_RELEASE")
        })
    }

    fun toggleDoor(doorId: String) {
        sendJson(JSONObject().apply {
            put("type", "DOOR_TOGGLE")
            put("doorId", doorId)
        })
    }

    private fun sendJson(obj: JSONObject) {
        webSocket?.send(obj.toString())
    }

    fun disconnect() {
        pendingAction = null
        runCatching { webSocket?.close(1000, "Left room") }
        webSocket = null
        _connectionStatus.value = ConnectionStatus.DISCONNECTED
        _localPlayerId.value = ""
        _roomState.value = RoomState()
    }
}
