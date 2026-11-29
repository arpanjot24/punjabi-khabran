package com.arpanjot.punjabinews;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 📺 The live-TV channel list. A built-in list works from the first start; every 15 minutes (when the TV screen
 * is opened) the app also reads the public Punjabi playlists of the iptv-org project, tries each stream, and keeps
 * only the ones that answer — so channels that stop disappear and new ones appear on their own.
 * The links are community-collected: some channels' own servers, some third-party restreams. Family version only.
 */
final class TvChannels {
    static final String UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/147.0.0.0 Safari/537.36";
    static final String NEWS = "news", HINDI = "hindi", GURBANI = "gurbani";

    static final class Ch {
        final String name, url, group;
        Ch(String name, String url, String group) { this.name = name; this.url = url; this.group = group; }
        /** The name as shown: Punjabi when the app knows it, else as published. */
        String shown() { String p = punjabi(name); return p != null ? p : name; }
        boolean hasPunjabi() { return punjabi(name) != null; }
    }

    private static final long EVERY = 15 * 60 * 1000L;
    private static final String[] SOURCES = {
            "https://iptv-org.github.io/iptv/languages/pan.m3u",
            "https://iptv-org.github.io/iptv/countries/in.m3u"};
    private static final Pattern WANT = Pattern.compile(
            "punjab|ptc|sanjha|daily ?post|spokesman|chardikl|gtc news|d5 channel|jagbani|pro punjab|ajit|gurbani|gurbaani|kirtan|darbar|golden temple|harmandir|simran|sikh|anandpur",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern GURBANI_NAME = Pattern.compile(
            "gurbani|gurbaani|kirtan|darbar|golden temple|harmandir|simran|anandpur|amrit", Pattern.CASE_INSENSITIVE);
    private static final Pattern SKIP = Pattern.compile("god stands|christ|church|jesus", Pattern.CASE_INSENSITIVE);
    /** The big Hindi news channels (their evening debates are in 🗣 ਬਹਿਸਾਂ too). */
    private static final Pattern HINDI_NAME = Pattern.compile(
            "^(aaj tak|aaj tak hd|abp news|zee news|india tv|ndtv india|news18 india|republic bharat|tv9 bharatvarsh|times now navbharat|news 24 \\(india\\)|news nation|dd news)\\b",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern ATTR = Pattern.compile("[\\w-]+=\"[^\"]*\"");
    private static final Pattern GROUP = Pattern.compile("group-title=\"([^\"]*)\"");
    private static final Pattern JUNK = Pattern.compile("\\s*\\(\\d+p\\)|\\s*\\[[^\\]]*\\]");

    /** name, stream, group — used until the first fresh list arrives, and always tested again with the rest. */
    private static final String[][] BUILT_IN = {
            {"PTC News", "https://fta.ektv.in/live/182/master.m3u8", NEWS},
            {"ABP Sanjha", "https://fta.ektv.in/live/641/master.m3u8", NEWS},
            {"News18 Punjab Haryana Himachal", "https://n18syndication.akamaized.net/bpk-tv/News18_Punjab_Haryana_HP_NW18_MOB/output01/master.m3u8", NEWS},
            {"Zee Punjab Haryana Himachal", "https://vg-zeefta.akamaized.net/ptnr-yupptv/title-zeepunjabharyanahima/v1/master/611d79b11b77e2f571934fd80ca1413453772ac7/65eed269-2f3a-4dd0-ac89-d18959af28e3/main.m3u8", NEWS},
            {"India News Punjab Himachal", "https://fta.ektv.in/live/642/master.m3u8", NEWS},
            {"Aaj Tak", "https://feeds.intoday.in/aajtak/api/aajtakhd/master.m3u8", HINDI},
            {"ABP News", "https://abpmitv.akamaized.net/hls/live/2042842/abpnews/master.m3u8", HINDI},
            {"Zee News", "https://dknttpxmr0dwf.cloudfront.net/index_57.m3u8", HINDI},
            {"India TV", "https://vg-indiatv-waves.vgcdn.net/vglive-sk-394591/playlist.m3u8", HINDI},
            {"NDTV India", "https://backupndtvindiaelemarchana.akamaized.net/hls/live/2004134/ndtvindia/master_1.m3u8", HINDI},
            {"News18 India", "https://n18syndication.akamaized.net/bpk-tv/News18_India_NW18_MOB/output01/master.m3u8", HINDI},
            {"TV9 Bharatvarsh", "https://amg01106-amg01106c2-amgplt0747.playout.now3.amagi.tv/amg01106c2/hls.m3u8", HINDI},
            {"Times Now Navbharat", "https://d3qs3d2rkhfqrt.cloudfront.net/out/v1/a5ee7c4e7a2a4b15a22a3bcf523b9776/index.m3u8", HINDI},
            {"News 24 (India)", "https://stream.ottlive.co.in/news24/index.m3u8", HINDI},
            {"Rozana Spokesman", "https://live1.ottlive.co.in/spokesman/spokesman/index.m3u8", NEWS},
            {"Daily Post TV", "https://vglivessai.akamaized.net/sg/v1/master/611d79b11b77e2f571934fd80ca1413453772ac7/103b8dd3-a888-4d1d-89a5-8a4bc25e48c1/index.m3u8", NEWS},
            {"Global Punjab", "https://server.livelegitpro.in/globalpunjab/globalpunjab/index.m3u8", NEWS},
            {"News State Punjab Haryana Himachal", "https://jmp2.uk/stvp-IN300083R1", NEWS},
            {"GTC News", "https://gtc.ottlive.co.in/gtcnews/index.m3u8", NEWS},
            {"D5 Channel Punjabi", "https://d5.tv360.ca:3453/live/cd5live.m3u8", NEWS},
            {"Chardikla Gurbaani TV", "https://chardikalatimestv.gigabitcdn.net/in-chardikala/chardikala-gurbani-tv/playlist.m3u8", GURBANI},
            {"Amrit Gurbani", "https://samitaorigin.tangotv.in/AMRITGURBANI/SAMITAORIGIN/index.m3u8", GURBANI},
            {"PTC Simran", "https://d3qs3d2rkhfqrt.cloudfront.net/out/v1/3bc92ffb55814535801f929a1ac96c57/index.m3u8", GURBANI},
    };

    /** Channel names in Punjabi, for the ones the app knows (checked in this order). */
    private static final String[][] PUNJABI = {
            {"ptc news", "ਪੀਟੀਸੀ ਨਿਊਜ਼"}, {"ptc simran", "ਪੀਟੀਸੀ ਸਿਮਰਨ"},
            {"abp sanjha", "ਏਬੀਪੀ ਸਾਂਝਾ"}, {"news18 punjab", "ਨਿਊਜ਼18 ਪੰਜਾਬ ਹਰਿਆਣਾ ਹਿਮਾਚਲ"},
            {"zee punjab", "ਜ਼ੀ ਪੰਜਾਬ ਹਰਿਆਣਾ ਹਿਮਾਚਲ"}, {"india news punjab", "ਇੰਡੀਆ ਨਿਊਜ਼ ਪੰਜਾਬ ਹਿਮਾਚਲ"},
            {"spokesman", "ਰੋਜ਼ਾਨਾ ਸਪੋਕਸਮੈਨ"}, {"daily post", "ਡੇਲੀ ਪੋਸਟ ਪੰਜਾਬੀ"},
            {"global punjab", "ਗਲੋਬਲ ਪੰਜਾਬ"}, {"news state", "ਨਿਊਜ਼ ਸਟੇਟ ਪੰਜਾਬ ਹਰਿਆਣਾ ਹਿਮਾਚਲ"},
            {"gtc news", "ਜੀਟੀਸੀ ਨਿਊਜ਼"}, {"d5 channel", "ਡੀ5 ਚੈਨਲ ਪੰਜਾਬੀ"}, {"world punjabi", "ਵਰਲਡ ਪੰਜਾਬੀ ਟੀਵੀ"},
            {"chardikla gurbaani", "ਚੜ੍ਹਦੀ ਕਲਾ ਗੁਰਬਾਣੀ ਟੀਵੀ"}, {"chardikla time", "ਚੜ੍ਹਦੀ ਕਲਾ ਟਾਈਮ ਟੀਵੀ"},
            {"amrit gurbani", "ਅੰਮ੍ਰਿਤ ਗੁਰਬਾਣੀ"},
    };

    static String punjabi(String name) {
        String n = name.toLowerCase(Locale.ROOT);
        for (String[] p : PUNJABI) if (n.contains(p[0])) return p[1];
        return null;
    }

    private static SharedPreferences prefs(Context c) { return c.getSharedPreferences("tv", Context.MODE_PRIVATE); }

    /** The list to show right now: the last tested one, or the built-in one. */
    static List<Ch> current(Context c) {
        List<Ch> out = new ArrayList<>();
        String s = prefs(c).getString("list", null);
        if (s != null) {
            try {
                JSONArray a = new JSONArray(s);
                for (int i = 0; i < a.length(); i++) {
                    JSONObject o = a.getJSONObject(i);
                    out.add(new Ch(o.getString("n"), o.getString("u"), o.getString("g")));
                }
            } catch (Exception ignored) { out.clear(); }
        }
        if (out.isEmpty()) for (String[] b : BUILT_IN) out.add(new Ch(b[0], b[1], b[2]));
        return out;
    }

    /** True when the list has not been tested for 15 minutes. */
    static boolean due(Context c) { return System.currentTimeMillis() - prefs(c).getLong("at", 0) > EVERY; }

    /** Finds and tests the channels (takes some seconds: call off the main thread). Returns true if the list changed. */
    static boolean refresh(Context c) {
        LinkedHashMap<String, Ch> cands = new LinkedHashMap<>();
        for (String[] b : BUILT_IN) cands.put(b[1], new Ch(b[0], b[1], b[2]));
        for (String src : SOURCES) {
            try {
                for (Ch ch : parse(text(src, 30000))) if (!cands.containsKey(ch.url)) cands.put(ch.url, ch);
            } catch (Exception ignored) { /* offline or site down: the built-in list is still tested */ }
        }
        List<Ch> list = new ArrayList<>(cands.values());
        ExecutorService pool = Executors.newFixedThreadPool(12);
        List<Future<Boolean>> res = new ArrayList<>();
        for (final Ch ch : list) res.add(pool.submit(new Callable<Boolean>() {
            @Override public Boolean call() { return alive(ch.url); }
        }));
        List<Ch> good = new ArrayList<>();
        java.util.Set<String> names = new java.util.HashSet<>();
        int answered = 0;
        for (String grp : new String[]{NEWS, HINDI, GURBANI}) {
            for (int i = 0; i < list.size(); i++) {
                Ch ch = list.get(i);
                if (!ch.group.equals(grp)) continue;
                boolean ok = false;
                try { ok = res.get(i).get(25, TimeUnit.SECONDS); answered++; } catch (Exception ignored) { /* counts as down */ }
                String key = ch.name.toLowerCase(Locale.ROOT).replaceAll("\\W", "");
                if (ok && names.add(key)) good.add(ch);
            }
        }
        pool.shutdownNow();
        if (good.isEmpty()) return false; // no internet: keep what we have, ask again next time
        try {
            JSONArray a = new JSONArray();
            for (Ch ch : good) a.put(new JSONObject().put("n", ch.name).put("u", ch.url).put("g", ch.group));
            String old = prefs(c).getString("list", "");
            prefs(c).edit().putString("list", a.toString()).putLong("at", System.currentTimeMillis()).apply();
            return !a.toString().equals(old);
        } catch (Exception e) { return false; }
    }

    private static List<Ch> parse(String m3u) {
        List<Ch> out = new ArrayList<>();
        String[] lines = m3u.split("\\r?\\n");
        for (int i = 0; i < lines.length; i++) {
            String l = lines[i];
            if (!l.startsWith("#EXTINF")) continue;
            Matcher g = GROUP.matcher(l);
            String group = g.find() ? g.group(1) : "";
            String raw = ATTR.matcher(l).replaceAll("");
            int comma = raw.indexOf(',');
            String name = JUNK.matcher(comma >= 0 ? raw.substring(comma + 1) : raw).replaceAll("").trim();
            if (l.contains("Geo-blocked") || l.contains("Not 24/7")) continue;
            int j = i + 1;
            while (j < lines.length && lines[j].startsWith("#")) j++;
            if (j >= lines.length || !lines[j].startsWith("http")) continue;
            if (name.isEmpty() || SKIP.matcher(name).find()) continue;
            if (HINDI_NAME.matcher(name).find() && group.equals("News")) { out.add(new Ch(name, lines[j].trim(), HINDI)); continue; }
            if (!WANT.matcher(name).find()) continue;
            boolean gurbani = GURBANI_NAME.matcher(name).find();
            if (!gurbani && !(group.equals("News") || group.equals("Culture"))) continue;
            out.add(new Ch(name, lines[j].trim(), gurbani ? GURBANI : NEWS));
        }
        return out;
    }

    private static String text(String u, int ms) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(u).openConnection();
        c.setConnectTimeout(ms); c.setReadTimeout(ms); c.setRequestProperty("User-Agent", UA);
        try (InputStream in = c.getInputStream()) {
            java.io.ByteArrayOutputStream b = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[16384]; int n;
            while ((n = in.read(buf)) > 0) b.write(buf, 0, n);
            return b.toString("UTF-8");
        } finally { c.disconnect(); }
    }

    /** A working stream starts its playlist with #EXTM3U. */
    private static boolean alive(String u) {
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(u).openConnection();
            c.setConnectTimeout(8000); c.setReadTimeout(8000); c.setRequestProperty("User-Agent", UA);
            try (InputStream in = c.getInputStream()) {
                byte[] b = new byte[7]; int got = 0, n;
                while (got < 7 && (n = in.read(b, got, 7 - got)) > 0) got += n;
                return got == 7 && new String(b, "US-ASCII").equals("#EXTM3U");
            }
        } catch (Exception e) { return false; }
        finally { if (c != null) c.disconnect(); }
    }
}
