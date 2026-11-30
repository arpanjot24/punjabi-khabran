package com.arpanjot.punjabinews;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Picks the day's most important stories for ordinary people: things that change daily life
 * (government decisions, prices, weather alerts, school holidays, farming, health, banks, visas, elections, courts)
 * rank high, and so do stories many papers carry. One-off crime, accidents, films and viral items rank low.
 * Nothing is removed from the other tabs; this is only a short list to read first.
 */
final class Importance {
    private Importance() {}

    static final int TOP = 12;

    /** Matter to many people. Each different match adds 1.5 (up to 7.5). */
    private static final String[] WIDE = fold(new String[]{
            "ਸਰਕਾਰ", "ਕੈਬਨਿਟ", "ਮੰਤਰੀ ਮੰਡਲ", "ਮੁੱਖ ਮੰਤਰੀ", "ਪ੍ਰਧਾਨ ਮੰਤਰੀ", "ਐਲਾਨ", "ਫ਼ੈਸਲਾ", "ਫੈਸਲਾ", "ਨਿਯਮ", "ਕਾਨੂੰਨ",
            "ਯੋਜਨਾ", "ਸਕੀਮ", "ਬਜਟ", "ਟੈਕਸ", "GST", "ਮਹਿੰਗਾਈ", "ਕੀਮਤ", "ਰੇਟ", "ਸਸਤ", "ਮਹਿੰਗ", "ਪੈਟਰੋਲ", "ਡੀਜ਼ਲ",
            "ਸਿਲੰਡਰ", "ਬਿਜਲੀ", "ਪਾਣੀ", "ਮੌਸਮ", "ਮੀਂਹ", "ਧੁੰਦ", "ਠੰਢ", "ਠੰਡ", "ਗਰਮੀ", "ਅਲਰਟ", "ਚੇਤਾਵਨੀ", "ਛੁੱਟੀ",
            "ਸਕੂਲ", "ਕਾਲਜ", "ਪ੍ਰੀਖਿਆ", "ਨਤੀਜ", "ਭਰਤੀ", "ਨੌਕਰੀ", "ਤਨਖ਼ਾਹ", "ਤਨਖਾਹ", "ਪੈਨਸ਼ਨ", "ਮੁਲਾਜ਼ਮ", "ਕਿਸਾਨ",
            "ਫ਼ਸਲ", "ਫਸਲ", "MSP", "ਮੰਡੀ", "ਝੋਨ", "ਕਣਕ", "ਪਰਾਲੀ", "ਪ੍ਰਦੂਸ਼ਣ", "AQI", "ਸਿਹਤ", "ਹਸਪਤਾਲ", "ਬੀਮਾਰ",
            "ਬਿਮਾਰ", "ਡੇਂਗੂ", "ਵਾਇਰਸ", "ਟੀਕਾ", "ਦਵਾਈ", "ਬੈਂਕ", "RBI", "ਵਿਆਜ", "ਲੋਨ", "ਕਰਜ਼", "ਰਾਸ਼ਨ", "ਆਧਾਰ",
            "ਪਾਸਪੋਰਟ", "ਵੀਜ਼ਾ", "ਵੀਜ਼ੇ", "ਕੈਨੇਡਾ", "ਇਮੀਗ੍ਰੇਸ਼ਨ", "ਚੋਣ", "ਵੋਟ", "ਸੁਪਰੀਮ ਕੋਰਟ", "ਹਾਈ ਕੋਰਟ", "ਟੋਲ",
            "ਰੇਲ", "ਟ੍ਰੇਨ", "ਟਰੇਨ", "ਬੱਸ", "ਕਿਰਾਇਆ", "ਹੜ੍ਹ", "ਭੂਚਾਲ", "ਜੰਗ", "ਸਰਹੱਦ", "ਹੜਤਾਲ", "ਬੰਦ ਰਹ", "ਮੁਫ਼ਤ",
            "ਮੁਫ਼ਤ", "ਸਬਸਿਡੀ", "ਭੱਤਾ", "ਖਾਤੇ", "ਸੋਨਾ", "ਸੋਨੇ", "ਸੜਕ", "ਮਿਲਾਵਟ", "ਖ਼ੁਰਾਕ", "ਸੁਰੱਖਿਆ"});

    /** Usually matter only to the people involved. Each different match takes off 2 (up to 6). */
    private static final String[] NARROW = fold(new String[]{
            "ਹਾਦਸ", "ਟੱਕਰ", "ਕਤਲ", "ਗੋਲੀ", "ਲੁੱਟ", "ਚੋਰੀ", "ਗ੍ਰਿਫ਼ਤਾਰ", "ਗ੍ਰਿਫਤਾਰ", "ਹੈਰੋਇਨ", "ਤਸਕਰ", "ਬਰਾਮਦ",
            "ਅੱਗ ਲੱਗ", "ਖ਼ੁਦਕੁਸ਼ੀ", "ਖੁਦਕੁਸ਼ੀ", "ਗੈਂਗਸਟਰ", "ਬਦਮਾਸ਼", "ਲਾਸ਼", "ਵਿਆਹ", "ਫਿਲਮ", "ਫ਼ਿਲਮ", "ਅਦਾਕਾਰ",
            "ਗਾਇਕ", "ਬਾਲੀਵੁੱਡ", "ਵਾਇਰਲ", "ਵੀਡੀਓ", "ਰਾਸ਼ੀ", "ਝੜਪ", "ਝਗੜ", "ਕੁੱਟਮਾਰ", "ਪੋਸਟਮਾਰਟਮ",
            "ਅੰਤਿਮ ਅਰਦਾਸ", "ਸਸਕਾਰ", "ਮੁਲਜ਼ਮ", "ਪਟਾਕ", "ਰੇਡ", "ਛਾਪੇਮਾਰੀ", "ਗਾਂਜਾ", "ਡਰੋਨ"});

    /**
     * How established a source is. 2: long-standing papers and broadcasters with editorial standards
     * (BBC, Punjabi Tribune, The Hindu, Indian Express, Hindustan Times, DW, Al Jazeera, Mongabay, ScienceDaily).
     * 1: big TV/news networks (News18, Jagbani, PTC, TV9). 0: small web channels — shown in the app, never read in the bulletin.
     */
    static int credibility(String source) {
        String[] top = {"ਬੀਬੀਸੀ", "ਪੰਜਾਬੀ ਟ੍ਰਿਬਿਊਨ", "ਦ ਹਿੰਦੂ", "ਇੰਡੀਅਨ ਐਕਸਪ੍ਰੈੱਸ", "ਹਿੰਦੁਸਤਾਨ ਟਾਈਮਜ਼", "ਡੀਡਬਲਿਊ",
                "ਅਲ ਜਜ਼ੀਰਾ", "ਮੋਂਗਾਬੇ", "ਸਾਇੰਸ ਡੇਲੀ"};
        String[] mid = {"ਨਿਊਜ਼18", "ਜਗ ਬਾਣੀ", "ਪੀਟੀਸੀ", "ਟੀਵੀ9", "ਪੰਜਾਬ ਟੈਲੀਵਿਜ਼ਨ", "NDTV", "India Today", "Scroll", "Mint"};
        String[] topEn = {"Times of India", "Hindustan Times", "The Indian Express"};
        for (String t : topEn) if (source.startsWith(t)) return 2;
        for (String t : top) if (source.startsWith(t)) return 2;
        for (String m : mid) if (source.startsWith(m)) return 1;
        return 0;
    }

