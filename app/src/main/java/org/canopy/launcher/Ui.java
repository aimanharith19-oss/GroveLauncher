/*
 * Copyright 2026 The Canopy Launcher authors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package org.canopy.launcher;

import android.app.AlertDialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.view.Window;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

/** Small UI toolkit so the whole app can be built without XML layouts or support libraries. */
public final class Ui {
    private Ui() {}

    public static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    public static boolean night(Context c) {
        String t = Prefs.theme(c);
        if ("dark".equals(t)) return true;
        if ("light".equals(t)) return false;
        if ("time".equals(t)) {
            java.util.Calendar cal = java.util.Calendar.getInstance();
            int now = cal.get(java.util.Calendar.HOUR_OF_DAY) * 60 + cal.get(java.util.Calendar.MINUTE);
            int from = Prefs.sp(c).getInt("theme_from", 20 * 60), to = Prefs.sp(c).getInt("theme_to", 6 * 60);
            return from <= to ? now >= from && now < to : now >= from || now < to;
        }
        return (c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
    }

    public static final class Palette {
        public int bg, surface, surfaceAlt, text, subtext, divider, accent, onAccent;
        /** Glass: rim colour, light glass, control rim, press tint, and thick (nearly solid) glass for pop-ups. */
        public int stroke, subtle, ctrlStroke, press, thick;
        public boolean night;
    }

    private static Palette cached;
    private static long cachedAt;
    private static int cachedUiMode = -1;

    /** Forget the cached palette (called whenever a setting changes). */
    public static void clearPaletteCache() { cached = null; drawerPal = null; }

    /** The colours: built once and reused (it is asked for on every draw of some views); rebuilt when settings or dark mode change. */
    public static Palette palette(Context c) {
        int ui = c.getResources().getConfiguration().uiMode;
        long now = android.os.SystemClock.uptimeMillis();
        Palette k = cached;
        int sys = systemTone(c); // changes when the wallpaper (Material You) colours change
        if (k != null && ui == cachedUiMode && sys == cachedSys && now - cachedAt < 60000L) return k;
        k = buildPalette(c);
        cached = k;
        cachedUiMode = ui;
        cachedSys = sys;
        cachedAt = now;
        return k;
    }

    private static int cachedSys;

    // ------------------------------------------------------------------ app drawer background (Settings > App drawer > Background)
    private static Palette drawerPal;
    private static int drawerBgCached;

    /** What the drawer's background follows: "you" (Material You), or the feed's choice ("dark", "white", "color"). */
    static String drawerBgMode(Context c) {
        String m = Prefs.sp(c).getString("drawer_bg", "you");
        if ("feed".equals(m)) {
            String f = Prefs.feedBg(c);
            m = "you".equals(f) ? "you" : f;
        }
        return m;
    }

    /** The drawer's background colour (before its opacity is applied). */
    public static int drawerBg(Context c) {
        String m = drawerBgMode(c);
        if ("dark".equals(m)) return 0xFF0B0B0C;
        if ("white".equals(m)) return 0xFFFFFFFF;
        if ("color".equals(m)) return 0xFF000000 | Prefs.feedColor(c);
        return palette(c).bg;
    }

    /** Text and card colours for the drawer, readable on its background (a dark drawer gets light text even in light mode). */
    public static Palette drawerPalette(Context c) {
        int bg = drawerBg(c);
        Palette p = drawerPal;
        if (p != null && drawerBgCached == bg) return p;
        String m = drawerBgMode(c);
        boolean night;
        String tx = Prefs.glassText(c);
        if ("white".equals(tx)) night = true;
        else if ("black".equals(tx)) night = false;
        else if ("you".equals(m)) night = night(c);
        else if (Prefs.drawerOpacity(c) < 45 && !"white".equals(m)) night = true; // mostly see-through: the dimmed, blurred wallpaper decides
        else night = !isLight(bg);
        p = night == night(c) ? palette(c) : buildPalette(c, night);
        drawerPal = p;
        drawerBgCached = bg;
        return p;
    }
    /** Colours for the feed: text readable on the feed's own background (dark tint → white text), or your choice. */
    public static Palette feedPalette(Context c) {
        String tx = Prefs.glassText(c);
        boolean night;
        if ("white".equals(tx)) night = true;
        else if ("black".equals(tx)) night = false;
        else {
            String f = Prefs.feedBg(c);
            if ("white".equals(f)) night = false;
            else if ("dark".equals(f)) night = Prefs.feedDim(c) >= 25 || night(c);
            else if ("color".equals(f)) night = !isLight(Prefs.feedColor(c));
            else night = night(c);
        }
        return night == night(c) ? palette(c) : buildPalette(c, night);
    }

    /** One of the system's wallpaper-derived colours: when it differs, the cached palette is stale. */
    public static int systemTone(Context c) {
        if (android.os.Build.VERSION.SDK_INT < 31) return 0;
        try { return c.getApplicationContext().getColor(android.R.color.system_accent2_50) ^ c.getApplicationContext().getColor(android.R.color.system_accent1_500); } catch (Throwable t) { return 0; }
    }

    private static Palette buildPalette(Context c) { return buildPalette(c, night(c)); }

    private static Palette buildPalette(Context c, boolean forceNight) {
        Palette p = new Palette();
        p.night = forceNight;
        if (p.night) {
            p.bg = 0xFF0F1412; p.surface = 0xFF19201C; p.surfaceAlt = 0xFF243029;
            p.text = 0xFFE8EFEA; p.subtext = 0xFF9DAEA4; p.divider = 0x22FFFFFF;
        } else {
            p.bg = 0xFFF4F7F5; p.surface = 0xFFFFFFFF; p.surfaceAlt = 0xFFE6EDE8;
            p.text = 0xFF15201A; p.subtext = 0xFF56685D; p.divider = 0x1F000000;
        }
        // Liquid Glass: see-through white panels over the blurred wallpaper
        if (p.night) {
            p.bg = 0xFF0B1311; p.surface = 0x24FFFFFF; p.surfaceAlt = 0x3DFFFFFF; p.thick = 0xE8252C2A;
            p.text = 0xFFFFFFFF; p.subtext = 0xC8FFFFFF; p.divider = 0x1FFFFFFF;
            p.stroke = 0x5CFFFFFF; p.subtle = 0x1FFFFFFF; p.ctrlStroke = 0x40FFFFFF; p.press = 0x26FFFFFF;
        } else {
            p.bg = 0xFFE9EFEC; p.surface = 0x8CFFFFFF; p.surfaceAlt = 0xD9FFFFFF; p.thick = 0xF2F6F8F7;
            p.text = 0xFF0B0C0C; p.subtext = 0xFF3B403D; p.divider = 0x1A000000;
            p.stroke = 0xCCFFFFFF; p.subtle = 0x80FFFFFF; p.ctrlStroke = 0x99FFFFFF; p.press = 0x14000000;
        }
        // your own glass strength (Settings > Look & feel > Glass)
        int go = Prefs.glassOpacity(c), po = Prefs.popupOpacity(c);
        if (go > 0) {
            int a = Math.round(go * 2.55f);
            p.surface = alpha(p.surface, a);
            p.surfaceAlt = alpha(p.surfaceAlt, Math.min(255, a + 0x28));
        }
        if (po > 0) p.thick = alpha(p.thick, Math.round(po * 2.55f));
        p.accent = Prefs.accent(c);
        p.onAccent = isLight(p.accent) ? 0xFF101010 : 0xFFFFFFFF;
        return p;
    }

    /** Tablet or unfolded foldable (Material "medium / expanded": the shorter side is 600 dp or more). */
    public static boolean large(Context c) { return c.getResources().getConfiguration().smallestScreenWidthDp >= 600; }
    /** The window is wide right now (tablet, unfolded foldable, or any landscape that is 600 dp+ wide). */
    public static boolean wide(Context c) { return c.getResources().getConfiguration().screenWidthDp >= 600; }
    /** Width in dp of the current window. */
    public static int widthDp(Context c) { return c.getResources().getConfiguration().screenWidthDp; }
    /** Side space that keeps a bar / list a comfortable reading width on big screens (0 on phones). */
    public static int sideFor(Context c, int maxDp) {
        int w = widthDp(c);
        return w > maxDp ? dp(c, (w - maxDp) / 2f) : 0;
    }

    private static int smallPhone = -1;
    /** True on phones under 6.5 inches (screen diagonal): the home screen then uses slightly smaller icons and one row fewer by default. */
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

    public static boolean isLight(int color) {
        double l = 0.299 * Color.red(color) + 0.587 * Color.green(color) + 0.114 * Color.blue(color);
        return l > 170;
    }

    /** Readable text for a background colour: near-black on light, white on dark. */
    public static int textOn(int bg) { return isLight(bg) ? 0xFF111111 : 0xFFFFFFFF; }

    private static Boolean wallLight;

    /** Is the home wallpaper light (so text drawn straight on it should be dark)? Cached; call resetWallpaper() on change. */
    public static boolean wallpaperIsLight(Context c) {
        if (wallLight != null) return wallLight;
        boolean light = false;
        try {
            if (android.os.Build.VERSION.SDK_INT >= 27) {
                android.app.WallpaperColors wc = android.app.WallpaperManager.getInstance(c)
                        .getWallpaperColors(android.app.WallpaperManager.FLAG_SYSTEM);
                if (wc != null) {
                    if (android.os.Build.VERSION.SDK_INT >= 31) {
                        light = (wc.getColorHints() & android.app.WallpaperColors.HINT_SUPPORTS_DARK_TEXT) != 0;
                    } else {
                        light = isLight(wc.getPrimaryColor().toArgb());
                    }
                }
            }
        } catch (Throwable ignored) { }
        wallLight = light;
        return light;
    }

    public static void resetWallpaper() { wallLight = null; }

    /** Colour for text drawn directly on the wallpaper (home labels, feed header…), following the wallpaper. */
    public static int onWallpaper(Context c) { return wallpaperIsLight(c) ? 0xFF111111 : 0xFFFFFFFF; }

    /** Text colour for the feed's own text (greeting, quote…), matching its background setting. */
    public static int feedFg(Context c) {
        String bg = Prefs.feedBg(c);
        if ("white".equals(bg)) return 0xFF111111;
        if ("color".equals(bg) || "you".equals(bg)) return isLight(Prefs.feedColor(c)) ? 0xFF111111 : 0xFFFFFFFF;
        return onWallpaper(c);
    }

    public static int feedShadow(Context c) {
        return "dark".equals(Prefs.feedBg(c)) ? onWallpaperShadow(c) : 0x00000000;
    }

    /** Matching soft shadow for that text. */
    public static int onWallpaperShadow(Context c) { return wallpaperIsLight(c) ? 0x55FFFFFF : 0x99000000; }

    public static int mix(int a, int b, float t) {
        int ar = (a >> 16) & 0xFF, ag = (a >> 8) & 0xFF, ab = a & 0xFF, br = (b >> 16) & 0xFF, bgc = (b >> 8) & 0xFF, bb = b & 0xFF;
        return 0xFF000000 | (Math.round(ar + (br - ar) * t) << 16) | (Math.round(ag + (bgc - ag) * t) << 8) | Math.round(ab + (bb - ab) * t);
    }

    // ------------------------------------------------------------------ Liquid Glass

    /** Corner radius: glass cards are softly rounded, controls (buttons, tabs, search) are full pills. */
    public static float radius(Context c, boolean control, float ignored) { return dp(c, control ? 100 : 26); }

    /** Liquid Glass: a see-through fill, a thin rim that is bright at the top, and a soft shine across the top. */
    public static final class Glass extends Drawable {
        private final android.graphics.Paint fill = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.Paint rim = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.Paint shine = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.Path path = new android.graphics.Path();
        private final android.graphics.RectF r = new android.graphics.RectF();
        private final float rad, rimW;
        private final int rimTop, rimBottom, shineA;
        private float cr;

        public Glass(int color, float radiusPx, float rimPx, int rimTop, int rimBottom, int shineAlpha) {
            fill.setColor(color);
            rad = radiusPx; rimW = rimPx; this.rimTop = rimTop; this.rimBottom = rimBottom; shineA = shineAlpha;
            rim.setStyle(android.graphics.Paint.Style.STROKE);
            rim.setStrokeWidth(rimPx);
        }

        @Override protected void onBoundsChange(android.graphics.Rect b) {
            r.set(b);
            r.inset(rimW / 2f, rimW / 2f);
            cr = Math.min(rad, Math.min(r.width(), r.height()) / 2f);
            path.reset();
            path.addRoundRect(r, cr, cr, android.graphics.Path.Direction.CW);
            rim.setShader(new android.graphics.LinearGradient(0, b.top, 0, b.bottom, rimTop, rimBottom, android.graphics.Shader.TileMode.CLAMP));
            float h = Math.min(b.height() * 0.55f, cr * 2.2f + 1);
            shine.setShader(new android.graphics.LinearGradient(0, b.top, 0, b.top + h, (shineA << 24) | 0xFFFFFF, 0x00FFFFFF, android.graphics.Shader.TileMode.CLAMP));
        }

        @Override public void draw(android.graphics.Canvas cv) {
            cv.drawPath(path, fill);
            if (shineA > 0) cv.drawPath(path, shine);
            if (rimW > 0) cv.drawPath(path, rim);
        }

        @Override public void getOutline(Outline o) { o.setRoundRect(getBounds(), cr); }
        @Override public void setAlpha(int a) { fill.setAlpha(a); rim.setAlpha(a); shine.setAlpha(a); invalidateSelf(); }
        @Override public void setColorFilter(android.graphics.ColorFilter f) { fill.setColorFilter(f); }
        @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
    }

    /** A glass panel in the given fill (pal.surface for cards, pal.surfaceAlt for brighter glass, pal.thick for pop-ups). */
    public static Drawable glass(Context c, int color, float radiusPx) {
        Palette p = palette(c);
        return new Glass(color, radiusPx, Math.max(1f, dp(c, 1)), p.stroke, alpha(p.stroke, Math.max(0x10, ((p.stroke >>> 24) / 4))), p.night ? 0x1C : 0x40);
    }

    /** A card: glass with soft corners. */
    public static Drawable layer(Context c, int color, float ignored) { return glass(c, color, dp(c, 26)); }

    /** Same, pressable. */
    public static Drawable layerPress(Context c, int color, float ignored) {
        return new RippleDrawable(ColorStateList.valueOf(palette(c).press), layer(c, color, 0), round(0xFFFFFFFF, dp(c, 26)));
    }

    /** The bright glass bubble that sits behind the current tab and slides with a spring. */
    public static Drawable tabBubble(Context c) {
        Palette p = palette(c);
        return new Glass(p.surfaceAlt, dp(c, 100), Math.max(1f, dp(c, 1)), p.night ? 0x99FFFFFF : 0xFFFFFFFF, p.night ? 0x22FFFFFF : 0x66FFFFFF, p.night ? 0x30 : 0x70);
    }

    /** Glass search field / control: a pill of brighter glass. */
    public static Drawable searchBox(Context c) { return control(c, 0, 0); }

    public static Drawable control(Context c, int ignoredColor, float ignored) {
        Palette p = palette(c);
        return glass(c, p.subtle, dp(c, 100));
    }

    // vivid icon colours for settings rows: green, blue, purple, orange, red
    private static final int[] TONES = {0xFF30D158, 0xFF0A84FF, 0xFFBF5AF2, 0xFFFF9F0A, 0xFFFF453A};

    /** A colour for an icon, picked from what the icon shows. */
    public static int tone(Context c, int res) {
        String n;
        try { n = c.getResources().getResourceEntryName(res); } catch (Exception e) { n = ""; }
        int f;
        if (n.matches(".*(block|close|delete|bug|danger|hide|fire|deny|ban|reset).*")) f = 4;
        else if (n.matches(".*(lock|key|privacy|eye|finger|palette|layers|wallpaper).*")) f = 2;
        else if (n.matches(".*(globe|wifi|dns|net|cloud|link|web|feed|search|shortcut).*")) f = 1;
        else if (n.matches(".*(batt|bolt|warn|bell|clock|history|time|motion|gesture|refresh|backup).*")) f = 3;
        else if (n.matches(".*(shield|check|scan|safe|home|apps|dock|widgets|folder|resize).*")) f = 0;
        else f = Math.abs(n.hashCode()) % 5;
        return TONES[f];
    }

    /** Rounded-square icon tile in its colour with a white symbol (settings rows). */
    public static android.widget.FrameLayout badge(Context c, int res, int sizeDp) {
        android.widget.FrameLayout f = new android.widget.FrameLayout(c);
        f.setBackground(round(tone(c, res), dp(c, sizeDp * 0.28f)));
        int s = Math.round(sizeDp * 0.56f);
        ImageView iv = new ImageView(c);
        iv.setImageDrawable(tinted(c, res, 0xFFFFFFFF));
        f.addView(iv, new android.widget.FrameLayout.LayoutParams(dp(c, s), dp(c, s), Gravity.CENTER));
        return f;
    }

    /** Switch colours: accent track with a white knob when on, a glass track when off. */
    public static void tintSwitch(Context c, android.widget.Switch s) {
        Palette p = palette(c);
        int[][] st = {{android.R.attr.state_checked}, {}};
        s.setThumbTintList(new ColorStateList(st, new int[]{0xFFFFFFFF, 0xFFFFFFFF}));
        s.setTrackTintList(new ColorStateList(st, new int[]{p.accent, p.night ? 0x40FFFFFF : 0x33000000}));
        s.setTrackTintMode(android.graphics.PorterDuff.Mode.SRC);
    }

    public static int alpha(int color, int a) { return (color & 0x00FFFFFF) | (a << 24); }

    public static GradientDrawable round(int color, float radiusPx) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(radiusPx);
        return g;
    }

