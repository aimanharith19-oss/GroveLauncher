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
 * and Scrigno keeps the notes in the notification shade. The launcher's own notes and tasks are moved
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
        c.getApplicationContext().getContentResolver().registerContentObserver(BASE, true, new ContentObserver(App.MAIN) {
            @Override public void onChange(boolean self) {
                BatteryLog.count(BatteryLog.NOTES);
                // our own edits echo back from Scrigno: ignore them, or the feed redraws while you type
                if (System.currentTimeMillis() - ownWrite < 2500) return;
                if (Notes.onExternalChange != null) Notes.onExternalChange.run();
            }
        });
    }

    // ------------------------------------------------------------------ notes

    private static final Map<Long, String> KEYS = new HashMap<>();
    private static final Map<String, String> LAST_TEXT = new HashMap<>();
    private static final Map<String, Boolean> LAST_NOTIFY = new HashMap<>();

    static long idOf(String key) { return (key.hashCode() & 0xffffffffL) | (1L << 40); }

    static List<Notes.Note> notes(Context c) {
        migrate(c);
        observe(c);
        List<Notes.Note> out = new ArrayList<>();
        try (Cursor q = c.getContentResolver().query(NOTES, null, null, null, null)) {
            while (q != null && q.moveToNext()) {
                Notes.Note n = new Notes.Note();
                n.key = q.getString(q.getColumnIndexOrThrow("id"));
                n.id = idOf(n.key);
                n.text = q.getString(q.getColumnIndexOrThrow("text"));
                n.notify = q.getInt(q.getColumnIndexOrThrow("notify")) == 1;
                n.list = "list".equals(q.getString(q.getColumnIndexOrThrow("kind")));
                KEYS.put(n.id, n.key);
                LAST_TEXT.put(n.key, n.text);
                LAST_NOTIFY.put(n.key, n.notify);
                out.add(n);
            }
        } catch (RuntimeException ignored) { CrashLog.quiet(ignored); }
        return out;
    }

    static void save(Context c, List<Notes.Note> l) {
        ownWrite = System.currentTimeMillis();
        for (Notes.Note n : l) {
            if (n.key == null) { add(c, n); continue; }
            ContentValues v = new ContentValues();
            if (!n.list && !n.text.equals(LAST_TEXT.get(n.key))) v.put("text", n.text);
            Boolean ln = LAST_NOTIFY.get(n.key);
            if (ln == null || ln != n.notify) v.put("notify", n.notify ? 1 : 0);
            if (v.size() == 0) continue;
            try { c.getContentResolver().update(Uri.withAppendedPath(NOTES, n.key), v, null, null); } catch (RuntimeException e) { CrashLog.quiet(e); continue; } // not saved: tried again with the next edit
            LAST_TEXT.put(n.key, n.text);
            LAST_NOTIFY.put(n.key, n.notify);
        }
    }

    static void add(Context c, Notes.Note n) {
        ownWrite = System.currentTimeMillis();
        ContentValues v = new ContentValues();
        v.put("text", n.text);
        v.put("notify", n.notify ? 1 : 0);
        try {
            Uri u = c.getContentResolver().insert(NOTES, v);
            if (u != null) { n.key = u.getLastPathSegment(); n.id = idOf(n.key); KEYS.put(n.id, n.key); LAST_TEXT.put(n.key, n.text); LAST_NOTIFY.put(n.key, n.notify); }
        } catch (RuntimeException ignored) { CrashLog.quiet(ignored); }
    }

    static void delete(Context c, long id) {
        ownWrite = System.currentTimeMillis();
        String k = KEYS.get(id);
        if (k != null) try { c.getContentResolver().delete(Uri.withAppendedPath(NOTES, k), null, null); } catch (Exception ignored) { CrashLog.quiet(ignored); }
    }

    static void clearNotes(Context c) { try { c.getContentResolver().delete(NOTES, null, null); } catch (Exception ignored) { CrashLog.quiet(ignored); } }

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

    private static boolean triedMove;
    private static void migrate(Context c) {
        android.content.SharedPreferences sp = c.getSharedPreferences("notes", Context.MODE_PRIVATE);
        if (sp.getBoolean("moved_to_scrigno", false)) return;
        if (triedMove) return; // Scrigno didn't take them this time: tried again when Canopy restarts
        triedMove = true;
        for (Notes.Note n : Notes.local(c)) if (!n.text.trim().isEmpty()) {
            add(c, n);
            if (n.key == null) { CrashLog.quiet(new IllegalStateException("Scrigno didn't take a note: all stay in Canopy")); return; }
            Notes.forgetLocal(c, n); // one by one: a note only leaves Canopy once Scrigno has it
        }
        Notes.cancelLocal(c);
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
