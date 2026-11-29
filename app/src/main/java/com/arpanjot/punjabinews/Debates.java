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
 * Each show has its usual time on air (worked out from when the parts appear), so the list can say Ui.L("ਹੁਣ ਲਾਈਵ")
 * and open the channel's live stream. Family version only.
 */
final class Debates {
    private Debates() {}

    static final String HINDI = Ui.L("ਹਿੰਦੀ"), PUNJABI = Ui.L("ਪੰਜਾਬੀ");

    /** A debate show: channel, show, its YouTube feed, its usual hours on air (India time), language. */
    static final class Show {
        final String channel, show, feed, lang, live; final int from, to; final boolean filter;
        Show(String channel, String show, String feed, int from, int to, String lang, String live, boolean filter) {
            this.channel = channel; this.show = show; this.feed = feed; this.from = from; this.to = to;
            this.lang = lang; this.live = live; this.filter = filter;
        }
        /** Ui.L("ਸ਼ਾਮ 7–8 ਵਜੇ") (Ui.L("ਤੁਹਾਡਾ ਚੈਨਲ") for one you added: no fixed time). */
        String hours() { return from < 0 ? Ui.L("ਤੁਹਾਡਾ ਚੈਨਲ") : part(from) + " " + h12(from) + "–" + h12(to) + Ui.L(" ਵਜੇ"); }
        boolean onAirNow() {
            if (from < 0) return false;
            Calendar c = Calendar.getInstance(TimeZone.getTimeZone("Asia/Kolkata"));
            int h = c.get(Calendar.HOUR_OF_DAY);
            return h >= from && h < to;
        }
    }

    private static String part(int h) { return h < 12 ? Ui.L("ਸਵੇਰੇ") : h < 16 ? Ui.L("ਦੁਪਹਿਰ") : h < 20 ? Ui.L("ਸ਼ਾਮ") : Ui.L("ਰਾਤ"); }
    private static int h12(int h) { int x = h % 12; return x == 0 ? 12 : x; }

    private static final String PL = "https://www.youtube.com/feeds/videos.xml?playlist_id=";
    private static final String CH = "https://www.youtube.com/feeds/videos.xml?channel_id=";

    /**
     * The shows. Each evening's debate is found as a full episode: YouTube's search for the show, this week's videos
     * longer than 20 minutes, from the show's own channel, with the show's name in the title (the channels' playlists
     * hold only 4-10 minute clips). live: the name the TV list uses for the channel's live stream.
     */
    static final Show[] SHOWS = {
            show(Ui.L("ਨਿਊਜ਼18 ਪੰਜਾਬ"), Ui.L("ਖ਼ਬਰਾਂ ਦਾ ਪ੍ਰਾਈਮ ਟਾਈਮ"), "Khabran Da Prime Time", "UC-crZTQNRzZgzyighTKF0nQ", "prime time", 21, 22, PUNJABI, "news18 punjab"),
            show(Ui.L("ਪੀਟੀਸੀ ਨਿਊਜ਼"), Ui.L("ਵਿਚਾਰ ਤਕਰਾਰ"), "Vichar Taqrar", "UCcMX9avFnu60FVSO1NfAvvg", "vichar taqrar|ਵਿਚਾਰ ਤਕਰਾਰ", 20, 21, PUNJABI, "ptc news"),
            show("Aaj Tak", Ui.L("Halla Bol (ਹੱਲਾ ਬੋਲ)"), "Halla Bol", "UCt4t-jeY85JegMlZ-E5UWtA", "halla bol", 18, 19, HINDI, "aaj tak"),
            show("Aaj Tak", Ui.L("Khabardar (ਖ਼ਬਰਦਾਰ)"), "Khabardar", "UCt4t-jeY85JegMlZ-E5UWtA", "khabardar", 20, 21, HINDI, "aaj tak"),
            show("Zee News", Ui.L("Taal Thok Ke (ਤਾਲ ਠੋਕ ਕੇ)"), "Taal Thok Ke", "UCIvaYmXn910QMdemBG3v1pQ", "taal thok ke", 18, 19, HINDI, "zee news"),
            show("Zee News", "DNA", "DNA Rahul Sinha", "UCIvaYmXn910QMdemBG3v1pQ", "\\bdna\\b", 21, 22, HINDI, "zee news"),
            show("India TV", Ui.L("Aaj Ki Baat (ਰਜਤ ਸ਼ਰਮਾ)"), "Aaj Ki Baat Rajat Sharma", "UCttspZesZIDEwwpVIgoZtWQ", "aaj ki baat", 21, 22, HINDI, "india tv"),
            show("India TV", "Coffee Par Kurukshetra", "Coffee Par Kurukshetra", "UCttspZesZIDEwwpVIgoZtWQ", "kurukshetra", 18, 19, HINDI, "india tv"),
            show("News18 India", Ui.L("Aar Paar (ਆਰ ਪਾਰ)"), "Aar Paar", "UCPP3etACgdUWvizcES1dJ8Q", "aar paar", 19, 20, HINDI, "news18 india"),
            show("ABP News", Ui.L("Seedha Sawal (ਸੀਧਾ ਸਵਾਲ)"), "Sandeep Chaudhary", "UCRWFSbif-RFENbBrSiez1DA", "sandeep chaudhary|seedha sawal", 19, 21, HINDI, "abp news"),
            show("Republic Bharat", "Poochta Hai Bharat", "Poochta Hai Bharat", "UC7wXt18f2iA3EDXeqAVuKng", "poochta hai bharat", 19, 21, HINDI, "republic bharat"),
            show("Times Now Navbharat", Ui.L("Rashtravad (ਰਾਸ਼ਟਰਵਾਦ)"), "Rashtravad", "UCMk9Tdc-d1BIcAFaSppiVkw", "rashtravad", 17, 18, HINDI, "navbharat"),
            show("Times Now Navbharat", Ui.L("Brahmastra (ਬ੍ਰਹਮਾਸਤਰ)"), "Brahmastra", "UCMk9Tdc-d1BIcAFaSppiVkw", "brahmastra", 13, 14, HINDI, "navbharat"),
    };

