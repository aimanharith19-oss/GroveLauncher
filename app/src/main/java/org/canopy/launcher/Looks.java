/*
 * Copyright 2026 The Canopy Launcher authors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package org.canopy.launcher;

import android.content.Context;
import android.graphics.Typeface;

import java.util.ArrayList;
import java.util.List;

/**
 * Every look Canopy has: a layout (how the home screen is arranged) plus colours and a font, which the feed,
 * the app drawer and settings follow too, so the whole launcher matches. 20 original looks, plus 100 made from
 * popular colour themes (Catppuccin, Nord, Dracula, Gruvbox, Tokyo Night, Solarized, Rosé Pine, Kanagawa,
 * Everforest, One Dark, Ayu, Monokai, GitHub…) on 24 layouts, including ones in the spirit of list launchers,
 * info launchers, dot-matrix phones and desktop start menus.
 */
final class Looks {
    private Looks() { }

    static final class Look {
        String key = "classic", name = "Classic", layout = "classic", display = "", body = "", family = "";
        int bg, card, ink, sub, accent, accent2;
        int[] sw = {0xFF888888};
        Typeface displayFace() { return face(display); }
        Typeface bodyFace() { return face(body); }
    }

    static Typeface face(String f) {
        if (f == null || f.isEmpty()) return null;
        if (f.endsWith("-bold")) return Typeface.create(f.substring(0, f.length() - 5), Typeface.BOLD);
        return Typeface.create(f, Typeface.NORMAL);
    }

    /** layout names (for the gallery and the themed looks' names) */
    static final String[][] LAYOUTS = {
            {"bento", "Bento"}, {"words", "Words only"}, {"orbit", "Orbit"}, {"tiles", "Live tiles"}, {"timeline", "Day timeline"},
            {"glass", "Just the wallpaper"}, {"stack", "Stacked cards"}, {"terminal", "Terminal"}, {"brutal", "Brutalist"},
            {"paper", "Morning paper"}, {"clay", "Soft clay"}, {"pixel", "8-bit"}, {"honeycomb", "Honeycomb"},
            {"contexts", "Work · Play · Home"}, {"focus", "Focus"}, {"thumb", "Thumb fan"}, {"smartstack", "Smart stack"},
            {"rail", "Letter rail"}, {"shapes", "Expressive shapes"}, {"neon", "Neon night"},
            {"aio", "Info list"}, {"dots", "Dot matrix"}, {"start", "Start menu"}, {"widgets", "Widget column"}};

