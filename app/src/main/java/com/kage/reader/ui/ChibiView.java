package com.kage.reader.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.provider.Settings;
import android.view.View;
import android.view.animation.LinearInterpolator;
import android.widget.ImageView;
import com.kage.reader.R;
import java.util.Random;

/** Transparent native chibi rig: anchored torso, articulated head/hand, eyes and mouth.
 * It intentionally never animates view translation, scale or alpha. */
public final class ChibiView extends ImageView {
    private static final int COLS=32, ROWS=38;
    private static final int[][] RES={{R.drawable.yomi_boy_base,R.drawable.yomi_boy_eye_l,
            R.drawable.yomi_boy_eye_r,R.drawable.yomi_boy_mouth},
            {R.drawable.yomi_girl_base,R.drawable.yomi_girl_eye_l,
            R.drawable.yomi_girl_eye_r,R.drawable.yomi_girl_mouth}};
    // width,height, neck, falloff, eyes, mouth, hand, browY,crownY, shoulder
    private static final float[][] ANCHORS={{164.0000f,187.0000f,82.0000f,138.0000f,60.0000f,54.0000f,92.0000f,15.0000f,12.0000f,95.0000f,90.0000f,15.0000f,12.0000f,72.0000f,111.0000f,7.0000f,6.0000f,50.0000f,130.0000f,17.0000f,15.0000f,76.0000f,53.0000f,83.0000f,163.0000f},{413.0000f,429.0000f,177.0000f,290.0000f,120.0000f,102.0000f,202.0000f,27.0000f,24.0000f,240.0000f,217.0000f,28.0000f,24.0000f,158.0000f,251.0000f,24.0000f,32.0000f,198.0000f,293.0000f,25.0000f,24.0000f,179.0000f,122.0000f,192.0000f,322.0000f}};
    private static final Bitmap[][] CACHE=new Bitmap[2][4];
    private final Bitmap[] layers;
    private final float[] a;
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final Paint ink=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path curve=new Path();
    private final RectF oval=new RectF();
    private final float[] vertices=new float[(COLS+1)*(ROWS+1)*2];
    private final float[] state=new float[8], point=new float[2];
    private final ChibiMotion.Page page;
    private int action=-1;
    private float phase;
    private ValueAnimator motion;
    private boolean started;

    public ChibiView(Context c) { this(c, ChibiMotion.Page.EMPTY); }
    public ChibiView(Context c, ChibiMotion.Page page) {
        super(c); this.page=page==null?ChibiMotion.Page.EMPTY:page;
        int who=new Random().nextBoolean()?0:1;
        a=ANCHORS[who];
        synchronized(CACHE) {
            if (CACHE[who][0]==null) {
                BitmapFactory.Options options=new BitmapFactory.Options(); options.inScaled=false;
                for(int i=0;i<4;i++) CACHE[who][i]=BitmapFactory.decodeResource(c.getResources(),RES[who][i],options);
            }
            layers=CACHE[who];
        }
        setImageBitmap(layers[0]); // Keep ImageView drawable semantics for compatibility/testing.
        setScaleType(ScaleType.FIT_CENTER);
        setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        setClickable(false); setFocusable(false);
        ink.setColor(0xFF4E3535); ink.setStrokeCap(Paint.Cap.ROUND);
    }
    public int getEmotionIndex() { return action; }
    public boolean isMotionRunning() { return motion!=null && motion.isRunning(); }
    public ChibiMotion.Page getPageKind() { return page; }

