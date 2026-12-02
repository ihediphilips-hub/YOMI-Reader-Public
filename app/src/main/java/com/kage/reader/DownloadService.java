package com.kage.reader;

import android.app.*;
import android.content.Intent;
import android.os.*;
import com.kage.reader.core.DownloadManager;
import java.util.concurrent.*;

/** Foreground chapter downloads survive screen changes; restored queues wait for user resume. */
public final class DownloadService extends Service {
    private static final String CHANNEL="chapter_downloads";
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private boolean running;
    private long lastUpdate;
    @Override public void onCreate(){super.onCreate();if(Build.VERSION.SDK_INT>=26){NotificationChannel c=new NotificationChannel(CHANNEL,"Chapter downloads",NotificationManager.IMPORTANCE_LOW);getSystemService(NotificationManager.class).createNotificationChannel(c);}}
    private Notification notification(String name,int pages,int total){
        Intent open=new Intent(this,MainActivity.class).putExtra("open_downloads",true);
        int flags=PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE;
        PendingIntent content=PendingIntent.getActivity(this,41,open,flags);
        Intent pause=new Intent(this,DownloadService.class).setAction("pause");
        Notification.Builder b=Build.VERSION.SDK_INT>=26?new Notification.Builder(this,CHANNEL):new Notification.Builder(this);
        b.setSmallIcon(android.R.drawable.stat_sys_download).setContentTitle("Yomi · "+name)
                .setContentText(total>0?pages+" / "+total+" pages":"Preparing chapter ZIPs")
                .setContentIntent(content).setOngoing(true).setOnlyAlertOnce(true).setProgress(total,pages,total<=0)
                .addAction(android.R.drawable.ic_media_pause,"Pause",PendingIntent.getService(this,42,pause,flags));
        return b.build();
    }
    @Override public int onStartCommand(Intent intent,int flags,int startId){
        if(intent!=null && "pause".equals(intent.getAction())){DownloadManager.get().pauseAll();stopSelf();return START_NOT_STICKY;}
        startForeground(71,notification("Downloads",0,0));
        if(!running){running=true;worker.execute(()->{
            try{DownloadManager.get().drain((name,pages,total)->{
                long now=SystemClock.elapsedRealtime();if(pages<total && now-lastUpdate<500)return;lastUpdate=now;
                getSystemService(NotificationManager.class).notify(71,notification(name,pages,total));
            });}catch(InterruptedException e){Thread.currentThread().interrupt();}
            finally{new Handler(Looper.getMainLooper()).post(()->{
                running=false;
                if(!DownloadManager.get().isStopping() && DownloadManager.get().hasQueued())onStartCommand(new Intent(),0,0);
                else {stopForeground(true);stopSelf();}
            });}
        });}
        return START_NOT_STICKY;
    }
    @Override public void onDestroy(){DownloadManager.get().stop();worker.shutdownNow();super.onDestroy();}
    @Override public void onTimeout(int startId,int fgsType){DownloadManager.get().pauseAll();stopForeground(true);stopSelf();}
    @Override public IBinder onBind(Intent intent){return null;}
}
