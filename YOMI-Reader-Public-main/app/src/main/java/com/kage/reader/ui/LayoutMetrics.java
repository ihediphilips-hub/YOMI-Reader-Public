package com.kage.reader.ui;

/** Pure layout policy, independently testable without Android. */
public final class LayoutMetrics {
    private LayoutMetrics() {}
    public static int mangaColumns(int availableWidthDp) {
        return Math.max(2, Math.min(6, (availableWidthDp - 32 + 10) / 110));
    }
    public static int sourceColumns(int availableWidthDp) {
        return Math.max(2, Math.min(6, (availableWidthDp - 32 + 10) / 100));
    }
    public static int cellWidth(int availablePixels, int horizontalPaddingPixels, int spacingPixels, int columns) {
        return Math.max(1, (availablePixels - horizontalPaddingPixels - spacingPixels * (columns - 1)) / columns);
    }
}
