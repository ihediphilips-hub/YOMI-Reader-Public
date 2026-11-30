package com.kage.reader.sources;

import com.google.gson.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;

/** Opt-in public-site smoke test. No browser automation, cookies, CAPTCHA solving or device claims. */
public final class LiveWorkflowCheck {
    private interface Work {Object run()throws Exception;}
    private static void step(Map<String,Object> result,String name,Work work){
        try{result.put(name,work.run());}
        catch(Exception e){SourceException x=SourceException.wrap(e);Map<String,Object> fail=new LinkedHashMap<>();fail.put("result","FAIL");fail.put("kind",x.kind.name());fail.put("httpCode",x.httpCode);fail.put("challenge",x.captcha);result.put(name,fail);}
    }
    private static Map<String,Object> test(ConnectorProfile p) {
        Map<String,Object> out=new LinkedHashMap<>();out.put("sourceId",p.sourceId);out.put("deviceTest",false);
        SourceInfo.Builder b=new SourceInfo.Builder(p.sourceId,p.sourceId).baseUrl("https://"+p.hosts[0]);
        MangaSource s=ConnectorFactory.create(b.build(),new HttpClient(7000,10000,1,0),p);
        CancellationToken t=new CancellationToken();final MangaEntry[] entry={null};final ChapterEntry[] chapter={null};final List<String>[] pages=new List[]{null};
        step(out,"catalogue",()->{PageResult<MangaEntry> r=s.getPopular(1,t);if(r.items.isEmpty())throw SourceException.parse("No actual titles",null);entry[0]=r.items.get(0);return Map.of("result","PASS","count",r.items.size(),"sampleTitle",entry[0].title,"coverPresent",entry[0].coverUrl!=null,"hasNext",r.hasNext);});
        if(entry[0]==null)return out;
        if(entry[0].coverUrl!=null)step(out,"coverImage",()->{
            byte[] data=new HttpClient(7000,10000,1,0).getBytes(entry[0].coverUrl,s.getImageHeaders(),t);
            if(data.length<16)throw SourceException.format("Cover too short");
            boolean jpg=(data[0]&255)==255 && (data[1]&255)==216,png=(data[0]&255)==137 && data[1]==80;
            boolean webp=new String(data,0,4,java.nio.charset.StandardCharsets.US_ASCII).equals("RIFF") && new String(data,8,4,java.nio.charset.StandardCharsets.US_ASCII).equals("WEBP");
            if(!jpg && !png && !webp)throw SourceException.format("Unsupported cover image signature");
            return Map.of("result","PASS","bytes",data.length,"androidDecoded",false);
        });
        step(out,"details",()->{MangaDetails d=s.getDetails(entry[0].id,t);if(d.title==null || d.title.isEmpty())throw SourceException.parse("No title",null);return Map.of("result","PASS","title",d.title);});
        step(out,"chapters",()->{List<ChapterEntry> c=s.getChapters(entry[0].id,t);if(c.isEmpty())throw SourceException.parse("No chapters",null);chapter[0]=c.get(c.size()-1);return Map.of("result","PASS","count",c.size(),"first",c.get(0).name,"last",chapter[0].name,"order","DOM order, not device-certified");});
        if(chapter[0]!=null)step(out,"readingPages",()->{pages[0]=s.getPages(entry[0].id,chapter[0].id,t);if(pages[0].isEmpty())throw SourceException.parse("No pages",null);return Map.of("result","PASS","count",pages[0].size());});
        if(pages[0]!=null && !pages[0].isEmpty())step(out,"firstPageImage",()->{
            HttpClient h=new HttpClient(7000,10000,1,0);byte[] data=h.getBytes(pages[0].get(0),s.getImageHeaders(),t);
            if(data.length<16)throw SourceException.format("Image too short");
            boolean jpg=(data[0]&255)==255 && (data[1]&255)==216,png=(data[0]&255)==137 && data[1]==80;
            boolean webp=new String(data,0,4,java.nio.charset.StandardCharsets.US_ASCII).equals("RIFF") && new String(data,8,4,java.nio.charset.StandardCharsets.US_ASCII).equals("WEBP");
            if(!jpg && !png && !webp)throw SourceException.format("Unsupported or placeholder first-page signature");
            return Map.of("result","PASS","bytes",data.length,"format",jpg?"JPEG":png?"PNG":"WebP","androidDecoded",false);
        });
        step(out,"cataloguePage2",()->{PageResult<MangaEntry> r=s.getPopular(2,t);return Map.of("result","PASS","count",r.items.size(),"hasNext",r.hasNext);});
        if(p.search!=null)step(out,"search",()->{PageResult<MangaEntry> r=s.search(entry[0].title,1,t);if(r.items.isEmpty())throw SourceException.parse("Exact-title search returned no results",null);return Map.of("result","PASS","count",r.items.size(),"containsSample",r.items.stream().anyMatch(e->e.id.equals(entry[0].id)));});
        step(out,"catalogueOptions",()->{List<CatalogueOption> o=s.getCatalogueOptions(t);return Map.of("result","PASS","count",o.size());});
        return out;
    }
    public static void main(String[] args)throws Exception {
        if(args.length!=1)throw new IllegalArgumentException("Provide output JSON path");
        ExecutorService pool=Executors.newFixedThreadPool(4);List<Future<Map<String,Object>>> tasks=new ArrayList<>();
        for(ConnectorProfile p:ConnectorFactory.profiles().values())tasks.add(pool.submit(()->test(p)));
        List<Map<String,Object>> results=new ArrayList<>();
        try {for(Future<Map<String,Object>> f:tasks){Map<String,Object> d=f.get(8,TimeUnit.MINUTES);results.add(d);System.out.println(d.get("sourceId")+" public native-HTTP smoke completed");}}
        finally {pool.shutdownNow();}
        Map<String,Object> report=new LinkedHashMap<>();report.put("checkedAt",java.time.Instant.now().toString());report.put("mode","JVM native HTTP; no device/WebView verification, first sample only");report.put("results",results);
        Files.writeString(Path.of(args[0]),new GsonBuilder().setPrettyPrinting().create().toJson(report)+"\n");
    }
}
