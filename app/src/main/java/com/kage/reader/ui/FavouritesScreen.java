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
import com.kage.reader.database.MangaRecord;
import com.kage.reader.sources.MangaEntry;

import java.util.ArrayList;
import java.util.List;

/**
 * Library: the user's explicit favourites. Titles are added only from the details page.
 *
 * Layout: a large "Search manga" bar that scrolls away with the list, then covers in rows of exactly
 * three. An empty library shows one centred line of text.
 */
public final class FavouritesScreen extends Screen {
    /** Covers per row, read from the "Covers per row" appearance setting when the screen is built. */
    private static int COLUMNS = 3;
    private static final int SIDE_DP = 18;           // left/right margin and gap between covers
    private static final int ROW_GAP_DP = 16;
    private static final float COVER_RATIO = 1.38f;   // cover height / width

    private final List<MangaEntry> items = new ArrayList<>();
    private FrameLayout frame;
    private ListView list;
    private LinearLayout empty;
    private BaseAdapter adapter;

    public FavouritesScreen(MainActivity activity) {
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

        // Only this one line when the library is empty, centred in the middle of the screen.
        empty = Ui.emptyFace(activity, Faces.library(), "Your library is empty.");
        frame.addView(empty, Ui.center());
        empty.setVisibility(View.GONE);
        reload();
        return frame;
    }

    /** Large pill search bar. It is list header content, so it scrolls out of view with the covers. */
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
        IconView local = Ui.barIcon(activity, IconView.Kind.DOWNLOAD,
                v -> activity.push(new LocalScreen(activity)));
        local.setContentDescription("Local storage — downloaded manga");
        local.setTag("library-local-downloads");
        bar.addView(local, new LinearLayout.LayoutParams(Ui.dp(activity, 48), Ui.dp(activity, 48)));
        bar.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                activity.openSearch(SearchScreen.Mode.LIBRARY);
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
    public void onResume() {
        if (frame != null) reload();
    }

    private void reload() {
        Async.run(new Async.Work<List<MangaRecord>>() {
            @Override
            public List<MangaRecord> run() {
                return KageApp.get().db().listFavourites();
            }
        }, new Async.Done<List<MangaRecord>>() {
            @Override
            public void done(List<MangaRecord> result, Exception error) {
                if (!usable() || result == null) return;
                items.clear();
                for (MangaRecord r : result) items.add(Records.entryOf(r));
                adapter.notifyDataSetChanged();
                empty.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
            }
        });
    }

    private void confirmRemove(final MangaEntry entry) {
        Ui.confirm(activity, "Remove from Favourites", "Remove \"" + entry.title + "\" from your library?",
                "Remove", new Runnable() {
                    @Override
                    public void run() {
                        Async.run(new Async.Work<Boolean>() {
                            @Override
                            public Boolean run() {
                                long id = KageApp.get().db().findMangaId(entry.sourceId, entry.id);
                                if (id >= 0) KageApp.get().db().setFavourite(id, false);
                                return true;
                            }
                        }, new Async.Done<Boolean>() {
                            @Override
                            public void done(Boolean r, Exception e) {
                                if (usable()) {if(e==null){reload();Ui.notice(activity,"Removed from favourites");}else Ui.notice(activity,"Could not remove favourite");}
                            }
                        });
                    }
                });
    }

    /** One list row holds three covers side by side; the list scrolls vertically. */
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
                    ImageView cover = new ImageView(activity);
                    cover.setScaleType(ImageView.ScaleType.CENTER_CROP);
                    cover.setBackground(Ui.round(activity, Ui.PANEL, Ui.COVER_RADIUS_DP));
                    cover.setClipToOutline(true);
                    cell.addView(cover, new LinearLayout.LayoutParams(cellWidth, coverHeight));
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
                ImageView cover = (ImageView) cell.getChildAt(0);
                TextView title = (TextView) cell.getChildAt(1);
                cover.setLayoutParams(new LinearLayout.LayoutParams(cellWidth, coverHeight));
                title.setLayoutParams(new LinearLayout.LayoutParams(
                        cellWidth, ViewGroup.LayoutParams.WRAP_CONTENT));
                int index = position * COLUMNS + c;
                if (index >= items.size()) {
                    cell.setVisibility(View.INVISIBLE);
                    cell.setOnClickListener(null);
                    cell.setOnLongClickListener(null);
                    cell.setClickable(false);
                    cell.setLongClickable(false);
                    continue;
                }
                final MangaEntry e = items.get(index);
                cell.setVisibility(View.VISIBLE);
                cell.setContentDescription(e.title);
                cover.setContentDescription("Cover: " + e.title);
                title.setText(e.title);
                app.images().load(cover, e.coverUrl, cellWidth, app.imageHeaders(e.sourceId), null);
                cell.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        activity.openDetails(e);
                    }
                });
                cell.setOnLongClickListener(new View.OnLongClickListener() {
                    @Override
                    public boolean onLongClick(View v) {
                        confirmRemove(e);
                        return true;
                    }
                });
            }
            return row;
        }
    }
}
