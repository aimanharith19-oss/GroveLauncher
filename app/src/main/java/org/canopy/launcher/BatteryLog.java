/*
 * Copyright 2026 The Canopy Launcher authors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package org.canopy.launcher;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Process;
import android.os.SystemClock;

/**
 * Where Canopy's battery goes: processor time on screen and in the background, and what woke it up while
 * you were in other apps. Shown in Settings > Battery use, so the real cause can be found and fixed.
 * Costs nothing measurable: a few counters and two clock reads when you leave or return to the home screen.
 */
final class BatteryLog {
    private BatteryLog() { }

    static final int NOTIFICATION = 0, MUSIC = 1, WIDGET = 2, NOTES = 3;
    private static final String[] NAMES = {"notifications handled", "music player changes", "widget updates", "note changes from Scrigno"};
    private static final long[] bg = new long[NAMES.length];
    private static long fgCpu, bgCpu, fgWall, bgWall, webBgMs, since;
    private static long markCpu = -1, markWall, webMark = -1;
    private static boolean onScreen, loaded;
    static final int HOME = 0, FEED = 1, WEB = 2, DRAWER = 3;
    private static final String[] PLACES = {"home screen", "feed cards", "a website in the feed", "app drawer / folder"};
    private static final long[] plCpu = new long[4], plWall = new long[4], plFrames = new long[4];
    private static int place;

    /** Which part is on screen: processor time and drawn frames are added up for each. */
    static synchronized void place(int p) {
        if (p == place) return;
        settle();
        place = p;
    }

    /** One frame of the launcher window was drawn (main thread only). */
    static android.view.ViewTreeObserver.OnDrawListener counter() {
        return new android.view.ViewTreeObserver.OnDrawListener() { @Override public void onDraw() { FRAMES.incrementAndGet(); } };
    }
    private static final java.util.concurrent.atomic.AtomicLong FRAMES = new java.util.concurrent.atomic.AtomicLong();

    private static void settle() {
        long cpu = Process.getElapsedCpuTime(), wall = SystemClock.elapsedRealtime(), fr = FRAMES.getAndSet(0);
        if (markCpu >= 0) {
            if (onScreen) {
                fgCpu += cpu - markCpu; fgWall += wall - markWall;
                plCpu[place] += cpu - markCpu; plWall[place] += wall - markWall; plFrames[place] += fr;
            } else { bgCpu += cpu - markCpu; bgWall += wall - markWall; }
        }
        markCpu = cpu;
        markWall = wall;
    }

    /** Something woke Canopy; counted only while it's not on screen. */
    static synchronized void count(int what) { if (!onScreen) bg[what]++; }

    static synchronized void screen(Context c, boolean on) {
        load(c);
        settle();
        onScreen = on;
        if (!on) save(c);
    }

    /** Web tabs' scripts running (true) or frozen (false) while Canopy is off screen. */
    static synchronized void webAwake(boolean awake) {
        long now = SystemClock.elapsedRealtime();
        if (awake && webMark < 0) webMark = now;
        else if (!awake && webMark >= 0) { webBgMs += now - webMark; webMark = -1; }
    }

    static synchronized void reset(Context c) {
        for (long[] a : new long[][]{bg, plCpu, plWall, plFrames}) java.util.Arrays.fill(a, 0);
        fgCpu = bgCpu = fgWall = bgWall = webBgMs = 0;
        since = System.currentTimeMillis();
        markCpu = Process.getElapsedCpuTime();
        markWall = SystemClock.elapsedRealtime();
        if (webMark >= 0) webMark = markWall;
        save(c);
    }

    private static long ver;
    private static void load(Context c) {
        if (loaded) return;
        loaded = true;
        SharedPreferences sp = Prefs.sp(c);
        // each version is measured from zero: old numbers hid whether a fix worked
        try {
            ver = c.getPackageManager().getPackageInfo(c.getPackageName(), 0).getLongVersionCode();
        } catch (android.content.pm.PackageManager.NameNotFoundException e) { CrashLog.quiet(e); }
        if (Prefs.getLong(sp, "bat_ver", -1) != ver) { since = System.currentTimeMillis(); return; }
        for (int i = 0; i < 4; i++) {
            plCpu[i] = Prefs.getLong(sp, "bat_pc" + i, 0); plWall[i] = Prefs.getLong(sp, "bat_pw" + i, 0); plFrames[i] = Prefs.getLong(sp, "bat_pf" + i, 0);
        }
        since = Prefs.getLong(sp, "bat_since", System.currentTimeMillis());
        fgCpu = Prefs.getLong(sp, "bat_fg_cpu", 0); bgCpu = Prefs.getLong(sp, "bat_bg_cpu", 0);
        fgWall = Prefs.getLong(sp, "bat_fg_wall", 0); bgWall = Prefs.getLong(sp, "bat_bg_wall", 0);
        webBgMs = Prefs.getLong(sp, "bat_web", 0);
        for (int i = 0; i < bg.length; i++) bg[i] = Prefs.getLong(sp, "bat_n" + i, 0);
    }

