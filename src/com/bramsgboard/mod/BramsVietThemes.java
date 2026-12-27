package com.bramsgboard.mod;

import com.brams.orig.L1.d;
import com.brams.orig.L1.g0;
import com.brams.orig.L1.q0;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

/** GBrams' own theme collection, drawn by the Brams engine from the colours below. */
final class BramsVietThemes {
    static final String COLLECTION = "vietnam";

    /** Body, letter keys, function keys, accent keys, then the legends on letters, functions and accents. */
    private static final HashMap<String, Look> LOOKS = new HashMap<String, Look>();

    private static final class Look {
        int[][] colours;
        g0 pattern;
        int[][] keys;
    }

    static {
        put("vn_sen", new int[]{0xF3E3E4, 0xFFF8F7, 0xF0B9C4, 0x2F6B49, 0x5A2233, 0x5A2233, 0xFFFFFF},
                new int[]{0x1E1417, 0x3A252C, 0x5C3341, 0x6FB58A, 0xFBDDE3, 0xFBDDE3, 0x10261A}, null, null, null);
        put("vn_gom", new int[]{0xDCE4EA, 0xFBFCFA, 0xC3D3E4, 0x1F4E8C, 0x1B3F73, 0x1B3F73, 0xFFFFFF},
                new int[]{0x0F1A2B, 0x1D3050, 0x2A4673, 0xE9EEF2, 0xE6EEF7, 0xE6EEF7, 0x16335F}, null, null, null);
        put("vn_lua", new int[]{0xEFE6D3, 0xFFFAEE, 0xE4CFA0, 0x85571F, 0x4E3A1E, 0x4E3A1E, 0xFFFFFF},
                new int[]{0x1F1A12, 0x352D20, 0x4F4129, 0xD9B36C, 0xF3E6CB, 0xF3E6CB, 0x2A2010}, null, null, null);
        put("vn_sonmai", new int[]{0xE8D9C4, 0xF9EFDF, 0xB3261E, 0xD4A23A, 0x3A1410, 0xFFF1DC, 0x2B1608},
                new int[]{0x140A08, 0x2A1411, 0x7E1D17, 0xD9A741, 0xF4D9A0, 0xFFE9C2, 0x241206}, null, null, null);
        put("vn_hoian", new int[]{0xF0CF86, 0xFFF4D8, 0xE0A33E, 0xB23A2E, 0x4A2E12, 0x3B230C, 0xFFFFFF},
                new int[]{0x211808, 0x3B2C12, 0x5E431A, 0xF0705F, 0xF8DFA6, 0xF8DFA6, 0x2A0A06}, null, null, null);
        put("vn_halong", new int[]{0xCFE3E0, 0xF4FBF9, 0xA5CFC9, 0x0F6B6B, 0x123F45, 0x123F45, 0xFFFFFF},
                new int[]{0x0B1D20, 0x14343A, 0x1D4A52, 0x5CC4BC, 0xD6F0EC, 0xD6F0EC, 0x06272A},
                g0.j, new int[]{0xF4FBF9, 0xF4FBF9, 0xE2F3F0, 0xE2F3F0, 0xCFE9E5, 0xCFE9E5, 0xB9DDD8, 0xB9DDD8},
                new int[]{0x1E4A52, 0x1E4A52, 0x1A414A, 0x1A414A, 0x163942, 0x163942, 0x12313A, 0x12313A});
        put("vn_ruong", new int[]{0xE3E6C4, 0xF7F9E3, 0xC9D68B, 0x456C22, 0x2F4214, 0x2F4214, 0xFFFFFF},
                new int[]{0x161C0D, 0x2A3518, 0x3D4D20, 0xC5D867, 0xEAF2C8, 0xEAF2C8, 0x1E2A0A},
                g0.j, new int[]{0xFBF6D0, 0xFBF6D0, 0xF1EFB0, 0xF1EFB0, 0xDCE594, 0xDCE594, 0xC3D67E, 0xC3D67E},
                new int[]{0x4A4A1C, 0x4A4A1C, 0x3F4B1E, 0x3F4B1E, 0x344620, 0x344620, 0x283D20, 0x283D20});
        put("vn_caphe", new int[]{0xE7D8C6, 0xFFF6EA, 0xC9A27C, 0x5B3420, 0x43281A, 0x35200F, 0xFFF1E0},
                new int[]{0x17100C, 0x2E201A, 0x4A3225, 0xD8B48C, 0xF3E3D2, 0xF3E3D2, 0x2A1A10}, null, null, null);
        put("vn_muine", new int[]{0xFBE0CF, 0xFFF3E9, 0xF5B08A, 0xB53C25, 0x5B2418, 0x5B2418, 0xFFFFFF},
                new int[]{0x1C1120, 0x35203A, 0x532C4A, 0xF28C5A, 0xFBE0D6, 0xFBE0D6, 0x2E1208},
                g0.j, new int[]{0xFFF0C9, 0xFFF0C9, 0xFFDDB0, 0xFFDDB0, 0xFFC6A3, 0xFFC6A3, 0xF9B3A8, 0xF9B3A8},
                new int[]{0x5A2F33, 0x5A2F33, 0x4B2A3E, 0x4B2A3E, 0x3D2745, 0x3D2745, 0x2F2547, 0x2F2547});
        put("vn_tet", new int[]{0xFBEBC0, 0xFFFBEF, 0xF6CF55, 0xC4211F, 0x5C1B12, 0x5C1B12, 0xFFFFFF},
                new int[]{0x250B0A, 0x431413, 0x6B1D1A, 0xF4C542, 0xFBE3B0, 0xFBE3B0, 0x3A1408}, null, null, null);
        put("vn_hue", new int[]{0xE7DDF0, 0xFBF7FF, 0xCDB5E3, 0x5E2B97, 0x3E1F63, 0x3E1F63, 0xFFFFFF},
                new int[]{0x170F21, 0x2C1E3F, 0x452E63, 0xC49BEB, 0xECDDFB, 0xECDDFB, 0x25103D}, null, null, null);
        put("vn_dongho", new int[]{0xEBDDBE, 0xFBF3DD, 0xD9C08F, 0x1F5E4A, 0x2E2416, 0x2E2416, 0xFFFFFF},
                new int[]{0x1A1610, 0x31291C, 0x4A3D27, 0xE0A43A, 0xF0E2C2, 0xF0E2C2, 0x2A1C06},
                g0.r, new int[]{0xFBF3DD, 0xF3C9A8, 0xCFE0B4, 0xF2DE8E},
                new int[]{0x31291C, 0x5A2D20, 0x2F4330, 0x5A4718});
    }

