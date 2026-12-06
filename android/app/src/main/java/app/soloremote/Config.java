package app.soloremote;

import android.content.Context;
import android.content.SharedPreferences;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.security.SecureRandom;
import java.util.Collections;
import org.json.JSONObject;

/** Per-install settings: the access key and the current LAN address. Nothing is hard-coded. */
final class Config {
    static final int FIRST_PORT = 8765;
    static volatile int port = FIRST_PORT;
    private static final String ALPHABET = "abcdefghijkmnpqrstuvwxyz23456789";

    private Config() {}

    static String key(Context c) {
        SharedPreferences p = c.getSharedPreferences("solo", Context.MODE_PRIVATE);
        String k = p.getString("key", null);
        if (k == null) k = rotate(c);
        return k;
    }

    /** Create a fresh random key (old QR codes stop working). */
    static String rotate(Context c) {
        SecureRandom r = new SecureRandom();
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 16; i++) sb.append(ALPHABET.charAt(r.nextInt(ALPHABET.length())));
        c.getSharedPreferences("solo", Context.MODE_PRIVATE).edit().putString("key", sb.toString()).apply();
        return sb.toString();
    }

    // ---- paired phones: token -> {name, ts}. The QR key only starts pairing; the token controls the device.
    private static JSONObject devs(Context c) {
        try { return new JSONObject(c.getSharedPreferences("solo", Context.MODE_PRIVATE).getString("devs", "{}")); }
        catch (Exception e) { return new JSONObject(); }
    }

    private static void saveDevs(Context c, JSONObject o) {
        c.getSharedPreferences("solo", Context.MODE_PRIVATE).edit().putString("devs", o.toString()).apply();
    }

    static synchronized String addDevice(Context c, String name) {
        SecureRandom r = new SecureRandom();
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 32; i++) sb.append(ALPHABET.charAt(r.nextInt(ALPHABET.length())));
        String t = sb.toString();
        try {
            JSONObject o = devs(c);
            o.put(t, new JSONObject().put("name", name).put("ts", System.currentTimeMillis()));
            saveDevs(c, o);
        } catch (Exception ignored) { }
        return t;
    }

    /** Paired phones as {token, name, ts}, oldest first. */
    static synchronized java.util.List<String[]> deviceList(Context c) {
        java.util.List<String[]> out = new java.util.ArrayList<>();
        JSONObject o = devs(c);
        java.util.Iterator<String> it = o.keys();
        while (it.hasNext()) {
            String t = it.next();
            JSONObject d = o.optJSONObject(t);
            out.add(new String[]{t, d == null ? "Phone" : d.optString("name", "Phone"), d == null ? "0" : String.valueOf(d.optLong("ts"))});
        }
        java.util.Collections.sort(out, (a, b) -> Long.compare(Long.parseLong(a[2]), Long.parseLong(b[2])));
        return out;
    }

    static synchronized void removeDevice(Context c, String token) {
        JSONObject o = devs(c);
        o.remove(token);
        saveDevs(c, o);
    }

    static synchronized void clearDevices(Context c) { saveDevs(c, new JSONObject()); }

    static synchronized boolean validToken(Context c, String t) {
        if (t == null || t.isEmpty()) return false;
        JSONObject o = devs(c);
        java.util.Iterator<String> it = o.keys();
        boolean ok = false;
        while (it.hasNext()) if (java.security.MessageDigest.isEqual(it.next().getBytes(), t.getBytes())) ok = true;
        return ok;
    }

    /** The device's LAN IPv4 address, or null when it is not on a network. */
    static String ip() {
        try {
            String fallback = null;
            for (NetworkInterface ni : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!ni.isUp() || ni.isLoopback()) continue;
                for (InetAddress a : Collections.list(ni.getInetAddresses())) {
                    if (a instanceof Inet4Address && a.isSiteLocalAddress()) {
                        String n = ni.getName();
                        if (n.startsWith("wlan") || n.startsWith("eth")) return a.getHostAddress();
                        if (fallback == null) fallback = a.getHostAddress();
                    }
                }
            }
            return fallback;
        } catch (Exception e) {
            return null;
        }
    }

    static String url(Context c) {
        String ip = ip();
        return ip == null ? null : "http://" + ip + ":" + port + "/?k=" + key(c);
    }
}
