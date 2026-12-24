package com.bramsgboard.mod;

import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.RuntimeShader;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.view.View;

import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Clear glass for the settings: every pane shows the part of the backdrop that lies behind it, bent at its edge like
 * a lens and slightly enlarged inside, under a thin tint. Behind text the picture is a little out of focus.
 */
final class GBramsGlass {
    private GBramsGlass() {}

    /** The backdrop, one bitmap pixel per {@code SCALE} screen pixels. */
    static final int SCALE = 3;
    private static final int SOFT = 5;
    private static BitmapShader sArt;
    private static BitmapShader sSoft;
    private static String sArtKey;
    private static int sArtVersion;
    private static final Set<Pane> PANES = Collections.newSetFromMap(new WeakHashMap<Pane, Boolean>());

    private static void setArt(int w, int h, boolean dark) {
        String key = w + "x" + h + dark;
        if (key.equals(sArtKey)) return;
        sArtKey = key;
        int[] px = GBramsGlassArt.paint(w, h, dark);
        sArt = shader(px, w, h, SCALE);
        sSoft = shader(GBramsGlassArt.soften(px, w, h, SOFT), (w + SOFT - 1) / SOFT, (h + SOFT - 1) / SOFT, SCALE * SOFT);
        sArtVersion++;
    }

