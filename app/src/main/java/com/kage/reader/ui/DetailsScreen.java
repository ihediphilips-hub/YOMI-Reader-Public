package com.kage.reader.ui;

import android.text.TextUtils;
import android.text.Html;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import com.kage.reader.KageApp;
import com.kage.reader.MainActivity;
import com.kage.reader.core.Async;
import com.kage.reader.core.Format;
import com.kage.reader.core.ReaderSession;
import com.kage.reader.core.Records;
import com.kage.reader.database.HistoryRecord;
import com.kage.reader.database.KageDatabase;
import com.kage.reader.sources.CancellationToken;
import com.kage.reader.sources.Capability;
import com.kage.reader.sources.ChapterEntry;
import com.kage.reader.sources.ChapterOrder;
import com.kage.reader.sources.MangaDetails;
import com.kage.reader.sources.MangaEntry;
import com.kage.reader.sources.MangaSource;
import com.kage.reader.sources.SourceException;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Manga details and chapter list. Opening this page never adds anything to History or Favourites;
 * both happen only through explicit actions (Add to Favourites) or real reading.
 */
public final class DetailsScreen extends Screen {
    private final MangaEntry entry;
    private MangaSource source;
    private MangaDetails details;
    private final List<ChapterEntry> chapters = new ArrayList<>();
    private boolean chaptersLoaded = false;
    private final CancellationToken token = new CancellationToken().allowInteractiveVerification();

    private long localId = -1;
    private boolean favourite = false;
    private HistoryRecord lastRead;
    private Set<String> completed = new HashSet<>();

    private ImageView cover;
    private TextView titleView;
    private TextView metaView;
    private TextView descView;
    private TextView genresView;
    private TextView favButton;
    private TextView readButton;
    private TextView chapterHeader;
    private TextView progressView;
    private LinearLayout chapterStatus;
    private TextView detailsNote;
    private BaseAdapter adapter;

    public DetailsScreen(MainActivity activity, MangaEntry entry) {
        super(activity);
        this.entry = entry;
    }

