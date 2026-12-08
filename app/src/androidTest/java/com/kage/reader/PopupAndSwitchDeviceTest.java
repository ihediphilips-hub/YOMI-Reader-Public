package com.kage.reader;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.RippleDrawable;
import android.test.InstrumentationTestCase;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.Switch;
import android.widget.TextView;
import com.kage.reader.ui.Ui;
import java.util.concurrent.atomic.AtomicInteger;

/** Actual Android rendering/control tests. Building this class does not execute its device checks. */
@SuppressWarnings("deprecation")
public final class PopupAndSwitchDeviceTest extends InstrumentationTestCase {
    public void testSwitchUsesCurrentAccentAndKeepsToggleCallback() throws Throwable {
        runTestOnUiThread(() -> {
            Context context = getInstrumentation().getTargetContext();
            int originalAccent = Ui.ACCENT, originalThumb = Ui.ON_ACCENT;
            int[][] schemes = {{0xFFD84B70, 0xFFFFFFFF}, {0xFF1F6FB5, 0xFFFFFFFF},
                    {0xFF1E7A4A, 0xFFFFFFFF}, {0xFF6B4BC4, 0xFFFFFFFF},
                    {0xFFB0620A, 0xFFFFFFFF}, {0xFF7CB7F2, 0xFF0B2540}};
            try {
                for (int[] scheme : schemes) {
                    Ui.ACCENT = scheme[0]; Ui.ON_ACCENT = scheme[1];
                    AtomicInteger changes = new AtomicInteger();
                    Switch control = Ui.toggle(context, true, (button, checked) -> changes.incrementAndGet());
                    int width = Ui.dp(context, 52), height = Ui.dp(context, 48);
                    control.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                            View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
                    control.layout(0, 0, width, height);
                    Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
                    control.draw(new Canvas(bitmap));
                    // Track sample is well inside the rounded shape and away from the thumb.
                    assertEquals(Ui.ACCENT, bitmap.getPixel(Ui.dp(context, 16), Ui.dp(context, 24)));
                    assertEquals(Ui.ON_ACCENT, bitmap.getPixel(Ui.dp(context, 36), Ui.dp(context, 24)));
                    bitmap.recycle();
                    assertTrue(control.performClick());
                    assertFalse(control.isChecked());
                    assertEquals(1, changes.get());
                }
            } finally { Ui.ACCENT = originalAccent; Ui.ON_ACCENT = originalThumb; }
        });
    }

    public void testPopupActionsAreBorderlessWithoutChangingNormalButtons() throws Throwable {
        runTestOnUiThread(() -> {
            Context context = getInstrumentation().getTargetContext();
            LinearLayout popup = Ui.vertical(context);
            AtomicInteger clicks = new AtomicInteger();
            TextView save = Ui.button(context, "Save", true, v -> clicks.incrementAndGet());
            TextView disabled = Ui.button(context, "Unavailable", false, null);
            disabled.setEnabled(false); disabled.setClickable(false);
            Button nativeAction = new Button(context); nativeAction.setText("OK");
            nativeAction.setOnClickListener(v -> clicks.incrementAndGet());
            RadioButton choice = new RadioButton(context); choice.setText("Light"); choice.setChecked(true);
            Drawable originalChoice = choice.getButtonDrawable();
            TextView ordinaryButton = Ui.button(context, "Regular screen button", true, null);
            Drawable ordinaryBackground = ordinaryButton.getBackground();
            popup.addView(save); popup.addView(disabled); popup.addView(nativeAction); popup.addView(choice);
            Ui.stylePopupActions(popup);
            for (TextView action : new TextView[]{save, disabled, nativeAction}) {
                assertTrue(action.getBackground() instanceof RippleDrawable);
                assertEquals(0, ((RippleDrawable) action.getBackground()).getNumberOfLayers());
                assertNull(action.getBackgroundTintList());
                assertEquals(0f, action.getElevation());
                assertTrue(action.getMinimumHeight() >= Ui.dp(context, 48));
            }
            assertTrue(save.performClick()); assertTrue(nativeAction.performClick());
            assertEquals(2, clicks.get());
            assertFalse(disabled.isEnabled()); assertFalse(disabled.isClickable());
            assertTrue(choice.isChecked()); assertSame(originalChoice, choice.getButtonDrawable());
            assertSame(ordinaryBackground, ordinaryButton.getBackground());
        });
    }
}
