package com.kage.reader.ui;

import android.app.AlertDialog;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.TextView;

import com.kage.reader.KageApp;
import com.kage.reader.MainActivity;
import com.kage.reader.core.Async;
import com.kage.reader.core.Format;
import com.kage.reader.core.Records;
import com.kage.reader.database.BookmarkRecord;
import com.kage.reader.database.MangaRecord;

import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import com.kage.reader.ui.BookmarkGroups.Group;

/**
 * Bookmarks tab: the same cover grid as History, but grouped by manga instead of by chapter.
 *
 * Each cover stands for one bookmarked title. Tapping it opens a small centred pop-up that lists the
 * chapters saved for that title (newest first) with their page number and age; tapping one reopens
 * the reader at exactly that page. Long-press a chapter row to delete that single bookmark. The day
 * headers (Today, Yesterday, date) follow the most recent bookmark of each title, matching History.
 */
public final class BookmarksScreen extends Screen {
    private static final int SIDE_DP = 18;
    private static final int ROW_GAP_DP = 16;
    private static final float COVER_RATIO = 1.38f;

    /** A row is either a day header (String) or one grid line of up to COLUMNS titles. */
    private final List<Object> rows = new ArrayList<>();
    private final List<Group> groups = new ArrayList<>();
    private BaseAdapter adapter;
    private ListView list;
    private View empty;
    private int columns = 3;

    public BookmarksScreen(MainActivity activity) {
        super(activity);
    }

