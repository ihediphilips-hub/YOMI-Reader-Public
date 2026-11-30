package com.kage.reader.sources;

import org.jsoup.nodes.*;
import java.net.URI;
import java.util.*;
import java.util.regex.*;

/** Mgeko: homepage trending, server-rendered updates, series chapters and reader images. Search is JS-only. */
public final class MgekoSource extends HtmlSource {
    public MgekoSource(SourceInfo i,HttpClient h,ConnectorProfile p){super(i,h,p);}
    private static final Pattern MANGA=Pattern.compile("/manga/[a-z0-9\\-_]+/");
    private static final Pattern CHAPTER=Pattern.compile("/reader/[a-z]{2}/[a-z0-9\\-_.]+/");
    private static final Pattern RATING=Pattern.compile("^\\s*\\d(?:\\.\\d)?\\s+");

    static String popularUrl(String baseUrl,int page)throws SourceException{
        if(page<1)throw SourceException.parse("Page index must be positive",null);
        return baseUrl.replaceAll("/+$","")+"/"+(page==1?"":"?page="+page);
    }
    static String updatesUrl(int page)throws SourceException{
        if(page<1)throw SourceException.parse("Page index must be positive",null);
        return "https://www.mgeko.cc/jumbo/manga/"+(page==1?"":"?page="+page);
    }
    public PageResult<MangaEntry> getPopular(int page,CancellationToken t)throws SourceException{
        return parseListing(document(popularUrl(info.baseUrl,page),t));
    }
    public PageResult<MangaEntry> getLatest(int page,CancellationToken t)throws SourceException{
        return parseListing(document(updatesUrl(page),t));
    }

    PageResult<MangaEntry> parseListing(Document doc)throws SourceException {
        List<MangaEntry> out=new ArrayList<>();Set<String> seen=new HashSet<>();
        for(Element a:doc.select("a[href^=/manga/]")){
            String href=a.absUrl("href");
            if(!MANGA.matcher(DynastyScansSource.path(href)).matches())continue;
            String id=idOf(href);if(id==null || !seen.add(id))continue;
            String title=a.text().replaceAll("\\s+"," ").trim();title=RATING.matcher(title).replaceFirst("");
            Element card=a.closest(".novel-item,li,article,div");
            String cover=image(a.selectFirst("img"));
            if(cover==null && card!=null){
                for(Element img:card.select("img")){
                    String u=image(img);
                    if(u!=null && !u.contains("default-placeholder")){cover=u;break;}
                }
            }
            if(title.isEmpty())continue;
            out.add(new MangaEntry(info.id,id,title,cover));
        }
        if(out.isEmpty())throw SourceException.parse("Mgeko catalogue page contains no series links",null);
        boolean more=false;
        for(Element a:doc.select("a[href]")){
            if(a.text().trim().matches("(?i)next|›|»") ||
                    a.absUrl("href").matches(".*[?&]page=\\d+.*")){more=true;break;}
        }
        return new PageResult<>(out,more);
    }

    public MangaDetails getDetails(String id,CancellationToken t)throws SourceException{
        return parseDetails(document(urlOf(id),t));
    }
    MangaDetails parseDetails(Document doc)throws SourceException {
        Element h=doc.selectFirst("h1.novel-title,h1[itemprop=name],h1");
        if(h==null)throw SourceException.parse("Mgeko series title missing",null);
        MangaDetails d=new MangaDetails();d.title=h.text().trim();
        Element cover=doc.selectFirst("img[itemprop=image],.cover img,.novel-cover img,.manga-cover img");
        d.coverUrl=image(cover);
        if(d.coverUrl==null){
            Element og=doc.selectFirst("meta[property=og:image]");
            if(og!=null && !og.attr("content").isBlank())d.coverUrl=og.attr("content").trim();
        }
        Element desc=doc.selectFirst("p.description,[itemprop=description],.description,meta[property=og:description]");
        if(desc!=null)d.description=desc.tagName().equals("meta")?desc.attr("content").trim():desc.text().trim();
        for(Element a:doc.select(".genres a,.novel-genres a,[itemprop=genre] a,a[href^=/genre/]")){
            String g=a.text().trim();if(!g.isEmpty() && !d.genres.contains(g))d.genres.add(g);
        }
        String alt=text(doc.selectFirst(".alternative-title,.alt-title,.alt-name"));
        if(alt!=null)d.alternateTitles.add(alt);
        d.status=status(text(doc.selectFirst(".novel-status .label,.status,[itemprop=bookStatus]")));
        return d;
    }

    public List<ChapterEntry> getChapters(String id,CancellationToken t)throws SourceException{
        return parseChapters(document(seriesBase(id)+"all-chapters/",t));
    }
    private String seriesBase(String id)throws SourceException{return urlOf(id).replaceAll("/+$","")+"/";}
    List<ChapterEntry> parseChapters(Document doc)throws SourceException {
        List<ChapterEntry> out=new ArrayList<>();Set<String> seen=new HashSet<>();
        for(Element a:doc.select("a[href^=/reader/]")){
            String href=a.absUrl("href");
            if(!CHAPTER.matcher(DynastyScansSource.path(href)).matches())continue;
            String cid=idOf(href);if(cid==null || !seen.add(cid))continue;
            String name=text(a.selectFirst(".chapter-title"));
            if(name==null || name.isEmpty())name=a.text().replaceAll("\\s+"," ").trim();
            out.add(new ChapterEntry(cid,name,number(name),0));
        }
        if(out.isEmpty())throw SourceException.parse("Mgeko all-chapters page contains no chapter links",null);
        return out;
    }

    public List<String> getPages(String manga,String chapter,CancellationToken t)throws SourceException{
        if(!MANGA.matcher(DynastyScansSource.path(urlOf(manga))).matches() ||
                !CHAPTER.matcher(DynastyScansSource.path(urlOf(chapter))).matches())
            throw SourceException.parse("Invalid Mgeko series or chapter identifier",null);
        return parsePages(document(urlOf(chapter),t));
    }
    List<String> parsePages(Document doc)throws SourceException {
        List<String> out=new ArrayList<>();
        for(Element img:doc.select("#chapter-reader img.mgr-page,img.mgr-page,#chapter-reader img[data-src]")){
            String u=image(img);if(u==null)continue;
            String host;
            try{host=URI.create(u).getHost();}catch(Exception e){continue;}
            if(host==null || !isAllowedImageHost(host.toLowerCase(Locale.ROOT)))continue;
            if(!out.contains(u))out.add(u);
        }
        if(out.isEmpty())throw SourceException.parse("Mgeko reader contains no page images",null);
        return out;
    }

    static boolean isAllowedImageHost(String host){
        if(host==null)return false;
        String h=host.toLowerCase(Locale.ROOT);
        return h.equals("imgsrv5.com") || h.endsWith(".imgsrv5.com") ||
                h.equals("imgsrv2.com") || h.endsWith(".imgsrv2.com") ||
                h.equals("imgsrv3.com") || h.endsWith(".imgsrv3.com");
    }
}
