package com.kage.reader.sources;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Contract for an independent source connector. A connector implements only the
 * operations it really supports and declares them in {@link SourceInfo#capabilities}.
 * All methods block and must be called off the UI thread.
 */
public interface MangaSource {

    SourceInfo getInfo();

    default PageResult<MangaEntry> getPopular(int page, CancellationToken token) throws SourceException {
        throw SourceException.unsupported("popular catalogue");
    }

    default PageResult<MangaEntry> getLatest(int page, CancellationToken token) throws SourceException {
        throw SourceException.unsupported("latest catalogue");
    }

    default PageResult<MangaEntry> search(String query, int page, CancellationToken token) throws SourceException {
        throw SourceException.unsupported("search");
    }

    default MangaDetails getDetails(String mangaId, CancellationToken token) throws SourceException {
        throw SourceException.unsupported("details");
    }

    default List<CatalogueOption> getCatalogueOptions(CancellationToken token) throws SourceException {
        return Collections.emptyList();
    }
    default PageResult<MangaEntry> browseOption(String optionUrl,int page,CancellationToken token) throws SourceException {
        throw SourceException.unsupported("catalogue option");
    }

    /** Chapters in the order given by {@link SourceInfo#chapterOrder}. */
    default List<ChapterEntry> getChapters(String mangaId, CancellationToken token) throws SourceException {
        throw SourceException.unsupported("chapter list");
    }

    /** Image URLs of a chapter in reading order. */
    default List<String> getPages(String mangaId, String chapterId, CancellationToken token) throws SourceException {
        throw SourceException.unsupported("chapter pages");
    }

    /** Extra headers (e.g. Referer) to send when downloading cover and page images. */
    default Map<String, String> getImageHeaders() {
        SourceInfo info = getInfo();
        if (info == null || info.baseUrl.isEmpty()) return Collections.emptyMap();
        Map<String, String> headers = new HashMap<>();
        headers.put("Referer", info.baseUrl);
        return headers;
    }
}
