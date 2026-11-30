package com.kage.reader.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

/**
 * The Yomi logo drawn as vector paths, so it stays sharp at any size and needs no image file.
 * Coordinates are in the logo's own space (x 245..476, y 647..954).
 */
public final class YomiMarkView extends View {
    private static final String[] D = {
            "M257 647H309Q321 647 321 659V740L375 812Q388 828 371 838H312Q305 838 299 831L248 766Q245 762 245 757V659Q245 647 257 647Z",
            "M257 647H309Q321 647 321 659V752L245 662V659Q245 647 257 647Z",
            "M321 740L375 812Q388 828 371 838H338Q322 822 321 790Z",
            "M411 647H463Q475 647 475 659V850Q475 856 471 861L413 940Q406 953 392 953H337Q320 953 325 937L399 835V659Q399 647 411 647Z",
            "M475 745V850Q475 856 471 861L413 940Q406 953 392 953H380Q399 935 399 900V845Z",
            "M399 833L325 937Q320 953 337 953H380Q399 935 399 900Z"};
    private static final int[] COLORS = {
            0xFFB8004F, 0xFFFF0090, 0xFFFFA8E8, 0xFFFF0860, 0xFFB8003F, 0xFFFFA6BF};

    private final Path[] paths = new Path[D.length];
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public YomiMarkView(Context c) {
        super(c);
        for (int i = 0; i < D.length; i++) paths[i] = parse(D[i]);
    }

    /** Minimal parser for the absolute M, H, V, L, Q and Z commands used above. */
    private static Path parse(String d) {
        Path p = new Path();
        float x = 0, y = 0;
        int i = 0;
        while (i < d.length()) {
            char cmd = d.charAt(i++);
            if (cmd == 'Z') {
                p.close();
                continue;
            }
            int n = cmd == 'Q' ? 4 : cmd == 'M' || cmd == 'L' ? 2 : 1;
            float[] v = new float[n];
            for (int k = 0; k < n; k++) {
                while (d.charAt(i) == ' ') i++;
                int j = i;
                while (j < d.length() && (Character.isDigit(d.charAt(j)) || d.charAt(j) == '.')) j++;
                v[k] = Float.parseFloat(d.substring(i, j));
                i = j;
            }
            switch (cmd) {
                case 'M': p.moveTo(v[0], v[1]); x = v[0]; y = v[1]; break;
                case 'L': p.lineTo(v[0], v[1]); x = v[0]; y = v[1]; break;
                case 'H': p.lineTo(v[0], y); x = v[0]; break;
                case 'V': p.lineTo(x, v[0]); y = v[0]; break;
                case 'Q': p.quadTo(v[0], v[1], v[2], v[3]); x = v[2]; y = v[3]; break;
                default: break;
            }
        }
        return p;
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = 231f, h = 307f;                       // logo bounds
        float s = Math.min(getWidth() / w, getHeight() / h);
        c.save();
        c.translate((getWidth() - w * s) / 2f, (getHeight() - h * s) / 2f);
        c.scale(s, s);
        c.translate(-245f, -647f);
        for (int i = 0; i < paths.length; i++) {
            paint.setColor(COLORS[i]);
            c.drawPath(paths[i], paint);
        }
        c.restore();
    }
}
