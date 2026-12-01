package com.kage.reader.ui;

import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.content.Context;
import android.provider.Settings;
import android.view.View;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.widget.ImageView;
import com.kage.reader.R;
import java.util.Random;

/** Shared decorative empty-state art. No page owns a particular character. */
public final class ChibiView extends ImageView {
    private static final int[] ART = {R.drawable.chibi_1, R.drawable.chibi_2,
            R.drawable.chibi_3, R.drawable.chibi_4, R.drawable.chibi_5, R.drawable.chibi_6};
    private static int next = new Random().nextInt(ART.length);
    private AnimatorSet motion;
    private boolean played;

    public ChibiView(Context context) {
        super(context);
        setScaleType(ScaleType.FIT_CENTER);
        setAdjustViewBounds(true);
        setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        setClickable(false);
        setFocusable(false);
    }

    private void sync() {
        if (!isAttachedToWindow() || !isShown() || getWindowVisibility() != VISIBLE) {
            stop();
            played = false;
            return;
        }
        if (played) return;
        played = true;
        setImageResource(ART[next]);
        next = (next + 1) % ART.length;
        // Honour the system's reduced/disabled animation setting on every supported API.
        if (Settings.Global.getFloat(getContext().getContentResolver(),
                Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f) return;
        ObjectAnimator fade = ObjectAnimator.ofFloat(this, "alpha", 0f, 1f);
        fade.setDuration(280);
        ObjectAnimator bob = ObjectAnimator.ofFloat(this, "translationY", 0f, -Ui.dp(getContext(), 3), 0f);
        bob.setDuration(1400);
        bob.setRepeatCount(1);
        bob.setInterpolator(new AccelerateDecelerateInterpolator());
        motion = new AnimatorSet();
        motion.playTogether(fade, bob);
        motion.start();
    }

    private void stop() {
        if (motion != null) { motion.cancel(); motion = null; }
        setAlpha(1f);
        setTranslationY(0f);
    }

    @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); sync(); }
    @Override protected void onDetachedFromWindow() { stop(); played = false; super.onDetachedFromWindow(); }
    @Override protected void onVisibilityChanged(View changed, int visibility) {
        super.onVisibilityChanged(changed, visibility);
        sync();
    }
    @Override protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        sync();
    }
}
