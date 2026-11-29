package com.kage.reader.sources;

import com.google.gson.*;
import java.net.URI;
import java.net.URLEncoder;
import java.util.*;
import org.jsoup.Jsoup;

/** Read-only public MangaDex API. No login, external/locked chapter bypass or web scraping. */
public final class MangaDexSource implements MangaSource {
    private static final String API="https://api.mangadex.org";
    private static final Object RATE_LOCK=new Object();
    private static long nextApi,nextAtHome;
    private final SourceInfo info;
    private final HttpClient http;
    private final Map<String,String> chapterOwners=new java.util.concurrent.ConcurrentHashMap<>();
    public MangaDexSource(SourceInfo i,HttpClient h,ConnectorProfile p){info=i;http=h;}
    public SourceInfo getInfo(){return info;}
    public Map<String,String> getImageHeaders(){Map<String,String> h=new HashMap<>();h.put("User-Agent","YOMI/0.5.2 (Android manga reader; MangaDex public API)");h.put("Referer","https://mangadex.org/");return h;}
    static String uuid(String id)throws SourceException {
        if(id==null || !id.matches("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}"))throw SourceException.parse("Invalid MangaDex identifier",null);
        return id.toLowerCase(Locale.ROOT);
    }
    private static void throttle(boolean atHome,CancellationToken t)throws SourceException {
        synchronized(RATE_LOCK){
            long now=System.nanoTime()/1_000_000L,when=Math.max(nextApi,atHome?nextAtHome:0);
            while(now<when){t.throwIfCancelled();try{Thread.sleep(Math.min(50,when-now));}catch(InterruptedException e){Thread.currentThread().interrupt();throw SourceException.cancelled();}now=System.nanoTime()/1_000_000L;}
            t.throwIfCancelled();nextApi=now+300;if(atHome)nextAtHome=now+1600;
        }
    }
    private JsonObject request(String route,CancellationToken t)throws SourceException {
        throttle(route.startsWith("/at-home/"),t);
        HttpClient.TextResponse r=http.getText(API+route,getImageHeaders(),t);
        if(!r.finalUrl.startsWith(API+"/"))throw SourceException.parse("MangaDex API redirect left its host",null);
        try{return checked(JsonParser.parseString(r.text).getAsJsonObject());}catch(SourceException e){throw e;}catch(Exception e){throw SourceException.parse("Invalid MangaDex JSON response",e);}
    }
    static JsonObject checked(JsonObject o)throws SourceException {
        if(!"ok".equals(str(o,"result")))throw SourceException.parse("MangaDex API did not return an OK result",null);return o;
    }
    static String str(JsonObject o,String key){return o!=null && o.has(key) && !o.get(key).isJsonNull()?o.get(key).getAsString():"";}
    private static String english(JsonObject o){if(o==null || o.size()==0)return "";if(o.has("en"))return str(o,"en");return o.entrySet().iterator().next().getValue().getAsString();}
    private static JsonArray arr(JsonObject o,String k){return o!=null && o.has(k) && o.get(k).isJsonArray()?o.getAsJsonArray(k):new JsonArray();}
    static String title(JsonObject manga){JsonObject a=manga.getAsJsonObject("attributes"),title=a.getAsJsonObject("title");if(title!=null && title.has("en"))return str(title,"en");for(JsonElement v:arr(a,"altTitles")){JsonObject alt=v.getAsJsonObject();if(alt.has("en"))return str(alt,"en");}return english(title);}
    static String cover(JsonObject manga)throws SourceException {
        for(JsonElement v:arr(manga,"relationships")){JsonObject rel=v.getAsJsonObject();if(!"cover_art".equals(str(rel,"type")))continue;JsonObject a=rel.getAsJsonObject("attributes");String name=str(a,"fileName");if(name.matches("[A-Za-z0-9._-]+"))return "https://uploads.mangadex.org/covers/"+uuid(str(manga,"id"))+"/"+name+".256.jpg";}
        return null;
    }
    static String listingRoute(int p,String order,String query)throws SourceException {
        if(p<1)throw SourceException.parse("Page index must be positive",null);
        long offset=(long)(p-1)*20;if(offset>=10000)throw SourceException.unsupported("MangaDex listing beyond the API result limit; narrow your search");
        String q="";try{if(query!=null)q="&title="+URLEncoder.encode(query,"UTF-8");}catch(Exception e){throw SourceException.parse("Cannot encode search",e);}
        return "/manga?limit=20&offset="+offset+"&order["+order+"]=desc&includes[]=cover_art&availableTranslatedLanguage[]=en&contentRating[]=safe&contentRating[]=suggestive"+q;
    }
    public PageResult<MangaEntry> getPopular(int p,CancellationToken t)throws SourceException{return parseListing(request(listingRoute(p,"followedCount",null),t));}
    public PageResult<MangaEntry> getLatest(int p,CancellationToken t)throws SourceException{return parseListing(request(listingRoute(p,"latestUploadedChapter",null),t));}
    public PageResult<MangaEntry> search(String q,int p,CancellationToken t)throws SourceException{return parseListing(request(listingRoute(p,"relevance",q),t));}
    PageResult<MangaEntry> parseListing(JsonObject response)throws SourceException {
        checked(response);List<MangaEntry> out=new ArrayList<>();Set<String> seen=new HashSet<>();
        for(JsonElement v:arr(response,"data")){JsonObject m=v.getAsJsonObject();String id=uuid(str(m,"id")),title=title(m);if(title.isEmpty())throw SourceException.parse("MangaDex title missing",null);if(seen.add(id))out.add(new MangaEntry(info.id,id,title,cover(m)));}
        int offset=response.get("offset").getAsInt(),limit=response.get("limit").getAsInt(),total=response.get("total").getAsInt();return new PageResult<>(out,offset+limit<Math.min(total,10000));
    }
    public MangaDetails getDetails(String id,CancellationToken t)throws SourceException{return parseDetails(request("/manga/"+uuid(id)+"?includes[]=cover_art&includes[]=author&includes[]=artist",t));}
    MangaDetails parseDetails(JsonObject response)throws SourceException {
        checked(response);JsonObject m=response.getAsJsonObject("data"),a=m.getAsJsonObject("attributes");uuid(str(m,"id"));MangaDetails d=new MangaDetails();d.title=title(m);d.coverUrl=cover(m);d.description=Jsoup.parse(english(a.getAsJsonObject("description"))).text();d.status=HtmlSource.status(str(a,"status"));d.releaseInformation=str(a,"year");
        for(JsonElement x:arr(a,"altTitles"))for(Map.Entry<String,JsonElement> y:x.getAsJsonObject().entrySet())if(!d.alternateTitles.contains(y.getValue().getAsString()))d.alternateTitles.add(y.getValue().getAsString());
        for(JsonElement x:arr(a,"tags")){String n=english(x.getAsJsonObject().getAsJsonObject("attributes").getAsJsonObject("name"));if(!n.isEmpty())d.genres.add(n);}
        List<String> authors=new ArrayList<>(),artists=new ArrayList<>();for(JsonElement x:arr(m,"relationships")){JsonObject rel=x.getAsJsonObject();String n=str(rel.getAsJsonObject("attributes"),"name");if(!n.isEmpty()){if("author".equals(str(rel,"type")))authors.add(n);if("artist".equals(str(rel,"type")))artists.add(n);}}
        d.author=String.join(", ",authors);d.artist=String.join(", ",artists);d.description+="\n\nMangaDex • https://mangadex.org/title/"+uuid(str(m,"id"))+"\nChapter labels credit the scanlation groups. External, empty and unavailable chapters are excluded.";return d;
    }
    public List<ChapterEntry> getChapters(String id,CancellationToken t)throws SourceException {
        String mid=uuid(id);List<ChapterEntry> all=new ArrayList<>();Set<String> seen=new HashSet<>();int offset=0;
        do {
            t.throwIfCancelled();JsonObject r=request("/manga/"+mid+"/feed?limit=500&offset="+offset+"&translatedLanguage[]=en&order[chapter]=desc&order[volume]=desc&includeExternalUrl=0&includeFutureUpdates=0&includeEmptyPages=0&includes[]=scanlation_group",t);
            for(ChapterEntry c:parseChapters(r)){if(seen.add(c.id)){all.add(c);chapterOwners.put(c.id,mid);}}
            int count=arr(r,"data").size();offset+=count;int total=r.get("total").getAsInt();if(offset>=total || count==0)break;if(offset>=10000)throw SourceException.unsupported("MangaDex chapter list exceeds API limit");
        }while(true);
        if(all.isEmpty())throw SourceException.unsupported("MangaDex has no hosted English chapters for this title \u2014 chapters may link to the official publisher or be unavailable. Open the publisher website or try another source.");
        return all;
    }
    List<ChapterEntry> parseChapters(JsonObject r)throws SourceException {
        checked(r);List<ChapterEntry> out=new ArrayList<>();Set<String> seen=new HashSet<>();for(JsonElement v:arr(r,"data")){JsonObject c=v.getAsJsonObject(),a=c.getAsJsonObject("attributes");if(!str(a,"externalUrl").isEmpty() || !"en".equals(str(a,"translatedLanguage")) || a.has("isUnavailable") && a.get("isUnavailable").getAsBoolean() || !a.has("pages") || a.get("pages").getAsInt()<=0)continue;
            String id=uuid(str(c,"id"));if(!seen.add(id))continue;String ch=str(a,"chapter"),vol=str(a,"volume"),name=(vol.isEmpty()?"":"Vol. "+vol+" ")+"Chapter "+(ch.isEmpty()?"Extra":ch)+(str(a,"title").isEmpty()?"":" — "+str(a,"title"));
            List<String> groups=new ArrayList<>();for(JsonElement x:arr(c,"relationships")){JsonObject rel=x.getAsJsonObject();if("scanlation_group".equals(str(rel,"type"))){String n=str(rel.getAsJsonObject("attributes"),"name");if(!n.isEmpty())groups.add(n);}}
            // Do not display uncredited hosted work if group attribution is missing.
            if(groups.isEmpty())continue;name+=" • "+String.join(", ",groups);double num;try{num=Double.parseDouble(ch);}catch(Exception e){num=Double.NaN;}long date=0;try{date=java.time.OffsetDateTime.parse(str(a,"publishAt")).toInstant().toEpochMilli();}catch(Exception ignored){}out.add(new ChapterEntry(id,name,num,date));
        }return out;
    }
    public List<String> getPages(String manga,String chapter,CancellationToken t)throws SourceException {
        String mid=uuid(manga),cid=uuid(chapter);
        if(!mid.equals(chapterOwners.get(cid))){
            JsonObject response=request("/chapter/"+cid+"?includes[]=scanlation_group",t);
            validateChapterOwner(response,mid);chapterOwners.put(cid,mid);
        }
        return parsePages(request("/at-home/server/"+cid,t));
    }
    void validateChapterOwner(JsonObject response,String manga)throws SourceException {
        checked(response);JsonObject c=response.getAsJsonObject("data");String mid=uuid(manga);boolean owned=false;
        for(JsonElement v:arr(c,"relationships")){JsonObject rel=v.getAsJsonObject();if("manga".equals(str(rel,"type"))&&mid.equals(str(rel,"id")))owned=true;}
        JsonObject feed=new JsonObject();feed.addProperty("result","ok");JsonArray entries=new JsonArray();entries.add(c);feed.add("data",entries);
        if(!owned || parseChapters(feed).isEmpty())throw SourceException.unsupported("This chapter is not hosted, credited and available for the requested MangaDex series");
    }
    List<String> parsePages(JsonObject r)throws SourceException {
        checked(r);String base=str(r,"baseUrl");URI u;try{u=URI.create(base);}catch(Exception e){throw SourceException.parse("Invalid MangaDex page server",e);}String host=u.getHost();
        if(!"https".equals(u.getScheme()) || u.getUserInfo()!=null || u.getPort()!=-1 && u.getPort()!=443 || host==null || !(host.equals("uploads.mangadex.org") || host.endsWith(".mangadex.network")))throw SourceException.parse("Unexpected MangaDex page server",null);
        JsonObject ch=r.getAsJsonObject("chapter");String hash=str(ch,"hash");if(!hash.matches("[a-fA-F0-9]{32}"))throw SourceException.parse("Empty or invalid hosted chapter hash",null);
        LinkedHashSet<String> out=new LinkedHashSet<>();for(JsonElement v:arr(ch,"data")){String file=v.getAsString();if(!file.matches("[A-Za-z0-9._-]+"))throw SourceException.parse("Unsafe MangaDex page name",null);out.add(base.replaceAll("/+$","")+"/data/"+hash+"/"+file);}
        if(out.isEmpty())throw SourceException.unsupported("No hosted MangaDex pages (external or removed chapter)");return new ArrayList<>(out);
    }
}
