package com.arpanjot.punjabinews;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.Calendar;

/** Shared helpers: font size setting and Punjabi dates. */
final class Ui {
    private Ui() {}

    static final float[] SCALES = {0.7f, 0.8f, 0.9f, 1.0f, 1.15f, 1.3f, 1.5f, 1.75f};
    private static final int DEFAULT_SCALE = 4;

    private static final String[] MONTHS = {"ਜਨਵਰੀ", "ਫ਼ਰਵਰੀ", "ਮਾਰਚ", "ਅਪ੍ਰੈਲ", "ਮਈ", "ਜੂਨ",
            "ਜੁਲਾਈ", "ਅਗਸਤ", "ਸਤੰਬਰ", "ਅਕਤੂਬਰ", "ਨਵੰਬਰ", "ਦਸੰਬਰ"};
    private static final String[] DAYS = {"ਐਤਵਾਰ", "ਸੋਮਵਾਰ", "ਮੰਗਲਵਾਰ", "ਬੁੱਧਵਾਰ", "ਵੀਰਵਾਰ",
            "ਸ਼ੁੱਕਰਵਾਰ", "ਸ਼ਨਿੱਚਰਵਾਰ"};

    // ---------------------------------------------------------------- language (ਪੰਜਾਬੀ or English)

    /** English mode: the app's own words and the news in English (⚙ → Language). */
    static volatile boolean en;

    /** Read once when the app starts (App); a change restarts the app. */
    static void initLang(Context c) {
        en = "en".equals(prefs(c).getString("lang", "pa"));
        look = Math.max(0, Math.min(LOOKS.length - 1, prefs(c).getInt("look", 0)));
    }

    // ---------------------------------------------------------------- the look (⚙ → ਦਿੱਖ): colours, corners and letters

    /** 0 ਕੇਸਰੀ, 1 ਅਖ਼ਬਾਰ, 2 ਫੁਲਕਾਰੀ, 3 ਰੇਡੀਓ ਰਾਤ, 4 ਵੱਡਾ ਤੇ ਸਾਫ਼. */
    static volatile int look;
    static final int[] LOOKS = {R.style.AppTheme, R.style.Look_Akhbar, R.style.Look_Phulkari, R.style.Look_Radio, R.style.Look_Vadda};
    static final String[] LOOK_NAMES = {"ਕੇਸਰੀ", "ਅਖ਼ਬਾਰ", "ਫੁਲਕਾਰੀ", "ਰੇਡੀਓ ਰਾਤ", "ਵੱਡਾ ਤੇ ਸਾਫ਼"};
    private static final int[][] LOOK_FONTS = {
            {R.font.mukta_mahee_regular, R.font.mukta_mahee_bold},
            {R.font.noto_serif_gurmukhi_regular, R.font.noto_serif_gurmukhi_bold},
            {R.font.baloo_paaji_regular, R.font.baloo_paaji_bold},
            {R.font.anek_gurmukhi_regular, R.font.anek_gurmukhi_bold},
            {R.font.mukta_mahee_regular, R.font.mukta_mahee_bold}};

    /** Every screen calls this before super.onCreate. */
    static void applyLook(android.app.Activity a) { a.setTheme(LOOKS[look]); }

