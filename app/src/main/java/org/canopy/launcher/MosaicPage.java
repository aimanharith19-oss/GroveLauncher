/*
 * Copyright 2026 The Canopy Launcher authors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package org.canopy.launcher;

import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.Outline;
import android.graphics.Typeface;
import android.media.browse.MediaBrowser;
import android.media.session.MediaController;
import android.net.Uri;
import android.text.TextUtils;
import android.util.LruCache;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Mosaic inside Canopy: a page one swipe from home (the side away from the feed) with Mosaic's sections —
 * home, music, videos, photos, comics, books and stats — drawn in Canopy's own style. Music plays in Mosaic
 * in the background; videos play in Canopy's own player; comics and books open in Mosaic.
 */
final class MosaicPage extends LinearLayout {
    static final String PKG = MosaicMusic.PKG;
    private static final String DATA = "content://com.grove.music.mediastats/";
    private static final Uri POSTER = Uri.parse(DATA + "poster");
    private static final String[] TABS = {"Home", "Music", "Videos", "Photos", "Comics", "Books", "Stats"};

    /** Pictures, kept while Canopy runs (about 16 MB at most). */
    private static final LruCache<String, Bitmap> PICS = new LruCache<String, Bitmap>(16 * 1024 * 1024) {
        @Override protected int sizeOf(String k, Bitmap b) { return b.getByteCount(); }
    };
    private static final ExecutorService LOADER = Executors.newFixedThreadPool(3);

    /** One thing on the page: a song, a list, a video, a photo, a comic… */
    static final class Entry implements java.io.Serializable {
        private static final long serialVersionUID = 1L;
        String kind = "", section = "", title = "", sub = "", art, mediaId, show;
        long id, extra, duration, added;
        int season, episode, year, unread;
        boolean browsable;
    }

    private final Ui.Palette pal;
    private final LinearLayout tabRow;
    private final TextView backBtn;
    private final FrameLayout content;
    private String tab = "Home";
    private int gen;
    private boolean shown;
    /** pages opened inside a section (an album, a show…): back returns to the one before */
    private final List<Runnable> stack = new ArrayList<>();
    private List<Entry> videoCache;
    private long videoAt;

    MosaicPage(LauncherActivity l) {
        super(l);
        pal = Ui.palette(l);
        setOrientation(VERTICAL);
        tab = Prefs.sp(l).getString("mosaic_tab", "Home");
        LinearLayout head = new LinearLayout(l);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(Ui.dp(l, 12), Ui.dp(l, 8), Ui.dp(l, 12), Ui.dp(l, 6));
        backBtn = Ui.text(l, "‹", 30, Ui.feedFg(l));
        backBtn.setPadding(Ui.dp(l, 4), 0, Ui.dp(l, 12), Ui.dp(l, 4));
        backBtn.setVisibility(GONE);
        backBtn.setOnClickListener(new OnClickListener() { @Override public void onClick(View v) { onBack(); } });
        head.addView(backBtn);
        HorizontalScrollView hs = new HorizontalScrollView(l);
        hs.setHorizontalScrollBarEnabled(false);
        hs.setOverScrollMode(OVER_SCROLL_NEVER);
        tabRow = new LinearLayout(l);
        hs.addView(tabRow);
        head.addView(hs, new LayoutParams(0, -2, 1));
        addView(head);
        content = new FrameLayout(l);
        addView(content, new LayoutParams(-1, 0, 1));
        buildTabs();
    }

    static boolean installed(Context c) { return Ui.groveProvider(c, "com.grove.music.mediastats", PKG); }
    static boolean enabled(Context c) { return Prefs.sp(c).getBoolean("mosaic_page", true) && installed(c); }

    // ------------------------------------------------------------------ page life

    /** Swiped onto the page. */
    void onShown() {
        if (shown) return;
        shown = true;
        stack.clear();
        open(tab);
    }

    /** Swiped away: drop the work, let go of Mosaic's player connection (music keeps playing). */
    void onHidden() {
        if (!shown) return;
        shown = false;
        gen++;
        MosaicMusic.release();
    }

    /** Back: up one level inside a section; false when already at the top. */
    boolean onBack() {
        if (stack.isEmpty()) return false;
        Runnable r = stack.remove(stack.size() - 1);
        r.run();
        backBtn.setVisibility(stack.isEmpty() ? GONE : VISIBLE);
        return true;
    }

    private void push(Runnable restore) {
        stack.add(restore);
        backBtn.setVisibility(VISIBLE);
    }

    private void buildTabs() {
        tabRow.removeAllViews();
        for (final String t : TABS) {
            boolean on = t.equals(tab);
            TextView chip = Ui.text(getContext(), t, 14, on ? pal.onAccent : Ui.feedFg(getContext()));
            chip.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            chip.setPadding(Ui.dp(getContext(), 16), Ui.dp(getContext(), 8), Ui.dp(getContext(), 16), Ui.dp(getContext(), 8));
            chip.setBackground(on ? Ui.round(pal.accent, Ui.dp(getContext(), 100)) : Ui.round(Ui.alpha(Ui.feedFg(getContext()), 0x1F), Ui.dp(getContext(), 100)));
            chip.setOnClickListener(new OnClickListener() {
                @Override public void onClick(View v) { stack.clear(); backBtn.setVisibility(GONE); open(t); }
            });
            LayoutParams lp = new LayoutParams(-2, -2);
            lp.rightMargin = Ui.dp(getContext(), 8);
            tabRow.addView(chip, lp);
        }
    }

    private void open(String t) {
        tab = t;
        Prefs.sp(getContext()).edit().putString("mosaic_tab", t).apply();
        buildTabs();
        gen++;
        switch (t) {
            case "Music": music(); break;
            case "Videos": videos(null); break;
            case "Photos": photos(); break;
            case "Comics": comics(); break;
            case "Books": books(); break;
            case "Stats": stats("month"); break;
            default: home(); break;
        }
    }

    // ------------------------------------------------------------------ home

    private void home() {
        final LinearLayout col = column();
        nowBox = new LinearLayout(getContext());
        nowBox.setOrientation(VERTICAL);
        col.addView(nowBox);
        nowPlaying(nowBox);
        final int my = gen;
        // three parts, each shown as soon as it arrives (from memory at once, then refreshed)
        final LinearLayout dial = box(col), going = box(col), reading = box(col), played = box(col), added = box(col), again = box(col);
        dial.addView(note("Loading…"));
        load("home?part=music", new Loaded() {
            @Override public void done(List<Entry> rows, String err) {
                if (my != gen) return;
                dial.removeAllViews(); played.removeAllViews(); again.removeAllViews();
                if (rows == null) { dial.addView(note(err)); return; }
                Map<String, List<Entry>> by = group(rows);
                songRow(dial, "Speed dial", by.get("dial"), "dial");
                songRow(played, "Recently played", by.get("recent"), "recent");
                songRow(played, "New for you", by.get("fresh"), "fresh");
                songRow(again, "Rediscover", by.get("rediscover"), "rediscover");
            }
        });
        load("home?part=video", new Loaded() {
            @Override public void done(List<Entry> rows, String err) {
                if (my != gen || rows == null) return;
                going.removeAllViews(); added.removeAllViews();
                Map<String, List<Entry>> by = group(rows);
                videoRow(going, "Continue watching", by.get("continue"));
                videoRow(added, "Recently added videos", by.get("added"));
            }
        });
        load("home?part=reading", new Loaded() {
            @Override public void done(List<Entry> rows, String err) {
                if (my != gen || rows == null) return;
                reading.removeAllViews();
                comicRow(reading, "Continue reading", group(rows).get("reading"));
            }
        });
    }

