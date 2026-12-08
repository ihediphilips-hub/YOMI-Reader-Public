package com.kage.reader.extensions
import com.kage.reader.sources.*
import com.kage.reader.sources.repo.PluginEntry
import eu.kanade.tachiyomi.source.Source
import eu.kanade.tachiyomi.source.model.*
import eu.kanade.tachiyomi.source.online.HttpSource
import eu.kanade.tachiyomi.network.HttpException
import kotlinx.coroutines.*
import java.net.URI
import java.util.concurrent.ConcurrentHashMap
/** A blocking adapter; every call is made by Yomi's background source workers. */
class MihonSourceBridge(private val source:Source,private val entry:PluginEntry):MangaSource {
 private val images=java.util.Collections.newSetFromMap(ConcurrentHashMap<String,Boolean>())
 fun canHandleImage(url:String):Boolean=images.contains(url)
 private val models=ConcurrentHashMap<String,SManga>()
 private val chapters=ConcurrentHashMap<String,SChapter>()
 private val info=SourceInfo.Builder(entry.sourceId(),entry.name).baseUrl(entry.site).language(entry.lang).contentType(entry.contentType).engine("mihon")
  .capability(Capability.POPULAR).capability(Capability.SEARCH).capability(Capability.DETAILS).capability(Capability.CHAPTERS).capability(Capability.PAGES)
  .apply {if(source.supportsLatest)capability(Capability.LATEST)}.note("Extension from ${entry.repoUrl}").build()
 override fun getInfo():SourceInfo=info
 private fun absolute(value:String):String=try {val u=URI(entry.site.trimEnd('/')+"/").resolve(value);if(entry.idStyle=="path")u.rawPath+(u.rawQuery?.let {"?$it"}?:"") else u.toString()}catch(e:Exception){value}
 private fun relative(value:String):String {val u=URI(value);return if(u.isAbsolute)u.rawPath+(u.rawQuery?.let {"?$it"}?:"") else value}
 private fun manga(id:String):SManga=models[id]?:SManga.create().apply {url=relative(id);title=""}
 private fun chapter(id:String):SChapter=chapters[id]?:SChapter.create().apply {url=relative(id);name=""}
 private val runner=ExtensionCallRunner.forSource(entry.sourceId())
 // Every plugin operation automatically retries transient failures, like pressing Retry,
 // and one call per plugin runs at a time so rate limits and lazy state are not raced.
 private fun <T> call(token:CancellationToken,operation:ExtensionCallRunner.Operation,work:suspend ()->T):T = runner.run(token,operation,work)
 private fun result(page:MangasPage):PageResult<MangaEntry> {
  val list=page.mangas.map { m->val id=absolute(m.url);models[id]=m;m.thumbnail_url?.let {images.add(it)};MangaEntry(info.id,id,m.title,m.thumbnail_url) };return PageResult(list,page.hasNextPage)
 }
 override fun getPopular(page:Int,token:CancellationToken)=call(token,ExtensionCallRunner.Operation.CATALOGUE){result(source.getPopularManga(page))}
 override fun getLatest(page:Int,token:CancellationToken)=call(token,ExtensionCallRunner.Operation.CATALOGUE){result(source.getLatestUpdates(page))}
 override fun search(query:String,page:Int,token:CancellationToken)=call(token,ExtensionCallRunner.Operation.CATALOGUE){result(source.getSearchManga(page,query,source.getFilterList()))}
 override fun getDetails(mangaId:String,token:CancellationToken):MangaDetails=call(token,ExtensionCallRunner.Operation.DETAILS){
  val m=source.getMangaUpdate(manga(mangaId),emptyList(),true,false).manga;models[mangaId]=m;m.thumbnail_url?.let {images.add(it)}
  MangaDetails().apply {title=m.title;coverUrl=m.thumbnail_url;description=m.description;author=m.author;artist=m.artist;m.getGenres()?.let {genres.addAll(it)};status=when(m.status){SManga.ONGOING->MangaStatus.ONGOING;SManga.COMPLETED->MangaStatus.COMPLETED;else->MangaStatus.UNKNOWN}}
 }
 override fun getChapters(mangaId:String,token:CancellationToken):List<ChapterEntry> =call(token,ExtensionCallRunner.Operation.CHAPTERS){
  source.getMangaUpdate(manga(mangaId),emptyList(),false,true).chapters.map {c->val id=absolute(c.url);chapters[id]=c;ChapterEntry(id,c.name,if(c.chapter_number<0)Double.NaN else c.chapter_number.toDouble(),c.date_upload)}
 }
 override fun getPages(mangaId:String,chapterId:String,token:CancellationToken):List<String> =call(token,ExtensionCallRunner.Operation.PAGES){
  source.getPageList(chapter(chapterId)).map {p->val url=p.imageUrl?:((source as? HttpSource)?.getImageUrl(p)?:throw IllegalStateException("Extension did not supply an image URL"));images.add(url);url}
 }
 override fun getImageHeaders():Map<String,String> = ((source as? HttpSource)?.headers?.toMultimap()?.mapValues {it.value.joinToString(", ")}?:mapOf("Referer" to entry.site))+mapOf("X-Yomi-Source" to info.id)
 private fun readLimited(input:java.io.InputStream):ByteArray {val out=java.io.ByteArrayOutputStream();val buffer=ByteArray(8192);while(true){val n=input.read(buffer);if(n<0)break;if(n>32*1024*1024-out.size())throw java.io.IOException("Image too large");out.write(buffer,0,n)};return out.toByteArray()}
 fun image(url:String,token:CancellationToken):ByteArray=call(token,ExtensionCallRunner.Operation.IMAGE){
  val s=source as? HttpSource?:throw IllegalStateException("This extension does not expose HTTP image requests")
  s.getImage(Page(0,imageUrl=url)).use {response->if(response.body.contentLength()>32L*1024*1024)throw IllegalStateException("Image too large");response.body.byteStream().use {readLimited(it)}}
 }
}
