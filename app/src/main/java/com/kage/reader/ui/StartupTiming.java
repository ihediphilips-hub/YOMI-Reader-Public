package com.kage.reader.ui;

/** Monotonic first-frame timing, independent of Android so startup gating is regression-tested. */
public final class StartupTiming {
    public static final long MIN_MS = 7500L;
    public static final long FADE_MS = 500L;
    private StartupTiming() { }
    public static long remaining(long firstFrameAt, long now, boolean shellDrawn) {
        if (firstFrameAt == 0L || !shellDrawn) return 32L;
        return Math.max(0L, MIN_MS - Math.max(0L, now - firstFrameAt));
    }
}
