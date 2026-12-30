package com.arpanjot.punjabinews;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/**
 * ⚙: which voice reads aloud (Google's, or the app's own that works without internet) and the update check.
 * Big, plain choices; the chosen one is marked ✓.
 */
final class SettingsDialog {
    private SettingsDialog() {}

    private static final Handler main = new Handler(Looper.getMainLooper());

    static void show(Activity a) {
        float d = a.getResources().getDisplayMetrics().density;
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        int p = (int) (20 * d);
        box.setPadding(p, (int) (8 * d), p, p);
        AlertDialog[] dlg = new AlertDialog[1];

        box.addView(heading(a, "ਭਾਸ਼ਾ · Language"));
        box.addView(choice(a, (Ui.en ? "  " : "✓ ") + "ਪੰਜਾਬੀ", "ਸਾਰੀ ਐਪ ਅਤੇ ਖ਼ਬਰਾਂ ਪੰਜਾਬੀ ਵਿੱਚ", !Ui.en, v -> { dlg[0].dismiss(); Ui.setLang(a, false); }));
        box.addView(choice(a, (Ui.en ? "✓ " : "  ") + "English", "The whole app and the news in English", Ui.en, v -> { dlg[0].dismiss(); Ui.setLang(a, true); }));

        // the look: colours, corners and letters (a change restarts the app)
        box.addView(heading(a, Ui.L("ਦਿੱਖ")));
        String[] lookSubs = {"ਨਿੱਘਾ ਤੇ ਸ਼ਾਂਤ ਕੇਸਰੀ (ਹੁਣ ਵਾਲਾ)", "ਛਪੇ ਅਖ਼ਬਾਰ ਵਰਗਾ: ਚਿੱਟਾ ਕਾਗ਼ਜ਼, ਕਾਲੇ ਅੱਖਰ",
                "ਪੰਜਾਬ ਦੇ ਰੰਗ: ਗੂੜ੍ਹਾ ਲਾਲ ਤੇ ਸੁਨਹਿਰੀ", "ਹਮੇਸ਼ਾ ਹਨੇਰਾ, ਸੁਣਨ ਲਈ ਬਣਿਆ", "ਸਭ ਤੋਂ ਵੱਡੇ ਤੇ ਸਾਫ਼ ਅੱਖਰ"};
        for (int k = 0; k < Ui.LOOKS.length; k++) {
            final int look = k;
            box.addView(choice(a, (Ui.look == k ? "✓ " : "  ") + Ui.L(Ui.LOOK_NAMES[k]), Ui.L(lookSubs[k]), Ui.look == k,
                    v -> { dlg[0].dismiss(); Ui.setLook(a, look); }));
        }

        // default voices: one for Punjabi text, one for English text (tap: the next voice, with a short sample)
        box.addView(heading(a, "ਆਵਾਜ਼ · Voice"));
        box.addView(choice(a, "ਪੰਜਾਬੀ ਆਵਾਜ਼ · Punjabi voice  " + (VoicePicker.choice(a, false) + 1),
                Ui.en ? "Tap for the next voice (you'll hear it)" : "ਅਗਲੀ ਆਵਾਜ਼ ਲਈ ਦਬਾਓ (ਸੁਣਾਈ ਦੇਵੇਗੀ)", false,
                v -> { dlg[0].dismiss(); sample(a, false, VoicePicker.next(a, false)); show(a); }));
        box.addView(choice(a, "ਅੰਗਰੇਜ਼ੀ ਆਵਾਜ਼ · English voice  " + (VoicePicker.choice(a, true) + 1),
                Ui.en ? "Tap for the next voice (you'll hear it)" : "ਅਗਲੀ ਆਵਾਜ਼ ਲਈ ਦਬਾਓ (ਸੁਣਾਈ ਦੇਵੇਗੀ)", false,
                v -> { dlg[0].dismiss(); sample(a, true, VoicePicker.next(a, true)); show(a); }));

        if (Ui.tv(a)) {
            box.addView(heading(a, Ui.L("🗣 ਬਹਿਸਾਂ")));
            box.addView(choice(a, Ui.L("ਬਹਿਸਾਂ ਦੇ ਚੈਨਲ"), Ui.L("ਚੈਨਲ ਚਾਲੂ / ਬੰਦ ਕਰੋ, ਜਾਂ ਨਵਾਂ ਚੈਨਲ ਜੋੜੋ (ਲਿੰਕ ਜਾਂ @ਨਾਂ)"), false,
                    v -> { dlg[0].dismiss(); DebateChannels.show(a, () -> { if (a instanceof TvHomeActivity) a.recreate(); }); }));
            box.addView(choice(a, Ui.L("ਸਿੱਖੀ ਪਸੰਦ ਭੁਲਾਓ"), Ui.L("ਬਹਿਸਾਂ ਦੀਆਂ ਸਿਫ਼ਾਰਸ਼ਾਂ ਨਵੇਂ ਸਿਰੇ ਤੋਂ"), false,
                    v -> { dlg[0].dismiss(); Ui.prefs(a).edit().remove("debTaste").apply(); if (a instanceof TvHomeActivity) a.recreate(); }));
        }
        if (Ui.tv(a)) box.addView(heading(a, Ui.L("📺 ਟੀਵੀ ਸਕ੍ਰੀਨ")));
        if (Ui.tv(a)) box.addView(choice(a, Ui.L("ਟੀਵੀ ਵਾਲਾ ਘਰ ਖੋਲ੍ਹੋ"), Ui.L("ਵੱਡੀ ਸਕ੍ਰੀਨ ਲਈ: ਸੁਣਨਾ, ਬਹਿਸਾਂ ਤੇ ਲਾਈਵ ਟੀਵੀ ਵੱਡੀਆਂ ਟਾਈਲਾਂ ਵਿੱਚ (ਟੀਵੀ ਤੇ ਆਪੇ ਖੁੱਲ੍ਹਦਾ ਹੈ)"), false,
                v -> { dlg[0].dismiss(); a.startActivity(new android.content.Intent(a, TvHomeActivity.class)); }));

        box.addView(heading(a, Ui.L("ਤੁਹਾਡੀ ਪਸੰਦ")));
        box.addView(choice(a, Ui.L("ਪਸੰਦ / ਨਾਪਸੰਦ ਭੁਲਾਓ"), Likes.any(a)
                ? Ui.L("ਖ਼ਬਰਾਂ ਤੁਹਾਡੀ ਪਸੰਦ ਮੁਤਾਬਕ ਉੱਪਰ-ਹੇਠਾਂ ਹੋ ਰਹੀਆਂ ਹਨ। ਇਹ ਸਭ ਭੁਲਾ ਕੇ ਮੁੜ ਆਮ ਤਰਤੀਬ।")
                : Ui.L("ਖ਼ਬਰਾਂ ਤੇ 👍 / 👎 ਦਬਾਓ: ਅਜਿਹੀਆਂ ਖ਼ਬਰਾਂ ਉੱਪਰ / ਹੇਠਾਂ ਹੋ ਜਾਣਗੀਆਂ।"), false, v -> {
            dlg[0].dismiss();
            Likes.reset(a);
            Toast.makeText(a, Ui.L("ਪਸੰਦ ਭੁਲਾ ਦਿੱਤੀ। ਆਮ ਤਰਤੀਬ।"), Toast.LENGTH_SHORT).show();
            if (a instanceof MainActivity) ((MainActivity) a).redraw();
        }));

        boolean al = NewsAlert.on(a);
        box.addView(choice(a, (al ? "✓ " : "  ") + Ui.L("ਖ਼ਬਰਾਂ ਦੀਆਂ ਸੂਚਨਾਵਾਂ"), Ui.L("ਦਿਨ ਵਿੱਚ 4 ਵਾਰ ਤੱਕ, ਰਾਤ ਨੂੰ ਨਹੀਂ"), al, v -> {
            dlg[0].dismiss();
            NewsAlert.setOn(a, !al);
            if (!al) Ui.askNotifications(a);
        }));

        if (!Ui.tv(a)) { // the morning ਖ਼ਬਰਨਾਮਾ: a notification at the chosen hour
            int mh = Morning.hour(a);
            box.addView(choice(a, (mh >= 0 ? "✓ " : "  ") + Ui.L("ਸਵੇਰ ਦਾ ਖ਼ਬਰਨਾਮਾ"),
                    mh >= 0 ? (Ui.en ? "Every morning at " + mh + " am, one tap to listen" : "ਹਰ ਰੋਜ਼ ਸਵੇਰੇ " + mh + " ਵਜੇ, ਇੱਕ ਦਬਾਅ ਨਾਲ ਸੁਣੋ") : Ui.L("ਬੰਦ · ਚੁਣੋ ਕਿਸ ਵੇਲੇ ਯਾਦ ਕਰਾਈਏ"), mh >= 0, v -> {
                dlg[0].dismiss();
                String[] names = new String[Morning.HOURS.length];
                for (int k = 0; k < names.length; k++)
                    names[k] = Morning.HOURS[k] < 0 ? Ui.L("ਬੰਦ") : (Ui.en ? Morning.HOURS[k] + " am" : "ਸਵੇਰੇ " + Morning.HOURS[k] + " ਵਜੇ");
                new android.app.AlertDialog.Builder(a).setTitle(Ui.L("ਸਵੇਰ ਦਾ ਖ਼ਬਰਨਾਮਾ"))
                        .setItems(names, (x, k) -> {
                            Morning.setHour(a, Morning.HOURS[k]);
                            if (Morning.HOURS[k] >= 0) Ui.askNotifications(a);
                        }).show();
            }));
        }

        box.addView(heading(a, Ui.L("ਐਪ")));
        box.addView(choice(a, Ui.L("ਐਪ ਸਾਂਝੀ ਕਰੋ"), Ui.L("WhatsApp ਜਾਂ ਕਿਸੇ ਹੋਰ ਤਰੀਕੇ ਨਾਲ ਦੂਜਿਆਂ ਨੂੰ ਭੇਜੋ"), false, v -> {
            dlg[0].dismiss();
            share(a);
        }));
        box.addView(choice(a, Ui.L("ਨਵਾਂ ਵਰਜ਼ਨ ਦੇਖੋ"), Ui.L("ਹੁਣ: ") + BuildConfig.VERSION_NAME + Ui.L(" · GitHub ਤੋਂ ਅੱਪਡੇਟ"), false, v -> {
            dlg[0].dismiss();
            Updater.checkNow(a);
        }));

        ScrollView sv = new ScrollView(a);
        sv.addView(box);
        dlg[0] = new AlertDialog.Builder(a).setTitle(Ui.L("ਸੈਟਿੰਗਾਂ")).setView(sv).setNegativeButton(Ui.L("ਬੰਦ ਕਰੋ"), null).show();
        if (dlg[0].getWindow() != null) Ui.tvRing(dlg[0].getWindow().getDecorView()); // a TV: the remote's ring here too
    }

