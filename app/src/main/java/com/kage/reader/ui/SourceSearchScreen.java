package com.kage.reader.ui;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.AbsListView;
import android.widget.AdapterView;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import com.kage.reader.KageApp;
import com.kage.reader.MainActivity;
import com.kage.reader.core.Async;
import com.kage.reader.core.SearchStore;
import com.kage.reader.sources.CancellationToken;
import com.kage.reader.sources.MangaEntry;
import com.kage.reader.sources.MangaSource;
import com.kage.reader.sources.PageResult;
import com.kage.reader.sources.SourceException;
import com.kage.reader.sources.SourceInfo;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Search page of one source, opened from the search icon of that source's catalogue. Titles are looked up
 * in this source only, live while typing (a short pause after each keystroke), and shown in the same
 * cover grid as the catalogue. Saved searches of this source are listed while the box is empty.
 */
public final class SourceSearchScreen extends Screen {
    private static final long TYPING_PAUSE_MS = 350;

    private final String sourceId;
    private final String initialQuery;
    private String sourceName = "";
    private MangaSource source;

    private EditText input;
    private View clearButton;
    private MangaGridAdapter adapter;
    private GridView grid;
    private FrameLayout stateHolder;
    private ProgressBar footerSpinner;
    private TextView retryFooter;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable pendingSearch = new Runnable() {
        @Override
        public void run() {
            startSearch(input.getText().toString().trim());
        }
    };
    private final Set<String> seen = new HashSet<>();
    private CancellationToken token = new CancellationToken().allowInteractiveVerification();
    private String activeQuery = "";
    private int generation = 0;
    private int page = 1;
    private boolean hasNext = true;
    private boolean loading = false;

    public SourceSearchScreen(MainActivity activity, String sourceId) {
        this(activity, sourceId, "");
    }
    public SourceSearchScreen(MainActivity activity, String sourceId, String query) {
        super(activity);
        this.sourceId = sourceId;
        this.initialQuery = query == null ? "" : query;
    }

    private String historyKey() {
        return "source-" + sourceId;
    }

