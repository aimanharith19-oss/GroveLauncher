/*
 * Copyright 2026 The Canopy Launcher authors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package org.canopy.launcher;

import android.content.ComponentName;
import android.content.Context;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.os.Handler;
import android.os.Looper;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Learns the music you listen to most, for the feed's "Your music" card. It watches what's playing in any
 * music app (Spotify, YouTube Music, etc.) through Android's media sessions — available because Canopy has
 * notification access — and counts a song once it has played for 30 seconds. Only music: video apps (YouTube,
 * Netflix, TikTok…), browsers and anything marked as a movie are ignored. The history (song, artist, app,
 * play count, last played) stays in a file on this device; nothing is sent anywhere. Clear it in the card.
 */
public final class MusicHistory {
    private MusicHistory() { }

    public static final class Track {
        String key = "", title = "", artist = "", pkg = "";
        int plays;
        long last;
    }

    public interface Listener { void onMusicChanged(); }

    private static final long COUNT_AFTER = 30_000L, WINDOW = 30L * 24 * 3600 * 1000;
    private static final int MAX = 400;
    private static final Handler H = new Handler(Looper.getMainLooper());
    private static final Map<String, Track> tracks = new LinkedHashMap<>();
    private static final List<Listener> listeners = new ArrayList<>();
    private static boolean loaded;
    private static Context app;
    private static MediaSessionManager msm;
    private static final List<MediaController> controllers = new ArrayList<>();
    private static final Map<MediaController, MediaController.Callback> callbacks = new HashMap<>();
    private static MediaController current;
    private static String candidate, lastCounted;

    private static final MediaSessionManager.OnActiveSessionsChangedListener SESSIONS = new MediaSessionManager.OnActiveSessionsChangedListener() {
        @Override public void onActiveSessionsChanged(List<MediaController> list) { setControllers(list); }
    };

    private static final Runnable COUNT = new Runnable() {
        @Override public void run() {
            MediaController c = current;
            if (c == null || !playing(c) || !isMusic(c) || candidate == null || !candidate.equals(keyOf(c))) return;
            record(c);
            lastCounted = candidate;
        }
    };

    // ------------------------------------------------------------------ watching (started by the notification listener)

    static void start(Context svc) {
        app = svc.getApplicationContext();
        load();
        try {
            msm = (MediaSessionManager) svc.getSystemService(Context.MEDIA_SESSION_SERVICE);
            ComponentName cn = new ComponentName(svc, BadgeService.class);
            msm.addOnActiveSessionsChangedListener(SESSIONS, cn, H);
            final MediaSessionManager m = msm;
            final ComponentName c2 = cn;
            App.IO.execute(new Runnable() { // the first list is a binder call (120 ms+ on some phones): not on the main thread
                @Override public void run() {
                    try {
                        final List<MediaController> l = m.getActiveSessions(c2);
                        H.post(new Runnable() { @Override public void run() { setControllers(l); } });
                    } catch (Throwable ignored) { }
                }
            });
        } catch (Throwable t) { msm = null; }
    }

    static void stop() {
        try { if (msm != null) msm.removeOnActiveSessionsChangedListener(SESSIONS); } catch (Throwable ignored) { }
        msm = null;
        setControllers(new ArrayList<MediaController>());
    }

    public static boolean watching() { return msm != null; }

