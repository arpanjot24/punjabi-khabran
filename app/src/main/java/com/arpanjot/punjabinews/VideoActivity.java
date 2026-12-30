package com.arpanjot.punjabinews;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;


/**
 * 📺 ਪੰਜਾਬ ਟੈਲੀਵਿਜ਼ਨ: shows the heading of the channel's newest video and plays it in YouTube's own player,
 * kept small — the idea is to listen. A big ⏸ ਰੋਕੋ / ▶ ਚਲਾਓ button controls it. (YouTube does not allow apps to take out only the sound, so its player
 * stays on screen; the screen is kept on so the sound doesn't stop.)
 */
public class VideoActivity extends Activity {
    private final Handler main = new Handler(Looper.getMainLooper());
    private WebView web;
    private TextView status, toYoutube, pauseBtn;
    private boolean playing;
    private String id, title;
    private boolean debate;
    private android.view.View bar, scrollView;

    private boolean playingNow() { return playing; }

    /** In the small window only the picture shows. */
    private void showChrome(boolean on) {
        if (web == null) return;
        bar.setVisibility(on ? View.VISIBLE : View.GONE);
        android.view.ViewGroup body = (android.view.ViewGroup) web.getParent();
        for (int i = 0; i < body.getChildCount(); i++) { View c = body.getChildAt(i); if (c != web) c.setVisibility(on ? View.VISIBLE : View.GONE); }
        body.setPadding(on ? pad : 0, on ? pad : 0, on ? pad : 0, on ? pad : 0);
        if (on) sizePlayer();
        else web.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, pipHeight));
    }

    private int pad, pipHeight = ViewGroup.LayoutParams.MATCH_PARENT;

    private void closedFromPip() { finish(); }

    // ---------------------------------------------------------------- picture-in-picture

    private boolean resumed, pip, toNewsLater;

    @Override protected void onResume() { super.onResume(); resumed = true; }
    @Override protected void onPause() { super.onPause(); resumed = false; }

    /** Into a small window in the corner, playing on; false when the phone does not allow it. */
    private boolean toPip() {
        if (Build.VERSION.SDK_INT < 26 || !getPackageManager().hasSystemFeature(android.content.pm.PackageManager.FEATURE_PICTURE_IN_PICTURE)) return false;
        try {
            return enterPictureInPictureMode(new android.app.PictureInPictureParams.Builder()
                    .setAspectRatio(new android.util.Rational(16, 9)).build());
        } catch (Exception e) { return false; }
    }

    /** Going home or to another app: keep playing in the small window. */
    @Override protected void onUserLeaveHint() { super.onUserLeaveHint(); if (playingNow()) toPip(); }

    /** ‹ ਪਿੱਛੇ: back to the news, the picture keeps playing in the corner. */
    private void backToNews() {
        if (playingNow() && Ui.pipBlocked(this)) { Ui.askPip(this); return; } // switched off on this phone
        if (playingNow() && toPip()) toNewsLater = true; // the news comes forward once the small window has settled
        else finish();
    }

    @Override public void onBackPressed() { if (Ui.tv(this)) finish(); else backToNews(); } // TV: back where it came from

    /**
     * A TV's remote: OK or ⏯ plays and pauses, ◀ 10 seconds back, ▶ 30 seconds on (while the video has the remote;
     * ▲ ▼ go to the buttons below). Phones and tablets: unchanged.
     */
    @Override public boolean dispatchKeyEvent(android.view.KeyEvent e) {
        if (Ui.tv(this) && web != null && e.getAction() == android.view.KeyEvent.ACTION_DOWN) {
            android.view.View f = getCurrentFocus();
            boolean onVideo = f == null || f == web;
            int k = e.getKeyCode();
            if (k == android.view.KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE || (onVideo && (k == android.view.KeyEvent.KEYCODE_DPAD_CENTER || k == android.view.KeyEvent.KEYCODE_ENTER))) {
                web.evaluateJavascript(playing ? "pause()" : "play()", null); return true;
            }
            if (k == android.view.KeyEvent.KEYCODE_MEDIA_FAST_FORWARD || (onVideo && k == android.view.KeyEvent.KEYCODE_DPAD_RIGHT)) { web.evaluateJavascript("seek(30)", null); return true; }
            if (k == android.view.KeyEvent.KEYCODE_MEDIA_REWIND || (onVideo && k == android.view.KeyEvent.KEYCODE_DPAD_LEFT)) { web.evaluateJavascript("seek(-10)", null); return true; }
        }
        return super.dispatchKeyEvent(e);
    }

    @Override public void onPictureInPictureModeChanged(boolean in, android.content.res.Configuration c) {
        super.onPictureInPictureModeChanged(in, c);
        pip = in;
        // some phones (Xiaomi) close the small window if another screen opens while it is still forming: wait a moment
        if (in && toNewsLater) {
            toNewsLater = false;
            new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> {
                if (pip && !isFinishing()) startActivity(new Intent(this, MainActivity.class)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT));
            }, 900);
        }
        pipHeight = (int) (c.screenHeightDp * getResources().getDisplayMetrics().density);
        showChrome(!in);
        // the small window's ✕: it closes without coming back to full screen
        if (!in) new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> { if (!resumed && !isFinishing()) closedFromPip(); }, 600);
    }

    private boolean playerReady, ttsDone, started;

    @Override protected void attachBaseContext(android.content.Context b) { super.attachBaseContext(Ui.withLang(b)); }

    @Override protected void onCreate(Bundle b) {
        Ui.applyLook(this);
        super.onCreate(b);
        debate = getIntent().getStringExtra("yt") != null; // a debate from 🗣 ਬਹਿਸਾਂ, not Punjab Television
        id = debate ? getIntent().getStringExtra("yt") : PtvVideo.id(this);
        title = debate ? getIntent().getStringExtra("title") : PtvVideo.title(this);
        if (debate) DebateTaste.opened(this, getIntent()); // the learning: what was chosen
        if (id == null) { finish(); return; }
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        float d = getResources().getDisplayMetrics().density, scale = Ui.scale(this);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(getColor(R.color.bg));
        LinearLayout bar = new LinearLayout(this);
        this.bar = bar;
        bar.setBackgroundColor(getColor(R.color.bar));
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding((int) (10 * d), (int) (8 * d), (int) (16 * d), (int) (8 * d));
        TextView back = new TextView(this);
        back.setText(Ui.L("‹ ਪਿੱਛੇ"));
        back.setTextSize(18);
        back.setTextColor(getColor(R.color.text));
        Ui.face(back, android.graphics.Typeface.BOLD);
        back.setBackgroundResource(R.drawable.btn_outline);
        back.setPadding((int) (14 * d), (int) (7 * d), (int) (14 * d), (int) (7 * d));
        back.setOnClickListener(v -> backToNews());
        bar.addView(back);
        TextView name = new TextView(this);
        Ui.icons(name, debate ? "🗣 " + getIntent().getStringExtra("label") : Ui.L("📺 ਪੰਜਾਬ ਟੈਲੀਵਿਜ਼ਨ"));
        name.setMaxLines(1);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        name.setTextSize(21);
        name.setTextColor(getColor(R.color.text));
        Ui.face(name, android.graphics.Typeface.BOLD);
        name.setPadding((int) (14 * d), 0, 0, 0);
        bar.addView(name);
        root.addView(bar);

        ScrollView scroll = new ScrollView(this);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        pad = (int) (16 * d);
        body.setPadding(pad, pad, pad, pad);
        TextView kicker = new TextView(this);
        kicker.setText(debate ? Ui.L("ਬਹਿਸ") : Ui.L("ਤਾਜ਼ਾ ਵੀਡੀਓ"));
        kicker.setTextSize(15 * scale);
        kicker.setTextColor(getColor(R.color.accent));
        Ui.face(kicker, android.graphics.Typeface.BOLD);
        body.addView(kicker);
        TextView head = new TextView(this);
        head.setText(title);
        head.setTextSize(21 * scale);
        head.setTextColor(getColor(R.color.text));
        Ui.face(head, android.graphics.Typeface.BOLD);
        head.setLineSpacing(0, 1.2f);
        head.setPadding(0, (int) (4 * d), 0, (int) (14 * d));
        body.addView(head);

        // a small player: enough to see it is playing, the sound is what matters
        web = new WebView(this);
        WebSettings ws = web.getSettings();
        ws.setJavaScriptEnabled(true);
        ws.setMediaPlaybackRequiresUserGesture(false);
        web.setWebChromeClient(new WebChromeClient());
        web.addJavascriptInterface(new Bridge(), "Android");
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(1, 1);
        lp.gravity = Gravity.CENTER_HORIZONTAL;
        body.addView(web, lp);
        sizePlayer();

        status = new TextView(this);
        status.setTextSize(17 * scale);
        status.setTextColor(getColor(R.color.text2));
        status.setGravity(Gravity.CENTER);
        status.setPadding(0, (int) (12 * d), 0, (int) (12 * d));
        status.setText(Ui.L("ਵੀਡੀਓ ਲੋਡ ਹੋ ਰਹੀ ਹੈ…"));
        body.addView(status);

        pauseBtn = new TextView(this);
        pauseBtn.setGravity(Gravity.CENTER);
        pauseBtn.setTextSize(18 * Math.min(scale, 1.15f));
        Ui.face(pauseBtn, android.graphics.Typeface.BOLD);
        pauseBtn.setTextColor(getColor(R.color.on_accent));
        pauseBtn.setBackgroundResource(R.drawable.btn_listen);
        pauseBtn.setPadding(pad, (int) (10 * d), pad, (int) (10 * d));
        pauseBtn.setVisibility(View.GONE);
        pauseBtn.setOnClickListener(v -> { if (web != null) web.evaluateJavascript(playing ? "pause()" : "play()", null); });
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        plp.bottomMargin = (int) (10 * d);
        body.addView(pauseBtn, plp);

        // 🌙: screen almost black while the sound plays on (like listening with the screen off); any tap wakes it
        TextView dark = new TextView(this);
        Ui.icons(dark, Ui.L("🌙  ਸਕਰੀਨ ਹਨੇਰੀ ਕਰੋ · ਸਿਰਫ਼ ਆਵਾਜ਼ ਸੁਣੋ"));
        dark.setGravity(Gravity.CENTER);
        dark.setTextSize(17 * Math.min(scale, 1.15f));
        Ui.face(dark, android.graphics.Typeface.BOLD);
        dark.setTextColor(getColor(R.color.text));
        dark.setBackgroundResource(R.drawable.btn_outline);
        dark.setPadding(pad, (int) (10 * d), pad, (int) (10 * d));
        dark.setOnClickListener(v -> setDark(true));
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dlp.bottomMargin = (int) (10 * d);
        body.addView(dark, dlp);

        toYoutube = new TextView(this);
        toYoutube.setText(Ui.L("YouTube ਵਿੱਚ ਖੋਲ੍ਹੋ"));
        toYoutube.setTextSize(17 * Math.min(scale, 1.15f));
        toYoutube.setGravity(Gravity.CENTER);
        toYoutube.setTextColor(getColor(R.color.text));
        toYoutube.setBackgroundResource(R.drawable.btn_outline);
        toYoutube.setPadding(pad, (int) (10 * d), pad, (int) (10 * d));
        toYoutube.setOnClickListener(v -> openInYoutube());
        body.addView(toYoutube, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // for those who cannot watch it all: the matters named in the title, with today's written news on each
        LinearLayout topics = new LinearLayout(this);
        topics.setOrientation(LinearLayout.VERTICAL);
        topics.setPadding(0, (int) (22 * d), 0, (int) (24 * d));
        body.addView(topics);
        if (!debate) new Thread(() -> fillTopics(topics, scale)).start();
        scroll.addView(body);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        Ui.readingWidth(scroll, 900);
        setContentView(root);
        Ui.tvScreen(this);

        String html = "<html><head><meta name=viewport content='width=device-width,initial-scale=1'>"
                + "<style>html,body{margin:0;height:100%;background:#000}</style></head><body><div id=p></div>"
                + "<script src='https://www.youtube.com/iframe_api'></script><script>var player;"
                + "function onYouTubeIframeAPIReady(){player=new YT.Player('p',{width:'100%',height:'100%',videoId:'" + id + "',"
                + "playerVars:{playsinline:1,rel:0},events:{onReady:function(){Android.ready()},"
                + "onError:function(e){Android.error(e.data)},onStateChange:function(e){Android.state(e.data)}}});}"
                + "function play(){if(player)player.playVideo();}function pause(){if(player)player.pauseVideo();}"
                + "function seek(s){if(player)player.seekTo(Math.max(0,player.getCurrentTime()+s),true);}</script></body></html>";
        // YouTube's player wants to know which app it is in
        web.loadDataWithBaseURL("https://com.arpanjot.punjabinews/", html, "text/html", "utf-8", null);

        ttsDone = true; // the heading is shown, not spoken
    }

    /**
     * Ui.L("ਇਸ ਵੀਡੀਓ ਦੇ ਮੁੱਦੇ"): each matter from the video's title as a point, and under it the day's written news
     * about it from Punjab's papers (a tap opens the story). What is said in the video itself cannot be read by
     * an app, so this is a companion to it, not a summary of it — and the page says so.
     */
    private void fillTopics(LinearLayout box, float scale) {
        NewsRepository repo = NewsRepository.get(this);
        long since = System.currentTimeMillis() - 48 * 3600000L;
        java.util.List<NewsItem> pool = new java.util.ArrayList<>();
        for (NewsItem n : repo.cached()) {
            if (n.time < since || (n.cats & NewsRepository.CAT_LEKH) != 0) continue;
            if (Importance.isPunjab(n) || n.source.startsWith("ਪੰਜਾਬ ਟੈਲੀਵਿਜ਼ਨ")) pool.add(n);
        }
        java.util.List<VideoTopics.Topic> found = VideoTopics.match(title, pool);
        // first key point of each matched story, where its text is already on the phone
        java.util.Map<NewsItem, String> gist = new java.util.HashMap<>();
        for (VideoTopics.Topic t : found) for (NewsItem n : t.news) {
            java.util.List<String> kp = repo.keyPoints(n);
            String g = kp != null && !kp.isEmpty() ? kp.get(0) : n.summary;
            if (g != null && g.length() > 220) g = g.substring(0, 200).trim() + "…";
            if (g != null && !g.isEmpty()) gist.put(n, g);
        }
        main.post(() -> {
            if (isFinishing() || found.isEmpty()) return;
            float d = getResources().getDisplayMetrics().density;
            TextView h = new TextView(this);
            h.setText(Ui.L("ਇਸ ਵੀਡੀਓ ਦੇ ਮੁੱਦੇ"));
            h.setTextSize(19 * scale);
            h.setTextColor(getColor(R.color.accent));
            Ui.face(h, android.graphics.Typeface.BOLD);
            box.addView(h);
            boolean any = false;
            for (VideoTopics.Topic t : found) if (!t.news.isEmpty()) any = true;
            TextView note = new TextView(this);
            note.setText(any ? Ui.L("ਵੀਡੀਓ ਵਿੱਚ ਕੀ ਕਿਹਾ ਗਿਆ, ਉਹ ਐਪ ਨਹੀਂ ਪੜ੍ਹ ਸਕਦੀ। ਹੇਠਾਂ ਇਨ੍ਹਾਂ ਮੁੱਦਿਆਂ ਬਾਰੇ ਅਖ਼ਬਾਰਾਂ ਦੀਆਂ ਲਿਖਤੀ ਖ਼ਬਰਾਂ ਹਨ।")
                    : Ui.L("ਵੀਡੀਓ ਵਿੱਚ ਕੀ ਕਿਹਾ ਗਿਆ, ਉਹ ਐਪ ਨਹੀਂ ਪੜ੍ਹ ਸਕਦੀ। ਇਹ ਮੁੱਦੇ ਵੀਡੀਓ ਦੇ ਸਿਰਲੇਖ ਵਿੱਚੋਂ ਹਨ।"));
            note.setTextSize(14 * scale);
            note.setTextColor(getColor(R.color.meta));
            note.setPadding(0, (int) (2 * d), 0, (int) (8 * d));
            box.addView(note);
            for (VideoTopics.Topic t : found) {
                TextView tp = new TextView(this);
                tp.setText("●  " + t.text);
                tp.setTextSize(18 * scale);
                tp.setTextColor(getColor(R.color.text));
                Ui.face(tp, android.graphics.Typeface.BOLD);
                tp.setPadding(0, (int) (12 * d), 0, (int) (4 * d));
                box.addView(tp);
                for (NewsItem n : t.news) {
                    android.text.SpannableStringBuilder sb = new android.text.SpannableStringBuilder();
                    sb.append(n.title);
                    sb.setSpan(new android.text.style.StyleSpan(android.graphics.Typeface.BOLD), 0, sb.length(), 0);
                    String g = gist.get(n);
                    if (g != null) sb.append("\n").append(g);
                    int at = sb.length();
                    sb.append("\n").append(n.source).append("  ·  ").append(Ui.ago(n.time)).append(Ui.L("  ·  ਪੂਰੀ ਖ਼ਬਰ ›"));
                    sb.setSpan(new android.text.style.RelativeSizeSpan(0.82f), at, sb.length(), 0);
                    sb.setSpan(new android.text.style.ForegroundColorSpan(getColor(R.color.accent)), at, sb.length(), 0);
                    TextView card = new TextView(this);
                    card.setText(sb);
                    card.setTextSize(16 * scale);
                    card.setTextColor(getColor(R.color.text2));
                    card.setBackgroundResource(R.drawable.card_bg);
                    int p = (int) (12 * d);
                    card.setPadding(p, (int) (10 * d), p, (int) (10 * d));
                    card.setOnClickListener(v -> {
                        if (web != null) web.evaluateJavascript("pause()", null); // the story may be read aloud
                        Ui.markRead(this, n.id);
                        MainActivity.opened = n;
                        startActivity(new Intent(this, ArticleActivity.class));
                    });
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    lp.setMargins((int) (18 * d), (int) (4 * d), 0, (int) (4 * d));
                    box.addView(card, lp);
                }
            }
        });
    }

    /** The player fills the screen's width (16:9), but never more than 60% of its height (e.g. turned sideways). */
    private void sizePlayer() {
        if (web == null) return; // (the video was closed or reopened meanwhile)
        android.util.DisplayMetrics m = getResources().getDisplayMetrics();
        int w = m.widthPixels - (int) (32 * m.density), h = w * 9 / 16;
        int maxH = (int) (m.heightPixels * 0.6f);
        if (h > maxH) { h = maxH; w = h * 16 / 9; }
        ViewGroup.LayoutParams lp = web.getLayoutParams();
        lp.width = w;
        lp.height = h;
        web.setLayoutParams(lp);
    }

    private boolean dark;

    /** Lowest brightness (the sound keeps playing) or back to normal. */
    private void setDark(boolean on) {
        dark = on;
        WindowManager.LayoutParams a = getWindow().getAttributes();
        a.screenBrightness = on ? 0.0f : WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE;
        getWindow().setAttributes(a);
        if (on) android.widget.Toast.makeText(this, Ui.L("ਸਕਰੀਨ ਨੂੰ ਛੂਹੋ — ਰੌਸ਼ਨੀ ਵਾਪਸ ਆ ਜਾਵੇਗੀ"), android.widget.Toast.LENGTH_SHORT).show();
    }

    /** While dark, the first touch only brings the light back (it doesn't press anything). */
    @Override public boolean dispatchTouchEvent(android.view.MotionEvent e) {
        if (dark) {
            if (e.getAction() == android.view.MotionEvent.ACTION_UP) setDark(false);
            return true;
        }
        return super.dispatchTouchEvent(e);
    }

    /** Turning the phone resizes the player instead of restarting the video. */
    @Override public void onConfigurationChanged(android.content.res.Configuration c) {
        super.onConfigurationChanged(c);
        if (web != null) web.post(this::sizePlayer);
    }

    /** Starts the video once the heading has been said and the player is ready. */
    private void maybePlay() {
        if (started || !ttsDone || !playerReady || web == null) return;
        started = true;
        web.evaluateJavascript("play()", null);
    }

    private void openInYoutube() {
        try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/watch?v=" + id))); }
        catch (Exception ignored) { }
    }

    private final class Bridge {
        @JavascriptInterface public void ready() { main.post(() -> { playerReady = true; maybePlay(); }); }
        @JavascriptInterface public void error(int code) {
            main.post(() -> status.setText(Ui.L("ਇਹ ਵੀਡੀਓ ਐਪ ਵਿੱਚ ਨਹੀਂ ਚੱਲ ਸਕੀ। ਹੇਠਾਂ ਦਿੱਤੇ ਬਟਨ ਨਾਲ YouTube ਵਿੱਚ ਸੁਣੋ।")));
            Ui.log("PNVideo", "player error " + code);
        }
        @JavascriptInterface public void state(int s) {
            Ui.log("PNVideo", "player state " + s);
            main.post(() -> {
                // YouTube's states: 1 playing, 2 paused, 0 ended, 3 loading
                if (s == 1 && !debate) PtvVideo.markHeard(VideoActivity.this);
                playing = s == 1 || s == 3;
                long now = System.currentTimeMillis(); // time actually watched (playing), for the learning
                if (s == 1 && playSince == 0) playSince = now;
                else if (s != 1 && playSince > 0) { playedMs += now - playSince; playSince = 0; }
                Ui.icons(status, s == 1 ? Ui.L("🔊 ਚੱਲ ਰਹੀ ਹੈ") : s == 2 ? Ui.L("⏸ ਰੁਕੀ ਹੋਈ ਹੈ") : s == 0 ? Ui.L("ਵੀਡੀਓ ਖ਼ਤਮ ਹੋਈ।") : Ui.L("ਲੋਡ ਹੋ ਰਹੀ ਹੈ…"));
                pauseBtn.setVisibility(View.VISIBLE);
                Ui.icons(pauseBtn, playing ? Ui.L("⏸  ਰੋਕੋ") : Ui.L("▶  ਚਲਾਓ"));
                pauseBtn.setBackgroundResource(playing ? R.drawable.btn_listen : R.drawable.btn_outline);
                pauseBtn.setTextColor(playing ? getColor(R.color.on_accent) : getColor(R.color.text));
            });
        }
    }

    /** The screen turned off or the app left without the small window: YouTube may not play hidden, so it pauses
     *  (🌙 keeps the sound going with the screen dark instead). */
    /** Another debate chosen while one plays in the corner: open that one instead. */
    private long playedMs, playSince;

    /** How long this debate was watched goes into the learning (once, when it is left). */
    private void saveWatched() {
        if (!debate || id == null) return;
        if (playSince > 0) { playedMs += System.currentTimeMillis() - playSince; playSince = 0; }
        DebateTaste.watched(this, id, (int) (playedMs / 1000));
        playedMs = 0;
    }

    @Override protected void onNewIntent(Intent i) {
        saveWatched();
        super.onNewIntent(i);
        if (i.getStringExtra("yt") == null && getIntent().getStringExtra("yt") == null) return;
        setIntent(i);
        recreate();
    }

    @Override protected void onStop() {
        super.onStop();
        if (!pip && web != null && !isFinishing()) web.evaluateJavascript("pause()", null);
    }

    @Override protected void onDestroy() {
        saveWatched();
        if (web != null) { web.destroy(); web = null; }
        super.onDestroy();
    }
}
