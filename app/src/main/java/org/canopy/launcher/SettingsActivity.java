/*
 * Copyright 2026 The Canopy Launcher authors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package org.canopy.launcher;

import android.app.Activity;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;

import org.json.JSONObject;

import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Nova-style settings, built in code. */
public class SettingsActivity extends Activity {
    private static final int REQ_EXPORT = 1, REQ_IMPORT = 2;

    private Ui.Palette pal;
    private LinearLayout list;
    private SharedPreferences sp;

    @Override protected void onCreate(Bundle b) {
        setTheme(Ui.night(this) ? R.style.Theme_Canopy_SettingsDark : R.style.Theme_Canopy_Settings);
        super.onCreate(b); Ui.keepBack(this);
        pal = Ui.palette(this);
        sp = Prefs.sp(this);
        // Opened by the installer's "Open" button: go to the home screen instead of settings.
        if (b == null && openedByInstaller()) {
            startActivity(new Intent(this, LauncherActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            finish();
            return;
        }
        // Like the feed: the wallpaper shows through, blurred and tinted.
        boolean blur = false;
        if (false) {
            try {
                if (getWindowManager().isCrossWindowBlurEnabled()) { getWindow().setBackgroundBlurRadius(Ui.dp(this, 40)); blur = true; }
            } catch (Throwable ignored) { CrashLog.quiet(ignored); }
        }
        android.view.Window win = getWindow();
        win.addFlags(android.view.WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
        win.setStatusBarColor(0x00000000);
        win.setNavigationBarColor(0x00000000);
        // Full screen: the page reaches from under the status bar (notification area) down under the navigation bar.
        int ui = View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION;
        if (!pal.night) ui |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        win.getDecorView().setSystemUiVisibility(ui);
        if (android.os.Build.VERSION.SDK_INT >= 29) { win.setNavigationBarContrastEnforced(false); win.setStatusBarContrastEnforced(false); }
        if (android.os.Build.VERSION.SDK_INT >= 28) {
            android.view.WindowManager.LayoutParams wl = win.getAttributes();
            wl.layoutInDisplayCutoutMode = android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            win.setAttributes(wl);
        }

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        // in split screen there's no wallpaper behind the window: solid, so the page never looks like an empty dark half
        root.setBackgroundColor(0xFF000000 | pal.bg); // Material You: a solid tonal background
        if (isInMultiWindowMode()) getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0xFF000000 | pal.bg));

        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 16), Ui.dp(this, 4));
        bar.addView(Ui.iconButton(this, R.drawable.ic_back, pal.text, new View.OnClickListener() {
            @Override public void onClick(View v) { onBackPressed(); }
        }), new LinearLayout.LayoutParams(Ui.dp(this, 48), Ui.dp(this, 48)));
        titleView = Ui.text(this, "Settings", 28, pal.text);
        titleView.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        titleView.setSingleLine(true);
        titleView.setEllipsize(TextUtils.TruncateAt.END);
        bar.addView(titleView);
        root.addView(bar);

        searchField = new EditText(this);

