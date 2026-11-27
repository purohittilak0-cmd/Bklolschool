package com.example.multiplayer

import com.example.model.AnimationState
import com.example.model.EmoteType
import com.example.model.PlayerNetworkState
import com.example.model.RoomState
import com.example.model.SchoolCharacters
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Base64
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * Embedded server-authoritative WebSocket host server (RFC-6455) so friends on the same Wi-Fi/LAN
 * can connect to the host's device with real room validation, character locking, seat ownership,
 * movement validation, chat rate-limiting, and host transfer.
 */
class LocalLanServer {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var serverSocket: ServerSocket? = null
    private var acceptJob: Job? = null
    private val clients = ConcurrentHashMap<String, ClientConnection>()
    private val stateLock = Any()

    private var room = RoomState(
        roomCode = "",
        hostId = "",
        maxPlayers = MultiplayerProtocol.MAX_PLAYERS,
        gameStarted = false
    )
    private val lastChatAt = ConcurrentHashMap<String, Long>()

    private class ClientConnection(
        val id: String,
        val socket: Socket,
        val output: OutputStream
    ) {
        @Synchronized
        fun sendText(text: String) {
            val payload = text.toByteArray(Charsets.UTF_8)
            val header = ByteArrayOutputStream()
            header.write(0x81) // FIN + text frame
            when {
                payload.size <= 125 -> header.write(payload.size)
                payload.size <= 65535 -> {
                    header.write(126)
                    header.write((payload.size ushr 8) and 0xFF)
                    header.write(payload.size and 0xFF)
                }
                else -> {
                    header.write(127)
                    val len = payload.size.toLong()
                    for (shift in 56 downTo 0 step 8) {
                        header.write(((len ushr shift) and 0xFFL).toInt())
                    }
                }
            }
            output.write(header.toByteArray())
            output.write(payload)
            output.flush()
        }
    }

    fun start(roomCode: String, port: Int = MultiplayerProtocol.DEFAULT_PORT): Result<String> {
        stop()
        return runCatching {
            val ss = ServerSocket(port)
            serverSocket = ss
            synchronized(stateLock) {
                room = RoomState(
                    roomCode = MultiplayerProtocol.validateRoomCode(roomCode).ifEmpty {
                        MultiplayerProtocol.generateRoomCode()
                    },
                    hostId = "",
                    maxPlayers = MultiplayerProtocol.MAX_PLAYERS,
                    gameStarted = false
                )
            }
            acceptJob = scope.launch {
                while (isActive && !ss.isClosed) {
                    val socket = runCatching { ss.accept() }.getOrNull() ?: break
                    launch { handleClient(socket) }
                }
            }
            val ip = resolveLocalIpAddress()
            "ws://$ip:$port"
        }
    }

    fun stop() {
        acceptJob?.cancel()
        acceptJob = null
        clients.values.forEach { runCatching { it.socket.close() } }
        clients.clear()
        runCatching { serverSocket?.close() }
        serverSocket = null
        synchronized(stateLock) {
            room = RoomState()
        }
    }

    fun resolveLocalIpAddress(): String {
        return runCatching {
            NetworkInterface.getNetworkInterfaces().toList()
                .flatMap { it.inetAddresses.toList() }
                .firstOrNull { !it.isLoopbackAddress && it is Inet4Address }
                ?.hostAddress ?: "127.0.0.1"
        }.getOrDefault("127.0.0.1")
    }

    private fun handleClient(socket: Socket) {
        val connId = "p_${System.nanoTime()}"
        try {
            socket.tcpNoDelay = true
            val input = BufferedInputStream(socket.getInputStream())
            val output = socket.getOutputStream()

            if (!performHandshake(input, output)) {
                socket.close()
                return
            }

            val conn = ClientConnection(connId, socket, output)
            clients[connId] = conn

            while (!socket.isClosed) {
                val message = readWebSocketTextFrame(input) ?: break
                handleMessage(conn, message)
            }
        } catch (_: Throwable) {
            // Client disconnected
        } finally {
            clients.remove(connId)
            removePlayer(connId)
            runCatching { socket.close() }
        }
    }

