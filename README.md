<p align="center"><img src="docs/icon.png" width="128" alt="SoloRemote icon"></p>

# SoloRemote (termux-tv-remote)

A phone-browser remote that runs **on your Android TV or projector itself**. Install the app, scan the QR code it shows on screen, and you're in. No PC, hub, cloud, hard-coded IP or shared password.

## Android app (recommended) - `android/`
- Shows a **QR code** with the device's current address and a random per-install key. Changed Wi-Fi? The QR updates itself.
- Web remote: D-pad, OK/Back/Home/Menu, volume, mute, power, touchpad (swipe or direct), live typing with Delete/Clear/Enter.
- **App launcher built from the apps installed on the device**, with search. Nothing hard-coded.
- Vendor extras (keystone, zoom, projection mode) appear only when the device has them.
- Starts at boot, runs as a background service.
- Keys are sent through the device's own ADB (`localhost:5555`), using [dadb](https://github.com/mobile-dev-inc/dadb). Fast path (~20 ms) is used when a known IR input device is found; otherwise it falls back to `input keyevent`.

### Install
1. On the device: Settings > Developer options > turn on **USB debugging** and **ADB over network** (port 5555).
2. Install the APK (`adb install app-debug.apk`, or from a file manager).
3. Open **SoloRemote**. Accept the "Allow USB debugging?" prompt once (tick *Always allow*).
4. Scan the QR code with your phone (same Wi-Fi). Use "New key" on the TV screen to invalidate old QR codes.

### Build
```
cd android
echo "sdk.dir=$ANDROID_HOME" > local.properties
./gradlew assembleDebug        # needs JDK 17 and the Android SDK (platform 34)
```
APK: `android/app/build/outputs/apk/debug/app-debug.apk`

## Termux version (legacy) - `termux/`
The original Python script version. Needs Termux and Termux:Boot; superseded by the app.

## Status
Developed and tested on an Allwinner H716 Android 11 projector (ARMv7). Other devices are untested.

## Roadmap
- Release APKs via CI, signed
- Optional PIN, HTTPS, per-phone pairing
- Config for favourite apps and extra buttons
- Test on more TVs and boxes

## Security
Anyone on your network with the key can control the device. Keep the QR private, use "New key" if it leaks, and never expose the port to the internet.

## License
MIT
