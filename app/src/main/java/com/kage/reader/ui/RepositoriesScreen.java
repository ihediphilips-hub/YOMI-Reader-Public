package com.kage.reader.ui;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.kage.reader.MainActivity;
import com.kage.reader.core.Async;
import com.kage.reader.core.PluginManager;
import com.kage.reader.sources.repo.RepositoryException;
import com.kage.reader.sources.repo.RepositoryIndex;
import com.kage.reader.sources.repo.RepositoryStore;

import java.util.List;

/** Repository list: switch a repository on or off, open it, copy its address, remove it, or add one. */
public final class RepositoriesScreen extends Screen {
    private LinearLayout list;
    private FrameLayout stateHolder;
    private ScrollView scroll;

    public RepositoriesScreen(MainActivity activity) {
        super(activity);
    }

    @Override
    protected View build() {
        FrameLayout root = new FrameLayout(activity);
        root.setBackgroundColor(Ui.BG);
        LinearLayout page = Ui.vertical(activity);
        page.addView(Ui.topBar(activity, "Repositories", new Runnable() {
            @Override public void run() { activity.pop(); }
        }));
        list = Ui.vertical(activity);
        list.setPadding(Ui.dp(activity, 16), Ui.dp(activity, 8), Ui.dp(activity, 16), Ui.dp(activity, 96));
        FrameLayout content = new FrameLayout(activity);
        scroll = new ScrollView(activity);
        scroll.addView(list);
        content.addView(scroll, new FrameLayout.LayoutParams(-1, -1));
        stateHolder = new FrameLayout(activity);
        content.addView(stateHolder, new FrameLayout.LayoutParams(-1, -1));
        page.addView(content, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        root.addView(page, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        IconView add = Ui.floatingPlus(activity,"Add repository",v->showAddDialog());
        add.setContentDescription("Add repository");
        FrameLayout.LayoutParams alp = new FrameLayout.LayoutParams(Ui.dp(activity,56), Ui.dp(activity, 56),
                Gravity.BOTTOM | Gravity.END);
        alp.setMargins(0, 0, Ui.dp(activity, 20), Ui.dp(activity, 24));
        root.addView(add, alp);
        render();
        return root;
    }

    private void render() {
        list.removeAllViews();
        PluginManager pm = PluginManager.get();
        List<RepositoryStore.Repo> repos = new java.util.ArrayList<>(pm.repositories());
        repos.removeIf(r->PluginManager.isBundled(r.url));
        stateHolder.removeAllViews();
        stateHolder.setVisibility(repos.isEmpty() ? View.VISIBLE : View.GONE);
        scroll.setVisibility(repos.isEmpty() ? View.GONE : View.VISIBLE);
        if (repos.isEmpty()) stateHolder.addView(Ui.emptyChibi(activity, "No repositories yet. Tap + to add one."), Ui.center());
        for (RepositoryStore.Repo r : repos) list.addView(card(r));
    }

    private View card(final RepositoryStore.Repo r) {
        PluginManager pm = PluginManager.get();
        LinearLayout card = Ui.vertical(activity);
        card.setBackground(Ui.round(activity, Ui.PANEL_HI, 16));
        card.setPadding(Ui.dp(activity, 16), Ui.dp(activity, 12), Ui.dp(activity, 12), Ui.dp(activity, 8));

        LinearLayout top = Ui.horizontal(activity);
        top.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout names = Ui.vertical(activity);
        final boolean bundled = PluginManager.isBundled(r.url);
        String title = r.name == null || r.name.isEmpty() ? display(r.url) : r.name;
        TextView t = Ui.text(activity, title, 16, Ui.TEXT, true);
        t.setSingleLine(true);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        names.addView(t);
        TextView u = Ui.text(activity, bundled ? "Built into the app" : display(r.url), 12, Ui.TEXT2, false);
        u.setSingleLine(true);
        u.setEllipsize(android.text.TextUtils.TruncateAt.END);
        names.addView(u);
        PluginManager.RepoState s = pm.state(r.url);
        String status;
        if (s != null && s.index != null) status = s.index.entries.size() + " sources" + (s.fromCache ? " (saved copy)" : "");
        else status = "Not loaded yet";
        TextView st = Ui.text(activity, status, 12, Ui.TEXT2, false);
        names.addView(st);
        top.addView(names, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        top.addView(Ui.toggle(activity, r.enabled, new android.widget.CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(android.widget.CompoundButton b, boolean on) {
                PluginManager.get().setRepositoryEnabled(r.url, on);
                r.enabled = on;
            }
        }));
        card.addView(top);

        if (bundled) {
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            blp.bottomMargin = Ui.dp(activity, 10);
            card.setLayoutParams(blp);
            return card;   // the bundled list can be switched on or off, but not opened, copied or removed
        }
        LinearLayout actions = Ui.horizontal(activity);
        actions.setGravity(Gravity.END);
        actions.addView(BrowseUi.textAction(activity, "Open", new View.OnClickListener() {
            @Override public void onClick(View v) { BrowseUi.openWebsite(activity, pageUrl(r.url)); }
        }));
        actions.addView(BrowseUi.textAction(activity, "Copy", new View.OnClickListener() {
            @Override public void onClick(View v) {
                ClipboardManager cm = (ClipboardManager) activity.getSystemService(Context.CLIPBOARD_SERVICE);
                if (cm != null) {
                    cm.setPrimaryClip(ClipData.newPlainText("Yomi repository", r.url));
                    com.kage.reader.ui.Ui.notice(activity,"Repository address copied");
                }
            }
        }));
        actions.addView(BrowseUi.iconAction(activity, IconView.Kind.TRASH, "Remove repository", new View.OnClickListener() {
            @Override public void onClick(View v) {
                Ui.confirm(activity, "Remove repository", "Remove " + display(r.url) + "?\n\nPlugins you already installed from it stay installed.",
                        "Remove", new Runnable() {
                    @Override public void run() {
                        PluginManager.get().removeRepository(r.url);
                        render();
                        Ui.notice(activity,"Repository deleted");
                    }
                });
            }
        }));
        card.addView(actions);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = Ui.dp(activity, 10);
        card.setLayoutParams(lp);
        return card;
    }

    /** "owner/repo" for GitHub raw links, otherwise host + path. */
    private static String display(String url) {
        String prefix = "https://raw.githubusercontent.com/";
        if (url.startsWith(prefix)) {
            String[] p = url.substring(prefix.length()).split("/");
            if (p.length >= 2) return p[0] + "/" + p[1];
        }
        return url.replaceFirst("^https://", "");
    }

    private static String pageUrl(String url) {
        String prefix = "https://raw.githubusercontent.com/";
        if (url.startsWith(prefix)) {
            String[] p = url.substring(prefix.length()).split("/");
            if (p.length >= 2) return "https://github.com/" + p[0] + "/" + p[1];
        }
        return url;
    }

    private void showAddDialog() {
        Ui.dialog(activity).setTitle("Add repository").setItems(new String[]{"Add Keiyoushi (Mihon extensions)","Enter a repository link"},(d,which)->{
            if(which==0)add("keiyoushi");else showManualDialog();
        }).show();
    }
    private void showManualDialog() {
        final EditText input = new EditText(activity);
        input.setHint("Keiyoushi, owner/repo, or a JSON/PB index link");
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        input.setTextColor(Ui.TEXT);
        input.setHintTextColor(Ui.TEXT2);
        FrameLayout wrap = new FrameLayout(activity);
        wrap.setPadding(Ui.dp(activity, 20), Ui.dp(activity, 8), Ui.dp(activity, 20), 0);
        wrap.addView(input);
        Ui.dialog(activity).setTitle("Add repository").setView(wrap)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Add", new android.content.DialogInterface.OnClickListener() {
                    @Override public void onClick(android.content.DialogInterface d, int w) {
                        add(input.getText().toString());
                    }
                }).show();
    }

