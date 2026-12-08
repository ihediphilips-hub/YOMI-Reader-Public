package com.kage.reader.ui;

import android.content.Context;
import android.content.SharedPreferences;
import com.kage.reader.KageApp;
import com.kage.reader.MainActivity;
import com.kage.reader.core.Async;
import com.kage.reader.core.DownloadManager;
import com.kage.reader.core.ReaderSession;
import com.kage.reader.database.HistoryRecord;
import com.kage.reader.database.ProgressRecord;
import com.kage.reader.sources.ChapterEntry;
import com.kage.reader.sources.MangaEntry;
import java.util.List;

/** One-tap offline resume. All queue and database reads stay off the UI thread. */
public final class LocalReading {
    private LocalReading(){}
    private static final class Resume { List<ChapterEntry> chapters;String chapter;int page,offset; }
    public static String key(String source,String manga){return source+"\n"+manga;}
    public static SharedPreferences positions(){return KageApp.get().getSharedPreferences("local_reader_positions",Context.MODE_PRIVATE);}
    public static void remember(String source,String manga,String chapter,int page,int offset){
        if(KageApp.get().prefs().incognito())return;
        String k=key(source,manga);positions().edit().putString(k+".chapter",chapter).putInt(k+".page",page).putInt(k+".offset",Math.max(0,offset)).apply();
    }
    public static void open(MainActivity activity,MangaEntry manga){
        Async.run(()->{
            Resume r=new Resume();r.chapters=DownloadManager.get().offlineChapters(manga.sourceId,manga.id);
            if(r.chapters.isEmpty())throw new java.io.IOException("No saved chapters");
            r.chapter=r.chapters.get(0).id;
            String k=key(manga.sourceId,manga.id),saved=positions().getString(k+".chapter",null);
            if(saved!=null&&contains(r.chapters,saved)){r.chapter=saved;r.page=positions().getInt(k+".page",0);r.offset=positions().getInt(k+".offset",0);return r;}
            long id=KageApp.get().db().findMangaId(manga.sourceId,manga.id);
            if(id>=0){HistoryRecord h=KageApp.get().db().getHistory(id);
                if(h!=null&&contains(r.chapters,h.chapterId)){r.chapter=h.chapterId;r.page=h.pageIndex;}
                else{ProgressRecord latest=null;for(ChapterEntry c:r.chapters){ProgressRecord p=KageApp.get().db().getProgress(id,c.id);if(p!=null&&(latest==null||p.updatedAt>latest.updatedAt))latest=p;}
                    if(latest!=null){r.chapter=latest.chapterId;r.page=latest.pageIndex;}}
            }
            return r;
        },(r,error)->{
            if(activity.isFinishing()||activity.isDestroyed())return;
            if(error!=null){Ui.message(activity,"Local storage",error.getMessage());return;}
            ReaderSession.set(manga.sourceId,manga.id,r.chapters);
            activity.openOfflineReader(manga,r.chapter,r.page,r.offset);
        });
    }
    private static boolean contains(List<ChapterEntry> chapters,String id){for(ChapterEntry c:chapters)if(c.id.equals(id))return true;return false;}
}