    private static final String[] HOPEFUL = fold(new String[]{"ਜਿੱਤ", "ਸਨਮਾਨ", "ਮਾਣ", "ਪਹਿਲੀ ਵਾਰ", "ਰਿਕਾਰਡ", "ਸਫ਼ਲ", "ਸਫਲ", "ਖੋਜ", "ਇਲਾਜ",
            "ਬਚਾਇਆ", "ਬਚਾਅ", "ਮਦਦ", "ਸੇਵਾ", "ਤਰੱਕੀ", "ਸੁਧਾਰ", "ਉਪਲਬਧੀ", "ਮੈਡਲ", "ਤਗਮਾ", "ਖ਼ੁਸ਼ਖ਼ਬਰੀ", "ਖੁਸ਼ਖਬਰੀ",
            "ਪ੍ਰਜਾਤੀ", "ਸੰਭਾਲ", "ਸਸਤ", "ਵਾਪਸੀ", "ਸਿਹਤਯਾਬ", "ਹਰਿਆਲੀ", "ਬੂਟੇ", "ਰੁੱਖ", "ਨਵੀਂ ਉਮੀਦ", "ਸਸਤੀ"});

    /** How much a story is good news (an achievement, a cure, a rescue, wildlife saved…). 0 if it isn't. */
    /**
     * How well a story suits the bulletin's closing "good news": hopeful, from a trusted source, and close to home
     * (Punjab or India count extra; foreign politics and foreign sport don't qualify). 0 = not suitable.
     */
    static int goodNews(NewsItem n) {
        int h = hopeful(n);
        if (h == 0 || credibility(n.source) < 1 || isOtherStateLocal(n)) return 0;
        String t = text(n);
        boolean home = PUNJAB.matcher(t).find() || t.contains(fold("ਭਾਰਤ"));
        boolean science = (n.cats & NewsRepository.CAT_VIGYAN) != 0;
        if (!home && !science) return 0; // foreign sport or politics
        if (isPolitics(n) || fold(n.title).contains("?")) return 0;
        int g = h + (PUNJAB.matcher(t).find() ? 2 : home ? 1 : 0);
        return g >= 3 ? g : 0;
    }

    static int hopeful(NewsItem n) {
        String text = text(n);
        for (String k : NARROW) if (text.contains(k)) return 0;
        if (isFreebie(n) || isJunk(n) || BAD_NEWS.matcher(text).find()) return 0;
        int h = 0;
        for (String k : HOPEFUL) if (text.contains(k)) h++;
        return h;
    }

    // ---------------------------------------------------------------- what Punjabi readers need

