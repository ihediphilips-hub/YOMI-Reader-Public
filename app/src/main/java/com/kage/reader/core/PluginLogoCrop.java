package com.kage.reader.core;
import android.graphics.Bitmap;
/** Remove transparent launcher padding on a worker, then CENTER_CROP fills the source-style box. */
public final class PluginLogoCrop {
 private PluginLogoCrop(){}
 public static Bitmap crop(Bitmap image){
  if(image==null||!image.hasAlpha())return image;
  int w=image.getWidth(),h=image.getHeight();int[] pixels=new int[w*h];image.getPixels(pixels,0,w,0,0,w,h);
  int left=w,top=h,right=-1,bottom=-1;
  for(int y=0;y<h;y++)for(int x=0;x<w;x++)if((pixels[y*w+x]>>>24)>16){left=Math.min(left,x);top=Math.min(top,y);right=Math.max(right,x);bottom=Math.max(bottom,y);}
  if(right<left||(left==0&&top==0&&right==w-1&&bottom==h-1))return image;
  return Bitmap.createBitmap(image,left,top,right-left+1,bottom-top+1);
 }
}
