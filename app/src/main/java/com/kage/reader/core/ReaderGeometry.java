package com.kage.reader.core;

/** Stable integer geometry and chapter-relative coordinates for a joined vertical reading stream. */
public final class ReaderGeometry {
    private ReaderGeometry(){}
    public static int scaledHeight(int viewportWidth,int bitmapWidth,int bitmapHeight){return Math.max(1,(int)Math.min(Integer.MAX_VALUE/4,(long)Math.max(1,viewportWidth)*Math.max(1,bitmapHeight)/Math.max(1,bitmapWidth)));}
    public static int localPage(java.util.NavigableMap<Integer,Integer> segments,int page){java.util.Map.Entry<Integer,Integer> e=segments.floorEntry(page);return e==null?page:page-e.getKey();}
    /** Slider maximum and progress are chapter-relative, exactly like the visible page counter. */
    public static int sliderMax(java.util.NavigableMap<Integer,Integer> segments,int page,int total){return Math.max(0,pageCount(segments,page,total)-1);}
    public static int sliderProgress(java.util.NavigableMap<Integer,Integer> segments,int page,int total){return localPage(segments,page);}
    public static int sliderTarget(int chapterStart,int progress,int count){return chapterStart+Math.max(0,Math.min(progress,count-1));}
    public static int pageCount(java.util.NavigableMap<Integer,Integer> segments,int page,int total){java.util.Map.Entry<Integer,Integer> e=segments.floorEntry(page);if(e==null)return total;Integer end=segments.higherKey(e.getKey());return (end==null?total:end)-e.getKey();}
}
