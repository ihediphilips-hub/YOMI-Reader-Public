package com.kage.reader.core;
import android.test.InstrumentationTestCase;
import android.widget.ImageView;
import com.kage.reader.sources.HttpClient;
import java.io.File;
import java.lang.reflect.Field;
import java.util.Map;
import java.util.concurrent.ExecutorService;
/** Compiled here; execution requires an Android device/emulator. No network required. */
public final class ImageSafetyDeviceTest extends InstrumentationTestCase {
    public void testNullCoverRepeatedBindAndReaderBounds()throws Throwable {
        final ImageLoader[] loader=new ImageLoader[1];final int[] errors={0};
        try {
            runTestOnUiThread(()->{
                loader[0]=new ImageLoader(new HttpClient(),new File(getInstrumentation().getTargetContext().getCacheDir(),"crash-test"));
                ImageView view=new ImageView(getInstrumentation().getTargetContext());
                ImageLoader.Listener listener=new ImageLoader.Listener(){public void onLoaded(android.graphics.Bitmap b){fail("null image loaded");}public void onError(Exception error){assertNotNull(error);errors[0]++;}};
                for(int i=0;i<2000;i++)loader[0].load(view,null,120,null,listener);
                assertEquals("",view.getTag());assertEquals(2000,errors[0]);
                try{Field f=ImageLoader.class.getDeclaredField("viewTokens");f.setAccessible(true);assertEquals(1,((Map<?,?>)f.get(loader[0])).size());}catch(ReflectiveOperationException error){throw new AssertionError(error);}
                ImageLoader.ReaderPages pages=loader[0].readerPages(null,120,null);
                assertNull(pages.cached(-1));assertNull(pages.cached(0));pages.load(view,0,listener,false);assertEquals(2001,errors[0]);pages.close();
            });
            getInstrumentation().waitForIdleSync();
        } finally {
            if(loader[0]!=null)for(Field field:ImageLoader.class.getDeclaredFields())if(ExecutorService.class.isAssignableFrom(field.getType())){field.setAccessible(true);((ExecutorService)field.get(loader[0])).shutdownNow();}
        }
    }
}
