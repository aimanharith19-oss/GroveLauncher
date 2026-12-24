package org.canopy.launcher;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * Notes that live in the feed and, like NotiNotes, as notifications. One list, kept in sync both ways:
 * editing in the feed updates the notification, editing from the notification updates the feed.
 */
public final class Notes {
    public static final class Note {
        long id;
        String text = "";
        boolean notify = true; // shown as a notification
        String key;            // its id in Scrigno, when linked
        boolean list;          // a Scrigno checklist: edited in Scrigno
    }

    static final String CHANNEL = "notes";
    static final String ACTION_DELETE = "org.canopy.launcher.NOTE_DELETE";
    private static final int BASE = 7000;
    /** Called when notes change outside the feed (notification, tile), so the feed card redraws. */
    static Runnable onExternalChange;
    /** The one place that changes it (instance code calls this instead of writing the shared field). */
    static synchronized void setOnExternalChange(Runnable v) { onExternalChange = v; }

    private Notes() {}

    private static SharedPreferences sp(Context c) { return c.getSharedPreferences("notes", Context.MODE_PRIVATE); }

    /** With Scrigno installed, the notes live there (see ScrignoLink); otherwise here. */
    public static List<Note> all(Context c) {
        if (ScrignoLink.on(c)) return ScrignoLink.notes(c);
        return local(c);
    }

