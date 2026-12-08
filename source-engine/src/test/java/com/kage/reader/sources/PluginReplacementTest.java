package com.kage.reader.sources;
import com.kage.reader.sources.repo.*;
import org.junit.Test;
import static org.junit.Assert.*;
import java.util.*;
import java.nio.file.*;
public class PluginReplacementTest {
 private SourceInfo info(String id,String name,String site,String lang,String engine){return new SourceInfo.Builder(id,name).baseUrl(site).language(lang).engine(engine).build();}
 @Test public void vortexPluginUsesExistingSourceId(){
  SourceInfo old=info("yomi_vortexscans","VortexScans","https://vortexscans.org","en","yomi-parser");
  assertEquals(old.id,SourceIdentity.replacement("https://vortexscans.org/","en",Arrays.asList(old),Collections.emptyMap()));
 }
 @Test public void displayedKeepsOnlyPluginEvenWithOldDuplicateIds(){
  SourceInfo old=info("yomi_vortexscans","VortexScans","https://vortexscans.org","en","yomi-parser");
  SourceInfo plugin=info("ext_2569537307918671295","Vortex Scans","https://vortexscans.org/","en","mihon");
  List<SourceInfo> rows=SourceIdentity.displayed(Arrays.asList(old,plugin),new HashSet<>(Arrays.asList(plugin.id)),Collections.singletonMap(old.id,1000L));
  assertEquals(1,rows.size());assertEquals(plugin.id,rows.get(0).id);
 }
 @Test public void aliasesReplaceButDifferentLanguagePathPortAndSiteDoNot(){
  assertEquals(SourceIdentity.key("https://vortexscans.org","en"),SourceIdentity.key("https://www.vortexcomics.org/","EN"));
  assertEquals(SourceIdentity.key("https://vortexscans.org","en"),SourceIdentity.key("https://vortexscans.io","en"));
  assertFalse(SourceIdentity.sameSite("https://vortexscans.org","https://vortexscans.org","en","es"));
  assertFalse(SourceIdentity.sameSite("https://vortexscans.org/a","https://vortexscans.org/b","en","en"));
  assertFalse(SourceIdentity.sameSite("https://vortexscans.org","https://vortexscans.org:8080","en","en"));
  assertFalse(SourceIdentity.sameSite("https://vortexscans.org","https://vortex-scans.org","en","en"));
  assertFalse(SourceIdentity.sameSite("https://vortexscans.org","https://vortexscans.org","",""));
 }
 @Test public void uninstallRestoresBuiltinWithoutChangingRecords(){
  SourceInfo old=info("yomi_vortexscans","VortexScans","https://vortexscans.org","en","yomi-parser");
  assertEquals(old.id,SourceIdentity.displayed(Arrays.asList(old),Collections.emptySet(),Collections.emptyMap()).get(0).id);
 }
 @Test public void realCapturedVortexMatchesBuiltinDespiteNameSpacing()throws Exception{
  String url="https://raw.githubusercontent.com/keiyoushi/extensions/repo/index.pb";
  byte[] b=Files.readAllBytes(Paths.get("src/test/resources/extensions/keiyoushi-2026-12-07.pb"));
  RepositoryIndex idx=RepositoryIndex.parse(ExtensionIndex.decode(b,url),url);
  SourceInfo old=info("yomi_vortexscans","VortexScans","https://vortexscans.org","en","yomi-parser");
  PluginEntry vortex=null;for(PluginEntry e:idx.entries)if("Vortex Scans".equals(e.name)&&"en".equals(e.lang))vortex=e;
  assertNotNull(vortex);assertEquals(old.id,SourceIdentity.replacement(vortex.site,vortex.lang,Arrays.asList(old),Collections.emptyMap()));
 }
}
