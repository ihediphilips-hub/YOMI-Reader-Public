package com.kage.reader.core;

import com.kage.reader.KageApp;
import com.kage.reader.database.SourceRow;
import com.kage.reader.sources.CancellationToken;
import com.kage.reader.sources.Capability;
import com.kage.reader.sources.ConnectorFactory;
import com.kage.reader.sources.HttpClient;
import com.kage.reader.sources.MangaSource;
import com.kage.reader.sources.SourceInfo;
import com.kage.reader.sources.SourceRegistry;
import com.kage.reader.sources.repo.PluginEntry;
import com.kage.reader.sources.repo.RepositoryException;
import com.kage.reader.sources.repo.RepositoryIndex;
import com.kage.reader.sources.repo.RepositoryStore;
import com.kage.reader.sources.repo.RepositoryUrl;
import com.kage.reader.sources.repo.Versions;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Owns repositories and repository-installed sources. Installing a plugin saves its definition and
 * registers a connector built on one of Yomi's own engines; nothing is downloaded as code.
 */
public final class PluginManager {
    /** Result of loading one repository. */
    public static final class RepoState {
        public final String url;
        public String name = "";
        public RepositoryIndex index;      // null when nothing could be read at all
        public String error;               // reason the latest refresh failed, if it did
        public boolean fromCache;          // listing comes from the saved copy, not the network
        public RepoState(String url) { this.url = url; }
    }

    private final RepositoryStore store;
    private final HttpClient http;
    private final SourceRegistry registry;
    private final Set<String> pluginIds = Collections.synchronizedSet(new HashSet<String>());
    private final Map<String, PluginEntry> installed = Collections.synchronizedMap(new LinkedHashMap<String, PluginEntry>());
    private final Map<String, RepoState> states = Collections.synchronizedMap(new LinkedHashMap<String, RepoState>());
    /** Built-in connectors that an installed plugin replaced; put back when the plugin is uninstalled. */
    private final Map<String, MangaSource> replaced = Collections.synchronizedMap(new HashMap<String, MangaSource>());

    /** Address used for the repository that ships inside the app (never fetched from the network). */
    public static final String BUNDLED_URL = "yomi://default-repository";

    public PluginManager(File dir, HttpClient http, SourceRegistry registry, String bundledJson) {
        this.store = new RepositoryStore(dir);
        this.http = http;
        this.registry = registry;
        RepoState b = new RepoState(BUNDLED_URL);
        b.name = "Yomi default sources";
        try {
            if (bundledJson != null) b.index = RepositoryIndex.parse(bundledJson, BUNDLED_URL);
            else b.error = "The bundled source list is missing.";
        } catch (RepositoryException e) {
            b.error = "The bundled source list is damaged: " + e.getMessage();
        }
        states.put(BUNDLED_URL, b);
    }

    public static boolean isBundled(String url) { return BUNDLED_URL.equalsIgnoreCase(url); }

    /** True when a source should appear in Browse lists and global search. */
    public boolean visible(String sourceId) {
        BrowsePrefs prefs = KageApp.get().browsePrefs();
        return pluginIds.contains(sourceId) || prefs.showBuiltInSources() || prefs.isBuiltInInstalled(sourceId);
    }

    /**
     * True when a plugin is already in the user's Sources, so the Plugins tab must not list it again:
     * a repository plugin they installed, or a built-in source they installed (or all built-ins are shown).
     */
    public boolean inSources(String id) {
        if (installed.containsKey(id)) return true;
        BrowsePrefs prefs = KageApp.get().browsePrefs();
        return isBuiltIn(id) && (prefs.showBuiltInSources() || prefs.isBuiltInInstalled(id));
    }

    /** True for a built-in source the user installed from the Plugins tab (it can be removed again). */
    public boolean isInstalledBuiltIn(String id) {
        return isBuiltIn(id) && KageApp.get().browsePrefs().isBuiltInInstalled(id);
    }

    /** Takes an installed built-in source out of Sources; it shows up in the Plugins tab again. */
    public void uninstallBuiltIn(String id) {
        KageApp.get().browsePrefs().setBuiltInInstalled(id, false);
        KageApp.get().setEnabled(id, false);
    }

    public static PluginManager get() {
        return KageApp.get().plugins();
    }

    // ------------------------------------------------------------- start-up

    /** Registers every saved plugin. Returns the number registered; failures are noted in the registry. */
    public int loadInstalled() {
        int n = 0;
        for (PluginEntry e : store.installed()) {
            try {
                register(e);
                installed.put(e.id, e);
                n++;
            } catch (Exception ex) {
                registry.addProblem("Plugin " + e.id + " not loaded: " + ex.getMessage());
            }
        }
        return n;
    }

