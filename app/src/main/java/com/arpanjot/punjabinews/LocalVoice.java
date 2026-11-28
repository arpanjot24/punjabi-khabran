package com.arpanjot.punjabinews;

import android.content.Context;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.LongBuffer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import ai.onnxruntime.OnnxTensor;
import ai.onnxruntime.OrtEnvironment;
import ai.onnxruntime.OrtSession;

/**
 * The app's own Punjabi voice: Meta's MMS-TTS Punjabi model (CC BY-NC 4.0), converted to run on the phone.
 * No internet is needed once the model (about 114 MB) has been downloaded from the app's GitHub release.
 * Text goes in as Gurmukhi letters; numbers are first written out in Punjabi words and English abbreviations
 * are spelled the Punjabi way, because the model only knows Gurmukhi letters.
 */
final class LocalVoice {
    private LocalVoice() {}

    static final String MODEL_URL =
            "https://github.com/arpanjot24/punjabi-khabran/releases/download/voice-v1/mms_pan.onnx";
    static final long MODEL_BYTES = 114_210_712L;
    static final int SAMPLE_RATE = 16000;

    /** The model's letters, in the order of their numbers (from the model's own vocabulary). */
    private static final String LETTERS = "ਏਟੰੈਠ-l_ੜ਼ਇਪਣਥਨਸਯਫਝਊਧੁਿਜਔਦੋੌ6ੂਛ ੀਗਬ੍ਐਈਘਭਂਓੇਉਅਖਡਲਆਚਵਤਹਕਢਰਾਮੱ";
    private static final Map<Character, Long> IDS = new HashMap<>();
    static {
        for (int i = 0; i < LETTERS.length(); i++) IDS.put(LETTERS.charAt(i), (long) i);
    }

    private static OrtEnvironment env;
    private static OrtSession session;

    static File file(Context c) { return new File(new File(c.getFilesDir(), "models"), "mms_pan.onnx"); }

    static boolean installed(Context c) { File f = file(c); return f.exists() && f.length() == MODEL_BYTES; }

    interface Progress { void at(int percent); }

    /** Downloads the voice (background thread). Throws if it fails; a half-done file is removed. */
    static void download(Context c, Progress p) throws Exception {
        File f = file(c), tmp = new File(f.getPath() + ".part");
        //noinspection ResultOfMethodCallIgnored
        f.getParentFile().mkdirs();
        String url = MODEL_URL;
        HttpURLConnection con = null;
        for (int hop = 0; hop < 6; hop++) { // GitHub sends the file from another address
            con = (HttpURLConnection) new URL(url).openConnection();
            con.setInstanceFollowRedirects(false);
            con.setConnectTimeout(20000);
            con.setReadTimeout(30000);
            con.setRequestProperty("User-Agent", Http.UA);
            int code = con.getResponseCode();
            if (code / 100 == 3) { url = con.getHeaderField("Location"); con.disconnect(); continue; }
            if (code != 200) throw new Exception("HTTP " + code);
            break;
        }
        long total = con.getContentLengthLong() > 0 ? con.getContentLengthLong() : MODEL_BYTES, got = 0;
        int last = -1;
        try (InputStream in = con.getInputStream(); OutputStream out = new FileOutputStream(tmp)) {
            byte[] buf = new byte[64 * 1024];
            for (int n; (n = in.read(buf)) > 0; ) {
                out.write(buf, 0, n);
                got += n;
                int pc = (int) (got * 100 / total);
                if (pc != last) { last = pc; p.at(pc); }
            }
        } catch (Exception e) {
            //noinspection ResultOfMethodCallIgnored
            tmp.delete();
            throw e;
        } finally {
            con.disconnect();
        }
        if (tmp.length() != MODEL_BYTES) {
            //noinspection ResultOfMethodCallIgnored
            tmp.delete();
            throw new Exception("incomplete download");
        }
        //noinspection ResultOfMethodCallIgnored
        tmp.renameTo(f);
    }

    /** Loads the model (once; takes a few seconds). */
    static synchronized void load(Context c) throws Exception {
        if (session != null) return;
        env = OrtEnvironment.getEnvironment();
        OrtSession.SessionOptions o = new OrtSession.SessionOptions();
        o.setIntraOpNumThreads(Math.max(2, Math.min(4, Runtime.getRuntime().availableProcessors() / 2)));
        session = env.createSession(file(c).getPath(), o);
    }

    /** Speech for one short piece of text (16 kHz, 16-bit). Empty if there is nothing it can say. */
    static synchronized short[] synth(String text) throws Exception {
        List<Long> ids = new ArrayList<>();
        ids.add(0L); // the model expects a "blank" between letters
        for (char ch : text.toCharArray()) {
            Long id = IDS.get(ch);
            if (id == null) continue;
            if (ch == ' ' && ids.size() > 1 && ids.get(ids.size() - 2) == 31L) continue; // one space at a time
            ids.add(id);
            ids.add(0L);
        }
        if (ids.size() < 3) return new short[0];
        long[] arr = new long[ids.size()];
        for (int i = 0; i < arr.length; i++) arr[i] = ids.get(i);
        try (OnnxTensor in = OnnxTensor.createTensor(env, LongBuffer.wrap(arr), new long[]{1, arr.length});
             OrtSession.Result r = session.run(Collections.singletonMap("input_ids", in))) {
            float[] w = ((float[][]) r.get(0).getValue())[0];
            float peak = 1e-6f;
            for (float v : w) peak = Math.max(peak, Math.abs(v));
            float g = Math.min(1f, 0.92f / peak) * 32767f; // even loudness from sentence to sentence
            short[] pcm = new short[w.length];
            for (int i = 0; i < w.length; i++) pcm[i] = (short) Math.max(-32768, Math.min(32767, w[i] * g));
            return pcm;
        }
    }

