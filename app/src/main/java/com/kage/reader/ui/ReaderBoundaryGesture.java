package com.kage.reader.ui;

/** Deliberate outward drag at a chapter boundary; normal page scrolling cannot trigger a change. */
public final class ReaderBoundaryGesture {
    private float startX,anchorY,lastY,edgeDistance;
    private boolean tracking,startEdge,endEdge;
    public void begin(float x,float y,boolean atStart,boolean atEnd){startX=x;anchorY=y;lastY=y;edgeDistance=0;tracking=true;startEdge=atStart;endEdge=atEnd;}
    public void move(float x,float y,boolean atStart,boolean atEnd){
        if(!tracking)return;
        if(atStart&&!startEdge){anchorY=y;edgeDistance=0;}
        if(atEnd&&!endEdge){anchorY=y;edgeDistance=0;}
        startEdge=atStart;endEdge=atEnd;lastY=y;
        if(atStart&&y>anchorY)edgeDistance=y-anchorY;
        else if(atEnd&&y<anchorY)edgeDistance=y-anchorY;
        else edgeDistance=0;
        if(Math.abs(x-startX)>Math.abs(y-anchorY)*1.2f&&Math.abs(x-startX)>24)cancel();
    }
    public int finish(float x,float y,float threshold){
        if(!tracking)return 0;
        float distance=edgeDistance+(y-lastY);tracking=false;
        if(Math.abs(x-startX)>=Math.abs(distance))return 0;
        if(endEdge&&distance<=-threshold)return 1;
        if(startEdge&&distance>=threshold)return -1;
        return 0;
    }
    public void cancel(){tracking=false;edgeDistance=0;}
}
