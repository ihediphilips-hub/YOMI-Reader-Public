package com.kage.reader;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Color;
import android.test.ActivityInstrumentationTestCase2;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.kage.reader.core.Prefs;
import com.kage.reader.ui.ChibiView;
import com.kage.reader.ui.Ui;

/** Must run on a device/emulator. APK compilation alone does not execute these assertions. */
@SuppressWarnings("deprecation")
public final class ChibiThemeDeviceTest extends ActivityInstrumentationTestCase2<MainActivity> {
    public ChibiThemeDeviceTest() { super(MainActivity.class); }

    public void testPureCanvasForAllThemesAndAccents() throws Throwable {
        final MainActivity activity = getActivity();
        runTestOnUiThread(() -> {
            Prefs prefs = KageApp.get().prefs();
            int originalMode = prefs.themeMode(), originalAccent = prefs.accent();
            boolean originalBlack = prefs.pureBlack();
            try {
                for (int accent : new int[]{Prefs.ACCENT_ROSE, Prefs.ACCENT_OCEAN, Prefs.ACCENT_DYNAMIC}) {
                    prefs.setAccent(accent);
                    for (boolean black : new boolean[]{false, true}) {
                        prefs.setPureBlack(black);
                        prefs.setThemeMode(Prefs.THEME_LIGHT);
                        Ui.applyTheme(activity);
                        assertFalse(Ui.isDark());
                        assertEquals(Color.WHITE, Ui.BG);
                        assertEquals(Ui.BG, Ui.NAV);
                        prefs.setThemeMode(Prefs.THEME_DARK);
                        Ui.applyTheme(activity);
                        assertTrue(Ui.isDark());
                        assertEquals(Color.BLACK, Ui.BG);
                        assertEquals(Ui.BG, Ui.NAV);
                        prefs.setThemeMode(Prefs.THEME_SYSTEM);
                        for (int night : new int[]{Configuration.UI_MODE_NIGHT_NO, Configuration.UI_MODE_NIGHT_YES}) {
                            Configuration cfg = new Configuration(activity.getResources().getConfiguration());
                            cfg.uiMode = (cfg.uiMode & ~Configuration.UI_MODE_NIGHT_MASK) | night;
                            Context themed = activity.createConfigurationContext(cfg);
                            Ui.applyTheme(themed);
                            assertEquals(night == Configuration.UI_MODE_NIGHT_YES ? Color.BLACK : Color.WHITE, Ui.BG);
                            assertEquals(Ui.BG, Ui.NAV);
                        }
                    }
                }
            } finally {
                prefs.setThemeMode(originalMode);
                prefs.setAccent(originalAccent);
                prefs.setPureBlack(originalBlack);
                Ui.applyTheme(activity);
            }
        });
    }

    public void testCompactEmptyStateHidesAndStopsWithItsParent() throws Throwable {
        final MainActivity activity = getActivity();
        runTestOnUiThread(() -> {
            ViewGroup content = activity.findViewById(android.R.id.content);
            LinearLayout state = Ui.emptyFace(activity, "obsolete emoticon", "No bookmarks yet.");
            content.addView(state, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT));
            try {
                assertEquals(1, state.getChildCount());
                assertTrue(state.getChildAt(0) instanceof ChibiView);
                ChibiView art = (ChibiView) state.getChildAt(0);
                assertNotNull("Art loaded when attached", art.getDrawable());
                assertTrue(art.getLayoutParams().width <= Ui.dp(activity, 88));
                assertEquals(art.getLayoutParams().width, art.getLayoutParams().height);
                assertEquals(com.kage.reader.ui.ChibiMotion.Page.WELCOME, art.getPageKind());
                assertTrue(com.kage.reader.ui.ChibiMotion.allowed(art.getPageKind(), art.getEmotionIndex()));
                state.setVisibility(View.GONE);
                assertFalse(art.isShown());
                assertFalse(art.isMotionRunning());
                assertEquals(0f, art.getTranslationY());
                assertEquals(1f, art.getAlpha());
                state.setVisibility(View.VISIBLE);
                assertNotNull(art.getDrawable());
                assertTrue(art.isShown());
            } finally {
                content.removeView(state);
            }
        });
    }
}
