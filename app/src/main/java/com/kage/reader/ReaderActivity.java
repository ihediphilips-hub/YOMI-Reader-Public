package com.kage.reader;

import android.app.Activity;
import android.app.Dialog;
import android.content.DialogInterface;
import android.content.pm.ActivityInfo;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.widget.AbsListView;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.SeekBar;

import com.kage.reader.core.Async;
import com.kage.reader.core.ImageLoader;
import com.kage.reader.core.Prefs;
import com.kage.reader.core.ReaderSession;
import com.kage.reader.database.KageDatabase;
import com.kage.reader.database.MangaRecord;
import com.kage.reader.database.ProgressRecord;
import com.kage.reader.sources.CancellationToken;
import com.kage.reader.sources.ChapterEntry;
import com.kage.reader.sources.ChapterOrder;
import com.kage.reader.sources.MangaSource;
import com.kage.reader.sources.SourceException;
import com.kage.reader.ui.IconView;
import com.kage.reader.ui.ReaderSettingsView;
import com.kage.reader.ui.Ui;

import java.util.ArrayList;
import java.util.List;

/**
 * Chapter reader: vertical scroll (webtoon) or horizontal pages (LTR/RTL), tap zones, progress saving,
 * bookmarks, chapter navigation and live reader settings. History is written only once pages have loaded.
 */
public class ReaderActivity extends Activity {
    public static final String EXTRA_SOURCE_ID = "source_id";
    public static final String EXTRA_MANGA_ID = "manga_id";
    public static final String EXTRA_TITLE = "title";
    public static final String EXTRA_COVER = "cover";
    public static final String EXTRA_CHAPTER_ID = "chapter_id";
    public static final String EXTRA_START_OFFSET = "start_offset";
    private int requestedOffset;
    private boolean openingChapter;
    private final com.kage.reader.ui.ReaderBoundaryGesture boundaryGesture = new com.kage.reader.ui.ReaderBoundaryGesture();
    private int restorePage = -1, restoreOffset;
    public static final String EXTRA_OFFLINE_ONLY = "offline_only";
    private boolean offlineOnly;
    public static final String EXTRA_START_PAGE = "start_page";

    private static final class Boot {
        List<ChapterEntry> chapters;
        int index;
        List<String> pages;
        long mangaId;
        ProgressRecord progress;
    }

    private KageApp app;
    private MangaSource source;
    private String sourceId;
    private String mangaKey;
    private String title;
    private String cover;
    private String firstChapterId;
    private int requestedPage;

    private List<ChapterEntry> chapters;
    private int chapterIndex = -1;
    private List<String> pages = new ArrayList<>();
    private int currentPage = 0;
    private final java.util.TreeMap<Integer,Integer> segmentChapters=new java.util.TreeMap<>();
    private final java.util.Map<String,Integer> pageHeights=new java.util.HashMap<>();
    private PageAdapter verticalAdapter;
    private boolean appending;private int appendFailedIndex=-1;
    private int localPage(){return com.kage.reader.core.ReaderGeometry.localPage(segmentChapters,currentPage);}
    private int localPageCount(){return com.kage.reader.core.ReaderGeometry.pageCount(segmentChapters,currentPage,pages.size());}
    private void syncChapter(){java.util.Map.Entry<Integer,Integer> entry=segmentChapters.floorEntry(currentPage);if(entry!=null&&chapterIndex!=entry.getValue()){int previousStart=-1;for(java.util.Map.Entry<Integer,Integer> old:segmentChapters.entrySet())if(old.getValue()==chapterIndex)previousStart=old.getKey();if(entry.getKey()>previousStart)saveSegmentEnd(chapterIndex);chapterIndex=entry.getValue();ChapterEntry chapter=chapters.get(chapterIndex);chapterTitleView.setText(chapter.name.isEmpty()?"Chapter":chapter.name);updateChapterButtons();}}
    private void saveSegmentEnd(int idx){if(idx<0||chapters==null||app.prefs().incognito())return;for(java.util.Map.Entry<Integer,Integer> entry:segmentChapters.entrySet())if(entry.getValue()==idx){Integer end=segmentChapters.higherKey(entry.getKey());int count=(end==null?pages.size():end)-entry.getKey();ChapterEntry c=chapters.get(idx);long id=mangaLocalId;Async.io(()->{try{KageApp.get().db().recordReading(id,c.id,c.name,count-1,count,true,"vertical","ltr");}catch(RuntimeException ignored){}});break;}}

    private long mangaLocalId = -1;
    private boolean newestFirst = true;

    private int loadGeneration = 0;
    private CancellationToken token = new CancellationToken();
    private boolean controlsVisible = true;

    private FrameLayout root;
    private FrameLayout holder;
    private LinearLayout topBar;
    private LinearLayout bottomBar;
    private TextView titleView;
    private TextView counter;
    private TextView chapterTitleView;
    private SeekBar pageSeek;
    private int seekChapterStart,seekChapterCount;
    private boolean seekingPage;
    private IconView prevChapter;
    private IconView nextChapter;
    private ImageView pageImage;
    private TextView pageStatus;
    private View pageSpinner;
    private ImageLoader.ReaderPages readerPages;
    private int renderGeneration;
    private ListView verticalList;
    private TextView badge;
    private IconView moreButton;
    private View overlay;
    private int insetTop;
    private int insetBottom;
    private int modeOverride = -1;
    private int rotateOverride = -1;
    private boolean stripChecked;
    private boolean announceChapter;
    private int lastRenderSig = -1;
    private boolean autoScrolling;
    private String readerMessage;
    private boolean readerRetry;
    private boolean readerLoading = true;
    private boolean readerDark;
    private final Handler handler = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Ui.applyTheme(this);
        app = KageApp.get();
        sourceId = getIntent().getStringExtra(EXTRA_SOURCE_ID);
        mangaKey = getIntent().getStringExtra(EXTRA_MANGA_ID);
        title = getIntent().getStringExtra(EXTRA_TITLE);
        cover = getIntent().getStringExtra(EXTRA_COVER);
        firstChapterId = getIntent().getStringExtra(EXTRA_CHAPTER_ID);
        requestedPage = getIntent().getIntExtra(EXTRA_START_PAGE, -1);
        requestedOffset = getIntent().getIntExtra(EXTRA_START_OFFSET, 0);
        offlineOnly = getIntent().getBooleanExtra(EXTRA_OFFLINE_ONLY, false);
        source = sourceId == null ? null : app.registry().getConnector(sourceId);
        if (title == null) title = "";
        modeOverride = (sourceId == null || mangaKey == null) ? -1 : app.prefs().readingModeFor(modeKey());
        newestFirst = !offlineOnly && (source == null || source.getInfo().chapterOrder == ChapterOrder.NEWEST_FIRST);

