package com.arpanjot.punjabinews;

import android.content.Context;

import org.json.JSONObject;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * 💰 ਪੈਸਾ: today's money numbers (Sensex, Nifty, the dollar, gold, crude oil) and the money news sorted into
 * what touches the reader: their pocket, farming and mandis, the markets, and business and the economy.
 */
final class Money {
    private Money() {}

    // ---------------------------------------------------------------- the day's numbers

    /** {symbol, Punjabi name, English name} (Yahoo Finance's public chart data). */
    private static final String[][] SYMS = {
            {"^BSESN", "ਸੈਂਸੈਕਸ", "Sensex"}, {"^NSEI", "ਨਿਫ਼ਟੀ", "Nifty"}, {"INR=X", "ਡਾਲਰ", "Dollar"},
            {"GC=F", "ਸੋਨਾ", "Gold"}, {"BZ=F", "ਕੱਚਾ ਤੇਲ", "Crude oil"}};

    /** The numbers line last fetched ("" before the first). */
    static String line(Context c) { return Ui.prefs(c).getString("markets", ""); }

    /** When the numbers were fetched. */
    static long at(Context c) { return Ui.prefs(c).getLong("marketsAt", 0); }

    static boolean due(Context c) { return System.currentTimeMillis() - at(c) > 10 * 60_000L; }

    /** Fetches the numbers (network: off the main thread). True when the line changed. */
    static boolean fetch(Context c) {
        double[] price = new double[SYMS.length], prev = new double[SYMS.length];
        int got = 0;
        for (int i = 0; i < SYMS.length; i++) {
            try {
                String s = Http.text("https://query1.finance.yahoo.com/v8/finance/chart/"
                        + java.net.URLEncoder.encode(SYMS[i][0], "UTF-8") + "?range=1d&interval=1d", 300_000);
                JSONObject m = new JSONObject(s).getJSONObject("chart").getJSONArray("result").getJSONObject(0).getJSONObject("meta");
                price[i] = m.getDouble("regularMarketPrice");
                prev[i] = m.optDouble("chartPreviousClose", price[i]);
                got++;
            } catch (Exception ignored) { }
        }
        if (got == 0) return false;
        java.text.NumberFormat whole = java.text.NumberFormat.getIntegerInstance(new Locale("en", "IN"));
        StringBuilder b = new StringBuilder();
        double usd = price[2];
        for (int i = 0; i < SYMS.length; i++) {
            if (price[i] <= 0) continue;
            String name = Ui.en ? SYMS[i][2] : SYMS[i][1], value;
            if (i == 2) value = String.format(Locale.US, "₹%.2f", price[i]);
            else if (i == 3) value = usd > 0 ? "₹" + whole.format(price[i] * usd / 31.1035 * 10) + (Ui.en ? "/10g*" : "/10 ਗ੍ਰਾਮ*")
                    : String.format(Locale.US, "$%.0f/oz", price[i]);
            else if (i == 4) value = String.format(Locale.US, "$%.1f", price[i]) + (Ui.en ? "/barrel" : "/ਬੈਰਲ");
            else value = whole.format(price[i]);
            double ch = prev[i] > 0 ? (price[i] - prev[i]) / prev[i] * 100 : 0;
            String arrow = Math.abs(ch) < 0.05 ? "" : (ch > 0 ? "  ▲" : "  ▼") + String.format(Locale.US, "%.1f%%", Math.abs(ch));
            if (b.length() > 0) b.append("\n");
            b.append(name).append("   ").append(value).append(arrow);
        }
        b.append("\n").append(Ui.en ? "* gold: world price in rupees, before Indian duty and GST"
                : "* ਸੋਨਾ: ਦੁਨੀਆ ਦਾ ਭਾਅ ਰੁਪਏ ਵਿੱਚ, ਭਾਰਤ ਦੇ ਟੈਕਸ ਤੋਂ ਪਹਿਲਾਂ");
        String line = b.toString();
        boolean changed = !line.equals(line(c));
        Ui.prefs(c).edit().putString("markets", line).putLong("marketsAt", System.currentTimeMillis()).apply();
        return changed;
    }

    // ---------------------------------------------------------------- the news, by what it touches

