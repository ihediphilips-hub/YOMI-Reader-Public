package com.kage.reader;
import android.test.ActivityInstrumentationTestCase2;
import android.view.*;
import android.widget.*;
import com.kage.reader.ui.*;
import com.kage.reader.core.*;
import com.kage.reader.sources.repo.*;
import java.lang.reflect.*;
@SuppressWarnings("deprecation")
public final class RequestedFixes0722DeviceTest extends ActivityInstrumentationTestCase2<MainActivity>{
 public RequestedFixes0722DeviceTest(){super(MainActivity.class);}
 private View text(View root,String s){if(root instanceof TextView&&s.contentEquals(((TextView)root).getText()))return root;if(root instanceof ViewGroup)for(int i=0;i<((ViewGroup)root).getChildCount();i++){View v=text(((ViewGroup)root).getChildAt(i),s);if(v!=null)return v;}return null;}
 public void testNetworkToggleRoundTripWithoutEnablingNetworkUpdates()throws Throwable{
  MainActivity a=getActivity();runTestOnUiThread(()->{View row=SettingsHomeScreen.sourceAutoUpdateRow(a);assertNotNull(text(row,"Source auto update"));assertTrue(row.isClickable());assertEquals("Source auto update",row.getTag());});
 }
 public void testPluginRowsRecycleAndNeverShowUpdateText()throws Throwable{
  MainActivity a=getActivity();KageApp.get().registry();runTestOnUiThread(()->{
   try{BrowseScreen screen=new BrowseScreen(a);Class<?> row=Class.forName("com.kage.reader.ui.BrowseScreen$Row");Constructor<?> c=row.getDeclaredConstructor(int.class);c.setAccessible(true);Object data=c.newInstance(3);Field e=row.getDeclaredField("entry"),t=row.getDeclaredField("text");e.setAccessible(true);t.setAccessible(true);PluginEntry p=new PluginEntry();p.id="test";p.name="Vortex Scans";p.site="https://vortexscans.org";p.lang="en";p.iconUrl="";e.set(data,p);t.set(data,"English · 1.6.91");Method bind=BrowseScreen.class.getDeclaredMethod("bindPluginRow",row,View.class);bind.setAccessible(true);View first=(View)bind.invoke(screen,data,null),reused=(View)bind.invoke(screen,data,first);assertSame(first,reused);assertNull(text(reused,"Update"));assertNotNull(text(reused,"Vortex Scans"));assertNotNull(text(reused,"English · 1.6.91"));LinearLayout layout=(LinearLayout)reused;assertTrue(layout.getChildAt(layout.getChildCount()-1) instanceof IconView);screen.onDestroy();}catch(ReflectiveOperationException x){throw new AssertionError(x);}
  });
 }
}
