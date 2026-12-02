package com.kage.reader.ui;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;

/** Neutral, background-matched settings surfaces; colour is reserved for actions and selections. */
public final class SettingsStyle {
    private SettingsStyle() {}
    public static int surface() {
        return Ui.isDark() ? (com.kage.reader.KageApp.get().prefs().pureBlack() ? 0xFF080808 : 0xFF151517) : 0xFFF8F9F8;
    }
    public static GradientDrawable card(Context c) {
        GradientDrawable d = Ui.round(c, surface(), 20);
        d.setStroke(Math.max(1, Ui.dp(c, 1)), Ui.isDark() ? 0xFF303034 : 0xFFE0E5E1);
        return d;
    }
}
