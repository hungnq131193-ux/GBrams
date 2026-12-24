package com.bramsgboard.mod;

import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

/**
 * Sound wave drawn in place of Gboard's light bar behind the Rambler widget. Gboard's own frame loop keeps
 * calling draw() while the bar is active, so nothing here schedules frames; nothing is allocated per frame.
 */
public final class GBramsRamblerWave {
    private GBramsRamblerWave() {}

    public static final String KEY_STYLE = "rambler_wave_style";
    public static final String KEY_COLOR = "rambler_wave_color";
    public static final int STOCK = 0;
    public static final int BARS = 1;
    public static final int DOTS = 2;
    public static final int SMOOTH = 3;
    public static final String[] STYLE_LABELS = {"Gốc", "Cột", "Chấm", "Sóng"};
    public static final String[] COLOR_LABELS = {"Google", "Xanh", "Tím", "Cam"};
    private static final int[][] COLORS = {
            {0xFF4285F4, 0xFFEA4335, 0xFFFBBC05, 0xFF34A853},
            {0xFF0A84FF, 0xFF64D2FF, 0xFF30D5C8, 0xFF0A84FF},
            {0xFF5E5CE6, 0xFFBF5AF2, 0xFFFF6EB4, 0xFF5E5CE6},
            {0xFFFF9F0A, 0xFFFF6B3D, 0xFFFF375F, 0xFFFF9F0A}
    };

    private static volatile int sStyle = BARS;
    private static volatile int sColor;
    private static volatile float sTarget;

    // UI thread only
    private static final Paint PAINT = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final Path PATH = new Path();
    private static float sLevel;
    private static long sLastNs;
    private static float sPhase;
    private static int sShaderLeft;
    private static int sShaderWidth;
    private static int sShaderColor = -1;

    static void configure(SharedPreferences sp) {
        sStyle = clamp(sp.getInt(KEY_STYLE, BARS), STYLE_LABELS.length);
        sColor = clamp(sp.getInt(KEY_COLOR, 0), COLOR_LABELS.length);
    }

    private static int clamp(int v, int n) {
        return v < 0 || v >= n ? 0 : v;
    }

    /**
     * Gboard sets its light bar (class fkl, which draw() hooks) as the background of the Rambler header, so
     * themes that clear stock backgrounds must leave it alone or the wave vanishes after a flash.
     */
    static boolean isWave(Drawable d) {
        return d != null && isWaveClass(d.getClass().getName());
    }

    static boolean isWaveClass(String name) {
        return "fkl".equals(name);
    }

    /** Microphone level from Gboard, about 0..100. */
    public static void onLevel(int level) {
        sTarget = Math.max(0f, Math.min(1f, level / 100f));
    }

    /** @return true when the wave was drawn and Gboard's light bar must be skipped */
    public static boolean draw(Drawable host, Canvas c, boolean processing, boolean leaving) {
        int style = sStyle;
        if (style == STOCK) return false;
        try {
            Rect b = host.getBounds();
            if (b.width() <= 0 || b.height() <= 0) return false;
            long now = System.nanoTime();
            float dt = Math.min(0.05f, Math.max(0f, (now - sLastNs) / 1e9f));
            boolean fresh = now - sLastNs > 400_000_000L;
            sLastNs = now;
            if (fresh) {
                sLevel = 0f;
                sTarget = 0f;
            }
            float want = leaving ? 0f : (processing ? 0.28f : sTarget);
            sLevel += (want - sLevel) * Math.min(1f, dt * (want > sLevel ? 14f : 6f));
            sPhase += dt * (processing ? 7f : 4.5f);
            if (sPhase > 6283.1855f) sPhase -= 6283.1855f; // whole turns, keeps the sines continuous

            // Buttons sit at both ends of the bar.
            float dp = android.content.res.Resources.getSystem().getDisplayMetrics().density;
            float inset = Math.min(56f * dp, b.width() * 0.2f);
            float left = b.left + inset;
            float width = b.width() - 2f * inset;
            if (sShaderWidth != b.width() || sShaderLeft != b.left || sShaderColor != sColor) {
                sShaderWidth = b.width();
                sShaderLeft = b.left;
                sShaderColor = sColor;
                PAINT.setShader(new LinearGradient(
                        left, 0f, left + width, 0f, COLORS[sColor], null, Shader.TileMode.CLAMP));
            }
            float cy = b.exactCenterY();
            float maxHalf = Math.min(b.height() * 0.36f, 18f * dp);
            PAINT.setAlpha(255);
            if (style == SMOOTH) {
                drawSmooth(c, left, width, cy, maxHalf, dp);
            } else {
                drawColumns(c, left, width, cy, maxHalf, dp, style == DOTS);
            }
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    private static void drawColumns(Canvas c, float left, float width, float cy, float maxHalf, float dp, boolean dots) {
        float step = (dots ? 7f : 6f) * dp;
        int n = Math.max(3, (int) (width / step));
        float x = left + (width - (n - 1) * step) / 2f;
        PAINT.setStyle(dots ? Paint.Style.FILL : Paint.Style.STROKE);
        PAINT.setStrokeCap(Paint.Cap.ROUND);
        PAINT.setStrokeWidth(3f * dp);
        for (int i = 0; i < n; i++, x += step) {
            float h = columnHeight(i, n, sPhase, sLevel);
            if (dots) {
                c.drawCircle(x, cy, (1.2f + 2f * h) * dp, PAINT);
            } else {
                float half = Math.max(0.5f * dp, h * maxHalf);
                c.drawLine(x, cy - half, x, cy + half, PAINT);
            }
        }
    }

    private static void drawSmooth(Canvas c, float left, float width, float cy, float maxHalf, float dp) {
        PAINT.setStyle(Paint.Style.STROKE);
        PAINT.setStrokeCap(Paint.Cap.ROUND);
        int seg = Math.max(12, (int) (width / (4f * dp)));
        for (int k = 0; k < 3; k++) {
            PATH.rewind();
            float amp = maxHalf * (0.06f + 0.94f * sLevel) * (1f - 0.3f * k);
            for (int i = 0; i <= seg; i++) {
                float t = i / (float) seg;
                float y = cy + amp * envelope(t) * (float) Math.sin(t * (9f + 3f * k) - sPhase * (1f + 0.25f * k));
                if (i == 0) PATH.moveTo(left, y); else PATH.lineTo(left + t * width, y);
            }
            PAINT.setStrokeWidth((k == 0 ? 2.6f : 1.6f) * dp);
            PAINT.setAlpha(k == 0 ? 255 : (k == 1 ? 150 : 90));
            c.drawPath(PATH, PAINT);
        }
        PAINT.setAlpha(255);
    }

    /** 0 at both ends, 1 in the middle. */
    static float envelope(float t) {
        return (float) Math.sin(Math.PI * Math.max(0f, Math.min(1f, t)));
    }

    /** Height 0..1 of one column: a small idle ripple plus the voice level. */
    static float columnHeight(int i, int n, float phase, float level) {
        float t = n > 1 ? i / (float) (n - 1) : 0.5f;
        float ripple = 0.5f + 0.25f * (float) Math.sin(i * 0.55f - phase) + 0.25f * (float) Math.sin(i * 1.27f + phase * 1.6f);
        return (0.08f + 0.92f * level) * (0.25f + 0.75f * ripple) * (0.35f + 0.65f * envelope(t));
    }
}
