# TASKCORE Android

TASKCORE is a Python/Kivy Android app prototype with a SQLite task registry, interval scheduler, reminders, file report/copy task types, and basic device/network interface statistics.

## Current limits
- The scheduler runs in the app process. This first APK is not a guaranteed persistent 24/7 service.
- Android may stop background processes. A production continuous mode requires a correctly declared Android foreground service with a persistent notification and an appropriate Android 14+ service type.
- For deferrable periodic work, integrate Android WorkManager (periodic work has a platform minimum interval, generally 15 minutes).
- Network counters are device/interface totals, not per-app attribution.
- File access is constrained by Android scoped storage. Add the Android system file picker before accessing arbitrary user files.
- Online tracking is limited to the owner's device connectivity and network counters; no covert person/location tracking is implemented.

## Build
This project uses Buildozer/python-for-android. GitHub Actions builds the debug APK on a cloud runner. Open Actions > TASKCORE Android APK > Run workflow, then download the taskcore-debug artifact.

## Safety
Only add file paths and automation tasks you own or are authorized to access. Custom script execution is not enabled in this initial Android build.
