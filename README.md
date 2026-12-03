# Compass Vault

Native Android launcher disguised as a compass. The user can set it as the default Home app, then choose which launchable apps are omitted from the Compass Vault app drawer. Seven taps on the compass opens the PIN-protected management area.

## Important platform behaviour
- This is a custom Home/launcher app. App hiding only applies while Compass Vault is the selected default launcher.
- It does not uninstall, disable, or cryptographically conceal other apps, and it cannot prevent access through Android Settings or another launcher.
- No root access is required.
- First launch asks the user to create a PIN. The PIN is stored as a salted PBKDF2 hash.
- The first MVP focuses on app-drawer filtering and the compass disguise. Private file storage and encrypted backups are planned follow-up features.

## Build
Open this repository in GitHub Actions. The workflow builds a debug APK and uploads it as a workflow artifact.

## Install
Download the APK from the successful **Build Compass Vault APK** workflow run, install it, open Compass Vault, and choose it as the default Home app when prompted in Android settings.
