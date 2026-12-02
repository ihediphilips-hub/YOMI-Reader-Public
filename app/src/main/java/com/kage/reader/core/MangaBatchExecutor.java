package com.kage.reader.core;

import java.util.*;
import java.util.concurrent.*;

/** Shared, JVM-testable scheduler: independent manga lanes, never two workers for one manga. */
public final class MangaBatchExecutor implements AutoCloseable {
    private final ThreadPoolExecutor pool;
    private final Set<String> lanes=new HashSet<>();
    public MangaBatchExecutor(int parallelism){int n=clamp(parallelism);pool=new ThreadPoolExecutor(n,n,30,TimeUnit.SECONDS,new LinkedBlockingQueue<>());}
    private static int clamp(int n){return Math.max(1,Math.min(4,n));}
    public synchronized void setParallelism(int n){n=clamp(n);if(n>pool.getMaximumPoolSize()){pool.setMaximumPoolSize(n);pool.setCorePoolSize(n);}else{pool.setCorePoolSize(n);pool.setMaximumPoolSize(n);}}
    public synchronized boolean submit(String manga,Runnable work){
        if(!lanes.add(manga))return false;
        try{pool.execute(()->{try{work.run();}finally{synchronized(this){lanes.remove(manga);notifyAll();}}});}
        catch(RuntimeException e){lanes.remove(manga);throw e;}
        return true;
    }
    public synchronized boolean isIdle(){return lanes.isEmpty();}
    public synchronized void awaitChange(long millis)throws InterruptedException{wait(millis);}
    @Override public void close(){pool.shutdownNow();}
    /** Completion is chapter-based; the unverified current ZIP never makes the batch 100%. */
    public static double percent(int completed,int selected){return selected<=0?0:100d*completed/selected;}
}
