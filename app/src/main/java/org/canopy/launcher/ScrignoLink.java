package org.canopy.launcher;

import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.database.ContentObserver;
import android.database.Cursor;
import android.net.Uri;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * When Scrigno is installed it is the home of all notes and tasks: the feed reads and edits them there,
 * and Canopy keeps the pinned ones in the notification shade. The launcher's own notes and tasks are moved
 * over once, the first time Scrigno is found. (Jot is no longer supported: Scrigno replaced it.)
 */
final class ScrignoLink {
    private ScrignoLink() {}

    static final String PKG = "app.scrigno";
    private static Uri BASE = Uri.EMPTY, NOTES = Uri.EMPTY, TASKS = Uri.EMPTY;
    private static String editActivity;
    private static long lookedAt;
    private static boolean observing;
    static volatile long ownWrite;

    static synchronized boolean on(Context c) {
        if (BASE == Uri.EMPTY && android.os.SystemClock.uptimeMillis() - lookedAt > 30000L) find(c);
        if (BASE == Uri.EMPTY) return false;
        if (Ui.groveProvider(c, BASE.getAuthority(), PKG)) return true; // only the real Scrigno gets your notes
        BASE = Uri.EMPTY; // removed, or its address changed with an update: look again next time
        observing = false;
        return false;
    }

    /** Finds Scrigno's notes provider and note editor (looked up, so it keeps working if Scrigno moves them). */
    private static void find(Context c) {
        lookedAt = android.os.SystemClock.uptimeMillis();
        if (c.getPackageManager().getLaunchIntentForPackage(PKG) == null) return; // not installed
        android.content.pm.PackageInfo pi;
        try {
            pi = c.getPackageManager().getPackageInfo(PKG, android.content.pm.PackageManager.GET_PROVIDERS | android.content.pm.PackageManager.GET_ACTIVITIES);
        } catch (android.content.pm.PackageManager.NameNotFoundException e) { CrashLog.quiet(e); return; } // uninstalled just now
        String auth = null;
        if (pi.providers != null) for (android.content.pm.ProviderInfo p : pi.providers) {
            if (!p.exported || p.authority == null) continue;
            String n = (p.name + " " + p.authority).toLowerCase(java.util.Locale.ROOT);
            if (n.contains("note")) { auth = p.authority.split(";")[0]; break; }
            if (auth == null && p.authority.endsWith(".provider")) auth = p.authority.split(";")[0];
        }
        if (pi.activities != null) for (android.content.pm.ActivityInfo a : pi.activities) {
            if (!a.exported || !a.name.endsWith("EditActivity")) continue;
            if (editActivity == null || a.name.toLowerCase(java.util.Locale.ROOT).contains("note")) editActivity = a.name;
        }
        if (auth == null) { CrashLog.quiet(new IllegalStateException("Scrigno is installed but has no notes provider Canopy can use")); return; }
        BASE = Uri.parse("content://" + auth);
        NOTES = Uri.withAppendedPath(BASE, "notes");
        TASKS = Uri.withAppendedPath(BASE, "tasks");
    }

    /** Scrigno's note editor (a note when key is given, else a new note); its main screen if it has none. */
    static Intent editor(Context c, String key) {
        Intent i = editActivity != null ? new Intent().setClassName(PKG, editActivity) : c.getPackageManager().getLaunchIntentForPackage(PKG);
        if (i == null) return null;
        if (key != null) i.putExtra("id", key);
        return i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
    }

    /** Scrigno changed something: redraw the feed's cards. */
    static void observe(Context c) {
        if (observing) return;
        observing = true;
        final Context app = c.getApplicationContext();
        c.getApplicationContext().getContentResolver().registerContentObserver(BASE, true, new ContentObserver(App.MAIN) {
            @Override public void onChange(boolean self) {
                BatteryLog.count(BatteryLog.NOTES);
                // our own edits echo back from Scrigno: ignore them, or the feed redraws while you type
                if (System.currentTimeMillis() - ownWrite < 2500) return;
                if (!pins(app).isEmpty()) Notes.sync(app, Notes.all(app)); // edited in Scrigno: the notification follows
                if (Notes.onExternalChange != null) Notes.onExternalChange.run();
            }
        });
    }

    // ------------------------------------------------------------------ notes

    private static final Map<Long, String> KEYS = new HashMap<>();
    private static final Map<String, String> LAST_TEXT = new HashMap<>();
    private static final Map<String, Boolean> LAST_NOTIFY = new HashMap<>();

    static long idOf(String key) { return (key.hashCode() & 0xffffffffL) | (1L << 40); }

    /** The notes Canopy itself keeps in the notification shade (Scrigno only knows the ones it shows). */
    private static java.util.Set<String> pins(Context c) { return new java.util.HashSet<>(c.getSharedPreferences("notes", Context.MODE_PRIVATE).getStringSet("pinned", new java.util.HashSet<String>())); }
    private static void pin(Context c, String key, boolean on) {
        java.util.Set<String> p = pins(c);
        if (on ? p.add(key) : p.remove(key)) c.getSharedPreferences("notes", Context.MODE_PRIVATE).edit().putStringSet("pinned", p).apply();
    }

