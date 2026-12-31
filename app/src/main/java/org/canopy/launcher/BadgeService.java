/*
 * Copyright 2026 The Canopy Launcher authors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package org.canopy.launcher;

import android.app.Notification;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

import java.util.HashMap;
import java.util.Map;

/**
 * Notification dots / counts on icons (Nova "notification badges", Microsoft Launcher "badges").
 * Package names and counts are kept, in memory. For the app menus (long-press an app), each notification's
 * title and text are kept too — in memory only, never saved or sent anywhere. Both can be
 * turned off in settings.
 */
public class BadgeService extends NotificationListenerService {
    private static BadgeService instance;
    /** The one place that changes it (instance code calls this instead of writing the shared field). */
    static synchronized void setInstance(BadgeService v) { instance = v; }

    /** Counting reads every notification again: once per burst (a download updates its notification many times a second). */
    private final Runnable count = new Runnable() {
        @Override public void run() {
            if (instance == BadgeService.this) App.IO.execute(new Runnable() { @Override public void run() { recount(); } }); // a big answer from Android: off the main thread
        }
    };
    private boolean stale;
    /** While you're in other apps or the screen is off nobody sees the dots: they are counted once, when you come home. */
    private void recountSoon() {
        if (!LagMonitor.foreground) { stale = true; return; }
        if (!App.MAIN.hasCallbacks(count)) App.MAIN.postDelayed(count, 250);
    }

    /** The home screen is back. */
    static void home() {
        BadgeService s = instance;
        if (s != null && s.stale) { s.stale = false; App.MAIN.removeCallbacks(s.count); s.count.run(); }
    }

    @Override public void onListenerConnected() { setInstance(this); recountSoon(); MusicHistory.start(this); }

    /** Opened from an app menu: dismiss it like the notification shade does. */
    static void dismiss(String key) {
        try { if (instance != null && key != null) instance.cancelNotification(key); } catch (Exception ignored) { CrashLog.quiet(ignored); }
    }
    @Override public void onNotificationPosted(StatusBarNotification sbn) {
        BatteryLog.count(BatteryLog.NOTIFICATION);
        if (sbn == null || sbn.isOngoing()) return; // never counted, never in the history
        try { NotifHistory.record(this, sbn); } catch (Throwable ignored) { CrashLog.quiet(ignored); }
        recountSoon();
    }
    @Override public void onNotificationRemoved(StatusBarNotification sbn) { if (sbn == null || !sbn.isOngoing()) recountSoon(); }
    @Override public void onListenerDisconnected() { setInstance(null); MusicHistory.stop(); post(new HashMap<String, Integer>()); }

    private synchronized void recount() { // one at a time: the newest count is the one that stays
        final Map<String, Integer> m = new HashMap<>();
        boolean menu = Prefs.sp(this).getBoolean("menu_notifications", true);
        final Map<String, java.util.List<Badges.Note>> notes = new HashMap<>();
        try {
            StatusBarNotification[] all = getActiveNotifications();
            if (all != null) for (StatusBarNotification n : all) {
                if (!n.isClearable() || n.isOngoing()) continue;
                Notification no = n.getNotification();
                if ((no.flags & Notification.FLAG_GROUP_SUMMARY) != 0) continue;
                int add = no.number > 0 ? no.number : 1;
                Integer cur = m.get(n.getPackageName());
                m.put(n.getPackageName(), (cur == null ? 0 : cur) + add);
                if (menu && no.extras != null) {
                    CharSequence t = no.extras.getCharSequence(Notification.EXTRA_TITLE), x = no.extras.getCharSequence(Notification.EXTRA_TEXT);
                    if ((t != null || x != null) && no.visibility != Notification.VISIBILITY_SECRET) {
                        java.util.List<Badges.Note> l = notes.get(n.getPackageName());
                        if (l == null) { l = new java.util.ArrayList<>(); notes.put(n.getPackageName(), l); }
                        l.add(new Badges.Note(n.getKey(), t == null ? "" : t.toString(), x == null ? "" : x.toString().replace('\n', ' '),
                                no.contentIntent, (no.flags & Notification.FLAG_AUTO_CANCEL) != 0, n.getPostTime()));
                    }
                }
            }
        } catch (RuntimeException ignored) { CrashLog.quiet(ignored); }
        for (java.util.List<Badges.Note> l : notes.values()) java.util.Collections.sort(l, detached1());
        App.MAIN.post(detached2(notes));
        post(m);
    }

    private static void post(final Map<String, Integer> m) {
        App.MAIN.post(new Runnable() { @Override public void run() { Badges.set(m); } });
    }

    /** Made in a static method so it holds no reference to the outer object. */
    private static java.util.Comparator<Badges.Note> detached1() {
        return new java.util.Comparator<Badges.Note>() {
            @Override public int compare(Badges.Note a, Badges.Note b) { return Long.compare(b.when, a.when); }
        };
    }

    /** Made in a static method so it holds no reference to the outer object. */
    private static Runnable detached2(final Map<String, java.util.List<Badges.Note>> notes) {
        return new Runnable() { @Override public void run() { Badges.setNotes(notes); } };
    }
}