    /** The song (any app) and Mosaic video playing now, with controls. */
    private void nowPlaying(LinearLayout col) {
        MediaController mc = MusicHistory.current();
        android.media.MediaMetadata md = MusicHistory.metaOf(mc);
        String t = md != null ? MusicHistory.title(md) : null;
        if (t == null) return;
        col.addView(header("Now playing", null));
        final String pkg = mc.getPackageName();
        String a = MusicHistory.artist(md);
        Bitmap b = md.getBitmap(android.media.MediaMetadata.METADATA_KEY_ALBUM_ART);
        if (b == null) b = md.getBitmap(android.media.MediaMetadata.METADATA_KEY_ART);
        LinearLayout card = new LinearLayout(getContext());
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setBackground(Ui.layer(getContext(), pal.surface, 22));
        int p = Ui.dp(getContext(), 10);
        card.setPadding(p, p, Ui.dp(getContext(), 4), p);
        ImageView art = new ImageView(getContext());
        art.setScaleType(ImageView.ScaleType.CENTER_CROP);
        clip(art, Ui.dp(getContext(), 12));
        art.setBackground(Ui.round(pal.surfaceAlt, Ui.dp(getContext(), 12)));
        if (b != null) art.setImageBitmap(b); else art.setImageDrawable(Ui.tinted(getContext(), R.drawable.ic_music, pal.subtext));
        card.addView(art, new LayoutParams(Ui.dp(getContext(), 60), Ui.dp(getContext(), 60)));
        LinearLayout tx = new LinearLayout(getContext());
        tx.setOrientation(VERTICAL);
        tx.setPadding(Ui.dp(getContext(), 12), 0, Ui.dp(getContext(), 4), 0);
        tx.addView(line(t, 15, pal.text, true));
        tx.addView(line(a == null ? "" : a, 13, pal.subtext, false));
        card.addView(tx, new LayoutParams(0, -2, 1));
        boolean playing = MusicHistory.isPlaying(mc);
        card.addView(control(R.drawable.ic_skip_prev, new Transport(mc, Transport.PREV, false)));
        card.addView(control(playing ? R.drawable.ic_pause : R.drawable.ic_play, new Transport(mc, Transport.PLAY_PAUSE, playing)));
        card.addView(control(R.drawable.ic_skip_next, new Transport(mc, Transport.NEXT, false)));
        card.setOnClickListener(new OnClickListener() {
            @Override public void onClick(View v) {
                if (PKG.equals(pkg)) openMosaic("openPlaying", Boolean.TRUE);
                else { Intent li = getContext().getPackageManager().getLaunchIntentForPackage(pkg); if (li != null) start(li); }
            }
        });
        col.addView(card);
    }

    /** A song or play/pause changed (from the launcher's music watcher). */
    void musicChanged() {
        LinearLayout nb = nowBox;
        if (!shown || !"Home".equals(tab) || nb == null || !nb.isAttachedToWindow()) return;
        nb.removeAllViews();
        nowPlaying(nb);
    }

    private LinearLayout nowBox;

    private View control(int res, final Runnable r) {
        ImageView b = Ui.iconButton(getContext(), res, pal.text, safeClick(r));
        b.setLayoutParams(new LayoutParams(Ui.dp(getContext(), 40), Ui.dp(getContext(), 40)));
        return b;
    }

    private void songRow(LinearLayout col, String title, List<Entry> songs, final String list) {
        if (songs == null || songs.isEmpty()) return;
        col.addView(header(title, null));
        LinearLayout row = new LinearLayout(getContext());
        for (final Entry e : songs) row.addView(tile(e, 108, 1f, false, new Runnable() {
            @Override public void run() { MosaicMusic.play(getContext(), "canopy:" + list + "::" + e.id); }
        }), tileLp(108));
        col.addView(hscroll(row));
    }

    private void videoRow(LinearLayout col, String title, final List<Entry> vids) {
        if (vids == null || vids.isEmpty()) return;
        col.addView(header(title, null));
        LinearLayout row = new LinearLayout(getContext());
        for (final Entry e : vids) row.addView(tile(e, 176, 9f / 16f, false, new Runnable() {
            @Override public void run() { playVideos(java.util.Collections.singletonList(e), 0, e.extra); }
        }), tileLp(176));
        col.addView(hscroll(row));
    }

    private void comicRow(LinearLayout col, String title, List<Entry> comics) {
        if (comics == null || comics.isEmpty()) return;
        col.addView(header(title, null));
        LinearLayout row = new LinearLayout(getContext());
        for (final Entry e : comics) row.addView(tile(e, 104, 1.45f, false, new Runnable() {
            @Override public void run() { readComic(e); }
        }), tileLp(104));
        col.addView(hscroll(row));
    }

    // ------------------------------------------------------------------ music (Mosaic's media browser)

    private void music() { browse("root", "Music"); }

    private void browse(final String parent, final String title) {
        final int my = gen;
        final String key = "browse_" + parent;
        List<Entry> mem = CACHE.get(key);
        if (mem != null) showBrowse(parent, title, mem); // the last list at once; Mosaic is asked again below
        else {
            LinearLayout col = column();
            if (!"root".equals(parent)) col.addView(header(title, null));
            col.addView(note("Loading…"));
        }
        final Context c = getContext();
        if (mem == null) ASK.execute(new Runnable() { // from disk while Mosaic connects
            @Override public void run() {
                final List<Entry> disk = fromDisk(c, key);
                if (disk != null) App.MAIN.post(new Runnable() {
                    @Override public void run() { if (my == gen && CACHE.get(key) == null) { CACHE.put(key, disk); showBrowse(parent, title, disk); } }
                });
            }
        });
        MosaicMusic.children(c, parent, new MosaicMusic.Children() {
            @Override public void onChildren(final List<MediaBrowser.MediaItem> items, String error) {
                if (error != null) { if (my == gen && CACHE.get(key) == null) showColumnNote(error); return; }
                final List<Entry> list = new ArrayList<>();
                for (MediaBrowser.MediaItem it : items) {
                    Entry e = new Entry();
                    e.mediaId = it.getMediaId();
                    e.title = String.valueOf(it.getDescription().getTitle());
                    e.sub = it.getDescription().getSubtitle() != null ? String.valueOf(it.getDescription().getSubtitle()) : "";
                    Uri icon = it.getDescription().getIconUri();
                    e.art = icon != null ? icon.toString() : null;
                    e.browsable = it.isBrowsable();
                    list.add(e);
                }
                List<Entry> old = CACHE.get(key);
                if (old != null && sig(old).equals(sig(list)) && msig(old).equals(msig(list))) return;
                CACHE.put(key, list);
                ASK.execute(new Runnable() { @Override public void run() { toDisk(c, key, list); } });
                if (my == gen) showBrowse(parent, title, list);
            }
        });
    }

