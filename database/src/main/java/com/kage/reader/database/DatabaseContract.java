package com.kage.reader.database;

public final class DatabaseContract {
    private DatabaseContract() {}

    public static final String DATABASE_NAME = "kage.db";
    /** Bump together with a migration step in KageDatabase.onUpgrade. */
    public static final int DATABASE_VERSION = 1;

    public static final String TABLE_MANGA = "manga";
    public static final String TABLE_FAVOURITES = "favourites";
    public static final String TABLE_HISTORY = "history";
    public static final String TABLE_PROGRESS = "progress";
    public static final String TABLE_BOOKMARKS = "bookmarks";
    public static final String TABLE_SOURCES = "sources";
    public static final String TABLE_DOWNLOADS = "downloads";
}
