package com.bramsgboard.mod;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.res.ColorStateList;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.liquidglass.kb.LiquidBridge;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Apple HIG GboardPatches Studio for Stock Gboard mode (GBrams 1.2.9):
 * - Exposes all 10 GboardPatches Key Press Effects controls (master switch, intensity, 9 visual modes,
 *   10 effect palettes, 7 key-color modes, 10 key-color palettes, 6 key-motion modes, 4-slot custom
 *   effect/key colors, suggestion-strip motion toggle) + Symbol Footer Tab Order & Extended Symbols status.
 * - Isolates runtime key effects strictly to Stock Gboard ("gboard") so Brams 3D & LiquidGlass never
 *   suffer drawable wrapping or background leaks.
 * - Executes real-time damped key motion (Tilt, Slide, Shrink, Grow, Bounce) on Stock Gboard keys
 *   and suggestion chips without disturbing touch hit-boxes or spacebar gestures.
 */
public final class GBramsGboardPatchesUi {
    private static final int MATCH = -1;
    private static final int WRAP = -2;

    public static final String PREF_FILE_PATCHES = "gboard_patches_settings";
    public static final String PREF_FILE_FOOTER_ORDER = "gboard_symbol_footer_order";

    public static final String DEFAULT_CUSTOM_COLORS = "#FF5252,#FFB74D,#40C4FF,#E040FB";
    public static final int DEFAULT_EFFECT_INTENSITY = 85;
    public static final int DEFAULT_EFFECT_MODE = 3;
    public static final int DEFAULT_EFFECT_PALETTE = 0;
    public static final int DEFAULT_KEY_COLOR_MODE = 2;
    public static final int DEFAULT_KEY_COLOR_PALETTE = 0;
    public static final int DEFAULT_KEY_MOTION_MODE = 3;

    public static final String KEY_EFFECTS_MASTER = "pref_key_effects_master_enabled";
    public static final String KEY_EFFECT_INTENSITY = "pref_key_effects_intensity";
    public static final String KEY_EFFECT_MODE = "pref_key_effects_mode";
    public static final String KEY_EFFECT_PALETTE = "pref_key_effects_palette";
    public static final String KEY_KEY_COLOR_MODE = "pref_key_effects_key_color_mode";
    public static final String KEY_KEY_COLOR_PALETTE = "pref_key_effects_key_color_palette";
    public static final String KEY_KEY_MOTION_MODE = "pref_key_effects_key_motion_mode";
    public static final String KEY_EFFECT_CUSTOM_COLORS = "pref_key_effects_custom_colors";
    public static final String KEY_KEY_COLOR_CUSTOM_COLORS = "pref_key_effects_key_color_custom_colors";
    public static final String KEY_MOTION_ON_SUGGESTIONS = "pref_key_effects_motion_on_suggestions";
    public static final String KEY_FOOTER_ORDER = "pref_symbol_footer_order";

    public static final String FEATURE_KEY_PRESS_EFFECTS = "dev.jason.gboardpatches.feature.key_press_effects";
    public static final String FEATURE_CUSTOM_SYMBOLS = "dev.jason.gboardpatches.feature.custom_symbols";

    private static final String PATH_WAVEFORM =
            "M56,96v64a8,8,0,0,1-16,0V96a8,8,0,0,1,16,0ZM88,24a8,8,0,0,0-8,8V224a8,8,0,0,0,16,0V32A8,8,0,0,0,88,24Zm40,32a8,8,0,0,0-8,8V192a8,8,0,0,0,16,0V64A8,8,0,0,0,128,56Zm40,32a8,8,0,0,0-8,8v64a8,8,0,0,0,16,0V96A8,8,0,0,0,168,88Zm40-16a8,8,0,0,0-8,8v96a8,8,0,0,0,16,0V80A8,8,0,0,0,208,72Z";

    public static final String[] EFFECT_MODE_LABELS = {
        "Tắt", "Vệt sáng", "Bong bóng", "Màu nước", "Quầng sáng mềm",
        "Sóng màu nước", "Sóng màu", "Quét màu", "Nở hoa"
    };
    public static final String[] PALETTE_LABELS = {
        "Cầu vồng", "Bạc hà & trời", "Pastel tươi", "Xanh đại dương", "Đào & trời",
        "Mùa xuân", "Hoàng hôn mọng", "Tím neon", "Băng ngọc lục", "Tùy chỉnh"
    };
    public static final String[] KEY_COLOR_MODE_LABELS = {
        "Tắt", "Dấu chân", "Màu đơn", "Màu nước", "Giọt mực", "Chuyển sắc", "Đường viền"
    };
    public static final String[] KEY_MOTION_LABELS = {
        "Tắt", "Nghiêng", "Trượt", "Thu nhỏ", "Phóng to", "Nảy"
    };
    public static final String[] FOOTER_TAB_IDS = {
        "smiley", "gif_search_result", "sticker_search_result", "emoticon", "jasondev_symbol"
    };
    public static final String[] FOOTER_TAB_LABELS = {
        "Emoji", "GIF", "Nhãn dán", "Emoticon", "Ký hiệu mở rộng"
    };
    private static final int[] COLOR_PRESETS = {
        0xFFFF5252, 0xFFFFB74D, 0xFF40C4FF, 0xFFE040FB,
        AppleHigUi.IOS_RED, AppleHigUi.IOS_ORANGE, AppleHigUi.IOS_YELLOW, AppleHigUi.IOS_GREEN,
        AppleHigUi.IOS_TEAL, AppleHigUi.IOS_BLUE, AppleHigUi.IOS_PURPLE, AppleHigUi.IOS_PINK
    };

    private static final int TAG_KEY_MOTION_TICK = 0x62720390;
    private static final long MOTION_DURATION_MS = 240L;

    // Zero-I/O runtime cache for 0ms key touch dispatch
    private static volatile boolean sRuntimeCacheLoaded;
    private static volatile boolean sCachedMasterEnabled;
    private static volatile int sCachedMotionMode = DEFAULT_KEY_MOTION_MODE;
    private static volatile boolean sCachedMotionOnSuggestions;
    private static volatile int sCachedIntensity = DEFAULT_EFFECT_INTENSITY;

    private interface OptionSelectListener {
        void onSelect(int index);
    }

    private GBramsGboardPatchesUi() {}

    public static void invalidateRuntimeCache() {
        sRuntimeCacheLoaded = false;
    }

