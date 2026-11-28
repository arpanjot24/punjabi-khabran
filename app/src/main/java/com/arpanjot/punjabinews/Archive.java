package com.arpanjot.punjabinews;

import android.content.Context;

import org.json.JSONArray;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/**
 * 📅 ਪੁਰਾਣੀਆਂ ਖ਼ਬਰਾਂ: one small compressed file per day (headline, summary, source, link, picture address),
 * kept for 30 days — a few megabytes in all. The main lists only show today; older days are read from here.
 */
final class Archive {
    private Archive() {}

    static final int DAYS = 30;

    /** One archived day: its midnight and how many stories it has. */
    static final class Day {
        final long start;
        final int count;
        final String file;
        Day(long start, int count, String file) { this.start = start; this.count = count; this.file = file; }
    }

    private static File dir(Context c) {
        File d = new File(c.getFilesDir(), "archive");
        //noinspection ResultOfMethodCallIgnored
        d.mkdirs();
        return d;
    }

    /** "20261111" for a time. */
    private static String key(long t) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(t);
        return String.format(java.util.Locale.US, "%04d%02d%02d",
                c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH));
    }

    private static long startOf(String key) {
        Calendar c = Calendar.getInstance();
        c.clear();
        c.set(Integer.parseInt(key.substring(0, 4)), Integer.parseInt(key.substring(4, 6)) - 1,
                Integer.parseInt(key.substring(6, 8)));
        return c.getTimeInMillis();
    }

    /** Adds the current stories to their days' files (called after each refresh) and drops days past 30. */
    static synchronized void save(Context c, List<NewsItem> all) {
        Map<String, List<NewsItem>> byDay = new LinkedHashMap<>();
        for (NewsItem n : all) {
            String k = key(n.time);
            List<NewsItem> l = byDay.get(k);
            if (l == null) byDay.put(k, l = new ArrayList<>());
            l.add(n);
        }
        File d = dir(c);
        for (Map.Entry<String, List<NewsItem>> e : byDay.entrySet()) {
            Map<String, NewsItem> merged = new LinkedHashMap<>();
            for (NewsItem n : read(fileFor(d, e.getKey()))) merged.put(n.id, n);
            boolean changed = false;
            for (NewsItem n : e.getValue()) {
                NewsItem had = merged.get(n.id);
                // a newer copy may have a translation, picture or summary the old one lacked
                if (had == null || !same(had, n)) { merged.put(n.id, n); changed = true; }
            }
            if (changed) write(fileFor(d, e.getKey()), new ArrayList<>(merged.values()));
        }
        prune(d);
    }

    private static boolean same(NewsItem a, NewsItem b) {
        return a.title.equals(b.title) && String.valueOf(a.summary).equals(String.valueOf(b.summary))
                && String.valueOf(a.image).equals(String.valueOf(b.image)) && a.cats == b.cats && a.cov == b.cov;
    }

    private static File fileFor(File d, String key) { return new File(d, key + ".json.gz"); }

    private static void prune(File d) {
        String oldest = key(System.currentTimeMillis() - (DAYS - 1) * 86400000L);
        File[] files = d.listFiles();
        if (files == null) return;
        for (File f : files) if (f.getName().substring(0, Math.min(8, f.getName().length())).compareTo(oldest) < 0)
            //noinspection ResultOfMethodCallIgnored
            f.delete();
    }

    /** Archived days, newest first (today included). Reads every file, so call it off the main thread. */
    static synchronized List<Day> days(Context c) {
        File[] files = dir(c).listFiles((x, name) -> name.matches("\\d{8}\\.json\\.gz"));
        List<Day> out = new ArrayList<>();
        if (files == null) return out;
        Arrays.sort(files, (a, b) -> b.getName().compareTo(a.getName()));
        for (File f : files) {
            int n = read(f).size();
            if (n > 0) out.add(new Day(startOf(f.getName().substring(0, 8)), n, f.getName()));
        }
        return out;
    }

    /** All stories of one day. */
    static synchronized List<NewsItem> load(Context c, Day day) { return read(new File(dir(c), day.file)); }

    private static List<NewsItem> read(File f) {
        List<NewsItem> out = new ArrayList<>();
        if (!f.exists()) return out;
        try (InputStream in = new GZIPInputStream(new FileInputStream(f))) {
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[16384];
            for (int r; (r = in.read(buf)) > 0; ) bo.write(buf, 0, r);
            JSONArray a = new JSONArray(new String(bo.toByteArray(), StandardCharsets.UTF_8));
            for (int i = 0; i < a.length(); i++) {
                NewsItem n = NewsItem.fromJson(a.getJSONObject(i));
                n.detailed = false; // its text may have been cleared from the phone; fetch again when opened
                out.add(n);
            }
        } catch (Exception ignored) { }
        return out;
    }

    private static void write(File f, List<NewsItem> items) {
        File tmp = new File(f.getPath() + ".tmp");
        try (OutputStream out = new GZIPOutputStream(new FileOutputStream(tmp))) {
            JSONArray a = new JSONArray();
            for (NewsItem n : items) a.put(n.toJson());
            out.write(a.toString().getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            //noinspection ResultOfMethodCallIgnored
            tmp.delete();
            return;
        }
        //noinspection ResultOfMethodCallIgnored
        tmp.renameTo(f);
    }
}