    @Override
    protected View build() {
        KageApp app = KageApp.get();
        source = app.registry().getConnector(sourceId);
        SourceInfo info = app.registry().effectiveInfo(sourceId);
        sourceName = info != null ? info.name : sourceId;

        LinearLayout page = Ui.vertical(activity);

        LinearLayout bar = Ui.horizontal(activity);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(0, Ui.dp(activity, 6), 0, Ui.dp(activity, 8));
        IconView back = new IconView(activity, IconView.Kind.BACK, Ui.TEXT);
        back.setPadding(Ui.dp(activity, 14), Ui.dp(activity, 14), Ui.dp(activity, 14), Ui.dp(activity, 14));
        back.setContentDescription("Back");
        back.setBackground(Ui.interactive(activity, 0x00000000, 26));
        back.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                hideKeyboard();
                activity.pop();
            }
        });
        bar.addView(back, new LinearLayout.LayoutParams(Ui.dp(activity, 52), Ui.dp(activity, 52)));

        input = new EditText(activity);
        input.setHint("Search " + sourceName);
        input.setHintTextColor(Ui.TEXT2);
        input.setTextColor(Ui.TEXT);
        input.setSingleLine(true);
        input.setTextSize(16);
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        input.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        input.setBackground(null);
        input.setPadding(Ui.dp(activity, 8), 0, Ui.dp(activity, 8), 0);
        input.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override
            public boolean onEditorAction(TextView v, int actionId, KeyEvent event) {
                if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                    String q = input.getText().toString().trim();
                    if (q.isEmpty()) return true;
                    hideKeyboard();
                    SearchStore.addQuery(historyKey(), q);
                    handler.removeCallbacks(pendingSearch);
                    startSearch(q);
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
        bar.addView(input, new LinearLayout.LayoutParams(0, Ui.dp(activity, 48), 1));

        FrameLayout clear = new FrameLayout(activity);
        clear.setBackground(Ui.interactive(activity, 0x00000000, 24));
        clear.setContentDescription("Clear");
        clear.addView(new IconView(activity, IconView.Kind.CLOSE, Ui.TEXT),
                new FrameLayout.LayoutParams(Ui.dp(activity, 22), Ui.dp(activity, 22), Gravity.CENTER));
        clear.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                input.setText("");
            }
        });
        clear.setVisibility(View.GONE);
        clearButton = clear;
        bar.addView(clear, new LinearLayout.LayoutParams(Ui.dp(activity, 48), Ui.dp(activity, 48)));
        page.addView(bar);

        View line = new View(activity);
        line.setBackgroundColor(Ui.DIVIDER);
        page.addView(line, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(activity, 1)));

        FrameLayout frame = new FrameLayout(activity);
        adapter = new MangaGridAdapter(activity);
        grid = new GridView(activity);
        Ui.configureMangaGrid(grid, adapter);
        grid.setVerticalSpacing(Ui.dp(activity, 14));
        grid.setHorizontalSpacing(Ui.dp(activity, 10));
        grid.setPadding(Ui.dp(activity, 16), Ui.dp(activity, 12), Ui.dp(activity, 16), Ui.dp(activity, 72));
        grid.setClipToPadding(false);
        grid.setSelector(android.R.color.transparent);
        grid.setAdapter(adapter);
        grid.setVisibility(View.GONE);
        grid.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> p, View v, int position, long id) {
                hideKeyboard();
                if (!activeQuery.isEmpty()) SearchStore.addQuery(historyKey(), activeQuery);
                if (position >= 0 && position < adapter.items().size()) activity.openDetails(adapter.items().get(position));
            }
        });
        grid.setOnScrollListener(new AbsListView.OnScrollListener() {
            @Override
            public void onScrollStateChanged(AbsListView view, int scrollState) {}

            @Override
            public void onScroll(AbsListView view, int first, int visible, int total) {
                if (total > 0 && first + visible >= total - 6) loadMore();
            }
        });
        frame.addView(grid, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        stateHolder = new FrameLayout(activity);
        frame.addView(stateHolder, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        footerSpinner = Ui.spinner(activity);
        footerSpinner.setPadding(Ui.dp(activity, 6), Ui.dp(activity, 6), Ui.dp(activity, 6), Ui.dp(activity, 6));
        footerSpinner.setBackground(Ui.round(activity, Ui.PANEL, 20));
        footerSpinner.setVisibility(View.GONE);
        FrameLayout.LayoutParams fsp = new FrameLayout.LayoutParams(
                Ui.dp(activity, 40), Ui.dp(activity, 40), Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        fsp.bottomMargin = Ui.dp(activity, 16);
        frame.addView(footerSpinner, fsp);

        retryFooter = Ui.text(activity, "Could not load more \u2014 tap to retry", 13, Ui.TEXT, false);
        retryFooter.setGravity(Gravity.CENTER);
        retryFooter.setPadding(Ui.dp(activity, 18), Ui.dp(activity, 10), Ui.dp(activity, 18), Ui.dp(activity, 10));
        retryFooter.setBackground(Ui.interactive(activity, Ui.PANEL_HI, 20));
        retryFooter.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                loadMore();
            }
        });
        retryFooter.setVisibility(View.GONE);
        FrameLayout.LayoutParams rfp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        rfp.bottomMargin = Ui.dp(activity, 16);
        frame.addView(retryFooter, rfp);
        page.addView(frame, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        showIdle();
        if (!initialQuery.isEmpty()) input.setText(initialQuery);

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
    public void onDestroy() {
        handler.removeCallbacks(pendingSearch);
        token.cancel();
        super.onDestroy();
    }

    private void hideKeyboard() {
        InputMethodManager imm = (InputMethodManager) activity.getSystemService(Context.INPUT_METHOD_SERVICE);
        imm.hideSoftInputFromWindow(input.getWindowToken(), 0);
    }

    // ------------------------------------------------------------ query handling

    private void onQueryChanged() {
        String q = input.getText().toString().trim();
        clearButton.setVisibility(input.getText().length() > 0 ? View.VISIBLE : View.GONE);
        handler.removeCallbacks(pendingSearch);
        if (q.isEmpty()) {
            generation++;
            token.cancel();
            loading = false;
            activeQuery = "";
            adapter.items().clear();
            adapter.notifyDataSetChanged();
            footerSpinner.setVisibility(View.GONE);
            retryFooter.setVisibility(View.GONE);
            showIdle();
        } else {
            handler.postDelayed(pendingSearch, TYPING_PAUSE_MS);
        }
    }

    private void startSearch(String q) {
        if (q.isEmpty() || source == null) return;
        generation++;
        token.cancel();
        token = new CancellationToken().allowInteractiveVerification();
        activeQuery = q;
        adapter.items().clear();
        adapter.notifyDataSetChanged();
        seen.clear();
        page = 1;
        hasNext = true;
        loading = false;
        footerSpinner.setVisibility(View.GONE);
        retryFooter.setVisibility(View.GONE);
        showState(Ui.spinner(activity), true);
        loadMore();
    }

    private void loadMore() {
        if (loading || !hasNext || source == null || activeQuery.isEmpty()) return;
        loading = true;
        final int gen = generation;
        final int requested = page;
        final String q = activeQuery;
        final CancellationToken tk = token;
        final MangaSource src = source;
        retryFooter.setVisibility(View.GONE);
        if (!adapter.items().isEmpty()) footerSpinner.setVisibility(View.VISIBLE);
        Async.run(new Async.Work<PageResult<MangaEntry>>() {
            @Override
            public PageResult<MangaEntry> run() throws Exception {
                return src.search(q, requested, tk);
            }
        }, new Async.Done<PageResult<MangaEntry>>() {
            @Override
            public void done(PageResult<MangaEntry> result, Exception error) {
                if (!usable() || gen != generation) return;
                loading = false;
                footerSpinner.setVisibility(View.GONE);
                if (error == null && result == null) error = SourceException.format("The source returned an empty response. Try again.");
                if (error != null) {
                    SourceException se = SourceException.wrap(error);
                    if (se.kind == SourceException.Kind.CANCELLED) return;
                    if (adapter.items().isEmpty()) {
                        if (se.kind == SourceException.Kind.ACCESS_RESTRICTED) {
                            showState(verificationState(), true);
                        } else {
                            showState(Ui.errorState(activity, se.userMessage(), () -> startSearch(input.getText().toString().trim())), true);
                        }
                    } else {
                        retryFooter.setVisibility(View.VISIBLE);
                    }
                    return;
                }
                for (MangaEntry e : result.items) {
                    if (e != null && e.id != null && e.sourceId != null && seen.add(e.id)) adapter.items().add(e);
                }
                hasNext = result.hasNext && !result.items.isEmpty();
                page = requested + 1;
                adapter.notifyDataSetChanged();
                if (adapter.items().isEmpty()) {
                    showState(Ui.emptyState(activity, IconView.Kind.SEARCH, "No results",
                            "Nothing in " + sourceName + " matched \u201C" + q + "\u201D."), true);
                } else {
                    stateHolder.removeAllViews();
                    stateHolder.setVisibility(View.GONE);
                    grid.setVisibility(View.VISIBLE);
                }
            }
        });
    }

    // ------------------------------------------------------------------ states

    private View verificationState() {
        LinearLayout box = Ui.emptyChibi(activity, "Website check");
        TextView label = Ui.text(activity, "Website check needed", 14, Ui.TEXT2, false);
        label.setGravity(Gravity.CENTER);box.addView(label);
        box.addView(Ui.spacer(activity, 10));
        box.addView(Ui.stateAction(activity, "Verify", true, v -> {
            token.cancel();token = new CancellationToken().allowInteractiveVerification();
            final CancellationToken mine = token; final int gen = ++generation;
            showState(Ui.spinner(activity), true);
            Async.run(() -> KageApp.get().browserSessions().verifyVisible(source.getInfo().baseUrl, null, mine), (ok, error) -> {
                if (!usable() || gen != generation || mine.isCancelled()) return;
                if (Boolean.TRUE.equals(ok)) startSearch(input.getText().toString().trim());
                else { showState(verificationState(), true); Ui.verificationFailed(activity); }
            });
        }));
        return box;
    }

    private void showState(View v, boolean centered) {
        stateHolder.removeAllViews();
        if (centered) {
            stateHolder.addView(v, Ui.center());
        } else {
            stateHolder.addView(v, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP));
        }
        stateHolder.setVisibility(View.VISIBLE);
        grid.setVisibility(View.GONE);
    }

    /** Nothing typed: the searches saved for this source, newest first. */
    private void showIdle() {
        List<String> saved = SearchStore.queries(historyKey());
        if (saved.isEmpty()) {
            showState(Ui.emptyState(activity, IconView.Kind.SEARCH, "Search " + sourceName,
                    "Titles appear here while you type."), true);
            return;
        }
        LinearLayout list = Ui.vertical(activity);
        for (final String q : saved) {
            LinearLayout row = Ui.horizontal(activity);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setMinimumHeight(Ui.dp(activity, 56));
            row.setPadding(Ui.dp(activity, 20), 0, Ui.dp(activity, 20), 0);
            row.setBackground(Ui.interactive(activity, 0x00000000, 0));
            row.addView(new IconView(activity, IconView.Kind.HISTORY, Ui.TEXT),
                    new LinearLayout.LayoutParams(Ui.dp(activity, 24), Ui.dp(activity, 24)));
            TextView label = Ui.text(activity, q, 17, Ui.TEXT, false);
            label.setSingleLine(true);
            label.setEllipsize(android.text.TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
            lp.leftMargin = Ui.dp(activity, 20);
            row.addView(label, lp);
            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    input.setText(q);
                    input.setSelection(q.length());
                    hideKeyboard();
                    handler.removeCallbacks(pendingSearch);
                    startSearch(q);
                }
            });
            list.addView(row, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        showState(list, false);
    }
}
