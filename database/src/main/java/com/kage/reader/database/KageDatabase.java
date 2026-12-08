package com.kage.reader.database;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Local persistence. All methods are blocking: call them off the UI thread.
 * Favourites, history, progress and bookmarks live only on this device.
 */
public final class KageDatabase extends SQLiteOpenHelper {

    private static final String MANGA_COLS =
            "m._id AS m_id, m.source_id AS m_source_id, m.source_manga_id AS m_source_manga_id, "
                    + "m.title AS m_title, m.cover_url AS m_cover_url, m.description AS m_description, "
                    + "m.status AS m_status, m.author AS m_author, m.artist AS m_artist, m.genres AS m_genres";

    public KageDatabase(Context context) {
        super(context.getApplicationContext(), DatabaseContract.DATABASE_NAME, null,
                DatabaseContract.DATABASE_VERSION);
    }

    @Override
    public void onConfigure(SQLiteDatabase db) {
        super.onConfigure(db);
        db.setForeignKeyConstraintsEnabled(true);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE manga (_id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "source_id TEXT NOT NULL, source_manga_id TEXT NOT NULL, title TEXT NOT NULL, "
                + "cover_url TEXT, description TEXT, status TEXT, author TEXT, artist TEXT, genres TEXT, "
                + "refreshed_at INTEGER NOT NULL DEFAULT 0, UNIQUE(source_id, source_manga_id))");
        db.execSQL("CREATE INDEX idx_manga_source ON manga(source_id)");

        db.execSQL("CREATE TABLE favourites (manga_id INTEGER PRIMARY KEY "
                + "REFERENCES manga(_id) ON DELETE CASCADE, added_at INTEGER NOT NULL)");
        db.execSQL("CREATE INDEX idx_favourites_added ON favourites(added_at)");

        db.execSQL("CREATE TABLE history (manga_id INTEGER PRIMARY KEY "
                + "REFERENCES manga(_id) ON DELETE CASCADE, chapter_id TEXT NOT NULL, chapter_name TEXT, "
                + "last_read_at INTEGER NOT NULL, page_index INTEGER NOT NULL DEFAULT 0, "
                + "completed INTEGER NOT NULL DEFAULT 0)");
        db.execSQL("CREATE INDEX idx_history_last_read ON history(last_read_at)");

        db.execSQL("CREATE TABLE progress (manga_id INTEGER NOT NULL "
                + "REFERENCES manga(_id) ON DELETE CASCADE, chapter_id TEXT NOT NULL, "
                + "page_index INTEGER NOT NULL DEFAULT 0, page_count INTEGER NOT NULL DEFAULT 0, "
                + "mode TEXT, direction TEXT, completed INTEGER NOT NULL DEFAULT 0, "
                + "updated_at INTEGER NOT NULL, PRIMARY KEY (manga_id, chapter_id))");

        db.execSQL("CREATE TABLE bookmarks (_id INTEGER PRIMARY KEY AUTOINCREMENT, manga_id INTEGER NOT NULL "
                + "REFERENCES manga(_id) ON DELETE CASCADE, chapter_id TEXT NOT NULL, chapter_name TEXT, "
                + "page_index INTEGER NOT NULL, note TEXT, created_at INTEGER NOT NULL)");
        db.execSQL("CREATE INDEX idx_bookmarks_manga ON bookmarks(manga_id)");

        db.execSQL("CREATE TABLE sources (id TEXT PRIMARY KEY, name TEXT NOT NULL, base_url TEXT, "
                + "language TEXT, enabled INTEGER NOT NULL DEFAULT 1, capabilities TEXT, "
                + "connector_version INTEGER NOT NULL DEFAULT 0)");

        db.execSQL("CREATE TABLE downloads (_id INTEGER PRIMARY KEY AUTOINCREMENT, manga_id INTEGER NOT NULL "
                + "REFERENCES manga(_id) ON DELETE CASCADE, chapter_id TEXT NOT NULL, destination TEXT, "
                + "status TEXT NOT NULL, progress INTEGER NOT NULL DEFAULT 0, "
                + "verified INTEGER NOT NULL DEFAULT 0, UNIQUE(manga_id, chapter_id))");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        // Version 1 is the first schema. Future versions add an incremental step here, e.g.
        // if (oldVersion < 2) { db.execSQL("ALTER TABLE ..."); }
        // User data must never be dropped by an upgrade.
    }

