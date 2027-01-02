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
import android.graphics.RenderEffect;
import android.graphics.RenderNode;
import android.graphics.RuntimeShader;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.view.View;

import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Clear water glass for the settings: every pane shows the part of the backdrop that lies behind it, untinted, a little
 * more vivid, and pulled inwards at its edge with a fringe of colour. Slow bands of light drift over the backdrop.
 */
final class GBramsGlass {
    private GBramsGlass() {}

    /** The backdrop, one bitmap pixel per {@code SCALE} screen pixels. */
    static final int SCALE = 2;
    private static BitmapShader sArt;
    private static String sArtKey;
    /** Goes up whenever the backdrop looks different: new picture or next step of the drifting light. */
    private static int sVersion;
    private static float sTime;
    private static float sWide = 1f;
    private static float sHigh = 1f;
    private static final Set<Pane> PANES = Collections.newSetFromMap(new WeakHashMap<Pane, Boolean>());
    private static final Set<Backdrop> BACKDROPS = Collections.newSetFromMap(new WeakHashMap<Backdrop, Boolean>());

    /** Paints the picture off the main thread; until it is there, panes and window show plain colours. */
    private static void setArt(final int w, final int h) {
        final String key = w + "x" + h;
        if (key.equals(sArtKey)) return;
        sArtKey = key;
        final Handler main = new Handler(Looper.getMainLooper());
        new Thread(new Runnable() {
            @Override
            public void run() {
                final Bitmap picture = Bitmap.createBitmap(GBramsGlassArt.paint(w, h), w, h, Bitmap.Config.ARGB_8888);
                main.post(new Runnable() {
                    @Override
                    public void run() {
                        if (!key.equals(sArtKey)) return;
                        BitmapShader s = new BitmapShader(picture, Shader.TileMode.MIRROR, Shader.TileMode.MIRROR);
                        if (Build.VERSION.SDK_INT >= 33) s.setFilterMode(BitmapShader.FILTER_MODE_LINEAR);
                        Matrix m = new Matrix();
                        m.setScale(SCALE, SCALE);
                        s.setLocalMatrix(m);
                        sArt = s;
                        sWide = w * SCALE;
                        sHigh = h * SCALE;
                        changed();
                    }
                });
            }
        }, "gbrams-backdrop").start();
    }

    private static void changed() {
        sVersion++;
        for (Backdrop b : BACKDROPS) b.invalidateSelf();
        sync();
    }

    /** Moves the drifting light on; the settings call this 12 times a second while they are on screen. */
    static void drift(float seconds) {
        sTime = seconds;
        if (sArt != null) changed();
    }

    /** Before each frame: panes that moved over the backdrop have something else behind them. */
    static void sync() {
        for (Pane pane : PANES) pane.followHost();
    }

    /** Colours {@code c}, seen at window position {@code p}, with the drifting light. */
    private static final String DRIFT =
            "uniform float2 uWindow;"
            + "uniform float uTime;"
            + "float3 drift(float3 c, float2 p) {"
            + "  float2 v = p / uWindow;"
            + "  float a = sin(3.8 * v.x + 0.42 * uTime + sin(2.6 * v.y - 0.25 * uTime));"
            + "  float b = cos(4.4 * v.y - 0.34 * uTime + cos(3.1 * v.x + 0.22 * uTime));"
            + "  float band = smoothstep(0.62, 0.96, 0.5 + 0.28 * a + 0.22 * b);"
            + "  return mix(c, mix(float3(0.02, 0.59, 0.41), float3(0.01, 0.52, 0.78), 0.5 + 0.5 * a), 0.16 * band);"
            + "}";

    static final String WATER =
            "uniform shader art;"
            + DRIFT
            + "half4 main(float2 p) { return half4(half3(drift(float3(art.eval(p).rgb), p)), 1.0); }";

