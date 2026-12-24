/*
 * Copyright 2026 The Canopy Launcher authors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package org.canopy.launcher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.widget.LinearLayout;

/** The black bar that stays above a scrolling list. A hairline appears under it once something has scrolled beneath. */
final class TopBar extends LinearLayout {
    private final Paint black = new Paint(), line = new Paint();
    private final int hair;
    private float shown, cut;

    TopBar(Context c) {
        super(c);
        setOrientation(VERTICAL);
        setWillNotDraw(false);
        Ui.Palette p = Ui.palette(c);
        black.setColor(p.bg);
        line.setColor(p.divider);
        hair = Ui.hair(c);
    }

    /** 0 = the list is at its top (no line), 1 = scrolled. */
    void setScrolled(float amt) {
        float a = Math.max(0f, Math.min(1f, amt));
        if (Math.abs(a - shown) < 0.01f) return;
        shown = a;
        invalidate();
    }

    /** Trims this many pixels off the bottom while the search field folds away, without a new layout. */
    void setCut(float px) {
        if (Float.compare(px, cut) == 0) return;
        cut = px;
        invalidate();
    }

    @Override public void draw(Canvas c) {
        float h = Math.max(0f, getHeight() - cut);
        c.drawRect(0, 0, getWidth(), h, black);
        if (shown > 0.01f) {
            line.setAlpha(Math.round(255 * shown));
            c.drawRect(0, h - hair, getWidth(), h, line);
        }
        super.draw(c);
    }
}
