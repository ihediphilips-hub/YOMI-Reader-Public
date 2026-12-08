package com.kage.reader.ui;

/** Additive drag selection; backing out restores selections outside the current drag span. */
public final class ChapterDragSelection {
    private boolean[] before;private int anchor=-1;
    public void begin(boolean[] selected,int start){if(start<0||start>=selected.length)return;before=selected.clone();anchor=start;extend(selected,start);}
    public void extend(boolean[] selected,int end){if(anchor<0||before==null)return;end=Math.max(0,Math.min(end,selected.length-1));int lo=Math.min(anchor,end),hi=Math.max(anchor,end);for(int i=0;i<selected.length;i++)selected[i]=before[i]||(i>=lo&&i<=hi);}
    public void end(){anchor=-1;before=null;}
}
