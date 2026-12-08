package com.kage.reader;
import android.app.job.*;
import android.os.*;
import java.util.concurrent.atomic.AtomicBoolean;
import com.kage.reader.core.SourceAutoUpdater;
/** Android schedules periodic checks after network/idle constraints; stops never queue more updates. */
public final class SourceUpdateJobService extends JobService {
 private AtomicBoolean stop;
 @Override public boolean onStartJob(JobParameters params){
  AtomicBoolean token=new AtomicBoolean();stop=token;
  SourceAutoUpdater.request(this,false,token,()->new Handler(Looper.getMainLooper()).post(()->{if(!token.get())jobFinished(params,false);}));return true;
 }
 @Override public boolean onStopJob(JobParameters params){if(stop!=null)stop.set(true);return KageApp.get().browsePrefs().sourceAutoUpdate();}
}
