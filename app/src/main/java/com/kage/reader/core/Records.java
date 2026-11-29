package com.kage.reader.core;

import com.kage.reader.database.MangaRecord;
import com.kage.reader.sources.MangaDetails;
import com.kage.reader.sources.MangaEntry;

/** Conversions between source models and stored records. */
public final class Records {
    private Records() {}

    public static MangaEntry entryOf(MangaRecord r) {
        return new MangaEntry(r.sourceId, r.sourceMangaId, r.title, r.coverUrl);
    }

    public static MangaRecord recordOf(MangaEntry e, MangaDetails d) {
        MangaRecord r = new MangaRecord(e.sourceId, e.id, e.title);
        r.coverUrl = e.coverUrl;
        if (d != null) {
            if (d.title != null && !d.title.isEmpty()) r.title = d.title;
            if (d.coverUrl != null) r.coverUrl = d.coverUrl;
            r.description = d.description;
            r.author = d.author;
            r.artist = d.artist;
            r.status = d.status.name();
            r.genres = MangaRecord.joinGenres(d.genres);
        }
        return r;
    }
}
