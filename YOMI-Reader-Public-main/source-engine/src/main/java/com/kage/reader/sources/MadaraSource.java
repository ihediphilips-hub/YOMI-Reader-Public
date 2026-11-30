package com.kage.reader.sources;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;

import java.io.UnsupportedEncodingException;
import java.net.MalformedURLException;
import java.net.URL;
import java.net.URLEncoder;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Generic connector for sites built on the "Madara" WordPress manga theme. It is written from the
 * theme's usual markup and is NOT confirmed against any particular site: where a site uses another
 * layout it fails with "Unexpected response from the source" instead of showing wrong data.
 * Ids are site paths (e.g. "/manga/some-title/").
 */
public final class MadaraSource implements MangaSource {
    private static final String[] SLUGS = {"manga", "series", "webtoon", "manhwa", "comic", "comics", "read"};
    private static final Pattern CHAPTER_NUMBER =
            Pattern.compile("(?i)(?:ch(?:apter)?\\.?|episode|ep\\.?)\\s*(\\d+(?:\\.\\d+)?)");
    private static final Pattern RELATIVE_DATE =
            Pattern.compile("(?i)(\\d+)\\s*(min|hour|day|week|month|year)");

    private final SourceInfo info;
    private final HttpClient http;
    private final String base;
    private final String origin;
    private volatile String slug;

    public MadaraSource(SourceInfo info, HttpClient http) {
        this.info = info;
        this.http = http;
        String b = info.baseUrl;
        while (b.endsWith("/")) b = b.substring(0, b.length() - 1);
        this.base = b;
        String o = b;
        try {
            URL u = new URL(b);
            o = u.getProtocol() + "://" + u.getAuthority();
        } catch (MalformedURLException ignored) {
            // keep base as origin
        }
        this.origin = o;
    }

    @Override
    public SourceInfo getInfo() {
        return info;
    }

    // ------------------------------------------------------------ listings

    @Override
    public PageResult<MangaEntry> getPopular(int page, CancellationToken token) throws SourceException {
        return listing(page, "views", token);
    }

    @Override
    public PageResult<MangaEntry> getLatest(int page, CancellationToken token) throws SourceException {
        return listing(page, "latest", token);
    }

    private PageResult<MangaEntry> listing(int page, String order, CancellationToken token)
            throws SourceException {
        String known = slug;
        List<String> candidates = known != null ? Arrays.asList(known) : Arrays.asList(SLUGS);
        SourceException last = null;
        for (String candidate : candidates) {
            String url = base + "/" + candidate + "/" + (page > 1 ? "page/" + page + "/" : "")
                    + "?m_orderby=" + order;
            try {
                List<MangaEntry> items = parseListing(http.getString(url, headers(), token), url);
                if (!items.isEmpty()) {
                    slug = candidate;
                    return new PageResult<>(items, true);
                }
                if (known != null) return new PageResult<>(items, false);
            } catch (SourceException e) {
                if (e.kind == SourceException.Kind.CANCELLED) throw e;
                if (known != null && page > 1 && e.httpCode == 404) {
                    return new PageResult<>(new ArrayList<MangaEntry>(), false);
                }
                if (known != null) throw e;
                boolean notFound = e.kind == SourceException.Kind.SITE_UNAVAILABLE && e.httpCode == 404;
                if (!notFound) throw e;
                last = e;
            }
        }
        if (last != null) throw last;
        throw SourceException.parse("No catalogue found (the site may not use the Madara layout)", null);
    }

    @Override
    public PageResult<MangaEntry> search(String query, int page, CancellationToken token)
            throws SourceException {
        String url = base + "/" + (page > 1 ? "page/" + page + "/" : "") + "?s=" + encode(query)
                + "&post_type=wp-manga";
        try {
            List<MangaEntry> items = parseListing(http.getString(url, headers(), token), url);
            return new PageResult<>(items, !items.isEmpty());
        } catch (SourceException e) {
            if (page > 1 && e.httpCode == 404) return new PageResult<>(new ArrayList<MangaEntry>(), false);
            throw e;
        }
    }

    private List<MangaEntry> parseListing(String html, String pageUrl) {
        Document doc = Jsoup.parse(html, pageUrl);
        Elements cards = doc.select("div.page-item-detail, div.c-tabs-item__content, div.manga__item");
        List<MangaEntry> out = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (Element card : cards) {
            Element a = card.selectFirst("h3 a, h4 a, h5 a, .post-title a, .manga-title a");
            if (a == null) a = card.selectFirst("a[href]");
            if (a == null) continue;
            String id = idOf(a.absUrl("href"));
            if (id == null || !seen.add(id)) continue;
            Element img = card.selectFirst("img");
            String title = a.text().trim();
            if (title.isEmpty() && img != null) title = img.attr("alt").trim();
            if (title.isEmpty()) continue;
            out.add(new MangaEntry(info.id, id, title, imageUrl(img)));
        }
        return out;
    }

