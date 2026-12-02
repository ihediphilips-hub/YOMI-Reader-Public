package com.kage.reader.ui;

import android.content.Context;
import android.view.*;
import android.widget.*;
import com.kage.reader.*;
import com.kage.reader.core.*;
import com.kage.reader.sources.*;
import java.text.DateFormat;
import java.util.*;

/** Kotatsu-style grouped download manager. One manga is one card; chapters never become cards. */
public final class DownloadsScreen extends Screen {
    private ScrollView scroll;private LinearLayout col,body;private TextView title;private DownloadStyle.GlobalControl pauseAll;private final Set<String> expanded=new HashSet<>();
    private final Map<String,Integer> chapterScroll=new HashMap<>();private final Map<String,ScrollView> innerLists=new HashMap<>();
    private final android.os.Handler redraw=new android.os.Handler(android.os.Looper.getMainLooper());private boolean pending;
    private long renderedAt;private String renderedState="";private boolean hidden;
    private final DownloadManager.Listener listener=()->{if(usable())refresh();};
    public DownloadsScreen(MainActivity activity){super(activity);}
    @Override protected View build(){
        LinearLayout page=Ui.vertical(activity);page.setBackgroundColor(Ui.BG);
        LinearLayout bar=Ui.horizontal(activity);bar.setGravity(Gravity.CENTER_VERTICAL);bar.setPadding(Ui.dp(activity,8),Ui.dp(activity,4),Ui.dp(activity,8),0);
        IconView back=new IconView(activity,IconView.Kind.BACK,Ui.TEXT);back.setPadding(Ui.dp(activity,12),Ui.dp(activity,12),Ui.dp(activity,12),Ui.dp(activity,12));back.setContentDescription("Back");back.setOnClickListener(v->activity.pop());bar.addView(back,new LinearLayout.LayoutParams(Ui.dp(activity,48),Ui.dp(activity,48)));
        LinearLayout right=Ui.horizontal(activity);right.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);
        pauseAll=new DownloadStyle.GlobalControl(activity);pauseAll.setOnClickListener(v->{if(DownloadManager.get().hasActive())DownloadManager.get().pauseAll();else DownloadManager.get().resumeAll();});right.addView(pauseAll,new LinearLayout.LayoutParams(Ui.dp(activity,48),Ui.dp(activity,48)));
        IconView more=new IconView(activity,IconView.Kind.MORE,Ui.TEXT);more.setPadding(Ui.dp(activity,12),Ui.dp(activity,12),Ui.dp(activity,12),Ui.dp(activity,12));more.setContentDescription("Download options");more.setOnClickListener(v->menu(more));right.addView(more,new LinearLayout.LayoutParams(Ui.dp(activity,48),Ui.dp(activity,48)));
        bar.addView(right,new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1));page.addView(bar);
        LinearLayout titleWrap=Ui.vertical(activity);titleWrap.setPadding(Ui.dp(activity,20),Ui.dp(activity,10),Ui.dp(activity,20),Ui.dp(activity,14));
        title=Ui.text(activity,"Downloads",34,Ui.TEXT,true);titleWrap.addView(title);page.addView(titleWrap);
        scroll=new ScrollView(activity);col=Ui.vertical(activity);col.setPadding(Ui.dp(activity,16),0,Ui.dp(activity,16),Ui.dp(activity,32));scroll.addView(col);page.addView(scroll,new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,0,1));
        body=Ui.vertical(activity);col.addView(body);
        DownloadManager.get().addListener(listener);refresh();return page;
    }
    private void menu(View anchor){
        PopupWindow[] holder=new PopupWindow[1];LinearLayout list=Ui.vertical(activity);list.setBackground(SettingsStyle.card(activity));list.setPadding(0,Ui.dp(activity,6),0,Ui.dp(activity,6));
        String[] items={hidden?"Show completed downloads":"Clear completed tasks (keep files)","Download settings","Pause all","Resume all","Retry failed chapters","Storage"};
        for(int i=0;i<items.length;i++){final int index=i;TextView item=Ui.text(activity,items[i],15,Ui.TEXT,false);item.setGravity(Gravity.START);item.setMinHeight(Ui.dp(activity,48));item.setPadding(Ui.dp(activity,20),0,Ui.dp(activity,20),0);
            item.setBackground(Ui.interactive(activity,0,0));item.setOnClickListener(v->{holder[0].dismiss();switch(index){
                case 0:if(hidden)DownloadManager.get().showCompleted();else DownloadManager.get().hideCompleted();hidden=!hidden;renderedAt=0;refresh();break;
                case 1:settings();break;case 2:DownloadManager.get().pauseAll();break;case 3:DownloadManager.get().resumeAll();break;
                case 4:for(DownloadManager.Batch b:DownloadManager.get().batches())for(DownloadManager.Job j:b.chapters)if(DownloadManager.FAILED.equals(j.status))DownloadManager.get().retry(j.id);break;
                default:settings();
            }});list.addView(item);}
        ScrollView menuScroll=new ScrollView(activity);menuScroll.addView(list);PopupWindow pw=new PopupWindow(menuScroll,Ui.dp(activity,250),ViewGroup.LayoutParams.WRAP_CONTENT,true);pw.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0));pw.setOutsideTouchable(true);holder[0]=pw;pw.showAsDropDown(anchor,-Ui.dp(activity,190),0);
    }
    private void chooseFolder(){DownloadDialog.chooseFolder(activity,()->{renderedAt=0;refresh();});}
    private void settings(){
        LinearLayout sheet=Ui.vertical(activity);sheet.setPadding(Ui.dp(activity,20),Ui.dp(activity,18),Ui.dp(activity,20),Ui.dp(activity,24));sheet.setBackground(SettingsStyle.card(activity));
        sheet.addView(Ui.text(activity,"Download settings",22,Ui.TEXT,true));
        TextView folder=Ui.text(activity,DownloadStorage.describe(activity,KageApp.get().prefs().downloadTree()),13,Ui.TEXT2,false);folder.setPadding(0,Ui.dp(activity,8),0,Ui.dp(activity,8));sheet.addView(folder);
        sheet.addView(DownloadStyle.action(activity,"Change folder",v->{chooseFolder();}));
        long bytes=0;int chapters=0;for(DownloadManager.Batch batch:DownloadManager.get().batches()){bytes+=batch.bytes;chapters+=batch.completed;}
        sheet.addView(Ui.text(activity,chapters+" downloaded chapters · "+android.text.format.Formatter.formatFileSize(activity,bytes),13,Ui.TEXT2,false));
        sheet.addView(Ui.text(activity,"Saved as Source name / Manga title / Chapter title.zip",13,Ui.TEXT2,false));
        Switch wifi=toggleRow(sheet,"Wi-Fi only",KageApp.get().prefs().downloadWifiOnly(),(button,value)->KageApp.get().prefs().setDownloadWifiOnly(value));
        toggleRow(sheet,"Allow mobile data",KageApp.get().prefs().downloadMobile(),(button,value)->KageApp.get().prefs().setDownloadMobile(value));
        toggleRow(sheet,"Resume when connection returns",KageApp.get().prefs().downloadAutoResume(),(button,value)->KageApp.get().prefs().setDownloadAutoResume(value));
        toggleRow(sheet,"Start downloads immediately",KageApp.get().prefs().downloadImmediately(),(button,value)->KageApp.get().prefs().setDownloadImmediately(value));
        TextView concurrent=Ui.text(activity,"Simultaneous manga: "+KageApp.get().prefs().simultaneousManga(),15,Ui.TEXT,false);concurrent.setMinHeight(Ui.dp(activity,52));concurrent.setGravity(Gravity.CENTER_VERTICAL);concurrent.setOnClickListener(v->Ui.dialog(activity).setTitle("Simultaneous manga").setSingleChoiceItems(new String[]{"1 · most conservative","2 · default","3","4 · fastest"},KageApp.get().prefs().simultaneousManga()-1,(d,w)->{KageApp.get().prefs().setSimultaneousManga(w+1);concurrent.setText("Simultaneous manga: "+(w+1));d.dismiss();}).show());sheet.addView(concurrent);
        long free=DownloadStorage.available(activity,KageApp.get().prefs().downloadTree());if(free>=0)sheet.addView(Ui.text(activity,"Available space: "+android.text.format.Formatter.formatFileSize(activity,free),13,Ui.TEXT2,false));
        TextView done=DownloadStyle.action(activity,"Done",null);sheet.addView(done);
        android.app.Dialog dialog=new android.app.Dialog(activity);ScrollView settingsScroll=new ScrollView(activity);settingsScroll.addView(sheet);dialog.setContentView(settingsScroll);dialog.show();Window w=dialog.getWindow();if(w!=null){w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0));w.setLayout(Math.min(Ui.screenWidth(activity)-Ui.dp(activity,32),Ui.dp(activity,420)),Math.min(activity.getResources().getDisplayMetrics().heightPixels-Ui.dp(activity,100),Ui.dp(activity,620)));}
        ((View)sheet.getChildAt(sheet.getChildCount()-1)).setOnClickListener(v->dialog.dismiss());

    }
    private Switch toggleRow(LinearLayout parent,String label,boolean value,android.widget.CompoundButton.OnCheckedChangeListener changed){
        LinearLayout row=Ui.horizontal(activity);row.setGravity(Gravity.CENTER_VERTICAL);row.setMinimumHeight(Ui.dp(activity,52));row.addView(Ui.text(activity,label,15,Ui.TEXT,false),new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1));
        Switch sw=Ui.toggle(activity,value,changed);row.addView(sw);row.setOnClickListener(v->sw.toggle());parent.addView(row);return sw;
    }
    private void refresh(){
        if(body==null)return;long now=System.currentTimeMillis();
        String state=stateKey();if(now-renderedAt<400){if(!pending){pending=true;redraw.postDelayed(()->{pending=false;if(usable())refresh();},400);}return;}renderedAt=now;renderedState=state;
        hidden=DownloadManager.get().hideCompletedEnabled();for(Map.Entry<String,ScrollView> entry:innerLists.entrySet())chapterScroll.put(entry.getKey(),entry.getValue().getScrollY());innerLists.clear();body.removeAllViews();
        List<DownloadManager.Batch> batches=DownloadManager.get().batches();
        List<DownloadManager.Batch> active=new ArrayList<>(),finished=new ArrayList<>();
        for(DownloadManager.Batch b:batches){if(DownloadManager.DONE.equals(b.status)||DownloadManager.CANCELLED.equals(b.status))finished.add(b);else active.add(b);}
        if(!active.isEmpty()){section("In progress");for(DownloadManager.Batch b:active)body.addView(card(b));}
        if(!hidden && !finished.isEmpty()){section("Completed");for(DownloadManager.Batch b:finished)body.addView(card(b));}
        if(batches.isEmpty()){
            if(!DownloadManager.get().isReady()){body.addView(Ui.spinner(activity));return;}
            TextView empty=Ui.text(activity,"No downloads yet.",15,Ui.TEXT2,false);empty.setPadding(Ui.dp(activity,8),Ui.dp(activity,24),0,0);body.addView(empty);
            body.addView(Ui.text(activity,"Open a manga and choose Download to save chapters for offline reading.",14,Ui.TEXT2,false));
            if(!DownloadManager.get().restoreError().isEmpty())body.addView(Ui.text(activity,DownloadManager.get().restoreError(),14,Ui.ERROR,false));
        }
        String wait=DownloadManager.get().hasActive()?DownloadManager.get().networkWait():"";if(!wait.isEmpty()){TextView t=Ui.text(activity,wait,13,Ui.TEXT2,false);t.setPadding(Ui.dp(activity,8),Ui.dp(activity,14),0,0);body.addView(t);}
        boolean queued=false;for(DownloadManager.Batch b:batches)if(DownloadManager.QUEUED.equals(b.status)||DownloadManager.RUNNING.equals(b.status))queued=true;
        pauseAll.setPaused(!queued);
    }
    private String stateKey(){StringBuilder s=new StringBuilder();for(DownloadManager.Batch b:DownloadManager.get().batches()){s.append(b.id).append(b.status).append(b.completed).append(b.pages).append(b.total).append('\n');for(DownloadManager.Job j:b.chapters)s.append(j.id).append(j.status).append(j.error).append(j.pages).append(j.total);}return s.toString();}
    private void section(String label){TextView t=Ui.text(activity,label,15,Ui.TEXT2,true);t.setPadding(Ui.dp(activity,8),Ui.dp(activity,18),0,Ui.dp(activity,8));body.addView(t);}
    private View card(final DownloadManager.Batch b){
        final boolean open=expanded.contains(b.id);LinearLayout card=Ui.vertical(activity);card.setBackground(DownloadStyle.card(activity));card.setPadding(Ui.dp(activity,14),Ui.dp(activity,14),Ui.dp(activity,14),Ui.dp(activity,14));card.setClipToOutline(true);
        LinearLayout top=Ui.horizontal(activity);top.setGravity(Gravity.START);
        ImageView cover=new ImageView(activity);cover.setScaleType(ImageView.ScaleType.CENTER_CROP);cover.setBackground(Ui.round(activity,Ui.isDark()?0xFF38363F:0xFFDCDAE2,8));cover.setClipToOutline(true);top.addView(cover,new LinearLayout.LayoutParams(Ui.dp(activity,58),Ui.dp(activity,82)));
        if(b.cover!=null && !b.cover.isEmpty())KageApp.get().images().load(cover,b.cover,Ui.dp(activity,116),null,null);
        LinearLayout info=Ui.vertical(activity);info.setPadding(Ui.dp(activity,14),0,Ui.dp(activity,4),0);
        TextView title=Ui.text(activity,b.title,17,Ui.TEXT,true);title.setMaxLines(2);title.setEllipsize(android.text.TextUtils.TruncateAt.END);info.addView(title);
        String status=statusText(b);TextView statusView=Ui.text(activity,status,13,Ui.TEXT2,false);statusView.setPadding(0,Ui.dp(activity,4),0,Ui.dp(activity,4));info.addView(statusView);
        if(DownloadManager.DONE.equals(b.status))info.addView(Ui.text(activity,b.total+" chapter"+(b.total==1?"":"s")+" · "+android.text.format.Formatter.formatFileSize(activity,b.bytes),13,Ui.TEXT2,false));
        top.addView(info,new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1));
        IconView chevron=new IconView(activity,open?IconView.Kind.CHEVRON_UP:IconView.Kind.CHEVRON_DOWN,Ui.TEXT);chevron.setPadding(Ui.dp(activity,10),Ui.dp(activity,10),Ui.dp(activity,10),Ui.dp(activity,10));chevron.setContentDescription(open?"Collapse chapters":"Expand chapters");chevron.setOnClickListener(v->{if(open)expanded.remove(b.id);else expanded.add(b.id);renderedAt=0;refresh();});top.addView(chevron,new LinearLayout.LayoutParams(Ui.dp(activity,48),Ui.dp(activity,48)));
        card.addView(top);
        LinearLayout progress=Ui.horizontal(activity);progress.setGravity(Gravity.CENTER_VERTICAL);progress.setPadding(0,Ui.dp(activity,10),0,0);
        progress.addView(Ui.text(activity,String.format(Locale.ROOT,"%.1f%%",b.percent),13,Ui.TEXT,true));
        LinearLayout track=new LinearLayout(activity);track.setBackground(Ui.round(activity,Ui.isDark()?0xFF514E58:0xFFD7D3DE,4));
        View fill=new View(activity);fill.setBackground(Ui.round(activity,DownloadStyle.accent(),4));LinearLayout.LayoutParams flp=new LinearLayout.LayoutParams(0,Ui.dp(activity,4));flp.weight=Math.max(0.0001f,(float)b.percent/100f);track.addView(fill,flp);
        View rest=new View(activity);rest.setBackground(new android.graphics.drawable.ColorDrawable(0));track.addView(rest,new LinearLayout.LayoutParams(0,Ui.dp(activity,4),Math.max(0.0001f,1-(float)b.percent/100f)));
        LinearLayout.LayoutParams tlp=new LinearLayout.LayoutParams(0,Ui.dp(activity,4),1);tlp.leftMargin=Ui.dp(activity,10);tlp.rightMargin=Ui.dp(activity,10);progress.addView(track,tlp);
        card.addView(progress);
        TextView count=Ui.text(activity,b.completed+" of "+b.total+" chapters completed",12,Ui.TEXT2,false);count.setPadding(0,Ui.dp(activity,5),0,0);card.addView(count);
        if(DownloadManager.RUNNING.equals(b.status)&&b.pageTotal>0)card.addView(Ui.text(activity,b.current+" · page "+b.pages+" of "+b.pageTotal,12,Ui.TEXT2,false));
        if(open){
            LinearLayout chapters=Ui.vertical(activity);chapters.setPadding(0,Ui.dp(activity,8),0,Ui.dp(activity,4));
            int rows=b.chapters.size();int visible=Math.min(rows,Math.max(3,Math.min(7,(activity.getResources().getDisplayMetrics().heightPixels/Ui.dp(activity,1)-260)/46)));
            for(int i=0;i<rows;i++){DownloadManager.Job j=b.chapters.get(i);LinearLayout row=Ui.horizontal(activity);row.setGravity(Gravity.CENTER_VERTICAL);row.setMinimumHeight(Ui.dp(activity,46));
                TextView number=Ui.text(activity,String.valueOf(i+1),12,0xFFFFFFFF,true);number.setGravity(Gravity.CENTER);number.setBackground(Ui.round(activity,DownloadStyle.accent(),16));row.addView(number,new LinearLayout.LayoutParams(Ui.dp(activity,32),Ui.dp(activity,32)));
                TextView name=Ui.text(activity,j.name,15,Ui.TEXT2,false);name.setSingleLine(true);name.setEllipsize(android.text.TextUtils.TruncateAt.END);LinearLayout.LayoutParams nlp=new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1);nlp.leftMargin=Ui.dp(activity,14);row.addView(name,nlp);
                String state=DownloadManager.DONE.equals(j.status)?"✓":DownloadManager.RUNNING.equals(j.status)?j.pages+"/"+j.total:DownloadManager.FAILED.equals(j.status)?"Failed":DownloadManager.CANCELLED.equals(j.status)?"Cancelled":j.status;
                if(state!=null)row.addView(Ui.text(activity,state,12,DownloadManager.FAILED.equals(j.status)?Ui.ERROR:DownloadStyle.accent(),DownloadManager.RUNNING.equals(j.status)));
                if(DownloadManager.FAILED.equals(j.status)){TextView retry=Ui.text(activity,"Retry",12,DownloadStyle.accent(),true);retry.setGravity(Gravity.CENTER);retry.setMinHeight(Ui.dp(activity,48));retry.setOnClickListener(v->DownloadManager.get().retry(j.id));row.addView(retry);}
                row.setOnLongClickListener(v->{Ui.dialog(activity).setTitle(j.name).setItems(!j.output.isEmpty()?new String[]{"Read offline","Delete chapter"}:new String[]{"Status: "+j.status,"Retry chapter"},(d,which)->{if(!j.output.isEmpty()){if(which==0){ReaderSession.set(b.source,b.manga,DownloadManager.get().offlineChapters(b.source,b.manga));activity.openReader(new MangaEntry(b.source,b.manga,b.title,b.cover),j.chapter,-1);}else Ui.confirm(activity,"Delete chapter","Delete this chapter ZIP?","Delete",()->DownloadManager.get().remove(j.id));}else if(which==1)DownloadManager.get().retry(j.id);}).setMessage(j.error.isEmpty()?null:j.error).show();return true;});chapters.addView(row);}
            if(rows>visible){ScrollView inner=new ScrollView(activity);innerLists.put(b.id,inner);inner.setVerticalScrollBarEnabled(true);inner.setOnTouchListener((v,event)->{v.getParent().requestDisallowInterceptTouchEvent(event.getAction()!=MotionEvent.ACTION_UP&&event.getAction()!=MotionEvent.ACTION_CANCEL);return false;});inner.post(()->inner.scrollTo(0,chapterScroll.getOrDefault(b.id,0)));inner.addView(chapters,new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT));card.addView(inner,new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,Ui.dp(activity,46*visible)));}
            else card.addView(chapters);
        }
        LinearLayout actions=Ui.horizontal(activity);actions.setGravity(Gravity.END);actions.setPadding(0,Ui.dp(activity,10),0,0);
        if(DownloadManager.DONE.equals(b.status)){actions.addView(DownloadStyle.action(activity,"Read",v->{MangaEntry manga=new MangaEntry(b.source,b.manga,b.title,b.cover);ReaderSession.set(b.source,b.manga,DownloadManager.get().offlineChapters(b.source,b.manga));activity.openReader(manga,b.chapters.get(0).chapter,-1);}));
            actions.addView(DownloadStyle.action(activity,"Delete",v->Ui.confirm(activity,"Delete downloads","Remove all chapter ZIPs for this manga from the download folder? This cannot be undone.","Delete",()->DownloadManager.get().removeBatch(b.id))));}
        else if(DownloadManager.CANCELLED.equals(b.status)){
            if(b.completed>0)actions.addView(DownloadStyle.action(activity,"Read saved",v->{ReaderSession.set(b.source,b.manga,DownloadManager.get().offlineChapters(b.source,b.manga));for(DownloadManager.Job job:b.chapters)if(DownloadManager.DONE.equals(job.status)){activity.openReader(new MangaEntry(b.source,b.manga,b.title,b.cover),job.chapter,-1);break;}}));
            actions.addView(DownloadStyle.action(activity,"Remove task",v->Ui.confirm(activity,"Remove cancelled task","Completed chapter ZIPs will stay available offline.","Remove",()->{for(DownloadManager.Job job:b.chapters)if(!DownloadManager.DONE.equals(job.status))DownloadManager.get().remove(job.id);})));
        }
        else{boolean paused=false;for(DownloadManager.Job job:b.chapters)if(DownloadManager.PAUSED.equals(job.status))paused=true;
            final boolean resume=paused&&!DownloadManager.RUNNING.equals(b.status)&&!DownloadManager.QUEUED.equals(b.status),retry=DownloadManager.FAILED.equals(b.status)&&!paused;
            actions.addView(DownloadStyle.action(activity,retry?"Retry failed":resume?"Resume":"Pause",v->{if(retry){for(DownloadManager.Job job:b.chapters)if(DownloadManager.FAILED.equals(job.status))DownloadManager.get().retry(job.id);}else if(resume)DownloadManager.get().resumeBatch(b.id);else DownloadManager.get().pauseBatch(b.id);}));
            actions.addView(DownloadStyle.action(activity,"Cancel",v->Ui.confirm(activity,"Cancel download","Stop this manga? Completed chapters stay in the download folder.","Cancel download",()->DownloadManager.get().cancelBatch(b.id))));}
        LinearLayout.LayoutParams alp=new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,ViewGroup.LayoutParams.WRAP_CONTENT);alp.leftMargin=Ui.dp(activity,8);for(int i=0;i<actions.getChildCount();i++){LinearLayout.LayoutParams actionLp=new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,ViewGroup.LayoutParams.WRAP_CONTENT);if(i>0)actionLp.leftMargin=Ui.dp(activity,8);actions.getChildAt(i).setLayoutParams(actionLp);}card.addView(actions);
        card.setOnLongClickListener(v->{Ui.dialog(activity).setTitle(b.title).setItems(new String[]{"Delete selected chapter downloads","Delete all manga downloads"},(dialog,choice)->{
            if(choice==1){Ui.confirm(activity,"Delete manga downloads","Delete this manga's chapter ZIPs and remove its unfinished tasks?","Delete",()->DownloadManager.get().removeBatch(b.id));return;}
            String[] labels=new String[b.chapters.size()];boolean[] selected=new boolean[labels.length];for(int i=0;i<labels.length;i++)labels[i]=b.chapters.get(i).name+" · "+b.chapters.get(i).status;
            Ui.dialog(activity).setTitle("Select chapters to delete").setMultiChoiceItems(labels,selected,(d,index,on)->selected[index]=on).setPositiveButton("Delete selected",(d,which)->Ui.confirm(activity,"Delete selected downloads","Delete the selected chapter ZIPs and tasks? Completed files are not recoverable after deletion.","Delete",()->{for(int i=0;i<selected.length;i++)if(selected[i])DownloadManager.get().remove(b.chapters.get(i).id);})).setNegativeButton("Cancel",null).show();
        }).show();return true;});
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT);lp.bottomMargin=Ui.dp(activity,10);card.setLayoutParams(lp);
        if(DownloadManager.QUEUED.equals(b.status)||DownloadManager.RUNNING.equals(b.status)){String wait=DownloadManager.get().networkWait();if(!wait.isEmpty())statusView.setText(wait);}
        return card;
    }
    private String statusText(DownloadManager.Batch b){
        if(DownloadManager.RUNNING.equals(b.status))return "Downloading...";
        if(DownloadManager.QUEUED.equals(b.status))return "Queued · "+b.completed+" of "+b.total+" chapters";
        if(DownloadManager.PAUSED.equals(b.status))return "Paused · "+b.completed+" of "+b.total+" chapters";
        if(DownloadManager.FAILED.equals(b.status))return "Some chapters failed · "+b.completed+" of "+b.total+" downloaded";
        if(DownloadManager.CANCELLED.equals(b.status))return "Cancelled · "+b.completed+" of "+b.total+" saved";
        return "Completed · "+b.total+" of "+b.total+" chapters";
    }
    @Override public void onResume(){if(body!=null){DownloadManager.get().addListener(listener);renderedAt=0;refresh();}}
    @Override public void onDestroy(){DownloadManager.get().removeListener(listener);redraw.removeCallbacksAndMessages(null);super.onDestroy();}
}
