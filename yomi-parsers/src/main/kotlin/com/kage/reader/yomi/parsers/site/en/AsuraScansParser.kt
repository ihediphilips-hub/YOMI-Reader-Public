package com.kage.reader.yomi.parsers.site.en

import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import org.jsoup.nodes.Document
import com.kage.reader.yomi.parsers.InternalParsersApi
import com.kage.reader.yomi.parsers.MangaLoaderContext
import com.kage.reader.yomi.parsers.MangaSourceParser
import com.kage.reader.yomi.parsers.config.ConfigKey
import com.kage.reader.yomi.parsers.core.PagedMangaParser
import com.kage.reader.yomi.parsers.model.*
import com.kage.reader.yomi.parsers.util.*
import java.net.URI
import java.net.URLEncoder
import java.time.Instant
import java.util.EnumSet
import java.util.Locale

/**
 * Asura Scans now uses the public JSON catalogue API and Astro props on series/reader pages.
 * Premium/locked chapters are deliberately omitted; Yomi does not attempt to obtain access tokens.
 */
@MangaSourceParser("ASURASCANS", "AsuraComic", "en")
@OptIn(InternalParsersApi::class)
internal class AsuraScansParser(context: MangaLoaderContext) :
    PagedMangaParser(context, MangaParserSource.ASURASCANS, pageSize = 20) {

    override val configKeyDomain = ConfigKey.Domain("asurascans.com")

    private val apiUrl = "https://api.asurascans.com/api"

    override fun onCreateConfig(keys: MutableCollection<ConfigKey<*>>) {
        super.onCreateConfig(keys)
        keys.add(userAgentKey)
    }

    override fun getRequestHeaders() = super.getRequestHeaders().newBuilder()
        .add("Referer", "https://$domain/")
        .add("Origin", "https://$domain")
        .add("Accept", "application/json,text/html;q=0.9,*/*;q=0.8")
        .build()

    override val availableSortOrders: Set<SortOrder> = EnumSet.of(
        SortOrder.POPULARITY,
        SortOrder.POPULARITY_ASC,
        SortOrder.UPDATED,
        SortOrder.UPDATED_ASC,
        SortOrder.RATING,
        SortOrder.RATING_ASC,
        SortOrder.NEWEST,
        SortOrder.NEWEST_ASC,
        SortOrder.ALPHABETICAL,
        SortOrder.ALPHABETICAL_DESC,
    )

    override val filterCapabilities = MangaListFilterCapabilities(
        isMultipleTagsSupported = true,
        isSearchSupported = true,
        isSearchWithFiltersSupported = true,
        isAuthorSearchSupported = true,
    )

    override suspend fun getFilterOptions(): MangaListFilterOptions {
        val tags = runCatching {
            val doc = webClient.httpGet("https://$domain/browse").parseHtml()
            val values = astroProps(doc, "availableGenres").optJSONArray("availableGenres") ?: JSONArray()
            (0 until values.length()).mapNotNull { index ->
                val genre = values.optJSONObject(index) ?: return@mapNotNull null
                val name = genre.string("name") ?: return@mapNotNull null
                val key = genre.string("slug") ?: name.lowercase(Locale.ROOT).replace(' ', '-')
                MangaTag(title = name, key = key, source = source)
            }.toSet()
        }.getOrDefault(emptySet())
        return MangaListFilterOptions(
            availableTags = tags,
            availableStates = EnumSet.of(MangaState.ONGOING, MangaState.FINISHED, MangaState.PAUSED, MangaState.ABANDONED),
            availableContentTypes = EnumSet.of(ContentType.MANGA, ContentType.MANHWA, ContentType.MANHUA),
        )
    }

    override suspend fun getListPage(page: Int, order: SortOrder, filter: MangaListFilter): List<Manga> {
        val sort = when (order) {
            SortOrder.POPULARITY, SortOrder.POPULARITY_ASC -> "popular"
            SortOrder.RATING, SortOrder.RATING_ASC -> "rating"
            SortOrder.NEWEST, SortOrder.NEWEST_ASC -> "update"
            SortOrder.ALPHABETICAL, SortOrder.ALPHABETICAL_DESC -> "title"
            else -> "latest"
        }
        val direction = if (order in setOf(
                SortOrder.POPULARITY_ASC,
                SortOrder.UPDATED_ASC,
                SortOrder.RATING_ASC,
                SortOrder.NEWEST_ASC,
                SortOrder.ALPHABETICAL,
            )
        ) "asc" else "desc"

        val query = buildString {
            append(apiUrl).append("/series?offset=").append((page - 1) * pageSize)
            append("&limit=").append(pageSize)
            append("&sort=").append(sort).append("&order=").append(direction)
            filter.query?.takeIf { it.isNotBlank() }?.let {
                append("&search=").append(URLEncoder.encode(it, "UTF-8"))
            }
            filter.tags.takeIf { it.isNotEmpty() }?.joinToString(",") { it.key }?.let {
                append("&genres=").append(URLEncoder.encode(it, "UTF-8"))
            }
            filter.states.firstOrNull()?.let { state ->
                val value = when (state) {
                    MangaState.ONGOING -> "ongoing"
                    MangaState.FINISHED -> "completed"
                    MangaState.PAUSED -> "hiatus"
                    MangaState.ABANDONED -> "dropped"
                    else -> ""
                }
                if (value.isNotEmpty()) append("&status=").append(value)
            }
            filter.types.firstOrNull()?.let {
                val value = when (it) {
                    ContentType.MANHWA -> "manhwa"
                    ContentType.MANHUA -> "manhua"
                    else -> "manga"
                }
                append("&type=").append(URLEncoder.encode(value, "UTF-8"))
            }
            filter.author?.takeIf { it.isNotBlank() }?.let {
                append("&author=").append(URLEncoder.encode(it, "UTF-8"))
            }
        }

        val response = webClient.httpGet(query).parseJson()
        val data = response.optJSONArray("data") ?: JSONArray()
        return (0 until data.length()).mapNotNull { index ->
            val item = data.optJSONObject(index) ?: return@mapNotNull null
            val slug = item.optString("slug").takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val rawUrl = item.optString("public_url").takeIf { it.isNotBlank() }
            val path = relativePath(rawUrl, slug)
            val title = item.optString("title").trim()
            if (title.isEmpty()) return@mapNotNull null
            val cover = absolute(item.optString("coverUrl").ifBlank {
                item.optString("cover").ifBlank { item.optString("cover_url") }
            })
            Manga(
                id = generateUid(path),
                title = title,
                altTitles = emptySet(),
                url = path,
                publicUrl = path.toAbsoluteUrl(domain),
                rating = RATING_UNKNOWN,
                contentRating = sourceContentRating,
                coverUrl = cover,
                tags = emptySet(),
                state = parseState(item.optString("status")),
                authors = emptySet(),
                source = source,
            )
        }
    }

    override suspend fun getDetails(manga: Manga): Manga {
        val doc = webClient.httpGet(manga.url.toAbsoluteUrl(domain)).parseHtml()
        val details = astroProps(doc, "title", "description")
        val chapterData = astroProps(doc, "chapters").optJSONArray("chapters") ?: JSONArray()

        val title = details.string("title") ?: manga.title
        val description = details.string("description")?.let { org.jsoup.Jsoup.parseBodyFragment(it).text() }
        val cover = absolute(details.string("coverUrl") ?: manga.coverUrl.orEmpty()) ?: manga.coverUrl
        val authors = listOfNotNull(details.string("author"), details.string("artist"))
            .filter { it.isNotBlank() }.toSet()
        val altTitles = details.string("alternativeTitles")
            ?.let { if (it.contains("•")) it.split("•") else it.split(",") }
            ?.map { it.trim() }?.filter { it.isNotEmpty() }?.toSet().orEmpty()
        val genres = LinkedHashSet<MangaTag>()
        val genreArray = details.optJSONArray("genres") ?: JSONArray()
        for (i in 0 until genreArray.length()) {
            val genre = genreArray.optJSONObject(i) ?: continue
            val name = genre.string("name") ?: continue
            val key = genre.string("slug") ?: name.lowercase(Locale.ROOT).replace(' ', '-')
            genres.add(MangaTag(title = name, key = key, source = source))
        }
        val chapters = parseChapters(chapterData, manga.url)
        val ratingValue = details.optDouble("rating", Double.NaN)
        val rating = if (ratingValue.isNaN()) RATING_UNKNOWN
            else (if (ratingValue > 1.0) ratingValue / 10.0 else ratingValue).toFloat().coerceIn(0f, 1f)

        return manga.copy(
            title = title,
            rating = rating,
            altTitles = altTitles,
            coverUrl = cover,
            description = description,
            authors = authors,
            tags = genres,
            state = parseState(details.string("status")),
            chapters = chapters,
        )
    }

    override suspend fun getPages(chapter: MangaChapter): List<MangaPage> {
        val doc = webClient.httpGet(chapter.url.toAbsoluteUrl(domain)).parseHtml()
        val pageData = astroProps(doc, "pages").optJSONArray("pages") ?: JSONArray()
        return (0 until pageData.length()).mapNotNull { index ->
            val item = pageData.optJSONObject(index) ?: return@mapNotNull null
            val image = absolute(item.string("url") ?: return@mapNotNull null) ?: return@mapNotNull null
            val tileArray = item.optJSONArray("tiles")
            val finalUrl = if (tileArray != null && tileArray.length() > 0) {
                val columns = item.optInt("tile_cols", 4)
                val rows = item.optInt("tile_rows", 5)
                val tiles = (0 until tileArray.length()).map { tileArray.getInt(it) }
                validateTiles(tiles, columns, rows)
                val metadata = JSONObject()
                    .put("tiles", JSONArray(tiles))
                    .put("tileCols", columns)
                    .put("tileRows", rows)
                    .toString()
                image + "#yomi-tiles=" + URLEncoder.encode(metadata, "UTF-8")
            } else image
            MangaPage(
                id = generateUid(finalUrl),
                url = finalUrl,
                preview = null,
                source = source,
            )
        }
    }

    private fun parseChapters(array: JSONArray, mangaPath: String): List<MangaChapter> {
        val slug = mangaPath.trimEnd('/').substringAfterLast('/')
        return (0 until array.length()).mapNotNull { index ->
            val item = array.optJSONObject(index) ?: return@mapNotNull null
            if (isLocked(item)) return@mapNotNull null
            val rawNumber = item.optDouble("number", Double.NaN)
            if (rawNumber.isNaN()) return@mapNotNull null
            val number = rawNumber.toFloat()
            val numberText = number.toString().removeSuffix(".0")
            val chapterPath = "/comics/$slug/chapter/$numberText"
            val title = item.string("title")
            val name = "Chapter $numberText" + title?.takeIf { it.isNotBlank() }?.let { " - $it" }.orEmpty()
            val uploadedAt = item.string("created_at")?.let {
                runCatching { Instant.parse(it).toEpochMilli() }.getOrDefault(0L)
            } ?: 0L
            MangaChapter(
                id = generateUid(chapterPath),
                title = name,
                number = number,
                volume = 0,
                url = chapterPath,
                scanlator = null,
                uploadDate = uploadedAt,
                branch = null,
                source = source,
            )
        }.sortedBy { it.number }
    }

    private fun isLocked(item: JSONObject): Boolean {
        if (item.optBoolean("is_premium", false) || item.optBoolean("is_locked", false)) return true
        val earlyAccess = item.string("early_access_until") ?: return false
        return runCatching { Instant.parse(earlyAccess).toEpochMilli() > System.currentTimeMillis() }
            .getOrDefault(false)
    }

    private fun parseState(value: String?): MangaState? = when (value?.lowercase(Locale.ROOT)) {
        "ongoing" -> MangaState.ONGOING
        "completed" -> MangaState.FINISHED
        "hiatus" -> MangaState.PAUSED
        "dropped", "axed", "cancelled" -> MangaState.ABANDONED
        "upcoming", "coming soon" -> MangaState.UPCOMING
        else -> null
    }

    private fun absolute(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val value = raw.trim()
        val candidate = if (value.startsWith("//")) "https:$value" else value
        return runCatching {
            val uri = URI(candidate)
            if (uri.isAbsolute) candidate else candidate.toAbsoluteUrl(domain)
        }.getOrNull()?.takeIf { it.startsWith("https://") }
    }

    private fun relativePath(raw: String?, slug: String): String {
        val path = raw?.let { runCatching { URI(it).path }.getOrNull() ?: it }
        val publicSlug = path?.trimEnd('/')?.substringAfterLast('/')?.takeIf { it.isNotBlank() } ?: slug
        return "/comics/$publicSlug"
    }

    private fun validateTiles(tiles: List<Int>, columns: Int, rows: Int) {
        require(columns in 1..32 && rows in 1..32) { "Invalid Asura tile dimensions" }
        require(tiles.size == columns * rows) { "Asura tile map does not match its dimensions" }
        require(tiles.toSet().size == tiles.size && tiles.all { it in tiles.indices }) {
            "Asura tile map is not a complete permutation"
        }
    }

    private fun astroProps(doc: Document, vararg keys: String): JSONObject {
        val selector = keys.joinToString(separator = "") { "[props*=$it]" }
        val raw = doc.selectFirst(selector)?.attr("props")
            ?: throw IllegalStateException("Asura page is missing Astro props: ${keys.joinToString()}")
        val value = unwrapAstro(JSONTokener(raw).nextValue())
        return value as? JSONObject ?: throw IllegalStateException("Asura Astro props are not an object")
    }

    private fun unwrapAstro(value: Any?): Any? = when (value) {
        is JSONArray -> when {
            value.length() == 0 -> JSONObject.NULL
            value.length() == 1 && value.opt(0) is Number -> JSONObject.NULL
            value.length() == 2 && value.opt(0) is Number -> unwrapAstro(value.opt(1))
            else -> JSONArray().apply {
                for (i in 0 until value.length()) put(unwrapAstro(value.opt(i)))
            }
        }
        is JSONObject -> JSONObject().apply {
            val keys = value.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                put(key, unwrapAstro(value.opt(key)))
            }
        }
        else -> value
    }

    private fun JSONObject.string(name: String): String? =
        opt(name)?.takeUnless { it == JSONObject.NULL }?.toString()?.takeIf { it.isNotBlank() }
}
