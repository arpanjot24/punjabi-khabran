package com.arpanjot.punjabinews;

import android.app.Activity;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * TV "now playing": the story being read out, in big letters with its picture. The remote: OK pauses or plays,
 * ◀ ▶ the previous or next story, ▼ stops. Back: to the TV home (the sound goes on).
 */
public class TvNowActivity extends Activity {
    private TextView what, head, sub, state;
    private ImageView pic;
    private String shownId = "";
    private final android.os.Handler main = new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable changed = this::update;
    private final Runnable tick = new Runnable() { @Override public void run() { update(); main.postDelayed(this, 1000); } };

    @Override protected void attachBaseContext(android.content.Context b) { super.attachBaseContext(Ui.withLang(b)); }

    @Override protected void onCreate(Bundle b) {
        Ui.applyLook(this);
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        float d = getResources().getDisplayMetrics().density;
        boolean wide = getResources().getConfiguration().screenWidthDp > getResources().getConfiguration().screenHeightDp;

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(getColor(R.color.bg));
        root.setPadding((int) (40 * d), (int) (28 * d), (int) (40 * d), (int) (24 * d));

        what = text(22, R.color.accent, true);
        root.addView(what);

        LinearLayout mid = new LinearLayout(this);
        mid.setOrientation(wide ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        mid.setGravity(Gravity.CENTER_VERTICAL);
        pic = new ImageView(this);
        pic.setScaleType(ImageView.ScaleType.CENTER_CROP);
        pic.setClipToOutline(true);
        pic.setBackgroundResource(R.drawable.card_bg);
        LinearLayout.LayoutParams pl = wide ? new LinearLayout.LayoutParams(0, (int) (300 * d), 0.42f)
                : new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, (int) (260 * d));
        pl.setMargins(0, (int) (16 * d), wide ? (int) (32 * d) : 0, (int) (16 * d));
        mid.addView(pic, pl);
        LinearLayout words = new LinearLayout(this);
        words.setOrientation(LinearLayout.VERTICAL);
        head = text(34, R.color.text, true);
        head.setLineSpacing(0, 1.2f);
        words.addView(head);
        sub = text(18, R.color.meta, false);
        sub.setPadding(0, (int) (12 * d), 0, 0);
        words.addView(sub);
        mid.addView(words, wide ? new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.58f)
                : new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(mid, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        state = text(26, R.color.text, true);
        state.setGravity(Gravity.CENTER);
        root.addView(state);
        TextView keys = text(17, R.color.meta, false);
        keys.setGravity(Gravity.CENTER);
        keys.setText(Ui.L("OK: ਰੋਕੋ / ਚਲਾਓ    ·    ◀ ▶: ਪਿਛਲੀ / ਅਗਲੀ ਖ਼ਬਰ    ·    ▼: ਬੰਦ ਕਰੋ    ·    ਪਿੱਛੇ: ਘਰ"));
        keys.setPadding(0, (int) (10 * d), 0, 0);
        root.addView(keys);
        // touch screens (a tablet): a tap pauses or plays
        root.setOnClickListener(v -> Playback.get(this).pauseOrResume());
        setContentView(root);
    }

    private TextView text(float size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setTextSize(size);
        t.setTextColor(getColor(color));
        if (bold) Ui.face(t, Typeface.BOLD);
        return t;
    }

    @Override protected void onResume() {
        super.onResume();
        Playback.get(this).addListener(changed);
        main.post(tick);
    }

    @Override protected void onPause() {
        Playback.get(this).removeListener(changed);
        main.removeCallbacks(tick);
        super.onPause();
    }

    private void update() {
        if (isFinishing()) return;
        Playback pb = Playback.get(this);
        if (!pb.active()) {
            what.setText("");
            head.setText(Ui.L("ਖ਼ਬਰਨਾਮਾ ਪੂਰਾ ਹੋ ਗਿਆ"));
            sub.setText(Ui.L("ਪਿੱਛੇ ਦਬਾ ਕੇ ਕੁਝ ਹੋਰ ਚੁਣੋ"));
            state.setText("");
            pic.setVisibility(View.GONE);
            return;
        }
        state.setText(pb.paused() ? Ui.L("⏸  ਰੁਕਿਆ ਹੋਇਆ") : Ui.L("🔊  ਚੱਲ ਰਿਹਾ ਹੈ"));
        if (pb.air()) {
            Ui.icons(what, Ui.L("📻 ਆਕਾਸ਼ਵਾਣੀ"));
            head.setText(Ui.L("ਆਕਾਸ਼ਵਾਣੀ ਦਾ ਪੰਜਾਬੀ ਖ਼ਬਰਨਾਮਾ"));
            sub.setText(Ui.L("◀ ▶: 10 ਸਕਿੰਟ ਪਿੱਛੇ / 30 ਸਕਿੰਟ ਅੱਗੇ"));
            pic.setVisibility(View.GONE);
            return;
        }
        String id = pb.speaker.bulletinStory();
        Integer no = id == null ? null : pb.numbers.get(id);
        Ui.icons(what, Ui.L("🎧 ਖ਼ਬਰਨਾਮਾ") + (no != null ? "  ·  " + Ui.L("ਖ਼ਬਰ ") + no + " / " + pb.numbers.size() : ""));
        if (id == null) { // the greeting or the ending
            if (!shownId.isEmpty()) { shownId = ""; pic.setVisibility(View.GONE); }
            head.setText(Ui.L("ਖ਼ਬਰਨਾਮਾ"));
            sub.setText("");
            return;
        }
        if (id.equals(shownId)) return;
        shownId = id;
        NewsItem n = null;
        for (NewsItem it : NewsRepository.get(this).cached()) if (it.id.equals(id)) { n = it; break; }
        String t = n != null ? EnglishNews.title(n) : pb.titles.get(id);
        head.setText(t == null ? "" : t);
        sub.setText(n == null ? "" : Ui.L(n.source) + "  ·  " + Ui.ago(n.time));
        if (n != null && n.image != null) {
            pic.setVisibility(View.VISIBLE);
            pic.setImageDrawable(null);
            ImageLoader.get(this).load(pic, n.image, () -> pic.setVisibility(View.GONE));
        } else pic.setVisibility(View.GONE);
    }

    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        if (e.getAction() != KeyEvent.ACTION_DOWN) return super.dispatchKeyEvent(e);
        Playback pb = Playback.get(this);
        switch (e.getKeyCode()) {
            case KeyEvent.KEYCODE_DPAD_CENTER: case KeyEvent.KEYCODE_ENTER: case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE:
                pb.pauseOrResume(); update(); return true;
            case KeyEvent.KEYCODE_DPAD_RIGHT: case KeyEvent.KEYCODE_MEDIA_NEXT: case KeyEvent.KEYCODE_MEDIA_FAST_FORWARD:
                pb.next(); return true;
            case KeyEvent.KEYCODE_DPAD_LEFT: case KeyEvent.KEYCODE_MEDIA_PREVIOUS: case KeyEvent.KEYCODE_MEDIA_REWIND:
                pb.previous(); return true;
            case KeyEvent.KEYCODE_DPAD_DOWN: case KeyEvent.KEYCODE_MEDIA_STOP:
                pb.stop(); finish(); return true;
        }
        return super.dispatchKeyEvent(e);
    }
}
