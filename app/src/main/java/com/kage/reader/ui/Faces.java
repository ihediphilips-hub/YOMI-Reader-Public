package com.kage.reader.ui;

import com.kage.reader.core.SearchStore;

/**
 * Empty-state faces for the three tabs. Each tab has five, made only of symbols. Every time a tab's
 * empty screen is built it shows a different face from the one it showed the previous time.
 */
public final class Faces {
    private Faces() {}

    private static final String[] UPDATES = {
            "(\u02D8_\u203F\u02D8)",
            "(\u02D8_\u02D8)",
            "(\u25D4_\u25D4)",
            "(\u00AF\uFE35\u00AF)",
            "(=_=)"
    };

    private static final String[] LIBRARY = {
            "(\u2022\u0300\u1D17\u2022\u0301)",
            "(;_;)",
            "(\u256F\uFE35\u2570)",
            "(\u2022\uFE35\u2022)",
            "(\u2267\uFE35\u2266)"
    };

    private static final String[] HISTORY = {
            "(\u00B4\u2022_\u2022`)",
            "(\u00B0_\u00B0)",
            "(\u25CF_\u25CF)",
            "(\u25C9_\u25C9)",
            "(\u2022_\u2022)"
    };

    public static String updates() { return pick("updates", UPDATES); }

    public static String library() { return pick("library", LIBRARY); }

    public static String history() { return pick("history", HISTORY); }

    private static String pick(String tab, String[] faces) {
        return faces[SearchStore.nextFace(tab, faces.length)];
    }
}
