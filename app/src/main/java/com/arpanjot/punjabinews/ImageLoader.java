package com.arpanjot.punjabinews;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.widget.ImageView;

import java.io.File;
import java.io.FileOutputStream;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Small image loader with memory + disk cache, so pictures also show offline. */
final class ImageLoader {
    private static ImageLoader instance;

    private final File dir;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService pool = Executors.newFixedThreadPool(3);
    private final LruCache<String, Bitmap> mem = new LruCache<String, Bitmap>(
            (int) Math.min(Runtime.getRuntime().maxMemory() / 6, 40L * 1024 * 1024)) {
        @Override protected int sizeOf(String k, Bitmap b) { return b.getByteCount(); }
    };

    static synchronized ImageLoader get(Context c) {
        if (instance == null) instance = new ImageLoader(c.getApplicationContext());
        return instance;
    }

    private ImageLoader(Context c) {
        dir = new File(c.getCacheDir(), "img");
        //noinspection ResultOfMethodCallIgnored
        dir.mkdirs();
    }

    private File fileFor(String url) {
        return new File(dir, Integer.toHexString(url.hashCode()) + "_" + url.length());
    }

    /** Views waiting for a picture that is already being fetched (one download per picture, however many ask). */
    private final java.util.Map<String, java.util.List<Object[]>> waiting = new java.util.HashMap<>();

    void load(ImageView view, String url, Runnable onMissing) {
        view.setTag(url);
        if (url == null || url.isEmpty()) { view.setImageDrawable(null); if (onMissing != null) onMissing.run(); return; }
        Bitmap cached = mem.get(url);
        if (cached != null) { view.animate().cancel(); view.setAlpha(1f); view.setImageBitmap(cached); return; }
        view.setImageDrawable(null);
        java.util.List<Object[]> list = waiting.get(url); // main thread only
        if (list != null) { list.add(new Object[]{view, onMissing}); return; }
        list = new java.util.ArrayList<>();
        list.add(new Object[]{view, onMissing});
        waiting.put(url, list);
        int target = Math.min(900, view.getResources().getDisplayMetrics().widthPixels);
        pool.execute(() -> {
            Bitmap b = null;
            try {
                File f = fileFor(url);
                byte[] data;
                if (f.exists()) {
                    data = java.nio.file.Files.readAllBytes(f.toPath());
                } else {
                    data = Http.bytes(url, 5 * 1024 * 1024);
                    b = decode(data, target);
                    if (b != null) {
                        // store a re-compressed small copy to keep storage low
                        try (FileOutputStream out = new FileOutputStream(f)) { b.compress(Bitmap.CompressFormat.JPEG, 80, out); }
                    }
                    data = null;
                }
                if (data != null) b = decode(data, target);
            } catch (Exception | OutOfMemoryError ignored) { }
            final Bitmap bmp = b;
            if (bmp != null) mem.put(url, bmp);
            main.post(() -> {
                java.util.List<Object[]> who = waiting.remove(url);
                if (who == null) return;
                for (Object[] w : who) {
                    ImageView v = (ImageView) w[0];
                    if (!url.equals(v.getTag())) continue; // the card shows another story now
                    if (bmp != null) {
                        v.setImageBitmap(bmp);
                        v.setAlpha(0f);
                        v.animate().alpha(1f).setDuration(180).start(); // a soft fade instead of a jump
                    } else if (w[1] != null) ((Runnable) w[1]).run();
                }
            });
        });
    }

    /** A story's picture as a small JPEG for the launcher, from the saved copy or the paper; null if there is none. Not on the main thread. */
    byte[] jpeg(String url) {
        try {
            File f = fileFor(url);
            Bitmap b = decode(f.exists() ? java.nio.file.Files.readAllBytes(f.toPath()) : Http.bytes(url, 5 * 1024 * 1024), 700);
            if (b == null) return null;
            if (b.getWidth() > 900) b = Bitmap.createScaledBitmap(b, 900, Math.max(1, b.getHeight() * 900 / b.getWidth()), true);
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            b.compress(Bitmap.CompressFormat.JPEG, 75, out);
            return out.size() > 700_000 ? null : out.toByteArray(); // one answer to another app can hold about 1 MB
        } catch (Exception | OutOfMemoryError e) { return null; }
    }

    private static Bitmap decode(byte[] data, int targetWidth) {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(data, 0, data.length, o);
        int sample = 1;
        while (o.outWidth / (sample * 2) >= targetWidth) sample *= 2;
        o = new BitmapFactory.Options();
        o.inSampleSize = sample;
        return BitmapFactory.decodeByteArray(data, 0, data.length, o);
    }

    /** Deletes pictures older than the given age. */
    void prune(long maxAgeMs) {
        pool.execute(() -> {
            File[] files = dir.listFiles();
            if (files == null) return;
            long cutoff = System.currentTimeMillis() - maxAgeMs;
            for (File f : files) if (f.lastModified() < cutoff) //noinspection ResultOfMethodCallIgnored
                f.delete();
        });
    }
}