    /** Punjab itself: places, people, institutions. */
    private static final Pattern PUNJAB = compile(
            "ਪੰਜਾਬ|ਚੰਡੀਗੜ੍ਹ|ਸਿੱਖ|ਅੰਮ੍ਰਿਤਸਰ|ਲੁਧਿਆਣ|ਜਲੰਧਰ|ਪਟਿਆਲ|ਬਠਿੰਡ|ਮੋਹਾਲੀ|ਫ਼ਿਰੋਜ਼ਪੁਰ|ਫਿਰੋਜ਼ਪੁਰ|ਮੋਗ|ਸੰਗਰੂਰ|"
                    + "ਹੁਸ਼ਿਆਰਪੁਰ|ਗੁਰਦਾਸਪੁਰ|ਪਠਾਨਕੋਟ|ਕਪੂਰਥਲ|ਫ਼ਰੀਦਕੋਟ|ਫਰੀਦਕੋਟ|ਮੁਕਤਸਰ|ਬਰਨਾਲ|ਫ਼ਾਜ਼ਿਲਕ|ਫਾਜ਼ਿਲਕ|ਤਰਨ ਤਾਰਨ|"
                    + "ਰੋਪੜ|ਰੂਪਨਗਰ|ਨਵਾਂਸ਼ਹਿਰ|ਮਾਨਸਾ|ਫ਼ਤਹਿਗੜ੍ਹ|ਫਤਹਿਗੜ੍ਹ|ਖੰਨਾ|ਰਾਜਪੁਰਾ|ਮਾਲੇਰਕੋਟਲ|ਅਕਾਲੀ|SGPC|ਐੱਸਜੀਪੀਸੀ|"
                    + "ਸ਼੍ਰੋਮਣੀ ਕਮੇਟੀ|ਅਕਾਲ ਤਖ਼ਤ|ਅਕਾਲ ਤਖਤ|ਗੁਰਦੁਆਰ|ਦਰਬਾਰ ਸਾਹਿਬ|ਹਰਿਮੰਦਰ|ਭਗਵੰਤ ਮਾਨ|ਮਾਨ ਸਰਕਾਰ|ਪੰਜਾਬੀ");
    /** National matters that reach every state: the Union government, Parliament, courts, federal questions, security. */
    private static final Pattern CENTRAL = compile(
            "ਕੇਂਦਰ ਸਰਕਾਰ|ਕੇਂਦਰੀ|ਕੇਂਦਰ ਨੇ|ਸੰਸਦ|ਲੋਕ ਸਭਾ|ਰਾਜ ਸਭਾ|ਸੁਪਰੀਮ ਕੋਰਟ|ਪ੍ਰਧਾਨ ਮੰਤਰੀ|ਮੋਦੀ|ਰਾਸ਼ਟਰਪਤੀ|ਚੋਣ ਕਮਿਸ਼ਨ|"
                    + "ਆਰਬੀਆਈ|\\bRBI\\b|ਜੀਐੱਸਟੀ|ਜੀਐਸਟੀ|\\bGST\\b|ਸੰਘੀ|ਫ਼ੈਡਰਲ|ਫੈਡਰਲ|ਸੂਬਿਆਂ|ਰਾਜਾਂ ਦੇ|ਰਾਜਪਾਲ|ਕੇਂਦਰੀ ਗ੍ਰਹਿ|ਅਮਿਤ ਸ਼ਾਹ|"
                    + "ਕੇਂਦਰੀ ਵਿੱਤ|ਸੀਤਾਰਮਨ|ਬਜਟ|ਸੰਵਿਧਾਨ|ਦੇਸ਼ ਭਰ|ਪੂਰੇ ਦੇਸ਼|ਰਾਸ਼ਟਰੀ|ਭਾਰਤ ਸਰਕਾਰ|ਫ਼ੌਜ|ਫੌਜ|ਸਰਹੱਦ|ਪਾਕਿਸਤਾਨ|ਚੀਨ|"
                    + "ਐੱਨਆਈਏ|\\bNIA\\b|ਈਡੀ|\\bED\\b|ਸੀਬੀਆਈ|\\bCBI\\b|ਨੀਤੀ ਆਯੋਗ|ਸੈਂਸਰ|ਕਾਨੂੰਨ|ਬਿੱਲ ਪਾਸ|ਮਰਦਮਸ਼ੁਮਾਰੀ|ਜਨਗਣਨਾ");
    /** Other states and their big cities (local news from there is dropped from the bulletin). */
    private static final Pattern OTHER_STATE = compile(
            "ਹਰਿਆਣ|(?<!ਨਵੀਂ )ਦਿੱਲੀ|ਹਿਮਾਚਲ|HP-|ਰਾਜਸਥਾਨ|ਉੱਤਰ ਪ੍ਰਦੇਸ਼|ਯੂਪੀ(?![\u0A00-\u0A7F])|ਬਿਹਾਰ|ਮਹਾਰਾਸ਼ਟਰ|ਕਰਨਾਟਕ|ਤਾਮਿਲ|ਕੇਰਲ|ਬੰਗਾਲ|"
                    + "ਗੁਜਰਾਤ|ਮੱਧ ਪ੍ਰਦੇਸ਼|ਉੱਤਰਾਖੰਡ|ਝਾਰਖੰਡ|ਛੱਤੀਸਗੜ੍ਹ|ਤੇਲੰਗਾਨਾ|ਆਂਧਰਾ|ਓਡੀਸ਼ਾ|ਉੜੀਸਾ|ਅਸਾਮ|ਗੋਆ|ਮਨੀਪੁਰ|"
                    + "ਮੁੰਬਈ|ਬੈਂਗਲੁਰੂ|ਬੰਗਲੌਰ|ਚੇਨਈ|ਕੋਲਕਾਤਾ|ਹੈਦਰਾਬਾਦ|ਲਖਨਊ|ਪਟਨਾ|ਜੈਪੁਰ|ਭੋਪਾਲ|ਅਹਿਮਦਾਬਾਦ|ਪੁਣੇ|"
                    + "ਗੁਰੂਗ੍ਰਾਮ|ਨੋਇਡਾ|ਸ਼ਿਮਲਾ|ਦੇਹਰਾਦੂਨ|ਰਾਂਚੀ|ਕਾਨਪੁਰ|ਵਾਰਾਣਸੀ|ਕੋਚੀ|ਪ੍ਰਕਾਸ਼ਮ|ਵਿਸ਼ਾਖਾਪਟਨਮ");
    /** World news worth a Punjabi listener's time. */
    private static final Pattern WORLD_MATTERS = compile(
            // a real war/unrest/crisis angle, a neighbour, the diaspora or India — just naming a big country isn't enough
            "ਜੰਗ|ਹਮਲ|ਫ਼ੌਜ|ਫੌਜ|ਸੈਨਾ|ਕਬਜ਼ਾ|ਤਬਾਹ|ਮਾਰੇ ਗਏ|ਸ਼ਾਂਤੀ|ਪਾਬੰਦੀ|ਪੁਤਿਨ|ਰੂਸ|ਈਰਾਨ|ਇਜ਼ਰਾਈਲ|ਇਜ਼ਰਾਇਲ|ਟਰੰਪ|ਮਿਜ਼ਾਈਲ|ਬੰਬ|ਜੰਗਬੰਦੀ|ਗੋਲੀਬੰਦੀ|ਸ਼ਾਂਤੀ ਵਾਰਤਾ|ਪ੍ਰਦਰਸ਼ਨ|ਹਿੰਸਾ|ਦੰਗ|ਤਖ਼ਤਾ|ਤਖਤਾ|"
                    + "ਸ਼ਰਨਾਰਥੀ|ਪਰਮਾਣੂ|ਪ੍ਰਮਾਣੂ|ਅੱਤਵਾਦ|ਗਾਜ਼ਾ|ਯੂਕਰੇਨ|ਪਾਕਿਸਤਾਨ|ਅਫ਼ਗਾਨ|ਅਫਗਾਨ|ਬੰਗਲਾਦੇਸ਼|ਕੈਨੇਡਾ|"
                    + "ਵੀਜ਼ਾ|ਇਮੀਗ੍ਰੇਸ਼ਨ|ਪਰਵਾਸ|ਪ੍ਰਵਾਸ|ਸਿੱਖ|ਪੰਜਾਬੀ|ਗੁਰਦੁਆਰ|ਭਾਰਤ|ਸੰਯੁਕਤ ਰਾਸ਼ਟਰ|ਭੂਚਾਲ|ਹੜ੍ਹ|"
                    + "ਤੂਫ਼ਾਨ|ਤੂਫਾਨ|ਮਹਾਂਮਾਰੀ|ਟੈਰਿਫ਼|ਟੈਰਿਫ|ਧਮਾਕ|ਗੋਲੀਬਾਰੀ|ਲਾਹੌਰ");

