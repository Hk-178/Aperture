#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")" && pwd)"
APK="$ROOT/../dist/aperture.apk"

if ! command -v adb >/dev/null 2>&1; then
  echo "adb not found. Install Android platform-tools first." >&2
  exit 1
fi

if ! adb get-state >/dev/null 2>&1; then
  echo "No Android device/emulator connected." >&2
  exit 1
fi

if [ -f "$APK" ]; then
  adb install -r "$APK"
fi

adb shell mkdir -p \
  /sdcard/DCIM/Camera \
  /sdcard/Pictures/Travel \
  /sdcard/Pictures/Everyday \
  /sdcard/Pictures/Panorama \
  /sdcard/Movies \
  /sdcard/Pictures/GIF

adb push "$ROOT/photos/Camera/." /sdcard/DCIM/Camera/
adb push "$ROOT/photos/Travel/." /sdcard/Pictures/Travel/
adb push "$ROOT/photos/Everyday/." /sdcard/Pictures/Everyday/
adb push "$ROOT/photos/Panorama/." /sdcard/Pictures/Panorama/
adb push "$ROOT/videos/." /sdcard/Movies/
adb push "$ROOT/gifs/." /sdcard/Pictures/GIF/

# Index the new files into MediaStore.
adb shell content call --uri content://media --method scan_volume --arg external_primary >/dev/null 2>&1 || true

# Grant media permissions (Android 13+); ignore failures on older versions.
adb shell pm grant com.aperture.gallery android.permission.READ_MEDIA_IMAGES >/dev/null 2>&1 || true
adb shell pm grant com.aperture.gallery android.permission.READ_MEDIA_VIDEO >/dev/null 2>&1 || true

adb shell am force-stop com.aperture.gallery >/dev/null 2>&1 || true
echo "Demo media pushed. Open Aperture and allow photo access if prompted."
