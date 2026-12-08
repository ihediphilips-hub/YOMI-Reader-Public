package com.kage.reader.sources;
import com.kage.reader.sources.repo.*;
import java.nio.file.*;
import java.util.*;
public final class ExtensionCompatibilityTest {
 private static int checks;
 private static void check(boolean ok,String message){checks++;if(!ok)throw new AssertionError(message);}
 public static void main(String[] args)throws Exception {
  String url="https://raw.githubusercontent.com/keiyoushi/extensions/repo/index.pb";
  check(RepositoryUrl.normalize("keiyoushi").equals(url),"simple repo name");
  check(RepositoryUrl.normalize("keiyoushi/extensions").equals(url),"owner/repo shortcut");
  check(RepositoryUrl.normalize("https://github.com/keiyoushi/extensions/raw/repo/index.pb").equals(url),"official link");
  check(RepositoryUrl.normalize("https://raw.githubusercontent.com/keiyoushi/extensions/repo/index.min.json").equals(url),"old link upgrade");
  check(RepositoryUrl.normalize("https://github.com/example/plugins/blob/main/index.json").equals("https://raw.githubusercontent.com/example/plugins/main/index.json"),"GitHub raw normalization");
  byte[] captured=Files.readAllBytes(Paths.get(args[0]));String decoded=ExtensionIndex.decode(captured,url);RepositoryIndex index=RepositoryIndex.parse(decoded,url);
  check(index.name.equals("Keiyoushi"),"actual repository name");check(index.entries.size()>100,"real source listing, not outdated notice");
  Set<String> ids=new HashSet<>();for(PluginEntry entry:index.entries){
   check(entry.isExtension(),"extension kind");check(entry.extensionLib.equals("1.6"),"supported API only");check(ids.add(entry.id),"unique IDs");check(entry.apkUrl.startsWith("https://"),"secure APK link");check(entry.signingKey.equals("9add655a78e96c4ec7a53ef89dccb557cb5d767489fac5e785d671a5a75d4da2"),"captured official signer");
  }
  for(byte[] bad:new byte[][]{new byte[0],new byte[]{0},new byte[]{10,127},Arrays.copyOf(captured,12)}){try{ExtensionIndex.decode(bad,url);throw new AssertionError("Malformed file accepted");}catch(java.io.IOException expected){checks++;}}
  check(SourceIdentity.key("https://WWW.example.org/","EN").equals(SourceIdentity.key("https://example.org","en")),"host/slash/language normalization");
  check(!SourceIdentity.key("https://example.org","en").equals(SourceIdentity.key("https://example.org","es")),"different language retained");
  check(!SourceIdentity.key("https://example.org/a","en").equals(SourceIdentity.key("https://example.org/b","en")),"different website path retained");
  check(SourceIdentity.key("https://example.org","").isEmpty(),"unknown language not auto-merged");
  SourceInfo old=new SourceInfo.Builder("old_id","Same Website").baseUrl("https://example.org/").language("en").build();
  check("old_id".equals(SourceIdentity.match("https://www.example.org","EN",Arrays.asList(old))),"website match keeps existing source ID");
  SourceInfo sameName=new SourceInfo.Builder("other","Same Website").baseUrl("https://different.org").language("en").build();
  check(SourceIdentity.match("https://not-same.org","en",Arrays.asList(old,sameName))==null,"never match names alone");
  SourceInfo ambiguous=new SourceInfo.Builder("third","Mirror").baseUrl("https://example.org").language("en").build();
  check(SourceIdentity.match("https://example.org","en",Arrays.asList(old,ambiguous))==null,"ambiguous identities never guessed");
  System.out.println("ExtensionCompatibilityTest: "+checks+" checks passed; "+index.entries.size()+" captured API-1.6 sources parsed. APK execution is not covered.");
 }
}
