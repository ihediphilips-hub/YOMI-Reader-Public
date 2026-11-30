package com.kage.reader.sources;

import com.google.gson.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;

/** Opt-in native-JVM smoke for the wave 6 routes. Live public HTTP, no device claim. */
public final class YomiWaveLiveCheck {
    interface Work{Object run()throws Exception;}
    static void step(Map<String,Object> out,String name,Work w){
        try{out.put(name,w.run());}
        catch(Exception e){SourceException x=SourceException.wrap(e);out.put(name,Map.of("result","FAIL","kind",x.kind.name(),"httpCode",x.httpCode,"message",String.valueOf(x.getMessage())));}
    }
    static Map<String,Object> run(JsonObject e){
        String sid=e.get("id").getAsString();
        ConnectorProfile p=ConnectorFactory.profiles().get(sid);
        SourceInfo i=new SourceInfo.Builder(sid,sid).baseUrl(e.get("baseUrl").getAsString()).build();
        HttpClient http=new HttpClient(9000,20000,1,0);http.setInteractiveVerification(false);
        MangaSource source=ConnectorFactory.create(i,http,p);
        CancellationToken t=new CancellationToken();
        Map<String,Object> out=new LinkedHashMap<>();out.put("sourceId",sid);out.put("engine",p.type);out.put("deviceTest",false);
        final MangaEntry[] entry={null};final ChapterEntry[] chapter={null};final List<String>[] pages=new List[]{null};
        step(out,"catalogue",()->{PageResult<MangaEntry> l=source.getPopular(1,t);if(l.items.isEmpty())throw SourceException.parse("Empty catalogue",null);entry[0]=l.items.get(0);return Map.of("result","PASS","count",l.items.size(),"hasNext",l.hasNext);});
        if(entry[0]==null)return out;
        String mid=entry[0].id;
        step(out,"details",()->{MangaDetails d=source.getDetails(mid,t);if(d.title==null||d.title.isEmpty())throw SourceException.parse("Empty title",null);return Map.of("result","PASS","title",d.title);});
        if(entry[0].coverUrl!=null)step(out,"coverImage",()->image(http,entry[0].coverUrl,source.getImageHeaders(),t));
        step(out,"chapters",()->{List<ChapterEntry> cs=source.getChapters(mid,t);if(cs.isEmpty())throw SourceException.parse("No chapters",null);chapter[0]=cs.get(0);return Map.of("result","PASS","count",cs.size());});
        if(chapter[0]!=null)step(out,"readingPages",()->{pages[0]=source.getPages(mid,chapter[0].id,t);if(pages[0].isEmpty())throw SourceException.parse("No pages",null);return Map.of("result","PASS","count",pages[0].size());});
        if(pages[0]!=null&&!pages[0].isEmpty())step(out,"firstPageImage",()->image(http,pages[0].get(0),source.getImageHeaders(),t));
        if(p.search!=null)step(out,"search",()->{PageResult<MangaEntry> l=source.search("one",1,t);if(l.items.isEmpty())throw SourceException.parse("Search empty",null);return Map.of("result","PASS","count",l.items.size());});
        if(p.latest!=null)step(out,"latest",()->{PageResult<MangaEntry> l=source.getLatest(1,t);if(l.items.isEmpty())throw SourceException.parse("Latest empty",null);return Map.of("result","PASS","count",l.items.size());});
        if(Boolean.parseBoolean(String.valueOf(e.has("paginationLimited")&&e.get("paginationLimited").getAsBoolean()))){
            out.put("cataloguePage2",Map.of("result","SKIPPED","reason","site repeats page one for every page number"));
        }else{
            step(out,"cataloguePage2",()->{PageResult<MangaEntry> l=source.getPopular(2,t);if(l.items.isEmpty())throw SourceException.parse("No catalogue page 2",null);return Map.of("result","PASS","count",l.items.size());});
        }
        return out;
    }
    static Object image(HttpClient h,String url,Map<String,String> headers,CancellationToken t)throws Exception{
        byte[] b=h.getBytes(url,headers,t);
        String format=b.length>=3&&(b[0]&255)==255&&(b[1]&255)==216?"JPEG":b.length>=8&&(b[0]&255)==137&&b[1]==80?"PNG":b.length>=12&&new String(b,0,4,StandardCharsets.US_ASCII).equals("RIFF")&&new String(b,8,4,StandardCharsets.US_ASCII).equals("WEBP")?"WebP":"unknown";
        if("unknown".equals(format))throw SourceException.format("Non-image content");
        return Map.of("result","PASS","bytes",b.length,"format",format,"androidDecoded",false);
    }
    public static void main(String[] args)throws Exception{
        String index=args.length>0?args[0]:null;
        String json=new String(Files.readAllBytes(Path.of(index)),StandardCharsets.UTF_8);
        JsonArray list=JsonParser.parseString(json).getAsJsonArray();
        ExecutorService pool=Executors.newFixedThreadPool(3);
        List<Future<Map<String,Object>>> jobs=new ArrayList<>();
        for(JsonElement el:list)jobs.add(pool.submit(()->run(el.getAsJsonObject())));
        List<Map<String,Object>> results=new ArrayList<>();
        try{for(Future<Map<String,Object>> f:jobs){Map<String,Object> r=f.get(8,TimeUnit.MINUTES);results.add(r);System.out.println(new Gson().toJson(r));}}
        finally{pool.shutdownNow();}
        Path out=Path.of(args.length>1?args[1]:"build/yomi-wave-live.json");
        Files.createDirectories(out.getParent()==null?Path.of("."):out.getParent());
        Files.writeString(out,new GsonBuilder().setPrettyPrinting().create().toJson(Map.of("checkedAt",java.time.Instant.now().toString(),"mode","native JVM HTTP; one live series per source; Android/WebView not tested","results",results))+"\n");
    }
}
