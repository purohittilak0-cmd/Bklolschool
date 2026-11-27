const http = require("http");
const { WebSocketServer } = require("ws");

const PORT = process.env.PORT || 3001;
const MAX_PLAYERS = 7;

const VALID_CHARACTERS = new Set([
  "tilak",
  "shreedhar",
  "anuj",
  "chandan",
  "yuvraj",
  "ayan",
  "tejesvini",
]);

const rooms = new Map(); // roomCode -> roomState
const clients = new Map(); // ws -> { playerId, roomCode, lastChatAt }

function sanitizeChat(raw) {
  return String(raw || "")
    .replace(/<[^>]*>/g, "")
    .replace(/\s+/g, " ")
    .trim()
    .slice(0, 160);
}

function sanitizeName(raw) {
  const cleaned = String(raw || "")
    .replace(/[^A-Za-z0-9 _-]/g, "")
    .trim();
  return (cleaned || "Student").slice(0, 18);
}

function validateRoomCode(raw) {
  return String(raw || "")
    .toUpperCase()
    .replace(/[^A-Z0-9]/g, "")
    .slice(0, 10);
}

function generateRoomCode() {
  const prefixes = ["VIDYA", "CLASS", "CAMPUS", "SCHOOL", "BELL", "FRIEND"];
  let code = "";
  do {
    code = `${prefixes[Math.floor(Math.random() * prefixes.length)]}${Math.floor(10 + Math.random() * 90)}`;
  } while (rooms.has(code));
  return code;
}

function broadcastRoom(roomCode) {
  const room = rooms.get(roomCode);
  if (!room) return;
  const payload = JSON.stringify({
    type: "ROOM_STATE",
    roomCode: room.roomCode,
    hostId: room.hostId,
    maxPlayers: MAX_PLAYERS,
    gameStarted: room.gameStarted,
    players: room.players,
    occupiedSeats: room.occupiedSeats,
    openDoors: Array.from(room.openDoors),
  });
  for (const [ws, meta] of clients.entries()) {
    if (meta.roomCode === roomCode && ws.readyState === 1) {
      ws.send(payload);
    }
  }
}

function sendError(ws, message) {
  if (ws.readyState === 1) {
    ws.send(JSON.stringify({ type: "ERROR", message }));
  }
}

const server = http.createServer((req, res) => {
  res.writeHead(200, { "Content-Type": "application/json" });
  res.end(
    JSON.stringify({
      status: "ok",
      service: "school-life-rp-multiplayer",
      activeRooms: rooms.size,
      connectedPlayers: clients.size,
    })
  );
});

const wss = new WebSocketServer({ server });