    private void register(PluginEntry e) throws Exception {
        MangaSource existing = registry.getConnector(e.id);
        if (existing != null && !pluginIds.contains(e.id)) {
            // Only a built-in source of the same generic kind may be replaced; its library entries,
            // history and pins keep working because the id stays the same.
            if (!overridable(existing)) throw new IllegalStateException(e.name + " is already built into Yomi.");
            replaced.put(e.id, existing);
            registry.unregister(e.id);
        }
        SourceInfo info = e.toInfo();
        MangaSource source = null;
        try {
            source = ConnectorFactory.create(info, http, e.toProfile());
        } catch (IllegalArgumentException ex) {
            // handled below
        }
        if (source == null) {
            MangaSource old = replaced.remove(e.id);
            if (old != null) registry.registerConnector(old);
            throw new IllegalStateException("Yomi cannot run " + e.name + ".");
        }
        registry.registerConnector(source);
        pluginIds.add(e.id);
    }

    // ---------------------------------------------------------------- state

    public boolean isPlugin(String sourceId) { return pluginIds.contains(sourceId); }

    /** True for a source that ships inside Yomi (cannot be uninstalled). */
    public boolean isBuiltIn(String sourceId) {
        MangaSource s = registry.getConnector(sourceId);
        return s != null && !pluginIds.contains(sourceId) && !overridable(s);
    }

    /** Built-in sources made from a generic engine can be replaced by a repository plugin with the same id. */
    private static boolean overridable(MangaSource s) {
        String engine = s.getInfo().engine;
        return RepositoryIndex.ENGINES.contains(engine == null ? "" : engine.toLowerCase());
    }

    public PluginEntry installedEntry(String id) { return installed.get(id); }

    public List<PluginEntry> installedEntries() {
        synchronized (installed) { return new ArrayList<>(installed.values()); }
    }

    /** The bundled repository first, then the repositories the user added. */
    public List<RepositoryStore.Repo> repositories() {
        List<RepositoryStore.Repo> all = new ArrayList<>();
        RepositoryStore.Repo b = new RepositoryStore.Repo();
        b.url = BUNDLED_URL;
        b.name = "Yomi default sources";
        b.enabled = KageApp.get().browsePrefs().bundledRepositoryEnabled();
        all.add(b);
        all.addAll(store.repos());
        return all;
    }

    public RepoState state(String url) { return states.get(url.toLowerCase()); }

    /** Entries offered by enabled repositories that are not installed (highest version wins per id). */
    public List<PluginEntry> available() {
        Map<String, PluginEntry> best = new LinkedHashMap<>();
        for (RepositoryStore.Repo r : repositories()) {
            if (!r.enabled) continue;
            RepoState s = states.get(r.url.toLowerCase());
            if (s == null || s.index == null) continue;
            for (PluginEntry e : s.index.entries) {
                PluginEntry cur = best.get(e.id);
                if (cur == null || Versions.compare(e.version, cur.version) > 0) best.put(e.id, e);
            }
        }
        return new ArrayList<>(best.values());
    }

    /** The newest offered version of an installed plugin, or null when it is up to date. */
    public PluginEntry updateFor(String id) {
        PluginEntry have = installed.get(id);
        if (have == null) return null;
        for (PluginEntry e : available()) {
            if (e.id.equals(id) && Versions.compare(e.version, have.version) > 0) return e;
        }
        return null;
    }

    /** Offered entry for an id (used for the website/icon of an installed plugin). */
    public PluginEntry offered(String id) {
        for (PluginEntry e : available()) if (e.id.equals(id)) return e;
        return null;
    }

    // ------------------------------------------------------------ repositories

    /** Reads saved copies of every repository index (no network). */
    public void loadCached() {
        for (RepositoryStore.Repo r : store.repos()) {
            if (states.get(r.url.toLowerCase()) != null) continue;
            RepoState s = new RepoState(r.url);
            s.name = r.name;
            String cached = store.cachedIndex(r.url);
            if (cached != null) {
                try {
                    s.index = RepositoryIndex.parse(cached, r.url);
                    s.fromCache = true;
                } catch (RepositoryException ignored) {
                    // an unusable cache is treated as no cache
                }
            }
            states.put(r.url.toLowerCase(), s);
        }
    }

    /** Downloads and parses one index. Throws RepositoryException with a user-readable message. */
    private RepositoryIndex fetch(String url) throws RepositoryException {
        String body;
        try {
            body = http.getString(url, Collections.<String, String>emptyMap(), new CancellationToken());
        } catch (Exception e) {
            throw new RepositoryException(RepositoryException.Kind.UNREACHABLE,
                    "Could not download the repository (" + shorten(e.getMessage()) + "). Check the address and your connection.", e);
        }
        RepositoryIndex idx = RepositoryIndex.parse(body, url);
        try {
            store.cacheIndex(url, body);
        } catch (Exception ignored) {
            // caching is best effort
        }
        return idx;
    }

