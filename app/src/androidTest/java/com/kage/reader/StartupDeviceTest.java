package com.kage.reader;

import android.test.ActivityInstrumentationTestCase2;
import com.kage.reader.ui.Ui;

/** Real activity-launch gate: requires a device/emulator, never a JVM pass. */
@SuppressWarnings("deprecation")
public final class StartupDeviceTest extends ActivityInstrumentationTestCase2<MainActivity> {
    public StartupDeviceTest() { super(MainActivity.class); }

    public void testLaunchAndSystemBarStyling() throws Throwable {
        final MainActivity activity = getActivity();
        assertNotNull(activity);
        assertNotNull(activity.getWindow().getDecorView());
        runTestOnUiThread(new Runnable() {
            @Override public void run() {
                // Repeat the styling on an installed window. Any exception fails.
                Ui.styleSystemBars(activity);
                assertNotNull(activity.findViewById(android.R.id.content));
            }
        });
        getInstrumentation().waitForIdleSync();
        assertFalse(activity.isFinishing());
    }
}
