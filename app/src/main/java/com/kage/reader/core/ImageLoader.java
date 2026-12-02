package com.kage.reader.core;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.widget.ImageView;
import android.view.View;

import com.kage.reader.KageApp;
import com.kage.reader.sources.CancellationToken;
import com.kage.reader.sources.HttpClient;
import com.kage.reader.sources.SourceException;
import com.kage.reader.sources.LogoResolver;

import java.io.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.*;

/** Background decoding, bounded bitmap/disk caches, duplicate suppression and recycled-view cancellation. */
public final class ImageLoader {
    public interface SourceImages {
        boolean supports(String sourceId);
        byte[] image(String sourceId,String url,CancellationToken token)throws Exception;
        java.util.List<String> logos(String sourceId,int size,CancellationToken token)throws Exception;
        byte[] logo(String sourceId,String url,CancellationToken token)throws Exception;
    }
    private volatile SourceImages sourceImages;
    public void setSourceImages(SourceImages value){sourceImages=value;}
    public interface Listener { void onLoaded(Bitmap bitmap); void onError(Exception error); }
    private static final long MAX_PIXELS=6_000_000L, MAX_DISK=128L*1024*1024;
    private final HttpClient http;
    private final HttpClient logoHttp=new HttpClient(3000,4000,1,0);
    private final File logoDir,imageDir;
    private final Map<String,Long> logoFailures=new ConcurrentHashMap<>();
    private final Object[] gates=new Object[32];
    private final Map<ImageView,CancellationToken> viewTokens=new WeakHashMap<>();
    private final LruCache<String,Bitmap> cache;
    private final ExecutorService pool=Executors.newFixedThreadPool(3);
    private final ExecutorService logoPool=Executors.newFixedThreadPool(4);
    /** Low-priority single thread: warms missing logos without competing with visible rows. */
    private final ExecutorService warmPool=Executors.newSingleThreadExecutor(r->{Thread t=new Thread(r,"yomi-logos");t.setPriority(Thread.MIN_PRIORITY);t.setDaemon(true);return t;});
    private final ConcurrentHashMap<String,Object> logoLocks=new ConcurrentHashMap<>();
    private final java.util.concurrent.ScheduledExecutorService deadlines=Executors.newSingleThreadScheduledExecutor();
    private final Handler main=new Handler(Looper.getMainLooper());
    public ImageLoader(HttpClient http,File dir){
        this.http=http;logoHttp.setInteractiveVerification(false);logoDir=new File(dir,"logos");imageDir=new File(dir,"images");
        for(int i=0;i<gates.length;i++)gates[i]=new Object();
        int kb=(int)Math.max(1024,Runtime.getRuntime().maxMemory()/1024/8);
        cache=new LruCache<String,Bitmap>(kb){protected int sizeOf(String k,Bitmap v){return Math.max(1,v.getByteCount()/1024);}};
    }
    public void setWebsiteSession(com.kage.reader.sources.WebsiteSession session){http.setWebsiteSession(session);logoHttp.setWebsiteSession(session);}
    private CancellationToken bind(ImageView view,String tag){
        CancellationToken old=viewTokens.remove(view);if(old!=null)old.cancel();
        final CancellationToken t=new CancellationToken();viewTokens.put(view,t);view.setTag(tag);view.setImageDrawable(null);
        View.OnAttachStateChangeListener hook=new View.OnAttachStateChangeListener(){
            public void onViewAttachedToWindow(View v){}
            public void onViewDetachedFromWindow(View v){t.cancel();v.removeOnAttachStateChangeListener(this);}
        };
        view.addOnAttachStateChangeListener(hook);return t;
    }
    public void load(ImageView view,String url,int width,Map<String,String> headers,Listener listener){
        load(view,url,width,headers,listener,false);
    }
    public void load(ImageView view,String url,int width,Map<String,String> headers,Listener listener,boolean allowInteractiveVerification){
        CancellationToken t=bind(view,url);
        if(allowInteractiveVerification)t.allowInteractiveVerification();
        if(url==null || url.isEmpty()){if(listener!=null)listener.onError(SourceException.format("No image URL provided"));return;}
        String k=identity(url,headers)+"@"+width;Bitmap hit=cache.get(k);
        if(hit!=null){view.setImageBitmap(hit);if(listener!=null)listener.onLoaded(hit);return;}
        pool.execute(()->{
            Bitmap bmp=null;Exception err=null;
            try{t.throwIfCancelled();bmp=fetch(url,width,headers,t);cache.put(k,bmp);}catch(Exception e){err=e;}
            Bitmap result=bmp;Exception error=err;
            main.post(()->{
                if(t.isCancelled() || !url.equals(view.getTag()))return;
                if(result!=null){view.setImageBitmap(result);if(listener!=null)listener.onLoaded(result);}
                else if(listener!=null)listener.onError(error);
            });
        });
    }
    public void loadLogo(ImageView view,String sourceId,String baseUrl){loadLogo(view,sourceId,baseUrl,null);}

