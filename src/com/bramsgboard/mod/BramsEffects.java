package com.bramsgboard.mod;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;

/**
 * Shared Lighting, 13 RGB Effects, Reflections, Press Color, Cap Entrance, and Key Spring
 * preference state bound directly to Brams's native com.brams.orig.P1.a1 engine.
 */
public final class BramsEffects {
    public static final String PREF_BACKLIGHT = "brams_backlight";
    public static final String PREF_PAINTED_OPACITY = "brams_painted_opacity";
    public static final String PREF_RGB_MODE = "brams_rgb_mode";
    public static final String PREF_RGB_COLOR = "brams_rgb_color";
    public static final String PREF_RGB_SPEED = "brams_rgb_speed";
    public static final String PREF_REFLECTIONS = "brams_reflections";
    public static final String PREF_REFLECTION_INTENSITY = "brams_reflection_intensity";
    public static final String PREF_PRESS_COLOR_ON = "brams_press_color_on";
    public static final String PREF_REFLECT_ACCENT = "brams_reflect_accent";
    public static final String PREF_REFLECT_APP = "brams_reflect_app";
    public static final String PREF_PRESS_COLOR = "brams_press_color";
    public static final String PREF_CAP_ENTRANCE = "brams_cap_entrance";
    public static final String PREF_KEY_SPRING = "brams_key_spring";
    public static final boolean DEFAULT_CAP_ENTRANCE = true;

    public static final String[] RGB_MODES = {
        "off", "static", "breathing", "wave", "waterfall", "cycle",
        "reactive", "ripple", "starlight", "spiral", "rain", "visor", "fire"
    };

    public static final String[] RGB_LABELS_VI = {
        "Bình thường", "Tĩnh", "Nhịp thở", "Sóng", "Thác nước", "Chu kỳ quang phổ",
        "Phản hồi", "Gợn sóng", "Ánh sao", "Xoắn ốc", "Mưa", "Kính chắn", "Lửa"
    };

    public static final int[] RGB_SWATCHES = {
        1, -1, -53971, -43230, -34304, -22746, -11226, -1376453,
        -4917956, -10753988, -14829228, -16726897, -16721472, -16719617, -14046721, -12756225,
        -13952040, -8765953, -4698625, -1815041, -45096, -36955, -25680, -8014
    };

    public static final int[] PRESS_SWATCHES = {
        -16087809, -1, -53971, -43230, -34304, -22746, -11226, -1376453,
        -4917956, -10753988, -14829228, -16726897, -16721472, -16719617, -14046721, -12756225,
        -13952040, -8765953, -4698625, -1815041, -45096, -36955, -25680, -8014
    };

    private static volatile boolean prefsLoaded;
    private static SharedPreferences.OnSharedPreferenceChangeListener prefListener;
    private static volatile int sBacklight = 50;
    private static volatile int sPaintedOpacity = 90;
    private static volatile String sRgbMode = "off";
    private static volatile int sRgbColor = -16719617;
    private static volatile int sRgbSpeed = 50;
    private static volatile boolean sReflections = true;
    private static volatile int sReflectionIntensity = 50;
    private static volatile boolean sPressColorOn = false;
    private static volatile boolean sReflectAccent = false;
    private static volatile boolean sReflectApp = false;
    private static volatile int sPressColor = -16087809;
    private static volatile boolean sCapEntrance = DEFAULT_CAP_ENTRANCE;
    private static volatile int sKeySpring = 55;
    private static volatile boolean sEntrancePreviewPending = false;

    private BramsEffects() {}

    public static void ensurePrefs(final Context context) {
        if (prefsLoaded || context == null) return;
        synchronized (BramsEffects.class) {
            if (prefsLoaded) return;
            final Context app = context.getApplicationContext() != null ? context.getApplicationContext() : context;
            reloadPrefs(app);
            SharedPreferences sp = BramsPrefs.get(app);
            if (sp != null) {
                prefListener = new SharedPreferences.OnSharedPreferenceChangeListener() {
                    @Override
                    public void onSharedPreferenceChanged(SharedPreferences prefs, String key) {
                        if (GBramsSmartEngine.isTypingDataKey(key)) return;
                        if (key == null || key.startsWith("brams_")) {
                            reloadPrefs(app);
                            BramsThemes.onAppearancePrefsChanged();
                        }
                    }
                };
                sp.registerOnSharedPreferenceChangeListener(prefListener);
            }
            prefsLoaded = true;
        }
    }

