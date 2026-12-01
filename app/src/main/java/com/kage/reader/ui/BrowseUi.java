package com.kage.reader.ui;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.net.Uri;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.kage.reader.KageApp;
import com.kage.reader.MainActivity;

import java.io.InputStream;
import java.util.Locale;

/** Small view helpers shared by the Browse screens. */
final class BrowseUi {
    private BrowseUi() {}

    /** Display name of a language code ("" means various). */
    static String languageName(String code) {
        if (code == null || code.isEmpty()) return "Various languages";
        Locale loc = Locale.forLanguageTag(code);
        String n = loc.getDisplayLanguage(loc);
        if (n == null || n.isEmpty() || n.equalsIgnoreCase(code)) return code.toUpperCase(Locale.ROOT);
        return n.substring(0, 1).toUpperCase(loc) + n.substring(1);
    }

    /** A rounded square holding a source logo (bundled asset, else the site's own icon, else a letter). */
    static FrameLayout logo(MainActivity activity, String sourceId, String name, String logoAsset,
                            String baseUrl, int sizeDp) {
        FrameLayout box = new FrameLayout(activity);
        box.setBackground(Ui.round(activity, Ui.PANEL_HI, 10));
        box.setClipToOutline(true);
        final TextView letter = Ui.text(activity, name == null || name.isEmpty() ? "?"
                : name.substring(0, 1).toUpperCase(Locale.ROOT), sizeDp / 2f, Ui.ACCENT, true);
        letter.setGravity(Gravity.CENTER);
        float hue = ((name == null ? 0 : name.hashCode()) & 0x7fffffff) % 360;
        letter.setTextColor(Color.HSVToColor(new float[]{hue, 0.65f, 0.75f}));
        box.addView(letter, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        ImageView iv = new ImageView(activity);
        iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        box.addView(iv, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        Bitmap bundled = null;
        if (logoAsset != null && !logoAsset.isEmpty()) {
            try (InputStream in = activity.getAssets().open("logos/" + logoAsset)) {
                bundled = BitmapFactory.decodeStream(in);
            } catch (Exception ignored) { }
        }
        Bitmap cached = null;
        if (bundled == null && baseUrl != null && !baseUrl.isEmpty()) {
            cached = KageApp.get().images().cachedLogo(sourceId, baseUrl);
        }
        if (bundled != null) {
            iv.setImageBitmap(bundled);
            letter.setVisibility(View.GONE);
        } else if (cached != null) {
            iv.setImageBitmap(cached);
            letter.setVisibility(View.GONE);
        } else if (baseUrl != null && !baseUrl.isEmpty()) {
            KageApp.get().images().loadLogo(iv, sourceId, baseUrl, new Runnable() {
                @Override public void run() { letter.setVisibility(View.GONE); }
            });
        }
        box.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(activity, sizeDp), Ui.dp(activity, sizeDp)));
        return box;
    }

    /** Standard list row skeleton: [leading][title / subtitle][trailing views...]. */
    static LinearLayout row(MainActivity activity, View leading, String title, String subtitle, View... trailing) {
        LinearLayout row = Ui.horizontal(activity);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(Ui.dp(activity, 72));
        row.setPadding(Ui.dp(activity, 16), Ui.dp(activity, 6), Ui.dp(activity, 8), Ui.dp(activity, 6));
        row.setBackground(Ui.interactive(activity, 0x00000000, 0));
        if (leading != null) {
            ViewGroup.LayoutParams lp = leading.getLayoutParams();
            row.addView(leading, lp != null ? lp : new LinearLayout.LayoutParams(Ui.dp(activity, 48), Ui.dp(activity, 48)));
        }
        LinearLayout text = Ui.vertical(activity);
        text.setPadding(Ui.dp(activity, 16), 0, Ui.dp(activity, 8), 0);
        TextView t = Ui.text(activity, title, 16, Ui.TEXT, false);
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        text.addView(t);
        if (subtitle != null && !subtitle.isEmpty()) {
            TextView s = Ui.text(activity, subtitle, 13, Ui.TEXT2, false);
            s.setSingleLine(true);
            s.setEllipsize(TextUtils.TruncateAt.END);
            s.setPadding(0, Ui.dp(activity, 2), 0, 0);
            text.addView(s);
        }
        row.addView(text, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        for (View v : trailing) row.addView(v);
        return row;
    }

    static TextView sectionHeader(MainActivity activity, String label) {
        TextView h = Ui.text(activity, label, 13, Ui.ACCENT, true);
        h.setPadding(Ui.dp(activity, 16), Ui.dp(activity, 18), Ui.dp(activity, 16), Ui.dp(activity, 6));
        return h;
    }

    /** Text action such as "Browse" or "Update". */
    static TextView textAction(MainActivity activity, String label, View.OnClickListener l) {
        TextView t = Ui.text(activity, label, 14, Ui.ACCENT, true);
        t.setGravity(Gravity.CENTER);
        t.setMinHeight(Ui.dp(activity, 48));
        t.setPadding(Ui.dp(activity, 12), 0, Ui.dp(activity, 12), 0);
        t.setBackground(Ui.interactive(activity, 0x00000000, 20));
        t.setOnClickListener(l);
        return t;
    }

    /** Round icon button. */
    static IconView iconAction(MainActivity activity, IconView.Kind kind, String description, View.OnClickListener l) {
        IconView i = new IconView(activity, kind, Ui.TEXT);
        int pad = Ui.dp(activity, 12);
        i.setPadding(pad, pad, pad, pad);
        i.setBackground(Ui.interactive(activity, 0x00000000, 24));
        i.setContentDescription(description);
        i.setOnClickListener(l);
        i.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(activity, 48), Ui.dp(activity, 48)));
        return i;
    }

    /** Opens a website in the browser. Returns false (and says so) if nothing can open it. */
    static void openWebsite(MainActivity activity, String url) {
        if (url == null || !url.startsWith("https://")) {
            Toast.makeText(activity, "This entry has no website address.", Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            activity.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (Exception e) {
            Toast.makeText(activity, "No app can open " + url, Toast.LENGTH_LONG).show();
        }
    }

    /** Shows the status text of a long-running action in a centred state view. */
    static LinearLayout message(MainActivity activity, String text) {
        LinearLayout box = Ui.vertical(activity);
        box.setGravity(Gravity.CENTER);
        box.setPadding(Ui.dp(activity, 28), Ui.dp(activity, 28), Ui.dp(activity, 28), Ui.dp(activity, 28));
        TextView t = Ui.text(activity, text, 15, Ui.TEXT2, false);
        t.setGravity(Gravity.CENTER);
        box.addView(t);
        return box;
    }
}
