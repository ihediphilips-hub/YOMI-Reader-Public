package com.kage.reader.database;

/** Offline download state. The table exists; no downloader is implemented yet. */
public final class DownloadRecord {
    public long id;
    public MangaRecord manga;
    public String chapterId;
    public String destination;
    public String status;
    public int progress;
    public boolean verified;
}
