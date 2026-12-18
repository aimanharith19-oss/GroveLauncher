/*
 * Copyright 2026 The Canopy Launcher authors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package org.canopy.launcher;

import android.content.Context;
import android.content.DialogInterface;
import android.content.SharedPreferences;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AbsListView;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Nova-style "Edit" for any app: custom name, and a custom icon picked from an installed icon pack
 * or from an image on the phone. Applied everywhere (home, dock, folders, drawer).
 */
public final class IconEditor {
    private IconEditor() {}

    private static SharedPreferences sp(Context c) {
        return c.getApplicationContext().getSharedPreferences("custom_icons", Context.MODE_PRIVATE);
    }

    private static File file(Context c, String key) {
        File d = new File(c.getFilesDir(), "custom_icons");
        CrashLog.fileStep(d.mkdirs(), "mkdirs");
        return new File(d, Integer.toHexString(key.hashCode()) + "_" + key.length() + ".png");
    }

    /** The key a shortcut's own name and icon are kept under (the same in the drawer and on home). */
    public static String shortcutKey(String pkg, String id, long serial) { return "sc:" + pkg + "/" + id + "#" + serial; }

    public static String label(Context c, String key) { return sp(c).getString("l:" + key, null); }

    public static boolean hasIcon(Context c, String key) { return sp(c).contains("i:" + key); }

    public static Drawable icon(Context c, String key) {
        String v = sp(c).getString("i:" + key, null);
        if (v == null) return null;
        try {
            if ("file".equals(v)) {
                File f = file(c, key);
                if (!f.exists()) return null;
                Bitmap b = BitmapFactory.decodeFile(f.getPath());
                return b == null ? null : new BitmapDrawable(c.getResources(), b);
            }
            if (v.startsWith("pack:")) {
                String[] p = v.substring(5).split("\\|", 2);
                Resources res = c.getPackageManager().getResourcesForApplication(p[0]);
                int id = res.getIdentifier(p[1], "drawable", p[0]);
                if (id == 0) id = res.getIdentifier(p[1], "mipmap", p[0]);
                return id == 0 ? null : res.getDrawable(id, null);
            }
        } catch (android.content.pm.PackageManager.NameNotFoundException | RuntimeException ignored) { CrashLog.quiet(ignored); }
        return null;
    }

    static void setLabel(Context c, String key, String label) {
        if (label == null || label.trim().isEmpty()) sp(c).edit().remove("l:" + key).apply();
        else sp(c).edit().putString("l:" + key, label.trim()).apply();
    }

    static void setPackIcon(Context c, String key, String pkg, String name) {
        sp(c).edit().putString("i:" + key, "pack:" + pkg + "|" + name).apply();
    }

    static void resetIcon(Context c, String key) {
        sp(c).edit().remove("i:" + key).apply();
        CrashLog.fileStep(file(c, key).delete(), "delete");
    }

