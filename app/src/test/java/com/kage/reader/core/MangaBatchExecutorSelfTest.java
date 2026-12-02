package com.kage.reader.core;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

/** Real shared scheduler tests; no claim to replace Android storage/SAF/device acceptance tests. */
public final class MangaBatchExecutorSelfTest {
    private static int checks;
    private static void check(boolean condition,String message){checks++;if(!condition)throw new AssertionError(message);}
    public static void main(String[] args)throws Exception {
        for(int cap:new int[]{1,2,3}){
            try(MangaBatchExecutor scheduler=new MangaBatchExecutor(cap)){
                AtomicInteger live=new AtomicInteger(),peak=new AtomicInteger();CountDownLatch entered=new CountDownLatch(cap),release=new CountDownLatch(1),finished=new CountDownLatch(3);
                Map<String,List<String>> order=new ConcurrentHashMap<>();
                for(String lane:Arrays.asList("source/a","source/b","other/c")){
                    check(scheduler.submit(lane,()->{
                        int n=live.incrementAndGet();peak.accumulateAndGet(n,Math::max);entered.countDown();
                        try{if(!release.await(5,TimeUnit.SECONDS))throw new AssertionError("lane barrier");List<String> chapters=new ArrayList<>();for(int i=1;i<=100;i++)chapters.add("opaque-id-"+i);order.put(lane,chapters);}
                        catch(InterruptedException e){Thread.currentThread().interrupt();}finally{live.decrementAndGet();finished.countDown();}
                    }),"new manga lane accepted");
                    check(!scheduler.submit(lane,()->{throw new AssertionError("same manga duplicated");}),"same manga never concurrent");
                }
                check(entered.await(5,TimeUnit.SECONDS),"configured manga lanes actually started together");check(peak.get()==cap,"bounded simultaneous manga count");release.countDown();check(finished.await(5,TimeUnit.SECONDS),"all three manga complete");
                for(List<String> chapters:order.values()){check(chapters.size()==100,"100 selected chapters retained");for(int i=0;i<100;i++)check(chapters.get(i).equals("opaque-id-"+(i+1)),"sequential chapter order");}
                long until=System.nanoTime()+TimeUnit.SECONDS.toNanos(5);while(!scheduler.isIdle()&&System.nanoTime()<until)scheduler.awaitChange(20);check(scheduler.isIdle(),"scheduler drains");
            }
        }
        check(MangaBatchExecutor.percent(24,100)==24,"overall progress is completed chapters / selected batch");check(MangaBatchExecutor.percent(99,100)<100,"unfinished ZIP cannot complete manga");check(MangaBatchExecutor.percent(100,100)==100,"all chapters completed");check(MangaBatchExecutor.percent(0,0)==0,"empty progress safe");
        try(MangaBatchExecutor scheduler=new MangaBatchExecutor(1)){
            CountDownLatch started=new CountDownLatch(2),release=new CountDownLatch(1);for(String lane:Arrays.asList("one","two"))scheduler.submit(lane,()->{started.countDown();try{release.await(5,TimeUnit.SECONDS);}catch(InterruptedException e){Thread.currentThread().interrupt();}});
            scheduler.setParallelism(2);check(started.await(5,TimeUnit.SECONDS),"runtime parallelism change");release.countDown();
        }
        System.out.println("MangaBatchExecutorSelfTest: "+checks+" checks, 0 failures. Production shared scheduler only; Android, SAF and source networking not exercised.");
    }
}
