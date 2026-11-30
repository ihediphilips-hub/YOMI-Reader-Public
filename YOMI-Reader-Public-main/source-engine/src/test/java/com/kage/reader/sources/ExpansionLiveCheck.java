package com.kage.reader.sources;
import com.google.gson.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;

/** Opt-in native-JVM public smoke. Fixture IDs select samples; responses are fetched live. */
public final class ExpansionLiveCheck {
    interface Work{Object run()throws Exception;}
    static void step(Map<String,Object> out,String name,Work w){try{out.put(name,w.run());}catch(Exception e){SourceException x=SourceException.wrap(e);out.put(name,Map.of("result","FAIL","kind",x.kind.name(),"httpCode",x.httpCode,"message",x.getMessage()));}}
    static Map<String,Object> sample(ConnectorProfile p)throws Exception{
        SourceInfo i=new SourceInfo.Builder(p.sourceId,p.sourceId).baseUrl(p.sourceId.equals("manga3asq")?"https://3asq.online":"https://"+p.hosts[0]).build();
        HttpClient http=new HttpClient(7000,12000,1,0);http.setInteractiveVerification(false);MangaSource source=ConnectorFactory.create(i,http,p);CancellationToken t=new CancellationToken();
        Map<String,Object> out=new LinkedHashMap<>();out.put("sourceId",p.sourceId);out.put("deviceTest",false);final List<String>[] pages=new List[]{null};final MangaEntry[] entry={null};final ChapterEntry[] chapter={null};
        String sampleId;
        if(p.sourceId.equals("mangadex"))sampleId=ExpansionSelfTest.json("mangadex-details.json").getAsJsonObject("data").get("id").getAsString();
        else if(p.sourceId.equals("dynasty"))sampleId="/series/i_want_to_touch_is_how_love_starts";
        else {JsonArray manifest=JsonParser.parseString(ExpansionSelfTest.read("manifest.json")).getAsJsonArray();String url=null;for(JsonElement x:manifest){JsonObject v=x.getAsJsonObject();if(v.has("expectedTitle")&&p.sourceId.equals(v.get("sourceId").getAsString()))url=v.get("finalUrl").getAsString();}java.net.URI u=java.net.URI.create(url);sampleId=u.getRawPath()+(u.getRawQuery()==null?"":"?"+u.getRawQuery());}
        final String mid=sampleId;out.put("sampleId",mid);
        step(out,"catalogue",()->{PageResult<MangaEntry> list=source.getPopular(1,t);if(list.items.isEmpty())throw SourceException.parse("Empty catalogue",null);entry[0]=list.items.stream().filter(x->x.id.equals(mid)).findFirst().orElse(list.items.get(0));return Map.of("result","PASS","count",list.items.size(),"hasNext",list.hasNext);});
        step(out,"details",()->{MangaDetails d=source.getDetails(mid,t);if(d.title==null||d.title.isEmpty())throw SourceException.parse("Empty title",null);return Map.of("result","PASS","title",d.title);});
        if(entry[0]!=null&&entry[0].coverUrl!=null)step(out,"coverImage",()->image(http,entry[0].coverUrl,source.getImageHeaders(),t));
        step(out,"chapters",()->{List<ChapterEntry> cs=source.getChapters(mid,t);if(cs.isEmpty())throw SourceException.parse("No hosted chapters",null);chapter[0]=p.sourceId.equals("dynasty")?cs.get(cs.size()-1):cs.get(0);return Map.of("result","PASS","count",cs.size(),"sampleChapter",chapter[0].name);});
        if(chapter[0]!=null)step(out,"readingPages",()->{pages[0]=source.getPages(mid,chapter[0].id,t);if(pages[0].isEmpty())throw SourceException.parse("No pages",null);return Map.of("result","PASS","count",pages[0].size());});
        if(pages[0]!=null&&!pages[0].isEmpty())step(out,"firstPageImage",()->image(http,pages[0].get(0),source.getImageHeaders(),t));
        step(out,"cataloguePage2",()->{PageResult<MangaEntry> l=source.getPopular(2,t);if(l.items.isEmpty())throw SourceException.parse("No observed catalogue page2",null);return Map.of("result","PASS","count",l.items.size());});
        if(p.search!=null)step(out,"search",()->{PageResult<MangaEntry> l=source.search(p.sourceId.equals("dynasty")?"love":"One Piece",1,t);if(l.items.isEmpty())throw SourceException.parse("Search empty",null);return Map.of("result","PASS","count",l.items.size());});
        if(p.latest!=null)step(out,"latest",()->{PageResult<MangaEntry> l=source.getLatest(1,t);if(l.items.isEmpty())throw SourceException.parse("Latest empty",null);return Map.of("result","PASS","count",l.items.size());});
        return out;
    }
    static Object image(HttpClient h,String url,Map<String,String> headers,CancellationToken t)throws Exception{
        byte[] bytes=h.getBytes(url,headers,t);java.awt.image.BufferedImage im=javax.imageio.ImageIO.read(new java.io.ByteArrayInputStream(bytes));
        String format=bytes.length>=3&&(bytes[0]&255)==255&&(bytes[1]&255)==216?"JPEG":bytes.length>=8&&(bytes[0]&255)==137&&bytes[1]==80?"PNG":bytes.length>=12&&new String(bytes,0,4,java.nio.charset.StandardCharsets.US_ASCII).equals("RIFF")&&new String(bytes,8,4,java.nio.charset.StandardCharsets.US_ASCII).equals("WEBP")?"WebP":"unknown";
        if(format.equals("unknown"))throw SourceException.format("Non-image content");return Map.of("result","PASS","bytes",bytes.length,"format",format,"jvmDecoded",im!=null,"androidDecoded",false);
    }
    public static void main(String[] args)throws Exception{
        ExecutorService pool=Executors.newFixedThreadPool(3);List<Future<Map<String,Object>>> work=new ArrayList<>();JsonArray ps=JsonParser.parseString(ExpansionSelfTest.read("profiles.json")).getAsJsonArray();
        for(JsonElement v:ps){ConnectorProfile p=new Gson().fromJson(v,ConnectorProfile.class);work.add(pool.submit(()->sample(p)));}
        List<Map<String,Object>> results=new ArrayList<>();try{for(Future<Map<String,Object>> f:work){Map<String,Object> r=f.get(6,TimeUnit.MINUTES);results.add(r);System.out.println(r);}}finally{pool.shutdownNow();}
        Files.writeString(Path.of(args[0]),new GsonBuilder().setPrettyPrinting().create().toJson(Map.of("checkedAt",java.time.Instant.now().toString(),"mode","native JVM HTTP; one live series per source; Android/WebView not tested","results",results))+"\n");
    }
}
