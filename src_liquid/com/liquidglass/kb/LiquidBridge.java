package com.liquidglass.kb;

import android.app.UiModeManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.DrawableContainer;
import android.graphics.drawable.DrawableWrapper;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.ShapeDrawable;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.view.Window;
import android.widget.ImageView;
import android.widget.TextView;
import java.lang.ref.WeakReference;
import java.util.ArrayList;

/**
 * Same-package bridge for verbatim com.liquidglass.kb (classes11.dex from LiquidGboard 18.6.3 v1.02).
 * Provides safe access to package-private LiquidGlass helpers, master engine activation/deactivation,
 * and translucent crystal-glass RGB LED & lighting rendering across Honor MagicOS & Universal devices.
 */
public final class LiquidBridge {
    private static final int TAG_GLASS_STALE = 0x6c6b0031;
    private static final int TAG_ATTACH_AT = 0x62720310;
    private static final int TAG_LIQUID_RGB_TICK = 0x62720311;
    private static final int TAG_CAP_INLINED = 1818951696;
    private static final int TAG_CAP_R_INLINED = 1818951704;
    private static final int TAG_KEYS_INLINED = 1818951699;

    private static volatile Handler sMainHandler;

    // Zero-allocation Liquid RGB & touch-lighting state
    private static final int MAX_PTRS = 16;
    private static final int DECAY_SLOTS = 12;
    private static final int RIPPLE_SLOTS = 6;
    private static final View[] sPtrKey = new View[MAX_PTRS];
    private static final View[] sDecayViews = new View[DECAY_SLOTS];
    private static final long[] sDecayStartMs = new long[DECAY_SLOTS];
    private static int sDecayHead;
    private static final float[] sRippleX = new float[RIPPLE_SLOTS];
    private static final float[] sRippleY = new float[RIPPLE_SLOTS];
    private static final long[] sRippleStartMs = new long[RIPPLE_SLOTS];
    private static int sRippleHead;
    private static volatile long sLastTouchMs;

    // Lazily allocated render Scratch (never initialized in <clinit> so JVM unit tests run stub-free)
    private static Paint sFillPaint;
    private static Paint sGlowPaint;
    private static Paint sRimPaint;
    private static Paint sLipPaint;
    private static Outline sTmpOutline;
    private static Rect sTmpViewRect;
    private static Rect sTmpOutlineRect;
    private static Rect sTmpGdRect;
    private static Rect sTmpPadRect;
    private static Rect sTmpLabelRect;
    private static RectF sTmpCapRect;
    private static RectF sTmpInnerRect;
    private static float[] sTmpClipBox;
    private static float[] sTmpOriginXY;
    private static float[] sTmpKeyScale;
    private static boolean[] sTmpHasGdBounds;
    private static float[] sTmpGdMaxRad;
    private static ArrayList<View> sFallbackKeys;

    private LiquidBridge() {}

    private static Handler mainHandler() {
        Handler h = sMainHandler;
        if (h == null) {
            h = new Handler(Looper.getMainLooper());
            sMainHandler = h;
        }
        return h;
    }

    /**
     * Pure gate: Glass.attach sets InputView.alpha = 0f and schedules a 350ms reveal animation.
     */
    public static boolean shouldAttachNow(boolean isAttachedToWindow, int windowVisibility) {
        return isAttachedToWindow && windowVisibility == View.VISIBLE;
    }

    /**
     * Pure failsafe check: recovers InputView.alpha -> 1f if TAG_HOLD was already cleared,
     * if >480ms elapsed since attach, or if Liquid is off.
     */
    public static boolean shouldForceOpaqueInputView(
            boolean liquidActive, boolean glassOn, boolean hasHoldTag, float alpha, long elapsedSinceAttachMs) {
        if (alpha >= 0.99f) return false;
        if (!liquidActive || !glassOn) return true;
        return !hasHoldTag || elapsedSinceAttachMs >= 480L;
    }

    public static boolean hasInputViewAncestor(View v) {
        Object cur = v;
        while (cur instanceof View) {
            if (cur.getClass().getName().endsWith(".InputView")) {
                return true;
            }
            cur = ((View) cur).getParent();
        }
        return false;
    }

    public static void enforceOpaqueIfReady(View inputView, boolean liquidActive, boolean glassOn) {
        if (inputView == null) return;
        try {
            boolean hasHold = inputView.getTag(GlassWindow.TAG_HOLD) != null;
            Object atObj = inputView.getTag(TAG_ATTACH_AT);
            long elapsed = (atObj instanceof Long)
                    ? Math.max(0L, SystemClock.uptimeMillis() - ((Long) atObj).longValue())
                    : 1000L;
            if (shouldForceOpaqueInputView(liquidActive, glassOn, hasHold, inputView.getAlpha(), elapsed)) {
                inputView.setTag(GlassWindow.TAG_HOLD, null);
                try {
                    inputView.animate().cancel();
                } catch (Throwable ignore) {}
                inputView.setAlpha(1.0f);
                inputView.invalidate();
            }
        } catch (Throwable ignore) {}
    }

