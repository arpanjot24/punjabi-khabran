package com.arpanjot.punjabinews;

import android.app.ActivityManager;
import android.content.Context;
import android.os.Build;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;

/**
 * Google's Gemma 3n (E4B, 4-bit, published by Unsloth under the Gemma licence) running on the tablet itself,
 * used for one job only: short Punjabi summaries of Punjabi text. Tests showed it writes good Punjabi summaries
 * but mixes other languages into translations, so it never translates, and every summary goes through a
 * safety check (Gurmukhi, digits and punctuation only) before it is used.
 */
final class Gemma {
    private Gemma() {}

    static final String MODEL_URL =
            "https://huggingface.co/unsloth/gemma-3n-E4B-it-GGUF/resolve/main/gemma-3n-E4B-it-Q4_K_M.gguf";
    static final long MODEL_BYTES = 4_539_054_208L;

    private static boolean libLoaded, loaded;

    static {
        try { System.loadLibrary("gemma"); libLoaded = true; } catch (Throwable t) { libLoaded = false; }
    }

    private static native boolean nativeLoad(String path, int threads, int nCtx);
    private static native String nativeAsk(String prompt, int maxTokens);
    private static native void nativeCancel();
    private static native int nativeProgress();

    /** True while the model is being read into memory (the first step, 10–30 seconds). */
    static volatile boolean loading;

    /** How far the current answer is: 0–1000. */
    static int progress() { return libLoaded ? nativeProgress() : 0; }
    private static native void nativeFree();

    static File file(Context c) { return new File(new File(c.getFilesDir(), "models"), "gemma-3n-E4B-it-Q4_K_M.gguf"); }

    static boolean installed(Context c) { File f = file(c); return f.exists() && f.length() == MODEL_BYTES; }

    static boolean enabled(Context c) { return Ui.prefs(c).getBoolean("gemma", false) && installed(c); }

    /** Why this device cannot run Gemma, or null if it can (64-bit, the engine, fast int8 maths, 8 GB memory). */
    static String unsupported(Context c) {
        if (!libLoaded || Build.SUPPORTED_64_BIT_ABIS.length == 0) return "ਇਹ ਫ਼ੋਨ AI ਨਹੀਂ ਚਲਾ ਸਕਦਾ (64-bit ਨਹੀਂ)।";
        ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
        c.getSystemService(ActivityManager.class).getMemoryInfo(mi);
        if (mi.totalMem < 7_000_000_000L) return "AI ਲਈ ਘੱਟੋ-ਘੱਟ 8 GB ਮੈਮਰੀ ਚਾਹੀਦੀ ਹੈ (ਇਸ ਵਿੱਚ " + (mi.totalMem / 1_000_000_000L) + " GB ਹੈ)।";
        if (!cpuHas("asimddp")) return "ਇਸ ਫ਼ੋਨ ਦਾ ਪ੍ਰੋਸੈਸਰ AI ਲਈ ਪੁਰਾਣਾ ਹੈ।";
        long free = c.getFilesDir().getUsableSpace();
        if (!installed(c) && free < MODEL_BYTES + 1_000_000_000L) return "AI ਲਈ ਘੱਟੋ-ਘੱਟ 6 GB ਖਾਲੀ ਥਾਂ ਚਾਹੀਦੀ ਹੈ।";
        return null;
    }

    private static boolean cpuHas(String feature) {
        try (BufferedReader r = new BufferedReader(new FileReader("/proc/cpuinfo"))) {
            for (String l; (l = r.readLine()) != null; )
                if (l.startsWith("Features") && (" " + l + " ").contains(" " + feature + " ")) return true;
        } catch (Exception ignored) { }
        return false;
    }

    interface Progress { void at(int percent); }

    /** Downloads Gemma (4.5 GB), carrying on from where an interrupted download stopped. Background thread. */
    static void download(Context c, Progress p) throws Exception {
        File f = file(c), part = new File(f.getPath() + ".part");
        //noinspection ResultOfMethodCallIgnored
        f.getParentFile().mkdirs();
        long have = part.exists() ? part.length() : 0;
        String url = MODEL_URL;
        HttpURLConnection con = null;
        for (int hop = 0; hop < 8; hop++) {
            con = (HttpURLConnection) new URL(url).openConnection();
            con.setInstanceFollowRedirects(false);
            con.setConnectTimeout(20000);
            con.setReadTimeout(60000);
            con.setRequestProperty("User-Agent", "PunjabiKhabran-app");
            if (have > 0) con.setRequestProperty("Range", "bytes=" + have + "-");
            int code = con.getResponseCode();
            if (code / 100 == 3) {
                String loc = con.getHeaderField("Location");
                url = loc.startsWith("http") ? loc : new URL(new URL(url), loc).toString();
                con.disconnect();
                continue;
            }
            if (code == 200) have = 0; // the server sent the whole file: start over
            else if (code != 206) throw new Exception("HTTP " + code);
            break;
        }
        int last = -1;
        try (InputStream in = con.getInputStream(); OutputStream out = new FileOutputStream(part, have > 0)) {
            byte[] buf = new byte[256 * 1024];
            long got = have;
            for (int n; (n = in.read(buf)) > 0; ) {
                out.write(buf, 0, n);
                got += n;
                int pc = (int) (got * 100 / MODEL_BYTES);
                if (pc != last) { last = pc; p.at(pc); }
            }
        } finally {
            con.disconnect();
        }
        if (part.length() != MODEL_BYTES) throw new Exception("ਡਾਊਨਲੋਡ ਅਧੂਰਾ ਰਹਿ ਗਿਆ (" + part.length() / 1_000_000 + " MB)");
        //noinspection ResultOfMethodCallIgnored
        part.renameTo(f);
    }