    public void loadLogo(ImageView view,String sourceId,String baseUrl,Runnable onReady){
        String tag="logo:"+sourceId;CancellationToken t=bind(view,tag);
        // Logos are public branding: cookie changes must not invalidate their cache.
        String k=publicKey(sourceId+"\n"+baseUrl);Bitmap mem=cache.get("logo:"+k);
        if(mem!=null){view.setImageBitmap(mem);if(onReady!=null)onReady.run();return;}
        logoPool.execute(()->{
            Bitmap bitmap=fetchLogo(sourceId,baseUrl,t);
            main.post(()->{if(!t.isCancelled() && tag.equals(view.getTag()) && bitmap!=null){view.setImageBitmap(bitmap);if(onReady!=null)onReady.run();}});
        });
    }

    /** Already-cached logo for a source, decoded synchronously so rows paint it on the first frame. */
    public Bitmap cachedLogo(String sourceId,String baseUrl){
        if(sourceId==null || baseUrl==null || baseUrl.isEmpty())return null;
        String k=publicKey(sourceId+"\n"+baseUrl);Bitmap mem=cache.get("logo:"+k);if(mem!=null)return mem;
        try{File file=new File(logoDir,"v3-"+k+".png");
            if(file.length()>0){Bitmap b=BitmapFactory.decodeFile(file.getPath());if(b!=null){cache.put("logo:"+k,b);return b;}}
        }catch(Exception ignored){}
        return null;
    }

    /** Warm every registered source separately from manga requests; never queue thousands of tasks. */
    public void prefetchLogos(java.util.List<com.kage.reader.sources.SourceInfo> infos){
        if(infos==null || infos.isEmpty())return;
        final java.util.List<com.kage.reader.sources.SourceInfo> sources = new java.util.ArrayList<>(infos);
        warmPool.execute(()->{
            for(com.kage.reader.sources.SourceInfo i:sources){
                try{
                    if(i.baseUrl==null || i.baseUrl.isEmpty() || (i.logoAsset!=null && !i.logoAsset.isEmpty()))continue;
                    String k=publicKey(i.id+"\n"+i.baseUrl);
                    if(new File(logoDir,"v3-"+k+".png").length()>0 || cache.get("logo:"+k)!=null)continue;
                    File miss=new File(logoDir,"v3-"+k+".miss");
                    if(miss.exists() && System.currentTimeMillis()-miss.lastModified()<24L*60*60*1000)continue;
                    fetchLogo(i.id,i.baseUrl,new CancellationToken());
                    Thread.sleep(150);
                }catch(InterruptedException e){return;}catch(Exception ignored){}
            }
        });
    }

