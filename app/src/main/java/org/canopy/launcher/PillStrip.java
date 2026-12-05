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
 * A tab strip with one glass bubble that belongs to the strip itself: it springs and swells
 * from tab to tab, follows a swipe, and survives the tabs being rebuilt, so it never flashes or jumps.
 */
final class PillStrip extends LinearLayout {
    private Drawable pill;
    private boolean onTop;
    private View sel;
    private final RectF cur = new RectF();
    private final RectF from = new RectF(), to = new RectF();
    private boolean has, dragging;
    private ValueAnimator anim;
    private final Rect tmp = new Rect();

    PillStrip(Context c) { super(c); setWillNotDraw(false); }

    /** The pill's look; onTop draws it over the tabs (a translucent ring) instead of behind them. */
    void setPill(Drawable d, boolean onTop) { pill = d; this.onTop = onTop; invalidate(); }

    /** Mark the selected tab (any view inside the strip). The pill glides there; the first time it just appears. */
    void select(View v) {
        sel = v;
        if (!dragging) requestLayout();
    }

    /** During a swipe: put the pill part of the way (t 0..1) from one tab to another. */
    void drag(View a, View b, float t) {
        if (!rectOf(a, from)) return;
        dragging = true;
        if (anim != null) anim.cancel();
        if (b == null || !rectOf(b, to)) to.set(from);
        lerp(cur, from, to, t);
        float swell = (float) Math.sin(Math.PI * t) * 0.08f, dw = cur.width() * swell * 0.5f, dh = cur.height() * swell * 0.5f;
        cur.inset(-dw, -dh); // the bubble swells as your finger pulls it between tabs
        has = true;
        invalidate();
    }

    /** Swipe ended: glide to the selected tab (the old one if the swipe was cancelled). */
    void endDrag() { dragging = false; glide(); }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        super.onLayout(changed, l, t, r, b);
        if (!dragging) glide();
    }

    private void glide() {
        if (sel == null || !rectOf(sel, to)) return;
        if (!has || getVisibility() != VISIBLE || !isAttachedToWindow()) { cur.set(to); has = true; invalidate(); return; }
        if (cur.equals(to)) return;
        if (anim != null && anim.isRunning() && to.equals(endRect)) return; // already heading there
        if (anim != null) anim.cancel();
        from.set(cur);
        endRect.set(to);
        anim = ValueAnimator.ofFloat(0f, 1f);
        anim.setDuration(Anim.dur(getContext(), 700));
        anim.setInterpolator(new android.view.animation.LinearInterpolator()); // the easing lives in stretch()
        anim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override public void onAnimationUpdate(ValueAnimator v) {
                stretch(cur, from, endRect, (float) v.getAnimatedValue());
                invalidate();
            }
        });
        anim.start();
    }
    private final RectF endRect = new RectF();

    // water: the edge facing the new tab rushes ahead on a quick spring, the other edge follows on a slow one,
    // so the pill stretches like a drop and then pulls itself together (with a small wobble) at the new tab
    private static final android.view.animation.Interpolator LEAD = new Anim.Spring(0.62, 520, 0.75);
    private static final android.view.animation.Interpolator TRAIL = new Anim.Spring(0.78, 150, 0.75);

    private static void stretch(RectF out, RectF a, RectF b, float t) {
        float lead = LEAD.getInterpolation(t), trail = TRAIL.getInterpolation(t);
        boolean right = b.centerX() >= a.centerX();
        float l = a.left + (b.left - a.left) * (right ? trail : lead);
        float r = a.right + (b.right - a.right) * (right ? lead : trail);
        float mid = (lead + trail) / 2f;
        float tp = a.top + (b.top - a.top) * mid, bt = a.bottom + (b.bottom - a.bottom) * mid;
        // thinner while stretched, like water pulled long
        float stretchAmt = Math.max(0f, (r - l) - Math.max(a.width(), b.width())) / Math.max(1f, Math.max(a.width(), b.width()));
        float squeeze = (bt - tp) * Math.min(0.18f, stretchAmt * 0.25f) / 2f;
        out.set(l, tp + squeeze, r, bt - squeeze);
    }

    private static void lerp(RectF out, RectF a, RectF b, float t) {
        out.set(a.left + (b.left - a.left) * t, a.top + (b.top - a.top) * t, a.right + (b.right - a.right) * t, a.bottom + (b.bottom - a.bottom) * t);
    }

    /** v's bounds in this strip's coordinates (v may sit inside a group chip). */
    private boolean rectOf(View v, RectF out) {
        if (v == null || v.getWidth() == 0) return false;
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

    private void drawPill(Canvas c) {
        if (pill == null || !has) return;
        // at rest the pill always sits exactly on the selected tab, even if the tabs were resized after it landed
        if (!dragging && (anim == null || !anim.isRunning()) && sel != null && rectOf(sel, restR)) cur.set(restR);
        if (cur.width() <= 0) return;
        // stay inside the strip: a spring's overshoot past the first / last tab used to be cut off square
        float l = Math.max(cur.left, 0), r = Math.min(cur.right, getWidth());
        if (r - l < cur.height()) { if (l == 0) r = l + cur.height(); else l = r - cur.height(); }
        tmp.set(Math.round(l), Math.round(cur.top), Math.round(r), Math.round(cur.bottom));
        pill.setBounds(tmp);
        pill.draw(c);
    }

    private final RectF restR = new RectF();
    private android.graphics.drawable.Drawable slot;
    private final android.graphics.Rect slotR = new android.graphics.Rect();

    /** Each tab's own resting pill, drawn by the strip UNDER the moving pill (tabs themselves stay clear),
     *  so the moving pill is never hidden behind a neighbouring tab's pill. */
    public void setSlot(android.graphics.drawable.Drawable d) { slot = d; invalidate(); }

    @Override protected void dispatchDraw(Canvas c) {
        if (slot != null) for (int i = 0; i < getChildCount(); i++) {
            View v = getChildAt(i);
            if (v.getVisibility() != VISIBLE) continue;
            slotR.set(v.getLeft(), v.getTop(), v.getRight(), v.getBottom());
            slot.setBounds(slotR);
            slot.draw(c);
        }
        if (!onTop) drawPill(c);
        super.dispatchDraw(c);
        if (onTop) drawPill(c);
    }
}
