package com.kage.reader.sources;
import com.google.gson.*;
import org.jsoup.*;
import org.jsoup.nodes.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Recorded response regressions plus explicitly synthetic negative tests; no production requests. */
public final class ExpansionSelfTest {
    static int checks;
    static void check(boolean ok,String why){checks++;if(!ok)throw new AssertionError(why);}
    static String read(String name)throws Exception{try(java.io.InputStream in=ExpansionSelfTest.class.getResourceAsStream("/expansion/"+name)){if(in==null)throw new AssertionError("Missing expansion fixture: "+name);return new String(in.readAllBytes(),StandardCharsets.UTF_8);}}
    static boolean exists(String n){return ExpansionSelfTest.class.getResource("/expansion/"+n)!=null;}
    static JsonObject json(String n)throws Exception{return JsonParser.parseString(read(n)).getAsJsonObject();}
    static Document doc(String n,String base)throws Exception{return Jsoup.parse(read(n),base);}
    interface Work {void run()throws Exception;}
    static void rejects(Work w,String why)throws Exception{try{w.run();throw new AssertionError("Not rejected: "+why);}catch(SourceException e){check(true,why);}}
    public static void main(String[] args)throws Exception{
        JsonArray ps=JsonParser.parseString(read("profiles.json")).getAsJsonArray(),manifest=JsonParser.parseString(read("manifest.json")).getAsJsonArray();Map<String,JsonObject> expected=new HashMap<>();
        for(JsonElement v:manifest){JsonObject o=v.getAsJsonObject();if(o.has("expectedTitle")||o.has("expectedPages"))expected.put(o.get("sourceId").getAsString()+"-"+o.get("operation").getAsString(),o);}
        check(ps.size()==11,"eleven new explicit profiles");
        for(JsonElement v:ps){ConnectorProfile p=new Gson().fromJson(v,ConnectorProfile.class);SourceInfo i=new SourceInfo.Builder(p.sourceId,p.sourceId).baseUrl("https://"+p.hosts[0]).engine(p.type).build();
            check(ConnectorFactory.create(i,new HttpClient(),p)!=null,p.sourceId+" factory");if(!p.type.equals("madara"))continue;
            ProfiledMadaraSource s=new ProfiledMadaraSource(i,new HttpClient(),p);Document cat=doc(p.sourceId+"-catalogue.html",p.popular);PageResult<MangaEntry> listing=s.parseListing(cat,false);check(!listing.items.isEmpty(),p.sourceId+" actual cards");Set<String> ids=new HashSet<>();
            for(MangaEntry m:listing.items){check(m.sourceId.equals(p.sourceId),p.sourceId+" ownership");check(ids.add(m.id),p.sourceId+" unique ID");check(m.id.startsWith("/"),p.sourceId+" source path");check(!m.title.isEmpty(),p.sourceId+" title");}
            JsonObject ed=expected.get(p.sourceId+"-details"),ep=expected.get(p.sourceId+"-reader");String du=ed.get("finalUrl").getAsString();Document details=doc(p.sourceId+"-details.html",du);MangaDetails d=s.parseDetails(details);check(d.title.equals(ed.get("expectedTitle").getAsString()),p.sourceId+" exact title");
            Document chapterDoc=exists(p.sourceId+"-chapters.html")?doc(p.sourceId+"-chapters.html",du):details;List<ChapterEntry> chapters=s.parseChapters(chapterDoc);check(chapters.size()==ed.get("expectedChapters").getAsInt(),p.sourceId+" exact chapter count");
            List<String> expectedOrder=new ArrayList<>();for(Element li:chapterDoc.select("li.wp-manga-chapter"))for(Element a:li.select("a[href]"))if(!a.text().isEmpty()){String id=s.idOf(a.absUrl("href"));if(id!=null&&!expectedOrder.contains(id))expectedOrder.add(id);break;}
            List<String> actualOrder=new ArrayList<>();for(ChapterEntry c:chapters){actualOrder.add(c.id);check(!c.name.isEmpty(),p.sourceId+" chapter title");}check(actualOrder.equals(expectedOrder),p.sourceId+" entire chapter order");
            List<String> pages=s.images(doc(p.sourceId+"-reader.html",ep.get("finalUrl").getAsString()),".reading-content img,img.wp-manga-chapter-img");check(pages.size()==ep.get("expectedPages").getAsInt(),p.sourceId+" exact complete image count");check(new HashSet<>(pages).size()==pages.size(),p.sourceId+" page deduplication");
            check(pages.get(0).equals(ep.getAsJsonObject("sampleImage").get("url").getAsString()),p.sourceId+" exact first page");for(String u:pages)check(u.startsWith("https://")&&!u.contains(" "),p.sourceId+" safe image URL");
            if(p.latest!=null)check(!s.parseListing(doc(p.sourceId+"-latest.html",p.latest),false).items.isEmpty(),p.sourceId+" latest");
            if(exists(p.sourceId+"-pagination.html"))check(!s.parseListing(doc(p.sourceId+"-pagination.html",p.popular),false).items.isEmpty(),p.sourceId+" page 2");
            check(s.idOf("https://foreign.invalid/manga/one")==null,p.sourceId+" foreign identifiers rejected");System.out.println("PASS recorded workflow "+p.sourceId+" chapters="+chapters.size()+" pages="+pages.size());
        }
        ConnectorProfile dp=ConnectorFactory.profiles().get("dynasty");DynastyScansSource ds=new DynastyScansSource(new SourceInfo.Builder("dynasty","Dynasty Scans").baseUrl("https://dynasty-scans.com").build(),new HttpClient(),dp);
        PageResult<MangaEntry> dl=ds.parseCatalogue(doc("dynasty-catalogue.html",dp.popular));check(!dl.items.isEmpty()&&dl.hasNext,"dynasty directory and pagination");check(ds.parseCatalogue(doc("dynasty-pagination.html",dp.popular)).items.stream().noneMatch(x->dl.items.stream().anyMatch(y->y.id.equals(x.id))),"dynasty separate page IDs");
        check(ds.parseSearch(doc("dynasty-search.html",dp.search)).items.size()>0,"dynasty actual series search");Document dd=doc("dynasty-details.html","https://dynasty-scans.com");check(ds.parseDetails(dd).title.equals("\"I Want to Touch\" is How Love Starts"),"dynasty exact series title");List<ChapterEntry> dc=ds.parseChapters(dd);check(dc.size()==18,"dynasty exact chapters");check(dc.get(0).name.equals("Chapter 1"),"dynasty oldest first");List<String> pages=ds.parsePages(doc("dynasty-reader.html","https://dynasty-scans.com/chapters/x"));check(pages.size()==21,"dynasty full JSON page list, not one displayed image");check(pages.get(20).endsWith("/21.webp"),"dynasty final page");
        rejects(()->ds.parsePages(Jsoup.parse("<script>var pages = [{\"image\":\"https://foreign.invalid/1.jpg\"}];</script>","https://dynasty-scans.com")),"dynasty synthetic foreign reader rejected");
        ConnectorProfile mp=ConnectorFactory.profiles().get("mangadex");MangaDexSource md=new MangaDexSource(new SourceInfo.Builder("mangadex","MangaDex").baseUrl("https://mangadex.org").build(),new HttpClient(),mp);
        PageResult<MangaEntry> ml=md.parseListing(json("mangadex-catalogue.json"));check(ml.items.size()==20&&ml.hasNext,"mangadex exact catalogue count");check(ml.items.get(0).title.equals("Solo Leveling"),"mangadex English alternate title");check(md.parseListing(json("mangadex-pagination.json")).items.stream().noneMatch(x->ml.items.stream().anyMatch(y->y.id.equals(x.id))),"mangadex page2 unique");check(md.parseListing(json("mangadex-search.json")).items.stream().anyMatch(x->x.title.equals("One Piece")),"mangadex actual search");check(md.parseListing(json("mangadex-latest.json")).items.size()==20,"mangadex latest");
        MangaDetails mdd=md.parseDetails(json("mangadex-details.json"));check(mdd.description.contains("MangaDex"),"mangadex source credit visible in details");check(!mdd.author.isEmpty(),"mangadex expanded author");List<ChapterEntry> mc=md.parseChapters(json("mangadex-chapters.json"));check(mc.size()>0,"mangadex hosted chapters");for(ChapterEntry c:mc)check(c.name.contains(" • "),"mangadex group credit");check(md.parsePages(json("mangadex-reader.json")).size()==37,"mangadex exact hosted page count");
        rejects(()->MangaDexSource.uuid("../../manga"),"mangadex invalid UUID");rejects(()->MangaDexSource.listingRoute(0,"relevance","x"),"invalid page");rejects(()->MangaDexSource.listingRoute(501,"relevance","x"),"API result limit");rejects(()->md.parseListing(JsonParser.parseString("{\"result\":\"error\"}").getAsJsonObject()),"API failure not empty success");
        md.validateChapterOwner(json("mangadex-chapter.json"),json("mangadex-details.json").getAsJsonObject("data").get("id").getAsString());check(true,"saved chapter resume validates its series and attribution");
        rejects(()->md.validateChapterOwner(json("mangadex-chapter.json"),"00000000-0000-0000-0000-000000000000"),"foreign series chapter rejected");
        JsonObject foreign=json("mangadex-reader.json");foreign.addProperty("baseUrl","https://foreign.invalid");rejects(()->md.parsePages(foreign),"foreign page host rejected");
        JsonObject restricted=json("mangadex-chapters.json");for(JsonElement c:restricted.getAsJsonArray("data"))c.getAsJsonObject().getAsJsonObject("attributes").addProperty("externalUrl","https://publisher.example/locked");check(md.parseChapters(restricted).isEmpty(),"external chapters excluded rather than circumvented");
        System.out.println("Expansion: "+checks+" checks, 0 failures (recorded fixtures and labeled synthetic negatives; no device claim)");
    }
}
