package com.kage.reader.sources;
import com.kage.reader.sources.repo.*;
import org.junit.Test;
import static org.junit.Assert.*;
import java.util.*;
import java.nio.file.*;
public class SourceAutoUpdatePolicyTest {
 private PluginEntry e(long code){PluginEntry e=new PluginEntry();e.id="one";e.engine="mihon";e.versionCode=code;e.version="1.0."+code;e.packageName="eu.test.one";e.externalSourceId=10;e.signingKey="trusted";e.repoUrl="https://example.org/index.json";return e;}
 @Test public void onlyNewerInstalledSameSignerPackageAndSourceCanUpdate(){
  PluginEntry have=e(1),offer=e(2);assertTrue(SourceUpdatePolicy.eligible(have,offer));
  assertFalse(SourceUpdatePolicy.eligible(null,offer));assertFalse(SourceUpdatePolicy.eligible(have,e(1)));assertFalse(SourceUpdatePolicy.eligible(e(3),offer));
  offer.signingKey="tampered";assertFalse(SourceUpdatePolicy.eligible(have,offer));offer=e(2);offer.packageName="another";assertFalse(SourceUpdatePolicy.eligible(have,offer));
  offer=e(2);offer.externalSourceId=11;assertFalse(SourceUpdatePolicy.eligible(have,offer));offer=e(2);offer.id="new";assertFalse(SourceUpdatePolicy.eligible(have,offer));
  have.signingKey="";offer=e(2);offer.signingKey="";assertFalse(SourceUpdatePolicy.eligible(have,offer));
 }
 @Test public void highestSafeVersionWinsAndNewSourcesNeverInstall(){
  PluginEntry newSource=e(8);newSource.id="not-installed";
  PluginEntry tampered=e(100);tampered.signingKey="wrong";
  List<PluginEntry> plan=SourceUpdatePolicy.plan(Arrays.asList(e(1)),Arrays.asList(e(2),e(3),tampered,newSource));assertEquals(1,plan.size());assertEquals(3,plan.get(0).versionCode);
 }
 @Test public void declarativeSourcesStayOnTheirApprovedRepository(){
  PluginEntry have=e(1),offer=e(2);have.engine=offer.engine="madara";assertTrue(SourceUpdatePolicy.eligible(have,offer));offer.repoUrl="https://evil.org/index.json";assertFalse(SourceUpdatePolicy.eligible(have,offer));
 }
 @Test public void completeCapturedIndexPlansNoFreshInstalls()throws Exception{
  String repo="https://raw.githubusercontent.com/keiyoushi/extensions/repo/index.pb";
  byte[] data=Files.readAllBytes(Paths.get("src/test/resources/extensions/keiyoushi-2026-12-07.pb"));RepositoryIndex idx=RepositoryIndex.parse(ExtensionIndex.decode(data,repo),repo);
  assertTrue(idx.entries.size()>100);assertTrue(SourceUpdatePolicy.plan(Collections.emptyList(),idx.entries).isEmpty());
  int checked=0;for(PluginEntry offer:idx.entries){assertFalse(SourceUpdatePolicy.eligible(offer,offer));PluginEntry have=e(offer.versionCode-1);have.id=offer.id;have.engine=offer.engine;have.packageName=offer.packageName;have.externalSourceId=offer.externalSourceId;have.signingKey=offer.signingKey;assertTrue(SourceUpdatePolicy.eligible(have,offer));checked++;}assertEquals(idx.entries.size(),checked);
 }

 private com.kage.reader.sources.SourceInfo nativeInfo(String site){return new com.kage.reader.sources.SourceInfo.Builder("yomi_site","Site").baseUrl(site).language("en").engine("yomi-parser").build();}
 private PluginEntry official(String site,long code){PluginEntry o=e(code);o.id="ext_"+code;o.site=site;o.lang="en";o.versionCode=code;o.version="1.0."+code;o.packageName="eu.test."+code;o.externalSourceId=code;o.signingKey=SourceUpdatePolicy.OFFICIAL_KEY;o.repoUrl=SourceUpdatePolicy.OFFICIAL_REPO;return o;}
 @Test public void trustedMatchingBuiltinIsReplacedOneAtATime(){
  String site="https://example.org";PluginEntry a=official(site,2),b=official(site,3);
  List<PluginEntry> plan=SourceUpdatePolicy.plan(Collections.emptyList(),Arrays.asList(a,b),Arrays.asList(nativeInfo(site)),Collections.emptySet());
  assertEquals(1,plan.size());assertEquals(3,plan.get(0).versionCode);
 }
 @Test public void untrustedOtherRepositoryAndUnrelatedSitesAreNotAutoInstalled(){
  String site="https://example.org";
  PluginEntry wrongKey=official(site,2);wrongKey.signingKey="other";
  PluginEntry wrongRepo=official(site,2);wrongRepo.repoUrl="https://evil.org/index.json";
  PluginEntry unrelated=official("https://unrelated.example.org",2);
  PluginEntry declarative=official(site,2);declarative.engine="madara";declarative.repoUrl="https://evil.org/index.json";
  List<PluginEntry> plan=SourceUpdatePolicy.plan(Collections.emptyList(),Arrays.asList(wrongKey,wrongRepo,unrelated,declarative),Arrays.asList(nativeInfo(site)),Collections.emptySet());
  assertTrue(plan.isEmpty());
 }
 @Test public void occupiedWebsiteIsNotReplacedOrDuplicated(){
  String site="https://example.org";PluginEntry installed=official(site,1);
  List<PluginEntry> plan=SourceUpdatePolicy.plan(Arrays.asList(installed),Arrays.asList(official(site,2)),Arrays.asList(nativeInfo(site)),Collections.emptySet());
  assertTrue(plan.isEmpty());
  assertTrue(SourceUpdatePolicy.plan(Collections.emptyList(),Arrays.asList(official(site,2)),Arrays.asList(nativeInfo(site)),Collections.singleton("ext_2")).isEmpty());
 }
 @Test public void realCapturedVortexQueuesBuiltinWithoutInstalledPlugin()throws Exception{
  byte[] data=Files.readAllBytes(Paths.get("src/test/resources/extensions/keiyoushi-2026-12-07.pb"));RepositoryIndex index=RepositoryIndex.parse(ExtensionIndex.decode(data,SourceUpdatePolicy.OFFICIAL_REPO),SourceUpdatePolicy.OFFICIAL_REPO);
  PluginEntry vortex=null;for(PluginEntry offer:index.entries)if("Vortex Scans".equals(offer.name)&&"en".equals(offer.lang))vortex=offer;assertNotNull(vortex);
  List<PluginEntry> plan=SourceUpdatePolicy.plan(Collections.emptyList(),index.entries,Arrays.asList(nativeInfo("https://vortexscans.org")),Collections.emptySet());
  assertEquals(1,plan.size());assertEquals(vortex.id,plan.get(0).id);assertTrue(SourceUpdatePolicy.replacementEligible(vortex,nativeInfo("https://vortexscans.org")));
 }

}
