package app.soloremote;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Point;
import android.view.WindowManager;
import fi.iki.elonen.NanoHTTPD;
import java.io.InputStream;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONObject;

/** The phone-facing web remote. Every request needs the per-install key (?k=). */
final class WebServer extends NanoHTTPD {
    private static final Map<String, Integer> KEYS = new HashMap<>();
    static {
        String[] n = {"up", "down", "left", "right", "ok", "back", "home", "menu", "play", "vol_up", "vol_down", "mute", "power", "del", "enter"};
        int[] c = {19, 20, 21, 22, 23, 4, 3, 82, 85, 24, 25, 164, 26, 67, 66};
        for (int i = 0; i < n.length; i++) KEYS.put(n[i], c[i]);
    }

    /** Optional vendor screens. Only offered when the device actually has them. */
    private static final String[][] EXTRAS = {
        {"keystone", "Keystone", "com.softwinner.tcorrection/.MainActivity"},
        {"zoom", "Zoom fix", "com.softwinner.tcorrectionzoom/.KeyCorrectionZoom"},
        {"projection", "Projection mode", "com.yxt.keystonesetting/.ProjectionActivity"},
    };

    private final Context ctx;

    WebServer(Context c, int port) { super(port); ctx = c; }

    @Override public Response serve(IHTTPSession s) {
        Map<String, String> q = s.getParms();
        // Static PWA files (no secrets) are public so the phone can fetch them without cookies.
        switch (s.getUri()) {
            case "/manifest.json": return asset("manifest.json", "application/manifest+json");
            case "/icon-192.png": return asset("icon-192.png", "image/png");
            case "/icon-512.png": return asset("icon-512.png", "image/png");
        }
        if (!Config.validToken(ctx, s.getCookies().read("sr"))) {
            String k = q.get("k");
            if (k == null || !MessageDigest.isEqual(k.getBytes(), Config.key(ctx).getBytes())) return text(Response.Status.FORBIDDEN, "forbidden");
            // Valid QR key: pair this phone, but only while the QR screen is open on the TV.
            if (!MainActivity.foreground) return text(Response.Status.FORBIDDEN, "Open SoloRemote on the TV, then scan the QR code again.");
            String t = Config.addDevice(ctx, deviceName(s.getHeaders().get("user-agent")));
            Response r = newFixedLengthResponse(Response.Status.REDIRECT_SEE_OTHER, "text/plain", "paired");
            r.addHeader("Location", "/");
            r.addHeader("Set-Cookie", "sr=" + t + "; Max-Age=315360000; Path=/; HttpOnly; SameSite=Lax");
            return r;
        }
        String p = s.getUri();
        try {
            switch (p) {
                case "/": return page();
                case "/ping": return text(Response.Status.OK, "ok");
                case "/info": return json(info());
                case "/apps": return json(apps());
                case "/icon": return icon(q.get("p"));
            }
            if (!Adb.ready()) return text(Response.Status.SERVICE_UNAVAILABLE, "adb not connected: " + Adb.status);
            switch (p) {
                case "/key": {
                    String n = q.get("n");
                    if ("clear".equals(n)) { Adb.clearField(); return text(Response.Status.OK, "ok"); }
                    Integer code = KEYS.get(n);
                    if (code == null) return text(Response.Status.BAD_REQUEST, "bad key");
                    Adb.key(code);
                    return text(Response.Status.OK, "ok");
                }
                case "/vol": {
                    if (q.get("set") != null) {
                        int[] cur = Adb.volume();
                        Adb.setVolume(Math.max(0, Math.min(cur[1], num(q.get("set")))));
                    }
                    int[] v = Adb.volume();
                    return json(new JSONObject().put("v", v[0]).put("max", v[1]));
                }
                case "/screen": {
                    Adb.key("1".equals(q.get("on")) ? 224 : 223);
                    return text(Response.Status.OK, "ok");
                }
                case "/text": {
                    String v = q.get("v");
                    if (v != null) Adb.text(v.length() > 200 ? v.substring(0, 200) : v);
                    return text(Response.Status.OK, "ok");
                }
                case "/app": {
                    String pkg = q.get("p");
                    String comp = pkg == null ? null : launchComponent(pkg);
                    if (comp == null) return text(Response.Status.BAD_REQUEST, "bad app");
                    Adb.sh("am start -n " + comp);
                    return text(Response.Status.OK, "ok");
                }
                case "/act": {
                    for (String[] e : EXTRAS) if (e[0].equals(q.get("n"))) { Adb.sh("am start -n " + e[2]); return text(Response.Status.OK, "ok"); }
                    return text(Response.Status.BAD_REQUEST, "bad act");
                }
                case "/tap": {
                    Adb.sh("input tap " + num(q.get("x")) + " " + num(q.get("y")));
                    return text(Response.Status.OK, "ok");
                }
                case "/swipe": {
                    Adb.sh("input swipe " + num(q.get("x1")) + " " + num(q.get("y1")) + " " + num(q.get("x2")) + " " + num(q.get("y2")) + " 300");
                    return text(Response.Status.OK, "ok");
                }
            }
        } catch (Exception e) {
            return text(Response.Status.INTERNAL_ERROR, String.valueOf(e.getMessage()));
        }
        return text(Response.Status.NOT_FOUND, "not found");
    }

