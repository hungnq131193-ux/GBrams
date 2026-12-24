package com.bramsgboard.mod;

import java.util.function.IntConsumer;
import java.util.stream.IntStream;

/**
 * The picture behind the settings glass: pleated ribbons with crisp edges, deep blue with one amber glow. A lens only shows
 * when there are sharp lines behind it to bend. Pure maths, no Android.
 */
final class GBramsGlassArt {
    private GBramsGlassArt() {}

    /** From the shadow of a pleat to its lit edge, for the cool and the warm end of the picture. */
    private static final int[] NIGHT_COOL = {0x03060E, 0x071631, 0x0C3064, 0x1A5AA6};
    private static final int[] NIGHT_WARM = {0x0B0508, 0x2C1212, 0x642616, 0x9C3F1C};
    private static final int[] DAY_COOL = {0x9FC3E6, 0xBCD6EF, 0xDDEAF7, 0xFFFFFF};
    private static final int[] DAY_WARM = {0xF5BE9E, 0xF9D2BA, 0xFCE8DC, 0xFFFFFF};

    /** Opaque ARGB pixels, row by row. */
    static int[] paint(final int w, int h, boolean dark) {
        final int[] out = new int[w * h];
        final int[] cool = dark ? NIGHT_COOL : DAY_COOL;
        final int[] warm = dark ? NIGHT_WARM : DAY_WARM;
        IntStream.range(0, h).parallel().forEach(new IntConsumer() {
            @Override
            public void accept(int y) {
                double v = y / (double) w;
                for (int x = 0; x < w; x++) {
                    double u = x / (double) w;
                    // Pleats fan out and swing round like a turned ribbon.
                    double at = 0.95 * u + 0.55 * v + 0.34 * Math.sin(v * 2.7 + 0.4) + 0.16 * Math.sin(u * 2.6 - v * 1.7 + 2.0);
                    double f = at * 3.3;
                    f -= Math.floor(f);
                    // Light climbs across the pleat, then falls off a sharp edge.
                    double s = f < 0.965 ? Math.pow(f / 0.965, 1.9) : (1.0 - f) / 0.035;
                    double broad = 0.5 + 0.5 * Math.sin(at * 2.3 - v * 1.5 + 0.6);
                    double tone = s * (0.42 + 0.58 * broad);
                    double heat = smooth((Math.sin(v * 2.15 - u * 1.5 - 0.75) - 0.5) / 0.5) * 0.85;
                    out[y * w + x] = 0xFF000000 | mix(ramp(cool, tone), ramp(warm, tone), heat);
                }
            }
        });
        return out;
    }

    /** The same picture out of focus, {@code by} times smaller; drawn enlarged it hides detail behind text. */
    static int[] soften(int[] px, int w, int h, int by) {
        int sw = (w + by - 1) / by;
        int sh = (h + by - 1) / by;
        int[] out = new int[sw * sh];
        for (int y = 0; y < sh; y++) {
            for (int x = 0; x < sw; x++) {
                int r = 0, g = 0, b = 0, n = 0;
                for (int j = Math.max(0, (y - 1) * by); j < Math.min(h, (y + 2) * by); j++) {
                    for (int i = Math.max(0, (x - 1) * by); i < Math.min(w, (x + 2) * by); i++) {
                        int c = px[j * w + i];
                        r += c >> 16 & 255;
                        g += c >> 8 & 255;
                        b += c & 255;
                        n++;
                    }
                }
                out[y * sw + x] = 0xFF000000 | r / n << 16 | g / n << 8 | b / n;
            }
        }
        return out;
    }

    private static double smooth(double t) {
        double x = Math.max(0.0, Math.min(1.0, t));
        return x * x * (3.0 - 2.0 * x);
    }

    private static int ramp(int[] c, double t) {
        double x = Math.max(0.0, Math.min(0.9999, t)) * (c.length - 1);
        int i = (int) x;
        return mix(c[i], c[i + 1], x - i);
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
