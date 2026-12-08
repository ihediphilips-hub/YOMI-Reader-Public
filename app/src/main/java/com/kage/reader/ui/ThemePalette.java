package com.kage.reader.ui;

/** Neutral dark surfaces, kept separate from the user's accent selections. */
public final class ThemePalette {
    private ThemePalette() {}
    public static final int DARK_BACKGROUND = 0xFF202126;
    public static final int DARK_PANEL = 0xFF292A30;
    public static final int DARK_PANEL_HIGH = 0xFF33343B;
    public static final int DARK_DIVIDER = 0xFF45464E;
    public static final int DARK_SECONDARY_TEXT = 0xFFBEC0CA;
    public static int background(boolean dark, boolean pureBlack) {
        return dark ? (pureBlack ? 0xFF000000 : DARK_BACKGROUND) : 0xFFFFFFFF;
    }
    public static int settingsSurface(boolean dark, boolean pureBlack) {
        return dark ? (pureBlack ? 0xFF080808 : DARK_PANEL) : 0xFFF8F9F8;
    }
}
