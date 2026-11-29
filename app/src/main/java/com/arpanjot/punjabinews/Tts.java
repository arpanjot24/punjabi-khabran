package com.arpanjot.punjabinews;

import android.content.Context;
import android.os.Bundle;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;

import java.io.File;
import java.util.Locale;

/**
 * The voice that reads aloud: Google's Punjabi voice (the phone's speech engine), or the app's own Punjabi voice
 * that runs on the phone itself (LocalTts). Both are driven the same way, so the bulletin and the story screen
 * do not care which one is chosen. The choice is saved as "engine" ("google" or "local").
 */
abstract class Tts {
    static final int FLUSH = TextToSpeech.QUEUE_FLUSH, ADD = TextToSpeech.QUEUE_ADD;

    interface Ready { void ready(boolean ok); }

    /** The chosen voice. {@code onReady} is called (on any thread) once it can speak, or with false if it cannot. */
    static Tts create(Context c, Ready onReady) {
        return new Google(c.getApplicationContext(), onReady);
    }

    abstract void speak(String text, int mode, String id);
    abstract void silence(long ms, int mode, String id);

    /** The ਖ਼ਬਰਨਾਮਾ's signature tune, in turn with the speech. */
    void tune(Context c, int mode, String id) { silence(2300, mode, id); }
    abstract void setRate(float rate);
    abstract void stop();
    abstract boolean isSpeaking();
    abstract void shutdown();
    abstract void setListener(UtteranceProgressListener l);
    /** Chosen Google voice and pitch; nothing for the local voice. */
    void prepare(Context c) { }
    /** Saves a line as a WAV file (testing); false if this voice cannot. */
    boolean toFile(String text, File out, String id) { return false; }
    /** Reports the word being said (resume from the same word after a change of speed). */
    boolean reportsWords() { return false; }
    /** The longest text one call may take. */
    int maxInput() { return 400; }

    // ---------------------------------------------------------------- Google's voice

    static final class Google extends Tts {
        private TextToSpeech tts;

        Google(Context c, Ready onReady) {
            tts = new TextToSpeech(c, st -> {
                if (st != TextToSpeech.SUCCESS || tts == null) { onReady.ready(false); return; }
                int r;
                try { r = tts.setLanguage(Ui.en ? new Locale("en", "IN") : new Locale("pa", "IN")); } catch (Exception e) { r = TextToSpeech.LANG_NOT_SUPPORTED; }
                if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) { onReady.ready(false); return; }
                if (!Ui.en) VoicePicker.apply(c, tts);
                onReady.ready(true);
            });
        }

        @Override void speak(String text, int mode, String id) { tts.speak(text, mode, null, id); }
        @Override void silence(long ms, int mode, String id) { tts.playSilentUtterance(ms, mode, id); }
        @Override void tune(Context c, int mode, String id) {
            tts.addEarcon("[tune]", c.getPackageName(), R.raw.jingle);
            tts.playEarcon("[tune]", mode, null, id);
        }
        @Override void setRate(float rate) { tts.setSpeechRate(rate); }
        @Override void stop() { if (tts != null) tts.stop(); }
        @Override boolean isSpeaking() { return tts != null && tts.isSpeaking(); }
        @Override void shutdown() { if (tts != null) { tts.stop(); tts.shutdown(); tts = null; } }
        @Override void setListener(UtteranceProgressListener l) { tts.setOnUtteranceProgressListener(l); }
        @Override void prepare(Context c) { if (!Ui.en) VoicePicker.apply(c, tts); }
        @Override boolean toFile(String text, File out, String id) { return tts.synthesizeToFile(text, (Bundle) null, out, id) == TextToSpeech.SUCCESS; }
        @Override boolean reportsWords() { return true; }
        @Override int maxInput() { return Math.max(200, TextToSpeech.getMaxSpeechInputLength() - 10); }
    }
}
