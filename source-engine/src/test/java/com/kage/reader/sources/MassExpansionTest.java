package com.kage.reader.sources;
import com.google.gson.*;
import org.jsoup.*;
import org.jsoup.nodes.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Recorded responses for the wide batch; no production requests. */
public final class MassExpansionTest {
    static int checks;
    static void check(boolean ok,String why){checks++;if(!ok)throw new AssertionError(why);}
    static boolean exists(String n){return MassExpansionTest.class.getResource("/mass/"+n)!=null;}
    static String read(String n)throws Exception{try(java.io.InputStream in=MassExpansionTest.class.getResourceAsStream("/mass/"+n)){if(in==null)throw new AssertionError("Missing fixture "+n);return new String(in.readAllBytes(),StandardCharsets.UTF_8);}}
    static Document doc(String n,String base)throws Exception{return Jsoup.parse(read(n),base);}
    public static void main(String[] args)throws Exception{
        JsonArray ps=JsonParser.parseString(read("profiles.json")).getAsJsonArray(),man=JsonParser.parseString(read("manifest.json")).getAsJsonArray();
        Map<String,JsonObject> ex=new HashMap<>();for(JsonElement v:man){JsonObject o=v.getAsJsonObject();if("expectations".equals(o.get("operation").getAsString()))ex.put(o.get("sourceId").getAsString(),o);}
        check(ps.size()==12,"twelve accepted recorded profiles");check(ex.size()==13,"thirteen expectation records");
        for(JsonElement v:ps){ConnectorProfile p=new Gson().fromJson(v,ConnectorProfile.class);SourceInfo i=new SourceInfo.Builder(p.sourceId,p.sourceId).baseUrl("https://"+p.hosts[0]).engine("madara").build();ProfiledMadaraSource s=new ProfiledMadaraSource(i,new HttpClient(),p);JsonObject e=ex.get(p.sourceId);
            PageResult<MangaEntry> listing=s.parseListing(doc(p.sourceId+"-catalogue.html",p.popular),false);check(!listing.items.isEmpty(),p.sourceId+" cards");check(listing.items.stream().allMatch(m->m.sourceId.equals(p.sourceId)),p.sourceId+" ownership");
            for(MangaEntry m:listing.items)check(m.id.startsWith("/")&&!m.title.isEmpty(),p.sourceId+" identifier/title");
            Document details=doc(p.sourceId+"-details.html",e.get("firstChapter").getAsString());MangaDetails d=s.parseDetails(details);check(d.title.equals(e.get("expectedTitle").getAsString()),p.sourceId+" exact title");
            Document cd=exists(p.sourceId+"-chapters.html")?doc(p.sourceId+"-chapters.html",e.get("firstChapter").getAsString()):details;List<ChapterEntry> cs=s.parseChapters(cd);check(cs.size()==e.get("expectedChapters").getAsInt(),p.sourceId+" chapter count "+cs.size());
            for(ChapterEntry c:cs)check(c.id.startsWith("/")&&!c.name.isEmpty(),p.sourceId+" chapter identity");
            List<String> pages=s.images(doc(p.sourceId+"-reader.html",e.get("firstChapter").getAsString()),".reading-content img,img.wp-manga-chapter-img");check(pages.size()>=2,p.sourceId+" multiple pages");check(new HashSet<>(pages).size()==pages.size(),p.sourceId+" unique pages");check(pages.get(0).equals(e.getAsJsonObject("sampleImage").get("url").getAsString()),p.sourceId+" exact first page");
            for(String u:pages)check(u.startsWith("https://"),p.sourceId+" secure page");
            if(p.latest!=null)check(!s.parseListing(doc(p.sourceId+"-latest.html",p.latest),false).items.isEmpty(),p.sourceId+" latest");
            if(p.search!=null)check(!s.parseListing(doc(p.sourceId+"-search.html",p.search),false).items.isEmpty(),p.sourceId+" search");
            check(s.idOf("https://foreign.invalid/manga/x")==null,p.sourceId+" foreign host rejected");
            System.out.println("PASS recorded workflow "+p.sourceId+" chapters="+cs.size()+" pages="+pages.size()+" ajax="+p.chapterAjax);
        }
        System.out.println("Mass expansion: "+checks+" checks, 0 failures (recorded fixtures only)");
    }
}
