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
