package com.kage.reader.ui;

import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import com.kage.reader.KageApp;
import com.kage.reader.MainActivity;
import com.kage.reader.core.Async;
import com.kage.reader.core.Format;
import com.kage.reader.core.Records;
import com.kage.reader.database.BookmarkRecord;

import java.util.ArrayList;
import java.util.List;

/** Pages the user bookmarked in the reader. Tap to reopen at that page, long-press to delete. */
public final class BookmarksScreen extends Screen {
    private final List<BookmarkRecord> items = new ArrayList<>();
    private BaseAdapter adapter;
    private View empty;
    private ListView list;

    public BookmarksScreen(MainActivity activity) {
        super(activity);
    }

    @Override
    protected View build() {
        LinearLayout page = Ui.vertical(activity);
        page.addView(Ui.topBar(activity, "Bookmarks", new Runnable() {
            @Override
            public void run() {
                activity.pop();
            }
        }));
        FrameLayout frame = new FrameLayout(activity);
        empty = Ui.emptyState(activity, IconView.Kind.BOOKMARK, "No bookmarks",
                "No bookmarks yet.");
        frame.addView(empty, Ui.center());
        list = new ListView(activity);
        list.setDivider(new android.graphics.drawable.ColorDrawable(Ui.BG));
        list.setDividerHeight(Ui.dp(activity,8));
        list.setPadding(Ui.dp(activity,16),Ui.dp(activity,8),Ui.dp(activity,16),Ui.dp(activity,24));
        list.setClipToPadding(false);
        adapter = new BaseAdapter() {
            @Override public int getCount() { return items.size(); }
            @Override public Object getItem(int i) { return items.get(i); }
            @Override public long getItemId(int i) { return i; }

            @Override
            public View getView(int position, View convertView, ViewGroup parent) {
                BookmarkRecord b = items.get(position);
                LinearLayout row = Ui.vertical(activity);
                row.setPadding(Ui.dp(activity, 20), Ui.dp(activity, 14), Ui.dp(activity, 20), Ui.dp(activity, 14));
                row.setMinimumHeight(Ui.dp(activity, 64));
                row.setBackground(SettingsStyle.card(activity));
                row.addView(Ui.text(activity, b.manga.title, 15, Ui.TEXT, true));
                String chapter = b.chapterName == null || b.chapterName.isEmpty() ? "Chapter" : b.chapterName;
                row.addView(Ui.text(activity, chapter + " · page " + (b.pageIndex + 1) + " · "
                        + Format.timeAgo(b.createdAt), 12, Ui.TEXT2, false));
                return row;
            }
        };
        list.setAdapter(adapter);
        list.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> p, View v, int position, long id) {
                BookmarkRecord b = items.get(position);
                activity.openReader(Records.entryOf(b.manga), b.chapterId, b.pageIndex);
            }
        });
        list.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            @Override
            public boolean onItemLongClick(AdapterView<?> p, View v, int position, long id) {
                final BookmarkRecord b = items.get(position);
                Ui.confirm(activity, "Delete bookmark", "Delete this bookmark?", "Delete", new Runnable() {
                    @Override
                    public void run() {
                        Async.run(new Async.Work<Boolean>() {
                            @Override
                            public Boolean run() {
                                KageApp.get().db().removeBookmark(b.id);
                                return true;
                            }
                        }, new Async.Done<Boolean>() {
                            @Override
                            public void done(Boolean r, Exception e) {
                                if (usable()) reload();
                            }
                        });
                    }
                });
                return true;
            }
        });
        frame.addView(list, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        page.addView(frame, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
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
                items.clear();
                items.addAll(result);
                adapter.notifyDataSetChanged();
                empty.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
                list.setVisibility(items.isEmpty() ? View.GONE : View.VISIBLE);
            }
        });
    }
}
