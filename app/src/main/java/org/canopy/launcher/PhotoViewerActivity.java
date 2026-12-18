/*
 * Copyright 2026 The Canopy Launcher authors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package org.canopy.launcher;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

/** Your photos from the Mosaic page, full screen: swipe for the next one, double-tap to zoom, swipe down to close. */
public class PhotoViewerActivity extends Activity {
    static final String EXTRA_IDS = "ids", EXTRA_INDEX = "index";
    private static final Uri FULL = Uri.parse("content://com.grove.music.art/photofull/");

    private long[] ids;
    private int index, gen;
    private ImageView iv;
    private TextView count;
    private boolean zoomed;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setStatusBarColor(Color.BLACK);
        getWindow().setNavigationBarColor(Color.BLACK);
        ids = getIntent().getLongArrayExtra(EXTRA_IDS);
        index = getIntent().getIntExtra(EXTRA_INDEX, 0);
        if (ids == null || ids.length == 0) { finish(); return; }
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
        iv = new ImageView(this);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        root.addView(iv, new FrameLayout.LayoutParams(-1, -1));
        count = Ui.text(this, "", 13, 0xCCFFFFFF);
        FrameLayout.LayoutParams cl = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        cl.bottomMargin = Ui.dp(this, 36);
        root.addView(count, cl);
        setContentView(root);
        final GestureDetector g = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onDown(MotionEvent e) { return true; }
            @Override public boolean onDoubleTap(MotionEvent e) { zoom(!zoomed, e.getX(), e.getY()); return true; }
            @Override public boolean onSingleTapConfirmed(MotionEvent e) { count.setVisibility(count.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE); return true; }
            @Override public boolean onScroll(MotionEvent a, MotionEvent e, float dx, float dy) {
                if (!zoomed) return false;
                iv.setTranslationX(iv.getTranslationX() - dx);
                iv.setTranslationY(iv.getTranslationY() - dy);
                return true;
            }
            @Override public boolean onFling(MotionEvent a, MotionEvent e, float vx, float vy) {
                if (zoomed || a == null) return false;
                float dx = e.getX() - a.getX(), dy = e.getY() - a.getY();
                if (Math.abs(dy) > Math.abs(dx) && dy > Ui.dp(PhotoViewerActivity.this, 80)) { finish(); return true; }
                if (Math.abs(dx) > Ui.dp(PhotoViewerActivity.this, 60)) { show(index + (dx < 0 ? 1 : -1)); return true; }
                return false;
            }
        });
        root.setOnTouchListener(touch(g));
        show(index);
    }

    private static View.OnTouchListener touch(final GestureDetector g) {
        return new View.OnTouchListener() { @Override public boolean onTouch(View v, MotionEvent e) { return g.onTouchEvent(e); } };
    }

    private void zoom(boolean in, float x, float y) {
        if (iv == null) return;
        zoomed = in;
        float s = in ? 2.5f : 1f;
        iv.setPivotX(in ? x : iv.getWidth() / 2f);
        iv.setPivotY(in ? y : iv.getHeight() / 2f);
        iv.animate().scaleX(s).scaleY(s).translationX(0).translationY(0).setDuration(200).start();
    }

    private void show(int i) {
        if (ids == null || iv == null || count == null || i < 0 || i >= ids.length) return;
        index = i;
        if (zoomed) zoom(false, 0, 0);
        count.setText((i + 1) + " / " + ids.length);
        final int my = ++gen;
        final long id = ids[i];
        final int want = Math.max(getResources().getDisplayMetrics().widthPixels, getResources().getDisplayMetrics().heightPixels);
        App.IO.execute(new Runnable() {
            @Override public void run() {
                final Bitmap b = decode(Uri.withAppendedPath(FULL, String.valueOf(id)), want);
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (my != gen) return;
                        if (b != null) iv.setImageBitmap(b); else { iv.setImageDrawable(null); Ui.toast(PhotoViewerActivity.this, "Couldn't open this photo"); }
                    }
                });
            }
        });
    }

    private Bitmap decode(Uri u, int want) {
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            try (java.io.InputStream in = getContentResolver().openInputStream(u)) { if (in == null) return null; BitmapFactory.decodeStream(in, null, o); }
            int s = 1;
            while (Math.max(o.outWidth, o.outHeight) / (s * 2) >= want) s *= 2;
            o.inJustDecodeBounds = false;
            o.inSampleSize = s;
            Bitmap b;
            try (java.io.InputStream in = getContentResolver().openInputStream(u)) { b = in == null ? null : BitmapFactory.decodeStream(in, null, o); }
            if (b == null) return null;
            // turn it the way the camera held it
            try (java.io.InputStream in = getContentResolver().openInputStream(u)) {
                if (in == null) return b;
                int r = new android.media.ExifInterface(in).getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION, android.media.ExifInterface.ORIENTATION_NORMAL);
                int deg = r == android.media.ExifInterface.ORIENTATION_ROTATE_90 ? 90 : r == android.media.ExifInterface.ORIENTATION_ROTATE_180 ? 180 : r == android.media.ExifInterface.ORIENTATION_ROTATE_270 ? 270 : 0;
                if (deg == 0) return b;
                android.graphics.Matrix m = new android.graphics.Matrix();
                m.postRotate(deg);
                return Bitmap.createBitmap(b, 0, 0, b.getWidth(), b.getHeight(), m, true);
            }
        } catch (java.io.IOException | RuntimeException e) {
            CrashLog.quiet(e);
            return null;
        }
    }

    static void open(android.content.Context c, long[] ids, int index) {
        c.startActivity(new Intent(c, PhotoViewerActivity.class).putExtra(EXTRA_IDS, ids).putExtra(EXTRA_INDEX, index).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    }
}
