/*
 * Copyright 2026 The Canopy Launcher authors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package org.canopy.launcher;

import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.RippleDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

/**
 * Canopy's one design, used by every screen: pure black, white type, and a hairline between things.
 * No cards, no rounded boxes, no tints, no themes. Everything runs edge to edge; text starts on one margin (SIDE).
 */
public final class Ui {
    private Ui() {}

    /** The margin all text starts on, everywhere (dp). */
    static final int SIDE = 24;

    public static final class Palette {
        /** The page, a sheet that rises over it, and a pressed / selected patch. */
        final int bg, raised, lift;
        final int text, subtext, divider;
        /** What is on or chosen: white, with black on top of it. */
        final int accent, onAccent;

        Palette(int black, int white) {
            bg = onAccent = black;
            text = accent = white;
            raised = 0xFF0E0E0E;
            lift = 0xFF1C1C1C;
            subtext = 0xFF9A9A9A;
            divider = 0xFF242424;
        }
    }

    private static final Palette BLACK = new Palette(0xFF000000, 0xFFFFFFFF);
    private static final int PRESS = 0x33FFFFFF;

    public static Palette palette(Context c) { return BLACK; }

    // ------------------------------------------------------------------ size

    public static int dp(Context c, float v) { return Math.round(v * c.getResources().getDisplayMetrics().density); }

    /** The page margin in pixels; on tablets and unfolded phones it grows so lines never get too long to read. */
    public static int side(Context c) { return dp(c, SIDE) + sideFor(c, 760); }

    /** One physical-looking hairline. */
    public static int hair(Context c) { return Math.max(1, Math.round(dp(c, 1) * 0.6f)); }

    /** Tablet or unfolded foldable (the shorter side is 600 dp or more). */
    public static boolean large(Context c) { return c.getResources().getConfiguration().smallestScreenWidthDp >= 600; }
    /** The window is wide right now (tablet, unfolded foldable, or any landscape that is 600 dp+ wide). */
    public static boolean wide(Context c) { return widthDp(c) >= 600; }
    /** Width in dp of the current window. */
    public static int widthDp(Context c) { return c.getResources().getConfiguration().screenWidthDp; }
    /** Extra space on each side that keeps content no wider than maxDp (0 on phones). */
    public static int sideFor(Context c, int maxDp) {
        int w = widthDp(c);
        return w > maxDp ? dp(c, (w - maxDp) / 2f) : 0;
    }

    private static int smallPhone = -1;
    /** Phones under 6.5 inches use slightly smaller icons and one row fewer by default. */
    public static boolean smallPhone(Context c) {
        if (smallPhone < 0) {
            android.util.DisplayMetrics m = c.getResources().getDisplayMetrics();
            double w = m.widthPixels / (double) m.xdpi, h = m.heightPixels / (double) m.ydpi;
            smallPhone = Math.sqrt(w * w + h * h) < 6.5 && !large(c) ? 1 : 0;
        }
        return smallPhone == 1;
    }

    /** Size factor for home icons: 0.9 on small phones, so the grid and dock don't feel cramped. */
    public static float compact(Context c) { return smallPhone(c) ? 0.9f : 1f; }

    // ------------------------------------------------------------------ colour

    public static int alpha(int color, int a) { return (color & 0x00FFFFFF) | (a << 24); }

    public static boolean isLight(int color) {
        return 0.299 * Color.red(color) + 0.587 * Color.green(color) + 0.114 * Color.blue(color) > 170;
    }

    /** Black on light colours, white on dark ones. */
    public static int textOn(int bg) { return isLight(bg) ? 0xFF000000 : 0xFFFFFFFF; }

    private static Boolean wallLight;

    /** Only matters when you chose to show your wallpaper: is it so light that text on it must be black? */
    public static synchronized boolean wallpaperIsLight(Context c) {
        if (!Prefs.wallpaper(c)) return false;
        if (wallLight != null) return wallLight;
        boolean light = false;
        try {
            android.app.WallpaperColors wc = android.app.WallpaperManager.getInstance(c).getWallpaperColors(android.app.WallpaperManager.FLAG_SYSTEM);
            light = wc != null && (wc.getColorHints() & android.app.WallpaperColors.HINT_SUPPORTS_DARK_TEXT) != 0;
        } catch (RuntimeException e) { CrashLog.quiet(e); }
        wallLight = light;
        return light;
    }

    public static synchronized void resetWallpaper() { wallLight = null; }

    /** Colour for text drawn on the home screen. */
    public static int onHome(Context c) { return wallpaperIsLight(c) ? 0xFF000000 : 0xFFFFFFFF; }

    // ------------------------------------------------------------------ surfaces

    /** A flat patch of colour. */
    public static Drawable fill(int color) { return new ColorDrawable(color); }

