package com.kage.reader.ui;

import android.view.View;

import com.kage.reader.MainActivity;

/** A screen hosted by MainActivity. Built once, kept on the back stack, refreshed on resume. */
public abstract class Screen {
    protected final MainActivity activity;
    private View view;
    protected boolean alive = true;

    protected Screen(MainActivity activity) {
        this.activity = activity;
    }

    protected abstract View build();

    public final View getView() {
        if (view == null) view = build();
        return view;
    }

    /** Tab screens get the Yomi header and the bottom navigation. */
    public boolean isTab() {
        return false;
    }

    /** Top bar shown above a tab screen (title and actions). Null means no bar. */
    public View header() {
        return null;
    }

    /**
     * True for pages that paint behind the status and navigation bars (the details page). The shell then
     * leaves the system-bar padding to the page, which receives the sizes through onSystemInsets.
     */
    public boolean drawsBehindSystemBars() {
        return false;
    }

    /** Status bar height (top) and gesture/navigation bar height (bottom) in pixels. */
    public void onSystemInsets(int top, int bottom) {}

    /** Called whenever the screen becomes visible again (including after the reader closes). */
    public void onResume() {}

    public void onDestroy() {
        alive = false;
    }

    protected final boolean usable() {
        return alive && !activity.isFinishing() && !activity.isDestroyed();
    }
}
