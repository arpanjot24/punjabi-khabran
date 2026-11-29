package com.arpanjot.punjabinews;

import android.content.Context;
import android.content.Intent;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * What the reader likes to watch, learnt from the debates they open and how long they watch them.
 *
 * Every debate opened is remembered with its channel, show, language and the topic words of its title
 * (people, parties, issues), and later how many seconds were watched. Watching long is a strong yes; closing
 * it within two minutes is a no. Older viewing counts less (half after a week), so tastes can change.
 *
 * A debate's score: how well its words, channel, show and language match that taste, plus how much it is
 * being watched right now and how new it is. The "for you" list keeps some variety (at most two of one channel
 * in a row, and one in five something new), and never repeats a debate already watched.
 */
final class DebateTaste {
    private DebateTaste() {}

    private static final int KEEP = 300;               // events remembered
    private static final double HALF_LIFE = 7 * 86400_000.0;

    /** The player's intent for a debate, carrying what the learning needs. */
    static Intent intent(Context c, Debates.Ep e) {
        return new Intent(c, VideoActivity.class).putExtra("yt", e.vid).putExtra("title", e.title)
                .putExtra("label", e.show.channel + (e.show.show.isEmpty() ? "" : " · " + e.show.show))
                .putExtra("channel", e.show.channel).putExtra("show", e.show.show).putExtra("lang", e.show.lang)
                .putExtra("feed", e.show.feed);
    }

    private static JSONArray events(Context c) {
        try { return new JSONArray(Ui.prefs(c).getString("debTaste", "[]")); } catch (Exception e) { return new JSONArray(); }
    }

    private static void save(Context c, JSONArray a) {
        JSONArray keep = a;
        if (a.length() > KEEP) {
            keep = new JSONArray();
            for (int i = a.length() - KEEP; i < a.length(); i++) keep.put(a.opt(i));
        }
        Ui.prefs(c).edit().putString("debTaste", keep.toString()).apply();
    }

    /** A debate was opened. */
    static void opened(Context c, Intent i) {
        String vid = i.getStringExtra("yt");
        if (vid == null) return;
        try {
            JSONArray a = events(c);
            JSONObject o = new JSONObject().put("v", vid).put("c", nz(i.getStringExtra("channel")))
                    .put("s", nz(i.getStringExtra("show"))).put("l", nz(i.getStringExtra("lang")))
                    .put("w", new JSONArray(words(nz(i.getStringExtra("title")), nz(i.getStringExtra("channel")))))
                    .put("t", System.currentTimeMillis()).put("sec", -1).put("f", nz(i.getStringExtra("feed")));
            a.put(o);
            save(c, a);
        } catch (Exception ignored) { }
    }

    /** How long the debate was watched (seconds); a channel found by search and watched twice joins the list. */
    static void watched(Context c, String vid, int seconds) {
        JSONArray a = events(c);
        try {
            for (int i = a.length() - 1; i >= 0; i--) {
                JSONObject o = a.getJSONObject(i);
                if (!o.getString("v").equals(vid)) continue;
                o.put("sec", Math.max(o.optInt("sec", -1), seconds));
                save(c, a);
                String feed = o.optString("f");
                if (feed.startsWith(Debates.FOUND) && seconds >= 300) {
                    int times = 0;
                    for (int k = 0; k < a.length(); k++) {
                        JSONObject x = a.getJSONObject(k);
                        if (feed.equals(x.optString("f")) && x.optInt("sec", 0) >= 300) times++;
                    }
                    if (times >= 2) Debates.addFound(c, feed.substring(Debates.FOUND.length()), o.getString("c"));
                }
                return;
            }
        } catch (Exception ignored) { }
    }

    /** How strongly one viewing says yes (or no). */
    private static double signal(int sec) {
        if (sec < 0) return 0.3;      // opened (watching not known yet): a small yes
        if (sec < 120) return -0.6;   // left within two minutes: not this
        if (sec < 600) return 0.6;
        if (sec < 1500) return 1.0;
        return 1.4;                   // watched most of it
    }

