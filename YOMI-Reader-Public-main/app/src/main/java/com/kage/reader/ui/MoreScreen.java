package com.kage.reader.ui;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CompoundButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

import com.kage.reader.KageApp;
import com.kage.reader.MainActivity;

/** More tab: reading switches, shortcuts (downloads, bookmarks, source catalog) and settings. */
public final class MoreScreen extends Screen {
    public MoreScreen(MainActivity activity) {
        super(activity);
    }

    @Override
    public boolean isTab() {
        return true;
    }

    @Override
    public View header() { return Ui.tabHeader(activity, "More"); }

    @Override
    protected View build() {
        ScrollView scroll = new ScrollView(activity);
        LinearLayout col = Ui.vertical(activity);
        col.setPadding(Ui.dp(activity, 12), Ui.dp(activity, 12), Ui.dp(activity, 12), Ui.dp(activity, 24));
        scroll.addView(col, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // Downloads are not implemented yet, so this switch is shown but disabled.
        Switch downloaded = Ui.toggle(activity, false, null);
        downloaded.setEnabled(false);
        View downloadedRow = row(IconView.Kind.DOWNLOAD, "Downloaded only",
                "Available once offline downloads are added", downloaded, null);
        downloadedRow.setAlpha(0.55f);
        col.addView(downloadedRow);

        Switch incognito = Ui.toggle(activity, KageApp.get().prefs().incognito(),
                new CompoundButton.OnCheckedChangeListener() {
                    @Override
                    public void onCheckedChanged(CompoundButton b, boolean checked) {
                        KageApp.get().prefs().setIncognito(checked);
                    }
                });
        col.addView(row(IconView.Kind.GHOST, "Incognito mode", "Pauses reading history", incognito, null));

        col.addView(divider());
        col.addView(row(IconView.Kind.DOWNLOAD, "Download queue", null, null, new Runnable() {
            @Override
            public void run() {
                activity.push(new DownloadsScreen(activity));
            }
        }));
        col.addView(row(IconView.Kind.BOOKMARK, "Bookmarks", null, null, new Runnable() {
            @Override
            public void run() {
                activity.push(new BookmarksScreen(activity));
            }
        }));
        col.addView(row(IconView.Kind.LIST, "Source catalog", "Pin sources to search and updates", null,
                new Runnable() {
                    @Override
                    public void run() {
                        activity.push(new SourceListScreen(activity));
                    }
                }));

        col.addView(divider());
        col.addView(row(IconView.Kind.SETTINGS, "Settings", "Appearance and reader defaults", null,
                new Runnable() {
                    @Override
                    public void run() {
                        activity.push(new SettingsScreen(activity));
                    }
                }));
        col.addView(row(IconView.Kind.INFO, "About Yomi", versionName(), null, new Runnable() {
            @Override
            public void run() {
                Ui.message(activity, "Yomi", "Version " + versionName()
                        + "\n\nA manga reader built around sources you choose.");
            }
        }));
        return scroll;
    }

    private String versionName() {
        try {
            return activity.getPackageManager().getPackageInfo(activity.getPackageName(), 0).versionName;
        } catch (Exception e) {
            return "";
        }
    }

    private View divider() {
        View v = new View(activity);
        v.setBackgroundColor(Ui.DIVIDER);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(activity, 1));
        lp.setMargins(Ui.dp(activity, 8), Ui.dp(activity, 8), Ui.dp(activity, 8), Ui.dp(activity, 8));
        v.setLayoutParams(lp);
        return v;
    }

    private View row(IconView.Kind icon, String title, String subtitle, View trailing, final Runnable onClick) {
        LinearLayout r = Ui.horizontal(activity);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setMinimumHeight(Ui.dp(activity, 64));
        r.setBackground(Ui.interactive(activity, 0x00000000, 16));
        r.setPadding(Ui.dp(activity, 8), Ui.dp(activity, 8), Ui.dp(activity, 8), Ui.dp(activity, 8));
        r.addView(new IconView(activity, icon, Ui.TEXT),
                new LinearLayout.LayoutParams(Ui.dp(activity, 24), Ui.dp(activity, 24)));
        LinearLayout text = Ui.vertical(activity);
        text.setPadding(Ui.dp(activity, 16), 0, Ui.dp(activity, 8), 0);
        text.addView(Ui.text(activity, title, 16, Ui.TEXT, true));
        if (subtitle != null && !subtitle.isEmpty()) {
            TextView s = Ui.text(activity, subtitle, 13, Ui.TEXT2, false);
            s.setPadding(0, Ui.dp(activity, 2), 0, 0);
            text.addView(s);
        }
        r.addView(text, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        if (trailing != null) r.addView(trailing);
        if (onClick != null) {
            r.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    onClick.run();
                }
            });
        }
        return r;
    }
}