    /** A show found by search: its key holds the search words, the channel and the title pattern. */
    private static Show show(String channel, String name, String query, String channelId, String titleRe, int from, int to,
                             String lang, String live) {
        return new Show(channel, name, SEARCH + query + "|" + channelId + "|" + titleRe, from, to, lang, live, false);
    }

    private static final String SEARCH = "search:";
    private static final int MIN_S = 18 * 60, MAX_S = 3 * 3600; // a full episode; not a clip, not an all-day stream

    /** For the channel feeds: titles that are debates or panel discussions. */
    private static final Pattern DEBATE = Pattern.compile(
            "debate|ਬਹਿਸ|ਡਿਬੇਟ|ਡਿਬੇਟ|ਤਕਰਾਰ|ਮੁੱਕਦੀ ਗੱਲ|mukdi gal|ਮੁੱਦਾ|mudda|ਸਵਾਲ ਪੰਜਾਬ|ਖ਼ਾਸ ਚਰਚਾ|ਚਰਚਾ|charcha|prime time|ਪ੍ਰਾਈਮ ਟਾਈਮ|panel",
            Pattern.CASE_INSENSITIVE);

    /** One episode (or part of one). */
    static final class Ep {
        final String vid, title; final long time; final Show show; final int seconds; // 0: not known
        Ep(String vid, String title, long time, Show show, int seconds) {
            this.vid = vid; this.title = title; this.time = time; this.show = show; this.seconds = seconds;
        }

        /** Ui.L("44 ਮਿੰਟ"), Ui.L("1 ਘੰਟਾ 8 ਮਿੰਟ") (empty when not known). */
        String length() {
            if (seconds <= 0) return "";
            int m = Math.round(seconds / 60f), h = m / 60;
            return h > 0 ? h + Ui.L(h == 1 ? Ui.L(" ਘੰਟਾ ") : Ui.L(" ਘੰਟੇ ")) + (m % 60) + Ui.L(" ਮਿੰਟ") : m + Ui.L(" ਮਿੰਟ");
        }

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

