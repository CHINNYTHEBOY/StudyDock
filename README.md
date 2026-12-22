# StudyDock — Kotlin Android project

This is the Kotlin + Jetpack Compose version of StudyDock.

## Included in this rebuild
- Persistent bottom navigation across all screens.
- Y2K blue/aqua/lilac styling with a working light/dark theme switch.
- Animated screen transitions.
- Upload picker for images and PDFs, image previews, open and remove actions.
- Local persistence for document URIs, task list/order/completion, alarms and theme preference.
- Tasks with whole-row completion, priorities, optional due-date labels, swipe-to-delete, and drag up/down to reorder.
- Alarm creation, one-time/daily labels, notification permission prompt, and daily alarm rescheduling.

## Build an APK on GitHub
This repository-root project includes `.github/workflows/android.yml`. Put the *contents* of this project at the root of your GitHub repository (so `app/` and `build.gradle.kts` are at the top level). Push to `main`, or open **Actions → Build StudyDock APK → Run workflow**.

When the run finishes green, open that run, scroll to **Artifacts**, and download `StudyDock-debug-apk`. Extract the ZIP and install the APK on your Android phone. If Android asks, allow installation from your browser/file manager.

## Important limitations
- PDFs are opened using an installed PDF viewer; they are not rendered inside StudyDock yet.
- Due dates are currently free-text labels (for example `24 Dec`), not calendar notifications.
- Android may require the user to grant exact-alarm access in system settings. Notification permission is requested on Android 13+.
- Data is stored locally on this device; uninstalling or clearing app data removes it. Back up important documents separately.
- This source update has not been compiled on a physical device in this environment. GitHub Actions is the build verification step; check its logs if it reports an error.
