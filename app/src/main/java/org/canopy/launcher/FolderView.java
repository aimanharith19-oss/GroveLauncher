/*
 * Copyright 2026 The Canopy Launcher authors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package org.canopy.launcher;

import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.AbsListView;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.LinearLayout;

/** An open folder, drawn in the launcher window so its icons can be dragged straight out. */
public class FolderView extends FrameLayout {
    final HomeItem folder;
    /** Set when this is an app-drawer folder rather than a home-screen folder. */
    final DrawerGroups.Group drawerGroup;
    private final java.util.List<Object> entries = new java.util.ArrayList<>();
    private final EditText title;
    private final LinearLayout card;

    public FolderView(final LauncherActivity launcher, final HomeItem folder) {
        this(launcher, folder, null);
    }

    public FolderView(final LauncherActivity launcher, final DrawerGroups.Group group) {
        this(launcher, null, group);
    }

    private FolderView(final LauncherActivity launcher, final HomeItem folder, final DrawerGroups.Group group) {
        super(launcher);
        this.folder = folder;
        this.drawerGroup = group;
        if (folder != null) entries.addAll(folder.children);
        else for (AppInfo a : AppRepository.get(launcher).visible()) if (group.apps.contains(a.key)) entries.add(a);
        Ui.Palette pal = Ui.palette(launcher);
        setBackgroundColor(pal.night ? 0x99000000 : 0x66FFFFFF); // the dim behind: dark in dark theme, light in light
        setClickable(true);
        setOnClickListener(detached1(launcher));

        final int n = Math.max(1, entries.size());
        int screenW = launcher.getResources().getDisplayMetrics().widthPixels, screenH = launcher.getResources().getDisplayMetrics().heightPixels;
        int p = Ui.dp(launcher, 20), cellW = Ui.dp(launcher, 86);
        int maxCols = Math.max(2, (Math.min(screenW, Ui.dp(launcher, 460)) - Ui.dp(launcher, 32) - 2 * p) / cellW);
        final int fixed = Prefs.sp(launcher).getInt("folder_cols", 0); // 0 = automatic
        int cols = fixed > 0 ? fixed : n <= 4 ? 2 : n <= 9 ? 3 : 4;
        cols = Math.max(1, Math.min(cols, maxCols));
        int bg = Prefs.folderBg(launcher);
        int ink = pal.text, sub = pal.subtext; // the sheet follows the launcher's light / dark theme

        // the card: one big rounded sheet, its own size whatever the home screen's icons are
        card = new LinearLayout(launcher);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(Ui.round(bg, Ui.dp(launcher, 32)));
        card.setElevation(Ui.dp(launcher, 16));
        card.setPadding(p, Ui.dp(launcher, 18), p, Ui.dp(launcher, 14));
        card.setClickable(true);

        // header: name (tap to rename) with the number of apps under it, and a pencil
        LinearLayout head = new LinearLayout(launcher);
        head.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout names = new LinearLayout(launcher);
        names.setOrientation(LinearLayout.VERTICAL);
        title = new EditText(launcher);
        Ui.tintField(launcher, title);
        title.setText(folder != null ? (folder.title == null ? "Folder" : folder.title) : group.name);
        title.setTextColor(ink);
        title.setTextSize(22);
        title.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
        title.setBackground(null);
        title.setPadding(Ui.dp(launcher, 6), 0, 0, 0);
        title.setSingleLine(true);
        title.setSelectAllOnFocus(true);
        title.setImeOptions(EditorInfo.IME_ACTION_DONE);
        // the name doesn't grab focus (and the keyboard) when the folder opens: tap it, or the pencil, to rename
        title.setFocusableInTouchMode(false);
        title.setOnClickListener(renamer(title));
        names.addView(title, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        android.widget.TextView count = Ui.text(launcher, entries.size() == 1 ? "1 app" : entries.size() + " apps", 13, sub);
        count.setPadding(Ui.dp(launcher, 6), Ui.dp(launcher, 2), 0, 0);
        names.addView(count);
        head.addView(names, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        android.widget.ImageView pen = Ui.iconButton(launcher, R.drawable.ic_edit, sub, renamer(title));
        pen.setContentDescription("Rename folder");
        head.addView(pen, new LinearLayout.LayoutParams(Ui.dp(launcher, 40), Ui.dp(launcher, 40)));
        if (Looks.magazine(launcher)) { // magazine look: the name is a cover in the look's red, full width
            card.setPadding(0, 0, 0, Ui.dp(launcher, 14));
            head.setBackgroundColor(pal.accent);
            head.setGravity(Gravity.BOTTOM);
            head.setPadding(Ui.dp(launcher, 14), Ui.dp(launcher, 40), Ui.dp(launcher, 6), Ui.dp(launcher, 16));
            names.removeAllViews();
            count.setText(("FOLDER · " + count.getText()).toUpperCase(java.util.Locale.getDefault()));
            count.setTextColor(pal.onAccent);
            count.setLetterSpacing(0.15f);
            count.setTextSize(11);
            names.addView(count);
            title.setTextColor(pal.onAccent);
            title.setTextSize(40);
            title.setTypeface(android.graphics.Typeface.create("serif", android.graphics.Typeface.BOLD));
            title.setPadding(Ui.dp(launcher, 6), Ui.dp(launcher, 8), 0, 0);
            names.addView(title, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            pen.setImageDrawable(Ui.tinted(launcher, R.drawable.ic_edit, pal.onAccent));
        }
        card.addView(head, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        GridView grid = new GridView(launcher);
        grid.setNumColumns(cols);
        grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
        grid.setSelector(new ColorDrawable(Color.TRANSPARENT));
        grid.setVerticalScrollBarEnabled(false);
        grid.setVerticalSpacing(Ui.dp(launcher, 6));
        grid.setOverScrollMode(View.OVER_SCROLL_NEVER);
        final IconView probe = new IconView(launcher, launcher, IconView.STYLE_FOLDER);
        final int cellH = probe.desiredHeight();
        grid.setAdapter(new BaseAdapter() {
            @Override public int getCount() { return entries.size(); }
            @Override public Object getItem(int i) { return entries.get(i); }
            @Override public long getItemId(int i) { return i; }
            @Override public View getView(int i, View convert, ViewGroup parent) {
                IconView v = convert instanceof IconView ? (IconView) convert : new IconView(launcher, launcher, IconView.STYLE_FOLDER);
                Object e = entries.get(i);
                if (e instanceof HomeItem) {
                    HomeItem child = (HomeItem) e;
                    v.bind(launcher.iconFor(child), launcher.labelFor(child));
                    v.setTag(child);
                    v.folderParent = folder;
                } else {
                    AppInfo a = (AppInfo) e;
                    v.bind(a.icon, a.label);
                    v.setBadgePackage(a.pkg());
                    v.setTag(a);
                    v.folderParent = DRAWER_MARK;
                }
                v.setLayoutParams(new AbsListView.LayoutParams(AbsListView.LayoutParams.MATCH_PARENT, cellH));
                return v;
            }
        });
        // every app shows; it scrolls only when the folder would be taller than most of the screen
        int rows = (int) Math.ceil(n / (double) cols);
        int maxRows = Math.max(2, (int) ((screenH * 0.6f) / (cellH + Ui.dp(launcher, 6))));
        int shown = Math.min(rows, maxRows);
        int gridH = shown * cellH + (shown - 1) * Ui.dp(launcher, 6);
        LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, gridH);
        glp.topMargin = Ui.dp(launcher, 14);
        if (Looks.magazine(launcher)) glp.leftMargin = glp.rightMargin = p;
        card.addView(grid, glp);

        int cardW = Math.max(Ui.dp(launcher, 280), cellW * cols + 2 * p);
        addView(card, new LayoutParams(Math.min(cardW, screenW - Ui.dp(launcher, 32)), ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        card.setAlpha(0f);
        post(new Runnable() { @Override public void run() { open(); } });
    }

    private View anchor;

    /** The icon it opened from: the folder grows out of it. */
    void setAnchor(View v) { anchor = v; }

    /** Grows the card out of the folder icon (or the middle of the screen) into the centre. */
    private void open() {
        int cw = card.getWidth(), ch = card.getHeight();
        if (cw == 0) { card.setAlpha(1f); return; }
        float px = cw / 2f, py = ch / 2f;
        if (anchor != null && anchor.isAttachedToWindow()) {
            int[] a = new int[2], me = new int[2];
            anchor.getLocationOnScreen(a);
            card.getLocationOnScreen(me);
            px = a[0] - me[0] + anchor.getWidth() / 2f;
            py = a[1] - me[1] + anchor.getHeight() / 2f;
        }
        card.setPivotX(px);
        card.setPivotY(py);
        card.setScaleX(0.15f);
        card.setScaleY(0.15f);
        card.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(Anim.dur(getContext(), 300))
                .setInterpolator(Anim.fluid(getContext()) ? new android.view.animation.OvershootInterpolator(0.8f) : Anim.open(getContext())).start();
        setAlpha(0f);
        animate().alpha(1f).setDuration(Anim.dur(getContext(), 200)).start();
    }

    /** The pencil: put the cursor in the name and bring up the keyboard. */
    private static OnClickListener renamer(final EditText t) {
        return new OnClickListener() {
            @Override public void onClick(View v) {
                t.setFocusableInTouchMode(true);
                t.requestFocus();
                t.selectAll();
                android.view.inputmethod.InputMethodManager imm = (android.view.inputmethod.InputMethodManager) t.getContext().getSystemService(android.content.Context.INPUT_METHOD_SERVICE);
                if (imm != null) imm.showSoftInput(t, android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT);
            }
        };
    }

    /** Marks icons that live in an app-drawer folder. */
    static final HomeItem DRAWER_MARK = new HomeItem();

    public String currentTitle() {
        String t = title.getText().toString().trim();
        return t.isEmpty() ? "Folder" : t;
    }

    /** Made in a static method so it holds no reference to the outer object. */
    private static OnClickListener detached1(final LauncherActivity launcher) {
        return new OnClickListener() {
            @Override public void onClick(View v) { launcher.closeFolder(); }
        };
    }
}