    /**
     * Development news: the economy and markets, big projects (dams, highways, airports, power), defence and space,
     * and nature (forests, sanctuaries, wildlife, animal welfare, pollution, water).
     */
    private static final Pattern DEVELOPMENT = compile(
            "ਅਰਥਚਾਰ|ਅਰਥਵਿਵਸਥਾ|ਅਰਥ-ਵਿਵਸਥਾ|ਆਰਥਿਕ|ਜੀਡੀਪੀ|\\bGDP\\b|ਸ਼ੇਅਰ ਬਾਜ਼ਾਰ|ਸ਼ੇਅਰ ਬਜ਼ਾਰ|ਸੈਂਸੈਕਸ|ਨਿਫ਼ਟੀ|ਨਿਫਟੀ|"
                    + "ਨਿਵੇਸ਼|ਕਾਰੋਬਾਰ|ਵਪਾਰ|ਉਦਯੋਗ|ਸਨਅਤ|ਨਿਰਯਾਤ|ਬਰਾਮਦਾਂ|ਦਰਾਮਦ|ਆਯਾਤ|ਡਾਲਰ|ਮਹਿੰਗਾਈ|ਰੁਜ਼ਗਾਰ|ਟੈਰਿਫ|"
                    + "ਡੈਮ|ਧੁੱਸੀ ਬੰਨ੍ਹ|ਬੰਨ੍ਹ ਟੁੱਟ|ਹਾਈਵੇ|ਐਕਸਪ੍ਰੈੱਸਵੇ|ਐਕਸਪ੍ਰੈਸਵੇ|ਪ੍ਰੋਜੈਕਟ|ਪ੍ਰਾਜੈਕਟ|ਹਵਾਈ ਅੱਡ|ਏਅਰਪੋਰਟ|ਮੈਟਰੋ|ਰੇਲਵੇ ਲਾਈਨ|ਰੇਲ ਲਾਈਨ|ਵੰਦੇ ਭਾਰਤ|ਬੁਲੇਟ ਟਰੇਨ|"
                    + "ਬੰਦਰਗਾਹ|ਨਹਿਰ|ਸੁਰੰਗ|ਬਿਜਲੀ ਘਰ|ਪਾਵਰ ਪਲਾਂਟ|ਥਰਮਲ|ਸੋਲਰ|ਸੂਰਜੀ ਊਰਜਾ|ਪੁਲਾੜ|ਇਸਰੋ|ਸੈਟੇਲਾਈਟ|ਉਪਗ੍ਰਹਿ|"
                    + "ਰੱਖਿਆ ਮੰਤਰ|ਹਵਾਈ ਸੈਨਾ|ਜਲ ਸੈਨਾ|ਜੰਗਲ|ਜੰਗਲੀ ਜੀਵ|ਜੀਵ-ਜੰਤੂ|ਜੀਵ ਜੰਤੂ|ਸੈਂਕਚੂਰੀ|ਰੱਖ ਵਿੱਚ|ਨੈਸ਼ਨਲ ਪਾਰਕ|"
                    + "ਰਾਸ਼ਟਰੀ ਪਾਰਕ|ਟਾਈਗਰ|ਬਾਘ|ਚੀਤ|ਹਾਥੀ|ਤੇਂਦੂ|ਪੰਛੀ|ਡੌਲਫ਼ਿਨ|ਡਾਲਫਿਨ|ਜਾਨਵਰ|ਪਸ਼ੂ|ਵੈਟਲੈਂਡ|ਝੀਲ|ਵਾਤਾਵਰਣ|"
                    + "ਵਾਤਾਵਰਨ|ਜਲਵਾਯੂ|ਪ੍ਰਦੂਸ਼ਣ|ਰੁੱਖ|ਹਰਿਆਲੀ|ਧਰਤੀ ਹੇਠਲੇ ਪਾਣੀ|ਪਾਣੀ ਦਾ ਪੱਧਰ");
    /** Party politics: parties, MLAs, statements and counter-statements, campaigns. */
    private static final Pattern POLITICS = compile(
            "ਕਾਂਗਰਸ|ਭਾਜਪਾ|ਬੀਜੇਪੀ|\\bBJP\\b|ਅਕਾਲੀ ਦਲ|ਸ਼੍ਰੋਮਣੀ ਅਕਾਲੀ|'ਆਪ'|ਆਮ ਆਦਮੀ ਪਾਰਟੀ|\\bAAP\\b|ਵਿਧਾਇਕ|"
                    + "ਸੰਸਦ ਮੈਂਬਰ|ਸਿਆਸ|ਪਾਰਟੀ|ਉਮੀਦਵਾਰ|ਰੈਲੀ|ਨਿਸ਼ਾਨਾ|ਪਲਟਵਾਰ|ਤੰਜ|ਘੇਰਿਆ|ਵਿਰੋਧੀ ਧਿਰ|ਜ਼ਿਮਨੀ|ਚੋਣ ਪ੍ਰਚਾਰ|"
                    + "ਦਲ ਬਦਲ|ਸ਼ਾਮਲ ਹੋ|ਭੰਡਿਆ|ਸਵਾਲ ਚੁੱਕ|ਦੋਸ਼ ਲਾ|ਇਲਜ਼ਾਮ|ਜਿੱਤ-ਹਾਰ|ਵੋਟ ਪਾ|ਮੁੱਖ ਮੰਤਰੀ ਦਾ ਚਿਹਰਾ|ਟਿਕਟ|ਚੋਣ ਲੜ");
    /** Politics so big it belongs with the main news: resignations, governments falling, results, a minister arrested. */
    private static final Pattern BIG_POLITICS = compile(
            "ਅਸਤੀਫ਼|ਅਸਤੀਫ|ਸਰਕਾਰ ਡਿੱਗ|ਬਰਖ਼ਾਸਤ|ਬਰਖਾਸਤ|ਸਹੁੰ ਚੁੱਕ|ਚੋਣ ਨਤੀਜ|ਚੋਣਾਂ ਦੇ ਨਤੀਜ|ਬੇਭਰੋਸਗੀ|ਭਰੋਸੇ ਦਾ ਮਤਾ|"
                    + "ਰਾਸ਼ਟਰਪਤੀ ਰਾਜ|ਮੰਤਰੀ[^।]{0,30}ਗ੍ਰਿਫ਼ਤਾਰ|ਮੰਤਰੀ[^।]{0,30}ਗ੍ਰਿਫਤਾਰ|ਨਵੇਂ ਮੁੱਖ ਮੰਤਰੀ|ਮੁੱਖ ਮੰਤਰੀ ਬਣ|"
                    + "ਚੋਣਾਂ ਦਾ ਐਲਾਨ|ਚੋਣ ਜ਼ਾਬਤਾ|ਗੱਠਜੋੜ ਟੁੱਟ");

    /** Not news: horoscopes, lucky times, daily Hukamnama, video round-ups ("ਅੱਜ ਦੀਆਂ 8 ਵੱਡੀਆਂ ਖ਼ਬਰਾਂ"). */
    private static final Pattern JUNK = compile(
            "ਰਾਸ਼ੀ|ਜੋਤਿਸ਼|ਵਾਸਤੂ|ਮੁਹੂਰਤ|ਹੁਕਮਨਾਮਾ|ਕਿਸਮਤ|ਟੋਟਕ|ਵੱਡੀਆਂ ਖ਼ਬਰਾਂ|ਵੱਡੀਆਂ ਖਬਰਾਂ|ਵਜੇ ਦੀਆਂ|ਸੁਰਖ਼ੀਆਂ|ਸੁਰਖੀਆਂ|"
                    + "ਸ਼ੁਭ ਸਮਾਂ|ਅੱਜ ਦਾ ਪੰਚਾਂਗ");

    static boolean isJunk(NewsItem n) {
        Memo m = memo(n);
        if (m.junk < 0) m.junk = (byte) (JUNK.matcher(fold(n.title)).find() ? 1 : 0);
        return m.junk == 1;
    }

    /** Words that make a story bad news (so not the bulletin's "good news", even if it says "ਸਫਲ" in "ਅਸਫਲ"). */
    private static final Pattern BAD_NEWS = compile("ਮੌਤ|ਹਮਲ|ਜੰਗ|ਅਸਫ|ਨਿੰਦ|ਘੁਟਾਲ|ਦੋਸ਼|ਮੁਕੱਦਮ|ਜਿਨਸੀ|ਸ਼ੋਸ਼ਣ|ਸੰਕਟ");

    /** Marks of a national story in a headline: the country, the Centre, national bodies. */
    private static final Pattern NATIONAL = compile("ਭਾਰਤ|ਦੇਸ਼|ਕੇਂਦਰ|ਰਾਸ਼ਟਰੀ|ਨੈਸ਼ਨਲ|ਪੀਐੱਮ|ਪੀਐਮ|\\bPM\\b");

