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
import com.kage.reader.core.PluginManager;
import com.kage.reader.core.UpdateChecker;
import com.kage.reader.sources.repo.ConcurrentSearch;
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
        BROWSE("browse", "Enter manga title, genre or source");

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
    private LinearLayout resultTitle;
    private TextView resultQuery;
    private FrameLayout spinnerHolder;
    private ConcurrentSearch search;
    private boolean inResults = false;
    private FrameLayout clearBox;
    private final List<MangaRecord> localRecords = new ArrayList<>();
    private final LinkedHashSet<String> liveTitles = new LinkedHashSet<>();
    private int suggestGen = 0;
    private Runnable suggestTask;
    private int pending = 0, hitCount = 0, errorCount = 0;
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
                } else if (inResults) {
                    leaveResults();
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

        resultTitle = Ui.vertical(activity);
        resultTitle.setGravity(Gravity.CENTER_VERTICAL);
        resultTitle.setPadding(Ui.dp(activity, 8), 0, Ui.dp(activity, 8), 0);
        resultQuery = Ui.text(activity, "", 20, Ui.TEXT, false);
        resultQuery.setSingleLine(true);
        resultQuery.setEllipsize(TextUtils.TruncateAt.END);
        resultTitle.addView(resultQuery);
        resultTitle.addView(Ui.text(activity, "Search results", 18, Ui.TEXT, true));
        resultTitle.setVisibility(View.GONE);
        resultTitle.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { leaveResults(); }
        });
        bar.addView(resultTitle, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));

        countLabel = Ui.text(activity, "", 18, Ui.TEXT, true);
        countLabel.setGravity(Gravity.CENTER_VERTICAL);
        countLabel.setPadding(Ui.dp(activity, 8), 0, Ui.dp(activity, 8), 0);
        countLabel.setVisibility(View.GONE);
        bar.addView(countLabel, new LinearLayout.LayoutParams(0, Ui.dp(activity, 48), 1));

        clearBox = new FrameLayout(activity);
        clearBox.setBackground(Ui.interactive(activity, 0x00000000, 24));
        clearBox.setContentDescription("Clear");
        clearBox.addView(new IconView(activity, IconView.Kind.CLOSE, Ui.TEXT),
                new FrameLayout.LayoutParams(Ui.dp(activity, 22), Ui.dp(activity, 22), Gravity.CENTER));
        clearBox.setVisibility(View.GONE);
        clearBox.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                input.setText("");
                input.requestFocus();
            }
        });
        bar.addView(clearBox, new LinearLayout.LayoutParams(Ui.dp(activity, 48), Ui.dp(activity, 48)));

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
        LinearLayout column = Ui.vertical(activity);
        results = Ui.vertical(activity);
        column.addView(results, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        spinnerHolder = new FrameLayout(activity);
        spinnerHolder.addView(Ui.spinner(activity), new FrameLayout.LayoutParams(
                Ui.dp(activity, 32), Ui.dp(activity, 32), Gravity.CENTER));
        spinnerHolder.setPadding(0, Ui.dp(activity, 20), 0, Ui.dp(activity, 28));
        spinnerHolder.setVisibility(View.GONE);
        column.addView(spinnerHolder, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        scroll.addView(column, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        page.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        stripHolder = new FrameLayout(activity);
        if (mode == Mode.BROWSE) loadLocalTitles();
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
        if (search != null) search.cancel();
        search = null;
        if (spinnerHolder != null) spinnerHolder.setVisibility(View.GONE);
    }

    /** Back from the results: the search bar and the suggestions return, the typed title is kept. */
    private void leaveResults() {
        inResults = false;
        generation++;
        cancelAll();
        updateBar();
        String q = input.getText().toString().trim();
        if (q.isEmpty()) showIdle(); else renderSuggestions(q);
        input.requestFocus();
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
        updateBar();
        if (q.isEmpty()) {
            generation++;
            suggestGen++;
            liveTitles.clear();
            cancelAll();
            showIdle();
        } else if (mode != Mode.BROWSE) {
            showLocal(q);
        } else if (!inResults) {
            liveTitles.clear();
            renderSuggestions(q);
            scheduleLiveSuggestions(q);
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

    /** Runs a search as if the user had typed it (used by the details screen's Find similar / Alternatives). */
    public void searchFor(String q) {
        if (q == null || q.trim().isEmpty()) return;
        getView();
        applyQuery(q.trim());
    }

    // ------------------------------------------------------------ idle content

    private void showIdle() {
        results.removeAllViews();
        spinnerHolder.setVisibility(View.GONE);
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

    // ------------------------------------------------------------ suggestions while typing

    private void loadLocalTitles() {
        Async.run(new Async.Work<List<MangaRecord>>() {
            @Override public List<MangaRecord> run() {
                List<MangaRecord> out = new ArrayList<>(KageApp.get().db().listFavourites());
                for (HistoryRecord h : KageApp.get().db().listHistory()) out.add(h.manga);
                return out;
            }
        }, new Async.Done<List<MangaRecord>>() {
            @Override public void done(List<MangaRecord> r, Exception e) {
                if (r != null) {
                    localRecords.clear();
                    localRecords.addAll(r);
                }
                String q = input == null ? "" : input.getText().toString().trim();
                if (usable() && !q.isEmpty() && !inResults) renderSuggestions(q);
            }
        });
    }

    /** Instant suggestions: matching covers, matching titles, saved searches and sources. */
    private void renderSuggestions(final String q) {
        results.removeAllViews();
        spinnerHolder.setVisibility(View.GONE);
        String needle = q.toLowerCase(Locale.ROOT);

        // titles we already know (library, history, covers shown before), without duplicates
        List<MangaEntry> known = new ArrayList<>();
        Set<String> seenKeys = new HashSet<>();
        for (MangaRecord r : localRecords) {
            if (r == null || r.title == null || !r.title.toLowerCase(Locale.ROOT).contains(needle)) continue;
            if (seenKeys.add(r.sourceId + "/" + r.sourceMangaId)) known.add(Records.entryOf(r));
        }
        synchronized (POOL) {
            for (MangaEntry e : POOL) {
                if (e.title == null || !e.title.toLowerCase(Locale.ROOT).contains(needle)) continue;
                if (seenKeys.add(e.sourceId + "/" + e.id)) known.add(e);
            }
        }
        // 1. search-all row, always first
        results.addView(suggestionRow(IconView.Kind.SEARCH, "Search \"" + q + "\" in all sources", q));
        // 2. covers of matching titles
        List<MangaEntry> covers = new ArrayList<>();
        for (MangaEntry e : known) {
            if (e.coverUrl != null && !e.coverUrl.isEmpty()) covers.add(e);
            if (covers.size() >= 10) break;
        }
        if (!covers.isEmpty()) {
            results.addView(Strips.build(activity, covers, new MangaClick() {
                @Override public void onClick(MangaEntry entry) {
                    hideKeyboard();
                    activity.openDetails(entry);
                }
            }));
        }
        // 3. text suggestions: saved searches, known titles, titles found by sources while typing
        LinkedHashSet<String> texts = new LinkedHashSet<>();
        Set<String> lower = new HashSet<>();
        lower.add(needle);
        for (String saved : SearchStore.queries(mode.key)) {
            if (saved.toLowerCase(Locale.ROOT).contains(needle) && lower.add(saved.toLowerCase(Locale.ROOT))) {
                results.addView(suggestionRow(IconView.Kind.HISTORY, saved, saved));
            }
        }
        for (MangaEntry e : known) {
            if (e.title != null && lower.add(e.title.toLowerCase(Locale.ROOT))) texts.add(e.title);
            if (texts.size() >= 4) break;
        }
        for (String t : liveTitles) {
            if (texts.size() >= 12) break;
            if (lower.add(t.toLowerCase(Locale.ROOT))) texts.add(t);
        }
        for (String t : texts) results.addView(suggestionRow(IconView.Kind.SEARCH, t, t));
        // 4. sources whose name matches
        List<SourceInfo> found = new ArrayList<>();
        for (MangaSource src : KageApp.get().registry().getWorking()) {
            SourceInfo info = src.getInfo();
            if (info.name.toLowerCase(Locale.ROOT).contains(needle)) found.add(info);
        }
        Collections.sort(found, new Comparator<SourceInfo>() {
            @Override public int compare(SourceInfo a, SourceInfo b) { return a.name.compareToIgnoreCase(b.name); }
        });
        for (int i = 0; i < found.size() && i < 8; i++) results.addView(sourceRow(found.get(i)));
    }

    private View suggestionRow(IconView.Kind icon, String label, final String query) {
        LinearLayout row = Ui.horizontal(activity);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(Ui.dp(activity, 56));
        row.setPadding(Ui.dp(activity, 16), 0, Ui.dp(activity, 8), 0);
        row.setBackground(Ui.interactive(activity, 0x00000000, 0));
        row.addView(new IconView(activity, icon, Ui.TEXT2),
                new LinearLayout.LayoutParams(Ui.dp(activity, 24), Ui.dp(activity, 24)));
        TextView t = Ui.text(activity, label, 17, Ui.TEXT, false);
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        t.setPadding(Ui.dp(activity, 20), 0, Ui.dp(activity, 8), 0);
        row.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        row.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { applyQuery(query); }
        });
        return row;
    }

    /** After a short pause in typing, ask a few quick sources for matching titles to suggest. */
    private void scheduleLiveSuggestions(final String q) {
        if (suggestTask != null) input.removeCallbacks(suggestTask);
        final int gen = ++suggestGen;
        suggestTask = new Runnable() {
            @Override public void run() {
                if (!usable() || gen != suggestGen || inResults) return;
                List<MangaSource> picks = new ArrayList<>();
                for (MangaSource src : orderedSearchSources()) {
                    picks.add(src);
                    if (picks.size() >= 4) break;
                }
                for (final MangaSource src : picks) {
                    final CancellationToken token = new CancellationToken();
                    tokens.add(token);
                    Async.run(new Async.Work<PageResult<MangaEntry>>() {
                        @Override public PageResult<MangaEntry> run() throws Exception {
                            return src.search(q, 1, token);
                        }
                    }, new Async.Done<PageResult<MangaEntry>>() {
                        @Override public void done(PageResult<MangaEntry> r, Exception e) {
                            if (e != null || r == null || !usable() || gen != suggestGen || inResults) return;
                            int n = 0;
                            for (MangaEntry m : r.items) {
                                if (m.title != null && !m.title.isEmpty()) liveTitles.add(m.title);
                                if (++n >= 4) break;
                            }
                            renderSuggestions(input.getText().toString().trim());
                        }
                    });
                }
            }
        };
        input.postDelayed(suggestTask, 350);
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
        input.setVisibility(sel || inResults ? View.GONE : View.VISIBLE);
        clearBox.setVisibility(!sel && !inResults && input.getText().length() > 0 ? View.VISIBLE : View.GONE);
        resultTitle.setVisibility(!sel && inResults ? View.VISIBLE : View.GONE);
        countLabel.setVisibility(sel ? View.VISIBLE : View.GONE);
        countLabel.setText((selQueries.size() + selSources.size()) + " selected");
        backIcon.setKind(sel ? IconView.Kind.CLOSE : IconView.Kind.BACK);
        if (!sel && inResults) resultQuery.setText(input.getText().toString().trim());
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

    /** Shows the strip at once from what is already known; fetches more in the background if needed. */
    private void loadStrip() {
        stripHolder.removeAllViews();
        List<MangaEntry> have = poolSnapshot();
        if (!have.isEmpty()) showStrip(have);
        if (have.size() >= 12) return;
        final boolean alreadyShown = !have.isEmpty();
        fetchStrip(new Runnable() {
            @Override
            public void run() {
                if (alreadyShown || !usable()) return;
                List<MangaEntry> now = poolSnapshot();
                if (!now.isEmpty()) showStrip(now);
            }
        });
    }

    /**
     * Starts fetching the random covers in the background, so they are ready before the first
     * search screen is opened. Called once while the opening animation plays.
     */
    public static void warmUp() {
        synchronized (POOL) {
            if (warmed) return;
            warmed = true;
        }
        fetchStrip(null);
    }

    private static boolean warmed = false;
    private static boolean fetching = false;                       // main thread only
    private static final List<Runnable> WAITING = new ArrayList<>(); // main thread only

    private static final String CACHE_PREFS = "yomi_search_strip";
    private static final String CACHE_KEY = "entries";

    private static List<MangaEntry> poolSnapshot() {
        synchronized (POOL) {
            if (POOL.isEmpty()) POOL.addAll(readCache());
            return new ArrayList<>(POOL);
        }
    }

    /** Covers saved by the last run, so the strip can appear instantly on the first search after launch. */
    private static List<MangaEntry> readCache() {
        List<MangaEntry> out = new ArrayList<>();
        try {
            String raw = KageApp.get().getSharedPreferences(CACHE_PREFS, Context.MODE_PRIVATE)
                    .getString(CACHE_KEY, null);
            if (raw == null) return out;
            org.json.JSONArray a = new org.json.JSONArray(raw);
            for (int i = 0; i < a.length(); i++) {
                org.json.JSONObject o = a.getJSONObject(i);
                String sourceId = o.optString("s", "");
                String cover = o.optString("c", "");
                if (sourceId.isEmpty() || cover.isEmpty()) continue;
                // a source that has since been removed must not leave a card behind
                if (KageApp.get().registry().getConnector(sourceId) == null) continue;
                out.add(new MangaEntry(sourceId, o.optString("i", ""), o.optString("t", ""), cover));
            }
        } catch (Exception ignored) {
            // an unreadable cache is simply ignored; the strip is fetched instead
        }
        return out;
    }

    private static void writeCache(List<MangaEntry> entries) {
        try {
            org.json.JSONArray a = new org.json.JSONArray();
            for (MangaEntry e : entries) {
                org.json.JSONObject o = new org.json.JSONObject();
                o.put("s", e.sourceId);
                o.put("i", e.id);
                o.put("t", e.title);
                o.put("c", e.coverUrl);
                a.put(o);
            }
            KageApp.get().getSharedPreferences(CACHE_PREFS, Context.MODE_PRIVATE)
                    .edit().putString(CACHE_KEY, a.toString()).apply();
        } catch (Exception ignored) {
            // the cache is only a speed-up
        }
    }

    /** One fetch at a time; every caller is told on the main thread when it has finished. */
    private static void fetchStrip(Runnable whenDone) {
        if (whenDone != null) WAITING.add(whenDone);
        if (fetching) return;
        fetching = true;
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
                fetching = false;
                if (result != null && !result.isEmpty()) {
                    List<MangaEntry> toSave;
                    synchronized (POOL) {
                        Set<String> known = new HashSet<>();
                        for (MangaEntry e : POOL) known.add(e.sourceId + "\n" + e.id);
                        for (MangaEntry e : result) {
                            if (known.add(e.sourceId + "\n" + e.id)) POOL.add(e);
                        }
                        while (POOL.size() > 60) POOL.remove(0);
                        toSave = new ArrayList<>(POOL);
                    }
                    writeCache(toSave);
                }
                List<Runnable> waiting = new ArrayList<>(WAITING);
                WAITING.clear();
                for (Runnable r : waiting) r.run();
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
        if (shown == 0) results.addView(Ui.emptyChibi(activity, "No matching titles."));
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

    /** Recently opened sources first, then the rest: the first results appear sooner. */
    private List<MangaSource> orderedSearchSources() {
        List<MangaSource> all = searchSources();
        List<MangaSource> first = new ArrayList<>();
        List<MangaSource> rest = new ArrayList<>(all);
        for (String id : SearchStore.recentSources()) {
            for (MangaSource src : all) {
                if (src.getInfo().id.equals(id) && rest.remove(src)) first.add(src);
            }
        }
        first.addAll(rest);
        return first;
    }

    /** Every working source that can search, in the languages switched on in Browse Settings. */
    private List<MangaSource> searchSources() {
        KageApp app = KageApp.get();
        List<MangaSource> out = new ArrayList<>();
        for (MangaSource s : app.registry().getWorking()) {
            SourceInfo info = s.getInfo();
            if (!info.supports(Capability.SEARCH) || !PluginManager.get().visible(info.id)) continue;
            String lang = info.language == null ? "" : info.language.toLowerCase(Locale.ROOT);
            if (!app.browsePrefs().languageEnabled(lang)) continue;
            out.add(s);
        }
        return out;
    }

    private void runSearch(final String q) {
        if (q.isEmpty()) return;
        generation++;
        final int gen = generation;
        cancelAll();
        inResults = true;
        updateBar();
        results.removeAllViews();
        List<MangaSource> sources = orderedSearchSources();
        if (sources.isEmpty()) {
            FrameLayout f = new FrameLayout(activity);
            f.addView(Ui.emptyState(activity, IconView.Kind.SEARCH, "No sources to search",
                    "Turn on a language in Browse Settings or add a repository."), Ui.center());
            results.addView(f, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(activity, 360)));
            return;
        }
        pending = sources.size();
        hitCount = 0;
        errorCount = 0;
        adjustSpinner();
        search = new ConcurrentSearch();
        search.start(sources, q, Math.max(8, KageApp.get().browsePrefs().concurrentSearches()), new ConcurrentSearch.Listener() {
            @Override public void onSourceStarted(MangaSource source) { }

            @Override public void onSourceResult(final MangaSource source, final List<MangaEntry> items) {
                Async.main(new Runnable() {
                    @Override public void run() {
                        if (!usable() || gen != generation) return;
                        pending--;
                        if (items != null && !items.isEmpty()) {
                            hitCount++;
                            results.addView(sourceHeader(source, q));
                            List<MangaEntry> top = items.size() > 12 ? items.subList(0, 12) : items;
                            results.addView(Strips.build(activity, top, new MangaClick() {
                                @Override public void onClick(MangaEntry entry) { activity.openDetails(entry); }
                            }));
                        }
                        afterSource();
                    }
                });
            }

            @Override public void onSourceError(final MangaSource source, final Exception error) {
                Async.main(new Runnable() {
                    @Override public void run() {
                        if (!usable() || gen != generation) return;
                        pending--;
                        SourceException se = SourceException.wrap(error);
                        if (se.kind != SourceException.Kind.CANCELLED) {
                            errorCount++;
                            results.addView(sourceHeader(source, q));
                            results.addView(errorRow(se.userMessage()));
                        }
                        afterSource();
                    }
                });
            }

            @Override public void onFinished(int succeeded, int failedCount, boolean cancelled) { }
        });
    }

    private void adjustSpinner() {
        spinnerHolder.setVisibility(View.VISIBLE);
        int top = results.getChildCount() == 0 ? Ui.dp(activity, 200) : Ui.dp(activity, 20);
        spinnerHolder.setPadding(0, top, 0, Ui.dp(activity, 28));
    }

    private void afterSource() {
        if (pending > 0) { adjustSpinner(); return; }
        spinnerHolder.setVisibility(View.GONE);
        if (hitCount == 0 && errorCount == 0) results.addView(Ui.emptyChibi(activity, "No results found."));
    }

    private View sourceHeader(final MangaSource source, final String q) {
        final String id = source.getInfo().id;
        LinearLayout head = Ui.horizontal(activity);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(Ui.dp(activity, 16), Ui.dp(activity, 12), Ui.dp(activity, 16), 0);
        TextView sourceTitle = Ui.text(activity, source.getInfo().name, 16, Ui.TEXT, false);
        sourceTitle.setMaxLines(2);
        sourceTitle.setEllipsize(TextUtils.TruncateAt.END);
        head.addView(sourceTitle, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        TextView all = Ui.text(activity, "Show all", 14, Ui.ACCENT, true);
        all.setMinHeight(Ui.dp(activity, 48));
        all.setGravity(Gravity.CENTER);
        all.setPadding(Ui.dp(activity, 12), Ui.dp(activity, 8), Ui.dp(activity, 8), Ui.dp(activity, 8));
        all.setBackground(Ui.interactive(activity, 0x00000000, 20));
        all.setContentDescription("Show all results from " + source.getInfo().name);
        all.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { activity.push(new CatalogScreen(activity, id, q)); }
        });
        head.addView(all);
        return head;
    }

    private View errorRow(String message) {
        LinearLayout row = Ui.horizontal(activity);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(Ui.dp(activity, 16), Ui.dp(activity, 6), Ui.dp(activity, 16), Ui.dp(activity, 10));
        row.addView(new IconView(activity, IconView.Kind.INFO, Ui.ERROR),
                new LinearLayout.LayoutParams(Ui.dp(activity, 28), Ui.dp(activity, 28)));
        TextView t = Ui.text(activity, message, 14, Ui.TEXT2, false);
        t.setPadding(Ui.dp(activity, 16), 0, 0, 0);
        t.setMaxLines(3);
        t.setEllipsize(TextUtils.TruncateAt.END);
        row.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        return row;
    }

    private void setStatus(FrameLayout holder, String message, int color) {
        holder.removeAllViews();
        holder.addView(status(message, color));
    }
}
