package com.arpanjot.punjabinews;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.speech.tts.UtteranceProgressListener;
import android.view.View;
import android.view.WindowManager;
import android.widget.ImageView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Full story in big text, with read-aloud (and its speed) when the phone has a Punjabi voice. */
public class ArticleActivity extends Activity {
    private static final Locale PUNJABI = (Ui.en ? new Locale("en", "IN") : new Locale("pa", "IN"));
    private static final float[] RATES = {0.6f, 0.75f, 0.9f, 1.0f, 1.15f, 1.3f, 1.5f, 1.75f};
    private static final int DEFAULT_RATE = 2;

    private final Handler main = new Handler(Looper.getMainLooper());
    private NewsItem item;
    private List<String> paras = new ArrayList<>();
    private TextView headline, meta, body, status, listen, speed;
    private View audio;
    private Tts tts;
    private boolean ttsReady, speaking;
    private final List<String> chunks = new ArrayList<>();
    private volatile int currentChunk, currentOffset; // where the voice is now
    private volatile int generation, startChunk, startOffset; // the current reading, and where it began

    // ਨਾਲ-ਨਾਲ ਸਕ੍ਰੋਲ: where each spoken chunk sits on the screen (-1: nowhere), the yellow mark, and the touch rule
    private final List<Integer> chStart = new ArrayList<>(), chEnd = new ArrayList<>();
    private final List<Boolean> chTitle = new ArrayList<>();
    private final android.text.style.BackgroundColorSpan markBody = new android.text.style.BackgroundColorSpan(0xFFFFE08A);
    private final android.text.style.BackgroundColorSpan markHead = new android.text.style.BackgroundColorSpan(0xFFFFE08A);
    private android.widget.ScrollView scroll;
    private TextView followBtn;
    private Follow follow;

