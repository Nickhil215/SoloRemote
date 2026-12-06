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

    private Adb() {}

    static boolean ready() { return dadb != null; }
    static boolean fast() { return evDev != null; }

    /** Connect (and stay connected). Blocks forever; run on its own thread. */
    static void loop(File dir) {
        File priv = new File(dir, "adbkey"), pub = new File(dir, "adbkey.pub");
        while (true) {
            try {
                if (dadb == null) {
                    if (!priv.exists()) AdbKeyPair.Companion.generate(priv, pub);
                    status = "Connecting to ADB (accept the prompt on screen: Always allow)...";
                    Dadb d = Dadb.Companion.create("localhost", 5555, AdbKeyPair.Companion.read(priv, pub));
                    d.shell("true");
                    synchronized (LOCK) { dadb = d; sh = null; }
                    setup();
                    status = "Connected" + (fast() ? " (fast keys)" : " (standard keys)");
                } else {
                    dadb.shell("true");
                }
            } catch (Throwable t) {
                synchronized (LOCK) { dadb = null; sh = null; evDev = null; }
                String m = String.valueOf(t.getMessage());
                status = "Waiting for ADB on localhost:5555 - enable 'ADB over network' and accept the prompt. (" + m + ")";
            }
            try { Thread.sleep(dadb == null ? 4000 : 10000); } catch (InterruptedException e) { return; }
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
        if (fast() && code != 26) fastKeys(new int[]{code}, false);
        else sh("input keyevent " + code);
    }

    static void clearField() throws Exception {
        int[] c = new int[41];
        c[0] = 123;                       // MOVE_END
        for (int i = 1; i < c.length; i++) c[i] = 67;  // DEL
        if (fast()) fastKeys(c, false);
        else { StringBuilder sb = new StringBuilder("input keyevent"); for (int x : c) sb.append(' ').append(x); sh(sb.toString()); }
    }

    static void text(String v) throws Exception {
        if (fast()) {
            for (char ch : v.toCharArray()) {
                if (ch >= 'a' && ch <= 'z') fastKeys(new int[]{29 + ch - 'a'}, false);
                else if (ch >= 'A' && ch <= 'Z') fastKeys(new int[]{29 + ch - 'A'}, true);
                else if (ch >= '0' && ch <= '9') fastKeys(new int[]{7 + ch - '0'}, false);
                else if (ch == ' ') fastKeys(new int[]{62}, false);
                else if (ch == ',') fastKeys(new int[]{55}, false);
                else if (ch == '.') fastKeys(new int[]{56}, false);
                else if (ch == '@') fastKeys(new int[]{77}, false);
                else if (ch == '-') fastKeys(new int[]{69}, false);
                else if (ch == '_') fastKeys(new int[]{69}, true);
            }
        } else {
            StringBuilder sb = new StringBuilder();
            for (char ch : v.toCharArray()) {
                if (Character.isLetterOrDigit(ch) && ch < 128) sb.append(ch);
                else if (ch == ' ') sb.append("%s");
                else if (".,@-_".indexOf(ch) >= 0) sb.append(ch);
            }
            if (sb.length() > 0) sh("input text '" + sb + "'");
        }
    }
}