    /** Loads the model into memory (takes a while); false if it cannot. */
    static synchronized boolean load(Context c) {
        if (loaded) return true;
        if (!libLoaded || !installed(c)) return false;
        int threads = Math.max(2, Math.min(6, Runtime.getRuntime().availableProcessors() - 2));
        loading = true;
        try { loaded = nativeLoad(file(c).getPath(), threads, 4096); } finally { loading = false; }
        return loaded;
    }

    /** Frees the memory (when the summaries are done). */
    static synchronized void unload() {
        if (!loaded) return;
        nativeFree();
        loaded = false;
    }

    static void cancel() { if (libLoaded) nativeCancel(); }

    /**
     * Up to three short Punjabi points summing up a Punjabi story, or null if the model is not ready or its answer
     * fails the safety check (another language or script mixed in, or not three clean points).
     */
    /** The story's 4 main topics as single Punjabi words (ਕਿਸਾਨ, ਪਾਣੀ, …), or null. */
    static List<String> topics(Context c, String title, String summary) {
        if (!load(c)) return null;
        String prompt = "Here is a Punjabi news headline. List its 4 main topics (people, places, subjects) as single "
                + "Punjabi words in Gurmukhi script that would appear in other news about the same thing, "
                + "one per line, nothing else.\n\nHeadline: " + title
                + (summary.isEmpty() ? "" : "\n" + (summary.length() > 400 ? summary.substring(0, 400) : summary));
        String ans;
        synchronized (Gemma.class) { ans = nativeAsk(prompt, 60); }
        if (ans == null) return null;
        List<String> out = new ArrayList<>();
        for (String line : ans.split("[\n,]")) {
            String l = line.replaceAll("^[\\s*•\\-–·0-9.)]+", "").replace("**", "").trim();
            if (l.isEmpty() || l.contains(" ") || l.codePointCount(0, l.length()) < 2 || !clean(l)) continue;
            out.add(l);
            if (out.size() == 4) break;
        }
        return out.isEmpty() ? null : out;
    }

    static List<String> summarize(Context c, String title, String body) {
        if (!load(c)) return null;
        String text = body.length() > 3000 ? body.substring(0, 3000) : body;
        String prompt = "Here is a news story in Punjabi. Write a summary in simple Punjabi (Gurmukhi script) for an older "
                + "reader: 3 short bullet points with the most important facts (who, what, where, numbers). "
                + "Do not add anything that is not in the story. Reply with the 3 points only.\n\n"
                + "Headline: " + title + "\n\n" + text;
        String ans;
        synchronized (Gemma.class) { ans = nativeAsk(prompt, 320); }
        if (ans == null || ans.trim().isEmpty()) return null;
        List<String> pts = new ArrayList<>();
        for (String line : ans.split("\n")) {
            String l = line.replaceAll("^[\\s*•\\-–·0-9.)]+", "").replace("**", "").trim();
            if (l.length() < 15) continue;
            if (!clean(l)) return null; // one bad point and the whole answer is thrown away
            pts.add(l);
        }
        return pts.size() >= 2 ? pts.subList(0, Math.min(3, pts.size())) : null;
    }

    /** Only Gurmukhi, ASCII digits/punctuation, a few common marks — and mostly Gurmukhi letters. */
    static boolean clean(String s) {
        int gur = 0, letters = 0;
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch >= '਀' && ch <= '੿') { gur++; letters++; continue; }
            if (ch < 128) { if (Character.isLetter(ch)) letters++; continue; }
            if ("।॥‘’“”–—…₹%·".indexOf(ch) >= 0) continue;
            return false; // any other script: Devanagari, Chinese, Korean, Telugu, Vietnamese accents…
        }
        return letters > 0 && gur >= letters * 0.85;
    }
}
