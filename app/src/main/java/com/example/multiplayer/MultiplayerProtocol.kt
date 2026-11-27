package com.example.multiplayer

import com.example.model.AnimationState
import com.example.model.ChatMessage
import com.example.model.EmoteType
import com.example.model.PlayerNetworkState
import com.example.model.RoomState
import org.json.JSONArray
import org.json.JSONObject

object MultiplayerProtocol {
    const val DEFAULT_PORT = 3001
    const val MAX_PLAYERS = 7

    fun sanitizeChat(raw: String): String {
        val noTags = raw.replace(Regex("<[^>]*>"), "")
        return noTags.replace(Regex("\\s+"), " ").trim().take(160)
    }

    fun sanitizeName(raw: String): String {
        val cleaned = raw.replace(Regex("[^A-Za-z0-9 _-]"), "").trim()
        return cleaned.ifEmpty { "Student" }.take(18)
    }

    fun validateRoomCode(raw: String): String {
        return raw.uppercase().replace(Regex("[^A-Z0-9]"), "").take(10)
    }

    fun generateRoomCode(): String {
        val prefixes = listOf("VIDYA", "CLASS", "CAMPUS", "SCHOOL", "BELL", "FRIEND")
        val prefix = prefixes.random()
        val num = (10..99).random()
        return "$prefix$num"
    }

    fun roomStateToJson(room: RoomState): JSONObject {
        val playersArr = JSONArray()
        room.players.forEach { p ->
            playersArr.put(JSONObject().apply {
                put("playerId", p.playerId)
                put("displayName", p.displayName)
                put("characterId", p.characterId ?: JSONObject.NULL)
                put("isHost", p.isHost)
                put("isReady", p.isReady)
                put("x", p.x.toDouble())
                put("y", p.y.toDouble())
                put("z", p.z.toDouble())
                put("yaw", p.yaw.toDouble())
                put("animState", p.animState.name)
                put("activeEmote", p.activeEmote?.name ?: JSONObject.NULL)
                put("emoteExpiresAt", p.emoteExpiresAt)
                put("sittingSeatId", p.sittingSeatId ?: JSONObject.NULL)
                put("floorLevel", p.floorLevel)
            })
        }
        val seatsObj = JSONObject()
        room.occupiedSeats.forEach { (seatId, ownerId) -> seatsObj.put(seatId, ownerId) }
        val doorsArr = JSONArray()
        room.openDoors.forEach { doorsArr.put(it) }

        return JSONObject().apply {
            put("type", "ROOM_STATE")
            put("roomCode", room.roomCode)
            put("hostId", room.hostId)
            put("maxPlayers", room.maxPlayers)
            put("gameStarted", room.gameStarted)
            put("players", playersArr)
            put("occupiedSeats", seatsObj)
            put("openDoors", doorsArr)
        }
    }

    fun parseRoomState(json: JSONObject): RoomState {
        val playersArr = json.optJSONArray("players") ?: JSONArray()
        val players = mutableListOf<PlayerNetworkState>()
        for (i in 0 until playersArr.length()) {
            val obj = playersArr.getJSONObject(i)
            val charRaw = if (obj.isNull("characterId")) null else obj.optString("characterId", "")
            val emoteRaw = if (obj.isNull("activeEmote")) null else obj.optString("activeEmote", "")
            val seatRaw = if (obj.isNull("sittingSeatId")) null else obj.optString("sittingSeatId", "")
            players.add(
                PlayerNetworkState(
                    playerId = obj.getString("playerId"),
                    displayName = obj.optString("displayName", "Student"),
                    characterId = charRaw?.takeIf { it.isNotBlank() },
                    isHost = obj.optBoolean("isHost", false),
                    isReady = obj.optBoolean("isReady", false),
                    x = obj.optDouble("x", 0.0).toFloat(),
                    y = obj.optDouble("y", 0.0).toFloat(),
                    z = obj.optDouble("z", 38.0).toFloat(),
                    yaw = obj.optDouble("yaw", 180.0).toFloat(),
                    animState = runCatching {
                        AnimationState.valueOf(obj.optString("animState", "IDLE"))
                    }.getOrDefault(AnimationState.IDLE),
                    activeEmote = emoteRaw?.let { runCatching { EmoteType.valueOf(it) }.getOrNull() },
                    emoteExpiresAt = obj.optLong("emoteExpiresAt", 0L),
                    sittingSeatId = seatRaw?.takeIf { it.isNotBlank() },
                    floorLevel = obj.optInt("floorLevel", 0)
                )
            )
        }

        val seatsObj = json.optJSONObject("occupiedSeats") ?: JSONObject()
        val seats = mutableMapOf<String, String>()
        seatsObj.keys().forEach { key -> seats[key] = seatsObj.getString(key) }

        val doorsArr = json.optJSONArray("openDoors") ?: JSONArray()
        val doors = mutableSetOf<String>()
        for (i in 0 until doorsArr.length()) {
            doors.add(doorsArr.getString(i))
        }

        return RoomState(
            roomCode = json.optString("roomCode", ""),
            hostId = json.optString("hostId", ""),
            maxPlayers = json.optInt("maxPlayers", MAX_PLAYERS),
            gameStarted = json.optBoolean("gameStarted", false),
            players = players,
            occupiedSeats = seats,
            openDoors = doors
        )
    }

    fun parseChatMessage(json: JSONObject): ChatMessage {
        return ChatMessage(
            id = json.optString("id", System.nanoTime().toString()),
            senderId = json.optString("senderId", ""),
            senderName = json.optString("senderName", "Student"),
            characterName = json.optString("characterName", "Student"),
            text = json.optString("text", ""),
            isLocal = json.optBoolean("isLocal", false),
            timestampLabel = json.optString("timestampLabel", "Now")
        )
    }
}