    /** A flat patch that lights up when pressed (0 = the page shows through). */
    public static Drawable press(int color) {
        return new RippleDrawable(ColorStateList.valueOf(PRESS), color == 0 ? null : new ColorDrawable(color), new ColorDrawable(0xFFFFFFFF));
    }

    static final int TOP = 1, BOTTOM = 2, ALL = 15;

    /** A flat patch with hairlines on the given edges. */
    public static final class Edge extends Drawable {
        private final Paint fill = new Paint(), line = new Paint();
        private final int edges, w, inset;
        Edge(int color, int lineColor, int width, int edges, int inset) {
            fill.setColor(color);
            line.setColor(lineColor);
            w = width;
            this.edges = edges;
            this.inset = inset;
        }
        @Override public void draw(Canvas c) {
            android.graphics.Rect b = getBounds();
            if (fill.getAlpha() != 0) c.drawRect(b, fill);
            if ((edges & TOP) != 0) c.drawRect(b.left + inset, b.top, b.right - inset, b.top + w, line);
            if ((edges & BOTTOM) != 0) c.drawRect(b.left + inset, b.bottom - w, b.right - inset, b.bottom, line);
            if (edges == ALL) {
                c.drawRect(b.left, b.top, b.left + w, b.bottom, line);
                c.drawRect(b.right - w, b.top, b.right, b.bottom, line);
            }
        }
        @Override public void setAlpha(int a) { line.setAlpha(a); }
        @Override public void setColorFilter(android.graphics.ColorFilter f) { line.setColorFilter(f); }
        @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
    }

    public static Drawable edge(Context c, int color, int edges) { return new Edge(color, BLACK.divider, hair(c), edges, 0); }

    /** A pressable patch with hairlines. */
    public static Drawable pressEdge(Context c, int color, int edges) {
        return new RippleDrawable(ColorStateList.valueOf(PRESS), edge(c, color, edges), new ColorDrawable(0xFFFFFFFF));
    }

    /** The mark under the open tab: a short white line. */
    public static Drawable tabMark(Context c) { return new Edge(0, BLACK.accent, dp(c, 2), BOTTOM, 0); }

    public static View line(Context c) {
        View v = new View(c);
        v.setBackgroundColor(BLACK.divider);
        v.setLayoutParams(new LinearLayout.LayoutParams(-1, hair(c)));
        return v;
    }

    // ------------------------------------------------------------------ type

    static final Typeface MEDIUM = Typeface.create("sans-serif-medium", Typeface.NORMAL);
    static final Typeface LIGHT = Typeface.create("sans-serif-light", Typeface.NORMAL);

