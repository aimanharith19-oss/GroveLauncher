/*
 * Copyright 2026 The Canopy Launcher authors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package org.canopy.launcher;

import android.app.WallpaperManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/**
 * Homepacks, like Buzz Launcher's: a whole home screen look in one file — the style, colours, icons, grid,
 * wallpaper and (if you choose) your icon layout. Save yours, share the file, import someone else's,
 * and apply any of them in one tap. Kept as zips in Canopy's own folder (files/looks).
 */
final class Homepacks {
    private Homepacks() { }

    static final String FORMAT = "canopy-look-1";
    /** Settings that make up a look (not your notes, history or accounts). */
    static final String[] KEYS = {"home_style", "transition", "open_anim", "theme", "theme_from", "theme_to", "accent_fixed", "accent", "icon_pack", "icon_shape",
            "wrap_legacy", "folder_shape", "folder_preview", "folder_cols", "folder_icon_color", "folder_bg_alpha",
            "show_labels", "dock_labels", "drawer_labels", "label_size", "label_color", "label_shadow", "grid_cols", "grid_rows",
            "icon_scale", "dock_enabled", "dock_count", "dock_bg", "search_bar", "page_indicator", "feed_bg", "feed_dim", "feed_color",
            "drawer_bg", "drawer_opacity", "drawer_cols", "drawer_icon_scale", "glass_text", "depth_blur", "transition", "anim_speed",
            "hide_bar_home", "hide_bar_drawer", "hide_bar_feed"};

    static final class Pack {
        final File file;
        Pack(File f) { file = f; }
        String name = "", style = "classic";
        long made;
        boolean wallpaper, layout;
    }

    static File dir(Context c) {
        File d = new File(c.getFilesDir(), "looks");
        if (!d.isDirectory()) CrashLog.fileStep(d.mkdirs(), "looks folder");
        return d;
    }

    /** Saves the look you have now. */
    static File save(Context c, String name, boolean withLayout) throws IOException, JSONException {
        SharedPreferences sp = Prefs.sp(c);
        JSONObject o = new JSONObject();
        o.put("format", FORMAT).put("name", name).put("made", System.currentTimeMillis());
        JSONObject prefs = new JSONObject();
        java.util.Map<String, ?> all = sp.getAll();
        for (String k : KEYS) if (all.containsKey(k)) prefs.put(k, all.get(k));
        o.put("prefs", prefs);
        if (withLayout) o.put("home", new JSONObject(HomeStore.get(c).toJson()));
        byte[] wall = wallpaperJpeg(c);
        o.put("wallpaper", wall.length > 0);
        File f = new File(dir(c), System.currentTimeMillis() + ".canopylook");
        try (ZipOutputStream z = new ZipOutputStream(new FileOutputStream(f))) {
            put(z, "look.json", o.toString(2).getBytes(StandardCharsets.UTF_8));
            if (wall.length > 0) put(z, "wallpaper.jpg", wall);
        }
        return f;
    }

    private static void put(ZipOutputStream z, String name, byte[] data) throws IOException {
        z.putNextEntry(new ZipEntry(name));
        z.write(data);
        z.closeEntry();
    }