    private static BitmapShader shader(int[] px, int w, int h, int scale) {
        BitmapShader s = new BitmapShader(Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888),
                Shader.TileMode.MIRROR, Shader.TileMode.MIRROR);
        if (Build.VERSION.SDK_INT >= 33) s.setFilterMode(BitmapShader.FILTER_MODE_LINEAR);
        Matrix m = new Matrix();
        m.setScale(scale, scale);
        s.setLocalMatrix(m);
        return s;
    }

    /** Before each frame: panes that moved over the backdrop have something else behind them. */
    static void sync() {
        for (Pane pane : PANES) pane.followHost();
    }

    private static final String LENS =
            "uniform shader art;"
            + "uniform shader soft;"
            + "uniform float2 uAt;"
            + "uniform float4 uBox;"
            + "uniform float uCorner;"
            + "uniform float uDp;"
            + "uniform float uBend;"
            + "uniform float uEdge;"
            + "uniform float uRim;"
            + "uniform float uHaze;"
            + "uniform float uZoom;"
            + "uniform float4 uTint;"
            + "float edge(float2 p) {"
            + "  float2 h = (uBox.zw - uBox.xy) * 0.5;"
            + "  float2 a = abs(p - (uBox.xy + uBox.zw) * 0.5) - h + uCorner;"
            + "  return length(max(a, float2(0.0))) + min(max(a.x, a.y), 0.0) - uCorner;"
            + "}"
            + "half4 main(float2 p) {"
            + "  float d = edge(p);"
            + "  float cover = clamp(0.5 - d, 0.0, 1.0);"
            + "  if (cover <= 0.0) return half4(0.0);"
            + "  float t = clamp(1.0 + d / uEdge, 0.0, 1.0);"
            // The body of the pane is a weak magnifier, so lines behind it break at the edge.
            + "  float2 q = p - (p - (uBox.xy + uBox.zw) * 0.5) * uZoom + uAt;"
            + "  float3 c;"
            + "  float shine = 0.0;"
            + "  if (t > 0.0) {"
            + "    float2 n = float2(edge(p + float2(1.0, 0.0)) - d, edge(p + float2(0.0, 1.0)) - d);"
            + "    n /= max(length(n), 0.001);"
            // A lens turns the picture round near its rim, a little differently for each colour.
            + "    float k = (1.0 - sqrt(max(1.0 - t * t, 0.0))) * uBend;"
            + "    c = float3(art.eval(q - n * k * 1.12).r, art.eval(q - n * k).g, art.eval(q - n * k * 0.88).b);"
            + "    c = mix(c, float3(soft.eval(q - n * k).rgb), uHaze * (1.0 - smoothstep(0.0, 0.45, t)));"
            + "    float facing = abs(dot(n, float2(-0.6, -0.8)));"
            + "    float line = (d + 0.7 * uDp) / (0.55 * uDp);"
            + "    shine = exp(-line * line) * mix(0.28, 1.0, facing * facing) + 0.20 * t * t * t * t * facing;"
            + "  } else {"
            + "    c = mix(float3(art.eval(q).rgb), float3(soft.eval(q).rgb), uHaze);"
            + "  }"
            + "  c = mix(c, uTint.rgb, uTint.a * (1.0 - 0.75 * t * t));"
            + "  c = mix(c, float3(1.0), clamp(shine * uRim, 0.0, 1.0));"
            + "  return half4(half3(c * cover), half(cover));"
            + "}";

    static final class Pane extends Drawable {
        private final AppleHigUi.HigPalette p;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint edge = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF box = new RectF();
        private final int[] at = new int[2];
        private final int[] drawnAt = {Integer.MIN_VALUE, 0};
        private final float cornerDp;
        private final Object lens;
        private int version = -1;
        private int tint;
        private float bendDp = 46f;
        private float haze = 0.7f;

        /** {@code cornerDp} above half the height gives a capsule. */
        Pane(AppleHigUi.HigPalette p, float cornerDp, int tint) {
            this.p = p;
            this.cornerDp = cornerDp;
            this.tint = tint;
            this.lens = Build.VERSION.SDK_INT >= 33 ? newLens() : null;
            edge.setStyle(Paint.Style.STROKE);
            edge.setStrokeWidth(p.dp);
            PANES.add(this);
        }

        /** A small control: all lens, nothing out of focus. */
        Pane bend(float dp) {
            bendDp = dp;
            haze = 0f;
            return this;
        }

        private static Object newLens() {
            try {
                return new RuntimeShader(LENS);
            } catch (RuntimeException e) {
                GBramsCrashLog.note("glass shader", e);
                return null;
            }
        }

        private View host() {
            Callback c = getCallback();
            return c instanceof View ? (View) c : null;
        }

        void followHost() {
            View v = host();
            if (v == null || !v.isShown()) return;
            v.getLocationInWindow(at);
            if (at[0] != drawnAt[0] || at[1] != drawnAt[1] || version != sArtVersion) v.invalidate();
        }

        @Override
        public void draw(Canvas canvas) {
            box.set(getBounds());
            draw(canvas, box, host());
        }

        /** Draws the pane at {@code r} inside {@code v}. */
        void draw(Canvas canvas, RectF r, View v) {
            if (r.isEmpty()) return;
            float corner = Math.min(cornerDp * p.dp, Math.min(r.width(), r.height()) * 0.5f);
            if (v != null) v.getLocationInWindow(at);
            drawnAt[0] = at[0];
            drawnAt[1] = at[1];
            if (lens != null && sArt != null && canvas.isHardwareAccelerated()) {
                lens(r, corner);
                canvas.drawRect(r, paint);
                return;
            }
            // Before Android 13, or into a plain bitmap, there are no shaders: tint and a lit edge over the backdrop itself.
            paint.setShader(null);
            paint.setColor(tint);
            canvas.drawRoundRect(r, corner, corner, paint);
            float h = p.dp * 0.5f;
            int hi = p.dark ? 0x73FFFFFF : 0xE6FFFFFF;
            edge.setShader(new LinearGradient(r.left, r.top, r.right, r.bottom,
                    new int[]{hi, 0x1FFFFFFF, 0x1FFFFFFF, hi}, null, Shader.TileMode.CLAMP));
            canvas.drawRoundRect(r.left + h, r.top + h, r.right - h, r.bottom - h, corner, corner, edge);
        }

        private void lens(RectF r, float corner) {
            RuntimeShader s = (RuntimeShader) lens;
            if (version != sArtVersion) {
                version = sArtVersion;
                s.setInputShader("art", sArt);
                s.setInputShader("soft", sSoft);
                s.setFloatUniform("uDp", p.dp);
                s.setFloatUniform("uRim", p.dark ? 0.80f : 1f);
            }
            s.setFloatUniform("uAt", at[0], at[1]);
            s.setFloatUniform("uBox", r.left, r.top, r.right, r.bottom);
            s.setFloatUniform("uCorner", corner);
            s.setFloatUniform("uBend", bendDp * p.dp);
            s.setFloatUniform("uHaze", haze);
            s.setFloatUniform("uZoom", 0.10f);
            s.setFloatUniform("uEdge", Math.min(26f * p.dp, Math.min(r.width(), r.height()) * 0.5f));
            s.setFloatUniform("uTint", Color.red(tint) / 255f, Color.green(tint) / 255f, Color.blue(tint) / 255f, Color.alpha(tint) / 255f);
            paint.setShader(s);
        }

        @Override
        public void setAlpha(int alpha) {}

        @Override
        public void setColorFilter(ColorFilter cf) {}

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }

    /** The window background. */
    static final class Backdrop extends Drawable {
        private final AppleHigUi.HigPalette p;
        private final Paint paint = new Paint();
        private int w;
        private int h;

        Backdrop(AppleHigUi.HigPalette p) {
            this.p = p;
        }

        @Override
        protected void onBoundsChange(Rect b) {
            int nw = Math.max(1, (b.width() + SCALE - 1) / SCALE);
            int nh = Math.max(1, (b.height() + SCALE - 1) / SCALE);
            if (b.isEmpty() || (nw == w && nh == h)) return;
            w = nw;
            h = nh;
            setArt(w, h, p.dark);
            paint.setShader(sArt);
            paint.setFilterBitmap(true);
            paint.setDither(true);
        }

        @Override
        public void draw(Canvas canvas) {
            if (paint.getShader() == null) canvas.drawColor(p.bg);
            else canvas.drawRect(getBounds(), paint);
        }

        @Override
        public void setAlpha(int alpha) {}

        @Override
        public void setColorFilter(ColorFilter cf) {}

        @Override
        public int getOpacity() {
            return PixelFormat.OPAQUE;
        }
    }
}
