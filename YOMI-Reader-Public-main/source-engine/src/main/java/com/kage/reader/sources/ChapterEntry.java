package com.kage.reader.sources;

/** One chapter. Lists keep the order the source returned them in. */
public final class ChapterEntry {
    /** Source-specific chapter identifier (opaque to the app). */
    public final String id;
    public final String name;
    /** Chapter number if the source provides one, otherwise NaN. */
    public final double number;
    /** Upload time in epoch milliseconds, or 0 if unknown. */
    public final long uploadedAt;

    public ChapterEntry(String id, String name, double number, long uploadedAt) {
        this.id = id;
        this.name = name == null ? "" : name;
        this.number = number;
        this.uploadedAt = uploadedAt;
    }
}
