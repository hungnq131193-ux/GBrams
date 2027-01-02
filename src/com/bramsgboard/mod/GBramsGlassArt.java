package com.bramsgboard.mod;

import java.util.function.IntConsumer;
import java.util.stream.IntStream;

/**
 * The picture behind the settings glass: a pale honeycomb with five flowing lines, each on a soft shadow.
 * A lens only shows when there are sharp lines behind it to bend. Pure maths, no Android.
 */
final class GBramsGlassArt {
    private GBramsGlassArt() {}

    /** Everything below is laid out on a sheet of this size, which covers the window and is cut at its sides. */
    private static final float SHEET_W = 1080f;
    private static final float SHEET_H = 2400f;

    /** Light on a grid of four columns, top to bottom. */
    private static final int[] LIGHT = {
        0xFBF1CF, 0xF0F4DF, 0xDBF1F3, 0xD4F3FB,
        0xFAF5DA, 0xEBF2E6, 0xCFF2F6, 0xC1EFF9,
        0xFAFCF4, 0xF4FCF9, 0xE6F9F7, 0xCEF5F6,
        0xF5FBFC, 0xEFFBFA, 0xDDFBF6, 0xCEFAF1,
        0xE5F3FA, 0xDDF2F7, 0xD4F8F6, 0xC5F2EC,
        0xCAE5FC, 0xC5E5F9, 0xCFF2FD, 0xCFF2FB,
        0xD0E7FB, 0xD1EDFF, 0xD1F0FE, 0xD5F4FE};
    /** How strongly the honeycomb shows, on the same kind of grid. */
    private static final int[] NET = {
        5, 8, 30, 45,
        10, 14, 42, 45,
        24, 22, 38, 33,
        18, 38, 45, 22,
        24, 45, 28, 15,
        35, 40, 20, 12,
        42, 42, 18, 10};
    private static final int NET_TOP = 0x46B4DC;
    private static final int NET_LOW = 0x46B09A;

    /** Height of each line at every 120 units across. */
    private static final int[][] LINES = {
        {458, 473, 437, 369, 291, 215, 145, 79, 21, -25},
        {603, 561, 548, 564, 602, 651, 677, 657, 568, 418},
        {1500, 1380, 1206, 1023, 879, 819, 852, 941, 1028, 1069},
        {1764, 1677, 1624, 1620, 1668, 1740, 1781, 1750, 1633, 1467},
        {2244, 2158, 2056, 1949, 1856, 1792, 1769, 1787, 1823, 1858}};
    private static final int[] INK = {0xF2C14E, 0x3FAEE0, 0x3DBB93, 0x5A92EA, 0x46C3DA};
    /** What the shadow takes from red, green and blue. */
    private static final int[][] SHADOW = {{8, 11, 21}, {30, 18, 11}, {31, 18, 22}, {20, 17, 8}, {14, 8, 9}};
    private static final float SHADOW_WIDE = 70f;
    /** Lines 1 to 3 run in a bundle; the gap between its threads above and below changes on the way. */
    private static final int[] GAP_UP = {17, 17, 16, 13, 6, 5, 7, 10, 15, 15};
    private static final int[] GAP_LOW = {18, 15, 11, 7, 5, 6, 9, 13, 17, 18};
    private static final float[] THREAD = {0.34f, 0.22f, 0.12f};

    /** Dots in the middle of some cells: column and half row. */
    private static final int[] BLUE_DOTS = {9, 3, 8, 8, 12, 12, 7, 15, 11, 19, 6, 20, 10, 24, 5, 27, 0, 28, 4, 32, 3, 39, 2, 44};
    private static final int[] GREEN_DOTS = {
        7, 1, 6, 6, 11, 5, 10, 10, 9, 17, 8, 22, 3, 25, 12, 26, 7, 29, 2, 30, 6, 34, 1, 37, 5, 41, 0, 42, 4, 46};
    private static final int DOT_BLUE = 0x6FC4EA;
    private static final int DOT_GREEN = 0x6CCBB0;

    private static final float CELL_X = 90f;
    private static final float CELL_Y = 103.92f;