    private static void setControllers(List<MediaController> list) {
        for (Map.Entry<MediaController, MediaController.Callback> e : callbacks.entrySet()) {
            try { e.getKey().unregisterCallback(e.getValue()); } catch (Throwable ignored) { }
        }
        callbacks.clear();
        controllers.clear();
        if (list != null) for (final MediaController c : list) {
            if (app != null && app.getPackageName().equals(c.getPackageName())) continue; // Canopy's own web tabs
            MediaController.Callback cb = new MediaController.Callback() {
                // the callbacks hand us the new state: kept, so nothing asks the player again on the main thread
                @Override public void onPlaybackStateChanged(PlaybackState s) { if (s != null) STATES.put(c, s); else STATES.remove(c); update(); }
                @Override public void onMetadataChanged(MediaMetadata m) { if (m != null) { METAS.put(c, m); artFromPlayer(m); } else METAS.remove(c); update(); }
                @Override public void onAudioInfoChanged(MediaController.PlaybackInfo pi) { TYPES.put(c, typeOf(pi)); update(); }
                @Override public void onSessionDestroyed() { STATES.remove(c); METAS.remove(c); update(); }
            };
            try { c.registerCallback(cb, H); } catch (Throwable t) { continue; }
            callbacks.put(c, cb);
            controllers.add(c);
        }
        STATES.keySet().retainAll(controllers);
        METAS.keySet().retainAll(controllers);
        TYPES.keySet().retainAll(controllers);
        // first look at each player off the main thread (each question to a player app can take 100 ms - 1.5 s)
        final List<MediaController> snap = new ArrayList<>(controllers);
        App.IO.execute(new Runnable() {
            @Override public void run() {
                for (MediaController c : snap) {
                    try {
                        PlaybackState s = c.getPlaybackState(); if (s != null) STATES.put(c, s);
                        MediaMetadata m = c.getMetadata(); if (m != null) METAS.put(c, m);
                        TYPES.put(c, typeOf(c.getPlaybackInfo()));
                    } catch (Throwable ignored) { }
                }
                H.post(new Runnable() { @Override public void run() { update(); } });
            }
        });
        update();
    }

    private static final Map<MediaController, PlaybackState> STATES = new java.util.concurrent.ConcurrentHashMap<>();
    private static final Map<MediaController, MediaMetadata> METAS = new java.util.concurrent.ConcurrentHashMap<>();
    private static final Map<MediaController, Integer> TYPES = new java.util.concurrent.ConcurrentHashMap<>();

    private static int typeOf(MediaController.PlaybackInfo pi) {
        try { if (pi != null && pi.getAudioAttributes() != null) return pi.getAudioAttributes().getContentType(); } catch (Throwable ignored) { }
        return -1;
    }

    /** The player's last known state / song (never asks the player app, so it is instant). */
    public static PlaybackState stateOf(MediaController c) { return c == null ? null : STATES.get(c); }
    public static MediaMetadata metaOf(MediaController c) { return c == null ? null : METAS.get(c); }

    // ------------------------------------------------------------------ music only, no video

    /** Video apps and browsers: never counted, never shown. */
    private static final java.util.Set<String> VIDEO = new java.util.HashSet<>(java.util.Arrays.asList(
            "com.google.android.youtube", "com.google.android.apps.youtube.kids", "app.revanced.android.youtube",
            "app.rvx.android.youtube", "com.vanced.android.youtube", "org.schabi.newpipe", "free.rm.skytube.oss",
            "com.netflix.mediaclient", "com.amazon.avod.thirdpartyclient", "com.disney.disneyplus", "com.hbo.hbonow",
            "com.wbd.stream", "com.hulu.plus", "com.apple.atve.androidtv.appletv", "com.google.android.videos",
            "com.zhiliaoapp.musically", "com.ss.android.ugc.trill", "com.ss.android.ugc.aweme", "tv.twitch.android.app",
            "com.instagram.android", "com.facebook.katana", "com.facebook.lite", "com.twitter.android", "com.reddit.frontpage",
            "com.vimeo.android.videoapp", "com.dailymotion.dailymotion", "com.mxtech.videoplayer.ad", "com.mxtech.videoplayer.pro",
            "org.videolan.vlc", "is.xyz.mpv", "com.plexapp.android", "org.jellyfin.mobile", "com.viu.phone", "com.iqiyi.i18n",
            "com.tencent.qqlivei18n", "com.bilibili.app.in", "tv.danmaku.bili", "com.snapchat.android",
            "com.android.chrome", "com.chrome.beta", "com.brave.browser", "org.mozilla.firefox", "com.microsoft.emmx",
            "com.sec.android.app.sbrowser", "com.opera.browser", "com.kiwibrowser.browser", "com.vivaldi.browser",
            "com.google.android.apps.photos", "com.google.android.apps.youtube.creator"));

