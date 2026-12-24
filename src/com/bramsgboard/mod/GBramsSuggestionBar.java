package com.bramsgboard.mod;

import android.content.ClipData;
import android.content.ClipDescription;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.inputmethodservice.InputMethodService;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import com.brams.orig.L1.q0;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.lang.ref.WeakReference;
import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Non-destructive, 100% theme-synchronized center suggestion capsule mounted ONLY on InputView (FrameLayout):
 *   1. Suggestion-Bar Calculator (synced across Light, Dark, AMOLED, all 236 Brams themes, Stock Gboard M3 & Liquid Glass)
 *   2. Clipboard Foreign-Language Auto-Translate Suggestion (Android 10+ resume-safe clipboard check + async GTX translation)
 *
 * Architectural invariants (verified on live Android 14 emulator):
 *   - NEVER attaches into KeyboardViewHolder (ID_HEADER_HOLDER / ID_TOP_HEADER_HOLDER)
 *   - NEVER mutates alpha or visibility of any Gboard header/toolbar view
 *   - Leaves 52dp clear on left (AccessPoints button) and 52dp clear on right (Mic button)
 *   - Never hijacks Gboard's native 3-mode Voice Dictation stack
 */
public final class GBramsSuggestionBar {
    public static final String TAG_SUGGESTION_BAR_ROOT = "gbrams_suggestion_bar_root";
    public static final String PREF_CLIP_AUTO_TRANSLATE = "gbrams_clip_auto_translate";
    public static final String PREF_CALC_ENABLED = "pref_simple_calculator_enabled";
    public static final String PREF_QUICK_INSERT_ENABLED = "pref_quick_insert_enabled";

    private static final int MAX_CALC_LOOKBACK = 128;
    private static final int MAX_CALC_FRACTION_DIGITS = 3;
    private static final int CALC_SCIENTIFIC_EXP_THRESHOLD = 12;
    private static final long CLIP_FRESH_WINDOW_MS = 180_000L;
    private static final int SIDE_TOOLBAR_CLEARANCE_DP = 52;

    private static final int MODE_NONE = 0;
    private static final int MODE_CALC = 2;
    private static final int MODE_TRANSLATE = 3;
    private static final int MODE_VOICE_UNDO = 4;

    private static volatile Handler sMainHandler;

    private static Handler mainHandlerOrNull() {
        Handler h = sMainHandler;
        if (h != null) return h;
        try {
            Looper ml = Looper.getMainLooper();
            if (ml != null) {
                h = new Handler(ml);
                sMainHandler = h;
            }
        } catch (Throwable ignore) {}
        return h;
    }

    private static void postMainDelayed(Runnable r, long delayMs) {
        if (r == null) return;
        Handler h = mainHandlerOrNull();
        if (h != null) {
            try {
                h.postDelayed(r, delayMs);
            } catch (Throwable ignore) {}
        }
    }

    private static volatile WeakReference<InputMethodService> sActiveImsRef;
    private static volatile WeakReference<View> sActiveInputViewRef;
    private static volatile WeakReference<View> sMountedHeaderChildRef;
    private static volatile LinearLayout sRootBar;
    private static volatile int sActiveMode = MODE_NONE;
    private static volatile boolean sLayoutRetryPosted;

    // Calculator state
    private static volatile MathCandidate sActiveMathCandidate;

