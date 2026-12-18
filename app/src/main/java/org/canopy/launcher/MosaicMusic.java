/*
 * Copyright 2026 The Canopy Launcher authors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package org.canopy.launcher;

import android.content.ComponentName;
import android.content.Context;
import android.media.browse.MediaBrowser;
import android.media.session.MediaController;

import java.util.ArrayList;
import java.util.List;

/**
 * Mosaic's music, read and played through its media browser (the same lists Android Auto shows):
 * playlists and mixes, albums, artists, songs. Music keeps playing in Mosaic, in the background.
 * Connected only while the Mosaic page needs it.
 */
final class MosaicMusic {
    private MosaicMusic() { }

    static final String PKG = "com.grove.music";
    private static final java.util.Random RANDOM = new java.util.Random();
    private static MediaBrowser browser;
    private static MediaController controller;
    private static final List<Runnable> waiting = new ArrayList<>();

    interface Children { void onChildren(List<MediaBrowser.MediaItem> items, String error); }

    /** Runs r once connected to Mosaic (main thread). */
    static synchronized void whenReady(Context c, Runnable r) {
        if (controller != null && browser != null && browser.isConnected()) { r.run(); return; }
        waiting.add(r);
        if (browser != null) return;
        final Context app = c.getApplicationContext();
        browser = new MediaBrowser(app, new ComponentName(PKG, PKG + ".PlaybackService"), new MediaBrowser.ConnectionCallback() {
            @Override public void onConnected() {
                MediaBrowser b = browser;
                if (b == null) return;
                controller = new MediaController(app, b.getSessionToken());
                List<Runnable> now = new ArrayList<>(waiting);
                waiting.clear();
                for (Runnable w : now) w.run();
            }
            @Override public void onConnectionFailed() { fail(app, "Mosaic's music isn't available"); }
            @Override public void onConnectionSuspended() { controller = null; browser = null; }
        }, null);
        try { browser.connect(); } catch (RuntimeException e) { CrashLog.quiet(e); fail(app, "Couldn't reach Mosaic"); }
    }

    private static synchronized void fail(Context c, String why) {
        browser = null;
        controller = null;
        if (!waiting.isEmpty()) Ui.toast(c, why);
        waiting.clear();
    }

    /** The page was left: let go of Mosaic (music keeps playing there). */
    static synchronized void release() {
        MediaBrowser b = browser;
        browser = null;
        controller = null;
        waiting.clear();
        if (b != null) try { b.disconnect(); } catch (RuntimeException e) { CrashLog.quiet(e); }
    }

    /** The items inside a list ("root", "albums", "al:12", …). */
    static void children(Context c, final String parent, final Children out) {
        whenReady(c, new Runnable() {
            @Override public void run() {
                final MediaBrowser b = browser;
                if (b == null) { out.onChildren(new ArrayList<MediaBrowser.MediaItem>(), "not connected"); return; }
                String id = "root".equals(parent) ? b.getRoot() : parent;
                b.subscribe(id, new MediaBrowser.SubscriptionCallback() {
                    @Override public void onChildrenLoaded(String p, List<MediaBrowser.MediaItem> items) {
                        try { b.unsubscribe(p); } catch (RuntimeException e) { CrashLog.quiet(e); }
                        out.onChildren(items, null);
                    }
                    @Override public void onError(String p) { out.onChildren(new ArrayList<MediaBrowser.MediaItem>(), "Mosaic couldn't list " + p); }
                });
            }
        });
    }

    /** Plays a song (its list plays on from there) — ids like "al:12::345" or "canopy:dial::345". */
    static void play(final Context c, final String mediaId) {
        whenReady(c, new Runnable() {
            @Override public void run() {
                MediaController mc = controller;
                if (mc == null) return;
                try { mc.getTransportControls().playFromMediaId(mediaId, null); }
                catch (RuntimeException e) { CrashLog.quiet(e); Ui.toast(c, "Mosaic didn't start playing"); }
            }
        });
    }

    /** Shuffle: starts the list at a random song. */
    static void shuffle(final Context c, final List<MediaBrowser.MediaItem> items) {
        if (items.isEmpty()) return;
        final MediaBrowser.MediaItem pick = items.get(RANDOM.nextInt(items.size()));
        whenReady(c, new Runnable() {
            @Override public void run() {
                MediaController mc = controller;
                if (mc == null) return;
                try { mc.getTransportControls().playFromMediaId(pick.getMediaId(), null); }
                catch (RuntimeException e) { CrashLog.quiet(e); }
            }
        });
    }
}
