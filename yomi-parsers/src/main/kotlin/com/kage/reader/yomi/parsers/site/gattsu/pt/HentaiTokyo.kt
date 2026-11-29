package com.kage.reader.yomi.parsers.site.gattsu.pt

import com.kage.reader.yomi.parsers.MangaLoaderContext
import com.kage.reader.yomi.parsers.MangaSourceParser
import com.kage.reader.yomi.parsers.model.ContentType
import com.kage.reader.yomi.parsers.model.MangaParserSource
import com.kage.reader.yomi.parsers.site.gattsu.GattsuParser

@MangaSourceParser("HENTAITOKYO", "HentaiTokyo", "pt", ContentType.HENTAI)
internal class HentaiTokyo(context: MangaLoaderContext) :
	GattsuParser(context, MangaParserSource.HENTAITOKYO, "hentaitokyo.net") {
	override val tagUrl = "tags"
}
