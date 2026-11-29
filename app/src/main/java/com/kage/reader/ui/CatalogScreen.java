package com.kage.reader.ui;

import android.content.Context;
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
import android.widget.TextView;
import android.app.AlertDialog;

import com.kage.reader.KageApp;
import com.kage.reader.MainActivity;
import com.kage.reader.core.Async;
import com.kage.reader.sources.CancellationToken;
import com.kage.reader.sources.Capability;
import com.kage.reader.sources.CatalogueOption;
import com.kage.reader.sources.MangaEntry;
import com.kage.reader.sources.MangaSource;
import com.kage.reader.sources.PageResult;
import com.kage.reader.sources.SourceException;
import com.kage.reader.sources.SourceInfo;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** A source's own catalogue inside Yomi: popular, latest and search with load-more paging. */
public final class CatalogScreen extends Screen {
    private enum Mode { POPULAR, LATEST, SEARCH, OPTION }

    private final String sourceId;
    private final String initialQuery;
    private String sourceName = "";
    private MangaSource source;
    private SourceInfo info;

    private Mode mode = Mode.POPULAR;
    private String query = "";
    private String optionUrl, optionTitle;
    private int page = 1;
    private boolean hasNext = true;
    private boolean loading = false;
    private int generation = 0;
    private CancellationToken token = new CancellationToken();
    private final Set<String> seen = new HashSet<>();

    private MangaGridAdapter adapter;
    private GridView grid;
    private FrameLayout stateHolder;
    private TextView footer;
    private TextView titleView;
    private EditText searchInput;
    private TextView popularChip;
    private TextView latestChip;

    public CatalogScreen(MainActivity activity, String sourceId, String initialQuery) {
        super(activity);
        this.sourceId = sourceId;
        this.initialQuery = initialQuery;
    }

