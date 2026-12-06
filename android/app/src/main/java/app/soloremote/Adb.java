package app.soloremote;

import dadb.AdbKeyPair;
import dadb.AdbStream;
import dadb.Dadb;
import java.io.File;
import okio.BufferedSink;

/** Talks to this device's own adbd over localhost:5555 (no other device involved). */
final class Adb {
    static volatile String status = "Starting...";
    private static final Object LOCK = new Object();
    private static Dadb dadb;
    private static AdbStream sh;
    private static String evDev;        // fast key path device, or null
    private static int evSize = 16;     // sizeof(struct input_event) of the shell

    private static final Object KICK = new Object();
    static volatile boolean refused;   // adbd not listening: ADB over network is off

    private Adb() {}

    /** Retry the connection now instead of waiting for the next poll. */
    static void kick() { synchronized (KICK) { KICK.notifyAll(); } }

    static boolean ready() { return dadb != null; }
    static boolean fast() { return evDev != null; }

    /** Connect (and stay connected). Blocks forever; run on its own thread. */
    static void loop(File dir) {
        File priv = new File(dir, "adbkey"), pub = new File(dir, "adbkey.pub");
        while (true) {
            try {
                if (dadb == null) {
                    if (!priv.exists()) AdbKeyPair.Companion.generate(priv, pub);
                    status = "Connecting to ADB...";
                    Dadb d = Dadb.Companion.create("localhost", 5555, AdbKeyPair.Companion.read(priv, pub));
                    d.shell("true");
                    refused = false;
                    synchronized (LOCK) { dadb = d; sh = null; }
                    setup();
                    status = "Connected" + (fast() ? " (fast keys)" : " (standard keys)");
                } else {
                    dadb.shell("true");
                }
            } catch (Throwable t) {
                synchronized (LOCK) { dadb = null; sh = null; evDev = null; }
                refused = t instanceof java.net.ConnectException || String.valueOf(t.getMessage()).contains("ECONNREFUSED");
                status = refused ? "ADB over network is off (nothing is listening on localhost:5555)"
                                 : "Waiting for you to accept the 'Allow USB debugging?' prompt on this screen";
            }
            try { synchronized (KICK) { KICK.wait(dadb == null ? 4000 : 10000); } } catch (InterruptedException e) { return; }
        }
    }

    private static void setup() throws Exception {
        evDev = null;
        String zyg = dadb.shell("getprop ro.zygote").getOutput().trim();
        evSize = zyg.startsWith("zygote64") ? 24 : 16;
        // Fast path is only used for the IR uinput device known to map keys 1:1 to Android key codes.
        String dev = dadb.shell("cat /proc/bus/input/devices").getOutput().replace("\r", "");
        for (String block : dev.split("\n\n")) {
            if (block.contains("Name=\"sunxi-ir-uinput\"")) {
                java.util.regex.Matcher m = java.util.regex.Pattern.compile("Handlers=.*?(event\\d+)").matcher(block);
                if (m.find()) {
                    String p = "/dev/input/" + m.group(1);
                    if (dadb.shell("[ -w " + p + " ] && echo y").getOutput().trim().equals("y")) evDev = p;
                }
            }
        }
    }

    static String sh(String cmd) throws Exception {
        Dadb d = dadb;
        if (d == null) throw new IllegalStateException("adb not connected");
        try { return d.shell(cmd).getAllOutput(); }
        catch (Exception e) { drop(); throw e; }
    }

    private static void drop() { synchronized (LOCK) { dadb = null; sh = null; } }

    /** Fire-and-forget line into one long-lived shell (no process start per key press). */
    private static void line(String cmd) throws Exception {
        synchronized (LOCK) {
            for (int attempt = 0; attempt < 2; attempt++) {
                try {
                    if (sh == null) {
                        final AdbStream s = dadb.open("exec:sh");
                        sh = s;
                        Thread drain = new Thread(() -> {
                            try { byte[] b = new byte[4096]; while (s.getSource().read(b) >= 0) { } } catch (Exception ignored) { }
                        }, "sh-drain");
                        drain.setDaemon(true);
                        drain.start();
                    }
                    BufferedSink sink = sh.getSink();
                    sink.writeUtf8(cmd + "\n");
                    sink.flush();
                    return;
                } catch (Exception e) {
                    sh = null;
                }
            }
            throw new IllegalStateException("shell stream failed");
        }
    }

    // ---- key injection -------------------------------------------------------------

    private static void ev(StringBuilder sb, int type, int code, int val) {
        byte[] b = new byte[evSize];
        int o = evSize - 8;  // timeval (zero) precedes type/code/value
        b[o] = (byte) type; b[o + 1] = (byte) (type >> 8);
        b[o + 2] = (byte) code; b[o + 3] = (byte) (code >> 8);
        b[o + 4] = (byte) val; b[o + 5] = (byte) (val >> 8); b[o + 6] = (byte) (val >> 16); b[o + 7] = (byte) (val >> 24);
        for (byte x : b) sb.append('\\').append(String.format("%03o", x & 0xff));
    }

