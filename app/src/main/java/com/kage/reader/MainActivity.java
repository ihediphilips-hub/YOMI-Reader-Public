package com.kage.reader;

import android.app.Activity;
import android.content.Intent;
import android.content.res.Configuration;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.kage.reader.sources.MangaEntry;
import com.kage.reader.ui.AppearanceScreen;
import com.kage.reader.ui.DetailsScreen;
import com.kage.reader.ui.BrowseScreen;
import com.kage.reader.ui.FavouritesScreen;
import com.kage.reader.ui.FeedScreen;
import com.kage.reader.ui.GearIconView;
import com.kage.reader.ui.HistoryScreen;
import com.kage.reader.ui.IconView;
import com.kage.reader.ui.SettingsHomeScreen;
import com.kage.reader.ui.Screen;
import com.kage.reader.ui.SettingsScreen;
import com.kage.reader.ui.Ui;
import com.kage.reader.core.Prefs;
import com.kage.reader.core.UpdateChecker;

import java.util.ArrayList;

/** Single-activity shell: five tabs (Library, Updates, History, Browse, Settings) plus a back stack of pushed screens. */
public class MainActivity extends Activity {
    private static final String[] TAB_NAMES = {"Library", "Updates", "History", "Browse", "Settings"};
    private static final IconView.Kind[] TAB_ICONS = {
            IconView.Kind.LIBRARY, IconView.Kind.UPDATES, IconView.Kind.HISTORY,
            IconView.Kind.COMPASS, IconView.Kind.SETTINGS}; // slot 4 is drawn by GearIconView

    /** Set before recreate() so the Settings screen reopens after a theme change. */
    private static boolean reopenSettings = false;

    private final ArrayList<Screen> stack = new ArrayList<>();
    private FrameLayout content;
    private LinearLayout nav;
    private int currentTab = 0;
    private LinearLayout rootView;
    private long lastBackPress = 0;
    private View updatesDot;
    private final android.os.Handler timer = new android.os.Handler(android.os.Looper.getMainLooper());
    private final UpdateChecker.Listener updatesListener = new UpdateChecker.Listener() {
        @Override
        public void onUpdatesChanged() {
            refreshUpdatesDot();
        }
    };
    private final Runnable periodicCheck = new Runnable() {
        @Override
        public void run() {
            UpdateChecker.get().check(false);
            timer.postDelayed(this, UpdateChecker.AUTO_INTERVAL_MS);
        }
    };
    private int insetL, insetT, insetR, insetB, navBarB;
    private View navDivider;