    private static String msig(List<Entry> rows) {
        StringBuilder b = new StringBuilder();
        for (Entry e : rows) b.append(e.mediaId).append('|');
        return b.toString();
    }

    private void showBrowse(String parent, String title, List<Entry> list) {
        if ("root".equals(parent)) { musicRoot(list); return; }
        boolean grid = false;
        for (Entry e : list) if (e.browsable && e.mediaId != null && (e.mediaId.startsWith("al:") || e.mediaId.startsWith("ar:") || "albums".equals(parent) || "artists".equals(parent))) grid = true;
        if (grid) gridOf(title, list, 1f, "artists".equals(parent), new Click() {
            @Override public void on(List<Entry> all, int i) { drill(all.get(i)); }
        });
        else listOf(title, list, new Click() {
            @Override public void on(List<Entry> all, int i) {
                Entry e = all.get(i);
                if (e.browsable) drill(e); else MosaicMusic.play(getContext(), e.mediaId);
            }
        }, true);
    }

    private void drill(final Entry e) {
        final String back = currentMusicParent, backTitle = currentMusicTitle;
        push(new Runnable() { @Override public void run() { gen++; currentMusicParent = back; currentMusicTitle = backTitle; browse(back, backTitle); } });
        gen++;
        currentMusicParent = e.mediaId;
        currentMusicTitle = e.title;
        browse(e.mediaId, e.title);
    }

    private String currentMusicParent = "root", currentMusicTitle = "Music";

    /** Music's front: Playlists, Albums, Artists, Songs as big tiles. */
    private void musicRoot(List<Entry> sections) {
        currentMusicParent = "root";
        currentMusicTitle = "Music";
        LinearLayout col = column();
        col.addView(header("Music", null));
        for (final Entry e : sections) {
            TextView t = Ui.text(getContext(), e.title, 22, pal.text);
            t.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
            t.setBackground(Ui.layer(getContext(), pal.surface, 22));
            int p = Ui.dp(getContext(), 18);
            t.setPadding(p, p, p, p);
            t.setOnClickListener(new OnClickListener() { @Override public void onClick(View v) { drill(e); } });
            LayoutParams lp = new LayoutParams(-1, -2);
            lp.bottomMargin = Ui.dp(getContext(), 8);
            col.addView(t, lp);
        }
    }

    // ------------------------------------------------------------------ videos (played in Canopy)

    private void videos(final String kind) {
        final int my = gen;
        if (videoCache != null && System.currentTimeMillis() - videoAt < 120_000) { videosOf(kind, videoCache); return; }
        column().addView(note("Loading…"));
        load("videos", new Loaded() {
            @Override public void done(List<Entry> rows, String err) {
                if (my != gen) return;
                if (rows == null) { showColumnNote(err); return; }
                videoCache = rows;
                videoAt = System.currentTimeMillis();
                videosOf(kind, rows);
            }
        });
    }

    private static final String[][] VKINDS = {{"tv", "TV shows"}, {"movie", "Movies"}, {"mtv", "Music videos"}, {"short", "Shorts"}, {"other", "Others"}};

    private void videosOf(String kind, List<Entry> all) {
        Map<String, List<Entry>> by = new LinkedHashMap<>();
        for (Entry e : all) { List<Entry> l = by.get(e.kind); if (l == null) by.put(e.kind, l = new ArrayList<>()); l.add(e); }
        if (kind == null) { // the front: a row per kind
            LinearLayout col = column();
            if (all.isEmpty()) { col.addView(note("No videos in Mosaic yet. Put them in Movies/Mosaic (TV Shows, Movies, MTV, Shorts, Others).")); return; }
            List<Entry> going = new ArrayList<>();
            for (Entry e : all) if (e.extra > 5000 && e.extra < e.duration - 10_000) going.add(e);
            java.util.Collections.sort(going, NEWEST);
            videoRow(col, "Continue watching", going);
            for (final String[] k : VKINDS) {
                List<Entry> l = by.get(k[0]);
                if (l == null || l.isEmpty()) continue;
                final List<Entry> items = "tv".equals(k[0]) ? shows(l) : l;
                LinearLayout h = header(k[1], String.valueOf(items.size()));
                TextView more = Ui.text(getContext(), "See all", 13, pal.accent);
                more.setPadding(Ui.dp(getContext(), 12), Ui.dp(getContext(), 4), 0, Ui.dp(getContext(), 4));
                more.setOnClickListener(new OnClickListener() {
                    @Override public void onClick(View v) {
                        push(new Runnable() { @Override public void run() { gen++; videos(null); } });
                        gen++;
                        videos(k[0]);
                    }
                });
                h.addView(new View(getContext()), new LayoutParams(0, 1, 1));
                h.addView(more);
                col.addView(h);
                LinearLayout row = new LinearLayout(getContext());
                boolean poster = "tv".equals(k[0]) || "movie".equals(k[0]);
                int n = 0;
                for (int i = 0; i < items.size() && n < 20; i++, n++) {
                    final int idx = i;
                    row.addView(tile(items.get(i), poster ? 108 : 176, poster ? 1.5f : 9f / 16f, false, new Runnable() {
                        @Override public void run() { tapVideo(items, idx); }
                    }), tileLp(poster ? 108 : 176));
                }
                col.addView(hscroll(row));
            }
            return;
        }
        List<Entry> l = by.get(kind);
        if (l == null) l = new ArrayList<>();
        final List<Entry> items = "tv".equals(kind) ? shows(l) : l;
        String name = kind;
        for (String[] k : VKINDS) if (k[0].equals(kind)) name = k[1];
        boolean poster = "tv".equals(kind) || "movie".equals(kind);
        gridOf(name, items, poster ? 1.5f : 9f / 16f, false, new Click() { @Override public void on(List<Entry> a, int i) { tapVideo(a, i); } });
    }

    /** One entry per TV show (its episodes grouped). */
    private static List<Entry> shows(List<Entry> eps) {
        Map<String, Entry> by = new LinkedHashMap<>();
        Map<String, Integer> count = new HashMap<>();
        for (Entry e : eps) {
            String k = (e.show == null ? e.title : e.show).toLowerCase(java.util.Locale.ROOT);
            Entry s = by.get(k);
            if (s == null) {
                s = new Entry();
                s.kind = "show";
                s.title = e.show == null ? e.title : e.show;
                s.art = "poster:show=" + s.title;
                by.put(k, s);
            }
            Integer n = count.get(k);
            count.put(k, n == null ? 1 : n + 1);
        }
        List<Entry> out = new ArrayList<>(by.values());
        for (Entry s : out) { int n = count.get(s.title.toLowerCase(java.util.Locale.ROOT)); s.sub = n + (n == 1 ? " episode" : " episodes"); }
        java.util.Collections.sort(out, new java.util.Comparator<Entry>() { @Override public int compare(Entry a, Entry b) { return a.title.compareToIgnoreCase(b.title); } });
        return out;
    }

