package com.kage.reader.sources;

import com.kage.reader.sources.repo.ConcurrentSearch;
import com.kage.reader.sources.repo.PluginEntry;
import com.kage.reader.sources.repo.RepositoryException;
import com.kage.reader.sources.repo.RepositoryIndex;
import com.kage.reader.sources.repo.RepositoryStore;
import com.kage.reader.sources.repo.RepositoryUrl;
import com.kage.reader.sources.repo.Versions;

import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/** Repository index, URL handling, storage and concurrent search. Offline, no Android. */
public final class RepositoryTest {
    private static void check(boolean ok, String name) {
        if (!ok) throw new AssertionError(name);
        System.out.println("PASS " + name);
    }

    private static final String GOOD = "{\"format\":\"yomi-source-repository\",\"formatVersion\":1,\"name\":\"Test repo\",\"sources\":["
            + "{\"id\":\"alpha\",\"name\":\"Alpha\",\"site\":\"https://alpha.example\",\"lang\":\"EN\",\"version\":\"1.2.10\","
            + "\"engine\":\"madara\",\"popular\":\"https://alpha.example/?m_orderby=views\",\"latest\":\"https://alpha.example/?m_orderby=latest\","
            + "\"search\":\"https://alpha.example/?s={query}&post_type=wp-manga\",\"hosts\":[\"alpha.example\",\"cdn.alpha.example\"],\"chapterAjax\":true},"
            + "{\"id\":\"beta\",\"name\":\"Beta\",\"site\":\"https://beta.example/\",\"version\":\"1.0\",\"engine\":\"mangastream\","
            + "\"popular\":\"https://beta.example/manga/?page={page}\",\"hosts\":[\"beta.example\"]},"
            + "{\"id\":\"BAD ID\",\"name\":\"Bad\"},"
            + "{\"id\":\"gamma\",\"name\":\"Gamma\",\"site\":\"https://gamma.example\",\"version\":\"1.0.0\",\"engine\":\"webtoon\",\"popular\":\"https://gamma.example/\",\"hosts\":[\"gamma.example\"]},"
            + "{\"id\":\"delta\",\"name\":\"Delta\",\"site\":\"https://delta.example\",\"version\":\"1.0.0\",\"engine\":\"madara\",\"popular\":\"https://evil.example/\",\"hosts\":[\"delta.example\"]},"
            + "{\"id\":\"eps\",\"name\":\"Eps\",\"site\":\"http://eps.example\",\"version\":\"1.0.0\",\"engine\":\"madara\",\"popular\":\"http://eps.example/\",\"hosts\":[\"eps.example\"]},"
            + "{\"id\":\"alpha\",\"name\":\"Dup\",\"site\":\"https://alpha.example\",\"version\":\"1.0.0\",\"engine\":\"madara\",\"popular\":\"https://alpha.example/\",\"hosts\":[\"alpha.example\"]},"
            + "{\"id\":\"zeta\",\"name\":\"Zeta\",\"site\":\"https://zeta.example\",\"version\":\"1.0.0\",\"engine\":\"madara\",\"popular\":\"https://zeta.example/\",\"search\":\"https://zeta.example/?s=fixed\",\"hosts\":[\"zeta.example\"]}"
            + "]}";

    private static void expect(RepositoryException.Kind kind, String json, String name) {
        try {
            RepositoryIndex.parse(json, "https://x.example/index.json");
            throw new AssertionError(name + " was accepted");
        } catch (RepositoryException e) {
            check(e.kind == kind, name + " -> " + kind + " (" + e.getMessage() + ")");
        }
    }

