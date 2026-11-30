package com.kage.reader.ui;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CompoundButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.kage.reader.KageApp;
import com.kage.reader.MainActivity;
import com.kage.reader.core.BrowsePrefs;
import com.kage.reader.core.PluginManager;
import com.kage.reader.sources.MangaSource;
import com.kage.reader.sources.repo.PluginEntry;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;

/** Browse-only settings: global search concurrency and which languages are listed. */
public final class BrowseSettingsScreen extends Screen {
    private TextView concurrentValue;

    public BrowseSettingsScreen(MainActivity activity) {
        super(activity);
    }

    @Override
    protected View build() {
        final BrowsePrefs prefs = KageApp.get().browsePrefs();
        LinearLayout page = Ui.vertical(activity);
        page.setBackgroundColor(Ui.BG);
        page.addView(Ui.topBar(activity, "Browse Settings", new Runnable() {
            @Override public void run() { activity.pop(); }
        }));
        LinearLayout body = Ui.vertical(activity);
        body.setPadding(0, 0, 0, Ui.dp(activity, 24));

        body.addView(BrowseUi.sectionHeader(activity, "Sources"));
        LinearLayout builtIn = Ui.horizontal(activity);
        builtIn.setGravity(Gravity.CENTER_VERTICAL);
        builtIn.setMinimumHeight(Ui.dp(activity, 64));
        builtIn.setPadding(Ui.dp(activity, 16), Ui.dp(activity, 6), Ui.dp(activity, 16), Ui.dp(activity, 6));
        LinearLayout builtInText = Ui.vertical(activity);
        builtInText.addView(Ui.text(activity, "Show built-in sources", 16, Ui.TEXT, false));
        builtInText.addView(Ui.text(activity, "Off: Browse and global search list only sources you installed as plugins. "
                + "Nothing is deleted; Library, history and pins are unaffected.", 12, Ui.TEXT2, false));
        builtIn.addView(builtInText, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        builtIn.addView(Ui.toggle(activity, prefs.showBuiltInSources(), new CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(CompoundButton b, boolean on) {
                KageApp.get().browsePrefs().setShowBuiltInSources(on);
            }
        }));
        body.addView(builtIn);

        body.addView(BrowseUi.sectionHeader(activity, "Global search"));
        LinearLayout concurrent = Ui.vertical(activity);
        concurrent.setPadding(Ui.dp(activity, 16), Ui.dp(activity, 10), Ui.dp(activity, 16), Ui.dp(activity, 10));
        concurrent.setBackground(Ui.interactive(activity, 0x00000000, 0));
        concurrent.addView(Ui.text(activity, "Concurrent Source Searches", 16, Ui.TEXT, false));
        concurrentValue = Ui.text(activity, String.valueOf(prefs.concurrentSearches()), 13, Ui.TEXT2, false);
        concurrent.addView(concurrentValue);
        concurrent.setContentDescription("Concurrent source searches");
        concurrent.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { chooseConcurrency(); }
        });
        body.addView(concurrent);

        body.addView(BrowseUi.sectionHeader(activity, "Languages"));
        TextView hint = Ui.text(activity, "Sources and plugins in languages that are switched off are hidden from Browse and global search.",
                12, Ui.TEXT2, false);
        hint.setPadding(Ui.dp(activity, 16), 0, Ui.dp(activity, 16), Ui.dp(activity, 6));
        body.addView(hint);
        for (final String code : languageCodes()) {
            LinearLayout row = Ui.horizontal(activity);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setMinimumHeight(Ui.dp(activity, 56));
            row.setPadding(Ui.dp(activity, 16), 0, Ui.dp(activity, 16), 0);
            TextView name = Ui.text(activity, BrowseUi.languageName(code), 16, Ui.TEXT, false);
            row.addView(name, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            row.addView(Ui.toggle(activity, prefs.languageEnabled(code), new CompoundButton.OnCheckedChangeListener() {
                @Override public void onCheckedChanged(CompoundButton b, boolean on) {
                    KageApp.get().browsePrefs().setLanguageEnabled(code, on);
                }
            }));
            body.addView(row);
        }
        ScrollView scroll = new ScrollView(activity);
        scroll.addView(body);
        page.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        return page;
    }

    /** Every language that really occurs in a source or in a repository entry, plus the ones already on. */
    private static java.util.List<String> languageCodes() {
        Set<String> codes = new TreeSet<>();
        codes.add("en");
        for (MangaSource s : KageApp.get().registry().getWorking()) {
            if (!PluginManager.get().visible(s.getInfo().id)) continue;
            String l = s.getInfo().language;
            codes.add(l == null ? "" : l.toLowerCase(Locale.ROOT));
        }
        for (PluginEntry e : PluginManager.get().available()) codes.add(e.lang == null ? "" : e.lang);
        codes.addAll(KageApp.get().browsePrefs().languages());
        final java.util.List<String> list = new ArrayList<>(codes);
        Collections.sort(list, new Comparator<String>() {
            @Override public int compare(String a, String b) {
                if (a.equals(b)) return 0;
                if (a.isEmpty()) return 1;
                if (b.isEmpty()) return -1;
                return BrowseUi.languageName(a).compareToIgnoreCase(BrowseUi.languageName(b));
            }
        });
        return list;
    }

    private void chooseConcurrency() {
        final BrowsePrefs prefs = KageApp.get().browsePrefs();
        final String[] labels = new String[BrowsePrefs.MAX_CONCURRENT - BrowsePrefs.MIN_CONCURRENT + 1];
        for (int i = 0; i < labels.length; i++) labels[i] = String.valueOf(BrowsePrefs.MIN_CONCURRENT + i);
        Ui.dialog(activity).setTitle("Concurrent Source Searches")
                .setSingleChoiceItems(labels, prefs.concurrentSearches() - BrowsePrefs.MIN_CONCURRENT,
                        new android.content.DialogInterface.OnClickListener() {
                            @Override public void onClick(android.content.DialogInterface d, int which) {
                                prefs.setConcurrentSearches(BrowsePrefs.MIN_CONCURRENT + which);
                                concurrentValue.setText(String.valueOf(prefs.concurrentSearches()));
                                d.dismiss();
                            }
                        }).setNegativeButton("Cancel", null).show();
    }
}
