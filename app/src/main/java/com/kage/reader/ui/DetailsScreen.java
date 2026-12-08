package com.kage.reader.ui;

import android.animation.ValueAnimator;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.text.Editable;
import android.text.Html;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.PopupWindow;
import android.widget.ScrollView;
import android.widget.TextView;

import com.kage.reader.KageApp;
import com.kage.reader.MainActivity;
import com.kage.reader.core.Async;
import com.kage.reader.core.Format;
import com.kage.reader.core.MangaExtras;
import com.kage.reader.core.ReaderSession;
import com.kage.reader.core.Records;
import com.kage.reader.database.BookmarkRecord;
import com.kage.reader.database.HistoryRecord;
import com.kage.reader.database.KageDatabase;
import com.kage.reader.sources.CancellationToken;
import com.kage.reader.sources.Capability;
import com.kage.reader.sources.ChapterEntry;
import com.kage.reader.sources.ChapterOrder;
import com.kage.reader.sources.MangaDetails;
import com.kage.reader.sources.MangaEntry;
import com.kage.reader.sources.MangaSource;
import com.kage.reader.sources.MangaStatus;
import com.kage.reader.sources.SourceException;
import com.kage.reader.sources.SourceInfo;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Manga details. A blurred-cover header with the title, favourite control, personal rating and an
 * info card sits above a draggable bottom sheet holding the Chapters, Pages and Bookmarks tabs and
 * the Read / Continue button. Opening this page never adds anything to History or Favourites; both
 * happen only through explicit actions (favouriting, marking chapters) or real reading.
 */
public final class DetailsScreen extends Screen {
    private static final int SHEET_PEEK = 0;
    private static final int SHEET_HALF = 1;
    private static final int SHEET_FULL = 2;
    private static final int TAB_CHAPTERS = 0;
    private static final int TAB_PAGES = 1;
    private static final int TAB_BOOKMARKS = 2;
    private static final long NEW_WINDOW_MS = 7L * 24L * 60L * 60L * 1000L;
    private static final int TOP_BAR_DP = 52;
    private static final int HANDLE_DP = 24;
    private static final int TOOLBAR_DP = 44;
    private static final int SHEET_BOTTOM_DP = 10;

    private final MangaEntry entry;
    private MangaSource source;
    private MangaDetails details;
    private final List<ChapterEntry> chapters = new ArrayList<>();
    private final List<ChapterEntry> shown = new ArrayList<>();
    private boolean chaptersLoaded = false;
    private final CancellationToken token = new CancellationToken().allowInteractiveVerification();

    private MangaExtras extras;
    private String extrasKey;
    private long localId = -1;
    private boolean favourite = false;
    private HistoryRecord lastRead;
    private Set<String> completed = new HashSet<>();

    private boolean unreadOnly = false;
    private boolean reversed = false;
    private String chapterQuery = "";
    private boolean descExpanded = false;

    // chrome
    private FrameLayout root;
    private ImageView backdrop;
    private LinearLayout topBar;
    private TextView barTitle;
    private ScrollView scroll;

    // header
    private ImageView cover;
    private TextView titleView;
    private LinearLayout favMain;
    private IconView favIcon;
    private TextView favLabel;
    private LinearLayout favRow;
    private LinearLayout ratingChip;
    private TextView ratingChipText;
    private View noteChip;
    private LinearLayout headerBox;
    private View backdropScrim;
    private int insetTop = 0;
    private int insetBottom = 0;
    private TextView detailsNote;
    private final List<IconView> starViews = new ArrayList<>();

    // info card
    private LinearLayout infoCard;
    private Row rowAlt, rowAuthor, rowArtist, rowRelease, rowLanguage, rowState, rowChapters, rowUpdated, rowLastRead, rowMine;
    private LinearLayout ratingRow;
    private ImageView sourceLogo;
    private TextView sourceValue;
    private LinearLayout progressRow;
    private LinearLayout progressTrack;
    private View progressFill;
    private TextView progressText;

    // description / genres / note
    private TextView descView;
    private TextView moreView;
    private LinearLayout descHeader;
    private FlowLayout genreFlow;
    private LinearLayout noteCard;
    private TextView noteText;

    // sheet
    private LinearLayout sheet;
    private GradientDrawable sheetBg;
    private FrameLayout handleRow;
    private int sheetState = SHEET_PEEK;
    private ValueAnimator sheetAnimator;
    private int tab = TAB_CHAPTERS;
    private final IconView[] tabIcons = new IconView[3];
    private final View[] tabBoxes = new View[3];
    private TextView readButton;
    private IconView readArrow;
    private LinearLayout readArrowBox;
    private FrameLayout paneHost;

    // chapters pane
    private LinearLayout chaptersPane;
    private TextView chapterCount;
    private TextView unreadChip;
    private EditText chapterSearch;
    private LinearLayout chapterStatus;
    private ListView chapterList;
    private BaseAdapter chapterAdapter;

    // pages pane
    private LinearLayout pagesPane;
    private TextView pagesChapterLabel;
    private LinearLayout pagesStatus;
    private GridView pagesGrid;
    private BaseAdapter pagesAdapter;
    private final List<String> pageUrls = new ArrayList<>();
    private String pagesChapterId;
    private String pagesChapterName = "";
    private CancellationToken pagesToken;

    // bookmarks pane
    private LinearLayout bookmarksPane;
    private ListView bookmarkList;
    private View bookmarkEmpty;
    private BaseAdapter bookmarkAdapter;
    private final List<BookmarkRecord> bookmarks = new ArrayList<>();

    public DetailsScreen(MainActivity activity, MangaEntry entry) {
        super(activity);
        this.entry = entry;
    }

    // ================================================================ build

