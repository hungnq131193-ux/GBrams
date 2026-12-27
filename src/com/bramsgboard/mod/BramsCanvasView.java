package com.bramsgboard.mod;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.os.PowerManager;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import com.brams.orig.L1.q0;
import com.brams.orig.P1.a1;
import java.lang.ref.WeakReference;
import java.util.ArrayList;

/**
 * Thread-safe, battery-aware subclass of Brams's literal KeyboardView (com.brams.orig.P1.a1).
 *
 * IMPORTANT ART LINKAGE INVARIANT:
 * com.brams.orig.P1.a1 declares its own methods (onDraw, setPalette, onAttachedToWindow,
 * onDetachedFromWindow, onWindowVisibilityChanged, onMeasure, onLayout, onTouchEvent, etc.)
 * as `public final` in classes10.dex. Therefore BramsCanvasView ONLY overrides non-final
 * android.view.View methods that P1.a1 does NOT define (draw, dispatchTouchEvent, invalidate,
 * postInvalidate*, post*, removeCallbacks, getGlobalVisibleRect) and uses addOnAttachStateChangeListener
 * for detach cleanup!
 */
public final class BramsCanvasView extends a1 {
    public static final long IDLE_SLEEP_NORMAL_MS = 3000L;
    public static final long IDLE_SLEEP_POWERSAVE_MS = 1000L;
    public static final long SPRING_ACTIVE_WINDOW_MS = 480L;
    public static final long MIN_CONT_DELAY_NORMAL_MS = 42L;    // ~24 FPS smooth ambient RGB / live keycap
    public static final long MIN_CONT_DELAY_POWERSAVE_MS = 66L; // ~15 FPS in Battery Saver
    public static final long AMBIENT_DIM_IDLE_MS = 8_000L;
    public static final long AMBIENT_DEEP_IDLE_MS = 20_000L;
    public static final long AMBIENT_DIM_DELAY_NORMAL_MS = 84L;
    public static final long AMBIENT_DIM_DELAY_POWERSAVE_MS = 110L;
    public static final long AMBIENT_DEEP_DELAY_NORMAL_MS = 140L;
    public static final long AMBIENT_DEEP_DELAY_POWERSAVE_MS = 180L;
    /** Nobody is typing any more: the background lights hold still until the next touch. */
    public static final long AMBIENT_SLEEP_NORMAL_MS = 60_000L;
    public static final long AMBIENT_SLEEP_POWERSAVE_MS = 20_000L;
    public static final long SPACE_RULER_FADE_MS = 140L;

    public static final int FRAME_SLEEP = 0;
    public static final int FRAME_VSYNC = 1;
    public static final int FRAME_THROTTLED_AMBIENT = 2;

    private WeakReference<View> hostViewRef;
    private final ArrayList<Runnable> mTrackedCallbacks = new ArrayList<Runnable>(6);
    private volatile long mLastActiveUptimeMs;
    private volatile boolean mPaused;
    private volatile boolean mAmbientTickScheduled;
    private PowerManager mPowerManager;
    private long mLastPowerCheckMs;
    private boolean mCachedPowerSave;

