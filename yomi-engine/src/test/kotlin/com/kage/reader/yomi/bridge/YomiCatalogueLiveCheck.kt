package com.kage.reader.yomi.bridge

import com.google.gson.GsonBuilder
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.kage.reader.sources.*
import com.kage.reader.yomi.parsers.model.Capability
import okhttp3.Request
import java.io.File
import java.net.URI
import java.nio.charset.StandardCharsets
import java.time.Instant
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * Real-network audit for declared sources backed by Yomi parsers (native ConnectorProfiles are
 * tested separately by source-engine:liveWorkflowCheck). This writes evidence only; it never
 * promotes, deletes, or changes a source automatically.
 */
object YomiCatalogueLiveCheck {
    private data class SourceRecord(
        val id: String,
        val name: String,
        val baseUrl: String,
        val verified: Boolean,
        val researchStatus: String,
        val unsupported: Boolean,
    )

    private data class LiveResult(
        val id: String,
        val name: String,
        val domain: String,
        val status: String,
        val steps: Map<String, String>,
        val error: String? = null,
    )

    @JvmStatic
    fun main(args: Array<String>) {
        require(args.size >= 2) {
            "Usage: YomiCatalogueLiveCheck <sources.json> <output.json>"
        }
        val catalogue = File(args[0])
        val output = File(args[1])
        require(catalogue.isFile) { "Source catalogue not found: ${catalogue.absolutePath}" }

        val array = JsonParser.parseString(catalogue.readText()).asJsonObject.getAsJsonArray("sources")
        val records = array.mapNotNull { element ->
            val item = element.asJsonObject
            val id = item.string("id") ?: return@mapNotNull null
            val baseUrl = item.string("baseUrl") ?: return@mapNotNull null
            SourceRecord(
                id = id,
                name = item.string("name") ?: id,
                baseUrl = baseUrl,
                verified = item.bool("verified"),
                researchStatus = item.string("researchStatus") ?: "NOT_YET_RESEARCHED",
                unsupported = item.bool("unsupported"),
            )
        }

        val registry = SourceRegistry()
        records.forEach { record ->
            registry.addInfo(
                SourceInfo.Builder(record.id, record.name)
                    .baseUrl(record.baseUrl)
                    .verified(record.verified)
                    .researchStatus(record.researchStatus)
                    .unsupported(record.unsupported)
                    .build(),
            )
        }

        val engine = YomiEngine(File(output.parentFile ?: File("."), "yomi-live-models"), YomiEngineSelfTest.platform)
        val registration = engine.register(registry)
        val nativeIds = ConnectorFactory.profiles().map { it.sourceId }.toSet()
        // Test Yomi parser adapters for every declared source, including sources that also
        // have a native profile. The separate source-engine live workflow tests that native
        // implementation, so both paths get evidence before a source is promoted. 
        val targets = records.filter { !it.unsupported }

        val pool = Executors.newFixedThreadPool(8)
        val futures = targets.map { record ->
            pool.submit<LiveResult> { checkSource(engine, registry, record) }
        }
        val results = try {
            futures.mapIndexed { index, future ->
                try {
                    future.get(12, TimeUnit.MINUTES)
                } catch (t: Throwable) {
                    futures[index].cancel(true)
                    val record = targets[index]
                    LiveResult(
                        id = record.id,
                        name = record.name,
                        domain = host(record.baseUrl),
                        status = "AUDIT_TASK_ERROR",
                        steps = mapOf("audit" to "AUDIT_TASK_ERROR"),
                        error = t.cause?.message ?: t.message,
                    )
                }
            }
        } finally {
            pool.shutdownNow()
            pool.awaitTermination(30, TimeUnit.SECONDS)
        }

        val counts = results.groupingBy { it.status }.eachCount().toSortedMap()
        val report = JsonObject().apply {
            addProperty("testedAt", Instant.now().toString())
            addProperty("catalogueRecords", records.size)
            addProperty("nativeProfileOverlapAlsoTested", records.count { it.id in nativeIds })
            addProperty("yomiParserSourcesTested", results.count { it.status != "NO_IMPLEMENTATION" })
            add("registration", GsonBuilder().create().toJsonTree(registration))
            add("summary", GsonBuilder().create().toJsonTree(counts))
            add("results", GsonBuilder().setPrettyPrinting().create().toJsonTree(results))
        }
        output.parentFile?.mkdirs()
        output.writeText(GsonBuilder().setPrettyPrinting().create().toJson(report))

        results.forEach { result ->
            println(
                "YOMI_LIVE| ${result.id} | ${result.status} | " +
                    result.steps.entries.joinToString(",") { "${it.key}=${it.value}" },
            )
        }
        println(
            "YOMI_LIVE_SUMMARY|records=${records.size}|nativeOverlap=${records.count { it.id in nativeIds }}|" +
                "parserTested=${results.count { it.status != "NO_IMPLEMENTATION" }}|counts=${counts}",
        )
        println("YOMI_LIVE_REPORT|${output.absolutePath}")
    }

