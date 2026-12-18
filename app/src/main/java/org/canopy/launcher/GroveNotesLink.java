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
 * When Grove Notes is installed it is the home of all notes and tasks: the feed reads and edits them there,
 * and Grove Notes keeps the notes in the notification shade. The launcher's own notes and tasks are moved
 * over once, the first time Grove Notes is found.
 */
final class GroveNotesLink {
    private GroveNotesLink() {}

    static final String PKG = "org.grove.notes";
    private static final Uri BASE = Uri.parse("content://org.grove.notes.provider");
    private static final Uri NOTES = Uri.withAppendedPath(BASE, "notes"), TASKS = Uri.withAppendedPath(BASE, "tasks");
    private static boolean observing;
    static volatile long ownWrite;

    static boolean on(Context c) {
        return Ui.groveProvider(c, "org.grove.notes.provider", PKG); // only the real Grove Notes gets your notes
    }

    /** Grove Notes changed something: redraw the feed's cards. */
    static void observe(Context c) {
        if (observing) return;
        observing = true;
        c.getApplicationContext().getContentResolver().registerContentObserver(BASE, true, new ContentObserver(App.MAIN) {
            @Override public void onChange(boolean self) {
                BatteryLog.count(BatteryLog.NOTES);
                // our own edits echo back from Grove Notes: ignore them, or the feed redraws while you type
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
            try { c.getContentResolver().update(Uri.withAppendedPath(NOTES, n.key), v, null, null); } catch (Exception ignored) { CrashLog.quiet(ignored); }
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

    /** Opens a note (a checklist, say) in Grove Notes itself. */
    static void open(Context c, String key) {
        try {
            c.startActivity(new Intent().setClassName(PKG, PKG + ".EditActivity").putExtra("id", key).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (RuntimeException e) { Ui.toast(c, "Couldn't open Jot"); }
    }

    static void newNote(Context c) {
        try { c.startActivity(new Intent().setClassName(PKG, PKG + ".EditActivity").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }
        catch (Exception e) { Ui.toast(c, "Couldn't open Jot"); }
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

    private static void migrate(Context c) {
        android.content.SharedPreferences sp = c.getSharedPreferences("notes", Context.MODE_PRIVATE);
        if (sp.getBoolean("moved_to_grove_notes", false)) return;
        sp.edit().putBoolean("moved_to_grove_notes", true).apply();
        for (Notes.Note n : Notes.local(c)) if (!n.text.trim().isEmpty()) add(c, n);
        Notes.cancelLocal(c);
        sp.edit().putString("list", "[]").apply();
        android.content.SharedPreferences gp = c.getSharedPreferences("glance", Context.MODE_PRIVATE);
        try {
            org.json.JSONArray a = new org.json.JSONArray(gp.getString("tasks", "[]"));
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                ContentValues v = new ContentValues();
                v.put("title", o.optString("t"));
                v.put("done", o.optBoolean("d") ? 1 : 0);
                c.getContentResolver().insert(TASKS, v);
            }
        } catch (org.json.JSONException | RuntimeException ignored) { CrashLog.quiet(ignored); }
        gp.edit().putString("tasks", "[]").apply();
    }
}