    /** The taste: a weight for each channel, show, language and topic word. */
    static Map<String, Double> profile(Context c) {
        Map<String, Double> p = new HashMap<>();
        JSONArray a = events(c);
        long now = System.currentTimeMillis();
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o == null) continue;
            double w = signal(o.optInt("sec", -1)) * Math.pow(0.5, (now - o.optLong("t", now)) / HALF_LIFE);
            String ch = o.optString("c");
            p.merge("c:" + ch, w, Double::sum);
            p.merge("s:" + ch + "|" + o.optString("s"), 0.5 * w, Double::sum);
            p.merge("l:" + o.optString("l"), 0.3 * w, Double::sum);
            JSONArray ws = o.optJSONArray("w");
            if (ws == null || ws.length() == 0) continue;
            double each = w / Math.sqrt(ws.length());
            for (int k = 0; k < ws.length(); k++) p.merge("w:" + ws.optString(k), each, Double::sum);
        }
        return p;
    }

    /** True when there is something learnt. */
    static boolean known(Context c) { return events(c).length() > 0; }

    /** Debates already watched for two minutes or more (not shown again for you). */
    private static Set<String> seen(Context c) {
        Set<String> s = new HashSet<>();
        JSONArray a = events(c);
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o != null && o.optInt("sec", -1) >= 120) s.add(o.optString("v"));
        }
        return s;
    }

    /** How much this debate fits the taste (the higher, the better). */
    static double score(Map<String, Double> p, Debates.Ep e) {
        double taste = p.getOrDefault("c:" + e.show.channel, 0.0)
                + p.getOrDefault("s:" + e.show.channel + "|" + e.show.show, 0.0)
                + p.getOrDefault("l:" + e.show.lang, 0.0);
        List<String> ws = words(e.title, e.show.channel);
        if (!ws.isEmpty()) {
            double m = 0;
            for (String w : ws) m += p.getOrDefault("w:" + w, 0.0);
            taste += 1.5 * m / Math.sqrt(ws.size());
        }
        double hours = Math.max(0, (System.currentTimeMillis() - e.time) / 3600_000.0);
        double popular = 0.5 * Math.log10(1 + e.perHour());
        double fresh = -0.4 * Math.min(1, hours / 48);
        return taste + popular + fresh;
    }

    /**
     * The best {@code n} debates for this reader: by score, with variety (at most two of one channel in a row,
     * every fifth from a channel not yet liked) and nothing already watched.
     */
    static List<Debates.Ep> forYou(Context c, List<Debates.Ep> all, int n) {
        Map<String, Double> p = profile(c);
        Set<String> seen = seen(c);
        List<Debates.Ep> pool = new ArrayList<>();
        Map<Debates.Ep, Double> sc = new HashMap<>();
        for (Debates.Ep e : all) if (!seen.contains(e.vid)) { pool.add(e); sc.put(e, score(p, e)); }
        pool.sort((a, b) -> Double.compare(sc.get(b), sc.get(a)));
        List<Debates.Ep> out = new ArrayList<>();
        while (out.size() < n && !pool.isEmpty()) {
            Debates.Ep pick = null;
            if ((out.size() + 1) % 5 == 0) { // something new: the most watched from a channel not yet liked
                double best = -1e9;
                for (Debates.Ep e : pool)
                    if (p.getOrDefault("c:" + e.show.channel, 0.0) <= 0 && e.perHour() > best) { best = e.perHour(); pick = e; }
            }
            if (pick == null) {
                int k = out.size();
                for (Debates.Ep e : pool) {
                    boolean twoSame = k >= 2 && out.get(k - 1).show.channel.equals(e.show.channel)
                            && out.get(k - 2).show.channel.equals(e.show.channel);
                    if (!twoSame) { pick = e; break; }
                }
                if (pick == null) pick = pool.get(0);
            }
            out.add(pick);
            pool.remove(pick);
        }
        return out;
    }

    /**
     * The topics to look for on other channels: the reader's strongest topic words, or (nothing learnt yet)
     * the words of the debates most watched right now.
     */
    static List<String> topics(Context c, List<Debates.Ep> now, int k) {
        Map<String, Double> score = new HashMap<>();
        for (Map.Entry<String, Double> e : profile(c).entrySet())
            if (e.getKey().startsWith("w:") && e.getValue() > 0) score.put(e.getKey().substring(2), e.getValue());
        if (score.size() < k) { // nothing learnt yet: the topics most of today's debates are about
            List<Debates.Ep> top = new ArrayList<>(now);
            top.sort((a, b) -> Double.compare(b.perHour(), a.perHour()));
            Map<String, Integer> count = new HashMap<>();
            for (int i = 0; i < Math.min(20, top.size()); i++)
                for (String w : new HashSet<>(words(top.get(i).title, top.get(i).show.channel))) count.merge(w, 1, Integer::sum);
            for (Map.Entry<String, Integer> e : count.entrySet())
                if (e.getValue() >= 2) score.merge(e.getKey(), 0.01 * e.getValue() * e.getValue(), Double::sum);
        }
        List<String> ws = new ArrayList<>(score.keySet());
        ws.sort((a, b) -> Double.compare(score.get(b), score.get(a)));
        return ws.subList(0, Math.min(k, ws.size()));
    }

    private static final Set<String> STOP = new HashSet<>(java.util.Arrays.asList(
            "full", "episode", "show", "live", "debate", "news", "latest", "today", "video", "breaking", "special",
            "report", "analysis", "exclusive", "part", "with", "hindi", "punjabi", "india", "indian",
            "की", "का", "के", "में", "से", "पर", "है", "और", "को", "ने", "कि", "क्या", "यह", "वह", "भी", "तो", "हो", "हैं",
            "लिए", "बड़ा", "बड़ी", "आज", "अब", "सबसे", "कैसे", "क्यों", "कौन", "रहा", "रही", "गया", "गई", "करेंगे", "होगा"));

    /** The topic words of a title (people, parties, issues): not the channel's own name or common words. */
    static List<String> words(String title, String channel) {
        Set<String> skip = Topics.terms(channel);
        List<String> out = new ArrayList<>();
        for (String w : Topics.terms(title)) {
            if (w.length() < 3 || STOP.contains(w) || skip.contains(w) || w.matches("\\d+")) continue;
            out.add(w);
        }
        return out;
    }

    private static String nz(String s) { return s == null ? "" : s; }
}
