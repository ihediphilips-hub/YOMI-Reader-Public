package com.kage.reader.ui;

import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.kage.reader.KageApp;
import com.kage.reader.MainActivity;
import com.kage.reader.core.Prefs;

/** Theme controls shared by onboarding and Settings. Changing a value restarts the UI with the new look. */
final class Appearance {
    private Appearance() {}

    private static final int SEGMENT_HEIGHT_DP = 40;
    private static final int SEGMENT_RADIUS_DP = 20;

    /**
     * System / Light / Dark as one rounded outline. The selected segment is filled and carries a check;
     * its fill is inset by the outline width and its outer corners follow the pill, so it never
     * covers or sticks out past the border.
     */
    static View modeSelector(final MainActivity activity) {
        final Prefs prefs = KageApp.get().prefs();
        String[] labels = {"System", "Light", "Dark"};
        int selected = prefs.themeMode();

        LinearLayout row = Ui.horizontal(activity);
        android.graphics.drawable.GradientDrawable frame = Ui.round(activity, 0x00000000, SEGMENT_RADIUS_DP + 1);
        frame.setStroke(Ui.dp(activity, 1), Ui.TEXT2);
        row.setBackground(frame);
        int inset = Ui.dp(activity, 1);
        row.setPadding(inset, inset, inset, inset);

        for (int i = 0; i < labels.length; i++) {
            final int index = i;
            boolean on = i == selected;
            if (i > 0) {
                View divider = new View(activity);
                divider.setBackgroundColor(Ui.TEXT2);
                row.addView(divider, new LinearLayout.LayoutParams(Ui.dp(activity, 1), ViewGroup.LayoutParams.MATCH_PARENT));
            }
            LinearLayout seg = Ui.horizontal(activity);
            seg.setGravity(Gravity.CENTER);
            seg.setMinimumHeight(Ui.dp(activity, SEGMENT_HEIGHT_DP) - 2 * inset);
            float r = Ui.dp(activity, SEGMENT_RADIUS_DP);
            float left = i == 0 ? r : 0;
            float right = i == labels.length - 1 ? r : 0;
            android.graphics.drawable.GradientDrawable fill = new android.graphics.drawable.GradientDrawable();
            fill.setColor(on ? Ui.PILL : 0x00000000);
            fill.setCornerRadii(new float[]{left, left, right, right, right, right, left, left});
            seg.setBackground(new android.graphics.drawable.RippleDrawable(
                    android.content.res.ColorStateList.valueOf((Ui.ACCENT & 0x00FFFFFF) | (36 << 24)),
                    fill, null));
            if (on) {
                seg.addView(new IconView(activity, IconView.Kind.CHECK, Ui.PILL_TEXT),
                        new LinearLayout.LayoutParams(Ui.dp(activity, 18), Ui.dp(activity, 18)));
            }
            TextView t = Ui.text(activity, labels[i], 14, on ? Ui.PILL_TEXT : Ui.TEXT, on);
            t.setPadding(Ui.dp(activity, on ? 8 : 0), 0, 0, 0);
            seg.addView(t);
            seg.setSelected(on);
            seg.setContentDescription(labels[i] + (on ? ", selected" : ""));
            seg.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (index == prefs.themeMode()) return;
                    prefs.setThemeMode(index);
                    activity.applyThemeChange();
                }
            });
            row.addView(seg, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        }
        return row;
    }

    static View accentPicker(final MainActivity activity) {
        final Prefs prefs = KageApp.get().prefs();
        LinearLayout row = Ui.horizontal(activity);
        addOption(activity, row, prefs, "Rose", Prefs.ACCENT_ROSE);
        addOption(activity, row, prefs, "Ocean", Prefs.ACCENT_OCEAN);
        addOption(activity, row, prefs, "Forest", Prefs.ACCENT_FOREST);
        addOption(activity, row, prefs, "Violet", Prefs.ACCENT_VIOLET);
        addOption(activity, row, prefs, "Amber", Prefs.ACCENT_AMBER);
        if (Build.VERSION.SDK_INT >= 31) addOption(activity, row, prefs, "Dynamic", Prefs.ACCENT_DYNAMIC);
        android.widget.HorizontalScrollView scroller = new android.widget.HorizontalScrollView(activity);
        scroller.setHorizontalScrollBarEnabled(false);
        scroller.setClipToPadding(false);
        scroller.addView(row, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return scroller;
    }

    /**
     * One colour scheme as a small phone screen in its own colours: a top bar, a cover tile with two
     * colour chips, and a bottom navigation strip. The selected one gets an accent outline and a tick
     * badge inside its own corner.
     */
    private static void addOption(final MainActivity activity, LinearLayout row, final Prefs prefs,
                                  String label, final int value) {
        boolean selected = prefs.accent() == value;
        int accent, pill;
        if (value == Prefs.ACCENT_DYNAMIC && Build.VERSION.SDK_INT >= 31) {
            accent = activity.getColor(android.R.color.system_accent1_500);
            pill = activity.getColor(android.R.color.system_accent2_100);
        } else {
            int[] colours = Ui.schemeColors(value);
            accent = colours[0];
            pill = colours[1];
        }

        LinearLayout card = Ui.vertical(activity);
        card.setGravity(Gravity.CENTER_HORIZONTAL);

        FrameLayout phone = new FrameLayout(activity);
        android.graphics.drawable.GradientDrawable shell = Ui.round(activity, Ui.BG, 12);
        shell.setStroke(Ui.dp(activity, 2), selected ? accent : Ui.DIVIDER);
        phone.setBackground(shell);
        phone.setClipToOutline(true);

        View topPill = new View(activity);
        topPill.setBackground(Ui.round(activity, Ui.TEXT, 9));
        FrameLayout.LayoutParams tp = new FrameLayout.LayoutParams(Ui.dp(activity, 58), Ui.dp(activity, 18));
        tp.setMargins(Ui.dp(activity, 12), Ui.dp(activity, 14), 0, 0);
        phone.addView(topPill, tp);

        if (selected) {
            LinearLayout tick = new LinearLayout(activity);
            tick.setGravity(Gravity.CENTER);
            tick.setBackground(Ui.round(activity, accent, 10));
            tick.addView(new IconView(activity, IconView.Kind.CHECK, 0xFFFFFFFF),
                    new LinearLayout.LayoutParams(Ui.dp(activity, 13), Ui.dp(activity, 13)));
            FrameLayout.LayoutParams kp = new FrameLayout.LayoutParams(Ui.dp(activity, 20), Ui.dp(activity, 20),
                    Gravity.TOP | Gravity.END);
            kp.setMargins(0, Ui.dp(activity, 13), Ui.dp(activity, 10), 0);
            phone.addView(tick, kp);
        }

        FrameLayout tile = new FrameLayout(activity);
        tile.setBackground(Ui.round(activity, Ui.PANEL_HI, 8));
        View chipA = new View(activity);
        chipA.setBackground(Ui.round(activity, accent, 4));
        FrameLayout.LayoutParams ca = new FrameLayout.LayoutParams(Ui.dp(activity, 15), Ui.dp(activity, 15));
        ca.setMargins(Ui.dp(activity, 6), Ui.dp(activity, 6), 0, 0);
        tile.addView(chipA, ca);
        View chipB = new View(activity);
        chipB.setBackground(Ui.round(activity, pill, 4));
        FrameLayout.LayoutParams cb = new FrameLayout.LayoutParams(Ui.dp(activity, 15), Ui.dp(activity, 15));
        cb.setMargins(Ui.dp(activity, 24), Ui.dp(activity, 6), 0, 0);
        tile.addView(chipB, cb);
        FrameLayout.LayoutParams tl = new FrameLayout.LayoutParams(Ui.dp(activity, 50), Ui.dp(activity, 74));
        tl.setMargins(Ui.dp(activity, 12), Ui.dp(activity, 48), 0, 0);
        phone.addView(tile, tl);

        LinearLayout strip = Ui.horizontal(activity);
        strip.setGravity(Gravity.CENTER_VERTICAL);
        strip.setBackgroundColor(Ui.NAV);
        strip.setPadding(Ui.dp(activity, 10), 0, Ui.dp(activity, 10), 0);
        View dot = new View(activity);
        dot.setBackground(Ui.round(activity, accent, 9));
        strip.addView(dot, new LinearLayout.LayoutParams(Ui.dp(activity, 18), Ui.dp(activity, 18)));
        View bar = new View(activity);
        bar.setBackground(Ui.round(activity, Ui.TEXT2, 9));
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(Ui.dp(activity, 54), Ui.dp(activity, 18));
        bp.leftMargin = Ui.dp(activity, 8);
        strip.addView(bar, bp);
        phone.addView(strip, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(activity, 36), Gravity.BOTTOM));

        card.addView(phone, new LinearLayout.LayoutParams(Ui.dp(activity, 114), Ui.dp(activity, 202)));

        TextView t = Ui.text(activity, label, 14, selected ? Ui.TEXT : Ui.TEXT2, selected);
        t.setGravity(Gravity.CENTER);
        t.setSingleLine(true);
        t.setPadding(0, Ui.dp(activity, 10), 0, Ui.dp(activity, 2));
        card.addView(t);
        card.setContentDescription(label + " colour scheme" + (selected ? ", selected" : ""));
        card.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (prefs.accent() == value) return;
                prefs.setAccent(value);
                activity.applyThemeChange();
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.rightMargin = Ui.dp(activity, 8);
        row.addView(card, lp);
    }
}
