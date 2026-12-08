package com.kage.reader.sources.repo;

import com.kage.reader.sources.Capability;
import com.kage.reader.sources.ChapterOrder;
import com.kage.reader.sources.ConnectorProfile;
import com.kage.reader.sources.SourceInfo;

/**
 * One installable source definition. Generic entries select built-in engines; Mihon entries
 * identify an APK whose code is downloaded, signature-verified and run only after user approval.
 */
public final class PluginEntry {
    public String id;
    public String canonicalId = "";
    public String idStyle = "absolute";
    public String packageName = "";
    public String apkUrl = "";
    public String extensionLib = "";
    public long versionCode;
    public long externalSourceId;
    public String signingKey = "";
    public boolean isExtension() { return "mihon".equals(engine); }
    public String sourceId() { return canonicalId == null || canonicalId.isEmpty() ? id : canonicalId; }
    public String name;
    /** Website of the source (opened by the Website button). */
    public String site;
    /** Lower-case language code such as "en"; empty means various/unknown. */
    public String lang = "";
    public String version = "1.0.0";
    public String iconUrl = "";
    /** "madara" or "mangastream". */
    public String engine;
    public String contentType = "";
    public String chapterOrder = "NEWEST_FIRST";
    public String popular;
    public String latest;
    public String search;
    public String[] hosts;
    public boolean chapterAjax;
    /** Normalised URL of the repository this entry came from. Filled in by the parser/installer. */
    public String repoUrl = "";

    public ConnectorProfile toProfile() {
        ConnectorProfile p = new ConnectorProfile();
        p.sourceId = sourceId();
        p.type = engine;
        p.popular = popular;
        p.latest = isBlank(latest) ? null : latest;
        p.search = isBlank(search) ? null : search;
        p.hosts = hosts == null ? new String[0] : hosts.clone();
        p.chapterAjax = chapterAjax;
        p.research = "Installed from repository " + repoUrl;
        return p;
    }

    public SourceInfo toInfo() {
        SourceInfo.Builder b = new SourceInfo.Builder(sourceId(), name)
                .baseUrl(baseUrl())
                .language(lang == null ? "" : lang)
                .contentType(contentType)
                .engine(engine)
                .connectorVersion(1)
                .note("Installed from a source repository.")
                .researchStatus("REPOSITORY_PLUGIN")
                .researchNote("Installed from " + repoUrl);
        if ("OLDEST_FIRST".equalsIgnoreCase(chapterOrder)) b.chapterOrder(ChapterOrder.OLDEST_FIRST);
        b.capability(Capability.POPULAR).capability(Capability.DETAILS)
                .capability(Capability.CHAPTERS).capability(Capability.PAGES);
        if (!isBlank(latest)) b.capability(Capability.LATEST);
        if (isExtension() || !isBlank(search)) b.capability(Capability.SEARCH);
        return b.build();
    }

    /** Site address without a trailing slash. */
    public String baseUrl() {
        if (site == null) return "";
        String s = site.trim();
        while (s.endsWith("/")) s = s.substring(0, s.length() - 1);
        return s;
    }

    private static boolean isBlank(String s) {
        return s == null || s.trim().isEmpty();
    }
}
