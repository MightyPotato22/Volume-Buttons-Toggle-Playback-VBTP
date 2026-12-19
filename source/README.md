# VBPT for Android 8.0 and later

Open VBPT and follow the setup prompt. In Android Accessibility settings, enable VBPT volume shortcuts under installed or downloaded apps. Android may restrict accessibility for sideloaded apps. Review the source and permissions before granting access. You can turn the service off in the same settings.

Start music in a media app. Press both volume keys together or double-tap either key to play or pause. Hold up for next track or down for previous. A single tap adjusts media volume after the tap window when double tap is assigned. With all gestures for a key including Both buttons disabled, Android handles that key directly. The default window is 250 ms and the hold threshold is 600 ms. Both buttons must overlap within the window. Android shortcuts, other key-filtering services, lock screen behavior and phone manufacturers can affect key delivery. Use double taps if Android intercepts both keys.

Tap a gesture to replace or remove a step. Add up to 12 steps, including waits from 100 ms to 30 seconds. For example, choose Pause, Wait 5000 ms, Play. Test sends real commands. Leaving the editor stops pending test steps. Save an empty list to turn a gesture off. A new button macro cancels pending steps in the previous one. Changing settings also cancels pending button actions. Waits use Android uptime and can run late during sleep. Media commands depend on the receiving app. VBPT passes volume keys through when Android reports a non-normal audio mode, such as a call.

VBPT keeps preferences locally. It requests key filtering, vibration and audio settings access. It ignores other keys, requests no screen content and has no network permission.

## Build and test

Open this directory in Android Studio with SDK 35, Gradle 8.9 and JDK 17. Run the app module or use an installed Gradle with `gradle :app:assembleDebug`. Local debug builds use a different signing key from the supplied APK. Uninstall the supplied APK before installing a differently signed build, which clears preferences.

Run the standalone timing tests from this directory with a JDK.

```sh
javac -d build/tests tests/GestureTest.java app/src/main/java/app/duet/Gestures.java
java -cp build/tests app.duet.GestureTest
```

## Version 1.1

Install over version 1.0 to retain macros. Check Accessibility if shortcuts are inactive after updating. Clear both hold macros to use hold for repeated volume adjustment. When VBPT handles a key, repeats use a timer and stop on release or after four seconds. Release and press again to continue. A hold assigned to a macro runs that macro once.

Under Timing & feedback, Volume − and Volume + directly adjust media volume. Test vibration requests a 90 ms pulse even if gesture vibration is disabled. Android settings can suppress vibration. If the test works but gesture feedback does not, check Vibrate on gesture and compare results with VBPT open and in the background. Feedback applies to macros only.

## Version 1.2

On Android 13 and later, VBPT uses USAGE_HARDWARE_FEEDBACK for physical button gestures and the matching vibration preview. Standard Android allows this feedback during Battery Saver. Manufacturer power policies and system vibration settings can still suppress it. Older versions of Android keep the previous behavior. No new permissions are needed.

To verify, enable Battery Saver and use Test vibration under Timing & feedback. With Vibrate on gesture enabled, switch to your media player and trigger a configured volume shortcut. Compare with Battery Saver off.

## Version 1.3

The service declares click events scoped to VBPT itself for compatibility with Android service configuration checks. It discards these events and cannot retrieve window content. Volume key filtering still works independently of the UI event filter.

Connection details compares the Android service setting with the live service callback. VBPT stores only the most recent service lifecycle state and time locally. The process exit code is the latest Android ApplicationExitInfo reason for VBPT and can predate the current issue. It does not by itself explain why a switch reverted. No diagnostics are uploaded.

## Version 1.4

With accessibility connected and gestures enabled, turn on Keep shortcuts running. This optional mode starts an ongoing foreground service in the same process as the gesture listener. Allow notification access when prompted to see its notification. The notification opens VBPT. Turning the mode off, pausing gestures or disconnecting accessibility stops the service. Resetting preferences also disables the mode.

To check on a phone, start music, verify a gesture, swipe VBPT out of Recents, wait 30 seconds, then try the gesture again before opening VBPT. Check whether the notification remains. Some manufacturers stop all app services on removal. Check background activity, battery restrictions and auto-start if available, or lock the card in Recents. A force stop requires reopening the app. After restarting the device, open VBPT to start the optional foreground service again. Android alone controls the accessibility switch.

## Version 1.5

Enable Keep shortcuts running before opening Android Accessibility through VBPT. The optional service can wait up to three minutes for setup. It allows up to 30 seconds for Android to rebind after disconnection. It does not change accessibility permissions. Turning off background mode stops the foreground service.

