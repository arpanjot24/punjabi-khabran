package com.arpanjot.punjabinews;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The news in English (English mode). Stories from English papers keep their own English headline and summary;
 * Punjabi stories are translated, a batch of headlines and summaries per request, in the background, and kept
 * (so each is translated once). A story's whole text is translated when it is opened. Everything inside the app
 * (sorting, sections, likes) keeps working on the Punjabi text: English is only what is shown and read aloud.
 */
final class EnglishNews {
    private EnglishNews() {}

    private static final Handler main = new Handler(Looper.getMainLooper());
    private static final Map<String, String[]> cache = new LinkedHashMap<>(); // id → {title, summary}
    private static final List<NewsItem> queue = new ArrayList<>();
    private static Context app;
    private static boolean loaded, working;
    /** Called on the main thread after each batch (the list redraws). */
    static Runnable onChange;

    private static File file() { return new File(app.getFilesDir(), "english.json"); }

    private static synchronized void load(Context c) {
        if (loaded) return;
        loaded = true;
        app = c.getApplicationContext();
        try {
            File f = file();
            if (!f.exists()) return;
            JSONObject o = new JSONObject(new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8));
            for (java.util.Iterator<String> it = o.keys(); it.hasNext(); ) {
                String id = it.next();
                JSONArray a = o.getJSONArray(id);
                cache.put(id, new String[]{a.getString(0), a.getString(1)});
            }
        } catch (Exception ignored) { }
    }

    private static synchronized void save() {
        try {
            // keep the newest 3000
            while (cache.size() > 3000) cache.remove(cache.keySet().iterator().next());
            JSONObject o = new JSONObject();
            for (Map.Entry<String, String[]> e : cache.entrySet()) o.put(e.getKey(), new JSONArray().put(e.getValue()[0]).put(e.getValue()[1]));
            Files.write(file().toPath(), o.toString().getBytes(StandardCharsets.UTF_8));
        } catch (Exception ignored) { }
    }

    private static String[] known(NewsItem n) {
        if (n.enTitle != null) return new String[]{n.enTitle, n.enSummary == null ? "" : n.enSummary};
        synchronized (EnglishNews.class) { return cache.get(n.id); }
    }

    /** The headline to show: English in English mode (the Punjabi one until its translation arrives). */
    static String title(NewsItem n) {
        if (!Ui.en) return n.title;
        String[] k = known(n);
        if (k != null) return k[0];
        want(n);
        return n.title;
    }

    static String summary(NewsItem n) {
        if (!Ui.en) return n.summary;
        String[] k = known(n);
        if (k != null) return k[1];
        want(n);
        return n.summary;
    }

    /** True when the story is shown in English already. */
    static boolean ready(NewsItem n) { return known(n) != null; }

    /** Asks for the English of these stories (newest first), in the background. */
    static void prepare(Context c, List<NewsItem> items) {
        if (!Ui.en) return;
        load(c);
        for (NewsItem n : items) want(n);
    }

    private static synchronized void want(NewsItem n) {
        if (app == null || cache.containsKey(n.id) || n.enTitle != null) return;
        for (NewsItem q : queue) if (q.id.equals(n.id)) return;
        queue.add(n);
        if (!working) { working = true; new Thread(EnglishNews::work, "english").start(); }
    }

    private static void work() {
        while (true) {
            List<NewsItem> batch = new ArrayList<>();
            List<String> texts = new ArrayList<>();
            int chars = 0;
            synchronized (EnglishNews.class) {
                while (!queue.isEmpty() && batch.size() < 15 && chars < 3200) {
                    NewsItem n = queue.remove(0);
                    if (cache.containsKey(n.id)) continue;
                    batch.add(n);
                    String s = n.summary == null ? "" : n.summary;
                    if (s.length() > 300) s = s.substring(0, 300);
                    texts.add(n.title);
                    texts.add(s);
                    chars += n.title.length() + s.length();
                }
                if (batch.isEmpty()) { working = false; return; }
            }
            try {
                List<String> en = Translator.toEnglish(texts);
                synchronized (EnglishNews.class) {
                    for (int i = 0; i < batch.size(); i++) cache.put(batch.get(i).id, new String[]{en.get(2 * i), en.get(2 * i + 1)});
                }
                save();
                main.post(() -> { if (onChange != null) onChange.run(); });
            } catch (Exception e) {
                Ui.log("PNEnglish", "batch failed: " + e);
                synchronized (EnglishNews.class) { working = false; queue.clear(); } // try again on the next look
                return;
            }
        }
    }

    /** The English of a story right now (for the bulletin, on its own thread): translated if needed. */
    static String[] now(Context c, NewsItem n) {
        load(c);
        String[] k = known(n);
        if (k != null) return k;
        try {
            List<String> en = Translator.toEnglish(java.util.Arrays.asList(n.title, n.summary == null ? "" : n.summary));
            String[] r = {en.get(0), en.get(1)};
            synchronized (EnglishNews.class) { cache.put(n.id, r); }
            save();
            return r;
        } catch (Exception e) { return new String[]{n.title, n.summary}; }
    }

    /** Short Punjabi texts (key points) in English, for the bulletin; the Punjabi ones if translation fails. */
    static List<String> lines(List<String> pa) {
        if (pa == null || pa.isEmpty()) return pa;
        try { return Translator.toEnglish(pa); } catch (Exception e) { return pa; }
    }

    // ---------------------------------------------------------------- whole stories

    /** The whole story in English: an English paper's own text, or the Punjabi text translated. Kept once made. */
    static List<String> body(Context c, NewsItem n) {
        load(c);
        File f = new File(new File(c.getCacheDir(), "enbody"), Integer.toHexString(n.id.hashCode()) + "_" + n.id.length() + ".txt");
        try {
            if (f.exists()) {
                List<String> out = new ArrayList<>();
                for (String l : new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8).split("\n")) if (!l.trim().isEmpty()) out.add(l);
                if (!out.isEmpty()) return out;
            }
        } catch (Exception ignored) { }
        List<String> out = n.english ? NewsRepository.get(c).originalBody(n) : null;
        if (out == null || out.isEmpty()) {
            List<String> pa = NewsRepository.get(c).body(n);
            if (pa == null || pa.isEmpty()) return pa;
            out = new ArrayList<>();
            List<String> batch = new ArrayList<>();
            int size = 0, total = 0;
            for (String p : pa) {
                if (total > 8000) break;
                if (size + p.length() > 3500 && !batch.isEmpty()) {
                    try { out.addAll(Translator.toEnglish(batch)); } catch (Exception e) { return pa; }
                    batch.clear(); size = 0;
                }
                batch.add(p); size += p.length(); total += p.length();
            }
            if (!batch.isEmpty()) try { out.addAll(Translator.toEnglish(batch)); } catch (Exception e) { return pa; }
        }
        try {
            //noinspection ResultOfMethodCallIgnored
            f.getParentFile().mkdirs();
            Files.write(f.toPath(), String.join("\n", out).getBytes(StandardCharsets.UTF_8));
        } catch (Exception ignored) { }
        return out;
    }
}