    /**
     * A story of national importance: names the Centre or a national body, or is about the economy, big projects,
     * defence or nature, in its headline — or many papers carry it. Other news from elsewhere in India is not read out.
     */
    static boolean isNational(NewsItem n) {
        String title = fold(n.title);
        return CENTRAL.matcher(title).find() || NATIONAL.matcher(title).find() || DEVELOPMENT.matcher(title).find()
                || ECONOMY.matcher(title).find() || bigPolitics(n) || n.cov >= 2;
    }

    /** Money matters that reach every household: banks and loans, fuel, gold, pensions, prices, taxes. */
    private static final Pattern ECONOMY = compile(
            "ਬੈਂਕ|ਲੋਨ|ਕਰਜ਼|\\bEMI\\b|ਵਿਆਜ|ਕੱਚਾ ਤੇਲ|ਕੱਚੇ ਤੇਲ|ਪੈਟਰੋਲ|ਡੀਜ਼ਲ|\\bLPG\\b|ਸਿਲੰਡਰ|ਸੋਨਾ|ਸੋਨੇ|ਚਾਂਦੀ|ਪੈਨਸ਼ਨ|"
                    + "ਕੀਮਤਾਂ|ਟੈਕਸ|\\bGST\\b|ਜੀਐੱਸਟੀ|ਰੁਪਿਆ|ਤਨਖ਼ਾਹ|ਤਨਖਾਹ|ਮਹਿੰਗ|\\bEPF\\b|\\bPF\\b|\\bUPI\\b|ਆਧਾਰ|ਰਾਸ਼ਨ");
    /** A chief minister (other than Punjab's) leading a headline in a national paper: that state's own news. */
    private static final Pattern OTHER_CM = compile("ਮੁੱਖ ਮੰਤਰੀ|ਸੀਐਮ|ਸੀਐੱਮ|\\bCM\\b");
    /** Headlines written to be clicked rather than to tell the news. */
    private static final Pattern CLICKBAIT = compile(
            "ਜਾਣੋ|ਕੈਲਕੁਲੇਸ਼ਨ|ਛੱਡੋ|ਵੱਡੀ ਖ਼ਬਰ|ਵੱਡੀ ਅਪਡੇਟ|ਵੱਡਾ ਅਪਡੇਟ|ਹੋ ਜਾਓ|ਇੰਝ ਕਰੋ|ਕਿੰਨਾ ਹੋ ਜਾਵੇਗਾ|ਦੇਖੋ|ਵੇਖੋ|ਹੈਰਾਨ|ਮਾਈਲੇਜ|ਏਅਰਬੈਗ|ਫੀਚਰ|ਸਨਸਨੀ|ਵੱਡਾ ਧਮਾਕਾ|ਹੜਕੰਪ|ਪਰਦਾਫਾਸ਼|ਵੱਡਾ ਖੁਲਾਸਾ|ਵੱਡਾ ਖ਼ੁਲਾਸਾ");
    /** Marks of real science in a headline or summary (the science feeds also carry general environment politics). */
    private static final Pattern SCIENCE_WORDS = compile(
            "ਵਿਗਿਆਨ|ਖੋਜ|ਅਧਿਐਨ|\\bAI\\b|ਏਆਈ|ਆਰਟੀਫੀਸ਼ੀਅਲ|ਪੁਲਾੜ|ਨਾਸਾ|ਇਸਰੋ|ਗ੍ਰਹਿ|ਜੀਵਾਸ਼ਮ|ਪ੍ਰਜਾਤੀ|ਡਾਇਨਾਸੌਰ|ਵੈਕਸੀਨ|ਟੀਕਾ|"
                    + "ਜੀਨ|ਡੀਐਨਏ|ਰੋਬੋਟ|ਕੁਆਂਟਮ|ਜਲਵਾਯੂ|ਗਲੇਸ਼ੀਅਰ|ਦਿਮਾਗ|ਕੈਂਸਰ|ਵਾਇਰਸ|ਬੈਕਟੀਰੀਆ|ਟੈਲੀਸਕੋਪ|ਚੰਦਰਮਾ|ਮੰਗਲ ਗ੍ਰਹਿ|"
                    + "ਬੈਟਰੀ|ਚਿੱਪ|ਤਕਨੀਕ|ਤਕਨਾਲੋਜੀ|ਖੋਜਕਰਤਾ|ਅਲ ਨੀਨੋ|ਸਾਲ ਪੁਰਾਣ|ਸਾਲ ਪਹਿਲਾਂ");

    // ---------------------------------------------------------------- news, claim or opinion

    /** What a headline is: a report of something that happened, one person's or party's claim, or opinion/analysis. */
    static final int REPORT = 0, CLAIM = 1, OPINION = 2;

    /** Words of political attack: the headline reports what one side says about another. */
    private static final Pattern ATTACK = compile(
            "ਨਿਸ਼ਾਨਾ ਸਾਧ|'ਤੇ ਨਿਸ਼ਾਨਾ|ਤੇ ਵਰ੍ਹੇ|ਭੜਕੇ|ਤੰਜ|ਪਲਟਵਾਰ|ਹਮਲਾ ਬੋਲ|ਘੇਰਿਆ|ਦਾਅਵਾ|ਭੰਡਿਆ|ਵੱਡਾ ਹਮਲਾ|ਤਿੱਖਾ ਹਮਲਾ|ਆਖ ਗਏ");
    /** Accusations — a claim when made in politics (in a court report, "ਦੋਸ਼" means formal charges). */
    private static final Pattern ACCUSE = compile("ਦੋਸ਼ ਲਾ|ਦੋਸ਼ ਲਗਾ|ਇਲਜ਼ਾਮ|ਸਵਾਲ ਚੁੱਕ|ਚੁਣੌਤੀ ਦਿੱਤੀ");
    private static final Pattern PARTY_TALK = compile("ਕਾਂਗਰਸ|ਭਾਜਪਾ|\\bBJP\\b|ਅਕਾਲੀ|'ਆਪ'|\\bAAP\\b|ਵਿਧਾਇਕ|ਪਾਰਟੀ|ਮੰਤਰੀ|ਸਿਆਸ|ਸਰਕਾਰ");
    private static final Pattern ANALYSIS = compile("ਸਮਝਾਇਆ|ਵਿਸ਼ਲੇਸ਼ਣ|ਟਿੱਪਣੀ|ਨਜ਼ਰੀਆ|ਵਿਚਾਰ:|^ਕਿਵੇਂ |^ਕਿਉਂ ");
    /** A headline that opens with a quoted sentence (four words or more — not a film's or book's name in quotes). */
    private static final Pattern QUOTE_LED = Pattern.compile("^['\"‘“](\\S+\\s+){3,}[^'\"’”]*['\"’”].*");

