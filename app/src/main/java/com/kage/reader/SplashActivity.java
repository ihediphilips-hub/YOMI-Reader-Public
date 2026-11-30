package com.kage.reader;

import android.app.Activity;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.WindowManager;

import com.kage.reader.ui.SplashView;
import com.kage.reader.ui.Ui;

/**
 * Opening animation: the logo is assembled from pixels, then settles and beats until the shell is
 * ready. The main screen is started immediately underneath so nothing is waited for twice.
 *
 * Colours come from {@link Ui}, so the animation follows the saved System / Light / Dark setting.
 */
public final class SplashActivity extends Activity {
    /** Shortest time the animation is shown, so it never flashes away. */
    private static final long MIN_MS = 1600L;
    /** Hard cap: the shell has this long before the splash steps aside regardless. */
    private static final long MAX_MS = 3600L;

    private static SplashActivity current;

    private SplashView view;
    private final Handler main = new Handler(Looper.getMainLooper());
    private long startedAt;
    private boolean leaving;

    /** Called by the shell once it has actually laid out its first screen. */
    public static void shellReady() {
        SplashActivity s = current;
        if (s != null) s.finishWhenPossible();
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Ui.applyTheme(this);
        current = this;
        startedAt = System.currentTimeMillis();
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        // Same colour as the animation background, applied before the first frame is drawn.
        getWindow().setBackgroundDrawable(new ColorDrawable(Ui.BG));

        view = new SplashView(this);
        view.setBackgroundColor(Ui.BG);
        setContentView(view);
        Ui.styleSystemBars(this);

        // The real screen loads behind the animation instead of after it.
        startActivity(new android.content.Intent(this, MainActivity.class));
        overridePendingTransition(0, 0);

        main.postDelayed(this::finishWhenPossible, MAX_MS);
    }

    private void finishWhenPossible() {
        if (leaving || isFinishing()) return;
        long shown = System.currentTimeMillis() - startedAt;
        if (shown < MIN_MS) {
            main.postDelayed(this::finishWhenPossible, MIN_MS - shown);
            return;
        }
        leaving = true;
        if (view != null) view.release(() -> {
            finish();
            overridePendingTransition(0, 0);
        });
        else finish();
    }

    @Override
    protected void onDestroy() {
        if (current == this) current = null;
        main.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        // The opening animation is not a screen the reader can go back from.
    }
}
