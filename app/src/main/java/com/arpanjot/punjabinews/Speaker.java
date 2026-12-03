package com.arpanjot.punjabinews;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.speech.tts.UtteranceProgressListener;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Punjabi read-aloud for the list: a single card's summary (🔊 on the card),
 * or the ਖ਼ਬਰਨਾਮਾ — a spoken bulletin of many stories one after another. Tap again to stop.
 */
final class Speaker {
    /** Same speeds as the article screen's ਹੌਲੀ / ਤੇਜ਼ buttons (saved as "rate"). */
    private static final float[] RATES = {0.6f, 0.75f, 0.9f, 1.0f, 1.15f, 1.3f, 1.5f, 1.75f};

    /** Supplies the bulletin story by story. Called on a background thread, so it may download. */
    interface Feed {
        /** The next story to say, or null when the bulletin is over. */
        Item next();
    }

    static final class Item {
        final String storyId;      // story to highlight while it is read (null for the intro/ending)
        final List<String> texts;  // what to say, in order
        Item(String storyId, List<String> texts) { this.storyId = storyId; this.texts = texts; }
    }

    private final Context ctx;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService prep = Executors.newSingleThreadExecutor();
    private final Runnable onChange;
    private Tts tts;
    private volatile boolean ready;
    private volatile String speakingId; // card (or "bulletin") being read; only the user or the end of the reading clears it
    private volatile int generation, last;
    private volatile boolean lastDone; // the current reading's last sentence has finished

    // bulletin state (main thread)
    private Feed feed;
    private final List<Item> items = new ArrayList<>(); // every story prepared so far, in order
    private int pos, phrase;     // story being read, and its phrase (for resuming after a pause)
    private int session;         // one per bulletin, so a stopped bulletin's preparation is dropped
    private boolean feedDone, preparing, paused, waiting; // waiting: the story to read is still being prepared
    private volatile String currentStory; // story the bulletin is on now

    /** onChange runs (on the main thread) when the voice becomes available or starts/stops. */
    Speaker(Context c, Runnable onChange) {
        ctx = c.getApplicationContext();
        this.onChange = onChange;
        startEngine();
    }

    /** The chosen voice (Google's or the app's own); the bulletin's buttons appear once it is ready. */
    private void startEngine() {
        final Tts[] made = new Tts[1];
        made[0] = Tts.create(ctx, ok -> main.post(() -> {
            if (made[0] != tts) return; // replaced meanwhile
            if (!ok) { ready = false; onChange.run(); return; }
            tts.setListener(new UtteranceProgressListener() {
                // bulletin phrase ids: "b<reading>_<story>_<phrase>", with "e" added to a story's last phrase
                @Override public void onStart(String id) {
                    if (isBulletin(id)) main.post(() -> phraseStarted(id));
                    String cp = "c" + generation + "_";
                    if (id.startsWith(cp)) try { cardPart = Integer.parseInt(id.substring(cp.length())); } catch (Exception ignored) { }
                }
                @Override public void onDone(String id) {
                    if (id.equals("c" + generation + "_" + last)) { lastDone = true; finished(id); }
                    else if (isBulletin(id) && phraseOf(id).endsWith("e")) main.post(() -> itemDone(id));
                }
                @Override public void onError(String id) {
                    if (id.startsWith("c" + generation + "_")) finished(id);
                    else if (isBulletin(id) && phraseOf(id).endsWith("e")) main.post(() -> itemDone(id));
                }
            });
            ready = true;
            onChange.run();
        }));
        tts = made[0];
    }

    /** Switches to the voice now chosen in the settings (stops whatever is being read). */
    void reloadEngine() {
        stop();
        ready = false;
        if (tts != null) tts.shutdown();
        tts = null;
        startEngine();
        onChange.run();
    }

    private boolean isBulletin(String id) { return id.startsWith("b" + generation + "_"); }

    private static String phraseOf(String id) {
        String[] p = id.split("_");
        return p.length >= 3 ? p[2] : "";
    }

    private void finished(String id) { finished(id, 0); }

    /** The last sentence is done. The engine may say "still speaking" for a moment while the sound drains: check again shortly. */
    private void finished(String id, int tries) {
        main.postDelayed(() -> {
            if (!id.startsWith("c" + generation + "_")) return; // a newer reading has started
            if (tts != null && tts.isSpeaking() && tries < 6) { finished(id, tries + 1); return; }
            speakingId = null;
            onChange.run();
        }, tries == 0 ? 0 : 300);
    }

    boolean isReady() { return ready; }

    boolean isSpeaking(String id) { return id != null && id.equals(speakingId); }

    /** The story the ਖ਼ਬਰਨਾਮਾ is reading now (to highlight it), or null. */
    String bulletinStory() { return "bulletin".equals(speakingId) ? currentStory : null; }

    /** Clears a reading the engine has quietly finished (e.g. its "done" message was lost). */
    private void clearIfSilent() {
        // only once the last sentence was reported done: before the voice starts, the engine is also "silent"
        if (speakingId != null && lastDone && tts != null && !tts.isSpeaking()) speakingId = null;
    }

