package com.arpanjot.punjabinews;

/** Numbers as Punjabi words, in the Indian way: ਹਜ਼ਾਰ, ਲੱਖ, ਕਰੋੜ. */
final class Numbers {
    private Numbers() {}

    /** 0–99: Punjabi has its own word for each. */
    private static final String[] UPTO99 = (
            "ਸਿਫ਼ਰ ਇੱਕ ਦੋ ਤਿੰਨ ਚਾਰ ਪੰਜ ਛੇ ਸੱਤ ਅੱਠ ਨੌਂ ਦਸ ਗਿਆਰਾਂ ਬਾਰਾਂ ਤੇਰਾਂ ਚੌਦਾਂ ਪੰਦਰਾਂ ਸੋਲਾਂ ਸਤਾਰਾਂ ਅਠਾਰਾਂ ਉੱਨੀ "
                    + "ਵੀਹ ਇੱਕੀ ਬਾਈ ਤੇਈ ਚੌਵੀ ਪੱਚੀ ਛੱਬੀ ਸਤਾਈ ਅਠਾਈ ਉਨੱਤੀ ਤੀਹ ਇਕੱਤੀ ਬੱਤੀ ਤੇਤੀ ਚੌਂਤੀ ਪੈਂਤੀ ਛੱਤੀ ਸੈਂਤੀ ਅਠੱਤੀ ਉਨਤਾਲੀ "
                    + "ਚਾਲੀ ਇਕਤਾਲੀ ਬਿਆਲੀ ਤਰਤਾਲੀ ਚੁਤਾਲੀ ਪੰਤਾਲੀ ਛਿਆਲੀ ਸੰਤਾਲੀ ਅਠਤਾਲੀ ਉਨੰਜਾ ਪੰਜਾਹ ਇਕਵੰਜਾ ਬਵੰਜਾ ਤਰਵੰਜਾ ਚੁਰੰਜਾ "
                    + "ਪਚਵੰਜਾ ਛਪੰਜਾ ਸਤਵੰਜਾ ਅਠਵੰਜਾ ਉਨਾਠ ਸੱਠ ਇਕਾਹਠ ਬਾਹਠ ਤਰੇਹਠ ਚੌਂਹਠ ਪੈਂਹਠ ਛਿਆਹਠ ਸਤਾਹਠ ਅਠਾਹਠ ਉਨੱਤਰ ਸੱਤਰ "
                    + "ਇਕੱਹਤਰ ਬਹੱਤਰ ਤਹੱਤਰ ਚੌਹੱਤਰ ਪੰਜੱਤਰ ਛਿਹੱਤਰ ਸਤੱਤਰ ਅਠੱਤਰ ਉਨਾਸੀ ਅੱਸੀ ਇਕਾਸੀ ਬਿਆਸੀ ਤਿਰਾਸੀ ਚੁਰਾਸੀ ਪਚਾਸੀ "
                    + "ਛਿਆਸੀ ਸਤਾਸੀ ਅਠਾਸੀ ਉਨੱਨਵੇਂ ਨੱਬੇ ਇਕਾਨਵੇਂ ਬਾਨਵੇਂ ਤਰਾਨਵੇਂ ਚੁਰਾਨਵੇਂ ਪਚਾਨਵੇਂ ਛਿਆਨਵੇਂ ਸਤਾਨਵੇਂ ਅਠਾਨਵੇਂ ਨੜਿੰਨਵੇਂ")
            .split(" ");

    static String words(long n) {
        if (n < 0) return "ਮਾਈਨਸ " + words(-n);
        if (n < 100) return UPTO99[(int) n];
        StringBuilder sb = new StringBuilder();
        long crore = n / 10_000_000L;
        if (crore > 0) { sb.append(words(crore)).append(" ਕਰੋੜ "); n %= 10_000_000L; }
        long lakh = n / 100_000L;
        if (lakh > 0) { sb.append(words(lakh)).append(" ਲੱਖ "); n %= 100_000L; }
        long thousand = n / 1000;
        if (thousand > 0) { sb.append(words(thousand)).append(" ਹਜ਼ਾਰ "); n %= 1000; }
        long hundred = n / 100;
        if (hundred > 0) { sb.append(words(hundred)).append(" ਸੌ "); n %= 100; }
        if (n > 0) sb.append(UPTO99[(int) n]);
        return sb.toString().trim();
    }

    /** Digit by digit ("0012" → "ਸਿਫ਼ਰ ਸਿਫ਼ਰ ਇੱਕ ਦੋ"). */
    static String digits(String s) {
        StringBuilder sb = new StringBuilder();
        for (char ch : s.toCharArray()) if (ch >= '0' && ch <= '9') sb.append(UPTO99[ch - '0']).append(' ');
        return sb.toString().trim();
    }
}