    private static String deviceName(String ua) {
        if (ua == null) return "Phone";
        if (ua.contains("iPhone")) return "iPhone";
        if (ua.contains("iPad")) return "iPad";
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("Android [\\d.]+; ([^;)]+)").matcher(ua);
        if (m.find()) return m.group(1).trim();
        return ua.contains("Android") ? "Android phone" : "Phone";
    }

    private static int num(String s) {
        try { return Math.max(0, Math.min(10000, Integer.parseInt(s))); } catch (Exception e) { return 0; }
    }

    /** The app's own launcher icon as a 96px PNG (only for apps that can be launched). */
    private Response icon(String pkg) {
        try {
            if (pkg == null || launchComponent(pkg) == null) return text(Response.Status.NOT_FOUND, "no icon");
            android.graphics.drawable.Drawable d = ctx.getPackageManager().getApplicationIcon(pkg);
            android.graphics.Bitmap b = android.graphics.Bitmap.createBitmap(96, 96, android.graphics.Bitmap.Config.ARGB_8888);
            android.graphics.Canvas c = new android.graphics.Canvas(b);
            d.setBounds(0, 0, 96, 96);
            d.draw(c);
            java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream();
            b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, o);
            byte[] bytes = o.toByteArray();
            Response r = newFixedLengthResponse(Response.Status.OK, "image/png", new java.io.ByteArrayInputStream(bytes), bytes.length);
            r.addHeader("Cache-Control", "private, max-age=86400");
            return r;
        } catch (Exception e) {
            return text(Response.Status.NOT_FOUND, "no icon");
        }
    }

    private Response asset(String name, String mime) {
        try {
            byte[] b = readAll(ctx.getAssets().open(name));
            return newFixedLengthResponse(Response.Status.OK, mime, new java.io.ByteArrayInputStream(b), b.length);
        } catch (Exception e) {
            return text(Response.Status.NOT_FOUND, "not found");
        }
    }

    private Response page() throws Exception {
        InputStream in = ctx.getAssets().open("index.html");
        return newFixedLengthResponse(Response.Status.OK, "text/html; charset=utf-8", new String(readAll(in), "UTF-8"));
    }

    private static byte[] readAll(InputStream in) throws Exception {
        java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream();
        byte[] b = new byte[8192]; int n;
        while ((n = in.read(b)) > 0) o.write(b, 0, n);
        in.close();
        return o.toByteArray();
    }

    private JSONObject info() throws Exception {
        Point pt = new Point();
        ((WindowManager) ctx.getSystemService(Context.WINDOW_SERVICE)).getDefaultDisplay().getRealSize(pt);
        JSONArray extras = new JSONArray();
        PackageManager pm = ctx.getPackageManager();
        for (String[] e : EXTRAS) {
            try {
                pm.getActivityInfo(ComponentName.unflattenFromString(e[2]), 0);
                extras.put(new JSONObject().put("id", e[0]).put("label", e[1]));
            } catch (Exception ignored) { }
        }
        return new JSONObject().put("name", android.os.Build.MODEL).put("w", Math.max(pt.x, pt.y)).put("h", Math.min(pt.x, pt.y))
            .put("fast", Adb.fast()).put("adb", Adb.ready()).put("status", Adb.status).put("extras", extras);
    }

    private List<ResolveInfo> launchables() {
        PackageManager pm = ctx.getPackageManager();
        List<ResolveInfo> all = new ArrayList<>();
        for (String cat : new String[]{Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER}) {
            all.addAll(pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(cat), 0));
        }
        return all;
    }

    private String launchComponent(String pkg) {
        for (ResolveInfo r : launchables()) {
            if (r.activityInfo.packageName.equals(pkg)) return r.activityInfo.packageName + "/" + r.activityInfo.name;
        }
        return null;
    }

    private JSONArray apps() throws Exception {
        PackageManager pm = ctx.getPackageManager();
        Map<String, String> seen = new HashMap<>();
        for (ResolveInfo r : launchables()) {
            String pk = r.activityInfo.packageName;
            if (!seen.containsKey(pk)) seen.put(pk, String.valueOf(r.loadLabel(pm)));
        }
        List<Map.Entry<String, String>> l = new ArrayList<>(seen.entrySet());
        Collections.sort(l, (a, b) -> a.getValue().compareToIgnoreCase(b.getValue()));
        JSONArray out = new JSONArray();
        for (Map.Entry<String, String> e : l) out.put(new JSONObject().put("p", e.getKey()).put("n", e.getValue()));
        return out;
    }

    private static Response text(Response.IStatus st, String t) { return newFixedLengthResponse(st, "text/plain", t); }

    private static Response json(Object o) { return newFixedLengthResponse(Response.Status.OK, "application/json", o.toString()); }
}