    // ------------------------------------------------------------- details

    @Override
    public MangaDetails getDetails(String mangaId, CancellationToken token) throws SourceException {
        String url = urlOf(mangaId);
        Document doc = Jsoup.parse(http.getString(url, headers(), token), url);
        MangaDetails d = new MangaDetails();
        Element title = doc.selectFirst("div.post-title h1, div.post-title h3, .post-title");
        if (title != null) {
            Element copy = title.clone();
            copy.select("span").remove();
            d.title = copy.text().trim();
        }
        d.coverUrl = imageUrl(doc.selectFirst("div.summary_image img"));
        Element desc = doc.selectFirst("div.description-summary div.summary__content, "
                + "div.summary__content, div.manga-excerpt");
        if (desc != null) d.description = desc.text().trim();
        d.author = joinText(doc.select("div.author-content a"));
        d.artist = joinText(doc.select("div.artist-content a"));
        for (Element g : doc.select("div.genres-content a")) {
            String t = g.text().trim();
            if (!t.isEmpty()) d.genres.add(t);
        }
        for (Element item : doc.select("div.post-content_item")) {
            Element heading = item.selectFirst(".summary-heading");
            Element content = item.selectFirst(".summary-content");
            if (heading != null && content != null && heading.text().toLowerCase(Locale.ROOT).contains("status")) {
                d.status = statusOf(content.text());
            }
        }
        boolean empty = (d.title == null || d.title.isEmpty()) && d.description == null;
        if (empty) throw SourceException.parse("Unexpected details page", null);
        return d;
    }

    // ------------------------------------------------------------ chapters

    @Override
    public List<ChapterEntry> getChapters(String mangaId, CancellationToken token) throws SourceException {
        String url = urlOf(mangaId);
        Document page = Jsoup.parse(http.getString(url, headers(), token), url);
        List<ChapterEntry> chapters = parseChapters(page);
        if (!chapters.isEmpty()) return chapters;

        Map<String, String> ajaxHeaders = headers();
        ajaxHeaders.put("X-Requested-With", "XMLHttpRequest");
        String ajaxUrl = url.endsWith("/") ? url + "ajax/chapters/" : url + "/ajax/chapters/";
        try {
            Document fragment = Jsoup.parse(http.postForm(ajaxUrl, new LinkedHashMap<String, String>(),
                    ajaxHeaders, token), url);
            chapters = parseChapters(fragment);
            if (!chapters.isEmpty()) return chapters;
        } catch (SourceException e) {
            if (e.kind == SourceException.Kind.CANCELLED) throw e;
            // fall through to the older admin-ajax endpoint
        }

        Element holder = page.selectFirst("#manga-chapters-holder[data-id], [data-post], input.rating-post-id");
        String postId = null;
        if (holder != null) {
            postId = holder.hasAttr("data-id") ? holder.attr("data-id")
                    : holder.hasAttr("data-post") ? holder.attr("data-post") : holder.attr("value");
        }
        if (postId != null && !postId.isEmpty()) {
            Map<String, String> form = new LinkedHashMap<>();
            form.put("action", "manga_get_chapters");
            form.put("manga", postId);
            Document fragment = Jsoup.parse(http.postForm(origin + "/wp-admin/admin-ajax.php", form,
                    ajaxHeaders, token), url);
            chapters = parseChapters(fragment);
        }
        return chapters;
    }

    private List<ChapterEntry> parseChapters(Document doc) {
        List<ChapterEntry> out = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (Element li : doc.select("li.wp-manga-chapter")) {
            Element a = li.selectFirst("a[href]");
            if (a == null) continue;
            String id = idOf(a.absUrl("href"));
            if (id == null || !seen.add(id)) continue;
            String name = a.text().trim();
            Element dateEl = li.selectFirst("span.chapter-release-date");
            long date = dateEl == null ? 0 : parseDate(dateEl.text().trim());
            double number = Double.NaN;
            Matcher m = CHAPTER_NUMBER.matcher(name);
            if (m.find()) number = Double.parseDouble(m.group(1));
            out.add(new ChapterEntry(id, name, number, date));
        }
        return out;
    }

