package app.soloremote;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.os.Build;
import android.os.IBinder;

/** Keeps the web server and the on-device ADB link alive in the background. */
public class RemoteService extends Service {
    private static boolean started;

    @Override public int onStartCommand(Intent i, int flags, int id) {
        Notification.Builder b;
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = new NotificationChannel("solo", "SoloRemote", NotificationManager.IMPORTANCE_MIN);
            getSystemService(NotificationManager.class).createNotificationChannel(ch);
            b = new Notification.Builder(this, "solo");
        } else {
            b = new Notification.Builder(this);
        }
        b.setContentTitle("SoloRemote is running").setSmallIcon(android.R.drawable.ic_menu_manage);
        startForeground(1, b.build());
        synchronized (RemoteService.class) {
            if (!started) {
                started = true;
                final android.content.Context ctx = getApplicationContext();
                new Thread(() -> {
                    for (int p = Config.FIRST_PORT; p < Config.FIRST_PORT + 10; p++) {
                        try { new WebServer(ctx, p).start(); Config.port = p; return; }
                        catch (java.io.IOException e) { /* port busy: try the next one */ }
                    }
                    Adb.status = "Web server could not bind a port";
                }, "web-start").start();
                new Thread(() -> Adb.loop(getFilesDir()), "adb-loop").start();
            }
        }
        return START_STICKY;
    }

    @Override public IBinder onBind(Intent i) { return null; }
}