    /** False when the last question got no answer: an empty list then doesn't mean "no notes". */
    static volatile boolean answered;

    static synchronized List<Notes.Note> notes(Context c) {
        migrate(c);
        observe(c);
        java.util.Set<String> pinned = pins(c);
        List<Notes.Note> out = new ArrayList<>();
        answered = false;
        try (Cursor q = c.getContentResolver().query(NOTES, null, null, null, null)) {
            answered = q != null;
            while (q != null && q.moveToNext()) {
                Notes.Note n = new Notes.Note();
                n.key = q.getString(q.getColumnIndexOrThrow("id"));
                n.id = idOf(n.key);
                n.text = q.getString(q.getColumnIndexOrThrow("text"));
                boolean theirs = q.getInt(q.getColumnIndexOrThrow("notify")) == 1;
                n.pinned = pinned.contains(n.key);
                n.notify = theirs || n.pinned;
                n.list = "list".equals(q.getString(q.getColumnIndexOrThrow("kind")));
                KEYS.put(n.id, n.key);
                LAST_TEXT.put(n.key, n.text);
                LAST_NOTIFY.put(n.key, theirs);
                out.add(n);
            }
        } catch (RuntimeException e) { answered = false; CrashLog.quiet(e); }
        for (Notes.Note n : Notes.local(c)) if (!n.text.trim().isEmpty()) out.add(n); // written while Scrigno didn't answer: still here until it takes them
        return out;
    }

    static synchronized void save(Context c, List<Notes.Note> l) {
        ownWrite = System.currentTimeMillis();
        for (Notes.Note n : l) {
            if (n.key == null) { add(c, n); continue; }
            if (n.pinned && !n.notify) { pin(c, n.key, false); n.pinned = false; }
            ContentValues v = new ContentValues();
            if (!n.list && !n.text.equals(LAST_TEXT.get(n.key))) v.put("text", n.text);
            Boolean ln = LAST_NOTIFY.get(n.key);
            boolean theirs = ln != null && ln;
            if (theirs && !n.notify) v.put("notify", 0);
            if (n.notify && !theirs && !n.pinned) { pin(c, n.key, true); n.pinned = true; } // Canopy shows it: that doesn't depend on Scrigno's own settings
            if (v.size() == 0) continue;
            try { c.getContentResolver().update(Uri.withAppendedPath(NOTES, n.key), v, null, null); } catch (RuntimeException e) { CrashLog.quiet(e); continue; } // not saved: tried again with the next edit
            LAST_TEXT.put(n.key, n.text);
            LAST_NOTIFY.put(n.key, theirs && n.notify);
        }
    }

    /** Into Scrigno; if it doesn't answer, the note stays in Canopy and is moved later (it used to be lost). */
    static synchronized boolean add(Context c, Notes.Note n) {
        long was = n.id;
        ownWrite = System.currentTimeMillis();
        ContentValues v = new ContentValues();
        v.put("text", n.text);
        v.put("notify", 0); // Canopy keeps it in the notification shade itself
        try {
            Uri u = c.getContentResolver().insert(NOTES, v);
            if (u != null) { n.key = u.getLastPathSegment(); n.id = idOf(n.key); KEYS.put(n.id, n.key); LAST_TEXT.put(n.key, n.text); LAST_NOTIFY.put(n.key, false); }
        } catch (RuntimeException e) { CrashLog.quiet(e); }
        if (n.key == null) { Notes.putLocal(c, n); return false; }
        n.pinned = n.notify;
        if (n.pinned) pin(c, n.key, true);
        if (was != 0) Notes.removeLocal(c, was);
        return true;
    }

    static synchronized void delete(Context c, long id) {
        ownWrite = System.currentTimeMillis();
        String k = KEYS.get(id);
        if (k == null) Notes.removeLocal(c, id); else pin(c, k, false);
        if (k != null) try { c.getContentResolver().delete(Uri.withAppendedPath(NOTES, k), null, null); } catch (Exception ignored) { CrashLog.quiet(ignored); }
    }

    static synchronized void clearNotes(Context c) {
        c.getSharedPreferences("notes", Context.MODE_PRIVATE).edit().remove("pinned").putString("list", "[]").apply();
        try { c.getContentResolver().delete(NOTES, null, null); } catch (RuntimeException e) { CrashLog.quiet(e); }
    }

    /** Opens a note (a checklist, say) in Scrigno itself. */
    static void open(Context c, String key) {
        Intent i = editor(c, key);
        try { if (i == null) throw new android.content.ActivityNotFoundException("no Scrigno editor"); c.startActivity(i); }
        catch (RuntimeException e) { CrashLog.quiet(e); Ui.toast(c, "Couldn't open Scrigno"); }
    }

    static void newNote(Context c) { open(c, null); }

    static Runnable opener(final Context c) { return new Runnable() { @Override public void run() { openApp(c); } }; }

