package com.kage.reader.core;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Small per-manga extras that live only on this device: the user's own lists, personal star rating,
 * private note, custom display title and the read-later flag. They are kept in their own
 * SharedPreferences file so the database schema is not touched.
 */
public final class MangaExtras {
    private static final String FILE = "yomi_manga_extras";
    private static final String[] DEFAULT_LISTS = {"Reading", "Plan to read", "Finished", "On hold", "Dropped"};

    private final SharedPreferences sp;

    public MangaExtras(Context context) {
        sp = context.getApplicationContext().getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    public static String key(String sourceId, String mangaId) {
        return sourceId + "|" + mangaId;
    }

    // ----------------------------------------------------------------- rating

    /** 0 means unrated, otherwise 1..5. */
    public int rating(String key) {
        return Math.max(0, Math.min(5, sp.getInt("r:" + key, 0)));
    }

    public void setRating(String key, int stars) {
        SharedPreferences.Editor e = sp.edit();
        if (stars <= 0) e.remove("r:" + key); else e.putInt("r:" + key, Math.min(5, stars));
        e.apply();
    }

    // ------------------------------------------------------------------- note

    public String note(String key) {
        return sp.getString("n:" + key, "");
    }

    public void setNote(String key, String note) {
        SharedPreferences.Editor e = sp.edit();
        if (note == null || note.trim().isEmpty()) e.remove("n:" + key); else e.putString("n:" + key, note.trim());
        e.apply();
    }

    // ----------------------------------------------------------- custom title

    /** The user's own title for this manga, or an empty string when none is set. */
    public String customTitle(String key) {
        return sp.getString("t:" + key, "");
    }

    public void setCustomTitle(String key, String title) {
        SharedPreferences.Editor e = sp.edit();
        if (title == null || title.trim().isEmpty()) e.remove("t:" + key); else e.putString("t:" + key, title.trim());
        e.apply();
    }

    // ------------------------------------------------------------- read later

    public boolean readLater(String key) {
        return sp.getBoolean("l:" + key, false);
    }

    public void setReadLater(String key, boolean later) {
        SharedPreferences.Editor e = sp.edit();
        if (later) e.putBoolean("l:" + key, true); else e.remove("l:" + key);
        e.apply();
    }

    // ------------------------------------------------------------------ lists

    /** All list names in display order (the defaults first, then the user's own). */
    public List<String> allLists() {
        List<String> out = new ArrayList<>();
        for (String d : DEFAULT_LISTS) out.add(d);
        String custom = sp.getString("lists", "");
        if (!custom.isEmpty()) {
            for (String name : custom.split("\n")) {
                if (!name.isEmpty() && !out.contains(name)) out.add(name);
            }
        }
        return out;
    }

    /** Adds a user list. Returns false if the name is empty or already exists. */
    public boolean addList(String name) {
        if (name == null) return false;
        String clean = name.replace('\n', ' ').trim();
        if (clean.isEmpty() || allLists().contains(clean)) return false;
        String custom = sp.getString("lists", "");
        sp.edit().putString("lists", custom.isEmpty() ? clean : custom + "\n" + clean).apply();
        return true;
    }

    public Set<String> listsOf(String key) {
        String raw = sp.getString("m:" + key, "");
        Set<String> out = new LinkedHashSet<>();
        if (!raw.isEmpty()) {
            for (String name : raw.split("\n")) if (!name.isEmpty()) out.add(name);
        }
        return out;
    }

    public void setLists(String key, Set<String> names) {
        SharedPreferences.Editor e = sp.edit();
        if (names == null || names.isEmpty()) {
            e.remove("m:" + key);
        } else {
            StringBuilder sb = new StringBuilder();
            for (String n : names) {
                if (sb.length() > 0) sb.append('\n');
                sb.append(n);
            }
            e.putString("m:" + key, sb.toString());
        }
        e.apply();
    }
}
