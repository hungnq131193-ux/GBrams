package com.bramsgboard.mod;

import android.animation.TimeInterpolator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Resources;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Outline;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.TextUtils;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Apple Human Interface Guidelines (iOS 17/18 Settings) Design System for GBrams 1.0.2.
 * Provides authentic iOS semantic colors, borderless 12dp Inset Grouped cards, 54dp icon-aligned
 */
public final class AppleHigUi {
    public static final String GBRAMS_VERSION = "1.4.8";
    public static final int MATCH = -1;
    public static final int WRAP = -2;

    /** 4 unified, zero-overlap functional domains in GBrams 1.0.2. */
    public static final String[] TAB_IDS = {"themes", "sound", "lights", "typing"};
    public static final String[] TAB_LABELS = {"Giao diện", "Cảm giác gõ", "Ánh sáng", "Bàn phím"};

    // Semantic iOS Settings Squircle Icon Colors
    public static final int IOS_BLUE = 0xFF007AFF;
    public static final int IOS_INDIGO = 0xFF5856D6;
    public static final int IOS_PURPLE = 0xFFAF52DE;
    public static final int IOS_PINK = 0xFFFF2D55;
    public static final int IOS_RED = 0xFFFF3B30;
    public static final int IOS_ORANGE = 0xFFFF9500;
    public static final int IOS_YELLOW = 0xFFFFCC00;
    public static final int IOS_GREEN = 0xFF34C759;
    public static final int IOS_TEAL = 0xFF30B0C7;
    public static final int IOS_CYAN = 0xFF32ADE6;
    public static final int IOS_GRAY = 0xFF8E8E93;

    // Crisp 256x256 Vector Icons (SF Symbols / Phosphor clean geometric paths)
    public static final String ICON_PALETTE = BramsLightsUi.PATH_PALETTE;
    public static final String ICON_WAVE = BramsSoundUi.PATH_WAVEFORM;
    public static final String ICON_SPARKLE = BramsLightsUi.PATH_SPARKLE;
    public static final String ICON_SPEAKER = BramsSoundUi.PATH_SPEAKER_HIGH;
    public static final String ICON_SPEAKER_LOW = BramsSoundUi.PATH_SPEAKER_SIMPLE_HIGH;
    public static final String ICON_MUTE = BramsSoundUi.PATH_SPEAKER_SLASH;
    public static final String ICON_SUN = BramsLightsUi.PATH_SUN;
    public static final String ICON_LIGHTBULB = BramsLightsUi.PATH_LIGHTBULB;
    public static final String ICON_DROP = BramsLightsUi.PATH_DROP_HALF;
    public static final String ICON_RAINBOW = BramsLightsUi.PATH_RAINBOW;
    public static final String ICON_GAUGE = BramsLightsUi.PATH_GAUGE;
    public static final String ICON_HAND_TAP = BramsLightsUi.PATH_HAND_TAP;
    public static final String ICON_SPRING = BramsLightsUi.PATH_ARROWS_SPRING;

