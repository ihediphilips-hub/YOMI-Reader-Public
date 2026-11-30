package com.kage.reader.ui;

import android.content.Context;
import android.graphics.Color;
import android.graphics.BitmapFactory;
import android.graphics.drawable.GradientDrawable;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListPopupWindow;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import com.kage.reader.KageApp;
import com.kage.reader.MainActivity;
import com.kage.reader.sources.SourceInfo;
import com.kage.reader.sources.SourceStatus;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;

/**
 * Sources catalog: every source with a language drop-down, content-type chips, a search action and a
 * plus button that pins the source to search and updates (it turns into a tick once pinned).
 */
public final class SourceListScreen extends Screen {
    private static final String LANG_ALL = "*";      // every language
    private static final String LANG_VARIOUS = "";   // sources without a declared language

    private final List<SourceInfo> all = new ArrayList<>();
    private final List<SourceInfo> filtered = new ArrayList<>();
    private final Set<String> selectedTypes = new LinkedHashSet<>();
    private final List<String> typeOptions = new ArrayList<>();
    private String language = LANG_ALL;
    private String query = "";

    private BaseAdapter adapter;
    private LinearLayout filterRow;
    private TextView emptyView;
    private TextView titleView;
    private EditText searchInput;
    private LinearLayout bar;
    private boolean searching;

    public SourceListScreen(MainActivity activity) {
        super(activity);
    }