    private fun checkSource(
        engine: YomiEngine,
        registry: SourceRegistry,
        record: SourceRecord,
    ): LiveResult {
        val steps = linkedMapOf<String, String>()
        val source = engine.source(record.id)
        if (source == null) {
            return LiveResult(
                record.id, record.name, host(record.baseUrl), "NO_IMPLEMENTATION",
                mapOf("registration" to "NO_IMPLEMENTATION"),
                "No Yomi parser was mapped to this declared source ID",
            )
        }

        val token = CancellationToken()
        var stage = "catalogue"
        var selectedTitle: String? = null
        try {
            val listing = source.getPopular(1, token)
            if (listing.items.isEmpty()) {
                steps[stage] = "EMPTY_CATALOGUE"
                return result(record, steps, "EMPTY_CATALOGUE", "The parser returned no catalogue entries")
            }
            steps[stage] = "PASS"
            val manga = listing.items.first()
            selectedTitle = manga.title

            stage = "coverImage"
            val cover = manga.coverUrl
            if (cover.isNullOrBlank()) {
                steps[stage] = "SKIPPED_NO_COVER_URL"
            } else {
                try {
                    val bytes = engine.imageBytes(record.id, cover, token)
                    ensureImage(bytes)
                    steps[stage] = "PASS"
                } catch (t: Throwable) {
                    steps[stage] = classify(t)
                }
            }

            stage = "details"
            val details = source.getDetails(manga.id, token)
            if (details.title.isBlank()) throw SourceException.format("Series details have no title")
            steps[stage] = "PASS"

            stage = "chapters"
            val chapters = source.getChapters(manga.id, token)
            if (chapters.isEmpty()) {
                steps[stage] = "EMPTY_CHAPTERS"
                return result(record, steps, "EMPTY_CHAPTERS", "The series page returned no public chapters")
            }
            steps[stage] = "PASS"

            stage = "readerPages"
            val pages = source.getPages(manga.id, chapters.first().id, token)
            if (pages.isEmpty()) {
                steps[stage] = "EMPTY_PAGES"
                return result(record, steps, "EMPTY_PAGES", "The selected chapter returned no reader pages")
            }
            steps[stage] = "PASS"

            stage = "readerImage"
            val pageUrl = pages.first()
            val bytes = if (pageUrl.contains("#yomi-tiles=")) {
                val layout = parseAsuraTileLayout(pageUrl)
                    ?: throw SourceException.format("Asura tile metadata could not be decoded")
                val raw = fetchRawImage(engine, source, pageUrl.substringBefore('#'), token)
                if (layout.tiles.isEmpty()) throw SourceException.format("Asura tile layout is empty")
                raw
            } else {
                engine.imageBytes(record.id, pageUrl, token)
            }
            ensureImage(bytes)
            steps[stage] = "PASS"

            if (source.getInfo().supports(Capability.SEARCH)) {
                stage = "search"
                val search = source.search(manga.title, 1, token)
                steps[stage] = if (search.items.isEmpty()) "EMPTY_RESULTS" else "PASS"
            } else {
                steps["search"] = "NOT_SUPPORTED"
            }

            if (source.getInfo().supports(Capability.LATEST)) {
                stage = "latest"
                val latest = source.getLatest(1, token)
                steps[stage] = if (latest.items.isEmpty()) "EMPTY" else "PASS"
            } else {
                steps["latest"] = "NOT_SUPPORTED"
            }

            if (source.getInfo().supports(Capability.FILTERS)) {
                stage = "filters"
                source.getCatalogueOptions()
                steps[stage] = "PASS"
            }

            val partial = steps.any { (key, value) ->
                value.startsWith("HTTP_") || value in setOf(
                    "ACCESS_RESTRICTED", "DNS_UNAVAILABLE_CANDIDATE", "SERVER_ERROR",
                    "TLS_ERROR", "TIMEOUT", "NETWORK_ERROR", "PARSER_ERROR",
                    "INVALID_RESPONSE", "EMPTY_RESULTS",
                )
            }
            return result(record, steps, if (partial) "PARTIAL" else "PASS", null)
        } catch (t: Throwable) {
            val classification = classify(t)
            steps[stage] = classification
            val wrapped = if (t is SourceException) t else SourceException.wrap(t)
            return result(record, steps, classification, wrapped.userMessage() ?: wrapped.message)
        } finally {
            token.cancel()
        }
    }

