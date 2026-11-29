package com.kage.reader.database;

import java.util.ArrayList;
import java.util.List;

/** A manga stored locally. Unique per (sourceId, sourceMangaId). */
public final class MangaRecord {
    public long id;
    public String sourceId;
    public String sourceMangaId;
    public String title;
    public String coverUrl;
    public String description;
    public String status;
    public String author;
    public String artist;
    /** Genres joined with newline characters. */
    public String genres;

    public MangaRecord(String sourceId, String sourceMangaId, String title) {
        this.sourceId = sourceId;
        this.sourceMangaId = sourceMangaId;
        this.title = title;
    }

    public static String joinGenres(List<String> list) {
        if (list == null || list.isEmpty()) return null;
        StringBuilder sb = new StringBuilder();
        for (String g : list) {
            if (g == null || g.trim().isEmpty()) continue;
            if (sb.length() > 0) sb.append('\n');
            sb.append(g.trim());
        }
        return sb.length() == 0 ? null : sb.toString();
    }

    public List<String> genreList() {
        List<String> out = new ArrayList<>();
        if (genres != null) {
            for (String g : genres.split("\n")) {
                if (!g.isEmpty()) out.add(g);
            }
        }
        return out;
    }
}
