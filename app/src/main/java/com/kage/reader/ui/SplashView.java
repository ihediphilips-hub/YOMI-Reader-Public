package com.kage.reader.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.view.View;

import com.kage.reader.R;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * The opening animation, drawn natively so it starts on the first frame and follows the app theme.
 *
 * Timeline (seconds): particles fly in from the screen edges and assemble the logo, the assembled
 * logo cross-fades to the crisp artwork and settles with a small overshoot, the mark then breathes
 * gently for the rest of the seven-and-a-half second opening, and the whole overlay fades directly
 * into the ready app. There is no expanding ring.
 */
public final class SplashView extends View {
    private static final float STAGE_W = 390f, STAGE_H = 844f;
    private static final float LOGO_L = 139f, LOGO_T = 347f, LOGO_W = 112f, LOGO_H = 150f;

    private static final float T_LOGO = 2.50f;      // artwork starts settling
    private static final float T_LOGO_FADE = 0.60f; // artwork fade duration
    private static final float T_LOGO_SCALE = 0.80f;// artwork scale duration
    private static final float T_PIX_OUT = 2.90f;   // particles start leaving
    private static final float T_PIX_GONE = 3.30f;  // particles gone
    private static final float T_BREATHE = 3.20f;   // idle heartbeat of the mark
    private static final float BREATHE_CYCLE = 2.40f;

