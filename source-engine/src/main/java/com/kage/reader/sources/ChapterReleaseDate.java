package com.kage.reader.sources;

import java.time.*;
import java.time.format.*;
import java.util.Locale;

/** Parse only a date actually supplied by the source. Unknown is zero, never today's date. */
public final class ChapterReleaseDate {
    private ChapterReleaseDate() {}
    public static long parse(String value) {
        if(value==null || value.trim().isEmpty())return 0;
        String raw=value.trim();
        try {return Instant.parse(raw).toEpochMilli();}catch(RuntimeException ignored){}
        try {return OffsetDateTime.parse(raw).toInstant().toEpochMilli();}catch(RuntimeException ignored){}
        if(raw.matches("[0-9]{10}|[0-9]{13}"))try {long n=Long.parseLong(raw);return raw.length()==10?n*1000:n;}catch(RuntimeException ignored){}
        String clean=raw.replace(".","").replace("Sept","Sep");
        // Django source dates: Nov. 27, 2026, 8:37 a.m. (keep the date, discard only time).
        clean=clean.replaceFirst(",\\s*\\d{1,2}:\\d{2}.*$","").trim();
        clean=clean.replaceFirst("(?i)(\\d)(st|nd|rd|th)\\b","$1");
        for(String pattern:new String[]{"MMM d, uuuu","MMMM d, uuuu","d MMM uuuu","d MMMM uuuu","uuuu-MM-dd","MM/dd/uuuu","uuuu/MM/dd"}){
            try {LocalDate d=LocalDate.parse(clean,new DateTimeFormatterBuilder().parseCaseInsensitive().appendPattern(pattern).toFormatter(Locale.ENGLISH).withResolverStyle(ResolverStyle.STRICT));return d.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();}catch(RuntimeException ignored){}
        }
        return 0;
    }
}