    static void reloadPrefs(Context context) {
        SharedPreferences sp = BramsPrefs.get(context);
        if (sp == null) return;
        sBacklight = clamp(sp.getInt(PREF_BACKLIGHT, 50), 0, 100);
        sPaintedOpacity = clamp(sp.getInt(PREF_PAINTED_OPACITY, 90), 0, 100);
        String rm = sp.getString(PREF_RGB_MODE, "off");
        sRgbMode = rm != null ? rm : "off";
        sRgbColor = sp.getInt(PREF_RGB_COLOR, -16719617);
        sRgbSpeed = clamp(sp.getInt(PREF_RGB_SPEED, 50), 0, 100);
        sReflections = sp.getBoolean(PREF_REFLECTIONS, true);
        sReflectionIntensity = clamp(sp.getInt(PREF_REFLECTION_INTENSITY, 50), 0, 100);
        sPressColorOn = sp.getBoolean(PREF_PRESS_COLOR_ON, false);
        sReflectAccent = sp.getBoolean(PREF_REFLECT_ACCENT, false);
        sReflectApp = sp.getBoolean(PREF_REFLECT_APP, false);
        sPressColor = sp.getInt(PREF_PRESS_COLOR, -16087809);
        sCapEntrance = sp.getBoolean(PREF_CAP_ENTRANCE, DEFAULT_CAP_ENTRANCE);
        sKeySpring = clamp(sp.getInt(PREF_KEY_SPRING, 55), 0, 100);
    }

    private static int clamp(int v, int lo, int hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }

    public static void triggerEntrancePreview() {
        sEntrancePreviewPending = true;
        BramsThemes.onAppearancePrefsChanged();
    }

    public static boolean peekEntrancePreview() {
        return sEntrancePreviewPending;
    }

    public static boolean consumeEntrancePreview() {
        if (sEntrancePreviewPending) {
            sEntrancePreviewPending = false;
            return true;
        }
        return false;
    }

    public static int getBacklight(Context ctx) { ensurePrefs(ctx); return sBacklight; }
    public static int getPaintedOpacity(Context ctx) { ensurePrefs(ctx); return sPaintedOpacity; }
    public static String getRgbMode(Context ctx) { ensurePrefs(ctx); return sRgbMode; }
    public static int getRgbColor(Context ctx) { ensurePrefs(ctx); return sRgbColor; }
    public static int getRgbSpeed(Context ctx) { ensurePrefs(ctx); return sRgbSpeed; }
    public static boolean isReflections(Context ctx) { ensurePrefs(ctx); return sReflections; }
    public static int getReflectionIntensity(Context ctx) { ensurePrefs(ctx); return sReflectionIntensity; }
    public static boolean isPressColorOn(Context ctx) { ensurePrefs(ctx); return sPressColorOn; }
    public static boolean isReflectAccent(Context ctx) { ensurePrefs(ctx); return sReflectAccent; }
    public static boolean isReflectApp(Context ctx) { ensurePrefs(ctx); return sReflectApp; }
    public static int getPressColor(Context ctx) { ensurePrefs(ctx); return sPressColor; }
    public static boolean isCapEntrance(Context ctx) { ensurePrefs(ctx); return sCapEntrance; }
    public static int getKeySpring(Context ctx) { ensurePrefs(ctx); return sKeySpring; }

    public static void previewBacklight(int value) {
        sBacklight = clamp(value, 0, 100);
        BramsThemes.onAppearancePrefsChanged();
    }

    public static void setBacklight(Context ctx, int value) {
        ensurePrefs(ctx);
        int clamped = clamp(value, 0, 100);
        sBacklight = clamped;
        SharedPreferences sp = BramsPrefs.get(ctx);
        if (sp != null) sp.edit().putInt(PREF_BACKLIGHT, clamped).apply();
        BramsThemes.onAppearancePrefsChanged();
    }

    public static void previewPaintedOpacity(int value) {
        sPaintedOpacity = clamp(value, 0, 100);
        BramsThemes.onAppearancePrefsChanged();
    }

    public static void setPaintedOpacity(Context ctx, int value) {
        ensurePrefs(ctx);
        int clamped = clamp(value, 0, 100);
        sPaintedOpacity = clamped;
        SharedPreferences sp = BramsPrefs.get(ctx);
        if (sp != null) sp.edit().putInt(PREF_PAINTED_OPACITY, clamped).apply();
        BramsThemes.onAppearancePrefsChanged();
    }

    public static void setRgbMode(Context ctx, String mode) {
        ensurePrefs(ctx);
        String norm = RGB_MODES[rgbModeIndex(mode)];
        sRgbMode = norm;
        SharedPreferences sp = BramsPrefs.get(ctx);
        if (sp != null) sp.edit().putString(PREF_RGB_MODE, norm).apply();
        BramsThemes.onAppearancePrefsChanged();
    }

