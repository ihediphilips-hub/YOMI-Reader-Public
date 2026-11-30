package com.kage.reader.ui;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.kage.reader.KageApp;
import com.kage.reader.MainActivity;
import com.kage.reader.core.Async;
import com.kage.reader.core.PluginManager;
import com.kage.reader.database.MangaRecord;
import com.kage.reader.sources.repo.PluginEntry;

import java.util.List;

/** Details of an installed plugin: name, identifier, version, language, Uninstall, Website (and Update). */
public final class PluginDetailsScreen extends Screen {
    private final String pluginId;

    public PluginDetailsScreen(MainActivity activity, String pluginId) {
        super(activity);
        this.pluginId = pluginId;
    }

    @Override
    protected View build() {
        final PluginManager pm = PluginManager.get();
        final PluginEntry e = pm.installedEntry(pluginId);
        LinearLayout page = Ui.vertical(activity);
        page.setBackgroundColor(Ui.BG);
        page.addView(Ui.topBar(activity, "Plugin details", new Runnable() {
            @Override public void run() { activity.pop(); }
        }));
        if (e == null) {
            page.addView(BrowseUi.message(activity, "This plugin is no longer installed."));
            return page;
        }

        LinearLayout body = Ui.vertical(activity);
        body.setGravity(Gravity.CENTER_HORIZONTAL);
        body.setPadding(Ui.dp(activity, 16), Ui.dp(activity, 24), Ui.dp(activity, 16), Ui.dp(activity, 24));
        body.addView(BrowseUi.logo(activity, e.id, e.name, null, e.baseUrl(), 112));
        TextView name = Ui.text(activity, e.name, 22, Ui.TEXT, true);
        name.setPadding(0, Ui.dp(activity, 16), 0, Ui.dp(activity, 2));
        body.addView(name);
        body.addView(Ui.text(activity, e.id, 14, Ui.TEXT2, false));

        LinearLayout facts = Ui.horizontal(activity);
        facts.setPadding(0, Ui.dp(activity, 28), 0, Ui.dp(activity, 28));
        facts.addView(fact(e.version, "Version"), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        facts.addView(fact(BrowseUi.languageName(e.lang), "Language"), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        body.addView(facts, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        final PluginEntry newer = pm.updateFor(e.id);
        if (newer != null) {
            LinearLayout.LayoutParams ulp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(activity, 52));
            ulp.bottomMargin = Ui.dp(activity, 12);
            body.addView(Ui.button(activity, "Update to " + newer.version, true, new View.OnClickListener() {
                @Override public void onClick(View v) { update(newer); }
            }), ulp);
        }
        LinearLayout buttons = Ui.horizontal(activity);
        LinearLayout.LayoutParams a = new LinearLayout.LayoutParams(0, Ui.dp(activity, 52), 1);
        a.rightMargin = Ui.dp(activity, 8);
        buttons.addView(Ui.button(activity, "Uninstall", false, new View.OnClickListener() {
            @Override public void onClick(View v) { confirmUninstall(e); }
        }), a);
        buttons.addView(Ui.button(activity, "Website", true, new View.OnClickListener() {
            @Override public void onClick(View v) { BrowseUi.openWebsite(activity, e.site); }
        }), new LinearLayout.LayoutParams(0, Ui.dp(activity, 52), 1));
        body.addView(buttons, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView from = Ui.text(activity, "Installed from " + (e.repoUrl.isEmpty() ? "a repository" : e.repoUrl), 12, Ui.TEXT2, false);
        from.setGravity(Gravity.CENTER);
        from.setPadding(0, Ui.dp(activity, 24), 0, 0);
        body.addView(from);

        ScrollView scroll = new ScrollView(activity);
        scroll.addView(body);
        page.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        return page;
    }

    private View fact(String value, String label) {
        LinearLayout l = Ui.vertical(activity);
        l.setGravity(Gravity.CENTER);
        l.addView(Ui.text(activity, value, 16, Ui.TEXT, false));
        l.addView(Ui.text(activity, label, 13, Ui.TEXT2, false));
        return l;
    }

    private void update(final PluginEntry newer) {
        Async.run(new Async.Work<Boolean>() {
            @Override public Boolean run() throws Exception {
                PluginManager.get().install(newer);
                return true;
            }
        }, new Async.Done<Boolean>() {
            @Override public void done(Boolean ok, Exception error) {
                if (error != null) {
                    Toast.makeText(activity, "Update failed: " + error.getMessage(), Toast.LENGTH_LONG).show();
                    return;
                }
                Toast.makeText(activity, newer.name + " updated to " + newer.version, Toast.LENGTH_SHORT).show();
                if (usable()) {
                    activity.pop();
                    activity.push(new PluginDetailsScreen(activity, pluginId));
                }
            }
        });
    }

    private void confirmUninstall(final PluginEntry e) {
        // Library entries of this source are kept; tell the user how many are affected.
        Async.run(new Async.Work<Integer>() {
            @Override public Integer run() {
                int n = 0;
                List<MangaRecord> favourites = KageApp.get().db().listFavourites();
                for (MangaRecord m : favourites) if (e.id.equals(m.sourceId)) n++;
                return n;
            }
        }, new Async.Done<Integer>() {
            @Override public void done(Integer count, Exception error) {
                if (!usable()) return;
                int n = count == null ? 0 : count;
                String msg = "Remove " + e.name + " from Yomi?";
                if (n > 0) {
                    msg += "\n\n" + n + " title" + (n == 1 ? "" : "s") + " from this source stay in your Library with their history "
                            + "and progress, but cannot be opened until you install " + e.name + " again.";
                }
                Ui.confirm(activity, "Uninstall " + e.name, msg, "Uninstall", new Runnable() {
                    @Override public void run() {
                        PluginManager.get().uninstall(e.id);
                        Toast.makeText(activity, e.name + " uninstalled", Toast.LENGTH_SHORT).show();
                        activity.pop();
                    }
                });
            }
        });
    }
}
