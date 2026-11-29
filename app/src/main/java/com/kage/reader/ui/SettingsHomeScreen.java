package com.kage.reader.ui;

import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.kage.reader.MainActivity;

import java.util.ArrayList;
import java.util.List;

/** Settings tab: grouped cards of settings pages, with a search action in the header. */
public final class SettingsHomeScreen extends Screen {
    public SettingsHomeScreen(MainActivity activity) {
        super(activity);
    }

    @Override
    public boolean isTab() {
        return true;
    }

    @Override
    public View header() {
        return Ui.tabHeader(activity, "Settings",
                Ui.barIcon(activity, IconView.Kind.SEARCH, new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        activity.push(new SettingsSearchScreen(activity));
                    }
                }));
    }

    @Override
    protected View build() {
        ScrollView scroll = new ScrollView(activity);
        LinearLayout col = Ui.vertical(activity);
        col.setPadding(Ui.dp(activity, 16), Ui.dp(activity, 8), Ui.dp(activity, 16), Ui.dp(activity, 24));
        scroll.addView(col, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        List<SettingsIndex.Entry> home = new ArrayList<>();
        for (SettingsIndex.Entry e : SettingsIndex.all(activity)) if (e.onHome) home.add(e);

        // home order: Appearance, Reader, Sources | Downloads, Bookmarks, Privacy | About
        addGroup(col, "Make it yours", home.subList(0, 3));
        addGroup(col, "Your library", home.subList(3, 6));
        addGroup(col, "Yomi", home.subList(6, 7));
        return scroll;
    }

    private void addGroup(LinearLayout col, String label, List<SettingsIndex.Entry> entries) {
        TextView l = Ui.text(activity, label, 13, Ui.ACCENT, true);
        l.setPadding(Ui.dp(activity, 8), Ui.dp(activity, 16), 0, Ui.dp(activity, 8));
        col.addView(l);

        LinearLayout card = Ui.vertical(activity);
        card.setBackground(Ui.round(activity, Ui.PANEL, 20));
        card.setClipToOutline(true);
        for (int i = 0; i < entries.size(); i++) {
            SettingsIndex.Entry e = entries.get(i);
            if (i > 0) {
                View d = new View(activity);
                d.setBackgroundColor(Ui.DIVIDER);
                LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(activity, 1));
                dlp.leftMargin = Ui.dp(activity, 72);
                card.addView(d, dlp);
            }
            card.addView(SettingsIndex.row(activity, e, e.subtitle, false));
        }
        col.addView(card, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }
}
