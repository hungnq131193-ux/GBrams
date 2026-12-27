package com.liquidglass.kb;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.RuntimeShader;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.os.SystemClock;
import android.view.Choreographer;
import android.view.View;
import android.view.ViewTreeObserver;

import com.bramsgboard.mod.BramsThemes;
import java.lang.ref.WeakReference;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Waves under the Liquid keyboard and keys that bend them, for phones without system glass. An app cannot read the pixels
 * of the app behind it, so its keys need a picture of their own to act as lenses. Called from the two glass drawables in
 * classes11. From Android 13 the GPU works the waves out and they drift; before that they are one still picture.
 */
public final class WaveGlass {
    private WaveGlass() {}

    public static final String PREF = "wave_backdrop";
    private static final int SIZE = 600;
    /** One full round of the waves; every layer is back where it started, so nothing jumps. */
    private static final double ROUND_NS = 30e9;
    /** About 60 pictures a second on 60 and 120 Hz screens, 45 to 48 on 90 and 144 Hz. */
    private static final long FRAME_NS = 14000000L;
    /** The waves settle this long after the last key, to save battery. */
    private static final long AWAKE_MS = 15000L;

    private static Bitmap sArt;
    private static boolean sDark;
    /** Bumped to drop a picture still being painted. */
    private static int sJob;
    private static boolean sPainting;
    private static BitmapShader sArtShader;
    /** The keyboard itself on the body view, which reaches far above it on a phone. */
    private static final RectF SLAB = new RectF();
    private static final RectF SHAPE = new RectF();
    private static Object sSea;
    private static Object sLens;
    private static BitmapShader sColours;
    private static boolean sColoursDark;
    private static boolean sLensBroken;
    private static double sPhase;
    private static double sSpeed;
    private static long sAwakeUntil;
    private static boolean sTicking;
    /** The waves stopped because the keyboard went away, not because it was left alone. */
    private static boolean sAway;
    private static Paint sBodyPaint;
    private static Paint sKeyPaint;
    private static WeakReference<View> sBody;
    private static Follow sFollow;
    /** Views showing the waves, with the place and scale they were drawn at. */
    private static final WeakHashMap<View, float[]> PANES = new WeakHashMap<View, float[]>();
    private static final int[] AT = new int[2];
    private static final float[] NOW = new float[3];

    /** Asked for every key in every frame, and reading the settings makes a new context each time. */
    private static boolean sOn;
    private static boolean sGlassOn;
    private static long sOnReadAt = -1L;

    private static void readSwitches(Context ctx) {
        long now = SystemClock.uptimeMillis();
        if (sOnReadAt >= 0L && now - sOnReadAt < 1000L) return;
        sOnReadAt = now;
        SharedPreferences sp = Prefs.get(ctx);
        sOn = sp == null || sp.getBoolean(PREF, true);
        sGlassOn = sp == null || sp.getBoolean(Prefs.GLASS_ON, true);
    }

    public static boolean isOn(Context ctx) {
        readSwitches(ctx);
        return sOn;
    }

    private static boolean active(View v) {
        return v != null && !HonorGlass.available() && isOn(v.getContext());
    }

