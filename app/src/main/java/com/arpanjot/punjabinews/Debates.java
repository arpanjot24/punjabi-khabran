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
        /** "ਸ਼ਾਮ 7–8 ਵਜੇ"; "ਸੁਤੰਤਰ ਪੱਤਰਕਾਰ" for an independent journalist; "ਤੁਹਾਡਾ ਚੈਨਲ" for one you added. */
        String hours() {
            return from == INDEPENDENT ? Ui.L("ਸੁਤੰਤਰ ਪੱਤਰਕਾਰ") : from < 0 ? Ui.L("ਤੁਹਾਡਾ ਚੈਨਲ")
                    : part(from) + " " + h12(from) + "–" + h12(to) + Ui.L(" ਵਜੇ");
        }

        /** SPINE (independent), SPINELESS (the channels most often called "Godi media"), or "" (not labelled). */
        String group() {
            String own = groups.get(channel);       // the reader's choice for this channel, if any
            if (own != null) return own;
            if (from == INDEPENDENT) return SPINE;
            for (String g : GODI) if (channel.equals(g) || channel.equals(Ui.L(g))) return SPINELESS;
            return "";
        }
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

    // ---------------------------------------------------------------- independent and sold-out channels
    // "Sold-out" (ਵਿਕੇ ਹੋਏ) by default only where credible sources say so: Republic and Times Now are named as
    // "godi media" by the Columbia Journalism Review (Aug 2026); News18 (Network18) belongs to Mukesh Ambani, whom
    // Reporters Without Borders describes as a personal friend of the prime minister owning 70+ outlets.
    // "Independent" (ਰੀੜ੍ਹ ਵਾਲੇ): journalists who left mainstream TV for their own channels (Reuters Institute
    // news creators report 2025, CJR 2026) and independent digital newsrooms. Any channel's group can be changed,
    // and any channel switched off, in the channel list.
    static final String SPINE = "spine", SPINELESS = "spineless";
    static final int INDEPENDENT = -2;
    private static final String[] GODI = {"Republic Bharat", "Times Now Navbharat", "News18 India", "ਨਿਊਜ਼18 ਪੰਜਾਬ", "News18 Punjab"};

    /** The shown names of the two groups. */
    static String label(String group) {
        return group.equals(SPINE) ? Ui.L("🦴 ਰੀੜ੍ਹ ਵਾਲੇ") : group.equals(SPINELESS) ? Ui.L("ਵਿਕੇ ਹੋਏ ਚੈਨਲ") : Ui.L("ਬਿਨਾਂ ਲੇਬਲ");
    }

    /** The reader's own group for a channel (overrides the built-in one); "" means no label. */
    private static final java.util.Map<String, String> groups = new java.util.HashMap<>();

    static void loadGroups(Context c) {
        groups.clear();
        try {
            JSONObject o = new JSONObject(Ui.prefs(c).getString("debGroups", "{}"));
            for (java.util.Iterator<String> it = o.keys(); it.hasNext(); ) { String k = it.next(); groups.put(k, o.getString(k)); }
        } catch (Exception ignored) { }
    }

    static void setGroup(Context c, String channel, String group) {
        groups.put(channel, group);
        try {
            JSONObject o = new JSONObject();
            for (java.util.Map.Entry<String, String> e : groups.entrySet()) o.put(e.getKey(), e.getValue());
            Ui.prefs(c).edit().putString("debGroups", o.toString()).apply();
        } catch (Exception ignored) { }
    }

    /** A channel's group (built-in, independent, or the reader's choice). */
    static String groupOf(Context c, String channel) {
        for (Show s : allShows(c)) if (s.channel.equals(channel)) return s.group();
        return "";
    }

    /** Independent journalists' channels: their newest long videos (8 minutes and up) this week. */
    static final Show[] INDEPENDENTS = {
            indie("Ravish Kumar", "UC0yXUUIaPVAqZLgRjvtMftw"), indie("Abhisar Sharma", "UCyjbaFoRqzAgVJahg_TJUow"),
            indie("Ajit Anjum", "UCkquFW943phrj5RbNqtqj4w"), indie("4PM", "UCqJByGbhsWdMhnDYaK-7prw"),
            indie("The Red Mike", "UC2KjFWzA41qmtd1qyPNdyDg"), indie("Newslaundry", "UCustbySVJGb659WDpdkeATg"),
            indie("The Deshbhakt", "UCmTM_hPCeckqN3cPWtYZZcg"), indie("Sakshi Joshi", "UC5bjowP9R4q1brMuxUwSkoA"),
            indie("Shyam Meera Singh", "UCyAMoOTlfSGPxrtvh6M6wig"), indie("Punya Prasun Bajpai", "UCXCG3leC3eHChlU2OPWMk_A"),
            indie("Satya Hindi", "UCrYpceU8cvXNSqaiYC-8hJA"), indie("The Wire", "UChWtJey46brNr7qHQpN6KLQ"),
            // Punjabi channels' own debates and talk shows
            new Show("Punjab Television", Ui.L("ਪੰਜਾਬ ਟੈਲੀਵਿਜ਼ਨ"), SEARCH + "Punjab Television|" + PtvVideo.CHANNEL + "|.", INDEPENDENT, INDEPENDENT, PUNJABI, "punjab television", false),
            indie("Dhruv Rathee", "UC-CSyyi47VX1lD9zyeABW3w"), indie("Article 19 India", "UC9ONsv_4hREc_3ajLMZZOSg"),
            indie("National Dastak", "UC7IdArS3MibBKFsqckq8GhQ"), indie("Bolta Hindustan", "UCBW-1-gDbevHgStfAXgbkqg"),
            indie("NewsClick", "UCOF1iS7lmNRSWVqL8N3L6kQ"), indie("Unfiltered by Samdish", "UCOtQWL2z-tFbI-mgy_Rpdgg"),
            indie("Arfa Khanum Sherwani", "UCDhKTkx_mBrJL0IWj-lZ3tg"), indie("Deepak Sharma", "UC6kMU8Kcb_BjV_b6k5j3Mdw"),
            indie("Deshkaal Plus (Mukesh Kumar)", "UCEDiE4_WZBXsN5qpGPjLIsg"), indie("News Pinch", "UCURG8Jv8fpoI_yoK5AAbMMQ"),
    };

    private static Show indie(String name, String channelId) {
        return new Show(name, name, SEARCH + name + "|" + channelId + "|.", INDEPENDENT, INDEPENDENT, HINDI, name.toLowerCase(java.util.Locale.ROOT), false);
    }

    /** Channels the reader switched off (by name). */
    static java.util.Set<String> off(Context c) { return new java.util.HashSet<>(Ui.prefs(c).getStringSet("debOff", new java.util.HashSet<>())); }

    static void setOff(Context c, java.util.Set<String> names) {
        Ui.prefs(c).edit().putStringSet("debOff", names).putLong("debatesAt", 0).apply();
    }

    /** Every channel name, in order (for the channel list). */
    static List<String> channels(Context c) {
        List<String> out = new ArrayList<>();
        for (Show s : allShows(c)) if (!out.contains(s.channel)) out.add(s.channel);
        return out;
    }
    private static final int MIN_S = 18 * 60, MAX_S = 3 * 3600; // a full episode; not a clip, not an all-day stream

    /** For the channel feeds: titles that are debates or panel discussions. */
    private static final Pattern DEBATE = Pattern.compile(
            "debate|ਬਹਿਸ|ਡਿਬੇਟ|ਡਿਬੇਟ|ਤਕਰਾਰ|ਮੁੱਕਦੀ ਗੱਲ|mukdi gal|ਮੁੱਦਾ|mudda|ਸਵਾਲ ਪੰਜਾਬ|ਖ਼ਾਸ ਚਰਚਾ|ਚਰਚਾ|charcha|prime time|ਪ੍ਰਾਈਮ ਟਾਈਮ|panel",
            Pattern.CASE_INSENSITIVE);

    /** One episode (or part of one). */
    static final class Ep {
        final String vid, title; final long time; final Show show; final int seconds; // 0: not known
        long views; // as last seen (0: not known)
        Ep(String vid, String title, long time, Show show, int seconds) {
            this.vid = vid; this.title = title; this.time = time; this.show = show; this.seconds = seconds;
        }

        /** Views an hour since it came out: what is being watched most right now. */
        double perHour() {
            double h = Math.max(1, (System.currentTimeMillis() - time) / 3600_000.0);
            return views / h;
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
            // for likes the channel's own name is left out of the title ("… | News24" is in every one of its titles),
            // and the key is the show, not the whole channel: liking one show moves that show up, not all of the channel
            String showName = show.show.equals(show.channel) ? showInTitle() : show.show;
            n.title = title.replaceAll("(?i)" + java.util.regex.Pattern.quote(show.channel), " ").replaceAll("\\s+", " ").trim();
            n.summary = showName + " " + show.lang;
            n.source = showName.isEmpty() ? show.channel : show.channel + " · " + showName;
            n.time = time;
            n.cats = 0;
            return n;
        }

        /** An independent channel's show, from the start of the title ("Rashtra Ki Baat: …" → "Rashtra Ki Baat"); "" if none. */
        private String showInTitle() {
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("^\\s*([^:|\\-–]{3,40}?)\\s*[:|\\-–]").matcher(title);
            if (!m.find()) return "";
            String h = m.group(1).trim();
            return h.split("\\s+").length <= 5 && !h.equalsIgnoreCase(show.channel) ? h : "";
        }

        String thumb() { return "https://i.ytimg.com/vi/" + vid + "/hqdefault.jpg"; }
    }

    private static final long EVERY = 4 * 3600_000L, KEEP = 7 * 86400_000L;

    private static File file(Context c) { return new File(c.getFilesDir(), "debates.json"); }

    static boolean due(Context c) { return System.currentTimeMillis() - Ui.prefs(c).getLong("debatesAt", 0) > EVERY || saved(c).isEmpty()
            || Ui.prefs(c).getInt("debList", 0) != LIST_VERSION; }

    /** Goes up when the built-in channels change, so the new ones are fetched at once. */
    private static final int LIST_VERSION = 5; // (5: Punjab Television added)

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
                if (s != null && t > cut) {
                    Ep e = new Ep(o.getString("v"), o.getString("n"), t, s, o.optInt("d", 0));
                    e.views = o.optLong("w", 0);
                    out.add(e);
                }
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
                    for (Ep e : search(s)) {
                        if (e.time <= cut) continue;
                        Ep had = all.get(e.vid);
                        if (had == null) all.put(e.vid, e);
                        else if (e.views > 0) had.views = e.views; // fresher count
                    }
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
                a.put(new JSONObject().put("v", e.vid).put("n", e.title).put("t", e.time).put("f", e.show.feed).put("d", e.seconds).put("w", e.views));
            Files.write(file(c).toPath(), a.toString().getBytes(StandardCharsets.UTF_8));
            Ui.prefs(c).edit().putLong("debatesAt", System.currentTimeMillis()).putInt("debList", LIST_VERSION).apply();
        } catch (Exception ignored) { }
        return all.size() != before;
    }

    // ---------------------------------------------------------------- other channels, found by topic

    /** A debate found on a channel not in the list (its show's feed holds the channel id). */
    static final String FOUND = "found:";

    private static File foundFile(Context c) { return new File(c.getFilesDir(), "debates_found.json"); }

    /** The channel ids already in the list (and those switched off), so a search finds only new ones. */
    private static java.util.Set<String> knownIds(Context c) {
        java.util.Set<String> ids = new java.util.HashSet<>();
        for (Show s : allShows(c)) {
            Matcher m = Pattern.compile("(UC[\\w-]{22})").matcher(s.feed);
            if (m.find()) ids.add(m.group(1));
        }
        return ids;
    }

    /**
     * Full-length debates (20+ minutes, this week) on the given topics from channels not in the list: YouTube's
     * search, one page a topic. Hindi or Punjabi titles only. Saved for the TV's "ਹੋਰ ਚੈਨਲਾਂ ਤੋਂ" row.
     * Network: off the main thread.
     */
    static List<Ep> discover(Context c, List<String> topics) {
        java.util.Set<String> known = knownIds(c), off = off(c);
        LinkedHashMap<String, Ep> got = new LinkedHashMap<>();
        for (String q : topics) {
            try {
                String page = text("https://www.youtube.com/results?search_query=" + java.net.URLEncoder.encode(q + " debate", "UTF-8")
                        + "&sp=EgQIAxgC&hl=en");
                int a = page.indexOf("var ytInitialData = ");
                if (a < 0) continue;
                a += "var ytInitialData = ".length();
                Object data = new org.json.JSONTokener(page.substring(a, page.indexOf(";</script>", a))).nextValue();
                List<JSONObject> vs = new ArrayList<>();
                collect(data, vs);
                Ui.log("PNFound", "topic " + q + ": " + vs.size() + " videos");
                for (JSONObject v : vs) {
                    try {
                        JSONObject run = v.getJSONObject("ownerText").getJSONArray("runs").getJSONObject(0);
                        String id = run.getJSONObject("navigationEndpoint").getJSONObject("browseEndpoint").getString("browseId");
                        String name = run.getString("text");
                        if (known.contains(id) || off.contains(name)) continue;
                        StringBuilder t = new StringBuilder();
                        JSONArray runs = v.getJSONObject("title").getJSONArray("runs");
                        for (int i = 0; i < runs.length(); i++) t.append(runs.getJSONObject(i).optString("text"));
                        String title = t.toString();
                        boolean hi = title.matches("(?s).*[\\u0900-\\u097F].*"), pa = NewsRepository.hasGurmukhi(title);
                        if (!hi && !pa) continue;
                        int sec = seconds(v.getJSONObject("lengthText").getString("simpleText"));
                        if (sec < MIN_S || sec > MAX_S) continue;
                        Show s = new Show(name, "", FOUND + id, INDEPENDENT, INDEPENDENT, pa ? PUNJABI : HINDI, name.toLowerCase(java.util.Locale.ROOT), false);
                        Ep e = new Ep(v.getString("videoId"), title, ago(v.getJSONObject("publishedTimeText").getString("simpleText")), s, sec);
                        JSONObject vc = v.optJSONObject("viewCountText");
                        if (vc != null) e.views = count(vc.optString("simpleText"));
                        if (e.views < 3000) continue; // (little-watched channels: often not real debates)
                        if (!got.containsKey(e.vid)) got.put(e.vid, e);
                    } catch (Exception ignored) { }
                }
            } catch (Exception e) { Ui.log("PNFound", "topic " + q + " failed: " + e); }
        }
        List<Ep> out = new ArrayList<>(got.values());
        Ui.log("PNFound", topics + " -> " + out.size() + " new");
        try {
            JSONArray a = new JSONArray();
            for (Ep e : out)
                a.put(new JSONObject().put("v", e.vid).put("n", e.title).put("t", e.time).put("c", e.show.channel)
                        .put("f", e.show.feed).put("l", e.show.lang).put("d", e.seconds).put("w", e.views));
            Files.write(foundFile(c).toPath(), a.toString().getBytes(StandardCharsets.UTF_8));
            Ui.prefs(c).edit().putLong("foundAt", System.currentTimeMillis()).apply();
        } catch (Exception ignored) { }
        return out;
    }

    /** True when the other channels were searched more than 3 hours ago. */
    static boolean discoverDue(Context c) {
        long ago = System.currentTimeMillis() - Ui.prefs(c).getLong("foundAt", 0);
        return ago > 3 * 3600_000L || (foundFile(c).length() < 10 && ago > 20 * 60_000L); // (nothing found: again soon)
    }

    /** The debates last found on other channels (not since added or switched off). */
    static List<Ep> found(Context c) {
        List<Ep> out = new ArrayList<>();
        java.util.Set<String> known = knownIds(c), off = off(c);
        try {
            File f = foundFile(c);
            if (!f.exists()) return out;
            JSONArray a = new JSONArray(new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8));
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                String feed = o.getString("f"), name = o.getString("c");
                if (known.contains(feed.substring(FOUND.length())) || off.contains(name)) continue;
                Show s = new Show(name, "", feed, INDEPENDENT, INDEPENDENT, o.optString("l", HINDI), name.toLowerCase(java.util.Locale.ROOT), false);
                Ep e = new Ep(o.getString("v"), o.getString("n"), o.getLong("t"), s, o.optInt("d", 0));
                e.views = o.optLong("w", 0);
                out.add(e);
            }
        } catch (Exception ignored) { }
        return out;
    }

    private static void collect(Object o, List<JSONObject> out) throws Exception {
        if (o instanceof JSONObject) {
            JSONObject j = (JSONObject) o;
            JSONObject v = j.optJSONObject("videoRenderer");
            if (v != null) { out.add(v); return; }
            for (java.util.Iterator<String> it = j.keys(); it.hasNext(); ) collect(j.get(it.next()), out);
        } else if (o instanceof JSONArray) {
            JSONArray a = (JSONArray) o;
            for (int i = 0; i < a.length(); i++) collect(a.get(i), out);
        }
    }

    /** A found channel watched often enough joins the reader's own channels (removable in the channel list). */
    static void addFound(Context c, String channelId, String name) {
        List<String[]> l = mine(c);
        for (String[] x : l) if (x[0].equals(channelId)) return;
        l.add(new String[]{channelId, name});
        saveMine(c, l);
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
            if (sec < (s.from == INDEPENDENT ? 8 * 60 : MIN_S) || sec > MAX_S) return;
            long when = ago(v.getJSONObject("publishedTimeText").getString("simpleText"));
            Ep ep = new Ep(v.getString("videoId"), title, when, s, sec);
            JSONObject vc = v.optJSONObject("viewCountText");
            if (vc != null) ep.views = count(vc.optString("simpleText"));
            out.add(ep);
        } catch (Exception ignored) { /* a live stream now on air, or another kind of result */ }
    }

    /** "1,234,567 views" in a number. */
    private static long count(String s) {
        String d = s == null ? "" : s.replaceAll("[^0-9]", "");
        try { return d.isEmpty() ? 0 : Long.parseLong(d); } catch (Exception e) { return 0; }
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

    /** The shows of the channels switched on (the built-in ones, independents and the reader's own). */
    static List<Show> shows(Context c) {
        java.util.Set<String> off = off(c);
        List<Show> out = new ArrayList<>();
        for (Show s : allShows(c)) if (!off.contains(s.channel)) out.add(s);
        return out;
    }

    /** All shows, switched on or off. */
    static List<Show> allShows(Context c) {
        List<Show> out = new ArrayList<>(java.util.Arrays.asList(SHOWS));
        out.addAll(java.util.Arrays.asList(INDEPENDENTS));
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
        // as a desktop browser: to a phone YouTube sends its pages in a coded form the app cannot read
        c.setRequestProperty("User-Agent", TvChannels.UA);
        c.setRequestProperty("Accept-Language", "en");
        try (InputStream in = c.getInputStream()) {
            java.io.ByteArrayOutputStream b = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[16384]; int n;
            while ((n = in.read(buf)) > 0) b.write(buf, 0, n);
            return b.toString("UTF-8");
        } finally { c.disconnect(); }
    }
}
