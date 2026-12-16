package org.canopy.launcher;

import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.Outline;
import android.graphics.Typeface;
import android.media.session.MediaController;
import android.net.Uri;
import android.text.TextUtils;
import android.util.LruCache;
import android.view.Gravity;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * The feed's Media tab: what Mosaic is playing now (song and video, with controls) and every TV show
 * and movie in Mosaic, with posters. Tapping opens the show, the movie or the player in Mosaic.
 */
final class MediaTab {
    static final String TAB = "media";
    private static final String OLD = "old Mosaic";
    private static final String PKG = MusicHistory.MOSAIC;
    private static final Uri NOW = Uri.parse("content://com.grove.music.mediastats/now");
    private static final Uri LIBRARY = Uri.parse("content://com.grove.music.mediastats/library");
    private static final Uri POSTER = Uri.parse("content://com.grove.music.mediastats/poster");

    /** Posters and covers, kept while Canopy runs (about 12 MB at most). */
    private static final LruCache<String, Bitmap> PICS = new LruCache<String, Bitmap>(12 * 1024 * 1024) {
        @Override protected int sizeOf(String k, Bitmap b) { return b.getByteCount(); }
    };
    /** Posters load three at a time, apart from the feed's own work. */
    private static final ExecutorService LOADER = Executors.newFixedThreadPool(3);
    /** The library, kept a few minutes: shows and movies don't change while you flip between tabs. */
    private static List<Item> library;
    private static long libraryAt;

    private static final class Item { String kind, title, key, sub; int year, episodes, seasons; long id; String art; int playing; }

    private final Context c;
    private final FeedPage host;
    private final Ui.Palette pal;
    private final int surf;
    private final LinearLayout root, nowBox;
    private final ScrollView scroll;
    private int generation;
    private boolean shown;

    private final Runnable sessionsChanged = new Runnable() { @Override public void run() { if (shown) loadNow(); } };

    /** the last Mosaic video frame shown, for the tab's chip when no song is playing */
    private Bitmap videoArt;