    private static void ensureRuntimeCache(Context ctx) {
        if (sRuntimeCacheLoaded || ctx == null) return;
        sCachedMasterEnabled = readSyncedBool(ctx, PREF_FILE_PATCHES, KEY_EFFECTS_MASTER, false);
        sCachedMotionMode = clamp(
                readSyncedInt(ctx, PREF_FILE_PATCHES, KEY_KEY_MOTION_MODE, DEFAULT_KEY_MOTION_MODE),
                0, KEY_MOTION_LABELS.length - 1);
        sCachedMotionOnSuggestions = readSyncedBool(ctx, PREF_FILE_PATCHES, KEY_MOTION_ON_SUGGESTIONS, false);
        sCachedIntensity = clamp(
                readSyncedInt(ctx, PREF_FILE_PATCHES, KEY_EFFECT_INTENSITY, DEFAULT_EFFECT_INTENSITY),
                20, 100);
        sRuntimeCacheLoaded = true;
    }

    public static boolean isEffectsMasterEnabled(Context ctx) {
        ensureRuntimeCache(ctx);
        return ctx != null
                ? (sRuntimeCacheLoaded ? sCachedMasterEnabled : readSyncedBool(ctx, PREF_FILE_PATCHES, KEY_EFFECTS_MASTER, false))
                : false;
    }

    public static boolean shouldAllowGboardKeyEffectsForEngine(String engineId) {
        return "gboard".equals(engineId);
    }

    /** Called by GboardKeyEffectsRuntime.smali to strictly isolate key effects to Stock Gboard mode. */
    public static boolean shouldAllowGboardKeyEffects(Context ctx) {
        if (ctx == null) return false;
        return shouldAllowGboardKeyEffectsForEngine(BramsThemes.getAppearanceEngine(ctx));
    }

    public static boolean shouldRunStockKeyMotion(
            String engineId,
            boolean masterOn,
            int motionMode,
            boolean isSuggestionOrHeader,
            boolean motionOnSuggestions,
            boolean isSpaceKey) {
        if (!shouldAllowGboardKeyEffectsForEngine(engineId) || !masterOn || motionMode <= 0 || isSpaceKey) {
            return false;
        }
        if (isSuggestionOrHeader && !motionOnSuggestions) {
            return false;
        }
        return motionMode <= 5;
    }

    /**
     * Pure damped motion evaluator matching GboardPatches EffectTileView / Studio preview:
     * writes [rotationDeg, txPx, tyPx, scaleX, scaleY] into outTransform (len >= 5).
     */
    public static void computeMotionTransform(
            int motionMode, float progress01, float intensityScale, float dp, float[] outTransform) {
        if (outTransform == null || outTransform.length < 5) return;
        outTransform[0] = 0f;
        outTransform[1] = 0f;
        outTransform[2] = 0f;
        outTransform[3] = 1f;
        outTransform[4] = 1f;
        if (motionMode <= 0 || progress01 <= 0f || progress01 >= 1f) {
            return;
        }
        float p = progress01 < 0f ? 0f : (progress01 > 1f ? 1f : progress01);
        float scale = Math.max(0.2f, Math.min(1.2f, intensityScale));
        float effDp = dp > 0.25f ? dp : 3.0f;
        float sin = (float) Math.sin(p * Math.PI) * (1.0f - 0.25f * p) * scale;
        if (motionMode == 1) {
            outTransform[0] = sin * -11.0f;
        } else if (motionMode == 2) {
            outTransform[1] = effDp * 5.2f * (float) Math.sin(p * Math.PI * 2.0) * (1.0f - p) * scale;
        } else if (motionMode == 3) {
            float s = 1.0f - sin * 0.20f;
            outTransform[3] = s;
            outTransform[4] = s;
        } else if (motionMode == 4) {
            float s = 1.0f + sin * 0.16f;
            outTransform[3] = s;
            outTransform[4] = s;
        } else if (motionMode == 5) {
            outTransform[2] = effDp * -7.0f * sin;
        }
    }

    private static View resolveMotionTargetView(View keyView) {
        if (keyView instanceof ViewGroup) {
            View host = keyView.findViewById(BramsThemes.ID_SOFTKEY_HOST);
            if (host != null && host != keyView && host.getVisibility() == View.VISIBLE
                    && host.getWidth() > 4 && host.getHeight() > 4) {
                return host;
            }
        }
        return keyView;
    }

    private static void resetMotionTransform(View v) {
        if (v == null) return;
        Object tick = v.getTag(TAG_KEY_MOTION_TICK);
        if (tick instanceof Runnable) {
            v.removeCallbacks((Runnable) tick);
            v.setTag(TAG_KEY_MOTION_TICK, null);
        }
        if (v.getRotation() != 0f) v.setRotation(0f);
        if (v.getTranslationX() != 0f) v.setTranslationX(0f);
        if (v.getTranslationY() != 0f) v.setTranslationY(0f);
        if (v.getScaleX() != 1f) v.setScaleX(1f);
        if (v.getScaleY() != 1f) v.setScaleY(1f);
    }

    /** Executes live damped keycap motion on Stock Gboard when enabled. */
    public static void onStockKeyMotionTouchDown(Context ctx, View keyView) {
        if (ctx == null || keyView == null) return;
        try {
            ensureRuntimeCache(ctx);
            String eng = BramsThemes.getAppearanceEngine(ctx);
            boolean inSug = BramsPrefs.inHeader(keyView) || BramsPrefs.isCandidate(keyView);
            boolean isSpace = !inSug && "space".equals(BramsPrefs.classifyKeyKind(keyView));
            final int mode = sCachedMotionMode;
            if (!shouldRunStockKeyMotion(eng, sCachedMasterEnabled, mode, inSug, sCachedMotionOnSuggestions, isSpace)) {
                return;
            }
            final View target = resolveMotionTargetView(keyView);
            if (target == null || !target.isAttachedToWindow()) return;
            resetMotionTransform(target);

            final float dp = ctx.getResources().getDisplayMetrics().density;
            final float intenScale = sCachedIntensity / 100.0f;
            final long startMs = SystemClock.uptimeMillis();
            final float[] buf = new float[5];
            Runnable tick = new Runnable() {
                @Override
                public void run() {
                    if (!target.isAttachedToWindow() || !shouldAllowGboardKeyEffects(target.getContext())) {
                        resetMotionTransform(target);
                        return;
                    }
                    long elapsed = SystemClock.uptimeMillis() - startMs;
                    if (elapsed >= MOTION_DURATION_MS) {
                        resetMotionTransform(target);
                        return;
                    }
                    float prog = Math.max(0.02f, elapsed / (float) MOTION_DURATION_MS);
                    computeMotionTransform(mode, prog, intenScale, dp, buf);
                    target.setRotation(buf[0]);
                    target.setTranslationX(buf[1]);
                    target.setTranslationY(buf[2]);
                    target.setScaleX(buf[3]);
                    target.setScaleY(buf[4]);
                    target.postOnAnimation(this);
                }
            };
            target.setTag(TAG_KEY_MOTION_TICK, tick);
            target.postOnAnimation(tick);
        } catch (Throwable ignore) {}
    }

