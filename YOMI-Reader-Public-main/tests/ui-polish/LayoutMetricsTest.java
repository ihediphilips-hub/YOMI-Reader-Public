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
        int lastM = 2, lastS = 2;
        for (int width = 240; width <= 1600; width++) {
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
