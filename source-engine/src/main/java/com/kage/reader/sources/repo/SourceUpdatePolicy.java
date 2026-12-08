package com.kage.reader.sources.repo;
import java.util.*;
/** Existing-plugin updates and same-site/language built-in replacements; unrelated sources never auto-install. */
public final class SourceUpdatePolicy {
 private SourceUpdatePolicy(){}
 public static final String OFFICIAL_REPO="https://raw.githubusercontent.com/keiyoushi/extensions/repo/index.pb";
 public static final String OFFICIAL_KEY="9add655a78e96c4ec7a53ef89dccb557cb5d767489fac5e785d671a5a75d4da2";
 public static boolean eligible(PluginEntry have,PluginEntry offer){
  if(have==null||offer==null||!Objects.equals(have.id,offer.id)||!Objects.equals(have.engine,offer.engine))return false;
  if(have.isExtension())return have.versionCode<offer.versionCode && have.externalSourceId==offer.externalSourceId && Objects.equals(have.packageName,offer.packageName) && have.signingKey!=null&&!have.signingKey.isEmpty()&&have.signingKey.equals(offer.signingKey);
  return Objects.equals(have.repoUrl,offer.repoUrl)&&Versions.compare(offer.version,have.version)>0;
 }
 /** A first executable replacement must come from the official repository and carry the built-in trusted key. */
 public static boolean replacementEligible(PluginEntry offer,com.kage.reader.sources.SourceInfo builtin){
  if(offer==null||builtin==null||!SourceIdentity.sameSite(offer.site,builtin.baseUrl,offer.lang,builtin.language))return false;
  if(offer.isExtension())return OFFICIAL_REPO.equals(offer.repoUrl)&&OFFICIAL_KEY.equals(offer.signingKey)&&offer.versionCode>0&&offer.packageName!=null&&!offer.packageName.isEmpty()&&offer.externalSourceId>0;
  return RepositoryIndex.ENGINES.contains(offer.engine)&&OFFICIAL_REPO.equals(offer.repoUrl);
 }
 public static List<PluginEntry> plan(List<PluginEntry> installed,List<PluginEntry> offered){
  Map<String,PluginEntry> best=new LinkedHashMap<>();Map<String,PluginEntry> current=new HashMap<>();for(PluginEntry h:installed)current.put(h.id,h);
  for(PluginEntry o:offered)if(eligible(current.get(o.id),o)){PluginEntry b=best.get(o.id);if(b==null||(o.isExtension()?o.versionCode>b.versionCode:Versions.compare(o.version,b.version)>0))best.put(o.id,o);}
  return new ArrayList<>(best.values());
 }
 /** One offer per native website/language; never replaces an occupied website or unrelated source. */
 public static List<PluginEntry> plan(List<PluginEntry> installed,List<PluginEntry> offered,List<com.kage.reader.sources.SourceInfo> builtins,Set<String> excluded){
  Map<String,com.kage.reader.sources.SourceInfo> nativeSites=new LinkedHashMap<>();
  for(com.kage.reader.sources.SourceInfo info:builtins){String key=SourceIdentity.key(info.baseUrl,info.language);if(!key.isEmpty())nativeSites.putIfAbsent(key,info);}
  Set<String> occupied=new HashSet<>(),ids=new HashSet<>();
  for(PluginEntry have:installed){occupied.add(SourceIdentity.key(have.site,have.lang));ids.add(have.id);}
  List<PluginEntry> result=new ArrayList<>();
  for(PluginEntry offer:plan(installed,offered))if(!excluded.contains(offer.id))result.add(offer);
  Map<String,PluginEntry> replacements=new LinkedHashMap<>();
  for(PluginEntry offer:offered){
   String key=SourceIdentity.key(offer.site,offer.lang);
   if(ids.contains(offer.id)||occupied.contains(key)||excluded.contains(offer.id)||!replacementEligible(offer,nativeSites.get(key)))continue;
   PluginEntry old=replacements.get(key);
   if(old==null||(offer.isExtension()&&old.isExtension()?offer.versionCode>old.versionCode:Versions.compare(offer.version,old.version)>0))replacements.put(key,offer);
  }
  result.addAll(replacements.values());return result;
 }
}