Connection details captures the saved setting, live accessibility connection and foreground service status on returning to VBPT, before the screen tries to start the foreground service. Android battery and background status may omit manufacturer-specific restrictions. The Battery optimization button opens a system list where available.

## Version 1.6

Single taps set the media stream level directly after the double-tap window. An empty hold or a hold containing only Volume up or Volume down repeats the adjustment. Assigning a sequence of multiple actions still plays it once. When no shortcut needs a key, Android handles it directly.

If volume commands are blocked, enable Use system volume keys under Timing & feedback. Android receives the initial key immediately and handles matching volume holds. Double taps and other shortcuts may change volume on the first press. The on-screen volume tests always use the app command and show the reported media level before and after the test.

## Version 1.7

On upgrade, Pass first press to Android starts off even if Use system volume keys was previously enabled. This prevents a volume step during playback gestures. Single taps wait for the double-tap window when a double-tap action is assigned. Confirmed volume commands now use an inactive local MediaSession and its controller. Android retains control of audio routing and may restrict volume changes.

Test at mid-volume. Tap a physical button once, wait a second, then check Connection details for the most recent button volume command and the levels reported by Android. These diagnostics are in memory only. Compare with the Volume + or Volume − test under Timing & feedback. An unchanged value can indicate the device ignored the request or the stream was at its limit.

## Version 1.8

Hide VBPT from Recents defaults to on. Open VBPT from its launcher icon after updating to apply the preference to an existing task. Use Home to leave. You can turn this option off in VBPT. The launcher icon and ongoing foreground notification remain available. This avoids accidental removal through the Recents card. Android controls accessibility and background execution, and manufacturer cleanup actions can still stop the app.

## Screen-off gestures

Version 1.9 adds an optional **Handle gestures with screen off** setting. When Android delivers a volume key event, VBPT briefly holds a partial wake lock so gesture timing and macro waits can finish while the display remains off. This uses additional battery while the option is enabled. Some Android builds do not deliver volume-button events to Accessibility services with the display off, so behavior depends on the phone and firmware. The setting cannot force Android to deliver a blocked event.


## Version 1.10

The app is branded VBPT and now opens in a dark theme by default. Existing settings remain on upgrade.


## Version 1.11

The home screen has been simplified and dark-theme contrast improved across cards, button labels, status text, dividers, and system bars.

## Version 1.12

Open **Settings → Vibration preset** to choose Click, Thump, Double tap, Heartbeat, or Whoop. Tap a preset to preview it, then tap Save to use it for gesture feedback. Thump keeps the original vibration on upgrade. Whoop uses three pulses that build to a stronger finish on phones with vibration amplitude control. Phones without amplitude control use the rhythm of each preset.

## Version 1.13

Choose Open assistant in a gesture macro to request the phone's voice assistant. Android and the assistant app decide whether the request can open, especially while locked or in the background. Power button gestures are handled by Android and the phone manufacturer. The Power button settings button opens Android Settings so you can look for those options.


## Version 1.16

When a double tap is recognized with Pass first press to Android enabled, VBPT restores the media volume to its level before the first press before running the assigned shortcut. This compensates for Android volume changes caused by that first press, including at the volume limits. The shortcut macro can still apply its own volume actions.


## Version 1.17

Triggers can now use ordered volume-button tap sequences of two to eight steps, including mixed sequences such as Up → Down → Down. Longer triggers take priority over shorter matching prefixes. Built-in and custom triggers can be removed from the trigger list. Each trigger has its own action-step macro. When Pass first press to Android is enabled, VBPT restores the media volume to its pre-sequence level after a recognized sequence so Android volume changes from the taps are canceled.


## Version 1.18

After a trigger sequence is recognized, VBPT restores the media volume to its pre-sequence level immediately and rechecks it twice while Android finishes handling the passed key events. The trigger macro starts after that correction window, so explicit volume actions in the macro are preserved.


## Version 1.19

With Pass first press to Android enabled, VBPT lets the first tap reach Android but intercepts a later tap once it can match an active trigger sequence. If that partial sequence fails, VBPT replays the intercepted volume adjustment. This prevents Android from applying the final key step after the volume compensation runs.


## Version 1.20

Volume compensation uses the observed difference from the saved media level. If the sequence started at the minimum or maximum, it applies up to one inverse adjustment per tap; these extra corrections saturate at that saved limit. Away from the limits it applies only the measured number of steps.
