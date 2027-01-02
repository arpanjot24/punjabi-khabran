package com.arpanjot.punjabinews;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * The TV home screen (a TV only), worked with a remote and using the whole screen:
 * on top a row of big buttons — the ਖ਼ਬਰਨਾਮਾ, Akashvani, and the debates on air right now (live);
 * then all live channels as a grid; then the debates of the last two days as a grid with their pictures.
 */
public class TvHomeActivity extends Activity {
    private LinearLayout box, rail;
    private ScrollView scroll;
    private float d;
    private int gridW; // the width the grids fill
    private boolean debatesLoading, newsLoading;
    private List<NewsItem> news = new ArrayList<>(); // the day's top stories, for the 📋 row
    private final android.os.Handler main = new android.os.Handler(android.os.Looper.getMainLooper());
    private static final long NEWS_EVERY = 15 * 60_000L; // a TV left on this screen: fresh news this often
    private final Runnable newsTick = () -> loadNews(true);
    private final Runnable changed = () -> { if (!isFinishing()) build(); };

    @Override protected void attachBaseContext(android.content.Context b) { super.attachBaseContext(Ui.withLang(b)); }

    @Override protected void onCreate(Bundle b) {
        Ui.applyLook(this);
        super.onCreate(b);
        d = getResources().getDisplayMetrics().density;
        scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        // safe edges: some TVs cut off the screen's border, so nothing important sits near it
        box.setPadding((int) (20 * d), (int) (27 * d), (int) (48 * d), (int) (32 * d));
        scroll.addView(box);
        // on the left, the list of sections (the remote's ← reaches it, Back jumps to it)
        ScrollView railScroll = new ScrollView(this);
        railScroll.setBackgroundColor(getColor(R.color.bar));
        rail = new LinearLayout(this);
        rail.setOrientation(LinearLayout.VERTICAL);
        rail.setPadding((int) (32 * d), (int) (27 * d), (int) (14 * d), (int) (27 * d));
        railScroll.addView(rail);
        int railW = (int) (230 * d);
        LinearLayout root = new LinearLayout(this);
        root.setBackgroundColor(getColor(R.color.bg));
        root.addView(railScroll, new LinearLayout.LayoutParams(railW, ViewGroup.LayoutParams.MATCH_PARENT));
        root.addView(scroll, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        setContentView(root);
        gridW = getResources().getDisplayMetrics().widthPixels - railW - (int) (68 * d);
        buildRail();
        if (Ui.langChosen(this)) Ui.newLookTip(this);
    }

    private void buildRail() {
        railItem("home", Ui.L("ਘਰ"), true, v -> scroll.smoothScrollTo(0, 0));
        for (int i = 0; i < MainActivity.TAB_NAMES.length; i++) {
            int t = i;
            railItem("tab" + i, MainActivity.TAB_NAMES[i], false, v -> openTab(t));
        }
        if (!BuildConfig.SAFE) railItem("livetv", Ui.L("📺 ਲਾਈਵ ਟੀਵੀ"), false, v -> startActivity(new Intent(this, TvActivity.class)));
        railItem("settings", Ui.L("ਸੈਟਿੰਗਾਂ"), false, v -> SettingsDialog.show(this));
    }

    private void railItem(String tag, String text, boolean on, View.OnClickListener click) {
        TextView t = Ui.railItem(this, text, on, click);
        t.setTag(tag);
        rail.addView(t);
    }

    /** A section from the list: the news screen on that tab. */
    private void openTab(int i) {
        MainActivity m = MainActivity.live;
        if (m != null && !m.isFinishing()) m.showTab(i);
        else startActivity(new Intent(this, MainActivity.class).putExtra("tvTab", i)); // Android had closed it: open it on that tab
        finish();
    }

    /** Back: first to the section list (from there, Back leaves as before). */
    @Override public void onBackPressed() {
        View f = getCurrentFocus();
        View home = rail.findViewWithTag("home");
        if (f != null && f.getParent() != rail && home != null) { home.requestFocus(); return; }
        super.onBackPressed();
    }

    /** The remote's ▶⏸: the ਖ਼ਬਰਨਾਮਾ when nothing plays (while it plays, the player handles the key). */
    @Override public boolean onKeyDown(int key, android.view.KeyEvent e) {
        if (MainActivity.playKey(key) && !Playback.get(this).active()) { play("short"); return true; }
        return super.onKeyDown(key, e);
    }

    @Override protected void onResume() {
        super.onResume();
        Playback.get(this).addListener(changed);
        build();
        loadNews(false);
        if ((Debates.due(this) || Debates.discoverDue(this)) && !debatesLoading) { // fresh lists (in the background)
            debatesLoading = true;
            new Thread(() -> {
                android.content.Context app = getApplicationContext();
                boolean got = Debates.due(app) && Debates.refresh(app);
                if (Debates.discoverDue(app)) {
                    List<Debates.Ep> now = Debates.saved(app);
                    got |= !Debates.discover(app, DebateTaste.topics(app, now, 4)).isEmpty();
                }
                final boolean changedNow = got;
                runOnUiThread(() -> { debatesLoading = false; if (changedNow && !isFinishing()) build(); });
            }, "tv-debates").start();
        }
    }

    @Override protected void onPause() {
        Playback.get(this).removeListener(changed);
        main.removeCallbacks(newsTick);
        super.onPause();
    }

    /** The saved news at once; then fresh news from the papers when it is older than a quarter of an hour. */
    private void loadNews(boolean tick) {
        main.removeCallbacks(newsTick);
        main.postDelayed(newsTick, NEWS_EVERY);
        if (newsLoading) return;
        newsLoading = true;
        android.content.Context app = getApplicationContext();
        new Thread(() -> {
            NewsRepository repo = NewsRepository.get(app);
            List<NewsItem> top = topOf(repo.cached());
            runOnUiThread(() -> { if (!top.equals(news) && !isFinishing()) { news = top; build(); } });
            if (tick || System.currentTimeMillis() - repo.lastFetch() > NEWS_EVERY) {
                try {
                    List<NewsItem> fresh = topOf(repo.refresh());
                    runOnUiThread(() -> { if (!fresh.equals(news) && !isFinishing()) { news = fresh; build(); } });
                } catch (Exception e) { Ui.log("PNTvHome", "refresh failed: " + e); } // the saved news stays
            }
            runOnUiThread(() -> newsLoading = false);
        }, "tv-news").start();
    }

    private static List<NewsItem> topOf(List<NewsItem> all) {
        Importance.prepare(all);
        List<NewsItem> top = Importance.top(all);
        return new ArrayList<>(top.subList(0, Math.min(8, top.size())));
    }

    private void build() {
        View had = getCurrentFocus();
        Object keep = had == null ? null : had.getTag();
        box.removeAllViews();
        Playback pb = Playback.get(this);

        TextView top = new TextView(this);
        top.setText(Ui.L("ਪੰਜਾਬੀ ਖ਼ਬਰਾਂ") + "   ·   " + new java.text.SimpleDateFormat("EEEE, d MMMM",
                Ui.en ? java.util.Locale.ENGLISH : new java.util.Locale("pa", "IN")).format(new java.util.Date()));
        top.setTextSize(24);
        top.setTextColor(getColor(R.color.text));
        Ui.face(top, Typeface.BOLD);
        box.addView(top); // (the news and settings are in the list on the left)

        // ---- the big buttons: listen, and the debates on air right now
        List<View> big = new ArrayList<>();
        if (pb.active()) big.add(tile("now", (pb.paused() ? "⏸  " : "🔊  ") + Ui.L("ਹੁਣ ਚੱਲ ਰਿਹਾ"),
                pb.air() ? Ui.L("📻 ਆਕਾਸ਼ਵਾਣੀ") : Ui.L("🎧 ਖ਼ਬਰਨਾਮਾ"), true, v -> openNow()));
        big.add(tile("short", "▶  " + Ui.L("ਖ਼ਬਰਨਾਮਾ"), Ui.L("ਅੱਜ ਦੀਆਂ ਸੁਰਖ਼ੀਆਂ ਸੁਣੋ"), !pb.active(), v -> play("short")));
        big.add(tile("deep", "▶  " + Ui.L("ਵਿਸਥਾਰ ਵਾਲਾ ਖ਼ਬਰਨਾਮਾ"), Ui.L("ਘੱਟ ਖ਼ਬਰਾਂ, ਪੂਰੀ ਤਸਵੀਰ"), false, v -> play("deep")));
        big.add(tile("radio", Ui.L("📻 ਆਕਾਸ਼ਵਾਣੀ"), Ui.L("ਰੇਡੀਓ ਦਾ ਪੰਜਾਬੀ ਖ਼ਬਰਨਾਮਾ"), false, v -> play("radio")));
        for (Debates.Show s : Debates.onAir()) {
            big.add(tile("air" + s.show, "🔴  " + s.channel, s.show + Ui.L(" · ਹੁਣ ਲਾਈਵ"), false, v -> liveShow(s)));
        }
        grid(null, big, 4, (int) (130 * d));

        // ---- the day's top stories: one press opens the story
        if (!news.isEmpty()) {
            List<View> nt = new ArrayList<>();
            for (NewsItem n : news) nt.add(newsTile(n));
            grid(Ui.L("📋 ਅੱਜ ਦੀਆਂ ਮੁੱਖ ਖ਼ਬਰਾਂ"), nt, 4, 0);
        }

        // ---- live channels
        List<View> tv = new ArrayList<>();
        for (TvChannels.Ch ch : TvChannels.current(this)) {
            tv.add(tile("tv" + ch.url, "▶  " + ch.shown(), ch.hasPunjabi() ? ch.name : "", false, v -> playChannel(ch)));
        }
        grid(Ui.L("📺 ਲਾਈਵ ਚੈਨਲ"), tv, 4, (int) (110 * d));

        // ---- debates: the last two days, newest day first, the most watched first
        List<Debates.Ep> eps = new ArrayList<>();
        java.util.Set<String> off = Debates.off(this);
        long since = System.currentTimeMillis() - 48 * 3600_000L;
        for (Debates.Ep e : Debates.saved(this)) if (e.time >= since && !off.contains(e.show.channel)) eps.add(e);
        eps.sort((a, c) -> {
            int k = Long.compare(Ui.dayStart(c.time), Ui.dayStart(a.time));
            return k != 0 ? k : Double.compare(c.perHour(), a.perHour());
        });
        if (eps.isEmpty()) {
            grid(Ui.L("🗣 ਬਹਿਸਾਂ"), java.util.Collections.singletonList(tile("debwait",
                    debatesLoading ? Ui.L("ਬਹਿਸਾਂ ਲੱਭ ਰਹੇ ਹਾਂ…") : Ui.L("ਬਹਿਸਾਂ ਨਹੀਂ ਮਿਲੀਆਂ"), "", false, v -> { })), 4, (int) (90 * d));
        } else {
            // ⭐ for you: learnt from what is watched (and for how long)
            List<Debates.Ep> mine = DebateTaste.forYou(this, eps, 8);
            java.util.Set<String> shown = new java.util.HashSet<>();
            List<View> fy = new ArrayList<>();
            for (Debates.Ep e : mine) { fy.add(debateTile(e)); shown.add(e.vid); }
            grid(DebateTaste.known(this) ? Ui.L("⭐ ਤੁਹਾਡੇ ਲਈ") : Ui.L("⭐ ਹੁਣ ਸਭ ਤੋਂ ਵੱਧ ਵੇਖੀਆਂ"), fy, 4, 0);
            // 🔎 the same topics on channels not in the list
            List<Debates.Ep> other = DebateTaste.forYou(this, Debates.found(this), 8);
            List<View> ot = new ArrayList<>();
            for (Debates.Ep e : other) if (shown.add(e.vid)) ot.add(debateTile(e));
            if (!ot.isEmpty()) grid(Ui.L("🔎 ਹੋਰ ਚੈਨਲਾਂ ਤੋਂ"), ot, 4, 0);
            // 🗣 all the others
            List<View> deb = new ArrayList<>();
            for (Debates.Ep e : eps) if (!shown.contains(e.vid)) deb.add(debateTile(e));
            if (!deb.isEmpty()) grid(Ui.L("🗣 ਸਾਰੀਆਂ ਬਹਿਸਾਂ"), deb, 4, 0);
        }

        View again = keep == null ? null : box.findViewWithTag(keep);
        if (had != null && had.getParent() == rail) { } // (the remote stays on the section list)
        else if (again != null) again.requestFocus();
        else { // a fresh start: the top, on ▶ ਖ਼ਬਰਨਾਮਾ (or what is playing)
            View f = box.findViewWithTag(pb.active() ? "now" : "short");
            if (f != null) f.requestFocus();
            scroll.post(() -> scroll.scrollTo(0, 0));
        }
    }

    /** Tiles in rows of {@code cols}, filling the width; a short last row keeps the tiles the same size. */
    private void grid(String title, List<View> tiles, int cols, int height) {
        if (title != null) {
            TextView h = new TextView(this);
            Ui.icons(h, title);
            h.setTextSize(20);
            h.setTextColor(getColor(R.color.accent));
            Ui.face(h, Typeface.BOLD);
            h.setPadding((int) (4 * d), (int) (20 * d), 0, (int) (4 * d));
            box.addView(h);
        } else {
            View gap = new View(this);
            box.addView(gap, new LinearLayout.LayoutParams(1, (int) (14 * d)));
        }
        LinearLayout row = null;
        for (View t : tiles) {
            if (row == null || row.getChildCount() == cols) {
                if (row != null) fill(row, cols);
                row = new LinearLayout(this);
                row.setBaselineAligned(false);
                box.addView(row);
            }
            int m = (int) (7 * d);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, height > 0 ? height : ViewGroup.LayoutParams.MATCH_PARENT, 1f);
            lp.setMargins(m, m, m, m);
            row.addView(t, lp);
        }
        if (row != null) fill(row, cols);
    }

