package com.kage.reader.yomi.parsers.site.madara.en

import com.kage.reader.yomi.parsers.MangaLoaderContext
import com.kage.reader.yomi.parsers.MangaSourceParser
import com.kage.reader.yomi.parsers.model.MangaParserSource
import com.kage.reader.yomi.parsers.site.madara.MadaraParser

@MangaSourceParser("ZANDYNOFANSUB", "Zandyno Fansub", "en")
internal class ZandynoFansub(context: MangaLoaderContext) :
	MadaraParser(context, MangaParserSource.ZANDYNOFANSUB, "zandynofansub.aishiteru.org", 20) {
	override val listUrl = "series/"
	override val datePattern = "dd.MM.yyyy"
}
