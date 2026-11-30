package com.kage.reader.yomi.bridge

import com.kage.reader.sources.CancellationToken
import com.kage.reader.sources.SourceInfo
import com.kage.reader.sources.SourceRegistry
import com.kage.reader.yomi.parsers.bitmap.Bitmap
import com.kage.reader.yomi.parsers.bitmap.Rect
import com.kage.reader.yomi.parsers.config.MangaSourceConfig
import com.kage.reader.yomi.parsers.model.ContentType
import com.kage.reader.yomi.parsers.model.MangaListFilter
import com.kage.reader.yomi.parsers.model.MangaSource as ParserSource
import com.kage.reader.yomi.parsers.model.MangaState
import com.kage.reader.yomi.parsers.model.MangaTag
import com.kage.reader.yomi.parsers.model.SortOrder
import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import java.awt.Color
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO
import kotlinx.coroutines.runBlocking
import okhttp3.Protocol
import java.io.File
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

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
        val platform = TileTestPlatform()
        val engine = YomiEngine(root, platform)
        val apiCalls = AtomicInteger()
        val searchSeen = AtomicInteger()
        val lastListUrl = AtomicReference<HttpUrl>()
        engine.context.httpClient = engine.context.httpClient.newBuilder().addInterceptor { chain ->
            val request = chain.request()
            val path = request.url.encodedPath
            val (body, contentType) = when {
                request.url.host == "api.asurascans.com" && path == "/api/series" -> {
                    apiCalls.incrementAndGet()
                    lastListUrl.set(request.url)
                    if (request.url.queryParameter("search") != null) searchSeen.incrementAndGet()
                    """{"data":[{"public_url":"/comics/fixture-random","slug":"fixture","title":"Asura Fixture","coverUrl":"https://cdn.asurascans.com/cover.webp"}],"meta":{"has_more":false}}""" to "application/json"
                }
                request.url.host == "asurascans.com" && path == "/comics/fixture-random" -> """
                    <html><body>
                    <div props='{"title":"Asura Fixture","description":"A fixture description","coverUrl":"https://cdn.asurascans.com/cover.webp","rating":8.9,"author":"Fixture Author","artist":"Fixture Artist","alternativeTitles":"Alt One • Alt Two","genres":[{"name":"Action","slug":"action"}],"status":"ongoing"}'></div>
                    <div props='{"chapters":[{"number":1,"title":"First Chapter","created_at":"2026-11-29T00:00:00Z","is_premium":false},{"number":2,"title":"Locked Chapter","is_premium":true}]}'></div>
                    </body></html>
                """.trimIndent() to "text/html; charset=utf-8"
                request.url.host == "asurascans.com" && path == "/comics/fixture-random/chapter/1" -> """
                    <html><body>
                    <div props='{"pages":[{"url":"https://cdn.asurascans.com/chapter-1.webp","tiles":[1,0,3,2],"tile_cols":2,"tile_rows":2}]}'></div>
                    </body></html>
                """.trimIndent() to "text/html; charset=utf-8"
                request.url.host == "cdn.asurascans.com" && path == "/chapter-1.webp" -> pngFixture() to "image/png"
                else -> throw java.io.IOException("Unexpected Asura fixture request: ${request.url}")
            }
            val responseBody = if (body is ByteArray) body.toResponseBody(contentType.toMediaType())
                else (body as String).toResponseBody(contentType.toMediaType())
            Response.Builder()
                .request(request)
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .header("Content-Type", contentType)
                .body(responseBody)
                .build()
        }.build()

        val registry = SourceRegistry()
        registry.addInfo(SourceInfo.Builder("asura", "Asura Scans").baseUrl("https://asurascans.com").build())
        engine.register(registry)
        verify(registry.getConnector("asura") is YomiSource, "Asura parser is attached to the declared source ID")
        val parser = engine.parser("ASURASCANS")
        val listing = runBlocking { parser.getList(0, SortOrder.POPULARITY, MangaListFilter.EMPTY) }
        verify(listing.size == 1 && listing.single().title == "Asura Fixture", "JSON API catalogue maps a manga entry")
        verify(listing.single().url == "/comics/fixture-random", "public_url is retained as the series route")
        runBlocking { parser.getList(0, SortOrder.POPULARITY, MangaListFilter(query = "Asura")) }
        verify(apiCalls.get() == 2 && searchSeen.get() == 1, "search query is sent to the API")
        verify(parser.availableSortOrders.containsAll(setOf(
            SortOrder.POPULARITY_ASC, SortOrder.UPDATED_ASC, SortOrder.RATING,
            SortOrder.RATING_ASC, SortOrder.NEWEST, SortOrder.NEWEST_ASC,
            SortOrder.ALPHABETICAL_DESC,
        )), "all supported API sort orders are advertised")
        val filter = MangaListFilter(
            tags = setOf(MangaTag("Action", "action", ParserSource.ASURASCANS)),
            states = setOf(MangaState.FINISHED),
            types = setOf(ContentType.MANHWA),
            author = "Fixture Author",
        )
        runBlocking { parser.getList(0, SortOrder.RATING_ASC, filter) }
        val filterUrl = lastListUrl.get()
        verify(filterUrl.queryParameter("sort") == "rating" && filterUrl.queryParameter("order") == "asc",
            "rating ascending sort uses the site's exact API parameters")
        verify(filterUrl.queryParameter("genres") == "action" &&
            filterUrl.queryParameter("status") == "completed" &&
            filterUrl.queryParameter("type") == "manhwa" &&
            filterUrl.queryParameter("author") == "Fixture Author",
            "genre, status, type and author filters map to the site's API parameters")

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

        val restored = ImageIO.read(ByteArrayInputStream(engine.imageBytes("asura", pageUrl, CancellationToken())))
        verify(restored.width == 4 && restored.height == 4, "reader image tile transform returns a valid bitmap")
        verify(restored.getRGB(1, 1) == Color.GREEN.rgb, "source tile 1 is restored to destination tile 0")
        verify(restored.getRGB(3, 1) == Color.RED.rgb, "source tile 0 is restored to destination tile 1")
        verify(restored.getRGB(1, 3) == Color.YELLOW.rgb, "source tile 3 is restored to destination tile 2")
        verify(restored.getRGB(3, 3) == Color.BLUE.rgb, "source tile 2 is restored to destination tile 3")

        println("AsuraParserSelfTest: $checks checks, 0 failures")
    }

    private fun pngFixture(): ByteArray {
        val image = BufferedImage(4, 4, BufferedImage.TYPE_INT_ARGB)
        val colors = intArrayOf(Color.RED.rgb, Color.GREEN.rgb, Color.BLUE.rgb, Color.YELLOW.rgb)
        for (y in 0 until 4) for (x in 0 until 4) {
            image.setRGB(x, y, colors[(y / 2) * 2 + (x / 2)])
        }
        val output = ByteArrayOutputStream()
        ImageIO.write(image, "png", output)
        return output.toByteArray()
    }

    private class TileTestPlatform : YomiPlatform {
        override suspend fun evaluateJs(baseUrl: String, script: String): String? =
            YomiEngineSelfTest.platform.evaluateJs(baseUrl, script)

        override fun config(source: ParserSource): MangaSourceConfig =
            YomiEngineSelfTest.platform.config(source)

        override fun bitmap(width: Int, height: Int): Bitmap =
            TileBitmap(BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB))

        override fun redraw(response: Response, redraw: (Bitmap) -> Bitmap): Response {
            val bytes = response.body?.bytes() ?: throw java.io.IOException("Missing fixture image")
            val source = ImageIO.read(ByteArrayInputStream(bytes)) ?: throw java.io.IOException("Invalid fixture image")
            val output = redraw(TileBitmap(source)) as TileBitmap
            val encoded = ByteArrayOutputStream()
            ImageIO.write(output.image, "png", encoded)
            return response.newBuilder()
                .body(encoded.toByteArray().toResponseBody("image/png".toMediaType()))
                .build()
        }
    }

    private class TileBitmap(val image: BufferedImage) : Bitmap {
        override val width: Int get() = image.width
        override val height: Int get() = image.height

        override fun drawBitmap(sourceBitmap: Bitmap, src: Rect, dst: Rect) {
            val source = (sourceBitmap as TileBitmap).image
            val graphics = image.createGraphics()
            try {
                graphics.drawImage(source, dst.left, dst.top, dst.right, dst.bottom,
                    src.left, src.top, src.right, src.bottom, null)
            } finally {
                graphics.dispose()
            }
        }
    }
}
