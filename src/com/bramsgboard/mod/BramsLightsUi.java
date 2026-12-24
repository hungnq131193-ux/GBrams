package com.bramsgboard.mod;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.SweepGradient;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.SystemClock;
import android.view.Choreographer;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.brams.orig.P1.O0;
import com.brams.orig.P1.S0;
import com.brams.orig.P1.U0;

/**
 * Tab 3 ("Ánh sáng") of GBrams 1.0.2 — Apple HIG Backlight, 13 RGB Modes, Key Reflections,
 * 3-Way Press Color Source, and Keycap Entrance settings.
 */
public final class BramsLightsUi {
    private static final int MATCH = -1;
    private static final int WRAP = -2;

    public static final String PATH_LIGHTBULB =
            "M176,232a8,8,0,0,1-8,8H88a8,8,0,0,1,0-16h80A8,8,0,0,1,176,232Zm40-128a87.55,87.55,0,0,1-33.64,69.21A16.24,16.24,0,0,0,176,186v6a16,16,0,0,1-16,16H96a16,16,0,0,1-16-16v-6a16,16,0,0,0-6.23-12.66A87.59,87.59,0,0,1,40,104.49C39.74,56.83,78.26,17.14,125.88,16A88,88,0,0,1,216,104Zm-16,0a72,72,0,0,0-73.74-72c-39,.92-70.47,33.39-70.26,72.39a71.65,71.65,0,0,0,27.64,56.3A32,32,0,0,1,96,186v6h64v-6a32.15,32.15,0,0,1,12.47-25.35A71.65,71.65,0,0,0,200,104Zm-16.11-9.34a57.6,57.6,0,0,0-46.56-46.55,8,8,0,0,0-2.66,15.78c16.57,2.79,30.63,16.85,33.44,33.45A8,8,0,0,0,176,104a9,9,0,0,0,1.35-.11A8,8,0,0,0,183.89,94.66Z";
    public static final String PATH_DROP_HALF =
            "M174,47.75a254.19,254.19,0,0,0-41.45-38.3,8,8,0,0,0-9.18,0A254.19,254.19,0,0,0,82,47.75C54.51,79.32,40,112.6,40,144a88,88,0,0,0,176,0C216,112.6,201.49,79.32,174,47.75ZM200,144a70.57,70.57,0,0,1-.46,8H136V136h63.64Q200,140,200,144ZM183.39,88H136V72h36.89A175.85,175.85,0,0,1,183.39,88ZM136,200h37.19A71.67,71.67,0,0,1,136,215.54Zm0-16V168h59.87a72,72,0,0,1-8,16Zm0-64V104h55.39a116.84,116.84,0,0,1,5.45,16Zm23.89-64H136V32.6A257.22,257.22,0,0,1,159.89,56ZM56,144c0-50,42.26-92.71,64-111.4V215.54A72.08,72.08,0,0,1,56,144Z";
    public static final String PATH_RAINBOW =
            "M184,168v16a8,8,0,0,1-16,0V168a40,40,0,0,0-80,0v16a8,8,0,0,1-16,0V168a56,56,0,0,1,112,0ZM128,80a88.1,88.1,0,0,0-88,88v16a8,8,0,0,0,16,0V168a72,72,0,0,1,144,0v16a8,8,0,0,0,16,0V168A88.1,88.1,0,0,0,128,80Zm0-32A120.13,120.13,0,0,0,8,168v16a8,8,0,0,0,16,0V168a104,104,0,0,1,208,0v16a8,8,0,0,0,16,0V168A120.13,120.13,0,0,0,128,48Z";
    public static final String PATH_PALETTE =
            "M200.77,53.89A103.27,103.27,0,0,0,128,24h-1.07A104,104,0,0,0,24,128c0,43,26.58,79.06,69.36,94.17A32,32,0,0,0,136,192a16,16,0,0,1,16-16h46.21a31.81,31.81,0,0,0,31.2-24.88,104.43,104.43,0,0,0,2.59-24A103.28,103.28,0,0,0,200.77,53.89Zm13,93.71A15.89,15.89,0,0,1,198.21,160H152a32,32,0,0,0-32,32,16,16,0,0,1-21.31,15.07C62.49,194.3,40,164,40,128a88,88,0,0,1,87.09-88h.9a88.35,88.35,0,0,1,88,87.25A88.86,88.86,0,0,1,213.81,147.6ZM140,76a12,12,0,1,1-12-12A12,12,0,0,1,140,76ZM96,100A12,12,0,1,1,84,88,12,12,0,0,1,96,100Zm0,56a12,12,0,1,1-12-12A12,12,0,0,1,96,156Zm88-56a12,12,0,1,1-12-12A12,12,0,0,1,184,100Z";
    public static final String PATH_GAUGE =
            "M207.06,72.67A111.24,111.24,0,0,0,128,40h-.4C66.07,40.21,16,91,16,153.13V176a16,16,0,0,0,16,16H224a16,16,0,0,0,16-16V152A111.25,111.25,0,0,0,207.06,72.67ZM224,176H119.71l54.76-75.3a8,8,0,0,0-12.94-9.42L99.92,176H32V153.13c0-3.08.15-6.12.43-9.13H56a8,8,0,0,0,0,16H35.27c10.32-38.86,44-68.24,84.73-71.66V80a8,8,0,0,0,16,0V56.33A96.14,96.14,0,0,1,221,128H200a8,8,0,0,0,0,16h23.67c.21,2.65.33,5.31.33,8Z";
    public static final String PATH_SUN =
            "M120,40V16a8,8,0,0,1,16,0V40a8,8,0,0,1-16,0Zm72,88a64,64,0,1,1-64-64A64.07,64.07,0,0,1,192,128Zm-16,0a48,48,0,1,0-48,48A48.05,48.05,0,0,0,176,128ZM58.34,69.66A8,8,0,0,0,69.66,58.34l-16-16A8,8,0,0,0,42.34,53.66Zm0,116.68-16,16a8,8,0,0,0,11.32,11.32l16-16a8,8,0,0,0-11.32-11.32ZM192,72a8,8,0,0,0,5.66-2.34l16-16a8,8,0,0,0-11.32-11.32l-16,16A8,8,0,0,0,192,72Zm5.66,114.34a8,8,0,0,0-11.32,11.32l16,16a8,8,0,0,0,11.32-11.32ZM48,128a8,8,0,0,0-8-8H16a8,8,0,0,0,0,16H40A8,8,0,0,0,48,128Zm80,80a8,8,0,0,0-8,8v24a8,8,0,0,0,16,0V216A8,8,0,0,0,128,208Zm112-88H216a8,8,0,0,0,0,16h24a8,8,0,0,0,0-16Z";
    public static final String PATH_SPARKLE =
            "M197.58,129.06,146,110l-19-51.62a15.92,15.92,0,0,0-29.88,0L78,110l-51.62,19a15.92,15.92,0,0,0,0,29.88L78,178l19,51.62a15.92,15.92,0,0,0,29.88,0L146,178l51.62-19a15.92,15.92,0,0,0,0-29.88ZM137,164.22a8,8,0,0,0-4.74,4.74L112,223.85,91.78,169A8,8,0,0,0,87,164.22L32.15,144,87,123.78A8,8,0,0,0,91.78,119L112,64.15,132.22,119a8,8,0,0,0,4.74,4.74L191.85,144ZM144,40a8,8,0,0,1,8-8h16V16a8,8,0,0,1,16,0V32h16a8,8,0,0,1,0,16H184V64a8,8,0,0,1-16,0V48H152A8,8,0,0,1,144,40ZM248,88a8,8,0,0,1-8,8h-8v8a8,8,0,0,1-16,0V96h-8a8,8,0,0,1,0-16h8V72a8,8,0,0,1,16,0v8h8A8,8,0,0,1,248,88Z";
    public static final String PATH_HAND_TAP =
            "M56,76a60,60,0,0,1,120,0,8,8,0,0,1-16,0,44,44,0,0,0-88,0,8,8,0,1,1-16,0Zm140,44a27.9,27.9,0,0,0-13.36,3.39A28,28,0,0,0,144,106.7V76a28,28,0,0,0-56,0v80l-3.82-6.13a28,28,0,0,0-48.41,28.17l29.32,50A8,8,0,1,0,78.89,220L49.6,170a12,12,0,1,1,20.78-12l.14.23,18.68,30A8,8,0,0,0,104,184V76a12,12,0,0,1,24,0v68a8,8,0,1,0,16,0V132a12,12,0,0,1,24,0v20a8,8,0,0,0,16,0v-4a12,12,0,0,1,24,0v36c0,21.61-7.1,36.3-7.16,36.42a8,8,0,0,0,3.58,10.73A7.9,7.9,0,0,0,208,232a8,8,0,0,0,7.16-4.42c.37-.73,8.85-18,8.85-43.58V148A28,28,0,0,0,196,120Z";
    public static final String PATH_ARROWS_SPRING =
            "M224,128a8,8,0,0,1-8,8H40a8,8,0,0,1,0-16H216A8,8,0,0,1,224,128ZM122.34,101.66a8,8,0,0,0,11.32,0l32-32a8,8,0,0,0-11.32-11.32L136,76.69V16a8,8,0,0,0-16,0V76.69L101.66,58.34A8,8,0,0,0,90.34,69.66Zm11.32,52.68a8,8,0,0,0-11.32,0l-32,32a8,8,0,0,0,11.32,11.32L120,179.31V240a8,8,0,0,0,16,0V179.31l18.34,18.35a8,8,0,0,0,11.32-11.32Z";