    @Override
    protected View build() {
        columns = Math.max(1, KageApp.get().prefs().gridColumns());

        LinearLayout page = Ui.vertical(activity);
        LinearLayout bar = Ui.horizontal(activity);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.addView(Ui.barIcon(activity, IconView.Kind.BACK, v -> activity.pop()));
        bar.addView(Ui.text(activity, "Bookmarks", 22, Ui.TEXT, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        IconView searchIcon = Ui.barIcon(activity, IconView.Kind.SEARCH,
                v -> activity.push(new BookmarksSearchScreen(activity)));
        searchIcon.setContentDescription("Search bookmarks");
        bar.addView(searchIcon);
        page.addView(bar);

        FrameLayout frame = new FrameLayout(activity);
        list = new ListView(activity);
        list.setDivider(null);
        list.setSelector(android.R.color.transparent);
        list.setClipToPadding(false);
        list.setPadding(0, Ui.dp(activity, 4), 0, Ui.dp(activity, 24));
        adapter = new BookmarksAdapter();
        list.setAdapter(adapter);
        frame.addView(list, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        empty = Ui.emptyState(activity, IconView.Kind.BOOKMARK, "No bookmarks",
                "Bookmark a page in the reader and it will show up here.");
        frame.addView(empty, Ui.center());
        empty.setVisibility(View.GONE);

        page.addView(frame, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        reload();
        return page;
    }

    @Override
    public void onResume() {
        if (list != null) reload();
    }

    private void reload() {
        Async.run(new Async.Work<List<BookmarkRecord>>() {
            @Override
            public List<BookmarkRecord> run() {
                return KageApp.get().db().listBookmarks();
            }
        }, new Async.Done<List<BookmarkRecord>>() {
            @Override
            public void done(List<BookmarkRecord> result, Exception error) {
                if (!usable() || result == null) return;
                groups.clear();
                groups.addAll(BookmarkGroups.group(result));
                group();
                adapter.notifyDataSetChanged();
                boolean any = !groups.isEmpty();
                empty.setVisibility(any ? View.GONE : View.VISIBLE);
                list.setVisibility(any ? View.VISIBLE : View.GONE);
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

    /** Day headers, then rows of covers — the same rhythm as History. */
    private void group() {
        rows.clear();
        long today = startOfDay(System.currentTimeMillis());
        long yesterday = startOfDay(today - 1);
        DateFormat dayFormat = DateFormat.getDateInstance(DateFormat.MEDIUM);
        long currentDay = Long.MIN_VALUE;
        List<Group> gridRow = null;
        for (Group g : groups) {
            long day = startOfDay(g.newest);
            if (day != currentDay) {
                currentDay = day;
                gridRow = null;
                if (day == today) rows.add("Today");
                else if (day == yesterday) rows.add("Yesterday");
                else rows.add(dayFormat.format(new Date(day)));
            }
            if (gridRow == null || gridRow.size() == columns) {
                gridRow = new ArrayList<>(columns);
                rows.add(gridRow);
            }
            gridRow.add(g);
        }
    }

    /** Centred pop-up: the chapters saved for one title, newest first. */
    private void showChapters(final Group group) {
        showSavedChapters(activity, group.manga, group.marks, this::reload);
    }

    public static void showSavedChapters(final MainActivity activity, final MangaRecord manga,
            final List<BookmarkRecord> marks, final Runnable changed) {
        final AlertDialog dialog = Ui.dialog(activity).create();
        ScrollView scroll = new ScrollView(activity);
        LinearLayout card = Ui.vertical(activity);
        card.setPadding(Ui.dp(activity, 6), Ui.dp(activity, 4), Ui.dp(activity, 6), Ui.dp(activity, 4));
        for (final BookmarkRecord b : marks) {
            LinearLayout row = Ui.vertical(activity);
            row.setPadding(Ui.dp(activity, 14), Ui.dp(activity, 10), Ui.dp(activity, 14), Ui.dp(activity, 10));
            row.setBackground(Ui.interactive(activity, 0x00000000, 10));
            String name = b.chapterName == null || b.chapterName.trim().isEmpty()
                    ? "Chapter" : b.chapterName.trim();
            TextView chapter = Ui.text(activity, name, 15, Ui.TEXT, false);
            chapter.setSingleLine(true);
            chapter.setEllipsize(TextUtils.TruncateAt.END);
            row.addView(chapter);
            row.addView(Ui.text(activity,
                    "Page " + (b.pageIndex + 1) + "  \u00b7  " + Format.timeAgo(b.createdAt),
                    12, Ui.TEXT2, false));
            row.setContentDescription(name + ", page " + (b.pageIndex + 1));
            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    dialog.dismiss();
                    activity.openReader(Records.entryOf(manga), b.chapterId, b.pageIndex);
                }
            });
            row.setOnLongClickListener(new View.OnLongClickListener() {
                @Override
                public boolean onLongClick(View v) {
                    dialog.dismiss();
                    confirmDelete(activity, manga, b, changed);
                    return true;
                }
            });
            card.addView(row, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        scroll.addView(card);

        dialog.setTitle(manga.title);
        dialog.setView(scroll);
        dialog.setButton(android.content.DialogInterface.BUTTON_NEGATIVE, "Close",
                (android.content.DialogInterface.OnClickListener) null);
        dialog.show();
    }

    private static void confirmDelete(final MainActivity activity, final MangaRecord manga, final BookmarkRecord b, final Runnable changed) {
        String name = b.chapterName == null || b.chapterName.trim().isEmpty() ? "this chapter" : b.chapterName;
        Ui.dialog(activity)
                .setTitle("Delete bookmark?")
                .setMessage(manga.title + "\n" + name + " \u00b7 page " + (b.pageIndex + 1))
                .setNegativeButton("No", null)
                .setPositiveButton("Yes", new android.content.DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(android.content.DialogInterface d, int w) {
                        Async.run(new Async.Work<Boolean>() {
                            @Override
                            public Boolean run() {
                                KageApp.get().db().removeBookmark(b.id);
                                return true;
                            }
                        }, new Async.Done<Boolean>() {
                            @Override
                            public void done(Boolean r, Exception e) {
                                if (!activity.isFinishing() && !activity.isDestroyed()) {
                                    if (e == null) {changed.run();Ui.notice(activity,"Bookmark deleted");}
                                    else Ui.message(activity, "Delete failed", "Could not remove bookmark.");
                                }
                            }
                        });
                    }
                }).show();
    }

    private final class BookmarksAdapter extends BaseAdapter {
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
            List<Group> line = (List<Group>) item;
            int available = parent.getWidth() > 0 ? parent.getWidth() : Ui.screenWidth(activity);
            int cellWidth = LayoutMetrics.cellWidth(available, side * 2, side, columns);
            int coverHeight = Math.round(cellWidth * COVER_RATIO);

            LinearLayout row = convertView instanceof LinearLayout ? (LinearLayout) convertView : null;
            if (row == null) {
                row = Ui.horizontal(activity);
                row.setPadding(side, 0, side, Ui.dp(activity, ROW_GAP_DP));
                for (int c = 0; c < columns; c++) {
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
            for (int c = 0; c < columns; c++) {
                LinearLayout cell = (LinearLayout) row.getChildAt(c);
                ImageView cover = (ImageView) cell.getChildAt(0);
                TextView title = (TextView) cell.getChildAt(1);
                cover.setLayoutParams(new LinearLayout.LayoutParams(cellWidth, coverHeight));
                title.setLayoutParams(new LinearLayout.LayoutParams(
                        cellWidth, ViewGroup.LayoutParams.WRAP_CONTENT));
                if (c >= line.size()) {
                    cell.setVisibility(View.INVISIBLE);
                    cell.setOnClickListener(null);
                    cell.setClickable(false);
                    cell.setLongClickable(false);
                    continue;
                }
                final Group g = line.get(c);
                cell.setVisibility(View.VISIBLE);
                cell.setContentDescription(g.manga.title);
                cover.setContentDescription("Cover: " + g.manga.title);
                title.setText(g.manga.title);
                app.images().load(cover, g.manga.coverUrl, cellWidth,
                        app.imageHeadersIfReady(g.manga.sourceId), null);
                cell.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        showChapters(g);
                    }
                });
                cell.setOnLongClickListener(new View.OnLongClickListener() {
                    @Override
                    public boolean onLongClick(View v) {
                        showChapters(g);
                        return true;
                    }
                });
            }
            return row;
        }
    }
}
