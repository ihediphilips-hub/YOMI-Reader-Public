package com.kage.reader.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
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
 * logo cross-fades to the crisp artwork and settles with a small overshoot, then a soft ring beats
 * outwards from the mark for as long as the shell needs to draw itself.
 */
public final class SplashView extends View {
    private static final float STAGE_W = 390f, STAGE_H = 844f;
    private static final float LOGO_L = 105f, LOGO_T = 302f, LOGO_W = 180f, LOGO_H = 240f;

    private static final float T_LOGO = 0.95f;      // artwork starts settling
    private static final float T_LOGO_FADE = 0.40f; // artwork fade duration
    private static final float T_LOGO_SCALE = 0.60f;// artwork scale duration
    private static final float T_PIX_OUT = 1.10f;   // particles start leaving
    private static final float T_PIX_GONE = 1.45f;  // particles gone
    private static final float T_BEAT = 1.00f;      // heartbeat begins
    private static final float BEAT_CYCLE = 1.30f;

    private static final int RING_COLOR = 0xFFFF0066;

    private final Paint pixelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint artPaint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);
    private final Paint ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final List<Particle> particles = new ArrayList<>();
    private Bitmap art;
    private Rect artSrc;
    private final Random random = new Random(7);

    private float scale = 1f, offsetX = 0f, offsetY = 0f;
    private long startNanos = 0L;
    private boolean running = true;
    private boolean released;
    private float fade = 1f;
    private Runnable onReleased;

    public SplashView(Context context) {
        super(context);
        setLayerType(LAYER_TYPE_HARDWARE, null);
        art = renderArtwork(960);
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
        int step = Math.max(4, art.getWidth() / 80);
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
                p.delay = random.nextFloat() * 0.34f;
                p.duration = 0.55f + random.nextFloat() * 0.32f;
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

    private static float easeOutCubic(float x) {
        return 1f - (float) Math.pow(1f - x, 3);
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
        startNanos = System.nanoTime();
        invalidate();
    }

    @Override
    protected void onDetachedFromWindow() {
        running = false;
        super.onDetachedFromWindow();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float t = startNanos == 0L ? 0f : (System.nanoTime() - startNanos) / 1_000_000_000f;

        canvas.save();
        canvas.translate(offsetX, offsetY);
        canvas.scale(scale, scale);

        // 1. pixels flying into place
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

        // 2. heartbeat rings behind the mark
        if (t >= T_BEAT) {
            float q = (t - T_BEAT) / BEAT_CYCLE;
            float a = q - (float) Math.floor(q);
            float phase = a / 0.75f;
            if (phase < 1f) {
                float radius = easeOutCubic(phase) * 210f;
                ringPaint.setStyle(Paint.Style.STROKE);
                ringPaint.setStrokeWidth(3f * (1f - phase) + 1f);
                ringPaint.setColor(RING_COLOR);
                ringPaint.setAlpha((int) (0.60f * (1f - phase) * 255));
                canvas.drawCircle(LOGO_L + LOGO_W / 2f, LOGO_T + LOGO_H / 2f, radius, ringPaint);
            }
        }

        // 3. the mark itself
        float reveal = clamp01((t - T_LOGO) / T_LOGO_FADE);
        if (reveal > 0f && art != null) {
            float s = 0.80f + 0.20f * easeOutBack(clamp01((t - T_LOGO) / T_LOGO_SCALE));
            float cx = LOGO_L + LOGO_W / 2f, cy = LOGO_T + LOGO_H / 2f;
            RectF dst = new RectF(cx - LOGO_W / 2f * s, cy - LOGO_H / 2f * s,
                    cx + LOGO_W / 2f * s, cy + LOGO_H / 2f * s);
            artPaint.setAlpha((int) (255 * reveal));
            canvas.drawBitmap(art, artSrc, dst, artPaint);
        }

        canvas.restore();

        if (fade < 1f) {
            canvas.drawColor(blendBg(fade));
        }
        if (running) postInvalidateOnAnimation();
    }

    /** Background colour with the fade-out alpha applied, without touching the mark itself. */
    private static int blendBg(float fade) {
        int alpha = (int) (255 * (1f - fade));
        return (alpha << 24) | (Ui.BG | 0xFF000000);
    }

    /** Fades the animation out and reports back; safe to call more than once. */
    public void release(Runnable done) {
        if (released) return;
        released = true;
        onReleased = done;
        final long from = System.currentTimeMillis();
        post(new Runnable() {
            @Override public void run() {
                float k = clamp01((System.currentTimeMillis() - from) / 220f);
                fade = 1f - k;
                invalidate();
                if (k < 1f) postDelayed(this, 16);
                else {
                    running = false;
                    Runnable r = onReleased;
                    onReleased = null;
                    if (r != null) r.run();
                }
            }
        });
    }
}
