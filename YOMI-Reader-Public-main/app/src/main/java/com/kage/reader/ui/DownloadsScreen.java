package com.kage.reader.ui;

import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

import com.kage.reader.MainActivity;

/** Placeholder that says honestly that offline downloads are not implemented yet. */
public final class DownloadsScreen extends Screen {
    public DownloadsScreen(MainActivity activity) {
        super(activity);
    }

    @Override
    protected View build() {
        LinearLayout page = Ui.vertical(activity);
        page.addView(Ui.topBar(activity, "Downloads", new Runnable() {
            @Override
            public void run() {
                activity.pop();
            }
        }));
        FrameLayout f = new FrameLayout(activity);
        f.addView(Ui.emptyState(activity, IconView.Kind.DOWNLOAD, "Offline downloads",
                "Offline downloads are not implemented yet. The storage tables exist, but this version "
                        + "does not download chapters."), Ui.center());
        page.addView(f, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        return page;
    }
}
