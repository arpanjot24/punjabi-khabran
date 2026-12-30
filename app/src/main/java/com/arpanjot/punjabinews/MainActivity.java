package com.arpanjot.punjabinews;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.SpannableStringBuilder;
import android.text.style.ForegroundColorSpan;
import android.text.style.LeadingMarginSpan;
import android.text.style.RelativeSizeSpan;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AbsListView;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Scrolling list of news cards; each card shows the story's key points in full. Pull down at the top to refresh. */
public class MainActivity extends Activity {
    // tab 0 is the short list of the day's most important stories (not a category)
    // tab 0: every headline in one compact list; tab 1 (opens first): the day's most important stories
    // the last "tab" opens the archive of earlier days instead of a list
    // Ui.L("🗣 ਬਹਿਸਾਂ"): the TV channels' daily debates (family version only); live TV is the 📺 button in the top bar
    private static final int HEADLINES = -1, IMPORTANT = 0, ARCHIVE = -2, DEBATES = -3, DEFAULT_TAB = 1;
    private static final String[] BASE_NAMES = {Ui.L("📋 ਸੁਰਖ਼ੀਆਂ"), Ui.L("⭐ ਅਹਿਮ"), Ui.L("ਲੇਖ"), Ui.L("🔬 ਵਿਗਿਆਨ"), Ui.L("💰 ਪੈਸਾ"), Ui.L("ਮੁੱਖ ਖ਼ਬਰਾਂ"), Ui.L("ਪੰਜਾਬ"), Ui.L("ਦੇਸ਼"),
            Ui.L("ਦੁਨੀਆ"), Ui.L("ਖੇਡਾਂ"), Ui.L("📅 ਪੁਰਾਣੀਆਂ")};
    private static final int[] BASE_CATS = {HEADLINES, IMPORTANT, NewsRepository.CAT_LEKH, NewsRepository.CAT_VIGYAN,
            NewsRepository.CAT_PAISA, NewsRepository.CAT_MAIN, NewsRepository.CAT_PUNJAB, NewsRepository.CAT_DESH, NewsRepository.CAT_DUNIYA,
            NewsRepository.CAT_KHED, ARCHIVE};
    static final String[] TAB_NAMES = tabNames(); // (also the TV home's section list)
    private static final int[] TAB_CATS = tabCats();

    /** The 🗣 ਬਹਿਸਾਂ tab sits right after ⭐ ਅਹਿਮ; the public "share" version has no TV. */
    private static String[] tabNames() {
        List<String> l = new ArrayList<>(java.util.Arrays.asList(BASE_NAMES));
        if (!BuildConfig.SAFE) l.add(2, Ui.L("🗣 ਬਹਿਸਾਂ"));
        return l.toArray(new String[0]);
    }

    private static int[] tabCats() {
        if (BuildConfig.SAFE) return BASE_CATS;
        int[] r = new int[BASE_CATS.length + 1];
        System.arraycopy(BASE_CATS, 0, r, 0, 2);
        r[2] = DEBATES;
        System.arraycopy(BASE_CATS, 2, r, 3, BASE_CATS.length - 2);
        return r;
    }

    /** One small card at the end of ⭐ ਅਹਿਮ listing the day's handout announcements, by state. */
    private static final class Freebies {
        final java.util.Map<String, List<NewsItem>> byState;
        Freebies(java.util.Map<String, List<NewsItem>> byState) { this.byState = byState; }
    }

    /** A story shown as a numbered headline only (ਸੁਰਖ਼ੀਆਂ tab). */
    private static final class Headline {
        final NewsItem n;
        final int no;
        final Set<String> w;
        /** The same story from other papers, shown as "+2 ਹੋਰ ਅਖ਼ਬਾਰ" on this line instead of lines of their own. */
        final List<NewsItem> more = new ArrayList<>();
        List<String[]> extras; // the other papers' new facts (worked out once)
        Headline(NewsItem n, int no) { this.n = n; this.no = no; this.w = words(n.title); }
    }

    /** The line already showing this topic (another paper's version of it, or the same event), or null. */
    private static Headline sameAs(List<Headline> shown, NewsItem n) {
        if (topicIx == null) {
            for (Headline h : shown) if (sameStory(words(n.title), h.w)) return h;
            return null;
        }
        // only the lines sharing one of this headline's rare words can be the same topic
        java.util.Set<Headline> cand = new java.util.LinkedHashSet<>();
        for (String w : topicIx.title(n)) {
            if (!topicIx.rare(w)) continue;
            List<Headline> l = byWord.get(w);
            if (l != null) cand.addAll(l);
        }
        for (Headline h : shown) if (cand.contains(h) && Topics.same(topicIx, n, h.n)) return h;
        return null;
    }

    /** Each line by the rare words of its headline (for sameAs). */
    private static final java.util.Map<String, List<Headline>> byWord = new java.util.HashMap<>();

    private static void indexLine(Headline h) {
        if (topicIx == null) return;
        for (String w : topicIx.title(h.n)) if (topicIx.rare(w)) byWord.computeIfAbsent(w, k -> new ArrayList<>()).add(h);
    }

    /** The day's words (which are rare, so name a story), made with each plan. */
    private static Topics.Index topicIx;
    /** Each ਸੁਰਖ਼ੀਆਂ line's other papers on the same topic (by the line's story id): their extra facts are told too. */
    static java.util.Map<String, List<NewsItem>> topicMates = new java.util.HashMap<>();
    /** The other papers of the story just opened (the story page adds their extra facts). */
    static List<NewsItem> openedMates;

    /** The Ui.L("▶ ਖ਼ਬਰਨਾਮਾ ਸੁਣੋ") button row at the top of ਸੁਰਖ਼ੀਆਂ. */
    private static final Object BULLETIN_BUTTON = new Object();
    /** The Ui.L("📅 ਪੁਰਾਣੀਆਂ ਖ਼ਬਰਾਂ") button row at the end of the lists. */
    private static final Object ARCHIVE_BUTTON = new Object();
    /** The Ui.L("📻 ਆਕਾਸ਼ਵਾਣੀ ਜਲੰਧਰ") button row under the ਖ਼ਬਰਨਾਮਾ button. */
    private static final Object RADIO_BUTTON = new Object();
    /** The Ui.L("📺 ਪੰਜਾਬ ਟੈਲੀਵਿਜ਼ਨ · ਤਾਜ਼ਾ ਵੀਡੀਓ") row under the radio. */
    private static final Object VIDEO_BUTTON = new Object();

    /**
     * One part of the ਖ਼ਬਰਨਾਮਾ (and a group in the ਸੁਰਖ਼ੀਆਂ list). Its stories are chosen before the bulletin
     * starts: the best first, at least {@code atLeast}, then more while they are worth it ({@code minRank})
     * and fit in the part's time ({@code budgetMs}, plus whatever earlier parts left unused).
     */
    private static final class Segment {
        final String header, topic; // topic: Ui.L("ਪੰਜਾਬ ਦੀਆਂ ਖ਼ਬਰਾਂ") → Ui.L("ਹੁਣ ਪੰਜਾਬ ਦੀਆਂ ਖ਼ਬਰਾਂ।")
        final long budgetMs;
        final int atLeast, max, deep; // the first `deep` stories get two key points instead of one
        final double minRank;
        final boolean spoken;
        final List<NewsItem> pool = new ArrayList<>();  // candidates, best first
        final List<NewsItem> items = new ArrayList<>(); // what is read out (or listed, for unspoken groups)
        final List<Integer> numbers = new ArrayList<>();
        Segment(String header, String topic, long budgetMs, int atLeast, int max, int deep, double minRank) {
            this.header = header; this.topic = topic; this.budgetMs = budgetMs;
            this.atLeast = atLeast; this.max = max; this.deep = deep; this.minRank = minRank; this.spoken = true;
        }
        Segment(String header) {
            this.header = header; this.topic = null; this.budgetMs = 0;
            this.atLeast = 0; this.max = 0; this.deep = 0; this.minRank = 0; this.spoken = false;
        }
    }

    /** Today's news, grouped and ordered as the ਖ਼ਬਰਨਾਮਾ reads them (also how the ਸੁਰਖ਼ੀਆਂ list shows them). */
    private final List<Segment> plan = new ArrayList<>();
    /** Every story the bulletin will read, for the Ui.L("ਖ਼ਬਰ 8") label on the stop button. */
    private final java.util.Map<String, Integer> bulletinNo = new java.util.HashMap<>();
    /** The numbers of the bulletin now playing (the list may be rebuilt meanwhile). */
    private java.util.Map<String, Integer> playingNo = new java.util.HashMap<>();
    /** The app-wide player: outlives this screen, so listening goes on in the background. */
    private Playback playback;
    private Runnable playChanged;
    /** ਨਾਲ-ਨਾਲ ਸਕ੍ਰੋਲ: the list follows the story the ਖ਼ਬਰਨਾਮਾ is reading (a touch pauses it for 7 seconds). */
    private Follow follow;
    private String followedStory;
    /** Estimated length of the planned bulletin; stories already heard or read today. */
    private long bulletinMs;
    private int heardToday;
    /** Punjabi letters the voice says per second at normal speed (measured on the phone, pauses excluded). */
    private static final double CHARS_PER_SEC = 11.5; // from nine recorded lines: 402 letters in 27.8 s at 1.3 x 0.95 speed
    /** The longest the bulletin may grow on a busy day. */
    private static final long MAX_BULLETIN_MS = 10 * 60_000L;
    private static final int DEEP_POINTS = 6; // key sentences per story in the detailed ਖ਼ਬਰਨਾਮਾ
    private static final long STALE_MS = 15 * 60 * 1000L;

    /** Story picked from a card, handed to ArticleActivity. */
    static NewsItem opened;
    /** The news screen while it is open (the TV home asks it to start the ਖ਼ਬਰਨਾਮਾ or Akashvani). */
    static MainActivity live;

    /** From the TV home: "short" / "deep" ਖ਼ਬਰਨਾਮਾ, or "radio" (Akashvani). */
    /** The TV home's section list: that tab (the archive opens its own screen). */
    void showTab(int i) { View t = tabs.getChildAt(i); if (t != null) t.performClick(); }

    /** A TV: the remote's ▶⏸ starts the ਖ਼ਬਰਨਾਮਾ when nothing plays (while it plays, the player handles the key). */
    static boolean playKey(int key) {
        return key == android.view.KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE || key == android.view.KeyEvent.KEYCODE_MEDIA_PLAY;
    }

    @Override public boolean onKeyDown(int key, android.view.KeyEvent e) {
        if (Ui.tv(this) && playKey(key) && !playback.active()) { tvPlay("short"); return true; }
        return super.onKeyDown(key, e);
    }

    void tvPlay(String what) {
        if (what.equals("radio")) { speaker.stop(); if (!radio.isPlaying()) radio.toggle(); return; }
        Ui.prefs(this).edit().putString("bulletinMode", what.equals("deep") ? "deep" : "short").apply();
        if (speaker.isSpeaking("bulletin")) speaker.stop();
        for (int i = 0; i < TAB_CATS.length; i++) if (TAB_CATS[i] == HEADLINES) { tab = i; break; }
        buildTabs();
        show(); // (plans the ਖ਼ਬਰਨਾਮਾ afresh)
        toggleBulletin();
    }
    /** The card's sentence being read when it was opened: the story screen goes on reading from there. */
    static String resumeAt;
    /** Testing only (debug builds): the story screen starts reading by itself. */
    static boolean autoplayArticle;

    private final ExecutorService bg = Executors.newSingleThreadExecutor();
    private final ExecutorService details = Executors.newFixedThreadPool(3);
    private final Set<String> loading = new HashSet<>();
    private final Handler main = new Handler(Looper.getMainLooper());
    private NewsRepository repo;
    private List<NewsItem> all = new ArrayList<>();
    private final List<Object> rows = new ArrayList<>(); // String = day heading, NewsItem = story
    private final List<Integer> storyNo = new ArrayList<>(); // for each row: stories up to and including it
    private int storyCount;
    private int tab = DEFAULT_TAB;
    private float scale;

    private ListView list;
    private TextView empty, counter;
    private PullRefreshLayout pull;
    private LinearLayout tabs;
    private Adapter adapter;
    private final Runnable redraw = () -> adapter.notifyDataSetChanged();
    private Speaker speaker;
    private Radio radio;
    private View mini;
    private boolean scrolling;
    private long lastScrollEnd;

    @Override protected void attachBaseContext(android.content.Context b) { super.attachBaseContext(Ui.withLang(b)); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.orient(this);
        if (BuildConfig.DEBUG && getIntent().hasExtra("forceTv")) // testing: "--ez forceTv true/false"
            Ui.prefs(this).edit().putBoolean("forceTv", getIntent().getBooleanExtra("forceTv", false)).commit();
        setContentView(R.layout.activity_main);
        Ui.tvScreen(this);
        if (Ui.tv(this)) tvTop();
        repo = NewsRepository.get(this);
        scale = Ui.scale(this);
        list = findViewById(R.id.list);
        Ui.readingWidth(list, twoColumns() ? 1700 : tabletCards() ? 1100 : 760);
        empty = findViewById(R.id.empty);
        counter = findViewById(R.id.counter);
        pull = findViewById(R.id.pull);
        tabs = findViewById(R.id.tabs);

        TextView footer = new TextView(this);
        footer.setText(R.string.about);
        footer.setTextSize(15);
        footer.setTextColor(getColor(R.color.meta));
        footer.setGravity(Gravity.CENTER);
        footer.setLineSpacing(0, 1.3f);
        int pad = (int) (24 * getResources().getDisplayMetrics().density);
        footer.setPadding(pad, pad, pad, pad);
        footer.setAutoLinkMask(android.text.util.Linkify.EMAIL_ADDRESSES); // tap the address to write an email
        footer.setText(getString(R.string.about));
        footer.setMovementMethod(android.text.method.LinkMovementMethod.getInstance());
        list.addFooterView(footer, null, false);

        adapter = new Adapter();
        list.setAdapter(adapter);
        list.setItemsCanFocus(true); // a TV remote moves between the buttons on the cards
        follow = new Follow(this::scrollToStory);
        playChanged = () -> { if (!isFinishing()) { adapter.notifyDataSetChanged(); updateMini(); followBulletin(); } };
        playback = Playback.get(this);
        speaker = playback.speaker;
        radio = playback.radio;
        playingNo = playback.numbers; // (a bulletin may already be playing from before this screen was opened)
        playback.addListener(playChanged);
        mini = findViewById(R.id.mini);
        if (radio.label() == null) details.execute(() -> radio.check(onWifi()));
        details.execute(this::checkVideo);
        if (Ui.tv(this)) list.setItemsCanFocus(true); // a TV: the remote reaches 👍 👎 🔊 and ਪੂਰੀ ਖ਼ਬਰ in each card
        list.setOnScrollListener(new AbsListView.OnScrollListener() {
            @Override public void onScrollStateChanged(AbsListView v, int state) {
                scrolling = state != SCROLL_STATE_IDLE;
                if (!scrolling) lastScrollEnd = SystemClock.uptimeMillis();
            }
            @Override public void onScroll(AbsListView v, int first, int visible, int total) { onScrolled(first, visible); }
        });

        // "am start … --ei tab 6" opens a given tab (for checking from a computer)
        tab = Math.max(0, Math.min(TAB_NAMES.length - 1, getIntent().getIntExtra("tab", DEFAULT_TAB)));
        if (TAB_CATS[tab] == ARCHIVE) tab = DEFAULT_TAB;
        buildTabs();
        pull.setListener(this::refresh);
        findViewById(R.id.settings).setOnClickListener(v -> SettingsDialog.show(this));
        // 🌐 one tap between ਪੰਜਾਬੀ and English (the same switch as ⚙ → Language)
        TextView lang = findViewById(R.id.langButton);
        lang.setText(Ui.en ? "ਪੰਜਾਬੀ" : "🌐 English");
        lang.setOnClickListener(v -> {
            android.widget.Toast.makeText(this, Ui.en ? "ਪੰਜਾਬੀ…" : "Switching to English…", android.widget.Toast.LENGTH_SHORT).show();
            v.postDelayed(() -> Ui.setLang(this, !Ui.en), 350);
        });
        TextView tvb = findViewById(R.id.tvButton);
        if (BuildConfig.SAFE) tvb.setVisibility(View.GONE);
        else { Ui.icons(tvb, tabletCards() ? Ui.L("📺 ਟੀਵੀ") : "📺"); tvb.setOnClickListener(v -> openTv()); }
        if (!Ui.tv(this)) slimTop();
        findViewById(R.id.slowerAll).setOnClickListener(v -> changeSpeed(-1));
        findViewById(R.id.fasterAll).setOnClickListener(v -> changeSpeed(1));
        showSpeed();
        findViewById(R.id.smaller).setOnClickListener(v -> changeSize(-1));
        findViewById(R.id.bigger).setOnClickListener(v -> changeSize(1));
        findViewById(R.id.title).setOnClickListener(v -> list.setSelection(0));

        bg.execute(() -> {
            List<NewsItem> cached = repo.cached();
            main.post(() -> { // the stories at once (ਸੁਰਖ਼ੀਆਂ and ⭐ ਅਹਿਮ a moment later, when ready)
                all = cached;
                show();
                openFromAlert(getIntent());
                if (System.currentTimeMillis() - repo.lastFetch() > STALE_MS || cached.isEmpty()) refresh();
            });
            Importance.prepare(cached); // every story's checks, off the screen's thread
            main.post(() -> { readyList = cached; if (all == cached && !isFinishing()) show(); });
        });
        ImageLoader.get(this).prune(4L * 86400000L);
        NewsAlert.schedule(this); // news notifications, a few times a day
        NewsRefresh.schedule(this); // the news gathered in the background, so it is fresh on opening
        live = this;
        if (b == null && Ui.tv(this) && Ui.langChosen(this)) startActivity(new Intent(this, TvHomeActivity.class)); // a TV: its own home screen
        if (!Ui.langChosen(this)) Ui.askLang(this); // first start: ਪੰਜਾਬੀ or English?
        else Updater.checkDaily(this); // a newer version on GitHub? a popup each time the app opens
        NewsRepository.removeOldAi(this); // (the AI summaries were taken out: free their space)
    }

