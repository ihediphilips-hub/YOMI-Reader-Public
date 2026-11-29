package com.kage.reader.ui;

import android.content.Context;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListPopupWindow;
import android.widget.ScrollView;
import android.widget.TextView;

import com.kage.reader.KageApp;
import com.kage.reader.MainActivity;
import com.kage.reader.core.Async;
import com.kage.reader.core.Records;
import com.kage.reader.core.SearchStore;
import com.kage.reader.core.UpdateChecker;
import com.kage.reader.database.HistoryRecord;
import com.kage.reader.database.MangaRecord;
import com.kage.reader.sources.CancellationToken;
import com.kage.reader.sources.Capability;
import com.kage.reader.sources.MangaEntry;
import com.kage.reader.sources.MangaSource;
import com.kage.reader.sources.PageResult;
import com.kage.reader.sources.SourceException;
import com.kage.reader.sources.SourceInfo;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.Set;

/**
 * The search screen behind the search bar of every tab.
 *
 * Library, History and Updates search only the titles already on that tab. Browse searches sources.
 * With nothing typed it shows a strip of random manga/manhwa/manhua covers, the saved searches of that
 * tab (and, in Browse, the sources opened recently). Long-press a saved search or a source to select it;
 * with a selection the three-dot menu deletes the selected items instead of clearing everything.
 */
public final class SearchScreen extends Screen {
    public enum Mode {
        LIBRARY("library", "Search your library"),
        HISTORY("history", "Search your history"),
        UPDATES("updates", "Search your updates"),
        BROWSE("browse", "Search manga, manhwa or manhua");

        final String key;
        final String hint;

        Mode(String key, String hint) {
            this.key = key;
            this.hint = hint;
        }
    }

    /** Random covers fetched once per app run and reshuffled every time the screen opens. */
    private static final List<MangaEntry> POOL = new ArrayList<>();

    private final Mode mode;
    private EditText input;
    private TextView countLabel;
    private IconView backIcon;
    private LinearLayout results;
    private FrameLayout stripHolder;
    private int generation = 0;
    private final List<CancellationToken> tokens = new ArrayList<>();

    private final List<MangaRecord> pool = new ArrayList<>();
    private boolean poolLoaded = false;
    private final Set<String> selQueries = new LinkedHashSet<>();
    private final Set<String> selSources = new LinkedHashSet<>();

    public SearchScreen(MainActivity activity) {
        this(activity, Mode.BROWSE);
    }

    public SearchScreen(MainActivity activity, Mode mode) {
        super(activity);
        this.mode = mode;
    }

    // ------------------------------------------------------------------ build

