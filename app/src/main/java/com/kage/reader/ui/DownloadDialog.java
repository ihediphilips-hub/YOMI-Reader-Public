package com.kage.reader.ui;

import android.app.Dialog;
import android.content.pm.PackageManager;
import android.os.Build;
import android.view.*;
import android.widget.*;
import com.kage.reader.*;
import com.kage.reader.core.*;
import com.kage.reader.sources.*;
import java.util.*;

/** App-themed download sheets; source/storage snapshots never run on the main thread. */
public final class DownloadDialog {
    private DownloadDialog(){}
    public static void chooseFolder(MainActivity a,Runnable changed){
        Dialog d=new Dialog(a);LinearLayout sheet=DownloadStyle.sheet(a,"Download folder");
        sheet.addView(DownloadStyle.option(a,IconView.Kind.STORAGE,"App folder","Default storage",v->{KageApp.get().prefs().setDownloadTree("");d.dismiss();changed.run();}));
        sheet.addView(DownloadStyle.option(a,IconView.Kind.COMPASS,"Choose folder","Select a location",v->{d.dismiss();a.chooseDownloadFolder(tree->changed.run());}));
        sheet.addView(DownloadStyle.action(a,"Cancel",v->d.dismiss()));DownloadStyle.show(d,sheet);
    }
    /** Preserve authoritative source order; reverse only sources explicitly newest-first. */
    public static List<ChapterEntry> readingOrder(MangaEntry manga,List<ChapterEntry> chapters){
        List<ChapterEntry> result=new ArrayList<>(chapters);SourceInfo info=KageApp.get().registry().getInfo(manga.sourceId);
        if(info!=null){if(info.chapterOrder==ChapterOrder.NEWEST_FIRST)Collections.reverse(result);}
        else if(result.size()>1&&Double.isFinite(result.get(0).number)&&Double.isFinite(result.get(result.size()-1).number)&&result.get(0).number>result.get(result.size()-1).number)Collections.reverse(result);
        return result;
    }
    private static List<ChapterEntry> available(MangaEntry manga,List<ChapterEntry> chapters){
        Map<String,DownloadManager.Job> jobs=new HashMap<>();for(DownloadManager.Job job:DownloadManager.get().snapshot())if(manga.sourceId.equals(job.source)&&manga.id.equals(job.manga))jobs.put(job.chapter,job);
        List<ChapterEntry> result=new ArrayList<>();for(ChapterEntry ch:chapters){DownloadManager.Job j=jobs.get(ch.id);if(j==null||(!DownloadManager.DONE.equals(j.status)&&!DownloadManager.QUEUED.equals(j.status)&&!DownloadManager.RUNNING.equals(j.status)))result.add(ch);}return result;
    }
    private static void enqueue(MainActivity a,MangaEntry manga,List<ChapterEntry> canonical,List<ChapterEntry> selected){
        Async.run(()->available(manga,selected),(ready,error)->{
            if(a.isFinishing()||a.isDestroyed())return;
            if(error!=null){Ui.message(a,"Download",error.getMessage());return;}
            if(ready.isEmpty())return;
            if(KageApp.get().prefs().downloadImmediately()&&Build.VERSION.SDK_INT>=33&&a.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)a.requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},809);
            DownloadManager.get().enqueue(manga,canonical,ready,KageApp.get().prefs().downloadTree(),KageApp.get().prefs().downloadImmediately(),true);
        });
    }
    public static void select(MainActivity a,MangaEntry manga,List<ChapterEntry> chapters,String initial){
        List<ChapterEntry> all=readingOrder(manga,chapters);boolean[] selected=new boolean[all.size()];for(int i=0;i<all.size();i++)selected[i]=all.get(i).id.equals(initial);
        Dialog d=new Dialog(a);LinearLayout sheet=DownloadStyle.sheet(a,"Select chapters");
        ListView list=new ChapterSelectionList(a,selected);list.setDivider(new android.graphics.drawable.InsetDrawable(new android.graphics.drawable.ColorDrawable(Ui.DIVIDER),Ui.dp(a,16),0,Ui.dp(a,16),0));list.setDividerHeight(Ui.dp(a,1));list.setAdapter(new BaseAdapter(){public int getCount(){return all.size();}public Object getItem(int i){return all.get(i);}public long getItemId(int i){return i;}
            public View getView(int i,View recycled,ViewGroup parent){CheckBox check=new CheckBox(a);check.setText(all.get(i).name);check.setTextColor(Ui.TEXT);check.setTextSize(14);check.setMinHeight(Ui.dp(a,48));check.setButtonTintList(tint());CircularSelectionDrawable.apply(check);check.setChecked(selected[i]);check.setOnCheckedChangeListener((button,on)->selected[i]=on);return check;}});
        sheet.addView(list,new LinearLayout.LayoutParams(-1,Ui.dp(a,Math.min(360,Math.max(128,all.size()*64)))));
        TextView hint=Ui.text(a,"Tap or hold and drag",12,Ui.TEXT2,false);hint.setPadding(0,Ui.dp(a,8),0,Ui.dp(a,12));sheet.addView(hint);
        LinearLayout actions=Ui.horizontal(a);actions.setGravity(Gravity.END);
        actions.addView(DownloadStyle.action(a,"All",v->{Arrays.fill(selected,true);((BaseAdapter)list.getAdapter()).notifyDataSetChanged();}));
        actions.addView(DownloadStyle.action(a,"Clear",v->{Arrays.fill(selected,false);((BaseAdapter)list.getAdapter()).notifyDataSetChanged();}));
        actions.addView(Ui.button(a,"Save",true,v->{List<ChapterEntry> chosen=new ArrayList<>();for(int i=0;i<all.size();i++)if(selected[i])chosen.add(all.get(i));enqueue(a,manga,all,chosen);d.dismiss();}));spread(a,actions);sheet.addView(actions);DownloadStyle.show(d,sheet);
    }
    private static void spread(MainActivity a,LinearLayout row){for(int i=0;i<row.getChildCount();i++){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-2,1);if(i>0)p.leftMargin=Ui.dp(a,8);row.getChildAt(i).setLayoutParams(p);}}
    private static android.content.res.ColorStateList tint(){return new android.content.res.ColorStateList(new int[][]{new int[]{android.R.attr.state_checked},new int[]{}},new int[]{Ui.CONTROL,Ui.TEXT2});}
    public static void show(MainActivity a,MangaEntry manga,List<ChapterEntry> chapters,Set<String> completed){
        if(chapters.isEmpty()){Ui.message(a,"Download","Chapters are still loading");return;}
        List<ChapterEntry> all=readingOrder(manga,chapters);List<ChapterEntry> whole=new ArrayList<>(),first=new ArrayList<>(),unread=new ArrayList<>();
        Dialog d=new Dialog(a);LinearLayout sheet=DownloadStyle.sheet(a,"Save manga");TextView title=Ui.text(a,manga.title,14,Ui.TEXT2,false);title.setMaxLines(2);title.setEllipsize(android.text.TextUtils.TruncateAt.END);title.setPadding(0,0,0,Ui.dp(a,16));sheet.addView(title);
        RadioGroup options=new RadioGroup(a);String[] labels={"All chapters","First 5","Next 5 unread"};
        for(String label:labels){RadioButton b=new RadioButton(a);b.setId(View.generateViewId());b.setText(label);b.setTextSize(15);b.setTextColor(Ui.TEXT);b.setButtonTintList(tint());b.setMinHeight(Ui.dp(a,52));b.setPadding(Ui.dp(a,4),0,Ui.dp(a,8),0);options.addView(b);}
        options.check(options.getChildAt(0).getId());sheet.addView(options);
        TextView count=Ui.text(a,"Loading…",12,Ui.TEXT2,false);count.setPadding(Ui.dp(a,36),0,0,Ui.dp(a,12));sheet.addView(count);
        LinearLayout row=Ui.horizontal(a);row.setMinimumHeight(Ui.dp(a,56));row.setGravity(Gravity.CENTER_VERTICAL);row.addView(Ui.text(a,"Start now",15,Ui.TEXT,false),new LinearLayout.LayoutParams(0,-2,1));
        Switch start=Ui.toggle(a,KageApp.get().prefs().downloadImmediately(),(button,on)->KageApp.get().prefs().setDownloadImmediately(on));row.addView(start);row.setOnClickListener(v->start.toggle());sheet.addView(row);
        sheet.addView(DownloadStyle.option(a,IconView.Kind.LIST,"Select chapters",null,v->{d.dismiss();select(a,manga,chapters,null);}));
        sheet.addView(DownloadStyle.option(a,IconView.Kind.STORAGE,"Download folder",null,v->chooseFolder(a,()->{})));
        LinearLayout actions=Ui.horizontal(a);actions.setGravity(Gravity.END);actions.setPadding(0,Ui.dp(a,8),0,0);
        actions.addView(DownloadStyle.action(a,"Cancel",v->d.dismiss()));TextView save=Ui.button(a,"Save",true,v->{int id=options.getCheckedRadioButtonId();List<ChapterEntry> chosen=id==options.getChildAt(0).getId()?whole:id==options.getChildAt(1).getId()?first:unread;enqueue(a,manga,all,chosen);d.dismiss();});save.setEnabled(false);LinearLayout.LayoutParams sp=new LinearLayout.LayoutParams(-2,-2);sp.leftMargin=Ui.dp(a,12);actions.addView(save,sp);sheet.addView(actions);DownloadStyle.show(d,sheet);
        options.setOnCheckedChangeListener((group,id)->count.setText((id==options.getChildAt(0).getId()?whole:id==options.getChildAt(1).getId()?first:unread).size()+" chapters"));
        Async.run(()->available(manga,all),(ready,error)->{
            if(!d.isShowing())return;if(error!=null){count.setText("Could not load chapters");return;}
            whole.addAll(ready);Set<String> ids=new HashSet<>();for(ChapterEntry ch:ready)ids.add(ch.id);
            for(int i=0;i<all.size();i++){ChapterEntry ch=all.get(i);if(ids.contains(ch.id)){if(i<5)first.add(ch);if(!completed.contains(ch.id)&&unread.size()<5)unread.add(ch);}}
            int id=options.getCheckedRadioButtonId();count.setText((id==options.getChildAt(0).getId()?whole:id==options.getChildAt(1).getId()?first:unread).size()+" chapters");save.setEnabled(true);
        });
    }
}
