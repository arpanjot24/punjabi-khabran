package com.arpanjot.punjabinews;

import android.content.Context;
import android.content.SharedPreferences;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;

import java.io.File;
import java.nio.file.Files;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 📻 ਆਕਾਸ਼ਵਾਣੀ ਜਲੰਧਰ: the official Punjabi news bulletin of All India Radio Jalandhar (1:10 pm and 6:20 pm),
 * as recorded on newsonair.gov.in. The newest one is found on each refresh and downloaded on Wi-Fi
 * (about 6 MB, only the latest is kept), so it plays at once and without breaks. Played as it is — we don't
 * change or transcribe it.
 */
final class Radio {
    private static final String PAGE = "https://newsonair.gov.in/bulletins-city/jalandhar/";
    private static final Pattern ENTRY = Pattern.compile(
            "href=\"(https?://[^\"]+\\.mp3)\".*?<h3 class=\"title\">(.*?)</h4>\\s*<p>(.*?)</p>", Pattern.DOTALL);
    private static final String[] MONTHS_EN = {"Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"};
    private static final String[] MONTHS = {Ui.L("ਜਨਵਰੀ"), Ui.L("ਫ਼ਰਵਰੀ"), Ui.L("ਮਾਰਚ"), Ui.L("ਅਪ੍ਰੈਲ"), Ui.L("ਮਈ"), Ui.L("ਜੂਨ"),
            Ui.L("ਜੁਲਾਈ"), Ui.L("ਅਗਸਤ"), Ui.L("ਸਤੰਬਰ"), Ui.L("ਅਕਤੂਬਰ"), Ui.L("ਨਵੰਬਰ"), Ui.L("ਦਸੰਬਰ")};

    private final Context ctx;
    private final Runnable onChange;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService bg = Executors.newSingleThreadExecutor();
    private MediaPlayer player;
    private boolean loading, paused;

    Radio(Context c, Runnable onChange) { this.ctx = c.getApplicationContext(); this.onChange = onChange; }

    private SharedPreferences prefs() { return ctx.getSharedPreferences("radio", Context.MODE_PRIVATE); }

    /** Ui.L("10 ਨਵੰਬਰ, ਸ਼ਾਮ 6:20") for the newest bulletin found, or null before the first look. */
    String label() {
        String date = prefs().getString("date", null), time = prefs().getString("time", null);
        if (date == null || time == null) return null;
        String[] d = date.trim().split("\\s+"); // "10 Nov 2026"
        String day = date;
        if (d.length >= 2) for (int i = 0; i < 12; i++) if (d[1].startsWith(MONTHS_EN[i])) day = Integer.parseInt(d[0]) + " " + MONTHS[i];
        String clock = time;
        if (time.matches("\\d{3,4}")) {
            int h = Integer.parseInt(time) / 100, m = Integer.parseInt(time) % 100;
            String part = h < 12 ? Ui.L("ਸਵੇਰੇ") : h < 17 ? Ui.L("ਦੁਪਹਿਰ") : h < 20 ? Ui.L("ਸ਼ਾਮ") : Ui.L("ਰਾਤ");
            clock = part + " " + (h % 12 == 0 ? 12 : h % 12) + ":" + (m < 10 ? "0" : "") + m;
        }
        return day + ", " + clock;
    }

    boolean heard() { return prefs().getBoolean("heard", false); }
    /** Playing or paused (the controls are shown). */
    boolean isPlaying() { return player != null; }
    boolean isPaused() { return player != null && paused; }

    /** ⏸ / ▶ */
    void pauseOrResume() {
        if (player == null) return;
        try {
            if (paused) { player.start(); paused = false; main.post(tick); }
            else { player.pause(); paused = true; main.removeCallbacks(tick); }
        } catch (Exception ignored) { }
        onChange.run();
    }

    /** ⏪ / ⏩: back or ahead by some seconds. */
    void seekBy(int seconds) {
        if (player == null) return;
        try {
            int to = Math.max(0, Math.min(player.getDuration() - 1000, player.getCurrentPosition() + seconds * 1000));
            player.seekTo(to);
        } catch (Exception ignored) { }
        onChange.run();
    }
    boolean isLoading() { return loading; }

    /** Seconds played and total, for "3:20 / 10:05". */
    String progress() {
        try {
            if (player == null) return "";
            return clock(player.getCurrentPosition()) + " / " + clock(player.getDuration());
        } catch (Exception e) { return ""; }
    }

