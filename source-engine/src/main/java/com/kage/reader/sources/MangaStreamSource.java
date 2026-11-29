package com.kage.reader.sources;

import com.google.gson.*;
import org.jsoup.nodes.*;
import java.net.URI;
import java.util.*;

/**
 * Shared, audited parser for the MangaStream/MangaThemesia WordPress theme family
 * (.listupd/.bsx cards, #chapterlist, #readerarea). Only sites with a recorded
 * profile and captured fixtures use it; it is never a catch-all.
 */
public final class MangaStreamSource extends HtmlSource {
    public MangaStreamSource(SourceInfo i,HttpClient h,ConnectorProfile p){super(i,h,p);}
    private String pageUrl(String pattern,int page)throws SourceException{
        if(pattern==null || pattern.isEmpty())throw SourceException.unsupported("this catalogue on "+info.name);
        if(page<1)throw SourceException.parse("Page index must be positive",null);
        if(pattern.contains("{page}"))return pattern.replace("{page}",String.valueOf(page));
        if(page>1)throw SourceException.unsupported("catalogue pagination on "+info.name);
        return pattern;
    }
    public PageResult<MangaEntry> getPopular(int page,CancellationToken t)throws SourceException{return parseListing(document(pageUrl(profile.popular,page),t));}
    public PageResult<MangaEntry> getLatest(int page,CancellationToken t)throws SourceException{return parseListing(document(pageUrl(profile.latest,page),t));}
    public PageResult<MangaEntry> search(String q,int page,CancellationToken t)throws SourceException{
        if(profile.search==null || profile.search.isEmpty())throw SourceException.unsupported("search on "+info.name);
        if(page<1)throw SourceException.parse("Page index must be positive",null);
        String url=profile.search.replace("{query}",encode(q)).replace("{page}",String.valueOf(page));
        return parseListing(document(url,t));
    }
    PageResult<MangaEntry> parseListing(Document doc)throws SourceException {
        List<MangaEntry> out=new ArrayList<>();Set<String> seen=new HashSet<>();
        for(Element card:doc.select(".listupd .bsx, .listupd .bs, .bsx")){
            Element a=card.selectFirst("a[href]");if(a==null)continue;
            String id=idOf(a.absUrl("href"));if(id==null || !seen.add(id))continue;
            String title=text(card.selectFirst(".tt"));
            if(title==null || title.isEmpty())title=a.attr("title");
            if(title.isEmpty())continue;
            out.add(new MangaEntry(info.id,id,title,image(card.selectFirst(".limit img,img"))));
        }
        if(out.isEmpty())throw SourceException.parse("MangaStream theme page contains no series cards",null);
        boolean more=false;for(Element a:doc.select(".pagination a[href],a.next.page-numbers,a[rel=next]"))if(a.absUrl("href").length()>0)more=true;
        return new PageResult<>(out,more);
    }
    public MangaDetails getDetails(String id,CancellationToken t)throws SourceException{return parseDetails(document(urlOf(id),t));}
    MangaDetails parseDetails(Document doc)throws SourceException {
        Element h=doc.selectFirst("h1.entry-title,h1.seriestucontent,.entry-title");if(h==null)throw SourceException.parse("MangaStream series title missing",null);
        MangaDetails d=new MangaDetails();d.title=h.text().trim();
        d.coverUrl=image(doc.selectFirst(".thumb img,.seriestucontl img,.limit img,img.wp-post-image"));
        Element desc=doc.selectFirst(".entry-content[itemprop=description],.wd-full .manga-excerpt,.desc,.seriesdesc");if(desc!=null)d.description=desc.text().trim();
        for(Element a:doc.select(".genxed a,.seriestugenre a,[itemprop=genre] a")){String g=a.text().trim();if(!g.isEmpty() && !d.genres.contains(g))d.genres.add(g);}
        for(Element e:doc.select(".tsinfo .imptdt")){String v=e.text();if(v.toLowerCase(Locale.ROOT).contains("status"))d.status=status(v);}
        Element alt=doc.selectFirst(".alternative,.alt-title");if(alt!=null)d.alternateTitles.add(alt.text().trim());
        return d;
    }
    public List<ChapterEntry> getChapters(String id,CancellationToken t)throws SourceException{return parseChapters(document(urlOf(id),t));}
    List<ChapterEntry> parseChapters(Document doc)throws SourceException {
        List<ChapterEntry> out=new ArrayList<>();Set<String> seen=new HashSet<>();
        for(Element a:doc.select("#chapterlist li a,#chapterlist a[href],.eplister li a")){
            String id=idOf(a.absUrl("href"));if(id==null || !seen.add(id))continue;
            String name=text(a.selectFirst(".chapternum"));
            if(name==null || name.isEmpty()){
                String raw=a.text().replaceAll("\\s+"," ").trim();
                name=raw.length()>80?raw.substring(0,80):raw;
            }
            if(name.isEmpty())continue;
            out.add(new ChapterEntry(id,name,number(name),0));
        }
        if(out.isEmpty())throw SourceException.parse("MangaStream chapter list contains no chapters",null);
        return out;
    }
    public List<String> getPages(String manga,String chapter,CancellationToken t)throws SourceException{
        if(idOf(urlOf(manga))==null)throw SourceException.parse("Invalid series identifier",null);
        if(idOf(urlOf(chapter))==null)throw SourceException.parse("Invalid chapter identifier",null);
        return parsePages(document(urlOf(chapter),t));
    }
    List<String> parsePages(Document doc)throws SourceException {
        LinkedHashSet<String> out=new LinkedHashSet<>();
        for(Element img:doc.select("#readerarea img, .ts_reader img")){String u=image(img);if(u!=null)out.add(u);}
        if(out.isEmpty())readDeclaredPayload(doc,out);
        if(out.isEmpty())throw SourceException.parse("Reader page contains no images",null);
        return new ArrayList<>(out);
    }
    /**
     * Newer MangaThemesia releases ship the page list as JSON inside
     * {@code ts_reader.run({...})} instead of image tags. Only the images the page
     * itself declares in that payload are read; no endpoint is synthesised.
     */
    static void readDeclaredPayload(Document doc,Set<String> out){
        String marker="ts_reader.run(";
        for(Element script:doc.select("script")){
            String data=script.data();int at=data.indexOf(marker);
            while(at>=0){
                String json=balancedObject(data,at+marker.length());
                if(json!=null)collectSources(json,doc.baseUri(),out);
                at=data.indexOf(marker,at+marker.length());
            }
        }
    }
    static void collectSources(String json,String base,Set<String> out){
        JsonElement root;
        try{root=JsonParser.parseString(json);}catch(Exception e){return;}
        if(root==null || !root.isJsonObject())return;
        JsonElement sources=root.getAsJsonObject().get("sources");
        if(sources==null || !sources.isJsonArray())return;
        for(JsonElement s:sources.getAsJsonArray()){
            if(!s.isJsonObject())continue;
            JsonElement images=s.getAsJsonObject().get("images");
            if(images==null || !images.isJsonArray())continue;
            for(JsonElement u:images.getAsJsonArray()){
                String v=secureUrl(base,u.isJsonPrimitive()?u.getAsString():null);
                if(v!=null)out.add(v);
            }
        }
    }
    static String secureUrl(String base,String raw){
        if(raw==null)return null;
        String v=raw.trim().replace(" ","%20");if(v.isEmpty())return null;
        try{
            URI u=URI.create(base).resolve(v);
            if(!"https".equalsIgnoreCase(u.getScheme()) || u.getHost()==null || u.getUserInfo()!=null)return null;
            return u.toASCIIString();
        }catch(Exception e){return null;}
    }
    static String balancedObject(String s,int from){
        int start=s.indexOf('{',from);if(start<0)return null;
        int depth=0;boolean str=false,esc=false;
        for(int i=start;i<s.length();i++){
            char c=s.charAt(i);
            if(str){
                if(esc)esc=false;
                else if(c=='\\')esc=true;
                else if(c=='"')str=false;
            }else if(c=='"')str=true;
            else if(c=='{')depth++;
            else if(c=='}'){depth--;if(depth==0)return s.substring(start,i+1);}
        }
        return null;
    }
}
