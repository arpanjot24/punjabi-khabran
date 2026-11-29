package com.arpanjot.punjabinews;

import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.BatteryManager;
import android.os.Handler;
import android.os.Looper;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Writes Gemma's Punjabi summaries for today's important stories, one at a time, in the background:
 * the most important first, never while something is being read aloud, and on battery only above 40%.
 * Each summary is saved, so the cards and the ਖ਼ਬਰਨਾਮਾ simply find it there later.
 */
final class AiWriter {
    private AiWriter() {}

    private static volatile boolean running, stop;
    private static final Handler main = new Handler(Looper.getMainLooper());
    private static final int PER_RUN = 10, TOP = 10; // only today's 10 most important stories

    static boolean running() { return running; }

    /** For the progress bar: today's stories to summarise, how many are done, and what it is doing. */
    static volatile int total, done;
    static volatile String state = "";
    private static volatile int urgent;

    /** A summary the reader asked for: goes before the background work (waits for the story in hand). */
    static java.util.List<String> summarizeNow(Context c, String title, String text) {
        urgent++;
        if (running) Gemma.cancel(); // stop the background story at once: the reader's story goes first
        try {
            java.util.List<String> pts = Gemma.summarize(c.getApplicationContext(), title, text);
            if (!running) Gemma.unload();
            return pts;
        } finally {
            urgent--;
        }
    }

    /** Starts (if switched on and not already running). onEach runs on the main thread after each new summary. */
    static void start(Context c, Runnable onEach) {
        Context ctx = c.getApplicationContext();
        if (running || !Gemma.enabled(ctx) || Gemma.unsupported(ctx) != null) return;
        running = true;
        stop = false;
        new Thread(() -> {
            try { work(ctx, onEach); }
            catch (Throwable t) { Ui.log("PNAi", "stopped: " + t); }
            finally {
                Gemma.unload(); // give the memory back
                running = false;
                if (!"battery".equals(state)) state = "idle";
                changed(onEach);
            }
        }, "ai-summaries").start();
    }

    static void stop() { stop = true; Gemma.cancel(); }

    private static void work(Context ctx, Runnable onEach) throws InterruptedException {
        NewsRepository repo = NewsRepository.get(ctx);
        List<NewsItem> todo = candidates(ctx, repo);
        Ui.log("PNAi", todo.size() + " stories to summarise");
        int[] counts = todayCounts(ctx, repo);
        total = counts[0];
        AiWriter.done = counts[1];
        state = "work";
        changed(onEach);
        int done = 0;
        for (int i = 0; i < todo.size(); i++) {
            NewsItem n = todo.get(i);
            if (stop || done >= PER_RUN || !Gemma.enabled(ctx)) break;
            while (urgent > 0 && !stop) Thread.sleep(500); // the reader asked for a summary: theirs first
            while (!stop && (Playback.get(ctx).active() && !Playback.get(ctx).paused())) Thread.sleep(3000); // not while reading aloud
            if (!batteryOk(ctx)) { Ui.log("PNAi", "battery low: waiting for the charger"); state = "battery"; changed(onEach); return; }
            List<String> paras = repo.body(n); // Punjabi text (English stories come already translated)
            StringBuilder sb = new StringBuilder();
            if (paras != null) for (String p : paras) { if (sb.length() > 3000) break; sb.append(p).append('\n'); }
            if (sb.length() < 300) continue; // too little to summarise
            long t0 = System.currentTimeMillis();
            // listening comes first: if the ਖ਼ਬਰਨਾਮਾ or Akashvani starts, stop this story at once (it is redone later)
            final boolean[] yielded = {false};
            Thread watch = new Thread(() -> {
                while (!Thread.currentThread().isInterrupted()) {
                    Playback pb = Playback.get(ctx);
                    if (urgent > 0 || (pb.active() && !pb.paused())) { yielded[0] = true; Gemma.cancel(); return; }
                    try { Thread.sleep(300); } catch (InterruptedException e) { return; }
                }
            }, "ai-yield");
            watch.start();
            List<String> pts = Gemma.summarize(ctx, n.title, sb.toString());
            watch.interrupt();
            if (stop) break;
            if (yielded[0] || urgent > 0) { Ui.log("PNAi", "gave way"); i--; continue; } // not saved: redone once the reader's story or the listening is done
            repo.saveAi(n, pts);
            done++;
            AiWriter.done++;
            changed(onEach);
            Ui.log("PNAi", (pts == null ? "rejected" : "ok") + " in " + (System.currentTimeMillis() - t0) / 1000 + "s: " + n.title);
            if (pts != null && onEach != null) main.post(onEach);
        }
    }

    private static void changed(Runnable onEach) { if (onEach != null) main.post(onEach); }

    /** {today's stories the AI summarises (the top 10), how many it has done}. */
    static int[] todayCounts(Context ctx, NewsRepository repo) {
        int d = 0;
        List<NewsItem> top = top(repo);
        for (NewsItem n : top) if (repo.aiTried(n)) d++;
        return new int[]{top.size(), d};
    }

    /** Today's 10 most important stories (likes included) that have no AI summary yet, most important first. */
    private static List<NewsItem> candidates(Context ctx, NewsRepository repo) {
        List<NewsItem> out = new ArrayList<>();
        for (NewsItem n : top(repo)) if (!repo.aiTried(n)) out.add(n);
        return out;
    }

    /** Today's 10 most important stories: what the bulletin may read, ranked. */
    private static List<NewsItem> top(NewsRepository repo) {
        long since = Importance.todayStart();
        List<NewsItem> pool = new ArrayList<>();
        Map<NewsItem, Double> rank = new HashMap<>();
        for (NewsItem n : repo.cached()) {
            if (n.time < since || (n.cats & NewsRepository.CAT_LEKH) != 0) continue;
            int part = Importance.part(n);
            if (part == Importance.NONE) continue;
            pool.add(n);
            rank.put(n, Importance.rank(n, Importance.score(n), part));
        }
        pool.sort((a, b) -> Double.compare(rank.get(b), rank.get(a)));
        return pool.size() > TOP ? new ArrayList<>(pool.subList(0, TOP)) : pool;
    }

    private static boolean batteryOk(Context c) {
        Intent b = c.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (b == null) return true;
        int status = b.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
        boolean charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL;
        int level = b.getIntExtra(BatteryManager.EXTRA_LEVEL, 100), scale = b.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
        return charging || level * 100 / Math.max(1, scale) >= 40;
    }
}
