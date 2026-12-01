package com.kage.reader;

import android.app.Activity;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;

import com.kage.reader.ui.SplashView;
import com.kage.reader.ui.Ui;

/**
 * Opening animation: the logo is assembled from pixels, then settles and beats in the foreground.
 * The main screen is launched after the animation has played and dissolves in over it.
 *
 * Colours come from {@link Ui}, so the animation follows the saved System / Light / Dark setting.
 */
public final class SplashActivity extends Activity {
    /** Keep the complete opening animation visible before entering the app. */
    private static final long MIN_MS = 2200L;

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
        // Same colour as the animation background, applied before the first frame is drawn.
        getWindow().setBackgroundDrawable(new ColorDrawable(Ui.BG));

        view = new SplashView(this);
        view.setBackgroundColor(Ui.BG);
        setContentView(view);
        Ui.styleSystemBars(this);

        // Keep this activity in the foreground while the opening animation plays.
        // MainActivity is launched after the animation fades, so it cannot cover the splash.
        main.postDelayed(this::finishWhenPossible, MIN_MS);

        // Fetch the search screen's recommendation covers now, while the animation plays.
        com.kage.reader.ui.SearchScreen.warmUp();
    }

    private void finishWhenPossible() {
        if (leaving || isFinishing()) return;
        long shown = System.currentTimeMillis() - startedAt;
        if (shown < MIN_MS) {
            main.postDelayed(this::finishWhenPossible, MIN_MS - shown);
            return;
        }
        leaving = true;
        // No fade-out to a bare background: the library is opened over the still-running animation
        // and dissolves in (see openMainActivity).
        openMainActivity();
    }

    /** Enter the app: the library fades in over the opening animation, which stays opaque beneath. */
    private void openMainActivity() {
        if (isFinishing()) return;
        startActivity(new android.content.Intent(this, MainActivity.class));
        overridePendingTransition(R.anim.yomi_splash_enter, R.anim.yomi_splash_exit);
        finish();
        overridePendingTransition(R.anim.yomi_splash_enter, R.anim.yomi_splash_exit);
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
