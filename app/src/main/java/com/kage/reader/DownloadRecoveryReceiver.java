package com.kage.reader;

import android.app.*;
import android.content.*;
import android.os.Build;
import com.kage.reader.core.DownloadManager;

/** Android 15-safe reboot recovery: prompt the user, never launch dataSync work directly from boot. */
public final class DownloadRecoveryReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context,Intent intent){
        if(!Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction()))return;
        final PendingResult pending=goAsync();new Thread(()->{
            try{
                DownloadManager manager=DownloadManager.get();long until=System.currentTimeMillis()+5000;while(!manager.isReady()&&System.currentTimeMillis()<until)Thread.sleep(20);
                boolean unfinished=false;for(DownloadManager.Batch batch:manager.batches())if(!DownloadManager.DONE.equals(batch.status)&&!DownloadManager.CANCELLED.equals(batch.status))unfinished=true;
                if(!unfinished||!com.kage.reader.core.AppNotifications.allowed(context,com.kage.reader.core.AppNotifications.DOWNLOADS))return;
                if(Build.VERSION.SDK_INT>=33&&context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED)return;
                NotificationManager notifications=(NotificationManager)context.getSystemService(Context.NOTIFICATION_SERVICE);String channel="download_recovery";
                if(Build.VERSION.SDK_INT>=26)notifications.createNotificationChannel(new NotificationChannel(channel,"Download recovery",NotificationManager.IMPORTANCE_DEFAULT));
                Notification.Builder builder=Build.VERSION.SDK_INT>=26?new Notification.Builder(context,channel):new Notification.Builder(context);
                PendingIntent open=PendingIntent.getActivity(context,44,new Intent(context,MainActivity.class).putExtra("open_downloads",true),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
                notifications.notify(74,builder.setSmallIcon(android.R.drawable.stat_sys_download).setContentTitle("Yomi · Unfinished downloads restored").setContentText("Completed chapters are safe. Open Downloads to resume.").setContentIntent(open).setAutoCancel(true).build());
            }catch(Exception e){android.util.Log.w("YomiDownloads","Recovery notification unavailable",e);}finally{pending.finish();}
        },"yomi-download-recovery").start();
    }
}
