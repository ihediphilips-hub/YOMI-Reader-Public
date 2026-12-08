package com.kage.reader.core;

import java.io.*;
import java.util.*;
import java.util.zip.*;

/** Portable CBZ (ZIP container) chapter rules. Pages retain reading order and original encoded bytes. */
public final class ChapterArchive {
    private ChapterArchive() {}
    public static final String FILE_EXTENSION = ".cbz";
    public static final String MIME_TYPE = "application/vnd.comicbook+zip";
    public static String fileName(String chapter) { return safeName(chapter) + FILE_EXTENSION; }

    public static String safeName(String name) {
        String s = name == null ? "" : name.trim().replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]", "_");
        s = s.replaceAll("^[. ]+|[. ]+$", "");
        if (s.isEmpty()) s = "Untitled";
        return limitName(s,100,180);
    }
    private static String limitName(String value,int chars,int bytes) {
        StringBuilder out=new StringBuilder();int used=0;
        for(int pos=0;pos<value.length();){int code=value.codePointAt(pos);String next=new String(Character.toChars(code));
            int size=next.getBytes(java.nio.charset.StandardCharsets.UTF_8).length;
            if(out.length()+next.length()>chars || used+size>bytes)break;
            out.append(next);used+=size;pos+=next.length();
        }
        return out.toString();
    }
    public static String distinctName(String base,String identity) {
        return limitName(safeName(base),80,140)+" ("+Integer.toHexString(identity.hashCode())+")";
    }
    public static String extension(byte[] b) throws IOException {
        if (b.length >= 8 && (b[0]&255)==137 && b[1]==80 && b[2]==78 && b[3]==71) return ".png";
        if (b.length >= 3 && (b[0]&255)==255 && (b[1]&255)==216 && (b[2]&255)==255) return ".jpg";
        if (b.length >= 6 && b[0]=='G' && b[1]=='I' && b[2]=='F') return ".gif";
        if (b.length >= 12 && b[0]=='R' && b[1]=='I' && b[2]=='F' && b[3]=='F' && b[8]=='W' && b[9]=='E' && b[10]=='B' && b[11]=='P') return ".webp";
        if (b.length >= 12 && b[4]=='f' && b[5]=='t' && b[6]=='y' && b[7]=='p') {
            String brands=new String(b,8,Math.min(32,b.length-8),java.nio.charset.StandardCharsets.US_ASCII);
            if(brands.contains("avif") || brands.contains("avis"))return ".avif";
        }
        throw new IOException("Source returned a non-image page");
    }
    public static String pageName(int index, byte[] bytes) throws IOException {
        return String.format(Locale.ROOT,"%05d",index+1) + extension(bytes);
    }
    public static void addPage(ZipOutputStream zip,int index,byte[] bytes) throws IOException {
        ZipEntry e=new ZipEntry(pageName(index,bytes));
        // Already compressed image bytes: STORE avoids wasting battery recompressing JPEG/WebP.
        CRC32 crc=new CRC32();crc.update(bytes);e.setMethod(ZipEntry.STORED);
        e.setSize(bytes.length);e.setCompressedSize(bytes.length);e.setCrc(crc.getValue());
        zip.putNextEntry(e);zip.write(bytes);zip.closeEntry();
    }
    public static int count(File file)throws IOException{try(ZipFile zip=new ZipFile(file)){return zip.size();}}
    /** Verify CRC, ordering and count before a chapter is committed as complete. */
    public static void verify(File file,int expected) throws IOException {
        try(ZipFile z=new ZipFile(file)) {
            Enumeration<? extends ZipEntry> en=z.entries();int count=0;byte[] buffer=new byte[32768];
            while(en.hasMoreElements()) {
                ZipEntry e=en.nextElement();String prefix=String.format(Locale.ROOT,"%05d.",count+1);
                if(e.isDirectory() || !e.getName().startsWith(prefix) || !e.getName().matches("[0-9]{5}\\.(jpg|png|webp|gif|avif)"))throw new IOException("Invalid chapter page order");
                CRC32 crc=new CRC32();try(InputStream in=z.getInputStream(e)){int n;while((n=in.read(buffer))!=-1)crc.update(buffer,0,n);}
                if(crc.getValue()!=e.getCrc())throw new IOException("Chapter ZIP failed CRC check");count++;
            }
            if(count!=expected || count==0)throw new IOException("Incomplete chapter ZIP");
        }
    }
}