    @Override
    protected View build() {
        LinearLayout page = Ui.vertical(activity);

        LinearLayout bar = Ui.horizontal(activity);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(0, Ui.dp(activity, 6), 0, Ui.dp(activity, 8));
        backIcon = new IconView(activity, IconView.Kind.BACK, Ui.TEXT);
        backIcon.setPadding(Ui.dp(activity, 14), Ui.dp(activity, 14), Ui.dp(activity, 14), Ui.dp(activity, 14));
        backIcon.setContentDescription("Back");
        backIcon.setBackground(Ui.interactive(activity, 0x00000000, 26));
        backIcon.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (selecting()) {
                    clearSelection();
                } else {
                    hideKeyboard();
                    activity.pop();
                }
            }
        });
        bar.addView(backIcon, new LinearLayout.LayoutParams(Ui.dp(activity, 52), Ui.dp(activity, 52)));

        input = new EditText(activity);
        input.setHint(mode.hint);
        input.setHintTextColor(Ui.TEXT2);
        input.setTextColor(Ui.TEXT);
        input.setSingleLine(true);
        input.setTextSize(16);
        input.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        input.setSelectAllOnFocus(false);
        input.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        input.setBackground(null);
        input.setPadding(Ui.dp(activity, 8), 0, Ui.dp(activity, 8), 0);
        input.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override
            public boolean onEditorAction(TextView v, int actionId, KeyEvent event) {
                if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                    submit(input.getText().toString().trim());
                    return true;
                }
                return false;
            }
        });
        input.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                onQueryChanged();
            }
        });
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(0, Ui.dp(activity, 48), 1);
        ilp.rightMargin = Ui.dp(activity, 4);
        bar.addView(input, ilp);

        countLabel = Ui.text(activity, "", 18, Ui.TEXT, true);
        countLabel.setGravity(Gravity.CENTER_VERTICAL);
        countLabel.setPadding(Ui.dp(activity, 8), 0, Ui.dp(activity, 8), 0);
        countLabel.setVisibility(View.GONE);
        bar.addView(countLabel, new LinearLayout.LayoutParams(0, Ui.dp(activity, 48), 1));

        FrameLayout more = new FrameLayout(activity);
        more.setBackground(Ui.interactive(activity, 0x00000000, 24));
        more.setContentDescription("More options");
        more.addView(new IconView(activity, IconView.Kind.MORE, Ui.TEXT),
                new FrameLayout.LayoutParams(Ui.dp(activity, 24), Ui.dp(activity, 24), Gravity.CENTER));
        more.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showMenu(v);
            }
        });
        bar.addView(more, new LinearLayout.LayoutParams(Ui.dp(activity, 48), Ui.dp(activity, 48)));
        page.addView(bar);

        View line = new View(activity);
        line.setBackgroundColor(Ui.DIVIDER);
        page.addView(line, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(activity, 1)));

        ScrollView scroll = new ScrollView(activity);
        results = Ui.vertical(activity);
        scroll.addView(results, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        page.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        stripHolder = new FrameLayout(activity);
        loadStrip();
        if (mode != Mode.BROWSE) loadPool();
        showIdle();

        input.requestFocus();
        input.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (!usable()) return;
                InputMethodManager imm = (InputMethodManager) activity.getSystemService(Context.INPUT_METHOD_SERVICE);
                imm.showSoftInput(input, InputMethodManager.SHOW_IMPLICIT);
            }
        }, 200);
        return page;
    }

    @Override
    public void onResume() {
        if (results != null && input != null && input.getText().toString().trim().isEmpty()) showIdle();
    }

    @Override
    public void onDestroy() {
        cancelAll();
        super.onDestroy();
    }

    private void hideKeyboard() {
        InputMethodManager imm = (InputMethodManager) activity.getSystemService(Context.INPUT_METHOD_SERVICE);
        imm.hideSoftInputFromWindow(input.getWindowToken(), 0);
    }

    private void cancelAll() {
        for (CancellationToken t : tokens) t.cancel();
        tokens.clear();
    }

    // ------------------------------------------------------------ query handling

    private void onQueryChanged() {
        if (results == null) return;
        String q = input.getText().toString().trim();
        if (selecting()) {
            selQueries.clear();
            selSources.clear();
            updateBar();
        }
        if (q.isEmpty()) {
            generation++;
            cancelAll();
            showIdle();
        } else if (mode != Mode.BROWSE) {
            showLocal(q);
        }
    }

    /** Search key pressed: remember the search, and in Browse run it against the sources. */
    private void submit(String q) {
        if (q.isEmpty()) return;
        hideKeyboard();
        SearchStore.addQuery(mode.key, q);
        if (mode == Mode.BROWSE) runSearch(q);
    }

    /** A saved search was tapped: put it in the bar and run it. */
    private void applyQuery(String q) {
        input.setText(q);
        input.setSelection(q.length());
        submit(q);
    }

    // ------------------------------------------------------------ idle content

    private void showIdle() {
        results.removeAllViews();
        results.addView(stripHolder, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        for (String q : SearchStore.queries(mode.key)) results.addView(queryRow(q));
        if (mode == Mode.BROWSE) {
            for (String id : SearchStore.recentSources()) {
                SourceInfo info = KageApp.get().registry().effectiveInfo(id);
                if (info != null) results.addView(sourceRow(info));
            }
        }
    }

    private View queryRow(final String q) {
        final boolean on = selQueries.contains(q);
        LinearLayout row = Ui.horizontal(activity);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(Ui.dp(activity, 64));
        row.setPadding(Ui.dp(activity, 16), 0, 0, 0);
        row.setBackground(Ui.interactive(activity, on ? Ui.PILL : 0x00000000, 0));
        row.addView(new IconView(activity, on ? IconView.Kind.CHECK : IconView.Kind.HISTORY, on ? Ui.ACCENT : Ui.TEXT),
                new LinearLayout.LayoutParams(Ui.dp(activity, 28), Ui.dp(activity, 28)));
        TextView t = Ui.text(activity, q, 18, Ui.TEXT, false);
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        t.setPadding(Ui.dp(activity, 20), 0, Ui.dp(activity, 8), 0);
        row.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        View divider = new View(activity);
        divider.setBackgroundColor(Ui.TEXT2);
        row.addView(divider, new LinearLayout.LayoutParams(Ui.dp(activity, 1), Ui.dp(activity, 40)));
        TextView arrow = Ui.text(activity, "\u2196", 24, Ui.TEXT, false);
        arrow.setGravity(Gravity.CENTER);
        arrow.setBackground(Ui.interactive(activity, 0x00000000, 0));
        arrow.setContentDescription("Put \"" + q + "\" in the search bar");
        arrow.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (selecting()) {
                    toggleQuery(q);
                } else {
                    input.setText(q);
                    input.setSelection(q.length());
                }
            }
        });
        row.addView(arrow, new LinearLayout.LayoutParams(Ui.dp(activity, 72), Ui.dp(activity, 60)));
        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (selecting()) toggleQuery(q);
                else applyQuery(q);
            }
        });
        row.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                toggleQuery(q);
                return true;
            }
        });
        return row;
    }

    private View sourceRow(final SourceInfo info) {
        final boolean on = selSources.contains(info.id);
        KageApp app = KageApp.get();
        LinearLayout row = Ui.horizontal(activity);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(Ui.dp(activity, 76));
        row.setPadding(Ui.dp(activity, 16), Ui.dp(activity, 6), Ui.dp(activity, 16), Ui.dp(activity, 6));
        row.setBackground(Ui.interactive(activity, on ? Ui.PILL : 0x00000000, 0));

        FrameLayout icon = new FrameLayout(activity);
        android.graphics.drawable.GradientDrawable box = Ui.round(activity, Ui.PANEL_HI, 10);
        box.setStroke(Ui.dp(activity, 1), Ui.TEXT2);
        icon.setBackground(box);
        TextView letter = Ui.text(activity, info.name.isEmpty() ? "?" : info.name.substring(0, 1).toUpperCase(Locale.ROOT),
                24, Ui.ACCENT, true);
        float hue = (info.name.hashCode() & 0x7fffffff) % 360;
        letter.setTextColor(Color.HSVToColor(new float[]{hue, 0.65f, 0.75f}));
        letter.setGravity(Gravity.CENTER);
        icon.addView(letter, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        ImageView logo = new ImageView(activity);
        logo.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        logo.setPadding(Ui.dp(activity, 5), Ui.dp(activity, 5), Ui.dp(activity, 5), Ui.dp(activity, 5));
        icon.addView(logo, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        boolean localLogo = false;
        if (info.logoAsset != null && !info.logoAsset.isEmpty()) {
            try (InputStream in = activity.getAssets().open("logos/" + info.logoAsset)) {
                android.graphics.Bitmap bmp = BitmapFactory.decodeStream(in);
                if (bmp != null) {
                    logo.setImageBitmap(bmp);
                    localLogo = true;
                }
            } catch (Exception ignored) {
                // fall back to the downloaded logo or the letter
            }
        }
        if (!localLogo && info.baseUrl != null && !info.baseUrl.isEmpty()) {
            app.images().loadLogo(logo, info.id, info.baseUrl);
        }
        row.addView(icon, new LinearLayout.LayoutParams(Ui.dp(activity, 48), Ui.dp(activity, 48)));

        LinearLayout text = Ui.vertical(activity);
        text.setPadding(Ui.dp(activity, 16), 0, Ui.dp(activity, 8), 0);
        TextView name = Ui.text(activity, info.name, 17, Ui.TEXT, false);
        name.setSingleLine(true);
        name.setEllipsize(TextUtils.TruncateAt.END);
        String type = info.contentType.isEmpty() ? "" : typeName(info.contentType);
        String lang = info.language.isEmpty() ? "" : languageName(info.language);
        TextView sub = Ui.text(activity, type.isEmpty() ? lang : (lang.isEmpty() ? type : type + ", " + lang),
                14, Ui.TEXT2, false);
        sub.setSingleLine(true);
        sub.setEllipsize(TextUtils.TruncateAt.END);
        sub.setPadding(0, Ui.dp(activity, 2), 0, 0);
        text.addView(name);
        text.addView(sub);
        row.addView(text, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));

        if (on) {
            row.addView(new IconView(activity, IconView.Kind.CHECK, Ui.ACCENT),
                    new LinearLayout.LayoutParams(Ui.dp(activity, 26), Ui.dp(activity, 26)));
        }
        row.setContentDescription(info.name);
        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (selecting()) {
                    toggleSource(info.id);
                } else {
                    hideKeyboard();
                    activity.push(new CatalogScreen(activity, info.id, null));
                }
            }
        });
        row.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                toggleSource(info.id);
                return true;
            }
        });
        return row;
    }

    private static String capitalise(String s, Locale l) {
        return s.isEmpty() ? s : s.substring(0, 1).toUpperCase(l) + s.substring(1);
    }

    private static String languageName(String code) {
        Locale loc = Locale.forLanguageTag(code);
        String n = loc.getDisplayLanguage(loc);
        return n == null || n.isEmpty() ? code.toUpperCase(Locale.ROOT) : capitalise(n, loc);
    }

    private static String typeName(String type) {
        return capitalise(type.toLowerCase(Locale.ROOT).replace('_', ' '), Locale.ROOT);
    }

    // ------------------------------------------------------------ selection and menu

    private boolean selecting() {
        return !selQueries.isEmpty() || !selSources.isEmpty();
    }

    private void toggleQuery(String q) {
        if (!selQueries.remove(q)) selQueries.add(q);
        afterSelectionChange();
    }

    private void toggleSource(String id) {
        if (!selSources.remove(id)) selSources.add(id);
        afterSelectionChange();
    }

    private void afterSelectionChange() {
        if (selecting()) hideKeyboard();
        updateBar();
        showIdle();
    }

    private void clearSelection() {
        selQueries.clear();
        selSources.clear();
        updateBar();
        showIdle();
    }

    private void updateBar() {
        boolean sel = selecting();
        input.setVisibility(sel ? View.GONE : View.VISIBLE);
        countLabel.setVisibility(sel ? View.VISIBLE : View.GONE);
        countLabel.setText((selQueries.size() + selSources.size()) + " selected");
        backIcon.setKind(sel ? IconView.Kind.CLOSE : IconView.Kind.BACK);
        backIcon.setContentDescription(sel ? "Clear selection" : "Back");
    }

    private void showMenu(View anchor) {
        final String label = selecting() ? "Delete selected" : "Clear search history";
        final ListPopupWindow popup = new ListPopupWindow(activity);
        popup.setAnchorView(anchor);
        popup.setModal(true);
        popup.setDropDownGravity(Gravity.END);
        popup.setBackgroundDrawable(Ui.round(activity, Ui.PANEL_HI, 12));
        popup.setWidth(Ui.dp(activity, 240));
        popup.setAdapter(new BaseAdapter() {
            @Override public int getCount() { return 1; }
            @Override public Object getItem(int i) { return label; }
            @Override public long getItemId(int i) { return i; }
            @Override
            public View getView(int i, View convert, ViewGroup parent) {
                TextView t = convert instanceof TextView ? (TextView) convert
                        : Ui.text(activity, "", 16, Ui.TEXT, false);
                t.setText(label);
                t.setPadding(Ui.dp(activity, 20), Ui.dp(activity, 14), Ui.dp(activity, 20), Ui.dp(activity, 14));
                return t;
            }
        });
        popup.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> p, View v, int position, long id) {
                popup.dismiss();
                if (selecting()) deleteSelected();
                else confirmClear();
            }
        });
        popup.show();
    }

    private void deleteSelected() {
        if (!selQueries.isEmpty()) SearchStore.removeQueries(mode.key, new HashSet<>(selQueries));
        if (!selSources.isEmpty()) SearchStore.removeSources(new HashSet<>(selSources));
        selQueries.clear();
        selSources.clear();
        updateBar();
        showIdle();
    }

    private void confirmClear() {
        String message = mode == Mode.BROWSE
                ? "This removes your saved searches and the list of sources you opened recently."
                : "This removes your saved searches here. Your library and reading history are not affected.";
        Ui.dialog(activity).setTitle("Clear search history?").setMessage(message)
                .setNegativeButton("No", null)
                .setPositiveButton("Yes", new android.content.DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(android.content.DialogInterface d, int w) {
                        SearchStore.clearQueries(mode.key);
                        if (mode == Mode.BROWSE) SearchStore.clearSources();
                        selQueries.clear();
                        selSources.clear();
                        updateBar();
                        showIdle();
                    }
                }).show();
    }

    // ------------------------------------------------------------ random cover strip

    private static boolean readable(SourceInfo info) {
        String t = info.contentType == null ? "" : info.contentType.toLowerCase(Locale.ROOT);
        return (t.equals("manga") || t.equals("manhwa") || t.equals("manhua"))
                && !"UPSTREAM_BROKEN".equalsIgnoreCase(info.researchStatus);
    }

    private void loadStrip() {
        stripHolder.removeAllViews();
        List<MangaEntry> have;
        synchronized (POOL) {
            have = new ArrayList<>(POOL);
        }
        if (have.size() >= 12) {
            showStrip(have);
            return;
        }
        Async.run(new Async.Work<List<MangaEntry>>() {
            @Override
            public List<MangaEntry> run() {
                List<MangaSource> candidates = new ArrayList<>();
                for (MangaSource s : KageApp.get().registry().getWorking()) {
                    SourceInfo info = s.getInfo();
                    if (info.supports(Capability.POPULAR) && readable(info)) candidates.add(s);
                }
                Collections.shuffle(candidates, new Random());
                CancellationToken token = new CancellationToken();
                List<MangaEntry> got = new ArrayList<>();
                int tried = 0;
                for (MangaSource s : candidates) {
                    if (tried >= 8 || got.size() >= 16) break;
                    tried++;
                    try {
                        PageResult<MangaEntry> r = s.getPopular(1, token);
                        if (r == null || r.items == null || r.items.isEmpty()) continue;
                        List<MangaEntry> items = new ArrayList<>();
                        for (MangaEntry e : r.items) {
                            if (e.coverUrl != null && !e.coverUrl.isEmpty()) items.add(e);
                        }
                        Collections.shuffle(items, new Random());
                        got.addAll(items.subList(0, Math.min(8, items.size())));
                    } catch (Exception ignored) {
                        // a failing source is skipped; the others still fill the strip
                    }
                }
                return got;
            }
        }, new Async.Done<List<MangaEntry>>() {
            @Override
            public void done(List<MangaEntry> result, Exception error) {
                if (result == null || result.isEmpty()) return;
                synchronized (POOL) {
                    POOL.addAll(result);
                    while (POOL.size() > 60) POOL.remove(0);
                }
                if (usable()) showStrip(result);
            }
        });
    }

    private void showStrip(List<MangaEntry> from) {
        List<MangaEntry> shuffled = new ArrayList<>(from);
        Collections.shuffle(shuffled, new Random());
        List<MangaEntry> top = shuffled.size() > 12 ? shuffled.subList(0, 12) : shuffled;
        stripHolder.removeAllViews();
        stripHolder.addView(Strips.build(activity, top, new MangaClick() {
            @Override
            public void onClick(MangaEntry entry) {
                hideKeyboard();
                activity.openDetails(entry);
            }
        }));
    }

    // ------------------------------------------------------------ Library / History / Updates search

    private void loadPool() {
        Async.run(new Async.Work<List<MangaRecord>>() {
            @Override
            public List<MangaRecord> run() {
                List<MangaRecord> out = new ArrayList<>();
                if (mode == Mode.HISTORY) {
                    for (HistoryRecord h : KageApp.get().db().listHistory()) out.add(h.manga);
                } else if (mode == Mode.UPDATES) {
                    final UpdateChecker checker = UpdateChecker.get();
                    for (MangaRecord m : KageApp.get().db().listFavourites()) {
                        if (checker.newCount(m.sourceId, m.sourceMangaId) > 0) out.add(m);
                    }
                    Collections.sort(out, new Comparator<MangaRecord>() {
                        @Override
                        public int compare(MangaRecord a, MangaRecord b) {
                            long ta = checker.lastNewAt(a.sourceId, a.sourceMangaId);
                            long tb = checker.lastNewAt(b.sourceId, b.sourceMangaId);
                            return ta == tb ? 0 : (ta > tb ? -1 : 1);
                        }
                    });
                } else {
                    out.addAll(KageApp.get().db().listFavourites());
                }
                return out;
            }
        }, new Async.Done<List<MangaRecord>>() {
            @Override
            public void done(List<MangaRecord> result, Exception error) {
                if (!usable()) return;
                pool.clear();
                if (result != null) pool.addAll(result);
                poolLoaded = true;
                String q = input.getText().toString().trim();
                if (!q.isEmpty()) showLocal(q);
            }
        });
    }

    private String where() {
        switch (mode) {
            case HISTORY: return "your history";
            case UPDATES: return "your updates";
            default: return "your library";
        }
    }

    private void showLocal(final String q) {
        results.removeAllViews();
        if (!poolLoaded) {
            results.addView(status("Searching\u2026", Ui.TEXT2));
            return;
        }
        String needle = q.toLowerCase(Locale.ROOT);
        int shown = 0;
        for (final MangaRecord r : pool) {
            if (r.title == null || !r.title.toLowerCase(Locale.ROOT).contains(needle)) continue;
            results.addView(localRow(r, q));
            shown++;
        }
        if (shown == 0) results.addView(status("No matches in " + where() + ".", Ui.TEXT2));
    }

    private View localRow(final MangaRecord r, final String q) {
        KageApp app = KageApp.get();
        LinearLayout row = Ui.horizontal(activity);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(Ui.dp(activity, 16), Ui.dp(activity, 8), Ui.dp(activity, 16), Ui.dp(activity, 8));
        row.setBackground(Ui.interactive(activity, 0x00000000, 0));
        ImageView cover = new ImageView(activity);
        cover.setScaleType(ImageView.ScaleType.CENTER_CROP);
        cover.setBackground(Ui.round(activity, Ui.PANEL, 8));
        cover.setClipToOutline(true);
        row.addView(cover, new LinearLayout.LayoutParams(Ui.dp(activity, 52), Ui.dp(activity, 74)));
        app.images().load(cover, r.coverUrl, Ui.dp(activity, 52), app.imageHeaders(r.sourceId), null);
        LinearLayout text = Ui.vertical(activity);
        text.setPadding(Ui.dp(activity, 16), 0, 0, 0);
        TextView title = Ui.text(activity, r.title, 16, Ui.TEXT, false);
        title.setMaxLines(2);
        title.setEllipsize(TextUtils.TruncateAt.END);
        text.addView(title);
        SourceInfo info = app.registry().effectiveInfo(r.sourceId);
        TextView sub = Ui.text(activity, info != null ? info.name : r.sourceId, 13, Ui.TEXT2, false);
        sub.setSingleLine(true);
        sub.setEllipsize(TextUtils.TruncateAt.END);
        sub.setPadding(0, Ui.dp(activity, 3), 0, 0);
        text.addView(sub);
        row.addView(text, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        row.setContentDescription(r.title);
        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                SearchStore.addQuery(mode.key, q);
                hideKeyboard();
                activity.openDetails(Records.entryOf(r));
            }
        });
        return row;
    }

    private TextView status(String message, int color) {
        TextView t = Ui.text(activity, message, 14, color, false);
        t.setPadding(Ui.dp(activity, 16), Ui.dp(activity, 14), Ui.dp(activity, 16), Ui.dp(activity, 14));
        return t;
    }

    // ------------------------------------------------------------ Browse search (sources)

    /** Pinned sources first, then the sources opened recently, so search works before anything is pinned. */
    private List<MangaSource> searchSources() {
        KageApp app = KageApp.get();
        List<MangaSource> out = new ArrayList<>(app.sourcesWith(Capability.SEARCH));
        Set<String> have = new HashSet<>();
        for (MangaSource s : out) have.add(s.getInfo().id);
        for (String id : SearchStore.recentSources()) {
            if (have.contains(id)) continue;
            MangaSource s = app.registry().getConnector(id);
            if (s != null && s.getInfo().supports(Capability.SEARCH)) {
                out.add(s);
                have.add(id);
            }
        }
        return out;
    }

    private void runSearch(final String q) {
        if (q.isEmpty()) return;
        generation++;
        final int gen = generation;
        cancelAll();
        List<MangaSource> sources = searchSources();
        results.removeAllViews();
        if (sources.isEmpty()) {
            FrameLayout f = new FrameLayout(activity);
            f.addView(Ui.emptyState(activity, IconView.Kind.SEARCH, "No sources to search yet",
                    "Open a source from Browse first, then search it from here."), Ui.center());
            results.addView(f, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(activity, 360)));
            return;
        }
        for (final MangaSource source : sources) {
            final String id = source.getInfo().id;
            LinearLayout head = Ui.horizontal(activity);
            head.setGravity(Gravity.CENTER_VERTICAL);
            head.setPadding(Ui.dp(activity, 16), Ui.dp(activity, 12), Ui.dp(activity, 16), 0);
            LinearLayout sourceLabel = Ui.vertical(activity);
            TextView sourceTitle = Ui.text(activity, source.getInfo().name, 16, Ui.TEXT, true);
            sourceTitle.setMaxLines(2);
            sourceTitle.setEllipsize(TextUtils.TruncateAt.END);
            sourceLabel.addView(sourceTitle);
            if (!source.getInfo().language.isEmpty()) {
                sourceLabel.addView(Ui.text(activity, source.getInfo().language.toUpperCase(Locale.ROOT), 12, Ui.TEXT2, false));
            }
            head.addView(sourceLabel, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            TextView all = Ui.text(activity, "Show all", 14, Ui.ACCENT, true);
            all.setMinHeight(Ui.dp(activity, 48));
            all.setGravity(Gravity.CENTER);
            all.setPadding(Ui.dp(activity, 12), Ui.dp(activity, 8), Ui.dp(activity, 8), Ui.dp(activity, 8));
            all.setBackground(Ui.interactive(activity, 0x00000000, 20));
            all.setContentDescription("Show all results from " + source.getInfo().name);
            all.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    activity.push(new CatalogScreen(activity, id, q));
                }
            });
            head.addView(all);
            results.addView(head);

            final FrameLayout holder = new FrameLayout(activity);
            results.addView(holder, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            setStatus(holder, "Searching\u2026", Ui.TEXT2);

            final CancellationToken token = new CancellationToken();
            tokens.add(token);
            Async.run(new Async.Work<PageResult<MangaEntry>>() {
                @Override
                public PageResult<MangaEntry> run() throws Exception {
                    return source.search(q, 1, token);
                }
            }, new Async.Done<PageResult<MangaEntry>>() {
                @Override
                public void done(PageResult<MangaEntry> result, Exception error) {
                    if (!usable() || gen != generation) return;
                    holder.removeAllViews();
                    if (error != null) {
                        SourceException se = SourceException.wrap(error);
                        if (se.kind == SourceException.Kind.CANCELLED) return;
                        setStatus(holder, se.userMessage(), Ui.ERROR);
                    } else if (result.items.isEmpty()) {
                        setStatus(holder, "No results", Ui.TEXT2);
                    } else {
                        List<MangaEntry> top = result.items.size() > 12
                                ? result.items.subList(0, 12) : result.items;
                        holder.addView(Strips.build(activity, top, new MangaClick() {
                            @Override
                            public void onClick(MangaEntry entry) {
                                activity.openDetails(entry);
                            }
                        }));
                    }
                }
            });
        }
    }

    private void setStatus(FrameLayout holder, String message, int color) {
        holder.removeAllViews();
        holder.addView(status(message, color));
    }
}