    public static final String ICON_KEYBOARD =
            "M224,56H32A24,24,0,0,0,8,80V176a24,24,0,0,0,24,24H224a24,24,0,0,0,24-24V80A24,24,0,0,0,224,56Zm8,120a8,8,0,0,1-8,8H32a8,8,0,0,1-8-8V80a8,8,0,0,1,8-8H224a8,8,0,0,1,8,8ZM64,104h16v16H64Zm32,0h16v16H96Zm32,0h16v16H128Zm32,0h16v16H160Zm32,0h16v16H192ZM48,132H64v16H48Zm32,0H176v16H80Zm112,0h16v16H192Z";
    public static final String ICON_GLOBE =
            "M128,24A104,104,0,1,0,232,128,104.11,104.11,0,0,0,128,24Zm87.63,96H175.8c-1.48-28.48-10.22-55.06-25.12-77A88.2,88.2,0,0,1,215.63,120ZM128,215.89c-18.73-20.27-30.14-48.13-31.77-79.89h63.54C158.14,167.76,146.73,195.62,128,215.89ZM96.23,120C97.86,88.24,109.27,60.38,128,40.11c18.73,20.27,30.14,48.13,31.77,79.89Zm9.09-77c-14.9,21.94-23.64,48.52-25.12,77H40.37A88.2,88.2,0,0,1,105.32,43ZM40.37,136H80.2c1.48,28.48,10.22,55.06,25.12,77A88.2,88.2,0,0,1,40.37,136Zm110.31,77c14.9-21.94,23.64-48.52,25.12-77h39.83A88.2,88.2,0,0,1,150.68,213Z";
    public static final String ICON_BOOK =
            "M208,24H72A32,32,0,0,0,40,56V224a8,8,0,0,0,8,8H192a8,8,0,0,0,0-16H56a16,16,0,0,1,16-16H208a8,8,0,0,0,8-8V32A8,8,0,0,0,208,24Zm-8,160H72a31.82,31.82,0,0,0-16,4.29V56A16,16,0,0,1,72,40H200Z";
    public static final String ICON_SLIDERS =
            "M40,88H73a32,32,0,0,0,62,0h81a8,8,0,0,0,0-16H135a32,32,0,0,0-62,0H40a8,8,0,0,0,0,16Zm64-24A16,16,0,1,1,88,80,16,16,0,0,1,104,64ZM216,168H199a32,32,0,0,0-62,0H40a8,8,0,0,0,0,16h97a32,32,0,0,0,62,0h17a8,8,0,0,0,0-16Zm-48,24a16,16,0,1,1,16-16A16,16,0,0,1,168,192Z";
    public static final String ICON_HAPTIC =
            "M160,32H96A24,24,0,0,0,72,56V200a24,24,0,0,0,24,24h64a24,24,0,0,0,24-24V56A24,24,0,0,0,160,32Zm8,168a8,8,0,0,1-8,8H96a8,8,0,0,1-8-8V56a8,8,0,0,1,8-8h64a8,8,0,0,1,8,8ZM48,80v96a8,8,0,0,1-16,0V80a8,8,0,0,1,16,0Zm176,0v96a8,8,0,0,1-16,0V80a8,8,0,0,1,16,0ZM16,104v48a8,8,0,0,1-16,0V104a8,8,0,0,1,16,0Zm240,0v48a8,8,0,0,1-16,0V104a8,8,0,0,1,16,0Z";
    public static final String ICON_CLOCK =
            "M128,24A104,104,0,1,0,232,128,104.11,104.11,0,0,0,128,24Zm0,192a88,88,0,1,1,88-88A88.1,88.1,0,0,1,128,216Zm64-88a8,8,0,0,1-8,8H128a8,8,0,0,1-8-8V72a8,8,0,0,1,16,0v48h48A8,8,0,0,1,192,128Z";
    public static final String ICON_CLIPBOARD =
            "M200,32H163.74a47.92,47.92,0,0,0-71.48,0H56A16,16,0,0,0,40,48V216a16,16,0,0,0,16,16H200a16,16,0,0,0,16-16V48A16,16,0,0,0,200,32Zm-72,0a32,32,0,0,1,32,32H96A32,32,0,0,1,128,32Zm72,184H56V48H82.75A47.93,47.93,0,0,0,80,64v8a8,8,0,0,0,8,8h80a8,8,0,0,0,8-8V64a47.93,47.93,0,0,0-2.75-16H200Z";
    public static final String ICON_MIC =
            "M128,176a48.05,48.05,0,0,0,48-48V64a48,48,0,0,0-96,0v64A48.05,48.05,0,0,0,128,176ZM96,64a32,32,0,0,1,64,0v64a32,32,0,0,1-64,0Zm40,143.6V240a8,8,0,0,1-16,0V207.6A80.11,80.11,0,0,1,48,128a8,8,0,0,1,16,0,64,64,0,0,0,128,0,8,8,0,0,1,16,0A80.11,80.11,0,0,1,136,207.6Z";
    public static final String ICON_SMILE =
            "M128,24A104,104,0,1,0,232,128,104.11,104.11,0,0,0,128,24Zm0,192a88,88,0,1,1,88-88A88.1,88.1,0,0,1,128,216ZM80,108a12,12,0,1,1,12,12A12,12,0,0,1,80,108Zm96,0a12,12,0,1,1-12-12A12,12,0,0,1,176,108Zm-1.07,48c-10.29,17.79-27.4,28-46.93,28s-36.64-10.2-46.93-28a8,8,0,1,1,13.86-8c7.47,12.91,19.21,20,33.07,20s25.6-7.09,33.07-20a8,8,0,0,1,13.86,8Z";
    public static final String ICON_TRANSLATE =
            "M247.15,212.42l-56-112a8,8,0,0,0-14.31,0l-21.71,43.43A88,88,0,0,1,108,126.93,103.65,103.65,0,0,0,135.69,64H160a8,8,0,0,0,0-16H104V32a8,8,0,0,0-16,0V48H32a8,8,0,0,0,0,16h87.63A87.76,87.76,0,0,1,96,116.35a87.74,87.74,0,0,1-19-31,8,8,0,1,0-15.08,5.34A103.63,103.63,0,0,0,84,127a87.55,87.55,0,0,1-52,17,8,8,0,0,0,0,16,103.46,103.46,0,0,0,64-22.08,104.18,104.18,0,0,0,51.44,21.31l-26.6,53.19a8,8,0,0,0,14.31,7.16L148.94,192h70.11l13.79,27.58A8,8,0,0,0,240,224a8,8,0,0,0,7.15-11.58ZM156.94,176,184,121.89,211.05,176Z";
    public static final String ICON_PUZZLE =
            "M220.27,158.54a8,8,0,0,0-7.7-.46,20,20,0,1,1,0-36.16,8,8,0,0,0,11.43-7.23V72a16,16,0,0,0-16-16H171.78a35.36,35.36,0,0,0,.22-4,36.11,36.11,0,0,0-11.36-26.24,36,36,0,0,0-60.55,23.62,36.56,36.56,0,0,0,.14,6.62H64A16,16,0,0,0,48,72v32.22a35.36,35.36,0,0,0-4-.22,36.12,36.12,0,0,0-26.24,11.36,35.7,35.7,0,0,0-9.69,27,36.08,36.08,0,0,0,33.31,33.6,35.68,35.68,0,0,0,6.62-.14V208a16,16,0,0,0,16,16H208a16,16,0,0,0,16-16V165.31A8,8,0,0,0,220.27,158.54Z";
    public static final String ICON_LOCK =
            "M208,80H176V56a48,48,0,0,0-96,0V80H48A16,16,0,0,0,32,96V208a16,16,0,0,0,16,16H208a16,16,0,0,0,16-16V96A16,16,0,0,0,208,80ZM96,56a32,32,0,0,1,64,0V80H96ZM208,208H48V96H208V208Zm-68-56a12,12,0,1,1-12-12A12,12,0,0,1,140,152Z";
    public static final String ICON_SEARCH =
            "M229.66,218.34l-50.07-50.06a88.11,88.11,0,1,0-11.31,11.31l50.06,50.07a8,8,0,0,0,11.32-11.32ZM40,112a72,72,0,1,1,72,72A72.08,72.08,0,0,1,40,112Z";
    public static final String ICON_MAGIC =
            "M248,152a8,8,0,0,1-8,8H224v16a8,8,0,0,1-16,0V160H192a8,8,0,0,1,0-16h16V128a8,8,0,0,1,16,0v16h16A8,8,0,0,1,248,152ZM56,72H72V88a8,8,0,0,0,16,0V72h16a8,8,0,0,0,0-16H88V40a8,8,0,0,0-16,0V56H56a8,8,0,0,0,0,16ZM184,192h-8v-8a8,8,0,0,0-16,0v8h-8a8,8,0,0,0,0,16h8v8a8,8,0,0,0,16,0v-8h8a8,8,0,0,0,0-16ZM219.31,80,80,219.31a16,16,0,0,1-22.62,0L36.68,198.63a16,16,0,0,1,0-22.63L176,36.69a16,16,0,0,1,22.63,0l20.68,20.68A16,16,0,0,1,219.31,80Z";
    public static final String ICON_NUMBERS =
            "M216,152H168V104h48a8,8,0,0,0,0-16H168V40a8,8,0,0,0-16,0V88H104V40a8,8,0,0,0-16,0V88H40a8,8,0,0,0,0,16H88v48H40a8,8,0,0,0,0,16H88v48a8,8,0,0,0,16,0V168h48v48a8,8,0,0,0,16,0V168h48a8,8,0,0,0,0-16Zm-112,0V104h48v48Z";
    public static final String ICON_FONT =
            "M208,56V88a8,8,0,0,1-16,0V64H136V192h24a8,8,0,0,1,0,16H96a8,8,0,0,1,0-16h24V64H64V88a8,8,0,0,1-16,0V56a8,8,0,0,1,8-8H200A8,8,0,0,1,208,56Z";
    public static final String ICON_CHEVRON_RIGHT =
            "M181.66,133.66l-80,80a8,8,0,0,1-11.32-11.32L164.69,128,90.34,53.66a8,8,0,0,1,11.32-11.32l80,80A8,8,0,0,1,181.66,133.66Z";
    public static final String ICON_CHEVRON_LEFT =
            "M165.66,202.34a8,8,0,0,1-11.32,11.32l-80-80a8,8,0,0,1,0-11.32l80-80a8,8,0,0,1,11.32,11.32L91.31,128Z";
    public static final String ICON_CHECK =
            "M229.66,77.66l-128,128a8,8,0,0,1-11.32,0l-56-56a8,8,0,0,1,11.32-11.32L96,188.69,218.34,66.34a8,8,0,0,1,11.32,11.32Z";
    public static final String ICON_CLOUD_DOWNLOAD =
            "M128,24A104,104,0,1,0,232,128,104.11,104.11,0,0,0,128,24Zm0,192a88,88,0,1,1,88-88A88.1,88.1,0,0,1,128,216Zm37.66-85.66a8,8,0,0,1,0,11.32l-32,32a8,8,0,0,1-11.32,0l-32-32a8,8,0,0,1,11.32-11.32L120,148.69V88a8,8,0,0,1,16,0v60.69l18.34-18.35A8,8,0,0,1,165.66,130.34Z";
    public static final String ICON_COFFEE =
            "M80,56V24a8,8,0,0,1,16,0V56a8,8,0,0,1-16,0Zm40,8a8,8,0,0,0,8-8V24a8,8,0,0,0-16,0V56A8,8,0,0,0,120,64Zm32,0a8,8,0,0,0,8-8V24a8,8,0,0,0-16,0V56A8,8,0,0,0,152,64Zm96,56v8a40,40,0,0,1-37.51,39.91,96.59,96.59,0,0,1-27,40.09H208a8,8,0,0,1,0,16H32a8,8,0,0,1,0-16H56.54A96.3,96.3,0,0,1,24,136V88a8,8,0,0,1,8-8H208A40,40,0,0,1,248,120ZM200,96H40v40a80.27,80.27,0,0,0,45.12,72h69.76A80.27,80.27,0,0,0,200,136Zm32,24a24,24,0,0,0-16-22.62V136a95.78,95.78,0,0,1-1.2,15A24,24,0,0,0,232,128Z";
    public static final String ICON_HEART =
            "M240,98a57.63,57.63,0,0,1-17,41L133.7,229.62a8,8,0,0,1-11.4,0L33,139a58,58,0,0,1,82-82.1L128,69.05l13.09-12.19A58,58,0,0,1,240,98Z";
    public static final String ICON_COPY =
            "M216,32H88a8,8,0,0,0-8,8V80H40a8,8,0,0,0-8,8V216a8,8,0,0,0,8,8H168a8,8,0,0,0,8-8V176h40a8,8,0,0,0,8-8V40A8,8,0,0,0,216,32ZM160,208H48V96H160Zm48-48H176V88a8,8,0,0,0-8-8H96V48H208Z";

