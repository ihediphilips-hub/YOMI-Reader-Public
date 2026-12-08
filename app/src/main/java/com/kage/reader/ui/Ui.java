package com.kage.reader.ui;

import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.CompoundButton;
import android.widget.Switch;

import com.kage.reader.KageApp;
import com.kage.reader.R;
import com.kage.reader.core.Prefs;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

/** Design tokens and small view factories. Light / dark themes with a rose, ocean or dynamic accent. */
public final class Ui {
    public static final int SEARCH_BAR_HEIGHT_DP = LayoutMetrics.SEARCH_HEIGHT_DP;
    // Theme tokens. Set by applyTheme() before any screen is built; default is dark rose.
    public static int BG = ThemePalette.DARK_BACKGROUND;
    public static int PANEL = 0xFF1B1B22;
    public static int PANEL_HI = 0xFF26262F;
    public static int NAV = ThemePalette.DARK_BACKGROUND;
    public static int ACCENT = 0xFFD84B70;
    public static int CONTROL = 0xFF626570;
    public static int BUTTON = 0xFF3A3C45;
    public static int ON_CONTROL = 0xFFF5F5F7;
    public static int ON_ACCENT = 0xFFFFFFFF;
    public static int PILL = 0xFF4A2430;
    public static int PILL_TEXT = 0xFFFFD9E2;
    public static int TEXT = 0xFFFFFFFF;
    public static int TEXT2 = 0xFF9B9BA8;
    public static int ERROR = 0xFFFF8A80;
    public static int DIVIDER = 0xFF2A2A33;
    public static final int TOUCH_TARGET_DP = 48;
    /** Cover corner radius in dp; follows the "Cover corners" appearance setting. */
    public static int COVER_RADIUS_DP = 10;
    private static final int[] COVER_RADII = {0, 10, 18};
    /** Multiplier for every text size made through text(); follows the "Text size" setting. */
    public static float TEXT_SCALE = 1f;
    private static final float[] TEXT_SCALES = {0.9f, 1f, 1.08f, 1.16f};
    private static boolean dark = true;

    public static boolean isDark() {
        return dark;
    }

    /** Reads the saved appearance (System / Light / Dark + accent) and fills the colour tokens. */
    public static void applyTheme(Context c) {
        applyTheme(c, false);
    }

    /** Optional dark override for callers that explicitly request it. The reader follows the app. */
    public static void applyTheme(Context c, boolean forceDark) {
        int mode = KageApp.get().prefs().themeMode();
        int accent = KageApp.get().prefs().accent();
        COVER_RADIUS_DP = COVER_RADII[KageApp.get().prefs().coverCorners()];
        TEXT_SCALE = TEXT_SCALES[KageApp.get().prefs().textScale()];
        if (forceDark) {
            dark = true;
        } else if (mode == Prefs.THEME_LIGHT) {
            dark = false;
        } else if (mode == Prefs.THEME_DARK) {
            dark = true;
        } else {
            int night = c.getResources().getConfiguration().uiMode
                    & android.content.res.Configuration.UI_MODE_NIGHT_MASK;
            dark = night == android.content.res.Configuration.UI_MODE_NIGHT_YES;
        }
        if (accent == Prefs.ACCENT_DYNAMIC && Build.VERSION.SDK_INT >= 31) {
            dynamic(c);
        } else {
            if (dark) {
                BG = 0xFF101014; PANEL = 0xFF1B1B22; PANEL_HI = 0xFF26262F; NAV = 0xFF16161C;
                TEXT = 0xFFFFFFFF; TEXT2 = 0xFF9B9BA8; DIVIDER = 0xFF2A2A33; ERROR = 0xFFFF8A80;
            } else {
                BG = 0xFFFBF7F6; PANEL = 0xFFF1E9E8; PANEL_HI = 0xFFE8DCDC; NAV = 0xFFF3EBEA;
                TEXT = 0xFF1D1A1B; TEXT2 = 0xFF665D60; DIVIDER = 0xFFE2D6D6; ERROR = 0xFFB3261E;
            }
            presetAccent(accent);
        }
        // Neutral surfaces follow Light / Dark / System, independently of accent presets.
        // True black is optional, never forced on every dark theme.
        boolean pureBlack = KageApp.get().prefs().pureBlack();
        BG = ThemePalette.background(dark, pureBlack);
        NAV = BG;
        if (dark) {
            PANEL = pureBlack ? 0xFF101114 : ThemePalette.DARK_PANEL;
            PANEL_HI = pureBlack ? 0xFF202126 : ThemePalette.DARK_PANEL_HIGH;
            DIVIDER = pureBlack ? 0xFF303138 : ThemePalette.DARK_DIVIDER;
            TEXT = 0xFFF5F5F7; TEXT2 = ThemePalette.DARK_SECONDARY_TEXT;
            BUTTON = 0xFF3A3C45; CONTROL = 0xFF979BAA; ON_CONTROL = 0xFF202126;
        } else {
            PANEL = 0xFFF5F6F8; PANEL_HI = 0xFFE9EBEF; DIVIDER = 0xFFD5D8DF;
            TEXT = 0xFF262932; TEXT2 = 0xFF636773;
            BUTTON = 0xFFE2E5EB; CONTROL = 0xFF626775; ON_CONTROL = 0xFFFFFFFF;
        }
        PILL = BUTTON; PILL_TEXT = ACCENT;

    }

    /** {accent, pill, pillText} of a built-in colour scheme for the current light/dark mode, for previews. */
    public static int[] schemeColors(int accent) {
        int a = ACCENT, o = ON_ACCENT, p = PILL, pt = PILL_TEXT;
        presetAccent(accent);
        int[] result = {ACCENT, PILL, PILL_TEXT};
        ACCENT = a; ON_ACCENT = o; PILL = p; PILL_TEXT = pt;
        return result;
    }

