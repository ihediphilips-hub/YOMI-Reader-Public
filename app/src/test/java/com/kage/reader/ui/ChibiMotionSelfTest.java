package com.kage.reader.ui;
import java.io.*;
import java.util.*;
/** Run with a JDK. Android visibility/reduced-motion tests remain in ChibiThemeDeviceTest. */
public final class ChibiMotionSelfTest {
    private static int checks;
    private static void check(boolean ok,String message) {checks++;if(!ok)throw new AssertionError(message);}
    public static void main(String[] args) throws Exception {
        check(ChibiMotion.COUNT==15,"15 actions");
        check(ChibiMotion.Mood.values().length==15,"15 named emotions");
        boolean[] reached=new boolean[15];
        for(ChibiMotion.Page page:ChibiMotion.Page.values()) {
            int last=-1;
            for(int i=0;i<3000;i++) {
                int a=ChibiMotion.choose(page);
                check(ChibiMotion.allowed(page,a),"pool routing");
                check(a!=last,"immediate repeat");last=a;reached[a]=true;
            }
        }
        for(boolean r:reached)check(r,"action unreachable");
        check(ChibiMotion.pageFor("Your library is empty.")==ChibiMotion.Page.WELCOME,"library");
        check(ChibiMotion.pageFor("No recent updates.")==ChibiMotion.Page.WAITING,"updates");
        check(ChibiMotion.pageFor("No matching settings.")==ChibiMotion.Page.SEARCH,"search");
        check(ChibiMotion.pageFor("Pages aren't available from this source.")==ChibiMotion.Page.UNAVAILABLE,"unavailable");
        check(ChibiMotion.pageFor("No reading history yet.")==ChibiMotion.Page.EMPTY,"history");
        float[] begin=new float[8],end=new float[8],s=new float[8];
        for(int a=0;a<15;a++) {
            ChibiMotion.sample(a,0,begin);ChibiMotion.sample(a,1,end);
            for(int k=0;k<8;k++)check(Math.abs(begin[k]-end[k])<.0001,"loop seam "+a+"/"+k);
            boolean moving=false;
            for(int i=0;i<=1000;i++) {
                ChibiMotion.sample(a,i/1000f,s);
                for(int k=0;k<8;k++) {check(Float.isFinite(s[k]),"finite");moving|=Math.abs(s[k]-begin[k])>.01;}
                check(s[3]>=0&&s[3]<=1.001,"blink range");
            }
            check(moving,"static action "+a);
        }
        if(args.length>=2) {
            // Read sprite landmark arrays from the actual installed view, not a parallel copy.
            StringBuilder sb=new StringBuilder();
            try(java.io.BufferedReader reader=new java.io.BufferedReader(new java.io.InputStreamReader(new java.io.FileInputStream(args[0]),"UTF-8"))) {
                String line; while((line=reader.readLine())!=null) sb.append(line).append('\n');
            }
            String source=sb.toString();
            String arrays=source.substring(source.indexOf("ANCHORS={{")+9,source.indexOf(";",source.indexOf("ANCHORS={{")));
            String[] people=arrays.replace("{{","").replace("}}","").split("\\},\\{");
            try(PrintWriter out=new PrintWriter(new java.io.OutputStreamWriter(new java.io.FileOutputStream(args[1]),"UTF-8"))) {
                out.print("{\"people\":[");
                for(int who=0;who<2;who++) {
                    if(who>0)out.print(",");
                    String[] values=people[who].replace("{","").replace("}","").split(",");
                    float[] anchors=new float[values.length];for(int i=0;i<values.length;i++)anchors[i]=Float.parseFloat(values[i].replace("f",""));
                    out.print("{\"anchors\":"+Arrays.toString(anchors)+",\"frames\":[");
                    float[] xy=new float[2];
                    for(int action=0;action<15;action++) {
                        if(action>0)out.print(",");out.print("[");
                        for(int frame=0;frame<24;frame++) {
                            if(frame>0)out.print(",");
                            ChibiMotion.sample(action,frame/24f,s);
                            out.print("{\"state\":"+Arrays.toString(s)+",\"mesh\":[");
                            boolean comma=false;
                            for(int row=0;row<=38;row++)for(int col=0;col<=32;col++) {
                                ChibiMotion.transform(anchors,s,anchors[0]*col/32,anchors[1]*row/38,xy);
                                check(Float.isFinite(xy[0])&&Float.isFinite(xy[1]),"finite mesh");
                                // Padded transparent sprite prevents articulation clipping.
                                if(comma)out.print(",");comma=true;out.print("["+xy[0]+","+xy[1]+"]");
                            }
                            out.print("],\"features\":[");
                            for(int k=5;k<=13;k+=4) {
                                if(k>5)out.print(",");ChibiMotion.transform(anchors,s,anchors[k],anchors[k+1],xy);out.print("["+xy[0]+","+xy[1]+"]");
                            }
                            out.print("]}");
                        }
                        out.print("]");
                    }
                    out.print("]}");
                    ChibiMotion.sample(3,.7f,s);
                    ChibiMotion.transform(anchors,s,anchors[0]*.5f,anchors[1]-.5f,xy);
                    check(Math.abs(xy[0]-anchors[0]*.5f)<.001&&Math.abs(xy[1]-(anchors[1]-.5f))<.001,"torso anchored");
                }
                out.print("]}");
            }
        }
        System.out.println("PASS ChibiMotionSelfTest: "+checks+" checks; 15 loops, page pools, no repeats, loop seams, bounded blink, finite mesh and anchored torso.");
    }
}
