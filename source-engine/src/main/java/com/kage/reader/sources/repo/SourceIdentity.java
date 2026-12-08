package com.kage.reader.sources.repo;
import com.kage.reader.sources.SourceInfo;
import java.net.URI;
import java.util.*;
/** Conservative identity: website including path + language. Never merge by display name alone. */
public final class SourceIdentity {
 private SourceIdentity(){}
 public static String key(String site,String language){
  if(site==null||language==null||language.trim().isEmpty()||language.equalsIgnoreCase("all"))return "";
  try{URI u=URI.create(site.trim());if(u.getHost()==null||u.getUserInfo()!=null||!("https".equalsIgnoreCase(u.getScheme())||"http".equalsIgnoreCase(u.getScheme())))return "";
   String host=canonicalHost(u.getHost());String path=u.normalize().getPath();if(path==null)path="";path=path.replaceAll("/+$","");
   return host+(u.getPort()>0&&u.getPort()!=443&&u.getPort()!=80?":"+u.getPort():"")+path+"|"+language.trim().toLowerCase(Locale.ROOT);
  }catch(Exception e){return "";}
 }
 /** Explicit historical domains of one provider, not fuzzy name/host matching. */
 private static String canonicalHost(String host){
  String h=host.toLowerCase(Locale.ROOT).replaceFirst("^www\\.","");
  if(Arrays.asList("vortexscans.org","vortexscans.io","vortexcomics.org").contains(h))return "vortexscans.org";
  return h;
 }
 /** Website identity includes language and path; only verified provider-domain aliases collapse. */
 public static boolean sameSite(String a,String b,String langA,String langB){
  if(langA==null||langB==null)return false;
  if(!langA.trim().equalsIgnoreCase(langB.trim()))return false;
  String ka=key(a,langA),kb=key(b,langB);return !ka.isEmpty()&&ka.equals(kb);
 }
 public static String match(String site,String lang,List<SourceInfo> infos){
  String k=key(site,lang);if(k.isEmpty())return null;String id=null;
  for(SourceInfo i:infos)if(k.equals(key(i.baseUrl,i.language))){if(id!=null&&!id.equals(i.id))return null;id=i.id;}
  return id;
 }
 /** Select the displayed provider without deleting or migrating any other source records. */
 public static String replacement(String site,String lang,List<SourceInfo> infos,Map<String,Long> usage){
  String k=key(site,lang);if(k.isEmpty())return null;SourceInfo best=null;
  for(SourceInfo i:infos)if(k.equals(key(i.baseUrl,i.language))){
   if(best==null || better(i,best,usage))best=i;
  }return best==null?null:best.id;
 }
 private static boolean better(SourceInfo a,SourceInfo b,Map<String,Long> usage){
  long aa=usage.getOrDefault(a.id,0L),bb=usage.getOrDefault(b.id,0L);if(aa!=bb)return aa>bb;
  // Prefer the native connector on ties; IDs of other connectors are retained for old records.
  boolean an=!(a.engine!=null&&a.engine.startsWith("yomi")),bn=!(b.engine!=null&&b.engine.startsWith("yomi"));if(an!=bn)return an;
  return a.id.compareTo(b.id)<0;
 }
 public static List<SourceInfo> displayed(List<SourceInfo> infos,Set<String> installed,Map<String,Long> usage){
  Map<String,SourceInfo> rows=new LinkedHashMap<>();
  for(SourceInfo i:infos){String k=key(i.baseUrl,i.language);if(k.isEmpty())k="id:"+i.id;
   SourceInfo old=rows.get(k);if(old==null || (installed.contains(i.id)&&!installed.contains(old.id)) || (installed.contains(i.id)==installed.contains(old.id)&&better(i,old,usage)))rows.put(k,i);
  }return new ArrayList<>(rows.values());
 }
 public static boolean listed(SourceInfo info,Set<String> installed,Set<String> languages){
  return installed.contains(info.id)||languages.contains(info.language==null?"":info.language.toLowerCase(Locale.ROOT));
 }
}
