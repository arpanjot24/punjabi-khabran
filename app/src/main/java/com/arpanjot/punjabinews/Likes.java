package com.arpanjot.punjabinews;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * What the reader likes. 👍 / 👎 on a card, a headline or a story teaches the app what to move up or down:
 *
 *  1. The story itself: liked goes up, disliked goes to the bottom.
 *  2. Stories like it: the same event in other papers, or the same subject on another day — measured by how many
 *     words two stories share (headline counts most). This works for new subjects straight away.
 *  3. Its paper, its section (Punjab, sports, …) and the headline words, learnt a little at each vote.
 *
 * Newer votes count more: everything learnt fades a little with each new vote, so tastes can change.
 * Opening a story counts as a very small like. Plain word matching: fast, works offline, no AI.
 */
final class Likes {
    private Likes() {}

    private static SharedPreferences votes(Context c) { return c.getSharedPreferences("votes", Context.MODE_PRIVATE); }
    private static SharedPreferences weights(Context c) { return c.getSharedPreferences("interest", Context.MODE_PRIVATE); }
    /** The words of the last stories voted on (for "stories like it"): id → "vote|word word word". */
    private static SharedPreferences memory(Context c) { return c.getSharedPreferences("voted", Context.MODE_PRIVATE); }

    private static final int MEMORY = 300;     // stories remembered for "like it"
    private static final float FADE = 0.97f;   // what was learnt fades a little at each new vote

    private static Map<String, Float> cache;
    private static List<Remembered> remembered;
    private static final Map<String, Double> boosts = new HashMap<>();
    private static Context app;
    /** Goes up on every vote, so the lists know to re-sort. */
    static volatile int version;

    private static final class Remembered {
        final int vote; final Set<String> words;
        Remembered(int vote, Set<String> words) { this.vote = vote; this.words = words; }
    }

    static void init(Context c) { app = c.getApplicationContext(); }

    /** +1 liked, -1 disliked, 0 neither. */
    static int vote(Context c, String id) { return votes(c).getInt(id, 0); }

    /** Records a vote (a second tap on the same button takes it back). Returns the new vote. */
    static synchronized int toggle(Context c, NewsItem n, int v) {
        int old = vote(c, n.id), now = old == v ? 0 : v;
        if (now == 0) votes(c).edit().remove(n.id).apply(); else votes(c).edit().putInt(n.id, now).apply();
        if (now != 0) fade(c);
        learn(c, n, (now - old) * 1.0f);
        remember(c, n, now);
        changed();
        return now;
    }

    /** Opening a story to read it: a small step towards its kind of news. */
    static synchronized void opened(Context c, NewsItem n) {
        SharedPreferences s = c.getSharedPreferences("opened", Context.MODE_PRIVATE);
        if (s.contains(n.id)) return;
        s.edit().putLong(n.id, System.currentTimeMillis()).apply();
        learn(c, n, 0.15f);
        synchronized (boosts) { boosts.clear(); } // (no re-sort for this: the list stays where the reader left it)
    }

    /** Forgets everything learnt. */
    static synchronized void reset(Context c) {
        votes(c).edit().clear().apply();
        weights(c).edit().clear().apply();
        memory(c).edit().clear().apply();
        c.getSharedPreferences("opened", Context.MODE_PRIVATE).edit().clear().apply();
        cache = null;
        remembered = null;
        changed();
    }

    static boolean any(Context c) { return !weights(c).getAll().isEmpty() || !votes(c).getAll().isEmpty(); }

    private static void changed() { synchronized (boosts) { boosts.clear(); } version++; }

    // ---------------------------------------------------------------- learning

    private static void learn(Context c, NewsItem n, float by) {
        if (by == 0) return;
        Map<String, Float> w = load(c);
        SharedPreferences.Editor ed = weights(c).edit();
        add(w, ed, "src:" + n.source, 0.6f * by);
        for (int bit = 0; bit < 16; bit++) if ((n.cats & (1 << bit)) != 0) add(w, ed, "cat:" + bit, 0.4f * by);
        for (String word : words(n.title)) add(w, ed, "w:" + word, 0.35f * by);
        ed.apply();
    }

