/*
 * Copyright 2026 The Canopy Launcher authors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package org.canopy.launcher;

import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.util.Calendar;
import java.util.Iterator;
import java.util.Map;

/** Mosaic's answer for the feed card, kept on the phone: the card shows at once and survives a time Mosaic can't answer. */
final class MosaicStats {
    final ContentValues values;
    final Bitmap song, artist;
    final long when;

    MosaicStats(ContentValues values, Bitmap song, Bitmap artist, long when) {
        this.values = values;
        this.song = song;
        this.artist = artist;
        this.when = when;
    }

    String signature() { return new java.util.TreeMap<>(asMap()) + "|" + (song != null) + (artist != null); }

    private Map<String, String> asMap() {
        Map<String, String> m = new java.util.HashMap<>();
        for (Map.Entry<String, Object> e : values.valueSet()) if (e.getValue() != null) m.put(e.getKey(), e.getValue().toString());
        return m;
    }

    private static SharedPreferences sp(Context c) { return c.getSharedPreferences("mosaic_stats", Context.MODE_PRIVATE); }
    private static File art(Context c, String period, String what) { return new File(new File(c.getFilesDir(), "mosaic_art"), period + "_" + what + ".jpg"); }

    /** Off the main thread. */
    void save(Context c, String period) {
        sp(c).edit().putString(period, new JSONObject(asMap()).toString()).putLong(period + "_at", when).apply();
        keep(art(c, period, "song"), song);
        keep(art(c, period, "artist"), artist);
    }

    private static void keep(File f, Bitmap b) {
        if (b != null) MusicArt.keep(f, b);
        else if (f.exists()) CrashLog.fileStep(f.delete(), "delete"); // never last month's cover beside this month's song
    }

    /** The last answer for this period, or null (also when the day, month or year it was about is over). Off the main thread. */
    static MosaicStats saved(Context c, String period) {
        long at = Prefs.getLong(sp(c), period + "_at", 0);
        String json = sp(c).getString(period, null);
        if (json == null || !stillThat(period, at)) return null;
        try {
            JSONObject o = new JSONObject(json);
            ContentValues v = new ContentValues();
            for (Iterator<String> i = o.keys(); i.hasNext(); ) { String k = i.next(); v.put(k, o.getString(k)); }
            return new MosaicStats(v, BitmapFactory.decodeFile(art(c, period, "song").getPath()), BitmapFactory.decodeFile(art(c, period, "artist").getPath()), at);
        } catch (JSONException e) { CrashLog.quiet(e); return null; }
    }

    static boolean stillThat(String period, long at) {
        if ("all".equals(period)) return true;
        Calendar a = Calendar.getInstance(), b = Calendar.getInstance();
        a.setTimeInMillis(at);
        if (a.get(Calendar.YEAR) != b.get(Calendar.YEAR)) return false;
        if ("year".equals(period)) return true;
        return "month".equals(period) ? a.get(Calendar.MONTH) == b.get(Calendar.MONTH) : a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR);
    }
}
