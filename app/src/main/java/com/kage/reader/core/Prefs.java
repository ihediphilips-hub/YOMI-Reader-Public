package com.kage.reader.core;

import android.content.Context;
import android.content.SharedPreferences;

/** Small user settings kept on the device. */
public final class Prefs {
    public static final int MODE_VERTICAL = 0;
    public static final int MODE_HORIZONTAL = 1;
    public static final int DIR_LTR = 0;
    public static final int DIR_RTL = 1;
    public static final int FIT_SCREEN = 0;
    public static final int FIT_ORIGINAL = 1;

    public static final int THEME_SYSTEM = 0;
    public static final int THEME_LIGHT = 1;
    public static final int THEME_DARK = 2;
    public static final int ACCENT_ROSE = 0;
    public static final int ACCENT_OCEAN = 1;
    public static final int ACCENT_DYNAMIC = 2;
    public static final int ACCENT_FOREST = 3;
    public static final int ACCENT_VIOLET = 4;
    public static final int ACCENT_AMBER = 5;

    private final SharedPreferences sp;

    public Prefs(Context c) {
        sp = c.getApplicationContext().getSharedPreferences("kage_prefs", Context.MODE_PRIVATE);
        // Restore the five requested navigation names on upgrade, including older icon-only installs.
        // Run once so subsequent explicit changes to the Tab labels option remain respected.
        if (!sp.getBoolean("nav_labels_restored_0714", false)) {
            sp.edit().putBoolean("nav_labels", true)
                    .putBoolean("nav_labels_restored_0714", true).apply();
        }
        // Adopt the requested softer dark default once; the AMOLED option remains available.
        if (!sp.getBoolean("soft_dark_default_v1", false)) {
            sp.edit().putBoolean("pure_black", false).putBoolean("soft_dark_default_v1", true).apply();
        }
    }

    public int readerMode() { return sp.getInt("reader_mode", MODE_VERTICAL); }
    public void setReaderMode(int v) { sp.edit().putInt("reader_mode", v).apply(); }

    public int readerDirection() { return sp.getInt("reader_direction", DIR_LTR); }
    public void setReaderDirection(int v) { sp.edit().putInt("reader_direction", v).apply(); }

    public int readerFit() { return sp.getInt("reader_fit", FIT_SCREEN); }
    public void setReaderFit(int v) { sp.edit().putInt("reader_fit", v).apply(); }

    /** Explore filter: "", "working" or "lang:xx". */
    public String sourcePreset() { return sp.getString("source_preset", ""); }
    public void setSourcePreset(String v) { sp.edit().putString("source_preset", v).apply(); }

    /** Appearance: System / Light / Dark. */
    public int themeMode() { return sp.getInt("theme_mode", THEME_SYSTEM); }
    public void setThemeMode(int v) { sp.edit().putInt("theme_mode", v).apply(); }

    /** Accent preset: Rose, Ocean or Dynamic (Android 12+ wallpaper colours). */
    public int accent() { return sp.getInt("theme_accent", ACCENT_ROSE); }
    public void setAccent(int v) { sp.edit().putInt("theme_accent", v).apply(); }

    /** Dark theme on true black (saves power on AMOLED screens). */
    public boolean pureBlack() { return sp.getBoolean("pure_black", false); }
    public void setPureBlack(boolean v) { sp.edit().putBoolean("pure_black", v).apply(); }

    /** Text labels under the bottom navigation icons. */
    public boolean navLabels() { return sp.getBoolean("nav_labels", true); }
    public void setNavLabels(boolean v) { sp.edit().putBoolean("nav_labels", v).apply(); }

    /** Ask for a second Back press before leaving the app. */
    public boolean exitConfirm() { return sp.getBoolean("exit_confirm", false); }
    public void setExitConfirm(boolean v) { sp.edit().putBoolean("exit_confirm", v).apply(); }

