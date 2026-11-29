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

    /** Called whenever the screen becomes visible again (including after the reader closes). */
    public void onResume() {}

    public void onDestroy() {
        alive = false;
    }

    protected final boolean usable() {
        return alive && !activity.isFinishing() && !activity.isDestroyed();
    }
}