    /** Apps that are for music, counted even if they don't say what they're playing is music. */
    private static final java.util.Set<String> MUSIC = new java.util.HashSet<>(java.util.Arrays.asList(
            "com.spotify.music", "com.google.android.apps.youtube.music", "app.revanced.android.apps.youtube.music",
            "com.apple.android.music", "com.amazon.mp3", "deezer.android.app", "com.aspiro.tidal", "com.soundcloud.android",
            "com.joox.android", "com.joox.android.lite", "com.shazam.android", "com.pandora.android", "com.qobuz.music",
            "com.anghami", "com.gaana", "com.jio.media.jiobeats", "com.bsbportal.music", "com.maxmpz.audioplayer",
            "com.musixmatch.android.lyrify", "com.sec.android.app.music", "com.miui.player", "com.google.android.music",
            "com.samsung.android.app.music.chn", "code.name.monkey.retromusic", "com.kapp.youtube.final",
            "it.fast4x.rimusic", "com.zionhuang.music", "com.metrolist.music", "com.nubia.music", "cn.nubia.music",
            "com.zte.music", "com.oppo.music", "com.heytap.music", "com.vivo.music", "com.huawei.music",
            "com.audiomack", "com.napster.android", "com.melodis.midomiMusicIdentifier.freemium"));

    static boolean isVideoApp(String pkg) { return pkg == null || VIDEO.contains(pkg); }

    /** Music, not video: known music apps, or an app that marks its audio as music — never video apps. */
    private static boolean isMusic(MediaController c) {
        String pkg = c.getPackageName();
        if (isVideoApp(pkg)) return false;
        Integer t = TYPES.get(c);
        int type = t == null ? -1 : t;
        if (type == android.media.AudioAttributes.CONTENT_TYPE_MOVIE) return false;
        if (MUSIC.contains(pkg)) return true;
        if (type == android.media.AudioAttributes.CONTENT_TYPE_MUSIC) return true;
        // other apps: only songs that name an artist and look like a song length (not a long video)
        MediaMetadata m = METAS.get(c);
        if (m == null) return false;
        String a = artist(m);
        long dur = m.getLong(MediaMetadata.METADATA_KEY_DURATION);
        return a != null && !a.trim().isEmpty() && (dur <= 0 || dur < 15 * 60 * 1000L);
    }

    private static boolean playing(MediaController c) {
        PlaybackState s = STATES.get(c);
        return s != null && s.getState() == PlaybackState.STATE_PLAYING;
    }

    private static String keyOf(MediaController c) { return keyOf(METAS.get(c)); }

    /** Any player showing a song from your history lends its cover, if we don't have one yet. */
    private static void artFromPlayer(MediaMetadata m) {
        if (app == null) return;
        String k = keyOf(m);
        if (k != null && tracks.containsKey(k) && !artFile(app, k).exists()) saveArt(m, k);
    }

    static String keyOf(MediaMetadata m) {
        if (m == null) return null;
        String t = title(m), a = artist(m);
        if (t == null || t.trim().isEmpty()) return null;
        return (t.trim() + "\u0001" + (a == null ? "" : a.trim())).toLowerCase(java.util.Locale.ROOT);
    }

    static String title(MediaMetadata m) {
        CharSequence t = m.getText(MediaMetadata.METADATA_KEY_TITLE);
        if (t == null) t = m.getText(MediaMetadata.METADATA_KEY_DISPLAY_TITLE);
        return t == null ? null : t.toString();
    }

    static String artist(MediaMetadata m) {
        CharSequence a = m.getText(MediaMetadata.METADATA_KEY_ARTIST);
        if (a == null) a = m.getText(MediaMetadata.METADATA_KEY_ALBUM_ARTIST);
        if (a == null) a = m.getText(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE);
        return a == null ? null : a.toString();
    }

