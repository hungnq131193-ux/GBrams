package com.liquidglass.kb;

/**
 * The waves drawn under the Liquid keys on phones without system glass: layered swells, each with a thin lit crest for the
 * keys to bend. Pure maths, no Android.
 */
public final class WaveArt {
    private WaveArt() {}

    private static final int[] DARK = {
            0x0A1428, 0x0C2347, 0x0F3560, 0x114570, 0x124E77, 0x1B4C68, 0x5E3524, 0x3B2A3A, 0x16304F, 0x0C2347};
    private static final int[] LIGHT = {
            0xEAF3FC, 0xD5E7F8, 0xBCD9F3, 0xA3CBEE, 0xC4DDF2, 0xE4EDF6, 0xFBDCC6, 0xEFE3E4, 0xCFE1F3, 0xBCD9F3};

    /** Layer colours from the back to the front, as a row of opaque pixels. */
    static int[] colours(boolean dark) {
        int[] c = (dark ? DARK : LIGHT).clone();
        for (int i = 0; i < c.length; i++) c[i] |= 0xFF000000;
        return c;
    }

    static double glow(boolean dark) {
        return dark ? 0.22 : 0.85;
    }

    /**
     * A square of opaque ARGB pixels; its side is the width of the keyboard. {@code phase} runs from 0 to 2π and joins up
     * again there; {@code soft} from 0 (sharp) to 1 (seen through frosted glass). WaveGlass.SEA is the same picture for the
     * GPU: change both together.
     */
    public static int[] paint(int n, boolean dark, double phase, double soft) {
        int[] c = dark ? DARK : LIGHT;
        double edge = 0.0015 + 0.0135 * soft;
        double line = 0.005 + 0.015 * soft;
        double[][] crest = new double[c.length][n];
        double[][] glint = new double[c.length][n];
        for (int i = 1; i < c.length; i++) {
            for (int x = 0; x < n; x++) {
                double u = (x + 0.5) / n;
                crest[i][x] = 0.02 + 0.105 * i
                        + (0.045 + 0.006 * i) * Math.sin(u * (5.2 + 0.7 * i) + i * 1.9 - (3 + i / 2) * phase)
                        + 0.018 * Math.sin(u * (13 - i) + i * 2.7 + (4 + i % 3) * phase);
                glint[i][x] = glow(dark) * (1.0 - 0.75 * soft) * (0.65 + 0.35 * Math.sin(u * 6.0 + i * 2.1 - 7 * phase));
            }
        }
        int[] out = new int[n * n];
        for (int y = 0; y < n; y++) {
            double v = (y + 0.5) / n;
            for (int x = 0; x < n; x++) {
                int col = mix(c[0], c[1], Math.min(1.0, v / 0.72));
                for (int i = 1; i < c.length; i++) {
                    double d = v - crest[i][x];
                    if (d < -edge) continue;
                    int f = mix(c[i], c[i - 1], smooth(d / 0.16) * 0.85);
                    f = mix(f, 0xFFFFFF, glint[i][x] * Math.exp(-d * d / (line * line)));
                    col = mix(col, f, smooth((d + edge) / (2.0 * edge)));
                }
                out[y * n + x] = 0xFF000000 | col;
            }
        }
        return out;
    }

    /** The flat colour a third of the way down, shown until the waves are painted. */
    static int plain(boolean dark) {
        return 0xFF000000 | (dark ? DARK : LIGHT)[2];
    }

    private static double smooth(double t) {
        double x = Math.max(0.0, Math.min(1.0, t));
        return x * x * (3.0 - 2.0 * x);
    }

    private static int mix(int a, int b, double t) {
        int out = 0;
        for (int sh = 16; sh >= 0; sh -= 8) {
            int p = a >> sh & 255;
            out |= (int) Math.round(p + ((b >> sh & 255) - p) * t) << sh;
        }
        return out;
    }
}