    /** Your wallpaper as a JPEG, or nothing (empty) when Android won't hand it over. */
    private static byte[] wallpaperJpeg(Context c) {
        try {
            WallpaperManager wmgr = WallpaperManager.getInstance(c);
            Drawable d = wmgr.getDrawable();
            wmgr.forgetLoadedWallpaper(); // the drawable keeps its bitmap; Android's own extra copy is let go
            if (d == null) return new byte[0];
            Bitmap b;
            if (d instanceof BitmapDrawable && ((BitmapDrawable) d).getBitmap() != null) b = ((BitmapDrawable) d).getBitmap();
            else {
                int w = Math.max(1, Math.min(2160, d.getIntrinsicWidth())), h = Math.max(1, Math.min(3840, d.getIntrinsicHeight()));
                b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
                d.setBounds(0, 0, w, h);
                d.draw(new Canvas(b));
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            b.compress(Bitmap.CompressFormat.JPEG, 88, out);
            return out.toByteArray();
        } catch (RuntimeException e) {
            CrashLog.quiet(e);
            return new byte[0];
        }
    }

    static List<Pack> list(Context c) {
        List<Pack> out = new ArrayList<>();
        File[] fs = dir(c).listFiles();
        if (fs == null) return out;
        for (File f : fs) {
            if (!f.getName().endsWith(".canopylook")) continue;
            try {
                JSONObject o = new JSONObject(new String(entry(f, "look.json"), StandardCharsets.UTF_8));
                Pack p = new Pack(f);
                p.name = o.optString("name", "Look");
                p.made = o.optLong("made", f.lastModified());
                p.style = o.optJSONObject("prefs") != null ? o.getJSONObject("prefs").optString("home_style", "classic") : "classic";
                p.wallpaper = o.optBoolean("wallpaper", false);
                p.layout = o.has("home");
                out.add(p);
            } catch (IOException | JSONException | RuntimeException e) {
                CrashLog.quiet(e);
            }
        }
        java.util.Collections.sort(out, new java.util.Comparator<Pack>() { @Override public int compare(Pack a, Pack b) { return Long.compare(b.made, a.made); } });
        return out;
    }

    private static byte[] entry(File f, String name) throws IOException {
        try (ZipInputStream z = new ZipInputStream(new FileInputStream(f))) {
            for (ZipEntry e; (e = z.getNextEntry()) != null; ) {
                if (!name.equals(e.getName())) continue;
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buf = new byte[16384];
                long total = 0;
                for (int n; (n = z.read(buf)) > 0; ) {
                    total += n;
                    if (total > 40L * 1024 * 1024) throw new IOException("look file too large");
                    out.write(buf, 0, n);
                }
                return out.toByteArray();
            }
        }
        throw new IOException("not a Canopy look (" + name + " missing)");
    }

    /** Applies a homepack: its settings, wallpaper and layout as chosen. Returns a short note of what changed. */
    static String apply(Context c, File f, boolean look, boolean wallpaper, boolean layout) throws IOException, JSONException {
        JSONObject o = new JSONObject(new String(entry(f, "look.json"), StandardCharsets.UTF_8));
        if (!FORMAT.equals(o.optString("format"))) throw new IOException("not a Canopy look");
        StringBuilder done = new StringBuilder();
        if (wallpaper && o.optBoolean("wallpaper", false)) {
            byte[] w = entry(f, "wallpaper.jpg");
            try (InputStream in = new java.io.ByteArrayInputStream(w)) {
                WallpaperManager.getInstance(c).setStream(in);
                done.append("wallpaper");
            } catch (IOException | RuntimeException e) {
                CrashLog.quiet(e);
                done.append("(wallpaper couldn't be set)");
            }
        }
        if (layout && o.has("home")) {
            try { HomeStore.get(c).importJson(o.getJSONObject("home").toString()); }
            catch (Exception e) { throw new IOException("the layout in this look couldn't be read: " + e.getMessage(), e); }
            done.append(done.length() > 0 ? ", " : "").append("home layout");
        }
        if (look) { // last: changing the style rebuilds the home screen
            JSONObject prefs = o.optJSONObject("prefs");
            if (prefs != null) {
                SharedPreferences.Editor ed = Prefs.sp(c).edit();
                java.util.Set<String> allowed = new java.util.HashSet<>(java.util.Arrays.asList(KEYS));
                for (Iterator<String> it = prefs.keys(); it.hasNext(); ) {
                    String k = it.next();
                    if (!allowed.contains(k)) continue; // a look file never changes anything else
                    Object v = prefs.get(k);
                    if (v instanceof Boolean) ed.putBoolean(k, (Boolean) v);
                    else if (v instanceof Integer) ed.putInt(k, (Integer) v);
                    else if (v instanceof Long) ed.putLong(k, (Long) v);
                    else if (v instanceof Double) ed.putFloat(k, ((Double) v).floatValue());
                    else ed.putString(k, String.valueOf(v));
                }
                ed.apply();
                Ui.clearPaletteCache();
                done.append(done.length() > 0 ? ", " : "").append("style & colours");
            }
        }
        return done.length() == 0 ? "Nothing to apply" : "Applied " + done;
    }

    /** Copies a look file someone shared into your list. */
    static File importFrom(Context c, InputStream in) throws IOException, JSONException {
        File f = new File(dir(c), System.currentTimeMillis() + ".canopylook");
        try (OutputStream out = new FileOutputStream(f)) {
            byte[] buf = new byte[16384];
            long total = 0;
            for (int n; (n = in.read(buf)) > 0; ) {
                total += n;
                if (total > 40L * 1024 * 1024) throw new IOException("look file too large");
                out.write(buf, 0, n);
            }
        }
        try {
            JSONObject o = new JSONObject(new String(entry(f, "look.json"), StandardCharsets.UTF_8));
            if (!FORMAT.equals(o.optString("format"))) throw new IOException("not a Canopy look");
        } catch (IOException | JSONException e) {
            CrashLog.fileStep(f.delete(), "bad look file");
            throw e;
        }
        return f;
    }

    static void copy(File f, OutputStream out) throws IOException {
        try (InputStream in = new FileInputStream(f)) {
            byte[] buf = new byte[16384];
            for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
        }
    }
}
