package com.arpanjot.punjabinews;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Key points of a story for the front of its card, worked out on the phone (no internet service needed).
 * - If the story is a list (symptoms, steps, tips…), returns the list items.
 * - Otherwise returns the 3 most important sentences, in story order.
 * It only picks text from the story; it never makes anything up.
 */
final class Summarizer {
    private Summarizer() {}

    private static final int MAX_LIST = 7;
    private static final int MAX_SENTENCES = 3;

    private static final Pattern MARKER = Pattern.compile("^\\s*(?:\\(?\\d{1,2}[.)।:]|[•●▪◦*✓✔➤►-])\\s*");
    // Punjabi sentences end in "।"; a "." only ends one after an English word (not "ਪ੍ਰੋ." or "2.5")
    private static final Pattern SENTENCE_END = Pattern.compile("(?<=[।?!])\\s+|(?<=[a-z]{3}\\.)\\s+");
    /** "ਰਾਂਚੀ: " or "ਅੰਮ੍ਰਿਤਸਰ, 5 ਨਵੰਬਰ, 2026: " at the start of a story. */
    private static final Pattern DATELINE = Pattern.compile("^[^\\s:।]+(?:,?\\s[^\\s:।]+){0,4}\\s*:\\s+");
    private static final Pattern DESK = Pattern.compile("^[^।]{0,40}(?:ਡੈਸਕ|ਬਿਊਰੋ|ਬਿਓਰੋ)\\)?\\s*[-–:]+\\s*");
    /** A place name of one or two words followed by " - " at the very start. */
    private static final Pattern PLACE_DASH = Pattern.compile("^[^\\s।:,\\-–]+(?:\\s[^\\s।:,\\-–]+)?\\s*(?:\\([^)]{1,30}\\))?\\s+[-–]\\s+");
    private static final Pattern WEAK_START = Pattern.compile("^(ਉਸ|ਉਸਨੇ|ਉਸ ਨੇ|ਉਹ|ਉਨ੍ਹਾਂ|ਉਨ੍ਹਾ|ਇਹ ਵੀ|ਇਸ ਤੋਂ ਇਲਾਵਾ|ਪਰ|ਹਾਲਾਂਕਿ|ਉੱਥੇ ਹੀ)\\s");
    private static final Pattern QUOTE = Pattern.compile("[“”\"]|''");
    private static final Pattern WORD_SPLIT = Pattern.compile("[\\s\\p{Punct}'’‘“”।…]+");
    private static final Pattern DIGIT = Pattern.compile("\\d");

    private static final Set<String> STOP = new HashSet<>(Arrays.asList(
            "ਦੇ", "ਦਾ", "ਦੀ", "ਦੀਆਂ", "ਨੇ", "ਨੂੰ", "ਤੇ", "ਅਤੇ", "ਹੈ", "ਹਨ", "ਸੀ", "ਸਨ", "ਵਿੱਚ", "ਵਿਚ", "ਤੋਂ", "ਲਈ", "ਇਸ",
            "ਉਸ", "ਕਿ", "ਜੋ", "ਨਾਲ", "ਵੀ", "ਕੇ", "ਕਰ", "ਗਿਆ", "ਗਈ", "ਗਏ", "ਚ", "ਇੱਕ", "ਇਕ", "ਕੀ", "ਇਹ", "ਉਹ", "ਤਾਂ", "ਜਾਂ",
            "ਹੋ", "ਹੋਈ", "ਹੋਇਆ", "ਰਹੀ", "ਰਿਹਾ", "ਰਹੇ", "ਕਰਨ", "ਕੀਤਾ", "ਕੀਤੀ", "ਵਾਲੇ", "ਵਾਲਾ", "ਵਾਲੀ", "ਹੁਣ", "ਪਰ", "ਬਾਅਦ",
            "ਤੱਕ", "ਤਕ", "ਜਾਣੋ", "ਦਿੱਤਾ", "ਦਿੱਤੀ", "ਕਿਹਾ", "the", "and", "of", "to", "in"));

    static List<String> keyPoints(String title, List<String> paras) { return keyPoints(title, paras, MAX_SENTENCES); }

    // ---------------------------------------------------------------- English stories (English mode)

    private static final Set<String> EN_STOP = new HashSet<>(java.util.Arrays.asList(("a an the of to in on for and or but is are was "
            + "were be been has have had it its this that with as at by from will would said says he she they his her their "
            + "not no who what when where which also more than after before over into about up out new").split(" ")));

