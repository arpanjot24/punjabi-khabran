package com.arpanjot.punjabinews;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;

import java.util.List;

/**
 * The home-screen widget: the app's name, ▶ (opens the app and starts the ਖ਼ਬਰਨਾਮਾ) and today's three most
 * important headlines (each opens its story). Filled again when the news is gathered in the background.
 */
public class NewsWidget extends AppWidgetProvider {
    private static final int[] LINES = {R.id.w1, R.id.w2, R.id.w3};

    @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        PendingResult done = goAsync();
        new Thread(() -> { try { update(c.getApplicationContext()); } finally { done.finish(); } }, "widget").start();
    }

    /** Refills every widget on the home screen (call off the main thread: it reads the saved news). */
    static void update(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        int[] ids = m.getAppWidgetIds(new ComponentName(c, NewsWidget.class));
        if (ids.length == 0) return;
        Ui.initLang(c);
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_news);
        v.setTextViewText(R.id.w_title, Ui.L("ਪੰਜਾਬੀ ਖ਼ਬਰਾਂ"));
        v.setOnClickPendingIntent(R.id.w_head, open(c, 0, null));
        v.setOnClickPendingIntent(R.id.w_play, open(c, 1, new Intent().putExtra("listen", true)));
        List<NewsItem> top;
        try { top = Importance.top(NewsRepository.get(c).cached()); } catch (Exception e) { top = java.util.Collections.emptyList(); }
        for (int i = 0; i < LINES.length; i++) {
            NewsItem n = i < top.size() ? top.get(i) : null;
            v.setTextViewText(LINES[i], n == null ? (i == 0 ? Ui.L("ਖ਼ਬਰਾਂ ਇਕੱਠੀਆਂ ਹੋ ਰਹੀਆਂ ਹਨ…") : "") : "•  " + EnglishNews.title(n));
            v.setOnClickPendingIntent(LINES[i], n == null ? open(c, 0, null) : open(c, 2 + i, new Intent().putExtra("openStory", n.id)));
        }
        m.updateAppWidget(ids, v);
    }

    private static PendingIntent open(Context c, int code, Intent extras) {
        Intent i = new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        if (extras != null) i.putExtras(extras);
        return PendingIntent.getActivity(c, 700 + code, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }
}
