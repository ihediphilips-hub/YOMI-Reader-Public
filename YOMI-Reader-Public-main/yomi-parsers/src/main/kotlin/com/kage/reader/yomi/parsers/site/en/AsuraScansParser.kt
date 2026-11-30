package com.kage.reader.yomi.parsers.site.en

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject
import com.kage.reader.yomi.parsers.MangaLoaderContext
import com.kage.reader.yomi.parsers.MangaSourceParser
import com.kage.reader.yomi.parsers.config.ConfigKey
import com.kage.reader.yomi.parsers.core.PagedMangaParser
import com.kage.reader.yomi.parsers.model.*
import com.kage.reader.yomi.parsers.util.*
import java.util.*

/**
 * Asura Scans (asurascans.com).
 *
 * The site moved from the old Next.js/`gg.` API layout (asuracomic.net) to an Astro build that
 * renders its catalogue server-side at `/browse`, series pages at `/comics/<slug>` and reader
 * pages at `/comics/<slug>/chapter/<n>`. Reader images are published inside the `ChapterReader`
 * island props, in reading order, so no tiling reconstruction is needed any more.
 *
 * Content pages sit behind Cloudflare. Requests that receive an interstitial are surfaced by the
 * host app as a normal verification screen (never bypassed), then retried with the verified
 * session.
 */
