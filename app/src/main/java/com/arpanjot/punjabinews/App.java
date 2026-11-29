package com.arpanjot.punjabinews;

import android.app.Application;

/** Reads the chosen language before any screen opens (statics such as tab names are built in it). */
public class App extends Application {
    @Override public void onCreate() {
        super.onCreate();
        Ui.initLang(this);
        // 16 MB response cache for feeds, pages and pictures (used only when a server allows caching)
        try {
            if (android.net.http.HttpResponseCache.getInstalled() == null)
                android.net.http.HttpResponseCache.install(new java.io.File(getCacheDir(), "http"), 16L * 1024 * 1024);
        } catch (java.io.IOException ignored) { }
    }
}