    public static TextView text(Context c, CharSequence s, float sp, int color) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        return t;
    }

    /** A page's name: large and light. */
    public static TextView title(Context c, CharSequence s) {
        TextView t = text(c, s, 36, BLACK.text);
        t.setTypeface(LIGHT);
        t.setLetterSpacing(-0.02f);
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        return t;
    }

    /** The small grey line that names a section. */
    public static TextView label(Context c, CharSequence s) {
        TextView t = text(c, s, 13, BLACK.subtext);
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        return t;
    }

    // ------------------------------------------------------------------ controls

    /** A button: white with black text for the main action, a hairline box for the others. */
    public static TextView button(Context c, String label, boolean primary) {
        TextView t = text(c, label, 14, primary ? BLACK.onAccent : BLACK.text);
        t.setTypeface(MEDIUM);
        t.setGravity(Gravity.CENTER);
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        t.setMinHeight(dp(c, 44));
        t.setPadding(dp(c, 20), 0, dp(c, 20), 0);
        t.setBackground(primary ? new RippleDrawable(ColorStateList.valueOf(0x33000000), new ColorDrawable(BLACK.accent), null)
                : new RippleDrawable(ColorStateList.valueOf(PRESS), new Edge(0, 0xFF4A4A4A, hair(c), ALL, 0), new ColorDrawable(0xFFFFFFFF)));
        t.setClickable(true);
        return t;
    }

    public static ImageView iconButton(Context c, int res, int tint, View.OnClickListener l) {
        ImageView iv = new ImageView(c);
        iv.setImageResource(res);
        iv.setImageTintList(ColorStateList.valueOf(tint));
        int p = dp(c, 11);
        iv.setPadding(p, p, p, p);
        iv.setBackground(new RippleDrawable(ColorStateList.valueOf(PRESS), null, null));
        iv.setOnClickListener(l);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        return iv;
    }

    public static Drawable tinted(Context c, int res, int color) {
        Drawable d = c.getDrawable(res).mutate();
        d.setTint(color);
        return d;
    }

    /** White when on, dim when off: a small flat track with a dot. */
    public static void tintSwitch(android.widget.Switch s) {
        Context c = s.getContext();
        s.setThumbDrawable(new Knob(dp(c, 22), dp(c, 22), dp(c, 5), BLACK.onAccent, BLACK.subtext));
        s.setTrackDrawable(new Knob(dp(c, 42), dp(c, 22), 0, BLACK.accent, 0xFF2A2A2A));
        s.setThumbTintList(null);
        s.setTrackTintList(null);
        s.setSwitchMinWidth(dp(c, 42));
        s.setBackground(null);
    }

    /** A round-ended shape with one colour when checked and another when not. */
    private static final class Knob extends Drawable {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int w, h, inset, on, off;
        Knob(int w, int h, int inset, int on, int off) { this.w = w; this.h = h; this.inset = inset; this.on = on; this.off = off; p.setColor(off); }
        @Override public boolean isStateful() { return true; }
        @Override protected boolean onStateChange(int[] state) {
            int col = off;
            for (int x : state) if (x == android.R.attr.state_checked) col = on;
            if (col == p.getColor()) return false;
            p.setColor(col);
            invalidateSelf();
            return true;
        }
        @Override public int getIntrinsicWidth() { return w; }
        @Override public int getIntrinsicHeight() { return h; }
        @Override public void draw(Canvas c) {
            android.graphics.Rect b = getBounds();
            float r = (b.height() - 2f * inset) / 2f;
            c.drawRoundRect(b.left + inset, b.top + inset, b.right - inset, b.bottom - inset, r, r, p);
        }
        @Override public void setAlpha(int a) { p.setAlpha(a); }
        @Override public void setColorFilter(android.graphics.ColorFilter f) { p.setColorFilter(f); }
        @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
    }

    /** A bare text field: white text on black, no box. */
    public static EditText field(Context c) {
        EditText e = new EditText(c);
        e.setTextColor(BLACK.text);
        e.setHintTextColor(BLACK.subtext);
        e.setHighlightColor(0x55FFFFFF);
        e.setBackground(null);
        tintCursor(c, e);
        return e;
    }

    /** A one-line field with a hairline under it. */
    public static EditText lineField(Context c) {
        EditText e = field(c);
        e.setSingleLine(true);
        e.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        e.setBackground(new Edge(0, 0xFF4A4A4A, hair(c), BOTTOM, 0));
        e.setPadding(0, dp(c, 10), 0, dp(c, 10));
        return e;
    }

    private static void tintCursor(Context c, EditText e) {
        android.graphics.drawable.ShapeDrawable cur = new android.graphics.drawable.ShapeDrawable();
        cur.setIntrinsicWidth(dp(c, 2));
        cur.getPaint().setColor(BLACK.text);
        e.setTextCursorDrawable(cur);
    }

    // ------------------------------------------------------------------ sheets (every dialog)

    /** Every dialog is a full-width sheet that rises from the bottom edge. */
    public static AlertDialog.Builder dialog(final Context c) {
        return new AlertDialog.Builder(c, R.style.Theme_Canopy_Sheet) {
            @Override public AlertDialog create() {
                final AlertDialog d = super.create();
                Window w = d.getWindow();
                if (w != null) {
                    w.setBackgroundDrawable(edge(c, BLACK.raised, TOP));
                    w.setGravity(Gravity.BOTTOM);
                    w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE); // rises above the keyboard
                    w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    w.setDimAmount(0.6f);
                    w.setWindowAnimations(0);
                    w.setNavigationBarColor(BLACK.raised);
                }
                d.setOnShowListener(new DialogInterface.OnShowListener() {
                    @Override public void onShow(DialogInterface di) { dress(c, d); }
                });
                return d;
            }
        };
    }

    private static View part(AlertDialog d, String id) {
        int i = d.getContext().getResources().getIdentifier(id, "id", "android");
        return i == 0 ? null : d.findViewById(i);
    }

    private static void dress(Context c, AlertDialog d) {
        Window w = d.getWindow();
        if (w == null) return;
        View sheet = w.getDecorView();
        sheet.setTranslationY(dp(c, 60));
        sheet.setAlpha(0f);
        sheet.animate().translationY(0).alpha(1f).setDuration(Anim.dur(c, 260)).setInterpolator(Anim.OUT).start();
        View title = part(d, "alertTitle");
        if (title instanceof TextView) {
            TextView t = (TextView) title;
            t.setTypeface(LIGHT);
            t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 26);
            t.setTextColor(BLACK.text);
            t.setSingleLine(false);
        }
        View body = d.findViewById(android.R.id.message);
        if (body instanceof TextView) {
            TextView msg = (TextView) body;
            msg.setTextColor(0xFFC4C4C4);
            msg.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
            msg.setLineSpacing(0, 1.2f);
        }
        if (d.getListView() != null) {
            d.getListView().setDivider(null);
            d.getListView().setSelector(press(0));
        }
        dressButtons(c, d);
    }

    /** The dialog's own buttons are swapped for ours, side by side and as wide as the sheet. */
    private static void dressButtons(Context c, AlertDialog d) {
        LinearLayout bar = new LinearLayout(c);
        bar.setPadding(dp(c, SIDE), dp(c, 12), dp(c, SIDE), dp(c, 20));
        View nativeBar = null;
        for (int which : new int[]{DialogInterface.BUTTON_NEUTRAL, DialogInterface.BUTTON_NEGATIVE, DialogInterface.BUTTON_POSITIVE}) {
            final android.widget.Button nb = d.getButton(which);
            if (nb == null) continue;
            if (nativeBar == null && nb.getParent() instanceof View) nativeBar = (View) nb.getParent();
            if (nb.getVisibility() != View.VISIBLE || TextUtils.isEmpty(nb.getText())) continue;
            TextView b = button(c, String.valueOf(nb.getText()), which == DialogInterface.BUTTON_POSITIVE);
            b.setPadding(dp(c, 6), 0, dp(c, 6), 0);
            b.setOnClickListener(clicks(nb));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(c, 48), 1);
            if (bar.getChildCount() > 0) lp.leftMargin = dp(c, 10);
            bar.addView(b, lp);
        }
        View parent = part(d, "parentPanel");
        if (bar.getChildCount() == 0 || nativeBar == null || !(parent instanceof ViewGroup)) return;
        Object panel = nativeBar.getParent();
        (panel instanceof View && ((View) panel).getParent() == parent ? (View) panel : nativeBar).setVisibility(View.GONE);
        ((ViewGroup) parent).addView(bar, new LinearLayout.LayoutParams(-1, -2));
    }

    private static View.OnClickListener clicks(final View target) {
        return new View.OnClickListener() { @Override public void onClick(View v) { target.performClick(); } };
    }

    /** A text field inside a sheet, on the page margin. */
    public static View inSheet(Context c, View field) {
        android.widget.FrameLayout f = new android.widget.FrameLayout(c);
        f.setPadding(dp(c, SIDE), dp(c, 8), dp(c, SIDE), dp(c, 8));
        f.addView(field);
        return f;
    }

    public static void toast(Context c, CharSequence s) { Toast.makeText(c.getApplicationContext(), s, Toast.LENGTH_SHORT).show(); }

    // ------------------------------------------------------------------ window

    /** Targeting Android 16+ turns Activity.onBackPressed() off: route back to it again. */
    public static void keepBack(final android.app.Activity a) {
        if (android.os.Build.VERSION.SDK_INT < 33) return;
        a.getOnBackInvokedDispatcher().registerOnBackInvokedCallback(android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT,
            new android.window.OnBackInvokedCallback() { @Override public void onBackInvoked() { a.onBackPressed(); } });
    }

    public static void edgeToEdge(Window w) {
        w.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
        w.setStatusBarColor(Color.TRANSPARENT);
        w.setNavigationBarColor(Color.TRANSPARENT);
        w.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
    }

    /**
     * Decodes a downloaded picture safely: a tiny file can declare a 30 000 × 30 000 image, which ran the
     * launcher out of memory (any web page could do this through its media artwork). Scaled to at most {@code maxPx}.
     */
    static android.graphics.Bitmap decodeCapped(byte[] b, int maxPx) {
        if (b == null || b.length == 0) return null;
        try {
            android.graphics.BitmapFactory.Options o = new android.graphics.BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            android.graphics.BitmapFactory.decodeByteArray(b, 0, b.length, o);
            if (o.outWidth <= 0 || o.outHeight <= 0) return null;
            int s = 1;
            while (Math.max(o.outWidth, o.outHeight) / (s * 2) >= maxPx) s *= 2;
            o = new android.graphics.BitmapFactory.Options();
            o.inSampleSize = s;
            return android.graphics.BitmapFactory.decodeByteArray(b, 0, b.length, o);
        } catch (Throwable t) { return null; }
    }

    /** Reads at most {@code max} bytes from a stream (a page can't feed the launcher an endless file). */
    static byte[] readCapped(java.io.InputStream in, int max) throws java.io.IOException {
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) { out.write(buf, 0, n); if (out.size() > max) return new byte[0]; } // too big: nothing
        return out.toByteArray();
    }

    /**
     * True only when {@code authority} belongs to the real Grove app {@code pkg}. Another app could claim the
     * same provider name (none of these are protected by a shared signature), and would then be sent your notes,
     * tasks or history, or feed the feed made-up data.
     */
    static boolean groveProvider(Context c, String authority, String pkg) {
        try {
            android.content.pm.ProviderInfo pi = c.getPackageManager().resolveContentProvider(authority, 0);
            return pi != null && pkg.equals(pi.packageName);
        } catch (RuntimeException e) { return false; }
    }
}
