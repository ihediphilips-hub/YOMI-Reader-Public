package com.kage.reader.sources;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Registry of declared sources (from sources.json) and implemented connectors.
 * A declared source without a connector is PLANNED and never presented as working.
 * Build it once at start-up; afterwards it is read-only.
 */
public final class SourceRegistry {
    private final Map<String, SourceInfo> infos = new LinkedHashMap<>();
    private final Map<String, MangaSource> connectors = new HashMap<>();
    private final List<String> problems = new ArrayList<>();

    /** Adds a declared source. Duplicate ids are ignored and reported in {@link #getProblems()}. */
    public void addInfo(SourceInfo info) {
        if (infos.containsKey(info.id)) {
            problems.add("Duplicate source id ignored: " + info.id);
            return;
        }
        infos.put(info.id, info);
    }

    /** Registers an implemented connector (adds its info if sources.json did not declare it). */
    public void registerConnector(MangaSource source) {
        SourceInfo info = source.getInfo();
        connectors.put(info.id, source);
        infos.put(info.id, info);
    }

    public void addProblem(String message) {
        problems.add(message);
    }

    public List<SourceInfo> getInfos() {
        return Collections.unmodifiableList(new ArrayList<>(infos.values()));
    }

    public SourceInfo getInfo(String id) {
        return infos.get(id);
    }

    public MangaSource getConnector(String id) {
        return connectors.get(id);
    }

    public SourceStatus statusOf(String id) {
        if (connectors.containsKey(id)) return SourceStatus.WORKING;
        SourceInfo info = infos.get(id);
        if (info != null && info.unsupported) return SourceStatus.UNSUPPORTED;
        return SourceStatus.PLANNED;
    }

    /** Capabilities of the connector if one exists, else of the declared info. */
    public SourceInfo effectiveInfo(String id) {
        MangaSource c = connectors.get(id);
        return c != null ? c.getInfo() : infos.get(id);
    }

    public List<MangaSource> getWorking() {
        List<MangaSource> out = new ArrayList<>();
        for (String id : infos.keySet()) {
            MangaSource c = connectors.get(id);
            if (c != null) out.add(c);
        }
        return out;
    }

    public List<String> getProblems() {
        return Collections.unmodifiableList(problems);
    }
}
