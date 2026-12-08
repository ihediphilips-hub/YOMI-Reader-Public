package com.kage.reader.extensions

import com.kage.reader.sources.CancellationToken
import com.kage.reader.sources.SourceException
import eu.kanade.tachiyomi.network.HttpException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.io.IOException
import java.io.InterruptedIOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.locks.ReentrantLock

/**
 * Runs one extension operation the way a user's Retry does: bounded retries for transient
 * failures only, plus one call at a time per plugin instance.
 *
 * KeiSource plugins rate-limit per host and keep mutable per-instance state (base URL
 * discovery, WebView token caches). Firing details, chapters and pages together makes the
 * later call lose that race and surface as a spurious failure, so calls are serialised.
 * Queued work never consumes a retry budget.
 */
class ExtensionCallRunner private constructor(private val sourceKey: String) {

    enum class Operation(val attempts: Int, val timeoutMillis: Long) {
        CATALOGUE(3, 90_000L),
        DETAILS(3, 120_000L),
        CHAPTERS(3, 120_000L),
        // AllManga resolves its page list through the site's WebView app, which is slow on
        // a weak connection and used to be cut off by the old shared two-minute limit.
        PAGES(4, 240_000L),
        IMAGE(3, 120_000L),
    }

    private val gate = ReentrantLock(true)

    fun <T> run(token: CancellationToken, operation: Operation, work: suspend () -> T): T {
        var attempt = 0
        while (true) {
            attempt++
            token.throwIfCancelled()
            acquire(token)
            try {
                return execute(token, operation, work)
            } catch (fault: Fault) {
                if (!fault.retryable || attempt >= operation.attempts || token.isCancelled()) throw fault.failure
                if (gate.isHeldByCurrentThread) gate.unlock()
                pause(attempt, fault.retryAfterMillis, token)
            } finally {
                if (gate.isHeldByCurrentThread) gate.unlock()
            }
        }
    }

    private fun acquire(token: CancellationToken) {
        while (!gate.tryLock(200, TimeUnit.MILLISECONDS)) token.throwIfCancelled()
    }

    private fun pause(attempt: Int, retryAfterMillis: Long?, token: CancellationToken) {
        val backoff = retryAfterMillis ?: (400L shl (attempt - 1)).coerceAtMost(5_000L)
        val jitter = (0L..250L).random()
        var waited = 0L
        val total = backoff + jitter
        while (waited < total) {
            token.throwIfCancelled()
            Thread.sleep(50)
            waited += 50
        }
    }

    private fun <T> execute(token: CancellationToken, operation: Operation, work: suspend () -> T): T {
        val job = Job()
        val cancel = Runnable { job.cancel() }
        token.onCancel(cancel)
        try {
            return runBlocking(job) { withTimeout(operation.timeoutMillis) { work() } }
        } catch (e: TimeoutCancellationException) {
            throw Fault(SourceException.timeout(e), retryable = true)
        } catch (e: CancellationException) {
            if (token.isCancelled()) throw SourceException.cancelled()
            throw Fault(SourceException.network("Extension request interrupted", e), retryable = true)
        } catch (e: SourceException) {
            throw Fault(e, retryable = false)
        } catch (e: HttpException) {
            throw Fault(
                SourceException.http(e.code, e.captcha),
                retryable = e.code == 408 || e.code == 425 || e.code == 429 || e.code >= 500,
                retryAfterMillis = retryAfterFor(e.code),
            )
        } catch (e: LinkageError) {
            throw Fault(runtimeUnavailable(e), retryable = false)
        } catch (e: OutOfMemoryError) {
            throw Fault(SourceException.format("Not enough memory for this extension request"), retryable = false)
        } catch (e: Exception) {
            val causes = generateSequence<Throwable>(e) { it.cause }.take(12).toList()
            val missingRuntime = causes.any {
                it is LinkageError ||
                    (it is IllegalStateException && it.message?.contains("must be present in default client") == true)
            }
            if (missingRuntime) throw Fault(runtimeUnavailable(e), retryable = false)
            if (causes.any { it is OutOfMemoryError }) {
                throw Fault(SourceException.format("Not enough memory for this extension request"), retryable = false)
            }
            throw Fault(
                SourceException.network(e.message ?: "Extension request failed", e),
                retryable = causes.any { it is IOException || it is InterruptedIOException },
            )
        } finally {
            token.removeHook(cancel)
            job.cancel()
        }
    }

    private fun runtimeUnavailable(cause: Throwable) =
        SourceException(SourceException.Kind.UNSUPPORTED, "Extension runtime unavailable; update Yomi", 0, false, cause)

    /** A short pause for an explicitly busy server; never used to bypass an access challenge. */
    private fun retryAfterFor(code: Int): Long? = if (code == 429 || code == 503) 1_500L else null

    private class Fault(
        val failure: SourceException,
        val retryable: Boolean,
        val retryAfterMillis: Long? = null,
    ) : Exception(failure.message)

    companion object {
        /** One runner per source identity, shared by catalogue, details, chapters, pages and images. */
        fun forSource(sourceId: String): ExtensionCallRunner =
            runners.computeIfAbsent(sourceId) { ExtensionCallRunner(it) }

        private val runners = ConcurrentHashMap<String, ExtensionCallRunner>()
    }
}
