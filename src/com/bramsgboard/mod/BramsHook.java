package com.bramsgboard.mod;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.inputmethodservice.InputMethodService;
import android.os.Bundle;
import android.os.SystemClock;
import android.text.Spannable;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.UnderlineSpan;
import android.view.MotionEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.TextView;
import com.liquidglass.kb.DarkMode;
import com.liquidglass.kb.Glass;
import com.liquidglass.kb.Haptics;
import com.liquidglass.kb.LiquidBridge;
import java.lang.ref.WeakReference;

/**
 * Dual-engine static hook dispatcher connecting Gboard's InputView, SoftKeyView, Popups,
 * GoogleInputMethodService, PressEffectPlayerImpl, and SettingsActivity cleanly to either:
 *   - Brams 1.5.20 verbatim P1.a1 3D engine (when engine == "brams"), OR
 *   - LiquidGboard 18.6.3 v1.02 verbatim com.liquidglass.kb engine (when engine == "liquid")
 * with strict mutual exclusion so neither renderer ever pollutes or redraws the other!
 */
public final class BramsHook {
    private static boolean sLoggedDrawErr;
    private static volatile WeakReference<InputMethodService> sImsRef;
    private static volatile WeakReference<View> sLastInputViewRef;
    private static volatile int sLastTouchX;
    private static volatile int sLastTouchY;
    private static final int TOUCH_RING_SIZE = 6;
    private static final char[] sTouchRingChar = new char[TOUCH_RING_SIZE];
    private static final int[] sTouchRingX = new int[TOUCH_RING_SIZE];
    private static final int[] sTouchRingY = new int[TOUCH_RING_SIZE];
    private static int sTouchRingHead;
    private static volatile Runnable sComposingFinisher;
    private static volatile Runnable sComposingCommitOnlyFinisher;
    private static volatile int sActivePointerCount;
    private static volatile int sSpacePointerMask;
    private static volatile boolean sSpaceTouchedInSession;
    /** Last key under each finger, so ACTION_MOVE does not search the whole keyboard for every sample. */
    private static final View[] sMoveKeys = new View[10];
    private static volatile long sLastSpaceEventUptimeMs = -1L;
    private static volatile long sLastTapCommitUptimeMs = -1L;

    private BramsHook() {}

    public static long safeUptimeMillis() {
        try {
            return SystemClock.uptimeMillis();
        } catch (UnsatisfiedLinkError e) {
            return System.nanoTime() / 1000000L;
        }
    }

    public static void noteSpaceKeyEvent() {
        sLastSpaceEventUptimeMs = safeUptimeMillis();
        if (sActivePointerCount > 0) {
            sSpaceTouchedInSession = true;
        }
    }

    public static void noteTapKeyCommitted() {
        sLastTapCommitUptimeMs = safeUptimeMillis();
    }

    public static int getActivePointerCount() {
        return sActivePointerCount;
    }

    public static boolean isAnyPointerOnSpace() {
        return sSpacePointerMask != 0;
    }

    public static boolean isSpaceTouchedInCurrentSession() {
        return sSpaceTouchedInSession;
    }

    public static long millisSinceLastSpaceEvent(long nowUptimeMs) {
        long ts = sLastSpaceEventUptimeMs;
        return ts < 0L ? -1L : Math.max(0L, nowUptimeMs - ts);
    }

    public static long millisSinceLastTapCommit(long nowUptimeMs) {
        long ts = sLastTapCommitUptimeMs;
        return ts < 0L ? -1L : Math.max(0L, nowUptimeMs - ts);
    }

    public static void resetSpaceWaveStateForTest() {
        sActivePointerCount = 0;
        sSpacePointerMask = 0;
        sSpaceTouchedInSession = false;
        sLastSpaceEventUptimeMs = -1L;
        sLastTapCommitUptimeMs = -1L;
    }

    public static int getLastTouchX() {
        return sLastTouchX;
    }

    public static int getLastTouchY() {
        return sLastTouchY;
    }

    public static synchronized void recordTouchSample(char keyChar, int x, int y) {
        sLastTouchX = x;
        sLastTouchY = y;
        char norm = keyChar != 0 ? Character.toLowerCase(keyChar) : 0;
        int idx = sTouchRingHead;
        sTouchRingChar[idx] = norm;
        sTouchRingX[idx] = x;
        sTouchRingY[idx] = y;
        sTouchRingHead = (idx + 1) % TOUCH_RING_SIZE;
    }

    public static synchronized void resolveTouchForChar(char ch, int[] outXY) {
        if (outXY == null || outXY.length < 2) return;
        char target = ch != 0 ? Character.toLowerCase(ch) : 0;
        if (target != 0) {
            for (int step = 1; step <= TOUCH_RING_SIZE; step++) {
                int idx = (sTouchRingHead - step + TOUCH_RING_SIZE) % TOUCH_RING_SIZE;
                if (sTouchRingChar[idx] == target && (sTouchRingX[idx] > 0 || sTouchRingY[idx] > 0)) {
                    outXY[0] = sTouchRingX[idx];
                    outXY[1] = sTouchRingY[idx];
                    // Consume slot so two identical consecutive letters ("oo", "ee") use their respective taps
                    sTouchRingChar[idx] = 0;
                    return;
                }
            }
        }
        outXY[0] = sLastTouchX;
        outXY[1] = sLastTouchY;
    }

    public static synchronized void clearTouchSamplesForTest() {
        sLastTouchX = 0;
        sLastTouchY = 0;
        for (int i = 0; i < TOUCH_RING_SIZE; i++) {
            sTouchRingChar[i] = 0;
            sTouchRingX[i] = 0;
            sTouchRingY[i] = 0;
        }
        sTouchRingHead = 0;
    }