    private int likesSeen = Likes.version;

    @Override protected void onResume() {
        super.onResume();
        scale = Ui.scale(this);
        if (likesSeen != Likes.version) { likesSeen = Likes.version; show(); } // a ਪਸੰਦ / ਨਾਪਸੰਦ re-sorts the lists
        adapter.notifyDataSetChanged(); // font size or read marks may have changed
        updateMini();
        showSpeed(); // (may have been changed on the story screen)
        if (!pull.isRefreshing() && repo.lastFetch() > 0 && System.currentTimeMillis() - repo.lastFetch() > STALE_MS) refresh();
    }

    /** 🔊 on a card: read its headline and key points; tap again (⏹) to stop. */
    private void togglePlay(NewsItem n) {
        // a touch while the list is still sliding is a scroll, not a tap
        if (scrolling) return;
        List<String> summary = new ArrayList<>();
        List<String> pts = Ui.en ? (n.english ? EnglishNews.enPoints(this, n) : EnglishNews.points(n, repo.keyPoints(n))) : repo.keyPoints(n);
        if (Ui.en) { if (pts != null) summary.addAll(pts); else { String es = EnglishNews.summary(n); if (es != null && !es.isEmpty()) summary.add(es); } }
        else if (pts != null) summary.addAll(pts);
        else if (n.summary != null && !n.summary.isEmpty()) summary.add(n.summary);
        if (Ui.en) { // English: headline, then summary
            List<String> say = new ArrayList<>();
            say.add(Speech.slow(EnglishNews.title(n)));
            say.add(Speech.pause(400));
            say.addAll(summary);
            if (!speaker.isBusy()) Ui.markRead(this, n.id);
            radio.stop();
            speaker.toggle(n.id, say);
            return;
        }
        // headline, then summary — but skip the headline when the summary begins by saying the same thing
        List<String> say = new ArrayList<>();
        if (summary.isEmpty() || !sameStart(n.title, summary.get(0))) {
            say.add(Speech.slow(Speech.spokenTitle(n.title)));
            say.add(Speech.pause(400));
        }
        for (int k = 0; k < summary.size(); k++) {
            if (k > 0) say.add(Speech.pause(350));
            say.add(summary.get(k));
        }
        if (!speaker.isBusy()) Ui.markRead(this, n.id);
        radio.stop();
        speaker.toggle(n.id, say);
    }

    private void open(NewsItem n) {
        // the story screen has its own reader: a card being read stops (and the story carries on from the same
        // point there); the ਖ਼ਬਰਨਾਮਾ waits (▶ carries on later)
        resumeAt = speaker.isSpeaking(n.id) ? speaker.cardNow(n.id) : null;
        openedMates = topicMates.get(n.id);
        if (resumeAt != null) resumeAt = resumeAt.replaceAll("⟦[^⟧]*⟧", "");
        if (playback.bulletin()) playback.pause(); else speaker.stop();
        Ui.markRead(this, n.id);
        opened = n;
        startActivity(new Intent(this, ArticleActivity.class));
    }