    private final Paint pixelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint artPaint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);

    private final List<Particle> particles = new ArrayList<>();
    private Bitmap art;
    private Rect artSrc;
    private final Random random = new Random(7);

    private float scale = 1f, offsetX = 0f, offsetY = 0f;
    private long startNanos = 0L;
    private boolean running;
    private long firstFrameAt;
    private final RectF artDst = new RectF();
    private boolean released;
    private Runnable onReleased;

    public SplashView(Context context) {
        super(context);
        setLayerType(LAYER_TYPE_HARDWARE, null);
        // Match the displayed mark's density, not a fixed megapixel-sized texture.
        int size = Math.max(320, Math.min(640,
                Math.round(160 * getResources().getDisplayMetrics().density)));
        art = renderArtwork(size);
        buildParticles();
    }

    /** Draws the app mark into a square bitmap and remembers its visible bounds. */
    private Bitmap renderArtwork(int size) {
        Bitmap bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        Drawable d = getResources().getDrawable(R.drawable.ic_launcher_foreground, null);
        if (d != null) {
            d.setBounds(0, 0, size, size);
            d.draw(c);
        }
        artSrc = contentBounds(bmp);
        if (artSrc == null) artSrc = new Rect(0, 0, size, size);
        return bmp;
    }

    private static Rect contentBounds(Bitmap bmp) {
        int w = bmp.getWidth(), h = bmp.getHeight();
        int left = w, top = h, right = -1, bottom = -1;
        int[] row = new int[w];
        for (int y = 0; y < h; y += 2) {
            bmp.getPixels(row, 0, w, 0, y, w, 1);
            for (int x = 0; x < w; x += 2) {
                if ((row[x] >>> 24) > 40) {
                    if (x < left) left = x;
                    if (x > right) right = x;
                    if (y < top) top = y;
                    if (y > bottom) bottom = y;
                }
            }
        }
        if (right < 0 || bottom < 0) return null;
        return new Rect(left, top, Math.min(w, right + 2), Math.min(h, bottom + 2));
    }

    private void buildParticles() {
        particles.clear();
        if (art == null) return;
        int step = Math.max(4, art.getWidth() / 64);
        int[] row = new int[art.getWidth()];
        for (int y = artSrc.top; y < artSrc.bottom; y += step) {
            art.getPixels(row, 0, art.getWidth(), 0, y, art.getWidth(), 1);
            for (int x = artSrc.left; x < artSrc.right; x += step) {
                int c = row[x];
                if ((c >>> 24) < 200) continue;
                Particle p = new Particle();
                p.color = c;
                p.tx = LOGO_L + (x - artSrc.left) / (float) artSrc.width() * LOGO_W;
                p.ty = LOGO_T + (y - artSrc.top) / (float) artSrc.height() * LOGO_H;
                p.size = Math.max(1.1f, step / (float) artSrc.width() * LOGO_W);
                int side = random.nextInt(4);
                float margin = 24f + random.nextFloat() * 70f;
                if (side == 0) { p.sx = random.nextFloat() * STAGE_W; p.sy = -margin; }
                else if (side == 1) { p.sx = random.nextFloat() * STAGE_W; p.sy = STAGE_H + margin; }
                else if (side == 2) { p.sx = -margin; p.sy = random.nextFloat() * STAGE_H; }
                else { p.sx = STAGE_W + margin; p.sy = random.nextFloat() * STAGE_H; }
                // Spread the flight across the first two seconds so the opening reads as motion, not a static logo.
                p.delay = random.nextFloat() * 1.10f;
                p.duration = 0.95f + random.nextFloat() * 0.55f;
                particles.add(p);
            }
        }
    }

    private static final class Particle {
        float sx, sy, tx, ty, size, delay, duration;
        int color;
    }

    private static float clamp01(float v) { return v < 0f ? 0f : (v > 1f ? 1f : v); }

    private static float easeInOut(float x) {
        return x < 0.5f ? 4f * x * x * x : 1f - (float) Math.pow(-2f * x + 2f, 3) / 2f;
    }

    private static float easeOutBack(float x) {
        float c1 = 1.70158f, c3 = c1 + 1f;
        return 1f + c3 * (float) Math.pow(x - 1f, 3) + c1 * (float) Math.pow(x - 1f, 2);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        scale = Math.min(w / STAGE_W, h / STAGE_H);
        offsetX = (w - STAGE_W * scale) / 2f;
        offsetY = (h - STAGE_H * scale) / 2f;
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        running = true;
        if (startNanos == 0L) startNanos = System.nanoTime();
        invalidate();
    }

    @Override
    protected void onDetachedFromWindow() {
        stop();
        super.onDetachedFromWindow();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (firstFrameAt == 0L) firstFrameAt = android.os.SystemClock.uptimeMillis();
        float t = startNanos == 0L ? 0f : (System.nanoTime() - startNanos) / 1_000_000_000f;

        canvas.save();
        canvas.translate(offsetX, offsetY);
        canvas.scale(scale, scale);

        // 1. pixels flying into place, then dissolving into the crisp mark
        float pixelAlpha = 1f - clamp01((t - T_PIX_OUT) / (T_PIX_GONE - T_PIX_OUT));
        if (pixelAlpha > 0f) {
            for (int i = 0, n = particles.size(); i < n; i++) {
                Particle p = particles.get(i);
                float u = clamp01((t - p.delay) / p.duration);
                if (u <= 0f) continue;
                float e = easeInOut(u);
                float x = p.sx + (p.tx - p.sx) * e;
                float y = p.sy + (p.ty - p.sy) * e;
                pixelPaint.setColor(p.color);
                pixelPaint.setAlpha((int) (255 * pixelAlpha));
                canvas.drawRect(x, y, x + p.size, y + p.size, pixelPaint);
            }
        }

        // 2. the mark itself, breathing softly until the shell is ready
        float reveal = clamp01((t - T_LOGO) / T_LOGO_FADE);
        if (reveal > 0f && art != null) {
            float s = 0.80f + 0.20f * easeOutBack(clamp01((t - T_LOGO) / T_LOGO_SCALE));
            float lift = 0f;
            if (t > T_BREATHE) {
                float angle = (float) (2 * Math.PI) * (t - T_BREATHE) / BREATHE_CYCLE;
                s *= 1f + 0.022f * (float) Math.sin(angle);
                lift = 2.5f * (float) Math.sin(angle);
            }
            float cx = LOGO_L + LOGO_W / 2f, cy = LOGO_T + LOGO_H / 2f + lift;
            artDst.set(cx - LOGO_W / 2f * s, cy - LOGO_H / 2f * s,
                    cx + LOGO_W / 2f * s, cy + LOGO_H / 2f * s);
            artPaint.setAlpha((int) (255 * reveal));
            canvas.drawBitmap(art, artSrc, artDst, artPaint);
        }

        canvas.restore();

        if (running && getWindowVisibility() == VISIBLE) postInvalidateOnAnimation();
    }

    public long firstFrameAt() { return firstFrameAt; }

    @Override protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        if (visibility == VISIBLE && running) postInvalidateOnAnimation();
    }

    /** Stops animation and drops callbacks when the window is destroyed. */
    public void stop() {
        running = false;
        onReleased = null;
        animate().setListener(null);
        animate().cancel();
    }

    /** Fade the entire overlay, including its background, revealing the already-drawn shell. */
    public void release(Runnable done) {
        if (released) return;
        released = true;
        onReleased = done;
        animate().alpha(0f).setDuration(StartupTiming.FADE_MS)
                .setInterpolator(new android.view.animation.AccelerateDecelerateInterpolator())
                .setListener(new android.animation.AnimatorListenerAdapter() {
                    private boolean cancelled;
                    @Override public void onAnimationCancel(android.animation.Animator animation) {
                        cancelled = true;
                    }
                    @Override public void onAnimationEnd(android.animation.Animator animation) {
                        running = false;
                        Runnable callback = onReleased;
                        onReleased = null;
                        if (!cancelled && callback != null) callback.run();
                    }
                }).start();
    }
}
