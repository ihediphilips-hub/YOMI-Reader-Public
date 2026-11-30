package com.kage.reader.yomi.parsers.site.onemanga.fr

import com.kage.reader.yomi.parsers.MangaLoaderContext
import com.kage.reader.yomi.parsers.MangaSourceParser
import com.kage.reader.yomi.parsers.model.MangaParserSource
import com.kage.reader.yomi.parsers.site.onemanga.OneMangaParser

@MangaSourceParser("DEMONSLAYERSCAN", "DemonSlayerScan", "fr")
internal class DemonSlayerScan(context: MangaLoaderContext) :
	OneMangaParser(context, MangaParserSource.DEMONSLAYERSCAN, "demonslayerscan.com")
