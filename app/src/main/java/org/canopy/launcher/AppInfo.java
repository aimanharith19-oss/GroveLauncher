/*
 * Copyright 2026 The Canopy Launcher authors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package org.canopy.launcher;

import android.content.ComponentName;
import android.graphics.drawable.Drawable;
import android.os.UserHandle;

/** One launchable activity (an "app" in the drawer). Work-profile apps carry their own user handle. */
public class AppInfo {
    final ComponentName component;
    final UserHandle user;
    final long serial;
    final String key;
    String label;
    Drawable icon;
    long installTime;
    boolean work;

    AppInfo(ComponentName cn, UserHandle user, long serial) {
        this.component = cn;
        this.user = user;
        this.serial = serial;
        this.key = keyOf(cn.flattenToString(), serial);
    }

    public static String keyOf(String flatComponent, long serial) {
        return flatComponent + "#" + serial;
    }

    public String pkg() { return component.getPackageName(); }
}
