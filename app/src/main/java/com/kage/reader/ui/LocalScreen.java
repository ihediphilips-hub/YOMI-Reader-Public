package com.kage.reader.ui;

import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import com.kage.reader.KageApp;
import com.kage.reader.MainActivity;
import com.kage.reader.core.Async;
import com.kage.reader.core.Records;
import com.kage.reader.database.MangaRecord;
import com.kage.reader.sources.MangaEntry;

import java.util.ArrayList;
import java.util.List;

/** Offline collection: the same cover grid as Library, grouped by source and title. */
public final class LocalScreen extends Screen {
    /** Covers per row, read from the "Covers per row" appearance setting when the screen is built. */
    private int COLUMNS = 3;
    private int sortMode;
    private TextView sortLabel;
    private final com.kage.reader.core.DownloadManager.Listener downloadsChanged = () -> { if (usable() && this.frame != null) reload(); };
    private static final int SIDE_DP = 18;           // left/right margin and gap between covers
    private static final int ROW_GAP_DP = 16;
    private static final float COVER_RATIO = 1.38f;   // cover height / width

    private final List<MangaEntry> items = new ArrayList<>();
    private final List<MangaEntry> allItems=new ArrayList<>();
    private TextView importStatus;private boolean importing;
    private FrameLayout frame;
    private ListView list;
    private LinearLayout empty;
    private BaseAdapter adapter;

    public LocalScreen(MainActivity activity) {
        super(activity);
    }

    @Override
    public boolean isTab() {
        return false;
    }