    /** Red dot on the Updates tab when new chapters are waiting. */
    public boolean updatesDot() { return sp.getBoolean("updates_dot", true); }
    public void setUpdatesDot(boolean v) { sp.edit().putBoolean("updates_dot", v).apply(); }

    /** Tab shown when the app opens: 0 Library, 1 Updates, 2 History, 3 Browse. */
    public int startTab() { return Math.max(0, Math.min(3, sp.getInt("start_tab", 0))); }
    public void setStartTab(int v) { sp.edit().putInt("start_tab", v).apply(); }

    /** Long manga descriptions start collapsed to four lines. */
    public boolean collapseDescription() { return sp.getBoolean("collapse_description", true); }
    public void setCollapseDescription(boolean v) { sp.edit().putBoolean("collapse_description", v).apply(); }

    /** Interface text size: 0 Small, 1 Default, 2 Large, 3 Extra large. */
    public int textScale() { return Math.max(0, Math.min(3, sp.getInt("text_scale", 1))); }
    public void setTextScale(int v) { sp.edit().putInt("text_scale", v).apply(); }

    /** Cover corner style: 0 Square, 1 Soft, 2 Round. */
    public int coverCorners() { return Math.max(0, Math.min(2, sp.getInt("cover_corners", 1))); }
    public void setCoverCorners(int v) { sp.edit().putInt("cover_corners", v).apply(); }

    /** Covers per row in Library, Updates and History (2 to 4). */
    public int gridColumns() { return Math.max(2, Math.min(4, sp.getInt("grid_columns", 3))); }
    public void setGridColumns(int v) { sp.edit().putInt("grid_columns", v).apply(); }

    public boolean onboardingDone() { return sp.getBoolean("onboarding_done", false); }
    public void setOnboardingDone(boolean v) { sp.edit().putBoolean("onboarding_done", v).apply(); }

    /** Incognito: reading is not written to history. */
    public boolean incognito() { return sp.getBoolean("incognito", false); }
    public void setIncognito(boolean v) { sp.edit().putBoolean("incognito", v).apply(); }

    // ---------------------------------------------------------------- reader (change 10)

    /** Combined reading mode: 0 paged left to right, 1 paged right to left, 2 long strip. */
    public int readingMode() {
        if (readerMode() == MODE_VERTICAL) return 2;
        return readerDirection() == DIR_RTL ? 1 : 0;
    }

    public void setReadingMode(int v) {
        if (v == 2) {
            setReaderMode(MODE_VERTICAL);
        } else {
            setReaderMode(MODE_HORIZONTAL);
            setReaderDirection(v == 1 ? DIR_RTL : DIR_LTR);
        }
    }

    /** Reading mode remembered for one manga, or -1 when it follows the global default. */
    public int readingModeFor(String mangaKey) {
        return sp.getInt("rm_" + mangaKey, -1);
    }

    public void setReadingModeFor(String mangaKey, int v) { sp.edit().putInt("rm_" + mangaKey, v).apply(); }

    /** Switch a paged manga to the long strip when its first page is very tall. */
    public boolean autoDetectStrip() { return sp.getBoolean("r_autodetect", true); }
    public void setAutoDetectStrip(boolean v) { sp.edit().putBoolean("r_autodetect", v).apply(); }

    public boolean tapTurn() { return sp.getBoolean("r_tap_turn", true); }
    public void setTapTurn(boolean v) { sp.edit().putBoolean("r_tap_turn", v).apply(); }

    public boolean flipTaps() { return sp.getBoolean("r_flip_taps", false); }
    public void setFlipTaps(boolean v) { sp.edit().putBoolean("r_flip_taps", v).apply(); }

    public boolean volumeKeys() { return sp.getBoolean("r_volume_keys", false); }
    public void setVolumeKeys(boolean v) { sp.edit().putBoolean("r_volume_keys", v).apply(); }

    public boolean swapVolume() { return sp.getBoolean("r_swap_volume", false); }
    public void setSwapVolume(boolean v) { sp.edit().putBoolean("r_swap_volume", v).apply(); }

