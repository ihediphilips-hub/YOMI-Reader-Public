package com.kage.reader;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.test.ActivityInstrumentationTestCase2;
import android.view.View;
import android.view.ViewGroup;
import android.widget.GridView;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.kage.reader.sources.MangaEntry;
import com.kage.reader.ui.DetailsScreen;
import com.kage.reader.ui.IconView;
import com.kage.reader.ui.MangaGridAdapter;
import com.kage.reader.ui.Ui;

/** Real view checks. Must execute on a device; building this APK is NOT a pass. */
@SuppressWarnings("deprecation")
public final class UiPolishDeviceTest extends ActivityInstrumentationTestCase2<MainActivity> {
    public UiPolishDeviceTest() { super(MainActivity.class); }

    public void testVectorGlyphRespectsTouchTargetPadding() throws Throwable {
        final MainActivity activity = getActivity();
        runTestOnUiThread(() -> {
            IconView icon = new IconView(activity, IconView.Kind.SEARCH, 0xFFFFFFFF);
            icon.setPadding(14, 14, 14, 14);
            icon.layout(0, 0, 52, 52);
            Bitmap bitmap = Bitmap.createBitmap(52, 52, Bitmap.Config.ARGB_8888);
            icon.draw(new Canvas(bitmap));
            int painted = 0;
            for (int y = 0; y < 52; y++) for (int x = 0; x < 52; x++) {
                if ((bitmap.getPixel(x, y) >>> 24) != 0) {
                    painted++;
                    assertTrue("Glyph must remain inside padding", x >= 14 && x < 38 && y >= 14 && y < 38);
                }
            }
            assertTrue("Glyph not blank", painted > 0);
            bitmap.recycle();
            IconView toolbar = Ui.barIcon(activity, IconView.Kind.SETTINGS, v -> {});
            assertEquals(Ui.dp(activity, 52), toolbar.getLayoutParams().width);
            assertEquals(Ui.dp(activity, 14), toolbar.getPaddingLeft());
        });
    }

    public void testControlTargetsAndNarrowGridCell() throws Throwable {
        final MainActivity activity = getActivity();
        runTestOnUiThread(() -> {
            TextView button = Ui.button(activity, "Read", true, v -> {});
            TextView chip = Ui.chip(activity, "English", true, v -> {});
            assertTrue(button.getMinHeight() >= Ui.dp(activity, 48));
            assertTrue(chip.getMinHeight() >= Ui.dp(activity, 48));
            assertTrue(chip.isSelected());
            GridView grid = new GridView(activity);
            grid.setNumColumns(2);
            grid.setPadding(Ui.dp(activity, 16), 0, Ui.dp(activity, 16), 0);
            grid.setHorizontalSpacing(Ui.dp(activity, 10));
            grid.layout(0, 0, Ui.dp(activity, 320), Ui.dp(activity, 640));
            MangaGridAdapter adapter = new MangaGridAdapter(activity);
            adapter.items().add(new MangaEntry("unconfigured-source", "fixture", "A long manga title for wrapping", null));
            LinearLayout cell = (LinearLayout) adapter.getView(0, null, grid);
            int coverWidth = cell.getChildAt(0).getLayoutParams().width;
            int coverHeight = cell.getChildAt(0).getLayoutParams().height;
            assertEquals(coverWidth * 3 / 2, coverHeight);
            assertEquals(2, ((TextView) cell.getChildAt(1)).getMaxLines());
            assertTrue(coverWidth * 2 + Ui.dp(activity, 42) <= grid.getWidth());
        });
    }

    public void testDetailsFooterUsesRealActionsAndDisabledUnavailableReader() throws Throwable {
        final MainActivity activity = getActivity();
        runTestOnUiThread(() -> {
            DetailsScreen screen = new DetailsScreen(activity,
                    new MangaEntry("unconfigured-source", "fixture", "Fixture manga", null));
            ViewGroup page = (ViewGroup) screen.getView();
            View footer = page.findViewWithTag("details-actions");
            TextView read = (TextView) page.findViewWithTag("details-read");
            assertNotNull(footer);
            assertSame(page, footer.getParent());
            assertSame(footer, page.getChildAt(page.getChildCount() - 1));
            assertNotNull(read);
            assertFalse("No connector must not offer a working Read action", read.isEnabled());
            assertTrue(read.getMinHeight() >= Ui.dp(activity, 56));
            screen.onDestroy();
        });
    }

    public void testFiveNavigationDestinationsKeepRequestedNames() throws Throwable {
        final MainActivity activity = getActivity();
        runTestOnUiThread(() -> {
            KageApp.get().prefs().setOnboardingDone(true);
            activity.showTab(4);
        });
        getInstrumentation().waitForIdleSync();
        final ViewGroup root = (ViewGroup) activity.getWindow().getDecorView();
        for (String label : new String[]{"Library", "Updates", "History", "Browse", "More"}) {
            assertTrue("Missing tab label: " + label, hasText(root, label));
        }
    }

    private static boolean hasText(View view, String text) {
        if (view instanceof TextView && text.contentEquals(((TextView) view).getText())) return true;
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) if (hasText(group.getChildAt(i), text)) return true;
        }
        return false;
    }
}
