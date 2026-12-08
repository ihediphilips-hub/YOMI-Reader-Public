package com.kage.reader.core;

import android.content.Context;
import android.content.SharedPreferences;

import com.kage.reader.KageApp;

import org.json.JSONArray;
import org.json.JSONException;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Small on-device lists for the search screens: saved searches (kept separately for Library, History,
 * Updates and Browse), the sources the user recently opened, and the last empty-state face shown on
 * each tab. Everything is stored as JSON text in one SharedPreferences file.
 */
public final class SearchStore {
    private static final String FILE = "yomi_search";
    private static final int MAX_QUERIES = 15;
    private static final int MAX_SOURCES = 20;

    private SearchStore() {}

    private static SharedPreferences sp() {
        return KageApp.get().getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    private static List<String> readList(String key) {
        List<String> out = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(sp().getString(key, "[]"));
            for (int i = 0; i < a.length(); i++) {
                String s = a.optString(i, "");
                if (!s.isEmpty()) out.add(s);
            }
        } catch (JSONException ignored) {
            // an unreadable list is treated as empty
        }
        return out;
    }

    private static void writeList(String key, List<String> list) {
        JSONArray a = new JSONArray();
        for (String s : list) a.put(s);
        sp().edit().putString(key, a.toString()).apply();
    }

    // ------------------------------------------------------------ saved searches

    /** Saved searches of one screen ("library", "history", "updates" or "browse"), newest first. */
    public static synchronized List<String> queries(String mode) {
        return readList("q_" + mode);
    }

    public static synchronized void addQuery(String mode, String query) {
        String q = query == null ? "" : query.trim();
        if (q.isEmpty()) return;
        List<String> list = readList("q_" + mode);
        for (int i = list.size() - 1; i >= 0; i--) {
            if (list.get(i).equalsIgnoreCase(q)) list.remove(i);
        }
        list.add(0, q);
        while (list.size() > MAX_QUERIES) list.remove(list.size() - 1);
        writeList("q_" + mode, list);
    }

    public static synchronized void removeQueries(String mode, Set<String> remove) {
        List<String> list = readList("q_" + mode);
        List<String> keep = new ArrayList<>();
        for (String s : list) {
            if (!remove.contains(s)) keep.add(s);
        }
        writeList("q_" + mode, keep);
    }

    public static synchronized void clearQueries(String mode) {
        writeList("q_" + mode, new ArrayList<String>());
    }

    // ------------------------------------------------------------ recent sources

    /** Ids of the sources the user opened, most recent first. */
    public static synchronized List<String> recentSources() {
        return readList("recent_sources");
    }

    public static synchronized void touchSource(String sourceId) {
        if (sourceId == null || sourceId.isEmpty()) return;
        List<String> list = readList("recent_sources");
        list.remove(sourceId);
        list.add(0, sourceId);
        while (list.size() > MAX_SOURCES) list.remove(list.size() - 1);
        writeList("recent_sources", list);
    }

    public static synchronized void removeSources(Set<String> remove) {
        List<String> keep = new ArrayList<>();
        for (String s : readList("recent_sources")) {
            if (!remove.contains(s)) keep.add(s);
        }
        writeList("recent_sources", keep);
    }

    public static synchronized void clearSources() {
        writeList("recent_sources", new ArrayList<String>());
    }

    // ------------------------------------------------------------ empty-state faces

    /**
     * Picks a face index for a tab: random, but never the one that tab showed last time. The choice is
     * saved so the rule also holds across app restarts.
     */
    public static synchronized int nextFace(String tab, int count) {
        if (count <= 1) return 0;
        int last = sp().getInt("face_" + tab, -1);
        int pick = (int) (Math.random() * count);
        if (pick == last) pick = (pick + 1 + (int) (Math.random() * (count - 1))) % count;
        sp().edit().putInt("face_" + tab, pick).apply();
        return pick;
    }

    /** Lower-case key helper so the same search is not stored twice with different capitals. */
    public static String norm(String s) {
        return s == null ? "" : s.trim().toLowerCase(Locale.ROOT);
    }

    /** Convenience for callers that want a set copy of a list. */
    public static Set<String> setOf(List<String> list) {
        return new LinkedHashSet<>(list);
    }
}
