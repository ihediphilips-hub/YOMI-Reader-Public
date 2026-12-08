package com.kage.reader.ui;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CompoundButton;
import android.widget.LinearLayout;
import android.widget.Switch;

import com.kage.reader.KageApp;
import com.kage.reader.MainActivity;

/** Privacy page: the Incognito switch that used to live on the More tab. */
public final class PrivacyScreen extends Screen {
    public PrivacyScreen(MainActivity activity) {
        super(activity);
    }

    @Override
    protected View build() {
        LinearLayout page = Ui.vertical(activity);
        page.addView(Ui.topBar(activity, "Privacy", new Runnable() {
            @Override
            public void run() {
                activity.pop();
            }
        }));

        LinearLayout r = Ui.horizontal(activity);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setMinimumHeight(Ui.dp(activity, 72));
        r.setPadding(Ui.dp(activity, 20), Ui.dp(activity, 8), Ui.dp(activity, 16), Ui.dp(activity, 8));
        r.addView(new IconView(activity, IconView.Kind.GHOST, Ui.TEXT),
                new LinearLayout.LayoutParams(Ui.dp(activity, 24), Ui.dp(activity, 24)));
        LinearLayout text = Ui.vertical(activity);
        text.setPadding(Ui.dp(activity, 16), 0, Ui.dp(activity, 8), 0);
        text.addView(Ui.text(activity, "Incognito mode", 16, Ui.TEXT, true));
        android.widget.TextView sub = Ui.text(activity, "Pauses reading history", 13, Ui.TEXT2, false);
        sub.setPadding(0, Ui.dp(activity, 2), 0, 0);
        text.addView(sub);
        r.addView(text, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        Switch incognito = Ui.toggle(activity, KageApp.get().prefs().incognito(),
                new CompoundButton.OnCheckedChangeListener() {
                    @Override
                    public void onCheckedChanged(CompoundButton b, boolean checked) {
                        KageApp.get().prefs().setIncognito(checked);
                        Ui.notice(activity,checked?"Incognito enabled":"Incognito disabled");
                    }
                });
        r.addView(incognito);
        r.setBackground(SettingsStyle.card(activity));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(Ui.dp(activity, 16), Ui.dp(activity, 8), Ui.dp(activity, 16), 0);
        page.addView(r, lp);
        r.setOnClickListener(v -> incognito.toggle());
        return page;
    }
}
