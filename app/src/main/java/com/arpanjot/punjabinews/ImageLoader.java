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

    void load(ImageView view, String url, Runnable onMissing) {
        view.setTag(url);
        if (url == null || url.isEmpty()) { view.setImageDrawable(null); if (onMissing != null) onMissing.run(); return; }
        Bitmap cached = mem.get(url);
        if (cached != null) { view.setImageBitmap(cached); return; }
        view.setImageDrawable(null);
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
                if (!url.equals(view.getTag())) return;
                if (bmp != null) view.setImageBitmap(bmp);
                else if (onMissing != null) onMissing.run();
            });
        });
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
