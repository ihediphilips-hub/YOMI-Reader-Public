package com.kage.reader.sources;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Source-specific routing and catalogue option invariants; synthetic cases are labeled. */
public final class CorrectionSelfTest {
    private static int checks;
    private static void check(boolean b,String name){checks++;if(!b)throw new AssertionError(name);System.out.println("PASS "+name);}
    private static String fixture(String name)throws Exception {
        try(java.io.InputStream in=CorrectionSelfTest.class.getResourceAsStream("/fixtures/"+name)){
            if(in==null)throw new AssertionError("Missing fixture "+name);
            return new String(in.readAllBytes(),StandardCharsets.UTF_8);
        }
    }
    public static void main(String[] args)throws Exception {
        Map<String,ConnectorProfile> all=ConnectorFactory.profiles();
        ConnectorProfile tg=all.get("toongod");
        check(tg!=null && tg.popular.endsWith("/webtoon/"),"ToonGod uses its own archive route, not homepage or manga/");
        check(tg.hosts.length==2 && tg.type.equals("toongod"),"ToonGod explicit source profile");
        SourceInfo info=new SourceInfo.Builder("toongod","ToonGod").baseUrl("https://www.toongod.org").build();
        ProfiledMadaraSource source=new ToonGodSource(info,new HttpClient(),tg);
        check(source.getInfo().id.equals("toongod"),"ToonGod source identity retained");
        // Synthetic theme variation, not a cleared ToonGod response.
        Document sample=Jsoup.parse("<div class='page-item-detail'><a href='/webtoon/example/'><img data-src='https://img.example/cover.webp'></a><div class='manga-name'>Example</div></div><a href='/webtoon/?m_orderby=latest'>Latest</a><a href='/webtoon-genre/action/'>Action</a><a href='https://foreign.example/webtoon-genre/action/'>Foreign</a>",info.baseUrl+"/");
        PageResult<MangaEntry> list=source.parseListing(sample,false);
        check(list.items.size()==1 && list.items.get(0).title.equals("Example"),"synthetic title-container/cover-anchor variation extracted");
        check(list.items.get(0).id.equals("/webtoon/example/"),"synthetic chapter/title paths not rewritten");
        List<CatalogueOption> options=source.parseOptions(sample);
        check(options.size()==2,"only source-provided sort/genre links discovered; foreign excluded");
        check(options.get(0).kind==CatalogueOption.Kind.SORT && options.get(1).kind==CatalogueOption.Kind.GENRE,"sort/genre semantics retained");
        try {source.browseOption("https://foreign.example/",1,new CancellationToken());throw new AssertionError("foreign option accepted");}
        catch(SourceException e){check(e.kind==SourceException.Kind.PARSE,"arbitrary/unobserved option blocked before network");}
        try {source.parseListing(Jsoup.parse("<div class='c-page-content'>Just content, no manga</div>"),false);throw new AssertionError("empty shell accepted");}
        catch(SourceException e){check(e.kind==SourceException.Kind.PARSE,"HTTP200 empty shell is not catalogue success");}
        check(source.parseListing(Jsoup.parse("<div class='search-wrap no-results'>No matches</div>"),false).items.isEmpty(),"explicit no-results differs from parser failure");
        check(LogoResolver.candidates("<meta property='og:logo' content='/brand.png'><meta property='og:image' content='/manga-cover.jpg'>",info.baseUrl+"/").get(0).endsWith("/brand.png"),"brand metadata preferred; manga cover metadata not mistaken for logo");
        for(String id:new String[]{"hentaixdickgirl","hm2d","mangadistrict","mangalc","mangamaniacs","manhuahot","mundomanhwa","petrotechsociety","richtoscan","ruyamanga","tiamanhwa","toonily"}) {
            ConnectorProfile p=all.get(id);check(p!=null,"explicit captured profile "+id);
            SourceInfo i=new SourceInfo.Builder(id,id).baseUrl("https://"+p.hosts[0]).build();
            ProfiledMadaraSource s=new ProfiledMadaraSource(i,new HttpClient(),p);
            List<CatalogueOption> found=s.parseOptions(Jsoup.parse(fixture(id+"-catalogue.html"),p.popular));
            check(found.stream().allMatch(o->s.idOf(o.url)!=null),id+" recorded options domain-confined");
        }
        check(HtmlSource.image(Jsoup.parse("<img src='https://tiamanhwa.com/pages/Capítulo-01.webp'>","https://tiamanhwa.com/").selectFirst("img")).contains("%C3%AD"),"Unicode image path encoded for native transport, not sent as raw HTTP characters");
        check(HttpClient.looksLikeChallenge("<title>Bot Verification</title><form id='lsrecaptcha-form'>"),"LiteSpeed browser verification is distinct from a normal HTTP200 page");
        ConnectorProfile apoll=all.get("apollcomics");
        check(apoll!=null && "madara".equals(apoll.type) && java.util.Arrays.asList(apoll.hosts).contains("cdn1.apollcomics.es"),
            "Apoll Comics Madara profile shares its observed image CDN host");
        ConnectorProfile arthur=all.get("arthurscan");
        check(arthur!=null && arthur.chapterAjax,"ArthurScan Madara X uses its observed AJAX chapter endpoint");
        if(arthur!=null) {
            SourceInfo ai=new SourceInfo.Builder("arthurscan","ArthurScan").baseUrl("https://arthurscan.xyz").build();
            ProfiledMadaraSource ax=new ProfiledMadaraSource(ai,new HttpClient(),arthur);
            Document ac=Jsoup.parse("<div class='manga__item'><div class='post-title'><a href='/manga/lit-the-supreme-being/'>Lit The Supreme Being</a></div><img src='https://arthurscan.xyz/cover.webp'></div>",ai.baseUrl+"/");
            check(ax.parseListing(ac,false).items.size()==1,"ArthurScan Madara X manga__item catalogue card");
            Document ad=Jsoup.parse("<div id='manga-title'><h1>Lit The Supreme Being</h1></div><div class='summary_image'><img src='https://arthurscan.xyz/cover.webp'></div>",ai.baseUrl+"/manga/lit-the-supreme-being/");
            check(ax.parseDetails(ad).title.equals("Lit The Supreme Being"),"ArthurScan Madara X detail title selector");
            Document ach=Jsoup.parse("<ul><li class='wp-manga-chapter'><a href='/manga/lit-the-supreme-being/chapter-242/'>Capítulo 242</a></li></ul>",ai.baseUrl+"/");
            check(ax.parseChapters(ach).size()==1,"ArthurScan Madara X chapter list selector");
            Document ap=Jsoup.parse("<div class='page-break'><img src='https://arthurscan.xyz/uploads/page-1.webp'></div>",ai.baseUrl+"/");
            check(ax.images(ap,".reading-content img,img.wp-manga-chapter-img,div.page-break > img").size()==1,
                "ArthurScan Madara X reader page selector");
        }
        check(all.get("hotcabaretscan")==null,"HTTP-only image source not advertised as secure native reader");
        System.out.println(checks+" correction checks, 0 failures (recorded fixtures and labeled synthetic cases)");
    }
}
