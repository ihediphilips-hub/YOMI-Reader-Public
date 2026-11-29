package com.kage.reader.ui;

import android.content.Context;
import android.view.Gravity;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.kage.reader.KageApp;
import com.kage.reader.MainActivity;
import com.kage.reader.core.Async;
import com.kage.reader.sources.CancellationToken;
import com.kage.reader.sources.Capability;
import com.kage.reader.sources.MangaEntry;
import com.kage.reader.sources.MangaSource;
import com.kage.reader.sources.PageResult;
import com.kage.reader.sources.SourceException;

import java.util.ArrayList;
import java.util.List;

/** Global search across all enabled working sources, grouped by source, failures isolated. */
public final class SearchScreen extends Screen {
    private EditText input;
    private LinearLayout results;
    private int generation = 0;
    private final Handler searchHandler = new Handler(Looper.getMainLooper());
    private Runnable pendingSearch;
    private final List<CancellationToken> tokens = new ArrayList<>();

    public SearchScreen(MainActivity activity) {
        super(activity);
    }

    @Override
    protected View build() {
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
        input.setHint("Search all sources");
        input.setHintTextColor(Ui.TEXT2);
        input.setTextColor(Ui.TEXT);
        input.setSingleLine(true);
        input.setTextSize(16);
        input.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        input.setSelectAllOnFocus(false);
        input.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        input.setBackground(Ui.round(activity, Ui.PANEL, 24));
        input.setPadding(Ui.dp(activity, 18), 0, Ui.dp(activity, 18), 0);
        input.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override
            public boolean onEditorAction(TextView v, int actionId, KeyEvent event) {
                if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                    hideKeyboard();
                    runSearch(input.getText().toString().trim());
                    return true;
                }
                return false;
            }
        });
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(0, Ui.dp(activity, 48), 1);
        ilp.rightMargin = Ui.dp(activity, 4);
        bar.addView(input, ilp);
        input.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (pendingSearch != null) searchHandler.removeCallbacks(pendingSearch);
                final String query = s.toString().trim();
                if (query.isEmpty()) {
                    generation++;
                    cancelAll();
                    showIntro();
                    return;
                }
                if (query.length() < 2) return;
                pendingSearch = new Runnable() {
                    @Override public void run() {
                        if (usable() && input != null && query.equals(input.getText().toString().trim())) {
                            runSearch(query);
                        }
                    }
                };
                searchHandler.postDelayed(pendingSearch, 450);
            }
            @Override public void afterTextChanged(Editable s) {}
        });
        bar.addView(Ui.barIcon(activity, IconView.Kind.SEARCH, v -> {
            hideKeyboard();
            runSearch(input.getText().toString().trim());
        }));
        page.addView(bar);

        ScrollView scroll = new ScrollView(activity);
        results = Ui.vertical(activity);
        scroll.addView(results, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        page.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        showIntro();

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
        cancelAll();
        if (pendingSearch != null) searchHandler.removeCallbacks(pendingSearch);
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

    private void showIntro() {
        results.removeAllViews();
        boolean any = !KageApp.get().sourcesWith(Capability.SEARCH).isEmpty();
        FrameLayout f = new FrameLayout(activity);
        f.addView(Ui.emptyState(activity, IconView.Kind.SEARCH,
                any ? "Search pinned sources" : "No pinned sources yet",
                any ? "Searches the sources you pinned for search and feed. A failing source never blocks the others."
                        : "Pin sources first: Source catalog (in More) has a Search & feed switch per source, "
                        + "or long-press a source tile."), Ui.center());
        results.addView(f, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(activity, 360)));
    }

    private void runSearch(final String q) {
        if (q.isEmpty()) return;
        generation++;
        final int gen = generation;
        cancelAll();
        List<MangaSource> sources = KageApp.get().sourcesWith(Capability.SEARCH);
        if (sources.isEmpty()) {
            showIntro();
            return;
        }
        results.removeAllViews();
        for (final MangaSource source : sources) {
            final String id = source.getInfo().id;
            LinearLayout head = Ui.horizontal(activity);
            head.setGravity(Gravity.CENTER_VERTICAL);
            head.setPadding(Ui.dp(activity, 16), Ui.dp(activity, 12), Ui.dp(activity, 16), 0);
            LinearLayout sourceLabel = Ui.vertical(activity);
            TextView sourceTitle = Ui.text(activity, source.getInfo().name, 16, Ui.TEXT, true);
            sourceTitle.setMaxLines(2);
            sourceTitle.setEllipsize(android.text.TextUtils.TruncateAt.END);
            sourceLabel.addView(sourceTitle);
            if (!source.getInfo().language.isEmpty()) {
                sourceLabel.addView(Ui.text(activity, source.getInfo().language.toUpperCase(java.util.Locale.ROOT), 12, Ui.TEXT2, false));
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
            setStatus(holder, "Searching…", Ui.TEXT2);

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
        TextView t = Ui.text(activity, message, 14, color, false);
        t.setPadding(Ui.dp(activity, 16), Ui.dp(activity, 10), Ui.dp(activity, 16), Ui.dp(activity, 14));
        holder.addView(t);
    }
}