    private void fill(LinearLayout row, int cols) {
        while (row.getChildCount() < cols) {
            View gap = new View(this);
            int m = (int) (7 * d);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
            lp.setMargins(m, m, m, m);
            row.addView(gap, lp);
        }
    }

    private TextView tile(String tag, String title, String sub, boolean first, View.OnClickListener click) {
        TextView t = new TextView(this);
        android.text.SpannableStringBuilder s = new android.text.SpannableStringBuilder(title);
        if (sub != null && !sub.isEmpty()) {
            int from = s.length();
            s.append("\n").append(sub);
            s.setSpan(new android.text.style.AbsoluteSizeSpan(15, true), from, s.length(), 0);
            s.setSpan(new android.text.style.ForegroundColorSpan(getColor(R.color.meta)), from, s.length(), 0);
        }
        Ui.icons(t, s);
        t.setTextSize(19);
        t.setTextColor(getColor(R.color.text));
        Ui.face(t, Typeface.BOLD);
        t.setMaxLines(4);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setBackgroundResource(R.drawable.tile_bg);
        t.setPadding((int) (16 * d), (int) (10 * d), (int) (16 * d), (int) (10 * d));
        focusable(t, tag, click);
        if (first) t.post(() -> { View f = getCurrentFocus(); if (f == null || f.getParent() != rail) t.requestFocus(); });
        return t;
    }

