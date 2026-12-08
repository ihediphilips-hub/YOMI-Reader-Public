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
    private static final class Binding {
        final CancellationToken token; final View.OnAttachStateChangeListener hook;
        Binding(CancellationToken token, View.OnAttachStateChangeListener hook) { this.token=token; this.hook=hook; }
    }
    private final Map<ImageView,Binding> viewTokens=new WeakHashMap<>();
    private final LruCache<String,Bitmap> cache;
    private final ThreadPoolExecutor pool=new ThreadPoolExecutor(3,3,0L,TimeUnit.MILLISECONDS,new ArrayBlockingQueue<>(128));
    private final ThreadPoolExecutor logoPool=new ThreadPoolExecutor(2,2,0L,TimeUnit.MILLISECONDS,new ArrayBlockingQueue<>(24),r->{Thread t=new Thread(r,"yomi-visible-logos");t.setPriority(Thread.MIN_PRIORITY);return t;});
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
    /** A cancelled row releases its queued task immediately; never decode on the UI thread. */
    private boolean enqueue(ThreadPoolExecutor executor, CancellationToken token, Runnable work) {
        final Runnable[] cancel=new Runnable[1];
        final FutureTask<Void> task=new FutureTask<Void>(work,null){
            @Override protected void done(){token.removeHook(cancel[0]);}
        };
        cancel[0]=()->{task.cancel(false);executor.remove(task);};
        token.onCancel(cancel[0]);
        if(token.isCancelled()){task.cancel(false);return false;}
        try {
            executor.execute(task);
            if(token.isCancelled()){task.cancel(false);executor.remove(task);}
            return true;
        } catch(RejectedExecutionException full){task.cancel(false);return false;}
    }
    public void setWebsiteSession(com.kage.reader.sources.WebsiteSession session){http.setWebsiteSession(session);logoHttp.setWebsiteSession(session);}
    private CancellationToken bind(ImageView view,String tag){
        Binding old=viewTokens.remove(view);
        if(old!=null){old.token.cancel();view.removeOnAttachStateChangeListener(old.hook);}
        final CancellationToken t=new CancellationToken();
        boolean same=Objects.equals(tag,view.getTag());view.setTag(tag);if(!same)view.setImageDrawable(null);
        View.OnAttachStateChangeListener hook=new View.OnAttachStateChangeListener(){
            public void onViewAttachedToWindow(View v){}
            public void onViewDetachedFromWindow(View v){
                t.cancel();v.removeOnAttachStateChangeListener(this);
                Binding binding=viewTokens.get((ImageView)v);
                if(binding!=null && binding.token==t)viewTokens.remove((ImageView)v);
            }
        };
        viewTokens.put(view,new Binding(t,hook));view.addOnAttachStateChangeListener(hook);return t;
    }
    public void load(ImageView view,String url,int width,Map<String,String> headers,Listener listener){
        load(view,url,width,headers,listener,false);
    }
    public void load(ImageView view,String url,int width,Map<String,String> headers,Listener listener,boolean allowInteractiveVerification){
        CancellationToken t=bind(view,ImageSafety.tag(url));
        if(allowInteractiveVerification)t.allowInteractiveVerification();
        if(!ImageSafety.hasUrl(url)){view.setImageDrawable(null);if(listener!=null)listener.onError(SourceException.format("No image URL provided"));return;}
        final Map<String,String> requestHeaders=ImageSafety.headers(headers);
        String k=identity(url,requestHeaders)+"@"+width;Bitmap hit=cache.get(k);
        if(hit!=null){view.setImageBitmap(hit);if(listener!=null)listener.onLoaded(hit);return;}
        boolean queued=enqueue(pool,t,()->{
            Bitmap bmp=null;Exception err=null;
            try{t.throwIfCancelled();bmp=fetchWithRetry(url,width,requestHeaders,t,2);cache.put(k,bmp);}catch(Exception e){err=e;}catch(OutOfMemoryError memory){cache.evictAll();err=new IOException("Not enough memory to load this image. Retry or lower image quality.");}
            Bitmap result=bmp;Exception error=err;
            main.post(()->{
                if(t.isCancelled() || !url.equals(view.getTag()))return;
                if(result!=null){view.setImageBitmap(result);if(listener!=null)listener.onLoaded(result);}
                else if(listener!=null)listener.onError(error);
            });
        });
        if(!queued && !t.isCancelled() && listener!=null)listener.onError(new IOException("Image queue is busy. Retry when scrolling stops."));
    }
    /** One cancellable, ordered lane per chapter, separate from library/cover requests. */
    public ReaderPages readerPages(List<String> urls,int width,Map<String,String> headers) {
        return new ReaderPages(urls,width,headers);
    }
    public final class ReaderPages implements AutoCloseable {
        private final List<String> urls;
        private final int width;
        private final Map<String,String> headers;
        private final CancellationToken chapterToken=new CancellationToken().allowInteractiveVerification();
        private final ExecutorService lane=Executors.newSingleThreadExecutor();
        private final TreeSet<Integer> queue=new TreeSet<>();
        private final Map<Integer,List<Delivery>> waiting=new HashMap<>();
        private final Map<Integer,Exception> failures=new HashMap<>();
        private final Map<Integer,int[]> dimensions=new HashMap<>();
        public synchronized int height(int index,int viewportWidth){int[] size=dimensions.get(index);return size==null?0:ReaderGeometry.scaledHeight(viewportWidth,size[0],size[1]);}
        private int running=-1;
        private volatile boolean closed;
        private final class Delivery {
            final ImageView view; final CancellationToken token; final Listener listener;
            Delivery(ImageView v,CancellationToken t,Listener l){view=v;token=t;listener=l;}
        }
        ReaderPages(List<String> urls,int width,Map<String,String> headers) {
            this.urls=new ArrayList<>(urls==null?Collections.<String>emptyList():urls);this.width=width;
            this.headers=ImageSafety.headers(headers);
            // Start with a small window; visible requests always outrank speculative prefetch.
            for(int i=0;i<Math.min(8,this.urls.size());i++)queue.add(i);
            lane.execute(this::drain);
        }
        /** Extend the current reading lane without closing it or invalidating existing rows. */
        public synchronized void append(List<String> next){if(closed || next==null || next.isEmpty())return;int start=urls.size();urls.addAll(next);for(int i=start;i<Math.min(start+8,urls.size());i++)queue.add(i);notifyAll();}
        public synchronized Bitmap cached(int index){if(index<0||index>=urls.size()||!ImageSafety.hasUrl(urls.get(index)))return null;return cache.get(identity(urls.get(index),headers)+"@"+width);}
        /** Recycled rows only unsubscribe their UI; they never cancel the shared page fetch. */
        public synchronized void load(ImageView view,int index,Listener listener,boolean retry) {
            if(closed)return;
            if(index<0 || index>=urls.size()){
                bind(view, "");view.setImageDrawable(null);
                if(listener!=null)listener.onError(SourceException.format("Page is no longer available"));return;
            }
            String url=urls.get(index);CancellationToken t=bind(view,ImageSafety.tag(url));
            Delivery delivery=new Delivery(view,t,listener);
            if(!ImageSafety.hasUrl(url)){deliver(delivery,url,null,SourceException.format("This page has no image URL"));return;}
            synchronized(this) {
                if(closed)return;
                Bitmap hit=cache.get(identity(url,headers)+"@"+width);
                if(hit!=null){deliver(delivery,url,hit,null);return;}
                Exception failure=failures.get(index);
                if(failure!=null && !retry){deliver(delivery,url,null,failure);return;}
                if(retry)failures.remove(index);
                for(List<Delivery> pending:waiting.values())pending.removeIf(old->old.token.isCancelled());
                waiting.values().removeIf(List::isEmpty);
                waiting.computeIfAbsent(index,k->new ArrayList<>()).add(delivery);
                if(running!=index)queue.add(index);for(int i=index+1;i<Math.min(index+9,urls.size());i++)if(!failures.containsKey(i)&&ImageSafety.hasUrl(urls.get(i))&&cache.get(identity(urls.get(i),headers)+"@"+width)==null)queue.add(i);
                notifyAll();
            }
        }
        private void deliver(Delivery d,String url,Bitmap bitmap,Exception error) {
            main.post(()->{
                if(closed || d.token.isCancelled() || !Objects.equals(ImageSafety.tag(url),d.view.getTag()))return;
                if(bitmap!=null){d.view.setImageBitmap(bitmap);if(d.listener!=null)d.listener.onLoaded(bitmap);}
                else if(d.listener!=null)d.listener.onError(error);
            });
        }
        private void drain() {
            while(true) {
                int index; String url;
                synchronized(this) {
                    while(queue.isEmpty() && !closed)try{wait();}catch(InterruptedException e){return;}
                    if(closed)return;
                    index=queue.first();for(Integer visible:new TreeSet<>(waiting.keySet()))if(queue.contains(visible)){index=visible;break;}queue.remove(index);running=index;url=urls.get(index);
                }
                Bitmap bitmap=null;Exception error=null;
                try {
                    chapterToken.throwIfCancelled();
                    if(!ImageSafety.hasUrl(url))throw SourceException.format("This page has no image URL");
                    String key=identity(url,headers)+"@"+width;bitmap=cache.get(key);
                    if(bitmap==null){bitmap=fetchWithRetry(url,width,headers,chapterToken,3);cache.put(key,bitmap);}
                } catch(Exception e){error=e;}
                catch(OutOfMemoryError memory){cache.evictAll();error=new IOException("Not enough memory to load this page. Retry or lower image quality.");}
                synchronized(this) {
                    running=-1;if(closed)return;
                    if(error!=null)failures.put(index,error);else{failures.remove(index);dimensions.put(index,new int[]{bitmap.getWidth(),bitmap.getHeight()});}
                    List<Delivery> deliveries=waiting.remove(index);
                    if(deliveries!=null)for(Delivery d:deliveries)deliver(d,url,bitmap,error);
                }
            }
        }
        @Override public synchronized void close() {
            closed=true;chapterToken.cancel();queue.clear();waiting.clear();notifyAll();lane.shutdownNow();
        }
    }

    public void bindPluginLogo(ImageView view,android.widget.TextView letter,String id,String name,String iconUrl,String baseUrl,boolean fetch){
        bindPluginLogo(view,letter,id,name,iconUrl,baseUrl,fetch,48);
    }
    public void bindPluginLogo(ImageView view,android.widget.TextView letter,String id,String name,String iconUrl,String baseUrl,boolean fetch,int sizeDp){
        boolean remote=iconUrl!=null&&iconUrl.startsWith("https://");
        String tag=remote?"plugin-full:"+iconUrl:"logo:"+id;
        if(!Objects.equals(view.getTag(),tag)){
            Binding old=viewTokens.remove(view);if(old!=null){old.token.cancel();view.removeOnAttachStateChangeListener(old.hook);}
            view.setTag(tag);view.setImageDrawable(null);letter.setVisibility(View.VISIBLE);
        }
        view.setPadding(0,0,0,0);view.setScaleType(ImageView.ScaleType.CENTER_CROP);
        int width=(int)(sizeDp*view.getResources().getDisplayMetrics().density+0.5f);
        String key=tag+"@"+width;
        Bitmap hit=remote?cache.get(key):cachedLogo(id,baseUrl);
        if(hit!=null){view.setImageBitmap(hit);letter.setVisibility(View.GONE);return;}
        Binding pending=viewTokens.get(view);if(!fetch||(pending!=null&&!pending.token.isCancelled()))return;
        if(!remote){loadLogo(view,id,baseUrl,()->letter.setVisibility(View.GONE));return;}
        CancellationToken token=bind(view,tag);
        boolean queued=enqueue(logoPool,token,()->{
            try{
                Bitmap bitmap=PluginLogoCrop.crop(fetchWithRetry(iconUrl,width,Collections.emptyMap(),token,1));cache.put(key,bitmap);
                main.post(()->{if(!token.isCancelled()&&tag.equals(view.getTag())){view.setImageBitmap(bitmap);letter.setVisibility(View.GONE);}});
            }catch(Exception|OutOfMemoryError error){main.post(()->{if(!token.isCancelled()&&tag.equals(view.getTag())){token.cancel();loadLogo(view,id,baseUrl,()->letter.setVisibility(View.GONE));}});}
        });if(!queued)token.cancel();
    }
    public void loadAssetLogo(ImageView view,android.content.Context context,String asset,Runnable ready){
        String key="asset-logo:"+asset;CancellationToken token=bind(view,key);Bitmap hit=cache.get(key);
        if(hit!=null){view.setImageBitmap(hit);ready.run();return;}
        enqueue(logoPool,token,()->{try(java.io.InputStream in=context.getAssets().open("logos/"+asset)){
            Bitmap bitmap=BitmapFactory.decodeStream(in);if(bitmap!=null)cache.put(key,bitmap);
            main.post(()->{if(!token.isCancelled()&&key.equals(view.getTag())&&bitmap!=null){view.setImageBitmap(bitmap);ready.run();}});
        }catch(Exception ignored){}catch(OutOfMemoryError ignored){}});
    }
    public void loadLogo(ImageView view,String sourceId,String baseUrl){loadLogo(view,sourceId,baseUrl,null);}

    public void loadLogo(ImageView view,String sourceId,String baseUrl,Runnable onReady){
        String tag="logo:"+sourceId;CancellationToken t=bind(view,tag);
        if(sourceId==null || !ImageSafety.hasUrl(baseUrl))return;
        // Logos are public branding: cookie changes must not invalidate their cache.
        String k=publicKey(sourceId+"\n"+baseUrl);Bitmap mem=cache.get("logo:"+k);
        if(mem!=null){view.setImageBitmap(mem);if(onReady!=null)onReady.run();return;}
        enqueue(logoPool,t,()->{
            Bitmap bitmap=fetchLogo(sourceId,baseUrl,t);
            main.post(()->{if(!t.isCancelled() && tag.equals(view.getTag()) && bitmap!=null){view.setImageBitmap(bitmap);if(onReady!=null)onReady.run();}});
        });
    }

    /** Memory-cached logo only. Disk reads and decoding never happen on the UI thread. */
    public Bitmap cachedLogo(String sourceId,String baseUrl){
        if(sourceId==null || baseUrl==null || baseUrl.isEmpty())return null;
        String k=publicKey(sourceId+"\n"+baseUrl);Bitmap mem=cache.get("logo:"+k);if(mem!=null)return mem;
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
        }catch(Exception ignored){}catch(OutOfMemoryError memory){cache.evictAll();result=null;}finally{if(deadline!=null)deadline.cancel(false);}
        return result;
    }

    private static String publicKey(String value){
        try{byte[] bytes=MessageDigest.getInstance("SHA-256").digest(value.getBytes("UTF-8"));StringBuilder s=new StringBuilder();for(byte b:bytes)s.append(String.format(Locale.ROOT,"%02x",b));return s.toString();}catch(Exception e){throw new IllegalStateException(e);}
    }
    public void prefetch(String url,int width,Map<String,String> headers){
        if(!ImageSafety.hasUrl(url))return;
        final Map<String,String> requestHeaders=ImageSafety.headers(headers);
        String k=identity(url,requestHeaders)+"@"+width;if(cache.get(k)!=null)return;
        enqueue(pool,new CancellationToken(),()->{try{cache.put(k,fetch(url,width,requestHeaders,new CancellationToken()));}catch(Exception ignored){}catch(OutOfMemoryError memory){cache.evictAll();}});
    }
    /** Original, source-aware bytes for ZIP downloads. Never invokes interactive verification. */
    public byte[] downloadPage(String sourceId,String url,Map<String,String> headers,CancellationToken token)throws Exception {
        token.throwIfCancelled();if(!ImageSafety.hasUrl(url))throw SourceException.format("This page has no image URL");SourceImages bridge=sourceImages;
        try {
            byte[] bytes=bridge!=null && bridge.supports(sourceId)?bridge.image(sourceId,url,token):http.getBytes(url,ImageSafety.headers(headers),token);
            if(bytes==null || bytes.length==0)throw new IOException("Page returned no image");
            if(bytes.length>32*1024*1024)throw new IOException("Page image is too large to download safely");
            return bytes;
        } catch(OutOfMemoryError memory){cache.evictAll();throw new IOException("Not enough memory to download this page. Retry with fewer simultaneous manga.");}
        catch(LinkageError unavailable){throw new IOException("This source requires unavailable runtime support.",unavailable);}
    }
    /** Only failures that a second attempt can plausibly fix; access challenges and bad bytes are not retried. */
    static boolean transientFailure(Exception e){
        if(e instanceof SourceException){
            SourceException.Kind k=((SourceException)e).kind;
            return k==SourceException.Kind.NETWORK||k==SourceException.Kind.TIMEOUT||k==SourceException.Kind.DNS
                    ||k==SourceException.Kind.TLS||k==SourceException.Kind.SITE_UNAVAILABLE;
        }
        if(e instanceof java.net.SocketTimeoutException||e instanceof java.net.SocketException||e instanceof java.io.InterruptedIOException)return true;
        if(e instanceof java.io.FileNotFoundException)return false;
        return e instanceof IOException;
    }
    private static void pause(long millis,CancellationToken t)throws Exception{
        long waited=0;
        while(waited<millis){t.throwIfCancelled();Thread.sleep(50);waited+=50;}
    }
    /** Same result as tapping Retry, applied automatically so one dropped request no longer blanks a page. */
    private Bitmap fetchWithRetry(String url,int width,Map<String,String> headers,CancellationToken t,int attempts)throws Exception{
        Exception last=null;
        for(int attempt=1;attempt<=attempts;attempt++){
            t.throwIfCancelled();
            try{return fetch(url,width,headers,t);}
            catch(SourceException e){if(e.kind==SourceException.Kind.CANCELLED||!transientFailure(e))throw e;last=e;}
            catch(Exception e){if(!transientFailure(e))throw e;last=e;}
            if(attempt<attempts)pause(350L*attempt,t);
        }
        throw last;
    }
    private Bitmap fetch(String url,int width,Map<String,String> headers,CancellationToken t)throws Exception{
        if(!ImageSafety.hasUrl(url))throw SourceException.format("No image URL provided");
        if(url.startsWith("file:")) {
            File local=new File(android.net.Uri.parse(url).getPath());
            String allowed=new File(KageApp.get().getCacheDir(),"offline").getCanonicalPath()+File.separator;
            String imports=new File(KageApp.get().getFilesDir(),"local-imports").getCanonicalPath()+File.separator;
            if(!local.getCanonicalPath().startsWith(allowed) && !local.getCanonicalPath().startsWith(imports))throw new IOException("Invalid offline page path");
            return decode(read(local),width);
        }
        String k=identity(url,headers);byte[] bytes;
        synchronized(gates[(k.hashCode()&0x7fffffff)%gates.length]){
            t.throwIfCancelled();imageDir.mkdirs();File f=new File(imageDir,k+".img");
            if(f.length()>0 && System.currentTimeMillis()-f.lastModified()<7L*24*60*60*1000){
                try{bytes=read(f);return decode(bytes,width);}catch(Exception e){f.delete();}
            }
            String sid=headers==null?null:headers.get("X-Yomi-Source");
            SourceImages bridge=sourceImages;
            bytes=sid!=null && bridge!=null && bridge.supports(sid)?bridge.image(sid,url,t):http.getBytes(url,headers,t);t.throwIfCancelled();Bitmap decoded=decode(bytes,width);
            write(f,bytes);trim(imageDir,MAX_DISK);return decoded;
        }
    }
    private Bitmap decode(byte[] bytes,int width)throws Exception{
        if(bytes==null || bytes.length==0)throw SourceException.format("Empty image response");
        if(bytes.length>ImageSafety.MAX_BYTES)throw SourceException.format("Image response is too large");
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
        long budget=Math.max(262144L,Math.min(MAX_PIXELS,Runtime.getRuntime().maxMemory()/64));
        int sample=ImageSafety.sampleSize(bounds.outWidth,bounds.outHeight,width,budget);
        BitmapFactory.Options opts=new BitmapFactory.Options();opts.inPreferredConfig=Bitmap.Config.RGB_565;
        for(int attempt=0;attempt<3;attempt++){
            opts.inSampleSize=sample;
            try {
                Bitmap bmp=BitmapFactory.decodeByteArray(bytes,0,bytes.length,opts);
                if(bmp==null)throw SourceException.format("Android image decode failed");return bmp;
            } catch(OutOfMemoryError memory) {
                cache.evictAll();
                if(sample<(1<<30))sample*=2;
            }
        }
        throw new IOException("Not enough memory to decode this image");
    }

    private static int le(byte[] b,int o){return (b[o]&255)|((b[o+1]&255)<<8)|((b[o+2]&255)<<16)|((b[o+3]&255)<<24);}
    private String identity(String url,Map<String,String> headers){
        if(url!=null && url.startsWith("file:"))return publicKey(url);
        try{MessageDigest d=MessageDigest.getInstance("SHA-256");byte[] b=d.digest((url+"\n"+(headers==null?"":new TreeMap<>(headers))+"\n"+http.sessionPartition(url)).getBytes("UTF-8"));StringBuilder s=new StringBuilder();for(byte n:b)s.append(String.format(java.util.Locale.ROOT,"%02x",n));return s.toString();}catch(Exception e){throw new IllegalStateException(e);}
    }
    private static byte[] read(File f)throws IOException{
        if(f.length()>ImageSafety.MAX_BYTES)throw new IOException("Image file is too large");
        try(InputStream in=new FileInputStream(f)){return ImageSafety.readLimited(in,ImageSafety.MAX_BYTES);}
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