    /**
     * What a tap on a card's 🔊 / ⏹ does. While anything is being read, a tap only stops it
     * (so a stray touch on another card never cuts in); the next tap starts that card.
     */
    void toggle(String id, List<String> points) {
        clearIfSilent(); // nothing is actually playing: this tap should start, not "stop"
        if (speakingId != null) stop();
        else speak(id, points);
    }

    boolean isBusy() { clearIfSilent(); return speakingId != null; }

    private void applyRate() {
        int i = Ui.prefs(ctx).getInt("rate", 2);
        tts.setRate(RATES[Math.max(0, Math.min(RATES.length - 1, i))]);
    }

    /**
     * One step slower or faster for everything read aloud (saved, shared with the story screen); takes effect from
     * the next sentence. Returns false at the slowest or fastest.
     */
    boolean stepRate(int delta) {
        int i = Ui.prefs(ctx).getInt("rate", 2), j = Math.max(0, Math.min(RATES.length - 1, i + delta));
        if (i == j) return false;
        Ui.prefs(ctx).edit().putInt("rate", j).apply();
        if (tts != null) applyRate();
        return true;
    }

    /** The speed chosen with ਹੌਲੀ / ਤੇਜ਼ (1.0 = normal). */
    float rate() {
        int i = Ui.prefs(ctx).getInt("rate", 2);
        return RATES[Math.max(0, Math.min(RATES.length - 1, i))];
    }

    // ---------------------------------------------------------------- what is said: phrases, pauses, slower headlines

    private static final String PAUSE = "⟦pause:", SLOW = "⟦slow⟧";

    /** Texts (which may hold Speech.pause / Speech.slow marks) as a list of short phrases and silences. */
    private static List<String> units(List<String> texts) {
        List<String> out = new ArrayList<>();
        for (String t : texts) {
            if (t == null || t.isEmpty()) continue;
            if (t.startsWith(PAUSE) || t.equals("⟦tune⟧")) { out.add(t); continue; }
            boolean slow = t.startsWith(SLOW);
            String raw = slow ? t.substring(SLOW.length()) : t;
            String body = NewsRepository.hasGurmukhi(raw) ? Speech.forSpeech(raw) : raw; // English said as written
            for (String p : phrases(body)) if (!p.isEmpty()) out.add(slow ? SLOW + p : p);
        }
        return out;
    }

    /** Says one phrase (headlines a touch slower) or holds a silence. */
    private void say(String unit, int mode, String id) {
        if (unit.equals("⟦tune⟧")) {
            tts.tune(ctx, mode, id);
        } else if (unit.startsWith(PAUSE)) {
            int ms;
            try { ms = Integer.parseInt(unit.substring(PAUSE.length(), unit.length() - 1)); } catch (Exception e) { ms = 500; }
            tts.silence(ms, mode, id);
        } else if (unit.startsWith(SLOW)) {
            tts.setRate(rate() * 0.9f);
            tts.speak(unit.substring(SLOW.length()), mode, id);
            tts.setRate(rate());
        } else {
            tts.speak(unit, mode, id);
        }
    }

    /** Before each reading: the chosen voice (online version if possible), calmer pitch and chosen speed. */
    private void prepareVoice() {
        tts.prepare(ctx);
        applyRate();
    }

    private volatile List<String> cardParts;
    private volatile int cardPart;

    /** What is being said of a card now (to carry on from there on the story screen); null if not this card. */
    String cardNow(String id) {
        List<String> p = cardParts;
        if (p == null || !id.equals(speakingId) || cardPart < 0 || cardPart >= p.size()) return null;
        return p.get(cardPart);
    }

    /** Reads a card's headline/summary points. */
    void speak(String id, List<String> points) {
        if (!ready || tts == null) return;
        prepareVoice();
        List<String> parts = units(points);
        if (parts.isEmpty()) return;
        cardParts = parts;
        cardPart = 0;
        generation++;
        last = parts.size() - 1;
        lastDone = false;
        speakingId = id;
        for (int k = 0; k < parts.size(); k++)
            say(parts.get(k), k == 0 ? Tts.FLUSH : Tts.ADD, "c" + generation + "_" + k);
        onChange.run();
    }

    // ---------------------------------------------------------------- ਖ਼ਬਰਨਾਮਾ (bulletin)

    /**
     * Starts the spoken bulletin. Stories are read one at a time; the next one is prepared while the current one
     * is being read, so there are no long gaps. Every story read is kept, so the listener can go back,
     * skip ahead, or pause and carry on from the same sentence.
     */
    void playBulletin(Feed f) {
        if (!ready || tts == null) return;
        if (speakingId != null) stop();
        prepareVoice();
        session++;
        lastDone = false; // the bulletin is never "quietly finished": it ends itself
        speakingId = "bulletin";
        feed = f;
        items.clear();
        pos = 0;
        phrase = 0;
        feedDone = false;
        preparing = false;
        paused = false;
        currentStory = null;
        playCurrent();
        onChange.run();
    }

