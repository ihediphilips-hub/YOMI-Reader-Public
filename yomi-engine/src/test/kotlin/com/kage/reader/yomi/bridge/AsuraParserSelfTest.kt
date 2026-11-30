package com.kage.reader.yomi.bridge

import com.kage.reader.yomi.parsers.model.MangaListFilter
import com.kage.reader.yomi.parsers.model.SortOrder
import kotlinx.coroutines.runBlocking
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import java.io.File
import java.util.concurrent.atomic.AtomicInteger

/** Offline regression for Asura's current JSON catalogue, Astro details/chapters and tiled reader pages. */
object AsuraParserSelfTest {
    @JvmStatic
    fun main(args: Array<String>) {
        var checks = 0
        fun verify(ok: Boolean, label: String) {
            checks++
            if (!ok) throw AssertionError(label)
        }

        val root = File(args.firstOrNull() ?: "build/asura-selftest")
        root.deleteRecursively()
        val engine = YomiEngine(root, YomiEngineSelfTest.platform)
        val apiCalls = AtomicInteger()
        val searchSeen = AtomicInteger()
        engine.context.httpClient = engine.context.httpClient.newBuilder().addInterceptor { chain ->
            val request = chain.request()
            val path = request.url.encodedPath
            val body = when {
                request.url.host == "api.asurascans.com" && path == "/api/series" -> {
                    apiCalls.incrementAndGet()
                    if (request.url.queryParameter("search") != null) searchSeen.incrementAndGet()
                    """{"data":[{"public_url":"/comics/fixture-random","slug":"fixture","title":"Asura Fixture","coverUrl":"https://cdn.asurascans.com/cover.webp"}],"meta":{"has_more":false}}"""
                }
                request.url.host == "asurascans.com" && path == "/comics/fixture-random" -> """
                    <html><body>
                    <div props='{"title":"Asura Fixture","description":"A fixture description","coverUrl":"https://cdn.asurascans.com/cover.webp","rating":8.9,"author":"Fixture Author","artist":"Fixture Artist","alternativeTitles":"Alt One • Alt Two","genres":[{"name":"Action","slug":"action"}],"status":"ongoing"}'></div>
                    <div props='{"chapters":[{"number":1,"title":"First Chapter","created_at":"2026-11-29T00:00:00Z","is_premium":false},{"number":2,"title":"Locked Chapter","is_premium":true}]}'></div>
                    </body></html>
                """.trimIndent()
                request.url.host == "asurascans.com" && path == "/comics/fixture-random/chapter/1" -> """
                    <html><body>
                    <div props='{"pages":[{"url":"https://cdn.asurascans.com/chapter-1.webp","tiles":[1,0,3,2],"tile_cols":2,"tile_rows":2}]}'></div>
                    </body></html>
                """.trimIndent()
                else -> throw java.io.IOException("Unexpected Asura fixture request: ${request.url}")
            }
            Response.Builder()
                .request(request)
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .header("Content-Type", if (request.url.host == "api.asurascans.com") "application/json" else "text/html; charset=utf-8")
                .body(body.toResponseBody((if (request.url.host == "api.asurascans.com") "application/json" else "text/html; charset=utf-8").toMediaType()))
                .build()
        }.build()

        val parser = engine.parser("ASURASCANS")
        val listing = runBlocking { parser.getList(0, SortOrder.POPULARITY, MangaListFilter.EMPTY) }
        verify(listing.size == 1 && listing.single().title == "Asura Fixture", "JSON API catalogue maps a manga entry")
        verify(listing.single().url == "/comics/fixture-random", "public_url is retained as the series route")
        runBlocking { parser.getList(0, SortOrder.POPULARITY, MangaListFilter(query = "Asura")) }
        verify(apiCalls.get() == 2 && searchSeen.get() == 1, "search query is sent to the API")

        val details = runBlocking { parser.getDetails(listing.single()) }
        verify(details.title == "Asura Fixture", "Astro details title extracted")
        verify(details.description == "A fixture description", "HTML description is normalized to text")
        verify(kotlin.math.abs(details.rating - 0.89f) < 0.001f, "site rating is normalized to the parser's 0..1 scale")
        verify(details.chapters?.size == 1, "premium chapter is excluded from public chapter list")
        val chapter = details.chapters!!.single()
        verify(chapter.url == "/comics/fixture-random/chapter/1", "chapter route uses the current comics reader path")

        val pages = runBlocking { parser.getPages(chapter) }
        verify(pages.size == 1, "Astro reader page list extracted")
        val pageUrl = runBlocking { parser.getPageUrl(pages.single()) }
        val tileLayout = parseAsuraTileLayout(pageUrl)
        verify(tileLayout != null && tileLayout.columns == 2 && tileLayout.rows == 2,
            "tile metadata survives URL resolution")
        verify(tileLayout!!.tiles == listOf(1, 0, 3, 2), "tile order is preserved for image reconstruction")
        verify(parseAsuraTileLayout("https://cdn.asurascans.com/plain.webp") == null,
            "ordinary image URLs are not transformed")

        println("AsuraParserSelfTest: $checks checks, 0 failures")
    }
}
