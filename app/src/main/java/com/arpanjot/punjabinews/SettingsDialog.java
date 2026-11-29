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

        box.addView(heading(a, "ਪੜ੍ਹ ਕੇ ਸੁਣਾਉਣ ਵਾਲੀ ਆਵਾਜ਼"));
        boolean local = Tts.useLocal(a) && LocalVoice.installed(a);
        box.addView(choice(a, (local ? "  " : "✓ ") + "Google ਦੀ ਆਵਾਜ਼",
                "ਇੰਟਰਨੈੱਟ ਨਾਲ ਸਭ ਤੋਂ ਸਾਫ਼। ਫ਼ੋਨ ਵਿੱਚ ਪੰਜਾਬੀ ਆਵਾਜ਼ ਇੰਸਟਾਲ ਹੋਣੀ ਚਾਹੀਦੀ ਹੈ।", !local, v -> {
                    dlg[0].dismiss();
                    setEngine(a, "google");
                }));
        box.addView(choice(a, (local ? "✓ " : "  ") + "ਐਪ ਦੀ ਆਪਣੀ ਆਵਾਜ਼",
                LocalVoice.installed(a) ? "ਫ਼ੋਨ ਦੇ ਅੰਦਰ ਹੀ ਚੱਲਦੀ ਹੈ, ਬਿਨਾਂ ਇੰਟਰਨੈੱਟ।"
                        : "ਫ਼ੋਨ ਦੇ ਅੰਦਰ ਹੀ ਚੱਲਦੀ ਹੈ, ਬਿਨਾਂ ਇੰਟਰਨੈੱਟ। ਪਹਿਲੀ ਵਾਰ " + (LocalVoice.MODEL_BYTES / 1_000_000) + " MB ਡਾਊਨਲੋਡ ਹੋਵੇਗਾ (Wi-Fi ਤੇ ਕਰੋ)।",
                local, v -> {
                    dlg[0].dismiss();
                    if (LocalVoice.installed(a)) setEngine(a, "local"); else downloadVoice(a);
                }));

        box.addView(heading(a, "AI ਸਾਰ (Gemma, ਟੈਬਲੇਟ ਦੇ ਅੰਦਰ)"));
        boolean aiOn = Gemma.enabled(a);
        String why = Gemma.unsupported(a);
        box.addView(choice(a, (aiOn ? "✓ " : "  ") + "AI ਸਾਰ ਚਾਲੂ",
                why != null ? why
                        : Gemma.installed(a) ? "ਅੱਜ ਦੀਆਂ 10 ਸਭ ਤੋਂ ਅਹਿਮ ਖ਼ਬਰਾਂ ਦਾ ਸਾਰ AI ਪਿੱਛੇ ਹੀ ਪਿੱਛੇ ਲਿਖਦੀ ਹੈ (ਚਾਰਜ ਹੁੰਦਿਆਂ ਜਾਂ 40% ਤੋਂ ਵੱਧ ਬੈਟਰੀ ਤੇ)। ਬਾਕੀ ਕਿਸੇ ਵੀ ਖ਼ਬਰ ਵਿੱਚ 'AI ਸਾਰ' ਬਟਨ ਦਬਾਓ।"
                        : "ਖ਼ਬਰਾਂ ਦਾ ਛੋਟਾ ਸਾਰ AI ਲਿਖਦੀ ਹੈ। ਪਹਿਲੀ ਵਾਰ 4.5 GB ਡਾਊਨਲੋਡ ਹੋਵੇਗਾ (Wi-Fi ਤੇ, ਲਗਭਗ 15–30 ਮਿੰਟ)।",
                aiOn, v -> {
                    dlg[0].dismiss();
                    if (why != null) { Toast.makeText(a, why, Toast.LENGTH_LONG).show(); return; }
                    if (Gemma.installed(a)) setAi(a, true); else downloadGemma(a);
                }));
        box.addView(choice(a, (aiOn ? "  " : "✓ ") + "AI ਸਾਰ ਬੰਦ", "ਕਾਰਡਾਂ ਤੇ ਆਮ ਸਾਰ (ਖ਼ਬਰ ਦੇ ਆਪਣੇ ਵਾਕ)। ਖ਼ਬਰ ਖੋਲ੍ਹ ਕੇ 'AI ਸਾਰ' ਫਿਰ ਵੀ ਮਿਲੇਗਾ।", !aiOn, v -> {
            dlg[0].dismiss();
            setAi(a, false);
        }));

        box.addView(heading(a, "ਤੁਹਾਡੀ ਪਸੰਦ"));
        box.addView(choice(a, "ਪਸੰਦ / ਨਾਪਸੰਦ ਭੁਲਾਓ", Likes.any(a)
                ? "ਖ਼ਬਰਾਂ ਤੁਹਾਡੀ ਪਸੰਦ ਮੁਤਾਬਕ ਉੱਪਰ-ਹੇਠਾਂ ਹੋ ਰਹੀਆਂ ਹਨ। ਇਹ ਸਭ ਭੁਲਾ ਕੇ ਮੁੜ ਆਮ ਤਰਤੀਬ।"
                : "ਹਰ ਖ਼ਬਰ ਵਿੱਚ 'ਪਸੰਦ' / 'ਨਾਪਸੰਦ' ਦਬਾਓ: ਅਜਿਹੀਆਂ ਖ਼ਬਰਾਂ ਉੱਪਰ / ਹੇਠਾਂ ਹੋ ਜਾਣਗੀਆਂ।", false, v -> {
            dlg[0].dismiss();
            Likes.reset(a);
            Toast.makeText(a, "ਪਸੰਦ ਭੁਲਾ ਦਿੱਤੀ। ਆਮ ਤਰਤੀਬ।", Toast.LENGTH_SHORT).show();
            if (a instanceof MainActivity) ((MainActivity) a).redraw();
        }));

        box.addView(heading(a, "ਐਪ"));
        box.addView(choice(a, "ਨਵਾਂ ਵਰਜ਼ਨ ਦੇਖੋ", "ਹੁਣ: " + BuildConfig.VERSION_NAME + " · GitHub ਤੋਂ ਅੱਪਡੇਟ", false, v -> {
            dlg[0].dismiss();
            Updater.checkNow(a);
        }));

        ScrollView sv = new ScrollView(a);
        sv.addView(box);
        dlg[0] = new AlertDialog.Builder(a).setTitle("ਸੈਟਿੰਗਾਂ").setView(sv).setNegativeButton("ਬੰਦ ਕਰੋ", null).show();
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

    private static void setEngine(Activity a, String engine) {
        Ui.prefs(a).edit().putString("engine", engine).apply();
        Playback.get(a).speaker.reloadEngine();
        Toast.makeText(a, "local".equals(engine) ? "ਹੁਣ ਐਪ ਦੀ ਆਪਣੀ ਆਵਾਜ਼ ਪੜ੍ਹੇਗੀ।" : "ਹੁਣ Google ਦੀ ਆਵਾਜ਼ ਪੜ੍ਹੇਗੀ।", Toast.LENGTH_LONG).show();
    }

    private static void setAi(Activity a, boolean on) {
        Ui.prefs(a).edit().putBoolean("gemma", on).apply();
        if (on) {
            AiWriter.start(a, () -> { if (a instanceof MainActivity) ((MainActivity) a).redraw(); });
            Toast.makeText(a, "AI ਸਾਰ ਚਾਲੂ। ਖ਼ਬਰਾਂ ਦੇ ਸਾਰ ਹੌਲੀ-ਹੌਲੀ ਬਣਦੇ ਜਾਣਗੇ।", Toast.LENGTH_LONG).show();
        } else {
            AiWriter.stop();
            Toast.makeText(a, "AI ਸਾਰ ਬੰਦ।", Toast.LENGTH_SHORT).show();
        }
        if (a instanceof MainActivity) ((MainActivity) a).redraw();
    }

    /**
     * Downloads Gemma once (4.5 GB) in the background, with progress in the notification area; the AI summaries
     * switch on by themselves when it is done. This window only shows the progress and may be closed.
     */
    private static void downloadGemma(Activity a) {
        TextView msg = new TextView(a);
        int p = (int) (24 * a.getResources().getDisplayMetrics().density);
        msg.setPadding(p, p, p, p);
        msg.setTextSize(18);
        AlertDialog dlg = new AlertDialog.Builder(a).setTitle("AI ਸਾਰ").setView(msg)
                .setPositiveButton("ਠੀਕ ਹੈ", null)
                .setOnDismissListener(d -> GemmaDownload.onProgress = null)
                .show();
        Runnable update = () -> {
            int pc = GemmaDownload.percent;
            if (GemmaDownload.running())
                msg.setText("Gemma ਡਾਊਨਲੋਡ ਹੋ ਰਿਹਾ ਹੈ… " + Math.max(0, pc) + "%\n\nਇਹ ਪਿੱਛੇ ਚੱਲਦਾ ਰਹੇਗਾ: ਤੁਸੀਂ ਐਪ ਬੰਦ ਕਰ ਸਕਦੇ ਹੋ। "
                        + "ਤਰੱਕੀ ਉੱਪਰ ਸੂਚਨਾ ਵਿੱਚ ਦਿਸੇਗੀ। ਪੂਰਾ ਹੋਣ ਤੇ AI ਸਾਰ ਆਪੇ ਚਾਲੂ ਹੋ ਜਾਣਗੇ।");
            else if (Gemma.installed(a)) { msg.setText("Gemma ਤਿਆਰ ਹੈ। AI ਸਾਰ ਚਾਲੂ।"); if (a instanceof MainActivity) ((MainActivity) a).redraw(); }
            else msg.setText("ਡਾਊਨਲੋਡ ਰੁਕ ਗਿਆ। ⚙ ਤੋਂ ਦੁਬਾਰਾ ਦਬਾਓ, ਉੱਥੋਂ ਹੀ ਸ਼ੁਰੂ ਹੋਵੇਗਾ।");
        };
        GemmaDownload.onProgress = update;
        Ui.askNotifications(a); // so the download's progress shows in the notification area
        GemmaDownload.start(a);
        main.postDelayed(update, 300);
        if (a instanceof MainActivity) main.postDelayed(((MainActivity) a)::redraw, 1500); // starts the top bar
    }

    /** The app's own voice has a newer, clearer version: ask once to download it (the old file is replaced). */
    static void offerNewVoice(Activity a) {
        new AlertDialog.Builder(a)
                .setTitle("ਆਵਾਜ਼ ਦਾ ਨਵਾਂ ਰੂਪ")
                .setMessage("ਐਪ ਦੀ ਆਪਣੀ ਆਵਾਜ਼ ਹੁਣ ਸ਼ਬਦ ਹੋਰ ਸਾਫ਼ ਬੋਲਦੀ ਹੈ ਅਤੇ ਰਫ਼ਤਾਰ ਬਦਲਣ ਤੇ ਵੀ ਸਾਫ਼ ਰਹਿੰਦੀ ਹੈ।\n\n"
                        + (LocalVoice.MODEL_BYTES / 1_000_000) + " MB ਡਾਊਨਲੋਡ ਹੋਵੇਗਾ (Wi-Fi ਤੇ ਕਰੋ)। ਉਦੋਂ ਤੱਕ Google ਦੀ ਆਵਾਜ਼ ਪੜ੍ਹੇਗੀ।")
                .setPositiveButton("ਹੁਣੇ ਡਾਊਨਲੋਡ ਕਰੋ", (d, w) -> downloadVoice(a))
                .setNegativeButton("ਬਾਅਦ ਵਿੱਚ", null)
                .show();
    }

    /** Downloads the app's own voice once, showing how far it has got; switches to it when done. */
    static void downloadVoice(Activity a) {
        TextView msg = new TextView(a);
        int p = (int) (24 * a.getResources().getDisplayMetrics().density);
        msg.setPadding(p, p, p, p);
        msg.setTextSize(18);
        msg.setText("ਆਵਾਜ਼ ਡਾਊਨਲੋਡ ਹੋ ਰਹੀ ਹੈ… 0%");
        AlertDialog dlg = new AlertDialog.Builder(a).setTitle("ਐਪ ਦੀ ਆਪਣੀ ਆਵਾਜ਼").setView(msg).setCancelable(false).show();
        new Thread(() -> {
            try {
                LocalVoice.download(a, pc -> main.post(() -> msg.setText("ਆਵਾਜ਼ ਡਾਊਨਲੋਡ ਹੋ ਰਹੀ ਹੈ… " + pc + "%")));
                main.post(() -> { dlg.dismiss(); if (!a.isFinishing()) setEngine(a, "local"); });
            } catch (Exception e) {
                Ui.log("PNLocal", "download failed: " + e);
                main.post(() -> {
                    dlg.dismiss();
                    Toast.makeText(a, "ਡਾਊਨਲੋਡ ਨਹੀਂ ਹੋ ਸਕਿਆ। ਇੰਟਰਨੈੱਟ ਚੈੱਕ ਕਰਕੇ ਦੁਬਾਰਾ ਕਰੋ।", Toast.LENGTH_LONG).show();
                });
            }
        }).start();
    }
}
