package com.kage.reader;

import android.content.Context;
import android.graphics.drawable.RippleDrawable;
import android.test.ActivityInstrumentationTestCase2;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.kage.reader.ui.*;
import java.util.ArrayList;
import java.util.concurrent.atomic.AtomicInteger;

/** Android acceptance checks for 0.7.13; compile success is not device execution. */
@SuppressWarnings("deprecation")
public final class StateActionsDeviceTest extends ActivityInstrumentationTestCase2<MainActivity> {
    public StateActionsDeviceTest() { super(MainActivity.class); }

    public void testVerifyAndRetryAreBorderlessAccentActions() throws Throwable {
        runTestOnUiThread(() -> {
            Context context = getActivity();
            AtomicInteger clicks = new AtomicInteger();
            TextView verify = Ui.stateAction(context, "Verify", true, v -> clicks.incrementAndGet());
            assertEquals(Ui.ACCENT, verify.getCurrentTextColor());
            assertEquals(Gravity.START, verify.getGravity() & Gravity.RELATIVE_HORIZONTAL_GRAVITY_MASK);
            assertTrue(verify.getBackground() instanceof RippleDrawable);
            assertEquals(0, ((RippleDrawable) verify.getBackground()).getNumberOfLayers());
            assertTrue(verify.performClick());
            LinearLayout error = Ui.errorState(context, "A detailed source failure", clicks::incrementAndGet);
            assertTrue(error.getChildAt(0) instanceof ChibiView);
            assertNotNull(findText(error, "A detailed source failure"));
            assertNull(findText(error, "Details"));
            TextView retry = findText(error, "Retry");
            assertNotNull(retry);
            assertEquals(Ui.ACCENT, retry.getCurrentTextColor());
            assertTrue(retry.getBackground() instanceof RippleDrawable);
            assertEquals(0, ((RippleDrawable) retry.getBackground()).getNumberOfLayers());
            assertTrue(retry.performClick());
            assertEquals(2, clicks.get());
            assertNull(findText(Ui.emptyState(context, IconView.Kind.INFO, "Unavailable", new String(new char[120]).replace('\0', 'x')), "Details"));
        });
    }

    public void testSavedAndSettingsSearchHeadersMatchSourceHeader() throws Throwable {
        final MainActivity activity = getActivity();
        runTestOnUiThread(() -> {
            for (Screen screen : new Screen[]{new LocalSearchScreen(activity), new BookmarksSearchScreen(activity), new SettingsSearchScreen(activity)}) {
                View page = screen.getView();
                ArrayList<EditText> inputs = new ArrayList<>();
                collectInputs(page, inputs);
                assertEquals(1, inputs.size());
                EditText input = inputs.get(0);
                assertNull(input.getBackground());
                assertTrue(input.getParent() instanceof LinearLayout);
                LinearLayout bar = (LinearLayout) input.getParent();
                assertSame(bar, ((ViewGroup) page).getChildAt(0));
                assertEquals(Ui.dp(activity, 48), input.getLayoutParams().height);
                assertEquals(Ui.dp(activity, 8), input.getPaddingLeft());
                View clear = findDescription(bar, "Clear search");
                assertNotNull(clear);
                input.setText("unlikely-setting-or-title-0713");
                assertEquals(View.VISIBLE, clear.getVisibility());
                assertTrue(clear.performClick());
                assertEquals("", input.getText().toString());
                assertEquals(View.GONE, clear.getVisibility());
                assertEquals(Ui.dp(activity, 1), ((ViewGroup) page).getChildAt(1).getLayoutParams().height);
                screen.onDestroy();
            }
        });
    }

    private static TextView findText(View root, String value) {
        if (root instanceof TextView && value.contentEquals(((TextView) root).getText())) return (TextView) root;
        if (root instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) root).getChildCount(); i++) {
            TextView result = findText(((ViewGroup) root).getChildAt(i), value);
            if (result != null) return result;
        }
        return null;
    }
    private static View findDescription(View root, String value) {
        if (value.contentEquals(root.getContentDescription() == null ? "" : root.getContentDescription())) return root;
        if (root instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) root).getChildCount(); i++) {
            View result = findDescription(((ViewGroup) root).getChildAt(i), value);
            if (result != null) return result;
        }
        return null;
    }
    private static void collectInputs(View root, ArrayList<EditText> inputs) {
        if (root instanceof EditText) inputs.add((EditText) root);
        if (root instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) root).getChildCount(); i++) collectInputs(((ViewGroup) root).getChildAt(i), inputs);
    }
}
