package com.kage.reader.core;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;

import com.kage.reader.KageApp;
import com.kage.reader.database.MangaRecord;
import com.kage.reader.sources.CancellationToken;
import com.kage.reader.sources.Capability;
import com.kage.reader.sources.ChapterEntry;
import com.kage.reader.sources.MangaSource;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Looks for new chapters of the user's favourites. The first check of a favourite only records the
 * chapters that already exist; later checks count chapters that were not there before. The count stays
 * until the manga is opened. State is kept in a small preferences file (no database migration).
 *
 * Checks run while the app is open (see MainActivity); this is not a background service.
 */
public final class UpdateChecker {
    public interface Listener {
        void onUpdatesChanged();
    }

    private static final UpdateChecker INSTANCE = new UpdateChecker();

    public static UpdateChecker get() {
        return INSTANCE;
    }

    /** Minimum gap between automatic checks; opening the Updates tab always checks. */
    public static final long AUTO_INTERVAL_MS = 15L * 60L * 1000L;

    private static final String PREF = "yomi_updates";
    private static final String KEY = "state";

    private final Handler main = new Handler(Looper.getMainLooper());
    private final CopyOnWriteArrayList<Listener> listeners = new CopyOnWriteArrayList<>();
    private final AtomicBoolean running = new AtomicBoolean(false);
    private volatile long lastRun = 0L;
    private JSONObject state;   // guarded by this

    private UpdateChecker() {}

    private static String key(String sourceId, String mangaId) {
        return sourceId + "\n" + mangaId;
    }

    private SharedPreferences prefs() {
        return KageApp.get().getSharedPreferences(PREF, Context.MODE_PRIVATE);
    }

    private JSONObject state() {
        if (state == null) {
            try {
                state = new JSONObject(prefs().getString(KEY, "{}"));
            } catch (JSONException e) {
                state = new JSONObject();
            }
        }
        return state;
    }

    private void save() {
        prefs().edit().putString(KEY, state().toString()).apply();
    }

    public void addListener(Listener l) {
        if (!listeners.contains(l)) listeners.add(l);
    }

    public void removeListener(Listener l) {
        listeners.remove(l);
    }

    private void notifyChanged() {
        main.post(new Runnable() {
            @Override
            public void run() {
                for (Listener l : listeners) l.onUpdatesChanged();
            }
        });
    }

    // ----------------------------------------------------------------- queries

    public synchronized boolean hasUpdates() {
        JSONObject s = state();
        Iterator<String> it = s.keys();
        while (it.hasNext()) {
            JSONObject o = s.optJSONObject(it.next());
            if (o != null && o.optInt("n", 0) > 0) return true;
        }
        return false;
    }

    public synchronized int newCount(String sourceId, String mangaId) {
        JSONObject o = state().optJSONObject(key(sourceId, mangaId));
        return o == null ? 0 : o.optInt("n", 0);
    }

    public synchronized long lastNewAt(String sourceId, String mangaId) {
        JSONObject o = state().optJSONObject(key(sourceId, mangaId));
        return o == null ? 0L : o.optLong("t", 0L);
    }

    /** Clears the new-chapter count of one manga (called when the user opens it). */
    public void markSeen(String sourceId, String mangaId) {
        boolean changed = false;
        synchronized (this) {
            JSONObject o = state().optJSONObject(key(sourceId, mangaId));
            if (o != null && o.optInt("n", 0) > 0) {
                try {
                    o.put("n", 0);
                    save();
                    changed = true;
                } catch (JSONException ignored) {
                    // leave the count as it was
                }
            }
        }
        if (changed) notifyChanged();
    }

    // ------------------------------------------------------------------ checks

