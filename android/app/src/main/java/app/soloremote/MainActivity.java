package app.soloremote;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import java.text.DateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Shows the QR code and the paired phones. Scan the QR with a phone on the same Wi-Fi to pair it. */
public class MainActivity extends Activity {
    static volatile boolean foreground;
    private ImageView qr;
    private TextView urlView, statusView, pairedTitle, helpView;
    private LinearLayout helpRow;
    private LinearLayout phones;
    private String shownUrl = "", shownPhones = "";
    private final Handler h = new Handler(Looper.getMainLooper());
    private final Runnable tick = new Runnable() {
        @Override public void run() { refresh(); h.postDelayed(this, 2000); }
    };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Intent s = new Intent(this, RemoteService.class);
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(s); else startService(s);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.HORIZONTAL);
        root.setGravity(Gravity.CENTER);
        root.setBackgroundColor(Color.parseColor("#0f1115"));
        root.setPadding(32, 24, 32, 24);

        // left: pairing
        LinearLayout left = new LinearLayout(this);
        left.setOrientation(LinearLayout.VERTICAL);
        left.setGravity(Gravity.CENTER);
        TextView title = text("SoloRemote", 30, Color.WHITE);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        TextView sub = text("Scan with your phone camera (same Wi-Fi) to pair it", 15, Color.parseColor("#9aa4b5"));
        qr = new ImageView(this);
        qr.setBackgroundColor(Color.WHITE);
        qr.setLayoutParams(new LinearLayout.LayoutParams(400, 400));
        urlView = text("", 13, Color.parseColor("#9aa4b5"));
        left.addView(title); left.addView(sub); left.addView(qr); left.addView(urlView);

        // right: status, paired phones, actions
        LinearLayout right = new LinearLayout(this);
        right.setOrientation(LinearLayout.VERTICAL);
        right.setPadding(48, 0, 0, 0);
        statusView = text("", 15, Color.parseColor("#7fd1a0"));
        statusView.setGravity(Gravity.START);
        pairedTitle = text("", 20, Color.WHITE);
        pairedTitle.setGravity(Gravity.START);
        pairedTitle.setTypeface(Typeface.DEFAULT_BOLD);
        phones = new LinearLayout(this);
        phones.setOrientation(LinearLayout.VERTICAL);
        ScrollView sv = new ScrollView(this);
        sv.addView(phones);
        sv.setLayoutParams(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout row = new LinearLayout(this);
        Button nk = new Button(this); nk.setText("New QR key");
        nk.setOnClickListener(v -> { Config.rotate(this); refresh(); });
        Button fa = new Button(this); fa.setText("Unpair all phones");
        fa.setOnClickListener(v -> { Config.clearDevices(this); refresh(); });
        row.addView(nk); row.addView(fa);

        helpView = text("", 14, Color.parseColor("#ffd479"));
        helpView.setGravity(Gravity.START);
        helpRow = new LinearLayout(this);
        Button dev = new Button(this); dev.setText("Developer options");
        dev.setOnClickListener(v -> {
            try { startActivity(new Intent(android.provider.Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)); }
            catch (Exception e) { try { startActivity(new Intent(android.provider.Settings.ACTION_SETTINGS)); } catch (Exception ignored) { } }
        });
        Button rt = new Button(this); rt.setText("Retry now");
        rt.setOnClickListener(v -> Adb.kick());
        helpRow.addView(dev); helpRow.addView(rt);
        right.addView(statusView); right.addView(helpView); right.addView(helpRow); right.addView(pairedTitle); right.addView(sv); right.addView(row);
        root.addView(left, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f));
        root.addView(right, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f));
        setContentView(root);
        nk.requestFocus();
    }

    private TextView text(String t, int sp, int color) {
        TextView v = new TextView(this);
        v.setText(t); v.setTextSize(sp); v.setTextColor(color); v.setGravity(Gravity.CENTER);
        v.setPadding(0, 6, 0, 6);
        return v;
    }

    @Override protected void onResume() { super.onResume(); foreground = true; h.post(tick); }
    @Override protected void onPause() { super.onPause(); foreground = false; h.removeCallbacks(tick); }

    private void refresh() {
        String url = Config.url(this);
        if (url == null) {
            qr.setImageBitmap(null); shownUrl = "";
            urlView.setText("Not connected to a network");
        } else if (!url.equals(shownUrl)) {
            shownUrl = url;
            qr.setImageBitmap(qr(url));
            urlView.setText(url);
        }
        statusView.setText(Adb.status);
        boolean ok = Adb.ready();
        statusView.setTextColor(Color.parseColor(ok ? "#7fd1a0" : "#ffd479"));
        helpView.setVisibility(ok ? View.GONE : View.VISIBLE);
        helpRow.setVisibility(ok ? View.GONE : View.VISIBLE);
        if (!ok) helpView.setText(Adb.refused
            ? "To turn it on:\n1. Open Developer options (button below). If it is missing: Settings > About > tap Build number 7 times.\n2. Turn on USB debugging.\n3. Turn on ADB over network / Wireless debugging (port 5555).\n4. Press Retry now."
            : "Accept the 'Allow USB debugging?' prompt on this screen (tick Always allow), then press Retry now.");

        List<String[]> list = Config.deviceList(this);
        StringBuilder sig = new StringBuilder();
        for (String[] d : list) sig.append(d[0]);
        if (!sig.toString().equals(shownPhones)) {
            shownPhones = sig.toString();
            pairedTitle.setText(list.isEmpty() ? "No phones paired yet" : "Paired phones (" + list.size() + ")");
            phones.removeAllViews();
            DateFormat df = DateFormat.getDateInstance(DateFormat.MEDIUM);
            for (final String[] d : list) {
                Button b = new Button(this);
                b.setAllCaps(false);
                b.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
                b.setText(d[1] + "  -  paired " + df.format(new Date(Long.parseLong(d[2]))) + "   [OK = remove]");
                b.setOnClickListener((View v) -> { Config.removeDevice(this, d[0]); refresh(); });
                phones.addView(b);
            }
        }
    }

    private static Bitmap qr(String data) {
        try {
            Map<EncodeHintType, Object> hints = new HashMap<>();
            hints.put(EncodeHintType.MARGIN, 2);
            BitMatrix m = new QRCodeWriter().encode(data, BarcodeFormat.QR_CODE, 1, 1, hints);
            int w = m.getWidth(), scale = Math.max(1, 400 / w);
            Bitmap bm = Bitmap.createBitmap(w * scale, w * scale, Bitmap.Config.ARGB_8888);
            for (int y = 0; y < w * scale; y++)
                for (int x = 0; x < w * scale; x++) bm.setPixel(x, y, m.get(x / scale, y / scale) ? Color.BLACK : Color.WHITE);
            return bm;
        } catch (Exception e) {
            return null;
        }
    }
}