    private static char extractKeyCharQuick(View key) {
        if (key == null) return 0;
        Object skd = GBramsEnginePrefs.extractSoftKeyDefFast(key);
        String payload = GBramsEnginePrefs.extractFirstPressPayloadFast(skd);
        if (payload != null && payload.length() == 1) {
            return Character.toLowerCase(payload.charAt(0));
        }
        TextView tv = BramsPrefs.findMainText(key);
        if (tv != null && tv.getText() != null && tv.getText().length() == 1) {
            return Character.toLowerCase(tv.getText().charAt(0));
        }
        return 0;
    }

    public static View getLastInputView() {
        return sLastInputViewRef != null ? sLastInputViewRef.get() : null;
    }

    public static void setComposingFinisher(Runnable finisher) {
        sComposingFinisher = finisher;
    }

    public static void setComposingCommitOnlyFinisher(Runnable finisher) {
        sComposingCommitOnlyFinisher = finisher;
    }

    public static void finishComposingForSpacebar() {
        Runnable r = sComposingFinisher;
        if (r != null) {
            try {
                r.run();
            } catch (Throwable ignore) {}
        }
    }

    public static void commitComposingOnlyForCursorMove() {
        Runnable r = sComposingCommitOnlyFinisher;
        if (r != null) {
            try {
                r.run();
            } catch (Throwable ignore) {}
        }
    }

    /**
     * Removes any UnderlineSpan from composing text and wraps plain Strings in a span-clean
     * SpannableString (instanceof Spannable == true across Binder IPC) so Android's
     * BaseInputConnection.replaceText never attaches composing underline spans while typing.
     */
    public static CharSequence stripComposingUnderline(CharSequence text) {
        if (text == null || text.length() == 0) {
            return text;
        }
        try {
            if (text instanceof Spanned) {
                Spanned sp = (Spanned) text;
                UnderlineSpan[] spans = sp.getSpans(0, text.length(), UnderlineSpan.class);
                if (spans == null || spans.length == 0) {
                    if (text instanceof Spannable) {
                        return text;
                    }
                    return new SpannableString(text);
                }
                SpannableString clean = new SpannableString(text);
                UnderlineSpan[] copied = clean.getSpans(0, clean.length(), UnderlineSpan.class);
                if (copied != null) {
                    for (int i = 0; i < copied.length; i++) {
                        clean.removeSpan(copied[i]);
                    }
                }
                return clean;
            }
            return new SpannableString(text);
        } catch (Throwable ignore) {
            return text;
        }
    }

    public static InputMethodService resolveIms(Context ctx) {
        InputMethodService cached = sImsRef != null ? sImsRef.get() : null;
        if (cached != null) return cached;
        InputMethodService found = BramsPrefs.findIms(ctx);
        if (found != null) {
            sImsRef = new WeakReference<InputMethodService>(found);
        }
        return found;
    }

    /** InputView.onAttachedToWindow(): registers visibility hook and attaches LiquidGlass when visible. */
    public static void onInputViewAttached(View inputView) {
        if (inputView == null) return;
        try {
            if (sLastInputViewRef == null || sLastInputViewRef.get() != inputView) {
                sLastInputViewRef = new WeakReference<View>(inputView);
            }
            BramsThemes.registerInputView(inputView);
            Context ctx = inputView.getContext();
            if (BramsThemes.isLiquidEngine(ctx)) {
                BramsThemes.ensureDetachedForLiquid(inputView);
            } else if (BramsThemes.isGboardEngine(ctx)) {
                BramsThemes.ensureDetachedForStockGboard(inputView);
            } else if (BramsThemes.isMineEngine(ctx)) {
                BramsThemes.ensureDetachedForMine(inputView);
            }
        } catch (Throwable ignore) {}
    }

    /** InputView.dispatchDraw(Canvas) pre-super: runs Brams P1.a1 ONLY when Brams engine is selected. */
    public static void onInputViewDispatchDrawPre(View inputView, Canvas canvas) {
        if (inputView == null) return;
        try {
            if (sLastInputViewRef == null || sLastInputViewRef.get() != inputView) {
                sLastInputViewRef = new WeakReference<View>(inputView);
            }
            Context ctx = inputView.getContext();
            if (BramsThemes.isLiquidEngine(ctx)) {
                BramsThemes.ensureDetachedForLiquid(inputView);
                BramsThemes.syncBlankKeysOnInputViewIfNeeded(inputView);
                BramsThemes.syncKeyFontScaleOnInputViewIfNeeded(inputView);
                return;
            }
            if (BramsThemes.isGboardEngine(ctx)) {
                BramsThemes.ensureDetachedForStockGboard(inputView);
                BramsThemes.syncBlankKeysOnInputViewIfNeeded(inputView);
                BramsThemes.syncKeyFontScaleOnInputViewIfNeeded(inputView);
                return;
            }
            if (BramsThemes.isMineEngine(ctx)) {
                BramsThemes.ensureDetachedForMine(inputView);
                inputView.setWillNotDraw(false);
                BramsThemes.syncKeyFontScaleOnInputViewIfNeeded(inputView);
                GBramsMineTheme.renderInputViewPre(inputView, canvas);
                return;
            }
            BramsThemes.ensureDetachedFromLiquid(inputView);
            LiquidBridge.enforceOpaqueIfReady(inputView, false, false);
            inputView.setWillNotDraw(false);
            BramsThemes.renderInputViewPre(inputView, canvas);
        } catch (Throwable t) {
            if (!sLoggedDrawErr) {
                sLoggedDrawErr = true;
                android.util.Log.e("GBrams", "renderInputViewPre error", t);
            }
        }
    }

    /** InputView.dispatchDraw(Canvas) post-super: renders RGB LED & lighting effects over Liquid glass and Stock Gboard keycaps. */
    public static void onInputViewDispatchDrawPost(View inputView, Canvas canvas) {
        if (inputView == null || canvas == null) return;
        try {
            Context ctx = inputView.getContext();
            if ((BramsThemes.isLiquidEngine(ctx) || BramsThemes.isGboardEngine(ctx))
                    && BramsThemes.isRgbAllowedForEngine(BramsThemes.getAppearanceEngine(ctx))) {
                LiquidBridge.renderLiquidLightingPost(inputView, canvas);
            }
        } catch (Throwable ignore) {}
        if (GBramsNumRowEmoji.isEmojiModeActive()) {
            GBramsNumRowEmoji.onDrawPost(inputView, canvas);
        }
    }

