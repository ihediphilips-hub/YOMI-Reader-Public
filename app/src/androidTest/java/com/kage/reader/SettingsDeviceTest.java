package com.kage.reader;

import android.test.InstrumentationTestCase;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Switch;
import com.kage.reader.core.Prefs;
import com.kage.reader.ui.ReaderSettingsView;
import java.util.concurrent.atomic.AtomicInteger;

/** Actual Android view/control regression tests; not JVM substitutes for device execution. */
@SuppressWarnings("deprecation")
public final class SettingsDeviceTest extends InstrumentationTestCase {
    public void testReaderControlsPersistAndDependenciesRefresh() throws Throwable {
        final KageApp app=(KageApp)getInstrumentation().getTargetContext().getApplicationContext();
        final Prefs p=app.prefs();
        final boolean tap=p.tapTurn(),flip=p.flipTaps(),volume=p.volumeKeys(),swap=p.swapVolume(),screen=p.keepScreenOn();
        runTestOnUiThread(()->{
            try{
                p.setTapTurn(false);p.setVolumeKeys(false);
                AtomicInteger changes=new AtomicInteger();
                View root=ReaderSettingsView.build(app,changes::incrementAndGet);
                View tapRow=find(root,"Tap screen edges to turn pages"),flipRow=find(root,"Swap the tap sides");
                View volumeRow=find(root,"Volume keys turn pages"),swapRow=find(root,"Swap the volume keys");
                assertNotNull(tapRow);assertNotNull(flipRow);assertNotNull(volumeRow);assertNotNull(swapRow);
                assertFalse(flipRow.isEnabled());assertFalse(control(flipRow).isEnabled());
                assertFalse(swapRow.isEnabled());
                assertTrue(tapRow.performClick());assertTrue(p.tapTurn());assertTrue(flipRow.isEnabled());
                assertTrue(flipRow.performClick());assertEquals(!flip,p.flipTaps());
                assertTrue(volumeRow.performClick());assertTrue(p.volumeKeys());assertTrue(swapRow.isEnabled());
                assertTrue(swapRow.performClick());assertEquals(!swap,p.swapVolume());
                View keep=find(root,"Keep the screen on");assertNotNull(keep);assertTrue(keep.performClick());assertEquals(!screen,p.keepScreenOn());
                assertEquals(5,changes.get());
                control(tapRow).setChecked(false);assertFalse(p.tapTurn());assertFalse(flipRow.isEnabled());
                control(volumeRow).setChecked(false);assertFalse(p.volumeKeys());assertFalse(swapRow.isEnabled());
                assertEquals(7,changes.get());
            } finally {p.setTapTurn(tap);p.setFlipTaps(flip);p.setVolumeKeys(volume);p.setSwapVolume(swap);p.setKeepScreenOn(screen);}
        });
    }
    private static View find(View view,String tag){
        if(tag.equals(view.getTag()))return view;
        if(view instanceof ViewGroup){ViewGroup group=(ViewGroup)view;for(int i=0;i<group.getChildCount();i++){View match=find(group.getChildAt(i),tag);if(match!=null)return match;}}
        return null;
    }
    private static Switch control(View view){
        if(view instanceof Switch)return (Switch)view;
        if(view instanceof ViewGroup){ViewGroup group=(ViewGroup)view;for(int i=0;i<group.getChildCount();i++){Switch child=control(group.getChildAt(i));if(child!=null)return child;}}
        return null;
    }
}
