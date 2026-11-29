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
    static Tts create(Context c, Ready onReady) { return create(c, Ui.en, onReady); }

    /** As above, but in English or Punjabi regardless of the app's language (a single story translated to English). */
    static Tts create(Context c, boolean english, Ready onReady) {
        return new Google(c.getApplicationContext(), english, onReady);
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
        private final boolean english;

        Google(Context c, boolean english, Ready onReady) {
            this.english = english;
            this.ctx = c;
            tts = new TextToSpeech(c, st -> {
                if (st != TextToSpeech.SUCCESS || tts == null) { onReady.ready(false); return; }
                int r;
                try { r = tts.setLanguage(english ? new Locale("en", "IN") : new Locale("pa", "IN")); } catch (Exception e) { r = TextToSpeech.LANG_NOT_SUPPORTED; }
                if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) { onReady.ready(false); return; }
                if (!english) VoicePicker.apply(c, tts); else VoicePicker.applyEnglish(c, tts);
                lang = english ? "en" : "pa";
                onReady.ready(true);
            });
        }

        @Override void speak(String text, int mode, String id) { voiceFor(text); tts.speak(text, mode, null, id); }

        /** The voice follows the text: Punjabi text in the Punjabi voice, English text in the English voice. */
        private String lang = "";
        private final Context ctx;

        private void voiceFor(String text) {
            boolean pa = NewsRepository.hasGurmukhi(text), latin = !pa && text.matches("(?s).*[A-Za-z].*");
            if (!pa && !latin) return; // numbers or marks only: the voice in use
            String want = pa ? "pa" : "en";
            if (want.equals(lang)) return;
            try {
                if (pa) { tts.setLanguage(new Locale("pa", "IN")); VoicePicker.apply(ctx, tts); }
                else { tts.setLanguage(new Locale("en", "IN")); VoicePicker.applyEnglish(ctx, tts); }
                lang = want;
            } catch (Exception ignored) { }
        }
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
        @Override void prepare(Context c) { lang = ""; } // (a new voice was chosen: set again before the next words)
        @Override boolean toFile(String text, File out, String id) { return tts.synthesizeToFile(text, (Bundle) null, out, id) == TextToSpeech.SUCCESS; }
        @Override boolean reportsWords() { return true; }
        @Override int maxInput() { return Math.max(200, TextToSpeech.getMaxSpeechInputLength() - 10); }
    }
}
