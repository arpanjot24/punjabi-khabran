package com.arpanjot.punjabinews;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * A written companion for a Punjab Television video. YouTube does not let apps read a video's captions, so
 * what is said in it cannot be summarised. But the channel's titles list the matters discussed
 * ("ਦੇਤਾ ਦਖਲ ਜਥੇਦਾਰ ਨੇ ! ਹੋਵੇਗੀ ਇਕੱਠੀ ਸਿੱਖ ਰਾਜਨੀਤੀ ਇੱਕ ਥਾਂ? …"): those become points, and each point is
 * matched to the day's written news about the same thing, which can be read instead of watching.
 */
final class VideoTopics {
    private VideoTopics() {}

    /** One matter from the title, with the news stories about it (possibly none). */
    static final class Topic {
        final String text;
        final List<NewsItem> news = new ArrayList<>();
        Topic(String text) { this.text = text; }
    }

    /** The matters named in a title: its parts between "!", "?", "।", "|" and "…". */
    static List<String> split(String title) {
        List<String> out = new ArrayList<>();
        if (title == null) return out;
        for (String part : title.split("[!?।|…]+|\\.{2,}|,{2,}")) {
            String p = part.replaceAll("^[\\s,;:\\-–—'\"‘’“”]+|[\\s,;:\\-–—'\"‘’“”]+$", "");
            if (p.split("\\s+").length >= 2 && p.length() >= 8) out.add(p);
        }
        return out;
    }

    /** Words that carry no topic. */
    private static final Set<String> STOP = new HashSet<>(java.util.Arrays.asList(
            "ਵਿੱਚ", "ਵਿਚ", "ਨਾਲ", "ਲਈ", "ਤੋਂ", "ਅਤੇ", "ਵੀ", "ਹੀ", "ਨੂੰ", "ਦੀਆਂ", "ਦੇ", "ਦੀ", "ਦਾ", "ਨੇ", "ਹੈ", "ਹਨ", "ਸੀ",
            "ਹੋ", "ਹੋਈ", "ਹੋਇਆ", "ਹੋਵੇਗੀ", "ਹੋਵੇਗਾ", "ਕਰ", "ਕਰਤੇ", "ਕੀਤਾ", "ਕੀਤੀ", "ਵਾਲੀ", "ਵਾਲਾ", "ਵਾਲੇ", "ਨਵੇਂ", "ਨਵਾਂ",
            "ਨਵੀਂ", "ਬਾਅਦ", "ਪਹਿਲਾਂ", "ਵੱਡਾ", "ਵੱਡੀ", "ਵੱਡੇ", "ਇੱਕ", "ਇਹ", "ਉਹ", "ਕਿਉਂ", "ਕਿਵੇਂ", "ਕੀ", "ਗਏ", "ਗਿਆ", "ਗਈ",
            "ਸਾਲਾਂ", "ਸਾਲ", "ਬੰਦੇ", "ਥਾਂ", "ਤੇ", "ਉੱਤੇ", "ਬਾਰੇ", "ਹੁਣ", "ਫਿਰ", "ਜਾਂ", "ਪਰ", "ਸਭ", "ਆਪਣੇ", "ਆਪਣੀ", "ਆਪਣਾ"));

