package com.kage.reader.sources;
import org.jsoup.nodes.*;
import java.util.*;

/** TCB project pages have no public search form: search remains unsupported. */
public final class TcbSource extends HtmlSource {
    public TcbSource(SourceInfo i,HttpClient h,ConnectorProfile p){super(i,h,p);}
    public PageResult<MangaEntry> getPopular(int page,CancellationToken t)throws SourceException{
        if(page>1)return new PageResult<>(Collections.emptyList(),false);
        return parseListing(document(profile.popular,t));
    }
    PageResult<MangaEntry> parseListing(Document d)throws SourceException{
        LinkedHashMap<String,MangaEntry> out=new LinkedHashMap<>();
        for(Element a:d.select("a[href^=/mangas/]")){
            String id=idOf(a.absUrl("href"));Element card=a.parent();Element img=card.selectFirst("img");
            String title=a.text().trim();if(title.isEmpty() && img!=null)title=img.attr("alt");
            if(id!=null && !title.isEmpty())out.putIfAbsent(id,new MangaEntry(info.id,id,title,image(img)));
        }
        if(out.isEmpty())throw SourceException.parse("TCB project list missing",null);
        return new PageResult<>(new ArrayList<>(out.values()),false);
    }
    public MangaDetails getDetails(String id,CancellationToken t)throws SourceException{return parseDetails(document(urlOf(id),t));}
    MangaDetails parseDetails(Document doc)throws SourceException{
        Element h=doc.selectFirst("h1");if(h==null)throw SourceException.parse("TCB title missing",null);
        MangaDetails d=new MangaDetails();d.title=h.text();d.description=text(h.parent().selectFirst("p"));
        d.coverUrl=image(doc.selectFirst("img[height=325]"));return d;
    }
    public List<ChapterEntry> getChapters(String id,CancellationToken t)throws SourceException{return parseChapters(document(urlOf(id),t));}
    List<ChapterEntry> parseChapters(Document doc)throws SourceException{
        List<ChapterEntry> out=new ArrayList<>();Set<String> seen=new HashSet<>();
        for(Element a:doc.select("a[href^=/chapters/]")){
            String id=idOf(a.absUrl("href"));if(id!=null && seen.add(id)){
                String title=text(a.selectFirst(".font-bold"));if(title==null)title=a.text();
                out.add(new ChapterEntry(id,title,number(title),0));
            }
        }
        if(out.isEmpty())throw SourceException.parse("TCB chapter list missing",null);return out;
    }
    public List<String> getPages(String manga,String chapter,CancellationToken t)throws SourceException{return images(document(urlOf(chapter),t),"img.fixed-ratio-content");}
}