    private static void update() {
        MediaController pick = null;
        for (MediaController c : controllers) if (playing(c) && METAS.get(c) != null && isMusic(c)) { pick = c; break; }
        if (pick == null) for (MediaController c : controllers) if (METAS.get(c) != null && isMusic(c)) { pick = c; break; }
        current = pick;
        String k = pick != null && playing(pick) ? keyOf(pick) : null;
        if (k == null) { H.removeCallbacks(COUNT); candidate = null; }
        else if (!k.equals(candidate)) {
            candidate = k;
            H.removeCallbacks(COUNT);
            if (!k.equals(lastCounted)) H.postDelayed(COUNT, COUNT_AFTER);
        }
        // Players report their position many times a second; the feed only needs to hear when the song,
        // the player or play/pause changes (it rebuilt the music card on every report, even with the screen off).
        // Mosaic's players (music and video) for the Media tab: told when either changes song/video or play/pause
        StringBuilder ms = new StringBuilder();
        for (MediaController c : controllers) if (MOSAIC.equals(c.getPackageName())) {
            MediaMetadata m = METAS.get(c);
            ms.append(System.identityHashCode(c)).append(m != null ? m.getString(MediaMetadata.METADATA_KEY_TITLE) : "").append(playing(c)).append('|');
        }
        if (!ms.toString().equals(mosaicSig)) {
            mosaicSig = ms.toString();
            for (Runnable r : new ArrayList<>(mosaicListeners)) H.post(r);
        }
        String sig = pick == null ? "" : System.identityHashCode(pick) + "|" + keyOf(pick) + "|" + playing(pick);
        if (sig.equals(lastSig)) return;
        lastSig = sig;
        notifyListeners();
    }
    private static String lastSig;

    /** What's playing (or paused) right now, if any. */
    static MediaController current() { return current; }

    // ------------------------------------------------------------------ history

    private static File file(Context c) { return new File(c.getFilesDir(), "music_history.tsv"); }

    /** Small album cover saved for a song when it is counted. */
    public static File artFile(Context c, String key) {
        return new File(new File(c.getFilesDir(), "music_art"), Integer.toHexString(key.hashCode()) + "_" + key.length() + ".jpg");
    }