    /** Shared logo resolution: tries bundled source bridge, then the site's own icons, and caches to disk. */
    private Bitmap fetchLogo(String sourceId,String baseUrl,CancellationToken t){
        String k=publicKey(sourceId+"\n"+baseUrl);Bitmap result=null;
        java.util.concurrent.ScheduledFuture<?> deadline=null;
        try{
            synchronized(logoLocks.computeIfAbsent(k,x->new Object())){
                t.throwIfCancelled();
                result=cache.get("logo:"+k);
                File file=new File(logoDir,"v3-"+k+".png");
                File failed=new File(logoDir,"v3-"+k+".miss");
                if(result==null && file.length()>0)result=BitmapFactory.decodeFile(file.getPath());
                if(result==null && !(failed.exists() && System.currentTimeMillis()-failed.lastModified()<24L*60*60*1000)){
                    deadline=deadlines.schedule(t::cancel,10,TimeUnit.SECONDS);
                    SourceImages bridge=sourceImages;
                    java.util.List<String> candidates;
                    if(bridge!=null && bridge.supports(sourceId))candidates=bridge.logos(sourceId,64,t);
                    else {
                        String html="",finalUrl=baseUrl;
                        try{HttpClient.TextResponse r=logoHttp.getText(baseUrl,null,t);html=r.text;finalUrl=r.finalUrl;}
                        catch(SourceException e){if(e.kind==SourceException.Kind.CANCELLED)throw e;}
                        candidates=LogoResolver.candidates(html,finalUrl);
                    }
                    int attempts=0;
                    for(String candidate:candidates){
                        if(++attempts>3)break;t.throwIfCancelled();
                        try{
                            byte[] bytes=bridge!=null && bridge.supports(sourceId)?bridge.logo(sourceId,candidate,t):logoHttp.getBytes(candidate,null,t);
                            Bitmap raw=decode(bytes,64);
                            if(raw.getWidth()>=16 && raw.getHeight()>=16){result=raw;break;}
                        }catch(Exception e){if(t.isCancelled())break;}
                    }
                    logoDir.mkdirs();
                    if(result!=null){
                        ByteArrayOutputStream b=new ByteArrayOutputStream();result.compress(Bitmap.CompressFormat.PNG,100,b);write(file,b.toByteArray());failed.delete();trim(logoDir,16L*1024*1024);
                    }else if(!t.isCancelled()){write(failed,new byte[]{1});}
                }
            }
            if(result!=null)cache.put("logo:"+k,result);
        }catch(Exception ignored){}finally{if(deadline!=null)deadline.cancel(false);}
        return result;
    }

