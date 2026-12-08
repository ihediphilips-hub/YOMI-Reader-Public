package com.kage.reader.ui;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.view.MotionEvent;
import android.view.ViewConfiguration;
import android.widget.BaseAdapter;
import android.widget.ListView;

/** Manual checkbox selection plus long-hold/drag selection with bounded edge autoscroll. */
public final class ChapterSelectionList extends ListView {
    private boolean[] selected;private final ChapterDragSelection selection=new ChapterDragSelection();
    private final Handler handler=new Handler(Looper.getMainLooper());
    private boolean dragging,pending;private int anchor=-1;private float downX,downY,x,y;
    private final Runnable hold=()->{
        if(!pending||anchor<0||getParent()==null||!isAttachedToWindow())return;pending=false;dragging=true;selection.begin(selected,anchor);
        getParent().requestDisallowInterceptTouchEvent(true);
        MotionEvent cancel=MotionEvent.obtain(0,0,MotionEvent.ACTION_CANCEL,x,y,0);super.dispatchTouchEvent(cancel);cancel.recycle();
        performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);refresh();handler.post(this.edgeScroll);
    };
    private final Runnable edgeScroll=new Runnable(){public void run(){
        if(!dragging)return;int edge=Ui.dp(getContext(),40),dy=y<edge?-Ui.dp(getContext(),14):y>getHeight()-edge?Ui.dp(getContext(),14):0;
        if(dy!=0){scrollListBy(dy);extend();}handler.postDelayed(this,32);
    }};
    public ChapterSelectionList(Context c,boolean[] selected){super(c);this.selected=selected;setDivider(null);setSelector(android.R.color.transparent);}
    private void refresh(){if(getAdapter() instanceof BaseAdapter)((BaseAdapter)getAdapter()).notifyDataSetChanged();}
    private void extend(){int pos=pointToPosition((int)x,(int)Math.max(1,Math.min(y,getHeight()-1)));if(pos<0&&getChildCount()>0)pos=y<0?getFirstVisiblePosition():getLastVisiblePosition();if(pos>=0){selection.extend(selected,pos);refresh();}}
    private void stop(){pending=false;dragging=false;handler.removeCallbacksAndMessages(null);selection.end();if(getParent()!=null)getParent().requestDisallowInterceptTouchEvent(false);}
    @Override public boolean dispatchTouchEvent(MotionEvent e){
        x=e.getX();y=e.getY();int action=e.getActionMasked();
        if(action==MotionEvent.ACTION_DOWN){stop();downX=x;downY=y;anchor=pointToPosition((int)x,(int)y);pending=anchor>=0;handler.postDelayed(hold,ViewConfiguration.getLongPressTimeout());}
        if(dragging){
            if(action==MotionEvent.ACTION_MOVE)extend();
            if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL||action==MotionEvent.ACTION_POINTER_DOWN)stop();
            return true;
        }
        if(action==MotionEvent.ACTION_MOVE&&(Math.abs(x-downX)>ViewConfiguration.get(getContext()).getScaledTouchSlop()||Math.abs(y-downY)>ViewConfiguration.get(getContext()).getScaledTouchSlop())){pending=false;handler.removeCallbacks(hold);}
        if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL||action==MotionEvent.ACTION_POINTER_DOWN){pending=false;handler.removeCallbacks(hold);}
        return super.dispatchTouchEvent(e);
    }
    @Override protected void onDetachedFromWindow(){stop();super.onDetachedFromWindow();}
}
