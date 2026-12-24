package com.bramsgboard.mod;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.media.ExifInterface;
import android.net.Uri;
import android.os.Build;
import android.util.Base64;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.view.Window;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import com.liquidglass.kb.LiquidBridge;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Locale;

/**
 * 4th Appearance Engine: "Của tôi" ("mine") — Personal Photo & Custom Keycap Studio for GBrams v1.3.3.
 *
 * Key architecture guarantees:
 *   - Strictly bounded to BramsThemes.computeChassisBounds(inputView, ...) + sanitizeChassisBoundsPure(...)
 *     so the keyboard NEVER draws over the full-screen InputView window above the keyboard header.
 *   - Interactive draggable & pinch-zoomable photo crop (1.0x..3.0x zoom, X/Y pan persisted per photo)
 *     via both the dedicated "Căn chỉnh vùng cắt ảnh" studio and direct drag on the live preview.
 *   - Phím nổi 3D ("raised") vs Phím phẳng ("flat"), key border, corner radius (4..22dp), keycap opacity (0..100%).
 *   - Anti-obscure character legibility ("Chống chìm chữ"): crop-aware luminance & accent extraction,
 *     auto/manual dark-light tone, contrast scrim (0..75%), cached separable blur (0..100%), and high-contrast
 *     character halo/shadow so letters & hints never sink into busy photos even at 0% keycap opacity.
 *   - Unified key font size (75..130%), System Font toggle, and Blank Keys ("Phím trống"), with zero RGB LED interference.
 */
public final class GBramsMineTheme {
    private static final int MATCH = -1;
    private static final int WRAP = -2;

    public static final String ENGINE_ID = "mine";

    public static final String KEY_STYLE_RAISED = "raised";
    public static final String KEY_STYLE_FLAT = "flat";
    public static final String[] KEY_STYLE_IDS = {KEY_STYLE_RAISED, KEY_STYLE_FLAT};
    public static final String[] KEY_STYLE_LABELS_VI = {"Phím nổi 3D", "Phím phẳng"};

    public static final String[] TONE_MODE_IDS = {"auto", "dark", "light"};
    public static final String[] TONE_MODE_LABELS_VI = {"Tự động", "Chữ sáng", "Chữ tối"};

    public static final String PREF_MINE_WALLPAPER_ID = "gbrams_mine_wallpaper_id";
    public static final String PREF_MINE_KEY_STYLE = "gbrams_mine_key_style";
    public static final String PREF_MINE_KEY_BORDER = "gbrams_mine_key_border";
    public static final String PREF_MINE_CORNER_RADIUS = "gbrams_mine_corner_radius";
    public static final String PREF_MINE_KEY_ALPHA = "gbrams_mine_key_alpha";
    public static final String PREF_MINE_TONE_MODE = "gbrams_mine_tone_mode";
    public static final String PREF_MINE_DIM_PCT = "gbrams_mine_dim_pct";
    public static final String PREF_MINE_BLUR_PCT = "gbrams_mine_blur_pct";
    public static final String PREF_MINE_CHAR_HALO = "gbrams_mine_char_halo";
    public static final String PREF_MINE_ACCENT_IDX = "gbrams_mine_accent_idx";
    public static final String PREF_MINE_PHOTO_LUMA = "gbrams_mine_photo_luma";
    public static final String PREF_MINE_PHOTO_AVG_RGB = "gbrams_mine_photo_avg_rgb";
    public static final String PREF_MINE_PHOTO_ACCENT = "gbrams_mine_photo_accent";
    public static final String PREF_MINE_PHOTO_B64 = "gbrams_mine_photo_b64";
    public static final String PREF_MINE_CROP_PAN_X = "gbrams_mine_crop_pan_x";
    public static final String PREF_MINE_CROP_PAN_Y = "gbrams_mine_crop_pan_y";
    public static final String PREF_MINE_CROP_ZOOM = "gbrams_mine_crop_zoom";
    public static final String PREF_MINE_CROP_MAP = "gbrams_mine_crop_map";

    public static final String[] PRESET_IDS = {
        "preset_midnight", "preset_ocean", "preset_aurora",
        "preset_sunset", "preset_sakura", "preset_mist"
    };
    public static final String[] PRESET_NAMES_VI = {
        "Đêm Sao", "Đại Dương", "Cực Quang",
        "Hoàng Hôn", "Anh Đào", "Sương Mai"
    };
    private static final int[][] PRESET_GRADIENTS = {
        {0xFF10162B, 0xFF1F2B4D, 0xFF3A2C5E, 0xFF4F8CFF}, // Đêm Sao
        {0xFF0A2239, 0xFF134E6F, 0xFF1B7F8E, 0xFF32C5FF}, // Đại Dương
        {0xFF0E2420, 0xFF164A41, 0xFF2E7D6B, 0xFF4ADE80}, // Cực Quang
        {0xFF2B132C, 0xFF6B2146, 0xFFB84A39, 0xFFFF8A5B}, // Hoàng Hôn
        {0xFFFCE7F3, 0xFFF9C6DF, 0xFFE9D5FF, 0xFFDB2777}, // Anh Đào (Light)
        {0xFFEAF2FF, 0xFFD8E6FA, 0xFFC7D9F2, 0xFF007AFF}  // Sương Mai (Light)
    };

    public static final int[] ACCENT_SWATCHES = {
        0,          // 0: Tự động theo ảnh
        0xFF0A84FF, // 1: Xanh iOS
        0xFF5E5CE6, // 2: Tím Indigo
        0xFF30D158, // 3: Xanh Ngọc
        0xFFFF9F0A, // 4: Cam Hổ Phách
        0xFFFF375F, // 5: Hồng Đào
        0xFF64D2FF  // 6: Xanh Băng
    };
    public static final String[] ACCENT_NAMES_VI = {
        "Theo ảnh", "Xanh dương", "Indigo", "Ngọc lục", "Hổ phách", "Hồng đào", "Xanh băng"
    };

    private static final int TAG_MINE_MUTATED = 0x62720501;
    private static final int TAG_MINE_ORIG_BG = 0x62720502;
    private static final int TAG_MINE_ORIG_TEXT_COL = 0x62720503;
    private static final int TAG_MINE_ICON_MUTATED = 0x62720504;
    private static final int TAG_MINE_ICON_TINT = 0x62720520;
    private static final int TAG_MINE_STYLE_STAMP = 0x62720505;
    private static final int TAG_MINE_CONTAINER_BG = 0x62720506;
    private static final int TAG_MINE_CONTAINER_FG = 0x62720507;
    private static final int TAG_MINE_NAV_BG = 0x62720508;
    private static final Object NULL_SENTINEL = new Object();

    private static final int MAX_DECODE_PX = 1440;
    private static final int MAX_SAVED_PHOTOS = 12;

    private static volatile int sStyleGen = 1;
    private static Bitmap sRawPhotoCache;
    private static String sRawPhotoCacheId = "";
    private static Bitmap sPreparedBackdrop;
    private static String sPreparedBackdropKey = "";

    private static final View[] sPressedKeys = new View[16];
    private static final ArrayList<View> sTmpSoftKeys = new ArrayList<View>(64);
    private static final ArrayList<ArrayList<View>> sTmpRowPool = new ArrayList<ArrayList<View>>(6);
    private static final ArrayList<ArrayList<View>> sTmpRows = new ArrayList<ArrayList<View>>(6);
    private static final ArrayList<Float> sTmpRowWidths = new ArrayList<Float>(32);
    private static final Rect sTmpRect = new Rect();
    private static final Rect sTmpChildRect = new Rect();
    private static final Rect sTmpPadRect = new Rect();
    private static final RectF sTmpChassis = new RectF();
    private static final RectF sTmpChassisClip = new RectF();
    private static final float[] sTmpHdrBot = new float[1];
    private static final float[] sTmpTopRadii = new float[8];
    private static final float[] sTmpCapBounds = new float[4];
    private static final float[] sTmpUntXY = new float[2];
    private static final Path sTmpChassisPath = new Path();
    private static final RectF sTmpCapRect = new RectF();
    private static final RectF sTmpSkirtRect = new RectF();
    private static final RectF sTmpHiRect = new RectF();
    private static final Paint sPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final Paint sBorderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final Paint sKeyTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final Paint sKeyHintPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final Paint.FontMetrics sTmpFontMetrics = new Paint.FontMetrics();
    private static int sLastMineNavCol = 0;
    private static WeakReference<View> sLastMineNavRootRef;

    private GBramsMineTheme() {}

    public static final class ResolvedMineStyle {
        public final boolean darkTone;
        public final String keyStyle;
        public final boolean raised3d;
        public final boolean keyBorder;
        public final int cornerRadiusDp;
        public final int keyAlphaPct;
        public final int dimPct;
        public final boolean charHalo;
        public final int scrimColor;
        public final int compositedBackdropRgb;
        public final int compositedKeyBackdropRgb;
        public final int keyFillColor;
        public final int specialKeyFillColor;
        public final int pressedKeyFillColor;
        public final int accentKeyFillColor;
        public final int keyBorderColor;
        public final int keySkirtColor;
        public final int topHighlightColor;
        public final int topHighlightAlpha;
        public final float skirtDepthDp;
        public final int primaryTextColor;
        public final int secondaryTextColor;
        public final int accentTextColor;
        public final int iconColor;
        public final int haloColor;
        public final float haloRadiusDp;
        public final float haloDyDp;
        public final int navBarColor;
        public final int accentRgb;

        ResolvedMineStyle(
                boolean darkTone,
                String keyStyle,
                boolean keyBorder,
                int cornerRadiusDp,
                int keyAlphaPct,
                int dimPct,
                boolean charHalo,
                int scrimColor,
                int compositedBackdropRgb,
                int compositedKeyBackdropRgb,
                int keyFillColor,
                int specialKeyFillColor,
                int pressedKeyFillColor,
                int accentKeyFillColor,
                int keyBorderColor,
                int keySkirtColor,
                int topHighlightColor,
                int topHighlightAlpha,
                float skirtDepthDp,
                int primaryTextColor,
                int secondaryTextColor,
                int accentTextColor,
                int iconColor,
                int haloColor,
                float haloRadiusDp,
                float haloDyDp,
                int navBarColor,
                int accentRgb) {
            this.darkTone = darkTone;
            this.keyStyle = keyStyle;
            this.raised3d = KEY_STYLE_RAISED.equals(keyStyle);
            this.keyBorder = keyBorder;
            this.cornerRadiusDp = cornerRadiusDp;
            this.keyAlphaPct = keyAlphaPct;
            this.dimPct = dimPct;
            this.charHalo = charHalo;
            this.scrimColor = scrimColor;
            this.compositedBackdropRgb = compositedBackdropRgb;
            this.compositedKeyBackdropRgb = compositedKeyBackdropRgb;
            this.keyFillColor = keyFillColor;
            this.specialKeyFillColor = specialKeyFillColor;
            this.pressedKeyFillColor = pressedKeyFillColor;
            this.accentKeyFillColor = accentKeyFillColor;
            this.keyBorderColor = keyBorderColor;
            this.keySkirtColor = keySkirtColor;
            this.topHighlightColor = topHighlightColor;
            this.topHighlightAlpha = topHighlightAlpha;
            this.skirtDepthDp = skirtDepthDp;
            this.primaryTextColor = primaryTextColor;
            this.secondaryTextColor = secondaryTextColor;
            this.accentTextColor = accentTextColor;
            this.iconColor = iconColor;
            this.haloColor = haloColor;
            this.haloRadiusDp = haloRadiusDp;
            this.haloDyDp = haloDyDp;
            this.navBarColor = navBarColor;
            this.accentRgb = accentRgb;
        }
    }

    // =========================================================================
    // 1. PURE MATH: CHASSIS GUARD, DRAGGABLE CROP & ANTI-OBSCURE LEGIBILITY
    // =========================================================================

    private static int clamp(int v, int lo, int hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }

    private static float clampF(float v, float lo, float hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }

    public static String normalizeKeyStyle(String raw) {
        if (raw != null && KEY_STYLE_FLAT.equalsIgnoreCase(raw.trim())) {
            return KEY_STYLE_FLAT;
        }
        return KEY_STYLE_RAISED;
    }

    public static int keyStyleIndex(String raw) {
        return KEY_STYLE_FLAT.equals(normalizeKeyStyle(raw)) ? 1 : 0;
    }

    public static String normalizeToneMode(String raw) {
        if (raw == null) return "auto";
        String low = raw.trim().toLowerCase(Locale.ROOT);
        if ("dark".equals(low)) return "dark";
        if ("light".equals(low)) return "light";
        return "auto";
    }

    public static int toneModeIndex(String raw) {
        String norm = normalizeToneMode(raw);
        if ("dark".equals(norm)) return 1;
        if ("light".equals(norm)) return 2;
        return 0;
    }

    /**
     * Validates and clamps computed keyboard chassis bounds inside InputView.
     * Defense-in-depth guard: if InputView is a tall portrait full-screen window (inputH > inputW * 1.05f),
     * rejects unmeasured full-window rects (top < 15% and height > 78% of screen) so "Của tôi" NEVER fills the screen!
     */
    public static float[] sanitizeChassisBoundsPure(
            int inputW, int inputH, float chL, float chT, float chR, float chB) {
        if (inputW <= 4 || inputH <= 4) return null;
        float l = clampF(chL, 0f, inputW);
        float t = clampF(chT, 0f, inputH);
        float r = clampF(chR, 0f, inputW);
        float b = clampF(chB, 0f, inputH);
        float cw = r - l;
        float ch = b - t;
        if (cw <= 8f || ch <= 8f) return null;
        if (inputH > inputW * 1.05f && t < inputH * 0.15f && ch > inputH * 0.78f) {
            return null;
        }
        return new float[]{l, t, r, b};
    }

    public static int computeInSampleSizePure(int srcW, int srcH, int maxDimPx) {
        int maxDim = Math.max(64, maxDimPx);
        int sample = 1;
        int w = Math.max(1, srcW);
        int h = Math.max(1, srcH);
        while ((w / sample) > maxDim || (h / sample) > maxDim) {
            sample <<= 1;
        }
        return Math.max(1, sample);
    }

    /** Center-crop convenience overload (equivalent to panX=0.5f, panY=0.5f, zoom=1.0f). */
    public static int[] computeCenterCropRectPure(int srcW, int srcH, int targetW, int targetH) {
        return computeCustomCropRectPure(srcW, srcH, targetW, targetH, 0.5f, 0.5f, 1.0f);
    }

    /**
     * Computes exact [left, top, right, bottom] source crop rectangle matching targetW:targetH aspect ratio,
     * positioned by normalized user drag pan (panX, panY in [0..1]) and zoom (in [1.0..3.0]).
     */
    public static int[] computeCustomCropRectPure(
            int srcW, int srcH, int targetW, int targetH,
            float panX, float panY, float zoom) {
        int sw = Math.max(1, srcW);
        int sh = Math.max(1, srcH);
        int tw = Math.max(1, targetW);
        int th = Math.max(1, targetH);
        float px = clampF(panX, 0f, 1f);
        float py = clampF(panY, 0f, 1f);
        float zm = clampF(zoom, 1.0f, 3.0f);

        float srcAspect = (float) sw / (float) sh;
        float dstAspect = (float) tw / (float) th;
        float baseW;
        float baseH;
        if (Math.abs(srcAspect - dstAspect) < 0.005f) {
            baseW = sw;
            baseH = sh;
        } else if (srcAspect > dstAspect) {
            baseH = sh;
            baseW = sh * dstAspect;
        } else {
            baseW = sw;
            baseH = sw / dstAspect;
        }
        int cropW = Math.max(1, Math.min(sw, Math.round(baseW / zm)));
        int cropH = Math.max(1, Math.min(sh, Math.round(baseH / zm)));
        int slackX = Math.max(0, sw - cropW);
        int slackY = Math.max(0, sh - cropH);
        int left = clamp(Math.round(slackX * px), 0, slackX);
        int top = clamp(Math.round(slackY * py), 0, slackY);
        return new int[]{left, top, Math.min(sw, left + cropW), Math.min(sh, top + cropH)};
    }

    /**
     * Converts finger drag delta (dragDxPx, dragDyPx) on an on-screen crop viewport (viewportW x viewportH)
     * into updated normalized [panX, panY] with 1:1 physical finger-tracking direction.
     */
    public static float[] applyDragDeltaToPanPure(
            int srcW, int srcH, int cropW, int cropH,
            float viewportW, float viewportH,
            float curPanX, float curPanY,
            float dragDxPx, float dragDyPx) {
        float px = clampF(curPanX, 0f, 1f);
        float py = clampF(curPanY, 0f, 1f);
        float scaleX = viewportW / Math.max(1f, cropW);
        float scaleY = viewportH / Math.max(1f, cropH);
        float slackScreenX = Math.max(0f, (srcW - cropW) * scaleX);
        float slackScreenY = Math.max(0f, (srcH - cropH) * scaleY);
        if (slackScreenX > 1f) {
            px = clampF(px - (dragDxPx / slackScreenX), 0f, 1f);
        }
        if (slackScreenY > 1f) {
            py = clampF(py - (dragDyPx / slackScreenY), 0f, 1f);
        }
        return new float[]{px, py};
    }

    /** Identifies Silk Material 3 background pill ImageViews (".background-icon.for-*") that must stay hidden on custom keycaps. */
    public static boolean isBackgroundIconTagPure(Object tagObj) {
        return (tagObj instanceof CharSequence) && tagObj.toString().contains(".background-icon");
    }

    /** Exact sub-pixel vertical glyph centering baseline around centerY from FontMetrics ascent & descent. */
    public static float computeCenteredBaselineYPure(float centerY, float fontAscent, float fontDescent) {
        return centerY - (fontAscent + fontDescent) * 0.5f;
    }

    /**
     * Pure keycap geometry reconciler for "Của tôi" body keys:
     * - Indents wide edge single-letter keys ('a', 'l') to standard letter width centered on their label.
     * - Trims oversized QWERTY Shift / Backspace outer hit boxes (~1.32x stdLetterW) while preserving full width on 3/4-col Numpads (stdLetterW == 0).
     * - Applies pre-inset-aware keycap gaps and raised 3D bottom skirt clearance.
     */
    public static boolean reconcileMineKeycapBoundsPure(
            float rawCellL,
            float rawCellT,
            float rawCellR,
            float rawCellB,
            boolean usedInnerKeytop,
            int innerKeytopW,
            int innerKeytopH,
            int cellViewW,
            int cellViewH,
            int padL,
            int padT,
            int padR,
            int padB,
            String kind,
            boolean isSingleLetter,
            float stdLetterW,
            float labelCenterX,
            float chL,
            float chR,
            boolean raised3d,
            float skirtPx,
            float dp,
            float[] outCapLtrb) {
        if (outCapLtrb == null || outCapLtrb.length < 4) return false;
        float cL = rawCellL;
        float cT = rawCellT;
        float cR = rawCellR;
        float cB = rawCellB;
        if (cR - cL < 8f || cB - cT < 8f) return false;

        int asymThresh = Math.max(6, Math.round(3.5f * dp));
        if (!usedInnerKeytop && Math.abs(padL - padR) >= asymThresh
                && (cR - cL - Math.abs(padL - padR)) > 8f * dp) {
            if (padL > padR) {
                cL += (padL - padR);
            } else {
                cR -= (padR - padL);
            }
        }

        float cellW = cR - cL;
        if (isSingleLetter && stdLetterW > 8f && cellW > stdLetterW * 1.15f) {
            float cx = (labelCenterX > rawCellL && labelCenterX < rawCellR)
                    ? labelCenterX
                    : (cL + cR) * 0.5f;
            float nl = cx - stdLetterW * 0.5f;
            if (nl < rawCellL) nl = rawCellL;
            if (nl + stdLetterW > rawCellR) nl = rawCellR - stdLetterW;
            cL = nl;
            cR = nl + stdLetterW;
        } else if (stdLetterW > 8f && cellW > stdLetterW * 1.35f) {
            float maxModW = stdLetterW * 1.32f;
            if ("shift".equals(kind)) {
                cR = cL + maxModW;
            } else if ("delete".equals(kind)) {
                cL = cR - maxModW;
            }
        }

        float cw = cR - cL;
        float ch = cB - cT;
        boolean horizPreInset = usedInnerKeytop && cellViewW > 0 && innerKeytopW < (cellViewW - Math.round(3.0f * dp));
        boolean vertPreInset = usedInnerKeytop && cellViewH > 0 && innerKeytopH < (cellViewH - Math.round(3.5f * dp));
        float gapX = horizPreInset ? Math.min(1.0f * dp, cw * 0.04f) : Math.min(cw * 0.14f, 2.6f * dp);
        float gapY = vertPreInset ? Math.min(1.0f * dp, ch * 0.04f) : Math.min(ch * 0.14f, 3.3f * dp);

        float left = cL + gapX;
        float top = cT + gapY;
        float right = cR - gapX;
        float bottom = cB - gapY - (raised3d ? skirtPx * 0.45f : 0f);
        if (chR > chL + 32f * dp) {
            float minEdgeL = chL + 3.0f * dp;
            float maxEdgeR = chR - 3.0f * dp;
            if (left < minEdgeL && right > minEdgeL + 8f * dp) left = minEdgeL;
            if (right > maxEdgeR && left < maxEdgeR - 8f * dp) right = maxEdgeR;
        }
        if (right <= left + 4f || bottom <= top + 4f) return false;
        outCapLtrb[0] = left;
        outCapLtrb[1] = top;
        outCapLtrb[2] = right;
        outCapLtrb[3] = bottom;
        return true;
    }