    static final int POCKET = 0, FARM = 1, MARKETS = 2, ECONOMY = 3;

    static String title(int group) {
        switch (group) {
            case POCKET: return Ui.L("👛 ਤੁਹਾਡੀ ਜੇਬ · ਭਾਅ, ਟੈਕਸ, ਕਰਜ਼ੇ, ਬੱਚਤ");
            case FARM: return Ui.L("🌾 ਕਿਸਾਨ ਤੇ ਮੰਡੀ");
            case MARKETS: return Ui.L("📈 ਬਾਜ਼ਾਰ · ਸ਼ੇਅਰ, ਰੁਪਿਆ, ਸੋਨਾ");
            default: return Ui.L("🏭 ਕਾਰੋਬਾਰ ਤੇ ਅਰਥਚਾਰਾ");
        }
    }

    private static final Pattern POCKET_W = Pattern.compile(
            "\\b(gst|income tax|tax slab|itr|tds|emi|home loan|loan rate|interest rate|repo|rbi policy|inflation|price rise|"
            + "petrol|diesel|lpg|cng|fuel price|electricity tariff|toll|salary|wage|pf|epfo|pension|nps|insurance|premium|"
            + "fixed deposit|\\bfd\\b|savings|post office|ppf|upi|bank charge|credit card|atm|rent|medicine price|cheaper|costlier)"
            + "|ਜੀਐਸਟੀ|ਟੈਕਸ|ਕਰਜ਼|ਵਿਆਜ|ਮਹਿੰਗਾਈ|ਪੈਟਰੋਲ|ਡੀਜ਼ਲ|ਸਿਲੰਡਰ|ਤਨਖ਼ਾਹ|ਤਨਖਾਹ|ਪੈਨਸ਼ਨ|ਬੀਮਾ|ਬੱਚਤ|ਸਸਤ|ਮਹਿੰਗ|ਬਿਜਲੀ ਦਰ",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern FARM_W = Pattern.compile(
            "\\b(msp|mandi|farmer|farm|agri|crop|kharif|rabi|wheat|paddy|rice|basmati|cotton|sugarcane|procurement|fci|"
            + "fertili[sz]er|urea|dap|monsoon|onion|potato|tomato|milk|dairy|fisheries)"
            + "|ਕਿਸਾਨ|ਮੰਡੀ|ਫ਼ਸਲ|ਫਸਲ|ਕਣਕ|ਝੋਨ|ਖ਼ਰੀਦ|ਖਰੀਦ|ਖਾਦ|ਦੁੱਧ|ਗੰਨ|ਕਪਾਹ",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern MARKET_W = Pattern.compile(
            "\\b(sensex|nifty|stock|share|shares|market|ipo|mutual fund|\\bsip\\b|rupee|dollar|forex|gold|silver|crude|"
            + "bitcoin|crypto|bond|yield|fpi|fii|sebi)"
            + "|ਸੈਂਸੈਕਸ|ਨਿਫ਼ਟੀ|ਨਿਫਟੀ|ਸ਼ੇਅਰ|ਬਾਜ਼ਾਰ|ਰੁਪਿਆ|ਰੁਪਏ ਦੀ ਕੀਮਤ|ਡਾਲਰ|ਸੋਨ|ਚਾਂਦੀ",
            Pattern.CASE_INSENSITIVE);

    /** The group a money story belongs to (by its own English words when it has them, else its Punjabi). */
    static int group(NewsItem n) {
        String t = (n.enTitle != null ? n.enTitle : n.title) + " " + (n.enSummary != null ? n.enSummary : n.summary == null ? "" : n.summary)
                + " " + n.title;
        String head = (n.enTitle != null ? n.enTitle : n.title) + " " + n.title;
        if (POCKET_W.matcher(head).find()) return POCKET;
        if (FARM_W.matcher(head).find()) return FARM;
        if (MARKET_W.matcher(head).find()) return MARKETS;
        if (POCKET_W.matcher(t).find()) return POCKET;
        if (FARM_W.matcher(t).find()) return FARM;
        if (MARKET_W.matcher(t).find()) return MARKETS;
        return ECONOMY;
    }
}