    /** Saves the look and starts the app again in it (like a language change). */
    static void setLook(android.app.Activity a, int k) {
        if (k == look) return;
        prefs(a).edit().putInt("look", k).commit();
        android.content.Intent i = a.getPackageManager().getLaunchIntentForPackage(a.getPackageName());
        if (i != null) {
            i.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK | android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK);
            a.startActivity(i);
        }
        Runtime.getRuntime().exit(0);
    }

    static boolean langChosen(Context c) { return prefs(c).contains("lang"); }

    /** The app's own words: the Punjabi as written in the code, or its English in English mode. */
    static String L(String pa) {
        if (!en || pa == null) return pa;
        String e = Lang.EN.get(pa);
        if (e != null) return e;
        if (pa.contains(" · ")) { // "ਦ ਹਿੰਦੂ · ਖੇਡਾਂ": part by part
            StringBuilder b = new StringBuilder();
            for (String part : pa.split(" · ", -1)) {
                if (b.length() > 0) b.append(" · ");
                String x = Lang.EN.get(part.trim());
                b.append(x != null ? x : part);
            }
            return b.toString();
        }
        return pa;
    }

    /** The screen's own resources (layout texts) in the chosen language. */
    static Context withLang(Context base) {
        android.content.res.Configuration cfg = new android.content.res.Configuration(base.getResources().getConfiguration());
        cfg.setLocale(en ? java.util.Locale.ENGLISH : new java.util.Locale("pa", "IN"));
        return base.createConfigurationContext(cfg);
    }

    /** Saves the language and starts the app again in it. */
    static void setLang(android.app.Activity a, boolean english) {
        prefs(a).edit().putString("lang", english ? "en" : "pa").commit();
        if (english == en) return;
        android.content.Intent i = a.getPackageManager().getLaunchIntentForPackage(a.getPackageName());
        if (i != null) {
            i.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK | android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK);
            a.startActivity(i);
        }
        Runtime.getRuntime().exit(0); // statics (tab names, the dictionary's choice) are read again
    }

    /** First start: ਪੰਜਾਬੀ or English? */
    static void askLang(android.app.Activity a) {
        if (langChosen(a)) return;
        new android.app.AlertDialog.Builder(a)
                .setTitle("ਭਾਸ਼ਾ ਚੁਣੋ · Choose language")
                .setMessage("ਖ਼ਬਰਾਂ ਕਿਸ ਭਾਸ਼ਾ ਵਿੱਚ ਪੜ੍ਹਨੀਆਂ ਤੇ ਸੁਣਨੀਆਂ ਹਨ?\nWhich language would you like the news in?\n\n"
                        + "(ਬਾਅਦ ਵਿੱਚ ⚙ ਤੋਂ ਬਦਲ ਸਕਦੇ ਹੋ · You can change it later in ⚙)")
                .setCancelable(false)
                .setPositiveButton("ਪੰਜਾਬੀ", (d, w) -> setLang(a, false))
                .setNegativeButton("English", (d, w) -> setLang(a, true))
                .show();
    }

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("settings", Context.MODE_PRIVATE);
    }

    static int scaleIndex(Context c) {
        int i = prefs(c).getInt("scale", DEFAULT_SCALE);
        return Math.max(0, Math.min(SCALES.length - 1, i));
    }

    static float scale(Context c) { // a TV is read from further away; the ਵੱਡਾ ਤੇ ਸਾਫ਼ look is a quarter bigger
        return SCALES[scaleIndex(c)] * (tv(c) ? 1.12f : 1f) * (look == 4 ? 1.25f : 1f);
    }

    /** Changes the font size one step. Returns false when already at the end. */
    static boolean stepScale(Context c, int delta) {
        int i = scaleIndex(c), j = Math.max(0, Math.min(SCALES.length - 1, i + delta));
        if (i == j) {
            android.widget.Toast.makeText(c, delta < 0 ? L("ਅੱਖਰ ਇਸ ਤੋਂ ਛੋਟੇ ਨਹੀਂ ਹੋ ਸਕਦੇ") : L("ਅੱਖਰ ਇਸ ਤੋਂ ਵੱਡੇ ਨਹੀਂ ਹੋ ਸਕਦੇ"),
                    android.widget.Toast.LENGTH_SHORT).show();
            return false;
        }
        prefs(c).edit().putInt("scale", j).apply();
        return true;
    }

    /** TV: one item of the section list on the left (saffron when it is the section shown; framed under the remote). */
    static android.widget.TextView railItem(android.app.Activity a, String text, boolean on, android.view.View.OnClickListener click) {
        float d = a.getResources().getDisplayMetrics().density;
        android.widget.TextView t = new android.widget.TextView(a);
        icons(t, text);
        t.setTextSize(18);
        t.setTextColor(on ? a.getColor(R.color.on_accent) : a.getColor(R.color.text));
        face(t, android.graphics.Typeface.BOLD);
        t.setBackgroundResource(on ? R.drawable.rail_on : R.drawable.rail_item);
        t.setPadding((int) (16 * d), (int) (7 * d), (int) (12 * d), (int) (9 * d));
        android.widget.LinearLayout.LayoutParams lp = new android.widget.LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = (int) (4 * d);
        t.setLayoutParams(lp);
        t.setFocusable(true);
        t.setClickable(true);
        t.setOnClickListener(click);
        return t;
    }

    /** Once, after the new look came: where things are now (a TV: its own words), in big letters. */
    static void newLookTip(android.app.Activity a) {
        if (prefs(a).getBoolean("tipNewLook", false)) return;
        prefs(a).edit().putBoolean("tipNewLook", true).apply();
        String msg = tv(a)
                ? L("• ਖੱਬੇ ਪਾਸੇ ਦੀ ਸੂਚੀ: ਸਾਰੇ ਹਿੱਸੇ, ਅੱਖਰਾਂ ਦਾ ਆਕਾਰ (Aa) ਤੇ ਸੈਟਿੰਗਾਂ। ਰਿਮੋਟ ਦਾ ← ਬਟਨ ਉੱਥੇ ਲੈ ਜਾਂਦਾ ਹੈ।\n\n• ਰਿਮੋਟ ਦਾ ▶⏸ ਬਟਨ ਖ਼ਬਰਨਾਮਾ ਸ਼ੁਰੂ ਕਰਦਾ ਹੈ।\n\n• ਪਿੱਛੇ ਵਾਲਾ ਬਟਨ ਪਹਿਲਾਂ ਖੱਬੀ ਸੂਚੀ ਤੇ ਲੈ ਜਾਂਦਾ ਹੈ।")
                : L("• Aa: ਅੱਖਰ ਵੱਡੇ-ਛੋਟੇ, ਪੜ੍ਹਨ ਦੀ ਰਫ਼ਤਾਰ ਤੇ ਭਾਸ਼ਾ।\n\n• ⋮: ਲਾਈਵ ਟੀਵੀ ਤੇ ਸੈਟਿੰਗਾਂ।\n\n• ਉੱਪਰ ਵੱਡਾ ਕਾਰਡ: ਅੱਜ ਦਾ ਖ਼ਬਰਨਾਮਾ ਸੁਣੋ।\n\n• 👍 👎: ਪੂਰੀ ਖ਼ਬਰ ਖੋਲ੍ਹ ਕੇ, ਸੁਣੋ ਵਾਲੇ ਬਟਨ ਦੇ ਹੇਠਾਂ।");
        android.app.AlertDialog d = new android.app.AlertDialog.Builder(a)
                .setTitle(L("ਐਪ ਦਾ ਨਵਾਂ ਰੂਪ"))
                .setMessage(msg)
                .setPositiveButton(L("ਠੀਕ ਹੈ"), null)
                .show();
        android.widget.TextView m = d.findViewById(android.R.id.message);
        if (m != null) { m.setTextSize(19); m.setLineSpacing(0, 1.15f); }
    }

    // ---------------------------------------------------------------- the Aa panel (news list and story page)

    /** The Aa panel at the bottom: letter size (with a preview), reading speed and language. */
    static void aaPanel(android.app.Activity a, java.util.function.IntConsumer size, java.util.function.IntConsumer speed,
                        java.util.function.Supplier<String> rateText) {
        float d = a.getResources().getDisplayMetrics().density;
        android.app.Dialog dlg = new android.app.Dialog(a);
        android.widget.LinearLayout box = new android.widget.LinearLayout(a);
        box.setOrientation(android.widget.LinearLayout.VERTICAL);
        box.setBackgroundResource(R.drawable.card_bg);
        int p = (int) (18 * d);
        box.setPadding(p, p, p, p);

        android.widget.TextView title = text(a, L("ਅੱਖਰ ਤੇ ਆਵਾਜ਼"), 20, true);
        box.addView(title);
        android.widget.TextView prev = text(a, L("ਖ਼ਬਰਾਂ ਇਸ ਆਕਾਰ ਦੇ ਅੱਖਰਾਂ ਵਿੱਚ ਦਿਸਣਗੀਆਂ"), 22 * scale(a), true);
        prev.setBackgroundColor(a.getColor(R.color.bg));
        prev.setPadding(p * 2 / 3, p / 2, p * 2 / 3, p * 2 / 3);
        android.widget.LinearLayout.LayoutParams pl = new android.widget.LinearLayout.LayoutParams(-1, -2);
        pl.setMargins(0, p / 2, 0, p);
        box.addView(prev, pl);

        android.widget.TextView dots = text(a, "", 18, true), rate = text(a, rateText.get(), 18, true);
        dots.setTextColor(a.getColor(R.color.accent));
        Runnable sizeShown = () -> {
            StringBuilder b = new StringBuilder();
            for (int i = 0; i < SCALES.length; i++) b.append(i <= scaleIndex(a) ? "●" : "○");
            dots.setText(b);
            prev.setTextSize(22 * scale(a));
        };
        sizeShown.run();
        box.addView(aaRow(a, L("ਅੱਖਰ"), a.getString(R.string.smaller), dots, a.getString(R.string.bigger),
                () -> { size.accept(-1); sizeShown.run(); }, () -> { size.accept(1); sizeShown.run(); }));
        box.addView(aaRow(a, L("ਰਫ਼ਤਾਰ"), "−", rate, "+",
                () -> { speed.accept(-1); rate.setText(rateText.get()); }, () -> { speed.accept(1); rate.setText(rateText.get()); }));

        android.widget.LinearLayout langs = aaRow(a, L("ਭਾਸ਼ਾ"), null, null, null, null, null);
        for (boolean english : new boolean[]{false, true}) {
            android.widget.TextView b = text(a, english ? "English" : "ਪੰਜਾਬੀ", 17, true);
            b.setGravity(android.view.Gravity.CENTER);
            boolean on = english == Ui.en;
            b.setBackgroundResource(on ? R.drawable.tab_on : R.drawable.btn_outline);
            if (on) b.setTextColor(a.getColor(R.color.on_accent));
            b.setOnClickListener(v -> {
                if (english == Ui.en) return;
                android.widget.Toast.makeText(a, english ? "Switching to English…" : "ਪੰਜਾਬੀ…", android.widget.Toast.LENGTH_SHORT).show();
                v.postDelayed(() -> setLang(a, english), 350);
            });
            android.widget.LinearLayout.LayoutParams bl = new android.widget.LinearLayout.LayoutParams(0, (int) (48 * d), 1);
            bl.setMarginStart((int) (8 * d));
            langs.addView(b, bl);
        }
        box.addView(langs);

        dlg.setContentView(box);
        android.view.Window w = dlg.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0));
            w.setGravity(android.view.Gravity.BOTTOM);
            w.setLayout(Math.min(a.getResources().getDisplayMetrics().widthPixels, (int) (520 * d)), android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        dlg.show();
    }

    /** One row of the Aa panel: its name, then − value + (or nothing, for the caller to fill). */
    private static android.widget.LinearLayout aaRow(android.app.Activity a, String name, String minus, android.widget.TextView value, String plus, Runnable less, Runnable moreR) {
        float d = a.getResources().getDisplayMetrics().density;
        android.widget.LinearLayout row = new android.widget.LinearLayout(a);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        row.setPadding(0, (int) (6 * d), 0, (int) (6 * d));
        android.widget.TextView n = text(a, name, 17, false);
        row.addView(n, new android.widget.LinearLayout.LayoutParams((int) (84 * d), -2));
        if (minus == null) return row;
        row.addView(aaBtn(a, minus, less), new android.widget.LinearLayout.LayoutParams((int) (56 * d), (int) (48 * d)));
        value.setGravity(android.view.Gravity.CENTER);
        row.addView(value, new android.widget.LinearLayout.LayoutParams(0, -2, 1));
        row.addView(aaBtn(a, plus, moreR), new android.widget.LinearLayout.LayoutParams((int) (56 * d), (int) (48 * d)));
        return row;
    }

    private static android.widget.TextView aaBtn(android.app.Activity a, String label, Runnable r) {
        android.widget.TextView b = text(a, label, 20, true);
        b.setGravity(android.view.Gravity.CENTER);
        b.setBackgroundResource(R.drawable.btn_outline);
        b.setOnClickListener(v -> r.run());
        return b;
    }

    private static android.widget.TextView text(android.app.Activity a, String s, float sp, boolean bold) {
        android.widget.TextView t = new android.widget.TextView(a);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(a.getColor(R.color.text));
        face(t, bold ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
        return t;
    }

    // ---------------------------------------------------------------- typeface and icons

    private static android.graphics.Typeface regular, bold;

    /** The look's typeface (Mukta Mahee in ਕੇਸਰੀ) in normal or bold — use instead of setTypeface(null, style). */
    static void face(android.widget.TextView t, int style) {
        if (regular == null) {
            try {
                regular = t.getResources().getFont(LOOK_FONTS[look][0]);
                bold = t.getResources().getFont(LOOK_FONTS[look][1]);
            } catch (Exception e) {
                regular = android.graphics.Typeface.DEFAULT;
                bold = android.graphics.Typeface.DEFAULT_BOLD;
            }
        }
        t.setTypeface((style & android.graphics.Typeface.BOLD) != 0 ? bold : regular);
    }

    /** Symbols used in the app's texts, and the drawn icon shown in place of each. */
    private static final Object[][] ICONS = {
            {"▶", R.drawable.ic_play}, {"⏸", R.drawable.ic_pause}, {"⏹", R.drawable.ic_stop},
            {"⏭", R.drawable.ic_next}, {"⏮", R.drawable.ic_prev}, {"⏪", R.drawable.ic_rewind},
            {"⏩", R.drawable.ic_forward}, {"🔊", R.drawable.ic_volume}, {"⭐", R.drawable.ic_star},
            {"📋", R.drawable.ic_list}, {"📅", R.drawable.ic_calendar}, {"📻", R.drawable.ic_radio},
            {"📺", R.drawable.ic_tv}, {"✓", R.drawable.ic_check}, {"🌙", R.drawable.ic_moon},
            {"🔬", R.drawable.ic_science}, {"🌍", R.drawable.ic_globe}, {"🏏", R.drawable.ic_trophy},
            {"🗳", R.drawable.ic_pillars}, {"🌼", R.drawable.ic_heart}, {"🇮🇳", R.drawable.ic_flag},
            {"🎁", R.drawable.ic_gift}, {"✕", R.drawable.ic_close},
            {"👍", R.drawable.ic_thumb_up}, {"👎", R.drawable.ic_thumb_down}};

    /**
     * The text with its symbols (▶ 🔊 📅 …) drawn as the app's own icons, in the colour and size of the text
     * around them — emoji look different on every phone.
     */
    static CharSequence icons(Context c, CharSequence text) {
        if (text == null) return null;
        android.text.SpannableStringBuilder sb = new android.text.SpannableStringBuilder(text);
        if (sb.length() <= 3) { sb.insert(0, "\u200A"); sb.append("\u200A"); }
        for (Object[] ic : ICONS) {
            String sym = (String) ic[0];
            int from = 0;
            while (true) {
                int i = android.text.TextUtils.indexOf(sb, sym, from);
                if (i < 0) break;
                int end = i + sym.length();
                if (end < sb.length() && sb.charAt(end) == '️') end++; // "show as emoji" mark
                sb.setSpan(new IconSpan(c.getDrawable((Integer) ic[1]).mutate()), i, end,
                        android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                from = end;
            }
        }
        return sb;
    }

    /** Sets a text view's text with its symbols drawn as icons. */
    static void icons(android.widget.TextView t, CharSequence text) { t.setText(icons(t.getContext(), text)); }

    /** One icon inside a line of text: as tall as the letters, centred on the line, in the text's colour. */
    private static final class IconSpan extends android.text.style.ReplacementSpan {
        private final android.graphics.drawable.Drawable d;
        IconSpan(android.graphics.drawable.Drawable d) { this.d = d; }

        private static int size(android.graphics.Paint p) { return Math.round(p.getTextSize() * 1.15f); }

        @Override public int getSize(android.graphics.Paint p, CharSequence t, int s, int e, android.graphics.Paint.FontMetricsInt fm) {
            return size(p);
        }

        @Override public void draw(android.graphics.Canvas cv, CharSequence t, int s, int e, float x, int top, int y,
                                   int bottom, android.graphics.Paint p) {
            int sz = size(p);
            android.graphics.Paint.FontMetrics fm = p.getFontMetrics();
            float mid = y + (fm.ascent + fm.descent) / 2f; // middle of the letters
            int l = Math.round(x), tp = Math.round(mid - sz / 2f);
            d.setBounds(l, tp, l + sz, tp + sz);
            d.setTint(p.getColor());
            d.draw(cv);
        }
    }

    // ---------------------------------------------------------------- stories already opened

    private static java.util.Set<String> readIds;

    private static java.util.Set<String> readSet(Context c) {
        if (readIds == null) readIds = new java.util.HashSet<>(prefs(c).getStringSet("read", new java.util.HashSet<>()));
        return readIds;
    }

    static boolean isRead(Context c, String id) { return readSet(c).contains(id); }

    /** When each story was read, so marks can be kept as long as the archive keeps the story (30 days). */
    private static SharedPreferences readTimes(Context c) { return c.getSharedPreferences("readat", Context.MODE_PRIVATE); }

    static void markRead(Context c, String id) {
        if (readSet(c).add(id)) {
            prefs(c).edit().putStringSet("read", new java.util.HashSet<>(readIds)).apply();
            readTimes(c).edit().putLong(id, System.currentTimeMillis()).apply();
        }
    }

    /**
     * Forgets read marks of stories that are gone: not in today's lists and read more than 30 days ago
     * (the archive's reach), so the list stays small but the archive still shows what was read.
     */
    static void keepReadOnly(Context c, java.util.Collection<String> ids) {
        java.util.Set<String> keep = new java.util.HashSet<>(ids);
        SharedPreferences times = readTimes(c);
        long cutoff = System.currentTimeMillis() - 30L * 86400000L;
        SharedPreferences.Editor ed = times.edit();
        boolean changed = false;
        for (java.util.Iterator<String> it = readSet(c).iterator(); it.hasNext(); ) {
            String id = it.next();
            if (keep.contains(id)) continue;
            long at = times.getLong(id, 0);
            if (at == 0) { ed.putLong(id, System.currentTimeMillis()); continue; } // read before times were kept
            if (at < cutoff) { it.remove(); ed.remove(id); changed = true; }
        }
        ed.apply();
        if (changed) prefs(c).edit().putStringSet("read", new java.util.HashSet<>(readIds)).apply();
    }

    /**
     * Android 13+ shows the app's notifications (the ਖ਼ਬਰਨਾਮਾ's controls, the AI download's progress) only after
     * asking once. Asks the first time it is needed.
     */
    static void askNotifications(android.app.Activity a) {
        if (android.os.Build.VERSION.SDK_INT < 33) return;
        if (a.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) == android.content.pm.PackageManager.PERMISSION_GRANTED) return;
        if (prefs(a).getBoolean("askedNotif", false)) return;
        prefs(a).edit().putBoolean("askedNotif", true).apply();
        a.requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, 7);
    }

    /** After 👍 / 👎: says what it does (nothing when a vote was taken back). */
    static void likedToast(Context c, int now) {
        if (now == 0) return;
        android.widget.Toast.makeText(c, now > 0 ? L("ਅਜਿਹੀਆਂ ਖ਼ਬਰਾਂ ਹੁਣ ਉੱਪਰ ਆਉਣਗੀਆਂ।") : L("ਅਜਿਹੀਆਂ ਖ਼ਬਰਾਂ ਹੁਣ ਹੇਠਾਂ ਜਾਣਗੀਆਂ।"),
                android.widget.Toast.LENGTH_SHORT).show();
    }

    /** Phones: upright. Tablets and TVs (7 inch and up): any way round, as the screen is held. */
    static void orient(android.app.Activity a) {
        if (tv(a)) { // a TV (a 1080p TV is only 540dp "small side": never locked upright like a phone)
            a.setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);
            return;
        }
        boolean big = a.getResources().getConfiguration().smallestScreenWidthDp >= 600;
        a.setRequestedOrientation(big ? android.content.pm.ActivityInfo.SCREEN_ORIENTATION_FULL_USER
                : android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
    }

    /**
     * On a wide screen (a tablet held sideways, a TV) the news stays one calm column of a comfortable reading
     * width, in the middle, instead of running across the whole screen.
     */
    static void readingWidth(android.view.View v, int maxDp) {
        float d = v.getResources().getDisplayMetrics().density;
        int w = v.getResources().getDisplayMetrics().widthPixels, max = (int) (maxDp * d);
        if (w <= max) return;
        int side = (w - max) / 2;
        v.setPadding(side, v.getPaddingTop(), side, v.getPaddingBottom());
        if (v instanceof android.view.ViewGroup) ((android.view.ViewGroup) v).setClipToPadding(false);
        v.setScrollBarStyle(android.view.View.SCROLLBARS_OUTSIDE_OVERLAY);
    }

    /**
     * TV only: a margin round the screen (some TVs cut the edges off) and an orange ring on whatever the remote
     * is on, on every button, tab and card of the screen. Phones and tablets are left as they are.
     */
    static void tvScreen(android.app.Activity a) {
        if (!tv(a)) return;
        float d = a.getResources().getDisplayMetrics().density;
        android.view.View content = a.findViewById(android.R.id.content);
        content.setPadding((int) (24 * d), (int) (14 * d), (int) (24 * d), (int) (14 * d));
        tvRing(a.getWindow().getDecorView());
    }

    /**
     * TV: a card with its own buttons (👍 👎 🔊 ਪੂਰੀ ਖ਼ਬਰ) is not itself a stop for the remote, so ◀ ▶ ▲ ▼ go
     * through its buttons; a row without buttons (a headline) stays one stop, opened with OK.
     */
    static void tvRow(android.view.View row) {
        if (row == null || !tv(row.getContext()) || !(row instanceof android.view.ViewGroup)) return;
        unstop((android.view.ViewGroup) row);
    }

    /** Any frame (the card itself, or a box inside it) holding buttons is passed over; its buttons are the stops. */
    private static void unstop(android.view.ViewGroup g) {
        if (hasClickable(g)) g.setFocusable(false);
        else if (g.isClickable()) g.setFocusable(true);
        for (int i = 0; i < g.getChildCount(); i++)
            if (g.getChildAt(i) instanceof android.view.ViewGroup) unstop((android.view.ViewGroup) g.getChildAt(i));
    }

    private static boolean hasClickable(android.view.ViewGroup g) {
        for (int i = 0; i < g.getChildCount(); i++) {
            android.view.View c = g.getChildAt(i);
            if (c.getVisibility() == android.view.View.VISIBLE && c.isClickable()) return true;
            if (c instanceof android.view.ViewGroup && hasClickable((android.view.ViewGroup) c)) return true;
        }
        return false;
    }

    /** The orange ring on the view the remote is on (for a screen or a dialog's window). */
    static void tvRing(android.view.View root) {
        if (!tv(root.getContext())) return;
        float d = root.getResources().getDisplayMetrics().density;
        root.getViewTreeObserver().addOnGlobalFocusChangeListener((was, now) -> {
            if (was != null) was.setForeground(null);
            // lists and pages themselves get no ring: the item in them does
            if (now == null || now instanceof android.widget.AbsListView || now instanceof android.widget.ScrollView
                    || now instanceof android.webkit.WebView) return;
            android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
            g.setCornerRadius(14 * d);
            g.setStroke((int) (4 * d), now.getContext().getColor(R.color.accent));
            now.setForeground(g);
        });
    }

    /** An Android TV (worked with a remote). */
    static boolean tv(Context c) {
        if (BuildConfig.DEBUG && prefs(c).getBoolean("forceTv", false)) return true; // (testing on a tablet)
        android.app.UiModeManager m = (android.app.UiModeManager) c.getSystemService(Context.UI_MODE_SERVICE);
        return m != null && m.getCurrentModeType() == android.content.res.Configuration.UI_MODE_TYPE_TELEVISION;
    }

    /**
     * Some phones (Xiaomi/Redmi among them) switch the small picture-in-picture window off for new apps; Android
     * then refuses it without a word. True when it is switched off for this app.
     */
    static boolean pipBlocked(android.app.Activity a) {
        if (android.os.Build.VERSION.SDK_INT < 26) return true;
        if (!a.getPackageManager().hasSystemFeature(android.content.pm.PackageManager.FEATURE_PICTURE_IN_PICTURE)) return true;
        try {
            android.app.AppOpsManager ops = (android.app.AppOpsManager) a.getSystemService(Context.APP_OPS_SERVICE);
            int mode = android.os.Build.VERSION.SDK_INT >= 29
                    ? ops.unsafeCheckOpNoThrow(android.app.AppOpsManager.OPSTR_PICTURE_IN_PICTURE, android.os.Process.myUid(), a.getPackageName())
                    : ops.checkOpNoThrow(android.app.AppOpsManager.OPSTR_PICTURE_IN_PICTURE, android.os.Process.myUid(), a.getPackageName());
            return mode != android.app.AppOpsManager.MODE_ALLOWED;
        } catch (Exception e) { return false; }
    }

    /** Explains how to switch the small window on, with a button to the app's settings; L("ਬੰਦ ਕਰੋ") just closes the video. */
    static void askPip(android.app.Activity a) {
        new android.app.AlertDialog.Builder(a)
                .setTitle(L("ਛੋਟੀ ਖਿੜਕੀ ਬੰਦ ਹੈ"))
                .setMessage(L("ਖ਼ਬਰਾਂ ਪੜ੍ਹਦਿਆਂ ਵੀਡੀਓ ਕੋਨੇ ਵਿੱਚ ਛੋਟੀ ਖਿੜਕੀ ਵਿੱਚ ਚੱਲਦੀ ਰਹੇ, ਇਸ ਲਈ ਫ਼ੋਨ ਦੀ ਸੈਟਿੰਗ ਵਿੱਚ ਇਹ ਚਾਲੂ ਕਰੋ:\n\n")
                        + L("ਸੈਟਿੰਗ ਖੋਲ੍ਹੋ → \"Picture-in-picture\" (ਜਾਂ \"ਹੋਰ ਇਜਾਜ਼ਤਾਂ\" ਵਿੱਚ) → ਚਾਲੂ।"))
                .setPositiveButton(L("ਸੈਟਿੰਗ ਖੋਲ੍ਹੋ"), (d, w) -> {
                    try {
                        a.startActivity(new android.content.Intent("android.settings.PICTURE_IN_PICTURE_SETTINGS")
                                .setData(android.net.Uri.parse("package:" + a.getPackageName())));
                    } catch (Exception e) {
                        a.startActivity(new android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                android.net.Uri.parse("package:" + a.getPackageName())));
                    }
                })
                .setNegativeButton(L("ਵੀਡੀਓ ਬੰਦ ਕਰੋ"), (d, w) -> a.finish())
                .show();
    }

    /** Debug-only log line (silent in the release build). */
    static void log(String tag, String msg) { if (BuildConfig.DEBUG) android.util.Log.d(tag, msg); }

    /** L("2 ਘੰਟੇ ਪਹਿਲਾਂ"), L("10 ਨਵੰਬਰ") etc. */
    static String ago(long t) {
        long d = Math.max(0, System.currentTimeMillis() - t);
        long m = d / 60000;
        if (m < 2) return L("ਹੁਣੇ ਹੁਣੇ");
        if (m < 60) return m + L(" ਮਿੰਟ ਪਹਿਲਾਂ");
        long h = m / 60;
        if (h < 24) return h == 1 ? L("1 ਘੰਟਾ ਪਹਿਲਾਂ") : h + L(" ਘੰਟੇ ਪਹਿਲਾਂ");
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(t);
        return c.get(Calendar.DAY_OF_MONTH) + " " + L(MONTHS[c.get(Calendar.MONTH)]);
    }

    static long dayStart(long t) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(t);
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    /** "ਮੰਗਲਵਾਰ, 10 ਨਵੰਬਰ" (in English mode "Tuesday, 10 November"). */
    static String date(long t) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(t);
        return L(DAYS[c.get(Calendar.DAY_OF_WEEK) - 1]) + ", " + c.get(Calendar.DAY_OF_MONTH) + " " + L(MONTHS[c.get(Calendar.MONTH)]);
    }

    /** Heading for a day: L("ਅੱਜ · ਮੰਗਲਵਾਰ, 10 ਨਵੰਬਰ"). */
    static String dayLabel(long dayStart) {
        String date = date(dayStart);
        long today = dayStart(System.currentTimeMillis());
        if (dayStart >= today) return L("ਅੱਜ · ") + date;
        if (dayStart >= today - 86400000L - 3600000L) return L("ਕੱਲ੍ਹ · ") + date;
        return date;
    }
}
