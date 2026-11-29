package com.kage.reader.sources;

import org.jsoup.Jsoup;
import org.jsoup.nodes.*;
import java.net.URI;
import java.util.*;

/** Experimental ToonGod path. No assumption that challenge success proves parser compatibility. */
public final class VerificationGatedMadaraSource extends HtmlSource {
    private final ProfiledMadaraSource parser;
    public VerificationGatedMadaraSource(SourceInfo info,HttpClient http) {
        super(info,http,profile(info));parser=new ProfiledMadaraSource(info,http,profile);
    }
    private static ConnectorProfile profile(SourceInfo info) {
        ConnectorProfile p=new ConnectorProfile();p.sourceId=info.id;p.type="madara";
        String h=URI.create(info.baseUrl).getHost();
        p.hosts=h!=null && h.startsWith("www.")?new String[]{h,h.substring(4)}:new String[]{h};p.popular=info.baseUrl+"/";
        p.research="Experimental runtime markup gate; no real cleared ToonGod fixture available";return p;
    }
    @Override public PageResult<MangaEntry> getPopular(int page,CancellationToken t)throws SourceException {
        if(page<1)throw SourceException.parse("Invalid page",null);
        Document d=document(profile.popular,t);
        requireMadara(d);
        for(int n=1;n<page;n++) {
            String next=next(d);if(next==null)return new PageResult<>(Collections.emptyList(),false);
            d=document(next,t);requireMadara(d);
        }
        return parser.parseListing(d,false);
    }
    static void requireMadara(Document d)throws SourceException {
        boolean cards=d.selectFirst(".page-item-detail .post-title a[href],.c-tabs-item__content .post-title a[href]")!=null;
        boolean structure=d.selectFirst(".post-title h1,.post-title h3,li.wp-manga-chapter,.reading-content img,img.wp-manga-chapter-img")!=null;
        if(!cards && !structure)throw SourceException.parse("Verified website does not expose the expected manga structure; source adapter needs research",null);
    }
    @Override public MangaDetails getDetails(String id,CancellationToken t)throws SourceException {
        Document d=document(urlOf(id),t);requireMadara(d);return parser.parseDetails(d);
    }
    @Override public List<ChapterEntry> getChapters(String id,CancellationToken t)throws SourceException {
        Document d=document(urlOf(id),t);requireMadara(d);List<ChapterEntry> chapters=parser.parseChapters(d);
        if(!chapters.isEmpty())return chapters;
        // Only use chapter AJAX if its literal endpoint is exposed by this page's scripts.
        boolean observed=false;
        for(Element script:d.select("script")) {
            String code=script.data();
            if(script.hasAttr("src") && code.isEmpty()) {
                String src=script.absUrl("src");
                if(idOf(src)!=null && (src.contains("manga-single") || src.contains("chapter")))code=http.getString(src,getImageHeaders(),t);
            }
            if(code.contains("/ajax/chapters/")){observed=true;break;}
        }
        if(observed && d.selectFirst("#manga-chapters-holder")!=null) {
            String endpoint=d.baseUri().split("\\?",2)[0].replaceAll("/+$","")+"/ajax/chapters/";
            Map<String,String> h=new HashMap<>(getImageHeaders());h.put("Referer",d.baseUri());h.put("X-Requested-With","XMLHttpRequest");
            chapters=parser.parseChapters(Jsoup.parse(http.postReadOnlyForm(endpoint,Collections.emptyMap(),h,d.baseUri(),t),d.baseUri()));
        }
        if(chapters.isEmpty())throw SourceException.parse("Chapter structure remains unverified after browser verification",null);
        return chapters;
    }
    @Override public List<String> getPages(String manga,String chapter,CancellationToken t)throws SourceException {
        Document d=document(urlOf(chapter),t);requireMadara(d);return images(d,".reading-content img,img.wp-manga-chapter-img");
    }
}