    private static void saveArt(MediaMetadata m, String key) {
        if (app == null) return;
        android.graphics.Bitmap bm = m.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);
        if (bm == null) bm = m.getBitmap(MediaMetadata.METADATA_KEY_ART);
        if (bm == null) bm = m.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON);
        if (bm == null || bm.isRecycled()) return;
        final File f = artFile(app, key);
        int w = bm.getWidth(), h = bm.getHeight(), side = Math.min(w, h);
        if (side <= 0) return;
        android.graphics.Bitmap sq;
        try {
            float sc = Math.min(1f, 192f / side);
            android.graphics.Matrix mx = new android.graphics.Matrix();
            mx.setScale(sc, sc);
            sq = android.graphics.Bitmap.createBitmap(bm, (w - side) / 2, (h - side) / 2, side, side, mx, true);
        } catch (Throwable t) { return; }
        final android.graphics.Bitmap out = sq;
        App.IO.execute(new Runnable() {
            @Override public void run() {
                try {
                    //noinspection ResultOfMethodCallIgnored
                    CrashLog.fileStep(f.getParentFile().mkdirs(), "mkdirs");
                    File tmp = new File(f.getPath() + ".tmp");
                    try (FileOutputStream o = new FileOutputStream(tmp)) { // closed even when something fails
                    out.compress(android.graphics.Bitmap.CompressFormat.JPEG, 85, o);
                    }
                    //noinspection ResultOfMethodCallIgnored
                    CrashLog.fileStep(tmp.renameTo(f), "renameTo");
                } catch (java.io.IOException | RuntimeException ignored) { }
            }
        });
    }

    private static void deleteArt(Context c) {
        File[] fs = new File(c.getFilesDir(), "music_art").listFiles();
        if (fs != null) for (File f : fs) //noinspection ResultOfMethodCallIgnored
            CrashLog.fileStep(f.delete(), "delete");
    }

    private static synchronized void load() {
        if (loaded || app == null) return;
        loaded = true;
        File f = file(app);
        if (!f.exists()) return;
        boolean dropped = false;
        try {
            try (BufferedReader br = new BufferedReader(new InputStreamReader(new FileInputStream(f), "UTF-8"))) { // closed even when something fails
            String line;
            while ((line = br.readLine()) != null) {
                String[] p = line.split("\t", -1);
                if (p.length < 6) continue;
                Track t = new Track();
                t.key = p[0]; t.title = p[1]; t.artist = p[2]; t.pkg = p[3];
                t.plays = Integer.parseInt(p[4]);
                t.last = Long.parseLong(p[5]);
                if (isVideoApp(t.pkg)) { dropped = true; continue; } // counted by an older version: videos are left out now
                tracks.put(t.key, t);
            }
            }
        } catch (java.io.IOException | RuntimeException ignored) { }
        if (dropped) save();
    }

    /** Lets the feed read the history even before the notification listener has started. */
    public static synchronized void ensureLoaded(Context c) {
        if (app == null) app = c.getApplicationContext();
        load();
    }

    private static int version;
    /** Changes whenever the play history changes (a song counted, history cleared or loaded). */
    public static int signature() { return version + tracks.size() * 1000; }

    private static void record(MediaController c) {
        version++;
        MediaMetadata m = METAS.get(c);
        String k = keyOf(c);
        if (m == null || k == null) return;
        Track t = tracks.remove(k);
        if (t == null) { t = new Track(); t.key = k; }
        t.title = clean(title(m));
        t.artist = clean(artist(m));
        t.pkg = c.getPackageName();
        t.plays++;
        t.last = System.currentTimeMillis();
        tracks.put(k, t); // most recent at the end
        saveArt(m, k);
        while (tracks.size() > MAX) { // forget the least-played old songs
            Track worst = null;
            for (Track x : tracks.values()) if (worst == null || x.plays < worst.plays || (x.plays == worst.plays && x.last < worst.last)) worst = x;
            tracks.remove(worst.key);
            //noinspection ResultOfMethodCallIgnored
            CrashLog.fileStep(artFile(app, worst.key).delete(), "delete");
        }
        save();
        notifyListeners();
    }

    private static String clean(String s) { return s == null ? "" : s.replace('\t', ' ').replace('\n', ' ').trim(); }

    private static void save() {
        if (app == null) return;
        final List<Track> copy = new ArrayList<>(tracks.values());
        final File f = file(app);
        App.IO.execute(new Runnable() {
            @Override public void run() {
                try {
                    File tmp = new File(f.getPath() + ".tmp");
                    try (Writer w = new OutputStreamWriter(new FileOutputStream(tmp), "UTF-8")) { // closed even when something fails
                    for (Track t : copy) w.write(t.key + "\t" + t.title + "\t" + t.artist + "\t" + t.pkg + "\t" + t.plays + "\t" + t.last + "\n");
                    }
                    //noinspection ResultOfMethodCallIgnored
                    CrashLog.fileStep(tmp.renameTo(f), "renameTo");
                } catch (java.io.IOException | RuntimeException ignored) { }
            }
        });
    }

    public static void clear(Context c) {
        version++;
        tracks.clear();
        lastCounted = null;
        //noinspection ResultOfMethodCallIgnored
        CrashLog.fileStep(file(c).delete(), "delete");
        deleteArt(c);
        notifyListeners();
    }

    /** Your most played songs in the last 30 days. */
    public static List<Track> topTracks(int n) {
        long since = System.currentTimeMillis() - WINDOW;
        List<Track> l = new ArrayList<>();
        for (Track t : tracks.values()) if (t.last >= since) l.add(t);
        Collections.sort(l, new Comparator<Track>() {
            @Override public int compare(Track a, Track b) { return a.plays != b.plays ? b.plays - a.plays : Long.compare(b.last, a.last); }
        });
        return l.size() > n ? new ArrayList<>(l.subList(0, n)) : l;
    }

    /** Your most played artists in the last 30 days: {name, plays, app package of their latest song, key of their most played song}. */
    /** The apps you play music in most over the last 30 days (package names, most plays first). */
    public static List<String> topApps(int n) {
        long since = System.currentTimeMillis() - WINDOW;
        final Map<String, int[]> count = new HashMap<>();
        for (Track t : tracks.values()) {
            if (t.last < since || t.pkg == null || t.pkg.isEmpty()) continue;
            int[] c = count.get(t.pkg);
            if (c == null) count.put(t.pkg, c = new int[1]);
            c[0] += t.plays;
        }
        List<String> keys = new ArrayList<>(count.keySet());
        Collections.sort(keys, new Comparator<String>() {
            @Override public int compare(String a, String b) { return count.get(b)[0] - count.get(a)[0]; }
        });
        return keys.size() > n ? new ArrayList<>(keys.subList(0, n)) : keys;
    }

    public static List<String[]> topArtists(int n) {
        long since = System.currentTimeMillis() - WINDOW;
        final Map<String, int[]> count = new HashMap<>();
        Map<String, String[]> info = new HashMap<>();
        for (Track t : tracks.values()) {
            if (t.last < since || t.artist == null || t.artist.isEmpty()) continue;
            String k = t.artist.toLowerCase(java.util.Locale.ROOT);
            int[] c = count.get(k);
            if (c == null) { c = new int[1]; count.put(k, c); }
            c[0] += t.plays;
            String[] i = info.get(k);
            if (i == null) info.put(k, i = new String[]{t.artist, t.pkg, String.valueOf(t.last), t.key, String.valueOf(t.plays)});
            else {
                if (Long.parseLong(i[2]) < t.last) { i[0] = t.artist; i[1] = t.pkg; i[2] = String.valueOf(t.last); }
                if (Integer.parseInt(i[4]) < t.plays) { i[3] = t.key; i[4] = String.valueOf(t.plays); }
            }
        }
        List<String> keys = new ArrayList<>(count.keySet());
        Collections.sort(keys, new Comparator<String>() {
            @Override public int compare(String a, String b) { return count.get(b)[0] - count.get(a)[0]; }
        });
        List<String[]> out = new ArrayList<>();
        for (int i = 0; i < keys.size() && i < n; i++) {
            String[] in = info.get(keys.get(i));
            out.add(new String[]{in[0], String.valueOf(count.get(keys.get(i))[0]), in[1], in[3]});
        }
        return out;
    }

    static final String MOSAIC = "com.grove.music";
    private static String mosaicSig = "";
    private static final List<Runnable> mosaicListeners = new ArrayList<>();
    static void addMosaicListener(Runnable r) { if (!mosaicListeners.contains(r)) mosaicListeners.add(r); }
    static void removeMosaicListener(Runnable r) { mosaicListeners.remove(r); }

    /** Mosaic's player whose song / video has this title (main thread), or null. */
    static MediaController mosaicPlayer(String title) {
        MediaController any = null;
        for (MediaController c : controllers) if (MOSAIC.equals(c.getPackageName())) {
            MediaMetadata m = METAS.get(c);
            String t = m != null ? m.getString(MediaMetadata.METADATA_KEY_TITLE) : null;
            if (title != null && t != null && (t.equalsIgnoreCase(title) || t.toLowerCase(java.util.Locale.ROOT).contains(title.toLowerCase(java.util.Locale.ROOT)))) return c;
            if (any == null) any = c;
        }
        return title == null ? any : null;
    }

    static boolean isPlaying(MediaController c) { return c != null && playing(c); }

    public static void addListener(Listener l) { if (!listeners.contains(l)) listeners.add(l); }
    public static void removeListener(Listener l) { listeners.remove(l); }

    private static final Runnable NOTIFY = new Runnable() {
        @Override public void run() { for (Listener l : new ArrayList<>(listeners)) l.onMusicChanged(); }
    };

    /** Batched: some players report their state many times a second. */
    private static void notifyListeners() {
        H.removeCallbacks(NOTIFY);
        H.postDelayed(NOTIFY, 250);
    }
}