    private java.util.function.Consumer<String> folderResult;
    /** The system folder picker can select an existing folder or create one with its New folder action. */
    public void chooseDownloadFolder(java.util.function.Consumer<String> done) {
        folderResult=done;
        Intent pick=new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
        pick.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION | Intent.FLAG_GRANT_PREFIX_URI_PERMISSION);
        try { startActivityForResult(pick,806); }
        catch(android.content.ActivityNotFoundException e) {folderResult=null;Ui.message(this,"Download folder","No system folder picker is available.");}
    }
    @Override protected void onActivityResult(int request,int result,Intent data) {
        super.onActivityResult(request,result,data);
        if(request!=806)return;
        java.util.function.Consumer<String> callback=folderResult;folderResult=null;
        if(result!=RESULT_OK || data==null || data.getData()==null)return;
        android.net.Uri tree=data.getData();
        try {
            int grants=data.getFlags() & (Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
            if((grants & Intent.FLAG_GRANT_WRITE_URI_PERMISSION)==0)throw new SecurityException("Folder is read-only");
            if((grants & Intent.FLAG_GRANT_READ_URI_PERMISSION)==0)throw new SecurityException("Folder cannot be read");
            getContentResolver().takePersistableUriPermission(tree,Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
            KageApp.get().prefs().setDownloadTree(tree.toString());
            if(callback!=null)callback.accept(tree.toString());
        }catch(SecurityException e){Ui.message(this,"Download folder","Cannot keep access to this folder. Choose another writable folder.");}
    }
    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);setIntent(intent);
        if(intent.getBooleanExtra("open_downloads",false)){showTab(4);push(new com.kage.reader.ui.DownloadsScreen(this));}
    }
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Ui.applyTheme(this);

        LinearLayout root = new LinearLayout(this);
        rootView = root;
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.BG);

        content = new FrameLayout(this);
        root.addView(content, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        nav = new LinearLayout(this);
        nav.setOrientation(LinearLayout.HORIZONTAL);
        nav.setBackgroundColor(Ui.NAV);
        nav.setElevation(Ui.dp(this, 8));
        navDivider = Ui.navDivider(this);
        root.addView(navDivider, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, Ui.dp(this, 1))));
        root.addView(nav, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        setContentView(root);
        // Install the window decor before touching its system-bar controller.
        Ui.styleSystemBars(this);
        Ui.enableEdgeToEdge(this);
        installInsets(root);

        // The first-run pages were removed on request: the app opens straight on the start tab.
        KageApp.get().prefs().setOnboardingDone(true);
        if (reopenSettings) {
            reopenSettings = false;
            showTab(4);
            push(new AppearanceScreen(this));
        } else {
            showTab(KageApp.get().prefs().startTab());
        }
        if(getIntent().getBooleanExtra("open_downloads",false)) {showTab(4);push(new com.kage.reader.ui.DownloadsScreen(this));}
    }

    /**
     * Like Ui.applySystemInsets, but the bottom navigation bar runs all the way down to the phone edge:
     * the system gesture-bar inset becomes padding inside the nav bar instead of an empty strip below it.
     */
    private void installInsets(final View root) {
        root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override
            public android.view.WindowInsets onApplyWindowInsets(View v, android.view.WindowInsets insets) {
                if (android.os.Build.VERSION.SDK_INT >= 30) {
                    android.graphics.Insets all = insets.getInsets(android.view.WindowInsets.Type.systemBars()
                            | android.view.WindowInsets.Type.displayCutout() | android.view.WindowInsets.Type.ime());
                    android.graphics.Insets bars = insets.getInsets(android.view.WindowInsets.Type.systemBars()
                            | android.view.WindowInsets.Type.displayCutout());
                    insetL = all.left;
                    insetT = all.top;
                    insetR = all.right;
                    insetB = all.bottom;
                    navBarB = bars.bottom;
                } else {
                    insetL = insets.getSystemWindowInsetLeft();
                    insetT = insets.getSystemWindowInsetTop();
                    insetR = insets.getSystemWindowInsetRight();
                    insetB = insets.getSystemWindowInsetBottom();
                    navBarB = insets.getStableInsetBottom();
                }
                refreshInsets();
                return insets;
            }
        });
        root.requestApplyInsets();
    }

    private void refreshInsets() {
        if (rootView == null || nav == null) return;
        Screen current = stack.isEmpty() ? null : top();
        boolean behind = current != null && !current.isTab() && current.drawsBehindSystemBars();
        if (nav.getVisibility() == View.VISIBLE) {
            // nav bar absorbs the gesture-bar inset; only extra space (keyboard) pads the root
            rootView.setPadding(insetL, insetT, insetR, Math.max(0, insetB - navBarB));
            nav.setPadding(0, 0, 0, Math.min(navBarB, insetB));
        } else if (behind) {
            // the page paints under the status bar and runs to the bottom edge; only the keyboard pads the root
            rootView.setPadding(insetL, 0, insetR, Math.max(0, insetB - navBarB));
            nav.setPadding(0, 0, 0, 0);
            current.onSystemInsets(insetT, Math.min(navBarB, insetB));
        } else {
            rootView.setPadding(insetL, insetT, insetR, insetB);
            nav.setPadding(0, 0, 0, 0);
        }
    }

    /** Rebuilds the whole UI with the saved theme (the activity is recreated). */
    public void applyThemeChange() {
        reopenSettings = true;
        recreate();
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        // uiMode is handled here (not by a restart), so follow the system light/dark switch by hand
        if (KageApp.get().prefs().themeMode() == Prefs.THEME_SYSTEM) {
            boolean nowDark = (newConfig.uiMode & Configuration.UI_MODE_NIGHT_MASK)
                    == Configuration.UI_MODE_NIGHT_YES;
            if (nowDark != Ui.isDark()) {
                reopenSettings = stack.size() > 1 && top() instanceof AppearanceScreen;
                recreate();
            }
        }
    }

    // ------------------------------------------------------------ navigation

    private Screen createTab(int index) {
        switch (index) {
            case 0: return new FavouritesScreen(this);
            case 1: return new FeedScreen(this);
            case 2: return new HistoryScreen(this);
            case 3: return new BrowseScreen(this);
            default: return new SettingsHomeScreen(this);
        }
    }

    public void showTab(int index) {
        currentTab = index;
        for (Screen s : stack) s.onDestroy();
        stack.clear();
        stack.add(createTab(index));
        render();
    }

    public void push(Screen screen) {
        stack.add(screen);
        render();
    }

    public void revealSetting(String title) {
        if(stack.isEmpty())return;
        View page=top().getView();
        page.post(()->{
            View match=findSetting(page,title);
            if(match!=null){android.graphics.Rect rect=new android.graphics.Rect(0,0,match.getWidth(),match.getHeight());match.requestRectangleOnScreen(rect,false);match.sendAccessibilityEvent(android.view.accessibility.AccessibilityEvent.TYPE_VIEW_FOCUSED);}
        });
    }
    private View findSetting(View root,String title) {
        if(root instanceof TextView && title.contentEquals(((TextView)root).getText()))return root;
        if(root instanceof ViewGroup){ViewGroup group=(ViewGroup)root;for(int i=0;i<group.getChildCount();i++){View found=findSetting(group.getChildAt(i),title);if(found!=null)return found;}}
        return null;
    }
    public void pop() {
        if (stack.size() <= 1) {
            finish();
            return;
        }
        stack.remove(stack.size() - 1).onDestroy();
        render();
        top().onResume();
    }

    private Screen top() {
        return stack.get(stack.size() - 1);
    }

    @Override
    public void onBackPressed() {
        if (stack.size() > 1) {
            pop();
        } else if (top().isTab() && currentTab != 0) {
            showTab(0);
        } else if (KageApp.get().prefs().exitConfirm()
                && android.os.SystemClock.elapsedRealtime() - lastBackPress > 2000) {
            lastBackPress = android.os.SystemClock.elapsedRealtime();
            android.widget.Toast.makeText(this, "Press Back again to exit", android.widget.Toast.LENGTH_SHORT).show();
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        // the reader switches the palette to dark while it is open; restore the app theme
        Ui.applyTheme(this);
        if (!stack.isEmpty()) top().onResume();
        // look for new chapters of favourites while the app is open, and keep the Updates dot current
        UpdateChecker.get().addListener(updatesListener);
        refreshUpdatesDot();
        timer.removeCallbacks(periodicCheck);
        timer.post(periodicCheck);
        // The opening animation steps aside as soon as this screen is really on screen.
        SplashActivity.shellReady();
    }

    @Override
    protected void onPause() {
        timer.removeCallbacks(periodicCheck);
        UpdateChecker.get().removeListener(updatesListener);
        super.onPause();
    }

    private void refreshUpdatesDot() {
        if (updatesDot != null) {
            updatesDot.setVisibility(showUpdatesDot() ? View.VISIBLE : View.GONE);
        }
    }

    private boolean showUpdatesDot() {
        return KageApp.get().prefs().updatesDot() && UpdateChecker.get().hasUpdates();
    }

    @Override
    protected void onDestroy() {
        for (Screen s : stack) s.onDestroy();
        super.onDestroy();
    }

    private static void detach(View v) {
        if (v.getParent() instanceof ViewGroup) ((ViewGroup) v.getParent()).removeView(v);
    }

    private void render() {
        content.removeAllViews();
        Screen screen = top();
        View body = screen.getView();
        detach(body);
        if (screen.isTab()) {
            LinearLayout page = new LinearLayout(this);
            page.setOrientation(LinearLayout.VERTICAL);
            View header = screen.header();
            if (header != null) page.addView(header);
            page.addView(body, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
            content.addView(page, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            buildNav();
            nav.setVisibility(View.VISIBLE);
            navDivider.setVisibility(View.VISIBLE);
        } else {
            content.addView(body, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            nav.setVisibility(View.GONE);
            navDivider.setVisibility(View.GONE);
        }
        refreshInsets();
    }

    private void buildNav() {
        nav.removeAllViews();
        nav.setBackgroundColor(Ui.NAV);
        nav.setElevation(Ui.dp(this, 8));
        if (navDivider != null) navDivider.setBackgroundColor(Ui.DIVIDER);
        for (int i = 0; i < TAB_NAMES.length; i++) {
            final int index = i;
            boolean selected = i == currentTab;
            LinearLayout item = new LinearLayout(this);
            item.setOrientation(LinearLayout.VERTICAL);
            item.setGravity(Gravity.CENTER_HORIZONTAL);
            item.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
            final boolean labels = KageApp.get().prefs().navLabels();
            item.setMinimumHeight(Ui.dp(this, labels ? 72 : 60));
            if (!labels) item.setGravity(Gravity.CENTER);
            item.setSelected(selected);
            item.setContentDescription(TAB_NAMES[i] + (selected ? ", selected" : ""));
            item.setBackground(Ui.interactive(this, 0x00000000, 16));

            LinearLayout pill = new LinearLayout(this);
            pill.setGravity(Gravity.CENTER);
            if (selected) pill.setBackground(Ui.round(this, Ui.PILL, 16));
            int iconColor = selected ? Ui.PILL_TEXT : Ui.TEXT2;
            View tabIcon = i == 4 ? new GearIconView(this, iconColor) : new IconView(this, TAB_ICONS[i], iconColor);
            pill.addView(tabIcon, new LinearLayout.LayoutParams(Ui.dp(this, 24), Ui.dp(this, 24)));
            if (i == 1) {
                FrameLayout holder = new FrameLayout(this);
                holder.addView(pill, new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                View dot = new View(this);
                android.graphics.drawable.GradientDrawable dotShape = new android.graphics.drawable.GradientDrawable();
                dotShape.setShape(android.graphics.drawable.GradientDrawable.OVAL);
                dotShape.setColor(0xFFE53935);
                dotShape.setStroke(Ui.dp(this, 2), Ui.NAV);
                dot.setBackground(dotShape);
                dot.setContentDescription("New chapters available");
                FrameLayout.LayoutParams dlp = new FrameLayout.LayoutParams(
                        Ui.dp(this, 12), Ui.dp(this, 12), Gravity.TOP | Gravity.END);
                dlp.setMargins(0, Ui.dp(this, 1), Ui.dp(this, 8), 0);
                holder.addView(dot, dlp);
                updatesDot = dot;
                dot.setVisibility(showUpdatesDot() ? View.VISIBLE : View.GONE);
                item.addView(holder, new LinearLayout.LayoutParams(Ui.dp(this, 56), Ui.dp(this, 32)));
            } else {
                item.addView(pill, new LinearLayout.LayoutParams(Ui.dp(this, 56), Ui.dp(this, 32)));
            }

            TextView label = Ui.text(this, TAB_NAMES[i], 11.5f, selected ? Ui.TEXT : Ui.TEXT2, selected);
            label.setGravity(Gravity.CENTER);
            label.setSingleLine(true);
            label.setEllipsize(android.text.TextUtils.TruncateAt.END);
            label.setPadding(0, Ui.dp(this, 4), 0, 0);
            if (labels) item.addView(label);

            item.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (index != currentTab) showTab(index);
                }
            });
            nav.addView(item, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        }
    }

    /** Opens source search (the Browse tab's search). */
    public void openSearch() {
        openSearch(com.kage.reader.ui.SearchScreen.Mode.BROWSE);
    }

    /** Opens the search screen for one tab: Library, History, Updates or Browse. */
    public void openSearch(com.kage.reader.ui.SearchScreen.Mode mode) {
        push(new com.kage.reader.ui.SearchScreen(this, mode));
    }

    // ----------------------------------------------------------- shortcuts

    public void openDetails(MangaEntry entry) {
        UpdateChecker.get().markSeen(entry.sourceId, entry.id);
        push(new DetailsScreen(this, entry));
    }

    public void openReader(MangaEntry entry, String chapterId, int startPage) {
        Intent i = new Intent(this, ReaderActivity.class);
        i.putExtra(ReaderActivity.EXTRA_SOURCE_ID, entry.sourceId);
        i.putExtra(ReaderActivity.EXTRA_MANGA_ID, entry.id);
        i.putExtra(ReaderActivity.EXTRA_TITLE, entry.title);
        i.putExtra(ReaderActivity.EXTRA_COVER, entry.coverUrl);
        i.putExtra(ReaderActivity.EXTRA_CHAPTER_ID, chapterId);
        i.putExtra(ReaderActivity.EXTRA_START_PAGE, startPage);
        startActivity(i);
    }
}
