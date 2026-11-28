package com.arpanjot.punjabinews;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * English words in Gurmukhi, for the app's own voice (it only knows Gurmukhi letters): first a list of words
 * common in Punjabi news, then a rough sounding-out by spelling rules for the rest.
 */
final class Roman {
    private Roman() {}

    private static final Map<String, String> WORDS = new HashMap<>();
    static {
        String[] pairs = {
                // places
                "punjab", "ਪੰਜਾਬ", "india", "ਇੰਡੀਆ", "delhi", "ਦਿੱਲੀ", "canada", "ਕੈਨੇਡਾ", "america", "ਅਮਰੀਕਾ", "usa", "ਯੂ ਐੱਸ ਏ",
                "london", "ਲੰਡਨ", "pakistan", "ਪਾਕਿਸਤਾਨ", "china", "ਚੀਨ", "russia", "ਰੂਸ", "ukraine", "ਯੂਕਰੇਨ", "israel", "ਇਜ਼ਰਾਈਲ",
                "iran", "ਈਰਾਨ", "gaza", "ਗਾਜ਼ਾ", "australia", "ਆਸਟ੍ਰੇਲੀਆ", "england", "ਇੰਗਲੈਂਡ", "amritsar", "ਅੰਮ੍ਰਿਤਸਰ",
                "ludhiana", "ਲੁਧਿਆਣਾ", "jalandhar", "ਜਲੰਧਰ", "chandigarh", "ਚੰਡੀਗੜ੍ਹ", "mohali", "ਮੋਹਾਲੀ", "patiala", "ਪਟਿਆਲਾ",
                "fatehgarh", "ਫ਼ਤਹਿਗੜ੍ਹ", "sahib", "ਸਾਹਿਬ", "mumbai", "ਮੁੰਬਈ", "haryana", "ਹਰਿਆਣਾ",
                // names often written in English
                "modi", "ਮੋਦੀ", "mann", "ਮਾਨ", "badal", "ਬਾਦਲ", "sukhbir", "ਸੁਖਬੀਰ", "singh", "ਸਿੰਘ", "kaur", "ਕੌਰ",
                "trump", "ਟਰੰਪ", "biden", "ਬਾਈਡਨ", "putin", "ਪੂਤਿਨ", "rahul", "ਰਾਹੁਲ", "gandhi", "ਗਾਂਧੀ", "sonia", "ਸੋਨੀਆ",
                "kangana", "ਕੰਗਨਾ", "amit", "ਅਮਿਤ", "shah", "ਸ਼ਾਹ", "kejriwal", "ਕੇਜਰੀਵਾਲ",
                // organisations and brands
                "google", "ਗੂਗਲ", "apple", "ਐਪਲ", "microsoft", "ਮਾਈਕ੍ਰੋਸਾਫ਼ਟ", "openai", "ਓਪਨ ਏ ਆਈ", "nvidia", "ਐਨਵੀਡੀਆ",
                "amazon", "ਐਮਾਜ਼ਾਨ", "facebook", "ਫੇਸਬੁੱਕ", "whatsapp", "ਵਟਸਐਪ", "youtube", "ਯੂਟਿਊਬ", "instagram", "ਇੰਸਟਾਗ੍ਰਾਮ",
                "twitter", "ਟਵਿੱਟਰ", "maruti", "ਮਾਰੂਤੀ", "tata", "ਟਾਟਾ", "reliance", "ਰਿਲਾਇੰਸ", "amul", "ਅਮੂਲ",
                "mother", "ਮਦਰ", "dairy", "ਡੇਅਰੀ", "hdfc", "ਐੱਚ ਡੀ ਐੱਫ ਸੀ", "sbi", "ਐੱਸ ਬੀ ਆਈ", "congress", "ਕਾਂਗਰਸ",
                // everyday news words
                "news", "ਨਿਊਜ਼", "live", "ਲਾਈਵ", "update", "ਅਪਡੇਟ", "video", "ਵੀਡੀਓ", "list", "ਲਿਸਟ", "breaking", "ਬ੍ਰੇਕਿੰਗ",
                "police", "ਪੁਲਿਸ", "court", "ਕੋਰਟ", "high", "ਹਾਈ", "supreme", "ਸੁਪਰੀਮ", "minister", "ਮਨਿਸਟਰ", "chief", "ਚੀਫ਼",
                "government", "ਗੌਰਮੈਂਟ", "election", "ਇਲੈਕਸ਼ਨ", "voting", "ਵੋਟਿੰਗ", "polling", "ਪੋਲਿੰਗ", "vote", "ਵੋਟ",
                "bank", "ਬੈਂਕ", "loan", "ਲੋਨ", "price", "ਪ੍ਰਾਈਸ", "market", "ਮਾਰਕੀਟ", "share", "ਸ਼ੇਅਰ", "sensex", "ਸੈਂਸੈਕਸ",
                "nifty", "ਨਿਫਟੀ", "gold", "ਗੋਲਡ", "silver", "ਸਿਲਵਰ", "petrol", "ਪੈਟਰੋਲ", "diesel", "ਡੀਜ਼ਲ", "gas", "ਗੈਸ",
                "school", "ਸਕੂਲ", "college", "ਕਾਲਜ", "exam", "ਐਗਜ਼ਾਮ", "result", "ਰਿਜ਼ਲਟ", "hospital", "ਹਸਪਤਾਲ", "doctor", "ਡਾਕਟਰ",
                "cricket", "ਕ੍ਰਿਕਟ", "match", "ਮੈਚ", "team", "ਟੀਮ", "test", "ਟੈਸਟ", "series", "ਸੀਰੀਜ਼", "hockey", "ਹਾਕੀ",
                "kabaddi", "ਕਬੱਡੀ", "football", "ਫੁੱਟਬਾਲ", "online", "ਆਨਲਾਈਨ", "mobile", "ਮੋਬਾਈਲ", "phone", "ਫ਼ੋਨ",
                "internet", "ਇੰਟਰਨੈੱਟ", "app", "ਐਪ", "visa", "ਵੀਜ਼ਾ", "pr", "ਪੀ ਆਰ", "study", "ਸਟੱਡੀ", "permit", "ਪਰਮਿਟ",
                "the", "ਦਿ", "of", "ਆਫ਼", "and", "ਐਂਡ", "for", "ਫ਼ਾਰ", "in", "ਇਨ", "to", "ਟੂ", "vs", "ਬਨਾਮ", "ind", "ਇੰਡੀਆ",
                "nz", "ਨਿਊਜ਼ੀਲੈਂਡ", "ipl", "ਆਈ ਪੀ ਐੱਲ", "bcci", "ਬੀ ਸੀ ਸੀ ਆਈ", "ai", "ਏ ਆਈ", "gst", "ਜੀ ਐੱਸ ਟੀ",
                "emi", "ਈ ਐੱਮ ਆਈ", "lpg", "ਐੱਲ ਪੀ ਜੀ", "cm", "ਸੀ ਐੱਮ", "pm", "ਪੀ ਐੱਮ", "mla", "ਐੱਮ ਐੱਲ ਏ", "mp", "ਐੱਮ ਪੀ"};
        for (int i = 0; i + 1 < pairs.length; i += 2) WORDS.put(pairs[i], pairs[i + 1]);
    }

