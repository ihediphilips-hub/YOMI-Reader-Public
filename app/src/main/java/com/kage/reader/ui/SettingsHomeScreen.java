package com.kage.reader.ui;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

import com.kage.reader.KageApp;
import com.kage.reader.MainActivity;

import java.util.HashSet;
import java.util.Set;

/** Play Store-style expandable sections, using Yomi's existing preferences and destinations. */
public final class SettingsHomeScreen extends Screen {
    // Keep expanded sections during theme recreation; no preference/database migration.
    private static final Set<String> expanded = new HashSet<>();
    private interface Content { View build(); }

    public SettingsHomeScreen(MainActivity activity) { super(activity); }
    @Override public boolean isTab() { return true; }

    /** Large page title with back and search actions, matching the reference layout. */
    @Override public View header() {
        LinearLayout bar = Ui.horizontal(activity);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(Ui.dp(activity, 6), Ui.dp(activity, 4), Ui.dp(activity, 6), Ui.dp(activity, 4));
        IconView back = new IconView(activity, IconView.Kind.BACK, Ui.TEXT);
        back.setPadding(Ui.dp(activity, 14), Ui.dp(activity, 14), Ui.dp(activity, 14), Ui.dp(activity, 14));
        back.setBackground(Ui.interactive(activity, 0x00000000, 26));
        back.setContentDescription("Back");
        back.setOnClickListener(v -> activity.showTab(0));
        bar.addView(back, new LinearLayout.LayoutParams(Ui.dp(activity, 52), Ui.dp(activity, 52)));
        TextView title = Ui.text(activity, "Settings", 18, Ui.TEXT, false);
        title.setTextSize(Ui.TEXT_SCALE * 26);
        title.setPadding(Ui.dp(activity, 8), 0, 0, 0);
        title.setSingleLine(true);
        bar.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        bar.addView(Ui.barIcon(activity, IconView.Kind.SEARCH,
                v -> activity.push(new SettingsSearchScreen(activity))));
        LinearLayout wrapper = Ui.vertical(activity);
        wrapper.addView(bar, new LinearLayout.LayoutParams(-1, -2));
        wrapper.addView(Ui.spacer(activity, 4));
        return wrapper;
    }

    @Override protected View build() {
        ScrollView scroll = new ScrollView(activity);
        scroll.setFillViewport(true);
        LinearLayout col = Ui.vertical(activity);
        col.setPadding(0, Ui.dp(activity, 8), 0, Ui.dp(activity, 24));
        scroll.addView(col, new ViewGroup.LayoutParams(-1, -2));
        addSection(col, "General", "Appearance, theme and navigation",
                () -> new AppearanceScreen(activity, true).build());
        addSection(col, "Reader", "Reading mode, controls and screen", () -> {
            ScrollView reader = (ScrollView) ReaderSettingsView.build(activity, null);
            View body = reader.getChildAt(0);
            reader.removeView(body);
            return body;
        });
        addSection(col, "Network preferences", "Sources, downloads and storage", () -> {
            LinearLayout body = Ui.vertical(activity);
            body.addView(sourceAutoUpdateRow(activity));
            addDestination(body, "Sources", "Choose which sources are used", () -> activity.push(new SourceListScreen(activity)));
            addDestination(body, "Downloads", "Chapter ZIPs, queue, storage and offline reading", () -> activity.push(new DownloadsScreen(activity)));
            return body;
        });
        addSection(col,"Notifications","Favourite updates, downloads and plugin updates",()->{
            LinearLayout body=Ui.vertical(activity);addDestination(body,"Notifications","Control all phone notifications and view plugin update status",()->activity.push(new NotificationSettingsScreen(activity)));return body;
        });
        addSection(col, "Library and privacy", "Bookmarks and reading history", () -> {
            LinearLayout body = Ui.vertical(activity);
            addDestination(body, "Bookmarks", "Saved reading spots", () -> activity.push(new BookmarksScreen(activity)));
            LinearLayout row = Ui.horizontal(activity);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setMinimumHeight(Ui.dp(activity, 80));
            row.setPadding(Ui.dp(activity, 24), Ui.dp(activity, 12), Ui.dp(activity, 24), Ui.dp(activity, 12));
            row.setBackground(Ui.interactive(activity, 0x00000000, 0));
            row.addView(textBlock("Incognito mode", "Pauses reading history"), new LinearLayout.LayoutParams(0, -2, 1));
            Switch toggle = Ui.toggle(activity, KageApp.get().prefs().incognito(),
                    (button, checked) -> KageApp.get().prefs().setIncognito(checked));
            row.addView(toggle);
            row.setOnClickListener(v -> toggle.toggle());
            body.addView(row);
            return body;
        });
        addSection(col, "About", "Yomi and build version", () -> {
            LinearLayout body = Ui.vertical(activity);
            addDestination(body, "Yomi", "A manga reader built around sources you choose.",
                    () -> Ui.message(activity, "Yomi", "Version " + SettingsIndex.versionName(activity)
                            + "\n\nA manga reader built around sources you choose."));
            View version = textBlock("Build version", SettingsIndex.versionName(activity));
            version.setPadding(Ui.dp(activity, 24), Ui.dp(activity, 14), Ui.dp(activity, 24), Ui.dp(activity, 20));
            body.addView(version);
            return body;
        });
        return scroll;
    }

