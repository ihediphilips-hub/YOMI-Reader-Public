package com.kage.reader;

import android.test.ActivityInstrumentationTestCase2;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.ListView;
import com.kage.reader.ui.BrowseScreen;
import com.kage.reader.ui.Ui;

/** Requires a device/emulator. Compilation alone is not a layout/scroll pass. */
@SuppressWarnings("deprecation")
public final class BrowseLayoutDeviceTest extends ActivityInstrumentationTestCase2<MainActivity> {
    public BrowseLayoutDeviceTest() { super(MainActivity.class); }

    public void testSourceBoxSizeAndScrollingControls() throws Throwable {
        final MainActivity activity = getActivity();
        runTestOnUiThread(() -> {
            KageApp.get().prefs().setSourcePreset("");
            activity.showTab(3);
        });
        getInstrumentation().waitForIdleSync();
        final View root = activity.getWindow().getDecorView();
        final ListView list = (ListView) root.findViewWithTag("browse-source-list");
        assertNotNull(list);
        final View controls = root.findViewWithTag("browse-controls");
        assertNotNull(controls);
        assertTrue(isDescendant(controls, list));
        final ViewGroup logo = (ViewGroup) root.findViewWithTag("browse-source-logo");
        assertNotNull(logo);
        assertEquals(Ui.dp(activity, 72), logo.getWidth());
        assertEquals(Ui.dp(activity, 72), logo.getHeight());
        assertEquals(72, BrowseScreen.SOURCE_LOGO_SIZE_DP);
        ImageView image = (ImageView) logo.getChildAt(0);
        assertEquals(ImageView.ScaleType.CENTER_CROP, image.getScaleType());
        assertEquals(0, image.getPaddingLeft());
        assertEquals(0, image.getPaddingTop());
        assertEquals(logo.getWidth(), image.getWidth());
        assertEquals(logo.getHeight(), image.getHeight());
        assertTrue(logo.getClipToOutline());
        runTestOnUiThread(() -> list.setSelection(15));
        getInstrumentation().waitForIdleSync();
        assertTrue("Scrolled away from header", list.getFirstVisiblePosition() > 2);
        assertFalse("Browse controls must not remain visible", controls.getGlobalVisibleRect(new android.graphics.Rect()));
        runTestOnUiThread(() -> list.setSelection(0));
        getInstrumentation().waitForIdleSync();
        assertEquals(0, list.getFirstVisiblePosition());
        assertTrue(controls.getGlobalVisibleRect(new android.graphics.Rect()));
    }

    private static boolean isDescendant(View view, ViewGroup ancestor) {
        android.view.ViewParent p = view.getParent();
        while (p != null) { if (p == ancestor) return true; p = p.getParent(); }
        return false;
    }
}
