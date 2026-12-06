<p align="center"><img src="docs/icon.png" width="128" alt="SoloRemote icon"></p>

# SoloRemote

[![Build APK](https://github.com/Nickhil215/SoloRemote/actions/workflows/build.yml/badge.svg)](https://github.com/Nickhil215/SoloRemote/actions/workflows/build.yml)
![Android 5.0+](https://img.shields.io/badge/Android-5.0%2B-3ddc84)
![License MIT](https://img.shields.io/badge/license-MIT-blue)

**A phone remote for your Android TV or projector that lives on the TV itself.** Install the app, scan the QR code it shows on screen, and your phone becomes a full remote: D-pad, touchpad, keyboard, app launcher, volume and more. No PC, hub, cloud account, Play Store or shared password is needed.

- [Screenshots](#screenshots)
- [Features](#features)
- [Requirements](#requirements)
- [Installation guide](#installation-guide)
- [Feature guide](#feature-guide)
- [Managing paired phones](#managing-paired-phones)
- [How it works](#how-it-works)
- [Security](#security)
- [Troubleshooting](#troubleshooting)
- [Build from source](#build-from-source)
- [Project structure](#project-structure)
- [Roadmap](#roadmap)

---

## Screenshots

### On the TV: pairing screen
Open SoloRemote on the TV. It shows a QR code for the TV's current address, the connection status and the phones already paired.

<p align="center"><img src="docs/screenshots/tv-pairing.png" width="720" alt="Pairing screen on the TV with a QR code and a list of paired phones"></p>

### On your phone: the web remote
The page has four tabs along the bottom: **Remote**, **Apps**, **Type** and **Tools**.

<table align="center">
  <tr>
    <td align="center"><img src="docs/screenshots/remote-dpad.png" width="230" alt="Remote tab with the D-pad"><br><b>Remote: D-pad</b></td>
    <td align="center"><img src="docs/screenshots/remote-touchpad.png" width="230" alt="Remote tab in touchpad mode"><br><b>Remote: Touchpad</b></td>
    <td align="center"><img src="docs/screenshots/apps.png" width="230" alt="Apps tab with pinned apps and categories"><br><b>Apps: pinned and categories</b></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/screenshots/apps-search.png" width="230" alt="Apps tab showing search results"><br><b>Apps: search</b></td>
    <td align="center"><img src="docs/screenshots/type.png" width="230" alt="Type tab with live typing and paste box"><br><b>Type: live typing and paste</b></td>
    <td align="center"><img src="docs/screenshots/tools.png" width="230" alt="Tools tab with volume, screen and projector controls"><br><b>Tools: volume, screen, projector</b></td>
  </tr>
</table>

---

## Features

| | |
|---|---|
| **QR pairing** | Scan once. The QR holds the TV's current address and a random key. Nothing is hard-coded. |
| **Per-phone access** | Every phone gets its own token. Remove one phone, or all of them, from the TV screen. |
| **Round D-pad** | OK, arrows, Back, Home, Menu, volume, mute, play/pause. Arrows and volume repeat while held. Buttons give haptic feedback. |
| **Touchpad** | Swipe to move around and tap to select, or *Direct* mode to tap exactly where you want on the screen. |
| **App launcher** | Shows the apps installed on the TV with their real icons, grouped as Streaming, Music & media, Browse and System & tools. |
| **Pinned and recent apps** | Long-press an app to pin it. Recently opened apps are listed at the top. |
| **Typing** | Type live from your phone keyboard, or paste a URL or password and send it in one go. Supports every printable ASCII character. |
| **Volume slider** | Reads and sets the real system volume. |
| **Screen on/off and power** | Turn the screen off or on from your phone, even while the TV sleeps. |
| **Projector tools** | Keystone, zoom fix and projection mode buttons appear only when the device has those screens. |
| **Live status** | A status light shows connected, reconnecting or offline, with a clear message. |
| **Add to Home Screen** | Keep the remote as an icon on your phone. |
| **Starts at boot** | The remote is ready a short time after the TV powers on. |
| **Fast keys** | About 20 ms to inject a key on devices with a known IR input device (over Wi-Fi a press feels instant), with a standard slower fallback elsewhere. |

---

## Requirements

- An Android TV, projector or box running **Android 5.0 or later** (developed on Android 11).
- The TV and your phone on the **same Wi-Fi or LAN**.
- **Developer options** with **USB debugging** and **ADB over network** (port 5555) switched on. The app talks to the TV's own ADB on `localhost`, which is how it sends keys without any root access.
- A phone browser (Chrome, Safari, Firefox and others all work).

---

## Installation guide

### 1. Get the APK
Pick one:

- **GitHub Actions:** open the [Build APK workflow](https://github.com/Nickhil215/SoloRemote/actions/workflows/build.yml), open the latest successful run and download the **SoloRemote-apk** artifact.
- **Releases:** if a version is tagged (`v0.1.0` and so on), the APK is attached to the release.
- **Build it yourself:** see [Build from source](#build-from-source).

The APKs are debug-signed, which is fine for sideloading.

### 2. Turn on Developer options and ADB over network on the TV
1. Open **Settings > About** (the exact place varies) and tap **Build number** seven times.
2. Go back to **Settings > System > Developer options**.
3. Turn on **USB debugging**.
4. Turn on **ADB over network** (also called *Network debugging* or *Wireless debugging*). The port should be **5555**.

> **No "ADB over network" option on your device?** From a computer, connect once over USB or an existing ADB link and run `adb tcpip 5555`. Some devices forget this after a reboot, so a device with a built-in toggle is easier.

### 3. Install the APK on the TV
Pick one:

- **From a computer:** `adb connect <tv-ip>:5555` then `adb install SoloRemote-*.apk`
- **From a USB stick:** copy the APK to the stick, open it from a file manager on the TV and allow *Install unknown apps* when asked.

### 4. First run on the TV
1. Open **SoloRemote** from the TV's app list. It has its own icon and TV banner.
2. The TV may ask **"Allow USB debugging?"**. Tick **Always allow** and choose **OK**. This is the app's own connection to the TV's ADB.
3. The status line turns green and reads **Connected**.

> **Open the app once.** Android does not start apps that have never been opened, so the boot-time start only works after this first run.

### 5. Pair your phone
1. Keep the SoloRemote screen open on the TV.
2. Scan the QR code with your phone camera and open the link.
3. The remote loads. Your phone is now paired and shows up in the **Paired phones** list on the TV.

Next time, open the same link (or the Home Screen icon) on your phone. You don't need the TV screen or the QR again.

### 6. Add it to your phone's Home Screen (optional)
- **iPhone (Safari):** Share > **Add to Home Screen**. It opens full screen like an app.
- **Android (Chrome):** menu > **Add to Home screen**. It opens as a shortcut in the browser.

---

## Feature guide

### Remote tab
- **D-pad / Touchpad switch** at the top changes between the two input styles.
- **D-pad:** tap an arrow to move, **OK** to select. **Hold** an arrow to keep moving.
- **Back, Home, Menu** sit under the D-pad.
- **Vol −, Mute, Vol +, Play** are in the bottom row. **Hold** a volume button to keep changing it.
- **Touchpad, Swipe mode:** swipe to move one step at a time and tap to select.
- **Touchpad, Direct mode:** tap or drag to touch the matching spot on the TV screen. Use it for apps that need a pointer.

### Apps tab
- Apps are grouped as **Pinned, Recent, Streaming, Music & media, Browse, System & tools** and **More apps**. Tap a group's heading to collapse it.
- **Tap** an app to open it on the TV.
- **Long-press** an app to pin or unpin it. A star marks pinned apps. Pins and recents are stored on your phone.
- Use the **search box** to find an app by name.

### Type tab
- **Live typing:** tap the box and type. Each character goes straight to the TV's focused text field. **Delete, Space, Clear** and **Enter** are below it.
- **Paste and send:** paste a URL, a password or a long message and press **Send text**.

### Tools tab
- **Volume** slider and a mute button.
- **Screen off / Screen on** and **Power**.
- **Projector** buttons (Keystone, Zoom fix, Projection mode) open the device's own setup screens. They only appear on devices that have them.
- **Connection** shows the device name, key speed, link status and screen size.

### Keyboard shortcuts (when you use the page on a computer)
| Key | Action |
|---|---|
| Arrow keys | D-pad |
| Enter | OK |
| Esc or Backspace | Back |
| H | Home |
| M | Menu |
| + / − | Volume up / down |
| Space | Play / pause |

---

## Managing paired phones

On the TV screen, in the **Paired phones** list, press **OK** on a phone's name to remove it. That phone loses access straight away.

| Button | What it does |
|---|---|
| **New QR key** | Changes the key in the QR. Old QR codes stop working. Phones already paired are **not** affected. |
| **Unpair all phones** | Removes every paired phone. |

A phone can only be paired while the SoloRemote screen is open on the TV.

---

## How it works

```
 Phone browser  --HTTP over your Wi-Fi-->  SoloRemote app (on the TV)
                                            |  web server on port 8765
                                            |  ADB client
                                            v
                                     TV's own adbd on localhost:5555
                                            |
                                  key presses, app launches, volume
```

- The app runs a small web server (NanoHTTPD) on port **8765**, or the next free port if that one is busy. The QR always shows the right address.
- It connects to the TV's **own ADB service on `localhost:5555`** with [dadb](https://github.com/mobile-dev-inc/dadb) and sends commands from there. Nothing leaves your network.
- On devices with the `sunxi-ir-uinput` IR input, keys are written straight to that device, which takes about 20 ms. Other devices use the standard `input keyevent` command, which is slower (about a second per key) but works everywhere.
- The app also announces itself on the network over mDNS (`SoloRemote._http._tcp`).
- It starts at boot through a boot receiver and keeps running as a background service.

---

## Security

- **Pairing:** scanning the QR only *starts* pairing, and it only works while the SoloRemote screen is open on the TV. After that each phone uses its own token, stored as a cookie.
- **Per-phone control:** remove any phone from the TV screen. Rotate the QR key at any time without unpairing the others.
- **Local only:** the web page is plain HTTP on your home network. Anyone who can see the TV's QR code and reaches the pairing screen can pair, so keep the TV screen private while pairing, and never expose port 8765 to the internet (no port forwarding).
- **ADB key:** the app's ADB key is stored in the app's private storage. Choosing *Always allow* lets that key reconnect without asking again.
- **Public static files:** only the web app manifest and icons are served without pairing. Everything else needs a paired phone.

---

## Troubleshooting

| What you see | What to do |
|---|---|
| Page says *"Open SoloRemote on the TV, then scan the QR code again."* | Pairing only works while the SoloRemote screen is open on the TV. Open the app, then scan again. |
| Page says *"This phone is not paired."* | The phone was removed, or the TV's address changed. Open SoloRemote on the TV and scan the QR again. |
| TV status says **ADB over network is off** | Follow the steps in [Installation, step 2](#2-turn-on-developer-options-and-adb-over-network-on-the-tv), then press **Retry now** on the TV screen. |
| TV status says it is **waiting for you to accept the prompt** | Accept **Allow USB debugging?** on the TV, tick **Always allow**, then press **Retry now**. |
| Keys are slow (about 1 second) | The device uses the standard key path. This is normal on devices without the known IR input. The Tools tab shows *Key speed*. |
| The phone can't reach the TV | Check that both are on the same Wi-Fi and that the phone isn't using mobile data or a guest network. |
| It stopped working after a Wi-Fi change | The TV's IP changed, so the old link no longer points to it. Scan the new QR. A DHCP reservation for the TV in your router keeps the address stable. |
| The remote isn't ready after a reboot | Open SoloRemote once on the TV. Android doesn't start never-opened apps at boot. Give it about a minute after power-on. |
| App icons show as letters | The icons load from the TV. Refresh the page after the connection shows green. |
| Screen off turns the display off but the TV doesn't wake | Press *Screen on* in the Tools tab. If your device ignores the wake key, use the original remote. |
| Volume slider doesn't match the speaker | The slider shows the volume of the active output (speaker or Bluetooth). Absolute-volume Bluetooth speakers may behave differently. |
| `.local` address doesn't open on Android | Many Android browsers can't resolve `.local` names. Use the IP address from the QR. |

---

## Build from source

You need **JDK 17** and the **Android SDK** (platform 34).

```bash
git clone https://github.com/Nickhil215/SoloRemote.git
cd SoloRemote/android
echo "sdk.dir=$ANDROID_HOME" > local.properties
./gradlew assembleDebug
```

The APK is written to `android/app/build/outputs/apk/debug/app-debug.apk`.

On a network that inspects HTTPS (for example a company proxy), Java may not trust the proxy's certificate when Gradle downloads dependencies. Point Java at a trust store that includes that certificate, for example through `JAVA_TOOL_OPTIONS=-Djavax.net.ssl.trustStore=...`.

---

## Project structure

```
android/
  app/src/main/
    java/app/soloremote/
      MainActivity.java     QR and paired-phones screen on the TV
      RemoteService.java    Background service, starts the server and mDNS
      WebServer.java        HTTP endpoints, pairing and authorisation
      Adb.java              On-device ADB client, key injection, volume
      Config.java           Access key, paired phones, LAN address
      BootReceiver.java     Starts the service at boot
    assets/
      index.html            The phone web remote (single file)
      manifest.json         Add to Home Screen support
    res/                    App icon and TV banner
docs/                       Icon and README screenshots
termux/                     The original Python/Termux version (legacy)
.github/workflows/          CI that builds the APK
```

The `termux/` folder holds the first version of this project: a Python script run in Termux. It is kept for reference and is replaced by the app.

---

## Roadmap

- Signed release builds
- Optional PIN, and HTTPS
- A configurable list of favourite apps and extra buttons
- Testing on more TVs, boxes and projectors (so far it has only been tested on one Android 11 projector)

---

## License

MIT. See [LICENSE](LICENSE).