    public static final String[] TAB_ICONS = {
        ICON_PALETTE, ICON_WAVE, ICON_SPARKLE, ICON_KEYBOARD
    };

    private AppleHigUi() {}

    /** Resolves section name into one of the 4 unified tabs (folding legacy 'spring' into 'sound'). */
    public static int resolveTabIndex(String section) {
        if (section == null || section.isEmpty() || "themes".equals(section)) return 0;
        if ("sound".equals(section) || "spring".equals(section)) return 1;
        if ("lights".equals(section)) return 2;
        if ("typing".equals(section) || "keyboard".equals(section)) return 3;
        return 0;
    }

    /**
     * Computes top safe-area inset for Android 15/16 edge-to-edge windows (status bar + camera punch-hole).
     * Never collapses to 0 on fullscreen phones even before the first WindowInsets dispatch.
     */
    public static int computeHeaderTopInsetPx(
            int sysBarsTop, int cutoutTop, int resourceFallbackTop, boolean inMultiWindow, float dp) {
        int reported = Math.max(Math.max(0, sysBarsTop), Math.max(0, cutoutTop));
        if (reported > 0) return reported;
        if (inMultiWindow) return 0;
        if (resourceFallbackTop > 0) return resourceFallbackTop;
        return Math.max(1, Math.round(24f * dp));
    }

    public static boolean isImeInsetOpen(int imeBottom, int navBottom, float dp) {
        return imeBottom > Math.max(0, navBottom) + Math.round(64f * dp);
    }

    public static int computeBottomBarPaddingPx(int basePadPx, int navBottom) {
        return basePadPx + Math.max(0, navBottom);
    }

    public static boolean shouldShowStickyTop(int childCount, boolean imeOpen) {
        return childCount > 0 && !imeOpen;
    }

    public static int resolveResourceStatusBarHeightPx(Context ctx) {
        if (ctx == null) return 0;
        try {
            Resources res = ctx.getResources();
            int resId = res.getIdentifier("status_bar_height", "dimen", "android");
            if (resId > 0) return res.getDimensionPixelSize(resId);
        } catch (Throwable ignore) {}
        return 0;
    }

    public static final class HigPalette {
        public final Context ctx;
        /** Always false: the water glass has one look, on a pale picture. */
        public final boolean dark = false;
        public final float dp;
        public final int bg;
        public final int card;
        /** Translucent card fill and its lit edge, for cards lying directly on the backdrop. */
        public final int cardGlass;
        public final int cardEdge;
        public final int tertiary;
        public final int label;
        public final int secondaryLabel;
        public final int tertiaryLabel;
        public final int chevron;
        public final int separator;
        public final int blue;
        /** Same accent, dark enough for white text in both modes. */
        public final int fill;
        /** Bright highlight: slider. */
        public final int coral;
        public final int green;
        public final int switchOff;

        private HigPalette(Context ctx, float dp) {
            this.ctx = ctx;
            this.dp = dp;
            this.bg = 0xFFEAF7F8;
            this.card = 0xFFFFFFFF;
            this.cardGlass = 0x8FFFFFFF;
            this.cardEdge = 0x8CFFFFFF;
            this.tertiary = 0xFFDCE9F0;
            this.label = 0xFF0F172A;
            this.secondaryLabel = 0xFF334155;
            this.tertiaryLabel = 0xFF475569;
            this.chevron = 0xFF475569;
            this.separator = 0x3D0F172A;
            this.blue = 0xFF0369A1;
            this.fill = 0xFF0369A1;
            this.coral = 0xFF0284C7;
            this.green = 0xFF047857;
            this.switchOff = 0xFF7C8794;
        }

