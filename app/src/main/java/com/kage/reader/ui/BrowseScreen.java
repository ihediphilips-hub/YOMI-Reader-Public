package com.kage.reader.ui;

import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.PopupMenu;
import android.widget.TextView;
import android.widget.Toast;

import com.kage.reader.KageApp;
import com.kage.reader.MainActivity;
import com.kage.reader.core.Async;
import com.kage.reader.core.BrowsePrefs;
import com.kage.reader.core.PluginManager;
import com.kage.reader.core.SearchStore;
import com.kage.reader.sources.CancellationToken;
import com.kage.reader.sources.Capability;
import com.kage.reader.sources.MangaEntry;
import com.kage.reader.sources.MangaSource;
import com.kage.reader.sources.PageResult;
import com.kage.reader.sources.SourceException;
import com.kage.reader.sources.SourceInfo;
import com.kage.reader.sources.SourceStatus;
import com.kage.reader.sources.repo.PluginEntry;
import com.kage.reader.sources.repo.RepositoryStore;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;

/**
 * Browse tab. Two tabs: Sources (installed sources, grouped by language, with the last ones used on
 * top) and Plugins (sources installed from repositories, plus what the enabled repositories offer).
 * Search filters the visible tab, the toolbar button opens global search, and the overflow menu
 * holds Migrate, Repositories, Browse Settings and the shortcuts that used to sit on this page.
 */
public final class BrowseScreen extends Screen {
    private static final int TAB_SOURCES = 0, TAB_PLUGINS = 1;
    private static final int LAST_USED_LIMIT = 5;
    /** Remembered while the app runs so returning from a pushed screen keeps the same tab. */
    private static int lastTab = TAB_SOURCES;

    private int tab = lastTab;
    private String filter = "";
    private boolean refreshing;
    private boolean refreshedOnce;

    private final List<Row> rows = new ArrayList<>();
    private BaseAdapter adapter;
    private TextView tabSources, tabPlugins;
    private View indicatorSources, indicatorPlugins;

    private static final class Row {
        static final int HEADER = 0, SOURCE = 1, INSTALLED = 2, AVAILABLE = 3, NOTE = 4, ERROR = 5, LOADING = 6;
        final int type;
        String text;
        SourceInfo info;
        PluginEntry entry;
        PluginEntry update;
        boolean builtIn;
        Row(int type) { this.type = type; }
    }

    public BrowseScreen(MainActivity activity) {
        super(activity);
    }

    @Override
    public boolean isTab() {
        return true;
    }

    @Override
    public View header() {
        return null;
    }

    // ------------------------------------------------------------------ build

