#!/usr/bin/env python3
"""Runs the actual ReaderPages lane with JVM UI/cache doubles; NOT an Android/device test."""
from pathlib import Path
import subprocess, os
root=Path(__file__).resolve().parents[2]
s=(root/'app/src/main/java/com/kage/reader/core/ImageLoader.java').read_text()
a=s.index('    public final class ReaderPages implements AutoCloseable {')
b=s.index('    public void loadLogo(',a)
lane=s[a:b]
geometry=(root/'app/src/main/java/com/kage/reader/core/ReaderGeometry.java').read_text().replace('package com.kage.reader.core;','').replace('public final class ReaderGeometry','final class ReaderGeometry')
build=root/'app/build/reader-lane-self-test';build.mkdir(parents=True,exist_ok=True)
harness=r'''import java.util.*;import java.util.concurrent.*;
public class OrderedReaderHarness {
 static class Bitmap { final String url; Bitmap(String u){url=u;} int getWidth(){return 100;}int getHeight(){return 200;} }
 static class ImageView { Object tag; Bitmap bitmap; void setTag(Object t){tag=t;} Object getTag(){return tag;} void setImageBitmap(Bitmap b){bitmap=b;} }
 static class CancellationToken { volatile boolean cancelled; CancellationToken allowInteractiveVerification(){return this;} boolean isCancelled(){return cancelled;} void cancel(){cancelled=true;} void throwIfCancelled()throws Exception{if(cancelled)throw new Exception("cancelled");} }
 interface Listener {void onLoaded(Bitmap b);void onError(Exception e);}
 static class Main {void post(Runnable r){r.run();}}
 final Main main=new Main();final Map<String,Bitmap> cache=new ConcurrentHashMap<>();final Map<ImageView,CancellationToken> tokens=new HashMap<>();
 final List<String> fetched=Collections.synchronizedList(new ArrayList<>());
 final Map<String,Integer> attempts=new ConcurrentHashMap<>();
 volatile CountDownLatch gate;volatile boolean failOne;
 String identity(String u,Map<String,String> h){return u;}
 CancellationToken bind(ImageView v,String u){CancellationToken old=tokens.get(v);if(old!=null)old.cancel();CancellationToken t=new CancellationToken();tokens.put(v,t);v.setTag(u);v.bitmap=null;return t;}
 Bitmap fetch(String u,int w,Map<String,String> h,CancellationToken t)throws Exception{t.throwIfCancelled();fetched.add(u);int n=attempts.merge(u,1,Integer::sum);if(u.equals("0")&&gate!=null)gate.await(3,TimeUnit.SECONDS);t.throwIfCancelled();if(failOne&&u.equals("1")&&n==1)throw new Exception("fixture failure");Thread.sleep(5);return new Bitmap(u);}
''' + lane + r'''
 static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
 static void await(java.util.function.BooleanSupplier done)throws Exception {long until=System.currentTimeMillis()+3000;while(!done.getAsBoolean()&&System.currentTimeMillis()<until)Thread.sleep(5);check(done.getAsBoolean(),"timeout");}
 static Listener listener(CountDownLatch latch){return new Listener(){public void onLoaded(Bitmap b){latch.countDown();}public void onError(Exception e){throw new AssertionError(e);}};}
 public static void main(String[] args)throws Exception {
  OrderedReaderHarness h=new OrderedReaderHarness();h.gate=new CountDownLatch(1);ReaderPages p=h.new ReaderPages(Arrays.asList("0","1","2","3"),100,null);
  ImageView first=new ImageView(),last=new ImageView();CountDownLatch done=new CountDownLatch(2);final OrderedReaderHarness initialH=h;await(()->initialH.fetched.size()==1);p.load(last,3,listener(done),false);p.load(first,0,listener(done),false);h.gate.countDown();check(done.await(3,TimeUnit.SECONDS),"delivery");await(()->initialH.fetched.size()==4);check(h.fetched.equals(Arrays.asList("0","3","1","2")),"visible pages take priority over speculation");check(h.attempts.get("3")==1,"duplicate suppression");p.close();System.out.println("PASS: visible requests outrank speculative pages; one fetch per page");
  h=new OrderedReaderHarness();h.failOne=true;p=h.new ReaderPages(Arrays.asList("0","1","2"),100,null);final OrderedReaderHarness retryH=h;await(()->retryH.fetched.size()==3);ImageView retry=new ImageView();CountDownLatch failed=new CountDownLatch(1);p.load(retry,1,new Listener(){public void onLoaded(Bitmap b){throw new AssertionError("must fail first");}public void onError(Exception e){failed.countDown();}},false);check(failed.await(3,TimeUnit.SECONDS),"error surfaced");CountDownLatch recovered=new CountDownLatch(1);p.load(retry,1,listener(recovered),true);check(recovered.await(3,TimeUnit.SECONDS),"retry recovers");check(h.attempts.get("1")==2,"only failed page retried");p.close();System.out.println("PASS: failure does not block later pages; explicit retry succeeds");
  h=new OrderedReaderHarness();h.gate=new CountDownLatch(1);p=h.new ReaderPages(Arrays.asList("0","1"),100,null);ImageView recycled=new ImageView();CountDownLatch replaced=new CountDownLatch(1);p.load(recycled,0,new Listener(){public void onLoaded(Bitmap b){throw new AssertionError("stale row");}public void onError(Exception e){throw new AssertionError("stale error");}},false);p.load(recycled,1,listener(replaced),false);h.gate.countDown();check(replaced.await(3,TimeUnit.SECONDS),"recycled delivery");check(recycled.bitmap.url.equals("1"),"correct row");p.close();System.out.println("PASS: recycled view never displays old page");
  h=new OrderedReaderHarness();p=h.new ReaderPages(Arrays.asList("0","1"),100,null);final OrderedReaderHarness appendH=h;await(()->appendH.fetched.size()==2);ImageView appended=new ImageView();p.append(Arrays.asList("2","3"));CountDownLatch appendedDone=new CountDownLatch(1);p.load(appended,3,listener(appendedDone),false);check(appendedDone.await(3,TimeUnit.SECONDS),"appended page delivery");check(appended.bitmap.url.equals("3"),"appended chapter correct");check(h.attempts.get("0")==1,"existing chapter not fetched twice");check(p.height(0,500)==1000,"decoded dimensions retained");p.close();System.out.println("PASS: next chapter extends same lane and retains prior page geometry");
  h=new OrderedReaderHarness();h.gate=new CountDownLatch(1);p=h.new ReaderPages(Arrays.asList("0","1","2"),100,null);final OrderedReaderHarness cancelH=h;await(()->cancelH.fetched.size()==1);p.close();h.gate.countDown();Thread.sleep(50);check(h.fetched.size()==1,"no stale chapter fetching");System.out.println("PASS: close cancels chapter and pending pages");
 }
}
'''
java=build/'OrderedReaderHarness.java';java.write_text(harness+"\n"+geometry)
java_home=os.environ.get('JAVA_HOME','')
compiler=str(Path(java_home)/'bin/javac') if java_home else 'javac'
runtime=str(Path(java_home)/'bin/java') if java_home else 'java'
subprocess.run([compiler,'-d',str(build),str(java)],check=True)
subprocess.run([runtime,'-cp',str(build),'OrderedReaderHarness'],check=True,timeout=20)