    /** A story: its picture, its headline, the paper and how long ago. */
    private View newsTile(NewsItem n) {
        LinearLayout t = new LinearLayout(this);
        t.setOrientation(LinearLayout.VERTICAL);
        t.setBackgroundResource(R.drawable.tile_bg);
        int p = (int) (8 * d);
        t.setPadding(p, p, p, p);
        if (n.image != null && !n.image.isEmpty()) {
            ImageView pic = new ImageView(this);
            pic.setScaleType(ImageView.ScaleType.CENTER_CROP);
            pic.setBackgroundColor(getColor(R.color.placeholder));
            int w = gridW / 4 - (int) (30 * d);
            t.addView(pic, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, w * 9 / 16));
            ImageLoader.get(this).load(pic, n.image, null);
        }
        TextView h = new TextView(this);
        h.setText(EnglishNews.title(n));
        h.setTextSize(17);
        h.setTextColor(getColor(R.color.text));
        Ui.face(h, Typeface.BOLD);
        h.setMaxLines(3);
        h.setEllipsize(android.text.TextUtils.TruncateAt.END);
        h.setPadding(0, p, 0, 0);
        t.addView(h);
        TextView m = new TextView(this);
        m.setText(Ui.L(n.source) + "  ·  " + Ui.ago(n.time));
        m.setTextSize(13);
        m.setTextColor(getColor(R.color.meta));
        m.setMaxLines(1);
        t.addView(m);
        if (Ui.isRead(this, n.id)) t.setAlpha(0.6f);
        focusable(t, "news" + n.id, v -> {
            Playback.get(this).pause();
            Ui.markRead(this, n.id);
            MainActivity.opened = n;
            MainActivity.openedMates = null;
            MainActivity.resumeAt = null;
            startActivity(new Intent(this, ArticleActivity.class));
        });
        return t;
    }

    /** A debate: its picture from YouTube, its heading, the channel and length. */
    private View debateTile(Debates.Ep e) {
        LinearLayout t = new LinearLayout(this);
        t.setOrientation(LinearLayout.VERTICAL);
        t.setBackgroundResource(R.drawable.tile_bg);
        int p = (int) (8 * d);
        t.setPadding(p, p, p, p);
        ImageView pic = new ImageView(this);
        pic.setScaleType(ImageView.ScaleType.CENTER_CROP);
        pic.setBackgroundColor(0xFF000000);
        int w = gridW / 4 - (int) (30 * d);
        t.addView(pic, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, w * 9 / 16));
        ImageLoader.get(this).load(pic, "https://i.ytimg.com/vi/" + e.vid + "/mqdefault.jpg", null);
        TextView h = new TextView(this);
        h.setText(e.title);
        h.setTextSize(16);
        h.setTextColor(getColor(R.color.text));
        Ui.face(h, Typeface.BOLD);
        h.setMaxLines(2);
        h.setEllipsize(android.text.TextUtils.TruncateAt.END);
        h.setPadding(0, p, 0, 0);
        t.addView(h);
        TextView m = new TextView(this);
        String len = e.length();
        m.setText(e.show.channel + "  ·  " + Ui.ago(e.time) + (len.isEmpty() ? "" : "  ·  " + len));
        m.setTextSize(13);
        m.setTextColor(getColor(R.color.meta));
        m.setMaxLines(1);
        t.addView(m);
        focusable(t, "deb" + e.vid, v -> {
            Playback.get(this).pause();
            startActivity(DebateTaste.intent(this, e));
        });
        return t;
    }

    private void focusable(View t, String tag, View.OnClickListener click) {
        t.setTag(tag);
        t.setFocusable(true);
        t.setClickable(true);
        t.setOnClickListener(click);
        t.setOnFocusChangeListener((v, has) -> v.animate().scaleX(has ? 1.05f : 1f).scaleY(has ? 1.05f : 1f).setDuration(120).start());
    }

    private void play(String what) {
        MainActivity m = MainActivity.live;
        if (m == null || m.isFinishing()) { // Android had closed the news screen: it opens, gets ready and plays
            startActivity(new Intent(this, MainActivity.class).putExtra("tvPlay", what));
            return;
        }
        m.tvPlay(what);
        openNow();
    }

    private void openNow() { startActivity(new Intent(this, TvNowActivity.class)); }

    private void playChannel(TvChannels.Ch ch) {
        Playback.get(this).stop();
        startActivity(new Intent(this, TvPlayerActivity.class).putExtra("url", ch.url).putExtra("name", ch.shown()));
    }

    /** A debate on air now: its channel's live stream (or the channel list when the stream is not known). */
    private void liveShow(Debates.Show s) {
        for (TvChannels.Ch c : TvChannels.current(this))
            if (c.name.toLowerCase(java.util.Locale.ROOT).contains(s.live)) { playChannel(c); return; }
        startActivity(new Intent(this, TvActivity.class));
    }
}
