package com.kage.reader.yomi.parsers.site.mangareader.tr

import com.kage.reader.yomi.parsers.MangaLoaderContext
import com.kage.reader.yomi.parsers.MangaSourceParser
import com.kage.reader.yomi.parsers.model.MangaListFilterCapabilities
import com.kage.reader.yomi.parsers.model.MangaParserSource
import com.kage.reader.yomi.parsers.site.mangareader.MangaReaderParser

@MangaSourceParser("MANGAEFENDISI", "MangaEfendisi", "tr")
internal class Mangaefendisi(context: MangaLoaderContext) :
	MangaReaderParser(
		context,
		MangaParserSource.MANGAEFENDISI,
		"mangaefendisi.net",
		pageSize = 30,
		searchPageSize = 20,
	) {
	override val filterCapabilities: MangaListFilterCapabilities
		get() = super.filterCapabilities.copy(
			isTagsExclusionSupported = false,
		)
}