    static final String LENS =
            "uniform shader art;"
            + DRIFT
            + "uniform float2 uAt;"
            + "uniform float4 uBox;"
            + "uniform float uCorner;"
            + "uniform float uDp;"
            + "uniform float uSize;"
            + "uniform float4 uTint;"
            + "uniform float uShadow;"
            + "float edge(float2 p) {"
            + "  float2 h = (uBox.zw - uBox.xy) * 0.5;"
            + "  float2 a = abs(p - (uBox.xy + uBox.zw) * 0.5) - h + uCorner;"
            + "  return length(max(a, float2(0.0))) + min(max(a.x, a.y), 0.0) - uCorner;"
            + "}"
            + "half4 main(float2 p) {"
            + "  float d = edge(p);"
            + "  float cover = clamp(0.5 - d, 0.0, 1.0);"
            // A thin shadow under the pane keeps its outline visible on a pale picture.
            + "  float under = uShadow * exp(-max(edge(p - float2(0.0, 0.8 * uDp)), 0.0) / (1.1 * uDp));"
            + "  if (cover <= 0.0) return half4(0.0, 0.0, 0.0, half(under));"
            + "  float bevel = min(0.34 * uSize, 24.0 * uDp);"
            + "  float2 n = float2(edge(p + float2(1.0, 0.0)) - edge(p - float2(1.0, 0.0)),"
            + "    edge(p + float2(0.0, 1.0)) - edge(p - float2(0.0, 1.0)));"
            + "  n /= max(length(n), 0.001);"
            // The rounded edge pulls the picture inwards, a little differently for each colour.
            + "  float k = pow(smoothstep(-bevel, 0.0, d), 1.55);"
            + "  float2 q = p + uAt - n * k * min(0.22 * uSize, 18.0 * uDp);"
            + "  float2 split = n * k * min(0.032 * uSize, 1.55 * uDp);"
            + "  float3 c = float3(art.eval(q + split).r, art.eval(q).g, art.eval(q - split).b);"
            + "  c = drift(c, q);"
            + "  c = mix(float3((c.r + c.g + c.b) / 3.0), c, 1.24);"
            + "  c = mix(c, uTint.rgb, uTint.a);"
            // Light falls from the upper left: bright rim there, a faint bounce and some shade opposite.
            + "  float facing = dot(n, float2(-0.552, -0.834));"
            + "  float lit = max(facing, 0.0);"
            + "  float away = max(-facing, 0.0);"
            + "  float rim = smoothstep(-0.24 * bevel, 0.0, d);"
            + "  float crest = smoothstep(-0.9 * uDp, 0.0, d);"
            + "  c += 0.19 * (rim * (0.08 + 0.92 * lit + 0.26 * away) + 0.36 * crest * lit);"
            + "  c -= float3(0.055, 0.032, 0.012) * rim * (0.35 + 0.5 * away);"
            + "  return half4(half3(clamp(c, 0.0, 1.0) * cover), half(max(cover, under)));"
            + "}";

    private static RuntimeShader compile(String code) {
        try {
            return new RuntimeShader(code);
        } catch (RuntimeException e) {
            GBramsCrashLog.note("glass shader", e);
            return null;
        }
    }

    private static void water(RuntimeShader s) {
        s.setInputShader("art", sArt);
        s.setFloatUniform("uWindow", sWide, sHigh);
        s.setFloatUniform("uTime", sTime);
    }

    private static void shape(RuntimeShader s, float l, float t, float r, float b, float corner, float dp, int tint) {
        s.setFloatUniform("uBox", l, t, r, b);
        s.setFloatUniform("uCorner", corner);
        s.setFloatUniform("uDp", dp);
        s.setFloatUniform("uSize", Math.min(r - l, b - t));
        s.setFloatUniform("uTint", Color.red(tint) / 255f, Color.green(tint) / 255f, Color.blue(tint) / 255f, Color.alpha(tint) / 255f);
    }

    static final class Pane extends Drawable {
        private final AppleHigUi.HigPalette p;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint edge = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF box = new RectF();
        private final int[] at = new int[2];
        private final int[] drawnAt = {Integer.MIN_VALUE, 0};
        private final float cornerDp;
        private final int tint;
        private final Object lens;
        private int version = -1;