    /**
     * Sorts a story as a report, a claim or opinion — so one-sided statements are shown as statements
     * ("ਬਿਆਨ") rather than as established fact, and analysis as "ਵਿਚਾਰ". Nothing is hidden by this.
     */
    static int kind(NewsItem n) {
        String title = fold(n.title).trim();
        if (isJunk(n)) return REPORT;
        if ((n.cats & NewsRepository.CAT_LEKH) != 0 || ANALYSIS.matcher(title).find()) return OPINION;
        // "statement: Name" / "statement — Name", a headline led by a quoted sentence, or words of attack
        String spoken = Speech.spokenTitle(n.title);
        if (spoken.contains(" ਨੇ ਕਿਹਾ ਕਿ ") && !n.title.contains("ਨੇ ਕਿਹਾ ਕਿ")) return CLAIM;
        if (QUOTE_LED.matcher(title).matches() || ATTACK.matcher(title).find()) return CLAIM;
        if (ACCUSE.matcher(title).find() && PARTY_TALK.matcher(title).find()) return CLAIM;
        return REPORT;
    }

    /** "ਬਿਆਨ", "ਵਿਚਾਰ" or null — the small label shown beside the source. */
    static String kindLabel(NewsItem n) {
        int k = kind(n);
        return k == CLAIM ? "ਬਿਆਨ" : k == OPINION ? "ਵਿਚਾਰ" : null;
    }

    // ---------------------------------------------------------------- the bulletin's parts

    /** Parts of the ਖ਼ਬਰਨਾਮਾ, in the order they are read. NONE: listed, but never read out. */
    static final int NONE = 0, DESH = 1, PUNJAB_PART = 2, SIYASAT = 3, WORLD = 4, SCIENCE = 5, SPORTS = 6;

    /**
     * Which part of the bulletin a story belongs to. Not read out at all: small web channels, handout
     * announcements, horoscopes and round-ups, other states' local news, foreign stories with no
     * war/unrest/neighbour/diaspora angle, and news from elsewhere in India with no national angle.
     */
    static int part(NewsItem n) {
        Memo m = memo(n);
        if (m.part == -99) m.part = partOf(n);
        return m.part;
    }

    private static int partOf(NewsItem n) {
        if (n.cats == NewsRepository.CAT_PAISA) return NONE; // money news: its own 💰 tab
        if (english(n)) { // an English paper's story in English mode (its words are not in Punjabi): by its section
            if (credibility(n.source) < 1 || (n.cats & NewsRepository.CAT_LEKH) != 0) return NONE;
            if ((n.cats & NewsRepository.CAT_KHED) != 0) return SPORTS;
            if ((n.cats & NewsRepository.CAT_VIGYAN) != 0) return SCIENCE;
            if ((n.cats & NewsRepository.CAT_DUNIYA) != 0) return WORLD;
            if ((n.cats & NewsRepository.CAT_PUNJAB) != 0) return PUNJAB_PART;
            return DESH;
        }
        if (credibility(n.source) < 1 || isFreebie(n) || isJunk(n) || isOtherStateLocal(n)) return NONE;
        if ((n.cats & NewsRepository.CAT_KHED) != 0) return SPORTS;
        if ((n.cats & NewsRepository.CAT_VIGYAN) != 0) return SCIENCE;
        if (isWorld(n)) return WORLD_MATTERS.matcher(fold(n.title)).find() ? WORLD : NONE;
        if (isPolitics(n)) return SIYASAT;
        if (isPunjab(n)) return PUNJAB_PART;
        return isNational(n) ? DESH : NONE;
    }

    /**
     * A story's place within its part: its general score, less for a headline that is a question (usually
     * opinion or an explainer), and — in the country and Punjab parts — more for development news and for
     * very big politics, which come first there.
     */
    static double rank(NewsItem n, double score, int part) {
        Memo m = memo(n);
        if (Double.isNaN(m.rank)) { // the story's own words: worked out once
            String title = fold(n.title).trim();
            double r = 0;
            if (title.contains("?")) r -= 1.5;                       // a question: opinion, an explainer or a teaser
            java.util.regex.Matcher cb = CLICKBAIT.matcher(title);
            for (int k = 0; k < 2 && cb.find(); k++) r -= 1.5;
            if (n.english && title.matches("^['\"‘“].*")) r -= 2;    // opens with a quote: a feature, not an event
            if (kind(n) == CLAIM && n.cov <= 1) r -= 1.5;             // one side's statement that no other paper carries
            m.rank = r;
            m.dev = 1.5 * development(n) + (bigPolitics(n) ? 4 : 0);
            m.sci = SCIENCE_WORDS.matcher(title).find() ? 3 : SCIENCE_WORDS.matcher(text(n)).find() ? 1 : -2;
        }
        double r = score + m.rank;
        if (part == DESH || part == PUNJAB_PART) r += m.dev;
        if (part == SCIENCE) r += m.sci;
        return r;
    }

    // ---------------------------------------------------------------- each story's checks, remembered
    // (hundreds of stories, dozens of word patterns each: worked out once, not on every tab click)

    private static final class Memo {
        String title, summary; int cats, cov;
        double score = Double.NaN, rank = Double.NaN, dev, sci;
        int part = -99;
        byte freebie = -1, otherLocal = -1, junk = -1;
    }

