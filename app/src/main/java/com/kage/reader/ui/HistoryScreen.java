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
import com.kage.reader.database.HistoryRecord;

import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;

/**
 * History tab: manga the user has started reading, grouped by day (Today, Yesterday, then dates).
 *
 * Layout: a large "Search manga" bar that scrolls away with the list, day headers, and covers in rows
 * of exactly three. A Continue button reopens the most recent chapter. Long-press a cover to remove it
 * from history. Empty until a chapter is opened in the reader (never filled while Incognito is on).
 */
public final class HistoryScreen extends Screen {
    /** Covers per row, read from the "Covers per row" appearance setting when the screen is built. */
    private static int COLUMNS = 3;
    private static final int SIDE_DP = 18;
    private static final int ROW_GAP_DP = 16;
    private static final float COVER_RATIO = 1.38f;

    /** A row is either a day header (String) or a List of up to three HistoryRecord (one grid row). */
    private final List<Object> rows = new ArrayList<>();
    private final List<HistoryRecord> records = new ArrayList<>();
    private FrameLayout frame;
    private ListView list;
    private LinearLayout empty;
    private View continueButton;
    private View loading;
    private boolean loadedOnce;
    private boolean reloadPending;
    private BaseAdapter adapter;

    public HistoryScreen(MainActivity activity) {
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
        list.setPadding(0, 0, 0, Ui.dp(activity, 96));
        list.addHeaderView(searchBar(), null, false);
        adapter = new HistoryAdapter();
        list.setAdapter(adapter);
        frame.addView(list, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        empty = Ui.emptyFace(activity, Faces.history(), "No reading history yet.");
        frame.addView(empty, Ui.center());
        empty.setVisibility(View.GONE);

        // History is often the first tab after a cold start: show progress, never block.
        loading = Ui.spinner(activity);
        frame.addView(loading, new FrameLayout.LayoutParams(
                Ui.dp(activity, 36), Ui.dp(activity, 36), Gravity.CENTER));

        continueButton = continueButton();
        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(activity, 56),
                Gravity.BOTTOM | Gravity.END);
        clp.setMargins(0, 0, Ui.dp(activity, 18), Ui.dp(activity, 18));
        frame.addView(continueButton, clp);
        continueButton.setVisibility(View.GONE);

        reload();
        return frame;
    }