    public static void setRgbColor(Context ctx, int colorVal) {
        ensurePrefs(ctx);
        sRgbColor = colorVal;
        SharedPreferences sp = BramsPrefs.get(ctx);
        if (sp != null) sp.edit().putInt(PREF_RGB_COLOR, colorVal).apply();
        BramsThemes.onAppearancePrefsChanged();
    }

    public static void previewRgbSpeed(int value) {
        sRgbSpeed = clamp(value, 0, 100);
        BramsThemes.onAppearancePrefsChanged();
    }

    public static void setRgbSpeed(Context ctx, int value) {
        ensurePrefs(ctx);
        int clamped = clamp(value, 0, 100);
        sRgbSpeed = clamped;
        SharedPreferences sp = BramsPrefs.get(ctx);
        if (sp != null) sp.edit().putInt(PREF_RGB_SPEED, clamped).apply();
        BramsThemes.onAppearancePrefsChanged();
    }

    public static void setReflections(Context ctx, boolean enabled) {
        ensurePrefs(ctx);
        sReflections = enabled;
        SharedPreferences sp = BramsPrefs.get(ctx);
        if (sp != null) sp.edit().putBoolean(PREF_REFLECTIONS, enabled).apply();
        BramsThemes.onAppearancePrefsChanged();
    }

    public static void previewReflectionIntensity(int value) {
        sReflectionIntensity = clamp(value, 0, 100);
        BramsThemes.onAppearancePrefsChanged();
    }

    public static void setReflectionIntensity(Context ctx, int value) {
        ensurePrefs(ctx);
        int clamped = clamp(value, 0, 100);
        sReflectionIntensity = clamped;
        SharedPreferences sp = BramsPrefs.get(ctx);
        if (sp != null) sp.edit().putInt(PREF_REFLECTION_INTENSITY, clamped).apply();
        BramsThemes.onAppearancePrefsChanged();
    }

    public static void previewKeySpring(int value) {
        sKeySpring = clamp(value, 0, 100);
        BramsThemes.onAppearancePrefsChanged();
    }

    public static void setKeySpring(Context ctx, int value) {
        ensurePrefs(ctx);
        int clamped = clamp(value, 0, 100);
        sKeySpring = clamped;
        SharedPreferences sp = BramsPrefs.get(ctx);
        if (sp != null) sp.edit().putInt(PREF_KEY_SPRING, clamped).apply();
        BramsThemes.onAppearancePrefsChanged();
    }

    public static void setPressColorOn(Context ctx, boolean enabled) {
        ensurePrefs(ctx);
        sPressColorOn = enabled;
        SharedPreferences sp = BramsPrefs.get(ctx);
        if (sp != null) sp.edit().putBoolean(PREF_PRESS_COLOR_ON, enabled).apply();
        BramsThemes.onAppearancePrefsChanged();
    }

    public static void setPressColor(Context ctx, int colorVal) {
        ensurePrefs(ctx);
        sPressColor = colorVal;
        SharedPreferences sp = BramsPrefs.get(ctx);
        if (sp != null) sp.edit().putInt(PREF_PRESS_COLOR, colorVal).apply();
        BramsThemes.onAppearancePrefsChanged();
    }

    public static void setCapEntrance(Context ctx, boolean enabled) {
        ensurePrefs(ctx);
        sCapEntrance = enabled;
        SharedPreferences sp = BramsPrefs.get(ctx);
        if (sp != null) sp.edit().putBoolean(PREF_CAP_ENTRANCE, enabled).apply();
        BramsThemes.onAppearancePrefsChanged();
    }

    public static int rgbModeIndex(String mode) {
        if (mode == null) return 0;
        for (int i = 0; i < RGB_MODES.length; i++) {
            if (RGB_MODES[i].equals(mode)) return i;
        }
        return 0;
    }

    public static boolean modeUsesColor(String m) {
        return "static".equals(m) || "breathing".equals(m) || "reactive".equals(m)
                || "ripple".equals(m) || "starlight".equals(m) || "rain".equals(m) || "visor".equals(m);
    }

    public static boolean modeUsesSpeed(String m) {
        return !"off".equals(m) && !"static".equals(m);
    }

    /** Mutual-exclusion state machine for bottom-left switch key: 0=Globe, 1=Emoji, 2=Hidden. */
    public static boolean[] computeSwitchKeyFlags(int mode) {
        if (mode == 1) return new boolean[]{false, true};
        if (mode == 2) return new boolean[]{false, false};
        return new boolean[]{true, false};
    }

    public static int resolveSwitchKeyMode(boolean langSwitchOn, boolean emojiSwitchOn) {
        if (langSwitchOn) return 0;
        if (emojiSwitchOn) return 1;
        return 2;
    }

