package com.arpanjot.punjabinews;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TimeZone;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 🗣 ਬਹਿਸਾਂ: the TV channels' daily prime-time debates. Channels put each evening's debate on YouTube (in parts),
 * in one playlist per show; the app reads those playlists' small public feeds every two hours and keeps a week.
 * A few Punjabi channels keep no debate playlist: their own channel feed is read and debate-like titles kept.
 * Each show has its usual time on air (worked out from when the parts appear), so the list can say "ਹੁਣ ਲਾਈਵ"
 * and open the channel's live stream. Family version only.
 */
final class Debates {
    private Debates() {}

    static final String HINDI = "ਹਿੰਦੀ", PUNJABI = "ਪੰਜਾਬੀ";

    /** A debate show: channel, show, its YouTube feed, its usual hours on air (India time), language. */
    static final class Show {
        final String channel, show, feed, lang, live; final int from, to; final boolean filter;
        Show(String channel, String show, String feed, int from, int to, String lang, String live, boolean filter) {
            this.channel = channel; this.show = show; this.feed = feed; this.from = from; this.to = to;
            this.lang = lang; this.live = live; this.filter = filter;
        }
        /** "ਸ਼ਾਮ 7–8 ਵਜੇ" ("ਤੁਹਾਡਾ ਚੈਨਲ" for one you added: no fixed time). */
        String hours() { return from < 0 ? "ਤੁਹਾਡਾ ਚੈਨਲ" : part(from) + " " + h12(from) + "–" + h12(to) + " ਵਜੇ"; }
        boolean onAirNow() {
            if (from < 0) return false;
            Calendar c = Calendar.getInstance(TimeZone.getTimeZone("Asia/Kolkata"));
            int h = c.get(Calendar.HOUR_OF_DAY);
            return h >= from && h < to;
        }
    }

    private static String part(int h) { return h < 12 ? "ਸਵੇਰੇ" : h < 16 ? "ਦੁਪਹਿਰ" : h < 20 ? "ਸ਼ਾਮ" : "ਰਾਤ"; }
    private static int h12(int h) { int x = h % 12; return x == 0 ? 12 : x; }

    private static final String PL = "https://www.youtube.com/feeds/videos.xml?playlist_id=";
    private static final String CH = "https://www.youtube.com/feeds/videos.xml?channel_id=";

    /** live: the name the TV list uses for the channel (its live stream). */
    static final Show[] SHOWS = {
            new Show("ਨਿਊਜ਼18 ਪੰਜਾਬ", "ਖ਼ਬਰਾਂ ਦਾ ਪ੍ਰਾਈਮ ਟਾਈਮ", PL + "PLRYqz2DylBvVed30X_zcU6sNWS1v1CK5_", 21, 22, PUNJABI, "news18 punjab", false),
            new Show("ਪੀਟੀਸੀ ਨਿਊਜ਼", "ਵਿਚਾਰ ਤਕਰਾਰ", PL + "PLcBmfrKPW6m0S_HxIUjyFy1cbLR7KErFT", 20, 21, PUNJABI, "ptc news", false),
            new Show("ਏਬੀਪੀ ਸਾਂਝਾ", "ਬਹਿਸ ਤੇ ਖ਼ਾਸ ਗੱਲਬਾਤ", CH + "UCYGZ0qW3w_dWExE3QzMkwZA", 19, 21, PUNJABI, "abp sanjha", true),
            new Show("ਜ਼ੀ ਪੰਜਾਬ ਹਰਿਆਣਾ ਹਿਮਾਚਲ", "ਬਹਿਸ", CH + "UC74B_5d3ikBd7t4cm4RuHTg", 19, 21, PUNJABI, "zee punjab", true),
            new Show("ਪ੍ਰੋ ਪੰਜਾਬ ਟੀਵੀ", "ਬਹਿਸ", CH + "UCCr0ngRlzR4BArGjR2v2cNw", 19, 21, PUNJABI, "pro punjab", true),
            new Show("Aaj Tak", "Halla Bol (ਹੱਲਾ ਬੋਲ)", PL + "PLP-nGFpz3fa-ZT2YKfqzI-ayeZV0n8qAh", 18, 19, HINDI, "aaj tak", false),
            new Show("Aaj Tak", "Khabardar (ਖ਼ਬਰਦਾਰ)", PL + "PLP-nGFpz3fa_WhTUe4436yzqG18CglOIu", 20, 21, HINDI, "aaj tak", false),
            new Show("Zee News", "Taal Thok Ke (ਤਾਲ ਠੋਕ ਕੇ)", PL + "PLKD9IRjNEpXvnQVQNMMccXEmUg6RjyjU8", 18, 19, HINDI, "zee news", false),
            new Show("Zee News", "DNA", PL + "PLerP3tJGI5iw", 21, 22, HINDI, "zee news", false),
            new Show("India TV", "Aaj Ki Baat (ਰਜਤ ਸ਼ਰਮਾ)", PL + "PLrPV4CIjXWRqfuPE2M3aMGB_mEcIg9kR2", 21, 22, HINDI, "india tv", false),
            new Show("India TV", "Coffee Par Kurukshetra", PL + "PLrPV4CIjXWRp-eUcROZt6GMRFd1loXhL-", 18, 19, HINDI, "india tv", false),
            new Show("News18 India", "Aar Paar (ਆਰ ਪਾਰ)", PL + "PLl9a-rLzMUxvO--lm_kKzwgXBDo8ZhVdq", 19, 20, HINDI, "news18 india", false),
            new Show("ABP News", "Seedha Sawal (ਸੀਧਾ ਸਵਾਲ)", PL + "PLEUgKXxxL44w", 19, 21, HINDI, "abp news", false),
            new Show("Republic Bharat", "Poochta Hai Bharat", PL + "PLCPti6993eOslWzmAHtYgPBPMWr-SDwmc", 19, 21, HINDI, "republic bharat", false),
            new Show("Times Now Navbharat", "Rashtravad (ਰਾਸ਼ਟਰਵਾਦ)", PL + "PLN6PzSJehn1gJ1Ad45Zk_1S1Moeiemg95", 17, 18, HINDI, "navbharat", false),
            new Show("Times Now Navbharat", "Brahmastra (ਬ੍ਰਹਮਾਸਤਰ)", PL + "PLN6PzSJehn1hu1dWeRH5gZ17P7Q9BaUfM", 13, 14, HINDI, "navbharat", false),
    };