    /** Large pill search bar; it is list header content, so it scrolls out of view with the covers. */
    private View searchBar() {
        LinearLayout bar = Ui.horizontal(activity);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackground(Ui.searchField(activity));
        bar.setPadding(Ui.dp(activity, 20), 0, Ui.dp(activity, 6), 0);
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
                activity.openSearch(SearchScreen.Mode.HISTORY);
            }
        });

        // three-dot menu at the right of the bar: clears the history (the old header trash action)
        FrameLayout more = new FrameLayout(activity);
        more.setBackground(Ui.interactive(activity, 0x00000000, 24));
        more.setContentDescription("Clear history");
        more.addView(new IconView(activity, IconView.Kind.MORE, Ui.TEXT2),
                new FrameLayout.LayoutParams(Ui.dp(activity, 24), Ui.dp(activity, 24), Gravity.CENTER));
        more.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                confirmClear();
            }
        });
        bar.addView(more, new LinearLayout.LayoutParams(Ui.dp(activity, 48), Ui.dp(activity, 48)));

        LinearLayout holder = Ui.vertical(activity);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(activity, Ui.SEARCH_BAR_HEIGHT_DP));
        lp.setMargins(Ui.searchBarInset(activity), Ui.dp(activity, 4), Ui.searchBarInset(activity), Ui.dp(activity, SIDE_DP));
        holder.addView(bar, lp);
        return holder;
    }

    /** Floating "Continue" pill: reopens the most recently read chapter where the reader left off. */
    private View continueButton() {
        LinearLayout b = Ui.horizontal(activity);
        b.setGravity(Gravity.CENTER_VERTICAL);
        b.setBackground(Ui.interactive(activity, Ui.PILL, 18));
        b.setPadding(Ui.dp(activity, 20), 0, Ui.dp(activity, 24), 0);
        b.setElevation(Ui.dp(activity, 6));
        b.setContentDescription("Continue reading");
        b.addView(new IconView(activity, IconView.Kind.PLAY, Ui.PILL_TEXT),
                new LinearLayout.LayoutParams(Ui.dp(activity, 22), Ui.dp(activity, 22)));
        TextView label = Ui.text(activity, "Continue", 16, Ui.PILL_TEXT, true);
        label.setPadding(Ui.dp(activity, 12), 0, 0, 0);
        b.addView(label);
        b.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                continueReading();
            }
        });
        return b;
    }

    private void continueReading() {
        if (records.isEmpty()) return;
        HistoryRecord h = records.get(0);   // newest first
        if (h.chapterId == null || h.chapterId.isEmpty()) {
            activity.openDetails(Records.entryOf(h.manga));
            return;
        }
        activity.openReader(Records.entryOf(h.manga), h.chapterId, h.completed ? -1 : h.pageIndex);
    }

    @Override
    public void onResume() {
        if (frame != null) reload();
    }

    private void reload() {
        if (reloadPending) return;
        reloadPending = true;
        if (!loadedOnce && loading != null) loading.setVisibility(View.VISIBLE);
        Async.run(new Async.Work<List<HistoryRecord>>() {
            @Override
            public List<HistoryRecord> run() {
                return KageApp.get().db().listHistory();
            }
        }, new Async.Done<List<HistoryRecord>>() {
            @Override
            public void done(List<HistoryRecord> result, Exception error) {
                reloadPending = false;
                if (!usable()) return;
                if (loading != null) loading.setVisibility(View.GONE);
                if (result == null) {
                    com.kage.reader.ui.Ui.notice(activity,"Could not load history. Try reopening History.");
                    return;
                }
                records.clear();
                records.addAll(result);
                group();
                adapter.notifyDataSetChanged();
                loadedOnce = true;
                if (loading != null) loading.setVisibility(View.GONE);
                boolean any = !records.isEmpty();
                empty.setVisibility(any ? View.GONE : View.VISIBLE);
                continueButton.setVisibility(any ? View.VISIBLE : View.GONE);
            }
        });
    }

    private static long startOfDay(long millis) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(millis);
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    /** Day headers (Today, Yesterday, then the date) each followed by rows of three covers. */
    private void group() {
        rows.clear();
        long today = startOfDay(System.currentTimeMillis());
        long yesterday = startOfDay(today - 1);
        DateFormat dayFormat = DateFormat.getDateInstance(DateFormat.MEDIUM);
        long currentDay = Long.MIN_VALUE;
        List<HistoryRecord> gridRow = null;
        for (HistoryRecord h : records) {
            long day = startOfDay(h.lastReadAt);
            if (day != currentDay) {
                currentDay = day;
                gridRow = null;
                if (day == today) rows.add("Today");
                else if (day == yesterday) rows.add("Yesterday");
                else rows.add(dayFormat.format(new Date(day)));
            }
            if (gridRow == null || gridRow.size() == COLUMNS) {
                gridRow = new ArrayList<>(COLUMNS);
                rows.add(gridRow);
            }
            gridRow.add(h);
        }
    }

    private void confirmClear() {
        Ui.confirm(activity, "Clear history", "Remove all reading history? Your library is not affected.",
                "Clear", new Runnable() {
                    @Override
                    public void run() {
                        Async.run(new Async.Work<Boolean>() {
                            @Override
                            public Boolean run() {
                                KageApp.get().db().clearHistory();
                                return true;
                            }
                        }, new Async.Done<Boolean>() {
                            @Override
                            public void done(Boolean r, Exception e) {
                                if (usable()) {if(e==null){reload();Ui.notice(activity,"History deleted");}else Ui.notice(activity,"Could not delete history");}
                            }
                        });
                    }
                });
    }

    /** Centred pop-up on long-press: delete this title from history, Yes or No. */
    private void confirmRemove(final HistoryRecord h) {
        Ui.dialog(activity).setTitle("Delete from history?")
                .setMessage("\"" + h.manga.title + "\"")
                .setNegativeButton("No", null)
                .setPositiveButton("Yes", new android.content.DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(android.content.DialogInterface d, int w) {
                        Async.run(new Async.Work<Boolean>() {
                            @Override
                            public Boolean run() {
                                KageApp.get().db().removeHistory(h.manga.id);
                                return true;
                            }
                        }, new Async.Done<Boolean>() {
                            @Override
                            public void done(Boolean r, Exception e) {
                                if (usable()) reload();
                            }
                        });
                    }
                }).show();
    }

    private final class HistoryAdapter extends BaseAdapter {
        @Override public int getCount() { return rows.size(); }
        @Override public Object getItem(int i) { return rows.get(i); }
        @Override public long getItemId(int i) { return i; }
        @Override public int getViewTypeCount() { return 2; }
        @Override public int getItemViewType(int i) { return rows.get(i) instanceof String ? 0 : 1; }
        @Override public boolean isEnabled(int i) { return false; }

        @Override
        @SuppressWarnings("unchecked")
        public View getView(int position, View convertView, ViewGroup parent) {
            Object item = rows.get(position);
            int side = Ui.dp(activity, SIDE_DP);
            if (item instanceof String) {
                TextView t = convertView instanceof TextView ? (TextView) convertView
                        : Ui.text(activity, "", 15, Ui.TEXT, true);
                t.setText((String) item);
                t.setPadding(side, Ui.dp(activity, 12), side, Ui.dp(activity, 12));
                return t;
            }
            List<HistoryRecord> group = (List<HistoryRecord>) item;
            int available = parent.getWidth() > 0 ? parent.getWidth() : Ui.screenWidth(activity);
            int cellWidth = LayoutMetrics.cellWidth(available, side * 2, side, COLUMNS);
            int coverHeight = Math.round(cellWidth * COVER_RATIO);

            LinearLayout row = convertView instanceof LinearLayout ? (LinearLayout) convertView : null;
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
                if (c >= group.size()) {
                    cell.setVisibility(View.INVISIBLE);
                    cell.setOnClickListener(null);
                    cell.setOnLongClickListener(null);
                    cell.setClickable(false);
                    cell.setLongClickable(false);
                    continue;
                }
                final HistoryRecord h = group.get(c);
                cell.setVisibility(View.VISIBLE);
                cell.setContentDescription(h.manga.title);
                cover.setContentDescription("Cover: " + h.manga.title);
                title.setText(h.manga.title);
                // Headers are optional for cover art: never wait for source init in a list row.
                app.images().load(cover, h.manga.coverUrl, cellWidth,
                        app.imageHeadersIfReady(h.manga.sourceId), null);
                cell.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        activity.openDetails(Records.entryOf(h.manga));
                    }
                });
                cell.setOnLongClickListener(new View.OnLongClickListener() {
                    @Override
                    public boolean onLongClick(View v) {
                        confirmRemove(h);
                        return true;
                    }
                });
            }
            return row;
        }
    }
}
