package com.kage.reader.sources;

import java.util.List;
import java.util.Map;

/** Platform bridge. Cookie values must never be logged or exposed as diagnostics. */
public interface WebsiteSession {
    String userAgent();
    String cookies(String url);
    void receiveCookies(String url, Map<String,List<String>> headers);
    /** Non-secret cache generation, including profile identity. */
    String cachePartition(String url);
    /** Associate a source-owned CDN/image host with the same browser cookie session. */
    default void registerSourceHost(String sourceId, String url) { }
    /** Called on a worker, never the UI thread. False means cancelled/unsupported/denied. */
    boolean verify(String url, Map<String,String> headers, CancellationToken token) throws SourceException;
}
