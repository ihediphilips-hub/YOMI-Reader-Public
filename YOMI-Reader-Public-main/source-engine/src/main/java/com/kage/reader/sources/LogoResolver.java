package com.kage.reader.sources;

import org.jsoup.Jsoup;
import org.jsoup.nodes.*;
import java.util.*;
import java.net.URI;

/** Discovers only explicitly branded images/icons, never arbitrary og:image cover art. */
public final class LogoResolver {
    private LogoResolver() {}
    public static List<String> candidates(String html,String pageUrl){
        Document doc=Jsoup.parse(html,pageUrl);
        LinkedHashSet<String> out=new LinkedHashSet<>();
        for(Element e:doc.select(".logo img,.site-logo img,.site-branding img,a#home img,img#logo,header a[href=/] img")){
            String u=HtmlSource.image(e);if(u!=null)out.add(u);
        }
        for(Element e:doc.select("meta[property=og:logo],meta[name=msapplication-TileImage],meta[property=og:image:logo]")) {
            String u=HtmlSource.resolveImage(e,e.attr("content"));if(u!=null)out.add(u);
        }
        List<Element> icons=new ArrayList<>();
        for(Element e:doc.select("link[rel=mask-icon][href],link[href]")){
            String rel=e.attr("rel").toLowerCase(Locale.ROOT);
            if(rel.contains("icon") && !e.attr("type").toLowerCase(Locale.ROOT).contains("svg") && !e.attr("href").toLowerCase(Locale.ROOT).matches(".*\\.svg(?:[?#].*)?$"))icons.add(e);
        }
        icons.sort((a,b)->Integer.compare(score(b),score(a)));
        for(Element e:icons){String u=HtmlSource.resolveImage(e,e.attr("href"));if(u!=null)out.add(u);}
        for(String path:new String[]{"/apple-touch-icon.png","/apple-touch-icon-precomposed.png","/favicon-192x192.png","/favicon-32x32.png","/favicon.ico"}){
            try{URI u=URI.create(pageUrl).resolve(path);if("https".equalsIgnoreCase(u.getScheme()))out.add(u.toString());}catch(Exception ignored){}
        }
        return new ArrayList<>(out);
    }
    static int score(Element e){
        int n=e.attr("rel").contains("apple")?180:0;
        for(String size:e.attr("sizes").split(" "))try{n=Math.max(n,Integer.parseInt(size.split("x")[0]));}catch(Exception ignored){}
        if(e.attr("type").contains("svg"))n=-1; // Android BitmapFactory cannot decode SVG.
        return n;
    }
}
