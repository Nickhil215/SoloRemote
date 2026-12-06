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
import android.widget.TextView;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import java.util.HashMap;
import java.util.Map;

/** Shows the QR code. Scan it with a phone on the same Wi-Fi to open the remote. */
public class MainActivity extends Activity {
    static volatile boolean foreground;
    private ImageView qr;
    private TextView urlView, statusView;
    private String shownUrl = "";
    private final Handler h = new Handler(Looper.getMainLooper());
    private final Runnable tick = new Runnable() {
        @Override public void run() { refresh(); h.postDelayed(this, 2000); }
    };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Intent s = new Intent(this, RemoteService.class);
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(s); else startService(s);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setBackgroundColor(Color.parseColor("#0f1115"));
        root.setPadding(24, 16, 24, 16);

        TextView title = text("SoloRemote", 30, Color.WHITE);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        TextView sub = text("Scan with your phone camera (same Wi-Fi) to pair it with this screen", 16, Color.parseColor("#9aa4b5"));
        qr = new ImageView(this);
        qr.setBackgroundColor(Color.WHITE);
        qr.setLayoutParams(new LinearLayout.LayoutParams(400, 400));
        urlView = text("", 14, Color.parseColor("#9aa4b5"));
        statusView = text("", 15, Color.parseColor("#7fd1a0"));

        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER);
        Button nk = new Button(this); nk.setText("New key (invalidates old QR)");
        nk.setOnClickListener(v -> { Config.rotate(this); refresh(); });
        row.addView(nk);

        root.addView(title); root.addView(sub);
        root.addView(qr); root.addView(urlView); root.addView(statusView); root.addView(row);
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
