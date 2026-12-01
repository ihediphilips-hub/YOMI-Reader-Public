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
    /** A poisoned previous frame must never affect the next frame: every mood, both templates. */
    public void testNoPriorFrameOrTemplateFaceLeaksIntoAnimations() throws Throwable {
        final MainActivity activity=getActivity();
        runTestOnUiThread(() -> {
            try {
                java.lang.reflect.Field stateField=ChibiView.class.getDeclaredField("state");
                java.lang.reflect.Field actionField=ChibiView.class.getDeclaredField("action");
                java.lang.reflect.Field frameField=ChibiView.class.getDeclaredField("frameBitmap");
                java.lang.reflect.Field baseField=ChibiView.class.getDeclaredField("base");
                java.lang.reflect.Field anchorsField=ChibiView.class.getDeclaredField("a");
                for(java.lang.reflect.Field field:new java.lang.reflect.Field[]{stateField,actionField,frameField,baseField,anchorsField}) field.setAccessible(true);
                for(int who=0;who<2;who++) {
                    ChibiView art=new ChibiView(activity,com.kage.reader.ui.ChibiMotion.Page.EMPTY,who);
                    art.layout(0,0,176,176);
                    android.graphics.Bitmap output=android.graphics.Bitmap.createBitmap(176,176,android.graphics.Bitmap.Config.ARGB_8888);
                    android.graphics.Canvas canvas=new android.graphics.Canvas(output);
                    android.graphics.Bitmap frame=(android.graphics.Bitmap)frameField.get(art);
                    android.graphics.Bitmap base=(android.graphics.Bitmap)baseField.get(art);
                    float[] anchors=(float[])anchorsField.get(art);
                    // Animation bases must contain blank skin, not the original eyes/mouth.
                    for(int k:new int[]{5,9,13}) {
                        int x=(int)anchors[k],y=(int)anchors[k+1],rx=(int)anchors[k+2],ry=(int)anchors[k+3];
                        for(int yy=y-ry;yy<y+ry;yy++) for(int xx=x-rx;xx<x+rx;xx++) {
                            int pixel=base.getPixel(xx,yy);
                            assertTrue("Template feature remains in blank base", Math.max(Color.red(pixel),Math.max(Color.green(pixel),Color.blue(pixel)))>=140 || Color.alpha(pixel)<220);
                        }
                    }
                    int[] expected=new int[frame.getWidth()*frame.getHeight()],actual=new int[expected.length];
                    for(int mood=0;mood<com.kage.reader.ui.ChibiMotion.COUNT;mood++) {
                        actionField.setInt(art,mood);
                        for(float phase:new float[]{0f,.25f,.5f,.75f,1f}) {
                            com.kage.reader.ui.ChibiMotion.sample(mood,phase,(float[])stateField.get(art));
                            art.draw(canvas);
                            frame.getPixels(expected,0,frame.getWidth(),0,0,frame.getWidth(),frame.getHeight());
                            frame.eraseColor(Color.MAGENTA); // Intentional poison: simulates any prior image/frame.
                            art.draw(canvas);
                            frame.getPixels(actual,0,frame.getWidth(),0,0,frame.getWidth(),frame.getHeight());
                            assertTrue("Old frame leaked: template="+who+" mood="+mood,java.util.Arrays.equals(expected,actual));
                            assertEquals(0,Color.alpha(frame.getPixel(0,0)));
                        }
                    }
                    output.recycle();
                }
            } catch(ReflectiveOperationException error) { throw new AssertionError(error); }
        });
    }

}