        public static HigPalette forDensity(float dp) {
            return new HigPalette(null, dp);
        }

        public static HigPalette fromContext(Context ctx) {
            return new HigPalette(ctx, ctx.getResources().getDisplayMetrics().density);
        }

        public int px(float v) {
            return Math.round(dp * v);
        }
    }

    public interface ToggleListener {
        void onToggle(boolean checked);
    }

    public interface SegmentListener {
        void onSelect(int index);
    }

    public interface SliderListener {
        void onProgress(int value, boolean fromUser);
        void onStop(int value);
    }

    // =========================================================================
    // TYPOGRAPHY & SURFACE PRIMITIVES
    // =========================================================================

    private static Typeface sTfRegular;
    private static Typeface sTfMedium;
    private static Typeface sTfBold;

    /** The phone's own font: 0 = text, 1 = strong text, 2 = titles. */
    public static Typeface cachedTypeface(int weight) {
        if (weight >= 2) {
            if (sTfBold == null) sTfBold = Typeface.create("sans-serif", Typeface.BOLD);
            return sTfBold;
        }
        if (weight == 1) {
            if (sTfMedium == null) sTfMedium = Typeface.create("sans-serif-medium", Typeface.NORMAL);
            return sTfMedium;
        }
        if (sTfRegular == null) sTfRegular = Typeface.create("sans-serif", Typeface.NORMAL);
        return sTfRegular;
    }