    private static String clock(int ms) {
        int s = Math.max(0, ms / 1000);
        return s / 60 + ":" + (s % 60 < 10 ? "0" : "") + s % 60;
    }

    private File file() { return new File(new File(ctx.getCacheDir(), "radio"), "latest.mp3"); }

    /** Looks for a newer bulletin (background thread). Downloads it now when on Wi-Fi. */
    synchronized void check(boolean download) { // once at a time (start-up and refresh may both ask)
        try {
            String html = Http.text(PAGE, 400_000);
            Matcher m = ENTRY.matcher(html);
            if (!m.find()) return; // the first entry is the newest
            String url = m.group(1), time = m.group(2).replaceAll("<br>|\\s+", " ").trim(), date = m.group(3).trim();
            Matcher t = Pattern.compile("(\\d{3,4})\\s*$").matcher(time);
            time = t.find() ? t.group(1) : time;
            if (!url.equals(prefs().getString("url", null))) {
                prefs().edit().putString("url", url).putString("date", date).putString("time", time)
                        .putBoolean("heard", false).putBoolean("have", false).apply();
                main.post(onChange);
            }
            if (download && !prefs().getBoolean("have", false)) fetch(url);
        } catch (Exception e) {
            Ui.log("PNRadio", "check failed: " + e);
        }
    }

    private void fetch(String url) throws Exception {
        byte[] b = Http.bytes(url, 40 * 1024 * 1024);
        File f = file();
        //noinspection ResultOfMethodCallIgnored
        f.getParentFile().mkdirs();
        File tmp = new File(f.getPath() + ".tmp");
        Files.write(tmp.toPath(), b);
        //noinspection ResultOfMethodCallIgnored
        tmp.renameTo(f);
        if (url.equals(prefs().getString("url", null))) prefs().edit().putBoolean("have", true).apply();
        Ui.log("PNRadio", "downloaded " + b.length + " bytes");
    }

    /** ▶ / ⏹. Plays the downloaded copy, downloading it first if needed. */
    void toggle() {
        if (player != null || loading) { stop(); return; }
        String url = prefs().getString("url", null);
        loading = true;
        onChange.run();
        bg.execute(() -> {
            try {
                if (url == null) check(false);
                String u = prefs().getString("url", null);
                if (u == null) throw new Exception("no bulletin");
                if (!prefs().getBoolean("have", false) || !file().exists()) fetch(u);
                main.post(this::start);
            } catch (Exception e) {
                Ui.log("PNRadio", "play failed: " + e);
                main.post(() -> {
                    loading = false;
                    android.widget.Toast.makeText(ctx, Ui.L("ਆਕਾਸ਼ਵਾਣੀ ਦਾ ਖ਼ਬਰਨਾਮਾ ਨਹੀਂ ਮਿਲਿਆ। ਇੰਟਰਨੈੱਟ ਚੈੱਕ ਕਰੋ।"),
                            android.widget.Toast.LENGTH_LONG).show();
                    onChange.run();
                });
            }
        });
    }

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (player == null) return;
            onChange.run();
            main.postDelayed(this, 1000);
        }
    };

    private void start() {
        if (!loading) return; // stopped while downloading
        loading = false;
        try {
            MediaPlayer p = new MediaPlayer();
            p.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build());
            p.setWakeMode(ctx, PowerManager.PARTIAL_WAKE_LOCK); // keeps playing with the screen off
            p.setDataSource(file().getPath());
            p.setOnCompletionListener(x -> { prefs().edit().putBoolean("heard", true).apply(); stop(); });
            p.prepare();
            p.start();
            player = p;
            paused = false;
            main.post(tick);
        } catch (Exception e) {
            Ui.log("PNRadio", "start failed: " + e);
            //noinspection ResultOfMethodCallIgnored
            file().delete();
            prefs().edit().putBoolean("have", false).apply();
        }
        onChange.run();
    }

    void stop() {
        loading = false;
        paused = false;
        main.removeCallbacks(tick);
        if (player != null) {
            try {
                if (player.getCurrentPosition() > 60_000) prefs().edit().putBoolean("heard", true).apply();
                player.release();
            } catch (Exception ignored) { }
            player = null;
        }
        onChange.run();
    }
}