    /** GlassBody.BodyDrawable: true when the waves replace its blur and frost. */
    static boolean drawBody(GlassBody.BodyDrawable d, Canvas canvas) {
        try {
            View host = d.host;
            if (!active(host)) return false;
            if (d.blur != null) {
                d.blur.setBounds(0, 0, 0, 0);
                d.blur = null;
                d.blurTried = false;
            }
            if (!d.flat) {
                setBody(host);
                setSlab(host, d);
            }
            if (sBodyPaint == null) {
                sBodyPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);
            }
            View body = body();
            boolean ready = body != null && !SLAB.isEmpty() && locate(host, body);
            if (ready && live(canvas)) {
                PANES.put(host, NOW.clone());
                try {
                    if (sSea == null) sSea = new RuntimeShader(SEA + "half4 main(float2 p) { return half4(half3(sea(p, 0.0)), 1.0); }");
                    sea((RuntimeShader) sSea, d.dark);
                    sBodyPaint.setShader((RuntimeShader) sSea);
                } catch (RuntimeException e) {
                    sLensBroken = true;
                    L.e("wave sea", e);
                    return false;
                }
            } else if (ready && ready(d.dark)) {
                if (sArtShader == null) shader();
                PANES.put(host, NOW.clone());
                sBodyPaint.setShader(sArtShader);
            } else {
                ready = false;
                sBodyPaint.setShader(null);
                sBodyPaint.setColor(WaveArt.plain(d.dark));
                PANES.put(host, new float[3]);
            }
            if (!ready || host == body) {
                canvas.drawPath(d.clip, sBodyPaint);
                return true;
            }
            // The strip behind the navigation bar carries on where the keyboard ends.
            int save = canvas.save();
            canvas.clipPath(d.clip);
            canvas.translate(-NOW[0], -NOW[1]);
            canvas.drawPaint(sBodyPaint);
            canvas.restoreToCount(save);
            return true;
        } catch (RuntimeException e) {
            L.e("wave body", e);
            return false;
        }
    }

    /** GlassCaps.KeyDrawable, before its tint and rim: the waves behind the key, bent at its edge. */
    static void drawLens(GlassCaps.KeyDrawable d, Canvas canvas, float radius) {
        if (d.panel || !live(canvas)) return;
        View key = d.key;
        View body = body();
        if (body == null || !active(key) || key.getRootView() != body.getRootView()) return;
        float[] pane = PANES.get(key);
        if (pane == null) PANES.put(key, pane = new float[3]);
        pane[2] = 0f;
        if (d.press > 0f || key.isPressed()) wake(body);
        if (SLAB.isEmpty() || !locate(key, body)) return;
        try {
            System.arraycopy(NOW, 0, pane, 0, 3);
            if (sLens == null) sLens = new RuntimeShader(SEA + LENS);
            RuntimeShader s = (RuntimeShader) sLens;
            RectF cap = d.cap;
            float w = cap.width();
            float h = cap.height();
            RectF b = d.merged ? d.mergeRect : null;
            float k = b != null ? d.mergeK : 0f;
            sea(s, d.dark);
            s.setFloatUniform("size", w, h);
            s.setFloatUniform("radius", radius);
            s.setFloatUniform("at", NOW[0] + cap.left * NOW[2], NOW[1] + cap.top * NOW[2]);
            s.setFloatUniform("scale", NOW[2]);
            s.setFloatUniform("edgeW", Math.min(13f * d.dp, Math.min(w, h) * 0.4f));
            s.setFloatUniform("bend", 26f * d.dp * (1f - 0.35f * Math.min(1f, d.press)));
            s.setFloatUniform("dim", d.dark ? 0.16f : 0f);
            s.setFloatUniform("merge", b != null ? 1f : 0f);
            s.setFloatUniform("k", k);
            s.setFloatUniform("radiusB", b != null ? d.mergeRadius : 0f);
            if (b != null) s.setFloatUniform("rectB", b.left, b.top, b.right, b.bottom);
            else s.setFloatUniform("rectB", 0f, 0f, 0f, 0f);
            if (sKeyPaint == null) sKeyPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            sKeyPaint.setShader(s);
            int save = canvas.save();
            canvas.translate(cap.left, cap.top);
            if (b == null) canvas.drawRect(0f, 0f, w, h, sKeyPaint);
            else canvas.drawRect(Math.min(0f, b.left) - k, Math.min(0f, b.top) - k,
                    Math.max(w, b.right) + k, Math.max(h, b.bottom) + k, sKeyPaint);
            canvas.restoreToCount(save);
        } catch (RuntimeException e) {
            sLensBroken = true;
            L.e("wave lens", e);
        }
    }

    /** After the switch changes: everything that shows or could show the waves draws again. */
    public static void refresh() {
        sOnReadAt = -1L;
        for (WeakReference<View> ref : Glass.roots) {
            View root = ref.get();
            if (root != null) root.invalidate();
        }
        invalidatePanes();
    }

    /** Another keyboard style took over. */
    static void release() {
        dropArt();
        PANES.clear();
        if (sFollow != null) sFollow.stop();
        sFollow = null;
        sBody = null;
        sAway = false;
        sOnReadAt = -1L;
        sPanelReadAt = -1L;
    }

    private static void dropArt() {
        sJob++;
        sPainting = false;
        sArt = null;
        sArtShader = null;
    }

    private static void invalidatePanes() {
        for (View v : PANES.keySet()) {
            if (v != null) v.invalidate();
        }
    }

    private static View body() {
        View v = sBody != null ? sBody.get() : null;
        return v != null && v.isAttachedToWindow() && v.getWidth() > 0 ? v : null;
    }

    private static void setSlab(View host, GlassBody.BodyDrawable d) {
        d.clip.computeBounds(SHAPE, true);
        // The bottom may run on past the screen; the waves only hang from the top and span the width.
        if (SHAPE.left == SLAB.left && SHAPE.top == SLAB.top && SHAPE.right == SLAB.right) return;
        SLAB.set(SHAPE);
        sArtShader = null;
        host.post(new Runnable() {
            @Override
            public void run() {
                invalidatePanes();
            }
        });
    }

    private static void setBody(View host) {
        if (sBody != null && sBody.get() == host) return;
        if (sFollow != null) sFollow.stop();
        sBody = new WeakReference<View>(host);
        sFollow = new Follow(host);
        wake(host);
        // Not the bodies themselves: two of them would keep waking each other.
        for (View v : PANES.keySet()) {
            Drawable b = v != null ? v.getBackground() : null;
            if (b != null && !(b instanceof GlassBody.BodyDrawable && !((GlassBody.BodyDrawable) b).flat)) v.invalidate();
        }
    }

    /** Before each frame: a key that moved without drawing itself again has other waves behind it now. */
    private static final class Follow implements ViewTreeObserver.OnPreDrawListener, View.OnAttachStateChangeListener {
        private final WeakReference<View> host;

        Follow(View host) {
            this.host = new WeakReference<View>(host);
            host.getViewTreeObserver().addOnPreDrawListener(this);
            host.addOnAttachStateChangeListener(this);
        }

        void stop() {
            View v = host.get();
            if (v == null) return;
            v.getViewTreeObserver().removeOnPreDrawListener(this);
            v.removeOnAttachStateChangeListener(this);
        }

        @Override
        public void onViewAttachedToWindow(View v) {}

        @Override
        public void onViewDetachedFromWindow(View v) {
            stop();
            if (sFollow == this) {
                sFollow = null;
                sBody = null;
            }
        }

        @Override
        public boolean onPreDraw() {
            View body = host.get();
            if (body == null || body() != body) return true;
            if (sAway && visible(body)) wake(body);
            for (Map.Entry<View, float[]> e : PANES.entrySet()) {
                View v = e.getKey();
                float[] was = e.getValue();
                if (v == null || was[2] == 0f || !v.isShown() || !locate(v, body)) continue;
                if (was[0] != NOW[0] || was[1] != NOW[1] || was[2] != NOW[2]) v.invalidate();
            }
            return true;
        }
    }

    /** NOW = where v lies on the body and how much its parents shrink it (one-handed mode). */
    private static boolean locate(View v, View body) {
        if (v.getRootView() != body.getRootView()) return false;
        body.getLocationInWindow(AT);
        int x = AT[0];
        int y = AT[1];
        v.getLocationInWindow(AT);
        float scale = 1f;
        Object cur = v;
        while (cur instanceof View && cur != body) {
            scale *= ((View) cur).getScaleX();
            cur = ((View) cur).getParent();
        }
        NOW[0] = AT[0] - x;
        NOW[1] = AT[1] - y;
        NOW[2] = scale;
        return scale > 0f;
    }

    private static boolean live(Canvas canvas) {
        return Build.VERSION.SDK_INT >= 33 && !sLensBroken && canvas.isHardwareAccelerated();
    }

    private static boolean visible(View body) {
        return body.isShown() && body.getWindowVisibility() == View.VISIBLE && active(body) && sGlassOn && !panelOpen();
    }

    private static boolean sPanelOpen;
    private static long sPanelReadAt = -1L;

    /** The emoji, clipboard and tool panels cover the keys; asked every frame, looked up four times a second. */
    private static boolean panelOpen() {
        long now = SystemClock.uptimeMillis();
        if (sPanelReadAt < 0L || now - sPanelReadAt > 250L) {
            sPanelReadAt = now;
            sPanelOpen = BramsThemes.isActiveBodyUtilityPanel(BramsThemes.getLiveInputView());
        }
        return sPanelOpen;
    }

    /** Keeps the waves drifting for a while. They stay still when animations are off or the phone is saving power. */
    private static void wake(View body) {
        sAwakeUntil = SystemClock.uptimeMillis() + AWAKE_MS;
        if (sTicking) return;
        sAway = false;
        if (Build.VERSION.SDK_INT < 33 || sLensBroken || !ValueAnimator.areAnimatorsEnabled()) return;
        if (LiquidBridge.isPowerSaveCached(body.getContext(), SystemClock.uptimeMillis())) return;
        sTicking = true;
        Choreographer.getInstance().postFrameCallback(new Tide());
    }

    /** Moves the waves on; one runs at a time, only while the keyboard is on screen. */
    private static final class Tide implements Choreographer.FrameCallback {
        private long last;

        @Override
        public void doFrame(long now) {
            View body = body();
            if (body == null || !visible(body) || sLensBroken) {
                sTicking = false;
                sAway = true;
                sSpeed = 0;
                return;
            }
            if (last == 0L) last = now;
            long dt = now - last;
            if (dt >= FRAME_NS) {
                last = now;
                dt = Math.min(dt, 100000000L);
                long up = SystemClock.uptimeMillis();
                boolean awake = up < sAwakeUntil && !LiquidBridge.isPowerSaveCached(body.getContext(), up);
                sSpeed += ((awake ? 1.0 : 0.0) - sSpeed) * (1.0 - Math.exp(-dt / 0.6e9));
                if (!awake && sSpeed < 0.01) {
                    sTicking = false;
                    sSpeed = 0;
                    return;
                }
                sPhase = (sPhase + sSpeed * dt / ROUND_NS * 2.0 * Math.PI) % (2.0 * Math.PI);
                invalidatePanes();
            }
            Choreographer.getInstance().postFrameCallback(this);
        }
    }

    private static void sea(RuntimeShader s, boolean dark) {
        if (sColours == null || sColoursDark != dark) {
            int[] c = WaveArt.colours(dark);
            sColours = new BitmapShader(Bitmap.createBitmap(c, c.length, 1, Bitmap.Config.ARGB_8888),
                    Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            sColours.setFilterMode(BitmapShader.FILTER_MODE_NEAREST);
            sColoursDark = dark;
        }
        s.setInputShader("colours", sColours);
        s.setFloatUniform("origin", SLAB.left, SLAB.top);
        s.setFloatUniform("width", SLAB.width());
        s.setFloatUniform("phase", (float) sPhase);
        s.setFloatUniform("glow", (float) WaveArt.glow(dark));
    }

    private static void shader() {
        sArtShader = new BitmapShader(sArt, Shader.TileMode.MIRROR, Shader.TileMode.MIRROR);
        Matrix m = new Matrix();
        m.setScale(SLAB.width() / SIZE, SLAB.width() / SIZE);
        m.postTranslate(SLAB.left, SLAB.top);
        sArtShader.setLocalMatrix(m);
    }

    /** True when the picture is there; otherwise starts painting it off the main thread. */
    private static boolean ready(final boolean dark) {
        if (sDark == dark && (sArt != null || sPainting)) return sArt != null;
        dropArt();
        sDark = dark;
        sPainting = true;
        final int job = sJob;
        final android.os.Handler main = new android.os.Handler(android.os.Looper.getMainLooper());
        new Thread("gbrams-waves") {
            @Override
            public void run() {
                final Bitmap art = Bitmap.createBitmap(WaveArt.paint(SIZE, dark, 0, 0), SIZE, SIZE, Bitmap.Config.ARGB_8888);
                main.post(new Runnable() {
                    @Override
                    public void run() {
                        if (job != sJob) return;
                        sPainting = false;
                        sArt = art;
                        refresh();
                    }
                });
            }
        }.start();
        return false;
    }

    /** WaveArt.paint for the GPU. Only four layers can reach any one height, so only those are worked out. */
    private static final String SEA =
            "uniform shader colours;"
            + "uniform float2 origin;"
            + "uniform float width;"
            + "uniform float phase;"
            + "uniform float glow;"
            + "float3 colour(float i) { return float3(colours.eval(float2(i + 0.5, 0.5)).rgb); }"
            + "float3 sea(float2 p, float soft) {"
            + "  float2 w = (p - origin) / width;"
            + "  float edge = 0.0015 + 0.0135 * soft;"
            + "  float line = 0.005 + 0.015 * soft;"
            + "  float top = min(9.0, floor((w.y + 0.112) / 0.105));"
            + "  float3 c = mix(colour(0.0), colour(1.0), clamp(w.y / 0.72, 0.0, 1.0));"
            + "  for (int j = 0; j < 4; j++) {"
            + "    float i = top - 3.0 + float(j);"
            + "    if (i > 0.5) {"
            + "      float d = w.y - 0.02 - 0.105 * i"
            + "          - (0.045 + 0.006 * i) * sin(w.x * (5.2 + 0.7 * i) + i * 1.9 - (3.0 + floor(i * 0.5)) * phase)"
            + "          - 0.018 * sin(w.x * (13.0 - i) + i * 2.7 + (4.0 + mod(i, 3.0)) * phase);"
            + "      if (d > -edge) {"
            + "        float3 f = mix(colour(i), colour(i - 1.0), smoothstep(0.0, 0.16, d) * 0.85);"
            + "        float glint = glow * (1.0 - 0.75 * soft) * (0.65 + 0.35 * sin(w.x * 6.0 + i * 2.1 - 7.0 * phase));"
            + "        f = mix(f, float3(1.0), glint * exp(-d * d / (line * line)));"
            + "        c = mix(c, f, smoothstep(-edge, edge, d));"
            + "      }"
            + "    }"
            + "  }"
            + "  return c;"
            + "}";

    private static final String LENS =
            "uniform float2 size;"
            + "uniform float radius;"
            + "uniform float2 at;"
            + "uniform float scale;"
            + "uniform float edgeW;"
            + "uniform float bend;"
            + "uniform float dim;"
            + "uniform float merge;"
            + "uniform float4 rectB;"
            + "uniform float radiusB;"
            + "uniform float k;"
            + "float box(float2 p, float2 b, float r) {"
            + "  float2 q = abs(p) - b + r;"
            + "  return length(max(q, float2(0.0))) + min(max(q.x, q.y), 0.0) - r;"
            + "}"
            // The same outline as the key's own shader, fused neighbour included.
            + "float field(float2 p) {"
            + "  float a = box(p - size * 0.5, size * 0.5, radius);"
            + "  if (merge < 0.5) return a;"
            + "  float b = box(p - (rectB.xy + rectB.zw) * 0.5, (rectB.zw - rectB.xy) * 0.5, radiusB);"
            + "  if (k <= 0.0001) return min(a, b);"
            + "  float h = clamp(0.5 + 0.5 * (b - a) / k, 0.0, 1.0);"
            + "  return mix(b, a, h) - k * h * (1.0 - h);"
            + "}"
            + "half4 main(float2 p) {"
            + "  float d = field(p);"
            + "  float cover = 1.0 - smoothstep(-0.75, 0.75, d);"
            + "  if (cover <= 0.0) return half4(0.0);"
            + "  float t = clamp(1.0 + d / edgeW, 0.0, 1.0);"
            + "  float2 q = p - (p - size * 0.5) * 0.10;"
            + "  float3 c;"
            + "  if (t > 0.0) {"
            + "    float2 n = float2(field(p + float2(0.5, 0.0)) - field(p - float2(0.5, 0.0)),"
            + "                      field(p + float2(0.0, 0.5)) - field(p - float2(0.0, 0.5)));"
            + "    n /= max(length(n), 0.001);"
            // A lens turns the picture round near its rim, a little differently for each colour.
            + "    float m = (1.0 - sqrt(max(1.0 - t * t, 0.0))) * bend;"
            + "    float s = 0.85 * (1.0 - smoothstep(0.1, 0.6, t));"
            + "    c = float3(sea(at + (q - n * m * 1.12) * scale, s).r, sea(at + (q - n * m) * scale, s).g,"
            + "               sea(at + (q - n * m * 0.88) * scale, s).b);"
            + "  } else {"
            + "    c = sea(at + q * scale, 0.85);"
            + "  }"
            + "  c *= 1.0 - dim * (1.0 - t * t);"
            + "  return half4(half3(c * cover), half(cover));"
            + "}";
}
