package com.kage.reader.ui;

import android.content.Context;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.kage.reader.KageApp;
import com.kage.reader.MainActivity;
import com.kage.reader.core.Async;
import com.kage.reader.database.MangaRecord;
import com.kage.reader.sources.Capability;
import com.kage.reader.sources.MangaEntry;
import com.kage.reader.sources.MangaSource;
import com.kage.reader.sources.SourceException;
import com.kage.reader.sources.repo.ConcurrentSearch;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Global search across sources, and the "find this title elsewhere" step of Migrate. Sources are
 * queried a few at a time (Browse Settings), each one succeeds or fails on its own, and results
 * appear as they arrive. Pinned sources are searched when there are any, otherwise every
 * searchable source in the selected languages.
 */
public final class BrowseSearchScreen extends Screen {
    private static final int MAX_PER_SOURCE = 12;

    private final MangaRecord migrateFrom;
    private final String initialQuery;

    private EditText input;
    private LinearLayout results;
    private LinearLayout problems;
    private TextView summary;
    private FrameLayout stateHolder;
    private FrameLayout emptyHolder;
    private ScrollView scroll;
    private ConcurrentSearch search;
    private int generation;

    private int total, done, hits, empty, failed;

    public BrowseSearchScreen(MainActivity activity, String initialQuery) {
        super(activity);
        this.migrateFrom = null;
        this.initialQuery = initialQuery == null ? "" : initialQuery;
    }

    /** Migrate mode: search for {@code from}'s title in every other source. */
    public BrowseSearchScreen(MainActivity activity, MangaRecord from) {
        super(activity);
        this.migrateFrom = from;
        this.initialQuery = from.title == null ? "" : from.title;
    }

