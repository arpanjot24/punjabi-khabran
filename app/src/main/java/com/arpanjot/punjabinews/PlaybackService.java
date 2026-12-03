package com.arpanjot.punjabinews;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.graphics.drawable.Icon;
import android.media.MediaMetadata;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.os.Build;
import android.os.IBinder;
import android.os.PowerManager;

/**
 * Keeps the ਖ਼ਬਰਨਾਮਾ or Akashvani playing when the app is not on screen, and shows what is playing in the
 * notification area and on the lock screen with ⏮ ⏸ ⏭ ✕. Headphone buttons work through the same controls.
 * Runs only while something is playing or paused.
 */
public class PlaybackService extends Service {
    /** True while the service exists (Playback starts it when needed). */
    static volatile boolean running;

    private static final String CHANNEL = "playback";
    private static final String TOGGLE = "toggle", NEXT = "next", PREV = "prev", STOP = "stop";

    private Playback pb;
    private MediaSession session;
    private PowerManager.WakeLock wake;
    private String shown; // what the notification says now, so it is rebuilt only when that changes
    private final Runnable onChange = this::update;

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public void onCreate() {
        super.onCreate();
        running = true;
        pb = Playback.get(this);
        NotificationChannel ch = new NotificationChannel(CHANNEL, Ui.L("ਖ਼ਬਰਨਾਮਾ ਅਤੇ ਰੇਡੀਓ"), NotificationManager.IMPORTANCE_LOW);
        ch.setDescription(Ui.L("ਜੋ ਸੁਣ ਰਹੇ ਹੋ, ਉਸ ਦੇ ਬਟਨ"));
        ch.setShowBadge(false);
        getSystemService(NotificationManager.class).createNotificationChannel(ch);

        session = new MediaSession(this, "PunjabiNews");
        session.setCallback(new MediaSession.Callback() {
            @Override public void onPlay() { pb.resume(); }
            @Override public void onPause() { pb.pause(); }
            @Override public void onSkipToNext() { pb.next(); }
            @Override public void onSkipToPrevious() { pb.previous(); }
            @Override public void onStop() { pb.stop(); }
        });
        session.setSessionActivity(openApp());
        session.setActive(true);
        // the voice is made piece by piece: keep the phone's processor awake between pieces while the screen is off
        wake = getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "PunjabiNews:playback");
        wake.setReferenceCounted(false);
        pb.addListener(onChange);
    }

    @Override public int onStartCommand(Intent i, int flags, int startId) {
        // a started foreground service must show its notification straight away
        show(build());
        String a = i == null ? null : i.getAction();
        if (TOGGLE.equals(a)) pb.pauseOrResume();
        else if (NEXT.equals(a)) pb.next();
        else if (PREV.equals(a)) pb.previous();
        else if (STOP.equals(a)) pb.stop();
        update();
        return START_NOT_STICKY;
    }

    /** The app swiped away from the recent apps: the ਖ਼ਬਰਨਾਮਾ and Akashvani stop too (nothing plays on its own). */
    @Override public void onTaskRemoved(Intent root) {
        Playback.get(this).stop();
        stopSelf();
        super.onTaskRemoved(root);
    }

    @Override public void onDestroy() {
        running = false;
        pb.removeListener(onChange);
        session.setActive(false);
        session.release();
        if (wake.isHeld()) wake.release();
        super.onDestroy();
    }

    private void show(Notification n) {
        if (Build.VERSION.SDK_INT >= 29) startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
        else startForeground(1, n);
    }

    /** Playback changed: refresh the notification and lock-screen controls, or finish when nothing is on. */
    private void update() {
        if (!pb.active()) {
            if (wake.isHeld()) wake.release();
            running = false; // (so a bulletin started right now gets a fresh service)
            stopForeground(STOP_FOREGROUND_REMOVE);
            stopSelf();
            return;
        }
        boolean paused = pb.paused();
        if (paused) { if (wake.isHeld()) wake.release(); } else wake.acquire(30 * 60_000L);
        String now = pb.title() + "|" + pb.subtitle() + "|" + paused;
        if (now.equals(shown)) return; // (the radio reports every second; nothing to redraw)
        shown = now;
        session.setMetadata(new MediaMetadata.Builder()
                .putString(MediaMetadata.METADATA_KEY_TITLE, pb.title())
                .putString(MediaMetadata.METADATA_KEY_ARTIST, pb.subtitle())
                .putString(MediaMetadata.METADATA_KEY_ALBUM, getString(R.string.app_name)).build());
        session.setPlaybackState(new PlaybackState.Builder()
                .setActions(PlaybackState.ACTION_PLAY | PlaybackState.ACTION_PAUSE | PlaybackState.ACTION_PLAY_PAUSE
                        | PlaybackState.ACTION_SKIP_TO_NEXT | PlaybackState.ACTION_SKIP_TO_PREVIOUS | PlaybackState.ACTION_STOP)
                .setState(paused ? PlaybackState.STATE_PAUSED : PlaybackState.STATE_PLAYING,
                        PlaybackState.PLAYBACK_POSITION_UNKNOWN, paused ? 0f : 1f).build());
        show(build());
    }

    private Notification build() {
        boolean bulletin = pb.bulletin(), paused = pb.active() && pb.paused();
        Notification.Builder b = new Notification.Builder(this, CHANNEL)
                .setSmallIcon(R.drawable.ic_volume)
                .setContentTitle(pb.active() ? pb.title() : getString(R.string.app_name))
                .setContentText(pb.active() ? pb.subtitle() : "")
                .setContentIntent(openApp())
                .setDeleteIntent(action(STOP, 4))
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setOngoing(!paused)
                .setShowWhen(false)
                .setColor(getColor(R.color.accent))
                .addAction(act(bulletin || !pb.active() ? R.drawable.ic_prev : R.drawable.ic_rewind, Ui.L("ਪਿੱਛੇ"), PREV, 1))
                .addAction(act(paused ? R.drawable.ic_play : R.drawable.ic_pause, paused ? Ui.L("ਚਲਾਓ") : Ui.L("ਰੋਕੋ"), TOGGLE, 2))
                .addAction(act(bulletin || !pb.active() ? R.drawable.ic_next : R.drawable.ic_forward, Ui.L("ਅੱਗੇ"), NEXT, 3))
                .addAction(act(R.drawable.ic_close, Ui.L("ਬੰਦ ਕਰੋ"), STOP, 4))
                .setStyle(new Notification.MediaStyle().setMediaSession(session.getSessionToken())
                        .setShowActionsInCompactView(0, 1, 2));
        return b.build();
    }

    private Notification.Action act(int icon, String label, String action, int code) {
        return new Notification.Action.Builder(Icon.createWithResource(this, icon), label, action(action, code)).build();
    }

    private PendingIntent action(String action, int code) {
        return PendingIntent.getService(this, code, new Intent(this, PlaybackService.class).setAction(action),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    private PendingIntent openApp() {
        return PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }
}