    /**
     * Compact card: Ui.L("🎁 ਮੁਫ਼ਤ ਸਹੂਲਤਾਂ ਦੇ ਐਲਾਨ"), then each state with its handout headlines as small tappable lines.
     * Keeps these out of the important list without hiding them.
     */
    private View freebiesCard(Freebies f, View v) {
        float d = getResources().getDisplayMetrics().density;
        TextView t;
        if (v == null) {
            LinearLayout outer = new LinearLayout(this);
            outer.setPadding(0, (int) (7 * d), 0, (int) (7 * d));
            t = new TextView(this);
            t.setId(R.id.summary);
            t.setBackgroundResource(R.drawable.card_bg);
            int p = (int) (16 * d);
            t.setPadding(p, (int) (12 * d), p, (int) (14 * d));
            t.setTextColor(getColor(R.color.text2));
            t.setLineSpacing(0, 1.2f);
            t.setMovementMethod(android.text.method.LinkMovementMethod.getInstance());
            outer.addView(t, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            v = outer;
        } else {
            t = v.findViewById(R.id.summary);
        }
        t.setTextSize(16 * scale);
        SpannableStringBuilder sb = new SpannableStringBuilder();
        int s0 = sb.length();
        sb.append(Ui.L("🎁 ਮੁਫ਼ਤ ਸਹੂਲਤਾਂ ਦੇ ਐਲਾਨ"));
        sb.setSpan(new android.text.style.StyleSpan(android.graphics.Typeface.BOLD), s0, sb.length(), 0);
        sb.setSpan(new ForegroundColorSpan(getColor(R.color.text)), s0, sb.length(), 0);
        sb.append("\n");
        int s1 = sb.length();
        sb.append(Ui.L("ਸਰਕਾਰਾਂ ਅਤੇ ਪਾਰਟੀਆਂ ਦੀਆਂ ਮੁਫ਼ਤ ਚੀਜ਼ਾਂ ਦੀਆਂ ਘੋਸ਼ਣਾਵਾਂ"));
        sb.setSpan(new RelativeSizeSpan(0.85f), s1, sb.length(), 0);
        sb.setSpan(new ForegroundColorSpan(getColor(R.color.meta)), s1, sb.length(), 0);
        int indent = (int) Math.ceil(t.getPaint().measureText("•  "));
        for (java.util.Map.Entry<String, List<NewsItem>> e : f.byState.entrySet()) {
            sb.append("\n\n");
            int st = sb.length();
            sb.append(e.getKey());
            sb.setSpan(new android.text.style.StyleSpan(android.graphics.Typeface.BOLD), st, sb.length(), 0);
            sb.setSpan(new ForegroundColorSpan(getColor(R.color.accent)), st, sb.length(), 0);
            for (NewsItem n : e.getValue()) {
                sb.append("\n");
                int ls = sb.length();
                sb.append("•  ").append(n.title);
                sb.setSpan(new LeadingMarginSpan.Standard(0, indent), ls, sb.length(), 0);
                sb.setSpan(new android.text.style.ClickableSpan() {
                    @Override public void onClick(View w) { open(n); }
                    @Override public void updateDrawState(android.text.TextPaint p) { p.setColor(getColor(R.color.text2)); }
                }, ls + 3, sb.length(), 0);
            }
        }
        Ui.icons(t, sb);
        return v;
    }

    /** ਸੁਰਖ਼ੀਆਂ tab: "12. headline" with source and time; green once read; highlighted while the ਖ਼ਬਰਨਾਮਾ reads it. */
    private View headlineRow(Headline h, View v, ViewGroup parent) {
        NewsItem n = h.n;
        if (v == null) v = getLayoutInflater().inflate(R.layout.item_title, parent, false);
        TextView t = v.findViewById(R.id.title), m = v.findViewById(R.id.meta), dot = v.findViewById(R.id.dot);
        boolean read = Ui.isRead(this, n.id);
        boolean now = n.id.equals(speaker.bulletinStory());
        if (now) v.setBackgroundColor(getColor(R.color.now_playing));
        else v.setBackgroundResource(android.R.drawable.list_selector_background);
        t.setText(EnglishNews.title(n));
        t.setTextSize(19 * scale);
        Ui.face(t, read && !now ? android.graphics.Typeface.NORMAL : android.graphics.Typeface.BOLD);
        Ui.icons(dot, now ? "🔊" : h.no + ".");
        dot.setTextColor(getColor(read ? R.color.green : R.color.accent));
        Ui.face(dot, android.graphics.Typeface.BOLD);
        dot.setTextSize(17 * scale);
        String kind = Importance.kindLabel(n); // Ui.L("ਬਿਆਨ") (one side's statement) or Ui.L("ਵਿਚਾਰ") (analysis), shown as such
        String meta = (kind != null ? kind + "  ·  " : "") + Ui.L(n.source) + "  ·  " + Ui.ago(n.time);
        if (!Ui.en && n.english && NewsRepository.hasGurmukhi(n.title)) meta += "  ·  " + getString(R.string.translated);
        else if (!Ui.en && n.english) meta += "  ·  ਅੰਗਰੇਜ਼ੀ ਵਿੱਚ (ਮੁਫ਼ਤ ਅਨੁਵਾਦ ਦੀ ਹੱਦ ਪੂਰੀ)";
        if (!h.more.isEmpty()) {
            meta += "  ·  +" + h.more.size() + Ui.L(" ਹੋਰ ਅਖ਼ਬਾਰ");
            if (h.extras == null) h.extras = Topics.extras(n, h.more, 2);
            List<String[]> ex = h.extras;
            if (!ex.isEmpty()) {
                meta += "\n" + Ui.L("ਹੋਰ ਅਖ਼ਬਾਰਾਂ ਤੋਂ:");
                for (String[] e : ex) meta += "\n•  " + e[0] + "  (" + Ui.L(e[1]) + ")";
            }
        }
        m.setText(meta);
        m.setTextSize(14 * scale);
        v.setOnClickListener(x -> open(n));
        thumbs(v, n, true);
        return v;
    }

    /**
     * 👍 / 👎 on a card or a headline line: lit when chosen, a second tap takes it back. A disliked story fades at
     * once; the list re-sorts the next time it is shown (not under the reader's finger).
     */
    private void thumbs(View v, NewsItem n, boolean small) {
        TextView up = v.findViewById(R.id.like), down = v.findViewById(R.id.dislike);
        int vote = Likes.vote(this, n.id);
        float size = (small ? 15 : 18) * Math.min(scale, 1.3f);
        for (TextView t : new TextView[]{up, down}) t.setTextSize(size);
        Ui.icons(up, "👍");
        Ui.icons(down, "👎");
        up.setTextColor(vote > 0 ? 0xFFFFFFFF : getColor(small ? R.color.meta : R.color.text));
        down.setTextColor(vote < 0 ? 0xFFFFFFFF : getColor(small ? R.color.meta : R.color.text));
        up.setBackgroundResource(vote > 0 ? R.drawable.btn_listen : small ? 0 : R.drawable.btn_outline);
        down.setBackgroundResource(vote < 0 ? R.drawable.btn_listen : small ? 0 : R.drawable.btn_outline);
        View fade = small ? v : v.findViewById(R.id.card);
        fade.setAlpha(vote < 0 ? 0.45f : 1f);
        up.setOnClickListener(x -> { Ui.likedToast(this, Likes.toggle(this, n, 1)); adapter.notifyDataSetChanged(); });
        down.setOnClickListener(x -> { Ui.likedToast(this, Likes.toggle(this, n, -1)); adapter.notifyDataSetChanged(); });
    }

    // ---------------------------------------------------------------- ਖ਼ਬਰਨਾਮਾ (spoken bulletin)

    /**
     * The mini-player at the bottom of the screen: what is playing (the story being read, or Akashvani and its
     * time) with back / pause / next / close. It stays there on every tab, so the controls are always at hand.
     */
    private void updateMini() {
        boolean bulletin = speaker.isSpeaking("bulletin"), air = radio.isPlaying();
        mini.setVisibility(bulletin || air ? View.VISIBLE : View.GONE);
        if (!bulletin && !air) return;
        TextView sub = findViewById(R.id.miniSub), title = findViewById(R.id.miniTitle);
        ImageView prev = findViewById(R.id.miniPrev), pause = findViewById(R.id.miniPause);
        ImageView next = findViewById(R.id.miniNext), close = findViewById(R.id.miniClose);
        boolean paused = bulletin ? speaker.isPaused() : radio.isPaused();
        pause.setImageResource(paused ? R.drawable.ic_play : R.drawable.ic_pause);
        close.setImageResource(R.drawable.ic_close);
        if (bulletin) {
            sub.setText(playback.subtitle() + (paused ? Ui.L("  ·  ਰੁਕਿਆ ਹੋਇਆ") : ""));
            title.setText(playback.title());
            prev.setImageResource(R.drawable.ic_prev);
            next.setImageResource(R.drawable.ic_next);
            prev.setOnClickListener(x -> speaker.previousStory());
            next.setOnClickListener(x -> speaker.nextStory());
            pause.setOnClickListener(x -> { if (speaker.isPaused()) speaker.resumeBulletin(); else speaker.pauseBulletin(); });
            close.setOnClickListener(x -> speaker.stop());
        } else {
            sub.setText(Ui.L("ਆਕਾਸ਼ਵਾਣੀ ਜਲੰਧਰ") + (paused ? Ui.L("  ·  ਰੁਕਿਆ ਹੋਇਆ") : ""));
            title.setText(radio.label() + "   ·   " + radio.progress());
            prev.setImageResource(R.drawable.ic_rewind);
            next.setImageResource(R.drawable.ic_forward);
            prev.setOnClickListener(x -> radio.seekBy(-10));
            next.setOnClickListener(x -> radio.seekBy(30));
            pause.setOnClickListener(x -> radio.pauseOrResume());
            close.setOnClickListener(x -> radio.stop());
        }
    }

    /**
     * A big button with, while playing, a row of three controls under it (e.g. ⏮ ⏸ ⏭).
     * Built once per row; {@link #controls} fills it.
     */
    private View playerRow(View v, int topPad) {
        if (v != null) return v;
        float d = getResources().getDisplayMetrics().density;
        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setPadding(0, (int) (topPad * d), 0, (int) (5 * d));
        TextView b = new TextView(this);
        b.setId(R.id.play);
        b.setGravity(Gravity.CENTER);
        Ui.face(b, android.graphics.Typeface.BOLD);
        b.setLineSpacing(0, 1.1f);
        b.setPadding((int) (10 * d), (int) (7 * d), (int) (10 * d), (int) (7 * d));
        outer.addView(b, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout row = new LinearLayout(this);
        row.setId(R.id.meta);
        row.setPadding(0, (int) (4 * d), 0, 0);
        for (int i = 0; i < 3; i++) {
            TextView c = new TextView(this);
            c.setGravity(Gravity.CENTER);
            Ui.face(c, android.graphics.Typeface.BOLD);
            c.setTextColor(getColor(R.color.text));
            c.setBackgroundResource(R.drawable.btn_outline);
            c.setPadding(0, (int) (6 * d), 0, (int) (6 * d));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
            if (i > 0) lp.setMarginStart((int) (8 * d));
            row.addView(c, lp);
        }
        outer.addView(row, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return outer;
    }

    /** Shows the three controls (labels and what they do), or hides the row when labels is null. */
    private void controls(View v, String[] labels, Runnable[] actions) {
        LinearLayout row = v.findViewById(R.id.meta);
        row.setVisibility(labels == null ? View.GONE : View.VISIBLE);
        if (labels == null) return;
        for (int i = 0; i < 3; i++) {
            TextView c = (TextView) row.getChildAt(i);
            if (labels[i] == null) { c.setVisibility(View.GONE); continue; }
            c.setVisibility(View.VISIBLE);
            Ui.icons(c, labels[i]);
            c.setTextSize(15 * Math.min(scale, 1.15f));
            Runnable a = actions[i];
            c.setOnClickListener(x -> a.run());
        }
    }

    /** Big Ui.L("▶ ਖ਼ਬਰਨਾਮਾ ਸੁਣੋ · ਲਗਭਗ 8 ਮਿੰਟ") button; while it plays: ⏹ and the controls ⏮ ਪਿਛਲੀ · ⏸ ਰੋਕੋ · ਅਗਲੀ ⏭. */
    private View bulletinButton(View v) {
        v = playerRow(v, 4);
        TextView b = v.findViewById(R.id.play);
        v.setVisibility(speaker.isReady() ? View.VISIBLE : View.GONE);
        b.setVisibility(speaker.isReady() ? View.VISIBLE : View.GONE);
        boolean on = speaker.isSpeaking("bulletin");
        boolean nothingNew = bulletinNo.isEmpty() && !on;
        Integer no = speaker.bulletinStory() == null ? null : playingNo.get(speaker.bulletinStory());
        float d = getResources().getDisplayMetrics().density;
        boolean card = !nothingNew && !on;
        // the listen card: ▶ in a circle, the name, and how many stories and minutes; else a plain centred button
        b.setGravity(card ? Gravity.START | Gravity.CENTER_VERTICAL : Gravity.CENTER);
        b.setCompoundDrawablesRelativeWithIntrinsicBounds(card ? R.drawable.listen_play : 0, 0, 0, 0);
        b.setCompoundDrawablePadding((int) (14 * d));
        b.setPadding((int) ((card ? 14 : 10) * d), (int) ((card ? 14 : 7) * d), (int) (10 * d), (int) ((card ? 14 : 7) * d));
        if (card) {
            SpannableStringBuilder t = new SpannableStringBuilder(Ui.L("ਅੱਜ ਦਾ ਖ਼ਬਰਨਾਮਾ ਸੁਣੋ"));
            t.setSpan(new RelativeSizeSpan(1.15f), 0, t.length(), 0);
            int from = t.length();
            t.append("\n").append(String.valueOf(bulletinNo.size())).append(bulletinNo.size() == 1 ? Ui.L(" ਖ਼ਬਰ") : Ui.L(" ਖ਼ਬਰਾਂ"))
                    .append(Ui.L("  ·  ਲਗਭਗ ")).append(String.valueOf(minutes(bulletinMs))).append(Ui.L(" ਮਿੰਟ"));
            t.setSpan(new RelativeSizeSpan(0.8f), from, t.length(), 0);
            t.setSpan(new ForegroundColorSpan(0xFFE8D8CC), from, t.length(), 0);
            b.setText(t);
            b.setBackgroundResource(R.drawable.listen_card);
            b.setTextColor(0xFFFFFFFF);
        } else if (nothingNew) {
            // everything today has been heard or read: say so instead of repeating it
            Ui.icons(b, Ui.L("✓  ਅੱਜ ਦੀਆਂ ਸਾਰੀਆਂ ਖ਼ਬਰਾਂ ਸੁਣ ਲਈਆਂ\nਨਵੀਆਂ ਖ਼ਬਰਾਂ ਆਉਣ ਤੇ ਖ਼ਬਰਨਾਮਾ ਫਿਰ ਬਣੇਗਾ"));
            b.setBackgroundResource(R.drawable.btn_outline);
            b.setTextColor(getColor(R.color.green));
        } else if (on) {
            String where = no != null ? Ui.L("  ·  ਖ਼ਬਰ ") + no + " / " + playingNo.size() : "";
            Ui.icons(b, (speaker.isPaused() ? Ui.L("⏸  ਰੁਕਿਆ ਹੋਇਆ") : Ui.L("⏹  ਖ਼ਬਰਨਾਮਾ ਬੰਦ ਕਰੋ")) + where);
            b.setBackgroundResource(speaker.isPaused() ? R.drawable.btn_outline : R.drawable.btn_listen);
            b.setTextColor(speaker.isPaused() ? getColor(R.color.text) : 0xFFFFFFFF);
        }
        b.setTextSize((nothingNew ? 14 : 16) * Math.min(scale, 1.15f));
        // while paused, the big button stops; ▶ in the row carries on
        b.setOnClickListener(x -> toggleBulletin());
        // two kinds of ਖ਼ਬਰਨਾਮਾ: short (headline + a point or two) or detailed (fewer stories, the full picture of each)
        boolean deep = deepBulletin();
        controls(v, new String[]{(deep ? "" : "✓ ") + Ui.L("ਛੋਟਾ ਖ਼ਬਰਨਾਮਾ"), (deep ? "✓ " : "") + Ui.L("ਵਿਸਥਾਰ ਵਾਲਾ"), null},
                new Runnable[]{() -> setDeep(false), () -> setDeep(true), null});
        return v;
    }

    private static int minutes(long ms) { return (int) Math.max(1, Math.round(ms / 60000.0)); }

    /** The detailed ਖ਼ਬਰਨਾਮਾ: fewer stories, each told in 5–6 key sentences, the ones you like first. */
    private boolean deepBulletin() { return "deep".equals(Ui.prefs(this).getString("bulletinMode", "short")); }

    private void setDeep(boolean deep) {
        if (deep == deepBulletin()) return;
        if (speaker.isSpeaking("bulletin")) speaker.stop();
        Ui.prefs(this).edit().putString("bulletinMode", deep ? "deep" : "short").apply();
        Toast.makeText(this, deep ? Ui.L("ਵਿਸਥਾਰ ਵਾਲਾ ਖ਼ਬਰਨਾਮਾ: ਘੱਟ ਖ਼ਬਰਾਂ, ਹਰ ਖ਼ਬਰ ਦੀ ਪੂਰੀ ਤਸਵੀਰ।")
                : Ui.L("ਛੋਟਾ ਖ਼ਬਰਨਾਮਾ: ਹਰ ਖ਼ਬਰ ਦੀ ਸੁਰਖ਼ੀ ਤੇ ਇੱਕ-ਦੋ ਗੱਲਾਂ।"), Toast.LENGTH_LONG).show();
        show();
    }

    private void toggleBulletin() {
        Ui.log("PNTiming", "bulletin button");
        if (speaker.isSpeaking("bulletin")) { speaker.stop(); return; }
        // plan afresh, so stories heard or read since the list was made are left out
        if (TAB_CATS[tab] == HEADLINES) show();
        if (bulletinNo.isEmpty()) {
            Toast.makeText(this, Ui.L("ਅੱਜ ਦੀਆਂ ਸਾਰੀਆਂ ਖ਼ਬਰਾਂ ਤੁਸੀਂ ਸੁਣ ਜਾਂ ਪੜ੍ਹ ਚੁੱਕੇ ਹੋ"), Toast.LENGTH_LONG).show();
            return;
        }
        Ui.log("PNTiming", "bulletin planned " + bulletinNo.size() + " stories, ~" + bulletinMs / 1000 + "s");
        radio.stop();
        Ui.askNotifications(this); // the bulletin's controls in the notification area and on the lock screen
        playingNo = new java.util.HashMap<>(bulletinNo);
        java.util.Map<String, String> heads = new java.util.HashMap<>();
        for (Segment sg : plan) if (sg.spoken) for (NewsItem n : sg.items) heads.put(n.id, n.title);
        playback.numbers = playingNo;
        playback.titles = heads;
        speaker.playBulletin(bulletinFeed(new ArrayList<>(plan), bulletinMs));
    }

    /** Words of a headline, for telling whether two papers' headlines are the same story. */
    private static final java.util.Map<String, Set<String>> WORDS = java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());

    private static Set<String> words(String title) {
        Set<String> got = WORDS.get(title);
        if (got != null) return got;
        Set<String> w = wordsOf(title);
        WORDS.put(title, w);
        return w;
    }

    private static Set<String> wordsOf(String title) {
        Set<String> w = new HashSet<>();
        for (String s : title.replaceAll("[\\p{Punct}'’‘“”।…|]", " ").split("\\s+")) if (s.length() >= 3) w.add(s);
        return w;
    }

    /** True when most words of the shorter headline are in the other: the same story told by another paper. */
    private static boolean sameStory(Set<String> a, Set<String> b) {
        int small = Math.min(a.size(), b.size());
        if (small < 4) return false;
        int common = 0;
        for (String s : a) if (b.contains(s)) common++;
        return common >= 0.6 * small;
    }

    /**
     * Groups today's news the way a radio bulletin runs, and picks what is read out:
     * first the country (central government, the economy and markets, big projects such as dams and highways,
     * defence, forests and wildlife), then Punjab in the same way, then everyday politics; very big politics
     * (a resignation, a government falling) jumps up into the main news. Then world, science, sports and one
     * piece of good news. Stories already heard or read — or the same story from another paper — are never
     * read again. Only established sources are read out.
     */
    private void buildPlan(List<NewsItem> today, java.util.Map<NewsItem, Double> score) {
        long q0 = SystemClock.uptimeMillis();
        topicIx = new Topics.Index(today);
        Ui.log("PNTiming", "topic index " + (SystemClock.uptimeMillis() - q0) + "ms");
        plan.clear();
        bulletinNo.clear();
        heardToday = 0;
        Segment desh = new Segment(Ui.L("🇮🇳 ਦੇਸ਼"), Ui.L("ਦੇਸ਼ ਦੀਆਂ ਅਹਿਮ ਖ਼ਬਰਾਂ"), 3 * 60_000L, 3, 8, 3, 2);
        Segment punjab = new Segment(Ui.L("ਪੰਜਾਬ"), Ui.L("ਪੰਜਾਬ ਦੀਆਂ ਖ਼ਬਰਾਂ"), 2 * 60_000L + 45_000L, 3, 8, 2, 2);
        Segment siyasat = new Segment(Ui.L("🗳 ਸਿਆਸਤ"), Ui.L("ਸਿਆਸੀ ਹਲਚਲ"), 60_000L, 1, 3, 0, 3);
        Segment world = new Segment(Ui.L("🌍 ਦੁਨੀਆ"), Ui.L("ਦੁਨੀਆ ਭਰ ਦੀਆਂ ਖ਼ਬਰਾਂ"), 80_000L, 2, 4, 0, 2);
        Segment science = new Segment(Ui.L("🔬 ਵਿਗਿਆਨ"), Ui.L("ਵਿਗਿਆਨ ਦੀ ਦੁਨੀਆ ਤੋਂ"), 45_000L, 1, 2, 0, 0);
        Segment sports = new Segment(Ui.L("🏏 ਖੇਡਾਂ"), Ui.L("ਖੇਡਾਂ ਦੀਆਂ ਖ਼ਬਰਾਂ"), 50_000L, 2, 3, 0, 1);
        Segment good = new Segment(Ui.L("🌼 ਚੰਗੀ ਖ਼ਬਰ"), null, 40_000L, 1, 1, 1, -99);
        Segment other = new Segment(Ui.L("ਹੋਰ ਖ਼ਬਰਾਂ · ਖ਼ਬਰਨਾਮੇ ਵਿੱਚ ਨਹੀਂ"));
        Segment heard = new Segment(Ui.L("✓ ਪਹਿਲਾਂ ਸੁਣੀਆਂ ਜਾਂ ਪੜ੍ਹੀਆਂ"));

        // what has been heard or read (in the last two days): by id, and by headline for other papers' versions
        List<Set<String>> readTitles = new ArrayList<>();
        for (NewsItem n : all) if (Ui.isRead(this, n.id)) readTitles.add(words(n.title));
        List<NewsItem> fresh = new ArrayList<>();
        for (NewsItem n : today) {
            boolean seen = Ui.isRead(this, n.id);
            if (!seen) {
                Set<String> w = words(n.title);
                for (Set<String> r : readTitles) if (sameStory(w, r)) { seen = true; break; }
            }
            if (seen) heard.items.add(n); else fresh.add(n);
        }
        heardToday = heard.items.size();
        Ui.log("PNTiming", "heard check " + (SystemClock.uptimeMillis() - q0) + "ms");

        // the day's good news: the most hopeful new story from a trusted source
        NewsItem best = null; // no "good news" part: the news is told as it is

        // development stories and very big politics rank higher within the country and Punjab parts
        java.util.Map<NewsItem, Double> rank = new java.util.HashMap<>();
        List<NewsItem> notRead = new ArrayList<>();
        Segment[] byPart = {null, desh, punjab, siyasat, world, science, sports};
        for (NewsItem n : fresh) {
            int part = n == best ? Importance.NONE : Importance.part(n);
            rank.put(n, Importance.rank(n, score.get(n), part) + (deepBulletin() ? 2 : 1) * Likes.boost(n));
            if (n == best) continue;
            if (part == Importance.NONE) notRead.add(n); else byPart[part].pool.add(n);
        }
        Ui.log("PNTiming", "ranks " + (SystemClock.uptimeMillis() - q0) + "ms");
        java.util.Comparator<NewsItem> byRank = (a, b) -> {
            int c = Double.compare(rank.get(b), rank.get(a));
            return c != 0 ? c : Long.compare(b.time, a.time);
        };
        Segment[] spoken = {desh, punjab, siyasat, world, science, sports, good};
        for (Segment sg : spoken) if (sg != good) java.util.Collections.sort(sg.pool, byRank);

        // choose what is read out. Unused time of one part is passed on to the next; on a quiet day the
        // bulletin is simply shorter, on a busy one it grows up to MAX_BULLETIN_MS.
        long total = 12_000L, spare = 0; // welcome + closing
        final boolean deep = deepBulletin();
        final long maxMs = deep ? 2 * MAX_BULLETIN_MS : MAX_BULLETIN_MS;
        List<NewsItem> leftOver = new ArrayList<>();
        List<Set<String>> picked = new ArrayList<>(); // so two papers' versions of a story are not both read
        List<NewsItem> pickedN = new ArrayList<>();   // (nor two stories of the same topic)
        for (Segment sg : spoken) {
            long budget = (deep ? sg.budgetMs * 2 : sg.budgetMs) + spare, used = 0;
            for (NewsItem n : sg.pool) {
                int k = sg.items.size();
                Set<String> w = words(n.title);
                boolean twice = false;
                for (Set<String> p : picked) if (sameStory(w, p)) { twice = true; break; }
                if (!twice) for (NewsItem p : pickedN) if (Topics.same(topicIx, n, p)) { twice = true; break; }
                if (twice) { leftOver.add(n); continue; }
                long est = estimateMs(n, deep ? DEEP_POINTS : k < sg.deep ? 2 : 1) + (k == 0 ? 2500 : 0); // + the part's intro
                boolean must = k < sg.atLeast && (sg == good || rank.get(n) > 0);
                boolean worth = k < sg.max && rank.get(n) >= sg.minRank && used + est <= budget;
                if ((must || worth) && total + est <= maxMs) {
                    sg.items.add(n);
                    picked.add(w);
                    pickedN.add(n);
                    used += est;
                    total += est;
                } else {
                    leftOver.add(n);
                }
            }
            spare = Math.max(0, budget - used);
        }
        bulletinMs = total;
        // the rest of today: the parts' left-overs first (in bulletin order), then the stories never read out
        java.util.Collections.sort(notRead, byRank);
        other.items.addAll(leftOver);
        other.items.addAll(notRead);
        java.util.Collections.sort(heard.items, (a, b) -> Double.compare(score.get(b), score.get(a)));
        java.util.Collections.addAll(plan, desh, punjab, siyasat, world, science, sports, good, other, heard);
        if (BuildConfig.DEBUG && android.util.Log.isLoggable("PNPlan", android.util.Log.DEBUG)) // adb shell setprop log.tag.PNPlan DEBUG
            for (Segment sg : plan) for (NewsItem n : sg.items)
                Ui.log("PNPlan", sg.header + " | " + String.format(java.util.Locale.US, "%.1f", rank.containsKey(n)
                        ? rank.get(n) : score.get(n)) + " | " + n.source + " | " + n.title);
    }

    /** Rough speaking time of a story in the bulletin (headline a little slower, a key point or two, pauses). */
    private static final java.util.Map<String, Integer> SPOKEN_LEN = java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());

    private long estimateMs(NewsItem n, int points) {
        Integer len = SPOKEN_LEN.get(n.title); // (the spoken form of each headline worked out once)
        if (len == null) { len = Speech.spokenTitle(n.title).length(); SPOKEN_LEN.put(n.title, len); }
        double chars = len * 1.15 + 12; // Ui.L("ਖ਼ਬਰ 12।")
        int sum = n.summary == null ? 0 : n.summary.length();
        for (int i = 0; i < points; i++) chars += sum > 40 ? Math.min(170, Math.max(60, sum / points)) : 120;
        return (long) (chars * 1000 / (CHARS_PER_SEC * speaker.rate())) + 350L * points + 900 + 400;
    }

    /** Daily closing thought, so the bulletin ends on a positive note. */
    private static final String[] GOOD_THOUGHTS = {
            Ui.L("ਹਰ ਨਵਾਂ ਦਿਨ ਨਵੀਂ ਉਮੀਦ ਲੈ ਕੇ ਆਉਂਦਾ ਹੈ। ਖ਼ੁਸ਼ ਰਹੋ, ਤੰਦਰੁਸਤ ਰਹੋ।"),
            Ui.L("ਛੋਟੀ ਜਿਹੀ ਮਦਦ ਵੀ ਕਿਸੇ ਦਾ ਦਿਨ ਬਦਲ ਸਕਦੀ ਹੈ। ਅੱਜ ਕਿਸੇ ਦੇ ਚਿਹਰੇ ਤੇ ਮੁਸਕਾਨ ਲਿਆਓ।"),
            Ui.L("ਚੜ੍ਹਦੀ ਕਲਾ ਵਿੱਚ ਰਹੋ। ਹੌਸਲਾ ਹੀ ਸਭ ਤੋਂ ਵੱਡੀ ਤਾਕਤ ਹੈ।"),
            Ui.L("ਸਿਹਤ ਸਭ ਤੋਂ ਵੱਡਾ ਧਨ ਹੈ। ਥੋੜ੍ਹਾ ਤੁਰੋ, ਪਾਣੀ ਪੀਓ, ਅਤੇ ਆਪਣਿਆਂ ਨਾਲ ਗੱਲਾਂ ਕਰੋ।"),
            Ui.L("ਮਿਹਨਤ ਦਾ ਫਲ ਹਮੇਸ਼ਾ ਮਿੱਠਾ ਹੁੰਦਾ ਹੈ। ਅੱਜ ਦਾ ਦਿਨ ਚੰਗਾ ਬੀਤੇ।"),
            Ui.L("ਮੁਸ਼ਕਲਾਂ ਆਉਂਦੀਆਂ ਹਨ ਤੇ ਲੰਘ ਜਾਂਦੀਆਂ ਹਨ। ਸਬਰ ਅਤੇ ਪਿਆਰ ਨਾਲ ਹਰ ਰਾਹ ਸੌਖਾ ਹੋ ਜਾਂਦਾ ਹੈ।"),
            Ui.L("ਸ਼ੁਕਰਾਨਾ ਮਨ ਨੂੰ ਸ਼ਾਂਤ ਰੱਖਦਾ ਹੈ। ਜੋ ਹੈ, ਉਸ ਲਈ ਸ਼ੁਕਰਗੁਜ਼ਾਰ ਰਹੋ।")};

    /** Ui.L("ਸੱਤ") for 7: minutes are said in words, which the voice reads more naturally. */
    private static final String[] NUMBER_WORDS = {Ui.L("ਇੱਕ"), Ui.L("ਦੋ"), Ui.L("ਤਿੰਨ"), Ui.L("ਚਾਰ"), Ui.L("ਪੰਜ"), Ui.L("ਛੇ"), Ui.L("ਸੱਤ"), Ui.L("ਅੱਠ"), Ui.L("ਨੌਂ"), Ui.L("ਦਸ"),
            Ui.L("ਗਿਆਰਾਂ"), Ui.L("ਬਾਰਾਂ")};

    /**
     * The ਖ਼ਬਰਨਾਮਾ, like a radio bulletin: a short welcome and how long it is; then each part (country, Punjab,
     * politics, world, science, sports, good news), each story as Ui.L("ਖ਼ਬਰ 3। headline") plus one or two short key
     * points; then a positive thought and goodbye. The stories were chosen beforehand (see buildPlan).
     */
    private Speaker.Feed bulletinFeed(List<Segment> segments, long plannedMs) {
        final boolean shortDay = heardToday > 0 && plannedMs < 4 * 60_000L;
        // the signature tune and greetings once every 4 hours (a second bulletin soon after goes straight to the news)
        long lastGreet = Ui.prefs(this).getLong("greetAt", 0);
        final boolean greet = System.currentTimeMillis() - lastGreet > 4 * 3600_000L;
        if (greet) Ui.prefs(this).edit().putLong("greetAt", System.currentTimeMillis()).apply();
        final boolean deep = deepBulletin();
        return new Speaker.Feed() {
            int stage = -1;        // -1 welcome, then segment index, then closing
            int idx = 0;           // next story within the segment
            boolean anyPart, closed;

            @Override public Speaker.Item next() {
                if (stage < 0) {
                    stage = 0;
                    return welcome();
                }
                while (stage < segments.size()) {
                    Segment sg = segments.get(stage);
                    if (!sg.spoken || idx >= sg.items.size()) { stage++; idx = 0; continue; }
                    NewsItem n = sg.items.get(idx);
                    int points = deep ? DEEP_POINTS : idx < sg.deep ? 2 : 1;
                    boolean first = idx == 0;
                    idx++;
                    // fetch a Punjabi story's text now if needed (we are on a background thread); English stories use
                    // their already-translated summary, so the bulletin never sends whole articles to the translator
                    if (!n.detailed && !n.english) repo.body(n);
                    else if (deep && !n.english) repo.body(n); // (the detailed one needs the whole text)
                    // like a newsreader: section name, short pause; headline a touch slower, a breath; the point;
                    // then a longer pause before the next story
                    List<String> say = new ArrayList<>();
                    if (first) {
                        say.add(sg.topic == null ? Ui.L("ਅਤੇ ਅਖ਼ੀਰ ਵਿੱਚ, ਇੱਕ ਚੰਗੀ ਖ਼ਬਰ।")
                                : (anyPart ? Ui.L("ਹੁਣ ") : Ui.L("ਸਭ ਤੋਂ ਪਹਿਲਾਂ ")) + sg.topic + "।");
                        say.add(Speech.pause(700));
                        anyPart = true;
                    }
                    // no "ਖ਼ਬਰ 3" before each story: it sounds mechanical
                    // each story in its own language (the voice follows: Punjabi voice, English voice)
                    String t0 = EnglishNews.title(n);
                    String head = NewsRepository.hasGurmukhi(t0) ? Speech.spokenTitle(t0) : t0;
                    say.add(Speech.slow(head));
                    List<String> g = Ui.en && n.english ? englishGist(n, points) : gist(n, points);
                    for (String p : g) { say.add(Speech.pause(350)); say.add(p); }
                    for (String[] e : Topics.extras(n, topicMates.get(n.id), deepBulletin() ? 2 : 1)) {
                        say.add(Speech.pause(350));
                        say.add(Ui.L("ਹੋਰ ਅਖ਼ਬਾਰਾਂ ਮੁਤਾਬਕ, ") + e[0] + (NewsRepository.hasGurmukhi(e[0]) ? "।" : "."));
                    }
                    say.add(Speech.pause(900));
                    return new Speaker.Item(n.id, say);
                }
                if (!closed) {
                    closed = true;
                    List<String> say = new ArrayList<>();
                    say.add(shortDay ? Ui.L("ਹੁਣ ਤੱਕ ਦੀਆਂ ਨਵੀਆਂ ਖ਼ਬਰਾਂ ਇੰਨੀਆਂ ਹੀ ਸਨ। ਨਵੀਆਂ ਖ਼ਬਰਾਂ ਆਉਣ ਤੇ ਖ਼ਬਰਨਾਮਾ ਫਿਰ ਸੁਣੋ।")
                            : Ui.L("ਇਹ ਸਨ ਅੱਜ ਦੀਆਂ ਖ਼ਬਰਾਂ। ਬਾਕੀ ਖ਼ਬਰਾਂ ਤੁਸੀਂ ਸੂਚੀ ਵਿੱਚ ਪੜ੍ਹ ਸਕਦੇ ਹੋ।"));
                    if (greet) { // the goodbye and the tune: with the greeting, at most once every 4 hours
                        say.add(Speech.pause(600));
                        say.add(Ui.L("ਤੁਹਾਡਾ ਅੱਜ ਦਾ ਦਿਨ ਚੰਗਾ ਬੀਤੇ।"));
                        say.add(Speech.pause(400));
                        say.add(Speech.tune());
                    }
                    return new Speaker.Item(null, say);
                }
                return null;
            }

            /** Just a short welcome and how long it is — then straight into the news (no preview of headlines). */
            private Speaker.Item welcome() {
                int m = minutes(plannedMs);
                String len = m <= NUMBER_WORDS.length ? NUMBER_WORDS[m - 1] : String.valueOf(m);
                List<String> say = new ArrayList<>();
                if (greet) { // the tune and the greeting: at most once every 4 hours, else straight to the news
                    say.add(Speech.tune());
                    say.add(Speech.pause(300));
                    say.add(Ui.L("ਸਤ ਸ੍ਰੀ ਅਕਾਲ ਜੀ। ਪੰਜਾਬੀ ਖ਼ਬਰਾਂ ਦੇ ਖ਼ਬਰਨਾਮੇ ਵਿੱਚ ਤੁਹਾਡਾ ਸੁਆਗਤ ਹੈ।"));
                    say.add(Speech.pause(300));
                }
                say.add(deep ? Ui.L("ਇਹ ਵਿਸਥਾਰ ਵਾਲਾ ਖ਼ਬਰਨਾਮਾ ਲਗਭਗ ") + len + Ui.L(" ਮਿੰਟ ਦਾ ਹੈ। ਹਰ ਖ਼ਬਰ ਦੀ ਪੂਰੀ ਤਸਵੀਰ।")
                        : m <= 2 ? Ui.L("ਇਹ ਛੋਟਾ ਜਿਹਾ ਖ਼ਬਰਨਾਮਾ ਲਗਭਗ ") + len + Ui.L(" ਮਿੰਟ ਦਾ ਹੈ।")
                        : Ui.L("ਇਹ ਖ਼ਬਰਨਾਮਾ ਲਗਭਗ ") + len + Ui.L(" ਮਿੰਟ ਦਾ ਹੈ।"));
                say.add(Speech.pause(800));
                return new Speaker.Item(null, say);
            }
        };
    }

    /**
     * Up to {@code max} short key points that add to the headline (skipping ones that just repeat it),
     * each shortened at a comma if long. Empty if there is nothing useful to add.
     */
    private List<String> gist(NewsItem n, int max) {
        List<String> cand = new ArrayList<>();
        List<String> pts = max > 2 ? repo.detailPoints(n, max) : null;
        if (pts == null) pts = repo.keyPoints(n);
        if (pts != null) cand.addAll(pts);
        else if (n.summary != null && !n.summary.isEmpty()) cand.add(n.summary.split("(?<=[।?!])\\s+")[0]);
        List<String> out = new ArrayList<>();
        for (String p : cand) {
            if (out.size() >= max) break;
            if (p == null || p.length() < 25 || sameStart(n.title, p)) continue;
            p = p.replaceAll("\\s+", " ").trim();
            if (max <= 2 && p.length() > 190) {
                int cut = p.lastIndexOf(',', 170);
                if (cut < 80) cut = p.lastIndexOf(' ', 170);
                p = p.substring(0, Math.max(80, cut)).trim() + "।";
            }
            out.add(p);
        }
        return out;
    }

    /** An English paper's story for the bulletin: its key sentences, or the first of its own summary. */
    private List<String> englishGist(NewsItem n, int max) {
        List<String> pts = EnglishNews.enPoints(this, n);
        List<String> out = new ArrayList<>();
        if (pts != null) for (String p : pts) { if (out.size() >= max) break; out.add(p); }
        if (out.isEmpty()) {
            String s = EnglishNews.summary(n);
            if (s != null && !s.isEmpty()) out.add(s.split("(?<=[.?!])\\s+")[0]);
        }
        return out;
    }

    /** True when the first summary point starts with (or mostly repeats) the headline. */
    private static boolean sameStart(String title, String first) {
        String t = title.replaceAll("[\\p{Punct}'’‘“”।…|]", " ").replaceAll("\\s+", " ").trim();
        String f = first.replaceAll("[\\p{Punct}'’‘“”।…|]", " ").replaceAll("\\s+", " ").trim();
        if (f.startsWith(t)) return true;
        String[] tw = t.split(" ");
        Set<String> fw = new HashSet<>(java.util.Arrays.asList(f.split(" ")));
        int common = 0;
        for (String w : tw) if (fw.contains(w)) common++;
        return tw.length > 0 && common >= 0.6 * tw.length;
    }

    /** "am start … --ei play N" presses 🔊 on the N-th story of the open tab (for checking from a computer). */
    /** A news notification was tapped: open its story. */
    private void openFromAlert(Intent i) {
        String id = i == null ? null : i.getStringExtra("openStory");
        if (id == null) return;
        i.removeExtra("openStory");
        for (NewsItem n : repo.cached()) if (n.id.equals(id)) { open(n); return; }
    }

    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        if (i.hasExtra("openStory")) { openFromAlert(i); return; }
        if (!BuildConfig.DEBUG) return; // everything below is a hook for testing from a computer
        if (i.hasExtra("tab")) { // "--ei tab N" on a running app (testing)
            int t = Math.max(0, Math.min(TAB_NAMES.length - 1, i.getIntExtra("tab", DEFAULT_TAB)));
            if (TAB_CATS[t] != ARCHIVE) { tab = t; buildTabs(); show(); list.setSelection(0); }
            return;
        }
        if (i.hasExtra("say")) { // "--es say TEXT --es file NAME": saves the line as files/voice/NAME.wav (voice-over)
            java.io.File dir = new java.io.File(getFilesDir(), "voice");
            //noinspection ResultOfMethodCallIgnored
            dir.mkdirs();
            speaker.saveToFile(i.getStringExtra("say"), new java.io.File(dir, i.getStringExtra("file") + ".wav"));
            return;
        }
        if (i.hasExtra("article")) { // "--ei article N": opens the N-th story of the open tab and starts reading it (testing)
            int want = i.getIntExtra("article", 0), seen = 0;
            for (Object r : rows) {
                NewsItem n = r instanceof NewsItem ? (NewsItem) r : r instanceof Headline ? ((Headline) r).n : null;
                if (n != null && seen++ == want) { autoplayArticle = true; open(n); return; }
            }
            return;
        }
        if (BuildConfig.DEBUG && i.getBooleanExtra("audit", false)) { // testing: does each paper give its full text?
            final List<NewsItem> snap = new ArrayList<>(repo.cached());
            new Thread(() -> {
                java.util.Map<String, Integer> per = new java.util.HashMap<>();
                for (NewsItem n : snap) {
                    if (per.merge(n.source, 1, Integer::sum) > 2) continue;
                    Ui.log("PNAudit", n.source + " | " + repo.audit(n) + " | " + n.link);
                }
                Ui.log("PNAudit", "done");
            }, "audit").start();
            return;
        }
        if (i.getBooleanExtra("bulletin", false)) { toggleBulletin(); return; } // "--ez bulletin true" (testing)
        if (i.getBooleanExtra("radio", false)) { speaker.stop(); radio.toggle(); return; } // "--ez radio true"
        if (i.getBooleanExtra("video", false)) { startActivity(new Intent(this, VideoActivity.class)); return; } // "--ez video true"
        if (i.getBooleanExtra("archive", false)) { openArchive(); return; } // "--ez archive true"
        if (i.getBooleanExtra("tv", false) && !BuildConfig.SAFE) { openTv(); return; } // "--ez tv true"
        String c = i.getStringExtra("ctl"); // "--es ctl pause/resume/next/prev" (testing)
        if (c != null) {
            if (c.equals("pause")) speaker.pauseBulletin(); else if (c.equals("resume")) speaker.resumeBulletin();
            else if (c.equals("next")) speaker.nextStory(); else if (c.equals("prev")) speaker.previousStory();
            return;
        }
        int k = i.getIntExtra("play", -1);
        if (k < 0) return;
        for (Object row : rows) {
            if (row instanceof NewsItem && k-- == 0) { togglePlay((NewsItem) row); break; }
        }
    }