    static List<Note> local(Context c) {
        List<Note> out = new ArrayList<>();
        SharedPreferences s = sp(c);
        if (!s.contains("list")) { // first run: bring over the old single note
            String old = c.getSharedPreferences("glance", Context.MODE_PRIVATE).getString("notes", "");
            if (old != null && !old.trim().isEmpty()) {
                Note n = new Note();
                n.id = System.currentTimeMillis();
                n.text = old;
                n.notify = false;
                out.add(n);
            }
            write(c, out);
            return out;
        }
        try {
            JSONArray a = new JSONArray(s.getString("list", "[]"));
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                Note n = new Note();
                n.id = o.optLong("id");
                n.text = o.optString("t", "");
                n.notify = o.optBoolean("n", true);
                out.add(n);
            }
        } catch (org.json.JSONException | RuntimeException ignored) { CrashLog.quiet(ignored); }
        return out;
    }

    /** Moved to Scrigno: out of Canopy's own list. */
    static void forgetLocal(Context c, Note gone) {
        List<Note> l = local(c);
        for (int i = l.size() - 1; i >= 0; i--) if (l.get(i).text.equals(gone.text)) { l.remove(i); break; }
        write(c, l);
    }

    private static void write(Context c, List<Note> l) {
        JSONArray a = new JSONArray();
        try { for (Note n : l) a.put(new JSONObject().put("id", n.id).put("t", n.text).put("n", n.notify)); } catch (org.json.JSONException | RuntimeException ignored) { CrashLog.quiet(ignored); }
        sp(c).edit().putString("list", a.toString()).apply();
    }

    /** Saves and re-posts the notifications. {@code fromFeed}: the feed made the change and is already up to date. */
    public static void save(Context c, List<Note> l, boolean fromFeed) {
        if (ScrignoLink.on(c)) { ScrignoLink.save(c, l); return; }
        write(c, l);
        sync(c, l);
        if (!fromFeed && onExternalChange != null) App.MAIN.post(onExternalChange);
    }

    public static Note find(List<Note> l, long id) {
        for (Note n : l) if (n.id == id) return n;
        return null;
    }

    public static Note add(Context c, String text, boolean fromFeed) {
        if (ScrignoLink.on(c)) {
            Note g = new Note();
            g.text = text == null ? "" : text;
            g.notify = false;
            ScrignoLink.add(c, g);
            return g;
        }
        List<Note> l = all(c);
        Note n = new Note();
        n.id = System.currentTimeMillis();
        n.text = text == null ? "" : text;
        l.add(0, n);
        save(c, l, fromFeed);
        return n;
    }

    public static void delete(Context c, long id, boolean fromFeed) {
        if (ScrignoLink.on(c)) { ScrignoLink.delete(c, id); return; }
        List<Note> l = all(c);
        Note n = find(l, id);
        if (n != null) l.remove(n);
        save(c, l, fromFeed);
        cancel(c, id);
    }

    public static void clear(Context c, boolean fromFeed) {
        if (ScrignoLink.on(c)) { ScrignoLink.clearNotes(c); return; }
        for (Note n : all(c)) cancel(c, n.id);
        save(c, new ArrayList<Note>(), fromFeed);
    }

    private static int nid(long id) { return BASE + (int) (Math.abs(id) % 100000); }

    private static void cancel(Context c, long id) {
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) nm.cancel(nid(id));
    }

    /** Posts one quiet, sticky notification per note (and removes the ones that went away). */
    /** Removes the launcher's own note notifications (Scrigno posts them once it is installed). */
    static void cancelLocal(Context c) {
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        try {
            for (android.service.notification.StatusBarNotification s : nm.getActiveNotifications())
                if (CHANNEL.equals(s.getNotification().getChannelId())) nm.cancel(s.getId());
        } catch (RuntimeException ignored) { CrashLog.quiet(ignored); }
    }

    public static void sync(Context c, List<Note> l) {
        if (ScrignoLink.on(c)) { cancelLocal(c); return; }
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        if (Build.VERSION.SDK_INT >= 26 && nm.getNotificationChannel(CHANNEL) == null) {
            NotificationChannel ch = new NotificationChannel(CHANNEL, "Notes", NotificationManager.IMPORTANCE_LOW);
            ch.setDescription("Your notes, kept in the notification shade");
            ch.setShowBadge(false);
            nm.createNotificationChannel(ch);
        }
        try {
            for (android.service.notification.StatusBarNotification s : nm.getActiveNotifications())
                if (CHANNEL.equals(s.getNotification().getChannelId()) && s.getId() >= BASE) {
                    boolean keep = false;
                    for (Note n : l) if (n.notify && nid(n.id) == s.getId()) keep = true;
                    if (!keep) nm.cancel(s.getId());
                }
        } catch (RuntimeException ignored) { CrashLog.quiet(ignored); }
        int accent = Prefs.accent(c);
        for (Note n : l) {
            if (!n.notify) { nm.cancel(nid(n.id)); continue; }
            String text = n.text.trim().isEmpty() ? "Empty note" : n.text.trim();
            int nl = text.indexOf('\n');
            String title = nl > 0 ? text.substring(0, nl) : text;
            String rest = nl > 0 ? text.substring(nl + 1).trim() : "";
            PendingIntent edit = PendingIntent.getActivity(c, nid(n.id),
                    new Intent(c, NoteActivity.class).putExtra("id", n.id).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK),
                    PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
            PendingIntent add = PendingIntent.getActivity(c, 1,
                    new Intent(c, NoteActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK),
                    PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
            Notification.Builder b = (Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(c, CHANNEL) : new Notification.Builder(c))
                    .setSmallIcon(R.drawable.ic_edit)
                    .setColor(accent)
                    .setContentTitle(title)
                    .setContentText(rest.isEmpty() ? null : rest)
                    .setOngoing(true)
                    .setOnlyAlertOnce(true)
                    .setShowWhen(false)
                    .setGroup("canopy_notes")
                    .setContentIntent(edit)
                    .addAction(new Notification.Action.Builder(null, "Edit", edit).build())
                    .addAction(new Notification.Action.Builder(null, "New note", add).build()); // Delete lives in Edit and asks first
            if (!rest.isEmpty()) b.setStyle(new Notification.BigTextStyle().bigText(rest)); // a one-line note shows once, not twice
            try { nm.notify(nid(n.id), b.build()); } catch (Exception ignored) { CrashLog.quiet(ignored); }
        }
    }

    /** Delete from the notification; also re-posts notes after a reboot or an update. */
    public static final class Receiver extends BroadcastReceiver {
        @Override public void onReceive(Context c, Intent i) {
            if (ACTION_DELETE.equals(i.getAction())) delete(c, i.getLongExtra("id", 0), false);
            else sync(c, all(c));
        }
    }

    /** Quick Settings tile: a new note from anywhere. */
    public static final class Tile extends android.service.quicksettings.TileService {
        @Override public void onClick() {
            Intent i = new Intent(this, NoteActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            if (ScrignoLink.on(this)) { Intent e = ScrignoLink.editor(this, null); if (e != null) i = e; }
            if (Build.VERSION.SDK_INT >= 34)
                startActivityAndCollapse(PendingIntent.getActivity(this, 2, i, PendingIntent.FLAG_IMMUTABLE));
            else startActivityAndCollapseCompat(i);
        }

        @SuppressWarnings("deprecation")
        private void startActivityAndCollapseCompat(Intent i) { startActivityAndCollapse(i); }
    }
}