        Ui.tintField(this, searchField);
        searchField.setHint("Search settings");
        Ui.styleField(this, searchField, pal);
        searchField.setTextColor(pal.text);
        searchField.setTextAppearance(android.R.style.TextAppearance_Material_Subhead);
        searchField.setTextColor(pal.text);
        searchField.setHintTextColor(pal.subtext);
        searchField.setHighlightColor(Ui.alpha(pal.accent, 0x55));
        searchField.setCompoundDrawablesRelativeWithIntrinsicBounds(Ui.tinted(this, R.drawable.ic_search, pal.subtext), null, null, null);
        searchField.setCompoundDrawablePadding(Ui.dp(this, 10));
        LinearLayout.LayoutParams sflp = new LinearLayout.LayoutParams(-1, Ui.dp(this, 44));
        sflp.setMargins(Ui.dp(this, 16), Ui.dp(this, 2), Ui.dp(this, 16), Ui.dp(this, 8));
        root.addView(searchField, sflp);
        searchField.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(android.text.Editable s) { query = s.toString().trim(); build(); }
        });

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(Ui.dp(this, 12), 0, Ui.dp(this, 12), Ui.dp(this, 32));
        scroll.addView(list);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        scroll.setClipToPadding(false);
        final ScrollView fScroll = scroll;
        root.setOnApplyWindowInsetsListener(detached1(fScroll));
        setContentView(root);
        build();
    }

    // Nova-style navigation: a main page of categories, each opening its own page.
    private String page;
    private String query = "";
    private TextView titleView;
    private EditText searchField;
    private final List<Object[]> sections = new java.util.ArrayList<>();

    private static final String[][] CATEGORIES = {
            {"Home screen", "Grid, icons, labels, dock, search bar", "home"},
            {"App drawer", "Grid, tabs, folders, hidden apps", "apps"},
            {"Feed", "Background, cards, web tabs", "feed"},
            {"Appearance", "Looks, homepacks, theme, icons, animations", "palette"},
            {"Gestures", "Swipes, pinch, double tap", "gesture"},
            {"Search", "Engine and what search finds", "search"},
            {"Notifications", "Badges and history", "bell"},
            {"System", "Backup, app lock, battery, about", "backup"},
    };

    private int iconFor(String key) {
        switch (key) {
            case "home": return R.drawable.ic_home;
            case "dock": return R.drawable.ic_dock;
            case "apps": return R.drawable.ic_apps;
            case "feed": return R.drawable.ic_feed;
            case "palette": return R.drawable.ic_palette;
            case "motion": return R.drawable.ic_motion;
            case "gesture": return R.drawable.ic_gesture;
            case "bell": return R.drawable.ic_bell;
            case "search": return R.drawable.ic_search;
            case "browser": return R.drawable.ic_network;
            case "shortcut": return R.drawable.ic_shortcut;
            case "hide": return R.drawable.ic_hide;
            case "layers": return R.drawable.ic_layers;
            case "wallpaper": return R.drawable.ic_wallpaper;
            case "widgets": return R.drawable.ic_widgets;
            case "folder": return R.drawable.ic_folder;
            case "resize": return R.drawable.ic_resize;
            case "backup": return R.drawable.ic_refresh;
            default: return R.drawable.ic_lock;
        }
    }

    @Override public void onBackPressed() {
        if (page != null) { page = null; build(); return; }
        if (searchField != null && searchField.length() > 0) { searchField.setText(""); return; }
        super.onBackPressed();
    }

    private static final int[] TILE_COLOURS = {0xFF30D158, 0xFF0A84FF, 0xFF64D2FF, 0xFFFF9F0A, 0xFFFF375F, 0xFFBF5AF2,
            0xFF5E5CE6, 0xFF0A84FF, 0xFF34C759, 0xFFFF453A, 0xFF8E8E93, 0xFFAC8E68};

    /** The main page: the categories as Material You lists (icon, name, description, chevron), in two groups. */
    private void buildMain() {
        int half = (CATEGORIES.length + 1) / 2;
        for (int i = 0; i < CATEGORIES.length; i++) {
            final String name = CATEGORIES[i][0];
            if (i == half) list.addView(new View(this), new LinearLayout.LayoutParams(-1, Ui.dp(this, 8)));
            LinearLayout r = guardCard(iconFor(CATEGORIES[i][2]), name.replace(" (swipe right from home)", ""), CATEGORIES[i][1]);
            r.setTag(name);
            r.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { page = name; showAll = false; build(); }
            });
            list.addView(r);
        }
    }

    /** A settings row: colour icon tile, title, description, chevron. */
    private LinearLayout guardCard(int icon, String title, String sub) {
        LinearLayout r = new LinearLayout(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(Ui.dp(this, 16), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12));
        r.setMinimumHeight(Ui.dp(this, 56));
        // minimal: a plain line icon and the name, nothing else
        android.widget.ImageView b = new android.widget.ImageView(this);
        b.setImageDrawable(Ui.tinted(this, icon, pal.subtext));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(Ui.dp(this, 22), Ui.dp(this, 22));
        blp.rightMargin = Ui.dp(this, 18);
        r.addView(b, blp);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.addView(Ui.text(this, title, 16, pal.text));
        r.addView(col, new LinearLayout.LayoutParams(0, -2, 1));
        r.addView(chevron());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = Ui.dp(this, 4);
        r.setLayoutParams(lp);
        return r;
    }

    private TextView chevron() {
        TextView ch = Ui.text(this, "\u203A", 22, pal.subtext);
        ch.setPadding(Ui.dp(this, 8), 0, Ui.dp(this, 2), Ui.dp(this, 2));
        ch.setTag("chevron");
        return ch;
    }

    /** Keep only the chosen category, or only rows matching the search. */
    private void prune() {
        List<View> keep = new java.util.ArrayList<>();
        String q = query.toLowerCase(java.util.Locale.getDefault());
        for (int i = 0; i < list.getChildCount(); i++) {
            View v = list.getChildAt(i);
            String section = null;
            boolean isHeader = false;
            for (Object[] s : sections) {
                int start = (Integer) s[0];
                if (i >= start) section = (String) s[1];
                if (i == start) isHeader = true;
            }
            if (page != null) {
                if (!isHeader && page.equals(section)) keep.add(v);
            } else {
                Object tag = v.getTag();
                if (!isHeader && tag instanceof String && ((String) tag).toLowerCase(java.util.Locale.getDefault()).contains(q)) keep.add(v);
            }
        }
        list.removeAllViews();
        for (View v : keep) list.addView(v);
        if (keep.isEmpty()) {
            TextView none = Ui.text(this, "No settings match \u201C" + query + "\u201D", 14, pal.subtext);
            none.setPadding(Ui.dp(this, 8), Ui.dp(this, 24), 0, 0);
            list.addView(none);
        }
    }

    /** Minimal groups: neighbouring rows share one plain rounded panel, split by thin lines. */
    private void groupRows() {
        int i = 0;
        while (i < list.getChildCount()) {
            View v = list.getChildAt(i);
            if (!(v.getTag() instanceof String)) { i++; continue; }
            LinearLayout group = new LinearLayout(this);
            group.setOrientation(LinearLayout.VERTICAL);
            group.setBackground(Ui.surface(this, pal.surface, Ui.dp(this, 20)));
            group.setClipToOutline(true);
            LinearLayout.LayoutParams gl = new LinearLayout.LayoutParams(-1, -2);
            gl.topMargin = Ui.dp(this, 8);
            list.addView(group, i, gl);
            int k = i + 1;
            while (k < list.getChildCount() && list.getChildAt(k).getTag() instanceof String) {
                View row = list.getChildAt(k);
                list.removeViewAt(k);
                if (group.getChildCount() > 0) {
                    View d = new View(this);
                    d.setBackgroundColor(pal.divider);
                    LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(-1, Math.max(1, Ui.dp(this, 1) / 2));
                    dl.leftMargin = Ui.dp(this, 18);
                    group.addView(d, dl);
                }
                row.setBackground(Ui.pressable(this, 0x00000000, 0));
                row.setMinimumHeight(Ui.dp(this, 56));
                row.setPadding(Ui.dp(this, 18), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12));
                if (row instanceof LinearLayout && row.hasOnClickListeners()) {
                    LinearLayout r = (LinearLayout) row;
                    View last = r.getChildAt(r.getChildCount() - 1);
                    if (!(last instanceof Switch) && !"chevron".equals(last.getTag())) r.addView(chevron());
                }
                group.addView(row, new LinearLayout.LayoutParams(-1, -2));
            }
            i++;
        }
    }

    /** "Open websites in" (any installed browser) and "Downloads go to" (any downloader app that takes web links). */
    private void browserChoices() {
        android.content.pm.PackageManager pm = getPackageManager();
        List<String> bv = new ArrayList<>(), bl = new ArrayList<>(), dv = new ArrayList<>(), dl = new ArrayList<>();
        bv.add("app"); bl.add("In Canopy's feed (default)");
        bv.add("ask"); bl.add("Ask every time");
        dv.add("system"); dl.add("Android's download manager (default)");
        dv.add("ask"); dl.add("Ask every time");
        try {
            Intent web = new Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com")).addCategory(Intent.CATEGORY_BROWSABLE);
            for (android.content.pm.ResolveInfo ri : pm.queryIntentActivities(web, 0)) {
                String p = ri.activityInfo.packageName;
                if (p.equals(getPackageName()) || bv.contains(p)) continue;
                bv.add(p); bl.add(p.equals(WebHistory.BROWSER_PKG) ? "Grove Browser (Gecko)" : String.valueOf(ri.loadLabel(pm)));
            }
            Intent file = new Intent(Intent.ACTION_VIEW).setDataAndType(Uri.parse("https://example.com/file.bin"), "application/octet-stream");
            for (android.content.pm.ResolveInfo ri : pm.queryIntentActivities(file, 0)) {
                String p = ri.activityInfo.packageName;
                if (p.equals(getPackageName()) || dv.contains(p)) continue;
                dv.add(p); dl.add(String.valueOf(ri.loadLabel(pm)));
            }
            for (String p : new String[]{"com.dv.adm", "com.dv.adm.pay", "idm.internet.download.manager", "idm.internet.download.manager.plus", "org.freedownloadmanager.fdm"}) {
                if (dv.contains(p)) continue;
                try { pm.getPackageInfo(p, 0); dv.add(p); dl.add(String.valueOf(pm.getApplicationLabel(pm.getApplicationInfo(p, 0)))); } catch (android.content.pm.PackageManager.NameNotFoundException | RuntimeException ignored) { CrashLog.quiet(ignored); }
            }
        } catch (RuntimeException ignored) { CrashLog.quiet(ignored); }
        choice("Open websites in", "web_open", bv.toArray(new String[0]), bl.toArray(new String[0]), "app");
        choice("Downloads go to", "web_downloader", dv.toArray(new String[0]), dl.toArray(new String[0]), "system");
    }

    private static String clock(int m) { return String.format(java.util.Locale.US, "%02d:%02d", m / 60, m % 60); }

    private void pickTime(final String key, int def) {
        int v = sp.getInt(key, def);
        new android.app.TimePickerDialog(this, new android.app.TimePickerDialog.OnTimeSetListener() {
            @Override public void onTimeSet(android.widget.TimePicker p, int h, int m) { sp.edit().putInt(key, h * 60 + m).apply(); }
        }, v / 60, v % 60, true).show();
    }

    /** Builds the current page; a failure in one row can never leave the page blank. */
    private void build() {
        list.removeAllViews();
        sections.clear();
        titleView.setText(page == null ? "Settings" : page.replace(" (swipe right from home)", ""));
        searchField.setVisibility(page == null ? View.VISIBLE : View.GONE);
        if (page == null && query.isEmpty()) {
            buildMain();
            groupRows();
            return;
        }
        try {
            buildRows();
            prune();
            groupRows();
        } catch (Throwable t) {
            TextView err = Ui.text(this, "Some settings couldn't be shown: " + t, 14, 0xFFE53935);
            err.setPadding(Ui.dp(this, 8), Ui.dp(this, 16), Ui.dp(this, 8), Ui.dp(this, 16));
            list.addView(err);
        }
    }

    private void addCrashRows() {
        action("Battery use", "Processor time on screen and in the background, and what woke it while you were away", new Runnable() {
            @Override public void run() {
                final String r = BatteryLog.report(SettingsActivity.this);
                Ui.dialog(SettingsActivity.this).setTitle("Battery use").setMessage(r)
                        .setPositiveButton("Share", new android.content.DialogInterface.OnClickListener() {
                            @Override public void onClick(android.content.DialogInterface d, int w) {
                                startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain")
                                        .putExtra(Intent.EXTRA_SUBJECT, "Canopy battery use").putExtra(Intent.EXTRA_TEXT, r), "Share battery use"));
                            }
                        })
                        .setNeutralButton("Start over", new android.content.DialogInterface.OnClickListener() {
                            @Override public void onClick(android.content.DialogInterface d, int w) { BatteryLog.reset(SettingsActivity.this); }
                        })
                        .setNegativeButton("Close", null).show();
            }
        });
        toggle("Record lag", "lag_record", false);
        action("Share lag report", "Turn on Record lag, use the launcher until it stutters, then send this", new Runnable() {
            @Override public void run() {
                LagMonitor.sync(SettingsActivity.this);
                Intent i = new Intent(Intent.ACTION_SEND).setType("text/plain")
                        .putExtra(Intent.EXTRA_SUBJECT, "Canopy lag report")
                        .putExtra(Intent.EXTRA_TEXT, LagMonitor.report(SettingsActivity.this));
                startActivity(Intent.createChooser(i, "Share lag report"));
            }
        });

        String crash = crashCache;
        if (!crashRead) { // read once, off the main thread (a disk read here made Settings open slowly)
            crashRead = true;
            App.IO.execute(new Runnable() {
                @Override public void run() {
                    final String c = CrashLog.read(SettingsActivity.this);
                    if (c != null) runOnUiThread(new Runnable() { @Override public void run() { crashCache = c; build(); } });
                }
            });
        }
        if (crash != null) {
            final String report = crash;
            action("Copy crash report", "Tap to copy it, then send it to the developer", new Runnable() {
                @Override public void run() {
                    android.content.ClipboardManager cm = (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                    cm.setPrimaryClip(android.content.ClipData.newPlainText("Canopy crash", report));
                    Ui.toast(SettingsActivity.this, "Copied");
                }
            });
            action("Clear crash report", null, new Runnable() {
                @Override public void run() { CrashLog.clear(SettingsActivity.this); build(); }
            });
        }
    }

    private void buildRows() {

        header("Home screen");
        slider("Grid columns", "grid_cols", 2, 12, 5, "");
        slider("Grid rows", "grid_rows", 2, 12, 6, "");
        slider("Icon size", "icon_scale", 60, 140, 100, "%");
        multi("Icon labels", new String[]{"show_labels", "dock_labels", "drawer_labels"}, new String[]{"Home screen", "Dock", "App drawer"},
                new boolean[]{true, false, true});
        choice("Search bar", "search_bar", new String[]{"bottom", "top", "none"}, new String[]{"Above the dock", "Top of screen", "Hidden"}, "bottom");
        toggle("Dock", "dock_enabled", true);
        if (more()) {
            final int pages = HomeStore.get(this).pageCount();
            String[] pageLabels = new String[pages];
            for (int i = 0; i < pages; i++) pageLabels[i] = "Page " + (i + 1);
            intChoice("Main page (Home returns here)", "main_page", pageLabels, 0);
            slider("Dock icons", "dock_count", 3, 7, 5, "");
            toggle("Dock background", "dock_bg", true);
            toggle("Swipe up the dock for quick toggles", "dock_expand", true);
            slider("Label size", "label_size", 9, 16, 12, " sp");
            choice("Label colour", "label_color", new String[]{"auto", "light", "dark"}, new String[]{"Automatic", "Always white", "Always black"}, "auto");
            toggle("Label shadow", "label_shadow", true);
            toggle("Page indicator", "page_indicator", true);
            toggle("Infinite scroll", "infinite_scroll", false);
            toggle("Scroll wallpaper with pages", "wallpaper_scroll", true);
            choice("On top when they overlap", "home_on_top", new String[]{"apps", "widgets"}, new String[]{"App icons", "Widgets"}, "apps");
            toggle("Place icons freely", "icon_free", false);
            toggle("Place widgets freely", "widget_free", true);
            toggle("Widgets can overlap", "widget_overlap", false);
            toggle("Lock layout", "desktop_lock", false);
            toggle("Rotate with the phone", "allow_rotation", Ui.large(this));
            choice("New shortcuts go to", "pinned_target", new String[]{"ask", "home", "drawer", "both"},
                    new String[]{"Ask every time", "Home screen", "App drawer", "Both"}, "ask");
        }

        header("App drawer");
        slider("Columns", "drawer_cols", 3, 8, 5, "");
        slider("Icon size", "drawer_icon_scale", 60, 140, 100, "%");
        choice("Sort", "drawer_sort", new String[]{"az", "usage", "installed"},
                new String[]{"A\u2013Z", "Most used", "Newest"}, "az");
        action("Tabs & folders", groupSummary(true) + " \u00B7 " + groupSummary(false), new Runnable() { @Override public void run() { tabsAndFolders(); } });
        action("Hidden apps", hiddenSummary(), new Runnable() { @Override public void run() { hiddenApps(); } });
        if (more()) {
            choice("Background", "drawer_bg", new String[]{"you", "feed"}, new String[]{"Wallpaper colours", "Same as the feed"}, "you");
            slider("Background opacity", "drawer_opacity", 0, 100, 92, "%");
            choice("Text colour", "glass_text", new String[]{"auto", "white", "black"}, new String[]{"Automatic", "Always white", "Always black"}, "auto");
            slider("Rows on screen (0 = automatic)", "drawer_rows", 0, 10, 0, "");
            toggle("Suggested apps", "drawer_frequent", true);
            toggle("A\u2013Z scroller", "drawer_alphabet", false);
            toggle("Open the keyboard", "drawer_keyboard", false);
            toggle("Lock layout", "drawer_locked", false);
        }

        header("Feed");
        textPref("Your name", "user_name", "For the greeting");
        choice("Background", "feed_bg", new String[]{"dark", "white", "color", "you"},
                new String[]{"Dark blur", "White blur", "Plain colour", "Wallpaper colours"}, Prefs.feedBg(this));
        if ("dark".equals(Prefs.feedBg(this))) slider("Darkness", "feed_dim", 0, 100, 47, "%");
        if ("color".equals(Prefs.feedBg(this))) {
            action("Colour", String.format("#%06X", Prefs.feedColor(this) & 0xFFFFFF), new Runnable() {
                @Override public void run() { FeedBackground.pickColor(SettingsActivity.this, new Runnable() { @Override public void run() { build(); } }); }
            });
        }
        multi("Cards", new String[]{"card_calendar", "card_tasks", "card_screentime", "card_apps", "card_notes", "card_device"},
                new String[]{"Agenda", "To-do", "Screen time", "Most used apps", "Notes", "Device"}, new boolean[]{true, true, true, true, true, true});
        webBackground();
        if (more()) {
            toggle("Web tabs: play videos automatically", "web_autoplay", true);
            both("Web tabs: block ads & trackers (Grove Guard)", "web_adblock", "use_groveguard");
            toggle("Web tabs: block pop-ups and redirects", "web_block_popups", true);
            browserChoices();
            toggle("Share bookmarks & history with Grove Browser", "browser_link", true);
            action("Sync with Grove Browser now", WebHistory.browserInstalled(this) ? "Both ways; nothing is deleted" : "Grove Browser isn't installed", new Runnable() {
                @Override public void run() {
                    Ui.toast(SettingsActivity.this, "Linking\u2026");
                    final android.os.Handler h = new android.os.Handler(android.os.Looper.getMainLooper());
                    App.IO.execute(new Runnable() {
                        @Override public void run() {
                            final String m = WebHistory.sync(SettingsActivity.this);
                            h.post(new Runnable() { @Override public void run() { Ui.toast(SettingsActivity.this, m); } });
                        }
                    });
                }
            });
            action("Ad filter lists & rules", "In Grove Guard", new Runnable() {
                @Override public void run() {
                    try { startActivity(new Intent().setClassName("org.grove.guard", "org.grove.guard.MainActivity")); }
                    catch (Exception e) { Ui.toast(SettingsActivity.this, "Grove Guard isn't installed"); }
                }
            });
        }

        header("Appearance");
        action("Looks & homepacks", Looks.current(this).name + " \u2014 " + Looks.all().size() + " looks for home, feed and drawer; save and share them", new Runnable() {
            @Override public void run() { startActivity(new Intent(SettingsActivity.this, LooksActivity.class)); }
        });
        choice("Dark mode", "theme", new String[]{"auto", "time", "light", "dark"},
                new String[]{"Follow system", "By time of day", "Always light", "Always dark"}, "auto");
        if ("time".equals(Prefs.theme(this))) {
            action("Dark from", clock(sp.getInt("theme_from", 20 * 60)), new Runnable() { @Override public void run() { pickTime("theme_from", 20 * 60); } });
            action("Light again at", clock(sp.getInt("theme_to", 6 * 60)), new Runnable() { @Override public void run() { pickTime("theme_to", 6 * 60); } });
        }
        action("Accent colour", sp.getBoolean("accent_fixed", false) ? "Your colour" : "From your wallpaper", new Runnable() { @Override public void run() { accentChoice(); } });
        action("Icon pack", iconPackName(), new Runnable() { @Override public void run() { iconPacks(); } });
        choice("Icon shape", "icon_shape", IconShapes.KEYS, IconShapes.LABELS, "system");
        multi("Hide the status bar on", new String[]{"hide_bar_home", "hide_bar_drawer", "hide_bar_feed"}, new String[]{"Home screen", "App drawer", "Feed"},
                new boolean[]{Prefs.hideStatusBar(this), Prefs.hideStatusBar(this), Prefs.hideStatusBar(this)});
        if (android.os.Build.VERSION.SDK_INT >= 26 && !android.animation.ValueAnimator.areAnimatorsEnabled()) {
            action("\u26A0 Animations are off on this phone", "Android's \u201CRemove animations\u201D is on. Tap to change it.", new Runnable() {
                @Override public void run() { startActivity(new Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS)); }
            });
        }
        slider("Animation speed", "anim_speed", 50, 200, 100, "%");
        if (more()) {
            toggle("Reduce motion", "reduce_motion", false);
            choice("Page transition", "transition", Prefs.TRANSITIONS, Prefs.TRANSITION_LABELS, "slide");
            choice("App opening", "open_anim", Prefs.OPEN_ANIMS, Prefs.OPEN_ANIM_LABELS, "system");
            toggle("Haptic feedback", "haptics", true);
            toggle("Reshape legacy icons", "wrap_legacy", true);
            choice("Folder shape", "folder_shape", new String[]{"circle", "rounded", "square", "none"},
                    new String[]{"Circle", "Rounded square", "Square", "No background"}, "circle");
            choice("Folder preview", "folder_preview", new String[]{"grid", "fan", "stack", "line"},
                    new String[]{"Grid", "Fan", "Stack", "Line"}, "grid");
            slider("Folder columns (0 = automatic)", "folder_cols", 0, 5, 0, "");
            folderColours();
            toggle("Blur behind feed, drawer and folders", "depth_blur", true);
            toggle("Also blur home screen icons (heavy)", "home_blur", false);
        }

        header("Gestures");
        choice("Swipe up", "g_up", Prefs.ACTIONS, Prefs.ACTION_LABELS, "drawer");
        choice("Swipe down", "g_down", Prefs.ACTIONS, Prefs.ACTION_LABELS, "notifications");
        choice("Double tap", "g_double", Prefs.ACTIONS, Prefs.ACTION_LABELS, "lock");
        if (more()) {
            choice("Two-finger swipe up", "g_two_up", Prefs.ACTIONS, Prefs.ACTION_LABELS, "search");
            choice("Two-finger swipe down", "g_two_down", Prefs.ACTIONS, Prefs.ACTION_LABELS, "quick_settings");
            choice("Pinch in", "g_pinch", Prefs.ACTIONS, Prefs.ACTION_LABELS, "settings");
            choice("Spread out", "g_spread", Prefs.ACTIONS, Prefs.ACTION_LABELS, "pages");
            action("Screen lock helper", lockHelperSummary(), new Runnable() { @Override public void run() { lockHelper(); } });
        }

        header("Search");
        choice("Web search engine", "search_engine", new String[]{"google", "duckduckgo", "bing", "brave", "startpage"},
                new String[]{"Google", "DuckDuckGo", "Bing", "Brave Search", "Startpage"}, "google");
        multi("Also search", new String[]{"search_contacts", "search_settings", "search_app_actions", "search_calendar"},
                new String[]{"Contacts", "Phone settings", "Actions inside apps", "Calendar"}, new boolean[]{true, true, true, true});
        if (more()) {
            toggle("Remember recent searches", "search_history", true);
            action("Clear search history", null, new Runnable() {
                @Override public void run() { sp.edit().remove("recent_searches").apply(); Ui.toast(SettingsActivity.this, "Search history cleared"); }
            });
        }

        header("Notifications");
        choice("Badges on icons", "badges", new String[]{"count", "dots", "off"}, new String[]{"Numbers", "Dots", "Off"}, Prefs.badges(this));
        action("Notification access", badgeAccessSummary(), new Runnable() {
            @Override public void run() { safeStart(new Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS")); }
        });
        if (more()) {
            toggle("Show notifications in long-press menus", "menu_notifications", true);
            toggle("Keep notification history", "notif_history", true);
            action("Save history spreadsheet now", "Documents/Canopy/Notification history.xlsx", new Runnable() {
                @Override public void run() {
                    Ui.toast(SettingsActivity.this, "Saving\u2026");
                    NotifHistory.exportNow(SettingsActivity.this, new Runnable() {
                        @Override public void run() { Ui.toast(SettingsActivity.this, "Saved to Documents/Canopy/Notification history.xlsx"); }
                    });
                }
            });
        }

        header("System");
        action("Set as default home app", null, new Runnable() {
            @Override public void run() {
                try { startActivity(new Intent(Settings.ACTION_HOME_SETTINGS)); }
                catch (Exception e) { startActivity(new Intent(Settings.ACTION_SETTINGS)); }
            }
        });
        action("Back up", "Settings, layout, history, icons \u2014 one .zip", new Runnable() {
            @Override public void run() {
                Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                        .setType("application/zip").putExtra(Intent.EXTRA_TITLE, "canopy-backup.zip");
                startActivityForResult(i, REQ_EXPORT);
            }
        });
        action("Restore", null, new Runnable() {
            @Override public void run() {
                Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*");
                startActivityForResult(i, REQ_IMPORT);
            }
        });
        choice("App lock", "applock", new String[]{"off", "settings", "all"},
                new String[]{"Off", "Settings only", "Launcher and settings"}, "off");
        if (!"off".equals(sp.getString("applock", "off")) && !AppLock.secure(this)) info("Set a screen lock in Android settings first, or the lock stays off.");
        if (more()) {
            toggle("Keep Canopy running", "keep_alive", false);
            if (sp.getBoolean("keep_alive", false)) action("Allow unrestricted battery use", "So Android never closes Canopy", new Runnable() {
                @Override public void run() {
                    try { startActivity(new Intent(android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + getPackageName()))); }
                    catch (RuntimeException e) { startActivity(new Intent(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)); }
                }
            });
            addCrashRows();
            action("Privacy", "Nothing leaves this phone: no accounts, trackers or analytics. Only web tabs you open use the internet.", null);
            action("Open-source licences", "GNU GPL v3.0 or later", new Runnable() { @Override public void run() { licences(); } });
        }
        String ver = "";
        try {
            PackageInfo pi = getPackageManager().getPackageInfo(getPackageName(), 0);
            ver = pi.versionName;
        } catch (android.content.pm.PackageManager.NameNotFoundException e) { CrashLog.quiet(e); }
        action("Canopy " + ver, null, null);
    }

    /** One row for several on/off settings of the same kind (e.g. labels on home, dock and drawer). */
    private void multi(String title, final String[] keys, final String[] labels, final boolean[] defs) {
        final boolean[] on = new boolean[keys.length];
        StringBuilder sum = new StringBuilder();
        for (int i = 0; i < keys.length; i++) {
            on[i] = sp.getBoolean(keys[i], defs[i]);
            if (on[i]) sum.append(sum.length() > 0 ? ", " : "").append(labels[i]);
        }
        final LinearLayout r = row(title, sum.length() > 0 ? sum.toString() : "None");
        r.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Ui.dialog(SettingsActivity.this).setTitle(rowTitle(r))
                        .setMultiChoiceItems(labels, on, new DialogInterface.OnMultiChoiceClickListener() {
                            @Override public void onClick(DialogInterface d, int w, boolean checked) { on[w] = checked; sp.edit().putBoolean(keys[w], checked).apply(); }
                        })
                        .setPositiveButton("Done", new DialogInterface.OnClickListener() {
                            @Override public void onClick(DialogInterface d, int w) { build(); }
                        }).show();
            }
        });
    }

    /** One switch for two settings that mean the same thing. */
    private void both(String title, final String a, final String b) {
        LinearLayout r = row(title, null);
        final Switch sw = new Switch(this);
        sw.setChecked(sp.getBoolean(a, true) && sp.getBoolean(b, true));
        Ui.tintSwitch(this, sw);
        sw.setClickable(false);
        r.addView(sw);
        r.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                sw.setChecked(!sw.isChecked());
                sp.edit().putBoolean(a, sw.isChecked()).putBoolean(b, sw.isChecked()).apply();
            }
        });
    }

    /** "When you leave Canopy": web tabs frozen at once (playing media spared or not), or kept running. */
    private void webBackground() {
        final String[] labels = {"Pause tabs, keep playing music & videos", "Pause everything", "Keep tabs running (uses battery)"};
        String m = FeedWeb.bgMode(this);
        final int cur = "always".equals(m) ? 2 : sp.getBoolean("web_background", true) ? 0 : 1;
        LinearLayout r = row("Web tabs when you leave", labels[cur]);
        r.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Ui.dialog(SettingsActivity.this).setTitle("Web tabs when you leave").setSingleChoiceItems(labels, cur, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        sp.edit().putString("web_bg_mode", w == 2 ? "always" : "now").putBoolean("web_background", w != 1).apply();
                        d.dismiss();
                        build();
                    }
                }).show();
            }
        });
    }

    /** Accent: from the wallpaper, or a colour you pick — one row instead of a switch plus a picker. */
    private void accentChoice() {
        Ui.dialog(this).setTitle("Accent colour").setItems(new String[]{"From your wallpaper", "Pick a colour\u2026"}, new DialogInterface.OnClickListener() {
            @Override public void onClick(DialogInterface d, int w) {
                if (w == 0) { sp.edit().putBoolean("accent_fixed", false).apply(); Ui.clearPaletteCache(); recreate(); }
                else { sp.edit().putBoolean("accent_fixed", true).apply(); accentPicker(); }
            }
        }).show();
    }

    /** Drawer tabs and folders in one place. */
    private void tabsAndFolders() {
        Ui.dialog(this).setTitle("Tabs & folders").setItems(new String[]{"Tabs \u2014 " + groupSummary(true), "Folders \u2014 " + groupSummary(false)},
                new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) { manageGroups(w == 0); }
                }).show();
    }

    /** Locking the screen by double tap needs one helper: Shizuku or Canopy's accessibility service. */
    private String lockHelperSummary() {
        if (CanopyAccessibility.enabled()) return "Accessibility helper is on";
        if (ShizukuShell.running() && ShizukuShell.granted()) return "Shizuku is ready";
        return "Off \u2014 needed to lock the screen, open recents or the power menu";
    }

    private void lockHelper() {
        Ui.dialog(this).setTitle("Screen lock helper").setItems(new String[]{"Accessibility (simplest)", "Shizuku (no accessibility)"}, new DialogInterface.OnClickListener() {
            @Override public void onClick(DialogInterface d, int w) {
                if (w == 0) { safeStart(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)); return; }
                if (ShizukuShell.running()) {
                    if (ShizukuShell.granted()) Ui.toast(SettingsActivity.this, "Shizuku is ready \u2014 double tap the home screen to lock");
                    else ShizukuShell.requestPermission(new Runnable() {
                        @Override public void run() { Ui.toast(SettingsActivity.this, "Allowed \u2014 double tap the home screen to lock"); recreate(); }
                    });
                } else if (ShizukuShell.installed(SettingsActivity.this)) {
                    Intent i = getPackageManager().getLaunchIntentForPackage(ShizukuShell.MANAGER);
                    if (i != null) safeStart(i);
                } else safeStart(new Intent(Intent.ACTION_VIEW, Uri.parse("https://shizuku.rikka.app/download/")));
            }
        }).show();
    }

    // ------------------------------------------------------------------ row builders

    private boolean showAll, moreAdded;

    /** Minimal settings: the rarely used options of a section stay behind one "More options" row (search always finds them). */
    private boolean more() {
        if (showAll || !query.isEmpty() || page == null) return true;
        if (!moreAdded) {
            moreAdded = true;
            action("More options", null, new Runnable() { @Override public void run() { showAll = true; build(); } });
        }
        return false;
    }

    private void header(String t) {
        moreAdded = false;
        sections.add(new Object[]{list.getChildCount(), t});
        TextView h = Ui.text(this, t, 13, pal.accent);
        h.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        h.setPadding(Ui.dp(this, 18), Ui.dp(this, 22), 0, Ui.dp(this, 2));
        list.addView(h);
    }

    @Override public void onMultiWindowModeChanged(boolean inMw, android.content.res.Configuration cfg) {
        super.onMultiWindowModeChanged(inMw, cfg);
        recreate(); // re-draw with (or without) the solid split-screen background
    }

    private boolean openedByInstaller() {
        try {
            if (!Intent.ACTION_MAIN.equals(getIntent().getAction())) return false;
            android.net.Uri ref = getReferrer();
            String host = ref != null ? ref.getHost() : null;
            return host != null && host.toLowerCase(java.util.Locale.ROOT).contains("installer");
        } catch (RuntimeException e) { return false; }
    }

    private void info(String text) { row("Tip", text); }

    private LinearLayout row(String title, String summary) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        int p = Ui.dp(this, 12);
        r.setPadding(p, p, p, p);
        r.setBackground(Ui.pressable(this, pal.surface, Ui.dp(this, 14)));
        View ic = new View(this); // minimal: no icon on setting rows (kept as an empty slot so the row's layout stays the same)
        ic.setVisibility(View.GONE);
        r.addView(ic);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.addView(Ui.text(this, title, 16, pal.text));
        if (!TextUtils.isEmpty(summary)) {
            TextView s = Ui.text(this, summary, 13, pal.subtext);
            s.setTag("summary");
            col.addView(s);
        }
        r.addView(col, new LinearLayout.LayoutParams(0, -2, 1));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = Ui.dp(this, 4);
        r.setLayoutParams(lp);
        r.setTag(title);
        list.addView(r);
        return r;
    }

    private void toggle(String title, final String key, boolean def) {
        LinearLayout r = row(title, null);
        final Switch sw = new Switch(this);
        sw.setChecked(sp.getBoolean(key, def));
        if (android.os.Build.VERSION.SDK_INT < 31) { // Android 12+ draws its own Material You switch
            sw.setThumbTintList(new ColorStateList(new int[][]{{android.R.attr.state_checked}, {}}, new int[]{pal.accent, 0xFFBDBDBD}));
            sw.setTrackTintList(new ColorStateList(new int[][]{{android.R.attr.state_checked}, {}}, new int[]{Ui.alpha(pal.accent, 0x80), 0x55888888}));
        }
        Ui.tintSwitch(this, sw);
        sw.setClickable(false);
        r.addView(sw);
        r.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                sw.setChecked(!sw.isChecked());
                sp.edit().putBoolean(key, sw.isChecked()).apply();
            }
        });
    }

    /** The title text of a settings row (its second child holds the title, then the summary). */
    private static CharSequence rowTitle(LinearLayout r) {
        View col = r.getChildAt(1);
        View t = col instanceof ViewGroup ? ((ViewGroup) col).getChildAt(0) : null;
        return t instanceof TextView ? ((TextView) t).getText() : "";
    }

    private void slider(String title, final String key, final int min, int max, int def, final String unit) {
        LinearLayout r = row(title, null);
        Object colRaw = r.getChildAt(1);
        if (!(colRaw instanceof ViewGroup)) return; // (checked, not assumed)
        ViewGroup col = (ViewGroup) colRaw; // child 0 is the icon
        final TextView value = Ui.text(this, sp.getInt(key, def) + unit, 13, pal.subtext);
        col.addView(value);
        SeekBar sb = new SeekBar(this);
        sb.setMin(min);
        sb.setMax(max);
        sb.setProgress(sp.getInt(key, def));
        sb.setProgressTintList(ColorStateList.valueOf(pal.accent));
        sb.setThumbTintList(ColorStateList.valueOf(pal.accent));
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean u) { value.setText(p + unit); }
            @Override public void onStartTrackingTouch(SeekBar s) { }
            @Override public void onStopTrackingTouch(SeekBar s) { sp.edit().putInt(key, s.getProgress()).apply(); }
        });
        col.addView(sb, new LinearLayout.LayoutParams(-1, -2));
    }

    private void choice(String title, final String key, final String[] values, final String[] labels, String def) {
        String cur = sp.getString(key, def);
        int idx = 0;
        for (int i = 0; i < values.length; i++) if (values[i].equals(cur)) idx = i;
        final LinearLayout r = row(title, labels[idx]);
        final int selected = idx;
        r.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Ui.dialog(SettingsActivity.this).setTitle(rowTitle(r))
                        .setSingleChoiceItems(labels, selected, new DialogInterface.OnClickListener() {
                            @Override public void onClick(DialogInterface d, int which) {
                                sp.edit().putString(key, values[which]).apply();
                                d.dismiss();
                                if ("theme".equals(key)) { Ui.clearPaletteCache(); recreate(); return; }
                                build();
                            }
                        }).show();
            }
        });
    }

    private void textPref(final String title, final String key, String summary) {
        String cur = sp.getString(key, "");
        LinearLayout r = row(title, TextUtils.isEmpty(cur) ? summary : cur);
        r.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                final EditText e = new EditText(SettingsActivity.this);
                Ui.tintField(SettingsActivity.this, e);
                e.setText(sp.getString(key, ""));
                e.setSingleLine(true);
                FrameLayout wrap = new FrameLayout(SettingsActivity.this);
                int p = Ui.dp(SettingsActivity.this, 20);
                wrap.setPadding(p, Ui.dp(SettingsActivity.this, 8), p, 0);
                wrap.addView(e);
                Ui.dialog(SettingsActivity.this).setTitle(title).setView(wrap)
                        .setPositiveButton("Save", new DialogInterface.OnClickListener() {
                            @Override public void onClick(DialogInterface d, int w) {
                                sp.edit().putString(key, e.getText().toString().trim()).apply();
                                build();
                            }
                        }).setNegativeButton("Cancel", null).show();
            }
        });
    }

    private void action(String title, String summary, final Runnable r) {
        LinearLayout row = row(title, summary);
        if (r != null) row.setOnClickListener(detached2(r));
    }

    private void intChoice(String title, final String key, final String[] labels, int def) {
        final int cur = Math.max(0, Math.min(labels.length - 1, sp.getInt(key, def)));
        LinearLayout r = row(title, labels[cur]);
        r.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Ui.dialog(SettingsActivity.this).setSingleChoiceItems(labels, cur, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        sp.edit().putInt(key, w).apply();
                        d.dismiss();
                        build();
                    }
                }).show();
            }
        });
    }

    private String groupSummary(boolean tabs) {
        int n = (tabs ? DrawerGroups.tabs(this) : DrawerGroups.folders(this)).size();
        if (n == 0) return "None \u2014 tap to create, or use + in the drawer";
        return n + (tabs ? (n == 1 ? " tab" : " tabs") : (n == 1 ? " folder" : " folders"));
    }

    private void manageGroups(final boolean tabs) {
        final List<DrawerGroups.Group> all = tabs ? DrawerGroups.tabs(this) : DrawerGroups.folders(this);
        String[] names = new String[all.size() + 1];
        for (int i = 0; i < all.size(); i++) names[i] = all.get(i).name + "  (" + all.get(i).apps.size() + ")";
        names[all.size()] = tabs ? "+ New tab" : "+ New folder";
        Ui.dialog(this).setTitle(tabs ? "Drawer tabs" : "Drawer folders").setItems(names, new DialogInterface.OnClickListener() {
            @Override public void onClick(DialogInterface d, int w) {
                if (w == all.size()) { nameGroup(tabs, null); return; }
                final DrawerGroups.Group g = all.get(w);
                Ui.dialog(SettingsActivity.this).setTitle(g.name)
                        .setItems(new String[]{"Choose apps", "Rename", "Delete"}, new DialogInterface.OnClickListener() {
                            @Override public void onClick(DialogInterface d2, int w2) {
                                if (w2 == 0) chooseGroupApps(tabs, g.id);
                                else if (w2 == 1) nameGroup(tabs, g);
                                else {
                                    List<DrawerGroups.Group> l = tabs ? DrawerGroups.tabs(SettingsActivity.this) : DrawerGroups.folders(SettingsActivity.this);
                                    l.remove(DrawerGroups.find(l, g.id));
                                    if (tabs) DrawerGroups.saveTabs(SettingsActivity.this, l); else DrawerGroups.saveFolders(SettingsActivity.this, l);
                                    build();
                                }
                            }
                        }).show();
            }
        }).show();
    }

    private void nameGroup(final boolean tabs, final DrawerGroups.Group existing) {
        final EditText e = new EditText(this);
        Ui.tintField(this, e);
        e.setSingleLine(true);
        if (existing != null) e.setText(existing.name);
        e.setHint(tabs ? "Tab name" : "Folder name");
        FrameLayout wrap = new FrameLayout(this);
        wrap.setPadding(Ui.dp(this, 20), Ui.dp(this, 8), Ui.dp(this, 20), 0);
        wrap.addView(e);
        Ui.dialog(this).setTitle(existing == null ? (tabs ? "New tab" : "New folder") : "Rename").setView(wrap)
                .setPositiveButton(existing == null ? "Next" : "Save", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        if (existing == null) {
                            DrawerGroups.Group g = DrawerGroups.create(SettingsActivity.this, tabs, e.getText().toString(), null);
                            chooseGroupApps(tabs, g.id);
                        } else {
                            List<DrawerGroups.Group> l = tabs ? DrawerGroups.tabs(SettingsActivity.this) : DrawerGroups.folders(SettingsActivity.this);
                            DrawerGroups.Group g = DrawerGroups.find(l, existing.id);
                            if (g != null && !e.getText().toString().trim().isEmpty()) g.name = e.getText().toString().trim();
                            if (tabs) DrawerGroups.saveTabs(SettingsActivity.this, l); else DrawerGroups.saveFolders(SettingsActivity.this, l);
                        }
                        build();
                    }
                }).setNegativeButton("Cancel", null).show();
    }

    private void chooseGroupApps(final boolean tabs, final long id) {
        final List<AppInfo> apps = AppRepository.get(this).visible();
        if (apps.isEmpty()) { AppRepository.get(this).reload(); Ui.toast(this, "Loading apps, try again"); return; }
        final List<DrawerGroups.Group> l = tabs ? DrawerGroups.tabs(this) : DrawerGroups.folders(this);
        final DrawerGroups.Group g = DrawerGroups.find(l, id);
        if (g == null) return;
        String[] labels = new String[apps.size()];
        final boolean[] checked = new boolean[apps.size()];
        for (int i = 0; i < apps.size(); i++) { labels[i] = apps.get(i).label; checked[i] = g.apps.contains(apps.get(i).key); }
        Ui.dialog(this).setTitle("Apps in \u201C" + g.name + "\u201D")
                .setMultiChoiceItems(labels, checked, detached4(checked))
                .setPositiveButton("Save", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        g.apps.clear();
                        for (int i = 0; i < apps.size(); i++) if (checked[i]) g.apps.add(apps.get(i).key);
                        if (!tabs) for (DrawerGroups.Group o : l) if (o != g) o.apps.removeAll(g.apps);
                        if (tabs) DrawerGroups.saveTabs(SettingsActivity.this, l); else DrawerGroups.saveFolders(SettingsActivity.this, l);
                        build();
                    }
                }).setNegativeButton("Cancel", null).show();
    }

    private void safeStart(Intent i) {
        try { startActivity(i); } catch (Exception e) { Ui.toast(this, "Not available on this phone"); }
    }

    private String badgeAccessSummary() {
        String flat = Settings.Secure.getString(getContentResolver(), "enabled_notification_listeners");
        boolean on = flat != null && flat.contains(getPackageName());
        return on ? "Granted" : "Not granted \u2014 tap to allow (needed for badges)";
    }

    @Override protected void onResume() {
        super.onResume();
        AppLock.guard(this, true);
        if (list != null) build();
    }

    // ------------------------------------------------------------------ dialogs

    private String hiddenSummary() {
        int n = Prefs.hidden(this).size();
        return n == 0 ? "None" : n + (n == 1 ? " app" : " apps");
    }

    private void hiddenApps() {
        final List<AppInfo> apps = new ArrayList<>(AppRepository.get(this).all());
        if (apps.isEmpty()) { AppRepository.get(this).reload(); Ui.toast(this, "Loading apps, try again"); return; }
        final Set<String> hidden = Prefs.hidden(this);
        String[] labels = new String[apps.size()];
        final boolean[] checked = new boolean[apps.size()];
        for (int i = 0; i < apps.size(); i++) {
            labels[i] = apps.get(i).label;
            checked[i] = hidden.contains(apps.get(i).key);
        }
        Ui.dialog(this).setTitle("Hide apps from the drawer")
                .setMultiChoiceItems(labels, checked, detached5(checked))
                .setPositiveButton("Save", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        hidden.clear();
                        for (int i = 0; i < apps.size(); i++) if (checked[i]) hidden.add(apps.get(i).key);
                        Prefs.setHidden(SettingsActivity.this, hidden);
                        build();
                    }
                }).setNegativeButton("Cancel", null).show();
    }

    private void accentPicker() {
        GridLayout g = new GridLayout(this);
        g.setColumnCount(4);
        int p = Ui.dp(this, 16);
        g.setPadding(p, p, p, p);
        final android.app.AlertDialog[] dlg = new android.app.AlertDialog[1];
        int size = Ui.dp(this, 52);
        int[] choices = true ? new int[]{0xFF00CC6A, 0xFF10893E, 0xFF00B294, 0xFF038387, 0xFF0099BC, 0xFF0078D4, 0xFF0063B1,
                0xFF6B69D6, 0xFF8764B8, 0xFF9A0089, 0xFFE3008C, 0xFFE74856, 0xFFD13438, 0xFFDA3B01, 0xFFFF8C00, 0xFFFFB900} : Prefs.ACCENTS;
        int curAccent = Prefs.accent(this);
        for (final int color : choices) {
            View v = new View(this);
            GradientDrawable d = new GradientDrawable();
            d.setShape(GradientDrawable.OVAL);
            d.setColor(color);
            if (color == curAccent) d.setStroke(Ui.dp(this, 4), pal.text);
            v.setBackground(d);
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
            lp.width = size;
            lp.height = size;
            lp.setMargins(Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8));
            v.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View view) {
                    sp.edit().putInt("accent", color).putBoolean("accent_fixed", true).apply();
                    if (dlg[0] != null) dlg[0].dismiss();
                    Ui.clearPaletteCache();
                    recreate();
                }
            });
            g.addView(v, lp);
        }
        dlg[0] = Ui.dialog(this).setTitle("Accent colour").setView(g).show();
    }

    private String crashCache;
    private boolean crashRead;
    private static String packNameFor, packName;

    private String iconPackName() {
        String pkg = Prefs.iconPack(this);
        if (TextUtils.isEmpty(pkg)) return "System default";
        if (pkg.equals(packNameFor)) return packName; // the label lookup is a binder call: once, not on every rebuild
        try { packName = String.valueOf(getPackageManager().getApplicationLabel(getPackageManager().getApplicationInfo(pkg, 0))); }
        catch (Exception e) { packName = pkg; }
        packNameFor = pkg;
        return packName;
    }

    private void iconPacks() {
        final List<IconPackManager.PackInfo> packs = IconPackManager.listPacks(this);
        final String[] labels = new String[packs.size() + 1];
        labels[0] = "System default";
        int sel = 0;
        String cur = Prefs.iconPack(this);
        for (int i = 0; i < packs.size(); i++) {
            labels[i + 1] = packs.get(i).label;
            if (packs.get(i).pkg.equals(cur)) sel = i + 1;
        }
        Ui.dialog(this).setTitle(packs.isEmpty() ? "No icon packs installed" : "Icon pack")
                .setSingleChoiceItems(labels, sel, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) {
                        sp.edit().putString("icon_pack", which == 0 ? "" : packs.get(which - 1).pkg).apply();
                        d.dismiss();
                        build();
                    }
                }).show();
    }

    /** Swatches + a hex field for the feed's plain background colour. */
    /** Folders: icon colour, open-folder background colour and how see-through it is. */
    private void folderColours() {
        int ic = Prefs.folderIconColor(this), bg = Prefs.folderBgColor(this);
        action("Folder icon colour", ic == 0 ? "Accent colour" : String.format("#%06X", ic & 0xFFFFFF), new Runnable() {
            @Override public void run() {
                Ui.dialog(SettingsActivity.this).setTitle("Folder icon colour").setItems(new String[]{"Accent colour (default)", "Choose a colour\u2026"},
                        new android.content.DialogInterface.OnClickListener() {
                            @Override public void onClick(android.content.DialogInterface d, int w) {
                                if (w == 0) { sp.edit().remove("folder_icon_color").apply(); build(); }
                                else FeedBackground.pickColor(SettingsActivity.this, "Folder icon colour", "folder_icon_color",
                                        Prefs.folderIconColor(SettingsActivity.this) == 0 ? Ui.palette(SettingsActivity.this).accent : Prefs.folderIconColor(SettingsActivity.this),
                                        new Runnable() { @Override public void run() { build(); } });
                            }
                        }).show();
            }
        });
        action("Open folder background", bg == 0 ? "Default (follows light / dark theme)" : String.format("#%06X", bg & 0xFFFFFF), new Runnable() {
            @Override public void run() {
                Ui.dialog(SettingsActivity.this).setTitle("Open folder background").setItems(new String[]{"Default (follows light / dark theme)", "Choose a colour\u2026"},
                        new android.content.DialogInterface.OnClickListener() {
                            @Override public void onClick(android.content.DialogInterface d, int w) {
                                if (w == 0) { sp.edit().remove("folder_bg_color").apply(); build(); }
                                else FeedBackground.pickColor(SettingsActivity.this, "Open folder background", "folder_bg_color",
                                        Prefs.folderBgColor(SettingsActivity.this) == 0 ? Ui.palette(SettingsActivity.this).surface : Prefs.folderBgColor(SettingsActivity.this),
                                        new Runnable() { @Override public void run() { build(); } });
                            }
                        }).show();
            }
        });
        slider("Open folder opacity", "folder_bg_alpha", 20, 100, 100, "%");
    }

    private void licences() {
        String text = "Canopy\nCopyright 2026 The Canopy authors\n"
                + "Canopy is free software: you can redistribute it and/or modify it under the terms of the GNU General "
                + "Public License as published by the Free Software Foundation, either version 3 of the License, or (at "
                + "your option) any later version. It is distributed WITHOUT ANY WARRANTY. Full text: gnu.org/licenses/gpl-3.0. "
                + "Source code: the source zip that comes with each release.\n\n"
                + "This is original code. It re-implements ideas and features popularised by Nova Launcher and "
                + "Microsoft Launcher; it contains no code from either (both are closed source).\n\n"
                + "UI icons: Material Design Icons by Google, Apache License 2.0.\n\n"
                + "Ad blocking in web tabs uses filter lists from the uBlock Origin project (github.com/uBlockOrigin/uAssets): "
                + "uBlock filters (GPL-3.0, Raymond Hill and contributors), EasyList and EasyPrivacy (GPL-3.0 / CC BY-SA 3.0, "
                + "The EasyList authors) and Peter Lowe's ad server list (pgl.yoyo.org). They are separate data files, "
                + "downloaded fresh from GitHub when you update them.\n\n"
                + "Optional Shizuku support speaks the protocol defined by Shizuku-API (github.com/RikkaApps/Shizuku-API, "
                + "MIT License, \u00A9 2021 RikkaW); Canopy includes only a small compatible class, no Shizuku library.\n\n"
                + "Full licence text: https://www.apache.org/licenses/LICENSE-2.0";
        TextView t = Ui.text(this, text, 14, pal.text);
        int p = Ui.dp(this, 22);
        t.setPadding(p, Ui.dp(this, 10), p, 0);
        t.setTextIsSelectable(true);
        ScrollView s = new ScrollView(this);
        s.addView(t);
        Ui.dialog(this).setTitle("Open-source licences").setView(s).setPositiveButton("OK", null).show();
    }

    // ------------------------------------------------------------------ backup

    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        AppLock.onResult(this, req, res, new Runnable() { @Override public void run() { finish(); } });
        if (res != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        try {
            if (req == REQ_EXPORT) {
                OutputStream out = getContentResolver().openOutputStream(uri);
                Backup.write(this, out);
                out.close();
                Ui.toast(this, "Backup saved");
            } else if (req == REQ_IMPORT) {
                InputStream in = getContentResolver().openInputStream(uri);
                boolean full = Backup.restore(this, in);
                in.close();
                Ui.toast(this, full ? "Backup restored. Restarting\u2026 (widgets need to be re-added)" : "Backup restored (widgets need to be re-added)");
                // the song / notification history and other data are held in memory: a restart makes the launcher read them again
                if (full) new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(detached3(), 1500);
                else build();
            }
        } catch (Exception e) {
            Ui.toast(this, "Failed: " + e.getMessage());
        }
    }


    /** Made in a static method so it holds no reference to the outer object. */
    private static View.OnApplyWindowInsetsListener detached1(final ScrollView fScroll) {
        return new View.OnApplyWindowInsetsListener() {
            @Override public android.view.WindowInsets onApplyWindowInsets(View v, android.view.WindowInsets in) {
                // top: below the status bar; bottom: the list scrolls on under the navigation bar
                v.setPadding(in.getSystemWindowInsetLeft(), in.getSystemWindowInsetTop(), in.getSystemWindowInsetRight(), 0);
                fScroll.setPadding(0, 0, 0, in.getSystemWindowInsetBottom());
                return in;
            }
        };
    }

    /** Made in a static method so it holds no reference to the outer object. */
    private static View.OnClickListener detached2(final Runnable r) {
        return new View.OnClickListener() {
            @Override public void onClick(View v) { r.run(); }
        };
    }

    /** Made in a static method so it holds no reference to the outer object. */
    private static Runnable detached3() {
        return new Runnable() {
            @Override public void run() { android.os.Process.killProcess(android.os.Process.myPid()); }
        };
    }

    /** Made in a static method so it holds no reference to the outer object. */
    private static DialogInterface.OnMultiChoiceClickListener detached4(final boolean[] checked) {
        return new DialogInterface.OnMultiChoiceClickListener() {
            @Override public void onClick(DialogInterface d, int which, boolean on) { checked[which] = on; }
        };
    }

    /** Made in a static method so it holds no reference to the outer object. */
    private static DialogInterface.OnMultiChoiceClickListener detached5(final boolean[] checked) {
        return new DialogInterface.OnMultiChoiceClickListener() {
            @Override public void onClick(DialogInterface d, int which, boolean isChecked) { checked[which] = isChecked; }
        };
    }
}