    private fun fetchRawImage(
        engine: YomiEngine,
        source: MangaSource,
        url: String,
        token: CancellationToken,
    ): ByteArray {
        val builder = Request.Builder().url(url).get()
        source.getImageHeaders().forEach { (key, value) -> builder.header(key, value) }
        builder.tag(CancellationToken::class.java, token)
        val call = engine.context.httpClient.newCall(builder.build())
        val hook = Runnable { call.cancel() }
        token.onCancel(hook)
        try {
            call.execute().use { response ->
                if (!response.isSuccessful) throw SourceException.http(response.code, false)
                val bytes = response.body?.bytes() ?: throw SourceException.format("Reader image response is empty")
                ensureImage(bytes)
                return bytes
            }
        } finally {
            token.removeHook(hook)
        }
    }

    private fun ensureImage(bytes: ByteArray) {
        if (isImage(bytes)) return
        val sample = String(bytes.take(2048).toByteArray(), StandardCharsets.UTF_8).lowercase()
        if (listOf("cloudflare", "captcha", "verify you are human", "checking your browser", "access denied")
                .any { it in sample }) {
            throw SourceException.http(403, true)
        }
        throw SourceException.format("The reader image endpoint did not return an image")
    }

    private fun isImage(bytes: ByteArray): Boolean {
        if (bytes.size < 12) return false
        val png = byteArrayOf(0x89.toByte(), 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a)
        if (bytes.size >= png.size && png.indices.all { bytes[it] == png[it] }) return true
        if (bytes[0] == 0xff.toByte() && bytes[1] == 0xd8.toByte() && bytes[2] == 0xff.toByte()) return true
        val head = String(bytes.copyOfRange(0, 12), StandardCharsets.US_ASCII)
        return head.startsWith("GIF8") || (head.startsWith("RIFF") && head.substring(8, 12) == "WEBP") ||
            head.startsWith("BM") || head.substring(4, 12).contains("ftypavif")
    }

    private fun classify(error: Throwable): String {
        val sourceError = if (error is SourceException) error else SourceException.wrap(error)
        return when (sourceError.kind) {
            SourceException.Kind.NOT_FOUND -> "HTTP_404"
            SourceException.Kind.ACCESS_RESTRICTED -> "ACCESS_RESTRICTED"
            SourceException.Kind.DNS -> "DNS_UNAVAILABLE_CANDIDATE"
            SourceException.Kind.SITE_UNAVAILABLE -> "SERVER_ERROR"
            SourceException.Kind.TLS -> "TLS_ERROR"
            SourceException.Kind.TIMEOUT -> "TIMEOUT"
            SourceException.Kind.NETWORK -> "NETWORK_ERROR"
            SourceException.Kind.PARSE -> "PARSER_ERROR"
            SourceException.Kind.UNSUPPORTED -> "UNSUPPORTED"
            SourceException.Kind.FORMAT -> "INVALID_RESPONSE"
            SourceException.Kind.CANCELLED -> "CANCELLED"
            else -> "UNKNOWN_ERROR"
        }
    }

    private fun result(
        record: SourceRecord,
        steps: Map<String, String>,
        status: String,
        error: String?,
    ) = LiveResult(record.id, record.name, host(record.baseUrl), status, LinkedHashMap(steps), error)

    private fun host(url: String): String =
        runCatching { URI(url).host ?: url }.getOrDefault(url)

    private fun JsonObject.string(key: String): String? =
        get(key)?.takeUnless { it.isJsonNull }?.asString?.takeIf { it.isNotBlank() }

    private fun JsonObject.bool(key: String): Boolean =
        get(key)?.takeUnless { it.isJsonNull }?.asBoolean ?: false
}