    /** key|name|layout|bg|card|ink|sub|accent|accent2|swatch,…|display font|body font */
    private static final String[] ORIGINALS = {
            "magazine|Magazine|cover|F6F4F0|FFFFFF|141414|6B6660|E12828|141414|E12828,141414,1F3A5F,0E8A5F,7A4E2D,3A3A3A|serif-bold|",
            "bento|Bento|bento|E9E6DF|FFFFFF|1D1D1F|6B6B70|C8401F|F6C445|F6C445,C8401F,1D1D1F,FFFFFF|sans-serif-black|",
            "words|Words only|words|0C0C0D|1A1A1C|F2F2F2|8A8A8F|F2F2F2|8A8A8F|F2F2F2|sans-serif-light|",
            "orbit|Orbit|orbit|16123A|2A2550|FFFFFF|B3B0CC|C8FF5A|FFFFFF|C8FF5A|sans-serif-medium|",
            "tiles|Live tiles|tiles|000000|1F1F1F|FFFFFF|BBBBBB|0063B1|C30052|0063B1,C30052,107C10,CA5010,5C2D91,03787C,C50F1F,744DA9|sans-serif-light|",
            "timeline|Day timeline|timeline|F1EFE9|FFFFFF|1B1B1F|55555A|1B1B1F|F6C445|F6C445,7AA2FF,FF8A65,4CD6A8|sans-serif-black|",
            "glass|Just the wallpaper|glass|0|2EFFFFFF|FFFFFF|D9FFFFFF|FFFFFF|FFFFFF|FFFFFF|sans-serif-medium|",
            "stack|Stacked cards|stack|0F1115|F4F1EA|FFFFFF|8B8F98|111111|3A4150|2A2F3A,3A4150|sans-serif-bold|",
            "terminal|Terminal|terminal|0B0F0C|0F1A12|C7F9CC|6C8F73|5AF78E|2F5D3A|5AF78E|monospace-bold|monospace",
            "brutal|Brutalist|brutal|FFE600|FFFFFF|000000|000000|FF3B30|000000|FFFFFF,000000,FFFFFF,FFFFFF,FF3B30,FFFFFF|sans-serif-black|",
            "paper|Morning paper|paper|F7F3EA|FFFDF7|1A1A1A|555555|1A1A1A|8A1C1C|1A1A1A|serif-bold|serif",
            "clay|Soft clay|clay|E4E9F0|E4E9F0|3B4252|5B6478|5B6478|3B4252|5B6478|sans-serif-black|",
            "pixel|8-bit|pixel|1B1B3A|26265A|FFFFFF|FFD166|FFD166|FF4D6D|C9184A,05846A,0B6E99,FFD166,6A1FD1|monospace-bold|monospace",
            "honeycomb|Honeycomb|honeycomb|101014|1C1C22|FFFFFF|A0A0AA|FF7A59|6BD0FF|FF7A59,FFB347,6BD0FF,7C83FD,58D68D,F78FB3,F9E79F,A29BFE,55EFC4,FD79A8,74B9FF,FFEAA7|sans-serif-bold|",
            "contexts|Work · Play · Home|contexts|FAFAF7|FFFFFF|222222|777777|0A84FF|FF9F0A|CFE3FF,FFD9C7,D8F3DC|sans-serif-black|",
            "focus|Focus|focus|F3EFE6|FBF8F1|2B2622|7A7064|C9BFAE|2B2622|C9BFAE|serif|serif",
            "thumb|Thumb fan|thumb|241E2E|FFFFFF|FFFFFF|B3ADBF|FF5F6D|FFFFFF|FF5F6D|sans-serif-medium|",
            "smartstack|Smart stack|smartstack|F2F2F7|FFFFFF|111111|6E6E73|5E5CE6|BF5AF2|34C759,FF375F,0A84FF,8E8E93|sans-serif-bold|",
            "rail|Letter rail|rail|121212|1E1E1E|FFFFFF|9A9A9A|FF9F1C|FF9F1C|FF9F1C|sans-serif-bold|",
            "shapes|Expressive shapes|shapes|FDF2E9|FFFFFF|3A2A20|6B5A4E|B4532A|FFDBC8|FFB38A,FFD59E,C7E7C0,C4D7FF|sans-serif-bold|",
            "neon|Neon night|neon|05030C|120D22|FFFFFF|C9C3FF|FF2BD6|9E8CFF|00F0FF,FF2BD6,9E8CFF|sans-serif-condensed-bold|"};