    @Override
    protected View build() {
        source = KageApp.get().registry().getConnector(entry.sourceId);

        LinearLayout page = Ui.vertical(activity);
        page.addView(Ui.topBar(activity, "Details", new Runnable() {
            @Override
            public void run() {
                activity.pop();
            }
        }));

        ListView list = new ListView(activity);
        list.setDivider(null);
        list.addHeaderView(buildHeader(), null, false);
        adapter = new ChapterAdapter();
        list.setAdapter(adapter);
        list.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> p, View v, int position, long id) {
                int index = position - ((ListView) p).getHeaderViewsCount();
                if (index >= 0 && index < chapters.size()) openChapter(chapters.get(index).id, -1);
            }
        });
        page.addView(list, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        page.addView(buildActions());
        updateHeader();
        loadLocalState();
        loadRemote();
        return page;
    }

    @Override
    public void onDestroy() {
        token.cancel();
        super.onDestroy();
    }

    @Override
    public void onResume() {
        if (titleView != null) loadLocalState();
    }

    // --------------------------------------------------------------- header

    private View buildHeader() {
        int pad = Ui.dp(activity, 16);
        LinearLayout box = Ui.vertical(activity);
        box.setPadding(pad, Ui.dp(activity, 4), pad, 0);

        LinearLayout top = Ui.horizontal(activity);
        cover = new ImageView(activity);
        cover.setScaleType(ImageView.ScaleType.CENTER_CROP);
        cover.setBackground(Ui.round(activity, Ui.PANEL, 12));
        cover.setClipToOutline(true);
        top.addView(cover, new LinearLayout.LayoutParams(Ui.dp(activity, 110), Ui.dp(activity, 165)));
        LinearLayout info = Ui.vertical(activity);
        info.setPadding(Ui.dp(activity, 16), 0, 0, 0);
        titleView = Ui.text(activity, entry.title, 20, Ui.TEXT, true);
        info.addView(titleView);
        String sourceName = source != null ? source.getInfo().name
                : (KageApp.get().registry().getInfo(entry.sourceId) != null
                ? KageApp.get().registry().getInfo(entry.sourceId).name : entry.sourceId);
        TextView src = Ui.text(activity, sourceName, 13, Ui.ACCENT, true);
        src.setPadding(0, Ui.dp(activity, 6), 0, Ui.dp(activity, 6));
        info.addView(src);
        metaView = Ui.text(activity, "", 13, Ui.TEXT2, false);
        info.addView(metaView);
        top.addView(info, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        box.addView(top);
        cover.setContentDescription("Cover: " + entry.title);
        progressView = Ui.text(activity, "", 13, Ui.ACCENT, true);
        progressView.setPadding(0, Ui.dp(activity, 12), 0, 0);
        progressView.setVisibility(View.GONE);
        box.addView(progressView);

        detailsNote = Ui.text(activity, "", 13, Ui.ERROR, false);
        detailsNote.setPadding(0, Ui.dp(activity, 12), 0, 0);
        detailsNote.setVisibility(View.GONE);
        box.addView(detailsNote);

        descView = Ui.text(activity, "", 14, Ui.TEXT, false);
        descView.setMaxLines(KageApp.get().prefs().collapseDescription() ? 4 : 1000);
        descView.setEllipsize(TextUtils.TruncateAt.END);
        descView.setPadding(0, Ui.dp(activity, 14), 0, 0);
        descView.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                boolean collapsed = descView.getMaxLines() == 4;
                descView.setMaxLines(collapsed ? 1000 : 4);
            }
        });
        box.addView(descView);
        genresView = Ui.text(activity, "", 13, Ui.TEXT2, false);
        genresView.setPadding(Ui.dp(activity, 12), Ui.dp(activity, 8), Ui.dp(activity, 12), Ui.dp(activity, 8));
        genresView.setTextColor(Ui.PILL_TEXT);
        genresView.setBackground(Ui.round(activity, Ui.PILL, 10));
        LinearLayout.LayoutParams genresLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        genresLp.topMargin = Ui.dp(activity, 12);
        box.addView(genresView, genresLp);

        chapterHeader = Ui.text(activity, "Chapters", 16, Ui.TEXT, true);
        chapterHeader.setPadding(0, Ui.dp(activity, 20), 0, Ui.dp(activity, 8));
        box.addView(chapterHeader);
        chapterStatus = Ui.vertical(activity);
        box.addView(chapterStatus);
        return box;
    }

    private View buildActions() {
        LinearLayout buttons = Ui.horizontal(activity);
        buttons.setGravity(Gravity.CENTER_VERTICAL);
        buttons.setPadding(Ui.dp(activity, 16), Ui.dp(activity, 10), Ui.dp(activity, 16), Ui.dp(activity, 10));
        buttons.setBackgroundColor(Ui.NAV);
        buttons.setTag("details-actions");
        favButton = Ui.button(activity, "Add to Favourites", false, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                toggleFavourite();
            }
        });
        readButton = Ui.button(activity, "Read", true, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                readOrContinue();
            }
        });
        favButton.setMinHeight(Ui.dp(activity, 56));
        favButton.setMaxLines(2);
        favButton.setPadding(Ui.dp(activity, 8), Ui.dp(activity, 8), Ui.dp(activity, 8), Ui.dp(activity, 8));
        favButton.setContentDescription("Toggle manga in favourites");
        readButton.setMinHeight(Ui.dp(activity, 56));
        readButton.setTag("details-read");
        LinearLayout.LayoutParams l1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        l1.rightMargin = Ui.dp(activity, 6);
        LinearLayout.LayoutParams l2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        l2.leftMargin = Ui.dp(activity, 6);
        buttons.addView(favButton, l1);
        buttons.addView(readButton, l2);
        return buttons;
    }

    private void updateHeader() {
        String title = entry.title;
        String coverUrl = entry.coverUrl;
        if (details != null) {
            if (details.title != null && !details.title.isEmpty()) title = details.title;
            if (details.coverUrl != null) coverUrl = details.coverUrl;
        }
        titleView.setText(title);
        KageApp app = KageApp.get();
        if (!(coverUrl != null && coverUrl.equals(cover.getTag()))) {
            app.images().load(cover, coverUrl, Ui.dp(activity, 110), app.imageHeaders(entry.sourceId), null, true);
        }

        StringBuilder meta = new StringBuilder();
        if (details != null) {
            if (!details.alternateTitles.isEmpty()) meta.append("Also known as: ").append(TextUtils.join(" · ", details.alternateTitles));
            if (details.releaseInformation != null && !details.releaseInformation.isEmpty()) {
                if(meta.length()>0)meta.append('\n');
                meta.append("Release: ").append(details.releaseInformation);
            }
            if (details.author != null && !details.author.isEmpty()) { if(meta.length()>0)meta.append('\n');meta.append("Author: ").append(details.author); }
            if (details.artist != null && !details.artist.isEmpty()
                    && !details.artist.equals(details.author)) {
                if (meta.length() > 0) meta.append('\n');
                meta.append("Artist: ").append(details.artist);
            }
            if (details.status != null && details.status != com.kage.reader.sources.MangaStatus.UNKNOWN) {
                if (meta.length() > 0) meta.append('\n');
                meta.append("Status: ").append(details.status.label());
            }
        }
        metaView.setText(meta.toString());
        metaView.setVisibility(meta.length() == 0 ? View.GONE : View.VISIBLE);

        String desc = details != null ? details.description : null;
        if (desc == null || desc.isEmpty()) descView.setText("");
        else if (android.os.Build.VERSION.SDK_INT >= 24) descView.setText(Html.fromHtml(desc, Html.FROM_HTML_MODE_COMPACT));
        else descView.setText(Html.fromHtml(desc));
        descView.setVisibility(desc == null || desc.isEmpty() ? View.GONE : View.VISIBLE);
        String genres = details == null ? "" : TextUtils.join(" · ", details.genres);
        genresView.setText(genres);
        genresView.setVisibility(genres.isEmpty() ? View.GONE : View.VISIBLE);

        if (favourite) {
            favButton.setText("In Favourites");
            favButton.setTextColor(Ui.ACCENT);
            favButton.setBackground(Ui.interactive(activity, Ui.PILL, 24));
            favButton.setTextColor(Ui.PILL_TEXT);
        } else {
            favButton.setText("Add to Favourites");
            favButton.setTextColor(Ui.ACCENT);
            favButton.setBackground(Ui.interactive(activity, Ui.PANEL_HI, 24));
        }
        boolean canRead = !chapters.isEmpty();
        readButton.setText(lastRead != null && canRead ? "Continue" : "Read");
        readButton.setAlpha(canRead ? 1f : 0.45f);
        readButton.setEnabled(canRead);
        readButton.setContentDescription(lastRead != null && canRead ? "Continue reading " + title : "Read " + title);
        favButton.setSelected(favourite);
        int readCount = 0;
        for (ChapterEntry chapter : chapters) if (completed.contains(chapter.id)) readCount++;
        String progress = chaptersLoaded ? "Read " + readCount + " of " + chapters.size() + " chapters" : "";
        if (lastRead != null) {
            progress += (progress.isEmpty() ? "" : "\n") + "Last read: " + lastRead.chapterName + " · Page " + (lastRead.pageIndex + 1);
        }
        progressView.setText(progress);
        progressView.setVisibility(progress.isEmpty() ? View.GONE : View.VISIBLE);
        chapterHeader.setText(chaptersLoaded ? "Chapters (" + chapters.size() + ")" : "Chapters");
    }

    // ----------------------------------------------------------------- data

    private void loadLocalState() {
        Async.run(new Async.Work<Object[]>() {
            @Override
            public Object[] run() {
                KageDatabase db = KageApp.get().db();
                long id = db.findMangaId(entry.sourceId, entry.id);
                if (id < 0) return new Object[]{-1L, false, null, new HashSet<String>()};
                return new Object[]{id, db.isFavourite(id), db.getHistory(id), db.completedChapters(id)};
            }
        }, new Async.Done<Object[]>() {
            @Override
            @SuppressWarnings("unchecked")
            public void done(Object[] r, Exception error) {
                if (!usable() || r == null) return;
                localId = (Long) r[0];
                favourite = (Boolean) r[1];
                lastRead = (HistoryRecord) r[2];
                completed = (Set<String>) r[3];
                updateHeader();
                adapter.notifyDataSetChanged();
            }
        });
    }

    private void loadRemote() {
        if (source == null) {
            showChapterMessage("This source has no connector in this version of Yomi, so chapters cannot be loaded.",
                    false);
            return;
        }
        if (source.getInfo().supports(Capability.DETAILS)) loadDetails();
        loadChapters();
    }

    private void loadDetails() {
        final MangaSource src = source;
        Async.run(new Async.Work<MangaDetails>() {
            @Override
            public MangaDetails run() throws Exception {
                return src.getDetails(entry.id, token);
            }
        }, new Async.Done<MangaDetails>() {
            @Override
            public void done(MangaDetails result, Exception error) {
                if (!usable()) return;
                if (error != null) {
                    SourceException se = SourceException.wrap(error);
                    if (se.kind == SourceException.Kind.CANCELLED) return;
                    detailsNote.setText("Details unavailable: " + se.userMessage());
                    detailsNote.setVisibility(View.VISIBLE);
                    return;
                }
                details = result;
                detailsNote.setVisibility(View.GONE);
                updateHeader();
            }
        });
    }

    private void loadChapters() {
        final MangaSource src = source;
        if (!src.getInfo().supports(Capability.CHAPTERS)) {
            showChapterMessage("This source does not provide a chapter list.", false);
            return;
        }
        chapterStatus.removeAllViews();
        chapterStatus.addView(Ui.spinner(activity));
        Async.run(new Async.Work<List<ChapterEntry>>() {
            @Override
            public List<ChapterEntry> run() throws Exception {
                return src.getChapters(entry.id, token);
            }
        }, new Async.Done<List<ChapterEntry>>() {
            @Override
            public void done(List<ChapterEntry> result, Exception error) {
                if (!usable()) return;
                if (error != null) {
                    SourceException se = SourceException.wrap(error);
                    if (se.kind == SourceException.Kind.CANCELLED) return;
                    showChapterMessage(se.userMessage(), true);
                    return;
                }
                chapters.clear();
                chapters.addAll(result);
                chaptersLoaded = true;
                chapterStatus.removeAllViews();
                if (chapters.isEmpty()) showChapterMessage("The source returned no chapters.", false);
                updateHeader();
                adapter.notifyDataSetChanged();
            }
        });
    }

    private void showChapterMessage(String message, boolean retry) {
        chapterStatus.removeAllViews();
        chapterStatus.addView(Ui.errorState(activity, message, retry ? new Runnable() {
            @Override
            public void run() {
                loadChapters();
            }
        } : null));
    }

    // -------------------------------------------------------------- actions

    private void toggleFavourite() {
        final long[] idHolder = new long[1];
        Async.run(new Async.Work<Boolean>() {
            @Override
            public Boolean run() {
                KageDatabase db = KageApp.get().db();
                long id = db.upsertManga(Records.recordOf(entry, details));
                boolean now = !db.isFavourite(id);
                db.setFavourite(id, now);
                idHolder[0] = id;
                return now;
            }
        }, new Async.Done<Boolean>() {
            @Override
            public void done(Boolean now, Exception error) {
                if (!usable() || now == null) return;
                localId = idHolder[0];
                favourite = now;
                updateHeader();
            }
        });
    }

    private int startIndex() {
        boolean newestFirst = source == null || source.getInfo().chapterOrder == ChapterOrder.NEWEST_FIRST;
        int first = newestFirst ? chapters.size() - 1 : 0;
        if (lastRead == null) return first;
        for (int i = 0; i < chapters.size(); i++) {
            if (chapters.get(i).id.equals(lastRead.chapterId)) {
                if (!lastRead.completed) return i;
                int next = newestFirst ? i - 1 : i + 1;
                return next >= 0 && next < chapters.size() ? next : i;
            }
        }
        return first;
    }

    private void readOrContinue() {
        if (chapters.isEmpty()) return;
        openChapter(chapters.get(startIndex()).id, -1);
    }

    private void openChapter(String chapterId, int startPage) {
        ReaderSession.set(entry.sourceId, entry.id, new ArrayList<>(chapters));
        activity.openReader(entry, chapterId, startPage);
    }

    // -------------------------------------------------------------- adapter

    private final class ChapterAdapter extends BaseAdapter {
        @Override public int getCount() { return chapters.size(); }
        @Override public Object getItem(int i) { return chapters.get(i); }
        @Override public long getItemId(int i) { return i; }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            ChapterEntry c = chapters.get(position);
            LinearLayout row = Ui.horizontal(activity);
            row.setPadding(Ui.dp(activity, 16), Ui.dp(activity, 12), Ui.dp(activity, 16), Ui.dp(activity, 12));
            boolean done = completed.contains(c.id);
            boolean current = lastRead != null && c.id.equals(lastRead.chapterId);
            row.setMinimumHeight(Ui.dp(activity, 64));
            row.setBackground(Ui.interactive(activity, current ? Ui.PANEL : 0x00000000, 0));
            IconView marker = new IconView(activity, done ? IconView.Kind.CHECK : IconView.Kind.NEXT,
                    current ? Ui.ACCENT : Ui.TEXT2);
            marker.setPadding(Ui.dp(activity, 10), Ui.dp(activity, 10), Ui.dp(activity, 10), Ui.dp(activity, 10));
            marker.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            LinearLayout.LayoutParams markerLp = new LinearLayout.LayoutParams(Ui.dp(activity, 40), Ui.dp(activity, 40));
            markerLp.rightMargin = Ui.dp(activity, 8);
            row.addView(marker, markerLp);
            LinearLayout labels = Ui.vertical(activity);
            TextView name = Ui.text(activity, c.name.isEmpty() ? "Chapter" : c.name, 15,
                    done ? Ui.TEXT2 : Ui.TEXT, current);
            name.setMaxLines(2);
            name.setEllipsize(TextUtils.TruncateAt.END);
            labels.addView(name);
            StringBuilder sub = new StringBuilder();
            String date = Format.date(c.uploadedAt);
            if (!date.isEmpty()) sub.append(date);
            if (current) sub.append(sub.length() > 0 ? " · " : "").append("Last read");
            else if (done) sub.append(sub.length() > 0 ? " · " : "").append("Read");
            if (sub.length() > 0) {
                labels.addView(Ui.text(activity, sub.toString(), 12, current ? Ui.ACCENT : Ui.TEXT2, false));
            }
            row.addView(labels, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            row.setContentDescription((c.name.isEmpty() ? "Chapter" : c.name) + ", " + sub);
            row.setGravity(Gravity.CENTER_VERTICAL);
            return row;
        }
    }
}
