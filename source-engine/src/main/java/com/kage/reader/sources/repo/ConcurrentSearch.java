package com.kage.reader.sources.repo;

import com.kage.reader.sources.CancellationToken;
import com.kage.reader.sources.MangaEntry;
import com.kage.reader.sources.MangaSource;
import com.kage.reader.sources.PageResult;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Searches many sources at once with a fixed number of parallel workers. Each source succeeds or
 * fails on its own; one failing source never stops the others. Listener methods are called from
 * worker threads (the UI posts them to the main thread).
 */
public final class ConcurrentSearch {
    public interface Listener {
        void onSourceStarted(MangaSource source);
        void onSourceResult(MangaSource source, List<MangaEntry> items);
        void onSourceError(MangaSource source, Exception error);
        /** Called once after every source finished. Not called after {@link #cancel()}. */
        void onFinished(int succeeded, int failed, boolean cancelled);
    }

    private final AtomicBoolean cancelled = new AtomicBoolean();
    private final CancellationToken token = new CancellationToken();
    private ExecutorService pool;
    private final java.util.Timer timer = new java.util.Timer("search-timeout", true);
    /** A source that has not answered after this long is given up on (reported as failed). */
    public static final long SOURCE_TIMEOUT_MS = 12000L;

    public void start(final List<MangaSource> sources, final String query, int concurrency, final Listener listener) {
        final int workers = Math.max(1, Math.min(concurrency, 16));
        final AtomicInteger ok = new AtomicInteger();
        final AtomicInteger failed = new AtomicInteger();
        final AtomicInteger left = new AtomicInteger(sources.size());
        if (sources.isEmpty()) {
            listener.onFinished(0, 0, false);
            return;
        }
        pool = Executors.newFixedThreadPool(Math.min(workers, sources.size()));
        for (final MangaSource s : sources) {
            pool.execute(new Runnable() {
                @Override
                public void run() {
                    try {
                        if (!cancelled.get()) {
                            listener.onSourceStarted(s);
                            try {
                                final CancellationToken mine = new CancellationToken();
                                token.onCancel(new Runnable() { @Override public void run() { mine.cancel(); } });
                                java.util.TimerTask limit = new java.util.TimerTask() {
                                    @Override public void run() { mine.cancel(); }
                                };
                                try {
                                    timer.schedule(limit, SOURCE_TIMEOUT_MS);
                                } catch (IllegalStateException ignored) { }
                                PageResult<MangaEntry> r;
                                try {
                                    r = s.search(query, 1, mine);
                                } finally {
                                    limit.cancel();
                                }
                                if (!cancelled.get()) {
                                    listener.onSourceResult(s, r == null ? java.util.Collections.<MangaEntry>emptyList() : r.items);
                                    ok.incrementAndGet();
                                }
                            } catch (Exception e) {
                                if (!cancelled.get()) {
                                    failed.incrementAndGet();
                                    listener.onSourceError(s, e);
                                }
                            } catch (Throwable t) {
                                if (!cancelled.get()) {
                                    failed.incrementAndGet();
                                    listener.onSourceError(s, new Exception(t));
                                }
                            }
                        }
                    } finally {
                        if (left.decrementAndGet() == 0) {
                            pool.shutdown();
                            timer.cancel();
                            listener.onFinished(ok.get(), failed.get(), cancelled.get());
                        }
                    }
                }
            });
        }
    }

    public void cancel() {
        cancelled.set(true);
        token.cancel();
        timer.cancel();
        if (pool != null) pool.shutdownNow();
    }
}
