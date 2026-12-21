/*
 * Copyright 2026 The Canopy Launcher authors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package org.canopy.launcher;

import android.app.Activity;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;
import java.util.List;

/**
 * Looks: pick how the home screen is drawn (Classic or one of the 20 looks) and keep homepacks —
 * whole looks you can save, share, import and apply, like Buzz Launcher.
 */
public class LooksActivity extends Activity {
    private static final int REQ_IMPORT = 1, REQ_EXPORT = 2;
    private Ui.Palette pal;
    private LinearLayout list;
    private File exporting;

    @Override protected void onCreate(Bundle b) {
        setTheme(Ui.night(this) ? R.style.Theme_Canopy_SettingsDark : R.style.Theme_Canopy_Settings);
        super.onCreate(b);
        pal = Ui.palette(this);
        getWindow().setStatusBarColor(0xFF000000 | pal.bg);
        getWindow().setNavigationBarColor(0xFF000000 | pal.bg);
        final ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(0xFF000000 | pal.bg);
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(Ui.dp(this, 16), Ui.dp(this, 8), Ui.dp(this, 16), Ui.dp(this, 32));
        sv.addView(list);
        sv.setOnApplyWindowInsetsListener(padForBars());
        setContentView(sv);
        build();
    }

    private void build() {
        list.removeAllViews();
        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.addView(Ui.iconButton(this, R.drawable.ic_back, pal.text, new View.OnClickListener() { @Override public void onClick(View v) { finish(); } }),
                new LinearLayout.LayoutParams(Ui.dp(this, 48), Ui.dp(this, 48)));
        bar.addView(Ui.text(this, "Looks", 28, pal.text));
        list.addView(bar);

        header("Homepacks");
        LinearLayout acts = new LinearLayout(this);
        acts.addView(button("Save my look", new Runnable() { @Override public void run() { askSave(); } }), new LinearLayout.LayoutParams(0, -2, 1));
        View gap = new View(this);
        acts.addView(gap, new LinearLayout.LayoutParams(Ui.dp(this, 10), 1));
        acts.addView(button("Import a homepack", new Runnable() {
            @Override public void run() {
                startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), REQ_IMPORT);
            }
        }), new LinearLayout.LayoutParams(0, -2, 1));
        list.addView(acts);
        List<Homepacks.Pack> packs = Homepacks.list(this);
        if (packs.isEmpty()) {
            TextView none = Ui.text(this, "Save the look you have now — style, colours, icons, grid and wallpaper — to come back to it, or share it with a friend as a .canopylook file.", 13, pal.subtext);
            none.setPadding(Ui.dp(this, 4), Ui.dp(this, 10), Ui.dp(this, 4), 0);
            list.addView(none);
        }
        for (final Homepacks.Pack p : packs) list.addView(packRow(p));

        header("Looks (" + Looks.all().size() + ")");
        TextView hint = Ui.text(this, "Each look changes the home screen layout, colours and font, and the feed, app drawer and settings follow it.", 13, pal.subtext);
        hint.setPadding(Ui.dp(this, 4), 0, Ui.dp(this, 4), Ui.dp(this, 6));
        list.addView(hint);
        Looks.Look curLook = Looks.current(this);
        if (family == null) family = "Classic".equals(curLook.family) ? "Originals" : curLook.family;
        // family chips: Originals, then each colour theme
        android.widget.HorizontalScrollView hs = new android.widget.HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout chips = new LinearLayout(this);
        List<String> fams = new java.util.ArrayList<>();
        for (Looks.Look l : Looks.all()) if (!"Classic".equals(l.family) && !fams.contains(l.family)) fams.add(l.family);
        for (final String fam : fams) {
            boolean on = fam.equals(family);
            TextView ch = Ui.text(this, fam, 14, on ? pal.onAccent : pal.text);
            ch.setBackground(Ui.round(on ? pal.accent : pal.surface, Ui.dp(this, 18)));
            ch.setPadding(Ui.dp(this, 14), Ui.dp(this, 8), Ui.dp(this, 14), Ui.dp(this, 8));
            ch.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { family = fam; build(); } });
            LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(-2, -2);
            cl.rightMargin = Ui.dp(this, 8);
            chips.addView(ch, cl);
        }
        hs.addView(chips);
        list.addView(hs, new LinearLayout.LayoutParams(-1, -2));
        List<Looks.Look> shown = new java.util.ArrayList<>();
        shown.add(Looks.get("classic"));
        for (Looks.Look l : Looks.all()) if (family.equals(l.family)) shown.add(l);
        String cur = curLook.key;
        LinearLayout row = null;
        int w = getResources().getDisplayMetrics().widthPixels, h = getResources().getDisplayMetrics().heightPixels;
        for (int i = 0; i < shown.size(); i++) {
            if (i % 2 == 0) {
                row = new LinearLayout(this);
                LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(-1, -2);
                rl.topMargin = Ui.dp(this, 12);
                list.addView(row, rl);
            }
            Looks.Look l = shown.get(i);
            row.addView(styleCard(l.key, l.name, l.key.equals(cur), w, h), cardLp(i % 2 == 0));
        }
        if (shown.size() % 2 == 1 && row != null) row.addView(new View(this), cardLp(false));
    }

    private String family;

    private LinearLayout.LayoutParams cardLp(boolean left) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
        if (left) lp.rightMargin = Ui.dp(this, 12);
        return lp;
    }

    /** A live, scaled-down copy of a style, with its name; tap to use it. */
    private View styleCard(final String key, String name, boolean current, int w, int h) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        final float f = (getResources().getDisplayMetrics().widthPixels - Ui.dp(this, 44)) / 2f / w;
        FrameLayout clip = new FrameLayout(this);
        clip.setBackground(Ui.round(0xFF2B2B33, Ui.dp(this, 18)));
        clip.setClipToOutline(true);
        View preview;
        if ("classic".equals(key)) {
            TextView t = Ui.text(this, "Your pages of icons and widgets", 14, 0xFFFFFFFF);
            t.setGravity(Gravity.CENTER);
            t.setPadding(Ui.dp(this, 16), 0, Ui.dp(this, 16), 0);
            clip.addView(t, new FrameLayout.LayoutParams(-1, Math.round(h * f), Gravity.CENTER));
        } else {
            preview = new StyleHome(this, null, key, w);
            if (StyleHome.background(key) == 0) clip.setBackground(new android.graphics.drawable.GradientDrawable(
                    android.graphics.drawable.GradientDrawable.Orientation.TL_BR, new int[]{0xFF2B5876, 0xFF4E4376}));
            FrameLayout.LayoutParams pl = new FrameLayout.LayoutParams(w, h);
            preview.setPivotX(0);
            preview.setPivotY(0);
            preview.setScaleX(f);
            preview.setScaleY(f);
            clip.addView(preview, pl);
            clip.setClipChildren(true);
        }
        c.addView(clip, new LinearLayout.LayoutParams(-1, Math.round(h * f)));
        TextView n = Ui.text(this, (current ? "✓ " : "") + name, 14, current ? pal.accent : pal.text);
        n.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        n.setPadding(Ui.dp(this, 4), Ui.dp(this, 8), Ui.dp(this, 4), 0);
        c.addView(n);
        c.setContentDescription(name);
        c.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                android.content.SharedPreferences.Editor ed = Prefs.sp(LooksActivity.this).edit().putString("home_style", key);
                if ("magazine".equals(key)) ed.putString("transition", "flipup").putString("open_anim", "blinds"); // pages flip like a magazine
                ed.apply();
                Ui.toast(LooksActivity.this, "classic".equals(key) ? "Back to your icons and widgets" : "Look applied — your icons and widgets are kept for Classic");
                recreate();
            }
        });
        return c;
    }

    private View packRow(final Homepacks.Pack p) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.VERTICAL);
        r.setBackground(Ui.surface(this, pal.surface, Ui.dp(this, 20)));
        int pad = Ui.dp(this, 16);
        r.setPadding(pad, Ui.dp(this, 14), pad, Ui.dp(this, 10));
        r.addView(Ui.text(this, p.name, 17, pal.text));
        String what = Looks.get(p.style).name + (p.wallpaper ? " · wallpaper" : "") + (p.layout ? " · layout" : "");
        r.addView(Ui.text(this, what, 13, pal.subtext));
        LinearLayout b = new LinearLayout(this);
        b.setGravity(Gravity.END);
        b.addView(link("Apply", new Runnable() { @Override public void run() { askApply(p); } }));
        b.addView(link("Share", new Runnable() { @Override public void run() { share(p.file); } }));
        b.addView(link("Save file", new Runnable() {
            @Override public void run() {
                exporting = p.file;
                startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/zip")
                        .putExtra(Intent.EXTRA_TITLE, p.name.replaceAll("[^A-Za-z0-9 _-]", "") + ".canopylook"), REQ_EXPORT);
            }
        }));
        b.addView(link("Delete", new Runnable() {
            @Override public void run() {
                Ui.dialog(LooksActivity.this).setTitle("Delete “" + p.name + "”?").setPositiveButton("Delete", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) { CrashLog.fileStep(p.file.delete(), "delete look"); build(); }
                }).setNegativeButton("Cancel", null).show();
            }
        }));
        r.addView(b);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = Ui.dp(this, 10);
        r.setLayoutParams(lp);
        return r;
    }

    private void askSave() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int p = Ui.dp(this, 20);
        box.setPadding(p, Ui.dp(this, 8), p, 0);
        final EditText name = new EditText(this);
        Ui.tintField(this, name);
        name.setHint("Name, e.g. Night neon");
        name.setSingleLine(true);
        box.addView(name);
        final CheckBox layout = new CheckBox(this);
        layout.setText("Include my home screen icons");
        box.addView(layout);
        Ui.dialog(this).setTitle("Save my look").setView(box).setPositiveButton("Save", new DialogInterface.OnClickListener() {
            @Override public void onClick(DialogInterface d, int w) {
                final String n = name.getText().toString().trim().isEmpty() ? "My look" : name.getText().toString().trim();
                final boolean withLayout = layout.isChecked();
                Ui.toast(LooksActivity.this, "Saving…");
                App.IO.execute(new Runnable() {
                    @Override public void run() {
                        String msg;
                        try { Homepacks.save(LooksActivity.this, n, withLayout); msg = "Saved “" + n + "”"; }
                        catch (java.io.IOException | org.json.JSONException | RuntimeException e) { CrashLog.quiet(e); msg = "Couldn't save: " + e.getMessage(); }
                        final String m = msg;
                        runOnUiThread(new Runnable() { @Override public void run() { Ui.toast(LooksActivity.this, m); build(); } });
                    }
                });
            }
        }).setNegativeButton("Cancel", null).show();
    }

    private void askApply(final Homepacks.Pack p) {
        final String[] items = p.wallpaper && p.layout ? new String[]{"Style & colours", "Wallpaper", "Home screen icons (replaces yours)"}
                : p.wallpaper ? new String[]{"Style & colours", "Wallpaper"} : p.layout ? new String[]{"Style & colours", "Home screen icons (replaces yours)"} : new String[]{"Style & colours"};
        final boolean[] on = new boolean[items.length];
        for (int i = 0; i < items.length; i++) on[i] = !items[i].startsWith("Home screen");
        Ui.dialog(this).setTitle("Apply “" + p.name + "”").setMultiChoiceItems(items, on, toggles(on)).setPositiveButton("Apply", new DialogInterface.OnClickListener() {
            @Override public void onClick(DialogInterface d, int w) {
                boolean look = false, wall = false, layout = false;
                for (int i = 0; i < items.length; i++) {
                    if (!on[i]) continue;
                    if (items[i].startsWith("Style")) look = true; else if (items[i].startsWith("Wallpaper")) wall = true; else layout = true;
                }
                final boolean fl = look, fw = wall, fy = layout;
                Ui.toast(LooksActivity.this, "Applying…");
                App.IO.execute(new Runnable() {
                    @Override public void run() {
                        String msg;
                        try { msg = Homepacks.apply(LooksActivity.this, p.file, fl, fw, fy); }
                        catch (java.io.IOException | org.json.JSONException | RuntimeException e) { CrashLog.quiet(e); msg = "Couldn't apply: " + e.getMessage(); }
                        final String m = msg;
                        runOnUiThread(new Runnable() { @Override public void run() { Ui.toast(LooksActivity.this, m); build(); } });
                    }
                });
            }
        }).setNegativeButton("Cancel", null).show();
    }

    private void share(File f) {
        Uri u = Uri.parse("content://" + LookFiles.AUTHORITY + "/" + f.getName());
        Intent s = new Intent(Intent.ACTION_SEND).setType("application/zip").putExtra(Intent.EXTRA_STREAM, u)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        s.setClipData(android.content.ClipData.newRawUri("look", u));
        try { startActivity(Intent.createChooser(s, "Share look")); }
        catch (RuntimeException e) { CrashLog.quiet(e); Ui.toast(this, "No app to share with"); }
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (res != RESULT_OK || data == null || data.getData() == null) return;
        final Uri u = data.getData();
        if (req == REQ_IMPORT) {
            App.IO.execute(new Runnable() {
                @Override public void run() {
                    String msg;
                    try (java.io.InputStream in = getContentResolver().openInputStream(u)) {
                        if (in == null) throw new java.io.IOException("couldn't open the file");
                        Homepacks.importFrom(LooksActivity.this, in);
                        msg = "Look added — tap Apply to use it";
                    } catch (java.io.IOException | org.json.JSONException | RuntimeException e) { CrashLog.quiet(e); msg = "Not a Canopy look: " + e.getMessage(); }
                    final String m = msg;
                    runOnUiThread(new Runnable() { @Override public void run() { Ui.toast(LooksActivity.this, m); build(); } });
                }
            });
        } else if (req == REQ_EXPORT && exporting != null) {
            final File f = exporting;
            App.IO.execute(new Runnable() {
                @Override public void run() {
                    String msg = "Saved";
                    try (java.io.OutputStream out = getContentResolver().openOutputStream(u)) {
                        if (out == null) throw new java.io.IOException("couldn't write the file");
                        Homepacks.copy(f, out);
                    } catch (java.io.IOException | RuntimeException e) { CrashLog.quiet(e); msg = "Couldn't save: " + e.getMessage(); }
                    final String m = msg;
                    runOnUiThread(new Runnable() { @Override public void run() { Ui.toast(LooksActivity.this, m); } });
                }
            });
        }
    }

    private void header(String t) {
        TextView h = Ui.text(this, t, 14, pal.accent);
        h.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        h.setPadding(Ui.dp(this, 4), Ui.dp(this, 24), 0, Ui.dp(this, 8));
        list.addView(h);
    }

    private TextView button(String label, final Runnable r) {
        TextView b = Ui.button(this, label, Ui.alpha(pal.accent, 0x33), pal.text);
        b.setGravity(Gravity.CENTER);
        b.setOnClickListener(runs(r));
        return b;
    }

    private TextView link(String label, final Runnable r) {
        TextView t = Ui.text(this, label, 14, pal.accent);
        t.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 4), Ui.dp(this, 6));
        t.setOnClickListener(runs(r));
        return t;
    }

    // listeners made in static methods, so they hold no reference to the screen
    private static View.OnApplyWindowInsetsListener padForBars() {
        return new View.OnApplyWindowInsetsListener() {
            @Override public WindowInsets onApplyWindowInsets(View v, WindowInsets in) {
                android.graphics.Insets s = in.getInsets(WindowInsets.Type.systemBars());
                v.setPadding(s.left, s.top, s.right, s.bottom);
                return WindowInsets.CONSUMED;
            }
        };
    }
    private static DialogInterface.OnMultiChoiceClickListener toggles(final boolean[] on) {
        return new DialogInterface.OnMultiChoiceClickListener() { @Override public void onClick(DialogInterface d, int w, boolean c) { on[w] = c; } };
    }
    private static View.OnClickListener runs(final Runnable r) {
        return new View.OnClickListener() { @Override public void onClick(View v) { r.run(); } };
    }
}
