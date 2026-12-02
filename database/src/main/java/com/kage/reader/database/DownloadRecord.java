package com.kage.reader.database;

/** Legacy database download state. The current manager imports these records without changing the schema. */
public final class DownloadRecord {
    public long id;
    public MangaRecord manga;
    public String chapterId;
    public String destination;
    public String status;
    public int progress;
    public boolean verified;
}
