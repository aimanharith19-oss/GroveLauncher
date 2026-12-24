/*
 * Copyright 2026 The Canopy Launcher authors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package org.canopy.launcher;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.ViewParent;
import android.widget.LinearLayout;

/**
 * A row of tab names with one moving line under the open one. The line never stores where a tab is: every frame it
 * reads the tab's live bounds, so it can't be left behind when tabs resize or are rebuilt. Changing tab animates only
 * a progress value, drawn straight on the strip's canvas; nothing is laid out while it moves.
 */
final class TabStrip extends LinearLayout {
    private Drawable mark;
    private View sel, dragA, dragB;
    private float dragT, prog = 1f;
    private boolean dragging;
    private ValueAnimator anim;
    private final RectF from = new RectF(), shown = new RectF(), a = new RectF(), b = new RectF();
    private boolean hasShown;
    private final Rect tmp = new Rect();


    TabStrip(Context c) { super(c); setWillNotDraw(false); }

    void setMark(Drawable d) { mark = d; invalidate(); }

    /** Mark the selected tab. The line moves there from wherever it is drawn now (or just appears the first time). */
    void select(View v) {
        if (v == sel && !dragging) { invalidate(); return; }
        boolean same = v != null && sel != null && v.getTag() != null && v.getTag().equals(sel.getTag()); // the same tab, rebuilt
        sel = v;
        if (dragging) return;
        if (same || !hasShown || !isShown()) { stop(); prog = 1f; invalidate(); return; }
        start();
    }

    /** During a swipe: the line sits part of the way (t 0..1) from tab a to tab b. */
    void drag(View a, View b, float t) {
        stop();
        dragging = true;
        dragA = a; dragB = b; dragT = t;
        invalidate();
    }

    /** Swipe ended: move from where the line is to the selected tab. */
    void endDrag() {
        if (!dragging) return;
        dragging = false;
        dragA = dragB = null;
        if (hasShown && isShown()) start(); else { prog = 1f; invalidate(); }
    }

    private void start() {
        stop();
        from.set(shown);
        prog = 0f;
        anim = ValueAnimator.ofFloat(0f, 1f);
        anim.setDuration(Anim.dur(getContext(), 260));
        anim.setInterpolator(Anim.OUT);
        anim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override public void onAnimationUpdate(ValueAnimator v) { prog = (float) v.getAnimatedValue(); invalidate(); }
        });
        anim.start();
    }

    private void stop() { if (anim != null) { anim.cancel(); anim = null; } }

    @Override protected void onDetachedFromWindow() { stop(); prog = 1f; super.onDetachedFromWindow(); }

    /** v's live bounds in this strip's coordinates (v may sit inside a group chip). */
    private boolean rectOf(View v, RectF out) {
        if (v == null || v.getWidth() == 0 || v.getVisibility() != VISIBLE) return false;
        float x = v.getLeft(), y = v.getTop();
        ViewParent p = v.getParent();
        while (p instanceof View && p != this) {
            View pv = (View) p;
            x += pv.getLeft() - pv.getScrollX();
            y += pv.getTop() - pv.getScrollY();
            p = pv.getParent();
        }
        if (p != this) return false;
        out.set(x, y, x + v.getWidth(), y + v.getHeight());
        return true;
    }

    /** Where the line is this frame, from live bounds. */
    private boolean current(RectF out) {
        if (dragging) {
            if (!rectOf(dragA, a)) return rectOf(sel, out);
            if (!rectOf(dragB, b)) b.set(a);
            float t = dragT;
            out.set(a.left + (b.left - a.left) * t, a.top + (b.top - a.top) * t, a.right + (b.right - a.right) * t, a.bottom + (b.bottom - a.bottom) * t);
            return true;
        }
        if (!rectOf(sel, b)) return false;
        if (prog >= 1f || from.isEmpty()) { out.set(b); return true; }
        out.set(from.left + (b.left - from.left) * prog, from.top + (b.top - from.top) * prog,
                from.right + (b.right - from.right) * prog, from.bottom + (b.bottom - from.bottom) * prog);
        return true;
    }

    @Override protected void dispatchDraw(Canvas c) {
        super.dispatchDraw(c);
        if (mark == null || !current(shown)) return;
        hasShown = true;
        tmp.set(Math.round(shown.left), Math.round(shown.top), Math.round(shown.right), Math.round(shown.bottom));
        mark.setBounds(tmp);
        mark.draw(c);
    }
}
