package com.arpanjot.punjabinews;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** How headlines and summaries are turned into natural-sounding Punjabi speech for the read-aloud. */
final class Speech {
    private Speech() {}

    // ---------------------------------------------------------------- marks for the speaker

    /** A pause of the given length, put between texts to speak (the speaker turns it into silence). */
    static String pause(int ms) { return "⟦pause:" + ms + "⟧"; }

    /** The ਖ਼ਬਰਨਾਮਾ's signature tune. */
    static String tune() { return "⟦tune⟧"; }

    /** Marks a text to be read a touch slower (headlines). */
    static String slow(String text) { return "⟦slow⟧" + text; }

    // ---------------------------------------------------------------- saying English bits the Punjabi way

    /** Common English abbreviations and words in Punjabi headlines, said as Punjabi listeners know them. */
    private static final String[][] WORDS = {
            {"PM", "ਪ੍ਰਧਾਨ ਮੰਤਰੀ"}, {"CM", "ਮੁੱਖ ਮੰਤਰੀ"}, {"AAP", "ਆਮ ਆਦਮੀ ਪਾਰਟੀ"}, {"BJP", "ਭਾਜਪਾ"},
            {"SGPC", "ਸ਼੍ਰੋਮਣੀ ਕਮੇਟੀ"}, {"USA", "ਅਮਰੀਕਾ"}, {"US", "ਅਮਰੀਕਾ"}, {"UK", "ਬਰਤਾਨੀਆ"}, {"UN", "ਸੰਯੁਕਤ ਰਾਸ਼ਟਰ"},
            {"PAK", "ਪਾਕਿਸਤਾਨ"}, {"SC", "ਸੁਪਰੀਮ ਕੋਰਟ"}, {"HC", "ਹਾਈ ਕੋਰਟ"}, {"MLA", "ਵਿਧਾਇਕ"}, {"MLAs", "ਵਿਧਾਇਕ"},
            {"T20", "ਟੀ-ਟਵੰਟੀ"}, {"ODI", "ਇੱਕ ਰੋਜ਼ਾ"}, {"km", "ਕਿਲੋਮੀਟਰ"}, {"kg", "ਕਿਲੋ"}, {"Rs", "ਰੁਪਏ"}};
    /** Everyday English words that turn up in Punjabi headlines (matched in any letter case). */
    private static final String[][] ENGLISH = {
            {"gold", "ਸੋਨਾ"}, {"silver", "ਚਾਂਦੀ"}, {"weather", "ਮੌਸਮ"}, {"alert", "ਅਲਰਟ"}, {"breaking", "ਤਾਜ਼ਾ"},
            {"news", "ਖ਼ਬਰ"}, {"update", "ਅਪਡੇਟ"}, {"live", "ਲਾਈਵ"}, {"video", "ਵੀਡੀਓ"}, {"viral", "ਵਾਇਰਲ"},
            {"special", "ਖ਼ਾਸ"}, {"big", "ਵੱਡੀ"}, {"singh", "ਸਿੰਘ"}, {"kaur", "ਕੌਰ"}, {"punjab", "ਪੰਜਾਬ"},
            {"india", "ਭਾਰਤ"}, {"canada", "ਕੈਨੇਡਾ"}, {"diwali", "ਦੀਵਾਲੀ"}};
    /** Letters as they are said in Punjabi, for other abbreviations (ED → ਈ ਡੀ). */
    private static final String[] LETTERS = {"ਏ", "ਬੀ", "ਸੀ", "ਡੀ", "ਈ", "ਐੱਫ", "ਜੀ", "ਐੱਚ", "ਆਈ", "ਜੇ", "ਕੇ", "ਐੱਲ", "ਐੱਮ",
            "ਐੱਨ", "ਓ", "ਪੀ", "ਕਿਊ", "ਆਰ", "ਐੱਸ", "ਟੀ", "ਯੂ", "ਵੀ", "ਡਬਲਿਊ", "ਐਕਸ", "ਵਾਈ", "ਜ਼ੈੱਡ"};
    private static final Pattern ACRONYM = Pattern.compile("\\b[A-Z]{2,7}\\b");

    /**
     * Makes a text pleasant to hear: English abbreviations and common words said in Punjabi, "%" as ਫ਼ੀਸਦੀ,
     * "₹500" as "500 ਰੁਪਏ", 'ਚ as ਵਿੱਚ, and no stray marks (!, ?!, …, #, *, emojis) that make the voice stumble.
     */
    static String forSpeech(String t) {
        if (t == null) return "";
        String s = t;
        for (String[] w : WORDS) s = s.replaceAll("\\b" + Pattern.quote(w[0]) + "\\b", w[1]);
        for (String[] w : ENGLISH) s = s.replaceAll("(?i)\\b" + Pattern.quote(w[0]) + "\\b", w[1]);
        Matcher m = ACRONYM.matcher(s);
        StringBuffer sb = new StringBuffer();
        while (m.find()) {
            StringBuilder spelled = new StringBuilder();
            for (char ch : m.group().toCharArray()) spelled.append(spelled.length() > 0 ? " " : "").append(LETTERS[ch - 'A']);
            m.appendReplacement(sb, Matcher.quoteReplacement(spelled.toString()));
        }
        m.appendTail(sb);
        return contractions(sb.toString())
                .replaceAll("₹\\s*([0-9][0-9,.]*)", "$1 ਰੁਪਏ")
                .replaceAll("([0-9])\\s*%", "$1 ਫ਼ੀਸਦੀ")
                .replace("&", " ਅਤੇ ")
                .replaceAll("\\s*[!?]*!+[!?]*", "।")          // "!" "!!" "?!" → a calm full stop
                .replaceAll("…|\\.{2,}", ", ")
                .replaceAll("[#*_~^|<>\\[\\]{}\"“”‘’]", " ")
                .replaceAll("(?<![A-Za-z])'|'(?![A-Za-z])", " ")
                .replaceAll("[\\x{1F000}-\\x{1FFFF}\\x{2600}-\\x{27BF}]", " ")
                .replaceAll("\\s+", " ")
                .replaceAll("\\s+([,।?])", "$1")
                .replaceAll("।{2,}", "।")
                .trim();
    }

