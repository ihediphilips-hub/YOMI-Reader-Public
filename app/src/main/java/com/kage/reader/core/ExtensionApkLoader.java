package com.kage.reader.core;
import android.content.Context;
import android.content.pm.*;
import android.os.Build;
import com.kage.reader.extensions.*;
import com.kage.reader.sources.*;
import com.kage.reader.sources.repo.PluginEntry;
import com.android.apksig.ApkVerifier;
import eu.kanade.tachiyomi.source.Source;
import eu.kanade.tachiyomi.source.SourceFactory;
import dalvik.system.DexClassLoader;
import java.io.*;
import java.util.*;
import java.security.MessageDigest;
/** Private, verified APK installation. No external storage or automatic execution during refresh. */
public final class ExtensionApkLoader {
 private final Context context;private final File dir;private final HttpClient http;
 public ExtensionApkLoader(Context context,HttpClient http){this.context=context;this.http=http;dir=new File(context.getFilesDir(),"extension-apks");ExtensionEnvironment.initialize(context);}
 private File file(PluginEntry e){if(e.packageName==null||!e.packageName.matches("[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z][a-zA-Z0-9_]*)+"))throw new IllegalArgumentException("Invalid extension package");return new File(dir,e.packageName+"-"+e.versionCode+".apk");}
 public MangaSource load(PluginEntry e,boolean download)throws Exception {
  if(Build.VERSION.SDK_INT<26)throw new IOException("Mihon extensions require Android 8 or newer. Built-in Yomi sources still work.");
  File apk=file(e);if(!apk.isFile()){
   if(!download)throw new IOException("Extension APK is missing. Reinstall it from Plugins.");dir.mkdirs();
   byte[] bytes=http.getBytes(e.apkUrl,Collections.emptyMap(),new CancellationToken());if(bytes==null||bytes.length>32*1024*1024)throw new IOException("Extension APK exceeds 32 MiB");
   File staged=new File(dir,apk.getName()+".part");try{try(FileOutputStream out=new FileOutputStream(staged)){out.write(bytes);out.getFD().sync();}validate(staged,e);if(!staged.setReadOnly())throw new IOException("Cannot protect extension APK");if(!staged.renameTo(apk))throw new IOException("Cannot save extension APK");}finally{staged.delete();}
  }
  PackageInfo pkg=validate(apk,e);if(!apk.setReadOnly())throw new IOException("Extension APK must be read-only");
  String names=pkg.applicationInfo.metaData.getString("tachiyomi.extension.class");if(names==null||names.trim().isEmpty())throw new IOException("Extension entry class missing");
  ClassLoader loader=new DexClassLoader(apk.getAbsolutePath(),context.getCodeCacheDir().getAbsolutePath(),null,context.getClassLoader());
  try{for(String raw:names.split(";")){
   String name=raw.trim();if(name.startsWith("."))name=e.packageName+name;Object instance=loader.loadClass(name).getDeclaredConstructor().newInstance();
   List<? extends Source> sources;if(instance instanceof SourceFactory)sources=((SourceFactory)instance).createSources();else if(instance instanceof Source)sources=Collections.singletonList((Source)instance);else continue;
   for(Source source:sources)if(source.getId()==e.externalSourceId)return new MihonSourceBridge(source,e);
  }}catch(LinkageError unavailable){throw new IOException("This extension needs runtime features not supported by this Yomi build",unavailable);}
  throw new IOException("The selected source is not provided by this extension APK");
 }
 private PackageInfo validate(File apk,PluginEntry e)throws Exception {
  if(!"1.6".equals(e.extensionLib))throw new IOException("Only extension API 1.6 is supported");
  ExtensionSignature.verify(apk,e.signingKey);
  PackageInfo pkg=context.getPackageManager().getPackageArchiveInfo(apk.getAbsolutePath(),PackageManager.GET_META_DATA|PackageManager.GET_CONFIGURATIONS);
  if(pkg==null||!e.packageName.equals(pkg.packageName)||pkg.versionCode!=e.versionCode)throw new IOException("APK identity/version differs from the repository");
  if(Build.VERSION.SDK_INT>=24 && pkg.applicationInfo!=null && pkg.applicationInfo.minSdkVersion>Build.VERSION.SDK_INT)throw new IOException("This extension requires a newer Android version");
  if(pkg.applicationInfo==null||pkg.applicationInfo.metaData==null)throw new IOException("Extension metadata missing");
  Object lib=pkg.applicationInfo.metaData.get("tachiyomix.extensionLib");if(lib==null||!"1.6".equals(lib.toString()))throw new IOException("Extension metadata API is not 1.6");
  return pkg;
 }
}