@MangaSourceParser("ASURASCANS", "Asura Scans", "en")
internal class AsuraScansParser(context: MangaLoaderContext) :
	PagedMangaParser(context, MangaParserSource.ASURASCANS, pageSize = 30) {

	override val configKeyDomain = ConfigKey.Domain("asurascans.com")

	override fun onCreateConfig(keys: MutableCollection<ConfigKey<*>>) {
		super.onCreateConfig(keys)
		keys.add(userAgentKey)
	}

	override val availableSortOrders: Set<SortOrder> = EnumSet.of(
		SortOrder.UPDATED,
		SortOrder.POPULARITY,
		SortOrder.RATING,
		SortOrder.ALPHABETICAL,
	)

	override val filterCapabilities: MangaListFilterCapabilities
		get() = MangaListFilterCapabilities(
			isMultipleTagsSupported = true,
			isSearchSupported = true,
			isSearchWithFiltersSupported = true,
		)

	override suspend fun getFilterOptions() = MangaListFilterOptions(
		availableTags = getOrCreateTagMap().values.toSet(),
		availableStates = EnumSet.of(
			MangaState.ONGOING,
			MangaState.FINISHED,
			MangaState.ABANDONED,
			MangaState.PAUSED,
			MangaState.UPCOMING,
		),
		availableContentTypes = EnumSet.of(
			ContentType.MANGA,
			ContentType.MANHWA,
			ContentType.MANHUA,
		),
	)

	override suspend fun getListPage(page: Int, order: SortOrder, filter: MangaListFilter): List<Manga> {
		val url = buildString {
			append("https://")
			append(domain)
			append("/browse?page=")
			append(page)

			filter.query?.takeIf { it.isNotBlank() }?.let {
				append("&q=")
				append(it.urlEncoded())
			}

			if (filter.tags.isNotEmpty()) {
				append("&genres=")
				append(filter.tags.joinToString(separator = ",") { it.key })
			}

			append("&order=")
			when (order) {
				SortOrder.RATING -> append("rating")
				SortOrder.POPULARITY -> append("popular")
				SortOrder.ALPHABETICAL -> append("title")
				else -> append("update")
			}
		}
		val doc = webClient.httpGet(url).parseHtml()
		return doc.select("div#series-grid > div.series-card, div#series-grid > a[href]").mapNotNull { card ->
			val link = if (card.tagName() == "a") card else card.selectFirst("a[href*=/comics/]")
				?: return@mapNotNull null
			val path = AsuraPaths.of(link.absUrl("href").ifEmpty { link.attr("href") }) ?: return@mapNotNull null
			val title = card.selectFirst("h3")?.text()?.trim().orEmpty()
			if (title.isEmpty()) return@mapNotNull null
			Manga(
				id = generateUid(path),
				url = path,
				publicUrl = path.toAbsoluteUrl(domain),
				coverUrl = card.selectFirst("img")?.src(),
				title = title,
				altTitles = emptySet(),
				rating = card.selectFirst("span.text-\\[10px\\]")?.text()?.toFloatOrNull()
					?.let { if (it > 1f) it / 10f else it }
					?: RATING_UNKNOWN,
				tags = emptySet(),
				authors = emptySet(),
				state = null,
				source = source,
				contentRating = null,
			)
		}
	}

	private var tagCache: Map<String, MangaTag>? = null
	private val mutex = Mutex()

	/** Genre keys are the slugs used by `/browse?genres=`; they are stable across page loads. */
	private suspend fun getOrCreateTagMap(): Map<String, MangaTag> = mutex.withLock {
		tagCache?.let { return@withLock it }
		val doc = webClient.httpGet("https://$domain/browse").parseHtml()
		val tags = doc.select("a[href*=/browse?genres=]")
			.mapNotNull { a ->
				val slug = a.attr("href").substringAfter("genres=", "").substringBefore('&').trim()
				val title = a.text().trim()
				if (slug.isEmpty() || title.isEmpty()) null else MangaTag(key = slug, title = title, source = source)
			}
			.distinctBy { it.key }
			.associateBy { it.key }
		tagCache = tags
		tags
	}

	/** Astro islands declare their hydrated props as a JSON attribute on the element. */
	private fun islandProps(doc: org.jsoup.nodes.Document, component: String): JSONObject? {
		val el = doc.selectFirst("astro-island[component-url*=$component]") ?: return null
		val raw = el.attr("props")
		if (raw.isBlank()) return null
		return runCatching { JSONObject(raw) }.getOrNull()
	}

	private fun JSONObject.astroValue(key: String): String? {
		val arr = optJSONArray(key) ?: return null
		if (arr.length() < 2) return null
		return arr.optString(1).takeIf { it.isNotEmpty() }
	}

	override suspend fun getDetails(manga: Manga): Manga {
		val fullUrl = manga.url.toAbsoluteUrl(domain)
		val doc = webClient.httpGet(fullUrl).parseHtml()
		val meta = islandProps(doc, "DescriptionModal")
		val tagMap = runCatching { getOrCreateTagMap() }.getOrDefault(emptyMap())
		val tags = doc.select("a[href*=/browse?genres=]").mapNotNullToSet { a ->
			val slug = a.attr("href").substringAfter("genres=", "").substringBefore('&').trim()
			tagMap[slug] ?: MangaTag(key = slug, title = a.text().trim(), source = source).takeIf { slug.isNotEmpty() && a.text().isNotBlank() }
		}
		val alt = doc.selectFirst("#alt-titles")?.text().orEmpty()
			.split("\u2022", "\u00b7")
			.map { it.trim() }
			.filterTo(LinkedHashSet()) { it.isNotEmpty() }
		return manga.copy(
			title = doc.selectFirst("h1")?.text()?.trim().orEmpty().ifEmpty { manga.title },
			description = doc.selectFirst("#description-text")?.html()?.takeIf { it.isNotBlank() },
			// Keep the cover the list already loaded (identical URL, so it is on screen instantly)
			// instead of swapping in a different URL that has to be fetched again after the check.
			coverUrl = manga.coverUrl?.takeIf { it.isNotBlank() }
				?: meta?.astroValue("coverUrl")
				?: doc.selectFirst("meta[property=og:image]")?.attr("content")?.takeIf { it.isNotBlank() },
			altTitles = alt,
			tags = tags,
			authors = setOfNotNull(meta?.astroValue("author")?.takeIf { it.isNotBlank() && it != "null" }),
			state = when (meta?.astroValue("status")?.lowercase(Locale.ROOT)) {
				"ongoing" -> MangaState.ONGOING
				"completed" -> MangaState.FINISHED
				"hiatus", "on hold" -> MangaState.PAUSED
				"dropped", "cancelled", "canceled" -> MangaState.ABANDONED
				"coming soon" -> MangaState.UPCOMING
				else -> null
			},
			chapters = doc.select("a[href*=/chapter/]").mapChapters(reversed = true) { i, a ->
				val path = AsuraPaths.of(a.absUrl("href")) ?: "/comics/unknown/chapter/$i"
				val number = path.substringAfterLast("/chapter/", "").toFloatOrNull() ?: (i + 1f)
				val label = a.selectFirst("span")?.text()?.trim().orEmpty()
				MangaChapter(
					id = generateUid(path),
					title = label.ifEmpty { "Chapter $number" },
					number = number,
					volume = 0,
					url = path,
					scanlator = null,
					uploadDate = 0L,
					branch = null,
					source = source,
				)
			},
		)
	}

	override suspend fun getPages(chapter: MangaChapter): List<MangaPage> {
		val doc = webClient.httpGet(chapter.url.toAbsoluteUrl(domain)).parseHtml()
		val props = islandProps(doc, "ChapterReader") ?: return emptyList()
		val pages = props.optJSONArray("pages")?.optJSONArray(1) ?: return emptyList()
		val urls = ArrayList<String>(pages.length())
		for (i in 0 until pages.length()) {
			val entry = pages.optJSONArray(i) ?: continue
			val item = entry.optJSONObject(1) ?: continue
			val url = item.optJSONArray("url")?.optString(1).orEmpty()
			if (url.isNotEmpty() && !urls.contains(url)) urls.add(url)
		}
		return urls.map { url ->
			MangaPage(
				id = generateUid(url),
				url = url,
				preview = null,
				source = source,
			)
		}
	}
}

/** Absolute series/chapter path on the current domain, or null for a foreign link. */
private object AsuraPaths {
	fun of(url: String): String? {
		val path = runCatching { java.net.URI(url) }.getOrNull()?.path ?: return null
		if (!path.startsWith("/comics/")) return null
		return path.trimEnd('/')
	}
}