    private static void fastKeys(int[] codes, boolean shift) throws Exception {
        StringBuilder sb = new StringBuilder();
        int n = 0;
        for (int c : codes) {
            if (shift) { ev(sb, 1, 59, 1); ev(sb, 0, 0, 0); }
            ev(sb, 1, c, 1); ev(sb, 0, 0, 0); ev(sb, 1, c, 0); ev(sb, 0, 0, 0);
            if (shift) { ev(sb, 1, 59, 0); ev(sb, 0, 0, 0); }
            if (++n % 12 == 0) { line("printf '" + sb + "' > " + evDev); sb.setLength(0); }
        }
        if (sb.length() > 0) line("printf '" + sb + "' > " + evDev);
    }

    static void key(int code) throws Exception {
        if (fast() && code != 26 && code != 223 && code != 224) fastKeys(new int[]{code}, false);
        else sh("input keyevent " + code);
    }

    /** {current, max} of the music stream. */
    static int[] volume() throws Exception {
        String o = sh("dumpsys audio | grep -A12 '^- STREAM_MUSIC'");
        java.util.regex.Matcher mx = java.util.regex.Pattern.compile("Max:\\s*(\\d+)").matcher(o);
        java.util.regex.Matcher cur = java.util.regex.Pattern.compile("streamVolume:\\s*(\\d+)").matcher(o);
        return new int[]{cur.find() ? Integer.parseInt(cur.group(1)) : 0, mx.find() ? Integer.parseInt(mx.group(1)) : 100};
    }

    static void setVolume(int v) throws Exception { sh("cmd media_session volume --stream 3 --set " + v); }

    static void clearField() throws Exception {
        int[] c = new int[41];
        c[0] = 123;                       // MOVE_END
        for (int i = 1; i < c.length; i++) c[i] = 67;  // DEL
        if (fast()) fastKeys(c, false);
        else { StringBuilder sb = new StringBuilder("input keyevent"); for (int x : c) sb.append(' ').append(x); sh(sb.toString()); }
    }

    /** US-layout key for a printable ASCII char: {android keycode, shift?1:0}, or null. */
    private static int[] keyFor(char ch) {
        if (ch >= 'a' && ch <= 'z') return new int[]{29 + ch - 'a', 0};
        if (ch >= 'A' && ch <= 'Z') return new int[]{29 + ch - 'A', 1};
        if (ch >= '0' && ch <= '9') return new int[]{7 + ch - '0', 0};
        switch (ch) {
            case ' ': return new int[]{62, 0};
            case '\n': return new int[]{66, 0};
            case ',': return new int[]{55, 0};  case '<': return new int[]{55, 1};
            case '.': return new int[]{56, 0};  case '>': return new int[]{56, 1};
            case '/': return new int[]{76, 0};  case '?': return new int[]{76, 1};
            case ';': return new int[]{74, 0};  case ':': return new int[]{74, 1};
            case '\'': return new int[]{75, 0}; case '"': return new int[]{75, 1};
            case '-': return new int[]{69, 0};  case '_': return new int[]{69, 1};
            case '=': return new int[]{70, 0};  case '+': return new int[]{70, 1};
            case '[': return new int[]{71, 0};  case '{': return new int[]{71, 1};
            case ']': return new int[]{72, 0};  case '}': return new int[]{72, 1};
            case '\\': return new int[]{73, 0}; case '|': return new int[]{73, 1};
            case '`': return new int[]{68, 0};  case '~': return new int[]{68, 1};
            case '@': return new int[]{77, 0};
            case '!': return new int[]{8, 1};   case '#': return new int[]{18, 0};
            case '$': return new int[]{11, 1};  case '%': return new int[]{12, 1};
            case '^': return new int[]{13, 1};  case '&': return new int[]{14, 1};
            case '*': return new int[]{17, 0};
            case '(': return new int[]{16, 1};  case ')': return new int[]{7, 1};
        }
        return null;
    }

    static void text(String v) throws Exception {
        if (fast()) {
            for (char ch : v.toCharArray()) {
                int[] k = keyFor(ch);
                if (k != null) fastKeys(new int[]{k[0]}, k[1] == 1);
            }
        } else {
            for (String part : v.split("\n", -1)) {
                StringBuilder sb = new StringBuilder();
                for (char ch : part.toCharArray()) {
                    if (ch == ' ') sb.append("%s");
                    else if (ch == '\'') sb.append("'\\''");
                    else if (ch == '%') sb.append("%");
                    else if (ch >= 33 && ch < 127) sb.append(ch);
                }
                if (sb.length() > 0) sh("input text '" + sb + "'");
                if (v.indexOf('\n') >= 0 && !part.equals(v)) sh("input keyevent 66");
            }
        }
    }
}
