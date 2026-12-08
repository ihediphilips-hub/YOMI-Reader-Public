package com.kage.reader.extensions

import android.app.Application
import eu.kanade.tachiyomi.network.*
import kotlinx.serialization.json.Json
import okhttp3.*
import okhttp3.brotli.Brotli
import okhttp3.brotli.BrotliInterceptor
import okhttp3.zstd.Zstd
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okio.Buffer
import org.junit.Assert.*
import org.junit.Test
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.net.InetAddress
import java.util.Base64
import org.jsoup.Jsoup
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPOutputStream

/** Contract from the shipped AchyManga API-1.6 APK, not a device execution test. */
class HostNetworkContractTest {
    private fun checkKeiClient(client: OkHttpClient) {
        val names = client.interceptors.map { it.javaClass.simpleName }
        for (required in listOf("UncaughtExceptionInterceptor", "UserAgentInterceptor", "CloudflareInterceptor")) {
            check(required in names) { "$required must be present in default client" }
        }
        check(client.networkInterceptors.none { it is BrotliInterceptor || it.javaClass.simpleName == "IgnoreGzipInterceptor" })
    }
    @Test fun previousBareClientFailsBeforeAnyHttpRequest() {
        try { checkKeiClient(OkHttpClient()); fail("Old host must fail the extension's contract") }
        catch (e: IllegalStateException) { assertEquals("UncaughtExceptionInterceptor must be present in default client", e.message) }
    }
    @Test fun hostProvidesRequiredClientAndCompressionTypes() {
        val helper = NetworkHelper(Application())
        checkKeiClient(helper.client)
        assertSame(helper.client, helper.cloudflareClient)
        val rebuilt = helper.client.newBuilder().addInterceptor(CompressionInterceptor(Gzip, Brotli, Zstd)).build()
        assertEquals(4, rebuilt.interceptors.size)
        assertTrue(helper.defaultUserAgentProvider().isNotBlank())
    }
    @Test fun applicationAndJsonRegisteredByTheirExactRequestedTypes() {
        val app = Application()
        ExtensionEnvironment.initialize(app)
        assertSame(app, Injekt.get<Application>())
        assertNotNull(Injekt.get<NetworkHelper>())
        assertTrue(Injekt.get<Json>().configuration.ignoreUnknownKeys)
    }
    @Test fun defaultsDoNotOverwriteSourceUserAgentAndCompressionDecodes() {
        val server = MockWebServer()
        server.start(InetAddress.getByName("127.0.0.1"), 0)
        try {
            val helper = NetworkHelper(Application())
            val client = helper.client.newBuilder().addInterceptor(CompressionInterceptor(Gzip, Brotli, Zstd)).build()
            val plain = "Catalogue response"
            val output = ByteArrayOutputStream()
            GZIPOutputStream(output).use { it.write(plain.toByteArray()) }
            server.enqueue(MockResponse().setHeader("Content-Encoding", "gzip").setBody(Buffer().write(output.toByteArray())))
            client.newCall(Request.Builder().url(server.url("/catalogo")).build()).execute().use { assertEquals(plain, it.body.string()) }
            val first = server.takeRequest()
            assertEquals(helper.defaultUserAgentProvider(), first.getHeader("User-Agent"))
            assertTrue(first.getHeader("Accept-Encoding")!!.contains("br"))
            assertTrue(first.getHeader("Accept-Encoding")!!.contains("zstd"))
            server.enqueue(MockResponse().setBody("source headers retained"))
            client.newCall(Request.Builder().url(server.url("/next")).header("User-Agent", "Source-provided-UA").build()).execute().close()
            assertEquals("Source-provided-UA", server.takeRequest().getHeader("User-Agent"))
        } finally { server.shutdown() }
    }
    @Test fun brotliResponseDecodedAndKeiCatalogueSelectorsReturnTitles() {
        val server = MockWebServer()
        server.start(InetAddress.getByName("127.0.0.1"), 0)
        try {
            val client = NetworkHelper(Application()).client.newBuilder().addInterceptor(CompressionInterceptor(Gzip, Brotli, Zstd)).build()
            server.enqueue(MockResponse().setHeader("Content-Encoding", "br").setBody(Buffer().write(Base64.getDecoder().decode("GxEA+CVByuqqEE/qDY2c6AE="))))
            client.newCall(Request.Builder().url(server.url("/compressed")).build()).execute().use { assertEquals("Catalogue response", it.body.string()) }
            for ((lang, expected) in listOf("es" to 13, "en" to 3)) {
                val html = javaClass.getResource("/achymanga/popular-$lang.html")!!.readText()
                server.enqueue(MockResponse().setHeader("Content-Type", "text/html").setBody(html))
                client.newCall(Request.Builder().url(server.url("/catalogo?idioma=$lang")).build()).execute().use {
                    val cards = Jsoup.parse(it.body.string()).select("a[data-series-card]")
                        .filter { card -> card.attr("data-tipo") != "novela" && card.attr("data-idioma") == lang }
                    assertEquals(expected, cards.size)
                    assertTrue(cards.all { card -> card.attr("data-title").isNotBlank() && card.attr("href").isNotBlank() })
                }
            }
        } finally { server.shutdown() }
    }
    @Test fun challengeNeverReturnedAsSuccessfulCatalogueAndServerErrorsPreserved() {
        val server = MockWebServer()
        server.start(InetAddress.getByName("127.0.0.1"), 0)
        try {
            val client = NetworkHelper(Application()).client
            server.enqueue(MockResponse().setHeader("cf-mitigated", "challenge").setBody("not a catalogue"))
            try { client.newCall(Request.Builder().url(server.url("/challenge")).build()).execute().close(); fail() }
            catch (e: HttpException) { assertEquals(403, e.code); assertTrue(e.captcha) }
            server.enqueue(MockResponse().setResponseCode(503))
            client.newCall(Request.Builder().url(server.url("/unavailable")).build()).execute().use { assertEquals(503, it.code) }
        } finally { server.shutdown() }
    }
}
