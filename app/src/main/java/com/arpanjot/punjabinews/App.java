package com.arpanjot.punjabinews;

import android.app.Application;

/** Reads the chosen language before any screen opens (statics such as tab names are built in it). */
public class App extends Application {
    @Override public void onCreate() {
        super.onCreate();
        Ui.initLang(this);
    }
}