    /** Pressable background with individual corner radii (top-left, top-right, bottom-right, bottom-left). */
    public static Drawable pressable(Context c, int color, float tl, float tr, float br, float bl) {
        float[] r = {tl, tl, tr, tr, br, br, bl, bl};
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(color);
        bg.setCornerRadii(r);
        GradientDrawable mask = new GradientDrawable();
        mask.setColor(0xFFFFFFFF);
        mask.setCornerRadii(r);
        return new RippleDrawable(ColorStateList.valueOf(0x22888888), bg, mask);
    }

    public static Drawable pressable(Context c, int color, float radiusPx) {
        return new RippleDrawable(ColorStateList.valueOf(0x33888888), round(color, radiusPx), round(0xFFFFFFFF, radiusPx));
    }

    public static TextView text(Context c, CharSequence s, float sp, int color) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        return t;
    }

    public static TextView button(Context c, String label, int bg, int fg) {
        TextView t = text(c, label, 15, fg);
        t.setGravity(Gravity.CENTER);
        t.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
        int p = dp(c, 12);
        t.setPadding(p + p / 2, p - 2, p + p / 2, p - 2);
        t.setBackground(pressable(c, bg, dp(c, 100)));
        t.setClickable(true);
        return t;
    }

    public static ImageView iconButton(Context c, int res, int tint, View.OnClickListener l) {
        ImageView iv = new ImageView(c);
        iv.setImageResource(res);
        iv.setImageTintList(ColorStateList.valueOf(tint));
        int p = dp(c, 9);
        iv.setPadding(p, p, p, p);
        iv.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33888888), null, null));
        iv.setOnClickListener(l);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        return iv;
    }

    public static Drawable tinted(Context c, int res, int color) {
        Drawable d = c.getDrawable(res).mutate();
        d.setTint(color);
        return d;
    }

    /** Text fields made with the launcher's context would inherit its dark theme (white text) even inside a
     *  light dialog. This gives them the palette's readable colours: near-black on light, white on dark. */
    public static EditText tintField(Context c, EditText e) {
        Palette p = palette(c);
        e.setTextColor(p.text);
        e.setHintTextColor(p.subtext);
        e.setBackgroundTintList(ColorStateList.valueOf(p.accent));
        e.setHighlightColor(alpha(p.accent, 0x55));
        return e;
    }

    public static void styleField(Context c, EditText e, Palette p) {
        e.setTextColor(p.text);
        e.setHintTextColor(p.subtext);
        e.setBackground(control(c, 0, 0));
        int h = dp(c, 16);
        e.setPadding(h, dp(c, 10), h, dp(c, 10));
        e.setSingleLine(true);
    }

    public static void roundCorners(View v, final float radius) {
        v.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), radius);
            }
        });
        v.setClipToOutline(true);
    }

    public static AlertDialog.Builder dialog(final Context c) {
        int theme = night(c) ? android.R.style.Theme_DeviceDefault_Dialog_Alert : android.R.style.Theme_DeviceDefault_Light_Dialog_Alert;
        return new AlertDialog.Builder(c, theme) {
            @Override public AlertDialog create() {
                final AlertDialog d = super.create();
                Window w = d.getWindow();
                if (w != null) {
                    Palette p = palette(c);
                    w.setBackgroundDrawable(new android.graphics.drawable.InsetDrawable(glass(c, p.thick, dp(c, 30)), dp(c, 22), 0, dp(c, 22), 0));
                    w.setLayout(android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
                    w.setDimAmount(0.35f);
                    if (android.os.Build.VERSION.SDK_INT >= 31) { // real frosted glass: blur what's behind the pop-up
                        w.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND);
                        w.getAttributes().setBlurBehindRadius(dp(c, 24));
                    }
                    w.setWindowAnimations(0);
                }
                d.setOnShowListener(new android.content.DialogInterface.OnShowListener() {
                    @Override public void onShow(android.content.DialogInterface di) { glassDialog(c, d); }
                });
                return d;
            }
        };
    }

    /** Glass dialog: springs in from slightly small, bold title, pill buttons side by side. */
    private static void glassDialog(Context c, AlertDialog d) {
        try {
            Palette p = palette(c);
            Window w = d.getWindow();
            if (w == null) return;
            w.setLayout(android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
            View content = w.getDecorView();
            content.setScaleX(0.86f); content.setScaleY(0.86f); content.setAlpha(0f);
            content.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(Anim.dur(c, 460)).setInterpolator(Anim.SPRING).start();
            int tid = c.getResources().getIdentifier("alertTitle", "id", "android");
            TextView title = tid != 0 ? (TextView) d.findViewById(tid) : null;
            if (title != null) {
                title.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.BOLD));
                title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19);
                title.setTextColor(p.text);
                title.setSingleLine(false);
            }
            TextView msg = (TextView) d.findViewById(android.R.id.message);
            if (msg != null) { msg.setTextColor(p.text); msg.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15); msg.setLineSpacing(0, 1.15f); }
            android.widget.ListView lv = d.getListView();
            if (lv != null) { lv.setDivider(null); lv.setSelector(round(p.press, dp(c, 16))); }
            android.widget.LinearLayout bar = new android.widget.LinearLayout(c);
            bar.setGravity(Gravity.CENTER_VERTICAL);
            bar.setPadding(dp(c, 18), dp(c, 6), dp(c, 18), dp(c, 18));
            View nativeBar = null;
            for (int which : new int[]{android.content.DialogInterface.BUTTON_NEGATIVE, android.content.DialogInterface.BUTTON_NEUTRAL, android.content.DialogInterface.BUTTON_POSITIVE}) {
                final android.widget.Button nb = d.getButton(which);
                if (nb == null) continue;
                if (nativeBar == null && nb.getParent() instanceof View) nativeBar = (View) nb.getParent();
                if (nb.getVisibility() != View.VISIBLE || android.text.TextUtils.isEmpty(nb.getText())) continue;
                TextView ours = pillButton(c, String.valueOf(nb.getText()), which == android.content.DialogInterface.BUTTON_POSITIVE);
                ours.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { nb.performClick(); } });
                android.widget.LinearLayout.LayoutParams blp = new android.widget.LinearLayout.LayoutParams(0, dp(c, 46), 1);
                blp.setMargins(bar.getChildCount() == 0 ? 0 : dp(c, 10), 0, 0, 0);
                bar.addView(ours, blp);
            }
            if (bar.getChildCount() > 0 && nativeBar != null) {
                View panel = (View) nativeBar.getParent();
                int pid = c.getResources().getIdentifier("parentPanel", "id", "android");
                android.view.ViewGroup parent = pid != 0 ? (android.view.ViewGroup) d.findViewById(pid) : null;
                if (parent != null) {
                    (panel != null && panel.getParent() == parent ? panel : nativeBar).setVisibility(View.GONE);
                    android.widget.LinearLayout.LayoutParams bl = new android.widget.LinearLayout.LayoutParams(-1, -2);
                    bl.topMargin = dp(c, 12);
                    parent.addView(bar, bl);
                }
            }
        } catch (Exception ignored) { }
    }

    /** Pill button: accent fill (primary) or light glass. */
    public static TextView pillButton(Context c, String label, boolean primary) {
        Palette p = palette(c);
        TextView b = text(c, label, 15, p.text);
        b.setGravity(Gravity.CENTER);
        b.setSingleLine(true);
        b.setEllipsize(android.text.TextUtils.TruncateAt.END);
        b.setPadding(dp(c, 10), 0, dp(c, 10), 0);
        b.setMinHeight(dp(c, 44));
        b.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
        Drawable g;
        if (primary) { g = round(p.accent, dp(c, 100)); b.setTextColor(p.onAccent); }
        else g = control(c, 0, 0);
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(p.press), g, round(0xFFFFFFFF, dp(c, 100))));
        b.setClickable(true);
        return b;
    }

    public static void toast(Context c, CharSequence s) {
        Toast.makeText(c.getApplicationContext(), s, Toast.LENGTH_SHORT).show();
    }

    /** Edge-to-edge, transparent system bars (home screen). */
    @SuppressWarnings("deprecation")
    /** Targeting Android 16+ turns Activity.onBackPressed() off (back goes to the system, which sent the launcher away and left its web tabs blank): route back to it again. */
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

    /** Solid system bars matching the palette (settings and library pages). */
    @SuppressWarnings("deprecation")
    public static void solidBars(Window w, Palette p) {
        w.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
        w.setStatusBarColor(p.bg);
        w.setNavigationBarColor(p.bg);
        int flags = 0;
        if (!p.night) flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        w.getDecorView().setSystemUiVisibility(flags);
    }
}
