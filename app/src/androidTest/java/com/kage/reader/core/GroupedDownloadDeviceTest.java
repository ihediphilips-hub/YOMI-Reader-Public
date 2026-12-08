package com.kage.reader.core;

import android.test.InstrumentationTestCase;
import android.net.Uri;
import com.kage.reader.KageApp;
import com.kage.reader.sources.*;
import java.io.*;
import java.lang.reflect.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/** Isolated actual Android manager acceptance fixtures. Must be run on an emulator/device. */
@SuppressWarnings("deprecation")
public final class GroupedDownloadDeviceTest extends InstrumentationTestCase {
    private KageApp app;private DownloadManager manager;private File index;private String sourceId,titlePrefix;
    private int previousParallelism;private ImageLoader.SourceImages original;private final Map<String,List<String>> calls=new ConcurrentHashMap<>();
    private final AtomicInteger concurrent=new AtomicInteger(),peak=new AtomicInteger();private final AtomicBoolean failOnce=new AtomicBoolean();
    private volatile String failing="";private final byte[] png=android.util.Base64.decode("iVBORw0KGgoAAAANSUhEUgAAAAQAAAAECAIAAAAmkwkpAAAAFElEQVR4nGN0a4pigAEmBiSAmwMAOZQBKq/2KgIAAAAASUVORK5CYII=",0);
    @Override protected void setUp()throws Exception{
        super.setUp();app=(KageApp)getInstrumentation().getTargetContext().getApplicationContext();sourceId="batch-fixture-"+System.nanoTime();titlePrefix="Test-"+System.nanoTime();index=new File(app.getCacheDir(),sourceId+".json");
        app.registry().registerConnector(new MangaSource(){
            public SourceInfo getInfo(){return new SourceInfo.Builder(sourceId,titlePrefix).baseUrl("https://fixture.invalid").build();}
            public List<String> getPages(String manga,String chapter,CancellationToken token)throws SourceException{
                int live=concurrent.incrementAndGet();peak.accumulateAndGet(live,Math::max);
                try{calls.computeIfAbsent(manga,k->Collections.synchronizedList(new ArrayList<>())).add(chapter);try{Thread.sleep(15);}catch(InterruptedException e){Thread.currentThread().interrupt();throw SourceException.cancelled();}token.throwIfCancelled();if(chapter.equals(failing)&&failOnce.compareAndSet(true,false))throw SourceException.parse("fixture permanent failure",null);return Collections.singletonList("https://fixture.invalid/"+manga+"/"+chapter);}
                finally{concurrent.decrementAndGet();}
            }
        });
        Field bridge=ImageLoader.class.getDeclaredField("sourceImages");bridge.setAccessible(true);original=(ImageLoader.SourceImages)bridge.get(app.images());app.images().setSourceImages(new ImageLoader.SourceImages(){
            public boolean supports(String source){return sourceId.equals(source)||(original!=null&&original.supports(source));}
            public byte[] image(String source,String url,CancellationToken token)throws Exception{token.throwIfCancelled();return sourceId.equals(source)?png:original.image(source,url,token);}
            public List<String> logos(String source,int size,CancellationToken token)throws Exception{return sourceId.equals(source)?Collections.emptyList():original.logos(source,size,token);}
            public byte[] logo(String source,String url,CancellationToken token)throws Exception{return original.logo(source,url,token);}
        });
        previousParallelism=app.prefs().simultaneousManga();manager=new DownloadManager(app,index,()->"");awaitReady(manager);app.prefs().setSimultaneousManga(2);
    }
    private void awaitReady(DownloadManager m)throws Exception{long until=System.currentTimeMillis()+10000;while(!m.isReady()&&System.currentTimeMillis()<until)Thread.sleep(10);assertTrue(m.isReady());}
    private List<ChapterEntry> chapters(int count){List<ChapterEntry> list=new ArrayList<>();for(int n=1;n<=count;n++)list.add(new ChapterEntry("opaque-"+n,"Chapter "+n,n,0));return list;}
    private void add(String manga,List<ChapterEntry> list)throws Exception{manager.enqueue(new MangaEntry(sourceId,manga,titlePrefix+"-"+manga,null),list,"",false);long until=System.currentTimeMillis()+10000;while(manager.find(sourceId,manga,list.get(list.size()-1).id)==null&&System.currentTimeMillis()<until)Thread.sleep(10);assertNotNull(manager.find(sourceId,manga,list.get(0).id));}
    private void queue(String manga)throws Exception{
        Field field=DownloadManager.class.getDeclaredField("jobs");field.setAccessible(true);synchronized(manager){for(DownloadManager.Job job:((Map<String,DownloadManager.Job>)field.get(manager)).values())if(job.manga.equals(manga)&&!DownloadManager.DONE.equals(job.status)&&!DownloadManager.FAILED.equals(job.status))job.status=DownloadManager.QUEUED;}
    }
    private void runQueue()throws Exception{ExecutorService executor=Executors.newSingleThreadExecutor();try{executor.submit(()->{try{manager.drain((name,pages,total)->{});}catch(InterruptedException e){Thread.currentThread().interrupt();}}).get(30,TimeUnit.SECONDS);}finally{manager.stop();executor.shutdownNow();}}
    public void testAOneMangaHundredSequentialChaptersAndFolder()throws Exception{
        List<ChapterEntry> list=chapters(100);add("one",list);assertEquals(1,manager.batches().size());assertEquals(100,manager.batches().get(0).chapters.size());queue("one");runQueue();DownloadManager.Batch b=manager.batches().get(0);assertEquals(100,b.completed);assertEquals(100d,b.percent,0.001);
        for(int i=0;i<100;i++){assertEquals(list.get(i).id,calls.get("one").get(i));File zip=new File(Uri.parse(b.chapters.get(i).output).getPath());assertEquals(titlePrefix,zip.getParentFile().getParentFile().getName());assertEquals(titlePrefix+"-one",zip.getParentFile().getName());assertEquals(ChapterArchive.fileName(b.chapters.get(i).name),zip.getName());ChapterArchive.verify(zip,1);}
    }
    public void testBThreeMangaRunSimultaneouslyWithIndependentProgress()throws Exception{
        for(String id:new String[]{"a","b","c"}){add(id,chapters(8));queue(id);}runQueue();assertEquals(3,manager.batches().size());assertTrue(peak.get()>=2);assertTrue(peak.get()<=2);for(DownloadManager.Batch b:manager.batches()){assertEquals(8,b.completed);assertEquals(DownloadManager.DONE,b.status);}
    }
    public void testDRecoveryKeepsCompletedAndRetriesOnlyFailedChapter()throws Exception{
        failing="opaque-3";failOnce.set(true);add("recover",chapters(6));queue("recover");runQueue();DownloadManager.Batch before=manager.batches().get(0);assertEquals(5,before.completed);assertEquals(DownloadManager.FAILED,before.chapters.get(2).status);
        DownloadManager restored=new DownloadManager(app,index,()->"");awaitReady(restored);assertEquals(5,restored.batches().get(0).completed);String archive=restored.batches().get(0).chapters.get(0).output;manager=restored;queueFailed("recover");runQueue();assertEquals(6,manager.batches().get(0).completed);assertEquals(archive,manager.batches().get(0).chapters.get(0).output);assertEquals(7,calls.get("recover").size());
    }
    private void queueFailed(String manga)throws Exception{Field field=DownloadManager.class.getDeclaredField("jobs");field.setAccessible(true);synchronized(manager){for(DownloadManager.Job job:((Map<String,DownloadManager.Job>)field.get(manager)).values())if(job.manga.equals(manga)&&DownloadManager.FAILED.equals(job.status))job.status=DownloadManager.QUEUED;}}
    public void testLegacyZipRecoveryDoesNotDuplicateOrRenameDownload()throws Exception{
        add("legacy",chapters(1));
        File folder=new File(new File(DownloadStorage.defaultRoot(app),titlePrefix),titlePrefix+"-legacy");assertTrue(folder.isDirectory()||folder.mkdirs());
        File legacy=new File(folder,"Chapter 1.zip");try(java.util.zip.ZipOutputStream out=new java.util.zip.ZipOutputStream(new FileOutputStream(legacy))){ChapterArchive.addPage(out,0,png);}
        ChapterArchive.verify(legacy,1);String originalPath=Uri.fromFile(legacy).toString();
        assertEquals(originalPath,DownloadStorage.existing(app,"",titlePrefix,titlePrefix+"-legacy","Chapter 1"));
        queue("legacy");runQueue();assertEquals(originalPath,manager.find(sourceId,"legacy","opaque-1").output);
        assertTrue(legacy.isFile());assertFalse(new File(folder,"Chapter 1.cbz").exists());assertFalse(calls.containsKey("legacy"));
        assertEquals(1,manager.offlinePages(sourceId,"legacy","opaque-1").size());
    }
    public void testEOfflinePagesUseSavedZipWithoutSourceRequests()throws Exception{
        add("offline",chapters(3));queue("offline");runQueue();int requests=calls.get("offline").size();app.registry().unregister(sourceId);List<String> pages=manager.offlinePages(sourceId,"offline","opaque-1");assertEquals(1,pages.size());assertEquals(requests,calls.get("offline").size());assertTrue(new File(Uri.parse(pages.get(0)).getPath()).isFile());assertEquals(3,manager.offlineChapters(sourceId,"offline").size());
    }
    public void testPauseAndCancelPreserveCompletedZip()throws Exception{
        add("controls",chapters(50));queue("controls");ExecutorService executor=Executors.newSingleThreadExecutor();Future<?> work=executor.submit(()->{try{manager.drain((n,p,t)->{});}catch(InterruptedException e){Thread.currentThread().interrupt();}});
        long until=System.currentTimeMillis()+10000;while(manager.batches().get(0).completed<2&&System.currentTimeMillis()<until)Thread.sleep(10);manager.pauseBatch(sourceId+"\ncontrols");work.get(10,TimeUnit.SECONDS);int completed=manager.batches().get(0).completed;assertTrue(completed>=2);manager.cancelBatch(sourceId+"\ncontrols");Thread.sleep(150);assertEquals(completed,manager.batches().get(0).completed);for(DownloadManager.Job job:manager.batches().get(0).chapters)if(DownloadManager.DONE.equals(job.status))assertTrue(new File(Uri.parse(job.output).getPath()).isFile());executor.shutdownNow();
    }
    public void testClearHistoryKeepsArchivesAndOfflineRecordsAcrossRestore()throws Exception{
        add("clear-history",chapters(2));queue("clear-history");runQueue();String output=manager.find(sourceId,"clear-history","opaque-1").output;
        add("keep-paused",chapters(1));manager.clearHistory();long until=System.currentTimeMillis()+10000;while(!manager.find(sourceId,"clear-history","opaque-1").historyHidden&&System.currentTimeMillis()<until)Thread.sleep(10);
        assertTrue(manager.find(sourceId,"clear-history","opaque-1").historyHidden);assertTrue(new File(Uri.parse(output).getPath()).isFile());assertEquals(2,manager.offlineChapters(sourceId,"clear-history").size());assertEquals(1,manager.offlinePages(sourceId,"clear-history","opaque-1").size());assertEquals(1,manager.batches().size());
        DownloadManager restored=new DownloadManager(app,index,()->"");awaitReady(restored);assertTrue(restored.find(sourceId,"clear-history","opaque-1").historyHidden);assertEquals(2,restored.offlineChapters(sourceId,"clear-history").size());assertEquals(1,restored.batches().size());
    }
    @Override protected void tearDown()throws Exception{manager.stop();for(DownloadManager.Job job:manager.snapshot())manager.remove(job.id);app.images().setSourceImages(original);app.registry().unregister(sourceId);app.prefs().setSimultaneousManga(previousParallelism);super.tearDown();}
}
