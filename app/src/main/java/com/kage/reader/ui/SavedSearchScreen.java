package com.kage.reader.ui;

import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.kage.reader.MainActivity;
import com.kage.reader.core.Async;
import com.kage.reader.core.SearchStore;
import com.kage.reader.sources.MangaEntry;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** A dedicated search page for a saved collection, with the same search-first layout as source search. */
abstract class SavedSearchScreen extends Screen {
    private static final long PAUSE_MS = 140;
    private final String historyKey, hint, emptyFace;
    private EditText input;
    private View clearButton;
    private MangaGridAdapter adapter;
    private GridView grid;
    private FrameLayout stateHolder;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable pending = new Runnable(){@Override public void run(){refreshResults();}};
    private int generation;

    SavedSearchScreen(MainActivity activity, String historyKey, String hint, String emptyFace) {
        super(activity);
        this.historyKey = historyKey;
        this.hint = hint;
        this.emptyFace = emptyFace;
    }

    /** Whole collection, unsorted UI order. */
    protected abstract List<MangaEntry> load() throws Exception;

    /** Cover-opening action for one result. */
    protected abstract void open(MangaEntry entry);

    protected List<MangaEntry> filter(List<MangaEntry> all, String query) {
        String q = query.trim();
        if (q.isEmpty()) return all;
        List<MangaEntry> out = new ArrayList<>();
        for (MangaEntry entry : all) if (SavedSearchQuery.matches(entry.title,null,0,q)) out.add(entry);
        return out;
    }

    @Override protected View build() {
        LinearLayout page = Ui.vertical(activity);
        page.setBackgroundColor(Ui.BG);
        LinearLayout bar = Ui.horizontal(activity);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(0, Ui.dp(activity, 6), 0, Ui.dp(activity, 8));
        IconView back = Ui.barIcon(activity, IconView.Kind.BACK, v -> close());
        back.setContentDescription("Back");
        bar.addView(back);
        input = new EditText(activity);
        input.setHint(hint);
        input.setHintTextColor(Ui.TEXT2);
        input.setTextColor(Ui.TEXT);
        input.setSingleLine(true);
        input.setTextSize(16);
        input.setBackground(null);
        input.setPadding(Ui.dp(activity, 8), 0, Ui.dp(activity, 8), 0);
        input.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        input.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH || (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER)) { hideKeyboard(); return true; }
            return false;
        });
        input.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(Editable s) { queryChanged(); }
        });
        bar.addView(input, new LinearLayout.LayoutParams(0, Ui.dp(activity, 48), 1));
        FrameLayout clear = new FrameLayout(activity);
        clear.setBackground(Ui.interactive(activity, 0x00000000, 24));
        clear.setContentDescription("Clear search");
        clear.addView(new IconView(activity, IconView.Kind.CLOSE, Ui.TEXT), new FrameLayout.LayoutParams(Ui.dp(activity, 22), Ui.dp(activity, 22), Gravity.CENTER));
        clear.setOnClickListener(v -> input.setText(""));
        clear.setVisibility(View.GONE);
        clearButton = clear;
        bar.addView(clear, new LinearLayout.LayoutParams(Ui.dp(activity, 48), Ui.dp(activity, 48)));
        page.addView(bar);
        View line = new View(activity);
        line.setBackgroundColor(Ui.DIVIDER);
        page.addView(line, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(activity, 1)));

        FrameLayout frame = new FrameLayout(activity);
        adapter = new MangaGridAdapter(activity);
        grid = new GridView(activity);
        Ui.configureMangaGrid(grid, adapter);
        grid.setVerticalSpacing(Ui.dp(activity, 14));
        grid.setHorizontalSpacing(Ui.dp(activity, 10));
        grid.setPadding(Ui.dp(activity, 16), Ui.dp(activity, 12), Ui.dp(activity, 16), Ui.dp(activity, 32));
        grid.setClipToPadding(false);
        grid.setSelector(android.R.color.transparent);
        grid.setAdapter(adapter);
        grid.setVisibility(View.GONE);
        grid.setOnItemClickListener((p, v, position, id) -> {
            hideKeyboard();
            String q = input.getText().toString().trim();
            if (!q.isEmpty()) SearchStore.addQuery(historyKey, q);
            if (position < 0 || position >= adapter.items().size()) return;
            MangaEntry entry = adapter.items().get(position);
            open(entry);
        });
        frame.addView(grid, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        stateHolder = new FrameLayout(activity);
        frame.addView(stateHolder, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        page.addView(frame, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        stateHolder.addView(Ui.emptyChibi(activity, emptyFace), Ui.center());
        input.requestFocus();
        input.postDelayed(() -> { if (!usable()) return; InputMethodManager imm = (InputMethodManager) activity.getSystemService(android.content.Context.INPUT_METHOD_SERVICE); imm.showSoftInput(input, InputMethodManager.SHOW_IMPLICIT); }, 180);
        return page;
    }

    private void close() { hideKeyboard(); activity.pop(); }
    private void hideKeyboard() { InputMethodManager imm = (InputMethodManager) activity.getSystemService(android.content.Context.INPUT_METHOD_SERVICE); imm.hideSoftInputFromWindow(input.getWindowToken(), 0); }
    private void queryChanged() { if(clearButton==null)return; clearButton.setVisibility(input.getText().length() > 0 ? View.VISIBLE : View.GONE); handler.removeCallbacks(pending); handler.postDelayed(pending, PAUSE_MS); }

    private void refreshResults() {
        final int gen = ++generation;
        String query=input.getText().toString().trim();
        if(query.isEmpty()){adapter.items().clear();adapter.notifyDataSetChanged();grid.setVisibility(View.GONE);show(Ui.emptyChibi(activity,emptyFace));return;}
        Async.run(this::load, (all, error) -> {
            if (!usable() || gen != generation) return;
            if (error != null) { grid.setVisibility(View.GONE);show(Ui.errorState(activity, "Could not load saved titles.", null)); return; }
            List<MangaEntry> result = filter(all == null ? Collections.<MangaEntry>emptyList() : all, input.getText().toString());
            adapter.items().clear();
            adapter.items().addAll(result);
            adapter.notifyDataSetChanged();
            boolean none = result.isEmpty();
            grid.setVisibility(none ? View.GONE : View.VISIBLE);
            if (none) show(Ui.emptyChibi(activity, input.getText().toString().trim().isEmpty() ? emptyFace : "No matching titles."));
            else {stateHolder.removeAllViews();stateHolder.setVisibility(View.GONE);}
        });
    }

    private void show(View state) { stateHolder.removeAllViews(); stateHolder.addView(state, Ui.center()); stateHolder.setVisibility(grid.getVisibility() == View.GONE ? View.VISIBLE : View.GONE); }

    @Override public void onResume(){if(input!=null&&!input.getText().toString().trim().isEmpty())refreshResults();}
    @Override public void onDestroy() { handler.removeCallbacks(pending);if(input!=null)hideKeyboard();super.onDestroy(); }
}
