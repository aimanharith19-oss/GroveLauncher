/*
 * Copyright 2026 The Canopy Launcher authors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package org.canopy.launcher;

import android.content.Context;
import android.view.MotionEvent;
import android.view.ViewConfiguration;
import android.widget.ScrollView;

/**
 * A box that is never taller than maxHeight and scrolls its own content (the feed's Notes card).
 * An up/down drag inside it scrolls the box; once the box reaches its end, or for a sideways swipe,
 * the feed and the pages take over again.
 */
final class BoxScroll extends ScrollView {
    private final int maxHeight, slop;
    private float x0, y0;

    BoxScroll(Context c, int maxHeight) {
        super(c);
        this.maxHeight = maxHeight;
        slop = ViewConfiguration.get(c).getScaledTouchSlop();
    }

    @Override protected void onMeasure(int wSpec, int hSpec) {
        super.onMeasure(wSpec, MeasureSpec.makeMeasureSpec(maxHeight, MeasureSpec.AT_MOST));
    }

    @Override public boolean dispatchTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                x0 = e.getX();
                y0 = e.getY();
                // hold the gesture for the box while it can scroll; let go below if it shouldn't have it
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(canScrollVertically(1) || canScrollVertically(-1));
                break;
            case MotionEvent.ACTION_MOVE: {
                float dx = e.getX() - x0, dy = e.getY() - y0;
                if (Math.abs(dx) > slop && Math.abs(dx) > Math.abs(dy)) release(); // sideways: page swipe
                else if (Math.abs(dy) > slop && !canScrollVertically(dy < 0 ? 1 : -1)) release(); // at its end: scroll the feed
                break;
            }
            default: break;
        }
        return super.dispatchTouchEvent(e);
    }

    private void release() { if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(false); }
}