    private static void fade(Context c) {
        Map<String, Float> w = load(c);
        SharedPreferences.Editor ed = weights(c).edit();
        for (String k : new ArrayList<>(w.keySet())) add(w, ed, k, w.get(k) * (FADE - 1));
        ed.apply();
    }

    private static void add(Map<String, Float> w, SharedPreferences.Editor ed, String key, float by) {
        Float had = w.get(key);
        float v = Math.max(-4f, Math.min(4f, (had == null ? 0f : had) + by));
        if (Math.abs(v) < 0.05f) { w.remove(key); ed.remove(key); } else { w.put(key, v); ed.putFloat(key, v); }
    }

    private static void remember(Context c, NewsItem n, int v) {
        SharedPreferences m = memory(c);
        if (v == 0) { m.edit().remove(n.id).apply(); remembered = null; return; }
        Set<String> ws = storyWords(n);
        m.edit().putString(n.id, System.currentTimeMillis() + "|" + v + "|" + String.join(" ", ws)).apply();
        Map<String, ?> all = m.getAll();
        if (all.size() > MEMORY) { // forget the oldest
            String oldest = null; long t = Long.MAX_VALUE;
            for (Map.Entry<String, ?> e : all.entrySet()) {
                long at = parseTime(String.valueOf(e.getValue()));
                if (at < t) { t = at; oldest = e.getKey(); }
            }
            if (oldest != null) m.edit().remove(oldest).apply();
        }
        remembered = null;
    }

    private static long parseTime(String s) {
        try { return Long.parseLong(s.substring(0, s.indexOf('|'))); } catch (Exception e) { return 0; }
    }

    private static synchronized List<Remembered> remembered(Context c) {
        if (remembered == null) {
            remembered = new ArrayList<>();
            for (Object o : memory(c).getAll().values()) {
                String[] p = String.valueOf(o).split("\\|", 3);
                if (p.length < 3) continue;
                Set<String> ws = new HashSet<>(java.util.Arrays.asList(p[2].split(" ")));
                try { remembered.add(new Remembered(Integer.parseInt(p[1]), ws)); } catch (NumberFormatException ignored) { }
            }
        }
        return remembered;
    }

    // ---------------------------------------------------------------- ranking

    /**
     * How much to move a story up (+) or down (−) for this reader. Between −10 and +7.
     * Kept until the next vote (sorting asks for it many times).
     */
    static double boost(NewsItem n) {
        if (app == null) return 0;
        synchronized (boosts) { Double b = boosts.get(n.id); if (b != null) return b; }
        double b = compute(n);
        synchronized (boosts) { boosts.put(n.id, b); }
        return b;
    }

    /** "ਤੁਹਾਡੀ ਪਸੰਦ": a story moved up clearly because of the reader's likes (shown on its card). */
    static boolean forYou(NewsItem n) { return boost(n) >= 2.5 && vote(app, n.id) == 0; }

    private static double compute(NewsItem n) {
        int own = vote(app, n.id);
        if (own < 0) return -10;                 // disliked: out of the way
        double b = own > 0 ? 3 : 0;

        // stories like it: the closest liked one pulls up, the closest disliked one pushes down
        List<Remembered> mem = remembered(app);
        if (!mem.isEmpty() && own == 0) {
            Set<String> ws = storyWords(n);
            double up = 0, down = 0;
            for (Remembered r : mem) {
                double s = similar(ws, r.words);
                if (r.vote > 0) up = Math.max(up, s); else down = Math.max(down, s);
            }
            b += 5 * up - 6 * down;
        }

        Map<String, Float> w = load(app);
        if (!w.isEmpty()) {
            b += get(w, "src:" + n.source);
            double cats = 0;
            for (int bit = 0; bit < 16; bit++) if ((n.cats & (1 << bit)) != 0) cats += get(w, "cat:" + bit);
            b += Math.max(-2, Math.min(2, cats));
            double words = 0;
            for (String word : words(n.title)) words += get(w, "w:" + word);
            b += Math.max(-3, Math.min(3, words));
        }
        return Math.max(-10, Math.min(7, b));
    }

