package com.kage.reader.ui;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.kage.reader.MainActivity;

import java.util.ArrayList;
import java.util.List;

/** One list of every setting: feeds both the Settings home page and the settings search page. */
final class SettingsIndex {
    private SettingsIndex() {}

    static final class Entry {
        final String title;
        final String subtitle;   // shown on the home page
        final String section;    // shown under the title in search results
        final String keywords;   // extra words that also match in search
        final IconView.Kind icon;
        final Runnable open;
        final boolean onHome;

        Entry(String title, String subtitle, String section, String keywords, IconView.Kind icon,
              boolean onHome, Runnable open) {
            this.title = title;
            this.subtitle = subtitle;
            this.section = section;
            this.keywords = keywords;
            this.icon = icon;
            this.onHome = onHome;
            this.open = open;
        }

        boolean matches(String q) {
            String s = (title + " " + section + " " + keywords).toLowerCase(java.util.Locale.ROOT);
            return s.contains(q);
        }
    }

    static String versionName(MainActivity a) {
        try {
            return a.getPackageManager().getPackageInfo(a.getPackageName(), 0).versionName;
        } catch (Exception e) {
            return "";
        }
    }

    static List<Entry> all(final MainActivity a) {
        List<Entry> list = new ArrayList<>();
        final Runnable appearance = new Runnable() {
            @Override public void run() { a.push(new AppearanceScreen(a)); }
        };
        final Runnable reader = new Runnable() {
            @Override public void run() { a.push(new SettingsScreen(a)); }
        };
        final Runnable sources = new Runnable() {
            @Override public void run() { a.push(new SourceListScreen(a)); }
        };
        final Runnable privacy = new Runnable() {
            @Override public void run() { a.push(new PrivacyScreen(a)); }
        };

        list.add(new Entry("Appearance", "Colours, text size, covers, navigation", "Settings",
                "look style dark light", IconView.Kind.SETTINGS, true, appearance));
        list.add(new Entry("Reader", "Reading mode, controls, screen, loading", "Settings",
                "reading read pages webtoon manhwa", IconView.Kind.BOOKMARK, true, reader));
        list.add(new Entry("Sources", "Choose which sources are used", "Settings",
                "source catalog pin search updates", IconView.Kind.LIST, true, sources));
        list.add(new Entry("Downloads", "Chapter ZIPs, storage and offline reading", "Settings",
                "download queue offline", IconView.Kind.DOWNLOAD, true, new Runnable() {
                    @Override public void run() { a.push(new DownloadsScreen(a)); }
                }));
        list.add(new Entry("Bookmarks", "Saved reading spots", "Settings",
                "bookmark saved page", IconView.Kind.BOOKMARK, true, new Runnable() {
                    @Override public void run() { a.push(new BookmarksScreen(a)); }
                }));
        list.add(new Entry("Privacy", "Incognito mode and reading history", "Settings",
                "history private", IconView.Kind.GHOST, true, privacy));
        list.add(new Entry("About Yomi", "Version " + versionName(a), "Settings",
                "version info", IconView.Kind.INFO, true, new Runnable() {
                    @Override public void run() {
                        Ui.message(a, "Yomi", "Version " + versionName(a)
                                + "\n\nA manga reader built around sources you choose.");
                    }
                }));

        list.add(new Entry("Source auto update",null,"Network preferences","automatic plugin extension update background",IconView.Kind.DOWNLOAD,false,()->a.push(new BrowseSettingsScreen(a))));
        list.add(new Entry("Notifications","All app alerts and phone notification permission","Settings","notify notification favourite favorite download plugin update sound",IconView.Kind.INFO,false,()->a.push(new NotificationSettingsScreen(a))));
        for(String name:new String[]{"All notifications","Favourite updates","Plugin updates","Phone notification permission"})list.add(new Entry(name,null,"Notifications","notification alert updates",IconView.Kind.INFO,false,()->a.push(new NotificationSettingsScreen(a))));
        // Individual options, so search can jump straight to the page that holds them.
        String[][] appearanceItems = {
                {"Colour scheme", "accent color rose ocean forest violet amber dynamic"},
                {"Theme", "dark light system mode"},
                {"Pure black", "amoled black dark battery"},
                {"Text size", "font bigger smaller large small zoom"},
                {"Cover corners", "rounded square shape radius"},
                {"Covers per row", "columns grid size library updates history"},
                {"Open the app on", "start tab home launch library updates history browse"},
                {"Tab labels", "navigation bar names text"},
                {"Updates dot", "red dot notification new chapters"},
                {"Confirm before exit", "back twice leave close"},
                {"Collapse long descriptions", "details synopsis summary text lines"}};
        for (String[] it : appearanceItems) {
            list.add(new Entry(it[0], null, "Appearance", it[1], IconView.Kind.SETTINGS, false, appearance));
        }
        String[][] readerItems = {
                {"Default reading mode", "vertical paged scroll webtoon strip left right rtl ltr direction"},
                {"Detect long strips", "webtoon manhwa automatic tall"},
                {"Page fit", "fit screen original size zoom scale"},
                {"Tap screen edges to turn pages", "tap zones touch next previous"},
                {"Swap the tap sides", "invert flip left right"},
                {"Volume keys turn pages", "hardware buttons volume"},
                {"Swap the volume keys", "invert volume reverse"},
                {"Full screen", "hide status bar navigation immersive"},
                {"Keep the screen on", "awake sleep timeout"},
                {"Orientation", "rotate portrait landscape"},
                {"Page background", "black white grey gray colour"},
                {"Page number badge", "page counter corner"},
                {"Preload pages", "prefetch cache ahead loading"},
                {"Auto scroll speed", "automatic scrolling slow fast"}};
        for (String[] it : readerItems) {
            list.add(new Entry(it[0], null, "Reader", it[1], IconView.Kind.BOOKMARK, false, reader));
        }
        final Runnable downloads = () -> a.push(new DownloadsScreen(a));
        list.add(new Entry("Storage", null, "Downloads", "folder zip storage Android data", IconView.Kind.STORAGE, false, downloads));
        list.add(new Entry("Start downloads immediately", null, "Downloads", "queue pause start", IconView.Kind.DOWNLOAD, false, downloads));
        list.add(new Entry("Source catalog", null, "Sources", "pin sources search updates",
                IconView.Kind.LIST, false, sources));
        list.add(new Entry("Incognito mode", null, "Privacy", "pause reading history private",
                IconView.Kind.GHOST, false, privacy));
        return list;
    }

