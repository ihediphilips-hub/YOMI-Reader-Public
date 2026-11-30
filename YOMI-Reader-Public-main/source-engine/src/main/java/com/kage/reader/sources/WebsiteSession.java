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
    /**
     * HTML of this exact page as the verification browser legitimately received it after the reader
     * cleared the site's own challenge, or null when there is none. Some sites bind their clearance
     * to the browser's TLS/HTTP2 fingerprint, so the page the reader already saw can still be blocked
     * for the app's own socket. Serving that page is not a challenge bypass: it is the same document,
     * fetched after the reader completed the check, and it is only used when the native request is
     * still challenged.
     */
    default String browserHtml(String url) { return null; }
    /**
     * True once this source proved that the app's own socket is refused even after the reader cleared
     * the check in the browser. Such a source is served from the browser instead of retrying a socket
     * that will keep being challenged.
     */
    default boolean prefersBrowser(String url) { return false; }
    /** Records that this source had to be served from the browser page for this URL. */
    default void markBrowserServed(String url) { }
    /**
     * The source answered with a challenge again after a browser verification: forget the
     * "already verified" state so the next attempt may ask the reader to verify again instead of
     * failing permanently.
     */
    default void clearanceRejected(String url) { }
}
