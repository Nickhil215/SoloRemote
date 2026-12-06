#!/usr/bin/env python3
"""Projector web remote that runs ON the projector (Termux). No other device needed."""
import http.server, socketserver, subprocess, os, json, urllib.parse, hmac

HOME = os.path.expanduser("~")
KEY = open(os.path.join(HOME, ".remote_key")).read().strip()
DEV = "localhost:5555"
PORT = 8765
KEYS = {"up": 19, "down": 20, "left": 21, "right": 22, "ok": 23, "back": 4, "home": 3,
        "menu": 82, "play": 85, "vol_up": 24, "vol_down": 25, "mute": 164, "power": 26, "del": 67, "enter": 66, "clear": 0}
ACTS = {"keystone": "com.softwinner.tcorrection/.MainActivity", "zoom": "com.softwinner.tcorrectionzoom/.KeyCorrectionZoom",
        "projection": "com.yxt.keystonesetting/.ProjectionActivity"}
APPS = {"smarttube": "org.smarttube.stable", "netflix": "com.clap.netflix", "prime": "com.amazon.amazonvideo.livingroom", "hotstar": "in.startv.hotstar",
        "vlc": "org.videolan.vlc", "browser": "com.internet.tvbrowser",
        "files": "com.anker.fileexplorer"}

def adb(*a, timeout=15):
    r = subprocess.run(["adb", "-s", DEV, *a], capture_output=True, timeout=timeout)
    if r.returncode != 0 and b"offline" in r.stderr + r.stdout or b"not found" in r.stderr or b"no devices" in r.stderr:
        subprocess.run(["adb", "connect", DEV], capture_output=True, timeout=10)
        r = subprocess.run(["adb", "-s", DEV, *a], capture_output=True, timeout=timeout)
    return r.stdout

