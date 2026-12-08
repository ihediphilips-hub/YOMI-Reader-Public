package com.kage.reader;

import android.net.Uri;
import android.test.ActivityInstrumentationTestCase2;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import com.kage.reader.core.ChapterArchive;
import com.kage.reader.core.DownloadManager;
import com.kage.reader.ui.FavouritesScreen;
import com.kage.reader.ui.LocalScreen;
import java.io.File;
import java.io.FileOutputStream;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** Real Android acceptance fixtures. Compilation is not evidence that these ran on a phone. */
@SuppressWarnings("deprecation")
public final class LocalReaderDeviceTest extends ActivityInstrumentationTestCase2<MainActivity> {
    public LocalReaderDeviceTest() { super(MainActivity.class); }
    public void testLibraryDownloadIconAndLocalHeading() throws Throwable {
        MainActivity activity = getActivity();
        runTestOnUiThread(() -> {
            FavouritesScreen library = new FavouritesScreen(activity);
            View icon = library.getView().findViewWithTag("library-local-downloads");
            assertNotNull(icon);
            assertTrue(icon.isClickable());
            assertEquals("Local storage — downloaded manga", icon.getContentDescription().toString());
            LocalScreen local = new LocalScreen(activity);
            assertFalse(local.isTab());
            assertTrue(hasText(local.getView(), "Local storage"));
            assertTrue(hasText(local.getView(), "Newest ▾"));
            local.onDestroy(); library.onDestroy();
        });
    }
    public void testCbzImportNormalizationAndOfflinePages() throws Exception {
        MainActivity activity = getActivity();
        byte[] png = android.util.Base64.decode("iVBORw0KGgoAAAANSUhEUgAAAAQAAAAECAIAAAAmkwkpAAAAFElEQVR4nGN0a4pigAEmBiSAmwMAOZQBKq/2KgIAAAAASUVORK5CYII=", android.util.Base64.DEFAULT);
        File input = new File(activity.getCacheDir(), "local-test-" + System.nanoTime() + ".cbz");
        DownloadManager.Job job = null;
        try {
            try (ZipOutputStream zip = new ZipOutputStream(new FileOutputStream(input))) {
                for (String name : new String[]{"chapter/page10.png", "chapter/page2.png", "chapter/page1.png"}) {
                    zip.putNextEntry(new ZipEntry(name)); zip.write(png); zip.closeEntry();
                }
            }
            job = DownloadManager.get().importArchive(Uri.fromFile(input));
            assertEquals(DownloadManager.DONE, job.status);
            assertEquals(3, job.total);
            assertTrue(new File(Uri.parse(job.cover).getPath()).isFile());
            ChapterArchive.verify(new File(Uri.parse(job.output).getPath()), 3);
            List<String> pages = DownloadManager.get().offlinePages(job.source, job.manga, job.chapter);
            assertEquals(3, pages.size());
            assertEquals(1, DownloadManager.get().offlineChapters(job.source, job.manga).size());
        } finally {
            input.delete();
            if (job != null) DownloadManager.get().remove(job.id);
        }
    }
    public void testUnsafeImportIsRejected() throws Exception {
        File input = new File(getActivity().getCacheDir(), "unsafe-" + System.nanoTime() + ".cbz");
        try {
            try (ZipOutputStream zip = new ZipOutputStream(new FileOutputStream(input))) {
                zip.putNextEntry(new ZipEntry("../outside.png")); zip.write(new byte[]{1}); zip.closeEntry();
            }
            try { DownloadManager.get().importArchive(Uri.fromFile(input)); fail("Unsafe path must be rejected"); }
            catch (java.io.IOException expected) { assertTrue(expected.getMessage().contains("Unsafe")); }
        } finally { input.delete(); }
    }
    private static boolean hasText(View view, String value) {
        if (view instanceof TextView && value.contentEquals(((TextView)view).getText())) return true;
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup)view;
            for (int i = 0; i < group.getChildCount(); i++) if (hasText(group.getChildAt(i), value)) return true;
        }
        return false;
    }
}
