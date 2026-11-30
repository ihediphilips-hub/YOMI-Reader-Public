package com.kage.reader.sources;

import com.google.gson.*;
import org.jsoup.nodes.*;
import java.util.*;
import java.util.regex.*;

/** WEBTOON official catalogue, episode list API and viewer pages. No locked/paid episode access is attempted. */
public final class WebtoonSource extends HtmlSource {
    public WebtoonSource(SourceInfo i,HttpClient h,ConnectorProfile p){super(i,h,p);}
    private static final Pattern TITLE=Pattern.compile("/[a-z]{2}/[a-z0-9\\-_]+/[a-z0-9\\-_]+/list\\?title_no=\\d+");
    private static final Pattern VIEWER=Pattern.compile("/[a-z]{2}/[a-z0-9\\-_]+/[a-z0-9\\-_]+/[a-z0-9\\-_]+/viewer\\?title_no=\\d+&episode_no=\\d+");
    private static final String DESKTOP="Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/124 Safari/537.36";
    private final Map<String,String> titles=new java.util.concurrent.ConcurrentHashMap<>();
    public Map<String,String> getImageHeaders(){Map<String,String> h=new HashMap<>();h.put("User-Agent",DESKTOP);h.put("Referer","https://www.webtoons.com/");return h;}
    public PageResult<MangaEntry> getPopular(int page,CancellationToken t)throws SourceException{
        if(page!=1)throw SourceException.unsupported("WEBTOON ranked catalogue pagination (only the observed daily list is served)");
        return parseCatalogue(document("https://m.webtoons.com/en/",t));
    }
    PageResult<MangaEntry> parseCatalogue(Document doc)throws SourceException {
        List<MangaEntry> out=new ArrayList<>();Set<String> seen=new HashSet<>();
        for(Element a:doc.select("a[href*=title_no]")){
            String href=a.absUrl("href");if(!TITLE.matcher(route(href)).matches())continue;
            Matcher m=Pattern.compile("title_no=(\\d+)").matcher(href);if(!m.find())continue;
            String id=m.group(1),title=text(a.selectFirst(".info_text .title,.title,.subj"));
            if(title==null || title.isEmpty())title=a.attr("title");
            if(title.isEmpty() || !seen.add(id))continue;
            titles.put(id,href);
            out.add(new MangaEntry(info.id,id,title,image(a.selectFirst("img"))));
        }
        if(out.isEmpty())throw SourceException.parse("WEBTOON page contains no series cards",null);
        return new PageResult<>(out,false);
    }
    static String route(String url){java.net.URI u=java.net.URI.create(url);return u.getRawPath()+(u.getRawQuery()==null?"":"?"+u.getRawQuery());}
    static String titleNo(String id)throws SourceException{
        if(id==null || !id.matches("\\d{1,12}"))throw SourceException.parse("Invalid WEBTOON series identifier",null);return id;
    }
    public MangaDetails getDetails(String id,CancellationToken t)throws SourceException{
        String no=titleNo(id),url=titles.get(no);
        if(url==null){Document list=document("https://m.webtoons.com/en/",t);parseCatalogue(list);url=titles.get(no);}
        if(url==null)throw SourceException.parse("WEBTOON series is not in the observed daily list; open it from the catalogue first",null);
        return parseDetails(document(url,t));
    }
    MangaDetails parseDetails(Document doc)throws SourceException {
        Element t=doc.selectFirst("h2.title,h1.title,.detail_header .title");if(t==null)throw SourceException.parse("WEBTOON series title missing",null);
        MangaDetails d=new MangaDetails();d.title=t.text().trim();
        Element s=doc.selectFirst("a.summary,p.summary");if(s!=null)d.description=s.text().trim();
        Element g=doc.selectFirst("span.genre,.genre");if(g!=null)for(String x:g.text().split("\\s*[·,|]\\s*"))if(!x.trim().isEmpty())d.genres.add(x.trim());
        Element au=doc.selectFirst(".author_area .author,.author");if(au!=null)d.author=au.text().trim();
        d.coverUrl=image(doc.selectFirst(".detail_header img,.poster img,img"));
        d.status=MangaStatus.UNKNOWN;return d;
    }
    public List<ChapterEntry> getChapters(String id,CancellationToken t)throws SourceException{
        String no=titleNo(id);List<ChapterEntry> out=new ArrayList<>();Set<String> seen=new HashSet<>();long cursor=0;
        for(int guard=0;guard<40;guard++){
            t.throwIfCancelled();JsonObject r=api("/api/v1/webtoon/"+no+"/episodes?pageSize=100&cursor="+cursor,t);
            for(ChapterEntry c:parseEpisodes(r))if(seen.add(c.id))out.add(c);
            if(!r.has("nextCursor") || r.get("nextCursor").isJsonNull())break;
            long next=r.get("nextCursor").getAsLong();if(next<=cursor)break;cursor=next;
        }
        if(out.isEmpty())throw SourceException.unsupported("WEBTOON returned no public episodes for this series");
        out.sort((a,b)->Double.compare(b.number,a.number));
        return out;
    }
    JsonObject api(String route,CancellationToken t)throws SourceException {
        HttpClient.TextResponse r=http.getText("https://m.webtoons.com"+route,getImageHeaders(),t);
        if(!r.finalUrl.startsWith("https://m.webtoons.com/"))throw SourceException.parse("WEBTOON API redirect left its host",null);
        JsonObject root;try{root=JsonParser.parseString(r.text).getAsJsonObject();}catch(Exception e){throw SourceException.parse("Invalid WEBTOON episode JSON",e);}
        if(root.has("success") && !root.get("success").getAsBoolean())throw SourceException.parse("WEBTOON API reported failure",null);
        if(!root.has("result"))throw SourceException.parse("WEBTOON API response missing result",null);
        return root.getAsJsonObject("result");
    }
    List<ChapterEntry> parseEpisodes(JsonObject result)throws SourceException {
        if(!result.has("episodeList"))throw SourceException.parse("WEBTOON episode list missing",null);
        List<ChapterEntry> out=new ArrayList<>();
        for(JsonElement v:result.getAsJsonArray("episodeList")){
            JsonObject e=v.getAsJsonObject();String link=e.has("viewerLink")?e.get("viewerLink").getAsString():"";
            if(!VIEWER.matcher(link).matches())throw SourceException.parse("Unexpected WEBTOON episode link",null);
            String name=e.has("episodeTitle")?e.get("episodeTitle").getAsString():"";long at=e.has("exposureDateMillis")?e.get("exposureDateMillis").getAsLong():0;
            out.add(new ChapterEntry(link,name,number(name),at));
        }
        return out;
    }
    public List<String> getPages(String manga,String chapter,CancellationToken t)throws SourceException{
        titleNo(manga);String path=route(urlOf(chapter));if(!VIEWER.matcher(path).matches() || !path.contains("title_no="+manga+"&"))throw SourceException.parse("Invalid WEBTOON episode identifier",null);
        return parsePages(document("https://www.webtoons.com"+path,t));
    }
    List<String> parsePages(Document doc)throws SourceException {
        LinkedHashSet<String> out=new LinkedHashSet<>();
        for(Element img:doc.select("#_imageList img[data-url]")){String u=resolveImage(img,img.attr("data-url"));if(u!=null)out.add(u);}
        if(out.isEmpty())throw SourceException.parse("WEBTOON viewer contains no page images (locked or age-gated episode)",null);
        return new ArrayList<>(out);
    }
}
