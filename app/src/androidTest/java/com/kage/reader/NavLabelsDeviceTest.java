package com.kage.reader;

import android.content.Context;
import android.content.ContextWrapper;
import android.content.SharedPreferences;
import android.test.ActivityInstrumentationTestCase2;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.kage.reader.core.Prefs;

/** 0.7.14 acceptance checks. Compilation alone is not device execution. */
@SuppressWarnings("deprecation")
public final class NavLabelsDeviceTest extends ActivityInstrumentationTestCase2<MainActivity> {
    public NavLabelsDeviceTest() { super(MainActivity.class); }

    public void testUpgradeRestoresNamesOnceWithoutChangingOtherPreferences() {
        final Context target = getInstrumentation().getTargetContext();
        final SharedPreferences isolated = target.getSharedPreferences("nav_labels_test_0714", Context.MODE_PRIVATE);
        Context context = new ContextWrapper(target) {
            @Override public Context getApplicationContext() { return this; }
            @Override public SharedPreferences getSharedPreferences(String name, int mode) { return isolated; }
        };
        try {
            isolated.edit().clear().putBoolean("nav_labels", false)
                    .putBoolean("soft_dark_default_v1", true)
                    .putInt("theme_accent", Prefs.ACCENT_VIOLET).putInt("start_tab", 3)
                    .putBoolean("updates_dot", false).putBoolean("pure_black", true).commit();
            Prefs prefs = new Prefs(context);
            assertTrue(prefs.navLabels());
            assertTrue(isolated.getBoolean("nav_labels_restored_0714", false));
            assertEquals(Prefs.ACCENT_VIOLET, prefs.accent());
            assertEquals(3, prefs.startTab());
            assertFalse(prefs.updatesDot());
            assertTrue(prefs.pureBlack());
            prefs.setNavLabels(false);
            assertFalse(new Prefs(context).navLabels());
            isolated.edit().clear().commit();
            assertTrue(new Prefs(context).navLabels());
        } finally { isolated.edit().clear().commit(); }
    }

    public void testAllFiveNamesAreVisibleUnderTheirIconsAndTabsStillNavigate() throws Throwable {
        final MainActivity activity = getActivity();
        final Prefs prefs = KageApp.get().prefs();
        final boolean saved = prefs.navLabels();
        final String[] names = {"Library", "Updates", "History", "Browse", "Settings"};
        runTestOnUiThread(() -> {
            try {
                prefs.setNavLabels(true);
                activity.showTab(0);
                java.lang.reflect.Field field = MainActivity.class.getDeclaredField("nav");
                field.setAccessible(true);
                LinearLayout nav = (LinearLayout) field.get(activity);
                assertEquals(View.VISIBLE, nav.getVisibility());
                assertEquals(5, nav.getChildCount());
                for (int i = 0; i < names.length; i++) {
                    ViewGroup item = (ViewGroup) nav.getChildAt(i);
                    assertEquals(2, item.getChildCount());
                    assertTrue(item.getChildAt(1) instanceof TextView);
                    TextView label = (TextView) item.getChildAt(1);
                    assertEquals(names[i], label.getText().toString());
                    assertEquals(View.VISIBLE, label.getVisibility());
                }
                for (int i = 1; i < names.length; i++) {
                    assertTrue(nav.getChildAt(i).performClick());
                    assertTrue(nav.getChildAt(i).isSelected());
                    assertEquals(names[i] + ", selected", nav.getChildAt(i).getContentDescription().toString());
                }
            } catch (ReflectiveOperationException error) { throw new AssertionError(error); }
            finally { prefs.setNavLabels(saved); activity.showTab(0); }
        });
    }
}