    private static String publicKey(String value){
        try{byte[] bytes=MessageDigest.getInstance("SHA-256").digest(value.getBytes("UTF-8"));StringBuilder s=new StringBuilder();for(byte b:bytes)s.append(String.format(Locale.ROOT,"%02x",b));return s.toString();}catch(Exception e){throw new IllegalStateException(e);}
    }
    public void prefetch(String url,int width,Map<String,String> headers){
        if(url==null || url.isEmpty())return;String k=identity(url,headers)+"@"+width;if(cache.get(k)!=null)return;
        pool.execute(()->{try{cache.put(k,fetch(url,width,headers,new CancellationToken()));}catch(Exception ignored){}});
    }
    /** Original, source-aware bytes for ZIP downloads. Never invokes interactive verification. */
    public byte[] downloadPage(String sourceId,String url,Map<String,String> headers,CancellationToken token)throws Exception {
        token.throwIfCancelled();SourceImages bridge=sourceImages;
        return bridge!=null && bridge.supports(sourceId)?bridge.image(sourceId,url,token):http.getBytes(url,headers,token);
    }
    private Bitmap fetch(String url,int width,Map<String,String> headers,CancellationToken t)throws Exception{
        if(url.startsWith("file:")) {
            File local=new File(android.net.Uri.parse(url).getPath());
            String allowed=new File(KageApp.get().getCacheDir(),"offline").getCanonicalPath()+File.separator;
            if(!local.getCanonicalPath().startsWith(allowed))throw new IOException("Invalid offline page path");
            return decode(read(local),width);
        }
        String k=identity(url,headers);byte[] bytes;
        synchronized(gates[(k.hashCode()&0x7fffffff)%gates.length]){
            t.throwIfCancelled();imageDir.mkdirs();File f=new File(imageDir,k+".img");
            if(f.length()>0 && System.currentTimeMillis()-f.lastModified()<7L*24*60*60*1000){
                bytes=read(f);try{return decode(bytes,width);}catch(Exception e){f.delete();}
            }
            String sid=headers==null?null:headers.get("X-Yomi-Source");
            SourceImages bridge=sourceImages;
            bytes=sid!=null && bridge!=null && bridge.supports(sid)?bridge.image(sid,url,t):http.getBytes(url,headers,t);t.throwIfCancelled();Bitmap decoded=decode(bytes,width);
            write(f,bytes);trim(imageDir,MAX_DISK);return decoded;
        }
    }
    private Bitmap decode(byte[] bytes,int width)throws Exception{
        // PNG-compressed ICO frames can be decoded; BMP-only ICO falls back to other brand assets.
        if(bytes.length>22 && bytes[0]==0 && bytes[1]==0 && bytes[2]==1 && bytes[3]==0){
            int count=(bytes[4]&255)|((bytes[5]&255)<<8),best=-1,bestSize=0;
            for(int i=0;i<count && 6+i*16+16<=bytes.length;i++){
                int o=6+i*16,offset=le(bytes,o+12),len=le(bytes,o+8);int size=bytes[o]==0?256:bytes[o]&255;
                if(offset>=0 && len>8 && offset+(long)len<=bytes.length && (bytes[offset]&255)==137 && size>bestSize){best=i;bestSize=size;}
            }
            if(best>=0){int o=6+best*16;bytes=Arrays.copyOfRange(bytes,le(bytes,o+12),le(bytes,o+12)+le(bytes,o+8));}
        }
        BitmapFactory.Options bounds=new BitmapFactory.Options();bounds.inJustDecodeBounds=true;
        BitmapFactory.decodeByteArray(bytes,0,bytes.length,bounds);
        if(bounds.outWidth<=0 || bounds.outHeight<=0)throw SourceException.format("Response is not an Android-decodable image (SVG/AVIF may need a newer Android version)");
        int sample=1;while(width>0 && bounds.outWidth/(sample*2)>=width)sample*=2;
        while((long)(bounds.outWidth/sample)*(bounds.outHeight/sample)>MAX_PIXELS)sample*=2;
        BitmapFactory.Options opts=new BitmapFactory.Options();opts.inSampleSize=sample;opts.inPreferredConfig=Bitmap.Config.RGB_565;
        Bitmap bmp=BitmapFactory.decodeByteArray(bytes,0,bytes.length,opts);
        if(bmp==null)throw SourceException.format("Android image decode failed");return bmp;
    }
    private static int le(byte[] b,int o){return (b[o]&255)|((b[o+1]&255)<<8)|((b[o+2]&255)<<16)|((b[o+3]&255)<<24);}
    private String identity(String url,Map<String,String> headers){
        if(url!=null && url.startsWith("file:"))return publicKey(url);
        try{MessageDigest d=MessageDigest.getInstance("SHA-256");byte[] b=d.digest((url+"\n"+(headers==null?"":new TreeMap<>(headers))+"\n"+http.sessionPartition(url)).getBytes("UTF-8"));StringBuilder s=new StringBuilder();for(byte n:b)s.append(String.format(java.util.Locale.ROOT,"%02x",n));return s.toString();}catch(Exception e){throw new IllegalStateException(e);}
    }
    private static byte[] read(File f)throws IOException{
        try(InputStream in=new FileInputStream(f);ByteArrayOutputStream out=new ByteArrayOutputStream()){
            byte[] buf=new byte[8192];int n;while((n=in.read(buf))!=-1)out.write(buf,0,n);return out.toByteArray();
        }
    }
    private static void write(File f,byte[] bytes)throws IOException{
        File part=new File(f.getPath()+".part");try(OutputStream out=new FileOutputStream(part)){out.write(bytes);}
        if(!part.renameTo(f)){part.delete();throw new IOException("Image cache write failed");}
    }
    private static void trim(File dir,long max){
        File[] files=dir.listFiles((d,n)->!n.endsWith(".part"));if(files==null)return;
        long total=0;for(File f:files)total+=f.length();if(total<=max)return;
        Arrays.sort(files,Comparator.comparingLong(File::lastModified));for(File f:files){long len=f.length();if(f.delete())total-=len;if(total<=max)break;}
    }
}