    MediaTab(FeedPage host, Ui.Palette pal, int surf) {
        this.host = host;
        this.c = host.getContext();
        this.pal = pal;
        this.surf = surf;
        scroll = new ScrollView(c);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setClipToPadding(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        root = new LinearLayout(c);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(Ui.dp(c, 12), Ui.dp(c, 4), Ui.dp(c, 12), Ui.dp(c, 24));
        nowBox = new LinearLayout(c);
        nowBox.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(root);
    }

    View view() { return scroll; }

    static boolean available(Context c) { return Ui.groveProvider(c, NOW.getAuthority(), PKG); }

    /** Cover of the song playing (any app), else the frame of Mosaic's video, else null. */
    Bitmap nowArt() {
        Bitmap b = art(MusicHistory.metaOf(MusicHistory.current()));
        return b != null ? b : videoArt;
    }

    private static Bitmap art(android.media.MediaMetadata md) {
        if (md == null) return null;
        Bitmap b = md.getBitmap(android.media.MediaMetadata.METADATA_KEY_ALBUM_ART);
        if (b == null) b = md.getBitmap(android.media.MediaMetadata.METADATA_KEY_ART);
        if (b == null) b = md.getBitmap(android.media.MediaMetadata.METADATA_KEY_DISPLAY_ICON);
        return b;
    }

    /** A song started, changed or paused in any app. */
    void musicChanged() { if (shown) loadNow(); }

    /** The tab became visible: fill it and follow Mosaic's players while it stays visible. */
    void show() {
        shown = true;
        MusicHistory.addMosaicListener(sessionsChanged);
        build();
    }

    void hide() {
        shown = false;
        generation++;
        MusicHistory.removeMosaicListener(sessionsChanged);
    }

    void setBottomPadding(int px) { scroll.setPadding(0, 0, 0, px); }

    private void build() {
        final int gen = ++generation;
        root.removeAllViews();
        root.addView(header("Now playing", null));
        root.addView(nowBox);
        loadNow();
        addMusic();
        if (!available(c)) return;
        final LinearLayout libBox = new LinearLayout(c);
        libBox.setOrientation(LinearLayout.VERTICAL);
        root.addView(libBox);
        if (library != null && System.currentTimeMillis() - libraryAt < 5 * 60_000L) { fillLibrary(libBox, library, gen); return; }
        libBox.addView(note("Loading your TV shows and movies…"));
        App.IO.execute(new Runnable() {
            @Override public void run() {
                final String[] err = {null};
                final List<Item> items = query(LIBRARY, err);
                App.MAIN.post(new Runnable() {
                    @Override public void run() {
                        if (gen != generation) return;
                        libBox.removeAllViews();
                        if (items == null) {
                            libBox.addView(header("TV shows and movies", null));
                            libBox.addView(note(OLD.equals(err[0]) ? "Update Mosaic to see your TV shows and movies here."
                                    : "Couldn't read Mosaic's library (" + err[0] + "). Open Mosaic once, then come back."));
                            return;
                        }
                        library = items;
                        libraryAt = System.currentTimeMillis();
                        fillLibrary(libBox, items, gen);
                    }
                });
            }
        });
    }

    // ------------------------------------------------------------------ now playing

    private void loadNow() {
        final int gen = generation;
        if (!available(c)) { fillNow(new ArrayList<Item>()); return; }
        App.IO.execute(new Runnable() {
            @Override public void run() {
                final String[] err = {null};
                List<Item> got = query(NOW, err);
                final List<Item> items = got != null ? got : new ArrayList<Item>(); // an older Mosaic: just the players' own info
                for (Item it : items) pic(it.art);
                App.MAIN.post(new Runnable() { @Override public void run() { if (gen == generation) fillNow(items); } });
            }
        });
    }

    private void fillNow(List<Item> mosaic) {
        nowBox.removeAllViews();
        if (!host.notificationAccess()) {
            TextView n = note("Allow notification access so Canopy can show what's playing in your music apps (it stays on this phone). Tap here.");
            n.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    try { c.startActivity(new Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }
                    catch (RuntimeException e) { CrashLog.quiet(e); Ui.toast(c, "Open Settings → Notifications → Device & app notifications"); }
                }
            });
            nowBox.addView(n);
        }
        videoArt = null;
        // the song playing in any app (Spotify, YouTube Music, Mosaic…)
        final MediaController mc = MusicHistory.current();
        android.media.MediaMetadata md = MusicHistory.metaOf(mc);
        String songTitle = md != null ? MusicHistory.title(md) : null;
        if (songTitle != null) {
            final String pkg = mc.getPackageName();
            String a = MusicHistory.artist(md);
            String sub = (a == null || a.isEmpty() ? "" : a + " · ") + host.appLabel(pkg);
            android.graphics.drawable.Drawable fallback = null;
            Bitmap b = art(md);
            if (b == null) try { fallback = c.getPackageManager().getApplicationIcon(pkg); } catch (android.content.pm.PackageManager.NameNotFoundException e) { CrashLog.quiet(e); }
            nowBox.addView(nowCard("Music", songTitle, sub, b, fallback, mc, true, MusicHistory.isPlaying(mc), new Runnable() {
                @Override public void run() { if (PKG.equals(pkg)) open("openPlaying", Boolean.TRUE); else host.openApp(pkg); }
            }));
        }
        // Mosaic: its video (and its song, if the player above isn't it)
        for (final Item it : mosaic) {
            boolean video = "video".equals(it.kind);
            if (!video && (songTitle != null || !"music".equals(it.kind))) continue;
            Bitmap b = it.art != null ? PICS.get(it.art) : null;
            if (video && b != null) videoArt = b;
            MediaController vc = MusicHistory.mosaicPlayer(it.title);
            nowBox.addView(nowCard(video ? "Video · Mosaic" : "Music · Mosaic", it.title, it.sub, b, null, vc, !video,
                    vc != null ? MusicHistory.isPlaying(vc) : it.playing == 1, new Runnable() {
                @Override public void run() { if ("video".equals(it.kind)) open(null, null); else open("openPlaying", Boolean.TRUE); }
            }));
        }
        if (nowBox.getChildCount() == 0 || (nowBox.getChildCount() == 1 && !host.notificationAccess())) nowBox.addView(note("Nothing is playing right now."));
        host.updateMediaChip();
    }

    private View nowCard(String label, String title, String sub, Bitmap b, android.graphics.drawable.Drawable fallback,
                         MediaController mc, boolean prevNext, boolean playing, final Runnable tap) {
        final boolean video = label.startsWith("Video");
        LinearLayout card = new LinearLayout(c);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setBackground(Ui.layer(c, surf, 22));
        int p = Ui.dp(c, 10);
        card.setPadding(p, p, Ui.dp(c, 4), p);
        ImageView art = new ImageView(c);
        art.setScaleType(ImageView.ScaleType.CENTER_CROP);
        clip(art, Ui.dp(c, 12));
        art.setBackground(Ui.round(pal.surfaceAlt, Ui.dp(c, 12)));
        if (b != null) art.setImageBitmap(b);
        else if (fallback != null) { art.setImageDrawable(fallback); art.setScaleType(ImageView.ScaleType.FIT_CENTER); int q = Ui.dp(c, 10); art.setPadding(q, q, q, q); }
        else { art.setImageDrawable(Ui.tinted(c, video ? R.drawable.ic_play : R.drawable.ic_music, pal.subtext)); art.setScaleType(ImageView.ScaleType.CENTER_INSIDE); }
        card.addView(art, new LinearLayout.LayoutParams(Ui.dp(c, video ? 104 : 64), Ui.dp(c, video ? 58 : 64)));
        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(Ui.dp(c, 12), 0, Ui.dp(c, 4), 0);
        TextView kind = Ui.text(c, label, 11, pal.accent);
        kind.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        col.addView(kind);
        col.addView(line(title, 15, pal.text, true));
        if (sub != null && !sub.isEmpty()) col.addView(line(sub, 13, pal.subtext, false));
        card.addView(col, new LinearLayout.LayoutParams(0, -2, 1));
        if (mc != null) {
            if (prevNext) card.addView(control(R.drawable.ic_skip_prev, "Previous", new Transport(mc, Transport.PREV, false)));
            card.addView(control(playing ? R.drawable.ic_pause : R.drawable.ic_play, playing ? "Pause" : "Play", new Transport(mc, Transport.PLAY_PAUSE, playing)));
            card.addView(control(R.drawable.ic_skip_next, "Next", new Transport(mc, Transport.NEXT, false)));
        }
        card.setOnClickListener(onTap(tap));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = Ui.dp(c, 8);
        card.setLayoutParams(lp);
        return card;
    }

    // ------------------------------------------------------------------ your music (all apps)

    private void addMusic() {
        MusicHistory.ensureLoaded(c);
        List<MusicHistory.Track> top = MusicHistory.topTracks(12);
        if (!top.isEmpty()) {
            LinearLayout h = header("On repeat", "last 30 days");
            h.addView(new View(c), new LinearLayout.LayoutParams(0, 1, 1));
            AppRepository repo = AppRepository.get(c);
            for (final String pkg : MusicHistory.topApps(3)) { // the apps you play in most, as small icons
                AppInfo a = repo.findByPackage(pkg);
                if (a == null || a.icon == null) continue;
                ImageView ai = new ImageView(c);
                ai.setImageDrawable(host.monoIcon(a.icon));
                ai.setColorFilter(Ui.feedFg(c));
                ai.setContentDescription(String.valueOf(a.label));
                ai.setTooltipText(a.label);
                ai.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { host.openApp(pkg); } });
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Ui.dp(c, 18), Ui.dp(c, 18));
                lp.leftMargin = Ui.dp(c, 10);
                h.addView(ai, lp);
            }
            root.addView(h);
            LinearLayout row = new LinearLayout(c);
            for (final MusicHistory.Track tr : top) {
                String sub = (tr.artist.isEmpty() ? "" : tr.artist + " · ") + tr.plays + (tr.plays == 1 ? " play" : " plays");
                row.addView(musicTile(host.musicPic(tr, null, false, Ui.dp(c, 108)), tr.title, sub, false, new Runnable() {
                    @Override public void run() { host.playFromSearch(tr.pkg, tr.title, tr.artist, false); }
                }), tileLp());
            }
            root.addView(hscroll(row));
        }
        List<String[]> artists = MusicHistory.topArtists(12);
        if (!artists.isEmpty()) {
            root.addView(header("Top artists", null));
            LinearLayout row = new LinearLayout(c);
            for (final String[] ar : artists) {
                row.addView(musicTile(host.musicPic(null, ar[0], true, Ui.dp(c, 108)), ar[0], ar[1] + ("1".equals(ar[1]) ? " play" : " plays"), true, new Runnable() {
                    @Override public void run() { host.playFromSearch(ar[2], null, ar[0], true); }
                }), tileLp());
            }
            root.addView(hscroll(row));
        }
    }

    private LinearLayout.LayoutParams tileLp() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Ui.dp(c, 108), -2);
        lp.rightMargin = Ui.dp(c, 10);
        return lp;
    }

    private View hscroll(View row) {
        HorizontalScrollView hs = new HorizontalScrollView(c);
        hs.setHorizontalScrollBarEnabled(false);
        hs.setOverScrollMode(View.OVER_SCROLL_NEVER);
        hs.addView(row);
        return hs;
    }

    /** A square cover (or round artist photo) with two lines under it, like the TV show tiles. */
    private View musicTile(View pic, String title, String sub, boolean round, final Runnable tap) {
        LinearLayout t = new LinearLayout(c);
        t.setOrientation(LinearLayout.VERTICAL);
        if (!round) clip(pic, Ui.dp(c, 14));
        t.addView(pic, new LinearLayout.LayoutParams(Ui.dp(c, 108), Ui.dp(c, 108)));
        TextView name = line(title, 13, Ui.feedFg(c), true);
        name.setPadding(Ui.dp(c, 2), Ui.dp(c, 6), Ui.dp(c, 2), 0);
        if (round) name.setGravity(Gravity.CENTER_HORIZONTAL);
        t.addView(name, new LinearLayout.LayoutParams(-1, -2));
        TextView s = line(sub, 11, Ui.alpha(Ui.feedFg(c), 0xAA), false);
        s.setPadding(Ui.dp(c, 2), 0, Ui.dp(c, 2), 0);
        if (round) s.setGravity(Gravity.CENTER_HORIZONTAL);
        t.addView(s, new LinearLayout.LayoutParams(-1, -2));
        t.setBackground(Ui.pressable(c, 0x00000000, Ui.dp(c, 14)));
        t.setContentDescription(title);
        t.setOnClickListener(onTap(tap));
        return t;
    }

    private View control(int res, String desc, final Runnable r) {
        ImageView b = Ui.iconButton(c, res, pal.text, new View.OnClickListener() {
            @Override public void onClick(View v) {
                try { r.run(); } catch (RuntimeException e) { CrashLog.quiet(e); Ui.toast(c, "Mosaic didn't answer"); }
                App.MAIN.postDelayed(sessionsChanged, 600);
            }
        });
        b.setContentDescription(desc);
        b.setTooltipText(desc);
        b.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(c, 40), Ui.dp(c, 40)));
        return b;
    }

    // ------------------------------------------------------------------ TV shows and movies

    private void fillLibrary(LinearLayout box, List<Item> items, int gen) {
        List<Item> shows = new ArrayList<>(), movies = new ArrayList<>();
        for (Item it : items) ("tv".equals(it.kind) ? shows : movies).add(it);
        if (shows.isEmpty() && movies.isEmpty()) {
            box.addView(header("TV shows and movies", null));
            box.addView(note("No TV shows or movies in Mosaic yet. Put them in Mosaic's TV Shows and Movies folders."));
            return;
        }
        if (!shows.isEmpty()) {
            box.addView(header("TV shows", String.valueOf(shows.size())));
            HorizontalScrollView hs = new HorizontalScrollView(c);
            hs.setHorizontalScrollBarEnabled(false);
            hs.setOverScrollMode(View.OVER_SCROLL_NEVER);
            LinearLayout row = new LinearLayout(c);
            for (Item it : shows) {
                View t = tile(it, gen, Ui.dp(c, 108));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Ui.dp(c, 108), -2);
                lp.rightMargin = Ui.dp(c, 10);
                row.addView(t, lp);
            }
            hs.addView(row);
            box.addView(hs);
        }
        if (!movies.isEmpty()) {
            box.addView(header("Movies", String.valueOf(movies.size())));
            LinearLayout row = null;
            for (int i = 0; i < movies.size(); i++) {
                if (i % 3 == 0) {
                    row = new LinearLayout(c);
                    LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(-1, -2);
                    rl.bottomMargin = Ui.dp(c, 10);
                    box.addView(row, rl);
                }
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
                lp.rightMargin = i % 3 == 2 ? 0 : Ui.dp(c, 10);
                row.addView(tile(movies.get(i), gen, 0), lp);
            }
            if (movies.size() % 3 != 0) for (int k = movies.size() % 3; k < 3; k++) row.addView(new View(c), new LinearLayout.LayoutParams(0, 1, 1));
        }
    }

    /** A poster (2:3) with the name and a short line under it. */
    private View tile(final Item it, int gen, int width) {
        LinearLayout t = new LinearLayout(c);
        t.setOrientation(LinearLayout.VERTICAL);
        final ImageView poster = new PosterView(c);
        poster.setScaleType(ImageView.ScaleType.CENTER_CROP);
        poster.setBackground(Ui.round(pal.surfaceAlt, Ui.dp(c, 14)));
        clip(poster, Ui.dp(c, 14));
        t.addView(poster, new LinearLayout.LayoutParams(-1, -2));
        TextView name = line(it.title, 13, Ui.feedFg(c), true);
        name.setPadding(Ui.dp(c, 2), Ui.dp(c, 6), Ui.dp(c, 2), 0);
        t.addView(name);
        String sub = "tv".equals(it.kind)
                ? (it.seasons > 1 ? it.seasons + " seasons · " : "") + it.episodes + (it.episodes == 1 ? " episode" : " episodes")
                : (it.year > 0 ? String.valueOf(it.year) : "Movie");
        TextView s = line(sub, 11, Ui.alpha(Ui.feedFg(c), 0xAA), false);
        s.setPadding(Ui.dp(c, 2), 0, Ui.dp(c, 2), 0);
        t.addView(s);
        t.setBackground(Ui.pressable(c, 0x00000000, Ui.dp(c, 14)));
        t.setContentDescription(it.title);
        t.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if ("tv".equals(it.kind)) open("openShow", it.key); else open("openVideo", it.id);
            }
        });
        if (!"tv".equals(it.kind)) t.setOnLongClickListener(new View.OnLongClickListener() {
            @Override public boolean onLongClick(View v) { open("playVideo", it.id); return true; }
        });
        final String key = it.kind + ":" + it.key;
        Bitmap b = PICS.get(key);
        if (b != null) poster.setImageBitmap(b);
        else loadPoster(poster, key, it, gen);
        return t;
    }

    private void loadPoster(final ImageView iv, final String key, final Item it, final int gen) {
        LOADER.execute(new Runnable() {
            @Override public void run() {
                if (gen != generation) return; // the tab was left or rebuilt: skip what's no longer shown
                Uri q = POSTER.buildUpon().appendQueryParameter("tv".equals(it.kind) ? "show" : "movie", it.key).build();
                String art = null;
                try (Cursor cur = c.getContentResolver().query(q, null, null, null, null)) {
                    if (cur != null && cur.moveToFirst()) art = cur.getString(0);
                } catch (RuntimeException e) {
                    CrashLog.quiet(e);
                }
                final Bitmap b = art != null ? decode(art, Ui.dp(c, 120)) : null;
                if (b == null) return;
                PICS.put(key, b);
                App.MAIN.post(new Runnable() { @Override public void run() { if (gen == generation) iv.setImageBitmap(b); } });
            }
        });
    }

    /** Opens Mosaic, optionally on a page ("openShow", "openVideo", "playVideo", "openPlaying"). */
    private void open(String extra, Object value) {
        Intent i = new Intent(Intent.ACTION_MAIN).setClassName(PKG, "com.grove.music.MainActivity");
        if (extra != null) {
            if (value instanceof Long) i.putExtra(extra, (long) (Long) value);
            else if (value instanceof Boolean) i.putExtra(extra, (boolean) (Boolean) value);
            else i.putExtra(extra, String.valueOf(value));
        }
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            c.startActivity(i);
        } catch (RuntimeException e) {
            CrashLog.quiet(e);
            Intent l = c.getPackageManager().getLaunchIntentForPackage(PKG);
            if (l != null) c.startActivity(l.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            else Ui.toast(c, "Mosaic isn't installed");
        }
    }

    // ------------------------------------------------------------------ reading Mosaic

    /** Rows from Mosaic's provider, or null with the reason in err[0]. */
    private List<Item> query(Uri u, String[] err) {
        if (!available(c)) { err[0] = "Mosaic isn't installed"; return null; }
        List<Item> out = new ArrayList<>();
        try (Cursor cur = c.getContentResolver().query(u, null, null, null, null)) {
            if (cur == null) { err[0] = "no answer"; return null; }
            if (cur.getColumnIndex("kind") < 0) { err[0] = OLD; return null; } // a Mosaic from before the Media tab
            while (cur.moveToNext()) {
                Item it = new Item();
                it.kind = str(cur, "kind");
                it.title = str(cur, "title");
                it.id = num(cur, "id");
                if (u == NOW) {
                    it.sub = str(cur, "subtitle");
                    it.art = str(cur, "art");
                    it.playing = (int) num(cur, "playing");
                } else {
                    it.year = (int) num(cur, "year");
                    it.episodes = (int) num(cur, "episodes");
                    it.seasons = (int) num(cur, "seasons");
                    it.key = str(cur, "key");
                }
                if (it.title == null) it.title = "";
                out.add(it);
            }
        } catch (RuntimeException e) {
            err[0] = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
            CrashLog.quiet(e);
            return null;
        }
        return out;
    }

    private static String str(Cursor cur, String col) { int i = cur.getColumnIndex(col); return i < 0 || cur.isNull(i) ? null : cur.getString(i); }
    private static long num(Cursor cur, String col) { int i = cur.getColumnIndex(col); return i < 0 || cur.isNull(i) ? 0 : cur.getLong(i); }

    /** Album cover or video frame for "now playing", into the cache (off the main thread). */
    private void pic(String uri) {
        if (uri == null || PICS.get(uri) != null) return;
        Bitmap b = decode(uri, Ui.dp(c, 104));
        if (b != null) PICS.put(uri, b);
    }

    private Bitmap decode(String uri, int want) {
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

    // ------------------------------------------------------------------ small pieces

    private LinearLayout header(String title, String count) {
        LinearLayout h = new LinearLayout(c);
        h.setGravity(Gravity.CENTER_VERTICAL);
        h.setPadding(Ui.dp(c, 4), Ui.dp(c, 14), Ui.dp(c, 4), Ui.dp(c, 8));
        TextView t = Ui.text(c, title, 17, Ui.feedFg(c));
        t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        h.addView(t);
        if (count != null) {
            TextView n = Ui.text(c, "  " + count, 14, Ui.alpha(Ui.feedFg(c), 0x99));
            h.addView(n);
        }
        return h;
    }

    private TextView note(String s) {
        TextView t = Ui.text(c, s, 14, pal.subtext);
        t.setBackground(Ui.layer(c, surf, 22));
        int p = Ui.dp(c, 14);
        t.setPadding(p, p, p, p);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = Ui.dp(c, 8);
        t.setLayoutParams(lp);
        return t;
    }

    private TextView line(String s, float sp, int color, boolean bold) {
        TextView t = Ui.text(c, s == null ? "" : s, sp, color);
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        if (bold) t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return t;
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

    /** A picture one and a half times as tall as it is wide (a movie poster). */
    private static final class PosterView extends ImageView {
        PosterView(Context c) { super(c); }
        @Override protected void onMeasure(int w, int h) {
            int pw = MeasureSpec.getSize(w);
            super.onMeasure(w, MeasureSpec.makeMeasureSpec(pw * 3 / 2, MeasureSpec.EXACTLY));
        }
    }

    private static View.OnClickListener onTap(final Runnable r) {
        return new View.OnClickListener() { @Override public void onClick(View v) { r.run(); } };
    }

    private static void clip(View v, final int r) {
        v.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View view, Outline o) { o.setRoundRect(0, 0, view.getWidth(), view.getHeight(), r); }
        });
        v.setClipToOutline(true);
    }
}
