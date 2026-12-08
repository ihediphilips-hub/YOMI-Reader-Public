package com.kage.reader.core;
import android.app.job.*;
import android.content.*;
import android.net.*;
import com.kage.reader.KageApp;
import com.kage.reader.SourceUpdateJobService;
import com.kage.reader.sources.repo.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
/** Background source updates: bounded single lane, no work on UI thread, no new untrusted installs. */
public final class SourceAutoUpdater {
 private static final int JOB=72201;
 private static final long INTERVAL=6L*60*60*1000;
 private static volatile boolean scrolling;
 private static final AtomicBoolean running=new AtomicBoolean();
 private static final ExecutorService lane=Executors.newSingleThreadExecutor(r->{Thread t=new Thread(r,"yomi-source-updates");t.setPriority(Thread.MIN_PRIORITY);return t;});
 private SourceAutoUpdater(){}
 public static void setScrolling(boolean value){scrolling=value;}
 public static void configure(Context c,boolean enabled){
  JobScheduler scheduler=c.getSystemService(JobScheduler.class);
  if(scheduler!=null){scheduler.cancel(JOB);scheduler.cancel(72305);if(enabled){schedule(c);scheduler.schedule(new JobInfo.Builder(72305,new ComponentName(c,SourceUpdateJobService.class)).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setMinimumLatency(10000).build());}}
  if(enabled)startNow(c);
  else AppNotifications.pluginStatus(c,"Auto-update is off. Any update already committing will finish safely.",0,0,false);
 }
 public static void startNow(Context c){
  if(!KageApp.get().browsePrefs().sourceAutoUpdate())return;
  AppNotifications.pluginStatus(c,"Checking repositories · plugins update one after another",0,0,true);
  try{c.startForegroundService(new Intent(c,com.kage.reader.SourceUpdateService.class));}
  catch(RuntimeException unavailable){AppNotifications.pluginStatus(c,"Could not start background updates. Open Yomi and try Check now.",0,0,false);}
 }
 public static void schedule(Context c){
  if(!KageApp.get().browsePrefs().sourceAutoUpdate())return;
  JobScheduler scheduler=c.getSystemService(JobScheduler.class);
  if(scheduler!=null && scheduler.getPendingJob(JOB)==null)scheduler.schedule(new JobInfo.Builder(JOB,new ComponentName(c,SourceUpdateJobService.class)).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPersisted(true).setPeriodic(INTERVAL).build());
 }
 public static void request(Context c,boolean force,AtomicBoolean stop,Runnable finished){
  Context app=c.getApplicationContext();
  if(!running.compareAndSet(false,true)){if(finished!=null)finished.run();return;}
  lane.execute(()->{
   android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);
   int updated=0,failed=0;
   try{
    if(!KageApp.get().browsePrefs().sourceAutoUpdate()||stop.get())return;
    SharedPreferences sp=app.getSharedPreferences("yomi_source_updates",Context.MODE_PRIVATE);
    if(!force&&System.currentTimeMillis()-sp.getLong("last_attempt",0)<INTERVAL)return;
    ConnectivityManager net=app.getSystemService(ConnectivityManager.class);
    NetworkCapabilities capabilities=net==null?null:net.getNetworkCapabilities(net.getActiveNetwork());
    if(capabilities==null||!capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)){
     AppNotifications.pluginStatus(app,"Waiting for internet · updates will be checked when connected",0,0,false);return;}
    AppNotifications.pluginStatus(app,"Checking enabled repositories · updates run one at a time",0,0,true);
    PluginManager pm=KageApp.get().plugins();
    // Built-in replacements also work when no plugin has been installed yet.
    if(!waitIdle(stop))return;
    sp.edit().putLong("last_attempt",System.currentTimeMillis()).apply();
    pm.loadCached();pm.refreshAll();
    java.util.List<PluginEntry> plan=pm.autoUpdatePlan();
    int attempted=0,total=plan.size();boolean stopped=false;
    java.util.List<String> errors=new java.util.ArrayList<>();
    for(PluginEntry offer:plan){
     if(!waitIdle(stop)){stopped=true;break;}
     // installAutoUpdate rechecks installed updates or approved native replacements.
     AppNotifications.pluginStatus(app,"Updating "+(attempted+1)+" of "+total+": "+offer.name+" · "+(total-attempted-1)+" queued",attempted,total,true);
     try{if(pm.installAutoUpdate(offer))updated++;}catch(Exception|LinkageError error){failed++;errors.add(offer.name);android.util.Log.w("YomiSourceUpdates","Update failed; previous provider kept",error);}
     attempted++;
    }
    int repositoryErrors=0;for(com.kage.reader.sources.repo.RepositoryStore.Repo repo:pm.repositories()){
     PluginManager.RepoState state=pm.state(repo.url);if(repo.enabled&&state!=null&&state.error!=null)repositoryErrors++;
    }
    String result=stopped?"Queue stopped · "+updated+" plugin(s) updated":total==0?"No matching source updates available in enabled repositories":updated+" of "+total+" plugin(s) updated";
    if(failed>0)result+=" · failed: "+android.text.TextUtils.join(", ",errors)+". Previous versions kept.";
    if(repositoryErrors>0)result+=" · "+repositoryErrors+" repository check(s) failed; retry later.";
    AppNotifications.pluginStatus(app,result,total,total,false);

   }catch(Exception error){android.util.Log.w("YomiSourceUpdates","Background check failed",error);AppNotifications.pluginStatus(app,"Update check failed. Previous plugins kept; try Check now.",0,0,false);}
   finally{if(stop.get()||!KageApp.get().browsePrefs().sourceAutoUpdate())AppNotifications.pluginStatus(app,"Update queue stopped. Installed plugins are kept.",0,0,false);running.set(false);if(finished!=null)finished.run();}
  });
 }
 private static boolean waitIdle(AtomicBoolean stop)throws InterruptedException{
  while(scrolling){if(stop.get()||!KageApp.get().browsePrefs().sourceAutoUpdate())return false;Thread.sleep(250);}
  return !stop.get()&&KageApp.get().browsePrefs().sourceAutoUpdate();
 }
}