    public static View sourceAutoUpdateRow(MainActivity activity){
        LinearLayout row=Ui.horizontal(activity);row.setGravity(Gravity.CENTER_VERTICAL);row.setMinimumHeight(Ui.dp(activity,80));
        row.setPadding(Ui.dp(activity,24),Ui.dp(activity,12),Ui.dp(activity,24),Ui.dp(activity,12));
        row.setBackground(Ui.interactive(activity,0x00000000,0));row.setTag("Source auto update");
        LinearLayout text=Ui.vertical(activity);text.addView(Ui.text(activity,"Source auto update",16,Ui.TEXT,false));
        TextView hint=Ui.text(activity,"Update built-in sources through matching trusted plugins, then keep plugins updated, one at a time.",13,Ui.TEXT2,false);
        hint.setPadding(0,Ui.dp(activity,4),Ui.dp(activity,12),0);text.addView(hint);row.addView(text,new LinearLayout.LayoutParams(0,-2,1));
        Switch toggle=Ui.toggle(activity,KageApp.get().browsePrefs().sourceAutoUpdate()&&KageApp.get().browsePrefs().autoReplaceBuiltins(),null);
        toggle.setOnCheckedChangeListener((button,on)->{
            if(Boolean.TRUE.equals(button.getTag()))return;
            if(on){button.setTag(true);button.setChecked(false);button.setTag(null);
                Ui.confirm(activity,"Auto-update sources","Automatically replace your built-in sources with matching trusted plugins from enabled repositories, one after another? Plugins run inside Yomi and can access app data. Initial APK replacements use the trusted Keiyoushi signing key. Unrelated sources will not be installed.","Enable",()->{
                    com.kage.reader.core.AppNotifications.requestPermission(activity);KageApp.get().browsePrefs().consentToBuiltinUpdates();
                    button.setTag(true);button.setChecked(true);button.setTag(null);KageApp.get().browsePrefs().setSourceAutoUpdate(true);Ui.notice(activity,"Source auto update enabled");
                });
            }else{KageApp.get().browsePrefs().setSourceAutoUpdate(false);Ui.notice(activity,"Source auto update disabled");}
        });
        row.addView(toggle);row.setOnClickListener(v->toggle.toggle());return row;
    }
    private LinearLayout textBlock(String title, String subtitle) {
        LinearLayout text = Ui.vertical(activity);
        text.addView(Ui.text(activity, title, 16, Ui.TEXT, false));
        TextView sub = Ui.text(activity, subtitle, 14, Ui.TEXT2, false);
        sub.setPadding(0, Ui.dp(activity, 4), Ui.dp(activity, 12), 0);
        text.addView(sub);
        return text;
    }

    private void addDestination(LinearLayout body, String title, String subtitle, Runnable open) {
        LinearLayout row = textBlock(title, subtitle);
        row.setMinimumHeight(Ui.dp(activity, 76));
        row.setPadding(Ui.dp(activity, 24), Ui.dp(activity, 16), Ui.dp(activity, 24), Ui.dp(activity, 16));
        row.setBackground(Ui.interactive(activity, 0x00000000, 0));
        row.setOnClickListener(v -> open.run());
        View divider = new View(activity);
        divider.setBackgroundColor(Ui.DIVIDER);
        LinearLayout.LayoutParams line = new LinearLayout.LayoutParams(-1, Math.max(1, Ui.dp(activity, 1)));
        line.leftMargin = line.rightMargin = Ui.dp(activity, 24);
        if (body.getChildCount() > 0) body.addView(divider, line);
        body.addView(row, new LinearLayout.LayoutParams(-1, -2));
    }

    private void addSection(LinearLayout col, String title, String subtitle, Content content) {
        LinearLayout header = Ui.horizontal(activity);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setMinimumHeight(Ui.dp(activity, 92));
        header.setPadding(Ui.dp(activity, 24), Ui.dp(activity, 18), Ui.dp(activity, 24), Ui.dp(activity, 18));
        header.setBackground(Ui.interactive(activity, 0x00000000, 0));
        header.setTag("settings_section_" + title);
        header.addView(textBlock(title, subtitle), new LinearLayout.LayoutParams(0, -2, 1));
        IconView chevron = new IconView(activity, IconView.Kind.CHEVRON_DOWN, Ui.TEXT2);
        header.addView(chevron, new LinearLayout.LayoutParams(Ui.dp(activity, 22), Ui.dp(activity, 22)));
        LinearLayout body = Ui.vertical(activity);
        body.setTag("settings_content_" + title);
        body.setVisibility(View.GONE);
        Runnable update = () -> {
            boolean open = expanded.contains(title);
            if (open && body.getChildCount() == 0) body.addView(content.build(), new LinearLayout.LayoutParams(-1, -2));
            body.setVisibility(open ? View.VISIBLE : View.GONE);
            chevron.setRotation(open ? 180f : 0f);
            header.setContentDescription(title + ", " + subtitle + ", " + (open ? "expanded" : "collapsed"));
            if (android.os.Build.VERSION.SDK_INT >= 30) header.setStateDescription(open ? "Expanded" : "Collapsed");
        };
        header.setOnClickListener(v -> {
            if (!expanded.remove(title)) expanded.add(title);
            update.run();
        });
        col.addView(header, new LinearLayout.LayoutParams(-1, -2));
        col.addView(body, new LinearLayout.LayoutParams(-1, -2));
        View divider = new View(activity);
        divider.setBackgroundColor(Ui.DIVIDER);
        col.addView(divider, new LinearLayout.LayoutParams(-1, Math.max(1, Ui.dp(activity, 1))));
        update.run();
    }
}