    @Override
    protected View build() {
        KageApp app = KageApp.get();
        source = app.registry().getConnector(sourceId);
        info = app.registry().effectiveInfo(sourceId);
        String name = info != null ? info.name : sourceId;
        sourceName = name;

        LinearLayout page = Ui.vertical(activity);
        LinearLayout bar = Ui.topBar(activity, name, new Runnable() {
            @Override
            public void run() {
                activity.pop();
            }
        });
        titleView = (TextView) bar.findViewWithTag("title");
        final boolean canSearch = source != null && info.supports(Capability.SEARCH);
        if (canSearch) {
            bar.addView(Ui.barIcon(activity, IconView.Kind.SEARCH, new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    toggleSearch();
                }
            }));
        }
        if (source != null && info.supports(Capability.FILTERS)) {
            bar.addView(Ui.barIcon(activity, IconView.Kind.SORT, new View.OnClickListener() {
                @Override public void onClick(View v) { showCatalogueOptions(); }
            }));
        }
        page.addView(bar);

        searchInput = new EditText(activity);
        searchInput.setHint("Search " + name);
        searchInput.setHintTextColor(Ui.TEXT2);
        searchInput.setTextColor(Ui.TEXT);
        searchInput.setSingleLine(true);
        searchInput.setTextSize(16);
        searchInput.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        searchInput.setBackground(Ui.round(activity, Ui.PANEL, 24));
        searchInput.setPadding(Ui.dp(activity, 18), 0, Ui.dp(activity, 18), 0);
        searchInput.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override
            public boolean onEditorAction(TextView v, int actionId, KeyEvent event) {
                if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                    submitSearch();
                    return true;
                }
                return false;
            }
        });
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(activity, 48));
        slp.leftMargin = Ui.dp(activity, 16);
        slp.rightMargin = Ui.dp(activity, 16);
        slp.bottomMargin = Ui.dp(activity, 8);
        searchInput.setVisibility(View.GONE);
        page.addView(searchInput, slp);

        boolean hasPopular = source != null && info.supports(Capability.POPULAR);
        boolean hasLatest = source != null && info.supports(Capability.LATEST);
        if (hasPopular && hasLatest) {
            LinearLayout chips = Ui.horizontal(activity);
            chips.setPadding(Ui.dp(activity, 16), 0, Ui.dp(activity, 16), Ui.dp(activity, 8));
            popularChip = sortChip("Popular", Mode.POPULAR);
            latestChip = sortChip("Latest", Mode.LATEST);
            chips.addView(popularChip);
            chips.addView(latestChip);
            page.addView(chips);
        }

        FrameLayout frame = new FrameLayout(activity);
        adapter = new MangaGridAdapter(activity);
        adapter.setAllowInteractiveVerification(true);
        grid = new GridView(activity);
        Ui.configureMangaGrid(grid, adapter);
        grid.setVerticalSpacing(Ui.dp(activity, 14));
        grid.setHorizontalSpacing(Ui.dp(activity, 10));
        grid.setPadding(Ui.dp(activity, 16), Ui.dp(activity, 4), Ui.dp(activity, 16), Ui.dp(activity, 16));
        grid.setClipToPadding(false);
        grid.setSelector(android.R.color.transparent);
        grid.setAdapter(adapter);
        grid.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> p, View v, int position, long id) {
                activity.openDetails(adapter.items().get(position));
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
        page.addView(frame, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        footer = Ui.text(activity, "", 13, Ui.TEXT2, false);
        footer.setGravity(android.view.Gravity.CENTER);
        footer.setPadding(0, Ui.dp(activity, 8), 0, Ui.dp(activity, 8));
        footer.setVisibility(View.GONE);
        TextView refresh=Ui.text(activity,"Refresh catalogue",13,Ui.ACCENT,true);
        refresh.setGravity(android.view.Gravity.CENTER);
        refresh.setMinHeight(Ui.dp(activity, 48));
        refresh.setBackground(Ui.interactive(activity, 0x00000000, 20));
        refresh.setPadding(0,Ui.dp(activity,8),0,Ui.dp(activity,8));
        refresh.setOnClickListener(v -> { if(source!=null){KageApp.get().http().clearTextCache();reloadFirst();} });
        page.addView(refresh);
        page.addView(footer, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        if (source == null) {
            LinearLayout unavailable = Ui.vertical(activity);
            String status = info == null ? "" : info.researchStatus.toUpperCase(java.util.Locale.ROOT);
            String reason;
            if (info == null) reason = "No source record.";
            else if ("UNAVAILABLE".equals(status)) reason = "Domain unavailable.";
            else if ("BLOCKED".equals(status) || "BROWSER_VERIFICATION_PENDING".equals(status)) reason = "Access restricted.";
            else if ("RESEARCH_COMPLETED_IMPLEMENTATION_PENDING".equals(status)) reason = "Implementation pending.";
            else if ("NOT_YET_RESEARCHED".equals(status)) reason = "Not tested yet.";
            else if ("PARTIALLY_VERIFIED".equals(status)) reason = "Partially working.";
            else if ("PARTIALLY_SUPPORTED".equals(status)) reason = "Partially supported.";
            else if ("FIXTURE_BACKED_DEVICE_UNVERIFIED".equals(status)) reason = "Parser tested; device check pending.";
            else if ("WORKING".equals(status)) reason = "Connector available.";
            else if ("UPSTREAM_BROKEN".equals(status)) reason = "Upstream parser marked broken.";
            else reason = !info.researchNote.isEmpty() ? info.researchNote
                        : (!info.note.isEmpty() ? info.note : "No implementation yet.");
            unavailable.addView(Ui.emptyState(activity, IconView.Kind.COMPASS, name, reason));
            if (info != null && info.baseUrl.startsWith("https://")) {
                TextView open = Ui.text(activity, "Open website", 16, Ui.ACCENT, true);
                open.setGravity(android.view.Gravity.CENTER);
                open.setPadding(0, Ui.dp(activity, 12), 0, Ui.dp(activity, 12));
                open.setOnClickListener(v -> {
                    try { activity.startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(info.baseUrl))); }
                    catch (android.content.ActivityNotFoundException e) { android.widget.Toast.makeText(activity, "No browser is installed", android.widget.Toast.LENGTH_SHORT).show(); }
                });
                unavailable.addView(open);
            }
            showState(unavailable);
            return page;
        }

        if (initialQuery != null && !initialQuery.isEmpty()) {
            mode = Mode.SEARCH;
            query = initialQuery;
            searchInput.setText(initialQuery);
            searchInput.setVisibility(View.VISIBLE);
        } else if (hasPopular) {
            mode = Mode.POPULAR;
        } else if (hasLatest) {
            mode = Mode.LATEST;
        } else if (canSearch) {
            showState(Ui.emptyState(activity, IconView.Kind.SEARCH, "Search this source",
                    "This source has no browsable catalogue. Use the search icon to find titles."));
            return page;
        } else {
            showState(Ui.emptyState(activity, IconView.Kind.COMPASS, name,
                    "This source does not provide any catalogue operations yet."));
            return page;
        }
        updateChrome();
        reloadFirst();
        return page;
    }

    @Override
    public void onDestroy() {
        token.cancel();
        super.onDestroy();
    }

    // --------------------------------------------------------------- chrome

    private TextView sortChip(String label, final Mode target) {
        TextView t = Ui.text(activity, label, 13, Ui.TEXT, true);
        t.setGravity(android.view.Gravity.CENTER);
        t.setMinHeight(Ui.dp(activity, 48));
        t.setPadding(Ui.dp(activity, 18), 0, Ui.dp(activity, 18), 0);
        t.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (mode == target) return;
                mode = target;
                query = "";
                searchInput.setText("");
                updateChrome();
                reloadFirst();
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.rightMargin = Ui.dp(activity, 8);
        t.setLayoutParams(lp);
        return t;
    }

    private void updateChrome() {
        if (popularChip != null) {
            popularChip.setBackground(Ui.interactive(activity, mode == Mode.POPULAR ? Ui.PILL : Ui.PANEL, 20));
            latestChip.setBackground(Ui.interactive(activity, mode == Mode.LATEST ? Ui.PILL : Ui.PANEL, 20));
            popularChip.setTextColor(mode == Mode.POPULAR ? Ui.PILL_TEXT : Ui.TEXT);
            latestChip.setTextColor(mode == Mode.LATEST ? Ui.PILL_TEXT : Ui.TEXT);
            popularChip.setSelected(mode == Mode.POPULAR);
            latestChip.setSelected(mode == Mode.LATEST);
        }
        String name = info != null ? info.name : sourceId;
        sourceName = name;
        if (mode == Mode.SEARCH) titleView.setText(name + " · \"" + query + "\"");
        else if (mode == Mode.OPTION && optionTitle != null) titleView.setText(name + " · " + optionTitle);
        else titleView.setText(name);
    }

    private void toggleSearch() {
        InputMethodManager imm = (InputMethodManager) activity.getSystemService(Context.INPUT_METHOD_SERVICE);
        if (searchInput.getVisibility() == View.VISIBLE) {
            searchInput.setVisibility(View.GONE);
            imm.hideSoftInputFromWindow(searchInput.getWindowToken(), 0);
        } else {
            searchInput.setVisibility(View.VISIBLE);
            searchInput.requestFocus();
            imm.showSoftInput(searchInput, InputMethodManager.SHOW_IMPLICIT);
        }
    }

    private void showCatalogueOptions() {
        Async.run(new Async.Work<List<CatalogueOption>>() {
            @Override public List<CatalogueOption> run() throws Exception { return source.getCatalogueOptions(token); }
        }, new Async.Done<List<CatalogueOption>>() {
            @Override public void done(List<CatalogueOption> result, Exception error) {
                if (!usable()) return;
                if (error != null || result == null || result.isEmpty()) {
                    Ui.message(activity, "Catalogue options", error == null
                            ? "This source did not expose sort or genre links on its catalogue page."
                            : SourceException.wrap(error).userMessage());
                    return;
                }
                final List<CatalogueOption> options = new ArrayList<>();
                for (CatalogueOption o : result) if (o.kind == CatalogueOption.Kind.GENRE) options.add(o);
                for (CatalogueOption o : result) if (o.kind == CatalogueOption.Kind.SORT) options.add(0, o);
                if (options.isEmpty()) return;
                final String[] labels = new String[options.size()];
                for (int i=0;i<options.size();i++) labels[i]=(options.get(i).kind==CatalogueOption.Kind.SORT?"Sort · ":"Genre · ")+options.get(i).title;
                Ui.dialog(activity).setTitle("Browse by")
                        .setItems(labels, (dialog, which) -> {
                            CatalogueOption o = options.get(which);
                            mode = Mode.OPTION; optionUrl = o.url; optionTitle = o.title; query = ""; searchInput.setText("");
                            updateChrome(); reloadFirst();
                        }).setNegativeButton("Cancel", null).show();
            }
        });
    }

    private void submitSearch() {
        String q = searchInput.getText().toString().trim();
        InputMethodManager imm = (InputMethodManager) activity.getSystemService(Context.INPUT_METHOD_SERVICE);
        imm.hideSoftInputFromWindow(searchInput.getWindowToken(), 0);
        if (q.isEmpty()) return;
        query = q;
        mode = Mode.SEARCH;
        updateChrome();
        reloadFirst();
    }

    // -------------------------------------------------------------- loading

    /** Browser verification is the only legitimate way past a Cloudflare check; offer it, then retry. */
    private View restrictedState(String message) {
        LinearLayout box = Ui.vertical(activity);
        box.setGravity(android.view.Gravity.CENTER);
        box.addView(Ui.emptyState(activity, IconView.Kind.COMPASS, sourceName,
                message + " If the browser below also stays on \"Just a moment\", this network address is being blocked \u2014 try mobile data."));
        box.addView(Ui.button(activity, "Verify in browser", true, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                final KageApp app = KageApp.get();
                showState(Ui.spinner(activity));
                Async.run(new Async.Work<Boolean>() {
                    @Override
                    public Boolean run() throws Exception {
                        String url = info != null && info.baseUrl.endsWith("/") ? info.baseUrl : (info == null ? "" : info.baseUrl + "/");
                        return app.browserSessions().verify(url, null, new CancellationToken());
                    }
                }, new Async.Done<Boolean>() {
                    @Override
                    public void done(Boolean ok, Exception error) {
                        if (!usable()) return;
                        if (ok != null && ok) {
                            KageApp.get().http().clearTextCache();
                            reloadFirst();
                        } else {
                            showState(restrictedState("The site did not release this connection after verification."));
                        }
                    }
                });
            }
        }));
        box.addView(Ui.button(activity, "Open website", false, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                try {
                    activity.startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW,
                            android.net.Uri.parse(info == null ? "" : info.baseUrl)));
                } catch (android.content.ActivityNotFoundException e) {
                    android.widget.Toast.makeText(activity, "No browser is installed", android.widget.Toast.LENGTH_SHORT).show();
                }
            }
        }));
        return box;
    }

    private void showState(View v) {
        stateHolder.removeAllViews();
        stateHolder.addView(v, Ui.center());
        stateHolder.setVisibility(View.VISIBLE);
        grid.setVisibility(View.GONE);
    }

    private void showGrid() {
        stateHolder.removeAllViews();
        stateHolder.setVisibility(View.GONE);
        grid.setVisibility(View.VISIBLE);
    }

    private void reloadFirst() {
        generation++;
        token.cancel();
        token = new CancellationToken().allowInteractiveVerification();
        adapter.items().clear();
        adapter.notifyDataSetChanged();
        seen.clear();
        page = 1;
        hasNext = true;
        loading = false;
        footer.setVisibility(View.GONE);
        showState(Ui.spinner(activity));
        loadMore();
    }

    private void loadMore() {
        if (loading || !hasNext || source == null) return;
        loading = true;
        final int gen = generation;
        final int requested = page;
        final Mode m = mode;
        final String q = query;
        final String selectedOption = optionUrl;
        final CancellationToken tk = token;
        final MangaSource src = source;
        if (!adapter.items().isEmpty()) {
            footer.setText("Loading…");
            footer.setOnClickListener(null);
            footer.setVisibility(View.VISIBLE);
        }
        Async.run(new Async.Work<PageResult<MangaEntry>>() {
            @Override
            public PageResult<MangaEntry> run() throws Exception {
                switch (m) {
                    case SEARCH: return src.search(q, requested, tk);
                    case LATEST: return src.getLatest(requested, tk);
                    case OPTION: return src.browseOption(selectedOption, requested, tk);
                    default: return src.getPopular(requested, tk);
                }
            }
        }, new Async.Done<PageResult<MangaEntry>>() {
            @Override
            public void done(PageResult<MangaEntry> result, Exception error) {
                if (!usable() || gen != generation) return;
                loading = false;
                if (error != null) {
                    SourceException se = SourceException.wrap(error);
                    if (se.kind == SourceException.Kind.CANCELLED) return;
                    if (adapter.items().isEmpty()) {
                        if (se.kind == SourceException.Kind.ACCESS_RESTRICTED) {
                            showState(restrictedState(se.userMessage()));
                            return;
                        }
                        showState(Ui.errorState(activity, se.userMessage(), new Runnable() {
                            @Override
                            public void run() {
                                reloadFirst();
                            }
                        }));
                    } else {
                        footer.setText("Could not load more — tap to retry");
                        footer.setOnClickListener(new View.OnClickListener() {
                            @Override
                            public void onClick(View v) {
                                loadMore();
                            }
                        });
                        footer.setVisibility(View.VISIBLE);
                    }
                    return;
                }
                for (MangaEntry e : result.items) {
                    if (seen.add(e.id)) adapter.items().add(e);
                }
                hasNext = result.hasNext && !result.items.isEmpty();
                page = requested + 1;
                adapter.notifyDataSetChanged();
                if (adapter.items().isEmpty()) {
                    showState(Ui.emptyState(activity, IconView.Kind.SEARCH, "No results",
                            m == Mode.SEARCH ? "Nothing matched your search." : "The source returned no titles."));
                    footer.setVisibility(View.GONE);
                } else {
                    showGrid();
                    footer.setOnClickListener(null);
                    if (hasNext) {
                        footer.setVisibility(View.GONE);
                    } else {
                        footer.setText("No more results");
                        footer.setVisibility(View.VISIBLE);
                    }
                }
            }
        });
    }
}
