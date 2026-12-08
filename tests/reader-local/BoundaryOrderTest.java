import com.kage.reader.ui.ReaderBoundaryGesture;
import com.kage.reader.core.OfflineChapterOrder;
public final class BoundaryOrderTest {
 static void check(boolean ok,String text){if(!ok)throw new AssertionError(text);}
 public static void main(String[] args){
  ReaderBoundaryGesture g=new ReaderBoundaryGesture();
  g.begin(100,200,false,true);g.move(100,90,false,true);check(g.finish(100,80,88)==1,"up at end goes next");
  g.begin(100,100,true,false);g.move(100,210,true,false);check(g.finish(100,220,88)==-1,"down at start goes previous");
  g.begin(100,200,false,false);g.move(100,80,false,false);check(g.finish(100,70,88)==0,"middle never changes chapter");
  g.begin(100,200,false,false);g.move(100,100,false,true);g.move(100,80,false,true);check(g.finish(100,70,88)==0,"scrolling into edge is not outward gesture");
  g.begin(100,200,false,false);g.move(100,100,false,true);g.move(100,-10,false,true);check(g.finish(100,-20,88)==1,"deliberate drag after reaching edge works");
  g.begin(100,200,false,true);g.move(230,170,false,true);check(g.finish(230,70,88)==0,"horizontal motion cancels");
  g.begin(100,200,false,true);g.move(100,80,false,true);g.cancel();check(g.finish(100,70,88)==0,"multi-touch/cancel suppresses changes");
  g.begin(100,200,false,true);g.move(100,170,false,true);check(g.finish(100,160,88)==0,"short drags ignored");
  g.begin(100,200,false,true);g.move(100,80,false,true);check(g.finish(100,70,88)==1,"first release");check(g.finish(100,70,88)==0,"release cannot repeat");
  check(OfflineChapterOrder.shouldReverse(true,true,Double.NaN,Double.NaN),"legacy newest-first fallback");
  check(!OfflineChapterOrder.shouldReverse(true,false,1,10),"oldest-first source");
  check(OfflineChapterOrder.shouldReverse(false,false,10,1),"unknown numeric descending");
  check(!OfflineChapterOrder.shouldReverse(false,false,1,10),"unknown numeric ascending");
  System.out.println("PASS: 9 boundary gesture cases and 4 legacy ordering cases");
 }
}
