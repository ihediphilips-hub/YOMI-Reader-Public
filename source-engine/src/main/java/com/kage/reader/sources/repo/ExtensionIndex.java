package com.kage.reader.sources.repo;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.GZIPInputStream;
import com.google.gson.*;
public final class ExtensionIndex {
 public static final int LIMIT=8*1024*1024;
 private static final class Field {int n;long number;byte[] bytes;Field(int n,long v,byte[] b){this.n=n;number=v;bytes=b;}}
 private static List<Field> fields(byte[] b)throws IOException {
  List<Field> out=new ArrayList<>();int[] p={0};while(p[0]<b.length){long t=var(b,p);int n=(int)(t>>>3),w=(int)(t&7);if(n==0)throw new IOException("Invalid protobuf field");
   if(w==0)out.add(new Field(n,var(b,p),null));
   else if(w==2){long len=var(b,p);if(len<0||len>b.length-p[0])throw new IOException("Truncated repository");out.add(new Field(n,0,Arrays.copyOfRange(b,p[0],p[0]+(int)len)));p[0]+=(int)len;}
   else if(w==1||w==5){int len=w==1?8:4;if(len>b.length-p[0])throw new IOException("Truncated repository");p[0]+=len;}
   else throw new IOException("Unsupported protobuf wire type");
   if(out.size()>30000)throw new IOException("Too many repository fields");
  }return out;
 }
 private static long var(byte[] b,int[] p)throws IOException {long v=0;for(int s=0;s<64;s+=7){if(p[0]>=b.length)throw new IOException("Truncated repository");int x=b[p[0]++]&255;if(s==63&&(x&254)!=0)throw new IOException("Invalid integer");v|=(long)(x&127)<<s;if(x<128)return v;}throw new IOException("Invalid integer");}
 private static String text(List<Field> f,int n){for(Field v:f)if(v.n==n&&v.bytes!=null)return new String(v.bytes,StandardCharsets.UTF_8);return "";}
 private static long num(List<Field> f,int n){for(Field v:f)if(v.n==n&&v.bytes==null)return v.number;return 0;}
 private static byte[] message(List<Field> f,int n){for(Field v:f)if(v.n==n&&v.bytes!=null)return v.bytes;return new byte[0];}
 public static String decode(byte[] input,String url)throws IOException {
  if(input==null||input.length>LIMIT)throw new IOException("Repository too large");byte[] b=input;
  if(b.length>2&&(b[0]&255)==31&&(b[1]&255)==139)try(InputStream in=new GZIPInputStream(new ByteArrayInputStream(b));ByteArrayOutputStream out=new ByteArrayOutputStream()){
   byte[] buf=new byte[8192];int n;while((n=in.read(buf))!=-1){if(n>LIMIT-out.size())throw new IOException("Repository expands beyond safe limit");out.write(buf,0,n);}b=out.toByteArray();
  }
  List<Field> root=fields(b);String name=text(root,1),key=text(root,3);if(name.isEmpty()||!key.matches("[a-fA-F0-9]{64}"))throw new IOException("Repository signing key or name missing");
  List<Field> exts;boolean modern=false;byte[] list=message(root,101);
  if(list.length>0){exts=fields(list);modern=true;}else{exts=new ArrayList<>();for(Field f:root)if(f.n==5&&f.bytes!=null){try{List<Field> test=fields(f.bytes);if(!text(test,2).isEmpty())exts.add(new Field(1,0,f.bytes));}catch(IOException ignored){}}}
  if(exts.isEmpty())throw new IOException("Repository has no embedded extension list. External-list indexes are not supported yet.");
  JsonObject output=new JsonObject();output.addProperty("format",RepositoryIndex.FORMAT);output.addProperty("formatVersion",1);output.addProperty("name",name);JsonArray entries=new JsonArray();
  for(Field f:exts){if(f.n!=1||f.bytes==null)continue;List<Field> ext=fields(f.bytes);String pkg=text(ext,2);if(!pkg.matches("[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z][a-zA-Z0-9_]*)+"))continue;String lib=text(ext,4);List<Field> resources=fields(message(ext,3));String apk=text(resources,1);
   for(Field sf:ext){if(sf.n!=(modern?8:7)||sf.bytes==null)continue;List<Field> source=fields(sf.bytes);long sid=num(source,1);if(sid<=0)continue;String site=text(source,4);if(!site.startsWith("https://"))continue;
    JsonObject e=new JsonObject();e.addProperty("id","ext_"+sid);e.addProperty("name",text(source,2));e.addProperty("site",site);e.addProperty("lang",text(source,3));e.addProperty("version",text(ext,6));e.addProperty("engine","mihon");e.addProperty("packageName",pkg);e.addProperty("apkUrl",apk);e.addProperty("extensionLib",lib);e.addProperty("versionCode",num(ext,5));e.addProperty("externalSourceId",sid);e.addProperty("signingKey",key.toLowerCase(Locale.ROOT));e.addProperty("iconUrl",text(resources,2));e.addProperty("contentType","MANGA");e.addProperty("repoUrl",url);entries.add(e);
   }
  }
  if(entries.isEmpty())throw new IOException("No usable extension sources");output.add("sources",entries);return output.toString();
 }
}