    /** For the channel feeds: titles that are debates or panel discussions. */
    private static final Pattern DEBATE = Pattern.compile(
            "debate|ਬਹਿਸ|ਡਿਬੇਟ|ਡਿਬੇਟ|ਤਕਰਾਰ|ਮੁੱਕਦੀ ਗੱਲ|mukdi gal|ਮੁੱਦਾ|mudda|ਸਵਾਲ ਪੰਜਾਬ|ਖ਼ਾਸ ਚਰਚਾ|ਚਰਚਾ|charcha|prime time|ਪ੍ਰਾਈਮ ਟਾਈਮ|panel",
            Pattern.CASE_INSENSITIVE);

    /** One episode (or part of one). */
    static final class Ep {
        final String vid, title; final long time; final Show show;
        Ep(String vid, String title, long time, Show show) { this.vid = vid; this.title = title; this.time = time; this.show = show; }

        /** As a story, so 👍 / 👎 and "stories like it" work the same way as for the news. */
        NewsItem asItem() {
            NewsItem n = new NewsItem();
            n.id = "yt:" + vid;
            n.title = title;
            n.summary = show.show + " " + show.lang;
            n.source = show.channel;
            n.time = time;
            n.cats = 0;
            return n;
        }

        String thumb() { return "https://i.ytimg.com/vi/" + vid + "/hqdefault.jpg"; }
    }

    private static final long EVERY = 2 * 3600_000L, KEEP = 7 * 86400_000L;

    private static File file(Context c) { return new File(c.getFilesDir(), "debates.json"); }

    static boolean due(Context c) { return System.currentTimeMillis() - Ui.prefs(c).getLong("debatesAt", 0) > EVERY; }