    /** Sends the download link (the newest version on GitHub) with a short note, through WhatsApp or any app. */
    static void share(Activity a) {
        String text = Ui.L("ਪੰਜਾਬੀ ਖ਼ਬਰਾਂ — ਅੱਜ ਦੀਆਂ ਖ਼ਬਰਾਂ ਪੰਜਾਬੀ ਵਿੱਚ, ਪੜ੍ਹੋ ਜਾਂ ਸੁਣੋ। ਖ਼ਬਰਨਾਮਾ, ਲਾਈਵ ਟੀਵੀ ਅਤੇ ਬਹਿਸਾਂ।\n\n")
                + Ui.L("ਐਪ ਇੱਥੋਂ ਡਾਊਨਲੋਡ ਕਰੋ (ਪੰਨੇ ਤੇ .apk ਫ਼ਾਈਲ ਦਬਾਓ, ਫਿਰ ਇੰਸਟਾਲ ਕਰੋ):\n")
                + "https://github.com/arpanjot24/punjabi-khabran/releases/latest";
        android.content.Intent send = new android.content.Intent(android.content.Intent.ACTION_SEND)
                .setType("text/plain").putExtra(android.content.Intent.EXTRA_TEXT, text);
        a.startActivity(android.content.Intent.createChooser(send, Ui.L("ਐਪ ਸਾਂਝੀ ਕਰੋ")));
    }

