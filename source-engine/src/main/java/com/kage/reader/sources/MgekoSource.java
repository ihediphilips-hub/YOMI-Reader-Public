package com.kage.reader.sources;

import org.jsoup.nodes.*;
import java.util.*;
import java.util.regex.*;

/** Mgeko: server-rendered updates list, series pages, all-chapters and reader images. No search: its search page is JS-only. */
public final class MgekoSource extends HtmlSource {
    public MgekoSource(SourceInfo i,HttpClient h,ConnectorProfile p){super(i,h,p);}
    private static final Pattern MANGA=Pattern.compile("/manga/[a-z0-9\\-_]+/");
    private static final Pattern CHAPTER=Pattern.compile("/reader/[a-z]{2}/[a-z0-9\\-_.]+/");
    private static final Pattern RATING=Pattern.compile("^\\s*\\d(?:\\.\\d)?\\s+");
    static String updatesUrl(int page)throws SourceException{
        if(page<1)throw SourceException.parse("Page index must be positive",null);
        // The update page pages through ?results=N (a plain ?page=N is ignored by the site and
        // always returned the first page, so pagination silently repeated page one).
        return "https://www.mgeko.cc/jumbo/manga/?results="+page+"&filter=All";
    }
    public PageResult<MangaEntry> getPopular(int page,CancellationToken t)throws SourceException{return parseListing(document(updatesUrl(page),t));}
    public PageResult<MangaEntry> getLatest(int page,CancellationToken t)throws SourceException{return parseListing(document(updatesUrl(page),t));}
    PageResult<MangaEntry> parseListing(Document doc)throws SourceException {
        List<MangaEntry> out=new ArrayList<>();Set<String> seen=new HashSet<>();
        for(Element a:doc.select("a[href^=/manga/]")){
            String href=a.absUrl("href");if(!MANGA.matcher(DynastyScansSource.path(href)).matches())continue;
            String id=idOf(href);if(id==null || !seen.add(id))continue;
            String title=a.text().replaceAll("\\s+"," ").trim();title=RATING.matcher(title).replaceFirst("");
            Element card=a.closest(".novel-item,li,article,div");
            String cover=image(a.selectFirst("img"));
            if(cover==null && card!=null){
                for(Element img:card.select("img")){String u=image(img);if(u!=null && !u.contains("default-placeholder")){cover=u;break;}}
            }
            if(title.isEmpty())continue;
            out.add(new MangaEntry(info.id,id,title,cover));
        }
        if(out.isEmpty())throw SourceException.parse("Mgeko updates page contains no series links",null);
        boolean more=false;
        for(Element a:doc.select("a[href]")){
            String href=a.absUrl("href");
            if(href.matches(".*[?&](results|page)=\\d+.*")){more=true;break;}
        }
        return new PageResult<>(out,more);
    }
    public MangaDetails getDetails(String id,CancellationToken t)throws SourceException{return parseDetails(document(urlOf(id),t));}
    MangaDetails parseDetails(Document doc)throws SourceException {
        Element h=doc.selectFirst("h1.novel-title");if(h==null)throw SourceException.parse("Mgeko series title missing",null);
        MangaDetails d=new MangaDetails();d.title=h.text().trim();
        d.coverUrl=image(doc.selectFirst("img[itemprop=image],.cover img,.novel-cover img"));
        Element desc=doc.selectFirst("p.description,[itemprop=description],.description");if(desc!=null)d.description=desc.text().trim();
        for(Element a:doc.select(".genres a,.novel-genres a,[itemprop=genre] a")){String g=a.text().trim();if(!g.isEmpty() && !d.genres.contains(g))d.genres.add(g);}
        String alt=text(doc.selectFirst(".alternative-title,.alt-title"));if(alt!=null)d.alternateTitles.add(alt);
        d.status=status(text(doc.selectFirst(".novel-status .label,.status")));
        return d;
    }
    public List<ChapterEntry> getChapters(String id,CancellationToken t)throws SourceException{
        MangaDetails ignored=getDetails(id,t);
        return parseChapters(document(seriesBase(id)+"all-chapters/",t));
    }
    private String seriesBase(String id)throws SourceException{return urlOf(id).replaceAll("/+$","")+"/";}
    List<ChapterEntry> parseChapters(Document doc)throws SourceException {
        List<ChapterEntry> out=new ArrayList<>();Set<String> seen=new HashSet<>();
        for(Element a:doc.select("a[href^=/reader/]")){
            String href=a.absUrl("href");if(!CHAPTER.matcher(DynastyScansSource.path(href)).matches())continue;
            String cid=idOf(href);if(cid==null || !seen.add(cid))continue;
            String name=text(a.selectFirst(".chapter-title"));if(name==null || name.isEmpty())name=a.text().replaceAll("\\s+"," ").trim();
            Element row=a.closest("li");if(row==null)row=a;
            Element published=row.selectFirst("time.chapter-update, time[datetime], .chapter-update");
            out.add(new ChapterEntry(cid,name,number(name),date(published)));
        }
        if(out.isEmpty())throw SourceException.parse("Mgeko all-chapters page contains no chapter links",null);
        return out;
    }
    public List<String> getPages(String manga,String chapter,CancellationToken t)throws SourceException{
        if(!MANGA.matcher(DynastyScansSource.path(urlOf(manga))).matches() || !CHAPTER.matcher(DynastyScansSource.path(urlOf(chapter))).matches())throw SourceException.parse("Invalid Mgeko series or chapter identifier",null);
        return parsePages(document(urlOf(chapter),t));
    }
    List<String> parsePages(Document doc)throws SourceException {
        List<String> out=new ArrayList<>();
        for(Element img:doc.select("#chapter-reader img.mgr-page,img.mgr-page")){
            String u=image(img);if(u==null)continue;
            String host=java.net.URI.create(u).getHost();
            if(host==null || host.startsWith("www.mgeko") || !(host.endsWith("imgsrv5.com") || host.endsWith("imgsrv2.com") || host.endsWith("imgsrv3.com")))continue;
            if(!out.contains(u))out.add(u);
        }
        if(out.isEmpty())throw SourceException.parse("Mgeko reader contains no page images",null);
        return out;
    }
}
