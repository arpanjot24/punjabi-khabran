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

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("settings", Context.MODE_PRIVATE);
    }

    static int scaleIndex(Context c) {
        int i = prefs(c).getInt("scale", DEFAULT_SCALE);
        return Math.max(0, Math.min(SCALES.length - 1, i));
    }

    static float scale(Context c) { return SCALES[scaleIndex(c)]; }

    /** Changes the font size one step. Returns false when already at the end. */
    static boolean stepScale(Context c, int delta) {
        int i = scaleIndex(c), j = Math.max(0, Math.min(SCALES.length - 1, i + delta));
        if (i == j) {
            android.widget.Toast.makeText(c, delta < 0 ? "ਅੱਖਰ ਇਸ ਤੋਂ ਛੋਟੇ ਨਹੀਂ ਹੋ ਸਕਦੇ" : "ਅੱਖਰ ਇਸ ਤੋਂ ਵੱਡੇ ਨਹੀਂ ਹੋ ਸਕਦੇ",
                    android.widget.Toast.LENGTH_SHORT).show();
            return false;
        }
        prefs(c).edit().putInt("scale", j).apply();
        return true;
    }

    // ---------------------------------------------------------------- typeface and icons

    private static android.graphics.Typeface regular, bold;

    /** The app's typeface (Mukta Mahee) in normal or bold — use instead of setTypeface(null, style). */
    static void face(android.widget.TextView t, int style) {
        if (regular == null) {
            try {
                regular = t.getResources().getFont(R.font.mukta_mahee_regular);
                bold = t.getResources().getFont(R.font.mukta_mahee_bold);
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
        android.widget.Toast.makeText(c, now > 0 ? "ਅਜਿਹੀਆਂ ਖ਼ਬਰਾਂ ਹੁਣ ਉੱਪਰ ਆਉਣਗੀਆਂ।" : "ਅਜਿਹੀਆਂ ਖ਼ਬਰਾਂ ਹੁਣ ਹੇਠਾਂ ਜਾਣਗੀਆਂ।",
                android.widget.Toast.LENGTH_SHORT).show();
    }

    /** Phones: upright. Tablets and TVs (7 inch and up): any way round, as the screen is held. */
    static void orient(android.app.Activity a) {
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

    /** An Android TV (worked with a remote). */
    static boolean tv(Context c) {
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

    /** Explains how to switch the small window on, with a button to the app's settings; "ਬੰਦ ਕਰੋ" just closes the video. */
    static void askPip(android.app.Activity a) {
        new android.app.AlertDialog.Builder(a)
                .setTitle("ਛੋਟੀ ਖਿੜਕੀ ਬੰਦ ਹੈ")
                .setMessage("ਖ਼ਬਰਾਂ ਪੜ੍ਹਦਿਆਂ ਵੀਡੀਓ ਕੋਨੇ ਵਿੱਚ ਛੋਟੀ ਖਿੜਕੀ ਵਿੱਚ ਚੱਲਦੀ ਰਹੇ, ਇਸ ਲਈ ਫ਼ੋਨ ਦੀ ਸੈਟਿੰਗ ਵਿੱਚ ਇਹ ਚਾਲੂ ਕਰੋ:\n\n"
                        + "ਸੈਟਿੰਗ ਖੋਲ੍ਹੋ → \"Picture-in-picture\" (ਜਾਂ \"ਹੋਰ ਇਜਾਜ਼ਤਾਂ\" ਵਿੱਚ) → ਚਾਲੂ।")
                .setPositiveButton("ਸੈਟਿੰਗ ਖੋਲ੍ਹੋ", (d, w) -> {
                    try {
                        a.startActivity(new android.content.Intent("android.settings.PICTURE_IN_PICTURE_SETTINGS")
                                .setData(android.net.Uri.parse("package:" + a.getPackageName())));
                    } catch (Exception e) {
                        a.startActivity(new android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                android.net.Uri.parse("package:" + a.getPackageName())));
                    }
                })
                .setNegativeButton("ਵੀਡੀਓ ਬੰਦ ਕਰੋ", (d, w) -> a.finish())
                .show();
    }

    /** Debug-only log line (silent in the release build). */
    static void log(String tag, String msg) { if (BuildConfig.DEBUG) android.util.Log.d(tag, msg); }

    /** "2 ਘੰਟੇ ਪਹਿਲਾਂ", "10 ਨਵੰਬਰ" etc. */
    static String ago(long t) {
        long d = Math.max(0, System.currentTimeMillis() - t);
        long m = d / 60000;
        if (m < 2) return "ਹੁਣੇ ਹੁਣੇ";
        if (m < 60) return m + " ਮਿੰਟ ਪਹਿਲਾਂ";
        long h = m / 60;
        if (h < 24) return h == 1 ? "1 ਘੰਟਾ ਪਹਿਲਾਂ" : h + " ਘੰਟੇ ਪਹਿਲਾਂ";
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(t);
        return c.get(Calendar.DAY_OF_MONTH) + " " + MONTHS[c.get(Calendar.MONTH)];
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

    /** Heading for a day: "ਅੱਜ · ਮੰਗਲਵਾਰ, 10 ਨਵੰਬਰ". */
    static String dayLabel(long dayStart) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(dayStart);
        String date = DAYS[c.get(Calendar.DAY_OF_WEEK) - 1] + ", " + c.get(Calendar.DAY_OF_MONTH) + " " + MONTHS[c.get(Calendar.MONTH)];
        long today = dayStart(System.currentTimeMillis());
        if (dayStart >= today) return "ਅੱਜ · " + date;
        if (dayStart >= today - 86400000L - 3600000L) return "ਕੱਲ੍ਹ · " + date;
        return date;
    }
}
