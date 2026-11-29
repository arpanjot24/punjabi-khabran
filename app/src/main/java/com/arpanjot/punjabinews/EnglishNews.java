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
    // English mode shows each story in its own language: an English paper's in English, a Punjabi paper's in
    // Punjabi (no translation). Translating is kept only for "🌐 Translate to English" on a story in Punjabi mode.

    static String title(NewsItem n) {
        if (Ui.en && n.english && n.enTitle != null) return n.enTitle; // an English paper's own English
        return n.title;
    }

    static String summary(NewsItem n) {
        if (Ui.en && n.english && n.enSummary != null) return n.enSummary;
        return n.summary;
    }

    /** Shown in place of a Punjabi headline while its English is on the way. */
    static final String WAIT = "⏳ Translating…";

    /** English lines only (a line the translator returned still in Punjabi is left out). */
    static List<String> englishOnly(List<String> l) {
        if (l == null) return null;
        List<String> out = new ArrayList<>();
        for (String s : l) if (s != null && !NewsRepository.hasGurmukhi(s)) out.add(s);
        return out;
    }

    /** True when the story is shown in English already. */
    static boolean ready(NewsItem n) { return known(n) != null; }

    /** Asks for the English of these stories (newest first), in the background. */
    static void prepare(Context c, List<NewsItem> items) {
        if (Ui.en || !Ui.en) return; // English mode translates nothing (kept for the per-story translation)
        load(c);
        for (NewsItem n : items) want(n);
    }

    private static synchronized void want(NewsItem n) {
        if (app == null || cache.containsKey(n.id) || n.enTitle != null) return;
        for (NewsItem q : queue) if (q.id.equals(n.id)) return;
        queue.add(n);
        if (!working) { working = true; new Thread(EnglishNews::work, "english").start(); }
    }

    /** Starts the translating again (after a failure) if stories are waiting. */
    private static synchronized void kick() {
        if (working || queue.isEmpty()) return;
        working = true;
        new Thread(EnglishNews::work, "english").start();
    }

    private static void work() {
        while (true) {
            List<NewsItem> batch = new ArrayList<>();
            List<String> texts = new ArrayList<>();
            int chars = 0;
            synchronized (EnglishNews.class) {
                while (!queue.isEmpty() && batch.size() < 25 && chars < 3800) {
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
                    for (int i = 0; i < batch.size(); i++) {
                        String t = en.get(2 * i), s = en.get(2 * i + 1);
                        if (NewsRepository.hasGurmukhi(t)) { queue.add(batch.get(i)); continue; } // not translated: later
                        cache.put(batch.get(i).id, new String[]{t, NewsRepository.hasGurmukhi(s) ? "" : s});
                    }
                }
                save();
                main.post(() -> { if (onChange != null) onChange.run(); });
            } catch (Exception e) {
                Ui.log("PNEnglish", "batch failed: " + e);
                synchronized (EnglishNews.class) { queue.addAll(0, batch); working = false; } // keep them, try again soon
                main.postDelayed(EnglishNews::kick, 60_000);
                return;
            }
        }
    }

    /** The English of a story right now (for the bulletin, on its own thread): translated if needed. */
    static String[] now(Context c, NewsItem n) {
        if (Ui.en) return new String[]{title(n), summary(n) == null ? "" : summary(n)}; // as it is, in its own language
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
        if (Ui.en || pa == null || pa.isEmpty()) return pa; // English mode: Punjabi stays Punjabi
        try { return englishOnly(Translator.toEnglish(pa)); } catch (Exception e) { return new ArrayList<>(); } // never the Punjabi
    }

    // ---------------------------------------------------------------- an English paper's key points

    private static final Map<String, List<String>> enPoints = new java.util.HashMap<>();

    /** An English paper's key points, from its English text once that is saved (no download here); null till then. */
    static List<String> enPoints(Context c, NewsItem n) {
        if (!Ui.en || !n.english) return null;
        synchronized (EnglishNews.class) { if (enPoints.containsKey(n.id)) return enPoints.get(n.id); }
        File f = new File(new File(c.getCacheDir(), "enbody"), Integer.toHexString(n.id.hashCode()) + "_" + n.id.length() + ".txt");
        if (!f.exists()) return null;
        try {
            List<String> paras = new ArrayList<>();
            for (String l : new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8).split("\n")) if (!l.trim().isEmpty()) paras.add(l);
            List<String> pts = Summarizer.keyPointsEn(n.enTitle != null ? n.enTitle : n.title, paras, 3);
            if (pts.isEmpty()) pts = null;
            synchronized (EnglishNews.class) { enPoints.put(n.id, pts); }
            return pts;
        } catch (Exception e) { return null; }
    }

    // ---------------------------------------------------------------- a card's key points in English

    private static final Map<String, List<String>> points = new java.util.HashMap<>();
    private static final List<Object[]> pointQueue = new ArrayList<>(); // {id, Punjabi points}
    private static boolean pointsWorking;

    /**
     * A Punjabi story's key points in English (the same points the Punjabi card shows), or null until they are
     * translated: asked for in the background, one story per request; onChange redraws when they come.
     */
    static List<String> points(NewsItem n, List<String> pa) {
        if (!Ui.en || pa == null || pa.isEmpty()) return null;
        if (n.english) return null; // an English paper: its own English summary is shown
        if (Ui.en) return pa;       // a Punjabi paper's key points, in Punjabi
        synchronized (EnglishNews.class) {
            List<String> have = points.get(n.id);
            if (have != null) return have;
            for (Object[] q : pointQueue) if (q[0].equals(n.id)) return null;
            pointQueue.add(new Object[]{n.id, new ArrayList<>(pa)});
            if (!pointsWorking) { pointsWorking = true; new Thread(EnglishNews::workPoints, "english-points").start(); }
        }
        return null;
    }

    private static synchronized void kickPoints() {
        if (pointsWorking || pointQueue.isEmpty()) return;
        pointsWorking = true;
        new Thread(EnglishNews::workPoints, "english-points").start();
    }

    @SuppressWarnings("unchecked")
    private static void workPoints() {
        while (true) {
            Object[] job;
            synchronized (EnglishNews.class) {
                if (pointQueue.isEmpty()) { pointsWorking = false; return; }
                job = pointQueue.remove(0);
            }
            try {
                List<String> en = englishOnly(Translator.toEnglish((List<String>) job[1]));
                synchronized (EnglishNews.class) { if (!en.isEmpty()) points.put((String) job[0], en); }
                main.post(() -> { if (onChange != null) onChange.run(); });
            } catch (Exception e) {
                synchronized (EnglishNews.class) { pointQueue.add(0, job); pointsWorking = false; } // keep it, try again soon
                main.postDelayed(EnglishNews::kickPoints, 60_000);
                return;
            }
        }
    }

    // ---------------------------------------------------------------- whole stories

    /** The whole story in English: an English paper's own text, or the Punjabi text translated. Kept once made. */
    static List<String> body(Context c, NewsItem n) {
        if (Ui.en && !n.english) return NewsRepository.get(c).body(n); // a Punjabi paper: its own Punjabi text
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
        if (n.english && (out == null || out.isEmpty())) return new ArrayList<>(); // (an English paper: nothing to translate)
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
