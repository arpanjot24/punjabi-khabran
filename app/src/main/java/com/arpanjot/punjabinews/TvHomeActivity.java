package com.arpanjot.punjabinews;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * The TV home screen, worked with a remote: listening first (the ਖ਼ਬਰਨਾਮਾ, Akashvani, editorials read aloud),
 * then the debates, live TV, and reading the news. Rows of big tiles; the picked tile has a coloured edge.
 */
public class TvHomeActivity extends Activity {
    private LinearLayout box;
    private float d;
    private final Runnable changed = () -> { if (!isFinishing()) build(); };

    @Override protected void attachBaseContext(android.content.Context b) { super.attachBaseContext(Ui.withLang(b)); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        d = getResources().getDisplayMetrics().density;
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(getColor(R.color.bg));
        scroll.setFillViewport(true);
        box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding((int) (32 * d), (int) (20 * d), (int) (32 * d), (int) (32 * d));
        scroll.addView(box);
        setContentView(scroll);
    }

    @Override protected void onResume() {
        super.onResume();
        Playback.get(this).addListener(changed);
        build();
    }

    @Override protected void onPause() { Playback.get(this).removeListener(changed); super.onPause(); }

    private void build() {
        View had = getCurrentFocus();
        Object keep = had == null ? null : had.getTag();
        box.removeAllViews();
        Playback pb = Playback.get(this);

        TextView top = new TextView(this);
        top.setText(Ui.L("ਪੰਜਾਬੀ ਖ਼ਬਰਾਂ") + "   ·   " + new java.text.SimpleDateFormat("EEEE, d MMMM", Ui.en ? java.util.Locale.ENGLISH : new java.util.Locale("pa", "IN")).format(new java.util.Date()));
        top.setTextSize(26);
        top.setTextColor(getColor(R.color.text));
        Ui.face(top, Typeface.BOLD);
        top.setPadding(0, 0, 0, (int) (8 * d));
        box.addView(top);

        // ---- 🎧 listen
        List<View> listen = new ArrayList<>();
        if (pb.active()) {
            String what = pb.air() ? Ui.L("📻 ਆਕਾਸ਼ਵਾਣੀ") : Ui.L("🎧 ਖ਼ਬਰਨਾਮਾ");
            listen.add(tile("now", (pb.paused() ? "⏸  " : "🔊  ") + Ui.L("ਹੁਣ ਚੱਲ ਰਿਹਾ"), what, true, v -> openNow()));
        }
        listen.add(tile("short", "▶  " + Ui.L("ਛੋਟਾ ਖ਼ਬਰਨਾਮਾ"), Ui.L("ਅੱਜ ਦੀਆਂ ਸੁਰਖ਼ੀਆਂ, ਹਰ ਖ਼ਬਰ ਦੀਆਂ ਇੱਕ-ਦੋ ਗੱਲਾਂ"), !pb.active(), v -> play("short")));
        listen.add(tile("deep", "▶  " + Ui.L("ਵਿਸਥਾਰ ਵਾਲਾ ਖ਼ਬਰਨਾਮਾ"), Ui.L("ਘੱਟ ਖ਼ਬਰਾਂ, ਹਰ ਖ਼ਬਰ ਦੀ ਪੂਰੀ ਤਸਵੀਰ"), false, v -> play("deep")));
        listen.add(tile("radio", Ui.L("📻 ਆਕਾਸ਼ਵਾਣੀ"), Ui.L("ਰੇਡੀਓ ਦਾ ਤਾਜ਼ਾ ਪੰਜਾਬੀ ਖ਼ਬਰਨਾਮਾ"), false, v -> play("radio")));
        row(Ui.L("🎧 ਸੁਣੋ"), listen);

        // ---- 📝 editorials, read aloud on their page
        List<View> lekh = new ArrayList<>();
        int n = 0;
        for (NewsItem it : NewsRepository.get(this).cached()) {
            if ((it.cats & NewsRepository.CAT_LEKH) == 0) continue;
            lekh.add(tile("lekh" + it.id, "▶  " + EnglishNews.title(it), Ui.L(it.source) + "  ·  " + Ui.ago(it.time), false, v -> readAloud(it)));
            if (++n == 10) break;
        }
        if (!lekh.isEmpty()) row(Ui.L("📝 ਲੇਖ ਸੁਣੋ"), lekh);

        // ---- 🗣 debates: what is watched most right now first
        List<Debates.Ep> eps = new ArrayList<>();
        java.util.Set<String> off = Debates.off(this);
        long since = System.currentTimeMillis() - 36 * 3600_000L;
        for (Debates.Ep e : Debates.saved(this)) if (e.time >= since && !off.contains(e.show.channel)) eps.add(e);
        eps.sort((a, c) -> Double.compare(c.perHour(), a.perHour()));
        List<View> deb = new ArrayList<>();
        for (Debates.Ep e : eps) {
            String len = e.length();
            deb.add(tile("deb" + e.vid, e.title, e.show.channel + "  ·  " + e.show.show + (len.isEmpty() ? "" : "  ·  " + len), false,
                    v -> { Playback.get(this).pause(); startActivity(new Intent(this, VideoActivity.class).putExtra("yt", e.vid)
                            .putExtra("title", e.title).putExtra("label", e.show.channel + " · " + e.show.show)); }));
            if (deb.size() == 12) break;
        }
        if (!deb.isEmpty()) row(Ui.L("🗣 ਬਹਿਸਾਂ"), deb);

        // ---- 📺 live TV
        List<View> tv = new ArrayList<>();
        for (TvChannels.Ch ch : TvChannels.current(this)) {
            tv.add(tile("tv" + ch.url, "▶  " + ch.shown(), ch.hasPunjabi() ? ch.name : "", false, v -> {
                Playback.get(this).stop();
                startActivity(new Intent(this, TvPlayerActivity.class).putExtra("url", ch.url).putExtra("name", ch.shown()));
            }));
            if (tv.size() == 10) break;
        }
        tv.add(tile("tvall", Ui.L("ਸਾਰੇ ਚੈਨਲ ›"), "", false, v -> startActivity(new Intent(this, TvActivity.class))));
        row(Ui.L("📺 ਲਾਈਵ ਟੀਵੀ"), tv);

        // ---- 📰 read
        List<View> read = new ArrayList<>();
        read.add(tile("read", Ui.L("📰 ਖ਼ਬਰਾਂ ਪੜ੍ਹੋ"), Ui.L("ਐਪ ਦਾ ਆਮ ਖ਼ਬਰਾਂ ਵਾਲਾ ਪੰਨਾ"), false, v -> finish()));
        row(Ui.L("📰 ਪੜ੍ਹੋ"), read);

        // the remote stays on the tile it was on (or starts on the first one)
        View again = keep == null ? null : box.findViewWithTag(keep);
        if (again != null) again.requestFocus();
    }

