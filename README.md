# Kin Keeper

## Build the APK

### Android Studio (recommended)
1. Unzip, then in Android Studio choose Open and select the KinKeeper folder.
2. Let it sync (needs internet the first time).
3. Connect your phone with USB debugging on and press Run,
   or choose Build > Build APK(s).

### GitHub (no install)
1. Create a repository and upload the CONTENTS of the KinKeeper folder,
   including the hidden .github folder.
2. Open the Actions tab, wait for "Build APK", and download KinKeeper-apk.
3. Unzip it and install app-debug.apk on your phone.

## Important
- Your data lives only inside the app. Uninstalling it deletes everything.
- APKs built on GitHub are signed with a new key each time, so a newer build
  cannot install over an older one. For updates, build in Android Studio on
  the same computer.
