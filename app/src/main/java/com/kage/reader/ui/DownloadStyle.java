package com.kage.reader.ui;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.TextView;

/** Reference download surfaces and controls; dark-mode equivalents do not change the app palette. */
public final class DownloadStyle {
    private DownloadStyle(){}
    public static int accent(){return Ui.isDark()?0xFFD0BCFF:0xFF65558F;}
    public static int surface(){return Ui.isDark()?0xFF242328:0xFFF0EFF4;}
    public static GradientDrawable card(Context c){return Ui.round(c,surface(),20);}
    public static TextView action(Context c,String label,View.OnClickListener click){
        TextView text=Ui.text(c,label,14,accent(),true);text.setGravity(Gravity.CENTER);text.setMinHeight(Ui.dp(c,48));text.setMinWidth(Ui.dp(c,88));text.setPadding(Ui.dp(c,16),0,Ui.dp(c,16),0);
        GradientDrawable bg=Ui.round(c,0,24);bg.setStroke(Math.max(1,Ui.dp(c,1)),Ui.isDark()?0xFF8F8999:0xFF79747E);text.setBackground(bg);text.setOnClickListener(click);return text;
    }
    public static final class GlobalControl extends View {
        private boolean paused;private final android.graphics.Paint paint=new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        public GlobalControl(Context context){super(context);paint.setStyle(android.graphics.Paint.Style.STROKE);paint.setStrokeWidth(Ui.dp(context,2));paint.setStrokeCap(android.graphics.Paint.Cap.ROUND);setPaused(false);}
        public void setPaused(boolean value){paused=value;setContentDescription(value?"Resume all downloads":"Pause all downloads");invalidate();}
        @Override protected void onDraw(android.graphics.Canvas canvas){super.onDraw(canvas);paint.setColor(Ui.TEXT);float cx=getWidth()/2f,cy=getHeight()/2f,r=Ui.dp(getContext(),10);canvas.drawCircle(cx,cy,r,paint);
            if(paused){android.graphics.Path path=new android.graphics.Path();path.moveTo(cx-r/3,cy-r/2);path.lineTo(cx+r/2,cy);path.lineTo(cx-r/3,cy+r/2);path.close();canvas.drawPath(path,paint);}
            else{canvas.drawLine(cx-r/3,cy-r/2,cx-r/3,cy+r/2,paint);canvas.drawLine(cx+r/3,cy-r/2,cx+r/3,cy+r/2,paint);}
        }
    }
}
