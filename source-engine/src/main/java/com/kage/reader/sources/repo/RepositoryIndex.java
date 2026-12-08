package com.kage.reader.sources.repo;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.net.URI;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Parsed Yomi source repository index.
 * <pre>
 * { "format": "yomi-source-repository", "formatVersion": 1, "name": "My repo",
 *   "sources": [ { "id": "...", "name": "...", "site": "https://...", "lang": "en", "version": "1.0.0",
 *                  "engine": "madara", "popular": "https://.../?m_orderby=views",
 *                  "latest": "...", "search": "https://.../?s={query}&amp;post_type=wp-manga",
 *                  "hosts": ["example.com"], "chapterAjax": false } ] }
 * </pre>
 * Invalid entries are skipped and reported in {@link #warnings}; they are never silently accepted.
 */
public final class RepositoryIndex {
    public static final String FORMAT = "yomi-source-repository";
    public static final int FORMAT_VERSION = 1;
    public static final int MAX_BYTES = 8 * 1024 * 1024;
    public static final Set<String> ENGINES = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList("madara", "mangastream")));

    public final String url;
    public final String name;
    public final List<PluginEntry> entries;
    public final List<String> warnings;

    private RepositoryIndex(String url, String name, List<PluginEntry> entries, List<String> warnings) {
        this.url = url;
        this.name = name;
        this.entries = Collections.unmodifiableList(entries);
        this.warnings = Collections.unmodifiableList(warnings);
    }

    public static RepositoryIndex parse(String json, String url) throws RepositoryException {
        if (json == null || json.trim().isEmpty()) {
            throw new RepositoryException(RepositoryException.Kind.INVALID_JSON, "The repository returned an empty file.");
        }
        if (json.length() > MAX_BYTES) {
            throw new RepositoryException(RepositoryException.Kind.TOO_LARGE, "The repository index is too large (over 8 MB).");
        }
        JsonElement root;
        try {
            root = JsonParser.parseString(json);
        } catch (Exception e) {
            throw new RepositoryException(RepositoryException.Kind.INVALID_JSON,
                    "The file is not valid JSON. Check that the link points to the raw index file.", e);
        }
        if (root.isJsonArray()) {
            JsonArray a = root.getAsJsonArray();
            if (looksLikeLnReader(a)) {
                throw new RepositoryException(RepositoryException.Kind.INCOMPATIBLE_LNREADER,
                        "This is an LNReader repository. Its plugins are JavaScript light-novel plugins, "
                                + "but Yomi reads manga, manhwa and manhua and cannot run them.");
            }
            throw new RepositoryException(RepositoryException.Kind.NOT_YOMI_FORMAT,
                    "This is not a Yomi source repository (expected a JSON object with a \"sources\" list).");
        }
        if (!root.isJsonObject()) {
            throw new RepositoryException(RepositoryException.Kind.NOT_YOMI_FORMAT, "This is not a Yomi source repository.");
        }
        JsonObject o = root.getAsJsonObject();
        if (!o.has("format") || !FORMAT.equals(str(o, "format"))) {
            throw new RepositoryException(RepositoryException.Kind.NOT_YOMI_FORMAT,
                    "This is not a Yomi source repository (missing \"format\": \"" + FORMAT + "\").");
        }
        int version = o.has("formatVersion") && o.get("formatVersion").isJsonPrimitive()
                ? o.get("formatVersion").getAsInt() : 0;
        if (version != FORMAT_VERSION) {
            throw new RepositoryException(RepositoryException.Kind.UNSUPPORTED_VERSION,
                    "This repository uses format version " + version + "; this Yomi understands version "
                            + FORMAT_VERSION + ".");
        }
        if (!o.has("sources") || !o.get("sources").isJsonArray()) {
            throw new RepositoryException(RepositoryException.Kind.NOT_YOMI_FORMAT, "The repository has no \"sources\" list.");
        }
        List<PluginEntry> entries = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        Set<String> ids = new HashSet<>();
        Gson gson = new Gson();
        JsonArray arr = o.getAsJsonArray("sources");
        for (int i = 0; i < arr.size(); i++) {
            String label = "Entry #" + (i + 1);
            try {
                if (!arr.get(i).isJsonObject()) {
                    warnings.add(label + " skipped: not an object.");
                    continue;
                }
                PluginEntry e = gson.fromJson(arr.get(i), PluginEntry.class);
                String problem = validate(e);
                if (problem != null) {
                    warnings.add(label + (e != null && e.id != null ? " (" + e.id + ")" : "") + " skipped: " + problem);
                    continue;
                }
                if (!ids.add(e.id)) {
                    warnings.add(label + " (" + e.id + ") skipped: duplicate id.");
                    continue;
                }
                e.repoUrl = url;
                normalise(e);
                entries.add(e);
            } catch (RuntimeException ex) {
                warnings.add(label + " skipped: unreadable (" + ex.getClass().getSimpleName() + ").");
            }
        }
        if (entries.isEmpty()) {
            String detail = warnings.isEmpty() ? "" : " " + warnings.get(0);
            throw new RepositoryException(RepositoryException.Kind.EMPTY,
                    "The repository contains no usable sources." + detail);
        }
        String name = str(o, "name");
        return new RepositoryIndex(url, name.isEmpty() ? "Repository" : name, entries, warnings);
    }

    private static void normalise(PluginEntry e) {
        e.id = e.id.trim();
        e.name = e.name.trim();
        e.lang = e.lang == null ? "" : e.lang.trim().toLowerCase(Locale.ROOT);
        if (e.contentType == null) e.contentType = "";
        e.contentType = e.contentType.trim().toUpperCase(Locale.ROOT);
        if (e.iconUrl == null) e.iconUrl = "";
        if (e.chapterOrder == null || e.chapterOrder.isEmpty()) e.chapterOrder = "NEWEST_FIRST";
        e.chapterOrder = e.chapterOrder.toUpperCase(Locale.ROOT);
        String[] h = new String[e.hosts.length];
        for (int i = 0; i < h.length; i++) h[i] = e.hosts[i].trim().toLowerCase(Locale.ROOT);
        e.hosts = h;
    }

    /** Returns null when the entry is usable, otherwise a short reason. */
    static String validate(PluginEntry e) {
        if (e == null) return "empty entry.";
        if (e.id == null || !e.id.trim().matches("[a-z0-9][a-z0-9_-]{1,47}")) return "invalid id (use 2-48 lower-case letters, digits, - or _).";
        if (e.name == null || e.name.trim().isEmpty() || e.name.length() > 80) return "missing or too long name.";
        if (!Versions.valid(e.version)) return "invalid version (use numbers like 1.2.3).";
        if (e.isExtension()) {
            if (!"1.6".equals(e.extensionLib)) return "unsupported extension API " + e.extensionLib + " (this build supports 1.6).";
            if (e.externalSourceId <= 0 || e.versionCode <= 0 || e.packageName == null || !e.packageName.matches("[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z][a-zA-Z0-9_]*)+")) return "invalid extension identity.";
            if (httpsHost(e.apkUrl) == null || !e.apkUrl.toLowerCase(Locale.ROOT).endsWith(".apk")) return "invalid APK download URL.";
            if (e.signingKey == null || !e.signingKey.matches("[a-fA-F0-9]{64}")) return "invalid signing key.";
            if (httpsHost(e.site) == null) return "invalid source website.";
            e.hosts = new String[] { httpsHost(e.site) };
            return null;
        }
        if (e.engine == null || !ENGINES.contains(e.engine)) {
            return "unsupported engine \"" + e.engine + "\" (supported: madara, mangastream).";
        }
        if (e.lang != null && !e.lang.trim().isEmpty() && !e.lang.trim().matches("[A-Za-z]{2,3}(-[A-Za-z0-9]{2,8})?")) {
            return "invalid language code.";
        }
        if (e.chapterOrder != null && !e.chapterOrder.isEmpty()
                && !e.chapterOrder.equalsIgnoreCase("NEWEST_FIRST") && !e.chapterOrder.equalsIgnoreCase("OLDEST_FIRST")) {
            return "invalid chapterOrder.";
        }
        String siteHost = httpsHost(e.site);
        if (siteHost == null) return "\"site\" must be an https address.";
        if (e.hosts == null || e.hosts.length == 0 || e.hosts.length > 12) return "\"hosts\" must list 1-12 host names.";
        boolean siteListed = false;
        for (String h : e.hosts) {
            if (h == null || !h.trim().matches("[A-Za-z0-9]([A-Za-z0-9.-]*[A-Za-z0-9])?\\.[A-Za-z]{2,}")) return "invalid host name in \"hosts\".";
            if (h.trim().equalsIgnoreCase(siteHost)) siteListed = true;
        }
        if (!siteListed) return "\"hosts\" must include the site's own host (" + siteHost + ").";
        if (!routeOk(e.popular, e.hosts, false)) return "\"popular\" must be an https URL on a listed host.";
        if (e.latest != null && !e.latest.trim().isEmpty() && !routeOk(e.latest, e.hosts, false)) return "\"latest\" must be an https URL on a listed host.";
        if (e.search != null && !e.search.trim().isEmpty() && !routeOk(e.search, e.hosts, true)) return "\"search\" must be an https URL on a listed host containing {query}.";
        if (e.iconUrl != null && !e.iconUrl.trim().isEmpty() && httpsHost(e.iconUrl) == null) return "\"iconUrl\" must be https.";
        return null;
    }

    private static boolean routeOk(String route, String[] hosts, boolean needsQuery) {
        if (route == null || route.trim().isEmpty()) return false;
        if (needsQuery && !route.contains("{query}")) return false;
        String probe = route.replace("{page}", "1").replace("{query}", "test").trim();
        String host = httpsHost(probe);
        if (host == null) return false;
        for (String h : hosts) if (h.trim().equalsIgnoreCase(host)) return true;
        return false;
    }

    static String httpsHost(String url) {
        if (url == null) return null;
        try {
            URI u = URI.create(url.trim());
            if (!"https".equalsIgnoreCase(u.getScheme()) || u.getHost() == null || u.getUserInfo() != null) return null;
            if (u.getPort() != -1 && u.getPort() != 443) return null;
            return u.getHost().toLowerCase(Locale.ROOT);
        } catch (Exception e) {
            return null;
        }
    }

    private static String str(JsonObject o, String key) {
        JsonElement e = o.get(key);
        return e != null && e.isJsonPrimitive() ? e.getAsString().trim() : "";
    }

    private static boolean looksLikeLnReader(JsonArray a) {
        if (a.size() == 0) return false;
        JsonElement first = a.get(0);
        if (!first.isJsonObject()) return false;
        JsonObject o = first.getAsJsonObject();
        String url = str(o, "url").toLowerCase(Locale.ROOT);
        return url.endsWith(".js") || (o.has("lang") && o.has("version") && o.has("iconUrl") && !o.has("engine"));
    }
}
