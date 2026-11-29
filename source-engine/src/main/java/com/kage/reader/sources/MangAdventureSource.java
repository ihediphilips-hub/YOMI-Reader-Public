package com.kage.reader.sources;
import org.jsoup.nodes.*;
import java.util.*;

/** Assorted Scans: real per-page navigation, not an imagined JSON endpoint. */
public final class MangAdventureSource extends HtmlSource {
    public MangAdventureSource(SourceInfo i,HttpClient h,ConnectorProfile p){super(i,h,p);}
    public PageResult<MangaEntry> getPopular(int page,CancellationToken t)throws SourceException{return parseListing(document(operation(profile.popular,page,""),t));}
    public PageResult<MangaEntry> getLatest(int page,CancellationToken t)throws SourceException{return parseListing(document(operation(profile.latest,page,""),t));}
    public PageResult<MangaEntry> search(String q,int page,CancellationToken t)throws SourceException{return parseListing(document(operation(profile.search,page,q),t));}
    PageResult<MangaEntry> parseListing(Document doc)throws SourceException{
        List<MangaEntry> out=new ArrayList<>();Set<String> seen=new HashSet<>();
        for(Element card:doc.select("section.series,.release")){
            Element a=card.selectFirst(".series-title a[href],h2 a[href]");if(a==null)continue;
            String id=idOf(a.absUrl("href"));if(id!=null && seen.add(id))out.add(new MangaEntry(info.id,id,a.text(),image(card.selectFirst("img.cover"))));
        }
        if(out.isEmpty() && doc.selectFirst("#list,#search-results")==null)throw SourceException.parse("MangAdventure listing structure missing",null);
        return new PageResult<>(out,next(doc)!=null);
    }
    public MangaDetails getDetails(String id,CancellationToken t)throws SourceException{return parseDetails(document(urlOf(id),t));}
    MangaDetails parseDetails(Document doc)throws SourceException{
        Element h=doc.selectFirst("#series-title");if(h==null)throw SourceException.parse("MangAdventure title missing",null);
        MangaDetails d=new MangaDetails();d.title=h.text();d.coverUrl=image(doc.selectFirst("img.cover"));
        d.author=joined(doc.select("#series-authors .author"));d.artist=joined(doc.select("#series-artists .artist"));
        d.status=status(text(doc.selectFirst("#series-status span")));d.description=text(doc.selectFirst("#series-description"));return d;
    }
    public List<ChapterEntry> getChapters(String id,CancellationToken t)throws SourceException{return parseChapters(document(urlOf(id),t));}
    List<ChapterEntry> parseChapters(Document doc)throws SourceException{
        List<ChapterEntry> out=new ArrayList<>();Set<String> seen=new HashSet<>();
        for(Element c:doc.select("#series-chapters .chapter")){
            Element a=c.selectFirst("a[href]");if(a==null)continue;String id=idOf(a.absUrl("href"));
            if(id!=null && seen.add(id))out.add(new ChapterEntry(id,a.text(),number(a.text()),date(c.selectFirst("time"))));
        }
        if(doc.selectFirst("#series-chapters")==null)throw SourceException.parse("MangAdventure chapters missing",null);return out;
    }
    public List<String> getPages(String manga,String chapter,CancellationToken t)throws SourceException{
        Document first=document(urlOf(chapter),t);String firstImage=image(first.selectFirst("#page-image"));
        if(firstImage==null)throw SourceException.parse("MangAdventure reading image missing",null);
        List<String> out=new ArrayList<>();out.add(firstImage);
        for(Element a:first.select(".page-details a[href]")){
            t.throwIfCancelled();String u=a.absUrl("href");
            if(a.parent().hasAttr("data-current"))continue;
            if(idOf(u)==null)throw SourceException.parse("Foreign page link",null);
            Document page=document(u,t);String im=image(page.selectFirst("#page-image"));
            if(im==null)throw SourceException.parse("A reading page is missing its image",null);out.add(im);
        }
        return out;
    }
}