    /** Opaque ARGB pixels, row by row. */
    static int[] paint(final int w, final int h) {
        final int[] out = new int[w * h];
        final float unit = Math.min(SHEET_W / w, SHEET_H / h);
        final float left = (SHEET_W - w * unit) * 0.5f;
        final float top = (SHEET_H - h * unit) * 0.5f;
        final float[][] line = new float[LINES.length][w];
        final float[][] steep = new float[LINES.length][w];
        for (int i = 0; i < LINES.length; i++) {
            for (int x = 0; x < w; x++) {
                float at = left + (x + 0.5f) * unit;
                line[i][x] = curve(LINES[i], at);
                float slope = (curve(LINES[i], at + 2f) - curve(LINES[i], at - 2f)) * 0.25f;
                steep[i][x] = (float) Math.sqrt(1f + slope * slope);
            }
        }
        IntStream.range(0, h).parallel().forEach(new IntConsumer() {
            @Override
            public void accept(int y) {
                float v = top + (y + 0.5f) * unit;
                float row = Math.max(0f, Math.min(5.9999f, v / SHEET_H * 6f));
                int r = (int) row;
                float down = smooth(row - r);
                int net = mix(NET_TOP, NET_LOW, smooth((v - 700f) / 800f));
                for (int x = 0; x < w; x++) {
                    float u = left + (x + 0.5f) * unit;
                    float col = Math.max(0f, Math.min(2.9999f, u / SHEET_W * 3f));
                    int k = (int) col;
                    float across = smooth(col - k);
                    int a = r * 4 + k;
                    int c = mix(mix(LIGHT[a], LIGHT[a + 1], across), mix(LIGHT[a + 4], LIGHT[a + 5], across), down);
                    float red = c >> 16 & 255, green = c >> 8 & 255, blue = c & 255;
                    for (int i = 0; i < LINES.length; i++) {
                        float d = (v - line[i][x]) / steep[i][x] / SHADOW_WIDE;
                        if (d * d > 9f) continue;
                        float s = (float) Math.exp(-0.5f * d * d);
                        red -= SHADOW[i][0] * s;
                        green -= SHADOW[i][1] * s;
                        blue -= SHADOW[i][2] * s;
                    }
                    c = (int) red << 16 | (int) green << 8 | (int) blue;
                    float wall = cover(wall(u, v), 1.5f, unit);
                    if (wall > 0f) {
                        float deep = (NET[a] + (NET[a + 1] - NET[a]) * across) * (1f - down)
                                + (NET[a + 4] + (NET[a + 5] - NET[a + 4]) * across) * down;
                        c = mix(c, net, wall * deep / 210f);
                    }
                    out[y * w + x] = 0xFF000000 | c;
                }
            }
        });
        dots(out, w, h, BLUE_DOTS, DOT_BLUE, left, top, unit);
        dots(out, w, h, GREEN_DOTS, DOT_GREEN, left, top, unit);
        for (int i = 0; i < LINES.length; i++) {
            for (int x = 0; x < w; x++) {
                float at = left + (x + 0.5f) * unit;
                if (i >= 1 && i <= 3) {
                    float up = curve(GAP_UP, at);
                    float low = curve(GAP_LOW, at);
                    for (int n = 1; n <= THREAD.length; n++) {
                        stroke(out, w, h, x, (line[i][x] - n * up - top) / unit, steep[i][x], 0.9f, unit, INK[i], THREAD[n - 1]);
                        stroke(out, w, h, x, (line[i][x] + n * low - top) / unit, steep[i][x], 0.9f, unit, INK[i], THREAD[n - 1]);
                    }
                }
                stroke(out, w, h, x, (line[i][x] - top) / unit, steep[i][x], 1.6f, unit, INK[i], 0.85f);
            }
        }
        return out;
    }

    private static void dots(int[] out, int w, int h, int[] cells, int ink, float left, float top, float unit) {
        for (int i = 0; i < cells.length; i += 2) {
            float cx = (cells[i] * CELL_X - left) / unit;
            float cy = (cells[i + 1] * CELL_Y * 0.5f - top) / unit;
            float reach = 5.5f / unit + 1f;
            for (int y = Math.max(0, (int) (cy - reach)); y <= Math.min(h - 1, (int) (cy + reach)); y++) {
                for (int x = Math.max(0, (int) (cx - reach)); x <= Math.min(w - 1, (int) (cx + reach)); x++) {
                    float d = (float) Math.hypot(x + 0.5f - cx, y + 0.5f - cy) * unit;
                    blend(out, y * w + x, ink, cover(d, 5.5f, unit) * 0.7f);
                }
            }
        }
    }

    /** One column of a line: {@code half} is half its thickness, measured across it. */
    private static void stroke(int[] out, int w, int h, int x, float y, float steep, float half, float unit, int ink, float alpha) {
        float reach = (half / unit + 1f) * steep;
        for (int j = Math.max(0, (int) (y - reach)); j <= Math.min(h - 1, (int) (y + reach)); j++) {
            blend(out, j * w + x, ink, alpha * cover(Math.abs(j + 0.5f - y) / steep * unit, half, unit));
        }
    }

    /** How much of a pixel lies within {@code half} of the middle of a line {@code d} away. */
    private static float cover(float d, float half, float unit) {
        return Math.max(0f, Math.min(Math.min(1f, 2f * half / unit), (half - d) / unit + 0.5f));
    }

    private static void blend(int[] out, int at, int ink, float t) {
        if (t > 0f) out[at] = 0xFF000000 | mix(out[at], ink, t);
    }

    /** Distance to the nearest wall of the honeycomb. */
    private static float wall(float x, float y) {
        int c = (int) Math.floor(x / CELL_X);
        float best = -1f;
        for (int i = c; i <= c + 1; i++) {
            float shift = (i & 1) == 0 ? 0f : 0.5f;
            float dx = Math.abs(x - i * CELL_X);
            float dy = Math.abs(y - (Math.round(y / CELL_Y - shift) + shift) * CELL_Y);
            best = Math.max(best, CELL_Y * 0.5f - Math.max(dy, dx * 0.866f + dy * 0.5f));
        }
        return Math.abs(best);
    }

    /** A smooth curve through points 120 units apart. */
    private static float curve(int[] k, float x) {
        float t = x / 120f;
        int i = Math.max(0, Math.min(k.length - 2, (int) Math.floor(t)));
        float f = t - i;
        float b = k[i], c = k[i + 1];
        float a = i > 0 ? k[i - 1] : 2f * b - c;
        float d = i + 2 < k.length ? k[i + 2] : 2f * c - b;
        return b + 0.5f * f * (c - a + f * (2f * a - 5f * b + 4f * c - d + f * (3f * (b - c) + d - a)));
    }

    private static float smooth(float t) {
        float x = Math.max(0f, Math.min(1f, t));
        return x * x * (3f - 2f * x);
    }

    private static int mix(int a, int b, float t) {
        int out = 0;
        for (int sh = 16; sh >= 0; sh -= 8) {
            int p = a >> sh & 255;
            out |= Math.round(p + ((b >> sh & 255) - p) * t) << sh;
        }
        return out;
    }
}
