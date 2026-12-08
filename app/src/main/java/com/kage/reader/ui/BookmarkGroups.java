package com.kage.reader.ui;

import com.kage.reader.database.BookmarkRecord;
import com.kage.reader.database.MangaRecord;
import java.util.*;

/** Shared title grouping for the Bookmarks tab and bookmark search. No database writes. */
public final class BookmarkGroups {
    private BookmarkGroups() {}
    public static final class Group {
        public final MangaRecord manga;
        public final List<BookmarkRecord> marks = new ArrayList<>();
        public long newest;
        Group(MangaRecord manga) { this.manga = manga; }
    }
    public static List<Group> group(List<BookmarkRecord> records) {
        Map<Long,Group> byTitle = new LinkedHashMap<>();
        if (records != null) for (BookmarkRecord b : records) {
            if (b == null || b.manga == null) continue;
            Group g = byTitle.get(b.manga.id);
            if (g == null) { g = new Group(b.manga); byTitle.put(b.manga.id,g); }
            g.marks.add(b);
            g.newest = Math.max(g.newest,b.createdAt);
        }
        List<Group> groups = new ArrayList<>(byTitle.values());
        for (Group g : groups) g.marks.sort((a,b) -> Long.compare(b.createdAt,a.createdAt));
        groups.sort((a,b) -> Long.compare(b.newest,a.newest));
        return groups;
    }
}
