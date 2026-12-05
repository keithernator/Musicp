#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
cd "$ROOT_DIR"

if [ ! -f debug.keystore ] && [ -f debug.keystore.base64 ]; then
  if base64 --help 2>&1 | grep -q -- "-d"; then
    base64 -d debug.keystore.base64 > debug.keystore
  else
    base64 -D debug.keystore.base64 > debug.keystore
  fi
fi

if [ ! -f .env ] && [ -f .env.example ]; then
  cp .env.example .env
fi

chmod +x gradlew
./gradlew :app:assembleDebug --no-daemon

mkdir -p dist
APK_PATH="$(find app/build/outputs/apk/debug -maxdepth 2 -type f -name '*.apk' | head -n 1)"
if [ -z "$APK_PATH" ] || [ ! -f "$APK_PATH" ]; then
  echo "Build finished, but no APK was found under app/build/outputs/apk/debug."
  exit 1
fi

cp "$APK_PATH" dist/LyriPulse-android.apk
echo "Built APK ready at: $ROOT_DIR/dist/LyriPulse-android.apk"
