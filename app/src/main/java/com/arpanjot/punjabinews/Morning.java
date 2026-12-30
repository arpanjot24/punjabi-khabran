package com.arpanjot.punjabinews;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import java.util.Calendar;

/**
 * The morning ਖ਼ਬਰਨਾਮਾ (⚙ → ਸਵੇਰ ਦਾ ਖ਼ਬਰਨਾਮਾ): at the chosen hour a notification; a tap opens the app and starts
 * the ਖ਼ਬਰਨਾਮਾ. Set again after each ring, after a restart of the phone and whenever the app opens. Not on a TV.
 */
public class Morning extends BroadcastReceiver {
    static final int[] HOURS = {-1, 6, 7, 8, 9}; // -1: off

    static int hour(Context c) { return Ui.prefs(c).getInt("morningHour", -1); }

    static void setHour(Context c, int h) {
        Ui.prefs(c).edit().putInt("morningHour", h).apply();
        schedule(c);
    }

    static void schedule(Context c) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        if (am == null) return;
        PendingIntent ring = PendingIntent.getBroadcast(c, 51, new Intent(c, Morning.class).setAction("ring"),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        am.cancel(ring);
        int h = hour(c);
        if (h < 0 || Ui.tv(c)) return;
        Calendar t = Calendar.getInstance();
        t.set(Calendar.HOUR_OF_DAY, h);
        t.set(Calendar.MINUTE, 0);
        t.set(Calendar.SECOND, 0);
        t.set(Calendar.MILLISECOND, 0);
        if (t.getTimeInMillis() <= System.currentTimeMillis() + 60_000L) t.add(Calendar.DAY_OF_YEAR, 1);
        am.setWindow(AlarmManager.RTC_WAKEUP, t.getTimeInMillis(), 10 * 60_000L, ring); // within 10 minutes (no exact-alarm permission needed)
    }

    @Override public void onReceive(Context c, Intent i) {
        if ("ring".equals(i.getAction()) && hour(c) >= 0) ring(c);
        schedule(c); // the next morning (and after a restart)
    }

    private static void ring(Context c) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (nm == null) return;
        NotificationChannel ch = new NotificationChannel("morning", Ui.L("ਸਵੇਰ ਦਾ ਖ਼ਬਰਨਾਮਾ"), NotificationManager.IMPORTANCE_DEFAULT);
        nm.createNotificationChannel(ch);
        PendingIntent open = PendingIntent.getActivity(c, 52,
                new Intent(c, MainActivity.class).putExtra("listen", true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        nm.notify(53, new Notification.Builder(c, "morning")
                .setSmallIcon(R.drawable.ic_radio)
                .setContentTitle(Ui.L("ਅੱਜ ਦਾ ਖ਼ਬਰਨਾਮਾ ਤਿਆਰ ਹੈ"))
                .setContentText(Ui.L("ਸੁਣਨ ਲਈ ਇੱਥੇ ਦਬਾਓ"))
                .setContentIntent(open)
                .setAutoCancel(true)
                .build());
    }
}
