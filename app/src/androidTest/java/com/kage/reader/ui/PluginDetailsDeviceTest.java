package com.kage.reader.ui;
import android.test.ActivityInstrumentationTestCase2;
import android.view.*;
import android.widget.*;
import com.kage.reader.MainActivity;
import com.kage.reader.KageApp;
import com.kage.reader.sources.repo.PluginEntry;
import java.util.*;
/** Device-only layout/navigation assertions. Building this APK is not executing these tests. */
public class PluginDetailsDeviceTest extends ActivityInstrumentationTestCase2<MainActivity> {
 public PluginDetailsDeviceTest(){super(MainActivity.class);}
 private void texts(View v,List<String> out){if(v instanceof TextView)out.add(((TextView)v).getText().toString());if(v instanceof ViewGroup)for(int i=0;i<((ViewGroup)v).getChildCount();i++)texts(((ViewGroup)v).getChildAt(i),out);}
 public void testDownloadDetailsHaveReferenceFactsAndInstallWebsite()throws Throwable {
  MainActivity activity=getActivity();KageApp.get().registry(); // Wait for source setup off the main thread.
  PluginEntry offered=new PluginEntry();offered.id="reference-test-offered";offered.name="Recorded Plugin";offered.version="2.3.6";offered.lang="en";offered.site="";offered.engine="madara";
  runTestOnUiThread(()->{PluginDetailsScreen screen=new PluginDetailsScreen(activity,offered);View page=screen.getView();List<String> labels=new ArrayList<>();texts(page,labels);assertTrue(labels.contains("Plugin details"));assertTrue(labels.contains("Recorded Plugin"));assertTrue(labels.contains("2.3.6"));assertTrue(labels.contains("Version"));assertTrue(labels.contains("English"));assertTrue(labels.contains("Language"));assertTrue(labels.contains("Install"));assertTrue(labels.contains("Website"));assertFalse(labels.contains("Uninstall"));for(String text:labels)assertFalse(text.startsWith("Installed from "));screen.onDestroy();});
 }
}
