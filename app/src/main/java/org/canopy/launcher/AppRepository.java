/*
 * Copyright 2026 The Canopy Launcher authors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package org.canopy.launcher;

import android.app.ActivityOptions;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.LauncherActivityInfo;
import android.content.pm.LauncherApps;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.os.Process;
import android.os.UserHandle;
import android.os.UserManager;
import android.view.View;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Keeps the list of installed, launchable apps (including work profile apps) up to date.
 * Launch counts are stored locally only, to power "Most used" sorting and the Glance page.
 */
public final class AppRepository {
    public interface Listener { void onAppsChanged(); }

    private static AppRepository sInstance;

    private final Context ctx;
    private final LauncherApps la;
    private final UserManager um;
    private final SharedPreferences usage;
    private volatile List<AppInfo> apps = new ArrayList<>();
    private volatile Map<String, AppInfo> byKey = new HashMap<>();
    private final List<Listener> listeners = new ArrayList<>();
    private boolean loaded;
    private int generation;

    private final Runnable reloadRunnable = new Runnable() {
        @Override public void run() { reloadWaiting = false; reload(); }
    };

    static synchronized AppRepository get(Context c) {
        if (sInstance == null) sInstance = new AppRepository(c.getApplicationContext());
        return sInstance;
    }

    private AppRepository(Context c) {
        ctx = c;
        la = (LauncherApps) c.getSystemService(Context.LAUNCHER_APPS_SERVICE);
        um = (UserManager) c.getSystemService(Context.USER_SERVICE);
        usage = c.getSharedPreferences("usage", Context.MODE_PRIVATE);
        la.registerCallback(new LauncherApps.Callback() {
            @Override public void onPackageRemoved(String p, UserHandle u) { schedule(); }
            @Override public void onPackageAdded(String p, UserHandle u) { schedule(); }
            @Override public void onPackageChanged(String p, UserHandle u) { schedule(); }
            @Override public void onPackagesAvailable(String[] p, UserHandle u, boolean r) { schedule(); }
            @Override public void onPackagesUnavailable(String[] p, UserHandle u, boolean r) { schedule(); }
        }, App.MAIN);
    }

    private void schedule() {
        App.MAIN.removeCallbacks(reloadRunnable);
        reloadWaiting = true;
        // while you're away, a night of app updates reads the app list once, not once per app
        App.MAIN.postDelayed(reloadRunnable, LagMonitor.foreground ? 350 : 60_000);
    }

    private boolean reloadWaiting;
    /** The home screen is back: a change that was waiting is read now. */
    void home() {
        if (!reloadWaiting) return;
        App.MAIN.removeCallbacks(reloadRunnable);
        App.MAIN.postDelayed(reloadRunnable, 350);
    }

    public LauncherApps launcherApps() { return la; }
    public boolean isLoaded() { return loaded; }
    List<AppInfo> all() { return apps; }

    public void addListener(Listener l) { if (!listeners.contains(l)) listeners.add(l); }
    public void removeListener(Listener l) { listeners.remove(l); }

    public void reload() {
        final int gen = ++generation;
        App.IO.execute(new Runnable() {
            @Override public void run() {
                final List<AppInfo> list = build();
                final Map<String, AppInfo> map = new HashMap<>();
                for (AppInfo a : list) map.put(a.key, a);
                App.MAIN.post(new Runnable() {
                    @Override public void run() {
                        if (gen != generation) return;
                        apps = list;
                        byKey = map;
                        loaded = true;
                        for (Listener l : new ArrayList<>(listeners)) l.onAppsChanged();
                    }
                });
            }
        });
    }

    private List<AppInfo> build() {
        IconPackManager.IconPack pack = IconPackManager.load(ctx, Prefs.iconPack(ctx));
        String shape = Prefs.iconShape(ctx);
        boolean wrap = Prefs.wrapLegacy(ctx);
        int density = ctx.getResources().getDisplayMetrics().densityDpi;
        List<AppInfo> out = new ArrayList<>();
        for (UserHandle u : um.getUserProfiles()) {
            long serial = um.getSerialNumberForUser(u);
            List<LauncherActivityInfo> list;
            try {
                list = la.getActivityList(null, u);
            } catch (Exception e) {
                continue;
            }
            boolean mainUser = u.equals(Process.myUserHandle());
            for (LauncherActivityInfo info : list) {
                AppInfo a = new AppInfo(info.getComponentName(), u, serial);
                a.label = String.valueOf(info.getLabel());
                a.installTime = info.getFirstInstallTime();
                a.work = !mainUser;
                Drawable d = null;
                if (pack != null && mainUser) d = pack.iconFor(info.getComponentName());
                if (d == null) {
                    try { d = info.getBadgedIcon(density); } catch (Exception e) { d = ctx.getPackageManager().getDefaultActivityIcon(); }
                    if (pack != null && mainUser && pack.themesUnmatched()) {
                        try { d = pack.themeFallback(d, a.key, ctx.getResources()); } catch (Throwable ignored) { CrashLog.quiet(ignored); }
                    } else if (mainUser) {
                        try { d = IconShapes.apply(d, shape, wrap, ctx.getResources()); } catch (Throwable ignored) { CrashLog.quiet(ignored); }
                    }
                }
                Drawable custom = IconEditor.icon(ctx, a.key);
                if (custom != null) d = custom;
                String customLabel = IconEditor.label(ctx, a.key);
                if (customLabel != null) a.label = customLabel;
                a.icon = d;
                out.add(a);
            }
        }
        final Collator col = Collator.getInstance();
        col.setStrength(Collator.PRIMARY);
        Collections.sort(out, detached1(col));
        return out;
    }