    private fun performHandshake(input: BufferedInputStream, output: OutputStream): Boolean {
        val headers = StringBuilder()
        val lineBuf = ByteArrayOutputStream()
        var prev = -1
        var cur: Int
        while (true) {
            cur = input.read()
            if (cur == -1) return false
            lineBuf.write(cur)
            if (prev == '\r'.code && cur == '\n'.code) {
                val line = lineBuf.toString("UTF-8")
                lineBuf.reset()
                headers.append(line)
                if (line == "\r\n") break
            }
            prev = cur
        }
        val keyLine = headers.toString()
            .lines()
            .firstOrNull { it.startsWith("Sec-WebSocket-Key:", ignoreCase = true) }
            ?: return false
        val clientKey = keyLine.substringAfter(":").trim()
        val acceptSeed = "${clientKey}258EAFA5-E914-47DA-95CA-C5AB0DC85B11"
        val sha1 = MessageDigest.getInstance("SHA-1").digest(acceptSeed.toByteArray(Charsets.UTF_8))
        val acceptKey = Base64.getEncoder().encodeToString(sha1)

        val response = buildString {
            append("HTTP/1.1 101 Switching Protocols\r\n")
            append("Upgrade: websocket\r\n")
            append("Connection: Upgrade\r\n")
            append("Sec-WebSocket-Accept: $acceptKey\r\n\r\n")
        }
        output.write(response.toByteArray(Charsets.UTF_8))
        output.flush()
        return true
    }

    private fun readWebSocketTextFrame(input: InputStream): String? {
        while (true) {
            val b1 = input.read()
            val b2 = input.read()
            if (b1 == -1 || b2 == -1) return null
            val opcode = b1 and 0x0F
            val masked = (b2 and 0x80) != 0
            var length = (b2 and 0x7F).toLong()
            if (length == 126L) {
                val hi = input.read()
                val lo = input.read()
                if (hi == -1 || lo == -1) return null
                length = ((hi shl 8) or lo).toLong()
            } else if (length == 127L) {
                var acc = 0L
                for (i in 0 until 8) {
                    val b = input.read()
                    if (b == -1) return null
                    acc = (acc shl 8) or (b.toLong() and 0xFFL)
                }
                length = acc
            }
            if (length > 65536L) return null

            val mask = if (masked) {
                val m = ByteArray(4)
                for (i in 0 until 4) {
                    val v = input.read()
                    if (v == -1) return null
                    m[i] = v.toByte()
                }
                m
            } else null

            val payload = ByteArray(length.toInt())
            var offset = 0
            while (offset < payload.size) {
                val read = input.read(payload, offset, payload.size - offset)
                if (read == -1) return null
                offset += read
            }
            if (mask != null) {
                for (i in payload.indices) {
                    payload[i] = (payload[i].toInt() xor mask[i % 4].toInt()).toByte()
                }
            }
            when (opcode) {
                0x8 -> return null // Close
                0x9, 0xA -> continue // Ping/Pong
                0x1 -> return String(payload, Charsets.UTF_8)
            }
        }
    }

