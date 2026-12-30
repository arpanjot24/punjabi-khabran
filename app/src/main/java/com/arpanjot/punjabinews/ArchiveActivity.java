package com.arpanjot.punjabinews;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 📅 ਪੁਰਾਣੀਆਂ ਖ਼ਬਰਾਂ — two simple steps, like a diary: first a list of dates (one big row per day, with how many
 * stories and that day's top headline), then that day's headlines, most important first. A tap opens the story.
 * Ui.L("‹ ਪਿੱਛੇ") (or the phone's back button) goes back one step.
 */
public class ArchiveActivity extends Activity {
    private final ExecutorService bg = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private final List<Object> rows = new ArrayList<>(); // String = heading, Archive.Day = date row, NewsItem = story
    private final Map<Archive.Day, String> topOf = new HashMap<>();
    private Archive.Day open; // the day being shown, or null for the list of dates
    private float scale;
    private TextView title, empty;
    private ListView list;
    private final Adapter adapter = new Adapter();

    @Override protected void attachBaseContext(android.content.Context b) { super.attachBaseContext(Ui.withLang(b)); }

    @Override protected void onCreate(Bundle b) {
        Ui.applyLook(this);
        super.onCreate(b);
        Ui.orient(this);
        scale = Ui.scale(this);
        float d = getResources().getDisplayMetrics().density;

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(getColor(R.color.bg));

        LinearLayout bar = new LinearLayout(this);
        bar.setBackgroundColor(getColor(R.color.bar));
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding((int) (10 * d), (int) (8 * d), (int) (16 * d), (int) (8 * d));
        TextView back = new TextView(this);
        back.setText(Ui.L("‹ ਪਿੱਛੇ"));
        back.setTextSize(19);
        back.setTextColor(getColor(R.color.text));
        Ui.face(back, android.graphics.Typeface.BOLD);
        back.setBackgroundResource(R.drawable.btn_outline);
        back.setPadding((int) (14 * d), (int) (8 * d), (int) (14 * d), (int) (8 * d));
        back.setOnClickListener(v -> onBackPressed());
        bar.addView(back);
        title = new TextView(this);
        title.setTextSize(22);
        title.setTextColor(getColor(R.color.text));
        Ui.face(title, android.graphics.Typeface.BOLD);
        title.setPadding((int) (14 * d), 0, 0, 0);
        title.setMaxLines(1);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        bar.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        root.addView(bar);
        View line = new View(this);
        line.setBackgroundColor(getColor(R.color.line));
        root.addView(line, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, (int) d));

        empty = new TextView(this);
        empty.setTextSize(21);
        empty.setTextColor(getColor(R.color.text2));
        empty.setGravity(Gravity.CENTER);
        empty.setPadding((int) (32 * d), (int) (32 * d), (int) (32 * d), (int) (32 * d));
        empty.setText(R.string.loading);
        root.addView(empty);
        list = new ListView(this);
        list.setDivider(null);
        list.setPadding((int) (10 * d), (int) (4 * d), (int) (10 * d), (int) (16 * d));
        list.setClipToPadding(false);
        list.setAdapter(adapter);
        root.addView(list, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        Ui.readingWidth(list, 760);
        setContentView(root);
        Ui.tvScreen(this);
        showDays();
    }

    @Override protected void onResume() {
        super.onResume();
        adapter.notifyDataSetChanged(); // read marks
    }

    @Override public void onBackPressed() {
        if (open != null) { showDays(); return; }
        super.onBackPressed();
    }

    /** Step 1: the dates. */
    private void showDays() {
        open = null;
        Ui.icons(title, Ui.L("📅 ਪੁਰਾਣੀਆਂ ਖ਼ਬਰਾਂ"));
        bg.execute(() -> {
            List<Archive.Day> days = Archive.days(this);
            Map<Archive.Day, String> tops = new HashMap<>();
            for (Archive.Day day : days) {
                List<NewsItem> l = ranked(Archive.load(this, day));
                if (!l.isEmpty()) tops.put(day, l.get(0).title);
            }
            main.post(() -> {
                if (isFinishing() || open != null) return;
                rows.clear();
                topOf.clear();
                topOf.putAll(tops);
                if (!days.isEmpty()) rows.add(Ui.L("ਤਰੀਕ ਚੁਣੋ · ਪਿਛਲੇ ") + Archive.DAYS + Ui.L(" ਦਿਨਾਂ ਤੱਕ ਦੀਆਂ ਖ਼ਬਰਾਂ ਸਾਂਭੀਆਂ ਰਹਿੰਦੀਆਂ ਹਨ"));
                rows.addAll(days);
                refreshList(Ui.L("ਅਜੇ ਕੋਈ ਪੁਰਾਣੀ ਖ਼ਬਰ ਸਾਂਭੀ ਨਹੀਂ ਗਈ।\nਐਪ ਹਰ ਦਿਨ ਦੀਆਂ ਖ਼ਬਰਾਂ ਆਪੇ ਸਾਂਭਦੀ ਜਾਵੇਗੀ।"));
                list.setSelection(0);
            });
        });
    }

    /** Step 2: one day's headlines, most important first; editorials at the end. */
    private void showDay(Archive.Day day) {
        open = day;
        title.setText(Ui.dayLabel(day.start));
        bg.execute(() -> {
            List<NewsItem> l = ranked(Archive.load(this, day));
            main.post(() -> {
                if (isFinishing() || open != day) return;
                rows.clear();
                List<NewsItem> lekh = new ArrayList<>();
                rows.add(Ui.L("ਅਹਿਮੀਅਤ ਦੇ ਹਿਸਾਬ ਨਾਲ"));
                for (NewsItem n : l) {
                    if ((n.cats & NewsRepository.CAT_LEKH) != 0) lekh.add(n);
                    else rows.add(n);
                }
                if (!lekh.isEmpty()) { rows.add(Ui.L("ਲੇਖ ਅਤੇ ਸੰਪਾਦਕੀ")); rows.addAll(lekh); }
                refreshList(Ui.L("ਇਸ ਦਿਨ ਦੀ ਕੋਈ ਖ਼ਬਰ ਨਹੀਂ ਮਿਲੀ।"));
                list.setSelection(0);
            });
        });
    }

    /** Most important first (handout announcements and other states' local news at the end). */
    private static List<NewsItem> ranked(List<NewsItem> l) {
        Map<NewsItem, Double> sc = new HashMap<>();
        for (NewsItem n : l)
            sc.put(n, Importance.score(n) - (Importance.isFreebie(n) ? 4 : 0) - (Importance.isOtherStateLocal(n) ? 2 : 0));
        Collections.sort(l, (a, b) -> {
            int c = Double.compare(sc.get(b), sc.get(a));
            return c != 0 ? c : Long.compare(b.time, a.time);
        });
        return l;
    }

    private void refreshList(String whenEmpty) {
        boolean none = rows.size() <= 1;
        empty.setText(whenEmpty);
        empty.setVisibility(none ? View.VISIBLE : View.GONE);
        list.setVisibility(none ? View.GONE : View.VISIBLE);
        adapter.notifyDataSetChanged();
    }

    private void openStory(NewsItem n) {
        Ui.markRead(this, n.id);
        MainActivity.opened = n;
        startActivity(new Intent(this, ArticleActivity.class));
    }

    private final class Adapter extends BaseAdapter {
        @Override public int getCount() { return rows.size(); }
        @Override public Object getItem(int i) { return rows.get(i); }
        @Override public long getItemId(int i) { return i; }
        @Override public int getViewTypeCount() { return 2; }
        @Override public int getItemViewType(int i) { return rows.get(i) instanceof String ? 0 : 1; }
        @Override public boolean isEnabled(int i) { return false; }

        @Override public View getView(int i, View v, ViewGroup parent) {
            Object row = rows.get(i);
            if (row instanceof String) {
                if (v == null) v = getLayoutInflater().inflate(R.layout.item_day, parent, false);
                ((TextView) v).setText((String) row);
                ((TextView) v).setTextSize(17 * scale);
                return v;
            }
            if (v == null) v = getLayoutInflater().inflate(R.layout.item_title, parent, false);
            TextView t = v.findViewById(R.id.title), m = v.findViewById(R.id.meta), dot = v.findViewById(R.id.dot);
            dot.setTextSize(17 * scale);
            Ui.face(dot, android.graphics.Typeface.BOLD);
            if (row instanceof Archive.Day) {
                // a date: Ui.L("ਸੋਮਵਾਰ, 9 ਨਵੰਬਰ") big, then Ui.L("214 ਖ਼ਬਰਾਂ · top headline")
                Archive.Day day = (Archive.Day) row;
                Ui.icons(dot, "📅");
                t.setText(Ui.dayLabel(day.start));
                t.setTextSize(22 * scale);
                Ui.face(t, android.graphics.Typeface.BOLD);
                String top = topOf.get(day);
                m.setText(day.count + Ui.L(" ਖ਼ਬਰਾਂ") + (top != null ? "  ·  " + top : ""));
                m.setMaxLines(2);
                m.setEllipsize(android.text.TextUtils.TruncateAt.END);
                m.setTextSize(15 * scale);
                v.setOnClickListener(x -> showDay(day));
                return v;
            }
            NewsItem n = (NewsItem) row;
            boolean read = Ui.isRead(ArchiveActivity.this, n.id);
            int no = 0;
            for (int k = 0; k <= i; k++) if (rows.get(k) instanceof NewsItem) no++;
            dot.setText(no + ".");
            dot.setTextColor(getColor(read ? R.color.green : R.color.accent));
            t.setText(EnglishNews.title(n));
            t.setTextSize(19 * scale);
            Ui.face(t, read ? android.graphics.Typeface.NORMAL : android.graphics.Typeface.BOLD);
            String meta = Ui.L(n.source) + "  ·  " + timeOf(n.time);
            if (n.english && NewsRepository.hasGurmukhi(n.title)) meta += "  ·  " + getString(R.string.translated);
            m.setText(meta);
            m.setMaxLines(3);
            m.setTextSize(14 * scale);
            v.setOnClickListener(x -> openStory(n));
            return v;
        }
    }

    /** Ui.L("ਸਵੇਰੇ 9:30") style time of day. */
    private static String timeOf(long t) {
        java.util.Calendar c = java.util.Calendar.getInstance();
        c.setTimeInMillis(t);
        int h = c.get(java.util.Calendar.HOUR_OF_DAY), min = c.get(java.util.Calendar.MINUTE);
        String part = h < 4 ? Ui.L("ਰਾਤ") : h < 12 ? Ui.L("ਸਵੇਰੇ") : h < 17 ? Ui.L("ਦੁਪਹਿਰ") : h < 20 ? Ui.L("ਸ਼ਾਮ") : Ui.L("ਰਾਤ");
        int h12 = h % 12 == 0 ? 12 : h % 12;
        return part + " " + h12 + ":" + (min < 10 ? "0" : "") + min;
    }
}
