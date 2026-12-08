package com.kage.reader;

import android.app.Application;

import com.kage.reader.core.Async;
import com.kage.reader.core.BrowsePrefs;
import com.kage.reader.core.BrowserSessions;
import com.kage.reader.core.Connectors;
import com.kage.reader.core.ImageLoader;
import com.kage.reader.core.PluginManager;
import com.kage.reader.core.Prefs;
import com.kage.reader.core.RemovedSources;
import com.kage.reader.core.SourceConfig;
import com.kage.reader.database.KageDatabase;
import com.kage.reader.database.SourceRow;
import com.kage.reader.sources.Capability;
import com.kage.reader.sources.HttpClient;
import com.kage.reader.sources.MangaSource;
import com.kage.reader.sources.SourceInfo;
import com.kage.reader.sources.SourceRegistry;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class KageApp extends Application {
    private static KageApp instance;

    private ExecutorService io;
    private KageDatabase database;
    private SourceRegistry registry;
    private HttpClient http;
    private BrowserSessions browserSessions;
    private ImageLoader images;
    private com.kage.reader.yomi.bridge.YomiEngine yomiEngine;
    private Prefs prefs;
    private BrowsePrefs browsePrefs;
    private PluginManager plugins;
    private RemovedSources removedSources;
    private final Map<String, Boolean> enabled = new ConcurrentHashMap<>();
    private final java.util.concurrent.CountDownLatch initDone = new java.util.concurrent.CountDownLatch(1);
    private Thread initThread;

    /** Blocks until the source/plugin set-up has finished; a no-op on the set-up thread itself. */
    private void awaitInit() {
        if (initDone.getCount() == 0 || Thread.currentThread() == initThread) return;
        boolean interrupted = false;
        while (true) {
            try {
                initDone.await();
                break;
            } catch (InterruptedException e) {
                interrupted = true;
            }
        }
        if (interrupted) Thread.currentThread().interrupt();
    }

    /** Non-blocking startup probe: the opening animation must never wait on the UI thread. */
    public boolean isStartupReady() {
        return initDone.getCount() == 0;
    }

    public static KageApp get() {
        return instance;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        instance = this;
        io = Executors.newFixedThreadPool(4);
        http = new HttpClient();
        images = new ImageLoader(http, getCacheDir());
        prefs = new Prefs(this);
        browsePrefs = new BrowsePrefs(this);
        database = new KageDatabase(this);
        com.kage.reader.core.DownloadManager.get();

        // The opening animation needs only the settings above. The heavy source/plugin set-up runs on
        // its own thread so the animation can draw on the very first frame; every accessor that
        // depends on it waits until it has finished (see awaitInit).
        initThread = new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    initHeavy();
                } finally {
                    initDone.countDown();
                }
            }
        }, "yomi-init");
        initThread.start();
        com.kage.reader.core.SourceAutoUpdater.schedule(this);
        FavouriteUpdateJobService.configure(this);
    }

    private void initHeavy() {
        registry = new SourceRegistry();
        SourceConfig.load(this, registry);
        Connectors.registerAll(registry, http);
        yomiEngine = new com.kage.reader.yomi.bridge.YomiEngine(new java.io.File(getFilesDir(), "yomi-engine"), new com.kage.reader.core.YomiPlatformAndroid(this));
        yomiEngine.register(registry);
        // Sources that failed the availability audit never reach a screen: the registry is the only
        // place a source can be discovered from, so they are unregistered before anything reads it.
        removedSources = RemovedSources.load(this);
        removedSources.prune(registry);
        // Sources installed from repositories join the registry before the browser sessions index hosts.
        String bundledRepo = null;
        try (java.io.InputStream in = getAssets().open("default-repository.json")) {
            java.io.ByteArrayOutputStream buf = new java.io.ByteArrayOutputStream();
            byte[] chunk = new byte[8192];
            int n;
            while ((n = in.read(chunk)) > 0) buf.write(chunk, 0, n);
            bundledRepo = new String(buf.toByteArray(), java.nio.charset.StandardCharsets.UTF_8);
        } catch (java.io.IOException ignored) { /* reported by PluginManager as a missing bundled list */ }
        plugins = new PluginManager(new java.io.File(getFilesDir(), "yomi-repositories"), http, registry, bundledRepo);
        plugins.loadInstalled();
        images.setSourceImages(new com.kage.reader.core.YomiImages(yomiEngine));
        browserSessions = new BrowserSessions(this, registry);
        http.setWebsiteSession(browserSessions);
        yomiEngine.getContext().setSession(browserSessions);
        images.setWebsiteSession(browserSessions);
        // Warm the logo cache in the background so source tiles show artwork on first scroll.
        images.prefetchLogos(registry.getInfos());

        Async.io(new Runnable() {
            @Override
            public void run() {
                try {
                    // Drop rows of sources that were removed, so they cannot linger in the list UI.
                    try {
                        database.pruneSources(removedSources.ids());
                    } catch (RuntimeException ignored) {
                        // a stale row is harmless; the registry is already clean
                    }
                    List<SourceRow> rows = new ArrayList<>();
                    for (SourceInfo i : registry.getInfos()) {
                        rows.add(new SourceRow(i.id, i.name, i.baseUrl, i.language,
                                capabilityCsv(i), i.connectorVersion));
                    }
                    database.syncSources(rows);
                    enabled.putAll(database.getSourceEnabledMap());
                } catch (RuntimeException ignored) {
                    // pins stay off if storage is unavailable
                }
            }
        });
    }

    private static String capabilityCsv(SourceInfo info) {
        StringBuilder sb = new StringBuilder();
        for (Capability c : info.capabilities) {
            if (sb.length() > 0) sb.append(',');
            sb.append(c.name());
        }
        return sb.toString();
    }

    public ExecutorService io() { return io; }
    public KageDatabase db() { return database; }
    public RemovedSources removedSources() { awaitInit(); return removedSources; }
    public SourceRegistry registry() { awaitInit(); return registry; }
    public HttpClient http() { return http; }
    public com.kage.reader.yomi.bridge.YomiEngine yomiEngine() { awaitInit(); return yomiEngine; }
    public BrowserSessions browserSessions() { awaitInit(); return browserSessions; }
    public ImageLoader images() { return images; }
    public Prefs prefs() { return prefs; }
    public BrowsePrefs browsePrefs() { return browsePrefs; }
    public PluginManager plugins() { awaitInit(); return plugins; }

    /** "Enabled" means pinned: included in global search and the feed. Off by default. */
    public boolean isEnabled(String sourceId) {
        Boolean b = enabled.get(sourceId);
        return b != null && b;
    }

    public void setEnabled(final String sourceId, final boolean value) {
        enabled.put(sourceId, value);
        Async.io(new Runnable() {
            @Override
            public void run() {
                database.setSourceEnabled(sourceId, value);
            }
        });
    }

    /** Working, enabled connectors that implement the given capability. */
    public List<MangaSource> sourcesWith(Capability capability) {
        List<MangaSource> out = new ArrayList<>();
        for (MangaSource s : registry().getWorking()) {
            if (isEnabled(s.getInfo().id) && s.getInfo().supports(capability)) out.add(s);
        }
        return out;
    }

    /** True once initialisation finished; screens may render before this. */
    public boolean isReady() { return initDone.getCount() == 0; }

    /** Non-blocking header lookup for list rows. */
    public Map<String, String> imageHeadersIfReady(String sourceId) {
        if (!isReady()) return java.util.Collections.emptyMap();
        return imageHeaders(sourceId);
    }

    public Map<String, String> imageHeaders(String sourceId) {
        MangaSource s = registry().getConnector(sourceId);
        return s != null ? s.getImageHeaders() : Collections.<String, String>emptyMap();
    }
}
