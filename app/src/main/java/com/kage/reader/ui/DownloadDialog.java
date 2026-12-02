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
    /** Source order is authoritative; never sort opaque IDs, specials or decimal chapters as integers. */
    public static List<ChapterEntry> readingOrder(MangaEntry manga,List<ChapterEntry> chapters){
        List<ChapterEntry> result=new ArrayList<>(chapters);com.kage.reader.sources.SourceInfo info=KageApp.get().registry().getInfo(manga.sourceId);
        if(info!=null){if(info.chapterOrder==ChapterOrder.NEWEST_FIRST)Collections.reverse(result);}
        else if(result.size()>1 && Double.isFinite(result.get(0).number)&&Double.isFinite(result.get(result.size()-1).number)&&result.get(0).number>result.get(result.size()-1).number)Collections.reverse(result);
        return result;
    }
    private static boolean available(MangaEntry manga,ChapterEntry chapter){DownloadManager.Job job=DownloadManager.get().find(manga.sourceId,manga.id,chapter.id);return job==null||(!DownloadManager.DONE.equals(job.status)&&!DownloadManager.QUEUED.equals(job.status)&&!DownloadManager.RUNNING.equals(job.status));}
    public static void select(MainActivity a,MangaEntry manga,List<ChapterEntry> chapters,String initial){
        List<ChapterEntry> all=readingOrder(manga,chapters);String[] names=new String[all.size()];boolean[] selected=new boolean[all.size()];for(int i=0;i<all.size();i++){names[i]=all.get(i).name;selected[i]=all.get(i).id.equals(initial);}
        android.app.AlertDialog dialog=Ui.dialog(a).setTitle("Select chapters").setMultiChoiceItems(names,selected,(d,w,on)->selected[w]=on)
            .setPositiveButton("Save",(d,w)->{List<ChapterEntry> result=new ArrayList<>();for(int i=0;i<all.size();i++)if(selected[i]&&available(manga,all.get(i)))result.add(all.get(i));enqueue(a,manga,all,result);})
            .setNeutralButton("Select range",null).setNegativeButton("Cancel",null).create();dialog.show();
        dialog.getButton(android.app.AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v->{
            LinearLayout range=Ui.vertical(a);range.setPadding(Ui.dp(a,20),Ui.dp(a,12),Ui.dp(a,20),Ui.dp(a,12));range.addView(Ui.text(a,"Choose the first and last chapter in reading order.",14,Ui.TEXT2,false));
            Spinner first=new Spinner(a),last=new Spinner(a);android.widget.ArrayAdapter<String> adapter=new android.widget.ArrayAdapter<>(a,android.R.layout.simple_spinner_dropdown_item,names);first.setAdapter(adapter);last.setAdapter(adapter);last.setSelection(Math.max(0,names.length-1));range.addView(first);range.addView(last);
            Ui.dialog(a).setTitle("Chapter range").setView(range).setPositiveButton("Select",(d,w)->{int start=Math.min(first.getSelectedItemPosition(),last.getSelectedItemPosition()),end=Math.max(first.getSelectedItemPosition(),last.getSelectedItemPosition());for(int i=0;i<selected.length;i++){selected[i]=i>=start&&i<=end;dialog.getListView().setItemChecked(i,selected[i]);}}).setNegativeButton("Cancel",null).show();
        });
    }
    private static void enqueue(MainActivity a,MangaEntry manga,List<ChapterEntry> canonical,List<ChapterEntry> selected){
        if(selected.isEmpty()){Toast.makeText(a,"No new chapters selected",Toast.LENGTH_SHORT).show();return;}
        if(KageApp.get().prefs().downloadImmediately() && Build.VERSION.SDK_INT>=33 && a.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)a.requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},807);
        DownloadManager.get().enqueue(manga,canonical,selected,KageApp.get().prefs().downloadTree(),KageApp.get().prefs().downloadImmediately());
    }
    public static void show(MainActivity a,MangaEntry manga,List<ChapterEntry> chapters,Set<String> completed){
        if(chapters.isEmpty()){Ui.message(a,"Downloads","Wait for the chapter list to load first.");return;}
        List<ChapterEntry> all=readingOrder(manga,chapters),whole=new ArrayList<>(),first=new ArrayList<>(),unread=new ArrayList<>();
        for(int i=0;i<all.size();i++){ChapterEntry ch=all.get(i);if(available(manga,ch)){whole.add(ch);if(i<5)first.add(ch);if(!completed.contains(ch.id)&&unread.size()<5)unread.add(ch);}}
        Dialog dialog=new Dialog(a);ScrollView scroll=new ScrollView(a);LinearLayout col=Ui.vertical(a);col.setPadding(Ui.dp(a,24),Ui.dp(a,24),Ui.dp(a,24),Ui.dp(a,18));col.setBackground(Ui.round(a,Ui.isDark()?0xFF29272E:0xFFF3F1F7,28));scroll.addView(col);
        col.addView(Ui.text(a,"Save manga",24,Ui.TEXT,false));TextView title=Ui.text(a,manga.title,14,Ui.TEXT2,false);title.setPadding(0,Ui.dp(a,16),0,Ui.dp(a,8));col.addView(title);
        RadioGroup options=new RadioGroup(a);String[] labels={"The whole manga","First 5 chapters","Next unread 5 chapters"};
        for(String label:labels){RadioButton b=new RadioButton(a);b.setId(View.generateViewId());b.setText(label);b.setTextSize(16);b.setTextColor(Ui.TEXT);b.setButtonTintList(android.content.res.ColorStateList.valueOf(DownloadStyle.accent()));b.setMinHeight(Ui.dp(a,48));options.addView(b);}
        options.check(options.getChildAt(0).getId());col.addView(options);
        TextView count=Ui.text(a,all.size()+" chapters",12,Ui.TEXT2,false);count.setPadding(Ui.dp(a,36),0,0,Ui.dp(a,4));col.addView(count);
        TextView instruction=Ui.text(a,"You can select chapters to download by long click on item in the chapter list.",12,Ui.TEXT2,false);instruction.setPadding(0,Ui.dp(a,14),0,Ui.dp(a,14));instruction.setOnClickListener(v->{dialog.dismiss();select(a,manga,chapters,null);});col.addView(instruction);
        LinearLayout startRow=Ui.horizontal(a);startRow.setGravity(Gravity.CENTER_VERTICAL);startRow.setMinimumHeight(Ui.dp(a,52));startRow.addView(Ui.text(a,"Start download",16,Ui.TEXT,false),new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1));
        Switch start=Ui.toggle(a,KageApp.get().prefs().downloadImmediately(),(button,on)->KageApp.get().prefs().setDownloadImmediately(on));start.setThumbTintList(android.content.res.ColorStateList.valueOf(DownloadStyle.accent()));start.setTrackTintList(android.content.res.ColorStateList.valueOf(Ui.isDark()?0xFF645877:0xFFD6CCE7));startRow.addView(start);startRow.setOnClickListener(v->start.toggle());col.addView(startRow);
        LinearLayout extras=Ui.vertical(a);extras.setVisibility(View.GONE);
        LinearLayout more=Ui.horizontal(a);more.setGravity(Gravity.CENTER_VERTICAL);more.setMinimumHeight(Ui.dp(a,52));more.addView(Ui.text(a,"More options",16,Ui.TEXT,false),new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1));IconView arrow=new IconView(a,IconView.Kind.CHEVRON_DOWN,Ui.TEXT2);more.addView(arrow,new LinearLayout.LayoutParams(Ui.dp(a,24),Ui.dp(a,24)));col.addView(more);
        LinearLayout folder=Ui.vertical(a);folder.setMinimumHeight(Ui.dp(a,72));TextView folderTitle=Ui.text(a,"Destination directory",16,Ui.TEXT,false);folder.addView(folderTitle);TextView location=Ui.text(a,"",13,Ui.TEXT2,false);Runnable refresh=()->location.setText(DownloadStorage.describe(a,KageApp.get().prefs().downloadTree()));refresh.run();folder.addView(location);folder.setOnClickListener(v->chooseFolder(a,refresh));extras.addView(folder);
        LinearLayout format=Ui.vertical(a);format.setMinimumHeight(Ui.dp(a,64));format.addView(Ui.text(a,"Preferred download format",16,Ui.TEXT,false));format.addView(Ui.text(a,"ZIP",13,Ui.TEXT2,false));format.setOnClickListener(v->Ui.message(a,"Download format","ZIP preserves original image bytes and supports Yomi offline reading."));extras.addView(format);col.addView(extras);
        LinearLayout actions=Ui.horizontal(a);actions.setGravity(Gravity.END);actions.setPadding(0,Ui.dp(a,10),0,0);
        TextView cancel=Ui.text(a,"Cancel",14,DownloadStyle.accent(),true),save=Ui.text(a,"Save",14,DownloadStyle.accent(),true);
        for(TextView button:new TextView[]{cancel,save}){button.setGravity(Gravity.CENTER);button.setMinHeight(Ui.dp(a,48));button.setMinWidth(Ui.dp(a,72));button.setBackground(Ui.interactive(a,0,24));actions.addView(button);}
        cancel.setOnClickListener(v->dialog.dismiss());save.setOnClickListener(v->{int id=options.getCheckedRadioButtonId();List<ChapterEntry> selected=id==options.getChildAt(0).getId()?whole:id==options.getChildAt(1).getId()?first:unread;enqueue(a,manga,all,selected);if(!selected.isEmpty())dialog.dismiss();});col.addView(actions);
        dialog.setContentView(scroll);dialog.show();Window window=dialog.getWindow();if(window!=null){window.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0));int width=Math.min(Ui.screenWidth(a)-Ui.dp(a,48),Ui.dp(a,420)),max=a.getResources().getDisplayMetrics().heightPixels-Ui.dp(a,96);
            Runnable resize=()->{scroll.measure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(max,View.MeasureSpec.AT_MOST));window.setLayout(width,Math.min(max,scroll.getMeasuredHeight()));};resize.run();more.setOnClickListener(v->{boolean open=extras.getVisibility()!=View.VISIBLE;extras.setVisibility(open?View.VISIBLE:View.GONE);arrow.setKind(open?IconView.Kind.CHEVRON_UP:IconView.Kind.CHEVRON_DOWN);resize.run();});}
    }
}