    /**
     * Direct 2-finger spread/pinch on the keyboard crop frame:
     * Spreading fingers apart (scaleFactor > 1.0, "mở rộng") EXPANDS the keyboard frame (decreases zoom toward 1.0);
     * pinching fingers together (scaleFactor < 1.0, "thu gọn") SHRINKS the keyboard frame (increases zoom toward 3.0).
     */
    public static float applyKeyboardFramePinchScalePure(float curZoom, float scaleFactor) {
        return clampF(curZoom / Math.max(0.15f, scaleFactor), 1.0f, 3.0f);
    }

    /** Moves the keyboard crop frame 1:1 with finger drag (+dragDxPx, +dragDyPx) across the stationary photo. */
    public static float[] applyKeyboardFramePanDeltaPure(
            float imgW,
            float imgH,
            float boxW,
            float boxH,
            float curPanX,
            float curPanY,
            float dragDxPx,
            float dragDyPx) {
        float px = clampF(curPanX, 0f, 1f);
        float py = clampF(curPanY, 0f, 1f);
        float slackX = Math.max(0f, imgW - boxW);
        float slackY = Math.max(0f, imgH - boxH);
        if (slackX > 0.5f) {
            px = clampF(px + (dragDxPx / slackX), 0f, 1f);
        }
        if (slackY > 0.5f) {
            py = clampF(py + (dragDyPx / slackY), 0f, 1f);
        }
        return new float[]{px, py};
    }

    /** Resizes the keyboard crop frame by dragging any of its 4 corner L-handles while anchoring the opposite corner. */
    public static float[] applyKeyboardFrameCornerDragPure(
            float imgW,
            float imgH,
            float targetAspect,
            float curPanX,
            float curPanY,
            float curZoom,
            int cornerSignX,
            int cornerSignY,
            float dragDxPx,
            float dragDyPx) {
        float iw = Math.max(8f, imgW);
        float ih = Math.max(8f, imgH);
        float aspect = Math.max(0.25f, targetAspect);
        float px = clampF(curPanX, 0f, 1f);
        float py = clampF(curPanY, 0f, 1f);
        float zm = clampF(curZoom, 1.0f, 3.0f);

        float maxBoxW;
        float maxBoxH;
        if ((iw / ih) >= aspect) {
            maxBoxH = ih;
            maxBoxW = maxBoxH * aspect;
        } else {
            maxBoxW = iw;
            maxBoxH = maxBoxW / aspect;
        }
        float minBoxH = maxBoxH / 3.0f;
        float boxW = maxBoxW / zm;
        float boxH = maxBoxH / zm;
        float boxL = (iw - boxW) * px;
        float boxT = (ih - boxH) * py;

        int sx = cornerSignX >= 0 ? 1 : -1;
        int sy = cornerSignY >= 0 ? 1 : -1;
        float anchorX = (sx > 0) ? boxL : (boxL + boxW);
        float anchorY = (sy > 0) ? boxT : (boxT + boxH);

        float deltaH = (sx * dragDxPx * aspect + sy * dragDyPx) / (aspect * aspect + 1f);
        float newBoxH = clampF(boxH + deltaH, minBoxH, maxBoxH);
        float newBoxW = newBoxH * aspect;

        float newL = (sx > 0) ? anchorX : (anchorX - newBoxW);
        float newT = (sy > 0) ? anchorY : (anchorY - newBoxH);
        newL = clampF(newL, 0f, Math.max(0f, iw - newBoxW));
        newT = clampF(newT, 0f, Math.max(0f, ih - newBoxH));

        float newZoom = clampF(maxBoxH / Math.max(1f, newBoxH), 1.0f, 3.0f);
        float slackX = Math.max(0f, iw - newBoxW);
        float slackY = Math.max(0f, ih - newBoxH);
        float newPanX = slackX > 0.5f ? clampF(newL / slackX, 0f, 1f) : 0.5f;
        float newPanY = slackY > 0.5f ? clampF(newT / slackY, 0f, 1f) : 0.5f;
        return new float[]{newPanX, newPanY, newZoom};
    }

    public static int zoomToFrameSizePctPure(float zoom) {
        return clamp(Math.round(100f / clampF(zoom, 1.0f, 3.0f)), 33, 100);
    }

    public static float frameSizePctToZoomPure(int sizePct) {
        return clampF(100f / clamp(sizePct, 33, 100), 1.0f, 3.0f);
    }

    public static String upsertPhotoCropEntryPure(
            String rawMap, String photoId, float panX, float panY, float zoom) {
        if (photoId == null || photoId.isEmpty()) return rawMap != null ? rawMap : "";
        StringBuilder sb = new StringBuilder();
        String formatted = String.format(
                Locale.US, "%s=%.4f,%.4f,%.3f",
                photoId, clampF(panX, 0f, 1f), clampF(panY, 0f, 1f), clampF(zoom, 1f, 3f));
        sb.append(formatted);
        if (rawMap != null && !rawMap.isEmpty()) {
            String[] entries = rawMap.split(";");
            int kept = 0;
            for (int i = 0; i < entries.length && kept < 20; i++) {
                String e = entries[i].trim();
                if (e.isEmpty() || e.startsWith(photoId + "=")) continue;
                sb.append(';').append(e);
                kept++;
            }
        }
        return sb.toString();
    }

    public static float[] lookupPhotoCropParamsPure(String rawMap, String photoId) {
        float[] def = new float[]{0.5f, 0.5f, 1.0f};
        if (rawMap == null || rawMap.isEmpty() || photoId == null || photoId.isEmpty()) return def;
        String prefix = photoId + "=";
        String[] entries = rawMap.split(";");
        for (int i = 0; i < entries.length; i++) {
            String e = entries[i].trim();
            if (e.startsWith(prefix)) {
                String[] nums = e.substring(prefix.length()).split(",");
                if (nums.length >= 3) {
                    try {
                        float px = clampF(Float.parseFloat(nums[0]), 0f, 1f);
                        float py = clampF(Float.parseFloat(nums[1]), 0f, 1f);
                        float zm = clampF(Float.parseFloat(nums[2]), 1f, 3f);
                        return new float[]{px, py, zm};
                    } catch (NumberFormatException ignore) {}
                }
            }
        }
        return def;
    }

    public static boolean resolveEffectiveDarkTonePure(
            String toneMode, float photoLuminance, int dimPct, boolean sysDark) {
        String norm = normalizeToneMode(toneMode);
        if ("dark".equals(norm)) return true;
        if ("light".equals(norm)) return false;
        float luma = clampF(photoLuminance, 0f, 1f);
        float dimFrac = clamp(dimPct, 0, 75) / 100f;
        float effectiveLuma = luma * (1f - dimFrac * 0.92f);
        if (Float.isNaN(effectiveLuma)) return sysDark;
        return effectiveLuma < 0.36f;
    }

    public static int blendRgbPure(int baseRgb, int overlayRgb, float overlayAlpha) {
        float a = clampF(overlayAlpha, 0f, 1f);
        float inv = 1f - a;
        int r = Math.round(((baseRgb >>> 16) & 0xFF) * inv + ((overlayRgb >>> 16) & 0xFF) * a);
        int g = Math.round(((baseRgb >>> 8) & 0xFF) * inv + ((overlayRgb >>> 8) & 0xFF) * a);
        int b = Math.round((baseRgb & 0xFF) * inv + (overlayRgb & 0xFF) * a);
        return 0xFF000000 | (clamp(r, 0, 255) << 16) | (clamp(g, 0, 255) << 8) | clamp(b, 0, 255);
    }

    private static int withAlpha(int rgb, int alpha) {
        return (clamp(alpha, 0, 255) << 24) | (rgb & 0x00FFFFFF);
    }

    public static ResolvedMineStyle resolveMineStylePure(
            String toneMode,
            float photoLuminance,
            int avgPhotoRgb,
            int dimPct,
            int keyAlphaPct,
            String keyStyle,
            boolean keyBorder,
            int cornerRadiusDp,
            boolean charHalo,
            int preferredAccentRgb,
            boolean sysDark) {
        int clampedDim = clamp(dimPct, 0, 75);
        int clampedKeyAlpha = clamp(keyAlphaPct, 0, 100);
        int clampedRadius = clamp(cornerRadiusDp, 4, 22);
        String normKeyStyle = normalizeKeyStyle(keyStyle);
        boolean raised = KEY_STYLE_RAISED.equals(normKeyStyle);
        boolean darkTone = resolveEffectiveDarkTonePure(toneMode, photoLuminance, clampedDim, sysDark);

        int scrimBaseRgb = darkTone ? 0xFF0A0D14 : 0xFFF4F6FB;
        int scrimAlpha = Math.round(clampedDim * 2.55f);
        int scrimColor = withAlpha(scrimBaseRgb, scrimAlpha);

        int cleanPhotoRgb = (avgPhotoRgb != 0) ? (avgPhotoRgb | 0xFF000000) : (darkTone ? 0xFF1A2236 : 0xFFE5ECF6);
        int compositedBackdrop = blendRgbPure(cleanPhotoRgb, scrimBaseRgb, scrimAlpha / 255f);

        int keyBaseRgb = darkTone ? 0xFF171B26 : 0xFFFFFFFF;
        int specialBaseRgb = darkTone ? 0xFF232938 : 0xFFE9EEF6;
        int keyAlpha255 = Math.round(clampedKeyAlpha * 2.55f);
        int compositedKeyBg = blendRgbPure(compositedBackdrop, keyBaseRgb, keyAlpha255 / 255f);

        int primaryInk = darkTone ? 0xFFFFFFFF : 0xFF10131A;
        if (clampedKeyAlpha >= 45 && BramsThemes.contrastRatio(primaryInk, compositedKeyBg) < 4.5f) {
            while (keyAlpha255 < 235 && BramsThemes.contrastRatio(primaryInk, compositedKeyBg) < 4.5f) {
                keyAlpha255 = Math.min(240, keyAlpha255 + 16);
                compositedKeyBg = blendRgbPure(compositedBackdrop, keyBaseRgb, keyAlpha255 / 255f);
            }
            if (BramsThemes.contrastRatio(primaryInk, compositedKeyBg) < 4.5f) {
                primaryInk = BramsThemes.contrastRatio(0xFFFFFFFF, compositedKeyBg)
                                >= BramsThemes.contrastRatio(0xFF0E1015, compositedKeyBg)
                        ? 0xFFFFFFFF
                        : 0xFF0E1015;
            }
        }

        boolean primaryIsLight = BramsThemes.relativeLuminance(primaryInk) > 0.45f;
        int secondaryInk = primaryIsLight ? 0xE0E6ECF8 : 0xD8262C3A;
        int iconCol = primaryInk;

        int specAlpha255 = clampedKeyAlpha == 0 ? 0 : Math.min(255, Math.round(keyAlpha255 * 1.06f));
        int keyFill = withAlpha(keyBaseRgb, keyAlpha255);
        int specialFill = withAlpha(specialBaseRgb, specAlpha255);

        int accentRgb = (preferredAccentRgb & 0x00FFFFFF) != 0
                ? (preferredAccentRgb | 0xFF000000)
                : (darkTone ? 0xFF0A84FF : 0xFF007AFF);
        int accentAlpha255 = Math.max(keyAlpha255, 196);
        int accentFill = withAlpha(accentRgb, accentAlpha255);
        int accentCompRgb = blendRgbPure(compositedBackdrop, accentRgb, accentAlpha255 / 255f);
        int accentInk = BramsThemes.contrastRatio(0xFFFFFFFF, accentCompRgb) >= 4.2f ? 0xFFFFFFFF : 0xFF10131A;

        int pressBaseRgb = darkTone
                ? blendRgbPure(0xFF2D3548, accentRgb, 0.35f)
                : blendRgbPure(0xFFDCE4F2, accentRgb, 0.25f);
        int pressedFill = withAlpha(pressBaseRgb, Math.max(keyAlpha255, 175));

        int borderCol;
        if (keyBorder) {
            int bAlpha = clampedKeyAlpha == 0 ? 118 : (darkTone ? 72 : 64);
            borderCol = withAlpha(darkTone ? 0xFFFFFFFF : 0xFF1A2233, bAlpha);
        } else {
            borderCol = 0;
        }

        float skirtDp = raised ? 2.25f : 0f;
        int skirtAlpha = raised ? Math.max(105, Math.min(235, keyAlpha255 + 55)) : 0;
        int skirtRgb = darkTone ? 0xFF05070C : blendRgbPure(compositedBackdrop, 0xFF7B869B, 0.72f);
        int skirtCol = raised ? withAlpha(skirtRgb, skirtAlpha) : 0;
        int topHiAlpha = raised ? (darkTone ? Math.max(46, keyAlpha255 / 3) : Math.max(90, (keyAlpha255 * 2) / 3)) : 0;
        int topHiCol = raised ? withAlpha(0xFFFFFFFF, topHiAlpha) : 0;

        boolean needHalo = charHalo || clampedKeyAlpha < 55;
        float haloRadiusDp = 0f;
        float haloDyDp = 0f;
        int haloCol = 0;
        if (needHalo) {
            boolean transparentCaps = clampedKeyAlpha < 55;
            haloRadiusDp = transparentCaps ? 3.4f : 2.2f;
            haloDyDp = transparentCaps ? 0.85f : 0.65f;
            int hAlpha = transparentCaps ? 238 : 196;
            haloCol = primaryIsLight ? withAlpha(0xFF06080E, hAlpha) : withAlpha(0xFFFFFFFF, hAlpha);
        }

        int navCol = blendRgbPure(compositedBackdrop, darkTone ? 0xFF0A0D14 : 0xFFEEF2F8, 0.30f);

        return new ResolvedMineStyle(
                darkTone,
                normKeyStyle,
                keyBorder,
                clampedRadius,
                clampedKeyAlpha,
                clampedDim,
                charHalo,
                scrimColor,
                compositedBackdrop,
                compositedKeyBg,
                keyFill,
                specialFill,
                pressedFill,
                accentFill,
                borderCol,
                skirtCol,
                topHiCol,
                topHiAlpha,
                skirtDp,
                primaryInk,
                secondaryInk,
                accentInk,
                iconCol,
                haloCol,
                haloRadiusDp,
                haloDyDp,
                navCol,
                accentRgb);
    }

    // =========================================================================
    // 2. PREFERENCES, CROP PERSISTENCE & PHOTO IMPORT / STORAGE
    // =========================================================================

    private static Context storageContext(Context ctx) {
        if (ctx == null) return null;
        Context app = ctx.getApplicationContext() != null ? ctx.getApplicationContext() : ctx;
        if (Build.VERSION.SDK_INT >= 24) {
            try {
                if (!app.isDeviceProtectedStorage()) {
                    Context dp = app.createDeviceProtectedStorageContext();
                    if (dp != null) return dp;
                }
            } catch (Throwable ignore) {}
        }
        return app;
    }

    public static File resolveWallpaperDir(Context ctx) {
        Context sc = storageContext(ctx);
        if (sc == null) return null;
        File dir = new File(sc.getFilesDir(), "mine_wallpapers");
        if (!dir.exists()) {
            dir.mkdirs();
        }
        return dir;
    }

    public static String getWallpaperId(Context ctx) {
        SharedPreferences sp = BramsPrefs.get(ctx);
        String id = sp != null ? sp.getString(PREF_MINE_WALLPAPER_ID, PRESET_IDS[0]) : PRESET_IDS[0];
        if (id == null || id.trim().isEmpty()) return PRESET_IDS[0];
        if (id.startsWith("photo_")) {
            File f = resolvePhotoFileIfPresent(ctx, id);
            if (f == null || !f.isFile()) {
                return PRESET_IDS[0];
            }
        } else if (findPresetIndex(id) < 0) {
            return PRESET_IDS[0];
        }
        return id;
    }

    private static int findPresetIndex(String id) {
        if (id == null) return -1;
        for (int i = 0; i < PRESET_IDS.length; i++) {
            if (PRESET_IDS[i].equals(id)) return i;
        }
        return -1;
    }

    private static File resolvePhotoFileIfPresent(Context ctx, String photoId) {
        if (ctx == null || photoId == null || !photoId.startsWith("photo_") || photoId.contains("/") || photoId.contains("..")) {
            return null;
        }
        File dir = resolveWallpaperDir(ctx);
        if (dir == null) return null;
        File f = new File(dir, photoId);
        if (f.isFile() && f.length() > 64) return f;
        SharedPreferences sp = BramsPrefs.get(ctx);
        String b64 = sp != null ? sp.getString(PREF_MINE_PHOTO_B64, "") : "";
        String savedId = sp != null ? sp.getString(PREF_MINE_WALLPAPER_ID, "") : "";
        if (photoId.equals(savedId) && b64 != null && b64.length() > 64) {
            try {
                byte[] bytes = Base64.decode(b64, Base64.DEFAULT);
                if (bytes != null && bytes.length > 64) {
                    FileOutputStream fos = new FileOutputStream(f);
                    try {
                        fos.write(bytes);
                        fos.flush();
                    } finally {
                        fos.close();
                    }
                    if (f.isFile()) return f;
                }
            } catch (Throwable ignore) {}
        }
        return null;
    }

    public static ArrayList<File> listSavedPhotos(Context ctx) {
        ArrayList<File> out = new ArrayList<File>();
        File dir = resolveWallpaperDir(ctx);
        if (dir == null || !dir.isDirectory()) return out;
        File[] files = dir.listFiles();
        if (files == null) return out;
        for (int i = 0; i < files.length; i++) {
            File f = files[i];
            if (f != null && f.isFile() && f.getName().startsWith("photo_") && f.length() > 64) {
                out.add(f);
            }
        }
        java.util.Collections.sort(out, new Comparator<File>() {
            @Override
            public int compare(File a, File b) {
                long la = a.lastModified();
                long lb = b.lastModified();
                return lb > la ? 1 : (lb < la ? -1 : b.getName().compareTo(a.getName()));
            }
        });
        return out;
    }

    /** Returns [panX (0..1), panY (0..1), zoom (1..3)] for the active photo. */
    public static float[] getActiveCropParams(Context ctx) {
        SharedPreferences sp = BramsPrefs.get(ctx);
        if (sp == null) return new float[]{0.5f, 0.5f, 1.0f};
        String wpId = getWallpaperId(ctx);
        if (wpId.startsWith("photo_")) {
            String rawMap = sp.getString(PREF_MINE_CROP_MAP, "");
            if (rawMap != null && rawMap.contains(wpId + "=")) {
                return lookupPhotoCropParamsPure(rawMap, wpId);
            }
        }
        return new float[]{
            clampF(sp.getFloat(PREF_MINE_CROP_PAN_X, 0.5f), 0f, 1f),
            clampF(sp.getFloat(PREF_MINE_CROP_PAN_Y, 0.5f), 0f, 1f),
            clampF(sp.getFloat(PREF_MINE_CROP_ZOOM, 1.0f), 1.0f, 3.0f)
        };
    }

    public static void setActiveCropParams(
            Context ctx, float panX, float panY, float zoom, boolean recomputeToneMetrics) {
        if (ctx == null) return;
        SharedPreferences sp = BramsPrefs.get(ctx);
        if (sp == null) return;
        float px = clampF(panX, 0f, 1f);
        float py = clampF(panY, 0f, 1f);
        float zm = clampF(zoom, 1.0f, 3.0f);
        String wpId = getWallpaperId(ctx);
        String nextMap = wpId.startsWith("photo_")
                ? upsertPhotoCropEntryPure(sp.getString(PREF_MINE_CROP_MAP, ""), wpId, px, py, zm)
                : sp.getString(PREF_MINE_CROP_MAP, "");
        SharedPreferences.Editor ed = sp.edit()
                .putFloat(PREF_MINE_CROP_PAN_X, px)
                .putFloat(PREF_MINE_CROP_PAN_Y, py)
                .putFloat(PREF_MINE_CROP_ZOOM, zm)
                .putString(PREF_MINE_CROP_MAP, nextMap);

        if (recomputeToneMetrics && wpId.startsWith("photo_")) {
            Bitmap raw = loadRawPhotoLocked(ctx, wpId);
            if (raw != null && !raw.isRecycled()) {
                int[] crop = computeCustomCropRectPure(raw.getWidth(), raw.getHeight(), 1080, 760, px, py, zm);
                int[] metrics = analyzeBitmapMetricsInRect(raw, crop[0], crop[1], crop[2], crop[3]);
                ed.putFloat(PREF_MINE_PHOTO_LUMA, Float.intBitsToFloat(metrics[0]));
                ed.putInt(PREF_MINE_PHOTO_AVG_RGB, metrics[1]);
                ed.putInt(PREF_MINE_PHOTO_ACCENT, metrics[2]);
            }
        }
        ed.apply();
        invalidatePreparedBackdrop();
        notifyMineChanged();
        if (recomputeToneMetrics && BramsThemes.isMineEngine(ctx)) {
            BramsThemes.onMineToneChanged(ctx);
        }
    }

    public static String getKeyStyle(Context ctx) {
        SharedPreferences sp = BramsPrefs.get(ctx);
        return normalizeKeyStyle(sp != null ? sp.getString(PREF_MINE_KEY_STYLE, KEY_STYLE_RAISED) : KEY_STYLE_RAISED);
    }

    public static void setKeyStyle(Context ctx, String style) {
        SharedPreferences sp = BramsPrefs.get(ctx);
        if (sp != null) sp.edit().putString(PREF_MINE_KEY_STYLE, normalizeKeyStyle(style)).apply();
        notifyMineChanged();
    }

