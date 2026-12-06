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
                        try { new WebServer(ctx, p).start(); Config.port = p; announce(ctx, p); return; }
                        catch (java.io.IOException e) { /* port busy: try the next one */ }
                    }
                    Adb.status = "Web server could not bind a port";
                }, "web-start").start();
                new Thread(() -> Adb.loop(getFilesDir()), "adb-loop").start();
            }
        }
        return START_STICKY;
    }

    /** Advertise _http._tcp on the LAN (mDNS/Bonjour) so the remote can be discovered by name. */
    private static void announce(android.content.Context ctx, int port) {
        try {
            android.net.nsd.NsdServiceInfo info = new android.net.nsd.NsdServiceInfo();
            info.setServiceName("SoloRemote");
            info.setServiceType("_http._tcp.");
            info.setPort(port);
            android.net.nsd.NsdManager nsd = (android.net.nsd.NsdManager) ctx.getSystemService(android.content.Context.NSD_SERVICE);
            nsd.registerService(info, android.net.nsd.NsdManager.PROTOCOL_DNS_SD, new android.net.nsd.NsdManager.RegistrationListener() {
                public void onServiceRegistered(android.net.nsd.NsdServiceInfo i) { }
                public void onRegistrationFailed(android.net.nsd.NsdServiceInfo i, int e) { }
                public void onServiceUnregistered(android.net.nsd.NsdServiceInfo i) { }
                public void onUnregistrationFailed(android.net.nsd.NsdServiceInfo i, int e) { }
            });
        } catch (Throwable ignored) { }
    }

    @Override public IBinder onBind(Intent i) { return null; }
}
