package com.kage.reader.sources;
import org.jsoup.nodes.*;
import java.util.*;

/** Researched MangaPill HTML, not WordPress. */
public final class MangaPillSource extends HtmlSource {
    public MangaPillSource(SourceInfo i,HttpClient h,ConnectorProfile p){super(i,h,p);}
    public PageResult<MangaEntry> getPopular(int page,CancellationToken t)throws SourceException{return listing(operation(profile.popular,page,""),t);}
    public PageResult<MangaEntry> getLatest(int page,CancellationToken t)throws SourceException{return listing(operation(profile.latest,page,""),t);}
    public PageResult<MangaEntry> search(String q,int page,CancellationToken t)throws SourceException{return listing(operation(profile.search,page,q),t);}
    private PageResult<MangaEntry> listing(String url,CancellationToken t)throws SourceException{
        Document d=document(url,t);return parseListing(d);
    }
    PageResult<MangaEntry> parseListing(Document d)throws SourceException{
        Map<String,MangaEntry> out=new LinkedHashMap<>();
        for(Element a:d.select("a[href*=/manga/]")){
            String id=idOf(a.absUrl("href"));if(id==null || a.text().trim().isEmpty())continue;
            Element card=a.parent();Element img=card.selectFirst("img");
            if(img==null && card.parent()!=null)img=card.parent().selectFirst("img");
            out.putIfAbsent(id,new MangaEntry(info.id,id,a.text().trim(),image(img)));
        }
        if(out.isEmpty() && d.selectFirst("form[action=/search]")==null)throw SourceException.parse("Unexpected MangaPill catalogue markup",null);
        return new PageResult<>(new ArrayList<>(out.values()),next(d)!=null);
    }
    public MangaDetails getDetails(String id,CancellationToken t)throws SourceException{return parseDetails(document(urlOf(id),t));}
    MangaDetails parseDetails(Document doc)throws SourceException{
        Element h=doc.selectFirst("h1");if(h==null)throw SourceException.parse("MangaPill title missing",null);
        MangaDetails d=new MangaDetails();d.title=h.text();d.coverUrl=image(doc.selectFirst("img[alt]"));
        Element col=h.parent().parent();d.description=text(col.selectFirst("p.text-sm"));
        for(Element a:col.select("a[href*=genre=]"))d.genres.add(a.text());
        for(Element l:col.select("label")){
            Element value=l.nextElementSibling();
            if(l.text().equals("Status"))d.status=status(text(value));
            if(l.text().equals("Year"))d.releaseInformation=text(value);
        }
        return d;
    }
    public List<ChapterEntry> getChapters(String id,CancellationToken t)throws SourceException{return parseChapters(document(urlOf(id),t));}
    List<ChapterEntry> parseChapters(Document d)throws SourceException{
        LinkedHashMap<String,ChapterEntry> out=new LinkedHashMap<>();
        for(Element a:d.select("#chapters a[href],a[href^=/chapters/]")){
            String id=idOf(a.absUrl("href"));if(id!=null)out.putIfAbsent(id,new ChapterEntry(id,a.text(),number(a.text()),0));
        }
        if(out.isEmpty() && d.selectFirst("#chapters")==null)throw SourceException.parse("MangaPill chapter list missing",null);
        return new ArrayList<>(out.values());
    }
    public List<String> getPages(String manga,String chapter,CancellationToken t)throws SourceException{return images(document(urlOf(chapter),t),"img.js-page");}
}
