import com.kage.reader.ui.LayoutMetrics;

/** Dependency-free layout assertions; no device rendering claim. */
public final class LayoutMetricsTest {
    private static int assertions;
    private static void check(boolean ok, String message) {
        assertions++;
        if (!ok) throw new AssertionError(message);
    }
    public static void main(String[] args) {
        check(LayoutMetrics.mangaColumns(320) == 2, "320dp manga grid");
        check(LayoutMetrics.mangaColumns(360) == 3, "360dp manga grid");
        check(LayoutMetrics.mangaColumns(600) == 5, "600dp manga grid");
        check(LayoutMetrics.mangaColumns(840) == 6, "840dp cap");
        check(LayoutMetrics.sourceColumns(320) == 2, "320dp sources");
        check(LayoutMetrics.sourceColumns(360) == 3, "360dp sources");
        check(LayoutMetrics.searchInsetDp(320) == 16, "compact phone search inset");
        check(LayoutMetrics.searchInsetDp(360) == 16, "standard phone search inset");
        check(LayoutMetrics.searchInsetDp(480) == 16, "search inset cap");
        check(LayoutMetrics.SEARCH_HEIGHT_DP == 56, "reference search height");
        check((360 - 2 * LayoutMetrics.searchInsetDp(360)) * 2 == 656, "reference search width in 720px screenshot");
        check(LayoutMetrics.SEARCH_HEIGHT_DP * 2 == 112, "reference search height in 720px screenshot");
        int lastM = 2, lastS = 2;
        for (int width = 240; width <= 1600; width++) {
            int inset = LayoutMetrics.searchInsetDp(width);
            check(inset == 16, "bounded modest search inset");
            check(width - 2 * inset >= width * 0.85, "search bar retains at least 80 percent width");
            int m = LayoutMetrics.mangaColumns(width), s = LayoutMetrics.sourceColumns(width);
            check(m >= 2 && m <= 6 && m >= lastM, "manga bounds/monotonic");
            check(s >= 2 && s <= 6 && s >= lastS, "source bounds/monotonic");
            int cell = LayoutMetrics.cellWidth(width, 32, 10, m);
            check(cell > 0 && cell * m + 32 + 10 * (m - 1) <= width, "manga fit");
            int logoCell = LayoutMetrics.cellWidth(width, 32, 10, s);
            check(logoCell >= 72 && logoCell * s + 32 + 10 * (s - 1) <= width, "72dp source logo fits");
            lastM = m; lastS = s;
        }
        System.out.println("LayoutMetricsTest: " + assertions + " assertions, 0 failures (geometry only)");
    }
}
