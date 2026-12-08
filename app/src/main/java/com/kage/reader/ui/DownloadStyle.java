package com.kage.reader.ui;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Download surfaces use the same live theme tokens as Library, Settings and Reader. */
public final class DownloadStyle {
    private DownloadStyle() {}
    public static int accent(){return Ui.ACCENT;}
    public static int surface(){return Ui.PANEL;}
    public static GradientDrawable card(Context c){GradientDrawable d=Ui.round(c,Ui.PANEL,16);d.setStroke(Math.max(1,Ui.dp(c,1)),Ui.DIVIDER);return d;}
    public static TextView action(Context c,String label,View.OnClickListener click){return Ui.button(c,label,false,click);}
    public static LinearLayout sheet(Context c,String title) {
        LinearLayout content=Ui.vertical(c);content.setPadding(Ui.dp(c,24),Ui.dp(c,22),Ui.dp(c,24),Ui.dp(c,20));
        content.setBackground(Ui.backgroundPopup(c,18));
        TextView heading=Ui.text(c,title,22,Ui.TEXT,true);heading.setPadding(0,0,0,Ui.dp(c,14));content.addView(heading);
        return content;
    }
    public static void show(Dialog dialog,LinearLayout sheet){Ui.showPopup(dialog,sheet);}
    public static void showExpandable(Dialog dialog,LinearLayout sheet){
        View handle=new View(dialog.getContext());handle.setBackground(Ui.round(dialog.getContext(),Ui.TEXT2,2));LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(Ui.dp(dialog.getContext(),36),Ui.dp(dialog.getContext(),4));p.gravity=Gravity.CENTER_HORIZONTAL;p.bottomMargin=Ui.dp(dialog.getContext(),16);sheet.addView(handle,0,p);Ui.showBottomSheet(dialog,sheet);
    }
    public static View option(Context c,IconView.Kind icon,String label,String detail,View.OnClickListener click) {
        LinearLayout row=Ui.horizontal(c);row.setGravity(Gravity.CENTER_VERTICAL);row.setMinimumHeight(Ui.dp(c,64));row.setPadding(Ui.dp(c,12),Ui.dp(c,8),Ui.dp(c,12),Ui.dp(c,8));row.setBackground(Ui.interactive(c,0x00000000,0));
        LinearLayout text=Ui.vertical(c);text.setPadding(0,0,Ui.dp(c,8),0);text.addView(Ui.text(c,label,15,Ui.TEXT,true));
        if(detail!=null&&!detail.isEmpty()){TextView sub=Ui.text(c,detail,12,Ui.TEXT2,false);sub.setPadding(0,Ui.dp(c,4),0,0);text.addView(sub);}
        row.addView(text,new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1));row.setOnClickListener(click);
        LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(-1,-2);rp.bottomMargin=Ui.dp(c,10);row.setLayoutParams(rp);return row;
    }
    /** Dim outlined dot while pending; filled accent with a soft halo only after verification. */
    public static final class StatusDot extends View {
        private final boolean complete,failed;private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        public StatusDot(Context c,boolean complete,boolean failed){super(c);this.complete=complete;this.failed=failed;setContentDescription(complete?"Downloaded":failed?"Download failed":"Not downloaded");}
        @Override protected void onDraw(Canvas canvas){float x=getWidth()/2f,y=getHeight()/2f,r=Ui.dp(getContext(),4);
            if(complete){paint.setStyle(Paint.Style.FILL);paint.setColor((Ui.CONTROL&0x00FFFFFF)|0x26000000);canvas.drawCircle(x,y,r*1.9f,paint);paint.setColor(Ui.CONTROL);canvas.drawCircle(x,y,r,paint);}
            else{paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(Ui.dp(getContext(),1.5f));paint.setColor(failed?Ui.ERROR:Ui.TEXT2);canvas.drawCircle(x,y,r,paint);}
        }
    }
    public static final class GlobalControl extends View {
        private boolean paused;private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        public GlobalControl(Context c){super(c);paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(Ui.dp(c,2));paint.setStrokeCap(Paint.Cap.ROUND);setPaused(false);}
        public void setPaused(boolean value){paused=value;setContentDescription(value?"Resume all downloads":"Pause all downloads");invalidate();}
        @Override protected void onDraw(Canvas canvas){paint.setColor(Ui.TEXT);float cx=getWidth()/2f,cy=getHeight()/2f,r=Ui.dp(getContext(),10);canvas.drawCircle(cx,cy,r,paint);
            if(paused){android.graphics.Path path=new android.graphics.Path();path.moveTo(cx-r/3,cy-r/2);path.lineTo(cx+r/2,cy);path.lineTo(cx-r/3,cy+r/2);path.close();canvas.drawPath(path,paint);}
            else{canvas.drawLine(cx-r/3,cy-r/2,cx-r/3,cy+r/2,paint);canvas.drawLine(cx+r/3,cy-r/2,cx+r/3,cy+r/2,paint);}
        }
    }
}
