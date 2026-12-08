package com.kage.reader;
import android.test.ActivityInstrumentationTestCase2;
import android.app.Dialog;
import android.view.*;
import android.widget.*;
import com.kage.reader.ui.*;
import com.kage.reader.core.PluginManager;
import com.kage.reader.sources.repo.PluginEntry;
@SuppressWarnings("deprecation")
public final class RequestedFixes0721DeviceTest extends ActivityInstrumentationTestCase2<MainActivity>{
 public RequestedFixes0721DeviceTest(){super(MainActivity.class);}
 private View text(View root,String s){if(root instanceof TextView&&s.contentEquals(((TextView)root).getText()))return root;if(root instanceof ViewGroup){ViewGroup g=(ViewGroup)root;for(int i=0;i<g.getChildCount();i++){View v=text(g.getChildAt(i),s);if(v!=null)return v;}}return null;}
 public void testThemeSearchHighlightsExactClickableRow()throws Throwable{
  MainActivity a=getActivity();getInstrumentation().waitForIdleSync();
  runTestOnUiThread(()->{a.push(new AppearanceScreen(a));a.revealSetting("Theme");});
  getInstrumentation().waitForIdleSync();
  runTestOnUiThread(()->{View label=text(a.getWindow().getDecorView(),"Theme");assertNotNull(label);View row=(View)label.getParent();assertTrue(row.isClickable());assertEquals("Theme",row.getTag(R.id.yomi_setting_highlight));a.pop();});
 }
 public void testUpdateButtonForBuiltinWebsiteNotDisplayName()throws Throwable{
  MainActivity a=getActivity();KageApp.get().registry();
  runTestOnUiThread(()->{PluginEntry e=new PluginEntry();e.id="test_vortex";e.name="Vortex Scans";e.site="https://vortexscans.org";e.lang="en";e.version="1.6.91";e.engine="mihon";
   assertNotNull(PluginManager.get().builtInFor(e));View root=new PluginDetailsScreen(a,e).getView();assertNotNull(text(root,"Update"));assertNull(text(root,"Install"));});
 }
 public void testProgressUsesThemedPopupAndNoticeUsesPill()throws Throwable{
  MainActivity a=getActivity();runTestOnUiThread(()->{Dialog d=Ui.progress(a,"Checking repository…");assertNotNull(text(d.getWindow().getDecorView(),"Checking repository…"));assertFalse(d instanceof android.app.ProgressDialog);Ui.close(d);Ui.notice(a,"Installed");assertNotNull(text(a.findViewById(android.R.id.content),"Installed"));});
 }
}
