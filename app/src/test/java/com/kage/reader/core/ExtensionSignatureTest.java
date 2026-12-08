package com.kage.reader.core;
import org.junit.*;
import java.io.*;
import java.nio.file.*;
import java.util.zip.*;
public class ExtensionSignatureTest {
 private static final String KEY="9add655a78e96c4ec7a53ef89dccb557cb5d767489fac5e785d671a5a75d4da2";
 private File fixture(){String path=System.getenv("YOMI_EXTENSION_APK_FIXTURE");Assume.assumeTrue("Optional recorded official APK path needed",path!=null);return new File(path);}
 @Test public void realApi16V2Signature()throws Exception{ExtensionSignature.verify(fixture(),KEY);}
 @Test public void differentRepositorySignerRejected()throws Exception{try{ExtensionSignature.verify(fixture(),"0000000000000000000000000000000000000000000000000000000000000000");Assert.fail();}catch(IOException expected){Assert.assertTrue(expected.getMessage().contains("does not match"));}}
 @Test public void alteredDexRejected()throws Exception{
  File input=fixture();Path scratch=Files.createTempFile("altered-extension-",".apk");try{
   try(ZipFile zip=new ZipFile(input);ZipOutputStream out=new ZipOutputStream(Files.newOutputStream(scratch))){
    java.util.Enumeration<? extends ZipEntry> entries=zip.entries();boolean altered=false;
    while(entries.hasMoreElements()){ZipEntry entry=entries.nextElement();byte[] data=zip.getInputStream(entry).readAllBytes();if(entry.getName().equals("classes.dex")){data[16]^=1;altered=true;}out.putNextEntry(new ZipEntry(entry.getName()));out.write(data);out.closeEntry();}Assert.assertTrue(altered);
   }
   try{ExtensionSignature.verify(scratch.toFile(),KEY);Assert.fail();}catch(IOException expected){Assert.assertTrue(expected.getMessage().contains("verification failed"));}
  }finally{Files.deleteIfExists(scratch);}
 }
}
