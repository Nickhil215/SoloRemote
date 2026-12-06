package app.soloremote;

import android.content.Context;
import android.content.SharedPreferences;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.security.SecureRandom;
import java.util.Collections;

/** Per-install settings: the access key and the current LAN address. Nothing is hard-coded. */
final class Config {
    static final int FIRST_PORT = 8766;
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
