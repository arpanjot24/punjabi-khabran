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