    private void tapVideo(List<Entry> items, int i) {
        Entry e = items.get(i);
        if ("show".equals(e.kind)) { openShow(e.title); return; }
        if ("movie".equals(e.kind)) { playVideos(java.util.Collections.singletonList(e), 0, e.extra); return; }
        playVideos(items.subList(i, items.size()), 0, e.extra);
    }

    /** A show's episodes, season by season; tapping one plays it and the ones after it. */
    private void openShow(final String show) {
        final List<Entry> eps = new ArrayList<>();
        if (videoCache != null) for (Entry e : videoCache) if ("tv".equals(e.kind) && show.equalsIgnoreCase(e.show == null ? e.title : e.show)) eps.add(e);
        java.util.Collections.sort(eps, BY_EPISODE);
        push(new Runnable() { @Override public void run() { gen++; videos(null); } });
        gen++;
        for (Entry e : eps) {
            e.sub = String.format(java.util.Locale.US, "Season %d · Episode %d", e.season, e.episode) + (e.duration > 0 ? " · " + e.duration / 60000 + " min" : "")
                    + (e.extra > 5000 ? " · " + (int) (e.extra * 100 / Math.max(1, e.duration)) + "% watched" : "");
            if (e.art == null) e.art = "content://com.grove.music.art/video/" + e.id;
        }
        listOf(show, eps, new Click() { @Override public void on(List<Entry> a, int i) { playVideos(a.subList(i, a.size()), 0, a.get(i).extra); } }, false);
    }

    private void playVideos(List<Entry> list, int index, long pos) {
        long[] ids = new long[list.size()];
        String[] titles = new String[list.size()];
        for (int i = 0; i < ids.length; i++) {
            Entry e = list.get(i);
            ids[i] = e.id;
            titles[i] = e.season > 0 ? e.title + String.format(java.util.Locale.US, " · S%02dE%02d", e.season, e.episode) : e.title;
        }
        VideoPlayerActivity.play(getContext(), ids, titles, index, pos);
        videoAt = 0; // positions change: read again next time
    }

    // ------------------------------------------------------------------ photos

    private void photos() {
        final int my = gen;
        column().addView(note("Loading…"));
        load("photos", new Loaded() {
            @Override public void done(final List<Entry> rows, String err) {
                if (my != gen) return;
                if (rows == null) { showColumnNote(err); return; }
                if (rows.isEmpty()) { showColumnNote("No photos to show (Mosaic needs permission to see your photos)."); return; }
                final long[] ids = new long[rows.size()];
                for (int i = 0; i < ids.length; i++) { ids[i] = rows.get(i).id; rows.get(i).art = "content://com.grove.music.art/photo/" + ids[i]; }
                GridView g = grid(4, rows, 1f, true);
                g.setOnItemClickListener(new android.widget.AdapterView.OnItemClickListener() {
                    @Override public void onItemClick(android.widget.AdapterView<?> p, View v, int i, long id) { PhotoViewerActivity.open(getContext(), ids, i); }
                });
                show(g);
            }
        });
    }

    // ------------------------------------------------------------------ comics & books (open in Mosaic)

    private void comics() {
        final int my = gen;
        column().addView(note("Loading…"));
        load("comics", new Loaded() {
            @Override public void done(List<Entry> rows, String err) {
                if (my != gen) return;
                if (rows == null) { showColumnNote(err); return; }
                Map<String, List<Entry>> by = group(rows);
                LinearLayout col = column();
                comicRow(col, "Continue reading", by.get("reading"));
                List<Entry> lib = by.get("library");
                if (lib != null && !lib.isEmpty()) {
                    col.addView(header("Library", String.valueOf(lib.size())));
                    gridInto(col, lib, 3, 1.45f, new Click() { @Override public void on(List<Entry> a, int i) { openMosaic("openManga", a.get(i).id); } });
                } else if (by.get("error") != null) col.addView(note("Open Mosaic's comics once, then come back (" + by.get("error").get(0).title + ")."));
                else col.addView(note("Your comic library is empty."));
            }
        });
    }

    private void readComic(Entry e) {
        Intent i = mosaicIntent();
        i.putExtra("readManga", e.id).putExtra("readChapter", e.extra);
        start(i);
    }

    private void books() {
        LinearLayout col = column();
        col.addView(header("Books", null));
        String[][] t = {{"Library", "eu.kanade.tachiyomi.SHOW_LIBRARY", "Your full Mosaic comics and offline books"},
                {"Updates", "eu.kanade.tachiyomi.SHOW_RECENTLY_UPDATED", "New chapters"},
                {"History", "eu.kanade.tachiyomi.SHOW_RECENTLY_READ", "What you read lately"},
                {"Browse", "eu.kanade.tachiyomi.SHOW_CATALOGUES", "Sources and extensions"},
                {"Downloads", "eu.kanade.tachiyomi.SHOW_DOWNLOADS", "Chapters saved on the phone"}};
        for (final String[] r : t) {
            LinearLayout card = new LinearLayout(getContext());
            card.setOrientation(VERTICAL);
            card.setBackground(Ui.layer(getContext(), pal.surface, 22));
            int p = Ui.dp(getContext(), 16);
            card.setPadding(p, p, p, p);
            TextView n = Ui.text(getContext(), r[0], 20, pal.text);
            n.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
            card.addView(n);
            card.addView(Ui.text(getContext(), r[2], 13, pal.subtext));
            card.setOnClickListener(new OnClickListener() { @Override public void onClick(View v) { openMosaic("openBooks", r[1]); } });
            LayoutParams lp = new LayoutParams(-1, -2);
            lp.bottomMargin = Ui.dp(getContext(), 8);
            col.addView(card, lp);
        }
    }

    // ------------------------------------------------------------------ stats

