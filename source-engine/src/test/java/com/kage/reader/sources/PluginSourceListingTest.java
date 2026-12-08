package com.kage.reader.sources;
import com.kage.reader.sources.repo.SourceIdentity;
import org.junit.Test;
import static org.junit.Assert.*;
import java.util.*;
public class PluginSourceListingTest {
 private SourceInfo source(String id,String engine,String lang){return new SourceInfo.Builder(id,"Webtoons.com").baseUrl("https://www.webtoons.com/").engine(engine).language(lang).build();}
 @Test public void duplicateWebtoonChoosesPersistedNativeIdentity(){SourceInfo nativeSource=source("linewebtoon","webtoon","en"),parser=source("yomi_webtoon","yomi-parser","en");List<SourceInfo> sources=Arrays.asList(parser,nativeSource);
  assertEquals("linewebtoon",SourceIdentity.replacement("https://webtoons.com","en",sources,Collections.emptyMap()));assertEquals("yomi_webtoon",SourceIdentity.replacement("https://webtoons.com","en",sources,Map.of("yomi_webtoon",5L,"linewebtoon",1L)));}
 @Test public void installedProviderHasOneSourcesRowWithoutRemovingOtherIds(){SourceInfo old=source("linewebtoon","webtoon","en"),plugin=source("yomi_webtoon","mihon","en");List<SourceInfo> registry=new ArrayList<>(Arrays.asList(old,plugin));List<SourceInfo> shown=SourceIdentity.displayed(registry,Set.of(plugin.id),Map.of(old.id,100L));assertEquals(1,shown.size());assertEquals(plugin.id,shown.get(0).id);assertEquals(2,registry.size());}
 @Test public void installedLanguageCannotMakePluginDisappear(){SourceInfo plugin=source("installed","mihon","es");assertTrue(SourceIdentity.listed(plugin,Set.of("installed"),Set.of("en")));assertFalse(SourceIdentity.listed(plugin,Collections.emptySet(),Set.of("en")));}
 @Test public void differentLanguagesAreNotCollapsed(){List<SourceInfo> shown=SourceIdentity.displayed(Arrays.asList(source("en","webtoon","en"),source("es","webtoon","es")),Collections.emptySet(),Collections.emptyMap());assertEquals(2,shown.size());}
 @Test public void replacementNeverMatchesDisplayNameAlone(){assertNull(SourceIdentity.replacement("https://other.example","en",List.of(source("old","webtoon","en")),Collections.emptyMap()));}
}
