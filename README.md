# VBPT for Android: Volume Button Playback Controls

VBPT (Volume Buttons Toggle Playback) is an experimental Android app that maps physical volume-button gestures to music playback and custom macros. Use Android volume buttons to play or pause, skip tracks, or run actions with configurable waits.

## Download

Download and install [VBPT v1.8](VBPT-1.8.apk) on Android 8.0 or newer. The Android Studio project is in [VBPT-1.8-source.zip](VBPT-1.8-source.zip).

## Features

- Play or pause with both volume buttons or double-tap gestures
- Configure single-press and hold actions for media playback
- Build macros from playback and volume actions with adjustable waits
- Adjust gesture timing and vibration feedback
- Run a foreground notification mode for background use

## Setup

1. Install the APK and open VBPT.
2. Enable **Duet volume shortcuts** in Android Accessibility settings.
3. Configure gestures and macros in the app.
4. Check **Connection details** if Android disconnects Accessibility.

Android requires Accessibility access to detect hardware volume-button gestures across apps. VBPT does not request screen-content access and has no network permission. It cannot grant or restore its own Accessibility access.

## Compatibility and known issue

VBPT requires Android 8.0 or later. This build is experimental. On a Vivo iQOO Neo 9S Pro running Android 17, Accessibility has repeatedly switched off when leaving the settings screen, including with Battery Saver off. That issue remains unresolved. Android and phone manufacturers control this permission and background behavior.

Media commands depend on the music player. Some devices intercept the simultaneous volume-button gesture. Use double-tap if that gesture is intercepted.

## Source

The source archive contains the Android project. See the app README for build instructions and implementation notes.

## Search phrases

Android volume button play pause, Android physical button media controls, volume button playback toggle, volume button macro app, Android accessibility media shortcut, customize hardware volume buttons.
