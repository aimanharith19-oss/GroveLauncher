/*
 * Copyright 2026 The Canopy Launcher authors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package org.canopy.launcher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

/** Dots under the home screen. The Glance page is shown as a small ring. */
public class PageIndicator extends View {
    private int count;
    private float position;
    private final Paint dash = new Paint();
    private final int wide, high, gap, ink;

    public PageIndicator(Context c) {
        super(c);
        wide = Ui.dp(c, 14);
        high = Ui.dp(c, 2);
        gap = Ui.dp(c, 6);
        ink = Ui.onHome(c);
    }

    public void setup(int pages) {
        count = pages;
        invalidate();
    }

    public void setPosition(float p) {
        position = p;
        invalidate();
    }

    @Override protected void onDraw(Canvas c) {
        if (count <= 1) return;
        float x = (getWidth() - (count * wide + (count - 1) * gap)) / 2f, y = (getHeight() - high) / 2f;
        for (int i = 0; i < count; i++) {
            float near = 1f - Math.min(1f, Math.abs(position - i));
            dash.setColor(Ui.alpha(ink, Math.round(0x40 + near * 0xBF)));
            c.drawRect(x, y, x + wide, y + high, dash);
            x += wide + gap;
        }
    }
}
