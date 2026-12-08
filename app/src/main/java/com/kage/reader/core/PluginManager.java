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
 * registers a built-in engine connector or a verified, explicitly trusted extension APK.
 */
public final class PluginManager {
    /** Result of loading one repository. */
    public static final class RepoState {
        public final String url;
        public String name = "";
        public volatile RepositoryIndex index;      // null when nothing could be read at all
        public String error;               // reason the latest refresh failed, if it did
        public boolean fromCache;          // listing comes from the saved copy, not the network
        public RepoState(String url) { this.url = url; }
    }

    private final RepositoryStore store;
    private final ExtensionApkLoader extensionLoader;
    private final HttpClient http;
    private final SourceRegistry registry;
    private final Set<String> pluginIds = Collections.synchronizedSet(new HashSet<String>());
    private volatile Map<String,Long> sourceUsage = Collections.emptyMap();
    private final Map<String,String> loadErrors = new java.util.concurrent.ConcurrentHashMap<>();
    private final Map<String, PluginEntry> installed = Collections.synchronizedMap(new LinkedHashMap<String, PluginEntry>());
    private final Map<String, RepoState> states = Collections.synchronizedMap(new LinkedHashMap<String, RepoState>());
    /** Built-in connectors that an installed plugin replaced; put back when the plugin is uninstalled. */
    private final Map<String, MangaSource> replaced = Collections.synchronizedMap(new HashMap<String, MangaSource>());

    /** Address used for the repository that ships inside the app (never fetched from the network). */
    public static final String BUNDLED_URL = "yomi://default-repository";

