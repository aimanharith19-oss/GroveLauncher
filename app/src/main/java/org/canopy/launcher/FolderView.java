/*
 * Copyright 2026 The Canopy Launcher authors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package org.canopy.launcher;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.AbsListView;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.LinearLayout;

import java.util.ArrayList;
import java.util.List;

/**
 * An open folder: a black page as wide as the screen, its name in large type and its apps under it, within reach of
 * your thumb. Drawn in the launcher's own window so icons can be dragged straight out. Tap anywhere else to close.
 */
public class FolderView extends FrameLayout {
    /** Marks icons that live in an app-drawer folder. */
    static final HomeItem DRAWER_MARK = new HomeItem();

    final HomeItem folder;
    /** Set when this is an app-drawer folder rather than a home-screen folder. */
    final DrawerGroups.Group drawerGroup;
    private final List<Object> entries = new ArrayList<>();
    private final LinearLayout page;
    private final EditText title;

    FolderView(LauncherActivity l, HomeItem folder) { this(l, folder, null); }

    FolderView(LauncherActivity l, DrawerGroups.Group group) { this(l, null, group); }

    private FolderView(final LauncherActivity l, HomeItem folder, DrawerGroups.Group group) {
        super(l);
        this.folder = folder;
        this.drawerGroup = group;
        if (folder != null) entries.addAll(folder.children);
        else for (AppInfo a : AppRepository.get(l).visible()) if (group.apps.contains(a.key)) entries.add(a);
        setBackgroundColor(Ui.palette(l).bg);
        setOnClickListener(closer(l));

        page = new LinearLayout(l);
        page.setOrientation(LinearLayout.VERTICAL);
        addView(page, new LayoutParams(-1, -2, Gravity.BOTTOM));

        int side = Ui.side(l);
        title = Ui.field(l);
        title.setText(folder != null ? (folder.title == null ? "Folder" : folder.title) : group.name);
        title.setTextSize(36);
        title.setTypeface(Ui.LIGHT);
        title.setLetterSpacing(-0.02f);
        title.setPadding(side, 0, side, 0);
        title.setSingleLine(true);
        title.setSelectAllOnFocus(true);
        title.setImeOptions(EditorInfo.IME_ACTION_DONE);
        title.setFocusableInTouchMode(false); // no keyboard until you tap the name
        title.setOnClickListener(renamer(title));
        title.setContentDescription("Folder name, tap to rename");
        page.addView(title, new LinearLayout.LayoutParams(-1, -2));

        final int cellH = new IconView(l, l, IconView.STYLE_FOLDER).desiredHeight(), gap = Ui.dp(l, 10);
        int fixed = Prefs.sp(l).getInt("folder_cols", 0); // 0 = automatic
        int cols = fixed > 0 ? fixed : Ui.wide(l) ? 7 : 4;
        int rows = (Math.max(1, entries.size()) + cols - 1) / cols;
        int room = Math.max(1, (int) (l.getResources().getDisplayMetrics().heightPixels * 0.62f) / (cellH + gap));
        int shown = Math.min(rows, room);

        GridView grid = new GridView(l);
        grid.setNumColumns(cols);
        grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
        grid.setSelector(Ui.fill(0));
        grid.setVerticalScrollBarEnabled(false);
        grid.setVerticalSpacing(gap);
        grid.setOverScrollMode(OVER_SCROLL_NEVER);
        grid.setAdapter(new BaseAdapter() {
            @Override public int getCount() { return entries.size(); }
            @Override public Object getItem(int i) { return entries.get(i); }
            @Override public long getItemId(int i) { return i; }
            @Override public View getView(int i, View old, ViewGroup parent) {
                IconView v = old instanceof IconView ? (IconView) old : new IconView(l, l, IconView.STYLE_FOLDER);
                bind(l, v, entries.get(i));
                v.setLayoutParams(new AbsListView.LayoutParams(-1, cellH));
                return v;
            }
        });
        LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(-1, shown * cellH + (shown - 1) * gap);
        glp.topMargin = Ui.dp(l, 24);
        glp.leftMargin = glp.rightMargin = Math.max(Ui.dp(l, 8), side - Ui.dp(l, 16));
        page.addView(grid, glp);
        Anim.rise(page);
    }

    private void bind(LauncherActivity l, IconView v, Object e) {
        if (e instanceof HomeItem) {
            HomeItem child = (HomeItem) e;
            v.bind(l.iconFor(child), l.labelFor(child));
            v.folderParent = folder;
        } else {
            AppInfo a = (AppInfo) e;
            v.bind(a.icon, a.label);
            v.setBadgePackage(a.pkg());
            v.folderParent = DRAWER_MARK;
        }
        v.setTag(e);
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        requestApplyInsets();
    }

    /** Stays above the navigation bar, and above the keyboard while you type a name. */
    @Override public WindowInsets onApplyWindowInsets(WindowInsets in) {
        int bottom = in.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.ime()).bottom;
        page.setPadding(0, 0, 0, bottom + Ui.dp(getContext(), 48));
        return in;
    }

    public String currentTitle() {
        String t = title.getText().toString().trim();
        return t.isEmpty() ? "Folder" : t;
    }

    private static OnClickListener renamer(final EditText t) {
        return new OnClickListener() {
            @Override public void onClick(View v) {
                t.setFocusableInTouchMode(true);
                t.requestFocus();
                t.selectAll();
                InputMethodManager imm = (InputMethodManager) t.getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
                if (imm != null) imm.showSoftInput(t, InputMethodManager.SHOW_IMPLICIT);
            }
        };
    }

    private static OnClickListener closer(final LauncherActivity l) {
        return new OnClickListener() { @Override public void onClick(View v) { l.closeFolder(); } };
    }
}