    private BramsVietThemes() {}

    private static void put(String id, int[] light, int[] dark, g0 pattern, int[] lightKeys, int[] darkKeys) {
        Look l = new Look();
        l.colours = new int[][]{light, dark};
        l.pattern = pattern;
        l.keys = new int[][]{lightKeys, darkKeys};
        LOOKS.put(id, l);
    }

    static boolean has(String id) {
        return LOOKS.containsKey(id);
    }

    static int[] colours(String id, boolean dark) {
        return LOOKS.get(id).colours[dark ? 1 : 0];
    }

    /** Letter keys that differ from the plain ones, or null. */
    static int[] patternKeys(String id, boolean dark) {
        return LOOKS.get(id).keys[dark ? 1 : 0];
    }

    static q0 palette(String id, boolean dark) {
        int[] c = colours(id, dark);
        int[] keys = patternKeys(id, dark);
        List<Long> list = new ArrayList<Long>();
        if (keys != null) {
            for (int k : keys) list.add(Long.valueOf(solid(k)));
        }
        g0 pattern = LOOKS.get(id).pattern;
        return d.C(dark, solid(c[0]), solid(c[1]), solid(c[2]), solid(c[3]), solid(c[4]), solid(c[5]), solid(c[6]),
                pattern != null ? pattern : g0.h, list);
    }

    private static long solid(int rgb) {
        return 0xFF000000L | rgb;
    }
}
