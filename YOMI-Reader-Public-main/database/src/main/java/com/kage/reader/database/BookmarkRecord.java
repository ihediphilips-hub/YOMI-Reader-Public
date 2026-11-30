package com.kage.reader.database;

public final class BookmarkRecord {
    public long id;
    public MangaRecord manga;
    public String chapterId;
    public String chapterName;
    public int pageIndex;
    public String note;
    public long createdAt;
}
