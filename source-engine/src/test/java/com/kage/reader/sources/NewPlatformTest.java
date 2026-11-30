package com.kage.reader.sources;

import com.google.gson.*;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Recorded Mgeko and WEBTOON workflows; no network. */
public final class NewPlatformTest {
    static int checks;
    static void check(boolean ok,String why){checks++;if(!ok)throw new AssertionError(why);}
    static String read(String n)throws Exception{try(java.io.InputStream in=NewPlatformTest.class.getResourceAsStream("/mass/"+n)){if(in==null)throw new AssertionError("Missing fixture "+n);return new String(in.readAllBytes(),StandardCharsets.UTF_8);}}
    static ConnectorProfile profile(String id){
        for(ConnectorProfile p:ConnectorFactory.profiles().values())if(p.sourceId.equals(id))return p;throw new AssertionError("No profile "+id);
    }
    public static void main(String[] a)throws Exception{
        mgeko();webtoon();
        check(SourceException.unsupported("MangaDex has no hosted English chapters for this title").userMessage().contains("official publisher"),"MangaDex explanation reaches the UI");
        System.out.println("New platforms: "+checks+" checks, 0 failures (recorded fixtures only)");
    }
    static void mgeko()throws Exception{
        ConnectorProfile p=profile("mgeko");check(p.type.equals("mgeko"),"mgeko profile routing");check(p.hosts.length>=1 && p.search==null,"mgeko has no search");
        SourceInfo i=new SourceInfo.Builder("mgeko","Mgeko").baseUrl("https://www.mgeko.cc").build();
        MgekoSource s=new MgekoSource(i,new HttpClient(),p);
        check(ConnectorFactory.create(i,new HttpClient(),p) instanceof MgekoSource,"factory builds Mgeko");
        check(MgekoSource.popularUrl("https://www.mgeko.cc",1).equals("https://www.mgeko.cc/"),
                "mgeko popular uses the live homepage route");
        check(MgekoSource.updatesUrl(1).equals("https://www.mgeko.cc/jumbo/manga/"),
                "mgeko latest uses the live updates route");
        PageResult<MangaEntry> home=s.parseListing(Jsoup.parse(read("mgeko-home.html"),"https://www.mgeko.cc/"));
        check(home.items.size()==2 && home.items.get(0).title.equals("Trending Fixture"),
                "mgeko homepage trending cards parse");
        PageResult<MangaEntry> list=s.parseListing(Jsoup.parse(read("mgeko-catalogue.html"),"https://www.mgeko.cc/jumbo/manga/"));
        check(list.items.size()>=20,"mgeko updates catalogue size");
        for(MangaEntry m:list.items){check(m.id.startsWith("/manga/"),"mgeko id");check(!m.title.matches("^\\d.*") && !m.title.isEmpty(),"mgeko rating stripped: "+m.title);}
        check(list.items.get(0).id.matches("/manga/[a-z0-9\\-_]+/"),"mgeko first card identity");
        MangaDetails d=s.parseDetails(Jsoup.parse(read("mgeko-details.html"),"https://www.mgeko.cc/manga/qjqe-closed-classroom/"));
        check(d.title.equals(list.items.get(0).title),"mgeko details title matches catalogue: "+d.title);check(d.description!=null && d.description.length()>40,"mgeko synopsis");check(d.coverUrl!=null && d.coverUrl.startsWith("https://"),"mgeko cover");
        List<ChapterEntry> cs=s.parseChapters(Jsoup.parse(read("mgeko-chapters.html"),"https://www.mgeko.cc/manga/qjqe-closed-classroom/all-chapters/"));
        check(cs.size()>=5,"mgeko chapters: "+cs.size());for(ChapterEntry c:cs)check(c.id.startsWith("/reader/en/") && !c.name.isEmpty(),"mgeko chapter identity: "+c.name);
        List<String> pages=s.parsePages(Jsoup.parse(read("mgeko-reader.html"),"https://www.mgeko.cc/reader/en/qjqe-closed-classroom-chapter-9-eng-li/"));
        check(pages.size()>=3,"mgeko pages");for(String u:pages)check(u.contains("imgsrv"),"mgeko page host: "+u);
        check(s.idOf("https://evil.example/manga/x/")==null,"mgeko foreign host rejected");
        check(MgekoSource.isAllowedImageHost("imgsrv5.com"),"mgeko page CDN host accepted");
        check(MgekoSource.isAllowedImageHost("reader.imgsrv5.com"),"mgeko CDN subdomain accepted");
        check(!MgekoSource.isAllowedImageHost("evilimgsrv5.com"),"lookalike image hostname rejected");
        check(!MgekoSource.isAllowedImageHost("imgsrv5.com.evil.example"),"image hostname suffix attack rejected");
        System.out.println("PASS mgeko chapters="+cs.size()+" pages="+pages.size());
    }
    static void webtoon()throws Exception{
        ConnectorProfile p=profile("linewebtoon");check(p.type.equals("webtoon"),"webtoon routing");
        SourceInfo i=new SourceInfo.Builder("linewebtoon","WEBTOON").baseUrl("https://webtoons.com").build();
        WebtoonSource s=new WebtoonSource(i,new HttpClient(),p);
        check(ConnectorFactory.create(i,new HttpClient(),p) instanceof WebtoonSource,"factory builds WEBTOON");
        PageResult<MangaEntry> list=s.parseCatalogue(Jsoup.parse(read("webtoon-catalogue.html"),"https://m.webtoons.com/en/"));
        check(list.items.size()>=20,"webtoon catalogue size: "+list.items.size());
        for(MangaEntry m:list.items){check(m.id.matches("\\d{1,12}"),"webtoon numeric id: "+m.id);check(!m.title.isEmpty() && !m.title.contains("\""),"webtoon clean title: "+m.title);if(m.coverUrl==null||!m.coverUrl.startsWith("https://"))System.out.println("BADCOVER "+m.id+" | "+m.title+" | "+m.coverUrl);
            check(m.coverUrl!=null && m.coverUrl.startsWith("https://"),"webtoon cover");}
        check(list.items.get(1).title.equals("The Northern Warrior\u2019s Beloved Bride"),"webtoon exact title");
        Document details=Jsoup.parse(read("webtoon-details.html"),"https://m.webtoons.com/en/romance/the-northern-warriors-beloved-bride/list?title_no=10476");
        MangaDetails d=s.parseDetails(details);check(d.title.equals("The Northern Warrior\u2019s Beloved Bride"),"webtoon details title");check(d.description!=null && d.description.startsWith("Lady Mertia"),"webtoon synopsis");check(d.genres.contains("Romance"),"webtoon genre");
        JsonObject page1=JsonParser.parseString(read("webtoon-episodes.json")).getAsJsonObject().getAsJsonObject("result");
        List<ChapterEntry> cs=s.parseEpisodes(page1);check(cs.size()>=20,"webtoon episodes: "+cs.size());
        check(cs.get(0).name.equals("Episode 1"),"webtoon episode title: "+cs.get(0).name);check(cs.get(0).id.contains("episode_no=1"),"webtoon episode link");check(cs.get(0).number==1,"webtoon episode number");check(cs.get(0).uploadedAt>0,"webtoon date");
        List<String> pages=s.parsePages(Jsoup.parse(read("webtoon-reader.html"),"https://www.webtoons.com/en/romance/x/episode-1/viewer?title_no=10476&episode_no=1"));
        check(pages.size()==143,"webtoon page count: "+pages.size());check(pages.get(0).startsWith("https://") ,"webtoon page url");
        Map<String,String> h=s.getImageHeaders();check("User-Agent".equalsIgnoreCase(h.keySet().stream().filter(k->k.equalsIgnoreCase("User-Agent")).findFirst().orElse("")),"webtoon desktop UA header");
        System.out.println("PASS webtoon episodes="+cs.size()+" pages="+pages.size());
    }
}
