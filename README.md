# Teldrive Android

Companion Android app for your teldrive v1.8.3 homelab instance.

## What it does
- **QR login** — opens `GET /api/auth/ws` against teldrive, shows the Telegram QR,
  stores the resulting JWT in `EncryptedSharedPreferences`. No docker config changes.
- **File browser** — lists your teldrive root and renders folders / files.
- **401 handling** — when the 30-day JWT expires, the app re-triggers QR login.

## Auth model
| Endpoint | Role |
|---|---|
| `GET /api/auth/ws` | Opens websocket; pushes QR payload; after scan, pushes JWT |
| `Authorization: Bearer ***` | All API calls use this header |
| 401 response | App re-launches `QrLoginScreen` |

Verified live against `http://172.19.0.10:8080/api`:
```
1) GET /files            -> 200
2) GET /events           -> 200
3) GET /version          -> 200  (v1.8.3)
4) GET /users/config     -> 200
5) GET /users/channels   -> 200
6) bad token             -> 401
```

## Project layout
```
app/src/main/kotlin/com/tgdrive/app/
  MainActivity.kt            # Compose app: login screen ↔ files screen
  api/TeldriveClient.kt      # OkHttp client, Bearer JWT, listFiles/getFile/startUpload
  auth/QrLogin.kt            # WebSocket → JWT (RFC 6455 subset, no extra deps)
  auth/TokenStore.kt         # EncryptedSharedPreferences-backed JWT storage
  data/Models.kt             # kotlinx.serialization data classes for teldrive JSON
```

## Building

### Prerequisites
- Android Studio (Electric Hedgehog or newer) **or**
- JDK 17 + Android SDK 34 + deps below

### Build steps
1. Open `teldrive-android/` in Android Studio → **Sync Project with Gradle Files**
   - First sync auto-downloads Gradle 8.7 (`gradle/wrapper/`)
   - First build auto-fetches the Android SDK (or configure in `local.properties`)
2. Point the client at your instance in `MainActivity.kt` (lines 31-33):
   ```kotlin
   private val tdHost = "172.19.0.10"   // or your cloudflared tunnel hostname
   private val tdPort = 8080
   ```
   For remote access, set `tdHost` to your public domain and `tdPort` to 443,
   then switch `tdApiBase` to `https`.
3. **Build** → `Build > Build APK(s)` → `app/build/outputs/apk/debug/app-debug.apk`

### From CLI
```
cd teldrive-android
./gradlew assembleDebug
```

## Known limitations
- `QrLogin` implements only RFC 6455 text frames; no ping/pong, no TLS, no binary.
  Upgrade to OkHttp's `WebSocket` if teldrive ever adds secure WS.
- The app assumes a single user (your teldrive instance). Multi-tenant / device
  switch is not supported — re-login is the model.
