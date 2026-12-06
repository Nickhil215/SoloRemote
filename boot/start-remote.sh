#!/data/data/com.termux/files/usr/bin/sh
# Copy to ~/.termux/boot/ (needs the Termux:Boot app)
termux-wake-lock
sleep 20
adb connect localhost:5555
pkill -f remote.py
nohup python ~/remote.py >~/remote.log 2>&1 &
