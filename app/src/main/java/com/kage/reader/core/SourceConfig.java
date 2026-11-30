package com.kage.reader.core;

import android.content.Context;

import com.kage.reader.sources.Capability;
import com.kage.reader.sources.ChapterOrder;
import com.kage.reader.sources.SourceInfo;
import com.kage.reader.sources.SourceRegistry;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.Locale;

/**
 * Loads declared sources from assets/sources.json. Entries here are only declarations:
 * a source is "working" only when a connector for its id is registered in {@link Connectors}.
 */
public final class SourceConfig {
    private SourceConfig() {}

    public static void load(Context context, SourceRegistry registry) {
        try {
            String json = readAsset(context, "sources.json");
            JSONObject root = new JSONObject(json);
            JSONArray array = root.optJSONArray("sources");
            if (array == null) return;
            for (int i = 0; i < array.length(); i++) {
                JSONObject o = array.optJSONObject(i);
                if (o == null) {
                    registry.addProblem("sources.json entry #" + i + " is not an object");
                    continue;
                }
                String id = o.optString("id", "").trim();
                String name = o.optString("name", "").trim();
                if (id.isEmpty() || name.isEmpty()) {
                    registry.addProblem("sources.json entry #" + i + " needs id and name");
                    continue;
                }
                SourceInfo.Builder b = new SourceInfo.Builder(id, name)
                        .baseUrl(o.optString("baseUrl", ""))
                        .language(o.optString("language", ""))
                        .logoAsset(o.optString("logo", ""))
                        .contentType(o.optString("contentType", ""))
                        .attribution(o.optString("attribution", ""))
                        .connectorVersion(o.optInt("connectorVersion", 0))
                        .unsupported(o.optBoolean("unsupported", false))
                        .note(o.optString("note", ""))
                        .engine(o.optString("engine", ""))
                        .verified(o.optBoolean("verified", false))
                        .deviceVerified(o.optBoolean("deviceVerified", false))
                        .researchStatus(o.optString("researchStatus", "NOT_YET_RESEARCHED"))
                        .researchNote(o.optString("researchNote", ""));
                if ("OLDEST_FIRST".equalsIgnoreCase(o.optString("chapterOrder", ""))) {
                    b.chapterOrder(ChapterOrder.OLDEST_FIRST);
                }
                JSONArray caps = o.optJSONArray("capabilities");
                if (caps != null) {
                    for (int k = 0; k < caps.length(); k++) {
                        String cap = caps.optString(k, "");
                        try {
                            b.capability(Capability.valueOf(cap.trim().toUpperCase(Locale.ROOT)));
                        } catch (IllegalArgumentException e) {
                            registry.addProblem("Unknown capability '" + cap + "' for source " + id);
                        }
                    }
                }
                registry.addInfo(b.build());
            }
        } catch (Exception e) {
            registry.addProblem("Could not read sources.json: " + e.getMessage());
        }
    }

    private static String readAsset(Context context, String name) throws Exception {
        InputStream in = context.getAssets().open(name);
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
            return new String(out.toByteArray(), "UTF-8");
        } finally {
            in.close();
        }
    }
}
