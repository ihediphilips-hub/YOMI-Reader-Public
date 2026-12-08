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
                    android.content.res.ColorStateList.valueOf((Ui.TEXT & 0x00FFFFFF) | (28 << 24)),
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
    private static void addOption(final MainActivity activity,LinearLayout row,final Prefs prefs,String label,final int value){
        boolean selected=prefs.accent()==value;
        int accent=value==Prefs.ACCENT_DYNAMIC&&Build.VERSION.SDK_INT>=31?activity.getColor(android.R.color.system_accent1_500):Ui.schemeColors(value)[0];
        LinearLayout card=Ui.vertical(activity);card.setGravity(Gravity.CENTER_HORIZONTAL);card.setPadding(Ui.dp(activity,14),Ui.dp(activity,14),Ui.dp(activity,14),Ui.dp(activity,12));
        android.graphics.drawable.GradientDrawable bg=Ui.round(activity,Ui.PANEL_HI,12);bg.setStroke(Ui.dp(activity,selected?2:1),selected?Ui.CONTROL:Ui.DIVIDER);card.setBackground(bg);
        IconView icon=new IconView(activity,selected?IconView.Kind.CHECK:IconView.Kind.LIST,accent);card.addView(icon,new LinearLayout.LayoutParams(Ui.dp(activity,26),Ui.dp(activity,26)));
        TextView text=Ui.text(activity,label,13,accent,selected);text.setGravity(Gravity.CENTER);text.setPadding(0,Ui.dp(activity,10),0,0);card.addView(text);
        card.setContentDescription(label+" icon and text colour"+(selected?", selected":""));card.setOnClickListener(v->{if(prefs.accent()!=value){prefs.setAccent(value);activity.applyThemeChange();}});
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(Ui.dp(activity,94),-2);p.rightMargin=Ui.dp(activity,8);row.addView(card,p);
    }
}