    private void stats(final String period) {
        final int my = gen;
        final LinearLayout col = column();
        LinearLayout chips = new LinearLayout(getContext());
        String[][] ps = {{"today", "Today"}, {"month", "This month"}, {"year", "This year"}, {"all", "All time"}};
        for (final String[] pp : ps) {
            boolean on = pp[0].equals(period);
            TextView c = Ui.text(getContext(), pp[1], 13, on ? pal.onAccent : Ui.feedFg(getContext()));
            c.setPadding(Ui.dp(getContext(), 14), Ui.dp(getContext(), 6), Ui.dp(getContext(), 14), Ui.dp(getContext(), 6));
            c.setBackground(Ui.round(on ? pal.accent : Ui.alpha(Ui.feedFg(getContext()), 0x1F), Ui.dp(getContext(), 100)));
            c.setOnClickListener(new OnClickListener() { @Override public void onClick(View v) { gen++; stats(pp[0]); } });
            LayoutParams lp = new LayoutParams(-2, -2);
            lp.rightMargin = Ui.dp(getContext(), 8);
            chips.addView(c, lp);
        }
        col.addView(hscroll(chips));
        final LinearLayout box = new LinearLayout(getContext());
        box.setOrientation(VERTICAL);
        col.addView(box);
        App.IO.execute(new Runnable() {
            @Override public void run() {
                final Map<String, String> v = new HashMap<>();
                String err = null;
                try (Cursor c = getContext().getContentResolver().query(Uri.parse(DATA + "stats"), null, period, null, null)) {
                    if (c != null && c.moveToFirst()) for (int i = 0; i < c.getColumnCount(); i++) v.put(c.getColumnName(i), c.getString(i));
                } catch (RuntimeException e) { err = e.getMessage(); CrashLog.quiet(e); }
                final String error = err;
                App.MAIN.post(new Runnable() {
                    @Override public void run() {
                        if (my != gen) return;
                        if (error != null || v.isEmpty()) { box.addView(note("Couldn't read Mosaic's stats" + (error != null ? " (" + error + ")" : ""))); return; }
                        stat(box, "Music", dur(v.get("music_ms")), num(v.get("music_plays")) + " plays", v.get("top_song") != null ? "Top song: " + v.get("top_song") : null);
                        stat(box, "Videos", dur(v.get("videos_ms")), num(v.get("videos_watched")) + " watched", v.get("top_video") != null ? "Top: " + v.get("top_video") : null);
                        stat(box, "Comics", dur(v.get("comics_ms")), num(v.get("comics_chapters")) + " chapters", v.get("top_comic") != null ? "Top: " + v.get("top_comic") : null);
                        stat(box, "Books", dur(v.get("book_ms")), num(v.get("books")) + " books", v.get("top_book") != null ? "Top: " + v.get("top_book") : null);
                        if (v.get("top_artist") != null) stat(box, "Top artist", v.get("top_artist"), num(v.get("top_artist_plays")) + " plays", null);
                    }
                });
            }
        });
    }

    private void stat(LinearLayout box, String what, String big, String sub, String extra) {
        LinearLayout card = new LinearLayout(getContext());
        card.setOrientation(VERTICAL);
        card.setBackground(Ui.layer(getContext(), pal.surface, 22));
        int p = Ui.dp(getContext(), 16);
        card.setPadding(p, p, p, p);
        card.addView(Ui.text(getContext(), what, 13, pal.accent));
        TextView b = Ui.text(getContext(), big, 28, pal.text);
        b.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        card.addView(b);
        card.addView(Ui.text(getContext(), sub, 13, pal.subtext));
        if (extra != null) card.addView(line(extra, 13, pal.subtext, false));
        LayoutParams lp = new LayoutParams(-1, -2);
        lp.bottomMargin = Ui.dp(getContext(), 8);
        box.addView(card, lp);
    }

    private static long parse(String s) { try { return s == null ? 0 : Long.parseLong(s); } catch (NumberFormatException e) { return 0; } }
    private static String num(String s) { return String.valueOf(parse(s)); }
    private static String dur(String ms) {
        long m = parse(ms) / 60000;
        return m >= 60 ? (m / 60) + " h " + (m % 60) + " min" : m + " min";
    }

    // ------------------------------------------------------------------ reading Mosaic

    interface Loaded { void done(List<Entry> rows, String err); }
    interface Click { void on(List<Entry> all, int i); }

    /** Last answers, also kept on disk: the page shows them at once, then quietly asks Mosaic again. */
    private static final Map<String, List<Entry>> CACHE = new java.util.concurrent.ConcurrentHashMap<>();
    private static final Map<String, Long> CACHE_AT = new java.util.concurrent.ConcurrentHashMap<>();

    private static java.io.File cacheFile(Context c, String path) {
        return new java.io.File(c.getCacheDir(), "mosaic_" + path.replaceAll("[^a-z]", "_") + ".bin");
    }

    @SuppressWarnings("unchecked")
    private static List<Entry> fromDisk(Context c, String path) {
        java.io.File f = cacheFile(c, path);
        if (!f.exists()) return null;
        try (java.io.ObjectInputStream in = new java.io.ObjectInputStream(new java.io.BufferedInputStream(new java.io.FileInputStream(f)))) {
            Object o = in.readObject();
            return o instanceof ArrayList ? (List<Entry>) o : null;
        } catch (java.io.IOException | ClassNotFoundException | RuntimeException e) {
            CrashLog.quiet(e);
            CrashLog.fileStep(f.delete(), "old Mosaic cache");
            return null;
        }
    }

    private static void toDisk(Context c, String path, List<Entry> rows) {
        try (java.io.ObjectOutputStream out = new java.io.ObjectOutputStream(new java.io.BufferedOutputStream(new java.io.FileOutputStream(cacheFile(c, path))))) {
            out.writeObject(new ArrayList<>(rows));
        } catch (java.io.IOException | RuntimeException e) { CrashLog.quiet(e); }
    }

    private static String sig(List<Entry> rows) {
        StringBuilder b = new StringBuilder().append(rows.size());
        for (Entry e : rows) b.append('|').append(e.id).append(e.title).append(e.sub).append(e.extra).append(e.art);
        return b.toString();
    }

    /** Swiping toward the page: start asking Mosaic before it's on screen. */
    void prefetch() {
        String[] paths = "Home".equals(tab) ? new String[]{"home?part=music", "home?part=video", "home?part=reading"}
                : "Videos".equals(tab) ? new String[]{"videos"} : "Photos".equals(tab) ? new String[]{"photos"} : "Comics".equals(tab) ? new String[]{"comics"} : new String[0];
        for (String p : paths) fetch(getContext(), p, null);
    }

    private void load(String path, Loaded out) { load(getContext(), path, out); }

    private static void load(final Context c, final String path, final Loaded out) {
        List<Entry> mem = CACHE.get(path);
        if (mem != null) out.done(mem, null);
        Long at = CACHE_AT.get(path);
        if (mem != null && at != null && System.currentTimeMillis() - at < 30_000) return; // fresh enough
        fetch(c, path, out);
    }

    /** Asks Mosaic (off the main thread, several at once); every page waiting hears when the answer changed. */
    private static final ExecutorService ASK = Executors.newFixedThreadPool(3);
    private static final Map<String, List<Loaded>> WAITERS = new HashMap<>();

    private static void fetch(final Context c, final String path, final Loaded out) {
        synchronized (WAITERS) {
            List<Loaded> w = WAITERS.get(path);
            if (w != null) { if (out != null) w.add(out); return; } // already asking: just wait for that answer
            w = new ArrayList<>();
            if (out != null) w.add(out);
            WAITERS.put(path, w);
        }
        ASK.execute(new Runnable() {
            @Override public void run() {
                if (CACHE.get(path) == null) { // first time since Canopy started: the last answer from disk, shown at once
                    final List<Entry> disk = fromDisk(c, path);
                    if (disk != null && CACHE.get(path) == null) { CACHE.put(path, disk); tell(path, disk, null, false); }
                }
                List<Entry> rows = new ArrayList<>();
                String err = null;
                try (Cursor cur = c.getContentResolver().query(Uri.parse(DATA + path), null, null, null, null)) {
                    if (cur == null) err = "Mosaic didn't answer";
                    else if (cur.getColumnIndex("id") < 0) err = "Update Mosaic to see this here";
                    else while (cur.moveToNext()) rows.add(entry(cur));
                } catch (RuntimeException e) {
                    err = "Update Mosaic to see this here (" + (e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName()) + ")";
                    CrashLog.quiet(e);
                }
                List<Entry> old = CACHE.get(path);
                if (err == null) {
                    CACHE_AT.put(path, System.currentTimeMillis());
                    if (old != null && sig(old).equals(sig(rows))) { tell(path, null, null, true); return; } // nothing new: pages stay as they are
                    CACHE.put(path, rows);
                    toDisk(c, path, rows);
                    tell(path, rows, null, true);
                } else tell(path, old, old != null ? null : err, true); // keep showing the last answer if there is one
            }
        });
    }

