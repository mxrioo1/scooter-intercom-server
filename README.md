# ScooterIntercom

Intercomunicador WebRTC para cascos de scooter eléctrico.

## Setup

### 1. Servidor de señalización
```bash
cd server_signal
npm install
node server.js
```
Despliégalo en Railway / Fly.io / VPS y usa la URL `wss://tu-dominio` en:
`app/src/main/java/com/scooterintercom/ui/MainActivity.kt` → constante `SIGNALING_URL`

### 2. App Android
- Abre el proyecto en **Android Studio Hedgehog** o superior.
- Cambia `SIGNALING_URL` a tu servidor WebSocket.
- Build → Run (minSdk 26 / Android 8+).

## Permisos requeridos
- RECORD_AUDIO
- BLUETOOTH_CONNECT
- MODIFY_AUDIO_SETTINGS
- INTERNET / FOREGROUND_SERVICE

## Arquitectura
```
data/        → SignalingClient (WebSocket)
domain/      → NoiseGate (audio level detection)
webrtc/      → WebRTCManager (PeerConnection)
music/       → MusicService (ExoPlayer foreground) + MusicPlaylistManager
ui/          → MainActivity + Compose screens + components
server_signal/ → Node.js WebSocket signaling server
```
