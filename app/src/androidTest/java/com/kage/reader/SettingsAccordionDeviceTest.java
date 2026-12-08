package com.kage.reader;

import android.test.ActivityInstrumentationTestCase2;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ScrollView;
import android.widget.TextView;
import com.kage.reader.ui.SettingsHomeScreen;
import com.kage.reader.ui.StartupTiming;

/** Device-only regression coverage for real accordion views; compilation is not execution. */
@SuppressWarnings("deprecation")
public final class SettingsAccordionDeviceTest extends ActivityInstrumentationTestCase2<MainActivity> {
    public SettingsAccordionDeviceTest() { super(MainActivity.class); }

    public void testSectionsToggleAndShareOneScrollContainer() throws Throwable {
        final MainActivity activity = getActivity();
        getInstrumentation().waitForIdleSync();
        runTestOnUiThread(() -> {
            View root = new SettingsHomeScreen(activity).getView();
            assertTrue(root instanceof ScrollView);
            for (String title : new String[]{"General", "Reader", "Network preferences", "Library and privacy", "About"}) {
                View header = findTag(root, "settings_section_" + title);
                ViewGroup content = (ViewGroup) findTag(root, "settings_content_" + title);
                assertNotNull(header);
                assertNotNull(content);
                if (content.getVisibility() == View.VISIBLE) header.performClick();
                assertEquals(View.GONE, content.getVisibility());
                assertTrue(header.performClick());
                assertEquals(View.VISIBLE, content.getVisibility());
                assertEquals(1, content.getChildCount());
                assertEquals(0, scrollCount(content));
                int rows = content.getChildCount();
                header.performClick();
                assertEquals(View.GONE, content.getVisibility());
                header.performClick();
                assertEquals(rows, content.getChildCount());
                if ("General".equals(title)) {
                    assertNotNull(findText(content, "Theme"));
                    assertNotNull(findText(content, "Colour scheme"));
                    assertNotNull(findText(content, "Pure black"));
                }
                header.performClick();
            }
        });
    }

    public void testOpeningTimingIsSevenAndAHalfSecondsPlusFade() {
        assertEquals(7500L, StartupTiming.MIN_MS);
        assertEquals(500L, StartupTiming.FADE_MS);
        assertEquals(1L, StartupTiming.remaining(100L, 7599L, true));
        assertEquals(0L, StartupTiming.remaining(100L, 7600L, true));
        assertEquals(32L, StartupTiming.remaining(100L, 10000L, false));
    }

    private static View findTag(View view, String tag) {
        if (tag.equals(view.getTag())) return view;
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                View result = findTag(group.getChildAt(i), tag);
                if (result != null) return result;
            }
        }
        return null;
    }
    private static View findText(View view, String text) {
        if (view instanceof TextView && text.contentEquals(((TextView) view).getText())) return view;
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                View result = findText(group.getChildAt(i), text);
                if (result != null) return result;
            }
        }
        return null;
    }
    private static int scrollCount(View view) {
        int count = view instanceof ScrollView ? 1 : 0;
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) count += scrollCount(group.getChildAt(i));
        }
        return count;
    }
}