    /** Restores wrapped GboardKeyEffects drawables & active motion transforms when leaving Stock Gboard mode. */
    public static void cleanupKeyEffectsTree(View root) {
        cleanupKeyEffectsTreeRecursive(root, 0);
    }

    private static void cleanupKeyEffectsTreeRecursive(View v, int depth) {
        if (v == null || depth > 14) return;
        try {
            resetMotionTransform(v);
            Drawable bg = v.getBackground();
            if (bg != null && bg.getClass().getName().startsWith("dev.jason.gboardpatches.extension.keyeffects.")) {
                Drawable unwrapped = LiquidBridge.unwrapDelegateDrawableField(bg);
                v.setBackground(unwrapped != bg ? unwrapped : null);
            }
            if (v instanceof ViewGroup) {
                ViewGroup vg = (ViewGroup) v;
                for (int i = 0, n = vg.getChildCount(); i < n; i++) {
                    cleanupKeyEffectsTreeRecursive(vg.getChildAt(i), depth + 1);
                }
            }
        } catch (Throwable ignore) {}
    }

    public static void populateGboardPatchesTab(
            final BramsSettingsActivity act,
            final LinearLayout host) {
        populateGboardPatchesTab(act, host, null);
    }

    public static void populateGboardPatchesTab(
            final BramsSettingsActivity act,
            final LinearLayout host,
            final Runnable onMutated) {
        if (act == null || host == null) return;
        host.removeAllViews();
        if (!BramsThemes.isGboardEngine(act)) {
            return;
        }
        final AppleHigUi.HigPalette p = act.hig;
        AppleHigUi.addSectionHeader(p, host, "GboardPatches");
        LinearLayout card1 = AppleHigUi.createInsetCard(p);

        AppleHigUi.addSwitchRow(
                p, card1, AppleHigUi.IOS_PINK, BramsLightsUi.PATH_SPARKLE,
                "Hiệu ứng nhấn phím",
                "Hiệu ứng hình ảnh khi chạm phím trên bàn phím Gboard gốc",
                readSyncedBool(act, PREF_FILE_PATCHES, KEY_EFFECTS_MASTER, false),
                new AppleHigUi.ToggleListener() {
                    @Override
                    public void onToggle(boolean checked) {
                        putSyncedBool(act, PREF_FILE_PATCHES, KEY_EFFECTS_MASTER, checked);
                        act.onSearchToggleMutated();
                        if (onMutated != null) onMutated.run();
                    }
                });

        AppleHigUi.addSliderRow(
                p, card1, AppleHigUi.IOS_ORANGE, BramsLightsUi.PATH_GAUGE,
                "Cường độ hiệu ứng", "%", 20, 100,
                clamp(readSyncedInt(act, PREF_FILE_PATCHES, KEY_EFFECT_INTENSITY, DEFAULT_EFFECT_INTENSITY), 20, 100),
                null,
                new AppleHigUi.SliderListener() {
                    @Override
                    public void onProgress(int value, boolean fromUser) {}

                    @Override
                    public void onStop(int value) {
                        putSyncedInt(act, PREF_FILE_PATCHES, KEY_EFFECT_INTENSITY, clamp(value, 20, 100));
                        if (onMutated != null) onMutated.run();
                    }
                });

        int effMode = clamp(
                readSyncedInt(act, PREF_FILE_PATCHES, KEY_EFFECT_MODE, DEFAULT_EFFECT_MODE),
                0, EFFECT_MODE_LABELS.length - 1);
        addPickerRow(
                p, card1, AppleHigUi.IOS_BLUE, AppleHigUi.ICON_MAGIC,
                "Kiểu hiệu ứng", null, EFFECT_MODE_LABELS[effMode],
                new Runnable() {
                    @Override
                    public void run() {
                        int cur = clamp(
                                readSyncedInt(act, PREF_FILE_PATCHES, KEY_EFFECT_MODE, DEFAULT_EFFECT_MODE),
                                0, EFFECT_MODE_LABELS.length - 1);
                        openOptionPicker(act, "Kiểu hiệu ứng", EFFECT_MODE_LABELS, cur, new OptionSelectListener() {
                            @Override
                            public void onSelect(int idx) {
                                putSyncedInt(act, PREF_FILE_PATCHES, KEY_EFFECT_MODE, idx);
                            }
                        });
                    }
                });

        int effPal = clamp(
                readSyncedInt(act, PREF_FILE_PATCHES, KEY_EFFECT_PALETTE, DEFAULT_EFFECT_PALETTE),
                0, PALETTE_LABELS.length - 1);
        addPickerRow(
                p, card1, AppleHigUi.IOS_PURPLE, BramsLightsUi.PATH_PALETTE,
                "Bảng màu hiệu ứng", null, PALETTE_LABELS[effPal],
                new Runnable() {
                    @Override
                    public void run() {
                        int cur = clamp(
                                readSyncedInt(act, PREF_FILE_PATCHES, KEY_EFFECT_PALETTE, DEFAULT_EFFECT_PALETTE),
                                0, PALETTE_LABELS.length - 1);
                        openOptionPicker(act, "Bảng màu hiệu ứng", PALETTE_LABELS, cur, new OptionSelectListener() {
                            @Override
                            public void onSelect(int idx) {
                                putSyncedInt(act, PREF_FILE_PATCHES, KEY_EFFECT_PALETTE, idx);
                            }
                        });
                    }
                });

        int keyColMode = clamp(
                readSyncedInt(act, PREF_FILE_PATCHES, KEY_KEY_COLOR_MODE, DEFAULT_KEY_COLOR_MODE),
                0, KEY_COLOR_MODE_LABELS.length - 1);
        addPickerRow(
                p, card1, AppleHigUi.IOS_TEAL, BramsLightsUi.PATH_HAND_TAP,
                "Màu phím khi nhấn", null, KEY_COLOR_MODE_LABELS[keyColMode],
                new Runnable() {
                    @Override
                    public void run() {
                        int cur = clamp(
                                readSyncedInt(act, PREF_FILE_PATCHES, KEY_KEY_COLOR_MODE, DEFAULT_KEY_COLOR_MODE),
                                0, KEY_COLOR_MODE_LABELS.length - 1);
                        openOptionPicker(act, "Màu phím khi nhấn", KEY_COLOR_MODE_LABELS, cur, new OptionSelectListener() {
                            @Override
                            public void onSelect(int idx) {
                                putSyncedInt(act, PREF_FILE_PATCHES, KEY_KEY_COLOR_MODE, idx);
                            }
                        });
                    }
                });

        int keyColPal = clamp(
                readSyncedInt(act, PREF_FILE_PATCHES, KEY_KEY_COLOR_PALETTE, DEFAULT_KEY_COLOR_PALETTE),
                0, PALETTE_LABELS.length - 1);
        addPickerRow(
                p, card1, AppleHigUi.IOS_CYAN, BramsLightsUi.PATH_PALETTE,
                "Bảng màu phím", null, PALETTE_LABELS[keyColPal],
                new Runnable() {
                    @Override
                    public void run() {
                        int cur = clamp(
                                readSyncedInt(act, PREF_FILE_PATCHES, KEY_KEY_COLOR_PALETTE, DEFAULT_KEY_COLOR_PALETTE),
                                0, PALETTE_LABELS.length - 1);
                        openOptionPicker(act, "Bảng màu phím", PALETTE_LABELS, cur, new OptionSelectListener() {
                            @Override
                            public void onSelect(int idx) {
                                putSyncedInt(act, PREF_FILE_PATCHES, KEY_KEY_COLOR_PALETTE, idx);
                            }
                        });
                    }
                });

        int motionIdx = clamp(
                readSyncedInt(act, PREF_FILE_PATCHES, KEY_KEY_MOTION_MODE, DEFAULT_KEY_MOTION_MODE),
                0, KEY_MOTION_LABELS.length - 1);
        addPickerRow(
                p, card1, AppleHigUi.IOS_GREEN, BramsLightsUi.PATH_ARROWS_SPRING,
                "Chuyển động phím", null, KEY_MOTION_LABELS[motionIdx],
                new Runnable() {
                    @Override
                    public void run() {
                        int cur = clamp(
                                readSyncedInt(act, PREF_FILE_PATCHES, KEY_KEY_MOTION_MODE, DEFAULT_KEY_MOTION_MODE),
                                0, KEY_MOTION_LABELS.length - 1);
                        openOptionPicker(act, "Chuyển động phím", KEY_MOTION_LABELS, cur, new OptionSelectListener() {
                            @Override
                            public void onSelect(int idx) {
                                putSyncedInt(act, PREF_FILE_PATCHES, KEY_KEY_MOTION_MODE, idx);
                            }
                        });
                    }
                });

        addPickerRow(
                p, card1, AppleHigUi.IOS_ORANGE, BramsLightsUi.PATH_PALETTE,
                "Màu tùy chỉnh hiệu ứng",
                "4 màu dùng khi bảng màu là Tùy chỉnh",
                colorSummary(readColorSlots(act, KEY_EFFECT_CUSTOM_COLORS)),
                new Runnable() {
                    @Override
                    public void run() {
                        openCustomColorsPage(act, "Màu tùy chỉnh hiệu ứng", KEY_EFFECT_CUSTOM_COLORS);
                    }
                });

        addPickerRow(
                p, card1, AppleHigUi.IOS_PINK, BramsLightsUi.PATH_PALETTE,
                "Màu tùy chỉnh phím",
                "4 màu dùng khi bảng màu phím là Tùy chỉnh",
                colorSummary(readColorSlots(act, KEY_KEY_COLOR_CUSTOM_COLORS)),
                new Runnable() {
                    @Override
                    public void run() {
                        openCustomColorsPage(act, "Màu tùy chỉnh phím", KEY_KEY_COLOR_CUSTOM_COLORS);
                    }
                });

        AppleHigUi.addSwitchRow(
                p, card1, AppleHigUi.IOS_BLUE, PATH_WAVEFORM,
                "Chuyển động trên gợi ý",
                "Cho phép hiệu ứng chuyển động chạy cả trên thanh gợi ý",
                readSyncedBool(act, PREF_FILE_PATCHES, KEY_MOTION_ON_SUGGESTIONS, false),
                new AppleHigUi.ToggleListener() {
                    @Override
                    public void onToggle(boolean checked) {
                        putSyncedBool(act, PREF_FILE_PATCHES, KEY_MOTION_ON_SUGGESTIONS, checked);
                        if (onMutated != null) onMutated.run();
                    }
                });

        AppleHigUi.mountInsetCard(p, host, card1);

        LinearLayout card2 = AppleHigUi.createInsetCard(p);
        addPickerRow(
                p, card2, AppleHigUi.IOS_YELLOW, AppleHigUi.ICON_SMILE,
                "Thứ tự tab ký hiệu",
                "Sắp xếp Emoji, GIF, Nhãn dán, Emoticon và Ký hiệu mở rộng",
                footerOrderSummary(readFooterOrder(act)),
                new Runnable() {
                    @Override
                    public void run() {
                        openFooterOrderSubPage(act);
                    }
                });
        addStatusRow(
                p, card2, AppleHigUi.IOS_GREEN, AppleHigUi.ICON_MAGIC,
                "Ký hiệu mở rộng",
                "Bàn phím ký hiệu tuỳ chỉnh của GboardPatches đã sẵn sàng",
                hasFeature(act, FEATURE_CUSTOM_SYMBOLS) ? "Bật" : "Tắt");
        AppleHigUi.mountInsetCard(p, host, card2);

        AppleHigUi.addSectionFooter(
                p, host,
                "Các tuỳ chọn này chỉ áp dụng cho chế độ bàn phím Gboard gốc và được lưu trực tiếp vào cấu hình GboardPatches.");
    }

