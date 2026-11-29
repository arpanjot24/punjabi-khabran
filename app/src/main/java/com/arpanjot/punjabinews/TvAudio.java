package com.arpanjot.punjabinews;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.IBinder;
import android.os.PowerManager;

/**
 * Keeps a live TV channel's sound going with the screen off or the app in the background: a notification
 * Ui.L("📺 ਚੈਨਲ · ਆਵਾਜ਼ ਚੱਲ ਰਹੀ ਹੈ") with ⏹ ਬੰਦ ਕਰੋ; tapping it brings the picture back. The player itself stays in
 * TvPlayerActivity; this only keeps the app awake and allowed to play.
 */
public class TvAudio extends Service {
    private static final String CHANNEL = "tv-audio", STOP = "stop";
    private PowerManager.WakeLock wake;
    private WifiManager.WifiLock wifi;

    static void start(Context c, String name) {
        Intent i = new Intent(c, TvAudio.class).putExtra("name", name);
        try { c.startForegroundService(i); } catch (Exception e) { Ui.log("PNTv", "audio service: " + e); }
    }

    static void stop(Context c) { c.stopService(new Intent(c, TvAudio.class)); }

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public int onStartCommand(Intent i, int flags, int id) {
        if (i != null && STOP.equals(i.getAction())) {
            TvPlayerActivity.stopAll();
            stopSelf();
            return START_NOT_STICKY;
        }
        String name = i == null ? null : i.getStringExtra("name");
        NotificationChannel ch = new NotificationChannel(CHANNEL, Ui.L("ਟੀਵੀ ਦੀ ਆਵਾਜ਼"), NotificationManager.IMPORTANCE_LOW);
        ch.setShowBadge(false);
        getSystemService(NotificationManager.class).createNotificationChannel(ch);
        PendingIntent open = PendingIntent.getActivity(this, 0,
                new Intent(this, TvPlayerActivity.class).addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT | Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        PendingIntent stop = PendingIntent.getService(this, 1, new Intent(this, TvAudio.class).setAction(STOP),
                PendingIntent.FLAG_IMMUTABLE);
        Notification n = new Notification.Builder(this, CHANNEL)
                .setSmallIcon(R.drawable.ic_tv)
                .setContentTitle("📺 " + (name == null ? Ui.L("ਲਾਈਵ ਟੀਵੀ") : name))
                .setContentText(Ui.L("ਆਵਾਜ਼ ਚੱਲ ਰਹੀ ਹੈ · ਤਸਵੀਰ ਲਈ ਦਬਾਓ"))
                .setContentIntent(open)
                .addAction(new Notification.Action.Builder(null, Ui.L("⏹ ਬੰਦ ਕਰੋ"), stop).build())
                .setOngoing(true)
                .build();
        if (Build.VERSION.SDK_INT >= 29) startForeground(7, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
        else startForeground(7, n);
        if (wake == null) {
            wake = getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "PunjabiNews:tv");
            wake.acquire(4 * 3600_000L);
            wifi = ((WifiManager) getApplicationContext().getSystemService(WIFI_SERVICE))
                    .createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, "PunjabiNews:tv");
            wifi.acquire();
        }
        return START_NOT_STICKY;
    }

    @Override public void onDestroy() {
        if (wake != null && wake.isHeld()) wake.release();
        if (wifi != null && wifi.isHeld()) wifi.release();
        super.onDestroy();
    }
}