    private static float get(Map<String, Float> w, String k) { Float f = w.get(k); return f == null ? 0f : f; }

    /** 0–1: how much two stories are about the same thing (shared words; 0 below 3 shared). */
    private static double similar(Set<String> a, Set<String> b) {
        if (a.isEmpty() || b.isEmpty()) return 0;
        int same = 0;
        for (String x : a) if (b.contains(x)) same++;
        if (same < 3) return 0;
        return Math.min(1, same / (double) Math.min(a.size(), b.size()) * 1.6);
    }

    private static synchronized Map<String, Float> load(Context c) {
        if (cache == null) {
            cache = new HashMap<>();
            for (Map.Entry<String, ?> e : weights(c).getAll().entrySet())
                if (e.getValue() instanceof Float) cache.put(e.getKey(), (Float) e.getValue());
        }
        return cache;
    }

    /** The story's words that say what it is about: headline and summary, without small common words. */
    private static Set<String> storyWords(NewsItem n) {
        Set<String> out = words(n.title);
        if (n.summary != null) {
            String s = n.summary.length() > 300 ? n.summary.substring(0, 300) : n.summary;
            out.addAll(words(s));
        }
        return out;
    }

    /** Words worth learning: 3+ letters, not the small common words. */
    private static Set<String> words(String text) {
        Set<String> out = new HashSet<>();
        if (text == null) return out;
        for (String raw : Importance.fold(text).split("[^\\p{L}\\p{M}0-9]+")) {
            String x = raw.toLowerCase();
            if (x.codePointCount(0, x.length()) < 3 || STOP.contains(x)) continue;
            out.add(x);
        }
        return out;
    }

    private static final Set<String> STOP = new HashSet<>(java.util.Arrays.asList(
            "ਅਤੇ", "ਦੇ", "ਦੀ", "ਦਾ", "ਨੂੰ", "ਵਿੱਚ", "ਤੋਂ", "ਲਈ", "ਨਾਲ", "ਕੀਤਾ", "ਕੀਤੀ", "ਕੀਤੇ", "ਹੈ", "ਹਨ", "ਗਿਆ",
            "ਗਈ", "ਗਏ", "ਵੀ", "ਇਸ", "ਉਸ", "ਕਰਨ", "ਕਰੇਗੀ", "ਕਰੇਗਾ", "ਹੋਇਆ", "ਹੋਈ", "ਬਾਅਦ", "ਪਹਿਲਾਂ", "ਵੱਲੋਂ",
            "ਤੇ", "ਨੇ", "ਕਿ", "ਜੋ", "ਇੱਕ", "ਦੀਆਂ", "ਦਿੱਤਾ", "ਦਿੱਤੀ", "ਲੈ", "ਕੇ", "ਰਹੇ", "ਰਹੀ", "ਰਿਹਾ", "ਨਹੀਂ",
            "ਕਰ", "ਕਰਕੇ", "ਹੋ", "ਹੋਣ", "ਸੀ", "ਸਨ", "ਇਹ", "ਉਹ", "ਆਪਣੇ", "ਆਪਣੀ", "ਕਿਹਾ", "ਦੱਸਿਆ", "ਮੌਕੇ", "ਦੌਰਾਨ",
            "ਤਹਿਤ", "ਵਾਲੇ", "ਵਾਲੀ", "ਵਾਲਾ", "ਸਬੰਧੀ", "ਬਾਰੇ", "ਲੋਕਾਂ", "ਅੱਜ", "ਕੱਲ੍ਹ", "ਹੁਣ", "ਜਾਵੇਗਾ", "ਜਾਵੇਗੀ",
            "the", "and", "for", "with", "from", "after", "over", "into", "says", "said", "will", "has", "have", "was",
            "are", "its", "his", "her", "who", "what", "new", "amid", "this", "that", "been", "were"));
}
