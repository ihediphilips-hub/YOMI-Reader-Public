package com.kage.reader.yomi.parsers.site.keyoapp.fr

import com.kage.reader.yomi.parsers.MangaLoaderContext
import com.kage.reader.yomi.parsers.MangaSourceParser
import com.kage.reader.yomi.parsers.model.MangaParserSource
import com.kage.reader.yomi.parsers.site.keyoapp.KeyoappParser

@MangaSourceParser("EDSCANLATION", "EdScanlation", "fr")
internal class EdScanlation(context: MangaLoaderContext) :
	KeyoappParser(context, MangaParserSource.EDSCANLATION, "edscanlation.fr")
