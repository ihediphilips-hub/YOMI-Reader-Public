package com.kage.reader.core;

import android.os.Handler;
import android.os.Looper;

import com.kage.reader.KageApp;

/** Runs work on the shared background pool and delivers results on the main thread. */
public final class Async {
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    public interface Work<T> {
        T run() throws Exception;
    }

    public interface Done<T> {
        void done(T result, Exception error);
    }

    private Async() {}

    public static <T> void run(final Work<T> work, final Done<T> done) {
        KageApp.get().io().execute(new Runnable() {
            @Override
            public void run() {
                T result = null;
                Exception error = null;
                try {
                    result = work.run();
                } catch (Exception e) {
                    error = e;
                } catch (OutOfMemoryError memory) {
                    error = new java.io.IOException("Not enough memory to complete this operation. Try again.");
                } catch (LinkageError unavailable) {
                    error = new java.io.IOException("This source requires unavailable runtime support.", unavailable);
                }
                final T r = result;
                final Exception err = error;
                MAIN.post(new Runnable() {
                    @Override
                    public void run() {
                        done.done(r, err);
                    }
                });
            }
        });
    }

    /** Fire-and-forget background work (e.g. saving progress). */
    public static void io(Runnable r) {
        KageApp.get().io().execute(r);
    }

    public static void main(Runnable r) {
        MAIN.post(r);
    }
}