    // ---------------------------------------------------------------- manga

    /** Inserts or updates a manga and returns its local id. Null fields never overwrite stored values. */
    public long upsertManga(MangaRecord m) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            long id = findMangaId(db, m.sourceId, m.sourceMangaId);
            ContentValues v = new ContentValues();
            if (m.title != null && !m.title.isEmpty()) v.put("title", m.title);
            if (m.coverUrl != null) v.put("cover_url", m.coverUrl);
            if (m.description != null) v.put("description", m.description);
            if (m.status != null) v.put("status", m.status);
            if (m.author != null) v.put("author", m.author);
            if (m.artist != null) v.put("artist", m.artist);
            if (m.genres != null) v.put("genres", m.genres);
            if (m.description != null || m.genres != null) {
                v.put("refreshed_at", System.currentTimeMillis());
            }
            if (id >= 0) {
                if (v.size() > 0) db.update(DatabaseContract.TABLE_MANGA, v, "_id=?", new String[]{String.valueOf(id)});
            } else {
                v.put("source_id", m.sourceId);
                v.put("source_manga_id", m.sourceMangaId);
                if (!v.containsKey("title")) v.put("title", "");
                id = db.insertOrThrow(DatabaseContract.TABLE_MANGA, null, v);
            }
            db.setTransactionSuccessful();
            m.id = id;
            return id;
        } finally {
            db.endTransaction();
        }
    }

    /** Returns the local id or -1 if the manga has never been stored. */
    public long findMangaId(String sourceId, String sourceMangaId) {
        return findMangaId(getReadableDatabase(), sourceId, sourceMangaId);
    }

    private static long findMangaId(SQLiteDatabase db, String sourceId, String sourceMangaId) {
        Cursor c = db.query(DatabaseContract.TABLE_MANGA, new String[]{"_id"},
                "source_id=? AND source_manga_id=?", new String[]{sourceId, sourceMangaId}, null, null, null);
        try {
            return c.moveToFirst() ? c.getLong(0) : -1;
        } finally {
            c.close();
        }
    }

    private static String str(Cursor c, String col) {
        int i = c.getColumnIndexOrThrow(col);
        return c.isNull(i) ? null : c.getString(i);
    }

    private static MangaRecord mangaFrom(Cursor c) {
        MangaRecord m = new MangaRecord(str(c, "m_source_id"), str(c, "m_source_manga_id"), str(c, "m_title"));
        m.id = c.getLong(c.getColumnIndexOrThrow("m_id"));
        m.coverUrl = str(c, "m_cover_url");
        m.description = str(c, "m_description");
        m.status = str(c, "m_status");
        m.author = str(c, "m_author");
        m.artist = str(c, "m_artist");
        m.genres = str(c, "m_genres");
        return m;
    }

    // ------------------------------------------------------------ favourites

    public void setFavourite(long mangaId, boolean favourite) {
        SQLiteDatabase db = getWritableDatabase();
        if (favourite) {
            ContentValues v = new ContentValues();
            v.put("manga_id", mangaId);
            v.put("added_at", System.currentTimeMillis());
            db.insertWithOnConflict(DatabaseContract.TABLE_FAVOURITES, null, v, SQLiteDatabase.CONFLICT_IGNORE);
        } else {
            db.delete(DatabaseContract.TABLE_FAVOURITES, "manga_id=?", new String[]{String.valueOf(mangaId)});
        }
    }

    public boolean isFavourite(long mangaId) {
        Cursor c = getReadableDatabase().query(DatabaseContract.TABLE_FAVOURITES, new String[]{"manga_id"},
                "manga_id=?", new String[]{String.valueOf(mangaId)}, null, null, null);
        try {
            return c.moveToFirst();
        } finally {
            c.close();
        }
    }

    public List<MangaRecord> listFavourites() {
        Cursor c = getReadableDatabase().rawQuery("SELECT " + MANGA_COLS
                + " FROM favourites f JOIN manga m ON m._id = f.manga_id ORDER BY f.added_at DESC", null);
        List<MangaRecord> out = new ArrayList<>();
        try {
            while (c.moveToNext()) out.add(mangaFrom(c));
        } finally {
            c.close();
        }
        return out;
    }

    // --------------------------------------------------------------- history

    /**
     * Records that the user is reading a chapter (creates or updates the history entry and the
     * chapter progress). Only call this for real reading activity, never when merely opening details.
     */
    public void recordReading(long mangaId, String chapterId, String chapterName, int pageIndex,
                              int pageCount, boolean completed, String mode, String direction) {
        SQLiteDatabase db = getWritableDatabase();
        long now = System.currentTimeMillis();
        db.beginTransaction();
        try {
            ContentValues h = new ContentValues();
            h.put("manga_id", mangaId);
            h.put("chapter_id", chapterId);
            h.put("chapter_name", chapterName);
            h.put("last_read_at", now);
            h.put("page_index", pageIndex);
            h.put("completed", completed ? 1 : 0);
            db.insertWithOnConflict(DatabaseContract.TABLE_HISTORY, null, h, SQLiteDatabase.CONFLICT_REPLACE);

            ProgressRecord old = getProgress(db, mangaId, chapterId);
            boolean done = completed || (old != null && old.completed);
            ContentValues p = new ContentValues();
            p.put("manga_id", mangaId);
            p.put("chapter_id", chapterId);
            p.put("page_index", pageIndex);
            p.put("page_count", pageCount);
            p.put("mode", mode);
            p.put("direction", direction);
            p.put("completed", done ? 1 : 0);
            p.put("updated_at", now);
            db.insertWithOnConflict(DatabaseContract.TABLE_PROGRESS, null, p, SQLiteDatabase.CONFLICT_REPLACE);
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    public HistoryRecord getHistory(long mangaId) {
        Cursor c = getReadableDatabase().rawQuery("SELECT " + MANGA_COLS
                + ", h.chapter_id AS h_chapter_id, h.chapter_name AS h_chapter_name, "
                + "h.last_read_at AS h_last_read_at, h.page_index AS h_page_index, h.completed AS h_completed "
                + "FROM history h JOIN manga m ON m._id = h.manga_id WHERE h.manga_id = ?",
                new String[]{String.valueOf(mangaId)});
        try {
            return c.moveToFirst() ? historyFrom(c) : null;
        } finally {
            c.close();
        }
    }

    public List<HistoryRecord> listHistory() {
        Cursor c = getReadableDatabase().rawQuery("SELECT " + MANGA_COLS
                + ", h.chapter_id AS h_chapter_id, h.chapter_name AS h_chapter_name, "
                + "h.last_read_at AS h_last_read_at, h.page_index AS h_page_index, h.completed AS h_completed "
                + "FROM history h JOIN manga m ON m._id = h.manga_id ORDER BY h.last_read_at DESC", null);
        List<HistoryRecord> out = new ArrayList<>();
        try {
            while (c.moveToNext()) out.add(historyFrom(c));
        } finally {
            c.close();
        }
        return out;
    }

    private static HistoryRecord historyFrom(Cursor c) {
        HistoryRecord h = new HistoryRecord();
        h.manga = mangaFrom(c);
        h.chapterId = str(c, "h_chapter_id");
        h.chapterName = str(c, "h_chapter_name");
        h.lastReadAt = c.getLong(c.getColumnIndexOrThrow("h_last_read_at"));
        h.pageIndex = c.getInt(c.getColumnIndexOrThrow("h_page_index"));
        h.completed = c.getInt(c.getColumnIndexOrThrow("h_completed")) != 0;
        return h;
    }

    public void removeHistory(long mangaId) {
        getWritableDatabase().delete(DatabaseContract.TABLE_HISTORY, "manga_id=?",
                new String[]{String.valueOf(mangaId)});
    }

    public void clearHistory() {
        getWritableDatabase().delete(DatabaseContract.TABLE_HISTORY, null, null);
    }

    // -------------------------------------------------------------- progress

    public ProgressRecord getProgress(long mangaId, String chapterId) {
        return getProgress(getReadableDatabase(), mangaId, chapterId);
    }

    private static ProgressRecord getProgress(SQLiteDatabase db, long mangaId, String chapterId) {
        Cursor c = db.query(DatabaseContract.TABLE_PROGRESS,
                new String[]{"page_index", "page_count", "mode", "direction", "completed", "updated_at"},
                "manga_id=? AND chapter_id=?", new String[]{String.valueOf(mangaId), chapterId},
                null, null, null);
        try {
            if (!c.moveToFirst()) return null;
            ProgressRecord p = new ProgressRecord();
            p.mangaId = mangaId;
            p.chapterId = chapterId;
            p.pageIndex = c.getInt(0);
            p.pageCount = c.getInt(1);
            p.mode = c.isNull(2) ? null : c.getString(2);
            p.direction = c.isNull(3) ? null : c.getString(3);
            p.completed = c.getInt(4) != 0;
            p.updatedAt = c.getLong(5);
            return p;
        } finally {
            c.close();
        }
    }

    /** Ids of chapters of this manga that the user has read to the last page. */
    public Set<String> completedChapters(long mangaId) {
        Cursor c = getReadableDatabase().query(DatabaseContract.TABLE_PROGRESS, new String[]{"chapter_id"},
                "manga_id=? AND completed=1", new String[]{String.valueOf(mangaId)}, null, null, null);
        Set<String> out = new HashSet<>();
        try {
            while (c.moveToNext()) out.add(c.getString(0));
        } finally {
            c.close();
        }
        return out;
    }

    /**
     * Marks chapters read or unread without touching History or the last-read position. Used by the
     * details screen ("mark read up to here"). Existing page positions are kept.
     */
    public void markChapters(long mangaId, java.util.Collection<String> chapterIds, boolean completed) {
        if (chapterIds == null || chapterIds.isEmpty()) return;
        SQLiteDatabase db = getWritableDatabase();
        long now = System.currentTimeMillis();
        db.beginTransaction();
        try {
            for (String chapterId : chapterIds) {
                if (completed) {
                    ContentValues p = new ContentValues();
                    p.put("manga_id", mangaId);
                    p.put("chapter_id", chapterId);
                    p.put("page_index", 0);
                    p.put("page_count", 0);
                    p.put("completed", 1);
                    p.put("updated_at", now);
                    db.insertWithOnConflict(DatabaseContract.TABLE_PROGRESS, null, p, SQLiteDatabase.CONFLICT_IGNORE);
                }
                ContentValues u = new ContentValues();
                u.put("completed", completed ? 1 : 0);
                u.put("updated_at", now);
                db.update(DatabaseContract.TABLE_PROGRESS, u, "manga_id=? AND chapter_id=?",
                        new String[]{String.valueOf(mangaId), chapterId});
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    // ------------------------------------------------------------- bookmarks

    public long addBookmark(long mangaId, String chapterId, String chapterName, int pageIndex, String note) {
        ContentValues v = new ContentValues();
        v.put("manga_id", mangaId);
        v.put("chapter_id", chapterId);
        v.put("chapter_name", chapterName);
        v.put("page_index", pageIndex);
        v.put("note", note);
        v.put("created_at", System.currentTimeMillis());
        return getWritableDatabase().insertOrThrow(DatabaseContract.TABLE_BOOKMARKS, null, v);
    }

    public List<BookmarkRecord> listBookmarks() {
        Cursor c = getReadableDatabase().rawQuery("SELECT " + MANGA_COLS
                + ", b._id AS b_id, b.chapter_id AS b_chapter_id, b.chapter_name AS b_chapter_name, "
                + "b.page_index AS b_page_index, b.note AS b_note, b.created_at AS b_created_at "
                + "FROM bookmarks b JOIN manga m ON m._id = b.manga_id ORDER BY b.created_at DESC", null);
        List<BookmarkRecord> out = new ArrayList<>();
        try {
            while (c.moveToNext()) {
                BookmarkRecord b = new BookmarkRecord();
                b.manga = mangaFrom(c);
                b.id = c.getLong(c.getColumnIndexOrThrow("b_id"));
                b.chapterId = str(c, "b_chapter_id");
                b.chapterName = str(c, "b_chapter_name");
                b.pageIndex = c.getInt(c.getColumnIndexOrThrow("b_page_index"));
                b.note = str(c, "b_note");
                b.createdAt = c.getLong(c.getColumnIndexOrThrow("b_created_at"));
                out.add(b);
            }
        } finally {
            c.close();
        }
        return out;
    }

    public void removeBookmark(long bookmarkId) {
        getWritableDatabase().delete(DatabaseContract.TABLE_BOOKMARKS, "_id=?",
                new String[]{String.valueOf(bookmarkId)});
    }

    // --------------------------------------------------------------- sources

    /** Read-only count of persisted titles per connector; used to choose a replacement ID. */
    public Map<String,Long> sourceUsage() {
        Map<String,Long> out=new HashMap<>();
        try(Cursor c=getReadableDatabase().rawQuery("SELECT source_id, COUNT(*) FROM manga GROUP BY source_id",null)){
            while(c.moveToNext())out.put(c.getString(0),c.getLong(1));
        }return out;
    }

    /** Stores source metadata (new sources start unpinned). Keeps the user's pin flag for sources that already exist. */
    public void syncSources(List<SourceRow> rows) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            for (SourceRow r : rows) {
                ContentValues v = new ContentValues();
                v.put("name", r.name);
                v.put("base_url", r.baseUrl);
                v.put("language", r.language);
                v.put("capabilities", r.capabilities);
                v.put("connector_version", r.connectorVersion);
                int updated = db.update(DatabaseContract.TABLE_SOURCES, v, "id=?", new String[]{r.id});
                if (updated == 0) {
                    v.put("id", r.id);
                    v.put("enabled", 0);
                    db.insertOrThrow(DatabaseContract.TABLE_SOURCES, null, v);
                }
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    /**
     * Deletes rows for sources that are no longer part of the catalogue. Only ids that were removed
     * on purpose are passed in, so a temporarily missing plugin never loses the reader's settings.
     */
    public void pruneSources(java.util.Collection<String> ids) {
        if (ids == null || ids.isEmpty()) return;
        StringBuilder in = new StringBuilder();
        for (int i = 0; i < ids.size(); i++) {
            if (i > 0) in.append(',');
            in.append('?');
        }
        SQLiteDatabase db = getWritableDatabase();
        db.delete(DatabaseContract.TABLE_SOURCES, "id IN (" + in + ")", ids.toArray(new String[0]));
    }

    public Map<String, Boolean> getSourceEnabledMap() {
        Cursor c = getReadableDatabase().query(DatabaseContract.TABLE_SOURCES, new String[]{"id", "enabled"},
                null, null, null, null, null);
        Map<String, Boolean> out = new HashMap<>();
        try {
            while (c.moveToNext()) out.put(c.getString(0), c.getInt(1) != 0);
        } finally {
            c.close();
        }
        return out;
    }

    public void setSourceEnabled(String id, boolean enabled) {
        ContentValues v = new ContentValues();
        v.put("enabled", enabled ? 1 : 0);
        getWritableDatabase().update(DatabaseContract.TABLE_SOURCES, v, "id=?", new String[]{id});
    }

    // ------------------------------------------------------------- downloads

    public List<DownloadRecord> listDownloads() {
        Cursor c = getReadableDatabase().rawQuery("SELECT " + MANGA_COLS
                + ", d._id AS d_id, d.chapter_id AS d_chapter_id, d.destination AS d_destination, "
                + "d.status AS d_status, d.progress AS d_progress, d.verified AS d_verified "
                + "FROM downloads d JOIN manga m ON m._id = d.manga_id ORDER BY d._id DESC", null);
        List<DownloadRecord> out = new ArrayList<>();
        try {
            while (c.moveToNext()) {
                DownloadRecord d = new DownloadRecord();
                d.manga = mangaFrom(c);
                d.id = c.getLong(c.getColumnIndexOrThrow("d_id"));
                d.chapterId = str(c, "d_chapter_id");
                d.destination = str(c, "d_destination");
                d.status = str(c, "d_status");
                d.progress = c.getInt(c.getColumnIndexOrThrow("d_progress"));
                d.verified = c.getInt(c.getColumnIndexOrThrow("d_verified")) != 0;
                out.add(d);
            }
        } finally {
            c.close();
        }
        return out;
    }
    /** Prevent a user-deleted migrated ZIP being re-imported from the legacy table next launch. */
    public void removeLegacyDownload(String source,String manga,String chapter){
        getWritableDatabase().execSQL("DELETE FROM downloads WHERE chapter_id=? AND manga_id IN (SELECT _id FROM manga WHERE source_id=? AND source_manga_id=?)",new Object[]{chapter,source,manga});
    }
}
