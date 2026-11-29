package com.kage.reader.sources;

import com.google.gson.*;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * Wave 6: sites whose routes were derived from the public Kotatsu parser catalogue
 * and then re-implemented here, re-verified with recorded responses. No network.
 */
public final class YomiWaveTest {
    static int checks;
    static void check(boolean ok,String why){checks++;if(!ok)throw new AssertionError(why);}
    static String read(String n)throws Exception{
        try(java.io.InputStream in=YomiWaveTest.class.getResourceAsStream("/mass/wave6/"+n)){
            if(in==null)throw new AssertionError("Missing fixture "+n);
            return new String(in.readAllBytes(),StandardCharsets.UTF_8);
        }
    }
    static Document doc(String n,String base)throws Exception{return Jsoup.parse(read(n),base);}

    public static void main(String[] a)throws Exception{
        JsonArray index=JsonParser.parseString(read("index.json")).getAsJsonArray();
        Map<String,ConnectorProfile> profiles=ConnectorFactory.profiles();
        check(index.size()==13,"wave 6 entry count");
        int declared=0,payloadOnly=0;
        Set<String> seenIds=new HashSet<>();
        for(JsonElement el:index.getAsJsonArray()){
            JsonObject e=el.getAsJsonObject();
            String sid=e.get("id").getAsString();
            check(seenIds.add(sid),sid+" unique in wave");
            ConnectorProfile p=profiles.get(sid);
            check(p!=null,sid+" has audited profile");
            check(e.get("type").getAsString().equals(p.type),sid+" profile type matches catalogue");
            check(p.hosts!=null && p.hosts.length>0 && p.hosts[0].equals(e.get("baseUrl").getAsString().replace("https://","")),sid+" host order");
            SourceInfo info=new SourceInfo.Builder(sid,sid).baseUrl(e.get("baseUrl").getAsString()).build();
            MangaSource src=ConnectorFactory.create(info,new HttpClient(),p);
            check(src!=null,sid+" factory route");
            String cat=e.get("popular").getAsString();
            int chapters, cards;
            List<String> pages;
            if("mangastream".equals(p.type)){
                check(src instanceof MangaStreamSource,sid+" mangastream instance");
                MangaStreamSource s=(MangaStreamSource)src;
                PageResult<MangaEntry> list=s.parseListing(doc(sid+"-catalogue.html",cat));
                cards=list.items.size();
                check(cards>=5,sid+" catalogue cards");
                for(MangaEntry m:list.items){
                    check(m.id.startsWith("/"),sid+" relative identifier");
                    check(!m.title.isEmpty(),sid+" card title");
                }
                String expectedId=java.net.URI.create(e.get("detail").getAsString()).getPath();
                check(list.items.stream().anyMatch(m->m.id.replaceAll("/+$", "").equals(expectedId.replaceAll("/+$", ""))),sid+" recorded manga identity in catalogue");
                String firstId=expectedId;
                MangaDetails d=s.parseDetails(doc(sid+"-details.html",e.get("baseUrl").getAsString()+firstId));
                check(!d.title.isEmpty(),sid+" details title");
                check(d.coverUrl!=null && d.coverUrl.startsWith("https://"),sid+" cover is https");
                List<ChapterEntry> cs=s.parseChapters(doc(sid+"-chapters.html",e.get("baseUrl").getAsString()+firstId));
                chapters=cs.size();
                check(chapters>=1,sid+" chapters");
                String expectedChapter=java.net.URI.create(e.get("chapter").getAsString()).getPath();
                check(cs.stream().anyMatch(c->java.net.URI.create(c.id).getPath().replaceAll("/+$", "").equals(expectedChapter.replaceAll("/+$", ""))),sid+" recorded chapter identity");
                check(new HashSet<>(cs.stream().map(c->c.id).toList()).size()==cs.size(),sid+" unique chapters");
                Document reader=doc(sid+"-reader.html",e.get("chapter").getAsString());
                pages=s.parsePages(reader);
                if(reader.select("#readerarea img, .ts_reader img").isEmpty())payloadOnly++;
            }else{
                check("madara".equals(p.type),sid+" madara profile");
                check(src instanceof ProfiledMadaraSource,sid+" madara instance");
                ProfiledMadaraSource s=(ProfiledMadaraSource)src;
                PageResult<MangaEntry> list=s.parseListing(doc(sid+"-catalogue.html",cat),false);
                cards=list.items.size();
                check(cards>=5,sid+" catalogue cards");
                String expectedId=java.net.URI.create(e.get("detail").getAsString()).getPath();
                check(list.items.stream().anyMatch(m->m.id.replaceAll("/+$", "").equals(expectedId.replaceAll("/+$", ""))),sid+" recorded manga identity in catalogue");
                String firstId=expectedId;
                check(firstId!=null && firstId.startsWith("/"),sid+" madara identifier");
                MangaDetails d=s.parseDetails(doc(sid+"-details.html",e.get("baseUrl").getAsString()+firstId));
                check(!d.title.isEmpty(),sid+" details title");
                List<ChapterEntry> cs=s.parseChapters(doc(sid+"-chapters.html",e.get("baseUrl").getAsString()+firstId));
                chapters=cs.size();
                check(chapters>=1,sid+" chapters");
                String expectedChapter=java.net.URI.create(e.get("chapter").getAsString()).getPath();
                check(cs.stream().anyMatch(c->java.net.URI.create(c.id).getPath().replaceAll("/+$", "").equals(expectedChapter.replaceAll("/+$", ""))),sid+" recorded chapter identity");
                pages=s.parsePages(doc(sid+"-reader.html",e.get("chapter").getAsString()));
            }
            if("mangasusuku".equals(sid)) {
                check(cards==20,"MangaSusuku retained HTML has 20 unique cards");
                check(e.get("cards").getAsInt()==40,"MangaSusuku recorded index remains 40");
            }
            check(pages.size()>=2,sid+" pages");
            for(String u:pages)check(u.startsWith("https://"),sid+" page url is https");
            check(pages.size()==new HashSet<>(pages).size(),sid+" unique pages");
            check(pages.size()>=e.get("pages").getAsInt(),sid+" pages vs recorded capture");
            check(chapters>=e.get("chapters").getAsInt(),sid+" chapters vs recorded capture");
            check(srch(p) == (e.get("search")!=null && !e.get("search").isJsonNull()),sid+" search advertised honestly");
            check(((HtmlSource)src).idOf("https://foreign.invalid/manga/x/")==null,sid+" foreign identifier rejected");
            declared++;
            System.out.println("PASS wave6 "+sid+" cards="+cards+" chapters="+chapters+" pages="+pages.size());
        }
        check(declared==13,"all wave 6 routes exercised");
        check(payloadOnly>=3,"inline JSON page lists exercised ("+payloadOnly+" sites)");
        // The declared-payload reader must refuse data it cannot validate.
        check(MangaStreamSource.secureUrl("https://example.org/c/1/","http://insecure.example/1.jpg")==null,"http rejected");
        check(MangaStreamSource.secureUrl("https://example.org/c/1/","javascript:alert(1)")==null,"script rejected");
        check("https://example.org/c/1/2.jpg".equals(MangaStreamSource.secureUrl("https://example.org/c/1/","2.jpg")),"relative resolved");
        check(MangaStreamSource.balancedObject("x={\"a\":\"}\"};",2).equals("{\"a\":\"}\"}"),"string braces ignored");
        System.out.println("YomiWave: "+checks+" checks, 0 failures (recorded fixtures only, "+payloadOnly+" JSON page lists)");
    }
    static boolean srch(ConnectorProfile p){return p.search!=null && !p.search.isEmpty();}
}
