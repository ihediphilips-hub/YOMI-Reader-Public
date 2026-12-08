package com.kage.reader.ui;

import android.content.Context;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CompoundButton;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

import com.kage.reader.KageApp;
import com.kage.reader.core.Prefs;

/**
 * The reader settings list. One builder feeds both the Settings page inside the app and the
 * overlay opened from the reader's own menu, so the two always show the same options.
 */
public final class ReaderSettingsView {
    private ReaderSettingsView() {}

    private interface Choice {
        int get();
        void set(int value);
    }

    private interface Flag {
        void set(boolean value);
    }

    /** Builds the scrolling settings column. {@code onChange} runs after any option is changed (may be null). */
    public static View build(final Context c, final Runnable onChange) {
        final Prefs prefs = KageApp.get().prefs();
        ScrollView scroll = new ScrollView(c);
        LinearLayout col = Ui.vertical(c);
        col.setPadding(Ui.dp(c, 24), 0, Ui.dp(c, 24), Ui.dp(c, 16));
        scroll.addView(col, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // ---- Reading
        col.addView(section(c, "Reading"));
        LinearLayout reading = card(c);
        reading.addView(menuRow(c, "Default reading mode",
                "Used for manga you have not changed yet",
                new String[]{"Left to right pages", "Right to left pages", "Long strip"},
                new Choice() {
                    @Override public int get() { return prefs.readingMode(); }
                    @Override public void set(int v) { prefs.setReadingMode(v); changed(onChange); }
                }));
        reading.addView(divider(c));
        reading.addView(switchRow(c, "Detect long strips",
                "Switch to the long strip when a page is very tall",
                prefs.autoDetectStrip(), new Flag() {
                    @Override public void set(boolean v) { prefs.setAutoDetectStrip(v); changed(onChange); }
                }));
        reading.addView(divider(c));
        reading.addView(menuRow(c, "Page fit", "For paged modes",
                new String[]{"Fit screen", "Original size"},
                new Choice() {
                    @Override public int get() { return prefs.readerFit(); }
                    @Override public void set(int v) { prefs.setReaderFit(v); changed(onChange); }
                }));
        col.addView(reading);
        col.addView(hint(c, "Changing the mode from the reader menu is remembered for that manga only."));

        // ---- Controls
        col.addView(section(c, "Controls"));
        LinearLayout controls = card(c);
        controls.addView(switchRow(c, "Tap screen edges to turn pages",
                "Paged modes. The middle of the screen shows or hides the controls",
                prefs.tapTurn(), new Flag() {
                    @Override public void set(boolean v) { prefs.setTapTurn(v); updateDependencies(col); changed(onChange); }
                }));
        controls.addView(divider(c));
        controls.addView(switchRow(c, "Swap the tap sides",
                "Left edge goes forward, right edge goes back",
                prefs.flipTaps(), new Flag() {
                    @Override public void set(boolean v) { prefs.setFlipTaps(v); changed(onChange); }
                }));
        controls.addView(divider(c));
        controls.addView(switchRow(c, "Volume keys turn pages",
                "Volume down goes forward, volume up goes back",
                prefs.volumeKeys(), new Flag() {
                    @Override public void set(boolean v) { prefs.setVolumeKeys(v); updateDependencies(col); changed(onChange); }
                }));
        controls.addView(divider(c));
        controls.addView(switchRow(c, "Swap the volume keys",
                "Volume up goes forward instead",
                prefs.swapVolume(), new Flag() {
                    @Override public void set(boolean v) { prefs.setSwapVolume(v); changed(onChange); }
                }));
        col.addView(controls);

        // ---- Screen
        col.addView(section(c, "Screen"));
        LinearLayout screen = card(c);
        screen.addView(switchRow(c, "Full screen",
                "Hide the status and navigation bars while reading",
                prefs.readerFullscreen(), new Flag() {
                    @Override public void set(boolean v) { prefs.setReaderFullscreen(v); changed(onChange); }
                }));
        screen.addView(divider(c));
        screen.addView(switchRow(c, "Keep the screen on",
                "Stop the screen from turning off while you read",
                prefs.keepScreenOn(), new Flag() {
                    @Override public void set(boolean v) { prefs.setKeepScreenOn(v); changed(onChange); }
                }));
        screen.addView(divider(c));
        screen.addView(menuRow(c, "Orientation", null,
                new String[]{"Follow system", "Portrait", "Landscape"},
                new Choice() {
                    @Override public int get() { return prefs.readerOrientation(); }
                    @Override public void set(int v) { prefs.setReaderOrientation(v); changed(onChange); }
                }));
        screen.addView(divider(c));
        screen.addView(menuRow(c, "Page background", "Follow app theme uses white in Light mode and black in Dark mode",
                new String[]{"Black", "Dark grey", "White", "Follow app theme"},
                new Choice() {
                    @Override public int get() { return prefs.readerBackground(); }
                    @Override public void set(int v) { prefs.setReaderBackground(v); changed(onChange); }
                }));
        screen.addView(divider(c));
        screen.addView(switchRow(c, "Page number badge",
                "Show the page number in the corner when the controls are hidden",
                prefs.pageBadge(), new Flag() {
                    @Override public void set(boolean v) { prefs.setPageBadge(v); changed(onChange); }
                }));
        col.addView(screen);

        // ---- Loading and scrolling
        col.addView(section(c, "Loading and scrolling"));
        LinearLayout loading = card(c);
        loading.addView(menuRow(c, "Preload pages", "Load pages ahead so they are ready when you reach them",
                new String[]{"Off", "1 page", "3 pages", "5 pages"},
                new Choice() {
                    @Override public int get() { return prefs.preloadLevel(); }
                    @Override public void set(int v) { prefs.setPreloadLevel(v); changed(onChange); }
                }));
        loading.addView(divider(c));
        loading.addView(menuRow(c, "Auto scroll speed", "Start auto scroll from the reader menu",
                new String[]{"Slow", "Normal", "Fast"},
                new Choice() {
                    @Override public int get() { return prefs.autoScrollSpeed(); }
                    @Override public void set(int v) { prefs.setAutoScrollSpeed(v); changed(onChange); }
                }));
        col.addView(loading);
        updateDependencies(col);
        return scroll;
    }

    private static void updateDependencies(View view) {
        Object tag=view.getTag();
        if("Swap the tap sides".equals(tag))enableTree(view,KageApp.get().prefs().tapTurn());
        else if("Swap the volume keys".equals(tag))enableTree(view,KageApp.get().prefs().volumeKeys());
        else if(view instanceof ViewGroup){ViewGroup group=(ViewGroup)view;for(int i=0;i<group.getChildCount();i++)updateDependencies(group.getChildAt(i));}
    }
    private static void enableTree(View view,boolean enabled) {
        view.setEnabled(enabled);view.setAlpha(enabled?1f:0.5f);
        if(view instanceof ViewGroup){ViewGroup group=(ViewGroup)view;for(int i=0;i<group.getChildCount();i++){View child=group.getChildAt(i);child.setEnabled(enabled);}}
    }

    private static void changed(Runnable r) {
        if (r != null) r.run();
    }

    // ------------------------------------------------------------ building blocks

    private static LinearLayout card(Context c) {
        LinearLayout card = Ui.vertical(c);
        card.setBackgroundColor(0x00000000);
        card.setPadding(0, 0, 0, 0);
        card.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return card;
    }

    private static TextView section(Context c, String title) {
        TextView t = Ui.text(c, title, 13, Ui.TEXT2, true);
        t.setPadding(Ui.dp(c, 8), Ui.dp(c, 20), 0, Ui.dp(c, 8));
        return t;
    }

    private static TextView hint(Context c, String text) {
        TextView t = Ui.text(c, text, 12.5f, Ui.TEXT2, false);
        t.setPadding(Ui.dp(c, 8), Ui.dp(c, 8), Ui.dp(c, 8), 0);
        return t;
    }

    private static View divider(Context c) {
        View v = new View(c);
        v.setBackgroundColor(Ui.DIVIDER);
        v.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(c, 1)));
        return v;
    }

    private static LinearLayout titleBlock(Context c, String title, String subtitle) {
        LinearLayout text = Ui.vertical(c);
        text.setPadding(0, 0, Ui.dp(c, 12), 0);
        text.addView(Ui.text(c, title, 16, Ui.TEXT, false));
        if (subtitle != null) {
            TextView s = Ui.text(c, subtitle, 13, Ui.TEXT2, false);
            s.setPadding(0, Ui.dp(c, 2), 0, 0);
            text.addView(s);
        }
        return text;
    }

    private static int clamp(int v, int size) {
        return Math.max(0, Math.min(size - 1, v));
    }

    private static View switchRow(Context c, String title, String subtitle, boolean checked, final Flag flag) {
        LinearLayout r = Ui.horizontal(c);
        r.setTag(title);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setMinimumHeight(Ui.dp(c, 64));
        r.setPadding(0, Ui.dp(c, 6), 0, Ui.dp(c, 6));
        r.addView(titleBlock(c, title, subtitle),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        final Switch sw = Ui.toggle(c, checked, new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton b, boolean isChecked) {
                flag.set(isChecked);
            }
        });
        r.addView(sw);
        r.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                sw.toggle();
            }
        });
        return r;
    }

    private static View menuRow(final Context c, final String title, String subtitle,
                                final String[] labels, final Choice choice) {
        LinearLayout row = Ui.vertical(c);
        row.setMinimumHeight(Ui.dp(c, 72));
        row.setPadding(0, Ui.dp(c, 14), 0, Ui.dp(c, 14));
        row.setBackground(Ui.interactive(c, 0x00000000, 0));
        row.addView(titleBlock(c, title, subtitle));
        final TextView value = Ui.text(c, labels[clamp(choice.get(), labels.length)], 14, Ui.TEXT2, false);
        value.setPadding(0, Ui.dp(c, 4), 0, 0);
        row.addView(value);
        row.setOnClickListener(v -> {
            final int[] selected = {clamp(choice.get(), labels.length)};
            Ui.dialog(c).setTitle(title)
                    .setSingleChoiceItems(labels, selected[0], (dialog, which) -> selected[0] = which)
                    .setNegativeButton("Cancel", null)
                    .setPositiveButton("OK", (dialog, which) -> {
                        if (selected[0] == choice.get()) return;
                        choice.set(selected[0]);
                        value.setText(labels[selected[0]]);
                    }).show();
        });
        return row;
    }
}
