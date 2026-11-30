package com.kage.reader.yomi.parsers.site.en

import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import com.kage.reader.yomi.parsers.MangaLoaderContext
import com.kage.reader.yomi.parsers.MangaSourceParser
import com.kage.reader.yomi.parsers.config.ConfigKey
import com.kage.reader.yomi.parsers.core.PagedMangaParser
import com.kage.reader.yomi.parsers.model.*
import com.kage.reader.yomi.parsers.util.*
import java.text.SimpleDateFormat
import java.util.*

/**
 * MangaGeko (mgeko.cc).
 *
 * The old `/browse-comics/?results=N` server-rendered catalogue was replaced by a JavaScript
 * browser that talks to the site's own JSON endpoint, `/browse-comics/data/`. That endpoint still
 * returns fully rendered cards (`results_html`, `num_pages`, `page`), so paging, sorting, genre
 * filters and search all keep working without executing JavaScript. The reader, series and
 * all-chapters pages remain plain server-rendered HTML.
 */
@MangaSourceParser("MANGAGEKO", "MangaGeko", "en")
internal class MangaGeko(context: MangaLoaderContext) :
	PagedMangaParser(context, MangaParserSource.MANGAGEKO, 24) {

	override val availableSortOrders: Set<SortOrder> = EnumSet.of(
		SortOrder.POPULARITY,
		SortOrder.UPDATED,
		SortOrder.NEWEST,
		SortOrder.RATING,
		SortOrder.ALPHABETICAL,
	)

	override val configKeyDomain = ConfigKey.Domain("www.mgeko.cc", "www.mgeko.com", "www.mangageko.com")

	override val filterCapabilities: MangaListFilterCapabilities
		get() = MangaListFilterCapabilities(
			isSearchSupported = true,
			isMultipleTagsSupported = true,
			isTagsExclusionSupported = true,
		)

	override suspend fun getFilterOptions() = MangaListFilterOptions(
		availableTags = fetchAvailableTags(),
	)

	override fun onCreateConfig(keys: MutableCollection<ConfigKey<*>>) {
		super.onCreateConfig(keys)
		keys.add(userAgentKey)
	}

	/** The data endpoint answers with a JSON envelope around the same card markup the page uses. */
	override suspend fun getListPage(page: Int, order: SortOrder, filter: MangaListFilter): List<Manga> {
		val url = buildString {
			append("https://")
			append(domain)
			append("/browse-comics/data/?page=")
			append(page)
			append("&sort=")
			append(
				when (order) {
					SortOrder.POPULARITY -> "popular_all_time"
					SortOrder.POPULARITY_TODAY, SortOrder.POPULARITY_HOUR -> "popular_daily"
					SortOrder.POPULARITY_WEEK -> "popular_weekly"
					SortOrder.POPULARITY_MONTH -> "popular_monthly"
					SortOrder.RATING -> "rating"
					SortOrder.NEWEST -> "recently_added"
					SortOrder.ALPHABETICAL -> "az"
					SortOrder.ALPHABETICAL_DESC -> "za"
					else -> "latest"
				},
			)
			filter.query?.takeIf { it.isNotBlank() }?.let {
				append("&q=")
				append(it.urlEncoded())
			}
			if (filter.tags.isNotEmpty()) {
				append("&include_genres=")
				append(filter.tags.joinToString(separator = ",") { it.key }.urlEncoded())
			}
			if (filter.tagsExclude.isNotEmpty()) {
				append("&exclude_genres=")
				append(filter.tagsExclude.joinToString(separator = ",") { it.key }.urlEncoded())
			}
		}
		val json = webClient.httpGet(url).parseJson()
		val requestedPage = json.optInt("page", page)
		val numPages = json.optInt("num_pages", 0)
		if (numPages > 0 && requestedPage > numPages) return emptyList()
		val html = json.optString("results_html")
		if (html.isBlank()) return emptyList()
		val doc = Jsoup.parse(html, "https://$domain/")
		return parseCards(doc)
	}

	private fun parseCards(doc: Document): List<Manga> = doc.select("article.comic-card").mapNotNull { card ->
		val link = card.selectFirst("a[href*=/manga/]") ?: return@mapNotNull null
		val href = link.attrAsRelativeUrl("href")
		val title = card.selectFirst("h3.comic-card__title")?.text()?.trim()
			?: link.attr("title").trim().takeIf { it.isNotEmpty() }
			?: return@mapNotNull null
		Manga(
			id = generateUid(href),
			title = title,
			altTitles = emptySet(),
			url = href,
			publicUrl = href.toAbsoluteUrl(domain),
			rating = RATING_UNKNOWN,
			contentRating = null,
			coverUrl = card.selectFirst("img")?.src(),
			tags = emptySet(),
			state = null,
			authors = emptySet(),
			source = source,
		)
	}

	private suspend fun fetchAvailableTags(): Set<MangaTag> {
		val doc = webClient.httpGet("https://$domain/browse-comics/").parseHtml()
		return doc.select("button.chip--include[data-value]").mapToSet { chip ->
			MangaTag(
				key = chip.attr("data-value"),
				title = chip.text().trim(),
				source = source,
			)
		}
	}

	override suspend fun getDetails(manga: Manga): Manga = coroutineScope {
		val doc = webClient.httpGet(manga.url.toAbsoluteUrl(domain)).parseHtml()
		val chaptersDeferred = async { loadChapters(manga.url) }
		val author = doc.selectFirst(".author a, .author [itemprop=author], .author")
			?.text()?.removePrefix("Author:")?.trim()?.nullIfEmpty()
		manga.copy(
			title = doc.selectFirst("h1.novel-title")?.text()?.trim().orEmpty().ifEmpty { manga.title },
			altTitles = setOfNotNull(doc.selectFirst(".alternative-title")?.textOrNull()),
			state = when (doc.selectFirst(".header-stats span:has(small:contains(Status)) strong")?.text()?.trim()) {
				"Ongoing" -> MangaState.ONGOING
				"Completed" -> MangaState.FINISHED
				"Hiatus" -> MangaState.PAUSED
				else -> null
			},
			tags = doc.select(".categories ul li a").mapToSet { a ->
				MangaTag(
					key = a.attr("href").substringAfterLast('='),
					title = a.text().trim(),
					source = source,
				)
			},
			authors = setOfNotNull(author),
			description = doc.selectFirst("p.description, .description")?.html()?.takeIf { it.isNotBlank() },
			chapters = chaptersDeferred.await(),
		)
	}

	private suspend fun loadChapters(mangaUrl: String): List<MangaChapter> {
		val urlChapter = mangaUrl.trimEnd('/') + "/all-chapters/"
		val doc = webClient.httpGet(urlChapter.toAbsoluteUrl(domain)).parseHtml()
		val dateFormat = SimpleDateFormat("MMM dd, yyyy", sourceLocale)
		val list = doc.selectFirst("#chapters") ?: doc
		return list.select("ul.chapter-list li").mapChapters(reversed = true) { i, li ->
			val a = li.selectFirst("a[href*=/reader/]") ?: return@mapChapters null
			val url = a.attrAsRelativeUrl("href")
			val name = li.selectFirst(".chapter-title")?.text()?.trim()
				?: a.text().trim()
			val dateText = (li.selectFirst(".chapter-update")?.attr("datetime") ?: "")
				.substringBeforeLast(',')
				.replace(".", "")
				.replace("Sept", "Sep")
				.trim()
			MangaChapter(
				id = generateUid(url),
				title = name,
				number = i + 1f,
				volume = 0,
				url = url,
				scanlator = null,
				uploadDate = dateFormat.parseSafe(dateText),
				branch = null,
				source = source,
			)
		}
	}

	override suspend fun getPages(chapter: MangaChapter): List<MangaPage> {
		val fullUrl = chapter.url.toAbsoluteUrl(domain)
		val doc = webClient.httpGet(fullUrl).parseHtml()
		val images: List<Element> = doc.select("#chapter-reader img.mgr-page").ifEmpty { doc.select("center img") }
		return images
			.mapNotNull { it.attr("src").takeIf { src -> src.isNotBlank() } }
			// remove all invalid images + credits
			.filterNot { it.startsWith("data:image") || it.contains("credits-mgeko.png") || it.contains("default-placeholder") }
			.map { url -> url.toRelativeUrl(domain) }
			.distinct()
			.map { url ->
				MangaPage(
					id = generateUid(url),
					url = url,
					preview = null,
					source = source,
				)
			}
	}
}
