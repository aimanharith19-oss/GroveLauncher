/*
 * Copyright 2026 The Canopy Launcher authors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package org.canopy.launcher;

import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ApplicationInfo;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.provider.CalendarContract;
import android.text.TextUtils;
import android.text.format.DateFormat;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextClock;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * The home screen drawn in one of Canopy's looks (Settings › Looks), instead of the classic pages of icons and
 * widgets. Your icons and widgets stay saved: switching back to Classic brings them back exactly as they were.
 * Apps shown: your dock and main home page first, then your most used ones.
 */
final class StyleHome extends FrameLayout {
    static String key(Context c) { return Looks.current(c).key; }
    static boolean active(Context c) { return Looks.themed(c); }
    static int background(String k) { Looks.Look l = Looks.get(k); return "glass".equals(l.layout) || "cover".equals(l.layout) ? 0 : l.bg; } // glass: the wallpaper
    /** Does the look have a light background (dark status bar icons)? null = follow the wallpaper. */
    static Boolean light(String k) { int b = background(k); return b == 0 ? null : Ui.isLight(b); }

    private final LauncherActivity l;
    private final String key;
    private final Looks.Look L;
    private final Typeface fd, fb;
    private final float k, density;
    private final int w;

    /** preview: drawn in the Looks gallery (nothing is tappable). */
    StyleHome(Context c, LauncherActivity launcher, String key, int widthPx) {
        super(c);
        l = launcher;
        this.key = key;
        L = Looks.get(key);
        fd = L.displayFace();
        fb = L.bodyFace();
        density = c.getResources().getDisplayMetrics().density;
        w = widthPx > 0 ? widthPx : c.getResources().getDisplayMetrics().widthPixels;
        k = (w / density) / 390f; // the looks were drawn on a 390 dp wide phone
        setClipChildren(false);
        build();
    }

    // ------------------------------------------------------------------ sizes, text, data

    private int px(float v) { return Math.round(v * k * density); }

    private TextView t(String s, float sp, int color, Typeface tf) {
        TextView v = new TextView(getContext());
        v.setText(s);
        v.setTextSize(sp * k);
        v.setTextColor(color);
        if (tf != null) v.setTypeface(tf); else if (fb != null) v.setTypeface(fb);
        v.setIncludeFontPadding(false);
        return v;
    }

    private int sw(int i) { return L.sw[i % L.sw.length]; }
    private static int on(int c) { return Looks.on(c); }
    private static int alpha(int c, int a) { return (c & 0x00FFFFFF) | (a << 24); }
    private static int mix(int a, int b, float t) {
        int ar = (a >> 16) & 255, ag = (a >> 8) & 255, ab = a & 255, br = (b >> 16) & 255, bg = (b >> 8) & 255, bb = b & 255;
        return 0xFF000000 | (Math.round(ar + (br - ar) * t) << 16) | (Math.round(ag + (bg - ag) * t) << 8) | Math.round(ab + (bb - ab) * t);
    }
    /** the look's display font, else the given one */
    private Typeface d(Typeface fallback) { return fd != null ? fd : fallback; }

    private TextClock clock(String pattern24, float sp, int color, Typeface tf) {
        TextClock c = new TextClock(getContext());
        boolean h24 = DateFormat.is24HourFormat(getContext());
        String p = h24 ? pattern24 : pattern24.replace("HH", "h");
        c.setFormat12Hour(p);
        c.setFormat24Hour(p);
        c.setTextSize(sp * k);
        c.setTextColor(color);
        if (tf != null) c.setTypeface(tf); else if (fb != null) c.setTypeface(fb);
        c.setIncludeFontPadding(false);
        return c;
    }

    private static Typeface tf(String family, int style) { return Typeface.create(family, style); }

    private LinearLayout col() { LinearLayout v = new LinearLayout(getContext()); v.setOrientation(LinearLayout.VERTICAL); return v; }
    private LinearLayout row() { LinearLayout v = new LinearLayout(getContext()); v.setOrientation(LinearLayout.HORIZONTAL); v.setGravity(Gravity.CENTER_VERTICAL); return v; }

    private GradientDrawable box(int color, float radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(px(radius));
        return g;
    }

    private GradientDrawable stroke(int fill, int line, float width, float radius) {
        GradientDrawable g = box(fill, radius);
        g.setStroke(px(width), line);
        return g;
    }

