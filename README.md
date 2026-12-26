<div align="center">

<img src="assets/icon.svg" alt="" width="112">

# cupy

<p><strong>What you copied, a swipe away.</strong></p>

<img src="assets/screenshot.png" alt="cupy on a phone: the clips as cards in two columns, and the panel over another app" width="720">

</div>

cupy keeps the text and images you copy on an Android phone. Pull the handle at the edge of the screen in any app, tap a clip, and paste it.

- Tap a clip to copy it again. Swipe it right to pin it, left to delete it, or hold it for both and to edit its text. In the panel, hold it.
- Hold the handle to move it up or down. Its side, size, color and opacity are in Settings, under Edge panel.
- It keeps the last 500 clips. Pinned ones stay.
- What an app marks as sensitive, such as a password, is kept hidden until you ask to see it.
- Some banks' apps refuse to run while any app has accessibility. The figure at the top of the panel turns cupy's off. The handle stays, and cupy then saves only what is on the clipboard when you open the panel.
- Nothing leaves the phone. cupy has no permission to use the internet and is left out of Android's backups.

## Install

Download the APK from [Releases](https://github.com/dagimg-dot/Cupy/releases/latest) and open it on the phone. It needs Android 9 or later.

To build it instead: a JDK 17 and the Android SDK, whose folder goes in `local.properties` as `sdk.dir=/path/to/Sdk`.

```sh
./gradlew --no-daemon :app:assembleRelease
adb install -r app/build/outputs/apk/release/app-release.apk
```

Then open cupy and allow it under accessibility. Android lets an app read the clipboard only while its window is in front, and this is how cupy notices a copy and draws the handle. If you installed the APK from a file and the switch is grey, open App info for cupy, then the menu at the top right, and choose "Allow restricted settings".

Android shows "cupy pasted from your clipboard" when a copy is saved. That message is Android's own. To be rid of it, for every app, turn off "Show clipboard access" in the phone's privacy settings.

The app is signed with `cupy.keystore`, which Git ignores. Keep that file: a build signed with another key can't update an app that is installed.

## Coming from Glide or Slat

This app began as Glide in January 2026 and became Slat that September. cupy is the same idea, written again from the start.

Android sees it as a separate app, so it doesn't update Glide or Slat, and its history starts empty. Turn the old one off, or there will be two handles.

## Credits

Based on Slat (GPL-3.0). The look comes from doto. Themes ported from vicinae (GPL-3.0), palettes by their authors. Lexend is under the SIL Open Font License.
