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
        /** Groveguard (Windows 11) look: hairline outlines, subtle fills, press tint. */
        public int stroke, subtle, ctrlStroke, press;
        public boolean night, guard;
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
        if ("you".equals(m)) night = night(c);
        else if (Prefs.drawerOpacity(c) < 45 && !"white".equals(m)) night = true; // mostly see-through: the dimmed, blurred wallpaper decides
        else night = !isLight(bg);
        p = night == night(c) ? palette(c) : buildPalette(c, night);
        drawerPal = p;
        drawerBgCached = bg;
        return p;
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
        if (Prefs.dynamicColor(c)) {
            try {
                if (p.night) {
                    p.bg = c.getColor(android.R.color.system_accent2_900);
                    p.surface = c.getColor(android.R.color.system_accent2_800);
                    p.surfaceAlt = c.getColor(android.R.color.system_neutral2_700);
                    p.text = c.getColor(android.R.color.system_neutral1_50);
                    p.subtext = c.getColor(android.R.color.system_neutral2_200);
                } else {
                    p.bg = c.getColor(android.R.color.system_accent2_50);
                    p.surface = c.getColor(android.R.color.system_accent2_10);
                    p.surfaceAlt = c.getColor(android.R.color.system_accent2_100);
                    p.text = c.getColor(android.R.color.system_neutral1_900);
                    p.subtext = c.getColor(android.R.color.system_neutral2_700);
                }
            } catch (Exception ignored) { }
        }
        // Strong, readable text: near-black on light, white on dark.
        if (p.night) { p.text = 0xFFFFFFFF; p.subtext = 0xFFD2D6D3; }
        else { p.text = 0xFF0B0C0C; p.subtext = 0xFF3B403D; }
        p.accent = Prefs.accent(c);
        p.guard = Prefs.guardStyle(c);
        if (p.guard) { // Groveguard: Mica background, layered cards, Fluent greys, all tinted with the accent
            int a = p.accent;
            if (p.night) {
                p.bg = mix(0xFF1C1C1C, a, 0.10f); p.surface = mix(0xFF282828, a, 0.13f); p.surfaceAlt = mix(0xFF303030, a, 0.15f);
                p.text = 0xFFFFFFFF; p.subtext = 0xFFC5C5C5; p.divider = 0x14FFFFFF;
                p.stroke = alpha(mix(0xFFFFFFFF, a, 0.5f), 0x1A); p.subtle = alpha(mix(0xFFFFFFFF, a, 0.4f), 0x12); p.ctrlStroke = alpha(mix(0xFFFFFFFF, a, 0.5f), 0x20); p.press = 0x14FFFFFF;
                p.accent = mix(p.accent, 0xFFFFFFFF, 0.28f);
            } else {
                p.bg = mix(0xFFF1F1F1, a, 0.09f); p.surface = mix(0xFFFBFBFB, a, 0.06f); p.surfaceAlt = mix(0xFFFFFFFF, a, 0.04f);
                p.text = 0xFF1B1B1B; p.subtext = 0xFF5F5F5F; p.divider = 0x14000000;
                p.stroke = 0x14000000; p.subtle = 0xB3FFFFFF; p.ctrlStroke = 0x1F000000; p.press = 0x0F000000;
                p.accent = mix(p.accent, 0xFF000000, 0.18f);
            }
        } else {
            p.stroke = 0; p.subtle = p.surfaceAlt; p.ctrlStroke = 0; p.press = 0x22888888;
        }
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

    // ------------------------------------------------------------------ Groveguard (Windows 11 / Fluent) pieces

    public static boolean guard(Context c) { return palette(c).guard; }

    /** Corner radius: Fluent's (8dp cards, 4dp controls) in the Groveguard look, else the given Material one. */
    public static float radius(Context c, boolean control, float materialDp) {
        return dp(c, guard(c) ? (control ? 4 : 8) : materialDp);
    }

    /** A card: Groveguard = fill + 8dp corners + hairline border; Material You = the given rounding, no border. */
    public static GradientDrawable layer(Context c, int color, float materialDp) {
        Palette p = palette(c);
        GradientDrawable g = round(color, radius(c, false, materialDp));
        if (p.guard) g.setStroke(Math.max(1, dp(c, 1) / 2), p.stroke);
        return g;
    }

    /** Same, pressable. */
    public static Drawable layerPress(Context c, int color, float materialDp) {
        Palette p = palette(c);
        float r = radius(c, false, materialDp);
        return new RippleDrawable(ColorStateList.valueOf(p.guard ? p.press : 0x33888888), layer(c, color, materialDp), round(0xFFFFFFFF, r));
    }

    /** Groveguard's selector-bar mark: a short accent line under the current tab (it stretches as it moves). */
    public static Drawable underline(Context c, final int color) {
        final int h = dp(c, 3), min = dp(c, 16), bottom = dp(c, 3);
        return new Drawable() {
            final android.graphics.Paint pt = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
            final android.graphics.RectF r = new android.graphics.RectF();
            @Override public void draw(android.graphics.Canvas cv) {
                android.graphics.Rect b = getBounds();
                float w = Math.max(min, b.width() * 0.24f), cx = b.exactCenterX();
                r.set(cx - w / 2, b.bottom - bottom - h, cx + w / 2, b.bottom - bottom);
                pt.setColor(color);
                cv.drawRoundRect(r, h / 2f, h / 2f, pt);
            }
            @Override public void setAlpha(int a) { pt.setAlpha(a); }
            @Override public void setColorFilter(android.graphics.ColorFilter f) { pt.setColorFilter(f); }
            @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
        };
    }

    /** Fluent search box: the control look with the accent line along its bottom edge. */
    public static Drawable searchBox(Context c) {
        Palette p = palette(c);
        android.graphics.drawable.LayerDrawable l = new android.graphics.drawable.LayerDrawable(new Drawable[]{control(c, 0, 4), round(p.accent, dp(c, 1))});
        l.setLayerGravity(1, Gravity.BOTTOM);
        l.setLayerHeight(1, dp(c, 2));
        l.setLayerInset(1, dp(c, 2), 0, dp(c, 2), 0);
        return l;
    }

    /** Fluent text box / control: subtle fill, 4dp corners, hairline; Material: soft rounded fill. */
    public static GradientDrawable control(Context c, int materialColor, float materialDp) {
        Palette p = palette(c);
        if (!p.guard) return round(materialColor, dp(c, materialDp));
        GradientDrawable g = round(p.subtle, dp(c, 4));
        g.setStroke(Math.max(1, dp(c, 1) / 2), p.ctrlStroke);
        return g;
    }

    // colour families for icon tiles (as Groveguard): {light fg, light bg, dark fg, dark bg}
    private static final int[][] TONES = {
            {0xFF0F7B3F, 0xFFD7EFE1, 0xFF5BD38F, 0xFF1F3D2B}, {0xFF0063B1, 0xFFDBEAF7, 0xFF6CB8FF, 0xFF14304A},
            {0xFF6B4BB8, 0xFFE8E1F7, 0xFFB9A0FF, 0xFF2F2648}, {0xFFB85C00, 0xFFFDEBD6, 0xFFFFB35C, 0xFF3E2B14},
            {0xFFC42B1C, 0xFFFBE0DD, 0xFFFF8A7A, 0xFF43201C}};

    /** {fg, bg} for an icon, picked from what the icon shows (as Groveguard does). */
    public static int[] tone(Context c, int res) {
        String n;
        try { n = c.getResources().getResourceEntryName(res); } catch (Exception e) { n = ""; }
        int f;
        if (n.matches(".*(block|close|delete|bug|danger|hide|fire|deny|ban|reset).*")) f = 4;
        else if (n.matches(".*(lock|key|privacy|eye|finger|palette|layers|wallpaper).*")) f = 2;
        else if (n.matches(".*(globe|wifi|dns|net|cloud|link|web|feed|search|shortcut).*")) f = 1;
        else if (n.matches(".*(batt|bolt|warn|bell|clock|history|time|motion|gesture|refresh|backup).*")) f = 3;
        else if (n.matches(".*(shield|check|scan|safe|home|apps|dock|widgets|folder|resize).*")) f = 0;
        else f = Math.abs(n.hashCode()) % 5;
        int[] t = TONES[f];
        return palette(c).night ? new int[]{t[2], t[3]} : new int[]{t[0], t[1]};
    }

    /** Rounded icon tile in its meaning colour (Groveguard's settings icons). */
    public static android.widget.FrameLayout badge(Context c, int res, int sizeDp) {
        int[] t = tone(c, res);
        boolean night = palette(c).night;
        android.widget.FrameLayout f = new android.widget.FrameLayout(c);
        f.setBackground(round(t[1], dp(c, sizeDp >= 40 ? 8 : 6)));
        int s = Math.round(sizeDp * 0.5f);
        ImageView iv = new ImageView(c);
        iv.setImageDrawable(tinted(c, res, night ? mix(t[0], 0xFFFFFFFF, 0.3f) : t[0]));
        f.addView(iv, new android.widget.FrameLayout.LayoutParams(dp(c, s), dp(c, s), Gravity.CENTER));
        return f;
    }

    /** Fluent toggle colours: accent track with a contrasting knob when on, grey when off. */
    public static void tintSwitch(Context c, android.widget.Switch s) {
        Palette p = palette(c);
        if (!p.guard) return;
        int[][] st = {{android.R.attr.state_checked}, {}};
        s.setThumbTintList(new ColorStateList(st, new int[]{isLight(p.accent) ? 0xFF000000 : 0xFFFFFFFF, p.night ? 0xFFCFCFCF : 0xFF5F5F5F}));
        s.setTrackTintList(new ColorStateList(st, new int[]{p.accent, p.night ? 0xFF3A3A3A : 0xFFE0E0E0}));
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
        t.setBackground(pressable(c, bg, dp(c, 22)));
        if (guard(c)) t.setBackground(new RippleDrawable(ColorStateList.valueOf(palette(c).press), round(bg, dp(c, 4)), round(0xFFFFFFFF, dp(c, 4))));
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
        e.setBackground(control(c, p.surfaceAlt, 24));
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
        if (!guard(c)) return new AlertDialog.Builder(c, theme);
        return new AlertDialog.Builder(c, theme) {
            @Override public AlertDialog create() {
                final AlertDialog d = super.create();
                Window w = d.getWindow();
                if (w != null) {
                    w.setBackgroundDrawable(new android.graphics.drawable.InsetDrawable(layer(c, palette(c).surface, 8), dp(c, 20), 0, dp(c, 20), 0));
                    w.setLayout(android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
                    w.setDimAmount(0.55f);
                }
                d.setOnShowListener(new android.content.DialogInterface.OnShowListener() {
                    @Override public void onShow(android.content.DialogInterface di) { fluent(c, d); }
                });
                return d;
            }
        };
    }

    /** Groveguard's dialog: semibold title, scale-in, and Fluent buttons side by side on a darker footer. */
    private static void fluent(Context c, AlertDialog d) {
        try {
            Palette p = palette(c);
            Window w = d.getWindow();
            if (w == null) return;
            w.setLayout(android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
            View content = w.getDecorView();
            content.setScaleX(1.05f); content.setScaleY(1.05f); content.setAlpha(0f);
            content.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(250)
                    .setInterpolator(new android.view.animation.PathInterpolator(0f, 0f, 0f, 1f)).start();
            int tid = c.getResources().getIdentifier("alertTitle", "id", "android");
            TextView title = tid != 0 ? (TextView) d.findViewById(tid) : null;
            if (title != null) {
                title.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
                title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
                title.setTextColor(p.text);
                title.setSingleLine(false);
            }
            TextView msg = (TextView) d.findViewById(android.R.id.message);
            if (msg != null) { msg.setTextColor(p.text); msg.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14); msg.setLineSpacing(0, 1.15f); }
            android.widget.ListView lv = d.getListView();
            if (lv != null) { lv.setDivider(null); lv.setSelector(round(p.press, dp(c, 4))); }
            android.widget.LinearLayout bar = new android.widget.LinearLayout(c);
            bar.setGravity(Gravity.CENTER_VERTICAL);
            bar.setPadding(dp(c, 20), dp(c, 20), dp(c, 20), dp(c, 20));
            GradientDrawable foot = new GradientDrawable();
            foot.setColor(p.bg);
            float r = dp(c, 8);
            foot.setCornerRadii(new float[]{0, 0, 0, 0, r, r, r, r});
            bar.setBackground(foot);
            View nativeBar = null;
            for (int which : new int[]{android.content.DialogInterface.BUTTON_POSITIVE, android.content.DialogInterface.BUTTON_NEUTRAL, android.content.DialogInterface.BUTTON_NEGATIVE}) {
                final android.widget.Button nb = d.getButton(which);
                if (nb == null) continue;
                if (nativeBar == null && nb.getParent() instanceof View) nativeBar = (View) nb.getParent();
                if (nb.getVisibility() != View.VISIBLE || android.text.TextUtils.isEmpty(nb.getText())) continue;
                TextView ours = fluentButton(c, String.valueOf(nb.getText()), which == android.content.DialogInterface.BUTTON_POSITIVE);
                ours.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { nb.performClick(); } });
                android.widget.LinearLayout.LayoutParams blp = new android.widget.LinearLayout.LayoutParams(0, dp(c, 40), 1);
                blp.setMargins(bar.getChildCount() == 0 ? 0 : dp(c, 8), 0, 0, 0);
                bar.addView(ours, blp);
            }
            if (bar.getChildCount() > 0 && nativeBar != null) {
                View panel = (View) nativeBar.getParent();
                int pid = c.getResources().getIdentifier("parentPanel", "id", "android");
                android.view.ViewGroup parent = pid != 0 ? (android.view.ViewGroup) d.findViewById(pid) : null;
                if (parent != null) {
                    (panel != null && panel.getParent() == parent ? panel : nativeBar).setVisibility(View.GONE);
                    android.widget.LinearLayout.LayoutParams bl = new android.widget.LinearLayout.LayoutParams(-1, -2);
                    bl.topMargin = dp(c, 16);
                    parent.addView(bar, bl);
                }
            }
        } catch (Exception ignored) { }
    }

    /** Fluent button: accent fill (primary) or a subtle outlined fill, 4dp corners. */
    public static TextView fluentButton(Context c, String label, boolean primary) {
        Palette p = palette(c);
        TextView b = text(c, label, 14, p.text);
        b.setGravity(Gravity.CENTER);
        b.setSingleLine(true);
        b.setEllipsize(android.text.TextUtils.TruncateAt.END);
        b.setPadding(dp(c, 8), 0, dp(c, 8), 0);
        b.setMinHeight(dp(c, 40));
        GradientDrawable g = round(0, dp(c, 4));
        if (primary) { g.setColor(p.accent); b.setTextColor(isLight(p.accent) ? 0xFF000000 : 0xFFFFFFFF);
            b.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)); }
        else { g.setColor(p.subtle); g.setStroke(Math.max(1, dp(c, 1) / 2), p.ctrlStroke); }
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(p.press), g, round(0xFFFFFFFF, dp(c, 4))));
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
