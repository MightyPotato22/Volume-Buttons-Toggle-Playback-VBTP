# VBPT for Android — Volume Buttons Toggle Playback

Use the physical volume buttons on your Android phone to play or pause music, skip tracks, and run custom macros. Assign actions to double taps, holds, or a press of both volume buttons.

**[Download Volume Button Playback Controls v1.16](Volume-Button-Playback-Controls.apk)** · [Android Studio source](source/)

## Features

- Play, pause, or skip tracks with configurable volume button gestures.
- Build macros with several actions and adjustable waits.
- Preview five vibration presets, including Heartbeat and Whoop.
- Adjust tap and hold timing. Dark theme is on by default.

## Install on Android

1. Download and install the APK on Android 8.0 or later.
2. Open **VBPT** and enable **VBPT volume shortcuts** in Android Accessibility.
3. Tap a gesture to edit its actions. Open **Settings → Vibration preset** to preview or choose feedback.

## Compatibility

This build is experimental. Accessibility shutoff was reported on a Vivo iQOO Neo 9S Pro running Android 17. On some devices, including the reported iQOO, volume presses may never reach VBPT while the screen is off and playback is paused. Media controls also depend on the receiving player.

VBPT uses Accessibility to detect physical volume keys across apps. It requests no screen content or network access.

## Source

Open the [Android Studio project](source/README.md) to build the app and read the technical notes.