    /** A word in Gurmukhi: from the list, else spelled out letter by letter (short capitals), else sounded out. */
    static String word(String w) {
        String low = w.toLowerCase(Locale.ROOT);
        String known = WORDS.get(low);
        if (known != null) return known;
        if (w.length() <= 4 && w.equals(w.toUpperCase(Locale.ROOT)) && w.length() >= 1) return spell(w);
        return soundOut(low);
    }

    private static final String[] LETTER = {"ਏ", "ਬੀ", "ਸੀ", "ਡੀ", "ਈ", "ਐੱਫ", "ਜੀ", "ਐੱਚ", "ਆਈ", "ਜੇ", "ਕੇ", "ਐੱਲ", "ਐੱਮ",
            "ਐੱਨ", "ਓ", "ਪੀ", "ਕਿਊ", "ਆਰ", "ਐੱਸ", "ਟੀ", "ਯੂ", "ਵੀ", "ਡਬਲਯੂ", "ਐਕਸ", "ਵਾਈ", "ਜ਼ੈੱਡ"};

    static String spell(String w) {
        StringBuilder sb = new StringBuilder();
        for (char ch : w.toUpperCase(Locale.ROOT).toCharArray())
            if (ch >= 'A' && ch <= 'Z') sb.append(LETTER[ch - 'A']).append(' ');
        return sb.toString().trim();
    }

