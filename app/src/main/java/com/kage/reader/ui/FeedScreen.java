package com.kage.reader.ui;

import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import com.kage.reader.KageApp;
import com.kage.reader.MainActivity;
import com.kage.reader.core.Async;
import com.kage.reader.core.Records;
import com.kage.reader.core.UpdateChecker;
import com.kage.reader.database.MangaRecord;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Updates tab: favourites (from the Library) that have new chapters, three covers per row, newest first.
 * Each cover carries a badge with the number of new chapters. Opening the tab starts a check for new
 * chapters; the list refreshes by itself when the check finds something. Empty state: just the face and
 * "No recent updates." in the middle of the screen.
 */
public final class FeedScreen extends Screen implements UpdateChecker.Listener {
    /** Covers per row, read from the "Covers per row" appearance setting when the screen is built. */
    private static int COLUMNS = 3;
    private static final int SIDE_DP = 18;
    private static final int ROW_GAP_DP = 16;
    private static final float COVER_RATIO = 1.38f;

    private static final class Item {
        final MangaRecord manga;
        final int count;
        final long at;
        Item(MangaRecord manga, int count, long at) {
            this.manga = manga;
            this.count = count;
            this.at = at;
        }
    }

    private final List<Item> items = new ArrayList<>();
    private FrameLayout frame;
    private ListView list;
    private LinearLayout empty;
    private BaseAdapter adapter;

    public FeedScreen(MainActivity activity) {
        super(activity);
    }

    @Override
    public boolean isTab() {
        return true;
    }

