package com.arpanjot.punjabinews;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.AbsoluteSizeSpan;
import android.text.style.ForegroundColorSpan;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;

/**
 * 📺 ਲਾਈਵ ਟੀਵੀ: the list of Punjabi news channels (then Gurbani channels), each one a big button that opens the
 * live stream. Shows the last tested list at once, and tests the channels again in the background.
 */
public class TvActivity extends Activity {
    private LinearLayout list;
    private TextView status;
    private boolean alive = true;

    @Override protected void attachBaseContext(android.content.Context b) { super.attachBaseContext(Ui.withLang(b)); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.orient(this);
        float d = getResources().getDisplayMetrics().density;

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(getColor(R.color.bg));

        LinearLayout bar = new LinearLayout(this);
        bar.setBackgroundColor(getColor(R.color.bar));
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding((int) (10 * d), (int) (8 * d), (int) (16 * d), (int) (8 * d));
        TextView back = new TextView(this);
        back.setText(Ui.L("‹ ਪਿੱਛੇ"));
        back.setTextSize(18);
        back.setTextColor(getColor(R.color.text));
        Ui.face(back, Typeface.BOLD);
        back.setBackgroundResource(R.drawable.btn_outline);
        back.setPadding((int) (14 * d), (int) (7 * d), (int) (14 * d), (int) (7 * d));
        back.setOnClickListener(v -> finish());
        bar.addView(back);
        TextView name = new TextView(this);
        Ui.icons(name, Ui.L("📺 ਲਾਈਵ ਟੀਵੀ"));
        name.setTextSize(21);
        name.setTextColor(getColor(R.color.text));
        Ui.face(name, Typeface.BOLD);
        name.setPadding((int) (14 * d), 0, 0, 0);
        bar.addView(name);
        root.addView(bar);

        status = new TextView(this);
        status.setTextSize(15);
        status.setTextColor(getColor(R.color.meta));
        status.setPadding((int) (16 * d), (int) (8 * d), (int) (16 * d), (int) (2 * d));
        root.addView(status);

        ScrollView scroll = new ScrollView(this);
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (12 * d);
        list.setPadding(pad, pad / 2, pad, pad * 2);
        scroll.addView(list);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        Ui.readingWidth(scroll, 760);
        setContentView(root);

        render();
        if (TvChannels.due(this)) {
            status.setText(Ui.L("ਚੈਨਲ ਚੈੱਕ ਹੋ ਰਹੇ ਹਨ…"));
            new Thread(() -> {
                final boolean changed = TvChannels.refresh(getApplicationContext());
                runOnUiThread(() -> {
                    if (!alive) return;
                    status.setText(changed ? Ui.L("ਚੈਨਲਾਂ ਦੀ ਸੂਚੀ ਤਾਜ਼ਾ ਹੋ ਗਈ") : "");
                    if (changed) render();
                });
            }).start();
        }
    }

    @Override protected void onDestroy() { alive = false; super.onDestroy(); }

    private void render() {
        float d = getResources().getDisplayMetrics().density, scale = Ui.scale(this);
        list.removeAllViews();
        List<TvChannels.Ch> all = TvChannels.current(this);
        for (String grp : new String[]{TvChannels.NEWS, TvChannels.HINDI, TvChannels.GURBANI}) {
            boolean header = false;
            for (TvChannels.Ch ch : all) {
                if (!ch.group.equals(grp)) continue;
                if (!header) {
                    header = true;
                    TextView h = new TextView(this);
                    h.setText(grp.equals(TvChannels.NEWS) ? Ui.L("ਪੰਜਾਬੀ ਖ਼ਬਰਾਂ ਦੇ ਚੈਨਲ") : grp.equals(TvChannels.HINDI) ? Ui.L("ਹਿੰਦੀ ਖ਼ਬਰਾਂ ਦੇ ਚੈਨਲ") : Ui.L("ਗੁਰਬਾਣੀ ਕੀਰਤਨ"));
                    h.setTextSize(16 * scale);
                    h.setTextColor(getColor(R.color.accent));
                    Ui.face(h, Typeface.BOLD);
                    h.setPadding((int) (6 * d), (int) (12 * d), 0, (int) (6 * d));
                    list.addView(h);
                }
                list.addView(row(ch, d, scale));
            }
        }
    }

    private TextView row(TvChannels.Ch ch, float d, float scale) {
        TextView t = new TextView(this);
        SpannableStringBuilder s = new SpannableStringBuilder("▶  " + ch.shown());
        s.setSpan(new ForegroundColorSpan(getColor(R.color.accent)), 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        if (ch.hasPunjabi()) {
            int from = s.length();
            s.append("\n").append(ch.name);
            s.setSpan(new AbsoluteSizeSpan((int) (14 * scale), true), from, s.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            s.setSpan(new ForegroundColorSpan(getColor(R.color.meta)), from, s.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        t.setText(s);
        t.setTextSize(22 * scale);
        t.setTextColor(getColor(R.color.text));
        Ui.face(t, Typeface.BOLD);
        t.setBackgroundResource(R.drawable.card_bg);
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setMinHeight((int) (76 * d));
        t.setPadding((int) (16 * d), (int) (10 * d), (int) (16 * d), (int) (10 * d));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = (int) (10 * d);
        t.setLayoutParams(lp);
        t.setClickable(true);
        t.setFocusable(true);
        t.setOnClickListener(v -> startActivity(new Intent(this, TvPlayerActivity.class)
                .putExtra("url", ch.url).putExtra("name", ch.shown())));
        return t;
    }
}
