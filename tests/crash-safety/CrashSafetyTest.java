import com.kage.reader.core.ImageSafety;
import com.kage.reader.core.ReaderSession;
import com.kage.reader.sources.PageResult;
import com.kage.reader.sources.ChapterEntry;
import java.io.*;
import java.util.*;
public final class CrashSafetyTest {
    private static int checks;
    private static void check(boolean ok,String why){checks++;if(!ok)throw new AssertionError(why);}
    public static void main(String[] args)throws Exception {
        check(!ImageSafety.hasUrl(null),"null URL");check(!ImageSafety.hasUrl("  \t"),"blank URL");check(ImageSafety.hasUrl("https://example.org/a.jpg"),"valid URL");
        check("".equals(ImageSafety.tag(null)),"null-safe tag");
        Map<String,String> raw=new HashMap<>();raw.put(null,"bad");raw.put("bad",null);raw.put("Referer","https://example.org");
        Map<String,String> safe=ImageSafety.headers(raw);raw.clear();check(safe.size()==1&&safe.containsKey("Referer"),"filtered snapshot headers");check(ImageSafety.headers(null).isEmpty(),"null headers");
        check(ImageSafety.sampleSize(5,5,5,4)==4,"ceil-rounded decode dimensions stay within budget");
        int sample=ImageSafety.sampleSize(1000,30000,1000,6000000);check(sample==4,"tall page sampled by memory budget");
        check(ImageSafety.sampleSize(800,1200,800,6000000)==1,"ordinary page unchanged");
        sample=ImageSafety.sampleSize(Integer.MAX_VALUE,Integer.MAX_VALUE,1,262144);check(sample>1&&(sample&(sample-1))==0,"overflow safe sampling");
        try{ImageSafety.sampleSize(0,20,20,1);throw new AssertionError("invalid bounds accepted");}catch(IOException expected){checks++;}
        check(ImageSafety.readLimited(new ByteArrayInputStream(new byte[32]),32).length==32,"exact limit");
        try{ImageSafety.readLimited(new ByteArrayInputStream(new byte[33]),32);throw new AssertionError("oversized response accepted");}catch(IOException expected){checks++;}
        check(new PageResult<String>(null,false).items.isEmpty(),"null list");
        List<String> input=new ArrayList<>(Arrays.asList("a",null,"b"));PageResult<String> result=new PageResult<>(input,true);input.clear();check(result.items.equals(Arrays.asList("a","b"))&&result.hasNext,"non-null immutable snapshot");
        try{result.items.add("x");throw new AssertionError("result mutable");}catch(UnsupportedOperationException expected){checks++;}
        List<ChapterEntry> chapters=new ArrayList<>();chapters.add(null);ReaderSession.set("s","m",chapters);chapters.clear();check(ReaderSession.get("s","m").size()==1,"reader input snapshot");
        ReaderSession.get("s","m").clear();check(ReaderSession.get("s","m").size()==1,"reader output snapshot");check(ReaderSession.get("other","m")==null,"reader key guard");ReaderSession.set("s","m",null);check(ReaderSession.get("s","m")==null,"null reader session");
        System.out.println("CrashSafetyTest: "+checks+" checks passed");
    }
}
