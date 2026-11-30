package com.kage.reader.sources;

import com.google.gson.*;
import java.net.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Opt-in live HTTP run for the two new platforms. Never part of check; no device claim. */
public final class NewPlatformLiveCheck {
    public static void main(String[] args)throws Exception{
        JsonObject out=new JsonObject();HttpClient http=new HttpClient(10000,30000,2,800);CancellationToken t=new CancellationToken();
        Map<String,ConnectorProfile> ps=ConnectorFactory.profiles();
        try{
            ConnectorProfile p=ps.get("mgeko");SourceInfo i=new SourceInfo.Builder("mgeko","Mgeko").baseUrl("https://www.mgeko.cc").build();MgekoSource s=new MgekoSource(i,http,p);
            PageResult<MangaEntry> list=s.getPopular(1,t);MangaEntry m=list.items.get(0);MangaDetails d=s.getDetails(m.id,t);List<ChapterEntry> cs=s.getChapters(m.id,t);ChapterEntry c=cs.get(0);List<String> pages=s.getPages(m.id,c.id,t);
            out.add("mgeko",r(list.items.size(),d.title,cs.size(),pages.size(),imageOk(pages.get(0))));
        }catch(Exception e){out.add("mgeko",fail(e));}
        try{
            ConnectorProfile p=ps.get("linewebtoon");SourceInfo i=new SourceInfo.Builder("linewebtoon","WEBTOON").baseUrl("https://webtoons.com").build();WebtoonSource s=new WebtoonSource(i,http,p);
            PageResult<MangaEntry> list=s.getPopular(1,t);MangaEntry m=list.items.get(0);MangaDetails d=s.getDetails(m.id,t);List<ChapterEntry> cs=s.getChapters(m.id,t);String ch=null;for(ChapterEntry c:cs)if(c.id.contains("title_no="+m.id+"&")){ch=c.id;break;}List<String> pages=s.getPages(m.id,ch,t);
            out.add("linewebtoon",r(list.items.size(),d.title,cs.size(),pages.size(),imageOk(pages.get(0))));
        }catch(Exception e){out.add("linewebtoon",fail(e));}
        String json=new GsonBuilder().setPrettyPrinting().create().toJson(out);System.out.println(json);Files.write(Paths.get(args.length>0?args[0]:"build/new-platform-live.json"),json.getBytes(StandardCharsets.UTF_8));
    }
    static JsonObject r(int cards,String title,int chapters,int pages,String image){JsonObject o=new JsonObject();o.addProperty("catalogueCards",cards);o.addProperty("title",title);o.addProperty("chapters",chapters);o.addProperty("pages",pages);o.addProperty("firstImage",image);o.addProperty("checkedAt",java.time.Instant.now().toString());return o;}
    static JsonObject fail(Exception e){JsonObject o=new JsonObject();o.addProperty("error",e.getClass().getSimpleName()+": "+e.getMessage());o.addProperty("checkedAt",java.time.Instant.now().toString());return o;}
    static String imageOk(String u)throws Exception{HttpURLConnection c=(HttpURLConnection)new URL(u).openConnection();c.setRequestProperty("User-Agent","Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/124 Safari/537.36");c.setRequestProperty("Referer",u.startsWith("https://webtoon-phinf")?"https://www.webtoons.com/":"https://www.mgeko.cc/");c.setConnectTimeout(10000);c.setReadTimeout(20000);int code=c.getResponseCode();String type=c.getContentType();c.disconnect();return code+" "+(type==null?"?":type);}
}
