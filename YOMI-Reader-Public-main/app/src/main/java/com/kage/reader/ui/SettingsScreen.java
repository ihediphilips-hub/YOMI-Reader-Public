package com.kage.reader.ui;

import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;

import com.kage.reader.MainActivity;

/** Reader settings. The same list is also opened from the reader's own menu. */
public final class SettingsScreen extends Screen {
    public SettingsScreen(MainActivity activity) {
        super(activity);
    }

    @Override
    protected View build() {
        LinearLayout page = Ui.vertical(activity);
        page.addView(Ui.topBar(activity, "Reader settings", new Runnable() {
            @Override
            public void run() {
                activity.pop();
            }
        }));
        page.addView(ReaderSettingsView.build(activity, null),
                new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        return page;
    }
}
