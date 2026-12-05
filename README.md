# MedCue

An offline-first Android medication reminder app built with Kotlin, Jetpack Compose, Material 3, Room, Coroutines and Flow.

## Features in this first build
- Store medicine names, dose descriptions and repeat intervals locally.
- Set the first reminder time.
- Schedule reminders with AlarmManager.
- Restore reminders after device restart.
- Show notification reminders.
- View a local dose-history screen (history recording and richer dose actions are next development items).
- No account or cloud service is required.

## Build
GitHub Actions builds a debug APK on every push to `main`, and on manual workflow dispatch.

Open **Actions → Build MedCue APK → latest successful run → Artifacts → MedCue-debug-apk**.

For a local build, use Android Studio with JDK 17 and run:
```bash
gradle assembleDebug
```

## Android permissions and device settings
Android 13+ asks for notification permission. Android 12+ may require the user to allow exact alarms in system settings. Some device manufacturers also restrict background activity. If reminders are late on a Realme device, allow MedCue to run in the background and disable battery optimisation for the app.

## Important
MedCue is a reminder and record-keeping tool. It does not recommend doses or replace medical advice. Always follow the prescription label and the instructions from your clinician.

## Current scope
This is the initial working foundation. Snooze, fixed-time schedules, dose-taken actions, editing, and a complete adherence history are planned for follow-up releases.