    /** Accent, on-accent, pill and pill-text colours for the built-in colour schemes. */
    private static void presetAccent(int accent) {
        if (dark) {
            switch (accent) {
                case Prefs.ACCENT_OCEAN:
                    ACCENT = 0xFF7CB7F2; ON_ACCENT = 0xFF0B2540; PILL = 0xFF1F3A55; PILL_TEXT = 0xFFD3E7FF; break;
                case Prefs.ACCENT_FOREST:
                    ACCENT = 0xFF6FCF97; ON_ACCENT = 0xFF06301A; PILL = 0xFF1E4030; PILL_TEXT = 0xFFD2F5E0; break;
                case Prefs.ACCENT_VIOLET:
                    ACCENT = 0xFFB69DF8; ON_ACCENT = 0xFF2A1560; PILL = 0xFF3B2A6B; PILL_TEXT = 0xFFE6DDFF; break;
                case Prefs.ACCENT_AMBER:
                    ACCENT = 0xFFF2A33A; ON_ACCENT = 0xFF3A2000; PILL = 0xFF4D3410; PILL_TEXT = 0xFFFFE2B8; break;
                default:
                    ACCENT = 0xFFD84B70; ON_ACCENT = 0xFFFFFFFF; PILL = 0xFF4A2430; PILL_TEXT = 0xFFFFD9E2; break;
            }
        } else {
            switch (accent) {
                case Prefs.ACCENT_OCEAN:
                    ACCENT = 0xFF1F6FB5; ON_ACCENT = 0xFFFFFFFF; PILL = 0xFFCFE4F8; PILL_TEXT = 0xFF0B2540; break;
                case Prefs.ACCENT_FOREST:
                    ACCENT = 0xFF1E7A4A; ON_ACCENT = 0xFFFFFFFF; PILL = 0xFFCDEBD9; PILL_TEXT = 0xFF06301A; break;
                case Prefs.ACCENT_VIOLET:
                    ACCENT = 0xFF6B4BC4; ON_ACCENT = 0xFFFFFFFF; PILL = 0xFFE3D9FA; PILL_TEXT = 0xFF2A1560; break;
                case Prefs.ACCENT_AMBER:
                    ACCENT = 0xFFB0620A; ON_ACCENT = 0xFFFFFFFF; PILL = 0xFFFBE0BB; PILL_TEXT = 0xFF3A2000; break;
                default:
                    ACCENT = 0xFFB8234D; ON_ACCENT = 0xFFFFFFFF; PILL = 0xFFF6C9D4; PILL_TEXT = 0xFF5A0F27; break;
            }
        }
    }

    /** Android 12+ wallpaper colours. */
    @android.annotation.TargetApi(Build.VERSION_CODES.S)
    private static void dynamic(Context c) {
        if (dark) {
            BG = c.getColor(android.R.color.system_neutral1_900);
            PANEL = c.getColor(android.R.color.system_neutral1_800);
            PANEL_HI = c.getColor(android.R.color.system_neutral1_700);
            NAV = c.getColor(android.R.color.system_neutral1_900);
            TEXT = c.getColor(android.R.color.system_neutral1_100);
            TEXT2 = c.getColor(android.R.color.system_neutral2_300);
            DIVIDER = c.getColor(android.R.color.system_neutral1_700);
            ACCENT = c.getColor(android.R.color.system_accent1_200);
            ON_ACCENT = c.getColor(android.R.color.system_accent1_800);
            PILL = c.getColor(android.R.color.system_accent2_700);
            PILL_TEXT = c.getColor(android.R.color.system_accent2_100);
            ERROR = 0xFFFF8A80;
        } else {
            BG = c.getColor(android.R.color.system_neutral1_10);
            PANEL = c.getColor(android.R.color.system_neutral1_100);
            PANEL_HI = c.getColor(android.R.color.system_neutral1_200);
            NAV = c.getColor(android.R.color.system_neutral1_100);
            TEXT = c.getColor(android.R.color.system_neutral1_900);
            TEXT2 = c.getColor(android.R.color.system_neutral2_600);
            DIVIDER = c.getColor(android.R.color.system_neutral1_200);
            ACCENT = c.getColor(android.R.color.system_accent1_600);
            ON_ACCENT = 0xFFFFFFFF;
            PILL = c.getColor(android.R.color.system_accent2_100);
            PILL_TEXT = c.getColor(android.R.color.system_accent2_900);
            ERROR = 0xFFB3261E;
        }
    }

    private Ui() {}

    public static int dp(Context c, float v) {
        return (int) (v * c.getResources().getDisplayMetrics().density + 0.5f);
    }

    public static int screenWidth(Context c) {
        return c.getResources().getDisplayMetrics().widthPixels;
    }

    public static GradientDrawable round(Context c, int color, float radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(surfaceColor(color));
        d.setCornerRadius(dp(c, radiusDp));
        return d;
    }

    /** Accent colours belong to iconography and text, never component surfaces. */
    public static int surfaceColor(int color) {
        if((color>>>24)==0)return color;
        if((color&0xFFFFFF)==(ACCENT&0xFFFFFF))return (BUTTON&0xFFFFFF)|(color&0xFF000000);
        return color;
    }

    public static int withAlpha(int color, int alpha) {
        return (color & 0x00FFFFFF) | (alpha << 24);
    }

    private static int blendSurface(int color, int alpha, int background) {
        int inv = 255 - alpha;
        int red = (((color >> 16) & 255) * alpha + ((background >> 16) & 255) * inv) / 255;
        int green = (((color >> 8) & 255) * alpha + ((background >> 8) & 255) * inv) / 255;
        int blue = ((color & 255) * alpha + (background & 255) * inv) / 255;
        return 0xFF000000 | (red << 16) | (green << 8) | blue;
    }

    public static int searchBarInset(Context c) {
        return dp(c, LayoutMetrics.searchInsetDp(Math.round(screenWidth(c) / c.getResources().getDisplayMetrics().density)));
    }

    /** Popup surfaces follow the page background, never the selected accent palette. */
    public static GradientDrawable backgroundPopup(Context c, float radiusDp) {
        GradientDrawable d = round(c, PANEL, radiusDp);
        d.setStroke(Math.max(1, dp(c, 1)), withAlpha(TEXT, dark ? 48 : 32));
        return d;
    }

