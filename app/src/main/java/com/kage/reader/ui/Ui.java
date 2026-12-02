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
import com.kage.reader.core.Prefs;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

/** Design tokens and small view factories. Light / dark themes with a rose, ocean or dynamic accent. */
public final class Ui {
    public static final int SEARCH_BAR_HEIGHT_DP = 64;
    // Theme tokens. Set by applyTheme() before any screen is built; default is dark rose.
    public static int BG = 0xFF000000;
    public static int PANEL = 0xFF1B1B22;
    public static int PANEL_HI = 0xFF26262F;
    public static int NAV = 0xFF000000;
    public static int ACCENT = 0xFFD84B70;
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
        // Canvas and navigation always follow Light / Dark / System, including dynamic accents.
        BG = dark ? 0xFF000000 : 0xFFFFFFFF;
        NAV = BG;
        if (dark && KageApp.get().prefs().pureBlack()) {
            BG = 0xFF000000; NAV = 0xFF000000; PANEL = 0xFF0D0D10; PANEL_HI = 0xFF1A1A1F; DIVIDER = 0xFF202026;
        }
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
        d.setColor(color);
        d.setCornerRadius(dp(c, radiusDp));
        return d;
    }

    private static int withAlpha(int color, int alpha) {
        return (color & 0x00FFFFFF) | (alpha << 24);
    }

    private static int blendSurface(int color, int alpha, int background) {
        int inv = 255 - alpha;
        int red = (((color >> 16) & 255) * alpha + ((background >> 16) & 255) * inv) / 255;
        int green = (((color >> 8) & 255) * alpha + ((background >> 8) & 255) * inv) / 255;
        int blue = ((color & 255) * alpha + (background & 255) * inv) / 255;
        return 0xFF000000 | (red << 16) | (green << 8) | blue;
    }

    /** Search bar surface: accent tint plus hairline outline, so it never looks washed out. */
    public static android.graphics.drawable.Drawable searchField(Context c) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(dark ? blendSurface(ACCENT, 36, 0xFF151519) : blendSurface(ACCENT, 26, 0xFFFFFFFF));
        d.setCornerRadius(dp(c, 28));
        d.setStroke(Math.max(1, dp(c, 1)), dark ? 0x33FFFFFF : 0x22000000);
        return new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(withAlpha(ACCENT, 40)), d, null);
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
                android.content.res.ColorStateList.valueOf(withAlpha(ACCENT, 36)),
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
        t.setTextSize(sp * TEXT_SCALE);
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
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        return l;
    }

    public static View spacer(Context c, int heightDp) {
        View v = new View(c);
        v.setLayoutParams(new LinearLayout.LayoutParams(1, dp(c, heightDp)));
        return v;
    }

    public static ProgressBar spinner(Context c) {
        ProgressBar p = new ProgressBar(c);
        p.setIndeterminate(true);
        return p;
    }

    /** Rounded text button with a 48dp minimum touch target. */
    public static TextView button(Context c, String label, boolean primary, View.OnClickListener l) {
        TextView t = text(c, label, 14, primary ? ON_ACCENT : ACCENT, true);
        t.setGravity(Gravity.CENTER);
        t.setMinHeight(dp(c, TOUCH_TARGET_DP));
        t.setMinWidth(dp(c, TOUCH_TARGET_DP));
        t.setPadding(dp(c, 18), dp(c, 8), dp(c, 18), dp(c, 8));
        t.setBackground(interactive(c, primary ? ACCENT : PANEL_HI, 24));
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
        LinearLayout box = emptyChibi(c, "This source is unavailable.");
        box.addView(button(c, "Details", false, v -> message(c, title, message)));
        return box;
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

    public static LinearLayout errorState(Context c, String message, final Runnable retry) {
        LinearLayout box = emptyChibi(c, "This source is unavailable.");
        // Keep full error diagnostics on demand without a decorative caption.
        if (message != null && !message.trim().isEmpty())
            box.addView(button(c, "Details", false, v -> message(c, "Loading details", message)));
        if (retry != null) {
            box.addView(spacer(c, 14));
            box.addView(button(c, "Retry", false, v -> retry.run()));
        }
        return box;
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
        return new AlertDialog.Builder(c, dark ? android.R.style.Theme_Material_Dialog_Alert
                : android.R.style.Theme_Material_Light_Dialog_Alert);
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
        if (!selected) d.setStroke(dp(c, 1), DIVIDER);
        t.setBackground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(withAlpha(ACCENT, 36)), d, round(c, 0xFFFFFFFF, 10)));
        t.setOnClickListener(l);
        return t;
    }

    /** Segmented control (System / Light / Dark style). */
    public static LinearLayout segmented(Context c, String[] labels, int selected, final IntListener l) {
        LinearLayout row = horizontal(c);
        GradientDrawable frame = round(c, 0x00000000, 22);
        frame.setStroke(dp(c, 1), TEXT2);
        row.setBackground(frame);
        row.setClipToOutline(true);
        for (int i = 0; i < labels.length; i++) {
            final int index = i;
            boolean on = i == selected;
            TextView t = text(c, labels[i], 14, on ? PILL_TEXT : TEXT, on);
            t.setGravity(Gravity.CENTER);
            t.setMinHeight(dp(c, TOUCH_TARGET_DP));
            t.setPadding(dp(c, 6), dp(c, 8), dp(c, 6), dp(c, 8));
            t.setSelected(on);
            t.setBackground(interactive(c, on ? PILL : 0x00000000, 0));

            t.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    l.on(index);
                }
            });
            row.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        }
        return row;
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
