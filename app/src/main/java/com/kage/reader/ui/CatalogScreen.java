package com.kage.reader.ui;

import android.app.Dialog;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.AbsListView;
import android.widget.AdapterView;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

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

/**
 * A source's own catalogue inside Yomi. Layout follows the Kotatsu source page: a slim bar (back,
 * search, random), the source name with a sort/filter control, a pinned genre strip, the cover grid,
 * and a spinner at the end of the list while more titles load. Search opens Yomi's global Search.
 */
public final class CatalogScreen extends Screen {
    private enum Mode { POPULAR, LATEST, SEARCH, OPTION }

    /** One entry of the "Sorting order" list. */
    private static final class SortEntry {
        final String title;
        final Mode mode;
        final String url;
        SortEntry(String title, Mode mode, String url) {
            this.title = title;
            this.mode = mode;
            this.url = url;
        }
    }

    private static final int GENRES_COLLAPSED = 10;

    private final String sourceId;
    private final String initialQuery;
    private String sourceName = "";
    private MangaSource source;
    private SourceInfo info;

    private Mode mode = Mode.POPULAR;
    private String query = "";
    private String optionUrl;
    private int page = 1;
    private boolean hasNext = true;
    private boolean loading = false;
    private int generation = 0;
    private CancellationToken token = new CancellationToken().allowInteractiveVerification();
    private final Set<String> seen = new HashSet<>();

    private boolean hasPopular, hasLatest;
    private final List<CatalogueOption> catalogueOptions = new ArrayList<>();
    private final List<SortEntry> sortEntries = new ArrayList<>();
    private String sortTitle;
    private CatalogueOption genre;

    private MangaGridAdapter adapter;
    private GridView grid;
    private FrameLayout stateHolder;
    private LinearLayout header;
    private LinearLayout bar;
    private LinearLayout titleRow;
    private TextView titleView;
    private TextView sortLabel;
    private View filterButton;
    private HorizontalScrollView chipScroll;
    private LinearLayout chipRow;
    private ProgressBar footerSpinner;
    private TextView retryFooter;
    private int collapse;

    public CatalogScreen(MainActivity activity, String sourceId, String initialQuery) {
        super(activity);
        this.sourceId = sourceId;
        this.initialQuery = initialQuery;
        com.kage.reader.core.SearchStore.touchSource(sourceId);
    }