    @Override
    protected View build() {
        for (SourceInfo info : KageApp.get().registry().getInfos()) {
            if (KageApp.get().registry().statusOf(info.id) == SourceStatus.WORKING) all.add(info);
        }
        Collections.sort(all, new Comparator<SourceInfo>() {
            @Override
            public int compare(SourceInfo a, SourceInfo b) {
                return a.name.compareToIgnoreCase(b.name);
            }
        });
        TreeSet<String> types = new TreeSet<>();
        boolean hasEnglish = false;
        for (SourceInfo i : all) {
            if (!i.contentType.isEmpty()) types.add(i.contentType);
            if (i.language.equalsIgnoreCase("en")) hasEnglish = true;
        }
        for (String t : new String[]{"MANGA", "MANHWA", "MANHUA", "HENTAI", "COMICS"}) {
            if (types.remove(t)) typeOptions.add(t);
        }
        typeOptions.addAll(types);
        if (hasEnglish) language = "en";

        LinearLayout page = Ui.vertical(activity);
        bar = Ui.topBar(activity, "Sources catalog", new Runnable() {
            @Override
            public void run() {
                activity.pop();
            }
        });
        titleView = (TextView) bar.findViewWithTag("title");
        searchInput = new EditText(activity);
        searchInput.setHint("Search sources");
        searchInput.setHintTextColor(Ui.TEXT2);
        searchInput.setTextColor(Ui.TEXT);
        searchInput.setTextSize(17);
        searchInput.setSingleLine(true);
        searchInput.setBackground(null);
        searchInput.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        searchInput.setVisibility(View.GONE);
        searchInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override
            public void afterTextChanged(Editable s) {
                query = s.toString().trim().toLowerCase(Locale.ROOT);
                applyFilters();
            }
        });
        bar.addView(searchInput, 1, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        bar.addView(Ui.barIcon(activity, IconView.Kind.SEARCH, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                toggleSearch();
            }
        }));
        page.addView(bar);

        HorizontalScrollView scroller = new HorizontalScrollView(activity);
        scroller.setHorizontalScrollBarEnabled(false);
        filterRow = Ui.horizontal(activity);
        filterRow.setPadding(Ui.dp(activity, 12), Ui.dp(activity, 4), Ui.dp(activity, 12), Ui.dp(activity, 10));
        scroller.addView(filterRow);
        page.addView(scroller);

        FrameLayout body = new FrameLayout(activity);
        ListView list = new ListView(activity);
        list.setDivider(null);
        list.setSelector(android.R.color.transparent);
        list.setClipToPadding(false);
        list.setPadding(0, 0, 0, Ui.dp(activity, 16));
        adapter = new SourceAdapter();
        list.setAdapter(adapter);
        body.addView(list, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        emptyView = Ui.text(activity, "No sources found.", 15, Ui.TEXT2, false);
        emptyView.setGravity(Gravity.CENTER);
        body.addView(emptyView, Ui.center());
        emptyView.setVisibility(View.GONE);
        page.addView(body, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        buildFilters();
        applyFilters();
        return page;
    }

    // ------------------------------------------------------------------ search

    private void toggleSearch() {
        searching = !searching;
        InputMethodManager imm = (InputMethodManager) activity.getSystemService(Context.INPUT_METHOD_SERVICE);
        if (searching) {
            titleView.setVisibility(View.GONE);
            searchInput.setVisibility(View.VISIBLE);
            searchInput.requestFocus();
            if (imm != null) imm.showSoftInput(searchInput, InputMethodManager.SHOW_IMPLICIT);
        } else {
            searchInput.setText("");
            searchInput.setVisibility(View.GONE);
            titleView.setVisibility(View.VISIBLE);
            if (imm != null) imm.hideSoftInputFromWindow(searchInput.getWindowToken(), 0);
        }
    }

    // ----------------------------------------------------------------- filters

    private static String capitalise(String s, Locale loc) {
        return s.isEmpty() ? s : s.substring(0, 1).toUpperCase(loc) + s.substring(1);
    }

    private static String languageName(String code) {
        if (code == null || code.isEmpty()) return "Various languages";
        Locale loc = Locale.forLanguageTag(code);
        String n = loc.getDisplayLanguage(loc);
        return n == null || n.isEmpty() ? code.toUpperCase(Locale.ROOT) : capitalise(n, loc);
    }

    private static String typeName(String type) {
        String t = type.toLowerCase(Locale.ROOT).replace('_', ' ');
        return capitalise(t, Locale.ROOT);
    }

    private String languageLabel() {
        if (LANG_ALL.equals(language)) return "All languages";
        return languageName(language);
    }

    private void buildFilters() {
        filterRow.removeAllViews();
        TextView lang = Ui.chip(activity, languageLabel() + "  \u25BE", false, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showLanguageMenu(v);
            }
        });
        addFilter(lang);
        for (final String t : typeOptions) {
            addFilter(Ui.chip(activity, typeName(t), selectedTypes.contains(t), new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (!selectedTypes.remove(t)) selectedTypes.add(t);
                    buildFilters();
                    applyFilters();
                }
            }));
        }
    }

    private void addFilter(View chip) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.rightMargin = Ui.dp(activity, 8);
        filterRow.addView(chip, lp);
    }

    private void showLanguageMenu(View anchor) {
        final List<String> codes = new ArrayList<>();
        final List<String> labels = new ArrayList<>();
        codes.add(LANG_ALL);
        labels.add("All languages");
        codes.add(LANG_VARIOUS);
        labels.add("Various languages");
        TreeSet<String> present = new TreeSet<>();
        for (SourceInfo i : all) if (!i.language.isEmpty()) present.add(i.language.toLowerCase(Locale.ROOT));
        if (present.remove("en")) {
            codes.add("en");
            labels.add(languageName("en"));
        }
        for (String c : present) {
            codes.add(c);
            labels.add(languageName(c));
        }
        final ListPopupWindow popup = new ListPopupWindow(activity);
        popup.setAnchorView(anchor);
        popup.setModal(true);
        popup.setBackgroundDrawable(Ui.round(activity, Ui.PANEL_HI, 12));
        popup.setWidth(Ui.dp(activity, 260));
        popup.setHeight(Math.min(Ui.dp(activity, 480),
                activity.getResources().getDisplayMetrics().heightPixels * 6 / 10));
        popup.setAdapter(new BaseAdapter() {
            @Override public int getCount() { return labels.size(); }
            @Override public Object getItem(int i) { return labels.get(i); }
            @Override public long getItemId(int i) { return i; }
            @Override
            public View getView(int i, View convert, ViewGroup parent) {
                TextView t = convert instanceof TextView ? (TextView) convert
                        : Ui.text(activity, "", 16, Ui.TEXT, false);
                t.setText(labels.get(i));
                t.setPadding(Ui.dp(activity, 20), Ui.dp(activity, 14), Ui.dp(activity, 20), Ui.dp(activity, 14));
                return t;
            }
        });
        popup.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> p, View v, int position, long id) {
                language = codes.get(position);
                popup.dismiss();
                buildFilters();
                applyFilters();
            }
        });
        popup.show();
    }

    private void applyFilters() {
        filtered.clear();
        for (SourceInfo i : all) {
            if (!LANG_ALL.equals(language) && !i.language.equalsIgnoreCase(language)) continue;
            if (!selectedTypes.isEmpty() && !selectedTypes.contains(i.contentType)) continue;
            if (!query.isEmpty() && !i.name.toLowerCase(Locale.ROOT).contains(query)) continue;
            filtered.add(i);
        }
        adapter.notifyDataSetChanged();
        emptyView.setVisibility(filtered.isEmpty() ? View.VISIBLE : View.GONE);
    }

    // -------------------------------------------------------------------- rows

    private static final class Holder {
        TextView letter, name, sub;
        ImageView logo;
        GradientDrawable box;
        FrameLayout plusBox;
        IconView plus;
    }

    private final class SourceAdapter extends BaseAdapter {
        @Override public int getCount() { return filtered.size(); }
        @Override public Object getItem(int i) { return filtered.get(i); }
        @Override public long getItemId(int i) { return i; }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            Holder h;
            LinearLayout row;
            if (convertView == null) {
                h = new Holder();
                row = Ui.horizontal(activity);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setMinimumHeight(Ui.dp(activity, 76));
                row.setPadding(Ui.dp(activity, 16), Ui.dp(activity, 6), 0, Ui.dp(activity, 6));
                row.setBackground(Ui.interactive(activity, 0x00000000, 0));

                FrameLayout icon = new FrameLayout(activity);
                h.box = Ui.round(activity, Ui.PANEL_HI, 10);
                h.box.setStroke(Ui.dp(activity, 1), Ui.TEXT2);
                icon.setBackground(h.box);
                h.letter = Ui.text(activity, "", 24, Ui.ACCENT, true);
                h.letter.setGravity(Gravity.CENTER);
                icon.addView(h.letter, new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                h.logo = new ImageView(activity);
                h.logo.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
                h.logo.setPadding(Ui.dp(activity, 5), Ui.dp(activity, 5), Ui.dp(activity, 5), Ui.dp(activity, 5));
                icon.addView(h.logo, new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                row.addView(icon, new LinearLayout.LayoutParams(Ui.dp(activity, 48), Ui.dp(activity, 48)));

                LinearLayout text = Ui.vertical(activity);
                text.setPadding(Ui.dp(activity, 16), 0, Ui.dp(activity, 8), 0);
                h.name = Ui.text(activity, "", 17, Ui.TEXT, false);
                h.name.setSingleLine(true);
                h.name.setEllipsize(TextUtils.TruncateAt.END);
                h.sub = Ui.text(activity, "", 14, Ui.TEXT2, false);
                h.sub.setSingleLine(true);
                h.sub.setEllipsize(TextUtils.TruncateAt.END);
                h.sub.setPadding(0, Ui.dp(activity, 2), 0, 0);
                text.addView(h.name);
                text.addView(h.sub);
                row.addView(text, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));

                View divider = new View(activity);
                divider.setBackgroundColor(Ui.TEXT2);
                row.addView(divider, new LinearLayout.LayoutParams(Ui.dp(activity, 1), Ui.dp(activity, 40)));

                h.plusBox = new FrameLayout(activity);
                h.plusBox.setBackground(Ui.interactive(activity, 0x00000000, 0));
                h.plus = new IconView(activity, IconView.Kind.PLUS, Ui.TEXT);
                h.plusBox.addView(h.plus, new FrameLayout.LayoutParams(
                        Ui.dp(activity, 26), Ui.dp(activity, 26), Gravity.CENTER));
                row.addView(h.plusBox, new LinearLayout.LayoutParams(Ui.dp(activity, 72), Ui.dp(activity, 60)));
                row.setTag(h);
            } else {
                row = (LinearLayout) convertView;
                h = (Holder) row.getTag();
            }

            final SourceInfo info = filtered.get(position);
            final KageApp app = KageApp.get();
            String first = info.name.isEmpty() ? "?" : info.name.substring(0, 1).toUpperCase(Locale.ROOT);
            float hue = (info.name.hashCode() & 0x7fffffff) % 360;
            h.letter.setText(first);
            h.letter.setTextColor(Color.HSVToColor(new float[]{hue, 0.65f, 0.75f}));
            h.logo.setImageDrawable(null);
            boolean localLogoLoaded = false;
            if (info.logoAsset != null && !info.logoAsset.isEmpty()) {
                try (InputStream logoStream = activity.getAssets().open("logos/" + info.logoAsset)) {
                    android.graphics.Bitmap logoBitmap = BitmapFactory.decodeStream(logoStream);
                    if (logoBitmap != null) {
                        h.logo.setImageBitmap(logoBitmap);
                        localLogoLoaded = true;
                    }
                } catch (Exception ignored) { }
            }
            if (!localLogoLoaded && info.baseUrl != null && !info.baseUrl.isEmpty()) {
                app.images().loadLogo(h.logo, info.id, info.baseUrl);
            }
            h.name.setText(info.name);
            String type = info.contentType.isEmpty() ? "" : typeName(info.contentType);
            String lang = info.language.isEmpty() ? "" : languageName(info.language);
            h.sub.setText(type.isEmpty() ? lang : (lang.isEmpty() ? type : type + ", " + lang));
            row.setContentDescription(info.name);
            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    activity.push(new CatalogScreen(activity, info.id, null));
                }
            });

            boolean working = app.registry().statusOf(info.id) == SourceStatus.WORKING;
            h.plusBox.setVisibility(working ? View.VISIBLE : View.INVISIBLE);
            if (working) {
                boolean pinned = app.isEnabled(info.id);
                h.plus.setKind(pinned ? IconView.Kind.CHECK : IconView.Kind.PLUS);
                h.plusBox.setContentDescription((pinned ? "Remove " : "Add ") + info.name
                        + (pinned ? " from" : " to") + " search and updates");
                h.plusBox.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        boolean now = !app.isEnabled(info.id);
                        app.setEnabled(info.id, now);
                        Toast.makeText(activity, now ? info.name + " added to search and updates"
                                : info.name + " removed from search and updates", Toast.LENGTH_SHORT).show();
                        adapter.notifyDataSetChanged();
                    }
                });
            } else {
                h.plusBox.setOnClickListener(null);
            }
            return row;
        }
    }
}