    public static boolean isKeyBorder(Context ctx) {
        SharedPreferences sp = BramsPrefs.get(ctx);
        return sp == null || sp.getBoolean(PREF_MINE_KEY_BORDER, true);
    }

    public static void setKeyBorder(Context ctx, boolean on) {
        SharedPreferences sp = BramsPrefs.get(ctx);
        if (sp != null) sp.edit().putBoolean(PREF_MINE_KEY_BORDER, on).apply();
        notifyMineChanged();
    }

    public static int getCornerRadiusDp(Context ctx) {
        SharedPreferences sp = BramsPrefs.get(ctx);
        return clamp(sp != null ? sp.getInt(PREF_MINE_CORNER_RADIUS, 10) : 10, 4, 22);
    }

    public static void setCornerRadiusDp(Context ctx, int dp) {
        SharedPreferences sp = BramsPrefs.get(ctx);
        if (sp != null) sp.edit().putInt(PREF_MINE_CORNER_RADIUS, clamp(dp, 4, 22)).apply();
        notifyMineChanged();
    }

    public static int getKeyAlphaPct(Context ctx) {
        SharedPreferences sp = BramsPrefs.get(ctx);
        return clamp(sp != null ? sp.getInt(PREF_MINE_KEY_ALPHA, 72) : 72, 0, 100);
    }

    public static void setKeyAlphaPct(Context ctx, int pct) {
        SharedPreferences sp = BramsPrefs.get(ctx);
        if (sp != null) sp.edit().putInt(PREF_MINE_KEY_ALPHA, clamp(pct, 0, 100)).apply();
        notifyMineChanged();
    }

    public static String getToneMode(Context ctx) {
        SharedPreferences sp = BramsPrefs.get(ctx);
        return normalizeToneMode(sp != null ? sp.getString(PREF_MINE_TONE_MODE, "auto") : "auto");
    }

    public static void setToneMode(Context ctx, String mode) {
        SharedPreferences sp = BramsPrefs.get(ctx);
        if (sp != null) sp.edit().putString(PREF_MINE_TONE_MODE, normalizeToneMode(mode)).apply();
        notifyMineChanged();
        if (ctx != null && BramsThemes.isMineEngine(ctx)) {
            BramsThemes.onMineToneChanged(ctx);
        }
    }

    public static int getDimPct(Context ctx) {
        SharedPreferences sp = BramsPrefs.get(ctx);
        return clamp(sp != null ? sp.getInt(PREF_MINE_DIM_PCT, 28) : 28, 0, 75);
    }

    public static void setDimPct(Context ctx, int pct) {
        SharedPreferences sp = BramsPrefs.get(ctx);
        if (sp != null) sp.edit().putInt(PREF_MINE_DIM_PCT, clamp(pct, 0, 75)).apply();
        invalidatePreparedBackdrop();
        notifyMineChanged();
        if (ctx != null && BramsThemes.isMineEngine(ctx)) {
            BramsThemes.onMineToneChanged(ctx);
        }
    }

    public static int getBlurPct(Context ctx) {
        SharedPreferences sp = BramsPrefs.get(ctx);
        return clamp(sp != null ? sp.getInt(PREF_MINE_BLUR_PCT, 0) : 0, 0, 100);
    }

    public static void setBlurPct(Context ctx, int pct) {
        SharedPreferences sp = BramsPrefs.get(ctx);
        if (sp != null) sp.edit().putInt(PREF_MINE_BLUR_PCT, clamp(pct, 0, 100)).apply();
        invalidatePreparedBackdrop();
        notifyMineChanged();
    }

    public static boolean isCharHalo(Context ctx) {
        SharedPreferences sp = BramsPrefs.get(ctx);
        return sp == null || sp.getBoolean(PREF_MINE_CHAR_HALO, true);
    }

    public static void setCharHalo(Context ctx, boolean on) {
        SharedPreferences sp = BramsPrefs.get(ctx);
        if (sp != null) sp.edit().putBoolean(PREF_MINE_CHAR_HALO, on).apply();
        notifyMineChanged();
    }

    public static int getAccentIdx(Context ctx) {
        SharedPreferences sp = BramsPrefs.get(ctx);
        return clamp(sp != null ? sp.getInt(PREF_MINE_ACCENT_IDX, 0) : 0, 0, ACCENT_SWATCHES.length - 1);
    }

    public static void setAccentIdx(Context ctx, int idx) {
        SharedPreferences sp = BramsPrefs.get(ctx);
        if (sp != null) sp.edit().putInt(PREF_MINE_ACCENT_IDX, clamp(idx, 0, ACCENT_SWATCHES.length - 1)).apply();
        notifyMineChanged();
    }

    public static void selectWallpaper(Context ctx, String id) {
        if (ctx == null || id == null) return;
        SharedPreferences sp = BramsPrefs.get(ctx);
        if (sp == null) return;
        SharedPreferences.Editor ed = sp.edit().putString(PREF_MINE_WALLPAPER_ID, id);
        if (id.startsWith("photo_")) {
            float[] cp = lookupPhotoCropParamsPure(sp.getString(PREF_MINE_CROP_MAP, ""), id);
            ed.putFloat(PREF_MINE_CROP_PAN_X, cp[0]);
            ed.putFloat(PREF_MINE_CROP_PAN_Y, cp[1]);
            ed.putFloat(PREF_MINE_CROP_ZOOM, cp[2]);
            File f = resolvePhotoFileIfPresent(ctx, id);
            if (f != null && f.isFile()) {
                Bitmap bmp = BitmapFactory.decodeFile(f.getAbsolutePath());
                if (bmp != null) {
                    int[] crop = computeCustomCropRectPure(bmp.getWidth(), bmp.getHeight(), 1080, 760, cp[0], cp[1], cp[2]);
                    int[] metrics = analyzeBitmapMetricsInRect(bmp, crop[0], crop[1], crop[2], crop[3]);
                    ed.putFloat(PREF_MINE_PHOTO_LUMA, Float.intBitsToFloat(metrics[0]));
                    ed.putInt(PREF_MINE_PHOTO_AVG_RGB, metrics[1]);
                    ed.putInt(PREF_MINE_PHOTO_ACCENT, metrics[2]);
                    String b64 = encodeCompactBackupB64(bmp);
                    if (!b64.isEmpty()) ed.putString(PREF_MINE_PHOTO_B64, b64);
                    synchronized (GBramsMineTheme.class) {
                        sRawPhotoCache = bmp;
                        sRawPhotoCacheId = id;
                    }
                }
            }
        }
        ed.apply();
        invalidatePreparedBackdrop();
        notifyMineChanged();
        if (BramsThemes.isMineEngine(ctx)) {
            BramsThemes.onMineToneChanged(ctx);
        }
    }

    public static boolean deleteCurrentPhoto(Context ctx) {
        if (ctx == null) return false;
        String cur = getWallpaperId(ctx);
        if (!cur.startsWith("photo_")) return false;
        File dir = resolveWallpaperDir(ctx);
        if (dir != null) {
            new File(dir, cur).delete();
        }
        SharedPreferences sp = BramsPrefs.get(ctx);
        ArrayList<File> rem = listSavedPhotos(ctx);
        String nextId = !rem.isEmpty() ? rem.get(0).getName() : PRESET_IDS[0];
        if (sp != null && nextId.startsWith("preset_")) {
            sp.edit().remove(PREF_MINE_PHOTO_B64).apply();
        }
        synchronized (GBramsMineTheme.class) {
            if (cur.equals(sRawPhotoCacheId)) {
                sRawPhotoCache = null;
                sRawPhotoCacheId = "";
            }
        }
        selectWallpaper(ctx, nextId);
        return true;
    }

    public static ResolvedMineStyle resolveActiveStyle(Context ctx) {
        SharedPreferences sp = BramsPrefs.get(ctx);
        String wpId = getWallpaperId(ctx);
        float luma;
        int avgRgb;
        int autoAccent;
        int pIdx = findPresetIndex(wpId);
        if (pIdx >= 0) {
            int[] grad = PRESET_GRADIENTS[pIdx];
            avgRgb = blendRgbPure(grad[0], grad[2], 0.5f);
            luma = BramsThemes.relativeLuminance(avgRgb);
            autoAccent = grad[3];
        } else {
            avgRgb = sp != null ? sp.getInt(PREF_MINE_PHOTO_AVG_RGB, 0xFF1F2738) : 0xFF1F2738;
            luma = sp != null ? sp.getFloat(PREF_MINE_PHOTO_LUMA, BramsThemes.relativeLuminance(avgRgb)) : 0.12f;
            autoAccent = sp != null ? sp.getInt(PREF_MINE_PHOTO_ACCENT, 0xFF0A84FF) : 0xFF0A84FF;
        }
        int accIdx = getAccentIdx(ctx);
        int chosenAccent = (accIdx > 0 && accIdx < ACCENT_SWATCHES.length) ? ACCENT_SWATCHES[accIdx] : autoAccent;
        boolean sysDark = BramsThemes.isSystemDarkLive(ctx);
        return resolveMineStylePure(
                getToneMode(ctx),
                luma,
                avgRgb,
                getDimPct(ctx),
                getKeyAlphaPct(ctx),
                getKeyStyle(ctx),
                isKeyBorder(ctx),
                getCornerRadiusDp(ctx),
                isCharHalo(ctx),
                chosenAccent,
                sysDark);
    }

    public static boolean isEffectiveDark(Context ctx) {
        return resolveActiveStyle(ctx).darkTone;
    }

    public static String summaryText(Context ctx) {
        String wpId = getWallpaperId(ctx);
        int pIdx = findPresetIndex(wpId);
        String wpName = pIdx >= 0 ? PRESET_NAMES_VI[pIdx] : "Ảnh cá nhân";
        String ks = KEY_STYLE_LABELS_VI[keyStyleIndex(getKeyStyle(ctx))];
        return wpName + " · " + ks;
    }

    public static void notifyMineChanged() {
        sStyleGen++;
        View liveIv = BramsHook.getLastInputView();
        if (liveIv != null) {
            Context ctx = liveIv.getContext();
            if (BramsThemes.isMineEngine(ctx)) {
                restyleLiveInputView(liveIv);
                liveIv.invalidate();
            }
        }
        GBramsSuggestionBar.onThemeOrConfigChanged();
    }

    public static synchronized void invalidatePreparedBackdrop() {
        sPreparedBackdrop = null;
        sPreparedBackdropKey = "";
    }

    public static synchronized void releaseTransientBitmaps() {
        sPreparedBackdrop = null;
        sPreparedBackdropKey = "";
        sRawPhotoCache = null;
        sRawPhotoCacheId = "";
    }

