package com.kage.reader.core;
import android.app.*;
import android.content.*;
import android.os.Build;
import android.provider.Settings;
import com.kage.reader.*;
/** All optional phone notifications pass through the same persistent master/category switches. */
public final class AppNotifications {
 public static final String DOWNLOADS="downloads",FAVOURITES="favourites",PLUGINS="plugins",OTHER="other";
 public static final int PLUGIN_ID=72301,FAVOURITE_ID=72302;
 private AppNotifications(){}
 private static SharedPreferences prefs(Context c){return c.getSharedPreferences("yomi_notifications",0);}
 public static boolean selected(Context c,String kind){return prefs(c).getBoolean(kind,true);}
 public static boolean allowed(Context c,String kind){return NotificationPolicy.optional(selected(c,"enabled"),selected(c,kind));}
 public static boolean systemAllowed(Context c){return c.getSystemService(NotificationManager.class).areNotificationsEnabled()&&(Build.VERSION.SDK_INT<33||c.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)==android.content.pm.PackageManager.PERMISSION_GRANTED);}
 public static void set(Context c,String kind,boolean value){
  prefs(c).edit().putBoolean(kind,value).apply();NotificationManager manager=c.getSystemService(NotificationManager.class);
  if(!value){if(kind.equals("enabled"))manager.cancelAll();else if(kind.equals(PLUGINS))manager.cancel(PLUGIN_ID);else if(kind.equals(FAVOURITES))manager.cancel(FAVOURITE_ID);else if(kind.equals(DOWNLOADS)){manager.cancel(72);manager.cancel(74);}}
  FavouriteUpdateJobService.configure(c);
 }
 public static String channel(String kind){return "yomi_"+kind;}
 public static Notification.Builder builder(Context c,String kind){
  NotificationManager manager=c.getSystemService(NotificationManager.class);
  String name=kind.equals(PLUGINS)?"Plugin auto-updates":kind.equals(FAVOURITES)?"Favourite chapter updates":kind.equals(DOWNLOADS)?"Downloads":"Other Yomi notifications";
  manager.createNotificationChannel(new NotificationChannel(channel(kind),name,kind.equals(PLUGINS)?NotificationManager.IMPORTANCE_LOW:NotificationManager.IMPORTANCE_DEFAULT));
  Intent intent=new Intent(c,MainActivity.class).putExtra("notification_destination",kind);
  PendingIntent open=PendingIntent.getActivity(c,kind.hashCode(),intent,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
  return new Notification.Builder(c,channel(kind)).setSmallIcon(android.R.drawable.stat_sys_download).setContentIntent(open).setOnlyAlertOnce(true).setColor(com.kage.reader.ui.Ui.ACCENT);
 }
 public static void post(Context c,String kind,int id,Notification n){if(!allowed(c,kind)||!systemAllowed(c))return;try{c.getSystemService(NotificationManager.class).notify(id,n);}catch(SecurityException ignored){}}
 public static void requestPermission(Activity a){if(Build.VERSION.SDK_INT>=33&&a.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED)a.requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},723);}
 public static void openSystem(Activity a){a.startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,a.getPackageName()));}
 public static void pluginStatus(Context c,String status,int done,int total,boolean working){
  prefs(c).edit().putString("plugin_status",status).putLong("plugin_status_time",System.currentTimeMillis()).apply();
  Notification.Builder b=builder(c,PLUGINS).setContentTitle(working?"Yomi · Auto-updating plugins":"Yomi · Plugin updates").setContentText(status).setStyle(new Notification.BigTextStyle().bigText(status)).setOngoing(working).setAutoCancel(!working);
  if(working)b.setProgress(total,done,total==0);
  post(c,PLUGINS,PLUGIN_ID,b.build());
 }
 public static String pluginStatus(Context c){return prefs(c).getString("plugin_status","Not checked yet");}
 public static Notification requiredService(Context c,String kind,Notification detailed){
  if(allowed(c,kind))return detailed;
  c.getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel("yomi_background_required","Required background services",NotificationManager.IMPORTANCE_MIN));
  return new Notification.Builder(c,"yomi_background_required").setSmallIcon(android.R.drawable.stat_sys_download).setContentTitle("Yomi is running a background task").setOngoing(true).setOnlyAlertOnce(true).build();
 }
}
