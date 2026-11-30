package com.arpanjot.punjabinews;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

import java.util.Calendar;
import java.util.List;

/**
 * News notifications, like Inshorts: a few times a day (every 3 hours, not at night, at most 4 a day) the most
 * interesting new story drops down as a notification with its headline, summary and picture. Tapping it opens
 * the story. "Most interesting": today's top story by importance and the reader's likes, not read, not sent before.
 */
public class NewsAlert extends JobService {
    private static final int JOB = 41, NOTE = 42, PER_DAY = 4;
    private static final String CHANNEL = "top-news";

    static boolean on(Context c) { return Ui.prefs(c).getBoolean("alerts", true); }

    static void setOn(Context c, boolean on) {
        Ui.prefs(c).edit().putBoolean("alerts", on).apply();
        schedule(c);
    }

    /** Keeps the job planned (or cancelled when switched off). */
    static void schedule(Context c) {
        JobScheduler js = c.getSystemService(JobScheduler.class);
        if (js == null) return;
        if (!on(c)) { js.cancel(JOB); return; }
        if (js.getPendingJob(JOB) != null) return;
        js.schedule(new JobInfo.Builder(JOB, new ComponentName(c, NewsAlert.class))
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setPeriodic(3 * 3600_000L, 30 * 60_000L)
                .setPersisted(true)
                .build());
    }

    @Override public boolean onStartJob(JobParameters p) {
        new Thread(() -> {
            try { run(getApplicationContext()); } catch (Throwable t) { Ui.log("PNAlert", "failed: " + t); }
            jobFinished(p, false);
        }, "news-alert").start();
        return true;
    }

    @Override public boolean onStopJob(JobParameters p) { return false; }

    private static void run(Context c) throws Exception {
        if (!on(c)) return;
        Calendar now = Calendar.getInstance();
        int h = now.get(Calendar.HOUR_OF_DAY);
        if (h < 7 || h >= 22) return; // not at night
        SharedPreferences sp = c.getSharedPreferences("alerts", Context.MODE_PRIVATE);
        String day = now.get(Calendar.YEAR) + "-" + now.get(Calendar.DAY_OF_YEAR);
        int sentToday = day.equals(sp.getString("day", "")) ? sp.getInt("count", 0) : 0;
        if (sentToday >= PER_DAY) return;

        NewsRepository repo = NewsRepository.get(c);
        List<NewsItem> all;
        try { all = repo.refresh(); } catch (Exception e) { all = repo.cached(); }
        NewsItem best = null;
        int read = 0, sent = 0;
        List<NewsItem> top = Importance.top(all);
        for (NewsItem n : top) {
            if (Ui.isRead(c, n.id)) { read++; continue; }
            if (sp.contains("sent:" + n.id) || Likes.vote(c, n.id) < 0) { sent++; continue; }
            best = n;
            break;
        }
        Ui.log("PNAlert", "top " + top.size() + ", read " + read + ", sent/disliked " + sent + " -> " + (best == null ? "nothing new" : best.title));
        if (best == null) return;

        String title = best.title, text = best.summary == null ? "" : best.summary;
        if (Ui.en) {
            String[] e = EnglishNews.now(c, best);
            title = e[0]; text = e[1]; // each story in its own language
        }
        Bitmap pic = null;
        if (best.image == null) repo.body(best); // fills in the picture when the story page has one
        if (best.image != null) {
            try {
                java.net.HttpURLConnection con = (java.net.HttpURLConnection) new java.net.URL(best.image).openConnection();
                con.setConnectTimeout(10000); con.setReadTimeout(15000);
                try (java.io.InputStream in = con.getInputStream()) { pic = BitmapFactory.decodeStream(in); }
            } catch (Exception ignored) { }
        }

        NotificationManager nm = c.getSystemService(NotificationManager.class);
        NotificationChannel ch = new NotificationChannel(CHANNEL, Ui.L("ਅਹਿਮ ਖ਼ਬਰਾਂ"), NotificationManager.IMPORTANCE_DEFAULT);
        ch.setDescription(Ui.L("ਦਿਨ ਵਿੱਚ ਕੁਝ ਵਾਰ ਸਭ ਤੋਂ ਦਿਲਚਸਪ ਨਵੀਂ ਖ਼ਬਰ"));
        nm.createNotificationChannel(ch);
        PendingIntent open = PendingIntent.getActivity(c, best.id.hashCode(),
                new Intent(c, MainActivity.class).putExtra("openStory", best.id).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Notification.Builder b = new Notification.Builder(c, CHANNEL)
                .setSmallIcon(R.drawable.ic_star)
                .setContentTitle(title)
                .setContentText(text)
                .setSubText(Ui.L(best.source))
                .setContentIntent(open)
                .setAutoCancel(true);
        if (pic != null) b.setLargeIcon(pic).setStyle(new Notification.BigPictureStyle().bigPicture(pic).setSummaryText(text));
        else b.setStyle(new Notification.BigTextStyle().bigText(text));
        nm.notify(NOTE, b.build());
        sp.edit().putString("day", day).putInt("count", sentToday + 1).putLong("sent:" + best.id, System.currentTimeMillis()).apply();
    }
}
