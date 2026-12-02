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

/** Rounded download selector matching the supplied reference, adapted to the active app palette. */
public final class DownloadDialog {
    private DownloadDialog() {}
    public static void chooseFolder(MainActivity a,Runnable changed) {
        Ui.dialog(a).setTitle("Download folder")
            .setItems(new String[]{"Use default app folder", "Choose or create a folder", "Create a subfolder here"},(d,index)->{
                if(index==0){KageApp.get().prefs().setDownloadTree("");changed.run();}
                else if(index==1)a.chooseDownloadFolder(tree->changed.run());
                else {
                    String tree=KageApp.get().prefs().downloadTree();
                    if(tree.isEmpty()) {a.chooseDownloadFolder(value->createSubfolder(a,value,changed));}
                    else createSubfolder(a,tree,changed);
                }
            }).setNegativeButton("Cancel",null).show();
    }
    private static void createSubfolder(MainActivity a,String tree,Runnable changed) {
        EditText name=new EditText(a);name.setSingleLine(true);name.setHint("Folder name");name.setTextColor(Ui.TEXT);
        name.setHintTextColor(Ui.TEXT2);name.setPadding(Ui.dp(a,24),Ui.dp(a,12),Ui.dp(a,24),Ui.dp(a,12));
        Ui.dialog(a).setTitle("Create folder").setView(name).setNegativeButton("Cancel",null).setPositiveButton("Create",(d,w)->{
            String value=name.getText().toString().trim();if(value.isEmpty()){Toast.makeText(a,"Enter a folder name",Toast.LENGTH_SHORT).show();return;}
            Async.run(()->DownloadStorage.createFolder(a.getApplicationContext(),tree,value),(result,error)->{
                if(a.isFinishing()||a.isDestroyed())return;
                if(error!=null)Ui.message(a,"Create folder",error.getMessage());
                else {KageApp.get().prefs().setDownloadTree(result);changed.run();}
            });
        }).show();
    }
    public static void show(MainActivity a,MangaEntry manga,List<ChapterEntry> chapters,Set<String> completed) {
        if(chapters.isEmpty()){Ui.message(a,"Downloads","Wait for the chapter list to load first.");return;}
        final List<ChapterEntry> all=new ArrayList<>(chapters);
        // Read from the first chapter onwards, even when the source returns newest first.
        if(all.size()>1 && ((Double.isFinite(all.get(0).number)&&Double.isFinite(all.get(all.size()-1).number)&&all.get(0).number>all.get(all.size()-1).number)
                || (!Double.isFinite(all.get(0).number) && KageApp.get().isReady()
                && KageApp.get().registry().getInfo(manga.sourceId)!=null && KageApp.get().registry().getInfo(manga.sourceId).chapterOrder==ChapterOrder.NEWEST_FIRST)))Collections.reverse(all);
        final List<ChapterEntry> available=new ArrayList<>(),unread=new ArrayList<>();
        for(ChapterEntry ch:all){DownloadManager.Job j=DownloadManager.get().find(manga.sourceId,manga.id,ch.id);
            if(j!=null && (DownloadManager.DONE.equals(j.status)||DownloadManager.QUEUED.equals(j.status)||DownloadManager.RUNNING.equals(j.status)))continue;
            available.add(ch);if(!completed.contains(ch.id))unread.add(ch);
        }
        Dialog dialog=new Dialog(a);ScrollView scroll=new ScrollView(a);
        LinearLayout col=Ui.vertical(a);col.setPadding(Ui.dp(a,24),Ui.dp(a,22),Ui.dp(a,24),Ui.dp(a,18));
        col.setBackground(SettingsStyle.card(a));col.setClipToOutline(true);scroll.addView(col);
        TextView title=Ui.text(a,"Download",24,Ui.TEXT,true);col.addView(title);
        TextView book=Ui.text(a,manga.title,14,Ui.TEXT2,false);book.setPadding(0,Ui.dp(a,4),0,Ui.dp(a,16));col.addView(book);
        RadioGroup options=new RadioGroup(a);options.setOrientation(LinearLayout.VERTICAL);
        String[] labels={"Whole manhwa ("+available.size()+" chapter(s))","First 5 chapters ("+Math.min(5,available.size())+" chapter(s))","Next unread chapters ("+Math.min(5,unread.size())+" chapter(s))","Choose chapters…"};
        final ArrayList<ChapterEntry> custom=new ArrayList<>();
        for(int i=0;i<labels.length;i++){RadioButton b=new RadioButton(a);b.setId(View.generateViewId());b.setText(labels[i]);b.setTextColor(Ui.TEXT);b.setTextSize(15);
            b.setButtonTintList(android.content.res.ColorStateList.valueOf(Ui.ACCENT));b.setMinHeight(Ui.dp(a,52));b.setPadding(0,0,0,0);options.addView(b);}
        options.check(options.getChildAt(2).getId());col.addView(options);
        options.setOnCheckedChangeListener((g,id)->{if(id!=options.getChildAt(3).getId())return;
            String[] names=new String[available.size()];boolean[] selected=new boolean[names.length];for(int i=0;i<names.length;i++)names[i]=available.get(i).name;
            Ui.dialog(a).setTitle("Choose chapters").setMultiChoiceItems(names,selected,(d,w,on)->selected[w]=on).setPositiveButton("Use selection",(d,w)->{custom.clear();for(int i=0;i<selected.length;i++)if(selected[i])custom.add(available.get(i));}).setNegativeButton("Cancel",(d,w)->options.check(options.getChildAt(2).getId())).show();
        });
        LinearLayout startRow=Ui.horizontal(a);startRow.setGravity(Gravity.CENTER_VERTICAL);
        startRow.addView(Ui.text(a,"Start downloading immediately",14,Ui.TEXT,false),new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1));
        Switch immediate=Ui.toggle(a,KageApp.get().prefs().downloadImmediately(),(b,on)->KageApp.get().prefs().setDownloadImmediately(on));startRow.addView(immediate);
        startRow.setMinimumHeight(Ui.dp(a,56));startRow.setOnClickListener(v->immediate.toggle());col.addView(startRow);
        LinearLayout moreContent=Ui.vertical(a);moreContent.setVisibility(View.GONE);
        TextView more=Ui.text(a,"More options  ▾",14,Ui.ACCENT,true);more.setGravity(Gravity.CENTER);more.setMinHeight(Ui.dp(a,48));
        more.setOnClickListener(v->{boolean open=moreContent.getVisibility()!=View.VISIBLE;moreContent.setVisibility(open?View.VISIBLE:View.GONE);more.setText(open?"Less options  ▴":"More options  ▾");});col.addView(more);
        TextView location=Ui.text(a,"",13,Ui.TEXT2,false);Runnable refresh=()->location.setText(DownloadStorage.describe(a,KageApp.get().prefs().downloadTree()));refresh.run();
        TextView folder=Ui.button(a,"Download directory  ▾",false,v->chooseFolder(a,refresh));moreContent.addView(folder);moreContent.addView(location);
        TextView format=Ui.text(a,"Archive format · ZIP\nOne named ZIP inside each chapter folder.",14,Ui.TEXT,false);format.setPadding(0,Ui.dp(a,14),0,Ui.dp(a,10));moreContent.addView(format);col.addView(moreContent);
        LinearLayout actions=Ui.horizontal(a);actions.setGravity(Gravity.END);
        TextView cancel=Ui.button(a,"Cancel",false,v->dialog.dismiss());actions.addView(cancel);
        TextView download=Ui.button(a,"Download",true,v->{
            List<ChapterEntry> selected;
            int id=options.getCheckedRadioButtonId();
            if(id==options.getChildAt(0).getId())selected=available;else if(id==options.getChildAt(1).getId())selected=available.subList(0,Math.min(5,available.size()));
            else if(id==options.getChildAt(3).getId())selected=custom;else selected=unread.subList(0,Math.min(5,unread.size()));
            if(selected.isEmpty()){Toast.makeText(a,"No new chapters selected",Toast.LENGTH_SHORT).show();return;}
            if(immediate.isChecked() && Build.VERSION.SDK_INT>=33 && a.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)a.requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},807);
            DownloadManager.get().enqueue(manga,selected,KageApp.get().prefs().downloadTree(),immediate.isChecked());dialog.dismiss();
        });LinearLayout.LayoutParams dl=new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,ViewGroup.LayoutParams.WRAP_CONTENT);dl.leftMargin=Ui.dp(a,12);actions.addView(download,dl);col.addView(actions);
        dialog.setContentView(scroll);dialog.show();Window w=dialog.getWindow();if(w!=null){w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT));int width=Math.min(Ui.screenWidth(a)-Ui.dp(a,32),Ui.dp(a,460));
            int maxHeight=a.getResources().getDisplayMetrics().heightPixels-Ui.dp(a,96);
            scroll.measure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(maxHeight,View.MeasureSpec.AT_MOST));
            w.setLayout(width,Math.min(scroll.getMeasuredHeight(),maxHeight));
            more.setOnClickListener(v->{boolean open=moreContent.getVisibility()!=View.VISIBLE;moreContent.setVisibility(open?View.VISIBLE:View.GONE);more.setText(open?"Less options  ▴":"More options  ▾");
                scroll.measure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(maxHeight,View.MeasureSpec.AT_MOST));w.setLayout(width,Math.min(scroll.getMeasuredHeight(),maxHeight));});}
    }
}
