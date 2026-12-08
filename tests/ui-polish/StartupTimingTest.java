import com.kage.reader.ui.StartupTiming;
public final class StartupTimingTest {
    private static void check(long expected, long actual) {
        if (expected != actual) throw new AssertionError(expected + " != " + actual);
    }
    public static void main(String[] args) {
        check(32, StartupTiming.remaining(0, 99999, true));
        check(32, StartupTiming.remaining(100, 99999, false));
        check(7500, StartupTiming.remaining(100, 100, true));
        check(6500, StartupTiming.remaining(100, 1100, true));
        check(1, StartupTiming.remaining(100, 7599, true));
        check(0, StartupTiming.remaining(100, 7600, true));
        check(0, StartupTiming.remaining(100, 99999, true));
        check(7500, StartupTiming.remaining(100, 99, true));
        check(500, StartupTiming.FADE_MS);
        check(8000, StartupTiming.MIN_MS + StartupTiming.FADE_MS);
        System.out.println("StartupTimingTest: 10 checks passed");
    }
}
