package com.kage.reader.sources;

/** A manga as listed in a catalogue or search result. */
public final class MangaEntry {
    public final String sourceId;
    /** Source-specific manga identifier (opaque to the app). */
    public final String id;
    public final String title;
    public final String coverUrl;

    public MangaEntry(String sourceId, String id, String title, String coverUrl) {
        this.sourceId = sourceId;
        this.id = id;
        this.title = title == null ? "" : title;
        this.coverUrl = coverUrl;
    }
}
