package com.arpanjot.punjabinews;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * ਸੁਰਖ਼ੀਆਂ: one line per topic. Two papers' stories are the same topic when they share the day's rare words —
 * names of people, places, parties, bodies (a word few of the day's stories use) — in their headlines (and
 * summaries), within about a day of each other. Common words ("ਪੰਜਾਬ", "ਸਰਕਾਰ") count for nothing, so two
 * different stories about the same person are not joined unless they share more than the name.
 * The other papers' facts the first story does not have are kept as "ਹੋਰ ਅਖ਼ਬਾਰਾਂ ਤੋਂ".
 */
final class Topics {
    private Topics() {}

    private static final long DAY_AND_A_BIT = 30 * 3600_000L;

    /** How many of the day's stories use each word: the rarer, the more it names this story. */
    static final class Index {
        private final Map<String, Integer> df = new HashMap<>();
        private final int rareAt;
        // each story's words, worked out once (comparing hundreds of stories with each other is fast then)

        Set<String> title(NewsItem n) { return words(n)[0]; }

        Set<String> full(NewsItem n) { return words(n)[1]; }

        Index(List<NewsItem> items) {
            for (NewsItem n : items) for (String w : full(n)) df.merge(w, 1, Integer::sum);
            rareAt = Math.max(2, items.size() / 80);
        }

        boolean rare(String w) { Integer c = df.get(w); return c == null || c <= rareAt; }
    }

    /** True when a and b tell the same news (another paper's version, or another side of the same event). */
    static boolean same(Index ix, NewsItem a, NewsItem b) {
        if (Math.abs(a.time - b.time) > DAY_AND_A_BIT) return false;
        Set<String> ta = ix.title(a), tb = ix.title(b);
        if (mostlySame(ta, tb)) return true;
        int titleRare = 0;
        for (String w : ta) if (tb.contains(w) && ix.rare(w)) titleRare++;
        if (titleRare < 2) return false; // one shared name is not enough (two stories about the same person)
        if (titleRare >= 3) return true;
        Set<String> fa = ix.full(a), fb = ix.full(b);
        int allRare = 0;
        for (String w : fa) if (fb.contains(w) && ix.rare(w)) allRare++;
        return allRare >= 3;
    }

    /**
     * What the other papers add: their sentences with facts the lead story does not have (a number, a name, a
     * quote, a new turn), each with its paper. Repeats are left out. Punjabi mode: Punjabi sentences only.
     */
    static List<String[]> extras(NewsItem lead, List<NewsItem> others, int max) {
        List<String[]> out = new ArrayList<>();
        if (others == null || others.isEmpty()) return out;
        Set<String> known = terms(EnglishNews.title(lead) + " " + (lead.summary == null ? "" : lead.summary));
        for (NewsItem o : others) {
            String sum = EnglishNews.summary(o);
            List<String> sentences = new ArrayList<>();
            sentences.add(EnglishNews.title(o));
            if (sum != null) for (String s : sum.split("(?<=[.?!।])\\s+")) sentences.add(s.trim());
            for (String s : sentences) {
                if (out.size() >= max) return out;
                if (!Ui.en && !NewsRepository.hasGurmukhi(s)) continue;
                Set<String> t = terms(s);
                if (t.size() < 4) continue;
                int fresh = 0;
                for (String w : t) if (!known.contains(w)) fresh++;
                if (fresh >= Math.max(3, t.size() / 2)) {
                    out.add(new String[]{s.replaceAll("[.।]+$", ""), o.source});
                    known.addAll(t);
                }
            }
        }
        return out;
    }

    /** The extras as lines for the story page ("ਹੋਰ ਅਖ਼ਬਾਰਾਂ ਤੋਂ:" then "• fact (paper)"). */
    static List<String> withExtras(List<String> paras, NewsItem lead, List<NewsItem> others) {
        List<String[]> ex = extras(lead, others, 4);
        if (ex.isEmpty() || paras == null || paras.isEmpty()) return paras;
        List<String> out = new ArrayList<>(paras);
        out.add(Ui.L("ਹੋਰ ਅਖ਼ਬਾਰਾਂ ਤੋਂ:"));
        for (String[] e : ex) out.add("•  " + e[0] + "  (" + Ui.L(e[1]) + ")");
        return out;
    }

    private static String first(String s) {
        if (s == null) return "";
        String[] p = s.split("(?<=[.?!।])\\s+", 2);
        return p[0];
    }

    private static final Set<String> STOP = new HashSet<>(java.util.Arrays.asList(
            "the", "and", "for", "with", "from", "that", "this", "after", "over", "into", "will", "has", "have", "was",
            "are", "his", "her", "its", "says", "said", "new", "not", "but", "who", "what", "how", "why", "year", "old",
            "live", "updates", "first", "last", "day", "days", "news", "ਸਾਲ", "ਦਿਨ", "ਖ਼ਬਰਾਂ", "ਖ਼ਬਰ", "ਵੱਡੀਆਂ", "ਤਾਜ਼ਾ", "ਲਾਈਵ",
            "ਦੇ", "ਦੀ", "ਦਾ", "ਨੇ", "ਨੂੰ", "ਵਿੱਚ", "ਵਿਚ", "ਤੋਂ", "ਅਤੇ", "ਲਈ", "ਨਾਲ", "ਕੀਤਾ", "ਕੀਤੀ", "ਹੈ", "ਹਨ", "ਗਿਆ",
            "ਗਈ", "ਤੇ", "ਵੱਲੋਂ", "ਕਿਹਾ", "ਬਾਰੇ", "ਇਸ", "ਉਸ", "ਕਰਨ", "ਹੋਈ", "ਹੋਇਆ", "ਰਹੇ", "ਰਹੀ"));

    private static final Map<String, Set<String>> TERMS = java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());

    /** Each story's {headline words, headline + first-sentence words}, kept while the story is (until its text changes). */
    private static final Map<NewsItem, Object[]> STORY = java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());

    @SuppressWarnings("unchecked")
    static Set<String>[] words(NewsItem n) {
        Object[] w = STORY.get(n);
        if (w == null || w[2] != n.title || w[3] != n.summary) {
            Set<String> t = terms(n.title), f = new HashSet<>(t);
            f.addAll(terms(first(n.summary)));
            w = new Object[]{t, f, n.title, n.summary};
            STORY.put(n, w);
        }
        return new Set[]{(Set<String>) w[0], (Set<String>) w[1]};
    }

    /** terms(), remembered for each text (the same headlines are compared on every list). */
    static Set<String> cachedTerms(String s) {
        if (s == null) return new HashSet<>();
        Set<String> t = TERMS.get(s);
        if (t == null) { t = terms(s); TERMS.put(s, t); }
        return t;
    }

    /** The words that can name a story (3+ letters, not the common joining words). */
    static Set<String> terms(String s) {
        Set<String> w = new HashSet<>();
        if (s == null) return w;
        for (String x : s.toLowerCase(Locale.ROOT).replaceAll("[\\p{Punct}'’‘“”।…|]", " ").split("\\s+"))
            if (x.length() >= 3 && !STOP.contains(x)) w.add(x);
        return w;
    }

    private static boolean mostlySame(Set<String> a, Set<String> b) {
        int small = Math.min(a.size(), b.size());
        if (small < 4) return false;
        int common = 0;
        for (String s : a) if (b.contains(s)) common++;
        return common >= 0.6 * small;
    }
}
