package com.arpanjot.punjabinews;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;

/**
 * Gathers the news in the background about every half hour (when there is internet), so opening the app shows
 * fresh news at once instead of "gathering the news".
 */
public class NewsRefresh extends JobService {
    private static final int JOB = 43;

    static void schedule(Context c) {
        JobScheduler js = c.getSystemService(JobScheduler.class);
        if (js == null || js.getPendingJob(JOB) != null) return;
        js.schedule(new JobInfo.Builder(JOB, new ComponentName(c, NewsRefresh.class))
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setPeriodic(30 * 60_000L, 10 * 60_000L)
                .setPersisted(true)
                .build());
    }

    @Override public boolean onStartJob(JobParameters p) {
        new Thread(() -> {
            try { NewsRepository.get(getApplicationContext()).refresh(); } catch (Throwable t) { Ui.log("PNRefreshJob", "failed: " + t); }
            try { NewsWidget.update(getApplicationContext()); } catch (Throwable t) { Ui.log("PNWidget", "failed: " + t); }
            jobFinished(p, false);
        }, "news-refresh").start();
        return true;
    }

    @Override public boolean onStopJob(JobParameters p) { return true; }
}
