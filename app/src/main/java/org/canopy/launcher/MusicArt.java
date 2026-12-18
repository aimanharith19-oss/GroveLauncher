package org.canopy.launcher;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;

/**
 * Pictures for the feed's music list. Song covers: saved from any player that showed the song,
 * else looked up online (Deezer, then iTunes). Artist photos: GroveMedia, else Deezer.
 * Everything found is kept on disk; a miss is remembered for a week so nothing is asked twice.
 * Call off the main thread.
 */
final class MusicArt {
    private MusicArt() { }

    private static final long RETRY = 7L * 24 * 3600 * 1000;

    static File artistFile(Context c, String name) {
        String k = name.trim().toLowerCase(java.util.Locale.ROOT);
        return new File(new File(c.getFilesDir(), "music_art"), "artist_" + Integer.toHexString(k.hashCode()) + "_" + k.length() + ".jpg");
    }

    static Bitmap song(Context c, String key, String title, String artist) {
        File f = MusicHistory.artFile(c, key);
        Bitmap b = decode(f);
        if (b != null || recentMiss(f)) return b;
        String url = null;
        try {
            String q = URLEncoder.encode((artist == null ? "" : artist + " ") + title, "UTF-8");
            org.json.JSONArray d = new org.json.JSONObject(get("https://api.deezer.com/search?limit=1&q=" + q)).optJSONArray("data");
            if (d != null && d.length() > 0) url = d.getJSONObject(0).getJSONObject("album").optString("cover_medium", null);
        } catch (Throwable ignored) { CrashLog.quiet(ignored); }
        if (url == null || url.isEmpty()) try {
            String q = URLEncoder.encode((artist == null ? "" : artist + " ") + title, "UTF-8");
            org.json.JSONArray r = new org.json.JSONObject(get("https://itunes.apple.com/search?entity=song&limit=1&term=" + q)).optJSONArray("results");
            if (r != null && r.length() > 0) url = r.getJSONObject(0).optString("artworkUrl100", "").replace("100x100", "300x300");
        } catch (Throwable ignored) { CrashLog.quiet(ignored); }
        return save(f, url);
    }

    static Bitmap artist(Context c, String name) {
        File f = artistFile(c, name);
        Bitmap b = decode(f);
        if (b != null || recentMiss(f)) return b;
        String url = null;
        try {
            String q = URLEncoder.encode(name, "UTF-8");
            org.json.JSONArray d = new org.json.JSONObject(get("https://api.deezer.com/search/artist?limit=1&q=" + q)).optJSONArray("data");
            if (d != null && d.length() > 0) url = d.getJSONObject(0).optString("picture_medium", null);
            if (url != null && url.contains("/artist//")) url = null; // Deezer's blank placeholder
        } catch (Throwable ignored) { CrashLog.quiet(ignored); }
        return save(f, url);
    }

    /** Keeps a picture found elsewhere (e.g. GroveMedia's artist photo) so the next look is instant. */
    static void keep(File f, Bitmap b) {
        if (b == null) return;
        try {
            //noinspection ResultOfMethodCallIgnored
            CrashLog.fileStep(f.getParentFile().mkdirs(), "mkdirs");
            FileOutputStream o = new FileOutputStream(f);
            b.compress(Bitmap.CompressFormat.JPEG, 85, o);
            o.close();
        } catch (Throwable ignored) { CrashLog.quiet(ignored); }
    }

    private static Bitmap decode(File f) {
        return f.exists() && f.length() > 0 ? BitmapFactory.decodeFile(f.getPath()) : null;
    }

    private static boolean recentMiss(File f) {
        File m = new File(f.getPath() + ".none");
        return m.exists() && System.currentTimeMillis() - m.lastModified() < RETRY;
    }

    private static Bitmap save(File f, String url) {
        Bitmap b = null;
        if (url != null && !url.isEmpty()) try {
            byte[] bytes = bytes(url);
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(bytes, 0, bytes.length, o);
            int s = 1;
            while (o.outWidth / (s * 2) >= 192 && o.outHeight / (s * 2) >= 192) s *= 2;
            o.inJustDecodeBounds = false;
            o.inSampleSize = s;
            b = BitmapFactory.decodeByteArray(bytes, 0, bytes.length, o);
        } catch (Throwable ignored) { CrashLog.quiet(ignored); }
        try {
            //noinspection ResultOfMethodCallIgnored
            CrashLog.fileStep(f.getParentFile().mkdirs(), "mkdirs");
            File miss = new File(f.getPath() + ".none");
            if (b == null) { new FileOutputStream(miss).close(); return null; }
            //noinspection ResultOfMethodCallIgnored
            CrashLog.fileStep(miss.delete(), "delete");
        } catch (Throwable ignored) { CrashLog.quiet(ignored); }
        keep(f, b);
        return b;
    }

    private static String get(String url) throws Exception { return new String(bytes(url), "UTF-8"); }

    private static byte[] bytes(String url) throws Exception {
        HttpURLConnection h = (HttpURLConnection) new URL(url).openConnection();
        h.setConnectTimeout(8000);
        h.setReadTimeout(10000);
        h.setRequestProperty("User-Agent", "Canopy");
        try (InputStream in = h.getInputStream()) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n, total = 0;
            while ((n = in.read(buf)) > 0) { out.write(buf, 0, n); if ((total += n) > 4 << 20) break; }
            return out.toByteArray();
        } finally { h.disconnect(); }
    }
}
