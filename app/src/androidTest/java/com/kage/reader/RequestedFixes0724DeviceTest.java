package com.kage.reader;
import android.test.ActivityInstrumentationTestCase2;import android.view.*;import android.widget.*;
import com.kage.reader.ui.*;
@SuppressWarnings("deprecation") public final class RequestedFixes0724DeviceTest extends ActivityInstrumentationTestCase2<MainActivity>{
 public RequestedFixes0724DeviceTest(){super(MainActivity.class);}
 public void testAutoUpdateRowDescribesBuiltinReplacement()throws Throwable{MainActivity a=getActivity();runTestOnUiThread(()->{View row=SettingsHomeScreen.sourceAutoUpdateRow(a);assertNotNull(row);assertNotNull(text(row,"Source auto update"));assertNotNull(text(row,"Update built-in sources through matching trusted plugins, then keep plugins updated, one at a time."));});}
 private View text(View root,String s){if(root instanceof TextView&&s.contentEquals(((TextView)root).getText()))return root;if(root instanceof ViewGroup)for(int i=0;i<((ViewGroup)root).getChildCount();i++){View v=text(((ViewGroup)root).getChildAt(i),s);if(v!=null)return v;}return null;}
}
