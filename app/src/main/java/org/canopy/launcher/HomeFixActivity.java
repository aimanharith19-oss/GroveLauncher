/*
 * Copyright 2026 The Canopy Launcher authors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package org.canopy.launcher;

import android.app.Activity;
import android.os.Bundle;

/**
 * An empty, invisible screen on top of the home screen that closes itself at once. Android sometimes leaves the app you just
 * left "open" with nothing in it, over a hidden home screen (issuetracker.google.com/279380231). Opening and closing
 * something in the home screen's own task makes Android put the home screen in front again.
 */
public class HomeFixActivity extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        App.MAIN.postDelayed(new Runnable() { @Override public void run() { close(); } }, 1000); // never stays, whatever happens
    }

    @Override protected void onPostResume() {
        super.onPostResume();
        close();
    }

    @SuppressWarnings("deprecation")
    private void close() {
        if (isFinishing()) return;
        finish();
        overridePendingTransition(0, 0);
    }
}
