package com.kage.reader.sources;

import com.google.gson.Gson;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

/** No catch-all theme assignment: every production route needs an audited profile. */
public final class ConnectorFactory {
    private ConnectorFactory() {}
    public static Map<String, ConnectorProfile> profiles() {
        InputStream in = ConnectorFactory.class.getResourceAsStream("/connector-profiles.json");
        if (in == null) throw new IllegalStateException("Missing connector profiles");
        try (InputStreamReader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
            ConnectorProfile[] all = new Gson().fromJson(reader, ConnectorProfile[].class);
            Map<String, ConnectorProfile> out = new LinkedHashMap<>();
            for (ConnectorProfile p : all) {
                if (out.put(p.sourceId, p) != null) throw new IllegalStateException("Duplicate profile");
            }
            return out;
        } catch (java.io.IOException e) { throw new IllegalStateException("Cannot load profiles", e); }
    }
    public static MangaSource create(SourceInfo info, HttpClient http, ConnectorProfile p) {
        if (p == null || info.unsupported) return null;
        switch (p.type) {
            case "mangadex": return new MangaDexSource(info,http,p);
            case "dynasty": return new DynastyScansSource(info,http,p);
            case "toongod": return new ToonGodSource(info,http,p);
            case "madara": return new ProfiledMadaraSource(info, http, p);
            case "mangapill": return new MangaPillSource(info, http, p);
            case "tcb": return new TcbSource(info, http, p);
            case "mangadventure": return new MangAdventureSource(info, http, p);
            case "mangastream": return new MangaStreamSource(info, http, p);
            case "mgeko": return new MgekoSource(info, http, p);
            case "webtoon": return new WebtoonSource(info, http, p);
            default: throw new IllegalArgumentException("Unknown connector type for " + info.id);
        }
    }
}
