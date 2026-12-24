/*
 * Copyright 2026 The Canopy Launcher authors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package org.canopy.launcher;

import android.content.Context;
import android.view.View;
import android.view.animation.Interpolator;
import android.view.animation.PathInterpolator;

/** One motion for everything: things arrive fast and settle without a bounce. "Reduce motion" turns movement into short fades. */
public final class Anim {
    private Anim() {}

    /** Quick start, long soft landing. */
    static final Interpolator OUT = new PathInterpolator(0.2f, 0f, 0f, 1f);

    public static boolean reduced(Context c) { return Prefs.sp(c).getBoolean("reduce_motion", false); }

    /** Scales a duration by the user's speed setting (100% = normal). */
    public static long dur(Context c, long base) {
        int speed = Math.max(25, Prefs.sp(c).getInt("anim_speed", 100));
        return Math.max(1, (reduced(c) ? base / 2 : base) * 100 / speed);
    }

    /** A full page or sheet comes up a little and fades in. */
    public static void rise(View v) {
        Context c = v.getContext();
        v.setAlpha(0f);
        if (!reduced(c)) v.setTranslationY(Ui.dp(c, 32));
        v.animate().alpha(1f).translationY(0).setDuration(dur(c, 280)).setInterpolator(OUT).start();
    }

    public static boolean haptics(Context c) { return Prefs.sp(c).getBoolean("haptics", true); }

    /** How long to hold before an icon or widget lifts: quicker than the system default, so moving things feels immediate. */
    public static int longPress() { return Math.max(180, Math.min(280, android.view.ViewConfiguration.getLongPressTimeout())); }
}