    /** Stops key sounds and releases every pressed key in the active appearance engine. */
    static void cancelKeyFeedback(View inputView) {
        BramsSound.onAllPointersCancel();
        Context ctx = inputView.getContext();
        if (BramsThemes.isLiquidEngine(ctx) || BramsThemes.isGboardEngine(ctx)) {
            LiquidBridge.onLiquidTouchCancelAll(inputView);
        } else if (BramsThemes.isMineEngine(ctx)) {
            GBramsMineTheme.onTouchCancelAll(inputView);
        } else {
            BramsThemes.onKeyTouchCancelAll(inputView);
        }
    }

    /**
     * InputView.dispatchTouchEvent(MotionEvent):
     * - Plays 0ms mechanical switch sound (if enabled in Tab 2).
     * - In Liquid mode: delegates to verbatim com.liquidglass.kb.Haptics.touchConsume (Goo jelly + LongPressEdit + SwipeDismiss).
     * - In Brams mode: drives verbatim Brams P1.a1 spring / RGB reactive / wear physics.
     */
    public static boolean onInputViewTouch(View inputView, MotionEvent ev) {
        if (inputView == null || ev == null) return false;
        try {
            Context ctx = inputView.getContext();
            boolean liquid = BramsThemes.isLiquidEngine(ctx);
            boolean gboardStock = !liquid && BramsThemes.isGboardEngine(ctx);
            boolean mine = !liquid && !gboardStock && BramsThemes.isMineEngine(ctx);
            if (BramsSpacebarController.isDispatchingDownstreamCancel() || GBramsNumRowEmoji.isDispatchingCancel()) {
                if (liquid) {
                    Haptics.touchConsume(inputView, ev);
                }
                return false;
            }
            int action = ev.getActionMasked();

            // Number row <-> frequent emoji row (swipe on the 1-0 row).
            if (GBramsNumRowEmoji.onTouch(inputView, ev)) {
                if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                    sActivePointerCount = 0;
                    sSpacePointerMask = 0;
                    sSpaceTouchedInSession = false;
                }
                return true;
            }

            if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN) {
                int idx = ev.getActionIndex();
                int pid = ev.getPointerId(idx);
                float x = ev.getX(idx);
                float y = ev.getY(idx);
                int ptrCount = ev.getPointerCount();
                sActivePointerCount = ptrCount;
                if (action == MotionEvent.ACTION_DOWN) {
                    java.util.Arrays.fill(sMoveKeys, null);
                    sSpacePointerMask = 0;
                    sSpaceTouchedInSession = false;
                } else if (ptrCount > 1) {
                    sSpaceTouchedInSession = true;
                }
                if (sLastInputViewRef == null || sLastInputViewRef.get() != inputView) {
                    sLastInputViewRef = new WeakReference<View>(inputView);
                }
                View key = BramsPrefs.findSoftKeyAt(inputView, x, y);
                if (pid >= 0 && pid < sMoveKeys.length) sMoveKeys[pid] = key;
                recordTouchSample(extractKeyCharQuick(key), Math.round(x), Math.round(y));
                if (key != null) {
                    String downKind = BramsPrefs.classifyKeyKind(key);
                    if ("space".equals(downKind)) {
                        if (pid >= 0 && pid < 31) {
                            sSpacePointerMask |= (1 << pid);
                        }
                        sSpaceTouchedInSession = true;
                        sLastSpaceEventUptimeMs = safeUptimeMillis();
                    }
                    BramsSound.onPointerDown(ctx, pid, key);
                    if (liquid || gboardStock) {
                        LiquidBridge.onLiquidTouchDown(inputView, pid, key, x, y);
                        if (gboardStock) {
                            GBramsGboardPatchesUi.onStockKeyMotionTouchDown(ctx, key);
                        }
                    } else if (mine) {
                        GBramsMineTheme.onTouchDown(inputView, pid, key);
                    } else {
                        BramsThemes.onKeyTouchDown(inputView, pid, key);
                    }
                    if (action == MotionEvent.ACTION_DOWN
                            && ptrCount == 1
                            && !BramsPrefs.inHeader(key)
                            && !BramsPrefs.isCandidate(key)) {
                        if ("space".equals(downKind)) {
                            BramsSpacebarController.onSpacePointerDown(inputView, ev.getDownTime(), pid, x, y);
                        } else if (isBottomRowReclutchKey(inputView, key, y, downKind)) {
                            if (!BramsSpacebarController.onReclutchKeyPointerDown(
                                    inputView, ev.getDownTime(), pid, x, y)) {
                                BramsSpacebarController.onNonSpacePointerDown();
                            }
                        } else {
                            BramsSpacebarController.onNonSpacePointerDown();
                        }
                    } else {
                        BramsSpacebarController.onNonSpacePointerDown();
                    }
                }
            } else if (action == MotionEvent.ACTION_MOVE) {
                int count = ev.getPointerCount();
                sActivePointerCount = count;
                if (count > 0) {
                    sLastTouchX = Math.round(ev.getX(0));
                    sLastTouchY = Math.round(ev.getY(0));
                }
                if (count > 1) {
                    sSpaceTouchedInSession = true;
                }
                for (int i = 0; i < count; i++) {
                    int pid = ev.getPointerId(i);
                    float px = ev.getX(i);
                    float py = ev.getY(i);
                    if (pid >= 0 && pid < 31 && (sSpacePointerMask & (1 << pid)) != 0) {
                        sSpaceTouchedInSession = true;
                        sLastSpaceEventUptimeMs = safeUptimeMillis();
                    } else {
                        boolean tracked = pid >= 0 && pid < sMoveKeys.length;
                        View last = tracked ? sMoveKeys[pid] : null;
                        View mk = BramsPrefs.findSoftKeyAt(inputView, px, py, last);
                        if (tracked) sMoveKeys[pid] = mk;
                        if (mk != null && mk != last && "space".equals(BramsPrefs.classifyKeyKind(mk))) {
                            if (pid >= 0 && pid < 31) {
                                sSpacePointerMask |= (1 << pid);
                            }
                            sSpaceTouchedInSession = true;
                            sLastSpaceEventUptimeMs = safeUptimeMillis();
                        }
                    }
                }
                boolean spaceConsumed = BramsSpacebarController.onTouchMove(inputView, ev, liquid);
                if (liquid || gboardStock) {
                    for (int i = 0; i < count; i++) {
                        int pid = ev.getPointerId(i);
                        if (BramsThemes.isLockedSpaceGesturePointer(pid)) continue;
                        LiquidBridge.onLiquidTouchMove(inputView, pid, ev.getX(i), ev.getY(i));
                    }
                } else if (mine) {
                    for (int i = 0; i < count; i++) {
                        int pid = ev.getPointerId(i);
                        if (BramsThemes.isLockedSpaceGesturePointer(pid)) continue;
                        GBramsMineTheme.onTouchMove(inputView, pid, ev.getX(i), ev.getY(i));
                    }
                } else {
                    for (int i = 0; i < count; i++) {
                        int pid = ev.getPointerId(i);
                        BramsThemes.onKeyTouchMove(inputView, pid, ev.getX(i), ev.getY(i));
                    }
                }
                if (spaceConsumed) {
                    return true;
                }
            } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_POINTER_UP) {
                int idx = ev.getActionIndex();
                int pid = ev.getPointerId(idx);
                if (pid >= 0 && pid < 31 && (sSpacePointerMask & (1 << pid)) != 0) {
                    sLastSpaceEventUptimeMs = safeUptimeMillis();
                    sSpacePointerMask &= ~(1 << pid);
                }
                if (pid >= 0 && pid < sMoveKeys.length) sMoveKeys[pid] = null;
                if (action == MotionEvent.ACTION_UP || ev.getPointerCount() <= 1) {
                    if (sSpaceTouchedInSession) {
                        sLastSpaceEventUptimeMs = safeUptimeMillis();
                    }
                    sActivePointerCount = 0;
                    sSpacePointerMask = 0;
                    sSpaceTouchedInSession = false;
                } else {
                    sActivePointerCount = Math.max(0, ev.getPointerCount() - 1);
                }
                boolean spaceConsumed = BramsSpacebarController.onPointerUp(inputView, pid, ev.getX(idx), liquid);
                BramsSound.onPointerUp(pid);
                if (liquid || gboardStock) {
                    LiquidBridge.onLiquidTouchUp(inputView, pid);
                } else if (mine) {
                    GBramsMineTheme.onTouchUp(inputView, pid);
                } else {
                    BramsThemes.onKeyTouchUp(inputView, pid);
                }
                if (spaceConsumed) {
                    return true;
                }
            } else if (action == MotionEvent.ACTION_CANCEL) {
                java.util.Arrays.fill(sMoveKeys, null);
                sActivePointerCount = 0;
                sSpacePointerMask = 0;
                sSpaceTouchedInSession = false;
                BramsSpacebarController.cancelAll(inputView);
                cancelKeyFeedback(inputView);
            }

            if (liquid) {
                LiquidBridge.enforceOpaqueIfReady(inputView, true, true);
                return Haptics.touchConsume(inputView, ev);
            }
        } catch (Throwable ignore) {}
        return false;
    }

    /** SoftKeyView.onAttachedToWindow(): restores any cached Brams mutation and attaches popup root in Liquid mode. */
    public static void onSoftKeyAttached(View softKeyView) {
        if (softKeyView == null) return;
        try {
            Context ctx = softKeyView.getContext();
            if (BramsThemes.isLiquidEngine(ctx)) {
                BramsThemes.restoreViewIfBramsMutated(softKeyView);
                if (!LiquidBridge.hasInputViewAncestor(softKeyView)) {
                    Glass.key(softKeyView);
                }
                BramsThemes.syncBlankStateOnBoundSoftKey(softKeyView);
                BramsThemes.syncKeyFontScaleOnBoundSoftKey(softKeyView);
            } else if (BramsThemes.isGboardEngine(ctx)) {
                BramsThemes.restoreViewIfBramsMutated(softKeyView);
                if (LiquidBridge.isLiquidOwnedDrawable(softKeyView.getBackground())) {
                    softKeyView.setBackground(null);
                }
                BramsThemes.syncBlankStateOnBoundSoftKey(softKeyView);
                BramsThemes.syncKeyFontScaleOnBoundSoftKey(softKeyView);
            } else if (BramsThemes.isMineEngine(ctx)) {
                BramsThemes.restoreViewIfBramsMutated(softKeyView);
                if (LiquidBridge.isLiquidOwnedDrawable(softKeyView.getBackground())) {
                    softKeyView.setBackground(null);
                }
                GBramsMineTheme.onSoftKeyBound(softKeyView);
            }
            if (BramsPrefs.inHeader(softKeyView) || BramsPrefs.isCandidate(softKeyView)) {
                BramsPrefs.syncSuggestionDividersInTree(
                        softKeyView,
                        GBramsToolsUi.isHideSuggestionDividersEnabled(ctx),
                        BramsPrefs.isCandidate(softKeyView),
                        0);
            }
        } catch (Throwable ignore) {}
    }

    /** SoftKeyView.setBackgroundDrawable(Drawable): preserves LiquidGlass KeyDrawable lens in Liquid mode. */
    public static boolean onSoftKeyBackground(View softKeyView, Drawable drawable) {
        if (softKeyView == null) return false;
        try {
            if (BramsThemes.isLiquidEngine(softKeyView.getContext())) {
                return Glass.keyBackground(softKeyView, drawable);
            }
        } catch (Throwable ignore) {}
        return false;
    }

    /** SoftKeyView.s(SoftKeyDef, long) no-op early exit (p1 == p2): only restores Brams state if switched to Liquid. */
    public static void onSoftKeyBindUnchanged(View softKeyView) {
        if (softKeyView == null) return;
        try {
            Context ctx = softKeyView.getContext();
            if (BramsThemes.isLiquidEngine(ctx) || BramsThemes.isGboardEngine(ctx)) {
                BramsThemes.restoreViewIfBramsMutated(softKeyView);
                BramsThemes.syncBlankStateOnBoundSoftKey(softKeyView);
                BramsThemes.syncKeyFontScaleOnBoundSoftKey(softKeyView);
            } else if (BramsThemes.isMineEngine(ctx)) {
                BramsThemes.restoreViewIfBramsMutated(softKeyView);
                GBramsMineTheme.onSoftKeyBound(softKeyView);
            }
            if (BramsPrefs.inHeader(softKeyView) || BramsPrefs.isCandidate(softKeyView)) {
                BramsPrefs.syncSuggestionDividersInTree(
                        softKeyView,
                        GBramsToolsUi.isHideSuggestionDividersEnabled(ctx),
                        BramsPrefs.isCandidate(softKeyView),
                        0);
            }
        } catch (Throwable ignore) {}
    }

    /** SoftKeyView.s(SoftKeyDef, long): restores cached Brams state in Liquid mode; styles popups in Brams mode. */
    public static void onSoftKeyBind(View softKeyView) {
        if (softKeyView == null) return;
        try {
            Context ctx = softKeyView.getContext();
            if (BramsThemes.isLiquidEngine(ctx)) {
                BramsThemes.restoreViewIfBramsMutated(softKeyView);
                LiquidBridge.onLiquidSoftKeyBound(softKeyView);
                BramsThemes.syncBlankStateOnBoundSoftKey(softKeyView);
                BramsThemes.syncKeyFontScaleOnBoundSoftKey(softKeyView);
            } else if (BramsThemes.isGboardEngine(ctx)) {
                BramsThemes.restoreViewIfBramsMutated(softKeyView);
                if (LiquidBridge.isLiquidOwnedDrawable(softKeyView.getBackground())) {
                    softKeyView.setBackground(null);
                }
                BramsThemes.syncBlankStateOnBoundSoftKey(softKeyView);
                BramsThemes.syncKeyFontScaleOnBoundSoftKey(softKeyView);
            } else if (BramsThemes.isMineEngine(ctx)) {
                BramsThemes.restoreViewIfBramsMutated(softKeyView);
                if (LiquidBridge.isLiquidOwnedDrawable(softKeyView.getBackground())) {
                    softKeyView.setBackground(null);
                }
                GBramsMineTheme.onSoftKeyBound(softKeyView);
            } else {
                BramsThemes.onSoftKeyBind(softKeyView);
            }
            if (BramsPrefs.inHeader(softKeyView) || BramsPrefs.isCandidate(softKeyView)) {
                BramsPrefs.syncSuggestionDividersInTree(
                        softKeyView,
                        GBramsToolsUi.isHideSuggestionDividersEnabled(ctx),
                        BramsPrefs.isCandidate(softKeyView),
                        0);
            }
        } catch (Throwable ignore) {}
    }

    /** Popup View onAttachedToWindow(): delegates to verbatim com.liquidglass.kb.Glass.popup in Liquid mode. */
    public static void onPopupAttached(View popupView) {
        if (popupView == null) return;
        try {
            if (BramsThemes.isLiquidEngine(popupView.getContext())) {
                Glass.popup(popupView);
            }
        } catch (Throwable ignore) {}
    }

    /** RamblerAlWidgetSoftKeyboardView hook in Liquid mode. */
    public static void onRamblerWidget(View view) {
        if (view == null) return;
        try {
            if (BramsThemes.isLiquidEngine(view.getContext())) {
                Glass.ramblerWidget(view);
            }
        } catch (Throwable ignore) {}
    }

    /** GoogleInputMethodService.onCreate() hook for Liquid DarkMode & Brams system Day/Night sync. */
    public static void onImeCreate(Context ctx) {
        if (ctx == null) return;
        try {
            if (ctx instanceof InputMethodService) {
                sImsRef = new WeakReference<InputMethodService>((InputMethodService) ctx);
            }
            GBramsPowerController.onImeContextCreated(ctx);
            GBramsEnginePrefs.putBool(ctx, GBramsEnginePrefs.KEY_SCRUB_MOVE, false);
            GBramsEnginePrefs.ensureGboardKeyBorderSeeded(ctx);
            GBramsEnginePrefs.ensureEmojiKitchenHiddenOnce(ctx);
            GBramsToolsUi.ensureClipboardDefaultsMigrated(ctx);
            GBramsSuggestionBar.ensureClipboardListener(ctx);
            GBramsSmartEngine.ensureInitializedAsync(ctx);
            GBramsSmartEngine.ensureGboardLanguagesSynced(ctx);
            if (BramsThemes.isLiquidEngine(ctx)) {
                DarkMode.force(ctx);
            } else {
                BramsThemes.onSystemConfigChanged(ctx, ctx.getResources() != null ? ctx.getResources().getConfiguration() : null);
            }
        } catch (Throwable ignore) {}
    }

    /** GoogleInputMethodService.onStartInputView() hook for password field detection & Brams canvas wakeup. */
    public static void onImeStartInputView(Context ctx, EditorInfo ei, boolean restarting) {
        if (ctx == null) return;
        try {
            if (ctx instanceof InputMethodService) {
                sImsRef = new WeakReference<InputMethodService>((InputMethodService) ctx);
            }
            GBramsSmartEngine.ensureGboardLanguagesSynced(ctx);
            BramsThemes.onKeyboardStartInputView(ctx, ei, restarting);
            GBramsSuggestionBar.onImeResumeCheckClipboard(ctx);
        } catch (Throwable ignore) {}
    }

    /** GoogleInputMethodService.onWindowShown() hook for Brams bare-switch keycap entrance animation. */
    public static void onImeWindowShown(Context ctx) {
        if (ctx == null) return;
        try {
            if (ctx instanceof InputMethodService) {
                sImsRef = new WeakReference<InputMethodService>((InputMethodService) ctx);
            }
            GBramsPowerController.onImeWindowShown(ctx);
            BramsHaptics.invalidateStrengthCache();
            BramsSpacebarController.getSwipeMode(ctx);
            BramsSound.onKeyboardActivate(ctx);
            BramsThemes.onKeyboardWindowShown(ctx);
            GBramsSuggestionBar.onImeResumeCheckClipboard(ctx);
        } catch (Throwable ignore) {}
        try {
            GBramsNumRowEmoji.onKeyboardShown(ctx);
        } catch (Throwable ignore) {}
        try {
            GBramsUpdater.onKeyboardShown(ctx);
        } catch (Throwable ignore) {}
    }

    /** GoogleInputMethodService.onWindowHidden() hook for stopping animations, entrance audio & trackpad state. */
    public static void onImeWindowHidden(Context ctx) {
        try {
            sActivePointerCount = 0;
            sSpacePointerMask = 0;
            sSpaceTouchedInSession = false;
            GBramsSuggestionBar.onCalculatorWindowHidden();
            BramsSpacebarController.cancelAll(null);
            BramsThemes.onKeyboardWindowHidden(ctx);
            BramsSound.onKeyboardDeactivate();
            GBramsSmartEngine.flushPendingHistoryAsync();
            GBramsPowerController.onImeWindowHidden(ctx);
        } catch (Throwable ignore) {}
        try {
            GBramsNumRowEmoji.onKeyboardHidden();
        } catch (Throwable ignore) {}
    }

    /** GoogleInputMethodService.onConfigurationChanged() hook for Liquid DarkMode & Brams automatic Day/Night switching. */
    public static void onImeConfigChanged(Context ctx, Configuration cfg) {
        if (ctx == null) return;
        try {
            if (BramsThemes.isLiquidEngine(ctx)) {
                DarkMode.force(ctx, cfg);
            } else {
                BramsThemes.onSystemConfigChanged(ctx, cfg);
            }
            GBramsSuggestionBar.onThemeOrConfigChanged();
        } catch (Throwable ignore) {}
    }

    /** Unified theme-synced calculator & suggestion-bar hooks routed from phr.smali. */
    public static void onCalculatorInputViewStarted(Object serviceObj) {
        try {
            GBramsSuggestionBar.onCalculatorInputViewStarted(serviceObj);
        } catch (Throwable ignore) {}
    }

    public static void onCalculatorSelectionUpdated(Object serviceObj, View inputView, int newSelStart, int newSelEnd) {
        try {
            GBramsSuggestionBar.onCalculatorSelectionUpdated(serviceObj, inputView, newSelStart, newSelEnd);
        } catch (Throwable ignore) {}
    }

    public static void onCalculatorWindowHidden() {
        try {
            GBramsSuggestionBar.onCalculatorWindowHidden();
        } catch (Throwable ignore) {}
        try {
            GBramsClipPanel.onWindowHidden();
        } catch (Throwable ignore) {}
    }

    /** ClipboardKeyboard.e() smali hook: stock clipboard keyboard activated. */
    public static void onClipboardKeyboardActivated(Object clipboardKeyboard) {
        try {
            GBramsClipPanel.onClipboardKeyboardActivated(clipboardKeyboard);
        } catch (Throwable ignore) {}
    }

    /** ClipboardKeyboard.h() smali hook: stock clipboard keyboard deactivated. */
    public static void onClipboardKeyboardDeactivated(Object clipboardKeyboard) {
        try {
            GBramsClipPanel.onClipboardKeyboardDeactivated(clipboardKeyboard);
        } catch (Throwable ignore) {}
    }

    public static void onKeyboardHolderViewChanged(View holder, Object keyboardTypeObj, View newChild) {
        try {
            GBramsSuggestionBar.onKeyboardHolderViewChanged(holder, keyboardTypeObj, newChild);
        } catch (Throwable ignore) {}
        try {
            GBramsClipPanel.onKeyboardHolderViewChanged(holder, keyboardTypeObj, newChild);
        } catch (Throwable ignore) {}
    }

    /** GoogleInputMethodService.onUpdateSelection() hook for Liquid backspace/cursor selection haptics. */
    public static void onImeSelection(Context ctx, int oldSelStart, int newSelStart) {
        if (ctx == null) return;
        try {
            if (BramsThemes.isLiquidEngine(ctx)) {
                Haptics.selection(oldSelStart, newSelStart);
            }
        } catch (Throwable ignore) {}
    }

    public static boolean isReclutchEligibleKey(
            int inputViewHeight, float touchY, String kind, CharSequence primaryLabel) {
        if (inputViewHeight <= 0 || "delete".equals(kind) || "shift".equals(kind) || "space".equals(kind)) {
            return false;
        }
        if (touchY < inputViewHeight * 0.80f) {
            return false;
        }
        if (primaryLabel != null && primaryLabel.length() == 1) {
            char c = primaryLabel.charAt(0);
            if ((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || c == '\u0111' || c == '\u0110') {
                return false;
            }
        }
        return true;
    }

    private static boolean isBottomRowReclutchKey(View inputView, View key, float touchY, String kind) {
        if (inputView == null) return false;
        CharSequence lbl = null;
        if (key != null && "key".equals(kind)) {
            TextView tv = BramsPrefs.findMainText(key);
            if (tv != null) lbl = tv.getText();
        }
        return isReclutchEligibleKey(inputView.getHeight(), touchY, kind, lbl);
    }

    /** Pure multi-language Globe key visibility gate (immune to Samsung/Honor system_globe_key_available=false). */
    public static boolean shouldShowLanguageSwitchKey(
            int switchKeyMode, int enabledLangCount, boolean gboardHasMultipleEntries) {
        if (switchKeyMode != 0) {
            return false;
        }
        return enabledLangCount >= 2 || gboardHasMultipleEntries;
    }

    /** Called by EmojiAndGlobeKeyExtension.fV (exg.smali) to keep Globe key visible whenever 2+ languages are enabled. */
    public static boolean shouldShowLanguageSwitchKey(Context ctx, boolean gboardHasMultipleEntries) {
        try {
            if (ctx == null) return gboardHasMultipleEntries;
            int mode = GBramsEnginePrefs.getSwitchKeyMode(ctx);
            int count = GBramsSmartEngine.getEnabledLanguages(ctx).size();
            return shouldShowLanguageSwitchKey(mode, count, gboardHasMultipleEntries);
        } catch (Throwable ignore) {
            return gboardHasMultipleEntries;
        }
    }

    /** qin.y(): suppresses stock 300ms spacebar Input Method Picker only when spacebar gestures are active. */
    public static boolean shouldSuppressSpaceLongPress() {
        return !BramsSpacebarController.SWIPE_MODE_OFF.equals(
                BramsSpacebarController.getCachedOrDefaultSwipeMode());
    }

    /** PressEffectPlayerImpl (pun): Suppresses stock click when Brams mechanical switch sound is active. */
    public static boolean onPlayKeySound(Context ctx, View view, int keyCode) {
        try {
            return BramsSound.interceptStockKeySound(ctx, view, keyCode);
        } catch (Throwable ignore) {
            return false;
        }
    }

    /** PressEffectPlayerImpl (pun.d / pun.e): Routes keypress & handle haptics to verbatim Brams L1.C0220d0 engine. */
    public static boolean onPerformKeyHaptic(
            Context ctx, View view, int effectOrConstant, boolean isDirectConstant) {
        try {
            if (view == null) return false;
            Context effCtx = ctx != null ? ctx : view.getContext();
            if (effCtx == null || BramsThemes.isLiquidEngine(effCtx)) {
                return false;
            }
            if (!isDirectConstant) {
                if (effectOrConstant == 0) {
                    BramsHaptics.playKeyPress(effCtx, view);
                } else if (effectOrConstant >= 3) {
                    BramsHaptics.playCursorStepTick(effCtx);
                }
                // effectOrConstant == 1 (key release) & 2 are intentionally suppressed to match Brams C0220d0
                return true;
            }
            BramsHaptics.playHoldActivationPulse(effCtx, view);
            return true;
        } catch (Throwable ignore) {
            return false;
        }
    }

    /** rmu.D(Context, boolean): resolves dark/light base Gboard theme spec for active engine. */
    public static boolean isBramsDark(Context ctx) {
        try {
            return BramsThemes.isActiveBramsDark(ctx);
        } catch (Throwable ignore) {
            return BramsPrefs.isSystemDark(ctx);
        }
    }

    /** rmu.D(Context, boolean): true when Liquid engine is selected so rmu.D delegates to stock Silk Material3. */
    public static boolean isLiquidMode(Context ctx) {
        try {
            return BramsThemes.isLiquidEngine(ctx);
        } catch (Throwable ignore) {
            return false;
        }
    }

    /** rmu.D(Context, boolean): returns non-zero stock Gboard theme string resource ID when "gboard" engine is selected. */
    public static int resolveStockGboardThemeRes(Context ctx) {
        try {
            if (BramsThemes.isGboardEngine(ctx)) {
                return BramsThemes.gboardThemeResForEngine("gboard", BramsThemes.isActiveBramsDark(ctx));
            }
            if (BramsThemes.isMineEngine(ctx)) {
                return BramsThemes.gboardThemeResForEngine("mine", BramsThemes.isActiveBramsDark(ctx));
            }
        } catch (Throwable ignore) {}
        return 0;
    }

    /** Pure route classifier for Gboard's SettingsActivity (100% Unified Apple HIG UI — zero SUBPAGE leaks). */
    public static String classifySettingsRoute(
            boolean hasSavedState, String action, int enterPrefHeader,
            boolean isSubpageExtra, String fragArgsKey, String showFragment) {
        if ("android.view.inputmethod.action.IME_LANGUAGE_SETTINGS".equals(action)) {
            return "REDIRECT_LANG";
        }
        if (enterPrefHeader == GBramsEnginePrefs.HEADER_THEME) {
            return "REDIRECT_THEMES";
        }
        if (enterPrefHeader == GBramsEnginePrefs.HEADER_LANGUAGE) {
            return "REDIRECT_LANG";
        }
        if (enterPrefHeader == GBramsEnginePrefs.HEADER_DICTIONARY || enterPrefHeader == 0x7f140a76) {
            return "REDIRECT_DICT";
        }
        if (enterPrefHeader == GBramsEnginePrefs.HEADER_CLIPBOARD) {
            return "REDIRECT_CLIPBOARD";
        }
        if (enterPrefHeader == GBramsEnginePrefs.HEADER_VOICE
                || enterPrefHeader == 0x7f140a73
                || enterPrefHeader == 0x7f140a7f) {
            return "REDIRECT_VOICE";
        }
        if (enterPrefHeader == GBramsEnginePrefs.HEADER_EXPRESSION) {
            return "REDIRECT_EMOJI";
        }
        if (enterPrefHeader == GBramsEnginePrefs.HEADER_TRANSLATE) {
            return "REDIRECT_TRANSLATE";
        }
        if (enterPrefHeader == GBramsEnginePrefs.HEADER_PREFERENCES
                || enterPrefHeader == 0x7f140a77
                || enterPrefHeader == 0x7f140a7d) {
            return "REDIRECT_LAYOUT_ADV";
        }
        if (enterPrefHeader == GBramsEnginePrefs.HEADER_PRIVACY
                || enterPrefHeader == 0x7f140a69
                || enterPrefHeader == 0x7f140a72) {
            return "REDIRECT_PRIVACY";
        }
        if (enterPrefHeader == GBramsEnginePrefs.HEADER_CORRECTION || enterPrefHeader == 0x7f140a71) {
            return "REDIRECT_TYPING";
        }
        String hint = ((fragArgsKey != null ? fragArgsKey : "") + " " + (showFragment != null ? showFragment : ""))
                .toLowerCase(java.util.Locale.ROOT);
        if (!hint.trim().isEmpty()) {
            if (hint.contains("language")) return "REDIRECT_LANG";
            if (hint.contains("dict") || hint.contains("shortcut")) return "REDIRECT_DICT";
            if (hint.contains("clipboard")) return "REDIRECT_CLIPBOARD";
            if (hint.contains("voice") || hint.contains("speech")) return "REDIRECT_VOICE";
            if (hint.contains("express") || hint.contains("emoji") || hint.contains("sticker")) return "REDIRECT_EMOJI";
            if (hint.contains("translate")) return "REDIRECT_TRANSLATE";
            if (hint.contains("privacy") || hint.contains("about")) return "REDIRECT_PRIVACY";
            if (hint.contains("theme")) return "REDIRECT_THEMES";
            if (hint.contains("preference") || hint.contains("physical") || hint.contains("onehanded")) {
                return "REDIRECT_LAYOUT_ADV";
            }
            if (hint.contains("correction") || hint.contains("gesture")) return "REDIRECT_TYPING";
        }
        return "REDIRECT_HOME";
    }

    private static String routeExtraForClassified(String classified) {
        if ("REDIRECT_THEMES".equals(classified)) return "themes";
        if ("REDIRECT_LANG".equals(classified)) return "lang";
        if ("REDIRECT_DICT".equals(classified)) return "dict";
        if ("REDIRECT_CLIPBOARD".equals(classified)) return "clipboard";
        if ("REDIRECT_VOICE".equals(classified)) return "voice";
        if ("REDIRECT_EMOJI".equals(classified)) return "emoji";
        if ("REDIRECT_TRANSLATE".equals(classified)) return "translate";
        if ("REDIRECT_LAYOUT_ADV".equals(classified)) return "layout_adv";
        if ("REDIRECT_PRIVACY".equals(classified)) return "privacy";
        if ("REDIRECT_TYPING".equals(classified)) return "typing";
        return null;
    }

    public static boolean onLauncherCreate(Activity activity) {
        if (activity == null) return false;
        try {
            Intent src = activity.getIntent();
            Intent dst = new Intent(activity, BramsSettingsActivity.class);
            if (src != null && src.hasExtra("section")) {
                dst.putExtra("section", src.getStringExtra("section"));
            }
            if (src != null && src.hasExtra("gbrams_open_route")) {
                dst.putExtra("gbrams_open_route", src.getStringExtra("gbrams_open_route"));
            }
            dst.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            activity.startActivity(dst);
            activity.overridePendingTransition(0, 0);
            activity.finish();
            return true;
        } catch (Throwable t) {
            android.util.Log.e("GBrams", "onLauncherCreate error", t);
            return false;
        }
    }

    public static boolean maybeRedirectSettings(Activity activity, Bundle savedInstanceState) {
        if (activity == null) return false;
        try {
            Intent src = activity.getIntent();
            String action = src != null ? src.getAction() : null;
            int enterHeader = src != null ? src.getIntExtra("ENTER_PREF_HEADER", 0) : 0;
            boolean isSub = src != null && src.getBooleanExtra("gbrams_subpage", false);
            String fragArgs = src != null ? src.getStringExtra(":settings:fragment_args_key") : null;
            String showFrag = src != null ? src.getStringExtra(":android:show_fragment") : null;

            String route = classifySettingsRoute(
                    savedInstanceState != null, action, enterHeader, isSub, fragArgs, showFrag);
            Intent dst = new Intent(activity, BramsSettingsActivity.class);
            String targetRoute = routeExtraForClassified(route);
            if ("themes".equals(targetRoute)) {
                dst.putExtra("section", "themes");
            } else if (targetRoute != null) {
                dst.putExtra("section", "typing");
                dst.putExtra("gbrams_open_route", targetRoute);
            } else if (src != null && src.hasExtra("section")) {
                dst.putExtra("section", src.getStringExtra("section"));
            }
            dst.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            activity.startActivity(dst);
            activity.overridePendingTransition(0, 0);
            activity.finish();
            return true;
        } catch (Throwable t) {
            android.util.Log.e("GBrams", "maybeRedirectSettings error", t);
            return false;
        }
    }

    /** Redirects legacy GboardPatchesSettingsActivity launches into unified BramsSettingsActivity. */
    public static boolean maybeRedirectPatchesSettings(Activity activity) {
        if (activity == null) return false;
        try {
            String targetRoute = "toolbar_tools";
            try {
                Class<?> rt = Class.forName(
                        "dev.jason.gboardpatches.extension.textshortcuts.GboardTextShortcutsRuntime");
                Object quickAdd = rt.getMethod("consumePendingQuickAddDialog").invoke(null);
                if (Boolean.TRUE.equals(quickAdd)) {
                    targetRoute = "dict";
                }
            } catch (Throwable ignore) {}
            Intent src = activity.getIntent();
            if (src != null) {
                String navPath = src.getStringExtra(
                        "dev.jason.gboardpatches.extension.extra.PATCHES_NAVIGATION_PATH");
                if (navPath != null && navPath.toLowerCase(java.util.Locale.ROOT).contains("shortcut")) {
                    targetRoute = "dict";
                }
            }
            Intent dst = new Intent(activity, BramsSettingsActivity.class);
            dst.putExtra("section", "typing");
            dst.putExtra("gbrams_open_route", targetRoute);
            dst.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            activity.startActivity(dst);
            activity.overridePendingTransition(0, 0);
            activity.finish();
            return true;
        } catch (Throwable t) {
            android.util.Log.e("GBrams", "maybeRedirectPatchesSettings error", t);
            return false;
        }
    }

    public static View createEmbeddedThemesView(Context ctx) {
        try {
            return BramsThemesUi.createStandaloneThemesScrollView(ctx);
        } catch (Throwable t) {
            android.util.Log.e("GBrams", "createEmbeddedThemesView error", t);
            return new View(ctx);
        }
    }
}