    /** ਪੰਜਾਬ 'ਚ → ਪੰਜਾਬ ਵਿੱਚ, ਉਸ 'ਤੇ → ਉਸ ਉੱਤੇ (written short forms, said in full). */
    static String contractions(String s) {
        return s.replaceAll("\\s*['’‘]ਚ(?![\\u0A00-\\u0A7F])", " ਵਿੱਚ")
                .replaceAll("\\s*['’‘]ਤੇ(?![\\u0A00-\\u0A7F])", " ਉੱਤੇ");
    }

    // ---------------------------------------------------------------- who said it

    /**
     * Headline as it should sound: no "|" separators, quote marks or trailing dots, and a statement written as
     * "<what was said> — <who>" is read as "<who> ਨੇ ਕਿਹਾ ਕਿ <what was said>", so listeners know who said it.
     */
    static String spokenTitle(String t) {
        String s = contractions(t).replaceAll("\\s*\\|\\s*(ਸਮਝਾਇਆ|Explained|ਵੀਡੀਓ|Video)\\s*$", "")
                .replace("|", ",").replaceAll("\\.{2,}|…", "").replaceAll("\\s+", " ").trim();
        Matcher m = SAID_BY.matcher(s);
        if (m.find()) {
            String what = m.group(1).trim(), who = m.group(2).trim();
            // a quoted ending is what was said, not who said it
            if (!who.matches("^['‘’\"“”].*") && looksLikeName(who))
                return unquote(who) + " ਨੇ ਕਿਹਾ ਕਿ " + unquote(what).replaceAll("[,;]+$", "");
        }
        return unquote(s);
    }

    private static String unquote(String s) {
        return s.replaceAll("['‘’\"“”]", "").replaceAll("\\s+", " ").trim();
    }

    /** "<statement>: <name>" or "<statement> – <name>" / "<statement>- <name>" at the end of a headline. */
    private static final Pattern SAID_BY =
            Pattern.compile("^(.{15,}?)(?::\\s+|\\s+[-–—]\\s+|\\s*[–—]\\s*|-\\s+)([^:–—\\-]{3,32})$");
    private static final Pattern NOT_A_NAME = Pattern.compile(
            "[0-9?!।]|ਜਾਣੋ|ਸਮਝ|ਵੀਡੀਓ|ਲਾਈਵ|ਅਪਡੇਟ|ਰਿਪੋਰਟ|ਖ਼ਬਰ|ਖਬਰ|ਪੂਰੀ|ਪੂਰਾ|ਦੇਖੋ|ਵੇਖੋ|ਤਸਵੀਰ|ਅੱਜ|ਭਲਕੇ|"
                    + "ਕੀਤਾ|ਕੀਤੀ|ਕੀਤੇ|ਹੋਇਆ|ਹੋਈ|ਦਿੱਤਾ|ਦਿੱਤੀ|ਲਿਆ|ਗਿਆ|ਗਈ|ਗਏ|ਰਹੇ|ਰਿਹਾ|ਰਹੀ|ਸਕਦ|ਕਰੇਗ|ਮਿਲ|ਹੈ|ਹਨ|ਸੀ|"
                    + "ਬੋਲੇ|ਬੋਲੀ|ਕਿਹਾ|ਆਖਿਆ|"
                    + "(^|\\s)(ਦਾ|ਦੀ|ਦੇ|ਨੂੰ|ਵਿੱਚ|ਵਿਚ|ਤੋਂ|ਨੇ|ਤੇ|ਉੱਤੇ|ਅਤੇ|ਲਈ|ਨਾਲ|ਚ|ਕਿ|ਜਾਂ|ਇਹ|ਉਹ|ਇੱਕ|ਮੈਂ|ਅਸੀਂ|ਤੁਸੀਂ|ਨਹੀਂ)(\\s|$)");
    /** An English name such as "RP Singh" or "Sukhbir Badal". */
    private static final Pattern LATIN_NAME = Pattern.compile("^[A-Z][A-Za-z.]*(\\s[A-Z][A-Za-z.]*){0,3}$");

    private static boolean looksLikeName(String who) {
        int words = who.split("\\s+").length;
        if (words < 1 || words > 4 || NOT_A_NAME.matcher(who).find()) return false;
        return NewsRepository.hasGurmukhi(who) || LATIN_NAME.matcher(who).matches();
    }
}