    public static final String[] PRESS_COLOR_SOURCE_LABELS_VI = {
        "Theo chủ đề", "Ứng dụng", "Tự chọn"
    };

    private BramsLightsUi() {}

    public static Runnable populateLightsTab(final BramsSettingsActivity act, LinearLayout host) {
        final AppleHigUi.HigPalette p = act.hig;
        if (!BramsThemes.isRgbAllowedForEngine(BramsThemes.getAppearanceEngine(act))) {
            act.setLiquidBackdropActive(false);
            act.clearStickyTop();
            AppleHigUi.addSectionHeader(p, host, "Đèn nền & Hiệu ứng RGB");
            LinearLayout lockCard = AppleHigUi.createInsetCard(p);
            AppleHigUi.addNavigationRow(
                    p, lockCard, AppleHigUi.IOS_GRAY, PATH_RAINBOW,
                    "Chế độ Của tôi không dùng đèn LED RGB",
                    "Chạm để chuyển sang giao diện Brams, Liquid hoặc Gboard nếu muốn dùng đèn RGB",
                    "Đổi",
                    new Runnable() {
                        @Override
                        public void run() {
                            act.switchToTab(0);
                        }
                    });
            AppleHigUi.mountInsetCard(p, host, lockCard);
            AppleHigUi.addSectionFooter(
                    p, host,
                    "Ở chế độ bàn phím Của tôi, hiệu ứng đèn LED RGB được loại bỏ hoàn toàn để giữ trọn màu sắc ảnh nền cá nhân.");
            return null;
        }
        final RgbMiniBoardView[] miniBoards = new RgbMiniBoardView[BramsEffects.RGB_MODES.length];

        // 0. Pinned Interactive Keyboard Live Preview at top of Tab 3 (3D Brams, Liquid Glass RGB, OR Stock Gboard RGB!)
        final TextView[] previewMetaRef = new TextView[1];
        final BramsCanvasView livePreview;
        final LiquidThemesUi.LiquidGlassRgbPreviewView liquidPreview;
        final BramsThemesUi.GboardStockPreviewView gboardPreview;
        if (BramsThemes.isLiquidEngine(act)) {
            act.setLiquidBackdropActive(false);
            LinearLayout sticky = act.prepareStickyTop();
            LinearLayout liqWrap = new LinearLayout(act);
            liqWrap.setOrientation(LinearLayout.VERTICAL);
            liqWrap.setPadding(p.px(16f), p.px(4f), p.px(16f), p.px(8f));
            liquidPreview = new LiquidThemesUi.LiquidGlassRgbPreviewView(act, p.dark, p.dp);
            int liqH = p.px(GBramsEnginePrefs.getBool(act, GBramsEnginePrefs.KEY_NUMBER_ROW, false) ? 190f : 168f);
            liqWrap.addView(liquidPreview, new LinearLayout.LayoutParams(MATCH, liqH));
            TextView meta = AppleHigUi.label(act, "", 12f, p.secondaryLabel, 0);
            meta.setPadding(p.px(4f), p.px(5f), p.px(4f), 0);
            previewMetaRef[0] = meta;
            liqWrap.addView(meta, new LinearLayout.LayoutParams(MATCH, WRAP));
            sticky.addView(liqWrap, new LinearLayout.LayoutParams(MATCH, WRAP));
            livePreview = null;
            gboardPreview = null;
        } else if (BramsThemes.isGboardEngine(act)) {
            act.setLiquidBackdropActive(false);
            LinearLayout sticky = act.prepareStickyTop();
            LinearLayout gbWrap = new LinearLayout(act);
            gbWrap.setOrientation(LinearLayout.VERTICAL);
            gbWrap.setPadding(p.px(16f), p.px(2f), p.px(16f), p.px(8f));
            LinearLayout gbCard = AppleHigUi.createInsetCard(p);
            gbCard.setPadding(p.px(8f), p.px(8f), p.px(8f), p.px(7f));
            gboardPreview = new BramsThemesUi.GboardStockPreviewView(act, p.dp);
            int gbH = p.px(GBramsEnginePrefs.getBool(act, GBramsEnginePrefs.KEY_NUMBER_ROW, false) ? 186f : 164f);
            gbCard.addView(gboardPreview, new LinearLayout.LayoutParams(MATCH, gbH));
            TextView meta = AppleHigUi.label(act, "", 12f, p.secondaryLabel, 0);
            meta.setPadding(p.px(4f), p.px(5f), p.px(4f), 0);
            previewMetaRef[0] = meta;
            gbCard.addView(meta, new LinearLayout.LayoutParams(MATCH, WRAP));
            gbWrap.addView(gbCard, new LinearLayout.LayoutParams(MATCH, WRAP));
            sticky.addView(gbWrap, new LinearLayout.LayoutParams(MATCH, WRAP));
            livePreview = null;
            liquidPreview = null;
        } else {
            act.setLiquidBackdropActive(false);
            LinearLayout sticky = act.prepareStickyTop();
            livePreview = BramsThemesUi.createInteractivePreviewCard(
                    p, sticky, BramsThemes.getThemeId(act), BramsThemes.getThemeMode(act), previewMetaRef, true);
            liquidPreview = null;
            gboardPreview = null;
        }

        final Runnable syncLivePreview = new Runnable() {
            @Override
            public void run() {
                String rm = BramsEffects.getRgbMode(act);
                String rmLabel = BramsEffects.RGB_LABELS_VI[BramsEffects.rgbModeIndex(rm)];
                if (liquidPreview != null) {
                    liquidPreview.wakePreview();
                    if (previewMetaRef[0] != null) {
                        previewMetaRef[0].setText("Xem trước mặt kính Liquid  ·  RGB: " + rmLabel + "  ·  Chạm phím để thử");
                    }
                    return;
                }
                if (gboardPreview != null) {
                    gboardPreview.syncFromContext();
                    if (previewMetaRef[0] != null) {
                        boolean gpOn = GBramsGboardPatchesUi.isEffectsMasterEnabled(act);
                        previewMetaRef[0].setText("Xem trước Gboard gốc  ·  RGB: " + rmLabel
                                + (gpOn ? "  ·  Patches: Bật" : "") + "  ·  Chạm phím để thử");
                    }
                    return;
                }
                if (livePreview == null) return;
                livePreview.setLayout(BramsThemesUi.buildFullPreviewLayout(act));
                livePreview.setSpaceLabel(BramsThemes.isBlankKeys(act) ? "" : "GBrams");
                BramsThemes.applySettingsToBramsView(
                        act, livePreview, BramsThemes.getThemeId(act), BramsThemes.getThemeMode(act), false);
                livePreview.wakeUp();
                if (previewMetaRef[0] != null) {
                    previewMetaRef[0].setText("Xem trước  ·  " + BramsThemes.summaryText(act) + "  ·  RGB: " + rmLabel);
                }
            }
        };
        syncLivePreview.run();

        final LinearLayout patchesHost;
        if (BramsThemes.isGboardEngine(act)) {
            patchesHost = new LinearLayout(act);
            patchesHost.setOrientation(LinearLayout.VERTICAL);
            host.addView(patchesHost, new LinearLayout.LayoutParams(MATCH, WRAP));
            GBramsGboardPatchesUi.populateGboardPatchesTab(act, patchesHost, syncLivePreview);
        } else {
            patchesHost = null;
        }

        // 1. ĐÈN NỀN KÝ TỰ
        AppleHigUi.addSectionHeader(p, host, "Đèn nền bàn phím");
        LinearLayout blCard = AppleHigUi.createInsetCard(p);

        AppleHigUi.addSliderRow(
                p, blCard, AppleHigUi.IOS_YELLOW, PATH_LIGHTBULB,
                "Độ sáng ký tự", "%", 0, 100, BramsEffects.getBacklight(act), null,
                new AppleHigUi.SliderListener() {
                    @Override
                    public void onProgress(int value, boolean fromUser) {
                        if (fromUser) {
                            BramsEffects.previewBacklight(value);
                            syncLivePreview.run();
                            for (RgbMiniBoardView mb : miniBoards) if (mb != null) mb.invalidate();
                        }
                    }
                    @Override
                    public void onStop(int value) {
                        BramsEffects.setBacklight(act, value);
                        syncLivePreview.run();
                    }
                });

        AppleHigUi.addSliderRow(
                p, blCard, AppleHigUi.IOS_CYAN, PATH_DROP_HALF,
                "Độ đậm phím chức năng", "%", 0, 100, BramsEffects.getPaintedOpacity(act), null,
                new AppleHigUi.SliderListener() {
                    @Override
                    public void onProgress(int value, boolean fromUser) {
                        if (fromUser) {
                            BramsEffects.previewPaintedOpacity(value);
                            syncLivePreview.run();
                        }
                    }
                    @Override
                    public void onStop(int value) {
                        BramsEffects.setPaintedOpacity(act, value);
                        syncLivePreview.run();
                    }
                });

        AppleHigUi.mountInsetCard(p, host, blCard);

        // 2. HIỆU ỨNG ĐÈN RGB (13 CHẾ ĐỘ)
        AppleHigUi.addSectionHeader(p, host, "Chế độ đèn RGB (13 hiệu ứng)");
        LinearLayout rgbCard = AppleHigUi.createInsetCard(p);

        LinearLayout gridWrap = new LinearLayout(act);
        gridWrap.setOrientation(LinearLayout.VERTICAL);
        gridWrap.setPadding(p.px(10f), p.px(10f), p.px(10f), p.px(10f));

        final LinearLayout colorBox = new LinearLayout(act);
        colorBox.setOrientation(LinearLayout.VERTICAL);
        final LinearLayout speedBox = new LinearLayout(act);
        speedBox.setOrientation(LinearLayout.VERTICAL);

        final int count = BramsEffects.RGB_MODES.length;
        final LinearLayout[] modeCards = new LinearLayout[count];
        final TextView[] modeTitles = new TextView[count];
        final View[] modeDots = new View[count];

        final Runnable updateModeUi = new Runnable() {
            @Override
            public void run() {
                String curMode = BramsEffects.getRgbMode(act);
                int sel = BramsEffects.rgbModeIndex(curMode);
                int unselBg = (p.tertiary & 0x00FFFFFF) | 0x99000000;
                int selBg = (p.blue & 0x00FFFFFF) | (p.dark ? 0x2E000000 : 0x16000000);
                for (int i = 0; i < count; i++) {
                    boolean chosen = (i == sel);
                    GradientDrawable bg = new GradientDrawable();
                    bg.setCornerRadius(p.dp * 10f);
                    bg.setColor(chosen ? selBg : unselBg);
                    if (chosen) {
                        bg.setStroke(Math.max(1, p.px(1.6f)), p.blue);
                    }
                    RippleDrawable rip = new RippleDrawable(
                            ColorStateList.valueOf((0x33FFFFFF & p.blue) | 0x20000000), bg, null);
                    modeCards[i].setBackground(rip);
                    modeTitles[i].setTextColor(chosen ? p.blue : p.label);
                    modeTitles[i].setTypeface(AppleHigUi.cachedTypeface(chosen ? 1 : 0));
                    modeDots[i].setVisibility(chosen ? View.VISIBLE : View.GONE);
                    if (miniBoards[i] != null) miniBoards[i].setSelectedMode(chosen);
                }
                colorBox.setVisibility(BramsEffects.modeUsesColor(curMode) ? View.VISIBLE : View.GONE);
                speedBox.setVisibility(BramsEffects.modeUsesSpeed(curMode) ? View.VISIBLE : View.GONE);
            }
        };

        for (int row = 0; row < count; row += 2) {
            LinearLayout rowLayout = new LinearLayout(act);
            rowLayout.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(MATCH, WRAP);
            if (row > 0) rlp.topMargin = p.px(8f);
            for (int col = 0; col < 2; col++) {
                final int idx = row + col;
                if (idx >= count) {
                    rowLayout.addView(new View(act), new LinearLayout.LayoutParams(0, 1, 1f));
                    continue;
                }
                final String modeId = BramsEffects.RGB_MODES[idx];
                final String modeName = BramsEffects.RGB_LABELS_VI[idx];

                LinearLayout item = new LinearLayout(act);
                item.setOrientation(LinearLayout.VERTICAL);
                int p8 = p.px(8f);
                item.setPadding(p8, p8, p8, p8);
                item.setClickable(true);

                final RgbMiniBoardView mini = new RgbMiniBoardView(act, modeId, p.dp);
                mini.setSelectedMode(modeId.equals(BramsEffects.getRgbMode(act)));
                miniBoards[idx] = mini;
                item.addView(mini, new LinearLayout.LayoutParams(MATCH, p.px(44f)));

                LinearLayout labelRow = new LinearLayout(act);
                labelRow.setOrientation(LinearLayout.HORIZONTAL);
                labelRow.setGravity(Gravity.CENTER_VERTICAL);
                labelRow.setPadding(p.px(2f), p.px(6f), p.px(2f), 0);

                View dot = new View(act);
                GradientDrawable dotBg = new GradientDrawable();
                dotBg.setShape(GradientDrawable.OVAL);
                dotBg.setColor(p.blue);
                dot.setBackground(dotBg);
                LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(p.px(6f), p.px(6f));
                dlp.rightMargin = p.px(6f);
                labelRow.addView(dot, dlp);

                TextView tvName = AppleHigUi.label(act, modeName, 13f, p.label, 0);
                tvName.setSingleLine(true);
                labelRow.addView(tvName, new LinearLayout.LayoutParams(0, WRAP, 1f));
                item.addView(labelRow, new LinearLayout.LayoutParams(MATCH, WRAP));

                modeCards[idx] = item;
                modeTitles[idx] = tvName;
                modeDots[idx] = dot;

                item.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        BramsEffects.setRgbMode(act, modeId);
                        BramsSound.playFx(act, BramsSound.FX_SWITCH);
                        mini.pulsePreviewTap();
                        updateModeUi.run();
                        syncLivePreview.run();
                        pulseDemoRgbOnPreview(livePreview, modeId);
                        if (gboardPreview != null && ("reactive".equals(modeId) || "ripple".equals(modeId))) {
                            gboardPreview.pulseCenterTap();
                        }
                    }
                });

                LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, WRAP, 1f);
                if (col == 0) clp.rightMargin = p.px(4f);
                else clp.leftMargin = p.px(4f);
                rowLayout.addView(item, clp);
            }
            gridWrap.addView(rowLayout, rlp);
        }
        rgbCard.addView(gridWrap, new LinearLayout.LayoutParams(MATCH, WRAP));

        populateSwatchRow(p, colorBox, "Màu sắc RGB", BramsEffects.RGB_SWATCHES, new SwatchBinding() {
            @Override public int current() { return BramsEffects.getRgbColor(act); }
            @Override
            public void select(int colorVal) {
                BramsEffects.setRgbColor(act, colorVal);
                syncLivePreview.run();
                pulseDemoRgbOnPreview(livePreview, BramsEffects.getRgbMode(act));
                if (gboardPreview != null) {
                    gboardPreview.pulseCenterTap();
                }
                for (RgbMiniBoardView mb : miniBoards) if (mb != null) mb.invalidate();
            }
        });
        rgbCard.addView(colorBox, new LinearLayout.LayoutParams(MATCH, WRAP));

        AppleHigUi.addSliderRow(
                p, speedBox, AppleHigUi.IOS_GREEN, PATH_GAUGE,
                "Tốc độ hiệu ứng", "%", 0, 100, BramsEffects.getRgbSpeed(act), null,
                new AppleHigUi.SliderListener() {
                    @Override
                    public void onProgress(int value, boolean fromUser) {
                        if (fromUser) {
                            BramsEffects.previewRgbSpeed(value);
                            syncLivePreview.run();
                        }
                    }
                    @Override
                    public void onStop(int value) {
                        BramsEffects.setRgbSpeed(act, value);
                        syncLivePreview.run();
                    }
                });
        rgbCard.addView(speedBox, new LinearLayout.LayoutParams(MATCH, WRAP));

        updateModeUi.run();
        AppleHigUi.mountInsetCard(p, host, rgbCard);
        AppleHigUi.addSectionFooter(p, host, "Đèn RGB hiển thị trực tiếp khi mở bàn phím và tự động ngắt 0% CPU ngay khi đóng bàn phím.");

        // 3. QUANG HỌC & HIỆU ỨNG NẮP PHÍM (Unified 3-Segment Press Color Source!)
        AppleHigUi.addSectionHeader(p, host, "Quang học & Lắp nắp phím");
        LinearLayout optCard = AppleHigUi.createInsetCard(p);

        final LinearLayout reflIntensityBox = new LinearLayout(act);
        reflIntensityBox.setOrientation(LinearLayout.VERTICAL);

        AppleHigUi.addSwitchRow(
                p, optCard, AppleHigUi.IOS_ORANGE, PATH_SUN,
                "Hắt sáng cạnh phím",
                "Phím Enter và phím đang nhấn hắt màu sang cạnh nhựa phím kế bên",
                BramsEffects.isReflections(act),
                new AppleHigUi.ToggleListener() {
                    @Override
                    public void onToggle(boolean checked) {
                        BramsEffects.setReflections(act, checked);
                        reflIntensityBox.setVisibility(checked ? View.VISIBLE : View.GONE);
                        syncLivePreview.run();
                    }
                });

        AppleHigUi.addSliderRow(
                p, reflIntensityBox, AppleHigUi.IOS_TEAL, PATH_DROP_HALF,
                "Cường độ hắt sáng", "%", 0, 100, BramsEffects.getReflectionIntensity(act), null,
                new AppleHigUi.SliderListener() {
                    @Override
                    public void onProgress(int value, boolean fromUser) {
                        if (fromUser) {
                            BramsEffects.previewReflectionIntensity(value);
                            syncLivePreview.run();
                        }
                    }
                    @Override
                    public void onStop(int value) {
                        BramsEffects.setReflectionIntensity(act, value);
                        syncLivePreview.run();
                    }
                });
        reflIntensityBox.setVisibility(BramsEffects.isReflections(act) ? View.VISIBLE : View.GONE);
        optCard.addView(reflIntensityBox, new LinearLayout.LayoutParams(MATCH, WRAP));

        // Unified Press Color + 3-Way Segmented Source Picker (replaces 2 mutually-exclusive toggles!)
        final LinearLayout pressOptionsBox = new LinearLayout(act);
        pressOptionsBox.setOrientation(LinearLayout.VERTICAL);
        final LinearLayout pressSwatchesBox = new LinearLayout(act);
        pressSwatchesBox.setOrientation(LinearLayout.VERTICAL);

        final TextView srcHint = AppleHigUi.label(act, "", 12.5f, p.secondaryLabel, 0);
        srcHint.setPadding(0, p.px(2f), 0, p.px(8f));

        final Runnable syncPressSwatchesVis = new Runnable() {
            @Override
            public void run() {
                int src = GBramsEnginePrefs.getPressColorSource(act);
                pressSwatchesBox.setVisibility(src == 2 ? View.VISIBLE : View.GONE);
                if (src == 1) {
                    srcHint.setText("Dùng màu của ứng dụng đang mở");
                } else if (src == 2) {
                    srcHint.setText("Chọn màu nhấn riêng từ bảng màu bên dưới");
                } else {
                    srcHint.setText("Dùng màu điểm nhấn của chủ đề hiện tại");
                }
            }
        };

        AppleHigUi.addSwitchRow(
                p, optCard, AppleHigUi.IOS_PINK, PATH_HAND_TAP,
                "Đổi màu phím đang nhấn",
                null,
                BramsEffects.isPressColorOn(act),
                new AppleHigUi.ToggleListener() {
                    @Override
                    public void onToggle(boolean checked) {
                        BramsEffects.setPressColorOn(act, checked);
                        pressOptionsBox.setVisibility(checked ? View.VISIBLE : View.GONE);
                        syncPressSwatchesVis.run();
                        syncLivePreview.run();
                    }
                });

        AppleHigUi.addInsetSeparator(p, pressOptionsBox, true);
        LinearLayout srcSegWrap = new LinearLayout(act);
        srcSegWrap.setOrientation(LinearLayout.VERTICAL);
        srcSegWrap.setPadding(p.px(16f), p.px(10f), p.px(14f), p.px(10f));
        TextView srcLbl = AppleHigUi.label(act, "Nguồn màu nhấn", 14.5f, p.label, 0);
        srcSegWrap.addView(srcLbl);
        srcSegWrap.addView(srcHint);

        LinearLayout srcSeg = AppleHigUi.createSegmentedControl(
                p,
                PRESS_COLOR_SOURCE_LABELS_VI,
                GBramsEnginePrefs.getPressColorSource(act),
                new AppleHigUi.SegmentListener() {
                    @Override
                    public void onSelect(int index) {
                        GBramsEnginePrefs.setPressColorSource(act, index);
                        syncPressSwatchesVis.run();
                        syncLivePreview.run();
                    }
                });
        srcSegWrap.addView(srcSeg, new LinearLayout.LayoutParams(MATCH, WRAP));
        pressOptionsBox.addView(srcSegWrap, new LinearLayout.LayoutParams(MATCH, WRAP));

        populateSwatchRow(p, pressSwatchesBox, "Bảng màu nhấn tùy chọn", BramsEffects.PRESS_SWATCHES, new SwatchBinding() {
            @Override public int current() { return BramsEffects.getPressColor(act); }
            @Override
            public void select(int colorVal) {
                BramsEffects.setPressColor(act, colorVal);
                syncLivePreview.run();
            }
        });
        pressOptionsBox.addView(pressSwatchesBox, new LinearLayout.LayoutParams(MATCH, WRAP));
        pressOptionsBox.setVisibility(BramsEffects.isPressColorOn(act) ? View.VISIBLE : View.GONE);
        syncPressSwatchesVis.run();
        optCard.addView(pressOptionsBox, new LinearLayout.LayoutParams(MATCH, WRAP));

        AppleHigUi.addSwitchRow(
                p, optCard, AppleHigUi.IOS_PURPLE, PATH_SPARKLE,
                "Hiệu ứng lắp nắp phím khi mở",
                "Mỗi khi mở bàn phím, khung trơ switch cơ học hiện lên rồi nắp phím sập xuống kèm âm thanh",
                BramsEffects.isCapEntrance(act),
                new AppleHigUi.ToggleListener() {
                    @Override
                    public void onToggle(boolean checked) {
                        BramsEffects.setCapEntrance(act, checked);
                        if (checked) {
                            BramsEffects.triggerEntrancePreview();
                            if (livePreview != null) {
                                syncLivePreview.run();
                            } else {
                                act.openTestDrawerForPreview();
                            }
                        }
                    }
                });

        AppleHigUi.mountInsetCard(p, host, optCard);
        if (patchesHost != null) {
            return new Runnable() {
                @Override
                public void run() {
                    syncLivePreview.run();
                    GBramsGboardPatchesUi.populateGboardPatchesTab(act, patchesHost, syncLivePreview);
                }
            };
        }
        return syncLivePreview;
    }

    @SuppressWarnings("unchecked")
    private static void pulseDemoRgbOnPreview(final BramsCanvasView preview, String modeId) {
        if (preview == null || (!"reactive".equals(modeId) && !"ripple".equals(modeId))) {
            return;
        }
        synchronized (BramsThemes.BRAMS_RENDER_LOCK) {
            int n = preview.I2.size();
            if (n <= 0) return;
            Object raw = preview.I2.get(n / 2);
            final O0 target = (raw instanceof O0) ? (O0) raw : null;
            if (target == null) return;
            long now = SystemClock.uptimeMillis();
            if ("ripple".equals(modeId)) {
                if (preview.B2.size() >= 5) preview.B2.remove(0);
                preview.B2.add(new S0(target.c.centerX(), target.c.centerY(), now));
            }
            U0 demoPtr = new U0(99);
            preview.y1(demoPtr, target);
            preview.wakeUp();
            preview.postDelayed(new Runnable() {
                @Override
                public void run() {
                    synchronized (BramsThemes.BRAMS_RENDER_LOCK) {
                        preview.D1(target);
                    }
                    preview.wakeUp();
                }
            }, 140L);
        }
    }

    private interface SwatchBinding {
        int current();
        void select(int colorVal);
    }

    private static void populateSwatchRow(
            final AppleHigUi.HigPalette p, LinearLayout parent, String title,
            final int[] swatches, final SwatchBinding binding) {
        final Context ctx = p.ctx;
        AppleHigUi.addInsetSeparator(p, parent, false);

        TextView head = AppleHigUi.label(ctx, title, 14.5f, p.label, 0);
        head.setPadding(p.px(16f), p.px(10f), p.px(16f), p.px(6f));
        parent.addView(head);

        HorizontalScrollView hsv = new HorizontalScrollView(ctx);
        hsv.setHorizontalScrollBarEnabled(false);
        hsv.setClipToPadding(false);
        hsv.setPadding(p.px(16f), 0, p.px(16f), p.px(12f));

        LinearLayout strip = new LinearLayout(ctx);
        strip.setOrientation(LinearLayout.HORIZONTAL);

        final SwatchView[] views = new SwatchView[swatches.length];
        final Runnable refresh = new Runnable() {
            @Override
            public void run() {
                int cur = binding.current();
                for (int i = 0; i < swatches.length; i++) views[i].setChosen(swatches[i] == cur);
            }
        };

        int size = p.px(34f);
        for (int i = 0; i < swatches.length; i++) {
            final int val = swatches[i];
            SwatchView sv = new SwatchView(ctx, val, p.blue, p.dp);
            views[i] = sv;
            sv.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    binding.select(val);
                    BramsSound.playFx(ctx, BramsSound.FX_SWITCH);
                    refresh.run();
                }
            });
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(size, size);
            if (i > 0) slp.leftMargin = p.px(8f);
            strip.addView(sv, slp);
        }
        refresh.run();
        hsv.addView(strip);
        parent.addView(hsv, new LinearLayout.LayoutParams(MATCH, WRAP));
    }

    public static boolean shouldAutoAnimateRgbCard(String modeId, String selectedModeId) {
        if (modeId == null || "off".equals(modeId) || "static".equals(modeId)) return false;
        return modeId.equals(selectedModeId);
    }

    private static final class SwatchView extends View {
        private static final int[] RAINBOW_RING = {
            0xFFFF1744, 0xFFFF9100, 0xFFFFEA00, 0xFF00E676, 0xFF00E5FF, 0xFF2979FF, 0xFFD500F9, 0xFFFF1744
        };
        private final int swatchVal;
        private final int ringColor;
        private final float dp;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private SweepGradient cachedSweep;
        private int sweepW = -1;
        private int sweepH = -1;
        private boolean chosen;

        SwatchView(Context ctx, int swatchVal, int ringColor, float dp) {
            super(ctx);
            this.swatchVal = swatchVal;
            this.ringColor = ringColor;
            this.dp = dp;
        }

        void setChosen(boolean c) {
            if (chosen != c) { chosen = c; invalidate(); }
        }

        @Override
        protected void onDraw(Canvas canvas) {
            int w = getWidth(), h = getHeight();
            float cx = w * 0.5f, cy = h * 0.5f, r = Math.min(cx, cy) - dp * 2.5f;
            p.setStyle(Paint.Style.FILL);
            if (swatchVal == 1) {
                if (cachedSweep == null || sweepW != w || sweepH != h) {
                    cachedSweep = new SweepGradient(cx, cy, RAINBOW_RING, null);
                    sweepW = w;
                    sweepH = h;
                }
                p.setShader(cachedSweep);
                canvas.drawCircle(cx, cy, r, p);
                p.setShader(null);
            } else {
                p.setColor(swatchVal | 0xFF000000);
                canvas.drawCircle(cx, cy, r, p);
            }
            p.setStyle(Paint.Style.STROKE);
            if (chosen) {
                p.setStrokeWidth(2.2f * dp);
                p.setColor(ringColor);
                canvas.drawCircle(cx, cy, r + dp * 1.4f, p);
            } else {
                p.setStrokeWidth(0.8f * dp);
                p.setColor(0x38888888);
                canvas.drawCircle(cx, cy, r, p);
            }
        }
    }

    private static final class RgbMiniBoardView extends View implements Runnable {
        private static final int[] ROW_COUNTS = {7, 6, 5};
        private final String modeId;
        private final float dp;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();
        private final android.graphics.Rect visRect = new android.graphics.Rect();
        private boolean attached;
        private boolean selectedCard;
        private long activeSinceMs;
        private long manualTapAt;

        RgbMiniBoardView(Context ctx, String modeId, float dp) {
            super(ctx);
            this.modeId = modeId;
            this.dp = dp;
        }

        void setSelectedMode(boolean sel) {
            if (this.selectedCard == sel) return;
            this.selectedCard = sel;
            removeCallbacks(this);
            if (sel && attached && shouldAutoAnimateRgbCard(modeId, modeId)) {
                activeSinceMs = SystemClock.uptimeMillis();
                postOnAnimation(this);
            } else {
                invalidate();
            }
        }

        void pulsePreviewTap() {
            long now = SystemClock.uptimeMillis();
            manualTapAt = now;
            activeSinceMs = now;
            removeCallbacks(this);
            if (!"off".equals(modeId) && !"static".equals(modeId)) postOnAnimation(this);
            else invalidate();
        }

        @Override
        protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            attached = true;
            activeSinceMs = SystemClock.uptimeMillis();
            if (selectedCard && shouldAutoAnimateRgbCard(modeId, modeId)) {
                postOnAnimation(this);
            }
        }

        @Override
        protected void onDetachedFromWindow() {
            attached = false;
            removeCallbacks(this);
            super.onDetachedFromWindow();
        }

        @Override
        public void run() {
            if (!attached || !isShown()) return;
            long now = SystemClock.uptimeMillis();
            if (getLocalVisibleRect(visRect)) {
                invalidate();
            }
            if (now - activeSinceMs <= 4500L) {
                postDelayed(this, 52L);
            }
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;
            Context ctx = getContext();
            int rgbColor = BramsEffects.getRgbColor(ctx);
            int rgbSpeed = BramsEffects.getRgbSpeed(ctx);
            int backlight = BramsEffects.getBacklight(ctx);
            long now = SystemClock.uptimeMillis();

            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xFF15161A);
            rect.set(0, 0, w, h);
            canvas.drawRoundRect(rect, 7f * dp, 7f * dp, paint);

            float padX = 5f * dp, padY = 5f * dp;
            float innerW = w - padX * 2f, innerH = h - padY * 2f;
            float gap = 2.4f * dp, rowH = (innerH - gap * 2f) / 3f, kr = 2.6f * dp;

            int simActiveIdx = (int) ((now / 420L) % 18L);
            float simPhase = 1f - ((now % 420L) / 420f);
            float ripCenterX = padX + innerW * (0.25f + 0.5f * ((now / 950L) % 2L));
            float ripCenterY = padY + innerH * 0.5f;
            float ripAge = (now - (manualTapAt > 0 && now - manualTapAt < 800L ? manualTapAt : (now - (now % 950L))));

            int flatIdx = 0;
            for (int r = 0; r < 3; r++) {
                int cols = ROW_COUNTS[r];
                float top = padY + r * (rowH + gap);
                float rowInset = (r == 1) ? (innerW * 0.05f) : 0f;
                float availW = innerW - rowInset * 2f;
                float curX = padX + rowInset;

                for (int c = 0; c < cols; c++) {
                    float kw = (r == 2) ? (((availW - gap * 4f) / 7f) * (c == 2 ? 3f : 1f)) : ((availW - gap * (cols - 1)) / cols);
                    float cx = curX + kw * 0.5f, cy = top + rowH * 0.5f;
                    float react = 0f;
                    if ("reactive".equals(modeId)) {
                        if (flatIdx == simActiveIdx || flatIdx == ((simActiveIdx + 7) % 18)) react = simPhase;
                    } else if ("ripple".equals(modeId) && ripAge >= 0 && ripAge <= 780f) {
                        float prog = ripAge / 780f;
                        float ring = 1f - Math.abs((float) Math.hypot(cx - ripCenterX, cy - ripCenterY) - prog * innerW) / Math.max(1f, innerW * 0.28f);
                        if (ring > 0f) react = (1f - prog) * ring;
                    }
                    int col = BramsEffects.evalRgbColor(modeId, rgbColor, rgbSpeed, backlight, cx, cy, padX, padY, innerW, innerH, react, now, false);
                    if (col == 0) col = 0xFFD8DCE4;

                    rect.set(curX, top, curX + kw, top + rowH);
                    paint.setColor(BramsEffects.lerpColor(0.24f, 0xFF262830, col));
                    canvas.drawRoundRect(rect, kr, kr, paint);

                    float legW = Math.min(kw * 0.48f, 6f * dp);
                    paint.setColor(col | 0xFF000000);
                    canvas.drawRoundRect(cx - legW * 0.5f, cy - 0.9f * dp, cx + legW * 0.5f, cy + 0.9f * dp, dp, dp, paint);

                    curX += kw + gap;
                    flatIdx++;
                }
            }
        }
    }

    /** Interactive 3D Brams keycap previewing exact spring stiffness & damping on press/release. */
    static final class SpringPreviewView extends View implements Choreographer.FrameCallback {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float dp;
        private float pos;
        private float vel;
        private boolean held;
        private boolean running;
        private long lastNs;

        SpringPreviewView(Context ctx, float dp) {
            super(ctx);
            this.dp = dp;
            setClickable(true);
        }

        void triggerBounce(Context ctx) {
            held = false;
            pos = 1.0f;
            float sn = BramsEffects.getKeySpring(ctx) / 100f;
            vel = -(3.0f + sn * 12.0f);
            BramsSound.playFx(ctx, BramsSound.FX_KEYCAP);
            startLoop();
        }

        @Override
        public boolean onTouchEvent(MotionEvent ev) {
            int a = ev.getActionMasked();
            if (a == MotionEvent.ACTION_DOWN) {
                held = true;
                pos = Math.max(pos, 0.45f);
                BramsSound.onPointerDown(getContext(), 0, this);
                startLoop();
                return true;
            } else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
                held = false;
                float sn = BramsEffects.getKeySpring(getContext()) / 100f;
                vel = -(3.0f + sn * 12.0f);
                BramsSound.onPointerUp(0);
                startLoop();
                return true;
            }
            return super.onTouchEvent(ev);
        }

        private void startLoop() {
            if (!running) {
                running = true;
                lastNs = 0L;
                Choreographer.getInstance().postFrameCallback(this);
            }
        }

        @Override
        protected void onDetachedFromWindow() {
            running = false;
            Choreographer.getInstance().removeFrameCallback(this);
            super.onDetachedFromWindow();
        }

        @Override
        public void doFrame(long frameTimeNanos) {
            if (!running) return;
            float dt = (lastNs == 0L) ? 0.016f : ((frameTimeNanos - lastNs) * 1.0e-9f);
            lastNs = frameTimeNanos;
            if (dt <= 0f) dt = 0.008f;
            if (dt > 0.032f) dt = 0.032f;

            Context ctx = getContext();
            float k = held ? 1900f : BramsEffects.releaseStiffness(ctx);
            float z = held ? 0.88f : BramsEffects.releaseDamping(ctx);
            float c = 2f * z * (float) Math.sqrt(k);
            float target = held ? 1.0f : 0.0f;

            for (int s = 0; s < 2; s++) {
                float sub = dt * 0.5f;
                float f = -k * (pos - target) - c * vel;
                vel += f * sub;
                pos += vel * sub;
            }
            invalidate();
            if (!held && Math.abs(pos) < 0.004f && Math.abs(vel) < 0.04f) {
                pos = 0f; vel = 0f; running = false;
                invalidate();
            } else {
                Choreographer.getInstance().postFrameCallback(this);
            }
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;
            int[] pal = BramsThemes.resolveActivePalette(getContext());
            int face = pal != null ? (pal[BramsThemes.C_KEY_ACCENT] | 0xFF000000) : 0xFF007AFF;
            int skirt = pal != null ? (pal[BramsThemes.C_ACCENT_SKIRT_BOT] | 0xFF000000) : 0xFF004C99;
            int leg = pal != null ? (pal[BramsThemes.C_LEGEND_ACCENT] | 0xFF000000) : 0xFFFFFFFF;

            float padX = 5f * dp, padY = 4f * dp;
            float restSkirt = 4.6f * dp;
            float sink = Math.max(-2.2f * dp, pos * 3.5f * dp);
            float x = padX, y = padY + sink;
            float kw = w - padX * 2f, kh = h - padY * 2f - Math.max(0f, sink);
            float r = 7.5f * dp;

            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0x32000000);
            canvas.drawRoundRect(x, padY + 2.2f * dp, x + kw, h - padY + 2.2f * dp, r, r, paint);

            paint.setColor(skirt);
            canvas.drawRoundRect(x, y, x + kw, y + kh, r, r, paint);

            float curSkirt = Math.max(1.2f * dp, restSkirt - Math.max(0f, sink));
            paint.setColor(face);
            canvas.drawRoundRect(x + 1.4f * dp, y + 0.8f * dp, x + kw - 1.4f * dp, y + kh - curSkirt, r - dp, r - dp, paint);

            paint.setColor(leg);
            paint.setTextSize(12.5f * dp);
            paint.setTypeface(AppleHigUi.cachedTypeface(2));
            paint.setTextAlign(Paint.Align.CENTER);
            float textY = (y + (y + kh - curSkirt)) * 0.5f - ((paint.descent() + paint.ascent()) * 0.5f);
            canvas.drawText("Nảy", w * 0.5f, textY, paint);
        }
    }
}