    /**
     * An app's icon or name was edited: show it at once (drawer, home screen, folders, dock), without waiting
     * for every icon to be rebuilt. A custom icon/name is applied straight away; a reset is filled in by the
     * background reload that follows.
     */
    public void applyEdit(String key) {
        AppInfo a = byKey.get(key);
        if (a != null) {
            Drawable custom = IconEditor.icon(ctx, key);
            if (custom != null) a.icon = custom;
            String customLabel = IconEditor.label(ctx, key);
            if (customLabel != null) a.label = customLabel;
            for (Listener l : new ArrayList<>(listeners)) l.onAppsChanged();
        }
        reload();
    }

    public AppInfo find(String flatComponent, long serial) {
        if (flatComponent == null) return null;
        return byKey.get(AppInfo.keyOf(flatComponent, serial));
    }

    public AppInfo findByPackage(String pkg) {
        if (pkg == null) return null;
        long me = mySerial();
        for (AppInfo a : apps) if (a.pkg().equals(pkg) && a.serial == me) return a;
        return null;
    }

    public boolean hasWorkProfile() {
        for (AppInfo a : apps) if (a.work) return true;
        return false;
    }

    public long mySerial() { return um.getSerialNumberForUser(Process.myUserHandle()); }

    public UserHandle userFor(long serial) {
        UserHandle u = um.getUserForSerialNumber(serial);
        return u != null ? u : Process.myUserHandle();
    }

    public List<AppInfo> visible() {
        Set<String> hidden = Prefs.hidden(ctx);
        List<AppInfo> out = new ArrayList<>();
        for (AppInfo a : apps) if (!hidden.contains(a.key)) out.add(a);
        return out;
    }

    public List<AppInfo> topUsed(int n) {
        List<AppInfo> list = visible();
        final Map<String, Integer> counts = new HashMap<>();
        for (AppInfo a : list) counts.put(a.key, usage.getInt(a.key, 0));
        Collections.sort(list, detached2(counts));
        List<AppInfo> out = new ArrayList<>();
        for (AppInfo a : list) {
            if (out.size() >= n || counts.get(a.key) == 0) break;
            out.add(a);
        }
        return out;
    }

    public int usage(String key) { return usage.getInt(key, 0); }

    /**
     * The icon itself shows the chosen app-open animation too. Newer Android versions often replace the
     * window animation a launcher asks for with their own, so this makes the setting visible everywhere.
     */
    private void launchEffect(final View v, String style) {
        if ("system".equals(style)) return;
        final String st = style;
        // start right after the icon's press effect, so you see both
        App.MAIN.postDelayed(new Runnable() { @Override public void run() { launchEffectNow(v, st); } }, 90);
    }

    /** The window animation for an app-open style (0 = none of Canopy's). */
    static int openAnim(String style) {
        switch (style) {
            case "slide_up": return R.anim.open_slide_up;
            case "slide_down": return R.anim.open_slide_down;
            case "slide_right": return R.anim.open_slide_right;
            case "zoom": return R.anim.open_zoom;
            case "zoom_out": return R.anim.open_zoom_out;
            case "pop": return R.anim.open_pop;
            case "bounce": return R.anim.open_bounce;
            case "spin": return R.anim.open_spin;
            case "swing": return R.anim.open_swing;
            case "grow": return R.anim.open_grow;
            case "blinds": return R.anim.open_blinds;
            case "stretch": return R.anim.open_stretch;
            case "corner": return R.anim.open_corner;
            default: return 0;
        }
    }