    /** A tappable row: tinted icon tile, title, optional second line and an optional chevron. */
    static View row(MainActivity a, Entry e, String secondLine, boolean chevron) {
        LinearLayout r = Ui.horizontal(a);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setMinimumHeight(Ui.dp(a, 68));
        r.setBackground(Ui.interactive(a, 0x00000000, 0));
        r.setPadding(Ui.dp(a, 16), Ui.dp(a, 10), Ui.dp(a, 12), Ui.dp(a, 10));

        LinearLayout tile = new LinearLayout(a);
        tile.setGravity(Gravity.CENTER);
        tile.setBackground(Ui.round(a, (Ui.CONTROL & 0x00FFFFFF) | (0x2E << 24), 12));
        tile.addView(new IconView(a, e.icon, Ui.ACCENT),
                new LinearLayout.LayoutParams(Ui.dp(a, 22), Ui.dp(a, 22)));
        r.addView(tile, new LinearLayout.LayoutParams(Ui.dp(a, 40), Ui.dp(a, 40)));

        LinearLayout text = Ui.vertical(a);
        text.setPadding(Ui.dp(a, 16), 0, Ui.dp(a, 8), 0);
        text.addView(Ui.text(a, e.title, 16, Ui.TEXT, true));
        if (secondLine != null && !secondLine.isEmpty()) {
            TextView s = Ui.text(a, secondLine, 13, Ui.TEXT2, false);
            s.setPadding(0, Ui.dp(a, 2), 0, 0);
            text.addView(s);
        }
        r.addView(text, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        if (chevron) {
            r.addView(new IconView(a, IconView.Kind.NEXT, Ui.TEXT2),
                    new LinearLayout.LayoutParams(Ui.dp(a, 20), Ui.dp(a, 20)));
        }
        final Runnable open = e.open;
        r.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { open.run(); }
        });
        return r;
    }
}
