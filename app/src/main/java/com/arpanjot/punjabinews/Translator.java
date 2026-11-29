package com.arpanjot.punjabinews;

import org.json.JSONArray;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * English → Punjabi using Google Translate's free web endpoint (no API key needed).
 * It is gentle with that service: one request at a time, big pieces, and if Google answers
 * "too many requests" it waits 15 minutes before trying again (Punjabi sources keep working meanwhile).
 */
final class Translator {
    private Translator() {}

    private static final String URL = "https://translate.googleapis.com/translate_a/single?client=gtx&sl=en&tl=pa&dt=t";
    private static final int CHUNK = 4000;
    private static final long COOL_DOWN_MS = 15 * 60_000L;
    private static final long GAP_MS = 250;

    private static volatile long blockedUntil;
    private static long lastCall;

    /** Google can be used now (it hasn't asked us to wait). */
    static boolean available() { return System.currentTimeMillis() >= blockedUntil; }

    /** Some translator can be used now for short texts (Google, or the backup). */
    static boolean anyAvailable() { return available() || System.currentTimeMillis() >= backupBlockedUntil; }

    static String toPunjabi(String text) throws IOException {
        if (text == null) return "";
        text = text.replaceAll("[\\u200B-\\u200D\\u2060\\uFEFF]", "").trim(); // invisible marks in The Hindu's feed
        if (text.isEmpty()) return "";
        StringBuilder out = new StringBuilder();
        int i = 0;
        while (i < text.length()) {
            int end = Math.min(text.length(), i + CHUNK);
            if (end < text.length()) { // cut at a sentence end if possible
                int dot = text.lastIndexOf(". ", end);
                if (dot > i + CHUNK / 3) end = dot + 1;
            }
            out.append(translateChunk(text.substring(i, end)));
            i = end;
        }
        return out.toString().trim();
    }

    /**
     * Translates several short texts (e.g. a headline and its summary) in a single request.
     * Falls back to one request each if the reply doesn't split cleanly.
     */
    static List<String> toPunjabi(List<String> texts) throws IOException {
        StringBuilder joined = new StringBuilder();
        for (String t : texts) {
            if (joined.length() > 0) joined.append("\n");
            joined.append(t == null ? "" : t.replace('\n', ' ').replaceAll("[\\u200B-\\u200D\\u2060\\uFEFF]", "").trim());
        }
        List<String> out = new ArrayList<>();
        if (!available()) { // the backup takes short pieces: one text per request
            for (String t : texts) out.add(t == null || t.trim().isEmpty() ? "" : toPunjabi(t));
            return out;
        }
        if (joined.length() <= CHUNK) {
            String[] parts = translateChunk(joined.toString()).split("\n");
            if (parts.length == texts.size()) {
                for (int k = 0; k < parts.length; k++)
                    out.add(texts.get(k) == null || texts.get(k).trim().isEmpty() ? "" : parts[k].trim());
                return out;
            }
        }
        for (String t : texts) out.add(toPunjabi(t));
        return out;
    }

    // ---------------------------------------------------------------- Punjabi → English (English mode)

    private static final String URL_EN = "https://translate.googleapis.com/translate_a/single?client=gtx&sl=pa&tl=en&dt=t";

    /** Several Punjabi texts in English, one request for all (one each if the reply doesn't split cleanly). */
    static List<String> toEnglish(List<String> texts) throws IOException {
        StringBuilder joined = new StringBuilder();
        for (String t : texts) {
            if (joined.length() > 0) joined.append("\n");
            joined.append(t == null ? "" : t.replace('\n', ' ').trim());
        }
        List<String> out = new ArrayList<>();
        if (joined.length() <= CHUNK) {
            String[] parts = englishChunk(joined.toString()).split("\n");
            if (parts.length == texts.size()) {
                for (int k = 0; k < parts.length; k++) out.add(texts.get(k) == null || texts.get(k).trim().isEmpty() ? "" : parts[k].trim());
                return out;
            }
        }
        for (String t : texts) out.add(t == null || t.trim().isEmpty() ? "" : englishChunk(t.length() > CHUNK ? t.substring(0, CHUNK) : t).trim());
        return out;
    }

    /** Google first; if it has asked us to wait (or fails), the backup service for short texts. */
    private static String englishChunk(String s) throws IOException {
        if (!available()) return myMemoryEnglish(s);
        try {
            return googleEnglish(s);
        } catch (IOException e) {
            if (s.length() <= MYMEMORY_MAX && System.currentTimeMillis() >= backupBlockedUntil) return myMemoryEnglish(s);
            throw e;
        }
    }

    private static String myMemoryEnglish(String s) throws IOException {
        if (s.length() <= MYMEMORY_MAX) return viaMyMemory(s, MYMEMORY_EN);
        // longer: sentence by sentence within the backup's limit
        StringBuilder out = new StringBuilder(), piece = new StringBuilder();
        for (String sent : s.split("(?<=[।?!.])\\s+")) {
            if (piece.length() + sent.length() + 1 > MYMEMORY_MAX && piece.length() > 0) {
                out.append(viaMyMemory(piece.toString(), MYMEMORY_EN)).append(' ');
                piece.setLength(0);
            }
            if (sent.length() > MYMEMORY_MAX) sent = sent.substring(0, MYMEMORY_MAX);
            piece.append(piece.length() > 0 ? " " : "").append(sent);
        }
        if (piece.length() > 0) out.append(viaMyMemory(piece.toString(), MYMEMORY_EN));
        return out.toString().trim();
    }