    @Override
    protected View build() {
        source = KageApp.get().registry().getConnector(entry.sourceId);
        extras = new MangaExtras(activity);
        extrasKey = MangaExtras.key(entry.sourceId, entry.id);

        root = new FrameLayout(activity);
        root.setBackgroundColor(Ui.BG);
        buildBackdrop();
        buildBody();
        buildTopBar();
        buildSheet();
        applyInsets();

        root.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
            @Override
            public void onLayoutChange(View v, int l, int t, int r, int b, int ol, int ot, int or, int ob) {
                if (b - t != ob - ot && (sheetAnimator == null || !sheetAnimator.isRunning())) {
                    setSheetHeight(heightForState(sheetState));
                }
            }
        });
        updateAll();
        loadLocalState();
        loadRemote();
        return root;
    }

    @Override
    public boolean drawsBehindSystemBars() {
        return true;
    }

    @Override
    public void onSystemInsets(int top, int bottom) {
        if (top == insetTop && bottom == insetBottom) return;
        insetTop = top;
        insetBottom = bottom;
        if (root != null) applyInsets();
    }

    /** Re-applies the status/gesture bar sizes to every piece of chrome that has to clear them. */
    private void applyInsets() {
        int backdropH = dp(360) + insetTop;
        resize(backdrop, backdropH);
        resize(backdropScrim, backdropH);
        resize(topBar, dp(TOP_BAR_DP) + insetTop);
        topBar.setPadding(dp(4), insetTop, dp(4), 0);
        headerBox.setPadding(dp(16), insetTop + dp(TOP_BAR_DP + 6), dp(16), dp(HANDLE_DP + TOOLBAR_DP + SHEET_BOTTOM_DP + 40) + insetBottom);
        sheet.setPadding(0, 0, 0, insetBottom);
        setSheetHeight(heightForState(sheetState));
    }

    private static void resize(View v, int height) {
        ViewGroup.LayoutParams lp = v.getLayoutParams();
        if (lp != null && lp.height != height) {
            lp.height = height;
            v.setLayoutParams(lp);
        }
    }

    @Override
    public void onDestroy() {
        token.cancel();
        if (pagesToken != null) pagesToken.cancel();
        if (sheetAnimator != null) sheetAnimator.cancel();
        super.onDestroy();
    }

    @Override
    public void onResume() {
        if (titleView != null) {
            loadLocalState();
            loadBookmarks();
            updateAll();
        }
    }

    private int dp(float v) {
        return Ui.dp(activity, v);
    }

    // ------------------------------------------------------------- backdrop

    private void buildBackdrop() {
        backdrop = new ImageView(activity);
        backdrop.setScaleType(ImageView.ScaleType.CENTER_CROP);
        backdrop.setAlpha(0.9f);
        root.addView(backdrop, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(360), Gravity.TOP));

        // The tint runs from the very top of the screen (behind the status bar) down into the page colour.
        backdropScrim = new View(activity);
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{withAlpha(Ui.BG, 0x40), withAlpha(Ui.BG, 0xB8), Ui.BG});
        backdropScrim.setBackground(g);
        root.addView(backdropScrim, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(360), Gravity.TOP));
    }

    /** A tiny copy of the cover, stretched to fill the header, reads as a soft blur on every Android version. */
    private void applyBackdrop(Bitmap source) {
        if (source == null || backdrop == null) return;
        try {
            int w = Math.max(6, source.getWidth() / 28);
            int h = Math.max(8, source.getHeight() / 28);
            backdrop.setImageBitmap(Bitmap.createScaledBitmap(source, w, h, true));
        } catch (RuntimeException ignored) {
            // A decoded bitmap that cannot be scaled just leaves the plain background.
        }
    }

    private static int withAlpha(int color, int alpha) {
        return (color & 0x00FFFFFF) | (alpha << 24);
    }

    // -------------------------------------------------------------- top bar

    private void buildTopBar() {
        topBar = Ui.horizontal(activity);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setPadding(dp(4), insetTop, dp(4), 0);
        topBar.setBackgroundColor(withAlpha(Ui.BG, 0));

        topBar.addView(barIcon(IconView.Kind.BACK, "Back", v -> activity.pop()));
        barTitle = Ui.text(activity, entry.title, 17, Ui.TEXT, true);
        barTitle.setSingleLine(true);
        barTitle.setEllipsize(TextUtils.TruncateAt.END);
        barTitle.setAlpha(0f);
        barTitle.setPadding(dp(4), 0, dp(8), 0);
        topBar.addView(barTitle, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        topBar.addView(barIcon(IconView.Kind.SHARE, "Share", v -> shareManga()));
        topBar.addView(barIcon(IconView.Kind.DOWNLOAD, "Download", v -> showDownloadDialog()));
        final IconView more = barIcon(IconView.Kind.MORE, "More options", null);
        more.setOnClickListener(v -> showOverflowMenu(more));
        topBar.addView(more);
        root.addView(topBar, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(TOP_BAR_DP) + insetTop, Gravity.TOP));
    }

    private IconView barIcon(IconView.Kind kind, String description, View.OnClickListener l) {
        IconView icon = new IconView(activity, kind, Ui.TEXT);
        icon.setPadding(dp(12), dp(12), dp(12), dp(12));
        icon.setBackground(Ui.interactive(activity, 0x00000000, 24));
        icon.setContentDescription(description);
        if (l != null) icon.setOnClickListener(l);
        icon.setLayoutParams(new LinearLayout.LayoutParams(dp(48), dp(48)));
        return icon;
    }

    // ----------------------------------------------------------------- body

    private void buildBody() {
        scroll = new ScrollView(activity);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        LinearLayout box = Ui.vertical(activity);
        headerBox = box;
        box.setPadding(dp(16), insetTop + dp(TOP_BAR_DP + 6), dp(16), dp(150));

        // --- cover + title column
        LinearLayout top = Ui.horizontal(activity);
        cover = new ImageView(activity);
        cover.setScaleType(ImageView.ScaleType.CENTER_CROP);
        cover.setBackground(Ui.round(activity, Ui.PANEL, Ui.COVER_RADIUS_DP + 4));
        cover.setClipToOutline(true);
        cover.setContentDescription("Cover: " + entry.title);
        cover.setElevation(dp(4));
        top.addView(cover, new LinearLayout.LayoutParams(dp(108), dp(152)));

        LinearLayout info = Ui.vertical(activity);
        info.setPadding(dp(16), dp(4), 0, 0);
        titleView = Ui.text(activity, entry.title, 20, Ui.TEXT, true);
        titleView.setMaxLines(3);
        titleView.setEllipsize(TextUtils.TruncateAt.END);
        info.addView(titleView);

        View fav = buildFavouriteControl();
        LinearLayout.LayoutParams favLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(36));
        favLp.topMargin = dp(12);
        info.addView(fav, favLp);

        LinearLayout chips = Ui.horizontal(activity);
        chips.setGravity(Gravity.CENTER_VERTICAL);
        chips.addView(buildRatingChip());
        chips.addView(buildNoteChip());
        LinearLayout.LayoutParams chipsLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        chipsLp.topMargin = dp(8);
        info.addView(chips, chipsLp);
        top.addView(info, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        box.addView(top);

        detailsNote = Ui.text(activity, "", 13, Ui.ERROR, false);
        detailsNote.setPadding(0, dp(12), 0, 0);
        detailsNote.setVisibility(View.GONE);
        box.addView(detailsNote);

        // --- info card
        infoCard = Ui.vertical(activity);
        infoCard.setBackground(Ui.round(activity, Ui.PANEL, 20));
        infoCard.setPadding(dp(18), dp(10), dp(18), dp(10));
        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardLp.topMargin = dp(20);
        box.addView(infoCard, cardLp);
        buildInfoCard();

        // --- my note (only visible when a note exists)
        noteCard = Ui.vertical(activity);
        noteCard.setBackground(Ui.round(activity, Ui.PANEL, 14));
        noteCard.setPadding(dp(16), dp(12), dp(16), dp(12));
        TextView noteHead = Ui.text(activity, "My note", 12, Ui.ACCENT, true);
        noteCard.addView(noteHead);
        noteText = Ui.text(activity, "", 14, Ui.TEXT, false);
        noteText.setPadding(0, dp(4), 0, 0);
        noteCard.addView(noteText);
        noteCard.setOnClickListener(v -> showNoteDialog());
        noteCard.setVisibility(View.GONE);
        LinearLayout.LayoutParams noteLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        noteLp.topMargin = dp(12);
        box.addView(noteCard, noteLp);

        // --- description
        descHeader = Ui.horizontal(activity);
        descHeader.setGravity(Gravity.CENTER_VERTICAL);
        TextView descLabel = Ui.text(activity, "Description", 15, Ui.TEXT, true);
        descHeader.addView(descLabel, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        moreView = Ui.text(activity, "More", 14, Ui.ACCENT, true);
        moreView.setPadding(dp(8), dp(8), 0, dp(8));
        moreView.setOnClickListener(v -> toggleDescription());
        descHeader.addView(moreView);
        LinearLayout.LayoutParams descHeadLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        descHeadLp.topMargin = dp(18);
        box.addView(descHeader, descHeadLp);

        descExpanded = !KageApp.get().prefs().collapseDescription();
        descView = Ui.text(activity, "", 14, Ui.TEXT, false);
        descView.setLineSpacing(0f, 1.15f);
        descView.setTextColor(Ui.TEXT);
        descView.setEllipsize(TextUtils.TruncateAt.END);
        descView.setOnClickListener(v -> toggleDescription());
        box.addView(descView);

        // --- genres
        genreFlow = new FlowLayout(activity, dp(8), dp(8));
        LinearLayout.LayoutParams flowLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        flowLp.topMargin = dp(16);
        box.addView(genreFlow, flowLp);

        scroll.addView(box, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        scroll.setOnScrollChangeListener(new View.OnScrollChangeListener() {
            @Override
            public void onScrollChange(View v, int scrollX, int scrollY, int oldX, int oldY) {
                float p = Math.max(0f, Math.min(1f, (scrollY - dp(90)) / (float) dp(80)));
                topBar.setBackgroundColor(withAlpha(Ui.BG, Math.round(255 * Math.max(p, scrollY > 0 ? 0.35f : 0f))));
                barTitle.setAlpha(p);
            }
        });
        root.addView(scroll, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private String sourceName() {
        if (source != null) return source.getInfo().name;
        SourceInfo info = KageApp.get().registry().getInfo(entry.sourceId);
        return info != null ? info.name : entry.sourceId;
    }

    // ----------------------------------------------------- favourite control

    private View buildFavouriteControl() {
        favRow = Ui.horizontal(activity);
        favRow.setGravity(Gravity.CENTER_VERTICAL);

        favMain = Ui.horizontal(activity);
        favMain.setGravity(Gravity.CENTER_VERTICAL);
        favMain.setPadding(dp(14), 0, dp(6), 0);
        favIcon = new IconView(activity, IconView.Kind.HEART, Ui.ACCENT);
        favMain.addView(favIcon, new LinearLayout.LayoutParams(dp(18), dp(18)));
        favLabel = Ui.text(activity, "Favourite", 13.5f, Ui.ACCENT, true);
        favLabel.setPadding(dp(8), 0, 0, 0);
        favMain.addView(favLabel);
        favMain.setContentDescription("Toggle manga in favourites");
        favMain.setOnClickListener(v -> toggleFavourite());
        favRow.addView(favMain, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout arrowBox = Ui.horizontal(activity);
        arrowBox.setGravity(Gravity.CENTER);
        arrowBox.setPadding(dp(4), 0, dp(10), 0);
        IconView arrow = new IconView(activity, IconView.Kind.CHEVRON_DOWN, Ui.ACCENT);
        arrowBox.addView(arrow, new LinearLayout.LayoutParams(dp(18), dp(18)));
        arrowBox.setContentDescription("Lists and read later");
        arrowBox.setOnClickListener(v -> showListsDialog());
        favRow.addView(arrowBox, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT));
        return favRow;
    }

    /** The source's own rating (for example 4.4); hidden when the source does not publish one. */
    private View buildRatingChip() {
        ratingChip = Ui.horizontal(activity);
        ratingChip.setGravity(Gravity.CENTER_VERTICAL);
        ratingChip.setPadding(dp(11), 0, dp(14), 0);
        ratingChip.setBackground(Ui.interactive(activity, Ui.PILL, 16));
        IconView star = new IconView(activity, IconView.Kind.STAR_FILLED, Ui.PILL_TEXT);
        ratingChip.addView(star, new LinearLayout.LayoutParams(dp(15), dp(15)));
        ratingChipText = Ui.text(activity, "", 13, Ui.PILL_TEXT, true);
        ratingChipText.setPadding(dp(6), 0, 0, 0);
        ratingChip.addView(ratingChipText);
        ratingChip.setOnClickListener(v -> Ui.message(activity, "Rating",
                ratingChipText.getText() + " out of 5, as published by " + sourceName() + "."));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(32));
        lp.rightMargin = dp(8);
        ratingChip.setLayoutParams(lp);
        ratingChip.setVisibility(View.GONE);
        return ratingChip;
    }

    private View buildNoteChip() {
        FrameLayout chip = new FrameLayout(activity);
        chip.setBackground(Ui.interactive(activity, Ui.PANEL_HI, 16));
        IconView icon = new IconView(activity, IconView.Kind.EDIT, Ui.TEXT);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(dp(16), dp(16), Gravity.CENTER);
        chip.addView(icon, lp);
        chip.setContentDescription("Add a private note");
        chip.setOnClickListener(v -> showNoteDialog());
        chip.setLayoutParams(new LinearLayout.LayoutParams(dp(32), dp(32)));
        noteChip = chip;
        return chip;
    }

    // ------------------------------------------------------------ info card

    private static final class Row {
        final LinearLayout box;
        final TextView value;

        Row(LinearLayout box, TextView value) {
            this.box = box;
            this.value = value;
        }

        void set(String text) {
            value.setText(text == null ? "" : text);
            box.setVisibility(text == null || text.isEmpty() ? View.GONE : View.VISIBLE);
        }
    }

    private Row makeRow(String label) {
        LinearLayout row = Ui.horizontal(activity);
        row.setPadding(0, dp(8), 0, dp(8));
        TextView l = Ui.text(activity, label, 14, Ui.TEXT, true);
        row.addView(l, new LinearLayout.LayoutParams(dp(100), ViewGroup.LayoutParams.WRAP_CONTENT));
        TextView v = Ui.text(activity, "", 14, Ui.TEXT, false);
        row.addView(v, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        infoCard.addView(row);
        row.setVisibility(View.GONE);
        return new Row(row, v);
    }

    private void buildInfoCard() {
        // Source (with the source's own logo when it has one)
        LinearLayout srcRow = Ui.horizontal(activity);
        srcRow.setGravity(Gravity.CENTER_VERTICAL);
        srcRow.setPadding(0, dp(8), 0, dp(8));
        srcRow.addView(Ui.text(activity, "Source", 14, Ui.TEXT, true),
                new LinearLayout.LayoutParams(dp(100), ViewGroup.LayoutParams.WRAP_CONTENT));
        sourceLogo = new ImageView(activity);
        sourceLogo.setScaleType(ImageView.ScaleType.CENTER_CROP);
        sourceLogo.setBackground(Ui.round(activity, Ui.PANEL_HI, 10));
        sourceLogo.setClipToOutline(true);
        LinearLayout.LayoutParams logoLp = new LinearLayout.LayoutParams(dp(20), dp(20));
        logoLp.rightMargin = dp(8);
        srcRow.addView(sourceLogo, logoLp);
        sourceValue = Ui.text(activity, sourceName(), 14, Ui.TEXT, false);
        srcRow.addView(sourceValue, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        infoCard.addView(srcRow);
        SourceInfo info = source != null ? source.getInfo() : KageApp.get().registry().getInfo(entry.sourceId);
        if (info != null) {
            try {
                KageApp.get().images().loadLogo(sourceLogo, info.id, info.baseUrl);
            } catch (RuntimeException ignored) {
                sourceLogo.setVisibility(View.GONE);
            }
        } else {
            sourceLogo.setVisibility(View.GONE);
        }

        rowLanguage = makeRow("Language");
        rowAlt = makeRow("Also known as");
        rowAuthor = makeRow("Author");
        rowArtist = makeRow("Artist");
        rowRelease = makeRow("Release");

        // Rating published by the source: five read-only stars
        ratingRow = Ui.horizontal(activity);
        ratingRow.setGravity(Gravity.CENTER_VERTICAL);
        ratingRow.setPadding(0, dp(6), 0, dp(6));
        ratingRow.addView(Ui.text(activity, "Rating", 14, Ui.TEXT, true),
                new LinearLayout.LayoutParams(dp(100), ViewGroup.LayoutParams.WRAP_CONTENT));
        for (int i = 1; i <= 5; i++) {
            IconView st = new IconView(activity, IconView.Kind.STAR, Ui.TEXT2);
            st.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            starViews.add(st);
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(dp(20), dp(20));
            slp.rightMargin = dp(3);
            ratingRow.addView(st, slp);
        }
        infoCard.addView(ratingRow);
        ratingRow.setVisibility(View.GONE);
        rowMine = makeRow("My rating");

        rowState = makeRow("State");
        rowChapters = makeRow("Chapters");
        rowUpdated = makeRow("Updated");
        rowLastRead = makeRow("Last read");

        // Progress bar
        progressRow = Ui.horizontal(activity);
        progressRow.setGravity(Gravity.CENTER_VERTICAL);
        progressRow.setPadding(0, dp(10), 0, dp(8));
        progressRow.addView(Ui.text(activity, "Progress", 14, Ui.TEXT, true),
                new LinearLayout.LayoutParams(dp(100), ViewGroup.LayoutParams.WRAP_CONTENT));
        progressTrack = Ui.horizontal(activity);
        progressTrack.setWeightSum(100f);
        progressTrack.setBackground(Ui.round(activity, Ui.DIVIDER, 4));
        progressFill = new View(activity);
        progressFill.setBackground(Ui.round(activity, Ui.ACCENT, 4));
        progressTrack.addView(progressFill, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 0f));
        progressRow.addView(progressTrack, new LinearLayout.LayoutParams(0, dp(6), 1));
        progressText = Ui.text(activity, "0%", 13, Ui.TEXT2, true);
        progressText.setGravity(Gravity.END);
        progressText.setPadding(dp(10), 0, 0, 0);
        progressRow.addView(progressText, new LinearLayout.LayoutParams(dp(54), ViewGroup.LayoutParams.WRAP_CONTENT));
        infoCard.addView(progressRow);
        progressRow.setVisibility(View.GONE);
    }

    // =============================================================== sheet

    private void buildSheet() {
        sheet = Ui.vertical(activity);
        sheetBg = new GradientDrawable();
        sheetBg.setColor(Ui.PANEL);
        float r = dp(28);
        sheetBg.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        sheet.setBackground(sheetBg);
        sheet.setElevation(dp(12));
        sheet.setTag("details-actions");

        // drag handle (grows by the status bar height as the sheet reaches the top of the screen)
        handleRow = new FrameLayout(activity);
        View handle = new View(activity);
        handle.setBackground(Ui.round(activity, Ui.TEXT2, 3));
        handle.setAlpha(0.55f);
        FrameLayout.LayoutParams hlp = new FrameLayout.LayoutParams(dp(36), dp(4), Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        hlp.topMargin = dp(10);
        handleRow.addView(handle, hlp);
        handleRow.setContentDescription("Drag to show chapters");
        installSheetDrag(handleRow);
        sheet.addView(handleRow, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(HANDLE_DP)));

        // toolbar: tabs + read button
        LinearLayout toolbar = Ui.horizontal(activity);
        toolbar.setGravity(Gravity.CENTER_VERTICAL);
        toolbar.setPadding(dp(14), 0, dp(14), dp(SHEET_BOTTOM_DP));
        IconView.Kind[] kinds = {IconView.Kind.LIST, IconView.Kind.GRID, IconView.Kind.BOOKMARK};
        String[] names = {"Chapters", "Pages", "Bookmarks"};
        for (int i = 0; i < 3; i++) {
            final int index = i;
            FrameLayout box = new FrameLayout(activity);
            IconView icon = new IconView(activity, kinds[i], Ui.TEXT);
            box.addView(icon, new FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER));
            box.setContentDescription(names[i]);
            box.setOnClickListener(v -> selectTab(index, true));
            tabIcons[i] = icon;
            tabBoxes[i] = box;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(TOOLBAR_DP), dp(TOOLBAR_DP));
            lp.rightMargin = dp(6);
            toolbar.addView(box, lp);
        }
        toolbar.addView(new View(activity), new LinearLayout.LayoutParams(0, 1, 1));

        readButton = Ui.text(activity, "Read", 13, Ui.ACCENT, true);
        readButton.setGravity(Gravity.CENTER);
        readButton.setSingleLine(true);
        readButton.setMinHeight(dp(TOOLBAR_DP));
        readButton.setPadding(dp(20), 0, dp(16), 0);
        readButton.setTag("details-read");
        float big = dp(10), small = dp(10);
        readButton.setBackground(shapeRipple(Ui.ACCENT, new float[]{big, big, small, small, small, small, big, big}));
        readButton.setOnClickListener(v -> readOrContinue());
        toolbar.addView(readButton, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(TOOLBAR_DP)));

        readArrowBox = Ui.horizontal(activity);
        readArrowBox.setGravity(Gravity.CENTER);
        readArrowBox.setBackground(shapeRipple(Ui.ACCENT, new float[]{small, small, big, big, big, big, small, small}));
        readArrow = new IconView(activity, IconView.Kind.CHEVRON_UP, Ui.ACCENT);
        readArrowBox.addView(readArrow, new LinearLayout.LayoutParams(dp(20), dp(20)));
        readArrowBox.setContentDescription("More reading actions");
        readArrowBox.setOnClickListener(v -> showReadMenu());
        LinearLayout.LayoutParams arrowLp = new LinearLayout.LayoutParams(dp(44), dp(TOOLBAR_DP));
        arrowLp.leftMargin = dp(2);
        toolbar.addView(readArrowBox, arrowLp);
        sheet.addView(toolbar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // panes (hidden while the sheet is collapsed, so nothing peeks out under the buttons)
        paneHost = new FrameLayout(activity);
        buildChaptersPane();
        buildPagesPane();
        buildBookmarksPane();
        paneHost.addView(chaptersPane);
        paneHost.addView(pagesPane);
        paneHost.addView(bookmarksPane);
        paneHost.setVisibility(View.GONE);
        sheet.addView(paneHost, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(HANDLE_DP + TOOLBAR_DP + SHEET_BOTTOM_DP), Gravity.BOTTOM);
        root.addView(sheet, lp);
        selectTab(TAB_CHAPTERS, false);
        // First layout pass: put the sheet at its resting height once the root has a size.
        root.post(new Runnable() {
            @Override
            public void run() {
                if (usable()) setSheetHeight(heightForState(sheetState));
            }
        });
    }

    private RippleDrawable shapeRipple(int color, float[] radii) {
        GradientDrawable content = new GradientDrawable();
        content.setColor(Ui.surfaceColor(color));
        content.setCornerRadii(radii);
        GradientDrawable mask = new GradientDrawable();
        mask.setColor(0xFFFFFFFF);
        mask.setCornerRadii(radii);
        return new RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), content, mask);
    }

    // ------------------------------------------------------------ sheet size

    private int heightForState(int state) {
        int rootH = root.getHeight();
        int peek = dp(HANDLE_DP + TOOLBAR_DP + SHEET_BOTTOM_DP) + insetBottom;
        if (rootH <= 0) return peek;
        switch (state) {
            case SHEET_PEEK:
                return Math.min(rootH, peek);
            case SHEET_HALF:
                return Math.min(rootH, Math.max(dp(280) + insetBottom, Math.round(rootH * 0.55f)));
            default:
                return rootH;
        }
    }

    private void setSheetHeight(int height) {
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) sheet.getLayoutParams();
        if (lp.height != height) {
            lp.height = height;
            sheet.setLayoutParams(lp);
        }
        updateSheetChrome(height);
    }

    /** Collapsed: only the handle and buttons. Near the top: square corners and room for the status bar. */
    private void updateSheetChrome(int height) {
        int peek = heightForState(SHEET_PEEK);
        int half = heightForState(SHEET_HALF);
        int full = heightForState(SHEET_FULL);
        paneHost.setVisibility(height > peek + dp(16) ? View.VISIBLE : View.GONE);
        float f = full > half ? Math.max(0f, Math.min(1f, (height - half) / (float) (full - half))) : 0f;
        float r = dp(28) * (1f - f);
        sheetBg.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        int pad = Math.round(insetTop * f);
        if (handleRow.getPaddingTop() != pad) {
            handleRow.setPadding(0, pad, 0, 0);
            ViewGroup.LayoutParams hlp = handleRow.getLayoutParams();
            hlp.height = dp(HANDLE_DP) + pad;
            handleRow.setLayoutParams(hlp);
        }
    }

    private void moveSheetTo(int state) {
        sheetState = state;
        if (sheetAnimator != null) sheetAnimator.cancel();
        int from = sheet.getLayoutParams().height;
        int to = heightForState(state);
        readArrow.setKind(state == SHEET_PEEK ? IconView.Kind.CHEVRON_UP : IconView.Kind.CHEVRON_DOWN);
        if (from == to) return;
        sheetAnimator = ValueAnimator.ofInt(from, to);
        sheetAnimator.setDuration(220);
        sheetAnimator.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator a) {
                setSheetHeight((Integer) a.getAnimatedValue());
            }
        });
        sheetAnimator.start();
    }

    private void installSheetDrag(View handleRow) {
        final int slop = ViewConfiguration.get(activity).getScaledTouchSlop();
        handleRow.setOnTouchListener(new View.OnTouchListener() {
            private float startY;
            private int startHeight;
            private boolean dragging;
            private VelocityTracker tracker;

            @Override
            public boolean onTouch(View v, MotionEvent e) {
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        if (sheetAnimator != null) sheetAnimator.cancel();
                        startY = e.getRawY();
                        startHeight = sheet.getLayoutParams().height;
                        dragging = false;
                        tracker = VelocityTracker.obtain();
                        tracker.addMovement(e);
                        return true;
                    case MotionEvent.ACTION_MOVE: {
                        if (tracker == null) return true;
                        tracker.addMovement(e);
                        float dy = startY - e.getRawY();
                        if (Math.abs(dy) > slop) dragging = true;
                        if (dragging) {
                            int min = heightForState(SHEET_PEEK);
                            int max = heightForState(SHEET_FULL);
                            setSheetHeight(Math.max(min, Math.min(max, startHeight + Math.round(dy))));
                        }
                        return true;
                    }
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL: {
                        float velocity = 0f;
                        if (tracker != null) {
                            tracker.addMovement(e);
                            tracker.computeCurrentVelocity(1000);
                            velocity = tracker.getYVelocity();
                            tracker.recycle();
                            tracker = null;
                        }
                        if (!dragging) {
                            if (e.getActionMasked() == MotionEvent.ACTION_UP) {
                                v.performClick();
                                moveSheetTo(sheetState == SHEET_PEEK ? SHEET_HALF : SHEET_PEEK);
                            }
                        } else {
                            moveSheetTo(stateAfterDrag(velocity));
                        }
                        return true;
                    }
                    default:
                        return true;
                }
            }
        });
    }

    private int stateAfterDrag(float velocityY) {
        int current = sheet.getLayoutParams().height;
        if (velocityY < -900f) return sheetState == SHEET_PEEK ? SHEET_HALF : SHEET_FULL;
        if (velocityY > 900f) return sheetState == SHEET_FULL ? SHEET_HALF : SHEET_PEEK;
        int best = SHEET_PEEK;
        int bestDistance = Integer.MAX_VALUE;
        for (int s = SHEET_PEEK; s <= SHEET_FULL; s++) {
            int d = Math.abs(heightForState(s) - current);
            if (d < bestDistance) {
                bestDistance = d;
                best = s;
            }
        }
        return best;
    }

    // ------------------------------------------------------------------ tabs

    private void selectTab(int index, boolean revealSheet) {
        tab = index;
        for (int i = 0; i < 3; i++) {
            boolean on = i == index;
            tabBoxes[i].setBackground(Ui.interactive(activity, on ? Ui.PILL : 0x00000000, 16));
            tabIcons[i].setColor(on ? Ui.PILL_TEXT : Ui.TEXT2);
        }
        chaptersPane.setVisibility(index == TAB_CHAPTERS ? View.VISIBLE : View.GONE);
        pagesPane.setVisibility(index == TAB_PAGES ? View.VISIBLE : View.GONE);
        bookmarksPane.setVisibility(index == TAB_BOOKMARKS ? View.VISIBLE : View.GONE);
        if (revealSheet && sheetState == SHEET_PEEK) moveSheetTo(SHEET_HALF);
        if (index == TAB_PAGES) ensurePagesLoaded();
        if (index == TAB_BOOKMARKS) loadBookmarks();
    }

    // ------------------------------------------------------- chapters pane

    private void buildChaptersPane() {
        chaptersPane = Ui.vertical(activity);

        LinearLayout tools = Ui.horizontal(activity);
        tools.setGravity(Gravity.CENTER_VERTICAL);
        tools.setPadding(dp(20), 0, dp(8), 0);
        chapterCount = Ui.text(activity, "Chapters", 15, Ui.TEXT, true);
        tools.addView(chapterCount, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));

        unreadChip = Ui.chip(activity, "Unread", false, v -> {
            unreadOnly = !unreadOnly;
            refreshChapterList();
        });
        unreadChip.setMinHeight(dp(36));
        LinearLayout.LayoutParams chipLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(36));
        chipLp.rightMargin = dp(4);
        tools.addView(unreadChip, chipLp);

        IconView search = new IconView(activity, IconView.Kind.SEARCH, Ui.TEXT);
        search.setPadding(dp(11), dp(11), dp(11), dp(11));
        search.setBackground(Ui.interactive(activity, 0x00000000, 22));
        search.setContentDescription("Search chapters");
        search.setOnClickListener(v -> toggleChapterSearch());
        tools.addView(search, new LinearLayout.LayoutParams(dp(44), dp(44)));

        IconView sort = new IconView(activity, IconView.Kind.SORT, Ui.TEXT);
        sort.setPadding(dp(11), dp(11), dp(11), dp(11));
        sort.setBackground(Ui.interactive(activity, 0x00000000, 22));
        sort.setRotation(reversed ? 180f : 0f);
        sort.setSelected(reversed);
        sort.setContentDescription(reversed ? "Chapter order: reversed. Tap to restore source order" : "Chapter order: source order. Tap to reverse");
        sort.setOnClickListener(v -> {
            reversed = !reversed;
            // Cancel from the current angle: repeated taps remain responsive and reflect real order.
            sort.animate().cancel();
            sort.animate().rotation(reversed ? 180f : 0f).setDuration(240L)
                    .setInterpolator(new android.view.animation.AccelerateDecelerateInterpolator()).start();
            sort.setSelected(reversed);
            sort.setContentDescription(reversed ? "Chapter order: reversed. Tap to restore source order" : "Chapter order: source order. Tap to reverse");
            sort.announceForAccessibility(reversed ? "Chapter order reversed" : "Chapter order restored");
            refreshChapterList();
        });
        tools.addView(sort, new LinearLayout.LayoutParams(dp(44), dp(44)));
        chaptersPane.addView(tools, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(48)));

        chapterSearch = new EditText(activity);
        chapterSearch.setHint("Chapter number or title");
        chapterSearch.setSingleLine(true);
        chapterSearch.setTextColor(Ui.TEXT);
        chapterSearch.setHintTextColor(Ui.TEXT2);
        chapterSearch.setTextSize(14);
        chapterSearch.setInputType(InputType.TYPE_CLASS_TEXT);
        chapterSearch.setPadding(dp(14), dp(8), dp(14), dp(8));
        chapterSearch.setBackground(Ui.round(activity, Ui.PANEL_HI, 14));
        chapterSearch.setVisibility(View.GONE);
        chapterSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override
            public void afterTextChanged(Editable s) {
                chapterQuery = s.toString().trim().toLowerCase(Locale.ROOT);
                refreshChapterList();
            }
        });
        LinearLayout.LayoutParams searchLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        searchLp.setMargins(dp(16), 0, dp(16), dp(6));
        chaptersPane.addView(chapterSearch, searchLp);

        chapterStatus = Ui.vertical(activity);
        FrameLayout chapterBody = new FrameLayout(activity);

        chapterList = new ListView(activity);
        chapterList.setDivider(null);
        chapterAdapter = new ChapterAdapter();
        chapterList.setAdapter(chapterAdapter);
        chapterList.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> p, View v, int position, long id) {
                if (position >= 0 && position < shown.size()) openChapter(shown.get(position).id, -1);
            }
        });
        chapterList.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            @Override
            public boolean onItemLongClick(AdapterView<?> p, View v, int position, long id) {
                if (position >= 0 && position < shown.size()) showChapterMenu(shown.get(position));
                return true;
            }
        });
        chapterBody.addView(chapterList, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        chapterBody.addView(chapterStatus, Ui.center());
        chaptersPane.addView(chapterBody, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
    }

    private void toggleChapterSearch() {
        boolean open = chapterSearch.getVisibility() != View.VISIBLE;
        chapterSearch.setVisibility(open ? View.VISIBLE : View.GONE);
        if (open) {
            if (sheetState != SHEET_FULL) moveSheetTo(SHEET_FULL);
            chapterSearch.requestFocus();
        } else {
            chapterSearch.setText("");
            chapterQuery = "";
            refreshChapterList();
        }
    }

    private void rebuildShown() {
        shown.clear();
        for (ChapterEntry c : chapters) {
            if (unreadOnly && completed.contains(c.id)) continue;
            if (!chapterQuery.isEmpty()) {
                String hay = c.name.toLowerCase(Locale.ROOT) + " " + numberText(c);
                if (!hay.contains(chapterQuery)) continue;
            }
            shown.add(c);
        }
        if (reversed) Collections.reverse(shown);
    }

    private void refreshChapterList() {
        rebuildShown();
        unreadChip.setSelected(unreadOnly);
        unreadChip.setTextColor(unreadOnly ? Ui.PILL_TEXT : Ui.TEXT2);
        GradientDrawable d = Ui.round(activity, unreadOnly ? Ui.PILL : 0x00000000, 10);
        d.setStroke(Math.max(1, dp(1)), unreadOnly ? Ui.CONTROL : Ui.DIVIDER);
        unreadChip.setBackground(d);
        chapterAdapter.notifyDataSetChanged();
        if (chaptersLoaded && !chapters.isEmpty()) {
            chapterStatus.removeAllViews();
            if (shown.isEmpty()) chapterStatus.addView(Ui.emptyChibi(activity, "No matching chapters."));
        }
        updateChapterCount();
    }

    private void updateChapterCount() {
        if (!chaptersLoaded) {
            chapterCount.setText("Chapters");
        } else if (shown.size() != chapters.size()) {
            chapterCount.setText("Chapters (" + shown.size() + " of " + chapters.size() + ")");
        } else {
            chapterCount.setText("Chapters (" + chapters.size() + ")");
        }
    }

    // ---------------------------------------------------------- pages pane

    private void buildPagesPane() {
        pagesPane = Ui.vertical(activity);
        LinearLayout head = Ui.horizontal(activity);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(dp(20), 0, dp(12), 0);
        pagesChapterLabel = Ui.text(activity, "Pages", 15, Ui.TEXT, true);
        pagesChapterLabel.setSingleLine(true);
        pagesChapterLabel.setEllipsize(TextUtils.TruncateAt.END);
        head.addView(pagesChapterLabel, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        TextView pick = Ui.chip(activity, "Choose chapter", false, v -> showPagesChapterPicker());
        pick.setMinHeight(dp(36));
        head.addView(pick, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(36)));
        pagesPane.addView(head, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(48)));

        pagesStatus = Ui.vertical(activity);
        FrameLayout pagesBody = new FrameLayout(activity);

        pagesGrid = new GridView(activity);
        pagesGrid.setNumColumns(3);
        pagesGrid.setHorizontalSpacing(dp(8));
        pagesGrid.setVerticalSpacing(dp(8));
        pagesGrid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
        pagesGrid.setPadding(dp(16), dp(4), dp(16), dp(16));
        pagesGrid.setClipToPadding(false);
        pagesAdapter = new PagesAdapter();
        pagesGrid.setAdapter(pagesAdapter);
        pagesGrid.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> p, View v, int position, long id) {
                if (pagesChapterId != null) openChapter(pagesChapterId, position);
            }
        });
        pagesBody.addView(pagesGrid, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        pagesBody.addView(pagesStatus, Ui.center());
        pagesPane.addView(pagesBody, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
    }

    private void ensurePagesLoaded() {
        if (pagesChapterId == null && !chapters.isEmpty()) {
            ChapterEntry c = chapters.get(startIndex());
            pagesChapterId = c.id;
            pagesChapterName = c.name;
        }
        if (pagesChapterId == null) {
            pagesChapterLabel.setText("Pages");
            pagesStatus.removeAllViews();
            pagesStatus.addView(chaptersLoaded ? Ui.emptyChibi(activity, "No chapters yet.") : Ui.spinner(activity));
            return;
        }
        if (pageUrls.isEmpty() && (pagesToken == null || pagesToken.isCancelled())) loadPages(pagesChapterId);
    }

    private void loadPages(final String chapterId) {
        if (source == null || !source.getInfo().supports(Capability.PAGES)) {
            pagesStatus.removeAllViews();
            pagesStatus.addView(Ui.emptyChibi(activity, "Pages aren't available from this source."));
            return;
        }
        if (pagesToken != null) pagesToken.cancel();
        final CancellationToken mine = new CancellationToken().allowInteractiveVerification();
        pagesToken = mine;
        pageUrls.clear();
        pagesAdapter.notifyDataSetChanged();
        pagesChapterLabel.setText(pagesChapterName.isEmpty() ? "Pages" : pagesChapterName);
        pagesStatus.removeAllViews();
        pagesStatus.addView(Ui.spinner(activity));
        final MangaSource src = source;
        Async.run(new Async.Work<List<String>>() {
            @Override
            public List<String> run() throws Exception {
                return src.getPages(entry.id, chapterId, mine);
            }
        }, new Async.Done<List<String>>() {
            @Override
            public void done(List<String> result, Exception error) {
                if (!usable() || mine != pagesToken || !chapterId.equals(pagesChapterId)) return;
                pagesStatus.removeAllViews();
                if (error != null) {
                    SourceException se = SourceException.wrap(error);
                    if (se.kind == SourceException.Kind.CANCELLED) return;
                    pagesStatus.addView(Ui.errorState(activity, se.userMessage(), new Runnable() {
                        @Override
                        public void run() {
                            loadPages(chapterId);
                        }
                    }));
                    return;
                }
                pageUrls.clear();
                if (result != null) pageUrls.addAll(result);
                if (pageUrls.isEmpty()) {
                    pagesStatus.addView(Ui.emptyChibi(activity, "No pages in this chapter."));
                }
                pagesAdapter.notifyDataSetChanged();
            }
        });
    }

    private void showPagesChapterPicker() {
        if (chapters.isEmpty()) return;
        final List<ChapterEntry> list = new ArrayList<>(chapters);
        String[] names = new String[list.size()];
        for (int i = 0; i < names.length; i++) names[i] = list.get(i).name.isEmpty() ? "Chapter " + numberText(list.get(i)) : list.get(i).name;
        Ui.dialog(activity).setTitle("Show pages of").setItems(names, (d, which) -> {
            ChapterEntry c = list.get(which);
            pagesChapterId = c.id;
            pagesChapterName = c.name;
            loadPages(c.id);
        }).show();
    }

    // ------------------------------------------------------ bookmarks pane

    private void buildBookmarksPane() {
        bookmarksPane = Ui.vertical(activity);
        TextView head = Ui.text(activity, "Bookmarks", 15, Ui.TEXT, true);
        head.setPadding(dp(20), 0, dp(20), 0);
        head.setGravity(Gravity.CENTER_VERTICAL);
        bookmarksPane.addView(head, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(48)));

        bookmarkEmpty = Ui.emptyChibi(activity, "No bookmarks yet.");
        FrameLayout bookmarkBody = new FrameLayout(activity);

        bookmarkList = new ListView(activity);
        bookmarkList.setDivider(null);
        bookmarkAdapter = new BookmarkAdapter();
        bookmarkList.setAdapter(bookmarkAdapter);
        bookmarkList.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> p, View v, int position, long id) {
                if (position >= 0 && position < bookmarks.size()) {
                    BookmarkRecord b = bookmarks.get(position);
                    openChapter(b.chapterId, b.pageIndex);
                }
            }
        });
        bookmarkList.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            @Override
            public boolean onItemLongClick(AdapterView<?> p, View v, int position, long id) {
                if (position >= 0 && position < bookmarks.size()) confirmRemoveBookmark(bookmarks.get(position));
                return true;
            }
        });
        bookmarkBody.addView(bookmarkList, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        bookmarkBody.addView(bookmarkEmpty, Ui.center());
        bookmarksPane.addView(bookmarkBody, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
    }

    private void loadBookmarks() {
        if (bookmarkAdapter == null) return;
        Async.run(new Async.Work<List<BookmarkRecord>>() {
            @Override
            public List<BookmarkRecord> run() {
                List<BookmarkRecord> mine = new ArrayList<>();
                for (BookmarkRecord b : KageApp.get().db().listBookmarks()) {
                    if (b.manga != null && entry.sourceId.equals(b.manga.sourceId)
                            && entry.id.equals(b.manga.sourceMangaId)) mine.add(b);
                }
                return mine;
            }
        }, new Async.Done<List<BookmarkRecord>>() {
            @Override
            public void done(List<BookmarkRecord> result, Exception error) {
                if (!usable() || result == null) return;
                bookmarks.clear();
                bookmarks.addAll(result);
                bookmarkEmpty.setVisibility(bookmarks.isEmpty() ? View.VISIBLE : View.GONE);
                bookmarkAdapter.notifyDataSetChanged();
            }
        });
    }

    private void confirmRemoveBookmark(final BookmarkRecord b) {
        Ui.dialog(activity).setTitle("Remove bookmark?")
                .setMessage((b.chapterName == null ? "Chapter" : b.chapterName) + " · page " + (b.pageIndex + 1))
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Remove", (d, w) -> Async.run(new Async.Work<Boolean>() {
                    @Override
                    public Boolean run() {
                        KageApp.get().db().removeBookmark(b.id);
                        return true;
                    }
                }, new Async.Done<Boolean>() {
                    @Override
                    public void done(Boolean ok, Exception error) {
                        if (usable()) { if(error==null){loadBookmarks();Ui.notice(activity,"Bookmark deleted");}else Ui.notice(activity,"Could not delete bookmark"); }
                    }
                })).show();
    }

    // ============================================================= updating

    private void updateAll() {
        updateHeader();
        updateRating();
        updateFavouriteControl();
        updateReadButton();
        updateProgress();
        updateChapterCount();
    }

    private String displayTitle() {
        String custom = extras.customTitle(extrasKey);
        if (!custom.isEmpty()) return custom;
        if (details != null && details.title != null && !details.title.isEmpty()) return details.title;
        return entry.title;
    }

    private void updateHeader() {
        String title = displayTitle();
        String coverUrl = entry.coverUrl;
        if (details != null && details.coverUrl != null) coverUrl = details.coverUrl;
        titleView.setText(title);
        barTitle.setText(title);
        KageApp app = KageApp.get();
        if (!(coverUrl != null && coverUrl.equals(cover.getTag()))) {
            app.images().load(cover, coverUrl, dp(112), app.imageHeaders(entry.sourceId), new com.kage.reader.core.ImageLoader.Listener() {
                @Override
                public void onLoaded(Bitmap bitmap) {
                    if (usable()) applyBackdrop(bitmap);
                }

                @Override
                public void onError(Exception error) {
                    // The plain background stays; the cover placeholder is already shown.
                }
            }, true);
        }

        rowAlt.set(details != null && !details.alternateTitles.isEmpty()
                ? TextUtils.join(" · ", details.alternateTitles) : "");
        rowAuthor.set(details != null && details.author != null ? details.author : "");
        rowArtist.set(details != null && details.artist != null && !details.artist.isEmpty()
                && !details.artist.equals(details.author) ? details.artist : "");
        rowRelease.set(details != null && details.releaseInformation != null ? details.releaseInformation : "");
        rowState.set(details != null && details.status != null && details.status != MangaStatus.UNKNOWN
                ? details.status.label() : "");
        SourceInfo info = source != null ? source.getInfo() : KageApp.get().registry().getInfo(entry.sourceId);
        rowLanguage.set(info == null ? "" : languageName(info.language));

        String desc = details != null ? details.description : null;
        boolean hasDesc = desc != null && !desc.isEmpty();
        if (!hasDesc) {
            descView.setText("");
        } else if (android.os.Build.VERSION.SDK_INT >= 24) {
            descView.setText(Html.fromHtml(desc, Html.FROM_HTML_MODE_COMPACT));
        } else {
            descView.setText(Html.fromHtml(desc));
        }
        descView.setVisibility(hasDesc ? View.VISIBLE : View.GONE);
        descHeader.setVisibility(hasDesc ? View.VISIBLE : View.GONE);
        applyDescriptionState(hasDesc && desc.length() > 170);

        genreFlow.removeAllViews();
        if (details != null) {
            for (final String g : details.genres) {
                if (g == null || g.trim().isEmpty()) continue;
                genreFlow.addView(genreChip(g.trim()));
            }
        }
        genreFlow.setVisibility(genreFlow.getChildCount() == 0 ? View.GONE : View.VISIBLE);

        String note = extras.note(extrasKey);
        noteText.setText(note);
        noteCard.setVisibility(note.isEmpty() ? View.GONE : View.VISIBLE);

        updateChapterStats();
    }

    private View genreChip(final String label) {
        TextView t = Ui.text(activity, label, 13, Ui.TEXT, false);
        t.setGravity(Gravity.CENTER);
        t.setMinHeight(dp(32));
        t.setPadding(dp(14), dp(5), dp(14), dp(5));
        GradientDrawable d = Ui.round(activity, 0x00000000, 10);
        d.setStroke(dp(1), Ui.TEXT2);
        t.setBackground(new RippleDrawable(ColorStateList.valueOf(withAlpha(Ui.TEXT, 28)), d, Ui.round(activity, 0xFFFFFFFF, 10)));
        t.setOnClickListener(v -> findRelated(label));
        t.setContentDescription("Find more: " + label);
        return t;
    }

    private static String languageName(String code) {
        if (code == null || code.isEmpty()) return "";
        String base = code.contains("-") ? code.substring(0, code.indexOf('-')) : code;
        String name = new Locale(base).getDisplayLanguage(Locale.ENGLISH);
        if (name == null || name.isEmpty() || name.equalsIgnoreCase(base)) return code.toUpperCase(Locale.ROOT);
        return name;
    }

    private void applyDescriptionState(boolean collapsible) {
        descView.setMaxLines(descExpanded || !collapsible ? 1000 : 4);
        moreView.setVisibility(collapsible ? View.VISIBLE : View.GONE);
        moreView.setText(descExpanded ? "Less" : "More");
    }

    private void toggleDescription() {
        descExpanded = !descExpanded;
        String desc = details != null ? details.description : null;
        applyDescriptionState(desc != null && desc.length() > 170);
    }

    private void updateChapterStats() {
        if (!chaptersLoaded) {
            rowChapters.set("");
            rowUpdated.set("");
        } else {
            int readCount = readCount();
            rowChapters.set(readCount > 0 ? "Read " + readCount + " of " + chapters.size() + " chapters"
                    : chapters.size() + " chapters");
            long newest = 0;
            for (ChapterEntry c : chapters) newest = Math.max(newest, c.uploadedAt);
            rowUpdated.set(newest > 0 ? Format.timeAgo(newest) : "");
        }
        rowLastRead.set(lastRead != null && lastRead.chapterName != null
                ? lastRead.chapterName + " · page " + (lastRead.pageIndex + 1) : "");
    }

    private int readCount() {
        int n = 0;
        for (ChapterEntry c : chapters) if (completed.contains(c.id)) n++;
        return n;
    }

    private void updateProgress() {
        if (!chaptersLoaded || chapters.isEmpty()) {
            progressRow.setVisibility(View.GONE);
            return;
        }
        int pct = Math.round(readCount() * 100f / chapters.size());
        progressRow.setVisibility(View.VISIBLE);
        LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) progressFill.getLayoutParams();
        lp.weight = pct;
        progressFill.setLayoutParams(lp);
        progressText.setText(pct + "%");
    }

    private void updateRating() {
        float source = details != null ? details.rating : -1f;
        boolean has = source > 0f && source <= 1f;
        float outOfFive = has ? source * 5f : 0f;
        ratingChip.setVisibility(has ? View.VISIBLE : View.GONE);
        ratingRow.setVisibility(has ? View.VISIBLE : View.GONE);
        if (has) {
            ratingChipText.setText(String.format(Locale.US, "%.1f", outOfFive));
            int filled = Math.round(outOfFive);
            for (int i = 0; i < starViews.size(); i++) {
                boolean on = i < filled;
                starViews.get(i).setKind(on ? IconView.Kind.STAR_FILLED : IconView.Kind.STAR);
                starViews.get(i).setColor(on ? Ui.ACCENT : Ui.TEXT2);
            }
        }
        int mine = extras.rating(extrasKey);
        rowMine.set(mine > 0 ? mine + " / 5" : "");
    }

    private void updateFavouriteControl() {
        GradientDrawable d = new GradientDrawable();
        d.setCornerRadius(dp(18));
        if (favourite) {
            d.setColor(Ui.BUTTON);
            d.setStroke(dp(1), Ui.PILL);
        } else {
            d.setColor(0x00000000);
            d.setStroke(dp(1), Ui.CONTROL);
        }
        GradientDrawable mask = new GradientDrawable();
        mask.setColor(0xFFFFFFFF);
        mask.setCornerRadius(dp(18));
        favRow.setBackground(new RippleDrawable(ColorStateList.valueOf(withAlpha(Ui.TEXT, 28)), d, mask));
        favLabel.setText(favourite ? "In favourites" : "Favourite this");
        int color = favourite ? Ui.PILL_TEXT : Ui.ACCENT;
        favLabel.setTextColor(color);
        favIcon.setColor(color);
        favMain.setSelected(favourite);
    }

    private void updateReadButton() {
        boolean canRead = !chapters.isEmpty();
        String label = "Read";
        if (lastRead != null && canRead) {
            label = "Continue";
            String n = chapterLabel(chapters.get(startIndex()));
            if (!n.isEmpty() && n.length() <= 10) label += " · " + n;
        }
        readButton.setText(label);
        readButton.setAlpha(canRead ? 1f : 0.45f);
        readButton.setEnabled(canRead);
        readArrowBox.setAlpha(canRead ? 1f : 0.45f);
        readButton.setContentDescription(lastRead != null && canRead
                ? "Continue reading " + displayTitle() : "Read " + displayTitle());
    }

    // =============================================================== data

    private void loadLocalState() {
        Async.run(new Async.Work<Object[]>() {
            @Override
            public Object[] run() {
                KageDatabase db = KageApp.get().db();
                long id = db.findMangaId(entry.sourceId, entry.id);
                if (id < 0) return new Object[]{-1L, false, null, new HashSet<String>()};
                return new Object[]{id, db.isFavourite(id), db.getHistory(id), db.completedChapters(id)};
            }
        }, new Async.Done<Object[]>() {
            @Override
            @SuppressWarnings("unchecked")
            public void done(Object[] r, Exception error) {
                if (!usable() || r == null) return;
                localId = (Long) r[0];
                favourite = (Boolean) r[1];
                lastRead = (HistoryRecord) r[2];
                completed = (Set<String>) r[3];
                updateAll();
                refreshChapterList();
            }
        });
    }

    private void loadRemote() {
        if (source == null) {
            showChapterMessage("This source has no connector in this version of Yomi, so chapters cannot be loaded.",
                    false);
            return;
        }
        if (source.getInfo().supports(Capability.DETAILS)) loadDetails();
        loadChapters();
    }

    private boolean verificationOpening;
    private boolean automaticCheckAttempted;

    private boolean needsWebsiteCheck(SourceException error) {
        return error.kind == SourceException.Kind.ACCESS_RESTRICTED &&
                (error.captcha || error.httpCode == 403);
    }

    /** The title screen must offer a visible recovery, not a dead-end CAPTCHA label. */
    private void requestAutomaticCheck() {
        showWebsiteCheck();
        if (automaticCheckAttempted || verificationOpening) return;
        automaticCheckAttempted = true;
        activity.getWindow().getDecorView().post(() -> {
            if (usable() && !token.isCancelled()) openWebsiteCheck();
        });
    }

    private void showWebsiteCheck() {
        detailsNote.setText("Website check needed — tap to verify");
        detailsNote.setVisibility(View.VISIBLE);
        detailsNote.setClickable(true);
        detailsNote.setOnClickListener(v -> openWebsiteCheck());
        chapterStatus.removeAllViews();
        LinearLayout box = Ui.vertical(activity);
        TextView label = Ui.text(activity, "Complete the website check to load this title.", 14, Ui.TEXT2, false);
        label.setGravity(Gravity.CENTER);
        box.addView(label);
        box.addView(Ui.spacer(activity, 10));
        box.addView(Ui.stateAction(activity, "Verify", true, v -> openWebsiteCheck()));
        chapterStatus.addView(box);
    }

    private void clearVerifyAction() {
        detailsNote.setOnClickListener(null);
        detailsNote.setClickable(false);
    }

    private void openWebsiteCheck() {
        if (!usable() || source == null || verificationOpening) return;
        verificationOpening = true;
        KageApp.get().browserSessions().onActivityResumed(activity);
        detailsNote.setText("Opening website check…");
        String base = source.getInfo().baseUrl;
        String candidate;
        try { candidate = java.net.URI.create(base).resolve(entry.id).toString(); }
        catch (RuntimeException invalid) { candidate = base; }
        // A saved title may only open its own registered source origin.
        if (!java.util.Objects.equals(com.kage.reader.core.BrowserSessions.host(base),
                com.kage.reader.core.BrowserSessions.host(candidate))) candidate = base;
        final String url = candidate;
        final CancellationToken checkToken = token;
        Async.run(() -> KageApp.get().browserSessions().verifyVisible(url, null, checkToken), (ok, error) -> {
            verificationOpening = false;
            if (!usable() || checkToken.isCancelled() || checkToken != token) return;
            if (Boolean.TRUE.equals(ok)) loadRemote();
            else { showWebsiteCheck(); Ui.verificationFailed(activity); }
        });
    }

    private void loadDetails() {
        final MangaSource src = source;
        Async.run(new Async.Work<MangaDetails>() {
            @Override
            public MangaDetails run() throws Exception {
                return src.getDetails(entry.id, token);
            }
        }, new Async.Done<MangaDetails>() {
            @Override
            public void done(MangaDetails result, Exception error) {
                if (!usable()) return;
                if (error != null) {
                    SourceException se = SourceException.wrap(error);
                    if (se.kind == SourceException.Kind.CANCELLED) return;
                    if (needsWebsiteCheck(se)) { requestAutomaticCheck(); return; }
                    clearVerifyAction();
                    detailsNote.setText("Details unavailable: " + se.userMessage());
                    detailsNote.setVisibility(View.VISIBLE);
                    return;
                }
                details = result;
                clearVerifyAction();
                detailsNote.setVisibility(View.GONE);
                updateHeader();
                updateRating();
            }
        });
    }

    private void loadChapters() {
        final MangaSource src = source;
        if (!src.getInfo().supports(Capability.CHAPTERS)) {
            showChapterMessage("This source does not provide a chapter list.", false);
            return;
        }
        chapterStatus.removeAllViews();
        chapterStatus.addView(Ui.spinner(activity));
        Async.run(new Async.Work<List<ChapterEntry>>() {
            @Override
            public List<ChapterEntry> run() throws Exception {
                return src.getChapters(entry.id, token);
            }
        }, new Async.Done<List<ChapterEntry>>() {
            @Override
            public void done(List<ChapterEntry> result, Exception error) {
                if (!usable()) return;
                if (error != null) {
                    SourceException se = SourceException.wrap(error);
                    if (se.kind == SourceException.Kind.CANCELLED) return;
                    if (needsWebsiteCheck(se)) { requestAutomaticCheck(); return; }
                    showChapterMessage(se.userMessage(), true);
                    return;
                }
                chapters.clear();
                if (result != null) for (ChapterEntry chapter : result) {
                    if (chapter != null && chapter.id != null) chapters.add(chapter);
                }
                chaptersLoaded = true;
                chapterStatus.removeAllViews();
                if (chapters.isEmpty()) showChapterMessage("The source returned no chapters.", false);
                refreshChapterList();
                updateAll();
                if (tab == TAB_PAGES) ensurePagesLoaded();
            }
        });
    }

    private void showChapterMessage(String message, boolean retry) {
        chapterStatus.removeAllViews();
        chapterStatus.addView("The source returned no chapters.".equals(message)
                ? Ui.emptyChibi(activity, "No chapters yet.")
                : Ui.errorState(activity, message, retry ? new Runnable() {
            @Override
            public void run() {
                loadChapters();
            }
        } : null));
    }

    // ============================================================== actions

    private void toggleFavourite() {
        final long[] idHolder = new long[1];
        Async.run(new Async.Work<Boolean>() {
            @Override
            public Boolean run() {
                KageDatabase db = KageApp.get().db();
                long id = db.upsertManga(Records.recordOf(entry, details));
                boolean now = !db.isFavourite(id);
                db.setFavourite(id, now);
                idHolder[0] = id;
                return now;
            }
        }, new Async.Done<Boolean>() {
            @Override
            public void done(Boolean now, Exception error) {
                if (!usable()) return;
                if(error!=null||now==null){Ui.notice(activity,"Could not change favourite");return;}
                localId = idHolder[0];
                favourite = now;
                updateFavouriteControl();
                Ui.notice(activity, now ? "Favourited" : "Removed from favourites");
            }
        });
    }

    private void ensureFavourite() {
        if (favourite) return;
        final long[] idHolder = new long[1];
        Async.run(new Async.Work<Boolean>() {
            @Override
            public Boolean run() {
                KageDatabase db = KageApp.get().db();
                long id = db.upsertManga(Records.recordOf(entry, details));
                if (!db.isFavourite(id)) db.setFavourite(id, true);
                idHolder[0] = id;
                return true;
            }
        }, new Async.Done<Boolean>() {
            @Override
            public void done(Boolean ok, Exception error) {
                if (!usable()) return;
                if(error!=null||ok==null){Ui.notice(activity,"Could not favourite");return;}
                localId = idHolder[0];
                favourite = true;
                updateFavouriteControl();
                Ui.notice(activity,"Favourited");
            }
        });
    }

    private int startIndex() {
        boolean newestFirst = source == null || source.getInfo().chapterOrder == ChapterOrder.NEWEST_FIRST;
        int first = newestFirst ? chapters.size() - 1 : 0;
        if (lastRead == null) return Math.max(0, first);
        for (int i = 0; i < chapters.size(); i++) {
            if (chapters.get(i).id.equals(lastRead.chapterId)) {
                if (!lastRead.completed) return i;
                int next = newestFirst ? i - 1 : i + 1;
                return next >= 0 && next < chapters.size() ? next : i;
            }
        }
        return Math.max(0, first);
    }

    /** Chapters in reading order (first chapter first), whatever order the source lists them in. */
    private List<ChapterEntry> readingOrder() {
        List<ChapterEntry> list = new ArrayList<>(chapters);
        boolean newestFirst = source == null || source.getInfo().chapterOrder == ChapterOrder.NEWEST_FIRST;
        if (newestFirst) Collections.reverse(list);
        return list;
    }

    private void readOrContinue() {
        if (chapters.isEmpty()) return;
        openChapter(chapters.get(startIndex()).id, -1);
    }

    private void startFromBeginning() {
        List<ChapterEntry> order = readingOrder();
        if (order.isEmpty()) return;
        openChapter(order.get(0).id, 0);
    }

    private void openChapter(String chapterId, int startPage) {
        ReaderSession.set(entry.sourceId, entry.id, new ArrayList<>(chapters));
        activity.openReader(entry, chapterId, startPage);
    }

    private void markChapters(final List<ChapterEntry> targets, final boolean read) {
        if (targets.isEmpty()) return;
        final List<String> ids = new ArrayList<>();
        for (ChapterEntry c : targets) ids.add(c.id);
        final long[] idHolder = new long[1];
        Async.run(new Async.Work<Boolean>() {
            @Override
            public Boolean run() {
                KageDatabase db = KageApp.get().db();
                long id = db.upsertManga(Records.recordOf(entry, details));
                db.markChapters(id, ids, read);
                idHolder[0] = id;
                return true;
            }
        }, new Async.Done<Boolean>() {
            @Override
            public void done(Boolean ok, Exception error) {
                if (!usable()) return;
                localId = idHolder[0];
                loadLocalState();
            }
        });
    }

    private void removeFromHistory() {
        if (localId < 0 || lastRead == null) return;
        final long id = localId;
        Async.run(new Async.Work<Boolean>() {
            @Override
            public Boolean run() {
                KageApp.get().db().removeHistory(id);
                return true;
            }
        }, new Async.Done<Boolean>() {
            @Override
            public void done(Boolean ok, Exception error) {
                if (!usable()) return;
                if(error!=null){Ui.notice(activity,"Could not delete history");return;}
                lastRead = null;
                updateAll();
                refreshChapterList();
                Ui.notice(activity,"History deleted");
            }
        });
    }

    private void shareManga() {
        Intent send = new Intent(Intent.ACTION_SEND);
        send.setType("text/plain");
        send.putExtra(Intent.EXTRA_SUBJECT, displayTitle());
        send.putExtra(Intent.EXTRA_TEXT, displayTitle() + "\nOn " + sourceName() + " · via Yomi");
        try {
            activity.startActivity(Intent.createChooser(send, "Share"));
        } catch (ActivityNotFoundException e) {
            Ui.message(activity, "Share", "No app on this phone can handle sharing.");
        }
    }

    private void openSourceWebsite() {
        SourceInfo info = source != null ? source.getInfo() : KageApp.get().registry().getInfo(entry.sourceId);
        if (info == null || info.baseUrl == null || info.baseUrl.isEmpty()) {
            Ui.message(activity, "Source website", "This source has no website address.");
            return;
        }
        try {
            activity.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(info.baseUrl)));
        } catch (ActivityNotFoundException e) {
            Ui.message(activity, "Source website", "No browser is available on this phone.");
        }
    }

    private void findRelated(String query) {
        com.kage.reader.ui.SearchScreen screen = new com.kage.reader.ui.SearchScreen(
                activity, com.kage.reader.ui.SearchScreen.Mode.BROWSE);
        activity.push(screen);
        screen.searchFor(query);
    }

    private void showDownloadDialog() {
        if (!chaptersLoaded) {Ui.message(activity, "Download", "Wait for the chapter list to finish loading.");return;}
        DownloadDialog.show(activity, entry, chapters, completed);
    }

    // ----------------------------------------------------------------- menus

    private static final class Item {
        final String label;
        final IconView.Kind icon;
        final boolean enabled;
        final Runnable action;

        Item(String label, IconView.Kind icon, boolean enabled, Runnable action) {
            this.label = label;
            this.icon = icon;
            this.enabled = enabled;
            this.action = action;
        }
    }

    private void showMenu(View anchor, boolean above, List<Item> items) {
        final int width = dp(250);
        LinearLayout col = Ui.vertical(activity);
        col.setBackground(Ui.backgroundPopup(activity, 18));
        col.setPadding(0, dp(8), 0, dp(8));
        final PopupWindow popup = new PopupWindow(col, width, ViewGroup.LayoutParams.WRAP_CONTENT, true);
        popup.setBackgroundDrawable(new ColorDrawable(0x00000000));
        popup.setElevation(dp(10));
        for (final Item item : items) {
            LinearLayout row = Ui.horizontal(activity);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setMinimumHeight(dp(50));
            row.setPadding(dp(18), 0, dp(18), 0);
            row.setAlpha(item.enabled ? 1f : 0.4f);
            // Text-only menu rows: retain every action without decorative glyphs.
            row.addView(Ui.text(activity, item.label, 15, Ui.TEXT, false),
                    new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            if (item.enabled) {
                row.setBackground(Ui.interactive(activity, 0x00000000, 0));
                row.setOnClickListener(v -> {
                    popup.dismiss();
                    item.action.run();
                });
            }
            col.addView(row);
        }
        col.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        int[] loc = new int[2];
        anchor.getLocationInWindow(loc);
        if (above) {
            int x = Math.max(dp(8), loc[0] + anchor.getWidth() - width);
            int y = Math.max(dp(8), loc[1] - col.getMeasuredHeight() - dp(8));
            popup.showAtLocation(anchor, Gravity.NO_GRAVITY, x, y);
        } else {
            popup.showAsDropDown(anchor, -(width - anchor.getWidth()), 0);
        }
    }

    private void showOverflowMenu(View anchor) {
        List<Item> items = new ArrayList<>();
        items.add(new Item("Edit title", IconView.Kind.EDIT, true, this::showEditDialog));
        boolean hasGenre = details != null && !details.genres.isEmpty();
        items.add(new Item("Find similar", IconView.Kind.SEARCH, true, () -> findRelated(
                hasGenre ? details.genres.get(0) : displayTitle())));
        items.add(new Item("Alternatives", IconView.Kind.REFRESH, true, () -> findRelated(displayTitle())));
        items.add(new Item("Open source website", IconView.Kind.GLOBE, true, this::openSourceWebsite));
        items.add(new Item("My rating", IconView.Kind.STAR, true, this::showRatingDialog));
        items.add(new Item("My note", IconView.Kind.BOOKMARK, true, this::showNoteDialog));
        showMenu(anchor, false, items);
    }

    private void showReadMenu() {
        boolean canRead = !chapters.isEmpty();
        List<Item> items = new ArrayList<>();
        items.add(new Item("Start from the beginning", IconView.Kind.PREV, canRead, this::startFromBeginning));
        boolean incognito = KageApp.get().prefs().incognito();
        items.add(new Item(incognito ? "Incognito mode: on" : "Incognito mode: off", IconView.Kind.GHOST, true, () -> {
            KageApp.get().prefs().setIncognito(!KageApp.get().prefs().incognito());
        }));
        items.add(new Item("Remove from history", IconView.Kind.TRASH, lastRead != null, this::removeFromHistory));
        items.add(new Item("Mark all as read", IconView.Kind.CHECK, canRead, () -> markChapters(new ArrayList<>(chapters), true)));
        items.add(new Item("Mark all as unread", IconView.Kind.CLOSE, canRead && readCount() > 0,
                () -> markChapters(new ArrayList<>(chapters), false)));
        items.add(new Item("Download", IconView.Kind.DOWNLOAD, true, this::showDownloadDialog));
        showMenu(readArrowBox, true, items);
    }

    private void showChapterMenu(final ChapterEntry c) {
        final boolean done = completed.contains(c.id);
        List<String> labels = new ArrayList<>();
        final List<Runnable> actions = new ArrayList<>();
        labels.add("Download selected chapters");
        actions.add(()->DownloadDialog.select(activity,entry,chapters,c.id));
        labels.add("Start reading here");
        actions.add(() -> openChapter(c.id, 0));
        labels.add(done ? "Mark as unread" : "Mark as read");
        actions.add(() -> markChapters(Collections.singletonList(c), !done));
        labels.add("Mark read up to here");
        actions.add(() -> {
            List<ChapterEntry> upTo = new ArrayList<>();
            for (ChapterEntry x : readingOrder()) {
                upTo.add(x);
                if (x.id.equals(c.id)) break;
            }
            markChapters(upTo, true);
        });
        labels.add("Download");
        actions.add(() -> DownloadDialog.show(activity, entry, java.util.Collections.singletonList(c), completed));
        Ui.dialog(activity).setTitle(c.name.isEmpty() ? "Chapter" : c.name)
                .setItems(labels.toArray(new String[0]), (d, which) -> actions.get(which).run()).show();
    }

    // --------------------------------------------------------------- dialogs

    private void showListsDialog() {
        final List<String> all = extras.allLists();
        final Set<String> picked = new LinkedHashSet<>(extras.listsOf(extrasKey));
        final boolean[] later = {extras.readLater(extrasKey)};

        final LinearLayout body = Ui.vertical(activity);
        body.setPadding(dp(20), dp(8), dp(20), dp(4));
        TextView name = Ui.text(activity, displayTitle(), 16, Ui.TEXT, true);
        name.setPadding(0, 0, 0, dp(8));
        body.addView(name);
        final LinearLayout checks = Ui.vertical(activity);
        body.addView(checks);
        renderListChecks(checks, all, picked);

        CheckBox laterBox = new CheckBox(activity);
        CircularSelectionDrawable.apply(laterBox);
        laterBox.setText("Read later");
        laterBox.setTextColor(Ui.TEXT);
        laterBox.setChecked(later[0]);
        laterBox.setOnCheckedChangeListener((b, on) -> later[0] = on);
        body.addView(laterBox);

        TextView add = Ui.text(activity, "New list…", 14, Ui.ACCENT, true);
        add.setPadding(0, dp(12), 0, dp(12));
        add.setOnClickListener(v -> promptNewList(all, picked, checks));
        body.addView(add);

        ScrollView sv = new ScrollView(activity);
        sv.addView(body);
        Ui.dialog(activity).setView(sv)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Done", (d, w) -> {
                    extras.setLists(extrasKey, picked);
                    extras.setReadLater(extrasKey, later[0]);
                    if (!picked.isEmpty()) ensureFavourite();
                    updateHeader();
                }).show();
    }

    private void renderListChecks(LinearLayout checks, List<String> all, final Set<String> picked) {
        checks.removeAllViews();
        for (final String list : all) {
            CheckBox box = new CheckBox(activity);
            CircularSelectionDrawable.apply(box);
            box.setText(list);
            box.setTextColor(Ui.TEXT);
            box.setChecked(picked.contains(list));
            box.setOnCheckedChangeListener((b, on) -> {
                if (on) picked.add(list); else picked.remove(list);
            });
            checks.addView(box);
        }
    }

    private void promptNewList(final List<String> all, final Set<String> picked, final LinearLayout checks) {
        final EditText input = new EditText(activity);
        input.setSingleLine(true);
        input.setHint("List name");
        input.setTextColor(Ui.TEXT);
        input.setHintTextColor(Ui.TEXT2);
        FrameLayout wrap = new FrameLayout(activity);
        wrap.setPadding(dp(20), dp(8), dp(20), 0);
        wrap.addView(input);
        Ui.dialog(activity).setTitle("New list").setView(wrap)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Add", (d, w) -> {
                    String n = input.getText().toString();
                    if (extras.addList(n)) {
                        String clean = n.replace('\n', ' ').trim();
                        all.clear();
                        all.addAll(extras.allLists());
                        picked.add(clean);
                        renderListChecks(checks, all, picked);
                    }
                }).show();
    }

    private void showRatingDialog() {
        final AlertDialog[] holder = new AlertDialog[1];
        LinearLayout row = Ui.horizontal(activity);
        row.setGravity(Gravity.CENTER);
        row.setPadding(dp(16), dp(20), dp(16), dp(8));
        int current = extras.rating(extrasKey);
        for (int i = 1; i <= 5; i++) {
            final int star = i;
            IconView s = new IconView(activity, i <= current ? IconView.Kind.STAR_FILLED : IconView.Kind.STAR,
                    i <= current ? Ui.ACCENT : Ui.TEXT2);
            s.setPadding(dp(6), dp(6), dp(6), dp(6));
            s.setContentDescription("Rate " + i + " of 5");
            s.setOnClickListener(v -> {
                extras.setRating(extrasKey, star);
                updateRating();
                if (holder[0] != null) holder[0].dismiss();
            });
            row.addView(s, new LinearLayout.LayoutParams(dp(48), dp(48)));
        }
        holder[0] = Ui.dialog(activity).setTitle("Your rating").setView(row)
                .setNegativeButton("Close", null)
                .setNeutralButton("Clear", (d, w) -> {
                    extras.setRating(extrasKey, 0);
                    updateRating();
                }).show();
    }

    private void showNoteDialog() {
        final EditText input = new EditText(activity);
        input.setHint("Anything you want to remember about this manga");
        input.setTextColor(Ui.TEXT);
        input.setHintTextColor(Ui.TEXT2);
        input.setMinLines(3);
        input.setGravity(Gravity.TOP | Gravity.START);
        input.setText(extras.note(extrasKey));
        FrameLayout wrap = new FrameLayout(activity);
        wrap.setPadding(dp(20), dp(8), dp(20), 0);
        wrap.addView(input);
        Ui.dialog(activity).setTitle("My note").setView(wrap)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save", (d, w) -> {
                    extras.setNote(extrasKey, input.getText().toString());
                    updateHeader();
                }).show();
    }

    private void showEditDialog() {
        final EditText input = new EditText(activity);
        input.setSingleLine(true);
        input.setTextColor(Ui.TEXT);
        input.setText(displayTitle());
        input.setSelection(input.getText().length());
        FrameLayout wrap = new FrameLayout(activity);
        wrap.setPadding(dp(20), dp(8), dp(20), 0);
        wrap.addView(input);
        Ui.dialog(activity).setTitle("Edit title")
                .setMessage("This only changes the title shown on this page.")
                .setView(wrap)
                .setNegativeButton("Cancel", null)
                .setNeutralButton("Reset", (d, w) -> {
                    extras.setCustomTitle(extrasKey, "");
                    updateHeader();
                    updateReadButton();
                })
                .setPositiveButton("Save", (d, w) -> {
                    extras.setCustomTitle(extrasKey, input.getText().toString());
                    updateHeader();
                    updateReadButton();
                }).show();
    }

    // ============================================================= adapters

    private static String numberText(ChapterEntry c) {
        if (Double.isNaN(c.number)) return "";
        return c.number == Math.floor(c.number) ? String.valueOf((long) c.number) : String.valueOf(c.number);
    }

    private static String chapterLabel(ChapterEntry c) {
        String n = numberText(c);
        return n.isEmpty() ? c.name : n;
    }

    private final class ChapterAdapter extends BaseAdapter {
        @Override public int getCount() { return shown.size(); }
        @Override public Object getItem(int i) { return shown.get(i); }
        @Override public long getItemId(int i) { return i; }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            ChapterEntry c = shown.get(position);
            LinearLayout row = Ui.horizontal(activity);
            row.setPadding(dp(20), dp(14), dp(20), dp(14));
            boolean done = completed.contains(c.id);
            boolean current = lastRead != null && c.id.equals(lastRead.chapterId);
            row.setMinimumHeight(dp(72));
            row.setBackground(Ui.interactive(activity, current ? Ui.PANEL_HI : 0x00000000, 0));
            // Unread chapters need no skip icon. Keep meaningful read/current status markers.
            if (done || current) {
                IconView marker = new IconView(activity, current ? IconView.Kind.PLAY : IconView.Kind.CHECK,
                        current ? Ui.ACCENT : Ui.TEXT2);
                marker.setPadding(dp(10), dp(10), dp(10), dp(10));
                marker.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                LinearLayout.LayoutParams markerLp = new LinearLayout.LayoutParams(dp(40), dp(40));
                markerLp.rightMargin = dp(8);
                row.addView(marker, markerLp);
            }


            LinearLayout labels = Ui.vertical(activity);
            TextView name = Ui.text(activity, c.name.isEmpty() ? "Chapter" : c.name, 14,
                    done ? Ui.TEXT2 : Ui.TEXT, current);
            name.setMaxLines(2);
            name.setEllipsize(TextUtils.TruncateAt.END);
            labels.addView(name);
            StringBuilder sub = new StringBuilder();
            String date = Format.date(c.uploadedAt);
            sub.append(date.isEmpty()?"Date unavailable":date);
            if (current) sub.append(sub.length() > 0 ? " · " : "").append("Last read");
            else if (done) sub.append(sub.length() > 0 ? " · " : "").append("Read");
            if (sub.length() > 0) {
                TextView metadata = Ui.text(activity, sub.toString(), 12, current ? Ui.ACCENT : Ui.TEXT2, false);
                metadata.setPadding(0,dp(5),0,0);labels.addView(metadata);
            }
            row.addView(labels, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));

            boolean fresh = !done && c.uploadedAt > 0 && System.currentTimeMillis() - c.uploadedAt < NEW_WINDOW_MS;
            if (fresh) {
                TextView badge = Ui.text(activity, "NEW", 10, Ui.PILL_TEXT, true);
                badge.setPadding(dp(8), dp(3), dp(8), dp(3));
                badge.setBackground(Ui.round(activity, Ui.PILL, 8));
                row.addView(badge, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            }
            row.setContentDescription((c.name.isEmpty() ? "Chapter" : c.name) + ", " + sub + (fresh ? ", new" : ""));
            row.setGravity(Gravity.CENTER_VERTICAL);
            return row;
        }
    }

    private final class PagesAdapter extends BaseAdapter {
        @Override public int getCount() { return pageUrls.size(); }
        @Override public Object getItem(int i) { return pageUrls.get(i); }
        @Override public long getItemId(int i) { return i; }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            int columns = 3;
            int spacing = dp(8);
            int available = parent.getWidth() > 0 ? parent.getWidth() - dp(32) : Ui.screenWidth(activity) - dp(32);
            int cellW = Math.max(dp(60), (available - spacing * (columns - 1)) / columns);
            int cellH = cellW * 3 / 2;
            FrameLayout cell = new FrameLayout(activity);
            cell.setLayoutParams(new android.widget.AbsListView.LayoutParams(cellW, cellH));
            ImageView thumb = new ImageView(activity);
            thumb.setScaleType(ImageView.ScaleType.CENTER_CROP);
            thumb.setBackground(Ui.round(activity, Ui.PANEL_HI, 12));
            thumb.setClipToOutline(true);
            cell.addView(thumb, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            KageApp app = KageApp.get();
            app.images().load(thumb, pageUrls.get(position), cellW, app.imageHeaders(entry.sourceId), null);
            TextView badge = Ui.text(activity, String.valueOf(position + 1), 12, Ui.TEXT, true);
            badge.setGravity(Gravity.CENTER);
            badge.setBackground(Ui.round(activity, withAlpha(Ui.BG, 0xDD), 12));
            FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(dp(26), dp(26), Gravity.BOTTOM | Gravity.END);
            blp.setMargins(0, 0, dp(6), dp(6));
            cell.addView(badge, blp);
            cell.setContentDescription("Page " + (position + 1));
            return cell;
        }
    }

    private final class BookmarkAdapter extends BaseAdapter {
        @Override public int getCount() { return bookmarks.size(); }
        @Override public Object getItem(int i) { return bookmarks.get(i); }
        @Override public long getItemId(int i) { return bookmarks.get(i).id; }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            BookmarkRecord b = bookmarks.get(position);
            LinearLayout row = Ui.horizontal(activity);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(16), dp(10), dp(16), dp(10));
            row.setMinimumHeight(dp(64));
            row.setBackground(Ui.interactive(activity, 0x00000000, 0));
            IconView icon = new IconView(activity, IconView.Kind.BOOKMARK, Ui.ACCENT);
            icon.setPadding(dp(10), dp(10), dp(10), dp(10));
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(40), dp(40));
            ilp.rightMargin = dp(8);
            row.addView(icon, ilp);
            LinearLayout labels = Ui.vertical(activity);
            String chapter = b.chapterName == null || b.chapterName.isEmpty() ? "Chapter" : b.chapterName;
            labels.addView(Ui.text(activity, chapter + " · page " + (b.pageIndex + 1), 15, Ui.TEXT, true));
            String sub = Format.date(b.createdAt);
            if (b.note != null && !b.note.isEmpty()) sub = (sub.isEmpty() ? "" : sub + " · ") + b.note;
            if (!sub.isEmpty()) labels.addView(Ui.text(activity, sub, 12, Ui.TEXT2, false));
            row.addView(labels, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            return row;
        }
    }

    // ================================================================ layout

    /** Wraps chips onto as many lines as they need. */
    private static final class FlowLayout extends ViewGroup {
        private final int hGap, vGap;

        FlowLayout(Context c, int hGap, int vGap) {
            super(c);
            this.hGap = hGap;
            this.vGap = vGap;
        }

        @Override
        protected void onMeasure(int widthSpec, int heightSpec) {
            int width = MeasureSpec.getSize(widthSpec);
            int maxW = width - getPaddingLeft() - getPaddingRight();
            int x = 0, y = 0, rowH = 0;
            for (int i = 0; i < getChildCount(); i++) {
                View c = getChildAt(i);
                if (c.getVisibility() == GONE) continue;
                c.measure(MeasureSpec.makeMeasureSpec(Math.max(0, maxW), MeasureSpec.AT_MOST),
                        MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
                int cw = c.getMeasuredWidth(), ch = c.getMeasuredHeight();
                if (x > 0 && x + cw > maxW) {
                    x = 0;
                    y += rowH + vGap;
                    rowH = 0;
                }
                x += cw + hGap;
                rowH = Math.max(rowH, ch);
            }
            int height = y + rowH + getPaddingTop() + getPaddingBottom();
            setMeasuredDimension(width, resolveSize(height, heightSpec));
        }

        @Override
        protected void onLayout(boolean changed, int l, int t, int r, int b) {
            int maxW = r - l - getPaddingLeft() - getPaddingRight();
            int x = 0, y = 0, rowH = 0;
            for (int i = 0; i < getChildCount(); i++) {
                View c = getChildAt(i);
                if (c.getVisibility() == GONE) continue;
                int cw = c.getMeasuredWidth(), ch = c.getMeasuredHeight();
                if (x > 0 && x + cw > maxW) {
                    x = 0;
                    y += rowH + vGap;
                    rowH = 0;
                }
                c.layout(getPaddingLeft() + x, getPaddingTop() + y,
                        getPaddingLeft() + x + cw, getPaddingTop() + y + ch);
                x += cw + hGap;
                rowH = Math.max(rowH, ch);
            }
        }
    }
}
