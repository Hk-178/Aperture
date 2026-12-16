# Demo media for screenshots and testing

This folder contains a safe sample library for taking Aperture screenshots in an emulator or a separate Android user/profile without touching your personal photos.

It includes:
- 22 JPG photos across **Camera**, **Travel** and **Everyday** albums
- 1 wide panorama in **Panorama**
- 2 short MP4 videos in **Movies**
- 1 animated GIF in **GIF**

See [`CREDITS.md`](CREDITS.md) for sources and licenses. These files are for testing/screenshots only and are not bundled in the APK.

## Push to an emulator (or a secondary user/profile)

From the repository root:

```bash
bash demo-media/push-demo-media.sh
```

The script installs `dist/aperture.apk`, copies the files into the emulator's media folders, triggers a MediaStore scan and grants photo/video permissions. Restart the emulator if the scan is slow, then open Aperture.

## Capture screenshots directly to your computer

```bash
mkdir -p screenshots
adb exec-out screencap -p > screenshots/01-photos.png
```

No screenshot files are created on Android, so nothing is added to the gallery.

## Optional clean status bar

```bash
adb shell settings put global sysui_demo_allowed 1
adb shell am broadcast -a com.android.systemui.demo -e command enter
adb shell am broadcast -a com.android.systemui.demo -e command clock -e hhmm 1000
adb shell am broadcast -a com.android.systemui.demo -e command battery -e level 100 -e plugged false
adb shell am broadcast -a com.android.systemui.demo -e command notifications -e visible false
```

Exit when finished:

```bash
adb shell am broadcast -a com.android.systemui.demo -e command exit
```