    @Override
    protected View build() {
        LinearLayout page = Ui.vertical(activity);
        page.setBackgroundColor(Ui.BG);
        LinearLayout bar = Ui.topBar(activity, "", new Runnable() {
            @Override public void run() {
                hideKeyboard();
                activity.pop();
            }
        });
        bar.findViewWithTag("title").setVisibility(View.GONE);
        input = new EditText(activity);
        input.setHint(migrateFrom == null ? "Global search" : "Find in another source");
        input.setHintTextColor(Ui.TEXT2);
        input.setTextColor(Ui.TEXT);
        input.setTextSize(16*Ui.TEXT_SCALE);
        input.setSingleLine(true);
        input.setBackground(null);
        input.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        input.setText(initialQuery);
        input.setSelection(initialQuery.length());
        input.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override public boolean onEditorAction(TextView v, int actionId, android.view.KeyEvent event) {
                if (actionId == EditorInfo.IME_ACTION_SEARCH || actionId == EditorInfo.IME_NULL) {
                    submit(input.getText().toString().trim());
                    return true;
                }
                return false;
            }
        });
        bar.addView(input, 1, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        bar.addView(Ui.barIcon(activity, IconView.Kind.SEARCH, new View.OnClickListener() {
            @Override public void onClick(View v) { submit(input.getText().toString().trim()); }
        }));
        page.addView(bar);

        summary = Ui.text(activity, "", 13, Ui.TEXT2, false);
        summary.setPadding(Ui.dp(activity, 16), Ui.dp(activity, 4), Ui.dp(activity, 16), Ui.dp(activity, 8));
        summary.setVisibility(View.GONE);
        page.addView(summary);

        stateHolder = new FrameLayout(activity);
        LinearLayout column = Ui.vertical(activity);
        results = Ui.vertical(activity);
        problems = Ui.vertical(activity);
        column.addView(results);
        column.addView(problems);
        column.setPadding(0, 0, 0, Ui.dp(activity, 24));
        scroll = new ScrollView(activity);
        scroll.addView(column);
        stateHolder.addView(scroll, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        emptyHolder = new FrameLayout(activity);
        emptyHolder.setVisibility(View.GONE);
        stateHolder.addView(emptyHolder, new FrameLayout.LayoutParams(-1, -1));
        page.addView(stateHolder, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        showIdle();
        if (!initialQuery.isEmpty() && migrateFrom != null) submit(initialQuery);
        return page;
    }

    private void showIdle() {
        results.removeAllViews();
        problems.removeAllViews();
        summary.setVisibility(View.GONE);
        showEmpty(migrateFrom == null ? "Search for a manga." : "Find this title in another source.");
    }

    @Override
    public void onDestroy() {
        generation++;
        if (search != null) search.cancel();
        super.onDestroy();
    }

    private void hideKeyboard() {
        InputMethodManager imm = (InputMethodManager) activity.getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null && input != null) imm.hideSoftInputFromWindow(input.getWindowToken(), 0);
    }

    // ----------------------------------------------------------------- search

    private void submit(final String query) {
        if (query.isEmpty()) return;
        hideKeyboard();
        generation++;
        final int gen = generation;
        if (search != null) search.cancel();
        results.removeAllViews();
        problems.removeAllViews();
        emptyHolder.removeAllViews();
        emptyHolder.setVisibility(View.GONE);
        scroll.setVisibility(View.VISIBLE);
        total = done = hits = empty = failed = 0;

        KageApp app = KageApp.get();
        List<MangaSource> eligible = new ArrayList<>();
        List<MangaSource> pinned = new ArrayList<>();
        for (MangaSource s : app.registry().getWorking()) {
            if (!s.getInfo().supports(Capability.SEARCH)) continue;
            if (!com.kage.reader.core.PluginManager.get().visible(s.getInfo().id)) continue;
            if (migrateFrom != null && s.getInfo().id.equals(migrateFrom.sourceId)) continue;
            String lang = s.getInfo().language == null ? "" : s.getInfo().language.toLowerCase(Locale.ROOT);
            if (!app.browsePrefs().languageEnabled(lang)) continue;
            eligible.add(s);
            if (app.isEnabled(s.getInfo().id)) pinned.add(s);
        }
        final List<MangaSource> chosen = pinned.isEmpty() ? eligible : pinned;
        if (chosen.isEmpty()) {
            summary.setVisibility(View.GONE);
            showEmpty("No searchable sources. Check Browse Settings.");
            return;
        }
        total = chosen.size();
        final String scope = pinned.isEmpty()
                ? "No sources are pinned, so all " + total + " searchable sources are used."
                : "Searching your " + total + " pinned source" + (total == 1 ? "" : "s") + ".";
        summary.setVisibility(View.VISIBLE);
        updateSummary(scope);

        search = new ConcurrentSearch();
        search.start(chosen, query, app.browsePrefs().concurrentSearches(), new ConcurrentSearch.Listener() {
            @Override public void onSourceStarted(MangaSource source) { }

            @Override public void onSourceResult(final MangaSource source, final List<MangaEntry> items) {
                Async.main(new Runnable() {
                    @Override public void run() {
                        if (!usable() || gen != generation) return;
                        done++;
                        if (items.isEmpty()) {
                            empty++;
                        } else {
                            hits++;
                            addSection(source, items);
                        }
                        updateSummary(scope);
                    }
                });
            }

            @Override public void onSourceError(final MangaSource source, final Exception error) {
                Async.main(new Runnable() {
                    @Override public void run() {
                        if (!usable() || gen != generation) return;
                        done++;
                        failed++;
                        addProblem(source, error);
                        updateSummary(scope);
                    }
                });
            }

            @Override public void onFinished(final int succeeded, final int failedCount, boolean cancelled) {
                Async.main(new Runnable() {
                    @Override public void run() {
                        if (!usable() || gen != generation) return;
                        updateSummary(scope);
                        if (hits == 0) {
                            if (failed > 0) showEmpty(Ui.errorState(activity,
                                    "Search failed. Check your connection.", () -> submit(query)));
                            else showEmpty("No results found.");
                        }
                    }
                });
            }
        });
    }

    private void showEmpty(String context) { showEmpty(Ui.emptyChibi(activity, context)); }

    private void showEmpty(View state) {
        emptyHolder.removeAllViews();
        emptyHolder.addView(state, Ui.center());
        emptyHolder.setVisibility(View.VISIBLE);
        scroll.setVisibility(View.GONE);
    }

    private void updateSummary(String scope) {
        StringBuilder sb = new StringBuilder(scope).append("\n");
        sb.append(done < total ? "Searched " + done + " of " + total : "Finished: " + total + " searched");
        sb.append(" · ").append(hits).append(" with results");
        if (empty > 0) sb.append(" · ").append(empty).append(" empty");
        if (failed > 0) sb.append(" · ").append(failed).append(" failed");
        summary.setText(sb.toString());
    }

    // ---------------------------------------------------------------- results

    private void addSection(MangaSource source, List<MangaEntry> items) {
        results.addView(BrowseUi.sectionHeader(activity, source.getInfo().name + " · " + items.size()
                + (items.size() > MAX_PER_SOURCE ? " (showing " + MAX_PER_SOURCE + ")" : "")));
        int n = Math.min(MAX_PER_SOURCE, items.size());
        for (int i = 0; i < n; i++) results.addView(entryRow(items.get(i)));
    }

    private View entryRow(final MangaEntry entry) {
        ImageView cover = new ImageView(activity);
        cover.setScaleType(ImageView.ScaleType.CENTER_CROP);
        cover.setBackground(Ui.round(activity, Ui.PANEL_HI, 6));
        cover.setClipToOutline(true);
        cover.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(activity, 44), Ui.dp(activity, 62)));
        KageApp.get().images().load(cover, entry.coverUrl, Ui.dp(activity, 88),
                KageApp.get().imageHeaders(entry.sourceId), null);
        String sub = migrateFrom == null ? "" : "Tap to add this to your Library";
        LinearLayout row = BrowseUi.row(activity, cover, entry.title, sub);
        row.setMinimumHeight(Ui.dp(activity, 76));
        row.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (migrateFrom == null) activity.openDetails(entry);
                else confirmMigrate(entry);
            }
        });
        return row;
    }

    private void addProblem(MangaSource source, Exception error) {
        if (problems.getChildCount() == 0) problems.addView(BrowseUi.sectionHeader(activity, "Sources that failed"));
        String why = error instanceof SourceException && error.getMessage() != null ? error.getMessage()
                : error.getMessage() != null ? error.getMessage() : error.getClass().getSimpleName();
        TextView t = Ui.text(activity, source.getInfo().name + ": " + why, 13, Ui.ERROR, false);
        t.setPadding(Ui.dp(activity, 16), Ui.dp(activity, 4), Ui.dp(activity, 16), Ui.dp(activity, 4));
        t.setMaxLines(3);
        t.setEllipsize(TextUtils.TruncateAt.END);
        problems.addView(t);
    }

    // ---------------------------------------------------------------- migrate

    private void confirmMigrate(final MangaEntry entry) {
        String target = KageApp.get().registry().getInfo(entry.sourceId) != null
                ? KageApp.get().registry().getInfo(entry.sourceId).name : entry.sourceId;
        Ui.confirm(activity, "Add to Library",
                "Add \"" + entry.title + "\" from " + target + " to your Library?\n\n"
                        + "\"" + migrateFrom.title + "\" is not removed. Its history, bookmarks, downloads and reading progress "
                        + "stay with the original, because chapters differ between sources.",
                "Add", new Runnable() {
                    @Override public void run() { migrate(entry); }
                });
    }

    private void migrate(final MangaEntry entry) {
        Async.run(new Async.Work<Boolean>() {
            @Override public Boolean run() {
                MangaRecord record = new MangaRecord(entry.sourceId, entry.id, entry.title);
                record.coverUrl = entry.coverUrl;
                long id = KageApp.get().db().upsertManga(record);
                KageApp.get().db().setFavourite(id, true);
                return true;
            }
        }, new Async.Done<Boolean>() {
            @Override public void done(Boolean ok, Exception error) {
                if (error != null) {
                    com.kage.reader.ui.Ui.notice(activity,"Could not add to Library: " + error.getMessage());
                    return;
                }
                com.kage.reader.ui.Ui.notice(activity,"\"" + entry.title + "\" added to your Library");
                if (usable()) activity.pop();
            }
        });
    }
}
