package com.kage.reader.database;

/** Reading position inside one chapter. */
public final class ProgressRecord {
    public long mangaId;
    public String chapterId;
    public int pageIndex;
    public int pageCount;
    public String mode;
    public String direction;
    public boolean completed;
    public long updatedAt;
}
