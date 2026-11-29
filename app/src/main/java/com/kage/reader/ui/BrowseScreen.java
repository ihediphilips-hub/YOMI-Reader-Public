package com.kage.reader.ui;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.BaseAdapter;
import android.widget.ListView;
import android.widget.Toast;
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
import com.kage.reader.sources.SourceInfo;
import com.kage.reader.sources.SourceStatus;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * Browse tab: global search bar, quick-access pills and the grid of preinstalled sources
 * (three per row). Title, search, filters and source rows share one scrolling list.
 */
public final class BrowseScreen extends Screen {
    public static final int SOURCE_LOGO_SIZE_DP = 72;
    private LinearLayout emptyBox;
    private BaseAdapter rowAdapter;
    private final List<SourceInfo> shown = new ArrayList<>();
    private TextView countLabel;
    private int sourceColumns = 3;

    public BrowseScreen(MainActivity activity) {
        super(activity);
    }

    @Override
    public boolean isTab() {
        return true;
    }

    @Override
    public View header() {
        // The Browse toolbar belongs to the scrolling header, not the fixed activity shell.
        return null;
    }

    @Override
    protected View build() {
        ListView list = new ListView(activity);
        list.setTag("browse-source-list");
        sourceColumns = LayoutMetrics.sourceColumns(Math.round(Ui.screenWidth(activity) / activity.getResources().getDisplayMetrics().density));
        list.addOnLayoutChangeListener((v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
            if (right - left != oldRight - oldLeft) {
                int columns = LayoutMetrics.sourceColumns(Math.round((right - left) / activity.getResources().getDisplayMetrics().density));
                boolean countChanged = sourceColumns != columns;
                sourceColumns = columns;
                if (rowAdapter != null && (countChanged || right - left != oldRight - oldLeft)) rowAdapter.notifyDataSetChanged();
            }
        });
        list.setDivider(null);
        list.setSelector(android.R.color.transparent);
        list.setClipToPadding(false);
        list.setPadding(0, 0, 0, Ui.dp(activity, 12));
        LinearLayout controls = Ui.vertical(activity);
        controls.setTag("browse-controls");
        // Search bar sits at the very top (no title row), then the quick-access pills.
        LinearLayout search = Ui.horizontal(activity);
        search.setGravity(Gravity.CENTER_VERTICAL);
        search.setBackground(Ui.interactive(activity, Ui.PANEL, 32));
        search.setContentDescription("Search all sources");
        search.setPadding(Ui.dp(activity, 20), 0, Ui.dp(activity, 20), 0);
        search.addView(new IconView(activity, IconView.Kind.SEARCH, Ui.TEXT2),
                new LinearLayout.LayoutParams(Ui.dp(activity, 22), Ui.dp(activity, 22)));
        TextView hint = Ui.text(activity, "Search all sources", 16, Ui.TEXT2, false);
        hint.setSingleLine(true);
        hint.setPadding(Ui.dp(activity, 18), 0, 0, 0);
        search.addView(hint);
        search.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                activity.openSearch();
            }
        });
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(activity, 64));
        slp.setMargins(Ui.dp(activity, 18), Ui.dp(activity, 12), Ui.dp(activity, 18), Ui.dp(activity, 14));
        controls.addView(search, slp);

        LinearLayout pillRow1 = Ui.horizontal(activity);
        pillRow1.addView(pill(IconView.Kind.STORAGE, "Local storage", new Runnable() {
            @Override
            public void run() {
                Ui.message(activity, "Local storage", "Reading manga stored on this device is not available yet.");
            }
        }), pillParams(true));
        pillRow1.addView(pill(IconView.Kind.BOOKMARK, "Bookmarks", new Runnable() {
            @Override
            public void run() {
                activity.push(new BookmarksScreen(activity));
            }
        }), pillParams(false));
        controls.addView(pillRow1, pillRowParams());
        LinearLayout pillRow2 = Ui.horizontal(activity);
        pillRow2.addView(pill(IconView.Kind.DICE, "Random", new Runnable() {
            @Override
            public void run() {
                openRandom();
            }
        }), pillParams(true));
        pillRow2.addView(pill(IconView.Kind.DOWNLOAD, "Downloads", new Runnable() {
            @Override
            public void run() {
                activity.push(new DownloadsScreen(activity));
            }
        }), pillParams(false));
        controls.addView(pillRow2, pillRowParams());
        list.addHeaderView(controls, null, false);

        // Section title and grid rows use the same list: no nested vertical scroller.
        LinearLayout head = Ui.horizontal(activity);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(Ui.dp(activity, 20), Ui.dp(activity, 8), Ui.dp(activity, 16), Ui.dp(activity, 2));
        head.addView(Ui.text(activity, "Sources", 17, Ui.TEXT, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        countLabel = Ui.text(activity, "", 13, Ui.ACCENT, true);
        countLabel.setPadding(Ui.dp(activity, 12), Ui.dp(activity, 10), 0, Ui.dp(activity, 10));
        countLabel.setMinHeight(Ui.dp(activity, 48));
        countLabel.setGravity(Gravity.CENTER_VERTICAL);
        countLabel.setBackground(Ui.interactive(activity, 0x00000000, 20));
        countLabel.setContentDescription("Open source catalog");
        countLabel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                activity.push(new SourceListScreen(activity));
            }
        });
        head.addView(countLabel);
        list.addHeaderView(head, null, false);
        emptyBox = Ui.vertical(activity);
        list.addHeaderView(emptyBox, null, false);
        rowAdapter = new SourceRowAdapter();
        list.setAdapter(rowAdapter);
        renderSources();
        return list;
    }

    @Override
    public void onResume() {
        if (emptyBox != null) renderSources();
    }

    // ----------------------------------------------------------- quick pills

    private View pill(IconView.Kind kind, String label, final Runnable action) {
        LinearLayout p = Ui.horizontal(activity);
        p.setGravity(Gravity.CENTER_VERTICAL);
        p.setBackground(Ui.interactive(activity, Ui.PANEL, 26));
        p.setPadding(Ui.dp(activity, 20), 0, Ui.dp(activity, 12), 0);
        p.setContentDescription(label);
        p.addView(new IconView(activity, kind, Ui.ACCENT),
                new LinearLayout.LayoutParams(Ui.dp(activity, 22), Ui.dp(activity, 22)));
        TextView t = Ui.text(activity, label, 15, Ui.TEXT, true);
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        t.setPadding(Ui.dp(activity, 16), 0, 0, 0);
        p.addView(t);
        p.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                action.run();
            }
        });
        return p;
    }

    private LinearLayout.LayoutParams pillParams(boolean first) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.dp(activity, 52), 1);
        if (first) lp.rightMargin = Ui.dp(activity, 8);
        return lp;
    }

    private LinearLayout.LayoutParams pillRowParams() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(Ui.dp(activity, 18), 0, Ui.dp(activity, 18), Ui.dp(activity, 8));
        return lp;
    }

    // ---------------------------------------------------------------- tiles

    private void renderSources() {
        KageApp app = KageApp.get();
        emptyBox.removeAllViews();
        shown.clear();
        List<SourceInfo> all = app.registry().getInfos();
        shown.addAll(all);
        if (all.isEmpty()) {
            emptyBox.addView(Ui.emptyState(activity, IconView.Kind.COMPASS, "No sources yet",
                    "Manga sources will appear here after they are configured and implemented."));
        }
        countLabel.setText(shown.size() + " sources \u203A");
        rowAdapter.notifyDataSetChanged();
    }

    private final class SourceRowAdapter extends BaseAdapter {
        @Override public int getCount() { return (shown.size() + sourceColumns - 1) / sourceColumns; }
        @Override public Object getItem(int i) { return i; }
        @Override public long getItemId(int i) { return i; }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            int available = parent.getWidth() > 0 ? parent.getWidth() : Ui.screenWidth(activity);
            int tileW = LayoutMetrics.cellWidth(available, Ui.dp(activity, 32), Ui.dp(activity, 10), sourceColumns);
            LinearLayout row = Ui.horizontal(activity);
            row.setPadding(Ui.dp(activity, 16), Ui.dp(activity, 10), Ui.dp(activity, 16), 0);
            for (int k = 0; k < sourceColumns; k++) {
                int index = position * sourceColumns + k;
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        tileW, ViewGroup.LayoutParams.WRAP_CONTENT);
                if (k < sourceColumns - 1) lp.rightMargin = Ui.dp(activity, 10);
                if (index < shown.size()) {
                    row.addView(tile(shown.get(index), tileW), lp);
                } else {
                    row.addView(new View(activity), lp);
                }
            }
            return row;
        }
    }

    private View tile(final SourceInfo info, int width) {
        final KageApp app = KageApp.get();
        final SourceStatus status = app.registry().statusOf(info.id);

        LinearLayout tile = Ui.vertical(activity);
        tile.setGravity(Gravity.CENTER_HORIZONTAL);
        tile.setBackground(Ui.interactive(activity, 0x00000000, 12));
        tile.setContentDescription(info.name + ", " + info.language + ", " + status.name().toLowerCase(Locale.ROOT));
        // Kotatsu's source-grid favicon view is exactly 72 x 72 dp.
        int box = Ui.dp(activity, SOURCE_LOGO_SIZE_DP);
        FrameLayout logo = new FrameLayout(activity);
        logo.setTag("browse-source-logo");
        logo.setContentDescription("Source logo: " + info.name);
        logo.setBackground(Ui.round(activity, Ui.PANEL_HI, 12));
        logo.setClipToOutline(true);
        ImageView iv = new ImageView(activity);
        // Fill the rounded box edge-to-edge, preserving aspect ratio (crop excess).
        iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        iv.setPadding(0, 0, 0, 0);
        logo.addView(iv, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        View outline = new View(activity);
        android.graphics.drawable.GradientDrawable border = Ui.round(activity, 0x00000000, 12);
        border.setStroke(Ui.dp(activity, 1), Ui.DIVIDER);
        outline.setBackground(border);
        outline.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        logo.addView(outline, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        // Letter placeholder disappears as soon as a real logo is drawn.
        final TextView letter = Ui.text(activity, info.name.isEmpty() ? "?" : info.name.substring(0, 1).toUpperCase(Locale.ROOT),
                30, Ui.ACCENT, true);
        letter.setGravity(Gravity.CENTER);
        logo.addView(letter, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        Bitmap bundled = loadLogo(info.logoAsset);
        if (bundled != null) {
            iv.setImageBitmap(bundled);
            letter.setVisibility(View.GONE);
        } else if (!info.baseUrl.isEmpty()) {
            app.images().loadLogo(iv, info.id, info.baseUrl, () -> letter.setVisibility(View.GONE));
        }
        tile.addView(logo, new LinearLayout.LayoutParams(box, box));

        TextView name = Ui.text(activity, info.name, 13, Ui.TEXT, false);
        name.setGravity(Gravity.CENTER);
        name.setSingleLine(true);
        name.setEllipsize(TextUtils.TruncateAt.END);
        name.setPadding(0, Ui.dp(activity, 6), 0, Ui.dp(activity, 12));
        tile.addView(name, new LinearLayout.LayoutParams(width, ViewGroup.LayoutParams.WRAP_CONTENT));

        tile.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                activity.push(new CatalogScreen(activity, info.id, null));
            }
        });
        tile.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                if (status != SourceStatus.WORKING) return false;
                boolean now = !app.isEnabled(info.id);
                app.setEnabled(info.id, now);
                Toast.makeText(activity, now ? info.name + " pinned to search and updates"
                        : info.name + " removed from search and updates", Toast.LENGTH_SHORT).show();
                rowAdapter.notifyDataSetChanged();
                return true;
            }
        });
        return tile;
    }

    private Bitmap loadLogo(String asset) {
        if (asset == null) return null;
        try {
            InputStream in = activity.getAssets().open("logos/" + asset);
            try {
                return BitmapFactory.decodeStream(in);
            } finally {
                in.close();
            }
        } catch (Exception e) {
            return null;
        }
    }

    // ---------------------------------------------------------------- random

    private void openRandom() {
        // Random discovery must not depend on the user's pinned search/feed sources.
        final List<MangaSource> candidates = new ArrayList<>();
        for (MangaSource candidate : KageApp.get().registry().getWorking()) {
            SourceInfo info = candidate.getInfo();
            if (info.supports(Capability.POPULAR)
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
