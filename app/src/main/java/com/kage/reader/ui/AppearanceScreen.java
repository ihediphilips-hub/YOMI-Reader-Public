package com.kage.reader.ui;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CompoundButton;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

import com.kage.reader.KageApp;
import com.kage.reader.MainActivity;
import com.kage.reader.core.Prefs;

/** Appearance page: live preview, colour, text and shapes, navigation and manga details. */
public final class AppearanceScreen extends Screen {
    private static final String[] START_TABS = {"Library", "Updates", "History", "Browse"};
    private static final String[] THEMES = {"System", "Light", "Dark"};
    private static final String[] TEXT_SIZES = {"Small", "Default", "Large", "Huge"};
    private static final String[] CORNERS = {"Square", "Soft", "Round"};
    private static final String[] COLUMN_LABELS = {"2", "3", "4"};

    private FrameLayout previewHolder;

    /** A saved choice that is one of a few labelled options. */
    private interface Choice {
        int get();
        void set(int value);
    }

    public AppearanceScreen(MainActivity activity) {
        super(activity);
    }

    @Override
    protected View build() {
        final Prefs prefs = KageApp.get().prefs();
        LinearLayout page = Ui.vertical(activity);
        page.addView(Ui.topBar(activity, "Appearance", new Runnable() {
            @Override
            public void run() {
                activity.pop();
            }
        }));

        ScrollView scroll = new ScrollView(activity);
        LinearLayout col = Ui.vertical(activity);
        col.setPadding(Ui.dp(activity, 16), 0, Ui.dp(activity, 16), Ui.dp(activity, 28));
        scroll.addView(col, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        page.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        // ---- Live preview
        previewHolder = new FrameLayout(activity);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        plp.topMargin = Ui.dp(activity, 8);
        col.addView(previewHolder, plp);
        refreshPreview();

        // ---- Colour
        col.addView(sectionLabel("Colour"));
        LinearLayout colour = card();
        colour.setPadding(Ui.dp(activity, 16), Ui.dp(activity, 12), Ui.dp(activity, 16), Ui.dp(activity, 6));
        colour.addView(fieldLabel("Colour scheme"));
        colour.addView(Appearance.accentPicker(activity));
        colour.addView(menuRow("Theme", THEMES, new Choice() {
            @Override public int get() { return prefs.themeMode(); }
            @Override public void set(int v) {
                if (v == prefs.themeMode()) return;
                prefs.setThemeMode(v);
                activity.applyThemeChange();
            }
        }));
        colour.addView(divider());
        colour.addView(switchRow("Pure black", "Dark theme panels only. The page background is always black.",
                prefs.pureBlack(), new CompoundButton.OnCheckedChangeListener() {
                    @Override
                    public void onCheckedChanged(CompoundButton b, boolean checked) {
                        if (checked == prefs.pureBlack()) return;
                        prefs.setPureBlack(checked);
                        activity.applyThemeChange();
                    }
                }));
        col.addView(colour);

        // ---- Text and shapes
        col.addView(sectionLabel("Text and covers"));
        LinearLayout shapes = card();
        shapes.setPadding(Ui.dp(activity, 16), Ui.dp(activity, 12), Ui.dp(activity, 16), Ui.dp(activity, 16));
        shapes.addView(menuRow("Text size", TEXT_SIZES, new Choice() {
            @Override public int get() { return prefs.textScale(); }
            @Override public void set(int v) {
                if (v == prefs.textScale()) return;
                prefs.setTextScale(v);
                activity.applyThemeChange();   // restarts the UI so every screen uses the new size
            }
        }));
        shapes.addView(divider());
        shapes.addView(menuRow("Cover corners", CORNERS, new Choice() {
            @Override public int get() { return prefs.coverCorners(); }
            @Override public void set(int v) {
                prefs.setCoverCorners(v);
                Ui.COVER_RADIUS_DP = v == 0 ? 0 : v == 1 ? 10 : 18;
            }
        }));
        shapes.addView(divider());
        shapes.addView(menuRow("Covers per row", COLUMN_LABELS, new Choice() {
            @Override public int get() { return prefs.gridColumns() - 2; }
            @Override public void set(int v) { prefs.setGridColumns(v + 2); }
        }));
        TextView hint = Ui.text(activity, "Applies to Library, Updates and History.", 12.5f, Ui.TEXT2, false);
        hint.setPadding(0, Ui.dp(activity, 8), 0, 0);
        shapes.addView(hint);
        col.addView(shapes);

        // ---- Navigation
        col.addView(sectionLabel("Navigation"));
        LinearLayout nav = card();
        nav.setPadding(Ui.dp(activity, 16), Ui.dp(activity, 12), Ui.dp(activity, 16), Ui.dp(activity, 6));
        nav.addView(menuRow("Open the app on", START_TABS, new Choice() {
            @Override public int get() { return prefs.startTab(); }
            @Override public void set(int v) { prefs.setStartTab(v); }
        }));
        nav.addView(divider());
        nav.addView(switchRow("Tab labels", "Show a name under each bottom icon.", prefs.navLabels(),
                new CompoundButton.OnCheckedChangeListener() {
                    @Override
                    public void onCheckedChanged(CompoundButton b, boolean checked) {
                        prefs.setNavLabels(checked);
                        refreshPreview();
                    }
                }));
        nav.addView(divider());
        nav.addView(switchRow("Updates dot", "Red dot on Updates when new chapters arrive.", prefs.updatesDot(),
                new CompoundButton.OnCheckedChangeListener() {
                    @Override
                    public void onCheckedChanged(CompoundButton b, boolean checked) {
                        prefs.setUpdatesDot(checked);
                        refreshPreview();
                    }
                }));
        nav.addView(divider());
        nav.addView(switchRow("Confirm before exit", "Press Back twice to leave the app.", prefs.exitConfirm(),
                new CompoundButton.OnCheckedChangeListener() {
                    @Override
                    public void onCheckedChanged(CompoundButton b, boolean checked) {
                        prefs.setExitConfirm(checked);
                    }
                }));
        col.addView(nav);

        // ---- Manga details
        col.addView(sectionLabel("Manga details"));
        LinearLayout details = card();
        details.setPadding(Ui.dp(activity, 16), Ui.dp(activity, 6), Ui.dp(activity, 16), Ui.dp(activity, 6));
        details.addView(switchRow("Collapse long descriptions", "Start with four lines; tap the text to expand.",
                prefs.collapseDescription(), new CompoundButton.OnCheckedChangeListener() {
                    @Override
                    public void onCheckedChanged(CompoundButton b, boolean checked) {
                        prefs.setCollapseDescription(checked);
                    }
                }));
        col.addView(details);
        return page;
    }

    // ------------------------------------------------------------ live preview

    private void refreshPreview() {
        if (previewHolder == null) return;
        previewHolder.removeAllViews();
        previewHolder.addView(buildPreview(), new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    /** A small mock of the Library screen drawn with the current colours, corners, columns and nav options. */
    private View buildPreview() {
        Prefs prefs = KageApp.get().prefs();
        LinearLayout box = Ui.vertical(activity);
        android.graphics.drawable.GradientDrawable frame = Ui.round(activity, Ui.BG, 22);
        frame.setStroke(Ui.dp(activity, 1), Ui.DIVIDER);
        box.setBackground(frame);
        box.setPadding(Ui.dp(activity, 14), Ui.dp(activity, 12), Ui.dp(activity, 14), Ui.dp(activity, 12));

        TextView title = Ui.text(activity, "Library", 17, Ui.TEXT, false);
        box.addView(title);

        // search pill
        View search = new View(activity);
        search.setBackground(Ui.searchField(activity));
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(activity, 26));
        slp.topMargin = Ui.dp(activity, 8);
        box.addView(search, slp);

        // covers
        int columns = prefs.gridColumns();
        LinearLayout covers = Ui.horizontal(activity);
        for (int i = 0; i < columns; i++) {
            LinearLayout cell = Ui.vertical(activity);
            View cover = new View(activity);
            cover.setBackground(Ui.round(activity, i == 0 ? Ui.PILL : Ui.PANEL_HI,
                    Math.max(0, Ui.COVER_RADIUS_DP * 0.7f)));
            cell.addView(cover, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(activity, 70)));
            View name = new View(activity);
            name.setBackground(Ui.round(activity, Ui.TEXT2, 3));
            name.setAlpha(0.55f);
            LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(Ui.dp(activity, 34), Ui.dp(activity, 5));
            nlp.topMargin = Ui.dp(activity, 6);
            cell.addView(name, nlp);
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
            if (i < columns - 1) clp.rightMargin = Ui.dp(activity, 8);
            covers.addView(cell, clp);
        }
        LinearLayout.LayoutParams cvlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cvlp.topMargin = Ui.dp(activity, 10);
        box.addView(covers, cvlp);

        // bottom navigation
        boolean labels = prefs.navLabels();
        LinearLayout navBar = Ui.horizontal(activity);
        navBar.setBackground(Ui.round(activity, Ui.NAV, 16));
        navBar.setPadding(0, Ui.dp(activity, 6), 0, Ui.dp(activity, 6));
        for (int i = 0; i < 4; i++) {
            boolean selected = i == prefs.startTab();
            LinearLayout item = Ui.vertical(activity);
            item.setGravity(Gravity.CENTER_HORIZONTAL);
            FrameLayout pillBox = new FrameLayout(activity);
            View pill = new View(activity);
            pill.setBackground(Ui.round(activity, selected ? Ui.PILL : 0x00000000, 10));
            pillBox.addView(pill, new FrameLayout.LayoutParams(Ui.dp(activity, 32), Ui.dp(activity, 18)));
            View dot = new View(activity);
            dot.setBackground(Ui.round(activity, selected ? Ui.PILL_TEXT : Ui.TEXT2, 4));
            FrameLayout.LayoutParams dlp = new FrameLayout.LayoutParams(Ui.dp(activity, 8), Ui.dp(activity, 8),
                    Gravity.CENTER);
            pillBox.addView(dot, dlp);
            if (i == 1 && prefs.updatesDot()) {
                View red = new View(activity);
                red.setBackground(Ui.round(activity, 0xFFE53935, 4));
                FrameLayout.LayoutParams rlp = new FrameLayout.LayoutParams(Ui.dp(activity, 8), Ui.dp(activity, 8),
                        Gravity.TOP | Gravity.END);
                pillBox.addView(red, rlp);
            }
            item.addView(pillBox, new LinearLayout.LayoutParams(Ui.dp(activity, 32), Ui.dp(activity, 18)));
            if (labels) {
                View name = new View(activity);
                name.setBackground(Ui.round(activity, selected ? Ui.TEXT : Ui.TEXT2, 2));
                name.setAlpha(0.6f);
                LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(Ui.dp(activity, 22), Ui.dp(activity, 4));
                nlp.topMargin = Ui.dp(activity, 4);
                item.addView(name, nlp);
            }
            navBar.addView(item, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        }
        LinearLayout.LayoutParams nvlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        nvlp.topMargin = Ui.dp(activity, 12);
        box.addView(navBar, nvlp);
        return box;
    }

    // ------------------------------------------------------------ building blocks

    private View divider() {
        View v = new View(activity);
        v.setBackgroundColor(Ui.DIVIDER);
        v.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(activity, 1)));
        return v;
    }