    @Override protected void onDestroy() {
        if (live == this) live = null;
        if (playback != null) {
            playback.removeListener(playChanged);
            if (follow != null) follow.stop();
            // a card being read aloud stops with the screen; the ਖ਼ਬਰਨਾਮਾ and Akashvani carry on in the background
            if (!playback.active()) speaker.stop();
        }
        super.onDestroy();
    }

    /** Reading speed − / + : one step slower or faster for everything read aloud. */
    private void changeSpeed(int delta) {
        if (!speaker.stepRate(delta))
            Toast.makeText(this, delta < 0 ? Ui.L("ਆਵਾਜ਼ ਇਸ ਤੋਂ ਹੌਲੀ ਨਹੀਂ ਹੋ ਸਕਦੀ") : Ui.L("ਆਵਾਜ਼ ਇਸ ਤੋਂ ਤੇਜ਼ ਨਹੀਂ ਹੋ ਸਕਦੀ"), Toast.LENGTH_SHORT).show();
        showSpeed();
    }

    /** Ui.L("ਰਫ਼ਤਾਰ") over the speed now ("0.9x"). */
    private void showSpeed() { ((TextView) findViewById(R.id.speedLabel)).setText(Ui.L("ਰਫ਼ਤਾਰ\n") + rateText()); }