    /**
     * The key sentences of an English story: early sentences that share the headline's words, carry numbers,
     * and are of a readable length; up to {@code max}, in the story's order, no two saying the same thing.
     */
    static List<String> keyPointsEn(String title, List<String> paras, int max) {
        List<String> out = new ArrayList<>();
        if (paras == null) return out;
        Set<String> tw = enWords(title);
        List<String> sents = new ArrayList<>();
        for (String p : paras)
            for (String s : p.split("(?<=[.?!])\\s+(?=[A-Z0-9\"'‘“])")) sents.add(s.trim());
        List<double[]> scored = new ArrayList<>();
        for (int i = 0; i < sents.size() && i < 60; i++) {
            String s = sents.get(i);
            int wc = s.split("\\s+").length;
            if (wc < 7 || wc > 45) continue;
            if (s.toLowerCase(Locale.ROOT).startsWith("also read") || s.contains("Subscribe") || s.contains("©")) continue;
            double sc = i == 0 ? 3 : i == 1 ? 2 : i < 6 ? 1 : 0;
            Set<String> w = enWords(s);
            int common = 0;
            for (String x : w) if (tw.contains(x)) common++;
            sc += Math.min(4, common) * 0.9;
            if (s.matches(".*\\d.*")) sc += 0.6;
            if (s.startsWith("\"") || s.startsWith("“")) sc -= 1.2;
            if (wc > 32) sc -= 0.8;
            scored.add(new double[]{i, sc});
        }
        scored.sort((a, b) -> Double.compare(b[1], a[1]));
        List<Integer> chosen = new ArrayList<>();
        for (double[] d : scored) {
            if (chosen.size() >= max) break;
            Set<String> w = enWords(sents.get((int) d[0]));
            boolean same = false;
            for (int c : chosen) if (overlap(enWords(sents.get(c)), w) > 0.55) same = true;
            if (overlap(tw, w) > 0.8) same = true; // just repeats the headline
            if (!same) chosen.add((int) d[0]);
        }
        Collections.sort(chosen);
        for (int c : chosen) out.add(sents.get(c));
        return out;
    }

    private static Set<String> enWords(String s) {
        Set<String> w = new HashSet<>();
        for (String t : s.toLowerCase(Locale.ROOT).split("[^a-z0-9]+")) if (t.length() > 2 && !EN_STOP.contains(t)) w.add(t);
        return w;
    }

    /** The same, with up to {@code max} sentences (the detailed ਖ਼ਬਰਨਾਮਾ goes deeper into each story). */
    static List<String> keyPoints(String title, List<String> paras, int max) {
        List<String> clean = new ArrayList<>();
        for (int i = 0; i < paras.size(); i++) {
            String p = paras.get(i).trim();
            if (i == 0) {
                p = dropEnglishLead(p);
                p = DESK.matcher(p).replaceFirst(""); // "ਨੈਸ਼ਨਲ ਡੈਸਕ- …", "ਜਲੰਧਰ (ਵੈੱਬ ਡੈਸਕ) : …"
                p = PLACE_DASH.matcher(p).replaceFirst(""); // "ਨਵੀਂ ਦਿੱਲੀ - …"
                Matcher d = DATELINE.matcher(p);
                if (d.find() && d.end() < p.length() - 20) {
                    String head = d.group();
                    // a place name ("ਰਾਂਚੀ:") or place + date; not "ਮੁੱਖ ਮੰਤਰੀ ਨੇ ਕਿਹਾ:"
                    if (!head.trim().contains(" ") || head.contains(",") || DIGIT.matcher(head).find()) p = p.substring(d.end());
                }
            }
            if (p.isEmpty() || p.equals(title) || isJunk(p) || !NewsRepository.hasGurmukhi(p)) continue;
            clean.add(p);
        }
        List<String> list = listItems(clean, LISTY_TITLE.matcher(title).find());
        if (list.size() >= 3) {
            // "ਇਨ੍ਹਾਂ 5 ਸੰਕੇਤਾਂ…" → keep only 5 items
            Matcher num = Pattern.compile("(?<!\\d)([2-9]|10)(?!\\d)").matcher(title);
            if (num.find()) {
                int n = Integer.parseInt(num.group(1));
                if (n >= 3 && list.size() > n) list = new ArrayList<>(list.subList(0, n));
            }
            return list;
        }
        return topSentences(title, clean, max);
    }

    private static boolean isJunk(String p) { return isFiller(p); }