        /** {@code cornerDp} above half the height gives a capsule. */
        Pane(AppleHigUi.HigPalette p, float cornerDp) {
            this(p, cornerDp, 0);
        }

        Pane(AppleHigUi.HigPalette p, float cornerDp, int tint) {
            this.p = p;
            this.cornerDp = cornerDp;
            this.tint = tint;
            this.lens = Build.VERSION.SDK_INT >= 33 ? compile(LENS) : null;
            edge.setStyle(Paint.Style.STROKE);
            edge.setStrokeWidth(p.dp);
            PANES.add(this);
        }

        private View host() {
            Callback c = getCallback();
            return c instanceof View ? (View) c : null;
        }

        void followHost() {
            View v = host();
            if (v == null || !v.isShown()) return;
            v.getLocationInWindow(at);
            if (at[0] != drawnAt[0] || at[1] != drawnAt[1] || version != sVersion) v.invalidate();
        }

        @Override
        public void draw(Canvas canvas) {
            // Room for the shadow inside the bounds of the view
            Rect b = getBounds();
            box.set(b.left + p.dp, b.top, b.right - p.dp, b.bottom - 2f * p.dp);
            draw(canvas, box, host());
        }

        /** Draws the pane at {@code r} inside {@code v}. */
        void draw(Canvas canvas, RectF r, View v) {
            if (r.isEmpty()) return;
            float corner = Math.min(cornerDp * p.dp, Math.min(r.width(), r.height()) * 0.5f);
            if (v != null) v.getLocationInWindow(at);
            drawnAt[0] = at[0];
            drawnAt[1] = at[1];
            version = sVersion;
            if (lens != null && sArt != null && canvas.isHardwareAccelerated()) {
                RuntimeShader s = (RuntimeShader) lens;
                water(s);
                shape(s, r.left, r.top, r.right, r.bottom, corner, p.dp, tint);
                s.setFloatUniform("uAt", at[0], at[1]);
                s.setFloatUniform("uShadow", tint == 0 ? 0.10f : 0f);
                paint.setColor(0xFF000000);
                paint.setShader(s);
                canvas.drawRect(r.left - p.dp, r.top, r.right + p.dp, r.bottom + 2f * p.dp, paint);
                return;
            }
            film(canvas, r, corner);
        }

