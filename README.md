# LyriPulse

Minimal pure-black and dark-gray Android music player with white-glow beat-synced floating lyrics, multi-file audio importing, and a universal tap-through **Display Over Apps** top-banner overlay.

## Get the APK

### Option 1: GitHub Releases & Actions Artifact
Every push to any branch, any tag, or published GitHub Release builds `LyriPulse-android.apk`:

1. Open the **Releases** section of your GitHub repository and download **`LyriPulse-android.apk`** from the **latest** release (or your tagged release).
2. If your repo restricts release creation, open the **Actions** tab, click the latest **Build & Publish Android APK** workflow run, and download **`LyriPulse-APK`** under **Artifacts**.

> Make sure **Settings → Actions → General → Workflow permissions** is set to **Read and write permissions** so GitHub Actions can attach APKs to Releases. Also note that pushing `.github/workflows/` from third-party integrations requires GitHub `workflow` permission—if the **Actions** tab shows no workflow, export the ZIP or push via Git CLI.

### Option 2: Generate APK in Google AI Studio
Open the **Settings** menu in Google AI Studio and select **Generate APK / AAB** to download a ready-to-install APK directly without GitHub.

### Option 3: Build Locally in One Command
Export the project ZIP (or clone from GitHub) with JDK 21 + Android SDK installed, then run:
- **macOS / Linux:** `chmod +x build-apk.sh && ./build-apk.sh`
- **Windows:** `build-apk.bat`

Your installable APK will be saved to `dist/LyriPulse-android.apk`.

## Features

- **Minimal Black & Gray Menu:** Clean Home and Search tabs with instant search across track titles, artists, and lyric lines.
- **Any Audio & Lyrics Format:** Add single or multiple local audio files (MP3, WAV, FLAC, M4A, OGG, AAC, Opus) or HTTP/HLS stream URLs, plus `.lrc`, `.srt`, plain-text auto-timing, and **Live Tap-to-Sync**.
- **Universal Floating Lyrics:** Enable **Float / Display Over Apps** to project a tap-through white-glow floating lyrics banner above any app on your device.
- **Gemini AI Lyrics & FX Director:** Generate or translate/format timestamped `.lrc` lyrics and auto-tune beat-synced FX presets with Firebase AI Logic & App Check.
- **Cloud Sync & FX Studio:** Sign in with Google to sync your library and presets via Cloud Firestore, and customize motion physics, white-glow intensity, beat target band, visualizer layer, typography, and sync timing.
