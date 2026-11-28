package com.arpanjot.punjabinews;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;
import android.media.PlaybackParams;
import android.speech.tts.UtteranceProgressListener;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.LinkedBlockingQueue;

/**
 * Plays the app's own voice (LocalVoice) the way the phone's speech engine would: a queue of lines and pauses,
 * each with an id, and start/done reports as each one is heard. The next line is made while the current one
 * plays, so there are no gaps; the chosen speed is applied when playing (the voice keeps its pitch).
 */
final class LocalTts extends Tts {
    /** One line or pause, as queued. */
    private static final class Utt {
        final String id, text;
        final long silenceMs;
        final float rate;
        final int gen;
        Utt(String id, String text, long silenceMs, float rate, int gen) {
            this.id = id; this.text = text; this.silenceMs = silenceMs; this.rate = rate; this.gen = gen;
        }
    }

    /** Where a line's sound lies in what has been written to the speaker. */
    private static final class Mark {
        final String id;
        final long start, end;
        final float rate;
        final int gen;
        boolean started;
        Mark(String id, long start, long end, float rate, int gen) {
            this.id = id; this.start = start; this.end = end; this.rate = rate; this.gen = gen;
        }
    }

    private final LinkedBlockingQueue<Utt> queue = new LinkedBlockingQueue<>();
    private final List<Mark> marks = new ArrayList<>(); // guarded by itself
    private volatile UtteranceProgressListener listener;
    private volatile float rate = 1f;
    private volatile int gen;
    private volatile boolean alive = true, busy;
    private AudioTrack track;
    private long written; // frames written to the current track (worker thread)
    private final Object trackLock = new Object();

    LocalTts(Context c, Ready onReady) {
        Thread worker = new Thread(() -> {
            try {
                LocalVoice.load(c);
                newTrack();
                onReady.ready(true);
            } catch (Throwable e) {
                Ui.log("PNLocal", "voice not loaded: " + e);
                onReady.ready(false);
                return;
            }
            work();
        }, "local-voice");
        worker.setPriority(Thread.NORM_PRIORITY + 1);
        worker.start();
        Thread watch = new Thread(this::watch, "local-voice-watch");
        watch.setDaemon(true);
        watch.start();
    }

    private void newTrack() {
        synchronized (trackLock) {
            if (track != null) { try { track.release(); } catch (Exception ignored) { } }
            int min = AudioTrack.getMinBufferSize(LocalVoice.SAMPLE_RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT);
            track = new AudioTrack.Builder()
                    .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
                    .setAudioFormat(new AudioFormat.Builder().setSampleRate(LocalVoice.SAMPLE_RATE)
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                    .setBufferSizeInBytes(Math.max(min, LocalVoice.SAMPLE_RATE * 2)) // about a second ahead
                    .setTransferMode(AudioTrack.MODE_STREAM).build();
            track.play();
            written = 0;
        }
    }

    /** Makes each queued line and writes it to the speaker (blocks while the speaker is full, so it paces itself). */
    private void work() {
        while (alive) {
            Utt u;
            try { u = queue.take(); } catch (InterruptedException e) { return; }
            if (u.gen != gen) continue;
            busy = true;
            try {
                List<short[]> sound = new ArrayList<>();
                if (u.text == null) sound.add(new short[(int) (u.silenceMs * LocalVoice.SAMPLE_RATE / 1000)]);
                else for (LocalVoice.Piece p : LocalVoice.pieces(u.text)) {
                    if (u.gen != gen) break;
                    sound.add(LocalVoice.synth(p.text));
                    sound.add(new short[p.pauseMs * LocalVoice.SAMPLE_RATE / 1000]);
                }
                if (u.gen != gen) continue;
                long len = 0;
                for (short[] s : sound) len += s.length;
                Mark m;
                synchronized (trackLock) { m = new Mark(u.id, written, written + len, u.rate, u.gen); }
                synchronized (marks) { marks.add(m); }
                for (short[] s : sound) {
                    int off = 0;
                    while (off < s.length && u.gen == gen) {
                        int n;
                        synchronized (trackLock) {
                            n = track.write(s, off, Math.min(s.length - off, LocalVoice.SAMPLE_RATE / 4), AudioTrack.WRITE_NON_BLOCKING);
                            if (n > 0) written += n;
                        }
                        if (n <= 0) Thread.sleep(30); else off += n;
                    }
                }
            } catch (InterruptedException e) {
                return;
            } catch (Throwable e) {
                Ui.log("PNLocal", "could not say: " + e);
                UtteranceProgressListener l = listener;
                if (l != null && u.gen == gen) l.onError(u.id);
            } finally {
                busy = false;
            }
        }
    }

    /** Reports each line's start and end as the speaker reaches them, and applies its speed. */
    private void watch() {
        while (alive) {
            try { Thread.sleep(40); } catch (InterruptedException e) { return; }
            long head;
            synchronized (trackLock) {
                if (track == null) continue;
                head = track.getPlaybackHeadPosition() & 0xffffffffL;
            }
            List<Runnable> calls = new ArrayList<>();
            synchronized (marks) {
                for (int i = 0; i < marks.size(); i++) {
                    Mark m = marks.get(i);
                    if (m.gen != gen) { marks.remove(i--); continue; }
                    if (!m.started && head >= m.start) {
                        m.started = true;
                        setSpeed(m.rate);
                        calls.add(() -> { UtteranceProgressListener l = listener; if (l != null) l.onStart(m.id); });
                    }
                    if (m.started && head >= m.end) {
                        marks.remove(i--);
                        calls.add(() -> { UtteranceProgressListener l = listener; if (l != null) l.onDone(m.id); });
                    }
                }
            }
            for (Runnable r : calls) r.run();
        }
    }

    private float speedNow = 1f;

    private void setSpeed(float r) {
        if (Math.abs(r - speedNow) < 0.01f) return;
        synchronized (trackLock) {
            try {
                PlaybackParams p = new PlaybackParams().setSpeed(r).setPitch(1f);
                track.setPlaybackParams(p);
                speedNow = r;
            } catch (Exception e) { Ui.log("PNLocal", "speed: " + e); }
        }
    }

    private void add(String id, String text, long silence, int mode) {
        if (mode == FLUSH) stop();
        queue.add(new Utt(id, text, silence, rate, gen));
    }

    @Override void speak(String text, int mode, String id) { add(id, text, 0, mode); }
    @Override void silence(long ms, int mode, String id) { add(id, null, ms, mode); }
    @Override void setRate(float r) { rate = r; }

    @Override void stop() {
        gen++;
        queue.clear();
        synchronized (marks) { marks.clear(); }
        synchronized (trackLock) {
            if (track != null) {
                try { track.pause(); track.flush(); track.release(); } catch (Exception ignored) { }
                track = null;
            }
            speedNow = 1f;
            newTrack();
        }
    }

    @Override boolean isSpeaking() {
        if (busy || !queue.isEmpty()) return true;
        synchronized (marks) { return !marks.isEmpty(); }
    }

    @Override void shutdown() {
        alive = false;
        gen++;
        queue.clear();
        synchronized (trackLock) {
            if (track != null) { try { track.pause(); track.flush(); track.release(); } catch (Exception ignored) { } track = null; }
        }
    }

    @Override void setListener(UtteranceProgressListener l) { listener = l; }
}
