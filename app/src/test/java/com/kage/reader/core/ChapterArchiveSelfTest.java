package com.kage.reader.core;

import java.io.*;
import java.util.*;
import java.util.zip.*;

/** Executed by archiveSelfTest/check. Real encoded images, ZIP round trips, CRC and failure checks. */
public final class ChapterArchiveSelfTest {
    private static int checks;
    private static void check(boolean ok,String message){checks++;if(!ok)throw new AssertionError(message);}
    private static void chunk(DataOutputStream out,String type,byte[] bytes)throws IOException {
        byte[] tag=type.getBytes("ASCII");out.writeInt(bytes.length);out.write(tag);out.write(bytes);
        CRC32 crc=new CRC32();crc.update(tag);crc.update(bytes);out.writeInt((int)crc.getValue());
    }
    private static byte[] png(int seed)throws Exception {
        ByteArrayOutputStream data=new ByteArrayOutputStream();
        try(DeflaterOutputStream compressed=new DeflaterOutputStream(data)){
            for(int y=0;y<40;y++){compressed.write(0);for(int x=0;x<24;x++){compressed.write(x*7);compressed.write(y*5);compressed.write(seed);}}
        }
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();DataOutputStream out=new DataOutputStream(bytes);
        out.write(new byte[]{(byte)137,80,78,71,13,10,26,10});
        ByteArrayOutputStream header=new ByteArrayOutputStream();DataOutputStream h=new DataOutputStream(header);
        h.writeInt(24);h.writeInt(40);h.write(new byte[]{8,2,0,0,0});
        chunk(out,"IHDR",header.toByteArray());chunk(out,"IDAT",data.toByteArray());chunk(out,"IEND",new byte[0]);out.flush();return bytes.toByteArray();
    }
    public static void main(String[] args)throws Exception {
        File dir=new File(args[0]);if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException("Test output unavailable");
        check("Chapter 1".equals(ChapterArchive.safeName("Chapter 1")),"chapter name preserved");
        check("Chapter_ 2_ The_ Name".equals(ChapterArchive.safeName("Chapter: 2/ The? Name")),"filesystem characters escaped");
        for(String input:new String[]{"../..","a/b","a\\b","\u0000",".","   ","< >:*?\"|"}){
            String safe=ChapterArchive.safeName(input);check(!safe.isEmpty()&&!safe.contains("/")&&!safe.contains("\\")&&!safe.equals(".."),"safe path "+input);
        }
        check(ChapterArchive.safeName("x".repeat(200)).length()==100,"bounded name");
        check(ChapterArchive.safeName("章".repeat(200)).getBytes("UTF-8").length<=180,"Unicode filesystem byte limit");
        check(ChapterArchive.distinctName("章".repeat(200),"one").endsWith("("+Integer.toHexString("one".hashCode())+")"),"disambiguation survives long title");
        check(".jpg".equals(ChapterArchive.extension(new byte[]{(byte)255,(byte)216,(byte)255})),"JPEG");
        check(".gif".equals(ChapterArchive.extension("GIF89a".getBytes("ASCII"))),"GIF");
        check(".webp".equals(ChapterArchive.extension("RIFF0000WEBP".getBytes("ASCII"))),"WebP");
        check(".avif".equals(ChapterArchive.extension(new byte[]{0,0,0,20,'f','t','y','p','a','v','i','f'})),"AVIF");
        boolean rejected=false;try{ChapterArchive.extension("<html>error</html>".getBytes());}catch(IOException e){rejected=true;}check(rejected,"HTML denied");
        check("Chapter 1.cbz".equals(ChapterArchive.fileName("Chapter 1")),"CBZ output filename");
        check("Chapter_ 2.cbz".equals(ChapterArchive.fileName("Chapter: 2")),"safe CBZ output filename");
        check("application/vnd.comicbook+zip".equals(ChapterArchive.MIME_TYPE),"CBZ MIME type");
        File zipFile=new File(dir,ChapterArchive.fileName("Chapter 1"));List<byte[]> pages=new ArrayList<>();for(int i=0;i<12;i++)pages.add(png(i));
        try(ZipOutputStream z=new ZipOutputStream(new FileOutputStream(zipFile))){for(int i=0;i<pages.size();i++)ChapterArchive.addPage(z,i,pages.get(i));}
        ChapterArchive.verify(zipFile,12);check(true,"CBZ CRC and full count");
        File legacy=new File(dir,"Legacy chapter.zip");java.nio.file.Files.copy(zipFile.toPath(),legacy.toPath(),java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        ChapterArchive.verify(legacy,12);check(true,"legacy ZIP remains readable by the same archive reader");legacy.delete();
        try(ZipFile zip=new ZipFile(zipFile)){Enumeration<? extends ZipEntry> entries=zip.entries();int index=0;while(entries.hasMoreElements()){
            ZipEntry e=entries.nextElement();check(e.getName().equals(String.format(Locale.ROOT,"%05d.png",index+1)),"page order");
            check(e.getMethod()==ZipEntry.STORED,"no costly recompression");
            byte[] actual=zip.getInputStream(e).readAllBytes();check(Arrays.equals(pages.get(index),actual),"original image bytes preserved");index++;
        }check(index==12,"all pages");}
        rejected=false;try{ChapterArchive.verify(zipFile,13);}catch(IOException e){rejected=true;}check(rejected,"missing page denied");
        File bad=new File(dir,"bad.zip");try(ZipOutputStream z=new ZipOutputStream(new FileOutputStream(bad))){z.putNextEntry(new ZipEntry("../escape.png"));z.write(png(1));z.closeEntry();}
        rejected=false;try{ChapterArchive.verify(bad,1);}catch(IOException e){rejected=true;}check(rejected,"traversal ZIP denied");
        try(RandomAccessFile corrupt=new RandomAccessFile(zipFile,"rw")){
            // The first STORED entry has a 30-byte local header followed by name and extra data.
            corrupt.seek(26);int name=corrupt.readUnsignedByte()|(corrupt.readUnsignedByte()<<8);
            int extra=corrupt.readUnsignedByte()|(corrupt.readUnsignedByte()<<8);
            long offset=30L+name+extra+40;corrupt.seek(offset);int value=corrupt.readUnsignedByte();corrupt.seek(offset);corrupt.write(value^1);
        }
        rejected=false;try{ChapterArchive.verify(zipFile,12);}catch(IOException e){rejected=true;}check(rejected,"corrupted page CRC denied");
        zipFile.delete();bad.delete();
        System.out.println("ChapterArchiveSelfTest: "+checks+" checks, 0 failures; real PNG pages, archive order, original bytes, CRC and unsafe-path rejection.");
    }
}