    /** Search surfaces exactly match the page, with a neutral outline and touch feedback. */
    public static android.graphics.drawable.Drawable searchField(Context c) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(BG);
        d.setCornerRadius(dp(c, 28));
        d.setStroke(Math.max(1, dp(c, 1)), dark ? 0x33FFFFFF : 0x22000000);
        return new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(withAlpha(TEXT, 32)), d, null);
    }

    /** Hairline that separates the bottom navigation from page content. */
    public static View navDivider(Context c) {
        View v = new View(c);
        v.setBackgroundColor(DIVIDER);
        return v;
    }

    /** Theme-aware feedback; existing rose/ocean/dynamic tokens are unchanged. */
    public static android.graphics.drawable.RippleDrawable interactive(Context c, int color, float radiusDp) {
        return new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(withAlpha(TEXT, 28)),
                round(c, color, radiusDp), round(c, 0xFFFFFFFF, radiusDp));
    }

    /** Existing grid widgets adapt their column count to their actual allocated width. */
    public static void configureMangaGrid(final android.widget.GridView grid, final MangaGridAdapter adapter) {
        final Context c = grid.getContext();
        grid.setNumColumns(LayoutMetrics.mangaColumns(Math.round(screenWidth(c) / c.getResources().getDisplayMetrics().density)));
        grid.setStretchMode(android.widget.GridView.STRETCH_COLUMN_WIDTH);
        grid.addOnLayoutChangeListener((v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
            if (right - left != oldRight - oldLeft) {
                int columns = LayoutMetrics.mangaColumns(Math.round((right - left) / c.getResources().getDisplayMetrics().density));
                if (grid.getNumColumns() != columns) grid.setNumColumns(columns);
                adapter.notifyDataSetChanged();
            }
        });
    }

    public static TextView text(Context c, String s, float sp, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(Math.min(sp,18f) * TEXT_SCALE);
        t.setTextColor(color);
        t.setLineSpacing(0, 1.08f);
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return t;
    }

    public static LinearLayout vertical(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    public static LinearLayout horizontal(Context c) {
        LinearLayout l = new ActionRow(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        return l;
    }

    /** Responsive, evenly spaced action rows; long labels wrap inside their allocated width. */
    private static final class ActionRow extends LinearLayout {
        ActionRow(Context c){super(c);}
        @Override protected void onMeasure(int widthSpec,int heightSpec){
            if(getOrientation()==HORIZONTAL&&getChildCount()>1&&View.MeasureSpec.getMode(widthSpec)!=View.MeasureSpec.UNSPECIFIED){boolean buttons=true;for(int i=0;i<getChildCount();i++)buttons &= Boolean.TRUE.equals(getChildAt(i).getTag(com.kage.reader.R.id.yomi_action_button));
                if(buttons){for(int i=0;i<getChildCount();i++){TextView v=(TextView)getChildAt(i);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-2,1);p.leftMargin=i==0?0:dp(getContext(),12);LinearLayout.LayoutParams old=(LinearLayout.LayoutParams)v.getLayoutParams();if(old.width!=0||old.height!=-2||old.weight!=1||old.leftMargin!=p.leftMargin)v.setLayoutParams(p);v.setMinWidth(0);v.setSingleLine(false);v.setMaxLines(2);v.setEllipsize(TextUtils.TruncateAt.END);v.setPadding(dp(getContext(),10),dp(getContext(),8),dp(getContext(),10),dp(getContext(),8));}}
            }super.onMeasure(widthSpec,heightSpec);
        }
    }
    public static IconView floatingPlus(Context c,String description,View.OnClickListener click){IconView v=new IconView(c,IconView.Kind.PLUS,ACCENT);v.setPadding(dp(c,16),dp(c,16),dp(c,16),dp(c,16));v.setBackground(interactive(c,BUTTON,16));v.setElevation(dp(c,5));v.setContentDescription(description);v.setOnClickListener(click);return v;}

    public static View spacer(Context c, int heightDp) {
        View v = new View(c);
        v.setLayoutParams(new LinearLayout.LayoutParams(1, dp(c, heightDp)));
        return v;
    }

    public static ProgressBar spinner(Context c) {
        ProgressBar p = new ProgressBar(c);
        p.setIndeterminate(true);
        p.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(CONTROL));
        return p;
    }

    /** Rounded text button with a 48dp minimum touch target. */
    public static TextView button(Context c, String label, boolean primary, View.OnClickListener l) {
        TextView t = text(c, label, 13, primary ? ACCENT : TEXT, true);
        t.setGravity(Gravity.CENTER);
        t.setMinHeight(dp(c, TOUCH_TARGET_DP));
        t.setMinWidth(dp(c, TOUCH_TARGET_DP));
        t.setPadding(dp(c, 14), dp(c, 6), dp(c, 14), dp(c, 6));
        GradientDrawable face = round(c, primary ? BUTTON : PANEL_HI, 10);
        face.setStroke(Math.max(1, dp(c, 1)), DIVIDER);
        android.graphics.drawable.InsetDrawable inset = new android.graphics.drawable.InsetDrawable(face,0,dp(c,4),0,dp(c,4));
        t.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(withAlpha(TEXT,28)),inset,null));
        t.setTag(com.kage.reader.R.id.yomi_action_button,Boolean.TRUE);
        t.setOnClickListener(l);
        return t;
    }

    public static LinearLayout emptyState(Context c, IconView.Kind icon, String title, String message) {
        // Keep full source/verification diagnostics available without a wall of empty-state text.
        if ("No results".equals(title)) return emptyChibi(c, "No results found.");
        if ("No bookmarks".equals(title)) return emptyChibi(c, "No bookmarks yet.");
        if ("No sources to search".equals(title)) return emptyChibi(c, "No searchable sources. Check Browse Settings.");
        if ("Search this source".equals(title) || title.startsWith("Search "))
            return emptyChibi(c, "Search for a title.");
        if ("Offline downloads".equals(title)) return emptyChibi(c, "Offline downloads aren't available yet.");
        String text = message == null || message.trim().isEmpty() ? title : message.trim();
        if (text.length() <= 90) return emptyChibi(c, text);
        return emptyChibi(c, "This source is unavailable.");
    }

    /** Context is used for page-appropriate motion, never rendered as a caption. */
    public static LinearLayout emptyChibi(Context c, String context) {
        LinearLayout box = vertical(c);
        box.setGravity(Gravity.CENTER);
        box.setPadding(dp(c, 24), dp(c, 24), dp(c, 24), dp(c, 24));
        int size = Math.min(dp(c, 88), Math.max(1, (int) (screenWidth(c) * 0.23f)));
        box.addView(new ChibiView(c, ChibiMotion.pageFor(context)), new LinearLayout.LayoutParams(size, size));
        return box;
    }

    /** Borderless state action. Verify is start-aligned; Retry remains below the chibi. */
    public static TextView stateAction(Context c, String label, boolean startAligned, View.OnClickListener listener) {
        TextView action = text(c, label, 14, ACCENT, true);
        action.setGravity((startAligned ? Gravity.START : Gravity.CENTER_HORIZONTAL) | Gravity.CENTER_VERTICAL);
        action.setMinHeight(dp(c, TOUCH_TARGET_DP));
        action.setPadding(dp(c, 14), dp(c, 6), dp(c, 14), dp(c, 6));
        action.setBackground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(withAlpha(ACCENT, 28)), null, null));
        action.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        action.setContentDescription(label);
        action.setOnClickListener(listener);
        return action;
    }

    public static LinearLayout errorState(Context c, String message, final Runnable retry) {
        LinearLayout box = emptyChibi(c, "This source is unavailable.");
        TextView reason = text(c, message == null || message.trim().isEmpty()
                ? "Request failed." : message.trim(), 14, TEXT2, false);
        reason.setGravity(Gravity.CENTER);
        box.addView(spacer(c, 12));
        box.addView(reason);
        if (retry != null) {
            box.addView(spacer(c, 10));
            box.addView(stateAction(c, "Retry", false, v -> retry.run()));
        }
        return box;
    }

    /** A short, self-dismissing failure popup after a visible website check ends. */
    public static void verificationFailed(android.app.Activity activity) {
        if (activity.isFinishing() || activity.isDestroyed()) return;
        final AlertDialog popup = dialog(activity).setTitle("Verification failed")
                .setMessage("The website check did not complete. Try again.").show();
        final android.os.Handler handler = new android.os.Handler(android.os.Looper.getMainLooper());
        final Runnable dismiss = () -> { if (popup.isShowing()) popup.dismiss(); };
        handler.postDelayed(dismiss, 2400);
        popup.setOnDismissListener(d -> handler.removeCallbacks(dismiss));
    }

    public static FrameLayout.LayoutParams center() {
        return new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
    }

    /** Top app bar for pushed screens: back arrow, title, optional trailing views. */
    public static LinearLayout topBar(Context c, String title, final Runnable onBack) {
        LinearLayout bar = horizontal(c);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackgroundColor(BG);
        IconView back = new IconView(c, IconView.Kind.BACK, TEXT);
        back.setPadding(dp(c, 14), dp(c, 14), dp(c, 14), dp(c, 14));
        back.setBackground(interactive(c, 0x00000000, 26));
        back.setContentDescription("Back");
        back.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                onBack.run();
            }
        });
        bar.addView(back, new LinearLayout.LayoutParams(dp(c, 52), dp(c, 52)));
        TextView t = text(c, title, 18, TEXT, true);
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        t.setTag("title");
        bar.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        return bar;
    }

    public static IconView barIcon(Context c, IconView.Kind kind, View.OnClickListener l) {
        IconView i = new IconView(c, kind, TEXT);
        i.setPadding(dp(c, 14), dp(c, 14), dp(c, 14), dp(c, 14));
        i.setBackground(interactive(c, 0x00000000, 26));
        i.setOnClickListener(l);
        i.setLayoutParams(new LinearLayout.LayoutParams(dp(c, 52), dp(c, 52)));
        return i;
    }

    public static AlertDialog.Builder dialog(Context c) {
        return new AlertDialog.Builder(c, dark ? com.kage.reader.R.style.YomiDialogDark : com.kage.reader.R.style.YomiDialogLight){
            @Override public AlertDialog create(){AlertDialog d=super.create();d.setOnShowListener(x->styleDialog(d));return d;}
            @Override public AlertDialog show(){AlertDialog d=super.show();styleDialog(d);return d;}
        };
    }
    private static void styleDialog(AlertDialog d){
        Context c=d.getContext();android.view.Window w=d.getWindow();
        if(w!=null){w.setBackgroundDrawable(backgroundPopup(c,18));w.setGravity(Gravity.CENTER);w.setLayout(Math.min(screenWidth(c)-dp(c,40),dp(c,420)),-2);}
        for(String name:new String[]{"parentPanel","topPanel","contentPanel","buttonPanel"}){int id=c.getResources().getIdentifier(name,"id","android");View v=d.findViewById(id);if(v!=null)v.setBackgroundColor(PANEL);}
        // Standard dialog actions retain native click/dismiss behaviour, but no filled face or outline.
        for (int which : new int[]{AlertDialog.BUTTON_POSITIVE, AlertDialog.BUTTON_NEGATIVE, AlertDialog.BUTTON_NEUTRAL}) {
            android.widget.Button action = d.getButton(which);
            if (action == null) continue;
            stylePopupTextAction(action);
            action.setMinWidth(dp(c, 64));
            action.setMaxWidth(Math.max(dp(c, 64), (Math.min(screenWidth(c) - dp(c, 40), dp(c, 420)) - dp(c, 60)) / 3));
            if (action.getLayoutParams() instanceof LinearLayout.LayoutParams) {
                LinearLayout.LayoutParams layout = (LinearLayout.LayoutParams) action.getLayoutParams();
                layout.leftMargin = dp(c, 8);
                layout.rightMargin = dp(c, 4);
                action.setLayoutParams(layout);
            }
        }
        if (w != null) {stylePopupActions(w.getDecorView());styleDialogContent(w.getDecorView());}
    }
    private static void styleDialogContent(View v){
        if(v instanceof android.widget.CompoundButton){
            ((android.widget.CompoundButton)v).setButtonTintList(new android.content.res.ColorStateList(
                new int[][]{new int[]{android.R.attr.state_checked},new int[]{}},new int[]{CONTROL,TEXT2}));
        }
        if(v instanceof android.widget.CheckedTextView){
            android.widget.CheckedTextView t=(android.widget.CheckedTextView)v;
            t.setCheckMarkTintList(new android.content.res.ColorStateList(new int[][]{new int[]{android.R.attr.state_checked},new int[]{}},new int[]{CONTROL,TEXT2}));
        }
        if(v instanceof android.widget.TextView && !(v instanceof android.widget.Button)){
            ((android.widget.TextView)v).setTextColor(TEXT);
        }
        if(v instanceof android.widget.ProgressBar)((android.widget.ProgressBar)v).setIndeterminateTintList(android.content.res.ColorStateList.valueOf(CONTROL));
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++)styleDialogContent(g.getChildAt(i));}
    }

    /** Borderless, clickable popup text. No permanent fill, outline, tint or elevation. */
    private static void stylePopupTextAction(TextView action) {
        Context c = action.getContext();
        action.setBackgroundTintList(null);
        action.setStateListAnimator(null);
        action.setElevation(0f);
        action.setTranslationZ(0f);
        action.setBackground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(withAlpha(ACCENT, 28)), null, null));
        action.setTextColor(new android.content.res.ColorStateList(
                new int[][]{new int[]{-android.R.attr.state_enabled}, new int[]{}},
                new int[]{TEXT2, ACCENT}));
        action.setTextSize(14 * TEXT_SCALE);
        action.setAllCaps(false);
        action.setMinHeight(dp(c, TOUCH_TARGET_DP));
        action.setMinWidth(dp(c, TOUCH_TARGET_DP));
        action.setSingleLine(false);
        action.setMaxLines(2);
        action.setPadding(dp(c, 14), dp(c, 6), dp(c, 14), dp(c, 6));
        // Do not replace listeners, force enablement or remove button accessibility semantics.
    }

    /** Only invoked on popup/sheet content; normal screen buttons keep their boxed style. */
    public static void stylePopupActions(View content) {
        boolean appAction = Boolean.TRUE.equals(content.getTag(com.kage.reader.R.id.yomi_action_button));
        boolean nativeAction = content instanceof android.widget.Button
                && !(content instanceof CompoundButton);
        if (content instanceof TextView && (appAction || nativeAction)) {
            stylePopupTextAction((TextView) content);
        }
        if (content instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) content;
            for (int i = 0; i < group.getChildCount(); i++) stylePopupActions(group.getChildAt(i));
        }
    }

    public static void message(Context c, String title, String message) {
        dialog(c).setTitle(title).setMessage(message).setPositiveButton("OK", null).show();
    }

    public static void confirm(Context c, String title, String message, String action,
                               final Runnable onYes) {
        dialog(c).setTitle(title).setMessage(message)
                .setNegativeButton("Cancel", null)
                .setPositiveButton(action, new android.content.DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(android.content.DialogInterface d, int w) {
                        onYes.run();
                    }
                }).show();
    }

    public interface IntListener {
        void on(int value);
    }

    /** Compatibility entry point: existing visibility/data logic stays unchanged. */
    public static LinearLayout emptyFace(Context c, String face, String message) {
        return emptyChibi(c, message);
    }

    /** Header of a tab screen: big title on the left, icon actions on the right. */
    public static LinearLayout tabHeader(Context c, String title, View... actions) {
        LinearLayout h = horizontal(c);
        h.setGravity(Gravity.CENTER_VERTICAL);
        h.setBackgroundColor(BG);
        h.setPadding(dp(c, 20), dp(c, 6), dp(c, 6), dp(c, 6));
        TextView t = text(c, title, 28, TEXT, false);
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        h.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        for (View a : actions) h.addView(a);
        return h;
    }

    /** Rounded filter chip. Selected chips use the accent pill colours. */
    public static TextView chip(Context c, String label, boolean selected, View.OnClickListener l) {
        TextView t = text(c, label, 13, selected ? PILL_TEXT : TEXT2, selected);
        t.setGravity(Gravity.CENTER);
        t.setMinHeight(dp(c, TOUCH_TARGET_DP));
        t.setMinWidth(dp(c, TOUCH_TARGET_DP));
        t.setSelected(selected);
        t.setPadding(dp(c, 14), dp(c, 8), dp(c, 14), dp(c, 8));
        GradientDrawable d = round(c, selected ? PILL : 0x00000000, 10);
        d.setStroke(Math.max(1, dp(c, 1)), selected ? CONTROL : DIVIDER);
        t.setBackground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(withAlpha(TEXT, 28)), d, round(c, 0xFFFFFFFF, 10)));
        t.setOnClickListener(l);
        return t;
    }

    /** Rounded, inset selection pills with equal-height segments, including wrapped labels. */
    public static LinearLayout segmented(Context c, String[] labels, int selected, final IntListener l) {
        LinearLayout row = horizontal(c);
        row.setPadding(dp(c, 4), dp(c, 4), dp(c, 4), dp(c, 4));
        GradientDrawable frame = round(c, PANEL_HI, 20);
        frame.setStroke(Math.max(1, dp(c, 1)), TEXT2);
        row.setBackground(frame);
        for (int i = 0; i < labels.length; i++) {
            final int index = i;
            boolean on = i == selected;
            TextView t = text(c, labels[i], 14, on ? PILL_TEXT : TEXT, on);
            t.setGravity(Gravity.CENTER);
            t.setMinHeight(dp(c, TOUCH_TARGET_DP));
            t.setPadding(dp(c, 6), dp(c, 10), dp(c, 6), dp(c, 10));
            t.setSelected(on);
            t.setContentDescription(labels[i] + (on ? ", selected" : ""));
            GradientDrawable segment = round(c, on ? PILL : 0x00000000, 16);
            if (on) segment.setStroke(Math.max(1, dp(c, 1)), CONTROL);
            t.setBackground(new android.graphics.drawable.RippleDrawable(
                    android.content.res.ColorStateList.valueOf(withAlpha(TEXT, 28)),
                    segment, round(c, 0xFFFFFFFF, 16)));
            t.setOnClickListener(v -> l.on(index));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1);
            if (i > 0) lp.leftMargin = dp(c, 3);
            row.addView(t, lp);
        }
        return row;
    }

    /** A centred, width-capped popup; no sheet handle, bottom anchoring or expansion affordance. */
    public static void showPopup(final android.app.Dialog dialog, final View content) {
        Context c=dialog.getContext();
        stylePopupActions(content);
        android.widget.ScrollView scroll=new android.widget.ScrollView(c){
            @Override protected void onMeasure(int w,int h){int cap=(int)(getResources().getDisplayMetrics().heightPixels*0.78f);super.onMeasure(w,View.MeasureSpec.makeMeasureSpec(cap,View.MeasureSpec.AT_MOST));}
        };
        scroll.setFillViewport(false);scroll.setBackground(content.getBackground());content.setBackground(null);scroll.setClipToOutline(true);
        scroll.addView(content,new android.widget.ScrollView.LayoutParams(-1,-2));dialog.setContentView(scroll);
        android.view.Window w=dialog.getWindow();if(w!=null){w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0));w.addFlags(android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND);w.setDimAmount(0.44f);w.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);w.getAttributes().windowAnimations=com.kage.reader.R.style.YomiPopupAnimation;}
        dialog.show();if(w!=null){w.setGravity(Gravity.CENTER);w.setLayout(Math.min(screenWidth(c)-dp(c,40),dp(c,420)),ViewGroup.LayoutParams.WRAP_CONTENT);w.getDecorView().setPadding(0,0,0,0);}
    }

    private static java.lang.ref.WeakReference<android.app.Activity> noticeHost = new java.lang.ref.WeakReference<>(null);
    public static void noticeHost(android.app.Activity activity, boolean active){
        if(active)noticeHost=new java.lang.ref.WeakReference<>(activity);
        else if(noticeHost.get()==activity)noticeHost.clear();
    }
    /** Small confirmation pill in the app's own style: "Installed", "Bookmarked", "Downloading" and so on. */
    public static void toast(android.app.Activity activity, String text) {
        if (activity == null || activity instanceof com.kage.reader.ReaderActivity || text == null || text.trim().isEmpty()) return;
        if (activity.isFinishing() || activity.isDestroyed()) return;
        ViewGroup root = activity.findViewById(android.R.id.content);
        if (root == null) return;
        for (int i = root.getChildCount() - 1; i >= 0; i--) {
            View child = root.getChildAt(i);
            if (Boolean.TRUE.equals(child.getTag(R.id.yomi_toast_marker))) root.removeView(child);
        }
        TextView pill = text(activity, text, 13.5f, isDark()?0xFFFFFFFF:0xFF23262B, false);
        pill.setGravity(Gravity.CENTER_VERTICAL);
        pill.setPadding(dp(activity, 18), dp(activity, 11), dp(activity, 18), dp(activity, 11));
        GradientDrawable face = round(activity, isDark() ? 0xFF2B2D33 : 0xFFFFFFFF, 22);
        face.setStroke(Math.max(1, dp(activity, 1)), withAlpha(ACCENT, 96));
        pill.setBackground(face);
        pill.setElevation(dp(activity, 8));
        pill.setAlpha(0f);
        pill.setTag(R.id.yomi_toast_marker, Boolean.TRUE);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        lp.bottomMargin = dp(activity, 100);
        lp.leftMargin = dp(activity, 24);
        lp.rightMargin = dp(activity, 24);
        root.addView(pill, lp);
        pill.setTranslationY(dp(activity, 14));
        pill.animate().alpha(1f).translationY(0f).setDuration(170).start();
        pill.postDelayed(new Runnable() {
            @Override public void run() {
                pill.animate().alpha(0f).translationY(dp(activity, 8)).setDuration(180).withEndAction(new Runnable() {
                    @Override public void run() {
                        try { ((ViewGroup) pill.getParent()).removeView(pill); } catch (RuntimeException ignored) { }
                    }
                }).start();
            }
        }, 2100);
    }

    /** Rounded, app-coloured working popup that replaces the platform progress dialog. */
    public static android.app.Dialog progress(Context c, String label) {
        android.app.Dialog d = new android.app.Dialog(c);
        d.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        box.setPadding(dp(c, 26), dp(c, 22), dp(c, 26), dp(c, 22));
        box.setBackground(backgroundPopup(c, 22));
        box.addView(spinner(c), new LinearLayout.LayoutParams(dp(c, 28), dp(c, 28)));
        TextView t = text(c, label, 14, TEXT, false);
        t.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(c, 12);
        box.addView(t, lp);
        d.setContentView(box);
        d.setCancelable(false);
        d.setCanceledOnTouchOutside(false);
        android.view.Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0));
            w.addFlags(android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            w.setDimAmount(0.44f);
        }
        d.show();
        if (w != null) {
            w.setGravity(Gravity.CENTER);
            w.setLayout(Math.min(screenWidth(c) - dp(c, 64), dp(c, 300)), ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        return d;
    }

    public static void close(android.app.Dialog d) {
        try { if (d != null && d.isShowing()) d.dismiss(); } catch (RuntimeException ignored) { }
    }

    /** Successes become a short in-app confirmation; real failures stay readable as dialogs. Never in the reader. */
    public static void notice(Context c,String message) {
        if(message==null)return;
        if(!(c instanceof android.app.Activity)){android.app.Activity host=noticeHost.get();if(host!=null)host.runOnUiThread(()->notice(host,message));return;}
        String lower=message.toLowerCase(java.util.Locale.ROOT);
        boolean failure=lower.contains("failed")||lower.contains(" cannot ")||lower.startsWith("could not")||lower.startsWith("no browser")||lower.startsWith("no app can")||lower.startsWith("cannot")||lower.contains("not available");
        if(c instanceof com.kage.reader.ReaderActivity && !failure)return; // no success pills in the reader; failures remain actionable
        if(!failure){if(c instanceof android.app.Activity)toast((android.app.Activity)c,message);return;}
        if(c instanceof android.app.Activity){android.app.Activity a=(android.app.Activity)c;if(!a.isFinishing()&&!a.isDestroyed())message(c,"Unable to complete",message);}
        else android.util.Log.w("Yomi",message);
    }

    /** A real bottom-anchored sheet, not a platform floating dialog with default decor margins. */
    public static void showBottomSheet(final android.app.Dialog dialog, final View sheet) {
        Context c = dialog.getContext();
        stylePopupActions(sheet);
        final FrameLayout host = new FrameLayout(c);
        host.setOnClickListener(v -> dialog.dismiss());
        final android.widget.ScrollView scroll = new android.widget.ScrollView(c) {
            @Override protected void onMeasure(int widthSpec, int heightSpec) {
                int available = View.MeasureSpec.getSize(heightSpec);
                if (available == 0) available = getResources().getDisplayMetrics().heightPixels;
                // Keep the handle reachable in landscape/large text; overflowing content scrolls.
                int cap = Math.max(1, available - dp(getContext(), 32));
                super.onMeasure(widthSpec, View.MeasureSpec.makeMeasureSpec(cap, View.MeasureSpec.AT_MOST));
            }
        };
        scroll.setFillViewport(false);
        scroll.setClipToPadding(false);
        android.graphics.drawable.Drawable surface = sheet.getBackground();
        sheet.setBackground(null);
        scroll.setBackground(surface);
        scroll.setClipToOutline(true);
        scroll.setClickable(true);
        sheet.setClickable(true);
        scroll.addView(sheet, new android.widget.ScrollView.LayoutParams(-1, -2));
        host.addView(scroll, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
        final int left = sheet.getPaddingLeft(), top = sheet.getPaddingTop();
        final int right = sheet.getPaddingRight(), bottom = sheet.getPaddingBottom();
        host.setOnApplyWindowInsetsListener((v, insets) -> {
            int l, r, b, t;
            if (Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars()
                        | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime());
                l = bars.left; r = bars.right; b = bars.bottom; t = bars.top;
            } else {
                l = insets.getSystemWindowInsetLeft(); r = insets.getSystemWindowInsetRight();
                b = insets.getSystemWindowInsetBottom(); t = insets.getSystemWindowInsetTop();
            }
            // Sheet surface extends to the physical bottom; only its controls avoid system bars.
            host.setPadding(0, t, 0, 0);
            sheet.setPadding(left + l, top, right + r, bottom + b);
            return insets;
        });
        dialog.setContentView(host);
        android.view.Window w = dialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0x00000000));
            w.addFlags(android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND
                    | android.view.WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS
                    | android.view.WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN);
            android.view.WindowManager.LayoutParams attrs = w.getAttributes();
            attrs.dimAmount = 0.48f;
            attrs.windowAnimations = 0;
            attrs.x = 0; attrs.y = 0;
            attrs.horizontalMargin = 0; attrs.verticalMargin = 0;
            w.setAttributes(attrs);
            w.setStatusBarColor(0x00000000);
            w.setNavigationBarColor(0x00000000);
            if (Build.VERSION.SDK_INT >= 29) w.setNavigationBarContrastEnforced(false);
            if (Build.VERSION.SDK_INT >= 30) w.setDecorFitsSystemWindows(false);
            else w.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                    | (!isDark() && Build.VERSION.SDK_INT >= 26 ? View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR : 0));
        }
        dialog.show();
        if (w != null) {
            // Set AFTER show: PhoneWindow's default floating-dialog dimensions cannot overwrite it.
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
            w.setGravity(Gravity.BOTTOM);
            w.getDecorView().setPadding(0, 0, 0, 0);
            if (Build.VERSION.SDK_INT >= 30 && w.getDecorView().getWindowInsetsController() != null) {
                w.getDecorView().getWindowInsetsController().setSystemBarsAppearance(
                        isDark() ? 0 : android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
                                | android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS,
                        android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
                                | android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS);
            }
        }
        host.requestApplyInsets();
    }

    /** Toggle drawn by the app itself, so it follows the colour scheme and theme on every card. */
    public static Switch toggle(Context c, boolean checked, CompoundButton.OnCheckedChangeListener l) {
        ToggleSwitch sw = new ToggleSwitch(c);
        sw.setChecked(checked);
        if (l != null) sw.setOnCheckedChangeListener(l);
        return sw;
    }

    /**
     * Custom-drawn switch. On: solid accent track with a large thumb. Off: outlined track with a small
     * thumb. Colours are read from the theme tokens each time it draws. It extends Switch only so
     * existing code that holds a Switch keeps compiling; all drawing and tapping is handled here.
     */
    public static final class ToggleSwitch extends Switch {
        private final android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.RectF rect = new android.graphics.RectF();
        private float progress;
        private android.animation.ValueAnimator animator;
        private boolean ready;

        ToggleSwitch(Context c) {
            super(c);
            setShowText(false);
            setBackground(null);
            ready = true;
            progress = isChecked() ? 1f : 0f;
        }

        private float d(float v) {
            return v * getResources().getDisplayMetrics().density;
        }

        @Override
        public void setChecked(boolean checked) {
            super.setChecked(checked);
            // The superclass constructor calls this before our fields exist.
            if (!ready) return;
            float target = checked ? 1f : 0f;
            if (animator != null) animator.cancel();
            if (!isAttachedToWindow() || !isLaidOut()) {
                progress = target;
                invalidate();
                return;
            }
            animator = android.animation.ValueAnimator.ofFloat(progress, target);
            animator.setDuration(160);
            animator.addUpdateListener(new android.animation.ValueAnimator.AnimatorUpdateListener() {
                @Override
                public void onAnimationUpdate(android.animation.ValueAnimator a) {
                    progress = (Float) a.getAnimatedValue();
                    invalidate();
                }
            });
            animator.start();
        }

        @Override
        protected void onDetachedFromWindow() {
            if (animator != null) animator.cancel();
            progress = isChecked() ? 1f : 0f;
            super.onDetachedFromWindow();
        }

        @Override
        public void onMeasure(int widthSpec, int heightSpec) {
            setMeasuredDimension((int) d(52), (int) d(TOUCH_TARGET_DP));
        }

        /** A tap anywhere on the switch toggles it; dragging is not needed. */
        @Override
        public boolean onTouchEvent(android.view.MotionEvent e) {
            if (!isEnabled()) return false;
            switch (e.getActionMasked()) {
                case android.view.MotionEvent.ACTION_DOWN:
                    return true;
                case android.view.MotionEvent.ACTION_UP:
                    if (e.getX() >= 0 && e.getX() <= getWidth() && e.getY() >= 0 && e.getY() <= getHeight()) {
                        performClick();
                    }
                    return true;
                default:
                    return true;
            }
        }

        private static int mix(int from, int to, float t) {
            int a = (int) (((from >>> 24) & 0xFF) + (((to >>> 24) & 0xFF) - ((from >>> 24) & 0xFF)) * t);
            int r = (int) (((from >>> 16) & 0xFF) + (((to >>> 16) & 0xFF) - ((from >>> 16) & 0xFF)) * t);
            int g = (int) (((from >>> 8) & 0xFF) + (((to >>> 8) & 0xFF) - ((from >>> 8) & 0xFF)) * t);
            int b = (int) ((from & 0xFF) + ((to & 0xFF) - (from & 0xFF)) * t);
            return (a << 24) | (r << 16) | (g << 8) | b;
        }

        @Override
        protected void onDraw(android.graphics.Canvas canvas) {
            float p = progress;
            float tw = d(52);
            float th = d(32);
            float left = (getWidth() - tw) / 2f;
            float top = (getHeight() - th) / 2f;
            float radius = th / 2f;

            // Track fill fades in with the accent colour.
            paint.setStyle(android.graphics.Paint.Style.FILL);
            paint.setColor(mix(ACCENT & 0x00FFFFFF, ACCENT, p));
            rect.set(left, top, left + tw, top + th);
            canvas.drawRoundRect(rect, radius, radius, paint);

            // Outline fades out as the switch turns on.
            float stroke = d(2);
            paint.setStyle(android.graphics.Paint.Style.STROKE);
            paint.setStrokeWidth(stroke);
            paint.setColor(mix(TEXT2, TEXT2 & 0x00FFFFFF, p));
            rect.set(left + stroke / 2f, top + stroke / 2f, left + tw - stroke / 2f, top + th - stroke / 2f);
            canvas.drawRoundRect(rect, radius - stroke / 2f, radius - stroke / 2f, paint);

            // Thumb grows and slides to the right.
            float thumbR = d(8) + (d(12) - d(8)) * p;
            float cxOff = left + d(16);
            float cxOn = left + tw - d(16);
            float cx = cxOff + (cxOn - cxOff) * p;
            paint.setStyle(android.graphics.Paint.Style.FILL);
            paint.setColor(mix(TEXT2, ON_ACCENT, p));
            canvas.drawCircle(cx, top + th / 2f, thumbR, paint);
        }
    }

    /** Colours the status and navigation bars (and their icon contrast) to match the theme. */
    public static void styleSystemBars(android.app.Activity a) {
        android.view.Window w = a.getWindow();
        w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(BG));
        w.setStatusBarColor(BG);
        w.setNavigationBarColor(NAV);
        if (Build.VERSION.SDK_INT >= 30) {
            // PhoneWindow.getInsetsController() can dereference a null internal
            // DecorView before setContentView() on some Android/OEM versions.
            // getDecorView() creates the decor; the View API is safe before attach.
            final View decor = w.getDecorView();
            final int mask = android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                    | android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
            final int appearance = dark ? 0 : mask;
            android.view.WindowInsetsController wc = decor.getWindowInsetsController();
            if (wc != null) {
                wc.setSystemBarsAppearance(appearance, mask);
            } else {
                // Attachment can finish after content installation. Defer once;
                // never dereference a missing controller or retry indefinitely.
                decor.post(new Runnable() {
                    @Override public void run() {
                        if (a.isFinishing() || a.isDestroyed()) return;
                        android.view.WindowInsetsController attached = decor.getWindowInsetsController();
                        if (attached != null) attached.setSystemBarsAppearance(appearance, mask);
                    }
                });
            }
        } else {
            int flags = w.getDecorView().getSystemUiVisibility();
            flags &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            if (Build.VERSION.SDK_INT >= 26) flags &= ~View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            if (!dark) {
                flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                if (Build.VERSION.SDK_INT >= 26) flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            }
            w.getDecorView().setSystemUiVisibility(flags);
        }
    }

    /**
     * Lets the window extend under the status bar so a page can paint behind it. The shell still pads every
     * ordinary screen by the bar sizes, so only pages that opt in (details) actually draw there.
     */
    public static void enableEdgeToEdge(android.app.Activity a) {
        android.view.Window w = a.getWindow();
        w.setStatusBarColor(0x00000000);
        if (Build.VERSION.SDK_INT >= 30) {
            w.setDecorFitsSystemWindows(false);
        } else {
            View decor = w.getDecorView();
            decor.setSystemUiVisibility(decor.getSystemUiVisibility()
                    | View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN);
        }
    }

    /** Pads the view by the system bar (and keyboard) insets so content is never under them. */
    public static void applySystemInsets(View root) {
        root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override
            public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
                int l;
                int t;
                int r;
                int b;
                if (Build.VERSION.SDK_INT >= 30) {
                    android.graphics.Insets i = insets.getInsets(WindowInsets.Type.systemBars()
                            | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime());
                    l = i.left;
                    t = i.top;
                    r = i.right;
                    b = i.bottom;
                } else {
                    l = insets.getSystemWindowInsetLeft();
                    t = insets.getSystemWindowInsetTop();
                    r = insets.getSystemWindowInsetRight();
                    b = insets.getSystemWindowInsetBottom();
                }
                v.setPadding(l, t, r, b);
                return insets;
            }
        });
        root.requestApplyInsets();
    }
}
