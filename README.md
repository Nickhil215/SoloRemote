# termux-tv-remote

A web remote that runs on your Android TV or projector itself. Open the page on your phone's browser (same Wi-Fi) and control the device. No PC, hub or cloud is needed.

## Features
- D-pad, OK, Back, Home, Menu, volume, mute, power
- Touchpad (swipe and direct-tap modes)
- Live typing with Delete, Clear and Enter
- App shortcuts (OTT apps, browser, files)
- Projector extras: keystone, zoom, projection mode
- About 20 ms key latency using the IR uinput device (falls back to slower methods on other devices; generic fallback is planned)

## How it works
`src/remote.py` is a small Python (stdlib only) HTTP server run in [Termux](https://github.com/termux/termux-app). It sends keys through the device's own ADB at `localhost:5555`, so nothing else on the network is involved.

## Setup
1. Install Termux and Termux:Boot (from GitHub or F-Droid, not the Play Store).
2. Turn on Developer options, then ADB debugging and ADB over network (port 5555). Authorize localhost once.
3. In Termux: `pkg install python android-tools`
4. Copy `src/remote.py` to `~/remote.py`.
5. Create a secret key: `echo "choose-a-long-random-key" > ~/.remote_key`
6. Run `python ~/remote.py`, then open `http://<device-ip>:8765/?k=<your key>` on your phone.
7. Auto-start: copy `boot/start-remote.sh` to `~/.termux/boot/` and `chmod +x` it. Open Termux:Boot once.

## Status
Developed and tested on an Allwinner H716 Android 11 projector. Other devices may need changes (input device number, app package names). See the roadmap below.

## Roadmap
- Auto-detect the input device, fall back to `input keyevent`
- Config file for apps and extra buttons
- Hide projector-only buttons by default
- Installer script, QR code on screen
- Security: rate limit, optional HTTPS

## Security
Anyone on your network with the key can control the device. Use a long random key and do not expose the port to the internet.

## License
MIT