    private LinearLayout.LayoutParams lp(int w, int h) { return new LinearLayout.LayoutParams(w, h); }
    private LinearLayout.LayoutParams lpw(float weight) { return new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, weight); }
    private LinearLayout.LayoutParams lpm(int w, int h, float top) { LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h); p.topMargin = px(top); return p; }
    private FrameLayout.LayoutParams at(int w, int h, float left, float top) {
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(w, h);
        p.leftMargin = px(left);
        p.topMargin = px(top);
        return p;
    }

    /** The apps a look shows: dock, then main home page, then most used. */
    private List<AppInfo> apps(int n) {
        List<AppInfo> out = new ArrayList<>();
        AppRepository repo = AppRepository.get(getContext());
        HomeStore store = HomeStore.get(getContext());
        int main = Prefs.sp(getContext()).getInt("main_page", 0);
        List<HomeItem> items = new ArrayList<>(store.items());
        Collections.sort(items, ORDER);
        for (int pass = 0; pass < 2 && out.size() < n; pass++) for (HomeItem it : items) {
            if (out.size() >= n) break;
            if (it.type != HomeItem.APP || it.component == null) continue;
            boolean want = pass == 0 ? it.container == HomeItem.DOCK : it.container == HomeItem.DESKTOP && it.page == main;
            if (!want) continue;
            AppInfo a = repo.find(it.component, it.serial);
            if (a != null && !out.contains(a)) out.add(a);
        }
        if (out.size() < n) {
            List<AppInfo> all = new ArrayList<>(repo.all());
            final AppRepository r = repo;
            Collections.sort(all, byUsage(r));
            for (AppInfo a : all) { if (out.size() >= n) break; if (!out.contains(a) && !hidden().contains(a.key)) out.add(a); }
        }
        return out;
    }

    private java.util.Set<String> hiddenSet;
    private java.util.Set<String> hidden() { if (hiddenSet == null) hiddenSet = Prefs.hidden(getContext()); return hiddenSet; }

    private static final Comparator<HomeItem> ORDER = new Comparator<HomeItem>() {
        @Override public int compare(HomeItem a, HomeItem b) { return a.y != b.y ? Integer.compare(a.y, b.y) : Integer.compare(a.x, b.x); }
    };

    private static Drawable copy(Drawable d) {
        if (d == null) return null;
        Drawable.ConstantState cs = d.getConstantState();
        return cs != null ? cs.newDrawable().mutate() : d;
    }

    /** One-colour icon: the app's monochrome layer, else its foreground, tinted. */
    private static Drawable mono(AppInfo a, int color) {
        Drawable d = copy(a.icon);
        if (d instanceof AdaptiveIconDrawable) {
            AdaptiveIconDrawable ad = (AdaptiveIconDrawable) d;
            Drawable m = android.os.Build.VERSION.SDK_INT >= 33 ? ad.getMonochrome() : null;
            Drawable f = m != null ? m : ad.getForeground();
            if (f != null) d = new android.graphics.drawable.InsetDrawable(copy(f), -0.18f);
        }
        if (d != null) d.setTint(color);
        return d;
    }

    /** An app: its real icon (or a one-colour one) on an optional shape, tappable. */
    private View icon(final AppInfo a, float sizeDp, float iconFrac, Drawable bg, boolean monochrome, int tint) {
        FrameLayout f = new FrameLayout(getContext());
        if (bg != null) f.setBackground(bg);
        ImageView iv = new ImageView(getContext());
        iv.setImageDrawable(monochrome ? mono(a, tint) : copy(a.icon));
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        int s = px(sizeDp * iconFrac);
        f.addView(iv, new FrameLayout.LayoutParams(s, s, Gravity.CENTER));
        tap(f, a);
        f.setContentDescription(a.label);
        return f;
    }

    private void tap(View v, final AppInfo a) {
        if (l == null) return;
        v.setOnClickListener(new OnClickListener() { @Override public void onClick(View x) { l.launchApp(a, x); } });
    }

    private void action(View v, final String what) {
        if (l == null) return;
        v.setOnClickListener(new OnClickListener() { @Override public void onClick(View x) { l.runAction(what); } });
    }

    private int battery() {
        Intent b = getContext().registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (b == null) return -1;
        int lvl = b.getIntExtra("level", -1), sc = b.getIntExtra("scale", 100);
        return lvl < 0 ? -1 : lvl * 100 / Math.max(1, sc);
    }

    /** Next calendar event today or tomorrow ("Meeting · 09:00"), or null. */
    private String nextEvent() {
        if (getContext().checkSelfPermission(android.Manifest.permission.READ_CALENDAR) != android.content.pm.PackageManager.PERMISSION_GRANTED) return null;
        long now = System.currentTimeMillis();
        android.net.Uri.Builder b = CalendarContract.Instances.CONTENT_URI.buildUpon();
        android.content.ContentUris.appendId(b, now);
        android.content.ContentUris.appendId(b, now + 36L * 3600_000);
        try (Cursor c = getContext().getContentResolver().query(b.build(), new String[]{CalendarContract.Instances.TITLE, CalendarContract.Instances.BEGIN},
                CalendarContract.Instances.END + " > ?", new String[]{String.valueOf(now)}, CalendarContract.Instances.BEGIN + " ASC")) {
            if (c != null && c.moveToFirst()) {
                String when = DateFormat.getTimeFormat(getContext()).format(new java.util.Date(c.getLong(1)));
                return c.getString(0) + " · " + when;
            }
        } catch (RuntimeException e) { CrashLog.quiet(e); }
        return null;
    }

    private String[] song() {
        MediaController mc = MusicHistory.current();
        MediaMetadata md = MusicHistory.metaOf(mc);
        if (md == null || MusicHistory.title(md) == null) return new String[0]; // nothing playing
        String a = MusicHistory.artist(md);
        return new String[]{MusicHistory.title(md), a == null ? "" : a, MusicHistory.isPlaying(mc) ? "1" : "0"};
    }

    private String greeting() {
        int h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        String name = Prefs.sp(getContext()).getString("user_name", "");
        String g = h < 12 ? "Good morning" : h < 18 ? "Good afternoon" : "Good evening";
        return TextUtils.isEmpty(name) ? g : g + ", " + name;
    }

    private String day() { return new java.text.SimpleDateFormat("EEE d MMM", Locale.getDefault()).format(new java.util.Date()); }

    private View searchBar(int bg, int fg, String text, float radius) {
        TextView s = t(text, 15, fg, null);
        s.setCompoundDrawablesRelativeWithIntrinsicBounds(Ui.tinted(getContext(), R.drawable.ic_search, fg), null, null, null);
        s.setCompoundDrawablePadding(px(12));
        s.setGravity(Gravity.CENTER_VERTICAL);
        s.setPadding(px(20), 0, px(20), 0);
        s.setBackground(box(bg, radius));
        if (l != null) s.setOnClickListener(new OnClickListener() { @Override public void onClick(View v) { l.openSearch(""); } });
        return s;
    }

    private View glyph(int res, int color, float size, Drawable bg, String act) {
        FrameLayout f = new FrameLayout(getContext());
        if (bg != null) f.setBackground(bg);
        ImageView iv = new ImageView(getContext());
        iv.setImageDrawable(Ui.tinted(getContext(), res, color));
        f.addView(iv, new FrameLayout.LayoutParams(px(size), px(size), Gravity.CENTER));
        if (act != null) action(f, act);
        return f;
    }

    /** Play / pause / next on the player that's playing now. */
    private View transport(int color) {
        LinearLayout r = row();
        final MediaController mc = MusicHistory.current();
        final boolean playing = mc != null && MusicHistory.isPlaying(mc);
        ImageView pp = new ImageView(getContext());
        pp.setImageDrawable(Ui.tinted(getContext(), playing ? R.drawable.ic_pause : R.drawable.ic_play, color));
        ImageView nx = new ImageView(getContext());
        nx.setImageDrawable(Ui.tinted(getContext(), R.drawable.ic_skip_next, color));
        if (mc != null && l != null) {
            pp.setOnClickListener(playPause(mc, playing));
            nx.setOnClickListener(next(mc));
        }
        r.addView(pp, lp(px(30), px(30)));
        LinearLayout.LayoutParams p = lp(px(30), px(30));
        p.leftMargin = px(16);
        r.addView(nx, p);
        return r;
    }

    // ------------------------------------------------------------------ the looks

    private void build() {
        removeAllViews();
        int bg = background(key);
        setBackgroundColor(bg == 0 ? Color.TRANSPARENT : bg);
        switch (L.layout) {
            case "bento": bento(); break;
            case "words": words(); break;
            case "orbit": orbit(); break;
            case "tiles": tiles(); break;
            case "timeline": timeline(); break;
            case "glass": glass(); break;
            case "cover": cover(); break;
            case "stack": stack(); break;
            case "terminal": terminal(); break;
            case "brutal": brutal(); break;
            case "paper": paper(); break;
            case "clay": clay(); break;
            case "pixel": pixel(); break;
            case "honeycomb": honeycomb(); break;
            case "contexts": contexts(); break;
            case "focus": focus(); break;
            case "thumb": thumb(); break;
            case "smartstack": smartstack(); break;
            case "rail": rail(); break;
            case "shapes": shapes(); break;
            case "neon": neon(); break;
            case "aio": aio(); break;
            case "dots": dots(); break;
            case "start": start(); break;
            case "widgets": widgets(); break;
            default: break;
        }
    }

    /** Re-read time-independent data (song, battery, events) — called when the home screen comes back. */
    void refresh() { build(); }

    // Every layout takes its colours from the look: L.bg (page), L.card (cards), L.ink (text), L.sub (quiet text),
    // L.accent / L.accent2 (highlights) and L.sw (a set of colours for tiles and shapes). on(x) = text that reads on x.

    private void bento() {
        LinearLayout c = col();
        c.setPadding(px(18), px(12), px(18), px(18));
        LinearLayout clk = col();
        clk.setBackground(box(L.ink, 28));
        clk.setPadding(px(22), px(20), px(22), px(20));
        clk.addView(clock("EEEE, d MMMM", 14, alpha(L.bg == 0 ? L.card : L.bg, 0xB3), null));
        clk.addView(clock("HH:mm", 76, L.bg == 0 ? on(L.ink) : L.bg, d(tf("sans-serif-black", Typeface.NORMAL))), lpm(-2, -2, 20));
        c.addView(clk, lp(-1, -2));
        LinearLayout two = row();
        two.setBaselineAligned(false);
        LinearLayout bat = col();
        bat.setBackground(box(L.accent2, 28));
        bat.setPadding(px(18), px(18), px(18), px(18));
        bat.addView(t(battery() + "%", 40, on(L.accent2), d(tf("sans-serif-black", Typeface.NORMAL))));
        String ev = nextEvent();
        TextView evv = t(ev != null ? ev : "Battery · no events soon", 13, on(L.accent2), null);
        evv.setMaxLines(2);
        bat.addView(evv, lpm(-1, -2, 8));
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(0, px(170), 1);
        bl.rightMargin = px(12);
        two.addView(bat, bl);
        LinearLayout mus = col();
        mus.setBackground(box(L.accent, 28));
        mus.setPadding(px(18), px(18), px(18), px(18));
        int mt = on(L.accent);
        mus.addView(t("NOW PLAYING", 12, mt, tf("sans-serif-medium", Typeface.NORMAL)));
        String[] s = song();
        mus.addView(new View(getContext()), new LinearLayout.LayoutParams(1, 0, 1));
        TextView st = t(s.length > 0 ? s[0] : "Nothing playing", 18, mt, d(tf("sans-serif", Typeface.BOLD)));
        st.setSingleLine(true);
        st.setEllipsize(TextUtils.TruncateAt.END);
        mus.addView(st);
        if (s.length > 0) { TextView ar = t(s[1], 13, mt, null); ar.setSingleLine(true); mus.addView(ar); mus.addView(transport(mt), lpm(-2, -2, 10)); }
        two.addView(mus, new LinearLayout.LayoutParams(0, px(170), 1));
        c.addView(two, lpm(-1, -2, 12));
        c.addView(grid(apps(8), 4, 64, 0.5f, L.card, 20, false, 0), lpm(-1, -2, 18));
        c.addView(new View(getContext()), new LinearLayout.LayoutParams(1, 0, 1));
        c.addView(searchBar(L.card, L.sub, "Search apps, web, contacts", 26), lp(-1, px(56)));
        addView(c, new FrameLayout.LayoutParams(-1, -1));
    }

    /** n icons in rows of `cols`, each on a rounded tile of `tile` colour. */
    private LinearLayout grid(List<AppInfo> as, int cols, float size, float frac, int tile, float radius, boolean monochrome, int tint) {
        LinearLayout g = col();
        LinearLayout r = null;
        for (int i = 0; i < as.size(); i++) {
            if (i % cols == 0) { r = row(); g.addView(r, lpm(-1, -2, i == 0 ? 0 : 14)); }
            FrameLayout cell = new FrameLayout(getContext());
            cell.addView(icon(as.get(i), size, frac, tile == 0 ? null : box(tile, radius), monochrome, tint), new FrameLayout.LayoutParams(px(size), px(size), Gravity.CENTER));
            r.addView(cell, lpw(1));
        }
        return g;
    }

    private void words() {
        LinearLayout c = col();
        c.setPadding(px(30), px(24), px(30), px(30));
        c.addView(t(day() + (battery() >= 0 ? " · " + battery() + "%" : ""), 15, L.sub, null));
        LinearLayout list = col();
        for (AppInfo a : apps(9)) {
            TextView v = t(a.label, 34, L.ink, d(tf("sans-serif-light", Typeface.NORMAL)));
            v.setPadding(0, px(6), 0, px(6));
            v.setSingleLine(true);
            v.setEllipsize(TextUtils.TruncateAt.END);
            tap(v, a);
            list.addView(v);
        }
        c.addView(list, lpm(-1, -2, 30));
        c.addView(new View(getContext()), new LinearLayout.LayoutParams(1, 0, 1));
        LinearLayout b = row();
        TextView all = t("All apps", 15, L.sub, null);
        action(all, "drawer");
        b.addView(all, lpw(1));
        TextView se = t("Search", 15, L.sub, null);
        action(se, "search");
        b.addView(se);
        c.addView(b, lp(-1, px(44)));
        addView(c, new FrameLayout.LayoutParams(-1, -1));
    }

    private void orbit() {
        LinearLayout top = col();
        top.setGravity(Gravity.CENTER_HORIZONTAL);
        top.addView(clock("HH:mm", 92, L.ink, d(tf("sans-serif-medium", Typeface.NORMAL))));
        top.addView(t(day(), 16, L.sub, null), lpm(-2, -2, 10));
        FrameLayout.LayoutParams tl = new FrameLayout.LayoutParams(-1, -2, Gravity.TOP);
        tl.topMargin = px(80);
        addView(top, tl);
        FrameLayout arc = new FrameLayout(getContext());
        View ring = new View(getContext());
        ring.setBackground(stroke(0, alpha(L.ink, 0x2E), 1, 1000));
        arc.addView(ring, at(px(340), px(340), 25, 25));
        List<AppInfo> as = apps(9);
        for (int i = 0; i < as.size(); i++) {
            double a = Math.toRadians(180 + i * 22.5);
            float x = (float) (195 + 150 * Math.cos(a) - 30), y = (float) (195 + 150 * Math.sin(a) - 30);
            arc.addView(icon(as.get(i), 60, 0.62f, box(alpha(L.ink, 0x24), 30), false, 0), at(px(60), px(60), x, y));
        }
        arc.addView(glyph(R.drawable.ic_apps, on(L.accent), 30, box(L.accent, 45), "drawer"), at(px(90), px(90), 150, 150));
        FrameLayout.LayoutParams al = new FrameLayout.LayoutParams(px(390), px(390), Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        al.bottomMargin = -px(130);
        addView(arc, al);
    }

    private void tiles() {
        int[][] spans = {{0, 0, 2, 2}, {2, 0, 1, 1}, {3, 0, 1, 1}, {2, 1, 2, 1}, {0, 2, 1, 1}, {1, 2, 1, 1}, {2, 2, 2, 2}, {0, 3, 2, 1},
                {0, 4, 1, 1}, {1, 4, 1, 1}, {2, 4, 1, 1}, {3, 4, 1, 1}};
        addView(t("start", 44, L.ink, d(tf("sans-serif-light", Typeface.NORMAL))), at(-2, -2, 16, 14));
        FrameLayout g = new FrameLayout(getContext());
        float cell = (390 - 32 - 18) / 4f;
        List<AppInfo> as = apps(12);
        for (int i = 0; i < as.size() && i < spans.length; i++) {
            int[] s = spans[i];
            int fill = sw(i), fg = on(fill);
            float wv = s[2] * cell + (s[2] - 1) * 6, hv = s[3] * cell + (s[3] - 1) * 6;
            LinearLayout tile = col();
            tile.setBackgroundColor(fill);
            tile.setPadding(px(10), px(10), px(10), px(8));
            ImageView iv = new ImageView(getContext());
            iv.setImageDrawable(mono(as.get(i), fg));
            int is = px(s[2] == 2 && s[3] == 2 ? 40 : 28);
            tile.addView(iv, lp(is, is));
            tile.addView(new View(getContext()), new LinearLayout.LayoutParams(1, 0, 1));
            TextView n = t(as.get(i).label, 12, fg, null);
            n.setSingleLine(true);
            tile.addView(n);
            tap(tile, as.get(i));
            g.addView(tile, at(px(wv), px(hv), s[0] * (cell + 6), s[1] * (cell + 6)));
        }
        addView(g, at(-1, -1, 16, 80));
    }

    private View card(String title, String body, int edge) {
        LinearLayout c = col();
        c.setBackground(box(L.card, 22));
        c.setPadding(px(16), px(14), px(16), px(14));
        View bar = new View(getContext());
        bar.setBackground(box(edge, 3));
        c.addView(bar, lp(px(36), px(5)));
        c.addView(t(title, 18, on(L.card) == 0xFFFFFFFF ? L.ink : mix(L.ink, 0xFF000000, 0f), d(tf("sans-serif", Typeface.BOLD))), lpm(-1, -2, 10));
        TextView b = t(body, 13, L.sub, null);
        b.setMaxLines(2);
        b.setEllipsize(TextUtils.TruncateAt.END);
        c.addView(b, lpm(-1, -2, 4));
        return c;
    }

    private void timeline() {
        LinearLayout c = col();
        c.setPadding(px(18), px(18), px(18), px(18));
        c.addView(t(greeting(), 30, L.ink, d(tf("sans-serif-black", Typeface.NORMAL))));
        LinearLayout now = col();
        now.setBackground(box(L.card, 22));
        now.setPadding(px(16), px(14), px(16), px(14));
        View bar = new View(getContext());
        bar.setBackground(box(sw(0), 3));
        now.addView(bar, lp(px(36), px(5)));
        now.addView(clock("HH:mm", 40, L.ink, d(tf("sans-serif", Typeface.BOLD))), lpm(-2, -2, 10));
        now.addView(clock("EEEE, d MMMM", 13, L.sub, null), lpm(-2, -2, 4));
        c.addView(now, lpm(-1, -2, 18));
        String ev = nextEvent();
        c.addView(card("Next", ev != null ? ev : "Nothing on your calendar soon", sw(1)), lpm(-1, -2, 12));
        String[] s = song();
        View m = card("Music", s.length > 0 ? s[0] + " · " + s[1] : "Nothing playing", sw(2));
        if (l != null) m.setOnClickListener(new OnClickListener() { @Override public void onClick(View v) { openPlayer(); } });
        c.addView(m, lpm(-1, -2, 12));
        c.addView(card("Battery", battery() + "%", sw(3)), lpm(-1, -2, 12));
        c.addView(new View(getContext()), new LinearLayout.LayoutParams(1, 0, 1));
        LinearLayout dock = row();
        dock.setBackground(box(L.ink, 30));
        dock.setPadding(px(10), px(10), px(10), px(10));
        for (AppInfo a : apps(5)) {
            FrameLayout cell = new FrameLayout(getContext());
            cell.addView(icon(a, 48, 0.8f, null, false, 0), new FrameLayout.LayoutParams(px(48), px(48), Gravity.CENTER));
            dock.addView(cell, lpw(1));
        }
        c.addView(dock, lp(-1, -2));
        addView(c, new FrameLayout.LayoutParams(-1, -1));
    }

    private void openPlayer() {
        MediaController mc = MusicHistory.current();
        if (mc != null && mc.getSessionActivity() != null) {
            try { mc.getSessionActivity().send(); } catch (android.app.PendingIntent.CanceledException e) { CrashLog.quiet(e); }
        }
    }

    /**
     * The magazine cover (Flipboard style): your wallpaper as the cover photo, darkened at the bottom; a red
     * masthead; the time as the cover headline; up next and now playing under red and white rules; a white dock strip.
     */
    private void cover() {
        setBackgroundColor(Color.TRANSPARENT);
        View shade = new View(getContext());
        shade.setBackground(new android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x59000000, 0x00000000, 0x00000000, 0xD1000000, 0xEB000000}));
        addView(shade, new FrameLayout.LayoutParams(-1, -1));
        Typeface black = tf("sans-serif-black", Typeface.NORMAL), serif = d(tf("serif", Typeface.BOLD));
        // masthead
        LinearLayout mast = row();
        mast.setGravity(Gravity.CENTER_VERTICAL);
        TextView mark = t("C", 16, 0xFFFFFFFF, black);
        mark.setGravity(Gravity.CENTER);
        mark.setBackgroundColor(L.accent);
        mast.addView(mark, lp(px(30), px(30)));
        TextView name = t("CANOPY", 15, 0xFFFFFFFF, black);
        name.setLetterSpacing(0.2f);
        name.setPadding(px(10), 0, 0, 0);
        mast.addView(name, lpw(1));
        mast.addView(glyph(R.drawable.ic_search, 0xFFFFFFFF, 20, box(0x29FFFFFF, 22), "search"), lp(px(44), px(44)));
        FrameLayout.LayoutParams ml = new FrameLayout.LayoutParams(-1, -2, Gravity.TOP);
        ml.leftMargin = ml.rightMargin = px(22);
        ml.topMargin = px(14);
        addView(mast, ml);
        // the cover story: the time
        LinearLayout story = col();
        TextView tag = t(("COVER STORY · " + new java.text.SimpleDateFormat("EEEE", Locale.getDefault()).format(new java.util.Date())).toUpperCase(Locale.getDefault()), 11, 0xFFFFFFFF, black);
        tag.setLetterSpacing(0.15f);
        tag.setBackgroundColor(L.accent);
        tag.setPadding(px(9), px(5), px(9), px(5));
        story.addView(tag, lp(-2, -2));
        TextClock tc = clock("HH:mm", 104, 0xFFFFFFFF, black);
        tc.setLetterSpacing(-0.04f);
        story.addView(tc, lpm(-2, -2, 10));
        story.addView(t(greeting() + ".", 30, 0xFFFFFFFF, serif), lpm(-1, -2, 10));
        int b = battery();
        story.addView(t(new java.text.SimpleDateFormat("d MMMM", Locale.getDefault()).format(new java.util.Date()) + (b >= 0 ? " · Battery " + b + "%" : ""), 15, 0xD1FFFFFF, null), lpm(-1, -2, 10));
        // up next / now playing, under red and white rules
        LinearLayout pair = row();
        pair.setBaselineAligned(false);
        String ev = nextEvent();
        String[] s = song();
        pair.addView(rule("UP NEXT", ev != null ? ev : "Nothing soon", L.accent), lpw(1));
        View gap = new View(getContext());
        pair.addView(gap, lp(px(10), 1));
        View np = rule("NOW PLAYING", s.length > 0 ? s[0] + " · " + s[1] : "Nothing playing", 0xFFFFFFFF);
        if (l != null) np.setOnClickListener(new OnClickListener() { @Override public void onClick(View v) { openPlayer(); } });
        pair.addView(np, lpw(1));
        story.addView(pair, lpm(-1, -2, 26));
        TextView hint = t("SWIPE UP FOR YOUR APPS ↑", 11, 0xBFFFFFFF, tf("sans-serif-medium", Typeface.NORMAL));
        hint.setLetterSpacing(0.15f);
        hint.setGravity(Gravity.CENTER);
        story.addView(hint, lpm(-1, -2, 22));
        FrameLayout.LayoutParams sl = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
        sl.leftMargin = sl.rightMargin = px(22);
        sl.bottomMargin = px(118);
        addView(story, sl);
        // the white dock strip, square icons with names
        LinearLayout dock = row();
        dock.setBackgroundColor(0xFFFFFFFF);
        dock.setPadding(px(8), px(12), px(8), px(10));
        for (AppInfo a : apps(5)) {
            LinearLayout cell = col();
            cell.setGravity(Gravity.CENTER_HORIZONTAL);
            cell.addView(icon(a, 48, 0.9f, null, false, 0), lp(px(48), px(48)));
            TextView n = t(a.label, 11, 0xFF141414, tf("sans-serif-medium", Typeface.NORMAL));
            n.setSingleLine(true);
            n.setEllipsize(TextUtils.TruncateAt.END);
            n.setGravity(Gravity.CENTER);
            cell.addView(n, lpm(-1, -2, 6));
            dock.addView(cell, lpw(1));
        }
        addView(dock, new FrameLayout.LayoutParams(-1, px(104), Gravity.BOTTOM));
    }

    /** A short story under a coloured rule: a small-caps label and one bold line. */
    private View rule(String label, String text, int color) {
        LinearLayout c = col();
        View bar = new View(getContext());
        bar.setBackgroundColor(color);
        c.addView(bar, lp(-1, px(3)));
        TextView lab = t(label, 10, 0xB3FFFFFF, tf("sans-serif-medium", Typeface.NORMAL));
        lab.setLetterSpacing(0.16f);
        c.addView(lab, lpm(-2, -2, 9));
        TextView v = t(text, 15, 0xFFFFFFFF, tf("sans-serif", Typeface.BOLD));
        v.setMaxLines(2);
        v.setEllipsize(TextUtils.TruncateAt.END);
        c.addView(v, lpm(-1, -2, 3));
        return c;
    }

    private void glass() {
        // the wallpaper shows through; text and glass follow the look's ink (white on the original)
        int ink = 0xFFFFFFFF; // over the wallpaper
        setBackgroundColor(Color.TRANSPARENT);
        LinearLayout top = col();
        top.addView(t(greeting(), 18, alpha(ink, 0xD9), d(tf("sans-serif-light", Typeface.NORMAL))));
        top.addView(clock("HH:mm", 64, ink, d(tf("sans-serif-medium", Typeface.NORMAL))), lpm(-2, -2, 6));
        addView(top, at(-2, -2, 28, 40));
        int glassTint = L.bg == 0 ? 0xFFFFFFFF : L.accent;
        FrameLayout.LayoutParams ol = new FrameLayout.LayoutParams(px(80), px(80), Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        ol.bottomMargin = px(180);
        addView(glyph(R.drawable.ic_search, ink, 26, stroke(alpha(glassTint, 0x33), alpha(glassTint, 0x59), 1, 40), "search"), ol);
        LinearLayout dock = row();
        dock.setBackground(stroke(alpha(glassTint, 0x2E), alpha(glassTint, 0x4D), 1, 34));
        dock.setPadding(px(8), 0, px(8), 0);
        for (AppInfo a : apps(5)) {
            FrameLayout cell = new FrameLayout(getContext());
            cell.addView(icon(a, 54, 0.9f, null, false, 0), new FrameLayout.LayoutParams(px(54), px(54), Gravity.CENTER));
            dock.addView(cell, new LinearLayout.LayoutParams(0, -1, 1));
        }
        FrameLayout.LayoutParams dl = new FrameLayout.LayoutParams(-1, px(86), Gravity.BOTTOM);
        dl.leftMargin = dl.rightMargin = px(22);
        dl.bottomMargin = px(24);
        addView(dock, dl);
    }

    private int stackPage;

    private void stack() {
        LinearLayout c = col();
        c.setPadding(px(22), px(20), px(22), px(22));
        c.addView(clock("HH:mm · EEEE", 14, L.sub, null));
        FrameLayout pile = new FrameLayout(getContext());
        View b1 = new View(getContext());
        b1.setBackground(box(mix(L.bg, L.card, 0.25f), 28));
        FrameLayout.LayoutParams p1 = at(-1, px(200), 36, 0);
        p1.rightMargin = px(36);
        pile.addView(b1, p1);
        View b2 = new View(getContext());
        b2.setBackground(box(mix(L.bg, L.card, 0.5f), 28));
        FrameLayout.LayoutParams p2 = at(-1, px(200), 18, 26);
        p2.rightMargin = px(18);
        pile.addView(b2, p2);
        final String[] titles = {"Favourites", "Most used", "Newest"};
        int ink = on(L.card);
        LinearLayout card = col();
        card.setBackground(box(L.card, 30));
        card.setPadding(px(24), px(22), px(24), px(24));
        card.addView(t("Card " + (stackPage + 1) + " of 3 · swipe for more", 13, alpha(ink, 0xAA), null));
        card.addView(t(titles[stackPage], 28, ink, d(tf("sans-serif", Typeface.BOLD))), lpm(-2, -2, 8));
        List<AppInfo> as = stackPage == 0 ? apps(9) : stackApps(stackPage);
        LinearLayout g = col();
        LinearLayout r = null;
        for (int i = 0; i < as.size(); i++) {
            if (i % 3 == 0) { r = row(); g.addView(r, lpm(-1, -2, i == 0 ? 0 : 16)); }
            LinearLayout cell = col();
            cell.setGravity(Gravity.CENTER_HORIZONTAL);
            cell.addView(icon(as.get(i), 64, 0.62f, box(L.accent == L.card ? ink : L.accent, 22), false, 0), lp(px(64), px(64)));
            TextView n = t(as.get(i).label, 12, ink, null);
            n.setSingleLine(true);
            n.setEllipsize(TextUtils.TruncateAt.END);
            n.setGravity(Gravity.CENTER);
            cell.addView(n, lpm(-1, -2, 8));
            r.addView(cell, lpw(1));
        }
        card.addView(g, lpm(-1, -2, 22));
        pile.addView(card, at(-1, -2, 0, 56));
        if (l != null) card.setOnTouchListener(new OnTouchListener() {
            float x0;
            @Override public boolean onTouch(View v, MotionEvent e) {
                if (e.getActionMasked() == MotionEvent.ACTION_DOWN) { x0 = e.getX(); v.getParent().requestDisallowInterceptTouchEvent(true); return true; }
                if (e.getActionMasked() == MotionEvent.ACTION_UP) {
                    float dx = e.getX() - x0;
                    if (Math.abs(dx) > px(50)) { stackPage = (stackPage + (dx < 0 ? 1 : 2)) % 3; build(); }
                }
                return true;
            }
        });
        c.addView(pile, lpm(-1, -2, 26));
        addView(c, new FrameLayout.LayoutParams(-1, -1));
    }

    private List<AppInfo> stackApps(int page) {
        List<AppInfo> all = new ArrayList<>(AppRepository.get(getContext()).all());
        final AppRepository r = AppRepository.get(getContext());
        if (page == 1) Collections.sort(all, byUsage(r));
        else Collections.sort(all, NEWEST);
        List<AppInfo> out = new ArrayList<>();
        for (AppInfo a : all) { if (out.size() >= 9) break; if (!hidden().contains(a.key)) out.add(a); }
        return out;
    }

    private static final Comparator<AppInfo> NEWEST = new Comparator<AppInfo>() {
        @Override public int compare(AppInfo a, AppInfo b) { return Long.compare(b.installTime, a.installTime); }
    };

    private void terminal() {
        Typeface mono = fb != null ? fb : tf("monospace", Typeface.NORMAL), monoB = d(tf("monospace", Typeface.BOLD));
        LinearLayout c = col();
        c.setPadding(px(22), px(24), px(22), px(28));
        c.addView(t("canopy@phone ~ " + day().toLowerCase(Locale.getDefault()), 15, L.sub, mono));
        LinearLayout tr = row();
        tr.addView(clock("HH:mm", 54, L.accent, monoB));
        tr.addView(t("_", 54, L.accent, monoB));
        c.addView(tr, lpm(-2, -2, 14));
        int b = battery();
        StringBuilder bar = new StringBuilder();
        for (int i = 0; i < 10; i++) bar.append(i < b / 10 ? '█' : '░');
        c.addView(t("battery " + bar + " " + b + "%", 15, L.ink, mono), lpm(-2, -2, 18));
        String ev = nextEvent();
        c.addView(t("next    " + (ev != null ? ev : "nothing scheduled"), 15, L.ink, mono), lpm(-2, -2, 6));
        String[] s = song();
        c.addView(t("playing " + (s.length > 0 ? s[0] : "-"), 15, L.ink, mono), lpm(-2, -2, 6));
        c.addView(t("recent", 15, L.sub, mono), lpm(-2, -2, 22));
        for (AppInfo a : apps(7)) {
            TextView v = t("$ open " + a.label.toLowerCase(Locale.getDefault()), 15, L.ink, mono);
            v.setPadding(0, px(5), 0, px(5));
            tap(v, a);
            c.addView(v);
        }
        c.addView(new View(getContext()), new LinearLayout.LayoutParams(1, 0, 1));
        TextView in = t("> type an app, a contact or a question_", 14, L.ink, mono);
        in.setBackground(stroke(0, L.accent2, 1, 0));
        in.setPadding(px(14), px(14), px(14), px(14));
        action(in, "search");
        c.addView(in, lp(-1, -2));
        addView(c, new FrameLayout.LayoutParams(-1, -1));
    }

    private void brutal() {
        Typeface black = d(tf("sans-serif-black", Typeface.NORMAL));
        int ink = L.ink;
        LinearLayout c = col();
        c.setPadding(px(16), px(10), px(16), px(16));
        c.addView(clock("HH", 120, ink, black));
        c.addView(clock("mm", 120, ink, black), lpm(-2, -2, -14));
        TextView d = t(day().toUpperCase(Locale.getDefault()) + " · " + battery() + "%", 18, on(L.card), black);
        d.setBackground(stroke(L.card, ink, 4, 0));
        d.setPadding(px(12), px(10), px(12), px(10));
        c.addView(d, lpm(-1, -2, 10));
        List<AppInfo> as = apps(6);
        LinearLayout g = col();
        for (int i = 0; i < as.size(); i += 2) {
            LinearLayout r = row();
            for (int j = i; j < i + 2 && j < as.size(); j++) {
                int fill = L.sw.length >= 6 ? sw(j) : (j == 1 ? ink : j == 4 ? L.accent : L.card);
                int fg = on(fill);
                LinearLayout tile = col();
                tile.setBackground(stroke(fill, ink, 4, 0));
                tile.setPadding(px(12), px(12), px(12), px(12));
                ImageView iv = new ImageView(getContext());
                iv.setImageDrawable(mono(as.get(j), fg));
                tile.addView(iv, lp(px(32), px(32)));
                tile.addView(new View(getContext()), new LinearLayout.LayoutParams(1, 0, 1));
                TextView n = t(as.get(j).label.toUpperCase(Locale.getDefault()), 20, fg, black);
                n.setSingleLine(true);
                n.setEllipsize(TextUtils.TruncateAt.END);
                tile.addView(n);
                tap(tile, as.get(j));
                LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(0, -1, 1);
                if (j == i) tl.rightMargin = px(10);
                r.addView(tile, tl);
            }
            LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(-1, 0, 1);
            rl.topMargin = px(10);
            g.addView(r, rl);
        }
        c.addView(g, new LinearLayout.LayoutParams(-1, 0, 1));
        addView(c, new FrameLayout.LayoutParams(-1, -1));
    }

    private void paper() {
        int ink = L.ink;
        Typeface serif = d(tf("serif", Typeface.BOLD));
        LinearLayout c = col();
        c.setPadding(px(22), px(14), px(22), px(22));
        LinearLayout top = row();
        top.addView(t(day().toUpperCase(Locale.getDefault()), 11, ink, null), lpw(1));
        top.addView(t("VOL. 1", 11, ink, null));
        c.addView(top);
        View rule = new View(getContext());
        rule.setBackgroundColor(ink);
        c.addView(rule, lpm(-1, Math.max(1, px(1)), 6));
        TextView mast = t("The Daily Phone", 46, ink, serif);
        mast.setGravity(Gravity.CENTER);
        c.addView(mast, lpm(-1, -2, 10));
        LinearLayout info = row();
        info.setGravity(Gravity.CENTER);
        info.setBackground(stroke(0, ink, 1, 0));
        info.setPadding(0, px(6), 0, px(6));
        info.addView(clock("HH:mm", 12, ink, null));
        info.addView(t(" · BATTERY " + battery() + "%", 12, ink, null));
        c.addView(info, lpm(-1, -2, 10));
        LinearLayout body = row();
        body.setBaselineAligned(false);
        body.setGravity(Gravity.TOP);
        LinearLayout lead = col();
        String[] s = song();
        String ev = nextEvent();
        lead.addView(t(s.length > 0 ? "Now playing: " + s[0] : ev != null ? "Next: " + ev : "A quiet day ahead", 26, ink, serif));
        TextView sub = t(s.length > 0 ? "By " + s[1] + ". Tap a section on the right to read on." : "Nothing on the calendar. Tap a section on the right to read on.", 13, L.sub, null);
        sub.setLineSpacing(0, 1.3f);
        lead.addView(sub, lpm(-1, -2, 8));
        body.addView(lead, new LinearLayout.LayoutParams(0, -2, 1.4f));
        LinearLayout links = col();
        links.setPadding(px(14), 0, 0, 0);
        View vr = new View(getContext());
        vr.setBackgroundColor(ink);
        for (AppInfo a : apps(8)) {
            TextView v = t(a.label + " →", 14, ink, null);
            v.setPadding(0, px(6), 0, px(6));
            v.setSingleLine(true);
            v.setEllipsize(TextUtils.TruncateAt.END);
            tap(v, a);
            links.addView(v);
        }
        body.addView(vr, new LinearLayout.LayoutParams(Math.max(1, px(1)), -1));
        body.addView(links, new LinearLayout.LayoutParams(0, -2, 1));
        c.addView(body, lpm(-1, -2, 18));
        c.addView(new View(getContext()), new LinearLayout.LayoutParams(1, 0, 1));
        TextView search = t("Search the paper  →", 16, ink, serif);
        search.setBackground(stroke(0, ink, 1, 0));
        search.setPadding(px(14), px(12), px(14), px(12));
        action(search, "search");
        c.addView(search, lp(-1, -2));
        addView(c, new FrameLayout.LayoutParams(-1, -1));
    }

    private void clay() {
        LinearLayout c = col();
        c.setGravity(Gravity.CENTER_HORIZONTAL);
        c.setPadding(px(26), px(30), px(26), px(26));
        LinearLayout dial = col();
        dial.setGravity(Gravity.CENTER);
        dial.setBackground(box(L.bg == 0 ? L.card : L.bg, 110));
        dial.setElevation(px(14));
        dial.addView(clock("HH:mm", 54, L.ink, d(tf("sans-serif-black", Typeface.NORMAL))));
        dial.addView(clock("EEEE", 14, L.ink, null), lpm(-2, -2, 6));
        c.addView(dial, lp(px(220), px(220)));
        List<AppInfo> as = apps(12);
        LinearLayout g = col();
        LinearLayout r = null;
        for (int i = 0; i < as.size(); i++) {
            if (i % 4 == 0) { r = row(); g.addView(r, lpm(-1, -2, i == 0 ? 0 : 22)); }
            FrameLayout cell = new FrameLayout(getContext());
            View ic = icon(as.get(i), 64, 0.5f, box(L.bg == 0 ? L.card : L.bg, 22), true, L.sub);
            ic.setElevation(px(8));
            cell.addView(ic, new FrameLayout.LayoutParams(px(64), px(64), Gravity.CENTER));
            cell.setPadding(0, px(6), 0, px(10));
            r.addView(cell, lpw(1));
        }
        c.addView(g, lpm(-1, -2, 50));
        addView(c, new FrameLayout.LayoutParams(-1, -1));
    }

    private void pixel() {
        Typeface mono = d(tf("monospace", Typeface.BOLD));
        LinearLayout c = col();
        c.setPadding(px(20), px(24), px(20), px(24));
        FrameLayout clk = new FrameLayout(getContext());
        View shadow = new View(getContext());
        shadow.setBackgroundColor(L.accent2);
        FrameLayout.LayoutParams sl = new FrameLayout.LayoutParams(-1, -1);
        sl.leftMargin = px(6);
        sl.topMargin = px(6);
        clk.addView(shadow, sl);
        LinearLayout face = col();
        face.setBackground(stroke(L.bg == 0 ? L.card : L.bg, L.ink, 4, 0));
        face.setPadding(px(14), px(14), px(14), px(14));
        face.addView(clock("HH:mm", 34, L.ink, mono));
        face.addView(t("HP " + battery() + "% · " + day().toUpperCase(Locale.getDefault()), 11, L.accent, mono), lpm(-2, -2, 10));
        FrameLayout.LayoutParams fl = new FrameLayout.LayoutParams(-1, -2);
        fl.rightMargin = px(6);
        fl.bottomMargin = px(6);
        clk.addView(face, fl);
        c.addView(clk, lp(-1, -2));
        List<AppInfo> as = apps(9);
        LinearLayout g = col();
        LinearLayout r = null;
        for (int i = 0; i < as.size(); i++) {
            if (i % 3 == 0) { r = row(); g.addView(r, lpm(-1, -2, i == 0 ? 0 : 14)); }
            int fill = sw(i), fg = on(fill);
            LinearLayout tile = col();
            tile.setGravity(Gravity.CENTER_HORIZONTAL);
            tile.setBackground(stroke(fill, L.ink, 3, 0));
            tile.setPadding(px(4), px(14), px(4), px(12));
            ImageView iv = new ImageView(getContext());
            iv.setImageDrawable(mono(as.get(i), fg));
            tile.addView(iv, lp(px(28), px(28)));
            TextView n = t(as.get(i).label.toUpperCase(Locale.getDefault()), 9, fg, mono);
            n.setSingleLine(true);
            n.setEllipsize(TextUtils.TruncateAt.END);
            n.setGravity(Gravity.CENTER);
            tile.addView(n, lpm(-1, -2, 10));
            tap(tile, as.get(i));
            LinearLayout.LayoutParams tl = lpw(1);
            tl.leftMargin = tl.rightMargin = px(6);
            r.addView(tile, tl);
        }
        c.addView(g, lpm(-1, -2, 30));
        c.addView(new View(getContext()), new LinearLayout.LayoutParams(1, 0, 1));
        TextView ps = t("PRESS START TO SEARCH", 12, L.accent, mono);
        ps.setGravity(Gravity.CENTER);
        ps.setPadding(0, px(14), 0, px(14));
        action(ps, "search");
        c.addView(ps, lp(-1, -2));
        addView(c, new FrameLayout.LayoutParams(-1, -1));
    }

    private void honeycomb() {
        LinearLayout top = col();
        top.setGravity(Gravity.CENTER_HORIZONTAL);
        top.addView(clock("HH:mm", 72, L.ink, d(tf("sans-serif", Typeface.BOLD))));
        top.addView(t(day(), 15, L.sub, null), lpm(-2, -2, 8));
        FrameLayout.LayoutParams tl = new FrameLayout.LayoutParams(-1, -2, Gravity.TOP);
        tl.topMargin = px(60);
        addView(top, tl);
        float[][] pos = {{0, 0}, {1, 0}, {2, 0}, {-0.5f, 1}, {0.5f, 1}, {1.5f, 1}, {2.5f, 1}, {0, 2}, {1, 2}, {2, 2}, {0.5f, 3}, {1.5f, 3}};
        FrameLayout comb = new FrameLayout(getContext());
        List<AppInfo> as = apps(12);
        for (int i = 0; i < as.size(); i++) comb.addView(icon(as.get(i), 84, 0.42f, box(sw(i), 42), true, on(sw(i))), at(px(84), px(84), 60 + pos[i][0] * 96, pos[i][1] * 84));
        FrameLayout.LayoutParams cl = new FrameLayout.LayoutParams(-1, px(340), Gravity.BOTTOM);
        cl.bottomMargin = px(60);
        addView(comb, cl);
    }

    /** Apps grouped by what they are for (Android's own app categories). */
    private List<AppInfo> byCategory(int... cats) {
        List<AppInfo> out = new ArrayList<>();
        for (AppInfo a : apps(200)) {
            int cat;
            try { cat = getContext().getPackageManager().getApplicationInfo(a.component.getPackageName(), 0).category; }
            catch (android.content.pm.PackageManager.NameNotFoundException e) { CrashLog.quiet(e); continue; }
            for (int c : cats) if (c == cat) { out.add(a); break; }
            if (out.size() >= 8) break;
        }
        return out;
    }

    private View context(String title, int color, List<AppInfo> as) {
        int ink = on(color);
        LinearLayout c = col();
        c.setBackground(box(color, 30));
        c.setPadding(px(18), px(18), px(18), px(18));
        c.addView(t(title, 26, ink, d(tf("sans-serif-black", Typeface.NORMAL))));
        if (as.isEmpty()) c.addView(t("No apps of this kind", 14, alpha(ink, 0xAA), null), lpm(-2, -2, 12));
        for (AppInfo a : as) {
            LinearLayout r = row();
            r.setBackground(box(alpha(L.card, 0xB3), 16));
            r.setPadding(px(12), px(10), px(12), px(10));
            ImageView iv = new ImageView(getContext());
            iv.setImageDrawable(copy(a.icon));
            r.addView(iv, lp(px(28), px(28)));
            TextView n = t(a.label, 15, on(L.card), null);
            n.setPadding(px(12), 0, 0, 0);
            n.setSingleLine(true);
            n.setEllipsize(TextUtils.TruncateAt.END);
            r.addView(n, lpw(1));
            tap(r, a);
            c.addView(r, lpm(-1, -2, 10));
        }
        return c;
    }

    private void contexts() {
        int h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY), dow = Calendar.getInstance().get(Calendar.DAY_OF_WEEK);
        boolean work = h >= 8 && h < 18 && dow != Calendar.SATURDAY && dow != Calendar.SUNDAY;
        LinearLayout c = col();
        c.setPadding(px(20), px(20), 0, px(20));
        LinearLayout head = row();
        head.addView(clock("HH:mm", 14, L.sub, null));
        head.addView(t(work ? " · work hours, so Work is first" : " · " + (h >= 18 ? "evening" : "free time") + ", so Play is first", 14, L.sub, null));
        c.addView(head);
        HorizontalScrollView hs = new HorizontalScrollView(getContext());
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout cols = row();
        cols.setGravity(Gravity.TOP);
        View workCol = context("Work", sw(0), byCategory(ApplicationInfo.CATEGORY_PRODUCTIVITY, ApplicationInfo.CATEGORY_NEWS));
        View playCol = context("Play", sw(1), byCategory(ApplicationInfo.CATEGORY_AUDIO, ApplicationInfo.CATEGORY_VIDEO, ApplicationInfo.CATEGORY_GAME, ApplicationInfo.CATEGORY_IMAGE));
        View homeCol = context("Home", sw(2), byCategory(ApplicationInfo.CATEGORY_SOCIAL, ApplicationInfo.CATEGORY_MAPS));
        View[] order = work ? new View[]{workCol, playCol, homeCol} : new View[]{playCol, homeCol, workCol};
        for (View v : order) { LinearLayout.LayoutParams p = lp(px(260), -2); p.rightMargin = px(14); cols.addView(v, p); }
        hs.addView(cols);
        if (l != null) hs.setOnTouchListener(holdParent());
        c.addView(hs, lpm(-1, -2, 18));
        addView(c, new FrameLayout.LayoutParams(-1, -1));
    }

    private void focus() {
        LinearLayout c = col();
        c.setPadding(px(36), px(70), px(36), px(36));
        c.addView(clock("HH:mm", 100, L.ink, d(tf("serif", Typeface.NORMAL))));
        String intent = Prefs.sp(getContext()).getString("focus_intent", "");
        TextView in = t(TextUtils.isEmpty(intent) ? "Tap to write what today is for." : intent, 22, L.ink, d(tf("serif", Typeface.NORMAL)));
        in.setLineSpacing(0, 1.25f);
        if (l != null) in.setOnClickListener(new OnClickListener() { @Override public void onClick(View v) { askIntent(); } });
        c.addView(in, lpm(-1, -2, 22));
        c.addView(new View(getContext()), new LinearLayout.LayoutParams(1, 0, 1));
        for (AppInfo a : apps(3)) {
            TextView v = t(a.label, 20, L.ink, null);
            v.setPadding(0, px(14), 0, px(14));
            v.setBackground(underline(alpha(L.sub, 0x66)));
            tap(v, a);
            c.addView(v, lp(-1, -2));
        }
        c.addView(t("Everything else: swipe up", 13, L.sub, null), lpm(-1, -2, 22));
        addView(c, new FrameLayout.LayoutParams(-1, -1));
    }

    private Drawable underline(int color) {
        GradientDrawable line = new GradientDrawable();
        line.setColor(color);
        android.graphics.drawable.LayerDrawable ld = new android.graphics.drawable.LayerDrawable(new Drawable[]{line});
        ld.setLayerGravity(0, Gravity.BOTTOM | Gravity.FILL_HORIZONTAL);
        ld.setLayerHeight(0, Math.max(1, px(1)));
        return ld;
    }

    private void askIntent() {
        final android.widget.EditText e = new android.widget.EditText(getContext());
        e.setText(Prefs.sp(getContext()).getString("focus_intent", ""));
        Ui.tintField(getContext(), e);
        FrameLayout wrap = new FrameLayout(getContext());
        int p = Ui.dp(getContext(), 20);
        wrap.setPadding(p, p / 2, p, 0);
        wrap.addView(e);
        Ui.dialog(getContext()).setTitle("Today is for").setView(wrap)
                .setPositiveButton("Save", new android.content.DialogInterface.OnClickListener() {
                    @Override public void onClick(android.content.DialogInterface d, int w) {
                        Prefs.sp(getContext()).edit().putString("focus_intent", e.getText().toString().trim()).apply();
                        build();
                    }
                }).setNegativeButton("Cancel", null).show();
    }

    private void thumb() {
        LinearLayout top = col();
        top.addView(clock("HH:mm", 80, L.ink, d(tf("sans-serif-medium", Typeface.NORMAL))));
        top.addView(t("Everything within reach of your thumb", 15, L.sub, null), lpm(-2, -2, 8));
        addView(top, at(-2, -2, 28, 50));
        FrameLayout fan = new FrameLayout(getContext());
        View glow = new View(getContext());
        glow.setBackground(box(alpha(L.accent, 0x1F), 220));
        fan.addView(glow, at(px(440), px(440), 140, 140));
        List<AppInfo> as = apps(12);
        for (int i = 0; i < as.size(); i++) {
            boolean outer = i < 7;
            double a = Math.toRadians(outer ? 180 + i * 15 : 185 + (i - 7) * 20);
            float r = outer ? 230 : 140, s = outer ? 56 : 48;
            float x = (float) (360 + r * Math.cos(a) - s / 2), y = (float) (360 + r * Math.sin(a) - s / 2);
            int fill = outer ? L.accent : L.card;
            fan.addView(icon(as.get(i), s, outer ? 0.6f : 0.58f, box(fill, s / 2), true, outer ? on(L.accent) : L.accent), at(px(s), px(s), x, y));
        }
        FrameLayout.LayoutParams fl = new FrameLayout.LayoutParams(px(390), px(390), Gravity.BOTTOM | Gravity.END);
        fl.bottomMargin = -px(30);
        addView(fan, fl);
    }

    private void smartstack() {
        LinearLayout c = col();
        c.setPadding(px(18), px(18), px(18), px(18));
        final String ev = nextEvent();
        final String[] s = song();
        final List<String[]> stackInfo = new ArrayList<>();
        stackInfo.add(new String[]{"UP NEXT", ev != null ? ev : "Nothing on your calendar"});
        stackInfo.add(new String[]{"NOW PLAYING", s.length > 0 ? s[0] + " · " + s[1] : "Nothing playing"});
        stackInfo.add(new String[]{"BATTERY", battery() + "%"});
        final LinearLayout top = col();
        top.setBackground(box(L.accent, 26));
        top.setPadding(px(18), px(18), px(18), px(18));
        final int[] at = {0};
        int fg = on(L.accent);
        final TextView lab = t(stackInfo.get(0)[0] + " · 1 of 3", 13, fg, tf("sans-serif-medium", Typeface.NORMAL));
        final TextView val = t(stackInfo.get(0)[1], 22, fg, d(tf("sans-serif", Typeface.BOLD)));
        val.setMaxLines(2);
        top.addView(lab);
        top.addView(new View(getContext()), new LinearLayout.LayoutParams(1, 0, 1));
        top.addView(val);
        top.setOnClickListener(cycler(at, stackInfo, lab, val));
        c.addView(top, lp(-1, px(170)));
        String[] names = {"Social", "Media", "Work", "Other"};
        List<List<AppInfo>> groups = new ArrayList<>();
        groups.add(byCategory(ApplicationInfo.CATEGORY_SOCIAL));
        groups.add(byCategory(ApplicationInfo.CATEGORY_AUDIO, ApplicationInfo.CATEGORY_VIDEO, ApplicationInfo.CATEGORY_IMAGE, ApplicationInfo.CATEGORY_GAME));
        groups.add(byCategory(ApplicationInfo.CATEGORY_PRODUCTIVITY, ApplicationInfo.CATEGORY_NEWS));
        groups.add(apps(4));
        LinearLayout g = col();
        for (int i = 0; i < 4; i += 2) {
            LinearLayout r = row();
            r.setBaselineAligned(false);
            for (int j = i; j < i + 2; j++) {
                LinearLayout f = col();
                f.setBackground(box(L.card, 24));
                f.setPadding(px(14), px(14), px(14), px(10));
                LinearLayout q = col();
                List<AppInfo> as = groups.get(j);
                for (int m = 0; m < 4; m += 2) {
                    LinearLayout qr = row();
                    for (int n = m; n < m + 2; n++) {
                        FrameLayout cell = new FrameLayout(getContext());
                        if (n < as.size()) cell.addView(icon(as.get(n), 56, 0.62f, box(sw(j), 14), true, on(sw(j))), new FrameLayout.LayoutParams(px(56), px(56), Gravity.CENTER));
                        qr.addView(cell, new LinearLayout.LayoutParams(0, px(62), 1));
                    }
                    q.addView(qr, lp(-1, -2));
                }
                f.addView(q);
                TextView n = t(names[j], 13, on(L.card), tf("sans-serif-medium", Typeface.NORMAL));
                n.setGravity(Gravity.CENTER);
                f.addView(n, lpm(-1, -2, 6));
                LinearLayout.LayoutParams fl = lpw(1);
                if (j == i) fl.rightMargin = px(14);
                r.addView(f, fl);
            }
            g.addView(r, lpm(-1, -2, 14));
        }
        c.addView(g, lpm(-1, -2, 4));
        addView(c, new FrameLayout.LayoutParams(-1, -1));
    }

    private char railLetter;

    private void rail() {
        final List<AppInfo> all = new ArrayList<>(AppRepository.get(getContext()).all());
        if (railLetter == 0) { List<AppInfo> f = apps(1); railLetter = f.isEmpty() || f.get(0).label.isEmpty() ? 'A' : Character.toUpperCase(f.get(0).label.charAt(0)); }
        LinearLayout c = col();
        c.setPadding(px(22), px(20), px(48), px(30));
        c.addView(t(String.valueOf(railLetter), 150, L.accent, d(tf("sans-serif", Typeface.BOLD))));
        LinearLayout list = col();
        int shown = 0;
        for (AppInfo a : all) {
            if (a.label == null || a.label.isEmpty() || Character.toUpperCase(a.label.charAt(0)) != railLetter || hidden().contains(a.key)) continue;
            LinearLayout r = row();
            r.setPadding(0, px(10), 0, px(10));
            ImageView iv = new ImageView(getContext());
            iv.setImageDrawable(mono(a, L.accent));
            r.addView(iv, lp(px(28), px(28)));
            TextView n = t(a.label, 22, L.ink, null);
            n.setPadding(px(16), 0, 0, 0);
            n.setSingleLine(true);
            n.setEllipsize(TextUtils.TruncateAt.END);
            r.addView(n, lpw(1));
            tap(r, a);
            list.addView(r);
            if (++shown >= 8) break;
        }
        if (shown == 0) list.addView(t("No apps start with " + railLetter, 16, L.sub, null));
        c.addView(list, lpm(-1, -2, 16));
        c.addView(new View(getContext()), new LinearLayout.LayoutParams(1, 0, 1));
        c.addView(t("Slide along the letters to jump", 14, L.sub, null));
        addView(c, new FrameLayout.LayoutParams(-1, -1));
        final LinearLayout letters = col();
        letters.setGravity(Gravity.CENTER_HORIZONTAL);
        for (char ch = 'A'; ch <= 'Z'; ch++) {
            TextView lt = t(String.valueOf(ch), 12, ch == railLetter ? L.accent : L.sub, tf("sans-serif-medium", Typeface.NORMAL));
            lt.setGravity(Gravity.CENTER);
            letters.addView(lt, new LinearLayout.LayoutParams(-1, 0, 1));
        }
        if (l != null) letters.setOnTouchListener(new OnTouchListener() {
            @Override public boolean onTouch(View v, MotionEvent e) {
                v.getParent().requestDisallowInterceptTouchEvent(true);
                int i = (int) (e.getY() / Math.max(1, v.getHeight()) * 26);
                char ch = (char) ('A' + Math.max(0, Math.min(25, i)));
                if (ch != railLetter) { railLetter = ch; v.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK); build(); }
                return true;
            }
        });
        FrameLayout.LayoutParams ll = new FrameLayout.LayoutParams(px(36), -1, Gravity.END);
        ll.topMargin = px(60);
        ll.bottomMargin = px(80);
        addView(letters, ll);
    }

    private void shapes() {
        LinearLayout c = col();
        c.setPadding(px(22), px(30), px(22), px(22));
        LinearLayout tr = row();
        tr.setGravity(Gravity.BOTTOM);
        tr.addView(clock("HH", 96, L.accent, d(tf("sans-serif", Typeface.BOLD))));
        TextClock mm = clock("mm", 96, L.ink, null);
        mm.setPadding(px(12), 0, 0, 0);
        tr.addView(mm);
        c.addView(tr);
        String ev = nextEvent();
        TextView chip = t(day() + (ev != null ? " · " + ev : " · " + battery() + "%"), 14, on(L.accent2), null);
        chip.setBackground(box(L.accent2, 30));
        chip.setPadding(px(16), px(8), px(16), px(8));
        chip.setSingleLine(true);
        chip.setEllipsize(TextUtils.TruncateAt.END);
        c.addView(chip, lpm(-2, -2, 10));
        List<AppInfo> as = apps(12);
        LinearLayout g = col();
        LinearLayout r = null;
        for (int i = 0; i < as.size(); i++) {
            if (i % 4 == 0) { r = row(); g.addView(r, lpm(-1, -2, i == 0 ? 0 : 18)); }
            GradientDrawable sh = new GradientDrawable();
            sh.setColor(sw(i));
            float big = px(36), small = px(12);
            switch (i % 5) {
                case 0: sh.setCornerRadius(big); break;
                case 1: sh.setCornerRadii(new float[]{big, big, small, small, big, big, small, small}); break;
                case 2: sh.setCornerRadius(px(24)); break;
                case 3: sh.setCornerRadii(new float[]{big, big, big, big, small, small, big, big}); break;
                default: sh.setCornerRadii(new float[]{small, small, big, big, small, small, big, big}); break;
            }
            FrameLayout cell = new FrameLayout(getContext());
            cell.addView(icon(as.get(i), 72, 0.45f, sh, true, on(sw(i))), new FrameLayout.LayoutParams(px(72), px(72), Gravity.CENTER));
            r.addView(cell, lpw(1));
        }
        c.addView(g, lpm(-1, -2, 56));
        addView(c, new FrameLayout.LayoutParams(-1, -1));
    }

    private void neon() {
        LinearLayout c = col();
        c.setPadding(px(24), px(40), px(24), px(24));
        TextClock tc = clock("HH:mm", 76, L.ink, d(tf("sans-serif-condensed", Typeface.BOLD)));
        tc.setShadowLayer(px(16), 0, 0, L.accent);
        c.addView(tc);
        TextView dd = t(day().toUpperCase(Locale.getDefault()) + " · " + battery() + "%", 14, L.accent2, null);
        dd.setLetterSpacing(0.2f);
        c.addView(dd, lpm(-2, -2, 8));
        List<AppInfo> as = apps(9);
        LinearLayout g = col();
        LinearLayout r = null;
        for (int i = 0; i < as.size(); i++) {
            if (i % 3 == 0) { r = row(); g.addView(r, lpm(-1, -2, i == 0 ? 0 : 22)); }
            int glowC = sw(i);
            LinearLayout cell = col();
            cell.setGravity(Gravity.CENTER_HORIZONTAL);
            View ic = icon(as.get(i), 74, 0.42f, stroke(alpha(glowC, 0x14), glowC, 2, 22), true, glowC);
            if (android.os.Build.VERSION.SDK_INT >= 28) { ic.setElevation(px(10)); ic.setOutlineSpotShadowColor(glowC); ic.setOutlineAmbientShadowColor(glowC); }
            cell.addView(ic, lp(px(74), px(74)));
            TextView n = t(as.get(i).label, 12, L.sub, null);
            n.setSingleLine(true);
            n.setEllipsize(TextUtils.TruncateAt.END);
            n.setGravity(Gravity.CENTER);
            cell.addView(n, lpm(-1, -2, 10));
            r.addView(cell, lpw(1));
        }
        c.addView(g, lpm(-1, -2, 56));
        addView(c, new FrameLayout.LayoutParams(-1, -1));
    }

    // ------------------------------------------------------------------ four more layouts (after popular launchers' ideas)

    /** Info list (like AIO-style launchers): everything as lines of text, apps included. */
    private void aio() {
        LinearLayout c = col();
        c.setPadding(px(20), px(20), px(20), px(20));
        LinearLayout tr = row();
        tr.addView(clock("HH:mm", 44, L.ink, d(tf("sans-serif-medium", Typeface.NORMAL))), lpw(1));
        tr.addView(clock("EEE d MMM", 15, L.sub, null));
        c.addView(tr);
        String ev = nextEvent();
        String[] s = song();
        String[][] lines = {{"Battery", battery() + "%"}, {"Next", ev != null ? ev : "—"}, {"Playing", s.length > 0 ? s[0] + " · " + s[1] : "—"}};
        LinearLayout info = col();
        info.setBackground(box(L.card, 18));
        info.setPadding(px(16), px(8), px(16), px(8));
        for (String[] ln : lines) {
            LinearLayout r = row();
            r.setPadding(0, px(8), 0, px(8));
            r.addView(t(ln[0], 14, L.accent, tf("sans-serif-medium", Typeface.NORMAL)), lp(px(80), -2));
            TextView v = t(ln[1], 14, on(L.card), null);
            v.setSingleLine(true);
            v.setEllipsize(TextUtils.TruncateAt.END);
            r.addView(v, lpw(1));
            info.addView(r);
        }
        c.addView(info, lpm(-1, -2, 16));
        c.addView(t("APPS", 12, L.sub, tf("sans-serif-medium", Typeface.NORMAL)), lpm(-2, -2, 20));
        LinearLayout list = col();
        for (AppInfo a : apps(10)) {
            LinearLayout r = row();
            r.setPadding(0, px(8), 0, px(8));
            ImageView iv = new ImageView(getContext());
            iv.setImageDrawable(copy(a.icon));
            r.addView(iv, lp(px(26), px(26)));
            TextView n = t(a.label, 17, L.ink, null);
            n.setPadding(px(14), 0, 0, 0);
            n.setSingleLine(true);
            n.setEllipsize(TextUtils.TruncateAt.END);
            r.addView(n, lpw(1));
            tap(r, a);
            list.addView(r);
        }
        c.addView(list, lpm(-1, -2, 4));
        c.addView(new View(getContext()), new LinearLayout.LayoutParams(1, 0, 1));
        c.addView(searchBar(L.card, on(L.card), "Search", 14), lp(-1, px(50)));
        addView(c, new FrameLayout.LayoutParams(-1, -1));
    }

    /** Dot matrix (in the spirit of transparent-tech phones): widely spaced mono type, outline circles, one red dot. */
    private void dots() {
        Typeface mono = d(tf("monospace", Typeface.BOLD));
        LinearLayout c = col();
        c.setPadding(px(26), px(30), px(26), px(26));
        LinearLayout tr = row();
        TextClock tc = clock("HH:mm", 78, L.ink, mono);
        tc.setLetterSpacing(0.12f);
        tr.addView(tc);
        View dot = new View(getContext());
        dot.setBackground(box(sw(0) == L.ink ? 0xFFD71921 : L.accent, 6));
        LinearLayout.LayoutParams dl = lp(px(12), px(12));
        dl.leftMargin = px(8);
        tr.addView(dot, dl);
        c.addView(tr);
        TextView dd = t(day().toUpperCase(Locale.getDefault()) + "   " + battery() + "%", 13, L.sub, mono);
        dd.setLetterSpacing(0.3f);
        c.addView(dd, lpm(-2, -2, 6));
        c.addView(new View(getContext()), new LinearLayout.LayoutParams(1, 0, 1));
        List<AppInfo> as = apps(12);
        LinearLayout g = col();
        LinearLayout r = null;
        for (int i = 0; i < as.size(); i++) {
            if (i % 4 == 0) { r = row(); g.addView(r, lpm(-1, -2, i == 0 ? 0 : 20)); }
            FrameLayout cell = new FrameLayout(getContext());
            cell.addView(icon(as.get(i), 64, 0.42f, stroke(0, alpha(L.ink, 0x55), 1.5f, 32), true, L.ink), new FrameLayout.LayoutParams(px(64), px(64), Gravity.CENTER));
            r.addView(cell, lpw(1));
        }
        c.addView(g, lp(-1, -2));
        TextView se = t("SEARCH", 13, L.ink, mono);
        se.setLetterSpacing(0.4f);
        se.setGravity(Gravity.CENTER);
        se.setBackground(stroke(0, alpha(L.ink, 0x55), 1.5f, 30));
        se.setPadding(0, px(14), 0, px(14));
        action(se, "search");
        c.addView(se, lpm(-1, -2, 28));
        addView(c, new FrameLayout.LayoutParams(-1, -1));
    }

    /** Start menu (desktop style): a centred panel with a search box, pinned apps and recently added ones. */
    private void start() {
        LinearLayout c = col();
        c.setPadding(px(16), px(24), px(16), px(16));
        LinearLayout tr = col();
        tr.setGravity(Gravity.CENTER_HORIZONTAL);
        tr.addView(clock("HH:mm", 64, L.ink, d(tf("sans-serif-light", Typeface.NORMAL))));
        tr.addView(clock("EEEE, d MMMM", 15, L.sub, null), lpm(-2, -2, 6));
        c.addView(tr, lp(-1, -2));
        c.addView(new View(getContext()), new LinearLayout.LayoutParams(1, 0, 1));
        LinearLayout panel = col();
        panel.setBackground(box(L.card, 24));
        panel.setPadding(px(18), px(18), px(18), px(18));
        panel.setElevation(px(6));
        panel.addView(searchBar(L.bg == 0 ? alpha(on(L.card), 0x14) : L.bg, L.sub, "Type here to search", 22), lp(-1, px(46)));
        panel.addView(t("Pinned", 14, on(L.card), tf("sans-serif-medium", Typeface.NORMAL)), lpm(-2, -2, 16));
        List<AppInfo> pins = apps(12);
        LinearLayout g = col();
        LinearLayout r = null;
        for (int i = 0; i < pins.size(); i++) {
            if (i % 4 == 0) { r = row(); g.addView(r, lpm(-1, -2, i == 0 ? 0 : 12)); }
            LinearLayout cell = col();
            cell.setGravity(Gravity.CENTER_HORIZONTAL);
            cell.addView(icon(pins.get(i), 40, 1f, null, false, 0), lp(px(40), px(40)));
            TextView n = t(pins.get(i).label, 11, on(L.card), null);
            n.setSingleLine(true);
            n.setEllipsize(TextUtils.TruncateAt.END);
            n.setGravity(Gravity.CENTER);
            cell.addView(n, lpm(-1, -2, 6));
            r.addView(cell, lpw(1));
        }
        panel.addView(g, lpm(-1, -2, 10));
        panel.addView(t("Recently added", 14, on(L.card), tf("sans-serif-medium", Typeface.NORMAL)), lpm(-2, -2, 16));
        for (AppInfo a : stackApps(2).subList(0, Math.min(2, stackApps(2).size()))) {
            LinearLayout rr = row();
            rr.setPadding(0, px(8), 0, px(4));
            ImageView iv = new ImageView(getContext());
            iv.setImageDrawable(copy(a.icon));
            rr.addView(iv, lp(px(30), px(30)));
            TextView n = t(a.label, 14, on(L.card), null);
            n.setPadding(px(12), 0, 0, 0);
            rr.addView(n, lpw(1));
            tap(rr, a);
            panel.addView(rr);
        }
        c.addView(panel, lp(-1, -2));
        addView(c, new FrameLayout.LayoutParams(-1, -1));
    }

    /** Widget column (search-first launchers): cards for time, agenda, music and favourites, search at the bottom. */
    private void widgets() {
        LinearLayout c = col();
        c.setPadding(px(16), px(16), px(16), px(16));
        LinearLayout t1 = col();
        t1.setBackground(box(L.card, 24));
        t1.setPadding(px(20), px(18), px(20), px(18));
        t1.addView(clock("HH:mm", 52, on(L.card), d(tf("sans-serif-medium", Typeface.NORMAL))));
        t1.addView(clock("EEEE, d MMMM", 14, alpha(on(L.card), 0xAA), null), lpm(-2, -2, 4));
        c.addView(t1, lp(-1, -2));
        String ev = nextEvent();
        LinearLayout t2 = col();
        t2.setBackground(box(L.card, 24));
        t2.setPadding(px(20), px(16), px(20), px(16));
        t2.addView(t("Agenda", 13, L.accent, tf("sans-serif-medium", Typeface.NORMAL)));
        t2.addView(t(ev != null ? ev : "No events in the next day", 16, on(L.card), null), lpm(-2, -2, 6));
        c.addView(t2, lpm(-1, -2, 12));
        String[] s = song();
        LinearLayout t3 = row();
        t3.setBackground(box(L.card, 24));
        t3.setPadding(px(20), px(16), px(16), px(16));
        LinearLayout mt = col();
        mt.addView(t("Music", 13, L.accent, tf("sans-serif-medium", Typeface.NORMAL)));
        TextView sn = t(s.length > 0 ? s[0] : "Nothing playing", 16, on(L.card), null);
        sn.setSingleLine(true);
        sn.setEllipsize(TextUtils.TruncateAt.END);
        mt.addView(sn, lpm(-1, -2, 6));
        t3.addView(mt, lpw(1));
        if (s.length > 0) t3.addView(transport(on(L.card)));
        c.addView(t3, lpm(-1, -2, 12));
        LinearLayout favs = row();
        favs.setBackground(box(L.card, 24));
        favs.setPadding(px(10), px(14), px(10), px(14));
        for (AppInfo a : apps(5)) {
            FrameLayout cell = new FrameLayout(getContext());
            cell.addView(icon(a, 48, 0.95f, null, false, 0), new FrameLayout.LayoutParams(px(48), px(48), Gravity.CENTER));
            favs.addView(cell, lpw(1));
        }
        c.addView(favs, lpm(-1, -2, 12));
        c.addView(new View(getContext()), new LinearLayout.LayoutParams(1, 0, 1));
        c.addView(searchBar(L.accent, on(L.accent), "Search everything", 28), lp(-1, px(56)));
        addView(c, new FrameLayout.LayoutParams(-1, -1));
    }

    // listeners made in static methods, so they hold no reference to the page
    private static Comparator<AppInfo> byUsage(final AppRepository r) {
        return new Comparator<AppInfo>() { @Override public int compare(AppInfo a, AppInfo b) { return Integer.compare(r.usage(b.key), r.usage(a.key)); } };
    }
    private static OnClickListener playPause(final MediaController mc, final boolean playing) {
        return new OnClickListener() { @Override public void onClick(View v) { if (playing) mc.getTransportControls().pause(); else mc.getTransportControls().play(); } };
    }
    private static OnClickListener next(final MediaController mc) {
        return new OnClickListener() { @Override public void onClick(View v) { mc.getTransportControls().skipToNext(); } };
    }
    private static OnTouchListener holdParent() {
        return new OnTouchListener() {
            @Override public boolean onTouch(View v, MotionEvent e) { if (e.getActionMasked() == MotionEvent.ACTION_DOWN) v.getParent().requestDisallowInterceptTouchEvent(true); return false; }
        };
    }
    private static OnClickListener cycler(final int[] at, final List<String[]> info, final TextView lab, final TextView val) {
        return new OnClickListener() {
            @Override public void onClick(View v) {
                at[0] = (at[0] + 1) % info.size();
                lab.setText(info.get(at[0])[0] + " · " + (at[0] + 1) + " of " + info.size());
                val.setText(info.get(at[0])[1]);
            }
        };
    }
}