    public static void ensureAttachedAndRevealed(final View inputView, final boolean userGlassToggle) {
        if (inputView == null) return;
        try {
            if (!shouldAttachNow(inputView.isAttachedToWindow(), inputView.getWindowVisibility())) {
                return;
            }
            if (inputView.getTag(Glass.TAG_DONE) == null) {
                inputView.setTag(TAG_ATTACH_AT, Long.valueOf(SystemClock.uptimeMillis()));
                Glass.attach(inputView);
                mainHandler().postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        try {
                            boolean on = Prefs.b(inputView.getContext(), Prefs.GLASS_ON);
                            enforceOpaqueIfReady(inputView, on, userGlassToggle);
                        } catch (Throwable ignore) {}
                    }
                }, 500L);
            } else {
                enforceOpaqueIfReady(inputView, true, userGlassToggle);
            }
        } catch (Throwable ignore) {}
    }

    public static void restyleSubtree(View inputView, View subtreeRoot) {
        if (subtreeRoot == null) return;
        try {
            clearStyledTree(subtreeRoot, 0);
            Context subCtx = subtreeRoot.getContext();
            com.bramsgboard.mod.BramsPrefs.applyKeyboardTypefaceInTree(
                    subtreeRoot,
                    com.bramsgboard.mod.BramsThemes.isSystemFont(subCtx),
                    0);
            com.bramsgboard.mod.BramsPrefs.syncSuggestionDividersInTree(
                    subtreeRoot,
                    com.bramsgboard.mod.GBramsToolsUi.isHideSuggestionDividersEnabled(subCtx),
                    false,
                    0);
            if (inputView != null) {
                com.bramsgboard.mod.BramsThemes.syncBlankKeysOnInputViewIfNeeded(inputView);
            }
            if (inputView != null
                    && inputView.getTag(Glass.TAG_DONE) != null
                    && shouldAttachNow(inputView.isAttachedToWindow(), inputView.getWindowVisibility())) {
                Object sig = inputView.getTag(Glass.TAG_SIG);
                if (sig instanceof Runnable) {
                    inputView.removeCallbacks((Runnable) sig);
                    inputView.post((Runnable) sig);
                } else {
                    Glass.contrastChanged(inputView);
                }
            }
        } catch (Throwable ignore) {}
    }

    /** Pure root-identity check: true when a popup view lives inside the main IME window's DecorView. */
    public static boolean isSameWindowRootObj(Object popupRoot, Object imeDecorRoot, Object bodyRoot) {
        if (popupRoot == null) return false;
        return popupRoot == imeDecorRoot || popupRoot == bodyRoot;
    }

    public static boolean isInMainImeWindow(View v) {
        if (v == null) return false;
        try {
            View popupRoot = v.getRootView();
            if (popupRoot == null) return false;
            Window win = GlassWindow.imeWindow != null ? GlassWindow.imeWindow.get() : null;
            View imeDecor = win != null ? win.getDecorView() : null;
            View bRoot = GlassBody.bodyRoot();
            View bodyDecor = bRoot != null ? bRoot.getRootView() : null;
            return isSameWindowRootObj(popupRoot, imeDecor, bodyDecor);
        } catch (Throwable ignore) {
            return false;
        }
    }

    public static boolean popupWindow(
            View view, Context ctx, boolean dark, boolean panel, boolean picker, RectF shape, float radius) {
        if (isInMainImeWindow(view)) {
            return true;
        }
        return HonorGlass.window(view, ctx, dark, panel, picker, shape, radius);
    }

    public static void popupWindowOff(View view) {
        if (isInMainImeWindow(view)) {
            return;
        }
        HonorGlass.windowOff(view);
    }

    public static Drawable createPopupBlur(View key, int radius, float cornerRadius) {
        if (isInMainImeWindow(key)) {
            return null;
        }
        return GlassBody.createBlur(key, radius, cornerRadius);
    }

    public static boolean shouldUsePerKeyRenderEffect() {
        return false;
    }

    public static boolean shouldIgnoreAdaptiveTintSample(boolean typingRecentlyOrDown, boolean alreadyInitialized) {
        return shouldIgnoreAdaptiveTintSample(typingRecentlyOrDown, alreadyInitialized, GlassBody.lastPanel);
    }

    /** On the emoji and other panels the sample covers the pictures on the panel itself, so it says nothing about the app behind. */
    public static boolean shouldIgnoreAdaptiveTintSample(
            boolean typingRecentlyOrDown, boolean alreadyInitialized, boolean panelShowing) {
        return alreadyInitialized && (typingRecentlyOrDown || panelShowing);
    }

    /** Immediately strips stock inner keycap backgrounds & cleans stray comma sub-labels on Emoji/Globe keys in Liquid mode. */
    public static void onLiquidSoftKeyBound(View skv) {
        if (skv == null) return;
        try {
            Context ctx = skv.getContext();
            com.bramsgboard.mod.BramsPrefs.applyKeyboardTypefaceInTree(
                    skv, com.bramsgboard.mod.BramsThemes.isSystemFont(ctx), 0);
            if (skv instanceof ViewGroup) {
                boolean hasPrimIcon = com.bramsgboard.mod.BramsPrefs.hasVisiblePrimaryIcon(skv);
                CharSequence cdCs = skv.getContentDescription();
                String cd = cdCs != null ? cdCs.toString().toLowerCase(java.util.Locale.ROOT) : "";
                String idName = com.bramsgboard.mod.BramsPrefs.resourceEntryNameLower(skv);
                String role = com.bramsgboard.mod.BramsPrefs.detectSpecialKeyRole(skv, idName, cd, "", hasPrimIcon);
                syncSecondarySubLabelOnSpecialKey((ViewGroup) skv, "emoji".equals(role) || "language".equals(role));
                if (com.bramsgboard.mod.BramsPrefs.inHeader(skv) || com.bramsgboard.mod.BramsPrefs.isCandidate(skv)) {
                    com.bramsgboard.mod.BramsPrefs.syncSuggestionDividersInTree(
                            skv,
                            com.bramsgboard.mod.GBramsToolsUi.isHideSuggestionDividersEnabled(skv.getContext()),
                            com.bramsgboard.mod.BramsPrefs.isCandidate(skv),
                            0);
                }
            }
            if (!Prefs.b(skv.getContext(), Prefs.GLASS_ON)) return;
            Drawable bg = skv.getBackground();
            if (isLiquidOwnedDrawable(bg)) {
                GlassStyle.keyRefreshed(skv);
            }
        } catch (Throwable ignore) {}
    }

    private static void syncSecondarySubLabelOnSpecialKey(ViewGroup vg, boolean suppressSubText) {
        for (int i = 0, n = vg.getChildCount(); i < n; i++) {
            View c = vg.getChildAt(i);
            if (c == null) continue;
            int id = c.getId();
            if (c instanceof android.widget.TextView
                    && id != com.bramsgboard.mod.BramsPrefs.ID_PRIMARY_LABEL
                    && id != com.bramsgboard.mod.BramsPrefs.ID_NUMBER_LABEL) {
                float want = suppressSubText ? 0f : 1f;
                if (c.getAlpha() != want) c.setAlpha(want);
            } else if (c instanceof ViewGroup) {
                syncSecondarySubLabelOnSpecialKey((ViewGroup) c, suppressSubText);
            }
        }
    }

    private static void clearStyledTree(View v, int depth) {
        if (v == null || depth > 14) return;
        Glass.styled.remove(v);
        GlassGeometry.resetHints(v);
        if (v instanceof android.widget.ImageView) {
            if (v.getTranslationX() != 0f) v.setTranslationX(0f);
            if (v.getTranslationY() != 0f) v.setTranslationY(0f);
            if (v.getScaleX() != 1f) v.setScaleX(1f);
            if (v.getScaleY() != 1f) v.setScaleY(1f);
        }
        if (v instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) v;
            for (int i = 0, n = vg.getChildCount(); i < n; i++) {
                clearStyledTree(vg.getChildAt(i), depth + 1);
            }
        }
    }

    public static boolean isHonorAvailable() {
        try {
            return HonorGlass.available();
        } catch (Throwable t) {
            return false;
        }
    }

    public static String describeSystemGlass(Context ctx) {
        try {
            return SystemGlass.describe(ctx);
        } catch (Throwable t) {
            return "";
        }
    }

    public static boolean applyHonorPanel(View view, float radius, boolean dark) {
        try {
            return HonorGlass.available()
                    && HonorGlass.apply(view, HonorGlass.Kind.PANEL, null, radius, dark, 0.0f, 0.0f, -1);
        } catch (Throwable t) {
            return false;
        }
    }

    public static boolean isDark(Context ctx) {
        try {
            return Glass.dark(ctx);
        } catch (Throwable t) {
            return (ctx.getResources().getConfiguration().uiMode & 48) == 32;
        }
    }

    public static boolean defBool(String key) {
        try {
            return Prefs.defBool(key);
        } catch (Throwable t) {
            return true;
        }
    }

    public static int defInt(String key) {
        try {
            return Prefs.defInt(key);
        } catch (Throwable t) {
            return 50;
        }
    }

    // =========================================================================
    // LIQUID GLASS RGB LED & LIGHTING ENGINE (13 MODES + BACKLIGHT + PRESS + REFLECTIONS)
    // =========================================================================

    public static boolean shouldRenderLiquidLighting(
            String rgbMode, int backlight, int paintedOpacity, boolean pressColorOn, boolean hasActivePressOrRipple) {
        if (rgbMode != null && !"off".equals(rgbMode)) {
            return true;
        }
        if (backlight != 50 || paintedOpacity != 90) {
            return true;
        }
        return pressColorOn && hasActivePressOrRipple;
    }

    /**
     * Battery-aware frame interval for the Liquid / stock-Gboard RGB overlay (each tick redraws the whole
     * input view). Touch feedback (press decay, ripples) keeps ~30 FPS; ambient RGB animations follow the
     * same budget as the Brams canvas (24 → 12 → 7 FPS as the user stops typing) and slow down further in
     * Battery Saver. Effects and colours are unchanged — only the number of redundant frames drops.
     */
    public static long resolveLiquidRgbTickDelayMs(boolean touchFeedbackActive, long idleMs, boolean powerSave) {
        if (touchFeedbackActive) {
            return powerSave ? 42L : 33L;
        }
        if (idleMs < 8_000L) {
            return powerSave ? 66L : 42L;
        }
        if (idleMs < 20_000L) {
            return powerSave ? 110L : 84L;
        }
        return powerSave ? 180L : 140L;
    }

    private static volatile long sPowerSaveCheckedAt = -1L;
    private static volatile boolean sPowerSaveCached = false;

    static boolean isPowerSaveCached(Context ctx, long nowUptimeMs) {
        if (sPowerSaveCheckedAt >= 0L && (nowUptimeMs - sPowerSaveCheckedAt) < 2_000L) {
            return sPowerSaveCached;
        }
        sPowerSaveCheckedAt = nowUptimeMs;
        boolean ps = false;
        try {
            android.os.PowerManager pm = ctx != null
                    ? (android.os.PowerManager) ctx.getSystemService(Context.POWER_SERVICE)
                    : null;
            ps = pm != null && pm.isPowerSaveMode();
        } catch (Throwable ignore) {}
        sPowerSaveCached = ps;
        return ps;
    }

    public static boolean shouldScheduleNextLiquidRgbFrame(
            boolean windowVisible, String rgbMode, boolean hasActiveTouchDecay, boolean hasActiveRipples,
            long idleMs, boolean powerSave) {
        if (!windowVisible) {
            return false;
        }
        if (hasActiveTouchDecay || hasActiveRipples) {
            return true;
        }
        if (rgbMode == null
                || "off".equals(rgbMode)
                || "static".equals(rgbMode)
                || "reactive".equals(rgbMode)
                || "ripple".equals(rgbMode)) {
            return false;
        }
        return !com.bramsgboard.mod.BramsCanvasView.isAmbientAsleep(idleMs, powerSave);
    }

    private static final float[] sTmpHsv = new float[3]; // UI thread only

    private static int hsvColor(float h, float s, float v) {
        float hh = ((h % 360f) + 360f) % 360f;
        sTmpHsv[0] = hh;
        sTmpHsv[1] = s;
        sTmpHsv[2] = v;
        return Color.HSVToColor(sTmpHsv);
    }

    private static int withAlpha(int rgb, int alpha) {
        int a = alpha < 0 ? 0 : (alpha > 255 ? 255 : alpha);
        return (a << 24) | (rgb & 0x00FFFFFF);
    }

    /**
     * Pure crystal-glass RGB evaluator (never mixes opaque charcoal into color channels so translucent
     * Liquid lenses stay clear in both Light and Dark glass modes).
     */
    public static int computeLiquidKeyRgbColor(
            String mode, int rgbColor, int speed, int backlight,
            float cx, float cy, float bx, float by, float bw, float bh,
            float react, long nowMs) {
        float nx = bw > 1f ? Math.max(0f, Math.min(1f, (cx - bx) / bw)) : 0.5f;
        float ny = bh > 1f ? Math.max(0f, Math.min(1f, (cy - by) / bh)) : 0.5f;
        float spd = 0.35f + (Math.max(0, Math.min(100, speed)) / 100f) * 1.9f;
        float t = (nowMs % 600000L) / 1000f * spd;
        int baseCol = (rgbColor == 1)
                ? hsvColor((nx * 300f + ny * 60f), 0.88f, 1.0f)
                : (rgbColor | 0xFF000000);
        float bl = 0.25f + (Math.max(0, Math.min(100, backlight)) / 100f) * 0.75f;

        if ("static".equals(mode) || "breathing".equals(mode)
                || "reactive".equals(mode) || "ripple".equals(mode)
                || "starlight".equals(mode) || "rain".equals(mode) || "visor".equals(mode)) {
            return baseCol;
        } else if ("wave".equals(mode)) {
            return hsvColor((nx * 300f - t * 140f), 0.90f, Math.min(1f, 0.45f + 0.55f * bl));
        } else if ("waterfall".equals(mode)) {
            return hsvColor((ny * 260f - t * 150f), 0.90f, Math.min(1f, 0.45f + 0.55f * bl));
        } else if ("cycle".equals(mode)) {
            return hsvColor((t * 95f), 0.90f, Math.min(1f, 0.45f + 0.55f * bl));
        } else if ("spiral".equals(mode)) {
            double ang = Math.atan2(ny - 0.5, nx - 0.5);
            return hsvColor((float) (Math.toDegrees(ang) + t * 160f), 0.90f, Math.min(1f, 0.45f + 0.55f * bl));
        } else if ("fire".equals(mode)) {
            float flicker = (float) (0.55 + 0.45 * Math.sin(t * 5.2 + nx * 9.0));
            float heat = Math.min(1f, (ny * 0.75f + 0.25f) * flicker);
            return hsvColor(heat * 44f, 0.96f, Math.min(1f, (0.45f + heat * 0.55f) * bl));
        }
        return backlight >= 50 ? 0xFFEAF4FF : 0xFF10141C;
    }

    public static float computeLiquidKeyRgbIntensity(
            String mode, int speed, int backlight, float nx, float ny, float react, long nowMs) {
        float bl = Math.max(0, Math.min(100, backlight)) / 100f;
        if ("off".equals(mode) || mode == null) {
            return Math.abs(backlight - 50) / 50f;
        }
        if (bl <= 0.01f) return 0f;
        float spd = 0.35f + (Math.max(0, Math.min(100, speed)) / 100f) * 1.9f;
        float t = (nowMs % 600000L) / 1000f * spd;
        float factor = 1.0f;
        if ("breathing".equals(mode)) {
            factor = 0.16f + 0.84f * (float) (0.5 + 0.5 * Math.sin(t * 2.4));
        } else if ("reactive".equals(mode) || "ripple".equals(mode)) {
            factor = Math.max(0.08f, Math.min(1f, react));
        } else if ("starlight".equals(mode)) {
            int hash = ((int) (nx * 13f) * 73856093) ^ ((int) (ny * 7f) * 19349663);
            factor = 0.10f + 0.90f * (float) Math.max(0.0, Math.sin(t * 3.1 + (hash & 63)));
        } else if ("rain".equals(mode)) {
            float drop = ((ny - t * 0.85f + ((int) (nx * 10f)) * 0.37f) % 1.0f + 1.0f) % 1.0f;
            factor = drop < 0.38f ? (1f - drop / 0.38f) : 0.08f;
        } else if ("visor".equals(mode)) {
            float scan = (float) (0.5 + 0.45 * Math.sin(t * 2.8));
            factor = 0.08f + 0.92f * Math.max(0f, 1f - Math.abs(nx - scan) * 4.0f);
        }
        return (0.28f + 0.72f * bl) * factor;
    }

    public static void onLightingPrefsChanged(View liveInputView) {
        if (liveInputView != null) {
            sLastTouchMs = SystemClock.uptimeMillis();
            liveInputView.invalidate();
        }
    }

    public static void onLiquidTouchDown(View inputView, int pid, View key, float x, float y) {
        long now = SystemClock.uptimeMillis();
        sLastTouchMs = now;
        if (pid >= 0 && pid < MAX_PTRS) {
            sPtrKey[pid] = key;
        }
        if (key == null || !"space".equals(com.bramsgboard.mod.BramsPrefs.classifyKeyKind(key))) {
            sRippleX[sRippleHead] = x;
            sRippleY[sRippleHead] = y;
            sRippleStartMs[sRippleHead] = now;
            sRippleHead = (sRippleHead + 1) % RIPPLE_SLOTS;
        }
        if (inputView != null) {
            inputView.invalidate();
        }
    }

    public static void onLiquidTouchMove(View inputView, int pid, float x, float y) {
        if (pid < 0 || pid >= MAX_PTRS || inputView == null) return;
        View prev = sPtrKey[pid];
        View cur = com.bramsgboard.mod.BramsPrefs.findSoftKeyAt(inputView, x, y, prev);
        if (cur != prev) {
            long now = SystemClock.uptimeMillis();
            sLastTouchMs = now;
            if (prev != null) {
                recordDecay(prev, now);
            }
            sPtrKey[pid] = cur;
            inputView.invalidate();
        }
    }

    public static void onLiquidTouchUp(View inputView, int pid) {
        if (pid >= 0 && pid < MAX_PTRS) {
            View prev = sPtrKey[pid];
            sPtrKey[pid] = null;
            if (prev != null) {
                long now = SystemClock.uptimeMillis();
                sLastTouchMs = now;
                recordDecay(prev, now);
                if (inputView != null) {
                    inputView.invalidate();
                }
            }
        }
    }

    public static void onLiquidTouchCancelAll(View inputView) {
        long now = SystemClock.uptimeMillis();
        boolean any = false;
        for (int i = 0; i < MAX_PTRS; i++) {
            if (sPtrKey[i] != null) {
                recordDecay(sPtrKey[i], now);
                sPtrKey[i] = null;
                any = true;
            }
        }
        if (any && inputView != null) {
            inputView.invalidate();
        }
    }

    private static void recordDecay(View key, long nowMs) {
        for (int i = 0; i < DECAY_SLOTS; i++) {
            if (sDecayViews[i] == key) {
                sDecayStartMs[i] = nowMs;
                return;
            }
        }
        sDecayViews[sDecayHead] = key;
        sDecayStartMs[sDecayHead] = nowMs;
        sDecayHead = (sDecayHead + 1) % DECAY_SLOTS;
    }

    private static void clearTransientTouchLighting(View inputView) {
        for (int i = 0; i < MAX_PTRS; i++) sPtrKey[i] = null;
        for (int i = 0; i < DECAY_SLOTS; i++) {
            sDecayViews[i] = null;
            sDecayStartMs[i] = 0L;
        }
        for (int i = 0; i < RIPPLE_SLOTS; i++) {
            sRippleStartMs[i] = 0L;
        }
        if (inputView != null) {
            Object tick = inputView.getTag(TAG_LIQUID_RGB_TICK);
            if (tick instanceof Runnable) {
                inputView.removeCallbacks((Runnable) tick);
            }
        }
    }

    private static boolean hasActivePressOrDecay(long nowMs) {
        for (int i = 0; i < MAX_PTRS; i++) {
            if (sPtrKey[i] != null) return true;
        }
        for (int i = 0; i < DECAY_SLOTS; i++) {
            if (sDecayViews[i] != null && (nowMs - sDecayStartMs[i]) < 420L) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasActiveRipples(long nowMs) {
        for (int i = 0; i < RIPPLE_SLOTS; i++) {
            long t0 = sRippleStartMs[i];
            if (t0 > 0L && (nowMs - t0) >= 0L && (nowMs - t0) < 740L) {
                return true;
            }
        }
        return false;
    }

    private static float keyPressMix(View key, long nowMs) {
        for (int i = 0; i < MAX_PTRS; i++) {
            if (sPtrKey[i] == key) return 1.0f;
        }
        float best = 0f;
        for (int i = 0; i < DECAY_SLOTS; i++) {
            if (sDecayViews[i] == key) {
                long age = nowMs - sDecayStartMs[i];
                if (age >= 0L && age < 420L) {
                    float f = 1f - (age / 420f);
                    best = Math.max(best, f * f);
                } else {
                    sDecayViews[i] = null;
                }
            }
        }
        return best;
    }

    private static float evalRippleAt(float cx, float cy, float boardW, long nowMs) {
        float best = 0f;
        float maxRadius = Math.max(120f, boardW * 0.95f);
        float bandW = Math.max(48f, boardW * 0.24f);
        for (int i = 0; i < RIPPLE_SLOTS; i++) {
            long t0 = sRippleStartMs[i];
            if (t0 <= 0L) continue;
            long age = nowMs - t0;
            if (age < 0L || age >= 740L) continue;
            float prog = age / 740f;
            float dist = (float) Math.hypot(cx - sRippleX[i], cy - sRippleY[i]);
            float ring = 1f - (Math.abs(dist - prog * maxRadius) / bandW);
            if (ring > 0f) {
                best = Math.max(best, ring * (1f - prog * 0.85f));
            }
        }
        return best;
    }

    private static void ensureRenderScratch() {
        if (sFillPaint == null) {
            sFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            sFillPaint.setStyle(Paint.Style.FILL);
            sGlowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            sGlowPaint.setStyle(Paint.Style.STROKE);
            sRimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            sRimPaint.setStyle(Paint.Style.STROKE);
            sLipPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            sLipPaint.setStyle(Paint.Style.STROKE);
            sTmpOutline = new Outline();
            sTmpViewRect = new Rect();
            sTmpOutlineRect = new Rect();
            sTmpGdRect = new Rect();
            sTmpPadRect = new Rect();
            sTmpLabelRect = new Rect();
            sTmpCapRect = new RectF();
            sTmpInnerRect = new RectF();
            sTmpClipBox = new float[4];
            sTmpOriginXY = new float[2];
            sTmpKeyScale = new float[]{1f, 1f};
            sTmpHasGdBounds = new boolean[1];
            sTmpGdMaxRad = new float[1];
            sFallbackKeys = new ArrayList<View>(48);
        }
    }

    private static int clampAlpha(int a) {
        return a < 0 ? 0 : (a > 255 ? 255 : a);
    }

    public static int computeStockGboardFillAlpha(
            boolean dark, boolean rgbOn, boolean pressColorOn, float inten, float pressMix) {
        if (rgbOn) {
            return clampAlpha(Math.round((dark ? 22f : 15f) * inten + pressMix * (dark ? 42f : 32f)));
        }
        return clampAlpha(Math.round(
                (pressColorOn && pressMix > 0.02f) ? (pressMix * (dark ? 64f : 50f)) : ((dark ? 16f : 12f) * inten)));
    }

    public static int computeStockGboardHaloAlpha(
            boolean dark, boolean rgbOn, boolean pressColorOn, float inten, float pressMix) {
        if (rgbOn) {
            return Math.min(115, clampAlpha(Math.round((dark ? 54f : 38f) * inten + pressMix * 34f)));
        }
        return Math.min(115, clampAlpha(Math.round(
                (pressColorOn && pressMix > 0.02f) ? (pressMix * 72f) : (26f * inten))));
    }

    public static int computeStockGboardRimAlpha(
            boolean dark, boolean rgbOn, boolean pressColorOn, float inten, float pressMix) {
        if (rgbOn) {
            return Math.min(252, clampAlpha(Math.round((dark ? 218f : 196f) * inten + pressMix * 36f)));
        }
        return Math.min(252, clampAlpha(Math.round(
                (pressColorOn && pressMix > 0.02f) ? (pressMix * 224f) : (105f * inten))));
    }

    /**
     * Determines whether a Stock Gboard key should draw an explicit keycap border rim/cushion in post-draw lighting.
     * When "Viền phím" (keyBorderEnabled) is OFF, borderless letter/modifier keys have NO keycap outline and must NEVER
     * have synthetic rectangular rims painted around them (only pill keys like space/enter keep real cap surfaces).
     */
    public static boolean shouldDrawStockGboardKeyBorderRim(
            boolean keyBorderEnabled,
            String keyKind,
            boolean hasRealCapDrawable,
            boolean rgbOn,
            boolean pressColorOn,
            float pressMix) {
        if (keyBorderEnabled) {
            return true;
        }
        return "space".equals(keyKind) || "enter".equals(keyKind) || hasRealCapDrawable;
    }

    /**
     * When "Viền phím" is OFF on Stock Gboard and neither RGB nor an active custom key-press color is firing,
     * static backlight / functional-key opacity settings must not paint synthetic boxes over borderless keys.
     */
    public static boolean shouldSkipBorderlessStockGboardStaticLighting(
            boolean keyBorderEnabled,
            String keyKind,
            boolean hasRealCapDrawable,
            boolean rgbOn,
            boolean pressColorOn,
            float pressMix) {
        if (keyBorderEnabled || "space".equals(keyKind) || "enter".equals(keyKind) || hasRealCapDrawable) {
            return false;
        }
        return !rgbOn && !(pressColorOn && pressMix > 0.02f);
    }

    public static void drawStockGboardKeyLighting(
            Canvas canvas,
            RectF capRect,
            float rad,
            float dp,
            boolean dark,
            boolean rgbOn,
            boolean pressColorOn,
            int keyCol,
            float inten,
            float pressMix,
            Paint fillPaint,
            Paint glowPaint,
            Paint cushionPaint,
            Paint rimPaint,
            RectF scratchRect) {
        drawStockGboardKeyLighting(
                canvas, capRect, rad, dp, dark, true, "key", true,
                rgbOn, pressColorOn, keyCol, inten, pressMix,
                fillPaint, glowPaint, cushionPaint, rimPaint, scratchRect);
    }

    public static void drawStockGboardKeyLighting(
            Canvas canvas,
            RectF capRect,
            float rad,
            float dp,
            boolean dark,
            boolean keyBorderEnabled,
            String keyKind,
            boolean hasRealCapDrawable,
            boolean rgbOn,
            boolean pressColorOn,
            int keyCol,
            float inten,
            float pressMix,
            Paint fillPaint,
            Paint glowPaint,
            Paint cushionPaint,
            Paint rimPaint,
            RectF scratchRect) {
        if (shouldSkipBorderlessStockGboardStaticLighting(
                keyBorderEnabled, keyKind, hasRealCapDrawable, rgbOn, pressColorOn, pressMix)) {
            return;
        }
        boolean allowBorderRim = shouldDrawStockGboardKeyBorderRim(
                keyBorderEnabled, keyKind, hasRealCapDrawable, rgbOn, pressColorOn, pressMix);
        int fillA = computeStockGboardFillAlpha(dark, rgbOn, pressColorOn, inten, pressMix);
        if (!allowBorderRim) {
            fillA = Math.round(fillA * (pressMix > 0.05f ? 0.85f : 0.48f));
        }
        if (fillA > 2) {
            fillPaint.setColor(withAlpha(keyCol, fillA));
            canvas.drawRoundRect(capRect, rad, rad, fillPaint);
        }
        int haloA = computeStockGboardHaloAlpha(dark, rgbOn, pressColorOn, inten, pressMix);
        if (!allowBorderRim) {
            haloA = Math.round(haloA * 0.55f);
        }
        if (haloA > 3) {
            scratchRect.set(capRect);
            float haloInset = 0.30f * dp;
            scratchRect.inset(haloInset, haloInset);
            glowPaint.setStrokeWidth(Math.max(1.5f, 3.3f * dp));
            glowPaint.setColor(withAlpha(keyCol, haloA));
            float haloRad = Math.max(1f, rad - haloInset);
            canvas.drawRoundRect(scratchRect, haloRad, haloRad, glowPaint);
        }
        if (!allowBorderRim) {
            return;
        }
        int cushionA = Math.min(155, Math.round(haloA * 1.38f));
        if (cushionA > 4 && capRect.width() > 6f * dp && capRect.height() > 6f * dp) {
            scratchRect.set(capRect);
            float cushInset = 1.15f * dp;
            scratchRect.inset(cushInset, cushInset);
            cushionPaint.setStrokeWidth(Math.max(1f, 1.85f * dp));
            cushionPaint.setColor(withAlpha(keyCol, cushionA));
            float cushRad = Math.max(1f, rad - cushInset);
            canvas.drawRoundRect(scratchRect, cushRad, cushRad, cushionPaint);
        }
        int rimA = computeStockGboardRimAlpha(dark, rgbOn, pressColorOn, inten, pressMix);
        if (rimA > 4) {
            scratchRect.set(capRect);
            float rimInset = 0.55f * dp;
            scratchRect.inset(rimInset, rimInset);
            int coreCol = dark
                    ? com.bramsgboard.mod.BramsEffects.lerpColor(0.18f + pressMix * 0.14f, keyCol, 0xFFFFFFFF)
                    : keyCol;
            rimPaint.setStrokeWidth(Math.max(1f, 1.28f * dp));
            rimPaint.setColor(withAlpha(coreCol, rimA));
            float rimRad = Math.max(1f, rad - rimInset);
            canvas.drawRoundRect(scratchRect, rimRad, rimRad, rimPaint);
        }
    }

    /**
     * Matches Stock Gboard inner keytop surface tags (e.g. ".keytop.for-action-key", ".keytop.for-modifier-key",
     * ".keytop.for-capslock-key", ".keytop.for-space-bar", ".space_bar") while rejecting outer holder wrappers
     * ("-holder"), transparent placeholders (".keytop.transparent"), and popup views ("-popup").
     */
    public static boolean isKeytopRoleTag(Object tagObj) {
        if (!(tagObj instanceof String)) return false;
        String t = (String) tagObj;
        if (t.isEmpty()
                || t.contains("-holder")
                || t.contains(".popup-item")
                || t.contains("keytop-popup")
                || t.contains(".transparent")) {
            return false;
        }
        return t.contains(".keytop") || t.contains(".space_bar");
    }

    public static boolean isValidLocalKeycapRect(int left, int top, int right, int bottom, int viewW, int viewH) {
        if (viewW <= 0 || viewH <= 0) return false;
        int w = right - left;
        int h = bottom - top;
        return w > 4 && h > 4
                && left >= -2 && top >= -2
                && right <= viewW + 2 && bottom <= viewH + 4;
    }

    /**
     * Pure, allocation-free reconciler for Stock Gboard keycap local [L,T,R,B] & corner radius inside its surface View:
     * 1. Excludes classic Lrqj bottom shadow when GradientDrawable face shares [L,T,R] with Outline but has smaller bottom.
     * 2. Preserves Silk/M3 Lrom full outer Outline & stadium/pill radius (e.g. '?123' & '✓' Enter radius = min(w,h)/2).
     * 3. Falls back cleanly to Drawable padding -> View padding -> inner-child full bounds -> asymmetric Gboard ratios.
     */
    public static float reconcileStockGboardKeycapLocalGeometry(
            int viewW,
            int viewH,
            float dp,
            boolean isInnerKeytopChild,
            String keyKind,
            boolean hasOutlineRect,
            int outL,
            int outT,
            int outR,
            int outB,
            float outlineRad,
            boolean hasGdBounds,
            int gdL,
            int gdT,
            int gdR,
            int gdB,
            float gdMaxRad,
            boolean hasBgPad,
            int bgPadL,
            int bgPadT,
            int bgPadR,
            int bgPadB,
            int vPadL,
            int vPadT,
            int vPadR,
            int vPadB,
            boolean isSingleLetter,
            float stdLetterW,
            float labelCenterX,
            RectF outLocalRect) {
        float l;
        float t;
        float r;
        float b;

        boolean validOutline = hasOutlineRect && isValidLocalKeycapRect(outL, outT, outR, outB, viewW, viewH);
        boolean validGd = hasGdBounds && isValidLocalKeycapRect(gdL, gdT, gdR, gdB, viewW, viewH);

        if (validOutline && validGd) {
            boolean bottomOnlyShadow = Math.abs(gdL - outL) <= 1
                    && Math.abs(gdT - outT) <= 1
                    && Math.abs(gdR - outR) <= 1
                    && outB > gdB
                    && (outB - gdB) <= Math.max(8, Math.round(4f * dp));
            if (bottomOnlyShadow) {
                l = gdL;
                t = gdT;
                r = gdR;
                b = gdB;
            } else {
                l = outL;
                t = outT;
                r = outR;
                b = outB;
            }
        } else if (validOutline) {
            l = outL;
            t = outT;
            r = outR;
            b = outB;
        } else if (validGd) {
            l = gdL;
            t = gdT;
            r = gdR;
            b = gdB;
        } else if (hasBgPad && ((bgPadL | bgPadT | bgPadR | bgPadB) != 0)
                && isValidLocalKeycapRect(bgPadL, bgPadT, viewW - bgPadR, viewH - bgPadB, viewW, viewH)) {
            l = bgPadL;
            t = bgPadT;
            r = viewW - bgPadR;
            b = viewH - bgPadB;
        } else if (((vPadL | vPadT | vPadR | vPadB) != 0)
                && isValidLocalKeycapRect(vPadL, vPadT, viewW - vPadR, viewH - vPadB, viewW, viewH)) {
            l = vPadL;
            t = vPadT;
            r = viewW - vPadR;
            b = viewH - vPadB;
        } else if (isInnerKeytopChild) {
            l = 0f;
            t = 0f;
            r = viewW;
            b = viewH;
        } else {
            float insetX = Math.min(3.0f * dp, viewW * 0.08f);
            float insetTop = Math.min(1.5f * dp, viewH * 0.04f);
            float insetBot = Math.min(6.5f * dp, viewH * 0.14f);
            l = insetX;
            t = insetTop;
            r = viewW - insetX;
            b = viewH - insetBot;
            if (isSingleLetter && stdLetterW > 8f && viewW > stdLetterW * 1.25f && labelCenterX > 0f) {
                float capW = Math.max(8f, stdLetterW - insetX * 2f);
                float cl = Math.max(0f, Math.min(viewW - capW, labelCenterX - capW * 0.5f));
                l = cl;
                r = cl + capW;
            }
        }

        if (l < 0f) l = 0f;
        if (t < 0f) t = 0f;
        if (r > viewW) r = viewW;
        if (b > viewH) b = viewH;

        outLocalRect.left = l;
        outLocalRect.top = t;
        outLocalRect.right = r;
        outLocalRect.bottom = b;

        float capW = r - l;
        float capH = b - t;
        if (capW <= 4f || capH <= 4f) {
            return -1f;
        }
        float maxRad = Math.min(capW, capH) * 0.5f;
        if (validOutline && outlineRad > 0.5f) {
            return Math.min(outlineRad, maxRad);
        }
        if (gdMaxRad > 0.5f) {
            return Math.min(gdMaxRad, maxRad);
        }
        if ("enter".equals(keyKind) || (isInnerKeytopChild && "layout".equals(keyKind))) {
            return maxRad;
        }
        return Math.min(8.0f * dp, maxRad);
    }

    private static View findInnerKeytopChild(ViewGroup vg, int baseW, int baseH, int depth) {
        if (vg == null || depth > 3) return null;
        for (int i = 0, n = vg.getChildCount(); i < n; i++) {
            View c = vg.getChildAt(i);
            if (c == null || c.getVisibility() != View.VISIBLE) continue;
            if (c instanceof TextView || c instanceof ImageView) continue;
            int cw = c.getWidth();
            int ch = c.getHeight();
            if (cw <= 4 || ch <= 4) continue;
            if (cw >= baseW * 0.45f && ch >= baseH * 0.45f && isKeytopRoleTag(c.getTag())
                    && (c.getBackground() != null || vg.getBackground() == null)) {
                return c;
            }
            if (c instanceof ViewGroup) {
                View hit = findInnerKeytopChild((ViewGroup) c, baseW, baseH, depth + 1);
                if (hit != null) return hit;
            }
        }
        return null;
    }

    private static View resolveStockGboardKeytopView(View skv) {
        if (!(skv instanceof ViewGroup)) return skv;
        View base = skv;
        View host = skv.findViewById(com.bramsgboard.mod.BramsThemes.ID_SOFTKEY_HOST);
        if (host != null && host != skv && host.getVisibility() == View.VISIBLE
                && host.getWidth() > 4 && host.getHeight() > 4) {
            base = host;
        }
        if (base instanceof ViewGroup) {
            View inner = findInnerKeytopChild((ViewGroup) base, base.getWidth(), base.getHeight(), 0);
            if (inner != null) {
                return inner;
            }
        }
        return base;
    }

    public static Object unwrapDelegateFieldObject(Object wrapper) {
        if (wrapper == null) return null;
        try {
            java.lang.reflect.Field f = wrapper.getClass().getDeclaredField("delegate");
            f.setAccessible(true);
            Object inner = f.get(wrapper);
            if (inner != null && inner != wrapper) {
                return inner;
            }
        } catch (Throwable ignore) {}
        return wrapper;
    }

    public static Drawable unwrapDelegateDrawableField(Drawable d) {
        if (d == null
                || d instanceof GradientDrawable
                || d instanceof LayerDrawable
                || d instanceof DrawableWrapper
                || d instanceof DrawableContainer
                || d instanceof ShapeDrawable
                || d instanceof ColorDrawable) {
            return d;
        }
        Object inner = unwrapDelegateFieldObject(d);
        return (inner instanceof Drawable) ? (Drawable) inner : d;
    }

    private static void extractDrawableGradientBoundsAndRadius(
            Drawable d,
            int viewW,
            int viewH,
            Rect outFirstBounds,
            boolean[] hasFirstBounds,
            float[] maxRadOut,
            int depth) {
        if (d == null || depth > 8) return;
        if (d instanceof GradientDrawable) {
            GradientDrawable gd = (GradientDrawable) d;
            Rect b = gd.getBounds();
            if (!hasFirstBounds[0] && b != null
                    && isValidLocalKeycapRect(b.left, b.top, b.right, b.bottom, viewW, viewH)) {
                outFirstBounds.set(b);
                hasFirstBounds[0] = true;
            }
            float r = 0f;
            try {
                r = gd.getCornerRadius();
            } catch (Throwable ignore) {}
            if (r <= 0.5f) {
                try {
                    float[] radii = gd.getCornerRadii();
                    if (radii != null && radii.length >= 8) {
                        float sum = 0f;
                        int cnt = 0;
                        for (int k = 0; k < 8; k += 2) {
                            if (radii[k] > 0f) {
                                sum += radii[k];
                                cnt++;
                            }
                        }
                        if (cnt > 0) r = sum / cnt;
                    }
                } catch (Throwable ignore) {}
            }
            if (r > maxRadOut[0]) {
                maxRadOut[0] = r;
            }
            return;
        }
        if (d instanceof ShapeDrawable || d instanceof ColorDrawable) {
            if (!hasFirstBounds[0]) {
                Rect b = d.getBounds();
                if (b != null
                        && (b.left > 0 || b.top > 0 || b.right < viewW || b.bottom < viewH)
                        && isValidLocalKeycapRect(b.left, b.top, b.right, b.bottom, viewW, viewH)) {
                    outFirstBounds.set(b);
                    hasFirstBounds[0] = true;
                }
            }
            return;
        }
        if (d instanceof DrawableWrapper) {
            extractDrawableGradientBoundsAndRadius(
                    ((DrawableWrapper) d).getDrawable(),
                    viewW, viewH, outFirstBounds, hasFirstBounds, maxRadOut, depth + 1);
            return;
        }
        if (d instanceof LayerDrawable) {
            LayerDrawable ld = (LayerDrawable) d;
            for (int i = 0, n = ld.getNumberOfLayers(); i < n; i++) {
                extractDrawableGradientBoundsAndRadius(
                        ld.getDrawable(i),
                        viewW, viewH, outFirstBounds, hasFirstBounds, maxRadOut, depth + 1);
            }
            return;
        }
        if (d instanceof DrawableContainer) {
            Drawable cur = d.getCurrent();
            if (cur != null && cur != d) {
                extractDrawableGradientBoundsAndRadius(
                        cur, viewW, viewH, outFirstBounds, hasFirstBounds, maxRadOut, depth + 1);
            }
            return;
        }
        Drawable delegated = unwrapDelegateDrawableField(d);
        if (delegated != null && delegated != d) {
            extractDrawableGradientBoundsAndRadius(
                    delegated, viewW, viewH, outFirstBounds, hasFirstBounds, maxRadOut, depth + 1);
        }
    }

    private static boolean computeOriginAndClipInAncestor(
            View child, View stopAtAncestor, float[] outOriginXY, float[] outClipBox) {
        if (child == null) return false;
        int cw = child.getWidth();
        int ch = child.getHeight();
        if (cw <= 0 || ch <= 0) return false;
        outClipBox[0] = 0f;
        outClipBox[1] = 0f;
        outClipBox[2] = cw;
        outClipBox[3] = ch;
        float ox = 0f;
        float oy = 0f;
        float fullW = cw;
        float fullH = ch;
        View cur = child;
        int guard = 0;
        while (cur != stopAtAncestor && guard++ < 24) {
            ViewParent vp = cur.getParent();
            if (!(vp instanceof ViewGroup)) {
                break;
            }
            ViewGroup vg = (ViewGroup) vp;
            if (com.bramsgboard.mod.BramsPrefs.isScaledKeyContainer(cur)) {
                float px = cur.getPivotX();
                float py = cur.getPivotY();
                ox = com.bramsgboard.mod.BramsPrefs.scaleAboutPivot(ox, px, cur.getScaleX());
                oy = com.bramsgboard.mod.BramsPrefs.scaleAboutPivot(oy, py, cur.getScaleY());
                com.bramsgboard.mod.BramsPrefs.scaleBoxAboutPivot(outClipBox, px, py, cur.getScaleX(), cur.getScaleY());
                fullW *= cur.getScaleX();
                fullH *= cur.getScaleY();
            }
            float dx = cur.getLeft() + cur.getTranslationX() - vg.getScrollX();
            float dy = cur.getTop() + cur.getTranslationY() - vg.getScrollY();
            ox += dx;
            oy += dy;
            boolean clip = vg.getClipChildren();
            if (!com.bramsgboard.mod.BramsPrefs.intersectChildBoundsWithParent(
                    outClipBox,
                    cur.getLeft(),
                    cur.getTop(),
                    cur.getTranslationX(),
                    cur.getTranslationY(),
                    vg.getScrollX(),
                    vg.getScrollY(),
                    vg.getWidth(),
                    vg.getHeight(),
                    clip)) {
                return false;
            }
            cur = vg;
        }
        if (!com.bramsgboard.mod.BramsPrefs.hasSufficientVisibleKeyArea(
                outClipBox, Math.round(fullW), Math.round(fullH))) {
            return false;
        }
        outOriginXY[0] = ox;
        outOriginXY[1] = oy;
        return true;
    }

    private static float estimateStandardLetterWidth(ArrayList<View> keys, float boardW) {
        float sum = 0f;
        int cnt = 0;
        float maxCandidate = boardW * 0.135f;
        float minCandidate = boardW * 0.065f;
        for (int i = 0, n = keys.size(); i < n; i++) {
            View kv = keys.get(i);
            if (kv == null || kv.getVisibility() != View.VISIBLE) continue;
            View host = (kv instanceof ViewGroup)
                    ? kv.findViewById(com.bramsgboard.mod.BramsThemes.ID_SOFTKEY_HOST)
                    : null;
            int w = (host != null && host.getVisibility() == View.VISIBLE && host.getWidth() > 4)
                    ? host.getWidth()
                    : kv.getWidth();
            if (w >= minCandidate && w <= maxCandidate) {
                sum += w;
                cnt++;
            }
        }
        return cnt >= 5 ? (sum / cnt) : (boardW * 0.10f);
    }

    /**
     * Resolves exact keycap bounds in rootVg (InputView) coordinates & corner radius for both Liquid and Stock Gboard.
     * Returns corner radius >= 0f on success, or -1f when invisible/clipped out.
     */
    private static float resolveOverlayKeycapGeometry(
            View kv,
            ViewGroup rootVg,
            boolean isLiquid,
            boolean isGboard,
            float dp,
            float stdLetterW,
            String keyKind,
            RectF outCapRect) {
        // Key sizes below are layout sizes; one-handed mode shows them smaller.
        com.bramsgboard.mod.BramsPrefs.computeContainerScale(kv, rootVg, sTmpKeyScale);
        final float csx = sTmpKeyScale[0];
        final float csy = sTmpKeyScale[1];
        if (isGboard) {
            View surface = resolveStockGboardKeytopView(kv);
            if (surface == null || surface.getVisibility() != View.VISIBLE) return -1f;
            int sw = surface.getWidth();
            int sh = surface.getHeight();
            if (sw <= 4 || sh <= 4) return -1f;
            if (!computeOriginAndClipInAncestor(surface, rootVg, sTmpOriginXY, sTmpClipBox)) {
                return -1f;
            }

            View host = (kv instanceof ViewGroup)
                    ? kv.findViewById(com.bramsgboard.mod.BramsThemes.ID_SOFTKEY_HOST)
                    : null;
            boolean isInnerKeytopChild = (surface != kv) && (surface != host);

            Drawable bg = unwrapDelegateDrawableField(surface.getBackground());
            boolean hasOutlineRect = false;
            float outlineRad = 0f;
            sTmpHasGdBounds[0] = false;
            sTmpGdMaxRad[0] = 0f;
            boolean hasBgPad = false;
            sTmpPadRect.set(0, 0, 0, 0);

            if (bg != null) {
                try {
                    sTmpOutline.setEmpty();
                    bg.getOutline(sTmpOutline);
                    hasOutlineRect = sTmpOutline.getRect(sTmpOutlineRect);
                    outlineRad = sTmpOutline.getRadius();
                } catch (Throwable ignore) {
                    hasOutlineRect = false;
                    outlineRad = 0f;
                }
                extractDrawableGradientBoundsAndRadius(
                        bg, sw, sh, sTmpGdRect, sTmpHasGdBounds, sTmpGdMaxRad, 0);
                if (!hasOutlineRect && !sTmpHasGdBounds[0]) {
                    try {
                        hasBgPad = bg.getPadding(sTmpPadRect);
                    } catch (Throwable ignore) {
                        hasBgPad = false;
                    }
                }
            }

            boolean singleLetter = false;
            float labelCx = -1f;
            if (!hasOutlineRect && !sTmpHasGdBounds[0] && !isInnerKeytopChild && sw > stdLetterW * 1.25f) {
                TextView mtv = com.bramsgboard.mod.BramsPrefs.findMainText(surface);
                if (mtv != null && mtv.getText() != null) {
                    String s = mtv.getText().toString().trim();
                    if (s.length() == 1 && Character.isLetter(s.charAt(0)) && surface instanceof ViewGroup) {
                        singleLetter = true;
                        sTmpLabelRect.set(0, 0, mtv.getWidth(), mtv.getHeight());
                        ((ViewGroup) surface).offsetDescendantRectToMyCoords(mtv, sTmpLabelRect);
                        labelCx = (sTmpLabelRect.left + sTmpLabelRect.right) * 0.5f;
                    }
                }
            }

            float rad = reconcileStockGboardKeycapLocalGeometry(
                    sw, sh, dp, isInnerKeytopChild, keyKind,
                    hasOutlineRect,
                    sTmpOutlineRect.left, sTmpOutlineRect.top, sTmpOutlineRect.right, sTmpOutlineRect.bottom,
                    outlineRad,
                    sTmpHasGdBounds[0],
                    sTmpGdRect.left, sTmpGdRect.top, sTmpGdRect.right, sTmpGdRect.bottom,
                    sTmpGdMaxRad[0],
                    hasBgPad,
                    sTmpPadRect.left, sTmpPadRect.top, sTmpPadRect.right, sTmpPadRect.bottom,
                    surface.getPaddingLeft(), surface.getPaddingTop(), surface.getPaddingRight(), surface.getPaddingBottom(),
                    singleLetter, stdLetterW, labelCx,
                    outCapRect);
            if (rad < 0f) return -1f;

            float capL = Math.max(sTmpClipBox[0], sTmpOriginXY[0] + outCapRect.left * csx);
            float capT = Math.max(sTmpClipBox[1], sTmpOriginXY[1] + outCapRect.top * csy);
            float capR = Math.min(sTmpClipBox[2], sTmpOriginXY[0] + outCapRect.right * csx);
            float capB = Math.min(sTmpClipBox[3], sTmpOriginXY[1] + outCapRect.bottom * csy);
            outCapRect.set(capL, capT, capR, capB);
            if (outCapRect.width() <= 4f || outCapRect.height() <= 4f) return -1f;

            float sx = kv.getScaleX()
                    * ((host != null && host != kv) ? host.getScaleX() : 1f)
                    * (isInnerKeytopChild ? surface.getScaleX() : 1f);
            float sy = kv.getScaleY()
                    * ((host != null && host != kv) ? host.getScaleY() : 1f)
                    * (isInnerKeytopChild ? surface.getScaleY() : 1f);
            if (Math.abs(sx - 1f) > 0.005f || Math.abs(sy - 1f) > 0.005f) {
                float mcx = outCapRect.centerX();
                float mcy = outCapRect.centerY();
                float hw = outCapRect.width() * 0.5f * sx;
                float hh = outCapRect.height() * 0.5f * sy;
                outCapRect.set(mcx - hw, mcy - hh, mcx + hw, mcy + hh);
            }
            return Math.min(rad * Math.min(csx, csy), Math.min(outCapRect.width(), outCapRect.height()) * 0.5f);
        }

        if (!com.bramsgboard.mod.BramsPrefs.computeClippedRectInAncestor(kv, rootVg, sTmpViewRect)) {
            return -1f;
        }
        Object capObj = isLiquid ? kv.getTag(TAG_CAP_INLINED) : null;
        if (capObj instanceof RectF) {
            RectF cr = (RectF) capObj;
            outCapRect.set(
                    sTmpViewRect.left + cr.left * csx,
                    sTmpViewRect.top + cr.top * csy,
                    sTmpViewRect.left + cr.right * csx,
                    sTmpViewRect.top + cr.bottom * csy);
        } else {
            float insetX = 3.0f * dp * csx;
            float insetY = 5.0f * dp * csy;
            outCapRect.set(
                    sTmpViewRect.left + insetX,
                    sTmpViewRect.top + insetY,
                    sTmpViewRect.right - insetX,
                    sTmpViewRect.bottom - insetY);
        }
        if (outCapRect.width() <= 4f || outCapRect.height() <= 4f) return -1f;

        float sx = kv.getScaleX();
        float sy = kv.getScaleY();
        if (Math.abs(sx - 1f) > 0.005f || Math.abs(sy - 1f) > 0.005f) {
            float mcx = outCapRect.centerX();
            float mcy = outCapRect.centerY();
            float hw = outCapRect.width() * 0.5f * sx;
            float hh = outCapRect.height() * 0.5f * sy;
            outCapRect.set(mcx - hw, mcy - hh, mcx + hw, mcy + hh);
        }
        Object radObj = isLiquid ? kv.getTag(TAG_CAP_R_INLINED) : null;
        return (radObj instanceof Float)
                ? ((Float) radObj).floatValue() * Math.min(csx, csy)
                : Math.min(10.5f * dp, outCapRect.height() * 0.5f);
    }

    private static int resolveLiquidPressColor(Context ctx, boolean dark) {
        int[] pal = com.bramsgboard.mod.BramsThemes.resolveActivePalette(ctx);
        int fallbackAcc = (pal != null && pal.length > com.bramsgboard.mod.BramsThemes.C_KEY_ACCENT)
                ? (pal[com.bramsgboard.mod.BramsThemes.C_KEY_ACCENT] | 0xFF000000)
                : 0xFF3F7FFF;
        return com.bramsgboard.mod.BramsThemes.resolvePressColorForContext(ctx, fallbackAcc);
    }

    private static void collectBodySoftKeys(ViewGroup rootVg, ViewGroup vg, ArrayList<View> out, int depth) {
        if (vg == null || depth > 12) return;
        View activeBody = (vg.getId() == com.bramsgboard.mod.BramsThemes.ID_BODY_HOLDER && vg.getChildCount() > 1)
                ? com.bramsgboard.mod.BramsThemes.resolveActiveBodyKeyboardView(vg)
                : null;
        for (int i = 0, n = vg.getChildCount(); i < n; i++) {
            View c = vg.getChildAt(i);
            if (c == null || c.getVisibility() != View.VISIBLE || c.getWidth() <= 0 || c.getHeight() <= 0) {
                continue;
            }
            if (activeBody != null && !com.bramsgboard.mod.BramsThemes.shouldCollectFromBodyChildObj(c, activeBody)) {
                continue;
            }
            if (com.bramsgboard.mod.BramsPrefs.isSoftKeyView(c)) {
                if (!com.bramsgboard.mod.BramsPrefs.inHeader(c)
                        && !com.bramsgboard.mod.BramsPrefs.isCandidate(c)
                        && com.bramsgboard.mod.BramsPrefs.isVisibleWithinAncestors(c, rootVg)) {
                    out.add(c);
                }
            } else if (c instanceof ViewGroup) {
                collectBodySoftKeys(rootVg, (ViewGroup) c, out, depth + 1);
            }
        }
    }

    public static boolean canRunOverlayLightingForEngine(
            boolean isLiquid, boolean isGboardStock, boolean liquidGlassOn) {
        return canRunOverlayLightingForEngine(isLiquid, isGboardStock, false, liquidGlassOn);
    }

    public static boolean canRunOverlayLightingForEngine(
            boolean isLiquid, boolean isGboardStock, boolean isMine, boolean liquidGlassOn) {
        if (isMine) return false;
        if (isGboardStock) return true;
        return isLiquid && liquidGlassOn;
    }

    @SuppressWarnings("unchecked")
    public static void renderLiquidLightingPost(final View inputView, Canvas canvas) {
        if (inputView == null || canvas == null || !(inputView instanceof ViewGroup)) return;
        if (!shouldAttachNow(inputView.isAttachedToWindow(), inputView.getWindowVisibility())) return;
        Context ctx = inputView.getContext();
        if (ctx == null) return;
        boolean isGboard = com.bramsgboard.mod.BramsThemes.isGboardEngine(ctx);
        boolean isLiquid = !isGboard && com.bramsgboard.mod.BramsThemes.isLiquidEngine(ctx);
        boolean isMine = !isGboard && !isLiquid && com.bramsgboard.mod.BramsThemes.isMineEngine(ctx);
        if (!canRunOverlayLightingForEngine(isLiquid, isGboard, isMine, Prefs.b(ctx, Prefs.GLASS_ON))) return;

        long now = SystemClock.uptimeMillis();
        String rgbMode = com.bramsgboard.mod.BramsEffects.getRgbMode(ctx);
        int backlight = com.bramsgboard.mod.BramsEffects.getBacklight(ctx);
        int paintedOpacity = com.bramsgboard.mod.BramsEffects.getPaintedOpacity(ctx);
        boolean pressColorOn = com.bramsgboard.mod.BramsEffects.isPressColorOn(ctx);
        boolean reflectionsOn = com.bramsgboard.mod.BramsEffects.isReflections(ctx);
        boolean activeDecay = hasActivePressOrDecay(now);
        boolean activeRipples = hasActiveRipples(now);

        if (!shouldRenderLiquidLighting(rgbMode, backlight, paintedOpacity, pressColorOn, activeDecay || activeRipples)) {
            return;
        }
        if (com.bramsgboard.mod.BramsThemes.isActiveBodyUtilityPanel(inputView)) {
            return;
        }
        if (inputView.willNotDraw()) {
            inputView.setWillNotDraw(false);
        }

        ensureRenderScratch();
        float dp = ctx.getResources().getDisplayMetrics().density;
        boolean dark = (isGboard || isMine) ? com.bramsgboard.mod.BramsThemes.isActiveBramsDark(ctx) : isDark(ctx);
        int rgbColor = com.bramsgboard.mod.BramsEffects.getRgbColor(ctx);
        int rgbSpeed = com.bramsgboard.mod.BramsEffects.getRgbSpeed(ctx);
        int reflPct = com.bramsgboard.mod.BramsEffects.getReflectionIntensity(ctx);
        int customPressCol = pressColorOn ? resolveLiquidPressColor(ctx, dark) : 0;

        ArrayList<View> keys = null;
        Object tagged = isLiquid ? inputView.getTag(TAG_KEYS_INLINED) : null;
        if (tagged instanceof ArrayList) {
            ArrayList<View> rawList = (ArrayList<View>) tagged;
            if (!rawList.isEmpty()) keys = rawList;
        }
        if (keys == null) {
            sFallbackKeys.clear();
            collectBodySoftKeys((ViewGroup) inputView, (ViewGroup) inputView, sFallbackKeys, 0);
            keys = sFallbackKeys;
        }
        int n = keys.size();
        if (n == 0) return;

        float boardW = Math.max(1f, inputView.getWidth());
        float boardH = Math.max(1f, inputView.getHeight());
        View bodyHolder = inputView.findViewById(com.bramsgboard.mod.BramsThemes.ID_BODY_HOLDER);
        float bodyTop = (bodyHolder != null && bodyHolder.getVisibility() == View.VISIBLE && bodyHolder.getHeight() > 8)
                ? Math.max(0f, bodyHolder.getTop())
                : (boardH * 0.14f);
        float bodyH = (bodyHolder != null && bodyHolder.getVisibility() == View.VISIBLE && bodyHolder.getHeight() > 8)
                ? Math.max(1f, bodyHolder.getHeight())
                : Math.max(1f, boardH - bodyTop);
        float stdLetterW = isGboard ? estimateStandardLetterWidth(keys, boardW) : 0f;
        boolean gboardKeyBorder = !isGboard || com.bramsgboard.mod.GBramsEnginePrefs.isGboardKeyBorderEnabled(ctx);

        sRimPaint.setStrokeWidth(Math.max(1f, 1.35f * dp));
        sLipPaint.setStrokeWidth(Math.max(1f, 2.2f * dp));

        // Track strongest active emitter (pressed key) for neighbor edge reflection
        float emitCx = -1f, emitCy = -1f, emitHalfW = 0f, emitHalfH = 0f;
        int emitCol = 0;
        float emitStrength = 0f;

        ViewGroup rootVg = (ViewGroup) inputView;
        for (int i = 0; i < n; i++) {
            Object obj = keys.get(i);
            if (!(obj instanceof View)) continue;
            View kv = (View) obj;
            if (kv.getVisibility() != View.VISIBLE || !kv.isAttachedToWindow()
                    || kv.getWidth() <= 0 || kv.getHeight() <= 0) {
                continue;
            }
            if (com.bramsgboard.mod.BramsPrefs.inHeader(kv) || com.bramsgboard.mod.BramsPrefs.isCandidate(kv)) {
                continue;
            }
            String kind = com.bramsgboard.mod.BramsPrefs.classifyKeyKind(kv);
            float rad = resolveOverlayKeycapGeometry(
                    kv, rootVg, isLiquid, isGboard, dp, stdLetterW, kind, sTmpCapRect);
            if (rad < 0f) {
                continue;
            }

            float cx = sTmpCapRect.centerX();
            float cy = sTmpCapRect.centerY();
            float nx = Math.max(0f, Math.min(1f, cx / boardW));
            float ny = Math.max(0f, Math.min(1f, (cy - bodyTop) / bodyH));

            float pressMix = keyPressMix(kv, now);
            float react = pressMix;
            if ("ripple".equals(rgbMode)) {
                react = Math.max(react, evalRippleAt(cx, cy, boardW, now));
            }

            boolean isFunc = !"key".equals(kind) && !"space".equals(kind);

            int keyCol = computeLiquidKeyRgbColor(
                    rgbMode, rgbColor, rgbSpeed, backlight,
                    cx, cy, 0f, bodyTop, boardW, bodyH, react, now);
            float inten = computeLiquidKeyRgbIntensity(rgbMode, rgbSpeed, backlight, nx, ny, react, now);

            if (pressColorOn && pressMix > 0.02f) {
                keyCol = com.bramsgboard.mod.BramsEffects.lerpColor(pressMix * 0.88f, keyCol, customPressCol);
                inten = Math.max(inten, pressMix * 0.95f);
            }

            if (isFunc && paintedOpacity != 90) {
                float opScale = 0.25f + (paintedOpacity / 100f) * 0.95f;
                inten = Math.min(1.15f, inten * opScale);
            }

            if (inten > 0.02f) {
                boolean rgbOn = rgbMode != null && !"off".equals(rgbMode);
                if (isGboard) {
                    boolean hasCapSurface = gboardKeyBorder || "space".equals(kind) || "enter".equals(kind);
                    drawStockGboardKeyLighting(
                            canvas, sTmpCapRect, rad, dp, dark,
                            gboardKeyBorder, kind, hasCapSurface,
                            rgbOn, pressColorOn,
                            keyCol, inten, pressMix,
                            sFillPaint, sGlowPaint, sLipPaint, sRimPaint, sTmpInnerRect);
                } else {
                    int fillAlpha = rgbOn
                            ? Math.round((dark ? 54f : 44f) * inten + pressMix * 38f)
                            : Math.round((pressColorOn && pressMix > 0.02f) ? (pressMix * 68f) : (26f * inten));
                    int rimAlpha = rgbOn
                            ? Math.round((dark ? 195f : 168f) * inten + pressMix * 48f)
                            : Math.round((pressColorOn && pressMix > 0.02f) ? (pressMix * 210f) : (95f * inten));

                    if (fillAlpha > 2) {
                        sFillPaint.setColor(withAlpha(keyCol, fillAlpha));
                        canvas.drawRoundRect(sTmpCapRect, rad, rad, sFillPaint);
                    }
                    if (rimAlpha > 4) {
                        sTmpInnerRect.set(sTmpCapRect);
                        sTmpInnerRect.inset(0.65f * dp, 0.65f * dp);
                        float innerRad = Math.max(1f, rad - 0.65f * dp);
                        sRimPaint.setStrokeWidth(Math.max(1f, 1.35f * dp));
                        sRimPaint.setColor(withAlpha(keyCol, rimAlpha));
                        canvas.drawRoundRect(sTmpInnerRect, innerRad, innerRad, sRimPaint);
                    }
                }
            }

            if (reflectionsOn && pressMix > emitStrength && pressMix > 0.08f) {
                emitStrength = pressMix;
                emitCx = cx;
                emitCy = cy;
                emitHalfW = sTmpCapRect.width() * 0.5f;
                emitHalfH = sTmpCapRect.height() * 0.5f;
                emitCol = (pressColorOn ? customPressCol : keyCol) | 0xFF000000;
            }
        }

        // Cast directional edge reflection onto neighbor glass/stock keycaps around the pressed key
        if (reflectionsOn && emitStrength > 0.08f && reflPct > 0) {
            sLipPaint.setStrokeWidth(Math.max(1f, (isGboard ? 1.75f : 2.2f) * dp));
            float reflScale = (reflPct / 100f) * emitStrength;
            float reach = (emitHalfW + emitHalfH) + 38f * dp;
            for (int i = 0; i < n; i++) {
                Object obj = keys.get(i);
                if (!(obj instanceof View)) continue;
                View kv = (View) obj;
                if (kv.getVisibility() != View.VISIBLE || kv.getWidth() <= 0 || kv.getHeight() <= 0) continue;
                if (com.bramsgboard.mod.BramsPrefs.inHeader(kv) || com.bramsgboard.mod.BramsPrefs.isCandidate(kv)) continue;
                String kind = com.bramsgboard.mod.BramsPrefs.classifyKeyKind(kv);
                float rad = resolveOverlayKeycapGeometry(
                        kv, rootVg, isLiquid, isGboard, dp, stdLetterW, kind, sTmpCapRect);
                if (rad < 0f) {
                    continue;
                }
                float dx = sTmpCapRect.centerX() - emitCx;
                float dy = sTmpCapRect.centerY() - emitCy;
                float dist = (float) Math.hypot(dx, dy);
                if (dist < 4f || dist > reach) continue;
                float falloff = 1f - (dist / reach);
                int rAlpha = Math.round(145f * reflScale * falloff * falloff);
                if (rAlpha <= 4) continue;
                sTmpInnerRect.set(sTmpCapRect);
                sTmpInnerRect.inset(dp, dp);
                sLipPaint.setColor(withAlpha(emitCol, rAlpha));
                canvas.drawRoundRect(sTmpInnerRect, Math.max(1f, rad - dp), Math.max(1f, rad - dp), sLipPaint);
            }
        }

        if (sLastTouchMs == 0L) sLastTouchMs = now;
        long idleMs = Math.max(0L, now - sLastTouchMs);
        boolean powerSave = isPowerSaveCached(inputView.getContext(), now);
        if (shouldScheduleNextLiquidRgbFrame(
                inputView.getWindowVisibility() == View.VISIBLE, rgbMode, activeDecay, activeRipples, idleMs, powerSave)) {
            Object tickObj = inputView.getTag(TAG_LIQUID_RGB_TICK);
            Runnable tick;
            if (tickObj instanceof Runnable) {
                tick = (Runnable) tickObj;
            } else {
                tick = new Runnable() {
                    @Override
                    public void run() {
                        if (inputView.isAttachedToWindow() && inputView.getWindowVisibility() == View.VISIBLE) {
                            inputView.invalidate();
                        }
                    }
                };
                inputView.setTag(TAG_LIQUID_RGB_TICK, tick);
            }
            inputView.removeCallbacks(tick);
            long delayMs = resolveLiquidRgbTickDelayMs(activeDecay || activeRipples, idleMs, powerSave);
            inputView.postDelayed(tick, delayMs);
        }
    }

    /**
     * Synchronizes LiquidGboard's master Prefs.GLASS_ON flag with GBrams's active engine selector,
     * and cleans up or re-applies any live InputView roots safely with visibility awareness.
     */
    public static void syncMasterEngine(Context ctx, boolean liquidActive, boolean userGlassToggle, View liveInputView) {
        if (ctx == null) return;
        try {
            SharedPreferences sp = Prefs.get(ctx);
            boolean targetGlassOn = liquidActive && userGlassToggle;
            if (sp != null && sp.getBoolean(Prefs.GLASS_ON, true) != targetGlassOn) {
                sp.edit().putBoolean(Prefs.GLASS_ON, targetGlassOn).apply();
            }
            if (liquidActive) {
                HonorGlass.forceUniversal = Prefs.b(ctx, Prefs.UNIVERSAL);
                if (targetGlassOn) {
                    DarkMode.force(ctx);
                }
                if (liveInputView != null) {
                    Glass.styled.remove(liveInputView);
                    liveInputView.setTag(TAG_GLASS_STALE, Boolean.TRUE);
                    if (shouldAttachNow(liveInputView.isAttachedToWindow(), liveInputView.getWindowVisibility())) {
                        boolean wasAttached = liveInputView.getTag(Glass.TAG_DONE) != null;
                        ensureAttachedAndRevealed(liveInputView, userGlassToggle);
                        if (wasAttached) {
                            Glass.contrastChanged(liveInputView);
                        }
                    }
                }
            } else {
                clearTransientTouchLighting(liveInputView);
                releaseForceNight(ctx);
                WaveGlass.release();
                if (ctx != null) Universal.light(ctx, false);
                try {
                    Tint.stop();
                } catch (Throwable ignore) {}
                if (liveInputView != null) {
                    detachRootFromLiquid(liveInputView);
                }
                for (int i = Glass.roots.size() - 1; i >= 0; i--) {
                    WeakReference<View> ref = Glass.roots.get(i);
                    View rv = ref != null ? ref.get() : null;
                    if (rv != null && rv != liveInputView) {
                        detachRootFromLiquid(rv);
                    }
                }
            }
        } catch (Throwable ignore) {}
    }

    private static void detachRootFromLiquid(View rv) {
        try {
            clearTransientTouchLighting(rv);
            Object sig = rv.getTag(Glass.TAG_SIG);
            if (sig instanceof Runnable) {
                rv.removeCallbacks((Runnable) sig);
            }
            GlassWindow.keyboardHidden(rv);
            GlassWindow.resetSurfaceBlur(rv.getRootView());
            GlassWindow.restorePaddingFill(rv);
            boolean honor = HonorGlass.available();
            Object keysTag = rv.getTag(Glass.TAG_KEYS);
            if (keysTag instanceof ArrayList) {
                ArrayList<?> list = (ArrayList<?>) keysTag;
                for (int i = 0, n = list.size(); i < n; i++) {
                    Object item = list.get(i);
                    if (item instanceof View) {
                        View kv = (View) item;
                        GlassGeometry.resetHints(kv);
                        if (honor) {
                            HonorGlass.clear(kv);
                        }
                    }
                }
            }
            if (honor) {
                HonorGlass.windowOff(rv);
                HonorGlass.clear(rv);
                View bh = GlassBody.bodyHost(rv);
                if (bh != null && bh != rv) {
                    HonorGlass.clear(bh);
                }
            } else if (isLiquidOwnedDrawable(rv.getBackground())) {
                rv.setBackground(null);
            }
            GlassLabels.recolor(rv);
            GlassLabels.paintUniversal(rv, 0);
            Glass.styled.remove(rv);
            enforceOpaqueIfReady(rv, false, false);
            if ((sig instanceof Runnable) && shouldAttachNow(rv.isAttachedToWindow(), rv.getWindowVisibility())) {
                ((Runnable) sig).run();
            }
        } catch (Throwable ignore) {}
    }

    public static void releaseForceNight(Context ctx) {
        if (ctx == null) return;
        try {
            SharedPreferences sp = Prefs.get(ctx);
            if (sp != null && sp.getBoolean(Prefs.GLASS_ON, false)) {
                sp.edit().putBoolean(Prefs.GLASS_ON, false).apply();
            }
            DarkMode.force(ctx);
            int realNightBits = queryRealSystemNightBits(ctx);
            if (realNightBits != 0) {
                restoreResourcesNightBits(ctx.getResources(), realNightBits);
                Context app = ctx.getApplicationContext();
                if (app != null && app.getResources() != ctx.getResources()) {
                    restoreResourcesNightBits(app.getResources(), realNightBits);
                }
            }
        } catch (Throwable ignore) {}
    }

    private static int queryRealSystemNightBits(Context ctx) {
        try {
            UiModeManager um = ctx.getSystemService(UiModeManager.class);
            if (um != null) {
                int nm = um.getNightMode();
                if (nm == UiModeManager.MODE_NIGHT_NO) return Configuration.UI_MODE_NIGHT_NO;
                if (nm == UiModeManager.MODE_NIGHT_YES) return Configuration.UI_MODE_NIGHT_YES;
            }
        } catch (Throwable ignore) {}
        try {
            int sysBits = Resources.getSystem().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
            if (sysBits == Configuration.UI_MODE_NIGHT_NO || sysBits == Configuration.UI_MODE_NIGHT_YES) {
                return sysBits;
            }
        } catch (Throwable ignore) {}
        return 0;
    }

    @SuppressWarnings("deprecation")
    private static void restoreResourcesNightBits(Resources res, int targetNightBits) {
        if (res == null || targetNightBits == 0) return;
        Configuration cur = res.getConfiguration();
        if (cur == null) return;
        if ((cur.uiMode & Configuration.UI_MODE_NIGHT_MASK) == targetNightBits) return;
        Configuration fixed = new Configuration(cur);
        fixed.uiMode = (fixed.uiMode & ~Configuration.UI_MODE_NIGHT_MASK) | targetNightBits;
        res.updateConfiguration(fixed, res.getDisplayMetrics());
    }

    /** Immediately stops all Liquid background sensors, pollers, animators & RGB timers when keyboard hides. */
    public static void onKeyboardWindowHidden(View liveInputView) {
        clearTransientTouchLighting(liveInputView);
        try {
            Tint.stop();
        } catch (Throwable ignore) {}
        try {
            Focus.off();
        } catch (Throwable ignore) {}
        try {
            NavDim.off(0L);
        } catch (Throwable ignore) {}
        try {
            Perf.releaseNow();
        } catch (Throwable ignore) {}
        if (liveInputView != null) {
            Universal.light(liveInputView.getContext(), false);
            try {
                Goo.cancel(liveInputView);
            } catch (Throwable ignore) {}
            try {
                Chips.detach(liveInputView);
            } catch (Throwable ignore) {}
            try {
                AiGlow.update(liveInputView, null, false);
            } catch (Throwable ignore) {}
            try {
                GlassWindow.keyboardHidden(liveInputView);
            } catch (Throwable ignore) {}
        }
    }

    public static boolean isLiquidOwnedDrawable(Object d) {
        if (d == null) return false;
        String n = d.getClass().getName();
        return n.startsWith("com.liquidglass.kb.");
    }
}
