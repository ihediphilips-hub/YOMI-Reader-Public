package com.kage.reader.ui;
import android.view.*;import android.widget.*;
import com.kage.reader.*;import com.kage.reader.core.*;
/** One settings destination for all phone notifications; Android service obligations are explicit. */
public final class NotificationSettingsScreen extends Screen{
 private LinearLayout body;
 public NotificationSettingsScreen(MainActivity a){super(a);}
 @Override protected View build(){LinearLayout page=Ui.vertical(activity);page.setBackgroundColor(Ui.BG);page.addView(Ui.topBar(activity,"Notifications",()->activity.pop()));ScrollView scroll=new ScrollView(activity);body=Ui.vertical(activity);scroll.addView(body);page.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));render();return page;}
 @Override public void onResume(){if(body!=null)render();}
 private void render(){
  body.removeAllViews();body.addView(BrowseUi.sectionHeader(activity,"Phone notifications"));
  toggle("All notifications","Master control for optional Yomi notifications","enabled");
  toggle("Favourite updates","New chapters in favourites; checks in-app and approximately hourly in the background",AppNotifications.FAVOURITES);
  toggle("Downloads","Download progress, completed/failed chapters and recovery",AppNotifications.DOWNLOADS);
  toggle("Plugin updates","Checking, one-at-a-time queue progress and update results",AppNotifications.PLUGINS);
  toggle("Other notifications","Other optional Yomi alerts",AppNotifications.OTHER);
  String system=AppNotifications.systemAllowed(activity)?"Phone notifications are allowed":"Phone notifications are blocked. Allow them to see updates outside Yomi.";
  action("Phone notification permission",system,()->{if(android.os.Build.VERSION.SDK_INT>=33&&!AppNotifications.systemAllowed(activity))AppNotifications.requestPermission(activity);else AppNotifications.openSystem(activity);});
  action("Android notification settings","Manage notification channels, sound and visibility",()->AppNotifications.openSystem(activity));
  TextView note=Ui.text(activity,"Android requires a background-service notification while downloads or a user-started plugin update queue are running, even when optional alerts are off. Android may delay periodic checks.",13,Ui.TEXT2,false);note.setPadding(Ui.dp(activity,24),Ui.dp(activity,12),Ui.dp(activity,24),Ui.dp(activity,12));body.addView(note);
  body.addView(BrowseUi.sectionHeader(activity,"Plugin auto-update"));body.addView(SettingsHomeScreen.sourceAutoUpdateRow(activity));
  action("Last update status",AppNotifications.pluginStatus(activity),()->render());
  action("Check now","Replace built-in sources with matching trusted plugins and update installed plugins in order",()->{if(!KageApp.get().browsePrefs().sourceAutoUpdate()||!KageApp.get().browsePrefs().autoReplaceBuiltins()){Ui.notice(activity,"Enable Source auto update first");return;}AppNotifications.requestPermission(activity);SourceAutoUpdater.startNow(activity);render();});
 }
 private void toggle(String title,String hint,String key){LinearLayout row=row(title,hint);Switch control=Ui.toggle(activity,AppNotifications.selected(activity,key),(button,on)->{AppNotifications.set(activity,key,on);if(on)AppNotifications.requestPermission(activity);});row.addView(control);row.setTag(title);row.setOnClickListener(v->control.toggle());body.addView(row);}
 private LinearLayout row(String title,String hint){LinearLayout row=Ui.horizontal(activity);row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(Ui.dp(activity,24),Ui.dp(activity,12),Ui.dp(activity,24),Ui.dp(activity,12));row.setMinimumHeight(Ui.dp(activity,80));row.setBackground(Ui.interactive(activity,0,0));LinearLayout text=Ui.vertical(activity);text.addView(Ui.text(activity,title,16,Ui.TEXT,false));TextView sub=Ui.text(activity,hint,13,Ui.TEXT2,false);sub.setPadding(0,Ui.dp(activity,4),Ui.dp(activity,12),0);text.addView(sub);row.addView(text,new LinearLayout.LayoutParams(0,-2,1));return row;}
 private void action(String title,String hint,Runnable click){LinearLayout row=row(title,hint);row.setTag(title);row.setOnClickListener(v->click.run());body.addView(row);}
}