    /** Hide the status and navigation bars while the reader controls are hidden. */
    public boolean readerFullscreen() { return sp.getBoolean("r_fullscreen", true); }
    public void setReaderFullscreen(boolean v) { sp.edit().putBoolean("r_fullscreen", v).apply(); }

    public boolean keepScreenOn() { return sp.getBoolean("r_keep_on", true); }
    public void setKeepScreenOn(boolean v) { sp.edit().putBoolean("r_keep_on", v).apply(); }

    /** Reader orientation: 0 follow system, 1 portrait, 2 landscape. */
    public int readerOrientation() { return Math.max(0, Math.min(2, sp.getInt("r_orientation", 0))); }
    public void setReaderOrientation(int v) { sp.edit().putInt("r_orientation", v).apply(); }

    /** 0 black, 1 dark grey, 2 white, 3 follow the app's Light / Dark / System theme.
     * Older installs adopt Follow app theme once, without deleting their saved background value.
     * An explicit choice in Reader settings continues to work as a manual override.
     */
    public int readerBackground() {
        if (!sp.getBoolean("r_background_theme_choice", false)) return 3;
        return Math.max(0, Math.min(3, sp.getInt("r_background", 3)));
    }
    public void setReaderBackground(int v) {
        sp.edit().putInt("r_background", Math.max(0, Math.min(3, v)))
                .putBoolean("r_background_theme_choice", true).apply();
    }

    public boolean pageBadge() { return sp.getBoolean("r_badge", true); }
    public void setPageBadge(boolean v) { sp.edit().putBoolean("r_badge", v).apply(); }

    public boolean chapterMessage() { return sp.getBoolean("r_chapter_msg", true); }
    public void setChapterMessage(boolean v) { sp.edit().putBoolean("r_chapter_msg", v).apply(); }

    /** Preload amount: 0 off, 1 one page, 2 three pages, 3 five pages. */
    public int preloadLevel() { return Math.max(0, Math.min(3, sp.getInt("r_preload", 1))); }
    public void setPreloadLevel(int v) { sp.edit().putInt("r_preload", v).apply(); }

    public int preloadPages() {
        int[] pages = {0, 1, 3, 5};
        return pages[preloadLevel()];
    }

    /** Auto scroll speed: 0 slow, 1 normal, 2 fast. */
    public int autoScrollSpeed() { return Math.max(0, Math.min(2, sp.getInt("r_autoscroll", 1))); }
    public void setAutoScrollSpeed(int v) { sp.edit().putInt("r_autoscroll", v).apply(); }
    /** SAF tree selected by the user; empty uses app-specific external Android/data storage. */
    public String downloadTree() { return sp.getString("download_tree", ""); }
    public void setDownloadTree(String value) { sp.edit().putString("download_tree", value == null ? "" : value).apply(); }
    public boolean downloadImmediately() { return sp.getBoolean("download_immediately", true); }
    public void setDownloadImmediately(boolean value) { sp.edit().putBoolean("download_immediately", value).apply(); }

    public int simultaneousManga(){return Math.max(1,Math.min(4,sp.getInt("download_parallel_manga",2)));}
    public void setSimultaneousManga(int value){sp.edit().putInt("download_parallel_manga",Math.max(1,Math.min(4,value))).apply();}
    public boolean downloadWifiOnly(){return sp.getBoolean("download_wifi_only",true);}
    public void setDownloadWifiOnly(boolean value){sp.edit().putBoolean("download_wifi_only",value).apply();}
    public boolean downloadMobile(){return sp.getBoolean("download_mobile",false);}
    public void setDownloadMobile(boolean value){sp.edit().putBoolean("download_mobile",value).apply();}
    public boolean downloadAutoResume(){return sp.getBoolean("download_auto_resume",true);}
    public void setDownloadAutoResume(boolean value){sp.edit().putBoolean("download_auto_resume",value).apply();}
}
