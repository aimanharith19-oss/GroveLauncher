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
        int bg, surface, surfaceAlt, text, subtext, divider, accent, onAccent;
        /** Material You extras: press tint, pop-up surface, and the tonal accent container (selected tabs, chips). */
        int press, thick, accentBox, onAccentBox;
        boolean night;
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
        if (Looks.paints(c)) return palette(c).bg;
        String m = drawerBgMode(c);
        if ("dark".equals(m)) return 0xFF0B0B0C;
        if ("white".equals(m)) return 0xFFFFFFFF;
        if ("color".equals(m)) return 0xFF000000 | Prefs.feedColor(c);
        return palette(c).bg;
    }

    /** Text and card colours for the drawer, readable on its background (a dark drawer gets light text even in light mode). */
    public static Palette drawerPalette(Context c) {
        int bg = drawerBg(c);
        if (Looks.paints(c)) return palette(c);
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
        if (Looks.paints(c)) return palette(c);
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
        square = Looks.magazine(c); // the magazine look draws every card and button with square corners
        if (Looks.paints(c)) return lookPalette(Looks.current(c)); // a look sets every colour, light or dark
        Palette p = new Palette();
        final boolean night = forceNight;
        // Material You (Material 3 Expressive): tonal surfaces and accents from the wallpaper's palette
        p.night = night;
        int n1_0 = sys(c, android.R.color.system_neutral1_900, 0xFF1B1B1F), n1_50 = sys(c, android.R.color.system_neutral1_50, 0xFFF3F0F4);
        int n1_10 = sys(c, android.R.color.system_neutral1_10, 0xFFFBF8FD);
        int n2_800 = sys(c, android.R.color.system_neutral2_800, 0xFF303034);
        int n2_50 = sys(c, android.R.color.system_neutral2_50, 0xFFF1EFF4), n2_100 = sys(c, android.R.color.system_neutral2_100, 0xFFE3E1EC);
        int n2_200 = sys(c, android.R.color.system_neutral2_200, 0xFFC7C5D0), n2_600 = sys(c, android.R.color.system_neutral2_600, 0xFF5D5E67);
        int a1_200 = sys(c, android.R.color.system_accent1_200, 0xFFB4C5FF), a1_600 = sys(c, android.R.color.system_accent1_600, 0xFF3F5AA9);
        int a2_700 = sys(c, android.R.color.system_accent2_700, 0xFF404659), a2_100 = sys(c, android.R.color.system_accent2_100, 0xFFDCE1F9);
        int a2_900 = sys(c, android.R.color.system_accent2_900, 0xFF151B2C);
        if (night) {
            p.bg = n1_0; p.surface = mix(n1_0, n2_800, 0.55f); p.surfaceAlt = n2_800; p.thick = mix(n1_0, n2_800, 0.75f);
            p.text = n1_50; p.subtext = n2_200; p.divider = 0x1FFFFFFF;
            p.press = 0x1FFFFFFF;
            p.accent = a1_200; p.accentBox = a2_700; p.onAccentBox = a2_100;
        } else {
            p.bg = n1_10; p.surface = n2_50; p.surfaceAlt = n2_100; p.thick = n2_50;
            p.text = n1_0; p.subtext = n2_600; p.divider = 0x1F000000;
            p.press = 0x14000000;
            p.accent = a1_600; p.accentBox = a2_100; p.onAccentBox = a2_900;
        }
        if (Prefs.sp(c).getBoolean("accent_fixed", false)) { // your own accent instead of the wallpaper's
            int ac = Prefs.accent(c);
            p.accent = night ? mix(ac, 0xFFFFFFFF, 0.25f) : ac;
            p.accentBox = night ? mix(n1_0, ac, 0.35f) : mix(0xFFFFFFFF, ac, 0.22f);
            p.onAccentBox = night ? mix(0xFFFFFFFF, ac, 0.15f) : mix(0xFF000000, ac, 0.35f);
        }
        p.onAccent = isLight(p.accent) ? 0xFF101010 : 0xFFFFFFFF;
        return p;
    }

    /** The launcher's colours from a look: its page colour, card colour, text and accents (the same in light and dark mode). */
    static Palette lookPalette(Looks.Look l) {
        Palette p = new Palette();
        int bg = 0xFF000000 | l.bg, ink = 0xFF000000 | l.ink;
        p.night = !isLight(bg);
        p.bg = bg;
        int card = 0xFF000000 | l.card;
        if (Math.abs(lum(card) - lum(bg)) < 0.03f) card = mix(bg, ink, 0.08f);
        p.surface = card;
        p.surfaceAlt = mix(bg, ink, 0.14f);
        p.thick = mix(bg, ink, 0.1f);
        p.text = ink;
        p.subtext = 0xFF000000 | l.sub;
        p.divider = (ink & 0x00FFFFFF) | 0x1F000000;
        p.press = (ink & 0x00FFFFFF) | 0x1F000000;
        int ac = 0xFF000000 | l.accent;
        if (Math.abs(lum(ac) - lum(bg)) < 0.2f) ac = Math.abs(lum(0xFF000000 | l.accent2) - lum(bg)) >= 0.2f ? 0xFF000000 | l.accent2 : ink;
        p.accent = ac;
        p.accentBox = mix(bg, ac, 0.25f);
        p.onAccentBox = ink;
        p.onAccent = isLight(ac) ? 0xFF101010 : 0xFFFFFFFF;
        return p;
    }

    /** Relative brightness 0..1 (simple sRGB weights). */
    static float lum(int c) { return (0.2126f * ((c >> 16) & 255) + 0.7152f * ((c >> 8) & 255) + 0.0722f * (c & 255)) / 255f; }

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
    public static synchronized boolean wallpaperIsLight(Context c) {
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
        } catch (Throwable ignored) { CrashLog.quiet(ignored); }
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

    // ------------------------------------------------------------------ Material 3 Expressive surfaces

    private static int sys(Context c, int res, int fallback) {
        try { return c.getColor(res); } catch (Throwable t) { return fallback; }
    }

    /** Corner radius: cards are large and rounded (28dp), controls (buttons, tabs, search) are full pills. */
    public static float radius(Context c, boolean control, float ignored) { return dp(c, control ? 100 : 28); }

    /** A solid tonal surface with rounded corners (M3: no outlines, no shadows needed). */
    public static final class Surface extends GradientDrawable {
        public Surface(int color, float radiusPx) { setColor(color); setCornerRadius(square ? 0 : radiusPx); }
    }

    public static Drawable surface(Context c, int color, float radiusPx) { return new Surface(color, radiusPx); }

    /** A card: surface container, 28dp corners. */
    public static Drawable layer(Context c, int color, float ignored) { return surface(c, color, dp(c, 28)); }

    /** Same, pressable. */
    public static Drawable layerPress(Context c, int color, float ignored) {
        return new RippleDrawable(ColorStateList.valueOf(palette(c).press), layer(c, color, 0), round(0xFFFFFFFF, dp(c, 28)));
    }

    /** The selected tab: a tonal accent pill that springs (and stretches) between tabs. */
    public static Drawable tabBubble(Context c) { return round(palette(c).accent, dp(c, 100)); }

    /** Search field / control: a full pill in the high surface container. */
    public static Drawable searchBox(Context c) { return control(c, 0, 0); }

    public static Drawable control(Context c, int ignoredColor, float ignored) { return surface(c, palette(c).surfaceAlt, dp(c, 100)); }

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
        else f = Math.floorMod(n.hashCode(), 5); // (abs() of MIN_VALUE stays negative)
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

    /** Switch colours (M3): accent track when on, surface track with an outline-coloured knob when off. */
    public static void tintSwitch(Context c, android.widget.Switch s) {
        Palette p = palette(c);
        int[][] st = {{android.R.attr.state_checked}, {}};
        s.setThumbTintList(new ColorStateList(st, new int[]{p.night ? p.onAccentBox : 0xFFFFFFFF, p.subtext}));
        s.setTrackTintList(new ColorStateList(st, new int[]{p.accent, p.surfaceAlt}));
        s.setTrackTintMode(android.graphics.PorterDuff.Mode.SRC);
    }

    public static int alpha(int color, int a) { return (color & 0x00FFFFFF) | (a << 24); }

    /** Square corners everywhere (the magazine look); set when the palette is built. */
    static volatile boolean square;

    public static GradientDrawable round(int color, float radiusPx) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(square ? 0 : radiusPx);
        return g;
    }

    /** Pressable background with individual corner radii (top-left, top-right, bottom-right, bottom-left). */
    public static Drawable pressable(Context c, int color, float tl, float tr, float br, float bl) {
        float[] r = square ? new float[8] : new float[]{tl, tl, tr, tr, br, br, bl, bl};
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
        android.graphics.Typeface f = Looks.bodyFont(c);
        if (f != null) t.setTypeface(f);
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
        // only tint the old underline: a pill background must keep its own colour (tinting it made search boxes a dark accent blob)
        e.setBackgroundTintList(e.getBackground() instanceof GradientDrawable || e.getBackground() == null ? null : ColorStateList.valueOf(p.accent));
        e.setHighlightColor(alpha(p.accent, 0x55));
        return e;
    }

    public static void styleField(Context c, EditText e, Palette p) {
        e.setTextColor(p.text);
        e.setHintTextColor(p.subtext);
        e.setBackgroundTintList(null);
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
                    w.setBackgroundDrawable(new android.graphics.drawable.InsetDrawable(surface(c, p.thick, dp(c, 28)), dp(c, 22), 0, dp(c, 22), 0));
                    w.setLayout(android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
                    w.setDimAmount(0.4f);
                    w.setWindowAnimations(0);
                }
                d.setOnShowListener(new android.content.DialogInterface.OnShowListener() {
                    @Override public void onShow(android.content.DialogInterface di) { m3Dialog(c, d); }
                });
                return d;
            }
        };
    }

    /** Material 3 Expressive dialog: springs in, large title, pill buttons side by side. */
    private static void m3Dialog(Context c, AlertDialog d) {
        try {
            Palette p = palette(c);
            Window w = d.getWindow();
            if (w == null) return;
            w.setLayout(android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
            View content = w.getDecorView();
            content.setScaleX(0.8f); content.setScaleY(0.8f); content.setAlpha(0f);
            content.animate().scaleX(1f).scaleY(1f).setDuration(Anim.dur(c, 500)).setInterpolator(Anim.SPRING).start();
            content.animate().alpha(1f).setDuration(Anim.dur(c, 160)).start();
            int tid = c.getResources().getIdentifier("alertTitle", "id", "android");
            View titleRaw = tid != 0 ? d.findViewById(tid) : null;
            TextView title = titleRaw instanceof TextView ? (TextView) titleRaw : null;
            if (title != null) {
                title.setTypeface(android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.NORMAL));
                title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 24);
                title.setTextColor(p.text);
                title.setSingleLine(false);
            }
            View msgRaw = d.findViewById(android.R.id.message);
            TextView msg = msgRaw instanceof TextView ? (TextView) msgRaw : null;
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
                Object panelRaw = nativeBar.getParent();
                View panel = panelRaw instanceof View ? (View) panelRaw : null; // (checked, not assumed)
                int pid = c.getResources().getIdentifier("parentPanel", "id", "android");
                View parentRaw = pid != 0 ? d.findViewById(pid) : null;
                android.view.ViewGroup parent = parentRaw instanceof android.view.ViewGroup ? (android.view.ViewGroup) parentRaw : null;
                if (parent != null) {
                    (panel != null && panel.getParent() == parent ? panel : nativeBar).setVisibility(View.GONE);
                    android.widget.LinearLayout.LayoutParams bl = new android.widget.LinearLayout.LayoutParams(-1, -2);
                    bl.topMargin = dp(c, 12);
                    parent.addView(bar, bl);
                }
            }
        } catch (RuntimeException ignored) { CrashLog.quiet(ignored); }
    }

    /** Pill button: filled accent (primary) or tonal (secondary). */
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
        else { g = round(p.accentBox, dp(c, 100)); b.setTextColor(p.onAccentBox); }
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
