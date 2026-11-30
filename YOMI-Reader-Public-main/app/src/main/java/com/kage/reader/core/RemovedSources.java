package com.kage.reader.core;

import android.content.Context;
import android.util.Log;

import com.kage.reader.sources.SourceInfo;
import com.kage.reader.sources.SourceRegistry;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Sources that failed the availability audit. They are removed from the live registry before any
 * screen can see them, so a dead source never reaches Browse, search or the source list.
 *
 * The list is data, not code: {@code assets/removed-sources.json} records what was removed, why, and
 * what moved to a new domain, so the decision can be reviewed or reverted without touching a parser.
 */
public final class RemovedSources {
    private static final String TAG = "RemovedSources";
    private static final String ASSET = "removed-sources.json";

    private final Set<String> ids = new LinkedHashSet<>();
    private final Set<String> hosts = new LinkedHashSet<>();
    private int migrated;
    private int review;

    private RemovedSources() { }

    public static RemovedSources load(Context context) {
        RemovedSources out = new RemovedSources();
        try (InputStream in = context.getAssets().open(ASSET)) {
            ByteArrayOutputStream buf = new ByteArrayOutputStream();
            byte[] chunk = new byte[8192];
            int n;
            while ((n = in.read(chunk)) > 0) buf.write(chunk, 0, n);
            JSONObject root = new JSONObject(buf.toString("UTF-8"));
            JSONArray removed = root.optJSONArray("removed");
            if (removed != null) {
                for (int i = 0; i < removed.length(); i++) {
                    JSONObject o = removed.optJSONObject(i);
                    String id = o.optString("id", "");
                    if (!id.isEmpty()) out.ids.add(id);
                    String host = host(o.optString("domain", ""));
                    if (host != null) out.hosts.add(host);
                }
            }
            JSONArray moved = root.optJSONArray("migrated");
            out.migrated = moved == null ? 0 : moved.length();
            JSONArray rev = root.optJSONArray("review");
            out.review = rev == null ? 0 : rev.length();
        } catch (Exception e) {
            Log.w(TAG, "No usable removed-sources list: " + e.getMessage());
        }
        return out;
    }

    /** Strips scheme, path, port and a leading www. so entries compare by real host. */
    static String host(String url) {
        if (url == null) return null;
        String value = url.trim().toLowerCase(Locale.ROOT);
        if (value.isEmpty()) return null;
        int scheme = value.indexOf("://");
        if (scheme >= 0) value = value.substring(scheme + 3);
        int slash = value.indexOf('/');
        if (slash >= 0) value = value.substring(0, slash);
        int colon = value.indexOf(':');
        if (colon >= 0) value = value.substring(0, colon);
        if (value.startsWith("www.")) value = value.substring(4);
        return value.isEmpty() ? null : value;
    }

    public boolean contains(String id) { return ids.contains(id); }

    public Set<String> ids() { return Collections.unmodifiableSet(ids); }

    public int size() { return ids.size(); }

    public int migratedCount() { return migrated; }

    public int reviewCount() { return review; }

    /**
     * Unregisters every removed source. A parser registered under a legacy id keeps the old id, so
     * entries are also matched by host; only generated parser ids take part in that pass, which
     * keeps a hand-declared source with a live domain untouched.
     */
    public int prune(SourceRegistry registry) {
        int n = 0;
        for (String id : ids) {
            if (registry.unregister(id)) n++;
        }
        if (!hosts.isEmpty()) {
            List<SourceInfo> current = registry.getInfos();
            for (SourceInfo info : current) {
                if (info == null || !info.id.startsWith("yomi_")) continue;
                String host = host(info.baseUrl);
                if (host != null && hosts.contains(host) && registry.unregister(info.id)) n++;
            }
        }
        if (n > 0) Log.i(TAG, "Removed " + n + " unavailable sources from the catalogue");
        return n;
    }
}
