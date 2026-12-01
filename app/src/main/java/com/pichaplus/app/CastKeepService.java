package com.pichaplus.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.IBinder;

public class CastKeepService extends Service {
    static void start(Context c) {
        Intent i = new Intent(c, CastKeepService.class);
        if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i); else c.startService(i);
    }
    static void stop(Context c) { c.stopService(new Intent(c, CastKeepService.class)); }
    private android.os.PowerManager.WakeLock wl;
    private android.net.wifi.WifiManager.WifiLock wfl;
    @Override public IBinder onBind(Intent i) { return null; }
    @Override public int onStartCommand(Intent i, int f, int id) {
        try {
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (Build.VERSION.SDK_INT >= 26 && nm != null) nm.createNotificationChannel(new NotificationChannel("pp_cast_keep", "Casting", NotificationManager.IMPORTANCE_LOW));
            Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(this, "pp_cast_keep") : new Notification.Builder(this);
            b.setSmallIcon(android.R.drawable.ic_media_play).setContentTitle("Casting to TV").setContentText("Keeping your stream connected").setOngoing(true);
            Notification n = b.build();
            if (Build.VERSION.SDK_INT >= 29) startForeground(7311, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC); else startForeground(7311, n);
        } catch (Throwable t) { }
        try {
            if (wl == null || !wl.isHeld()) {
                android.os.PowerManager pm = (android.os.PowerManager) getSystemService(POWER_SERVICE);
                wl = pm.newWakeLock(android.os.PowerManager.PARTIAL_WAKE_LOCK, "pichaplus:castkeep");
                wl.setReferenceCounted(false);
                wl.acquire(6L * 60 * 60 * 1000);
            }
        } catch (Throwable t) { }
        try {
            if (getSharedPreferences("pp_cast_opts", MODE_PRIVATE).getBoolean("relay", true) && (wfl == null || !wfl.isHeld())) {
                android.net.wifi.WifiManager wm = (android.net.wifi.WifiManager) getApplicationContext().getSystemService(WIFI_SERVICE);
                wfl = wm.createWifiLock(android.net.wifi.WifiManager.WIFI_MODE_FULL_HIGH_PERF, "pichaplus:castkeep");
                wfl.setReferenceCounted(false);
                wfl.acquire();
            }
        } catch (Throwable t) { }
        return START_NOT_STICKY;
    }

    @Override public void onDestroy() {
        try { if (wl != null && wl.isHeld()) wl.release(); } catch (Throwable t) { }
        try { if (wfl != null && wfl.isHeld()) wfl.release(); } catch (Throwable t) { }
        super.onDestroy();
    }
}
