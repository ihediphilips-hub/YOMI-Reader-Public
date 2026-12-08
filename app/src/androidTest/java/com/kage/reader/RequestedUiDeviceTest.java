package com.kage.reader;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.test.ActivityInstrumentationTestCase2;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.TextView;
import com.kage.reader.ui.*;

/** Phone acceptance fixtures for 0.7.5. Compilation alone does not mean these passed. */
@SuppressWarnings("deprecation")
public final class RequestedUiDeviceTest extends ActivityInstrumentationTestCase2<MainActivity> {
    public RequestedUiDeviceTest(){super(MainActivity.class);}
    private static View findDescription(View root,String value){CharSequence d=root.getContentDescription();if(d!=null&&value.contentEquals(d))return root;if(root instanceof ViewGroup){ViewGroup g=(ViewGroup)root;for(int i=0;i<g.getChildCount();i++){View v=findDescription(g.getChildAt(i),value);if(v!=null)return v;}}return null;}
    private static int inputs(View root){int count=root instanceof EditText?1:0;if(root instanceof ViewGroup){ViewGroup g=(ViewGroup)root;for(int i=0;i<g.getChildCount();i++)count+=inputs(g.getChildAt(i));}return count;}
    private static boolean hasText(View root,String text){if(root instanceof TextView&&text.contentEquals(((TextView)root).getText()))return true;if(root instanceof ViewGroup){ViewGroup g=(ViewGroup)root;for(int i=0;i<g.getChildCount();i++)if(hasText(g.getChildAt(i),text))return true;}return false;}
    public void testLocalEmptyCopyAndSearchNavigation()throws Throwable{MainActivity activity=getActivity();runTestOnUiThread(()->{
        LocalScreen screen=new LocalScreen(activity);View page=screen.getView();assertEquals(0,inputs(page));assertFalse(hasText(page,"Save something from an online catalog or import it from a file."));assertFalse(hasText(page,"Add folder or file"));assertFalse(hasText(page,"Save something first"));assertNotNull(findDescription(page,"Add local folder or file"));
        View search=findDescription(page,"Search local storage");assertNotNull(search);search.performClick();View root=activity.getWindow().getDecorView();assertEquals(1,inputs(root));assertNotNull(findDescription(root,"Clear search"));activity.pop();screen.onDestroy();
    });}
    public void testBookmarkDedicatedSearchAndBack()throws Throwable{MainActivity activity=getActivity();runTestOnUiThread(()->{
        BookmarksScreen screen=new BookmarksScreen(activity);View page=screen.getView();assertEquals(0,inputs(page));View search=findDescription(page,"Search bookmarks");assertNotNull(search);search.performClick();assertEquals(1,inputs(activity.getWindow().getDecorView()));activity.pop();screen.onDestroy();
    });}
    public void testCircularMultiSelectionDrawable()throws Throwable{MainActivity activity=getActivity();runTestOnUiThread(()->{
        CheckBox box=new CheckBox(activity);CircularSelectionDrawable.apply(box);assertTrue(box.getButtonDrawable() instanceof CircularSelectionDrawable);assertTrue(box.getButtonDrawable().isStateful());box.setChecked(true);assertTrue(box.isChecked());box.setChecked(false);assertFalse(box.isChecked());
        CircularSelectionDrawable drawable=new CircularSelectionDrawable(activity);drawable.setBounds(0,0,48,48);Bitmap bitmap=Bitmap.createBitmap(48,48,Bitmap.Config.ARGB_8888);drawable.setState(new int[]{android.R.attr.state_enabled});drawable.draw(new Canvas(bitmap));assertEquals(0,bitmap.getPixel(4,4)>>>24);int emptyInk=ink(bitmap);bitmap.eraseColor(0);drawable.setState(new int[]{android.R.attr.state_enabled,android.R.attr.state_checked});drawable.draw(new Canvas(bitmap));assertTrue(ink(bitmap)>emptyInk);bitmap.recycle();
    });}
    private static int ink(Bitmap b){int n=0;for(int y=0;y<b.getHeight();y++)for(int x=0;x<b.getWidth();x++)if((b.getPixel(x,y)>>>24)>0)n++;return n;}
}
