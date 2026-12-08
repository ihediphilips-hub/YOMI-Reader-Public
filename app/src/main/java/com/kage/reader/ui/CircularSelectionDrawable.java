package com.kage.reader.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;

/** A circular multi-select control. Checkbox semantics and long-drag selection remain unchanged. */
public final class CircularSelectionDrawable extends Drawable {
    private final int size;private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);private final Path tick=new Path();
    public CircularSelectionDrawable(Context c){size=Ui.dp(c,20);}
    @Override public int getIntrinsicWidth(){return size;}
    @Override public int getIntrinsicHeight(){return size;}
    @Override public boolean isStateful(){return true;}
    @Override protected boolean onStateChange(int[] state){invalidateSelf();return true;}
    @Override public void draw(Canvas canvas){boolean checked=false,enabled=false;for(int state:getState()){checked|=state==android.R.attr.state_checked;enabled|=state==android.R.attr.state_enabled;}
        float cx=getBounds().exactCenterX(),cy=getBounds().exactCenterY(),unit=Math.min(getBounds().width(),getBounds().height())/20f;
        paint.setAlpha(enabled?255:110);paint.setStrokeWidth(1.8f*unit);paint.setStyle(Paint.Style.STROKE);paint.setColor(checked?Ui.ACCENT:Ui.TEXT2);canvas.drawCircle(cx,cy,7f*unit,paint);
        if(checked){paint.setStrokeCap(Paint.Cap.ROUND);paint.setStrokeJoin(Paint.Join.ROUND);tick.reset();tick.moveTo(cx-4*unit,cy);tick.lineTo(cx-1*unit,cy+3*unit);tick.lineTo(cx+4.5f*unit,cy-3.5f*unit);canvas.drawPath(tick,paint);}
    }
    @Override public void setAlpha(int alpha){paint.setAlpha(alpha);invalidateSelf();}
    @Override public void setColorFilter(ColorFilter filter){paint.setColorFilter(filter);invalidateSelf();}
    @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
    public static void apply(android.widget.CheckBox box){box.setMinHeight(Ui.dp(box.getContext(),60));box.setPadding(Ui.dp(box.getContext(),8),Ui.dp(box.getContext(),12),Ui.dp(box.getContext(),12),Ui.dp(box.getContext(),12));box.setTextSize(14*Ui.TEXT_SCALE);box.setSingleLine(false);box.setMaxLines(2);box.setEllipsize(android.text.TextUtils.TruncateAt.END);box.setGravity(android.view.Gravity.CENTER_VERTICAL);box.setButtonTintList(null);box.setButtonDrawable(new CircularSelectionDrawable(box.getContext()));box.setCompoundDrawablePadding(Ui.dp(box.getContext(),16));}
}
