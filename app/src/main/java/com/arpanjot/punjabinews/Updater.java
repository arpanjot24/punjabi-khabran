package com.arpanjot.punjabinews;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * Updates from the app's GitHub page (github.com/arpanjot24/punjabi-khabran): looks for a newer release,
 * downloads its APK and hands it to Android's own installer, which asks before installing.
 * Checked once a day when the app opens, and on demand from ⚙.
 */
final class Updater {
    private Updater() {}

    static final String REPO = "arpanjot24/punjabi-khabran";
    private static final String LATEST = "https://api.github.com/repos/" + REPO + "/releases/latest";

    /** A release on GitHub with an APK for this version of the app (family or share). */
    static final class Release {
        final String version, apkUrl, notes;
        final long size;
        Release(String version, String apkUrl, long size, String notes) {
            this.version = version; this.apkUrl = apkUrl; this.size = size; this.notes = notes;
        }
    }

    private static final Handler main = new Handler(Looper.getMainLooper());

    /** The newest release (background thread), or null if there is none or GitHub cannot be reached. */
    static Release latest() {
        try {
            HttpURLConnection c = (HttpURLConnection) new URL(LATEST).openConnection();
            c.setConnectTimeout(15000);
            c.setReadTimeout(20000);
            c.setRequestProperty("Accept", "application/vnd.github+json");
            c.setRequestProperty("User-Agent", "PunjabiKhabran-app");
            if (c.getResponseCode() != 200) return null;
            StringBuilder sb = new StringBuilder();
            try (InputStream in = c.getInputStream()) {
                byte[] b = new byte[8192];
                for (int n; (n = in.read(b)) > 0; ) sb.append(new String(b, 0, n, "UTF-8"));
            }
            JSONObject o = new JSONObject(sb.toString());
            String tag = o.optString("tag_name").replaceFirst("^[vV]", "");
            JSONArray assets = o.optJSONArray("assets");
            if (assets != null) for (int i = 0; i < assets.length(); i++) {
                JSONObject a = assets.getJSONObject(i);
                String name = a.optString("name").toLowerCase();
                // the share version's APK has "share" in its name; any other APK is this (full) version
                if (name.endsWith(".apk") && (BuildConfig.SAFE ? name.contains("share") : !name.contains("share")))
                    return new Release(tag, a.optString("browser_download_url"), a.optLong("size"), o.optString("body"));
            }
        } catch (Exception e) {
            Ui.log("PNUpdate", "check failed: " + e);
        }
        return null;
    }

    /** True when version a is newer than b ("1.10" > "1.9"). */
    static boolean newer(String a, String b) {
        String[] x = a.split("\\."), y = b.split("\\.");
        for (int i = 0; i < Math.max(x.length, y.length); i++) {
            int p = i < x.length ? parse(x[i]) : 0, q = i < y.length ? parse(y[i]) : 0;
            if (p != q) return p > q;
        }
        return false;
    }

    private static int parse(String s) { try { return Integer.parseInt(s.replaceAll("\\D", "")); } catch (Exception e) { return 0; } }

    private static boolean shownThisRun;

    /**
     * Each time the app is opened: if a newer version is on GitHub, a popup offers it. Ui.L("ਬਾਅਦ ਵਿੱਚ") hides it only
     * until the app is opened again. GitHub is asked at most every half hour (the answer is remembered between).
     */
    static void checkDaily(Activity a) {
        shownThisRun = false; // the app's main screen was (re)opened
        long last = Ui.prefs(a).getLong("updateChecked", 0);
        boolean fresh = System.currentTimeMillis() - last < 30 * 60_000L;
        new Thread(() -> {
            Release r = fresh ? null : latest();
            if (!fresh) Ui.prefs(a).edit().putLong("updateChecked", System.currentTimeMillis()).apply();
            if (r == null) r = remembered(a);
            else remember(a, r);
            if (r == null || !newer(r.version, BuildConfig.VERSION_NAME)) return;
            Release found = r;
            main.post(() -> { if (!a.isFinishing() && !shownThisRun) { shownThisRun = true; offer(a, found); } });
        }).start();
    }