    public static void openFooterOrderSubPage(final BramsSettingsActivity act) {
        if (act == null) return;
        act.openSubPage("Ánh sáng", "Thứ tự tab ký hiệu", new BramsSettingsActivity.SubPageBuilder() {
            @Override
            public void populate(BramsSettingsActivity a, LinearLayout subHost) {
                populateFooterOrderPage(a, subHost);
            }
        });
    }

    private static void addPickerRow(
            AppleHigUi.HigPalette p,
            LinearLayout card,
            int badgeColor,
            String iconPath,
            String title,
            String subtitle,
            String valueText,
            Runnable onClick) {
        AppleHigUi.addNavigationRow(p, card, badgeColor, iconPath, title, subtitle, valueText, onClick);
    }

    private static void addStatusRow(
            AppleHigUi.HigPalette p,
            LinearLayout card,
            int badgeColor,
            String iconPath,
            String title,
            String subtitle,
            String statusText) {
        AppleHigUi.addInsetSeparator(p, card, iconPath != null);
        LinearLayout row = new LinearLayout(p.ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(p.px(48f));
        row.setPadding(p.px(16f), p.px(subtitle != null ? 10f : 11f), p.px(14f), p.px(subtitle != null ? 10f : 11f));

        View badge = AppleHigUi.createSquircleBadge(p, badgeColor, iconPath);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(p.px(AppleHigUi.BADGE_DP), p.px(AppleHigUi.BADGE_DP));
        blp.rightMargin = p.px(12f);
        row.addView(badge, blp);

        LinearLayout textCol = new LinearLayout(p.ctx);
        textCol.setOrientation(LinearLayout.VERTICAL);
        textCol.setMinimumWidth(p.px(116f));
        textCol.addView(AppleHigUi.label(p.ctx, title, 16f, p.label, 1));
        if (subtitle != null && !subtitle.isEmpty()) {
            TextView sub = AppleHigUi.label(p.ctx, subtitle, 12.5f, p.secondaryLabel, 0);
            sub.setPadding(0, p.px(2f), p.px(6f), 0);
            textCol.addView(sub);
        }
        row.addView(textCol, new LinearLayout.LayoutParams(0, WRAP, 1f));

        TextView valTv = AppleHigUi.label(p.ctx, statusText != null ? statusText : "", 14.5f, p.blue, 1);
        valTv.setSingleLine(true);
        row.addView(valTv, new LinearLayout.LayoutParams(WRAP, WRAP));
        card.addView(row, new LinearLayout.LayoutParams(MATCH, WRAP));
    }

    private static void openOptionPicker(
            BramsSettingsActivity act,
            final String title,
            final String[] options,
            final int selectedIdx,
            final OptionSelectListener listener) {
        act.openSubPage("Ánh sáng", title, new BramsSettingsActivity.SubPageBuilder() {
            @Override
            public void populate(BramsSettingsActivity a, LinearLayout subHost) {
                populateOptionPickerPage(a, subHost, title, options, selectedIdx, listener);
            }
        });
    }

    private static void populateOptionPickerPage(
            final BramsSettingsActivity act,
            final LinearLayout host,
            final String title,
            final String[] options,
            int selectedIdx,
            final OptionSelectListener listener) {
        AppleHigUi.HigPalette p = act.hig;
        host.removeAllViews();
        LinearLayout card = AppleHigUi.createInsetCard(p);
        for (int i = 0; i < options.length; i++) {
            final int idx = i;
            addOptionRow(p, card, options[i], i == selectedIdx, new Runnable() {
                @Override
                public void run() {
                    if (listener != null) {
                        listener.onSelect(idx);
                    }
                    BramsSound.playFx(act, BramsSound.FX_SWITCH);
                    populateOptionPickerPage(act, host, title, options, idx, listener);
                }
            });
        }
        AppleHigUi.mountInsetCard(p, host, card);
        AppleHigUi.addSectionFooter(p, host, "Chạm vào một lựa chọn để áp dụng ngay.");
    }

    private static void addOptionRow(
            AppleHigUi.HigPalette p,
            LinearLayout card,
            String labelText,
            boolean selected,
            final Runnable onClick) {
        AppleHigUi.addInsetSeparator(p, card, false);
        LinearLayout row = new LinearLayout(p.ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(p.px(48f));
        row.setPadding(p.px(16f), p.px(11f), p.px(14f), p.px(11f));
        row.setClickable(true);
        AppleHigUi.applyRowRipple(p.ctx, row, p);

        LinearLayout col = new LinearLayout(p.ctx);
        col.setOrientation(LinearLayout.VERTICAL);
        col.addView(AppleHigUi.label(p.ctx, labelText, 16f, p.label, 1));
        row.addView(col, new LinearLayout.LayoutParams(0, WRAP, 1f));

        if (selected) {
            row.addView(
                    new AppleHigUi.VectorGlyphView(p.ctx, AppleHigUi.ICON_CHECK, p.blue),
                    new LinearLayout.LayoutParams(p.px(18f), p.px(18f)));
        }
        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (onClick != null) onClick.run();
            }
        });
        card.addView(row, new LinearLayout.LayoutParams(MATCH, WRAP));
    }

    public static void populateFooterOrderPage(final BramsSettingsActivity act, final LinearLayout host) {
        AppleHigUi.HigPalette p = act.hig;
        host.removeAllViews();
        final List<String> order = readFooterOrder(act);
        LinearLayout card = AppleHigUi.createInsetCard(p);
        for (int i = 0; i < order.size(); i++) {
            final int idx = i;
            addFooterOrderRow(
                    p, card, order.get(i), i, order.size(),
                    new Runnable() {
                        @Override
                        public void run() {
                            writeFooterOrder(act, reorderFooterTab(order, idx, idx - 1));
                            populateFooterOrderPage(act, host);
                        }
                    },
                    new Runnable() {
                        @Override
                        public void run() {
                            writeFooterOrder(act, reorderFooterTab(order, idx, idx + 1));
                            populateFooterOrderPage(act, host);
                        }
                    });
        }
        AppleHigUi.mountInsetCard(p, host, card);

        LinearLayout resetCard = AppleHigUi.createInsetCard(p);
        AppleHigUi.addNavigationRow(
                p, resetCard, AppleHigUi.IOS_GRAY, AppleHigUi.ICON_CLOCK,
                "Khôi phục mặc định",
                "Đưa thứ tự tab ký hiệu về bố cục GboardPatches gốc",
                null,
                new Runnable() {
                    @Override
                    public void run() {
                        writeFooterOrder(act, defaultFooterOrder());
                        populateFooterOrderPage(act, host);
                    }
                });
        AppleHigUi.mountInsetCard(p, host, resetCard);
        AppleHigUi.addSectionFooter(p, host, "Kéo thứ tự bằng nút lên/xuống; thay đổi áp dụng ngay trên bàn phím.");
    }

    private static void addFooterOrderRow(
            AppleHigUi.HigPalette p,
            LinearLayout card,
            String tabId,
            int idx,
            int total,
            Runnable onMoveUp,
            Runnable onMoveDown) {
        AppleHigUi.addInsetSeparator(p, card, false);
        LinearLayout row = new LinearLayout(p.ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(p.px(52f));
        row.setPadding(p.px(16f), p.px(8f), p.px(12f), p.px(8f));

        TextView numTv = AppleHigUi.label(p.ctx, String.valueOf(idx + 1), 15f, p.secondaryLabel, 1);
        numTv.setMinWidth(p.px(22f));
        row.addView(numTv, new LinearLayout.LayoutParams(p.px(22f), WRAP));

        LinearLayout textCol = new LinearLayout(p.ctx);
        textCol.setOrientation(LinearLayout.VERTICAL);
        textCol.addView(AppleHigUi.label(p.ctx, footerTabLabel(tabId), 16f, p.label, 1));
        textCol.addView(AppleHigUi.label(p.ctx, tabId, 11.5f, p.tertiaryLabel, 0));
        row.addView(textCol, new LinearLayout.LayoutParams(0, WRAP, 1f));

        row.addView(makeMoveButton(p, AppleHigUi.ICON_CHEVRON_RIGHT, -90f, idx > 0, onMoveUp));
        row.addView(makeMoveButton(p, AppleHigUi.ICON_CHEVRON_RIGHT, 90f, idx < total - 1, onMoveDown));
        card.addView(row, new LinearLayout.LayoutParams(MATCH, WRAP));
    }

    private static View makeMoveButton(
            final AppleHigUi.HigPalette p,
            String iconPath,
            float rotDeg,
            final boolean enabled,
            final Runnable onClick) {
        FrameLayout btn = new FrameLayout(p.ctx);
        btn.setClickable(enabled);
        btn.setAlpha(enabled ? 1.0f : 0.32f);

        GradientDrawable circle = new GradientDrawable();
        circle.setShape(GradientDrawable.OVAL);
        circle.setColor(p.tertiary);
        GradientDrawable mask = new GradientDrawable();
        mask.setShape(GradientDrawable.OVAL);
        mask.setColor(0xFFFFFFFF);
        btn.setBackground(new RippleDrawable(
                ColorStateList.valueOf(p.dark ? 0x25FFFFFF : 0x14000000), circle, mask));

        AppleHigUi.VectorGlyphView ic = new AppleHigUi.VectorGlyphView(p.ctx, iconPath, p.secondaryLabel);
        ic.setRotation(rotDeg);
        btn.addView(ic, new FrameLayout.LayoutParams(p.px(15f), p.px(15f), Gravity.CENTER));

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(p.px(34f), p.px(34f));
        lp.leftMargin = p.px(6f);
        btn.setLayoutParams(lp);
        btn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (enabled && onClick != null) {
                    BramsSound.playFx(p.ctx, BramsSound.FX_SWITCH);
                    onClick.run();
                }
            }
        });
        return btn;
    }

    public static List<String> reorderFooterTab(List<String> source, int fromIdx, int toIdx) {
        ArrayList<String> copy = new ArrayList<String>(source != null ? source : defaultFooterOrder());
        if (fromIdx < 0 || fromIdx >= copy.size() || toIdx < 0 || toIdx >= copy.size() || fromIdx == toIdx) {
            return copy;
        }
        String moved = copy.remove(fromIdx);
        copy.add(toIdx, moved);
        return copy;
    }

    private static void openCustomColorsPage(
            BramsSettingsActivity act, final String title, final String prefKey) {
        act.openSubPage("Ánh sáng", title, new BramsSettingsActivity.SubPageBuilder() {
            @Override
            public void populate(BramsSettingsActivity a, LinearLayout subHost) {
                populateCustomColorsPage(a, subHost, title, prefKey);
            }
        });
    }

    private static void populateCustomColorsPage(
            final BramsSettingsActivity act,
            final LinearLayout host,
            final String title,
            final String prefKey) {
        AppleHigUi.HigPalette p = act.hig;
        host.removeAllViews();
        final int[] slots = readColorSlots(act, prefKey);

        for (int s = 0; s < 4; s++) {
            final int slotIdx = s;
            AppleHigUi.addSectionHeader(p, host, "Màu " + (s + 1));
            LinearLayout card = AppleHigUi.createInsetCard(p);

            LinearLayout curRow = new LinearLayout(act);
            curRow.setOrientation(LinearLayout.HORIZONTAL);
            curRow.setGravity(Gravity.CENTER_VERTICAL);
            curRow.setPadding(p.px(16f), p.px(10f), p.px(14f), p.px(6f));

            GradientDrawable curDot = new GradientDrawable();
            curDot.setShape(GradientDrawable.OVAL);
            curDot.setColor(slots[slotIdx]);
            View dotView = new View(act);
            dotView.setBackground(curDot);
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(p.px(24f), p.px(24f));
            dlp.rightMargin = p.px(10f);
            curRow.addView(dotView, dlp);
            curRow.addView(
                    AppleHigUi.label(act, colorHex(slots[slotIdx]), 14.5f, p.secondaryLabel, 1),
                    new LinearLayout.LayoutParams(WRAP, WRAP));
            card.addView(curRow, new LinearLayout.LayoutParams(MATCH, WRAP));

            // 2 rows of 6 color swatches (4 default GboardPatches slots + 8 Apple HIG colors)
            int cols = 6;
            for (int r = 0; r < COLOR_PRESETS.length; r += cols) {
                LinearLayout swatchRow = new LinearLayout(act);
                swatchRow.setOrientation(LinearLayout.HORIZONTAL);
                swatchRow.setGravity(Gravity.CENTER_VERTICAL);
                swatchRow.setPadding(
                        p.px(12f),
                        p.px(r == 0 ? 6f : 4f),
                        p.px(12f),
                        p.px(r + cols >= COLOR_PRESETS.length ? 12f : 4f));
                for (int c = 0; c < cols && (r + c) < COLOR_PRESETS.length; c++) {
                    final int presetCol = COLOR_PRESETS[r + c];
                    boolean chosen = ((presetCol & 0x00FFFFFF) == (slots[slotIdx] & 0x00FFFFFF));
                    View sw = new View(act);
                    GradientDrawable bg = new GradientDrawable();
                    bg.setShape(GradientDrawable.OVAL);
                    bg.setColor(presetCol);
                    if (chosen) {
                        bg.setStroke(Math.max(1, p.px(2.2f)), p.label);
                    }
                    GradientDrawable mask = new GradientDrawable();
                    mask.setShape(GradientDrawable.OVAL);
                    mask.setColor(0xFFFFFFFF);
                    sw.setBackground(new RippleDrawable(
                            ColorStateList.valueOf(p.dark ? 0x25FFFFFF : 0x14000000), bg, mask));
                    sw.setClickable(true);
                    LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(0, p.px(32f), 1f);
                    slp.leftMargin = c == 0 ? 0 : p.px(5f);
                    slp.rightMargin = c == cols - 1 ? 0 : p.px(5f);
                    sw.setOnClickListener(new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            slots[slotIdx] = presetCol;
                            writeColorSlots(act, prefKey, slots);
                            BramsSound.playFx(act, BramsSound.FX_SWITCH);
                            populateCustomColorsPage(act, host, title, prefKey);
                        }
                    });
                    swatchRow.addView(sw, slp);
                }
                card.addView(swatchRow, new LinearLayout.LayoutParams(MATCH, WRAP));
            }
            AppleHigUi.mountInsetCard(p, host, card);
        }

        LinearLayout resetCard = AppleHigUi.createInsetCard(p);
        AppleHigUi.addNavigationRow(
                p, resetCard, AppleHigUi.IOS_GRAY, AppleHigUi.ICON_CLOCK,
                "Khôi phục 4 màu mặc định",
                DEFAULT_CUSTOM_COLORS,
                null,
                new Runnable() {
                    @Override
                    public void run() {
                        writeColorSlots(act, prefKey, defaultColorSlots());
                        BramsSound.playFx(act, BramsSound.FX_SWITCH);
                        populateCustomColorsPage(act, host, title, prefKey);
                    }
                });
        AppleHigUi.mountInsetCard(p, host, resetCard);
        AppleHigUi.addSectionFooter(
                p, host,
                "Chọn một màu cho từng vị trí; bảng màu sẽ dùng 4 màu này khi đặt ở chế độ Tùy chỉnh.");
    }

    public static String colorHex(int color) {
        return String.format(Locale.US, "#%06X", Integer.valueOf(color & 0x00FFFFFF));
    }

    public static String colorSummary(int[] slots) {
        if (slots == null || slots.length < 4) {
            return "#FF5252, #FFB74D, #40C4FF, #E040FB";
        }
        StringBuilder sb = new StringBuilder(32);
        for (int i = 0; i < 4; i++) {
            if (i > 0) sb.append(", ");
            sb.append(colorHex(slots[i]));
        }
        return sb.toString();
    }

    public static int parseColor(String raw, int fallback) {
        if (raw == null) return fallback;
        String trim = raw.trim();
        if (trim.startsWith("#")) {
            trim = trim.substring(1);
        }
        try {
            if (trim.length() == 6) {
                return ((int) Long.parseLong(trim, 16)) | 0xFF000000;
            }
            if (trim.length() == 8) {
                return (int) Long.parseLong(trim, 16);
            }
        } catch (Throwable ignore) {}
        return fallback;
    }

    public static int[] defaultColorSlots() {
        return new int[]{0xFFFF5252, 0xFFFFB74D, 0xFF40C4FF, 0xFFE040FB};
    }

    public static int[] parseColorSlots(String raw) {
        int[] defaults = defaultColorSlots();
        if (raw == null || raw.trim().isEmpty()) {
            return defaults;
        }
        String[] parts = raw.trim().split("[,;\\s]+");
        int[] out = new int[4];
        for (int i = 0; i < 4; i++) {
            out[i] = i < parts.length ? parseColor(parts[i], defaults[i]) : defaults[i];
        }
        return out;
    }

    private static int[] readColorSlots(Context ctx, String prefKey) {
        return parseColorSlots(readSyncedString(ctx, PREF_FILE_PATCHES, prefKey, null));
    }

    private static void writeColorSlots(Context ctx, String prefKey, int[] slots) {
        if (slots == null || slots.length < 4) return;
        StringBuilder sb = new StringBuilder(35);
        for (int i = 0; i < 4; i++) {
            if (i > 0) sb.append(',');
            sb.append(colorHex(slots[i]));
        }
        putSyncedString(ctx, PREF_FILE_PATCHES, prefKey, sb.toString());
    }

    public static List<String> defaultFooterOrder() {
        ArrayList<String> list = new ArrayList<String>(FOOTER_TAB_IDS.length);
        for (int i = 0; i < FOOTER_TAB_IDS.length; i++) {
            list.add(FOOTER_TAB_IDS[i]);
        }
        return list;
    }

    public static List<String> sanitizeFooterOrder(String rawCsv, boolean customSymbolsAvailable) {
        ArrayList<String> avail = new ArrayList<String>(FOOTER_TAB_IDS.length);
        for (int i = 0; i < FOOTER_TAB_IDS.length; i++) {
            String id = FOOTER_TAB_IDS[i];
            if (customSymbolsAvailable || !"jasondev_symbol".equals(id)) {
                avail.add(id);
            }
        }
        ArrayList<String> out = new ArrayList<String>(avail.size());
        if (rawCsv != null && !rawCsv.trim().isEmpty()) {
            String[] parts = rawCsv.split(",");
            for (int i = 0; i < parts.length; i++) {
                String t = parts[i] != null ? parts[i].trim() : "";
                if (avail.contains(t) && !out.contains(t)) {
                    out.add(t);
                }
            }
        }
        for (int i = 0; i < avail.size(); i++) {
            String id = avail.get(i);
            if (!out.contains(id)) {
                out.add(id);
            }
        }
        return out;
    }

    public static List<String> readFooterOrder(Context ctx) {
        boolean hasCustomSym = ctx == null || hasFeature(ctx, FEATURE_CUSTOM_SYMBOLS);
        String raw = readSyncedString(ctx, PREF_FILE_FOOTER_ORDER, KEY_FOOTER_ORDER, null);
        return sanitizeFooterOrder(raw, hasCustomSym);
    }

    private static void writeFooterOrder(Context ctx, List<String> order) {
        if (ctx == null || order == null || order.isEmpty()) return;
        StringBuilder raw = new StringBuilder(80);
        for (int i = 0; i < order.size(); i++) {
            if (i > 0) raw.append(',');
            raw.append(order.get(i));
        }
        List<String> sanitized = sanitizeFooterOrder(raw.toString(), hasFeature(ctx, FEATURE_CUSTOM_SYMBOLS));
        StringBuilder sb = new StringBuilder(80);
        for (int i = 0; i < sanitized.size(); i++) {
            if (i > 0) sb.append(',');
            sb.append(sanitized.get(i));
        }
        putSyncedString(ctx, PREF_FILE_FOOTER_ORDER, KEY_FOOTER_ORDER, sb.toString());
        invalidateFooterOrderRuntime();
    }

    public static void invalidateFooterOrderRuntime() {
        try {
            Class.forName("dev.jason.gboardpatches.extension.symbolfooter.GboardSymbolFooterOrderRuntime")
                    .getMethod("invalidateCachedSettings")
                    .invoke(null);
        } catch (Throwable ignore) {}
    }

    public static String footerTabLabel(String tabId) {
        for (int i = 0; i < FOOTER_TAB_IDS.length; i++) {
            if (FOOTER_TAB_IDS[i].equals(tabId)) {
                return FOOTER_TAB_LABELS[i];
            }
        }
        return tabId != null ? tabId : "";
    }

    public static String footerOrderSummary(List<String> order) {
        if (order == null || order.isEmpty()) return "Mặc định";
        StringBuilder sb = new StringBuilder(48);
        for (int i = 0; i < order.size(); i++) {
            if (i > 0) sb.append(" \u2192 ");
            sb.append(footerTabLabel(order.get(i)));
        }
        return sb.toString();
    }

    public static boolean hasFeature(Context ctx, String metaKey) {
        if (ctx == null || metaKey == null || metaKey.isEmpty()) return false;
        try {
            Context app = ctx.getApplicationContext() != null ? ctx.getApplicationContext() : ctx;
            ApplicationInfo info = app.getPackageManager().getApplicationInfo(app.getPackageName(), 128);
            return info != null && info.metaData != null && info.metaData.getBoolean(metaKey, false);
        } catch (Throwable ignore) {
            return false;
        }
    }

    private static int clamp(int v, int min, int max) {
        return v < min ? min : (v > max ? max : v);
    }

    private static SharedPreferences openCePrefs(Context ctx, String name) {
        if (ctx == null) return null;
        Context app = ctx.getApplicationContext() != null ? ctx.getApplicationContext() : ctx;
        try {
            return app.getSharedPreferences(name, 0);
        } catch (Throwable ignore) {
            return null;
        }
    }

    private static SharedPreferences openDevicePrefs(Context ctx, String name) {
        if (ctx == null) return null;
        Context app = ctx.getApplicationContext() != null ? ctx.getApplicationContext() : ctx;
        if (Build.VERSION.SDK_INT >= 24) {
            try {
                Context dp = app.createDeviceProtectedStorageContext();
                if (dp != null) app = dp;
            } catch (Throwable ignore) {}
        }
        try {
            return app.getSharedPreferences(name, 0);
        } catch (Throwable ignore) {
            return null;
        }
    }

    private static Object readSyncedValue(Context ctx, String file, String key) {
        SharedPreferences ce = openCePrefs(ctx, file);
        if (ce != null && ce.contains(key)) {
            return ce.getAll().get(key);
        }
        SharedPreferences de = openDevicePrefs(ctx, file);
        if (de != null && de.contains(key)) {
            return de.getAll().get(key);
        }
        return null;
    }

    public static boolean readSyncedBool(Context ctx, String file, String key, boolean defVal) {
        Object v = readSyncedValue(ctx, file, key);
        if (v instanceof Boolean) return ((Boolean) v).booleanValue();
        if (v instanceof Number) return ((Number) v).intValue() != 0;
        if (v instanceof String) return Boolean.parseBoolean((String) v);
        return defVal;
    }

    public static int readSyncedInt(Context ctx, String file, String key, int defVal) {
        Object v = readSyncedValue(ctx, file, key);
        if (v instanceof Number) return ((Number) v).intValue();
        if (v instanceof String) {
            try {
                return Integer.parseInt(((String) v).trim());
            } catch (Throwable ignore) {}
        }
        if (v instanceof Boolean) return ((Boolean) v).booleanValue() ? 1 : 0;
        return defVal;
    }

    public static String readSyncedString(Context ctx, String file, String key, String defVal) {
        Object v = readSyncedValue(ctx, file, key);
        return v != null ? String.valueOf(v) : defVal;
    }

    public static void putSyncedBool(Context ctx, String file, String key, boolean val) {
        SharedPreferences ce = openCePrefs(ctx, file);
        if (ce != null) {
            ce.edit().putBoolean(key, val).commit();
        }
        SharedPreferences de = openDevicePrefs(ctx, file);
        if (de != null && de != ce) {
            de.edit().putBoolean(key, val).commit();
        }
        if (KEY_EFFECTS_MASTER.equals(key)) sCachedMasterEnabled = val;
        else if (KEY_MOTION_ON_SUGGESTIONS.equals(key)) sCachedMotionOnSuggestions = val;
        else invalidateRuntimeCache();
    }

    public static void putSyncedInt(Context ctx, String file, String key, int val) {
        SharedPreferences ce = openCePrefs(ctx, file);
        if (ce != null) {
            ce.edit().putInt(key, val).commit();
        }
        SharedPreferences de = openDevicePrefs(ctx, file);
        if (de != null && de != ce) {
            de.edit().putInt(key, val).commit();
        }
        if (KEY_KEY_MOTION_MODE.equals(key)) sCachedMotionMode = clamp(val, 0, KEY_MOTION_LABELS.length - 1);
        else if (KEY_EFFECT_INTENSITY.equals(key)) sCachedIntensity = clamp(val, 20, 100);
        else invalidateRuntimeCache();
    }

    public static void putSyncedString(Context ctx, String file, String key, String val) {
        SharedPreferences ce = openCePrefs(ctx, file);
        if (ce != null) {
            ce.edit().putString(key, val).commit();
        }
        SharedPreferences de = openDevicePrefs(ctx, file);
        if (de != null && de != ce) {
            de.edit().putString(key, val).commit();
        }
    }
}
