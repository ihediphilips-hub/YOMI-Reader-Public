package com.kage.reader.extensions

import com.kage.reader.sources.CancellationToken
import com.kage.reader.sources.SourceException
import eu.kanade.tachiyomi.network.HttpException
import org.junit.Assert.*
import org.junit.Test
import java.io.IOException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.atomic.AtomicInteger

/** Automatic recovery must behave like the manual Retry button, and only for transient faults. */
class ExtensionCallRunnerTest {

    private val op = ExtensionCallRunner.Operation.CATALOGUE

    @Test fun droppedConnectionsAreRetriedThenSucceed() {
        val runner = ExtensionCallRunner.forSource("retry-transient")
        val calls = AtomicInteger()
        val value = runner.run(CancellationToken(), op) {
            if (calls.incrementAndGet() < 3) throw IOException("Connection reset by peer")
            "catalogue"
        }
        assertEquals("catalogue", value)
        assertEquals(3, calls.get())
    }

    @Test fun accessDeniedIsReportedOnceWithoutRetrying() {
        val runner = ExtensionCallRunner.forSource("retry-403")
        val calls = AtomicInteger()
        try {
            runner.run(CancellationToken(), op) { calls.incrementAndGet(); throw HttpException(403) }
            fail("403 must not become a success")
        } catch (e: SourceException) {
            assertEquals(SourceException.Kind.ACCESS_RESTRICTED, e.kind)
            assertFalse(e.captcha)
            assertEquals(1, calls.get())
        }
    }

    @Test fun serverAndRateLimitResponsesAreRetried() {
        for (code in listOf(500, 503, 429)) {
            val runner = ExtensionCallRunner.forSource("retry-$code")
            val calls = AtomicInteger()
            val value = runner.run(CancellationToken(), op) {
                if (calls.incrementAndGet() == 1) throw HttpException(code)
                "ok-$code"
            }
            assertEquals("ok-$code", value)
            assertEquals(2, calls.get())
        }
    }

    @Test fun parseFailuresAreNotRetried() {
        val runner = ExtensionCallRunner.forSource("retry-parse")
        val calls = AtomicInteger()
        try {
            runner.run(CancellationToken(), op) { calls.incrementAndGet(); throw IllegalStateException("selector missing") }
            fail()
        } catch (e: SourceException) {
            assertEquals(SourceException.Kind.NETWORK, e.kind)
            assertEquals(1, calls.get())
        }
    }

    @Test fun oneCallPerPluginSoRateLimitsAndLazyStateAreNotRaced() {
        val runner = ExtensionCallRunner.forSource("serialised")
        val inside = AtomicInteger()
        val peak = AtomicInteger()
        val done = CountDownLatch(2)
        repeat(2) {
            Thread {
                try {
                    runner.run(CancellationToken(), op) {
                        peak.updateAndGet { maxOf(it, inside.incrementAndGet()) }
                        Thread.sleep(250)
                        inside.decrementAndGet()
                    }
                } catch (_: Exception) {
                } finally {
                    done.countDown()
                }
            }.start()
        }
        assertTrue(done.await(20, java.util.concurrent.TimeUnit.SECONDS))
        assertEquals(1, peak.get())
    }

    @Test fun cancellingAlwaysStopsFurtherAttempts() {
        val runner = ExtensionCallRunner.forSource("retry-cancel")
        val calls = AtomicInteger()
        val token = CancellationToken()
        Thread { Thread.sleep(120); token.cancel() }.start()
        try {
            runner.run(token, op) {
                calls.incrementAndGet()
                throw IOException("timeout")
            }
            fail()
        } catch (e: SourceException) {
            assertEquals(SourceException.Kind.CANCELLED, e.kind)
            assertEquals(1, calls.get())
        }
    }
}
