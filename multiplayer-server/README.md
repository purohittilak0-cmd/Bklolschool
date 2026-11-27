# School Life RP — Multiplayer Server

Authoritative real-time multiplayer backend for **School Life RP** (max 7 players per room, character ownership locking, seat locking, chat sanitization & rate-limiting, host transfer).

## Quick Start (Local / LAN / Android Emulator)

```bash
cd multiplayer-server
npm install
npm start
```

The server listens on port `3001` (`ws://localhost:3001` or `ws://10.0.2.2:3001` from the Android Emulator).

## Android Embedded LAN Host

No external server is required for friends on the same Wi-Fi network: tap **HOST LAN ROOM** inside the app's Lobby, share your Room Code and displayed `ws://<LAN-IP>:3001` address, and friends can join directly.

## Cloud Deployment

Deploy `/multiplayer-server` to any Node.js host (Render, Railway, Fly.io) and enter your `wss://your-app.domain` URL in **Settings -> Multiplayer Server URL** or directly in the Lobby's Join Room dialog.
