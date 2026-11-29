package com.arpanjot.punjabinews;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.media3.common.C;
import androidx.media3.common.AudioAttributes;
import androidx.media3.common.MediaItem;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.datasource.DefaultHttpDataSource;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import androidx.media3.ui.PlayerView;

/**
 * Plays one live channel full screen (turn the phone sideways for a bigger picture). ‹ ਪਿੱਛੇ or going home: the
 * picture goes on in a small window in the corner while you read the news. With the screen off, the sound goes on
 * (a notification has ⏹ ਬੰਦ ਕਰੋ).
 */
public class TvPlayerActivity extends Activity {
    private ExoPlayer player;
    private android.view.View top;
    private String name;
    private static TvPlayerActivity current;

    /** ⏹ in the notification. */
    static void stopAll() { if (current != null) current.finish(); }

    private boolean playingNow() { return player != null && player.getPlayWhenReady(); }

    private void showChrome(boolean on) { if (top != null) top.setVisibility(on ? android.view.View.VISIBLE : android.view.View.GONE); }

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

    @Override public void onBackPressed() { backToNews(); }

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
        showChrome(!in);
        // the small window's ✕: it closes without coming back to full screen
        if (!in) new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> { if (!resumed && !isFinishing()) closedFromPip(); }, 600);
    }


    @Override protected void attachBaseContext(android.content.Context b) { super.attachBaseContext(Ui.withLang(b)); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        String url = getIntent().getStringExtra("url");
        name = getIntent().getStringExtra("name");
        current = this;
        if (url == null) { finish(); return; }
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        float d = getResources().getDisplayMetrics().density;

        // the news reader's own voice (ਖ਼ਬਰਨਾਮਾ) and Akashvani step aside while TV plays
        Playback pb = Playback.get(this);
        pb.speaker.stop();
        if (pb.radio.isPlaying()) pb.radio.stop();

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
        PlayerView view = new PlayerView(this);
        view.setBackgroundColor(Color.BLACK);
        view.setShowBuffering(PlayerView.SHOW_BUFFERING_ALWAYS);
        root.addView(view, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout top = new LinearLayout(this);
        this.top = top;
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setBackgroundColor(0x99000000);
        top.setPadding((int) (10 * d), (int) (8 * d), (int) (16 * d), (int) (8 * d));
        TextView back = new TextView(this);
        back.setText(Ui.L("‹ ਪਿੱਛੇ"));
        back.setTextSize(18);
        back.setTextColor(getColor(R.color.text));
        Ui.face(back, Typeface.BOLD);
        back.setBackgroundResource(R.drawable.btn_outline);
        back.setPadding((int) (14 * d), (int) (7 * d), (int) (14 * d), (int) (7 * d));
        back.setOnClickListener(v -> backToNews());
        top.addView(back);
        TextView title = new TextView(this);
        title.setText(name == null ? "" : name);
        title.setTextSize(19);
        title.setTextColor(Color.WHITE);
        title.setMaxLines(2);
        Ui.face(title, Typeface.BOLD);
        title.setPadding((int) (14 * d), 0, 0, 0);
        top.addView(title);
        root.addView(top, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP));

        final TextView msg = new TextView(this);
        msg.setTextSize(20);
        msg.setTextColor(Color.WHITE);
        msg.setGravity(Gravity.CENTER);
        msg.setLineSpacing(0, 1.25f);
        msg.setPadding((int) (24 * d), 0, (int) (24 * d), 0);
        msg.setVisibility(android.view.View.GONE);
        Ui.face(msg, Typeface.BOLD);
        root.addView(msg, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        setContentView(root);

        DefaultHttpDataSource.Factory http = new DefaultHttpDataSource.Factory()
                .setUserAgent(TvChannels.UA).setAllowCrossProtocolRedirects(true)
                .setConnectTimeoutMs(10000).setReadTimeoutMs(15000);
        player = new ExoPlayer.Builder(this).setMediaSourceFactory(new DefaultMediaSourceFactory(http)).build();
        player.setAudioAttributes(new AudioAttributes.Builder().setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(), true);
        view.setPlayer(player);
        player.addListener(new Player.Listener() {
            @Override public void onPlayerError(PlaybackException e) {
                msg.setText(Ui.L("ਇਹ ਚੈਨਲ ਹੁਣ ਨਹੀਂ ਚੱਲ ਰਿਹਾ।\nਪਿੱਛੇ ਜਾ ਕੇ ਕੋਈ ਹੋਰ ਚੈਨਲ ਚੁਣੋ।"));
                msg.setVisibility(android.view.View.VISIBLE);
            }
            @Override public void onPlaybackStateChanged(int state) {
                if (state == Player.STATE_READY) msg.setVisibility(android.view.View.GONE);
            }
        });
        player.setMediaItem(MediaItem.fromUri(url));
        player.setPlayWhenReady(true);
        player.prepare();
    }

    /** Another channel chosen while this one plays (in the corner): switch to it. */
    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        String url = i.getStringExtra("url");
        if (url == null || player == null) return;
        name = i.getStringExtra("name");
        setIntent(i);
        player.setMediaItem(MediaItem.fromUri(url));
        player.setPlayWhenReady(true);
        player.prepare();
    }

    @Override protected void onStart() { super.onStart(); TvAudio.stop(this); }

    /** Screen off or the app left without the small window: the sound goes on (finishing: it stops). */
    @Override protected void onStop() {
        super.onStop();
        if (isFinishing() || player == null) return;
        if (playingNow()) TvAudio.start(this, name);
    }

    @Override protected void onDestroy() {
        if (current == this) current = null;
        TvAudio.stop(this);
        if (player != null) { player.release(); player = null; }
        super.onDestroy();
    }
}
