/*
 * Copyright 2026 The Canopy Launcher authors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package org.canopy.launcher;

import android.content.Context;
import android.os.Build;

import java.io.File;
import java.io.FileOutputStream;
import java.io.FileInputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;

/** Saves the last crash to a local file (never sent anywhere) so it can be shown in Settings. */
public final class CrashLog {
    /** An error the launcher deliberately rides over (an optional feature, another app, a missing file): logged, never shown. */
    /** A best-effort file step (make a folder, delete or rename a temp file): a failure is logged, never fatal. */
    public static boolean fileStep(boolean ok, String what) {
        if (!ok) android.util.Log.d("Canopy", "file step failed: " + what);
        return ok;
    }

    public static void quiet(Throwable t) {
        if (t != null) android.util.Log.d("Canopy", "handled: " + t);
    }

    private CrashLog() {}

    private static File file(Context c) { return new File(c.getFilesDir(), "last_crash.txt"); }

    public static void install(final Context app) {
        final Thread.UncaughtExceptionHandler prev = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler() {
            @Override public void uncaughtException(Thread t, Throwable e) {
                try {
                    StringWriter sw = new StringWriter();
                    e.printStackTrace(new PrintWriter(sw));
                    String txt = "Canopy crash on " + Build.MANUFACTURER + " " + Build.MODEL
                            + " (Android " + Build.VERSION.RELEASE + ", API " + Build.VERSION.SDK_INT + ")\n"
                            + "Thread: " + t.getName() + "\n\n" + sw;
                    try (FileOutputStream out = new FileOutputStream(file(app))) { // closed even when something fails
                    out.write(txt.getBytes(StandardCharsets.UTF_8));
                    }
                } catch (Throwable ignored) { CrashLog.quiet(ignored); }
                try {
                    if (!isCrashProcess(app)) {
                        android.content.Intent i = new android.content.Intent(app, CrashActivity.class);
                        i.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK | android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK);
                        app.startActivity(i);
                    }
                } catch (Throwable ignored) { CrashLog.quiet(ignored); }
                if (prev != null) prev.uncaughtException(t, e);
            }
        });
    }

    public static boolean isCrashProcess(Context c) {
        try {
            if (Build.VERSION.SDK_INT >= 28) return android.app.Application.getProcessName().endsWith(":crash");
            try (java.io.BufferedReader r = new java.io.BufferedReader(new java.io.InputStreamReader(new java.io.FileInputStream("/proc/self/cmdline"), StandardCharsets.UTF_8))) {
                String n = r.readLine();
                return n != null && n.trim().endsWith(":crash");
            }
        } catch (Throwable e) { return false; }
    }

    public static String read(Context c) {
        File f = file(c);
        if (!f.exists()) return null;
        try (FileInputStream in = new FileInputStream(f)) { return HomeStore.readAll(in); } catch (java.io.IOException | RuntimeException e) { CrashLog.quiet(e); return null; }
    }

    public static void clear(Context c) { fileStep(file(c).delete(), "clear crash log"); }
}
