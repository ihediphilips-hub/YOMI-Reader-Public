package com.kage.reader.sources;

import com.google.gson.*;
import java.util.*;
import java.util.regex.*;
import org.jsoup.nodes.*;

/** Dynasty Scans (yuri scanlation archive). Directory, series, chapter and reader pages verified by fixtures. */
public final class DynastyScansSource extends HtmlSource {
    public DynastyScansSource(SourceInfo i,HttpClient h,ConnectorProfile p){super(i,h,p);}
    private static final Pattern SERIES=Pattern.compile("/series/[A-Za-z0-9_\\-]+");
    private static final Pattern CHAPTER=Pattern.compile("/chapters/[A-Za-z0-9_\\-]+");
    public PageResult<MangaEntry> getPopular(int page,CancellationToken t)throws SourceException{return parseCatalogue(document(catalogueUrl(page),t));}
        public PageResult<MangaEntry> search(String q,int page,CancellationToken t)throws SourceException{
        if(page!=1)throw SourceException.unsupported("Dynasty search pagination (no observed page parameter)");
        return parseSearch(document("https://dynasty-scans.com/search?q="+encode(q),t));
    }
    static String catalogueUrl(int page)throws SourceException{
        if(page<1)throw SourceException.parse("Page index must be positive",null);
        return "https://dynasty-scans.com/series?view=cover"+(page==1?"":"&page="+page);
    }
    PageResult<MangaEntry> parseCatalogue(Document doc)throws SourceException {
        List<MangaEntry> out=new ArrayList<>();Set<String> seen=new HashSet<>();
        for(Element a:doc.select(".cover-list a.thumbnail[href],.cover-list a[href]")){
            String href=a.absUrl("href");if(!SERIES.matcher(path(href)).matches())continue;
            String title=text(a.selectFirst("div.caption b"));if(title==null)title=text(a.selectFirst("div.caption"));
            String id=idOf(href);if(title==null || title.isEmpty() || id==null || !seen.add(id))continue;
            out.add(new MangaEntry(info.id,id,title,image(a.selectFirst("img"))));
        }
        if(out.isEmpty())throw SourceException.parse("Dynasty directory page contains no series links",null);
        boolean more=false;for(Element a:doc.select(".pagination a[href]"))if(a.text().contains("→")||a.text().trim().equals("Next"))more=true;
        return new PageResult<>(out,more);
    }
    PageResult<MangaEntry> parseSearch(Document doc)throws SourceException {
        List<MangaEntry> out=new ArrayList<>();Set<String> seen=new HashSet<>();
        for(Element a:doc.select("dl.chapter-list dd > a.name[href]")){
            String href=a.absUrl("href");if(!SERIES.matcher(path(href)).matches())continue;
            String id=idOf(href),title=a.text().trim();if(id==null || title.isEmpty() || !seen.add(id))continue;
            out.add(new MangaEntry(info.id,id,title,null));
        }
        if(out.isEmpty() && doc.selectFirst(".searches.show")==null)throw SourceException.parse("Unexpected Dynasty search response",null);
        return new PageResult<>(out,false);
    }
    static String path(String url){try{return java.net.URI.create(url).getPath();}catch(Exception e){return "";}}
    public MangaDetails getDetails(String id,CancellationToken t)throws SourceException{return parseDetails(document(urlOf(id),t));}
    MangaDetails parseDetails(Document doc)throws SourceException {
        Element t=doc.selectFirst("#main .tag-title b");if(t==null)throw SourceException.parse("Dynasty series title missing",null);
        MangaDetails d=new MangaDetails();d.title=t.text().trim();
        List<String> authors=new ArrayList<>(),artists=new ArrayList<>();
        Element heading=doc.selectFirst("#main .tag-title");
        if(heading!=null)for(Element a:heading.select("a[href^=/authors/]")){String n=a.text().trim();if(n.isEmpty()||authors.contains(n))continue;authors.add(n);}
        d.author=authors.isEmpty()?null:String.join(", ",authors);d.artist=null;
        d.alternateTitles.clear();
        d.coverUrl=image(doc.selectFirst("#main .cover img, #main .row.cover-chapters img"));
        Element desc=doc.selectFirst("#main .description");
        if(desc!=null){StringBuilder sb=new StringBuilder();for(Element p:desc.select("p")){if(sb.length()>0)sb.append('\n');sb.append(p.text().trim());}if(sb.length()==0)sb.append(desc.text().trim());d.description=sb.length()==0?null:sb.toString();}
        for(Element a:doc.select("#main .tag-tags a.label")){String g=a.text().trim();if(!g.isEmpty()&&!d.genres.contains(g))d.genres.add(g);}
        d.status=HtmlSource.status(text(doc.selectFirst("#main .tag-status")));
        return d;
    }
    public List<ChapterEntry> getChapters(String id,CancellationToken t)throws SourceException{return parseChapters(document(urlOf(id),t));}
    List<ChapterEntry> parseChapters(Document doc)throws SourceException {
        List<ChapterEntry> out=new ArrayList<>();Set<String> seen=new HashSet<>();
        for(Element a:doc.select("#main dl.chapter-list dd a.name[href]")){
            String href=a.absUrl("href");if(!CHAPTER.matcher(path(href)).matches())continue;String cid=idOf(href);if(cid==null||!seen.add(cid))continue;
            long at=0;Element dd=a.parent();if(dd!=null){Element sm=dd.selectFirst("small");if(sm!=null){Matcher m=Pattern.compile("released\\s+([A-Z][a-z]{2}) (\\d{1,2}) '(\\d{2})").matcher(sm.text());if(m.find())try{at=java.time.LocalDate.parse("20"+m.group(3)+"-"+month(m.group(1))+"-"+String.format("%02d",Integer.parseInt(m.group(2)))).atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli();}catch(Exception ignored){}}}
            out.add(new ChapterEntry(cid,a.text().trim(),number(a.text()),at));
        }
        if(out.isEmpty() && doc.selectFirst("#main dl.chapter-list")==null)throw SourceException.parse("Dynasty chapter list missing",null);
        return out;
    }
    private static String month(String m){switch(m){case"Jan":return"01";case"Feb":return"02";case"Mar":return"03";case"Apr":return"04";case"May":return"05";case"Jun":return"06";case"Jul":return"07";case"Aug":return"08";case"Sep":return"09";case"Oct":return"10";case"Nov":return"11";default:return"12";}}
    public List<String> getPages(String manga,String chapter,CancellationToken t)throws SourceException{
        if(!SERIES.matcher(path(urlOf(manga))).matches() || !CHAPTER.matcher(path(urlOf(chapter))).matches())throw SourceException.parse("Invalid Dynasty series or chapter identifier",null);
        return parsePages(document(urlOf(chapter),t));
    }
    List<String> parsePages(Document doc)throws SourceException {
        for(Element s:doc.select("script")){Matcher m=Pattern.compile("var\\s+pages\\s*=\\s*(\\[.*?\\])\\s*;",Pattern.DOTALL).matcher(s.data());if(!m.find())continue;
            LinkedHashSet<String> out=new LinkedHashSet<>();try{for(JsonElement e:JsonParser.parseString(m.group(1)).getAsJsonArray()){
                String raw=e.getAsJsonObject().get("image").getAsString();java.net.URI u=java.net.URI.create(doc.baseUri()).resolve(raw);
                if(!allowed(u) || !u.getPath().startsWith("/system/releases/"))throw new IllegalArgumentException("Foreign page URL");out.add(u.toASCIIString());
            }}catch(Exception e){throw SourceException.parse("Invalid Dynasty page list",e);}
            if(!out.isEmpty())return new ArrayList<>(out);
        }
        throw SourceException.parse("Dynasty reader contains no complete page list",null);
    }
}
