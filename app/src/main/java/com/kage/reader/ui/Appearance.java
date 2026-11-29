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

    static View modeSelector(final MainActivity activity) {
        final Prefs prefs = KageApp.get().prefs();
        return Ui.segmented(activity, new String[]{"System", "Light", "Dark"}, prefs.themeMode(),
                new Ui.IntListener() {
                    @Override
                    public void on(int value) {
                        if (value == prefs.themeMode()) return;
                        prefs.setThemeMode(value);
                        activity.applyThemeChange();
                    }
                });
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

    /** One colour scheme as a miniature screen in its own colours, with a tick when selected. */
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
        card.setPadding(Ui.dp(activity, 6), Ui.dp(activity, 6), Ui.dp(activity, 6), Ui.dp(activity, 8));
        android.graphics.drawable.GradientDrawable bg = Ui.round(activity, selected ? Ui.PANEL_HI : 0x00000000, 16);
        bg.setStroke(Ui.dp(activity, selected ? 2 : 1), selected ? Ui.ACCENT : Ui.DIVIDER);
        card.setBackground(bg);

        // miniature screen: tinted page, two text bars, an accent button
        FrameLayout mini = new FrameLayout(activity);
        mini.setBackground(Ui.round(activity, pill, 10));
        View bar1 = new View(activity);
        bar1.setBackground(Ui.round(activity, accent, 3));
        FrameLayout.LayoutParams l1 = new FrameLayout.LayoutParams(Ui.dp(activity, 30), Ui.dp(activity, 6));
        l1.setMargins(Ui.dp(activity, 8), Ui.dp(activity, 10), 0, 0);
        mini.addView(bar1, l1);
        View bar2 = new View(activity);
        bar2.setBackground(Ui.round(activity, (accent & 0x00FFFFFF) | (0x66 << 24), 3));
        FrameLayout.LayoutParams l2 = new FrameLayout.LayoutParams(Ui.dp(activity, 42), Ui.dp(activity, 6));
        l2.setMargins(Ui.dp(activity, 8), Ui.dp(activity, 21), 0, 0);
        mini.addView(bar2, l2);
        View btn = new View(activity);
        btn.setBackground(Ui.round(activity, accent, 6));
        FrameLayout.LayoutParams l3 = new FrameLayout.LayoutParams(Ui.dp(activity, 18), Ui.dp(activity, 18),
                Gravity.BOTTOM | Gravity.END);
        l3.setMargins(0, 0, Ui.dp(activity, 7), Ui.dp(activity, 7));
        mini.addView(btn, l3);
        if (selected) {
            LinearLayout tick = new LinearLayout(activity);
            tick.setGravity(Gravity.CENTER);
            tick.setBackground(Ui.round(activity, accent, 9));
            tick.addView(new IconView(activity, IconView.Kind.CHECK, 0xFFFFFFFF),
                    new LinearLayout.LayoutParams(Ui.dp(activity, 12), Ui.dp(activity, 12)));
            FrameLayout.LayoutParams l4 = new FrameLayout.LayoutParams(Ui.dp(activity, 18), Ui.dp(activity, 18),
                    Gravity.TOP | Gravity.END);
            l4.setMargins(0, Ui.dp(activity, 6), Ui.dp(activity, 6), 0);
            mini.addView(tick, l4);
        }
        card.addView(mini, new LinearLayout.LayoutParams(Ui.dp(activity, 74), Ui.dp(activity, 54)));

        TextView t = Ui.text(activity, label, 12.5f, selected ? Ui.TEXT : Ui.TEXT2, selected);
        t.setGravity(Gravity.CENTER);
        t.setSingleLine(true);
        t.setPadding(0, Ui.dp(activity, 6), 0, 0);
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
