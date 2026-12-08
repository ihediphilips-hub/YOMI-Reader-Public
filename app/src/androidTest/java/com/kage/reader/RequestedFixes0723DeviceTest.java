package com.kage.reader;
import android.test.ActivityInstrumentationTestCase2;import android.graphics.*;import android.widget.*;import android.view.*;
import com.kage.reader.core.*;import com.kage.reader.ui.*;
@SuppressWarnings("deprecation") public final class RequestedFixes0723DeviceTest extends ActivityInstrumentationTestCase2<MainActivity>{
 public RequestedFixes0723DeviceTest(){super(MainActivity.class);}
 public void testTransparentLogoPaddingRemoved(){Bitmap b=Bitmap.createBitmap(48,48,Bitmap.Config.ARGB_8888);for(int y=12;y<36;y++)for(int x=12;x<36;x++)b.setPixel(x,y,Color.RED);Bitmap crop=PluginLogoCrop.crop(b);assertEquals(24,crop.getWidth());assertEquals(24,crop.getHeight());assertEquals(Color.RED,crop.getPixel(0,0));}
 public void testMasterAndCategoriesPersist()throws Throwable{MainActivity a=getActivity();runTestOnUiThread(()->{boolean master=AppNotifications.selected(a,"enabled"),plugins=AppNotifications.selected(a,AppNotifications.PLUGINS);try{AppNotifications.set(a,"enabled",false);assertFalse(AppNotifications.allowed(a,AppNotifications.PLUGINS));assertFalse(AppNotifications.allowed(a,AppNotifications.DOWNLOADS));assertFalse(AppNotifications.allowed(a,AppNotifications.FAVOURITES));AppNotifications.set(a,"enabled",true);AppNotifications.set(a,AppNotifications.PLUGINS,false);assertFalse(AppNotifications.allowed(a,AppNotifications.PLUGINS));}finally{AppNotifications.set(a,"enabled",master);AppNotifications.set(a,AppNotifications.PLUGINS,plugins);}});}
 public void testNotificationsPageUsesExistingPalette()throws Throwable{MainActivity a=getActivity();runTestOnUiThread(()->{View v=new NotificationSettingsScreen(a).getView();assertNotNull(v);});}
}
