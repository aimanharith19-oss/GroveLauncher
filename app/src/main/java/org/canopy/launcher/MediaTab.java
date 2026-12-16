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
    private final Ui.Palette pal;
    private final int surf;
    private final LinearLayout root, nowBox;
    private final ScrollView scroll;
    private int generation;
    private boolean shown;

    private final Runnable sessionsChanged = new Runnable() { @Override public void run() { if (shown) loadNow(); } };

    MediaTab(Context c, Ui.Palette pal, int surf) {
        this.c = c;
        this.pal = pal;
        this.surf = surf;
        scroll = new ScrollView(c);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setClipToPadding(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        root = new LinearLayout(c);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(Ui.dp(c, 12), Ui.dp(c, 4), Ui.dp(c, 12), Ui.dp(c, 24));
        scroll.addView(root);
        nowBox = new LinearLayout(c);
        nowBox.setOrientation(LinearLayout.VERTICAL);
    }

    View view() { return scroll; }

    static boolean available(Context c) { return Ui.groveProvider(c, NOW.getAuthority(), PKG); }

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
        if (!available(c)) {
            root.addView(note("Mosaic isn't installed. Install it to see what's playing and your TV shows and movies here."));
            return;
        }
        root.addView(header("Now playing", null));
        root.addView(nowBox);
        loadNow();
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
                        if (items == null) { libBox.addView(note("Couldn't read Mosaic's library (" + err[0] + "). Open Mosaic once, then come back.")); return; }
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
        App.IO.execute(new Runnable() {
            @Override public void run() {
                final String[] err = {null};
                final List<Item> items = query(NOW, err);
                if (items != null) for (Item it : items) pic(it.art);
                App.MAIN.post(new Runnable() { @Override public void run() { if (gen == generation) fillNow(items, err[0]); } });
            }
        });
    }

    private void fillNow(List<Item> items, String err) {
        nowBox.removeAllViews();
        if (items == null) { nowBox.addView(note("Couldn't ask Mosaic what's playing (" + err + ").")); return; }
        if (items.isEmpty()) {
            nowBox.addView(note("Nothing is playing in Mosaic right now."));
            return;
        }
        for (Item it : items) nowBox.addView(nowCard(it));
    }

    private View nowCard(final Item it) {
        final boolean video = "video".equals(it.kind);
        LinearLayout card = new LinearLayout(c);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setBackground(Ui.layer(c, surf, 22));
        int p = Ui.dp(c, 10);
        card.setPadding(p, p, Ui.dp(c, 4), p);
        ImageView art = new ImageView(c);
        art.setScaleType(ImageView.ScaleType.CENTER_CROP);
        clip(art, Ui.dp(c, 12));
        art.setBackground(Ui.round(pal.surfaceAlt, Ui.dp(c, 12)));
        Bitmap b = PICS.get(String.valueOf(it.art));
        if (b != null) art.setImageBitmap(b);
        else { art.setImageDrawable(Ui.tinted(c, video ? R.drawable.ic_play : R.drawable.ic_music, pal.subtext)); art.setScaleType(ImageView.ScaleType.CENTER_INSIDE); }
        card.addView(art, new LinearLayout.LayoutParams(Ui.dp(c, video ? 104 : 64), Ui.dp(c, video ? 58 : 64)));
        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(Ui.dp(c, 12), 0, Ui.dp(c, 4), 0);
        TextView kind = Ui.text(c, video ? "Video" : "Music", 11, pal.accent);
        kind.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        col.addView(kind);
        col.addView(line(it.title, 15, pal.text, true));
        if (it.sub != null && !it.sub.isEmpty()) col.addView(line(it.sub, 13, pal.subtext, false));
        card.addView(col, new LinearLayout.LayoutParams(0, -2, 1));
        final MediaController mc = MusicHistory.mosaicPlayer(it.title);
        if (mc != null) {
            if (!video) card.addView(control(R.drawable.ic_skip_prev, "Previous", new Transport(mc, Transport.PREV, false)));
            boolean playing = MusicHistory.isPlaying(mc) || (it.playing == 1 && !video);
            card.addView(control(playing ? R.drawable.ic_pause : R.drawable.ic_play, playing ? "Pause" : "Play", new Transport(mc, Transport.PLAY_PAUSE, playing)));
            card.addView(control(R.drawable.ic_skip_next, "Next", new Transport(mc, Transport.NEXT, false)));
        }
        card.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { if (video) open(null, null); else open("openPlaying", Boolean.TRUE); }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = Ui.dp(c, 8);
        card.setLayoutParams(lp);
        return card;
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

    private View header(String title, String count) {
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

    private static void clip(View v, final int r) {
        v.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View view, Outline o) { o.setRoundRect(0, 0, view.getWidth(), view.getHeight(), r); }
        });
        v.setClipToOutline(true);
    }
}