    private static final String[] FILLER_START = {"end of", "ਇਹ ਵੀ ਪੜ੍ਹ", "ਇਹ ਵੀ ਦੇਖੋ", "ਇਹ ਵੀ ਵੇਖੋ", "also read", "read also",
            "read more", "tags", "published by", "edited by", "(ਬੀਬੀਸੀ ਪੰਜਾਬੀ ਨਾਲ", "ਬੀਬੀਸੀ ਲਈ ਕਲੈਕਟਿਵ", "ਤਸਵੀਰ ਸਰੋਤ",
            "ਫੋਟੋ:", "ਸੰਕੇਤਕ ਤਸਵੀਰ", "ਹੋਰ ਖ਼ਬਰਾਂ", "ਹੋਰ ਖਬਰਾਂ", "ਤਾਜ਼ਾ ਖ਼ਬਰਾਂ ਲਈ", "ਤਾਜ਼ਾ ਖਬਰਾਂ ਲਈ"};
    private static final String[] FILLER_ANY = {"ਡਿਸਕਲੇਮਰ", "disclaimer", "ਪੁਸ਼ਟੀ ਨਹੀਂ ਕਰਦਾ", "ਪੁਸ਼ਟੀ ਨਹੀਂ ਕਰਦੀ",
            "ਸਭ ਤੋਂ ਵੱਧ ਪੜ੍ਹਿਆ", "click here", "ਕਲਿੱਕ ਕਰੋ", "©", "appeared first on",
            "http://", "https://", "doi.org", "www."}; // references and links
    private static final Pattern SOCIAL_ASK = Pattern.compile("(ਜੁੜੋ|ਜੁੜਨ|follow|ਫਾਲੋ|subscribe|ਸਬਸਕ੍ਰਾਈਬ|ਡਾਊਨਲੋਡ ਕਰੋ|download)", Pattern.CASE_INSENSITIVE);
    private static final Pattern SOCIAL_SITE = Pattern.compile("(facebook|instagram|twitter|whatsapp|youtube|telegram|ਫੇਸਬੁੱਕ|ਯੂਟਿਊਬ|ਵਟਸਐਪ|ਟੈਲੀਗ੍ਰਾਮ|ਇੰਸਟਾਗ੍ਰਾਮ|ਐਪ|\\bapp\\b|ਚੈਨਲ)", Pattern.CASE_INSENSITIVE);

    /** Lines that are not part of the story: "also read" links, credits, social media asks, disclaimers. */
    static boolean isFiller(String p) {
        String l = p.trim().toLowerCase(Locale.ROOT);
        for (String s : FILLER_START) if (l.startsWith(s)) return true;
        for (String s : FILLER_ANY) if (l.contains(s)) return true;
        return l.length() < 300 && SOCIAL_ASK.matcher(l).find() && SOCIAL_SITE.matcher(l).find();
    }

    /** The story without filler lines. */
    static List<String> withoutFiller(List<String> paras) {
        List<String> out = new ArrayList<>();
        for (String p : paras) if (!isFiller(p)) out.add(p);
        return out;
    }

    /** "Early Warning Signs of Kidney Disease: ਕਿਡਨੀ…" → "ਕਿਡਨੀ…" */
    static String dropEnglishLead(String p) {
        int colon = p.indexOf(':');
        if (colon > 0 && colon < 70) {
            String head = p.substring(0, colon), tail = p.substring(colon + 1).trim();
            if (!NewsRepository.hasGurmukhi(head) && NewsRepository.hasGurmukhi(tail)) return tail;
        }
        return p;
    }

    // ---------------------------------------------------------------- lists

    /** Short heading lines ("ਸਵੇਰੇ ਚਿਹਰੇ ’ਤੇ ਸੋਜ") or numbered / bulleted points. */
    /** Headlines that promise a list: "5 ਸੰਕੇਤ", "ਇਹ ਲੱਛਣ", "ਤਰੀਕੇ", "ਫਾਇਦੇ" … */
    private static final Pattern LISTY_TITLE = Pattern.compile(
            "\\d|ਦੋ |ਤਿੰਨ|ਚਾਰ|ਪੰਜ |ਛੇ |ਸੱਤ|ਅੱਠ|ਨੌਂ|ਦਸ |ਲੱਛਣ|ਸੰਕੇਤ|ਤਰੀਕੇ|ਤਰੀਕਾ|ਟਿਪਸ|ਨੁਸਖ|ਫਾਇਦ|ਫ਼ਾਇਦ|ਨੁਕਸਾਨ|ਕਾਰਨ|ਗੱਲਾਂ|ਚੀਜ਼ਾਂ|ਚੀਜਾਂ|ਆਦਤ|ਨਿਯਮ|ਬਦਲਾਅ|ਕਦਮ");