    /** Hands an answer to the pages waiting for it (main thread); last = the asking is over. */
    private static void tell(String path, final List<Entry> rows, final String err, boolean last) {
        final List<Loaded> w;
        synchronized (WAITERS) {
            List<Loaded> l = last ? WAITERS.remove(path) : WAITERS.get(path);
            w = l == null ? new ArrayList<Loaded>() : new ArrayList<>(l);
        }
        if (rows == null && err == null) return;
        App.MAIN.post(new Runnable() { @Override public void run() { for (Loaded o : w) o.done(rows, err); } });
    }

    private static Entry entry(Cursor c) {
        Entry e = new Entry();
        e.section = str(c, "section", "");
        e.kind = str(c, "kind", e.section);
        e.title = str(c, "title", "");
        e.sub = str(c, "subtitle", str(c, "chapter", ""));
        e.art = str(c, "art", null);
        e.id = num(c, "id");
        e.extra = Math.max(num(c, "extra"), Math.max(num(c, "position"), num(c, "chapterId")));
        e.show = str(c, "show", null);
        e.season = (int) num(c, "season");
        e.episode = (int) num(c, "episode");
        e.year = (int) num(c, "year");
        e.duration = num(c, "duration");
        e.added = num(c, "added");
        e.unread = (int) num(c, "unread");
        if ("movie".equals(e.kind)) { e.art = "poster:movie=" + e.id; e.sub = e.year > 0 ? String.valueOf(e.year) : ""; }
        else if (("mtv".equals(e.kind) || "short".equals(e.kind) || "other".equals(e.kind)) && e.art == null) e.art = "content://com.grove.music.art/video/" + e.id;
        if (e.unread > 0) e.sub = e.unread + " unread";
        return e;
    }

    private static String str(Cursor c, String col, String def) { int i = c.getColumnIndex(col); return i < 0 || c.isNull(i) ? def : c.getString(i); }
    private static long num(Cursor c, String col) { int i = c.getColumnIndex(col); return i < 0 || c.isNull(i) ? 0 : c.getLong(i); }

    private static Map<String, List<Entry>> group(List<Entry> rows) {
        Map<String, List<Entry>> by = new HashMap<>();
        for (Entry e : rows) { List<Entry> l = by.get(e.section); if (l == null) by.put(e.section, l = new ArrayList<>()); l.add(e); }
        return by;
    }

    private Intent mosaicIntent() {
        return new Intent(Intent.ACTION_MAIN).setClassName(PKG, PKG + ".MainActivity").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
    }

    private void openMosaic(String extra, Object value) {
        Intent i = mosaicIntent();
        if (value instanceof Long) i.putExtra(extra, (long) (Long) value);
        else if (value instanceof Boolean) i.putExtra(extra, (boolean) (Boolean) value);
        else i.putExtra(extra, String.valueOf(value));
        start(i);
    }

    private void start(Intent i) {
        try { getContext().startActivity(i); }
        catch (RuntimeException e) { CrashLog.quiet(e); Ui.toast(getContext(), "Couldn't open Mosaic"); }
    }

    // ------------------------------------------------------------------ building blocks

    private LinearLayout column() {
        ScrollView sv = new ScrollView(getContext());
        sv.setVerticalScrollBarEnabled(false);
        sv.setClipToPadding(false);
        LinearLayout col = new LinearLayout(getContext());
        col.setOrientation(VERTICAL);
        col.setPadding(Ui.dp(getContext(), 12), 0, Ui.dp(getContext(), 12), Ui.dp(getContext(), 24));
        sv.addView(col);
        show(sv);
        return col;
    }

    private void showColumnNote(String s) { column().addView(note(s)); }

    private LinearLayout box(LinearLayout col) {
        LinearLayout b = new LinearLayout(getContext());
        b.setOrientation(VERTICAL);
        col.addView(b);
        return b;
    }

    private void show(View v) {
        content.removeAllViews();
        content.addView(v, new FrameLayout.LayoutParams(-1, -1));
    }

    private void listOf(String title, final List<Entry> items, final Click click, boolean songs) {
        LinearLayout box = new LinearLayout(getContext());
        box.setOrientation(VERTICAL);
        LinearLayout h = header(title, String.valueOf(items.size()));
        if (songs && !items.isEmpty() && !items.get(0).browsable) {
            h.addView(new View(getContext()), new LayoutParams(0, 1, 1));
            TextView sh = Ui.text(getContext(), "Shuffle", 13, pal.onAccent);
            sh.setPadding(Ui.dp(getContext(), 14), Ui.dp(getContext(), 6), Ui.dp(getContext(), 14), Ui.dp(getContext(), 6));
            sh.setBackground(Ui.round(pal.accent, Ui.dp(getContext(), 100)));
            sh.setOnClickListener(new OnClickListener() { @Override public void onClick(View v) { MosaicMusic.shuffle(getContext(), items); } });
            h.addView(sh);
        }
        h.setPadding(Ui.dp(getContext(), 16), h.getPaddingTop(), Ui.dp(getContext(), 16), h.getPaddingBottom());
        box.addView(h);
        android.widget.ListView lv = new android.widget.ListView(getContext());
        lv.setDivider(null);
        lv.setSelector(new android.graphics.drawable.ColorDrawable(0));
        lv.setClipToPadding(false);
        lv.setPadding(Ui.dp(getContext(), 8), 0, Ui.dp(getContext(), 8), Ui.dp(getContext(), 24));
        lv.setAdapter(new RowAdapter(items));
        lv.setOnItemClickListener(itemClick(items, click));
        box.addView(lv, new LayoutParams(-1, 0, 1));
        show(box);
    }

    private void gridOf(String title, final List<Entry> items, float aspect, boolean round, final Click click) {
        LinearLayout box = new LinearLayout(getContext());
        box.setOrientation(VERTICAL);
        LinearLayout h = header(title, String.valueOf(items.size()));
        h.setPadding(Ui.dp(getContext(), 16), h.getPaddingTop(), Ui.dp(getContext(), 16), h.getPaddingBottom());
        box.addView(h);
        GridView g = grid(aspect < 1f ? 2 : 3, items, aspect, false);
        if (round) g.setTag(Boolean.TRUE);
        g.setOnItemClickListener(itemClick(items, click));
        box.addView(g, new LayoutParams(-1, 0, 1));
        show(box);
    }

