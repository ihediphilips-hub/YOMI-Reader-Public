package com.kage.reader.sources;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;
import java.net.URI;
import java.net.URLEncoder;
import java.util.*;
import java.util.regex.*;

/** Shared transport/URL utilities, never a shared site parser. */
abstract class HtmlSource implements MangaSource {
    protected final SourceInfo info;
    protected final HttpClient http;
    protected final ConnectorProfile profile;
    HtmlSource(SourceInfo info, HttpClient http, ConnectorProfile profile) {
        this.info=info; this.http=http; this.profile=profile;
    }
    public SourceInfo getInfo(){ return info; }
    protected Document document(String url, CancellationToken token) throws SourceException {
        token.throwIfCancelled();
        HttpClient.TextResponse r=http.getText(url, getImageHeaders(), token);
        token.throwIfCancelled();
        try { if(!allowed(URI.create(r.finalUrl)))throw SourceException.parse("Redirect left the configured source hosts",null); }
        catch(IllegalArgumentException e){throw SourceException.parse("Invalid redirect URL",null);}
        Document doc=Jsoup.parse(r.text, r.finalUrl);
        token.throwIfCancelled(); return doc;
    }
    protected String operation(String pattern,int page,String query) throws SourceException {
        if(pattern==null || pattern.isEmpty()) throw SourceException.unsupported("operation on "+info.name);
        if(page<1) throw SourceException.parse("Page index must be positive",null);
        return pattern.replace("{page}",String.valueOf(page)).replace("{query}",encode(query));
    }
    protected String urlOf(String id) throws SourceException {
        try {
            URI base=URI.create(info.baseUrl.endsWith("/")? info.baseUrl:info.baseUrl+"/");
            URI u=base.resolve(id).normalize();
            if(!allowed(u)) throw new IllegalArgumentException();
            return u.toASCIIString();
        } catch(Exception e){throw SourceException.parse("Invalid or foreign source identifier",null);}
    }
    protected String idOf(String href) {
        try {
            URI u=URI.create(href).normalize();
            if(!allowed(u) || u.getRawPath()==null || u.getRawPath().equals("/")) return null;
            return u.getRawPath()+(u.getRawQuery()==null?"":"?"+u.getRawQuery());
        } catch(Exception e){return null;}
    }
    protected boolean allowed(URI u){
        if(!"https".equalsIgnoreCase(u.getScheme()) || u.getUserInfo()!=null || (u.getPort()!=-1 && u.getPort()!=443))return false;
        for(String h:profile.hosts) if(h.equalsIgnoreCase(u.getHost()))return true;
        return false;
    }
    protected static String encode(String s){
        try {return URLEncoder.encode(s==null?"":s,"UTF-8");}catch(Exception e){throw new IllegalArgumentException(e);}
    }
    static String image(Element img){
        if(img==null)return null;
        for(String a:new String[]{"data-src","data-lazy-src","data-original","data-cfsrc"}) {
            String u=resolveImage(img,img.attr(a));if(u!=null)return u;
        }
        String set=img.hasAttr("data-srcset")?img.attr("data-srcset"):img.attr("srcset");
        double max=-1;String best=null;
        for(String entry:set.split(",")) {
            String[] parts=entry.trim().split("\\s+");
            if(parts.length==0)continue;
            double size=0;
            if(parts.length>1) try{size=Double.parseDouble(parts[1].replaceAll("[wx]$",""));}catch(Exception ignored){}
            String u=resolveImage(img,parts[0]);if(u!=null && size>max){max=size;best=u;}
        }
        return best!=null?best:resolveImage(img,img.attr("src"));
    }
    static String resolveImage(Element element,String raw){
        try {
            String v=raw.trim().replace(" ","%20"); if(v.isEmpty())return null;
            URI u=URI.create(element.baseUri()).resolve(v);
            if(!"https".equalsIgnoreCase(u.getScheme()) || u.getHost()==null || u.getUserInfo()!=null)return null;
            return u.toASCIIString();
        }catch(Exception e){return null;}
    }
    protected List<String> images(Document doc,String selector) throws SourceException {
        LinkedHashSet<String> out=new LinkedHashSet<>();
        for(Element i:doc.select(selector)){String u=image(i);if(u!=null)out.add(u);}
        if(out.isEmpty())throw SourceException.parse("Reading response contains no usable image URLs",null);
        return new ArrayList<>(out);
    }
    static String text(Element e){return e==null?null:e.text().trim();}
    static String joined(Elements es){StringJoiner s=new StringJoiner(", ");for(Element e:es)if(!e.text().trim().isEmpty())s.add(e.text().trim());return s.length()==0?null:s.toString();}
    static double number(String s){
        Matcher m=Pattern.compile("(?iu)(?:chapter|ch\\.?|cap[ií]tulo|episode|ep\\.?|فصل|الفصل|#)\\s*(\\d+(?:\\.\\d+)?)").matcher(s);
        if(!m.find()) return Double.NaN; try{return Double.parseDouble(m.group(1));}catch(Exception e){return Double.NaN;}
    }
    static MangaStatus status(String s){
        if(s==null)return MangaStatus.UNKNOWN;String t=s.toLowerCase(Locale.ROOT);
        if(t.contains("ongoing")||t.contains("publishing")||t.contains("em andamento"))return MangaStatus.ONGOING;
        if(t.contains("completed")||t.contains("finished")||t.contains("complete"))return MangaStatus.COMPLETED;
        if(t.contains("hiatus"))return MangaStatus.HIATUS; if(t.contains("cancelled"))return MangaStatus.CANCELLED;
        return MangaStatus.UNKNOWN;
    }
    static long date(Element e){if(e==null)return 0;String raw=e.attr("datetime");try{return java.time.OffsetDateTime.parse(raw).toInstant().toEpochMilli();}catch(Exception ignored){}return 0;}
    protected String next(Document doc){
        Element n=doc.selectFirst("a[rel=next],a.next.page-numbers,a.nextpostslink,a.next");
        if(n==null) for(Element a:doc.select("a[href]"))if(a.text().trim().equals("Next")){n=a;break;}
        if(n==null)return null;String href=n.absUrl("href");return idOf(href)==null?null:href;
    }
}