    public static void main(String[] args) throws Exception {
        // ---- index parsing and validation
        RepositoryIndex idx = RepositoryIndex.parse(GOOD, "https://x.example/index.json");
        check(idx.name.equals("Test repo"), "repository name read");
        check(idx.entries.size() == 2, "only the two valid entries are accepted (got " + idx.entries.size() + ")");
        check(idx.warnings.size() == 6, "six invalid entries each reported, none silent (got " + idx.warnings.size() + ")");
        PluginEntry a = idx.entries.get(0);
        check(a.lang.equals("en") && a.repoUrl.equals("https://x.example/index.json"), "language lower-cased, repo url recorded");
        SourceInfo info = a.toInfo();
        check(info.supports(Capability.SEARCH) && info.supports(Capability.LATEST) && info.supports(Capability.POPULAR), "capabilities derive from routes");
        SourceInfo infoB = idx.entries.get(1).toInfo();
        check(!infoB.supports(Capability.SEARCH) && !infoB.supports(Capability.LATEST), "no search/latest when routes absent");
        ConnectorProfile p = a.toProfile();
        check(p.type.equals("madara") && p.chapterAjax && p.hosts.length == 2 && p.sourceId.equals("alpha"), "profile built for existing engine");
        check(a.baseUrl().equals("https://alpha.example") && idx.entries.get(1).baseUrl().equals("https://beta.example"), "base url trimmed");

        expect(RepositoryException.Kind.INVALID_JSON, "{not json", "garbage");
        expect(RepositoryException.Kind.INVALID_JSON, "  ", "empty file");
        expect(RepositoryException.Kind.NOT_YOMI_FORMAT, "{\"sources\":[]}", "missing format marker");
        expect(RepositoryException.Kind.NOT_YOMI_FORMAT, "[1,2]", "bare array");
        expect(RepositoryException.Kind.UNSUPPORTED_VERSION, "{\"format\":\"yomi-source-repository\",\"formatVersion\":2,\"sources\":[]}", "future version");
        expect(RepositoryException.Kind.EMPTY, "{\"format\":\"yomi-source-repository\",\"formatVersion\":1,\"sources\":[]}", "no sources");
        expect(RepositoryException.Kind.EMPTY, "{\"format\":\"yomi-source-repository\",\"formatVersion\":1,\"sources\":[{\"id\":\"x\"}]}", "only invalid sources");
        // The real LNReader index (first entry shape taken from lnreader-plugins branch plugins/v3.0.0)
        String ln = "[{\"id\":\"arnovel\",\"name\":\"ArNovel\",\"site\":\"https://ar-no.com/\",\"lang\":\"x\",\"version\":\"2.4.1\","
                + "\"url\":\"https://raw.githubusercontent.com/lnreader/lnreader-plugins/plugins/v3.0.0/.js/src/plugins/arabic/ArNovel[madara].js\","
                + "\"iconUrl\":\"https://example/icon.png\"}]";
        expect(RepositoryException.Kind.INCOMPATIBLE_LNREADER, ln, "LNReader JavaScript novel repository");
        StringBuilder big = new StringBuilder("{\"format\":\"yomi-source-repository\",\"formatVersion\":1,\"sources\":[],\"pad\":\"");
        for (int i = 0; i < RepositoryIndex.MAX_BYTES; i++) big.append('a');
        expect(RepositoryException.Kind.TOO_LARGE, big.append("\"}").toString(), "oversized index");

        // ---- versions
        check(Versions.compare("1.2.10", "1.2.9") > 0, "1.2.10 newer than 1.2.9");
        check(Versions.compare("1.0", "1.0.0") == 0, "1.0 equals 1.0.0");
        check(Versions.compare("2.0.0", "10.0.0") < 0, "2 older than 10");
        check(Versions.valid("1.2.3") && !Versions.valid("1.2.x") && !Versions.valid(""), "version validity");

        // ---- addresses
        check(RepositoryUrl.normalize("owner/repo").equals("https://raw.githubusercontent.com/owner/repo/main/index.json"), "owner/repo shorthand");
        check(RepositoryUrl.normalize("https://github.com/owner/repo").equals("https://raw.githubusercontent.com/owner/repo/main/index.json"), "github link");
        check(RepositoryUrl.normalize("https://github.com/owner/repo.git").endsWith("/owner/repo/main/index.json"), "github .git link");
        check(RepositoryUrl.normalize("https://github.com/owner/repo/tree/dev").equals("https://raw.githubusercontent.com/owner/repo/dev/index.json"), "github branch link");
        check(RepositoryUrl.normalize("https://example.com/a/index.json?x=1").equals("https://example.com/a/index.json?x=1"), "direct json link kept");
        for (String bad : new String[]{"", "   ", "http://example.com/index.json", "ftp://x/y.json", "https://example.com/page.html", "just words", "https://user:pw@example.com/i.json", "file:///etc/passwd"}) {
            try {
                RepositoryUrl.normalize(bad);
                throw new AssertionError("accepted bad address: " + bad);
            } catch (RepositoryException e) {
                check(e.kind == RepositoryException.Kind.BAD_ADDRESS, "rejected address '" + bad + "'");
            }
        }

        // ---- store
        File dir = Files.createTempDirectory("yomi-repo-test").toFile();
        RepositoryStore store = new RepositoryStore(dir);
        check(store.repos().isEmpty(), "new store has no repositories");
        check(store.addRepo("https://x.example/index.json", "Test repo"), "add repository");
        check(!store.addRepo("HTTPS://X.EXAMPLE/index.json", "dup"), "duplicate repository (case-insensitive) refused");
        store.setEnabled("https://x.example/index.json", false);
        check(!store.repos().get(0).enabled, "disable persisted");
        check(new RepositoryStore(dir).repos().size() == 1 && !new RepositoryStore(dir).repos().get(0).enabled, "survives a new store instance (restart)");
        store.cacheIndex("https://x.example/index.json", GOOD);
        check(GOOD.equals(store.cachedIndex("https://x.example/index.json")), "index cache round-trip");
        store.saveInstalled(a);
        check(store.installed().size() == 1 && store.installed().get(0).id.equals("alpha") && store.installed().get(0).hosts.length == 2, "installed plugin persisted");
        Files.write(new File(dir, "installed/broken.json").toPath(), "{\"id\":\"x\"".getBytes("UTF-8"));
        check(store.installed().size() == 1, "damaged installed file skipped, not fatal");
        store.removeRepo("https://x.example/index.json");
        check(store.repos().isEmpty() && store.cachedIndex("https://x.example/index.json") == null, "remove repository clears list and cache");
        check(store.installed().size() == 1, "removing a repository keeps its installed plugins");
        check(store.deleteInstalled("alpha") && store.installed().isEmpty(), "uninstall deletes definition");

        // ---- concurrent search
        final int sources = 8, limit = 3;
        final AtomicInteger running = new AtomicInteger(), peak = new AtomicInteger();
        List<MangaSource> list = new ArrayList<>();
        for (int i = 0; i < sources; i++) {
            final int n = i;
            list.add(new MangaSource() {
                public SourceInfo getInfo() { return new SourceInfo.Builder("s" + n, "S" + n).build(); }
                public PageResult<MangaEntry> search(String q, int page, CancellationToken t) throws SourceException {
                    int now = running.incrementAndGet();
                    peak.accumulateAndGet(now, Math::max);
                    try { Thread.sleep(60); } catch (InterruptedException e) { }
                    running.decrementAndGet();
                    if (n == 2) throw SourceException.parse("boom", null);
                    if (n == 5) throw new IllegalStateException("unexpected runtime failure");
                    return new PageResult<>(n == 4 ? Collections.<MangaEntry>emptyList()
                            : Collections.singletonList(new MangaEntry("s" + n, "/m/" + n, q + n, null)), false);
                }
            });
        }
        final CountDownLatch done = new CountDownLatch(1);
        final AtomicInteger results = new AtomicInteger(), errors = new AtomicInteger(), empties = new AtomicInteger(), finishedOk = new AtomicInteger();
        new ConcurrentSearch().start(list, "q", limit, new ConcurrentSearch.Listener() {
            public void onSourceStarted(MangaSource s) { }
            public void onSourceResult(MangaSource s, List<MangaEntry> items) { if (items.isEmpty()) empties.incrementAndGet(); else results.incrementAndGet(); }
            public void onSourceError(MangaSource s, Exception e) { errors.incrementAndGet(); }
            public void onFinished(int ok, int failed, boolean cancelled) { finishedOk.set(ok * 100 + failed); done.countDown(); }
        });
        check(done.await(10, TimeUnit.SECONDS), "search finished");
        check(peak.get() <= limit && peak.get() >= 2, "never more than " + limit + " sources at once (peak " + peak.get() + ")");
        check(results.get() == 5 && empties.get() == 1 && errors.get() == 2, "failures isolated: 5 hits, 1 empty, 2 failed");
        check(finishedOk.get() == 6 * 100 + 2, "summary counts 6 ok / 2 failed");
        final CountDownLatch emptyDone = new CountDownLatch(1);
        new ConcurrentSearch().start(Collections.<MangaSource>emptyList(), "q", 3, new ConcurrentSearch.Listener() {
            public void onSourceStarted(MangaSource s) { }
            public void onSourceResult(MangaSource s, List<MangaEntry> i) { }
            public void onSourceError(MangaSource s, Exception e) { }
            public void onFinished(int ok, int failed, boolean c) { emptyDone.countDown(); }
        });
        check(emptyDone.await(1, TimeUnit.SECONDS), "empty source list finishes immediately");
        ConcurrentSearch cancelling = new ConcurrentSearch();
        final AtomicInteger late = new AtomicInteger();
        cancelling.start(list, "q", 1, new ConcurrentSearch.Listener() {
            public void onSourceStarted(MangaSource s) { }
            public void onSourceResult(MangaSource s, List<MangaEntry> i) { late.incrementAndGet(); }
            public void onSourceError(MangaSource s, Exception e) { late.incrementAndGet(); }
            public void onFinished(int ok, int failed, boolean c) { }
        });
        cancelling.cancel();
        Thread.sleep(400);
        check(late.get() <= 1, "cancel stops further results (" + late.get() + " late)");
        // ---- the repository bundled with the app (skipped when run from an unusual directory)
        File bundled = new File("../app/src/main/assets/default-repository.json");
        if (bundled.isFile()) {
            String json = new String(Files.readAllBytes(bundled.toPath()), "UTF-8");
            RepositoryIndex def = RepositoryIndex.parse(json, "yomi://default-repository");
            check(def.warnings.isEmpty(), "bundled repository has no skipped entries");
            check(def.entries.size() == 14, "bundled repository lists 14 sources (got " + def.entries.size() + ")");
            for (PluginEntry e : def.entries) {
                check(e.toInfo().supports(Capability.POPULAR) && e.engine != null, "bundled entry usable: " + e.id);
            }
        }
        System.out.println("ALL REPOSITORY CHECKS PASSED");
    }
}