    private GridView grid(int cols, List<Entry> items, float aspect, boolean bare) {
        GridView g = new GridView(getContext());
        g.setNumColumns(cols);
        int gap = Ui.dp(getContext(), bare ? 2 : 10);
        g.setHorizontalSpacing(gap);
        g.setVerticalSpacing(gap);
        g.setClipToPadding(false);
        g.setPadding(Ui.dp(getContext(), 12), 0, Ui.dp(getContext(), 12), Ui.dp(getContext(), 24));
        g.setSelector(new android.graphics.drawable.ColorDrawable(0));
        g.setAdapter(new TileAdapter(items, aspect, bare));
        return g;
    }

    /** A fixed grid inside a scrolling column (short lists, e.g. a comic library). */
    private void gridInto(LinearLayout col, final List<Entry> items, int cols, float aspect, final Click click) {
        LinearLayout row = null;
        for (int i = 0; i < items.size(); i++) {
            if (i % cols == 0) { row = new LinearLayout(getContext()); LayoutParams rl = new LayoutParams(-1, -2); rl.bottomMargin = Ui.dp(getContext(), 10); col.addView(row, rl); }
            final int idx = i;
            LayoutParams lp = new LayoutParams(0, -2, 1);
            lp.rightMargin = i % cols == cols - 1 ? 0 : Ui.dp(getContext(), 10);
            row.addView(tile(items.get(i), 0, aspect, false, clickAt(click, items, idx)), lp);
        }
        if (row != null) for (int k = items.size() % cols; k > 0 && k < cols; k++) row.addView(new View(getContext()), new LayoutParams(0, 1, 1));
    }

    /** A picture (w × aspect tall) with two lines of text under it. */
    private View tile(Entry e, int widthDp, float aspect, boolean round, final Runnable tap) {
        LinearLayout t = new LinearLayout(getContext());
        t.setOrientation(VERTICAL);
        RatioImage iv = new RatioImage(getContext(), aspect);
        iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        iv.setBackground(Ui.round(pal.surfaceAlt, Ui.dp(getContext(), 14)));
        clip(iv, round ? -1 : Ui.dp(getContext(), 14));
        t.addView(iv, new LayoutParams(-1, -2));
        TextView name = line(e.title, 13, Ui.feedFg(getContext()), true);
        name.setPadding(Ui.dp(getContext(), 2), Ui.dp(getContext(), 6), Ui.dp(getContext(), 2), 0);
        t.addView(name);
        if (e.sub != null && !e.sub.isEmpty()) {
            TextView s = line(e.sub, 11, Ui.alpha(Ui.feedFg(getContext()), 0xAA), false);
            s.setPadding(Ui.dp(getContext(), 2), 0, Ui.dp(getContext(), 2), 0);
            t.addView(s);
        }
        t.setOnClickListener(safeClick(tap));
        pic(iv, e.art, Ui.dp(getContext(), Math.max(widthDp, 120)));
        return t;
    }

    private LayoutParams tileLp(int widthDp) {
        LayoutParams lp = new LayoutParams(Ui.dp(getContext(), widthDp), -2);
        lp.rightMargin = Ui.dp(getContext(), 10);
        return lp;
    }

    private View hscroll(View row) {
        HorizontalScrollView hs = new HorizontalScrollView(getContext());
        hs.setHorizontalScrollBarEnabled(false);
        hs.setOverScrollMode(OVER_SCROLL_NEVER);
        hs.addView(row);
        return hs;
    }

    private LinearLayout header(String title, String count) {
        LinearLayout h = new LinearLayout(getContext());
        h.setGravity(Gravity.CENTER_VERTICAL);
        h.setPadding(Ui.dp(getContext(), 4), Ui.dp(getContext(), 14), Ui.dp(getContext(), 4), Ui.dp(getContext(), 8));
        TextView t = line(title, 17, Ui.feedFg(getContext()), true);
        h.addView(t, new LayoutParams(-2, -2));
        if (count != null) h.addView(Ui.text(getContext(), "  " + count, 14, Ui.alpha(Ui.feedFg(getContext()), 0x99)));
        return h;
    }

    private TextView note(String s) {
        TextView t = Ui.text(getContext(), s, 14, pal.subtext);
        t.setBackground(Ui.layer(getContext(), pal.surface, 22));
        int p = Ui.dp(getContext(), 14);
        t.setPadding(p, p, p, p);
        LayoutParams lp = new LayoutParams(-1, -2);
        lp.topMargin = Ui.dp(getContext(), 8);
        t.setLayoutParams(lp);
        return t;
    }

    private TextView line(String s, float sp, int color, boolean bold) {
        TextView t = Ui.text(getContext(), s == null ? "" : s, sp, color);
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        if (bold) t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return t;
    }

    private static final java.util.Comparator<Entry> NEWEST = new java.util.Comparator<Entry>() {
        @Override public int compare(Entry a, Entry b) { return Long.compare(b.added, a.added); }
    };
    private static final java.util.Comparator<Entry> BY_EPISODE = new java.util.Comparator<Entry>() {
        @Override public int compare(Entry a, Entry b) { return a.season != b.season ? Integer.compare(a.season, b.season) : Integer.compare(a.episode, b.episode); }
    };

    private static OnClickListener safeClick(final Runnable r) {
        return new OnClickListener() { @Override public void onClick(View v) { try { r.run(); } catch (RuntimeException e) { CrashLog.quiet(e); } } };
    }

    private static android.widget.AdapterView.OnItemClickListener itemClick(final List<Entry> items, final Click click) {
        return new android.widget.AdapterView.OnItemClickListener() {
            @Override public void onItemClick(android.widget.AdapterView<?> p, View v, int i, long id) { click.on(items, i); }
        };
    }

    private static Runnable clickAt(final Click click, final List<Entry> items, final int i) {
        return new Runnable() { @Override public void run() { click.on(items, i); } };
    }

