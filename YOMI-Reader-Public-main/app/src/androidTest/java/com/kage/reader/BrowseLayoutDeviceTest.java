package com.kage.reader;

import android.test.ActivityInstrumentationTestCase2;
import android.view.View;
import android.widget.ListView;

/** Requires a device/emulator. Compilation alone is not a layout/scroll pass. */
@SuppressWarnings("deprecation")
public final class BrowseLayoutDeviceTest extends ActivityInstrumentationTestCase2<MainActivity> {
    public BrowseLayoutDeviceTest() { super(MainActivity.class); }

    /** Browse shows the Sources / Plugins tabs over one scrolling list with source rows. */
    public void testBrowseListsSourcesAndScrolls() throws Throwable {
        final MainActivity activity = getActivity();
        runTestOnUiThread(() -> activity.showTab(3));
        getInstrumentation().waitForIdleSync();
        final View root = activity.getWindow().getDecorView();
        final ListView list = (ListView) root.findViewWithTag("browse-list");
        assertNotNull(list);
        assertTrue("Sources tab lists at least one row", list.getCount() > 0);
        java.util.ArrayList<View> found = new java.util.ArrayList<>();
        root.findViewsWithText(found, "Sources", View.FIND_VIEWS_WITH_CONTENT_DESCRIPTION);
        assertFalse("Sources tab present", found.isEmpty());
        found.clear();
        root.findViewsWithText(found, "Plugins", View.FIND_VIEWS_WITH_CONTENT_DESCRIPTION);
        assertFalse("Plugins tab present", found.isEmpty());
        runTestOnUiThread(() -> list.setSelection(Math.min(15, list.getCount() - 1)));
        getInstrumentation().waitForIdleSync();
        runTestOnUiThread(() -> list.setSelection(0));
        getInstrumentation().waitForIdleSync();
        assertEquals(0, list.getFirstVisiblePosition());
    }
}
