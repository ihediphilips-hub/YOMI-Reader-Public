package com.kage.reader.ui;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.FrameLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.kage.reader.KageApp;
import com.kage.reader.MainActivity;
import com.kage.reader.core.Async;
import com.kage.reader.database.MangaRecord;
import com.kage.reader.sources.SourceInfo;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Migrate: pick a source that has titles in your Library, pick a title, then find it in another
 * source. Migration only ever adds the new copy to the Library; the original and everything that
 * belongs to it (history, bookmarks, downloads, progress) is left exactly as it was.
 */
public final class MigrateScreen extends Screen {
    private LinearLayout body;
    private FrameLayout stateHolder;
    private ScrollView scroll;
    private TextView title;
    private final Map<String, List<MangaRecord>> bySource = new LinkedHashMap<>();
    private String selected;

    public MigrateScreen(MainActivity activity) {
        super(activity);
    }

    @Override
    protected View build() {
        LinearLayout page = Ui.vertical(activity);
        page.setBackgroundColor(Ui.BG);
        LinearLayout bar = Ui.topBar(activity, "Select Source", new Runnable() {
            @Override public void run() {
                if (selected != null) { selected = null; render(); } else activity.pop();
            }
        });
        title = (TextView) bar.findViewWithTag("title");
        page.addView(bar);
        body = Ui.vertical(activity);
        FrameLayout content = new FrameLayout(activity);
        scroll = new ScrollView(activity);
        scroll.addView(body);
        content.addView(scroll, new FrameLayout.LayoutParams(-1, -1));
        stateHolder = new FrameLayout(activity);
        stateHolder.setVisibility(View.GONE);
        content.addView(stateHolder, new FrameLayout.LayoutParams(-1, -1));
        page.addView(content, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        body.addView(BrowseUi.message(activity, "Loading your Library..."));
        Async.run(new Async.Work<List<MangaRecord>>() {
            @Override public List<MangaRecord> run() { return KageApp.get().db().listFavourites(); }
        }, new Async.Done<List<MangaRecord>>() {
            @Override public void done(List<MangaRecord> list, Exception error) {
                if (!usable()) return;
                bySource.clear();
                if (list != null) {
                    for (MangaRecord m : list) {
                        List<MangaRecord> g = bySource.get(m.sourceId);
                        if (g == null) { g = new ArrayList<>(); bySource.put(m.sourceId, g); }
                        g.add(m);
                    }
                }
                render();
            }
        });
        return page;
    }

    private void render() {
        body.removeAllViews();
        stateHolder.removeAllViews();
        stateHolder.setVisibility(View.GONE);
        scroll.setVisibility(View.VISIBLE);
        if (selected == null) {
            title.setText("Select Source");
            if (bySource.isEmpty()) {
                stateHolder.addView(Ui.emptyChibi(activity, "Nothing to migrate yet."), Ui.center());
                stateHolder.setVisibility(View.VISIBLE);
                scroll.setVisibility(View.GONE);
                return;
            }
            TextView h = Ui.text(activity, "SELECT A SOURCE TO MIGRATE FROM", 12, Ui.TEXT2, false);
            h.setPadding(Ui.dp(activity, 20), Ui.dp(activity, 16), Ui.dp(activity, 20), Ui.dp(activity, 8));
            body.addView(h);
            for (final Map.Entry<String, List<MangaRecord>> g : bySource.entrySet()) {
                SourceInfo info = KageApp.get().registry().getInfo(g.getKey());
                String name = info != null ? info.name : g.getKey();
                String lang = info != null && info.language != null ? BrowseUi.languageName(info.language.toLowerCase()) : "";
                TextView langView = Ui.text(activity, lang, 12, Ui.TEXT2, false);
                langView.setPadding(Ui.dp(activity, 8), 0, Ui.dp(activity, 12), 0);
                LinearLayout row = BrowseUi.row(activity,
                        BrowseUi.logo(activity, g.getKey(), name, info != null ? info.logoAsset : null,
                                info != null ? info.baseUrl : "", 40),
                        name + "  (" + g.getValue().size() + ")", null, langView);
                row.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) { selected = g.getKey(); render(); }
                });
                body.addView(row);
            }
        } else {
            SourceInfo info = KageApp.get().registry().getInfo(selected);
            title.setText(info != null ? info.name : selected);
            TextView h = Ui.text(activity, "CHOOSE A TITLE TO FIND IN ANOTHER SOURCE", 12, Ui.TEXT2, false);
            h.setPadding(Ui.dp(activity, 20), Ui.dp(activity, 16), Ui.dp(activity, 20), Ui.dp(activity, 8));
            body.addView(h);
            for (final MangaRecord m : bySource.get(selected)) {
                LinearLayout row = BrowseUi.row(activity, null, m.title == null || m.title.isEmpty() ? "(untitled)" : m.title,
                        "Keeps the original in your Library");
                row.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) { activity.push(new BrowseSearchScreen(activity, m)); }
                });
                body.addView(row);
            }
        }
    }
}
