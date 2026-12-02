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
    public static final String QUEUED="Queued", RUNNING="Downloading", DONE="Downloaded", FAILED="Failed", PAUSED="Paused";
    public interface Listener {void changed();}
    public static final class Job {
        public String id,source,manga,title,folder,cover,chapter,name,tree,output="",status=QUEUED,error="";
        public double number;public int pages,total;
        public Job copy(){Job j=new Job();j.id=id;j.source=source;j.manga=manga;j.title=title;j.folder=folder;j.cover=cover;j.chapter=chapter;j.name=name;j.tree=tree;j.output=output;j.status=status;j.error=error;j.number=number;j.pages=pages;j.total=total;return j;}
        JSONObject json()throws JSONException {return new JSONObject().put("id",id).put("source",source).put("manga",manga).put("title",title).put("folder",folder).put("cover",cover).put("chapter",chapter).put("name",name).put("number",Double.isFinite(number)?number:JSONObject.NULL).put("tree",tree).put("output",output).put("status",status).put("error",error).put("pages",pages).put("total",total);}
        static Job read(JSONObject o){Job j=new Job();j.id=o.optString("id");j.source=o.optString("source");j.manga=o.optString("manga");j.title=o.optString("title");j.folder=o.optString("folder",j.title);j.cover=o.optString("cover");j.chapter=o.optString("chapter");j.name=o.optString("name");j.number=o.optDouble("number",Double.NaN);j.tree=o.optString("tree");j.output=o.optString("output");j.status=o.optString("status",PAUSED);j.error=o.optString("error");j.pages=o.optInt("pages");j.total=o.optInt("total");return j;}
    }
    private static volatile DownloadManager instance;
    public static DownloadManager get(){if(instance==null)synchronized(DownloadManager.class){if(instance==null)instance=new DownloadManager(KageApp.get());}return instance;}
    private final Context context;private final File index;
    private final LinkedHashMap<String,Job> jobs=new LinkedHashMap<>();
    private final CopyOnWriteArrayList<Listener> listeners=new CopyOnWriteArrayList<>();
    private final Handler main=new Handler(Looper.getMainLooper());
    private final ExecutorService storage=Executors.newSingleThreadExecutor();
    private final CountDownLatch ready=new CountDownLatch(1);
    private CancellationToken active;private String activeId;private volatile boolean stopping;
    private volatile String restoreError="";
    private DownloadManager(Context c){context=c.getApplicationContext();index=new File(c.getFilesDir(),"chapter-downloads.json");storage.execute(()->{restore();ready.countDown();notifyChanged();});}
    public boolean isStopping(){return stopping;}
    public String restoreError(){return restoreError;}
    public synchronized boolean hasQueued(){for(Job j:jobs.values())if(QUEUED.equals(j.status))return true;return false;}
    public boolean isReady(){return ready.getCount()==0;}
    private void await()throws InterruptedException{ready.await();}
    private void restore(){
        File backup=new File(index.getPath()+".bak");File src=index.exists()?index:backup;
        if(!src.exists())return;
        try(InputStream in=new FileInputStream(src);ByteArrayOutputStream out=new ByteArrayOutputStream()){
            byte[] buf=new byte[8192];int n;while((n=in.read(buf))!=-1)out.write(buf,0,n);
            JSONArray a=new JSONArray(out.toString("UTF-8"));
            synchronized(this){for(int i=0;i<a.length();i++){Job j=Job.read(a.getJSONObject(i));if(RUNNING.equals(j.status) || QUEUED.equals(j.status))j.status=PAUSED;if(!j.id.isEmpty())jobs.put(j.id,j);}}
        }catch(Exception e){restoreError="Download index could not be read. Existing ZIP files have not been deleted.";android.util.Log.e("YomiDownloads","Cannot restore queue",e);}
    }
    private synchronized void persist()throws Exception {
        JSONArray a=new JSONArray();for(Job j:jobs.values())a.put(j.json());
        File part=new File(index.getPath()+".part"),backup=new File(index.getPath()+".bak");
        try(FileOutputStream out=new FileOutputStream(part)){out.write(a.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));out.getFD().sync();}
        if(index.exists() && !index.renameTo(backup))throw new IOException("Cannot back up download queue");
        if(!part.renameTo(index)){backup.renameTo(index);throw new IOException("Cannot save download queue");}backup.delete();
    }
    public void addListener(Listener l){listeners.addIfAbsent(l);}public void removeListener(Listener l){listeners.remove(l);}
    private void notifyChanged(){main.post(()->{for(Listener l:listeners)l.changed();});}
    public synchronized List<Job> snapshot(){List<Job> list=new ArrayList<>();for(Job j:jobs.values())list.add(j.copy());return list;}
    public synchronized Job find(String source,String manga,String chapter){Job j=jobs.get(key(source,manga,chapter));return j==null?null:j.copy();}
    private static String key(String s,String m,String ch){return s+"\n"+m+"\n"+ch;}
    public void enqueue(MangaEntry manga,List<ChapterEntry> chapters,String tree,boolean start){
        final List<ChapterEntry> selected=new ArrayList<>(chapters);
        storage.execute(()->{try{await();int added=0;
            synchronized(this){for(ChapterEntry ch:selected){String id=key(manga.sourceId,manga.id,ch.id);Job old=jobs.get(id);
                if(old!=null && (DONE.equals(old.status)||RUNNING.equals(old.status)||QUEUED.equals(old.status)))continue;
                Job j=new Job();j.id=id;j.source=manga.sourceId;j.manga=manga.id;j.title=manga.title;j.cover=manga.coverUrl;
                j.folder=j.title;
                for(Job other:jobs.values()) {
                    if(other.manga.equals(j.manga)&&other.source.equals(j.source)){j.folder=other.folder;break;}
                    if(ChapterArchive.safeName(other.folder).equals(ChapterArchive.safeName(j.folder)))j.folder=ChapterArchive.distinctName(j.title,j.source+"\n"+j.manga);
                }
                j.chapter=ch.id;j.name=ch.name.isEmpty()?"Chapter "+(Double.isFinite(ch.number)?ch.number:ch.id):ch.name;
                // Distinct opaque chapter IDs sometimes share a title. Do not overwrite either ZIP.
                for(ChapterEntry other:selected)if(!other.id.equals(ch.id) && other.name.equals(ch.name)){j.name = ChapterArchive.distinctName(j.name,ch.id);break;}
                for(Job other:jobs.values())if(other.manga.equals(j.manga)&&other.source.equals(j.source)&&!other.chapter.equals(j.chapter)&&ChapterArchive.safeName(other.name).equals(ChapterArchive.safeName(j.name))){j.name = ChapterArchive.distinctName(j.name,ch.id);break;}
                j.status=start?QUEUED:PAUSED;
                j.number=ch.number;j.tree=tree==null?"":tree;jobs.put(id,j);added++;}persist();}
            final int count=added;notifyChanged();main.post(()->{android.widget.Toast.makeText(context,count+" chapter(s) queued",android.widget.Toast.LENGTH_SHORT).show();if(start && (count>0 || hasQueued()))start();});
        }catch(Exception e){showError(e);}});
    }
    public void start(){stopping=false;Intent intent=new Intent(context,DownloadService.class);try{if(Build.VERSION.SDK_INT>=26)context.startForegroundService(intent);else context.startService(intent);}catch(RuntimeException e){showError(e);}}
    public synchronized void stop(){stopping=true;if(active!=null)active.cancel();}
    public void pauseAll(){stop();storage.execute(()->{try{await();synchronized(this){for(Job j:jobs.values())if(QUEUED.equals(j.status)||RUNNING.equals(j.status))j.status=PAUSED;persist();}notifyChanged();}catch(Exception e){showError(e);}});}
    public void resumeAll(){storage.execute(()->{try{await();synchronized(this){for(Job j:jobs.values())if(PAUSED.equals(j.status))j.status=QUEUED;persist();}notifyChanged();main.post(this::start);}catch(Exception e){showError(e);}});}
    public void retry(String id){storage.execute(()->{try{await();synchronized(this){Job j=jobs.get(id);if(j==null || DONE.equals(j.status)||RUNNING.equals(j.status))return;j.status=QUEUED;j.error="";persist();}notifyChanged();main.post(this::start);}catch(Exception e){showError(e);}});}
    public void remove(String id){synchronized(this){if(id.equals(activeId) && active!=null)active.cancel();}storage.execute(()->{try{await();Job j;synchronized(this){j=jobs.get(id);}if(j!=null){DownloadStorage.delete(context,j.output);synchronized(this){jobs.remove(id);persist();}}notifyChanged();}catch(Exception e){showError(e);}});}
    private void showError(Exception e){main.post(()->android.widget.Toast.makeText(context,e.getMessage()==null?"Download failed":e.getMessage(),android.widget.Toast.LENGTH_LONG).show());}
    public interface Progress {void update(String title,int pages,int total);}
    /** Called only by the foreground service's single worker. */
    public void drain(Progress progress)throws InterruptedException {
        await();
        while(!stopping){Job j;
            synchronized(this){j=null;for(Job candidate:jobs.values())if(QUEUED.equals(candidate.status)){j=candidate;break;}if(j==null)return;
                j.status=RUNNING;j.pages=0;j.error="";activeId=j.id;active=new CancellationToken();}
            notifyChanged();final Job task=j;final CancellationToken token=active;
            File tmp=new File(context.getCacheDir(),"chapter-"+Integer.toHexString(task.id.hashCode())+".zip.part");
            try{
                synchronized(this){persist();}
                MangaSource source=KageApp.get().registry().getConnector(task.source);
                if(source==null)throw new IOException("Source unavailable. Your existing downloaded chapters are still readable.");
                List<String> pages=source.getPages(task.manga,task.chapter,token);
                if(pages==null || pages.isEmpty())throw new IOException("Source returned no chapter pages");
                synchronized(this){task.total=pages.size();}
                progress.update(task.name,0,pages.size());
                try(ZipOutputStream zip=new ZipOutputStream(new BufferedOutputStream(new FileOutputStream(tmp)))){
                    for(int i=0;i<pages.size();i++){
                        token.throwIfCancelled();byte[] bytes=KageApp.get().images().downloadPage(task.source,pages.get(i),source.getImageHeaders(),token);
                        android.graphics.BitmapFactory.Options bounds=new android.graphics.BitmapFactory.Options();bounds.inJustDecodeBounds=true;
                        android.graphics.BitmapFactory.decodeByteArray(bytes,0,bytes.length,bounds);
                        if(bounds.outWidth<=0 || bounds.outHeight<=0)throw new IOException("Page "+(i+1)+" is not a readable image on this Android version");
                        ChapterArchive.addPage(zip,i,bytes);
                        synchronized(this){task.pages=i+1;}notifyChanged();progress.update(task.name,i+1,pages.size());
                    }
                }
                token.throwIfCancelled();ChapterArchive.verify(tmp,pages.size());token.throwIfCancelled();
                String output=DownloadStorage.commit(context,task.tree,task.folder,task.name,tmp);
                // Reopen the saved ZIP itself before calling it complete (also checks SAF copy).
                File check=new File(context.getCacheDir(),"verify-"+Integer.toHexString(task.id.hashCode())+".zip");
                try{DownloadStorage.copy(DownloadStorage.open(context,output),new FileOutputStream(check));ChapterArchive.verify(check,pages.size());}
                catch(Exception e){DownloadStorage.delete(context,output);throw e;}finally{check.delete();}
                boolean keep;
                synchronized(this){keep=jobs.containsKey(task.id) && !token.isCancelled();if(keep){task.output=output;task.status=DONE;persist();}}
                if(!keep){DownloadStorage.delete(context,output);token.throwIfCancelled();}
            }catch(Exception e){synchronized(this){if(jobs.containsKey(task.id)){task.status=token.isCancelled()?PAUSED:FAILED;task.error=token.isCancelled()?"":(e.getMessage()==null?"Download failed":e.getMessage());try{persist();}catch(Exception ignored){}}}}
            finally{tmp.delete();synchronized(this){active=null;activeId=null;}notifyChanged();}
        }
    }
    public List<ChapterEntry> offlineChapters(String source,String manga){List<ChapterEntry> result=new ArrayList<>();for(Job j:snapshot())if(DONE.equals(j.status)&&source.equals(j.source)&&manga.equals(j.manga))result.add(new ChapterEntry(j.chapter,j.name,j.number,0));result.sort((a,b)->Double.compare(a.number,b.number));return result;}
    /** Unpacks only numbered pages into the private cache. Never trusts archive paths. */
    public List<String> offlinePages(String source,String manga,String chapter)throws Exception {
        await();Job j=find(source,manga,chapter);if(j==null || !DONE.equals(j.status))return null;
        byte[] digest=java.security.MessageDigest.getInstance("SHA-256").digest(j.id.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        StringBuilder identity=new StringBuilder();for(byte b:digest)identity.append(String.format(Locale.ROOT,"%02x",b));
        File dir=new File(context.getCacheDir(),"offline/"+identity);
        if(!dir.isDirectory() && !dir.mkdirs())throw new IOException("Cannot prepare offline reader");
        List<String> result=new ArrayList<>();long bytes=0;
        try(ZipInputStream zip=new ZipInputStream(new BufferedInputStream(DownloadStorage.open(context,j.output)))){
            ZipEntry entry;byte[] buf=new byte[32768];
            while((entry=zip.getNextEntry())!=null){
                String name=entry.getName();if(entry.isDirectory()||!name.matches("[0-9]{5}\\.(jpg|png|webp|gif|avif)"))throw new IOException("Unsafe or invalid page in chapter ZIP");
                if(result.size()>=10000)throw new IOException("Too many chapter pages");
                File page=new File(dir,name),part=new File(dir,name+".part");
                try(OutputStream out=new FileOutputStream(part)){int n;while((n=zip.read(buf))!=-1){bytes+=n;if(bytes>2L*1024*1024*1024)throw new IOException("Chapter is too large");out.write(buf,0,n);}}
                if(!part.renameTo(page))throw new IOException("Cannot prepare chapter page");
                result.add(Uri.fromFile(page).toString());zip.closeEntry();
            }
        }
        Collections.sort(result);if(result.isEmpty() || (j.total>0 && result.size()!=j.total))throw new IOException("Chapter ZIP is incomplete");return result;
    }
}