    /** Scrigno's main screen, with all your notes. */
    static void openApp(Context c) {
        Intent i = c.getPackageManager().getLaunchIntentForPackage(PKG);
        try { if (i == null) throw new android.content.ActivityNotFoundException("Scrigno not installed"); c.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }
        catch (RuntimeException e) { CrashLog.quiet(e); Ui.toast(c, "Couldn't open Scrigno"); }
    }

    // ------------------------------------------------------------------ tasks (the feed keeps them as {t, d} objects)

    private static final List<String> TASK_KEYS = new ArrayList<>();

    static List<JSONObject> tasks(Context c) {
        migrate(c);
        observe(c);
        List<JSONObject> out = new ArrayList<>();
        TASK_KEYS.clear();
        try (Cursor q = c.getContentResolver().query(TASKS, null, null, null, null)) {
            while (q != null && q.moveToNext()) {
                String k = q.getString(q.getColumnIndexOrThrow("id"));
                boolean d = q.getInt(q.getColumnIndexOrThrow("done")) == 1;
                String t = q.getString(q.getColumnIndexOrThrow("title"));
                out.add(new JSONObject().put("t", t).put("d", d).put("k", k).put("d0", d).put("t0", t));
                TASK_KEYS.add(k);
            }
        } catch (org.json.JSONException | RuntimeException ignored) { CrashLog.quiet(ignored); }
        return out;
    }

    /** Writes the feed's task list back: new ones added, ticks and renames updated, missing ones deleted. */
    static void saveTasks(Context c, List<JSONObject> l) {
        ownWrite = System.currentTimeMillis();
        List<String> seen = new ArrayList<>();
        for (JSONObject o : l) {
            String k = o.optString("k", null);
            try {
                if (k == null || k.isEmpty()) {
                    ContentValues v = new ContentValues();
                    v.put("title", o.optString("t"));
                    v.put("done", o.optBoolean("d") ? 1 : 0);
                    Uri u = c.getContentResolver().insert(TASKS, v);
                    if (u != null) { o.put("k", u.getLastPathSegment()); o.put("d0", o.optBoolean("d")); o.put("t0", o.optString("t")); }
                    continue;
                }
                seen.add(k);
                ContentValues v = new ContentValues();
                if (o.optBoolean("d") != o.optBoolean("d0")) v.put("done", o.optBoolean("d") ? 1 : 0);
                if (!o.optString("t").equals(o.optString("t0"))) v.put("title", o.optString("t"));
                if (v.size() > 0) {
                    c.getContentResolver().update(Uri.withAppendedPath(TASKS, k), v, null, null);
                    o.put("d0", o.optBoolean("d")).put("t0", o.optString("t"));
                }
            } catch (org.json.JSONException | RuntimeException ignored) { CrashLog.quiet(ignored); }
        }
        for (String k : new ArrayList<>(TASK_KEYS))
            if (!seen.contains(k)) try { c.getContentResolver().delete(Uri.withAppendedPath(TASKS, k), null, null); } catch (Exception ignored) { CrashLog.quiet(ignored); }
        TASK_KEYS.clear();
        TASK_KEYS.addAll(seen);
        for (JSONObject o : l) { String k = o.optString("k", null); if (k != null && !TASK_KEYS.contains(k)) TASK_KEYS.add(k); }
    }

    // ------------------------------------------------------------------ one-time move of the launcher's own notes and tasks

    private static long triedMove;
    private static synchronized void migrate(Context c) {
        android.content.SharedPreferences sp = c.getSharedPreferences("notes", Context.MODE_PRIVATE);
        boolean moved = sp.getBoolean("moved_to_scrigno", false);
        if (moved && Notes.local(c).isEmpty()) return;
        long now = android.os.SystemClock.elapsedRealtime();
        if (triedMove != 0 && now - triedMove < 60_000) return; // Scrigno didn't take them this time: tried again in a minute
        triedMove = now;
        for (Notes.Note n : Notes.local(c)) if (!n.text.trim().isEmpty()) {
            // one by one: a note only leaves Canopy once Scrigno has it
            if (!add(c, n)) { CrashLog.quiet(new IllegalStateException("Scrigno didn't take a note: it stays in Canopy")); return; }
        }
        if (moved) return;
        android.content.SharedPreferences gp = c.getSharedPreferences("glance", Context.MODE_PRIVATE);
        try {
            org.json.JSONArray a = new org.json.JSONArray(gp.getString("tasks", "[]"));
            while (a.length() > 0) {
                JSONObject o = a.getJSONObject(0);
                ContentValues v = new ContentValues();
                v.put("title", o.optString("t"));
                v.put("done", o.optBoolean("d") ? 1 : 0);
                if (c.getContentResolver().insert(TASKS, v) == null) throw new IllegalStateException("Scrigno didn't take a task: the rest stay in Canopy");
                a.remove(0);
                gp.edit().putString("tasks", a.toString()).apply();
            }
        } catch (org.json.JSONException | RuntimeException e) { CrashLog.quiet(e); return; }
        sp.edit().putBoolean("moved_to_scrigno", true).apply();
    }
}
