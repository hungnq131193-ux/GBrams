package com.bramsgboard.mod;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import android.os.SystemClock;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewParent;
import android.view.ViewTreeObserver;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import com.brams.orig.L1.q0;
import com.brams.orig.P1.O0;
import com.brams.orig.P1.U0;
import com.brams.orig.P1.b1;
import com.brams.orig.P1.g1;
import com.brams.orig.P1.h0;
import com.brams.orig.P1.x0;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Tab 1 ("Giao diện") & Push Sub-Page ("Định dạng khung & Ký tự") of GBrams 1.0.2.
 * Redesigned to strict Apple Human Interface Guidelines (iOS 17/18 Inset Grouped Settings).
 */
public final class BramsThemesUi {
    private static final int MATCH = -1;
    private static final int WRAP = -2;
    public static final int INITIAL_BATCH_SIZE = 24;

    private BramsThemesUi() {}

    public static int computeNextBatchSize(int currentShown, int totalMatched, String collId, String query) {
        if (totalMatched <= 0) return 0;
        boolean hasFilter = (collId != null && !"all".equals(collId))
                || (query != null && !query.trim().isEmpty());
        if (hasFilter) {
            return Math.min(totalMatched, Math.max(currentShown + INITIAL_BATCH_SIZE * 2, 48));
        }
        return Math.min(totalMatched, currentShown + INITIAL_BATCH_SIZE);
    }

    /** Standalone Apple HIG Theme Studio fallback if Gboard's ThemeListingFragment is ever inflated directly. */
    public static View createStandaloneThemesScrollView(final Context ctx) {
        BramsSound.warmUp(ctx);
        BramsThemes.ensurePrefs(ctx);
        BramsEffects.ensurePrefs(ctx);
        final AppleHigUi.HigPalette p = AppleHigUi.HigPalette.fromContext(ctx);

        final ScrollView scroll = new ScrollView(ctx);
        scroll.setBackground(new GBramsGlass.Backdrop(p));
        scroll.setFillViewport(true);

        LinearLayout outer = new LinearLayout(ctx);
        outer.setOrientation(LinearLayout.VERTICAL);
        int side = p.px(16);
        outer.setPadding(side, p.px(10), side, p.px(28));

        LinearLayout navCard = AppleHigUi.createInsetCard(p);
        AppleHigUi.addNavigationRow(
                p, navCard, AppleHigUi.IOS_BLUE, AppleHigUi.ICON_SLIDERS,
                "Mở toàn bộ Cài đặt GBrams",
                "Cảm giác gõ, Ánh sáng RGB & Bàn phím",
                null,
                new Runnable() {
                    @Override
                    public void run() {
                        Intent it = new Intent(ctx, BramsSettingsActivity.class);
                        it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
                        ctx.startActivity(it);
                    }
                });
        AppleHigUi.mountInsetCard(p, outer, navCard);

        populateThemesHost(null, p, BramsPrefs.get(ctx), outer, null);
        scroll.addView(outer, new FrameLayout.LayoutParams(MATCH, WRAP));
        return scroll;
    }

    public static Runnable populateThemesTab(final BramsSettingsActivity act, LinearLayout host) {
        final AppleHigUi.HigPalette p = act.hig;
        final LinearLayout sticky = act.prepareStickyTop();
        boolean isLiquid = BramsThemes.isLiquidEngine(act);
        boolean isGboard = !isLiquid && BramsThemes.isGboardEngine(act);
        boolean isMine = !isLiquid && !isGboard && BramsThemes.isMineEngine(act);

        // Pinned top 4-way Appearance Engine Switcher: Brams | Liquid | Gboard | Của tôi
        LinearLayout switcherWrap = new LinearLayout(act);
        switcherWrap.setOrientation(LinearLayout.VERTICAL);
        switcherWrap.setPadding(p.px(16), p.px(2), p.px(16), p.px(isLiquid ? 8 : 4));

        int initIdx = BramsThemes.engineIndexForId(BramsThemes.getAppearanceEngine(act));
        LinearLayout engineSeg = AppleHigUi.createSegmentedControl(
                p, BramsThemes.ENGINE_LABELS, initIdx,
                new AppleHigUi.SegmentListener() {
                    @Override
                    public void onSelect(int index) {
                        String nextId = BramsThemes.ENGINE_IDS[index];
                        if (!nextId.equals(BramsThemes.getAppearanceEngine(act))) {
                            BramsThemes.setAppearanceEngine(act, nextId);
                            act.refreshCurrentTab();
                        }
                    }
                });
        switcherWrap.addView(engineSeg, new LinearLayout.LayoutParams(MATCH, WRAP));
        sticky.addView(switcherWrap, new LinearLayout.LayoutParams(MATCH, WRAP));

        if (isLiquid) {
            act.setLiquidBackdropActive(true);
            return LiquidThemesUi.populateLiquidTab(act, host, sticky);
        } else if (isGboard) {
            act.setLiquidBackdropActive(false);
            return populateGboardStockTab(act, p, host, sticky);
        } else if (isMine) {
            act.setLiquidBackdropActive(false);
            return GBramsMineTheme.populateMineTab(act, p, host, sticky);
        } else {
            act.setLiquidBackdropActive(false);
            return populateThemesHost(act, p, act.sp, host, sticky);
        }
    }

