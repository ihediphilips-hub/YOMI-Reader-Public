package com.kage.reader.ui;

import android.content.Context;
import android.text.TextUtils;
import android.view.View;
import android.view.ViewGroup;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.kage.reader.KageApp;
import com.kage.reader.sources.MangaEntry;

import java.util.List;

/** Horizontal strip of cover cards used by global search and the feed. */
public final class Strips {
    private Strips() {}

    public static View build(Context c, List<MangaEntry> entries, final MangaClick onClick) {
        HorizontalScrollView scroll = new HorizontalScrollView(c);
        scroll.setHorizontalScrollBarEnabled(false);
        LinearLayout row = Ui.horizontal(c);
        row.setPadding(Ui.dp(c, 16), Ui.dp(c, 4), Ui.dp(c, 8), Ui.dp(c, 12));
        int w = Ui.dp(c, 108);
        KageApp app = KageApp.get();
        for (final MangaEntry e : entries == null ? java.util.Collections.<MangaEntry>emptyList() : entries) {
            if (e == null || e.id == null || e.sourceId == null) continue;
            LinearLayout card = Ui.vertical(c);
            ImageView cover = new ImageView(c);
            cover.setScaleType(ImageView.ScaleType.CENTER_CROP);
            cover.setBackground(Ui.round(c, Ui.PANEL, 10));
            cover.setClipToOutline(true);
            card.addView(cover, new LinearLayout.LayoutParams(w, w * 3 / 2));
            TextView title = Ui.text(c, e.title, 13, Ui.TEXT, false);
            title.setLines(2);
            title.setEllipsize(TextUtils.TruncateAt.END);
            title.setPadding(Ui.dp(c, 2), Ui.dp(c, 6), Ui.dp(c, 2), 0);
            card.addView(title, new LinearLayout.LayoutParams(w, ViewGroup.LayoutParams.WRAP_CONTENT));
            app.images().load(cover, e.coverUrl, w, app.imageHeaders(e.sourceId), null);
            cover.setContentDescription("Cover: " + e.title);
            card.setContentDescription(e.title);
            card.setBackground(Ui.interactive(c, 0x00000000, 10));
            card.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    onClick.onClick(e);
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = Ui.dp(c, 10);
            row.addView(card, lp);
        }
        scroll.addView(row);
        return scroll;
    }
}
