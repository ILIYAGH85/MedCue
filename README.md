# MedCue

An offline-first Android medication reminder app built with Kotlin, Jetpack Compose, Material 3, Room, Coroutines and Flow.

## Features
- Create medicine schedules with a dose, repeat interval and first reminder time.
- Choose from a broad colour palette or select a custom hue from the colour spectrum.
- Export all schedules to a readable plain-text `.txt` file.
- Import the same text file on another phone. Each imported schedule is saved locally and its reminder is scheduled.
- Combine medicines that are due within 30 minutes into one notification.
- Restore active reminders after device restart.
- View a local dose-history screen.
- Includes a MedCue pill-and-clock launcher icon.
- No account or cloud service is required.

## Schedule transfer format
The exported text file contains one block per medicine. Each block includes the medicine name, dose, method, interval method, interval, next reminder, colour and enabled state. Keep the text file private if it contains personal medication information.

## Build
GitHub Actions builds a debug APK on every push to `main`.

Open **Actions → Build MedCue APK → latest successful run → Artifacts → MedCue-debug-apk**.

For a local build, use Android Studio with JDK 17 and run:
```bash
gradle --no-daemon assembleDebug
```

## Android permissions and settings
Android 13+ asks for notification permission. Android 12+ may require the user to allow exact alarms in system settings. Some device manufacturers restrict background activity. If reminders are late, allow MedCue to run in the background and disable battery optimisation for the app.

## Important
MedCue is a reminder and record-keeping tool. It does not recommend doses or replace medical advice. Always follow the prescription label and the instructions from your clinician.
