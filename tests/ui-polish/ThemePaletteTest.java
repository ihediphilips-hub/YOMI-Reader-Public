import com.kage.reader.ui.ThemePalette;

/** Pure palette assertions; not an Android screenshot or lifecycle test. */
public final class ThemePaletteTest {
    private static int checks;
    private static void check(boolean ok, String label) { checks++; if (!ok) throw new AssertionError(label); }
    private static double brightness(int color) {
        return 0.2126 * ((color >> 16) & 255) + 0.7152 * ((color >> 8) & 255) + 0.0722 * (color & 255);
    }
    public static void main(String[] args) {
        check(ThemePalette.background(false, false) == 0xFFFFFFFF, "light mode unchanged");
        check(ThemePalette.background(false, true) == 0xFFFFFFFF, "AMOLED flag cannot darken light mode");
        check(ThemePalette.background(true, false) == 0xFF202126, "soft gray is normal dark mode");
        check(ThemePalette.background(true, true) == 0xFF000000, "optional AMOLED retained");
        check(brightness(ThemePalette.DARK_BACKGROUND) > brightness(0xFF121318), "slightly lighter than reference screenshot background");
        check(brightness(ThemePalette.DARK_PANEL) > brightness(ThemePalette.DARK_BACKGROUND), "panels visible above background");
        check(brightness(ThemePalette.DARK_PANEL_HIGH) > brightness(ThemePalette.DARK_PANEL), "elevated surfaces visible");
        check(ThemePalette.settingsSurface(true, false) == ThemePalette.DARK_PANEL, "settings follow soft dark surfaces");
        check(ThemePalette.settingsSurface(true, true) == 0xFF080808, "optional black settings retained");
        System.out.println("ThemePaletteTest: " + checks + " checks, 0 failures (palette only)");
    }
}