        if (Build.VERSION.SDK_INT >= 30) getWindow().setDecorFitsSystemWindows(false);
        buildUi();
        setContentView(root);
        applyReaderPrefs();

        if (mangaKey == null || sourceId == null) {
            showMessage("This source is not available in this version of Yomi.", false);
            return;
        }
        openChapter(-1, requestedPage);
    }

    // ------------------------------------------------------------------ UI

    private void buildUi() {
        readerDark = Ui.isDark();
        root = new FrameLayout(this);
        root.setBackgroundColor(Ui.BG);
        holder = new FrameLayout(this);
        root.addView(holder, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        topBar = Ui.horizontal(this);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setBackgroundColor(Ui.BG);
        IconView back = Ui.barIcon(this, IconView.Kind.BACK, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
        topBar.addView(back);
        titleView = Ui.text(this, title, 15, Ui.TEXT, true);
        titleView.setSingleLine(true);
        titleView.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout readingTitle = Ui.vertical(this);
        readingTitle.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
        readingTitle.addView(titleView);
        chapterTitleView = Ui.text(this, "Loading chapter…", 12, Ui.TEXT2, false);
        chapterTitleView.setSingleLine(true);
        chapterTitleView.setEllipsize(TextUtils.TruncateAt.END);
        readingTitle.addView(chapterTitleView);
        topBar.addView(readingTitle, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        topBar.addView(Ui.barIcon(this, IconView.Kind.BOOKMARK, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                addBookmark();
            }
        }));
        root.addView(topBar, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP));

        bottomBar = Ui.vertical(this);
        bottomBar.setGravity(Gravity.CENTER_HORIZONTAL);
        android.graphics.drawable.GradientDrawable readerPill = Ui.round(this, Ui.BG, 28);
        // Black outline keeps the light reader controls visible against white page artwork.
        readerPill.setStroke(Math.max(1, Ui.dp(this, 1)), Ui.isDark() ? Ui.TEXT2 : android.graphics.Color.BLACK);
        bottomBar.setBackground(readerPill);
        bottomBar.setPadding(Ui.dp(this, 8), Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 4));
        prevChapter = Ui.barIcon(this, IconView.Kind.PREV, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                goChapter(-1);
            }
        });
        nextChapter = Ui.barIcon(this, IconView.Kind.NEXT, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                goChapter(1);
            }
        });
        prevChapter.setContentDescription("Previous chapter");
        nextChapter.setContentDescription("Next chapter");
        counter = Ui.text(this, "", 13, Ui.TEXT, true);
        counter.setGravity(Gravity.CENTER);
        counter.setPadding(Ui.dp(this, 14), Ui.dp(this, 5), Ui.dp(this, 14), Ui.dp(this, 5));
        counter.setBackground(Ui.round(this, Ui.PANEL_HI, 14));
        bottomBar.addView(counter, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout controlRow = Ui.horizontal(this);
        controlRow.setGravity(Gravity.CENTER_VERTICAL);
        controlRow.addView(prevChapter);
        pageSeek = new SeekBar(this);
        pageSeek.setTag("reader-page-seek");
        pageSeek.setMinimumHeight(Ui.dp(this, 48));
        pageSeek.setPadding(Ui.dp(this, 16), 0, Ui.dp(this, 16), 0);
        pageSeek.setProgressTintList(android.content.res.ColorStateList.valueOf(Ui.CONTROL));
        pageSeek.setThumbTintList(android.content.res.ColorStateList.valueOf(Ui.CONTROL));
        pageSeek.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(Ui.PANEL_HI));
        pageSeek.setEnabled(false);
        pageSeek.setContentDescription("Page position");
        pageSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onStartTrackingTouch(SeekBar seek) {
                seekChapterStart=currentPage-localPage();seekChapterCount=localPageCount();seekingPage = true;
            }
            @Override public void onProgressChanged(SeekBar seek, int position, boolean fromUser) {
                if (fromUser && !pages.isEmpty()) {
                    int count=seekingPage?seekChapterCount:localPageCount();
                    counter.setText((position + 1) + " / " + count);
                    if(badge!=null)badge.setText((position + 1)+" / "+count);
                }
                // Keyboard/accessibility changes have no touch-stop event; they navigate directly.
                if (fromUser && !seekingPage) navigateToPage(com.kage.reader.core.ReaderGeometry.sliderTarget(currentPage-localPage(),position,localPageCount()));
            }
            @Override public void onStopTrackingTouch(SeekBar seek) {
                seekingPage = false;
                navigateToPage(com.kage.reader.core.ReaderGeometry.sliderTarget(seekChapterStart,seek.getProgress(),seekChapterCount));
            }
        });
        controlRow.addView(pageSeek, new LinearLayout.LayoutParams(0, Ui.dp(this, 48), 1));
        controlRow.addView(nextChapter);
        moreButton = Ui.barIcon(this, IconView.Kind.MORE, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showMenu();
            }
        });
        moreButton.setContentDescription("Reader menu");
        controlRow.addView(moreButton);
        bottomBar.addView(controlRow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM);
        blp.setMargins(Ui.dp(this, 12), 0, Ui.dp(this, 12), Ui.dp(this, 12));
        root.addView(bottomBar, blp);

        badge = Ui.text(this, "", 12, Ui.TEXT, true);
        badge.setPadding(Ui.dp(this, 10), Ui.dp(this, 4), Ui.dp(this, 10), Ui.dp(this, 4));
        badge.setBackground(Ui.round(this, Ui.PANEL, 12));
        badge.setVisibility(View.GONE);
        FrameLayout.LayoutParams bdl = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM | Gravity.END);
        bdl.setMargins(0, 0, Ui.dp(this, 16), Ui.dp(this, 16));
        root.addView(badge, bdl);

        root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override
            public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
                int t;
                int b;
                if (Build.VERSION.SDK_INT >= 30) {
                    android.graphics.Insets i = insets.getInsets(WindowInsets.Type.systemBars()
                            | WindowInsets.Type.displayCutout());
                    t = i.top;
                    b = i.bottom;
                } else {
                    t = insets.getSystemWindowInsetTop();
                    b = insets.getSystemWindowInsetBottom();
                }
                insetTop = t;
                insetBottom = b;
                topBar.setPadding(0, t, 0, 0);
                FrameLayout.LayoutParams barLp = (FrameLayout.LayoutParams) bottomBar.getLayoutParams();
                barLp.bottomMargin = b + Ui.dp(ReaderActivity.this, 12);
                bottomBar.setLayoutParams(barLp);
                FrameLayout.LayoutParams badgeLp = (FrameLayout.LayoutParams) badge.getLayoutParams();
                badgeLp.bottomMargin = b + Ui.dp(ReaderActivity.this, 16);
                badge.setLayoutParams(badgeLp);
                if (overlay != null) overlay.setPadding(0, t, 0, b);
                return insets;
            }
        });
        updateChapterButtons();
    }

    private void showMessage(String message, boolean retry) {
        readerMessage = message;
        readerRetry = retry;
        readerLoading = false;
        boundaryGesture.cancel();
        holder.removeAllViews();
        verticalList = null;
        pageImage = null;
        pageSeek.setEnabled(false);
        FrameLayout.LayoutParams lp = Ui.center();
        holder.addView(Ui.errorState(this, message, retry ? new Runnable() {
            @Override
            public void run() {
                openChapter(chapterIndex, -1);
            }
        } : null), lp);
    }

    private void showLoading() {
        readerMessage = null;
        readerLoading = true;
        pageSeek.setEnabled(false);
        counter.setText("Loading pages…");
        chapterTitleView.setText("Loading chapter…");
        holder.removeAllViews();
        verticalList = null;
        pageImage = null;
        holder.addView(Ui.spinner(this), Ui.center());
    }

    private void setControlsVisible(boolean visible) {
        controlsVisible = visible;
        int v = visible ? View.VISIBLE : View.GONE;
        topBar.setVisibility(v);
        bottomBar.setVisibility(v);
        applyImmersive(!visible && app.prefs().readerFullscreen());
        updateBadge();
    }

    @SuppressWarnings("deprecation")
    private void applyImmersive(boolean hide) {
        if (Build.VERSION.SDK_INT >= 30) {
            WindowInsetsController c = getWindow().getInsetsController();
            if (c == null) return;
            if (hide) {
                c.hide(WindowInsets.Type.systemBars());
                c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            } else {
                c.show(WindowInsets.Type.systemBars());
            }
        } else {
            getWindow().getDecorView().setSystemUiVisibility(hide
                    ? (View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                    | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY)
                    : ((Ui.isDark() ? 0 : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR)
                    | (!Ui.isDark() && Build.VERSION.SDK_INT >= 26 ? View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR : 0)));
        }
    }

    private void toggleControls() {
        if (autoScrolling) {
            stopAutoScroll();
            ;
            return;
        }
        setControlsVisible(!controlsVisible);
    }

    private void updateChapterButtons() {
        boolean hasPrevious = adjacentIndex(-1) >= 0;
        boolean hasNext = adjacentIndex(1) >= 0;
        prevChapter.setAlpha(hasPrevious ? 1f : 0.35f);
        nextChapter.setAlpha(hasNext ? 1f : 0.35f);
        // Chapter boundaries are quiet; chapter controls still enforce navigation bounds.
    }

    private void updateCounter() {
        syncChapter();
        counter.setText(pages.isEmpty() ? "" : (localPage() + 1) + " / " + localPageCount());
        if (badge != null) badge.setText(pages.isEmpty() ? "" : (localPage() + 1) + " / " + localPageCount());
        if (pageSeek != null && !seekingPage) {
            int count=localPageCount();
            pageSeek.setMax(com.kage.reader.core.ReaderGeometry.sliderMax(segmentChapters,currentPage,pages.size()));
            pageSeek.setProgress(com.kage.reader.core.ReaderGeometry.sliderProgress(segmentChapters,currentPage,pages.size()));
            pageSeek.setEnabled(count>1 && (pageImage != null || verticalList != null));
            pageSeek.setContentDescription("Page " + (pages.isEmpty()?0:localPage()+1) + " of " + count);
        }
    }

    // --------------------------------------------------------------- loading

    /** Loads a chapter. index < 0 means "find the chapter named by the intent". */
    private void openChapter(final int index, final int startPage) {
        appending=false;appendFailedIndex=-1;segmentChapters.clear();pageHeights.clear();
        openingChapter = true;
        restorePage = -1;
        if (readerPages != null) { readerPages.close(); readerPages = null; }
        loadGeneration++;
        final int gen = loadGeneration;
        // Cancel any previous chapter request immediately; stale source requests must not
        // continue consuming network/CPU after the reader has moved to another chapter.
        if (token != null) token.cancel();
        token = new CancellationToken().allowInteractiveVerification();
        final CancellationToken requestToken = token;
        stopAutoScroll();
        showLoading();
        final List<ChapterEntry> known = chapters;
        final MangaSource src = source;
        Async.run(new Async.Work<Boot>() {
            @Override
            public Boot run() throws Exception {
                Boot b = new Boot();
                List<ChapterEntry> list = offlineOnly ? com.kage.reader.core.DownloadManager.get().offlineChapters(sourceId, mangaKey) : known;
                if (list == null) list = ReaderSession.get(sourceId, mangaKey);
                if (list == null) {
                    com.kage.reader.core.DownloadManager.Job saved=com.kage.reader.core.DownloadManager.get().find(sourceId,mangaKey,firstChapterId);
                    if(src==null || (saved!=null&&com.kage.reader.core.DownloadManager.DONE.equals(saved.status)))list=com.kage.reader.core.DownloadManager.get().offlineChapters(sourceId,mangaKey);
                }
                if (list == null && src != null) list = src.getChapters(mangaKey, requestToken);
                if (list == null) throw SourceException.parse("Chapter list is unavailable", null);
                List<ChapterEntry> valid = new ArrayList<>();
                for (ChapterEntry chapter : list) if (chapter != null && chapter.id != null) valid.add(chapter);
                list = valid;
                int idx = index;
                if (idx < 0) {
                    for (int i = 0; i < list.size(); i++) {
                        if (list.get(i).id.equals(firstChapterId)) {
                            idx = i;
                            break;
                        }
                    }
                }
                if (idx < 0 || idx >= list.size()) throw SourceException.parse("Chapter not found", null);
                ChapterEntry chapter = list.get(idx);
                List<String> urls = com.kage.reader.core.DownloadManager.get().offlinePages(sourceId, mangaKey, chapter.id);
                if (urls == null) {
                    if(offlineOnly || src==null)throw new java.io.IOException("This chapter is not saved locally. Restore the archive or download it again.");
                    urls = src.getPages(mangaKey, chapter.id, requestToken);
                }
                if (urls == null || urls.isEmpty()) throw SourceException.parse("The source returned no pages", null);
                KageDatabase db = KageApp.get().db();
                MangaRecord record = new MangaRecord(sourceId, mangaKey, title);
                record.coverUrl = cover;
                b.mangaId = db.upsertManga(record);
                b.progress = db.getProgress(b.mangaId, chapter.id);
                b.chapters = list;
                b.index = idx;
                b.pages = urls;
                return b;
            }
        }, new Async.Done<Boot>() {
            @Override
            public void done(Boot b, Exception error) {
                if (isFinishing() || isDestroyed() || gen != loadGeneration) return;
                openingChapter = false;
                if (error != null) {
                    SourceException se = SourceException.wrap(error);
                    if (se.kind == SourceException.Kind.CANCELLED) return;
                    showMessage(se.userMessage(), true);
                    return;
                }
                chapters = b.chapters;
                chapterIndex = b.index;
                pages = new ArrayList<>(b.pages);segmentChapters.put(0,b.index);
                mangaLocalId = b.mangaId;
                int start = startPage;
                if (start < 0) start = (b.progress != null && !b.progress.completed) ? b.progress.pageIndex : 0;
                currentPage = Math.max(0, Math.min(start, pages.size() - 1));
                if (offlineOnly && requestedOffset > 0) { restorePage = currentPage; restoreOffset = requestedOffset; requestedOffset = 0; }
                ChapterEntry c = chapters.get(chapterIndex);
                titleView.setText(title);
                chapterTitleView.setText(c.name.isEmpty() ? "Chapter" : c.name);
                announceChapter = false;
                updateChapterButtons();
                render();
                saveProgress();
            }
        });
    }

    private int adjacentIndex(int direction) {
        if (chapters == null || chapterIndex < 0) return -1;
        int next = newestFirst ? chapterIndex - direction : chapterIndex + direction;
        return next >= 0 && next < chapters.size() ? next : -1;
    }

    private void goChapter(int direction) {
        if (openingChapter) return;
        int idx = adjacentIndex(direction);
        if (idx < 0) {
            return;
        }
        saveProgress();
        announceChapter = true;
        openChapter(idx, direction < 0 ? Integer.MAX_VALUE : 0);
    }

    // ------------------------------------------------------------- rendering

    private void render() {
        readerMessage = null;
        readerLoading = false;
        if(effectiveMode()!=2&&segmentChapters.size()>1){int start=currentPage-localPage(),count=localPageCount();pages=new ArrayList<>(pages.subList(start,start+count));currentPage-=start;segmentChapters.clear();segmentChapters.put(0,chapterIndex);}
        if (readerPages != null) readerPages.close();
        pageHeights.clear();renderGeneration++;
        holder.removeAllViews();
        verticalList = null;
        pageImage = null;
        pageSpinner = null;
        lastRenderSig = renderSignature();
        holder.setBackgroundColor(backgroundColor());
        if (pages.isEmpty()) {
            holder.addView(Ui.emptyChibi(this, "No pages in this chapter."), Ui.center());
            return;
        }
        int imageWidth = effectiveMode() != 2 && app.prefs().readerFit() == Prefs.FIT_ORIGINAL ? 0 : Ui.screenWidth(this);
        readerPages = app.images().readerPages(pages, imageWidth, app.imageHeaders(sourceId));
        if (effectiveMode() == 2) renderVertical();
        else renderHorizontal();
        updateCounter();
        updateBadge();
    }

    private void renderVertical() {
        final int width = Ui.screenWidth(this);
        verticalList = new ListView(this);
        verticalList.setDivider(null);
        verticalList.setBackgroundColor(backgroundColor());
        verticalAdapter=new PageAdapter(width);verticalList.setAdapter(verticalAdapter);
        verticalList.setSelectionFromTop(currentPage, 0);
        verticalList.setOnTouchListener((v, event) -> {
            if (openingChapter || pages.isEmpty()) return false;
            boolean atStart = !verticalList.canScrollVertically(-1);
            boolean atEnd = !verticalList.canScrollVertically(1);
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) boundaryGesture.begin(event.getX(), event.getY(), atStart, atEnd);
            else if (action == MotionEvent.ACTION_MOVE) boundaryGesture.move(event.getX(), event.getY(), atStart, atEnd);
            else if (action == MotionEvent.ACTION_POINTER_DOWN || action == MotionEvent.ACTION_CANCEL) boundaryGesture.cancel();
            else if (action == MotionEvent.ACTION_UP) {
                int direction = boundaryGesture.finish(event.getX(), event.getY(), Ui.dp(this, 88));
                if (direction != 0) {
                    if(direction>0){appendFailedIndex=-1;prefetchNextChapter();return true;}
                    verticalList.smoothScrollBy(0, 0);
                    goChapter(direction);
                    return true;
                }
            }
            return false;
        });
        verticalList.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> p, View v, int position, long id) {
                toggleControls();
            }
        });
        verticalList.setOnScrollListener(new AbsListView.OnScrollListener() {
            @Override
            public void onScrollStateChanged(AbsListView view, int state) {
                if (state == SCROLL_STATE_IDLE) saveProgress();
            }

            @Override
            public void onScroll(AbsListView view, int first, int visible, int total) {
                if (total == 0) return;
                int page = first;
                if (page != currentPage) {
                    currentPage = page;
                    updateCounter();
                }
                updatePageSpinner();prefetchNextChapter();
            }
        });
        holder.addView(verticalList, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        pageSpinner = Ui.spinner(this);
        pageSpinner.setContentDescription("Loading chapter pages");
        pageSpinner.setTag("reader-page-spinner");
        holder.addView(pageSpinner, new FrameLayout.LayoutParams(Ui.dp(this, 44), Ui.dp(this, 44), Gravity.CENTER));
        verticalList.post(()->{updatePageSpinner();prefetchNextChapter();});
    }

    /** A single indicator for the visible viewport; loaded artwork is never covered by a global wait. */
    private void updatePageSpinner() {
        if (pageSpinner == null || verticalList == null) return;
        // Only show a viewport indicator when there is no loaded artwork at all.
        boolean pending=false,artwork=false;
        for(int i=0;i<verticalList.getChildCount();i++){View child=verticalList.getChildAt(i);if(child.isActivated())pending=true;if(child instanceof FrameLayout){View v=((FrameLayout)child).getChildAt(0);if(v instanceof ImageView&&((ImageView)v).getDrawable()!=null)artwork=true;}}
        pageSpinner.setVisibility(pending&&!artwork?View.VISIBLE:View.GONE);
    }

    private final class PageAdapter extends BaseAdapter {
        private final int width;

        PageAdapter(int width) {
            this.width = width;
        }

        @Override public int getCount() { return pages.size(); }
        @Override public Object getItem(int i) { return pages.get(i); }
        @Override public long getItemId(int i) { return i; }

        @Override
        public View getView(final int position, View convertView, ViewGroup parent) {
            FrameLayout row;
            final ImageView image;
            final TextView status;
            if (convertView == null) {
                row = new FrameLayout(ReaderActivity.this);
                image = new ImageView(ReaderActivity.this);
                image.setAdjustViewBounds(true);
                image.setScaleType(ImageView.ScaleType.FIT_CENTER);
                row.addView(image, new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                status = Ui.text(ReaderActivity.this, "", 14, Ui.TEXT2, false);
                status.setGravity(Gravity.CENTER);
                row.addView(status, new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
                row.setTag(new View[]{image, status});
            } else {
                row = (FrameLayout) convertView;
                View[] v = (View[]) row.getTag();
                image = (ImageView) v[0];
                status = (TextView) v[1];
            }
            bindPage(image, status, position, false);
            return row;
        }

        private void bindPage(final ImageView image, final TextView status, final int position, boolean retry) {
            final int generation = renderGeneration;
            final View row = (View) image.getParent();
            String url=pages.get(position);Bitmap hit=readerPages.cached(position);
            int known=readerPages.height(position,width);int height=pageHeights.getOrDefault(url,hit==null?(known>0?known:Math.max(1,holder.getHeight())):com.kage.reader.core.ReaderGeometry.scaledHeight(width,hit.getWidth(),hit.getHeight()));
            row.setLayoutParams(new AbsListView.LayoutParams(-1,height));image.setLayoutParams(new FrameLayout.LayoutParams(-1,height));image.setMinimumHeight(0);
            if(!retry&&url.equals(image.getTag())&&image.getDrawable()!=null){row.setActivated(false);status.setVisibility(View.GONE);return;}
            row.setActivated(hit==null);
            status.setText("");
            status.setOnClickListener(null);
            status.setClickable(false);
            status.setVisibility(View.GONE);
            if (verticalList != null) verticalList.post(ReaderActivity.this::updatePageSpinner);
            readerPages.load(image, position,
                    new ImageLoader.Listener() {
                        @Override
                        public void onLoaded(Bitmap bitmap) {
                            if (generation != renderGeneration) return;
                            row.setActivated(false);
                            int h=com.kage.reader.core.ReaderGeometry.scaledHeight(width,bitmap.getWidth(),bitmap.getHeight());
                            pageHeights.put(pages.get(position),h);
                            if(row.getLayoutParams().height!=h){int anchor=verticalList==null?0:verticalList.getFirstVisiblePosition();View top=verticalList==null?null:verticalList.getChildAt(0);int y=top==null?0:top.getTop();row.setLayoutParams(new AbsListView.LayoutParams(-1,h));image.setLayoutParams(new FrameLayout.LayoutParams(-1,h));if(verticalList!=null&&position<=anchor)verticalList.setSelectionFromTop(anchor,y);}
                            image.setMinimumHeight(0);
                            status.setVisibility(View.GONE);
                            updatePageSpinner();
                            if (restorePage == position && verticalList != null) {
                                int page = restorePage, offset = restoreOffset;
                                restorePage = -1;
                                verticalList.post(() -> { if (generation == renderGeneration && verticalList != null) verticalList.setSelectionFromTop(page, -offset); });
                            }
                        }

                        @Override
                        public void onError(Exception error) {
                            if (generation != renderGeneration) return;
                            row.setActivated(false);
                            updatePageSpinner();
                            status.setVisibility(View.VISIBLE);
                            status.setText("Page " + (position + 1) + " failed to load — tap to retry");
                            status.setTextColor(Ui.ERROR);
                            status.setOnClickListener(new View.OnClickListener() {
                                @Override
                                public void onClick(View v) {
                                    status.setTextColor(Ui.TEXT2);
                                    bindPage(image, status, position, true);
                                }
                            });
                        }
                    }, retry);
        }
    }

    /** Prepare and append the next chapter in place. No chapter spinner, new ListView or scroll reset. */
    private void prefetchNextChapter(){if(verticalList==null||openingChapter||appending||chapters==null||segmentChapters.isEmpty())return;int last=segmentChapters.lastEntry().getValue();int next=newestFirst?last-1:last+1;if(next<0||next>=chapters.size()||appendFailedIndex==next)return;int visible=Math.max(0,verticalList.getLastVisiblePosition());if(pages.size()-visible>8)return;appending=true;int gen=loadGeneration;CancellationToken request=token;ChapterEntry chapter=chapters.get(next);Async.run(()->{List<String> urls=com.kage.reader.core.DownloadManager.get().offlinePages(sourceId,mangaKey,chapter.id);if(urls==null){if(offlineOnly||source==null)throw new java.io.IOException("Next chapter is not saved locally");urls=source.getPages(mangaKey,chapter.id,request);}if(urls==null||urls.isEmpty())throw new java.io.IOException("Next chapter returned no pages");return urls;},(urls,error)->{if(isFinishing()||isDestroyed()||gen!=loadGeneration)return;appending=false;if(effectiveMode()!=2||verticalList==null)return;if(error!=null){appendFailedIndex=next;return;}int start=pages.size();segmentChapters.put(start,next);pages.addAll(urls);if(readerPages!=null)readerPages.append(urls);if(verticalAdapter!=null&&verticalList!=null){int anchor=verticalList.getFirstVisiblePosition();View top=verticalList.getChildAt(0);int y=top==null?0:top.getTop();verticalAdapter.notifyDataSetChanged();verticalList.setSelectionFromTop(anchor,y);}updateCounter();});}

    private void renderHorizontal() {
        FrameLayout page = new FrameLayout(this);
        pageImage = new ImageView(this);
        pageImage.setScaleType(app.prefs().readerFit() == Prefs.FIT_ORIGINAL
                ? ImageView.ScaleType.CENTER : ImageView.ScaleType.FIT_CENTER);
        page.addView(pageImage, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        pageStatus = Ui.text(this, "", 14, Ui.TEXT2, false);
        pageStatus.setGravity(Gravity.CENTER);
        page.addView(pageStatus, Ui.center());
        pageSpinner = Ui.spinner(this);
        pageSpinner.setContentDescription("Loading chapter page");
        pageSpinner.setTag("reader-page-spinner");
        page.addView(pageSpinner, new FrameLayout.LayoutParams(Ui.dp(this, 44), Ui.dp(this, 44), Gravity.CENTER));

        final GestureDetector detector = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onDown(MotionEvent e) {
                return true;
            }

            @Override
            public boolean onSingleTapUp(MotionEvent e) {
                if (autoScrolling || !app.prefs().tapTurn()) {
                    toggleControls();
                    return true;
                }
                boolean rtl = effectiveMode() == 1;
                int leftDelta = rtl ? 1 : -1;
                if (app.prefs().flipTaps()) leftDelta = -leftDelta;
                float x = e.getX();
                float w = holder.getWidth();
                if (x < w * 0.3f) step(leftDelta);
                else if (x > w * 0.7f) step(-leftDelta);
                else toggleControls();
                return true;
            }

            @Override
            public boolean onFling(MotionEvent e1, MotionEvent e2, float vx, float vy) {
                if (e1 == null || e2 == null || openingChapter) return false;
                float dx = e2.getX() - e1.getX(), dy = e2.getY() - e1.getY();
                if (Math.abs(dy) > Math.abs(dx) * 1.4f && Math.abs(dy) > Ui.dp(ReaderActivity.this, 88)) {
                    if (dy < 0 && currentPage == pages.size() - 1) { goChapter(1); return true; }
                    if (dy > 0 && currentPage == 0) { goChapter(-1); return true; }
                }
                if (Math.abs(vx) > Math.abs(vy) && Math.abs(vx) > 800) {
                    boolean rtl = effectiveMode() == 1;
                    if (vx < 0) step(rtl ? -1 : 1);
                    else step(rtl ? 1 : -1);
                }
                return true;
            }
        });
        page.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent event) {
                return detector.onTouchEvent(event);
            }
        });
        holder.addView(page, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        showPage(currentPage);
    }

    private void showPage(final int index) { showPage(index, false); }

    private void showPage(final int index, boolean retry) {
        if (pageImage == null || index < 0 || index >= pages.size()) return;
        currentPage = index;
        updateCounter();
        final int width = app.prefs().readerFit() == Prefs.FIT_ORIGINAL ? 0 : Ui.screenWidth(this);
        pageStatus.setTextColor(Ui.TEXT2);
        final int generation = renderGeneration;
        pageStatus.setText("");
        pageStatus.setVisibility(View.GONE);
        pageSpinner.setVisibility(View.VISIBLE);
        pageStatus.setOnClickListener(null);
        pageStatus.setClickable(false);
        readerPages.load(pageImage, index,
                new ImageLoader.Listener() {
                    @Override
                    public void onLoaded(Bitmap bitmap) {
                        if (generation != renderGeneration || currentPage != index) return;
                        pageSpinner.setVisibility(View.GONE);
                        pageStatus.setVisibility(View.GONE);
                        detectStrip(bitmap);
                    }

                    @Override
                    public void onError(Exception error) {
                        if (generation != renderGeneration || currentPage != index) return;
                        pageSpinner.setVisibility(View.GONE);
                        pageStatus.setVisibility(View.VISIBLE);
                        pageStatus.setTextColor(Ui.ERROR);
                        pageStatus.setText("Page " + (index + 1) + " failed to load — tap here to retry");
                        pageStatus.setOnClickListener(new View.OnClickListener() {
                            @Override
                            public void onClick(View v) {
                                showPage(index, true);
                            }
                        });
                    }
                }, retry);
        saveProgress();
    }

    /** Uses the existing rendering and saved-position paths in both supported reader modes. */
    private void navigateToPage(int target) {
        if (!pageSeek.isEnabled() || pages.isEmpty()) return;
        int page = Math.max(0, Math.min(target, pages.size() - 1));
        if (verticalList != null) {
            currentPage = page;
            verticalList.setSelection(page);
            updateCounter();
            saveProgress();
        } else if (pageImage != null) {
            showPage(page);
        }
    }

    private void step(int delta) {
        int target = currentPage + delta;
        if (target < 0) {
            if (adjacentIndex(-1) >= 0) goChapter(-1);
            else ;
        } else if (target >= pages.size()) {
            saveProgress();
            if (adjacentIndex(1) >= 0) goChapter(1);
            else ;
        } else {
            showPage(target);
        }
    }

    // ------------------------------------------------------ progress / actions

    private void saveProgress() {
        if (readerLoading || mangaLocalId < 0 || pages.isEmpty() || chapters == null || chapterIndex < 0) return;
        final long id = mangaLocalId;
        final ChapterEntry chapter = chapters.get(chapterIndex);
        final int globalPage=currentPage;final int page = localPage();
        int offset = restorePage == globalPage ? restoreOffset : 0;
        if (restorePage != globalPage && verticalList != null && verticalList.getFirstVisiblePosition() == globalPage && verticalList.getChildCount() > 0) offset = Math.max(0, -verticalList.getChildAt(0).getTop());
        com.kage.reader.ui.LocalReading.remember(sourceId, mangaKey, chapter.id, page, offset);
        final int count = localPageCount();
        final boolean completed = page >= count - 1;
        final int readMode = effectiveMode();
        final String mode = readMode == 2 ? "vertical" : "horizontal";
        final String dir = readMode == 1 ? "rtl" : "ltr";
        Async.io(new Runnable() {
            @Override
            public void run() {
                try {
                    if (KageApp.get().prefs().incognito()) return;
                    KageApp.get().db().recordReading(id, chapter.id, chapter.name, page, count, completed, mode, dir);
                } catch (RuntimeException ignored) {
                    // progress is best effort; never crash the reader
                }
            }
        });
    }

    private void addBookmark() {
        if (mangaLocalId < 0 || chapters == null || chapterIndex < 0) return;
        final long id = mangaLocalId;
        final ChapterEntry chapter = chapters.get(chapterIndex);
        final int page = localPage();
        Async.run(new Async.Work<Boolean>() {
            @Override
            public Boolean run() {
                KageApp.get().db().addBookmark(id, chapter.id, chapter.name, page, null);
                return true;
            }
        }, new Async.Done<Boolean>() {
            @Override
            public void done(Boolean r, Exception e) {
                if (isFinishing() || isDestroyed()) return;
                com.kage.reader.ui.Ui.notice(ReaderActivity.this,e == null ? "Bookmarked page " + (page + 1) : "Could not save bookmark");
            }
        });
    }

    // ------------------------------------------------------- modes and preferences

    private String modeKey() {
        return sourceId + "|" + mangaKey;
    }

    /** 0 paged left to right, 1 paged right to left, 2 long strip. */
    private int effectiveMode() {
        return modeOverride >= 0 ? modeOverride : app.prefs().readingMode();
    }

    private int renderSignature() {
        return (effectiveMode() * 10 + app.prefs().readerFit()) * 10 + app.prefs().readerBackground();
    }

    private int backgroundColor() {
        int[] colours = {0xFF000000, 0xFF1E1E22, 0xFFFFFFFF, Ui.BG};
        return colours[app.prefs().readerBackground()];
    }

    /** Applies every reader option that affects the window or the page area. Safe to call at any time. */
    private void applyReaderPrefs() {
        Prefs prefs = app.prefs();
        if (prefs.keepScreenOn()) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        int[] orientations = {ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED,
                ActivityInfo.SCREEN_ORIENTATION_PORTRAIT, ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE};
        int choice = rotateOverride >= 0 ? rotateOverride : prefs.readerOrientation();
        setRequestedOrientation(orientations[choice]);
        root.setBackgroundColor(backgroundColor());
        holder.setBackgroundColor(backgroundColor());
        Ui.styleSystemBars(this);
        applyImmersive(!controlsVisible && prefs.readerFullscreen());
        updateBadge();
        if (!pages.isEmpty() && lastRenderSig != renderSignature()) render();
        else if (verticalList != null) verticalList.setBackgroundColor(backgroundColor());
    }

    private void updateBadge() {
        if (badge == null) return;
        boolean show = !controlsVisible && overlay == null && !pages.isEmpty() && app.prefs().pageBadge();
        badge.setVisibility(show ? View.VISIBLE : View.GONE);
    }

    /** A paged manga whose first page is very tall is really a long strip. */
    private void detectStrip(Bitmap bitmap) {
        if (stripChecked || bitmap == null) return;
        stripChecked = true;
        if (!app.prefs().autoDetectStrip() || modeOverride >= 0 || effectiveMode() == 2) return;
        if (bitmap.getWidth() > 0 && bitmap.getHeight() > bitmap.getWidth() * 2.4f) {
            modeOverride = 2;
            app.prefs().setReadingModeFor(modeKey(), 2);
            ;
            render();
        }
    }

    private void setModeForThisManga(int mode) {
        modeOverride = mode;
        stripChecked = true;
        app.prefs().setReadingModeFor(modeKey(), mode);
        render();
        ;
    }

    // ------------------------------------------------------------- reader menu

    private void showMenu() {
        final Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout sheet = Ui.vertical(this);
        float r = Ui.dp(this, 28);
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setColor(Ui.PANEL);
        bg.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        sheet.setBackground(bg);
        sheet.setPadding(Ui.dp(this, 8), Ui.dp(this, 10), Ui.dp(this, 8), 0);

        View grab = new View(this);
        grab.setBackground(Ui.round(this, Ui.TEXT2, 3));
        LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(Ui.dp(this, 40), Ui.dp(this, 5));
        glp.gravity = Gravity.CENTER_HORIZONTAL;
        glp.bottomMargin = Ui.dp(this, 8);
        sheet.addView(grab, glp);

        sheet.addView(menuItem(d, IconView.Kind.BOOKMARK, "Add bookmark", new Runnable() {
            @Override public void run() { addBookmark(); }
        }));
        sheet.addView(menuItem(d, IconView.Kind.LIST, "Chapters", new Runnable() {
            @Override public void run() { showChapterList(); }
        }));

        TextView modeLabel = Ui.text(this, "Reading mode", 13, Ui.TEXT2, true);
        modeLabel.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 8));
        sheet.addView(modeLabel);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.setMargins(Ui.dp(this, 12), 0, Ui.dp(this, 12), 0);
        sheet.addView(Ui.segmented(this, new String[]{"Left to right", "Right to left", "Long strip"},
                effectiveMode(), new Ui.IntListener() {
                    @Override
                    public void on(int value) {
                        d.dismiss();
                        if (value != effectiveMode()) setModeForThisManga(value);
                    }
                }), slp);
        TextView note = Ui.text(this, "Your choice is remembered for this manga.", 12, Ui.TEXT2, false);
        note.setPadding(Ui.dp(this, 16), Ui.dp(this, 8), Ui.dp(this, 16), Ui.dp(this, 6));
        sheet.addView(note);

        sheet.addView(menuItem(d, IconView.Kind.PLAY, autoScrolling ? "Stop auto scroll" : "Auto scroll",
                new Runnable() {
                    @Override public void run() {
                        if (autoScrolling) stopAutoScroll();
                        else startAutoScroll();
                    }
                }));
        sheet.addView(menuItem(d, IconView.Kind.REFRESH, "Rotate screen", new Runnable() {
            @Override public void run() { rotateScreen(); }
        }));
        sheet.addView(menuItem(d, IconView.Kind.SETTINGS, "Reader settings", new Runnable() {
            @Override public void run() { showReaderSettings(); }
        }));

        Ui.showBottomSheet(d, sheet);
    }

    private View menuItem(final Dialog d, IconView.Kind kind, String label, final Runnable action) {
        LinearLayout row = Ui.horizontal(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(Ui.dp(this, 52));
        row.setPadding(Ui.dp(this, 16), 0, Ui.dp(this, 16), 0);
        row.setBackground(Ui.interactive(this, 0x00000000, 16));
        row.addView(new IconView(this, kind, Ui.TEXT), new LinearLayout.LayoutParams(Ui.dp(this, 22), Ui.dp(this, 22)));
        TextView t = Ui.text(this, label, 16, Ui.TEXT, false);
        t.setPadding(Ui.dp(this, 20), 0, 0, 0);
        row.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                d.dismiss();
                action.run();
            }
        });
        return row;
    }

    private void showChapterList() {
        if (chapters == null || chapters.isEmpty()) return;
        String[] names = new String[chapters.size()];
        for (int i = 0; i < names.length; i++) {
            String name = chapters.get(i).name;
            names[i] = (name == null || name.isEmpty()) ? "Chapter " + (i + 1) : name;
        }
        Ui.dialog(this).setTitle("Chapters")
                .setSingleChoiceItems(names, chapterIndex, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        dialog.dismiss();
                        if (which == chapterIndex) return;
                        saveProgress();
                        announceChapter = true;
                        openChapter(which, 0);
                    }
                })
                .setNegativeButton("Close", null)
                .show();
    }

    private void rotateScreen() {
        boolean landscape = getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
        rotateOverride = landscape ? 1 : 2;
        applyReaderPrefs();
    }

    // -------------------------------------------------------------- auto scroll

    private final Runnable autoTick = new Runnable() {
        @Override
        public void run() {
            if (!autoScrolling) return;
            int speed = app.prefs().autoScrollSpeed();
            if (verticalList != null) {
                if (!verticalList.canScrollVertically(1)) {
                    prefetchNextChapter();if(appending){handler.postDelayed(this,250);return;}stopAutoScroll();return;
                }
                float[] dps = {0.7f, 1.4f, 2.8f};
                verticalList.scrollListBy(Math.max(1, Ui.dp(ReaderActivity.this, dps[speed])));
                handler.postDelayed(this, 16);
            } else if (pageImage != null) {
                if (currentPage >= pages.size() - 1) {
                    stopAutoScroll();
                    com.kage.reader.ui.Ui.notice(ReaderActivity.this,"End of chapter");
                    return;
                }
                step(1);
                long[] delays = {9000L, 6000L, 3500L};
                handler.postDelayed(this, delays[speed]);
            } else {
                handler.postDelayed(this, 500);
            }
        }
    };

    private void startAutoScroll() {
        if (pages.isEmpty()) return;
        autoScrolling = true;
        setControlsVisible(false);
        ;
        handler.removeCallbacks(autoTick);
        handler.postDelayed(autoTick, 700);
    }

    private void stopAutoScroll() {
        if (!autoScrolling) return;
        autoScrolling = false;
        handler.removeCallbacks(autoTick);
    }

    // ------------------------------------------------- reader settings overlay

    private void showReaderSettings() {
        if (overlay != null) return;
        LinearLayout page = Ui.vertical(this);
        page.setBackgroundColor(Ui.BG);
        page.setClickable(true);
        page.setPadding(0, insetTop, 0, insetBottom);
        page.addView(Ui.topBar(this, "Reader settings", new Runnable() {
            @Override
            public void run() {
                closeReaderSettings();
            }
        }));
        page.addView(ReaderSettingsView.build(this, new Runnable() {
            @Override
            public void run() {
                applyReaderPrefs();
            }
        }), new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        overlay = page;
        root.addView(page, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        updateBadge();
    }

    private void closeReaderSettings() {
        if (overlay == null) return;
        root.removeView(overlay);
        overlay = null;
        updateBadge();
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        if (overlay != null) {
            closeReaderSettings();
            return;
        }
        super.onBackPressed();
    }

    // -------------------------------------------------------------- volume keys

    /** +1 for next, -1 for previous, 0 when the key is not used for paging. */
    private int volumeDelta(int keyCode) {
        if (app == null || !app.prefs().volumeKeys() || overlay != null) return 0;
        int d;
        if (keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) d = 1;
        else if (keyCode == KeyEvent.KEYCODE_VOLUME_UP) d = -1;
        else return 0;
        return app.prefs().swapVolume() ? -d : d;
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        int delta = volumeDelta(keyCode);
        if (delta == 0) return super.onKeyDown(keyCode, event);
        if (event.getRepeatCount() == 0 && !pages.isEmpty()) {
            if (verticalList != null) {
                verticalList.smoothScrollBy(delta * (int) (verticalList.getHeight() * 0.85f), 250);
            } else {
                step(delta);
            }
        }
        return true;
    }

    @Override
    public boolean onKeyUp(int keyCode, KeyEvent event) {
        if (volumeDelta(keyCode) != 0) return true;
        return super.onKeyUp(keyCode, event);
    }

    // ------------------------------------------------------------ lifecycle

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        boolean wasDark = readerDark;
        Ui.applyTheme(this);
        if (wasDark != Ui.isDark()) {
            // Rebuild only presentation; keep chapter, page index, source session and loaded URLs.
            stopAutoScroll();
            overlay = null;
            buildUi();
            setContentView(root);
            applyReaderPrefs();
            setControlsVisible(controlsVisible);
            titleView.setText(title);
            if (chapters != null && chapterIndex >= 0 && chapterIndex < chapters.size()) {
                String name = chapters.get(chapterIndex).name;
                chapterTitleView.setText(name.isEmpty() ? "Chapter" : name);
            }
            if (pages.isEmpty()) {
                if (readerMessage != null) showMessage(readerMessage, readerRetry);
                else if (readerLoading) showLoading();
                else render();
            }
        }
        if (!pages.isEmpty()) render();
    }

    @Override
    protected void onPause() {
        stopAutoScroll();
        saveProgress();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        if (readerPages != null) readerPages.close();
        token.cancel();
        super.onDestroy();
    }
}
