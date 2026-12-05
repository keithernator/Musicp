# LyriPulse

Minimal pure-black and dark-gray Android music player with white-glow beat-synced floating lyrics, multi-file audio importing, and a universal tap-through **Display Over Apps** top-banner overlay.

## Download APK from GitHub

Every push to any branch, any tag, or published GitHub Release automatically builds and attaches `LyriPulse-android.apk`:

1. Open the **Releases** section on the right side of this GitHub repository and download **`LyriPulse-android.apk`** from the **latest** release (or your tagged release).
2. Alternatively, open the **Actions** tab, select the latest **Build & Publish Android APK** run, and download the **`LyriPulse-APK`** artifact.

> If you pushed this project from AI Studio, GitHub Actions starts building the APK automatically within seconds of pushing. Make sure **Settings → Actions → General → Workflow permissions** allows **Read and write permissions** if releases are blocked by repo policy.

## Features

- **Minimal Black & Gray Menu:** Clean Home and Search tabs with instant search across track titles, artists, and lyric lines.
- **Any Audio & Lyrics Format:** Add single or multiple local audio files (MP3, WAV, FLAC, M4A, OGG, AAC, Opus) or HTTP/HLS stream URLs, plus `.lrc`, `.srt`, plain-text auto-timing, and **Live Tap-to-Sync**.
- **Universal Floating Lyrics:** Enable **Float / Display Over Apps** to project a tap-through white-glow floating lyrics banner above any app on your device.
- **Gemini AI Lyrics & FX Director:** Generate or translate/format timestamped `.lrc` lyrics and auto-tune beat-synced FX presets with Firebase AI Logic & App Check.
- **Cloud Sync & FX Studio:** Sign in with Google to sync your library and presets via Cloud Firestore, and customize motion physics, white-glow intensity, beat target band, visualizer layer, typography, and sync timing.
