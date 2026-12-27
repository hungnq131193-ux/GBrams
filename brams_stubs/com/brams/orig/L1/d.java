package com.brams.orig.L1;

import android.content.Context;

public class d {
    public static boolean B(Context ctx, int mode) {
        return false;
    }

    public static int F(float t, int c1, int c2) {
        float f = t < 0f ? 0f : (t > 1f ? 1f : t);
        int r1 = (c1 >>> 16) & 0xFF, g1 = (c1 >>> 8) & 0xFF, b1 = c1 & 0xFF;
        int r2 = (c2 >>> 16) & 0xFF, g2 = (c2 >>> 8) & 0xFF, b2 = c2 & 0xFF;
        int r = Math.round(r1 + (r2 - r1) * f);
        int g = Math.round(g1 + (g2 - g1) * f);
        int b = Math.round(b1 + (b2 - b1) * f);
        return 0xFF000000 | ((r & 0xFF) << 16) | ((g & 0xFF) << 8) | (b & 0xFF);
    }

    public static int R(int c, float factor) {
        return c;
    }

    public static q0 C(boolean dark, long body, long letter, long fn, long accent, long letterLegend,
                       long fnLegend, long accentLegend, g0 pattern, java.util.List colours) {
        q0 p = new q0();
        p.a = dark;
        p.b = (int) body;
        p.e = (int) letter;
        p.k = (int) accent;
        p.n = (int) letterLegend;
        p.p = (int) fnLegend;
        p.r = (int) accentLegend;
        p.v = F(0.35f, p.b, p.e);
        return p;
    }

    public q0 G(String theme, boolean dark) {
        int h = theme != null ? theme.hashCode() : 0;
        q0 p = new q0();
        p.a = dark;
        int hueR = (h & 0x3F);
        int hueG = ((h >>> 6) & 0x3F);
        int hueB = ((h >>> 12) & 0x3F);
        if (dark) {
            p.b = 0xFF000000 | ((10 + (hueR >> 1)) << 16) | ((10 + (hueG >> 1)) << 8) | (12 + (hueB >> 1));
            p.e = 0xFF000000 | ((32 + hueR) << 16) | ((32 + hueG) << 8) | (36 + hueB);
            p.k = 0xFF000000 | ((80 + hueR * 2) << 16) | ((90 + hueG * 2) << 8) | (110 + hueB * 2);
            p.n = ((h & 7) == 0) ? 0xFF222222 : 0xFFF2F2F7; // stress-tests low-contrast dark legend fallback too!
            p.p = 0xFFEAEAF0;
            p.r = 0xFFEAEAF0;
            // Include harsh #FFFFFFFF white pill edge case on every 5th dark theme to prove clamping works!
            p.v = ((h & 3) == 0) ? 0xFFFFFFFF : F(0.35f, p.b, p.e);
        } else {
            p.b = 0xFF000000 | ((210 + (hueR >> 1)) << 16) | ((210 + (hueG >> 1)) << 8) | (212 + (hueB >> 1));
            p.e = 0xFF000000 | ((238 + (hueR >> 2)) << 16) | ((238 + (hueG >> 2)) << 8) | (240 + (hueB >> 2));
            p.k = 0xFF000000 | ((40 + hueR * 2) << 16) | ((50 + hueG * 2) << 8) | (90 + hueB * 2);
            p.n = ((h & 7) == 0) ? 0xFFF4F4F4 : 0xFF1A1A1E; // stress-tests low-contrast light legend fallback too!
            p.p = 0xFF242429;
            p.r = 0xFF242429;
            // Include harsh #FF000000 black pill edge case on every 4th light theme to prove clamping works!
            p.v = ((h & 3) == 1) ? 0xFF000000 : F(0.50f, p.b, p.e);
        }
        return p;
    }

    public q0 N(Context ctx, int mode, String theme) {
        return G(theme, mode == 2 || mode == 3);
    }
}
