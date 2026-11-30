package com.kage.reader.sources;

import com.google.gson.*;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Recorded MangaStream/MangaThemesia workflows; no network. */
public final class MangaStreamTest {
    static int checks;
    static void check(boolean ok,String why){checks++;if(!ok)throw new AssertionError(why);}
    static String read(String n)throws Exception{try(java.io.InputStream in=MangaStreamTest.class.getResourceAsStream("/mass/"+n)){if(in==null)throw new AssertionError("Missing fixture "+n);return new String(in.readAllBytes(),StandardCharsets.UTF_8);}}
    static Document doc(String n,String base)throws Exception{return Jsoup.parse(read(n),base);}
    public static void main(String[] a)throws Exception{
        Map<String,ConnectorProfile> all=ConnectorFactory.profiles();
        String[] ids={"hentai20","mihentai","rackusreads","rizzfables","rokaricomics"};
        int n=0;
        for(String sid:ids){
            ConnectorProfile p=all.get(sid);
            check(p!=null && "mangastream".equals(p.type),sid+" profile");
            SourceInfo i=new SourceInfo.Builder(sid,sid).baseUrl("https://"+p.hosts[0]).build();
            check(ConnectorFactory.create(i,new HttpClient(),p) instanceof MangaStreamSource,sid+" factory");
            MangaStreamSource s=new MangaStreamSource(i,new HttpClient(),p);
            PageResult<MangaEntry> list=s.parseListing(doc(sid+"-catalogue.html",p.popular));
            check(list.items.size()>=5,sid+" catalogue cards");
            for(MangaEntry m:list.items){check(m.id.startsWith("/"),sid+" identifier");check(!m.title.isEmpty(),sid+" title");}
            MangaDetails d=s.parseDetails(doc(sid+"-details.html",list.items.get(0).id));
            check(!d.title.isEmpty(),sid+" details title");check(d.coverUrl!=null && d.coverUrl.startsWith("https://"),sid+" cover");
            List<ChapterEntry> cs=s.parseChapters(doc(sid+"-chapters.html",list.items.get(0).id));
            check(cs.size()>=1,sid+" chapters");check(new HashSet<>(cs.stream().map(c->c.id).toList()).size()==cs.size(),sid+" unique chapters");
            List<String> pages=s.parsePages(doc(sid+"-reader.html",cs.get(0).id));
            check(pages.size()>=2,sid+" pages");check(pages.stream().allMatch(u->u.startsWith("https://")),sid+" secure pages");
            check(s.idOf("https://foreign.invalid/manga/x/")==null,sid+" foreign rejected");
            n++;
            System.out.println("PASS mangastream "+sid+" chapters="+cs.size()+" pages="+pages.size());
        }
        // Live-image expectations recorded at capture time.
        JsonObject meta=JsonParser.parseString(read("mangastream-expectations.json")).getAsJsonObject();
        int exp=0;for(String k:meta.keySet()){exp++;check(meta.get(k).getAsJsonArray().size()>=1,"expectation "+k);}
        check(exp==n,"expectation per site");
        System.out.println("MangaStream: "+checks+" checks, 0 failures (recorded fixtures only)");
    }
}
