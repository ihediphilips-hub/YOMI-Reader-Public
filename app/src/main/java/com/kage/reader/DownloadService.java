package com.kage.reader;

import android.app.*;
import android.content.Intent;
import android.os.*;
import com.kage.reader.core.DownloadManager;
import java.util.*;
import java.util.concurrent.*;

/** Existing foreground service coordinates bounded manga lanes, notifications and screen-off work. */
public final class DownloadService extends Service {
    private static final String CHANNEL="chapter_downloads",RESULTS="chapter_download_results";
    private final ExecutorService worker=Executors.newSingleThreadExecutor();private boolean running;private volatile boolean destroyed;private boolean callbackRegistered;private long lastUpdate;private PowerManager.WakeLock wake;private android.net.ConnectivityManager connectivity;
    private final android.net.ConnectivityManager.NetworkCallback networkCallback=new android.net.ConnectivityManager.NetworkCallback(){
        @Override public void onLost(android.net.Network network){if(!destroyed)DownloadManager.get().connectivityChanged();}
        @Override public void onCapabilitiesChanged(android.net.Network network,android.net.NetworkCapabilities caps){if(!destroyed)DownloadManager.get().connectivityChanged();}
    };
    @Override public void onCreate(){super.onCreate();connectivity=(android.net.ConnectivityManager)getSystemService(CONNECTIVITY_SERVICE);if(connectivity!=null)try{connectivity.registerNetworkCallback(new android.net.NetworkRequest.Builder().addCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET).build(),networkCallback);callbackRegistered=true;}catch(SecurityException|IllegalArgumentException unavailable){}if(Build.VERSION.SDK_INT>=26){NotificationManager manager=getSystemService(NotificationManager.class);manager.createNotificationChannel(new NotificationChannel(CHANNEL,"Chapter downloads",NotificationManager.IMPORTANCE_LOW));manager.createNotificationChannel(new NotificationChannel(RESULTS,"Download results",NotificationManager.IMPORTANCE_DEFAULT));}}
    private PendingIntent open(){return PendingIntent.getActivity(this,41,new Intent(this,MainActivity.class).putExtra("open_downloads",true),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);}
    private PendingIntent action(String action,int code){return PendingIntent.getService(this,code,new Intent(this,DownloadService.class).setAction(action),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);}
    private Notification notification(){
        List<DownloadManager.Batch> batches=DownloadManager.get().batches();List<String> lines=new ArrayList<>();int completed=0,total=0;String title="Downloads";
        for(DownloadManager.Batch b:batches)if(DownloadManager.RUNNING.equals(b.status)||DownloadManager.QUEUED.equals(b.status)){completed+=b.completed;total+=b.total;lines.add(b.title+" · "+(b.current.isEmpty()?b.status:b.current+" · "+b.pages+"/"+b.pageTotal+" pages"));if(title.equals("Downloads"))title=b.title;}
        String wait=DownloadManager.get().networkWait();String text=wait.isEmpty()?completed+" of "+total+" chapters completed":wait;
        Notification.Builder builder=Build.VERSION.SDK_INT>=26?new Notification.Builder(this,CHANNEL):new Notification.Builder(this);
        builder.setSmallIcon(android.R.drawable.stat_sys_download).setContentTitle("Yomi · "+title).setContentText(text).setContentIntent(open()).setOngoing(true).setOnlyAlertOnce(true).setProgress(total,completed,total==0)
            .addAction(android.R.drawable.ic_media_pause,"Pause all",action("pause",42));
        Notification.InboxStyle style=new Notification.InboxStyle();for(String line:lines)style.addLine(line);builder.setStyle(style);return builder.build();
    }
    private void result(){
        List<DownloadManager.Batch> batches=DownloadManager.get().batches();int done=0,failed=0;for(DownloadManager.Batch b:batches){if(DownloadManager.DONE.equals(b.status))done++;for(DownloadManager.Job j:b.chapters)if(DownloadManager.FAILED.equals(j.status))failed++;}
        boolean paused=false;for(DownloadManager.Batch b:batches)if(DownloadManager.PAUSED.equals(b.status))paused=true;
        Notification.Builder builder=Build.VERSION.SDK_INT>=26?new Notification.Builder(this,RESULTS):new Notification.Builder(this);
        builder.setSmallIcon(android.R.drawable.stat_sys_download_done).setContentTitle(failed>0?"Yomi · Some chapters failed":paused?"Yomi · Downloads paused":"Yomi · Downloads complete").setContentText(failed>0?failed+" failed chapter(s). Open Downloads to retry individually.":paused?"Completed archives are safe. Resume unfinished manga when ready.":done+" manga available offline.").setContentIntent(open()).setAutoCancel(true);
        if(paused)builder.addAction(android.R.drawable.ic_media_play,"Resume all",action("resume",43));
        notifySafely(72,builder.build());
    }
    private void notifySafely(int id,Notification notification){
        if(destroyed||!com.kage.reader.core.AppNotifications.allowed(this,com.kage.reader.core.AppNotifications.DOWNLOADS))return;
        NotificationManager manager=getSystemService(NotificationManager.class);
        if(manager!=null)try{manager.notify(id,notification);}catch(SecurityException denied){}
    }
    private void releaseWake(){if(wake!=null&&wake.isHeld())try{wake.release();}catch(RuntimeException alreadyReleased){}}
    @Override public int onStartCommand(Intent intent,int flags,int startId){
        if(destroyed||worker.isShutdown())return START_NOT_STICKY;
        if(intent!=null&&"pause".equals(intent.getAction())){DownloadManager.get().pauseAll();if(!running){result();stopSelf();}return START_NOT_STICKY;}
        try{startForeground(71,com.kage.reader.core.AppNotifications.requiredService(this,com.kage.reader.core.AppNotifications.DOWNLOADS,notification()));}catch(SecurityException|IllegalStateException denied){DownloadManager.get().pauseAll();stopSelf();return START_NOT_STICKY;}
        if(intent!=null&&"resume".equals(intent.getAction())){DownloadManager.get().resumeAll();return START_NOT_STICKY;}
        if(!running){running=true;wake=((PowerManager)getSystemService(POWER_SERVICE)).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"Yomi:chapterDownloads");try{wake.acquire(6*60*60*1000L);}catch(SecurityException denied){wake=null;}
            try{worker.execute(()->{try{DownloadManager.get().drain((name,pages,total)->{long now=SystemClock.elapsedRealtime();if(now-lastUpdate<750)return;lastUpdate=now;if(!destroyed)notifySafely(71,notification());});}
                catch(InterruptedException e){Thread.currentThread().interrupt();}
                finally{new Handler(Looper.getMainLooper()).post(()->{running=false;releaseWake();if(destroyed)return;
                    if(!DownloadManager.get().isStopping()&&DownloadManager.get().hasQueued())onStartCommand(new Intent(),0,0);
                    else{stopForeground(true);result();stopSelf();}
                });}
            });}catch(RejectedExecutionException shuttingDown){running=false;releaseWake();stopSelf();}
        }
        return START_NOT_STICKY;
    }
    @Override public void onDestroy(){destroyed=true;try{if(callbackRegistered&&connectivity!=null)connectivity.unregisterNetworkCallback(networkCallback);}catch(IllegalArgumentException ignored){}callbackRegistered=false;DownloadManager.get().stop();worker.shutdownNow();releaseWake();super.onDestroy();}
    @Override public void onTimeout(int startId,int type){DownloadManager.get().pauseAll();stopForeground(true);result();stopSelf();}
    @Override public IBinder onBind(Intent intent){return null;}
}
