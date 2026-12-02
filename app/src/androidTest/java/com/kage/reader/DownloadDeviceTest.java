package com.kage.reader;

import android.test.ApplicationTestCase;
import android.net.Uri;
import com.kage.reader.core.*;
import com.kage.reader.sources.*;
import java.io.*;
import java.lang.reflect.*;
import java.util.*;

/** Must run on Android. Exercises actual storage/queue/offline APIs, not a claim from APK compilation. */
@SuppressWarnings("deprecation")
public final class DownloadDeviceTest extends ApplicationTestCase<KageApp> {
    public DownloadDeviceTest(){super(KageApp.class);}
    public void testChapterZipQueueRoundTripAndRestore()throws Exception {
        KageApp app=KageApp.get();if(app==null){createApplication();app=getApplication();}
        final KageApp application=app;
        String sid="download-device-fixture",mid="fixture-"+System.currentTimeMillis(),cid="chapter-one";
        byte[] png=android.util.Base64.decode("iVBORw0KGgoAAAANSUhEUgAAAAQAAAAECAIAAAAmkwkpAAAAFElEQVR4nGN0a4pigAEmBiSAmwMAOZQBKq/2KgIAAAAASUVORK5CYII=",android.util.Base64.DEFAULT);
        SourceRegistry registry=app.registry();
        registry.registerConnector(new MangaSource(){
            public SourceInfo getInfo(){return new SourceInfo.Builder(sid,"Download test").baseUrl("https://fixture.invalid").build();}
            public List<String> getPages(String manga,String chapter,CancellationToken token){return Arrays.asList("https://fixture.invalid/one","https://fixture.invalid/two");}
        });
        Field field=ImageLoader.class.getDeclaredField("sourceImages");field.setAccessible(true);
        ImageLoader.SourceImages original=(ImageLoader.SourceImages)field.get(app.images());
        app.images().setSourceImages(new ImageLoader.SourceImages(){
            public boolean supports(String source){return source.equals(sid) || (original!=null&&original.supports(source));}
            public byte[] image(String source,String url,CancellationToken token)throws Exception{token.throwIfCancelled();return source.equals(sid)?png:original.image(source,url,token);}
            public List<String> logos(String source,int size,CancellationToken token)throws Exception{return source.equals(sid)?Collections.emptyList():original.logos(source,size,token);}
            public byte[] logo(String source,String url,CancellationToken token)throws Exception{return original.logo(source,url,token);}
        });
        DownloadManager manager=DownloadManager.get();assertEquals("This test requires an allowed network for the production network policy", "",manager.networkRestriction());String id=sid+"\n"+mid+"\n"+cid;
        try {
            manager.enqueue(new MangaEntry(sid,mid,mid,null),Collections.singletonList(new ChapterEntry(cid,"Chapter 1",1,0)),"",false);
            DownloadManager.Job job=waitForJob(manager,sid,mid,cid);
            assertEquals(DownloadManager.PAUSED,job.status);
            // Run the real worker synchronously on the instrumentation thread, not the UI thread.
            Field jobsField=DownloadManager.class.getDeclaredField("jobs");jobsField.setAccessible(true);
            synchronized(manager){((Map<String,DownloadManager.Job>)jobsField.get(manager)).get(id).status=DownloadManager.QUEUED;}
            manager.drain((name,count,total)->{});
            job=manager.find(sid,mid,cid);assertEquals(job.error,DownloadManager.DONE,job.status);
            File zip=new File(Uri.parse(job.output).getPath());assertTrue(zip.isFile());
            assertEquals("Chapter 1.zip",zip.getName());assertEquals(mid,zip.getParentFile().getName());assertEquals("Download test",zip.getParentFile().getParentFile().getName());
            ChapterArchive.verify(zip,2);
            List<String> pages=manager.offlinePages(sid,mid,cid);assertEquals(2,pages.size());
            for(String page:pages){File image=new File(Uri.parse(page).getPath());assertTrue(image.isFile());assertEquals(png.length,image.length());}
            assertEquals(1,manager.offlineChapters(sid,mid).size());
            Constructor<DownloadManager> ctor=DownloadManager.class.getDeclaredConstructor(android.content.Context.class);ctor.setAccessible(true);
            DownloadManager restored=ctor.newInstance(application);
            long until=System.currentTimeMillis()+5000;while(!restored.isReady() && System.currentTimeMillis()<until)Thread.sleep(20);
            assertTrue(restored.isReady());assertEquals(DownloadManager.DONE,restored.find(sid,mid,cid).status);
        } finally {manager.remove(id);app.images().setSourceImages(original);registry.unregister(sid);}
    }
    private DownloadManager.Job waitForJob(DownloadManager manager,String sid,String mid,String cid)throws Exception {
        long until=System.currentTimeMillis()+5000;DownloadManager.Job job;
        while((job=manager.find(sid,mid,cid))==null && System.currentTimeMillis()<until)Thread.sleep(20);
        assertNotNull(job);return job;
    }
}