    @Override
    protected View build() {
        COLUMNS = com.kage.reader.KageApp.get().prefs().gridColumns();
        LinearLayout page = Ui.vertical(activity);
        page.addView(searchBar());
        importStatus=Ui.text(activity,"",13,Ui.TEXT2,false);importStatus.setPadding(Ui.dp(activity,18),0,Ui.dp(activity,18),Ui.dp(activity,12));importStatus.setVisibility(View.GONE);page.addView(importStatus);
        frame = new FrameLayout(activity);
        page.addView(frame, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        list = new ListView(activity);
        list.setDivider(null);
        list.setSelector(android.R.color.transparent);
        list.setClipToPadding(false);
        list.setPadding(0, 0, 0, Ui.dp(activity, 96));

        adapter = new RowAdapter();
        list.setAdapter(adapter);
        frame.addView(list, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        empty = Ui.emptyChibi(activity, "Local storage is empty.");
        com.kage.reader.core.DownloadManager.get().addListener(downloadsChanged);
        frame.addView(empty, Ui.center());
        empty.setTag("local-empty-state");
        empty.setVisibility(View.GONE);
        IconView add=Ui.floatingPlus(activity,"Add local folder or file",v->importMenu());FrameLayout.LayoutParams fp=new FrameLayout.LayoutParams(Ui.dp(activity,56),Ui.dp(activity,56),Gravity.BOTTOM|Gravity.END);fp.setMargins(0,0,Ui.dp(activity,20),Ui.dp(activity,24));frame.addView(add,fp);
        reload();
        return page;
    }

    private View searchBar() {
        LinearLayout header = Ui.vertical(activity);
        LinearLayout bar = Ui.horizontal(activity);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.addView(Ui.barIcon(activity, IconView.Kind.BACK, v -> activity.pop()));
        bar.addView(Ui.text(activity, "Local storage", 22, Ui.TEXT, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        IconView importButton = Ui.barIcon(activity, IconView.Kind.SEARCH, v -> activity.push(new LocalSearchScreen(activity)));
        importButton.setContentDescription("Search local storage");
        bar.addView(importButton);
        header.addView(bar);
        sortLabel = Ui.text(activity, "Newest ▾", 14, Ui.TEXT2, false);
        sortLabel.setMinHeight(Ui.dp(activity, 48));
        sortLabel.setGravity(Gravity.CENTER_VERTICAL);
        sortLabel.setPadding(Ui.dp(activity, 18), 0, Ui.dp(activity, 18), 0);
        sortLabel.setOnClickListener(v -> Ui.dialog(activity).setTitle("Sort local manga")
                .setSingleChoiceItems(new String[]{"Newest", "Oldest", "Title A–Z"}, sortMode, (d, which) -> {
                    sortMode = which;
                    sortLabel.setText(new String[]{"Newest ▾", "Oldest ▾", "Title A–Z ▾"}[which]);
                    d.dismiss(); reload();
                }).show());
        header.addView(sortLabel);
        return header;
    }

    private void filter(){if(adapter==null)return;items.clear();items.addAll(allItems);adapter.notifyDataSetChanged();boolean none=items.isEmpty();empty.setVisibility(none?View.VISIBLE:View.GONE);frame.findViewWithTag("local-empty-state").setVisibility(none?View.VISIBLE:View.GONE);}
    private void importMenu(){if(importing)return;android.app.Dialog d=new android.app.Dialog(activity);LinearLayout menu=DownloadStyle.sheet(activity,"Add to Local");menu.addView(DownloadStyle.option(activity,IconView.Kind.STORAGE,"Add manga folder","Import all chapter folders and ZIP/CBZ files inside it",v->{d.dismiss();importFolder();}));menu.addView(DownloadStyle.option(activity,IconView.Kind.PLUS,"Add ZIP or CBZ","Import a single archive",v->{d.dismiss();importFile();}));DownloadStyle.show(d,menu);}
    private void busy(String text){importing=true;importStatus.setText(text);importStatus.setVisibility(View.VISIBLE);}
    private void finishImport(Exception error){importing=false;if(!usable())return;if(error!=null){importStatus.setText("Import failed");Ui.message(activity,"Import failed",error.getMessage());}else{importStatus.setText("Added to Local");reload();}}
    private void importFolder(){activity.chooseLocalFolder(uri->{if(!usable())return;busy("Importing folder and chapters…");Async.run(()->com.kage.reader.core.DownloadManager.get().importFolder(uri),(count,error)->finishImport(error));});}
    private void importFile(){activity.chooseLocalArchive(uri->{if(!usable())return;busy("Importing chapter…");Async.run(()->com.kage.reader.core.DownloadManager.get().importArchive(uri),(job,error)->finishImport(error));});}

    @Override public void onDestroy() {
        com.kage.reader.core.DownloadManager.get().removeListener(downloadsChanged);
        super.onDestroy();
    }

    @Override
    public void onResume() {
        if (frame != null) reload();
    }

    private int reloadGeneration;
    private void reload() {
        final int generation = ++reloadGeneration;
        final int mode = sortMode;
        Async.run(() -> {
            List<com.kage.reader.core.DownloadManager.Job> saved = com.kage.reader.core.DownloadManager.get().snapshot();
            saved.removeIf(job -> !com.kage.reader.core.DownloadManager.DONE.equals(job.status) || job.output == null || job.output.isEmpty());
            if (mode == 0) java.util.Collections.reverse(saved);
            java.util.LinkedHashMap<String, MangaEntry> grouped = new java.util.LinkedHashMap<>();
            for (com.kage.reader.core.DownloadManager.Job job : saved) {
                String key = job.source + "\n" + job.manga;
                if (!grouped.containsKey(key)) grouped.put(key, new MangaEntry(job.source, job.manga, job.title, job.cover));
            }
            List<MangaEntry> result = new ArrayList<>(grouped.values());
            if (mode == 2) result.sort((x, y) -> x.title.compareToIgnoreCase(y.title));
            return result;
        }, (result, error) -> {
            if (!usable() || generation != reloadGeneration || result == null) return;
            allItems.clear();allItems.addAll(result);filter();
        });
    }

    private boolean opening;
    private void openSaved(MangaEntry entry) {
        if (opening) return;
        opening = true;
        LocalReading.open(activity, entry);
        if (frame != null) frame.postDelayed(() -> opening = false, 800);
    }

    /** One list row holds three covers side by side; the list scrolls vertically. */
    private final class RowAdapter extends BaseAdapter {
        @Override public int getCount() { return (items.size() + COLUMNS - 1) / COLUMNS; }
        @Override public Object getItem(int position) { return position; }
        @Override public long getItemId(int position) { return position; }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            int side = Ui.dp(activity, SIDE_DP);
            int available = parent.getWidth() > 0 ? parent.getWidth() : Ui.screenWidth(activity);
            int cellWidth = LayoutMetrics.cellWidth(available, side * 2, side, COLUMNS);
            int coverHeight = Math.round(cellWidth * COVER_RATIO);

            LinearLayout row = (LinearLayout) convertView;
            if (row == null) {
                row = Ui.horizontal(activity);
                row.setPadding(side, 0, side, Ui.dp(activity, ROW_GAP_DP));
                for (int c = 0; c < COLUMNS; c++) {
                    LinearLayout cell = Ui.vertical(activity);
                    ImageView cover = new ImageView(activity);
                    cover.setScaleType(ImageView.ScaleType.CENTER_CROP);
                    cover.setBackground(Ui.round(activity, Ui.PANEL, Ui.COVER_RADIUS_DP));
                    cover.setClipToOutline(true);
                    cell.addView(cover, new LinearLayout.LayoutParams(cellWidth, coverHeight));
                    TextView title = Ui.text(activity, "", 14, Ui.TEXT, false);
                    title.setLines(2);
                    title.setEllipsize(TextUtils.TruncateAt.END);
                    title.setLineSpacing(Ui.dp(activity, 3.6f), 1f);
                    title.setPadding(0, Ui.dp(activity, 4), 0, 0);
                    cell.addView(title, new LinearLayout.LayoutParams(
                            cellWidth, ViewGroup.LayoutParams.WRAP_CONTENT));
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    if (c > 0) lp.leftMargin = side;
                    row.addView(cell, lp);
                }
            }
            KageApp app = KageApp.get();
            for (int c = 0; c < COLUMNS; c++) {
                LinearLayout cell = (LinearLayout) row.getChildAt(c);
                ImageView cover = (ImageView) cell.getChildAt(0);
                TextView title = (TextView) cell.getChildAt(1);
                cover.setLayoutParams(new LinearLayout.LayoutParams(cellWidth, coverHeight));
                title.setLayoutParams(new LinearLayout.LayoutParams(
                        cellWidth, ViewGroup.LayoutParams.WRAP_CONTENT));
                int index = position * COLUMNS + c;
                if (index >= items.size()) {
                    cell.setVisibility(View.INVISIBLE);
                    cell.setOnClickListener(null);
                    cell.setOnLongClickListener(null);
                    cell.setClickable(false);
                    cell.setLongClickable(false);
                    continue;
                }
                final MangaEntry e = items.get(index);
                cell.setVisibility(View.VISIBLE);
                cell.setContentDescription(e.title);
                cover.setContentDescription("Cover: " + e.title);
                title.setText(e.title);
                if (e.coverUrl != null && e.coverUrl.startsWith("content:")) {
                    // Imported cover remains in app-private storage and never needs a network source.
                    cover.setImageURI(android.net.Uri.parse(e.coverUrl));
                } else app.images().load(cover, e.coverUrl, cellWidth, app.imageHeaders(e.sourceId), null);
                cell.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        openSaved(e);
                    }
                });
                cell.setOnLongClickListener(new View.OnLongClickListener() {
                    @Override
                    public boolean onLongClick(View v) {
                        openSaved(e);
                        return true;
                    }
                });
            }
            return row;
        }
    }
}