    @Override protected void attachBaseContext(android.content.Context b) { super.attachBaseContext(Ui.withLang(b)); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.orient(this);
        item = MainActivity.opened;
        if (item == null) { finish(); return; }
        Likes.opened(this, item);
        setContentView(R.layout.activity_article);
        headline = findViewById(R.id.headline);
        meta = findViewById(R.id.meta);
        body = findViewById(R.id.body);
        status = findViewById(R.id.status);
        listen = findViewById(R.id.listen);
        speed = findViewById(R.id.speed);
        audio = findViewById(R.id.audio);
        scroll = findViewById(R.id.scroll);
        Ui.readingWidth(scroll, 760);
        followBtn = findViewById(R.id.followBtn);
        follow = new Follow(this::catchUp);
        showFollow();
        followBtn.setOnClickListener(v -> {
            Follow.set(this, !Follow.on(this));
            showFollow();
            if (Follow.on(this) && speaking) catchUp();
        });
        ImageView img = findViewById(R.id.image);

        headline.setText(EnglishNews.title(item));
        String m = item.source + "  ·  " + Ui.ago(item.time);
        if (item.english) m += "\n" + getString(R.string.translated);
        meta.setText(m);
        body.setText(item.summary);
        if (item.image == null) img.setVisibility(View.GONE);
        else ImageLoader.get(this).load(img, item.image, () -> img.setVisibility(View.GONE));
        applySize();
        showSpeed();

        findViewById(R.id.back).setOnClickListener(v -> finish());
        Ui.icons(listen, getString(R.string.listen));
        findViewById(R.id.smaller).setOnClickListener(v -> { if (Ui.stepScale(this, -1)) applySize(); });
        findViewById(R.id.bigger).setOnClickListener(v -> { if (Ui.stepScale(this, 1)) applySize(); });
        findViewById(R.id.open).setOnClickListener(v -> {
            try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(item.link))); } catch (Exception ignored) { }
        });
        listen.setOnClickListener(v -> { if (speaking) stopSpeaking(); else speak(); });
        findViewById(R.id.slower).setOnClickListener(v -> changeRate(-1));
        findViewById(R.id.faster).setOnClickListener(v -> changeRate(1));
        TextView voice = findViewById(R.id.voice);
        Ui.icons(voice, Ui.L("ਆਵਾਜ਼ ") + (VoicePicker.choice(this) + 1) + Ui.L(" · ਬਦਲੋ"));
        voice.setOnClickListener(v -> {
            int no = VoicePicker.next(this);
            Ui.icons(voice, Ui.L("ਆਵਾਜ਼ ") + no + Ui.L(" · ਬਦਲੋ"));
            if (tts == null) return;
            tts.prepare(getApplicationContext());
            tts.setRate(RATES[rateIndex()]);
            if (speaking) { // carry on from the word being spoken, in the new voice
                int c = currentChunk, at = currentOffset;
                tts.stop();
                speakFrom(c, at);
            } else {
                speakSample();
            }
        });

        if (BuildConfig.SAFE) setUpSummaryOnly();

        new Thread(() -> {
            NewsRepository repo = NewsRepository.get(this);
            List<String> full = Ui.en ? EnglishNews.body(this, item) : repo.body(item); // English mode: in English
            // public version: only the key points are shown (and read aloud); the full story is on the paper's website
            List<String> kp = BuildConfig.SAFE ? repo.keyPoints(item) : null;
            final List<String> p = BuildConfig.SAFE ? (kp != null ? kp : new ArrayList<>()) : full;
            main.post(() -> {
                if (isFinishing()) return;
                if (BuildConfig.SAFE) {
                    if (!p.isEmpty()) {
                        paras = p;
                        StringBuilder sb = new StringBuilder();
                        for (String s : p) sb.append(sb.length() > 0 ? "\n\n" : "").append("●  ").append(s);
                        body.setText(sb);
                    }
                    return;
                }
                if (!p.isEmpty()) {
                    paras = p;
                    body.setText(String.join("\n\n", p));
                    status.setVisibility(View.GONE);
                    bodyReady = true;
                    carryOn();
                } else {
                    if (item.summary != null) body.setText(item.summary);
                    status.setText(item.summary == null || item.summary.isEmpty()
                            ? Ui.L("ਪੂਰੀ ਖ਼ਬਰ ਨਹੀਂ ਮਿਲੀ। ਹੇਠਾਂ ਵਾਲਾ ਬਟਨ ਦਬਾਓ।")
                            : Ui.L("ਇਹ ਖ਼ਬਰ ਦਾ ਛੋਟਾ ਰੂਪ ਹੈ। ਪੂਰੀ ਖ਼ਬਰ ਲਈ ਹੇਠਾਂ ਵਾਲਾ ਬਟਨ ਦਬਾਓ।"));
                }
            });
        }).start();

        initTts();
        setUpAi();
    }

    // ---------------------------------------------------------------- summary on demand, likes

    /** Ui.L("ਸਾਰ") (the story's key sentences, shown at the top of the text) and 👍 / 👎. */
    private void setUpAi() {
        findViewById(R.id.aiBox).setVisibility(View.VISIBLE);
        float ts = 17 * Math.min(Ui.scale(this), 1.15f);
        TextView plain = findViewById(R.id.plainButton);
        plain.setText(Ui.L("ਸਾਰ ਦਿਖਾਓ"));
        plain.setTextSize(ts);
        plain.setOnClickListener(v -> makePlain());
        setUpLikes(ts);
    }

    private void makePlain() {
        TextView plain = findViewById(R.id.plainButton);
        plain.setEnabled(false);
        new Thread(() -> {
            NewsRepository repo = NewsRepository.get(this);
            repo.body(item); // makes sure the text is saved
            List<String> pts = Ui.en ? EnglishNews.lines(repo.keyPoints(item)) : repo.keyPoints(item);
            main.post(() -> {
                if (isFinishing()) return;
                plain.setEnabled(true);
                if (pts != null) { showSummary(Ui.L("ਸਾਰ"), pts); scrollToSummary(); }
                else android.widget.Toast.makeText(this, Ui.L("ਇਸ ਖ਼ਬਰ ਵਿੱਚ ਸਾਰ ਲਈ ਕਾਫ਼ੀ ਲਿਖਤ ਨਹੀਂ।"), android.widget.Toast.LENGTH_LONG).show();
            });
        }).start();
    }

    private void setUpLikes(float ts) {
        TextView like = findViewById(R.id.like), dislike = findViewById(R.id.dislike);
        like.setTextSize(ts);
        dislike.setTextSize(ts);
        Runnable show = () -> {
            int v = Likes.vote(this, item.id);
            Ui.icons(like, v > 0 ? Ui.L("👍 ਪਸੰਦ ਹੈ") : Ui.L("👍 ਪਸੰਦ"));
            Ui.icons(dislike, v < 0 ? Ui.L("👎 ਨਾਪਸੰਦ ਹੈ") : Ui.L("👎 ਨਾਪਸੰਦ"));
            like.setTextColor(getColor(v > 0 ? R.color.accent : R.color.text));
            dislike.setTextColor(getColor(v < 0 ? R.color.accent : R.color.text));
        };
        show.run();
        like.setOnClickListener(v -> { int now = Likes.toggle(this, item, 1); show.run(); likedToast(now); });
        dislike.setOnClickListener(v -> { int now = Likes.toggle(this, item, -1); show.run(); likedToast(now); });
    }

    private void likedToast(int now) { Ui.likedToast(this, now); }

    private void showSummary(String label, List<String> pts) {
        TextView r = findViewById(R.id.aiResult);
        android.text.SpannableStringBuilder sb = new android.text.SpannableStringBuilder(label);
        sb.setSpan(new android.text.style.StyleSpan(android.graphics.Typeface.BOLD), 0, sb.length(), 0);
        sb.setSpan(new android.text.style.ForegroundColorSpan(getColor(R.color.accent)), 0, sb.length(), 0);
        for (String p : pts) sb.append("\n●  ").append(p);
        r.setText(sb);
        r.setTextSize(19 * Ui.scale(this));
        r.setVisibility(View.VISIBLE);
    }

    /** Brings the new summary into view: it starts the story, the full text follows below it. */
    private void scrollToSummary() {
        View r = findViewById(R.id.aiResult), box = findViewById(R.id.aiBox);
        r.post(() -> ((android.widget.ScrollView) findViewById(R.id.scroll)).smoothScrollTo(0, Math.max(0, box.getTop() + r.getTop() - 24)));
    }

    /** Public version: say it is a summary, credit the paper, and make "read the full story on their website" the main button. */
    private void setUpSummaryOnly() {
        String paper = item.source.contains(" · ") ? item.source.substring(0, item.source.indexOf(" · ")) : item.source;
        status.setText(Ui.L("ਇਹ ਖ਼ਬਰ ਦਾ ਛੋਟਾ ਸਾਰ ਹੈ। ਪੂਰੀ ਖ਼ਬਰ ") + paper + Ui.L(" ਦੀ ਵੈੱਬਸਾਈਟ ਤੇ ਪੜ੍ਹੋ।")
                + (item.english ? Ui.L("\n(ਸਾਰ ਅੰਗਰੇਜ਼ੀ ਤੋਂ ਅਨੁਵਾਦ ਕੀਤਾ ਗਿਆ ਹੈ)") : ""));
        status.setVisibility(View.VISIBLE);
        TextView open = findViewById(R.id.open);
        open.setText(Ui.L("ਪੂਰੀ ਖ਼ਬਰ ਪੜ੍ਹੋ — ") + paper + "  ›");
        open.setBackgroundResource(R.drawable.btn_listen);
        open.setTextColor(0xFFFFFFFF);
        Ui.face(open, android.graphics.Typeface.BOLD);
        android.view.ViewGroup.LayoutParams lp = open.getLayoutParams();
        lp.height = (int) (60 * getResources().getDisplayMetrics().density);
        open.setLayoutParams(lp);
    }

    private void applySize() {
        float s = Ui.scale(this);
        headline.setTextSize(26 * s);
        meta.setTextSize(16 * s);
        body.setTextSize(21 * s);
    }

    // ---------------------------------------------------------------- read aloud

    private int rateIndex() {
        int i = Ui.prefs(this).getInt("rate", DEFAULT_RATE);
        return Math.max(0, Math.min(RATES.length - 1, i));
    }

    private void showSpeed() {
        float r = RATES[rateIndex()];
        String num = String.format(Locale.ROOT, "%.2f", r).replaceAll("0+$", "").replaceAll("\\.$", "");
        speed.setText(Ui.L("ਰਫ਼ਤਾਰ\n") + num + "x");
    }

    /** Slower / faster; takes effect at once, even in the middle of a story. */
    private void changeRate(int delta) {
        int i = rateIndex(), j = Math.max(0, Math.min(RATES.length - 1, i + delta));
        if (i == j) return;
        Ui.prefs(this).edit().putInt("rate", j).apply();
        showSpeed();
        if (tts == null) return;
        tts.setRate(RATES[j]);
        if (speaking) {
            // carry on from the word being spoken, at the new speed
            int c = currentChunk, at = currentOffset;
            tts.stop();
            speakFrom(c, at);
        }
    }

    private void initTts() {
        final Tts[] made = new Tts[1];
        made[0] = Tts.create(this, ok -> main.post(() -> {
            if (made[0] != tts || !ok || isFinishing()) return; // keep the listen buttons hidden
            tts.setRate(RATES[rateIndex()]);
            tts.setListener(new UtteranceProgressListener() {
                @Override public void onStart(String id) {
                    int c = chunkOf(id);
                    if (c >= 0) { currentChunk = c; currentOffset = c == startChunk ? startOffset : 0; main.post(() -> markChunk(c)); }
                }
                // Google's voice tells us which word it is saying (Android 8+)
                @Override public void onRangeStart(String id, int start, int end, int frame) {
                    int c = chunkOf(id);
                    if (c >= 0) { currentChunk = c; currentOffset = (c == startChunk ? startOffset : 0) + start; }
                }
                @Override public void onDone(String id) {
                    if (chunkOf(id) == chunks.size() - 1) main.post(() -> setSpeaking(false));
                }
                @Override public void onError(String id) { if (chunkOf(id) >= 0) main.post(() -> setSpeaking(false)); }
            });
            ttsReady = true;
            main.post(this::carryOn);
            audio.setVisibility(View.VISIBLE);
            findViewById(R.id.voice).setVisibility(View.VISIBLE);
            if (BuildConfig.DEBUG && MainActivity.autoplayArticle) { // testing from a computer: "--ei article N"
                MainActivity.autoplayArticle = false;
                main.postDelayed(this::speak, 3000);
            }
        }));
        tts = made[0];
    }

    /** Chunk number of an utterance from the current reading ("g3_12" → 12); -1 for an older, stopped one. */
    private int chunkOf(String id) {
        String prefix = "g" + generation + "_";
        if (id == null || !id.startsWith(prefix)) return -1;
        try { return Integer.parseInt(id.substring(prefix.length())); } catch (Exception e) { return -1; }
    }

    /** A short line in the newly chosen voice, so she can hear what it sounds like. */
    private void speakSample() {
        if (!ttsReady) return;
        generation++;
        tts.speak(Ui.L("ਸਤ ਸ੍ਰੀ ਅਕਾਲ ਜੀ। ਇਹ ਆਵਾਜ਼ ") + (VoicePicker.choice(this) + 1) + Ui.L(" ਹੈ।"), Tts.FLUSH, "sample");
    }

    private boolean bodyReady;

    /** The card was being read when opened: carry on reading from the same sentence (once text and voice are ready). */
    private void carryOn() {
        String at = MainActivity.resumeAt;
        if (at == null || !ttsReady || !bodyReady || isFinishing()) return;
        MainActivity.resumeAt = null;
        speak(at);
    }

    private void speak() { speak(null); }

    /** Reads the story; with {@code from}, starting at the sentence most like it (the headline if none is). */
    private void speak(String from) {
        if (!ttsReady) return;
        chunks.clear();
        List<String> parts = new ArrayList<>();
        parts.add(Ui.en ? EnglishNews.title(item) : Speech.spokenTitle(item.title));
        if (paras.isEmpty()) parts.add(item.summary); else parts.addAll(paras);
        int max = tts.maxInput();
        chStart.clear(); chEnd.clear(); chTitle.clear();
        String shown = body.getText().toString();
        int searchFrom = 0;
        for (int pi = 0; pi < parts.size(); pi++) {
            String c = parts.get(pi);
            if (c == null || c.isEmpty()) continue;
            // where this part is on the screen (part 0 is the headline)
            int at = -1;
            if (pi > 0) { at = shown.indexOf(c, searchFrom); if (at >= 0) searchFrom = at + c.length(); }
            if (!Ui.en) c = Speech.forSpeech(c); // English abbreviations and symbols said the Punjabi way
            // one sentence per chunk: natural pauses, and little to repeat if the engine can't report words
            String ends = Ui.en ? "(?<=[।?!.])\\s+" : "(?<=[।?!])\\s+";
            String[] spoken = c.split(ends);
            String[] seen = at >= 0 ? parts.get(pi).split(ends) : null;
            boolean exact = seen != null && seen.length == spoken.length; // same sentences on screen as spoken
            int cum = 0, dcum = 0;
            for (int k = 0; k < spoken.length; k++) {
                String s = spoken[k];
                int a = -1, b = -1;
                if (pi > 0 && at >= 0) {
                    String whole = parts.get(pi);
                    if (exact) {
                        int p = whole.indexOf(seen[k], dcum);
                        if (p < 0) p = dcum;
                        a = at + p; b = a + seen[k].length(); dcum = p + seen[k].length();
                    } else { // the voice's text is not the screen's text: place the sentence by its share of the length
                        double total = Math.max(1, c.length());
                        a = at + wordStart(whole, (int) Math.round(cum / total * whole.length()));
                        b = at + wordEnd(whole, (int) Math.round((cum + s.length()) / total * whole.length()));
                    }
                }
                cum += s.length() + 1;
                for (int i = 0; i < s.length(); i += max) {
                    chunks.add(s.substring(i, Math.min(s.length(), i + max)));
                    chStart.add(a); chEnd.add(b); chTitle.add(pi == 0);
                }
            }
        }
        speakFrom(from == null ? 0 : closest(from), 0);
    }

    /** The chunk most like the given sentence (shared words); the first after the headline if none is close. */
    private int closest(String sentence) {
        java.util.Set<String> want = new java.util.HashSet<>(java.util.Arrays.asList(sentence.split("[\\s,।.?!'\"]+")));
        int best = -1;
        double bestScore = 0;
        for (int i = 1; i < chunks.size(); i++) {
            String[] w = chunks.get(i).split("[\\s,।.?!'\"]+");
            int same = 0;
            for (String x : w) if (x.length() > 1 && want.contains(x)) same++;
            double score = same / (double) Math.max(1, Math.min(w.length, want.size()));
            if (score > bestScore) { bestScore = score; best = i; }
        }
        return bestScore >= 0.4 ? best : Math.min(1, chunks.size() - 1);
    }

    private void speakFrom(int from, int offset) {
        Playback.get(this).pause(); // not over the ਖ਼ਬਰਨਾਮਾ or Akashvani
        if (chunks.isEmpty() || from >= chunks.size()) return;
        generation++;
        String first = chunks.get(from);
        offset = Math.max(0, Math.min(offset, first.length()));
        while (offset > 0 && !Character.isWhitespace(first.charAt(offset - 1))) offset--; // start of the word
        startChunk = from;
        startOffset = offset;
        currentChunk = from;
        currentOffset = offset;
        for (int k = from; k < chunks.size(); k++) {
            String text = k == from ? first.substring(offset) : chunks.get(k);
            tts.speak(text, k == from ? Tts.FLUSH : Tts.ADD, "g" + generation + "_" + k);
        }
        setSpeaking(true);
    }

    private void stopSpeaking() {
        if (tts != null) tts.stop();
        setSpeaking(false);
    }

    // ---------------------------------------------------------------- ਨਾਲ-ਨਾਲ ਸਕ੍ਰੋਲ: yellow mark + the screen follows the voice

    private void showFollow() {
        followBtn.setText(Follow.on(this) ? Ui.L("✓  ਨਾਲ-ਨਾਲ ਸਕ੍ਰੋਲ: ਚਾਲੂ") : Ui.L("ਨਾਲ-ਨਾਲ ਸਕ੍ਰੋਲ: ਬੰਦ"));
        followBtn.setBackgroundResource(Follow.on(this) ? R.drawable.card_bg_read : R.drawable.btn_outline);
    }

    /** A touch hands the scrolling to the reader; see Follow. */
    @Override public boolean dispatchTouchEvent(android.view.MotionEvent e) {
        if (follow != null) follow.touch(e);
        return super.dispatchTouchEvent(e);
    }

    private static int wordStart(String s, int i) {
        i = Math.max(0, Math.min(i, s.length()));
        while (i > 0 && !Character.isWhitespace(s.charAt(i - 1))) i--;
        return i;
    }

    private static int wordEnd(String s, int i) {
        i = Math.max(0, Math.min(i, s.length()));
        while (i < s.length() && !Character.isWhitespace(s.charAt(i))) i++;
        return i;
    }

    private android.text.Spannable spannable(TextView t) {
        CharSequence cs = t.getText();
        if (!(cs instanceof android.text.Spannable)) {
            t.setText(cs, TextView.BufferType.SPANNABLE);
            cs = t.getText();
        }
        return (android.text.Spannable) cs;
    }

    private void clearMark() {
        spannable(body).removeSpan(markBody);
        spannable(headline).removeSpan(markHead);
    }

    /** The voice has started on chunk c: mark its sentence, and bring it into view. */
    private void markChunk(int c) {
        if (!speaking || c < 0 || c >= chStart.size()) return;
        clearMark();
        if (chTitle.get(c)) {
            android.text.Spannable sp = spannable(headline);
            sp.setSpan(markHead, 0, sp.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        } else if (chStart.get(c) >= 0 && chEnd.get(c) > chStart.get(c)) {
            android.text.Spannable sp = spannable(body);
            int a = Math.min(chStart.get(c), sp.length()), b = Math.min(chEnd.get(c), sp.length());
            if (b > a) sp.setSpan(markBody, a, b, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        followTo(c);
    }

    /** Scrolls so the sentence being read sits in the upper part of the screen (only when it is about to leave it). */
    private void followTo(int c) {
        if (!Follow.on(this) || !follow.allowed() || c < 0 || c >= chStart.size()) return;
        int top, bottom;
        if (chTitle.get(c)) { top = headline.getTop(); bottom = headline.getBottom(); }
        else {
            android.text.Layout l = body.getLayout();
            int a = chStart.get(c), b = chEnd.get(c);
            if (l == null || a < 0 || b <= a) return;
            top = body.getTop() + l.getLineTop(l.getLineForOffset(Math.min(a, body.length())));
            bottom = body.getTop() + l.getLineBottom(l.getLineForOffset(Math.min(Math.max(a, b - 1), body.length())));
        }
        int h = scroll.getHeight(), sy = scroll.getScrollY();
        if (top < sy + h * 0.10 || bottom > sy + h * 0.72) scroll.smoothScrollTo(0, Math.max(0, (int) (top - h * 0.22)));
    }

    /** 7 seconds after the last touch (or when the switch is turned on): jump to where the voice is now. */
    private void catchUp() { if (speaking) followTo(currentChunk); }

    private void setSpeaking(boolean on) {
        speaking = on;
        if (!on) { clearMark(); if (follow != null) follow.stop(); }
        Ui.icons(listen, getString(on ? R.string.stop : R.string.listen));
        // keep the screen on while listening
        if (on) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }

    @Override protected void onDestroy() {
        if (tts != null) { tts.shutdown(); tts = null; }
        super.onDestroy();
    }
}