    // --------------------------------------------------------------- pages

    @Override
    public List<String> getPages(String mangaId, String chapterId, CancellationToken token)
            throws SourceException {
        String url = urlOf(chapterId) + (chapterId.contains("?") ? "&" : "?") + "style=list";
        Document doc = Jsoup.parse(http.getString(url, headers(), token), url);
        List<String> pages = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (Element img : doc.select("div.reading-content img, div.page-break img, img.wp-manga-chapter-img")) {
            String u = imageUrl(img);
            if (u != null && seen.add(u)) pages.add(u);
        }
        if (pages.isEmpty()) {
            throw SourceException.parse("No pages found (the chapter may be locked or use another layout)", null);
        }
        return pages;
    }

    // ------------------------------------------------------------- helpers

    private Map<String, String> headers() {
        Map<String, String> h = new LinkedHashMap<>();
        h.put("Referer", base + "/");
        return h;
    }

    private String urlOf(String id) {
        return id.startsWith("http") ? id : origin + (id.startsWith("/") ? id : "/" + id);
    }

    /** Site path of a URL ("/manga/title/"), or null if it points elsewhere or to the site root. */
    private String idOf(String href) {
        if (href == null || href.isEmpty()) return null;
        try {
            URL u = new URL(href);
            String path = u.getPath();
            if (path == null || path.isEmpty() || path.equals("/")) return null;
            return path;
        } catch (MalformedURLException e) {
            return null;
        }
    }

    private static String imageUrl(Element img) {
        if (img == null) return null;
        String[] attrs = {"data-src", "data-lazy-src", "data-cfsrc", "src"};
        for (String attr : attrs) {
            String v = img.absUrl(attr).trim();
            if (!v.isEmpty() && !v.startsWith("data:")) return v;
        }
        String srcset = img.hasAttr("data-srcset") ? img.attr("data-srcset") : img.attr("srcset");
        if (!srcset.isEmpty()) {
            String first = srcset.split(",")[0].trim().split("\\s+")[0];
            if (!first.isEmpty() && !first.startsWith("data:")) {
                try {
                    return new URL(new URL(img.baseUri()), first).toString();
                } catch (MalformedURLException e) {
                    return first;
                }
            }
        }
        return null;
    }

    private static String joinText(Elements els) {
        StringBuilder sb = new StringBuilder();
        for (Element e : els) {
            String t = e.text().trim();
            if (t.isEmpty()) continue;
            if (sb.length() > 0) sb.append(", ");
            sb.append(t);
        }
        return sb.length() == 0 ? null : sb.toString();
    }

    private static MangaStatus statusOf(String text) {
        String t = text.toLowerCase(Locale.ROOT);
        if (t.contains("ongoing") || t.contains("on going") || t.contains("publishing")) return MangaStatus.ONGOING;
        if (t.contains("complete") || t.contains("end") || t.contains("finished")) return MangaStatus.COMPLETED;
        if (t.contains("hiatus") || t.contains("on hold")) return MangaStatus.HIATUS;
        if (t.contains("cancel") || t.contains("drop")) return MangaStatus.CANCELLED;
        return MangaStatus.UNKNOWN;
    }

    private static String encode(String s) {
        try {
            return URLEncoder.encode(s, "UTF-8");
        } catch (UnsupportedEncodingException e) {
            return s;
        }
    }

    private static long parseDate(String text) {
        if (text.isEmpty()) return 0;
        Matcher rel = RELATIVE_DATE.matcher(text);
        if (rel.find() && text.toLowerCase(Locale.ROOT).contains("ago")) {
            long n = Long.parseLong(rel.group(1));
            String unit = rel.group(2).toLowerCase(Locale.ROOT);
            long ms;
            if (unit.startsWith("min")) ms = 60_000L;
            else if (unit.startsWith("hour")) ms = 3_600_000L;
            else if (unit.startsWith("day")) ms = 86_400_000L;
            else if (unit.startsWith("week")) ms = 7 * 86_400_000L;
            else if (unit.startsWith("month")) ms = 30 * 86_400_000L;
            else ms = 365 * 86_400_000L;
            return System.currentTimeMillis() - n * ms;
        }
        String[] patterns = {"MMMM d, yyyy", "MMM d, yyyy", "dd/MM/yyyy", "yyyy-MM-dd"};
        for (String p : patterns) {
            try {
                return new SimpleDateFormat(p, Locale.ENGLISH).parse(text).getTime();
            } catch (ParseException ignored) {
                // try the next pattern
            }
        }
        return 0;
    }
}