    /** Mutual-exclusion state machine for press-color source: 0=Theme, 1=System, 2=Custom. */
    public static boolean[] computePressSourceFlags(int src) {
        if (src == 0) return new boolean[]{true, false};
        if (src == 1) return new boolean[]{false, true};
        return new boolean[]{false, false};
    }

    public static int resolvePressSource(boolean reflectAccent, boolean reflectApp) {
        if (reflectAccent) return 0;
        if (reflectApp) return 1;
        return 2;
    }

    public static float releaseStiffness(Context ctx) {
        float sn = getKeySpring(ctx) / 100f;
        return 320f + sn * 1450f;
    }

    public static float releaseDamping(Context ctx) {
        float sn = getKeySpring(ctx) / 100f;
        return 0.92f - sn * 0.44f;
    }

    public static int lerpColor(float t, int c1, int c2) {
        float f = t < 0f ? 0f : (t > 1f ? 1f : t);
        float inv = 1f - f;
        return Color.argb(
                Math.round(Color.alpha(c1) * inv + Color.alpha(c2) * f),
                Math.round(Color.red(c1) * inv + Color.red(c2) * f),
                Math.round(Color.green(c1) * inv + Color.green(c2) * f),
                Math.round(Color.blue(c1) * inv + Color.blue(c2) * f));
    }

    private static int hsv(float h, float s, float v) {
        float hh = ((h % 360f) + 360f) % 360f;
        return Color.HSVToColor(new float[]{hh, s, v});
    }

    /** Used only by the small RGB mode picker tiles inside BramsLightsUi. */
    public static int evalRgbColor(
            String mode, int rgbColor, int speed, int backlight,
            float cx, float cy, float bx, float by, float bw, float bh,
            float react, long nowMs, boolean dummy) {
        float nx = bw > 1f ? (cx - bx) / bw : 0.5f;
        float ny = bh > 1f ? (cy - by) / bh : 0.5f;
        float spd = 0.35f + (speed / 100f) * 1.9f;
        float t = (nowMs % 600000L) / 1000f * spd;
        int baseCol = (rgbColor == 1)
                ? hsv((nx * 300f + ny * 60f), 0.85f, 1.0f)
                : (rgbColor | 0xFF000000);
        float bl = 0.35f + (backlight / 100f) * 0.65f;

        if ("static".equals(mode)) {
            return lerpColor(bl, 0xFF262830, baseCol);
        } else if ("breathing".equals(mode)) {
            float p = (float) (0.5 + 0.5 * Math.sin(t * 2.4));
            return lerpColor(p * bl, 0xFF20222A, baseCol);
        } else if ("wave".equals(mode)) {
            return hsv((nx * 300f - t * 140f), 0.85f, bl);
        } else if ("waterfall".equals(mode)) {
            return hsv((ny * 260f - t * 150f), 0.85f, bl);
        } else if ("cycle".equals(mode)) {
            return hsv((t * 95f), 0.85f, bl);
        } else if ("reactive".equals(mode) || "ripple".equals(mode)) {
            return lerpColor(Math.max(0.12f, react) * bl, 0xFF242730, baseCol);
        } else if ("starlight".equals(mode)) {
            int hash = ((int) (nx * 13f) * 73856093) ^ ((int) (ny * 7f) * 19349663);
            float tw = (float) Math.max(0.0, Math.sin(t * 3.1 + (hash & 63)));
            return lerpColor(tw * bl, 0xFF20222A, baseCol);
        } else if ("spiral".equals(mode)) {
            double ang = Math.atan2(ny - 0.5, nx - 0.5);
            return hsv((float) (Math.toDegrees(ang) + t * 160f), 0.88f, bl);
        } else if ("rain".equals(mode)) {
            float drop = ((ny - t * 0.85f + ((int) (nx * 10f)) * 0.37f) % 1.0f + 1.0f) % 1.0f;
            float inten = drop < 0.35f ? (1f - drop / 0.35f) : 0.08f;
            return lerpColor(inten * bl, 0xFF20222A, baseCol);
        } else if ("visor".equals(mode)) {
            float scan = (float) (0.5 + 0.45 * Math.sin(t * 2.8));
            float dist = Math.max(0f, 1f - Math.abs(nx - scan) * 4.2f);
            return lerpColor(dist * bl, 0xFF20222A, baseCol);
        } else if ("fire".equals(mode)) {
            float flicker = (float) (0.55 + 0.45 * Math.sin(t * 5.2 + nx * 9.0));
            float heat = Math.min(1f, (ny * 0.75f + 0.25f) * flicker);
            return hsv(heat * 42f, 0.95f, Math.min(1f, (0.35f + heat * 0.65f) * bl));
        }
        return 0xFF323640;
    }
}
