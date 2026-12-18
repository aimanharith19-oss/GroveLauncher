/*
 * Copyright 2026 The Canopy Launcher authors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package org.canopy.launcher;

import android.app.Activity;
import android.app.PictureInPictureParams;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.SurfaceTexture;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Rational;
import android.view.Gravity;
import android.view.Surface;
import android.view.TextureView;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

import java.util.Locale;

/**
 * Canopy's own video player for Mosaic's videos: portrait or landscape (turn the phone, or the rotate
 * button), picture-in-picture when you leave, and it starts where you stopped — in Canopy or in Mosaic.
 * Uses Android's built-in player; a format it can't play is handed to Mosaic.
 */
public class VideoPlayerActivity extends Activity {
    static final String EXTRA_IDS = "ids", EXTRA_TITLES = "titles", EXTRA_INDEX = "index", EXTRA_POS = "pos";
    private static final Uri STREAM = Uri.parse("content://com.grove.music.art/stream/");
    private static final Uri POSITION = Uri.parse("content://com.grove.music.mediastats/position");

    private long[] ids;
    private String[] titles;
    private int index;
    private MediaPlayer mp;
    private Surface surface;
    private TextureView tv;
    private FrameLayout root;
    private LinearLayout controls;
    private TextView title, time;
    private SeekBar seek;
    private ImageView playBtn;
    private boolean prepared, userSeeking, inPip;
    private long startAt;
    private int vw, vh;
    private final Handler h = new Handler(Looper.getMainLooper());
    private AudioFocusRequest focus;

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (mp != null && prepared && !userSeeking) {
                int p = mp.getCurrentPosition(), d = mp.getDuration();
                seek.setMax(Math.max(1, d));
                seek.setProgress(p);
                time.setText(fmt(p) + " / " + fmt(d));
            }
            if (controls.getVisibility() == View.VISIBLE) h.postDelayed(this, 500);
        }
    };
    private final Runnable hideControls = new Runnable() { @Override public void run() { showControls(false); } };
    private final Runnable saveTick = new Runnable() { @Override public void run() { savePosition(); h.postDelayed(this, 15_000); } };

    static void play(Context c, long[] ids, String[] titles, int index, long pos) {
        c.startActivity(new Intent(c, VideoPlayerActivity.class).putExtra(EXTRA_IDS, ids).putExtra(EXTRA_TITLES, titles)
                .putExtra(EXTRA_INDEX, index).putExtra(EXTRA_POS, pos).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().setStatusBarColor(Color.BLACK);
        getWindow().setNavigationBarColor(Color.BLACK);
        root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
        tv = new TextureView(this);
        root.addView(tv, new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER));
        buildControls();
        setContentView(root);
        root.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { showControls(controls.getVisibility() != View.VISIBLE); } });
        tv.setSurfaceTextureListener(new TextureView.SurfaceTextureListener() {
            @Override public void onSurfaceTextureAvailable(SurfaceTexture st, int w, int hh) { surface = new Surface(st); if (mp != null) mp.setSurface(surface); else open(); }
            @Override public void onSurfaceTextureSizeChanged(SurfaceTexture st, int w, int hh) { fit(); }
            @Override public boolean onSurfaceTextureDestroyed(SurfaceTexture st) { if (mp != null) mp.setSurface(null); if (surface != null) surface.release(); surface = null; return true; }
            @Override public void onSurfaceTextureUpdated(SurfaceTexture st) { }
        });
        load(getIntent());
    }

    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        savePosition();
        load(i);
        if (surface != null) open();
    }

    private void load(Intent i) {
        ids = i.getLongArrayExtra(EXTRA_IDS);
        titles = i.getStringArrayExtra(EXTRA_TITLES);
        index = i.getIntExtra(EXTRA_INDEX, 0);
        startAt = i.getLongExtra(EXTRA_POS, 0);
        if (ids == null || ids.length == 0) { finish(); return; }
        index = Math.max(0, Math.min(ids.length - 1, index));
    }

    private void buildControls() {
        controls = new LinearLayout(this);
        controls.setOrientation(LinearLayout.VERTICAL);
        controls.setBackgroundColor(0x66000000);
        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.addView(Ui.iconButton(this, R.drawable.ic_back, Color.WHITE, new View.OnClickListener() { @Override public void onClick(View v) { finish(); } }),
                new LinearLayout.LayoutParams(Ui.dp(this, 48), Ui.dp(this, 48)));
        title = Ui.text(this, "", 16, Color.WHITE);
        title.setSingleLine(true);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        top.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        top.addView(Ui.iconButton(this, R.drawable.ic_pip, Color.WHITE, new View.OnClickListener() { @Override public void onClick(View v) { enterPip(); } }),
                new LinearLayout.LayoutParams(Ui.dp(this, 48), Ui.dp(this, 48)));
        top.addView(Ui.iconButton(this, R.drawable.ic_rotate, Color.WHITE, new View.OnClickListener() { @Override public void onClick(View v) { rotate(); } }),
                new LinearLayout.LayoutParams(Ui.dp(this, 48), Ui.dp(this, 48)));
        controls.addView(top);
        View space = new View(this);
        controls.addView(space, new LinearLayout.LayoutParams(-1, 0, 1));
        LinearLayout mid = new LinearLayout(this);
        mid.setGravity(Gravity.CENTER);
        mid.addView(Ui.iconButton(this, R.drawable.ic_skip_prev, Color.WHITE, new View.OnClickListener() { @Override public void onClick(View v) { skip(-1); } }),
                new LinearLayout.LayoutParams(Ui.dp(this, 56), Ui.dp(this, 56)));
        playBtn = Ui.iconButton(this, R.drawable.ic_pause, Color.WHITE, new View.OnClickListener() { @Override public void onClick(View v) { toggle(); } });
        LinearLayout.LayoutParams pl = new LinearLayout.LayoutParams(Ui.dp(this, 72), Ui.dp(this, 72));
        pl.leftMargin = pl.rightMargin = Ui.dp(this, 28);
        mid.addView(playBtn, pl);
        mid.addView(Ui.iconButton(this, R.drawable.ic_skip_next, Color.WHITE, new View.OnClickListener() { @Override public void onClick(View v) { skip(1); } }),
                new LinearLayout.LayoutParams(Ui.dp(this, 56), Ui.dp(this, 56)));
        controls.addView(mid);
        View space2 = new View(this);
        controls.addView(space2, new LinearLayout.LayoutParams(-1, 0, 1));
        LinearLayout bottom = new LinearLayout(this);
        bottom.setGravity(Gravity.CENTER_VERTICAL);
        bottom.setPadding(Ui.dp(this, 12), 0, Ui.dp(this, 16), Ui.dp(this, 12));
        seek = new SeekBar(this);
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean user) { if (user) time.setText(fmt(p) + " / " + fmt(s.getMax())); }
            @Override public void onStartTrackingTouch(SeekBar s) { userSeeking = true; h.removeCallbacks(hideControls); }
            @Override public void onStopTrackingTouch(SeekBar s) {
                userSeeking = false;
                if (mp != null && prepared) mp.seekTo(s.getProgress(), MediaPlayer.SEEK_PREVIOUS_SYNC);
                h.postDelayed(hideControls, 3500);
            }
        });
        bottom.addView(seek, new LinearLayout.LayoutParams(0, -2, 1));
        time = Ui.text(this, "", 13, Color.WHITE);
        bottom.addView(time);
        controls.addView(bottom);
        if (root == null) return;
        root.addView(controls, new FrameLayout.LayoutParams(-1, -1));
        root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override public WindowInsets onApplyWindowInsets(View v, WindowInsets in) {
                android.graphics.Insets s = in.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                controls.setPadding(s.left, s.top, s.right, s.bottom);
                return WindowInsets.CONSUMED;
            }
        });
    }

    private void open() {
        release();
        prepared = false;
        title.setText(titles != null && index < titles.length ? titles[index] : "");
        mp = new MediaPlayer();
        mp.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MOVIE).build());
        mp.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
            @Override public void onPrepared(MediaPlayer p) {
                prepared = true;
                if (startAt > 5000 && startAt < p.getDuration() - 10_000) p.seekTo(startAt, MediaPlayer.SEEK_PREVIOUS_SYNC);
                startAt = 0;
                if (gainFocus()) p.start();
                playBtn.setImageDrawable(Ui.tinted(VideoPlayerActivity.this, R.drawable.ic_pause, Color.WHITE));
                showControls(true);
                h.removeCallbacks(saveTick);
                h.postDelayed(saveTick, 15_000);
            }
        });
        mp.setOnVideoSizeChangedListener(new MediaPlayer.OnVideoSizeChangedListener() {
            @Override public void onVideoSizeChanged(MediaPlayer p, int w, int hh) { vw = w; vh = hh; fit(); updatePip(); }
        });
        mp.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
            @Override public void onCompletion(MediaPlayer p) {
                saveFinished();
                if (index + 1 < ids.length) { index++; open(); } else finish();
            }
        });
        mp.setOnErrorListener(new MediaPlayer.OnErrorListener() {
            @Override public boolean onError(MediaPlayer p, int what, int extra) {
                CrashLog.quiet(new IllegalStateException("video error " + what + "/" + extra));
                Ui.toast(VideoPlayerActivity.this, "Canopy can't play this one — opening it in Mosaic");
                handToMosaic();
                return true;
            }
        });
        try {
            mp.setDataSource(this, Uri.withAppendedPath(STREAM, String.valueOf(ids[index])));
            if (surface != null) mp.setSurface(surface);
            mp.prepareAsync();
        } catch (java.io.IOException | RuntimeException e) {
            CrashLog.quiet(e);
            Ui.toast(this, "Couldn't open this video — opening it in Mosaic");
            handToMosaic();
        }
    }

    private void handToMosaic() {
        try {
            startActivity(new Intent(Intent.ACTION_MAIN).setClassName(MosaicMusic.PKG, MosaicMusic.PKG + ".MainActivity")
                    .putExtra("playVideo", ids[index]).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (RuntimeException e) { CrashLog.quiet(e); }
        finish();
    }

    /** Letterboxes the picture in the screen, whichever way the phone is held. */
    private void fit() {
        if (vw <= 0 || vh <= 0 || root == null || tv == null) return;
        int w = root.getWidth(), hh = root.getHeight();
        if (w <= 0 || hh <= 0) { root.post(new Runnable() { @Override public void run() { fit(); } }); return; }
        float s = Math.min(w / (float) vw, hh / (float) vh);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(Math.round(vw * s), Math.round(vh * s), Gravity.CENTER);
        tv.setLayoutParams(lp);
    }

    private void toggle() {
        if (mp == null || !prepared) return;
        if (mp.isPlaying()) { mp.pause(); savePosition(); }
        else if (gainFocus()) mp.start();
        playBtn.setImageDrawable(Ui.tinted(this, mp.isPlaying() ? R.drawable.ic_pause : R.drawable.ic_play, Color.WHITE));
        showControls(true);
    }

    private void skip(int d) {
        if (mp == null) return;
        if (d < 0 && prepared && mp.getCurrentPosition() > 5000) { mp.seekTo(0); return; }
        int n = index + d;
        if (n < 0 || n >= ids.length) { if (prepared) mp.seekTo(Math.max(0, mp.getCurrentPosition() + d * 10_000)); return; }
        savePosition();
        index = n;
        open();
    }

    private void rotate() {
        boolean land = getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
        setRequestedOrientation(land ? ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT : ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
        // after a moment, turning the phone works again
        h.postDelayed(new Runnable() { @Override public void run() { setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_FULL_USER); } }, 4000);
    }

    @Override public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        boolean land = c.orientation == Configuration.ORIENTATION_LANDSCAPE;
        WindowInsetsController ic = getWindow().getInsetsController();
        if (ic != null) {
            ic.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            if (land) ic.hide(WindowInsets.Type.systemBars()); else ic.show(WindowInsets.Type.systemBars());
        }
        if (root != null) root.post(new Runnable() { @Override public void run() { fit(); } });
    }

    private void showControls(boolean show) {
        if (inPip) show = false;
        controls.setVisibility(show ? View.VISIBLE : View.GONE);
        h.removeCallbacks(hideControls);
        h.removeCallbacks(tick);
        if (show) { h.post(tick); if (mp != null && prepared && mp.isPlaying()) h.postDelayed(hideControls, 3500); }
    }

    private boolean gainFocus() {
        AudioManager am = (AudioManager) getSystemService(AUDIO_SERVICE);
        if (focus == null) focus = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MOVIE).build())
                .setOnAudioFocusChangeListener(new AudioManager.OnAudioFocusChangeListener() {
                    @Override public void onAudioFocusChange(int change) {
                        if (change < 0 && mp != null && prepared && mp.isPlaying()) { mp.pause(); playBtn.setImageDrawable(Ui.tinted(VideoPlayerActivity.this, R.drawable.ic_play, Color.WHITE)); }
                    }
                }).build();
        return am == null || am.requestAudioFocus(focus) != AudioManager.AUDIOFOCUS_REQUEST_FAILED;
    }

    // ------------------------------------------------------------------ where you stopped

    private void savePosition() {
        if (mp == null || !prepared || ids == null) return;
        final long id = ids[index];
        final long pos;
        try { pos = mp.getCurrentPosition(); } catch (IllegalStateException e) { CrashLog.quiet(e); return; }
        writePosition(id, pos);
    }

    private void saveFinished() { if (ids != null) writePosition(ids[index], 0); }

    private void writePosition(long id, long pos) { writePosition(getApplicationContext(), id, pos); }

    private static void writePosition(final Context app, final long id, final long pos) {
        App.IO.execute(new Runnable() {
            @Override public void run() {
                ContentValues v = new ContentValues();
                v.put("id", id);
                v.put("position", pos);
                try { app.getContentResolver().update(POSITION, v, null, null); } catch (RuntimeException e) { CrashLog.quiet(e); }
            }
        });
    }

    // ------------------------------------------------------------------ picture-in-picture

    private PictureInPictureParams pipParams() {
        PictureInPictureParams.Builder b = new PictureInPictureParams.Builder();
        if (vw > 0 && vh > 0) {
            float r = vw / (float) vh;
            r = Math.max(0.42f, Math.min(2.39f, r));
            b.setAspectRatio(new Rational(Math.round(r * 1000), 1000));
        }
        if (android.os.Build.VERSION.SDK_INT >= 31) b.setAutoEnterEnabled(true).setSeamlessResizeEnabled(true);
        return b.build();
    }

    private void updatePip() { try { setPictureInPictureParams(pipParams()); } catch (RuntimeException e) { CrashLog.quiet(e); } }

    private void enterPip() { try { enterPictureInPictureMode(pipParams()); } catch (RuntimeException e) { CrashLog.quiet(e); } }

    @Override protected void onUserLeaveHint() {
        super.onUserLeaveHint();
        if (android.os.Build.VERSION.SDK_INT < 31 && mp != null && prepared && mp.isPlaying()) enterPip();
    }

    @Override public void onPictureInPictureModeChanged(boolean pip, Configuration c) {
        super.onPictureInPictureModeChanged(pip, c);
        inPip = pip;
        showControls(!pip);
    }

    @Override protected void onStop() {
        super.onStop();
        savePosition();
        // closed from picture-in-picture, or left without it: stop (the place is saved)
        if (mp != null && prepared && mp.isPlaying() && !isInPictureInPictureMode()) { mp.pause(); playBtn.setImageDrawable(Ui.tinted(this, R.drawable.ic_play, Color.WHITE)); }
    }

    @Override protected void onDestroy() {
        h.removeCallbacksAndMessages(null);
        savePosition();
        release();
        AudioManager am = (AudioManager) getSystemService(AUDIO_SERVICE);
        if (am != null && focus != null) am.abandonAudioFocusRequest(focus);
        super.onDestroy();
    }

    private void release() {
        if (mp == null) return;
        try { mp.release(); } catch (RuntimeException e) { CrashLog.quiet(e); }
        mp = null;
        prepared = false;
    }

    private static String fmt(int ms) {
        int s = Math.max(0, ms / 1000);
        return s >= 3600 ? String.format(Locale.US, "%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60) : String.format(Locale.US, "%d:%02d", s / 60, s % 60);
    }
}