    private static void remember(Activity a, Release r) {
        Ui.prefs(a).edit().putString("updVer", r.version).putString("updUrl", r.apkUrl).putLong("updSize", r.size)
                .putString("updNotes", r.notes == null ? "" : r.notes).apply();
    }

    private static Release remembered(Activity a) {
        String v = Ui.prefs(a).getString("updVer", null), u = Ui.prefs(a).getString("updUrl", null);
        if (v == null || u == null) return null;
        return new Release(v, u, Ui.prefs(a).getLong("updSize", 0), Ui.prefs(a).getString("updNotes", ""));
    }

    /** From ⚙: check now and say what was found. */
    static void checkNow(Activity a) {
        Toast.makeText(a, Ui.L("ਨਵਾਂ ਵਰਜ਼ਨ ਦੇਖ ਰਹੇ ਹਾਂ…"), Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            Release r = latest();
            main.post(() -> {
                if (a.isFinishing()) return;
                if (r == null) Toast.makeText(a, Ui.L("GitHub ਨਾਲ ਜੁੜ ਨਹੀਂ ਸਕੇ। ਇੰਟਰਨੈੱਟ ਚੈੱਕ ਕਰੋ।"), Toast.LENGTH_LONG).show();
                else if (!newer(r.version, BuildConfig.VERSION_NAME))
                    Toast.makeText(a, Ui.L("ਤੁਹਾਡੇ ਕੋਲ ਸਭ ਤੋਂ ਨਵਾਂ ਵਰਜ਼ਨ (") + BuildConfig.VERSION_NAME + Ui.L(") ਹੈ।"), Toast.LENGTH_LONG).show();
                else offer(a, r);
            });
        }).start();
    }

    private static void offer(Activity a, Release r) {
        String notes = r.notes == null ? "" : r.notes.trim();
        if (notes.length() > 600) notes = notes.substring(0, 600) + "…";
        new AlertDialog.Builder(a)
                .setTitle(Ui.L("ਨਵਾਂ ਵਰਜ਼ਨ ") + r.version + Ui.L(" ਆਇਆ ਹੈ"))
                .setMessage((notes.isEmpty() ? "" : notes + "\n\n") + Ui.L("ਆਕਾਰ: ") + (r.size / 1_000_000) + Ui.L(" MB · ਹੁਣ: ") + BuildConfig.VERSION_NAME)
                .setPositiveButton(Ui.L("ਹੁਣੇ ਅੱਪਡੇਟ ਕਰੋ"), (d, w) -> install(a, r))
                .setNegativeButton(Ui.L("ਬਾਅਦ ਵਿੱਚ"), null) // asked again next time the app opens
                .show();
    }

    /** Downloads the APK and opens Android's installer (which asks the user to confirm). */
    static void install(Activity a, Release r) {
        if (!a.getPackageManager().canRequestPackageInstalls()) {
            // Android asks once: allow this app to install updates
            Toast.makeText(a, Ui.L("ਇਸ ਐਪ ਨੂੰ ਅੱਪਡੇਟ ਇੰਸਟਾਲ ਕਰਨ ਦੀ ਇਜਾਜ਼ਤ ਦਿਓ, ਫਿਰ ਵਾਪਸ ਆ ਕੇ ਦੁਬਾਰਾ ਦਬਾਓ।"), Toast.LENGTH_LONG).show();
            try {
                a.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + a.getPackageName())));
            } catch (Exception ignored) { }
            return;
        }
        TextView msg = new TextView(a);
        int p = (int) (24 * a.getResources().getDisplayMetrics().density);
        msg.setPadding(p, p, p, p);
        msg.setTextSize(18);
        msg.setText(Ui.L("ਡਾਊਨਲੋਡ ਹੋ ਰਿਹਾ ਹੈ… 0%"));
        AlertDialog dlg = new AlertDialog.Builder(a).setTitle(Ui.L("ਅੱਪਡੇਟ")).setView(msg).setCancelable(false).show();
        new Thread(() -> {
            File apk = new File(a.getCacheDir(), "update.apk");
            try {
                download(r.apkUrl, apk, r.size, pc -> main.post(() -> msg.setText(Ui.L("ਡਾਊਨਲੋਡ ਹੋ ਰਿਹਾ ਹੈ… ") + pc + "%")));
                main.post(() -> msg.setText(Ui.L("ਇੰਸਟਾਲ ਕਰਨ ਲਈ ਤਿਆਰ…")));
                PackageInstaller pi = a.getPackageManager().getPackageInstaller();
                PackageInstaller.SessionParams sp = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
                sp.setAppPackageName(a.getPackageName());
                int id = pi.createSession(sp);
                try (PackageInstaller.Session s = pi.openSession(id)) {
                    try (InputStream in = new FileInputStream(apk); OutputStream out = s.openWrite("update.apk", 0, apk.length())) {
                        byte[] b = new byte[65536];
                        for (int n; (n = in.read(b)) > 0; ) out.write(b, 0, n);
                        s.fsync(out);
                    }
                    Intent done = new Intent(a, Done.class);
                    PendingIntent pend = PendingIntent.getBroadcast(a, id, done,
                            PendingIntent.FLAG_MUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
                    s.commit(pend.getIntentSender());
                }
                main.post(dlg::dismiss);
            } catch (Exception e) {
                Ui.log("PNUpdate", "install failed: " + e);
                main.post(() -> {
                    dlg.dismiss();
                    Toast.makeText(a, Ui.L("ਅੱਪਡੇਟ ਨਹੀਂ ਹੋ ਸਕਿਆ: ") + e.getMessage(), Toast.LENGTH_LONG).show();
                });
            }
        }).start();
    }

    interface Progress { void at(int percent); }

    /** Downloads a file, following GitHub's redirect to where it is stored. */
    static void download(String url, File to, long expected, Progress p) throws Exception {
        HttpURLConnection c = null;
        for (int hop = 0; hop < 6; hop++) {
            c = (HttpURLConnection) new URL(url).openConnection();
            c.setInstanceFollowRedirects(false);
            c.setConnectTimeout(20000);
            c.setReadTimeout(30000);
            c.setRequestProperty("User-Agent", "PunjabiKhabran-app");
            int code = c.getResponseCode();
            if (code / 100 == 3) { url = c.getHeaderField("Location"); c.disconnect(); continue; }
            if (code != 200) throw new Exception("HTTP " + code);
            break;
        }
        long total = c.getContentLengthLong() > 0 ? c.getContentLengthLong() : Math.max(1, expected), got = 0;
        int last = -1;
        try (InputStream in = c.getInputStream(); OutputStream out = new FileOutputStream(to)) {
            byte[] b = new byte[65536];
            for (int n; (n = in.read(b)) > 0; ) {
                out.write(b, 0, n);
                got += n;
                int pc = (int) Math.min(100, got * 100 / total);
                if (pc != last) { last = pc; p.at(pc); }
            }
        } finally {
            c.disconnect();
        }
        if (expected > 0 && to.length() != expected) throw new Exception(Ui.L("ਡਾਊਨਲੋਡ ਅਧੂਰਾ ਰਹਿ ਗਿਆ"));
    }

    /** Android's answer about the install: show its "Install?" screen, or say why it failed. */
    public static class Done extends BroadcastReceiver {
        @Override public void onReceive(Context c, Intent i) {
            int status = i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
            if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
                Intent confirm = i.getParcelableExtra(Intent.EXTRA_INTENT);
                if (confirm != null) { confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); c.startActivity(confirm); }
            } else if (status != PackageInstaller.STATUS_SUCCESS) {
                String m = i.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE);
                Toast.makeText(c, Ui.L("ਅੱਪਡੇਟ ਨਹੀਂ ਹੋ ਸਕਿਆ") + (m != null ? ": " + m : ""), Toast.LENGTH_LONG).show();
            }
        }
    }
}
