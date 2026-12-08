package com.kage.reader.core;

import android.content.Context;
import com.kage.reader.KageApp;
import android.content.SharedPreferences;

import java.util.HashSet;
import java.util.Set;

/** Browse-only settings, kept in their own preferences file so no other setting is touched. */
public final class BrowsePrefs {
    public static final int MIN_CONCURRENT = 1;
    public static final int MAX_CONCURRENT = 16;
    public boolean sourceAutoUpdate(){return sp.getBoolean("source_auto_update",false)&&autoReplaceBuiltins();}
    public boolean autoReplaceBuiltins(){return sp.getBoolean("source_auto_replace_builtin",false);}
    public void consentToBuiltinUpdates(){sp.edit().putBoolean("source_auto_replace_builtin",true).apply();}
    public void setSourceAutoUpdate(boolean value){sp.edit().putBoolean("source_auto_update",value).apply();SourceAutoUpdater.configure(KageApp.get(),value);}
    /** Language code used for sources that do not declare a language. */
    public static final String VARIOUS = "";

    private final SharedPreferences sp;

    public BrowsePrefs(Context c) {
        sp = c.getApplicationContext().getSharedPreferences("yomi_browse_prefs", Context.MODE_PRIVATE);
    }

    /**
     * Whether sources that ship inside the app are listed in Browse and used by global search.
     * Off by default: Browse then lists only sources installed as plugins. Nothing is deleted.
     */
    public boolean showBuiltInSources() { return sp.getBoolean("show_builtin", false); }

    public void setShowBuiltInSources(boolean v) { sp.edit().putBoolean("show_builtin", v).apply(); }

    /** The repository bundled with the app (Yomi default sources). */
    public boolean bundledRepositoryEnabled() { return sp.getBoolean("bundled_repo", true); }

    public void setBundledRepositoryEnabled(boolean v) { sp.edit().putBoolean("bundled_repo", v).apply(); }

    /** How many sources global search queries at the same time (1-16, default 8). */
    public int concurrentSearches() {
        return Math.max(MIN_CONCURRENT, Math.min(MAX_CONCURRENT, sp.getInt("concurrent_searches", 8)));
    }

    public void setConcurrentSearches(int v) {
        sp.edit().putInt("concurrent_searches", Math.max(MIN_CONCURRENT, Math.min(MAX_CONCURRENT, v))).apply();
    }

    /**
     * Language codes whose sources and plugins are listed in Browse. Until the user changes it,
     * English and sources without a declared language are shown.
     */
    public Set<String> languages() {
        Set<String> saved = sp.getStringSet("languages", null);
        Set<String> out = new HashSet<>();
        if (saved == null) {
            out.add("en");
            out.add(VARIOUS);
            return out;
        }
        for (String s : saved) out.add(s.equals("*") ? VARIOUS : s);
        return out;
    }

    public boolean languageEnabled(String code) {
        return languages().contains(code == null ? VARIOUS : code.toLowerCase(java.util.Locale.ROOT));
    }

    public void setLanguageEnabled(String code, boolean enabled) {
        Set<String> now = languages();
        if (enabled) now.add(code); else now.remove(code);
        Set<String> store = new HashSet<>();
        // "*" stands for the empty code because a string set cannot be trusted to keep empty entries.
        for (String s : now) store.add(s.isEmpty() ? "*" : s);
        sp.edit().putStringSet("languages", store).apply();
    }
}
