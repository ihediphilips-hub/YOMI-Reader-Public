package com.kage.reader.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

/** Line-art cog drawn on the same 24x24 grid as IconView, used for the Settings tab. */
public final class GearIconView extends View {
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path cog = new Path();

    public GearIconView(Context context, int color) {
        super(context);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(1.9f);
        stroke.setStrokeCap(Paint.Cap.ROUND);
        stroke.setStrokeJoin(Paint.Join.ROUND);
        stroke.setColor(color);
        setContentDescription("Settings");

        final int teeth = 8;
        final float cx = 12f, cy = 12f, outer = 10f, inner = 7.6f;
        final double step = 2 * Math.PI / teeth;
        final double innerHalf = 0.30, outerHalf = 0.20;
        boolean first = true;
        for (int k = 0; k < teeth; k++) {
            double a = k * step;
            double[] angles = {a - innerHalf, a - outerHalf, a + outerHalf, a + innerHalf};
            float[] radii = {inner, outer, outer, inner};
            for (int j = 0; j < 4; j++) {
                float x = cx + (float) (radii[j] * Math.cos(angles[j]));
                float y = cy + (float) (radii[j] * Math.sin(angles[j]));
                if (first) {
                    cog.moveTo(x, y);
                    first = false;
                } else {
                    cog.lineTo(x, y);
                }
            }
        }
        cog.close();
        cog.addCircle(cx, cy, 3.2f, Path.Direction.CW);
    }

    public void setColor(int color) {
        stroke.setColor(color);
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth() - getPaddingLeft() - getPaddingRight();
        float h = getHeight() - getPaddingTop() - getPaddingBottom();
        float size = Math.min(w, h);
        if (size <= 0) return;
        c.save();
        c.translate(getPaddingLeft() + (w - size) / 2f, getPaddingTop() + (h - size) / 2f);
        c.scale(size / 24f, size / 24f);
        c.drawPath(cog, stroke);
        c.restore();
    }
}
