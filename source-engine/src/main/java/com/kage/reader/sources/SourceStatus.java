package com.kage.reader.sources;

/** Honest implementation state of a source shown in the app. */
public enum SourceStatus {
    /** A connector passed the explicit verification and core-capability gate. */
    WORKING,
    /** A connector exists, but it has not passed the app's full availability gate. */
    UNVERIFIED,
    /** Listed in sources.json but no connector has been implemented yet. */
    PLANNED,
    /** Explicitly marked as not possible to support (see SourceInfo.note). */
    UNSUPPORTED
}