    public PluginManager(File dir, HttpClient http, SourceRegistry registry, String bundledJson) {
        this.store = new RepositoryStore(dir);
        this.extensionLoader = new ExtensionApkLoader(KageApp.get(),http);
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

    /** True when a source should appear in Browse lists and global search. Built-in sources always do. */
    public boolean visible(String sourceId) {
        return true;
    }

    public static PluginManager get() {
        return KageApp.get().plugins();
    }

    // ------------------------------------------------------------- start-up

    /** Registers every saved plugin. Returns the number registered; failures are noted in the registry. */
    public int loadInstalled() {
        int n = 0;
        try {sourceUsage=KageApp.get().db().sourceUsage();}catch(RuntimeException ignored){}
        for (PluginEntry e : store.installed()) {
            installed.put(e.id,e);
            try {register(e);n++;}
            catch (Exception | LinkageError ex) {
                loadErrors.put(e.sourceId(),"Plugin unavailable. Reinstall or update it.");
                pluginIds.add(e.sourceId());
                registry.addProblem("Plugin " + e.id + " not loaded: " + ex.getMessage());
            }
        }
        return n;
    }

    private void register(PluginEntry e) throws Exception {
        String id=e.sourceId();
        MangaSource existing=registry.getConnector(id);
        MangaSource original=replaced.get(id);
        if(original==null && existing!=null && !pluginIds.contains(id))original=existing;
        MangaSource source;
        if(e.isExtension())source=extensionLoader.load(e,false);
        else source=ConnectorFactory.create(e.toInfo(),http,e.toProfile());
        if(source==null)throw new IllegalStateException("Yomi cannot run " + e.name);
        if(original!=null){replaced.put(id,original);if(e.isExtension())source=new LegacyRoutingSource(source,original);}
        registry.registerConnector(source);pluginIds.add(id);
    }
    public com.kage.reader.extensions.MihonSourceBridge extensionBridge(String id){
        MangaSource s=registry.getConnector(id);
        if(s instanceof LegacyRoutingSource)s=((LegacyRoutingSource)s).extension;
        return s instanceof com.kage.reader.extensions.MihonSourceBridge ? (com.kage.reader.extensions.MihonSourceBridge)s : null;
    }

    // ---------------------------------------------------------------- state

    public boolean isPlugin(String sourceId) { return pluginIds.contains(sourceId); }

    public String loadError(String id){return loadErrors.get(id);}
    /** Installed metadata remains visible even if a plugin cannot reload on this device. */
    public List<SourceInfo> sourceEntries(){
        Map<String,SourceInfo> all=new LinkedHashMap<>();
        for(MangaSource source:registry.getWorking())all.put(source.getInfo().id,source.getInfo());
        for(PluginEntry entry:installedEntries())if(!all.containsKey(entry.sourceId()))all.put(entry.sourceId(),entry.toInfo());
        return com.kage.reader.sources.repo.SourceIdentity.displayed(new ArrayList<>(all.values()),new HashSet<>(pluginIds),sourceUsage);
    }

    /** Settings must use the same provider choice as Browse, including inactive source declarations. */
    public List<SourceInfo> sourceSettingsEntries(){
        Map<String,SourceInfo> all=new LinkedHashMap<>();
        for(SourceInfo info:registry.getInfos())all.put(info.id,info);
        for(PluginEntry entry:installedEntries())all.putIfAbsent(entry.sourceId(),entry.toInfo());
        return com.kage.reader.sources.repo.SourceIdentity.displayed(new ArrayList<>(all.values()),new HashSet<>(pluginIds),sourceUsage);
    }

    /** The built-in source a repository plugin would replace: same website and language. */
    public SourceInfo builtInFor(PluginEntry entry) {
        if (entry == null || entry.site == null) return null;
        String wanted = com.kage.reader.sources.repo.SourceIdentity.key(entry.site, entry.lang);
        for (SourceInfo info : registry.getInfos()) {
            if (pluginIds.contains(info.id)) continue;
            String key = com.kage.reader.sources.repo.SourceIdentity.key(info.baseUrl, info.language);
            if (wanted.length() > 0 && wanted.equals(key)) return info;
            if (com.kage.reader.sources.repo.SourceIdentity.sameSite(info.baseUrl, entry.site, info.language, entry.lang)) return info;
        }
        return null;
    }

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

    public PluginEntry installedEntry(String id) { PluginEntry e=installed.get(id);if(e!=null)return e;synchronized(installed){for(PluginEntry value:installed.values())if(value.sourceId().equals(id))return value;}return null; }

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
            if (!r.enabled || isBundled(r.url)) continue;   // the bundled list is already in Sources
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
        PluginEntry have = installedEntry(id);
        if (have == null) return null;
        for (PluginEntry e : available()) {
            if (e.id.equals(have.id) && Versions.compare(e.version, have.version) > 0) return e;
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
            if (url.toLowerCase(java.util.Locale.ROOT).endsWith(".pb")) {
                body = com.kage.reader.sources.repo.ExtensionIndex.decode(http.getBytes(url,Collections.emptyMap(),new CancellationToken()),url);
            } else body = http.getString(url, Collections.<String, String>emptyMap(), new CancellationToken());
        } catch (Exception e) {
            throw new RepositoryException(RepositoryException.Kind.UNREACHABLE,
                    "Could not download the repository (" + shorten(e.getMessage()) + "). Check the address and your connection.", e);
        }
        RepositoryIndex idx = RepositoryIndex.parse(body, url);
        if(url.equals("https://raw.githubusercontent.com/keiyoushi/extensions/repo/index.pb"))for(PluginEntry e:idx.entries)if(!"9add655a78e96c4ec7a53ef89dccb557cb5d767489fac5e785d671a5a75d4da2".equals(e.signingKey))throw new RepositoryException(RepositoryException.Kind.NOT_YOMI_FORMAT,"Keiyoushi signing key changed. Update Yomi rather than trusting it automatically.");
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
    public synchronized void install(PluginEntry offered) throws Exception {
        PluginEntry entry=new com.google.gson.Gson().fromJson(new com.google.gson.Gson().toJson(offered),PluginEntry.class);
        PluginEntry previous=installedEntry(entry.id);
        if(previous!=null){entry.canonicalId=previous.sourceId();entry.idStyle=previous.idStyle;
            if(entry.isExtension()&&!entry.signingKey.equals(previous.signingKey))throw new IllegalStateException("Repository signing key changed. The working plugin was kept.");
            if(entry.isExtension()&&entry.versionCode<previous.versionCode)throw new IllegalStateException("Extension downgrades are not allowed.");
        } else {
            Map<String,Long> usage;
            try {usage=KageApp.get().db().sourceUsage();sourceUsage=usage;}catch(RuntimeException ignored){usage=sourceUsage;}
            String matched=com.kage.reader.sources.repo.SourceIdentity.replacement(entry.site,entry.lang,registry.getInfos(),usage);
            if(matched==null){SourceInfo built=builtInFor(entry);if(built!=null)matched=built.id;}
            if(matched!=null)entry.canonicalId=matched;
            PluginEntry owner=installedEntry(entry.sourceId());
            if(owner!=null&&!owner.id.equals(entry.id))throw new IllegalStateException("Another installed plugin already provides this website and language. Uninstall it first; its built-in source will be restored.");
            MangaSource old=registry.getConnector(entry.sourceId());
            if(old!=null){entry.contentType=old.getInfo().contentType;if(com.kage.reader.sources.repo.RepositoryIndex.ENGINES.contains(old.getInfo().engine))entry.idStyle="path";}
        }
        // Build/verify before changing the active registry; a failed download never removes a source.
        if(entry.isExtension())extensionLoader.load(entry,true);
        MangaSource working=registry.getConnector(entry.sourceId());
        MangaSource priorOriginal=replaced.get(entry.sourceId());
        try {register(entry);store.saveInstalled(entry);}
        catch(Exception error){if(working!=null)registry.registerConnector(working);else registry.unregister(entry.sourceId());if(previous==null)pluginIds.remove(entry.sourceId());if(priorOriginal==null)replaced.remove(entry.sourceId());else replaced.put(entry.sourceId(),priorOriginal);throw error;}
        installed.put(entry.id,entry);excludeAuto(entry.id,false);loadErrors.remove(entry.sourceId());syncDatabase(entry);
    }
    private java.util.Set<String> autoExcluded(){return new java.util.HashSet<>(KageApp.get().getSharedPreferences("yomi_source_updates",0).getStringSet("auto_excluded",java.util.Collections.emptySet()));}
    private void excludeAuto(String id,boolean exclude){java.util.Set<String> ids=autoExcluded();if(exclude)ids.add(id);else ids.remove(id);KageApp.get().getSharedPreferences("yomi_source_updates",0).edit().putStringSet("auto_excluded",ids).apply();}
    public java.util.List<PluginEntry> autoUpdatePlan(){
        java.util.List<PluginEntry> offers=available();java.util.Set<String> excluded=autoExcluded();
        if(!KageApp.get().browsePrefs().autoReplaceBuiltins()){
            java.util.List<PluginEntry> result=com.kage.reader.sources.repo.SourceUpdatePolicy.plan(installedEntries(),offers);result.removeIf(e->excluded.contains(e.id));return result;
        }
        java.util.List<SourceInfo> builtins=new java.util.ArrayList<>();for(SourceInfo info:registry.getInfos())if(!pluginIds.contains(info.id))builtins.add(info);
        return com.kage.reader.sources.repo.SourceUpdatePolicy.plan(installedEntries(),offers,builtins,excluded);
    }
    /** Same lock as manual installation: recheck consent, enabled repo, native identity and trust. */
    public synchronized boolean installAutoUpdate(PluginEntry offered)throws Exception{
        if(!KageApp.get().browsePrefs().sourceAutoUpdate()||autoExcluded().contains(offered.id))return false;
        boolean enabled=false;for(RepositoryStore.Repo repo:repositories())if(repo.enabled&&repo.url.equals(offered.repoUrl))enabled=true;if(!enabled)return false;
        PluginEntry have=installed.get(offered.id);
        if(have!=null){if(!com.kage.reader.sources.repo.SourceUpdatePolicy.eligible(have,offered))return false;}
        else{
            if(!KageApp.get().browsePrefs().autoReplaceBuiltins()||!com.kage.reader.sources.repo.SourceUpdatePolicy.replacementEligible(offered,builtInFor(offered)))return false;
            for(PluginEntry other:installedEntries())if(com.kage.reader.sources.repo.SourceIdentity.sameSite(offered.site,other.site,offered.lang,other.lang))return false;
        }
        install(offered);return true;
    }
    public synchronized void uninstall(String id) {
        PluginEntry entry=installedEntry(id);if(entry==null)return;excludeAuto(entry.id,true);String canonical=entry.sourceId();
        registry.unregister(canonical);pluginIds.remove(canonical);installed.remove(entry.id);loadErrors.remove(canonical);store.deleteInstalled(entry.id);
        MangaSource original=replaced.remove(canonical);if(original!=null)registry.registerConnector(original);else KageApp.get().setEnabled(canonical,false);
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
