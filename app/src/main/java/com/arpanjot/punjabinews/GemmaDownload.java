package com.arpanjot.punjabinews;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.net.wifi.WifiManager;

/**
 * Downloads Gemma (4.5 GB) as a foreground service, with its progress in the notification area, so Android
 * keeps it going while the app is closed or the screen is off. An interrupted download carries on later.
 * When it finishes, the AI summaries are switched on.
 */
public class GemmaDownload extends Service {
    private static final String CHANNEL = "ai-download";
    private static volatile boolean running;
    static volatile int percent = -1;
    /** Shown in the ⚙ window while it is open (main thread). */
    static volatile Runnable onProgress;

    static boolean running() { return running; }

    static void start(Context c) {
        if (running) return;
        c.startForegroundService(new Intent(c, GemmaDownload.class));
    }

    private final Handler main = new Handler(Looper.getMainLooper());
    private PowerManager.WakeLock wake;
    private WifiManager.WifiLock wifi;

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public int onStartCommand(Intent i, int flags, int startId) {
        NotificationChannel ch = new NotificationChannel(CHANNEL, "AI ਡਾਊਨਲੋਡ", NotificationManager.IMPORTANCE_LOW);
        getSystemService(NotificationManager.class).createNotificationChannel(ch);
        show(note(Math.max(0, percent)));
        if (running) return START_NOT_STICKY;
        running = true;
        wake = getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "PunjabiNews:gemma-download");
        wake.acquire(3 * 3600_000L);
        try {
            wifi = ((WifiManager) getApplicationContext().getSystemService(WIFI_SERVICE))
                    .createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, "PunjabiNews:gemma-download");
            wifi.acquire();
        } catch (Exception ignored) { }
        new Thread(() -> {
            boolean ok = false;
            String err = null;
            for (int attempt = 0; attempt < 5 && !ok; attempt++) { // a dropped connection: carry on from where it stopped
                try {
                    Gemma.download(this, pc -> {
                        percent = pc;
                        main.post(() -> {
                            show(note(pc));
                            Runnable r = onProgress;
                            if (r != null) r.run();
                        });
                    });
                    ok = true;
                } catch (Exception e) {
                    err = e.getMessage();
                    Ui.log("PNAi", "download attempt " + attempt + ": " + e);
                    try { Thread.sleep(15_000); } catch (InterruptedException ignored) { }
                }
            }
            final boolean done = ok;
            final String why = err;
            main.post(() -> finish(done, why));
        }, "gemma-download").start();
        return START_NOT_STICKY;
    }

    private void finish(boolean ok, String err) {
        running = false;
        percent = ok ? 100 : -1;
        if (wake != null && wake.isHeld()) wake.release();
        if (wifi != null && wifi.isHeld()) wifi.release();
        if (ok) {
            Ui.prefs(this).edit().putBoolean("gemma", true).apply();
            AiWriter.start(this, null);
        }
        // a final notification that stays, saying how it went
        getSystemService(NotificationManager.class).notify(3, new Notification.Builder(this, CHANNEL)
                .setSmallIcon(R.drawable.ic_check)
                .setContentTitle(ok ? "AI ਸਾਰ ਤਿਆਰ" : "AI ਡਾਊਨਲੋਡ ਰੁਕ ਗਿਆ")
                .setContentText(ok ? "Gemma ਡਾਊਨਲੋਡ ਹੋ ਗਿਆ। ਖ਼ਬਰਾਂ ਦੇ ਸਾਰ ਬਣਨੇ ਸ਼ੁਰੂ।"
                        : "⚙ → AI ਸਾਰ ਚਾਲੂ ਦਬਾਓ, ਉੱਥੋਂ ਹੀ ਸ਼ੁਰੂ ਹੋਵੇਗਾ।" + (err != null ? " (" + err + ")" : ""))
                .setContentIntent(open()).setAutoCancel(true).build());
        Runnable r = onProgress;
        if (r != null) r.run();
        stopForeground(STOP_FOREGROUND_REMOVE);
        stopSelf();
    }

    private Notification note(int pc) {
        return new Notification.Builder(this, CHANNEL)
                .setSmallIcon(R.drawable.ic_calendar)
                .setContentTitle("Gemma AI ਡਾਊਨਲੋਡ ਹੋ ਰਿਹਾ ਹੈ")
                .setContentText(pc + "% · 4.5 GB · Wi-Fi ਚਾਲੂ ਰੱਖੋ")
                .setProgress(100, pc, false)
                .setOngoing(true).setOnlyAlertOnce(true).setContentIntent(open()).build();
    }

    private void show(Notification n) {
        if (Build.VERSION.SDK_INT >= 29) startForeground(2, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC);
        else startForeground(2, n);
    }

    private PendingIntent open() {
        return PendingIntent.getActivity(this, 1, new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }
}
