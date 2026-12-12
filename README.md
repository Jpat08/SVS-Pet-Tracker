# SvS Pet Tracker

Offline native Android 11–16 overlay. Enter up to six names and tap **Save & show overlay**. Enable **Appear on top** for SvS Pet Tracker and return. Drag the title or the collapsed paw. Tap − to collapse, the paw to expand, or × to close. The app never reads the screen or operates the game.

Start turns a green name yellow for two hours. Red means expired. Reset clears one timer. Tap Reset all twice within three seconds to clear all timers. Saving a changed name resets that slot. Deadlines use the device clock and persist through app closure and restart. Reopen the overlay manually after a reboot. Android may hide overlays on protected screens.

## Build

Use Actions → Android APK → Run workflow, then extract the APK from the artifact ZIP. Standard GitHub-hosted Linux runners are free for this public repository.

Or run `bash build.sh` with JDK 21, zip, ANDROID_HOME, SDK platform 36 and build tools 36.0.0. The script creates a local test signing key under ~/.android. Each fresh runner generates a different key. To replace an installation signed by a different key, uninstall the previous build first, which clears saved data. Keep signing keys private.
