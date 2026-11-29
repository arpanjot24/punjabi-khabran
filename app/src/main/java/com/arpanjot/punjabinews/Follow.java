package com.arpanjot.punjabinews;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.MotionEvent;

/**
 * Ui.L("ਨਾਲ-ਨਾਲ ਸਕ੍ਰੋਲ"): while the voice reads, the screen follows it. Touching the screen hands the scrolling back
 * to the reader at once; the screen starts following again 7 seconds after the finger is lifted, jumping
 * straight to the place being read. The whole thing can be switched off (⚙ settings, or the button on a story).
 */
final class Follow {
    static final long RESUME_MS = 7000;
    private static final String PREF = "follow";

    static boolean on(Context c) { return Ui.prefs(c).getBoolean(PREF, true); }
    static void set(Context c, boolean v) { Ui.prefs(c).edit().putBoolean(PREF, v).apply(); }

    private final Handler main = new Handler(Looper.getMainLooper());
    private final Runnable catchUp;
    private boolean touching;
    private long resumeAt;
    private final Runnable fire = new Runnable() {
        @Override public void run() { if (allowed()) catchUp.run(); }
    };

    /** catchUp: scrolls to the place being read; runs when the 7 seconds are over. */
    Follow(Runnable catchUp) { this.catchUp = catchUp; }

    /** Feed every touch of the screen to this (from the activity's dispatchTouchEvent). */
    void touch(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_MOVE:
                touching = true;
                main.removeCallbacks(fire);
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                touching = false;
                resumeAt = SystemClock.uptimeMillis() + RESUME_MS;
                main.removeCallbacks(fire);
                main.postDelayed(fire, RESUME_MS + 50);
                break;
            default:
                break;
        }
    }

    /** True when the screen may scroll by itself: no finger on it, and 7 seconds since the last touch. */
    boolean allowed() { return !touching && SystemClock.uptimeMillis() >= resumeAt; }

    void stop() { main.removeCallbacks(fire); }
}
