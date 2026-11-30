package com.kage.reader.ui;

import android.content.Context;
import android.text.TextUtils;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.kage.reader.KageApp;
import com.kage.reader.sources.MangaEntry;

import java.util.ArrayList;
import java.util.List;

/** Cover grid cell adapter shared by catalogues and favourites. */
public final class MangaGridAdapter extends BaseAdapter {
    /** Legacy preferred count; actual grids use LayoutMetrics and their measured width. */
    public static final int COLUMNS = 3;

    private final Context context;
    private final List<MangaEntry> items = new ArrayList<>();
    private int cellWidth;
    private boolean allowInteractiveVerification;

    public void setAllowInteractiveVerification(boolean allowed) { allowInteractiveVerification = allowed; }

    private static final class Holder {
        ImageView cover;
        TextView title;
    }

    public MangaGridAdapter(Context context) {
        this.context = context;
        int columns = LayoutMetrics.mangaColumns(Math.round(Ui.screenWidth(context) / context.getResources().getDisplayMetrics().density));
        this.cellWidth = LayoutMetrics.cellWidth(Ui.screenWidth(context), Ui.dp(context, 32), Ui.dp(context, 10), columns);
    }

    public List<MangaEntry> items() {
        return items;
    }

    @Override public int getCount() { return items.size(); }
    @Override public Object getItem(int position) { return items.get(position); }
    @Override public long getItemId(int position) { return position; }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        android.widget.GridView grid = (android.widget.GridView) parent;
        int available = grid.getWidth() > 0 ? grid.getWidth() : Ui.screenWidth(context);
        int columns = Math.max(2, grid.getNumColumns());
        cellWidth = LayoutMetrics.cellWidth(available, grid.getPaddingLeft() + grid.getPaddingRight(),
                grid.getHorizontalSpacing(), columns);
        Holder h;
        View row = convertView;
        if (row == null) {
            LinearLayout cell = Ui.vertical(context);
            h = new Holder();
            h.cover = new ImageView(context);
            h.cover.setScaleType(ImageView.ScaleType.CENTER_CROP);
            h.cover.setBackground(Ui.round(context, Ui.PANEL, Ui.COVER_RADIUS_DP));
            h.cover.setClipToOutline(true);
            cell.addView(h.cover, new LinearLayout.LayoutParams(cellWidth, cellWidth * 3 / 2));
            h.title = Ui.text(context, "", 13, Ui.TEXT, false);
            h.title.setLines(2);
            h.title.setEllipsize(TextUtils.TruncateAt.END);
            h.title.setPadding(Ui.dp(context, 2), Ui.dp(context, 6), Ui.dp(context, 2), Ui.dp(context, 4));
            cell.addView(h.title, new LinearLayout.LayoutParams(
                    cellWidth, ViewGroup.LayoutParams.WRAP_CONTENT));
            cell.setTag(h);
            row = cell;
        } else {
            h = (Holder) row.getTag();
        }
        MangaEntry e = items.get(position);
        h.cover.setLayoutParams(new LinearLayout.LayoutParams(cellWidth, cellWidth * 3 / 2));
        h.title.setLayoutParams(new LinearLayout.LayoutParams(cellWidth, ViewGroup.LayoutParams.WRAP_CONTENT));
        h.cover.setContentDescription("Cover: " + e.title);
        row.setContentDescription(e.title);
        h.title.setText(e.title);
        KageApp app = KageApp.get();
        app.images().load(h.cover, e.coverUrl, cellWidth, app.imageHeaders(e.sourceId), null, allowInteractiveVerification);
        return row;
    }
}
