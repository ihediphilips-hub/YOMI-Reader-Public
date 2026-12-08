import com.kage.reader.core.ReaderGeometry;
import com.kage.reader.core.NaturalOrder;
import java.util.*;
public final class ReaderGeometryTest {
    private static int checks;
    private static void check(boolean valid){checks++;if(!valid)throw new AssertionError("case "+checks);}
    public static void main(String[] args){
        check(ReaderGeometry.scaledHeight(1080,720,1440)==2160);
        check(ReaderGeometry.scaledHeight(720,1080,2160)==1440);
        check(ReaderGeometry.scaledHeight(1080,0,0)==1080);
        check(ReaderGeometry.scaledHeight(Integer.MAX_VALUE,1,Integer.MAX_VALUE)==Integer.MAX_VALUE/4);
        TreeMap<Integer,Integer> segments=new TreeMap<>();segments.put(0,6);segments.put(12,5);segments.put(20,4);
        check(ReaderGeometry.localPage(segments,0)==0);check(ReaderGeometry.localPage(segments,11)==11);check(ReaderGeometry.localPage(segments,12)==0);check(ReaderGeometry.localPage(segments,19)==7);check(ReaderGeometry.localPage(segments,20)==0);
        check(ReaderGeometry.pageCount(segments,0,25)==12);check(ReaderGeometry.pageCount(segments,12,25)==8);check(ReaderGeometry.pageCount(segments,20,25)==5);
        // Slider mapping: one chapter uses chapter-local numbers, never its global joined index.
        check(ReaderGeometry.sliderMax(segments,12,25)==7 && ReaderGeometry.sliderProgress(segments,13,25)==1);
        check(ReaderGeometry.sliderTarget(12,3,8)==15 && ReaderGeometry.sliderMax(segments,20,25)==4);
        List<String> chapters=new ArrayList<>(Arrays.asList("Chapter 10","Chapter 2","Chapter 1"));chapters.sort(NaturalOrder.INSTANCE);check(chapters.equals(Arrays.asList("Chapter 1","Chapter 2","Chapter 10")));
        check(NaturalOrder.INSTANCE.compare("page9999999999999999999.png","page10000000000000000000.png")<0);check(NaturalOrder.INSTANCE.compare("2 / 10.png","10 / 2.png")<0);
        check(NaturalOrder.INSTANCE.compare("page02.png","page2.png")!=0);check(NaturalOrder.INSTANCE.compare("Page2.png","page2.png")!=0);
        System.out.println("PASS: "+checks+" reader geometry, joined chapter coordinates and folder numeric ordering cases");
    }
}