    /** Centre-crops the chosen image to a square icon. */
    public static boolean saveImageIcon(Context c, String key, Uri uri) {
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            InputStream in = c.getContentResolver().openInputStream(uri);
            BitmapFactory.decodeStream(in, null, o);
            in.close();
            int s = 1;
            while (Math.min(o.outWidth, o.outHeight) / (s * 2) >= 256) s *= 2;
            BitmapFactory.Options d = new BitmapFactory.Options();
            d.inSampleSize = s;
            in = c.getContentResolver().openInputStream(uri);
            Bitmap src = BitmapFactory.decodeStream(in, null, d);
            in.close();
            if (src == null) return false;
            int side = Math.min(src.getWidth(), src.getHeight());
            Rect from = new Rect((src.getWidth() - side) / 2, (src.getHeight() - side) / 2,
                    (src.getWidth() + side) / 2, (src.getHeight() + side) / 2);
            Bitmap out = Bitmap.createBitmap(192, 192, Bitmap.Config.ARGB_8888);
            new Canvas(out).drawBitmap(src, from, new Rect(0, 0, 192, 192), new Paint(Paint.FILTER_BITMAP_FLAG));
            FileOutputStream fo = new FileOutputStream(file(c, key));
            out.compress(Bitmap.CompressFormat.PNG, 100, fo);
            fo.close();
            sp(c).edit().putString("i:" + key, "file").apply();
            return true;
        } catch (java.io.IOException | RuntimeException e) {
            return false;
        }
    }

    // ------------------------------------------------------------------ UI

    public interface Named { void save(String name); }

    /** A picture of an icon as it looks on screen (folders, shortcuts), for the edit dialog. */
    static Drawable snapshot(View v) {
        if (v == null || v.getWidth() <= 0 || v.getHeight() <= 0) return null;
        Bitmap b = Bitmap.createBitmap(v.getWidth(), v.getHeight(), Bitmap.Config.ARGB_8888);
        v.draw(new android.graphics.Canvas(b));
        return new BitmapDrawable(v.getResources(), b);
    }

    /**
     * Same look as "Edit icon & name" for things whose name you can change (folders, shortcuts, drawer folders):
     * the icon on top, the name under it, Save / Reset / Cancel.
     */
    public static void nameDialog(final Context L, String title, Drawable preview, String current, final String defaultName, final Named done) {
        final Ui.Palette pal = Ui.palette(L);
        LinearLayout box = new LinearLayout(L);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        int p = Ui.dp(L, 20);
        box.setPadding(p, Ui.dp(L, 12), p, 0);
        if (preview != null) {
            ImageView iv = new ImageView(L);
            iv.setImageDrawable(preview);
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            iv.setBackground(Ui.round(pal.surfaceAlt, Ui.dp(L, 20)));
            int ip = Ui.dp(L, 6);
            iv.setPadding(ip, ip, ip, ip);
            box.addView(iv, new LinearLayout.LayoutParams(Ui.dp(L, 84), Ui.dp(L, 84)));
        }
        TextView hint = Ui.text(L, "Type a new name", 12, pal.subtext);
        hint.setPadding(0, Ui.dp(L, 6), 0, Ui.dp(L, 10));
        box.addView(hint);
        final EditText name = new EditText(L);
        Ui.tintField(L, name);
        name.setSingleLine(true);
        name.setText(current);
        name.setSelectAllOnFocus(true);
        box.addView(name, new LinearLayout.LayoutParams(-1, -2));
        android.app.AlertDialog.Builder b = Ui.dialog(L).setTitle(title).setView(box)
                .setPositiveButton("Save", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) { done.save(name.getText().toString().trim()); }
                })
                .setNegativeButton("Cancel", null);
        if (defaultName != null) b.setNeutralButton("Reset", new DialogInterface.OnClickListener() {
            @Override public void onClick(DialogInterface d, int w) { done.save(defaultName); }
        });
        b.show();
        name.requestFocus();
    }

    public static void show(final LauncherActivity L, final AppInfo app) {
        show(L, "Edit app", app.key, app.icon, app.label, app.component, new Runnable() { @Override public void run() { L.onAppEdited(app); } });
    }

    /** The key for an app's home-screen-only name and icon (the drawer keeps the app's own). */
    public static String homeKey(String appKey) { return "home:" + appKey; }

    /**
     * Edit from the home screen: by default the new name and icon show on the home screen only;
     * "Also in the app drawer" makes it the app's name and icon everywhere.
     */
    public static void showFromHome(final LauncherActivity L, final AppInfo app, Drawable shown, String shownLabel) {
        final boolean[] everywhere = {false};
        scope = everywhere;
        show(L, "Edit app", homeKey(app.key), shown, shownLabel, app.component, new Runnable() {
            @Override public void run() {
                if (everywhere[0]) { // the app's own name and icon now: drop any home-only ones so home shows them too
                    setLabel(L, homeKey(app.key), null);
                    resetIcon(L, homeKey(app.key));
                    L.onAppEdited(app);
                }
                L.onHomeEdited();
            }
        });
        scope = null;
    }

    /** Set only while a home-screen edit dialog is being built: its "also in the drawer" switch writes here. */
    private static boolean[] scope;

    /** Rename and re-icon anything with a key: an app, or a shortcut on home / in the drawer ({@code comp} ranks icon-pack matches). */
    public static void show(final LauncherActivity L, String title, final String key, Drawable icon, final String label,
                            final android.content.ComponentName comp, final Runnable changed) {
        final Ui.Palette pal = Ui.palette(L);
        LinearLayout box = new LinearLayout(L);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        int p = Ui.dp(L, 20);
        box.setPadding(p, Ui.dp(L, 12), p, 0);
        ImageView iv = new ImageView(L);
        iv.setImageDrawable(icon);
        iv.setBackground(Ui.pressable(L, pal.surfaceAlt, Ui.dp(L, 20)));
        int ip = Ui.dp(L, 10);
        iv.setPadding(ip, ip, ip, ip);
        box.addView(iv, new LinearLayout.LayoutParams(Ui.dp(L, 84), Ui.dp(L, 84)));
        TextView hint = Ui.text(L, "Tap the icon to change it", 12, pal.subtext);
        hint.setPadding(0, Ui.dp(L, 6), 0, Ui.dp(L, 10));
        box.addView(hint);
        final EditText name = new EditText(L);
        Ui.tintField(L, name);
        name.setSingleLine(true);
        name.setText(label(L, key) != null ? label(L, key) : label);
        name.setSelectAllOnFocus(true);
        box.addView(name, new LinearLayout.LayoutParams(-1, -2));
        final boolean[] everywhere = scope;
        final String appKey = key.startsWith("home:") ? key.substring(5) : null;
        final android.widget.CheckBox also = everywhere == null ? null : new android.widget.CheckBox(L);
        if (also != null) {
            also.setText("Also in the app drawer");
            also.setTextColor(pal.text);
            also.setButtonTintList(android.content.res.ColorStateList.valueOf(pal.accent));
            also.setChecked(false);
            also.setOnCheckedChangeListener(new android.widget.CompoundButton.OnCheckedChangeListener() {
                @Override public void onCheckedChanged(android.widget.CompoundButton b, boolean on) { everywhere[0] = on; }
            });
            LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(-1, -2);
            alp.topMargin = Ui.dp(L, 4);
            box.addView(also, alp);
        }

        final android.app.AlertDialog dlg = Ui.dialog(L).setTitle(title).setView(box)
                .setPositiveButton("Save", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        setLabel(L, pick(key, appKey, everywhere), name.getText().toString());
                        changed.run();
                    }
                })
                .setNeutralButton("Reset", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        setLabel(L, pick(key, appKey, everywhere), null);
                        resetIcon(L, pick(key, appKey, everywhere));
                        changed.run();
                    }
                })
                .setNegativeButton("Cancel", null).create();
        iv.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                setLabel(L, pick(key, appKey, everywhere), name.getText().toString());
                dlg.dismiss();
                chooseSource(L, pick(key, appKey, everywhere), label, comp, changed);
            }
        });
        dlg.show();
    }

    private static String pick(String key, String appKey, boolean[] everywhere) {
        return everywhere != null && everywhere[0] && appKey != null ? appKey : key;
    }

    private static void chooseSource(final LauncherActivity L, final String key, final String label, final android.content.ComponentName comp, final Runnable changed) {
        Ui.dialog(L).setTitle("Icon for " + label)
                .setItems(new String[]{"From an icon pack", "From an image on this phone", "Default icon"}, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        if (w == 0) choosePack(L, key, comp, changed);
                        else if (w == 1) L.pickIconImage(key);
                        else { resetIcon(L, key); changed.run(); }
                    }
                }).show();
    }

    private static void choosePack(final LauncherActivity L, final String key, final android.content.ComponentName comp, final Runnable changed) {
        final List<IconPackManager.PackInfo> packs = IconPackManager.listPacks(L);
        if (packs.isEmpty()) {
            Ui.toast(L, "No icon packs installed. Any Nova/ADW-compatible icon pack works.");
            return;
        }
        if (packs.size() == 1) { pickFromPack(L, key, comp, changed, packs.get(0).pkg); return; }
        String[] names = new String[packs.size()];
        for (int i = 0; i < names.length; i++) names[i] = packs.get(i).label;
        Ui.dialog(L).setTitle("Choose icon pack").setItems(names, new DialogInterface.OnClickListener() {
            @Override public void onClick(DialogInterface d, int w) { pickFromPack(L, key, comp, changed, packs.get(w).pkg); }
        }).show();
    }

    private static void pickFromPack(final LauncherActivity L, final String key, final android.content.ComponentName comp, final Runnable changed, final String pkg) {
        final Resources res;
        try { res = L.getPackageManager().getResourcesForApplication(pkg); } catch (Exception e) { Ui.toast(L, "Can't open icon pack"); return; }
        final List<String> all = IconPackManager.drawableNames(L, pkg, comp);
        if (all.isEmpty()) { Ui.toast(L, "This icon pack has no icon list"); return; }
        final Ui.Palette pal = Ui.palette(L);
        final List<String> shown = new ArrayList<>(all);
        LinearLayout box = new LinearLayout(L);
        box.setOrientation(LinearLayout.VERTICAL);
        final EditText search = new EditText(L);
        Ui.tintField(L, search);
        search.setHint("Search " + all.size() + " icons");
        Ui.styleField(L, search, pal);
        // not focused when the dialog opens: no keyboard popping up and moving the grid, so the first icon is where it looks like it is
        search.setFocusableInTouchMode(false);
        search.setOnTouchListener(new View.OnTouchListener() {
            @Override public boolean onTouch(View v, android.view.MotionEvent e) {
                if (e.getActionMasked() == android.view.MotionEvent.ACTION_DOWN) v.setFocusableInTouchMode(true);
                return false;
            }
        });
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-1, Ui.dp(L, 44));
        slp.setMargins(Ui.dp(L, 16), Ui.dp(L, 8), Ui.dp(L, 16), Ui.dp(L, 8));
        box.addView(search, slp);
        final GridView grid = new GridView(L);
        grid.setNumColumns(GridView.AUTO_FIT);
        grid.setColumnWidth(Ui.dp(L, 64));
        // centred: the spare width is shared evenly at both edges and between the columns
        grid.setStretchMode(GridView.STRETCH_SPACING_UNIFORM);
        grid.setGravity(Gravity.CENTER);
        grid.setPadding(Ui.dp(L, 12), Ui.dp(L, 6), Ui.dp(L, 12), Ui.dp(L, 8));
        grid.setClipToPadding(false);
        grid.setVerticalSpacing(Ui.dp(L, 4));
        grid.setSelector(Ui.pressable(L, 0x00000000, Ui.dp(L, 14)));
        grid.setDrawSelectorOnTop(false);
        final int cell = Ui.dp(L, 64);
        final View.OnClickListener[] pick = new View.OnClickListener[1];
        final BaseAdapter ad = new BaseAdapter() {
            @Override public int getCount() { return shown.size(); }
            @Override public Object getItem(int i) { return shown.get(i); }
            @Override public long getItemId(int i) { return i; }
            @Override public View getView(int i, View convert, ViewGroup parent) {
                ImageView v = convert instanceof ImageView ? (ImageView) convert : new ImageView(L);
                int pp = Ui.dp(L, 8);
                v.setPadding(pp, pp, pp, pp);
                v.setLayoutParams(new AbsListView.LayoutParams(cell, cell));
                v.setScaleType(ImageView.ScaleType.FIT_CENTER);
                String name = shown.get(i);
                int id = res.getIdentifier(name, "drawable", pkg);
                if (id == 0) id = res.getIdentifier(name, "mipmap", pkg);
                try { v.setImageDrawable(id != 0 ? res.getDrawable(id, null) : null); } catch (Exception e) { v.setImageDrawable(null); }
                v.setTag(name); // the icon this cell really shows
                v.setBackground(null);
                v.setClickable(false); // taps are handled by the grid (a clickable cell could swallow the first tap)
                return v;
            }
        };
        grid.setAdapter(ad);
        box.addView(grid, new LinearLayout.LayoutParams(-1, Ui.dp(L, 420)));
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(Editable s) {
                String q = s.toString().trim().toLowerCase(Locale.ROOT).replace(' ', '_');
                shown.clear();
                for (String n : all) if (q.isEmpty() || n.toLowerCase(Locale.ROOT).contains(q)) shown.add(n);
                ad.notifyDataSetChanged();
            }
        });
        final android.app.AlertDialog dlg = Ui.dialog(L).setTitle("Pick an icon").setView(box).setNegativeButton("Cancel", null).create();
        pick[0] = new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (!(v.getTag() instanceof String)) return;
                setPackIcon(L, key, pkg, (String) v.getTag());
                dlg.dismiss();
                changed.run();
            }
        };
        // The grid hands over the cell that was under your finger; its tag is the icon that cell really shows.
        grid.setOnItemClickListener(new android.widget.AdapterView.OnItemClickListener() {
            @Override public void onItemClick(android.widget.AdapterView<?> parent, View v, int pos, long id) {
                if (!(v.getTag() instanceof String) && pos >= 0 && pos < shown.size()) v.setTag(shown.get(pos));
                pick[0].onClick(v);
            }
        });
        // Searching opens the keyboard; the dialog used to move when it closed, so a tap landed on the icon
        // below the one you pressed. Keep the dialog still and close the keyboard as soon as you touch the icons.
        grid.setOnTouchListener(new View.OnTouchListener() {
            @Override public boolean onTouch(View v, android.view.MotionEvent e) {
                if (e.getActionMasked() == android.view.MotionEvent.ACTION_DOWN && search.hasFocus()) {
                    search.clearFocus();
                    android.view.inputmethod.InputMethodManager imm = (android.view.inputmethod.InputMethodManager) L.getSystemService(Context.INPUT_METHOD_SERVICE);
                    if (imm != null) imm.hideSoftInputFromWindow(search.getWindowToken(), 0);
                }
                return false;
            }
        });
        dlg.show();
        if (dlg.getWindow() != null) dlg.getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING);
    }
}