    // Clipboard Auto-Translate state
    private static volatile boolean sClipListenerRegistered;
    private static volatile String sLastConsumedClipKey = "";
    private static volatile String sPendingClipKey = "";
    private static volatile int sLastObservedClipHash;
    private static volatile long sLatestObservedClipWallMs;
    private static volatile String sSelfCopiedText = "";
    private static volatile String sPendingClipSourceText;
    private static volatile String sPendingClipSrcLang;
    private static volatile String sPendingClipTargetLang;
    private static volatile String sPendingClipTranslatedText;
    private static volatile boolean sTranslateLoading;
    private static volatile int sTranslateReqSeq;
    private static volatile long sTranslateShownUptimeMs;
    private static volatile int sTranslateInitialSelStart = -1;
    private static final Map<String, String> TRANSLATE_CACHE = java.util.Collections.synchronizedMap(new LinkedHashMap<String, String>(32, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, String> eldest) {
            return size() > 32;
        }
    });

    private static final Set<String> VI_UNACCENTED_STOPWORDS = new HashSet<String>(Arrays.asList(
            "khong", "duoc", "nhung", "minh", "nguoi", "trong", "viec", "dang", "chua",
            "nhieu", "roi", "nhe", "nha", "chung", "hoac", "phai", "cung", "nay", "kia",
            "hom", "ngay", "chieu", "sang", "toi", "chao", "cam", "xin", "biet", "thay",
            "muon", "chuyen", "thoi", "luon", "xong", "giup", "gui", "xem", "tren", "duoi",
            "truoc", "sau", "gio", "phut", "tuan", "thang", "nam", "anh", "chi", "ban"
    ));

    private static final Set<String> COMMON_EN_WORDS = new HashSet<String>(Arrays.asList(
            "the", "and", "for", "that", "with", "this", "from", "have", "your", "will",
            "would", "could", "should", "about", "there", "their", "what", "when", "where",
            "which", "please", "thank", "thanks", "hello", "update", "send", "before", "after",
            "today", "tomorrow", "meeting", "report", "project", "schedule", "message", "time",
            "need", "make", "just", "know", "into", "only", "other", "more", "some", "here"
    ));

    private GBramsSuggestionBar() {}

    // =========================================================================
    // 1. UNIFIED THEME PALETTE RESOLVER (LIGHT / DARK / AMOLED / BRAMS / LIQUID / GBOARD)
    // =========================================================================

    public static final class BarPalette {
        public final boolean dark;
        public final int barBg;
        public final int pillFill;
        public final int pillStroke;
        public final int pillText;
        public final int pillSubText;
        public final int accentFill;
        public final int accentText;
        public final int dangerFill;
        public final int dangerText;
        public final float cornerRadiusDp;
        public final float strokeWidthDp;
        public final float elevationDp;

        public BarPalette(
                boolean dark,
                int barBg,
                int pillFill,
                int pillStroke,
                int pillText,
                int pillSubText,
                int accentFill,
                int accentText,
                int dangerFill,
                int dangerText,
                float cornerRadiusDp,
                float strokeWidthDp,
                float elevationDp) {
            this.dark = dark;
            this.barBg = barBg;
            this.pillFill = pillFill;
            this.pillStroke = pillStroke;
            this.pillText = pillText;
            this.pillSubText = pillSubText;
            this.accentFill = accentFill;
            this.accentText = accentText;
            this.dangerFill = dangerFill;
            this.dangerText = dangerText;
            this.cornerRadiusDp = cornerRadiusDp;
            this.strokeWidthDp = strokeWidthDp;
            this.elevationDp = elevationDp;
        }
    }

    /** Pure geometry value object for unit-testable, non-destructive InputView capsule placement. */
    public static final class OverlayGeometry {
        public final int widthPx;
        public final int heightPx;
        public final int leftMarginPx;
        public final int topMarginPx;

        public OverlayGeometry(int widthPx, int heightPx, int leftMarginPx, int topMarginPx) {
            this.widthPx = widthPx;
            this.heightPx = heightPx;
            this.leftMarginPx = leftMarginPx;
            this.topMarginPx = topMarginPx;
        }
    }

    public static OverlayGeometry computeOverlayGeometryPure(
            int panelLeftPx, int panelTopPx, int panelWidthPx, int panelHeightPx, float density) {
        float d = density > 0.25f ? density : 2.75f;
        int minW = Math.round(180f * d);
        int clearanceTotal = Math.round((SIDE_TOOLBAR_CLEARANCE_DP * 2f) * d);
        int w = Math.max(minW, panelWidthPx - clearanceTotal);
        if (panelWidthPx > 0 && w > panelWidthPx) {
            w = panelWidthPx;
        }
        int minH = Math.round(34f * d);
        int maxH = Math.round(40f * d);
        int padV = Math.round(6f * d);
        int h = panelHeightPx > 0
                ? Math.max(minH, Math.min(maxH, panelHeightPx - padV))
                : Math.round(38f * d);
        int left = Math.max(0, panelLeftPx + (panelWidthPx - w) / 2);
        int top = Math.max(0, panelTopPx + Math.max(0, (panelHeightPx - h) / 2));
        return new OverlayGeometry(w, h, left, top);
    }

    private static int blendRgb(float t, int c1, int c2) {
        float f = t < 0f ? 0f : (t > 1f ? 1f : t);
        int r1 = (c1 >>> 16) & 0xFF, g1 = (c1 >>> 8) & 0xFF, b1 = c1 & 0xFF;
        int r2 = (c2 >>> 16) & 0xFF, g2 = (c2 >>> 8) & 0xFF, b2 = c2 & 0xFF;
        int r = Math.round(r1 + (r2 - r1) * f);
        int g = Math.round(g1 + (g2 - g1) * f);
        int b = Math.round(b1 + (b2 - b1) * f);
        return 0xFF000000 | ((r & 0xFF) << 16) | ((g & 0xFF) << 8) | (b & 0xFF);
    }

    private static int pickHighContrastInk(int bgOpaque, int preferredInk, boolean preferLight) {
        int bg = bgOpaque | 0xFF000000;
        if (preferredInk != 0) {
            int p = preferredInk | 0xFF000000;
            if (BramsThemes.contrastRatio(p, bg) >= 4.5f) {
                return p;
            }
        }
        int softLight = 0xFFF7F8FA;
        int softDark = 0xFF141519;
        float crSoftLight = BramsThemes.contrastRatio(softLight, bg);
        float crSoftDark = BramsThemes.contrastRatio(softDark, bg);
        if (preferLight && crSoftLight >= 4.5f) return softLight;
        if (!preferLight && crSoftDark >= 4.5f) return softDark;
        if (crSoftLight >= crSoftDark && crSoftLight >= 4.5f) return softLight;
        if (crSoftDark > crSoftLight && crSoftDark >= 4.5f) return softDark;
        return BramsThemes.contrastRatio(0xFFFFFFFF, bg) >= BramsThemes.contrastRatio(0xFF000000, bg)
                ? 0xFFFFFFFF
                : 0xFF000000;
    }

    public static BarPalette resolvePalettePure(
            String engineId, q0 bramsPal, String bramsThemeMode, boolean dark) {
        String eng = engineId != null ? engineId.trim().toLowerCase(Locale.ROOT) : "brams";
        if ("liquid".equals(eng)) {
            if (dark) {
                int barBg = 0xE6181C28;
                int pillFill = 0xF0232836;
                int pillStroke = 0x45FFFFFF;
                int pillText = 0xFFF2F5FA;
                int pillSub = 0xFFA8B0C0;
                int accFill = 0xFF0A54A6;
                int accText = pickHighContrastInk(accFill, 0xFFEAF3FF, true);
                return new BarPalette(true, barBg, pillFill, pillStroke, pillText, pillSub,
                        accFill, accText, 0xFF6E1D24, 0xFFFFECEE, 19f, 1.0f, 0f);
            } else {
                int barBg = 0xEBECF1F8;
                int pillFill = 0xF7FFFFFF;
                int pillStroke = 0x36141820;
                int pillText = 0xFF141820;
                int pillSub = 0xFF525A68;
                int accFill = 0xFFD4E6FF;
                int accText = pickHighContrastInk(accFill, 0xFF003B82, false);
                return new BarPalette(false, barBg, pillFill, pillStroke, pillText, pillSub,
                        accFill, accText, 0xFFFFDFE2, 0xFF7D111C, 19f, 1.0f, 0f);
            }
        }
        if ("mine".equals(eng)) {
            if (dark) {
                int barBg = 0xE8141824;
                int pillFill = 0xF21F2534;
                int pillStroke = 0x42FFFFFF;
                int pillText = 0xFFF5F7FC;
                int pillSub = 0xFFB0B8C8;
                int accFill = 0xFF0A66C2;
                int accText = pickHighContrastInk(accFill, 0xFFFFFFFF, true);
                return new BarPalette(true, barBg, pillFill, pillStroke, pillText, pillSub,
                        accFill, accText, 0xFF6E1D24, 0xFFFFECEE, 19f, 1.0f, 0f);
            } else {
                int barBg = 0xEEEDF2FA;
                int pillFill = 0xF8FFFFFF;
                int pillStroke = 0x33141820;
                int pillText = 0xFF12161F;
                int pillSub = 0xFF4F5766;
                int accFill = 0xFFD6E8FF;
                int accText = pickHighContrastInk(accFill, 0xFF003B82, false);
                return new BarPalette(false, barBg, pillFill, pillStroke, pillText, pillSub,
                        accFill, accText, 0xFFFFDFE2, 0xFF7D111C, 19f, 1.0f, 0f);
            }
        }
        if ("gboard".equals(eng)) {
            if (dark) {
                int barBg = 0xFF1B1B1F;
                int pillFill = 0xFF2B2C33;
                int pillStroke = 0x33FFFFFF;
                int pillText = 0xFFE3E2E6;
                int pillSub = 0xFFA4A7B2;
                int accFill = 0xFF0842A0;
                int accText = pickHighContrastInk(accFill, 0xFFD3E3FD, true);
                return new BarPalette(true, barBg, pillFill, pillStroke, pillText, pillSub,
                        accFill, accText, 0xFF691B22, 0xFFFFDAD6, 19f, 1.0f, 0f);
            } else {
                int barBg = 0xFFECEEF4;
                int pillFill = 0xFFFFFFFF;
                int pillStroke = 0x281B1B1F;
                int pillText = 0xFF1B1B1F;
                int pillSub = 0xFF565963;
                int accFill = 0xFFD3E3FD;
                int accText = pickHighContrastInk(accFill, 0xFF0842A0, false);
                return new BarPalette(false, barBg, pillFill, pillStroke, pillText, pillSub,
                        accFill, accText, 0xFFFFDAD6, 0xFF7D121B, 19f, 1.0f, 0f);
            }
        }

        // Brams 236-theme engine: synchronize directly with active Brams header & keycap palette!
        boolean effDark = bramsPal != null ? bramsPal.a : dark;
        int barBg = BramsThemes.resolveHeaderBackdropColor(bramsPal, bramsThemeMode);
        int pillFill = BramsThemes.resolveTranslateBoxFillColor(bramsPal);
        int pillText = BramsThemes.resolveTranslateBoxTextColor(bramsPal, pillFill);
        int pillSub = BramsThemes.resolveTranslateHintColor(pillText, pillFill);
        int pillStroke = BramsThemes.resolveTranslateBoxStrokeColor(bramsPal, pillFill, false);

        int rawAccent = (bramsPal != null && bramsPal.k != 0)
                ? (bramsPal.k | 0xFF000000)
                : (effDark ? 0xFF0A84FF : 0xFF007AFF);
        int preferredAccInk = (bramsPal != null && bramsPal.o != 0) ? (bramsPal.o | 0xFF000000) : 0;
        int accFill = blendRgb(effDark ? 0.84f : 0.90f, pillFill, rawAccent);
        if (Math.abs(BramsThemes.relativeLuminance(accFill) - BramsThemes.relativeLuminance(pillFill)) < 0.04f) {
            accFill = effDark ? blendRgb(0.32f, pillFill, 0xFFFFFFFF) : blendRgb(0.22f, pillFill, 0xFF0055D4);
        }
        int accText = pickHighContrastInk(accFill, preferredAccInk, BramsThemes.relativeLuminance(accFill) < 0.36f);
        int dangerFill = effDark ? 0xFF681C24 : 0xFFFFDFE2;
        int dangerText = pickHighContrastInk(dangerFill, effDark ? 0xFFFFE5E8 : 0xFF7A101B, effDark);
        return new BarPalette(
                effDark, barBg, pillFill, pillStroke, pillText, pillSub,
                accFill, accText, dangerFill, dangerText, 18f, 1.0f, 0f);
    }

    public static BarPalette resolvePalette(Context ctx) {
        if (ctx == null) {
            return resolvePalettePure("gboard", null, "light", false);
        }
        String eng = BramsThemes.getAppearanceEngine(ctx);
        boolean dark = BramsThemes.isActiveBramsDark(ctx);
        if ("gboard".equals(eng) && Build.VERSION.SDK_INT >= 31 && BramsThemes.isGboardDynamicColor(ctx)) {
            try {
                int barBg = ctx.getColor(dark ? android.R.color.system_neutral1_900 : android.R.color.system_neutral1_100);
                int pillFill = ctx.getColor(dark ? android.R.color.system_neutral1_800 : android.R.color.system_neutral1_0);
                int pillText = pickHighContrastInk(pillFill,
                        ctx.getColor(dark ? android.R.color.system_neutral1_100 : android.R.color.system_neutral1_900), dark);
                int pillSub = BramsThemes.resolveTranslateHintColor(pillText, pillFill);
                int pillStroke = dark ? 0x33FFFFFF : 0x281B1B1F;
                int accFill = ctx.getColor(dark ? android.R.color.system_accent1_700 : android.R.color.system_accent1_100);
                int accText = pickHighContrastInk(accFill,
                        ctx.getColor(dark ? android.R.color.system_accent1_100 : android.R.color.system_accent1_800), dark);
                return new BarPalette(dark, barBg, pillFill, pillStroke, pillText, pillSub,
                        accFill, accText, dark ? 0xFF691B22 : 0xFFFFDAD6,
                        dark ? 0xFFFFDAD6 : 0xFF7D121B, 19f, 1.0f, 0f);
            } catch (Throwable ignore) {}
        }
        if ("mine".equals(eng)) {
            GBramsMineTheme.ResolvedMineStyle mst = GBramsMineTheme.resolveActiveStyle(ctx);
            BarPalette base = resolvePalettePure("mine", null, "auto", mst.darkTone);
            int accFill = blendRgb(mst.darkTone ? 0.78f : 0.25f, mst.darkTone ? 0xFF1E2432 : 0xFFFFFFFF, mst.accentRgb);
            int accText = pickHighContrastInk(accFill, mst.darkTone ? 0xFFFFFFFF : 0xFF10131A, mst.darkTone);
            return new BarPalette(mst.darkTone, base.barBg, base.pillFill, base.pillStroke,
                    base.pillText, base.pillSubText, accFill, accText,
                    base.dangerFill, base.dangerText, base.cornerRadiusDp, base.strokeWidthDp, base.elevationDp);
        }
        q0 pal = "brams".equals(eng) ? BramsThemes.getActiveBramsPalette(ctx) : null;
        String mode = "brams".equals(eng) ? BramsThemes.getThemeMode(ctx) : BramsThemes.getGboardThemeMode(ctx);
        return resolvePalettePure(eng, pal, mode, dark);
    }

    private static Typeface resolveBarTypeface(Context ctx, int weight) {
        try {
            boolean useSys = !BramsThemes.shouldUseBrandTypeface(BramsThemes.isSystemFont(ctx));
            Typeface tf = BramsResContext.resolveKeyboardTypeface(ctx, useSys, weight);
            if (tf != null) return tf;
        } catch (Throwable ignore) {}
        return weight >= 600 ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT;
    }

    private static int dp(Context ctx, float val) {
        float d = (ctx != null && ctx.getResources() != null)
                ? ctx.getResources().getDisplayMetrics().density
                : 2.75f;
        return Math.round(val * d);
    }

    private static GradientDrawable buildPillDrawable(Context ctx, int fill, int stroke, float radiusDp, float strokeDp) {
        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.RECTANGLE);
        gd.setColor(fill);
        gd.setCornerRadius(dp(ctx, radiusDp));
        if (strokeDp > 0f && (stroke >>> 24) > 0) {
            gd.setStroke(Math.max(1, dp(ctx, strokeDp)), stroke);
        }
        return gd;
    }

    public static boolean isOwnedSuggestionBarView(Object tagObj) {
        return TAG_SUGGESTION_BAR_ROOT.equals(tagObj) || GBramsClipPanel.isPanelTag(tagObj);
    }

    /**
     * Passively called when Gboard dispatches an internal negative keycode (Voice, AccessPoints, Emoji, Clipboard, Translate):
     * dismisses our center overlay capsule so Gboard's native header/voice strip has 100% unobstructed space.
     */
    public static void onNativeToolbarOrVoiceCodeObserved(int code) {
        if (sActiveMode == MODE_NONE) return;
        if (code == -10042 || code == -10217 || code == -10066
                || (code <= -10050 && code >= -10065)
                || (code <= -10133 && code >= -10145)
                || code == -101116) {
            runOnMain(new Runnable() {
                @Override
                public void run() {
                    sActiveMathCandidate = null;
                    sPendingClipSourceText = null;
                    sPendingClipTranslatedText = null;
                    detachOverlayBar();
                }
            });
        }
    }

    // =========================================================================
    // 2. SUGGESTION-BAR MATH EXPRESSION EVALUATOR & RUNTIME (ISSUE #1)
    // =========================================================================

    public static final class MathCandidate {
        public final String expression;
        public final String result;
        public final int deleteBeforeCursorCount;

        public MathCandidate(String expression, String result, int deleteBeforeCursorCount) {
            this.expression = expression;
            this.result = result;
            this.deleteBeforeCursorCount = deleteBeforeCursorCount;
        }

        public String getEquation() {
            return expression + "=" + result;
        }
    }

    public static boolean isCalculatorEnabled(Context ctx) {
        if (ctx == null) return true;
        return GBramsToolsUi.isSuggestionCalculatorEnabled(ctx);
    }

    private static boolean isEqualsChar(char c) {
        return c == '=' || c == '\uFF1D';
    }

    private static boolean isLineBreakChar(char c) {
        return c == '\n' || c == '\r' || c == '\u0085' || c == '\u2028' || c == '\u2029';
    }

    private static boolean isMathExprChar(char c) {
        if (Character.isDigit(c)) return true;
        if (Character.isWhitespace(c) && !isLineBreakChar(c)) return true;
        return c == '.' || c == '+' || c == '-' || c == '*' || c == '/' || c == '^' || c == '%'
                || c == '\u2212' || c == '\u00D7' || c == '\u00F7'
                || c == '(' || c == ')' || c == '\uFF08' || c == '\uFF09';
    }

    private static boolean hasInvalidMathSpaces(CharSequence cs, int start, int end) {
        boolean prevSpace = false;
        for (int i = start; i < end; i++) {
            char c = cs.charAt(i);
            if (Character.isWhitespace(c) && c != ' ') return true;
            boolean sp = (c == ' ');
            if (sp && prevSpace) return true;
            prevSpace = sp;
        }
        return false;
    }

    private static boolean hasAtLeastTwoNumbersAndOperator(String expr) {
        int numCount = 0;
        boolean inNum = false;
        boolean hasOp = false;
        for (int i = 0; i < expr.length(); i++) {
            char c = expr.charAt(i);
            if (Character.isDigit(c)) {
                if (!inNum) numCount++;
                inNum = true;
            } else if (c == '.') {
                // continue decimal literal
            } else {
                inNum = false;
                if (c == '+' || c == '-' || c == '*' || c == '/' || c == '^' || c == '%'
                        || c == '\u2212' || c == '\u00D7' || c == '\u00F7') {
                    hasOp = true;
                }
            }
        }
        return numCount >= 2 && hasOp;
    }

    public static MathCandidate evaluateMathCandidate(CharSequence beforeCursor) {
        if (beforeCursor == null || beforeCursor.length() == 0) return null;
        int len = beforeCursor.length();
        int end = len;
        int trailingSpaces = 0;
        while (end > 0 && Character.isWhitespace(beforeCursor.charAt(end - 1))) {
            if (beforeCursor.charAt(end - 1) != ' ') return null;
            trailingSpaces++;
            end--;
        }
        if (trailingSpaces > 1) return null;
        if (end > 0 && isEqualsChar(beforeCursor.charAt(end - 1))) {
            end--;
        }
        int minStart = Math.max(0, end - MAX_CALC_LOOKBACK);
        int start = end;
        while (start > minStart && isMathExprChar(beforeCursor.charAt(start - 1))) {
            start--;
        }
        if (start == minStart && minStart > 0 && isMathExprChar(beforeCursor.charAt(minStart - 1))) {
            return null;
        }
        while (start < end && Character.isWhitespace(beforeCursor.charAt(start))) {
            start++;
        }
        int deleteCount = len - start;
        if (start >= end || deleteCount > MAX_CALC_LOOKBACK || hasInvalidMathSpaces(beforeCursor, start, len)) {
            return null;
        }
        String rawExpr = beforeCursor.subSequence(start, end).toString().trim();
        if (!hasAtLeastTwoNumbersAndOperator(rawExpr)) {
            return null;
        }
        BigDecimal val = parseAndEvalBigDecimal(rawExpr);
        if (val == null) return null;
        String formatted = formatBigDecimalResult(val);
        if (formatted.isEmpty() || formatted.equals(rawExpr)) return null;
        return new MathCandidate(rawExpr, formatted, deleteCount);
    }

    private static final class MathParser {
        final String s;
        int pos;

        MathParser(String s) {
            this.s = s;
        }

        void skipWs() {
            while (pos < s.length() && s.charAt(pos) == ' ') pos++;
        }

        BigDecimal parseExpr() {
            BigDecimal v = parseTerm();
            if (v == null) return null;
            while (true) {
                skipWs();
                if (pos >= s.length()) break;
                char c = s.charAt(pos);
                if (c == '+' || c == '-' || c == '\u2212') {
                    pos++;
                    BigDecimal rhs = parseTerm();
                    if (rhs == null) return null;
                    v = (c == '+') ? v.add(rhs, MathContext.DECIMAL64) : v.subtract(rhs, MathContext.DECIMAL64);
                } else {
                    break;
                }
            }
            return v;
        }

        BigDecimal parseTerm() {
            BigDecimal v = parsePower();
            if (v == null) return null;
            while (true) {
                skipWs();
                if (pos >= s.length()) break;
                char c = s.charAt(pos);
                if (c == '*' || c == '\u00D7' || c == '/' || c == '\u00F7' || c == '%') {
                    pos++;
                    BigDecimal rhs = parsePower();
                    if (rhs == null) return null;
                    if (c == '*' || c == '\u00D7') {
                        v = v.multiply(rhs, MathContext.DECIMAL64);
                    } else if (c == '%') {
                        if (rhs.compareTo(BigDecimal.ZERO) == 0) return null;
                        v = v.remainder(rhs, MathContext.DECIMAL64);
                    } else {
                        if (rhs.compareTo(BigDecimal.ZERO) == 0) return null;
                        v = v.divide(rhs, MathContext.DECIMAL64);
                    }
                } else {
                    break;
                }
            }
            return v;
        }

        BigDecimal parsePower() {
            BigDecimal base = parseUnary();
            if (base == null) return null;
            skipWs();
            if (pos < s.length() && s.charAt(pos) == '^') {
                pos++;
                BigDecimal exp = parsePower();
                if (exp == null) return null;
                try {
                    int intExp = exp.intValueExact();
                    if (Math.abs(intExp) > 512) return null;
                    if (intExp >= 0) {
                        return base.pow(intExp, MathContext.DECIMAL64);
                    } else {
                        if (base.compareTo(BigDecimal.ZERO) == 0) return null;
                        return BigDecimal.ONE.divide(base.pow(-intExp, MathContext.DECIMAL64), MathContext.DECIMAL64);
                    }
                } catch (ArithmeticException ex) {
                    double d = Math.pow(base.doubleValue(), exp.doubleValue());
                    if (Double.isNaN(d) || Double.isInfinite(d)) return null;
                    return BigDecimal.valueOf(d);
                }
            }
            return base;
        }

        BigDecimal parseUnary() {
            skipWs();
            if (pos >= s.length()) return null;
            char c = s.charAt(pos);
            if (c == '+') {
                pos++;
                return parseUnary();
            }
            if (c == '-' || c == '\u2212') {
                pos++;
                BigDecimal inner = parseUnary();
                return inner != null ? inner.negate() : null;
            }
            return parsePrimary();
        }

        BigDecimal parsePrimary() {
            skipWs();
            if (pos >= s.length()) return null;
            char c = s.charAt(pos);
            if (c == '(' || c == '\uFF08') {
                pos++;
                BigDecimal inner = parseExpr();
                if (inner == null) return null;
                skipWs();
                if (pos >= s.length()) return null;
                char close = s.charAt(pos);
                if (close != ')' && close != '\uFF09') return null;
                pos++;
                return inner;
            }
            int start = pos;
            boolean sawDigit = false;
            boolean sawDot = false;
            while (pos < s.length()) {
                char ch = s.charAt(pos);
                if (Character.isDigit(ch)) {
                    sawDigit = true;
                    pos++;
                } else if (ch == '.' && !sawDot) {
                    sawDot = true;
                    pos++;
                } else {
                    break;
                }
            }
            if (!sawDigit) return null;
            try {
                return new BigDecimal(s.substring(start, pos));
            } catch (NumberFormatException e) {
                return null;
            }
        }
    }

    private static BigDecimal parseAndEvalBigDecimal(String expr) {
        try {
            MathParser p = new MathParser(expr);
            BigDecimal out = p.parseExpr();
            p.skipWs();
            if (out == null || p.pos != expr.length()) return null;
            return out;
        } catch (Throwable t) {
            return null;
        }
    }

    private static BigDecimal stripZerosSafe(BigDecimal bd) {
        if (bd.compareTo(BigDecimal.ZERO) == 0) return BigDecimal.ZERO;
        return bd.stripTrailingZeros();
    }

    private static String formatBigDecimalResult(BigDecimal raw) {
        try {
            if (raw.compareTo(BigDecimal.ZERO) == 0) return "0";
            BigDecimal stripped = stripZerosSafe(raw);
            int exp = (stripped.precision() - stripped.scale()) - 1;
            if (exp >= CALC_SCIENTIFIC_EXP_THRESHOLD) {
                BigDecimal mant = stripped.movePointLeft(exp);
                if (mant.scale() > MAX_CALC_FRACTION_DIGITS) {
                    mant = mant.setScale(MAX_CALC_FRACTION_DIGITS, RoundingMode.HALF_UP);
                }
                mant = stripZerosSafe(mant);
                if (mant.abs().compareTo(BigDecimal.TEN) >= 0) {
                    mant = stripZerosSafe(mant.movePointLeft(1));
                    exp++;
                }
                return mant.toPlainString() + "\u00D710" + toSuperscriptInt(exp);
            }
            BigDecimal rounded = raw;
            if (rounded.scale() > MAX_CALC_FRACTION_DIGITS) {
                rounded = rounded.setScale(MAX_CALC_FRACTION_DIGITS, RoundingMode.HALF_UP);
            }
            return stripZerosSafe(rounded).toPlainString();
        } catch (Throwable t) {
            return "";
        }
    }

    private static String toSuperscriptInt(int exp) {
        String s = Integer.toString(exp);
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '-': sb.append('\u207B'); break;
                case '0': sb.append('\u2070'); break;
                case '1': sb.append('\u00B9'); break;
                case '2': sb.append('\u00B2'); break;
                case '3': sb.append('\u00B3'); break;
                case '4': sb.append('\u2074'); break;
                case '5': sb.append('\u2075'); break;
                case '6': sb.append('\u2076'); break;
                case '7': sb.append('\u2077'); break;
                case '8': sb.append('\u2078'); break;
                case '9': sb.append('\u2079'); break;
                default: break;
            }
        }
        return sb.toString();
    }

    public static void onCalculatorInputViewStarted(Object serviceObj) {
        if (serviceObj instanceof InputMethodService) {
            InputMethodService ims = (InputMethodService) serviceObj;
            sActiveImsRef = new WeakReference<InputMethodService>(ims);
            ensureClipboardListener(ims);
            onImeResumeCheckClipboard(ims);
        }
        runOnMain(new Runnable() {
            @Override
            public void run() {
                refreshCalculatorNow();
            }
        });
    }

    public static boolean shouldDismissTranslateOnSelectionChangePure(
            boolean isTranslateMode,
            boolean isLoading,
            boolean hasTranslatedResult,
            int initialSelStart,
            int newSelStart,
            int newSelEnd,
            long elapsedMs) {
        if (!isTranslateMode || isLoading || hasTranslatedResult) return false;
        if (initialSelStart < 0 || elapsedMs <= 350L) return false;
        // Only dismiss when the user actually types new characters forward (newSelStart > initialSelStart),
        // NEVER when clearing a field to 0 or selecting/copying text.
        return newSelStart == newSelEnd && newSelStart > initialSelStart;
    }

    public static void onCalculatorSelectionUpdated(Object serviceObj, View inputView, final int newSelStart, final int newSelEnd) {
        if (serviceObj instanceof InputMethodService) {
            sActiveImsRef = new WeakReference<InputMethodService>((InputMethodService) serviceObj);
        }
        if (inputView != null) {
            sActiveInputViewRef = new WeakReference<View>(inputView);
        }
        runOnMain(new Runnable() {
            @Override
            public void run() {
                if (shouldDismissTranslateOnSelectionChangePure(
                        sActiveMode == MODE_TRANSLATE,
                        sTranslateLoading,
                        sPendingClipTranslatedText != null,
                        sTranslateInitialSelStart,
                        newSelStart,
                        newSelEnd,
                        BramsHook.safeUptimeMillis() - sTranslateShownUptimeMs)) {
                    // User started typing normal text instead of tapping "Dịch": consume this clip & get out of the way!
                    if (sPendingClipKey != null && !sPendingClipKey.isEmpty()) {
                        sLastConsumedClipKey = sPendingClipKey;
                    }
                    sPendingClipSourceText = null;
                    hideBarIfMode(MODE_TRANSLATE);
                }
                GBramsRamblerTranslate.onSelectionChanged();
                if (newSelStart != newSelEnd) {
                    sActiveMathCandidate = null;
                    if (sActiveMode == MODE_CALC) hideBarIfMode(MODE_CALC);
                    return;
                }
                refreshCalculatorNow();
            }
        });
    }

    public static void onCalculatorWindowHidden() {
        runOnMain(new Runnable() {
            @Override
            public void run() {
                sActiveMathCandidate = null;
                GBramsRamblerTranslate.clearUndo();
                detachOverlayBar();
            }
        });
    }

    public static void onThemeOrConfigChanged() {
        runOnMain(new Runnable() {
            @Override
            public void run() {
                if (sActiveMode == MODE_CALC && sActiveMathCandidate != null) {
                    renderCalculatorBar(sActiveMathCandidate);
                } else if (sActiveMode == MODE_TRANSLATE && sPendingClipSourceText != null) {
                    renderTranslateBar();
                }
            }
        });
    }

    private static void refreshCalculatorNow() {
        InputMethodService ims = resolveLiveIms();
        View iv = resolveLiveInputView();
        if (ims == null || iv == null || !isCalculatorEnabled(ims)) {
            sActiveMathCandidate = null;
            if (sActiveMode == MODE_CALC) hideBarIfMode(MODE_CALC);
            return;
        }
        EditorInfo ei = GBramsEnginePrefs.resolveActiveEditorInfo(ims);
        if (BramsThemes.isPasswordEditorInfo(ei)) {
            sActiveMathCandidate = null;
            if (sActiveMode == MODE_CALC) hideBarIfMode(MODE_CALC);
            return;
        }
        InputConnection ic = GBramsEnginePrefs.resolveActiveInputConnection(ims);
        if (ic == null) {
            sActiveMathCandidate = null;
            if (sActiveMode == MODE_CALC) hideBarIfMode(MODE_CALC);
            return;
        }
        CharSequence before = null;
        try {
            before = ic.getTextBeforeCursor(MAX_CALC_LOOKBACK, 0);
        } catch (Throwable ignore) {}
        MathCandidate cand = evaluateMathCandidate(before);
        if (cand == null) {
            sActiveMathCandidate = null;
            if (sActiveMode == MODE_CALC) {
                hideBarIfMode(MODE_CALC);
                if (sPendingClipSourceText != null && isClipboardAutoTranslateEnabled(ims)) {
                    renderTranslateBar();
                }
            }
            return;
        }
        sActiveMathCandidate = cand;
        renderCalculatorBar(cand);
    }

    private static void acceptMathCandidate(boolean keepEquation) {
        InputMethodService ims = resolveLiveIms();
        MathCandidate snap = sActiveMathCandidate;
        if (ims == null || snap == null) {
            hideBarIfMode(MODE_CALC);
            return;
        }
        InputConnection ic = GBramsEnginePrefs.resolveActiveInputConnection(ims);
        if (ic == null) {
            hideBarIfMode(MODE_CALC);
            return;
        }
        try {
            CharSequence before = ic.getTextBeforeCursor(MAX_CALC_LOOKBACK, 0);
            MathCandidate fresh = evaluateMathCandidate(before);
            MathCandidate target = fresh != null ? fresh : snap;
            ic.beginBatchEdit();
            try {
                ic.finishComposingText();
                ic.deleteSurroundingText(target.deleteBeforeCursorCount, 0);
                ic.commitText(keepEquation ? target.getEquation() : target.result, 1);
            } finally {
                ic.endBatchEdit();
            }
        } catch (Throwable ignore) {}
        sActiveMathCandidate = null;
        hideBarIfMode(MODE_CALC);
    }

    private static void copyTextSafely(Context ctx, String label, String text, String toastMsg) {
        if (ctx == null || text == null) return;
        try {
            sSelfCopiedText = text;
            ClipboardManager cm = (ClipboardManager) ctx.getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) {
                cm.setPrimaryClip(ClipData.newPlainText(label, text));
                if (toastMsg != null && !toastMsg.isEmpty()) {
                    Toast.makeText(ctx, toastMsg, Toast.LENGTH_SHORT).show();
                }
            }
        } catch (Throwable ignore) {}
    }

    public static String friendlyLangNameVi(String langCodeOrTag) {
        if (langCodeOrTag == null) return "Ngoại ngữ";
        String low = langCodeOrTag.toLowerCase(Locale.ROOT);
        if (low.startsWith("vi")) return "Việt";
        if (low.startsWith("en")) return "Anh";
        if (low.startsWith("zh")) return "Trung";
        if (low.startsWith("ja")) return "Nhật";
        if (low.startsWith("ko")) return "Hàn";
        if (low.startsWith("fr")) return "Pháp";
        if (low.startsWith("de")) return "Đức";
        if (low.startsWith("es")) return "TBN";
        if (low.startsWith("ru")) return "Nga";
        if (low.startsWith("th")) return "Thái";
        if (low.startsWith("ar")) return "Ả Rập";
        return "Ngoại ngữ";
    }

    // =========================================================================
    // 3. CLIPBOARD FOREIGN-LANGUAGE AUTO-TRANSLATE SUGGESTION (ISSUE #6)
    // =========================================================================

    public static boolean isClipboardAutoTranslateEnabled(Context ctx) {
        if (ctx == null) return false;
        return GBramsEnginePrefs.getBool(ctx, GBramsEnginePrefs.KEY_AUTO_SHOW_TRANSLATE, true);
    }

    public static void setClipboardAutoTranslateEnabled(Context ctx, boolean enabled) {
        GBramsEnginePrefs.putBool(ctx, GBramsEnginePrefs.KEY_AUTO_SHOW_TRANSLATE, enabled);
        if (!enabled) {
            sPendingClipSourceText = null;
            sPendingClipTranslatedText = null;
            runOnMain(new Runnable() {
                @Override
                public void run() {
                    hideBarIfMode(MODE_TRANSLATE);
                }
            });
        } else if (ctx != null) {
            sLastConsumedClipKey = "";
            onImeResumeCheckClipboard(ctx);
        }
    }

    public static void ensureClipboardListener(Context ctx) {
        if (ctx == null || sClipListenerRegistered) return;
        final Context appCtx = ctx.getApplicationContext() != null ? ctx.getApplicationContext() : ctx;
        try {
            final ClipboardManager cm = (ClipboardManager) appCtx.getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm == null) return;
            sClipListenerRegistered = true;
            cm.addPrimaryClipChangedListener(new ClipboardManager.OnPrimaryClipChangedListener() {
                @Override
                public void onPrimaryClipChanged() {
                    sLatestObservedClipWallMs = System.currentTimeMillis();
                    if (!isClipboardAutoTranslateEnabled(appCtx)) return;
                    inspectPrimaryClipNow(appCtx, true);
                }
            });
        } catch (Throwable ignore) {}
    }

    public static void onImeResumeCheckClipboard(final Context ctx) {
        if (ctx == null) return;
        ensureClipboardListener(ctx);
        if (!isClipboardAutoTranslateEnabled(ctx)) {
            if (sActiveMode == MODE_TRANSLATE) {
                runOnMain(new Runnable() {
                    @Override
                    public void run() {
                        hideBarIfMode(MODE_TRANSLATE);
                    }
                });
            }
            return;
        }
        postMainDelayed(new Runnable() {
            @Override
            public void run() {
                inspectPrimaryClipNow(ctx, false);
            }
        }, 90L);
        postMainDelayed(new Runnable() {
            @Override
            public void run() {
                if (sActiveMode == MODE_NONE && sPendingClipSourceText != null && isClipboardAutoTranslateEnabled(ctx)) {
                    inspectPrimaryClipNow(ctx, false);
                }
            }
        }, 260L);
    }

    private static boolean isClipSensitive(ClipDescription desc) {
        if (desc == null || Build.VERSION.SDK_INT < 24) return false;
        try {
            android.os.PersistableBundle extras = desc.getExtras();
            if (extras != null) {
                return extras.getBoolean("android.content.extra.IS_SENSITIVE", false);
            }
        } catch (Throwable ignore) {}
        return false;
    }

    private static void inspectPrimaryClipNow(Context ctx, boolean fromLiveChange) {
        if (ctx == null || !isClipboardAutoTranslateEnabled(ctx)) return;
        InputMethodService ims = resolveLiveIms();
        int curSelStart = -1;
        String currentEditorBefore = "";
        boolean hasSelectionInEditor = false;
        if (ims != null) {
            EditorInfo ei = GBramsEnginePrefs.resolveActiveEditorInfo(ims);
            if (BramsThemes.isPasswordEditorInfo(ei)) return;
            InputConnection ic = GBramsEnginePrefs.resolveActiveInputConnection(ims);
            if (ic != null) {
                try {
                    CharSequence sel = ic.getSelectedText(0);
                    hasSelectionInEditor = sel != null && sel.length() > 0;
                    CharSequence bef = ic.getTextBeforeCursor(256, 0);
                    currentEditorBefore = bef != null ? bef.toString() : "";
                    curSelStart = currentEditorBefore.length();
                } catch (Throwable ignore) {}
            }
        }
        try {
            ClipboardManager cm = (ClipboardManager) ctx.getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm == null || !cm.hasPrimaryClip()) return;
            ClipData clip = cm.getPrimaryClip();
            if (clip == null || clip.getItemCount() <= 0) return;
            ClipDescription desc = clip.getDescription();
            if (isClipSensitive(desc)) return;
            long clipTs = 0L;
            if (desc != null && Build.VERSION.SDK_INT >= 26) {
                try {
                    clipTs = desc.getTimestamp();
                } catch (Throwable ignore) {}
            }
            long effTs = clipTs > 0L ? clipTs : sLatestObservedClipWallMs;
            if (!fromLiveChange && effTs > 0L) {
                long age = System.currentTimeMillis() - effTs;
                if (age > CLIP_FRESH_WINDOW_MS) return;
            }
            CharSequence rawCs = clip.getItemAt(0).getText();
            if (rawCs == null) return;
            String text = rawCs.toString().trim();
            if (text.isEmpty() || text.equals(sSelfCopiedText)) return;
            if (text.length() > 480) {
                text = text.substring(0, 480).trim();
            }
            int contentHash = text.hashCode() ^ (text.length() * 31);
            if (contentHash != sLastObservedClipHash) {
                sLastObservedClipHash = contentHash;
                sLastConsumedClipKey = "";
            }
            String clipKey = clipTs + "|" + text.hashCode() + "|" + text.length();
            if (clipKey.equals(sLastConsumedClipKey)) return;

            String activeLang = GBramsSmartEngine.getActiveLanguageTag(ctx);
            String srcLang = detectForeignClipboardLanguage(text, activeLang);
            if (srcLang == null) return;

            String targetLang = resolveTranslateTargetLang(srcLang, activeLang);
            boolean samePending = clipKey.equals(sPendingClipKey) && text.equals(sPendingClipSourceText);
            sPendingClipKey = clipKey;
            sPendingClipSourceText = text;
            sPendingClipSrcLang = srcLang;
            sPendingClipTargetLang = targetLang;
            if (!samePending) {
                sPendingClipTranslatedText = TRANSLATE_CACHE.get(targetLang + "|" + text);
                sTranslateLoading = false;
            }
            // If user just pressed Copy inside the source field (text still selected or right before cursor),
            // stage the pending offer without flashing over the source selection; it appears as soon as they
            // focus/clear the destination input box!
            if (fromLiveChange && (ims == null || !ims.isInputViewShown() || hasSelectionInEditor
                    || (!currentEditorBefore.isEmpty() && currentEditorBefore.trim().endsWith(text)))) {
                return;
            }
            sTranslateShownUptimeMs = BramsHook.safeUptimeMillis();
            sTranslateInitialSelStart = curSelStart;

            if (sActiveMode != MODE_CALC) {
                renderTranslateBar();
            }
        } catch (Throwable ignore) {}
    }

    private static String resolveTranslateTargetLang(String detectedSrc, String activeImeTag) {
        String activeBase = "vi";
        if (activeImeTag != null && activeImeTag.length() >= 2) {
            activeBase = activeImeTag.substring(0, 2).toLowerCase(Locale.ROOT);
        }
        if (!activeBase.equalsIgnoreCase(detectedSrc)) {
            return activeBase;
        }
        return "vi".equalsIgnoreCase(detectedSrc) ? "en" : "vi";
    }

    private static boolean hasVietnameseSpecificDiacritic(String s) {
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if ((c >= '\u1EA0' && c <= '\u1EF9')
                    || c == '\u0102' || c == '\u0103'
                    || c == '\u0110' || c == '\u0111'
                    || c == '\u0128' || c == '\u0129'
                    || c == '\u0168' || c == '\u0169'
                    || c == '\u01A0' || c == '\u01A1'
                    || c == '\u01AF' || c == '\u01B0') {
                return true;
            }
        }
        return false;
    }

    public static String detectForeignClipboardLanguage(String rawText, String activeImeLangTag) {
        if (rawText == null) return null;
        String text = rawText.trim();
        if (text.length() < 3) return null;
        String low = text.toLowerCase(Locale.ROOT);
        if (low.startsWith("http://") || low.startsWith("https://") || low.startsWith("www.")
                || low.startsWith("ftp://") || low.startsWith("mailto:")) {
            return null;
        }
        if (text.indexOf(' ') < 0 && (text.indexOf('@') > 0 || text.indexOf("://") > 0 || text.indexOf('/') >= 0)) {
            return null;
        }
        if (evaluateMathCandidate(text) != null) {
            return null;
        }

        int hangul = 0, kana = 0, han = 0, cyrillic = 0, thai = 0, arabic = 0, latin = 0, digits = 0;
        for (int i = 0; i < text.length(); ) {
            int cp = text.codePointAt(i);
            i += Character.charCount(cp);
            if ((cp >= 0xAC00 && cp <= 0xD7AF) || (cp >= 0x3130 && cp <= 0x318F)) {
                hangul++;
            } else if (cp >= 0x3040 && cp <= 0x30FF) {
                kana++;
            } else if (cp >= 0x4E00 && cp <= 0x9FFF) {
                han++;
            } else if (cp >= 0x0400 && cp <= 0x04FF) {
                cyrillic++;
            } else if (cp >= 0x0E00 && cp <= 0x0E7F) {
                thai++;
            } else if (cp >= 0x0600 && cp <= 0x06FF) {
                arabic++;
            } else if (Character.isLetter(cp)) {
                latin++;
            } else if (Character.isDigit(cp)) {
                digits++;
            }
        }
        int totalLetters = hangul + kana + han + cyrillic + thai + arabic + latin;
        if (totalLetters < 2) return null;
        if (digits > totalLetters * 2) return null;

        String activeBase = "vi";
        if (activeImeLangTag != null && activeImeLangTag.length() >= 2) {
            activeBase = activeImeLangTag.substring(0, 2).toLowerCase(Locale.ROOT);
        }

        String detected = null;
        if (hangul >= 2 && hangul >= han) {
            detected = "ko";
        } else if (kana >= 1 && (kana + han) >= 2) {
            detected = "ja";
        } else if (han >= 2) {
            detected = "zh";
        } else if (cyrillic >= 3) {
            detected = "ru";
        } else if (thai >= 3) {
            detected = "th";
        } else if (arabic >= 3) {
            detected = "ar";
        } else if (latin >= 4) {
            if (hasVietnameseSpecificDiacritic(text)) {
                detected = "vi";
            } else {
                String[] rawTokens = low.split("[^\\p{L}]+");
                int wordCount = 0;
                int viHits = 0;
                int enHits = 0;
                for (int i = 0; i < rawTokens.length; i++) {
                    String w = rawTokens[i];
                    if (w.length() < 2) continue;
                    wordCount++;
                    if (VI_UNACCENTED_STOPWORDS.contains(w)) viHits++;
                    if (COMMON_EN_WORDS.contains(w)) enHits++;
                }
                if (wordCount < 2) return null;
                if (viHits >= 2 && viHits > enHits) {
                    detected = "vi";
                } else if (viHits >= 1 && wordCount <= 3 && enHits == 0) {
                    detected = "vi";
                } else {
                    detected = "en";
                }
            }
        }

        if (detected == null || detected.equalsIgnoreCase(activeBase)) {
            return null;
        }
        return detected;
    }

    public static String parseGtxTranslateResponse(String json) {
        if (json == null || json.isEmpty()) return "";
        int n = json.length();
        int i = 0;
        while (i < n && Character.isWhitespace(json.charAt(i))) i++;
        if (i >= n || json.charAt(i) != '[') return "";
        i++;
        while (i < n && Character.isWhitespace(json.charAt(i))) i++;
        if (i >= n || json.charAt(i) != '[') return "";
        i++;

        StringBuilder out = new StringBuilder();
        if (i < n && json.charAt(i) == '"') { // short form: [["translation","source language"]]
            readJsonStringLiteral(json, i + 1, out);
            return out.toString().trim();
        }
        while (i < n) {
            while (i < n && Character.isWhitespace(json.charAt(i))) i++;
            if (i >= n || json.charAt(i) == ']') break;
            if (json.charAt(i) != '[') break;
            i++;
            while (i < n && Character.isWhitespace(json.charAt(i))) i++;
            if (i < n && json.charAt(i) == '"') {
                StringBuilder seg = new StringBuilder();
                i = readJsonStringLiteral(json, i + 1, seg);
                out.append(seg);
            }
            int depth = 1;
            boolean inStr = false;
            while (i < n && depth > 0) {
                char c = json.charAt(i++);
                if (inStr) {
                    if (c == '\\' && i < n) {
                        i++;
                    } else if (c == '"') {
                        inStr = false;
                    }
                } else {
                    if (c == '"') inStr = true;
                    else if (c == '[') depth++;
                    else if (c == ']') depth--;
                }
            }
            while (i < n && Character.isWhitespace(json.charAt(i))) i++;
            if (i < n && json.charAt(i) == ',') {
                i++;
            }
        }
        return out.toString().trim();
    }

    private static int readJsonStringLiteral(String json, int pos, StringBuilder out) {
        int n = json.length();
        while (pos < n) {
            char c = json.charAt(pos++);
            if (c == '"') {
                return pos;
            }
            if (c == '\\' && pos < n) {
                char esc = json.charAt(pos++);
                switch (esc) {
                    case '"': out.append('"'); break;
                    case '\\': out.append('\\'); break;
                    case '/': out.append('/'); break;
                    case 'n': out.append('\n'); break;
                    case 'r': break;
                    case 't': out.append('\t'); break;
                    case 'b': out.append('\b'); break;
                    case 'f': out.append('\f'); break;
                    case 'u':
                        if (pos + 4 <= n) {
                            try {
                                int cp = Integer.parseInt(json.substring(pos, pos + 4), 16);
                                out.append((char) cp);
                                pos += 4;
                            } catch (NumberFormatException ignore) {}
                        }
                        break;
                    default:
                        out.append(esc);
                        break;
                }
            } else {
                out.append(c);
            }
        }
        return pos;
    }

    /** Blocking; call from a worker thread. Returns "" on any failure. Shared by clipboard and voice translation. */
    static String fetchTranslation(String dstLang, String srcText) {
        String key = dstLang + "|" + srcText;
        String cached = TRANSLATE_CACHE.get(key);
        if (cached != null && !cached.isEmpty()) return cached;
        // One entry is throttled or unreachable now and then: go through all of them, wait, then once more.
        for (int round = 0; round < 2; round++) {
            boolean offline = true;
            for (int i = 0; i < TRANSLATE_URLS.length; i++) {
                int host = (sTranslateHost + i) % TRANSLATE_URLS.length;
                int code = requestTranslation(TRANSLATE_URLS[host], dstLang, srcText, key);
                if (code == 200) {
                    sTranslateHost = host;
                    return TRANSLATE_CACHE.get(key);
                }
                sTranslateFail = code;
                if (code != TR_OFFLINE) offline = false;
            }
            if (offline) sTranslateFail = TR_OFFLINE;
            if (round == 0) {
                try {
                    Thread.sleep(1200L);
                } catch (InterruptedException e) {
                    return "";
                }
            }
        }
        return "";
    }

    /** Same service behind separate addresses; each has its own request limit. */
    private static final String[] TRANSLATE_URLS = {
            "https://translate.googleapis.com/translate_a/single?client=gtx&dt=t&sl=auto&tl=",
            "https://translate.google.com/translate_a/single?client=at&dt=t&sl=auto&tl=",
            "https://clients5.google.com/translate_a/t?client=dict-chrome-ex&sl=auto&tl="
    };
    static final int TR_OFFLINE = -1;
    static final int TR_SLOW = -2;
    /** Address that answered last, tried first next time. */
    private static volatile int sTranslateHost;
    private static volatile int sTranslateFail;

    /** Why the last translation failed, in words for a toast. */
    static String translateFailReason(int code) {
        if (code == TR_OFFLINE) return "không có mạng";
        if (code == TR_SLOW) return "mạng quá chậm";
        if (code == 429 || code == 403 || code == 503) return "Google đang giới hạn lượt dịch, thử lại sau ít phút";
        return "máy chủ dịch lỗi " + code;
    }

    static String lastTranslateFailReason() {
        return translateFailReason(sTranslateFail);
    }

    /** Stores the translation under {@code key} and returns 200, or returns why it failed. */
    private static int requestTranslation(String url, String dstLang, String srcText, String key) {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(url + URLEncoder.encode(dstLang, "UTF-8")).openConnection();
            conn.setConnectTimeout(4500);
            conn.setReadTimeout(8000);
            conn.setRequestProperty("User-Agent", "Mozilla/5.0");
            conn.setRequestMethod("POST");
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded;charset=UTF-8");
            java.io.OutputStream os = conn.getOutputStream();
            os.write(("q=" + URLEncoder.encode(srcText, "UTF-8")).getBytes("UTF-8"));
            os.close();
            int code = conn.getResponseCode();
            if (code != 200) return code;
            BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), "UTF-8"));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) {
                sb.append(line);
            }
            br.close();
            String text = parseGtxTranslateResponse(sb.toString());
            if (text.isEmpty()) return 204;
            TRANSLATE_CACHE.put(key, text);
            return 200;
        } catch (java.net.UnknownHostException e) {
            return TR_OFFLINE;
        } catch (java.net.ConnectException e) {
            return TR_OFFLINE;
        } catch (Throwable e) {
            return TR_SLOW;
        } finally {
            if (conn != null) {
                try { conn.disconnect(); } catch (Throwable ignore) {}
            }
        }
    }

    private static void executeAsyncClipboardTranslation(final Context ctx) {
        final String srcText = sPendingClipSourceText;
        final String dstLang = sPendingClipTargetLang != null ? sPendingClipTargetLang : "vi";
        if (srcText == null || srcText.isEmpty() || sTranslateLoading) return;
        String cached = TRANSLATE_CACHE.get(dstLang + "|" + srcText);
        if (cached != null && !cached.isEmpty()) {
            sPendingClipTranslatedText = cached;
            sTranslateLoading = false;
            renderTranslateBar();
            return;
        }
        sTranslateLoading = true;
        final int reqId = ++sTranslateReqSeq;
        renderTranslateBar();

        Thread worker = new Thread(new Runnable() {
            @Override
            public void run() {
                final String finalRes = fetchTranslation(dstLang, srcText);
                runOnMain(new Runnable() {
                    @Override
                    public void run() {
                        if (reqId != sTranslateReqSeq) return;
                        sTranslateLoading = false;
                        if (finalRes != null && !finalRes.isEmpty()) {
                            sPendingClipTranslatedText = finalRes;
                            if (sActiveMode == MODE_TRANSLATE) {
                                renderTranslateBar();
                            }
                        } else {
                            if (ctx != null) {
                                Toast.makeText(ctx, "Chưa dịch được: " + lastTranslateFailReason(), Toast.LENGTH_SHORT).show();
                            }
                            if (sActiveMode == MODE_TRANSLATE) {
                                renderTranslateBar();
                            }
                        }
                    }
                });
            }
        }, "GBrams-ClipTranslate");
        worker.setDaemon(true);
        worker.start();
    }

    // =========================================================================
    // 4. NON-DESTRUCTIVE VIEW ATTACHMENT ON INPUTVIEW (FRAMELAYOUT) ONLY
    // =========================================================================

    private static InputMethodService resolveLiveIms() {
        InputMethodService ims = sActiveImsRef != null ? sActiveImsRef.get() : null;
        if (ims != null) return ims;
        View iv = resolveLiveInputView();
        if (iv != null) {
            ims = BramsHook.resolveIms(iv.getContext());
            if (ims != null) {
                sActiveImsRef = new WeakReference<InputMethodService>(ims);
            }
        }
        return ims;
    }

    private static View resolveLiveInputView() {
        View iv = sActiveInputViewRef != null ? sActiveInputViewRef.get() : null;
        if (iv != null && iv.isAttachedToWindow()) return iv;
        View hookIv = BramsHook.getLastInputView();
        if (hookIv != null) {
            sActiveInputViewRef = new WeakReference<View>(hookIv);
        }
        return hookIv;
    }

    private static int findKeyboardPanelTopFallback(FrameLayout root, View cur, int rootScreenY, int bestScreenY, int depth) {
        if (cur == null || depth > 16 || cur.getVisibility() != View.VISIBLE || !cur.isAttachedToWindow()) {
            return bestScreenY;
        }
        Context ctx = root.getContext();
        if (cur != root
                && cur.getWidth() >= Math.round(root.getWidth() * 0.85f)
                && cur.getHeight() >= dp(ctx, 160f)) {
            int[] loc = new int[2];
            cur.getLocationOnScreen(loc);
            int rootBottom = rootScreenY + root.getHeight();
            int minTop = rootScreenY + root.getHeight() / 3;
            if (loc[1] >= minTop && (loc[1] + cur.getHeight()) >= (rootBottom - dp(ctx, 48f))) {
                bestScreenY = Math.min(bestScreenY, loc[1]);
            }
        }
        if (cur instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) cur;
            for (int i = 0, n = vg.getChildCount(); i < n; i++) {
                bestScreenY = findKeyboardPanelTopFallback(root, vg.getChildAt(i), rootScreenY, bestScreenY, depth + 1);
            }
        }
        return bestScreenY;
    }

    private static OverlayGeometry resolveLiveOverlayGeometry(FrameLayout inputView) {
        if (inputView == null || inputView.getWidth() <= 0 || inputView.getHeight() <= 0) {
            return null;
        }
        Context ctx = inputView.getContext();
        float density = (ctx != null && ctx.getResources() != null)
                ? ctx.getResources().getDisplayMetrics().density
                : 2.75f;
        int[] ivLoc = new int[2];
        inputView.getLocationOnScreen(ivLoc);

        View hdr = inputView.findViewById(BramsThemes.ID_HEADER_HOLDER);
        if (hdr == null || hdr.getVisibility() != View.VISIBLE || hdr.getWidth() <= 0 || hdr.getHeight() <= 0) {
            hdr = inputView.findViewById(BramsThemes.ID_TOP_HEADER_HOLDER);
        }
        if (hdr != null && hdr.getVisibility() == View.VISIBLE && hdr.getWidth() > 0 && hdr.getHeight() > 0) {
            int[] hdrLoc = new int[2];
            hdr.getLocationOnScreen(hdrLoc);
            int pLeft = Math.max(0, hdrLoc[0] - ivLoc[0]);
            int pTop = Math.max(0, hdrLoc[1] - ivLoc[1]);
            return computeOverlayGeometryPure(pLeft, pTop, hdr.getWidth(), hdr.getHeight(), density);
        }

        int panelScreenTop = findKeyboardPanelTopFallback(inputView, inputView, ivLoc[1], Integer.MAX_VALUE, 0);
        if (panelScreenTop == Integer.MAX_VALUE) {
            return null;
        }
        int pTop = Math.max(0, panelScreenTop - ivLoc[1]);
        return computeOverlayGeometryPure(0, pTop, inputView.getWidth(), dp(ctx, 44f), density);
    }

    private static void scheduleDeferredRenderRetry(final View iv, final int mode) {
        if (iv == null || sLayoutRetryPosted) return;
        sLayoutRetryPosted = true;
        iv.postDelayed(new Runnable() {
            @Override
            public void run() {
                sLayoutRetryPosted = false;
                if (mode == MODE_CALC && sActiveMathCandidate != null) {
                    renderCalculatorBar(sActiveMathCandidate);
                } else if (mode == MODE_TRANSLATE && sPendingClipSourceText != null) {
                    renderTranslateBar();
                } else if (mode == MODE_VOICE_UNDO) {
                    renderVoiceUndoBar();
                }
            }
        }, 70L);
    }

    /**
     * Called directly from KeyboardViewHolder.j() whenever Gboard swaps the active view inside
     * ID_HEADER_HOLDER, ID_TOP_HEADER_HOLDER, or ID_BODY_HOLDER (e.g. Voice header, AI Rambler,
     * Clipboard, Emoji, Sticker, GIF, Translate, or Expanded AccessPoints grid).
     */
    public static void onKeyboardHolderViewChanged(final View holder, final Object keyboardTypeObj, final View newChild) {
        if (sActiveMode == MODE_NONE || holder == null) return;
        runOnMain(new Runnable() {
            @Override
            public void run() {
                if (sActiveMode == MODE_NONE) return;
                int id = holder.getId();
                if (id == BramsThemes.ID_HEADER_HOLDER || id == BramsThemes.ID_TOP_HEADER_HOLDER) {
                    View mountedHdr = sMountedHeaderChildRef != null ? sMountedHeaderChildRef.get() : null;
                    if (newChild == null || (mountedHdr != null && newChild != mountedHdr)) {
                        boolean isUtilityHdr = newChild != null
                                && BramsThemes.isTranslateHeaderRoot(newChild.getId(), newChild.getTag());
                        if (sActiveMode == MODE_TRANSLATE
                                && newChild != null
                                && !isUtilityHdr
                                && (BramsHook.safeUptimeMillis() - sTranslateShownUptimeMs) < 750L) {
                            sMountedHeaderChildRef = new WeakReference<View>(newChild);
                            if (sRootBar != null) sRootBar.bringToFront();
                            return;
                        }
                        boolean remount = sActiveMode == MODE_VOICE_UNDO;
                        sActiveMathCandidate = null;
                        detachOverlayBar();
                        // Rambler closing its own header must not take the "Bản gốc" offer with it.
                        if (remount) scheduleDeferredRenderRetry(resolveLiveInputView(), MODE_VOICE_UNDO);
                    }
                } else if (id == BramsThemes.ID_BODY_HOLDER) {
                    if (newChild == null || BramsThemes.isUtilityPanelViewTree(newChild)) {
                        sActiveMathCandidate = null;
                        detachOverlayBar();
                    }
                }
            }
        });
    }

    private static LinearLayout ensureMountedBar(int mode, BarPalette pal) {
        View rawIv = resolveLiveInputView();
        if (!(rawIv instanceof FrameLayout)) return null;
        FrameLayout host = (FrameLayout) rawIv;
        View bodyHolder = host.findViewById(BramsThemes.ID_BODY_HOLDER);
        View activeBody = BramsThemes.resolveActiveHolderView(bodyHolder);
        if (activeBody != null && BramsThemes.isUtilityPanelViewTree(activeBody)) {
            return null;
        }
        OverlayGeometry geom = resolveLiveOverlayGeometry(host);
        if (geom == null) {
            scheduleDeferredRenderRetry(host, mode);
            return null;
        }
        View hdrHolder = host.findViewById(BramsThemes.ID_HEADER_HOLDER);
        View activeHdr = BramsThemes.resolveActiveHolderView(hdrHolder);
        sMountedHeaderChildRef = activeHdr != null ? new WeakReference<View>(activeHdr) : null;
        Context ctx = host.getContext();

        LinearLayout bar = sRootBar;
        if (bar != null && bar.getParent() != host) {
            ViewParent oldP = bar.getParent();
            if (oldP instanceof ViewGroup) {
                ((ViewGroup) oldP).removeView(bar);
            }
            bar = null;
            sRootBar = null;
        }
        if (bar == null) {
            // Remove any stale orphaned capsule view on InputView before adding a fresh one
            for (int i = host.getChildCount() - 1; i >= 0; i--) {
                View ch = host.getChildAt(i);
                if (ch != null && TAG_SUGGESTION_BAR_ROOT.equals(ch.getTag())) {
                    host.removeViewAt(i);
                }
            }
            bar = new LinearLayout(ctx);
            bar.setTag(TAG_SUGGESTION_BAR_ROOT);
            bar.setOrientation(LinearLayout.HORIZONTAL);
            bar.setGravity(Gravity.CENTER_VERTICAL);
            bar.setClickable(true);
            bar.setFocusable(false);
            if (Build.VERSION.SDK_INT >= 21) {
                bar.setElevation(0f);
                bar.setTranslationZ(dp(ctx, 24f));
                bar.setOutlineProvider(null);
            }
            FrameLayout.LayoutParams flp = new FrameLayout.LayoutParams(
                    geom.widthPx, geom.heightPx, Gravity.TOP | Gravity.LEFT);
            flp.leftMargin = geom.leftMarginPx;
            flp.topMargin = geom.topMarginPx;
            host.addView(bar, flp);
            sRootBar = bar;
        } else {
            ViewGroup.LayoutParams rawLp = bar.getLayoutParams();
            if (rawLp instanceof FrameLayout.LayoutParams) {
                FrameLayout.LayoutParams flp = (FrameLayout.LayoutParams) rawLp;
                if (flp.width != geom.widthPx || flp.height != geom.heightPx
                        || flp.leftMargin != geom.leftMarginPx || flp.topMargin != geom.topMarginPx) {
                    flp.width = geom.widthPx;
                    flp.height = geom.heightPx;
                    flp.gravity = Gravity.TOP | Gravity.LEFT;
                    flp.leftMargin = geom.leftMarginPx;
                    flp.topMargin = geom.topMarginPx;
                    bar.setLayoutParams(flp);
                }
            }
        }
        sActiveMode = mode;
        bar.setVisibility(View.VISIBLE);
        bar.setBackground(buildPillDrawable(
                ctx, pal.pillFill, pal.pillStroke, pal.cornerRadiusDp, pal.strokeWidthDp));
        int padOuter = dp(ctx, 3f);
        bar.setPadding(padOuter, padOuter, padOuter, padOuter);
        bar.bringToFront();
        bar.removeAllViews();
        return bar;
    }

    private static void hideBarIfMode(int expectedMode) {
        if (sActiveMode != expectedMode) return;
        detachOverlayBar();
    }

    private static void detachOverlayBar() {
        sActiveMode = MODE_NONE;
        sMountedHeaderChildRef = null;
        LinearLayout bar = sRootBar;
        sRootBar = null;
        if (bar != null) {
            ViewParent vp = bar.getParent();
            if (vp instanceof ViewGroup) {
                ViewGroup vg = (ViewGroup) vp;
                vg.removeView(bar);
                vg.invalidate();
            }
        }
    }

    private static void renderCalculatorBar(final MathCandidate cand) {
        View iv = resolveLiveInputView();
        if (iv == null || cand == null) return;
        final Context ctx = iv.getContext();
        BarPalette pal = resolvePalette(ctx);
        LinearLayout bar = ensureMountedBar(MODE_CALC, pal);
        if (bar == null) return;

        Typeface regTf = resolveBarTypeface(ctx, 500);
        Typeface boldTf = resolveBarTypeface(ctx, 600);
        float innerRadiusDp = Math.max(12f, pal.cornerRadiusDp - 3f);

        // Left scrollable equation area inside the unified capsule: "125 + 75 = 200"
        final HorizontalScrollView eqScroll = new HorizontalScrollView(ctx);
        eqScroll.setHorizontalScrollBarEnabled(false);
        eqScroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        eqScroll.setFillViewport(true);
        if (Build.VERSION.SDK_INT >= 21) eqScroll.setElevation(0f);

        TextView eqTv = new TextView(ctx);
        eqTv.setText(cand.expression + " = " + cand.result);
        eqTv.setTextColor(pal.pillText);
        eqTv.setTypeface(regTf);
        eqTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.2f);
        eqTv.setSingleLine(true);
        eqTv.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        eqTv.setPadding(dp(ctx, 12f), 0, dp(ctx, 10f), 0);
        View.OnClickListener keepEqClick = new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                BramsHaptics.playKeyPress(ctx, v);
                acceptMathCandidate(true);
            }
        };
        View.OnLongClickListener copyResLong = new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                copyTextSafely(ctx, "GBrams Calculator", cand.result, "Đã sao chép kết quả: " + cand.result);
                return true;
            }
        };
        eqScroll.setOnClickListener(keepEqClick);
        eqScroll.setOnLongClickListener(copyResLong);
        eqTv.setOnClickListener(keepEqClick);
        eqTv.setOnLongClickListener(copyResLong);
        eqScroll.addView(eqTv, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT));
        eqScroll.post(new Runnable() {
            @Override
            public void run() {
                try {
                    eqScroll.fullScroll(View.FOCUS_RIGHT);
                } catch (Throwable ignore) {}
            }
        });

        LinearLayout.LayoutParams eqLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
        eqLp.rightMargin = dp(ctx, 4f);
        bar.addView(eqScroll, eqLp);

        // Right primary accent action pill: "= 200"
        TextView resTv = new TextView(ctx);
        resTv.setText("= " + cand.result);
        resTv.setTextColor(pal.accentText);
        resTv.setTypeface(boldTf);
        resTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
        resTv.setSingleLine(true);
        resTv.setEllipsize(TextUtils.TruncateAt.END);
        resTv.setGravity(Gravity.CENTER);
        resTv.setPadding(dp(ctx, 14f), 0, dp(ctx, 14f), 0);
        resTv.setMinimumWidth(dp(ctx, 68f));
        resTv.setMaxWidth(dp(ctx, 150f));
        resTv.setBackground(buildPillDrawable(ctx, pal.accentFill, 0, innerRadiusDp, 0f));
        if (Build.VERSION.SDK_INT >= 21) resTv.setElevation(0f);
        resTv.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                BramsHaptics.playKeyPress(ctx, v);
                acceptMathCandidate(false);
            }
        });
        resTv.setOnLongClickListener(copyResLong);
        bar.addView(resTv, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private static void renderTranslateBar() {
        View iv = resolveLiveInputView();
        final String srcText = sPendingClipSourceText;
        if (iv == null || srcText == null || srcText.isEmpty()) return;
        final Context ctx = iv.getContext();
        BarPalette pal = resolvePalette(ctx);
        LinearLayout bar = ensureMountedBar(MODE_TRANSLATE, pal);
        if (bar == null) return;

        Typeface regTf = resolveBarTypeface(ctx, 500);
        Typeface boldTf = resolveBarTypeface(ctx, 600);
        float innerRadiusDp = Math.max(12f, pal.cornerRadiusDp - 3f);
        final String translated = sPendingClipTranslatedText;
        final boolean hasResult = translated != null && !translated.isEmpty();

        HorizontalScrollView textScroll = new HorizontalScrollView(ctx);
        textScroll.setHorizontalScrollBarEnabled(false);
        textScroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        textScroll.setFillViewport(true);

        TextView bodyTv = new TextView(ctx);
        if (sTranslateLoading) {
            bodyTv.setText("Đang dịch sang Tiếng " + friendlyLangNameVi(sPendingClipTargetLang) + "…");
            bodyTv.setTextColor(pal.pillSubText);
        } else if (hasResult) {
            bodyTv.setText(translated);
            bodyTv.setTextColor(pal.pillText);
        } else {
            String oneLine = srcText.replace('\n', ' ').trim();
            if (oneLine.length() > 44) oneLine = oneLine.substring(0, 44) + "…";
            bodyTv.setText(friendlyLangNameVi(sPendingClipSrcLang) + " → "
                    + friendlyLangNameVi(sPendingClipTargetLang) + ": " + oneLine);
            bodyTv.setTextColor(pal.pillText);
        }
        bodyTv.setTypeface(regTf);
        bodyTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        bodyTv.setSingleLine(true);
        bodyTv.setGravity(Gravity.CENTER_VERTICAL);
        bodyTv.setPadding(dp(ctx, 11f), 0, dp(ctx, 8f), 0);
        bodyTv.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                BramsHaptics.playKeyPress(ctx, v);
                if (hasResult) {
                    insertTranslatedClipToEditor(ctx, translated);
                } else {
                    executeAsyncClipboardTranslation(ctx);
                }
            }
        });
        textScroll.addView(bodyTv, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout.LayoutParams scrollLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
        scrollLp.rightMargin = dp(ctx, 4f);
        bar.addView(textScroll, scrollLp);

        if (hasResult) {
            TextView copyBtn = new TextView(ctx);
            copyBtn.setText("Chép");
            copyBtn.setTextColor(pal.pillText);
            copyBtn.setTypeface(boldTf);
            copyBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
            copyBtn.setGravity(Gravity.CENTER);
            copyBtn.setPadding(dp(ctx, 9f), 0, dp(ctx, 9f), 0);
            copyBtn.setBackground(buildPillDrawable(ctx, pal.barBg, pal.pillStroke, innerRadiusDp, 0.8f));
            copyBtn.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    BramsHaptics.playKeyPress(ctx, v);
                    if (sPendingClipKey != null && !sPendingClipKey.isEmpty()) {
                        sLastConsumedClipKey = sPendingClipKey;
                    }
                    copyTextSafely(ctx, "GBrams Translate", translated, "Đã sao chép bản dịch");
                }
            });
            LinearLayout.LayoutParams cpLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT);
            cpLp.rightMargin = dp(ctx, 4f);
            bar.addView(copyBtn, cpLp);
        }

        TextView actionBtn = new TextView(ctx);
        actionBtn.setText(sTranslateLoading ? "…" : (hasResult ? "Chèn" : "Dịch"));
        actionBtn.setTextColor(pal.accentText);
        actionBtn.setTypeface(boldTf);
        actionBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        actionBtn.setGravity(Gravity.CENTER);
        actionBtn.setPadding(dp(ctx, 11f), 0, dp(ctx, 11f), 0);
        actionBtn.setBackground(buildPillDrawable(ctx, pal.accentFill, 0, innerRadiusDp, 0f));
        actionBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                BramsHaptics.playKeyPress(ctx, v);
                if (hasResult) {
                    insertTranslatedClipToEditor(ctx, translated);
                } else {
                    executeAsyncClipboardTranslation(ctx);
                }
            }
        });
        LinearLayout.LayoutParams actLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT);
        actLp.rightMargin = dp(ctx, 3f);
        bar.addView(actionBtn, actLp);

        TextView closeBtn = new TextView(ctx);
        closeBtn.setText("\u2715");
        closeBtn.setTextColor(pal.pillSubText);
        closeBtn.setTypeface(boldTf);
        closeBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        closeBtn.setGravity(Gravity.CENTER);
        closeBtn.setPadding(dp(ctx, 8f), 0, dp(ctx, 9f), 0);
        closeBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (sPendingClipKey != null && !sPendingClipKey.isEmpty()) {
                    sLastConsumedClipKey = sPendingClipKey;
                }
                sPendingClipSourceText = null;
                sPendingClipTranslatedText = null;
                hideBarIfMode(MODE_TRANSLATE);
            }
        });
        bar.addView(closeBtn, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    static void hideVoiceUndoBar() {
        runOnMain(new Runnable() {
            @Override
            public void run() {
                hideBarIfMode(MODE_VOICE_UNDO);
            }
        });
    }

    /** "Đã dịch sang Tiếng Anh | Bản gốc | x" after a voice translation. */
    static void renderVoiceUndoBar() {
        View iv = resolveLiveInputView();
        String label = GBramsRamblerTranslate.undoLabel();
        if (iv == null || label == null) return;
        final Context ctx = iv.getContext();
        BarPalette pal = resolvePalette(ctx);
        LinearLayout bar = ensureMountedBar(MODE_VOICE_UNDO, pal);
        if (bar == null) return;

        TextView body = voiceBarText(ctx, label, pal.pillText, 500, 11f);
        body.setGravity(Gravity.CENTER_VERTICAL);
        bar.addView(body, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));

        TextView swap = voiceBarText(ctx, GBramsRamblerTranslate.undoAction(), pal.accentText, 600, 12f);
        swap.setBackground(buildPillDrawable(ctx, pal.accentFill, 0, Math.max(12f, pal.cornerRadiusDp - 3f), 0f));
        swap.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                BramsHaptics.playKeyPress(ctx, v);
                GBramsRamblerTranslate.toggleOriginal();
            }
        });
        bar.addView(swap, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT));

        TextView close = voiceBarText(ctx, "\u2715", pal.pillSubText, 600, 9f);
        close.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                GBramsRamblerTranslate.clearUndo();
            }
        });
        bar.addView(close, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private static TextView voiceBarText(Context ctx, String text, int color, int weight, float padDp) {
        TextView tv = new TextView(ctx);
        tv.setText(text);
        tv.setTextColor(color);
        tv.setTypeface(resolveBarTypeface(ctx, weight));
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        tv.setSingleLine(true);
        tv.setEllipsize(TextUtils.TruncateAt.END);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(dp(ctx, padDp), 0, dp(ctx, padDp), 0);
        return tv;
    }

    private static void insertTranslatedClipToEditor(Context ctx, String translated) {
        if (translated == null || translated.isEmpty()) return;
        InputMethodService ims = resolveLiveIms();
        boolean committed = false;
        if (ims != null) {
            InputConnection ic = GBramsEnginePrefs.resolveActiveInputConnection(ims);
            if (ic != null) {
                try {
                    ic.beginBatchEdit();
                    try {
                        ic.finishComposingText();
                        ic.commitText(translated, 1);
                        committed = true;
                    } finally {
                        ic.endBatchEdit();
                    }
                } catch (Throwable ignore) {}
            }
        }
        if (!committed) {
            copyTextSafely(ctx, "GBrams Translate", translated, "Đã sao chép bản dịch");
        }
        if (sPendingClipKey != null && !sPendingClipKey.isEmpty()) {
            sLastConsumedClipKey = sPendingClipKey;
        }
        sPendingClipSourceText = null;
        sPendingClipTranslatedText = null;
        hideBarIfMode(MODE_TRANSLATE);
    }

    private static void runOnMain(final Runnable r) {
        if (r == null) return;
        try {
            Looper ml = Looper.getMainLooper();
            if (Looper.myLooper() == ml) {
                r.run();
                return;
            }
            Handler h = mainHandlerOrNull();
            if (h != null) {
                h.post(new Runnable() {
                    @Override
                    public void run() {
                        try {
                            r.run();
                        } catch (Throwable ignore) {}
                    }
                });
            }
        } catch (Throwable stubOrErr) {
            try {
                r.run();
            } catch (Throwable ignore) {}
        }
    }
}