wss.on("connection", (ws) => {
  const playerId = `p_${Date.now()}_${Math.floor(Math.random() * 10000)}`;
  clients.set(ws, { playerId, roomCode: null, lastChatAt: 0 });

  ws.on("message", (data) => {
    let msg;
    try {
      msg = JSON.parse(data.toString());
    } catch {
      return;
    }

    const meta = clients.get(ws);
    if (!meta) return;

    if (msg.type === "CREATE_ROOM") {
      const code = validateRoomCode(msg.roomCode) || generateRoomCode();
      if (rooms.has(code)) {
        sendError(ws, `Room ${code} already exists.`);
        return;
      }
      const displayName = sanitizeName(msg.displayName);
      const room = {
        roomCode: code,
        hostId: playerId,
        gameStarted: false,
        players: [
          {
            playerId,
            displayName,
            characterId: null,
            isHost: true,
            isReady: false,
            x: 0,
            y: 0,
            z: 40,
            yaw: 180,
            animState: "IDLE",
            activeEmote: null,
            emoteExpiresAt: 0,
            sittingSeatId: null,
            floorLevel: 0,
          },
        ],
        occupiedSeats: {},
        openDoors: new Set(),
      };
      rooms.set(code, room);
      meta.roomCode = code;
      ws.send(JSON.stringify({ type: "WELCOME", playerId }));
      broadcastRoom(code);
      return;
    }

    if (msg.type === "JOIN_ROOM") {
      const code = validateRoomCode(msg.roomCode);
      const room = rooms.get(code);
      if (!room) {
        sendError(ws, `Room "${code}" not found.`);
        return;
      }
      if (room.players.length >= MAX_PLAYERS) {
        sendError(ws, `Room ${code} is full (7/7 players).`);
        return;
      }
      if (room.gameStarted) {
        sendError(ws, `Game has already started in room ${code}.`);
        return;
      }
      const displayName = sanitizeName(msg.displayName);
      room.players.push({
        playerId,
        displayName,
        characterId: null,
        isHost: false,
        isReady: false,
        x: (room.players.length - 3) * 1.8,
        y: 0,
        z: 40,
        yaw: 180,
        animState: "IDLE",
        activeEmote: null,
        emoteExpiresAt: 0,
        sittingSeatId: null,
        floorLevel: 0,
      });
      meta.roomCode = code;
      ws.send(JSON.stringify({ type: "WELCOME", playerId }));
      broadcastRoom(code);
      return;
    }

    const room = rooms.get(meta.roomCode);
    if (!room) return;
    const player = room.players.find((p) => p.playerId === playerId);
    if (!player) return;

    if (msg.type === "SELECT_CHARACTER") {
      if (!VALID_CHARACTERS.has(msg.characterId)) {
        sendError(ws, "Invalid character.");
        return;
      }
      if (player.isReady) {
        sendError(ws, "Unready before changing character.");
        return;
      }
      const owner = room.players.find(
        (p) => p.playerId !== playerId && p.characterId === msg.characterId
      );
      if (owner) {
        sendError(ws, `Character is already taken by ${owner.displayName}.`);
        return;
      }
      player.characterId = msg.characterId;
      broadcastRoom(room.roomCode);
    } else if (msg.type === "TOGGLE_READY") {
      if (!player.characterId) {
        sendError(ws, "Select a character before marking ready.");
        return;
      }
      player.isReady = !player.isReady;
      broadcastRoom(room.roomCode);
    } else if (msg.type === "START_GAME") {
      if (room.hostId !== playerId) {
        sendError(ws, "Only the host can start the game.");
        return;
      }
      if (room.players.some((p) => !p.characterId)) {
        sendError(ws, "All players must pick a character first.");
        return;
      }
      if (room.players.some((p) => !p.isReady && !p.isHost)) {
        sendError(ws, "Waiting for all players to mark READY.");
        return;
      }
      room.gameStarted = true;
      broadcastRoom(room.roomCode);
    } else if (msg.type === "PLAYER_UPDATE") {
      player.x = Math.max(-85, Math.min(85, Number(msg.x) || 0));
      player.y = Math.max(-1, Math.min(22, Number(msg.y) || 0));
      player.z = Math.max(-85, Math.min(85, Number(msg.z) || 40));
      player.yaw = Number(msg.yaw) || 180;
      player.animState = String(msg.animState || "IDLE");
      player.floorLevel = Math.max(0, Math.min(3, Number(msg.floorLevel) || 0));
      broadcastRoom(room.roomCode);
    } else if (msg.type === "EMOTE") {
      player.activeEmote = String(msg.emote || "WAVE");
      player.emoteExpiresAt = Date.now() + 3000;
      broadcastRoom(room.roomCode);
    } else if (msg.type === "CHAT") {
      const now = Date.now();
      if (now - meta.lastChatAt < 600) {
        sendError(ws, "Chat rate limit exceeded.");
        return;
      }
      meta.lastChatAt = now;
      const text = sanitizeChat(msg.text);
      if (!text) return;
      const isLocal = Boolean(msg.isLocal);
      const chatPayload = JSON.stringify({
        type: "CHAT",
        id: `${now}_${playerId}`,
        senderId: playerId,
        senderName: player.displayName,
        characterName: player.characterId || player.displayName,
        text,
        isLocal,
        timestampLabel: new Date().toTimeString().slice(0, 5),
      });
      for (const [targetWs, targetMeta] of clients.entries()) {
        if (targetMeta.roomCode !== room.roomCode || targetWs.readyState !== 1) continue;
        if (!isLocal) {
          targetWs.send(chatPayload);
        } else {
          const receiver = room.players.find((p) => p.playerId === targetMeta.playerId);
          if (receiver) {
            const dx = receiver.x - player.x;
            const dy = receiver.y - player.y;
            const dz = receiver.z - player.z;
            if (dx * dx + dy * dy + dz * dz <= 225) {
              targetWs.send(chatPayload);
            }
          }
        }
      }
    } else if (msg.type === "SEAT_CLAIM") {
      const seatId = String(msg.seatId || "");
      if (room.occupiedSeats[seatId] && room.occupiedSeats[seatId] !== playerId) {
        sendError(ws, "Seat already occupied.");
        return;
      }
      for (const [s, owner] of Object.entries(room.occupiedSeats)) {
        if (owner === playerId) delete room.occupiedSeats[s];
      }
      room.occupiedSeats[seatId] = playerId;
      player.sittingSeatId = seatId;
      player.x = Number(msg.x) || player.x;
      player.y = Number(msg.y) || player.y;
      player.z = Number(msg.z) || player.z;
      player.yaw = Number(msg.yaw) || player.yaw;
      player.animState = "SIT";
      broadcastRoom(room.roomCode);
    } else if (msg.type === "SEAT_RELEASE") {
      for (const [s, owner] of Object.entries(room.occupiedSeats)) {
        if (owner === playerId) delete room.occupiedSeats[s];
      }
      player.sittingSeatId = null;
      player.animState = "IDLE";
      broadcastRoom(room.roomCode);
    } else if (msg.type === "DOOR_TOGGLE") {
      const doorId = String(msg.doorId || "");
      if (room.openDoors.has(doorId)) room.openDoors.delete(doorId);
      else room.openDoors.add(doorId);
      broadcastRoom(room.roomCode);
    }
  });

  ws.on("close", () => {
    const meta = clients.get(ws);
    clients.delete(ws);
    if (!meta || !meta.roomCode) return;
    const room = rooms.get(meta.roomCode);
    if (!room) return;
    room.players = room.players.filter((p) => p.playerId !== meta.playerId);
    for (const [s, owner] of Object.entries(room.occupiedSeats)) {
      if (owner === meta.playerId) delete room.occupiedSeats[s];
    }
    if (room.players.length === 0) {
      rooms.delete(meta.roomCode);
    } else {
      if (room.hostId === meta.playerId) {
        room.hostId = room.players[0].playerId;
        room.players[0].isHost = true;
      }
      broadcastRoom(meta.roomCode);
    }
  });
});

server.listen(PORT, () => {
  console.log(`School Life RP multiplayer server listening on port ${PORT}`);
});