    private static void save(Context c) {
        SharedPreferences.Editor e = Prefs.sp(c).edit();
        for (int i = 0; i < 4; i++) e.putLong("bat_pc" + i, plCpu[i]).putLong("bat_pw" + i, plWall[i]).putLong("bat_pf" + i, plFrames[i]);
        e.putLong("bat_ver", ver).putLong("bat_since", since).putLong("bat_fg_cpu", fgCpu).putLong("bat_bg_cpu", bgCpu)
                .putLong("bat_fg_wall", fgWall).putLong("bat_bg_wall", bgWall).putLong("bat_web", webBgMs);
        for (int i = 0; i < bg.length; i++) e.putLong("bat_n" + i, bg[i]);
        e.apply();
    }

    private static String dur(long ms) {
        long m = ms / 60000;
        if (m < 1) return (ms / 1000) + " s";
        if (m < 60) return m + " min";
        return (m / 60) + " h " + (m % 60) + " min";
    }

    /** Which part of Canopy used the processor, from Android's own count for each thread. */
    private static String threads() {
        java.util.List<long[]> t = new java.util.ArrayList<>();
        java.util.List<String> names = new java.util.ArrayList<>();
        java.io.File[] dirs = new java.io.File("/proc/self/task").listFiles();
        if (dirs != null) for (java.io.File d : dirs) {
            try (java.io.BufferedReader r = new java.io.BufferedReader(new java.io.InputStreamReader(new java.io.FileInputStream(new java.io.File(d, "stat")), "UTF-8"))) {
                String l = r.readLine();
                if (l == null) continue;
                int p = l.lastIndexOf(')');
                String[] f = l.substring(p + 2).split(" ");
                t.add(new long[]{Long.parseLong(f[11]) + Long.parseLong(f[12]), names.size()});
                names.add(l.substring(l.indexOf('(') + 1, p));
            } catch (java.io.IOException | RuntimeException e) { CrashLog.quiet(e); } // a thread that just ended
        }
        java.util.Collections.sort(t, new java.util.Comparator<long[]>() { @Override public int compare(long[] x, long[] y) { return Long.compare(y[0], x[0]); } });
        long hz = android.system.Os.sysconf(android.system.OsConstants._SC_CLK_TCK);
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < Math.min(6, t.size()); i++) b.append("\u2022 ").append(names.get((int) t.get(i)[1])).append(' ').append(dur(t.get(i)[0] * 1000 / Math.max(1, hz))).append('\n');
        return b.toString();
    }

    static synchronized String report(Context c) {
        load(c);
        screen(c, onScreen); // bring the totals up to now
        long web = webBgMs + (webMark >= 0 ? SystemClock.elapsedRealtime() - webMark : 0);
        StringBuilder b = new StringBuilder();
        b.append("Since ").append(android.text.format.DateUtils.getRelativeTimeSpanString(since)).append(":\n\n");
        b.append("On screen ").append(dur(fgWall)).append(" — processor ").append(dur(fgCpu)).append('\n');
        for (int i = 0; i < 4; i++) if (plWall[i] > 0) b.append("\u2022 ").append(PLACES[i]).append(": ").append(dur(plWall[i])).append(", processor ").append(dur(plCpu[i]))
                .append(" (").append(plCpu[i] * 100 / plWall[i]).append("%), ").append(plFrames[i] * 1000 / plWall[i]).append(" frames a second\n");
        b.append("In the background ").append(dur(bgWall)).append(" — processor ").append(dur(bgCpu)).append("\n\n");
        b.append("While you were in other apps:\n");
        for (int i = 0; i < NAMES.length; i++) b.append("• ").append(bg[i]).append(' ').append(NAMES[i]).append('\n');
        b.append("• web tabs awake ").append(dur(web)).append("\n\n");
        b.append("Web tabs while away: ").append("always".equals(FeedWeb.bgMode(c)) ? "always running" : "close".equals(FeedWeb.bgMode(c)) ? "closed, except playing sound" : FeedWeb.background(c) ? "frozen, except playing sound" : "always frozen").append('\n');
        b.append("Keep Canopy running: ").append(KeepAliveService.enabled(c) ? "on" : "off").append("\n\n");
        b.append("Busiest threads since Canopy started (").append(dur(SystemClock.elapsedRealtime() - Process.getStartElapsedRealtime())).append(" ago):\n").append(threads()).append('\n');
        // a plain reading of the numbers
        double bgShare = bgWall > 0 ? bgCpu * 100.0 / bgWall : 0;
        if (bgShare < 0.5) b.append("Background use is tiny (under 0.5% of the time). Most of what Android shows for Canopy is the time the home screen itself is on screen.");
        else if (web > bgCpu * 2) b.append("Web tabs kept running in the background are the main cost: set Settings > Feed browser > Web tabs when you leave to “Close pages, keep their icons”.");
        else b.append(String.format(java.util.Locale.US, "Canopy kept the processor busy %.1f%% of the background time. Tap “Share” and send this to Claude to find the cause.", bgShare));
        return b.toString();
    }
}
