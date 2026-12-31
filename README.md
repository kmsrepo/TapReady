# TapReady 1.2

A small bilingual Android app that discovers installed NFC host card emulation (HCE) services and requests a temporary foreground preference for one selected service.

## How it works

Android 9+ with host card emulation. English and Korean. Only permission: NFC. No root, network, background service, or memory of card credentials. The private preference file stores only favorite flags by component. The manifest queries only the HOST_APDU_SERVICE intent, not all installed apps.

Normal launch opens a read-only list, **not** an automatic Gov ID preference. Search by app, description, package or service name. Use the star at the right to move a service to Favorites without requesting it. Government ID and Rail Plus start starred if present. Existing long-press launcher shortcuts still request those two services directly. Scans run on each resume or return to the list, not continuously.

Tap a service label to request a temporary foreground preference through Android CardEmulation.setPreferredService. Keep this screen open. Prepare again releases and requests the same preference. Release and show list, Close, leaving the activity or the 30-second timeout releases the preference. If an app needs its own payment screen, activation or authentication, use that app directly. Choosing a foreground service can temporarily affect which app receives a tap, even for payments. TapReady does not rewrite default wallet settings or register AIDs.

Discovery checks the visible current-profile host service declarations, binding permission, NFC permission and XML root. It cannot establish active AIDs, provisioning, HCE connection state, or reader acceptance. Some entries are system utilities, not cards. This is not a reader detector, an NFC-F selector, or a secure-element/eSIM tool. It never processes APDUs.

## Build
Use an Android SDK with platform android-35 and build-tools 36.0.0, JDK 17+ and Python 3. Set ANDROID_HOME, optionally set AAPT2 to a native aapt2 binary, and run `bash build.sh` in this folder. The APK and a private local signing key are created in ../build. Keep that directory private. Independently signed builds do not update the distributed APK; use a separate test device or uninstall the existing version first.
