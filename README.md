# AirMic

Turn your Android phone into a low-latency live microphone / mini-PA system for a connected Bluetooth speaker.

Built in **Kotlin** with **Jetpack Compose** and **Material 3**, AirMic routes your phone's built-in microphone directly to a connected **Bluetooth A2DP** speaker (or wired/USB audio output) without dropping into low-quality HFP/call mode.

## Features

- **A2DP-Safe Audio Routing** — Keeps `AudioManager` in `MODE_NORMAL`, uses `USAGE_MEDIA` + `CONTENT_TYPE_SPEECH` for playback, `AudioSource.MIC` pinned to the built-in mic (`TYPE_BUILTIN_MIC`), and pins output to Bluetooth A2DP (falling back to wired/USB, then default).
- **Low-Latency Kotlin Audio Engine** — Dedicated `THREAD_PRIORITY_URGENT_AUDIO` thread running `AudioRecord` → DSP → `AudioTrack` with `PERFORMANCE_MODE_LOW_LATENCY` and minimal hardware-aligned buffers. Displays live sample rate, buffer sizes, and estimated app buffer latency.
- **Built-in DSP Pipeline** (zero-allocation):
  - **Gain Boost** (`-6 dB` to `+12 dB`)
  - **Soft Limiter** (`tanh` soft-knee curve) to prevent clipping and tame feedback squeal
  - **Noise Gate** slider with smooth attack/release envelope to mute room background noise
- **Announcement Chime** — Synthesized two-tone "ding-dong" chime (E5 → C5) that plays smoothly whether muted or live.
- **Push-to-Talk & Toggle Modes** — Large central mic button supporting both **Hold to Talk (PTT)** and **Tap On / Off (Toggle)** with haptic feedback.
- **Live Audio Level Meter** — Real-time waveform bars + horizontal VU meter with peak hold, gate state, and limiting indicator. Preview works even while muted.
- **Output Device Detection** — Live detection via `AudioDeviceCallback` showing Bluetooth A2DP / LE Audio, Wired / AUX / USB, or Phone Speaker, with a feedback-risk warning when no external speaker is connected.
- **Background Keep-Alive** — Optional `microphone` foreground service with a persistent notification and quick Stop action.
- **Dark-Mode-First UI** — High-contrast, one-handed interface with unmistakable **LIVE ON AIR** / **MUTED** status.

## Latency Note

The app displays its own **capture + playback buffer latency** (and sample rate). Bluetooth **A2DP** inherently adds ~100–250 ms of wireless codec/transport delay outside any app's control. For the lowest possible delay, use a wired AUX/USB speaker.

## Requirements

- **Android:** `minSdk 26` (Android 8.0) · `targetSdk 35` (Android 15)
- **Build tools:** JDK 17, Android SDK Platform 35, Gradle (wrapper included)

## Build & Install

```bash
# Clone the repo
git clone https://github.com/ivanhashmi/AirMic.git
cd AirMic

# Build the debug APK (set JAVA_HOME to your JDK 17 if needed)
./gradlew assembleDebug

# Install on a connected Android device via ADB
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

On macOS with Homebrew OpenJDK 17:
```bash
JAVA_HOME=/opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home ./gradlew assembleDebug
```

Or open the folder directly in **Android Studio** and run it on your device.

## Permissions

| Permission | Purpose |
| :--- | :--- |
| `RECORD_AUDIO` | Capture voice from the built-in microphone |
| `BLUETOOTH_CONNECT` | Identify connected Bluetooth speakers (Android 12+) |
| `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_MICROPHONE` | Keep audio routing alive in the background |
| `POST_NOTIFICATIONS` | Show the foreground service status notification (Android 13+) |

## Project Structure

```text
app/src/main/java/com/airmic/app/
├── AirMicApplication.kt          # App-scoped AudioEngine & OutputDeviceMonitor
├── MainActivity.kt               # Edge-to-edge host & runtime permission flow
├── audio/
│   ├── AudioEngine.kt            # Engine interface & stats model
│   ├── LowLatencyAudioEngine.kt  # AudioRecord -> DSP -> AudioTrack loop
│   ├── AudioDspProcessor.kt      # Noise gate, gain boost, soft limiter, metering
│   ├── ChimeGenerator.kt         # Synthesized two-tone ding-dong chime
│   └── OutputDeviceMonitor.kt    # AudioDeviceCallback device classification
├── service/
│   └── LiveMicService.kt         # Foreground service (type=microphone)
├── ui/
│   ├── AirMicScreen.kt           # Main one-handed Compose screen
│   ├── AirMicViewModel.kt        # State & engine lifecycle coordination
│   ├── model/AirMicUiState.kt
│   ├── theme/                    # Dark-mode-first Material 3 palette & type
│   └── components/               # Banner, device pill, meter, mic button, controls
└── util/
    └── PermissionHelper.kt       # Runtime permission helpers
```

## Tips for Hosting

- Keep your phone pointed away from the Bluetooth speaker and start with **Gain Boost** at `0 dB` to avoid acoustic feedback.
- Use **PTT (Hold to Talk)** if you want to prevent accidentally leaving the mic live.
- Use the **Noise Gate** slider slightly above room hum so silence stays clean between announcements.