    private static List<String> listItems(List<String> paras, boolean listyTitle) {
        List<String> headings = new ArrayList<>(), marked = new ArrayList<>();
        for (int i = 1; i < paras.size(); i++) { // the first paragraph is the intro, never a list item
            String p = paras.get(i);
            Matcher m = MARKER.matcher(p);
            if (m.find() && m.end() < p.length()) {
                String item = p.substring(m.end()).trim();
                int colon = item.indexOf(':');
                if (colon > 3 && colon < 70) item = item.substring(0, colon).trim(); // "ਸੋਜ: ਜੇ ਤੁਸੀਂ…" → "ਸੋਜ"
                else item = firstSentence(item);
                if (item.length() >= 3) marked.add(trimEnd(item));
                continue;
            }
            // section titles like "ਕਿਡਨੀ ਡਿਜ਼ੀਜ਼ ਕੀ ਹੈ?" are not list items
            if (isHeading(p) && !p.endsWith("?") && i + 1 < paras.size() && !isHeading(paras.get(i + 1))) headings.add(trimEnd(p));
        }
        List<String> pick = marked.size() >= 3 ? marked : listyTitle ? headings : new ArrayList<>();
        List<String> out = new ArrayList<>();
        for (String s : pick) if (!out.contains(s)) out.add(s);
        return out.size() > MAX_LIST ? out.subList(0, MAX_LIST) : out;
    }

    private static boolean isHeading(String p) {
        if (p.length() < 4 || p.length() > 80) return false;
        if (p.split("\\s+").length > 12) return false;
        char last = p.charAt(p.length() - 1);
        return last != '।' && last != '.' && last != ',' && last != '"' && last != '”';
    }

    private static String trimEnd(String s) {
        return s.replaceAll("[\\s:।.,–—-]+$", "").trim();
    }

    private static String firstSentence(String p) {
        String[] parts = SENTENCE_END.split(p, 2);
        return parts.length > 0 ? parts[0].trim() : p;
    }

    // ---------------------------------------------------------------- sentences

    private static final class Sent {
        final String text; final int order; final Set<String> words; double score;
        Sent(String text, int order) { this.text = text; this.order = order; this.words = words(text); }
    }

    private static List<String> topSentences(String title, List<String> paras, int max) {
        Set<String> titleWords = words(title);
        List<Sent> all = new ArrayList<>();
        int order = 0;
        for (int pi = 0; pi < paras.size(); pi++) {
            String p = paras.get(pi);
            if (isHeading(p)) continue;
            for (String s : SENTENCE_END.split(p)) {
                s = s.trim();
                int wc = s.split("\\s+").length;
                if (wc < 5 || wc > 34 || !NewsRepository.hasGurmukhi(s)) { order++; continue; }
                Sent st = new Sent(s, order);
                double score = 0;
                if (order == 0) score += 3; else if (order == 1) score += 2; else if (order < 5) score += 1;
                if (pi == 0) score += 1;
                int common = 0;
                for (String w : st.words) if (titleWords.contains(w)) common++;
                score += Math.min(4, common) * 0.9;
                if (DIGIT.matcher(s).find()) score += 0.8;
                if (QUOTE.matcher(s).find() || s.startsWith("'")) score -= 1.3; // quotes and half-quotes read badly alone
                if (WEAK_START.matcher(s).find()) score -= 0.7;               // "ਉਸਨੇ…" needs the sentence before it
                if (wc > 26) score -= 1.2; else if (wc > 20) score -= 0.5; // short points fit the card
                if (s.endsWith("?")) score -= 1;
                st.score = score;
                all.add(st);
                order++;
            }
        }
        List<Sent> ranked = new ArrayList<>(all);
        Collections.sort(ranked, (a, b) -> Double.compare(b.score, a.score));
        List<Sent> chosen = new ArrayList<>();
        for (Sent s : ranked) {
            if (chosen.size() >= max) break;
            boolean similar = false;
            for (Sent c : chosen) if (overlap(c.words, s.words) > 0.55) similar = true;
            if (overlap(titleWords, s.words) > 0.75) similar = true; // just repeats the headline
            if (!similar) chosen.add(s);
        }
        Collections.sort(chosen, (a, b) -> Integer.compare(a.order, b.order));
        List<String> out = new ArrayList<>();
        for (Sent s : chosen) out.add(s.text);
        return out;
    }

    private static Set<String> words(String s) {
        Set<String> w = new HashSet<>();
        for (String t : WORD_SPLIT.split(s.toLowerCase(Locale.ROOT))) if (t.length() >= 2 && !STOP.contains(t)) w.add(t);
        return w;
    }

    private static double overlap(Set<String> a, Set<String> b) {
        if (a.isEmpty() || b.isEmpty()) return 0;
        int common = 0;
        for (String s : a) if (b.contains(s)) common++;
        return (double) common / Math.min(a.size(), b.size());
    }
}
