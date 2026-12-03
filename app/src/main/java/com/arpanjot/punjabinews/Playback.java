package com.arpanjot.punjabinews;

import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.os.Handler;
import android.os.Looper;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The app's one player, shared by every screen and by the notification: the ਖ਼ਬਰਨਾਮਾ voice (Speaker) and the
 * Akashvani player (Radio). It lives as long as the app does, so listening goes on when the screen is left or
 * the phone is locked (PlaybackService keeps the app alive and shows the controls). It also steps aside for
 * phone calls and other apps' sound: pauses when they start, and carries on after a call.
 */
final class Playback {
    private static Playback instance;

    static synchronized Playback get(Context c) {
        if (instance == null) instance = new Playback(c.getApplicationContext());
        return instance;
    }

    final Speaker speaker;
    final Radio radio;
    /** The bulletin now playing: each story's number in the list, and its headline (for the mini-player and notification). */
    Map<String, Integer> numbers = new HashMap<>();
    Map<String, String> titles = new HashMap<>();

    private final Context ctx;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final List<Runnable> listeners = new ArrayList<>();
    private final AudioManager audio;
    private final AudioFocusRequest focusRequest;
    private boolean hasFocus, pausedForOthers;
    private long pausedAt; // when another app's sound paused the bulletin

    private Playback(Context c) {
        ctx = c;
        audio = c.getSystemService(AudioManager.class);
        focusRequest = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
                .setOnAudioFocusChangeListener(this::focusChanged, main)
                .build();
        speaker = new Speaker(c, this::changed);
        radio = new Radio(c, this::changed);
    }

    void addListener(Runnable r) { if (!listeners.contains(r)) listeners.add(r); }
    void removeListener(Runnable r) { listeners.remove(r); }

    // ---------------------------------------------------------------- what is playing

    boolean bulletin() { return speaker.isSpeaking("bulletin"); }
    boolean air() { return radio.isPlaying(); }
    /** The bulletin or Akashvani is on (playing or paused). */
    boolean active() { return bulletin() || air(); }
    boolean paused() { return bulletin() ? speaker.isPaused() : radio.isPaused(); }

    /** Headline being read, or the Akashvani bulletin's date and time. */
    String title() {
        if (bulletin()) {
            String id = speaker.bulletinStory();
            String t = id == null ? null : titles.get(id);
            return t != null ? t : Ui.L("ਪੰਜਾਬੀ ਖ਼ਬਰਾਂ ਦਾ ਖ਼ਬਰਨਾਮਾ");
        }
        String l = radio.label();
        return l == null ? Ui.L("ਆਕਾਸ਼ਵਾਣੀ ਜਲੰਧਰ") : l;
    }

    /** Ui.L("ਖ਼ਬਰਨਾਮਾ · ਖ਼ਬਰ 5 / 28") or Ui.L("ਆਕਾਸ਼ਵਾਣੀ ਜਲੰਧਰ"). */
    String subtitle() {
        if (!bulletin()) return Ui.L("ਆਕਾਸ਼ਵਾਣੀ ਜਲੰਧਰ");
        String id = speaker.bulletinStory();
        Integer no = id == null ? null : numbers.get(id);
        return Ui.L("ਖ਼ਬਰਨਾਮਾ") + (no != null ? Ui.L("  ·  ਖ਼ਬਰ ") + no + " / " + numbers.size() : "");
    }

    // ---------------------------------------------------------------- controls (mini-player, notification, headphones)

    void pauseOrResume() {
        pausedForOthers = false;
        if (bulletin()) { if (speaker.isPaused()) speaker.resumeBulletin(); else speaker.pauseBulletin(); }
        else if (air()) radio.pauseOrResume();
    }

    void pause() { if (active() && !paused()) pauseOrResume(); }
    void resume() { if (active() && paused()) pauseOrResume(); }

    /** Next story — or 30 seconds ahead in the Akashvani bulletin. */
    void next() { if (bulletin()) speaker.nextStory(); else if (air()) radio.seekBy(30); }
    /** Previous story — or 10 seconds back in the Akashvani bulletin. */
    void previous() { if (bulletin()) speaker.previousStory(); else if (air()) radio.seekBy(-10); }

    void stop() {
        pausedForOthers = false;
        if (bulletin()) speaker.stop();
        if (air()) radio.stop();
    }

    // ---------------------------------------------------------------- changes

    /** Something started, stopped, paused or moved on: tell the screens, the service and the phone's sound system. */
    private void changed() {
        boolean active = active(), playing = active && !paused();
        if (playing && !hasFocus) {
            hasFocus = audio.requestAudioFocus(focusRequest) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
        } else if (!active && hasFocus) {
            audio.abandonAudioFocusRequest(focusRequest);
            hasFocus = false;
        }
        if (active && !PlaybackService.running) {
            try { ctx.startForegroundService(new Intent(ctx, PlaybackService.class)); } catch (Exception e) {
                Ui.log("PNPlay", "service not started: " + e); // not allowed from the background: sound still plays
            }
        }
        for (Runnable r : new ArrayList<>(listeners)) r.run();
    }

    /** A call or another app took the sound (pause), or gave it back (carry on, if it was only for a while). */
    private void focusChanged(int change) {
        if (change == AudioManager.AUDIOFOCUS_GAIN) {
            hasFocus = true;
            // carry on only after a short break (a notification sound, a call under 20 seconds); after a video
            // or music in another app it stays paused until the listener presses play
            if (pausedForOthers && System.currentTimeMillis() - pausedAt < 20_000L) resume();
            pausedForOthers = false;
        } else if (change == AudioManager.AUDIOFOCUS_LOSS) {
            hasFocus = false; // another app is playing now: stay paused until the listener presses play
            pausedForOthers = false;
            pause();
        } else { // a call, a navigation prompt, a notification sound: for a while only
            if (active() && !paused()) { pause(); pausedForOthers = true; pausedAt = System.currentTimeMillis(); }
        }
    }
}