    /** Reads story `pos` from phrase `phrase` (or waits for it to be prepared), and prepares the one after it. */
    private void playCurrent() {
        generation++; // callbacks of what was playing are ignored from now on
        tts.stop();
        if (pos < items.size()) {
            waiting = false;
            speakItem(items.get(pos), phrase);
        } else if (feedDone) {
            endBulletin();
            return;
        } else {
            waiting = true;
        }
        prepareNext();
    }

    private void speakItem(Item it, int from) {
        List<String> parts = units(it.texts);
        currentStory = it.storyId;
        if (currentStory != null) Ui.markRead(ctx, currentStory); // heard counts as read
        if (parts.isEmpty()) { main.post(this::advance); return; }
        if (from >= parts.size()) from = 0;
        int gen = generation;
        boolean noTune = skipTune;
        skipTune = false;
        for (int k = from; k < parts.size(); k++) {
            String id = "b" + gen + "_" + pos + "_" + k + (k == parts.size() - 1 ? "e" : "");
            String u = parts.get(k);
            if (noTune && u.equals("⟦tune⟧")) u = "⟦pause:300⟧"; // (a short silence keeps the phrase count right)
            say(u, Tts.ADD, id);
        }
        onChange.run();
    }

    /** Keeps one story ready ahead of the one being read. */
    private void prepareNext() {
        if (preparing || feedDone || feed == null || items.size() > pos + 1) return;
        preparing = true;
        int s = session;
        Feed f = feed;
        prep.execute(() -> {
            Item it;
            try { it = f.next(); } catch (Exception e) { it = null; }
            final Item item = it;
            main.post(() -> {
                if (s != session) return; // stopped meanwhile
                preparing = false;
                if (item == null) {
                    feedDone = true;
                    if (waiting && !paused) endBulletin();
                    return;
                }
                items.add(item);
                if (waiting && !paused) playCurrent();
                else prepareNext();
            });
        });
    }

    private void phraseStarted(String id) {
        if (!isBulletin(id)) return;
        String[] p = id.split("_");
        try { phrase = Integer.parseInt(p[2].replace("e", "")); } catch (Exception ignored) { }
    }

    private void itemDone(String id) {
        if (!isBulletin(id) || paused) return;
        advance();
    }

    private void advance() {
        if (!"bulletin".equals(speakingId)) return;
        pos++;
        phrase = 0;
        playCurrent();
        onChange.run();
    }

    private boolean inBulletin() { return "bulletin".equals(speakingId) && tts != null; }

    boolean isPaused() { return inBulletin() && paused; }

    /** ⏸: stops the voice but keeps the place. */
    void pauseBulletin() {
        if (!inBulletin() || paused) return;
        paused = true;
        generation++;
        tts.stop();
        onChange.run();
    }

    /** ▶: carries on from the sentence where it was paused. */
    void resumeBulletin() {
        if (!inBulletin() || !paused) return;
        paused = false;
        prepareVoice();
        skipTune = true; // carrying on: the signature tune is not played again
        playCurrent();
        onChange.run();
    }

    private boolean skipTune;

    /** ⏭: the next story. */
    void nextStory() {
        if (!inBulletin()) return;
        paused = false;
        pos = Math.min(pos + 1, items.size());
        phrase = 0;
        playCurrent();
        onChange.run();
    }

    /** ⏮: back to the start of this story — or, right at its start, to the story before. */
    void previousStory() {
        if (!inBulletin()) return;
        paused = false;
        if (phrase < 3) pos = Math.max(0, pos - 1);
        phrase = 0;
        playCurrent();
        onChange.run();
    }

    private void endBulletin() {
        speakingId = null;
        currentStory = null;
        feed = null;
        paused = false;
        waiting = false;
        onChange.run();
    }

    /**
     * The Punjabi voice prepares a whole piece before saying anything, so long sentences mean seconds of silence.
     * Short phrases (split at sentence ends and commas, about 90 characters) make it start almost at once.
     */
    static List<String> phrases(String text) {
        List<String> out = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        for (String bit : text.split("(?<=[।?!,;])\\s+")) {
            if (cur.length() > 0 && cur.length() + bit.length() > 90) { out.add(cur.toString()); cur.setLength(0); }
            if (cur.length() > 0) cur.append(' ');
            cur.append(bit);
        }
        if (cur.length() > 0) out.add(cur.toString());
        return out;
    }

    void stop() {
        generation++; // ignore callbacks from the stopped reading
        session++;
        speakingId = null;
        currentStory = null;
        feed = null;
        preparing = false;
        paused = false;
        waiting = false;
        items.clear();
        if (tts != null) tts.stop();
        onChange.run();
    }

    /** Saves a line, in the bulletin's voice, as a WAV file (used to record a voice-over; testing only). */
    void saveToFile(String text, java.io.File out) {
        if (!ready || tts == null) return;
        prepareVoice();
        tts.setRate(rate() * 0.95f);
        tts.toFile(Speech.forSpeech(text), out, "f_" + out.getName());
        tts.setRate(rate());
    }

    void shutdown() {
        if (tts != null) { tts.shutdown(); tts = null; }
        prep.shutdownNow();
        ready = false;
    }
}