    private static String shorten(String s) {
        if (s == null || s.isEmpty()) return "no response";
        return s.length() > 120 ? s.substring(0, 120) + "..." : s;
    }

    /** Refreshes every enabled repository (blocking, run off the UI thread). Never throws. */
    public void refreshAll() {
        for (RepositoryStore.Repo r : store.repos()) {
            if (!r.enabled) continue;
            RepoState s = states.get(r.url.toLowerCase());
            if (s == null) { s = new RepoState(r.url); s.name = r.name; states.put(r.url.toLowerCase(), s); }
            try {
                RepositoryIndex idx = fetch(r.url);
                s.index = idx;
                s.error = null;
                s.fromCache = false;
                s.name = idx.name;
                if (!idx.name.equals(r.name)) {
                    try { store.setName(r.url, idx.name); } catch (Exception ignored) { }
                }
            } catch (RepositoryException e) {
                s.error = e.getMessage();   // keep showing the cached list, but say it is stale
            }
        }
    }

    /**
     * Adds a repository after checking it can really be read and contains usable sources.
     * Nothing is saved if the check fails. Blocking; run off the UI thread.
     */
    public RepositoryIndex addRepository(String input) throws RepositoryException {
        String url = RepositoryUrl.normalize(input);
        for (RepositoryStore.Repo r : store.repos()) {
            if (r.url.equalsIgnoreCase(url)) {
                throw new RepositoryException(RepositoryException.Kind.BAD_ADDRESS, "That repository is already in your list.");
            }
        }
        RepositoryIndex idx = fetch(url);
        try {
            store.addRepo(url, idx.name);
        } catch (Exception e) {
            throw new RepositoryException(RepositoryException.Kind.UNREACHABLE, "Could not save the repository: " + e.getMessage(), e);
        }
        RepoState s = new RepoState(url);
        s.name = idx.name;
        s.index = idx;
        states.put(url.toLowerCase(), s);
        return idx;
    }

    public void setRepositoryEnabled(String url, boolean enabled) {
        if (isBundled(url)) { KageApp.get().browsePrefs().setBundledRepositoryEnabled(enabled); return; }
        try { store.setEnabled(url, enabled); } catch (Exception ignored) { }
    }

    /** Removes the repository from the list. Plugins already installed from it keep working. */
    public void removeRepository(String url) {
        if (isBundled(url)) return;   // the bundled list can be switched off, not removed
        try { store.removeRepo(url); } catch (Exception ignored) { }
        states.remove(url.toLowerCase());
    }

    // ----------------------------------------------------- install / uninstall

    /** Installs or updates a plugin. Throws a user-readable IllegalStateException on failure. */
    public void install(PluginEntry entry) throws Exception {
        PluginEntry previous = installed.get(entry.id);
        if (isBuiltIn(entry.id)) {
            // Nothing to download: the source already ships inside Yomi. Installing it just moves it
            // into Sources (and out of the Plugins tab).
            KageApp.get().browsePrefs().setBuiltInInstalled(entry.id, true);
            return;
        }
        if (previous != null) registry.unregister(entry.id);   // a replaced built-in stays remembered in 'replaced'
        pluginIds.remove(entry.id);
        try {
            register(entry);
            store.saveInstalled(entry);
        } catch (Exception e) {
            registry.unregister(entry.id);
            pluginIds.remove(entry.id);
            if (previous != null) {          // roll back to the version that worked
                try { register(previous); } catch (Exception ignored) { }
            } else {
                MangaSource original = replaced.remove(entry.id);   // put a replaced built-in back
                if (original != null) registry.registerConnector(original);
            }
            throw e;
        }
        installed.put(entry.id, entry);
        syncDatabase(entry);
    }

    /** Removes the plugin definition. Library entries and history that belong to it are left untouched. */
    public void uninstall(String id) {
        registry.unregister(id);
        pluginIds.remove(id);
        installed.remove(id);
        store.deleteInstalled(id);
        MangaSource original = replaced.remove(id);
        if (original != null) registry.registerConnector(original);   // the built-in comes back (hidden in Browse by default)
        else KageApp.get().setEnabled(id, false);
    }

    private void syncDatabase(PluginEntry e) {
        final SourceInfo i = e.toInfo();
        final StringBuilder caps = new StringBuilder();
        for (Capability c : i.capabilities) {
            if (caps.length() > 0) caps.append(',');
            caps.append(c.name());
        }
        Async.io(new Runnable() {
            @Override
            public void run() {
                try {
                    List<SourceRow> rows = new ArrayList<>();
                    rows.add(new SourceRow(i.id, i.name, i.baseUrl, i.language, caps.toString(), i.connectorVersion));
                    KageApp.get().db().syncSources(rows);
                } catch (RuntimeException ignored) {
                    // pinning stays unavailable if storage fails; the source still works
                }
            }
        });
    }
}
