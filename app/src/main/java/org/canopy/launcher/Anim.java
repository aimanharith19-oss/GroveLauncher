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
 * Material 3 Expressive motion: physical springs (spatial springs overshoot a little; effects don't). "Reduce motion" (Settings) turns it into short fades.
 */
public final class Anim {
    private Anim() {}

    /** "expressive" or "minimal" (Reduce motion). */
    public static String style(Context c) { return Prefs.sp(c).getBoolean("reduce_motion", false) ? "minimal" : "expressive"; }
    public static boolean minimal(Context c) { return Prefs.sp(c).getBoolean("reduce_motion", false); }
    /** Spring motion is on (not Reduce motion). */
    public static boolean fluid(Context c) { return !minimal(c); }

    /**
     * A physical spring (Material 3 Expressive motion): damping ratio and stiffness as in M3's motion scheme,
     * mapped onto the animation's duration (seconds). Under-damped springs overshoot a little and settle.
     */
    public static final class Spring implements Interpolator {
        private final double zeta, w0, wd, secs;
        public Spring(double dampingRatio, double stiffness, double seconds) {
            zeta = dampingRatio; w0 = Math.sqrt(stiffness); secs = seconds;
            wd = zeta < 1 ? w0 * Math.sqrt(1 - zeta * zeta) : 0;
        }
        @Override public float getInterpolation(float t) {
            if (t >= 1f) return 1f;
            double x = t * secs;
            if (zeta < 1) {
                double e = Math.exp(-zeta * w0 * x);
                return (float) (1 - e * (Math.cos(wd * x) + zeta * w0 / wd * Math.sin(wd * x)));
            }
            return (float) (1 - Math.exp(-w0 * x) * (1 + w0 * x)); // critically damped
        }
    }

    /** M3 Expressive "default spatial" spring (damping 0.8, stiffness 380): lively, a small overshoot. */
    public static final Interpolator SPRING = new Spring(0.8, 380, 0.55);
    /** M3 Expressive "slow spatial" spring (damping 0.8, stiffness 200): big surfaces (drawer, pages, sheets). */
    public static final Interpolator SOFT = new Spring(0.8, 200, 0.7);
    /** M3 "fast spatial" spring (damping 0.6, stiffness 800): small things that pop (press, chips). */
    public static final Interpolator FAST = new Spring(0.6, 800, 0.45);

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
