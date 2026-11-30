package com.kage.reader.sources;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * Offline regression tests over recorded HTTP responses. No network, no Android dependency.
 */
public final class FixtureTest {
    private static int checks;
    private static final List<String> failures = new ArrayList<>();

    public static void main(String[] args) throws Exception {
        Map<String, ConnectorProfile> profiles = ConnectorFactory.profiles();
        check(profiles.size() >= 15, "profiles loaded");
        int sources = 0;
        com.google.gson.JsonArray evidence = com.google.gson.JsonParser.parseString(fixture("expected.json")).getAsJsonArray();
        Map<String,com.google.gson.JsonObject> expectedDetails = new HashMap<>(), expectedReader = new HashMap<>();
        for(com.google.gson.JsonElement e:evidence) {
            com.google.gson.JsonObject o=e.getAsJsonObject();
            if("details".equals(o.get("operation").getAsString()))expectedDetails.put(o.get("sourceId").getAsString(),o);
            if("reader".equals(o.get("operation").getAsString()))expectedReader.put(o.get("sourceId").getAsString(),o);
        }
        for (ConnectorProfile p : profiles.values()) {
            if (!"madara".equals(p.type)) continue;
            String cat = fixture(p.sourceId + "-catalogue.html");
            if (cat == null) continue;
            sources++;
            SourceInfo info = info(p);
            ProfiledMadaraSource s = new ProfiledMadaraSource(info, new HttpClient(), p);
            Document catalogue = Jsoup.parse(cat, info.baseUrl + "/");
            PageResult<MangaEntry> list = s.parseListing(catalogue, false);
            check(!list.items.isEmpty(), p.sourceId + ": catalogue entries");
            for (MangaEntry e : list.items) {
                check(e.sourceId.equals(p.sourceId), p.sourceId + ": entry keeps its own source identity");
                check(e.id.startsWith("/"), p.sourceId + ": id is a site path");
                if (e.coverUrl != null) check(e.coverUrl.startsWith("https://"), p.sourceId + ": cover is https");
            }
            String latest = fixture(p.sourceId + "-latest.html");
            if(latest!=null)check(!s.parseListing(Jsoup.parse(latest,info.baseUrl+"/"),false).items.isEmpty(),p.sourceId+": latest listing");
            String detailsHtml = fixture(p.sourceId + "-details.html");
            if (detailsHtml != null) {
                MangaDetails d = s.parseDetails(Jsoup.parse(detailsHtml, info.baseUrl + "/"));
                check(d.title != null && !d.title.isEmpty(), p.sourceId + ": details title");
                check(d.title.equals(expectedDetails.get(p.sourceId).get("expectedTitle").getAsString()), p.sourceId+": exact recorded title");
                check(d.description == null || !d.description.contains("<"), p.sourceId + ": description is text");
            }
            String chaptersHtml = fixture(p.sourceId + "-chapters.html");
            if (chaptersHtml == null) chaptersHtml = detailsHtml;
            if (chaptersHtml != null) {
                List<ChapterEntry> chapters = s.parseChapters(Jsoup.parse(chaptersHtml, info.baseUrl + "/"));
                check(!chapters.isEmpty(), p.sourceId + ": chapters");
                check(chapters.size()==expectedDetails.get(p.sourceId).get("expectedChapters").getAsInt(), p.sourceId+": exact chapter count");
                List<String> expectedOrder = new ArrayList<>();
                for(org.jsoup.nodes.Element li:Jsoup.parse(chaptersHtml, info.baseUrl+"/").select("li.wp-manga-chapter")) {
                    for(org.jsoup.nodes.Element a:li.select("a[href]"))if(!a.text().trim().isEmpty()) {
                        String id=s.idOf(a.absUrl("href")); if(id!=null && !expectedOrder.contains(id))expectedOrder.add(id);break;
                    }
                }
                List<String> actualOrder=new ArrayList<>();for(ChapterEntry c:chapters)actualOrder.add(c.id);
                check(actualOrder.equals(expectedOrder), p.sourceId+": DOM chapter order retained");
                Set<String> ids = new HashSet<>();
                for (ChapterEntry c : chapters) {
                    check(ids.add(c.id), p.sourceId + ": chapter ids unique");
                    check(!c.name.isEmpty(), p.sourceId + ": chapter title present");
                }
            }
            String reader = fixture(p.sourceId + "-reader.html");
            if (reader != null) {
                Document rd = Jsoup.parse(reader, info.baseUrl + "/");
                List<String> pages = s.images(rd, ".reading-content img,img.wp-manga-chapter-img");
                check(!pages.isEmpty(), p.sourceId + ": reading pages");
                check(pages.size()==expectedReader.get(p.sourceId).get("expectedPages").getAsInt(), p.sourceId+": exact page count");
                check(new HashSet<>(pages).size() == pages.size(), p.sourceId + ": pages unique");
                for (String u : pages) check(u.startsWith("https://") && !u.contains(" "), p.sourceId + ": page URL clean");
            }
            String pagination = fixture(p.sourceId + "-pagination.html");
            if (pagination != null) {
                PageResult<MangaEntry> more = s.parseListing(Jsoup.parse(pagination, info.baseUrl + "/"), true);
                check(!more.items.isEmpty(), p.sourceId + ": AJAX pagination entries");
            }
            String search = fixture(p.sourceId + "-search.html");
            if (search != null && p.search != null) {
                PageResult<MangaEntry> results = s.parseListing(Jsoup.parse(search, info.baseUrl + "/"), false);
                Document sd = Jsoup.parse(search, info.baseUrl + "/");
                Set<String> expectedSearch = new HashSet<>(Arrays.asList("decadencescans","galaxydegenscans","ksgroupscans","lhtranslation","mangareadorg","mangasushi","richtoscan","toonily","hentaixdickgirl"));
                check(!expectedSearch.contains(p.sourceId) || !results.items.isEmpty(), p.sourceId + ": recorded search returns real manga cards");
            }
        }
        check(sources >= 10, "at least ten fixture-backed Madara sources");

        ConnectorProfile pill = profiles.get("mangapill");
        SourceInfo pillInfo = info(pill);
        MangaPillSource ps = new MangaPillSource(pillInfo, new HttpClient(), pill);
        check(!ps.parseListing(Jsoup.parse(fixture("mangapill-catalogue.html"),pillInfo.baseUrl)).items.isEmpty(),"mangapill: catalogue");
        check(!ps.parseListing(Jsoup.parse(fixture("mangapill-search.html"),pillInfo.baseUrl)).items.isEmpty(),"mangapill: search");
        String pillDetails = fixture("mangapill-details.html");
        if (pillDetails != null) {
            MangaDetails d = ps.parseDetails(Jsoup.parse(pillDetails, pillInfo.baseUrl));
            check(d.title != null && !d.title.isEmpty(), "mangapill: title");
            check(!d.genres.isEmpty(), "mangapill: genres");
            List<ChapterEntry> ch = ps.parseChapters(Jsoup.parse(pillDetails, pillInfo.baseUrl));
            check(!ch.isEmpty(), "mangapill: chapters");
        }
        String pillReader = fixture("mangapill-reader.html");
        if (pillReader != null) {
            List<String> pages = ps.images(Jsoup.parse(pillReader, pillInfo.baseUrl), "img.js-page");
            check(pages.size() > 10, "mangapill: reader pages");
        }

        ConnectorProfile tcb = profiles.get("tcbscans");
        if (tcb != null) {
            String tcbReader = fixture("tcbscans-reader.html");
            if (tcbReader != null) {
                SourceInfo ti = info(tcb);
                TcbSource ts = new TcbSource(ti,new HttpClient(),tcb);
                check(!ts.parseListing(Jsoup.parse(fixture("tcbscans-catalogue.html"),ti.baseUrl)).items.isEmpty(),"tcb: catalogue");
                check(!ts.parseChapters(Jsoup.parse(fixture("tcbscans-details.html"),ti.baseUrl)).isEmpty(),"tcb: chapters");
                check(!ts.parseDetails(Jsoup.parse(fixture("tcbscans-details.html"),ti.baseUrl)).title.isEmpty(),"tcb: details");
                List<String> pages = new TcbSource(ti, new HttpClient(), tcb)
                        .images(Jsoup.parse(tcbReader, ti.baseUrl), "img.fixed-ratio-content");
                check(pages.size() >= 5, "tcb: page images");
            }
        }

        ConnectorProfile ma = profiles.get("assortedscans");
        if (ma != null) {
            String maDetails = fixture("assortedscans-details.html");
            if (maDetails != null) {
                SourceInfo ai = info(ma);
                MangAdventureSource as = new MangAdventureSource(ai, new HttpClient(), ma);
                check(!as.parseListing(Jsoup.parse(fixture("assortedscans-catalogue.html"),ai.baseUrl)).items.isEmpty(),"assorted: catalogue");
                check(ma.search == null, "assorted: unverified search disabled");
                check(HtmlSource.image(Jsoup.parse(fixture("assortedscans-reader.html"),ai.baseUrl).selectFirst("#page-image"))!=null,"assorted: first page image");
                MangaDetails d = as.parseDetails(Jsoup.parse(maDetails, ai.baseUrl));
                check(d.title != null && !d.title.isEmpty(), "assorted: title");
                List<ChapterEntry> ch = as.parseChapters(Jsoup.parse(maDetails, ai.baseUrl));
                check(!ch.isEmpty(), "assorted: chapters");
            }
        }

        ConnectorProfile guardProfile = profiles.get("mangareadorg");
        SourceInfo guard = info(guardProfile);
        ProfiledMadaraSource guarded = new ProfiledMadaraSource(guard, new HttpClient(), guardProfile);
        check(guarded.idOf("https://evil.example/manga/x/") == null, "foreign host rejected");
        check(guarded.idOf("http://www.mangaread.org/manga/x/") == null, "http rejected");
        try {
            guarded.urlOf("//evil.example/x/");
            check(false, "scheme-relative foreign URL rejected");
        } catch (SourceException e) {
            check(e.kind == SourceException.Kind.PARSE, "scheme-relative foreign URL rejected");
        }

        Document img = Jsoup.parse("<img src=\"data:image/gif;base64,AA\" srcset=\"/a-110x150.jpg 110w, /a-350x476.jpg 350w\">", "https://example.org/");
        String chosen = HtmlSource.image(img.selectFirst("img"));
        check(chosen != null && chosen.endsWith("a-350x476.jpg"), "srcset prefers the largest real asset");

        String html = "<link rel=icon href=/fav-16.png sizes=16x16><link rel=apple-touch-icon href=/touch.png sizes=180x180>"
                + "<link rel=icon href=/v.svg type=image/svg+xml><header><a href=/ id=x><img src=/brand.png></a></header>"
                + "<img property=og:image src=/cover.jpg>";
        List<String> logos = LogoResolver.candidates(html, "https://example.org/");
        check(logos.contains("https://example.org/brand.png"), "logo: header brand image");
        check(!logos.contains("https://example.org/v.svg"), "logo: svg skipped");
        check(!logos.contains("https://example.org/cover.jpg"), "logo: cover art never used as logo");
        check(SourceException.format("x").userMessage().contains("format"), "format error is explicit");
        check(SourceException.http(404, false).kind == SourceException.Kind.NOT_FOUND, "404 is not found");
        check(SourceException.http(403, false).kind == SourceException.Kind.ACCESS_RESTRICTED, "403 is access restricted");
        check(!SourceException.http(403, false).userMessage().toLowerCase(Locale.ROOT).contains("password"), "errors never expose credentials");

        System.out.println(checks + " checks, " + failures.size() + " failures");
        for (String f : failures) System.out.println("FAIL " + f);
        if (!failures.isEmpty()) System.exit(1);
    }

    private static boolean profileSearchExpected(ConnectorProfile p) { return p.search != null && !p.search.isEmpty(); }

    private static SourceInfo info(ConnectorProfile p) {
        if (p == null) throw new IllegalStateException("missing profile");
        SourceInfo.Builder b = new SourceInfo.Builder(p.sourceId, p.sourceId)
                .baseUrl(p.hosts.length == 0 ? "https://example.org" : "https://" + p.hosts[0])
                .engine(p.type);
        for (Capability c : Capability.values()) b.capability(c);
        return b.build();
    }

    private static String fixture(String name) throws Exception {
        try (InputStream in = FixtureTest.class.getResourceAsStream("/fixtures/" + name)) {
            if (in == null) return null;
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    private static void check(boolean ok, String what) {
        checks++;
        if (!ok) failures.add(what);
    }
}