    private String rateText() {
        return String.format(java.util.Locale.ROOT, "%.2f", speaker.rate()).replaceAll("0+$", "").replaceAll("\\.$", "") + "x";
    }

    /** Phones and tablets: one slim bar; the second row's controls and the language move into the Aa panel. */
    private void slimTop() {
        ((View) findViewById(R.id.settings).getParent()).setVisibility(View.GONE); // the second row
        findViewById(R.id.langButton).setVisibility(View.GONE);
        View aa = findViewById(R.id.aaButton), more = findViewById(R.id.moreButton);
        aa.setVisibility(View.VISIBLE);
        more.setVisibility(View.VISIBLE);
        aa.setOnClickListener(v -> aaPanel());
        more.setOnClickListener(v -> {
            android.widget.PopupMenu m = new android.widget.PopupMenu(this, v);
            if (!BuildConfig.SAFE) m.getMenu().add(0, 1, 0, Ui.L("ਲਾਈਵ ਟੀਵੀ"));
            m.getMenu().add(0, 2, 0, Ui.L("ਸੈਟਿੰਗਾਂ"));
            m.setOnMenuItemClickListener(i -> { if (i.getItemId() == 1) openTv(); else SettingsDialog.show(this); return true; });
            m.show();
        });
        counter.setVisibility(View.VISIBLE); // (the date, and the stories left)
        onScrolled(0, 0);
    }

    /** The Aa panel at the bottom: letter size (with a preview), reading speed and language. */
    private void aaPanel() {
        float d = getResources().getDisplayMetrics().density;
        android.app.Dialog dlg = new android.app.Dialog(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundResource(R.drawable.card_bg);
        int p = (int) (18 * d);
        box.setPadding(p, p, p, p);

        TextView title = text(Ui.L("ਅੱਖਰ ਤੇ ਆਵਾਜ਼"), 20, true);
        box.addView(title);
        TextView prev = text(Ui.L("ਖ਼ਬਰਾਂ ਇਸ ਆਕਾਰ ਦੇ ਅੱਖਰਾਂ ਵਿੱਚ ਦਿਸਣਗੀਆਂ"), 22 * scale, true);
        prev.setBackgroundColor(getColor(R.color.bg));
        prev.setPadding(p * 2 / 3, p / 2, p * 2 / 3, p * 2 / 3);
        LinearLayout.LayoutParams pl = new LinearLayout.LayoutParams(-1, -2);
        pl.setMargins(0, p / 2, 0, p);
        box.addView(prev, pl);

        TextView size = text("", 18, true), rate = text(rateText(), 18, true);
        size.setTextColor(getColor(R.color.accent));
        Runnable sizeShown = () -> {
            StringBuilder b = new StringBuilder();
            for (int i = 0; i < Ui.SCALES.length; i++) b.append(i <= Ui.scaleIndex(this) ? "●" : "○");
            size.setText(b);
            prev.setTextSize(22 * scale);
        };
        sizeShown.run();
        box.addView(aaRow(Ui.L("ਅੱਖਰ"), getString(R.string.smaller), size, getString(R.string.bigger),
                () -> { changeSize(-1); sizeShown.run(); }, () -> { changeSize(1); sizeShown.run(); }));
        box.addView(aaRow(Ui.L("ਰਫ਼ਤਾਰ"), "−", rate, "+",
                () -> { changeSpeed(-1); rate.setText(rateText()); }, () -> { changeSpeed(1); rate.setText(rateText()); }));

        LinearLayout langs = aaRow(Ui.L("ਭਾਸ਼ਾ"), null, null, null, null, null);
        for (boolean english : new boolean[]{false, true}) {
            TextView b = text(english ? "English" : "ਪੰਜਾਬੀ", 17, true);
            b.setGravity(Gravity.CENTER);
            boolean on = english == Ui.en;
            b.setBackgroundResource(on ? R.drawable.tab_on : R.drawable.btn_outline);
            if (on) b.setTextColor(0xFFFFFFFF);
            b.setOnClickListener(v -> {
                if (english == Ui.en) return;
                Toast.makeText(this, english ? "Switching to English…" : "ਪੰਜਾਬੀ…", Toast.LENGTH_SHORT).show();
                v.postDelayed(() -> Ui.setLang(this, english), 350);
            });
            LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(0, (int) (48 * d), 1);
            bl.setMarginStart((int) (8 * d));
            langs.addView(b, bl);
        }
        box.addView(langs);

        dlg.setContentView(box);
        android.view.Window w = dlg.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0));
            w.setGravity(Gravity.BOTTOM);
            w.setLayout(Math.min(getResources().getDisplayMetrics().widthPixels, (int) (520 * d)), ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        dlg.show();
    }

