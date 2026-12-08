package com.kage.reader.core;

/** Offline lists use oldest-first order, irrespective of online catalogue ordering. */
public final class OfflineChapterOrder {
    private OfflineChapterOrder(){}
    public static boolean shouldReverse(boolean knownSource,boolean newestFirst,double first,double last){
        if(knownSource)return newestFirst;
        return Double.isFinite(first)&&Double.isFinite(last)&&first>last;
    }
}
