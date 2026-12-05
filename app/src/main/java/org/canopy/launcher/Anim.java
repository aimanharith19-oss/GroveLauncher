/*
 * Copyright 2026 The Canopy Launcher authors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package org.canopy.launcher;

import android.animation.TimeInterpolator;
import android.content.Context;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.Interpolator;

/**
 * Liquid Glass motion: everything moves on one spring (quick start, a small natural overshoot, then settles),
 * like iPhone. "Reduce motion" (Settings) turns it into short fades.
 */
public final class Anim {
    private Anim() {}

    /** "glass" or "minimal" (Reduce motion). */
    public static String style(Context c) { return Prefs.sp(c).getBoolean("reduce_motion", false) ? "minimal" : "glass"; }
    public static boolean minimal(Context c) { return Prefs.sp(c).getBoolean("reduce_motion", false); }
    /** Spring motion is on (not Reduce motion). */
    public static boolean fluid(Context c) { return !minimal(c); }

    /** A damped spring: quick start, slight overshoot (about 5%), settles. */
    public static final class Spring implements Interpolator {
        private final float damping, freq;
        public Spring(float damping, float freq) { this.damping = damping; this.freq = freq; }
        @Override public float getInterpolation(float t) {
            if (t >= 1f) return 1f;
            return (float) (1 - Math.exp(-damping * t) * Math.cos(freq * t));
        }
    }

    /** The one spring everything uses. */
    public static final Interpolator SPRING = new Spring(6.8f, 7.6f);
    /** A softer spring with no visible bounce, for big surfaces (drawer, pages). */
    public static final Interpolator SOFT = new Spring(8.5f, 5.2f);

    /** Scales a base duration by the user's speed setting (100% = normal). */
    public static long dur(Context c, long base) {
        int speed = Math.max(25, Prefs.sp(c).getInt("anim_speed", 100));
        if (minimal(c)) base = base / 2;
        return Math.max(1, base * 100 / speed);
    }

    public static Interpolator open(Context c) { return minimal(c) ? new DecelerateInterpolator(1f) : SOFT; }
    public static Interpolator gentle(Context c) { return minimal(c) ? new DecelerateInterpolator(1f) : SPRING; }
    public static TimeInterpolator close(Context c) { return minimal(c) ? new DecelerateInterpolator(1f) : SOFT; }

    /** Pops out of where you touched: from 82% with a spring (menus, folders, cards). */
    public static void popIn(View v) {
        Context c = v.getContext();
        if (minimal(c)) { v.setAlpha(0f); v.animate().alpha(1f).setDuration(dur(c, 120)).start(); return; }
        v.setScaleX(0.82f);
        v.setScaleY(0.82f);
        v.setAlpha(0f);
        v.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(dur(c, 460)).setInterpolator(SPRING).start();
    }

    /** Items float up into place one after another (drawer, feed). */
    public static void stagger(View v, int index) {
        Context c = v.getContext();
        if (minimal(c)) return;
        v.setAlpha(0f);
        v.setTranslationY(Ui.dp(c, 18));
        v.animate().alpha(1f).translationY(0).setStartDelay(Math.min(index, 14) * dur(c, 12))
                .setDuration(dur(c, 520)).setInterpolator(SPRING).start();
    }

    public static boolean haptics(Context c) { return Prefs.sp(c).getBoolean("haptics", true); }

    /** How long to hold before an icon or widget lifts: quicker than the system default (often 500 ms), so moving things feels immediate. */
    public static int longPress() { return Math.max(180, Math.min(280, android.view.ViewConfiguration.getLongPressTimeout())); }
}