    /** Imports a user-picked photo URI safely with bounds-first downsampling + EXIF rotation (keeps full uncropped image for interactive panning!). */
    public static boolean importPhotoFromUri(Context ctx, Uri uri) {
        if (ctx == null || uri == null) return false;
        InputStream boundsIn = null;
        InputStream exifIn = null;
        InputStream decodeIn = null;
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            boundsIn = ctx.getContentResolver().openInputStream(uri);
            if (boundsIn == null) return false;
            BitmapFactory.decodeStream(boundsIn, null, bounds);
            boundsIn.close();
            boundsIn = null;
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return false;

            int rotationDeg = 0;
            if (Build.VERSION.SDK_INT >= 24) {
                try {
                    exifIn = ctx.getContentResolver().openInputStream(uri);
                    if (exifIn != null) {
                        ExifInterface exif = new ExifInterface(exifIn);
                        int ori = exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
                        if (ori == ExifInterface.ORIENTATION_ROTATE_90) rotationDeg = 90;
                        else if (ori == ExifInterface.ORIENTATION_ROTATE_180) rotationDeg = 180;
                        else if (ori == ExifInterface.ORIENTATION_ROTATE_270) rotationDeg = 270;
                    }
                } catch (Throwable ignore) {
                } finally {
                    if (exifIn != null) {
                        try { exifIn.close(); } catch (Throwable ignore) {}
                        exifIn = null;
                    }
                }
            }

            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = computeInSampleSizePure(bounds.outWidth, bounds.outHeight, MAX_DECODE_PX);
            opts.inPreferredConfig = Bitmap.Config.ARGB_8888;
            decodeIn = ctx.getContentResolver().openInputStream(uri);
            if (decodeIn == null) return false;
            Bitmap raw = BitmapFactory.decodeStream(decodeIn, null, opts);
            decodeIn.close();
            decodeIn = null;
            if (raw == null || raw.getWidth() <= 0 || raw.getHeight() <= 0) return false;

            Bitmap normalized = normalizePhotoOrientationAndSize(raw, rotationDeg, MAX_DECODE_PX);
            if (normalized != raw) {
                raw.recycle();
            }

            File dir = resolveWallpaperDir(ctx);
            if (dir == null) return false;
            String fileName = "photo_" + System.currentTimeMillis() + ".jpg";
            File outFile = new File(dir, fileName);
            FileOutputStream fos = new FileOutputStream(outFile);
            try {
                normalized.compress(Bitmap.CompressFormat.JPEG, 88, fos);
                fos.flush();
            } finally {
                fos.close();
            }

            int[] initCrop = computeCustomCropRectPure(
                    normalized.getWidth(), normalized.getHeight(), 1080, 760, 0.5f, 0.5f, 1.0f);
            int[] metrics = analyzeBitmapMetricsInRect(
                    normalized, initCrop[0], initCrop[1], initCrop[2], initCrop[3]);
            String b64 = encodeCompactBackupB64(normalized);
            SharedPreferences sp = BramsPrefs.get(ctx);
            if (sp != null) {
                String nextMap = upsertPhotoCropEntryPure(
                        sp.getString(PREF_MINE_CROP_MAP, ""), fileName, 0.5f, 0.5f, 1.0f);
                SharedPreferences.Editor ed = sp.edit()
                        .putString(PREF_MINE_WALLPAPER_ID, fileName)
                        .putFloat(PREF_MINE_CROP_PAN_X, 0.5f)
                        .putFloat(PREF_MINE_CROP_PAN_Y, 0.5f)
                        .putFloat(PREF_MINE_CROP_ZOOM, 1.0f)
                        .putString(PREF_MINE_CROP_MAP, nextMap)
                        .putFloat(PREF_MINE_PHOTO_LUMA, Float.intBitsToFloat(metrics[0]))
                        .putInt(PREF_MINE_PHOTO_AVG_RGB, metrics[1])
                        .putInt(PREF_MINE_PHOTO_ACCENT, metrics[2]);
                if (!b64.isEmpty()) {
                    ed.putString(PREF_MINE_PHOTO_B64, b64);
                }
                ed.apply();
            }

            synchronized (GBramsMineTheme.class) {
                sRawPhotoCache = normalized;
                sRawPhotoCacheId = fileName;
                sPreparedBackdrop = null;
                sPreparedBackdropKey = "";
            }
            pruneOldPhotos(ctx);
            if (!BramsThemes.isMineEngine(ctx)) {
                BramsThemes.setAppearanceEngine(ctx, ENGINE_ID);
            } else {
                notifyMineChanged();
                BramsThemes.onMineToneChanged(ctx);
            }
            return true;
        } catch (Throwable t) {
            return false;
        } finally {
            if (boundsIn != null) try { boundsIn.close(); } catch (Throwable ignore) {}
            if (exifIn != null) try { exifIn.close(); } catch (Throwable ignore) {}
            if (decodeIn != null) try { decodeIn.close(); } catch (Throwable ignore) {}
        }
    }

    private static void pruneOldPhotos(Context ctx) {
        ArrayList<File> list = listSavedPhotos(ctx);
        String activeId = getWallpaperId(ctx);
        for (int i = MAX_SAVED_PHOTOS; i < list.size(); i++) {
            File f = list.get(i);
            if (f != null && !f.getName().equals(activeId)) {
                f.delete();
            }
        }
    }

    private static Bitmap normalizePhotoOrientationAndSize(Bitmap src, int rotationDeg, int maxDim) {
        int w = src.getWidth();
        int h = src.getHeight();
        int rotW = (rotationDeg == 90 || rotationDeg == 270) ? h : w;
        int rotH = (rotationDeg == 90 || rotationDeg == 270) ? w : h;
        float scale = 1f;
        if (rotW > maxDim || rotH > maxDim) {
            scale = Math.min((float) maxDim / rotW, (float) maxDim / rotH);
        }
        if (rotationDeg == 0 && scale >= 0.999f) {
            return src;
        }
        Matrix m = new Matrix();
        if (rotationDeg != 0) {
            m.postRotate(rotationDeg);
        }
        if (scale < 0.999f) {
            m.postScale(scale, scale);
        }
        Bitmap out = Bitmap.createBitmap(src, 0, 0, w, h, m, true);
        return out != null ? out : src;
    }

    private static String encodeCompactBackupB64(Bitmap src) {
        try {
            int w = src.getWidth();
            int h = src.getHeight();
            int maxThumb = 540;
            Bitmap thumb = src;
            if (w > maxThumb || h > maxThumb) {
                float sc = Math.min((float) maxThumb / w, (float) maxThumb / h);
                thumb = Bitmap.createScaledBitmap(
                        src, Math.max(1, Math.round(w * sc)), Math.max(1, Math.round(h * sc)), true);
            }
            ByteArrayOutputStream bos = new ByteArrayOutputStream(48 * 1024);
            thumb.compress(Bitmap.CompressFormat.JPEG, 74, bos);
            if (thumb != src) {
                thumb.recycle();
            }
            byte[] arr = bos.toByteArray();
            if (arr.length > 160 * 1024) {
                return "";
            }
            return Base64.encodeToString(arr, Base64.NO_WRAP);
        } catch (Throwable t) {
            return "";
        }
    }

    /** Analyzes average luminance, average RGB, and vibrant accent specifically inside [l..r, t..b]. */
    private static int[] analyzeBitmapMetricsInRect(Bitmap bmp, int l, int t, int r, int b) {
        int bw = bmp.getWidth();
        int bh = bmp.getHeight();
        int left = clamp(l, 0, bw - 1);
        int top = clamp(t, 0, bh - 1);
        int right = clamp(r, left + 1, bw);
        int bottom = clamp(b, top + 1, bh);
        int rw = Math.max(1, right - left);
        int rh = Math.max(1, bottom - top);

        long sumR = 0, sumG = 0, sumB = 0;
        float sumLuma = 0f;
        int count = 0;
        float bestSatScore = -1f;
        int bestAccent = 0xFF0A84FF;
        float[] hsv = new float[3];
        int stepX = Math.max(1, rw / 24);
        int stepY = Math.max(1, rh / 24);
        for (int y = top; y < bottom; y += stepY) {
            for (int x = left; x < right; x += stepX) {
                int px = bmp.getPixel(x, y) | 0xFF000000;
                int cr = (px >>> 16) & 0xFF;
                int cg = (px >>> 8) & 0xFF;
                int cb = px & 0xFF;
                sumR += cr;
                sumG += cg;
                sumB += cb;
                sumLuma += BramsThemes.relativeLuminance(px);
                count++;
                Color.RGBToHSV(cr, cg, cb, hsv);
                float sat = hsv[1];
                float val = hsv[2];
                if (sat > 0.28f && val > 0.30f && val < 0.96f) {
                    float score = sat * (0.5f + 0.5f * val);
                    if (score > bestSatScore) {
                        bestSatScore = score;
                        hsv[1] = Math.min(0.88f, Math.max(0.55f, sat));
                        hsv[2] = Math.min(0.92f, Math.max(0.62f, val));
                        bestAccent = Color.HSVToColor(hsv);
                    }
                }
            }
        }
        if (count <= 0) {
            return new int[]{Float.floatToIntBits(0.15f), 0xFF1C2230, 0xFF0A84FF};
        }
        int avgRgb = 0xFF000000
                | ((int) (sumR / count) << 16)
                | ((int) (sumG / count) << 8)
                | (int) (sumB / count);
        float avgLuma = sumLuma / count;
        return new int[]{Float.floatToIntBits(avgLuma), avgRgb, bestAccent | 0xFF000000};
    }

    public static synchronized Bitmap loadRawPhotoLocked(Context ctx, String wpId) {
        if (wpId == null || !wpId.startsWith("photo_")) return null;
        if (sRawPhotoCache != null && !sRawPhotoCache.isRecycled() && wpId.equals(sRawPhotoCacheId)) {
            return sRawPhotoCache;
        }
        File f = resolvePhotoFileIfPresent(ctx, wpId);
        if (f == null || !f.isFile()) return null;
        try {
            Bitmap decoded = BitmapFactory.decodeFile(f.getAbsolutePath());
            if (decoded != null) {
                sRawPhotoCache = decoded;
                sRawPhotoCacheId = wpId;
                return decoded;
            }
        } catch (Throwable ignore) {}
        return null;
    }

    private static synchronized Bitmap getOrBuildPreparedBackdrop(
            Context ctx, int width, int height, ResolvedMineStyle st) {
        if (width <= 4 || height <= 4) return null;
        String wpId = getWallpaperId(ctx);
        int blurPct = getBlurPct(ctx);
        float[] cp = getActiveCropParams(ctx);
        int pxKey = Math.round(cp[0] * 1000f);
        int pyKey = Math.round(cp[1] * 1000f);
        int zmKey = Math.round(cp[2] * 100f);
        String key = wpId + "|" + width + "x" + height + "|b" + blurPct + "|d" + st.dimPct
                + "|t" + (st.darkTone ? 1 : 0) + "|c" + pxKey + "_" + pyKey + "_" + zmKey;
        if (sPreparedBackdrop != null && !sPreparedBackdrop.isRecycled() && key.equals(sPreparedBackdropKey)) {
            return sPreparedBackdrop;
        }
        Bitmap out = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);

        Bitmap rawPhoto = loadRawPhotoLocked(ctx, wpId);
        if (rawPhoto != null && !rawPhoto.isRecycled()) {
            int[] crop = computeCustomCropRectPure(
                    rawPhoto.getWidth(), rawPhoto.getHeight(), width, height, cp[0], cp[1], cp[2]);
            Rect srcR = new Rect(crop[0], crop[1], crop[2], crop[3]);
            Rect dstR = new Rect(0, 0, width, height);
            if (blurPct > 0) {
                float downFactor = 2.0f + (blurPct / 100f) * 4.5f;
                int bw = Math.max(16, Math.round(width / downFactor));
                int bh = Math.max(12, Math.round(height / downFactor));
                Bitmap small = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888);
                Canvas sc = new Canvas(small);
                sc.drawBitmap(rawPhoto, srcR, new Rect(0, 0, bw, bh), p);
                int radius = Math.max(1, Math.round(1f + (blurPct / 100f) * 8f));
                boxBlurInPlace(small, radius);
                c.drawBitmap(small, new Rect(0, 0, bw, bh), dstR, p);
                small.recycle();
            } else {
                c.drawBitmap(rawPhoto, srcR, dstR, p);
            }
        } else {
            int pIdx = findPresetIndex(wpId);
            if (pIdx < 0) pIdx = 0;
            int[] grad = PRESET_GRADIENTS[pIdx];
            LinearGradient lg = new LinearGradient(
                    0f, 0f, width * 0.85f, height,
                    new int[]{grad[0], grad[1], grad[2]},
                    new float[]{0f, 0.52f, 1f},
                    Shader.TileMode.CLAMP);
            p.setShader(lg);
            c.drawRect(0f, 0f, width, height, p);
            p.setShader(null);
        }

        if ((st.scrimColor >>> 24) > 0) {
            p.setColor(st.scrimColor);
            c.drawRect(0f, 0f, width, height, p);
        }

        sPreparedBackdrop = out;
        sPreparedBackdropKey = key;
        return out;
    }

    private static void boxBlurInPlace(Bitmap bmp, int radius) {
        int w = bmp.getWidth();
        int h = bmp.getHeight();
        if (w <= 2 || h <= 2 || radius <= 0) return;
        int r = Math.min(radius, Math.min(w, h) / 2);
        if (r <= 0) return;
        int[] px = new int[w * h];
        int[] tmp = new int[w * h];
        bmp.getPixels(px, 0, w, 0, 0, w, h);
        int div = 2 * r + 1;

        for (int pass = 0; pass < 2; pass++) {
            for (int y = 0; y < h; y++) {
                int row = y * w;
                int sr = 0, sg = 0, sb = 0;
                for (int i = -r; i <= r; i++) {
                    int c = px[row + clamp(i, 0, w - 1)];
                    sr += (c >>> 16) & 0xFF;
                    sg += (c >>> 8) & 0xFF;
                    sb += c & 0xFF;
                }
                for (int x = 0; x < w; x++) {
                    tmp[row + x] = 0xFF000000 | ((sr / div) << 16) | ((sg / div) << 8) | (sb / div);
                    int outC = px[row + clamp(x - r, 0, w - 1)];
                    int inC = px[row + clamp(x + r + 1, 0, w - 1)];
                    sr += ((inC >>> 16) & 0xFF) - ((outC >>> 16) & 0xFF);
                    sg += ((inC >>> 8) & 0xFF) - ((outC >>> 8) & 0xFF);
                    sb += (inC & 0xFF) - (outC & 0xFF);
                }
            }
            for (int x = 0; x < w; x++) {
                int sr = 0, sg = 0, sb = 0;
                for (int i = -r; i <= r; i++) {
                    int c = tmp[clamp(i, 0, h - 1) * w + x];
                    sr += (c >>> 16) & 0xFF;
                    sg += (c >>> 8) & 0xFF;
                    sb += c & 0xFF;
                }
                for (int y = 0; y < h; y++) {
                    px[y * w + x] = 0xFF000000 | ((sr / div) << 16) | ((sg / div) << 8) | (sb / div);
                    int outC = tmp[clamp(y - r, 0, h - 1) * w + x];
                    int inC = tmp[clamp(y + r + 1, 0, h - 1) * w + x];
                    sr += ((inC >>> 16) & 0xFF) - ((outC >>> 16) & 0xFF);
                    sg += ((inC >>> 8) & 0xFF) - ((outC >>> 8) & 0xFF);
                    sb += (inC & 0xFF) - (outC & 0xFF);
                }
            }
        }
        bmp.setPixels(px, 0, w, 0, 0, w, h);
    }

    // =========================================================================
    // 3. LIVE KEYBOARD RENDERING (STRICTLY CLIPPED TO CHASSIS!) & LOSSLESS RESTORE
    // =========================================================================

    public static void onTouchDown(View inputView, int pointerId, View key) {
        if (pointerId >= 0 && pointerId < sPressedKeys.length) {
            sPressedKeys[pointerId] = key;
            if (inputView != null) inputView.invalidate();
        }
    }

    public static void onTouchMove(View inputView, int pointerId, float x, float y) {
        if (pointerId < 0 || pointerId >= sPressedKeys.length || inputView == null) return;
        View hit = BramsPrefs.findSoftKeyAt(inputView, x, y, sPressedKeys[pointerId]);
        if (hit != sPressedKeys[pointerId]) {
            sPressedKeys[pointerId] = hit;
            inputView.invalidate();
        }
    }

    public static void onTouchUp(View inputView, int pointerId) {
        if (pointerId >= 0 && pointerId < sPressedKeys.length) {
            if (sPressedKeys[pointerId] != null) {
                sPressedKeys[pointerId] = null;
                if (inputView != null) inputView.invalidate();
            }
        }
    }

    public static void onTouchCancelAll(View inputView) {
        boolean any = false;
        for (int i = 0; i < sPressedKeys.length; i++) {
            if (sPressedKeys[i] != null) {
                sPressedKeys[i] = null;
                any = true;
            }
        }
        if (any && inputView != null) {
            inputView.invalidate();
        }
    }

    private static boolean isKeyCurrentlyPressed(View skv) {
        if (skv == null) return false;
        if (skv.isPressed()) return true;
        for (int i = 0; i < sPressedKeys.length; i++) {
            if (sPressedKeys[i] == skv) return true;
        }
        return false;
    }

    private static void saveAndClearContainerBg(View v) {
        if (v == null || GBramsRamblerWave.isWave(v.getBackground())
                || GBramsWritingTools.isCard(v.getBackground())) return;
        if (v.getTag(TAG_MINE_CONTAINER_BG) == null) {
            Drawable bg = v.getBackground();
            v.setTag(TAG_MINE_CONTAINER_BG,
                    bg != null && !LiquidBridge.isLiquidOwnedDrawable(bg) ? bg : NULL_SENTINEL);
            v.setTag(TAG_MINE_MUTATED, Boolean.TRUE);
        }
        if (v.getBackground() != null) {
            v.setBackground(null);
        }
        if (Build.VERSION.SDK_INT >= 23) {
            if (v.getTag(TAG_MINE_CONTAINER_FG) == null && v.getForeground() != null) {
                v.setTag(TAG_MINE_CONTAINER_FG, v.getForeground());
                v.setTag(TAG_MINE_MUTATED, Boolean.TRUE);
            }
            if (v.getForeground() != null) {
                v.setForeground(null);
            }
        }
    }

    /**
     * Strips opaque Silk/Material3 container surfaces inside InputView down to the holder roots so the photo
     * inside the keyboard chassis is never covered by an opaque wrapper ViewGroup, while keeping InputView's
     * upper region (above keyboard) 100% transparent and preserving cards inside Emoji/Clipboard/Translate panels.
     */
    private static void stripMineContainers(ViewGroup root, ViewGroup cur, boolean utilityBodyActive, int depth) {
        if (cur == null || depth > 10) return;
        if (cur == root) {
            saveAndClearContainerBg(root);
        }
        int rootW = root.getWidth();
        for (int i = 0, n = cur.getChildCount(); i < n; i++) {
            View c = cur.getChildAt(i);
            if (c == null || BramsPrefs.isSoftKeyView(c)) continue;
            if (GBramsSuggestionBar.isOwnedSuggestionBarView(c.getTag())) continue;
            if (c instanceof EditText
                    || BramsThemes.isTranslateBoxView(c.getId(), c.getTag())
                    || BramsThemes.isTranslateHeaderRoot(c.getId(), c.getTag())) {
                continue;
            }
            String cls = c.getClass().getName();
            if (cls.endsWith("CardView") || cls.contains("RecyclerView")) {
                continue;
            }
            // Inside a utility panel (Clipboard/Emoji/GIF), only clear top-level body holder + direct panel frame,
            // never inner chips/cards/buttons!
            if (utilityBodyActive && depth >= 4) {
                continue;
            }
            if (!(c instanceof TextView) && !(c instanceof ImageView)) {
                Drawable bg = c.getBackground();
                if (bg != null) {
                    if ((c instanceof ViewGroup) || (bg instanceof ColorDrawable)
                            || (rootW > 0 && c.getWidth() >= rootW * 0.65f)) {
                        saveAndClearContainerBg(c);
                    }
                } else if (Build.VERSION.SDK_INT >= 23 && c.getForeground() != null) {
                    saveAndClearContainerBg(c);
                }
            }
            if (c instanceof ViewGroup && !(c instanceof TextView)) {
                stripMineContainers(root, (ViewGroup) c, utilityBodyActive, depth + 1);
            }
        }
    }

    public static void restyleLiveInputView(View inputView) {
        if (!(inputView instanceof ViewGroup)) return;
        Context ctx = inputView.getContext();
        ResolvedMineStyle st = resolveActiveStyle(ctx);
        boolean utilityPanel = BramsThemes.isActiveBodyUtilityPanel(inputView);
        stripMineContainers((ViewGroup) inputView, (ViewGroup) inputView, utilityPanel, 0);

        View hdr = inputView.findViewById(BramsThemes.ID_HEADER_HOLDER);
        if (hdr instanceof ViewGroup) {
            styleSoftKeysInSubtree((ViewGroup) hdr, ctx, st, true, 0);
        }
        View topHdr = inputView.findViewById(BramsThemes.ID_TOP_HEADER_HOLDER);
        if (topHdr instanceof ViewGroup) {
            styleSoftKeysInSubtree((ViewGroup) topHdr, ctx, st, true, 0);
        }
        GBramsToolsPanelSkin.apply(inputView, toolsPanelColors(st));
        if (!utilityPanel) {
            View body = inputView.findViewById(BramsThemes.ID_BODY_HOLDER);
            View activeBody = BramsThemes.resolveActiveHolderView(body);
            View scanRoot = activeBody != null ? activeBody : body;
            if (scanRoot instanceof ViewGroup) {
                styleSoftKeysInSubtree((ViewGroup) scanRoot, ctx, st, false, 0);
            }
        }
    }

    static GBramsToolsPanelSkin.Colors toolsPanelColors(ResolvedMineStyle st) {
        int stroke = st.keyBorder ? st.keyBorderColor : 0;
        return new GBramsToolsPanelSkin.Colors(
                st.keyFillColor, stroke, st.primaryTextColor, st.iconColor, st.cornerRadiusDp);
    }

    private static void styleSoftKeysInSubtree(
            ViewGroup vg, Context ctx, ResolvedMineStyle st, boolean inHeader, int depth) {
        if (vg == null || depth > 10) return;
        for (int i = 0, n = vg.getChildCount(); i < n; i++) {
            View ch = vg.getChildAt(i);
            if (ch == null) continue;
            if (BramsPrefs.isSoftKeyView(ch)) {
                styleSoftKeyInternal(ch, ctx, st, inHeader);
            } else if (ch instanceof ViewGroup) {
                styleSoftKeysInSubtree((ViewGroup) ch, ctx, st, inHeader, depth + 1);
            }
        }
    }

    public static void onSoftKeyBound(View softKeyView) {
        if (softKeyView == null) return;
        softKeyView.setTag(BramsPrefs.TAG_KIND_CACHE, null);
        Context ctx = softKeyView.getContext();
        if (ctx == null || !BramsThemes.isMineEngine(ctx)) return;
        if (BramsPrefs.inPopupOrFloating(softKeyView)) {
            if (softKeyView.getTag(TAG_MINE_MUTATED) != null) {
                restoreNodeRecursive(softKeyView, 0);
            }
            return;
        }
        boolean inHdr = BramsPrefs.inHeader(softKeyView) || BramsPrefs.isCandidate(softKeyView);
        View iv = BramsHook.getLastInputView();
        if (!inHdr) {
            if (iv != null && BramsThemes.isActiveBodyUtilityPanel(iv)) {
                if (softKeyView.getTag(TAG_MINE_MUTATED) != null) {
                    restoreNodeRecursive(softKeyView, 0);
                }
                GBramsToolsPanelSkin.skinIfInToolsPanel(softKeyView, toolsPanelColors(resolveActiveStyle(ctx)));
                return;
            }
            if (GBramsToolsPanelSkin.skinIfInToolsPanel(softKeyView, toolsPanelColors(resolveActiveStyle(ctx)))) {
                return;
            }
        }
        ResolvedMineStyle st = resolveActiveStyle(ctx);
        styleSoftKeyInternal(softKeyView, ctx, st, inHdr);
        if (!inHdr && iv != null) {
            iv.invalidate();
        }
    }

    public static boolean isActionKeyKindPure(String kind) {
        return "enter".equals(kind) || "action".equals(kind);
    }

    private static void styleSoftKeyInternal(View skv, Context ctx, ResolvedMineStyle st, boolean inHeader) {
        if (skv == null) return;
        boolean useSysFont = GBramsEnginePrefs.isSystemFontUnified(ctx);
        String kind = inHeader ? "header" : BramsPrefs.classifyKeyKind(skv);
        boolean isAction = !inHeader && isActionKeyKindPure(kind);

        if (!inHeader) {
            stripBackgroundsInKeySubtree(skv, 0);
        }

        int expectedStamp = (sStyleGen << 4)
                ^ (st.primaryTextColor * 31)
                ^ (st.haloColor * 17)
                ^ (useSysFont ? 1 : 0)
                ^ (isAction ? 2 : 0)
                ^ (inHeader ? 4 : 0);
        Object prevStamp = skv.getTag(TAG_MINE_STYLE_STAMP);
        if (prevStamp instanceof Integer && ((Integer) prevStamp).intValue() == expectedStamp) {
            if (!inHeader && skv.getBackground() != null) {
                skv.setBackground(null);
            }
            return;
        }
        skv.setTag(TAG_MINE_STYLE_STAMP, Integer.valueOf(expectedStamp));
        skv.setTag(TAG_MINE_MUTATED, Boolean.TRUE);

        float dp = ctx.getResources() != null ? ctx.getResources().getDisplayMetrics().density : 2.75f;
        float haloR = st.haloRadiusDp * dp;
        float haloDy = st.haloDyDp * dp;
        TextView mainTv = !inHeader ? BramsPrefs.findMainText(skv) : null;

        BramsPrefs.applyKeyboardTypefaceInTree(skv, useSysFont, 0);
        applyLeafColorsInKey(skv, mainTv, st, isAction, inHeader, haloR, haloDy, dp, 0);
    }

    private static void stripBackgroundsInKeySubtree(View v, int depth) {
        if (v == null || depth > 5) return;
        stripKeyBackgroundSaveOrig(v);
        if (v instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) v;
            for (int i = 0, n = vg.getChildCount(); i < n; i++) {
                stripBackgroundsInKeySubtree(vg.getChildAt(i), depth + 1);
            }
        }
    }

    private static void stripKeyBackgroundSaveOrig(View v) {
        Drawable curBg = v.getBackground();
        if (v.getTag(TAG_MINE_ORIG_BG) == null) {
            if (curBg != null && !LiquidBridge.isLiquidOwnedDrawable(curBg)) {
                v.setTag(TAG_MINE_ORIG_BG, curBg);
            } else {
                v.setTag(TAG_MINE_ORIG_BG, NULL_SENTINEL);
            }
            v.setTag(TAG_MINE_MUTATED, Boolean.TRUE);
        }
        if (curBg != null) {
            v.setBackground(null);
        }
    }

    private static void applyLeafColorsInKey(
            View v,
            TextView mainTv,
            ResolvedMineStyle st,
            boolean isActionKey,
            boolean inHeader,
            float haloRadiusPx,
            float haloDyPx,
            float dp,
            int depth) {
        if (v == null || depth > 6) return;
        if (v instanceof TextView) {
            TextView tv = (TextView) v;
            if (tv.getTag(TAG_MINE_ORIG_TEXT_COL) == null) {
                tv.setTag(TAG_MINE_ORIG_TEXT_COL, tv.getTextColors());
                tv.setTag(TAG_MINE_MUTATED, Boolean.TRUE);
            }
            boolean isPrimary = inHeader || mainTv == null || tv == mainTv || tv.getId() == BramsPrefs.ID_PRIMARY_LABEL;
            int targetCol = isActionKey
                    ? st.accentTextColor
                    : (isPrimary ? st.primaryTextColor : st.secondaryTextColor);
            tv.setTextColor(targetCol);
            if (!inHeader && !isPrimary) {
                tv.setTranslationX(-1.8f * dp);
                tv.setTranslationY(1.8f * dp);
                tv.setTag(TAG_MINE_MUTATED, Boolean.TRUE);
            } else {
                tv.setTranslationX(0f);
                tv.setTranslationY(0f);
            }
            if (!isActionKey && haloRadiusPx > 0.05f && st.haloColor != 0) {
                float r = isPrimary ? haloRadiusPx : Math.max(1.2f, haloRadiusPx * 0.80f);
                tv.setShadowLayer(r, 0f, haloDyPx, st.haloColor);
            } else {
                tv.setShadowLayer(0f, 0f, 0f, 0);
            }
            return;
        }
        if (v instanceof ImageView) {
            ImageView iv = (ImageView) v;
            iv.setTag(TAG_MINE_ICON_MUTATED, Boolean.TRUE);
            iv.setTag(TAG_MINE_MUTATED, Boolean.TRUE);
            if (!inHeader && isBackgroundIconTagPure(iv.getTag())) {
                if (iv.getAlpha() != 0f) iv.setAlpha(0f);
                iv.clearColorFilter();
                return;
            }
            if (BramsPrefs.isSuggestionDividerView(v, inHeader)) {
                iv.setColorFilter(st.darkTone ? 0x2EFFFFFF : 0x240F172A, PorterDuff.Mode.SRC_IN);
                return;
            }
            int iconTint = isActionKey ? st.accentTextColor : st.iconColor;
            setIconTintIfChanged(iv, iconTint);
            return;
        }
        if (v instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) v;
            for (int i = 0, n = vg.getChildCount(); i < n; i++) {
                applyLeafColorsInKey(
                        vg.getChildAt(i), mainTv, st, isActionKey, inHeader, haloRadiusPx, haloDyPx, dp, depth + 1);
            }
        }
    }

    /** Losslessly restores every View mutated by "Của tôi" when switching to Brams, Liquid, or Stock Gboard. */
    public static void restoreTreeFromMine(View root) {
        onTouchCancelAll(null);
        releaseTransientBitmaps();
        sLastMineNavCol = 0;
        if (root != null) {
            BramsThemes.restoreSuppressedSiblingsInBodyHolder(root);
            restoreNodeRecursive(root, 0);
            View decorRoot = root.getRootView();
            if (decorRoot instanceof ViewGroup && decorRoot != root) {
                clearMineNavBarFrame((ViewGroup) decorRoot, 0);
            }
        }
    }

    private static void restoreNodeRecursive(View v, int depth) {
        if (v == null || depth > 14) return;
        Object contBg = v.getTag(TAG_MINE_CONTAINER_BG);
        if (contBg != null) {
            v.setBackground((contBg instanceof Drawable) ? (Drawable) contBg : null);
            v.setTag(TAG_MINE_CONTAINER_BG, null);
        }
        if (Build.VERSION.SDK_INT >= 23) {
            Object contFg = v.getTag(TAG_MINE_CONTAINER_FG);
            if (contFg != null) {
                v.setForeground((contFg instanceof Drawable) ? (Drawable) contFg : null);
                v.setTag(TAG_MINE_CONTAINER_FG, null);
            }
        }
        Object origBg = v.getTag(TAG_MINE_ORIG_BG);
        if (origBg != null) {
            v.setBackground((origBg instanceof Drawable) ? (Drawable) origBg : null);
            v.setTag(TAG_MINE_ORIG_BG, null);
        }
        if (v instanceof TextView) {
            TextView tv = (TextView) v;
            Object origCsl = tv.getTag(TAG_MINE_ORIG_TEXT_COL);
            if (origCsl instanceof android.content.res.ColorStateList) {
                tv.setTextColor((android.content.res.ColorStateList) origCsl);
            }
            tv.setTag(TAG_MINE_ORIG_TEXT_COL, null);
            if (v.getTag(TAG_MINE_MUTATED) != null) {
                if (tv.getAlpha() != 1f) tv.setAlpha(1f);
                tv.setShadowLayer(0f, 0f, 0f, 0);
                tv.setTranslationX(0f);
                tv.setTranslationY(0f);
            }
        } else if (v instanceof ImageView && (v.getTag(TAG_MINE_ICON_MUTATED) != null || v.getTag(TAG_MINE_MUTATED) != null)) {
            ImageView iv = (ImageView) v;
            iv.clearColorFilter();
            if (iv.getAlpha() != 1f) iv.setAlpha(1f);
            if (iv.getTranslationX() != 0f) iv.setTranslationX(0f);
            if (iv.getTranslationY() != 0f) iv.setTranslationY(0f);
            v.setTag(TAG_MINE_ICON_MUTATED, null);
            v.setTag(TAG_MINE_ICON_TINT, null);
        }
        v.setTag(TAG_MINE_STYLE_STAMP, null);
        v.setTag(TAG_MINE_MUTATED, null);
        if (v instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) v;
            for (int i = 0, n = vg.getChildCount(); i < n; i++) {
                restoreNodeRecursive(vg.getChildAt(i), depth + 1);
            }
        }
    }

    /**
     * Pre-draw canvas pass on InputView:
     * Strictly computes the real keyboard chassis bounds via BramsThemes.computeChassisBounds(...)
     * and clips all wallpaper & keycap drawing to [chL, chT, chR, chB] so the upper screen area
     * above the keyboard header stays 100% transparent and untouched!
     */
    public static void renderInputViewPre(View inputView, Canvas canvas) {
        if (!(inputView instanceof ViewGroup) || canvas == null) return;
        int w = inputView.getWidth();
        int h = inputView.getHeight();
        if (w <= 4 || h <= 4) return;

        if (!BramsThemes.computeChassisBounds(inputView, sTmpChassis, sTmpHdrBot)) {
            return;
        }
        float[] chBounds = sanitizeChassisBoundsPure(
                w, h, sTmpChassis.left, sTmpChassis.top, sTmpChassis.right, sTmpChassis.bottom);
        if (chBounds == null) {
            return;
        }
        float chL = chBounds[0];
        float chT = chBounds[1];
        float chR = chBounds[2];
        float chB = chBounds[3];
        int cw = Math.max(1, Math.round(chR - chL));
        int ch = Math.max(1, Math.round(chB - chT));

        Context ctx = inputView.getContext();
        float dp = ctx.getResources() != null ? ctx.getResources().getDisplayMetrics().density : 2.75f;
        ResolvedMineStyle st = resolveActiveStyle(ctx);
        boolean utilityPanel = BramsThemes.isActiveBodyUtilityPanel(inputView);

        BramsThemes.attachHolderWatchersForCustomCanvas((ViewGroup) inputView);
        stripMineContainers((ViewGroup) inputView, (ViewGroup) inputView, utilityPanel, 0);

        Bitmap backdrop = getOrBuildPreparedBackdrop(ctx, cw, ch, st);

        int save = canvas.save();
        try {
            canvas.clipRect(chL, chT, chR, chB);
            float topRadiusPx = BramsThemes.getTopRadiusDp(ctx) * dp;
            if (topRadiusPx > 0.5f) {
                sTmpTopRadii[0] = sTmpTopRadii[1] = sTmpTopRadii[2] = sTmpTopRadii[3] = topRadiusPx;
                sTmpTopRadii[4] = sTmpTopRadii[5] = sTmpTopRadii[6] = sTmpTopRadii[7] = 0f;
                sTmpChassisClip.set(chL, chT, chR, chB);
                sTmpChassisPath.reset();
                sTmpChassisPath.addRoundRect(sTmpChassisClip, sTmpTopRadii, Path.Direction.CW);
                canvas.clipPath(sTmpChassisPath);
            }

            if (backdrop != null && !backdrop.isRecycled()) {
                canvas.drawBitmap(backdrop, chL, chT, null);
            } else {
                sPaint.setShader(null);
                sPaint.setColor(st.compositedBackdropRgb);
                canvas.drawRect(chL, chT, chR, chB, sPaint);
            }

            View topHdr = inputView.findViewById(BramsThemes.ID_TOP_HEADER_HOLDER);
            if (topHdr instanceof ViewGroup && topHdr.getVisibility() == View.VISIBLE) {
                styleSoftKeysInSubtree((ViewGroup) topHdr, ctx, st, true, 0);
            }
            View hdrHolder = inputView.findViewById(BramsThemes.ID_HEADER_HOLDER);
            if (hdrHolder instanceof ViewGroup && hdrHolder.getVisibility() == View.VISIBLE) {
                styleSoftKeysInSubtree((ViewGroup) hdrHolder, ctx, st, true, 0);
            }
            float hdrBotY = sTmpHdrBot[0];
            if (hdrBotY > chT + 4f * dp && hdrBotY < chB - 8f * dp) {
                sPaint.setColor(st.darkTone ? 0x22FFFFFF : 0x1A0F172A);
                canvas.drawRect(chL + 6f * dp, hdrBotY - 0.5f, chR - 6f * dp, hdrBotY + 0.5f, sPaint);
            }

            if (utilityPanel) {
                View bodyHolder = inputView.findViewById(BramsThemes.ID_BODY_HOLDER);
                View activeUtility = BramsThemes.resolveActiveHolderView(bodyHolder);
                if (activeUtility instanceof ViewGroup) {
                    restoreBodyKeyChildrenInUtilitySubtree((ViewGroup) activeUtility, 0);
                }
            } else {
                View bodyHolder = inputView.findViewById(BramsThemes.ID_BODY_HOLDER);
                View activeBody = BramsThemes.resolveActiveHolderView(bodyHolder);
                BramsThemes.syncBodyHolderSiblingsForBrams(bodyHolder, activeBody);
                View keyRoot = activeBody != null ? activeBody : bodyHolder;
                if (keyRoot instanceof ViewGroup && keyRoot.getVisibility() == View.VISIBLE) {
                    sTmpSoftKeys.clear();
                    collectVisibleBodyKeys((ViewGroup) keyRoot, inputView, sTmpSoftKeys, 0);
                    if (!sTmpSoftKeys.isEmpty()) {
                        BramsPrefs.computeContainerScale(sTmpSoftKeys.get(0), inputView, sTmpKeyScale);
                        float stdLetterW = estimateMineStandardLetterWidth(sTmpSoftKeys, inputView, chT, dp);
                        boolean blankKeys = BramsThemes.isBlankKeys(ctx);
                        boolean useSysFont = GBramsEnginePrefs.isSystemFontUnified(ctx);
                        boolean forceCaps = BramsThemes.isLegendCaps(ctx);
                        float legendScale = BramsThemes.getLegendScalePct(ctx) / 100f;
                        Typeface keyTf = BramsResContext.resolveKeyboardTypeface(ctx, useSysFont, 500);
                        sKeyTextPaint.setTypeface(keyTf != null ? keyTf : Typeface.DEFAULT);
                        sKeyTextPaint.setTextAlign(Paint.Align.CENTER);
                        sKeyHintPaint.setTypeface(keyTf != null ? keyTf : Typeface.DEFAULT);
                        sKeyHintPaint.setTextAlign(Paint.Align.RIGHT);

                        float haloR = st.haloRadiusDp * dp;
                        float haloDy = st.haloDyDp * dp;
                        float radiusPx = st.cornerRadiusDp * dp;
                        float skirtPx = st.skirtDepthDp * dp;
                        float strokePx = Math.max(1f, 0.95f * dp);
                        sBorderPaint.setStyle(Paint.Style.STROKE);
                        sBorderPaint.setStrokeWidth(strokePx);

                        for (int i = 0, n = sTmpSoftKeys.size(); i < n; i++) {
                            View skv = sTmpSoftKeys.get(i);
                            styleSoftKeyInternal(skv, ctx, st, false);

                            String kind = BramsPrefs.classifyKeyKind(skv);
                            TextView mainTv = BramsPrefs.findMainText(skv);
                            String mainText = (mainTv != null && mainTv.getText() != null)
                                    ? mainTv.getText().toString().trim()
                                    : "";
                            boolean isSingleLetter = "key".equals(kind)
                                    && mainText.length() == 1
                                    && Character.isLetter(mainText.charAt(0));

                            if (!resolveMineBodyKeycapBounds(
                                    skv, inputView, mainTv, kind, isSingleLetter,
                                    stdLetterW, chL, chR, st.raised3d, skirtPx, dp, sTmpCapBounds)) {
                                continue;
                            }
                            float left = sTmpCapBounds[0];
                            float top = sTmpCapBounds[1];
                            float right = sTmpCapBounds[2];
                            float bottom = sTmpCapBounds[3];

                            boolean pressed = isKeyCurrentlyPressed(skv);
                            boolean isAction = isActionKeyKindPure(kind);
                            boolean isSpecial = !isAction && (!"key".equals(kind) && !"space".equals(kind));
                            float r = Math.min(radiusPx, Math.min((right - left) * 0.46f, (bottom - top) * 0.46f));

                            drawMineKeycap(canvas, st, left, top, right, bottom, r, skirtPx, pressed, isAction, isSpecial, skv, dp);

                            float pressShift = (st.raised3d && pressed && skirtPx > 0.2f) ? (skirtPx * 0.72f) : 0f;
                            float faceT = top + pressShift;
                            float faceB = bottom + pressShift;
                            float capW = right - left;
                            float capH = faceB - faceT;
                            float capCx = (left + right) * 0.5f;
                            float capCy = (faceT + faceB) * 0.5f;

                            ImageView fgIcon = findMineForegroundIcon(skv);
                            boolean keepSpaceIcon = "space".equals(kind)
                                    && BramsThemes.shouldKeepGraphicIconForSpaceKey(
                                            mainText, fgIcon != null, capW, cw, blankKeys);
                            boolean iconOverPunctuation = BramsPrefs.findIconOverPunctuation(skv, mainTv) != null;
                            boolean hasSecondaryBadgeIcon = !blankKeys
                                    && !mainText.isEmpty()
                                    && fgIcon != null
                                    && (iconOverPunctuation || fgIcon.getId() != BramsPrefs.ID_PRIMARY_ICON);
                            boolean showGraphicIcon = !blankKeys
                                    && fgIcon != null
                                    && (mainText.isEmpty() || keepSpaceIcon || hasSecondaryBadgeIcon);

                            int iconTint = isAction
                                    ? st.accentTextColor
                                    : (hasSecondaryBadgeIcon ? st.secondaryTextColor : st.iconColor);
                            syncMineBodyKeyChildren(skv, showGraphicIcon ? fgIcon : null, iconTint, 0);

                            if (showGraphicIcon && fgIcon.getWidth() > 0 && fgIcon.getHeight() > 0) {
                                float targetBot = hasSecondaryBadgeIcon ? (faceT + capH * 0.52f) : faceB;
                                if (BramsThemes.computeUntranslatedPosInAncestor(fgIcon, inputView, sTmpUntXY)) {
                                    float[] off = BramsThemes.computeCapFaceIconOffset(
                                            left, faceT, right, targetBot,
                                            sTmpUntXY[0], sTmpUntXY[1],
                                            fgIcon.getWidth() * sTmpKeyScale[0], fgIcon.getHeight() * sTmpKeyScale[1], 0f);
                                    // The icon is moved inside the scaled container.
                                    off[0] /= sTmpKeyScale[0];
                                    off[1] /= sTmpKeyScale[1];
                                    if (Math.abs(fgIcon.getTranslationX() - off[0]) > 0.2f) {
                                        fgIcon.setTranslationX(off[0]);
                                    }
                                    if (Math.abs(fgIcon.getTranslationY() - off[1]) > 0.2f) {
                                        fgIcon.setTranslationY(off[1]);
                                    }
                                }
                            }

                            if (!blankKeys && !keepSpaceIcon && !mainText.isEmpty()) {
                                String drawLabel;
                                if ("space".equals(kind)) {
                                    drawLabel = GBramsSmartEngine.resolveDisplaySpacebarLabel(ctx, mainText);
                                } else if (forceCaps && mainText.length() == 1 && Character.isLetter(mainText.charAt(0))) {
                                    drawLabel = mainText.toUpperCase(Locale.ROOT);
                                } else {
                                    drawLabel = mainText;
                                }
                                if (drawLabel != null && !drawLabel.isEmpty()) {
                                    float baseSizePx;
                                    if ("space".equals(kind)) {
                                        baseSizePx = Math.min(13.2f * dp, capH * 0.32f) * legendScale;
                                    } else if (drawLabel.length() == 1) {
                                        char c0 = drawLabel.charAt(0);
                                        boolean lower = Character.isLetter(c0) && Character.isLowerCase(c0);
                                        baseSizePx = Math.min((lower ? 23.5f : 22.0f) * dp, capH * (lower ? 0.50f : 0.47f)) * legendScale;
                                    } else {
                                        baseSizePx = Math.min(14.0f * dp, capH * 0.34f) * legendScale;
                                    }
                                    sKeyTextPaint.setTextSize(Math.max(8.5f * dp, baseSizePx));
                                    float maxTextW = Math.max(8f, capW - 5.0f * dp);
                                    float measuredW = sKeyTextPaint.measureText(drawLabel);
                                    if (measuredW > maxTextW && measuredW > 1f) {
                                        sKeyTextPaint.setTextSize(Math.max(8.0f * dp, sKeyTextPaint.getTextSize() * (maxTextW / measuredW)));
                                    }
                                    sKeyTextPaint.setColor(isAction ? st.accentTextColor : st.primaryTextColor);
                                    if (!isAction && haloR > 0.05f && st.haloColor != 0) {
                                        sKeyTextPaint.setShadowLayer(haloR, 0f, haloDy, st.haloColor);
                                    } else {
                                        sKeyTextPaint.setShadowLayer(0f, 0f, 0f, 0);
                                    }
                                    Paint.FontMetrics fm = sTmpFontMetrics;
                                    sKeyTextPaint.getFontMetrics(fm);
                                    float textCy = hasSecondaryBadgeIcon
                                            ? (faceT + capH * (iconOverPunctuation ? 0.54f : 0.63f))
                                            : capCy;
                                    float baseY = computeCenteredBaselineYPure(textCy, fm.ascent, fm.descent);
                                    canvas.drawText(drawLabel, capCx, baseY, sKeyTextPaint);
                                }

                                String hintText = (!"space".equals(kind) && BramsThemes.isHintLabelsVisible(ctx)) ? findMineSecondaryHintText(skv, mainTv) : null;
                                if (hintText != null && !hintText.isEmpty() && !hintText.equals(drawLabel)) {
                                    sKeyHintPaint.setTextSize(Math.max(8.2f * dp, Math.min(10.2f * dp, capH * 0.22f)));
                                    sKeyHintPaint.setColor(st.secondaryTextColor);
                                    if (haloR > 0.05f && st.haloColor != 0) {
                                        sKeyHintPaint.setShadowLayer(Math.max(1.2f, haloR * 0.78f), 0f, haloDy * 0.75f, st.haloColor);
                                    } else {
                                        sKeyHintPaint.setShadowLayer(0f, 0f, 0f, 0);
                                    }
                                    Paint.FontMetrics hfm = sTmpFontMetrics;
                                    sKeyHintPaint.getFontMetrics(hfm);
                                    float cornerClear = Math.max(2.8f * dp, r * 0.28f);
                                    float hintX = right - cornerClear;
                                    float hintY = faceT + Math.max(1.6f * dp, r * 0.16f) - hfm.ascent * 0.88f;
                                    canvas.drawText(hintText, hintX, hintY, sKeyHintPaint);
                                }
                            }
                        }
                    }
                }
            }
        } finally {
            canvas.restoreToCount(save);
        }

        syncMineNavigationBar(inputView, st.navBarColor, st.darkTone);
    }

    private static ArrayList<View> obtainMineRow(int idx) {
        while (sTmpRowPool.size() <= idx) {
            sTmpRowPool.add(new ArrayList<View>(12));
        }
        ArrayList<View> row = sTmpRowPool.get(idx);
        row.clear();
        return row;
    }

    /**
     * Estimates the median alphabetic letter cell width ONLY when the active keyboard has an >=8-key row
     * (returns 0f on 3/4-column Numpads so Numpad Backspace preserves its full column width).
     */
    private static float estimateMineStandardLetterWidth(
            ArrayList<View> keys, View inputView, float chT, float dp) {
        sTmpRows.clear();
        float rowTol = 18f * dp * sTmpKeyScale[1];
        for (int i = 0, n = keys.size(); i < n; i++) {
            View k = keys.get(i);
            if (!BramsPrefs.computeClippedRectInAncestor(k, inputView, sTmpRect)) continue;
            float cy = (sTmpRect.top + sTmpRect.bottom) * 0.5f - chT;
            ArrayList<View> hitRow = null;
            for (int r = 0; r < sTmpRows.size(); r++) {
                View sample = sTmpRows.get(r).get(0);
                if (BramsPrefs.computeClippedRectInAncestor(sample, inputView, sTmpChildRect)) {
                    float rCy = (sTmpChildRect.top + sTmpChildRect.bottom) * 0.5f - chT;
                    if (Math.abs(cy - rCy) <= rowTol) {
                        hitRow = sTmpRows.get(r);
                        break;
                    }
                }
            }
            if (hitRow == null) {
                hitRow = obtainMineRow(sTmpRows.size());
                sTmpRows.add(hitRow);
            }
            hitRow.add(k);
        }
        sTmpRowWidths.clear();
        for (int r = 0; r < sTmpRows.size(); r++) {
            ArrayList<View> row = sTmpRows.get(r);
            if (row.size() >= 8) {
                for (int c = 0; c < row.size(); c++) {
                    View skv = row.get(c);
                    View host = (skv instanceof ViewGroup) ? skv.findViewById(BramsThemes.ID_SOFTKEY_HOST) : null;
                    int kw = (host != null && host.getVisibility() == View.VISIBLE && host.getWidth() > 4)
                            ? host.getWidth()
                            : skv.getWidth();
                    if (kw > 4) {
                        sTmpRowWidths.add(Float.valueOf(kw * sTmpKeyScale[0]));
                    }
                }
            }
        }
        if (sTmpRowWidths.isEmpty()) return 0f;
        java.util.Collections.sort(sTmpRowWidths);
        return sTmpRowWidths.get(sTmpRowWidths.size() / 2).floatValue();
    }

    private static View findMineInnerKeytopChild(ViewGroup vg, int baseW, int baseH, int depth) {
        if (vg == null || depth > 3) return null;
        for (int i = 0, n = vg.getChildCount(); i < n; i++) {
            View c = vg.getChildAt(i);
            if (c == null || c.getVisibility() != View.VISIBLE) continue;
            if (c instanceof TextView || c instanceof ImageView) continue;
            int cw = c.getWidth();
            int ch = c.getHeight();
            if (cw <= 4 || ch <= 4) continue;
            if (cw >= baseW * 0.45f && ch >= baseH * 0.45f && LiquidBridge.isKeytopRoleTag(c.getTag())) {
                return c;
            }
            if (c instanceof ViewGroup) {
                View hit = findMineInnerKeytopChild((ViewGroup) c, baseW, baseH, depth + 1);
                if (hit != null) return hit;
            }
        }
        return null;
    }

    /** Scale of the key area (below 1 in one-handed mode), set once per frame before the keys are measured. */
    private static final float[] sTmpKeyScale = {1f, 1f};

    private static int scaledPx(int px, int axis) {
        return Math.round(px * sTmpKeyScale[axis]);
    }

    private static boolean resolveMineBodyKeycapBounds(
            View skv,
            View inputView,
            TextView mainTv,
            String kind,
            boolean isSingleLetter,
            float stdLetterW,
            float chL,
            float chR,
            boolean raised3d,
            float skirtPx,
            float dp,
            float[] outCapLtrb) {
        View cellView = skv;
        if (skv instanceof ViewGroup) {
            View host = skv.findViewById(BramsThemes.ID_SOFTKEY_HOST);
            if (host != null && host != skv && host.getVisibility() == View.VISIBLE
                    && host.getWidth() > 4 && host.getHeight() > 4) {
                cellView = host;
            }
        }
        View innerKeytop = (cellView instanceof ViewGroup)
                ? findMineInnerKeytopChild((ViewGroup) cellView, cellView.getWidth(), cellView.getHeight(), 0)
                : null;
        boolean usedInner = false;
        if (innerKeytop != null && BramsPrefs.computeClippedRectInAncestor(innerKeytop, inputView, sTmpRect)) {
            usedInner = true;
        } else if (!BramsPrefs.computeClippedRectInAncestor(cellView, inputView, sTmpRect)) {
            return false;
        }

        View padSource = usedInner ? innerKeytop : cellView;
        int padL = padSource.getPaddingLeft();
        int padT = padSource.getPaddingTop();
        int padR = padSource.getPaddingRight();
        int padB = padSource.getPaddingBottom();
        if (padL == 0 && padR == 0) {
            Object origBg = padSource.getTag(TAG_MINE_ORIG_BG);
            if (origBg instanceof Drawable && ((Drawable) origBg).getPadding(sTmpPadRect)) {
                padL = sTmpPadRect.left;
                padT = sTmpPadRect.top;
                padR = sTmpPadRect.right;
                padB = sTmpPadRect.bottom;
            }
        }

        float labelCx = 0f;
        if (isSingleLetter && mainTv != null && mainTv.getWidth() > 0
                && BramsThemes.computeUntranslatedPosInAncestor(mainTv, inputView, sTmpUntXY)) {
            labelCx = sTmpUntXY[0] + mainTv.getWidth() * sTmpKeyScale[0] * 0.5f;
        }

        return reconcileMineKeycapBoundsPure(
                sTmpRect.left, sTmpRect.top, sTmpRect.right, sTmpRect.bottom,
                usedInner,
                usedInner ? scaledPx(innerKeytop.getWidth(), 0) : 0,
                usedInner ? scaledPx(innerKeytop.getHeight(), 1) : 0,
                scaledPx(cellView.getWidth(), 0), scaledPx(cellView.getHeight(), 1),
                scaledPx(padL, 0), scaledPx(padT, 1), scaledPx(padR, 0), scaledPx(padB, 1),
                kind, isSingleLetter, stdLetterW, labelCx,
                chL, chR, raised3d, skirtPx, dp, outCapLtrb);
    }

    private static ImageView findMineForegroundIcon(View root) {
        if (root == null) return null;
        View primary = root.findViewById(BramsPrefs.ID_PRIMARY_ICON);
        if (primary instanceof ImageView) {
            ImageView piv = (ImageView) primary;
            if (piv.getVisibility() == View.VISIBLE && piv.getDrawable() != null
                    && !isBackgroundIconTagPure(piv.getTag())) {
                return piv;
            }
        }
        return findMineForegroundIconDfs(root, 0);
    }

    private static ImageView findMineForegroundIconDfs(View v, int depth) {
        if (v == null || depth > 6) return null;
        if (v instanceof ImageView) {
            ImageView iv = (ImageView) v;
            if (iv.getVisibility() == View.VISIBLE && iv.getDrawable() != null
                    && !isBackgroundIconTagPure(iv.getTag())) {
                return iv;
            }
            return null;
        }
        if (v instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) v;
            for (int i = 0, n = vg.getChildCount(); i < n; i++) {
                ImageView hit = findMineForegroundIconDfs(vg.getChildAt(i), depth + 1);
                if (hit != null) return hit;
            }
        }
        return null;
    }

    private static String findMineSecondaryHintText(View v, TextView mainTv) {
        if (!(v instanceof ViewGroup)) return null;
        ViewGroup vg = (ViewGroup) v;
        for (int i = 0, n = vg.getChildCount(); i < n; i++) {
            View c = vg.getChildAt(i);
            if (c == null || c.getVisibility() != View.VISIBLE) continue;
            if (c instanceof TextView && c != mainTv) {
                CharSequence cs = ((TextView) c).getText();
                if (cs != null && cs.length() > 0) {
                    String s = cs.toString().trim();
                    if (!s.isEmpty()) return s;
                }
            } else if (c instanceof ViewGroup) {
                String sub = findMineSecondaryHintText(c, mainTv);
                if (sub != null) return sub;
            }
        }
        return null;
    }

    /** setColorFilter() always invalidates the view, so calling it on every frame kept the keyboard redrawing itself. */
    private static void setIconTintIfChanged(ImageView iv, int color) {
        Object applied = iv.getTag(TAG_MINE_ICON_TINT);
        if (applied instanceof Integer && ((Integer) applied).intValue() == color && iv.getColorFilter() != null) return;
        iv.setTag(TAG_MINE_ICON_TINT, Integer.valueOf(color));
        iv.setColorFilter(color, PorterDuff.Mode.SRC_IN);
    }

    private static void syncMineBodyKeyChildren(View v, ImageView allowedIcon, int iconTint, int depth) {
        if (v == null || depth > 6) return;
        if (v instanceof TextView) {
            v.setTag(TAG_MINE_MUTATED, Boolean.TRUE);
            if (v.getAlpha() != 0f) v.setAlpha(0f);
            return;
        }
        if (v instanceof ImageView) {
            ImageView iv = (ImageView) v;
            iv.setTag(TAG_MINE_ICON_MUTATED, Boolean.TRUE);
            iv.setTag(TAG_MINE_MUTATED, Boolean.TRUE);
            if (allowedIcon != null && iv == allowedIcon && !isBackgroundIconTagPure(iv.getTag())) {
                if (iv.getAlpha() != 1f) iv.setAlpha(1f);
                setIconTintIfChanged(iv, iconTint);
            } else {
                if (iv.getAlpha() != 0f) iv.setAlpha(0f);
                if (iv.getTranslationX() != 0f) iv.setTranslationX(0f);
                if (iv.getTranslationY() != 0f) iv.setTranslationY(0f);
            }
            return;
        }
        if (v instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) v;
            for (int i = 0, n = vg.getChildCount(); i < n; i++) {
                syncMineBodyKeyChildren(vg.getChildAt(i), allowedIcon, iconTint, depth + 1);
            }
        }
    }

    private static void restoreBodyKeyChildrenInUtilitySubtree(ViewGroup vg, int depth) {
        if (vg == null || depth > 10) return;
        for (int i = 0, n = vg.getChildCount(); i < n; i++) {
            View c = vg.getChildAt(i);
            if (c == null) continue;
            if (BramsPrefs.isSoftKeyView(c) && c.getTag(TAG_MINE_MUTATED) != null) {
                restoreNodeRecursive(c, 0);
            } else if (c instanceof ViewGroup) {
                restoreBodyKeyChildrenInUtilitySubtree((ViewGroup) c, depth + 1);
            }
        }
    }

    private static void drawMineKeycap(
            Canvas canvas,
            ResolvedMineStyle st,
            float left,
            float top,
            float right,
            float bottom,
            float r,
            float skirtPx,
            boolean pressed,
            boolean isAction,
            boolean isSpecial,
            View skvOrNull,
            float dp) {
        int fillCol = pressed
                ? st.pressedKeyFillColor
                : (isAction ? st.accentKeyFillColor : (isSpecial ? st.specialKeyFillColor : st.keyFillColor));

        if (!pressed && !isAction && (fillCol >>> 24) < 84 && st.charHalo && skvOrNull != null
                && BramsPrefs.hasVisiblePrimaryIcon(skvOrNull)) {
            fillCol = withAlpha(st.darkTone ? 0xFF0E121B : 0xFFFFFFFF, 88);
        }

        if (st.raised3d && skirtPx > 0.2f) {
            float pressShift = pressed ? (skirtPx * 0.72f) : 0f;
            float remSkirt = Math.max(0.4f * dp, skirtPx - pressShift);
            if ((fillCol >>> 24) > 0 || pressed || st.keyBorder) {
                sTmpSkirtRect.set(left, top + pressShift + remSkirt * 0.6f, right, bottom + pressShift + remSkirt + 0.9f * dp);
                sPaint.setStyle(Paint.Style.FILL);
                sPaint.setColor(st.darkTone ? 0x44000000 : 0x260F172A);
                canvas.drawRoundRect(sTmpSkirtRect, r, r, sPaint);

                sTmpSkirtRect.set(left, top + pressShift + remSkirt, right, bottom + pressShift + remSkirt);
                sPaint.setColor(st.keySkirtColor);
                canvas.drawRoundRect(sTmpSkirtRect, r, r, sPaint);
            }

            sTmpCapRect.set(left, top + pressShift, right, bottom + pressShift);
            if ((fillCol >>> 24) > 0) {
                sPaint.setStyle(Paint.Style.FILL);
                sPaint.setColor(fillCol);
                canvas.drawRoundRect(sTmpCapRect, r, r, sPaint);
            }

            if (!pressed && st.topHighlightAlpha > 0 && (fillCol >>> 24) > 12) {
                int save = canvas.save();
                canvas.clipRect(left, top, right, top + Math.max(r, 3.2f * dp));
                sTmpHiRect.set(left + 0.5f * dp, top + 0.5f * dp, right - 0.5f * dp, bottom);
                sBorderPaint.setColor(st.topHighlightColor);
                canvas.drawRoundRect(sTmpHiRect, r, r, sBorderPaint);
                canvas.restoreToCount(save);
            }

            if (st.keyBorder && st.keyBorderColor != 0) {
                sBorderPaint.setColor(st.keyBorderColor);
                canvas.drawRoundRect(sTmpCapRect, r, r, sBorderPaint);
            }
        } else {
            sTmpCapRect.set(left, top, right, bottom);
            if ((fillCol >>> 24) > 0) {
                sPaint.setStyle(Paint.Style.FILL);
                sPaint.setColor(fillCol);
                canvas.drawRoundRect(sTmpCapRect, r, r, sPaint);
            }
            if (st.keyBorder && st.keyBorderColor != 0) {
                sBorderPaint.setColor(st.keyBorderColor);
                canvas.drawRoundRect(sTmpCapRect, r, r, sBorderPaint);
            }
        }
    }

    private static void collectVisibleBodyKeys(ViewGroup vg, View stopAncestor, ArrayList<View> out, int depth) {
        if (vg == null || depth > 10 || vg.getVisibility() != View.VISIBLE || vg.getAlpha() <= 0.02f) {
            return;
        }
        for (int i = 0, n = vg.getChildCount(); i < n; i++) {
            View ch = vg.getChildAt(i);
            if (ch == null || ch.getVisibility() != View.VISIBLE || ch.getAlpha() <= 0.02f) continue;
            if (BramsPrefs.isSoftKeyView(ch)) {
                if (ch.getWidth() > 4 && ch.getHeight() > 4
                        && BramsPrefs.isVisibleWithinAncestors(ch, stopAncestor)) {
                    out.add(ch);
                }
            } else if (ch instanceof ViewGroup) {
                collectVisibleBodyKeys((ViewGroup) ch, stopAncestor, out, depth + 1);
            }
        }
    }

    private static void paintMineNavBarFrame(ViewGroup vg, int navCol, int depth) {
        if (depth > 5) return;
        for (int i = 0, n = vg.getChildCount(); i < n; i++) {
            View c = vg.getChildAt(i);
            if (c == null) continue;
            String cls = c.getClass().getName();
            if (cls.endsWith("NavigationBarFrame")) {
                Object cur = c.getTag(TAG_MINE_NAV_BG);
                if (!(cur instanceof Integer) || ((Integer) cur).intValue() != navCol
                        || !(c.getBackground() instanceof ColorDrawable)) {
                    c.setBackground(new ColorDrawable(navCol));
                    c.setTag(TAG_MINE_NAV_BG, Integer.valueOf(navCol));
                }
                return;
            }
            if (c instanceof ViewGroup && !cls.endsWith(".InputView")) {
                paintMineNavBarFrame((ViewGroup) c, navCol, depth + 1);
            }
        }
    }

    private static void clearMineNavBarFrame(ViewGroup vg, int depth) {
        if (depth > 5) return;
        for (int i = 0, n = vg.getChildCount(); i < n; i++) {
            View c = vg.getChildAt(i);
            if (c == null) continue;
            String cls = c.getClass().getName();
            if (cls.endsWith("NavigationBarFrame")) {
                if (c.getTag(TAG_MINE_NAV_BG) != null && c.getBackground() instanceof ColorDrawable) {
                    c.setBackground(null);
                    c.setTag(TAG_MINE_NAV_BG, null);
                }
                return;
            }
            if (c instanceof ViewGroup && !cls.endsWith(".InputView")) {
                clearMineNavBarFrame((ViewGroup) c, depth + 1);
            }
        }
    }

    private static void syncMineNavigationBar(View inputView, int navCol, boolean darkTone) {
        try {
            View root = inputView.getRootView();
            if (root instanceof ViewGroup && root != inputView) {
                paintMineNavBarFrame((ViewGroup) root, navCol, 0);
            }
            Window win = BramsPrefs.findImeWindow(inputView);
            if (win == null) return;
            View prevRoot = sLastMineNavRootRef != null ? sLastMineNavRootRef.get() : null;
            boolean mismatch = (Build.VERSION.SDK_INT >= 21) && (win.getNavigationBarColor() != navCol);
            if (navCol == sLastMineNavCol && root == prevRoot && !mismatch) return;
            if (Build.VERSION.SDK_INT >= 21) {
                win.setNavigationBarColor(navCol);
            }
            if (Build.VERSION.SDK_INT >= 29) {
                win.setNavigationBarContrastEnforced(false);
            }
            if (Build.VERSION.SDK_INT >= 28) {
                win.setNavigationBarDividerColor(0);
            }
            View decor = win.getDecorView();
            if (decor != null && Build.VERSION.SDK_INT >= 26) {
                int vis = decor.getSystemUiVisibility();
                if (!darkTone) {
                    vis |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
                } else {
                    vis &= ~View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
                }
                decor.setSystemUiVisibility(vis);
            }
            sLastMineNavCol = navCol;
            sLastMineNavRootRef = root != null ? new WeakReference<View>(root) : null;
        } catch (Throwable ignore) {}
    }

    // =========================================================================
    // 4. INTERACTIVE LIVE PREVIEW (TAP KEYS OR DRAG PHOTO DIRECTLY)
    //    & DEDICATED DRAG + PINCH-ZOOM PHOTO CROP SUB-PAGE
    // =========================================================================

    public static final class MineKeyboardPreviewView extends View {
        private final float dp;
        private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint hintPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Rect clipR = new Rect();
        private final RectF cardR = new RectF();
        private final Path clipPath = new Path();
        private int pressedRow = -1;
        private int pressedCol = -1;
        private float downX;
        private float downY;
        private float lastDragX;
        private float lastDragY;
        private boolean draggingCrop = false;
        private Runnable onCropDraggedCallback;

        public MineKeyboardPreviewView(Context ctx, float dp) {
            super(ctx);
            this.dp = dp > 0f ? dp : 2.75f;
            setClickable(true);
        }

        public void setOnCropDraggedCallback(Runnable cb) {
            this.onCropDraggedCallback = cb;
        }

        public void syncFromContext() {
            invalidate();
        }

        @Override
        public boolean onTouchEvent(MotionEvent ev) {
            Context ctx = getContext();
            String wpId = getWallpaperId(ctx);
            boolean canDragPhoto = wpId.startsWith("photo_");
            int act = ev.getActionMasked();

            if (act == MotionEvent.ACTION_DOWN) {
                downX = lastDragX = ev.getX();
                downY = lastDragY = ev.getY();
                draggingCrop = false;
                updatePressedKeyAt(ev.getX(), ev.getY(), true);
                return true;
            } else if (act == MotionEvent.ACTION_MOVE) {
                float dxTotal = ev.getX() - downX;
                float dyTotal = ev.getY() - downY;
                if (canDragPhoto && !draggingCrop && Math.hypot(dxTotal, dyTotal) > 7.5f * dp) {
                    draggingCrop = true;
                    pressedRow = -1;
                    pressedCol = -1;
                    ViewParent vp = getParent();
                    if (vp != null) vp.requestDisallowInterceptTouchEvent(true);
                }
                if (draggingCrop) {
                    float stepX = ev.getX() - lastDragX;
                    float stepY = ev.getY() - lastDragY;
                    lastDragX = ev.getX();
                    lastDragY = ev.getY();
                    Bitmap raw = loadRawPhotoLocked(ctx, wpId);
                    if (raw != null && getWidth() > 8 && getHeight() > 8) {
                        float[] cp = getActiveCropParams(ctx);
                        int[] cr = computeCustomCropRectPure(
                                raw.getWidth(), raw.getHeight(), getWidth(), getHeight(), cp[0], cp[1], cp[2]);
                        float[] nextPan = applyDragDeltaToPanPure(
                                raw.getWidth(), raw.getHeight(),
                                Math.max(1, cr[2] - cr[0]), Math.max(1, cr[3] - cr[1]),
                                getWidth(), getHeight(), cp[0], cp[1], stepX, stepY);
                        setActiveCropParams(ctx, nextPan[0], nextPan[1], cp[2], false);
                        invalidate();
                    }
                    return true;
                }
                updatePressedKeyAt(ev.getX(), ev.getY(), false);
                return true;
            } else if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL) {
                if (draggingCrop) {
                    draggingCrop = false;
                    float[] cp = getActiveCropParams(ctx);
                    setActiveCropParams(ctx, cp[0], cp[1], cp[2], true);
                    if (onCropDraggedCallback != null) onCropDraggedCallback.run();
                }
                pressedRow = -1;
                pressedCol = -1;
                invalidate();
                return true;
            }
            return super.onTouchEvent(ev);
        }

        private void updatePressedKeyAt(float x, float y, boolean hapticOnChange) {
            boolean numRow = GBramsEnginePrefs.getBool(getContext(), GBramsEnginePrefs.KEY_NUMBER_ROW, false);
            String[][] rows = LiquidThemesUi.LiquidGlassRgbPreviewView.resolvePreviewRows(numRow);
            int w = getWidth();
            int h = getHeight();
            float headerH = 26f * dp;
            if (y >= headerH && h > headerH && w > 0) {
                int r = Math.min(rows.length - 1, Math.max(0, (int) (((y - headerH) / (h - headerH)) * rows.length)));
                int cols = rows[r].length;
                int c = Math.min(cols - 1, Math.max(0, (int) ((x / w) * cols)));
                if (r != pressedRow || c != pressedCol) {
                    if (hapticOnChange) {
                        BramsHaptics.playKeyPress(getContext(), this);
                    }
                    pressedRow = r;
                    pressedCol = c;
                    invalidate();
                }
            }
        }

        @Override
        protected void onDraw(Canvas canvas) {
            int w = getWidth();
            int h = getHeight();
            if (w <= 8 || h <= 8) return;
            Context ctx = getContext();
            ResolvedMineStyle st = resolveActiveStyle(ctx);

            int save = canvas.save();
            cardR.set(0f, 0f, w, h);
            clipPath.reset();
            clipPath.addRoundRect(cardR, 12f * dp, 12f * dp, Path.Direction.CW);
            canvas.clipPath(clipPath);

            Bitmap bg = getOrBuildPreparedBackdrop(ctx, w, h, st);
            if (bg != null && !bg.isRecycled()) {
                clipR.set(0, 0, w, h);
                canvas.drawBitmap(bg, clipR, clipR, null);
            } else {
                sPaint.setColor(st.compositedBackdropRgb);
                canvas.drawRect(0f, 0f, w, h, sPaint);
            }

            boolean blank = BramsThemes.isBlankKeys(ctx);
            boolean sysFont = GBramsEnginePrefs.isSystemFontUnified(ctx);
            int fontPct = BramsThemes.getLegendScalePct(ctx);
            boolean numRow = GBramsEnginePrefs.getBool(ctx, GBramsEnginePrefs.KEY_NUMBER_ROW, false);
            Typeface tf = BramsResContext.resolveKeyboardTypeface(ctx, sysFont, 500);
            textPaint.setTypeface(tf != null ? tf : Typeface.DEFAULT);
            textPaint.setTextAlign(Paint.Align.CENTER);
            hintPaint.setTypeface(tf != null ? tf : Typeface.DEFAULT);
            hintPaint.setTextAlign(Paint.Align.RIGHT);

            float haloR = st.haloRadiusDp * dp;
            float haloDy = st.haloDyDp * dp;

            float hdrH = 26f * dp;
            if (!blank) {
                textPaint.setTextSize(11.5f * dp);
                textPaint.setColor(st.primaryTextColor);
                if (haloR > 0.05f && st.haloColor != 0) {
                    textPaint.setShadowLayer(haloR * 0.85f, 0f, haloDy, st.haloColor);
                } else {
                    textPaint.setShadowLayer(0f, 0f, 0f, 0);
                }
                float cy = hdrH * 0.62f;
                canvas.drawText("Xin chào", w * 0.22f, cy, textPaint);
                canvas.drawText("GBrams", w * 0.50f, cy, textPaint);
                canvas.drawText("Của tôi", w * 0.78f, cy, textPaint);
            }
            sPaint.setColor(st.darkTone ? 0x24FFFFFF : 0x1A0F172A);
            canvas.drawRect(0f, hdrH, w, hdrH + 1f, sPaint);

            String[][] rows = LiquidThemesUi.LiquidGlassRgbPreviewView.resolvePreviewRows(numRow);
            float padSide = 4f * dp;
            float bodyTop = hdrH + 3f * dp;
            float bodyH = h - bodyTop - 4f * dp;
            float rowH = bodyH / rows.length;
            float radiusPx = st.cornerRadiusDp * dp * 0.78f;
            float skirtPx = st.skirtDepthDp * dp * 0.82f;

            for (int r = 0; r < rows.length; r++) {
                String[] row = rows[r];
                float[] weights = computePreviewRowWeights(row);
                float totalW = 0f;
                for (int i = 0; i < weights.length; i++) totalW += weights[i];
                float availW = w - padSide * 2f;
                float curX = padSide;
                float top = bodyTop + r * rowH + 2.1f * dp;
                float bottom = bodyTop + (r + 1) * rowH - 2.1f * dp - (st.raised3d ? skirtPx * 0.4f : 0f);

                for (int c = 0; c < row.length; c++) {
                    float kw = availW * (weights[c] / totalW);
                    float left = curX + 1.8f * dp;
                    float right = curX + kw - 1.8f * dp;
                    curX += kw;
                    String lbl = row[c];
                    boolean isAct = "\u23CE".equals(lbl) || "↵".equals(lbl) || "Enter".equalsIgnoreCase(lbl);
                    boolean isSpec = !isAct && ((lbl.length() > 1 && !"GBrams".equals(lbl) && !" ".equals(lbl))
                            || "⇧".equals(lbl) || "⌫".equals(lbl) || "?123".equals(lbl));
                    boolean pressed = (r == pressedRow && c == pressedCol);
                    float cr = Math.min(radiusPx, Math.min((right - left) * 0.45f, (bottom - top) * 0.45f));

                    drawMineKeycap(canvas, st, left, top, right, bottom, cr, skirtPx, pressed, isAct, isSpec, null, dp);

                    if (!blank) {
                        float pressDy = (st.raised3d && pressed) ? (skirtPx * 0.7f) : 0f;
                        if ("\uD83C\uDF10".equals(lbl)) {
                            float gcx = (left + right) * 0.5f;
                            float gcy = (top + bottom) * 0.5f + pressDy;
                            float gr = Math.min(right - left, bottom - top) * 0.24f;
                            drawMonochromeGlobe(canvas, gcx, gcy, gr, st.primaryTextColor, haloR, haloDy, st.haloColor);
                        } else {
                            String drawLbl = " ".equals(lbl) ? "Tiếng Việt" : lbl;
                            float baseSp = (drawLbl.length() > 2 ? 10.5f : 13.8f) * (fontPct / 100f) * dp;
                            textPaint.setTextSize(baseSp);
                            textPaint.setColor(isAct ? st.accentTextColor : st.primaryTextColor);
                            if (!isAct && haloR > 0.05f && st.haloColor != 0) {
                                textPaint.setShadowLayer(haloR, 0f, haloDy, st.haloColor);
                            } else {
                                textPaint.setShadowLayer(0f, 0f, 0f, 0);
                            }
                            float ty = (top + bottom) * 0.5f + pressDy - (textPaint.descent() + textPaint.ascent()) * 0.5f;
                            canvas.drawText(drawLbl, (left + right) * 0.5f, ty, textPaint);
                        }

                        if (!numRow && r == 0 && c < 10 && BramsThemes.isHintLabelsVisible(getContext())
                                && GBramsEnginePrefs.getLongPressMode(getContext()) != GBramsEnginePrefs.LONG_PRESS_NONE) {
                            String digit = String.valueOf((c + 1) % 10);
                            hintPaint.setTextSize(7.6f * dp);
                            hintPaint.setColor(st.secondaryTextColor);
                            if (haloR > 0.05f && st.haloColor != 0) {
                                hintPaint.setShadowLayer(haloR * 0.7f, 0f, haloDy * 0.7f, st.haloColor);
                            } else {
                                hintPaint.setShadowLayer(0f, 0f, 0f, 0);
                            }
                            canvas.drawText(digit, right - 2.6f * dp, top + pressDy + 8.6f * dp, hintPaint);
                        }
                    }
                }
            }
            canvas.restoreToCount(save);
        }

        private final RectF globeOvalR = new RectF();
        private final Paint globePaint = new Paint(Paint.ANTI_ALIAS_FLAG);

        private void drawMonochromeGlobe(
                Canvas canvas, float cx, float cy, float rad, int fgCol, float haloR, float haloDy, int haloCol) {
            globePaint.setStyle(Paint.Style.STROKE);
            globePaint.setStrokeWidth(Math.max(1.1f, 1.25f * dp));
            globePaint.setColor(fgCol);
            if (haloR > 0.05f && haloCol != 0) {
                globePaint.setShadowLayer(haloR * 0.75f, 0f, haloDy * 0.75f, haloCol);
            } else {
                globePaint.setShadowLayer(0f, 0f, 0f, 0);
            }
            canvas.drawCircle(cx, cy, rad, globePaint);
            globeOvalR.set(cx - rad * 0.50f, cy - rad, cx + rad * 0.50f, cy + rad);
            canvas.drawOval(globeOvalR, globePaint);
            canvas.drawLine(cx - rad, cy, cx + rad, cy, globePaint);
            globePaint.setShadowLayer(0f, 0f, 0f, 0);
        }

        static float[] computePreviewRowWeights(String[] row) {
            float[] w = new float[row.length];
            for (int i = 0; i < row.length; i++) {
                String s = row[i];
                if (" ".equals(s) || "GBrams".equals(s) || "Tiếng Việt".equals(s)) w[i] = 4.6f;
                else if ("⇧".equals(s) || "⌫".equals(s) || "?123".equals(s) || "↵".equals(s) || "\u23CE".equals(s)) w[i] = 1.45f;
                else w[i] = 1.0f;
            }
            return w;
        }
    }

    /**
     * Full-photo interactive keyboard crop frame stage:
     * Renders the entire photo stationary (fitCenter) so 100% of the image is visible, with a directly
     * draggable & resizable keyboard crop frame (4 corner L-handles + natural non-inverted 2-finger spread/pinch).
     */
    public static final class MinePhotoCropView extends View {
        public interface CropChangeListener {
            void onCropChanged(float panX, float panY, float zoom, boolean finished);
        }

        private final float dp;
        private final Paint bmpPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final Paint maskPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint guidePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF stageR = new RectF();
        private final RectF cropBoxR = new RectF();
        private final RectF imgDstR = new RectF();
        private final RectF keyGuideR = new RectF();
        private final Path stageClip = new Path();
        private final ScaleGestureDetector scaleDetector;

        private Bitmap photo;
        private float panX = 0.5f;
        private float panY = 0.5f;
        private float zoom = 1.0f;
        private float targetAspect = 1.48f;
        private float lastX;
        private float lastY;
        private int activeCornerX = 0;
        private int activeCornerY = 0;
        private boolean isInteracting = false;
        private CropChangeListener listener;

        public MinePhotoCropView(Context ctx, float dp) {
            super(ctx);
            this.dp = dp > 0f ? dp : 2.75f;
            setClickable(true);
            boolean numRow = GBramsEnginePrefs.getBool(ctx, GBramsEnginePrefs.KEY_NUMBER_ROW, false);
            this.targetAspect = numRow ? 1.34f : 1.48f;
            this.scaleDetector = new ScaleGestureDetector(ctx, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
                @Override
                public boolean onScale(ScaleGestureDetector detector) {
                    float nextZoom = applyKeyboardFramePinchScalePure(zoom, detector.getScaleFactor());
                    if (Math.abs(nextZoom - zoom) > 0.002f) {
                        zoom = nextZoom;
                        invalidate();
                        if (listener != null) listener.onCropChanged(panX, panY, zoom, false);
                    }
                    return true;
                }
            });
        }

        public void bindPhoto(Bitmap bmp, float initPanX, float initPanY, float initZoom, CropChangeListener l) {
            this.photo = bmp;
            this.panX = clampF(initPanX, 0f, 1f);
            this.panY = clampF(initPanY, 0f, 1f);
            this.zoom = clampF(initZoom, 1.0f, 3.0f);
            this.listener = l;
            invalidate();
        }

        public void setZoomFromSlider(float newZoom, boolean finished) {
            this.zoom = clampF(newZoom, 1.0f, 3.0f);
            invalidate();
            if (listener != null) listener.onCropChanged(panX, panY, zoom, finished);
        }

        public void resetCenter() {
            this.panX = 0.5f;
            this.panY = 0.5f;
            this.zoom = 1.0f;
            invalidate();
            if (listener != null) listener.onCropChanged(panX, panY, zoom, true);
        }

        private void computePhotoAndCropBoxRects(int w, int h) {
            if (photo == null || photo.isRecycled()) return;
            float pad = 12f * dp;
            float availW = Math.max(40f, w - pad * 2f);
            float availH = Math.max(40f, h - pad * 2f);
            float pw = Math.max(1f, photo.getWidth());
            float ph = Math.max(1f, photo.getHeight());
            float photoAspect = pw / ph;

            float dstW = availW;
            float dstH = dstW / photoAspect;
            if (dstH > availH) {
                dstH = availH;
                dstW = dstH * photoAspect;
            }
            float imgL = (w - dstW) * 0.5f;
            float imgT = (h - dstH) * 0.5f;
            imgDstR.set(imgL, imgT, imgL + dstW, imgT + dstH);

            int targetW = 1480;
            int targetH = Math.max(100, Math.round(targetW / Math.max(0.25f, targetAspect)));
            int[] crop = computeCustomCropRectPure(
                    photo.getWidth(), photo.getHeight(), targetW, targetH, panX, panY, zoom);
            cropBoxR.set(
                    imgDstR.left + (crop[0] / pw) * dstW,
                    imgDstR.top + (crop[1] / ph) * dstH,
                    imgDstR.left + (crop[2] / pw) * dstW,
                    imgDstR.top + (crop[3] / ph) * dstH);
        }

        private void detectTouchedCorner(float tx, float ty) {
            activeCornerX = 0;
            activeCornerY = 0;
            float hitR = 28f * dp;
            float bestD2 = hitR * hitR;
            int[] xs = {-1, 1, -1, 1};
            int[] ys = {-1, -1, 1, 1};
            float[] cx = {cropBoxR.left, cropBoxR.right, cropBoxR.left, cropBoxR.right};
            float[] cy = {cropBoxR.top, cropBoxR.top, cropBoxR.bottom, cropBoxR.bottom};
            for (int i = 0; i < 4; i++) {
                float dx = tx - cx[i];
                float dy = ty - cy[i];
                float d2 = dx * dx + dy * dy;
                if (d2 <= bestD2) {
                    bestD2 = d2;
                    activeCornerX = xs[i];
                    activeCornerY = ys[i];
                }
            }
        }

        @Override
        public boolean onTouchEvent(MotionEvent ev) {
            if (photo == null || photo.isRecycled()) return super.onTouchEvent(ev);
            ViewParent vp = getParent();
            if (vp != null) vp.requestDisallowInterceptTouchEvent(true);

            scaleDetector.onTouchEvent(ev);
            int act = ev.getActionMasked();
            if (act == MotionEvent.ACTION_DOWN) {
                lastX = ev.getX();
                lastY = ev.getY();
                computePhotoAndCropBoxRects(getWidth(), getHeight());
                detectTouchedCorner(lastX, lastY);
                isInteracting = true;
                invalidate();
                return true;
            } else if (act == MotionEvent.ACTION_POINTER_DOWN) {
                activeCornerX = 0;
                activeCornerY = 0;
                return true;
            } else if (act == MotionEvent.ACTION_POINTER_UP) {
                int remIdx = (ev.getActionIndex() == 0 && ev.getPointerCount() > 1) ? 1 : 0;
                lastX = ev.getX(remIdx);
                lastY = ev.getY(remIdx);
                activeCornerX = 0;
                activeCornerY = 0;
                return true;
            } else if (act == MotionEvent.ACTION_MOVE) {
                if (!scaleDetector.isInProgress() && ev.getPointerCount() == 1) {
                    float dx = ev.getX() - lastX;
                    float dy = ev.getY() - lastY;
                    lastX = ev.getX();
                    lastY = ev.getY();
                    computePhotoAndCropBoxRects(getWidth(), getHeight());
                    if (activeCornerX != 0 && activeCornerY != 0) {
                        float[] next = applyKeyboardFrameCornerDragPure(
                                imgDstR.width(), imgDstR.height(), targetAspect,
                                panX, panY, zoom, activeCornerX, activeCornerY, dx, dy);
                        panX = next[0];
                        panY = next[1];
                        zoom = next[2];
                    } else {
                        float[] next = applyKeyboardFramePanDeltaPure(
                                imgDstR.width(), imgDstR.height(),
                                cropBoxR.width(), cropBoxR.height(),
                                panX, panY, dx, dy);
                        panX = next[0];
                        panY = next[1];
                    }
                    invalidate();
                    if (listener != null) listener.onCropChanged(panX, panY, zoom, false);
                }
                return true;
            } else if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL) {
                activeCornerX = 0;
                activeCornerY = 0;
                isInteracting = false;
                invalidate();
                if (listener != null) listener.onCropChanged(panX, panY, zoom, true);
                return true;
            }
            return true;
        }

        @Override
        protected void onDraw(Canvas canvas) {
            int w = getWidth();
            int h = getHeight();
            if (w <= 8 || h <= 8) return;

            int save = canvas.save();
            stageR.set(0f, 0f, w, h);
            stageClip.reset();
            stageClip.addRoundRect(stageR, 14f * dp, 14f * dp, Path.Direction.CW);
            canvas.clipPath(stageClip);
            canvas.drawColor(0xFF0B0E15);

            if (photo == null || photo.isRecycled()) {
                canvas.restoreToCount(save);
                return;
            }

            computePhotoAndCropBoxRects(w, h);
            canvas.drawBitmap(photo, null, imgDstR, bmpPaint);

            // Surrounding dark mask outside the movable/resizable keyboard crop window
            maskPaint.setStyle(Paint.Style.FILL);
            maskPaint.setColor(0xA607090E);
            canvas.drawRect(0f, 0f, w, cropBoxR.top, maskPaint);
            canvas.drawRect(0f, cropBoxR.bottom, w, h, maskPaint);
            canvas.drawRect(0f, cropBoxR.top, cropBoxR.left, cropBoxR.bottom, maskPaint);
            canvas.drawRect(cropBoxR.right, cropBoxR.top, w, cropBoxR.bottom, maskPaint);

            // Subtle translucent keyboard keycap layout preview inside crop window
            boolean numRow = GBramsEnginePrefs.getBool(getContext(), GBramsEnginePrefs.KEY_NUMBER_ROW, false);
            String[][] rows = LiquidThemesUi.LiquidGlassRgbPreviewView.resolvePreviewRows(numRow);
            float hdrH = cropBoxR.height() * 0.14f;
            guidePaint.setStyle(Paint.Style.STROKE);
            guidePaint.setStrokeWidth(Math.max(1f, 0.8f * dp));
            guidePaint.setColor(0x40FFFFFF);
            canvas.drawLine(cropBoxR.left, cropBoxR.top + hdrH, cropBoxR.right, cropBoxR.top + hdrH, guidePaint);

            float bodyTop = cropBoxR.top + hdrH + 2f * dp;
            float bodyH = Math.max(8f, cropBoxR.bottom - bodyTop - 2f * dp);
            float rowH = bodyH / rows.length;
            for (int r = 0; r < rows.length; r++) {
                String[] row = rows[r];
                float[] weights = MineKeyboardPreviewView.computePreviewRowWeights(row);
                float totalW = 0f;
                for (int i = 0; i < weights.length; i++) totalW += weights[i];
                float availW = Math.max(8f, cropBoxR.width() - 6f * dp);
                float curX = cropBoxR.left + 3f * dp;
                float kt = bodyTop + r * rowH + 1.2f * dp;
                float kb = bodyTop + (r + 1) * rowH - 1.2f * dp;
                for (int c = 0; c < row.length; c++) {
                    float kw = availW * (weights[c] / totalW);
                    keyGuideR.set(curX + 1.0f * dp, kt, curX + kw - 1.0f * dp, kb);
                    curX += kw;
                    if (keyGuideR.width() > 2f && keyGuideR.height() > 2f) {
                        canvas.drawRoundRect(keyGuideR, 3.5f * dp, 3.5f * dp, guidePaint);
                    }
                }
            }

            // Rule-of-thirds grid while actively dragging/resizing
            if (isInteracting) {
                guidePaint.setColor(0x66FFFFFF);
                for (int g = 1; g <= 2; g++) {
                    float gx = cropBoxR.left + (cropBoxR.width() * g) / 3f;
                    float gy = cropBoxR.top + (cropBoxR.height() * g) / 3f;
                    canvas.drawLine(gx, cropBoxR.top, gx, cropBoxR.bottom, guidePaint);
                    canvas.drawLine(cropBoxR.left, gy, cropBoxR.right, gy, guidePaint);
                }
            }

            // Crisp crop frame border + 4 draggable corner L-handles
            guidePaint.setStrokeWidth(Math.max(1.5f, 1.5f * dp));
            guidePaint.setColor(0xE6FFFFFF);
            canvas.drawRect(cropBoxR, guidePaint);

            guidePaint.setStrokeWidth(3.0f * dp);
            guidePaint.setColor(0xFFFFFFFF);
            float cl = Math.min(15f * dp, Math.min(cropBoxR.width(), cropBoxR.height()) * 0.30f);
            // Top-left
            canvas.drawLine(cropBoxR.left, cropBoxR.top, cropBoxR.left + cl, cropBoxR.top, guidePaint);
            canvas.drawLine(cropBoxR.left, cropBoxR.top, cropBoxR.left, cropBoxR.top + cl, guidePaint);
            // Top-right
            canvas.drawLine(cropBoxR.right - cl, cropBoxR.top, cropBoxR.right, cropBoxR.top, guidePaint);
            canvas.drawLine(cropBoxR.right, cropBoxR.top, cropBoxR.right, cropBoxR.top + cl, guidePaint);
            // Bottom-left
            canvas.drawLine(cropBoxR.left, cropBoxR.bottom - cl, cropBoxR.left, cropBoxR.bottom, guidePaint);
            canvas.drawLine(cropBoxR.left, cropBoxR.bottom, cropBoxR.left + cl, cropBoxR.bottom, guidePaint);
            // Bottom-right
            canvas.drawLine(cropBoxR.right - cl, cropBoxR.bottom, cropBoxR.right, cropBoxR.bottom, guidePaint);
            canvas.drawLine(cropBoxR.right, cropBoxR.bottom - cl, cropBoxR.right, cropBoxR.bottom, guidePaint);

            canvas.restoreToCount(save);
        }
    }

    public static void openPhotoCropSubPage(final BramsSettingsActivity act) {
        if (act == null) return;
        final String wpId = getWallpaperId(act);
        if (!wpId.startsWith("photo_")) {
            Toast.makeText(act, "Hãy chọn một ảnh từ thư viện trước để căn chỉnh vùng cắt", Toast.LENGTH_SHORT).show();
            return;
        }
        act.openSubPage("Của tôi", "Căn chỉnh ảnh nền", new BramsSettingsActivity.SubPageBuilder() {
            @Override
            public void populate(final BramsSettingsActivity a, LinearLayout subHost) {
                populatePhotoCropSubPage(a, a.hig, subHost);
            }
        });
    }

    private static void populatePhotoCropSubPage(
            final BramsSettingsActivity act,
            final AppleHigUi.HigPalette p,
            LinearLayout host) {
        String wpId = getWallpaperId(act);
        Bitmap raw = loadRawPhotoLocked(act, wpId);
        float[] initCp = getActiveCropParams(act);

        AppleHigUi.addSectionHeader(p, host, "Kéo di chuyển & mở rộng / thu gọn khung bàn phím");
        LinearLayout stageCard = AppleHigUi.createInsetCard(p);
        stageCard.setPadding(p.px(10f), p.px(10f), p.px(10f), p.px(10f));

        final MinePhotoCropView cropView = new MinePhotoCropView(act, p.dp);
        stageCard.addView(cropView, new LinearLayout.LayoutParams(MATCH, p.px(290f)));

        final TextView hintTv = AppleHigUi.label(
                act,
                "Kéo bên trong khung để di chuyển vị trí, hoặc kéo 4 góc khung / dùng 2 ngón tay mở rộng · thu gọn khung bàn phím trên ảnh.",
                12.5f, p.secondaryLabel, 0);
        hintTv.setPadding(p.px(4f), p.px(8f), p.px(4f), p.px(2f));
        stageCard.addView(hintTv, new LinearLayout.LayoutParams(MATCH, WRAP));
        AppleHigUi.mountInsetCard(p, host, stageCard);

        LinearLayout ctrlCard = AppleHigUi.createInsetCard(p);
        final boolean[] updatingFromPinch = {false};
        final android.widget.SeekBar[] zoomSeekRef = new android.widget.SeekBar[1];

        int initFramePct = zoomToFrameSizePctPure(initCp[2]);
        AppleHigUi.addSliderRow(
                p, ctrlCard, AppleHigUi.IOS_BLUE, AppleHigUi.ICON_SEARCH,
                "Kích thước khung bàn phím", "%", 33, 100, initFramePct, null,
                new AppleHigUi.SliderListener() {
                    @Override
                    public void onProgress(int value, boolean fromUser) {
                        if (fromUser && !updatingFromPinch[0]) {
                            cropView.setZoomFromSlider(frameSizePctToZoomPure(value), false);
                        }
                    }

                    @Override
                    public void onStop(int value) {
                        if (!updatingFromPinch[0]) {
                            cropView.setZoomFromSlider(frameSizePctToZoomPure(value), true);
                            act.refreshLiveTestImeIfOpen();
                        }
                    }
                });
        findFirstSeekBar(ctrlCard, zoomSeekRef);

        cropView.bindPhoto(raw, initCp[0], initCp[1], initCp[2], new MinePhotoCropView.CropChangeListener() {
            @Override
            public void onCropChanged(float px, float py, float zm, boolean finished) {
                setActiveCropParams(act, px, py, zm, finished);
                if (zoomSeekRef[0] != null) {
                    int wantProgress = clamp(zoomToFrameSizePctPure(zm) - 33, 0, 67);
                    if (zoomSeekRef[0].getProgress() != wantProgress) {
                        updatingFromPinch[0] = true;
                        zoomSeekRef[0].setProgress(wantProgress);
                        updatingFromPinch[0] = false;
                    }
                }
                if (finished) {
                    act.onCrossTabAppearanceMutated();
                    act.refreshLiveTestImeIfOpen();
                }
            }
        });

        AppleHigUi.addNavigationRow(
                p, ctrlCard, AppleHigUi.IOS_ORANGE, AppleHigUi.ICON_SLIDERS,
                "Đặt lại khung tối đa (100%)",
                "Đưa khung bàn phím về lại kích thước đầy đủ ở trung tâm bức ảnh",
                null,
                new Runnable() {
                    @Override
                    public void run() {
                        cropView.resetCenter();
                        if (zoomSeekRef[0] != null) {
                            updatingFromPinch[0] = true;
                            zoomSeekRef[0].setProgress(67);
                            updatingFromPinch[0] = false;
                        }
                        act.refreshLiveTestImeIfOpen();
                    }
                });

        AppleHigUi.addNavigationRow(
                p, ctrlCard, AppleHigUi.IOS_GREEN, AppleHigUi.ICON_CHECK,
                "Hoàn tất căn chỉnh",
                "Áp dụng vùng cắt này cho bàn phím Của tôi",
                "Xong",
                new Runnable() {
                    @Override
                    public void run() {
                        act.closeSubPage();
                        act.refreshCurrentTab();
                        act.refreshLiveTestImeIfOpen();
                    }
                });
        AppleHigUi.mountInsetCard(p, host, ctrlCard);
    }

    private static void findFirstSeekBar(View v, android.widget.SeekBar[] out) {
        if (v == null || out[0] != null) return;
        if (v instanceof android.widget.SeekBar) {
            out[0] = (android.widget.SeekBar) v;
            return;
        }
        if (v instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) v;
            for (int i = 0, n = vg.getChildCount(); i < n; i++) {
                findFirstSeekBar(vg.getChildAt(i), out);
                if (out[0] != null) return;
            }
        }
    }

    public static void handlePhotoPickResult(BramsSettingsActivity act, int resultCode, Intent data) {
        if (act == null || resultCode != Activity.RESULT_OK || data == null) return;
        Uri uri = data.getData();
        if (uri == null && data.getClipData() != null && data.getClipData().getItemCount() > 0) {
            uri = data.getClipData().getItemAt(0).getUri();
        }
        if (uri == null) return;
        boolean ok = importPhotoFromUri(act, uri);
        if (ok) {
            act.refreshCurrentTab();
            act.refreshLiveTestImeIfOpen();
            // Immediately open interactive drag & pinch-zoom crop editor so user chooses exact keyboard region!
            openPhotoCropSubPage(act);
        } else {
            Toast.makeText(act, "Không thể đọc tệp ảnh đã chọn", Toast.LENGTH_SHORT).show();
        }
    }

    public static Runnable populateMineTab(
            final BramsSettingsActivity act,
            final AppleHigUi.HigPalette p,
            LinearLayout host,
            LinearLayout sticky) {
        LinearLayout previewOuter = new LinearLayout(act);
        previewOuter.setOrientation(LinearLayout.VERTICAL);
        previewOuter.setPadding(p.px(16f), p.px(2f), p.px(16f), p.px(8f));

        LinearLayout previewCard = AppleHigUi.createInsetCard(p);
        previewCard.setPadding(p.px(8f), p.px(8f), p.px(8f), p.px(7f));

        final MineKeyboardPreviewView minePreview = new MineKeyboardPreviewView(act, p.dp);
        int pvH = p.px(GBramsEnginePrefs.getBool(act, GBramsEnginePrefs.KEY_NUMBER_ROW, false) ? 188f : 166f);
        previewCard.addView(minePreview, new LinearLayout.LayoutParams(MATCH, pvH));

        final TextView metaTv = AppleHigUi.label(act, "", 12f, p.secondaryLabel, 0);
        metaTv.setPadding(p.px(4f), p.px(5f), p.px(4f), 0);
        previewCard.addView(metaTv, new LinearLayout.LayoutParams(MATCH, WRAP));
        previewOuter.addView(previewCard, new LinearLayout.LayoutParams(MATCH, WRAP));
        sticky.addView(previewOuter, new LinearLayout.LayoutParams(MATCH, WRAP));

        final Runnable refreshPreview = new Runnable() {
            @Override
            public void run() {
                ResolvedMineStyle st = resolveActiveStyle(act);
                int fontPct = BramsThemes.getLegendScalePct(act);
                boolean blank = BramsThemes.isBlankKeys(act);
                boolean customPhoto = getWallpaperId(act).startsWith("photo_");
                minePreview.syncFromContext();
                metaTv.setText("Của tôi  ·  " + summaryText(act)
                        + (st.darkTone ? " (Chữ sáng)" : " (Chữ tối)")
                        + "  ·  Nền phím " + st.keyAlphaPct + "%"
                        + (fontPct != 100 ? ("  ·  Chữ " + fontPct + "%") : "")
                        + (blank ? "  ·  Phím trống" : "")
                        + (customPhoto ? "  ·  Kéo để dịch ảnh" : ""));
            }
        };
        minePreview.setOnCropDraggedCallback(new Runnable() {
            @Override
            public void run() {
                refreshPreview.run();
                act.refreshLiveTestImeIfOpen();
            }
        });
        refreshPreview.run();

        // 1. HÌNH NỀN CÁ NHÂN & CĂN CHỈNH VÙNG CẮT
        AppleHigUi.addSectionHeader(p, host, "Hình nền bàn phím");
        LinearLayout photoCard = AppleHigUi.createInsetCard(p);

        String activeWp = getWallpaperId(act);
        boolean hasCustomPhoto = activeWp.startsWith("photo_");
        AppleHigUi.addNavigationRow(
                p, photoCard, AppleHigUi.IOS_BLUE, AppleHigUi.ICON_PALETTE,
                "Chọn ảnh từ thư viện",
                "Chọn ảnh bất kỳ và kéo chọn đúng vùng hiển thị trên bàn phím",
                hasCustomPhoto ? "Đổi ảnh" : "Chọn ảnh",
                new Runnable() {
                    @Override
                    public void run() {
                        act.startMinePhotoPicker();
                    }
                });

        if (hasCustomPhoto) {
            float[] cp = getActiveCropParams(act);
            int framePct = zoomToFrameSizePctPure(cp[2]);
            AppleHigUi.addNavigationRow(
                    p, photoCard, AppleHigUi.IOS_TEAL, AppleHigUi.ICON_SLIDERS,
                    "Căn chỉnh ảnh nền",
                    "Kéo di chuyển & mở rộng / thu gọn khung bàn phím trên ảnh",
                    framePct < 99 ? ("Khung " + framePct + "%") : "Kéo cắt",
                    new Runnable() {
                        @Override
                        public void run() {
                            openPhotoCropSubPage(act);
                        }
                    });
        }

        HorizontalScrollView stripScroll = new HorizontalScrollView(act);
        stripScroll.setHorizontalScrollBarEnabled(false);
        stripScroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        LinearLayout stripRow = new LinearLayout(act);
        stripRow.setOrientation(LinearLayout.HORIZONTAL);
        stripRow.setPadding(p.px(14f), p.px(10f), p.px(14f), p.px(12f));

        ArrayList<File> savedPhotos = listSavedPhotos(act);
        for (int i = 0; i < savedPhotos.size(); i++) {
            final File pf = savedPhotos.get(i);
            final String pid = pf.getName();
            boolean sel = pid.equals(activeWp);
            stripRow.addView(buildWallpaperChip(act, p, pf, null, "Ảnh " + (i + 1), sel, new Runnable() {
                @Override
                public void run() {
                    selectWallpaper(act, pid);
                    act.refreshCurrentTab();
                    act.refreshLiveTestImeIfOpen();
                }
            }));
        }
        for (int i = 0; i < PRESET_IDS.length; i++) {
            final String presetId = PRESET_IDS[i];
            boolean sel = presetId.equals(activeWp);
            stripRow.addView(buildWallpaperChip(act, p, null, PRESET_GRADIENTS[i], PRESET_NAMES_VI[i], sel, new Runnable() {
                @Override
                public void run() {
                    selectWallpaper(act, presetId);
                    act.refreshCurrentTab();
                    act.refreshLiveTestImeIfOpen();
                }
            }));
        }
        stripScroll.addView(stripRow, new FrameLayout.LayoutParams(WRAP, WRAP));
        photoCard.addView(stripScroll, new LinearLayout.LayoutParams(MATCH, WRAP));

        if (hasCustomPhoto) {
            AppleHigUi.addNavigationRow(
                    p, photoCard, AppleHigUi.IOS_RED,
                    "M 90,52 L 166,52 L 166,36 C 166,29 161,24 154,24 L 102,24 C 95,24 90,29 90,36 Z M 44,52 L 212,52 L 212,68 L 194,68 L 184,212 C 183,222 175,230 164,230 L 92,230 C 81,230 73,222 72,212 L 62,68 L 44,68 Z",
                    "Xoá ảnh đang chọn",
                    "Quay về nền mẫu hoặc ảnh đã lưu trước đó",
                    null,
                    new Runnable() {
                        @Override
                        public void run() {
                            deleteCurrentPhoto(act);
                            act.refreshCurrentTab();
                            act.refreshLiveTestImeIfOpen();
                        }
                    });
        }
        AppleHigUi.mountInsetCard(p, host, photoCard);

        // 2. KIỂU PHÍM: PHÍM NỔI 3D & PHÍM PHẲNG
        AppleHigUi.addSectionHeader(p, host, "Kiểu phím (Phím nổi & Phím phẳng)");
        LinearLayout keyStyleCard = AppleHigUi.createInsetCard(p);

        LinearLayout ksSegWrap = new LinearLayout(act);
        ksSegWrap.setOrientation(LinearLayout.VERTICAL);
        ksSegWrap.setPadding(p.px(14f), p.px(12f), p.px(14f), p.px(10f));
        LinearLayout ksSeg = AppleHigUi.createSegmentedControl(
                p, KEY_STYLE_LABELS_VI, keyStyleIndex(getKeyStyle(act)),
                new AppleHigUi.SegmentListener() {
                    @Override
                    public void onSelect(int index) {
                        setKeyStyle(act, KEY_STYLE_IDS[index]);
                        refreshPreview.run();
                        act.refreshLiveTestImeIfOpen();
                    }
                });
        ksSegWrap.addView(ksSeg, new LinearLayout.LayoutParams(MATCH, WRAP));
        keyStyleCard.addView(ksSegWrap, new LinearLayout.LayoutParams(MATCH, WRAP));

        AppleHigUi.addSliderRow(
                p, keyStyleCard, AppleHigUi.IOS_CYAN, AppleHigUi.ICON_DROP,
                "Độ rõ nền phím", "%", 0, 100, getKeyAlphaPct(act), null,
                new AppleHigUi.SliderListener() {
                    @Override
                    public void onProgress(int value, boolean fromUser) {
                        if (fromUser) {
                            setKeyAlphaPct(act, value);
                            refreshPreview.run();
                        }
                    }

                    @Override
                    public void onStop(int value) {
                        setKeyAlphaPct(act, value);
                        refreshPreview.run();
                        act.refreshLiveTestImeIfOpen();
                    }
                });

        AppleHigUi.addSwitchRow(
                p, keyStyleCard, AppleHigUi.IOS_BLUE, AppleHigUi.ICON_KEYBOARD,
                "Viền phím",
                "Tạo đường viền mảnh sắc nét quanh từng phím",
                isKeyBorder(act),
                new AppleHigUi.ToggleListener() {
                    @Override
                    public void onToggle(boolean checked) {
                        setKeyBorder(act, checked);
                        refreshPreview.run();
                        act.refreshLiveTestImeIfOpen();
                    }
                });

        AppleHigUi.addSliderRow(
                p, keyStyleCard, AppleHigUi.IOS_TEAL, AppleHigUi.ICON_SLIDERS,
                "Độ bo góc phím", " dp", 4, 22, getCornerRadiusDp(act), null,
                new AppleHigUi.SliderListener() {
                    @Override
                    public void onProgress(int value, boolean fromUser) {
                        if (fromUser) {
                            setCornerRadiusDp(act, value);
                            refreshPreview.run();
                        }
                    }

                    @Override
                    public void onStop(int value) {
                        setCornerRadiusDp(act, value);
                        refreshPreview.run();
                        act.refreshLiveTestImeIfOpen();
                    }
                });

        AppleHigUi.mountInsetCard(p, host, keyStyleCard);

        // 3. CHỐNG CHÌM CHỮ TRÊN NỀN ẢNH
        AppleHigUi.addSectionHeader(p, host, "Chống chìm ký tự trên nền ảnh");
        LinearLayout legibilityCard = AppleHigUi.createInsetCard(p);

        LinearLayout toneWrap = new LinearLayout(act);
        toneWrap.setOrientation(LinearLayout.VERTICAL);
        toneWrap.setPadding(p.px(14f), p.px(12f), p.px(14f), p.px(10f));
        TextView toneTitle = AppleHigUi.label(act, "Tông màu chữ & tương phản", 14.5f, p.label, 1);
        toneTitle.setPadding(p.px(2f), 0, p.px(2f), p.px(8f));
        toneWrap.addView(toneTitle, new LinearLayout.LayoutParams(MATCH, WRAP));
        LinearLayout toneSeg = AppleHigUi.createSegmentedControl(
                p, TONE_MODE_LABELS_VI, toneModeIndex(getToneMode(act)),
                new AppleHigUi.SegmentListener() {
                    @Override
                    public void onSelect(int index) {
                        setToneMode(act, TONE_MODE_IDS[index]);
                        refreshPreview.run();
                        act.refreshLiveTestImeIfOpen();
                    }
                });
        toneWrap.addView(toneSeg, new LinearLayout.LayoutParams(MATCH, WRAP));
        legibilityCard.addView(toneWrap, new LinearLayout.LayoutParams(MATCH, WRAP));

        AppleHigUi.addSwitchRow(
                p, legibilityCard, AppleHigUi.IOS_PURPLE, AppleHigUi.ICON_SPARKLE,
                "Viền bóng nổi rõ ký tự",
                "Tách chữ và số phụ khỏi nền ảnh nhiều chi tiết, kể cả khi phím trong suốt",
                isCharHalo(act),
                new AppleHigUi.ToggleListener() {
                    @Override
                    public void onToggle(boolean checked) {
                        setCharHalo(act, checked);
                        refreshPreview.run();
                        act.refreshLiveTestImeIfOpen();
                    }
                });

        AppleHigUi.addSliderRow(
                p, legibilityCard, AppleHigUi.IOS_ORANGE, AppleHigUi.ICON_SUN,
                "Làm dịu nền ảnh", "%", 0, 75, getDimPct(act), null,
                new AppleHigUi.SliderListener() {
                    @Override
                    public void onProgress(int value, boolean fromUser) {
                        if (fromUser) {
                            setDimPct(act, value);
                            refreshPreview.run();
                        }
                    }

                    @Override
                    public void onStop(int value) {
                        setDimPct(act, value);
                        refreshPreview.run();
                        act.refreshLiveTestImeIfOpen();
                    }
                });

        AppleHigUi.addSliderRow(
                p, legibilityCard, AppleHigUi.IOS_INDIGO, AppleHigUi.ICON_DROP,
                "Làm mờ nền ảnh", "%", 0, 100, getBlurPct(act), null,
                new AppleHigUi.SliderListener() {
                    @Override
                    public void onProgress(int value, boolean fromUser) {
                        if (fromUser) {
                            setBlurPct(act, value);
                            refreshPreview.run();
                        }
                    }

                    @Override
                    public void onStop(int value) {
                        setBlurPct(act, value);
                        refreshPreview.run();
                        act.refreshLiveTestImeIfOpen();
                    }
                });

        LinearLayout accBox = new LinearLayout(act);
        accBox.setOrientation(LinearLayout.VERTICAL);
        accBox.setPadding(p.px(16f), p.px(10f), p.px(16f), p.px(12f));
        TextView accLbl = AppleHigUi.label(act, "Màu điểm nhấn phím Enter", 14.5f, p.label, 0);
        accLbl.setPadding(0, 0, 0, p.px(8f));
        accBox.addView(accLbl, new LinearLayout.LayoutParams(MATCH, WRAP));

        HorizontalScrollView accScroll = new HorizontalScrollView(act);
        accScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout accRow = new LinearLayout(act);
        accRow.setOrientation(LinearLayout.HORIZONTAL);
        int curAccIdx = getAccentIdx(act);
        for (int i = 0; i < ACCENT_SWATCHES.length; i++) {
            final int aIdx = i;
            boolean sel = (i == curAccIdx);
            TextView pill = AppleHigUi.label(act, ACCENT_NAMES_VI[i], 12.5f, sel ? 0xFFFFFFFF : p.label, sel ? 1 : 0);
            pill.setPadding(p.px(11f), p.px(6f), p.px(11f), p.px(6f));
            GradientDrawable gd = new GradientDrawable();
            gd.setCornerRadius(p.dp * 14f);
            int swatchCol = ACCENT_SWATCHES[i] != 0 ? ACCENT_SWATCHES[i] : resolveActiveStyle(act).accentRgb;
            gd.setColor(sel ? swatchCol : p.tertiary);
            if (!sel) {
                gd.setStroke(Math.max(1, p.px(1f)), withAlpha(swatchCol, 150));
            }
            pill.setBackground(gd);
            pill.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    setAccentIdx(act, aIdx);
                    act.refreshCurrentTab();
                    act.refreshLiveTestImeIfOpen();
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(WRAP, WRAP);
            if (i > 0) lp.leftMargin = p.px(7f);
            accRow.addView(pill, lp);
        }
        accScroll.addView(accRow, new FrameLayout.LayoutParams(WRAP, WRAP));
        accBox.addView(accScroll, new LinearLayout.LayoutParams(MATCH, WRAP));
        legibilityCard.addView(accBox, new LinearLayout.LayoutParams(MATCH, WRAP));

        AppleHigUi.mountInsetCard(p, host, legibilityCard);

        // 4. KÝ TỰ, PHÔNG CHỮ HỆ THỐNG & PHÍM TRỐNG
        AppleHigUi.addSectionHeader(p, host, "Ký tự & Hiển thị phím");
        LinearLayout typoCard = AppleHigUi.createInsetCard(p);

        AppleHigUi.addSliderRow(
                p, typoCard, AppleHigUi.IOS_ORANGE, AppleHigUi.ICON_FONT,
                "Cỡ chữ trên phím", "%", 75, 130, BramsThemes.getLegendScalePct(act), null,
                new AppleHigUi.SliderListener() {
                    @Override
                    public void onProgress(int value, boolean fromUser) {
                        if (fromUser) {
                            BramsThemes.previewIntPref(BramsThemes.PREF_LEGEND_SCALE, value);
                            refreshPreview.run();
                        }
                    }

                    @Override
                    public void onStop(int value) {
                        BramsThemes.setLegendScalePct(act, value);
                        act.onCrossTabAppearanceMutated();
                        refreshPreview.run();
                        act.refreshLiveTestImeIfOpen();
                    }
                });

        AppleHigUi.addSwitchRow(
                p, typoCard, AppleHigUi.IOS_INDIGO, AppleHigUi.ICON_FONT,
                "Phông chữ hệ thống",
                "Đồng bộ kiểu chữ theo phông chữ đang cài trên điện thoại",
                GBramsEnginePrefs.isSystemFontUnified(act),
                new AppleHigUi.ToggleListener() {
                    @Override
                    public void onToggle(boolean checked) {
                        GBramsEnginePrefs.setSystemFontUnified(act, checked);
                        refreshPreview.run();
                        act.refreshLiveTestImeIfOpen();
                    }
                });

        AppleHigUi.addSwitchRow(
                p, typoCard, AppleHigUi.IOS_GRAY, AppleHigUi.ICON_KEYBOARD,
                "Phím trống",
                "Ẩn toàn bộ chữ, số, ký hiệu và biểu tượng để khoe trọn ảnh nền",
                BramsThemes.isBlankKeys(act),
                new AppleHigUi.ToggleListener() {
                    @Override
                    public void onToggle(boolean checked) {
                        BramsThemes.setBlankKeys(act, checked);
                        act.onSearchToggleMutated();
                        refreshPreview.run();
                        act.refreshLiveTestImeIfOpen();
                    }
                });

        AppleHigUi.mountInsetCard(p, host, typoCard);

        AppleHigUi.addSectionFooter(
                p, host,
                "Giao diện Của tôi xử lý ảnh hoàn toàn cục bộ trên thiết bị, cho phép kéo mở rộng · thu gọn chọn đúng vùng cắt hiển thị và tự động cân bằng tương phản ký tự.");

        return refreshPreview;
    }

    private static View buildWallpaperChip(
            Context ctx,
            AppleHigUi.HigPalette p,
            File photoFile,
            int[] presetGrad,
            String title,
            boolean selected,
            final Runnable onSelect) {
        LinearLayout box = new LinearLayout(ctx);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        LinearLayout.LayoutParams outerLp = new LinearLayout.LayoutParams(p.px(74f), WRAP);
        outerLp.rightMargin = p.px(9f);
        box.setLayoutParams(outerLp);

        FrameLayout swatch = new FrameLayout(ctx);
        GradientDrawable frame = new GradientDrawable();
        frame.setCornerRadius(p.dp * 11f);
        if (presetGrad != null && presetGrad.length >= 3) {
            frame.setOrientation(GradientDrawable.Orientation.TL_BR);
            frame.setColors(new int[]{presetGrad[0], presetGrad[1], presetGrad[2]});
        } else {
            frame.setColor(p.tertiary);
        }
        frame.setStroke(p.px(selected ? 2.4f : 1f), selected ? p.blue : (p.dark ? 0x33FFFFFF : 0x22000000));
        swatch.setBackground(frame);

        if (photoFile != null && photoFile.isFile()) {
            ImageView iv = new ImageView(ctx);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            try {
                BitmapFactory.Options opts = new BitmapFactory.Options();
                opts.inSampleSize = 4;
                Bitmap thumb = BitmapFactory.decodeFile(photoFile.getAbsolutePath(), opts);
                if (thumb != null) {
                    iv.setImageBitmap(thumb);
                }
            } catch (Throwable ignore) {}
            FrameLayout.LayoutParams ilp = new FrameLayout.LayoutParams(MATCH, MATCH);
            int inset = p.px(selected ? 2.5f : 1f);
            ilp.setMargins(inset, inset, inset, inset);
            swatch.addView(iv, ilp);
        }

        box.addView(swatch, new LinearLayout.LayoutParams(p.px(70f), p.px(48f)));
        TextView lbl = AppleHigUi.label(ctx, title, 11.5f, selected ? p.blue : p.secondaryLabel, selected ? 1 : 0);
        lbl.setSingleLine(true);
        lbl.setGravity(Gravity.CENTER);
        lbl.setPadding(0, p.px(4f), 0, 0);
        box.addView(lbl, new LinearLayout.LayoutParams(MATCH, WRAP));

        box.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (onSelect != null) onSelect.run();
            }
        });
        return box;
    }
}
