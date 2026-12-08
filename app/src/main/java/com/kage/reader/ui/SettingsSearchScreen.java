package com.kage.reader.ui;

import android.content.Context;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.kage.reader.MainActivity;

import java.util.List;

/** Search page for settings: type to filter every setting, tap a result to open its page. */
public final class SettingsSearchScreen extends Screen {
    private EditText input;
    private LinearLayout results;
    private View clearButton;
    private ScrollView scroll;
    private FrameLayout stateHolder;
    private List<SettingsIndex.Entry> entries;

    public SettingsSearchScreen(MainActivity activity) {
        super(activity);
    }

    @Override
    protected View build() {
        entries = SettingsIndex.all(activity);
        LinearLayout page = Ui.vertical(activity);

        LinearLayout bar = Ui.horizontal(activity);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(0, Ui.dp(activity, 6), 0, Ui.dp(activity, 8));
        IconView back = new IconView(activity, IconView.Kind.BACK, Ui.TEXT);
        back.setPadding(Ui.dp(activity, 14), Ui.dp(activity, 14), Ui.dp(activity, 14), Ui.dp(activity, 14));
        back.setContentDescription("Back");
        back.setBackground(Ui.interactive(activity, 0x00000000, 26));
        back.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                hideKeyboard();
                activity.pop();
            }
        });
        bar.addView(back, new LinearLayout.LayoutParams(Ui.dp(activity, 52), Ui.dp(activity, 52)));

        input = new EditText(activity);
        input.setHint("Search settings");
        input.setHintTextColor(Ui.TEXT2);
        input.setTextColor(Ui.TEXT);
        input.setSingleLine(true);
        input.setTextSize(16);
        input.setBackground(null);
        input.setPadding(Ui.dp(activity, 8), 0, Ui.dp(activity, 8), 0);
        input.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
        input.setOnEditorActionListener((v, action, event) -> {
            if (action == android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH) { hideKeyboard(); return true; }
            return false;
        });
        input.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(Editable s) {
                if (clearButton != null) clearButton.setVisibility(s.length() == 0 ? View.GONE : View.VISIBLE);
                showResults(s.toString().trim());
            }
        });
        bar.addView(input, new LinearLayout.LayoutParams(0, Ui.dp(activity, 48), 1));
        FrameLayout clear = new FrameLayout(activity);
        clear.setBackground(Ui.interactive(activity, 0x00000000, 24));
        clear.setContentDescription("Clear search");
        clear.addView(new IconView(activity, IconView.Kind.CLOSE, Ui.TEXT),
                new FrameLayout.LayoutParams(Ui.dp(activity, 22), Ui.dp(activity, 22), Gravity.CENTER));
        clear.setOnClickListener(v -> input.setText(""));
        clear.setVisibility(View.GONE);
        clearButton = clear;
        bar.addView(clear, new LinearLayout.LayoutParams(Ui.dp(activity, 48), Ui.dp(activity, 48)));
        page.addView(bar);
        View line = new View(activity);
        line.setBackgroundColor(Ui.DIVIDER);
        page.addView(line, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(activity, 1)));

        FrameLayout body = new FrameLayout(activity);
        scroll = new ScrollView(activity);
        results = Ui.vertical(activity);
        scroll.addView(results, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        body.addView(scroll, new FrameLayout.LayoutParams(-1, -1));
        stateHolder = new FrameLayout(activity);
        body.addView(stateHolder, new FrameLayout.LayoutParams(-1, -1));
        page.addView(body, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        showResults("");

        input.requestFocus();
        input.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (!usable()) return;
                InputMethodManager imm = (InputMethodManager) activity.getSystemService(Context.INPUT_METHOD_SERVICE);
                imm.showSoftInput(input, InputMethodManager.SHOW_IMPLICIT);
            }
        }, 200);
        return page;
    }

    private void showResults(String query) {
        results.removeAllViews();
        String q = query.toLowerCase(java.util.Locale.ROOT);
        int shown = 0;
        for (final SettingsIndex.Entry e : entries) {
            if (!q.isEmpty() && !e.matches(q)) continue;
            // top-level pages show their description; individual options show which page holds them
            String where = e.onHome ? e.subtitle : e.section;
            final View row = SettingsIndex.row(activity, e, where, false);
            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    hideKeyboard();
                    e.open.run();
                    if(!e.onHome)activity.revealSetting(e.title);
                }
            });
            results.addView(row);
            shown++;
        }
        stateHolder.removeAllViews();
        stateHolder.setVisibility(shown == 0 ? View.VISIBLE : View.GONE);
        scroll.setVisibility(shown == 0 ? View.GONE : View.VISIBLE);
        if (shown == 0) stateHolder.addView(Ui.emptyChibi(activity, "No matching settings."), Ui.center());
    }

    private void hideKeyboard() {
        InputMethodManager imm = (InputMethodManager) activity.getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null && input != null) imm.hideSoftInputFromWindow(input.getWindowToken(), 0);
    }
}
