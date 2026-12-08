package com.kage.reader.ui;

import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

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
    /** False until the source/plugin set-up has finished on its background thread. */
    private boolean ready;

    private final List<Row> rows = new ArrayList<>();
    private BaseAdapter adapter;
    private boolean listScrolling;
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

        // search bar: same pill as Library/History (search icon first, three dots last); opens the search page
        LinearLayout bar = Ui.horizontal(activity);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackground(Ui.searchField(activity));
        bar.setPadding(Ui.dp(activity, 20), 0, Ui.dp(activity, 6), 0);
        bar.setContentDescription("Search manga");
        bar.addView(new IconView(activity, IconView.Kind.SEARCH, Ui.TEXT2),
                new LinearLayout.LayoutParams(Ui.dp(activity, 22), Ui.dp(activity, 22)));
        TextView hint = Ui.text(activity, "Search manga", 16, Ui.TEXT2, false);
        hint.setSingleLine(true);
        hint.setEllipsize(android.text.TextUtils.TruncateAt.END);
        hint.setPadding(Ui.dp(activity, 18), 0, 0, 0);
        bar.addView(hint, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        bar.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { activity.openSearch(SearchScreen.Mode.BROWSE); }
        });
        final FrameLayout more = new FrameLayout(activity);
        more.setBackground(Ui.interactive(activity, 0x00000000, 24));
        more.setContentDescription("More options");
        more.addView(new IconView(activity, IconView.Kind.MORE, Ui.TEXT2),
                new FrameLayout.LayoutParams(Ui.dp(activity, 24), Ui.dp(activity, 24), Gravity.CENTER));
        more.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showMenu(more); }
        });
        bar.addView(more, new LinearLayout.LayoutParams(Ui.dp(activity, 48), Ui.dp(activity, 48)));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(activity, Ui.SEARCH_BAR_HEIGHT_DP));
        blp.setMargins(Ui.searchBarInset(activity), Ui.dp(activity, 4), Ui.searchBarInset(activity), Ui.dp(activity, 18));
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
        list.setOnScrollListener(new android.widget.AbsListView.OnScrollListener(){
            public void onScroll(android.widget.AbsListView v,int first,int visible,int total){}
            public void onScrollStateChanged(android.widget.AbsListView v,int state){
                boolean was=listScrolling;listScrolling=state!=SCROLL_STATE_IDLE;
                com.kage.reader.core.SourceAutoUpdater.setScrolling(listScrolling);
                if(was&&!listScrolling)adapter.notifyDataSetChanged();
            }
        });
        page.addView(list, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        // The source and plugin set-up runs on its own thread at app start. Touching the registry or the
        // plugin manager here would block the main thread until it finishes (the "Yomi isn't responding"
        // freeze), so the page opens at once with a loading row and fills in when the set-up is done.
        selectTab(tab);
        Async.run(new Async.Work<Boolean>() {
            @Override public Boolean run() {
                PluginManager.get().loadCached();   // waits for the set-up here, off the main thread
                return true;
            }
        }, new Async.Done<Boolean>() {
            @Override public void done(Boolean ok, Exception error) {
                ready = true;
                if (usable()) rebuild();
            }
        });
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
        indicatorSources.setBackgroundColor(which == TAB_SOURCES ? Ui.CONTROL : 0x00000000);
        indicatorPlugins.setBackgroundColor(which == TAB_PLUGINS ? Ui.CONTROL : 0x00000000);
        rebuild();
        if (which == TAB_PLUGINS && !refreshedOnce && ready) refreshPlugins();
    }

    @Override
    public void onResume() {
        if (adapter != null) rebuild();
    }

    // ------------------------------------------------------------------- menu

    private void showMenu(View anchor) {
        final String[] labels={"Migrate","Repositories","Browse Settings","Refresh plugins","Bookmarks","Downloads","Random"};
        final Runnable[] actions={
                () -> activity.push(new MigrateScreen(activity)),
                () -> activity.push(new RepositoriesScreen(activity)),
                () -> activity.push(new BrowseSettingsScreen(activity)),
                () -> {selectTab(TAB_PLUGINS);refreshPlugins();},
                () -> activity.push(new BookmarksScreen(activity)),
                () -> activity.push(new DownloadsScreen(activity)),
                () -> openRandom()
        };
        // Compact text menu, positioned by window coordinates: its right edge sits flush with the
        // screen edge and its top edge sits directly below the three-dot button, exactly like the
        // reference. A plain ListPopupWindow anchors to the inset search button instead, which left
        // a visible margin on the right and made the menu look shifted.
        LinearLayout card = Ui.vertical(activity);
        card.setBackground(Ui.backgroundPopup(activity, 10));
        int cardPad = Ui.dp(activity, 6);
        card.setPadding(0, cardPad, 0, cardPad);
        final android.widget.PopupWindow popup = new android.widget.PopupWindow(card,
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, true);
        popup.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0x00000000));
        popup.setElevation(Ui.dp(activity, 10));
        popup.setOutsideTouchable(true);
        for (int i = 0; i < labels.length; i++) {
            final int index = i;
            TextView row = Ui.text(activity, labels[i], 15, Ui.TEXT, false);
            row.setTag("browse-themed-overflow");
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setSingleLine(true);
            row.setEllipsize(android.text.TextUtils.TruncateAt.END);
            row.setPadding(Ui.dp(activity, 18), 0, Ui.dp(activity, 18), 0);
            row.setBackground(Ui.interactive(activity, 0x00000000, 0));
            row.setOnClickListener(v -> { popup.dismiss(); actions[index].run(); });
            card.addView(row, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(activity, 48)));
        }
        android.graphics.Rect visible = new android.graphics.Rect();
        anchor.getWindowVisibleDisplayFrame(visible);
        int[] location = new int[2];
        anchor.getLocationOnScreen(location);
        int width = Math.min(Ui.dp(activity, 198), visible.width() - Ui.dp(activity, 8));
        card.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        popup.setWidth(width);
        popup.setHeight(card.getMeasuredHeight());
        popup.showAtLocation(anchor, Gravity.NO_GRAVITY,
                visible.right - width, location[1] + anchor.getHeight());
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
        if (!ready) {
            Row loading = new Row(Row.LOADING);
            loading.text = "Loading sources...";
            rows.add(loading);
            adapter.notifyDataSetChanged();
            return;
        }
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
        java.util.Set<String> enabledLanguages = prefs.languages();   // read once, not once per source
        boolean hiddenBuiltIns = !prefs.showBuiltInSources();
        working.addAll(pm.sourceEntries());
        java.util.Set<String> displayedIds=new java.util.HashSet<>();
        java.util.Set<String> installedIds=new java.util.HashSet<>();
        for(SourceInfo i:working){displayedIds.add(i.id);if(pm.isPlugin(i.id))installedIds.add(i.id);}

        // Last used: the sources the user opened most recently, whatever their language.
        List<SourceInfo> last = new ArrayList<>();
        for (String id : SearchStore.recentSources()) {
            SourceInfo i = app.registry().getInfo(id);
            if (i != null && displayedIds.contains(id) && pm.visible(id) && app.registry().statusOf(id) == SourceStatus.WORKING && matches(i.name)) last.add(i);
            if (last.size() >= LAST_USED_LIMIT) break;
        }
        if (!last.isEmpty()) {
            addHeader("Last used");
            for (SourceInfo i : last) addSource(i);
        }

        java.util.Set<String> recentIds=new java.util.HashSet<>();
        for(SourceInfo info:last)recentIds.add(info.id);
        Map<String, List<SourceInfo>> groups = new TreeMap<>(new LanguageOrder());
        for (SourceInfo i : working) {
            if(recentIds.contains(i.id))continue;
            String lang = i.language == null ? "" : i.language.toLowerCase(Locale.ROOT);
            if (!com.kage.reader.sources.repo.SourceIdentity.listed(i,installedIds,enabledLanguages) || !matches(i.name)) continue;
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
                    ? "No sources are available."
                    : working.isEmpty() ? "No sources are available."
                    : filter.isEmpty()
                    ? "No sources for your languages. Check Browse Settings."
                    : "No matching sources.";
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
        boolean hasUserRepo = false;
        for (RepositoryStore.Repo ur : repos) if (!PluginManager.isBundled(ur.url)) hasUserRepo = true;
        java.util.Map<String,PluginEntry> offeredUpdates=new java.util.HashMap<>();
        for(PluginEntry offer:pm.available())offeredUpdates.put(offer.id,offer);
        boolean any = false;
        List<Row> updateRows = new ArrayList<>();
        for (PluginEntry e : installed) {
            PluginEntry newer = offeredUpdates.get(e.id);
            if(newer!=null && com.kage.reader.sources.repo.Versions.compare(newer.version,e.version)<=0)newer=null;
            if (newer == null || !matches(e.name)) continue;
            Row r = new Row(Row.INSTALLED);
            r.entry = e;
            r.update = newer;
            r.text = BrowseUi.languageName(e.lang)+" · "+e.version+" · update "+newer.version;
            updateRows.add(r);
        }
        if (!updateRows.isEmpty()) {
            addHeader("Updates available");
            rows.addAll(updateRows);
            any = true;
        }

        Map<String, List<PluginEntry>> groups = new TreeMap<>(new LanguageOrder());
        for (PluginEntry e : pm.available()) {
            if (pm.installedEntry(e.id) != null) continue;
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
                r.text = BrowseUi.languageName(e.lang)+" · "+e.version;
                r.builtIn = false;
                rows.add(r);
            }
            any = true;
        }
        if (!any && !refreshing) {
            Row r = new Row(Row.NOTE);
            if (!hasUserRepo) r.text = "No repositories yet. Add one from the menu.";
            else if (!filter.isEmpty()) r.text = "No matching plugins.";
            else r.text = "No plugins for your languages.";
            rows.add(r);
        }
    }

    // ------------------------------------------------------------------- rows

    private final class RowAdapter extends BaseAdapter {
        @Override public int getCount() { return rows.size(); }
        @Override public Object getItem(int i) { return rows.get(i); }
        @Override public long getItemId(int i) { return i; }
        @Override public boolean isEnabled(int position) { return false; }
        @Override public int getViewTypeCount(){return 7;}
        @Override public int getItemViewType(int position){return rows.get(position).type;}

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            Row r = rows.get(position);
            if(r.type==Row.AVAILABLE||r.type==Row.INSTALLED)return bindPluginRow(r,convertView);
            if(r.type==Row.HEADER && convertView instanceof TextView){((TextView)convertView).setText(r.text);return convertView;}
            switch (r.type) {
                case Row.HEADER: return BrowseUi.sectionHeader(activity, r.text);
                case Row.SOURCE: return sourceRow(r.info);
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
                    TextView t = Ui.text(activity, r.text != null ? r.text : "Checking repositories...", 13, Ui.TEXT2, false);
                    t.setPadding(Ui.dp(activity, 12), 0, 0, 0);
                    l.addView(t);
                    return l;
                }
                default: {
                    View state = Ui.emptyChibi(activity, r.text);
                    state.setMinimumHeight(Math.max(Ui.dp(activity, 220), parent.getHeight() - parent.getPaddingTop() - parent.getPaddingBottom()));
                    return state;
                }
            }
        }
    }

    @Override public void onDestroy(){com.kage.reader.core.SourceAutoUpdater.setScrolling(false);super.onDestroy();}
    private static final class PluginRowHolder {
        LinearLayout row;TextView title,subtitle,letter;android.widget.ImageView image;
        IconView website,action;
    }
    private View bindPluginRow(final Row data,View recycled){
        PluginRowHolder h;
        if(recycled!=null && recycled.getTag() instanceof PluginRowHolder)h=(PluginRowHolder)recycled.getTag();
        else{
            h=new PluginRowHolder();
            FrameLayout logo=new FrameLayout(activity);logo.setBackground(Ui.round(activity,Ui.PANEL_HI,10));logo.setClipToOutline(true);
            h.letter=Ui.text(activity,"",24,Ui.ACCENT,true);h.letter.setGravity(Gravity.CENTER);
            logo.addView(h.letter,new FrameLayout.LayoutParams(-1,-1));
            h.image=new android.widget.ImageView(activity);h.image.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);
            logo.addView(h.image,new FrameLayout.LayoutParams(-1,-1));
            h.website=BrowseUi.iconAction(activity,IconView.Kind.GLOBE,"Website",null);
            h.action=BrowseUi.iconAction(activity,IconView.Kind.DOWNLOAD,"Plugin details",null);
            h.row=BrowseUi.row(activity,logo,"","",h.website,h.action);
            LinearLayout texts=(LinearLayout)h.row.getChildAt(1);
            h.title=(TextView)texts.getChildAt(0);
            h.subtitle=Ui.text(activity,"",13,Ui.TEXT2,false);h.subtitle.setSingleLine(true);h.subtitle.setEllipsize(android.text.TextUtils.TruncateAt.END);h.subtitle.setPadding(0,Ui.dp(activity,2),0,0);texts.addView(h.subtitle);
            h.row.setTag(h);
        }
        PluginEntry e=data.entry;
        h.title.setText(e.name);h.subtitle.setText(data.text);
        h.letter.setText(e.name==null||e.name.isEmpty()?"?":e.name.substring(0,1).toUpperCase(Locale.ROOT));
        float hue=((e.name==null?0:e.name.hashCode())&0x7fffffff)%360;
        h.letter.setTextColor(android.graphics.Color.HSVToColor(new float[]{hue,0.65f,0.75f}));
        boolean installed=data.type==Row.INSTALLED;
        h.website.setVisibility(installed?View.GONE:View.VISIBLE);
        h.website.setColor(Ui.ACCENT);h.action.setColor(Ui.ACCENT);
        h.action.setKind(IconView.Kind.DOWNLOAD);
        h.action.setContentDescription((installed?"Details of ":"Download plugin ")+e.name);
        h.action.setOnClickListener(v->{if(installed)activity.push(new PluginDetailsScreen(activity,e.id));else activity.push(new PluginDetailsScreen(activity,e));});
        h.website.setOnClickListener(v->BrowseUi.openWebsite(activity,e.site));
        h.row.setOnClickListener(installed?v->activity.push(new PluginDetailsScreen(activity,e.id)):null);
        h.row.setContentDescription(e.name);
        // Memory only during scrolling. New logo work is limited to visible rows when idle.
        com.kage.reader.core.ImageLoader images=KageApp.get().images();
        images.bindPluginLogo(h.image,h.letter,e.id,e.name,e.iconUrl,e.baseUrl(),!listScrolling);
        return h.row;
    }

    private View sourceRow(final SourceInfo info) {
        String sub = BrowseUi.languageName(info.language == null ? "" : info.language.toLowerCase(Locale.ROOT));
        if(PluginManager.get().loadError(info.id)!=null)sub += " · Needs reinstall";
        LinearLayout row = BrowseUi.row(activity,
                BrowseUi.logo(activity, info.id, info.name, info.logoAsset, info.baseUrl, 48), info.name, sub);
        row.setContentDescription(info.name);
        row.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { openSource(info); }
        });
        final PluginManager pm = PluginManager.get();
        if (pm.isPlugin(info.id)) {
            // Hold a plugin you installed from a repository to see its details or uninstall it.
            row.setOnLongClickListener(new View.OnLongClickListener() {
                @Override public boolean onLongClick(View v) {
                    activity.push(new PluginDetailsScreen(activity, info.id));
                    return true;
                }
            });
        }
        return row;
    }

    private void openSource(SourceInfo info) {
        if(PluginManager.get().loadError(info.id)!=null){activity.push(new PluginDetailsScreen(activity,info.id));return;}
        activity.push(new CatalogScreen(activity, info.id, null));
    }

    private void install(final PluginEntry entry, final boolean update) {
        if(entry.isExtension()){
            Ui.confirm(activity, update?"Update extension":"Install extension","Plugins run inside Yomi and can access app data. Install only from a repository you trust.",update?"Update":"Install",()->installConfirmed(entry,update));
            return;
        }
        installConfirmed(entry,update);
    }
    private void installConfirmed(final PluginEntry entry, final boolean update) {
        Async.run(new Async.Work<Boolean>() {
            @Override public Boolean run() throws Exception {
                PluginManager.get().install(entry);
                return true;
            }
        }, new Async.Done<Boolean>() {
            @Override public void done(Boolean ok, Exception error) {
                if (error != null) {
                    com.kage.reader.ui.Ui.notice(activity,"Could not " + (update ? "update " : "install ") + entry.name + ": "
                            + error.getMessage());
                } else {
                    com.kage.reader.ui.Ui.notice(activity,entry.name + (update ? " updated to " + entry.version : " installed"));
                }
                if (usable()) rebuild();
            }
        });
    }

    // ----------------------------------------------------------------- random

    private void openRandom() {
        if (!ready) {
            com.kage.reader.ui.Ui.notice(activity,"Sources are still loading. Try again in a moment.");
            return;
        }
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
