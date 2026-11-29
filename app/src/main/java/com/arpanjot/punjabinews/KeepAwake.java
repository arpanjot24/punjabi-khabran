package com.arpanjot.punjabinews;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

/**
 * "ਸਕਰੀਨ ਜਗਦੀ ਰੱਖੋ": a tile in the phone's drop-down quick settings that keeps the screen from going dark
 * (whatever app is open), until tapped again, or for at most 3 hours. A notification shows while it is on.
 */
public class KeepAwake extends Service {
    private static final String CHANNEL = "keep-awake", STOP = "stop";
    private static final long MAX_MS = 3 * 3600_000L;
    static volatile boolean on;
    private PowerManager.WakeLock lock;
    private final Handler main = new Handler(Looper.getMainLooper());

    static void toggle(Context c) {
        Intent i = new Intent(c, KeepAwake.class);
        if (on) c.stopService(i);
        else c.startForegroundService(i);
    }

    @Override public IBinder onBind(Intent i) { return null; }

    @SuppressWarnings("deprecation") // the bright-screen lock is the only way for an app to keep the whole screen on
    @Override public int onStartCommand(Intent i, int flags, int id) {
        if (i != null && STOP.equals(i.getAction())) { stopSelf(); return START_NOT_STICKY; }
        NotificationChannel ch = new NotificationChannel(CHANNEL, "Keep screen on", NotificationManager.IMPORTANCE_LOW);
        ch.setShowBadge(false);
        getSystemService(NotificationManager.class).createNotificationChannel(ch);
        PendingIntent stop = PendingIntent.getService(this, 2, new Intent(this, KeepAwake.class).setAction(STOP), PendingIntent.FLAG_IMMUTABLE);
        Notification n = new Notification.Builder(this, CHANNEL)
                .setSmallIcon(R.drawable.ic_awake)
                .setContentTitle("Screen stays on")
                .setContentText("For up to 3 hours, or until you turn it off")
                .addAction(new Notification.Action.Builder(null, "Turn off", stop).build())
                .setOngoing(true)
                .build();
        if (Build.VERSION.SDK_INT >= 34) startForeground(9, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        else startForeground(9, n);
        if (lock == null) {
            lock = getSystemService(PowerManager.class).newWakeLock(
                    PowerManager.SCREEN_BRIGHT_WAKE_LOCK | PowerManager.ON_AFTER_RELEASE, "PunjabiNews:awake");
            lock.acquire(MAX_MS);
            main.postDelayed(this::stopSelf, MAX_MS);
        }
        on = true;
        Tile.refresh(this);
        return START_NOT_STICKY;
    }

    @Override public void onDestroy() {
        on = false;
        main.removeCallbacksAndMessages(null);
        if (lock != null && lock.isHeld()) lock.release();
        Tile.refresh(this);
        super.onDestroy();
    }

    /** The quick-settings tile. */
    public static class Tile extends TileService {
        static void refresh(Context c) {
            try { TileService.requestListeningState(c, new ComponentName(c, Tile.class)); } catch (Exception ignored) { }
        }

        @Override public void onStartListening() { show(); }

        @Override public void onClick() {
            try { toggle(getApplicationContext()); }
            catch (Exception e) { Ui.log("PNAwake", "toggle: " + e); }
            new Handler(Looper.getMainLooper()).postDelayed(this::show, 300);
        }

        private void show() {
            android.service.quicksettings.Tile t = getQsTile();
            if (t == null) return;
            t.setState(on ? android.service.quicksettings.Tile.STATE_ACTIVE : android.service.quicksettings.Tile.STATE_INACTIVE);
            t.setLabel("Keep screen on");
            if (Build.VERSION.SDK_INT >= 29) t.setSubtitle(on ? "On" : "Off");
            t.updateTile();
        }
    }
}