    @Override
    protected View build() {
        COLUMNS = com.kage.reader.KageApp.get().prefs().gridColumns();
        frame = new FrameLayout(activity);

        list = new ListView(activity);
        list.setDivider(null);
        list.setSelector(android.R.color.transparent);
        list.setClipToPadding(false);
        list.setPadding(0, 0, 0, Ui.dp(activity, 16));
        list.addHeaderView(searchBar(), null, false);
        adapter = new RowAdapter();
        list.setAdapter(adapter);
        frame.addView(list, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        empty = Ui.emptyFace(activity, Faces.updates(), "No recent updates.");
        frame.addView(empty, Ui.center());
        empty.setVisibility(View.GONE);

        UpdateChecker.get().addListener(this);
        UpdateChecker.get().check(true);   // pressing Updates always looks for new chapters
        reload();
        return frame;
    }

    /** Large pill search bar, the same as Library and History. It scrolls away with the covers. */
    private View searchBar() {
        LinearLayout bar = Ui.horizontal(activity);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackground(Ui.searchField(activity));
        bar.setPadding(Ui.dp(activity, 20), 0, Ui.dp(activity, 20), 0);
        bar.setContentDescription("Search manga");
        bar.addView(new IconView(activity, IconView.Kind.SEARCH, Ui.TEXT2),
                new LinearLayout.LayoutParams(Ui.dp(activity, 22), Ui.dp(activity, 22)));
        TextView hint = Ui.text(activity, "Search manga", 16, Ui.TEXT2, false);
        hint.setSingleLine(true);
        hint.setEllipsize(android.text.TextUtils.TruncateAt.END);
        hint.setPadding(Ui.dp(activity, 18), 0, 0, 0);
        bar.addView(hint, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        bar.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                activity.openSearch(SearchScreen.Mode.UPDATES);
            }
        });
        LinearLayout holder = Ui.vertical(activity);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(activity, Ui.SEARCH_BAR_HEIGHT_DP));
        lp.setMargins(Ui.searchBarInset(activity), Ui.dp(activity, 4), Ui.searchBarInset(activity), Ui.dp(activity, SIDE_DP));
        holder.addView(bar, lp);
        return holder;
    }

    @Override
    public void onUpdatesChanged() {
        if (usable() && frame != null) reload();
    }

    @Override
    public void onResume() {
        if (frame != null) reload();
    }

    @Override
    public void onDestroy() {
        UpdateChecker.get().removeListener(this);
        super.onDestroy();
    }

    private void reload() {
        Async.run(new Async.Work<List<Item>>() {
            @Override
            public List<Item> run() {
                UpdateChecker checker = UpdateChecker.get();
                List<Item> out = new ArrayList<>();
                for (MangaRecord m : KageApp.get().db().listFavourites()) {
                    int n = checker.newCount(m.sourceId, m.sourceMangaId);
                    if (n > 0) out.add(new Item(m, n, checker.lastNewAt(m.sourceId, m.sourceMangaId)));
                }
                Collections.sort(out, new Comparator<Item>() {
                    @Override
                    public int compare(Item a, Item b) {
                        return a.at == b.at ? 0 : (a.at > b.at ? -1 : 1);
                    }
                });
                return out;
            }
        }, new Async.Done<List<Item>>() {
            @Override
            public void done(List<Item> result, Exception error) {
                if (!usable() || result == null) return;
                items.clear();
                items.addAll(result);
                adapter.notifyDataSetChanged();
                empty.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
            }
        });
    }

    private final class RowAdapter extends BaseAdapter {
        @Override public int getCount() { return (items.size() + COLUMNS - 1) / COLUMNS; }
        @Override public Object getItem(int position) { return position; }
        @Override public long getItemId(int position) { return position; }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            int side = Ui.dp(activity, SIDE_DP);
            int available = parent.getWidth() > 0 ? parent.getWidth() : Ui.screenWidth(activity);
            int cellWidth = LayoutMetrics.cellWidth(available, side * 2, side, COLUMNS);
            int coverHeight = Math.round(cellWidth * COVER_RATIO);

            LinearLayout row = (LinearLayout) convertView;
            if (row == null) {
                row = Ui.horizontal(activity);
                row.setPadding(side, 0, side, Ui.dp(activity, ROW_GAP_DP));
                for (int c = 0; c < COLUMNS; c++) {
                    LinearLayout cell = Ui.vertical(activity);

                    FrameLayout coverBox = new FrameLayout(activity);
                    ImageView cover = new ImageView(activity);
                    cover.setScaleType(ImageView.ScaleType.CENTER_CROP);
                    cover.setBackground(Ui.round(activity, Ui.PANEL, Ui.COVER_RADIUS_DP));
                    cover.setClipToOutline(true);
                    coverBox.addView(cover, new FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                    TextView badge = Ui.text(activity, "", 12, Ui.ON_ACCENT, true);
                    badge.setGravity(Gravity.CENTER);
                    badge.setMinWidth(Ui.dp(activity, 24));
                    badge.setMinHeight(Ui.dp(activity, 24));
                    badge.setPadding(Ui.dp(activity, 6), 0, Ui.dp(activity, 6), 0);
                    badge.setBackground(Ui.round(activity, Ui.ACCENT, 12));
                    FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                            Gravity.TOP | Gravity.END);
                    blp.setMargins(0, Ui.dp(activity, 6), Ui.dp(activity, 6), 0);
                    coverBox.addView(badge, blp);
                    cell.addView(coverBox, new LinearLayout.LayoutParams(cellWidth, coverHeight));

                    TextView title = Ui.text(activity, "", 14, Ui.TEXT, false);
                    title.setLines(2);
                    title.setEllipsize(TextUtils.TruncateAt.END);
                    title.setLineSpacing(Ui.dp(activity, 3.6f), 1f);
                    title.setPadding(0, Ui.dp(activity, 4), 0, 0);
                    cell.addView(title, new LinearLayout.LayoutParams(
                            cellWidth, ViewGroup.LayoutParams.WRAP_CONTENT));
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    if (c > 0) lp.leftMargin = side;
                    row.addView(cell, lp);
                }
            }
            KageApp app = KageApp.get();
            for (int c = 0; c < COLUMNS; c++) {
                LinearLayout cell = (LinearLayout) row.getChildAt(c);
                FrameLayout coverBox = (FrameLayout) cell.getChildAt(0);
                ImageView cover = (ImageView) coverBox.getChildAt(0);
                TextView badge = (TextView) coverBox.getChildAt(1);
                TextView title = (TextView) cell.getChildAt(1);
                coverBox.setLayoutParams(new LinearLayout.LayoutParams(cellWidth, coverHeight));
                title.setLayoutParams(new LinearLayout.LayoutParams(
                        cellWidth, ViewGroup.LayoutParams.WRAP_CONTENT));
                int index = position * COLUMNS + c;
                if (index >= items.size()) {
                    cell.setVisibility(View.INVISIBLE);
                    cell.setOnClickListener(null);
                    cell.setClickable(false);
                    continue;
                }
                final Item item = items.get(index);
                cell.setVisibility(View.VISIBLE);
                cell.setContentDescription(item.manga.title + ", " + item.count + " new chapters");
                title.setText(item.manga.title);
                badge.setText(item.count > 99 ? "99+" : String.valueOf(item.count));
                app.images().load(cover, item.manga.coverUrl, cellWidth,
                        app.imageHeaders(item.manga.sourceId), null);
                cell.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        activity.openDetails(Records.entryOf(item.manga));
                    }
                });
            }
            return row;
        }
    }
}
