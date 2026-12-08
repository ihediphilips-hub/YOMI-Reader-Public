package com.kage.reader.sources;
import org.jsoup.Jsoup;
import java.nio.file.*;
import java.time.*;
import java.util.*;
public final class ChapterReleaseDateTest {
    static int checks;
    static void check(boolean ok){checks++;if(!ok)throw new AssertionError("case "+checks);}
    static LocalDate day(String raw){return Instant.ofEpochMilli(ChapterReleaseDate.parse(raw)).atZone(ZoneId.systemDefault()).toLocalDate();}
    public static void main(String[] args)throws Exception{
        check(day("Nov. 27, 2026, 8:37 a.m.").equals(LocalDate.of(2026,11,27)));
        check(day("Sept. 24, 2026, 5:06 p.m.").equals(LocalDate.of(2026,9,24)));
        check(day("October 23, 2026").equals(LocalDate.of(2026,10,23)));
        check(ChapterReleaseDate.parse("2026-10-23T00:00:00Z")==1792713600000L);
        check(ChapterReleaseDate.parse("1792713600")==1792713600000L);
        check(ChapterReleaseDate.parse(null)==0 && ChapterReleaseDate.parse("")==0);
        check(ChapterReleaseDate.parse("Feb 30, 2026")==0 && ChapterReleaseDate.parse("unknown")==0);
        ConnectorProfile p=new ConnectorProfile();p.sourceId="mgeko";p.type="mgeko";p.hosts=new String[]{"mgeko.cc","www.mgeko.cc"};
        SourceInfo info=new SourceInfo.Builder("mgeko","Mgeko").baseUrl("https://www.mgeko.cc").build();
        MgekoSource source=new MgekoSource(info,new HttpClient(),p);
        String html=Files.readString(Path.of(args[0]));
        List<ChapterEntry> chapters=source.parseChapters(Jsoup.parse(html,"https://www.mgeko.cc/manga/qjqe-closed-classroom/all-chapters/"));
        check(chapters.size()>=5);
        for(ChapterEntry c:chapters)check(c.uploadedAt>0);
        check(chapters.stream().map(c->c.uploadedAt).distinct().count()>1);
        check(Instant.ofEpochMilli(chapters.get(0).uploadedAt).atZone(ZoneId.systemDefault()).toLocalDate().equals(LocalDate.of(2026,11,27)));
        System.out.println("PASS: "+checks+" release-date parsing and recorded MangaGeko chapter cases; no live network.");
    }
}