    private void launchEffectNow(final View v, String style) {
        v.animate().cancel();
        long d = Anim.dur(ctx, 200);
        int dp = Ui.dp(ctx, 28);
        switch (style) {
            case "scale": case "zoom": v.animate().scaleX(1.35f).scaleY(1.35f).alpha(0f).setDuration(d).start(); break;
            case "reveal": case "zoom_out": v.animate().scaleX(0.7f).scaleY(0.7f).alpha(0f).setDuration(d).start(); break;
            case "fade": case "blinds": v.animate().alpha(0f).setDuration(d).start(); break;
            case "slide": case "slide_up": case "grow": v.animate().translationY(-dp).alpha(0f).setDuration(d).start(); break;
            case "slide_down": case "bounce": v.animate().translationY(dp).alpha(0f).setDuration(d).start(); break;
            case "slide_right": v.animate().translationX(-dp).alpha(0f).setDuration(d).start(); break;
            case "pop": v.animate().scaleX(1.6f).scaleY(1.6f).alpha(0f).setDuration(d).start(); break;
            case "spin": v.animate().rotation(180f).scaleX(0.5f).scaleY(0.5f).alpha(0f).setDuration(d).start(); break;
            case "swing": v.animate().rotation(-30f).alpha(0f).setDuration(d).start(); break;
            case "stretch": v.animate().scaleX(1.6f).scaleY(0.6f).alpha(0f).setDuration(d).start(); break;
            case "corner": v.animate().translationX(dp).translationY(dp).scaleX(0.5f).scaleY(0.5f).alpha(0f).setDuration(d).start(); break;
            default: return;
        }
        // put the icon back once the app has opened
        App.MAIN.postDelayed(detached3(v), 650);
    }

    /** True while the launcher shares the screen with another app: apps then open in its half. */
    volatile boolean adjacent;

    /** Start an app next to the current one (split screen). False if it couldn't be done that way. */
    public boolean launchAdjacent(AppInfo a) {
        if (a.user != null && !a.user.equals(android.os.Process.myUserHandle())) return false; // work apps: normal launch
        try {
            android.content.Intent i = new android.content.Intent(android.content.Intent.ACTION_MAIN)
                    .addCategory(android.content.Intent.CATEGORY_LAUNCHER).setComponent(a.component)
                    .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK | android.content.Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT
                            | android.content.Intent.FLAG_ACTIVITY_MULTIPLE_TASK);
            ctx.startActivity(i);
            usage.edit().putInt(a.key, usage.getInt(a.key, 0) + 1).apply();
            return true;
        } catch (RuntimeException e) { return false; }
    }

    public void launch(AppInfo a, View from) {
        if (adjacent && launchAdjacent(a)) return;
        usage.edit().putInt(a.key, usage.getInt(a.key, 0) + 1).apply();
        Rect bounds = null;
        Bundle opts = null;
        if (from != null && from.isAttachedToWindow()) {
            int[] loc = new int[2];
            from.getLocationOnScreen(loc);
            bounds = new Rect(loc[0], loc[1], loc[0] + from.getWidth(), loc[1] + from.getHeight());
            // App-open animation (Settings > Appearance > App opening): the phone's own, or one of Canopy's
            String open = Prefs.sp(ctx).getString("open_anim", "system");
            if ("auto".equals(open)) open = Anim.fluid(ctx) ? "scale" : Anim.minimal(ctx) ? "fade" : "reveal";
            switch (open) {
                case "scale": opts = ActivityOptions.makeScaleUpAnimation(from, 0, 0, from.getWidth(), from.getHeight()).toBundle(); break;
                case "reveal": opts = ActivityOptions.makeClipRevealAnimation(from, 0, 0, from.getWidth(), from.getHeight()).toBundle(); break;
                case "fade": opts = ActivityOptions.makeCustomAnimation(ctx, android.R.anim.fade_in, android.R.anim.fade_out).toBundle(); break;
                case "slide": opts = ActivityOptions.makeCustomAnimation(ctx, android.R.anim.slide_in_left, android.R.anim.fade_out).toBundle(); break;
                case "system": opts = null; break;
                default: {
                    int in = openAnim(open);
                    opts = in == 0 ? null : ActivityOptions.makeCustomAnimation(ctx, in, R.anim.open_exit).toBundle();
                    break;
                }
            }
            launchEffect(from, open);
        }
        try {
            la.startMainActivity(a.component, a.user, bounds, opts);
        } catch (Exception e) {
            Ui.toast(ctx, "Can't open " + a.label);
        }
    }

    /** Made in a static method so it holds no reference to the outer object. */
    private static Comparator<AppInfo> detached1(final Collator col) {
        return new Comparator<AppInfo>() {
            @Override public int compare(AppInfo x, AppInfo y) { return col.compare(x.label, y.label); }
        };
    }

    /** Made in a static method so it holds no reference to the outer object. */
    private static Comparator<AppInfo> detached2(final Map<String, Integer> counts) {
        return new Comparator<AppInfo>() {
            @Override public int compare(AppInfo x, AppInfo y) { return counts.get(y.key) - counts.get(x.key); }
        };
    }

    /** Made in a static method so it holds no reference to the outer object. */
    private static Runnable detached3(final View v) {
        return new Runnable() {
            @Override public void run() {
                v.animate().cancel();
                v.setScaleX(1f); v.setScaleY(1f); v.setAlpha(1f); v.setTranslationY(0f); v.setTranslationX(0f); v.setRotation(0f);
            }
        };
    }
}
