import com.kage.reader.ui.ChapterDragSelection;
import java.util.Arrays;
public final class DragSelectionTest {
 static void check(boolean[] actual,boolean...expected){if(!Arrays.equals(actual,expected))throw new AssertionError(Arrays.toString(actual));}
 public static void main(String[] args){
  ChapterDragSelection drag=new ChapterDragSelection();
  boolean[] a={false,false,false,false,false,false};drag.begin(a,1);check(a,false,true,false,false,false,false);
  drag.extend(a,4);check(a,false,true,true,true,true,false);
  drag.extend(a,2);check(a,false,true,true,false,false,false);
  drag.extend(a,0);check(a,true,true,false,false,false,false);
  drag.end();drag.extend(a,5);check(a,true,true,false,false,false,false);
  a=new boolean[]{true,false,false,false,true,false};drag.begin(a,2);drag.extend(a,3);check(a,true,false,true,true,true,false);
  drag.extend(a,2);check(a,true,false,true,false,true,false);
  drag.extend(a,999);check(a,true,false,true,true,true,true);
  drag.end();a=new boolean[]{false};drag.begin(a,0);drag.extend(a,-5);check(a,true);drag.end();
  a=new boolean[0];drag.begin(a,0);drag.extend(a,0);check(a);drag.end();
  System.out.println("PASS: 10 drag selection checks — anchor, contiguous span, reverse/shrink, additive selection, bounds, end and empty list");
 }
}