    private static synchronized String googleEnglish(String s) throws IOException {
        if (!available()) throw new IOException("translator asked us to wait");
        long wait = lastCall + GAP_MS - System.currentTimeMillis();
        if (wait > 0) try { Thread.sleep(wait); } catch (InterruptedException ignored) { }
        lastCall = System.currentTimeMillis();
        String json;
        try {
            json = Http.postForm(URL_EN, "q=" + URLEncoder.encode(s, StandardCharsets.UTF_8.name()), 400_000);
        } catch (IOException e) {
            if (String.valueOf(e.getMessage()).contains("429")) blockedUntil = System.currentTimeMillis() + COOL_DOWN_MS;
            throw e;
        }
        try {
            JSONArray segs = new JSONArray(json).getJSONArray(0);
            StringBuilder sb = new StringBuilder();
            for (int k = 0; k < segs.length(); k++) {
                JSONArray seg = segs.optJSONArray(k);
                if (seg != null && !seg.isNull(0)) sb.append(seg.optString(0));
            }
            return sb.toString();
        } catch (org.json.JSONException e) {
            throw new IOException(e);
        }
    }

    // ---------------------------------------------------------------- backup: MyMemory (a separate public service)

    private static final String MYMEMORY = "https://api.mymemory.translated.net/get?langpair=en%7Cpa&q=";
    private static final String MYMEMORY_EN = "https://api.mymemory.translated.net/get?langpair=pa%7Cen&q=";
    private static final int MYMEMORY_MAX = 480;            // its limit per request (characters)
    private static volatile long backupBlockedUntil;

    /** Short texts only (headlines and summaries); stops for 6 hours when its free daily allowance is used up. */
    private static String viaMyMemory(String s) throws IOException { return viaMyMemory(s, MYMEMORY); }

    private static String viaMyMemory(String s, String base) throws IOException {
        boolean toEnglish = base == MYMEMORY_EN;
        if (s.length() > MYMEMORY_MAX || System.currentTimeMillis() < backupBlockedUntil) throw new IOException("backup unavailable");
        String json;
        try {
            json = Http.text(base + URLEncoder.encode(s, StandardCharsets.UTF_8.name()), 100_000);
        } catch (IOException e) {
            if (String.valueOf(e.getMessage()).contains("429")) backupBlockedUntil = System.currentTimeMillis() + 6 * 3600_000L;
            throw e;
        }
        try {
            org.json.JSONObject o = new org.json.JSONObject(json);
            if (o.optBoolean("quotaFinished") || o.optInt("responseStatus") == 429) {
                backupBlockedUntil = System.currentTimeMillis() + 6 * 3600_000L;
                throw new IOException("backup allowance used up");
            }
            String r = o.getJSONObject("responseData").optString("translatedText");
            if (toEnglish ? NewsRepository.hasGurmukhi(r) : !NewsRepository.hasGurmukhi(r)) throw new IOException("not translated");
            return r;
        } catch (org.json.JSONException e) {
            throw new IOException(e);
        }
    }

    /** Google first; if it has asked us to wait, the backup service for short texts. */
    private static synchronized String translateChunk(String s) throws IOException {
        long wait0 = lastCall + GAP_MS - System.currentTimeMillis();
        if (!available()) {
            if (wait0 > 0) try { Thread.sleep(wait0); } catch (InterruptedException ignored) { }
            lastCall = System.currentTimeMillis();
            return viaMyMemory(s);
        }
        try {
            return viaGoogle(s);
        } catch (IOException e) {
            if (available()) throw e; // a one-off failure: don't spend the backup's allowance on it
            return viaMyMemory(s);    // Google just asked us to wait
        }
    }

    private static String viaGoogle(String s) throws IOException {
        long wait = lastCall + GAP_MS - System.currentTimeMillis();
        if (wait > 0) try { Thread.sleep(wait); } catch (InterruptedException ignored) { }
        lastCall = System.currentTimeMillis();
        String json;
        try {
            json = Http.postForm(URL, "q=" + URLEncoder.encode(s, StandardCharsets.UTF_8.name()), 400_000);
        } catch (IOException e) {
            if (String.valueOf(e.getMessage()).contains("429")) blockedUntil = System.currentTimeMillis() + COOL_DOWN_MS;
            throw e;
        }
        try {
            JSONArray segs = new JSONArray(json).getJSONArray(0);
            StringBuilder sb = new StringBuilder();
            for (int k = 0; k < segs.length(); k++) {
                JSONArray seg = segs.optJSONArray(k);
                if (seg != null && !seg.isNull(0)) sb.append(seg.optString(0));
            }
            String r = sb.toString();
            if (!NewsRepository.hasGurmukhi(r)) throw new IOException("not translated");
            return r;
        } catch (org.json.JSONException e) {
            throw new IOException(e);
        }
    }
}