    private fun handleMessage(conn: ClientConnection, raw: String) {
        val msg = runCatching { JSONObject(raw) }.getOrNull() ?: return
        val type = msg.optString("type", "")
        when (type) {
            "JOIN_ROOM", "CREATE_ROOM" -> {
                val requestedCode = MultiplayerProtocol.validateRoomCode(msg.optString("roomCode", ""))
                val displayName = MultiplayerProtocol.sanitizeName(msg.optString("displayName", "Friend"))
                synchronized(stateLock) {
                    if (type == "JOIN_ROOM" && requestedCode != room.roomCode) {
                        sendError(conn, "Invalid room code \"$requestedCode\".")
                        return
                    }
                    if (room.players.size >= room.maxPlayers) {
                        sendError(conn, "Room ${room.roomCode} is full (7/7 players).")
                        return
                    }
                    if (room.gameStarted) {
                        sendError(conn, "Game has already started in room ${room.roomCode}.")
                        return
                    }
                    if (room.players.none { it.playerId == conn.id }) {
                        val isHost = room.players.isEmpty() || room.hostId.isEmpty()
                        val newHostId = if (isHost) conn.id else room.hostId
                        val player = PlayerNetworkState(
                            playerId = conn.id,
                            displayName = displayName,
                            isHost = isHost,
                            x = (room.players.size - 3) * 1.8f,
                            y = 0f,
                            z = 40f,
                            yaw = 180f
                        )
                        room = room.copy(
                            hostId = newHostId,
                            players = room.players + player
                        )
                    }
                    conn.sendText(JSONObject().apply {
                        put("type", "WELCOME")
                        put("playerId", conn.id)
                    }.toString())
                    broadcastRoomState()
                }
            }

            "SELECT_CHARACTER" -> {
                val charId = msg.optString("characterId", "")
                if (SchoolCharacters.ALL.none { it.id == charId }) {
                    sendError(conn, "Unknown character.")
                    return
                }
                synchronized(stateLock) {
                    val self = room.players.firstOrNull { it.playerId == conn.id } ?: return
                    if (self.isReady) {
                        sendError(conn, "Unready before changing characters.")
                        return
                    }
                    val takenBy = room.players.firstOrNull { it.playerId != conn.id && it.characterId == charId }
                    if (takenBy != null) {
                        sendError(conn, "Character is already taken by ${takenBy.displayName}.")
                        return
                    }
                    room = room.copy(
                        players = room.players.map {
                            if (it.playerId == conn.id) it.copy(characterId = charId) else it
                        }
                    )
                    broadcastRoomState()
                }
            }

            "TOGGLE_READY" -> {
                synchronized(stateLock) {
                    val self = room.players.firstOrNull { it.playerId == conn.id } ?: return
                    if (self.characterId == null) {
                        sendError(conn, "Select a character before readying up.")
                        return
                    }
                    room = room.copy(
                        players = room.players.map {
                            if (it.playerId == conn.id) it.copy(isReady = !it.isReady) else it
                        }
                    )
                    broadcastRoomState()
                }
            }

            "START_GAME" -> {
                synchronized(stateLock) {
                    if (conn.id != room.hostId) {
                        sendError(conn, "Only the host can start the game.")
                        return
                    }
                    if (room.players.any { it.characterId == null }) {
                        sendError(conn, "All joined players must pick a character first.")
                        return
                    }
                    if (room.players.any { !it.isReady && !it.isHost }) {
                        sendError(conn, "Waiting for all friends to mark READY.")
                        return
                    }
                    room = room.copy(gameStarted = true)
                    broadcastRoomState()
                }
            }

            "PLAYER_UPDATE" -> {
                val x = msg.optDouble("x", 0.0).toFloat().coerceIn(-85f, 85f)
                val y = msg.optDouble("y", 0.0).toFloat().coerceIn(-1f, 22f)
                val z = msg.optDouble("z", 40.0).toFloat().coerceIn(-85f, 85f)
                val yaw = msg.optDouble("yaw", 180.0).toFloat()
                val anim = runCatching {
                    AnimationState.valueOf(msg.optString("animState", "IDLE"))
                }.getOrDefault(AnimationState.IDLE)
                val floor = msg.optInt("floorLevel", 0).coerceIn(0, 3)

                synchronized(stateLock) {
                    room = room.copy(
                        players = room.players.map {
                            if (it.playerId == conn.id) {
                                it.copy(x = x, y = y, z = z, yaw = yaw, animState = anim, floorLevel = floor)
                            } else it
                        }
                    )
                    broadcastRoomState()
                }
            }

            "EMOTE" -> {
                val emote = runCatching {
                    EmoteType.valueOf(msg.optString("emote", "WAVE"))
                }.getOrNull() ?: return
                synchronized(stateLock) {
                    val expiry = System.currentTimeMillis() + 3000L
                    room = room.copy(
                        players = room.players.map {
                            if (it.playerId == conn.id) {
                                it.copy(animState = emote.animState, activeEmote = emote, emoteExpiresAt = expiry)
                            } else it
                        }
                    )
                    broadcastRoomState()
                }
            }

            "CHAT" -> {
                val now = System.currentTimeMillis()
                val prev = lastChatAt[conn.id] ?: 0L
                if (now - prev < 600L) {
                    sendError(conn, "Sending messages too fast. Please wait a moment.")
                    return
                }
                lastChatAt[conn.id] = now
                val sanitized = MultiplayerProtocol.sanitizeChat(msg.optString("text", ""))
                if (sanitized.isEmpty()) return
                val isLocal = msg.optBoolean("isLocal", false)

                synchronized(stateLock) {
                    val sender = room.players.firstOrNull { it.playerId == conn.id } ?: return
                    val charName = SchoolCharacters.byId(sender.characterId).displayName
                    val timeLabel = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
                    val chatJson = JSONObject().apply {
                        put("type", "CHAT")
                        put("id", "${now}_${conn.id}")
                        put("senderId", conn.id)
                        put("senderName", sender.displayName)
                        put("characterName", charName)
                        put("text", sanitized)
                        put("isLocal", isLocal)
                        put("timestampLabel", timeLabel)
                    }.toString()

                    clients.values.forEach { target ->
                        if (!isLocal) {
                            runCatching { target.sendText(chatJson) }
                        } else {
                            val receiver = room.players.firstOrNull { it.playerId == target.id }
                            if (receiver != null) {
                                val dx = receiver.x - sender.x
                                val dy = receiver.y - sender.y
                                val dz = receiver.z - sender.z
                                if (dx * dx + dy * dy + dz * dz <= 225f) { // 15m proximity radius
                                    runCatching { target.sendText(chatJson) }
                                }
                            }
                        }
                    }
                }
            }

            "SEAT_CLAIM" -> {
                val seatId = msg.optString("seatId", "")
                val sx = msg.optDouble("x", 0.0).toFloat()
                val sy = msg.optDouble("y", 0.0).toFloat()
                val sz = msg.optDouble("z", 0.0).toFloat()
                val syaw = msg.optDouble("yaw", 0.0).toFloat()
                synchronized(stateLock) {
                    val currentOwner = room.occupiedSeats[seatId]
                    if (currentOwner != null && currentOwner != conn.id) {
                        sendError(conn, "That seat is already occupied.")
                        return
                    }
                    val cleaned = room.occupiedSeats.filterValues { it != conn.id }.toMutableMap()
                    cleaned[seatId] = conn.id
                    room = room.copy(
                        occupiedSeats = cleaned,
                        players = room.players.map {
                            if (it.playerId == conn.id) {
                                it.copy(x = sx, y = sy, z = sz, yaw = syaw, sittingSeatId = seatId, animState = AnimationState.SIT)
                            } else it
                        }
                    )
                    broadcastRoomState()
                }
            }

            "SEAT_RELEASE" -> {
                synchronized(stateLock) {
                    val cleaned = room.occupiedSeats.filterValues { it != conn.id }
                    room = room.copy(
                        occupiedSeats = cleaned,
                        players = room.players.map {
                            if (it.playerId == conn.id) {
                                it.copy(sittingSeatId = null, animState = AnimationState.IDLE)
                            } else it
                        }
                    )
                    broadcastRoomState()
                }
            }

            "DOOR_TOGGLE" -> {
                val doorId = msg.optString("doorId", "")
                synchronized(stateLock) {
                    val nextDoors = room.openDoors.toMutableSet()
                    if (!nextDoors.add(doorId)) nextDoors.remove(doorId)
                    room = room.copy(openDoors = nextDoors)
                    broadcastRoomState()
                }
            }
        }
    }

    private fun removePlayer(connId: String) {
        synchronized(stateLock) {
            if (room.players.none { it.playerId == connId }) return
            val remaining = room.players.filterNot { it.playerId == connId }
            val nextHostId = if (room.hostId == connId) remaining.firstOrNull()?.playerId ?: "" else room.hostId
            val updatedPlayers = remaining.map {
                if (it.playerId == nextHostId) it.copy(isHost = true) else it
            }
            room = room.copy(
                hostId = nextHostId,
                players = updatedPlayers,
                occupiedSeats = room.occupiedSeats.filterValues { it != connId }
            )
            broadcastRoomState()
        }
    }

    private fun sendError(conn: ClientConnection, message: String) {
        val json = JSONObject().apply {
            put("type", "ERROR")
            put("message", message)
        }.toString()
        runCatching { conn.sendText(json) }
    }

    private fun broadcastRoomState() {
        val payload = MultiplayerProtocol.roomStateToJson(room).toString()
        clients.values.forEach { client ->
            runCatching { client.sendText(payload) }
        }
    }
}
