package com.arpanjot.punjabinews;

import android.content.Context;
import android.content.SharedPreferences;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The newest video of Punjab Television (Harjinder Randhawa's YouTube channel): its id and heading.
 * Taken from YouTube's public feed for the channel, or — when that feed is down — from the channel's videos page.
 * Looked up at most once an hour.
 */
final class PtvVideo {
    private PtvVideo() {}

    static final String CHANNEL = "UC1hj-wVKvD4qo3FIlViBA-g";
    private static final String FEED = "https://www.youtube.com/feeds/videos.xml?channel_id=" + CHANNEL;
    private static final String PAGE = "https://www.youtube.com/channel/" + CHANNEL + "/videos";
    // the videos page lists items newest first; this desktop browser name gets the plain (unescaped) page
    private static final String DESKTOP = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 "
            + "(KHTML, like Gecko) Chrome/130.0 Safari/537.36";
    private static final Pattern FEED_ENTRY = Pattern.compile(
            "<entry>.*?<yt:videoId>([\\w-]{11})</yt:videoId>.*?<title>(.*?)</title>.*?<published>(.*?)</published>", Pattern.DOTALL);
    private static final Pattern PAGE_ENTRY = Pattern.compile(
            "\"lockupViewModel\":\\{.*?\"contentId\":\"([\\w-]{11})\".*?\"title\":\\{\"content\":\"(.*?)\"", Pattern.DOTALL);

    private static SharedPreferences prefs(Context c) { return c.getSharedPreferences("ptv", Context.MODE_PRIVATE); }

    static String id(Context c) { return prefs(c).getString("id", null); }
    static String title(Context c) { return prefs(c).getString("title", null); }
    static boolean heard(Context c) { String id = id(c); return id != null && id.equals(prefs(c).getString("heard", null)); }
    static void markHeard(Context c) { prefs(c).edit().putString("heard", id(c)).apply(); }

    /** Looks for a newer video (background thread). Returns true when it changed. */
    static synchronized boolean check(Context c) {
        if (System.currentTimeMillis() - prefs(c).getLong("checked", 0) < 3600_000L && id(c) != null) return false;
        String id = null, title = null;
        try {
            Matcher m = FEED_ENTRY.matcher(get(FEED, 300_000));
            if (m.find()) { id = m.group(1); title = unescapeXml(m.group(2)); }
        } catch (Exception ignored) { } // the feed is sometimes down
        if (id == null) {
            try {
                Matcher m = PAGE_ENTRY.matcher(get(PAGE, 3_000_000));
                if (m.find()) { id = m.group(1); title = unescapeJson(m.group(2)); }
            } catch (Exception e) {
                Ui.log("PNVideo", "check failed: " + e);
            }
        }
        if (id == null) return false;
        boolean changed = !id.equals(id(c));
        prefs(c).edit().putString("id", id).putString("title", title.trim())
                .putLong("checked", System.currentTimeMillis()).apply();
        Ui.log("PNVideo", "latest " + id + " " + title);
        return changed;
    }

    private static String get(String url, int maxChars) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(20000);
        c.setRequestProperty("User-Agent", DESKTOP);
        c.setRequestProperty("Accept-Language", "pa-IN,pa;q=0.9,en;q=0.5");
        try (InputStream in = c.getInputStream(); Reader r = new InputStreamReader(in, StandardCharsets.UTF_8)) {
            StringBuilder sb = new StringBuilder(256 * 1024);
            char[] buf = new char[32 * 1024];
            for (int n; (n = r.read(buf)) > 0 && sb.length() < maxChars; ) sb.append(buf, 0, n);
            return sb.toString();
        } finally {
            c.disconnect();
        }
    }

    private static String unescapeXml(String s) {
        return s.replace("&quot;", "\"").replace("&#39;", "'").replace("&lt;", "<").replace("&gt;", ">").replace("&amp;", "&");
    }

    private static String unescapeJson(String s) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch == '\\' && i + 1 < s.length()) {
                char nx = s.charAt(++i);
                if (nx == 'u' && i + 4 < s.length()) {
                    try { sb.append((char) Integer.parseInt(s.substring(i + 1, i + 5), 16)); i += 4; } catch (Exception e) { sb.append(nx); }
                } else sb.append(nx == 'n' ? ' ' : nx);
            } else sb.append(ch);
        }
        return sb.toString();
    }
}