    /** name|bg|card|ink|sub|accent|accent2|swatch|display|body — popular colour themes, credited by name */
    private static final String[] THEMES = {
            "Catppuccin Latte|EFF1F5|E6E9EF|4C4F69|6C6F85|8839EF|1E66F5|D20F39,FE640B,DF8E1D,40A02B,179299,1E66F5,8839EF,EA76CB|sans-serif-bold|sans-serif",
            "Catppuccin Frappé|303446|414559|C6D0F5|A5ADCE|CA9EE6|8CAAEE|E78284,EF9F76,E5C890,A6D189,81C8BE,8CAAEE,CA9EE6,F4B8E4|sans-serif-bold|sans-serif",
            "Catppuccin Macchiato|24273A|363A4F|CAD3F5|A5ADCB|C6A0F6|8AADF4|ED8796,F5A97F,EED49F,A6DA95,8BD5CA,8AADF4,C6A0F6,F5BDE6|sans-serif-bold|sans-serif",
            "Catppuccin Mocha|1E1E2E|313244|CDD6F4|A6ADC8|CBA6F7|89B4FA|F38BA8,FAB387,F9E2AF,A6E3A1,94E2D5,89B4FA,CBA6F7,F5C2E7|sans-serif-bold|sans-serif",
            "Nord|2E3440|3B4252|ECEFF4|D8DEE9|88C0D0|81A1C1|BF616A,D08770,EBCB8B,A3BE8C,B48EAD,5E81AC,8FBCBB,88C0D0|sans-serif-light|sans-serif-light",
            "Nord Snow|ECEFF4|E5E9F0|2E3440|4C566A|5E81AC|88C0D0|BF616A,D08770,EBCB8B,A3BE8C,B48EAD,5E81AC,8FBCBB,88C0D0|sans-serif-light|sans-serif-light",
            "Dracula|282A36|44475A|F8F8F2|BDC1D6|BD93F9|FF79C6|FF5555,FFB86C,F1FA8C,50FA7B,8BE9FD,BD93F9,FF79C6|sans-serif-medium|sans-serif",
            "Gruvbox Dark|282828|3C3836|EBDBB2|BDAE93|FABD2F|FE8019|FB4934,FE8019,FABD2F,B8BB26,8EC07C,83A598,D3869B|monospace-bold|monospace",
            "Gruvbox Light|FBF1C7|EBDBB2|3C3836|665C54|AF3A03|076678|9D0006,AF3A03,B57614,79740E,427B58,076678,8F3F71|monospace-bold|monospace",
            "Tokyo Night|1A1B26|24283B|C0CAF5|A9B1D6|7AA2F7|BB9AF7|F7768E,FF9E64,E0AF68,9ECE6A,73DACA,2AC3DE,7AA2F7,BB9AF7|sans-serif-condensed-bold|sans-serif-condensed",
            "Tokyo Night Storm|24283B|2F334D|C0CAF5|A9B1D6|BB9AF7|7DCFFF|F7768E,FF9E64,E0AF68,9ECE6A,73DACA,7DCFFF,7AA2F7,BB9AF7|sans-serif-condensed-bold|sans-serif-condensed",
            "Tokyo Night Day|E1E2E7|D5D6DB|343B58|565A6E|2E7DE9|9854F1|F52A65,B15C00,8C6C3E,587539,118C74,007197,2E7DE9,9854F1|sans-serif-condensed-bold|sans-serif-condensed",
            "Solarized Dark|002B36|073642|EEE8D5|93A1A1|268BD2|2AA198|DC322F,CB4B16,B58900,859900,2AA198,268BD2,6C71C4,D33682|serif-bold|serif",
            "Solarized Light|FDF6E3|EEE8D5|073642|586E75|268BD2|D33682|DC322F,CB4B16,B58900,859900,2AA198,268BD2,6C71C4,D33682|serif-bold|serif",
            "Monokai Pro|2D2A2E|403E41|FCFCFA|C1C0C0|FFD866|FF6188|FF6188,FC9867,FFD866,A9DC76,78DCE8,AB9DF2|monospace-bold|monospace",
            "Rosé Pine|191724|26233A|E0DEF4|908CAA|C4A7E7|EBBCBA|EB6F92,F6C177,EBBCBA,31748F,9CCFD8,C4A7E7|serif-bold|serif",
            "Rosé Pine Moon|232136|393552|E0DEF4|908CAA|EA9A97|C4A7E7|EB6F92,F6C177,EA9A97,3E8FB0,9CCFD8,C4A7E7|serif-bold|serif",
            "Rosé Pine Dawn|FAF4ED|F2E9E1|575279|797593|907AA9|D7827E|B4637A,EA9D34,D7827E,286983,56949F,907AA9|serif-bold|serif",
            "Kanagawa Wave|1F1F28|2A2A37|DCD7BA|C8C093|7E9CD8|E6C384|C34043,FFA066,E6C384,98BB6C,7AA89F,7E9CD8,957FB8,D27E99|serif-bold|serif",
            "Kanagawa Lotus|F2ECBC|E5DDB0|545464|716E61|4D699B|C84053|C84053,CC6D00,77713F,6F894E,597B75,4D699B,624C83|serif-bold|serif",
            "Everforest Dark|2D353B|343F44|D3C6AA|9DA9A0|A7C080|DBBC7F|E67E80,E69875,DBBC7F,A7C080,83C092,7FBBB3,D699B6|sans-serif-light|sans-serif-light",
            "Everforest Light|FDF6E3|F4F0D9|5C6A72|829181|8DA101|DFA000|F85552,F57D26,DFA000,8DA101,35A77C,3A94C5,DF69BA|sans-serif-light|sans-serif-light",
            "One Dark|282C34|31353F|ABB2BF|9DA5B4|61AFEF|C678DD|E06C75,D19A66,E5C07B,98C379,56B6C2,61AFEF,C678DD|monospace-bold|monospace",
            "Ayu Mirage|1F2430|242936|CCCAC2|B3B1AD|FFCC66|73D0FF|F28779,FFA659,FFCC66,D5FF80,95E6CB,73D0FF,DFBFFF|sans-serif-condensed-bold|sans-serif-condensed",
            "GitHub Light|FFFFFF|F6F8FA|1F2328|59636E|0969DA|8250DF|CF222E,BC4C00,9A6700,1A7F37,0969DA,8250DF,BF3989|sans-serif-bold|sans-serif"};

