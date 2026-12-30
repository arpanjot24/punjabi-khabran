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
        Ui.applyLook(this);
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
        list.setPadding(pad, pad, pad, pad * 2); // (room for the picked tile to grow)
        scroll.addView(list);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        if (!Ui.tv(this)) Ui.readingWidth(scroll, 760);
        setContentView(root);
        Ui.tvScreen(this);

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
        // tiles in a grid: about 4 a row on a TV, 2 on a phone
        float wDp = getResources().getDisplayMetrics().widthPixels / d;
        boolean tv = Ui.tv(this); // the grid of tiles is for a TV; a phone or tablet keeps its list
        int cols = Math.max(2, Math.min(6, (int) (wDp / 210)));
        android.view.View first = null;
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
                    rowBox = null;
                }
                if (!tv) { list.addView(row(ch, d, scale)); continue; }
                if (rowBox == null || rowBox.getChildCount() == cols) {
                    if (rowBox != null) filled(rowBox, cols);
                    rowBox = new LinearLayout(this);
                    rowBox.setBaselineAligned(false);
                    list.addView(rowBox);
                }
                TextView t = tile(ch, d, scale);
                if (first == null) first = t;
                rowBox.addView(t);
            }
            if (rowBox != null) filled(rowBox, cols);
            rowBox = null;
        }
        if (first != null) first.requestFocus(); // the remote starts on the first channel
    }

    private LinearLayout rowBox;

    /** A short last row keeps the tiles the same size. */
    private void filled(LinearLayout row, int cols) {
        while (row.getChildCount() < cols) {
            android.view.View gap = new android.view.View(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f); // (a fixed height would squash the row)
            int m = (int) (6 * getResources().getDisplayMetrics().density);
            lp.setMargins(m, m, m, m); // the same edges as a tile, so all tiles are one width
            gap.setLayoutParams(lp);
            row.addView(gap);
        }
    }

    /** A phone or tablet: one big button a channel. */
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

    private TextView tile(TvChannels.Ch ch, float d, float scale) {
        TextView t = new TextView(this);
        SpannableStringBuilder s = new SpannableStringBuilder("▶\n" + ch.shown());
        s.setSpan(new ForegroundColorSpan(getColor(R.color.accent)), 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        if (ch.hasPunjabi()) {
            int from = s.length();
            s.append("\n").append(ch.name);
            s.setSpan(new AbsoluteSizeSpan((int) (14 * scale), true), from, s.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            s.setSpan(new ForegroundColorSpan(getColor(R.color.meta)), from, s.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        t.setText(s);
        t.setTextSize(19 * scale);
        t.setTextColor(getColor(R.color.text));
        Ui.face(t, Typeface.BOLD);
        t.setBackgroundResource(R.drawable.tile_bg);
        t.setGravity(Gravity.CENTER);
        t.setMaxLines(4);
        t.setMinHeight((int) (120 * d));
        t.setPadding((int) (12 * d), (int) (10 * d), (int) (12 * d), (int) (10 * d));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
        int m = (int) (6 * d);
        lp.setMargins(m, m, m, m);
        t.setLayoutParams(lp);
        t.setClickable(true);
        t.setFocusable(true);
        // the tile picked with the remote grows a little
        t.setOnFocusChangeListener((v, has) -> v.animate().scaleX(has ? 1.07f : 1f).scaleY(has ? 1.07f : 1f).setDuration(120).start());
        t.setOnClickListener(v -> startActivity(new Intent(this, TvPlayerActivity.class)
                .putExtra("url", ch.url).putExtra("name", ch.shown())));
        return t;
    }
}
