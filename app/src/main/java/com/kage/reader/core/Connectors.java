package com.kage.reader.core;
import com.kage.reader.sources.*;
import java.util.Map;
/** Only explicitly researched profiles are registered. Homepage theme evidence is insufficient. */
public final class Connectors {
    private Connectors() {}
    public static void registerAll(SourceRegistry registry, HttpClient http) {
        Map<String, ConnectorProfile> profiles = ConnectorFactory.profiles();
        for (SourceInfo info : registry.getInfos()) {
            ConnectorProfile p = profiles.get(info.id);
            if (p == null || info.unsupported || !p.type.equals(info.engine)) continue;
            // A parser/profile is not proof that the complete public reading workflow works.
            if (!info.verified || !"WORKING".equalsIgnoreCase(info.researchStatus)) continue;
            MangaSource source = ConnectorFactory.create(info, http, p);
            if (source != null) registry.registerConnector(source);
        }
    }
}
