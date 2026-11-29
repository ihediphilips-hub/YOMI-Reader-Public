package com.kage.reader.sources;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.CopyOnWriteArrayList;
/** Cancellation aborts active network connections as well as parser loops. */
public final class CancellationToken {
    private final AtomicBoolean cancelled=new AtomicBoolean(false);
    // Interactive browser verification is permitted only for requests caused by an explicit user navigation.
    private volatile boolean interactiveVerificationAllowed=false;
    public CancellationToken allowInteractiveVerification(){interactiveVerificationAllowed=true;return this;}
    public boolean isInteractiveVerificationAllowed(){return interactiveVerificationAllowed;}
    private final CopyOnWriteArrayList<Runnable> hooks=new CopyOnWriteArrayList<>();
    public void cancel(){if(cancelled.compareAndSet(false,true)){for(Runnable h:hooks)h.run();hooks.clear();}}
    public boolean isCancelled(){return cancelled.get();}
    public void throwIfCancelled()throws SourceException{if(isCancelled())throw SourceException.cancelled();}
    public void onCancel(Runnable h){hooks.add(h);if(isCancelled() && hooks.remove(h))h.run();}
    public void removeHook(Runnable h){hooks.remove(h);}
}
