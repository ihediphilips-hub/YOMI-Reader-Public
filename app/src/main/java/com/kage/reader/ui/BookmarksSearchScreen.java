package com.kage.reader.ui;

import com.kage.reader.MainActivity;
import com.kage.reader.KageApp;
import com.kage.reader.core.Records;
import com.kage.reader.database.BookmarkRecord;
import com.kage.reader.sources.MangaEntry;
import java.util.*;

/** Search one cover per bookmarked title; tap for all of that title's saved chapters/pages. */
public final class BookmarksSearchScreen extends SavedSearchScreen {
    private final Map<MangaEntry,BookmarkGroups.Group> records = Collections.synchronizedMap(new IdentityHashMap<>());
    public BookmarksSearchScreen(MainActivity activity) { super(activity,"bookmarks","Search bookmarks","No bookmarks yet."); }
    @Override protected List<MangaEntry> load() {
        List<MangaEntry> entries = new ArrayList<>();
        for (BookmarkGroups.Group group : BookmarkGroups.group(KageApp.get().db().listBookmarks())) {
            MangaEntry entry = Records.entryOf(group.manga);
            records.put(entry,group);
            entries.add(entry);
        }
        return entries;
    }
    @Override protected List<MangaEntry> filter(List<MangaEntry> all,String query) {
        String q = query.trim().toLowerCase(Locale.ROOT);
        List<MangaEntry> out = new ArrayList<>();
        for (MangaEntry entry : all) {
            BookmarkGroups.Group group = records.get(entry);
            boolean matches = SavedSearchQuery.matches(entry.title,null,0,q);
            if (!matches && group != null) for (BookmarkRecord b : group.marks) {
                if (SavedSearchQuery.matches(entry.title,b.chapterName,b.pageIndex+1,q)) { matches = true; break; }
            }
            if (matches) out.add(entry);
        }
        return out;
    }
    @Override protected void open(MangaEntry entry) {
        BookmarkGroups.Group group = records.get(entry);
        if (group != null) BookmarksScreen.showSavedChapters(activity,group.manga,group.marks,this::onResume);
    }
}
