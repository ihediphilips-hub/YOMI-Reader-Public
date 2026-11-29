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
 * First-run setup: step 1 picks the look (System / Light / Dark and an accent), step 2 explains how to
 * get started. It asks for no permissions because Yomi does not need any beyond internet access.
 */
public final class OnboardingScreen extends Screen {
    /** Kept across the activity restart that a theme change causes. */
    private static int step = 0;

    private FrameLayout stage;

    public OnboardingScreen(MainActivity activity) {
        super(activity);
    }

    @Override
    protected View build() {
        LinearLayout page = Ui.vertical(activity);
        page.setBackgroundColor(Ui.BG);

        ScrollView scroll = new ScrollView(activity);
        scroll.setFillViewport(true);
        stage = new FrameLayout(activity);
        scroll.addView(stage, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        page.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        View line = new View(activity);
        line.setBackgroundColor(Ui.DIVIDER);
        page.addView(line, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(activity, 1)));

        FrameLayout foot = new FrameLayout(activity);
        foot.setPadding(Ui.dp(activity, 16), Ui.dp(activity, 12), Ui.dp(activity, 16), Ui.dp(activity, 14));
        final TextView next = Ui.button(activity, step == 0 ? "Next" : "Get started", true,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        if (step == 0) {
                            step = 1;
                            activity.replaceOnboardingView();
                        } else {
                            step = 0;
                            activity.finishOnboarding();
                        }
                    }
                });
        next.setMinHeight(Ui.dp(activity, 56));
        next.setBackground(Ui.round(activity, Ui.ACCENT, 28));
        foot.addView(next, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        page.addView(foot);

        stage.addView(step == 0 ? themeStep() : readyStep());
        return page;
    }

    private LinearLayout intro(String title, String subtitle) {
        LinearLayout col = Ui.vertical(activity);
        col.setPadding(Ui.dp(activity, 22), Ui.dp(activity, 40), Ui.dp(activity, 22), Ui.dp(activity, 16));
        LinearLayout brand = Ui.horizontal(activity);
        brand.setGravity(Gravity.CENTER_VERTICAL);
        brand.addView(new YomiMarkView(activity),
                new LinearLayout.LayoutParams(Ui.dp(activity, 40), Ui.dp(activity, 52)));
        TextView mark = Ui.text(activity, "Yomi", 22, Ui.TEXT, true);
        mark.setLetterSpacing(0.2f);
        mark.setPadding(Ui.dp(activity, 14), 0, 0, 0);
        brand.addView(mark);
        col.addView(brand);
        TextView t = Ui.text(activity, title, 34, Ui.TEXT, false);
        t.setPadding(0, Ui.dp(activity, 12), 0, Ui.dp(activity, 8));
        col.addView(t);
        col.addView(Ui.text(activity, subtitle, 15, Ui.TEXT2, false));
        col.addView(Ui.spacer(activity, 20));
        return col;
    }

    private View themeStep() {
        LinearLayout col = intro("Welcome", "Let\u2019s set a few things up first. You can always change these in Settings later.");
        LinearLayout card = Ui.vertical(activity);
        card.setBackground(Ui.round(activity, Ui.PANEL, 20));
        card.setPadding(Ui.dp(activity, 14), Ui.dp(activity, 16), Ui.dp(activity, 6), Ui.dp(activity, 16));
        LinearLayout.LayoutParams seg = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        seg.rightMargin = Ui.dp(activity, 8);
        card.addView(Appearance.modeSelector(activity), seg);
        card.addView(Ui.spacer(activity, 16));
        card.addView(Appearance.accentPicker(activity));
        col.addView(card);
        col.addView(dots(0));
        return col;
    }

    private View readyStep() {
        LinearLayout col = intro("You\u2019re all set", "Here is how Yomi works.");
        LinearLayout card = Ui.vertical(activity);
        card.setBackground(Ui.round(activity, Ui.PANEL, 20));
        card.setPadding(Ui.dp(activity, 18), Ui.dp(activity, 18), Ui.dp(activity, 18), Ui.dp(activity, 18));
        card.addView(tip("Browse", "Open the Browse tab, pick a source and open a manga to start reading."));
        card.addView(Ui.spacer(activity, 14));
        card.addView(tip("Library", "Tap Add to Favourites on a manga to keep it in your Library."));
        card.addView(Ui.spacer(activity, 14));
        card.addView(tip("Updates", "Long-press a source in Browse to pin it, so its latest titles show up in Updates and search."));
        col.addView(card);
        col.addView(dots(1));
        return col;
    }

    private View tip(String head, String body) {
        LinearLayout l = Ui.vertical(activity);
        l.addView(Ui.text(activity, head, 15, Ui.TEXT, true));
        TextView b = Ui.text(activity, body, 14, Ui.TEXT2, false);
        b.setPadding(0, Ui.dp(activity, 2), 0, 0);
        l.addView(b);
        return l;
    }

    private View dots(int active) {
        LinearLayout row = Ui.horizontal(activity);
        row.setGravity(Gravity.CENTER);
        row.setPadding(0, Ui.dp(activity, 22), 0, 0);
        for (int i = 0; i < 2; i++) {
            View d = new View(activity);
            d.setBackground(Ui.round(activity, i == active ? Ui.ACCENT : Ui.DIVIDER, 4));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    Ui.dp(activity, i == active ? 22 : 8), Ui.dp(activity, 8));
            lp.leftMargin = Ui.dp(activity, 4);
            lp.rightMargin = Ui.dp(activity, 4);
            row.addView(d, lp);
        }
        return row;
    }
}
