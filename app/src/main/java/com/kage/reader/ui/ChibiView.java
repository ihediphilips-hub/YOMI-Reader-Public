package com.kage.reader.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Color;
import android.graphics.PorterDuff;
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
    private static final int[] RES={R.drawable.yomi_boy_base,R.drawable.yomi_girl_base};
    private static final float[][] ANCHORS={{445f,576f,235f,394f,155f,165f,271f,38f,32f,307f,268f,38f,32f,238f,344f,20f,21f,145f,350f,42f,38f,232f,95f,250f,436f},{455f,486f,179f,360f,140f,116f,227f,35f,29f,248f,237f,35f,29f,181f,297f,19f,15f,183f,351f,35f,27f,194f,77f,180f,393f}};
    private static final Bitmap[] CACHE=new Bitmap[2];
    private final Bitmap base;
    private final Bitmap frameBitmap;
    private final Canvas frameCanvas;
    private final int who;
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
        this(c,page,new Random().nextBoolean()?0:1);
    }
    /** Explicit template selection for deterministic render regression tests. */
    public ChibiView(Context c, ChibiMotion.Page page, int template) {
        super(c); this.page=page==null?ChibiMotion.Page.EMPTY:page;
        if(template<0 || template>=RES.length) throw new IllegalArgumentException("Unknown chibi template");
        who=template;
        a=ANCHORS[who];
        synchronized(CACHE) {
            if(CACHE[who]==null) {
                BitmapFactory.Options options=new BitmapFactory.Options(); options.inScaled=false;
                CACHE[who]=BitmapFactory.decodeResource(c.getResources(),RES[who],options);
            }
            base=CACHE[who];
        }
        frameBitmap=Bitmap.createBitmap(base.getWidth(),base.getHeight(),Bitmap.Config.ARGB_8888);
        frameCanvas=new Canvas(frameBitmap);
        setImageBitmap(base); // Drawable compatibility only; onDraw never calls ImageView's renderer.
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
        if(base==null) return; // View superclass can notify visibility during construction.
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
        if(base==null || getWidth()==0 || getHeight()==0) return;
        // Rebuild one complete RGBA frame from scratch. No old face, skin patch, or prior frame is retained.
        frameCanvas.drawColor(Color.TRANSPARENT,PorterDuff.Mode.CLEAR);
        frameCanvas.drawBitmap(base,0f,0f,paint);
        drawEye(frameCanvas,5); drawEye(frameCanvas,9); drawMouth(frameCanvas);
        float fit=Math.min(getWidth()/a[0],getHeight()/a[1]);
        int save=canvas.save();
        canvas.translate((getWidth()-a[0]*fit)/2f,(getHeight()-a[1]*fit)/2f);
        canvas.scale(fit,fit);
        int k=0;
        for(int row=0;row<=ROWS;row++) for(int col=0;col<=COLS;col++) {
            transform(a[0]*col/COLS,a[1]*row/ROWS,point);
            vertices[k++]=point[0];vertices[k++]=point[1];
        }
        // Face and skin share EXACTLY the same mesh: they cannot drift or expose a previous expression.
        canvas.drawBitmapMesh(frameBitmap,COLS,ROWS,vertices,0,null,0,paint);
        canvas.restoreToCount(save);
    }
    private void stroke(int color,float width) { ink.setColor(color);ink.setStyle(Paint.Style.STROKE);ink.setStrokeWidth(width); }
    private void fill(int color) { ink.setColor(color);ink.setStyle(Paint.Style.FILL); }
    private void drawEye(Canvas c,int anchor) {
        float x=a[anchor],y=a[anchor+1],rx=a[anchor+2],ry=a[anchor+3];
        float blink=Math.max(0f,Math.min(1f,state[3]));
        float open=Math.max(0f,1f-blink);
        float width=Math.max(2f,a[0]*.008f);
        int save=c.save();c.translate(x,y);
        // Brows are their own clean strokes, not copies of the template brow pixels.
        stroke(0xFF54413F,width*.8f);
        float lift=state[5]*1.25f;
        curve.reset();curve.moveTo(-rx*.83f,-ry-10f-lift);
        curve.quadTo(0,-ry-15f-lift,rx*.8f,-ry-10f-lift);c.drawPath(curve,ink);
        if(open<.05f) {
            stroke(0xFF3F302F,width);
            curve.reset();curve.moveTo(-rx,0);curve.quadTo(0,ry*.30f,rx,0);c.drawPath(curve,ink);
        } else {
            float ey=ry*open*Math.max(1f,state[6]);
            oval.set(-rx,-ey,rx,ey);fill(0xFFFFF8F3);c.drawOval(oval,ink);
            int clip=c.save();curve.reset();curve.addOval(oval,Path.Direction.CW);c.clipPath(curve);
            float gaze=state[1]*rx*.23f;
            fill(who==0?0xFF736461:0xFFA36D47);
            oval.set(gaze-rx*.59f,-ey*.96f,gaze+rx*.59f,ey*.96f);c.drawOval(oval,ink);
            fill(0xFF302827);oval.set(gaze-rx*.31f,-ey*.78f,gaze+rx*.31f,ey*.78f);c.drawOval(oval,ink);
            fill(0xFFFFFFFF);oval.set(gaze-rx*.31f,-ey*.70f,gaze-rx*.05f,-ey*.31f);c.drawOval(oval,ink);
            oval.set(gaze+rx*.13f,ey*.29f,gaze+rx*.27f,ey*.47f);c.drawOval(oval,ink);
            c.restoreToCount(clip);
            stroke(0xFF3F302F,width);oval.set(-rx,-ey,rx,ey);c.drawOval(oval,ink);
            curve.reset();curve.moveTo(-rx,-ey*.10f);curve.quadTo(0,-ey*1.35f,rx,-ey*.10f);c.drawPath(curve,ink);
        }
        // Soft blush is redrawn once per frame, never copied from the original picture.
        fill(action==2?0x55E9828E:0x22E9828E);
        oval.set(-rx*.92f,ry+9f,rx*.72f,ry+20f);c.drawOval(oval,ink);
        c.restoreToCount(save);
    }
    private void drawMouth(Canvas c) {
        int save=c.save();c.translate(a[13],a[14]);
        float rx=a[15],ry=a[16],w=Math.max(2f,a[0]*.006f);
        boolean smile=action==0 || action==2 || action==6 || action==11 || action==14;
        boolean frown=action==1 || action==7 || action==8 || action==12;
        stroke(0xFF5D3940,w);
        if(smile && !(action==6 && state[4]>.55f)) {
            curve.reset();curve.moveTo(-rx*.8f,0);curve.quadTo(0,ry*(.5f+state[4]*.4f),rx*.8f,0);c.drawPath(curve,ink);
        } else if(frown) {
            curve.reset();curve.moveTo(-rx*.7f,ry*.15f);curve.quadTo(0,-ry*.48f,rx*.7f,ry*.15f);c.drawPath(curve,ink);
        } else {
            float h=ry*Math.max(.18f,state[4]);
            oval.set(-rx*.52f,-h*.75f,rx*.52f,h*.75f);fill(0xFF743F4D);c.drawOval(oval,ink);
            int clip=c.save();curve.reset();curve.addOval(oval,Path.Direction.CW);c.clipPath(curve);
            fill(0xFFE78B9B);oval.set(-rx*.45f,h*.1f,rx*.45f,h*.95f);c.drawOval(oval,ink);c.restoreToCount(clip);
            stroke(0xFF5D3940,w);oval.set(-rx*.52f,-h*.75f,rx*.52f,h*.75f);c.drawOval(oval,ink);
        }
        c.restoreToCount(save);
    }
    @Override protected void onAttachedToWindow(){super.onAttachedToWindow();sync();}
    @Override protected void onDetachedFromWindow(){stop();started=false;super.onDetachedFromWindow();}
    @Override protected void onVisibilityChanged(View v,int visibility){super.onVisibilityChanged(v,visibility);sync();}
    @Override protected void onWindowVisibilityChanged(int visibility){super.onWindowVisibilityChanged(visibility);sync();}
}
