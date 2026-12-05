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
 * A tab strip with one moving pill. The pill never stores where a tab is: every frame it reads the
 * selected tab's live bounds, so it can't be left behind or cut off when tabs resize or are rebuilt.
 * Changing tab animates only a progress value (two springs: the leading edge rushes, the trailing edge
 * follows, like a drop of water), drawn straight on the strip's canvas — nothing is laid out while it moves.
 */
final class PillStrip extends LinearLayout {
    private Drawable pill, slot;
    private boolean onTop;
    private View sel, dragA, dragB;
    private float dragT, prog = 1f;
    private boolean dragging;
    private ValueAnimator anim;
    private final RectF from = new RectF(), shown = new RectF(), a = new RectF(), b = new RectF();
    private boolean hasShown;
    private final Rect tmp = new Rect();

    private static final android.view.animation.Interpolator LEAD = new Anim.Spring(0.7, 500, 0.6);
    private static final android.view.animation.Interpolator TRAIL = new Anim.Spring(0.85, 180, 0.6);

    PillStrip(Context c) { super(c); setWillNotDraw(false); }

    void setPill(Drawable d, boolean onTop) { pill = d; this.onTop = onTop; invalidate(); }

    /** Each tab's own resting pill, drawn under the moving one. */
    void setSlot(Drawable d) { slot = d; invalidate(); }

    /** Mark the selected tab. The pill springs there from wherever it is drawn now (or just appears the first time). */
    void select(View v) {
        if (v == sel && !dragging) { invalidate(); return; }
        boolean same = v != null && sel != null && v.getTag() != null && v.getTag().equals(sel.getTag()); // the same tab, rebuilt
        sel = v;
        if (dragging) return;
        if (same || !hasShown || !isShown()) { stop(); prog = 1f; invalidate(); return; }
        start();
    }

    /** During a swipe: the pill sits part of the way (t 0..1) from tab a to tab b, swelling a little. */
    void drag(View a, View b, float t) {
        stop();
        dragging = true;
        dragA = a; dragB = b; dragT = t;
        invalidate();
    }

    /** Swipe ended: spring from where the pill is to the selected tab. */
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
        anim.setDuration(Anim.dur(getContext(), 600));
        anim.setInterpolator(new android.view.animation.LinearInterpolator()); // easing lives in the springs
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

    /** Where the pill is this frame, from live bounds. */
    private boolean current(RectF out) {
        if (dragging) {
            if (!rectOf(dragA, a)) return rectOf(sel, out);
            if (!rectOf(dragB, b)) b.set(a);
            float t = dragT;
            out.set(a.left + (b.left - a.left) * t, a.top + (b.top - a.top) * t, a.right + (b.right - a.right) * t, a.bottom + (b.bottom - a.bottom) * t);
            float s = (float) Math.sin(Math.PI * t) * 0.06f;
            out.inset(-out.width() * s * 0.5f, -out.height() * s * 0.5f);
            return true;
        }
        if (!rectOf(sel, b)) return false;
        if (prog >= 1f || from.isEmpty()) { out.set(b); return true; }
        float lead = LEAD.getInterpolation(prog), trail = TRAIL.getInterpolation(prog);
        boolean right = b.centerX() >= from.centerX();
        float l = from.left + (b.left - from.left) * (right ? trail : lead);
        float r = from.right + (b.right - from.right) * (right ? lead : trail);
        float m = (lead + trail) / 2f;
        float tp = from.top + (b.top - from.top) * m, bt = from.bottom + (b.bottom - from.bottom) * m;
        float base = Math.max(from.width(), b.width());
        float squeeze = (bt - tp) * Math.min(0.14f, Math.max(0f, (r - l) - base) / Math.max(1f, base) * 0.2f) / 2f;
        out.set(l, tp + squeeze, r, bt - squeeze);
        return true;
    }

    private void drawPill(Canvas c) {
        if (pill == null || !current(shown)) return;
        hasShown = true;
        float l = Math.max(shown.left, 0), r = Math.min(shown.right, getWidth()); // a spring's overshoot stays inside the strip
        if (r - l < shown.height()) { if (l <= 0) r = l + shown.height(); else l = r - shown.height(); }
        tmp.set(Math.round(l), Math.round(shown.top), Math.round(r), Math.round(shown.bottom));
        pill.setBounds(tmp);
        pill.draw(c);
    }

    @Override protected void dispatchDraw(Canvas c) {
        if (slot != null) for (int i = 0; i < getChildCount(); i++) {
            View v = getChildAt(i);
            if (v.getVisibility() != VISIBLE) continue;
            tmp.set(v.getLeft(), v.getTop(), v.getRight(), v.getBottom());
            slot.setBounds(tmp);
            slot.draw(c);
        }
        if (!onTop) drawPill(c);
        super.dispatchDraw(c);
        if (onTop) drawPill(c);
    }
}