    /** Starts a check of all favourites. Without force it is skipped if one ran recently. */
    public void check(boolean force){check(force,null);}
    public void check(boolean force,Runnable completed) {
        long now = System.currentTimeMillis();
        if (!force && now - lastRun < AUTO_INTERVAL_MS){if(completed!=null)completed.run();return;}
        if (!running.compareAndSet(false, true)){if(completed!=null)completed.run();return;}
        lastRun = now;
        KageApp.get().io().execute(new Runnable() {
            @Override
            public void run() {
                try {
                    runCheck();
                } catch (RuntimeException ignored) {
                    // a failed check must never crash the app; try again next time
                } finally {
                    running.set(false);
                    if(completed!=null)completed.run();
                }
            }
        });
    }

    private void runCheck() {
        KageApp app = KageApp.get();
        List<MangaRecord> favourites = app.db().listFavourites();
        Set<String> keep = new HashSet<>();
        CancellationToken token = new CancellationToken();
        java.util.List<String> notices=new java.util.ArrayList<>();
        for (MangaRecord f : favourites) {
            keep.add(key(f.sourceId, f.sourceMangaId));
            MangaSource source = app.registry().getConnector(f.sourceId);
            if (source == null || !source.getInfo().supports(Capability.CHAPTERS)) continue;
            List<ChapterEntry> chapters;
            try {
                chapters = source.getChapters(f.sourceMangaId, token);
            } catch (Exception e) {
                continue;   // this source is unreachable right now; others still get checked
            }
            if (chapters == null || chapters.isEmpty()) continue;
            int before=newCount(f.sourceId,f.sourceMangaId);
            if (apply(f, chapters)){notifyChanged();int added=newCount(f.sourceId,f.sourceMangaId)-before;if(added>0)notices.add(f.title+" · "+added+" new chapter(s)");}
        }
        if (prune(keep)) notifyChanged();
        if(!notices.isEmpty()){
            android.app.Notification.InboxStyle style=new android.app.Notification.InboxStyle();for(String line:notices)style.addLine(line);
            AppNotifications.post(app,AppNotifications.FAVOURITES,AppNotifications.FAVOURITE_ID,AppNotifications.builder(app,AppNotifications.FAVOURITES).setContentTitle("Yomi · Favourite updates").setContentText(notices.size()+" favourite(s) have new chapters").setStyle(style).setAutoCancel(true).build());
        }
    }

    private synchronized boolean apply(MangaRecord f, List<ChapterEntry> chapters) {
        JSONObject s = state();
        String k = key(f.sourceId, f.sourceMangaId);
        JSONObject o = s.optJSONObject(k);
        try {
            if (o == null) {
                JSONArray ids = new JSONArray();
                for (ChapterEntry c : chapters) if (c != null && c.id != null) ids.put(c.id);
                JSONObject fresh = new JSONObject();
                fresh.put("k", ids);
                fresh.put("n", 0);
                fresh.put("t", 0L);
                s.put(k, fresh);
                save();
                return false;
            }
            Set<String> known = new HashSet<>();
            JSONArray old = o.optJSONArray("k");
            if (old != null) for (int i = 0; i < old.length(); i++) known.add(old.optString(i));
            int added = 0;
            JSONArray merged = old != null ? old : new JSONArray();
            for (ChapterEntry c : chapters) {
                if (c == null || c.id == null) continue;
                if (known.add(c.id)) {
                    added++;
                    merged.put(c.id);
                }
            }
            if (added == 0) return false;
            o.put("k", merged);
            o.put("n", o.optInt("n", 0) + added);
            o.put("t", System.currentTimeMillis());
            save();
            return true;
        } catch (JSONException e) {
            return false;
        }
    }

    /** Forgets manga that are no longer favourites. */
    private synchronized boolean prune(Set<String> keep) {
        JSONObject s = state();
        List<String> drop = new java.util.ArrayList<>();
        Iterator<String> it = s.keys();
        while (it.hasNext()) {
            String k = it.next();
            if (!keep.contains(k)) drop.add(k);
        }
        if (drop.isEmpty()) return false;
        for (String k : drop) s.remove(k);
        save();
        return true;
    }
}
