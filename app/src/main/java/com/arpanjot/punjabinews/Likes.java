package com.arpanjot.punjabinews;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * What the reader likes: ਪਸੰਦ / ਨਾਪਸੰਦ on a story teaches the app which topics, places, people, papers and
 * sections to move up or down. Opening a story counts as a small "like" too.
 *
 * Each vote learns at once from the story's source, sections and headline words. When Gemma is on the tablet,
 * it also reads the story once and names its 4 main topics (e.g. ਕਿਸਾਨ, ਪਾਣੀ, ਸਿੱਖਿਆ), which then move every
 * story about them, not only those that share headline words. Matching later is plain word search: fast.
 */
final class Likes {
    private Likes() {}

    private static SharedPreferences votes(Context c) { return c.getSharedPreferences("votes", Context.MODE_PRIVATE); }
    private static SharedPreferences weights(Context c) { return c.getSharedPreferences("interest", Context.MODE_PRIVATE); }

    private static Map<String, Float> cache;
    /** Goes up on every vote, so the lists know to re-sort. */
    static volatile int version;
    private static Context app;

    /** +1 liked, -1 disliked, 0 neither. */
    static int vote(Context c, String id) { return votes(c).getInt(id, 0); }

    /** Records a vote (a second tap on the same button takes it back). Returns the new vote. */
    static int toggle(Context c, NewsItem n, int v) {
        int old = vote(c, n.id), now = old == v ? 0 : v;
        if (now == 0) votes(c).edit().remove(n.id).apply(); else votes(c).edit().putInt(n.id, now).apply();
        learn(c, n, (now - old) * 1.0f);
        version++;
        if (now != 0) learnTopics(c.getApplicationContext(), n, now);
        return now;
    }

    /** Opening a story to read it: a small step towards its kind of news. */
    static void opened(Context c, NewsItem n) {
        SharedPreferences s = c.getSharedPreferences("opened", Context.MODE_PRIVATE);
        if (s.contains(n.id)) return;
        s.edit().putLong(n.id, System.currentTimeMillis()).apply();
        learn(c, n, 0.15f);
    }

    /** Forgets everything learnt. */
    static void reset(Context c) {
        votes(c).edit().clear().apply();
        weights(c).edit().clear().apply();
        c.getSharedPreferences("opened", Context.MODE_PRIVATE).edit().clear().apply();
        cache = null;
        version++;
    }

    static boolean any(Context c) { return !weights(c).getAll().isEmpty(); }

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

    private static void add(Map<String, Float> w, SharedPreferences.Editor ed, String key, float by) {
        float v = Math.max(-4f, Math.min(4f, w.getOrDefault(key, 0f) + by));
        if (Math.abs(v) < 0.05f) { w.remove(key); ed.remove(key); } else { w.put(key, v); ed.putFloat(key, v); }
    }

    /** Gemma names the story's main topics, in the background, after a vote (one short question per vote). */
    private static void learnTopics(Context c, NewsItem n, int v) {
        if (!Gemma.installed(c) || Gemma.unsupported(c) != null) return;
        new Thread(() -> {
            try {
                List<String> topics = Gemma.topics(c, n.title, n.summary == null ? "" : n.summary);
                if (!AiWriter.running()) Gemma.unload();
                if (topics == null || vote(c, n.id) != v) return; // changed their mind meanwhile
                Map<String, Float> w = load(c);
                SharedPreferences.Editor ed = weights(c).edit();
                for (String t : topics) add(w, ed, "t:" + Importance.fold(t), 0.8f * v);
                ed.apply();
                Ui.log("PNLikes", "topics " + topics + " " + v);
            } catch (Throwable t) { Ui.log("PNLikes", "topics failed: " + t); }
        }, "likes-topics").start();
    }

    // ---------------------------------------------------------------- ranking

    /**
     * How much to move a story up (+) or down (−) for this reader: its own vote, plus what was learnt
     * about its paper, sections, headline words and topics. Between −10 and +6.
     */
    static double boost(NewsItem n) {
        if (app == null) return 0;
        int own = vote(app, n.id);
        if (own < 0) return -10;                 // disliked: out of the way
        Map<String, Float> w = load(app);
        double b = own > 0 ? 3 : 0;
        if (w.isEmpty()) return b;
        b += w.getOrDefault("src:" + n.source, 0f);
        double cats = 0;
        for (int bit = 0; bit < 16; bit++) if ((n.cats & (1 << bit)) != 0) cats += w.getOrDefault("cat:" + bit, 0f);
        b += Math.max(-2, Math.min(2, cats));
        double words = 0;
        for (String word : words(n.title)) words += w.getOrDefault("w:" + word, 0f);
        b += Math.max(-3, Math.min(3, words));
        String text = Importance.fold(n.title + " " + (n.summary == null ? "" : n.summary));
        double topics = 0;
        for (Map.Entry<String, Float> e : w.entrySet())
            if (e.getKey().startsWith("t:") && text.contains(e.getKey().substring(2))) topics += e.getValue();
        b += Math.max(-3, Math.min(3, topics));
        return Math.max(-10, Math.min(6, b));
    }

    static void init(Context c) { app = c.getApplicationContext(); }

    private static synchronized Map<String, Float> load(Context c) {
        if (cache == null) {
            cache = new HashMap<>();
            for (Map.Entry<String, ?> e : weights(c).getAll().entrySet())
                if (e.getValue() instanceof Float) cache.put(e.getKey(), (Float) e.getValue());
        }
        return cache;
    }

    /** Headline words worth learning: 3+ letters, not the small common words. */
    private static java.util.Set<String> words(String title) {
        java.util.Set<String> out = new java.util.HashSet<>();
        for (String raw : Importance.fold(title).split("[^\\p{L}\\p{M}0-9]+")) {
            String x = raw.toLowerCase();
            if (x.codePointCount(0, x.length()) < 3 || STOP.contains(x)) continue;
            out.add(x);
        }
        return out;
    }

    private static final java.util.Set<String> STOP = new java.util.HashSet<>(java.util.Arrays.asList(
            "ਅਤੇ", "ਦੇ", "ਦੀ", "ਦਾ", "ਨੂੰ", "ਵਿੱਚ", "ਤੋਂ", "ਲਈ", "ਨਾਲ", "ਕੀਤਾ", "ਕੀਤੀ", "ਕੀਤੇ", "ਹੈ", "ਹਨ", "ਗਿਆ",
            "ਗਈ", "ਗਏ", "ਵੀ", "ਇਸ", "ਉਸ", "ਕਰਨ", "ਕਰੇਗੀ", "ਕਰੇਗਾ", "ਹੋਇਆ", "ਹੋਈ", "ਬਾਅਦ", "ਪਹਿਲਾਂ", "ਵੱਲੋਂ",
            "ਤੇ", "ਨੇ", "ਕਿ", "ਜੋ", "ਇੱਕ", "ਦੀਆਂ", "ਦਿੱਤਾ", "ਦਿੱਤੀ", "ਲੈ", "ਕੇ", "ਰਹੇ", "ਰਹੀ", "ਰਿਹਾ", "ਨਹੀਂ",
            "the", "and", "for", "with", "from", "after", "over", "into", "says", "said", "will", "has", "have", "was",
            "are", "its", "his", "her", "who", "what", "new", "amid"));
}