    /** r < 0: a circle. */
    private static void clip(View v, final int r) {
        v.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View view, Outline o) {
                if (r < 0) o.setOval(0, 0, view.getWidth(), view.getHeight());
                else o.setRoundRect(0, 0, view.getWidth(), view.getHeight(), r);
            }
        });
        v.setClipToOutline(true);
    }

    /** An image as tall as its width times a ratio. */
    private static final class RatioImage extends ImageView {
        private final float ratio;
        RatioImage(Context c, float ratio) { super(c); this.ratio = ratio; }
        @Override protected void onMeasure(int w, int h) {
            int pw = MeasureSpec.getSize(w);
            super.onMeasure(w, MeasureSpec.makeMeasureSpec(Math.round(pw * ratio), MeasureSpec.EXACTLY));
        }
    }

    private final class TileAdapter extends BaseAdapter {
        private final List<Entry> items;
        private final float aspect;
        private final boolean bare;
        TileAdapter(List<Entry> items, float aspect, boolean bare) { this.items = items; this.aspect = aspect; this.bare = bare; }
        @Override public int getCount() { return items.size(); }
        @Override public Object getItem(int i) { return items.get(i); }
        @Override public long getItemId(int i) { return i; }
        @Override public View getView(int i, View convert, ViewGroup parent) {
            Entry e = items.get(i);
            if (bare) {
                RatioImage iv = convert instanceof RatioImage ? (RatioImage) convert : new RatioImage(getContext(), aspect);
                iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
                iv.setBackgroundColor(pal.surfaceAlt);
                pic(iv, e.art, Ui.dp(getContext(), 110));
                return iv;
            }
            LinearLayout t = convert instanceof LinearLayout && convert.getTag() instanceof Holder ? (LinearLayout) convert : null;
            Holder hd;
            if (t == null) {
                t = new LinearLayout(getContext());
                t.setOrientation(VERTICAL);
                RatioImage iv = new RatioImage(getContext(), aspect);
                iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
                iv.setBackground(Ui.round(pal.surfaceAlt, Ui.dp(getContext(), 14)));
                clip(iv, parent.getTag() != null ? -1 : Ui.dp(getContext(), 14));
                t.addView(iv, new LayoutParams(-1, -2));
                TextView n = line("", 13, Ui.feedFg(getContext()), true);
                n.setPadding(Ui.dp(getContext(), 2), Ui.dp(getContext(), 6), Ui.dp(getContext(), 2), 0);
                t.addView(n);
                TextView s = line("", 11, Ui.alpha(Ui.feedFg(getContext()), 0xAA), false);
                s.setPadding(Ui.dp(getContext(), 2), 0, Ui.dp(getContext(), 2), Ui.dp(getContext(), 4));
                t.addView(s);
                hd = new Holder(iv, n, s);
                t.setTag(hd);
            } else hd = (Holder) t.getTag();
            hd.a.setText(e.title);
            hd.b.setText(e.sub);
            pic(hd.iv, e.art, Ui.dp(getContext(), 160));
            return t;
        }
    }

    /** A recycled row's or tile's parts. */
    private static final class Holder {
        final ImageView iv;
        final TextView a, b;
        Holder(ImageView iv, TextView a, TextView b) { this.iv = iv; this.a = a; this.b = b; }
    }

    private final class RowAdapter extends BaseAdapter {
        private final List<Entry> items;
        RowAdapter(List<Entry> items) { this.items = items; }
        @Override public int getCount() { return items.size(); }
        @Override public Object getItem(int i) { return items.get(i); }
        @Override public long getItemId(int i) { return i; }
        @Override public View getView(int i, View convert, ViewGroup parent) {
            Entry e = items.get(i);
            LinearLayout r = convert instanceof LinearLayout && convert.getTag() instanceof Holder ? (LinearLayout) convert : null;
            Holder hd;
            if (r == null) {
                r = new LinearLayout(getContext());
                r.setGravity(Gravity.CENTER_VERTICAL);
                r.setPadding(Ui.dp(getContext(), 8), Ui.dp(getContext(), 6), Ui.dp(getContext(), 8), Ui.dp(getContext(), 6));
                ImageView iv = new ImageView(getContext());
                iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
                iv.setBackground(Ui.round(pal.surfaceAlt, Ui.dp(getContext(), 10)));
                clip(iv, Ui.dp(getContext(), 10));
                r.addView(iv, new LayoutParams(Ui.dp(getContext(), 52), Ui.dp(getContext(), 52)));
                LinearLayout tx = new LinearLayout(getContext());
                tx.setOrientation(VERTICAL);
                tx.setPadding(Ui.dp(getContext(), 12), 0, 0, 0);
                TextView a = line("", 15, Ui.feedFg(getContext()), true), b = line("", 12, Ui.alpha(Ui.feedFg(getContext()), 0xAA), false);
                tx.addView(a);
                tx.addView(b);
                r.addView(tx, new LayoutParams(0, -2, 1));
                hd = new Holder(iv, a, b);
                r.setTag(hd);
            } else hd = (Holder) r.getTag();
            ImageView iv = hd.iv;
            hd.a.setText(e.title);
            hd.b.setText(e.sub);
            iv.getLayoutParams().width = Ui.dp(getContext(), e.season > 0 ? 92 : 52);
            pic(iv, e.art, Ui.dp(getContext(), 92));
            return r;
        }
    }

    // ------------------------------------------------------------------ pictures

    /** Loads a picture into iv (recycled views: only the latest request lands). "poster:…" asks Mosaic for the poster first. */
    private void pic(final ImageView iv, final String art, final int px) {
        iv.setTag(R.id.tab_id, art);
        if (art == null) { iv.setImageDrawable(null); return; }
        Bitmap b = PICS.get(art);
        if (b != null) { iv.setImageBitmap(b); return; }
        iv.setImageDrawable(null);
        final int my = gen;
        final Context c = getContext();
        LOADER.execute(new Runnable() {
            @Override public void run() {
                if (my != gen) return;
                String uri = art;
                if (art.startsWith("poster:")) {
                    uri = null;
                    String q = art.substring(7);
                    int eq = q.indexOf('=');
                    try (Cursor cur = c.getContentResolver().query(POSTER.buildUpon().appendQueryParameter(q.substring(0, eq), q.substring(eq + 1)).build(), null, null, null, null)) {
                        if (cur != null && cur.moveToFirst()) uri = cur.getString(0);
                    } catch (RuntimeException e) { CrashLog.quiet(e); }
                }
                final Bitmap bmp = uri != null ? decode(c, uri, px) : null;
                if (bmp == null) return;
                PICS.put(art, bmp);
                App.MAIN.post(new Runnable() { @Override public void run() { if (art.equals(iv.getTag(R.id.tab_id))) iv.setImageBitmap(bmp); } });
            }
        });
    }

    private static Bitmap decode(Context c, String uri, int want) {
        try {
            Uri u = Uri.parse(uri);
            android.graphics.BitmapFactory.Options o = new android.graphics.BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            try (java.io.InputStream in = c.getContentResolver().openInputStream(u)) { if (in == null) return null; android.graphics.BitmapFactory.decodeStream(in, null, o); }
            int s = 1;
            while (o.outWidth / (s * 2) >= want && o.outHeight / (s * 2) >= want) s *= 2;
            o.inJustDecodeBounds = false;
            o.inSampleSize = s;
            try (java.io.InputStream in = c.getContentResolver().openInputStream(u)) { return in == null ? null : android.graphics.BitmapFactory.decodeStream(in, null, o); }
        } catch (java.io.IOException | RuntimeException e) {
            CrashLog.quiet(e);
            return null;
        }
    }

    /** One button's action on a player. */
    private static final class Transport implements Runnable {
        static final int PREV = 0, PLAY_PAUSE = 1, NEXT = 2;
        private final MediaController mc;
        private final int what;
        private final boolean playing;
        Transport(MediaController mc, int what, boolean playing) { this.mc = mc; this.what = what; this.playing = playing; }
        @Override public void run() {
            MediaController.TransportControls t = mc.getTransportControls();
            if (what == PREV) t.skipToPrevious();
            else if (what == NEXT) t.skipToNext();
            else if (playing) t.pause();
            else t.play();
        }
    }
}
