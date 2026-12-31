package com.arpanjot.punjabinews;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * The launcher (com.judiprep.day) shows the day's stories through this: content://<applicationId>.share.
 * call("top") gives the day's most important stories, the ones with key points first marked by their points;
 * call("image", id) gives a story's picture as a small JPEG. Reading only: nothing here changes the app.
 */
public class Share extends ContentProvider {
    private static final String LAUNCHER = "com.judiprep.day";
    /** SHA-256 of the certificate the launcher is signed with (not this app's key). */
    private static final String CERT = "2dc66e966410cc90b63d52ff0434d04e44ce54d2843b83a0c44e3f62a803b440";
    /** How many of the top stories get their full text fetched, so that they have key points, and how long that may take. */
    private static final int DEEP = 8, WAIT_S = 8;

    @Override public Bundle call(String method, String arg, Bundle extras) {
        Context c = getContext();
        if (!trusted(c, getCallingPackage())) throw new SecurityException("only the launcher may read this");
        NewsRepository repo = NewsRepository.get(c);
        List<NewsItem> top = Importance.top(repo.cached());
        if ("top".equals(method)) return top(repo, top);
        if ("image".equals(method)) for (NewsItem n : top) if (n.id.equals(arg)) {
            Bundle b = new Bundle();
            b.putByteArray("jpeg", n.image == null ? null : ImageLoader.get(c).jpeg(n.image));
            return b;
        }
        return null;
    }

    private static Bundle top(NewsRepository repo, List<NewsItem> top) {
        List<Callable<Object>> jobs = new ArrayList<>();
        for (NewsItem n : top.subList(0, Math.min(DEEP, top.size()))) if (repo.keyPoints(n) == null) jobs.add(() -> repo.body(n));
        if (!jobs.isEmpty()) {
            ExecutorService pool = Executors.newFixedThreadPool(4);
            try { pool.invokeAll(jobs, WAIT_S, TimeUnit.SECONDS); } catch (InterruptedException ignored) { } // late ones have points next time
            pool.shutdownNow();
        }
        ArrayList<Bundle> out = new ArrayList<>();
        for (NewsItem n : top) {
            Bundle b = new Bundle();
            b.putString("id", n.id);
            b.putString("title", EnglishNews.title(n));
            List<String> pts = Ui.en ? null : repo.keyPoints(n); // (worked out from the Punjabi text)
            b.putStringArray("points", pts == null ? new String[0] : pts.subList(0, Math.min(3, pts.size())).toArray(new String[0]));
            b.putString("where", section(n.cats));
            b.putLong("time", n.time);
            b.putInt("papers", n.cov);
            b.putBoolean("image", n.image != null);
            out.add(b);
        }
        Bundle r = new Bundle();
        r.putParcelableArrayList("stories", out);
        return r;
    }

    private static String section(int cats) {
        if ((cats & NewsRepository.CAT_PUNJAB) != 0) return Ui.L("ਪੰਜਾਬ");
        if ((cats & NewsRepository.CAT_DESH) != 0) return Ui.L("ਦੇਸ਼");
        if ((cats & NewsRepository.CAT_DUNIYA) != 0) return Ui.L("ਦੁਨੀਆ");
        if ((cats & NewsRepository.CAT_KHED) != 0) return Ui.L("ਖੇਡਾਂ");
        return Ui.L("ਮੁੱਖ ਖ਼ਬਰਾਂ");
    }

    private static boolean trusted(Context c, String pkg) {
        if (!LAUNCHER.equals(pkg) || Build.VERSION.SDK_INT < 28) return false;
        byte[] sha = new byte[32];
        for (int i = 0; i < 32; i++) sha[i] = (byte) Integer.parseInt(CERT.substring(2 * i, 2 * i + 2), 16);
        return c.getPackageManager().hasSigningCertificate(pkg, sha, PackageManager.CERT_INPUT_SHA256);
    }

    @Override public boolean onCreate() { return true; }
    @Override public Cursor query(Uri u, String[] p, String s, String[] a, String o) { return null; }
    @Override public String getType(Uri u) { return null; }
    @Override public Uri insert(Uri u, ContentValues v) { return null; }
    @Override public int delete(Uri u, String s, String[] a) { return 0; }
    @Override public int update(Uri u, ContentValues v, String s, String[] a) { return 0; }
}
