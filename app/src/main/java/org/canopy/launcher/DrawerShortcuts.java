/*
 * Copyright 2026 The Canopy Launcher authors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package org.canopy.launcher;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/** App shortcuts and browser/web shortcuts placed in the app drawer (alongside apps). */
public final class DrawerShortcuts {
    public static final class Entry {
        String pkg = "", id = "", title = "";
        String saved = ""; // its own name, under the one you gave it
        long serial;
        Drawable icon;

        public HomeItem asHomeItem() {
            HomeItem it = new HomeItem();
            it.type = HomeItem.SHORTCUT;
            it.pkg = pkg;
            it.shortcutId = id;
            it.serial = serial;
            it.title = title;
            return it;
        }
    }

    private DrawerShortcuts() {}

    private static final android.util.LruCache<String, Bitmap> PICTURES = new android.util.LruCache<>(64);

    /** A shortcut's saved icon. Kept in memory: the list is read on every search keystroke and every drawer refresh. */
    static Bitmap picture(File f) {
        if (!f.exists()) return null;
        String k = f.getPath() + "@" + f.lastModified();
        Bitmap b = PICTURES.get(k);
        if (b == null && (b = BitmapFactory.decodeFile(f.getPath())) != null) PICTURES.put(k, b);
        return b;
    }

    public static List<Entry> all(Context c) {
        List<Entry> out = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(Prefs.sp(c).getString("drawer_shortcuts", "[]"));
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                Entry e = new Entry();
                e.pkg = o.getString("pkg");
                e.id = o.getString("id");
                e.title = e.saved = o.optString("title", "Shortcut");
                e.serial = o.optLong("serial");
                File f = AddShortcutActivity.iconFile(c, e.asHomeItem());
                Bitmap b = picture(f);
                if (b != null) e.icon = new BitmapDrawable(c.getResources(), b);
                if (e.icon == null) e.icon = c.getPackageManager().getDefaultActivityIcon();
                String k = IconEditor.shortcutKey(e.pkg, e.id, e.serial); // your own name and icon, if you set them
                android.graphics.drawable.Drawable own = IconEditor.icon(c, k);
                if (own != null) e.icon = own;
                if (IconEditor.label(c, k) != null) e.title = IconEditor.label(c, k);
                out.add(e);
            }
        } catch (org.json.JSONException | RuntimeException ignored) { CrashLog.quiet(ignored); }
        return out;
    }

    private static void save(Context c, List<Entry> l) {
        try {
            JSONArray a = new JSONArray();
            for (Entry e : l) a.put(new JSONObject().put("pkg", e.pkg).put("id", e.id).put("title", e.saved).put("serial", e.serial));
            Prefs.sp(c).edit().putString("drawer_shortcuts", a.toString()).apply();
        } catch (org.json.JSONException | RuntimeException ignored) { CrashLog.quiet(ignored); }
    }

    public static void add(Context c, HomeItem shortcut) {
        List<Entry> l = all(c);
        for (Entry e : l) if (e.pkg.equals(shortcut.pkg) && e.id.equals(shortcut.shortcutId)) return;
        Entry e = new Entry();
        e.pkg = shortcut.pkg;
        e.id = shortcut.shortcutId;
        e.title = e.saved = shortcut.title;
        e.serial = shortcut.serial;
        l.add(e);
        save(c, l);
    }

    public static void remove(Context c, Entry target) {
        List<Entry> l = all(c);
        for (int i = l.size() - 1; i >= 0; i--) {
            if (l.get(i).pkg.equals(target.pkg) && l.get(i).id.equals(target.id)) l.remove(i);
        }
        save(c, l);
    }
}
