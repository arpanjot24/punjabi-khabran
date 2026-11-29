package com.arpanjot.punjabinews;

import android.content.Context;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

/** Pull-down-to-refresh for a ListView, without AndroidX. Shows a Punjabi hint while pulling. */
public class PullRefreshLayout extends LinearLayout {
    public interface Listener { void onRefresh(); }

    private final TextView header;
    private final int slop, threshold, maxPull;
    private ListView list;
    private Listener listener;
    private float startY;
    private boolean dragging, refreshing;

    public PullRefreshLayout(Context c, AttributeSet a) {
        super(c, a);
        setOrientation(VERTICAL);
        float d = getResources().getDisplayMetrics().density;
        slop = ViewConfiguration.get(c).getScaledTouchSlop();
        threshold = (int) (64 * d);
        maxPull = (int) (100 * d);
        header = new TextView(c);
        header.setGravity(Gravity.CENTER);
        header.setTextSize(19);
        header.setTextColor(getContext().getColor(R.color.pull_text));
        header.setBackgroundColor(getContext().getColor(R.color.pull_bg));
        addView(header, 0, new LayoutParams(LayoutParams.MATCH_PARENT, 0));
    }

    @Override protected void onFinishInflate() {
        super.onFinishInflate();
        for (int i = 0; i < getChildCount(); i++) {
            View v = getChildAt(i);
            if (v instanceof ListView) list = (ListView) v;
        }
    }

    public void setListener(Listener l) { listener = l; }

    public boolean isRefreshing() { return refreshing; }

    public void setRefreshing(boolean on) {
        refreshing = on;
        header.setText(on ? R.string.refreshing : R.string.pull);
        setHeader(on ? (int) (threshold * 0.8f) : 0);
    }

    private void setHeader(int h) {
        LayoutParams lp = (LayoutParams) header.getLayoutParams();
        if (lp.height == h) return;
        lp.height = h;
        header.setLayoutParams(lp);
    }

    private boolean atTop() {
        if (list == null || list.getVisibility() != VISIBLE || list.getChildCount() == 0) return true;
        return list.getFirstVisiblePosition() == 0 && list.getChildAt(0).getTop() >= list.getPaddingTop();
    }

    @Override public boolean onInterceptTouchEvent(MotionEvent e) {
        if (refreshing) return false;
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                startY = e.getY();
                dragging = false;
                break;
            case MotionEvent.ACTION_MOVE:
                if (!dragging && e.getY() - startY > slop && atTop()) {
                    dragging = true;
                    startY = e.getY();
                }
                break;
            default: break;
        }
        return dragging;
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                startY = e.getY();
                return true;
            case MotionEvent.ACTION_MOVE:
                if (!dragging && !refreshing && e.getY() - startY > slop && atTop()) { dragging = true; startY = e.getY(); }
                if (dragging) {
                    int h = (int) Math.min(maxPull, Math.max(0, (e.getY() - startY) / 2f));
                    setHeader(h);
                    header.setText(h >= threshold ? R.string.release : R.string.pull);
                }
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (dragging) {
                    dragging = false;
                    if (header.getLayoutParams().height >= threshold && listener != null) {
                        setRefreshing(true);
                        listener.onRefresh();
                    } else {
                        setHeader(0);
                    }
                }
                return true;
            default:
                return true;
        }
    }
}
