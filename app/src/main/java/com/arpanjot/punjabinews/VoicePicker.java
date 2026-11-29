package com.arpanjot.punjabinews;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.speech.tts.TextToSpeech;
import android.speech.tts.Voice;

/**
 * Chooses the Punjabi voice. Google's speech engine has four Punjabi voices, each in an offline and an online
 * version; the online one usually sounds smoother, so it is used when the phone has internet. The person picks
 * which of the four voices they like (Ui.L("ਆਵਾਜ਼ 1–4"), saved), and the pitch is set a little lower for a calmer sound.
 */
final class VoicePicker {
    private VoicePicker() {}

    /** Google's names for the four Punjabi voices. */
    static final String[] FAMILIES = {"pa-in-x-pac", "pa-in-x-pad", "pa-in-x-pae", "pa-in-x-pag"};
    static final float PITCH = 0.95f;

    // ---------------------------------------------------------------- English voices (English mode)

    /** How many Indian English voices this phone has (known after the first look). */
    private static volatile int enCount = 4;

    /** The phone's Indian English voice families ("en-in-x-ene", …), each once, in a fixed order. */
    private static java.util.List<String> englishFamilies(TextToSpeech tts) {
        java.util.TreeSet<String> fam = new java.util.TreeSet<>();
        try {
            for (Voice v : tts.getVoices()) {
                java.util.Locale l = v.getLocale();
                if (l == null || !"en".equals(l.getLanguage()) || !"IN".equalsIgnoreCase(l.getCountry())) continue;
                if (v.getFeatures() != null && v.getFeatures().contains("notInstalled") && !v.isNetworkConnectionRequired()) continue;
                fam.add(v.getName().replaceAll("-(network|local)$", ""));
            }
        } catch (Exception ignored) { }
        java.util.List<String> out = new java.util.ArrayList<>(fam);
        if (!out.isEmpty()) enCount = out.size();
        return out;
    }

    /** Sets the chosen Indian English voice: Google's online version when there is internet (it sounds most natural). */
    static void applyEnglish(Context c, TextToSpeech tts) {
        try {
            tts.setPitch(1.0f);
            java.util.List<String> fam = englishFamilies(tts);
            if (fam.isEmpty()) return; // the engine's default English voice
            String family = fam.get(Math.min(fam.size() - 1, Math.max(0, choice(c, true))));
            boolean online = online(c);
            Voice net = null, local = null, any = null;
            for (Voice v : tts.getVoices()) {
                String n = v.getName();
                if (!n.startsWith(family)) continue;
                if (n.endsWith("-network")) net = v; else if (n.endsWith("-local")) local = v; else any = v;
            }
            Voice pick = online && net != null ? net : local != null ? local : any != null ? any : net;
            if (pick != null) tts.setVoice(pick);
        } catch (Exception ignored) { }
    }

    /** The chosen voice number (from 0) of English or Punjabi. */
    static int choice(Context c, boolean english) {
        if (english && !Ui.prefs(c).getBoolean("voiceEn5", false)) // English voice 5 became the default (set once for all)
            Ui.prefs(c).edit().putInt("voiceEn", 4).putBoolean("voiceEn5", true).apply();
        return english ? Math.max(0, Math.min(enCount - 1, Ui.prefs(c).getInt("voiceEn", 4))) : choice(c);
    }

    /** Moves to the next English or Punjabi voice; returns its number (from 1). */
    static int next(Context c, boolean english) {
        if (!english) return next(c);
        int i = (choice(c, true) + 1) % Math.max(1, enCount);
        Ui.prefs(c).edit().putInt("voiceEn", i).apply();
        return i + 1;
    }

    /** The chosen Punjabi voice (voice 2 unless another was chosen). */
    static int choice(Context c) {
        if (!Ui.prefs(c).getBoolean("voice2", false)) // voice 2 became the default (and was set once for all)
            Ui.prefs(c).edit().putInt("voice", 1).putBoolean("voice2", true).apply();
        int i = Ui.prefs(c).getInt("voice", 1);
        return Math.max(0, Math.min(FAMILIES.length - 1, i));
    }

    /** Moves to the next of the four voices; returns its number (1–4). */
    static int next(Context c) {
        int i = (choice(c) + 1) % FAMILIES.length;
        Ui.prefs(c).edit().putInt("voice", i).apply();
        return i + 1;
    }

    /** Sets the chosen voice (online version when there is internet) and the calmer pitch. */
    static void apply(Context c, TextToSpeech tts) {
        try {
            tts.setPitch(PITCH);
            String family = FAMILIES[choice(c)];
            boolean online = online(c);
            String want = family + (online ? "-network" : "-local");
            Voice local = null, standard = null, wanted = null;
            for (Voice v : tts.getVoices()) {
                String name = v.getName();
                if (name.equalsIgnoreCase(want)) wanted = v;
                if (name.equalsIgnoreCase(family + "-local")) local = v;
                if (name.equalsIgnoreCase("pa-IN-language")) standard = v;
            }
            // offline, voice 1: the phone's standard Punjabi voice uses Google's newer engine, which sounds better
            // than the older "-local" version of the same voice
            if (!online && choice(c) == 0 && standard != null) wanted = standard;
            Voice pick = wanted != null ? wanted : local != null ? local : standard;
            if (pick != null) tts.setVoice(pick);
        } catch (Exception ignored) { } // keep the engine's default Punjabi voice
    }

    private static boolean online(Context c) {
        try {
            ConnectivityManager cm = c.getSystemService(ConnectivityManager.class);
            Network n = cm.getActiveNetwork();
            NetworkCapabilities caps = n == null ? null : cm.getNetworkCapabilities(n);
            return caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);
        } catch (Exception e) {
            return false;
        }
    }
}
