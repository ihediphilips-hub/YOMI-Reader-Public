package com.kage.reader.ui;

import android.app.Dialog;
import android.view.*;
import android.widget.*;
import com.kage.reader.*;
import com.kage.reader.core.*;
import com.kage.reader.sources.*;
import java.util.*;

/** Lazy manga cards with background snapshots; never waits for the queue's storage lock on UI. */
public final class DownloadsScreen extends Screen {
    private ListView list;private BaseAdapter adapter;private TextView emptyText,operationError;
    private DownloadStyle.GlobalControl pauseAll;
    private final List<DownloadManager.Batch> items=new ArrayList<>();
    private final Set<String> expanded=new HashSet<>();
    private final android.os.Handler redraw=new android.os.Handler(android.os.Looper.getMainLooper());
    private boolean loading,dirty,hidden,active;private int generation;private String renderedKey="";
    private final DownloadManager.Listener listener=()->{if(usable())refresh();};
    private static final class State {List<DownloadManager.Batch> batches;boolean hidden,active,ready;String wait,error,key,operationError;}
    public DownloadsScreen(MainActivity activity){super(activity);}
    @Override protected View build(){
        LinearLayout page=Ui.vertical(activity);page.setBackgroundColor(Ui.BG);
        LinearLayout bar=Ui.horizontal(activity);bar.setGravity(Gravity.CENTER_VERTICAL);bar.setPadding(Ui.dp(activity,8),Ui.dp(activity,4),Ui.dp(activity,8),Ui.dp(activity,8));
        bar.addView(Ui.barIcon(activity,IconView.Kind.BACK,v->activity.pop()));
        bar.addView(Ui.text(activity,"Downloads",24,Ui.TEXT,true),new LinearLayout.LayoutParams(0,-2,1));
        pauseAll=new DownloadStyle.GlobalControl(activity);pauseAll.setOnClickListener(v->action(()->{if(active)DownloadManager.get().pauseAll();else DownloadManager.get().resumeAll();}));
        bar.addView(pauseAll,new LinearLayout.LayoutParams(Ui.dp(activity,48),Ui.dp(activity,48)));
        bar.addView(Ui.barIcon(activity,IconView.Kind.MORE,v->menu()));page.addView(bar);
        operationError=Ui.text(activity,"",13,Ui.ERROR,false);operationError.setPadding(Ui.dp(activity,20),0,Ui.dp(activity,20),Ui.dp(activity,12));operationError.setVisibility(View.GONE);page.addView(operationError);
        FrameLayout content=new FrameLayout(activity);page.addView(content,new LinearLayout.LayoutParams(-1,0,1));
        list=new ListView(activity);list.setTag("downloads-lazy-list");list.setDivider(null);list.setSelector(android.R.color.transparent);list.setClipToPadding(false);list.setPadding(Ui.dp(activity,16),0,Ui.dp(activity,16),Ui.dp(activity,24));
        adapter=new BaseAdapter(){public int getCount(){return items.size();}public Object getItem(int i){return items.get(i);}public long getItemId(int i){return i;}
            public View getView(int i,View recycled,ViewGroup parent){return card(items.get(i));}};
        list.setAdapter(adapter);content.addView(list,new FrameLayout.LayoutParams(-1,-1));
        LinearLayout empty=Ui.emptyChibi(activity,"Downloads are empty");emptyText=Ui.text(activity,"Loading…",14,Ui.TEXT2,false);emptyText.setGravity(Gravity.CENTER);empty.addView(emptyText);content.addView(empty,Ui.center());list.setEmptyView(empty);
        DownloadManager.get().addListener(listener);refresh();return page;
    }
    private void action(Runnable action){Async.io(()->{action.run();Async.main(()->{if(usable())refresh();});});}
    private void refresh(){
        if(list==null||!usable())return;if(loading){dirty=true;return;}loading=true;final int gen=generation;
        Async.run(()->{
            DownloadManager manager=DownloadManager.get();State s=new State();s.batches=manager.batches();s.hidden=manager.hideCompletedEnabled();s.ready=manager.isReady();s.wait=manager.networkWait();s.error=manager.restoreError();s.operationError=manager.operationError();
            StringBuilder key=new StringBuilder().append(s.hidden).append(s.ready).append(s.wait).append(s.error);
            for(DownloadManager.Batch b:s.batches){s.active|=DownloadManager.RUNNING.equals(b.status)||DownloadManager.QUEUED.equals(b.status);key.append(b.id).append(b.status).append(b.completed).append(b.bytes);
                for(DownloadManager.Job j:b.chapters)key.append(j.id).append(j.status).append(j.pages).append(j.total).append(j.error);}
            s.key=key.toString();return s;
        },(state,error)->{
            loading=false;if(!usable()||gen!=generation)return;
            if(error!=null){emptyText.setText("Could not load downloads");return;}
            operationError.setText(state.operationError);operationError.setVisibility(state.operationError.isEmpty()?View.GONE:View.VISIBLE);
            hidden=state.hidden;active=state.active;pauseAll.setPaused(!active);
            if(!state.key.equals(renderedKey)){renderedKey=state.key;items.clear();
                for(DownloadManager.Batch b:state.batches)if(!hidden||!DownloadManager.DONE.equals(b.status))items.add(b);
                items.sort((a,b)->Boolean.compare(DownloadManager.DONE.equals(a.status),DownloadManager.DONE.equals(b.status)));
                adapter.notifyDataSetChanged();
            }
            emptyText.setText(!state.ready?"Loading…":!state.error.isEmpty()?state.error:hidden?"No active downloads":"No downloads yet");
            if(dirty){dirty=false;redraw.removeCallbacksAndMessages(null);redraw.postDelayed(this::refresh,250);}
        });
    }
    private void menu(){
        Dialog d=new Dialog(activity);LinearLayout sheet=DownloadStyle.sheet(activity,"Downloads");
        sheet.addView(DownloadStyle.option(activity,IconView.Kind.SETTINGS,"Download settings",null,v->{d.dismiss();settings();}));
        sheet.addView(DownloadStyle.option(activity,IconView.Kind.LIST,hidden?"Show completed":"Hide completed","Saved files are kept",v->{d.dismiss();action(()->{if(hidden)DownloadManager.get().showCompleted();else DownloadManager.get().hideCompleted();});}));
        sheet.addView(DownloadStyle.option(activity,IconView.Kind.REFRESH,"Retry failed",null,v->{d.dismiss();action(()->{for(DownloadManager.Batch b:DownloadManager.get().batches())for(DownloadManager.Job j:b.chapters)if(DownloadManager.FAILED.equals(j.status))DownloadManager.get().retry(j.id);});}));
        sheet.addView(DownloadStyle.option(activity,IconView.Kind.TRASH,"Clear history","Remove completed and cancelled entries; keep all files in Local",v->{d.dismiss();Ui.confirm(activity,"Clear download history?","Saved chapters stay in Local. Active, paused and failed downloads are kept.","Clear",()->action(()->DownloadManager.get().clearHistory()));}));
        DownloadStyle.show(d,sheet);
    }
    private void settings(){
        Dialog d=new Dialog(activity);LinearLayout sheet=DownloadStyle.sheet(activity,"Download settings");
        TextView folder=Ui.text(activity,DownloadStorage.describe(activity,KageApp.get().prefs().downloadTree()),13,Ui.TEXT2,false);folder.setMaxLines(2);folder.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);folder.setPadding(0,0,0,Ui.dp(activity,12));sheet.addView(folder);
        sheet.addView(DownloadStyle.option(activity,IconView.Kind.STORAGE,"Download folder",null,v->DownloadDialog.chooseFolder(activity,()->folder.setText(DownloadStorage.describe(activity,KageApp.get().prefs().downloadTree())))));
        toggle(sheet,"Wi-Fi only",KageApp.get().prefs().downloadWifiOnly(),(button,on)->KageApp.get().prefs().setDownloadWifiOnly(on));
        toggle(sheet,"Mobile data",KageApp.get().prefs().downloadMobile(),(button,on)->KageApp.get().prefs().setDownloadMobile(on));
        toggle(sheet,"Auto resume",KageApp.get().prefs().downloadAutoResume(),(button,on)->KageApp.get().prefs().setDownloadAutoResume(on));
        toggle(sheet,"Start immediately",KageApp.get().prefs().downloadImmediately(),(button,on)->KageApp.get().prefs().setDownloadImmediately(on));
        TextView concurrent=Ui.text(activity,"Parallel manga: "+KageApp.get().prefs().simultaneousManga(),15,Ui.TEXT,false);concurrent.setGravity(Gravity.CENTER_VERTICAL);concurrent.setMinHeight(Ui.dp(activity,52));concurrent.setOnClickListener(v->{
            Dialog picker=new Dialog(activity);LinearLayout choices=DownloadStyle.sheet(activity,"Parallel manga");
            for(int i=1;i<=4;i++){final int n=i;choices.addView(DownloadStyle.option(activity,IconView.Kind.DOWNLOAD,Integer.toString(i),i==2?"Recommended":null,w->{KageApp.get().prefs().setSimultaneousManga(n);concurrent.setText("Parallel manga: "+n);picker.dismiss();}));}DownloadStyle.show(picker,choices);
        });sheet.addView(concurrent);
        TextView storage=Ui.text(activity,"",12,Ui.TEXT2,false);storage.setPadding(0,Ui.dp(activity,8),0,Ui.dp(activity,16));sheet.addView(storage);
        sheet.addView(Ui.button(activity,"Done",true,v->d.dismiss()));DownloadStyle.show(d,sheet);
        String tree=KageApp.get().prefs().downloadTree();Async.run(()->DownloadStorage.available(activity.getApplicationContext(),tree),(bytes,error)->{if(d.isShowing()&&bytes!=null&&bytes>=0)storage.setText(android.text.format.Formatter.formatFileSize(activity,bytes)+" free");});
    }
    private void toggle(LinearLayout sheet,String text,boolean value,CompoundButton.OnCheckedChangeListener change){
        LinearLayout row=Ui.horizontal(activity);row.setGravity(Gravity.CENTER_VERTICAL);row.setMinimumHeight(Ui.dp(activity,56));row.addView(Ui.text(activity,text,15,Ui.TEXT,false),new LinearLayout.LayoutParams(0,-2,1));
        Switch toggle=Ui.toggle(activity,value,change);row.addView(toggle);row.setOnClickListener(v->toggle.toggle());sheet.addView(row);
    }
    private View card(DownloadManager.Batch b){
        LinearLayout wrap=Ui.vertical(activity);wrap.setPadding(0,0,0,Ui.dp(activity,12));
        LinearLayout card=Ui.vertical(activity);card.setPadding(Ui.dp(activity,14),Ui.dp(activity,14),Ui.dp(activity,14),Ui.dp(activity,12));card.setBackground(DownloadStyle.card(activity));wrap.addView(card);
        LinearLayout heading=Ui.horizontal(activity);heading.setGravity(Gravity.CENTER_VERTICAL);
        ImageView cover=new ImageView(activity);cover.setScaleType(ImageView.ScaleType.CENTER_CROP);cover.setBackground(Ui.round(activity,Ui.PANEL_HI,Ui.COVER_RADIUS_DP));cover.setClipToOutline(true);heading.addView(cover,new LinearLayout.LayoutParams(Ui.dp(activity,56),Ui.dp(activity,78)));
        if(b.cover!=null&&!b.cover.isEmpty())KageApp.get().images().load(cover,b.cover,Ui.dp(activity,112),KageApp.get().imageHeaders(b.source),null);
        LinearLayout info=Ui.vertical(activity);info.setPadding(Ui.dp(activity,14),0,0,0);TextView name=Ui.text(activity,b.title,16,Ui.TEXT,true);name.setMaxLines(2);name.setEllipsize(android.text.TextUtils.TruncateAt.END);info.addView(name);
        TextView status=Ui.text(activity,statusLabel(b.status)+" · "+b.completed+"/"+b.total,12,Ui.TEXT2,false);status.setPadding(0,Ui.dp(activity,6),0,0);info.addView(status);heading.addView(info,new LinearLayout.LayoutParams(0,-2,1));
        boolean open=expanded.contains(b.id);IconView expand=Ui.barIcon(activity,open?IconView.Kind.CHEVRON_UP:IconView.Kind.CHEVRON_DOWN,v->{if(open)expanded.remove(b.id);else expanded.add(b.id);adapter.notifyDataSetChanged();});expand.setContentDescription(open?"Hide chapters":"Show chapters");heading.addView(expand);heading.addView(Ui.barIcon(activity,IconView.Kind.MORE,v->cardOptions(b)));card.addView(heading);
        ProgressBar progress=new ProgressBar(activity,null,android.R.attr.progressBarStyleHorizontal);progress.setMax(1000);progress.setProgress((int)(b.percent*10));progress.setProgressTintList(android.content.res.ColorStateList.valueOf(Ui.CONTROL));progress.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(Ui.DIVIDER));LinearLayout.LayoutParams pp=new LinearLayout.LayoutParams(-1,Ui.dp(activity,6));pp.topMargin=Ui.dp(activity,14);pp.bottomMargin=Ui.dp(activity,8);card.addView(progress,pp);
        if(DownloadManager.RUNNING.equals(b.status))card.addView(Ui.text(activity,b.current+" · "+b.pages+"/"+b.pageTotal+" pages",12,Ui.TEXT2,false));
        if(open){int count=Math.min(7,b.chapters.size());for(int i=0;i<count;i++)card.addView(chapterRow(b,b.chapters.get(i)));
            if(b.chapters.size()>count)card.addView(DownloadStyle.action(activity,"All "+b.chapters.size()+" chapters",v->allChapters(b)));}
        LinearLayout actions=Ui.horizontal(activity);actions.setGravity(Gravity.END);actions.setPadding(0,Ui.dp(activity,12),0,0);
        if(b.completed>0)actions.addView(DownloadStyle.action(activity,"Read",v->LocalReading.open(activity,new MangaEntry(b.source,b.manga,b.title,b.cover))));
        if(!DownloadManager.DONE.equals(b.status)){boolean paused=DownloadManager.PAUSED.equals(b.status),failed=DownloadManager.FAILED.equals(b.status);actions.addView(DownloadStyle.action(activity,failed?"Retry":paused?"Resume":"Pause",v->action(()->{if(failed){for(DownloadManager.Job j:b.chapters)if(DownloadManager.FAILED.equals(j.status))DownloadManager.get().retry(j.id);}else if(paused)DownloadManager.get().resumeBatch(b.id);else DownloadManager.get().pauseBatch(b.id);})));}
        actions.addView(DownloadStyle.action(activity,"Delete",v->confirmDelete(b)));
        for(int i=0;i<actions.getChildCount();i++){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-2,1);if(i>0)p.leftMargin=Ui.dp(activity,12);TextView action=(TextView)actions.getChildAt(i);action.setMinHeight(Ui.dp(activity,56));action.setTextSize(15*Ui.TEXT_SCALE);action.setSingleLine(false);action.setMaxLines(2);action.setEllipsize(android.text.TextUtils.TruncateAt.END);action.setLayoutParams(p);}card.addView(actions);
        card.setOnLongClickListener(v->{cardOptions(b);return true;});return wrap;
    }
    private static String statusLabel(String s){return s.isEmpty()?s:s.substring(0,1).toUpperCase(java.util.Locale.ROOT)+s.substring(1).toLowerCase(java.util.Locale.ROOT);}
    private View chapterRow(DownloadManager.Batch b,DownloadManager.Job job){
        LinearLayout row=Ui.horizontal(activity);row.setGravity(Gravity.CENTER_VERTICAL);row.setMinimumHeight(Ui.dp(activity,48));
        row.addView(new DownloadStyle.StatusDot(activity,DownloadManager.DONE.equals(job.status),DownloadManager.FAILED.equals(job.status)),new LinearLayout.LayoutParams(Ui.dp(activity,28),Ui.dp(activity,28)));
        TextView name=Ui.text(activity,job.name,14,Ui.TEXT,false);name.setSingleLine(true);name.setEllipsize(android.text.TextUtils.TruncateAt.END);name.setPadding(Ui.dp(activity,8),0,Ui.dp(activity,8),0);row.addView(name,new LinearLayout.LayoutParams(0,-2,1));
        if(DownloadManager.RUNNING.equals(job.status))row.addView(Ui.text(activity,job.pages+"/"+job.total,12,Ui.TEXT2,false));
        if(DownloadManager.FAILED.equals(job.status))row.addView(DownloadStyle.action(activity,"Retry",v->action(()->DownloadManager.get().retry(job.id))));
        row.setOnClickListener(v->{if(DownloadManager.DONE.equals(job.status))activity.openOfflineReader(new MangaEntry(b.source,b.manga,b.title,b.cover),job.chapter,-1);});return row;
    }
    private void allChapters(DownloadManager.Batch b){
        Dialog d=new Dialog(activity);LinearLayout sheet=DownloadStyle.sheet(activity,"Saved chapters");ListView chapters=new ListView(activity);chapters.setDivider(new android.graphics.drawable.InsetDrawable(new android.graphics.drawable.ColorDrawable(Ui.DIVIDER),Ui.dp(activity,16),0,Ui.dp(activity,16),0));chapters.setDividerHeight(Ui.dp(activity,1));chapters.setAdapter(new BaseAdapter(){public int getCount(){return b.chapters.size();}public Object getItem(int i){return b.chapters.get(i);}public long getItemId(int i){return i;}public View getView(int i,View old,ViewGroup p){View row=chapterRow(b,b.chapters.get(i));Ui.stylePopupActions(row);return row;}});
        sheet.addView(chapters,new LinearLayout.LayoutParams(-1,Ui.dp(activity,Math.min(336,Math.max(96,b.chapters.size()*48)))));DownloadStyle.show(d,sheet);
    }
    private void cardOptions(DownloadManager.Batch b){
        Dialog d=new Dialog(activity);LinearLayout sheet=DownloadStyle.sheet(activity,"Download actions");
        sheet.addView(DownloadStyle.option(activity,IconView.Kind.LIST,"All chapters",null,v->{d.dismiss();allChapters(b);}));
        if(!DownloadManager.DONE.equals(b.status))sheet.addView(DownloadStyle.option(activity,IconView.Kind.CLOSE,"Cancel download","Saved chapters are kept",v->{d.dismiss();action(()->DownloadManager.get().cancelBatch(b.id));}));
        sheet.addView(DownloadStyle.option(activity,IconView.Kind.TRASH,"Delete selected chapters",null,v->{d.dismiss();deleteSelected(b);}));
        sheet.addView(DownloadStyle.option(activity,IconView.Kind.TRASH,"Delete all",null,v->{d.dismiss();confirmDelete(b);}));
        DownloadStyle.show(d,sheet);
    }
    private void deleteSelected(DownloadManager.Batch b){
        Dialog d=new Dialog(activity);LinearLayout sheet=DownloadStyle.sheet(activity,"Delete chapters");boolean[] selected=new boolean[b.chapters.size()];
        ListView chapters=new ListView(activity);chapters.setDivider(new android.graphics.drawable.InsetDrawable(new android.graphics.drawable.ColorDrawable(Ui.DIVIDER),Ui.dp(activity,16),0,Ui.dp(activity,16),0));chapters.setDividerHeight(Ui.dp(activity,1));chapters.setAdapter(new BaseAdapter(){public int getCount(){return selected.length;}public Object getItem(int i){return b.chapters.get(i);}public long getItemId(int i){return i;}
            public View getView(int i,View old,ViewGroup p){CheckBox check=new CheckBox(activity);check.setText(b.chapters.get(i).name);check.setTextColor(Ui.TEXT);check.setMinHeight(Ui.dp(activity,48));check.setButtonTintList(new android.content.res.ColorStateList(new int[][]{new int[]{android.R.attr.state_checked},new int[]{}},new int[]{Ui.CONTROL,Ui.TEXT2}));CircularSelectionDrawable.apply(check);check.setChecked(selected[i]);check.setOnCheckedChangeListener((button,on)->selected[i]=on);return check;}});
        sheet.addView(chapters,new LinearLayout.LayoutParams(-1,Ui.dp(activity,Math.min(360,Math.max(128,selected.length*64)))));
        sheet.addView(Ui.button(activity,"Delete selected",true,v->{d.dismiss();action(()->{for(int i=0;i<selected.length;i++)if(selected[i])DownloadManager.get().remove(b.chapters.get(i).id);});}));DownloadStyle.show(d,sheet);
    }
    private void confirmDelete(DownloadManager.Batch b){
        Dialog d=new Dialog(activity);LinearLayout sheet=DownloadStyle.sheet(activity,"Delete downloads?");TextView title=Ui.text(activity,b.title,15,Ui.TEXT2,false);title.setPadding(0,0,0,Ui.dp(activity,16));sheet.addView(title);
        sheet.addView(Ui.button(activity,"Delete",true,v->{d.dismiss();action(()->DownloadManager.get().removeBatch(b.id));}));sheet.addView(DownloadStyle.action(activity,"Cancel",v->d.dismiss()));DownloadStyle.show(d,sheet);
    }
    @Override public void onResume(){if(list!=null)refresh();}
    @Override public void onDestroy(){generation++;DownloadManager.get().removeListener(listener);redraw.removeCallbacksAndMessages(null);super.onDestroy();}
}