    // sounding out: consonant groups and vowel groups, longest first
    private static final String[][] CONS = {{"sch", "ਸ਼"}, {"tch", "ਚ"}, {"sh", "ਸ਼"}, {"ch", "ਚ"}, {"th", "ਥ"}, {"ph", "ਫ਼"},
            {"kh", "ਖ"}, {"gh", "ਘ"}, {"bh", "ਭ"}, {"dh", "ਧ"}, {"ck", "ਕ"}, {"qu", "ਕਵ"}, {"wh", "ਵ"}, {"b", "ਬ"},
            {"c", "ਕ"}, {"d", "ਡ"}, {"f", "ਫ਼"}, {"g", "ਗ"}, {"h", "ਹ"}, {"j", "ਜ"}, {"k", "ਕ"}, {"l", "ਲ"}, {"m", "ਮ"},
            {"n", "ਨ"}, {"p", "ਪ"}, {"q", "ਕ"}, {"r", "ਰ"}, {"s", "ਸ"}, {"t", "ਟ"}, {"v", "ਵ"}, {"w", "ਵ"},
            {"x", "ਕਸ"}, {"y", "ਯ"}, {"z", "ਜ਼"}};
    /** vowel group → {sign after a consonant, letter at a word's start} */
    private static final String[][] VOW = {{"ee", "ੀ", "ਈ"}, {"ea", "ੀ", "ਈ"}, {"oo", "ੂ", "ਊ"}, {"ai", "ੇ", "ਏ"},
            {"ay", "ੇ", "ਏ"}, {"au", "ੌ", "ਔ"}, {"aw", "ੌ", "ਔ"}, {"ou", "ੌ", "ਔ"}, {"ow", "ੋ", "ਓ"}, {"oa", "ੋ", "ਓ"},
            {"ie", "ੀ", "ਈ"}, {"a", "ਾ", "ਅ"}, {"e", "ੇ", "ਏ"}, {"i", "ਿ", "ਇ"}, {"o", "ੋ", "ਓ"}, {"u", "ੁ", "ਉ"}};

    static String soundOut(String w) {
        StringBuilder sb = new StringBuilder();
        int i = 0;
        boolean afterCons = false;
        while (i < w.length()) {
            // a final silent "e" ("make", "late")
            if (i == w.length() - 1 && w.charAt(i) == 'e' && w.length() > 3 && afterCons) break;
            // a final "y" sounds like ee ("party")
            if (i == w.length() - 1 && w.charAt(i) == 'y' && afterCons) { sb.append("ੀ"); break; }
            String[] v = match(VOW, w, i);
            if (v != null) {
                boolean last = i + v[0].length() == w.length();
                String sign = afterCons ? v[1] : v[2];
                if (last && v[0].equals("i")) sign = afterCons ? "ੀ" : "ਈ";
                if (last && v[0].equals("a")) sign = afterCons ? "ਾ" : "ਆ";
                sb.append(sign);
                i += v[0].length();
                afterCons = false;
                continue;
            }
            String[] c = match(CONS, w, i);
            if (c != null) {
                String g = c[1];
                // soft c and g before e, i, y
                if (c[0].equals("c") && i + 1 < w.length() && "eiy".indexOf(w.charAt(i + 1)) >= 0) g = "ਸ";
                if (c[0].equals("g") && i + 1 < w.length() && "ei".indexOf(w.charAt(i + 1)) >= 0) g = "ਜ";
                sb.append(g);
                i += c[0].length();
                afterCons = true;
                continue;
            }
            i++; // anything else is left out
        }
        return sb.toString();
    }

    private static String[] match(String[][] table, String w, int i) {
        for (String[] t : table) if (w.startsWith(t[0], i)) return t;
        return null;
    }
}