    private static Runnable populateGboardStockTab(
            final BramsSettingsActivity act,
            final AppleHigUi.HigPalette p,
            LinearLayout host,
            LinearLayout sticky) {
        LinearLayout previewOuter = new LinearLayout(act);
        previewOuter.setOrientation(LinearLayout.VERTICAL);
        previewOuter.setPadding(p.px(16f), p.px(2f), p.px(16f), p.px(8f));

        LinearLayout previewCard = AppleHigUi.createInsetCard(p);
        previewCard.setPadding(p.px(8f), p.px(8f), p.px(8f), p.px(7f));

        final GboardStockPreviewView stockPreview = new GboardStockPreviewView(act, p.dp);
        int pvH = p.px(GBramsEnginePrefs.getBool(act, GBramsEnginePrefs.KEY_NUMBER_ROW, false) ? 186f : 164f);
        previewCard.addView(stockPreview, new LinearLayout.LayoutParams(MATCH, pvH));

        final TextView metaTv = AppleHigUi.label(act, "", 12f, p.secondaryLabel, 0);
        metaTv.setPadding(p.px(4f), p.px(5f), p.px(4f), 0);
        previewCard.addView(metaTv, new LinearLayout.LayoutParams(MATCH, WRAP));
        previewOuter.addView(previewCard, new LinearLayout.LayoutParams(MATCH, WRAP));
        sticky.addView(previewOuter, new LinearLayout.LayoutParams(MATCH, WRAP));

        GBramsEnginePrefs.ensureGboardKeyBorderSeeded(act);
        final Runnable refreshPreview = new Runnable() {
            @Override
            public void run() {
                String mode = BramsThemes.getGboardThemeMode(act);
                int mIdx = BramsThemes.gboardModeIndexForId(mode);
                String mLabel = BramsThemes.GBOARD_MODE_LABELS_VI[mIdx];
                boolean dark = BramsThemes.isActiveBramsDark(act);
                boolean border = GBramsEnginePrefs.isGboardKeyBorderEnabled(act);
                boolean dyn = android.os.Build.VERSION.SDK_INT >= 31 && BramsThemes.isGboardDynamicColor(act);
                boolean numRow = GBramsEnginePrefs.getBool(act, GBramsEnginePrefs.KEY_NUMBER_ROW, false);
                boolean sysFont = GBramsEnginePrefs.isSystemFontUnified(act);
                boolean blank = BramsThemes.isBlankKeys(act);
                int fontPct = BramsThemes.getLegendScalePct(act);
                stockPreview.updateState(dark, border, dyn, numRow, sysFont, blank, fontPct);
                metaTv.setText("Giao diện Gboard gốc  ·  " + mLabel
                        + (dark ? " (Tối)" : " (Sáng)")
                        + (border ? "  ·  Có viền phím" : "  ·  Không viền")
                        + (fontPct != 100 ? ("  ·  Chữ " + fontPct + "%") : "")
                        + (blank ? "  ·  Phím trống" : ""));
            }
        };
        refreshPreview.run();

        AppleHigUi.addSectionHeader(p, host, "Chế độ sáng / tối");
        LinearLayout modeCard = AppleHigUi.createInsetCard(p);
        LinearLayout segBox = new LinearLayout(act);
        segBox.setOrientation(LinearLayout.VERTICAL);
        segBox.setPadding(p.px(14f), p.px(12f), p.px(14f), p.px(12f));
        int curModeIdx = BramsThemes.gboardModeIndexForId(BramsThemes.getGboardThemeMode(act));
        LinearLayout modeSeg = AppleHigUi.createSegmentedControl(
                p, BramsThemes.GBOARD_MODE_LABELS_VI, curModeIdx,
                new AppleHigUi.SegmentListener() {
                    @Override
                    public void onSelect(int index) {
                        BramsThemes.setGboardThemeMode(act, BramsThemes.GBOARD_MODE_IDS[index]);
                        refreshPreview.run();
                        act.refreshLiveTestImeIfOpen();
                    }
                });
        segBox.addView(modeSeg, new LinearLayout.LayoutParams(MATCH, WRAP));
        modeCard.addView(segBox, new LinearLayout.LayoutParams(MATCH, WRAP));
        AppleHigUi.mountInsetCard(p, host, modeCard);

        AppleHigUi.addSectionHeader(p, host, "Tuỳ chọn giao diện Gboard gốc");
        LinearLayout optCard = AppleHigUi.createInsetCard(p);

        AppleHigUi.addSwitchRow(
                p, optCard, AppleHigUi.IOS_BLUE, AppleHigUi.ICON_KEYBOARD,
                "Viền phím",
                "Hiển thị khung phím bo tròn chuẩn Gboard",
                GBramsEnginePrefs.isGboardKeyBorderEnabled(act),
                new AppleHigUi.ToggleListener() {
                    @Override
                    public void onToggle(boolean checked) {
                        GBramsEnginePrefs.setGboardKeyBorderEnabled(act, checked);
                        refreshPreview.run();
                        act.refreshLiveTestImeIfOpen();
                    }
                });

        if (android.os.Build.VERSION.SDK_INT >= 31) {
            AppleHigUi.addSwitchRow(
                    p, optCard, AppleHigUi.IOS_TEAL, AppleHigUi.ICON_PALETTE,
                    "Màu linh hoạt theo hệ thống",
                    "Đồng bộ tông màu Material You từ hình nền Android 12+",
                    BramsThemes.isGboardDynamicColor(act),
                    new AppleHigUi.ToggleListener() {
                        @Override
                        public void onToggle(boolean checked) {
                            BramsThemes.setGboardDynamicColor(act, checked);
                            refreshPreview.run();
                            act.refreshLiveTestImeIfOpen();
                        }
                    });
        }

        AppleHigUi.addSliderRow(
                p, optCard, AppleHigUi.IOS_ORANGE, AppleHigUi.ICON_FONT,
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
                    }
                });

        AppleHigUi.addSwitchRow(
                p, optCard, AppleHigUi.IOS_INDIGO, AppleHigUi.ICON_FONT,
                "Phông chữ hệ thống",
                "Dùng kiểu chữ mặc định của điện thoại trên bàn phím",
                GBramsEnginePrefs.isSystemFontUnified(act),
                new AppleHigUi.ToggleListener() {
                    @Override
                    public void onToggle(boolean checked) {
                        GBramsEnginePrefs.setSystemFontUnified(act, checked);
                        refreshPreview.run();
                    }
                });

        AppleHigUi.addSwitchRow(
                p, optCard, AppleHigUi.IOS_GRAY, AppleHigUi.ICON_KEYBOARD,
                "Phím trống",
                "Ẩn toàn bộ chữ, số, ký hiệu và biểu tượng trên phím",
                BramsThemes.isBlankKeys(act),
                new AppleHigUi.ToggleListener() {
                    @Override
                    public void onToggle(boolean checked) {
                        BramsThemes.setBlankKeys(act, checked);
                        act.onSearchToggleMutated();
                        refreshPreview.run();
                    }
                });

        AppleHigUi.mountInsetCard(p, host, optCard);

        final TextView[] gpSummaryRef = new TextView[1];
        LinearLayout gpNavCard = AppleHigUi.createInsetCard(p);
        AppleHigUi.addNavigationRow(
                p, gpNavCard, AppleHigUi.IOS_PINK, AppleHigUi.ICON_MAGIC,
                "GboardPatches (Hiệu ứng & Tab ký hiệu)",
                "Màu nước, vệt sáng, chuyển động phím & thứ tự tab Emoji / GIF",
                GBramsGboardPatchesUi.isEffectsMasterEnabled(act) ? "Đang bật" : "Mở",
                new Runnable() {
                    @Override
                    public void run() {
                        act.switchToTab(2);
                    }
                });
        if (gpNavCard.getChildCount() > 0 && gpNavCard.getChildAt(gpNavCard.getChildCount() - 1) instanceof LinearLayout) {
            LinearLayout row = (LinearLayout) gpNavCard.getChildAt(gpNavCard.getChildCount() - 1);
            for (int ci = 0; ci < row.getChildCount(); ci++) {
                if (row.getChildAt(ci) instanceof TextView) {
                    gpSummaryRef[0] = (TextView) row.getChildAt(ci);
                }
            }
        }
        AppleHigUi.mountInsetCard(p, host, gpNavCard);

        AppleHigUi.addSectionFooter(
                p, host,
                "Giao diện Gboard gốc từ Google hỗ trợ tự động chuyển Sáng / Tối theo hệ thống hoặc tự chọn thủ công, tích hợp trọn bộ GboardPatches và 13 hiệu ứng đèn LED RGB tại tab Ánh sáng.");
        return new Runnable() {
            @Override
            public void run() {
                refreshPreview.run();
                if (gpSummaryRef[0] != null) {
                    gpSummaryRef[0].setText(GBramsGboardPatchesUi.isEffectsMasterEnabled(act) ? "Đang bật" : "Mở");
                }
            }
        };
    }

    public static float computeGboardPreviewRowHorizontalInset(
            int rowCols, int refLetterCols, float availW, float gapX) {
        if (rowCols <= 0 || refLetterCols <= rowCols || availW <= 0f) {
            return 0f;
        }
        float stdKw = (availW - gapX * (refLetterCols - 1)) / refLetterCols;
        if (stdKw <= 0f) return 0f;
        float usedW = rowCols * stdKw + gapX * (rowCols - 1);
        return Math.max(0f, (availW - usedW) * 0.5f);
    }

    static final class GboardStockPreviewView extends View {
        private final float dp;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint cushionPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint rimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF tmp = new RectF();
        private final RectF inner = new RectF();
        private boolean dark;
        private boolean keyBorder = true;
        private boolean dynamicColor;
        private boolean numberRow;
        private boolean systemFont;
        private boolean blankKeys;
        private int legendScalePct = 100;
        private int pressedRow = -1;
        private int pressedCol = -1;
        private float tapX = -1f;
        private float tapY = -1f;
        private long tapAtMs = 0L;
        private long activeSinceMs = SystemClock.uptimeMillis();
        private boolean running = false;

        private final Runnable animTick = new Runnable() {
            @Override
            public void run() {
                if (!running || !isShown()) return;
                invalidate();
                long now = SystemClock.uptimeMillis();
                String mode = BramsEffects.getRgbMode(getContext());
                boolean animatedMode = !"off".equals(mode) && !"static".equals(mode);
                boolean tapAlive = (tapAtMs > 0L) && (now - tapAtMs < 760L);
                if ((animatedMode && (now - activeSinceMs <= 12_000L)) || tapAlive) {
                    postDelayed(this, 33L);
                }
            }
        };

        GboardStockPreviewView(Context ctx, float dp) {
            super(ctx);
            this.dp = dp;
            glowPaint.setStyle(Paint.Style.STROKE);
            cushionPaint.setStyle(Paint.Style.STROKE);
            rimPaint.setStyle(Paint.Style.STROKE);
            textPaint.setTextAlign(Paint.Align.CENTER);
            syncFromContext();
        }

        void syncFromContext() {
            Context ctx = getContext();
            if (ctx == null) return;
            boolean d = BramsThemes.isActiveBramsDark(ctx);
            boolean b = GBramsEnginePrefs.isGboardKeyBorderEnabled(ctx);
            boolean dyn = android.os.Build.VERSION.SDK_INT >= 31 && BramsThemes.isGboardDynamicColor(ctx);
            boolean num = GBramsEnginePrefs.getBool(ctx, GBramsEnginePrefs.KEY_NUMBER_ROW, false);
            boolean sf = GBramsEnginePrefs.isSystemFontUnified(ctx);
            boolean bk = BramsThemes.isBlankKeys(ctx);
            int pct = BramsThemes.getLegendScalePct(ctx);
            updateState(d, b, dyn, num, sf, bk, pct);
        }

        void updateState(
                boolean dark, boolean border, boolean dynamic,
                boolean numRow, boolean sysFont, boolean blank, int fontScalePct) {
            this.dark = dark;
            this.keyBorder = border;
            this.dynamicColor = dynamic;
            this.numberRow = numRow;
            this.systemFont = sysFont;
            this.blankKeys = blank;
            this.legendScalePct = Math.max(75, Math.min(130, fontScalePct));
            textPaint.setTypeface(BramsResContext.resolveKeyboardTypeface(getContext(), sysFont, 400));
            wakePreview();
        }

        void wakePreview() {
            activeSinceMs = SystemClock.uptimeMillis();
            running = true;
            removeCallbacks(animTick);
            invalidate();
            postDelayed(animTick, 33L);
        }

        void pulseCenterTap() {
            int w = getWidth();
            int h = getHeight();
            tapX = w > 0 ? (w * 0.5f) : (160f * dp);
            tapY = h > 0 ? (h * 0.48f) : (80f * dp);
            tapAtMs = SystemClock.uptimeMillis();
            wakePreview();
        }

        @Override
        protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            wakePreview();
        }

        @Override
        protected void onDetachedFromWindow() {
            running = false;
            removeCallbacks(animTick);
            super.onDetachedFromWindow();
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            if (event == null) return false;
            int act = event.getActionMasked();
            if (act == MotionEvent.ACTION_DOWN || act == MotionEvent.ACTION_MOVE) {
                tapX = event.getX();
                tapY = event.getY();
                tapAtMs = SystemClock.uptimeMillis();
                String[][] rows = LiquidThemesUi.LiquidGlassRgbPreviewView.resolvePreviewRows(numberRow);
                int w = getWidth();
                int h = getHeight();
                if (w > 0 && h > 0 && rows.length > 0) {
                    float padH = dp * 5f;
                    float padV = dp * 6f;
                    float gapX = dp * 4.2f;
                    float availW = w - padH * 2f;
                    float rowH = (h - padV * 2f) / rows.length;
                    int r = Math.max(0, Math.min(rows.length - 1, (int) ((event.getY() - padV) / Math.max(1f, rowH))));
                    int cols = rows[r].length;
                    boolean nineLetters = cols == 9 && isAllSingleLetterRow(rows[r]);
                    float rowInset = nineLetters ? computeGboardPreviewRowHorizontalInset(9, 10, availW, gapX) : 0f;
                    float rowSpan = Math.max(1f, availW - rowInset * 2f);
                    int c = Math.max(0, Math.min(cols - 1, (int) (((event.getX() - padH - rowInset) / rowSpan) * cols)));
                    if (r != pressedRow || c != pressedCol) {
                        pressedRow = r;
                        pressedCol = c;
                        if (act == MotionEvent.ACTION_DOWN) {
                            BramsSound.playFx(getContext(), BramsSound.FX_KEYCAP);
                        }
                    }
                }
                wakePreview();
                return true;
            }
            if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL) {
                pressedRow = -1;
                pressedCol = -1;
                wakePreview();
                return true;
            }
            return super.onTouchEvent(event);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            int w = getWidth();
            int h = getHeight();
            if (w <= 0 || h <= 0) return;
            Context ctx = getContext();
            long now = SystemClock.uptimeMillis();

            int bgCol = dark ? (dynamicColor ? 0xFF171C23 : 0xFF1B1B1F)
                    : (dynamicColor ? 0xFFE9EFF8 : 0xFFECEEF4);
            int keyCol = dark ? (dynamicColor ? 0xFF2B313B : 0xFF303136)
                    : 0xFFFFFFFF;
            int fnCol = dark ? (dynamicColor ? 0xFF212731 : 0xFF24262B)
                    : (dynamicColor ? 0xFFD2DDF0 : 0xFFD5DAE4);
            int enterCol = dark ? 0xFFA8C7FA : 0xFF1B6EF3;
            int enterTxtCol = dark ? 0xFF062E6F : 0xFFFFFFFF;
            int labelCol = dark ? 0xFFE3E2E6 : 0xFF1B1B1F;
            int pressCol = dark ? 0xFF44474F : 0xFFDCE1EC;

            String rgbMode = BramsEffects.getRgbMode(ctx);
            int rgbColor = BramsEffects.getRgbColor(ctx);
            int rgbSpeed = BramsEffects.getRgbSpeed(ctx);
            int bl = BramsEffects.getBacklight(ctx);
            boolean pressColorOn = BramsEffects.isPressColorOn(ctx);
            int customPressCol = BramsThemes.resolvePressColorForContext(ctx, enterCol);

            tmp.set(0f, 0f, w, h);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(bgCol);
            canvas.drawRoundRect(tmp, dp * 11f, dp * 11f, paint);

            String[][] rows = LiquidThemesUi.LiquidGlassRgbPreviewView.resolvePreviewRows(numberRow);
            float padH = dp * 5f;
            float padV = dp * 6f;
            float gapX = dp * 4.2f;
            float gapY = dp * 5.2f;
            float availW = w - padH * 2f;
            float innerH = Math.max(1f, h - padV * 2f);
            float rowH = (h - padV * 2f - gapY * (rows.length - 1)) / rows.length;
            float rad = dp * 7.5f;

            for (int r = 0; r < rows.length; r++) {
                String[] row = rows[r];
                float totalWeight = 0f;
                for (int c = 0; c < row.length; c++) {
                    totalWeight += keyWeight(row[c]);
                }
                boolean nineLetters = row.length == 9 && isAllSingleLetterRow(row);
                float rowInset = nineLetters ? computeGboardPreviewRowHorizontalInset(9, 10, availW, gapX) : 0f;
                float top = padV + r * (rowH + gapY);
                float curX = padH + rowInset;
                float usableRowW = (availW - rowInset * 2f) - gapX * (row.length - 1);
                for (int c = 0; c < row.length; c++) {
                    String lbl = row[c];
                    float kw = usableRowW * (keyWeight(lbl) / totalWeight);
                    tmp.set(curX, top, curX + kw, top + rowH);
                    boolean isEnter = "⏎".equals(lbl);
                    boolean isSpace = "space".equalsIgnoreCase(lbl) || "GBrams".equalsIgnoreCase(lbl) || lbl.length() > 4;
                    boolean isFn = !isSpace && !isEnter && (lbl.length() > 1 || "⇧".equals(lbl) || "⌫".equals(lbl));
                    boolean isPill = isEnter || "?123".equals(lbl);
                    boolean isPressed = (r == pressedRow && c == pressedCol);
                    float keyRad = isPill ? (Math.min(kw, rowH) * 0.5f) : rad;

                    if (keyBorder || isEnter || isSpace || isPressed) {
                        paint.setColor(isPressed ? pressCol : (isEnter ? enterCol : (isFn ? fnCol : keyCol)));
                        if (!dark && keyBorder && !isEnter && !isPressed) {
                            paint.setShadowLayer(dp * 0.8f, 0f, dp * 0.7f, 0x22000000);
                        } else {
                            paint.setShadowLayer(0f, 0f, 0f, 0);
                        }
                        canvas.drawRoundRect(tmp, keyRad, keyRad, paint);
                        paint.setShadowLayer(0f, 0f, 0f, 0);
                    }

                    float cx = tmp.centerX();
                    float cy = tmp.centerY();
                    float tapAge = (tapAtMs > 0L) ? (now - tapAtMs) : 9999f;
                    float dist = (tapX >= 0f) ? (float) Math.hypot(cx - tapX, cy - tapY) : 9999f;
                    float pressMix = isPressed
                            ? 1f
                            : ((tapAge >= 0f && tapAge < 420f && dist < kw * 0.85f) ? (1f - tapAge / 420f) : 0f);
                    float react = pressMix;
                    if ("ripple".equals(rgbMode) && tapAge >= 0f && tapAge < 740f) {
                        float prog = tapAge / 740f;
                        float ring = 1f - Math.abs(dist - prog * availW) / Math.max(24f, availW * 0.25f);
                        if (ring > 0f) react = Math.max(react, ring * (1f - prog));
                    } else if ("reactive".equals(rgbMode) && tapAge >= 900f) {
                        int autoIdx = (int) ((now / 460L) % 10L);
                        if (r == (numberRow ? 1 : 0) && c == autoIdx) react = 1f - ((now % 460L) / 460f);
                    }

                    int kRgb = com.liquidglass.kb.LiquidBridge.computeLiquidKeyRgbColor(
                            rgbMode, rgbColor, rgbSpeed, bl, cx, cy, padH, padV, availW, innerH, react, now);
                    float nx = (cx - padH) / Math.max(1f, availW);
                    float ny = (cy - padV) / Math.max(1f, innerH);
                    float inten = com.liquidglass.kb.LiquidBridge.computeLiquidKeyRgbIntensity(
                            rgbMode, rgbSpeed, bl, nx, ny, react, now);
                    if (pressColorOn && pressMix > 0.02f) {
                        kRgb = BramsEffects.lerpColor(pressMix * 0.88f, kRgb, customPressCol);
                        inten = Math.max(inten, pressMix * 0.95f);
                    }

                    boolean rgbOn = !"off".equals(rgbMode);
                    if (inten > 0.02f && (rgbOn || (pressColorOn && pressMix > 0.02f))) {
                        String previewKind = isEnter ? "enter" : (isSpace ? "space" : (isFn ? "shift" : "key"));
                        boolean hasCapSurface = keyBorder || isEnter || isSpace;
                        com.liquidglass.kb.LiquidBridge.drawStockGboardKeyLighting(
                                canvas, tmp, keyRad, dp, dark,
                                keyBorder, previewKind, hasCapSurface,
                                rgbOn, pressColorOn,
                                kRgb, inten, pressMix,
                                paint, glowPaint, cushionPaint, rimPaint, inner);
                    }

                    if (!blankKeys) {
                        String drawTxt = isSpace ? "Tiếng Việt" : lbl;
                        textPaint.setColor(isEnter ? enterTxtCol : labelCol);
                        float fontMul = legendScalePct / 100.0f;
                        textPaint.setTextSize(dp * fontMul * (isSpace ? 11.5f : (lbl.length() > 1 ? 10.8f : 14.5f)));
                        Paint.FontMetrics fm = textPaint.getFontMetrics();
                        float baseline = tmp.centerY() - (fm.ascent + fm.descent) * 0.5f;
                        canvas.drawText(drawTxt, tmp.centerX(), baseline, textPaint);
                    }

                    curX += kw + gapX;
                }
            }
        }

        private static boolean isAllSingleLetterRow(String[] row) {
            if (row == null || row.length == 0) return false;
            for (int i = 0; i < row.length; i++) {
                if (row[i] == null || row[i].length() != 1 || !Character.isLetter(row[i].charAt(0))) {
                    return false;
                }
            }
            return true;
        }

        private static float keyWeight(String lbl) {
            if (lbl == null) return 1f;
            if ("space".equalsIgnoreCase(lbl) || "GBrams".equalsIgnoreCase(lbl) || lbl.length() > 4) return 4.6f;
            if ("?123".equals(lbl) || "⏎".equals(lbl) || "⇧".equals(lbl) || "⌫".equals(lbl)) return 1.45f;
            return 1f;
        }
    }

    public static b1 buildFullPreviewLayoutPure(
            boolean numberRow, boolean showComma, boolean showPeriod, int switchKeyMode) {
        g1.a.getClass();
        List<String> langs = (switchKeyMode == 0)
                ? Arrays.asList("vi", "en")
                : Collections.singletonList("vi");
        List<String> emojiPopup = (switchKeyMode == 1)
                ? Collections.<String>emptyList()
                : null;
        b1 base = g1.s(numberRow, h0.h, "qwerty", langs, emojiPopup);
        if (base == null) {
            return g1.B(numberRow, false);
        }
        b1 filtered = g1.F(base, showComma, showPeriod);
        return filtered != null ? filtered : base;
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    public static b1 toBlankPreviewLayout(b1 base, boolean blankKeys) {
        if (base == null || !blankKeys || base.a == null) {
            return base;
        }
        ArrayList outRows = new ArrayList(base.a.size());
        boolean changed = false;
        for (int i = 0, n = base.a.size(); i < n; i++) {
            Object rowObj = base.a.get(i);
            if (rowObj instanceof com.brams.orig.P1.A1) {
                com.brams.orig.P1.A1 row = (com.brams.orig.P1.A1) rowObj;
                List keys = row.a;
                ArrayList blankKeysList = new ArrayList(keys != null ? keys.size() : 0);
                if (keys != null) {
                    for (int k = 0, kn = keys.size(); k < kn; k++) {
                        Object ko = keys.get(k);
                        if (ko instanceof com.brams.orig.P1.y0) {
                            blankKeysList.add(BramsThemes.toBlankBramsKeyDef((com.brams.orig.P1.y0) ko));
                        } else {
                            blankKeysList.add(ko);
                        }
                    }
                }
                outRows.add(new com.brams.orig.P1.A1(blankKeysList, row.b));
                changed = true;
            } else {
                outRows.add(rowObj);
            }
        }
        return changed ? new b1(outRows, base.b, base.c) : base;
    }

    public static b1 buildFullPreviewLayout(Context ctx) {
        if (ctx == null) {
            return buildFullPreviewLayoutPure(false, true, true, 0);
        }
        boolean numRow = GBramsEnginePrefs.getBool(ctx, GBramsEnginePrefs.KEY_NUMBER_ROW, false);
        boolean showComma = GBramsEnginePrefs.getBool(ctx, GBramsEnginePrefs.KEY_COMMA, true);
        boolean showPeriod = GBramsEnginePrefs.getBool(ctx, GBramsEnginePrefs.KEY_PERIOD, true);
        int swMode = GBramsEnginePrefs.getSwitchKeyMode(ctx);
        b1 built = buildFullPreviewLayoutPure(numRow, showComma, showPeriod, swMode);
        return toBlankPreviewLayout(built, BramsThemes.isBlankKeys(ctx));
    }

    static BramsCanvasView createInteractivePreviewCard(
            final AppleHigUi.HigPalette p, LinearLayout host,
            String themeId, String modeStr, final TextView[] metaOut, boolean pinnedDock) {
        final Context ctx = p.ctx;
        if (!pinnedDock) {
            AppleHigUi.addSectionHeader(p, host, "Xem trước trực tiếp");
        }

        LinearLayout outerWrap = host;
        if (pinnedDock) {
            outerWrap = new LinearLayout(ctx);
            outerWrap.setOrientation(LinearLayout.VERTICAL);
            outerWrap.setPadding(p.px(16), p.px(2), p.px(16), p.px(8));
            host.addView(outerWrap, new LinearLayout.LayoutParams(MATCH, WRAP));
        }

        LinearLayout liveCard = AppleHigUi.createInsetCard(p);
        liveCard.setPadding(p.px(8), p.px(8), p.px(8), p.px(7));

        FrameLayout previewClip = new FrameLayout(ctx);
        GradientDrawable pClipBg = new GradientDrawable();
        pClipBg.setCornerRadius(p.dp * 9f);
        pClipBg.setColor(0x00000000);
        previewClip.setBackground(pClipBg);
        previewClip.setClipToOutline(true);

        final BramsCanvasView livePreview = new BramsCanvasView(ctx);
        livePreview.setLayout(buildFullPreviewLayout(ctx));
        livePreview.setPreviewToolbar(false);
        livePreview.setHeightPercent(pinnedDock ? 72 : 78);
        livePreview.setSpaceLabel(BramsThemes.isBlankKeys(ctx) ? "" : "GBrams");
        BramsThemes.applySettingsToBramsView(ctx, livePreview, themeId, modeStr, false);
        attachInteractivePreviewTouch(ctx, livePreview);

        previewClip.addView(livePreview, new FrameLayout.LayoutParams(MATCH, WRAP));
        liveCard.addView(previewClip, new LinearLayout.LayoutParams(MATCH, WRAP));

        String caption = pinnedDock
                ? ("Xem trước  ·  " + BramsThemes.summaryText(ctx))
                : BramsThemes.summaryText(ctx);
        TextView liveMeta = AppleHigUi.label(ctx, caption, 11.5f, p.secondaryLabel, 0);
        liveMeta.setSingleLine(true);
        liveMeta.setEllipsize(android.text.TextUtils.TruncateAt.END);
        liveMeta.setGravity(Gravity.CENTER);
        liveMeta.setPadding(0, p.px(6), 0, p.px(1));
        liveCard.addView(liveMeta, new LinearLayout.LayoutParams(MATCH, WRAP));
        if (metaOut != null && metaOut.length > 0) metaOut[0] = liveMeta;

        if (pinnedDock) {
            outerWrap.addView(liveCard, new LinearLayout.LayoutParams(MATCH, WRAP));
        } else {
            AppleHigUi.mountInsetCard(p, outerWrap, liveCard);
        }
        return livePreview;
    }

    private static Runnable populateThemesHost(
            final BramsSettingsActivity actOrNull,
            final AppleHigUi.HigPalette p,
            final SharedPreferences sp,
            final LinearLayout host,
            final LinearLayout existingStickyOrNull) {
        final Context ctx = p.ctx;
        final float dp = p.dp;

        final String[] selectedTheme = {BramsThemes.getThemeId(ctx)};
        final String[] selectedMode = {BramsThemes.getThemeMode(ctx)};
        final String[] selectedShape = {BramsThemes.getKeycapId(ctx)};
        final String[] selectedColl = {"all"};
        final String[] searchQuery = {""};
        final ArrayList<ThemeCardHolder> activeCards = new ArrayList<ThemeCardHolder>(240);

        // 1. Live Interactive 3D Keyboard Preview (pinned in BramsSettingsActivity.stickyTopHost above ScrollView!)
        final boolean isPinned = (actOrNull != null);
        final LinearLayout previewTarget = isPinned
                ? (existingStickyOrNull != null ? existingStickyOrNull : actOrNull.prepareStickyTop())
                : host;
        final TextView[] metaRef = new TextView[1];
        final BramsCanvasView livePreview = createInteractivePreviewCard(
                p, previewTarget, selectedTheme[0], selectedMode[0], metaRef, isPinned);

        final Runnable syncLivePreview = new Runnable() {
            @Override
            public void run() {
                livePreview.setLayout(buildFullPreviewLayout(ctx));
                livePreview.setSpaceLabel(BramsThemes.isBlankKeys(ctx) ? "" : "GBrams");
                BramsThemes.applySettingsToBramsView(ctx, livePreview, selectedTheme[0], selectedMode[0], true);
                livePreview.invalidate();
                if (metaRef[0] != null) {
                    metaRef[0].setText(isPinned
                            ? ("Xem trước  ·  " + BramsThemes.summaryText(ctx))
                            : BramsThemes.summaryText(ctx));
                }
            }
        };

        final Runnable invalidateVisibleThumbs = new Runnable() {
            @Override
            public void run() {
                for (int i = 0; i < activeCards.size(); i++) {
                    activeCards.get(i).thumb.onParamsChanged(selectedMode[0], selectedShape[0]);
                }
            }
        };

        // 2. Unified Display Mode + Keycap Profile + Push Frame/Typography Card (Apple HIG Inset Grouped)
        AppleHigUi.addSectionHeader(p, host, "Hiển thị & Kiểu dáng phím");
        LinearLayout styleCard = AppleHigUi.createInsetCard(p);

        // 2a. 4-Segment Apple UISegmentedControl: Tự động | Sáng | Tối | OLED
        LinearLayout modeBox = new LinearLayout(ctx);
        modeBox.setOrientation(LinearLayout.VERTICAL);
        modeBox.setPadding(p.px(16f), p.px(11f), p.px(14f), p.px(12f));
        TextView modeTitle = AppleHigUi.label(ctx, "Chế độ sáng / tối", 15f, p.label, 1);
        modeTitle.setPadding(0, 0, 0, p.px(8f));
        modeBox.addView(modeTitle);

        int initModeIdx = 0;
        for (int i = 0; i < BramsThemes.MODE_IDS.length; i++) {
            if (BramsThemes.MODE_IDS[i].equals(selectedMode[0])) {
                initModeIdx = i;
                break;
            }
        }
        LinearLayout modeSeg = AppleHigUi.createSegmentedControl(
                p, BramsThemes.MODE_LABELS_VI, initModeIdx,
                new AppleHigUi.SegmentListener() {
                    @Override
                    public void onSelect(int index) {
                        selectedMode[0] = BramsThemes.MODE_IDS[index];
                        BramsThemes.setThemeMode(ctx, selectedMode[0]);
                        syncLivePreview.run();
                        invalidateVisibleThumbs.run();
                    }
                });
        modeBox.addView(modeSeg, new LinearLayout.LayoutParams(MATCH, WRAP));
        styleCard.addView(modeBox, new LinearLayout.LayoutParams(MATCH, WRAP));

        // 2b. 18 Authentic Keycap Profiles (Horizontal Apple Pill Strip)
        AppleHigUi.addInsetSeparator(p, styleCard, false);
        LinearLayout shapeBox = new LinearLayout(ctx);
        shapeBox.setOrientation(LinearLayout.VERTICAL);
        shapeBox.setPadding(0, p.px(10f), 0, p.px(11f));

        TextView shapeTitle = AppleHigUi.label(ctx, "Dáng nắp phím (18 kiểu)", 15f, p.label, 1);
        shapeTitle.setPadding(p.px(16f), 0, p.px(16f), p.px(8f));
        shapeBox.addView(shapeTitle);

        HorizontalScrollView shapeScroll = new HorizontalScrollView(ctx);
        shapeScroll.setHorizontalScrollBarEnabled(false);
        shapeScroll.setClipToPadding(false);
        shapeScroll.setPadding(p.px(16f), 0, p.px(16f), 0);

        LinearLayout shapeRow = new LinearLayout(ctx);
        shapeRow.setOrientation(LinearLayout.HORIZONTAL);
        final int shapeCount = BramsThemeCatalog.SHAPE_IDS.length;
        final TextView[] shapeBtns = new TextView[shapeCount];

        final Runnable refreshShapeUi = new Runnable() {
            @Override
            public void run() {
                for (int i = 0; i < shapeCount; i++) {
                    boolean sel = BramsThemeCatalog.SHAPE_IDS[i].equals(selectedShape[0]);
                    AppleHigUi.paintChip(p, shapeBtns[i], sel);
                }
            }
        };

        for (int i = 0; i < shapeCount; i++) {
            final String sid = BramsThemeCatalog.SHAPE_IDS[i];
            TextView btn = AppleHigUi.label(ctx, BramsThemeCatalog.SHAPE_NAMES[i], 13f, p.label, 0);
            btn.setPadding(p.px(13f), p.px(7f), p.px(13f), p.px(7f));
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(WRAP, WRAP);
            if (i > 0) slp.leftMargin = p.px(6f);
            btn.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    selectedShape[0] = sid;
                    BramsThemes.setKeycapId(ctx, sid);
                    BramsSound.playFx(ctx, BramsSound.FX_KEYCAP);
                    refreshShapeUi.run();
                    syncLivePreview.run();
                    invalidateVisibleThumbs.run();
                }
            });
            shapeBtns[i] = btn;
            shapeRow.addView(btn, slp);
        }
        refreshShapeUi.run();
        shapeScroll.addView(shapeRow, new FrameLayout.LayoutParams(WRAP, WRAP));
        shapeBox.addView(shapeScroll, new LinearLayout.LayoutParams(MATCH, WRAP));
        styleCard.addView(shapeBox, new LinearLayout.LayoutParams(MATCH, WRAP));

        // 2c. Push Sub-Page Rows: Nắp phím tuỳ chỉnh (Brams Custom Keycaps) & Định dạng khung & Ký tự
        final String customKeysSub = BramsCustomKeysUi.currentSummary(ctx);
        final TextView[] customKeysRightRef = new TextView[1];
        if (actOrNull != null) {
            customKeysRightRef[0] = AppleHigUi.addNavigationRow(
                    p, styleCard, AppleHigUi.IOS_PURPLE, AppleHigUi.ICON_PUZZLE,
                    "Nắp phím tuỳ chỉnh",
                    "83 mẫu 3D mở khoá sẵn (Shift, ?123, Enter, Xoá)",
                    customKeysSub,
                    new Runnable() {
                        @Override
                        public void run() {
                            actOrNull.openSubPage("Giao diện", "Nắp phím tuỳ chỉnh", new BramsSettingsActivity.SubPageBuilder() {
                                @Override
                                public void populate(BramsSettingsActivity act, LinearLayout subHost) {
                                    BramsCustomKeysUi.populateCustomKeysPage(act, subHost);
                                }
                            });
                        }
                    });
        }

        final String tuningRight = "Chữ " + BramsThemes.getLegendScalePct(ctx) + "%";
        final TextView[] tuningRightRef = new TextView[1];
        if (actOrNull != null) {
            tuningRightRef[0] = AppleHigUi.addNavigationRow(
                    p, styleCard, AppleHigUi.IOS_INDIGO, AppleHigUi.ICON_SLIDERS,
                    "Định dạng khung & Ký tự",
                    "Bo góc, khoảng cách phím, cỡ chữ & phông chữ",
                    tuningRight,
                    new Runnable() {
                        @Override
                        public void run() {
                            actOrNull.openSubPage("Giao diện", "Khung & Ký tự", new BramsSettingsActivity.SubPageBuilder() {
                                @Override
                                public void populate(BramsSettingsActivity act, LinearLayout subHost) {
                                    populateFrameTypographySubPage(act, act.hig, act.sp, subHost);
                                }
                            });
                        }
                    });
        } else {
            attachInlineFrameControls(p, sp, styleCard, syncLivePreview);
        }

        AppleHigUi.mountInsetCard(p, host, styleCard);

        // 3. BỘ SƯU TẬP CHỦ ĐỀ (236) — Apple Spotlight Search + Collection Pills + 2-Column Grid
        AppleHigUi.addSectionHeader(p, host, "Bộ sưu tập chủ đề (" + BramsThemeCatalog.COUNT + ")");

        LinearLayout searchCard = AppleHigUi.createInsetCard(p);
        searchCard.setPadding(p.px(12f), p.px(10f), p.px(12f), p.px(10f));

        // iOS Spotlight Search Pill
        LinearLayout searchPill = new LinearLayout(ctx);
        searchPill.setOrientation(LinearLayout.HORIZONTAL);
        searchPill.setGravity(Gravity.CENTER_VERTICAL);
        GradientDrawable spBg = new GradientDrawable();
        spBg.setCornerRadius(dp * 16f);
        spBg.setColor(p.tertiary);
        searchPill.setBackground(spBg);
        searchPill.setPadding(p.px(10f), p.px(2f), p.px(8f), p.px(2f));

        AppleHigUi.VectorGlyphView magIcon = new AppleHigUi.VectorGlyphView(ctx, AppleHigUi.ICON_SEARCH, p.secondaryLabel);
        LinearLayout.LayoutParams milp = new LinearLayout.LayoutParams(p.px(16f), p.px(16f));
        milp.rightMargin = p.px(8f);
        searchPill.addView(magIcon, milp);

        final EditText searchBox = new EditText(ctx);
        searchBox.setHint("Tìm chủ đề (Braun, Morph, Supimpa, OLED, Pocket…)");
        searchBox.setTextColor(p.label);
        searchBox.setHintTextColor(p.secondaryLabel);
        searchBox.setTextSize(14.5f);
        searchBox.setSingleLine(true);
        searchBox.setBackground(null);
        searchBox.setPadding(0, p.px(7f), 0, p.px(7f));
        searchPill.addView(searchBox, new LinearLayout.LayoutParams(0, WRAP, 1f));

        final TextView clearBtn = AppleHigUi.label(ctx, "×", 18f, p.secondaryLabel, 1);
        clearBtn.setPadding(p.px(8f), 0, p.px(4f), 0);
        clearBtn.setVisibility(View.GONE);
        clearBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                searchBox.setText("");
            }
        });
        searchPill.addView(clearBtn, new LinearLayout.LayoutParams(WRAP, WRAP));
        searchCard.addView(searchPill, new LinearLayout.LayoutParams(MATCH, WRAP));

        HorizontalScrollView chipScroll = new HorizontalScrollView(ctx);
        chipScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout chipRow = new LinearLayout(ctx);
        chipRow.setOrientation(LinearLayout.HORIZONTAL);
        chipRow.setPadding(0, p.px(10f), 0, p.px(2f));
        chipScroll.addView(chipRow, new FrameLayout.LayoutParams(WRAP, WRAP));
        searchCard.addView(chipScroll, new LinearLayout.LayoutParams(MATCH, WRAP));

        AppleHigUi.mountInsetCard(p, host, searchCard);

        // 4. 2-Column Lazy-Loaded Pixel-Accurate Theme Grid
        final LinearLayout gridContainer = new LinearLayout(ctx);
        gridContainer.setOrientation(LinearLayout.VERTICAL);
        gridContainer.setPadding(0, p.px(6f), 0, p.px(18f));
        host.addView(gridContainer, new LinearLayout.LayoutParams(MATCH, WRAP));

        final Runnable updateBorders = new Runnable() {
            @Override
            public void run() {
                for (int i = 0; i < activeCards.size(); i++) {
                    activeCards.get(i).bindSelected(p, selectedTheme[0]);
                }
            }
        };

        final ArrayList<Integer> matchedIndices = new ArrayList<Integer>(236);
        final int[] renderedCount = {0};
        final boolean[] scrollPumpScheduled = {false};
        final Runnable[] appendNextBatchRef = new Runnable[1];

        final Runnable onThemePicked = new Runnable() {
            @Override
            public void run() {
                updateBorders.run();
                syncLivePreview.run();
            }
        };

        final Runnable pumpVisibleThumbs = new Runnable() {
            @Override
            public void run() {
                scrollPumpScheduled[0] = false;
                if (renderedCount[0] < matchedIndices.size() && appendNextBatchRef[0] != null) {
                    int n = gridContainer.getChildCount();
                    if (n > 0) {
                        View tail = gridContainer.getChildAt(Math.max(0, n - 3));
                        Rect r = new Rect();
                        if (tail != null && tail.getLocalVisibleRect(r)) {
                            appendNextBatchRef[0].run();
                        }
                    }
                }
                for (int i = 0; i < activeCards.size(); i++) {
                    activeCards.get(i).thumb.pumpIfVisible();
                }
            }
        };

        appendNextBatchRef[0] = new Runnable() {
            @Override
            public void run() {
                int total = matchedIndices.size();
                if (renderedCount[0] >= total) return;
                String q = searchQuery[0].trim().toLowerCase(Locale.ROOT);
                int targetEnd = computeNextBatchSize(renderedCount[0], total, selectedColl[0], q);
                for (int i = renderedCount[0]; i < targetEnd; i += 2) {
                    LinearLayout row = new LinearLayout(ctx);
                    row.setOrientation(LinearLayout.HORIZONTAL);
                    LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(MATCH, WRAP);
                    rlp.bottomMargin = p.px(10f);

                    ThemeCardHolder left = createThemeCard(
                            p, matchedIndices.get(i).intValue(),
                            selectedTheme, selectedMode, selectedShape, onThemePicked);
                    left.bindSelected(p, selectedTheme[0]);
                    activeCards.add(left);
                    LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(0, WRAP, 1f);
                    llp.rightMargin = p.px(5f);
                    row.addView(left.root, llp);

                    if (i + 1 < total) {
                        ThemeCardHolder right = createThemeCard(
                                p, matchedIndices.get(i + 1).intValue(),
                                selectedTheme, selectedMode, selectedShape, onThemePicked);
                        right.bindSelected(p, selectedTheme[0]);
                        activeCards.add(right);
                        LinearLayout.LayoutParams rglp = new LinearLayout.LayoutParams(0, WRAP, 1f);
                        rglp.leftMargin = p.px(5f);
                        row.addView(right.root, rglp);
                        if (i + 1 >= targetEnd) targetEnd = i + 2;
                    } else {
                        View spacer = new View(ctx);
                        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(0, 1, 1f);
                        slp.leftMargin = p.px(5f);
                        row.addView(spacer, slp);
                    }
                    gridContainer.addView(row, rlp);
                }
                renderedCount[0] = Math.min(total, targetEnd);
            }
        };

        host.getViewTreeObserver().addOnScrollChangedListener(new ViewTreeObserver.OnScrollChangedListener() {
            @Override
            public void onScrollChanged() {
                if (!scrollPumpScheduled[0]) {
                    scrollPumpScheduled[0] = true;
                    host.postOnAnimation(pumpVisibleThumbs);
                }
            }
        });

        final Runnable rebuildGrid = new Runnable() {
            @Override
            public void run() {
                gridContainer.removeAllViews();
                activeCards.clear();
                matchedIndices.clear();
                renderedCount[0] = 0;
                String q = searchQuery[0].trim().toLowerCase(Locale.ROOT);
                String coll = selectedColl[0];

                for (int i = 0; i < BramsThemeCatalog.COUNT; i++) {
                    if (!"all".equals(coll) && !BramsThemeCatalog.THEME_COLLS[i].equals(coll)) {
                        continue;
                    }
                    if (!q.isEmpty()) {
                        String nm = BramsThemeCatalog.NAMES[i].toLowerCase(Locale.ROOT);
                        String id = BramsThemeCatalog.IDS[i].toLowerCase(Locale.ROOT);
                        if (!nm.contains(q) && !id.contains(q)) continue;
                    }
                    matchedIndices.add(Integer.valueOf(i));
                }

                if (matchedIndices.isEmpty()) {
                    TextView empty = AppleHigUi.label(ctx, "Không tìm thấy chủ đề phù hợp.", 14.5f, p.secondaryLabel, 0);
                    empty.setGravity(Gravity.CENTER);
                    empty.setPadding(0, p.px(28f), 0, p.px(28f));
                    gridContainer.addView(empty, new LinearLayout.LayoutParams(MATCH, WRAP));
                    return;
                }

                appendNextBatchRef[0].run();
                gridContainer.post(pumpVisibleThumbs);
            }
        };

        final int totalColls = BramsThemeCatalog.COLL_IDS.length + 1;
        final String[] chipIds = new String[totalColls];
        final TextView[] chipViews = new TextView[totalColls];
        chipIds[0] = "all";
        for (int i = 0; i < BramsThemeCatalog.COLL_IDS.length; i++) {
            chipIds[i + 1] = BramsThemeCatalog.COLL_IDS[i];
        }

        final Runnable refreshChips = new Runnable() {
            @Override
            public void run() {
                for (int i = 0; i < totalColls; i++) {
                    boolean sel = chipIds[i].equals(selectedColl[0]);
                    AppleHigUi.paintChip(p, chipViews[i], sel);
                }
            }
        };

        final int[] collCounts = computeCollectionCounts();
        for (int i = 0; i < totalColls; i++) {
            final String cid = chipIds[i];
            int count = (i == 0) ? BramsThemeCatalog.COUNT : collCounts[i - 1];
            String label = (i == 0 ? "Tất cả" : BramsThemeCatalog.COLL_NAMES[i - 1]) + " (" + count + ")";
            TextView chip = AppleHigUi.label(ctx, label, 12.5f, p.label, 0);
            chip.setPadding(p.px(12f), p.px(7f), p.px(12f), p.px(7f));
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(WRAP, WRAP);
            if (i > 0) clp.leftMargin = p.px(6f);
            chip.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    selectedColl[0] = cid;
                    BramsSound.playFx(ctx, BramsSound.FX_SWITCH);
                    refreshChips.run();
                    rebuildGrid.run();
                }
            });
            chipViews[i] = chip;
            chipRow.addView(chip, clp);
        }
        refreshChips.run();

        searchBox.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override
            public void afterTextChanged(Editable s) {
                String val = s != null ? s.toString() : "";
                searchQuery[0] = val;
                clearBtn.setVisibility(val.isEmpty() ? View.GONE : View.VISIBLE);
                rebuildGrid.run();
            }
        });

        // Hydrate 2-column theme grid on next frame after Activity's first VSYNC so cold-open never drops a frame!
        if (actOrNull != null) {
            BramsThemes.deferThumbWorker(240L);
            host.post(rebuildGrid);
        } else {
            rebuildGrid.run();
        }

        return new Runnable() {
            @Override
            public void run() {
                if (actOrNull != null) {
                    actOrNull.setLiquidBackdropActive(false);
                }
                selectedTheme[0] = BramsThemes.getThemeId(ctx);
                selectedMode[0] = BramsThemes.getThemeMode(ctx);
                selectedShape[0] = BramsThemes.getKeycapId(ctx);
                if (customKeysRightRef[0] != null) {
                    String sum = BramsCustomKeysUi.currentSummary(ctx);
                    customKeysRightRef[0].setText(sum != null ? sum : "");
                    customKeysRightRef[0].setVisibility((sum != null && !sum.isEmpty()) ? View.VISIBLE : View.GONE);
                }
                if (tuningRightRef[0] != null) {
                    tuningRightRef[0].setText("Chữ " + BramsThemes.getLegendScalePct(ctx) + "%");
                }
                livePreview.setLayout(buildFullPreviewLayout(ctx));
                livePreview.setSpaceLabel(BramsThemes.isBlankKeys(ctx) ? "" : "GBrams");
                BramsThemes.applySettingsToBramsView(ctx, livePreview, selectedTheme[0], selectedMode[0], false);
                livePreview.wakeUp();
                if (metaRef[0] != null) {
                    metaRef[0].setText(isPinned
                            ? ("Xem trước  ·  " + BramsThemes.summaryText(ctx))
                            : BramsThemes.summaryText(ctx));
                }
                updateBorders.run();
            }
        };
    }

    /** Push Sub-Page: Frame Geometry & Typography with Live 3D Preview pinned at top! */
    static void populateFrameTypographySubPage(
            final BramsSettingsActivity act,
            final AppleHigUi.HigPalette p, final SharedPreferences sp, LinearLayout host) {
        final Context ctx = p.ctx;
        final String curTheme = BramsThemes.getThemeId(ctx);
        final String curMode = BramsThemes.getThemeMode(ctx);
        final boolean isPinned = (act != null);
        final LinearLayout previewTarget = isPinned ? act.prepareStickyTop() : host;
        final TextView[] metaRef = new TextView[1];
        final BramsCanvasView preview = createInteractivePreviewCard(
                p, previewTarget, curTheme, curMode, metaRef, isPinned);

        final Runnable onChanged = new Runnable() {
            @Override
            public void run() {
                preview.setLayout(buildFullPreviewLayout(ctx));
                preview.setSpaceLabel(BramsThemes.isBlankKeys(ctx) ? "" : "GBrams");
                BramsThemes.applySettingsToBramsView(ctx, preview, curTheme, curMode, false);
                preview.invalidate();
                if (metaRef[0] != null) {
                    metaRef[0].setText(isPinned
                            ? ("Xem trước  ·  " + BramsThemes.summaryText(ctx))
                            : BramsThemes.summaryText(ctx));
                }
            }
        };

        AppleHigUi.addSectionHeader(p, host, "Kích thước & Khung phím");
        LinearLayout geoCard = AppleHigUi.createInsetCard(p);
        attachGeometrySliders(p, sp, geoCard, onChanged);
        AppleHigUi.mountInsetCard(p, host, geoCard);

        AppleHigUi.addSectionHeader(p, host, "Chữ cái & Hiệu ứng chuyển");
        LinearLayout typoCard = AppleHigUi.createInsetCard(p);
        attachTypographyControls(p, sp, typoCard, onChanged);
        AppleHigUi.mountInsetCard(p, host, typoCard);
        AppleHigUi.addSectionFooter(
                p, host,
                "Tùy chọn hiển thị dãy số (1–0) và ký hiệu phụ (@#&) nằm tại tab Bàn phím để đồng bộ trực tiếp với thao tác nhấn giữ.");
    }

    private static void attachInlineFrameControls(
            final AppleHigUi.HigPalette p, final SharedPreferences sp, LinearLayout parentCard, final Runnable onChanged) {
        attachGeometrySliders(p, sp, parentCard, onChanged);
        attachTypographyControls(p, sp, parentCard, onChanged);
    }

    private static void attachGeometrySliders(
            final AppleHigUi.HigPalette p, final SharedPreferences sp, LinearLayout card, final Runnable onChanged) {
        final Context ctx = p.ctx;
        AppleHigUi.addSliderRow(
                p, card, AppleHigUi.IOS_BLUE, AppleHigUi.ICON_SLIDERS,
                "Bo góc khung trên", " dp", 0, 28, BramsThemes.getTopRadiusDp(ctx), null,
                prefSlider(sp, BramsThemes.PREF_TOP_RADIUS, onChanged));
        AppleHigUi.addSliderRow(
                p, card, AppleHigUi.IOS_TEAL, AppleHigUi.ICON_KEYBOARD,
                "Khoảng cách phím ngang", " dp", 2, 12, BramsThemes.getGapHDp(ctx), null,
                prefSlider(sp, BramsThemes.PREF_GAP_H, onChanged));
        AppleHigUi.addSliderRow(
                p, card, AppleHigUi.IOS_CYAN, AppleHigUi.ICON_SPRING,
                "Khoảng cách phím dọc", " dp", 3, 14, BramsThemes.getGapVDp(ctx), null,
                prefSlider(sp, BramsThemes.PREF_GAP_V, onChanged));
    }

    private static void attachTypographyControls(
            final AppleHigUi.HigPalette p, final SharedPreferences sp, LinearLayout card, final Runnable onChanged) {
        final Context ctx = p.ctx;
        AppleHigUi.addSliderRow(
                p, card, AppleHigUi.IOS_ORANGE, AppleHigUi.ICON_FONT,
                "Cỡ chữ trên phím", "%", 75, 130, BramsThemes.getLegendScalePct(ctx), null,
                prefSlider(sp, BramsThemes.PREF_LEGEND_SCALE, onChanged));

        AppleHigUi.addSwitchRow(
                p, card, AppleHigUi.IOS_INDIGO, AppleHigUi.ICON_FONT,
                "Phông chữ hệ thống",
                null,
                GBramsEnginePrefs.isSystemFontUnified(ctx),
                new AppleHigUi.ToggleListener() {
                    @Override
                    public void onToggle(boolean checked) {
                        GBramsEnginePrefs.setSystemFontUnified(ctx, checked);
                        onChanged.run();
                    }
                });

        AppleHigUi.addSwitchRow(
                p, card, AppleHigUi.IOS_GREEN, AppleHigUi.ICON_FONT,
                "Luôn in hoa ký tự phím",
                null,
                BramsThemes.isLegendCaps(ctx),
                prefToggle(sp, BramsThemes.PREF_LEGEND_CAPS, onChanged));

        AppleHigUi.addSwitchRow(
                p, card, AppleHigUi.IOS_GRAY, AppleHigUi.ICON_KEYBOARD,
                "Phím trống",
                "Ẩn toàn bộ chữ, số, ký hiệu và biểu tượng trên phím",
                BramsThemes.isBlankKeys(ctx),
                new AppleHigUi.ToggleListener() {
                    @Override
                    public void onToggle(boolean checked) {
                        BramsThemes.setBlankKeys(ctx, checked);
                        onChanged.run();
                    }
                });

        AppleHigUi.addSwitchRow(
                p, card, AppleHigUi.IOS_PURPLE, AppleHigUi.ICON_SPARKLE,
                "Hiệu ứng sóng khi đổi chủ đề",
                null,
                BramsThemes.isThemeWave(ctx),
                prefToggle(sp, BramsThemes.PREF_THEME_WAVE, onChanged));
    }

    private static AppleHigUi.SliderListener prefSlider(
            final SharedPreferences sp, final String key, final Runnable onChanged) {
        return new AppleHigUi.SliderListener() {
            @Override
            public void onProgress(int value, boolean fromUser) {
                if (fromUser) {
                    BramsThemes.previewIntPref(key, value);
                    onChanged.run();
                }
            }
            @Override
            public void onStop(int value) {
                if (sp != null) sp.edit().putInt(key, value).apply();
                onChanged.run();
            }
        };
    }

    private static AppleHigUi.ToggleListener prefToggle(
            final SharedPreferences sp, final String key, final Runnable onChanged) {
        return new AppleHigUi.ToggleListener() {
            @Override
            public void onToggle(boolean checked) {
                if (sp != null) sp.edit().putBoolean(key, checked).apply();
                onChanged.run();
            }
        };
    }

    private static void attachInteractivePreviewTouch(final Context ctx, final BramsCanvasView preview) {
        final U0[] ptrU0 = new U0[16];
        final O0[] ptrKey = new O0[16];
        preview.setOnTouchListener(new View.OnTouchListener() {
            private O0 hitKey(float x, float y) {
                for (int i = 0, n = preview.I2.size(); i < n; i++) {
                    Object rawK = preview.I2.get(i);
                    O0 k = (rawK instanceof O0) ? (O0) rawK : null;
                    if (k != null && k.b.contains(x, y)) return k;
                }
                return null;
            }

            private int soundKindFor(O0 k) {
                if (k == null || k.a == null) return BramsSound.KIND_LETTER;
                x0 a = k.a.a;
                if (a == x0.l) return BramsSound.KIND_SPACE;
                if (a == x0.j) return BramsSound.KIND_BACK;
                if (a == x0.k) return BramsSound.KIND_ENTER;
                if (a != x0.h) return BramsSound.KIND_MOD;
                return BramsSound.KIND_LETTER;
            }

            @Override
            public boolean onTouch(View v, MotionEvent ev) {
                int act = ev.getActionMasked();
                if (act == MotionEvent.ACTION_DOWN) {
                    ViewParent p = v.getParent();
                    if (p != null) p.requestDisallowInterceptTouchEvent(true);
                }
                if (act == MotionEvent.ACTION_DOWN || act == MotionEvent.ACTION_POINTER_DOWN) {
                    int idx = ev.getActionIndex();
                    int pid = ev.getPointerId(idx);
                    int slot = (pid >= 0 && pid < 16) ? pid : 0;
                    O0 hit = hitKey(ev.getX(idx), ev.getY(idx));
                    if (hit != null) {
                        if (ptrU0[slot] == null) ptrU0[slot] = new U0(slot);
                        ptrKey[slot] = hit;
                        preview.y1(ptrU0[slot], hit);
                        BramsSound.onPointerDownByKind(ctx, pid, soundKindFor(hit));
                        preview.invalidate();
                    }
                    return true;
                } else if (act == MotionEvent.ACTION_MOVE) {
                    int count = ev.getPointerCount();
                    for (int i = 0; i < count; i++) {
                        int pid = ev.getPointerId(i);
                        int slot = (pid >= 0 && pid < 16) ? pid : 0;
                        O0 cur = ptrKey[slot];
                        O0 hit = hitKey(ev.getX(i), ev.getY(i));
                        if (hit != cur) {
                            if (cur != null) preview.D1(cur);
                            ptrKey[slot] = hit;
                            if (hit != null) {
                                if (ptrU0[slot] == null) ptrU0[slot] = new U0(slot);
                                preview.y1(ptrU0[slot], hit);
                            }
                            preview.invalidate();
                        }
                    }
                    return true;
                } else if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_POINTER_UP) {
                    int idx = ev.getActionIndex();
                    int pid = ev.getPointerId(idx);
                    int slot = (pid >= 0 && pid < 16) ? pid : 0;
                    if (ptrKey[slot] != null) {
                        preview.D1(ptrKey[slot]);
                        ptrKey[slot] = null;
                        preview.invalidate();
                    }
                    BramsSound.onPointerUp(pid);
                    return true;
                } else if (act == MotionEvent.ACTION_CANCEL) {
                    for (int i = 0; i < 16; i++) {
                        if (ptrKey[i] != null) {
                            preview.D1(ptrKey[i]);
                            ptrKey[i] = null;
                        }
                    }
                    BramsSound.onAllPointersCancel();
                    preview.invalidate();
                    return true;
                }
                return false;
            }
        });
    }

    private static int[] computeCollectionCounts() {
        int nColls = BramsThemeCatalog.COLL_IDS.length;
        int[] counts = new int[nColls];
        for (int i = 0; i < BramsThemeCatalog.COUNT; i++) {
            String tc = BramsThemeCatalog.THEME_COLLS[i];
            for (int c = 0; c < nColls; c++) {
                if (BramsThemeCatalog.COLL_IDS[c].equals(tc)) {
                    counts[c]++;
                    break;
                }
            }
        }
        return counts;
    }

    private static final class ThemeCardHolder {
        LinearLayout root;
        String themeId;
        RealThumbView thumb;
        TextView titleView;
        FrameLayout checkBadge;

        void bindSelected(AppleHigUi.HigPalette p, String activeId) {
            boolean sel = themeId.equals(activeId);
            GradientDrawable gd = AppleHigUi.surface(p, p.cardGlass, 20f);
            if (sel) {
                gd.setStroke(Math.max(2, p.px(2f)), p.blue);
            }
            root.setBackground(gd);
            titleView.setTextColor(sel ? p.blue : p.label);
            titleView.setTypeface(AppleHigUi.cachedTypeface(sel ? 1 : 0));
            checkBadge.setVisibility(sel ? View.VISIBLE : View.GONE);
        }
    }

    private static ThemeCardHolder createThemeCard(
            final AppleHigUi.HigPalette p, int idx,
            final String[] selectedTheme, final String[] selectedMode, final String[] selectedShape,
            final Runnable onSelect) {
        final Context ctx = p.ctx;
        final float dp = p.dp;
        final String tid = BramsThemeCatalog.IDS[idx];
        final String tname = BramsThemeCatalog.NAMES[idx];

        final ThemeCardHolder h = new ThemeCardHolder();
        h.themeId = tid;

        LinearLayout card = new LinearLayout(ctx);
        card.setOrientation(LinearLayout.VERTICAL);
        int p8 = p.px(8f);
        card.setPadding(p8, p8, p8, p.px(10f));
        card.setClickable(true);

        RealThumbView thumb = new RealThumbView(ctx, tid, selectedMode[0], selectedShape[0], p.dark, dp);
        h.thumb = thumb;
        card.addView(thumb, new LinearLayout.LayoutParams(MATCH, p.px(90f)));

        LinearLayout meta = new LinearLayout(ctx);
        meta.setOrientation(LinearLayout.HORIZONTAL);
        meta.setGravity(Gravity.CENTER_VERTICAL);
        meta.setPadding(p.px(4f), p.px(8f), p.px(4f), 0);

        TextView tv = AppleHigUi.label(ctx, tname, 13f, p.label, 0);
        tv.setSingleLine(true);
        h.titleView = tv;
        meta.addView(tv, new LinearLayout.LayoutParams(0, WRAP, 1f));

        FrameLayout checkCircle = new FrameLayout(ctx);
        GradientDrawable cbg = new GradientDrawable();
        cbg.setShape(GradientDrawable.OVAL);
        cbg.setColor(p.fill);
        checkCircle.setBackground(cbg);
        AppleHigUi.VectorGlyphView chk = new AppleHigUi.VectorGlyphView(ctx, AppleHigUi.ICON_CHECK, 0xFFFFFFFF);
        checkCircle.addView(chk, new FrameLayout.LayoutParams(p.px(11f), p.px(11f), Gravity.CENTER));
        h.checkBadge = checkCircle;
        LinearLayout.LayoutParams chklp = new LinearLayout.LayoutParams(p.px(18f), p.px(18f));
        chklp.leftMargin = p.px(6f);
        meta.addView(checkCircle, chklp);

        card.addView(meta, new LinearLayout.LayoutParams(MATCH, WRAP));
        card.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                selectedTheme[0] = tid;
                BramsThemes.selectTheme(ctx, tid);
                BramsSound.playFx(ctx, BramsSound.FX_KEYCAP);
                onSelect.run();
            }
        });

        h.root = card;
        return h;
    }

    private static final class RealThumbView extends View {
        private final String themeId;
        private String modeStr;
        private String shapeId;
        private final boolean sysDark;
        private final float dp;
        private final Rect visRect = new Rect();
        private final Rect srcRect = new Rect();
        private final RectF dstRect = new RectF();
        private final Path clipPath = new Path();
        private final Paint bmpPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private Integer placeholderBody;
        private long fadeInStartMs;

        RealThumbView(Context ctx, String themeId, String modeStr, String shapeId, boolean sysDark, float dp) {
            super(ctx);
            this.themeId = themeId;
            this.modeStr = modeStr;
            this.shapeId = shapeId;
            this.sysDark = sysDark;
            this.dp = dp;
            borderPaint.setStyle(Paint.Style.STROKE);
            borderPaint.setStrokeWidth(Math.max(1f, dp * 0.6f));
        }

        void onParamsChanged(String newMode, String newShape) {
            this.modeStr = newMode;
            this.shapeId = newShape;
            this.placeholderBody = null;
            this.fadeInStartMs = 0L;
            pumpIfVisible();
            invalidate();
        }

        void pumpIfVisible() {
            int w = getWidth();
            if (w <= 0) return;
            if (!getLocalVisibleRect(visRect)) return;
            int renderW = Math.min(480, Math.max(260, w));
            String key = BramsThemes.buildThumbKey(themeId, modeStr, shapeId, renderW);
            if (BramsThemes.getCachedThumb(key) != null) {
                invalidate();
                return;
            }
            BramsThemes.requestThumbAsync(getContext(), themeId, modeStr, shapeId, renderW, new Runnable() {
                @Override
                public void run() {
                    fadeInStartMs = SystemClock.uptimeMillis();
                    invalidate();
                }
            });
        }

        @Override
        protected void onDraw(Canvas canvas) {
            int w = getWidth();
            int h = getHeight();
            if (w <= 4 || h <= 4) return;

            float rad = 8f * dp;
            dstRect.set(0f, 0f, w, h);
            clipPath.reset();
            clipPath.addRoundRect(dstRect, rad, rad, Path.Direction.CW);

            int renderW = Math.min(480, Math.max(260, w));
            String key = BramsThemes.buildThumbKey(themeId, modeStr, shapeId, renderW);
            Bitmap bmp = BramsThemes.getCachedThumb(key);

            int save = canvas.save();
            canvas.clipPath(clipPath);
            if (placeholderBody == null) {
                placeholderBody = Integer.valueOf(
                        BramsThemes.resolvePlaceholderBodyColorFast(getContext(), themeId, modeStr, sysDark));
            }
            if (bmp != null && !bmp.isRecycled()) {
                int alpha = 255;
                if (fadeInStartMs > 0L) {
                    long elapsed = SystemClock.uptimeMillis() - fadeInStartMs;
                    if (elapsed < 140L) {
                        alpha = Math.max(32, Math.min(255, Math.round((elapsed / 140f) * 255f)));
                        fillPaint.setColor(placeholderBody.intValue());
                        canvas.drawRect(dstRect, fillPaint);
                    } else {
                        fadeInStartMs = 0L;
                    }
                }
                bmpPaint.setAlpha(alpha);
                int bw = bmp.getWidth();
                int bh = bmp.getHeight();
                float scale = Math.max((float) w / bw, (float) h / bh);
                int sw = Math.min(bw, Math.round(w / scale));
                int sh = Math.min(bh, Math.round(h / scale));
                int sx = (bw - sw) / 2;
                int sy = (bh - sh) / 2;
                srcRect.set(sx, sy, sx + sw, sy + sh);
                canvas.drawBitmap(bmp, srcRect, dstRect, bmpPaint);
                if (alpha < 255) {
                    postInvalidateOnAnimation();
                }
            } else {
                fillPaint.setColor(placeholderBody.intValue());
                canvas.drawRect(dstRect, fillPaint);
                if (getLocalVisibleRect(visRect)) {
                    BramsThemes.requestThumbAsync(getContext(), themeId, modeStr, shapeId, renderW, new Runnable() {
                        @Override
                        public void run() {
                            fadeInStartMs = SystemClock.uptimeMillis();
                            invalidate();
                        }
                    });
                }
            }
            canvas.restoreToCount(save);

            borderPaint.setColor(sysDark ? 0x22FFFFFF : 0x12000000);
            float inset = dp * 0.4f;
            dstRect.set(inset, inset, w - inset, h - inset);
            canvas.drawRoundRect(dstRect, rad, rad, borderPaint);
        }
    }
}
