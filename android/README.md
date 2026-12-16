# Nova HDMI — Native Android TV & Amazon Fire Stick Source Selector

Nova HDMI is a native Kotlin & Jetpack Compose for TV application built for **Amazon Fire TV / Fire Stick (Fire OS 6+ / API 25+)** and **Android TV / Google TV (Android 7.1+)**.

## Hardware Requirements & Platform Capabilities

### 1. Physical TV HDMI Switching
Because Android and Amazon Fire OS restrict `android.permission.HDMI_CEC` to `signature|privileged` system apps, third-party apps cannot arbitrarily invoke `HdmiControlManager.portSelect()` on consumer Fire Sticks or Android TV boxes.

Nova HDMI checks `HDMI_CEC` and `TvInputManager` (`TYPE_HDMI`) at runtime and provides **real local-network switching** across:
- **Samsung Smart TV (Tizen)**: Local WebSocket (`ws://` 8001 / `wss://` 8002) with token pairing + Wake-on-LAN.
- **LG webOS TV**: SSAP WebSocket (`ws://` 3000 / `wss://` 3001) with `ssap://tv/switchInput` & `getExternalInputList`.
- **Sony BRAVIA**: JSON-RPC `/sony/avContent` (`setPlayContent`) with `X-Auth-PSK` authentication.
- **Roku TV (ECP)**: HTTP port `8060` (`POST /keypress/InputHDMI1..4` & `/launch/tvinput.hdmi*`).
- **Android TV / Google TV**: Remote Protocol v2 (mTLS port `6467` pairing + port `6466` Protobuf `RemoteKeyInject`) & Philips JointSpace (`1925`).
- **Home Assistant**: REST API (`media_player/select_source`, `script`, `automation`) with Long-Lived Access Token.
- **Network HDMI Matrix / Switch**: Direct TCP socket (TESmart binary / ASCII serial-over-IP) or HTTP IP control.
- **BroadLink RM3 / RM4 / Pro**: Local UDP AES-128-CBC discovery, auth, live IR learning, and IR transmission.
- **Custom HTTP Webhooks**: Configurable `GET` / `POST` / `PUT` with custom headers and JSON body.
- **Android TIF / CEC**: Uses `TvInputManager` passthrough intents on Android TV displays that expose `TYPE_HDMI` inputs, or `HdmiControlManager` if installed as a privileged/system app.

### 2. In-App HDMI Viewing (Media3 / ExoPlayer)
To view an external HDMI device *inside* the Fire Stick app without changing TV inputs, connect an **HDMI-to-IP hardware encoder** (RTSP, HLS, UDP MPEG-TS, or HTTP stream).
- Hardware-accelerated `MediaCodec` decoding via `SurfaceView`
- Configurable buffer presets (`Ultra Low`, `Low Latency`, `Balanced`, `Smooth`) & custom buffer windows
- Live PCM `AudioSyncDelayProcessor` (`0ms` to `+500ms` audio delay)
- Resolution caps (`Native`, `4K`, `1080p`, `720p`, `480p`) and RTSP TCP/UDP transport selection
- **HDCP Compliance**: Nova HDMI does not bypass HDCP or DRM; encrypted HDCP signals require an HDCP-compliant TV input switch rather than an IP encoder.

### 3. Launcher Integration (Projectivy & Nova TV Launcher)
- Toggleable `<activity-alias>` direct shortcut tiles (`HDMI 1..4`, `PlayStation`, `Xbox`, `Nintendo Switch`) in **Launcher Integration**.
- Deep links: `novahdmi://switch/<source_id>`, `novahdmi://watch/<source_id>`, `novahdmi://setup`.
- Direct intent: `com.novahdmi.app.ACTION_SWITCH_SOURCE` with string extra `source_id`.

## Building & Installing the Signed APK

### Option A: Direct APK via GitHub (Automated Cloud Build)
Push this repository to GitHub. The workflow at `.github/workflows/build-apk.yml` automatically runs unit tests, builds a signed `release` APK, verifies its signature with `apksigner`, and publishes the direct `.apk` in two places:
- **Directly in the repository**: `apk/nova-hdmi-release-signed.apk`
- **GitHub Releases (recommended for Fire Stick Downloader)**: `https://github.com/<owner>/<repo>/releases/latest/download/nova-hdmi-release-signed.apk`
- **Workflow artifact**: `nova-hdmi-signed-apk`

*(Optional: Add `NOVA_KEYSTORE_BASE64`, `NOVA_KEYSTORE_PASSWORD`, `NOVA_KEY_ALIAS`, and `NOVA_KEY_PASSWORD` in GitHub Repository Secrets to sign with your persistent keystore across updates.)*

### Option B: Local Android Studio
1. Open the `/android` folder in Android Studio (JDK 17, Android SDK 35).
2. Generate a keystore at `android/keystore/nova-hdmi-release.jks` (or use `Build > Generate Signed Bundle / APK`).
3. Sideload onto Fire Stick / Android TV:
   ```bash
   adb connect <FIRE_STICK_IP>:5555
   adb install -r nova-hdmi-release-signed.apk
   ```
