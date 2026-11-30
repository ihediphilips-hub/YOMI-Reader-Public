package com.kage.reader.sources;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Registry of declared sources (from sources.json) and implemented connectors.
 * A connector is not presented as working until it has explicit verification evidence and all reader capabilities.
 * Built at start-up; repository plugins may be registered or unregistered later (all access is synchronized).
 */
public final class SourceRegistry {
    private final Map<String, SourceInfo> infos = new LinkedHashMap<>();
    private final Map<String, MangaSource> connectors = new HashMap<>();
    private final List<String> problems = new ArrayList<>();

    /** Adds a declared source. Duplicate ids are ignored and reported in {@link #getProblems()}. */
    public synchronized void addInfo(SourceInfo info) {
        if (infos.containsKey(info.id)) {
            problems.add("Duplicate source id ignored: " + info.id);
            return;
        }
        infos.put(info.id, info);
    }

    /** Registers an implemented connector (adds its info if sources.json did not declare it). */
    public synchronized void registerConnector(MangaSource source) {
        SourceInfo info = source.getInfo();
        connectors.put(info.id, source);
        infos.put(info.id, info);
    }

    /**
     * Removes a connector and its declaration (used when a repository plugin is uninstalled).
     * Returns false if the id is unknown.
     */
    public synchronized boolean unregister(String id) {
        boolean had = connectors.remove(id) != null;
        had |= infos.remove(id) != null;
        return had;
    }

    public synchronized void addProblem(String message) {
        problems.add(message);
    }

    public synchronized List<SourceInfo> getInfos() {
        return Collections.unmodifiableList(new ArrayList<>(infos.values()));
    }

    public synchronized SourceInfo getInfo(String id) {
        return infos.get(id);
    }

    /**
     * True only when a registered connector has explicit verification evidence and
     * the source's research record is WORKING. Connector registration alone is not
     * proof that a source can deliver a complete reader workflow.
     */
    public synchronized boolean isAvailable(String id) {
        MangaSource connector = connectors.get(id);
        if (connector == null) return false;
        SourceInfo info = connector.getInfo();
        return info != null && !info.unsupported && info.verified && info.deviceVerified
                && "WORKING".equalsIgnoreCase(info.researchStatus)
                && info.supports(Capability.POPULAR)
                && info.supports(Capability.DETAILS)
                && info.supports(Capability.CHAPTERS)
                && info.supports(Capability.PAGES);
    }

    /** Only verified, fully capable sources suitable for the app's user-facing catalogue. */
    public synchronized List<SourceInfo> getAvailableInfos() {
        List<SourceInfo> out = new ArrayList<>();
        for (String id : infos.keySet()) {
            if (isAvailable(id)) out.add(connectors.get(id).getInfo());
        }
        return Collections.unmodifiableList(out);
    }

    /** Only verified, fully capable connectors may power browse, search, and discovery. */
    public synchronized List<MangaSource> getAvailableWorking() {
        List<MangaSource> out = new ArrayList<>();
        for (String id : infos.keySet()) {
            if (isAvailable(id)) out.add(connectors.get(id));
        }
        return out;
    }

    public synchronized MangaSource getConnector(String id) {
        return connectors.get(id);
    }

    public synchronized SourceStatus statusOf(String id) {
        if (isAvailable(id)) return SourceStatus.WORKING;
        SourceInfo info = infos.get(id);
        if (info != null && info.unsupported) return SourceStatus.UNSUPPORTED;
        if (connectors.containsKey(id)) return SourceStatus.UNVERIFIED;
        return SourceStatus.PLANNED;
    }

    /** Capabilities of the connector if one exists, else of the declared info. */
    public synchronized SourceInfo effectiveInfo(String id) {
        MangaSource c = connectors.get(id);
        return c != null ? c.getInfo() : infos.get(id);
    }

    /**
     * All registered connectors, including unverified ones. Internal maintenance only;
     * user-facing app workflows must use {@link #getAvailableWorking()}.
     */
    public synchronized List<MangaSource> getWorking() {
        List<MangaSource> out = new ArrayList<>();
        for (String id : infos.keySet()) {
            MangaSource c = connectors.get(id);
            if (c != null) out.add(c);
        }
        return out;
    }

    public synchronized List<String> getProblems() {
        return Collections.unmodifiableList(problems);
    }
}