    private android.app.Dialog checking;
    @Override public void onDestroy(){Ui.close(checking);checking=null;super.onDestroy();}
    private void add(final String text) {
        if(checking!=null && checking.isShowing())return;
        final android.app.Dialog[] progress = new android.app.Dialog[1];
        try {
            checking=progress[0] = Ui.progress(activity, "Checking repository…");
        } catch (RuntimeException ignored) { }
        Async.run(new Async.Work<RepositoryIndex>() {
            @Override public RepositoryIndex run() throws Exception {
                return PluginManager.get().addRepository(text);
            }
        }, new Async.Done<RepositoryIndex>() {
            @Override public void done(RepositoryIndex idx, Exception error) {
                Ui.close(progress[0]);checking=null;
                if (!usable()) return;
                if (error != null) {
                    Ui.message(activity, "Could not add repository", error.getMessage());
                    return;
                }
                render();
                Ui.notice(activity,"Repository added");
                String msg = idx.name + " added with " + idx.entries.size() + " source" + (idx.entries.size() == 1 ? "" : "s") + ".";
                if (!idx.warnings.isEmpty()) {
                    StringBuilder sb = new StringBuilder(msg).append("\n\n").append(idx.warnings.size())
                            .append(" entr").append(idx.warnings.size() == 1 ? "y was" : "ies were").append(" skipped:");
                    for (int i = 0; i < Math.min(5, idx.warnings.size()); i++) sb.append("\n• ").append(idx.warnings.get(i));
                    msg = sb.toString();
                }
                Ui.message(activity, "Repository added", msg + "\n\nOpen Browse > Plugins to install them.");
            }
        });
    }
}