    private boolean animationsEnabled() {
        return Settings.Global.getFloat(getContext().getContentResolver(),
                Settings.Global.ANIMATOR_DURATION_SCALE,1f)>0f;
    }
    private void sync() {
        if(layers==null) return; // View superclass can notify visibility during construction.
        if(!isAttachedToWindow() || !isShown() || getWindowVisibility()!=VISIBLE) {
            stop(); started=false; return;
        }
        if(started) return;
        started=true; action=ChibiMotion.choose(page); phase=0f;
        ChibiMotion.sample(action,phase,state); invalidate();
        if(!animationsEnabled()) return;
        motion=ValueAnimator.ofFloat(0f,1f);
        motion.setDuration(ChibiMotion.DURATION[action]);
        motion.setInterpolator(new LinearInterpolator());
        motion.setRepeatCount(ValueAnimator.INFINITE);
        motion.addUpdateListener(v -> {
            if(!animationsEnabled()) { stop(); return; }
            phase=(Float)v.getAnimatedValue(); ChibiMotion.sample(action,phase,state); invalidate();
        });
        motion.start();
    }
    private void stop() {
        if(motion!=null) { ValueAnimator old=motion; motion=null; old.removeAllUpdateListeners(); old.cancel(); }
        phase=0f;
        if(action>=0) ChibiMotion.sample(action,0f,state);
        invalidate();
    }
    /** A smooth spatial blend moves the head around the neck, never the anchored lower body. */
    private void transform(float vx,float vy,float[] out) {
        ChibiMotion.transform(a, state, vx, vy, out);
    }
    @Override protected void onDraw(Canvas canvas) {
        if(layers==null || layers[0]==null || getWidth()==0 || getHeight()==0) return;
        float fit=Math.min(getWidth()/a[0],getHeight()/a[1]);
        int save=canvas.save();
        canvas.translate((getWidth()-a[0]*fit)/2f,(getHeight()-a[1]*fit)/2f);
        canvas.scale(fit,fit);
        int k=0;
        for(int row=0;row<=ROWS;row++) for(int col=0;col<=COLS;col++) {
            transform(a[0]*col/COLS,a[1]*row/ROWS,point);
            vertices[k++]=point[0];vertices[k++]=point[1];
        }
        canvas.drawBitmapMesh(layers[0],COLS,ROWS,vertices,0,null,0,paint);
        drawEye(canvas,1,5); drawEye(canvas,2,9); drawMouth(canvas);
        canvas.restoreToCount(save);
    }
    private void drawEye(Canvas c,int layer,int anchor) {
        transform(a[anchor],a[anchor+1],point);
        int save=c.save();c.translate(point[0],point[1]);c.rotate(state[0]);
        float close=Math.max(.035f,1f-state[3]);
        float widen=Math.max(1f,state[6]);
        c.scale(1f-.12f*Math.abs(state[1]),close*widen);
        Bitmap eye=layers[layer]; c.drawBitmap(eye,-eye.getWidth()/2f,-eye.getHeight()/2f,paint);
        c.restoreToCount(save);
        if(state[3]>.85f) {
            transform(a[anchor],a[anchor+1],point);
            save=c.save();c.translate(point[0],point[1]);c.rotate(state[0]);
            ink.setStyle(Paint.Style.STROKE);ink.setStrokeWidth(Math.max(1f,a[0]*.008f));
            float rx=a[anchor+2]*.85f;
            curve.reset();curve.moveTo(-rx,0);curve.quadTo(0,a[anchor+3]*.20f,rx,0);
            c.drawPath(curve,ink); c.restoreToCount(save);
        }
    }
    private void drawMouth(Canvas c) {
        transform(a[13],a[14],point);
        int save=c.save();c.translate(point[0],point[1]);c.rotate(state[0]);
        float rx=a[15]*.85f,ry=a[16]*.65f;
        boolean smile=action==0 || action==2 || action==6 || action==11 || action==14;
        if(smile) {
            ink.setStyle(Paint.Style.STROKE);ink.setStrokeWidth(Math.max(1f,a[0]*.007f));
            curve.reset();curve.moveTo(-rx,-ry*.1f);curve.quadTo(0,ry*(.5f+state[4]),rx,-ry*.1f);
            c.drawPath(curve,ink);
            if(action==6 && state[4]>.5f) {
                oval.set(-rx*.6f,0,rx*.6f,ry*state[4]);ink.setStyle(Paint.Style.FILL);ink.setColor(0xFF6A3444);c.drawOval(oval,ink);ink.setColor(0xFF4E3535);
            }
        } else if(action==7 || action==8 || action==12 || action==1) {
            ink.setStyle(Paint.Style.STROKE);ink.setStrokeWidth(Math.max(1f,a[0]*.007f));
            curve.reset();curve.moveTo(-rx,ry*.2f);curve.quadTo(0,-ry*.65f,rx,ry*.2f);c.drawPath(curve,ink);
        } else {
            Bitmap mouth=layers[3];c.scale(1f,Math.max(.14f,state[4]));
            c.drawBitmap(mouth,-mouth.getWidth()/2f,-mouth.getHeight()/2f,paint);
        }
        c.restoreToCount(save);
    }
    @Override protected void onAttachedToWindow(){super.onAttachedToWindow();sync();}
    @Override protected void onDetachedFromWindow(){stop();started=false;super.onDetachedFromWindow();}
    @Override protected void onVisibilityChanged(View v,int visibility){super.onVisibilityChanged(v,visibility);sync();}
    @Override protected void onWindowVisibilityChanged(int visibility){super.onWindowVisibilityChanged(visibility);sync();}
}
