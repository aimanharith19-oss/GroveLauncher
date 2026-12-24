/*
 * Copyright 2026 The Canopy Launcher authors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package org.canopy.launcher;

import android.content.Context;
import android.net.Uri;
import android.os.Bundle;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Ad & tracker blocking now belongs to Bastion (its web tab holds the filter lists, your rules and the log).
 * This only asks it, remembering the answers so pages stay quick. Without Bastion nothing is blocked.
 */
public final class AdBlock {
    private AdBlock() { }

    private static final Map<String, Boolean> cache = new LinkedHashMap<String, Boolean>(256, 0.75f, true) {
        @Override protected boolean removeEldestEntry(Entry<String, Boolean> e) { return size() > 2000; }
    };

    public static boolean enabled(Context c) { return Prefs.sp(c).getBoolean("web_adblock", true) && Guard.active(c); }

    /** On the main thread only an answer already known counts (asking takes too long); the question is then asked for next time. */
    public static boolean shouldBlock(final Context c, final String host, final String pageHost) {
        if (host == null || !enabled(c)) return false;
        String key = host + "|" + pageHost;
        synchronized (cache) { Boolean v = cache.get(key); if (v != null) return v; }
        if (android.os.Looper.getMainLooper().isCurrentThread()) {
            App.IO.execute(new Runnable() { @Override public void run() { shouldBlock(c, host, pageHost); } });
            return false;
        }
        Bundle b = Guard.check(c, "https://" + host + "/", pageHost, false, "popup");
        if (b == null) return false;
        boolean r = b.getBoolean("block");
        synchronized (cache) { cache.put(key, r); }
        return r;
    }

    /** Tells Bastion a page was opened, for its web tab → History. */
    public static void visit(final Context c, final String url, final String title) {
        if (!Guard.active(c)) return;
        App.IO.execute(new Runnable() {
            @Override public void run() {
                Bundle x = new Bundle();
                x.putString("title", title);
                Guard.call(c, "visit", url, x);
            }
        });
    }
}