    private static final long EVERY = 4 * 3600_000L, KEEP = 7 * 86400_000L;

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
                if (s != null && t > cut) out.add(new Ep(o.getString("v"), o.getString("n"), t, s, o.optInt("d", 0)));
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
                if (s.feed.startsWith(SEARCH)) {
                    for (Ep e : search(s)) if (e.time > cut && !all.containsKey(e.vid)) all.put(e.vid, e);
                    ok++;
                    continue;
                }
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
                    all.put(vid, new Ep(vid, title, t, s, 0));
                }
            } catch (Exception ignored) { /* this feed is down: the others still count */ }
        }
        if (ok == 0) return false;
        try {
            JSONArray a = new JSONArray();
            for (Ep e : all.values())
                a.put(new JSONObject().put("v", e.vid).put("n", e.title).put("t", e.time).put("f", e.show.feed).put("d", e.seconds));
            Files.write(file(c).toPath(), a.toString().getBytes(StandardCharsets.UTF_8));
            Ui.prefs(c).edit().putLong("debatesAt", System.currentTimeMillis()).apply();
        } catch (Exception ignored) { }
        return all.size() != before;
    }

    // ---------------------------------------------------------------- full episodes, by search

    /** This week's full episodes of a show (YouTube's search page, about 300 kB). */
    private static List<Ep> search(Show s) throws Exception {
        String[] k = s.feed.substring(SEARCH.length()).split("\\|", 3);
        Pattern want = Pattern.compile(k[2], Pattern.CASE_INSENSITIVE);
        String page = text("https://www.youtube.com/results?search_query=" + java.net.URLEncoder.encode(k[0], "UTF-8")
                + "&sp=EgQIAxgC&hl=en"); // this week, over 20 minutes
        int a = page.indexOf("var ytInitialData = ");
        if (a < 0) return new ArrayList<>();
        a += "var ytInitialData = ".length();
        int b = page.indexOf(";</script>", a);
        Object data = new org.json.JSONTokener(page.substring(a, b)).nextValue();
        List<Ep> out = new ArrayList<>();
        walk(data, s, k[1], want, out);
        return out;
    }

    private static void walk(Object o, Show s, String channelId, Pattern want, List<Ep> out) throws Exception {
        if (o instanceof JSONObject) {
            JSONObject j = (JSONObject) o;
            JSONObject v = j.optJSONObject("videoRenderer");
            if (v != null) { take(v, s, channelId, want, out); return; }
            for (java.util.Iterator<String> it = j.keys(); it.hasNext(); ) walk(j.get(it.next()), s, channelId, want, out);
        } else if (o instanceof JSONArray) {
            JSONArray a = (JSONArray) o;
            for (int i = 0; i < a.length(); i++) walk(a.get(i), s, channelId, want, out);
        }
    }

    private static void take(JSONObject v, Show s, String channelId, Pattern want, List<Ep> out) {
        try {
            String owner = v.getJSONObject("ownerText").getJSONArray("runs").getJSONObject(0)
                    .getJSONObject("navigationEndpoint").getJSONObject("browseEndpoint").getString("browseId");
            if (!owner.equals(channelId)) return;
            StringBuilder t = new StringBuilder();
            JSONArray runs = v.getJSONObject("title").getJSONArray("runs");
            for (int i = 0; i < runs.length(); i++) t.append(runs.getJSONObject(i).optString("text"));
            String title = t.toString();
            if (!want.matcher(title).find()) return;
            int sec = seconds(v.getJSONObject("lengthText").getString("simpleText"));
            if (sec < MIN_S || sec > MAX_S) return;
            long when = ago(v.getJSONObject("publishedTimeText").getString("simpleText"));
            out.add(new Ep(v.getString("videoId"), title, when, s, sec));
        } catch (Exception ignored) { /* a live stream now on air, or another kind of result */ }
    }

    /** "1:07:40" in seconds. */
    private static int seconds(String len) {
        int t = 0;
        for (String p : len.split(":")) t = t * 60 + Integer.parseInt(p.trim());
        return t;
    }

    private static final Pattern AGO = Pattern.compile("(\\d+)\\s*(s|sec|second|m|min|minute|h|hour|d|day|w|week|mo|month|y|year)s?\\b");

    /** "15h ago", "Streamed 1 day ago": about when. */
    private static long ago(String s) {
        Matcher m = AGO.matcher(s.toLowerCase(java.util.Locale.ROOT));
        long now = System.currentTimeMillis();
        if (!m.find()) return now;
        long n = Long.parseLong(m.group(1));
        String u = m.group(2);
        long unit = u.startsWith("s") ? 1000L : u.equals("m") || u.startsWith("min") ? 60_000L : u.startsWith("h") ? 3600_000L
                : u.startsWith("d") ? 86400_000L : u.startsWith("w") ? 7 * 86400_000L : u.startsWith("mo") ? 30 * 86400_000L : 365 * 86400_000L;
        return now - n * unit;
    }

    // ---------------------------------------------------------------- channels the reader added

    /** The built-in shows and the reader's own channels (all their videos; likes sort them). */
    static List<Show> shows(Context c) {
        List<Show> out = new ArrayList<>(java.util.Arrays.asList(SHOWS));
        for (String[] ch : mine(c)) out.add(new Show(ch[1], Ui.L("ਤੁਹਾਡਾ ਚੈਨਲ"), CH + ch[0], -1, -1, "", ch[1].toLowerCase(java.util.Locale.ROOT), false));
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