    public static TextView label(Context ctx, String str, float spSize, int color, int weight) {
        TextView tv = new TextView(ctx);
        tv.setText(str);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, spSize);
        tv.setTextColor(color);
        tv.setTypeface(cachedTypeface(weight));
        return tv;
    }

    public static void addSectionHeader(HigPalette p, LinearLayout host, String title) {
        TextView tv = label(p.ctx, title, 13f, p.secondaryLabel, 2);
        tv.setAllCaps(true);
        tv.setLetterSpacing(0.03f);
        tv.setPadding(p.px(6), p.px(14), p.px(6), p.px(8));
        host.addView(tv, new LinearLayout.LayoutParams(MATCH, WRAP));
    }

    public static void addSectionFooter(HigPalette p, LinearLayout host, String footerText) {
        TextView tv = label(p.ctx, footerText, 12.5f, p.secondaryLabel, 0);
        tv.setLineSpacing(p.px(2f), 1.0f);
        tv.setPadding(p.px(6), p.px(5), p.px(6), p.px(6));
        host.addView(tv, new LinearLayout.LayoutParams(MATCH, WRAP));
    }

    /** Rounded surface with a lit edge; {@code fill} may be translucent. */
    public static GradientDrawable surface(HigPalette p, int fill, float radiusDp) {
        GradientDrawable gd = new GradientDrawable();
        gd.setCornerRadius(p.dp * radiusDp);
        gd.setColor(fill);
        gd.setStroke(Math.max(1, p.px(1f)), p.cardEdge);
        return gd;
    }

    /** Fill shared by every selected or primary element. */
    public static GradientDrawable accentFill(HigPalette p, float radiusDp) {
        GradientDrawable gd = new GradientDrawable();
        gd.setCornerRadius(p.dp * radiusDp);
        gd.setColor(p.fill);
        return gd;
    }

    /** Choice chip in a horizontally scrolling row. */
    public static void paintChip(HigPalette p, TextView chip, boolean selected) {
        chip.setBackground(selected ? accentFill(p, 18f) : surface(p, p.tertiary, 18f));
        chip.setTextColor(selected ? 0xFFFFFFFF : p.label);
        chip.setTypeface(cachedTypeface(selected ? 1 : 0));
    }

    /** Card surface lying on the backdrop. */
    public static LinearLayout createInsetCard(HigPalette p) {
        return new TileCard(p);
    }

    /** A group of rows on one pane of glass. */
    private static final class TileCard extends LinearLayout {
        private static final float CORNER_DP = 24f;

        TileCard(final HigPalette p) {
            super(p.ctx);
            setOrientation(VERTICAL);
            setPadding(0, p.px(5f), 0, p.px(5f));
            setBackground(new GBramsGlass.Pane(p, CORNER_DP));
            setOutlineProvider(new ViewOutlineProvider() {
                @Override
                public void getOutline(View v, Outline o) {
                    o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), p.dp * CORNER_DP);
                }
            });
            setClipToOutline(true);
        }
    }

    public static void mountInsetCard(HigPalette p, LinearLayout host, LinearLayout card) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MATCH, WRAP);
        lp.bottomMargin = p.px(14);
        host.addView(card, lp);
    }

    public static void addInsetSeparator(HigPalette p, LinearLayout card, boolean hasLeadingIcon) {
        if (card.getChildCount() == 0) return;
        View line = newGap(p);
        line.setBackgroundColor(p.separator);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MATCH, Math.max(1, p.px(0.7f)));
        lp.leftMargin = p.px(18f);
        lp.rightMargin = p.px(18f);
        card.addView(line, lp);
    }

    public static View newGap(HigPalette p) {
        View gap = new View(p.ctx);
        return gap;
    }

    public static void applyRowRipple(Context ctx, View row, HigPalette p) {
        GradientDrawable mask = new GradientDrawable();
        mask.setColor(0xFFFFFFFF);
        mask.setCornerRadius(p.dp * 8f);
        int highlight = p.dark ? 0x24FFFFFF : 0x14000000;
        row.setBackground(new RippleDrawable(ColorStateList.valueOf(highlight), null, mask));
    }

    /** Leading icon of a row; the badge colour only marks which rows may carry one. */
    public static FrameLayout createSquircleBadge(HigPalette p, int badgeColor, String svgPath) {
        FrameLayout box = new FrameLayout(p.ctx);
        GradientDrawable tile = new GradientDrawable();
        tile.setCornerRadius(p.dp * 12f);
        tile.setColor(0x241E5E82);
        box.setBackground(tile);
        int gs = p.px(22f);
        box.addView(new VectorGlyphView(p.ctx, svgPath, p.blue), new FrameLayout.LayoutParams(gs, gs, Gravity.CENTER));
        return box;
    }

    public static final float BADGE_DP = 42f;

    // =========================================================================
    // APPLE HIG INSET GROUPED ROWS (SWITCH, DISCLOSURE NAVIGATION, SLIDER)
    // =========================================================================

    public static HigSwitchView addSwitchRow(
            final HigPalette p, LinearLayout card, int badgeColor, String svgPath,
            String title, String subtitle, boolean initialChecked, final ToggleListener listener) {
        boolean hasIcon = svgPath != null;
        addInsetSeparator(p, card, hasIcon);

        LinearLayout row = new LinearLayout(p.ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(p.px(64f));
        row.setPadding(p.px(16f), p.px(subtitle != null ? 12f : 8f), p.px(14f), p.px(subtitle != null ? 12f : 8f));
        applyRowRipple(p.ctx, row, p);

        if (hasIcon) {
            FrameLayout badge = createSquircleBadge(p, badgeColor, svgPath);
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(p.px(BADGE_DP), p.px(BADGE_DP));
            blp.rightMargin = p.px(12f);
            row.addView(badge, blp);
        }

        LinearLayout textCol = new LinearLayout(p.ctx);
        textCol.setOrientation(LinearLayout.VERTICAL);
        textCol.addView(label(p.ctx, title, 15f, p.label, 1));
        if (subtitle != null && !subtitle.isEmpty()) {
            TextView sub = label(p.ctx, subtitle, 12.5f, p.secondaryLabel, 0);
            sub.setPadding(0, p.px(2f), p.px(8f), 0);
            textCol.addView(sub);
        }
        row.addView(textCol, new LinearLayout.LayoutParams(0, WRAP, 1f));

        final HigSwitchView sw = new HigSwitchView(p, initialChecked);
        sw.setListener(listener);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(p.px(54f), p.px(32f));
        slp.leftMargin = p.px(8f);
        row.addView(sw, slp);

        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                sw.toggleFromUser();
            }
        });
        card.addView(row, new LinearLayout.LayoutParams(MATCH, WRAP));
        return sw;
    }

    public static int computeNavValueMaxWidthPx(int screenWidthPx, float dp) {
        float effDp = dp > 0.25f ? dp : 3.0f;
        int minPx = Math.round(78f * effDp);
        int maxPx = Math.round(156f * effDp);
        if (screenWidthPx <= 0) {
            return Math.round(124f * effDp);
        }
        int byRatio = Math.round(screenWidthPx * 0.28f);
        return Math.max(minPx, Math.min(maxPx, byRatio));
    }

    public static TextView addNavigationRow(
            final HigPalette p, LinearLayout card, int badgeColor, String svgPath,
            String title, String subtitle, String rightValue, final Runnable onClick) {
        boolean hasIcon = svgPath != null;
        addInsetSeparator(p, card, hasIcon);

        LinearLayout row = new LinearLayout(p.ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(p.px(64f));
        row.setPadding(p.px(16f), p.px(subtitle != null ? 10f : 11f), p.px(14f), p.px(subtitle != null ? 10f : 11f));
        row.setClickable(true);
        applyRowRipple(p.ctx, row, p);

        if (hasIcon) {
            FrameLayout badge = createSquircleBadge(p, badgeColor, svgPath);
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(p.px(BADGE_DP), p.px(BADGE_DP));
            blp.rightMargin = p.px(12f);
            row.addView(badge, blp);
        }

        LinearLayout textCol = new LinearLayout(p.ctx);
        textCol.setOrientation(LinearLayout.VERTICAL);
        textCol.setMinimumWidth(p.px(116f));
        textCol.addView(label(p.ctx, title, 15f, p.label, 1));
        if (subtitle != null && !subtitle.isEmpty()) {
            TextView sub = label(p.ctx, subtitle, 12.5f, p.secondaryLabel, 0);
            sub.setPadding(0, p.px(2f), p.px(6f), 0);
            textCol.addView(sub);
        }
        row.addView(textCol, new LinearLayout.LayoutParams(0, WRAP, 1f));

        int screenW = 0;
        try {
            Resources res = p.ctx != null ? p.ctx.getResources() : null;
            DisplayMetrics dm = res != null ? res.getDisplayMetrics() : null;
            if (dm != null) screenW = dm.widthPixels;
        } catch (Throwable ignore) {}

        TextView valTv = label(p.ctx, rightValue != null ? rightValue : "", 14.5f, p.secondaryLabel, 0);
        valTv.setSingleLine(true);
        valTv.setEllipsize(TextUtils.TruncateAt.END);
        valTv.setMaxWidth(computeNavValueMaxWidthPx(screenW, p.dp));
        valTv.setPadding(p.px(6f), 0, p.px(4f), 0);
        if (rightValue == null || rightValue.isEmpty()) {
            valTv.setVisibility(View.GONE);
        }
        row.addView(valTv, new LinearLayout.LayoutParams(WRAP, WRAP));

        VectorGlyphView chev = new VectorGlyphView(p.ctx, ICON_CHEVRON_RIGHT, p.chevron);
        row.addView(chev, new LinearLayout.LayoutParams(p.px(14f), p.px(14f)));

        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                BramsSound.playFx(p.ctx, BramsSound.FX_SWITCH);
                if (onClick != null) onClick.run();
            }
        });
        card.addView(row, new LinearLayout.LayoutParams(MATCH, WRAP));
        return valTv;
    }

    public static TextView addSliderRow(
            final HigPalette p, LinearLayout card, int badgeColor, String svgPath,
            String title, final String unit, final int minVal, int maxVal, int initialVal,
            final String zeroLabel, final SliderListener listener) {
        boolean hasIcon = svgPath != null;
        addInsetSeparator(p, card, hasIcon);

        LinearLayout box = new LinearLayout(p.ctx);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(p.px(16f), p.px(11f), p.px(14f), p.px(9f));

        LinearLayout head = new LinearLayout(p.ctx);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);

        if (hasIcon) {
            FrameLayout badge = createSquircleBadge(p, badgeColor, svgPath);
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(p.px(BADGE_DP), p.px(BADGE_DP));
            blp.rightMargin = p.px(12f);
            head.addView(badge, blp);
        }

        head.addView(label(p.ctx, title, 15f, p.label, 1), new LinearLayout.LayoutParams(0, WRAP, 1f));

        String initTxt = (zeroLabel != null && initialVal <= minVal) ? zeroLabel : (initialVal + unit);
        final TextView valView = label(p.ctx, initTxt, 14.5f, p.blue, 1);
        head.addView(valView, new LinearLayout.LayoutParams(WRAP, WRAP));
        box.addView(head, new LinearLayout.LayoutParams(MATCH, WRAP));

        SeekBar sb = new SeekBar(p.ctx);
        sb.setMax(Math.max(1, maxVal - minVal));
        sb.setProgress(Math.max(0, Math.min(maxVal - minVal, initialVal - minVal)));
        styleSlider(p, sb);
        sb.setPadding(p.px(13f), p.px(8f), p.px(13f), p.px(4f));
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                int v = minVal + progress;
                valView.setText((zeroLabel != null && v <= minVal) ? zeroLabel : (v + unit));
                if (listener != null) listener.onProgress(v, fromUser);
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
                if (listener != null) listener.onStop(minVal + seekBar.getProgress());
            }
        });
        box.addView(sb, new LinearLayout.LayoutParams(MATCH, WRAP));
        card.addView(box, new LinearLayout.LayoutParams(MATCH, WRAP));
        return valView;
    }

    // =========================================================================
    // CUSTOM NATIVE-FEEL iOS UISWITCH (51x31dp CAPSULE, GREEN TRACK, WHITE THUMB)
    // =========================================================================

    public static final class HigSwitchView extends View {
        private final HigPalette pal;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();
        private boolean checked;
        private float progress;
        private ValueAnimator anim;
        private ToggleListener listener;

        public HigSwitchView(HigPalette pal, boolean initialChecked) {
            super(pal.ctx);
            this.pal = pal;
            this.checked = initialChecked;
            this.progress = initialChecked ? 1f : 0f;
            setClickable(false);
        }

        public void setListener(ToggleListener l) {
            this.listener = l;
        }

        public boolean isChecked() {
            return checked;
        }

        public void setChecked(boolean next, boolean animate) {
            if (this.checked == next) return;
            this.checked = next;
            if (anim != null) anim.cancel();
            if (!animate) {
                progress = next ? 1f : 0f;
                invalidate();
                return;
            }
            anim = ValueAnimator.ofFloat(progress, next ? 1f : 0f);
            anim.setDuration(360L);
            anim.setInterpolator(SPRING);
            anim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                @Override
                public void onAnimationUpdate(ValueAnimator va) {
                    progress = ((Float) va.getAnimatedValue()).floatValue();
                    invalidate();
                }
            });
            anim.start();
        }

        public void toggleFromUser() {
            boolean next = !checked;
            setChecked(next, true);
            BramsSound.playFx(pal.ctx, BramsSound.FX_SWITCH);
            if (listener != null) {
                listener.onToggle(next);
            }
        }

        @Override
        protected void onDetachedFromWindow() {
            if (anim != null) anim.cancel();
            super.onDetachedFromWindow();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float w = getWidth();
            float h = getHeight();
            if (w <= 0 || h <= 0) return;

            float d = pal.dp;
            float on = Math.max(0f, Math.min(1f, progress));
            float cy = h * 0.5f;
            float r = 13f * d;
            rect.set(d, cy - r, w - d, cy + r);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(BramsSoundUi.blendColor(on, 0xFFB6C0CB, pal.coral));
            canvas.drawRoundRect(rect, r, r, paint);
            // The knob is a drop: long while it travels, round at rest. Its overshoot stays inside the track.
            float pull = 1f + 0.35f * (float) Math.sin(Math.PI * on);
            float knob = 10.5f * d;
            float half = knob * pull;
            float cx = Math.max(half + 3.5f * d, Math.min(w - half - 3.5f * d, r + d + (w - 2f * (r + d)) * progress));
            rect.set(cx - half, cy - knob, cx + half, cy + knob);
            paint.setColor(0xFFFFFFFF);
            canvas.drawRoundRect(rect, knob, knob, paint);
        }
    }

    // =========================================================================
    // APPLE HIG UISEGMENTEDCONTROL (FLOATING PILL TRACK)
    // =========================================================================

    /** A titled choice row (title, optional one-line note, segmented control) inside an inset card. */
    public static void addSegmentRow(
            HigPalette p, LinearLayout card, String title, String note,
            String[] labels, int initialIdx, SegmentListener listener) {
        if (card.getChildCount() > 0) addInsetSeparator(p, card, true);
        LinearLayout box = new LinearLayout(p.ctx);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(p.px(16f), p.px(11f), p.px(14f), p.px(12f));
        box.addView(label(p.ctx, title, 15f, p.label, 1));
        if (note != null) {
            TextView sub = label(p.ctx, note, 12.5f, p.secondaryLabel, 0);
            sub.setPadding(0, p.px(2f), 0, 0);
            box.addView(sub);
        }
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MATCH, WRAP);
        lp.topMargin = p.px(8f);
        box.addView(createSegmentedControl(p, labels, initialIdx, listener), lp);
        card.addView(box, new LinearLayout.LayoutParams(MATCH, WRAP));
    }

    public static LinearLayout createSegmentedControl(
            final HigPalette p, final String[] labels, int initialIdx, final SegmentListener listener) {
        final int count = labels.length;
        final TextView[] items = new TextView[count];
        final int[] cur = {Math.max(0, Math.min(count - 1, initialIdx))};
        final SegmentTrack track = new SegmentTrack(p, count, cur[0]);

        final Runnable paintSegs = new Runnable() {
            @Override
            public void run() {
                for (int i = 0; i < count; i++) {
                    boolean sel = (i == cur[0]);
                    items[i].setTypeface(cachedTypeface(sel ? 1 : 0));
                    items[i].setTextColor(sel ? p.label : p.secondaryLabel);
                }
                track.slideTo(cur[0]);
            }
        };

        for (int i = 0; i < count; i++) {
            final int idx = i;
            TextView tv = label(p.ctx, labels[i], 13f, p.label, 0);
            tv.setGravity(Gravity.CENTER);
            tv.setSingleLine(true);
            tv.setPadding(p.px(3f), p.px(11f), p.px(3f), p.px(11f));
            tv.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (cur[0] != idx) {
                        cur[0] = idx;
                        BramsSound.playFx(p.ctx, BramsSound.FX_SWITCH);
                        paintSegs.run();
                        if (listener != null) listener.onSelect(idx);
                    }
                }
            });
            items[i] = tv;
            track.addView(tv, new LinearLayout.LayoutParams(0, WRAP, 1f));
        }
        paintSegs.run();
        return track;
    }

    /** One glass channel; the filled drop slides to the chosen label. */
    private static final class SegmentTrack extends LinearLayout {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();
        private final HigPalette p;
        private final GBramsGlass.Pane drop;
        private final int count;
        private float pos;
        private ValueAnimator anim;

        SegmentTrack(HigPalette p, int count, int initial) {
            super(p.ctx);
            this.p = p;
            this.drop = newDrop(p);
            this.drop.setCallback(this);
            this.count = Math.max(1, count);
            this.pos = initial;
            setOrientation(HORIZONTAL);
            setGravity(Gravity.CENTER_VERTICAL);
            setWillNotDraw(false);
        }

        void slideTo(int index) {
            if (anim != null) anim.cancel();
            if (pos == index) return;
            if (!isAttachedToWindow()) {
                pos = index;
                invalidate();
                return;
            }
            anim = ValueAnimator.ofFloat(pos, index);
            anim.setDuration(380L);
            anim.setInterpolator(SPRING);
            anim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                @Override
                public void onAnimationUpdate(ValueAnimator va) {
                    pos = ((Float) va.getAnimatedValue()).floatValue();
                    invalidate();
                }
            });
            anim.start();
        }

        @Override
        protected void onDetachedFromWindow() {
            if (anim != null) anim.end();
            super.onDetachedFromWindow();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float cell = getWidth() / (float) count;
            float gap = p.dp * 3f;
            float r = getHeight() * 0.5f;
            rect.set(0f, 0f, getWidth(), getHeight());
            paint.setColor(p.dark ? 0x40000000 : 0x1F2A3A4C);
            canvas.drawRoundRect(rect, r, r, paint);
            float at = Math.max(0f, Math.min(count - 1f, pos));
            float pull = cell * 0.10f * (float) Math.sin(Math.PI * Math.abs(at - Math.round(at)));
            rect.set(Math.max(gap, cell * at + gap - pull), gap, Math.min(getWidth() - gap, cell * (at + 1f) - gap + pull), getHeight() - gap);
            drop.draw(canvas, rect, this);
        }
    }

    // =========================================================================
    // BACKDROP, SLIDER & DOCK
    // =========================================================================

    /** The clear drop that marks the current choice. */
    private static GBramsGlass.Pane newDrop(HigPalette p) {
        return new GBramsGlass.Pane(p, 99f, 0x99FFFFFF);
    }

    /** Fast start, small overshoot, soft landing. */
    static final TimeInterpolator SPRING = new TimeInterpolator() {
        @Override
        public float getInterpolation(float t) {
            float u = t - 1f;
            return 1f + 2.4f * u * u * u + 1.4f * u * u;
        }
    };

    private static void styleSlider(final HigPalette p, SeekBar sb) {
        sb.setProgressDrawable(new SliderTrack(p, sb));
        GradientDrawable thumb = new GradientDrawable();
        thumb.setShape(GradientDrawable.OVAL);
        thumb.setColor(0xFFFFFFFF);
                thumb.setSize(p.px(22f), p.px(22f));
        sb.setThumb(thumb);
        sb.setThumbOffset(p.px(11f));
        sb.setSplitTrack(false);
        sb.setBackground(null);
    }

    /** Slider channel, filled up to the handle. */
    private static final class SliderTrack extends Drawable {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();
        private final HigPalette p;
        private final SeekBar bar;

        SliderTrack(HigPalette p, SeekBar bar) {
            this.p = p;
            this.bar = bar;
        }

        @Override
        protected boolean onLevelChange(int level) {
            invalidateSelf();
            return true;
        }

        @Override
        public void draw(Canvas canvas) {
            Rect b = getBounds();
            float half = p.dp * 3f;
            float at = b.left + b.width() * (bar.getProgress() / (float) Math.max(1, bar.getMax()));
            rect.set(b.left - half, b.exactCenterY() - half, b.right + half, b.exactCenterY() + half);
            paint.setColor(0x400F172A);
            canvas.drawRoundRect(rect, half, half, paint);
            rect.right = at + half;
            paint.setColor(p.coral);
            canvas.drawRoundRect(rect, half, half, paint);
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

    /** Glass tab bar; a lens glides to the current tab, stretches on the way and can be dragged. */
    public static final class GlassDock extends LinearLayout {
        /** Room around the bar for the swelling lens above it and the shadow below it. */
        private static final float RISE_DP = 8f;
        private static final float SIDE_DP = 10f;
        private static final float BAR_DP = 66f;
        private static final float DROP_DP = 10f;
        private static final float CORNER_DP = 28f;
        private static final float TILE_DP = 14f;

        private final GBramsGlass.Pane bar;
        private GBramsGlass.LivePane live;
        private final Paint tile = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();
        private final HigPalette p;
        private final SegmentListener listener;
        private final VectorGlyphView[] icons;
        private final TextView[] texts;
        private final int slop;
        private float pos;
        private int lit = -1;
        private int current;
        private float downX;
        private boolean dragging;
        private ValueAnimator anim;

        public GlassDock(HigPalette p, String[] names, String[] svgIcons, SegmentListener listener) {
            super(p.ctx);
            this.p = p;
            this.listener = listener;
            this.slop = ViewConfiguration.get(p.ctx).getScaledTouchSlop();
            icons = new VectorGlyphView[names.length];
            texts = new TextView[names.length];
            setOrientation(HORIZONTAL);
            setWillNotDraw(false);
            bar = new GBramsGlass.Pane(p, CORNER_DP);
            bar.setCallback(this);
            tile.setColor(0x260A59F7);
            setPadding(p.px(SIDE_DP + 5f), 0, p.px(SIDE_DP + 5f), p.px(DROP_DP));
            for (int i = 0; i < names.length; i++) {
                final int idx = i;
                LinearLayout item = new LinearLayout(p.ctx);
                item.setOrientation(VERTICAL);
                item.setGravity(Gravity.CENTER_HORIZONTAL);
                item.setClipToPadding(false);
                item.setClipChildren(false);
                item.setPadding(0, p.px(RISE_DP + 13f), 0, 0);
                item.setContentDescription(names[i]);
                icons[i] = new VectorGlyphView(p.ctx, svgIcons[i], p.secondaryLabel);
                item.addView(icons[i], new LayoutParams(p.px(22f), p.px(22f)));
                texts[i] = label(p.ctx, names[i], 11f, p.secondaryLabel, 1);
                texts[i].setSingleLine(true);
                texts[i].setIncludeFontPadding(false);
                texts[i].setPadding(0, p.px(5f), 0, 0);
                item.addView(texts[i], new LayoutParams(WRAP, WRAP));
                item.setOnClickListener(new OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        GlassDock.this.listener.onSelect(idx);
                    }
                });
                addView(item, new LayoutParams(0, p.px(RISE_DP + BAR_DP), 1f));
            }
            moveLens(0f);
        }

        /** The list that scrolls behind the bar. */
        public void setContent(View content) {
            live = new GBramsGlass.LivePane(p, content, CORNER_DP);
        }

        /** Before each frame. */
        void followContent() {
            if (live != null && isShown() && live.moved()) invalidate();
        }

        /** Moves the lens; the owner calls this for every tab change, whatever caused it. */
        public void select(int index, boolean animate) {
            current = index;
            if (anim != null) anim.cancel();
            if (!animate || !isAttachedToWindow()) {
                moveLens(index);
                return;
            }
            anim = ValueAnimator.ofFloat(pos, index);
            anim.setDuration(440L);
            anim.setInterpolator(SPRING);
            anim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                @Override
                public void onAnimationUpdate(ValueAnimator va) {
                    moveLens(((Float) va.getAnimatedValue()).floatValue());
                }
            });
            anim.start();
        }

        private void moveLens(float at) {
            pos = at;
            int nearest = Math.max(0, Math.min(texts.length - 1, Math.round(at)));
            if (nearest != lit) {
                lit = nearest;
                for (int i = 0; i < texts.length; i++) {
                    icons[i].setColor(i == lit ? p.blue : p.secondaryLabel);
                    texts[i].setTextColor(i == lit ? p.blue : p.secondaryLabel);
                    ((View) texts[i].getParent()).setSelected(i == lit);
                }
            }
            invalidate();
        }

        private float cell() {
            return (getWidth() - getPaddingLeft() - getPaddingRight()) / (float) texts.length;
        }

        /** True on the bar; the clear strip around them belongs to the list underneath. */
        boolean owns(float x, float y) {
            float side = SIDE_DP * p.dp;
            float top = RISE_DP * p.dp;
            return x >= side && x <= getWidth() - side && y >= top && y <= top + BAR_DP * p.dp;
        }

        @Override
        public boolean dispatchTouchEvent(MotionEvent ev) {
            if (ev.getActionMasked() == MotionEvent.ACTION_DOWN && !owns(ev.getX(), ev.getY())) return false;
            return super.dispatchTouchEvent(ev);
        }

        @Override
        public boolean onInterceptTouchEvent(MotionEvent ev) {
            if (ev.getActionMasked() == MotionEvent.ACTION_DOWN) {
                downX = ev.getX();
                dragging = false;
            } else if (ev.getActionMasked() == MotionEvent.ACTION_MOVE && Math.abs(ev.getX() - downX) > slop) {
                dragging = true;
                if (anim != null) anim.cancel();
            }
            return dragging;
        }

        @Override
        public boolean onTouchEvent(MotionEvent ev) {
            int act = ev.getActionMasked();
            if (dragging && act == MotionEvent.ACTION_MOVE) {
                float at = (ev.getX() - getPaddingLeft()) / Math.max(1f, cell()) - 0.5f;
                moveLens(Math.max(0f, Math.min(texts.length - 1f, at)));
            } else if (dragging && (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL)) {
                dragging = false;
                int target = act == MotionEvent.ACTION_UP ? Math.round(pos) : current;
                if (target != current) listener.onSelect(target);
                else select(current, true);
            }
            return true;
        }

        @Override
        protected void onDetachedFromWindow() {
            if (anim != null) anim.cancel();
            super.onDetachedFromWindow();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float cell = cell();
            if (cell <= 0f) return;
            float d = p.dp;
            float top = RISE_DP * d;
            rect.set(SIDE_DP * d, top, getWidth() - SIDE_DP * d, top + BAR_DP * d);
            if (live == null || !live.draw(canvas, rect, this)) bar.draw(canvas, rect, this);

            // Between two tabs the lens is longer and flatter, like a drop being pulled.
            float pull = (float) Math.sin(Math.PI * Math.abs(pos - Math.round(pos)));
            float swell = dragging ? 3f * d : 0f;
            float x = getPaddingLeft() + cell * (pos + 0.5f);
            float half = cell * (0.5f + 0.10f * pull) + swell * 0.5f;
            float flat = 5f * d + 3f * d * pull - swell * 2f;
            rect.set(Math.max(SIDE_DP * d + 2f * d, x - half), top + flat,
                    Math.min(getWidth() - SIDE_DP * d - 2f * d, x + half), top + BAR_DP * d - flat);
            canvas.drawRoundRect(rect, TILE_DP * d, TILE_DP * d, tile);
        }
    }

    // =========================================================================
    // CRISP SVG VECTOR GLYPH VIEW (WITH IMMUTABLE PATH CACHE)
    // =========================================================================

    private static final ConcurrentHashMap<String, Path> SVG_PATH_CACHE =
            new ConcurrentHashMap<String, Path>(32);

    public static Path obtainCachedSvgPath(String svgPath) {
        String key = svgPath != null ? svgPath : "";
        Path cached = SVG_PATH_CACHE.get(key);
        if (cached != null) return cached;
        Path parsed = BramsSoundUi.parseSvgPath(key);
        Path prev = SVG_PATH_CACHE.putIfAbsent(key, parsed);
        return prev != null ? prev : parsed;
    }

    public static final class VectorGlyphView extends View {
        private final Path rawPath;
        private final Path drawPath = new Path();
        private final Matrix matrix = new Matrix();
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private int lastW = -1;
        private int lastH = -1;

        public VectorGlyphView(Context ctx, String svgPath, int color) {
            super(ctx);
            this.rawPath = obtainCachedSvgPath(svgPath);
            this.paint.setStyle(Paint.Style.FILL);
            this.paint.setColor(color);
        }

        public void setColor(int color) {
            if (paint.getColor() != color) {
                paint.setColor(color);
                invalidate();
            }
        }

        @Override
        protected void onDraw(Canvas canvas) {
            int w = getWidth();
            int h = getHeight();
            if (w <= 0 || h <= 0) return;
            if (w != lastW || h != lastH) {
                lastW = w;
                lastH = h;
                matrix.reset();
                matrix.setScale(w / 256f, h / 256f);
                rawPath.transform(matrix, drawPath);
            }
            canvas.drawPath(drawPath, paint);
        }
    }
}
