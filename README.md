<p align="center"><img src="docs/icon.png" width="128" alt="SoloRemote icon"></p>

# SoloRemote  

A phone-browser remote that runs **on your Android TV or projector itself**. Install the app, scan the QR code it shows on screen, and you're in. No PC, hub, cloud, hard-coded IP or shared password.

## Android app (recommended) - `android/`

<p align="center"><img src="docs/tv-screen.png" width="640" alt="SoloRemote pairing screen on the TV"></p>
- Shows a **QR code** with the device's current address and a random per-install key. Changed Wi-Fi? The QR updates itself.
- Phone web remote with four tabs: **Remote** (round D-pad, touchpad, hold-to-repeat keys, haptics), **Apps** (real app icons, grouped by category, pinned and recent, search), **Type** (live typing and paste-and-send), **Tools** (volume slider, screen on/off, projector settings, connection info). Desktop shortcuts: arrow keys, Enter, Esc.

<p align="center"><img src="docs/web-remote.png" alt="Phone web remote: Remote, Apps and Tools tabs"></p>

- **App launcher built from the apps installed on the device**, with search. Nothing hard-coded.
- Vendor extras (keystone, zoom, projection mode) appear only when the device has them.
- Starts at boot, runs as a background service. Also announces itself over mDNS (`SoloRemote._http._tcp`, host `Android.local` on most devices); iPhones and Macs can use it, many Android browsers can't resolve `.local`, so the QR code always uses the IP address.
- Pin favourite apps (long-press) and see recent ones; pair several phones and remove them from the TV screen.
- "Add to Home Screen" on your phone to keep the remote as an app icon (iPhone: Share > Add to Home Screen gives a full-screen app; Android Chrome gives a shortcut, since the page is plain HTTP on your LAN).
- Keys are sent through the device's own ADB (`localhost:5555`), using [dadb](https://github.com/mobile-dev-inc/dadb). Fast path (~20 ms) is used when a known IR input device is found; otherwise it falls back to `input keyevent`.

### Install
1. On the device: Settings > Developer options > turn on **USB debugging** and **ADB over network** (port 5555).
2. Install the APK (`adb install app-debug.apk`, or from a file manager).
3. Open **SoloRemote**. Accept the "Allow USB debugging?" prompt once (tick *Always allow*).
4. Keep the SoloRemote screen open and scan the QR code with your phone (same Wi-Fi). The phone is paired; after that you don't need the QR again.

### Download
Every push builds an APK (GitHub Actions > latest run > Artifacts). Tagging `v0.1.0` attaches it to a GitHub Release. These APKs are debug-signed; a release keystore is on the roadmap.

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
Scanning the QR only **pairs** a phone, and only while the SoloRemote screen is open on the TV. Each phone then gets its own token (cookie). "New key" changes the QR without unpairing phones already paired. Never expose the port to the internet.

## License
MIT
