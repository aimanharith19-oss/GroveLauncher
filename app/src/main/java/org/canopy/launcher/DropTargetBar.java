/*
 * Copyright 2026 The Canopy Launcher authors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package org.canopy.launcher;

import android.content.Context;
import android.view.DragEvent;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/** "Remove / App info / Uninstall" targets shown at the top while dragging (as in Nova). */
public class DropTargetBar extends LinearLayout {
    static final int REMOVE = 0, INFO = 1, UNINSTALL = 2;

    public interface Callback { void onDropTarget(int which, LauncherActivity.DragInfo info); }

    private final TextView[] targets = new TextView[3];

    public DropTargetBar(Context c, final Callback cb) {
        super(c);
        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER);
        String[] labels = {"Remove", "App info", "Uninstall"};
        int[] icons = {R.drawable.ic_close, R.drawable.ic_info, R.drawable.ic_delete};
        for (int i = 0; i < 3; i++) {
            final TextView t = Ui.text(c, labels[i], 14, 0xFFFFFFFF);
            t.setGravity(Gravity.CENTER);
            t.setCompoundDrawablesRelativeWithIntrinsicBounds(Ui.tinted(c, icons[i], 0xFFFFFFFF), null, null, null);
            t.setCompoundDrawablePadding(Ui.dp(c, 6));
            int p = Ui.dp(c, 18);
            t.setPadding(p, p, p, p);
            t.setOnDragListener(target(t, i, cb));
            targets[i] = t;
            addView(t, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));
        }
        setBackground(Ui.edge(c, 0xFF000000, Ui.BOTTOM));
    }

    private static OnDragListener target(final TextView t, final int which, final Callback cb) {
        return new OnDragListener() {
            @Override public boolean onDrag(View v, DragEvent e) {
                if (!(e.getLocalState() instanceof LauncherActivity.DragInfo)) return false;
                switch (e.getAction()) {
                    case DragEvent.ACTION_DRAG_STARTED: return true;
                    case DragEvent.ACTION_DRAG_ENTERED:
                        mark(t, true);
                        return true;
                    case DragEvent.ACTION_DRAG_EXITED:
                    case DragEvent.ACTION_DRAG_ENDED:
                        mark(t, false);
                        return true;
                    case DragEvent.ACTION_DROP:
                        mark(t, false);
                        cb.onDropTarget(which, (LauncherActivity.DragInfo) e.getLocalState());
                        return true;
                }
                return true;
            }
        };
    }

    /** The target under your finger turns white. */
    private static void mark(TextView t, boolean on) {
        t.setBackground(on ? Ui.fill(0xFFFFFFFF) : null);
        t.setTextColor(on ? 0xFF000000 : 0xFFFFFFFF);
        t.setCompoundDrawableTintList(android.content.res.ColorStateList.valueOf(on ? 0xFF000000 : 0xFFFFFFFF));
    }

    public void show(boolean canRemove, boolean isApp) {
        targets[REMOVE].setVisibility(canRemove ? VISIBLE : GONE);
        targets[INFO].setVisibility(isApp ? VISIBLE : GONE);
        targets[UNINSTALL].setVisibility(isApp ? VISIBLE : GONE);
        setVisibility(VISIBLE);
    }
}
