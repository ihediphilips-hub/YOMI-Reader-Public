package com.kage.reader.core;

import com.kage.reader.sources.ChapterEntry;

import java.util.List;

/** Hands the chapter list from the details page to the reader without re-fetching it. */
public final class ReaderSession {
    private static String sourceId;
    private static String mangaId;
    private static List<ChapterEntry> chapters;

    private ReaderSession() {}

    public static synchronized void set(String source, String manga, List<ChapterEntry> list) {
        sourceId = source;
        mangaId = manga;
        chapters = list == null ? null : new java.util.ArrayList<>(list);
    }

    /** Returns the stored list if it belongs to this manga, otherwise null. */
    public static synchronized List<ChapterEntry> get(String source, String manga) {
        if (chapters != null && source != null && source.equals(sourceId)
                && manga != null && manga.equals(mangaId)) {
            return new java.util.ArrayList<>(chapters);
        }
        return null;
    }
}
