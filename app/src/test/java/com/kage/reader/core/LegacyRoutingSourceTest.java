package com.kage.reader.core;
import com.kage.reader.sources.*;
import org.junit.*;
import java.util.*;
public class LegacyRoutingSourceTest {
 static class Recorded implements MangaSource {
  final String name;String operation="";Recorded(String name){this.name=name;}
  public SourceInfo getInfo(){return new SourceInfo.Builder("preserved-source",name).build();}
  public PageResult<MangaEntry> getPopular(int p,CancellationToken t){operation="popular";return new PageResult<>(Collections.emptyList(),false);}
  public PageResult<MangaEntry> search(String q,int p,CancellationToken t){operation="search";return new PageResult<>(Collections.emptyList(),false);}
  public MangaDetails getDetails(String m,CancellationToken t){operation="details:"+m;return new MangaDetails();}
  public List<ChapterEntry> getChapters(String m,CancellationToken t){operation="chapters:"+m;return Collections.emptyList();}
  public List<String> getPages(String m,String c,CancellationToken t){operation="pages:"+m+":"+c;return Collections.emptyList();}
 }
 @Test public void legacyIdsUseOriginalAndNewIdsUseExtension()throws Exception {
  Recorded ext=new Recorded("extension"),old=new Recorded("original");LegacyRoutingSource source=new LegacyRoutingSource(ext,old);CancellationToken t=new CancellationToken();
  Assert.assertEquals("preserved-source",source.getInfo().id);source.getPopular(1,t);Assert.assertEquals("popular",ext.operation);source.search("q",1,t);Assert.assertEquals("search",ext.operation);
  source.getDetails("opaque-old-id",t);Assert.assertEquals("details:opaque-old-id",old.operation);source.getChapters("opaque-old-id",t);Assert.assertEquals("chapters:opaque-old-id",old.operation);source.getPages("opaque-old-id","opaque-chapter",t);Assert.assertEquals("pages:opaque-old-id:opaque-chapter",old.operation);
  source.getDetails("/series/new",t);Assert.assertEquals("details:/series/new",ext.operation);source.getDetails("https://example.org/series/new",t);Assert.assertEquals("details:https://example.org/series/new",ext.operation);source.getPages("/series/new","/chapter/new",t);Assert.assertEquals("pages:/series/new:/chapter/new",ext.operation);
 }
}
