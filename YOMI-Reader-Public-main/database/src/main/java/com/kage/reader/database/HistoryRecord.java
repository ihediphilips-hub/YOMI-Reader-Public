package com.kage.reader.database;

/** Latest reading activity for one manga. */
public final class HistoryRecord {
    public MangaRecord manga;
    public String chapterId;
    public String chapterName;
    public long lastReadAt;
    public int pageIndex;
    public boolean completed;
}