    private static List<Look> all;

    static synchronized List<Look> all() {
        if (all != null) return all;
        List<Look> out = new ArrayList<>();
        Look classic = new Look();
        classic.key = "classic";
        classic.name = "Classic";
        classic.layout = "classic";
        classic.family = "Classic";
        out.add(classic);
        for (String s : ORIGINALS) {
            String[] p = s.split("\\|", -1);
            Look l = make(p[0], p[1], p[2], p[3], p[4], p[5], p[6], p[7], p[8], p[9], p[10], p[11]);
            l.family = "magazine".equals(l.key) ? "Magazine" : "Originals";
            out.add(l);
        }
        int t = 0;
        for (String s : THEMES) {
            String[] p = s.split("\\|", -1);
            for (int j = 0; j < 4; j++) {
                String[] lay = LAYOUTS[(t * 4 + j + t) % LAYOUTS.length];
                String key = "t_" + p[0].toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9]+", "") + "_" + lay[0];
                Look l = make(key, p[0] + " · " + lay[1], lay[0], p[1], p[2], p[3], p[4], p[5], p[6], p[7], p[8], p[9]);
                l.family = p[0];
                out.add(l);
            }
            t++;
        }
        all = out;
        return out;
    }

    private static int hex(String h) {
        if (h.isEmpty() || "0".equals(h)) return 0;
        long v = Long.parseLong(h, 16);
        return h.length() == 6 ? (int) (0xFF000000L | v) : (int) v;
    }

    private static Look make(String key, String name, String layout, String bg, String card, String ink, String sub, String acc, String acc2,
                             String sw, String display, String body) {
        Look l = new Look();
        l.key = key;
        l.name = name;
        l.layout = layout;
        l.bg = hex(bg);
        l.card = hex(card);
        l.ink = hex(ink);
        l.sub = hex(sub);
        l.accent = hex(acc);
        l.accent2 = hex(acc2);
        String[] s = sw.split(",");
        l.sw = new int[s.length];
        for (int i = 0; i < s.length; i++) l.sw[i] = hex(s[i]);
        l.display = display;
        l.body = body;
        return l;
    }

    static Look get(String key) {
        for (Look l : all()) if (l.key.equals(key)) return l;
        return all().get(0);
    }

    static Look current(Context c) { return get(Prefs.sp(c).getString("home_style", "classic")); }

    /** The magazine look (Flipboard style): square corners everywhere, a cover home screen, pages that flip. */
    static boolean magazine(Context c) { return "magazine".equals(current(c).key); }

    static boolean themed(Context c) { return !"classic".equals(current(c).key); }

    /** Does the look colour the whole launcher? (Classic and the see-through original follow Material You.) */
    static boolean paints(Context c) { Look l = current(c); return !"classic".equals(l.key) && l.bg != 0; }

    /** The font everything uses in a look (null = the phone's own). Cached per look. */
    private static String fontFor;
    private static Typeface font;
    static Typeface bodyFont(Context c) {
        Look l = current(c);
        if (!l.key.equals(fontFor)) { fontFor = l.key; font = l.bodyFace(); }
        return font;
    }

    /** Text that reads on a colour: near-black on light colours, white on dark ones. */
    static int on(int color) { return Ui.isLight(color) ? 0xFF15141A : 0xFFFFFFFF; }
}
