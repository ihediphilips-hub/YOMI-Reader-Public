package com.kage.reader;
import android.app.job.*;import android.content.*;import android.os.*;
import com.kage.reader.core.*;
public final class FavouriteUpdateJobService extends JobService{
 private boolean stopped;
 public static void configure(Context c){JobScheduler scheduler=c.getSystemService(JobScheduler.class);if(scheduler==null)return;
  if(!AppNotifications.allowed(c,AppNotifications.FAVOURITES)){scheduler.cancel(72304);return;}
  if(scheduler.getPendingJob(72304)==null)scheduler.schedule(new JobInfo.Builder(72304,new ComponentName(c,FavouriteUpdateJobService.class)).setPersisted(true).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPeriodic(60L*60*1000).build());
 }
 @Override public boolean onStartJob(JobParameters p){stopped=false;UpdateChecker.get().check(true,()->new Handler(Looper.getMainLooper()).post(()->{if(!stopped)jobFinished(p,false);}));return true;}
 @Override public boolean onStopJob(JobParameters p){stopped=true;return false;}
}