    /** The saved list, newest first. */
    static List<Ep> saved(Context c) {
        List<Ep> out = new ArrayList<>();
        Map<String, Show> byFeed = new HashMap<>();
        for (Show s : shows(c)) byFeed.put(s.feed, s);
        try {
            File f = file(c);
            if (!f.exists()) return out;
            JSONArray a = new JSONArray(new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8));
            long cut = System.currentTimeMillis() - KEEP;
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                Show s = byFeed.get(o.getString("f"));
                long t = o.getLong("t");
                if (s != null && t > cut) out.add(new Ep(o.getString("v"), o.getString("n"), t, s));
            }
        } catch (Exception ignored) { }
        out.sort((x, y) -> Long.compare(y.time, x.time));
        return out;
    }

    /** Reads every show's feed (a few seconds: off the main thread). True when something new arrived. */
    static boolean refresh(Context c) {
        LinkedHashMap<String, Ep> all = new LinkedHashMap<>();
        for (Ep e : saved(c)) all.put(e.vid, e);
        int before = all.size(), ok = 0;
        long cut = System.currentTimeMillis() - KEEP;
        for (Show s : shows(c)) {
            try {
                String x = text(s.feed);
                ok++;
                Matcher m = ENTRY.matcher(x);
                while (m.find()) {
                    String e = m.group(1);
                    String vid = first(VID, e), title = unescape(first(TITLE, e)), pub = first(PUB, e);
                    if (vid == null || title == null || pub == null) continue;
                    if (s.filter && !DEBATE.matcher(title).find()) continue;
                    long t = parseTime(pub);
                    if (t < cut || all.containsKey(vid)) continue;
                    all.put(vid, new Ep(vid, title, t, s));
                }
            } catch (Exception ignored) { /* this feed is down: the others still count */ }
        }
        if (ok == 0) return false;
        try {
            JSONArray a = new JSONArray();
            for (Ep e : all.values())
                a.put(new JSONObject().put("v", e.vid).put("n", e.title).put("t", e.time).put("f", e.show.feed));
            Files.write(file(c).toPath(), a.toString().getBytes(StandardCharsets.UTF_8));
            Ui.prefs(c).edit().putLong("debatesAt", System.currentTimeMillis()).apply();
        } catch (Exception ignored) { }
        return all.size() != before;
    }

    // ---------------------------------------------------------------- channels the reader added

    /** The built-in shows and the reader's own channels (all their videos; likes sort them). */
    static List<Show> shows(Context c) {
        List<Show> out = new ArrayList<>(java.util.Arrays.asList(SHOWS));
        for (String[] ch : mine(c)) out.add(new Show(ch[1], "ਤੁਹਾਡਾ ਚੈਨਲ", CH + ch[0], -1, -1, "", ch[1].toLowerCase(java.util.Locale.ROOT), false));
        return out;
    }

    /** {channel id, name} of each channel the reader added. */
    static List<String[]> mine(Context c) {
        List<String[]> out = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(Ui.prefs(c).getString("myChannels", "[]"));
            for (int i = 0; i < a.length(); i++) out.add(new String[]{a.getJSONObject(i).getString("id"), a.getJSONObject(i).getString("n")});
        } catch (Exception ignored) { }
        return out;
    }

    private static void saveMine(Context c, List<String[]> l) {
        JSONArray a = new JSONArray();
        try { for (String[] x : l) a.put(new JSONObject().put("id", x[0]).put("n", x[1])); } catch (Exception ignored) { }
        Ui.prefs(c).edit().putString("myChannels", a.toString()).putLong("debatesAt", 0).apply(); // read it at once
    }

    static void removeMine(Context c, String id) {
        List<String[]> l = mine(c);
        l.removeIf(x -> x[0].equals(id));
        saveMine(c, l);
    }

    /**
     * Finds a YouTube channel from what the reader typed: a link (youtube.com/@name, /channel/UC…) or "@name"
     * or just the name's handle. Adds it and returns its name; null when not found. Network: off the main thread.
     */
    static String addMine(Context c, String input) {
        String in = input.trim();
        String url;
        Matcher id = Pattern.compile("(UC[\\w-]{22})").matcher(in);
        if (id.find()) url = "https://www.youtube.com/channel/" + id.group(1);
        else {
            Matcher h = Pattern.compile("@([\\w.-]+)").matcher(in);
            String handle = h.find() ? h.group(1) : in.replaceAll("\\s+", "");
            url = "https://www.youtube.com/@" + handle;
        }
        try {
            String page = text(url);
            Matcher ext = Pattern.compile("\"externalId\":\"(UC[\\w-]{22})\"").matcher(page);
            if (!ext.find()) return null;
            Matcher t = Pattern.compile("<meta property=\"og:title\" content=\"([^\"]+)\"").matcher(page);
            String name = t.find() ? unescape(t.group(1)) : ext.group(1);
            List<String[]> l = mine(c);
            for (String[] x : l) if (x[0].equals(ext.group(1))) return name;
            l.add(new String[]{ext.group(1), name});
            saveMine(c, l);
            return name;
        } catch (Exception e) { return null; }
    }

    /** The shows on air right now (India time). */
    static List<Show> onAir() {
        List<Show> out = new ArrayList<>();
        for (Show s : SHOWS) if (s.onAirNow()) out.add(s);
        return out;
    }

    private static final Pattern ENTRY = Pattern.compile("<entry>(.*?)</entry>", Pattern.DOTALL);
    private static final Pattern VID = Pattern.compile("<yt:videoId>([^<]+)</yt:videoId>");
    private static final Pattern TITLE = Pattern.compile("<title>([^<]*)</title>");
    private static final Pattern PUB = Pattern.compile("<published>([^<]+)</published>");

    private static String first(Pattern p, String s) { Matcher m = p.matcher(s); return m.find() ? m.group(1) : null; }

    private static String unescape(String s) {
        return s == null ? null : s.replace("&amp;", "&").replace("&quot;", "\"").replace("&#39;", "'")
                .replace("&lt;", "<").replace("&gt;", ">").trim();
    }

    private static long parseTime(String iso) {
        try {
            java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", java.util.Locale.US);
            return f.parse(iso).getTime();
        } catch (Exception e) { return 0; }
    }

    private static String text(String u) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(u).openConnection();
        c.setConnectTimeout(15000); c.setReadTimeout(20000);
        c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) PunjabiKhabran");
        try (InputStream in = c.getInputStream()) {
            java.io.ByteArrayOutputStream b = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[16384]; int n;
            while ((n = in.read(buf)) > 0) b.write(buf, 0, n);
            return b.toString("UTF-8");
        } finally { c.disconnect(); }
    }
}
