package com.kage.reader.ui;

import java.util.Locale;
import java.util.Random;

/** Fifteen hand-authored articulated loops. No Android dependencies: tested on the JVM. */
public final class ChibiMotion {
    public enum Mood { GENTLE_BLINK,DOUBLE_BLINK,SHY_SMILE,CURIOUS_TILT,PUZZLED,SURPRISED,LAUGH,SAD,ANGRY,SLEEPY_YAWN,LOOK_AROUND,NOD_YES,SHAKE_NO,THINK,CHEER }
    public enum Page { WELCOME, SEARCH, WAITING, EMPTY, UNAVAILABLE }
    public static final int COUNT = 15;
    public static final int[] DURATION = {2600,3000,3600,3400,3800,2800,3000,4200,2600,4600,4400,2600,2400,3800,2800};
    private static final float[][][] KEYS = {
        {{0f,0f,0f,0f,0f,1f,0f,1f},
         {0.3f,0f,0f,0f,0.08f,1f,0f,1f},
         {0.44f,0f,0f,0f,1f,1f,0f,1f},
         {0.58f,0f,0f,0f,0.05f,1f,0f,1f},
         {1f,0f,0f,0f,0f,1f,0f,1f}},
        {{0f,0f,0f,0f,0f,1f,0f,1f},
         {0.16f,0f,0f,0f,1f,1f,0f,1f},
         {0.28f,0f,0f,0f,0f,1f,0f,1f},
         {0.52f,0f,0f,0f,1f,1f,0f,1f},
         {0.66f,0f,0f,0f,0f,1f,0f,1f},
         {1f,0f,0f,0f,0f,1f,0f,1f}},
        {{0f,0f,0f,0f,0f,0.55f,0f,1f},
         {0.22f,-6f,0f,3f,1f,0.18f,1f,1f},
         {0.55f,-7f,0f,4f,0f,0.12f,1.5f,1f},
         {0.8f,-3f,0f,2f,0f,0.45f,0.5f,1f},
         {1f,0f,0f,0f,0f,0.55f,0f,1f}},
        {{0f,0f,0f,0f,0f,0.9f,0f,1f},
         {0.25f,9f,0.1f,-1f,0f,1f,2.5f,1.04f},
         {0.7f,10f,0.12f,-1f,1f,1f,3f,1.04f},
         {0.85f,4f,0f,0f,0f,1f,0f,1f},
         {1f,0f,0f,0f,0f,0.9f,0f,1f}},
        {{0f,0f,0f,0f,0f,1f,0f,1f},
         {0.18f,-8f,0.15f,0f,0f,1f,2f,1f},
         {0.34f,-2f,0f,0f,0f,1f,0f,1f},
         {0.5f,-9f,0.18f,1f,0f,1f,3f,1f},
         {0.82f,-4f,0f,0f,1f,1f,1f,1f},
         {1f,0f,0f,0f,0f,1f,0f,1f}},
        {{0f,0f,0f,0f,0f,0.8f,0f,1f},
         {0.1f,-2f,0f,-4f,0f,1f,3f,1.03f},
         {0.18f,-3f,0f,-7f,0f,1f,4f,1.1f},
         {0.46f,-2f,0f,-6f,0f,1f,4f,1.08f},
         {0.7f,0f,0f,0f,1f,0.9f,1f,1f},
         {1f,0f,0f,0f,0f,0.8f,0f,1f}},
        {{0f,0f,0f,0f,0f,0.5f,0f,1f},
         {0.12f,0f,0f,4f,1f,0.25f,1f,1f},
         {0.26f,2f,0f,-2f,0f,0.9f,2f,1f},
         {0.4f,0f,0f,4f,1f,0.25f,1f,1f},
         {0.54f,2f,0f,-2f,0f,0.9f,2f,1f},
         {0.8f,0f,0f,1f,0f,0.6f,0f,1f},
         {1f,0f,0f,0f,0f,0.5f,0f,1f}},
        {{0f,0f,0f,0f,0f,0.85f,0f,1f},
         {0.3f,3f,0f,5f,0f,0.4f,-3f,1f},
         {0.6f,5f,0f,8f,0f,0.25f,-4f,1f},
         {0.85f,2f,0f,3f,1f,0.6f,-1f,1f},
         {1f,0f,0f,0f,0f,0.85f,0f,1f}},
        {{0f,0f,0f,0f,0f,0.7f,0f,1f},
         {0.1f,-3f,0f,2f,0f,0.3f,-4f,1f},
         {0.22f,3f,0f,2f,0f,0.3f,-4f,1f},
         {0.34f,-3f,0f,2f,0f,0.3f,-4f,1f},
         {0.46f,3f,0f,2f,0f,0.3f,-4f,1f},
         {0.62f,-2f,0f,1f,1f,0.55f,-2f,1f},
         {1f,0f,0f,0f,0f,0.7f,0f,1f}},
        {{0f,0f,0f,0f,0f,0.9f,0f,1f},
         {0.15f,2f,0f,3f,1f,0.6f,0f,1f},
         {0.3f,0f,0f,6f,1f,1f,2f,1f},
         {0.52f,0f,0f,8f,0.9f,1f,2f,1f},
         {0.7f,0f,0f,4f,1f,0.6f,0f,1f},
         {0.88f,0f,0f,1f,0f,0.9f,0f,1f},
         {1f,0f,0f,0f,0f,0.9f,0f,1f}},
        {{0f,0f,0f,0f,0f,1f,0f,1f},
         {0.18f,0f,0.55f,0f,0f,1f,0f,1f},
         {0.42f,0f,0.6f,0f,1f,1f,0f,1f},
         {0.58f,0f,-0.55f,0f,0f,1f,0f,1f},
         {0.8f,0f,-0.5f,0f,0f,1f,0f,1f},
         {1f,0f,0f,0f,0f,1f,0f,1f}},
        {{0f,0f,0f,0f,0f,1f,0f,1f},
         {0.12f,0f,0f,6f,1f,1f,0f,1f},
         {0.26f,0f,0f,-2f,0f,1f,0f,1f},
         {0.4f,0f,0f,6f,1f,1f,0f,1f},
         {0.56f,0f,0f,-1f,0f,1f,0f,1f},
         {1f,0f,0f,0f,0f,1f,0f,1f}},
        {{0f,0f,0f,0f,0f,1f,0f,1f},
         {0.1f,-5f,0f,1f,0f,1f,1f,1f},
         {0.22f,5f,0f,1f,0f,1f,1f,1f},
         {0.34f,-5f,0f,1f,0f,1f,1f,1f},
         {0.46f,5f,0f,1f,1f,1f,1f,1f},
         {0.6f,-2f,0f,0f,0f,1f,0f,1f},
         {1f,0f,0f,0f,0f,1f,0f,1f}},
        {{0f,0f,0f,0f,0f,0.9f,0f,1f},
         {0.24f,8f,0.2f,-3f,0f,0.35f,2f,1f},
         {0.56f,9f,0.22f,-4f,1f,0.3f,2.5f,1f},
         {0.8f,4f,0.05f,-1f,0f,0.6f,0f,1f},
         {1f,0f,0f,0f,0f,0.9f,0f,1f}},
        {{0f,0f,0f,0f,0f,0.2f,0f,1f},
         {0.14f,-3f,0f,-5f,1f,0.6f,2f,1.02f},
         {0.3f,0f,0f,3f,0f,0.2f,0f,1f},
         {0.46f,3f,0f,-5f,1f,0.6f,2f,1.02f},
         {0.64f,0f,0f,3f,0f,0.2f,0f,1f},
         {1f,0f,0f,0f,0f,0.2f,0f,1f}}
    };
    private static final int[][] POOLS = {
        {0,2,6,11,14},       // Library / favourites / bookmarks: welcoming
        {3,4,5,10,13},      // Search / filters: curious or puzzled
        {1,7,9,11,13},      // Updates / chapters: waiting, sleepy, thoughtful
        {0,2,3,10,11,13},   // History / repositories / migration: neutral
        {1,4,7,8,12}        // Unavailable / error: worried, sad, frustrated
    };
    private static final int[] LAST = {-1,-1,-1,-1,-1};
    private static final Random RNG = new Random();
    private ChibiMotion() {}
    public static Page pageFor(String context) {
        String s = context == null ? "" : context.toLowerCase(Locale.ROOT);
        if (s.contains("unavailable") || s.contains("couldn't") || s.contains("failed")
                || s.contains("aren't available") || s.contains("not available")
                || s.contains("offline downloads") || s.contains("no searchable")
                || s.contains("no sources to search")) return Page.UNAVAILABLE;
        if (s.contains("search") || s.contains("matching") || s.contains("results")
                || s.contains("sources found")) return Page.SEARCH;
        if (s.contains("updates") || s.contains("chapters") || s.contains("pages in")) return Page.WAITING;
        if (s.contains("library") || s.contains("bookmark") || s.contains("favourite")) return Page.WELCOME;
        return Page.EMPTY;
    }
    public static boolean allowed(Page page, int action) {
        if (page == null || action < 0 || action >= COUNT) return false;
        for (int a : POOLS[page.ordinal()]) if (a == action) return true;
        return false;
    }
    public static synchronized int choose(Page page) {
        int p = (page == null ? Page.EMPTY : page).ordinal();
        int[] pool = POOLS[p];
        int next;
        do { next = pool[RNG.nextInt(pool.length)]; } while (next == LAST[p] && pool.length > 1);
        LAST[p] = next;
        return next;
    }
    public static float smooth(float f) { f = Math.max(0f, Math.min(1f, f)); return f*f*(3f-2f*f); }
    /** Output: tilt degrees, yaw, nod, blink, mouth opening, brow lift, eye widen, arm angle. */
    public static void sample(int action, float phase, float[] out) {
        if (action < 0 || action >= COUNT || out.length < 8) throw new IllegalArgumentException();
        phase = Math.max(0f, Math.min(1f, phase));
        float[][] keys = KEYS[action];
        for (int i=0;i<keys.length-1;i++) {
            float[] a=keys[i], b=keys[i+1];
            if (phase >= a[0] && phase <= b[0]) {
                float f=smooth((phase-a[0])/(b[0]-a[0]));
                for (int j=0;j<7;j++) out[j]=a[j+1]+(b[j+1]-a[j+1])*f;
                break;
            }
        }
        float envelope=(float)Math.sin(Math.PI*phase); envelope*=envelope;
        if (action == 0) out[7]=12f*envelope*(float)Math.sin(6f*Math.PI*phase);
        else if (action == 1) out[7]=5f*envelope*(float)Math.sin(8f*Math.PI*phase);
        else if (action == 14) out[7]=-7f*envelope;
        else out[7]=0f;
    }
    /** Exact mesh deformation, shared with the JVM geometry/render verification. */
    public static void transform(float[] a, float[] state, float vx, float vy, float[] out) {
        float hw=smooth((a[3]+a[4]*.25f-vy)/a[4]);
        float x=vx-a[2], y=vy-a[3];
        float angle=(float)Math.toRadians(state[0])*hw;
        float ca=(float)Math.cos(angle),sa=(float)Math.sin(angle);
        x=x*(1f-.20f*Math.abs(state[1])*hw)+state[1]*a[0]*.026f*hw;
        float xx=x*ca-y*sa;
        y=x*sa+y*ca+state[2]*a[1]*.005f*hw;
        x=xx;
        if(vy<a[22]) { float lag=(a[22]-vy)/a[22]; x+=sa*a[0]*.02f*lag; }
        float bw=(float)Math.exp(-Math.pow((vy-a[21])/(a[1]*.055f),2))*hw;
        y-=state[5]*a[1]*.003f*bw;
        // Chin-rest / clasped-hand joint flex. Blend is compact to leave the torso anchored.
        float dx=(vx-a[17])/(a[19]*1.5f),dy=(vy-a[18])/(a[20]*1.5f);
        float weight=(float)Math.exp(-(dx*dx+dy*dy)*2.5f)*(1f-hw*.65f);
        float ha=(float)Math.toRadians(state[7]);
        float hx=vx-a[17],hy=vy-a[18];
        x+=((float)Math.cos(ha)*hx-(float)Math.sin(ha)*hy-hx)*weight;
        y+=((float)Math.sin(ha)*hx+(float)Math.cos(ha)*hy-hy)*weight;
        out[0]=x+a[2]; out[1]=y+a[3];
    }

}