import threading
_lock = threading.Lock(); _sh = None
def _shell():
    global _sh
    if _sh is None or _sh.poll() is not None:
        subprocess.run(["adb", "connect", DEV], capture_output=True, timeout=10)
        _sh = subprocess.Popen(["adb", "-s", DEV, "shell"], stdin=subprocess.PIPE,
                               stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
    return _sh
def fast(cmd):
    """Run a shell line in one persistent adb shell (no process start per press)."""
    with _lock:
        for _ in range(2):
            try:
                p = _shell(); p.stdin.write((cmd + "\n").encode()); p.stdin.flush(); return
            except Exception:
                globals()["_sh"] = None
EV = "/dev/input/event3"
import struct
def _ev(t, c, v): return struct.pack("<IIHHi", 0, 0, t, c, v)
def keys(codes, shift=False):
    b = b""
    for c in codes:
        if shift: b += _ev(1, 59, 1) + _ev(0, 0, 0)
        b += _ev(1, c, 1) + _ev(0, 0, 0) + _ev(1, c, 0) + _ev(0, 0, 0)
        if shift: b += _ev(1, 59, 0) + _ev(0, 0, 0)
    for i in range(0, len(b), 1600):   # one built-in printf per chunk: no process start
        fast("printf '" + "".join("\\%03o" % x for x in b[i:i+1600]) + "' > " + EV)
CH = {" ": 62, ",": 55, ".": 56, "@": 77, "-": 69}
def type_text(v):
    for ch in v:
        if ch.isascii() and ch.isalpha(): keys([29 + ord(ch.lower()) - 97], shift=ch.isupper())
        elif ch.isascii() and ch.isdigit(): keys([7 + int(ch)])
        elif ch == "_": keys([69], shift=True)
        elif ch in CH: keys([CH[ch]])

PAGE = """<!doctype html><meta charset=utf-8><meta name=viewport content="width=device-width,initial-scale=1">
<title>Projector</title><style>:root{color-scheme:dark}body{font:17px system-ui;background:#0f1115;color:#eee;margin:0;padding:14px;max-width:440px;margin:auto}
.g{display:grid;grid-template-columns:repeat(3,1fr);gap:10px;margin:10px 0}button,input{font-size:18px;padding:16px 4px;border:0;border-radius:14px;background:#232833;color:#fff}
.p{background:#3b6cff}.w{grid-column:1/-1}input{width:100%;box-sizing:border-box;text-align:left;padding:14px}</style>
<div class=g>
<button onclick=k('home')>Home</button><button onclick=k('up')>▲</button><button onclick=k('back')>Back</button>
<button onclick=k('left')>◀</button><button class=p onclick=k('ok')>OK</button><button onclick=k('right')>▶</button>
<button onclick=k('vol_down')>Vol −</button><button onclick=k('down')>▼</button><button onclick=k('vol_up')>Vol +</button>
<button onclick=k('play')>⏯</button><button onclick=k('mute')>Mute</button><button onclick=k('menu')>Menu</button></div>
<div class=g><button onclick=a('prime')>Prime</button><button onclick=a('hotstar')>Hotstar</button><button onclick=a('vlc')>VLC</button>
<button onclick=a('browser')>Browser</button><button onclick=a('files')>Files</button><button onclick=k('power')>Power</button></div>
<div class=g style="grid-template-columns:repeat(3,1fr)"><button onclick=a('netflix')>Netflix</button><button onclick=a('prime')>Prime</button><button onclick=a('hotstar')>Hotstar</button><button onclick=a('smarttube')>SmartTube</button><button onclick="f('/yt','x=1')">YouTube web</button></div>
<div class=g><button onclick=c('keystone')>Keystone</button><button onclick=c('zoom')>Zoom fix</button><button onclick=c('projection')>Mode</button></div>
<div id=pad style="height:240px;border-radius:18px;background:#1a1f2b;margin:10px 0;touch-action:none;display:flex;align-items:center;justify-content:center;color:#667;user-select:none">touchpad: swipe = arrows, tap = OK</div>
<div class=g style="grid-template-columns:1fr 1fr"><button id=m onclick=tm()>Mode: Swipe</button><button onclick=k('menu')>Menu</button></div>
<input id=t autocomplete=off autocapitalize=off placeholder="Tap here and type: goes live to the projector">
<div class=g><button onclick="k('del')">⌫ Delete</button><button onclick="k('clear')">Clear</button><button class=p onclick="k('enter')">Enter ↵</button></div>
<script>const K=new URLSearchParams(location.search).get('k')||'';
const f=(p,q)=>fetch(p+'?k='+K+'&'+q).catch(()=>0);
let mode='swipe',sx,sy,lx,ly,mv=0,t0=0;const P=document.getElementById('pad');
function tm(){mode=mode=='swipe'?'direct':'swipe';document.getElementById('m').textContent='Mode: '+(mode=='swipe'?'Swipe':'Direct');
P.textContent=mode=='swipe'?'touchpad: swipe = arrows, tap = OK':'direct: tap/drag where you want on screen'}
P.addEventListener('pointerdown',e=>{P.setPointerCapture(e.pointerId);sx=lx=e.clientX;sy=ly=e.clientY;mv=0;t0=Date.now()});
P.addEventListener('pointermove',e=>{if(mode!='swipe'||sx==null)return;const dx=e.clientX-lx,dy=e.clientY-ly,T=38;
if(Math.abs(dx)<T&&Math.abs(dy)<T)return;mv=1;if(Math.abs(dx)>Math.abs(dy))k(dx>0?'right':'left');else k(dy>0?'down':'up');lx=e.clientX;ly=e.clientY});
P.addEventListener('pointerup',e=>{const r=P.getBoundingClientRect();
if(mode=='swipe'){if(!mv&&Date.now()-t0<400)k('ok')}
else{const X=v=>Math.round(v*1280),Y=v=>Math.round(v*720),a=(e.clientX-r.left)/r.width,b=(e.clientY-r.top)/r.height,c=(sx-r.left)/r.width,d=(sy-r.top)/r.height;
if(Math.hypot(e.clientX-sx,e.clientY-sy)<12)f('/tap','x='+X(a)+'&y='+Y(b));else f('/swipe','x1='+X(c)+'&y1='+Y(d)+'&x2='+X(a)+'&y2='+Y(b))}
sx=null});
const T=document.getElementById('t');let held='';
T.addEventListener('beforeinput',e=>{if(e.inputType=='deleteContentBackward'){k('del')}else if(e.inputType=='insertLineBreak'||e.inputType=='insertParagraph'){k('enter');e.preventDefault()}});
T.addEventListener('input',e=>{if(e.inputType&&e.inputType.startsWith('insert')&&e.data){x(e.data)}if(T.value.length>20)T.value=T.value.slice(-5)});
T.addEventListener('keydown',e=>{if(e.key=='Enter'){k('enter');e.preventDefault()}});
const k=n=>f('/key','n='+n),a=n=>f('/app','n='+n),c=n=>f('/act','n='+n),x=v=>f('/text','v='+encodeURIComponent(v))</script>"""

class H(http.server.BaseHTTPRequestHandler):
    def log_message(self, *a): pass
    def _send(self, code, ctype, body):
        self.send_response(code); self.send_header("Content-Type", ctype)
        self.send_header("Content-Length", str(len(body))); self.end_headers(); self.wfile.write(body)
    def do_GET(self):
        u = urllib.parse.urlparse(self.path); q = urllib.parse.parse_qs(u.query)
        if not hmac.compare_digest(q.get("k", [""])[0], KEY):
            return self._send(403, "text/plain", b"forbidden")
        p = u.path
        try:
            if p == "/": return self._send(200, "text/html; charset=utf-8", PAGE.encode())
            if p == "/ping": return self._send(200, "text/plain", b"ok")
            if p == "/key":
                n = q.get("n", [""])[0]
                if n not in KEYS: return self._send(400, "text/plain", b"bad key")
                if n == "clear": keys([123] + [67] * 40)
                elif n == "power": adb("shell", "input", "keyevent", "26")
                else: keys([KEYS[n]])
                return self._send(200, "text/plain", b"ok")
            if p == "/app":
                n = q.get("n", [""])[0]
                if n not in APPS: return self._send(400, "text/plain", b"bad app")
                adb("shell", "monkey", "-p", APPS[n], "-c", "android.intent.category.LEANBACK_LAUNCHER", "1")
                adb("shell", "monkey", "-p", APPS[n], "-c", "android.intent.category.LAUNCHER", "1")
                return self._send(200, "text/plain", b"ok")
            if p in ("/tap", "/swipe"):
                g = lambda n, d=0: max(0, min(1280, int(q.get(n, [d])[0])))
                if p == "/tap": adb("shell", "input", "tap", str(g("x")), str(min(g("y"), 720)))
                else: adb("shell", "input", "swipe", str(g("x1")), str(min(g("y1"), 720)), str(g("x2")), str(min(g("y2"), 720)), "300")
                return self._send(200, "text/plain", b"ok")
            if p == "/yt":
                adb("shell", "am", "start", "-a", "android.intent.action.VIEW", "-d", "https://www.youtube.com/tv", "-p", "com.internet.tvbrowser")
                return self._send(200, "text/plain", b"ok")
            if p == "/act":
                n = q.get("n", [""])[0]
                if n not in ACTS: return self._send(400, "text/plain", b"bad act")
                adb("shell", "am", "start", "-n", ACTS[n]); return self._send(200, "text/plain", b"ok")
            if p == "/text":
                v = q.get("v", [""])[0][:200]
                type_text(v)
                return self._send(200, "text/plain", b"ok")
        except Exception as e:
            return self._send(500, "text/plain", str(e).encode())
        self._send(404, "text/plain", b"not found")

class S(socketserver.ThreadingMixIn, http.server.HTTPServer):
    daemon_threads = True; allow_reuse_address = True

if __name__ == "__main__":
    S(("0.0.0.0", PORT), H).serve_forever()