    private static final Map<NewsItem, Memo> MEMO = java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());

    private static Memo memo(NewsItem n) {
        Memo m = MEMO.get(n);
        if (m == null || m.title != n.title || m.summary != n.summary || m.cats != n.cats || m.cov != n.cov) {
            m = new Memo();
            m.title = n.title; m.summary = n.summary; m.cats = n.cats; m.cov = n.cov;
            MEMO.put(n, m);
        }
        return m;
    }

    /** Works out every story's checks ahead (a background thread), so the lists open at once. */
    static void prepare(List<NewsItem> all) {
        for (NewsItem n : new ArrayList<>(all)) {
            try { int p = part(n); rank(n, score(n), p); isFreebie(n); kindLabel(n); Topics.words(n); } catch (Exception ignored) { }
        }
    }

    /** How many different development topics a story touches (0–3). */
    static int development(NewsItem n) {
        java.util.regex.Matcher m = DEVELOPMENT.matcher(text(n));
        java.util.Set<String> seen = new java.util.HashSet<>();
        while (m.find() && seen.size() < 3) seen.add(m.group());
        return seen.size();
    }

    /** Very big political news (or politics many papers carry): read with the main news, not in the politics part. */
    static boolean bigPolitics(NewsItem n) {
        return BIG_POLITICS.matcher(fold(n.title)).find() || (n.cov >= 3 && POLITICS.matcher(fold(n.title)).find());
    }

    /** Everyday party politics: statements, counter-attacks, joinings, campaigns (no policy or development in it). */
    static boolean isPolitics(NewsItem n) {
        String title = fold(n.title);
        return POLITICS.matcher(title).find() && !bigPolitics(n) && !DEVELOPMENT.matcher(title).find()
                && !ECONOMY.matcher(title).find();
    }

    /** About Punjab itself (in its headline, or filed under Punjab and not naming the Centre). */
    static boolean isPunjab(NewsItem n) {
        if (PUNJAB.matcher(fold(n.title)).find()) return true;
        return (n.cats & NewsRepository.CAT_PUNJAB) != 0 && !CENTRAL.matcher(fold(n.title)).find();
    }

    private static String text(NewsItem n) { return fold(n.title + " " + (n.summary == null ? "" : n.summary)); }

    /**
     * Letters with a dot (ਖ਼ ਗ਼ ਜ਼ ਫ਼ ਲ਼ ਸ਼) can be typed as one character or as letter + dot; papers use both.
     * Everything is matched in the letter + dot form.
     */
    static String fold(String s) {
        return s.replace("\u0A59", "\u0A16\u0A3C").replace("\u0A5A", "\u0A17\u0A3C").replace("\u0A5B", "\u0A1C\u0A3C")
                .replace("\u0A5E", "\u0A2B\u0A3C").replace("\u0A33", "\u0A32\u0A3C").replace("\u0A36", "\u0A38\u0A3C");
    }

    private static Pattern compile(String re) { return Pattern.compile(fold(re)); }

    private static String[] fold(String[] words) {
        String[] out = new String[words.length];
        for (int i = 0; i < words.length; i++) out[i] = fold(words[i]);
        return out;
    }

    /** A foreign story about wars, unrest, crises, neighbours or the diaspora. */
    static boolean worldMatters(NewsItem n) { return WORLD_MATTERS.matcher(text(n)).find(); }

    /** Foreign news (not tied to India or Punjab by its category). */
    static boolean isWorld(NewsItem n) {
        return (n.cats & NewsRepository.CAT_DUNIYA) != 0 && (n.cats & (NewsRepository.CAT_PUNJAB | NewsRepository.CAT_DESH)) == 0;
    }

    /**
     * Local news from another Indian state: names another state or city, says nothing about Punjab and is not
     * a national matter. National-paper stories with no national angle are treated the same way
     * (their national sections are mostly state news).
     */
    /** An English paper's story kept in English (English mode): the Punjabi word lists do not apply to it. */
    static boolean english(NewsItem n) { return Ui.en && n.english && !NewsRepository.hasGurmukhi(n.title); }

    static boolean isOtherStateLocal(NewsItem n) {
        Memo m = memo(n);
        if (m.otherLocal < 0) m.otherLocal = (byte) (otherStateLocal(n) ? 1 : 0);
        return m.otherLocal == 1;
    }

    private static boolean otherStateLocal(NewsItem n) {
        if (english(n)) return false;
        if (isWorld(n) || (n.cats & (NewsRepository.CAT_KHED | NewsRepository.CAT_VIGYAN | NewsRepository.CAT_LEKH)) != 0) return false;
        String t = text(n), title = fold(n.title);
        if (PUNJAB.matcher(t).find()) return false;
        if (n.english && OTHER_CM.matcher(title).find()) return true;
        if (CENTRAL.matcher(title).find()) return false;
        if (OTHER_STATE.matcher(t).find()) return true;
        return n.english && (n.cats & NewsRepository.CAT_DESH) != 0 && (n.cats & NewsRepository.CAT_PUNJAB) == 0;
    }

    private static double scoreText(NewsItem n) {
        String text = text(n);
        double s = 0;
        int wide = 0, narrow = 0;
        for (String k : WIDE) if (text.contains(k)) wide++;
        for (String k : NARROW) if (text.contains(k)) narrow++;
        s += Math.min(7.5, wide * 1.5);
        s -= Math.min(6, narrow * 2.0);
        s += Math.min(7.5, (n.cov - 1) * 2.5);                // several papers carried it
        int cred = credibility(n.source);                      // well-established papers and channels count more
        s += cred == 2 ? 1.5 : cred == 0 ? -1.5 : 0;
        if (isJunk(n)) s -= 4;
        // world: wars, unrest, crises, neighbours and the Punjabi diaspora matter; other foreign stories much less
        if (isWorld(n)) s += WORLD_MATTERS.matcher(text).find() ? 3 : -2;
        // other states' local news is of little use to Punjabi readers
        if (isOtherStateLocal(n)) s -= 3;
        // India's own teams and players: matches the whole country follows
        if ((n.cats & NewsRepository.CAT_KHED) != 0
                && (text.contains("ਭਾਰਤ") || text.contains("ਟੀਮ ਇੰਡੀਆ") || text.contains("India"))) s += 3;
        return s;
    }

    /** How important a story is (its text worked out once; its age and the reader's likes each time). */
    static double score(NewsItem n) {
        Memo m = memo(n);
        if (Double.isNaN(m.score)) m.score = scoreText(n);
        double s = m.score;
        long age = System.currentTimeMillis() - n.time;
        if (age < 12 * 3600000L) s += 1;
        s += Likes.boost(n); // what this reader likes / dislikes
        return s;
    }

    // ---------------------------------------------------------------- handouts / vote-bank announcements

    /** Words for a handout: free things, cash per month, waivers, "gifts", party "guarantees". */
    private static final Pattern FREEBIE = compile(
            "ਮੁਫ਼ਤ|ਮੁਫਤ|ਫ੍ਰੀ(?![\\u0A00-\\u0A7F])|ਕਰਜ਼ਾ ਮੁਆਫ਼|ਕਰਜ਼ਾ ਮੁਆਫ|ਕਰਜ਼ ਮੁਆਫ਼|ਬਿੱਲ ਮੁਆਫ਼|ਬਿੱਲ ਮੁਆਫ|ਮੁਆਫ਼ੀ ਦਾ ਐਲਾਨ|"
                    + "(ਲੈਪਟਾਪ|ਸਕੂਟੀ|ਸਕੂਟਰੀ|ਸਾਈਕਲ|ਮੋਬਾਈਲ)[^।]{0,25}(ਵੰਡ|ਮਿਲੇਗ|ਮਿਲਣਗ|ਦੇਵੇਗ|ਦਿੱਤੇ ਜਾਣਗ)|"
                    + "ਸਮਾਰਟਫ਼ੋਨ ਵੰਡ|ਸਮਾਰਟਫੋਨ ਵੰਡ|ਤੋਹਫ਼ਾ|ਤੋਹਫਾ|ਤੋਹਫ਼ੇ|ਸੌਗਾਤ|ਗਾਰੰਟੀ|ਲਾਡਲੀ|ਲਾਡਕੀ|ਮਹਤਾਰੀ|"
                    + "ਹਰ ਮਹੀਨੇ [0-9,]+ ਰੁਪਏ|[0-9,]+ ਰੁਪਏ ਮਹੀਨਾ|[0-9,]+ ਰੁਪਏ ਪ੍ਰਤੀ ਮਹੀਨਾ|ਖਾਤਿਆਂ ਵਿੱਚ [0-9,]+|ਖਾਤੇ ਵਿੱਚ [0-9,]+|ਖਾਤਿਆਂ 'ਚ|"
                    + "\\bfree\\b|freebie|cash transfer|loan waiver");
    /** …announced by a government or party (not, say, a free eye-camp by a charity). */
    private static final Pattern POLITICAL = compile(
            "ਸਰਕਾਰ|ਮੁੱਖ ਮੰਤਰੀ|ਸੀਐੱਮ|ਸੀਐਮ|CM|ਮੰਤਰੀ|ਐਲਾਨ|ਚੋਣ|ਵੋਟ|ਕਾਂਗਰਸ|ਭਾਜਪਾ|BJP|ਆਮ ਆਦਮੀ ਪਾਰਟੀ|'ਆਪ'|AAP|ਅਕਾਲੀ|ਵਾਅਦ|ਯੋਜਨਾ|ਸਕੀਮ");

    static boolean isFreebie(NewsItem n) {
        Memo m = memo(n);
        if (m.freebie < 0) m.freebie = (byte) (freebie(n) ? 1 : 0);
        return m.freebie == 1;
    }

    private static boolean freebie(NewsItem n) {
        String text = text(n);
        return FREEBIE.matcher(text).find() && POLITICAL.matcher(text).find();
    }

    private static final String[][] STATES = {
            {"ਪੰਜਾਬ", "ਪੰਜਾਬ|ਭਗਵੰਤ ਮਾਨ|ਮਾਨ ਸਰਕਾਰ"}, {"ਹਰਿਆਣਾ", "ਹਰਿਆਣਾ|ਹਰਿਆਣੇ"}, {"ਦਿੱਲੀ", "ਦਿੱਲੀ"},
            {"ਹਿਮਾਚਲ", "ਹਿਮਾਚਲ"}, {"ਰਾਜਸਥਾਨ", "ਰਾਜਸਥਾਨ"}, {"ਉੱਤਰ ਪ੍ਰਦੇਸ਼", "ਉੱਤਰ ਪ੍ਰਦੇਸ਼|ਯੂਪੀ|ਯੂ.ਪੀ"},
            {"ਬਿਹਾਰ", "ਬਿਹਾਰ"}, {"ਮਹਾਰਾਸ਼ਟਰ", "ਮਹਾਰਾਸ਼ਟਰ"}, {"ਕਰਨਾਟਕ", "ਕਰਨਾਟਕ"}, {"ਤਾਮਿਲਨਾਡੂ", "ਤਾਮਿਲ"},
            {"ਕੇਰਲ", "ਕੇਰਲ"}, {"ਬੰਗਾਲ", "ਬੰਗਾਲ"}, {"ਗੁਜਰਾਤ", "ਗੁਜਰਾਤ"}, {"ਮੱਧ ਪ੍ਰਦੇਸ਼", "ਮੱਧ ਪ੍ਰਦੇਸ਼"},
            {"ਜੰਮੂ-ਕਸ਼ਮੀਰ", "ਜੰਮੂ|ਕਸ਼ਮੀਰ"}, {"ਉੱਤਰਾਖੰਡ", "ਉੱਤਰਾਖੰਡ"}, {"ਝਾਰਖੰਡ", "ਝਾਰਖੰਡ"}, {"ਛੱਤੀਸਗੜ੍ਹ", "ਛੱਤੀਸਗੜ੍ਹ"},
            {"ਤੇਲੰਗਾਨਾ", "ਤੇਲੰਗਾਨਾ"}, {"ਆਂਧਰਾ ਪ੍ਰਦੇਸ਼", "ਆਂਧਰਾ"}, {"ਓਡੀਸ਼ਾ", "ਓਡੀਸ਼ਾ|ਉੜੀਸਾ"}, {"ਅਸਾਮ", "ਅਸਾਮ|ਆਸਾਮ"},
            {"ਕੇਂਦਰ ਸਰਕਾਰ", "ਕੇਂਦਰ|ਮੋਦੀ ਸਰਕਾਰ|ਪ੍ਰਧਾਨ ਮੰਤਰੀ"}};

    static String stateOf(NewsItem n) {
        for (String[] s : STATES) if (compile(s[1]).matcher(fold(n.title)).find()) return s[0];
        String text = text(n);
        for (String[] s : STATES) if (compile(s[1]).matcher(text).find()) return s[0];
        return (n.cats & NewsRepository.CAT_PUNJAB) != 0 ? "ਪੰਜਾਬ" : "ਹੋਰ";
    }

    /** The day's handout announcements, grouped by state (Punjab first), newest first in each. */
    static Map<String, List<NewsItem>> freebies(List<NewsItem> all) {
        Map<String, List<NewsItem>> out = new java.util.LinkedHashMap<>();
        out.put("ਪੰਜਾਬ", new ArrayList<>());
        for (NewsItem n : recent(all)) if (isFreebie(n)) {
            String st = stateOf(n);
            if (!out.containsKey(st)) out.put(st, new ArrayList<>());
            out.get(st).add(n);
        }
        out.values().removeIf(List::isEmpty);
        return out;
    }

    /**
     * Start of "today" for the lists and the bulletin: midnight, or 6 pm yesterday before 7 am
     * (so an early-morning reader still gets last night's news).
     */
    static long todayStart() {
        long now = System.currentTimeMillis(), midnight = Ui.dayStart(now);
        return now - midnight < 7 * 3600000L ? midnight - 6 * 3600000L : midnight;
    }

    /** Today's news (not editorials); the last day, or two days, when today has very little yet. */
    private static List<NewsItem> recent(List<NewsItem> all) {
        long now = System.currentTimeMillis(), since = todayStart();
        List<NewsItem> pool = new ArrayList<>();
        for (NewsItem n : all) if ((n.cats & NewsRepository.CAT_LEKH) == 0 && n.time >= since) pool.add(n);
        if (pool.size() >= TOP * 2) return pool;
        pool.clear();
        for (NewsItem n : all) {
            if ((n.cats & NewsRepository.CAT_LEKH) != 0) continue;
            if (now - n.time <= 24 * 3600000L) pool.add(n);
        }
        if (pool.size() < TOP * 2) { // quiet day or old cache: look back two days
            pool.clear();
            for (NewsItem n : all) if ((n.cats & NewsRepository.CAT_LEKH) == 0 && now - n.time <= 48 * 3600000L) pool.add(n);
        }
        return pool;
    }

    /** The day's most important stories, most important first (editorials and handout announcements excluded). */
    static List<NewsItem> top(List<NewsItem> all) {
        List<NewsItem> pool = new ArrayList<>();
        for (NewsItem n : recent(all))
            if (!isFreebie(n) && !isOtherStateLocal(n) && !isJunk(n)
                    && (n.cats & NewsRepository.CAT_VIGYAN) == 0 && n.cats != NewsRepository.CAT_PAISA) pool.add(n); // science and money have their own tabs
        Map<NewsItem, Double> sc = new HashMap<>();
        for (NewsItem n : pool) sc.put(n, score(n));
        Collections.sort(pool, (a, b) -> Double.compare(sc.get(b), sc.get(a)));
        List<NewsItem> out = new ArrayList<>();
        for (NewsItem n : pool) {
            if (out.size() >= TOP) break;
            if (sc.get(n) <= 0 && out.size() >= 6) break;
            out.add(n);
        }
        return out;
    }
}
