package com.kage.reader.yomi.parsers.site.zmanga.id

import com.kage.reader.yomi.parsers.Broken
import com.kage.reader.yomi.parsers.MangaLoaderContext
import com.kage.reader.yomi.parsers.MangaSourceParser
import com.kage.reader.yomi.parsers.model.ContentType
import com.kage.reader.yomi.parsers.model.MangaParserSource
import com.kage.reader.yomi.parsers.site.zmanga.ZMangaParser

@Broken("Redirect to @MANGASUSUKU")
@MangaSourceParser("KOMIKINDO_INFO", "KomikIndo.info", "id", ContentType.HENTAI)
internal class KomikIndoInfo(context: MangaLoaderContext) :
	ZMangaParser(context, MangaParserSource.KOMIKINDO_INFO, "mangasusuku.com") {
	override val datePattern = "dd MMM yyyy"
}