    @Override
    protected View build() {
        KageApp app = KageApp.get();
        source = app.registry().getConnector(sourceId);
        info = app.registry().effectiveInfo(sourceId);
        String name = info != null ? info.name : sourceId;
        sourceName = name;
        final boolean canSearch = source != null && info.supports(Capability.SEARCH);
        hasPopular = source != null && info.supports(Capability.POPULAR);
        hasLatest = source != null && info.supports(Capability.LATEST);

        FrameLayout root = new FrameLayout(activity);

        // ----- header: bar, title row, pinned genre strip
        bar = Ui.topBar(activity, "", new Runnable() {
            @Override
            public void run() {
                activity.pop();
            }
        });
        if (canSearch) {
            bar.addView(Ui.barIcon(activity, IconView.Kind.SEARCH, new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    activity.push(new SourceSearchScreen(activity, sourceId));
                }
            }));
        }
        if (source != null) {
            bar.addView(Ui.barIcon(activity, IconView.Kind.DICE, new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    openRandomTitle();
                }
            }));
        }

        titleRow = Ui.horizontal(activity);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        titleRow.setPadding(Ui.dp(activity, 16), Ui.dp(activity, 2), Ui.dp(activity, 8), Ui.dp(activity, 6));
        titleView = Ui.text(activity, name, 26, Ui.TEXT, false);
        titleView.setSingleLine(true);
        titleView.setEllipsize(TextUtils.TruncateAt.END);
        titleRow.addView(titleView, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));

        LinearLayout fb = Ui.horizontal(activity);
        fb.setGravity(Gravity.CENTER_VERTICAL);
        fb.setPadding(Ui.dp(activity, 10), Ui.dp(activity, 8), Ui.dp(activity, 10), Ui.dp(activity, 8));
        fb.setBackground(Ui.interactive(activity, 0x00000000, 18));
        fb.addView(new IconView(activity, IconView.Kind.SORT, Ui.ACCENT),
                new LinearLayout.LayoutParams(Ui.dp(activity, 22), Ui.dp(activity, 22)));
        sortLabel = Ui.text(activity, "", 15, Ui.ACCENT, false);
        sortLabel.setSingleLine(true);
        sortLabel.setEllipsize(TextUtils.TruncateAt.END);
        sortLabel.setMaxWidth(Ui.dp(activity, 130));
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.leftMargin = Ui.dp(activity, 6);
        fb.addView(sortLabel, slp);
        fb.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showFilterSheet();
            }
        });
        fb.setVisibility(View.GONE);
        filterButton = fb;
        titleRow.addView(fb, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        chipScroll = new HorizontalScrollView(activity);
        chipScroll.setHorizontalScrollBarEnabled(false);
        chipScroll.setBackgroundColor(Ui.BG);
        chipRow = Ui.horizontal(activity);
        chipRow.setGravity(Gravity.CENTER_VERTICAL);
        chipRow.setPadding(Ui.dp(activity, 16), Ui.dp(activity, 4), Ui.dp(activity, 16), Ui.dp(activity, 8));
        chipScroll.addView(chipRow, new HorizontalScrollView.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        chipScroll.setVisibility(View.GONE);

        header = Ui.vertical(activity);
        header.setBackgroundColor(Ui.BG);
        header.addView(bar);
        header.addView(titleRow);
        header.addView(chipScroll);

        // ----- grid
        adapter = new MangaGridAdapter(activity);
        adapter.setAllowInteractiveVerification(true);
        grid = new GridView(activity);
        Ui.configureMangaGrid(grid, adapter);
        grid.setVerticalSpacing(Ui.dp(activity, 14));
        grid.setHorizontalSpacing(Ui.dp(activity, 10));
        grid.setPadding(Ui.dp(activity, 16), Ui.dp(activity, 140), Ui.dp(activity, 16), Ui.dp(activity, 72));
        grid.setClipToPadding(false);
        grid.setSelector(android.R.color.transparent);
        grid.setAdapter(adapter);
        grid.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> p, View v, int position, long id) {
                if (position >= 0 && position < adapter.items().size()) activity.openDetails(adapter.items().get(position));
            }
        });
        grid.setOnScrollListener(new AbsListView.OnScrollListener() {
            @Override
            public void onScrollStateChanged(AbsListView view, int scrollState) {}

            @Override
            public void onScroll(AbsListView view, int first, int visible, int total) {
                updateCollapse(first);
                if (total > 0 && first + visible >= total - 6) loadMore();
            }
        });
        root.addView(grid, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        stateHolder = new FrameLayout(activity);
        root.addView(stateHolder, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // ----- end-of-list spinner and retry pill
        footerSpinner = Ui.spinner(activity);
        footerSpinner.setPadding(Ui.dp(activity, 6), Ui.dp(activity, 6), Ui.dp(activity, 6), Ui.dp(activity, 6));
        footerSpinner.setBackground(Ui.round(activity, Ui.PANEL, 20));
        footerSpinner.setVisibility(View.GONE);
        FrameLayout.LayoutParams fsp = new FrameLayout.LayoutParams(
                Ui.dp(activity, 40), Ui.dp(activity, 40), Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        fsp.bottomMargin = Ui.dp(activity, 16);
        root.addView(footerSpinner, fsp);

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
        root.addView(retryFooter, rfp);

        // header floats over the grid; the grid and state views are padded by its real height
        root.addView(header, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP));
        header.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
            @Override
            public void onLayoutChange(View v, int l, int t, int r, int b,
                                       int ol, int ot, int orr, int ob) {
                int h = b - t;
                int pad = h + Ui.dp(activity, 4);
                if (grid.getPaddingTop() != pad) {
                    grid.setPadding(grid.getPaddingLeft(), pad, grid.getPaddingRight(), grid.getPaddingBottom());
                }
                if (stateHolder.getPaddingTop() != h) stateHolder.setPadding(0, h, 0, 0);
            }
        });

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
                open.setGravity(Gravity.CENTER);
                open.setPadding(0, Ui.dp(activity, 12), 0, Ui.dp(activity, 12));
                open.setOnClickListener(v -> {
                    try { activity.startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(info.baseUrl))); }
                    catch (android.content.ActivityNotFoundException e) { com.kage.reader.ui.Ui.notice(activity,"No browser is installed"); }
                });
                unavailable.addView(open);
            }
            showState(unavailable);
            return root;
        }

        buildSortEntries();
        if (initialQuery != null && !initialQuery.isEmpty()) {
            mode = Mode.SEARCH;
            query = initialQuery;
        } else if (hasPopular) {
            mode = Mode.POPULAR;
        } else if (hasLatest) {
            mode = Mode.LATEST;
        } else if (canSearch) {
            showState(Ui.emptyState(activity, IconView.Kind.SEARCH, "Search this source",
                    "This source has no browsable catalogue. Use the search icon to find titles."));
            return root;
        } else {
            showState(Ui.emptyState(activity, IconView.Kind.COMPASS, name,
                    "This source does not provide any catalogue operations yet."));
            return root;
        }
        KageApp.get().browserSessions().onActivityResumed(activity);
        refreshChrome();
        if (info.supports(Capability.FILTERS)) loadCatalogueOptions();
        reloadFirst();
        return root;
    }

    @Override
    public void onDestroy() {
        token.cancel();
        super.onDestroy();
    }

    // --------------------------------------------------------------- chrome

    /** Slides the bar and title away while scrolling; the genre strip stays pinned at the top. */
    private void updateCollapse(int first) {
        if (header == null || grid == null || bar == null || titleRow == null) return;
        int max = bar.getHeight() + titleRow.getHeight();
        int target = 0;
        View c = grid.getChildAt(0);
        if (c != null && grid.getVisibility() == View.VISIBLE) {
            int cols = Math.max(1, grid.getNumColumns());
            int rowHeight = c.getHeight() + grid.getVerticalSpacing();
            int offset = (first / cols) * rowHeight - (c.getTop() - grid.getPaddingTop());
            target = Math.max(0, Math.min(max, offset));
        }
        if (target != collapse) {
            collapse = target;
            header.setTranslationY(-collapse);
        }
    }

    private List<CatalogueOption> genres() {
        List<CatalogueOption> out = new ArrayList<>();
        for (CatalogueOption o : catalogueOptions) if (o.kind == CatalogueOption.Kind.GENRE) out.add(o);
        return out;
    }

    private void buildSortEntries() {
        sortEntries.clear();
        if (hasPopular) sortEntries.add(new SortEntry("Popular", Mode.POPULAR, null));
        if (hasLatest) sortEntries.add(new SortEntry("Latest", Mode.LATEST, null));
        for (CatalogueOption o : catalogueOptions) {
            if (o.kind != CatalogueOption.Kind.SORT) continue;
            boolean duplicate = false;
            for (SortEntry e : sortEntries) if (e.title.equalsIgnoreCase(o.title)) duplicate = true;
            if (!duplicate) sortEntries.add(new SortEntry(o.title, Mode.OPTION, o.url));
        }
        if (sortTitle == null && !sortEntries.isEmpty()) sortTitle = sortEntries.get(0).title;
    }

    private int indexOfSort() {
        for (int i = 0; i < sortEntries.size(); i++) {
            if (sortEntries.get(i).title.equals(sortTitle)) return i;
        }
        return 0;
    }

    private void refreshChrome() {
        titleView.setText(sourceName);
        sortLabel.setText(sortTitle == null ? "" : sortTitle);
        boolean anything = sortEntries.size() > 1 || !genres().isEmpty();
        filterButton.setVisibility(source != null && anything ? View.VISIBLE : View.GONE);
        renderGenreChips();
    }

    private void renderGenreChips() {
        chipRow.removeAllViews();
        List<CatalogueOption> list = genres();
        if (list.isEmpty()) {
            chipScroll.setVisibility(View.GONE);
            return;
        }
        chipScroll.setVisibility(View.VISIBLE);

        View.OnClickListener openSheet = new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showFilterSheet();
            }
        };
        TextView label = Ui.chip(activity, "Genres", false, openSheet);
        label.setTextColor(Ui.TEXT);
        Drawable chipBg = label.getBackground();
        label.setBackground(null);
        label.setClickable(false);
        label.setMinWidth(0);
        label.setPadding(Ui.dp(activity, 8), Ui.dp(activity, 8), Ui.dp(activity, 14), Ui.dp(activity, 8));
        LinearLayout labelWrap = Ui.horizontal(activity);
        labelWrap.setGravity(Gravity.CENTER_VERTICAL);
        labelWrap.setBackground(chipBg);
        labelWrap.setPadding(Ui.dp(activity, 12), 0, 0, 0);
        labelWrap.setOnClickListener(openSheet);
        labelWrap.addView(new IconView(activity, IconView.Kind.LIST, Ui.TEXT),
                new LinearLayout.LayoutParams(Ui.dp(activity, 20), Ui.dp(activity, 20)));
        labelWrap.addView(label);
        LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        wlp.rightMargin = Ui.dp(activity, 8);
        chipRow.addView(labelWrap, wlp);

        for (final CatalogueOption option : list) {
            final boolean selected = genre != null && genre.url.equals(option.url);
            TextView chip = Ui.chip(activity, option.title, selected, new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    SortEntry current = sortEntries.isEmpty() ? null : sortEntries.get(indexOfSort());
                    applySelection(current, selected ? null : option);
                }
            });
            if (!selected) chip.setTextColor(Ui.TEXT);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = Ui.dp(activity, 8);
            chipRow.addView(chip, lp);
        }
    }

    private void loadCatalogueOptions() {
        final MangaSource src = source;
        Async.run(new Async.Work<List<CatalogueOption>>() {
            @Override public List<CatalogueOption> run() throws Exception {
                return src.getCatalogueOptions(new CancellationToken());
            }
        }, new Async.Done<List<CatalogueOption>>() {
            @Override public void done(List<CatalogueOption> result, Exception error) {
                if (!usable() || error != null || result == null) return;
                catalogueOptions.clear();
                catalogueOptions.addAll(result);
                buildSortEntries();
                refreshChrome();
            }
        });
    }

    /** The site's catalogue can be sorted or filtered by one genre at a time, never both together. */
    private void applySelection(SortEntry sort, CatalogueOption newGenre) {
        genre = newGenre;
        if (newGenre != null) {
            mode = Mode.OPTION;
            optionUrl = newGenre.url;
        } else if (sort != null && sort.mode == Mode.OPTION) {
            mode = Mode.OPTION;
            optionUrl = sort.url;
        } else if (sort != null) {
            mode = sort.mode;
        } else {
            mode = hasPopular ? Mode.POPULAR : Mode.LATEST;
        }
        if (sort != null) sortTitle = sort.title;
        query = "";
        refreshChrome();
        reloadFirst();
    }

    // --------------------------------------------------------- filter sheet

    private static final class FlowLayout extends ViewGroup {
        private final int hGap, vGap;

        FlowLayout(Context c, int hGap, int vGap) {
            super(c);
            this.hGap = hGap;
            this.vGap = vGap;
        }

        @Override
        protected void onMeasure(int widthSpec, int heightSpec) {
            int width = MeasureSpec.getSize(widthSpec);
            int maxW = width - getPaddingLeft() - getPaddingRight();
            int x = 0, y = 0, rowH = 0;
            for (int i = 0; i < getChildCount(); i++) {
                View c = getChildAt(i);
                if (c.getVisibility() == GONE) continue;
                c.measure(MeasureSpec.makeMeasureSpec(Math.max(0, maxW), MeasureSpec.AT_MOST),
                        MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
                int cw = c.getMeasuredWidth(), ch = c.getMeasuredHeight();
                if (x > 0 && x + cw > maxW) {
                    x = 0;
                    y += rowH + vGap;
                    rowH = 0;
                }
                x += cw + hGap;
                rowH = Math.max(rowH, ch);
            }
            int height = y + rowH + getPaddingTop() + getPaddingBottom();
            setMeasuredDimension(width, resolveSize(height, heightSpec));
        }

        @Override
        protected void onLayout(boolean changed, int l, int t, int r, int b) {
            int maxW = r - l - getPaddingLeft() - getPaddingRight();
            int x = 0, y = 0, rowH = 0;
            for (int i = 0; i < getChildCount(); i++) {
                View c = getChildAt(i);
                if (c.getVisibility() == GONE) continue;
                int cw = c.getMeasuredWidth(), ch = c.getMeasuredHeight();
                if (x > 0 && x + cw > maxW) {
                    x = 0;
                    y += rowH + vGap;
                    rowH = 0;
                }
                c.layout(getPaddingLeft() + x, getPaddingTop() + y,
                        getPaddingLeft() + x + cw, getPaddingTop() + y + ch);
                x += cw + hGap;
                rowH = Math.max(rowH, ch);
            }
        }
    }

    private void showFilterSheet() {
        if (source == null) return;
        final Dialog dialog = new Dialog(activity);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        final int[] pendingSort = { indexOfSort() };
        final CatalogueOption[] pendingGenre = { genre };
        final boolean[] expanded = { false };

        LinearLayout sheet = Ui.vertical(activity);
        GradientDrawable sheetBg = new GradientDrawable();
        sheetBg.setColor(Ui.PANEL);
        float r = Ui.dp(activity, 28);
        sheetBg.setCornerRadii(new float[] { r, r, r, r, 0, 0, 0, 0 });
        sheet.setBackground(sheetBg);
        sheet.setPadding(Ui.dp(activity, 16), Ui.dp(activity, 14), Ui.dp(activity, 16), Ui.dp(activity, 20));

        View handle = new View(activity);
        handle.setBackground(Ui.round(activity, Ui.TEXT2, 3));
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(Ui.dp(activity, 42), Ui.dp(activity, 5));
        hp.gravity = Gravity.CENTER_HORIZONTAL;
        hp.bottomMargin = Ui.dp(activity, 16);
        sheet.addView(handle, hp);

        final int maxScroll = (int) (activity.getResources().getDisplayMetrics().heightPixels * 0.62f);
        ScrollView scroll = new ScrollView(activity) {
            @Override
            protected void onMeasure(int widthSpec, int heightSpec) {
                super.onMeasure(widthSpec, MeasureSpec.makeMeasureSpec(maxScroll, MeasureSpec.AT_MOST));
            }
        };
        LinearLayout content = Ui.vertical(activity);
        content.setPadding(Ui.dp(activity, 4), 0, Ui.dp(activity, 4), 0);

        // --- sorting order
        if (sortEntries.size() > 1) {
            TextView sortHeading = Ui.text(activity, "Sorting order", 15, Ui.TEXT, false);
            content.addView(sortHeading);
            LinearLayout field = Ui.horizontal(activity);
            field.setGravity(Gravity.CENTER_VERTICAL);
            field.setMinimumHeight(Ui.dp(activity, 56));
            field.setPadding(Ui.dp(activity, 18), 0, Ui.dp(activity, 18), 0);
            field.setBackground(Ui.interactive(activity, Ui.PANEL_HI, 18));
            final TextView fieldText = Ui.text(activity, sortEntries.get(pendingSort[0]).title, 17, Ui.TEXT, false);
            field.addView(fieldText, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            field.addView(Ui.text(activity, "\u25BE", 18, Ui.TEXT, false));
            field.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    final String[] labels = new String[sortEntries.size()];
                    for (int i = 0; i < labels.length; i++) labels[i] = sortEntries.get(i).title;
                    Ui.dialog(activity).setSingleChoiceItems(labels, pendingSort[0],
                            new android.content.DialogInterface.OnClickListener() {
                                @Override
                                public void onClick(android.content.DialogInterface d, int which) {
                                    pendingSort[0] = which;
                                    fieldText.setText(labels[which]);
                                    d.dismiss();
                                }
                            }).show();
                }
            });
            LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            flp.topMargin = Ui.dp(activity, 8);
            content.addView(field, flp);
        }

        // --- genres
        final List<CatalogueOption> genreList = genres();
        if (!genreList.isEmpty()) {
            LinearLayout genreHead = Ui.horizontal(activity);
            genreHead.setGravity(Gravity.CENTER_VERTICAL);
            genreHead.addView(Ui.text(activity, "Genre", 15, Ui.TEXT, false),
                    new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            final TextView more = Ui.text(activity, "More", 15, Ui.ACCENT, false);
            more.setPadding(Ui.dp(activity, 8), Ui.dp(activity, 8), Ui.dp(activity, 4), Ui.dp(activity, 8));
            more.setVisibility(genreList.size() > GENRES_COLLAPSED ? View.VISIBLE : View.GONE);
            genreHead.addView(more);
            LinearLayout.LayoutParams ghp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            ghp.topMargin = Ui.dp(activity, 22);
            content.addView(genreHead, ghp);

            final FlowLayout flow = new FlowLayout(activity, Ui.dp(activity, 8), Ui.dp(activity, 8));
            final Runnable[] fill = new Runnable[1];
            fill[0] = new Runnable() {
                @Override
                public void run() {
                    flow.removeAllViews();
                    int limit = expanded[0] ? genreList.size() : Math.min(GENRES_COLLAPSED, genreList.size());
                    for (int i = 0; i < limit; i++) {
                        final CatalogueOption o = genreList.get(i);
                        final boolean sel = pendingGenre[0] != null && pendingGenre[0].url.equals(o.url);
                        TextView chip = Ui.chip(activity, o.title, sel, new View.OnClickListener() {
                            @Override
                            public void onClick(View v) {
                                pendingGenre[0] = sel ? null : o;
                                fill[0].run();
                            }
                        });
                        if (!sel) chip.setTextColor(Ui.TEXT);
                        flow.addView(chip);
                    }
                }
            };
            fill[0].run();
            more.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    expanded[0] = !expanded[0];
                    more.setText(expanded[0] ? "Less" : "More");
                    fill[0].run();
                }
            });
            LinearLayout.LayoutParams fl = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            fl.topMargin = Ui.dp(activity, 8);
            content.addView(flow, fl);
        }

        scroll.addView(content);
        sheet.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // --- Save (disabled, presets are not supported) and Done
        LinearLayout buttons = Ui.horizontal(activity);
        TextView save = Ui.button(activity, "Save", false, null);
        save.setTextColor(Ui.TEXT2);
        save.setAlpha(0.5f);
        save.setEnabled(false);
        save.setClickable(false);
        TextView done = Ui.button(activity, "Done", true, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(0, Ui.dp(activity, 52), 1);
        bl.rightMargin = Ui.dp(activity, 6);
        LinearLayout.LayoutParams br = new LinearLayout.LayoutParams(0, Ui.dp(activity, 52), 1);
        br.leftMargin = Ui.dp(activity, 6);
        buttons.addView(save, bl);
        buttons.addView(done, br);
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bp.topMargin = Ui.dp(activity, 18);
        sheet.addView(buttons, bp);

        dialog.setOnDismissListener(new android.content.DialogInterface.OnDismissListener() {
            @Override
            public void onDismiss(android.content.DialogInterface d) {
                SortEntry chosen = (pendingSort[0] >= 0 && pendingSort[0] < sortEntries.size())
                        ? sortEntries.get(pendingSort[0]) : null;
                boolean sortChanged = chosen != null && !chosen.title.equals(sortTitle);
                String currentGenre = genre == null ? "" : genre.url;
                String nextGenre = pendingGenre[0] == null ? "" : pendingGenre[0].url;
                boolean genreChanged = !currentGenre.equals(nextGenre);
                if (!sortChanged && !genreChanged) return;
                // picking a new sort while leaving the genre untouched means "back to the unfiltered list"
                CatalogueOption nextGenreOption = (sortChanged && !genreChanged) ? null : pendingGenre[0];
                applySelection(chosen, nextGenreOption);
            }
        });

        // Shared edge-anchored layout also fixes the catalogue sheet's floating bottom gap.
        Ui.showBottomSheet(dialog, sheet);
    }

    private void openRandomTitle() {
        if (adapter == null || adapter.items().isEmpty()) {
            com.kage.reader.ui.Ui.notice(activity,"Load the catalogue first to pick a random title");
            return;
        }
        int index = new java.util.Random().nextInt(adapter.items().size());
        activity.openDetails(adapter.items().get(index));
    }

    // -------------------------------------------------------------- loading

    /** Browser verification is the only legitimate way past a Cloudflare check; offer it, then retry. */
    private boolean automaticCheckAttempted;
    private boolean verificationOpening;

    private void openAutomaticCheck(final CancellationToken mine, final int gen) {
        if (!usable() || automaticCheckAttempted || verificationOpening || info == null) return;
        automaticCheckAttempted = true;
        verificationOpening = true;
        showState(Ui.spinner(activity));
        // Queue after attachment: the verification Activity must have a visible launch host.
        activity.getWindow().getDecorView().post(() -> {
            if (!usable() || mine.isCancelled() || gen != generation) { verificationOpening = false; return; }
            KageApp.get().browserSessions().onActivityResumed(activity);
            Async.run(() -> KageApp.get().browserSessions().verifyVisible(info.baseUrl, null, mine), (ok, error) -> {
                verificationOpening = false;
                if (!usable() || mine.isCancelled() || gen != generation) return;
                if (Boolean.TRUE.equals(ok)) reloadFirst();
                else { showState(restrictedState("Website check not complete.")); Ui.verificationFailed(activity); }
            });
        });
    }

    private View restrictedState(String message) {
        LinearLayout box = Ui.vertical(activity);
        box.setGravity(Gravity.CENTER);
        box.addView(Ui.emptyState(activity, IconView.Kind.COMPASS, sourceName,
                "Complete the website check to continue."));
        box.addView(Ui.stateAction(activity, "Verify", true, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                final KageApp app = KageApp.get();
                app.browserSessions().onActivityResumed(activity);
                token.cancel();token=new CancellationToken().allowInteractiveVerification();
                final CancellationToken checkToken=token;
                final int checkGeneration = ++generation;
                showState(Ui.spinner(activity));
                Async.run(new Async.Work<Boolean>() {
                    @Override
                    public Boolean run() throws Exception {
                        String url = info != null && info.baseUrl.endsWith("/") ? info.baseUrl : (info == null ? "" : info.baseUrl + "/");
                        return app.browserSessions().verifyVisible(url, null, checkToken);
                    }
                }, new Async.Done<Boolean>() {
                    @Override
                    public void done(Boolean ok, Exception error) {
                        if (!usable() || checkToken.isCancelled() || checkGeneration != generation) return;
                        if (ok != null && ok) {
                            KageApp.get().http().clearTextCache();
                            reloadFirst();
                        } else {
                            showState(restrictedState("Website check not complete."));
                            Ui.verificationFailed(activity);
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
                    com.kage.reader.ui.Ui.notice(activity,"No browser is installed");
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
        collapse = 0;
        header.setTranslationY(0);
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
        footerSpinner.setVisibility(View.GONE);
        retryFooter.setVisibility(View.GONE);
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
        retryFooter.setVisibility(View.GONE);
        if (!adapter.items().isEmpty()) footerSpinner.setVisibility(View.VISIBLE);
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
                footerSpinner.setVisibility(View.GONE);
                if (error == null && result == null) error = SourceException.format("The source returned an empty response. Try again.");
                if (error != null) {
                    SourceException se = SourceException.wrap(error);
                    if (se.kind == SourceException.Kind.CANCELLED) return;
                    if (adapter.items().isEmpty()) {
                        if (se.kind == SourceException.Kind.ACCESS_RESTRICTED) {
                            if ((se.captcha || se.httpCode == 403) && !automaticCheckAttempted) {
                                openAutomaticCheck(tk, gen);
                            } else showState(restrictedState(se.userMessage()));
                            return;
                        }
                        showState(Ui.errorState(activity, se.userMessage(), new Runnable() {
                            @Override
                            public void run() {
                                reloadFirst();
                            }
                        }));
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
                            m == Mode.SEARCH ? "Nothing matched your search." : "The source returned no titles."));
                } else {
                    showGrid();
                }
            }
        });
    }
}
