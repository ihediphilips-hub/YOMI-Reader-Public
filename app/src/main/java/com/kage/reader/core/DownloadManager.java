package com.kage.reader.core;

import android.content.*;
import android.net.Uri;
import android.os.*;
import com.kage.reader.*;
import com.kage.reader.sources.*;
import org.json.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.zip.*;

/** Persistent chapter queue. All storage and source requests run off the main thread. */
public final class DownloadManager {
    public static final String QUEUED="Queued", RUNNING="Downloading", DONE="Downloaded", FAILED="Failed", PAUSED="Paused", CANCELLED="Cancelled";
    public interface Listener {void changed();}
    public static final class Job {
        public String id,source,manga,title,folder,cover,chapter,name,tree,output="",status=QUEUED,error="";
        public boolean historyHidden;public boolean oldestFirst;public double number;public int pages,total;public long order,bytes;public String sourceFolder="";
        public Job copy(){Job j=new Job();j.id=id;j.source=source;j.manga=manga;j.title=title;j.folder=folder;j.cover=cover;j.chapter=chapter;j.name=name;j.tree=tree;j.output=output;j.status=status;j.error=error;j.historyHidden=historyHidden;j.oldestFirst=oldestFirst;j.number=number;j.pages=pages;j.total=total;j.order=order;j.bytes=bytes;j.sourceFolder=sourceFolder;return j;}
        JSONObject json()throws JSONException {return new JSONObject().put("id",id).put("source",source).put("manga",manga).put("title",title).put("folder",folder).put("cover",cover).put("chapter",chapter).put("name",name).put("number",Double.isFinite(number)?number:JSONObject.NULL).put("tree",tree).put("output",output).put("status",status).put("error",error).put("pages",pages).put("total",total).put("order",order).put("bytes",bytes).put("sourceFolder",sourceFolder).put("oldestFirst",oldestFirst).put("historyHidden",historyHidden);}
        static Job read(JSONObject o){Job j=new Job();j.id=o.optString("id");j.source=o.optString("source");j.manga=o.optString("manga");j.title=o.optString("title");j.folder=o.optString("folder",j.title);j.cover=o.optString("cover");j.chapter=o.optString("chapter");j.name=o.optString("name");j.number=o.optDouble("number",Double.NaN);j.tree=o.optString("tree");j.output=o.optString("output");j.status=o.optString("status",PAUSED);j.error=o.optString("error");j.pages=o.optInt("pages");j.total=o.optInt("total");j.order=o.optLong("order",-1);j.bytes=o.optLong("bytes");j.sourceFolder=o.optString("sourceFolder");j.historyHidden=o.optBoolean("historyHidden",false);j.oldestFirst=o.optBoolean("oldestFirst",false);return j;}
    }
    private static volatile DownloadManager instance;
    public static DownloadManager get(){if(instance==null)synchronized(DownloadManager.class){if(instance==null)instance=new DownloadManager(KageApp.get());}return instance;}
    private final Context context;private final File index;private final java.util.function.Supplier<String> networkPolicy;
    private final LinkedHashMap<String,Job> jobs=new LinkedHashMap<>();
    private final CopyOnWriteArrayList<Listener> listeners=new CopyOnWriteArrayList<>();
    private final Handler main=new Handler(Looper.getMainLooper());
    private final ExecutorService storage=Executors.newSingleThreadExecutor();
    private final CountDownLatch ready=new CountDownLatch(1);
    private final Map<String,CancellationToken> active=new HashMap<>();
    private volatile boolean stopping;private volatile String networkWait="";
    private final Object commitLock=new Object();
    private static String lane(Job job){return job.source+"\n"+job.manga;}
    public static final class Batch {
        public String id,source,manga,title,cover,status,current="";public int completed,total,pages,pageTotal;public long bytes;public double percent;
        public final List<Job> chapters=new ArrayList<>();
    }
    public synchronized List<Batch> batches(){
        LinkedHashMap<String,Batch> map=new LinkedHashMap<>();
        for(Job job:jobs.values()){if(job.historyHidden)continue;String id=lane(job);Batch batch=map.get(id);if(batch==null){batch=new Batch();batch.id=id;batch.source=job.source;batch.manga=job.manga;batch.title=job.title;batch.cover=job.cover;map.put(id,batch);}batch.chapters.add(job.copy());}
        for(Batch b:map.values()){
            b.chapters.sort(Comparator.comparingLong(job->job.order));b.total=b.chapters.size();boolean running=false,queued=false,paused=false,failed=false,cancelled=false;
            for(Job job:b.chapters){b.bytes+=job.bytes;if(DONE.equals(job.status))b.completed++;
                if(RUNNING.equals(job.status)){running=true;b.current=job.name;b.pages=job.pages;b.pageTotal=job.total;}
                queued|=QUEUED.equals(job.status);paused|=PAUSED.equals(job.status);failed|=FAILED.equals(job.status);cancelled|=CANCELLED.equals(job.status);}
            b.status=running?RUNNING:queued?QUEUED:failed?FAILED:paused?PAUSED:cancelled?CANCELLED:DONE;
            b.percent=MangaBatchExecutor.percent(b.completed,b.total);
        }
        return new ArrayList<>(map.values());
    }
    public String networkWait(){return networkWait;}
    public String networkRestriction(){
        if(networkPolicy!=null)return networkPolicy.get();
        android.net.ConnectivityManager cm=(android.net.ConnectivityManager)context.getSystemService(Context.CONNECTIVITY_SERVICE);
        android.net.Network network=cm.getActiveNetwork();android.net.NetworkCapabilities caps=network==null?null:cm.getNetworkCapabilities(network);
        if(caps==null || !caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET) || !caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_VALIDATED))return "Offline — waiting for a connection";
        boolean wifi=caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI);
        if(KageApp.get().prefs().downloadWifiOnly() && !wifi)return "Waiting for Wi-Fi";
        if(!wifi && !KageApp.get().prefs().downloadMobile())return "Mobile data disabled — waiting for Wi-Fi";
        return "";
    }
    private volatile String restoreError="";
    private DownloadManager(Context c){this(c,new File(c.getFilesDir(),"chapter-downloads.json"),null);}
    /** Package-private injection permits isolated Android acceptance fixtures without touching user queue data. */
    DownloadManager(Context c,File file,java.util.function.Supplier<String> policy){context=c.getApplicationContext();index=file;networkPolicy=policy;storage.execute(()->{try{restore();}finally{ready.countDown();notifyChanged();}});}
    public boolean isStopping(){return stopping;}
    public String restoreError(){return restoreError;}
    public synchronized boolean hasActive(){for(Job job:jobs.values())if(QUEUED.equals(job.status)||RUNNING.equals(job.status))return true;return false;}
    public synchronized boolean hasQueued(){for(Job j:jobs.values())if(QUEUED.equals(j.status))return true;return false;}
    public boolean isReady(){return ready.getCount()==0;}
    private void await()throws InterruptedException{ready.await();}
    private void restore(){
        File backup=new File(index.getPath()+".bak");boolean restored=false;
        for(File src:new File[]{index,backup}){
            if(!src.exists())continue;
            try{JSONArray a=new JSONArray(readText(src));LinkedHashMap<String,Job> loaded=new LinkedHashMap<>();
                for(int i=0;i<a.length();i++){Job job=Job.read(a.getJSONObject(i));if(RUNNING.equals(job.status)||QUEUED.equals(job.status))job.status=PAUSED;if(job.order<0)job.order=i;if(!job.id.isEmpty())loaded.put(job.id,job);}
                synchronized(this){jobs.putAll(loaded);}restored=true;break;
            }catch(Exception e){android.util.Log.e("YomiDownloads","Cannot read download index",e);}
        }
        if(!restored&&(index.exists()||backup.exists())){restoreError="Download index could not be read. Existing archives have not been deleted. Restore the index backup before adding downloads.";return;}
        if(networkPolicy!=null)return;
        try{for(com.kage.reader.database.DownloadRecord record:KageApp.get().db().listDownloads()){
            if(record.manga==null||record.destination==null||record.destination.isEmpty())continue;
            String id=key(record.manga.sourceId,record.manga.sourceMangaId,record.chapterId);if(jobs.containsKey(id))continue;
            Job job=new Job();job.id=id;job.source=record.manga.sourceId;job.manga=record.manga.sourceMangaId;job.title=record.manga.title;job.folder=job.title;job.cover=record.manga.coverUrl;job.chapter=record.chapterId;job.name="Chapter "+record.chapterId;try{String filename=Uri.parse(record.destination).getLastPathSegment();if(filename!=null&&(filename.endsWith(".zip")||filename.endsWith(".cbz")))job.name=filename.substring(0,filename.length()-4);}catch(Exception ignored){}job.number=Double.NaN;job.order=jobs.size();
            job.output=record.destination.startsWith("/")?Uri.fromFile(new File(record.destination)).toString():record.destination;
            job.status=record.verified?DONE:PAUSED;jobs.put(id,job);
        }}catch(Exception e){android.util.Log.w("YomiDownloads","Legacy download table unavailable",e);}
    }
    private synchronized void persist()throws Exception {
        if(!restoreError.isEmpty())throw new IOException(restoreError);
        JSONArray a=new JSONArray();for(Job j:jobs.values())a.put(j.json());
        File part=new File(index.getPath()+".part"),backup=new File(index.getPath()+".bak");
        try(FileOutputStream out=new FileOutputStream(part)){out.write(a.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));out.getFD().sync();}
        if(index.exists() && !index.renameTo(backup))throw new IOException("Cannot back up download queue");
        if(!part.renameTo(index)){backup.renameTo(index);throw new IOException("Cannot save download queue");}backup.delete();
    }
    public void addListener(Listener l){listeners.addIfAbsent(l);}public void removeListener(Listener l){listeners.remove(l);}
    private final java.util.concurrent.atomic.AtomicBoolean notifyPending=new java.util.concurrent.atomic.AtomicBoolean();
    private void notifyChanged(){if(notifyPending.compareAndSet(false,true))main.postDelayed(()->{notifyPending.set(false);for(Listener l:listeners)l.changed();},100);}
    public synchronized List<Job> snapshot(){List<Job> list=new ArrayList<>();for(Job j:jobs.values())list.add(j.copy());return list;}
    public synchronized Job find(String source,String manga,String chapter){Job j=jobs.get(key(source,manga,chapter));return j==null?null:j.copy();}
    private static String key(String s,String m,String ch){return s+"\n"+m+"\n"+ch;}
    public void enqueue(MangaEntry manga,List<ChapterEntry> chapters,String tree,boolean start){enqueue(manga,chapters,chapters,tree,start);}
    public void enqueue(MangaEntry manga,List<ChapterEntry> canonical,List<ChapterEntry> chapters,String tree,boolean start){enqueue(manga,canonical,chapters,tree,start,false);}
    public void enqueue(MangaEntry manga,List<ChapterEntry> canonical,List<ChapterEntry> chapters,String tree,boolean start,boolean oldestFirst){
        final Map<String,Long> order=new HashMap<>();for(int i=0;i<canonical.size();i++)order.put(canonical.get(i).id,(long)i);
        final List<ChapterEntry> selected=new ArrayList<>(chapters);
        storage.execute(()->{try{await();int added=0;
            synchronized(this){for(Job existing:jobs.values())if(existing.source.equals(manga.sourceId)&&existing.manga.equals(manga.id)&&order.containsKey(existing.chapter)){existing.order=order.get(existing.chapter);existing.oldestFirst=oldestFirst;}for(ChapterEntry ch:selected){String id=key(manga.sourceId,manga.id,ch.id);Job old=jobs.get(id);
                if(old!=null && (DONE.equals(old.status)||RUNNING.equals(old.status)||QUEUED.equals(old.status)||!old.output.isEmpty()))continue;
                Job j=new Job();j.id=id;j.source=manga.sourceId;j.manga=manga.id;j.title=manga.title;j.cover=manga.coverUrl;
                j.oldestFirst=oldestFirst;j.order=order.getOrDefault(ch.id,(long)jobs.size());
                SourceInfo info=KageApp.get().registry().getInfo(j.source);
                j.sourceFolder=ChapterArchive.safeName(info==null?j.source:info.name);
                for(Job other:jobs.values())if(other.source.equals(j.source) && !other.sourceFolder.isEmpty()){j.sourceFolder=other.sourceFolder;break;}
                for(Job other:jobs.values())if(!other.source.equals(j.source) && j.sourceFolder.equals(other.sourceFolder)){j.sourceFolder=ChapterArchive.distinctName(j.sourceFolder,j.source);break;}
                j.folder=j.title;
                for(Job other:jobs.values()) {
                    if(other.manga.equals(j.manga)&&other.source.equals(j.source)){j.folder=other.folder;break;}
                    if(other.source.equals(j.source) && ChapterArchive.safeName(other.folder).equals(ChapterArchive.safeName(j.folder)))j.folder=ChapterArchive.distinctName(j.title,j.source+"\n"+j.manga);
                }
                j.chapter=ch.id;j.name=ch.name.isEmpty()?"Chapter "+(Double.isFinite(ch.number)?ch.number:ch.id):ch.name;
                // Distinct opaque chapter IDs sometimes share a title. Do not overwrite either ZIP.
                for(ChapterEntry other:selected)if(!other.id.equals(ch.id) && other.name.equals(ch.name)){j.name = ChapterArchive.distinctName(j.name,ch.id);break;}
                for(Job other:jobs.values())if(other.manga.equals(j.manga)&&other.source.equals(j.source)&&!other.chapter.equals(j.chapter)&&ChapterArchive.safeName(other.name).equals(ChapterArchive.safeName(j.name))){j.name = ChapterArchive.distinctName(j.name,ch.id);break;}
                j.status=start?QUEUED:PAUSED;
                j.number=ch.number;j.tree=tree==null?"":tree;jobs.put(id,j);added++;}persist();}
            final int count=added;notifyChanged();main.post(()->{com.kage.reader.ui.Ui.notice(context,count==0?"Already in downloads":count+ (start?" chapter(s) queued for downloading":" chapter(s) saved to queue"));if(start && (count>0 || hasQueued()))start();});
        }catch(Exception e){showError(e);}});
    }
    public void start(){stopping=false;Intent intent=new Intent(context,DownloadService.class);try{if(Build.VERSION.SDK_INT>=26)context.startForegroundService(intent);else context.startService(intent);}catch(RuntimeException e){showError(e);}}
    public synchronized void stop(){stopping=true;for(CancellationToken token:active.values())token.cancel();}
    private void changeBatch(String batch,String state,boolean start){
        synchronized(this){for(Job j:jobs.values())if((batch==null||lane(j).equals(batch)) && RUNNING.equals(j.status)){CancellationToken token=active.get(j.id);if(token!=null)token.cancel();}}
        storage.execute(()->{try{await();synchronized(this){for(Job j:jobs.values())if(batch==null||lane(j).equals(batch)){
            if(DONE.equals(j.status))continue;
            if(FAILED.equals(j.status)&&!CANCELLED.equals(state))continue;
            CancellationToken token=active.get(j.id);if(token!=null&&!QUEUED.equals(state))token.cancel();
            if(QUEUED.equals(state) && CANCELLED.equals(j.status))continue;
            j.historyHidden=false;j.status=state;
        }persist();}notifyChanged();main.post(()->com.kage.reader.ui.Ui.notice(context,state.equals(CANCELLED)?"Download cancelled":state.equals(PAUSED)?"Downloads paused":"Downloads resumed"));if(start)main.post(this::start);}catch(Exception e){showError(e);}});
    }
    public void pauseAll(){stop();changeBatch(null,PAUSED,false);}
    public void resumeAll(){changeBatch(null,QUEUED,true);}
    public void pauseBatch(String id){changeBatch(id,PAUSED,false);}
    public void resumeBatch(String id){changeBatch(id,QUEUED,true);}
    public void cancelBatch(String id){changeBatch(id,CANCELLED,false);}
    public void retry(String id){storage.execute(()->{try{await();synchronized(this){Job j=jobs.get(id);if(j==null || DONE.equals(j.status)||RUNNING.equals(j.status))return;if(!j.output.isEmpty())throw new IOException("Delete or restore the saved chapter archive before retrying this damaged download.");j.historyHidden=false;j.status=QUEUED;j.error="";persist();}notifyChanged();main.post(this::start);}catch(Exception e){showError(e);}});}
    public void connectivityChanged(){String restriction=networkRestriction();networkWait=restriction;if(!restriction.isEmpty()){synchronized(this){for(CancellationToken token:active.values())token.cancel();}if(!KageApp.get().prefs().downloadAutoResume())pauseAll();}notifyChanged();}
    public void remove(String id){
        synchronized(this){CancellationToken token=active.get(id);if(token!=null)token.cancel();Job job=jobs.get(id);if(job!=null&&!DONE.equals(job.status))job.status=CANCELLED;}
        storage.execute(()->{try{await();synchronized(commitLock){Job j;synchronized(this){j=jobs.get(id);}if(j!=null){DownloadStorage.delete(context,j.output);if("local-import".equals(j.source)&&j.cover!=null&&j.cover.startsWith("file:")){File cover=new File(Uri.parse(j.cover).getPath());String allowed=new File(context.getFilesDir(),"local-imports").getCanonicalPath()+File.separator;boolean shared=false;synchronized(this){for(Job other:jobs.values())if(!other.id.equals(j.id)&&j.cover.equals(other.cover)){shared=true;break;}}if(!shared&&cover.getCanonicalPath().startsWith(allowed))cover.delete();}synchronized(this){jobs.remove(id);persist();clearParts(id);KageApp.get().db().removeLegacyDownload(j.source,j.manga,j.chapter);}}}notifyChanged();main.post(()->com.kage.reader.ui.Ui.notice(context,"Download deleted"));}catch(Exception e){showError(e);}});
    }
    /** Clear terminal history only. Keep the complete offline index and every saved file. */
    public void clearHistory(){storage.execute(()->{try{await();synchronized(this){for(Job j:jobs.values())if(DONE.equals(j.status)||CANCELLED.equals(j.status))j.historyHidden=true;persist();}notifyChanged();}catch(Exception e){showError(e);}});}
    public void removeBatch(String batch){for(Job job:snapshot())if(lane(job).equals(batch))remove(job.id);}
    /** Hides completed cards without removing offline records or ZIP archives. */
    public void hideCompleted(){KageApp.get().getSharedPreferences("kage_prefs",Context.MODE_PRIVATE).edit().putBoolean("download_hide_completed",true).apply();notifyChanged();}
    public boolean hideCompletedEnabled(){return KageApp.get().getSharedPreferences("kage_prefs",Context.MODE_PRIVATE).getBoolean("download_hide_completed",false);}
    public void showCompleted(){KageApp.get().getSharedPreferences("kage_prefs",Context.MODE_PRIVATE).edit().putBoolean("download_hide_completed",false).apply();notifyChanged();}
    private void clearParts(String id){try{File folder=new File(context.getCacheDir(),"download-parts/"+digest(id));File[] files=folder.listFiles();if(files!=null)for(File file:files)file.delete();folder.delete();}catch(Exception ignored){}}
    private volatile String operationError="";
    public String operationError(){return operationError;}
    private void showError(Exception e){operationError=e.getMessage()==null?"Download failed":e.getMessage();android.util.Log.w("YomiDownloads",operationError,e);notifyChanged();}
    public interface Progress {void update(String title,int pages,int total);}
    /** Foreground coordinator delegates one sequential lane per source/manga to the bounded scheduler. */
    public void drain(Progress progress)throws InterruptedException {
        await();try(MangaBatchExecutor executor=new MangaBatchExecutor(KageApp.get().prefs().simultaneousManga())){
            while(!stopping){
                executor.setParallelism(KageApp.get().prefs().simultaneousManga());
                String restriction=networkRestriction();if(!restriction.equals(networkWait)){networkWait=restriction;notifyChanged();}
                if(!restriction.isEmpty()){
                    synchronized(this){for(CancellationToken token:active.values())token.cancel();}
                    if(!KageApp.get().prefs().downloadAutoResume()){changeBatch(null,PAUSED,false);break;}
                }else{
                    Set<String> lanes=new LinkedHashSet<>();synchronized(this){for(Job job:jobs.values())if(QUEUED.equals(job.status))lanes.add(lane(job));}
                    for(String id:lanes)executor.submit(id,()->drainLane(id,progress));
                }
                if(!hasQueued() && executor.isIdle())break;
                progress.update(networkWait.isEmpty()?"Downloads":networkWait,0,0);executor.awaitChange(300);
            }
        }
    }
    private void drainLane(String id,Progress progress){
        while(!stopping && !Thread.currentThread().isInterrupted() && networkRestriction().isEmpty()){
            Job task=null;CancellationToken token=new CancellationToken();
            synchronized(this){if(active.size()>=KageApp.get().prefs().simultaneousManga())return;for(Job running:jobs.values())if(lane(running).equals(id)&&active.containsKey(running.id))return;for(Job job:jobs.values())if(lane(job).equals(id)&&QUEUED.equals(job.status)&&!active.containsKey(job.id)&&(task==null||job.order<task.order))task=job;
                if(task==null)return;task.status=RUNNING;task.error="";active.put(task.id,token);}
            notifyChanged();Job job=task;
            try{ synchronized(this){persist();} download(job,token,progress); }
            catch(Exception e){synchronized(this){if(jobs.containsKey(job.id)&&RUNNING.equals(job.status)){
                if(token.isCancelled() || !networkRestriction().isEmpty())job.status=stopping?PAUSED:QUEUED;
                else{job.status=FAILED;job.error=errorMessage(e);}try{persist();}catch(Exception save){showError(save);}
            }}}
            finally{synchronized(this){active.remove(job.id);}notifyChanged();}
        }
    }
    private static String errorMessage(Exception e){if(e instanceof SourceException)return ((SourceException)e).userMessage()+(((SourceException)e).captcha?" Open the source and complete verification, then retry this chapter.":"");return e.getMessage()==null?"Download failed. Check connection, storage and folder access.":e.getMessage();}
    private static String digest(String id)throws Exception{byte[] bytes=java.security.MessageDigest.getInstance("SHA-256").digest(id.getBytes("UTF-8"));StringBuilder s=new StringBuilder();for(byte b:bytes)s.append(String.format(Locale.ROOT,"%02x",b));return s.toString();}
    private void download(Job task,CancellationToken token,Progress progress)throws Exception {
        String recovered=DownloadStorage.existing(context,task.tree,task.sourceFolder.isEmpty()?task.source:task.sourceFolder,task.folder,task.name);
        if(recovered!=null){File check=new File(context.getCacheDir(),"recovered-"+digest(task.id)+".zip");
            try{synchronized(this){task.output=recovered;persist();}DownloadStorage.copy(DownloadStorage.open(context,recovered),new FileOutputStream(check));int count=ChapterArchive.count(check);ChapterArchive.verify(check,task.total>0?task.total:count);
                synchronized(this){task.output=recovered;task.total=count;task.pages=count;task.bytes=check.length();task.status=DONE;persist();}return;
            }finally{check.delete();}
        }
        MangaSource source=KageApp.get().registry().getConnector(task.source);
        if(source==null)throw new IOException("Source unavailable. Completed downloads are still readable offline.");
        List<String> pages=source.getPages(task.manga,task.chapter,token);
        if(pages==null||pages.isEmpty())throw new IOException("This chapter has no downloadable pages.");
        File parts=new File(context.getCacheDir(),"download-parts/"+digest(task.id));if(!parts.isDirectory()&&!parts.mkdirs())throw new IOException("Cannot prepare download cache. Check free space.");
        String manifest=new JSONArray(pages).toString();File pageIndex=new File(parts,"pages.json");
        if(pageIndex.exists()&&!readText(pageIndex).equals(manifest)){File[] oldParts=parts.listFiles();if(oldParts!=null)for(File f:oldParts)f.delete();}
        try(FileOutputStream out=new FileOutputStream(pageIndex)){out.write(manifest.getBytes("UTF-8"));}
        synchronized(this){task.total=pages.size();task.pages=0;}
        File tmp=new File(parts,"chapter.zip.part");
        try(ZipOutputStream zip=new ZipOutputStream(new BufferedOutputStream(new FileOutputStream(tmp)))){
            for(int i=0;i<pages.size();i++){
                token.throwIfCancelled();if(!networkRestriction().isEmpty())throw new IOException("Connection changed; waiting for an allowed network.");
                File cached=new File(parts,String.format(Locale.ROOT,"%05d.page",i+1));byte[] bytes;
                if(cached.exists())bytes=readBytes(cached);else{
                    bytes=null;for(int attempt=0;attempt<3;attempt++){try{bytes=KageApp.get().images().downloadPage(task.source,pages.get(i),source.getImageHeaders(),token);break;}
                        catch(SourceException e){if(!e.isRetryable()||attempt==2)throw e;for(int wait=0;wait<10*(attempt+1);wait++){token.throwIfCancelled();Thread.sleep(100);}}}
                    validateImage(bytes,i);File part=new File(cached.getPath()+".part");try(FileOutputStream out=new FileOutputStream(part)){out.write(bytes);out.getFD().sync();}if(!part.renameTo(cached))throw new IOException("Cannot preserve chapter progress. Check free space.");
                }
                validateImage(bytes,i);ChapterArchive.addPage(zip,i,bytes);
                synchronized(this){task.pages=i+1;}notifyChanged();progress.update(task.title+" · "+task.name,i+1,pages.size());
            }
        }
        token.throwIfCancelled();ChapterArchive.verify(tmp,pages.size());
        synchronized(commitLock){
            token.throwIfCancelled();String folder=task.sourceFolder;if(folder.isEmpty())folder=ChapterArchive.safeName(task.source);
            String output=DownloadStorage.commit(context,task.tree,folder,task.folder,task.name,tmp);
            File check=new File(parts,"verified.zip");
            try{DownloadStorage.copy(DownloadStorage.open(context,output),new FileOutputStream(check));ChapterArchive.verify(check,pages.size());}
            catch(Exception e){synchronized(this){if(jobs.containsKey(task.id)){task.output=output;persist();}}throw new IOException("The saved archive could not be verified. It was preserved; restore folder access or delete it explicitly before retrying.",e);}finally{check.delete();}
            // A fully written and verified archive survives a simultaneous Pause/Cancel.
            synchronized(this){if(jobs.containsKey(task.id)){task.output=output;task.status=DONE;task.bytes=tmp.length();persist();}}
        }
        File[] oldParts=parts.listFiles();if(oldParts!=null)for(File f:oldParts)f.delete();parts.delete();
    }
    private static byte[] readBytes(File file)throws IOException{if(file.length()>32L*1024*1024)throw new IOException("Cached page or manifest is too large");try(InputStream in=new FileInputStream(file)){return ImageSafety.readLimited(in,32*1024*1024);}}
    private static String readText(File file)throws IOException{return new String(readBytes(file),java.nio.charset.StandardCharsets.UTF_8);}
    private static void validateImage(byte[] bytes,int i)throws IOException{
        if(bytes==null)throw new IOException("Page "+(i+1)+" returned no image.");ChapterArchive.extension(bytes);
        android.graphics.BitmapFactory.Options bounds=new android.graphics.BitmapFactory.Options();bounds.inJustDecodeBounds=true;android.graphics.BitmapFactory.decodeByteArray(bytes,0,bytes.length,bounds);
        if(bounds.outWidth<=0||bounds.outHeight<=0)throw new IOException("Page "+(i+1)+" is invalid or unsupported on this Android version.");
    }
    /** Import a single ZIP/CBZ chapter, with bounded extraction and no trusted archive paths. */
    public Job importArchive(Uri uri) throws Exception {return importArchiveInternal(uri,true);}
    private Job importArchiveInternal(Uri uri,boolean publish) throws Exception {
        await();
        String display = "Imported manga";
        try (android.database.Cursor cursor = "file".equals(uri.getScheme())?null:context.getContentResolver().query(uri, new String[]{android.provider.OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) display = cursor.getString(0);
        }
        if (display == null || display.trim().isEmpty()) display = "Imported manga";
        display = display.replaceFirst("(?i)\\.(cbz|zip)$", "");
        File work = new File(context.getCacheDir(), "import-" + java.util.UUID.randomUUID());
        if (!work.mkdirs()) throw new IOException("Cannot prepare import");
        File output = null, coverFile = null; boolean committed = false;
        try {
            java.util.TreeMap<String, File> images = new java.util.TreeMap<>((a,b) -> {
                // Natural numeric ordering: page 2 before page 10.
                String x = a.replaceAll("[0-9]+", "#"), y = b.replaceAll("[0-9]+", "#");
                if (x.equalsIgnoreCase(y)) {
                    java.util.regex.Matcher ma = java.util.regex.Pattern.compile("[0-9]+").matcher(a);
                    java.util.regex.Matcher mb = java.util.regex.Pattern.compile("[0-9]+").matcher(b);
                    while (ma.find() && mb.find()) { int c = new java.math.BigInteger(ma.group()).compareTo(new java.math.BigInteger(mb.group())); if (c != 0) return c; }
                }
                int c = a.compareToIgnoreCase(b); return c != 0 ? c : a.compareTo(b);
            });
            long total = 0; int entries = 0;
            try (InputStream input = DownloadStorage.open(context,uri.toString());
                 ZipInputStream zip = new ZipInputStream(new BufferedInputStream(input))) {
                ZipEntry entry; byte[] buffer = new byte[32768];
                while ((entry = zip.getNextEntry()) != null) {
                    if (++entries > 10000) throw new IOException("Too many archive entries");
                    String name = entry.getName();
                    if (name.startsWith("/") || name.contains("..") || name.contains("\\")) throw new IOException("Unsafe archive entry");
                    boolean image = !entry.isDirectory() && name.toLowerCase(Locale.ROOT).matches(".*\\.(jpg|jpeg|png|webp|gif|avif)");
                    File page = image ? new File(work, Integer.toString(entries)) : null;
                    long size = 0;
                    try (OutputStream out = image ? new FileOutputStream(page) : new ByteArrayOutputStream(0)) {
                        int n; while ((n = zip.read(buffer)) != -1) {
                            size += n; total += n;
                            if (size > 32L*1024*1024 || total > 512L*1024*1024) throw new IOException("Archive exceeds safe import limits");
                            if (image) out.write(buffer, 0, n);
                        }
                    }
                    if (image) {
                        if (images.put(name, page) != null) throw new IOException("Duplicate archive page");
                        validateImage(readBytes(page), images.size()-1);
                    }
                    zip.closeEntry();
                }
            }
            if (images.isEmpty()) throw new IOException("No supported images in this ZIP/CBZ");
            String identity = java.util.UUID.randomUUID().toString();
            File folder = new File(context.getFilesDir(), "local-imports");
            if (!folder.isDirectory() && !folder.mkdirs()) throw new IOException("Cannot save import");
            output = new File(folder, identity + ".cbz");
            try (ZipOutputStream zip = new ZipOutputStream(new BufferedOutputStream(new FileOutputStream(output)))) {
                int i = 0; for (File page : images.values()) ChapterArchive.addPage(zip, i++, readBytes(page));
            }
            ChapterArchive.verify(output, images.size());
            byte[] coverBytes=readBytes(images.firstEntry().getValue());
            coverFile=new File(folder, identity+"-cover"+ChapterArchive.extension(coverBytes));
            try(OutputStream out=new FileOutputStream(coverFile)){out.write(coverBytes);}
            Job job = new Job();job.source="local-import";job.manga=identity;job.chapter="1";
            job.id=key(job.source,job.manga,job.chapter);job.title=display;job.folder=display;job.name="Imported chapter";job.cover=Uri.fromFile(coverFile).toString();
            job.number=1;job.pages=images.size();job.total=images.size();job.bytes=output.length();job.status=DONE;job.output=Uri.fromFile(output).toString();
            if(publish)synchronized(this) { job.order=jobs.size();jobs.put(job.id,job);try{persist();}catch(Exception e){jobs.remove(job.id);throw e;} }
            committed=true;if(publish)notifyChanged();return job.copy();
        } finally {
            File[] files = work.listFiles();if(files!=null)for(File file:files)file.delete();work.delete();
            if (!committed && output != null) output.delete();
            if (!committed && coverFile != null) coverFile.delete();
        }
    }
    private static final class ImportDocument {Uri uri;String name,mime;ImportDocument(Uri u,String n,String m){uri=u;name=n;mime=m;}boolean directory(){return android.provider.DocumentsContract.Document.MIME_TYPE_DIR.equals(mime);}boolean image(){return name.toLowerCase(Locale.ROOT).matches(".*\\.(jpg|jpeg|png|webp|gif|avif)");}boolean archive(){return name.toLowerCase(Locale.ROOT).matches(".*\\.(cbz|zip)");}}
    private List<ImportDocument> children(Uri tree,Uri parent)throws Exception{List<ImportDocument> list=new ArrayList<>();Uri query=android.provider.DocumentsContract.buildChildDocumentsUriUsingTree(tree,android.provider.DocumentsContract.getDocumentId(parent));try(android.database.Cursor c=context.getContentResolver().query(query,new String[]{android.provider.DocumentsContract.Document.COLUMN_DOCUMENT_ID,android.provider.DocumentsContract.Document.COLUMN_DISPLAY_NAME,android.provider.DocumentsContract.Document.COLUMN_MIME_TYPE},null,null,null)){if(c==null)throw new IOException("Folder provider is unavailable");while(c.moveToNext()){if(list.size()>=10000)throw new IOException("Too many files in folder");list.add(new ImportDocument(android.provider.DocumentsContract.buildDocumentUriUsingTree(tree,c.getString(0)),c.getString(1),c.getString(2)));}}list.sort((a,b)->NaturalOrder.INSTANCE.compare(a.name,b.name));return list;}
    private static final class FolderChapter {String name;Uri archive;List<ImportDocument> images;FolderChapter(String n,Uri a,List<ImportDocument> i){name=n;archive=a;images=i;}}
    private void collectFolder(Uri tree,Uri folder,String path,List<FolderChapter> chapters,int depth,Set<String> visited)throws Exception{if(depth>12||!visited.add(folder.toString()))throw new IOException("Folder nesting is too deep or cyclic");List<ImportDocument> docs=children(tree,folder),images=new ArrayList<>();for(ImportDocument d:docs)if(d.image()&&!d.name.toLowerCase(Locale.ROOT).matches("(cover|folder|thumbnail)\\..*"))images.add(d);if(!images.isEmpty())chapters.add(new FolderChapter(path.isEmpty()?"Chapter 1":path,null,images));for(ImportDocument d:docs){if(chapters.size()>2000)throw new IOException("Too many chapters");String name=path.isEmpty()?d.name:path+" / "+d.name;if(d.directory())collectFolder(tree,d.uri,name,chapters,depth+1,visited);else if(d.archive())chapters.add(new FolderChapter(name.replaceFirst("(?i)\\.(cbz|zip)$",""),d.uri,null));}}
    /** All-or-nothing private-copy import: selected manga folder becomes one title, with ordered chapters. */
    public int importFolder(Uri tree)throws Exception{await();Uri folder=android.provider.DocumentsContract.buildDocumentUriUsingTree(tree,android.provider.DocumentsContract.getTreeDocumentId(tree));String title="Imported manga";try(android.database.Cursor c=context.getContentResolver().query(folder,new String[]{android.provider.DocumentsContract.Document.COLUMN_DISPLAY_NAME},null,null,null)){if(c!=null&&c.moveToFirst())title=c.getString(0);}List<FolderChapter> chapters=new ArrayList<>();collectFolder(tree,folder,"",chapters,0,new HashSet<>());if(chapters.isEmpty())throw new IOException("No chapter folders or ZIP/CBZ files found");chapters.sort((a,b)->NaturalOrder.INSTANCE.compare(a.name,b.name));String identity=UUID.randomUUID().toString();List<Job> imported=new ArrayList<>();File staged=null;try{int index=0;for(FolderChapter ch:chapters){Uri input=ch.archive;if(input==null){staged=new File(context.getCacheDir(),"folder-import-"+UUID.randomUUID()+".zip");long total=0;try(ZipOutputStream zip=new ZipOutputStream(new BufferedOutputStream(new FileOutputStream(staged)))){byte[] buffer=new byte[32768];for(ImportDocument image:ch.images){zip.putNextEntry(new ZipEntry(image.name));long size=0;try(InputStream in=DownloadStorage.open(context,image.uri.toString())){int n;while((n=in.read(buffer))!=-1){size+=n;total+=n;if(size>32L*1024*1024||total>512L*1024*1024)throw new IOException("Chapter exceeds safe import limits");zip.write(buffer,0,n);}}zip.closeEntry();}}input=Uri.fromFile(staged);}Job importedJob=importArchiveInternal(input,false);imported.add(importedJob);if(staged!=null){staged.delete();staged=null;}index++;}
        synchronized(commitLock){synchronized(this){int index2=0;String cover=imported.get(0).cover;for(Job old:imported){jobs.remove(old.id);Job job=old.copy();job.manga=identity;job.chapter=Integer.toString(++index2);job.id=key(job.source,job.manga,job.chapter);job.title=title;job.folder=title;job.name=chapters.get(index2-1).name;job.number=index2;job.oldestFirst=true;job.order=jobs.size();job.cover=cover;jobs.put(job.id,job);}persist();}}for(int i=1;i<imported.size();i++)DownloadStorage.delete(context,imported.get(i).cover);notifyChanged();return imported.size();
    }catch(Exception e){synchronized(this){jobs.values().removeIf(job->identity.equals(job.manga)||imported.stream().anyMatch(old->old.id.equals(job.id)));persist();}for(Job job:imported){DownloadStorage.delete(context,job.output);DownloadStorage.delete(context,job.cover);}notifyChanged();throw e;}finally{if(staged!=null)staged.delete();}}
    public List<ChapterEntry> offlineChapters(String source,String manga){
        List<ChapterEntry> result=new ArrayList<>();List<Job> ordered=snapshot();ordered.sort(Comparator.comparingLong(job->job.order));
        boolean marked=true,numeric=true;Set<Double> numbers=new HashSet<>();
        for(Job job:ordered)if(DONE.equals(job.status)&&source.equals(job.source)&&manga.equals(job.manga)){
            result.add(new ChapterEntry(job.chapter,job.name,job.number,0));marked&=job.oldestFirst;
            numeric&=Double.isFinite(job.number)&&numbers.add(job.number);
        }
        if(numeric)result.sort(Comparator.comparingDouble(ch->ch.number));
        else if(!marked){SourceInfo info=KageApp.get().registry().getInfo(source);
            if(result.size()>1&&OfflineChapterOrder.shouldReverse(info!=null,info!=null&&info.chapterOrder==ChapterOrder.NEWEST_FIRST,result.get(0).number,result.get(result.size()-1).number))Collections.reverse(result);}
        return result;
    }
    /** Unpacks only numbered pages into the private cache. Never trusts archive paths. */
    public List<String> offlinePages(String source,String manga,String chapter)throws Exception {
        await();
        synchronized(offlineLock){return extractOffline(source,manga,chapter);}
    }
    private final Object offlineLock=new Object();
    private List<String> extractOffline(String source,String manga,String chapter)throws Exception {
        try{return readOffline(source,manga,chapter);}catch(Exception e){
            synchronized(this){Job job=jobs.get(key(source,manga,chapter));if(job!=null&&DONE.equals(job.status)){job.historyHidden=false;job.status=FAILED;job.error="Saved chapter is missing or damaged. Delete the damaged archive before retrying, or restore folder access.";try{persist();}catch(Exception save){showError(save);}}}
            notifyChanged();throw e;
        }
    }
    private List<String> readOffline(String source,String manga,String chapter)throws Exception {Job j=find(source,manga,chapter);if(j==null || j.output.isEmpty())return null;
        byte[] digest=java.security.MessageDigest.getInstance("SHA-256").digest(j.id.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        StringBuilder identity=new StringBuilder();for(byte b:digest)identity.append(String.format(Locale.ROOT,"%02x",b));
        File dir=new File(context.getCacheDir(),"offline/"+identity);
        if(!dir.isDirectory() && !dir.mkdirs())throw new IOException("Cannot prepare offline reader");
        List<String> result=new ArrayList<>();long bytes=0;
        Set<String> seen=new HashSet<>();
        try(ZipInputStream zip=new ZipInputStream(new BufferedInputStream(DownloadStorage.open(context,j.output)))){
            ZipEntry entry;byte[] buf=new byte[32768];
            while((entry=zip.getNextEntry())!=null){
                String name=entry.getName();if(entry.isDirectory()||!name.matches("[0-9]{5}\\.(jpg|png|webp|gif|avif)"))throw new IOException("Unsafe or invalid page in chapter archive");
                if(!seen.add(name))throw new IOException("Duplicate chapter page in ZIP");
                if(result.size()>=10000)throw new IOException("Too many chapter pages");
                File page=new File(dir,name),part=new File(dir,name+".part");
                try(OutputStream out=new FileOutputStream(part)){int n;while((n=zip.read(buf))!=-1){bytes+=n;if(bytes>2L*1024*1024*1024)throw new IOException("Chapter is too large");out.write(buf,0,n);}}
                if(!part.renameTo(page))throw new IOException("Cannot prepare chapter page");
                validateImage(readBytes(page),result.size());
                result.add(Uri.fromFile(page).toString());zip.closeEntry();
            }
        }
        Collections.sort(result);if(result.isEmpty() || (j.total>0 && result.size()!=j.total))throw new IOException("Chapter ZIP is incomplete");
        synchronized(this){Job stored=jobs.get(j.id);if(stored!=null&&!DONE.equals(stored.status)){stored.status=DONE;stored.error="";persist();notifyChanged();}}
        return result;
    }
}