    /** One row of the Aa panel: its name, then − value + (or nothing, for the caller to fill). */
    private LinearLayout aaRow(String name, String minus, TextView value, String plus, Runnable less, Runnable moreR) {
        float d = getResources().getDisplayMetrics().density;
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, (int) (6 * d), 0, (int) (6 * d));
        TextView n = text(name, 17, false);
        row.addView(n, new LinearLayout.LayoutParams((int) (84 * d), -2));
        if (minus == null) return row;
        row.addView(aaBtn(minus, less), new LinearLayout.LayoutParams((int) (56 * d), (int) (48 * d)));
        value.setGravity(Gravity.CENTER);
        row.addView(value, new LinearLayout.LayoutParams(0, -2, 1));
        row.addView(aaBtn(plus, moreR), new LinearLayout.LayoutParams((int) (56 * d), (int) (48 * d)));
        return row;
    }

    private TextView aaBtn(String label, Runnable r) {
        TextView b = text(label, 20, true);
        b.setGravity(Gravity.CENTER);
        b.setBackgroundResource(R.drawable.btn_outline);
        b.setOnClickListener(v -> r.run());
        return b;
    }

    private TextView text(String s, float sp, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(getColor(R.color.text));
        Ui.face(t, bold ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
        return t;
    }

    /** Redraws the list (a new AI summary is ready, a setting changed). */
    void redraw() { if (!isFinishing()) adapter.notifyDataSetChanged(); }

    private void changeSize(int delta) {
        if (!Ui.stepScale(this, delta)) return;
        scale = Ui.scale(this);
        adapter.notifyDataSetChanged();
    }

    private void buildTabs() {
        tabs.removeAllViews();
        float d = getResources().getDisplayMetrics().density;
        for (int i = 0; i < TAB_NAMES.length; i++) {
            TextView t = new TextView(this);
            Ui.icons(t, TAB_NAMES[i]);
            boolean big = tabletCards();
            t.setTextSize(tvGrid() ? 17 : big ? 20 : 16);
            t.setGravity(Gravity.CENTER);
            t.setPadding((int) ((big ? 18 : 13) * d), 0, (int) ((big ? 18 : 13) * d), 0);
            boolean on = i == tab;
            t.setBackgroundResource(on ? R.drawable.tab_on : R.drawable.tab_off);
            t.setTextColor(on ? 0xFFFFFFFF : getColor(R.color.text));
            Ui.face(t, on ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, (int) ((tvGrid() ? 42 : big ? 48 : 40) * d));
            lp.setMarginEnd((int) ((big ? 8 : 6) * d));
            final int idx = i;
            t.setOnClickListener(v -> {
                if (TAB_CATS[idx] == ARCHIVE) { openArchive(); return; }
                if (tab == idx) { list.setSelection(0); return; }
                tab = idx;
                buildTabs();
                show();
                list.setSelection(0);
            });
            tabs.addView(t, lp);
        }
        // keep the chosen tab in view (the first two always fit, so show the row from its start for them)
        tabs.post(() -> {
            View sel = tabs.getChildAt(tab);
            if (sel != null && tabs.getParent() instanceof android.widget.HorizontalScrollView)
                ((android.widget.HorizontalScrollView) tabs.getParent())
                        .smoothScrollTo(tab <= DEFAULT_TAB ? 0 : Math.max(0, sel.getLeft() - (int) (24 * d)), 0);
        });
    }

    private void refresh() {
        if (pull.isRefreshing()) return; // one refresh at a time
        pull.setRefreshing(true);
        if (all.isEmpty()) empty.setText(R.string.loading);
        bg.execute(() -> {
            List<NewsItem> got = null;
            try {
                got = repo.refresh(early -> main.post(() -> { // most papers in: shown at once, the rest join
                    if (isFinishing() || early.isEmpty()) return;
                    if (!prepared(early)) return; // (its checks are worked out first, off the screen's thread)
                    all = early;
                    show();
                }));
            } catch (Exception ignored) { }
            if (got != null) Importance.prepare(got); // (new and translated stories: their checks worked out here)
            final List<NewsItem> res = got;
            main.post(() -> {
                pull.setRefreshing(false);
                if (res != null) {
                    all = res;
                    readyList = res; // (its checks were worked out above)
                    List<String> ids = new ArrayList<>();
                    for (NewsItem n : res) ids.add(n.id);
                    Ui.keepReadOnly(this, ids);
                    show();
                    translationNotice();
                    details.execute(() -> radio.check(onWifi())); // newer Akashvani bulletin? (downloaded on Wi-Fi)
                    details.execute(this::checkVideo);
                } else {
                    Toast.makeText(this, R.string.no_internet, Toast.LENGTH_LONG).show();
                    if (all.isEmpty()) empty.setText(R.string.empty);
                }
            });
        });
    }

    /**
     * True when every story's importance checks are already worked out; else works them out in the background
     * and shows the list again when done (the screen never waits for them).
     */
    private boolean prepared(List<NewsItem> l) {
        final List<NewsItem> snap = new ArrayList<>(l);
        if (preparedFor == snap.size() && preparedAll == l) return true;
        details.execute(() -> {
            Importance.prepare(snap);
            main.post(() -> {
                if (isFinishing()) return;
                preparedFor = snap.size();
                preparedAll = l;
                all = l;
                readyList = l;
                show();
            });
        });
        return false;
    }

    private int preparedFor = -1;
    /** The list whose stories' checks are all worked out (ਸੁਰਖ਼ੀਆਂ and ⭐ ਅਹਿਮ are built only from it). */
    private List<NewsItem> readyList;
    private List<NewsItem> preparedAll;

    /**
     * Punjabi mode: when Google's free translation is used up (for this internet connection, for the day), the
     * English papers' stories stay in English. Said once a day, so the reader knows why.
     */
    private void translationNotice() {
        if (Ui.en || Translator.anyAvailable()) return;
        boolean english = false;
        for (NewsItem n : all) if (n.english && !NewsRepository.hasGurmukhi(n.title) && NewsRepository.hasGurmukhi(n.source)) { english = true; break; }
        if (!english) return;
        String day = String.valueOf(Ui.dayStart(System.currentTimeMillis()));
        if (day.equals(Ui.prefs(this).getString("noTranslateSaid", ""))) return;
        Ui.prefs(this).edit().putString("noTranslateSaid", day).apply();
        new android.app.AlertDialog.Builder(this)
                .setTitle("ਅਨੁਵਾਦ ਦੀ ਮੁਫ਼ਤ ਹੱਦ ਪੂਰੀ")
                .setMessage("ਗੂਗਲ ਦਾ ਮੁਫ਼ਤ ਅਨੁਵਾਦ ਤੁਹਾਡੇ ਇੰਟਰਨੈੱਟ ਲਈ ਅੱਜ ਪੂਰਾ ਵਰਤਿਆ ਜਾ ਚੁੱਕਾ ਹੈ।\n\n"
                        + "ਇਸ ਲਈ ਅੰਗਰੇਜ਼ੀ ਅਖ਼ਬਾਰਾਂ (ਦ ਹਿੰਦੂ, ਇੰਡੀਅਨ ਐਕਸਪ੍ਰੈੱਸ, ਬੀਬੀਸੀ ਆਦਿ) ਦੀਆਂ ਨਵੀਆਂ ਖ਼ਬਰਾਂ ਹੁਣ ਅੰਗਰੇਜ਼ੀ ਵਿੱਚ ਹੀ ਦਿਖਣਗੀਆਂ। "
                        + "ਅਨੁਵਾਦ ਮੁੜ ਚੱਲਣ ਤੇ (ਆਮ ਤੌਰ ਤੇ ਅਗਲੇ ਦਿਨ) ਇਹ ਆਪੇ ਪੰਜਾਬੀ ਵਿੱਚ ਹੋ ਜਾਣਗੀਆਂ।")
                .setPositiveButton("ਠੀਕ ਹੈ", null).show();
    }

    private void show() {
        long t0 = SystemClock.uptimeMillis();
        try { buildRows(); } finally {
            Ui.log("PNTiming", "show() tab " + tab + " took " + (SystemClock.uptimeMillis() - t0) + "ms");
        }
    }

    private void buildRows() {
        rows.clear();
        storyNo.clear();
        storyCount = 0;
        int cat = TAB_CATS[tab];
        long since = Importance.todayStart();
        if ((cat == HEADLINES || cat == IMPORTANT) && all != readyList && !all.isEmpty()) {
            // the stories' importance is still being worked out (a few seconds after start): not on this thread
            rows.add(Ui.L("ਖ਼ਬਰਾਂ ਅਹਿਮੀਅਤ ਮੁਤਾਬਕ ਲਗਾਈਆਂ ਜਾ ਰਹੀਆਂ ਹਨ…"));
            storyNo.add(0);
        } else if (cat == HEADLINES) {
            // today's news only (no editorials), grouped and numbered the way the ਖ਼ਬਰਨਾਮਾ reads it;
            // older days are in 📅 ਪੁਰਾਣੀਆਂ ਖ਼ਬਰਾਂ
            List<NewsItem> today = new ArrayList<>();
            java.util.Map<NewsItem, Double> score = new java.util.HashMap<>(); // worked out once per story
            long ts = SystemClock.uptimeMillis();
            for (NewsItem n : all) {
                if ((n.cats & NewsRepository.CAT_LEKH) != 0 || n.time < since) continue;
                today.add(n);
                score.put(n, Importance.score(n) - (Importance.isFreebie(n) ? 4 : 0)); // handouts sink to the bottom
            }
            long t0 = SystemClock.uptimeMillis();
            Ui.log("PNTiming", "scores " + (t0 - ts) + "ms");
            buildPlan(today, score);
            Ui.log("PNTiming", "buildPlan " + (SystemClock.uptimeMillis() - t0) + "ms");
            if (!today.isEmpty()) {
                rows.add(Ui.dayLabel(Ui.dayStart(System.currentTimeMillis())) + Ui.L(" · ਅਹਿਮੀਅਤ ਦੇ ਹਿਸਾਬ ਨਾਲ"));
                storyNo.add(0);
                rows.add(BULLETIN_BUTTON); // hidden until the phone's Punjabi voice is ready
                storyNo.add(0);
                rows.add(RADIO_BUTTON); // hidden until the first Akashvani bulletin has been found
                storyNo.add(0);
                rows.add(VIDEO_BUTTON); // hidden until Punjab Television's newest video is known
                storyNo.add(0);
                List<Headline> shownLines = new ArrayList<>();
                byWord.clear();
                java.util.Map<String, List<NewsItem>> mates = new java.util.HashMap<>();
                for (Segment sg : plan) {
                    if (sg.items.isEmpty()) continue;
                    rows.add(sg.header);
                    storyNo.add(storyCount);
                    for (NewsItem n : sg.items) {
                        // other papers on a topic already listed: joined to that line (their extra facts with it)
                        Headline h = sameAs(shownLines, n);
                        if (h != null) { h.more.add(n); mates.put(h.n.id, h.more); continue; }
                        int no = ++storyCount;
                        sg.numbers.add(no);
                        if (sg.spoken) bulletinNo.put(n.id, no);
                        Headline hl = new Headline(n, no);
                        shownLines.add(hl);
                        indexLine(hl);
                        rows.add(hl);
                        storyNo.add(no);
                    }
                }
                topicMates = mates; // (the bulletin and the story page use them)
            }
            Ui.log("PNTiming", "plan " + (SystemClock.uptimeMillis() - t0) + "ms, today " + today.size()
                    + ", heard " + heardToday + ", bulletin " + bulletinNo.size() + " stories ~" + bulletinMs / 1000 + "s");
            rows.add(ARCHIVE_BUTTON);
            storyNo.add(storyCount);
        } else if (cat == IMPORTANT) {
            List<NewsItem> top = Importance.top(all);
            if (!top.isEmpty()) {
                rows.add(Ui.L("ਅੱਜ ਦੀਆਂ ") + top.size() + Ui.L(" ਸਭ ਤੋਂ ਅਹਿਮ ਖ਼ਬਰਾਂ"));
                storyNo.add(0);
            }
            sinkRead(top);
            for (NewsItem n : top) { rows.add(n); storyNo.add(++storyCount); }
            java.util.Map<String, List<NewsItem>> free = Importance.freebies(all);
            if (!free.isEmpty()) { rows.add(new Freebies(free)); storyNo.add(storyCount); }
        } else if (cat == DEBATES) {
            buildDebates();
        } else if (cat == NewsRepository.CAT_PAISA) {
            buildMoney();
        } else {
            // today first; editorials keep their week. On a quiet morning yesterday's stories fill in.
            boolean lekh = cat == NewsRepository.CAT_LEKH;
            List<NewsItem> pick = new ArrayList<>();
            for (NewsItem n : all) if ((n.cats & cat) != 0 && (lekh || n.time >= since)) pick.add(n);
            if (!lekh && pick.size() < 8) {
                pick.clear();
                for (NewsItem n : all) if ((n.cats & cat) != 0 && n.time >= since - 86400000L) pick.add(n);
            }
            // each day: stories not yet read first, newest first; read ones sink to the end of their day
            java.util.Map<NewsItem, Long> dayOf = new java.util.HashMap<>();
            java.util.Map<NewsItem, Boolean> readOf = new java.util.HashMap<>();
            for (NewsItem n : pick) { dayOf.put(n, Ui.dayStart(n.time)); readOf.put(n, Ui.isRead(this, n.id)); }
            java.util.Collections.sort(pick, (a, b) -> {
                int c = Long.compare(dayOf.get(b), dayOf.get(a));
                if (c != 0) return c;
                c = Boolean.compare(readOf.get(a), readOf.get(b));
                return c != 0 ? c : Long.compare(b.time, a.time);
            });
            long lastDay = -1;
            for (NewsItem n : pick) {
                long day = dayOf.get(n);
                if (day != lastDay) { rows.add(Ui.dayLabel(day)); storyNo.add(storyCount); lastDay = day; }
                rows.add(n);
                storyNo.add(++storyCount);
            }
            if (!lekh) { rows.add(ARCHIVE_BUTTON); storyNo.add(storyCount); }
        }
        if (Ui.en) { // English for what this tab shows, in the background
            List<NewsItem> want = new ArrayList<>();
            for (Object r : rows) want.addAll(storiesIn(r));
            EnglishNews.onChange = () -> { if (!isFinishing()) adapter.notifyDataSetChanged(); };
            EnglishNews.prepare(this, want);
        }
        pairUp();
        boolean none = storyCount == 0 && cat != DEBATES; // (the debates tab says itself what it is doing)
        list.setVisibility(none ? View.GONE : View.VISIBLE);
        empty.setVisibility(none ? View.VISIBLE : View.GONE);
        if (none && !pull.isRefreshing()) empty.setText(R.string.empty);
        adapter.notifyDataSetChanged();
        list.post(() -> onScrolled(list.getFirstVisiblePosition(), list.getChildCount()));
    }

    /** Stories already read move to the end, keeping their order otherwise. */
    private void sinkRead(List<NewsItem> l) {
        List<NewsItem> read = new ArrayList<>();
        for (java.util.Iterator<NewsItem> it = l.iterator(); it.hasNext(); ) {
            NewsItem n = it.next();
            if (Ui.isRead(this, n.id)) { read.add(n); it.remove(); }
        }
        l.addAll(read);
    }

    /** Ui.L("📅 ਪੁਰਾਣੀਆਂ ਖ਼ਬਰਾਂ") at the end of the lists: the archive of earlier days. */
    private View archiveButton(View v) {
        float d = getResources().getDisplayMetrics().density;
        TextView b;
        if (v == null) {
            LinearLayout outer = new LinearLayout(this);
            outer.setPadding(0, (int) (14 * d), 0, (int) (6 * d));
            b = new TextView(this);
            b.setId(R.id.read);
            b.setGravity(Gravity.CENTER);
            b.setTextColor(getColor(R.color.text));
            Ui.face(b, android.graphics.Typeface.BOLD);
            b.setBackgroundResource(R.drawable.btn_outline);
            int p = (int) (8 * d);
            b.setPadding(p, p, p, p);
            outer.addView(b, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            v = outer;
        } else {
            b = v.findViewById(R.id.read);
        }
        Ui.icons(b, Ui.L("📅  ਪੁਰਾਣੀਆਂ ਖ਼ਬਰਾਂ  ·  ਤਰੀਕ ਅਨੁਸਾਰ"));
        b.setTextSize(15 * Math.min(scale, 1.3f));
        b.setOnClickListener(x -> openArchive());
        return v;
    }

    /** On Wi-Fi (or another unmetered network), where downloading the 6 MB radio bulletin costs nothing. */
    private boolean onWifi() {
        try {
            android.net.ConnectivityManager cm = getSystemService(android.net.ConnectivityManager.class);
            return cm.getActiveNetwork() != null && !cm.isActiveNetworkMetered();
        } catch (Exception e) { return false; }
    }

    /** Ui.L("📻 ਆਕਾਸ਼ਵਾਣੀ ਜਲੰਧਰ ਦੀਆਂ ਖ਼ਬਰਾਂ · 10 ਨਵੰਬਰ, ਸ਼ਾਮ 6:20") — plays All India Radio's own Punjabi bulletin. */
    private View radioButton(View v) {
        v = playerRow(v, 0);
        TextView b = v.findViewById(R.id.play);
        String label = radio.label();
        v.setVisibility(label == null ? View.GONE : View.VISIBLE);
        b.setVisibility(label == null ? View.GONE : View.VISIBLE);
        boolean on = radio.isPlaying();
        if (on) Ui.icons(b, (radio.isPaused() ? Ui.L("⏸  ਆਕਾਸ਼ਵਾਣੀ · ਰੁਕਿਆ ਹੋਇਆ") : Ui.L("⏹  ਆਕਾਸ਼ਵਾਣੀ ਬੰਦ ਕਰੋ")) + "  ·  " + radio.progress());
        else if (radio.isLoading()) Ui.icons(b, Ui.L("📻  ਆਕਾਸ਼ਵਾਣੀ ਜਲੰਧਰ · ਲੋਡ ਹੋ ਰਿਹਾ ਹੈ…"));
        else Ui.icons(b, Ui.L("📻  ਆਕਾਸ਼ਵਾਣੀ ਜਲੰਧਰ ਦੀਆਂ ਖ਼ਬਰਾਂ ਸੁਣੋ\n") + label + (radio.heard() ? Ui.L("  ·  ✓ ਸੁਣ ਲਈਆਂ") : ""));
        boolean solid = on && !radio.isPaused();
        b.setBackgroundResource(solid ? R.drawable.btn_listen : R.drawable.btn_outline);
        b.setTextColor(solid ? 0xFFFFFFFF : getColor(R.color.text));
        b.setTextSize(15 * Math.min(scale, 1.15f));
        b.setOnClickListener(x -> { speaker.stop(); radio.toggle(); });
        controls(v, null, null); // its controls are in the mini-player at the bottom
        return v;
    }


    /** The stories in a row (one, several side by side, or none). */
    private static List<NewsItem> storiesIn(Object r) {
        List<NewsItem> out = new ArrayList<>();
        if (r instanceof NewsItem) out.add((NewsItem) r);
        else if (r instanceof Headline) out.add(((Headline) r).n);
        else if (r instanceof Pair) for (Object o : ((Pair) r).items) out.addAll(storiesIn(o));
        return out;
    }

    // ---------------------------------------------------------------- tablets

    /** Tablets (7 inch and up): cards with the picture on the left and the text beside it. */
    private boolean tabletCards() { return Ui.tv(this) || getResources().getConfiguration().smallestScreenWidthDp >= 600; }

    /** A very narrow phone screen (a foldable's outer screen): smaller pictures, shorter cards. */
    private boolean narrowPhone() { return !tabletCards() && getResources().getConfiguration().screenWidthDp < 370; }

    /** Card text: at most so many lines of summary (whole stories open with ਪੂਰੀ ਖ਼ਬਰ); 0 for no limit. */
    private int summaryLines() { return narrowPhone() || tvGrid() ? 3 : tabletCards() ? 5 : 0; }

    private int cardLayout() { return tabletCards() && !tvGrid() ? R.layout.item_news_wide : R.layout.item_news; }

    /**
     * Phones and tablets: section and time above the headline, the picture under it (phones), and two worded
     * buttons, ਸੁਣੋ and ਪੂਰੀ ਖ਼ਬਰ (👍 👎 are on the full story).
     */
    private void calmCard(View v) {
        float d = getResources().getDisplayMetrics().density;
        TextView h = v.findViewById(R.id.headline), m = v.findViewById(R.id.meta);
        ViewGroup col = (ViewGroup) h.getParent();
        col.removeView(m);
        col.addView(m, col.indexOfChild(h));
        m.setPadding(m.getPaddingLeft(), (int) (12 * d), m.getPaddingRight(), 0);
        m.setTextColor(getColor(R.color.accent));
        Ui.face(m, android.graphics.Typeface.BOLD);
        h.setPadding(h.getPaddingLeft(), (int) (2 * d), h.getPaddingRight(), h.getPaddingBottom());
        View box = v.findViewById(R.id.imageBox);
        if (box.getParent() == col) { // the phone card: the picture after the headline
            col.removeView(box);
            LinearLayout.LayoutParams bl = (LinearLayout.LayoutParams) box.getLayoutParams();
            bl.topMargin = (int) (10 * d);
            col.addView(box, col.indexOfChild(h) + 1, bl);
        }
        v.findViewById(R.id.like).setVisibility(View.GONE);
        v.findViewById(R.id.dislike).setVisibility(View.GONE);
        for (int id : new int[]{R.id.play, R.id.read}) {
            View b = v.findViewById(id);
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) b.getLayoutParams();
            lp.width = 0;
            lp.weight = 1;
            b.setLayoutParams(lp);
        }
        ((TextView) v.findViewById(R.id.play)).setTextSize(17);
    }

    /** TV: a card's picture height (dp), so a whole row of cards fits on the screen. */
    private static final int TV_PIC = 118;

    /** TV: the card's buttons made small enough for a quarter of the screen (ਪੂਰੀ ਖ਼ਬਰ takes what is left). */
    private void tvCardButtons(View v) {
        float d = getResources().getDisplayMetrics().density;
        for (int id : new int[]{R.id.like, R.id.dislike, R.id.play}) {
            View b = v.findViewById(id);
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) b.getLayoutParams();
            lp.width = (int) (38 * d); lp.height = (int) (38 * d); lp.setMarginStart((int) (4 * d));
            b.setLayoutParams(lp);
        }
        TextView read = v.findViewById(R.id.read);
        LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) read.getLayoutParams();
        lp.width = 0; lp.weight = 1; lp.height = (int) (38 * d); lp.setMarginStart((int) (6 * d));
        read.setLayoutParams(lp);
        read.setPadding((int) (6 * d), 0, (int) (6 * d), 0);
        read.setTextSize(14);
        read.setSingleLine(true);
        read.setEllipsize(android.text.TextUtils.TruncateAt.END);
        View bar = (View) read.getParent();
        bar.setPadding((int) (10 * d), (int) (4 * d), (int) (10 * d), (int) (10 * d));
        for (int id : new int[]{R.id.headline, R.id.summary, R.id.meta}) {
            View t = v.findViewById(id);
            t.setPadding((int) (12 * d), t.getPaddingTop() * 2 / 3, (int) (12 * d), t.getPaddingBottom());
        }
    }

    /**
     * TV: the name, the controls and the tabs in one thin bar at the top (three bars took a third of the screen).
     */
    private void tvTop() {
        float d = getResources().getDisplayMetrics().density;
        View title = findViewById(R.id.title);
        ViewGroup titleBox = (ViewGroup) title.getParent(), row1 = (ViewGroup) titleBox.getParent();
        ViewGroup row2 = (ViewGroup) findViewById(R.id.settings).getParent();
        View hsv = (View) findViewById(R.id.tabs).getParent();
        View lang = findViewById(R.id.langButton);
        row1.getChildAt(0).setVisibility(View.GONE); // the app's mark
        titleBox.setVisibility(View.GONE);           // the name (the counter with it)
        ((ViewGroup) hsv.getParent()).removeView(hsv);
        row1.addView(hsv, 0, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        int at = row1.indexOfChild(lang);
        List<View> moved = new ArrayList<>();
        for (int i = 0; i < row2.getChildCount(); i++) moved.add(row2.getChildAt(i));
        row2.removeAllViews();
        row2.setVisibility(View.GONE);
        boolean first = true;
        for (View c : moved) {
            if (!(c instanceof TextView) && !(c instanceof ImageView)) continue; // the stretchy gap
            if (c instanceof TextView && c.getId() == View.NO_ID) continue;   // the names ("ਅੱਖਰ", "ਰਫ਼ਤਾਰ")
            if (c.getId() == R.id.speedLabel) ((TextView) c).setTextSize(12); // (kept: it shows the speed)
            ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) c.getLayoutParams();
            LinearLayout.LayoutParams nl = new LinearLayout.LayoutParams(lp.width, lp.height);
            nl.setMarginStart((int) ((first ? 12 : c.getId() == R.id.speedLabel ? 14 : 6) * d));
            first = false;
            row1.addView(c, at++, nl);
        }
        row1.setPadding(row1.getPaddingLeft(), (int) (4 * d), row1.getPaddingRight(), (int) (6 * d));
        findViewById(R.id.tabs).setPadding(0, 0, (int) (8 * d), 0);
    }

    /** A tablet held sideways (or a TV): two cards side by side, the same height, with an even gap. */
    private boolean twoColumns() { return Ui.tv(this) || (tabletCards() && getResources().getConfiguration().screenWidthDp >= 1000); }

    /** TV: small cards (picture on top), several to a row. */
    private boolean tvGrid() { return Ui.tv(this); }

    /** Cards side by side: a TV 4 (3 on a narrow one), a tablet held sideways 2, else 1. */
    private int columns() {
        if (tvGrid()) return Math.max(3, Math.min(4, (getResources().getConfiguration().screenWidthDp - 68) / 210));
        return twoColumns() ? 2 : 1;
    }

    /** Several rows side by side in one row of the list (cols wide; the last row's empty places left blank). */
    private static final class Pair {
        final List<Object> items = new ArrayList<>();
        final int cols;
        Pair(int cols) { this.cols = cols; }
    }

    private static boolean isCard(Object o) { return o instanceof NewsItem || o instanceof DebateRow; }

    /** Neighbouring cards share a row (on a TV, two headline lines share one too). */
    private void pairUp() {
        int cols = columns();
        if (cols < 2) return;
        boolean lines = tvGrid();
        List<Object> r2 = new ArrayList<>();
        List<Integer> s2 = new ArrayList<>();
        for (int i = 0; i < rows.size(); i++) {
            Object o = rows.get(i);
            boolean card = isCard(o), line = lines && o instanceof Headline;
            if (card || line) {
                int max = card ? cols : 2;
                Pair p = new Pair(max);
                int last = i;
                while (last < rows.size() && p.items.size() < max
                        && (card ? isCard(rows.get(last)) : rows.get(last) instanceof Headline)) {
                    p.items.add(rows.get(last));
                    last++;
                }
                r2.add(p.items.size() == 1 && !card ? o : p);
                s2.add(storyNo.get(last - 1));
                i = last - 1;
            } else {
                r2.add(o);
                s2.add(storyNo.get(i));
            }
        }
        rows.clear(); rows.addAll(r2);
        storyNo.clear(); storyNo.addAll(s2);
    }

    // ---------------------------------------------------------------- 🗣 ਬਹਿਸਾਂ

    private static final class DebateRow {
        final Debates.Ep e; final NewsItem n;
        DebateRow(Debates.Ep e) { this.e = e; this.n = e.asItem(); }
    }

    private static final class LiveShow {
        final Debates.Show s;
        LiveShow(Debates.Show s) { this.s = s; }
    }

    private boolean debatesLoading;
    /** Which debates to show: all, SPINE, or SPINELESS. */
    private String debateFilter = "";
    private static final Object ADD_CHANNEL = new Object();

    /**
     * The debates tab: what is on air right now (opens the live channel), then each day's debates — the
     * channels, shows and subjects you like first, the ones you dislike at the end of their day.
     */
    /** 💰 ਪੈਸਾ: Sensex, Nifty, the dollar, gold and crude on top; then the money news in four groups. */
    private void buildMoney() {
        rows.add(MARKET_ROW);
        storyNo.add(storyCount);
        if (Money.due(this) && !marketsLoading) {
            marketsLoading = true;
            details.execute(() -> {
                boolean changed = Money.fetch(getApplicationContext());
                main.post(() -> { marketsLoading = false; if (changed && !isFinishing()) adapter.notifyDataSetChanged(); });
            });
        }
        long since = System.currentTimeMillis() - 36 * 3600_000L;
        List<List<NewsItem>> groups = new ArrayList<>();
        for (int g = 0; g < 4; g++) groups.add(new ArrayList<>());
        for (NewsItem n : all) if ((n.cats & NewsRepository.CAT_PAISA) != 0 && n.time >= since) groups.get(Money.group(n)).add(n);
        for (int g = 0; g < 4; g++) {
            List<NewsItem> l = groups.get(g);
            if (l.isEmpty()) continue;
            l.sort((a, b) -> Long.compare(b.time, a.time));
            rows.add(Money.title(g));
            storyNo.add(storyCount);
            for (int k = 0; k < Math.min(12, l.size()); k++) { rows.add(l.get(k)); storyNo.add(++storyCount); }
        }
        rows.add(ARCHIVE_BUTTON);
        storyNo.add(storyCount);
    }

    private boolean marketsLoading;
    private static final Object MARKET_ROW = new Object();

    /** The day's money numbers, in a box (a tap fetches them again). */
    private View marketRow(View v) {
        TextView t = v instanceof TextView ? (TextView) v : new TextView(this);
        float d = getResources().getDisplayMetrics().density;
        String line = Money.line(this);
        String when = Money.at(this) > 0 ? Ui.ago(Money.at(this)) : "";
        t.setText(line.isEmpty() ? Ui.L("ਅੱਜ ਦੇ ਭਾਅ ਆ ਰਹੇ ਹਨ…") : Ui.L("ਅੱਜ ਦੇ ਭਾਅ") + (when.isEmpty() ? "" : "  ·  " + when) + "\n" + line);
        t.setTextSize(17 * scale);
        t.setTextColor(getColor(R.color.text));
        t.setLineSpacing(0, 1.25f);
        t.setBackgroundResource(R.drawable.card_bg);
        int p = (int) (16 * d);
        t.setPadding(p, p, p, p);
        AbsListView.LayoutParams lp = new AbsListView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        t.setLayoutParams(lp);
        t.setOnClickListener(x -> {
            if (marketsLoading) return;
            marketsLoading = true;
            details.execute(() -> { Money.fetch(getApplicationContext()); main.post(() -> { marketsLoading = false; adapter.notifyDataSetChanged(); }); });
        });
        return t;
    }

    private void buildDebates() {
        Debates.loadGroups(this);
        if (Debates.due(this) && !debatesLoading) {
            debatesLoading = true;
            new Thread(() -> {
                boolean changed = Debates.refresh(getApplicationContext());
                main.post(() -> {
                    debatesLoading = false;
                    if (!isFinishing() && TAB_CATS[tab] == DEBATES && (changed || rows.size() < 3)) show();
                });
            }, "debates").start();
        }
        List<Debates.Show> air = Debates.onAir();
        if (!air.isEmpty()) {
            rows.add(Ui.L("🔴 ਹੁਣ ਟੀਵੀ ਤੇ ਲਾਈਵ"));
            storyNo.add(storyCount);
            for (Debates.Show s : air) { rows.add(new LiveShow(s)); storyNo.add(storyCount); }
        }
        rows.add(ADD_CHANNEL);
        storyNo.add(storyCount);
        List<Debates.Ep> eps = Debates.saved(this);
        if (eps.isEmpty()) {
            rows.add(debatesLoading ? Ui.L("ਬਹਿਸਾਂ ਲੱਭ ਰਹੇ ਹਾਂ…") : Ui.L("ਬਹਿਸਾਂ ਨਹੀਂ ਮਿਲੀਆਂ। ਇੰਟਰਨੈੱਟ ਚੈੱਕ ਕਰਕੇ ਖਿੱਚ ਕੇ ਤਾਜ਼ਾ ਕਰੋ।"));
            storyNo.add(storyCount);
            return;
        }
        java.util.TreeMap<Long, List<DebateRow>> byDay = new java.util.TreeMap<>(java.util.Collections.reverseOrder());
        for (Debates.Ep e : eps) {
            if (!debateFilter.isEmpty() && !debateFilter.equals(e.show.group())) continue;
            long day = Ui.dayStart(e.time);
            List<DebateRow> l = byDay.get(day);
            if (l == null) { l = new ArrayList<>(); byDay.put(day, l); }
            l.add(new DebateRow(e));
        }
        for (java.util.Map.Entry<Long, List<DebateRow>> d : byDay.entrySet()) {
            List<DebateRow> l = d.getValue();
            java.util.Map<DebateRow, Double> b = new java.util.HashMap<>();
            // what you like (that show, not the whole channel), then what is being watched most right now
            for (DebateRow r : l) b.put(r, Likes.boost(r.n) + Math.log10(1 + r.e.perHour()));
            l.sort((x, y) -> {
                int c = Double.compare(b.get(y), b.get(x));
                return c != 0 ? c : Long.compare(y.e.time, x.e.time);
            });
            rows.add(Ui.dayLabel(d.getKey()));
            storyNo.add(storyCount);
            for (DebateRow r : l) { rows.add(r); storyNo.add(++storyCount); }
        }
    }

    /** One debate: the video's picture, channel, title, show and its time on air; ▶ ਵੇਖੋ plays it here. */
    private View debateCard(DebateRow r, View v, ViewGroup parent) {
        if (v == null) {
            v = getLayoutInflater().inflate(cardLayout(), parent, false);
            v.findViewById(R.id.card).setClipToOutline(true);
            if (tvGrid()) tvCardButtons(v);
        }
        Debates.Ep e = r.e;
        TextView h = v.findViewById(R.id.headline), s = v.findViewById(R.id.summary), m = v.findViewById(R.id.meta);
        h.setText(Ui.en ? EnglishNews.title(r.n) : e.title);
        h.setTextSize((tvGrid() ? 17 : 20) * scale);
        s.setText(e.show.show + (e.length().isEmpty() ? "" : "  ·  " + e.length()) + "  ·  " + e.show.hours());
        s.setTextSize((tvGrid() ? 14 : 16) * scale);
        s.setVisibility(View.VISIBLE);
        ((TextView) v.findViewById(R.id.badge)).setText(e.show.channel);
        String g = e.show.group();
        m.setText(Ui.ago(e.time) + (e.views > 0 ? "  ·  " + views(e.views) : "") + "  ·  " + e.show.lang
                + (g.isEmpty() ? "" : "  ·  " + Debates.label(g))
                + (Likes.forYou(r.n) ? Ui.L("  ·  ਤੁਹਾਡੀ ਪਸੰਦ") : ""));
        m.setTextSize((tvGrid() ? 13 : 15) * scale);
        View box = v.findViewById(R.id.imageBox);
        box.setVisibility(View.VISIBLE);
        ViewGroup.LayoutParams lp = box.getLayoutParams();
        int want = (int) (getResources().getDisplayMetrics().density * (tvGrid() ? TV_PIC : narrowPhone() ? 115 : scale > 1.3f ? 140 : 170));
        if ((!tabletCards() || tvGrid()) && lp.height != want) { lp.height = want; box.setLayoutParams(lp); }
        ImageView img = v.findViewById(R.id.image);
        ImageLoader.get(this).load(img, e.thumb(), () -> img.setImageDrawable(null));
        boolean seen = Ui.isRead(this, r.n.id);
        v.findViewById(R.id.card).setBackgroundResource(seen ? R.drawable.card_bg_read : R.drawable.card_bg);
        TextView mark = v.findViewById(R.id.readMark);
        mark.setVisibility(seen ? View.VISIBLE : View.GONE);
        if (seen) Ui.icons(mark, Ui.L("✓ ਵੇਖ ਲਈ"));
        v.findViewById(R.id.play).setVisibility(View.GONE);
        TextView read = v.findViewById(R.id.read);
        Ui.icons(read, Ui.L("▶ ਵੇਖੋ"));
        read.setOnClickListener(x -> openDebate(r));
        v.findViewById(R.id.card).setOnClickListener(x -> openDebate(r));
        thumbs(v, r.n, false);
        return v;
    }

    private void openDebate(DebateRow r) {
        if (playback.bulletin()) playback.pause(); else speaker.stop();
        radio.stop();
        Ui.markRead(this, r.n.id);
        Likes.opened(this, r.n);
        startActivity(DebateTaste.intent(this, r.e));
    }

    /** Ui.L("+ ਆਪਣਾ ਚੈਨਲ ਜੋੜੋ"): any YouTube channel's videos join the debates (and the 👍 / 👎 learning). */
    private View addChannelRow(View v) {
        v = playerRow(v, 0);
        // which debates: all, the independents ("spine"), or the channels called "Godi media" ("spineless")
        controls(v, new String[]{(debateFilter.isEmpty() ? "✓ " : "") + Ui.L("ਸਾਰੀਆਂ"),
                        (debateFilter.equals(Debates.SPINE) ? "✓ " : "") + Debates.label(Debates.SPINE),
                        (debateFilter.equals(Debates.SPINELESS) ? "✓ " : "") + Debates.label(Debates.SPINELESS)},
                new Runnable[]{() -> setDebateFilter(""), () -> setDebateFilter(Debates.SPINE), () -> setDebateFilter(Debates.SPINELESS)});
        TextView b = v.findViewById(R.id.play);
        b.setVisibility(View.VISIBLE);
        int off = Debates.off(this).size();
        b.setText(Ui.L("ਚੈਨਲ ਚੁਣੋ · + ਆਪਣਾ ਚੈਨਲ ਜੋੜੋ") + (off > 0 ? "  ·  " + off + Ui.L(" ਬੰਦ") : ""));
        b.setBackgroundResource(R.drawable.btn_outline);
        b.setTextColor(getColor(R.color.accent));
        b.setTextSize(16 * Math.min(scale, 1.15f));
        b.setOnClickListener(x -> channelsDialog());
        return v;
    }

    /** "12K views" / "1.2M views". */
    private static String views(long v) {
        String n = v >= 1_000_000 ? String.format(java.util.Locale.US, "%.1fM", v / 1e6) : v >= 1000 ? (v / 1000) + "K" : String.valueOf(v);
        return n + Ui.L(" ਵਾਰ ਵੇਖੀ");
    }

    private void setDebateFilter(String f) {
        debateFilter = f;
        show();
        list.setSelection(0);
    }

    private void channelsDialog() { DebateChannels.show(this, this::show); }

    /** Ui.L("🔴 Aaj Tak · Halla Bol · ਸ਼ਾਮ 6–7 ਵਜੇ"): opens the channel's live stream. */
    private View liveRow(LiveShow l, View v) {
        v = playerRow(v, 0);
        controls(v, null, null);
        TextView b = v.findViewById(R.id.play);
        b.setVisibility(View.VISIBLE);
        Ui.icons(b, "▶  " + l.s.channel + "  ·  " + l.s.show + "\n" + l.s.hours() + Ui.L(" · ਹੁਣ ਲਾਈਵ ਵੇਖੋ"));
        b.setBackgroundResource(R.drawable.btn_outline);
        b.setTextColor(getColor(R.color.text));
        b.setTextSize(16 * Math.min(scale, 1.15f));
        b.setOnClickListener(x -> {
            TvChannels.Ch ch = null;
            for (TvChannels.Ch c : TvChannels.current(this)) if (c.name.toLowerCase(java.util.Locale.ROOT).contains(l.s.live)) { ch = c; break; }
            if (ch == null) { Toast.makeText(this, Ui.L("ਇਸ ਚੈਨਲ ਦੀ ਲਾਈਵ ਧਾਰਾ ਹਾਲੇ ਨਹੀਂ ਮਿਲੀ। ਟੀਵੀ ਸੂਚੀ ਖੋਲ੍ਹ ਰਹੇ ਹਾਂ।"), Toast.LENGTH_LONG).show(); openTv(); return; }
            if (playback.bulletin()) playback.pause(); else speaker.stop();
            radio.stop();
            startActivity(new Intent(this, TvPlayerActivity.class).putExtra("url", ch.url).putExtra("name", ch.shown()));
        });
        return v;
    }

    /** Looks for Punjab Television's newest video (background thread; at most hourly). */
    private void checkVideo() {
        if (PtvVideo.check(this)) main.post(() -> { if (!isFinishing()) adapter.notifyDataSetChanged(); });
    }

    /** Ui.L("📺 ਪੰਜਾਬ ਟੈਲੀਵਿਜ਼ਨ · ਤਾਜ਼ਾ ਵੀਡੀਓ") + its heading. Opens the screen that says the heading and plays it. */
    private View videoButton(View v) {
        v = playerRow(v, 0);
        controls(v, null, null);
        TextView b = v.findViewById(R.id.play);
        String title = PtvVideo.title(this);
        if (Ui.en && title != null && NewsRepository.hasGurmukhi(title)) { // Punjab Television's title in English too
            NewsItem t = new NewsItem();
            t.id = "ptv:" + PtvVideo.id(this);
            t.title = title;
            t.summary = "";
            title = EnglishNews.title(t);
        }
        v.setVisibility(title == null ? View.GONE : View.VISIBLE);
        b.setVisibility(title == null ? View.GONE : View.VISIBLE);
        if (title == null) return v;
        android.text.SpannableStringBuilder sb = new android.text.SpannableStringBuilder();
        sb.append(Ui.L("📺  ਪੰਜਾਬ ਟੈਲੀਵਿਜ਼ਨ · ਤਾਜ਼ਾ ਵੀਡੀਓ")).append(PtvVideo.heard(this) ? Ui.L("  ·  ✓ ਸੁਣ ਲਈ") : "").append("\n");
        int st = sb.length();
        sb.append(title);
        sb.setSpan(new android.text.style.StyleSpan(android.graphics.Typeface.NORMAL), st, sb.length(), 0);
        sb.setSpan(new RelativeSizeSpan(0.9f), st, sb.length(), 0);
        Ui.icons(b, sb);
        b.setMaxLines(4);
        b.setEllipsize(android.text.TextUtils.TruncateAt.END);
        b.setBackgroundResource(R.drawable.btn_outline);
        b.setTextColor(getColor(R.color.text));
        b.setTextSize(15 * Math.min(scale, 1.15f));
        b.setOnClickListener(x -> {
            speaker.stop();
            radio.stop(); // the video has its own sound
            startActivity(new Intent(this, VideoActivity.class));
        });
        return v;
    }

    // ---------------------------------------------------------------- ਨਾਲ-ਨਾਲ ਸਕ੍ਰੋਲ in the list

    @Override public boolean dispatchTouchEvent(android.view.MotionEvent e) {
        if (follow != null) follow.touch(e);
        return super.dispatchTouchEvent(e);
    }

    /** When the ਖ਼ਬਰਨਾਮਾ moves on to another story, bring that story's row into view. */
    private void followBulletin() {
        String id = speaker.bulletinStory();
        if (id == null) { followedStory = null; return; }
        if (id.equals(followedStory)) return;
        followedStory = id;
        scrollToStory();
    }

    private void scrollToStory() {
        String id = speaker.bulletinStory();
        if (id == null || !Follow.on(this) || !follow.allowed()) return;
        for (int i = 0; i < rows.size(); i++)
            for (NewsItem n : storiesIn(rows.get(i)))
                if (id.equals(n.id)) { list.smoothScrollToPositionFromTop(i, list.getHeight() / 5, 500); return; }
    }

    /** 📺 ਟੀਵੀ (top bar): the live channels. Playing a channel stops the ਖ਼ਬਰਨਾਮਾ voice and Akashvani (see TvPlayerActivity). */
    private void openTv() {
        startActivity(new Intent(this, TvActivity.class));
    }

    private void openArchive() {
        if (!playback.bulletin()) speaker.stop();
        startActivity(new Intent(this, ArchiveActivity.class));
    }

    /** Updates the "stories left" counter and fetches the text of the stories coming up. */
    private void onScrolled(int first, int visible) {
        int last = Math.min(rows.size() - 1, first + Math.max(0, visible - 1));
        int left = rows.isEmpty() ? 0 : storyCount - storyNo.get(Math.max(0, last));
        SpannableStringBuilder c = new SpannableStringBuilder();
        if (left > 0)
            c.append(Ui.L("ਬਾਕੀ ") + left + (TAB_CATS[tab] == DEBATES ? (left == 1 ? Ui.L(" ਬਹਿਸ") : Ui.L(" ਬਹਿਸਾਂ")) : left == 1 ? Ui.L(" ਖ਼ਬਰ") : Ui.L(" ਖ਼ਬਰਾਂ")));
        if (!Ui.tv(this)) { // phones and tablets: today's date after it (the TV hides this line)
            if (left > 0) c.append("  ·  ");
            int from = c.length();
            c.append(Ui.date(System.currentTimeMillis()));
            c.setSpan(new ForegroundColorSpan(getColor(R.color.meta)), from, c.length(), 0);
            c.setSpan(new RelativeSizeSpan(0.85f), from, c.length(), 0);
        }
        counter.setText(c);
        counter.setVisibility(c.length() > 0 ? View.VISIBLE : View.GONE);
        if (rows.isEmpty()) return;
        for (int i = first; i < rows.size() && i <= last + 6; i++) {
            for (NewsItem n : storiesIn(rows.get(i))) loadDetails(n);
        }
    }

    /** Fetches the story page in the background: fills the picture and key points and keeps the text offline. */
    private void loadDetails(NewsItem n) {
        if (n.detailed || !loading.add(n.id)) return;
        details.execute(() -> {
            repo.body(n);
            main.post(() -> {
                loading.remove(n.id);
                if (isFinishing()) return;
                main.removeCallbacks(redraw);
                main.postDelayed(redraw, 250); // one redraw for a burst of loads
            });
        });
    }

    /** "● point" lines; wrapped lines line up under the text, with a little gap between points. */
    private CharSequence bullets(List<String> pts, TextView tv) {
        SpannableStringBuilder sb = new SpannableStringBuilder();
        String dot = "●  ";
        int indent = (int) Math.ceil(tv.getPaint().measureText(dot));
        int accent = getColor(R.color.accent);
        for (int i = 0; i < pts.size(); i++) {
            int start = sb.length();
            sb.append(dot);
            sb.setSpan(new ForegroundColorSpan(accent), start, start + 1, 0);
            sb.append(pts.get(i));
            sb.setSpan(new LeadingMarginSpan.Standard(0, indent), start, sb.length(), 0);
            if (i < pts.size() - 1) {
                sb.append("\n");
                int gap = sb.length();
                sb.append(" \n");
                sb.setSpan(new RelativeSizeSpan(0.3f), gap, sb.length(), 0);
            }
        }
        return sb;
    }

    private final class Adapter extends BaseAdapter {
        @Override public int getCount() { return rows.size(); }
        @Override public Object getItem(int i) { return rows.get(i); }
        @Override public long getItemId(int i) { return i; }
        @Override public int getViewTypeCount() { return 12; }
        @Override public int getItemViewType(int i) {
            Object r = rows.get(i);
            return r instanceof String ? 0 : r instanceof Headline ? 2 : r instanceof Freebies ? 3 : r == BULLETIN_BUTTON ? 4
                    : r == ARCHIVE_BUTTON ? 5 : r == RADIO_BUTTON ? 6 : r == VIDEO_BUTTON ? 7 : r instanceof DebateRow ? 8
                    : r instanceof LiveShow || r == ADD_CHANNEL ? 9 : r instanceof Pair ? 10 : r == MARKET_ROW ? 11 : 1;
        }
        @Override public boolean isEnabled(int i) { return false; } // rows handle their own taps

        @Override public View getView(int i, View v, ViewGroup parent) {
            View out = rowView(i, v, parent);
            Ui.tvRow(out); // a TV: the remote goes to the card's own buttons
            return out;
        }

        private View rowView(int i, View v, ViewGroup parent) {
            Object row = rows.get(i);
            if (row instanceof Headline) return headlineRow((Headline) row, v, parent);
            if (row == BULLETIN_BUTTON) return bulletinButton(v);
            if (row == MARKET_ROW) return marketRow(v);
            if (row == ARCHIVE_BUTTON) return archiveButton(v);
            if (row == RADIO_BUTTON) return radioButton(v);
            if (row == VIDEO_BUTTON) return videoButton(v);
            if (row instanceof Freebies) return freebiesCard((Freebies) row, v);
            if (row instanceof DebateRow) return debateCard((DebateRow) row, v, parent);
            if (row instanceof LiveShow) return liveRow((LiveShow) row, v);
            if (row == ADD_CHANNEL) return addChannelRow(v);
            if (row instanceof Pair) return pairRow((Pair) row, v, parent);
            if (row instanceof String) {
                if (v == null) v = getLayoutInflater().inflate(R.layout.item_day, parent, false);
                TextView t = (TextView) v;
                Ui.icons(t, (String) row);
                t.setTextSize(19 * scale);
                return v;
            }
            return newsCard((NewsItem) row, v, parent);
        }

        /** Cards (or headline lines) side by side, stretched to the same height; each place keeps its view for reuse. */
        private View pairRow(Pair p, View v, ViewGroup parent) {
            LinearLayout row;
            if (v == null || ((LinearLayout) v).getChildCount() != p.cols) {
                row = new LinearLayout(MainActivity.this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setBaselineAligned(false);
                int gap = (int) ((tvGrid() ? 8 : 10) * getResources().getDisplayMetrics().density);
                for (int k = 0; k < p.cols; k++) {
                    android.widget.FrameLayout f = new android.widget.FrameLayout(MainActivity.this);
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1);
                    if (k > 0) lp.setMarginStart(gap);
                    if (k < p.cols - 1) lp.setMarginEnd(gap);
                    row.addView(f, lp);
                }
            } else row = (LinearLayout) v;
            for (int k = 0; k < p.cols; k++) {
                android.widget.FrameLayout f = (android.widget.FrameLayout) row.getChildAt(k);
                if (k >= p.items.size()) { f.removeAllViews(); continue; } // the last row: an empty place
                Object o = p.items.get(k);
                String kind = o instanceof NewsItem ? "news" : o instanceof DebateRow ? "debate" : "line";
                View old = f.getChildCount() > 0 ? f.getChildAt(0) : null;
                if (old != null && !kind.equals(old.getTag(R.id.card))) old = null;
                View nv = o instanceof NewsItem ? newsCard((NewsItem) o, old, f)
                        : o instanceof DebateRow ? debateCard((DebateRow) o, old, f) : headlineRow((Headline) o, old, f);
                nv.setTag(R.id.card, kind);
                if (nv != old) {
                    f.removeAllViews();
                    f.addView(nv, new android.widget.FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                    View card = nv.findViewById(R.id.card);
                    if (card != null) {
                        ViewGroup.LayoutParams clp = card.getLayoutParams();
                        clp.height = ViewGroup.LayoutParams.MATCH_PARENT; // all cards as tall as the tallest
                        card.setLayoutParams(clp);
                    }
                }
            }
            return row;
        }

        private View newsCard(NewsItem n, View v, ViewGroup parent) {
            if (v == null) {
                v = getLayoutInflater().inflate(cardLayout(), parent, false);
                v.findViewById(R.id.card).setClipToOutline(true); // round the picture's corners too
                if (tvGrid()) tvCardButtons(v);
                else calmCard(v);
            }
            TextView h = v.findViewById(R.id.headline), s = v.findViewById(R.id.summary), m = v.findViewById(R.id.meta);
            TextView badge = v.findViewById(R.id.badge);
            View box = v.findViewById(R.id.imageBox);
            ImageView img = v.findViewById(R.id.image);

            h.setText(EnglishNews.title(n));
            h.setTextSize((tvGrid() ? 17 : 22) * scale);
            s.setTextSize((tvGrid() ? 14.5f : 18.5f) * scale);
            // English mode: a Punjabi paper's key points in English (its summary until they come); an English paper's own summary
            List<String> pts = Ui.en ? (n.english ? EnglishNews.enPoints(MainActivity.this, n) : EnglishNews.points(n, repo.keyPoints(n))) : repo.keyPoints(n);
            if (Ui.en && pts == null && EnglishNews.summary(n) != null && !EnglishNews.summary(n).isEmpty()) { s.setText(EnglishNews.summary(n)); s.setVisibility(View.VISIBLE); }
            else if (pts != null) { s.setText(bullets(pts, s)); s.setVisibility(View.VISIBLE); }
            else if (n.summary != null && !n.summary.isEmpty()) { s.setText(n.summary); s.setVisibility(View.VISIBLE); }
            else if (!n.detailed) { s.setText(R.string.loading_full); s.setVisibility(View.VISIBLE); }
            else s.setVisibility(View.GONE);
            if (summaryLines() > 0) { s.setMaxLines(summaryLines()); s.setEllipsize(android.text.TextUtils.TruncateAt.END); }
            if (narrowPhone()) { h.setTextSize(19 * scale); s.setTextSize(16 * scale); }

            String kind = Importance.kindLabel(n);
            String meta = (kind != null ? kind + "  ·  " : "") + Ui.ago(n.time)
                    + (Likes.forYou(n) ? Ui.L("  ·  ਤੁਹਾਡੀ ਪਸੰਦ") : "");
            if (!Ui.en && n.english && NewsRepository.hasGurmukhi(n.title)) meta += "\n" + getString(R.string.translated); // (English mode: said on the story page)
            else if (!Ui.en && n.english) meta += "\nਅੰਗਰੇਜ਼ੀ ਵਿੱਚ (ਮੁਫ਼ਤ ਅਨੁਵਾਦ ਦੀ ਹੱਦ ਪੂਰੀ)";
            m.setTextSize((tvGrid() ? 13 : 15) * scale);
            badge.setText(Ui.L(n.source));
            if (tvGrid()) badge.setTextSize(14);

            ViewGroup.LayoutParams lp = box.getLayoutParams();
            int want = (int) (getResources().getDisplayMetrics().density * (tvGrid() ? TV_PIC : narrowPhone() ? 100 : scale > 1.3f ? 120 : 140));
            if ((!tabletCards() || tvGrid()) && lp.height != want) { lp.height = want; box.setLayoutParams(lp); }
            if (n.image == null) {
                img.setImageDrawable(null);
                img.setTag(null);
                box.setVisibility(n.detailed ? View.GONE : View.VISIBLE);
            } else {
                box.setVisibility(View.VISIBLE);
                ImageLoader.get(MainActivity.this).load(img, n.image, () -> img.setImageDrawable(null));
            }
            // without a picture, the source name moves to the bottom line
            boolean read = Ui.isRead(MainActivity.this, n.id);
            if (!tvGrid() && read) meta += "  ·  " + getString(R.string.read_mark);
            Ui.icons(m, box.getVisibility() == View.GONE ? Ui.L(n.source) + "  ·  " + meta : meta);
            if (!tvGrid()) { // phones and tablets: read stories fade (disliked ones more); the full story keeps 👍 👎
                v.findViewById(R.id.card).setAlpha(Likes.vote(MainActivity.this, n.id) < 0 ? 0.45f : read ? 0.6f : 1f);
                read = false; // (none of the green look below)
            }

            // stories already opened: greyed out with a tick, but kept in the list
            // text stays fully readable; only a light tint and the green mark show it was read
            v.findViewById(R.id.card).setBackgroundResource(read ? R.drawable.card_bg_read : R.drawable.card_bg);
            h.setTextColor(getColor(R.color.text));
            s.setTextColor(getColor(R.color.text2));
            img.setAlpha(read ? 0.85f : 1f);
            TextView mark = v.findViewById(R.id.readMark);
            mark.setVisibility(read ? View.VISIBLE : View.GONE);
            if (read) Ui.icons(mark, getString(R.string.read_mark));
            mark.setTextSize(15 * scale);

            // 🔊 reads this card's headline and key points; ⏹ while it is reading
            TextView play = v.findViewById(R.id.play);
            play.setVisibility(speaker.isReady() ? View.VISIBLE : View.GONE);
            boolean playing = speaker.isSpeaking(n.id);
            Ui.icons(play, tvGrid() ? (playing ? "⏹" : "🔊") : playing ? Ui.L("⏹ ਰੋਕੋ") : Ui.L("🔊 ਸੁਣੋ")); // solid orange while reading, so a tap clearly "took"
            play.setBackgroundResource(playing ? R.drawable.btn_listen : R.drawable.btn_outline);
            play.setTextColor(playing ? 0xFFFFFFFF : getColor(R.color.text));
            play.setOnClickListener(x -> togglePlay(n));

            v.findViewById(R.id.card).setOnClickListener(x -> open(n));
            v.findViewById(R.id.read).setOnClickListener(x -> open(n));
            if (tvGrid()) thumbs(v, n, false);
            return v;
        }
    }
}