    // ---------------------------------------------------------------- text the model can say

    /** One piece to say and the pause after it (longer after a full stop than after a comma). */
    static final class Piece {
        final String text;
        final int pauseMs;
        Piece(String text, int pauseMs) { this.text = text; this.pauseMs = pauseMs; }
    }

    /** Splits text at sentence ends and commas into pieces the model reads well, already in Gurmukhi letters only. */
    static List<Piece> pieces(String text) {
        List<Piece> out = new ArrayList<>();
        String t = gurmukhi(text);
        StringBuilder cur = new StringBuilder();
        for (int i = 0; i < t.length(); i++) {
            char ch = t.charAt(i);
            int pause = ch == '।' || ch == '.' || ch == '?' || ch == '!' ? 380 : ch == ',' || ch == ';' || ch == ':' ? 160 : -1;
            if (pause < 0) { cur.append(ch); continue; }
            add(out, cur.toString(), pause);
            cur.setLength(0);
        }
        add(out, cur.toString(), 250);
        return out;
    }

    private static void add(List<Piece> out, String s, int pause) {
        s = s.replaceAll("\\s+", " ").trim();
        if (s.isEmpty()) {
            if (!out.isEmpty()) { Piece l = out.remove(out.size() - 1); out.add(new Piece(l.text, Math.max(l.pauseMs, pause))); }
            return;
        }
        while (s.length() > 220) { // very long pieces: cut at a space
            int cut = s.lastIndexOf(' ', 200);
            if (cut < 60) cut = 200;
            out.add(new Piece(s.substring(0, cut), 120));
            s = s.substring(cut).trim();
        }
        out.add(new Piece(s, pause));
    }

    private static final String[] LATIN = {"ਏ", "ਬੀ", "ਸੀ", "ਡੀ", "ਈ", "ਐੱਫ", "ਜੀ", "ਐੱਚ", "ਆਈ", "ਜੇ", "ਕੇ", "ਐੱਲ", "ਐੱਮ",
            "ਐੱਨ", "ਓ", "ਪੀ", "ਕਿਊ", "ਆਰ", "ਐੱਸ", "ਟੀ", "ਯੂ", "ਵੀ", "ਡਬਲਯੂ", "ਐਕਸ", "ਵਾਈ", "ਜ਼ੈੱਡ"};

    /** Numbers in words, English abbreviations spelled out, other English left out, dotted letters split. */
    static String gurmukhi(String text) {
        String t = Speech.forSpeech(text);
        // Gurmukhi digits as ordinary ones
        StringBuilder d = new StringBuilder();
        for (char ch : t.toCharArray()) d.append(ch >= '੦' && ch <= '੯' ? (char) ('0' + (ch - '੦')) : ch);
        t = d.toString();
        // numbers: "15,000" → 15000; "2.5" → "ਦੋ ਦਸ਼ਮਲਵ ਪੰਜ"
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("\\d[\\d,]*(?:\\.\\d+)?").matcher(t);
        StringBuffer sb = new StringBuffer();
        while (m.find()) {
            String num = m.group().replace(",", "");
            String words;
            try {
                int dot = num.indexOf('.');
                words = dot < 0 ? Numbers.words(Long.parseLong(num))
                        : Numbers.words(Long.parseLong(num.substring(0, dot))) + " ਦਸ਼ਮਲਵ " + Numbers.digits(num.substring(dot + 1));
            } catch (Exception e) { words = Numbers.digits(num); }
            m.appendReplacement(sb, " " + words + " ");
        }
        m.appendTail(sb);
        t = sb.toString();
        // English: short capitals are abbreviations (spelled); other English words are left out
        m = java.util.regex.Pattern.compile("[A-Za-z]+").matcher(t);
        sb = new StringBuffer();
        while (m.find()) {
            String w = m.group();
            String rep = "";
            if (w.length() <= 5 && w.equals(w.toUpperCase())) {
                StringBuilder sp = new StringBuilder();
                for (char ch : w.toCharArray()) sp.append(LATIN[Character.toUpperCase(ch) - 'A']).append(' ');
                rep = sp.toString();
            }
            m.appendReplacement(sb, " " + rep + " ");
        }
        m.appendTail(sb);
        // letters with a dot (ਖ਼ ਸ਼ …) as letter + dot, as the model learned them; rare letters to near ones
        return Importance.fold(sb.toString()).replace('ਙ', 'ਨ').replace('ਞ', 'ਨ').replace("ੴ", "ਇੱਕ ਓਅੰਕਾਰ");
    }
}
