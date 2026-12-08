package com.kage.reader;
import android.app.*;import android.content.*;import android.os.*;
import java.util.concurrent.atomic.AtomicBoolean;
import com.kage.reader.core.*;
/** User-initiated queue survives leaving the screen; mandatory foreground notification respects Android. */
public final class SourceUpdateService extends Service{
 private final AtomicBoolean stop=new AtomicBoolean();private boolean started;
 @Override public int onStartCommand(Intent i,int flags,int startId){
  if(started)return START_NOT_STICKY;started=true;
  Notification initial=AppNotifications.builder(this,AppNotifications.PLUGINS).setContentTitle("Yomi · Auto-updating plugins").setContentText("Checking repositories · updates run one at a time").setProgress(0,0,true).setOngoing(true).build();
  try{startForeground(AppNotifications.PLUGIN_ID,AppNotifications.requiredService(this,AppNotifications.PLUGINS,initial));}
  catch(SecurityException|IllegalStateException error){stopSelf();return START_NOT_STICKY;}
  SourceAutoUpdater.request(this,true,stop,()->new Handler(Looper.getMainLooper()).post(()->{stopForeground(STOP_FOREGROUND_REMOVE);AppNotifications.pluginStatus(this,AppNotifications.pluginStatus(this),0,0,false);stopSelf();}));return START_NOT_STICKY;
 }
 @Override public void onDestroy(){stop.set(true);super.onDestroy();}
 @Override public void onTimeout(int startId,int type){stop.set(true);stopForeground(STOP_FOREGROUND_REMOVE);stopSelf();}
 @Override public IBinder onBind(Intent i){return null;}
}
