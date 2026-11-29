package com.arpanjot.punjabinews;

import android.app.Activity;
import android.app.AlertDialog;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/** The debate channels: each switched on or off, its group, and the reader's own channels (phone and TV). */
final class DebateChannels {
    private DebateChannels() {}

    static void show(Activity a, Runnable after) {
        android.os.Handler main = new android.os.Handler(android.os.Looper.getMainLooper());
        float d = a.getResources().getDisplayMetrics().density;
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        int p = (int) (20 * d);
        box.setPadding(p, (int) (8 * d), p, 0);
        TextView help = new TextView(a);
        help.setText(Ui.L("YouTube ਚੈਨਲ ਦਾ ਲਿੰਕ ਜਾਂ @ਨਾਂ ਲਿਖੋ (ਜਿਵੇਂ @PTCNews)। ਉਸ ਦੀਆਂ ਵੀਡੀਓ ਬਹਿਸਾਂ ਵਿੱਚ ਆਉਣਗੀਆਂ, ")
                + Ui.L("ਅਤੇ 👍 / 👎 ਨਾਲ ਐਪ ਸਿੱਖੇਗੀ ਕਿ ਤੁਹਾਨੂੰ ਕੀ ਪਸੰਦ ਹੈ।"));
        help.setTextSize(16);
        help.setTextColor(a.getColor(R.color.text2));
        box.addView(help);
        // every channel: ticked when its debates are shown, and its group (tap the group to change it)
        java.util.Set<String> off = Debates.off(a);
        List<android.widget.CheckBox> boxes = new ArrayList<>();
        LinearLayout quick = new LinearLayout(a);
        String[] gs = {Debates.SPINE, Debates.SPINELESS};
        for (String grp : gs) {
            TextView q = new TextView(a);
            q.setText(Debates.label(grp) + Ui.L(" · ਸਾਰੇ ਬੰਦ / ਚਾਲੂ"));
            q.setTextSize(14);
            q.setTextColor(a.getColor(R.color.accent));
            q.setPadding(0, (int) (8 * d), (int) (16 * d), (int) (8 * d));
            q.setOnClickListener(x -> { // switch the whole group: all on if any is off, else all off
                boolean anyOff = false;
                for (android.widget.CheckBox cb : boxes) if (grp.equals(Debates.groupOf(a, (String) cb.getTag())) && !cb.isChecked()) anyOff = true;
                for (android.widget.CheckBox cb : boxes) if (grp.equals(Debates.groupOf(a, (String) cb.getTag()))) cb.setChecked(anyOff);
            });
            quick.addView(q);
        }
        quick.setOrientation(LinearLayout.VERTICAL);
        box.addView(quick);
        for (String ch : Debates.channels(a)) {
            LinearLayout row = new LinearLayout(a);
            row.setGravity(Gravity.CENTER_VERTICAL);
            android.widget.CheckBox cb = new android.widget.CheckBox(a);
            cb.setText(Ui.L(ch));
            cb.setTag(ch);
            cb.setTextSize(17);
            cb.setChecked(!off.contains(ch));
            row.addView(cb, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            TextView grp = new TextView(a);
            grp.setTextSize(13);
            grp.setTextColor(a.getColor(R.color.meta));
            grp.setBackgroundResource(R.drawable.btn_outline);
            grp.setPadding((int) (10 * d), (int) (4 * d), (int) (10 * d), (int) (4 * d));
            grp.setText(Debates.label(Debates.groupOf(a, ch)));
            grp.setOnClickListener(x -> { // ਰੀੜ੍ਹ ਵਾਲੇ → ਬੇ-ਰੀੜ੍ਹ → no label → …
                String now = Debates.groupOf(a, ch);
                String next = now.equals(Debates.SPINE) ? Debates.SPINELESS : now.equals(Debates.SPINELESS) ? "" : Debates.SPINE;
                Debates.setGroup(a, ch, next);
                grp.setText(Debates.label(next));
            });
            row.addView(grp);
            box.addView(row);
            boxes.add(cb);
        }
        android.widget.EditText in = new android.widget.EditText(a);
        in.setHint(Ui.L("@ਚੈਨਲ ਜਾਂ youtube.com/…"));
        in.setSingleLine(true);
        box.addView(in);
        AlertDialog[] dlg = new AlertDialog[1];
        for (String[] ch : Debates.mine(a)) {
            TextView t = new TextView(a);
            Ui.icons(t, "✕  " + ch[1] + Ui.L("  (ਹਟਾਓ)"));
            t.setTextSize(17);
            t.setTextColor(a.getColor(R.color.text));
            t.setPadding(0, (int) (12 * d), 0, (int) (6 * d));
            t.setOnClickListener(x -> { Debates.removeMine(a, ch[0]); dlg[0].dismiss(); after.run(); });
            box.addView(t);
        }
        android.widget.ScrollView sc = new android.widget.ScrollView(a);
        sc.addView(box);
        dlg[0] = new AlertDialog.Builder(a).setTitle(Ui.L("ਬਹਿਸਾਂ ਦੇ ਚੈਨਲ")).setView(sc)
                .setPositiveButton(Ui.L("ਠੀਕ ਹੈ"), (di, w) -> {
                    java.util.Set<String> nowOff = new java.util.HashSet<>();
                    for (android.widget.CheckBox cb : boxes) if (!cb.isChecked()) nowOff.add((String) cb.getTag());
                    if (!nowOff.equals(Debates.off(a))) { Debates.setOff(a, nowOff); after.run(); }
                    String s = in.getText().toString();
                    if (s.trim().isEmpty()) return;
                    Toast.makeText(a, Ui.L("ਚੈਨਲ ਲੱਭ ਰਹੇ ਹਾਂ…"), Toast.LENGTH_SHORT).show();
                    new Thread(() -> {
                        String name = Debates.addMine(a.getApplicationContext(), s);
                        if (name != null) Debates.refresh(a.getApplicationContext());
                        main.post(() -> {
                            if (a.isFinishing()) return;
                            Toast.makeText(a, name != null ? name + Ui.L(" ਜੋੜ ਦਿੱਤਾ।") : Ui.L("ਇਹ ਚੈਨਲ ਨਹੀਂ ਮਿਲਿਆ। ਲਿੰਕ ਜਾਂ @ਨਾਂ ਚੈੱਕ ਕਰੋ।"),
                                    Toast.LENGTH_LONG).show();
                            after.run();
                        });
                    }, "add-channel").start();
                })
                .setNegativeButton(Ui.L("ਬੰਦ ਕਰੋ"), null).show();
    }
}