    /** A titled row of tiles that scrolls sideways. */
    private void row(String title, List<View> tiles) {
        TextView h = new TextView(this);
        Ui.icons(h, title);
        h.setTextSize(20);
        h.setTextColor(getColor(R.color.accent));
        Ui.face(h, Typeface.BOLD);
        h.setPadding((int) (4 * d), (int) (18 * d), 0, (int) (6 * d));
        box.addView(h);
        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        hs.setClipToPadding(false);
        LinearLayout r = new LinearLayout(this);
        r.setBaselineAligned(false); // (lined up by text, the tiles would shift and be cut off)
        r.setPadding((int) (6 * d), (int) (8 * d), (int) (6 * d), (int) (8 * d));
        for (View t : tiles) r.addView(t);
        hs.addView(r);
        box.addView(hs);
    }

    private TextView tile(String tag, String title, String sub, boolean first, View.OnClickListener click) {
        TextView t = new TextView(this);
        android.text.SpannableStringBuilder s = new android.text.SpannableStringBuilder(title);
        if (sub != null && !sub.isEmpty()) {
            int from = s.length();
            s.append("\n").append(sub);
            s.setSpan(new android.text.style.AbsoluteSizeSpan(15, true), from, s.length(), 0);
            s.setSpan(new android.text.style.ForegroundColorSpan(getColor(R.color.meta)), from, s.length(), 0);
            s.setSpan(new android.text.style.StyleSpan(Typeface.NORMAL), from, s.length(), 0);
        }
        Ui.icons(t, s);
        t.setTextSize(20);
        t.setTextColor(getColor(R.color.text));
        Ui.face(t, Typeface.BOLD);
        t.setMaxLines(5);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setBackgroundResource(R.drawable.tile_bg);
        t.setPadding((int) (18 * d), (int) (14 * d), (int) (18 * d), (int) (14 * d));
        // four tiles fill a row edge to edge (the screen less its margins)
        int w = (int) ((getResources().getDisplayMetrics().widthPixels - findViewById(android.R.id.content).getPaddingLeft() * 2
                - (2 * 32 + 2 * 6 + 4 * 16) * d) / 4);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Math.max((int) (200 * d), w), (int) (170 * d));
        lp.setMargins((int) (8 * d), 0, (int) (8 * d), 0);
        t.setLayoutParams(lp);
        t.setTag(tag);
        t.setFocusable(true);
        t.setClickable(true);
        t.setOnClickListener(click);
        t.setOnFocusChangeListener((v, has) -> v.animate().scaleX(has ? 1.08f : 1f).scaleY(has ? 1.08f : 1f).setDuration(120).start());
        if (first) t.post(t::requestFocus);
        return t;
    }

    private void play(String what) {
        MainActivity m = MainActivity.live;
        if (m == null || m.isFinishing()) { finish(); return; }
        m.tvPlay(what);
        openNow();
    }

    private void openNow() { startActivity(new Intent(this, TvNowActivity.class)); }

    /** An editorial on its page, read aloud from the start. */
    private void readAloud(NewsItem it) {
        Playback.get(this).stop();
        Ui.markRead(this, it.id);
        MainActivity.opened = it;
        MainActivity.autoplayArticle = true;
        startActivity(new Intent(this, ArticleActivity.class));
    }
}
