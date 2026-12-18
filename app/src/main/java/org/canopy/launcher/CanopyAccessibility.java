/*
 * Copyright 2026 The Canopy Launcher authors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package org.canopy.launcher;

import android.accessibilityservice.AccessibilityService;
import android.view.accessibility.AccessibilityEvent;

/**
 * Optional helper so gestures can lock the screen, open recents, quick settings or the power menu
 * (like Nova's "Screen lock" gesture). It listens to no events and reads no screen content.
 */
public class CanopyAccessibility extends AccessibilityService {
    private static CanopyAccessibility sInstance;
    /** The one place that changes it (instance code calls this instead of writing the shared field). */
    static synchronized void setSInstance(CanopyAccessibility v) { sInstance = v; }

    public static boolean perform(int action) {
        CanopyAccessibility s = sInstance;
        return s != null && s.performGlobalAction(action);
    }

    public static boolean enabled() { return sInstance != null; }

    @Override protected void onServiceConnected() {
        setSInstance(this);
        // it only performs actions: ask Android to send it no events at all, so other apps' screens never wake Canopy
        android.accessibilityservice.AccessibilityServiceInfo info = getServiceInfo();
        if (info != null) { info.eventTypes = 0; info.notificationTimeout = 60_000; setServiceInfo(info); }
    }
    @Override public boolean onUnbind(android.content.Intent i) { setSInstance(null); return super.onUnbind(i); }
    @Override public void onDestroy() { setSInstance(null); super.onDestroy(); }
    @Override public void onAccessibilityEvent(AccessibilityEvent event) { }
    @Override public void onInterrupt() { }
}