    private static TextView heading(Activity a, String s) {
        TextView t = new TextView(a);
        t.setText(s);
        t.setTextSize(16);
        t.setTextColor(a.getColor(R.color.accent));
        Ui.face(t, Typeface.BOLD);
        t.setPadding(0, (int) (16 * a.getResources().getDisplayMetrics().density), 0, (int) (6 * a.getResources().getDisplayMetrics().density));
        return t;
    }

    private static Tts sampler;

    /** Says a short sample in the newly chosen voice. */
    private static void sample(Activity a, boolean english, int no) {
        if (sampler != null) { try { sampler.shutdown(); } catch (Exception ignored) { } }
        final Tts[] t = new Tts[1];
        t[0] = sampler = Tts.create(a.getApplicationContext(), english, ok -> main.post(() -> {
            if (!ok || t[0] != sampler) return;
            t[0].speak(english ? "Hello. This is voice " + no + "." : "ਸਤ ਸ੍ਰੀ ਅਕਾਲ ਜੀ। ਇਹ ਆਵਾਜ਼ " + no + " ਹੈ।", Tts.FLUSH, "sample");
        }));
    }

    private static TextView choice(Activity a, String title, String sub, boolean on, android.view.View.OnClickListener click) {
        float d = a.getResources().getDisplayMetrics().density;
        TextView t = new TextView(a);
        android.text.SpannableStringBuilder sb = new android.text.SpannableStringBuilder(title);
        sb.setSpan(new android.text.style.StyleSpan(Typeface.BOLD), 0, sb.length(), 0);
        int at = sb.length();
        sb.append("\n").append(sub);
        sb.setSpan(new android.text.style.RelativeSizeSpan(0.8f), at, sb.length(), 0);
        sb.setSpan(new android.text.style.ForegroundColorSpan(a.getColor(R.color.meta)), at, sb.length(), 0);
        t.setText(Ui.icons(a, sb));
        t.setTextSize(19);
        t.setTextColor(a.getColor(R.color.text));
        t.setGravity(Gravity.START);
        t.setBackgroundResource(on ? R.drawable.card_bg_read : R.drawable.btn_outline);
        t.setPadding((int) (14 * d), (int) (12 * d), (int) (14 * d), (int) (12 * d));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = (int) (8 * d);
        t.setLayoutParams(lp);
        t.setOnClickListener(click);
        return t;
    }
}
