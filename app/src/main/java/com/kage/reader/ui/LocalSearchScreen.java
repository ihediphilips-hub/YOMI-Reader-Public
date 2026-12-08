package com.kage.reader.ui;

import com.kage.reader.MainActivity;
import com.kage.reader.core.DownloadManager;
import com.kage.reader.sources.MangaEntry;
import java.util.*;

/** Dedicated Local search. Includes history-cleared archives and opens through the offline reader. */
public final class LocalSearchScreen extends SavedSearchScreen {
    public LocalSearchScreen(MainActivity activity){super(activity,"local","Search local storage","Local storage is empty.");}
    @Override protected List<MangaEntry> load(){List<DownloadManager.Job> jobs=DownloadManager.get().snapshot();Collections.reverse(jobs);LinkedHashMap<String,MangaEntry> grouped=new LinkedHashMap<>();for(DownloadManager.Job job:jobs)if(DownloadManager.DONE.equals(job.status)&&job.output!=null&&!job.output.isEmpty())grouped.putIfAbsent(job.source+"\n"+job.manga,new MangaEntry(job.source,job.manga,job.title,job.cover));return new ArrayList<>(grouped.values());}
    @Override protected void open(MangaEntry entry){LocalReading.open(activity,entry);}
}