    @Override
    protected View build() {
        LinearLayout page = Ui.vertical(activity);
        page.setBackgroundColor(Ui.BG);

        // search bar: field, global search, overflow
        LinearLayout bar = Ui.horizontal(activity);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackground(Ui.round(activity, Ui.PANEL, 32));
        bar.setPadding(Ui.dp(activity, 20), 0, Ui.dp(activity, 4), 0);
        EditText input = new EditText(activity);
        input.setHint("Search sources and plugins");
        input.setHintTextColor(Ui.TEXT2);
        input.setTextColor(Ui.TEXT);
        input.setTextSize(16);
        input.setSingleLine(true);
        input.setBackground(null);
        input.setPadding(0, 0, Ui.dp(activity, 8), 0);
        input.setContentDescription("Search sources and plugins");
        input.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(Editable s) {
                filter = s.toString().trim().toLowerCase(Locale.ROOT);
                rebuild();
            }
        });
        bar.addView(input, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1));
        final IconView global = BrowseUi.iconAction(activity, IconView.Kind.SEARCH, "Global search", null);
        global.setKind(IconView.Kind.SEARCH);
        global.setColor(Ui.ACCENT);
        global.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { activity.push(new BrowseSearchScreen(activity, filter)); }
        });
        bar.addView(global);
        final IconView more = BrowseUi.iconAction(activity, IconView.Kind.MORE, "More options", null);
        more.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showMenu(more); }
        });
        bar.addView(more);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(activity, 56));
        blp.setMargins(Ui.dp(activity, 16), Ui.dp(activity, 12), Ui.dp(activity, 16), Ui.dp(activity, 8));
        page.addView(bar, blp);

        // tab strip
        LinearLayout tabs = Ui.horizontal(activity);
        tabSources = tabLabel("Sources", TAB_SOURCES);
        tabPlugins = tabLabel("Plugins", TAB_PLUGINS);
        indicatorSources = new View(activity);
        indicatorPlugins = new View(activity);
        tabs.addView(tabCell(tabSources, indicatorSources), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        tabs.addView(tabCell(tabPlugins, indicatorPlugins), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        page.addView(tabs);
        View rule = new View(activity);
        rule.setBackgroundColor(Ui.DIVIDER);
        page.addView(rule, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(activity, 1)));

        ListView list = new ListView(activity);
        list.setTag("browse-list");
        list.setDivider(null);
        list.setSelector(android.R.color.transparent);
        list.setClipToPadding(false);
        list.setPadding(0, 0, 0, Ui.dp(activity, 16));
        adapter = new RowAdapter();
        list.setAdapter(adapter);
        page.addView(list, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        PluginManager.get().loadCached();
        selectTab(tab);
        return page;
    }

    private TextView tabLabel(String label, final int which) {
        TextView t = Ui.text(activity, label, 14, Ui.TEXT2, true);
        t.setGravity(Gravity.CENTER);
        t.setMinHeight(Ui.dp(activity, 48));
        t.setBackground(Ui.interactive(activity, 0x00000000, 0));
        t.setContentDescription(label);
        t.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { selectTab(which); }
        });
        return t;
    }

    private View tabCell(TextView label, View indicator) {
        LinearLayout cell = Ui.vertical(activity);
        cell.addView(label, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        cell.addView(indicator, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(activity, 3)));
        return cell;
    }

    private void selectTab(int which) {
        tab = which;
        lastTab = which;
        tabSources.setTextColor(which == TAB_SOURCES ? Ui.TEXT : Ui.TEXT2);
        tabPlugins.setTextColor(which == TAB_PLUGINS ? Ui.TEXT : Ui.TEXT2);
        indicatorSources.setBackgroundColor(which == TAB_SOURCES ? Ui.ACCENT : 0x00000000);
        indicatorPlugins.setBackgroundColor(which == TAB_PLUGINS ? Ui.ACCENT : 0x00000000);
        rebuild();
        if (which == TAB_PLUGINS && !refreshedOnce) refreshPlugins();
    }

    @Override
    public void onResume() {
        if (adapter != null) rebuild();
    }

    // ------------------------------------------------------------------- menu

    private void showMenu(View anchor) {
        PopupMenu menu = new PopupMenu(activity, anchor);
        menu.getMenu().add(0, 1, 0, "Migrate");
        menu.getMenu().add(0, 2, 1, "Repositories");
        menu.getMenu().add(0, 3, 2, "Browse Settings");
        menu.getMenu().add(0, 4, 3, "Refresh plugins");
        menu.getMenu().add(0, 5, 4, "Bookmarks");
        menu.getMenu().add(0, 6, 5, "Downloads");
        menu.getMenu().add(0, 7, 6, "Random");
        menu.setOnMenuItemClickListener(new PopupMenu.OnMenuItemClickListener() {
            @Override
            public boolean onMenuItemClick(android.view.MenuItem item) {
                switch (item.getItemId()) {
                    case 1: activity.push(new MigrateScreen(activity)); return true;
                    case 2: activity.push(new RepositoriesScreen(activity)); return true;
                    case 3: activity.push(new BrowseSettingsScreen(activity)); return true;
                    case 4: selectTab(TAB_PLUGINS); refreshPlugins(); return true;
                    case 5: activity.push(new BookmarksScreen(activity)); return true;
                    case 6: activity.push(new DownloadsScreen(activity)); return true;
                    case 7: openRandom(); return true;
                    default: return false;
                }
            }
        });
        menu.show();
    }

    // ------------------------------------------------------------------- data

    private void refreshPlugins() {
        if (refreshing) return;
        refreshing = true;
        refreshedOnce = true;
        rebuild();
        Async.run(new Async.Work<Boolean>() {
            @Override public Boolean run() {
                PluginManager.get().refreshAll();
                return true;
            }
        }, new Async.Done<Boolean>() {
            @Override public void done(Boolean r, Exception e) {
                refreshing = false;
                if (usable()) rebuild();
            }
        });
    }

    private boolean matches(String name) {
        return filter.isEmpty() || name.toLowerCase(Locale.ROOT).contains(filter);
    }

    private void rebuild() {
        rows.clear();
        if (tab == TAB_SOURCES) buildSourceRows(); else buildPluginRows();
        adapter.notifyDataSetChanged();
    }

    private static final Comparator<SourceInfo> BY_NAME = new Comparator<SourceInfo>() {
        @Override public int compare(SourceInfo a, SourceInfo b) { return a.name.compareToIgnoreCase(b.name); }
    };

    /** Language groups: English first, other languages A-Z, various last. */
    private static final class LanguageOrder implements Comparator<String> {
        @Override public int compare(String a, String b) {
            if (a.equals(b)) return 0;
            if (a.equals("en")) return -1;
            if (b.equals("en")) return 1;
            if (a.isEmpty()) return 1;
            if (b.isEmpty()) return -1;
            return BrowseUi.languageName(a).compareToIgnoreCase(BrowseUi.languageName(b));
        }
    }

    private void buildSourceRows() {
        KageApp app = KageApp.get();
        BrowsePrefs prefs = app.browsePrefs();
        List<SourceInfo> working = new ArrayList<>();
        PluginManager pm = PluginManager.get();
        boolean hiddenBuiltIns = !prefs.showBuiltInSources();
        for (MangaSource s : app.registry().getWorking()) {
            if (pm.visible(s.getInfo().id)) working.add(s.getInfo());
        }

        // Last used: the sources the user opened most recently, whatever their language.
        List<SourceInfo> last = new ArrayList<>();
        for (String id : SearchStore.recentSources()) {
            SourceInfo i = app.registry().getInfo(id);
            if (i != null && pm.visible(id) && app.registry().statusOf(id) == SourceStatus.WORKING && matches(i.name)) last.add(i);
            if (last.size() >= LAST_USED_LIMIT) break;
        }
        if (!last.isEmpty()) {
            addHeader("Last used");
            for (SourceInfo i : last) addSource(i);
        }

        Map<String, List<SourceInfo>> groups = new TreeMap<>(new LanguageOrder());
        for (SourceInfo i : working) {
            String lang = i.language == null ? "" : i.language.toLowerCase(Locale.ROOT);
            if (!prefs.languageEnabled(lang) || !matches(i.name)) continue;
            List<SourceInfo> g = groups.get(lang);
            if (g == null) { g = new ArrayList<>(); groups.put(lang, g); }
            g.add(i);
        }
        for (Map.Entry<String, List<SourceInfo>> g : groups.entrySet()) {
            Collections.sort(g.getValue(), BY_NAME);
            addHeader(BrowseUi.languageName(g.getKey()));
            for (SourceInfo i : g.getValue()) addSource(i);
        }
        if (last.isEmpty() && groups.isEmpty()) {
            Row r = new Row(Row.NOTE);
            r.text = working.isEmpty() && hiddenBuiltIns
                    ? "No sources installed yet. Open the Plugins tab and tap the download icon next to a source to install it."
                    : working.isEmpty() ? "No sources are available."
                    : filter.isEmpty()
                    ? "No sources in the languages you selected. Turn languages on in Browse Settings."
                    : "No sources match \"" + filter + "\".";
            rows.add(r);
        }
    }

    private void addHeader(String text) {
        Row r = new Row(Row.HEADER);
        r.text = text;
        rows.add(r);
    }

    private void addSource(SourceInfo i) {
        Row r = new Row(Row.SOURCE);
        r.info = i;
        rows.add(r);
    }

    private void buildPluginRows() {
        PluginManager pm = PluginManager.get();
        BrowsePrefs prefs = KageApp.get().browsePrefs();
        List<RepositoryStore.Repo> repos = pm.repositories();

        if (refreshing) rows.add(new Row(Row.LOADING));
        for (RepositoryStore.Repo r : repos) {
            PluginManager.RepoState s = pm.state(r.url);
            if (r.enabled && s != null && s.error != null) {
                Row e = new Row(Row.ERROR);
                e.text = (s.name == null || s.name.isEmpty() ? r.url : s.name) + ": " + s.error
                        + (s.index != null ? " Showing the last saved list." : "");
                rows.add(e);
            }
        }

        // Installed plugins live in the Sources tab, so they are not listed here again.
        // The one exception is a plugin with a newer version waiting, so it can be updated.
        List<PluginEntry> installed = pm.installedEntries();
        Collections.sort(installed, new Comparator<PluginEntry>() {
            @Override public int compare(PluginEntry a, PluginEntry b) { return a.name.compareToIgnoreCase(b.name); }
        });
        boolean any = false;
        List<Row> updateRows = new ArrayList<>();
        for (PluginEntry e : installed) {
            PluginEntry newer = pm.updateFor(e.id);
            if (newer == null || !matches(e.name)) continue;
            Row r = new Row(Row.INSTALLED);
            r.entry = e;
            r.update = newer;
            updateRows.add(r);
        }
        if (!updateRows.isEmpty()) {
            addHeader("Updates available");
            rows.addAll(updateRows);
            any = true;
        }

        Map<String, List<PluginEntry>> groups = new TreeMap<>(new LanguageOrder());
        for (PluginEntry e : pm.available()) {
            if (pm.inSources(e.id)) continue;
            String lang = e.lang == null ? "" : e.lang;
            if (!prefs.languageEnabled(lang) || !matches(e.name)) continue;
            List<PluginEntry> g = groups.get(lang);
            if (g == null) { g = new ArrayList<>(); groups.put(lang, g); }
            g.add(e);
        }
        for (Map.Entry<String, List<PluginEntry>> g : groups.entrySet()) {
            Collections.sort(g.getValue(), new Comparator<PluginEntry>() {
                @Override public int compare(PluginEntry a, PluginEntry b) { return a.name.compareToIgnoreCase(b.name); }
            });
            addHeader(BrowseUi.languageName(g.getKey()));
            for (PluginEntry e : g.getValue()) {
                Row r = new Row(Row.AVAILABLE);
                r.entry = e;
                r.builtIn = PluginManager.isBundled(e.repoUrl);
                rows.add(r);
            }
            any = true;
        }
        if (!any && !refreshing) {
            Row r = new Row(Row.NOTE);
            if (repos.isEmpty()) r.text = "No repositories yet. Open the menu, choose Repositories and tap Add to add one.";
            else if (!filter.isEmpty()) r.text = "No plugins match \"" + filter + "\".";
            else r.text = "Nothing to show. The repositories you added offer no plugins in your selected languages, "
                    + "or they are switched off. Check Repositories and Browse Settings.";
            rows.add(r);
        }
    }

    // ------------------------------------------------------------------- rows

    private final class RowAdapter extends BaseAdapter {
        @Override public int getCount() { return rows.size(); }
        @Override public Object getItem(int i) { return rows.get(i); }
        @Override public long getItemId(int i) { return i; }
        @Override public boolean isEnabled(int position) { return false; }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            Row r = rows.get(position);
            switch (r.type) {
                case Row.HEADER: return BrowseUi.sectionHeader(activity, r.text);
                case Row.SOURCE: return sourceRow(r.info);
                case Row.INSTALLED: return installedRow(r);
                case Row.AVAILABLE: return availableRow(r);
                case Row.ERROR: {
                    TextView t = Ui.text(activity, r.text, 13, Ui.ERROR, false);
                    t.setPadding(Ui.dp(activity, 16), Ui.dp(activity, 12), Ui.dp(activity, 16), Ui.dp(activity, 4));
                    return t;
                }
                case Row.LOADING: {
                    LinearLayout l = Ui.horizontal(activity);
                    l.setGravity(Gravity.CENTER_VERTICAL);
                    l.setPadding(Ui.dp(activity, 16), Ui.dp(activity, 12), Ui.dp(activity, 16), Ui.dp(activity, 4));
                    l.addView(Ui.spinner(activity), new LinearLayout.LayoutParams(Ui.dp(activity, 20), Ui.dp(activity, 20)));
                    TextView t = Ui.text(activity, "Checking repositories...", 13, Ui.TEXT2, false);
                    t.setPadding(Ui.dp(activity, 12), 0, 0, 0);
                    l.addView(t);
                    return l;
                }
                default: return BrowseUi.message(activity, r.text);
            }
        }
    }

    private View sourceRow(final SourceInfo info) {
        final KageApp app = KageApp.get();
        final IconView pin = new IconView(activity, app.isEnabled(info.id) ? IconView.Kind.CHECK : IconView.Kind.PLUS, Ui.TEXT);
        int pad = Ui.dp(activity, 12);
        pin.setPadding(pad, pad, pad, pad);
        pin.setBackground(Ui.interactive(activity, 0x00000000, 24));
        pin.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(activity, 48), Ui.dp(activity, 48)));
        pin.setContentDescription(app.isEnabled(info.id)
                ? "Remove " + info.name + " from search and updates" : "Add " + info.name + " to search and updates");
        pin.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                boolean now = !app.isEnabled(info.id);
                app.setEnabled(info.id, now);
                Toast.makeText(activity, now ? info.name + " added to search and updates"
                        : info.name + " removed from search and updates", Toast.LENGTH_SHORT).show();
                rebuild();
            }
        });
        String sub = BrowseUi.languageName(info.language == null ? "" : info.language.toLowerCase(Locale.ROOT));
        TextView open = BrowseUi.textAction(activity, "Browse", new View.OnClickListener() {
            @Override public void onClick(View v) { openSource(info); }
        });
        LinearLayout row = BrowseUi.row(activity,
                BrowseUi.logo(activity, info.id, info.name, info.logoAsset, info.baseUrl, 48), info.name, sub, open, pin);
        row.setContentDescription(info.name);
        row.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { openSource(info); }
        });
        final PluginManager pm = PluginManager.get();
        if (pm.isPlugin(info.id) || pm.isInstalledBuiltIn(info.id)) {
            // Hold a source you installed to see its details or uninstall it.
            row.setOnLongClickListener(new View.OnLongClickListener() {
                @Override public boolean onLongClick(View v) {
                    if (pm.isPlugin(info.id)) {
                        activity.push(new PluginDetailsScreen(activity, info.id));
                    } else {
                        Ui.confirm(activity, "Uninstall " + info.name,
                                "Remove " + info.name + " from your sources? You can install it again from the Plugins tab.",
                                "Uninstall", new Runnable() {
                                    @Override public void run() {
                                        pm.uninstallBuiltIn(info.id);
                                        Toast.makeText(activity, info.name + " uninstalled", Toast.LENGTH_SHORT).show();
                                        if (usable()) rebuild();
                                    }
                                });
                    }
                    return true;
                }
            });
        }
        return row;
    }

    private void openSource(SourceInfo info) {
        activity.push(new CatalogScreen(activity, info.id, null));
    }

    private View installedRow(final Row r) {
        final PluginEntry e = r.entry;
        List<View> trailing = new ArrayList<>();
        if (r.update != null) {
            final PluginEntry newer = r.update;
            trailing.add(BrowseUi.textAction(activity, "Update", new View.OnClickListener() {
                @Override public void onClick(View v) { install(newer, true); }
            }));
        }
        trailing.add(BrowseUi.iconAction(activity, IconView.Kind.SETTINGS, "Details of " + e.name, new View.OnClickListener() {
            @Override public void onClick(View v) { activity.push(new PluginDetailsScreen(activity, e.id)); }
        }));
        String sub = BrowseUi.languageName(e.lang) + " · " + e.version
                + (r.update != null ? " · update " + r.update.version : "");
        LinearLayout row = BrowseUi.row(activity,
                BrowseUi.logo(activity, e.id, e.name, null, e.baseUrl(), 48), e.name, sub,
                trailing.toArray(new View[0]));
        row.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { activity.push(new PluginDetailsScreen(activity, e.id)); }
        });
        return row;
    }

    private View availableRow(final Row r) {
        final PluginEntry e = r.entry;
        List<View> trailing = new ArrayList<>();
        if (!r.builtIn) {
            // Plugins that come from a repository the user added also get the website (globe) icon.
            trailing.add(BrowseUi.iconAction(activity, IconView.Kind.GLOBE, "Open the website of " + e.name, new View.OnClickListener() {
                @Override public void onClick(View v) { BrowseUi.openWebsite(activity, e.site); }
            }));
        }
        trailing.add(BrowseUi.iconAction(activity, IconView.Kind.DOWNLOAD, "Install " + e.name, new View.OnClickListener() {
            @Override public void onClick(View v) { install(e, false); }
        }));
        String sub = BrowseUi.languageName(e.lang) + " · " + e.version;
        return BrowseUi.row(activity, BrowseUi.logo(activity, e.id, e.name, null, e.baseUrl(), 48), e.name, sub,
                trailing.toArray(new View[0]));
    }

    private void install(final PluginEntry entry, final boolean update) {
        Async.run(new Async.Work<Boolean>() {
            @Override public Boolean run() throws Exception {
                PluginManager.get().install(entry);
                return true;
            }
        }, new Async.Done<Boolean>() {
            @Override public void done(Boolean ok, Exception error) {
                if (error != null) {
                    Toast.makeText(activity, "Could not " + (update ? "update " : "install ") + entry.name + ": "
                            + error.getMessage(), Toast.LENGTH_LONG).show();
                } else {
                    Toast.makeText(activity, entry.name + (update ? " updated to " + entry.version : " installed"),
                            Toast.LENGTH_SHORT).show();
                }
                if (usable()) rebuild();
            }
        });
    }

    // ----------------------------------------------------------------- random

    private void openRandom() {
        // Random discovery must not depend on the user's pinned search/feed sources.
        final List<MangaSource> candidates = new ArrayList<>();
        for (MangaSource candidate : KageApp.get().registry().getWorking()) {
            SourceInfo info = candidate.getInfo();
            if (info.supports(Capability.POPULAR) && PluginManager.get().visible(info.id)
                    && !"UPSTREAM_BROKEN".equalsIgnoreCase(info.researchStatus)) {
                candidates.add(candidate);
            }
        }
        if (candidates.isEmpty()) {
            Ui.message(activity, "Random", "No eligible catalogue sources are currently registered.");
            return;
        }
        Collections.shuffle(candidates, new Random());
        Async.run(new Async.Work<MangaEntry>() {
            @Override public MangaEntry run() throws Exception {
                CancellationToken token = new CancellationToken();
                Exception lastError = null;
                // A failing or empty source is skipped instead of ending the Random action.
                int limit = Math.min(30, candidates.size());
                for (int i = 0; i < limit; i++) {
                    token.throwIfCancelled();
                    MangaSource source = candidates.get(i);
                    try {
                        PageResult<MangaEntry> result = source.getPopular(1, token);
                        if (result != null && !result.items.isEmpty()) {
                            return result.items.get(new Random().nextInt(result.items.size()));
                        }
                    } catch (Exception error) {
                        lastError = error;
                    }
                }
                if (lastError != null) throw lastError;
                throw SourceException.parse("No eligible source returned catalogue entries", null);
            }
        }, new Async.Done<MangaEntry>() {
            @Override public void done(MangaEntry result, Exception error) {
                if (!usable()) return;
                if (error != null) {
                    Ui.message(activity, "Random", "Yomi couldn't find a title from the available sources. Try again shortly.");
                } else if (result != null) {
                    activity.openDetails(result);
                }
            }
        });
    }
}
