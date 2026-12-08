package com.kage.reader.extensions
import com.kage.reader.sources.*
import com.kage.reader.sources.repo.PluginEntry
import eu.kanade.tachiyomi.source.Source
import eu.kanade.tachiyomi.source.model.*
import eu.kanade.tachiyomi.network.HttpException
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
class MihonSourceBridgeTest {
 private class RecordedSource:Source {
  override val id=123L;override val name="Recorded";override val supportsLatest=true
  var lastManga="";var lastChapter="";var slow=false;var challenge=false;var failure:Throwable?=null
  private fun model()=SManga.create().apply{url="/series/one?q=2";title="Recorded title";thumbnail_url="https://cdn.example/cover.jpg"}
  override suspend fun getPopularManga(page:Int):MangasPage {failure?.let {throw it};if(slow)delay(10000);if(challenge)throw HttpException(403);return MangasPage(listOf(model()),true)}
  override suspend fun getLatestUpdates(page:Int)=getPopularManga(page)
  override suspend fun getSearchManga(page:Int,query:String,filters:FilterList)=getPopularManga(page)
  override suspend fun getMangaUpdate(manga:SManga,chapters:List<SChapter>,fetchDetails:Boolean,fetchChapters:Boolean):SMangaUpdate {
   lastManga=manga.url;return SMangaUpdate(model().apply {description="Recorded detail"},listOf(SChapter.create().apply{url="/chapter/one";name="Chapter one";chapter_number=1f}))
  }
  override suspend fun getPageList(chapter:SChapter):List<Page>{lastChapter=chapter.url;return listOf(Page(0,imageUrl="https://cdn.example/page.jpg"))}
 }
 private fun bridge(s:Source,path:Boolean=false)=MihonSourceBridge(s,PluginEntry().apply{id="ext_123";canonicalId="existing-source";name="Recorded";site="https://example.org";lang="en";contentType="MANGA";engine="mihon";idStyle=if(path)"path" else "absolute"})
 @Test fun canonicalSourceAndColdIdentifierTranslation(){val s=RecordedSource();val b=bridge(s);val m=b.getPopular(1,CancellationToken()).items.single();assertEquals("existing-source",m.sourceId);assertEquals("https://example.org/series/one?q=2",m.id);assertTrue(b.canHandleImage(m.coverUrl));assertFalse(b.canHandleImage("https://cdn.example/unknown.jpg"));
  val cold=bridge(s);assertEquals("Recorded title",cold.getDetails(m.id,CancellationToken()).title);assertEquals("/series/one?q=2",s.lastManga);val c=cold.getChapters(m.id,CancellationToken()).single();assertEquals("https://example.org/chapter/one",c.id);assertEquals(listOf("https://cdn.example/page.jpg"),cold.getPages(m.id,c.id,CancellationToken()));assertEquals("/chapter/one",s.lastChapter);assertTrue(cold.canHandleImage("https://cdn.example/page.jpg"));}
 @Test fun legacyPathStyleRemainsPath(){val b=bridge(RecordedSource(),true);assertEquals("/series/one?q=2",b.getPopular(1,CancellationToken()).items.single().id)}
 @Test fun challengeNotPresentedAsSuccess(){val s=RecordedSource().apply{challenge=true};try{bridge(s).getPopular(1,CancellationToken());fail()}catch(e:SourceException){assertEquals(SourceException.Kind.ACCESS_RESTRICTED,e.kind);assertEquals(403,e.httpCode);assertFalse(e.captcha);assertEquals("Access denied.",e.userMessage())}}
 @Test fun missingRuntimeNotReportedAsConnectionOrCaptcha(){
  for(failure in listOf(NoClassDefFoundError("CompressionInterceptor"),IllegalStateException("UserAgentInterceptor must be present in default client"),java.io.IOException("wrapped",NoClassDefFoundError("Zstd")))) {
   val source=RecordedSource().apply {this.failure=failure}
   try{bridge(source).getPopular(1,CancellationToken());fail()}catch(e:SourceException){assertEquals(SourceException.Kind.UNSUPPORTED,e.kind);assertEquals("Extension runtime unavailable. Update Yomi.",e.userMessage());assertFalse(e.captcha)}
  }
 }
 @Test fun activeRequestCancellation(){val s=RecordedSource().apply{slow=true};val token=CancellationToken();val timer=Thread{Thread.sleep(100);token.cancel()};timer.start();try{bridge(s).getPopular(1,token);fail()}catch(e:SourceException){assertEquals(SourceException.Kind.CANCELLED,e.kind)}finally{timer.join()}}
}
