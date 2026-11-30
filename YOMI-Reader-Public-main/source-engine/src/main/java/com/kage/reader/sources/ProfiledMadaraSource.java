package com.kage.reader.sources;

import org.jsoup.Jsoup;
import org.jsoup.nodes.*;
import com.google.gson.*;
import java.util.*;
import java.util.regex.*;

/** Madara with audited routes, observed AJAX only, and source-owned identifiers. */
public class ProfiledMadaraSource extends HtmlSource {
    public ProfiledMadaraSource(SourceInfo i,HttpClient h,ConnectorProfile p){super(i,h,p);}
    private final Map<String,CatalogueOption> discoveredOptions=new java.util.concurrent.ConcurrentHashMap<>();
    public List<CatalogueOption> getCatalogueOptions(CancellationToken t)throws SourceException {
        return parseOptions(document(operation(profile.popular,1,""),t));
    }
    List<CatalogueOption> parseOptions(Document doc) {
        List<CatalogueOption> result=new ArrayList<>();Set<String> seen=new HashSet<>();
        for(Element a:doc.select("a[href]")) {
            String u=a.absUrl("href"),label=a.text().trim();
            if(label.isEmpty() || idOf(u)==null || !seen.add(u))continue;
            CatalogueOption.Kind kind=null;
            if(u.contains("m_orderby="))kind=CatalogueOption.Kind.SORT;
            else if(u.matches(".*(?:manga|webtoon|manhwa|comics)-genre/[^?#]+.*"))kind=CatalogueOption.Kind.GENRE;
            if(kind!=null && result.size()<160){CatalogueOption option=new CatalogueOption(label,u,kind);result.add(option);discoveredOptions.put(u,option);}
        }
        return result;
    }
    public PageResult<MangaEntry> browseOption(String url,int page,CancellationToken t)throws SourceException {
        if(!discoveredOptions.containsKey(url))throw SourceException.parse("Catalogue option was not supplied by this source",null);
        return listing(url,page,"",t);
    }
    public PageResult<MangaEntry> getPopular(int p,CancellationToken t)throws SourceException{return listing(profile.popular,p,"",t);}
    public PageResult<MangaEntry> getLatest(int p,CancellationToken t)throws SourceException{return listing(profile.latest,p,"",t);}
    public PageResult<MangaEntry> search(String q,int p,CancellationToken t)throws SourceException{return listing(profile.search,p,q,t);}
    protected PageResult<MangaEntry> listing(String pattern,int page,String query,CancellationToken t)throws SourceException{
        String url=operation(pattern,1,query);Document first=document(url,t);
        if(page==1)return parseListing(first,false);
        // Follow actual HTML next links when present. Do not manufacture /page/N routes.
        if(next(first)!=null){
            Document current=first;
            for(int n=1;n<page;n++){
                t.throwIfCancelled();String next=next(current);
                if(next==null)return new PageResult<>(Collections.emptyList(),false);
                current=document(next,t);
            }
            return parseListing(current,false);
        }
        Element nav=first.selectFirst("#navigation-ajax[data-template]");
        JsonObject vars=object(first,"__madara_query_vars");JsonObject config=object(first,"madara");
        if(nav==null || vars==null || config==null || !config.has("ajaxurl"))return new PageResult<>(Collections.emptyList(),false);
        String endpoint=config.get("ajaxurl").getAsString();if(idOf(endpoint)==null)throw SourceException.parse("Invalid catalogue AJAX URL",null);
        Map<String,String> form=new LinkedHashMap<>();form.put("action","madara_load_more");
        form.put("page",String.valueOf(page-1));form.put("template",nav.attr("data-template"));flatten("vars",vars,form);
        Map<String,String> headers=new HashMap<>(getImageHeaders());headers.put("Referer",first.baseUri());headers.put("X-Requested-With","XMLHttpRequest");
        String html=http.postReadOnlyForm(endpoint,form,headers,first.baseUri(),t);t.throwIfCancelled();
        return parseListing(Jsoup.parse(html,first.baseUri()),true);
    }
    static JsonObject object(Document d,String name)throws SourceException{
        Pattern p=Pattern.compile("(?:var\\s+)?"+Pattern.quote(name)+"\\s*=\\s*(\\{.*?\\})\\s*;",Pattern.DOTALL);
        for(Element s:d.select("script")){
            Matcher m=p.matcher(s.data());if(m.find())try{return JsonParser.parseString(m.group(1)).getAsJsonObject();}
            catch(Exception e){throw SourceException.parse("Invalid public pagination configuration",e);}
        }
        return null;
    }
    static void flatten(String key,JsonElement value,Map<String,String> out){
        if(value.isJsonObject())for(Map.Entry<String,JsonElement> e:value.getAsJsonObject().entrySet())flatten(key+"["+e.getKey()+"]",e.getValue(),out);
        else if(value.isJsonArray()){int i=0;for(JsonElement e:value.getAsJsonArray())flatten(key+"["+(i++)+"]",e,out);}
        else if(!value.isJsonNull())out.put(key,value.getAsString());
    }
    PageResult<MangaEntry> parseListing(Document doc,boolean fragment)throws SourceException{
        List<MangaEntry> out=new ArrayList<>();Set<String> seen=new HashSet<>();
        if(doc.selectFirst(".search-wrap.no-results")!=null)return new PageResult<>(out,false);
        for(Element card:doc.select(".page-item-detail,.c-tabs-item__content,.manga__item,.c-blog__summary")){
            Element a=card.selectFirst(".post-title a[href],.manga-name a[href],h3 a[href],h4 a[href],h5 a[href]");
            if(a==null){Element titleElement=card.selectFirst(".manga-name,.post-title");
                if(titleElement!=null){Element candidate=card.selectFirst("a[href]:has(img)");if(candidate!=null)a=candidate;}}

            if(a==null)continue;String id=idOf(a.absUrl("href"));String title=a.text().trim();
            if(title.isEmpty())title=text(card.selectFirst(".manga-name,.post-title"));
            if(title==null)title="";
            if(id!=null && !title.isEmpty() && seen.add(id))out.add(new MangaEntry(info.id,id,title,image(card.selectFirst("img"))));
        }
        if(out.isEmpty() && !fragment && doc.selectFirst(".no-posts,.not-found,.search-wrap.no-results")==null)
            throw SourceException.parse("Response does not contain the expected Madara catalogue",null);
        boolean more=fragment?!out.isEmpty() && doc.selectFirst(".no-posts")==null:next(doc)!=null || doc.selectFirst("#navigation-ajax[data-template]")!=null;
        return new PageResult<>(out,more);
    }
    public MangaDetails getDetails(String id,CancellationToken t)throws SourceException{return parseDetails(document(urlOf(id),t));}
    MangaDetails parseDetails(Document doc)throws SourceException{
        Element h=doc.selectFirst(".post-title h1,.post-title h3,#manga-title h1");if(h==null)throw SourceException.parse("Manga details title missing",null);
        MangaDetails d=new MangaDetails();d.title=h.text().trim();d.coverUrl=image(doc.selectFirst(".summary_image img"));
        d.description=text(doc.selectFirst(".description-summary .summary__content,.summary__content,.manga-excerpt"));
        d.author=joined(doc.select(".author-content a"));d.artist=joined(doc.select(".artist-content a"));
        if(d.author==null)d.author=text(doc.selectFirst(".author-content"));
        if(d.artist==null)d.artist=text(doc.selectFirst(".artist-content"));
        for(Element e:doc.select(".genres-content a"))if(!e.text().isEmpty())d.genres.add(e.text());
        for(Element e:doc.select(".post-content_item")){
            String heading=text(e.selectFirst(".summary-heading"));String value=text(e.selectFirst(".summary-content"));
            if(heading==null || value==null)continue;String k=heading.toLowerCase(Locale.ROOT);
            if(k.contains("status")||k.contains("estado"))d.status=status(value);
            if(k.contains("alternative")||k.contains("alt name"))d.alternateTitles.add(value);
            if(k.contains("release")||k.contains("year"))d.releaseInformation=value;
        }
        return d;
    }
    public List<ChapterEntry> getChapters(String id,CancellationToken t)throws SourceException{
        Document doc=document(urlOf(id),t);List<ChapterEntry> out=parseChapters(doc);
        if(!out.isEmpty())return out;
        if(profile.chapterAjax){
            String ajax=doc.baseUri().split("\\?",2)[0].replaceAll("/+$","")+"/ajax/chapters/";
            if(idOf(ajax)==null)throw SourceException.parse("Invalid chapter AJAX URL",null);
            Map<String,String> h=new HashMap<>(getImageHeaders());h.put("Referer",doc.baseUri());h.put("X-Requested-With","XMLHttpRequest");
            out=parseChapters(Jsoup.parse(http.postReadOnlyForm(ajax,Collections.emptyMap(),h,doc.baseUri(),t),doc.baseUri()));
        }
        if(out.isEmpty() && doc.selectFirst(".no-chapters,.no-posts")==null)
            throw SourceException.parse("Chapter extraction returned no entries; dynamic or locked chapter structure",null);
        return out;
    }
    List<ChapterEntry> parseChapters(Document doc){
        List<ChapterEntry> out=new ArrayList<>();Set<String> seen=new HashSet<>();
        for(Element li:doc.select("li.wp-manga-chapter")){
            Element a=null;for(Element candidate:li.select("a[href]"))if(!candidate.text().trim().isEmpty()){a=candidate;break;}
            if(a==null)continue;String id=idOf(a.absUrl("href"));
            if(id!=null && seen.add(id))out.add(new ChapterEntry(id,a.text().trim(),number(a.text()),0));
        }
        return out;
    }
    public List<String> getPages(String manga,String chapter,CancellationToken t)throws SourceException{
        // Preserve the exact observed chapter URL; no invented style=list query.
        return parsePages(document(urlOf(chapter),t));
    }
    List<String> parsePages(Document doc)throws SourceException{
        return images(doc,".reading-content img,img.wp-manga-chapter-img,div.page-break > img");
    }
}