        /** Before Android 13, or into a plain bitmap, there are no shaders: a white sheen and a lit edge. */
        private void film(Canvas canvas, RectF r, float corner) {
            paint.setColor(0xFF000000);
            paint.setShader(new LinearGradient(0f, r.top, 0f, r.bottom,
                    tint != 0 ? new int[]{tint, tint, tint} : new int[]{0x70FFFFFF, 0x18FFFFFF, 0x24BAE6FD}, null, Shader.TileMode.CLAMP));
            canvas.drawRoundRect(r, corner, corner, paint);
            float h = p.dp * 0.5f;
            edge.setShader(new LinearGradient(r.left, r.top, r.right, r.bottom,
                    new int[]{0xE6FFFFFF, 0x1FFFFFFF, 0x1FFFFFFF, 0xE6FFFFFF}, null, Shader.TileMode.CLAMP));
            canvas.drawRoundRect(r.left + h, r.top + h, r.right - h, r.bottom - h, corner, corner, edge);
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

    /** Glass over moving content: it bends the list that scrolls behind it, not only the backdrop. Android 13 and up. */
    static final class LivePane {
        /** The same lens over a recording that has the drifting light in it already; each point is a few samples, out of focus. */
        static final String LIVE_LENS = LENS
                .replace("float edge(", "half4 around(float2 p) {"
                        + "  float s = 2.2 * uDp;"
                        + "  half4 c = art.eval(p) * 2.0;"
                        + "  c += art.eval(p + float2(s, 0.0)) + art.eval(p - float2(s, 0.0));"
                        + "  c += art.eval(p + float2(0.0, s)) + art.eval(p - float2(0.0, s));"
                        + "  c += art.eval(p + float2(s, s)) + art.eval(p - float2(s, s));"
                        + "  c += art.eval(p + float2(s, -s)) + art.eval(p + float2(-s, s));"
                        + "  return c / 10.0;"
                        + "}"
                        + "float edge(")
                .replace("float3(art.eval(q + split).r, art.eval(q).g, art.eval(q - split).b)",
                        "float3(around(q + split).r, around(q).g, around(q - split).b)")
                .replace("  c = drift(c, q);", "");

        private final AppleHigUi.HigPalette p;
        private final View source;
        private final Paint water = new Paint();
        private final float cornerDp;
        private final int[] from = new int[2];
        private final int[] at = new int[2];
        private int drawnY = Integer.MIN_VALUE;
        private int drawnH;
        private int version = -1;
        private RuntimeShader lens;
        private RuntimeShader under;
        private RenderNode node;

        LivePane(AppleHigUi.HigPalette p, View source, float cornerDp) {
            this.cornerDp = cornerDp;
            this.p = p;
            this.source = source;
            if (Build.VERSION.SDK_INT < 33) return;
            lens = compile(LIVE_LENS);
            under = compile(WATER);
            if (lens != null && under != null) node = new RenderNode("gbrams-dock");
        }

        /** True when the list or the light moved since the last drawing. */
        boolean moved() {
            if (node == null) return false;
            source.getLocationInWindow(from);
            return version != sVersion || from[1] != drawnY || source.getHeight() != drawnH;
        }

        /** False when this phone cannot do it; the caller then draws ordinary glass. */
        boolean draw(Canvas canvas, RectF r, View host) {
            if (node == null || sArt == null || !canvas.isHardwareAccelerated()) return false;
            int w = Math.round(r.width());
            int h = Math.round(r.height());
            if (w <= 0 || h <= 0) return false;
            host.getLocationInWindow(at);
            source.getLocationInWindow(from);
            drawnY = from[1];
            version = sVersion;
            drawnH = source.getHeight();
            try {
                node.setPosition(0, 0, w, h);
                Canvas c = node.beginRecording(w, h);
                try {
                    c.translate(-at[0] - r.left, -at[1] - r.top);
                    water(under);
                    water.setShader(under);
                    c.drawPaint(water);
                    c.translate(from[0], from[1]);
                    source.draw(c);
                } finally {
                    node.endRecording();
                }
                lens.setFloatUniform("uWindow", sWide, sHigh);
                lens.setFloatUniform("uTime", sTime);
                lens.setFloatUniform("uAt", 0f, 0f);
                lens.setFloatUniform("uShadow", 0f);
                shape(lens, 0f, 0f, w, h, cornerDp * p.dp, p.dp, 0);
                node.setRenderEffect(RenderEffect.createRuntimeShaderEffect(lens, "art"));
                canvas.save();
                canvas.translate(r.left, r.top);
                canvas.drawRenderNode(node);
                canvas.restore();
                return true;
            } catch (RuntimeException e) {
                GBramsCrashLog.note("live glass", e);
                node = null;
                return false;
            }
        }
    }

    /** The window background. */
    static final class Backdrop extends Drawable {
        private final AppleHigUi.HigPalette p;
        private final Paint paint = new Paint();
        private final Object water = Build.VERSION.SDK_INT >= 33 ? compile(WATER) : null;

        Backdrop(AppleHigUi.HigPalette p) {
            this.p = p;
            paint.setFilterBitmap(true);
            paint.setDither(true);
            BACKDROPS.add(this);
        }

        @Override
        protected void onBoundsChange(Rect b) {
            if (!b.isEmpty()) setArt((b.width() + SCALE - 1) / SCALE, (b.height() + SCALE - 1) / SCALE);
        }

        @Override
        public void draw(Canvas canvas) {
            if (sArt == null) {
                canvas.drawColor(p.bg);
                return;
            }
            if (water != null && canvas.isHardwareAccelerated()) {
                water((RuntimeShader) water);
                paint.setShader((RuntimeShader) water);
            } else paint.setShader(sArt);
            canvas.drawRect(getBounds(), paint);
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