    /** Everyday words of political news: sharing only these does not make two headlines the same matter. */
    private static final Set<String> GENERIC = new HashSet<>();
    static {
        for (String w : new String[]{"ਪ੍ਰਧਾਨ", "ਪ੍ਰਧਾਨਗੀ", "ਮੰਤਰੀ", "ਸ਼ਾਮਿਲ", "ਸ਼ਾਮਲ", "ਪੰਜਾਬ", "ਪੰਜਾਬੀ", "ਸਿੰਘ", "ਕੌਰ", "ਕਾਂਗਰਸ",
                "ਕਾਂਗਰਸੀ", "ਸਰਕਾਰ", "ਚੋਣ", "ਚੋਣਾਂ", "ਸਿਆਸੀ", "ਸਿਆਸਤ", "ਪਾਰਟੀ", "ਅਕਾਲੀ", "ਪੁਲਿਸ", "ਪੁਲਸ", "ਮੁੱਖ", "ਖ਼ਬਰ",
                "ਮਾਮਲਾ", "ਮਾਮਲੇ", "ਲੋਕ", "ਦਿੱਲੀ", "ਭਾਰਤ", "ਦੇਸ਼", "ਫ਼ੈਸਲਾ", "ਐਲਾਨ", "ਹਮਲਾ", "ਹਮਲੇ", "ਸਵਾਲ", "ਆਗੂ", "ਵਿਧਾਇਕ",
                "ਚਿਹਰਾ", "ਝਟਕਾ", "ਹਲਚਲ", "ਬਿਆਨ", "ਮੰਗ", "ਖ਼ਿਲਾਫ਼", "ਕੇਂਦਰ", "ਸਾਬਕਾ", "ਜ਼ਿਲ੍ਹਾ"})
            GENERIC.add(root(Importance.fold(w)));
    }

    /** A word's root, so "ਜਥੇਦਾਰ" and "ਜਥੇਦਾਰਾਂ" count as the same. */
    private static String root(String w) { return w.length() > 5 ? w.substring(0, 5) : w; }

    static Set<String> roots(String text) {
        Set<String> out = new HashSet<>();
        if (text == null) return out;
        for (String w : Importance.fold(text).replaceAll("[\\p{Punct}'’‘“”।…|,]", " ").split("\\s+")) {
            if (w.length() < 3 || STOP.contains(w) || w.matches("\\d+")) continue;
            out.add(root(w));
        }
        return out;
    }

    /**
     * The title's matters, each with up to two of the given stories about it (give it Punjab's news: the channel
     * is about Punjab). A story matches when its headline shares two telling words with the matter.
     */
    static List<Topic> match(String title, List<NewsItem> pool) {
        // how many headlines each word-root appears in: a root seen everywhere ("ਪੰਜਾਬ") says little
        Map<String, Integer> seen = new HashMap<>();
        List<Set<String>> heads = new ArrayList<>();
        for (NewsItem n : pool) {
            Set<String> h = roots(n.title);
            heads.add(h);
            for (String r : h) seen.merge(r, 1, Integer::sum);
        }
        int total = Math.max(1, pool.size());
        List<Topic> out = new ArrayList<>();
        Set<NewsItem> used = new HashSet<>();
        for (String text : split(title)) {
            Topic t = new Topic(text);
            Set<String> want = roots(text);
            List<NewsItem> best = new ArrayList<>();
            Map<NewsItem, Double> score = new HashMap<>();
            for (int i = 0; i < pool.size(); i++) {
                NewsItem n = pool.get(i);
                if (used.contains(n)) continue;
                // two of the matter's words must be in the headline itself, and one of them must be a telling
                // one (a name, a thing) rather than everyday political vocabulary; rarer words rank higher
                double s = 0;
                int shared = 0;
                boolean telling = false;
                for (String r : want) {
                    if (!heads.get(i).contains(r)) continue;
                    shared++;
                    if (!GENERIC.contains(r)) telling = true;
                    s += Math.log((double) total / (1 + seen.getOrDefault(r, 0)));
                }
                if (shared < 2 || !telling) continue;
                if (n.source.startsWith("ਪੰਜਾਬ ਟੈਲੀਵਿਜ਼ਨ")) s *= 1.3; // the channel's own written report
                score.put(n, s);
                best.add(n);
            }
            best.sort((a, b) -> Double.compare(score.get(b), score.get(a)));
            for (int k = 0; k < Math.min(2, best.size()); k++) { t.news.add(best.get(k)); used.add(best.get(k)); }
            out.add(t);
        }
        return out;
    }
}
