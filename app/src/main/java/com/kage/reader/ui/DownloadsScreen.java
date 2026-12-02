package com.kage.reader.ui;

import android.view.*;
import android.widget.*;
import com.kage.reader.*;
import com.kage.reader.core.*;
import com.kage.reader.sources.*;
import java.util.*;

/** Download settings plus the real persistent queue and offline chapter library. */
public final class DownloadsScreen extends Screen {
    private LinearLayout queue;private TextView location;
    private final DownloadManager.Listener listener=()->{if(usable())refresh();};
    public DownloadsScreen(MainActivity activity){super(activity);}
    @Override protected View build(){
        LinearLayout page=Ui.vertical(activity);page.addView(Ui.topBar(activity,"Downloads",()->activity.pop()));
        ScrollView scroll=new ScrollView(activity);LinearLayout col=Ui.vertical(activity);
        col.setPadding(Ui.dp(activity,16),Ui.dp(activity,8),Ui.dp(activity,16),Ui.dp(activity,24));scroll.addView(col);
        LinearLayout settings=Ui.vertical(activity);settings.setPadding(Ui.dp(activity,16),Ui.dp(activity,12),Ui.dp(activity,16),Ui.dp(activity,12));settings.setBackground(SettingsStyle.card(activity));
        settings.addView(Ui.text(activity,"Storage",18,Ui.TEXT,true));location=Ui.text(activity,"",13,Ui.TEXT2,false);location.setPadding(0,Ui.dp(activity,8),0,Ui.dp(activity,8));settings.addView(location);
        settings.addView(Ui.button(activity,"Choose or create download folder",false,v->DownloadDialog.chooseFolder(activity,this::refresh)));
        settings.addView(Ui.text(activity,"Manhwa / Chapter name / Chapter name.zip\nZIP pages are numbered in reading order. Existing downloads stay in their original folder when this setting changes.",13,Ui.TEXT2,false));
        LinearLayout row=Ui.horizontal(activity);row.setGravity(Gravity.CENTER_VERTICAL);row.setMinimumHeight(Ui.dp(activity,64));
        row.addView(Ui.text(activity,"Start downloads immediately",15,Ui.TEXT,false),new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1));
        Switch start=Ui.toggle(activity,KageApp.get().prefs().downloadImmediately(),(b,on)->KageApp.get().prefs().setDownloadImmediately(on));row.addView(start);row.setOnClickListener(v->start.toggle());settings.addView(row);col.addView(settings);
        LinearLayout actions=Ui.horizontal(activity);actions.setPadding(0,Ui.dp(activity,16),0,Ui.dp(activity,12));
        actions.addView(Ui.button(activity,"Start / resume",true,v->DownloadManager.get().resumeAll()),new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1));
        actions.addView(Ui.button(activity,"Pause all",false,v->DownloadManager.get().pauseAll()),new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1));col.addView(actions);
        queue=Ui.vertical(activity);col.addView(queue);
        page.addView(scroll,new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,0,1));
        DownloadManager.get().addListener(listener);refresh();return page;
    }
    private void refresh(){
        if(queue==null)return;location.setText(DownloadStorage.describe(activity,KageApp.get().prefs().downloadTree()));queue.removeAllViews();
        List<DownloadManager.Job> jobs=DownloadManager.get().snapshot();
        if(jobs.isEmpty()){
            if(!DownloadManager.get().isReady()){queue.addView(Ui.spinner(activity));return;}
            TextView empty=Ui.text(activity,"No downloads yet. Open a manhwa and tap Download to choose chapters.",15,Ui.TEXT2,false);empty.setPadding(0,Ui.dp(activity,24),0,0);queue.addView(empty);
            if(!DownloadManager.get().restoreError().isEmpty())queue.addView(Ui.text(activity,DownloadManager.get().restoreError(),14,Ui.ERROR,false));return;
        }
        Collections.reverse(jobs);
        for(DownloadManager.Job j:jobs){
            LinearLayout card=Ui.vertical(activity);card.setPadding(Ui.dp(activity,16),Ui.dp(activity,12),Ui.dp(activity,16),Ui.dp(activity,12));card.setBackground(SettingsStyle.card(activity));
            card.addView(Ui.text(activity,j.title,16,Ui.TEXT,true));card.addView(Ui.text(activity,j.name,14,Ui.TEXT,false));
            card.addView(Ui.text(activity,j.status+(j.total>0?" · "+j.pages+" / "+j.total+" pages":""),13,DownloadManager.FAILED.equals(j.status)?Ui.ERROR:Ui.TEXT2,false));
            if(!j.error.isEmpty())card.addView(Ui.text(activity,j.error,13,Ui.ERROR,false));
            if(DownloadManager.RUNNING.equals(j.status)){ProgressBar p=new ProgressBar(activity,null,android.R.attr.progressBarStyleHorizontal);p.setMax(j.total);p.setProgress(j.pages);p.setProgressTintList(android.content.res.ColorStateList.valueOf(Ui.ACCENT));card.addView(p);}
            LinearLayout buttons=Ui.horizontal(activity);
            if(DownloadManager.DONE.equals(j.status))buttons.addView(Ui.button(activity,"Read offline",true,v->{
                MangaEntry manga=new MangaEntry(j.source,j.manga,j.title,j.cover);
                ReaderSession.set(j.source,j.manga,DownloadManager.get().offlineChapters(j.source,j.manga));activity.openReader(manga,j.chapter,-1);
            }));
            else if(DownloadManager.FAILED.equals(j.status)||DownloadManager.PAUSED.equals(j.status))buttons.addView(Ui.button(activity,"Retry / resume",true,v->DownloadManager.get().retry(j.id)));
            buttons.addView(Ui.button(activity,"Remove",false,v->Ui.confirm(activity,"Remove download",DownloadManager.DONE.equals(j.status)?"Delete this chapter ZIP from its download folder?":"Remove this chapter from the queue?","Remove",()->DownloadManager.get().remove(j.id))));card.addView(buttons);
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT);lp.bottomMargin=Ui.dp(activity,10);queue.addView(card,lp);
        }
    }
    @Override public void onResume(){if(queue!=null){DownloadManager.get().addListener(listener);refresh();}}
    @Override public void onDestroy(){DownloadManager.get().removeListener(listener);super.onDestroy();}
}