    public BramsCanvasView(Context context) {
        super(BramsResContext.wrap(context), true);
        setLayerType(View.LAYER_TYPE_NONE, null);
        long now = SystemClock.uptimeMillis();
        this.mLastActiveUptimeMs = now;
        this.B3 = now;
        try {
            this.mPowerManager = (PowerManager) context.getSystemService(Context.POWER_SERVICE);
        } catch (Throwable ignore) {}

        addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override
            public void onViewAttachedToWindow(View v) {
                mPaused = false;
                long t = SystemClock.uptimeMillis();
                mLastActiveUptimeMs = t;
                B3 = t;
            }

            @Override
            public void onViewDetachedFromWindow(View v) {
                if (resolveHost() == null) {
                    pauseAndReleaseTransient();
                }
            }
        });
    }

    public static boolean isSpaceRulerAnimating(
            boolean rulerActive, long rulerTransitionStartMs, boolean animationsEnabled, long nowUptimeMs) {
        if (rulerActive) return true;
        if (!animationsEnabled || rulerTransitionStartMs <= 0L) return false;
        long elapsed = nowUptimeMs - rulerTransitionStartMs;
        return elapsed >= 0L && elapsed < SPACE_RULER_FADE_MS;
    }

    /** The emoji, clipboard and other panels have no keycaps to light, so LED frames must not keep running there. */
    public static boolean isAmbientRgbActive(String rgbMode, boolean hasActiveRipples, boolean utilityPanelShowing) {
        return !utilityPanelShowing && isAmbientRgbActive(rgbMode, hasActiveRipples);
    }

    public static boolean isAmbientRgbActive(String rgbMode, boolean hasActiveRipples) {
        if (rgbMode == null || "off".equals(rgbMode) || "static".equals(rgbMode) || "reactive".equals(rgbMode)) {
            return false;
        }
        if ("ripple".equals(rgbMode)) {
            return hasActiveRipples;
        }
        return "breathing".equals(rgbMode)
                || "wave".equals(rgbMode)
                || "waterfall".equals(rgbMode)
                || "cycle".equals(rgbMode)
                || "starlight".equals(rgbMode)
                || "spiral".equals(rgbMode)
                || "rain".equals(rgbMode)
                || "visor".equals(rgbMode)
                || "fire".equals(rgbMode);
    }

    public static boolean shouldAllowContinuousFrame(long nowUptimeMs, long lastActiveUptimeMs, boolean powerSaveMode) {
        long limit = powerSaveMode ? IDLE_SLEEP_POWERSAVE_MS : IDLE_SLEEP_NORMAL_MS;
        long dt = nowUptimeMs - lastActiveUptimeMs;
        return dt <= limit;
    }

    public static boolean shouldAllowContinuousFrame(
            long nowUptimeMs, long lastActiveUptimeMs, boolean powerSaveMode, boolean ambientRgbActive) {
        if (ambientRgbActive) {
            return !isAmbientAsleep(nowUptimeMs - lastActiveUptimeMs, powerSaveMode);
        }
        return shouldAllowContinuousFrame(nowUptimeMs, lastActiveUptimeMs, powerSaveMode);
    }

    public static boolean isAmbientAsleep(long idleMs, boolean powerSaveMode) {
        return idleMs > (powerSaveMode ? AMBIENT_SLEEP_POWERSAVE_MS : AMBIENT_SLEEP_NORMAL_MS);
    }

    public static long clampContinuousDelayMs(long requestedDelayMs, boolean powerSaveMode) {
        long minDelay = powerSaveMode ? MIN_CONT_DELAY_POWERSAVE_MS : MIN_CONT_DELAY_NORMAL_MS;
        return requestedDelayMs < minDelay ? minDelay : requestedDelayMs;
    }

    /**
     * Adaptive ambient RGB frame interval:
     * - Active typing (<= 8s since touch): 42ms (~24 FPS) / 66ms (~15 FPS saver)
     * - Short reading pause (8s..20s): 84ms (~12 FPS) / 110ms (~9 FPS saver) — 50% fewer GPU wakeups
     * - Extended idle (> 20s): 140ms (~7 FPS) / 180ms (~5.5 FPS saver) — 70% fewer GPU wakeups, wakes at 0ms on touch
     * - Nobody typing (> 60s, saver 20s): asleep, see isAmbientAsleep
     */
    public static long resolveAmbientDelayMs(long nowUptimeMs, long lastActiveUptimeMs, boolean powerSaveMode) {
        long dt = nowUptimeMs - lastActiveUptimeMs;
        if (dt > AMBIENT_DEEP_IDLE_MS) {
            return powerSaveMode ? AMBIENT_DEEP_DELAY_POWERSAVE_MS : AMBIENT_DEEP_DELAY_NORMAL_MS;
        }
        if (dt > AMBIENT_DIM_IDLE_MS) {
            return powerSaveMode ? AMBIENT_DIM_DELAY_POWERSAVE_MS : AMBIENT_DIM_DELAY_NORMAL_MS;
        }
        return powerSaveMode ? MIN_CONT_DELAY_POWERSAVE_MS : MIN_CONT_DELAY_NORMAL_MS;
    }

    /**
     * Classifies frame scheduling to eliminate 120Hz GPU drain after key spring settles:
     * - 1 (FRAME_VSYNC): during active spring window (480ms), finger hold, wave, morph, or custom keycap swap.
     * - 2 (FRAME_THROTTLED_AMBIENT): post-spring ambient RGB / live custom keycaps (~24fps normal, ~15fps saver).
     * - 0 (FRAME_SLEEP): 0 FPS once idle window expires (when no ambient RGB is active).
     */
    public static int classifyFrameSchedule(
            long nowUptimeMs, long lastActiveUptimeMs, boolean hasUrgentTransition, boolean powerSaveMode) {
        return classifyFrameSchedule(nowUptimeMs, lastActiveUptimeMs, hasUrgentTransition, powerSaveMode, false);
    }

    public static int classifyFrameSchedule(
            long nowUptimeMs,
            long lastActiveUptimeMs,
            boolean hasUrgentTransition,
            boolean powerSaveMode,
            boolean ambientRgbActive) {
        if (hasUrgentTransition || (nowUptimeMs - lastActiveUptimeMs <= SPRING_ACTIVE_WINDOW_MS)) {
            return FRAME_VSYNC;
        }
        if (shouldAllowContinuousFrame(nowUptimeMs, lastActiveUptimeMs, powerSaveMode, ambientRgbActive)) {
            return FRAME_THROTTLED_AMBIENT;
        }
        return FRAME_SLEEP;
    }

    /**
     * Safely applies a Brams palette under BRAMS_RENDER_LOCK without overriding P1.a1's final setPalette(q0):
     * recycles any previous in-flight wave bitmap (preventing OOM on rapid taps) and clears stale ALPHA_8
     * glow bitmaps when leaving translucent/wear themes (e.g. supimpa).
     */
    public static void applyPaletteLocked(a1 view, q0 pal) {
        if (view == null || pal == null) return;
        synchronized (BramsThemes.BRAMS_RENDER_LOCK) {
            q0 prev = view.e0;
            Bitmap prevWave = view.W4;
            if (prevWave != null) {
                view.W4 = null;
            }
            if (prev != null && (prev.I || prev.H) && (!pal.I && !pal.H)) {
                view.X2.clear();
            }
            long now = SystemClock.uptimeMillis();
            view.B3 = now;
            if (view instanceof BramsCanvasView) {
                BramsCanvasView bcv = (BramsCanvasView) view;
                bcv.mPaused = false;
                bcv.mLastActiveUptimeMs = now;
            }
            view.setPalette(pal);
            if (prevWave != null && prevWave != view.W4 && !prevWave.isRecycled()) {
                try { prevWave.recycle(); } catch (Throwable ignore) {}
            }
        }
    }

    private boolean isPowerSaveActive(long nowMs) {
        if (nowMs - mLastPowerCheckMs > 3000L) {
            mLastPowerCheckMs = nowMs;
            PowerManager pm = mPowerManager;
            if (pm != null) {
                try {
                    mCachedPowerSave = pm.isPowerSaveMode();
                } catch (Throwable ignore) {}
            }
        }
        return mCachedPowerSave;
    }

    public void setHostView(View host) {
        View cur = resolveHost();
        if (cur != host) {
            this.hostViewRef = host != null ? new WeakReference<View>(host) : null;
        }
        this.mPaused = false;
    }

    private View resolveHost() {
        return hostViewRef != null ? hostViewRef.get() : null;
    }

    private boolean isVisibleForAnimation() {
        if (mPaused) return false;
        View h = resolveHost();
        if (h != null && h != this) {
            return h.isAttachedToWindow() && h.getWindowVisibility() == View.VISIBLE && h.isShown();
        }
        return isAttachedToWindow() && getWindowVisibility() == View.VISIBLE && isShown();
    }

    /** Wakes the renderer immediately on touch, key event, or preference change. */
    public void wakeUp() {
        long now = SystemClock.uptimeMillis();
        this.mPaused = false;
        this.mLastActiveUptimeMs = now;
        this.B3 = now;
        invalidate();
    }

    /** Stops all timers/animations and releases transient wave/shadow bitmaps when keyboard hides. */
    public void pauseAndReleaseTransient() {
        this.mPaused = true;
        this.mAmbientTickScheduled = false;
        this.mLastActiveUptimeMs = 0L;
        cancelTrackedCallbacks();
        synchronized (BramsThemes.BRAMS_RENDER_LOCK) {
            this.p0 = false;
            this.l0 = null;
            this.o0 = false;
            this.L0 = false;
            this.M0 = 0.0f;
            this.d5 = false;
            this.e5 = 0L;
            Bitmap waveBmp = this.W4;
            this.W4 = null;
            if (waveBmp != null && !waveBmp.isRecycled()) {
                try { waveBmp.recycle(); } catch (Throwable ignore) {}
            }
        }
    }

    private void trackCallback(Runnable action) {
        if (action == null) return;
        synchronized (mTrackedCallbacks) {
            if (!mTrackedCallbacks.contains(action) && mTrackedCallbacks.size() < 16) {
                mTrackedCallbacks.add(action);
            }
        }
    }

    public void cancelTrackedCallbacks() {
        View h = resolveHost();
        synchronized (mTrackedCallbacks) {
            for (int i = 0, n = mTrackedCallbacks.size(); i < n; i++) {
                Runnable r = mTrackedCallbacks.get(i);
                if (r != null) {
                    super.removeCallbacks(r);
                    if (h != null && h != this) {
                        h.removeCallbacks(r);
                    }
                }
            }
            mTrackedCallbacks.clear();
        }
    }

    @Override
    public void draw(Canvas canvas) {
        this.mAmbientTickScheduled = false;
        synchronized (BramsThemes.BRAMS_RENDER_LOCK) {
            super.draw(canvas);
        }
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent event) {
        if (event != null) {
            long now = SystemClock.uptimeMillis();
            this.mPaused = false;
            this.mLastActiveUptimeMs = now;
            this.B3 = now;
        }
        return super.dispatchTouchEvent(event);
    }

    @Override
    public void invalidate() {
        if (mPaused) return;
        super.invalidate();
        View h = resolveHost();
        if (h != null && h != this) {
            h.invalidate();
        }
    }

    @Override
    public void postInvalidate() {
        if (mPaused) return;
        super.postInvalidate();
        View h = resolveHost();
        if (h != null && h != this) {
            h.postInvalidate();
        }
    }

    @Override
    public void postInvalidateOnAnimation() {
        if (!isVisibleForAnimation()) return;
        long now = SystemClock.uptimeMillis();
        boolean ps = isPowerSaveActive(now);
        boolean urgent = this.W4 != null
                || this.l0 != null
                || this.p0
                || this.L0
                || this.M0 > 0.0f
                || isSpaceRulerAnimating(this.d5, this.e5, this.h2, now)
                || !this.p.isEmpty()
                || !this.F5.isEmpty();
        boolean ambientRgb = isAmbientRgbActive(this.x2, !this.B2.isEmpty(), BramsThemes.isUtilityPanelShowing());
        int sched = classifyFrameSchedule(now, mLastActiveUptimeMs, urgent, ps, ambientRgb);
        if (sched == FRAME_SLEEP) {
            return;
        }
        if (sched == FRAME_THROTTLED_AMBIENT) {
            if (!mAmbientTickScheduled) {
                mAmbientTickScheduled = true;
                long delay = resolveAmbientDelayMs(now, mLastActiveUptimeMs, ps);
                super.postInvalidateDelayed(delay);
                View h = resolveHost();
                if (h != null && h != this) {
                    h.postInvalidateDelayed(delay);
                }
            }
            return;
        }
        super.postInvalidateOnAnimation();
        View h = resolveHost();
        if (h != null && h != this) {
            h.postInvalidateOnAnimation();
        }
    }

    @Override
    public void postInvalidateDelayed(long delayMilliseconds) {
        if (!isVisibleForAnimation()) return;
        long now = SystemClock.uptimeMillis();
        boolean ps = isPowerSaveActive(now);
        boolean ambientRgb = isAmbientRgbActive(this.x2, !this.B2.isEmpty(), BramsThemes.isUtilityPanelShowing());
        if (!shouldAllowContinuousFrame(now, mLastActiveUptimeMs, ps, ambientRgb)) {
            return;
        }
        long clamped = clampContinuousDelayMs(delayMilliseconds, ps);
        if (ambientRgb) {
            // The core asks for its next light frame here, so the slower pace after a pause belongs here too.
            clamped = Math.max(clamped, resolveAmbientDelayMs(now, mLastActiveUptimeMs, ps));
        }
        super.postInvalidateDelayed(clamped);
        View h = resolveHost();
        if (h != null && h != this) {
            h.postInvalidateDelayed(clamped);
        }
    }

    @Override
    public boolean post(Runnable action) {
        if (action == null || mPaused) return false;
        trackCallback(action);
        View h = resolveHost();
        if (h != null && h != this && h.isAttachedToWindow()) {
            return h.post(action);
        }
        return super.post(action);
    }

    @Override
    public boolean postDelayed(Runnable action, long delayMillis) {
        if (action == null || !isVisibleForAnimation()) return false;
        long now = SystemClock.uptimeMillis();
        boolean ps = isPowerSaveActive(now);
        boolean ambientRgb = isAmbientRgbActive(this.x2, !this.B2.isEmpty(), BramsThemes.isUtilityPanelShowing());
        // Block eternal 300ms R3/C3 RGB polling loops when keyboard is idle and no ambient RGB is active!
        if (delayMillis >= 40L && delayMillis <= 400L && !shouldAllowContinuousFrame(now, mLastActiveUptimeMs, ps, ambientRgb)) {
            return false;
        }
        trackCallback(action);
        View h = resolveHost();
        if (h != null && h != this && h.isAttachedToWindow()) {
            return h.postDelayed(action, delayMillis);
        }
        return super.postDelayed(action, delayMillis);
    }

    @Override
    public boolean removeCallbacks(Runnable action) {
        View h = resolveHost();
        if (h != null && h != this) {
            h.removeCallbacks(action);
        }
        return super.removeCallbacks(action);
    }

    @Override
    public boolean getGlobalVisibleRect(Rect r, android.graphics.Point globalOffset) {
        View h = resolveHost();
        if (h != null && h != this && h.isShown()) {
            return h.getGlobalVisibleRect(r, globalOffset);
        }
        return super.getGlobalVisibleRect(r, globalOffset);
    }
}
