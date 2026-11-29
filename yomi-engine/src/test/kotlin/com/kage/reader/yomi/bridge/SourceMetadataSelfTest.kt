package com.kage.reader.yomi.bridge

import com.kage.reader.sources.SourceInfo
import com.kage.reader.sources.SourceRegistry
import com.kage.reader.yomi.parsers.model.MangaParserSource
import java.io.File

/** Tests production registration and Java metadata, not a replacement mock registry. */
object SourceMetadataSelfTest {
    @JvmStatic fun main(args: Array<String>) {
        val root = File(args[0]); root.deleteRecursively(); root.mkdirs()
        var checks = 0
        fun verify(ok: Boolean, label: String) { checks++; if (!ok) throw AssertionError(label) }
        val custom = SourceInfo.Builder("metadata-fixture", "Metadata fixture")
            .baseUrl("https://fixture.invalid").language("en").contentType("MANHWA")
            .attribution("Original credit").note("Original note").logoAsset("fixture.png").build()
        verify(custom.contentType == "MANHWA", "Java builder content type retained")
        verify(SourceInfo.Builder("null", "Null").contentType(null).build().contentType.isEmpty(), "null type safe")
        verify(SourceInfo.Builder("default", "Default").build().contentType.isEmpty(), "missing type remains unknown")
        verify(SourceInfo::class.java.declaredFields.count { it.name == "contentType" } == 1, "one source type field")
        verify(SourceInfo.Builder::class.java.declaredFields.count { it.name == "contentType" } == 1, "one builder type field")
        verify(SourceInfo.Builder::class.java.declaredMethods.count { it.name == "contentType" } == 1, "one builder type method")
        val registry = SourceRegistry()
        registry.addInfo(SourceInfo.Builder("mangasusuku", "Old label").baseUrl("https://mangasusuku.com")
            .logoAsset("fixture-logo.png").attribution("Original source credit").note("Retain this note").build())
        val engine = YomiEngine(root, YomiEngineSelfTest.platform)
        val stats = engine.register(registry)
        verify(stats["registered"] == MangaParserSource.entries.size, "all actual enum entries retained")
        verify(registry.problems.isEmpty(), "no parser initialization problems")
        val mapping = com.google.gson.JsonParser.parseString(File(root, "source-map.json").readText()).asJsonArray
        for (item in mapping) {
            val row = item.asJsonObject
            val expected = MangaParserSource.valueOf(row["parserId"].asString)
            val info = registry.effectiveInfo(row["sourceId"].asString)
            verify(info.contentType == expected.contentType.name, expected.name + " effective content type: " + info.contentType)
            verify(info.language == expected.locale, expected.name + " locale")
            verify(!info.verified, expected.name + " not falsely live verified")
        }
        val matched = registry.effectiveInfo("mangasusuku")
        verify(matched.contentType == "HENTAI", "MangaSusuku UI type")
        verify(matched.logoAsset == "fixture-logo.png", "legacy source logo retained")
        verify(matched.attribution == "Original source credit", "legacy attribution retained")
        verify(matched.note == "Retain this note", "legacy note retained")
        println("SourceMetadataSelfTest: $checks checks, 0 failures; ${mapping.size()} registered content types verified")
    }
}
