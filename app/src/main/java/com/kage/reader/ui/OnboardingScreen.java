package com.kage.reader.ui;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.kage.reader.MainActivity;

/**
 * First-run setup in three pages that share one heading, like the reference app:
 * 1. look (System / Light / Dark and a colour scheme),
 * 2. storage folder (shown but not wired yet, because downloads are not implemented),
 * 3. permissions (shown but not wired yet, because notifications and background updates do not exist yet).
 * No logo or icon is drawn; the heading starts where the reference's heading starts.
 */
public final class OnboardingScreen extends Screen {
    private static final int PAGES = 3;
    /** Kept across the activity restart that a theme change causes. */
    private static int step = 0;

    public OnboardingScreen(MainActivity activity) {
        super(activity);
    }

    @Override
    protected View build() {
        LinearLayout page = Ui.vertical(activity);
        page.setBackgroundColor(Ui.BG);

        ScrollView scroll = new ScrollView(activity);
        scroll.setFillViewport(true);
        LinearLayout col = Ui.vertical(activity);
        col.setPadding(Ui.dp(activity, 16), Ui.dp(activity, 100), Ui.dp(activity, 16), Ui.dp(activity, 24));
        scroll.addView(col, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        page.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        col.addView(Ui.text(activity, "Welcome!", 30, Ui.TEXT, false));
        TextView sub = Ui.text(activity,
                "Let's set some things up first. You can always change these in the settings later too.",
                14.5f, Ui.TEXT2, false);
        sub.setLineSpacing(Ui.dp(activity, 2.5f), 1f);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sp.topMargin = Ui.dp(activity, 10);
        col.addView(sub, sp);

        LinearLayout card = Ui.vertical(activity);
        card.setBackground(Ui.round(activity, Ui.PANEL, 12));
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cp.topMargin = Ui.dp(activity, 22);
        col.addView(card, cp);
        if (step == 0) lookPage(card);
        else if (step == 1) storagePage(card);
        else permissionsPage(card);

        View line = new View(activity);
        line.setBackgroundColor(Ui.DIVIDER);
        page.addView(line, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(activity, 1)));

        FrameLayout foot = new FrameLayout(activity);
        foot.setPadding(Ui.dp(activity, 16), Ui.dp(activity, 12), Ui.dp(activity, 16), Ui.dp(activity, 12));
        TextView next = filled(step == PAGES - 1 ? "Get started" : "Next", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (step < PAGES - 1) {
                    step++;
                    activity.replaceOnboardingView();
                } else {
                    step = 0;
                    activity.finishOnboarding();
                }
            }
        });
        foot.addView(next, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        page.addView(foot);
        return page;
    }

    // ------------------------------------------------------------------ pages

    private void lookPage(LinearLayout card) {
        LinearLayout.LayoutParams seg = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        seg.setMargins(Ui.dp(activity, 16), Ui.dp(activity, 20), Ui.dp(activity, 16), 0);
        card.addView(Appearance.modeSelector(activity), seg);

        View picker = Appearance.accentPicker(activity);
        picker.setPadding(Ui.dp(activity, 16), 0, Ui.dp(activity, 16), 0);
        LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pp.setMargins(0, Ui.dp(activity, 24), 0, Ui.dp(activity, 20));
        card.addView(picker, pp);
    }

    private void storagePage(LinearLayout card) {
        card.setPadding(Ui.dp(activity, 16), Ui.dp(activity, 16), Ui.dp(activity, 16), Ui.dp(activity, 16));
        card.addView(body("Select a folder where Yomi will store chapter downloads, backups, and more.", 0));
        card.addView(body("A dedicated folder is recommended.", 14));
        card.addView(body("Selected folder: No storage location set", 14));

        // Not wired yet: downloads do not exist, so these buttons do nothing for now.
        card.addView(filled("Select a folder", null), fullWidth(12));

        View rule = new View(activity);
        rule.setBackgroundColor(Ui.ACCENT);
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(activity, 1));
        rp.topMargin = Ui.dp(activity, 20);
        card.addView(rule, rp);

        card.addView(body("Updating from an older version and not sure what to select? "
                + "Refer to the storage guide for more information.", 16));
        card.addView(filled("Storage guide", null), fullWidth(14));
    }

    private void permissionsPage(LinearLayout card) {
        card.setPadding(Ui.dp(activity, 16), Ui.dp(activity, 16), Ui.dp(activity, 16), Ui.dp(activity, 16));
        card.addView(permissionRow("Notification permission",
                "Get notified for library updates and more.", 0));
        card.addView(permissionRow("Background battery usage",
                "Avoid interruptions to long-running library updates, downloads, and backup restores.", 22));
    }

    // ------------------------------------------------------------------ pieces

    private TextView body(String text, int topMarginDp) {
        TextView t = Ui.text(activity, text, 14, Ui.TEXT, false);
        t.setLineSpacing(Ui.dp(activity, 2.5f), 1f);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(activity, topMarginDp);
        t.setLayoutParams(lp);
        return t;
    }

    private LinearLayout.LayoutParams fullWidth(int topMarginDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(activity, topMarginDp);
        return lp;
    }

    /** Filled accent pill, 40dp tall. A null listener makes it a plain, non-interactive button. */
    private TextView filled(String label, View.OnClickListener l) {
        TextView b = Ui.button(activity, label, true, l);
        b.setMinHeight(Ui.dp(activity, 40));
        b.setBackground(l == null ? Ui.round(activity, Ui.ACCENT, 20) : Ui.interactive(activity, Ui.ACCENT, 20));
        return b;
    }

    private View permissionRow(String title, String detail, int topMarginDp) {
        LinearLayout row = Ui.horizontal(activity);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.topMargin = Ui.dp(activity, topMarginDp);
        row.setLayoutParams(rlp);

        LinearLayout text = Ui.vertical(activity);
        text.addView(Ui.text(activity, title, 16, Ui.TEXT, false));
        TextView d = Ui.text(activity, detail, 14, Ui.TEXT2, false);
        d.setPadding(0, Ui.dp(activity, 2), 0, 0);
        text.addView(d);
        row.addView(text, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));

        // Not wired yet: the features these permissions are for do not exist, so Grant does nothing for now.
        TextView grant = Ui.text(activity, "Grant", 14, Ui.TEXT, true);
        grant.setGravity(Gravity.CENTER);
        grant.setMinHeight(Ui.dp(activity, 40));
        grant.setPadding(Ui.dp(activity, 24), 0, Ui.dp(activity, 24), 0);
        android.graphics.drawable.GradientDrawable outline = Ui.round(activity, 0x00000000, 20);
        outline.setStroke(Ui.dp(activity, 1), Ui.TEXT2);
        grant.setBackground(outline);
        LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        glp.leftMargin = Ui.dp(activity, 16);
        row.addView(grant, glp);
        return row;
    }
}
