package com.kage.reader.ui;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.graphics.drawable.GradientDrawable;
import android.widget.*;
import com.kage.reader.MainActivity;
import com.kage.reader.core.Async;
import com.kage.reader.core.PluginManager;
import com.kage.reader.sources.repo.PluginEntry;

/** One reference-style details page for download taps and installed-source long presses. */
public final class PluginDetailsScreen extends Screen {
    private final String pluginId;
    private final PluginEntry offered;
    private LinearLayout content;
    private boolean busy;
    public PluginDetailsScreen(MainActivity activity,String pluginId){super(activity);this.pluginId=pluginId;this.offered=null;}
    public PluginDetailsScreen(MainActivity activity,PluginEntry offered){super(activity);this.pluginId=offered.id;this.offered=offered;}
    @Override protected View build(){
        LinearLayout page=Ui.vertical(activity);page.setBackgroundColor(Ui.BG);
        page.addView(Ui.topBar(activity,"Plugin details",()->activity.pop()));
        ScrollView scroll=new ScrollView(activity);scroll.setFillViewport(false);
        content=Ui.vertical(activity);content.setGravity(Gravity.CENTER_HORIZONTAL);
        content.setPadding(Ui.dp(activity,24),Ui.dp(activity,24),Ui.dp(activity,24),Ui.dp(activity,32));
        scroll.addView(content);page.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));render();return page;
    }
    @Override public void onResume(){if(content!=null&&!busy)render();}
    private void render(){
        content.removeAllViews();PluginManager pm=PluginManager.get();PluginEntry installed=pm.installedEntry(pluginId);
        PluginEntry e=installed!=null?installed:offered;
        if(e==null){content.addView(BrowseUi.message(activity,"Plugin not installed."));return;}
        android.widget.FrameLayout logo=BrowseUi.logo(activity,e.sourceId(),e.name,null,e.baseUrl(),96);
        ImageView image=(ImageView)logo.getChildAt(1);TextView placeholder=(TextView)logo.getChildAt(0);
        com.kage.reader.KageApp.get().images().bindPluginLogo(image,placeholder,e.sourceId(),e.name,e.iconUrl,e.baseUrl(),true,96);content.addView(logo);
        TextView title=Ui.text(activity,e.name,22,Ui.TEXT,false);title.setGravity(Gravity.CENTER);title.setPadding(0,Ui.dp(activity,16),0,Ui.dp(activity,2));content.addView(title);
        TextView identifier=Ui.text(activity,e.sourceId(),14,Ui.TEXT2,false);identifier.setGravity(Gravity.CENTER);content.addView(identifier);
        LinearLayout facts=Ui.horizontal(activity);facts.setPadding(0,Ui.dp(activity,28),0,Ui.dp(activity,28));
        facts.addView(fact(e.version,"Version"),new LinearLayout.LayoutParams(0,-2,1));facts.addView(fact(BrowseUi.languageName(e.lang),"Language"),new LinearLayout.LayoutParams(0,-2,1));content.addView(facts,new LinearLayout.LayoutParams(-1,-2));
        PluginEntry newer=installed==null?null:pm.updateFor(installed.id);
        boolean needsReinstall=installed!=null&&pm.loadError(installed.sourceId())!=null;
        PluginEntry target=newer!=null?newer:e;
        if(newer!=null){TextView update=action("Update",true,v->install(target));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,Ui.dp(activity,48));lp.bottomMargin=Ui.dp(activity,12);content.addView(update,lp);}
        LinearLayout buttons=Ui.horizontal(activity);
        String label=busy?"Installing…":installed==null?(pm.builtInFor(e)!=null?"Update":"Install"):needsReinstall?"Reinstall":"Uninstall";
        TextView primary=action(label,false,v->{if(installed==null||needsReinstall)install(target);else uninstall(installed);});primary.setEnabled(!busy);
        LinearLayout.LayoutParams left=new LinearLayout.LayoutParams(0,Ui.dp(activity,48),1);left.rightMargin=Ui.dp(activity,12);buttons.addView(primary,left);
        buttons.addView(action("Website",true,v->BrowseUi.openWebsite(activity,e.site)),new LinearLayout.LayoutParams(0,Ui.dp(activity,48),1));
        content.addView(buttons,new LinearLayout.LayoutParams(-1,-2));
    }
    private View fact(String value,String label){LinearLayout col=Ui.vertical(activity);col.setGravity(Gravity.CENTER_HORIZONTAL);col.addView(Ui.text(activity,value,16,Ui.TEXT,false));col.addView(Ui.text(activity,label,13,Ui.TEXT2,false));return col;}
    private TextView action(String label,boolean filled,View.OnClickListener click){
        TextView button=Ui.text(activity,label,14,filled?0xFF13354A:Ui.TEXT,false);button.setGravity(Gravity.CENTER);button.setMinHeight(Ui.dp(activity,48));
        GradientDrawable face=Ui.round(activity,filled?0xFFB8DDF5:0x00000000,28);if(!filled)face.setStroke(Ui.dp(activity,1),Ui.TEXT2);
        button.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(((Ui.TEXT&0x00FFFFFF)|0x1C000000)),face,null));button.setOnClickListener(click);button.setEnabled(!busy);return button;
    }
    private void install(PluginEntry e){if(busy)return;String action=PluginManager.get().builtInFor(e)!=null||PluginManager.get().installedEntry(e.id)!=null?"Update":"Install";if(e.isExtension())Ui.confirm(activity,action+" plugin","Plugins run inside Yomi and can access app data. Trust this repository?",action,()->installConfirmed(e));else installConfirmed(e);}
    private void installConfirmed(PluginEntry e){
        boolean update=PluginManager.get().builtInFor(e)!=null||PluginManager.get().installedEntry(e.id)!=null;
        busy=true;render();Async.run(()->{PluginManager.get().install(e);return true;},(ok,error)->{
            busy=false;
            Ui.notice(activity,error==null?e.name+(update?" updated":" installed"):"Install failed. "+error.getMessage());
            if(usable())render();
        });
    }
    private void uninstall(PluginEntry e){Ui.confirm(activity,"Uninstall plugin","Remove this plugin? Library, history and progress are kept.","Uninstall",()->{
        busy=true;Async.run(()->{PluginManager.get().uninstall(e.id);return true;},(ok,error)->{busy=false;if(!usable())return;if(error==null){Ui.notice(activity,"Plugin removed.");activity.pop();}else{Ui.notice(activity,"Could not remove plugin.");render();}});
    });}
}