    /** A row with the title on the left and the current choice on the right; tapping opens a pop-up menu. */
    private View menuRow(String title, final String[] labels, final Choice choice) {
        LinearLayout r = Ui.vertical(activity);
        r.setGravity(Gravity.START);
        r.setMinimumHeight(Ui.dp(activity, 64));
        r.setPadding(0, Ui.dp(activity, 6), 0, Ui.dp(activity, 6));
        r.addView(Ui.text(activity, title, 16, Ui.TEXT, true),
                new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        final TextView value = Ui.text(activity, labels[clamp(choice.get(), labels.length)] + "  \u25BE",
                14, Ui.PILL_TEXT, true);
        value.setGravity(Gravity.CENTER);
        value.setMinHeight(Ui.dp(activity, 48));
        value.setMaxLines(2);
        value.setPadding(Ui.dp(activity, 16), Ui.dp(activity, 8), Ui.dp(activity, 14), Ui.dp(activity, 8));
        value.setBackground(Ui.interactive(activity, Ui.PILL, 20));
        LinearLayout.LayoutParams choiceLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        choiceLp.topMargin = Ui.dp(activity, 8);
        r.addView(value, choiceLp);
        View.OnClickListener open = new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showMenu(value, labels, choice);
            }
        };
        value.setOnClickListener(open);
        r.setOnClickListener(open);
        return r;
    }

    private static int clamp(int v, int size) {
        return Math.max(0, Math.min(size - 1, v));
    }

    private void showMenu(final TextView value, final String[] labels, final Choice choice) {
        final android.widget.PopupWindow[] holder = new android.widget.PopupWindow[1];
        final int current = clamp(choice.get(), labels.length);
        LinearLayout list = Ui.vertical(activity);
        android.graphics.drawable.GradientDrawable bg = SettingsStyle.card(activity);
        bg.setStroke(Ui.dp(activity, 1), Ui.DIVIDER);
        list.setBackground(bg);
        list.setClipToOutline(true);
        list.setMinimumWidth(Ui.dp(activity, 176));
        list.setPadding(0, Ui.dp(activity, 6), 0, Ui.dp(activity, 6));
        for (int i = 0; i < labels.length; i++) {
            final int index = i;
            boolean selected = i == current;
            LinearLayout item = Ui.horizontal(activity);
            item.setGravity(Gravity.CENTER_VERTICAL);
            item.setMinimumHeight(Ui.dp(activity, 48));
            item.setPadding(Ui.dp(activity, 18), 0, Ui.dp(activity, 18), 0);
            item.addView(Ui.text(activity, labels[i], 15, selected ? Ui.PILL_TEXT : Ui.TEXT, selected),
                    new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            if (selected) item.addView(Ui.text(activity, "\u2713", 15, Ui.PILL_TEXT, true));
            item.setBackground(Ui.interactive(activity, selected ? Ui.PILL : 0x00000000, 0));
            item.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    holder[0].dismiss();
                    if (index == current) return;
                    choice.set(index);
                    value.setText(labels[index] + "  \u25BE");
                    refreshPreview();
                }
            });
            list.addView(item, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        android.widget.ScrollView menuScroll = new android.widget.ScrollView(activity);
        menuScroll.addView(list);
        android.widget.PopupWindow pw = new android.widget.PopupWindow(menuScroll,
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, true);
        pw.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0x00000000));
        pw.setOutsideTouchable(true);
        holder[0] = pw;
        pw.showAsDropDown(value, 0, 0, Gravity.END);
    }

    private LinearLayout card() {
        LinearLayout c = Ui.vertical(activity);
        c.setBackground(SettingsStyle.card(activity));
        c.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return c;
    }

    private TextView sectionLabel(String title) {
        TextView t = Ui.text(activity, title, 13, Ui.ACCENT, true);
        t.setPadding(Ui.dp(activity, 8), Ui.dp(activity, 20), 0, Ui.dp(activity, 8));
        return t;
    }

    private TextView fieldLabel(String title) {
        TextView t = Ui.text(activity, title, 14, Ui.TEXT, true);
        t.setPadding(0, Ui.dp(activity, 10), 0, Ui.dp(activity, 10));
        return t;
    }

    private View switchRow(String title, String subtitle, boolean checked,
                           CompoundButton.OnCheckedChangeListener l) {
        LinearLayout r = Ui.horizontal(activity);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setMinimumHeight(Ui.dp(activity, 64));
        r.setPadding(0, Ui.dp(activity, 6), 0, Ui.dp(activity, 6));
        LinearLayout text = Ui.vertical(activity);
        text.setPadding(0, 0, Ui.dp(activity, 12), 0);
        text.addView(Ui.text(activity, title, 16, Ui.TEXT, true));
        TextView s = Ui.text(activity, subtitle, 13, Ui.TEXT2, false);
        s.setPadding(0, Ui.dp(activity, 2), 0, 0);
        text.addView(s);
        r.addView(text, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        final Switch sw = Ui.toggle(activity, checked, l);
        r.addView(sw);
        r.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                sw.toggle();
            }
        });
        return r;
    }
}
