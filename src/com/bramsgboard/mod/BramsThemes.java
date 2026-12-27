package com.bramsgboard.mod;

import android.app.UiModeManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.PorterDuff;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.inputmethodservice.InputMethodService;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.Process;
import android.os.SystemClock;
import android.preference.PreferenceManager;
import android.text.InputType;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.Window;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import com.brams.orig.L1.O0;
import com.brams.orig.L1.S0;
import com.brams.orig.L1.d;
import com.brams.orig.L1.q0;
import com.brams.orig.P1.C1;
import com.brams.orig.P1.H1;
import com.brams.orig.P1.U0;
import com.brams.orig.P1.W;
import com.brams.orig.P1.a1;
import com.brams.orig.P1.g1;
import com.brams.orig.P1.x0;
import com.brams.orig.P1.y0;
import com.liquidglass.kb.LiquidBridge;
import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Verbatim Brams Keyboard Theme & Renderer Bridge for GBrams (v1.0.1 Crash-Proof & Battery-Tuned):
 * - Serializes all native Skia/Path/Paint/Shader/Texture work under BRAMS_RENDER_LOCK.
 * - Eliminates per-frame View invalidation loops & JNI/GC churn via tag-guarded styling and
 *   fast layout dirty-checking.
 * - Uses a single low-priority LIFO thumbnail worker with a shared offscreen a1 instance,
 *   RGB_565 bitmaps, and immediate S0 texture eviction.
 */
public final class BramsThemes {
    /** Global lock protecting transplanted Brams static Skia Path/Paint/Matrix/Texture singletons. */
    public static final Object BRAMS_RENDER_LOCK = new Object();

    public static final String PREF_THEME_ID = "brams_theme_id";
    public static final String PREF_THEME_MODE = "brams_theme_mode"; // system | light | dark | amoled
    public static final String PREF_KEYCAP_ID = "brams_keycap_id";   // 18 Brams W ids
    public static final String PREF_KEYCAP_SHAPE_LEGACY = "brams_keycap_shape";
    public static final String PREF_TOP_RADIUS = "brams_top_radius";
    public static final String PREF_GAP_H = "brams_gap_h";
    public static final String PREF_GAP_V = "brams_gap_v";
    public static final String PREF_LEGEND_SCALE = "brams_legend_scale";
    public static final String PREF_LEGEND_CAPS = "brams_legend_caps";
    public static final String PREF_BLANK_KEYS = "brams_blank_keys";
    /** Display-only: show the small secondary digit/symbol labels on letter keys (long-press keeps working). */
    public static final String PREF_HINT_LABELS = "brams_hint_labels_visible";
    public static final String PREF_THEME_WAVE = "brams_theme_wave";
    public static final String PREF_SYSTEM_FONT = "brams_system_font";
    public static final String PREF_APPEARANCE_ENGINE = "gbrams_appearance_engine";
    public static final String PREF_LIQUID_SAVED_GLASS_ON = "gbrams_liquid_saved_glass_on";
    public static final String PREF_GBOARD_THEME_MODE = "gbrams_gboard_theme_mode"; // system | light | dark
    public static final String PREF_GBOARD_DYNAMIC_COLOR = "gbrams_gboard_dynamic_color";

    public static final String[] ENGINE_IDS = {"brams", "liquid", "gboard", "mine"};
    public static final String[] ENGINE_LABELS = {"Brams", "Liquid", "Gboard", "Của tôi"};

    public static final String[] MODE_IDS = {"system", "light", "dark", "amoled"};
    public static final String[] MODE_LABELS_VI = {"Tự động", "Sáng", "Tối", "OLED"};

    public static final String[] GBOARD_MODE_IDS = {"system", "light", "dark"};
    public static final String[] GBOARD_MODE_LABELS_VI = {"Theo hệ thống", "Sáng", "Tối"};

    // Compatibility constants for BramsLightsUi spring preview accent lookup
    public static final int C_KEY_ACCENT = 0;
    public static final int C_ACCENT_SKIRT_BOT = 1;
    public static final int C_LEGEND_ACCENT = 2;

    // Brams R.drawable.ic_k_* IDs (resolved from assets/brams_res.apk via BramsResContext)
    public static final int IC_K_ARROW = 0x7f0800a2;
    public static final int IC_K_DONE = 0x7f0800a8;
    public static final int IC_K_ENTER = 0x7f0800ab;
    public static final int IC_K_SEARCH = 0x7f0800b7;

    // Clean Gboard view & theme resource IDs
    public static final int ID_KEYBOARD_AREA = 0x7f0b05c5;
    public static final int ID_BOTTOM_FRAME = 0x7f0b05c9;
    public static final int ID_TOP_HEADER_HOLDER = 0x7f0b02ce;
    public static final int ID_HEADER_HOLDER = 0x7f0b05ea;
    public static final int ID_BODY_HOLDER = 0x7f0b05c8;
    public static final int ID_SOFTKEY_HOST = 0x7f0b03c0;
    public static final int ID_TRANSLATE_HEADER_ROOT = 0x7f0b29d8;
    public static final int ID_CLIPBOARD_HEADER_ROOT = 0x7f0b019f;
    public static final int ID_CLIPBOARD_TRANSLATE_EDIT = 0x7f0b00e9;
    public static final int ID_TRANSLATE_QUERY_BG = 0x7f0b29e0;
    public static final int ID_TRANSLATE_EDIT_TEXT = 0x7f0b29e1;
    public static final int ID_TRANSLATE_STATUS_CARD = 0x7f0b29e4;
    public static final int ID_TRANSLATE_SRC_LANG = 0x7f0b29e8;
    public static final int ID_TRANSLATE_DST_LANG = 0x7f0b29eb;
    private static final int GBOARD_PREF_ADD_THEME_RES = 0x7f140a00;
    private static final int GBOARD_SILK_DARK_RES = 0x7f1408d9;
    private static final int GBOARD_SILK_LIGHT_RES = 0x7f1408da;
    private static final int GBOARD_THEME_DARK_RES = 0x7f1408db;
    private static final int GBOARD_THEME_LIGHT_RES = 0x7f1408dc;
    private static final int GBOARD_M3_DARK_RES = 0x7f1408df;
    private static final int GBOARD_M3_LIGHT_RES = 0x7f1408e0;
    private static final int GBOARD_MAT_DARK_RES = 0x7f1408e1;
    private static final int GBOARD_MAT_LIGHT_RES = 0x7f1408e2;

    private static final int TAG_KEY_BINDING = 0x62720301;
    private static final int TAG_APPLIED_TXT_COL = 0x62720304;
    private static final int TAG_APPLIED_HINT_COL = 0x62720305;
    private static final int TAG_APPLIED_ICON_TINT = 0x62720306;
    private static final int TAG_APPLIED_BG_COL = 0x62720307;
    private static final int TAG_ATTACH_HOOK = 0x62720308;
    private static final int TAG_SORT_COORD = 0x62720309;
    private static final int TAG_BRAMS_MUTATED = 0x6272030A;
    private static final int TAG_LIQUID_CLEANED_EPOCH = 0x6272030B;
    private static final int TAG_WIN_VIS_HOOK = 0x6272030C;
    private static final int TAG_ORIG_CSL = 0x6272030D;
    private static final int TAG_ORIG_BG = 0x6272030E;
    private static final int TAG_ORIG_IMG_ALPHA = 0x6272030F;
    private static final int TAG_HDR_WATCHER = 0x62720311;
    private static final int TAG_BODY_WATCHER = 0x62720312;
    private static final int TAG_SUPPRESSED_SIBLING_ALPHA = 0x62720313;
    private static final int TAG_ORIG_FG = 0x62720314;
    private static final int TAG_BLANK_MUTATED = 0x62720315;
    private static final int TAG_HINT_LABEL_HIDDEN = 0x6272031D;
    private static final int TAG_BLANK_HIDDEN_CHILD = 0x62720316;
    private static final int TAG_BLANK_APPLIED_STATE = 0x62720317;
    private static final int TAG_FONT_SCALE_STATE = 0x62720318;
    private static final int TAG_FONT_SCALE_APPLIED_EPOCH = 0x62720319;
    private static final Object NULL_BG_SENTINEL = new Object();
    private static volatile int sBlankKeysEpoch = 1;
    private static volatile int sLegendScaleEpoch = 1;

    private static volatile Field sKvhActiveViewField;
    private static volatile Field sKvhPreviewViewField;
    private static volatile boolean sKvhFieldsResolved;
    private static final ConcurrentHashMap<String, Integer> sAppIconColorCache =
            new ConcurrentHashMap<String, Integer>(64);
    private static volatile String sActiveEditorPkg;
    private static volatile String sLastExternalAppPkg;
    private static volatile int sLastResolvedAppPressColor;

    private static volatile boolean prefsLoaded;
    private static SharedPreferences.OnSharedPreferenceChangeListener prefListener;

    private static volatile String sThemeId = "braun";
    private static volatile String sThemeMode = "system";
    private static volatile String sKeycapId = "braun";
    private static volatile int sTopRadiusDp = 0;
    private static volatile int sGapHDp = 5;
    private static volatile int sGapVDp = 7;
    private static volatile int sLegendScalePct = 100;
    private static volatile boolean sLegendCaps = false;
    private static volatile boolean sBlankKeys = false;
    private static volatile boolean sHintLabels = true;
    private static volatile int sHintLabelsEpoch = 1;
    private static volatile boolean sThemeWave = true;
    private static volatile boolean sSystemFont = false;
    private static volatile Map<String, String> sCustomKeysMap = Collections.emptyMap();
    private static volatile boolean sPasswordField = false;
    private static volatile String sAppearanceEngine = "brams";
    private static volatile boolean sLiquidSavedGlassOn = true;
    private static volatile String sGboardThemeMode = "system";
    private static volatile boolean sGboardDynamicColor = false;
    private static volatile WeakReference<View> sActiveInputViewRef;
    private static volatile String sLastEngineAppliedOnInputView = "";
    private static volatile int sEngineSwitchEpoch = 1;
    private static volatile int sGen = 1;
    private static volatile Boolean sLastKnownDark = null;
    private static volatile String sLastKnownThemeSpec = null;
    private static volatile Boolean sLastConfigDark = null;
    private static volatile Boolean sLastAppliedSystemDark = null;
    private static volatile Boolean sCachedLiveSysDark = null;
    private static volatile long sCachedLiveSysDarkAtMs = 0L;
    private static final ConcurrentHashMap<String, Integer> sPlaceholderBodyCache =
            new ConcurrentHashMap<String, Integer>(128);

    // Live BramsCanvasView instance driving InputView
    private static BramsCanvasView sLiveCanvas;
    private static volatile boolean sImeWindowShown = false;
    private static volatile long sLastWindowHiddenUptimeMs = 0L;
    private static volatile boolean sPendingWindowEntrance = false;
    private static boolean sLastSuppressedOverlayIcons = false;
    private static volatile int sLockedSpaceGesturePtrId = -1;
    private static int sAppliedGen = -1;
    private static int sLastChassisW = -1;
    private static int sLastChassisH = -1;
    private static int sLastNavColor = 0;
    private static WeakReference<View> sLastNavRootRef;
    private static float sKeyboardTopHint = -1f;

    // Zero-walk fast-path cache for 60fps animation frames (skips full View-tree walks when layout & keys are unchanged)
    private static int sCachedSyncGen = -1;
    private static int sCachedSyncW = -1;
    private static int sCachedSyncH = -1;
    private static int sCachedChL = Integer.MIN_VALUE;
    private static int sCachedChT = Integer.MIN_VALUE;
    private static WeakReference<View> sCachedBodyHolderRef;
    private static WeakReference<View> sCachedActiveBodyChildRef;
    private static int sCachedBodyChildCount = -1;
    private static int sCachedScrollStamp = 0;
    private static boolean sCachedUtilityPanel = false;
    private static volatile boolean sEverRenderedBrams = false;
    private static final ArrayList<View> sCachedSoftKeys = new ArrayList<View>(64);
    private static q0 sCachedHdrPal;
    private static int sCachedHdrStamp = 0;
    private static q0 sCachedTopHdrPal;
    private static int sCachedTopHdrStamp = 0;
    private static final int TAG_HOLDERS_CACHE = 0x62720099;
    private static final int TAG_SCROLL_WATCHER = 0x6272009A;

    private static final Rect tmpRect = new Rect();
    private static final Rect tmpChildRect = new Rect();
    private static final RectF tmpChassis = new RectF();
    private static final float[] tmpScaleXY = {1f, 1f};
    private static float sCachedKeyScaleX = 1f;
    private static float sCachedKeyScaleY = 1f;
    private static final RectF tmpHdrRectF = new RectF();
    private static final float[] tmpHdrBot = new float[1];
    private static final Paint hdrStripPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final Path hdrStripPath = new Path();
    private static final float[] hdrRadii = new float[8];

    private static final ArrayList<View> tmpSoftKeys = new ArrayList<View>(64);
    private static final ArrayList<ArrayList<View>> tmpRows = new ArrayList<ArrayList<View>>(8);
    private static final ArrayList<ArrayList<View>> sRowPool = new ArrayList<ArrayList<View>>(8);
    private static final ArrayList<Float> tmpWidths = new ArrayList<Float>(16);

    // Pre-allocated comparators (zero per-frame allocations & zero JNI calls inside compare!)
    private static final Comparator<ArrayList<View>> ROW_TOP_COMPARATOR = new Comparator<ArrayList<View>>() {
        @Override
        public int compare(ArrayList<View> a, ArrayList<View> b) {
            int ta = getPackedTop(a.get(0));
            int tb = getPackedTop(b.get(0));
            return ta < tb ? -1 : (ta > tb ? 1 : 0);
        }
    };
    private static final Comparator<View> KEY_LEFT_COMPARATOR = new Comparator<View>() {
        @Override
        public int compare(View a, View b) {
            int la = getPackedLeft(a);
            int lb = getPackedLeft(b);
            return la < lb ? -1 : (la > lb ? 1 : 0);
        }
    };

    // Pointer tracking -> Brams U0 / O0 for 0ms native spring + RGB reactive/ripple + interactive wear
    private static final U0[] sPtrU0 = new U0[16];
    private static final com.brams.orig.P1.O0[] sPtrKey = new com.brams.orig.P1.O0[16];

    // Single-threaded LIFO thumbnail cache & shared offscreen renderer (prevents native Skia races & OOM!)
    private static final int MAX_THUMB_BYTES = 10 * 1024 * 1024;
    private static final int MAX_PENDING_THUMBS = 18;
    private static int sThumbBytes = 0;
    private static final LinkedHashMap<String, Bitmap> sThumbCache = new LinkedHashMap<String, Bitmap>(64, 0.75f, true);
    private static final ArrayList<ThumbTask> sThumbQueue = new ArrayList<ThumbTask>(24);
    private static boolean sThumbWorkerStarted = false;
    private static volatile long sThumbDeferUntilUptimeMs = 0L;
    private static a1 sSharedThumbView;
    private static volatile Handler sMainHandler;

    private static final class ThumbTask {
        final Context appCtx;
        final String key;
        final String themeId;
        final String modeStr;
        final String shapeId;
        final int widthPx;
        final ArrayList<Runnable> callbacks = new ArrayList<Runnable>(2);

        ThumbTask(Context appCtx, String key, String themeId, String modeStr, String shapeId, int widthPx, Runnable cb) {
            this.appCtx = appCtx;
            this.key = key;
            this.themeId = themeId;
            this.modeStr = modeStr;
            this.shapeId = shapeId;
            this.widthPx = widthPx;
            if (cb != null) this.callbacks.add(cb);
        }
    }

    private static final class KeyBinding {
        com.brams.orig.P1.O0 bramsKey;
        x0 action;
        boolean forceAccent;
        String label = "";
        String hint = "";
        String slot = "";
        int rowIdx = -1;
        boolean keepGraphicIcon;
        TextView cachedMainTv;
        ImageView cachedIconIv;
        TextView cachedHintTv;
        String cachedRawHint = "";
        Object cachedSoftKeyDef;
        Drawable cachedIconDrawable;
        String cachedRawMain = "";
        String cachedCd = "";
        int lastLeft;
        int lastTop;
        int lastW;
        int lastH;
        int lastIconW;
        int lastIconH;
        boolean lastActivated;
        boolean lastSelected;
    }

    private BramsThemes() {}

    private static void setPackedCoords(View v, int left, int top) {
        long packed = (((long) top) << 32) | (((long) left) & 0xFFFFFFFFL);
        v.setTag(TAG_SORT_COORD, Long.valueOf(packed));
    }

    private static int getPackedLeft(View v) {
        Object t = v.getTag(TAG_SORT_COORD);
        return (t instanceof Long) ? (int) (((Long) t).longValue() & 0xFFFFFFFFL) : 0;
    }

    private static int getPackedTop(View v) {
        Object t = v.getTag(TAG_SORT_COORD);
        return (t instanceof Long) ? (int) (((Long) t).longValue() >>> 32) : 0;
    }

    // =========================================================================
    // 1. PREFERENCES & EXACT BRAMS PALETTE / PRESET RESOLUTION
    // =========================================================================

    public static void ensurePrefs(final Context context) {
        if (prefsLoaded || context == null) return;
        synchronized (BramsThemes.class) {
            if (prefsLoaded) return;
            final Context app = context.getApplicationContext() != null ? context.getApplicationContext() : context;
            BramsResContext.initBramsGlobals(app);
            BramsEffects.ensurePrefs(app);
            reloadPrefs(app);
            SharedPreferences sp = BramsPrefs.get(app);
            if (sp != null) {
                prefListener = new SharedPreferences.OnSharedPreferenceChangeListener() {
                    @Override
                    public void onSharedPreferenceChanged(SharedPreferences prefs, String key) {
                        if (GBramsSmartEngine.isTypingDataKey(key)) return;
                        if (key == null || key.startsWith("brams_") || key.startsWith("gbrams_")) {
                            reloadPrefs(app);
                            onAppearancePrefsChanged();
                            syncGboardInternalDarkIfNeeded(app);
                        }
                    }
                };
                sp.registerOnSharedPreferenceChangeListener(prefListener);
            }
            wipeLegacyGboardCustomThemePref(app);
            LiquidBridge.syncMasterEngine(app, "liquid".equals(sAppearanceEngine), sLiquidSavedGlassOn, null);
            prefsLoaded = true;
            syncGboardInternalDarkIfNeeded(app);
        }
    }

    private static void reloadPrefs(Context context) {
        BramsEffects.reloadPrefs(context);
        SharedPreferences sp = BramsPrefs.get(context);
        if (sp == null) return;

        String tid = sp.getString(PREF_THEME_ID, "braun");
        if (tid == null || tid.isEmpty() || "off".equals(tid) || findThemeIndex(tid) < 0) {
            tid = "braun";
            sp.edit().putString(PREF_THEME_ID, "braun").apply();
        }
        sThemeId = tid;

        String mode = sp.getString(PREF_THEME_MODE, "system");
        sThemeMode = (mode != null && modeToInt(mode) >= 0) ? mode : "system";

        String kid = sp.getString(PREF_KEYCAP_ID, null);
        if (kid == null || kid.isEmpty()) {
            int legacy = sp.getInt(PREF_KEYCAP_SHAPE_LEGACY, 0);
            String[] legacyMap = {"braun", "sa", "round", "chiclet", "low", "cherry"};
            kid = (legacy >= 0 && legacy < legacyMap.length) ? legacyMap[legacy] : "braun";
        }
        if (findShapeIndex(kid) < 0) kid = "braun";
        sKeycapId = kid;

        sTopRadiusDp = clamp(sp.getInt(PREF_TOP_RADIUS, 0), 0, 28);
        sGapHDp = clamp(sp.getInt(PREF_GAP_H, 5), 2, 12);
        sGapVDp = clamp(sp.getInt(PREF_GAP_V, 7), 3, 14);
        sLegendScalePct = clamp(sp.getInt(PREF_LEGEND_SCALE, 100), 75, 130);
        sLegendCaps = sp.getBoolean(PREF_LEGEND_CAPS, false);
        boolean nextHints = sp.getBoolean(PREF_HINT_LABELS, true);
        if (nextHints != sHintLabels) {
            sHintLabels = nextHints;
            sHintLabelsEpoch++;
        }
        boolean nextBlank = sp.getBoolean(PREF_BLANK_KEYS, false);
        if (nextBlank != sBlankKeys) {
            sBlankKeys = nextBlank;
            sBlankKeysEpoch++;
            sCachedSyncGen = -1;
        }
        sThemeWave = sp.getBoolean(PREF_THEME_WAVE, true);
        sSystemFont = sp.getBoolean(PREF_SYSTEM_FONT, false);
        sCustomKeysMap = Collections.unmodifiableMap(
                BramsCustomKeysUi.parseAppliedMap(sp.getString(BramsCustomKeysUi.PREF_CUSTOM_KEYS, "")));
        sAppearanceEngine = normalizeEngineId(sp.getString(PREF_APPEARANCE_ENGINE, "brams"));
        sLiquidSavedGlassOn = sp.getBoolean(PREF_LIQUID_SAVED_GLASS_ON, true);
        sGboardThemeMode = normalizeGboardThemeMode(sp.getString(PREF_GBOARD_THEME_MODE, "system"));
        sGboardDynamicColor = sp.getBoolean(PREF_GBOARD_DYNAMIC_COLOR, false);
    }

    private static int clamp(int v, int lo, int hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }

    public static void onAppearancePrefsChanged() {
        sGen++;
        sCachedHdrStamp = 0;
        sCachedTopHdrStamp = 0;
        GBramsSuggestionBar.onThemeOrConfigChanged();
        View liveIv = sActiveInputViewRef != null ? sActiveInputViewRef.get() : null;
        if (liveIv == null) {
            liveIv = BramsHook.getLastInputView();
        }
        if (!shouldRunBramsRenderer(sAppearanceEngine)) {
            if (liveIv != null) {
                syncKeyFontScaleOnInputViewIfNeeded(liveIv);
                if (shouldRunMineRenderer(sAppearanceEngine)) {
                    GBramsMineTheme.restyleLiveInputView(liveIv);
                    liveIv.invalidate();
                } else {
                    GBramsToolsPanelSkin.apply(liveIv, null);
                }
            }
            LiquidBridge.onLightingPrefsChanged(liveIv);
            return;
        }
        BramsCanvasView host = sLiveCanvas;
        if (host != null) {
            host.wakeUp();
        }
        if (liveIv != null) {
            liveIv.invalidate();
        }
    }

    public static void reloadAllPrefsAfterRestore(Context ctx) {
        if (ctx == null) return;
        Context app = ctx.getApplicationContext() != null ? ctx.getApplicationContext() : ctx;
        reloadPrefs(app);
        View liveIv = sActiveInputViewRef != null ? sActiveInputViewRef.get() : BramsHook.getLastInputView();
        LiquidBridge.syncMasterEngine(app, "liquid".equals(sAppearanceEngine), sLiquidSavedGlassOn, liveIv);
        sLastKnownThemeSpec = null;
        if ("gboard".equals(sAppearanceEngine) && liveIv != null) {
            sLastEngineAppliedOnInputView = "";
            ensureDetachedForStockGboard(liveIv);
        } else if ("mine".equals(sAppearanceEngine)) {
            GBramsMineTheme.invalidatePreparedBackdrop();
            if (liveIv != null) {
                sLastEngineAppliedOnInputView = "";
                ensureDetachedForMine(liveIv);
            }
        }
        syncGboardInternalDarkIfNeeded(app);
        onAppearancePrefsChanged();
    }

    public static void wakeLiveCanvas() {
        if (!shouldRunBramsRenderer(sAppearanceEngine)) return;
        BramsCanvasView bv = sLiveCanvas;
        if (bv != null) {
            bv.wakeUp();
        }
    }

    public static boolean shouldTriggerWindowEntrance(
            boolean wasWindowShown,
            String engineId,
            boolean capEntranceEnabled,
            boolean isUtilityPanel,
            boolean isMorphPalette,
            long nowUptimeMs,
            long lastHiddenUptimeMs) {
        if (wasWindowShown) return false;
        if (!shouldRunBramsRenderer(engineId)) return false;
        if (!capEntranceEnabled || isUtilityPanel || isMorphPalette) return false;
        if (lastHiddenUptimeMs > 0L && (nowUptimeMs - lastHiddenUptimeMs) < 220L) {
            return false;
        }
        return true;
    }

    private static void ensureCapAnimationSoundCallback(final Context ctx, BramsCanvasView bv) {
        if (bv == null || bv.q0 != null) return;
        final Context appCtx = (ctx != null && ctx.getApplicationContext() != null) ? ctx.getApplicationContext() : ctx;
        bv.setOnCapAnimation(new com.brams.orig.l3.c() {
            @Override
            public Object invoke(Object arg) {
                float rate = (arg instanceof Number) ? ((Number) arg).floatValue() : 1.0f;
                BramsSound.playKeycapEntrance(appCtx, rate);
                return null;
            }
        });
    }

    public static void onKeyboardStartInputView(Context ctx, EditorInfo ei, boolean restarting) {
        if (ctx != null) ensurePrefs(ctx);
        noteEditorPackage(ctx, ei != null ? ei.packageName : null);
        setPasswordField(isPasswordEditorInfo(ei));
        onKeyboardActivated();
    }

    public static void noteEditorPackage(Context ctx, String pkg) {
        String trimmed = pkg != null ? pkg.trim() : "";
        if (!trimmed.isEmpty()) {
            sActiveEditorPkg = trimmed;
            String selfPkg = ctx != null ? ctx.getPackageName() : "";
            if (!trimmed.equals(selfPkg)) {
                sLastExternalAppPkg = trimmed;
            }
        }
        if (ctx != null
                && BramsEffects.isPressColorOn(ctx)
                && GBramsEnginePrefs.getPressColorSource(ctx) == 1) {
            String target = resolveActiveTargetPackage(ctx);
            int nowCol = (target != null && !target.isEmpty()) ? getAppIconColor(ctx, target) : 0;
            if (nowCol != sLastResolvedAppPressColor) {
                sLastResolvedAppPressColor = nowCol;
                onAppearancePrefsChanged();
            }
        }
    }

    public static String resolveTargetAppPackage(String editorPkg, String selfPkg, String lastExternalPkg) {
        String ed = editorPkg != null ? editorPkg.trim() : "";
        String self = selfPkg != null ? selfPkg.trim() : "";
        if (!ed.isEmpty() && !ed.equals(self)) {
            return ed;
        }
        String last = lastExternalPkg != null ? lastExternalPkg.trim() : "";
        if (!last.isEmpty() && !last.equals(self)) {
            return last;
        }
        return ed;
    }

    private static String resolveActiveTargetPackage(Context ctx) {
        if (ctx == null) return "";
        String selfPkg = ctx.getPackageName();
        String livePkg = sActiveEditorPkg;
        if (livePkg == null || livePkg.isEmpty() || livePkg.equals(selfPkg)) {
            try {
                InputMethodService ims = BramsHook.resolveIms(ctx);
                EditorInfo ei = GBramsEnginePrefs.getActiveEditorInfo(ims);
                if (ei != null && ei.packageName != null && !ei.packageName.trim().isEmpty()) {
                    livePkg = ei.packageName.trim();
                    sActiveEditorPkg = livePkg;
                    if (!livePkg.equals(selfPkg)) {
                        sLastExternalAppPkg = livePkg;
                    }
                }
            } catch (Throwable ignore) {}
        }
        return resolveTargetAppPackage(livePkg, selfPkg, sLastExternalAppPkg);
    }

    public static int extractDominantIconColor(int[] pixels, int width, int height) {
        if (pixels == null || width <= 0 || height <= 0 || pixels.length < width * height) {
            return 0;
        }
        float[] binWeight = new float[24];
        float[] binR = new float[24];
        float[] binG = new float[24];
        float[] binB = new float[24];
        int total = width * height;
        for (int i = 0; i < total; i++) {
            int c = pixels[i];
            int a = (c >>> 24) & 0xFF;
            if (a < 200) continue;
            int r = (c >>> 16) & 0xFF;
            int g = (c >>> 8) & 0xFF;
            int b = c & 0xFF;
            int maxC = r > g ? (r > b ? r : b) : (g > b ? g : b);
            if (maxC == 0) continue;
            float val = maxC / 255.0f;
            if (val < 0.30f) continue;
            int minC = r < g ? (r < b ? r : b) : (g < b ? g : b);
            int delta = maxC - minC;
            float sat = (float) delta / (float) maxC;
            if (sat < 0.35f) continue;

            float hue;
            if (delta == 0) {
                hue = 0f;
            } else if (maxC == r) {
                hue = 60f * (((g - b) / (float) delta) % 6f);
            } else if (maxC == g) {
                hue = 60f * (((b - r) / (float) delta) + 2f);
            } else {
                hue = 60f * (((r - g) / (float) delta) + 4f);
            }
            if (hue < 0f) hue += 360f;
            int bin = (int) (hue / 15f);
            if (bin < 0) bin = 0;
            else if (bin > 23) bin = 23;

            float w = sat * val;
            binWeight[bin] += w;
            binR[bin] += r * w;
            binG[bin] += g * w;
            binB[bin] += b * w;
        }
        int bestBin = 0;
        float bestW = binWeight[0];
        for (int b = 1; b < 24; b++) {
            if (binWeight[b] > bestW) {
                bestW = binWeight[b];
                bestBin = b;
            }
        }
        if (bestW < total * 0.03f || bestW <= 0f) {
            return 0;
        }
        int avgR = clamp(Math.round(binR[bestBin] / bestW), 0, 255);
        int avgG = clamp(Math.round(binG[bestBin] / bestW), 0, 255);
        int avgB = clamp(Math.round(binB[bestBin] / bestW), 0, 255);
        return 0xFF000000 | (avgR << 16) | (avgG << 8) | avgB;
    }

    public static int resolveEffectivePressColor(
            boolean pressColorOn, int pressSource, int appIconColor, int themeAccentColor, int customPressColor) {
        if (!pressColorOn) return 0;
        int chosen;
        if (pressSource == 2) {
            chosen = customPressColor;
        } else if (pressSource == 1) {
            chosen = appIconColor != 0 ? appIconColor : themeAccentColor;
        } else {
            chosen = themeAccentColor;
        }
        return 0xFF000000 | chosen;
    }

    public static int getAppIconColor(Context ctx, String pkg) {
        if (ctx == null || pkg == null || pkg.isEmpty()) return 0;
        Integer cached = sAppIconColorCache.get(pkg);
        if (cached != null) return cached.intValue();
        Bitmap bmp = null;
        try {
            Drawable icon = ctx.getPackageManager().getApplicationIcon(pkg);
            if (icon == null) return 0;
            final int sz = 48;
            bmp = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(bmp);
            icon.setBounds(0, 0, sz, sz);
            icon.draw(c);
            int[] px = new int[sz * sz];
            bmp.getPixels(px, 0, sz, 0, 0, sz, sz);
            int dominant = extractDominantIconColor(px, sz, sz);
            if (sAppIconColorCache.size() > 128) {
                sAppIconColorCache.clear();
            }
            sAppIconColorCache.put(pkg, Integer.valueOf(dominant));
            return dominant;
        } catch (Throwable ignore) {
            return 0;
        } finally {
            if (bmp != null && !bmp.isRecycled()) {
                try { bmp.recycle(); } catch (Throwable ignore) {}
            }
        }
    }

    public static int resolvePressColorForContext(Context ctx, int fallbackAccent) {
        int src = GBramsEnginePrefs.getPressColorSource(ctx);
        int appCol = 0;
        if (src == 1 && ctx != null) {
            String targetPkg = resolveActiveTargetPackage(ctx);
            if (targetPkg != null && !targetPkg.isEmpty()) {
                appCol = getAppIconColor(ctx, targetPkg);
            }
            sLastResolvedAppPressColor = appCol;
        }
        int customCol = ctx != null ? BramsEffects.getPressColor(ctx) : fallbackAccent;
        return resolveEffectivePressColor(true, src, appCol, fallbackAccent, customCol);
    }

    public static void onKeyboardWindowShown(Context ctx) {
        if (ctx != null) ensurePrefs(ctx);
        long now = SystemClock.uptimeMillis();
        boolean wasShown = sImeWindowShown;
        sImeWindowShown = true;

        BramsCanvasView bv = sLiveCanvas;
        q0 pal = bv != null ? bv.getPalette() : null;
        boolean isMorph = pal != null && pal.k();
        if (shouldTriggerWindowEntrance(
                wasShown,
                sAppearanceEngine,
                BramsEffects.isCapEntrance(ctx),
                sCachedUtilityPanel,
                isMorph,
                now,
                sLastWindowHiddenUptimeMs)) {
            sPendingWindowEntrance = true;
            if (bv != null) {
                ensureCapAnimationSoundCallback(ctx, bv);
                synchronized (BRAMS_RENDER_LOCK) {
                    bv.p0 = true;
                }
                bv.wakeUp();
            }
            View liveIv = sActiveInputViewRef != null ? sActiveInputViewRef.get() : null;
            if (liveIv != null) {
                liveIv.invalidate();
            }
        } else if (bv != null && shouldRunBramsRenderer(sAppearanceEngine)) {
            bv.wakeUp();
        } else if (!shouldRunBramsRenderer(sAppearanceEngine)) {
            View liveIv = sActiveInputViewRef != null ? sActiveInputViewRef.get() : BramsHook.getLastInputView();
            LiquidBridge.onLightingPrefsChanged(liveIv);
        }
    }

    public static void onKeyboardWindowHidden(Context ctx) {
        sImeWindowShown = false;
        sLastWindowHiddenUptimeMs = SystemClock.uptimeMillis();
        sPendingWindowEntrance = false;
        sLockedSpaceGesturePtrId = -1;
        BramsSound.stopEntranceFx();
        onKeyboardDeactivated();
    }

    /** True while this finger drives the space-bar cursor / language swipe, so it must not light up other keys. */
    public static boolean isLockedSpaceGesturePointer(int pointerId) {
        return pointerId >= 0 && pointerId == sLockedSpaceGesturePtrId;
    }

    public static void setLockedSpaceGesturePointer(int pointerId) {
        sLockedSpaceGesturePtrId = pointerId;
    }

    public static boolean shouldBlankLegendsForSpaceTrackpad() {
        return false;
    }

    public static boolean shouldSuppressOverlayIcons(
            boolean entrancePending,
            boolean waveObjPresent,
            boolean waveActive,
            boolean spaceTrackpadL0,
            float trackpadM0) {
        return entrancePending || (waveObjPresent && waveActive);
    }

    public static void setSpaceTrackpadActive(View inputView, boolean active) {
        float defX = inputView != null ? inputView.getWidth() * 0.5f : 0f;
        setSpaceTrackpadActive(inputView, active, defX);
    }

    public static void setSpaceTrackpadActive(View inputView, boolean active, float inputViewX) {
        if (!shouldRunBramsRenderer(sAppearanceEngine)) return;
        BramsCanvasView bv = sLiveCanvas;
        if (bv == null) return;
        long now = SystemClock.uptimeMillis();
        synchronized (BRAMS_RENDER_LOCK) {
            bv.L0 = active && shouldBlankLegendsForSpaceTrackpad();
            if (!bv.L0) {
                bv.M0 = 0.0f;
            }
            bv.d5 = active;
            bv.e5 = now;
            if (active) {
                bv.f5 = toCanvasX(inputViewX);
            }
        }
        bv.wakeUp();
        if (inputView != null) inputView.invalidate();
    }

    public static void setSpaceRulerState(View inputView, boolean active, float inputViewX) {
        if (!shouldRunBramsRenderer(sAppearanceEngine)) return;
        BramsCanvasView bv = sLiveCanvas;
        if (bv == null) return;
        long now = SystemClock.uptimeMillis();
        synchronized (BRAMS_RENDER_LOCK) {
            bv.d5 = active;
            bv.e5 = now;
            if (active) {
                bv.f5 = toCanvasX(inputViewX);
            }
        }
        bv.wakeUp();
        if (inputView != null) inputView.invalidate();
    }

    public static void updateSpaceRulerFingerX(View inputView, float inputViewX) {
        if (!shouldRunBramsRenderer(sAppearanceEngine)) return;
        BramsCanvasView bv = sLiveCanvas;
        if (bv == null) return;
        synchronized (BRAMS_RENDER_LOCK) {
            bv.f5 = toCanvasX(inputViewX);
        }
        bv.wakeUp();
        if (inputView != null) inputView.invalidate();
    }

    public static float toCanvasX(float inputViewX) {
        return sCachedChL != Integer.MIN_VALUE ? (inputViewX - sCachedChL) : inputViewX;
    }

    public static void onKeyboardActivated() {
        if (!shouldRunBramsRenderer(sAppearanceEngine)) return;
        BramsCanvasView bv = sLiveCanvas;
        if (bv != null) {
            bv.wakeUp();
        }
    }

    public static View getLiveInputView() {
        return sActiveInputViewRef != null ? sActiveInputViewRef.get() : null;
    }

    /** Full background suspension when neither the keyboard nor Settings UI is active. */
    public static void suspendForBackground() {
        onKeyboardDeactivated();
        trimUiThumbCache();
    }

    /** Releases Settings-only theme thumbnail bitmaps (~10 MB) & custom keycap preview caches when UI is hidden. */
    public static void trimUiThumbCache() {
        synchronized (sThumbQueue) {
            sThumbQueue.clear();
            sThumbQueue.notifyAll();
        }
        synchronized (sThumbCache) {
            sThumbCache.clear();
            sThumbBytes = 0;
        }
        synchronized (BRAMS_RENDER_LOCK) {
            sSharedThumbView = null;
        }
        BramsCustomKeysUi.trimCaches();
    }

    public static int getCachedThumbBytes() {
        synchronized (sThumbCache) {
            return sThumbBytes;
        }
    }

    public static void previewIntPref(String key, int value) {
        if (PREF_TOP_RADIUS.equals(key)) {
            sTopRadiusDp = Math.max(0, Math.min(28, value));
        } else if (PREF_GAP_H.equals(key)) {
            sGapHDp = Math.max(2, Math.min(12, value));
        } else if (PREF_GAP_V.equals(key)) {
            sGapVDp = Math.max(3, Math.min(14, value));
        } else if (PREF_LEGEND_SCALE.equals(key)) {
            int nextScale = Math.max(75, Math.min(130, value));
            if (sLegendScalePct != nextScale) {
                sLegendScalePct = nextScale;
                sLegendScaleEpoch++;
            }
        } else {
            return;
        }
        onAppearancePrefsChanged();
    }

    /** Immediately stops background redraws/timers and frees transient bitmaps when keyboard hides. */
    public static void onKeyboardDeactivated() {
        sLockedSpaceGesturePtrId = -1;
        onKeyTouchCancelAll(null);
        if (sLastSuppressedOverlayIcons && !sCachedSoftKeys.isEmpty()) {
            syncGraphicIconSuppression(sCachedSoftKeys, false);
        }
        sLastSuppressedOverlayIcons = false;
        sCachedSyncGen = -1;
        sCachedSoftKeys.clear();
        sCachedHdrPal = null;
        BramsCanvasView bv = sLiveCanvas;
        if (bv != null) {
            bv.pauseAndReleaseTransient();
            q0 pal = bv.getPalette();
            if (pal != null) {
                synchronized (BRAMS_RENDER_LOCK) {
                    retainTexturesForPaletteLocked(pal);
                }
            }
        }
    }

    public static int findThemeIndex(String id) {
        if (id == null) return -1;
        for (int i = 0; i < BramsThemeCatalog.COUNT; i++) {
            if (BramsThemeCatalog.IDS[i].equals(id)) return i;
        }
        return -1;
    }

    public static int findShapeIndex(String shapeId) {
        if (shapeId == null) return -1;
        for (int i = 0; i < BramsThemeCatalog.SHAPE_IDS.length; i++) {
            if (BramsThemeCatalog.SHAPE_IDS[i].equals(shapeId)) return i;
        }
        return -1;
    }

    public static int modeToInt(String mode) {
        if ("light".equals(mode)) return 1;
        if ("dark".equals(mode)) return 2;
        if ("amoled".equals(mode)) return 3;
        return 0; // system
    }

    public static String getThemeId(Context ctx) { ensurePrefs(ctx); return sThemeId; }
    public static String getThemeMode(Context ctx) { ensurePrefs(ctx); return sThemeMode; }
    public static String getKeycapId(Context ctx) { ensurePrefs(ctx); return sKeycapId; }
    public static int getTopRadiusDp(Context ctx) { ensurePrefs(ctx); return sTopRadiusDp; }
    public static int getGapHDp(Context ctx) { ensurePrefs(ctx); return sGapHDp; }
    public static int getGapVDp(Context ctx) { ensurePrefs(ctx); return sGapVDp; }
    public static int getLegendScalePct(Context ctx) { ensurePrefs(ctx); return sLegendScalePct; }

    public static void setLegendScalePct(Context ctx, int pct) {
        ensurePrefs(ctx);
        int clamped = clamp(pct, 75, 130);
        sLegendScalePct = clamped;
        sLegendScaleEpoch++;
        sCachedSyncGen = -1;
        SharedPreferences sp = BramsPrefs.get(ctx);
        if (sp != null) {
            sp.edit().putInt(PREF_LEGEND_SCALE, clamped).apply();
        }
        View liveIv = sActiveInputViewRef != null ? sActiveInputViewRef.get() : BramsHook.getLastInputView();
        if (liveIv != null && !shouldRunBramsRenderer(sAppearanceEngine)) {
            syncKeyFontScaleOnInputViewIfNeeded(liveIv);
            liveIv.invalidate();
        }
        onAppearancePrefsChanged();
    }

    /**
     * Baseline-safe key TextView font scaler (75%–130%) immune to SoftKeyView fast-recycle compounding
     * on Shift/Caps state changes AND composable with Gboard's internal SoftKeyboardView height-ratio resizes.
     * @param savedState float[3] = {basePx, lastAppliedPx, lastAppliedScale}
     */
    public static float computeScaledKeyTextSizePx(
            float currentPx, float[] savedState, int scalePct, boolean eligible) {
        if (!eligible || currentPx <= 0f || savedState == null || savedState.length < 3) {
            return currentPx;
        }
        float scale = clamp(scalePct, 75, 130) / 100.0f;
        float basePx = savedState[0];
        float lastAppliedPx = savedState[1];
        float lastScale = savedState[2] > 0.01f ? savedState[2] : 1.0f;

        if (basePx <= 0f) {
            basePx = currentPx;
        } else if (lastAppliedPx > 0f && Math.abs(currentPx - lastAppliedPx) > 0.45f) {
            // SoftKeyboardView height-ratio or fresh layout style externally updated textSize in-place!
            basePx = currentPx / lastScale;
        }
        float targetPx = basePx * scale;
        savedState[0] = basePx;
        savedState[1] = targetPx;
        savedState[2] = scale;
        return targetPx;
    }

    private static void applyKeyFontScaleRecursive(ViewGroup vg, int effPct, int depth) {
        if (vg == null || depth > 6) return;
        for (int i = 0, n = vg.getChildCount(); i < n; i++) {
            View c = vg.getChildAt(i);
            if (c == null) continue;
            if (c instanceof TextView) {
                TextView tv = (TextView) c;
                CharSequence txt = tv.getText();
                if (BramsPrefs.hasPrivateUseIconGlyph(txt)) continue;
                Object tagObj = tv.getTag(TAG_FONT_SCALE_STATE);
                if (effPct == 100 && !(tagObj instanceof float[])) {
                    continue;
                }
                float[] st = (tagObj instanceof float[] && ((float[]) tagObj).length >= 3)
                        ? (float[]) tagObj
                        : new float[3];
                float curPx = tv.getTextSize();
                float targetPx = computeScaledKeyTextSizePx(curPx, st, effPct, true);
                tv.setTag(TAG_FONT_SCALE_STATE, st);
                if (Math.abs(curPx - targetPx) > 0.25f) {
                    tv.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, targetPx);
                }
                if (effPct == 100) {
                    tv.setTag(TAG_FONT_SCALE_STATE, null);
                }
            } else if (c instanceof ViewGroup) {
                applyKeyFontScaleRecursive((ViewGroup) c, effPct, depth + 1);
            }
        }
    }

    public static void syncKeyFontScaleOnBoundSoftKey(View skv) {
        if (!(skv instanceof ViewGroup)) return;
        Context ctx = skv.getContext();
        ensurePrefs(ctx);
        int pct = shouldRunBramsRenderer(sAppearanceEngine) ? 100 : sLegendScalePct;
        boolean eligible = BramsPrefs.isSoftKeyView(skv)
                && !BramsPrefs.inHeader(skv)
                && !BramsPrefs.isCandidate(skv)
                && !isInsideUtilityPanelAncestors(skv);
        if (!eligible) return;
        applyKeyFontScaleRecursive((ViewGroup) skv, pct, 0);
    }

    private static void syncKeyFontScaleInTree(ViewGroup vg, int effPct, int depth) {
        if (vg == null || depth > 11) return;
        for (int i = 0, n = vg.getChildCount(); i < n; i++) {
            View c = vg.getChildAt(i);
            if (c == null) continue;
            if (BramsPrefs.isSoftKeyView(c)) {
                if (c instanceof ViewGroup
                        && !BramsPrefs.inHeader(c)
                        && !BramsPrefs.isCandidate(c)) {
                    applyKeyFontScaleRecursive((ViewGroup) c, effPct, 0);
                }
            } else if (c instanceof ViewGroup) {
                syncKeyFontScaleInTree((ViewGroup) c, effPct, depth + 1);
            }
        }
    }

    public static View resolveActiveHolderView(View holder) {
        return resolveActiveBodyKeyboardView(holder);
    }

    public static boolean isUtilityPanelViewTree(View root) {
        return (root instanceof ViewGroup) && hasUtilityPanelViews((ViewGroup) root, 0);
    }

    public static void syncKeyFontScaleOnInputViewIfNeeded(View inputView) {
        if (!(inputView instanceof ViewGroup)) return;
        Context ctx = inputView.getContext();
        ensurePrefs(ctx);
        int effPct = (shouldRunBramsRenderer(sAppearanceEngine) || shouldRunMineRenderer(sAppearanceEngine))
                ? 100
                : sLegendScalePct;
        int stamp = (sLegendScaleEpoch << 8) ^ effPct;
        View body = inputView.findViewById(ID_BODY_HOLDER);
        if (!(body instanceof ViewGroup)) return;
        View activeChild = resolveActiveBodyKeyboardView(body);
        View scanRoot = activeChild != null ? activeChild : body;
        Object applied = scanRoot.getTag(TAG_FONT_SCALE_APPLIED_EPOCH);
        if (applied instanceof Integer && ((Integer) applied).intValue() == stamp) {
            return;
        }
        boolean isUtility = (scanRoot instanceof ViewGroup) && hasUtilityPanelViews((ViewGroup) scanRoot, 0);
        if (!isUtility && scanRoot instanceof ViewGroup) {
            syncKeyFontScaleInTree((ViewGroup) scanRoot, effPct, 0);
            scanRoot.setTag(TAG_FONT_SCALE_APPLIED_EPOCH, Integer.valueOf(stamp));
        }
    }
    public static boolean isLegendCaps(Context ctx) { ensurePrefs(ctx); return sLegendCaps; }
    public static boolean isBlankKeys(Context ctx) { ensurePrefs(ctx); return sBlankKeys; }
    public static boolean isHintLabelsVisible(Context ctx) { ensurePrefs(ctx); return sHintLabels; }

    /** Pure rule used by every renderer: secondary labels are drawn only when the master switch is on. */
    public static boolean shouldDrawSecondaryHint(boolean hintLabelsVisible, boolean blankKeys) {
        return hintLabelsVisible && !blankKeys;
    }

    public static void setHintLabelsVisible(Context ctx, boolean visible) {
        ensurePrefs(ctx);
        sHintLabels = visible;
        sHintLabelsEpoch++;
        sCachedSyncGen = -1;
        SharedPreferences sp = BramsPrefs.get(ctx);
        if (sp != null) {
            sp.edit().putBoolean(PREF_HINT_LABELS, visible).apply();
        }
        View liveIv = sActiveInputViewRef != null ? sActiveInputViewRef.get() : BramsHook.getLastInputView();
        if (liveIv != null && !shouldRunBramsRenderer(sAppearanceEngine)) {
            syncBlankKeysOnInputViewIfNeeded(liveIv);
        }
        onAppearancePrefsChanged();
    }

    /** Hides (alpha 0) or restores the secondary hint TextViews of one stock/Liquid soft key. */
    private static void applyHintLabelsOnSoftKey(View skv, boolean hide) {
        if (!(skv instanceof ViewGroup)) return;
        if (!hide && skv.getTag(TAG_HINT_LABEL_HIDDEN) == null) return;
        if (hide) {
            String kind = BramsPrefs.classifyKeyKind(skv);
            if ("space".equals(kind)) return;
            if (BramsPrefs.inHeader(skv) || BramsPrefs.isCandidate(skv)
                    || BramsPrefs.inPopupOrFloating(skv) || isInsideUtilityPanelAncestors(skv)) {
                return;
            }
        }
        TextView mainTv = BramsPrefs.findMainText(skv);
        boolean any = applyHintChildrenRecursive((ViewGroup) skv, mainTv, hide, 0);
        skv.setTag(TAG_HINT_LABEL_HIDDEN, hide && any ? Boolean.TRUE : null);
    }

    private static boolean applyHintChildrenRecursive(ViewGroup vg, TextView mainTv, boolean hide, int depth) {
        if (vg == null || depth > 6) return false;
        boolean any = false;
        for (int i = 0, n = vg.getChildCount(); i < n; i++) {
            View c = vg.getChildAt(i);
            if (c == null) continue;
            if (c instanceof TextView) {
                if (c == mainTv) continue;
                if (hide) {
                    CharSequence cs = ((TextView) c).getText();
                    if (cs == null || cs.toString().trim().isEmpty()) continue;
                    c.setTag(TAG_HINT_LABEL_HIDDEN, Boolean.TRUE);
                    if (c.getAlpha() != 0f) c.setAlpha(0f);
                    any = true;
                } else if (c.getTag(TAG_HINT_LABEL_HIDDEN) != null) {
                    c.setTag(TAG_HINT_LABEL_HIDDEN, null);
                    if (c.getTag(TAG_BLANK_HIDDEN_CHILD) == null && c.getAlpha() == 0f) c.setAlpha(1f);
                }
            } else if (c instanceof ViewGroup) {
                any |= applyHintChildrenRecursive((ViewGroup) c, mainTv, hide, depth + 1);
            }
        }
        return any;
    }

    private static void syncHintLabelsInBodyTree(ViewGroup vg, boolean hide, int depth) {
        if (vg == null || depth > 11) return;
        for (int i = 0, n = vg.getChildCount(); i < n; i++) {
            View c = vg.getChildAt(i);
            if (c == null) continue;
            if (BramsPrefs.isSoftKeyView(c)) {
                applyHintLabelsOnSoftKey(c, hide);
            } else if (c instanceof ViewGroup) {
                syncHintLabelsInBodyTree((ViewGroup) c, hide, depth + 1);
            }
        }
    }

    public static void setBlankKeys(Context ctx, boolean enabled) {
        ensurePrefs(ctx);
        sBlankKeys = enabled;
        sBlankKeysEpoch++;
        sCachedSyncGen = -1;
        SharedPreferences sp = BramsPrefs.get(ctx);
        if (sp != null) {
            sp.edit().putBoolean(PREF_BLANK_KEYS, enabled).apply();
        }
        View liveIv = sActiveInputViewRef != null ? sActiveInputViewRef.get() : BramsHook.getLastInputView();
        if (liveIv != null && !shouldRunBramsRenderer(sAppearanceEngine)) {
            syncBlankKeysOnInputViewIfNeeded(liveIv);
        }
        onAppearancePrefsChanged();
    }

    /**
     * Converts any Brams P1.y0 key definition into a 100% blank keycap (hiding letters, hints,
     * functional icons, and spacebar label) while preserving its exact 3D body color tier (z0.h / z0.i / z0.j).
     */
    public static y0 toBlankBramsKeyDef(y0 orig) {
        if (orig == null) return null;
        boolean isAccent = (orig.j == com.brams.orig.P1.z0.j) || (orig.a == x0.k);
        if (isAccent) {
            return new y0(x0.h, "", orig.c, Collections.emptyList(), null, true, null, null, 0);
        }
        boolean isAlphaOrSpace = (orig.a == x0.h) || (orig.a == x0.l);
        x0 blankAct = isAlphaOrSpace ? x0.h : x0.m;
        return new y0(blankAct, "", orig.c, Collections.emptyList(), null, false, null, null, 0);
    }

    public static boolean shouldBlankSoftKeyContent(
            boolean isSoftKey, boolean inHeader, boolean isCandidate, boolean inPopup, boolean isUtilityPanel) {
        return isSoftKey && !inHeader && !isCandidate && !inPopup && !isUtilityPanel;
    }

    private static boolean isInsideUtilityPanelAncestors(View v) {
        if (v == null) return false;
        android.view.ViewParent cur = v.getParent();
        int guard = 0;
        while (cur instanceof View && guard++ < 16) {
            View pv = (View) cur;
            int id = pv.getId();
            if (id == ID_BODY_HOLDER || pv.getClass().getName().endsWith(".InputView")) {
                break;
            }
            String cls = pv.getClass().getName();
            if (cls.endsWith("RecyclerView")
                    || cls.contains("ViewPager")
                    || cls.contains("EmojiPicker")
                    || cls.contains("Clipboard")) {
                return true;
            }
            cur = pv.getParent();
        }
        return false;
    }

    private static boolean isLiquidCleanSpaceActive(Context ctx) {
        if (ctx == null || !isLiquidEngine(ctx)) return false;
        try {
            return com.liquidglass.kb.Prefs.b(ctx, com.liquidglass.kb.Prefs.HIDE_SPACE_LABEL);
        } catch (Throwable ignore) {
            return false;
        }
    }

    private static void applyBlankChildrenRecursive(
            ViewGroup vg, boolean blank, boolean preserveSpaceHidden, int depth) {
        if (vg == null || depth > 6) return;
        for (int i = 0, n = vg.getChildCount(); i < n; i++) {
            View c = vg.getChildAt(i);
            if (c == null) continue;
            if ((c instanceof TextView) || (c instanceof ImageView)) {
                if (blank) {
                    c.setTag(TAG_BLANK_HIDDEN_CHILD, Boolean.TRUE);
                    if (c.getAlpha() != 0f) {
                        c.setAlpha(0f);
                    }
                } else if (c.getTag(TAG_BLANK_HIDDEN_CHILD) != null) {
                    c.setTag(TAG_BLANK_HIDDEN_CHILD, null);
                    if (preserveSpaceHidden && (c instanceof TextView)) {
                        if (c.getAlpha() != 0f) c.setAlpha(0f);
                    } else if (c.getAlpha() == 0f) {
                        c.setAlpha(1f);
                    }
                }
            } else if (c instanceof ViewGroup) {
                applyBlankChildrenRecursive((ViewGroup) c, blank, preserveSpaceHidden, depth + 1);
            }
        }
    }

    public static void syncBlankStateOnBoundSoftKey(View skv) {
        if (!(skv instanceof ViewGroup)) return;
        Context ctx = skv.getContext();
        ensurePrefs(ctx);
        if (shouldRunBramsRenderer(sAppearanceEngine) || shouldRunMineRenderer(sAppearanceEngine)) {
            return;
        }
        if (!sHintLabels || skv.getTag(TAG_HINT_LABEL_HIDDEN) != null) {
            applyHintLabelsOnSoftKey(skv, !sHintLabels && !sBlankKeys);
        }
        if (!sBlankKeys && skv.getTag(TAG_BLANK_MUTATED) == null) {
            return;
        }
        boolean eligible = shouldBlankSoftKeyContent(
                BramsPrefs.isSoftKeyView(skv),
                BramsPrefs.inHeader(skv),
                BramsPrefs.isCandidate(skv),
                BramsPrefs.inPopupOrFloating(skv),
                isInsideUtilityPanelAncestors(skv));
        boolean wantBlank = sBlankKeys && eligible;
        if (wantBlank) {
            skv.setTag(TAG_BLANK_MUTATED, Boolean.TRUE);
            applyBlankChildrenRecursive((ViewGroup) skv, true, false, 0);
        } else if (skv.getTag(TAG_BLANK_MUTATED) != null) {
            skv.setTag(TAG_BLANK_MUTATED, null);
            boolean keepSpace = isLiquidCleanSpaceActive(ctx) && "space".equals(BramsPrefs.classifyKeyKind(skv));
            applyBlankChildrenRecursive((ViewGroup) skv, false, keepSpace, 0);
        }
    }

    private static void syncBlankInBodyTree(
            ViewGroup vg, boolean wantBlank, boolean liquidCleanSpace, int depth) {
        if (vg == null || depth > 11) return;
        for (int i = 0, n = vg.getChildCount(); i < n; i++) {
            View c = vg.getChildAt(i);
            if (c == null) continue;
            if (BramsPrefs.isSoftKeyView(c)) {
                if (c instanceof ViewGroup) {
                    if (wantBlank) {
                        c.setTag(TAG_BLANK_MUTATED, Boolean.TRUE);
                        applyBlankChildrenRecursive((ViewGroup) c, true, false, 0);
                    } else if (c.getTag(TAG_BLANK_MUTATED) != null) {
                        c.setTag(TAG_BLANK_MUTATED, null);
                        boolean keepSpace = liquidCleanSpace && "space".equals(BramsPrefs.classifyKeyKind(c));
                        applyBlankChildrenRecursive((ViewGroup) c, false, keepSpace, 0);
                    }
                }
            } else if (c instanceof ViewGroup) {
                syncBlankInBodyTree((ViewGroup) c, wantBlank, liquidCleanSpace, depth + 1);
            }
        }
    }

    /**
     * Synchronizes Universal Blank Keys ("Phím trống") on InputView in Liquid and Stock Gboard modes.
     * O(1) when disabled and already clean; enforces 0-flash blanking across active keyboard bodies when enabled.
     */
    public static void syncBlankKeysOnInputViewIfNeeded(View inputView) {
        if (!(inputView instanceof ViewGroup)) return;
        Context ctx = inputView.getContext();
        ensurePrefs(ctx);
        if (shouldRunBramsRenderer(sAppearanceEngine) || shouldRunMineRenderer(sAppearanceEngine)) {
            return;
        }
        boolean want = sBlankKeys;
        int epoch = sBlankKeysEpoch * 4099 + sHintLabelsEpoch;
        {
            Object hApplied = inputView.getTag(TAG_HINT_LABEL_HIDDEN);
            boolean hideHints = !sHintLabels && !want;
            if (hideHints || !(hApplied instanceof Integer) || ((Integer) hApplied).intValue() != sHintLabelsEpoch) {
                View hb = inputView.findViewById(ID_BODY_HOLDER);
                if (hb instanceof ViewGroup) {
                    syncHintLabelsInBodyTree((ViewGroup) hb, hideHints, 0);
                }
                inputView.setTag(TAG_HINT_LABEL_HIDDEN, Integer.valueOf(sHintLabelsEpoch));
            }
        }
        if (!want) {
            Object applied = inputView.getTag(TAG_BLANK_APPLIED_STATE);
            if (applied instanceof Integer && ((Integer) applied).intValue() == epoch) {
                return;
            }
            View body = inputView.findViewById(ID_BODY_HOLDER);
            if (body instanceof ViewGroup) {
                syncBlankInBodyTree((ViewGroup) body, false, isLiquidCleanSpaceActive(ctx), 0);
            }
            inputView.setTag(TAG_BLANK_APPLIED_STATE, Integer.valueOf(epoch));
            return;
        }
        inputView.setTag(TAG_BLANK_APPLIED_STATE, Integer.valueOf(-epoch));
        View body = inputView.findViewById(ID_BODY_HOLDER);
        if (!(body instanceof ViewGroup)) return;
        View activeChild = resolveActiveBodyKeyboardView(body);
        View scanRoot = activeChild != null ? activeChild : body;
        boolean isUtility = (scanRoot instanceof ViewGroup) && hasUtilityPanelViews((ViewGroup) scanRoot, 0);
        if (isUtility) {
            syncBlankInBodyTree((ViewGroup) body, false, isLiquidCleanSpaceActive(ctx), 0);
        } else if (scanRoot instanceof ViewGroup) {
            syncBlankInBodyTree((ViewGroup) scanRoot, true, false, 0);
        }
    }
    public static boolean isThemeWave(Context ctx) { ensurePrefs(ctx); return sThemeWave; }
    public static boolean isSystemFont(Context ctx) { ensurePrefs(ctx); return sSystemFont; }

    public static Map<String, String> getCustomKeysMap(Context ctx) {
        ensurePrefs(ctx);
        return sCustomKeysMap;
    }

    public static void setCustomKeysApplied(Context ctx, Map<String, String> map) {
        if (ctx == null) return;
        ensurePrefs(ctx);
        String ser = BramsCustomKeysUi.serializeAppliedMap(map);
        Map<String, String> clean = Collections.unmodifiableMap(BramsCustomKeysUi.parseAppliedMap(ser));
        sCustomKeysMap = clean;
        SharedPreferences sp = BramsPrefs.get(ctx);
        if (sp != null) {
            sp.edit().putString(BramsCustomKeysUi.PREF_CUSTOM_KEYS, ser).apply();
        }
        sGen++;
        BramsCanvasView bv = sLiveCanvas;
        if (bv != null) {
            synchronized (BRAMS_RENDER_LOCK) {
                bv.O1(null, clean, true);
            }
            bv.wakeUp();
        }
    }

    public static boolean isPasswordInputType(int inputType) {
        int cls = inputType & InputType.TYPE_MASK_CLASS;
        int var = inputType & InputType.TYPE_MASK_VARIATION;
        if (cls == InputType.TYPE_CLASS_TEXT) {
            return var == InputType.TYPE_TEXT_VARIATION_PASSWORD
                    || var == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                    || var == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD;
        }
        if (cls == InputType.TYPE_CLASS_NUMBER) {
            return var == InputType.TYPE_NUMBER_VARIATION_PASSWORD;
        }
        return false;
    }

    public static boolean isPasswordEditorInfo(EditorInfo ei) {
        return ei != null && isPasswordInputType(ei.inputType);
    }

    public static void setPasswordField(boolean isPassword) {
        if (sPasswordField == isPassword) return;
        sPasswordField = isPassword;
        BramsCanvasView bv = sLiveCanvas;
        if (bv != null) {
            synchronized (BRAMS_RENDER_LOCK) {
                bv.setPasswordField(isPassword);
            }
        }
    }

    public static boolean shouldUseBrandTypeface(boolean useSystemFont) {
        return !useSystemFont;
    }

    public static String normalizeEngineId(String raw) {
        if (raw == null) return "brams";
        String low = raw.trim().toLowerCase(Locale.ROOT);
        if ("liquid".equals(low)) return "liquid";
        if ("gboard".equals(low)) return "gboard";
        if ("mine".equals(low)) return "mine";
        return "brams";
    }

    public static int engineIndexForId(String engineId) {
        String norm = normalizeEngineId(engineId);
        if ("liquid".equals(norm)) return 1;
        if ("gboard".equals(norm)) return 2;
        if ("mine".equals(norm)) return 3;
        return 0;
    }

    public static boolean shouldRunBramsRenderer(String engineId) {
        return "brams".equals(normalizeEngineId(engineId));
    }

    public static boolean shouldRunLiquidRenderer(String engineId) {
        return "liquid".equals(normalizeEngineId(engineId));
    }

    public static boolean shouldRunGboardStockTheme(String engineId) {
        return "gboard".equals(normalizeEngineId(engineId));
    }

    public static boolean shouldRunMineRenderer(String engineId) {
        return "mine".equals(normalizeEngineId(engineId));
    }

    public static boolean isRgbAllowedForEngine(String engineId) {
        return !shouldRunMineRenderer(engineId);
    }

    /** Result of the last Brams draw pass, free to call on every frame. */
    static boolean isUtilityPanelShowing() {
        return sCachedUtilityPanel;
    }

    public static boolean isActiveBodyUtilityPanel(View inputView) {
        if (!(inputView instanceof ViewGroup)) return false;
        View body = inputView.findViewById(ID_BODY_HOLDER);
        if (!(body instanceof ViewGroup) || body.getVisibility() != View.VISIBLE) return false;
        View activeChild = resolveActiveBodyKeyboardView(body);
        View scanRoot = activeChild != null ? activeChild : body;
        return (scanRoot instanceof ViewGroup) && hasUtilityPanelViews((ViewGroup) scanRoot, 0);
    }

    public static String normalizeGboardThemeMode(String raw) {
        if (raw == null) return "system";
        String low = raw.trim().toLowerCase(Locale.ROOT);
        if ("light".equals(low)) return "light";
        if ("dark".equals(low)) return "dark";
        return "system";
    }

    public static int gboardModeIndexForId(String mode) {
        String norm = normalizeGboardThemeMode(mode);
        if ("light".equals(norm)) return 1;
        if ("dark".equals(norm)) return 2;
        return 0;
    }

    public static boolean resolveGboardStockDark(String gboardMode, boolean systemDark) {
        String norm = normalizeGboardThemeMode(gboardMode);
        if ("light".equals(norm)) return false;
        if ("dark".equals(norm)) return true;
        return systemDark;
    }

    public static String getGboardThemeMode(Context ctx) {
        ensurePrefs(ctx);
        return sGboardThemeMode;
    }

    public static void setGboardThemeMode(Context ctx, String mode) {
        if (ctx == null) return;
        ensurePrefs(ctx);
        String norm = normalizeGboardThemeMode(mode);
        sGboardThemeMode = norm;
        SharedPreferences sp = BramsPrefs.get(ctx);
        if (sp != null) {
            sp.edit().putString(PREF_GBOARD_THEME_MODE, norm).apply();
        }
        sLastKnownThemeSpec = null;
        syncGboardInternalDarkIfNeeded(ctx);
        GBramsEnginePrefs.requestResetInputView();
        View liveIv = sActiveInputViewRef != null ? sActiveInputViewRef.get() : BramsHook.getLastInputView();
        if (liveIv != null) {
            syncStockGboardNavigationBar(liveIv, isActiveBramsDark(ctx));
            liveIv.invalidate();
        }
    }

    public static boolean isGboardDynamicColor(Context ctx) {
        ensurePrefs(ctx);
        return sGboardDynamicColor;
    }

    public static void setGboardDynamicColor(Context ctx, boolean enabled) {
        if (ctx == null) return;
        ensurePrefs(ctx);
        sGboardDynamicColor = enabled;
        SharedPreferences sp = BramsPrefs.get(ctx);
        if (sp != null) {
            sp.edit().putBoolean(PREF_GBOARD_DYNAMIC_COLOR, enabled).apply();
        }
        sLastKnownThemeSpec = null;
        syncGboardInternalDarkIfNeeded(ctx);
        GBramsEnginePrefs.requestResetInputView();
        View liveIv = sActiveInputViewRef != null ? sActiveInputViewRef.get() : BramsHook.getLastInputView();
        if (liveIv != null) {
            liveIv.invalidate();
        }
    }

    public static String getAppearanceEngine(Context ctx) {
        ensurePrefs(ctx);
        return sAppearanceEngine;
    }

    public static boolean isLiquidEngine(Context ctx) {
        ensurePrefs(ctx);
        return shouldRunLiquidRenderer(sAppearanceEngine);
    }

    public static boolean isGboardEngine(Context ctx) {
        ensurePrefs(ctx);
        return shouldRunGboardStockTheme(sAppearanceEngine);
    }

    public static boolean isMineEngine(Context ctx) {
        ensurePrefs(ctx);
        return shouldRunMineRenderer(sAppearanceEngine);
    }

    public static void onMineToneChanged(Context ctx) {
        if (ctx == null) return;
        sLastKnownThemeSpec = null;
        syncGboardInternalDarkIfNeeded(ctx);
        GBramsEnginePrefs.requestResetInputView();
    }

    public static void setLiquidGlassToggleSaved(Context ctx, boolean checked) {
        sLiquidSavedGlassOn = checked;
        if (ctx == null) return;
        SharedPreferences sp = BramsPrefs.get(ctx);
        if (sp != null) sp.edit().putBoolean(PREF_LIQUID_SAVED_GLASS_ON, checked).apply();
    }

    public static void setAppearanceEngine(Context ctx, String engineId) {
        if (ctx == null) return;
        ensurePrefs(ctx);
        String norm = normalizeEngineId(engineId);
        sAppearanceEngine = norm;
        sEngineSwitchEpoch++;
        SharedPreferences sp = BramsPrefs.get(ctx);
        if (sp != null) {
            sp.edit().putString(PREF_APPEARANCE_ENGINE, norm).apply();
        }
        View liveIv = sActiveInputViewRef != null ? sActiveInputViewRef.get() : null;
        boolean liquid = shouldRunLiquidRenderer(norm);
        boolean gboard = shouldRunGboardStockTheme(norm);
        boolean mine = shouldRunMineRenderer(norm);
        sLastKnownThemeSpec = null;
        if (liquid) {
            GBramsMineTheme.restoreTreeFromMine(liveIv);
            if (liveIv != null) {
                GBramsGboardPatchesUi.cleanupKeyEffectsTree(liveIv);
                sLastEngineAppliedOnInputView = "";
                ensureDetachedForLiquid(liveIv);
            } else {
                LiquidBridge.syncMasterEngine(ctx, true, sLiquidSavedGlassOn, null);
            }
        } else if (gboard) {
            GBramsMineTheme.restoreTreeFromMine(liveIv);
            LiquidBridge.syncMasterEngine(ctx, false, sLiquidSavedGlassOn, liveIv);
            LiquidBridge.releaseForceNight(ctx);
            sLastAppliedSystemDark = null;
            if (liveIv != null) {
                sLastEngineAppliedOnInputView = "";
                ensureDetachedForStockGboard(liveIv);
            }
        } else if (mine) {
            LiquidBridge.syncMasterEngine(ctx, false, sLiquidSavedGlassOn, liveIv);
            LiquidBridge.releaseForceNight(ctx);
            sLastAppliedSystemDark = null;
            if (liveIv != null) {
                GBramsGboardPatchesUi.cleanupKeyEffectsTree(liveIv);
                sLastEngineAppliedOnInputView = "";
                ensureDetachedForMine(liveIv);
            }
            onAppearancePrefsChanged();
        } else {
            GBramsMineTheme.restoreTreeFromMine(liveIv);
            LiquidBridge.syncMasterEngine(ctx, false, sLiquidSavedGlassOn, liveIv);
            sLastAppliedSystemDark = null;
            if (liveIv != null) {
                GBramsGboardPatchesUi.cleanupKeyEffectsTree(liveIv);
                sLastEngineAppliedOnInputView = "";
                ensureDetachedFromLiquid(liveIv);
            }
            onAppearancePrefsChanged();
        }
        syncGboardInternalDarkIfNeeded(ctx);
        if (gboard || mine || !"gboard".equals(sLastEngineAppliedOnInputView)) {
            GBramsEnginePrefs.requestResetInputView();
        }
        if (liveIv != null) {
            liveIv.requestLayout();
            liveIv.invalidate();
        }
    }

    public static boolean needsSubtreeLiquidRestore(int childCleanedEpoch, int currentEngineEpoch, boolean hasBramsMutatedTag) {
        return hasBramsMutatedTag;
    }

    public static void registerInputView(final View inputView) {
        if (inputView == null) return;
        sActiveInputViewRef = new WeakReference<View>(inputView);
        if (inputView.getTag(TAG_WIN_VIS_HOOK) != null) return;
        inputView.setTag(TAG_WIN_VIS_HOOK, Boolean.TRUE);

        final ViewTreeObserver.OnWindowVisibilityChangeListener visListener =
                new ViewTreeObserver.OnWindowVisibilityChangeListener() {
                    @Override
                    public void onWindowVisibilityChanged(int visibility) {
                        if (visibility == View.VISIBLE) {
                            try {
                                if (isLiquidEngine(inputView.getContext())) {
                                    ensureDetachedForLiquid(inputView);
                                } else if (isGboardEngine(inputView.getContext())) {
                                    ensureDetachedForStockGboard(inputView);
                                } else if (isMineEngine(inputView.getContext())) {
                                    ensureDetachedForMine(inputView);
                                } else {
                                    ensureDetachedFromLiquid(inputView);
                                }
                            } catch (Throwable ignore) {}
                        }
                    }
                };
        // Runs before the view's own background is drawn, so a leftover glass panel never reaches the screen.
        final ViewTreeObserver.OnPreDrawListener preDrawListener = new ViewTreeObserver.OnPreDrawListener() {
            @Override
            public boolean onPreDraw() {
                try {
                    removeLeftoverLiquidPanel(inputView);
                } catch (Throwable ignore) {}
                return true;
            }
        };
        View.OnAttachStateChangeListener attachHook = new View.OnAttachStateChangeListener() {
            private ViewTreeObserver vto;

            @Override
            public void onViewAttachedToWindow(View v) {
                try {
                    vto = v.getViewTreeObserver();
                    if (vto != null && vto.isAlive()) {
                        vto.addOnWindowVisibilityChangeListener(visListener);
                        vto.addOnPreDrawListener(preDrawListener);
                    }
                    if (v.getWindowVisibility() == View.VISIBLE && isLiquidEngine(v.getContext())) {
                        ensureDetachedForLiquid(v);
                    } else if (v.getWindowVisibility() == View.VISIBLE && isGboardEngine(v.getContext())) {
                        ensureDetachedForStockGboard(v);
                    } else if (v.getWindowVisibility() == View.VISIBLE && isMineEngine(v.getContext())) {
                        ensureDetachedForMine(v);
                    }
                } catch (Throwable ignore) {}
            }

            @Override
            public void onViewDetachedFromWindow(View v) {
                try {
                    if (vto != null && vto.isAlive()) {
                        vto.removeOnWindowVisibilityChangeListener(visListener);
                        vto.removeOnPreDrawListener(preDrawListener);
                    }
                } catch (Throwable ignore) {}
                vto = null;
            }
        };
        inputView.addOnAttachStateChangeListener(attachHook);
        if (inputView.isAttachedToWindow()) {
            attachHook.onViewAttachedToWindow(inputView);
        }
    }

    /**
     * Restores clean stock Gboard SoftKeyView state on Brams -> Liquid switch AND whenever Gboard mounts
     * any previously cached off-tree SoftKeyboardView into bodyHolder / headerHolder!
     */
    public static void ensureDetachedForLiquid(View inputView) {
        if (inputView == null) return;
        registerInputView(inputView);
        boolean firstSwitch = !"liquid".equals(sLastEngineAppliedOnInputView);
        if (firstSwitch) {
            sLastEngineAppliedOnInputView = "liquid";
            sLastNavColor = 0;
            onKeyTouchCancelAll(null);
            if (sLiveCanvas != null) {
                sLiveCanvas.pauseAndReleaseTransient();
            }
            if (inputView.getBackground() == null) {
                inputView.setWillNotDraw(true);
            }
            if (inputView instanceof ViewGroup) {
                GBramsMineTheme.restoreTreeFromMine(inputView);
                restoreTreeFromBrams((ViewGroup) inputView, 0);
            }
            LiquidBridge.syncMasterEngine(inputView.getContext(), true, sLiquidSavedGlassOn, inputView);
        }
        if (sEverRenderedBrams) {
            cleanHolderChildrenForLiquid(inputView, inputView.findViewById(ID_BODY_HOLDER));
            cleanHolderChildrenForLiquid(inputView, inputView.findViewById(ID_HEADER_HOLDER));
            cleanHolderChildrenForLiquid(inputView, inputView.findViewById(ID_TOP_HEADER_HOLDER));
        }
        LiquidBridge.ensureAttachedAndRevealed(inputView, sLiquidSavedGlassOn);
    }

    private static boolean hasBramsMutatedInSubtree(View v, int depth) {
        if (v == null || depth > 5) return false;
        if (v.getTag(TAG_BRAMS_MUTATED) != null) return true;
        if (v instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) v;
            for (int i = 0, n = vg.getChildCount(); i < n; i++) {
                if (hasBramsMutatedInSubtree(vg.getChildAt(i), depth + 1)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static void markDirectChildrenMutated(View holder) {
        if (!(holder instanceof ViewGroup)) return;
        ViewGroup hg = (ViewGroup) holder;
        for (int i = 0, n = hg.getChildCount(); i < n; i++) {
            View ch = hg.getChildAt(i);
            if (ch != null) {
                ch.setTag(TAG_BRAMS_MUTATED, Boolean.TRUE);
            }
        }
    }

    private static void cleanHolderChildrenForLiquid(View inputView, View holder) {
        if (!(holder instanceof ViewGroup)) return;
        ViewGroup hg = (ViewGroup) holder;
        int epoch = sEngineSwitchEpoch;
        for (int i = 0, n = hg.getChildCount(); i < n; i++) {
            View ch = hg.getChildAt(i);
            if (ch == null) continue;
            Object epObj = ch.getTag(TAG_LIQUID_CLEANED_EPOCH);
            int childEpoch = (epObj instanceof Integer) ? ((Integer) epObj).intValue() : 0;
            if (childEpoch == epoch && ch.getTag(TAG_BRAMS_MUTATED) == null) {
                continue;
            }
            boolean mutated = hasBramsMutatedInSubtree(ch, 0);
            ch.setTag(TAG_LIQUID_CLEANED_EPOCH, Integer.valueOf(epoch));
            if (needsSubtreeLiquidRestore(childEpoch, epoch, mutated)) {
                if (ch instanceof ViewGroup) {
                    restoreTreeFromBrams((ViewGroup) ch, 0);
                }
                ch.setTag(TAG_BRAMS_MUTATED, null);
                LiquidBridge.restyleSubtree(inputView, ch);
            }
        }
    }

    public static boolean restoreViewIfBramsMutated(View v) {
        if (v == null || v.getTag(TAG_BRAMS_MUTATED) == null) return false;
        Drawable bg = v.getBackground();
        if (bg instanceof HeaderPillDrawable
                || bg instanceof PopupCapDrawable
                || bg instanceof HeaderBoxDrawable
                || bg instanceof HeaderBackdropDrawable) {
            Object origBg = v.getTag(TAG_ORIG_BG);
            v.setBackground((origBg instanceof Drawable) ? (Drawable) origBg : null);
            v.setTag(TAG_ORIG_BG, null);
        }
        if (Build.VERSION.SDK_INT >= 23 && v.getTag(TAG_ORIG_FG) != null) {
            Object origFg = v.getTag(TAG_ORIG_FG);
            v.setForeground((origFg instanceof Drawable) ? (Drawable) origFg : null);
            v.setTag(TAG_ORIG_FG, null);
        }
        if (v.getTag(TAG_SUPPRESSED_SIBLING_ALPHA) instanceof Float) {
            v.setAlpha(1.0f);
            v.setTag(TAG_SUPPRESSED_SIBLING_ALPHA, null);
        }
        if (v instanceof ImageView && v.getTag(TAG_ORIG_IMG_ALPHA) instanceof Integer) {
            ((ImageView) v).setImageAlpha(((Integer) v.getTag(TAG_ORIG_IMG_ALPHA)).intValue());
            v.setTag(TAG_ORIG_IMG_ALPHA, null);
        }
        if (v instanceof ViewGroup) {
            restoreTreeFromBrams((ViewGroup) v, 0);
        }
        v.setTag(TAG_BRAMS_MUTATED, null);
        return true;
    }

    /** Strips any residual LiquidGlass drawables once when switching from Liquid -> Brams. */
    public static void ensureDetachedFromLiquid(View inputView) {
        if (inputView == null) return;
        registerInputView(inputView);
        if ("brams".equals(sLastEngineAppliedOnInputView)) return;
        sLastEngineAppliedOnInputView = "brams";

        if (inputView instanceof ViewGroup) {
            GBramsMineTheme.restoreTreeFromMine(inputView);
            stripLiquidDrawablesInTree((ViewGroup) inputView, 0);
            View body = inputView.findViewById(ID_BODY_HOLDER);
            if (body instanceof ViewGroup) {
                syncBlankInBodyTree((ViewGroup) body, false, false, 0);
                syncKeyFontScaleInTree((ViewGroup) body, 100, 0);
            }
        }
        sGen++;
    }

    /**
     * Restores 100% pure stock Gboard view tree & navigation bar when switching from Brams or Liquid -> Gboard.
     * Strictly disables both Brams P1.a1 and LiquidGlass/RGB overlays.
     */
    public static void ensureDetachedForStockGboard(View inputView) {
        if (inputView == null) return;
        registerInputView(inputView);
        Context ctx = inputView.getContext();
        boolean firstSwitch = !"gboard".equals(sLastEngineAppliedOnInputView);
        if (firstSwitch) {
            sLastEngineAppliedOnInputView = "gboard";
            sLastNavColor = 0;
            onKeyTouchCancelAll(null);
            if (sLiveCanvas != null) {
                sLiveCanvas.pauseAndReleaseTransient();
            }
            LiquidBridge.syncMasterEngine(ctx, false, sLiquidSavedGlassOn, inputView);
            LiquidBridge.releaseForceNight(ctx);
            LiquidBridge.enforceOpaqueIfReady(inputView, false, false);
            inputView.setWillNotDraw(false);
            if (inputView instanceof ViewGroup) {
                GBramsMineTheme.restoreTreeFromMine(inputView);
                stripLiquidDrawablesInTree((ViewGroup) inputView, 0);
                restoreTreeFromBrams((ViewGroup) inputView, 0);
            }
            View root = inputView.getRootView();
            if (root instanceof ViewGroup && root != inputView) {
                clearBramsNavBarFrame((ViewGroup) root, 0);
            }
        }
        if (sEverRenderedBrams && inputView instanceof ViewGroup) {
            View body = inputView.findViewById(ID_BODY_HOLDER);
            if (body instanceof ViewGroup && hasBramsMutatedInSubtree(body, 0)) {
                restoreTreeFromBrams((ViewGroup) body, 0);
            }
            View hdr = inputView.findViewById(ID_HEADER_HOLDER);
            if (hdr instanceof ViewGroup && hasBramsMutatedInSubtree(hdr, 0)) {
                restoreTreeFromBrams((ViewGroup) hdr, 0);
            }
            View topHdr = inputView.findViewById(ID_TOP_HEADER_HOLDER);
            if (topHdr instanceof ViewGroup && hasBramsMutatedInSubtree(topHdr, 0)) {
                restoreTreeFromBrams((ViewGroup) topHdr, 0);
            }
        }
        syncStockGboardNavigationBar(inputView, isActiveBramsDark(ctx));
    }

    public static void ensureDetachedForMine(View inputView) {
        if (inputView == null) return;
        registerInputView(inputView);
        Context ctx = inputView.getContext();
        boolean firstSwitch = !"mine".equals(sLastEngineAppliedOnInputView);
        if (firstSwitch) {
            sLastEngineAppliedOnInputView = "mine";
            sLastNavColor = 0;
            onKeyTouchCancelAll(null);
            if (sLiveCanvas != null) {
                sLiveCanvas.pauseAndReleaseTransient();
            }
            LiquidBridge.syncMasterEngine(ctx, false, sLiquidSavedGlassOn, inputView);
            LiquidBridge.releaseForceNight(ctx);
            LiquidBridge.enforceOpaqueIfReady(inputView, false, false);
            inputView.setWillNotDraw(false);
            if (inputView instanceof ViewGroup) {
                stripLiquidDrawablesInTree((ViewGroup) inputView, 0);
                restoreTreeFromBrams((ViewGroup) inputView, 0);
            }
            View root = inputView.getRootView();
            if (root instanceof ViewGroup && root != inputView) {
                clearBramsNavBarFrame((ViewGroup) root, 0);
            }
        }
        if (sEverRenderedBrams && inputView instanceof ViewGroup) {
            View body = inputView.findViewById(ID_BODY_HOLDER);
            if (body instanceof ViewGroup && hasBramsMutatedInSubtree(body, 0)) {
                restoreTreeFromBrams((ViewGroup) body, 0);
            }
            View hdr = inputView.findViewById(ID_HEADER_HOLDER);
            if (hdr instanceof ViewGroup && hasBramsMutatedInSubtree(hdr, 0)) {
                restoreTreeFromBrams((ViewGroup) hdr, 0);
            }
            View topHdr = inputView.findViewById(ID_TOP_HEADER_HOLDER);
            if (topHdr instanceof ViewGroup && hasBramsMutatedInSubtree(topHdr, 0)) {
                restoreTreeFromBrams((ViewGroup) topHdr, 0);
            }
        }
    }

    private static void clearBramsNavBarFrame(ViewGroup vg, int depth) {
        if (depth > 5) return;
        for (int i = 0, n = vg.getChildCount(); i < n; i++) {
            View c = vg.getChildAt(i);
            if (c == null) continue;
            String cls = c.getClass().getName();
            if (cls.endsWith("NavigationBarFrame")) {
                if (c.getTag(TAG_APPLIED_BG_COL) != null && c.getBackground() instanceof ColorDrawable) {
                    c.setBackground(null);
                    c.setTag(TAG_APPLIED_BG_COL, null);
                }
                return;
            }
            if (c instanceof ViewGroup && !cls.endsWith(".InputView")) {
                clearBramsNavBarFrame((ViewGroup) c, depth + 1);
            }
        }
    }

    private static void syncStockGboardNavigationBar(View inputView, boolean dark) {
        try {
            int navCol = dark ? 0xFF1B1B1F : 0xFFECEEF4;
            Window win = BramsPrefs.findImeWindow(inputView);
            if (win != null) {
                View root = inputView.getRootView();
                View prevRoot = sLastNavRootRef != null ? sLastNavRootRef.get() : null;
                boolean winMismatch = (Build.VERSION.SDK_INT >= 21) && (win.getNavigationBarColor() != navCol);
                if (navCol == sLastNavColor && root == prevRoot && !winMismatch) return;
                win.setNavigationBarColor(navCol);
                if (Build.VERSION.SDK_INT >= 29) {
                    win.setNavigationBarContrastEnforced(false);
                }
                if (Build.VERSION.SDK_INT >= 28) {
                    win.setNavigationBarDividerColor(0);
                }
                View decor = win.getDecorView();
                if (decor != null && Build.VERSION.SDK_INT >= 26) {
                    int vis = decor.getSystemUiVisibility();
                    if (!dark) {
                        vis |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
                    } else {
                        vis &= ~View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
                    }
                    decor.setSystemUiVisibility(vis);
                }
                sLastNavColor = navCol;
                sLastNavRootRef = root != null ? new WeakReference<View>(root) : null;
            }
        } catch (Throwable ignore) {}
    }

    private static void restoreTreeFromBrams(ViewGroup vg, int depth) {
        if (depth > 12) return;
        vg.setTag(TAG_BRAMS_MUTATED, null);
        for (int i = 0, n = vg.getChildCount(); i < n; i++) {
            View c = vg.getChildAt(i);
            if (c == null) continue;
            c.setTag(TAG_BRAMS_MUTATED, null);
            Drawable bg = c.getBackground();
            if (bg instanceof HeaderPillDrawable
                    || bg instanceof PopupCapDrawable
                    || bg instanceof HeaderBoxDrawable
                    || bg instanceof HeaderBackdropDrawable) {
                Object origBg = c.getTag(TAG_ORIG_BG);
                c.setBackground((origBg instanceof Drawable) ? (Drawable) origBg : null);
                c.setTag(TAG_ORIG_BG, null);
            } else if (c.getTag(TAG_APPLIED_BG_COL) != null && bg instanceof ColorDrawable) {
                c.setBackground(null);
                c.setTag(TAG_APPLIED_BG_COL, null);
            }
            if (Build.VERSION.SDK_INT >= 23 && c.getTag(TAG_ORIG_FG) != null) {
                Object origFg = c.getTag(TAG_ORIG_FG);
                c.setForeground((origFg instanceof Drawable) ? (Drawable) origFg : null);
                c.setTag(TAG_ORIG_FG, null);
            }
            if (c.getTag(TAG_SUPPRESSED_SIBLING_ALPHA) instanceof Float) {
                c.setAlpha(1.0f);
                c.setTag(TAG_SUPPRESSED_SIBLING_ALPHA, null);
            }
            if (c instanceof ViewGroup && BramsPrefs.isSoftKeyView(c)) {
                restoreSoftKeyInnerAlpha((ViewGroup) c);
            }
            if (c instanceof ImageView) {
                if (c.getAlpha() == 0f) c.setAlpha(1f);
                if (c.getTranslationX() != 0f) c.setTranslationX(0f);
                if (c.getTranslationY() != 0f) c.setTranslationY(0f);
                if (c.getTag(TAG_ORIG_IMG_ALPHA) instanceof Integer) {
                    ((ImageView) c).setImageAlpha(((Integer) c.getTag(TAG_ORIG_IMG_ALPHA)).intValue());
                    c.setTag(TAG_ORIG_IMG_ALPHA, null);
                }
                if (c.getTag(TAG_APPLIED_ICON_TINT) != null) {
                    ((ImageView) c).setColorFilter(null);
                    c.setTag(TAG_APPLIED_ICON_TINT, null);
                }
            } else if (c instanceof TextView) {
                if (c.getAlpha() == 0f) c.setAlpha(1f);
                if (c.getTag(TAG_APPLIED_TXT_COL) != null) {
                    Object origCsl = c.getTag(TAG_ORIG_CSL);
                    if (origCsl instanceof ColorStateList) {
                        ((TextView) c).setTextColor((ColorStateList) origCsl);
                    }
                    c.setTag(TAG_APPLIED_TXT_COL, null);
                }
                c.setTag(TAG_APPLIED_HINT_COL, null);
            }
            if (c instanceof ViewGroup) {
                restoreTreeFromBrams((ViewGroup) c, depth + 1);
            }
        }
    }

    /**
     * Liquid's glass panel is the InputView's background. Off Honor devices Liquid never takes it off itself, and
     * the engine switch only cleans the view that is live at that moment, so it could stay behind another engine's
     * shorter keyboard (number pad) as a dark band along the top.
     */
    private static void removeLeftoverLiquidPanel(View inputView) {
        if (!shouldRemoveLiquidPanel(
                isLiquidEngine(inputView.getContext()), LiquidBridge.isLiquidOwnedDrawable(inputView.getBackground()))) {
            return;
        }
        if (inputView instanceof ViewGroup) stripLiquidDrawablesInTree((ViewGroup) inputView, 0);
        inputView.setWillNotDraw(false);
        sCachedSyncGen = -1;
    }

    public static boolean shouldRemoveLiquidPanel(boolean liquidEngine, boolean liquidOwnedBackground) {
        return !liquidEngine && liquidOwnedBackground;
    }

    private static void stripLiquidDrawablesInTree(ViewGroup vg, int depth) {
        if (depth > 12) return;
        if (LiquidBridge.isLiquidOwnedDrawable(vg.getBackground())) {
            vg.setBackground(null);
        }
        for (int i = 0, n = vg.getChildCount(); i < n; i++) {
            View c = vg.getChildAt(i);
            if (c == null) continue;
            if (LiquidBridge.isLiquidOwnedDrawable(c.getBackground())) {
                c.setBackground(null);
            }
            if (c instanceof ViewGroup) {
                stripLiquidDrawablesInTree((ViewGroup) c, depth + 1);
            }
        }
    }

    public static void setSystemFont(Context ctx, boolean useSysFont) {
        if (ctx == null) return;
        sSystemFont = useSysFont;
        SharedPreferences sp = BramsPrefs.get(ctx);
        if (sp != null) sp.edit().putBoolean(PREF_SYSTEM_FONT, useSysFont).apply();
        onAppearancePrefsChanged();
        if (shouldRunLiquidRenderer(sAppearanceEngine)) {
            View liveIv = sActiveInputViewRef != null ? sActiveInputViewRef.get() : BramsHook.getLastInputView();
            if (liveIv != null) {
                LiquidBridge.restyleSubtree(liveIv, liveIv);
            }
        }
    }

    private static java.lang.reflect.Field findFieldInHierarchy(Class<?> cls, String name) {
        Class<?> cur = cls;
        while (cur != null && cur != Object.class) {
            try {
                java.lang.reflect.Field f = cur.getDeclaredField(name);
                f.setAccessible(true);
                return f;
            } catch (NoSuchFieldException ignore) {
                cur = cur.getSuperclass();
            }
        }
        return null;
    }

    /**
     * Reflectively updates P1.a1's final Typeface fields (e3=400, f3=500, g3=600) and Paint i3
     * without emitting direct iput-object instructions against final fields in classes10.dex.
     */
    public static void applyTypefacesReflective(Object holder, Typeface regTf, Typeface medTf, Typeface semiTf) {
        if (holder == null || regTf == null) return;
        Typeface effMed = medTf != null ? medTf : regTf;
        Typeface effSemi = semiTf != null ? semiTf : effMed;
        try {
            Class<?> cls = holder.getClass();
            java.lang.reflect.Field fe = findFieldInHierarchy(cls, "e3");
            java.lang.reflect.Field ff = findFieldInHierarchy(cls, "f3");
            java.lang.reflect.Field fg = findFieldInHierarchy(cls, "g3");
            java.lang.reflect.Field fi = findFieldInHierarchy(cls, "i3");
            if (fe != null && fe.get(holder) != regTf) fe.set(holder, regTf);
            if (ff != null && ff.get(holder) != effMed) ff.set(holder, effMed);
            if (fg != null && fg.get(holder) != effSemi) fg.set(holder, effSemi);
            if (fi != null) {
                Object pObj = fi.get(holder);
                if (pObj instanceof Paint) {
                    Paint p = (Paint) pObj;
                    if (p.getTypeface() != regTf) {
                        p.setTypeface(regTf);
                    }
                }
            }
        } catch (Throwable ignore) {}
    }

    /** Corner hint text size on Brams caps: same small size as the Liquid and Gboard themes, smaller on short caps. */
    public static float resolveHintTextSizePx(float requestedPx, float dp) {
        return Math.min(requestedPx * 0.92f, HINT_MAX_DP * dp);
    }

    private static final float HINT_MAX_DP = 9f;

    /** Replaces the renderer's hint paint: it sizes hints at 21% of the cap height with no upper limit. */
    private static final class HintPaint extends Paint {
        private final float dp;

        HintPaint(Paint src, float dp) {
            super(src);
            this.dp = dp;
        }

        @Override
        public void setTextSize(float px) {
            super.setTextSize(resolveHintTextSizePx(px, dp));
        }
    }

    private static void installHintPaint(a1 view) {
        try {
            java.lang.reflect.Field fi = findFieldInHierarchy(view.getClass(), "i3");
            Object cur = fi != null ? fi.get(view) : null;
            if (cur instanceof Paint && !(cur instanceof HintPaint)) {
                fi.set(view, new HintPaint((Paint) cur, view.getResources().getDisplayMetrics().density));
            }
        } catch (Throwable ignore) {}
    }

    public static boolean verifyReflectiveTypefaces(Object holder, Typeface regTf, Typeface medTf, Typeface semiTf) {
        if (holder == null) return false;
        try {
            Class<?> cls = holder.getClass();
            java.lang.reflect.Field fe = findFieldInHierarchy(cls, "e3");
            java.lang.reflect.Field ff = findFieldInHierarchy(cls, "f3");
            java.lang.reflect.Field fg = findFieldInHierarchy(cls, "g3");
            java.lang.reflect.Field fi = findFieldInHierarchy(cls, "i3");
            if (fe == null || ff == null || fg == null || fi == null) return false;
            Paint p = (Paint) fi.get(holder);
            return fe.get(holder) == regTf
                    && ff.get(holder) == medTf
                    && fg.get(holder) == semiTf
                    && p != null
                    && p.getTypeface() == regTf;
        } catch (Throwable t) {
            return false;
        }
    }

    public static void syncBramsTypefaces(Context ctx, a1 view, boolean useSystemFont) {
        if (view == null) return;
        boolean useSys = !shouldUseBrandTypeface(useSystemFont);
        Typeface regTf = BramsResContext.resolveKeyboardTypeface(ctx, useSys, 400);
        Typeface medTf = BramsResContext.resolveKeyboardTypeface(ctx, useSys, 500);
        Typeface semiTf = BramsResContext.resolveKeyboardTypeface(ctx, useSys, 600);
        if (regTf != null) {
            view.setBrandTypeface(regTf);
            applyTypefacesReflective(view, regTf, medTf, semiTf);
        }
        installHintPaint(view);
    }

    public static String effectiveKeycapIdForTheme(String themeId, String userShapeId) {
        if ("unibody".equals(themeId)) {
            return "chiclet";
        }
        return userShapeId != null ? userShapeId : "braun";
    }

    public static int gboardBareThemeResForDark(boolean dark) {
        return dark ? GBOARD_THEME_DARK_RES : GBOARD_THEME_LIGHT_RES;
    }

    public static int gboardThemeResForStock(boolean dark, int sdkInt, boolean dynamicColor) {
        if (sdkInt >= 31) {
            if (dynamicColor) {
                return dark ? GBOARD_SILK_DARK_RES : GBOARD_SILK_LIGHT_RES;
            }
            return dark ? GBOARD_M3_DARK_RES : GBOARD_M3_LIGHT_RES;
        }
        return dark ? GBOARD_MAT_DARK_RES : GBOARD_MAT_LIGHT_RES;
    }

    public static int gboardThemeResForEngine(String engineId, boolean dark) {
        String norm = normalizeEngineId(engineId);
        if ("liquid".equals(norm) || "mine".equals(norm)) {
            return dark ? GBOARD_SILK_DARK_RES : GBOARD_SILK_LIGHT_RES;
        }
        if ("gboard".equals(norm)) {
            return gboardThemeResForStock(dark, Build.VERSION.SDK_INT, sGboardDynamicColor);
        }
        return gboardBareThemeResForDark(dark);
    }

    public static void selectTheme(Context ctx, String themeId) {
        if (ctx == null || themeId == null) return;
        int idx = findThemeIndex(themeId);
        if (idx < 0) themeId = "braun";
        ensurePrefs(ctx);
        sThemeId = themeId;
        SharedPreferences sp = BramsPrefs.get(ctx);
        if (sp != null) {
            SharedPreferences.Editor ed = sp.edit().putString(PREF_THEME_ID, themeId);
            // Exact Brams C0252u.q("supimpa") preset: auto-enable "cycle" RGB when switching to supimpa from "off"
            if ("supimpa".equals(themeId) && "off".equals(BramsEffects.getRgbMode(ctx))) {
                ed.putString(BramsEffects.PREF_RGB_MODE, "cycle");
                BramsEffects.reloadPrefs(ctx);
            }
            // Exact Brams C0252u.f3847Q1 preset: "unibody" -> "snip" switch profile
            if ("unibody".equals(themeId)) {
                ed.putString("brams_sound_profile", "snip");
            }
            ed.apply();
            BramsEffects.reloadPrefs(ctx);
        }
        onAppearancePrefsChanged();
        syncGboardInternalDarkIfNeeded(ctx);
    }

    public static void setThemeMode(Context ctx, String mode) {
        if (ctx == null || mode == null) return;
        sThemeMode = mode;
        SharedPreferences sp = BramsPrefs.get(ctx);
        if (sp != null) sp.edit().putString(PREF_THEME_MODE, mode).apply();
        onAppearancePrefsChanged();
        syncGboardInternalDarkIfNeeded(ctx);
    }

    public static void setKeycapId(Context ctx, String shapeId) {
        if (ctx == null || shapeId == null || findShapeIndex(shapeId) < 0) return;
        sKeycapId = shapeId;
        SharedPreferences sp = BramsPrefs.get(ctx);
        if (sp != null) sp.edit().putString(PREF_KEYCAP_ID, shapeId).apply();
        onAppearancePrefsChanged();
    }

    public static String summaryText(Context ctx) {
        ensurePrefs(ctx);
        int ti = findThemeIndex(sThemeId);
        int si = findShapeIndex(effectiveKeycapIdForTheme(sThemeId, sKeycapId));
        String tn = ti >= 0 ? BramsThemeCatalog.NAMES[ti] : sThemeId;
        String sn = si >= 0 ? BramsThemeCatalog.SHAPE_NAMES[si] : sKeycapId;
        return tn + " · " + sn;
    }

    public static Boolean extractNightFromUiMode(int uiMode) {
        int bits = uiMode & Configuration.UI_MODE_NIGHT_MASK;
        if (bits == Configuration.UI_MODE_NIGHT_YES) return Boolean.TRUE;
        if (bits == Configuration.UI_MODE_NIGHT_NO) return Boolean.FALSE;
        return null;
    }

    public static boolean resolveSystemDarkFromSources(
            int uiModeMgrNight, Boolean lastConfigDark, int liveCtxUiMode, int sysResUiMode) {
        if (uiModeMgrNight == UiModeManager.MODE_NIGHT_YES) return true;
        if (uiModeMgrNight == UiModeManager.MODE_NIGHT_NO) return false;
        if (lastConfigDark != null) return lastConfigDark.booleanValue();
        Boolean ctxNight = extractNightFromUiMode(liveCtxUiMode);
        if (ctxNight != null) return ctxNight.booleanValue();
        Boolean sysNight = extractNightFromUiMode(sysResUiMode);
        if (sysNight != null) return sysNight.booleanValue();
        return false;
    }

    public static boolean resolveEffectiveDark(String modeStr, boolean systemDark) {
        int m = modeToInt(modeStr);
        if (m == 1) return false;
        if (m == 2 || m == 3) return true;
        return systemDark;
    }

    public static boolean shouldRefreshForSystemUiMode(
            String engineId, String themeMode, Boolean prevSysDark, boolean newSysDark) {
        String norm = normalizeEngineId(engineId);
        if ("brams".equals(norm)) {
            if (modeToInt(themeMode) != 0) return false;
            return prevSysDark == null || prevSysDark.booleanValue() != newSysDark;
        }
        if ("gboard".equals(norm)) {
            if (!"system".equals(normalizeGboardThemeMode(themeMode))) return false;
            return prevSysDark == null || prevSysDark.booleanValue() != newSysDark;
        }
        return false;
    }

    public static boolean isSystemDarkLive(Context ctx) {
        long now = SystemClock.uptimeMillis();
        Boolean cached = sCachedLiveSysDark;
        if (cached != null && (now - sCachedLiveSysDarkAtMs) < 600L) {
            return cached.booleanValue();
        }
        int umMode = -1;
        int ctxUi = 0;
        int sysUi = 0;
        if (ctx != null) {
            try {
                UiModeManager um = ctx.getSystemService(UiModeManager.class);
                if (um != null) {
                    umMode = um.getNightMode();
                }
            } catch (Throwable ignore) {}
            try {
                Resources r = ctx.getResources();
                if (r != null && r.getConfiguration() != null) {
                    ctxUi = r.getConfiguration().uiMode;
                }
            } catch (Throwable ignore) {}
        }
        try {
            Resources sr = Resources.getSystem();
            if (sr != null && sr.getConfiguration() != null) {
                sysUi = sr.getConfiguration().uiMode;
            }
        } catch (Throwable ignore) {}
        boolean resolved = resolveSystemDarkFromSources(umMode, sLastConfigDark, ctxUi, sysUi);
        sCachedLiveSysDark = Boolean.valueOf(resolved);
        sCachedLiveSysDarkAtMs = now;
        return resolved;
    }

    public static void onSystemConfigChanged(Context ctx, Configuration cfg) {
        sCachedLiveSysDark = null;
        if (ctx == null) return;
        ensurePrefs(ctx);
        if (!shouldRunLiquidRenderer(sAppearanceEngine)) {
            LiquidBridge.releaseForceNight(ctx);
        }
        if (cfg != null) {
            Boolean fromCfg = extractNightFromUiMode(cfg.uiMode);
            if (fromCfg != null) {
                sLastConfigDark = fromCfg;
            }
        }
        BramsResContext.syncConfigurationIfNeeded(ctx, cfg);
        boolean nowSysDark = isSystemDarkLive(ctx);
        String activeMode = shouldRunGboardStockTheme(sAppearanceEngine) ? sGboardThemeMode : sThemeMode;
        if (shouldRefreshForSystemUiMode(sAppearanceEngine, activeMode, sLastAppliedSystemDark, nowSysDark)) {
            sLastAppliedSystemDark = Boolean.valueOf(nowSysDark);
            onAppearancePrefsChanged();
            sLastKnownThemeSpec = null;
            syncGboardInternalDarkIfNeeded(ctx);
            if (shouldRunGboardStockTheme(sAppearanceEngine)) {
                GBramsEnginePrefs.requestResetInputView();
            }
            View liveIv = sActiveInputViewRef != null ? sActiveInputViewRef.get() : null;
            if (liveIv != null) {
                if (shouldRunGboardStockTheme(sAppearanceEngine)) {
                    syncStockGboardNavigationBar(liveIv, nowSysDark);
                }
                liveIv.invalidate();
            }
        }
    }

    /** Pure palette resolver usable both at runtime and in headless JVM verification across all 708 palettes. */
    public static q0 resolvePalettePure(String themeId, String modeStr, boolean sysDark) {
        String tid = (themeId != null && findThemeIndex(themeId) >= 0) ? themeId : "braun";
        int modeInt = modeToInt(modeStr);
        boolean effectiveDark = resolveEffectiveDark(modeStr, sysDark);
        synchronized (BRAMS_RENDER_LOCK) {
            try {
                q0 base = BramsVietThemes.has(tid)
                        ? BramsVietThemes.palette(tid, effectiveDark) : q0.o0.G(tid, effectiveDark);
                return (base != null && modeInt == 3) ? base.p() : base;
            } catch (Throwable t) {
                q0 fb = q0.o0.G("braun", effectiveDark);
                return (fb != null && modeInt == 3) ? fb.p() : fb;
            }
        }
    }

    /** Resolves Brams C0246q0 palette using accurate live system Day/Night state (immune to poisoned appContext). */
    public static q0 resolveBramsPalette(Context context, String themeId, String modeStr) {
        Context app = context != null ? (context.getApplicationContext() != null ? context.getApplicationContext() : context) : q0.Z2;
        if (app != null) {
            BramsResContext.initBramsGlobals(app);
        }
        boolean sysDark = isSystemDarkLive(context != null ? context : app);
        return resolvePalettePure(themeId, modeStr, sysDark);
    }

    /** Fast cached placeholder color lookup for theme cards without Binder IPC churn. */
    public static int resolvePlaceholderBodyColorFast(Context context, String themeId, String modeStr, boolean fallbackDark) {
        if ("amoled".equals(modeStr)) return 0xFF000000;
        boolean effDark = resolveEffectiveDark(modeStr, fallbackDark);
        String cacheKey = (themeId != null ? themeId : "braun") + "|" + (effDark ? "1" : "0");
        Integer cached = sPlaceholderBodyCache.get(cacheKey);
        if (cached != null) return cached.intValue();
        Context app = context != null ? (context.getApplicationContext() != null ? context.getApplicationContext() : context) : q0.Z2;
        if (app != null) {
            BramsResContext.initBramsGlobals(app);
        }
        q0 pal = resolvePalettePure(themeId, effDark ? "dark" : "light", effDark);
        int body = pal != null ? resolveChassisBaseColor(pal, modeStr) : (effDark ? 0xFF2C2C2E : 0xFFE5E5EA);
        if (sPlaceholderBodyCache.size() > 512) {
            sPlaceholderBodyCache.clear();
        }
        sPlaceholderBodyCache.put(cacheKey, Integer.valueOf(body));
        return body;
    }

    /** Pauses offscreen thumbnail rendering during cold-open or UI transitions so 120Hz frames never block on BRAMS_RENDER_LOCK. */
    public static void deferThumbWorker(long durationMs) {
        if (durationMs <= 0L) return;
        long until = SystemClock.uptimeMillis() + durationMs;
        if (until > sThumbDeferUntilUptimeMs) {
            sThumbDeferUntilUptimeMs = until;
        }
    }

    public static boolean isTranslateHeaderRoot(int id, Object tagObj) {
        if (id == ID_TRANSLATE_HEADER_ROOT || id == ID_CLIPBOARD_HEADER_ROOT) {
            return true;
        }
        if (tagObj instanceof CharSequence) {
            String t = tagObj.toString().toLowerCase(Locale.ROOT);
            if (t.contains("keyboard-header-area.panel")) {
                return true;
            }
        }
        return false;
    }

    public static boolean isTranslateEditField(int id, Object tagObj) {
        if (id == ID_TRANSLATE_EDIT_TEXT || id == ID_CLIPBOARD_TRANSLATE_EDIT) {
            return true;
        }
        if (tagObj instanceof CharSequence) {
            String t = tagObj.toString().toLowerCase(Locale.ROOT);
            if (t.contains("translate-query") || t.contains("translate_query")) {
                return true;
            }
        }
        return false;
    }

    public static boolean isTranslateQueryHolderBg(int id, Object tagObj) {
        if (id == ID_TRANSLATE_QUERY_BG) {
            return true;
        }
        if (tagObj instanceof CharSequence) {
            String t = tagObj.toString().toLowerCase(Locale.ROOT);
            if (t.contains("translate.queryholder")) {
                return true;
            }
        }
        return false;
    }

    public static boolean shouldSkipSiblingQueryHolderDraw(
            boolean isQueryHolderBg, boolean hasVisibleStyledEditSibling) {
        return isQueryHolderBg && hasVisibleStyledEditSibling;
    }

    public static boolean isTranslateBoxView(int id, Object tagObj) {
        if (id == ID_TRANSLATE_QUERY_BG || id == ID_TRANSLATE_STATUS_CARD) {
            return true;
        }
        if (tagObj instanceof CharSequence) {
            String t = tagObj.toString().toLowerCase(Locale.ROOT);
            if (t.contains("translate.queryholder")
                    || t.contains("translate-keyboard-network-card")
                    || t.contains("translate_query")) {
                return true;
            }
        }
        return false;
    }

    public static boolean isTranslateLanguagePill(int id, Object tagObj) {
        if (id == ID_TRANSLATE_SRC_LANG || id == ID_TRANSLATE_DST_LANG) {
            return true;
        }
        if (tagObj instanceof CharSequence) {
            String t = tagObj.toString().toLowerCase(Locale.ROOT);
            if (t.contains("translate.language")
                    || t.contains("source_language")
                    || t.contains("target_language")) {
                return true;
            }
        }
        return false;
    }

    private static int blendOpaque(float t, int c1, int c2) {
        float f = t < 0f ? 0f : (t > 1f ? 1f : t);
        int r1 = (c1 >>> 16) & 0xFF, g1 = (c1 >>> 8) & 0xFF, b1 = c1 & 0xFF;
        int r2 = (c2 >>> 16) & 0xFF, g2 = (c2 >>> 8) & 0xFF, b2 = c2 & 0xFF;
        int r = Math.round(r1 + (r2 - r1) * f);
        int g = Math.round(g1 + (g2 - g1) * f);
        int b = Math.round(b1 + (b2 - b1) * f);
        return 0xFF000000 | ((r & 0xFF) << 16) | ((g & 0xFF) << 8) | (b & 0xFF);
    }

    private static int compositeOverOpaque(int baseOpaque, int fgArgb) {
        int base = baseOpaque | 0xFF000000;
        int a = (fgArgb >>> 24) & 0xFF;
        if (a == 0) return base;
        if (a == 0xFF) return fgArgb | 0xFF000000;
        return blendOpaque(a / 255.0f, base, fgArgb);
    }

    public static int resolveChassisBaseColor(q0 pal, String modeStr) {
        if ("amoled".equals(modeStr)) return 0xFF000000;
        if (pal == null) return 0xFF1C1C1E;
        int fallback = pal.a ? 0xFF141417 : 0xFFEAECEF;
        return compositeOverOpaque(fallback, pal.b);
    }

    public static int resolveImeNavigationBarColor(q0 pal, String modeStr) {
        return resolveChassisBaseColor(pal, modeStr);
    }

    public static int resolveHeaderBackdropColor(q0 pal, String modeStr) {
        int base = resolveChassisBaseColor(pal, modeStr);
        if (pal == null || pal.Q == null) return base;
        return compositeOverOpaque(base, pal.Q.intValue());
    }

    public static float relativeLuminance(int color) {
        float r = ((color >>> 16) & 0xFF) / 255.0f;
        float g = ((color >>> 8) & 0xFF) / 255.0f;
        float b = (color & 0xFF) / 255.0f;
        r = (r <= 0.03928f) ? (r / 12.92f) : (float) Math.pow((r + 0.055f) / 1.055f, 2.4);
        g = (g <= 0.03928f) ? (g / 12.92f) : (float) Math.pow((g + 0.055f) / 1.055f, 2.4);
        b = (b <= 0.03928f) ? (b / 12.92f) : (float) Math.pow((b + 0.055f) / 1.055f, 2.4);
        return 0.2126f * r + 0.7152f * g + 0.0722f * b;
    }

    public static float contrastRatio(int fg, int bg) {
        float l1 = relativeLuminance(fg);
        float l2 = relativeLuminance(bg);
        float hi = Math.max(l1, l2);
        float lo = Math.min(l1, l2);
        return (hi + 0.05f) / (lo + 0.05f);
    }

    public static int resolveTranslateBoxFillColor(q0 pal) {
        if (pal == null) return 0xFF242429;
        int hdrBg = resolveHeaderBackdropColor(pal, null);
        int rawCandidate = pal.v != 0 ? pal.v : (pal.e != 0 ? pal.e : hdrBg);
        int rawSurface = compositeOverOpaque(hdrBg, rawCandidate);
        int fill = blendOpaque(0.70f, hdrBg, rawSurface);
        float hdrLum = relativeLuminance(hdrBg);
        float fillLum = relativeLuminance(fill);
        if (pal.a) {
            if (fill == 0xFFFFFFFF || fillLum > 0.44f) {
                int tint = pal.k != 0 ? blendOpaque(0.28f, 0xFFFFFFFF, pal.k) : 0xFFFFFFFF;
                fill = blendOpaque(0.14f, hdrBg, tint);
                fillLum = relativeLuminance(fill);
            }
            if (Math.abs(fillLum - hdrLum) < 0.025f) {
                int tint = pal.k != 0 ? blendOpaque(0.25f, 0xFFFFFFFF, pal.k) : 0xFFFFFFFF;
                fill = blendOpaque(0.12f, hdrBg, tint);
            }
        } else {
            if (fill == 0xFF000000 || fillLum < 0.22f) {
                fill = blendOpaque(0.76f, hdrBg, 0xFFFFFFFF);
                fillLum = relativeLuminance(fill);
            }
            if (Math.abs(fillLum - hdrLum) < 0.025f) {
                fill = (hdrLum > 0.88f)
                        ? blendOpaque(0.07f, hdrBg, 0xFF000000)
                        : blendOpaque(0.55f, hdrBg, 0xFFFFFFFF);
            }
        }
        return fill | 0xFF000000;
    }

    public static int resolveTranslateBoxTextColor(q0 pal, int boxFill) {
        int fill = boxFill | 0xFF000000;
        if (pal != null) {
            int c1 = H1.b(pal) | 0xFF000000;
            if (contrastRatio(c1, fill) >= 4.5f) return c1;
            int c2 = pal.p | 0xFF000000;
            if (contrastRatio(c2, fill) >= 4.5f) return c2;
        }
        int lightInk = 0xFFF5F5F7;
        int darkInk = 0xFF18181B;
        float crLight = contrastRatio(lightInk, fill);
        float crDark = contrastRatio(darkInk, fill);
        if (crLight >= crDark && crLight >= 4.5f) return lightInk;
        if (crDark > crLight && crDark >= 4.5f) return darkInk;
        return contrastRatio(0xFFFFFFFF, fill) >= contrastRatio(0xFF000000, fill)
                ? 0xFFFFFFFF
                : 0xFF000000;
    }

    public static int resolveTranslateHintColor(int textCol, int boxFill) {
        int fill = boxFill | 0xFF000000;
        int txt = textCol | 0xFF000000;
        int hint = blendOpaque(0.68f, fill, txt);
        if (contrastRatio(hint, fill) < 3.0f) {
            hint = blendOpaque(0.82f, fill, txt);
        }
        return hint;
    }

    public static int resolveTranslateBoxStrokeColor(q0 pal, int boxFill, boolean activated) {
        int fill = boxFill | 0xFF000000;
        if (activated && pal != null && pal.k != 0) {
            int acc = blendOpaque(0.72f, fill, pal.k | 0xFF000000);
            if (contrastRatio(acc, fill) >= 1.35f) {
                return acc;
            }
        }
        int ink = resolveTranslateBoxTextColor(pal, fill);
        return blendOpaque(activated ? 0.42f : 0.20f, fill, ink);
    }

    public static boolean isNavigationIconKeyId(String idName) {
        if (idName == null || idName.isEmpty()) return false;
        return idName.contains("left_arrow")
                || idName.contains("right_arrow")
                || idName.contains("cursor")
                || idName.contains("ja_undo");
    }

    public static int resolveEnterIconForKey(String lowerCd, String mainText) {
        String cd = lowerCd != null ? lowerCd : "";
        String txt = mainText != null ? mainText.trim() : "";
        if ("\u78ba\u5b9a".equals(txt)
                || cd.contains("done")
                || cd.contains("xong")
                || cd.contains("confirm")
                || cd.contains("\u78ba\u5b9a")) {
            return IC_K_DONE;
        }
        if ("\u691c\u7d22".equals(txt)
                || cd.contains("search")
                || cd.contains("t\u00ecm")
                || cd.contains("\u691c\u7d22")) {
            return IC_K_SEARCH;
        }
        if (cd.contains("next")
                || cd.contains("ti\u1ebfp")
                || cd.contains("go")
                || cd.contains("\u0111i")
                || cd.contains("\u6b21\u3078")) {
            return IC_K_ARROW;
        }
        return IC_K_ENTER;
    }

    public static float computeUntranslatedIconCoordFromDescendantRect(int descendantRectCoord, float chassisOrigin) {
        // ViewGroup.offsetDescendantRectToMyCoords uses mLeft/mTop - parent.mScrollX/Y ONLY and
        // never includes the target child's own translationX/translationY. Never subtract prevTx/prevTy!
        return descendantRectCoord - chassisOrigin;
    }

    public static boolean computeUntranslatedPosInAncestor(View target, View ancestor, float[] outXY) {
        if (target == null || ancestor == null || outXY == null || outXY.length < 2) {
            return false;
        }
        float x = 0f;
        float y = 0f;
        View cur = target;
        int guard = 0;
        while (cur != null && cur != ancestor && guard++ < 24) {
            if (BramsPrefs.isScaledKeyContainer(cur)) {
                x = BramsPrefs.scaleAboutPivot(x, cur.getPivotX(), cur.getScaleX());
                y = BramsPrefs.scaleAboutPivot(y, cur.getPivotY(), cur.getScaleY());
            }
            x += cur.getLeft();
            y += cur.getTop();
            if (cur != target) {
                x += cur.getTranslationX();
                y += cur.getTranslationY();
            }
            android.view.ViewParent vp = cur.getParent();
            if (!(vp instanceof View)) {
                return false;
            }
            View p = (View) vp;
            x -= p.getScrollX();
            y -= p.getScrollY();
            cur = p;
        }
        if (cur != ancestor) {
            return false;
        }
        outXY[0] = x;
        outXY[1] = y;
        return true;
    }

    public static boolean shouldKeepGraphicIconForSpaceKey(
            String mainText, boolean hasVisibleIcon, float keyWidthPx, float keyboardWidthPx, boolean blankKeys) {
        if (blankKeys || !hasVisibleIcon) return false;
        if (mainText != null && !mainText.trim().isEmpty()) return false;
        if (keyboardWidthPx <= 0f) return true;
        return keyWidthPx < keyboardWidthPx * 0.36f;
    }

    public static boolean shouldKeepGraphicIconForModeKey(
            String mainText,
            boolean hasVisibleIcon,
            String slot,
            String idName,
            boolean customKeysApplied,
            Map<String, String> customKeysMap,
            boolean blankKeys) {
        if (blankKeys || !hasVisibleIcon) return false;
        if (mainText != null && !mainText.trim().isEmpty()) return false;
        String idLow = idName != null ? idName : "";
        if (idLow.contains("digit") || idLow.contains("number") || idLow.contains("num_")) {
            return true;
        }
        if (customKeysApplied && "symbols".equals(slot) && customKeysMap != null) {
            String customId = customKeysMap.get("symbols");
            if (customId != null && !customId.isEmpty()) {
                return false;
            }
        }
        return true;
    }

    public static boolean isMultiCharTypingKeyLabel(String mainText, String kind) {
        if (mainText == null || mainText.length() <= 1) return false;
        if ("layout".equals(kind) || "space".equals(kind) || "shift".equals(kind)
                || "delete".equals(kind) || "enter".equals(kind)) {
            return false;
        }
        for (int i = 0, n = mainText.length(); i < n; ) {
            int cp = mainText.codePointAt(i);
            i += Character.charCount(cp);
            boolean isHangulOrKana = (cp >= 0x1100 && cp <= 0x11FF)
                    || (cp >= 0x3130 && cp <= 0x318F)
                    || (cp >= 0xAC00 && cp <= 0xD7AF)
                    || (cp >= 0x3040 && cp <= 0x30FF);
            if (!isHangulOrKana) {
                return false;
            }
        }
        return true;
    }

    public static boolean isCachedIconBindingValid(
            boolean hadCachedIconView,
            boolean hasLiveVisibleIconView,
            boolean iconViewVisible,
            boolean hadCachedDrawable,
            boolean sameDrawable,
            int curIconW,
            int curIconH,
            int lastIconW,
            int lastIconH,
            boolean keepGraphicIcon,
            float curIconAlpha,
            boolean suppressNow) {
        if (!hadCachedIconView && hasLiveVisibleIconView) return false;
        if (hadCachedIconView && !iconViewVisible && hadCachedDrawable) return false;
        if (!sameDrawable) return false;
        if (hadCachedIconView && (curIconW != lastIconW || curIconH != lastIconH)) return false;
        if (keepGraphicIcon && hadCachedIconView) {
            float wantAlpha = suppressNow ? 0f : 1f;
            if (Math.abs(curIconAlpha - wantAlpha) > 0.05f) return false;
        }
        return true;
    }

    public static float[] computeCapFaceIconOffset(
            float capL, float capT, float capR, float capB,
            float iconL, float iconT, float iconW, float iconH,
            float topFaceShiftPx) {
        if (iconW <= 0f || iconH <= 0f || capR <= capL || capB <= capT) {
            return new float[]{0f, 0f};
        }
        float capCx = (capL + capR) * 0.5f;
        float capCy = (capT + capB) * 0.5f - topFaceShiftPx;
        float iconCx = iconL + iconW * 0.5f;
        float iconCy = iconT + iconH * 0.5f;
        return new float[]{capCx - iconCx, capCy - iconCy};
    }

    public static q0 getActiveBramsPalette(Context context) {
        ensurePrefs(context);
        return resolveBramsPalette(context, sThemeId, sThemeMode);
    }

    /** Called by rmu.smali -> Lrmu.D so Gboard's internal structural stylesheet matches Brams's active dark/light state. */
    public static boolean isActiveBramsDark(Context context) {
        try {
            if (isLiquidEngine(context)) {
                boolean dark = LiquidBridge.isDark(context);
                sLastKnownDark = Boolean.valueOf(dark);
                return dark;
            }
            if (isGboardEngine(context)) {
                boolean dark = resolveGboardStockDark(sGboardThemeMode, isSystemDarkLive(context));
                sLastKnownDark = Boolean.valueOf(dark);
                return dark;
            }
            if (isMineEngine(context)) {
                boolean dark = GBramsMineTheme.isEffectiveDark(context);
                sLastKnownDark = Boolean.valueOf(dark);
                return dark;
            }
            q0 pal = getActiveBramsPalette(context);
            boolean dark = pal != null && pal.a;
            sLastKnownDark = Boolean.valueOf(dark);
            return dark;
        } catch (Throwable t) {
            return BramsPrefs.isSystemDark(context);
        }
    }

    private static void wipeLegacyGboardCustomThemePref(Context ctx) {
        try {
            String prefKey = ctx.getString(GBOARD_PREF_ADD_THEME_RES);
            SharedPreferences defSp = PreferenceManager.getDefaultSharedPreferences(ctx);
            if (defSp != null && defSp.contains(prefKey)) {
                String cur = defSp.getString(prefKey, "");
                if (cur != null && cur.startsWith("__brams_")) {
                    defSp.edit().remove(prefKey).apply();
                }
            }
            if (Build.VERSION.SDK_INT >= 24) {
                Context dp = ctx.createDeviceProtectedStorageContext();
                if (dp != null) {
                    SharedPreferences dpSp = PreferenceManager.getDefaultSharedPreferences(dp);
                    if (dpSp != null && dpSp.contains(prefKey)) {
                        String cur = dpSp.getString(prefKey, "");
                        if (cur != null && cur.startsWith("__brams_")) {
                            dpSp.edit().remove(prefKey).apply();
                        }
                    }
                }
            }
        } catch (Throwable ignore) {}
    }

    private static void syncGboardInternalDarkIfNeeded(Context ctx) {
        try {
            boolean nowDark;
            if (isLiquidEngine(ctx)) {
                nowDark = LiquidBridge.isDark(ctx);
            } else if (isGboardEngine(ctx)) {
                nowDark = resolveGboardStockDark(sGboardThemeMode, isSystemDarkLive(ctx));
            } else if (isMineEngine(ctx)) {
                nowDark = GBramsMineTheme.isEffectiveDark(ctx);
            } else {
                q0 pal = getActiveBramsPalette(ctx);
                if (pal == null) return;
                nowDark = pal.a;
            }
            sLastKnownDark = Boolean.valueOf(nowDark);
            String prefKey = ctx.getString(GBOARD_PREF_ADD_THEME_RES);
            String validThemeSpec = ctx.getString(gboardThemeResForEngine(sAppearanceEngine, nowDark));
            if (validThemeSpec.equals(sLastKnownThemeSpec)) {
                return;
            }
            sLastKnownThemeSpec = validThemeSpec;
            GBramsEnginePrefs.putString(ctx, prefKey, validThemeSpec);
            SharedPreferences defSp = PreferenceManager.getDefaultSharedPreferences(ctx);
            if (defSp != null && !validThemeSpec.equals(defSp.getString(prefKey, null))) {
                defSp.edit().putString(prefKey, validThemeSpec).apply();
            }
            if (Build.VERSION.SDK_INT >= 24) {
                Context dp = ctx.createDeviceProtectedStorageContext();
                if (dp != null) {
                    SharedPreferences dpSp = PreferenceManager.getDefaultSharedPreferences(dp);
                    if (dpSp != null && !validThemeSpec.equals(dpSp.getString(prefKey, null))) {
                        dpSp.edit().putString(prefKey, validThemeSpec).apply();
                    }
                }
            }
        } catch (Throwable ignore) {}
    }

    public static int[] resolveActivePalette(Context context) {
        q0 pal = getActiveBramsPalette(context);
        if (pal == null) return null;
        return new int[]{pal.k, pal.m, pal.o};
    }

    // =========================================================================
    // 2. PROCEDURAL TEXTURE WARMING & BOUNDED EVICTION + P1.a1 CONFIGURATION
    // =========================================================================

    @SuppressWarnings("unchecked")
    private static Set<O0> warmPaletteTexturesLocked(q0 pal) {
        if (pal == null) return Collections.emptySet();
        try {
            Set raw = a1.d2(pal);
            if (raw != null && !raw.isEmpty()) {
                for (Object item : raw) {
                    if (item instanceof O0) {
                        try {
                            S0.a.c((O0) item);
                            S0.a.d((O0) item);
                        } catch (Throwable ignore) {}
                    }
                }
                return (Set<O0>) raw;
            }
        } catch (Throwable ignore) {}

        Set<O0> fallback = new HashSet<O0>(4);
        O0[] arr = {pal.S, pal.T, pal.b0};
        for (int i = 0; i < arr.length; i++) {
            if (arr[i] != null) {
                fallback.add(arr[i]);
                try {
                    S0.a.c(arr[i]);
                    S0.a.d(arr[i]);
                } catch (Throwable ignore) {}
            }
        }
        return fallback;
    }

    @SuppressWarnings("unchecked")
    private static void retainTexturesForPaletteLocked(q0 keepPal) {
        try {
            Set<Object> keep = new HashSet<Object>(8);
            if (keepPal != null) {
                Set s1 = a1.d2(keepPal);
                if (s1 != null) keep.addAll(s1);
            }
            BramsCanvasView live = sLiveCanvas;
            q0 livePal = live != null ? live.getPalette() : null;
            if (livePal != null && livePal != keepPal) {
                Set s2 = a1.d2(livePal);
                if (s2 != null) keep.addAll(s2);
            }
            synchronized (S0.a) {
                S0.b.keySet().retainAll(keep);
                S0.d.keySet().retainAll(keep);
            }
        } catch (Throwable ignore) {}
    }

    public static void applySettingsToBramsView(Context ctx, a1 view, String themeId, String modeStr, boolean allowWave) {
        ensurePrefs(ctx);
        BramsEffects.ensurePrefs(ctx);
        float dp = ctx.getResources().getDisplayMetrics().density;

        synchronized (BRAMS_RENDER_LOCK) {
            q0 pal = resolveBramsPalette(ctx, themeId, modeStr);
            // Pre-warm BOTH S0.b and S0.d under lock BEFORE setPalette/onDraw so S0.a.g never spawns racing threads!
            warmPaletteTexturesLocked(pal);

            view.setThemeWave(allowWave && sThemeWave);
            if (view.getPalette() == null || !view.getPalette().equals(pal)) {
                BramsCanvasView.applyPaletteLocked(view, pal);
            }
            retainTexturesForPaletteLocked(pal);

            String effShape = effectiveKeycapIdForTheme(themeId, sKeycapId);
            W.j.getClass();
            W wTarget = com.brams.orig.Q2.d.q(effShape);
            if (wTarget != null && wTarget != view.f0) {
                if (allowWave && view.getWidth() > 0 && !view.I2.isEmpty()) {
                    view.l0 = view.f0;
                    view.o0 = false;
                    view.m0 = SystemClock.uptimeMillis();
                    view.n0 = wTarget.i;
                }
                view.setCapShape(wTarget);
            }

            syncBramsTypefaces(ctx, view, sSystemFont);

            view.setPreviewToolbar(false);
            view.setLegendScale(sLegendScalePct / 100.0f);
            view.setLegendCaps(sLegendCaps);
            view.setBlankKeys(sBlankKeys);
            // Which hints exist is Gboard's decision (long-press settings); this only shows or hides them.
            boolean showHints = shouldDrawSecondaryHint(sHintLabels, sBlankKeys);
            view.setDigitHints(showHints);
            view.setSymbolHints(showHints);
            if (sBlankKeys) {
                view.setSpaceLabel("");
            }
            view.setTopRadius(sTopRadiusDp * dp);
            view.setGapHorizontalPx(sGapHDp * dp);
            view.setGapVerticalPx(sGapVDp * dp);

            view.setPaintedOpacity(BramsEffects.getPaintedOpacity(ctx) / 100.0f);
            boolean refl = BramsEffects.isReflections(ctx);
            view.setKeyReflections(refl);
            view.w0 = refl;
            view.setReflectionIntensity(BramsEffects.getReflectionIntensity(ctx) / 100.0f);

            Integer pressCol = null;
            if (BramsEffects.isPressColorOn(ctx)) {
                pressCol = Integer.valueOf(resolvePressColorForContext(ctx, pal.k));
            }
            view.setPressColor(pressCol);

            view.setBacklight(BramsEffects.getBacklight(ctx) / 100.0f);
            String rgbMode = resolveLiveRgbMode(BramsEffects.getRgbMode(ctx));
            view.setRgbMode(rgbMode);
            view.setRgbColor(BramsEffects.getRgbColor(ctx));
            view.setRgbSpeed(BramsEffects.getRgbSpeed(ctx));
            view.setKeySpring(BramsEffects.getKeySpring(ctx));
            if (view instanceof BramsCanvasView && !"off".equals(rgbMode)) {
                ((BramsCanvasView) view).wakeUp();
            }

            view.setCopperWear("eanasir".equals(themeId));
            view.setBloodWear("keybill".equals(themeId));
            view.setGardenWear("garden".equals(themeId));
            view.setWearDemo((view.getCopperWear() || view.getBloodWear() || view.getGardenWear()) ? Float.valueOf(0.55f) : null);

            String sysLang = Locale.getDefault() != null ? Locale.getDefault().getLanguage() : "vi";
            view.setCustomLang((sysLang == null || sysLang.isEmpty()) ? "vi" : sysLang);
            view.setPasswordField(sPasswordField);
            view.O1(
                    null,
                    sBlankKeys ? Collections.<String, String>emptyMap() : sCustomKeysMap,
                    allowWave);
            view.E5 = true;

            if (BramsEffects.peekEntrancePreview() && view.getWidth() > 0 && !view.I2.isEmpty()) {
                BramsEffects.consumeEntrancePreview();
                if (view instanceof BramsCanvasView) {
                    ensureCapAnimationSoundCallback(ctx, (BramsCanvasView) view);
                    ((BramsCanvasView) view).wakeUp();
                }
                view.s1();
                view.invalidate();
            }
        }
    }

    public static String resolveLiveRgbMode(String configuredMode) {
        if (configuredMode == null || configuredMode.isEmpty()) {
            return "off";
        }
        for (int i = 0; i < BramsEffects.RGB_MODES.length; i++) {
            if (BramsEffects.RGB_MODES[i].equals(configuredMode)) {
                return configuredMode;
            }
        }
        return "off";
    }

    // =========================================================================
    // 3. LIVE GBOARD INPUTVIEW <-> BRAMS P1.a1 ENGINE (ZERO IDLE REDRAW LOOP)
    // =========================================================================

    private static void ensureAttachListener(View inputView) {
        if (inputView.getTag(TAG_ATTACH_HOOK) != null) return;
        inputView.setTag(TAG_ATTACH_HOOK, Boolean.TRUE);
        inputView.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override
            public void onViewAttachedToWindow(View v) {
                onKeyboardActivated();
            }

            @Override
            public void onViewDetachedFromWindow(View v) {
                onKeyboardDeactivated();
            }
        });
    }

    private static BramsCanvasView ensureLiveCanvas(View inputView) {
        Context ctx = inputView.getContext();
        ensureAttachListener(inputView);
        if (sLiveCanvas == null) {
            synchronized (BRAMS_RENDER_LOCK) {
                if (sLiveCanvas == null) {
                    sLiveCanvas = new BramsCanvasView(ctx);
                    sAppliedGen = -1;
                }
            }
        }
        sLiveCanvas.setHostView(inputView);
        ensureCapAnimationSoundCallback(ctx, sLiveCanvas);
        if (modeToInt(sThemeMode) == 0) {
            boolean nowSysDark = isSystemDarkLive(ctx);
            if (sLastAppliedSystemDark == null || sLastAppliedSystemDark.booleanValue() != nowSysDark) {
                sLastAppliedSystemDark = Boolean.valueOf(nowSysDark);
                sGen++;
                syncGboardInternalDarkIfNeeded(ctx);
            }
        }
        if (ctx != null
                && BramsEffects.isPressColorOn(ctx)
                && GBramsEnginePrefs.getPressColorSource(ctx) == 1) {
            String pkg = resolveActiveTargetPackage(ctx);
            int nowAppCol = (pkg != null && !pkg.isEmpty()) ? getAppIconColor(ctx, pkg) : 0;
            if (nowAppCol != sLastResolvedAppPressColor) {
                sLastResolvedAppPressColor = nowAppCol;
                sGen++;
            }
        }
        if (sAppliedGen != sGen) {
            BramsResContext.syncConfigurationIfNeeded(ctx);
            applySettingsToBramsView(ctx, sLiveCanvas, sThemeId, sThemeMode, sAppliedGen > 0);
            sAppliedGen = sGen;
        }
        return sLiveCanvas;
    }

    private static boolean hasVisibleContent(View v) {
        if (v == null || v.getVisibility() != View.VISIBLE || v.getWidth() <= 0 || v.getHeight() <= 0) {
            return false;
        }
        if (!(v instanceof ViewGroup)) return true;
        ViewGroup vg = (ViewGroup) v;
        for (int i = 0, n = vg.getChildCount(); i < n; i++) {
            View c = vg.getChildAt(i);
            if (c != null && c.getVisibility() == View.VISIBLE && c.getWidth() > 0 && c.getHeight() > 0) {
                return true;
            }
        }
        return false;
    }

    private static int expandHolderBounds(ViewGroup iv, View holder, int[] lrtb, float hdrBot, boolean isHeader) {
        if (!hasVisibleContent(holder)) return Math.round(hdrBot);
        tmpRect.set(0, 0, holder.getWidth(), holder.getHeight());
        iv.offsetDescendantRectToMyCoords(holder, tmpRect);
        lrtb[0] = Math.min(lrtb[0], tmpRect.left);
        lrtb[1] = Math.min(lrtb[1], tmpRect.top);
        lrtb[2] = Math.max(lrtb[2], tmpRect.right);
        lrtb[3] = Math.max(lrtb[3], tmpRect.bottom);
        int maxHdrBot = isHeader ? Math.max(Math.round(hdrBot), tmpRect.bottom) : Math.round(hdrBot);
        if (holder instanceof ViewGroup) {
            ViewGroup hg = (ViewGroup) holder;
            for (int i = 0, n = hg.getChildCount(); i < n; i++) {
                View c = hg.getChildAt(i);
                if (c != null && c.getVisibility() == View.VISIBLE && c.getWidth() > 0 && c.getHeight() > 0) {
                    tmpRect.set(0, 0, c.getWidth(), c.getHeight());
                    if (BramsPrefs.isScaledKeyContainer(c)) {
                        // Off-screen part of the unscaled layout box must not widen the keyboard background.
                        tmpRect.set(
                                Math.round(BramsPrefs.scaleAboutPivot(0f, c.getPivotX(), c.getScaleX())),
                                Math.round(BramsPrefs.scaleAboutPivot(0f, c.getPivotY(), c.getScaleY())),
                                Math.round(BramsPrefs.scaleAboutPivot(c.getWidth(), c.getPivotX(), c.getScaleX())),
                                Math.round(BramsPrefs.scaleAboutPivot(c.getHeight(), c.getPivotY(), c.getScaleY())));
                    }
                    iv.offsetDescendantRectToMyCoords(c, tmpRect);
                    lrtb[0] = Math.min(lrtb[0], tmpRect.left);
                    lrtb[1] = Math.min(lrtb[1], tmpRect.top);
                    lrtb[2] = Math.max(lrtb[2], tmpRect.right);
                    lrtb[3] = Math.max(lrtb[3], tmpRect.bottom);
                    if (isHeader) {
                        maxHdrBot = Math.max(maxHdrBot, tmpRect.bottom);
                    }
                }
            }
        }
        return maxHdrBot;
    }

    public static void attachHolderWatchersForCustomCanvas(ViewGroup iv) {
        if (iv == null) return;
        View[] holders = resolveInputViewHolders(iv);
        ensureHeaderHolderWatcher(iv, holders[0]);
        ensureHeaderHolderWatcher(iv, holders[1]);
        ensureBodyHolderWatcher(iv, holders[2]);
    }

    private static void ensureHeaderHolderWatcher(final ViewGroup iv, View holder) {
        if (!(holder instanceof ViewGroup) || holder.getTag(TAG_HDR_WATCHER) != null) return;
        holder.setTag(TAG_HDR_WATCHER, Boolean.TRUE);
        final ViewGroup hg = (ViewGroup) holder;
        hg.setOnHierarchyChangeListener(new ViewGroup.OnHierarchyChangeListener() {
            @Override
            public void onChildViewAdded(View parent, View child) {
                if ("mine".equals(sAppearanceEngine)) {
                    GBramsMineTheme.restyleLiveInputView(iv);
                    iv.invalidate();
                    iv.postInvalidateOnAnimation();
                    return;
                }
                if (!shouldRunBramsRenderer(sAppearanceEngine)) return;
                sCachedHdrStamp = 0;
                sCachedTopHdrStamp = 0;
                sCachedSyncGen = -1;
                if (child instanceof ViewGroup) {
                    q0 pal = getActiveBramsPalette(iv.getContext());
                    if (pal != null) {
                        float dp = iv.getResources().getDisplayMetrics().density;
                        boolean hideDiv = GBramsToolsUi.isHideSuggestionDividersEnabled(iv.getContext());
                        styleHeaderNode(child, hg, pal, dp, hideDiv, 0);
                    }
                }
                iv.invalidate();
                iv.postInvalidateOnAnimation();
            }

            @Override
            public void onChildViewRemoved(View parent, View child) {
                if ("mine".equals(sAppearanceEngine)) {
                    iv.invalidate();
                    return;
                }
                if (!shouldRunBramsRenderer(sAppearanceEngine)) return;
                sCachedHdrStamp = 0;
                sCachedTopHdrStamp = 0;
                sCachedSyncGen = -1;
                iv.invalidate();
            }
        });
        hg.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
            @Override
            public void onLayoutChange(
                    View v, int l, int t, int r, int b, int ol, int ot, int or, int ob) {
                if ("mine".equals(sAppearanceEngine)) {
                    if (l != ol || t != ot || r != or || b != ob) {
                        iv.invalidate();
                    }
                    return;
                }
                if (!shouldRunBramsRenderer(sAppearanceEngine)) return;
                if ((r - l) != (or - ol) || (b - t) != (ob - ot)) {
                    sCachedHdrStamp = 0;
                    sCachedTopHdrStamp = 0;
                    sCachedSyncGen = -1;
                    iv.invalidate();
                }
            }
        });
    }

    private static void ensureBodyHolderWatcher(final ViewGroup iv, View holder) {
        if (!(holder instanceof ViewGroup) || holder.getTag(TAG_BODY_WATCHER) != null) return;
        holder.setTag(TAG_BODY_WATCHER, Boolean.TRUE);
        final ViewGroup bg = (ViewGroup) holder;
        bg.setOnHierarchyChangeListener(new ViewGroup.OnHierarchyChangeListener() {
            @Override
            public void onChildViewAdded(View parent, View child) {
                if ("mine".equals(sAppearanceEngine)) {
                    GBramsMineTheme.onTouchCancelAll(null);
                    GBramsMineTheme.restyleLiveInputView(iv);
                    iv.invalidate();
                    iv.postInvalidateOnAnimation();
                    return;
                }
                if (!shouldRunBramsRenderer(sAppearanceEngine)) return;
                sCachedSyncGen = -1;
                wakeLiveCanvas();
                iv.invalidate();
                iv.postInvalidateOnAnimation();
            }

            @Override
            public void onChildViewRemoved(View parent, View child) {
                if (child != null && child.getTag(TAG_SUPPRESSED_SIBLING_ALPHA) instanceof Float) {
                    child.setAlpha(1.0f);
                    child.setTag(TAG_SUPPRESSED_SIBLING_ALPHA, null);
                }
                if ("mine".equals(sAppearanceEngine)) {
                    GBramsMineTheme.onTouchCancelAll(null);
                    iv.invalidate();
                    return;
                }
                if (!shouldRunBramsRenderer(sAppearanceEngine)) return;
                sCachedSyncGen = -1;
                wakeLiveCanvas();
                iv.invalidate();
            }
        });
        bg.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
            @Override
            public void onLayoutChange(
                    View v, int l, int t, int r, int b, int ol, int ot, int or, int ob) {
                if ("mine".equals(sAppearanceEngine)) {
                    if (l != ol || t != ot || r != or || b != ob) {
                        iv.invalidate();
                    }
                    return;
                }
                if (!shouldRunBramsRenderer(sAppearanceEngine)) return;
                if ((r - l) != (or - ol) || (b - t) != (ob - ot)) {
                    sCachedSyncGen = -1;
                    iv.invalidate();
                }
            }
        });
    }

    public static Object selectActiveBodyRef(Object explicitChild, boolean explicitReady, Object fallbackChild) {
        return (explicitChild != null && explicitReady) ? explicitChild : fallbackChild;
    }

    public static boolean shouldCollectFromBodyChildObj(Object child, Object activeBodyChild) {
        return child != null && activeBodyChild != null && child == activeBodyChild;
    }

    private static void ensureKvhFields(View bodyHolder) {
        if (sKvhFieldsResolved || bodyHolder == null) return;
        Class<?> cls = bodyHolder.getClass();
        if (!cls.getName().endsWith(".KeyboardViewHolder")) return;
        synchronized (BramsThemes.class) {
            if (sKvhFieldsResolved) return;
            try {
                Field fb = cls.getDeclaredField("b");
                fb.setAccessible(true);
                sKvhActiveViewField = fb;
            } catch (Throwable ignore) {}
            try {
                Field fr = cls.getDeclaredField("r");
                fr.setAccessible(true);
                sKvhPreviewViewField = fr;
            } catch (Throwable ignore) {}
            sKvhFieldsResolved = true;
        }
    }

    public static View resolveActiveBodyKeyboardView(View bodyHolder) {
        if (!(bodyHolder instanceof ViewGroup)) return null;
        ViewGroup vg = (ViewGroup) bodyHolder;
        int n = vg.getChildCount();
        if (n == 0) return null;
        ensureKvhFields(bodyHolder);
        View explicit = null;
        View preview = null;
        Field activeF = sKvhActiveViewField;
        if (activeF != null && activeF.getDeclaringClass().isInstance(bodyHolder)) {
            try {
                Object obj = activeF.get(bodyHolder);
                if (obj instanceof View) explicit = (View) obj;
            } catch (Throwable ignore) {}
            Field prevF = sKvhPreviewViewField;
            if (prevF != null) {
                try {
                    Object pobj = prevF.get(bodyHolder);
                    if (pobj instanceof View) preview = (View) pobj;
                } catch (Throwable ignore) {}
            }
        }
        boolean explicitReady = explicit != null
                && explicit.getParent() == vg
                && explicit.getVisibility() == View.VISIBLE
                && explicit.getWidth() > 4
                && explicit.getHeight() > 4;
        View fallback = null;
        for (int i = n - 1; i >= 0; i--) {
            View c = vg.getChildAt(i);
            if (c == null || c == preview) continue;
            if (c.getVisibility() == View.VISIBLE && c.getWidth() > 4 && c.getHeight() > 4) {
                fallback = c;
                break;
            }
        }
        if (fallback == null) {
            fallback = firstVisibleChild(vg);
        }
        return (View) selectActiveBodyRef(explicit, explicitReady, fallback);
    }

    public static void syncBodyHolderSiblingsForBrams(View bodyHolder, View activeChild) {
        if (!(bodyHolder instanceof ViewGroup)) return;
        ViewGroup vg = (ViewGroup) bodyHolder;
        int n = vg.getChildCount();
        for (int i = 0; i < n; i++) {
            View c = vg.getChildAt(i);
            if (c == null) continue;
            if (c == activeChild) {
                if (c.getTag(TAG_SUPPRESSED_SIBLING_ALPHA) instanceof Float) {
                    c.setAlpha(1.0f);
                    c.setTag(TAG_SUPPRESSED_SIBLING_ALPHA, null);
                }
            } else if (activeChild != null && c.getVisibility() == View.VISIBLE && c.getAlpha() > 0.01f) {
                if (c.getTag(TAG_SUPPRESSED_SIBLING_ALPHA) == null) {
                    c.setTag(TAG_SUPPRESSED_SIBLING_ALPHA, Float.valueOf(c.getAlpha()));
                }
                c.setTag(TAG_BRAMS_MUTATED, Boolean.TRUE);
                c.setAlpha(0.0f);
            }
        }
    }

    public static void restoreSuppressedSiblingsInBodyHolder(View inputView) {
        if (inputView == null) return;
        View bodyHolder = inputView.findViewById(ID_BODY_HOLDER);
        if (!(bodyHolder instanceof ViewGroup)) return;
        ViewGroup vg = (ViewGroup) bodyHolder;
        for (int i = 0, n = vg.getChildCount(); i < n; i++) {
            View c = vg.getChildAt(i);
            if (c != null && c.getTag(TAG_SUPPRESSED_SIBLING_ALPHA) instanceof Float) {
                c.setAlpha(1.0f);
                c.setTag(TAG_SUPPRESSED_SIBLING_ALPHA, null);
            }
        }
    }

    public static float resolveUnifiedTopCornerRadiusPx(float rawTopRadiusPx, float clampedBramsRadiusPx) {
        if (rawTopRadiusPx <= 0.5f) return 0f;
        return clampedBramsRadiusPx > 0.5f ? Math.min(rawTopRadiusPx, clampedBramsRadiusPx) : rawTopRadiusPx;
    }

    public static boolean shouldStripContainerForeground(boolean isSoftKey, boolean isCardView, boolean hasForeground) {
        return !isSoftKey && !isCardView && hasForeground;
    }

    public static boolean shouldDrawDuplicateHeaderTopBorder() {
        return false;
    }

    private static View[] resolveInputViewHolders(ViewGroup iv) {
        Object tag = iv.getTag(TAG_HOLDERS_CACHE);
        if (tag instanceof View[]) {
            View[] cached = (View[]) tag;
            if (cached.length == 5
                    && cached[0] != null && cached[0].isAttachedToWindow()
                    && cached[1] != null && cached[1].isAttachedToWindow()
                    && cached[2] != null && cached[2].isAttachedToWindow()
                    && (cached[3] == null || cached[3].getParent() != null)) {
                return cached;
            }
        }
        View topHdr = iv.findViewById(ID_TOP_HEADER_HOLDER);
        View hdr = iv.findViewById(ID_HEADER_HOLDER);
        View body = iv.findViewById(ID_BODY_HOLDER);
        View baseArea = iv.findViewById(ID_KEYBOARD_AREA);
        View bottomFrame = iv.findViewById(ID_BOTTOM_FRAME);
        View[] resolved = new View[]{topHdr, hdr, body, baseArea, bottomFrame};
        if (topHdr != null && hdr != null && body != null) {
            iv.setTag(TAG_HOLDERS_CACHE, resolved);
        }
        return resolved;
    }

    public static boolean isDockedKeyboardAreaTag(Object tagObj) {
        if (!(tagObj instanceof CharSequence)) return false;
        return tagObj.toString().contains("keyboard-outline");
    }

    public static boolean shouldExtendChassisToInputBottom(
            int maxB,
            int inputHeight,
            int inputPaddingBottom,
            float dp,
            boolean hasDockedOutlineTag,
            int baseAreaBottom,
            int bottomFrameHeight) {
        int snapThreshold = inputHeight - inputPaddingBottom - Math.round(28f * dp);
        return maxB >= snapThreshold
                || hasDockedOutlineTag
                || bottomFrameHeight > 0
                || baseAreaBottom >= snapThreshold;
    }

    /** One-handed mode leaves a wide strip (with its buttons) beside the keys: the background must cover it too. */
    public static boolean isSideAreaBesideKeyboard(int keysLeft, int keysRight, int inputWidth) {
        return keysLeft + (inputWidth - keysRight) >= inputWidth * 0.10f;
    }

    public static boolean computeChassisBounds(View inputView, RectF out, float[] hdrBotOut) {
        if (!(inputView instanceof ViewGroup)) return false;
        ViewGroup iv = (ViewGroup) inputView;
        int w = iv.getWidth();
        int h = iv.getHeight();
        if (w <= 0 || h <= 0) return false;

        float dp = iv.getResources().getDisplayMetrics().density;
        int[] lrtb = new int[]{Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE};
        float hdrBot = 0f;

        View[] holders = resolveInputViewHolders(iv);
        hdrBot = expandHolderBounds(iv, holders[0], lrtb, hdrBot, true);
        hdrBot = expandHolderBounds(iv, holders[1], lrtb, hdrBot, true);
        expandHolderBounds(iv, holders[2], lrtb, hdrBot, false);

        int minL = lrtb[0], minT = lrtb[1], maxR = lrtb[2], maxB = lrtb[3];

        if (minT == Integer.MAX_VALUE) {
            View baseArea = iv.findViewWithTag(".keyboard-base-area");
            if (hasVisibleContent(baseArea) && baseArea.getHeight() < h * 0.85f) {
                tmpRect.set(0, 0, baseArea.getWidth(), baseArea.getHeight());
                iv.offsetDescendantRectToMyCoords(baseArea, tmpRect);
                minL = tmpRect.left;
                minT = tmpRect.top;
                maxR = tmpRect.right;
                maxB = tmpRect.bottom;
            }
        }

        if (minT == Integer.MAX_VALUE) {
            if (sKeyboardTopHint > 0f && sKeyboardTopHint < h - 24f * dp) {
                minL = 0;
                minT = Math.round(sKeyboardTopHint);
                maxR = w;
                maxB = h;
            } else if (h > w * 1.05f) {
                return false;
            } else {
                minL = 0;
                minT = 0;
                maxR = w;
                maxB = h;
            }
        } else {
            sKeyboardTopHint = minT;
        }

        View dockedBaseArea = holders.length > 3 ? holders[3] : null;
        View bottomFrame = holders.length > 4 ? holders[4] : null;
        boolean hasDockedOutlineTag = false;
        int baseAreaBottom = Integer.MIN_VALUE;
        if (dockedBaseArea != null && dockedBaseArea.getVisibility() == View.VISIBLE && dockedBaseArea.getHeight() > 0) {
            hasDockedOutlineTag = isDockedKeyboardAreaTag(dockedBaseArea.getTag());
            tmpRect.set(0, 0, dockedBaseArea.getWidth(), dockedBaseArea.getHeight());
            iv.offsetDescendantRectToMyCoords(dockedBaseArea, tmpRect);
            baseAreaBottom = tmpRect.bottom;
        }
        int bottomFrameHeight = 0;
        if (bottomFrame != null && bottomFrame.getVisibility() != View.GONE) {
            bottomFrameHeight = bottomFrame.getHeight();
            ViewGroup.LayoutParams lp = bottomFrame.getLayoutParams();
            if (lp != null && lp.height > bottomFrameHeight) {
                bottomFrameHeight = lp.height;
            }
        }

        if (shouldExtendChassisToInputBottom(
                maxB, h, iv.getPaddingBottom(), dp, hasDockedOutlineTag, baseAreaBottom, bottomFrameHeight)) {
            maxB = h;
            if ((minL <= Math.round(10f * dp) && maxR >= w - Math.round(10f * dp))
                    || isSideAreaBesideKeyboard(minL, maxR, w)) {
                minL = 0;
                maxR = w;
            }
        }
        if (maxR <= minL || maxB <= minT) return false;
        out.set(minL, minT, maxR, maxB);
        if (hdrBotOut != null && hdrBotOut.length > 0) hdrBotOut[0] = hdrBot;
        return true;
    }

    public static void renderInputViewPre(View inputView, Canvas canvas) {
        if (!(inputView instanceof ViewGroup) || canvas == null) return;
        ViewGroup iv = (ViewGroup) inputView;
        Context ctx = iv.getContext();
        ensurePrefs(ctx);

        if (!computeChassisBounds(iv, tmpChassis, tmpHdrBot)) {
            return;
        }

        BramsCanvasView bv = ensureLiveCanvas(iv);
        q0 pal = bv.getPalette();
        if (pal == null) {
            pal = getActiveBramsPalette(ctx);
            BramsCanvasView.applyPaletteLocked(bv, pal);
        }

        int cw = Math.max(1, Math.round(tmpChassis.width()));
        int ch = Math.max(1, Math.round(tmpChassis.height()));
        if (cw != sLastChassisW || ch != sLastChassisH || bv.getWidth() != cw || bv.getHeight() != ch) {
            synchronized (BRAMS_RENDER_LOCK) {
                bv.measure(
                        View.MeasureSpec.makeMeasureSpec(cw, View.MeasureSpec.EXACTLY),
                        View.MeasureSpec.makeMeasureSpec(ch, View.MeasureSpec.EXACTLY));
                bv.layout(0, 0, cw, ch);
            }
            sLastChassisW = cw;
            sLastChassisH = ch;
        }

        float dp = iv.getResources().getDisplayMetrics().density;
        float chL = tmpChassis.left;
        float chT = tmpChassis.top;
        float hdrH = Math.max(0f, tmpHdrBot[0] - chT);
        int roundChL = Math.round(chL);
        int roundChT = Math.round(chT);

        View[] holders = resolveInputViewHolders(iv);
        View topHdrHolder = holders[0];
        View hdrHolder = holders[1];
        View bodyHolder = holders[2];
        ensureHeaderHolderWatcher(iv, topHdrHolder);
        ensureHeaderHolderWatcher(iv, hdrHolder);
        ensureBodyHolderWatcher(iv, bodyHolder);

        View prevBodyHolder = sCachedBodyHolderRef != null ? sCachedBodyHolderRef.get() : null;
        View prevActiveChild = sCachedActiveBodyChildRef != null ? sCachedActiveBodyChildRef.get() : null;
        View nowActiveChild = resolveActiveBodyKeyboardView(bodyHolder);
        if (prevActiveChild != null && nowActiveChild != prevActiveChild) {
            onKeyTouchCancelAll(null);
        }
        syncBodyHolderSiblingsForBrams(bodyHolder, nowActiveChild);
        int nowBodyChildCount = (bodyHolder instanceof ViewGroup) ? ((ViewGroup) bodyHolder).getChildCount() : 0;
        boolean bodyLayoutReq = bodyHolder == null
                || bodyHolder.getVisibility() != View.VISIBLE
                || bodyHolder.isLayoutRequested()
                || (nowActiveChild != null && nowActiveChild.isLayoutRequested());
        boolean sameBody = (bodyHolder == prevBodyHolder)
                && !sCachedUtilityPanel
                && (nowActiveChild != null && nowActiveChild == prevActiveChild)
                && (nowBodyChildCount == sCachedBodyChildCount);

        int nowScrollStamp = (nowActiveChild != null) ? computeSubtreeScrollStamp(nowActiveChild, 0) : 0;
        boolean fastHit = canSkipSoftKeyTreeSync(
                sAppliedGen, sCachedSyncGen,
                cw, sCachedSyncW, ch, sCachedSyncH,
                roundChL, sCachedChL, roundChT, sCachedChT,
                bodyLayoutReq, sameBody, sCachedSoftKeys.size(),
                nowScrollStamp, sCachedScrollStamp)
                && verifyCachedSoftKeysUnchanged(
                        sCachedSoftKeys,
                        shouldSuppressOverlayIcons(bv.p0, bv.l0 != null, bv.o0, bv.L0, bv.M0));

        if (!fastHit) {
            sEverRenderedBrams = true;
            markDirectChildrenMutated(bodyHolder);
            markDirectChildrenMutated(hdrHolder);
            markDirectChildrenMutated(topHdrHolder);
            stripStockContainers(iv, iv, 0);

            View activeScanRoot = nowActiveChild != null ? nowActiveChild : bodyHolder;
            boolean isUtilityPanel = (activeScanRoot instanceof ViewGroup)
                    && hasUtilityPanelViews((ViewGroup) activeScanRoot, 0);
            tmpSoftKeys.clear();
            if (!isUtilityPanel
                    && bodyHolder instanceof ViewGroup
                    && bodyHolder.getVisibility() == View.VISIBLE
                    && nowActiveChild != null) {
                if (BramsPrefs.isSoftKeyView(nowActiveChild)) {
                    tmpSoftKeys.add(nowActiveChild);
                } else if (nowActiveChild instanceof ViewGroup) {
                    collectVisibleSoftKeys((ViewGroup) nowActiveChild, nowActiveChild, tmpSoftKeys, 0);
                }
            }

            synchronized (BRAMS_RENDER_LOCK) {
                if (tmpSoftKeys.size() >= 6 && !isUtilityPanel) {
                    syncBodySoftKeysToBrams(iv, bv, pal, tmpSoftKeys, chL, chT, dp);
                    sCachedSoftKeys.clear();
                    sCachedSoftKeys.addAll(tmpSoftKeys);
                    sCachedSyncGen = sAppliedGen;
                    sCachedSyncW = cw;
                    sCachedSyncH = ch;
                    sCachedChL = roundChL;
                    sCachedChT = roundChT;
                    sCachedBodyHolderRef = new WeakReference<View>(bodyHolder);
                    sCachedActiveBodyChildRef = nowActiveChild != null ? new WeakReference<View>(nowActiveChild) : null;
                    sCachedBodyChildCount = nowBodyChildCount;
                    sCachedScrollStamp = nowScrollStamp;
                    sCachedUtilityPanel = false;
                } else {
                    bv.I2.clear();
                    bv.P2.clear();
                    bv.Q2.setEmpty();
                    sCachedSoftKeys.clear();
                    sCachedSyncGen = -1;
                    sCachedScrollStamp = 0;
                    sCachedUtilityPanel = isUtilityPanel;
                    sCachedChL = roundChL;
                    sCachedChT = roundChT;
                    if (bodyHolder instanceof ViewGroup) {
                        styleUtilityPanelTree((ViewGroup) bodyHolder, pal, 0);
                    }
                }
            }
        }

        boolean hideDividers = GBramsToolsUi.isHideSuggestionDividersEnabled(ctx);
        if (topHdrHolder instanceof ViewGroup && topHdrHolder.getVisibility() == View.VISIBLE) {
            if (!shouldSkipHeaderStampWalk(fastHit, pal == sCachedTopHdrPal, sCachedTopHdrStamp, topHdrHolder.isLayoutRequested())) {
                int topStamp = computeHeaderStamp((ViewGroup) topHdrHolder, hideDividers, 0);
                if (pal != sCachedTopHdrPal || topStamp != sCachedTopHdrStamp || topStamp == 0) {
                    styleHeaderTree((ViewGroup) topHdrHolder, pal, dp, hideDividers, 0);
                    sCachedTopHdrPal = pal;
                    sCachedTopHdrStamp = computeHeaderStamp((ViewGroup) topHdrHolder, hideDividers, 0);
                }
            }
        }
        if (hdrHolder instanceof ViewGroup && hdrHolder.getVisibility() == View.VISIBLE) {
            if (!shouldSkipHeaderStampWalk(fastHit, pal == sCachedHdrPal, sCachedHdrStamp, hdrHolder.isLayoutRequested())) {
                int hdrStamp = computeHeaderStamp((ViewGroup) hdrHolder, hideDividers, 0);
                if (pal != sCachedHdrPal || hdrStamp != sCachedHdrStamp || hdrStamp == 0) {
                    styleHeaderTree((ViewGroup) hdrHolder, pal, dp, hideDividers, 0);
                    sCachedHdrPal = pal;
                    sCachedHdrStamp = (hdrStamp != 0) ? hdrStamp : computeHeaderStamp((ViewGroup) hdrHolder, hideDividers, 0);
                }
            }
        }

        if ((sPendingWindowEntrance || BramsEffects.peekEntrancePreview())
                && !sCachedUtilityPanel && cw > 0 && ch > 0 && !bv.I2.isEmpty()) {
            sPendingWindowEntrance = false;
            BramsEffects.consumeEntrancePreview();
            if (!pal.k()) {
                bv.wakeUp();
                synchronized (BRAMS_RENDER_LOCK) {
                    bv.s1();
                }
            } else {
                synchronized (BRAMS_RENDER_LOCK) {
                    bv.p0 = false;
                }
            }
        } else if (sCachedUtilityPanel && sPendingWindowEntrance) {
            sPendingWindowEntrance = false;
            synchronized (BRAMS_RENDER_LOCK) {
                bv.p0 = false;
            }
        }

        boolean suppressIcons = shouldSuppressOverlayIcons(bv.p0, bv.l0 != null, bv.o0, bv.L0, bv.M0);
        if (!fastHit || suppressIcons != sLastSuppressedOverlayIcons) {
            sLastSuppressedOverlayIcons = suppressIcons;
            syncGraphicIconSuppression(sCachedSoftKeys, suppressIcons);
        }

        synchronized (BRAMS_RENDER_LOCK) {
            int baseCol = resolveChassisBaseColor(pal, sThemeMode);
            float rawTopR = sTopRadiusDp * dp;
            float clampedTopR = rawTopR > 0.5f ? bv.J1(0f) : 0f;
            float topR = resolveUnifiedTopCornerRadiusPx(rawTopR, clampedTopR);
            if (tmpChassis.bottom >= iv.getHeight() - 1f
                    && (chL > 0.5f || tmpChassis.right < iv.getWidth() - 0.5f)) {
                hdrStripPaint.setStyle(Paint.Style.FILL);
                hdrStripPaint.setShader(null);
                hdrStripPaint.setColor(baseCol);
                canvas.drawRect(0f, chT + topR, iv.getWidth(), iv.getHeight(), hdrStripPaint);
            }
            int save = canvas.save();
            try {
                canvas.clipRect(tmpChassis.left, tmpChassis.top, tmpChassis.right, tmpChassis.bottom);
                canvas.translate(chL, chT);
                hdrStripPaint.setStyle(Paint.Style.FILL);
                hdrStripPaint.setShader(null);
                hdrStripPaint.setColor(baseCol);
                if (topR > 0.5f) {
                    hdrRadii[0] = hdrRadii[1] = hdrRadii[2] = hdrRadii[3] = topR;
                    hdrRadii[4] = hdrRadii[5] = hdrRadii[6] = hdrRadii[7] = 0f;
                    tmpHdrRectF.set(0f, 0f, cw, ch);
                    hdrStripPath.reset();
                    hdrStripPath.addRoundRect(tmpHdrRectF, hdrRadii, Path.Direction.CW);
                    canvas.drawPath(hdrStripPath, hdrStripPaint);
                    canvas.clipPath(hdrStripPath);
                } else {
                    canvas.drawRect(0f, 0f, cw, ch, hdrStripPaint);
                }

                bv.draw(canvas);
                if (hdrH > 4f * dp) {
                    int hdrCol = resolveHeaderBackdropColor(pal, sThemeMode);
                    if (pal.Q != null || hdrCol != baseCol) {
                        hdrStripPaint.setStyle(Paint.Style.FILL);
                        hdrStripPaint.setShader(null);
                        hdrStripPaint.setColor(hdrCol);
                        canvas.drawRect(0f, 0f, cw, hdrH, hdrStripPaint);
                        bv.H(canvas, 0f, pal.c);
                    } else if (shouldDrawDuplicateHeaderTopBorder()) {
                        bv.H(canvas, 0f, d.F(0.35f, hdrCol, -1));
                    }
                    int legCol = H1.b(pal) | 0xFF000000;
                    hdrStripPaint.setColor(blendOpaque(0.12f, hdrCol, legCol));
                    canvas.drawRect(8f * dp, hdrH - 0.5f * dp, cw - 8f * dp, hdrH + 0.5f * dp, hdrStripPaint);
                }
            } finally {
                canvas.restoreToCount(save);
            }
        }

        syncImeNavigationBar(iv, pal);
    }

    public static boolean shouldSkipHeaderStampWalk(
            boolean fastBodyHit, boolean samePalette, int cachedStamp, boolean headerLayoutRequested) {
        return fastBodyHit && samePalette && cachedStamp != 0 && !headerLayoutRequested;
    }

    public static boolean canSkipSoftKeyTreeSync(
            int appliedGen, int cachedGen,
            int cw, int cachedCw, int ch, int cachedCh,
            int chL, int cachedChL, int chT, int cachedChT,
            boolean bodyLayoutRequested, boolean activeBodySame, int cachedKeyCount) {
        return canSkipSoftKeyTreeSync(
                appliedGen, cachedGen, cw, cachedCw, ch, cachedCh,
                chL, cachedChL, chT, cachedChT,
                bodyLayoutRequested, activeBodySame, cachedKeyCount, 0, 0);
    }

    public static boolean canSkipSoftKeyTreeSync(
            int appliedGen, int cachedGen,
            int cw, int cachedCw, int ch, int cachedCh,
            int chL, int cachedChL, int chT, int cachedChT,
            boolean bodyLayoutRequested, boolean activeBodySame, int cachedKeyCount,
            int scrollStamp, int cachedScrollStamp) {
        if (appliedGen != cachedGen || cachedGen < 0) return false;
        if (cw != cachedCw || ch != cachedCh || chL != cachedChL || chT != cachedChT) return false;
        if (bodyLayoutRequested || !activeBodySame) return false;
        if (scrollStamp != cachedScrollStamp) return false;
        return cachedKeyCount >= 6;
    }

    private static int computeSubtreeScrollStamp(View v, int depth) {
        if (!(v instanceof ViewGroup) || depth > 10) return 17;
        ViewGroup vg = (ViewGroup) v;
        int h = 17;
        h = h * 31 + vg.getScrollX();
        h = h * 31 + vg.getScrollY();
        for (int i = 0, n = vg.getChildCount(); i < n; i++) {
            View c = vg.getChildAt(i);
            if (c instanceof ViewGroup && c.getVisibility() == View.VISIBLE) {
                h = h * 31 + computeSubtreeScrollStamp(c, depth + 1);
            }
        }
        return h;
    }

    public static boolean charSeqEquals(CharSequence cs, String expected) {
        String exp = expected != null ? expected : "";
        if (cs == null) return exp.isEmpty();
        int n = cs.length();
        if (n != exp.length()) return false;
        if (cs instanceof String) return exp.equals(cs);
        for (int i = 0; i < n; i++) {
            if (cs.charAt(i) != exp.charAt(i)) return false;
        }
        return true;
    }

    private static View firstVisibleChild(View v) {
        if (!(v instanceof ViewGroup)) return null;
        ViewGroup vg = (ViewGroup) v;
        for (int i = 0, n = vg.getChildCount(); i < n; i++) {
            View c = vg.getChildAt(i);
            if (c != null && c.getVisibility() == View.VISIBLE && c.getWidth() > 0 && c.getHeight() > 0) {
                return c;
            }
        }
        return null;
    }

    private static boolean verifyCachedSoftKeysUnchanged(ArrayList<View> keys, boolean suppressNow) {
        int n = keys.size();
        if (n < 6) return false;
        View first = keys.get(0);
        if (first != null) {
            BramsPrefs.computeContainerScale(first, first.getRootView(), tmpScaleXY);
            if (tmpScaleXY[0] != sCachedKeyScaleX || tmpScaleXY[1] != sCachedKeyScaleY) return false;
        }
        for (int i = 0; i < n; i++) {
            View skv = keys.get(i);
            if (skv == null || !skv.isShown() || skv.isLayoutRequested()) return false;
            Object tag = skv.getTag(TAG_KEY_BINDING);
            if (!(tag instanceof KeyBinding)) return false;
            KeyBinding kb = (KeyBinding) tag;
            if (skv.getLeft() != kb.lastLeft || skv.getTop() != kb.lastTop
                    || skv.getWidth() != kb.lastW || skv.getHeight() != kb.lastH) {
                return false;
            }
            if (skv.isActivated() != kb.lastActivated || skv.isSelected() != kb.lastSelected) {
                return false;
            }
            if (BramsPrefs.extractSoftKeyDef(skv) != kb.cachedSoftKeyDef) {
                return false;
            }
            TextView curMainTv = kb.cachedMainTv;
            if (curMainTv != null) {
                if (curMainTv.getVisibility() != View.VISIBLE) {
                    return false;
                }
            } else if (BramsPrefs.findMainText(skv) != null) {
                return false;
            }
            CharSequence curText = curMainTv != null ? curMainTv.getText() : null;
            if (!charSeqEquals(curText, kb.cachedRawMain)) {
                return false;
            }
            if (kb.cachedHintTv != null && (kb.cachedHintTv.getVisibility() != View.VISIBLE
                    || !charSeqEquals(kb.cachedHintTv.getText(), kb.cachedRawHint))) {
                return false;
            }
            if (!charSeqEquals(skv.getContentDescription(), kb.cachedCd)) {
                return false;
            }
            ImageView curIconIv = kb.cachedIconIv;
            boolean hasLiveIcon = (curIconIv != null)
                    ? (curIconIv.getVisibility() == View.VISIBLE && curIconIv.getDrawable() != null)
                    : (findFirstVisibleIcon(skv) != null);
            Drawable curIconDr = curIconIv != null ? curIconIv.getDrawable() : null;
            if (!isCachedIconBindingValid(
                    curIconIv != null,
                    hasLiveIcon,
                    curIconIv != null && curIconIv.getVisibility() == View.VISIBLE,
                    kb.cachedIconDrawable != null,
                    curIconDr == kb.cachedIconDrawable,
                    curIconIv != null ? curIconIv.getWidth() : 0,
                    curIconIv != null ? curIconIv.getHeight() : 0,
                    kb.lastIconW,
                    kb.lastIconH,
                    kb.keepGraphicIcon,
                    curIconIv != null ? curIconIv.getAlpha() : 0f,
                    suppressNow)) {
                return false;
            }
        }
        return true;
    }

    private static int computeHeaderStamp(ViewGroup vg, boolean hideDividers, int depth) {
        if (depth > 10) return 1;
        if (vg.getTag(TAG_BRAMS_MUTATED) == null) return 0;
        int h = (hideDividers ? 97 : 17) + vg.getChildCount();
        for (int i = 0, n = vg.getChildCount(); i < n; i++) {
            View c = vg.getChildAt(i);
            if (c == null) continue;
            h = h * 31 + c.getVisibility();
            if (BramsPrefs.isSoftKeyView(c)) {
                if (c.getTag(TAG_BRAMS_MUTATED) == null) return 0;
                h = h * 31 + c.getWidth();
            } else if (isTranslateHeaderRoot(c.getId(), c.getTag())) {
                if (!(c.getBackground() instanceof HeaderBackdropDrawable)) return 0;
                h = h * 31 + c.getHeight();
                if (c instanceof ViewGroup) {
                    int sub = computeHeaderStamp((ViewGroup) c, hideDividers, depth + 1);
                    if (sub == 0) return 0;
                    h = h * 31 + sub;
                }
            } else if (isTranslateBoxView(c.getId(), c.getTag())) {
                if (!(c.getBackground() instanceof HeaderBoxDrawable)) return 0;
                h = h * 31 + c.getWidth();
                if (c instanceof ViewGroup) {
                    int sub = computeHeaderStamp((ViewGroup) c, hideDividers, depth + 1);
                    if (sub == 0) return 0;
                    h = h * 31 + sub;
                }
            } else if (c instanceof EditText) {
                if (!(c.getBackground() instanceof HeaderBoxDrawable)
                        || c.getTag(TAG_APPLIED_TXT_COL) == null
                        || c.getTag(TAG_APPLIED_HINT_COL) == null) {
                    return 0;
                }
                h = h * 31 + (c.isFocused() ? 7 : 3);
            } else if (c instanceof TextView) {
                if (c.getTag(TAG_APPLIED_TXT_COL) == null) return 0;
                h = h * 31 + 5;
            } else if (c instanceof ImageView) {
                if (BramsPrefs.isSuggestionDividerMeta(c.getId(), c.getTag(), false)) {
                    float wantA = BramsPrefs.resolveSuggestionDividerAlpha(hideDividers);
                    if (Math.abs(c.getAlpha() - wantA) > 0.01f) return 0;
                } else if (c.getTag(TAG_APPLIED_ICON_TINT) == null) {
                    return 0;
                }
                h = h * 31 + c.getWidth();
            } else if (c instanceof ViewGroup) {
                int sub = computeHeaderStamp((ViewGroup) c, hideDividers, depth + 1);
                if (sub == 0) return 0;
                h = h * 31 + sub;
            }
        }
        return h == 0 ? 1 : h;
    }

    private static boolean hasUtilityPanelViews(ViewGroup vg, int depth) {
        if (depth > 8) return false;
        for (int i = 0, n = vg.getChildCount(); i < n; i++) {
            View c = vg.getChildAt(i);
            if (c == null || c.getVisibility() != View.VISIBLE || c.getWidth() <= 4 || c.getHeight() <= 4) {
                continue;
            }
            if (BramsPrefs.isSoftKeyView(c)) continue;
            if (c instanceof EditText) return true;
            String cls = c.getClass().getName();
            if (cls.endsWith("RecyclerView")
                    || cls.contains("ViewPager")
                    || cls.contains("EmojiPicker")
                    || cls.contains("Clipboard")) {
                return true;
            }
            if (c instanceof ViewGroup && hasUtilityPanelViews((ViewGroup) c, depth + 1)) {
                return true;
            }
        }
        return false;
    }

    private static void ensureScrollableBodyWatcher(View v) {
        if (Build.VERSION.SDK_INT < 23 || v == null || v.getTag(TAG_SCROLL_WATCHER) != null) return;
        if (!(v instanceof android.widget.ScrollView) && !(v instanceof android.widget.HorizontalScrollView)) {
            return;
        }
        v.setTag(TAG_SCROLL_WATCHER, Boolean.TRUE);
        v.setOnScrollChangeListener(new View.OnScrollChangeListener() {
            @Override
            public void onScrollChange(View sv, int sx, int sy, int osx, int osy) {
                View liveIv = sActiveInputViewRef != null ? sActiveInputViewRef.get() : BramsHook.getLastInputView();
                if (!shouldRunBramsRenderer(sAppearanceEngine)) {
                    LiquidBridge.onLightingPrefsChanged(liveIv);
                    return;
                }
                sCachedSyncGen = -1;
                wakeLiveCanvas();
                if (liveIv != null) {
                    liveIv.invalidate();
                }
            }
        });
    }

    private static void collectVisibleSoftKeys(ViewGroup vg, View clipRoot, ArrayList<View> out, int depth) {
        if (depth > 10) return;
        ensureScrollableBodyWatcher(vg);
        for (int i = 0, n = vg.getChildCount(); i < n; i++) {
            View c = vg.getChildAt(i);
            if (c == null || c.getVisibility() != View.VISIBLE || c.getWidth() <= 4 || c.getHeight() <= 4 || c.getAlpha() <= 0.02f) {
                continue;
            }
            if (BramsPrefs.isSoftKeyView(c)) {
                if (BramsPrefs.isVisibleWithinAncestors(c, clipRoot)) {
                    out.add(c);
                } else {
                    stripKeyViewWrapper(c);
                    if (c instanceof ViewGroup) {
                        setSoftKeyInnerVisibility((ViewGroup) c, false, null, 0);
                    }
                }
            } else if (c instanceof ViewGroup) {
                collectVisibleSoftKeys((ViewGroup) c, clipRoot, out, depth + 1);
            }
        }
    }

    private static ArrayList<View> obtainPooledRow(int index) {
        while (sRowPool.size() <= index) {
            sRowPool.add(new ArrayList<View>(12));
        }
        ArrayList<View> r = sRowPool.get(index);
        r.clear();
        return r;
    }

    private static void syncBodySoftKeysToBrams(
            ViewGroup iv, BramsCanvasView bv, q0 pal,
            ArrayList<View> keys, float chL, float chT, float dp) {
        tmpRows.clear();
        BramsPrefs.computeContainerScale(keys.get(0), iv, tmpScaleXY);
        final float keyScaleX = tmpScaleXY[0];
        final float keyScaleY = tmpScaleXY[1];
        sCachedKeyScaleX = keyScaleX;
        sCachedKeyScaleY = keyScaleY;
        float rowTol = 18f * dp * keyScaleY;

        // 1. Compute ancestor-clipped descendant coords ONCE per key and group into pooled horizontal rows
        for (int i = 0, n = keys.size(); i < n; i++) {
            View k = keys.get(i);
            if (!BramsPrefs.computeClippedRectInAncestor(k, iv, tmpRect)) {
                continue;
            }
            setPackedCoords(k, tmpRect.left, tmpRect.top);
            float cy = (tmpRect.top + tmpRect.bottom) * 0.5f - chT;

            ArrayList<View> targetRow = null;
            for (int r = 0; r < tmpRows.size(); r++) {
                View sample = tmpRows.get(r).get(0);
                int sTop = getPackedTop(sample);
                float rCy = (sTop + sTop + sample.getHeight() * keyScaleY) * 0.5f - chT;
                if (Math.abs(cy - rCy) <= rowTol) {
                    targetRow = tmpRows.get(r);
                    break;
                }
            }
            if (targetRow == null) {
                targetRow = obtainPooledRow(tmpRows.size());
                tmpRows.add(targetRow);
            }
            targetRow.add(k);
        }

        Collections.sort(tmpRows, ROW_TOP_COMPARATOR);

        tmpWidths.clear();
        for (int r = 0; r < tmpRows.size(); r++) {
            ArrayList<View> row = tmpRows.get(r);
            Collections.sort(row, KEY_LEFT_COMPARATOR);
            if (row.size() >= 9) {
                for (int c = 0; c < row.size(); c++) {
                    tmpWidths.add(Float.valueOf(row.get(c).getWidth() * keyScaleX));
                }
            }
        }
        float stdLetterW = 0f;
        if (!tmpWidths.isEmpty()) {
            Collections.sort(tmpWidths);
            stdLetterW = tmpWidths.get(tmpWidths.size() / 2).floatValue();
        }

        boolean isMorph = pal.k();
        float gapHEff = (isMorph ? 8.0f : sGapHDp) * dp;
        float gapVEff = (isMorph ? 8.0f : sGapVDp) * dp;
        float gapH = gapHEff * 0.5f;
        float gapTop = gapVEff * 0.55f;
        float gapBot = gapVEff * 0.45f;

        bv.I2.clear();
        bv.P2.clear();

        float gridMinL = Float.MAX_VALUE, gridMinT = Float.MAX_VALUE;
        float gridMaxR = -Float.MAX_VALUE, gridMaxB = -Float.MAX_VALUE;

        boolean sawUpperLetter = false;
        boolean sawLowerLetter = false;
        boolean assignedSymbolsSlot = false;
        C1 detectedShift = null;
        int totalRows = tmpRows.size();
        boolean hasNumberTopRow = totalRows >= 5;

        for (int r = 0; r < totalRows; r++) {
            ArrayList<View> row = tmpRows.get(r);
            float rowMaxBot = 0f;
            int rowSize = row.size();
            for (int c = 0; c < rowSize; c++) {
                View skv = row.get(c);
                stripKeyViewWrapper(skv);

                int rawL = getPackedLeft(skv);
                int rawT = getPackedTop(skv);
                float cellL;
                float cellT;
                float cellR;
                float cellB;
                if (BramsPrefs.computeClippedRectInAncestor(skv, iv, tmpRect)) {
                    cellL = tmpRect.left - chL;
                    cellT = tmpRect.top - chT;
                    cellR = tmpRect.right - chL;
                    cellB = tmpRect.bottom - chT;
                } else {
                    cellL = rawL - chL;
                    cellT = rawT - chT;
                    cellR = (rawL + skv.getWidth() * keyScaleX) - chL;
                    cellB = (rawT + skv.getHeight() * keyScaleY) - chT;
                }

                if (skv instanceof ViewGroup) {
                    View host = skv.findViewById(ID_SOFTKEY_HOST);
                    if (host != null && host != skv && host.getVisibility() == View.VISIBLE
                            && host.getWidth() > 4 && host.getHeight() > 4
                            && BramsPrefs.computeClippedRectInAncestor(host, iv, tmpChildRect)) {
                        cellL = tmpChildRect.left - chL;
                        cellT = tmpChildRect.top - chT;
                        cellR = tmpChildRect.right - chL;
                        cellB = tmpChildRect.bottom - chT;
                    }
                }

                TextView mainTv = BramsPrefs.findMainText(skv);
                CharSequence rawMainCs = mainTv != null ? mainTv.getText() : null;
                String rawMainStr = rawMainCs != null ? rawMainCs.toString() : "";
                String mainText = rawMainStr.trim();
                TextView hintTv = findSecondaryHint(skv, mainTv);
                String hintText = hintTv != null ? hintTv.getText().toString().trim() : null;
                ImageView iconIv = findFirstVisibleIcon(skv);
                boolean hasPrimaryIcon = BramsPrefs.hasVisiblePrimaryIcon(skv);

                String kind = BramsPrefs.classifyKeyKind(skv);
                CharSequence cdCs = skv.getContentDescription();
                String cd = cdCs != null ? cdCs.toString().toLowerCase(Locale.ROOT) : "";
                String idName = BramsPrefs.resourceEntryNameLower(skv);
                String specialRole = BramsPrefs.detectSpecialKeyRole(skv, idName, cd, mainText, hasPrimaryIcon);
                ImageView iconOverLabel = BramsPrefs.findIconOverPunctuation(skv, mainTv);

                x0 action;
                String bramsLabel = mainText;
                String bramsHint = (hintText != null && !hintText.isEmpty()) ? hintText : null;
                boolean keepGraphicIcon = false;
                String slot;

                if ("emoji".equals(specialRole)) {
                    action = x0.C;
                    bramsLabel = "";
                    bramsHint = null;
                    slot = "emoji";
                } else if ("language".equals(specialRole)) {
                    action = x0.D;
                    bramsLabel = "";
                    bramsHint = null;
                    slot = "language";
                } else if ("space".equals(kind)) {
                    if (shouldKeepGraphicIconForSpaceKey(
                            mainText, iconIv != null, cellR - cellL, iv.getWidth(), sBlankKeys)) {
                        action = x0.m;
                        bramsLabel = "";
                        bramsHint = null;
                        slot = "space_num";
                        keepGraphicIcon = true;
                    } else {
                        action = x0.l;
                        bramsLabel = "";
                        bramsHint = null;
                        bv.setSpaceLabel(GBramsSmartEngine.resolveDisplaySpacebarLabel(skv.getContext(), mainText));
                        slot = "space";
                    }
                } else if ("shift".equals(kind)) {
                    action = x0.i;
                    bramsLabel = "";
                    bramsHint = null;
                    if (skv.isActivated() || cd.contains("caps") || cd.contains("khóa")) {
                        detectedShift = C1.j;
                    } else if (skv.isSelected() || cd.contains("shifted") || cd.contains(" đang bật")) {
                        detectedShift = C1.i;
                    }
                    slot = "shift";
                } else if ("delete".equals(kind)) {
                    action = x0.j;
                    bramsLabel = "";
                    bramsHint = null;
                    slot = "backspace";
                } else if ("enter".equals(kind)) {
                    action = x0.k;
                    bramsLabel = "";
                    bramsHint = null;
                    int enterIcon = resolveEnterIconForKey(cd, mainText);
                    if (bv.U1 != enterIcon) bv.setEnterIcon(enterIcon);
                    slot = "enter";
                } else if (isNavigationIconKeyId(idName) && mainText.isEmpty() && iconIv != null) {
                    action = x0.m;
                    bramsLabel = "";
                    bramsHint = null;
                    slot = "nav_" + idName;
                    keepGraphicIcon = true;
                } else if ("layout".equals(kind)
                        || (mainText.length() > 1 && !"space".equals(kind) && !isMultiCharTypingKeyLabel(mainText, kind))) {
                    action = x0.m;
                    bramsHint = null;
                    boolean isBottomRow = (r == totalRows - 1);
                    if (isBottomRow && !assignedSymbolsSlot) {
                        slot = "symbols";
                        assignedSymbolsSlot = true;
                    } else {
                        slot = "sym_alt";
                    }
                    if (shouldKeepGraphicIconForModeKey(
                            mainText, iconIv != null, slot, idName, !sCustomKeysMap.isEmpty(), sCustomKeysMap, sBlankKeys)) {
                        keepGraphicIcon = true;
                    }
                } else if (mainText.isEmpty() && iconIv != null) {
                    action = x0.m;
                    boolean isBottomRow = (r == totalRows - 1);
                    if (isBottomRow && !assignedSymbolsSlot) {
                        slot = "symbols";
                        assignedSymbolsSlot = true;
                    } else {
                        slot = "sym_alt";
                    }
                    if (shouldKeepGraphicIconForModeKey(
                            mainText, true, slot, idName, !sCustomKeysMap.isEmpty(), sCustomKeysMap, sBlankKeys)) {
                        keepGraphicIcon = true;
                    }
                } else {
                    action = x0.h;
                    if (mainText.length() == 1) {
                        char ch0 = mainText.charAt(0);
                        if (Character.isLetter(ch0)) {
                            if (Character.isUpperCase(ch0)) sawUpperLetter = true;
                            else sawLowerLetter = true;
                        }
                    }
                    if (iconOverLabel != null && !sCustomKeysMap.containsKey("comma")) {
                        // Small emoji on top; the renderer draws "," itself, which already sits low on the cap.
                        iconIv = iconOverLabel;
                        bramsHint = null;
                        keepGraphicIcon = true;
                    }
                    if (",".equals(mainText)) slot = "comma";
                    else if (".".equals(mainText)) slot = "period";
                    else {
                        int lr = hasNumberTopRow ? (r - 1) : r;
                        String prefix = (hasNumberTopRow && r == 0) ? "n" : (lr == 0 ? "t" : (lr == 1 ? "h" : "b"));
                        slot = prefix + (c + 1);
                    }
                }

                float cellW = cellR - cellL;
                if (action == x0.h && mainText.length() == 1 && Character.isLetter(mainText.charAt(0))
                        && stdLetterW > 8f && cellW > stdLetterW * 1.15f) {
                    float cx = (cellL + cellR) * 0.5f;
                    float[] labelXY = new float[2];
                    if (mainTv != null && mainTv.getWidth() > 0 && computeUntranslatedPosInAncestor(mainTv, iv, labelXY)) {
                        cx = labelXY[0] + mainTv.getWidth() * keyScaleX * 0.5f - chL;
                    }
                    cellL = cx - stdLetterW * 0.5f;
                    cellR = cellL + stdLetterW;
                }

                float capL = cellL + gapH;
                float capT = cellT + gapTop;
                float capR = cellR - gapH;
                float capB = cellB - gapBot;
                if (capR - capL < 8f * dp) {
                    float mid = (capL + capR) * 0.5f;
                    capL = mid - 4f * dp;
                    capR = mid + 4f * dp;
                }
                if (capB - capT < 12f * dp) {
                    float mid = (capT + capB) * 0.5f;
                    capT = mid - 6f * dp;
                    capB = mid + 6f * dp;
                }

                boolean forceBlankAccent = false;
                if (sBlankKeys) {
                    forceBlankAccent = (action == x0.k);
                    action = (action == x0.k || action == x0.h || action == x0.l) ? x0.h : x0.m;
                    bramsLabel = "";
                    bramsHint = null;
                    keepGraphicIcon = false;
                    if ("space".equals(kind)) {
                        bv.setSpaceLabel("");
                    }
                }
                if (GBramsNumRowEmoji.isMaskedKey(skv)) {
                    // Number row currently shows the emoji row: keep the cap, drop the digit legend.
                    bramsLabel = "";
                    bramsHint = null;
                    keepGraphicIcon = false;
                }

                KeyBinding kb = updateOrCreateKeyBinding(
                        skv, action, forceBlankAccent, bramsLabel, bramsHint, slot, r,
                        cellL, cellT, cellR, cellB, capL, capT, capR, capB, keepGraphicIcon);
                kb.cachedMainTv = mainTv;
                kb.cachedIconIv = iconIv;
                kb.cachedHintTv = hintTv;
                kb.cachedRawHint = hintTv != null ? hintTv.getText().toString() : "";
                boolean smallTopIcon = keepGraphicIcon && iconIv == iconOverLabel;
                kb.cachedSoftKeyDef = BramsPrefs.extractSoftKeyDef(skv);
                kb.cachedIconDrawable = iconIv != null ? iconIv.getDrawable() : null;
                kb.cachedRawMain = rawMainStr;
                kb.cachedCd = cdCs != null ? cdCs.toString() : "";
                kb.lastLeft = skv.getLeft();
                kb.lastTop = skv.getTop();
                kb.lastW = skv.getWidth();
                kb.lastH = skv.getHeight();
                kb.lastIconW = iconIv != null ? iconIv.getWidth() : 0;
                kb.lastIconH = iconIv != null ? iconIv.getHeight() : 0;
                kb.lastActivated = skv.isActivated();
                kb.lastSelected = skv.isSelected();

                boolean suppressNow = bv.p0 || (bv.l0 != null && bv.o0) || bv.L0 || bv.M0 > 0.01f;
                if (skv instanceof ViewGroup) {
                    setSoftKeyInnerVisibility((ViewGroup) skv, keepGraphicIcon && !suppressNow, iconIv,
                            smallTopIcon ? pal.y : pal.p);
                    if (keepGraphicIcon && iconIv != null && iconIv.getWidth() > 0 && iconIv.getHeight() > 0) {
                        float prevTx = iconIv.getTranslationX();
                        float prevTy = iconIv.getTranslationY();
                        float rawIconL;
                        float rawIconT;
                        float[] untXY = new float[2];
                        if (computeUntranslatedPosInAncestor(iconIv, iv, untXY)) {
                            rawIconL = untXY[0] - chL;
                            rawIconT = untXY[1] - chT;
                        } else {
                            tmpChildRect.set(0, 0, iconIv.getWidth(), iconIv.getHeight());
                            iv.offsetDescendantRectToMyCoords(iconIv, tmpChildRect);
                            rawIconL = computeUntranslatedIconCoordFromDescendantRect(tmpChildRect.left, chL);
                            rawIconT = computeUntranslatedIconCoordFromDescendantRect(tmpChildRect.top, chT);
                        }
                        String effSh = effectiveKeycapIdForTheme(sThemeId, sKeycapId);
                        float topShift = ("chiclet".equals(effSh) || "flat".equals(effSh)) ? 0f : (1.2f * dp);
                        float iconAreaB = smallTopIcon ? capT + (capB - capT) * SMALL_TOP_ICON_AREA : capB;
                        float[] off = computeCapFaceIconOffset(
                                capL, capT, capR, iconAreaB,
                                rawIconL, rawIconT,
                                iconIv.getWidth() * keyScaleX, iconIv.getHeight() * keyScaleY, topShift);
                        // The icon is moved inside the scaled container.
                        off[0] /= keyScaleX;
                        off[1] /= keyScaleY;
                        if (Math.abs(prevTx - off[0]) > 0.25f) iconIv.setTranslationX(off[0]);
                        if (Math.abs(prevTy - off[1]) > 0.25f) iconIv.setTranslationY(off[1]);
                    }
                }

                bv.I2.add(kb.bramsKey);
                rowMaxBot = Math.max(rowMaxBot, cellB);
                gridMinL = Math.min(gridMinL, cellL);
                gridMinT = Math.min(gridMinT, cellT);
                gridMaxR = Math.max(gridMaxR, cellR);
                gridMaxB = Math.max(gridMaxB, cellB);
            }
            bv.P2.add(Float.valueOf(rowMaxBot));
        }

        if (detectedShift == null) {
            detectedShift = (sawUpperLetter && !sawLowerLetter) ? C1.i : C1.h;
        }
        if (bv.P1 != detectedShift) {
            bv.setShift(detectedShift);
        }

        if (gridMaxR > gridMinL && gridMaxB > gridMinT) {
            bv.Q2.set(gridMinL, gridMinT, gridMaxR, gridMaxB);
        }
    }

    public static boolean canReuseKeyBinding(
            x0 prevAction, x0 nextAction,
            String prevLbl, String nextLbl,
            String prevHint, String nextHint,
            String prevSlot, String nextSlot,
            int prevRow, int nextRow,
            boolean prevKeepIcon, boolean nextKeepIcon) {
        if (prevAction != nextAction || prevRow != nextRow || prevKeepIcon != nextKeepIcon) {
            return false;
        }
        String pl = prevLbl != null ? prevLbl : "";
        String nl = nextLbl != null ? nextLbl : "";
        String ph = prevHint != null ? prevHint : "";
        String nh = nextHint != null ? nextHint : "";
        String ps = prevSlot != null ? prevSlot : "";
        String ns = nextSlot != null ? nextSlot : "";
        return pl.equals(nl) && ph.equals(nh) && ps.equals(ns);
    }

    private static KeyBinding updateOrCreateKeyBinding(
            View skv, x0 action, boolean forceAccent, String label, String hint, String slot, int rowIdx,
            float oL, float oT, float oR, float oB,
            float cL, float cT, float cR, float cB,
            boolean keepGraphicIcon) {
        String safeLbl = label != null ? label : "";
        String safeHint = hint != null ? hint : "";
        String safeSlot = slot != null ? slot : "";
        Object tag = skv.getTag(TAG_KEY_BINDING);
        KeyBinding kb = (tag instanceof KeyBinding) ? (KeyBinding) tag : null;

        if (kb != null && kb.bramsKey != null
                && kb.forceAccent == forceAccent
                && canReuseKeyBinding(
                        kb.action, action, kb.label, safeLbl, kb.hint, safeHint,
                        kb.slot, safeSlot, kb.rowIdx, rowIdx, kb.keepGraphicIcon, keepGraphicIcon)) {
            kb.bramsKey.b.set(oL, oT, oR, oB);
            kb.bramsKey.c.set(cL, cT, cR, cB);
            kb.bramsKey.e = safeSlot;
            kb.keepGraphicIcon = keepGraphicIcon;
            return kb;
        }

        if (kb == null) {
            kb = new KeyBinding();
            skv.setTag(TAG_KEY_BINDING, kb);
        }
        com.brams.orig.P1.O0 prev = kb.bramsKey;
        // Digits and symbols both use the plain hint slot: the renderer draws its other ("symbol") slot
        // 1.4x larger in semi-bold, which made corner symbols much bigger than on the other themes.
        y0 def = new y0(action, safeLbl, 1.0f, Collections.emptyList(),
                safeHint.isEmpty() ? null : safeHint, forceAccent, null, null, 0);
        RectF outerRect = new RectF(oL, oT, oR, oB);
        RectF capRect = new RectF(cL, cT, cR, cB);
        com.brams.orig.P1.O0 next = new com.brams.orig.P1.O0(def, outerRect, capRect, rowIdx);
        next.e = slot;
        if (prev != null) {
            next.k = prev.k;
            next.l = prev.l;
            next.m = prev.m;
            next.n = prev.n;
            next.o = prev.o;
            next.p = prev.p;
            for (int p = 0; p < 16; p++) {
                if (sPtrKey[p] == prev) {
                    sPtrKey[p] = next;
                    if (sPtrU0[p] != null) sPtrU0[p].b = next;
                }
            }
        }
        kb.bramsKey = next;
        kb.action = action;
        kb.forceAccent = forceAccent;
        kb.label = safeLbl;
        kb.hint = safeHint;
        kb.slot = slot;
        kb.rowIdx = rowIdx;
        kb.keepGraphicIcon = keepGraphicIcon;
        return kb;
    }

    private static TextView findSecondaryHint(View v, TextView mainTv) {
        if (!(v instanceof ViewGroup)) return null;
        ViewGroup vg = (ViewGroup) v;
        for (int i = 0, n = vg.getChildCount(); i < n; i++) {
            View c = vg.getChildAt(i);
            if (c == null || c.getVisibility() != View.VISIBLE) continue;
            if (c instanceof TextView && c != mainTv) {
                if (BramsPrefs.hasNonBlankText(((TextView) c).getText())) return (TextView) c;
            } else if (c instanceof ViewGroup) {
                TextView sub = findSecondaryHint(c, mainTv);
                if (sub != null) return sub;
            }
        }
        return null;
    }

    private static ImageView findFirstVisibleIcon(View v) {
        if (v instanceof ImageView) {
            ImageView iv = (ImageView) v;
            return (iv.getVisibility() == View.VISIBLE && iv.getDrawable() != null) ? iv : null;
        }
        if (!(v instanceof ViewGroup)) return null;
        ViewGroup vg = (ViewGroup) v;
        for (int i = 0, n = vg.getChildCount(); i < n; i++) {
            ImageView hit = findFirstVisibleIcon(vg.getChildAt(i));
            if (hit != null) return hit;
        }
        return null;
    }

    // Idempotent View styling helpers: NEVER call setTextColor / setColorFilter / setBackgroundColor
    // when already applied, eliminating the 60/120Hz self-invalidation loop inside dispatchDraw!
    private static void setTextColorIfChanged(TextView tv, int col) {
        Object cur = tv.getTag(TAG_APPLIED_TXT_COL);
        if (cur instanceof Integer && ((Integer) cur).intValue() == col && tv.getCurrentTextColor() == col) {
            return;
        }
        if (tv.getTag(TAG_ORIG_CSL) == null && tv.getTextColors() != null) {
            tv.setTag(TAG_ORIG_CSL, tv.getTextColors());
        }
        tv.setTag(TAG_APPLIED_TXT_COL, Integer.valueOf(col));
        tv.setTextColor(col);
    }

    private static void setHintColorIfChanged(EditText et, int col) {
        Object cur = et.getTag(TAG_APPLIED_HINT_COL);
        if (cur instanceof Integer && ((Integer) cur).intValue() == col) {
            return;
        }
        et.setTag(TAG_APPLIED_HINT_COL, Integer.valueOf(col));
        et.setHintTextColor(col);
    }

    private static void setIconTintIfChanged(ImageView iv, int col) {
        Object cur = iv.getTag(TAG_APPLIED_ICON_TINT);
        if (cur instanceof Integer && ((Integer) cur).intValue() == col && iv.getColorFilter() != null) {
            return;
        }
        iv.setTag(TAG_APPLIED_ICON_TINT, Integer.valueOf(col));
        iv.setColorFilter(col, PorterDuff.Mode.SRC_IN);
    }

    private static void setBgColorIfChanged(View v, int col) {
        Object cur = v.getTag(TAG_APPLIED_BG_COL);
        if (cur instanceof Integer && ((Integer) cur).intValue() == col && v.getBackground() instanceof ColorDrawable) {
            return;
        }
        v.setTag(TAG_APPLIED_BG_COL, Integer.valueOf(col));
        v.setBackgroundColor(col);
    }

    /** Part of the cap (from its top) that the comma key's small emoji icon is centred in. */
    private static final float SMALL_TOP_ICON_AREA = 0.60f;

    private static void setSoftKeyInnerVisibility(ViewGroup vg, boolean keepIcon, ImageView allowedIcon, int tintCol) {
        vg.setTag(TAG_BRAMS_MUTATED, Boolean.TRUE);
        for (int i = 0, n = vg.getChildCount(); i < n; i++) {
            View c = vg.getChildAt(i);
            if (c == null) continue;
            if (c instanceof TextView) {
                if (c.getAlpha() != 0f) c.setAlpha(0f);
            } else if (c instanceof ImageView) {
                if (keepIcon && c == allowedIcon) {
                    if (c.getAlpha() != 1f) c.setAlpha(1f);
                    setIconTintIfChanged((ImageView) c, tintCol | 0xFF000000);
                } else {
                    if (c.getAlpha() != 0f) c.setAlpha(0f);
                    if (c.getTranslationX() != 0f) c.setTranslationX(0f);
                    if (c.getTranslationY() != 0f) c.setTranslationY(0f);
                }
            } else if (c instanceof ViewGroup) {
                if (c.getBackground() != null) c.setBackground(null);
                if (Build.VERSION.SDK_INT >= 23 && c.getForeground() != null) c.setForeground(null);
                setSoftKeyInnerVisibility((ViewGroup) c, keepIcon, allowedIcon, tintCol);
            } else {
                if (c.getBackground() != null) c.setBackground(null);
            }
        }
    }

    private static void restoreSoftKeyInnerAlpha(ViewGroup vg) {
        for (int i = 0, n = vg.getChildCount(); i < n; i++) {
            View c = vg.getChildAt(i);
            if (c == null) continue;
            if ((c instanceof TextView) || (c instanceof ImageView)) {
                if (c.getAlpha() == 0f) c.setAlpha(1f);
                if (c.getTranslationX() != 0f) c.setTranslationX(0f);
                if (c.getTranslationY() != 0f) c.setTranslationY(0f);
            } else if (c instanceof ViewGroup) {
                restoreSoftKeyInnerAlpha((ViewGroup) c);
            }
        }
    }

    private static void syncGraphicIconSuppression(ArrayList<View> keys, boolean suppress) {
        for (int i = 0, n = keys.size(); i < n; i++) {
            View skv = keys.get(i);
            if (!(skv instanceof ViewGroup)) continue;
            Object tag = skv.getTag(TAG_KEY_BINDING);
            if (!(tag instanceof KeyBinding)) continue;
            KeyBinding kb = (KeyBinding) tag;
            if (!kb.keepGraphicIcon) continue;
            float alpha = suppress ? 0f : 1f;
            if (kb.cachedIconIv != null) kb.cachedIconIv.setAlpha(alpha);
        }
    }

    // =========================================================================
    // 4. TOUCH FORWARDING INTO BRAMS P1.a1 (y1 & D1)
    // =========================================================================

    public static void onKeyTouchDown(View inputView, int pointerId, View softKeyView) {
        BramsCanvasView bv = sLiveCanvas;
        if (bv == null || softKeyView == null) return;
        int slot = (pointerId >= 0 && pointerId < 16) ? pointerId : 0;
        Object tag = softKeyView.getTag(TAG_KEY_BINDING);
        if (!(tag instanceof KeyBinding)) return;
        com.brams.orig.P1.O0 bk = ((KeyBinding) tag).bramsKey;
        if (bk == null) return;

        synchronized (BRAMS_RENDER_LOCK) {
            if (sPtrKey[slot] != null && sPtrKey[slot] != bk) {
                bv.D1(sPtrKey[slot]);
            }
            U0 u0 = sPtrU0[slot];
            if (u0 == null) {
                u0 = new U0(slot);
                sPtrU0[slot] = u0;
            }
            sPtrKey[slot] = bk;
            bv.y1(u0, bk);
        }
        bv.wakeUp();
        if (inputView != null) inputView.invalidate();
    }

    public static void onKeyTouchMove(View inputView, int pointerId, float x, float y) {
        if (isLockedSpaceGesturePointer(pointerId)) {
            return;
        }
        BramsCanvasView bv = sLiveCanvas;
        if (bv == null || inputView == null) return;
        int slot = (pointerId >= 0 && pointerId < 16) ? pointerId : 0;
        com.brams.orig.P1.O0 cur = sPtrKey[slot];
        if (cur == null) return;
        // O(1) fast path: 99% of high-rate ACTION_MOVE samples stay inside the currently pressed key's outer bounds!
        if (sCachedChL != Integer.MIN_VALUE && cur.b != null
                && cur.b.contains(x - sCachedChL, y - sCachedChT)) {
            return;
        }
        View hit = BramsPrefs.findSoftKeyAt(inputView, x, y);
        com.brams.orig.P1.O0 hitBk = null;
        if (hit != null) {
            Object tag = hit.getTag(TAG_KEY_BINDING);
            if (tag instanceof KeyBinding) hitBk = ((KeyBinding) tag).bramsKey;
        }
        if (hitBk != cur) {
            synchronized (BRAMS_RENDER_LOCK) {
                bv.D1(cur);
                sPtrKey[slot] = null;
                if (hitBk != null) {
                    U0 u0 = sPtrU0[slot];
                    if (u0 == null) {
                        u0 = new U0(slot);
                        sPtrU0[slot] = u0;
                    }
                    sPtrKey[slot] = hitBk;
                    bv.y1(u0, hitBk);
                }
            }
            bv.wakeUp();
            inputView.invalidate();
        }
    }

    public static void onKeyTouchUp(View inputView, int pointerId) {
        int slot = (pointerId >= 0 && pointerId < 16) ? pointerId : 0;
        com.brams.orig.P1.O0 cur = sPtrKey[slot];
        sPtrKey[slot] = null;
        BramsCanvasView bv = sLiveCanvas;
        if (cur != null && bv != null) {
            synchronized (BRAMS_RENDER_LOCK) {
                bv.D1(cur);
            }
            bv.wakeUp();
            if (inputView != null) inputView.invalidate();
        }
    }

    public static void onKeyTouchCancelAll(View inputView) {
        BramsCanvasView bv = sLiveCanvas;
        if (bv == null) return;
        synchronized (BRAMS_RENDER_LOCK) {
            for (int i = 0; i < 16; i++) {
                if (sPtrKey[i] != null) {
                    bv.D1(sPtrKey[i]);
                    sPtrKey[i] = null;
                }
            }
        }
        if (inputView != null) inputView.invalidate();
    }

    // =========================================================================
    // 5. HEADER, UTILITY PANELS, LONG-PRESS POPUPS & SYSTEM NAV BAR
    // =========================================================================

    private static void stripKeyViewWrapper(View skv) {
        skv.setTag(TAG_BRAMS_MUTATED, Boolean.TRUE);
        if (skv.getBackground() != null) skv.setBackground(null);
        if (Build.VERSION.SDK_INT >= 23 && skv.getForeground() != null) skv.setForeground(null);
        if (Build.VERSION.SDK_INT >= 21 && skv.getClipToOutline()) skv.setClipToOutline(false);
        View p = (skv.getParent() instanceof View) ? (View) skv.getParent() : null;
        if (p != null) {
            p.setTag(TAG_BRAMS_MUTATED, Boolean.TRUE);
            View gp = (p.getParent() instanceof View) ? (View) p.getParent() : null;
            if (gp != null) gp.setTag(TAG_BRAMS_MUTATED, Boolean.TRUE);
        }
    }

    private static void stripStockContainers(ViewGroup root, ViewGroup cur, int depth) {
        if (depth > 10) return;
        if (cur == root) {
            if (root.getBackground() != null) {
                root.setBackground(null);
            }
            if (Build.VERSION.SDK_INT >= 23
                    && shouldStripContainerForeground(false, false, root.getForeground() != null)) {
                saveOrigFgOnce(root, root.getForeground());
                root.setTag(TAG_BRAMS_MUTATED, Boolean.TRUE);
                root.setForeground(null);
            }
        }
        int rootW = root.getWidth();
        for (int i = 0, n = cur.getChildCount(); i < n; i++) {
            View c = cur.getChildAt(i);
            if (c == null || BramsPrefs.isSoftKeyView(c)) continue;
            if (GBramsSuggestionBar.isOwnedSuggestionBarView(c.getTag())) continue;
            if (c instanceof EditText
                    || isTranslateBoxView(c.getId(), c.getTag())
                    || isTranslateHeaderRoot(c.getId(), c.getTag())) {
                continue;
            }
            if (!(c instanceof TextView) && !(c instanceof ImageView)) {
                String cls = c.getClass().getName();
                boolean isCard = cls.endsWith("CardView");
                if (isCard) continue;
                if (Build.VERSION.SDK_INT >= 23
                        && shouldStripContainerForeground(false, false, c.getForeground() != null)) {
                    saveOrigFgOnce(c, c.getForeground());
                    c.setTag(TAG_BRAMS_MUTATED, Boolean.TRUE);
                    c.setForeground(null);
                }
                Drawable bg = c.getBackground();
                if (bg != null
                        && !GBramsRamblerWave.isWave(bg)
                        && !GBramsWritingTools.isCard(bg)
                        && !(bg instanceof HeaderPillDrawable)
                        && !(bg instanceof PopupCapDrawable)
                        && !(bg instanceof HeaderBoxDrawable)
                        && !(bg instanceof HeaderBackdropDrawable)) {
                    if ((c instanceof ViewGroup) || (bg instanceof ColorDrawable) || (rootW > 0 && c.getWidth() >= rootW * 0.65f)) {
                        c.setBackground(null);
                    }
                }
            }
            if (c instanceof ViewGroup && !(c instanceof TextView)) {
                stripStockContainers(root, (ViewGroup) c, depth + 1);
            }
        }
    }

    private static void saveOrigFgOnce(View v, Drawable curFg) {
        if (v.getTag(TAG_ORIG_FG) == null) {
            v.setTag(TAG_ORIG_FG, curFg != null ? curFg : NULL_BG_SENTINEL);
        }
    }

    private static void saveOrigBgOnce(View v, Drawable curBg) {
        if (v.getTag(TAG_ORIG_BG) == null
                && !LiquidBridge.isLiquidOwnedDrawable(curBg)
                && !(curBg instanceof HeaderPillDrawable)
                && !(curBg instanceof PopupCapDrawable)
                && !(curBg instanceof HeaderBoxDrawable)
                && !(curBg instanceof HeaderBackdropDrawable)) {
            v.setTag(TAG_ORIG_BG, curBg != null ? curBg : NULL_BG_SENTINEL);
        }
    }

    private static void styleEditTextWithOpaqueBox(EditText et, q0 pal, int boxFill, int boxTxt) {
        et.setTag(TAG_BRAMS_MUTATED, Boolean.TRUE);
        if (et.getAlpha() < 0.99f) {
            et.setAlpha(1.0f);
        }
        if (Build.VERSION.SDK_INT >= 23 && et.getForeground() != null) {
            et.setForeground(null);
        }
        Drawable etBg = et.getBackground();
        if (!(etBg instanceof HeaderBoxDrawable)) {
            saveOrigBgOnce(et, etBg);
            et.setBackground(new HeaderBoxDrawable(et));
        }
        setTextColorIfChanged(et, boxTxt);
        setHintColorIfChanged(et, resolveTranslateHintColor(boxTxt, boxFill));
        et.setHighlightColor((pal.k & 0x00FFFFFF) | 0x55000000);
    }

    private static void styleHeaderNode(
            View c, ViewGroup parentVg, q0 pal, float dp, boolean hideDividers, int depth) {
        if (c == null || depth > 12) return;
        if (GBramsSuggestionBar.isOwnedSuggestionBarView(c.getTag())) return;
        boolean insideBox = parentVg != null && isTranslateBoxView(parentVg.getId(), parentVg.getTag());
        int boxFill = resolveTranslateBoxFillColor(pal);
        int boxTxt = resolveTranslateBoxTextColor(pal, boxFill);
        int txtCol = insideBox ? boxTxt : (H1.b(pal) | 0xFF000000);
        int iconCol = insideBox ? boxTxt : (pal.r | 0xFF000000);

        if (BramsPrefs.isSoftKeyView(c)) {
            c.setTag(TAG_BRAMS_MUTATED, Boolean.TRUE);
            if (c instanceof ViewGroup) restoreSoftKeyInnerAlpha((ViewGroup) c);
            if (Build.VERSION.SDK_INT >= 23 && c.getForeground() != null) c.setForeground(null);
            boolean alwaysSubtle = isTranslateLanguagePill(c.getId(), c.getTag());
            Drawable curBg = c.getBackground();
            if (!(curBg instanceof HeaderPillDrawable)
                    || ((HeaderPillDrawable) curBg).alwaysSubtle != alwaysSubtle) {
                saveOrigBgOnce(c, curBg);
                c.setBackground(new HeaderPillDrawable(c, alwaysSubtle));
            }
            int pillTxt = alwaysSubtle ? boxTxt : txtCol;
            int pillIcon = alwaysSubtle ? boxTxt : iconCol;
            if (c instanceof ViewGroup) {
                styleHeaderInnerSoftKey(
                        (ViewGroup) c, pillTxt, pillIcon, BramsPrefs.isCandidate(c), hideDividers);
            }
            return;
        }

        if (isTranslateHeaderRoot(c.getId(), c.getTag())) {
            c.setTag(TAG_BRAMS_MUTATED, Boolean.TRUE);
            if (c.getAlpha() < 0.99f) c.setAlpha(1.0f);
            Drawable curBg = c.getBackground();
            if (!(curBg instanceof HeaderBackdropDrawable)) {
                saveOrigBgOnce(c, curBg);
                c.setBackground(new HeaderBackdropDrawable(c));
            }
            if (c instanceof ViewGroup) {
                styleHeaderTree((ViewGroup) c, pal, dp, hideDividers, depth + 1);
            }
            return;
        }

        if (isTranslateBoxView(c.getId(), c.getTag())) {
            c.setTag(TAG_BRAMS_MUTATED, Boolean.TRUE);
            if (c.getAlpha() < 0.99f) c.setAlpha(1.0f);
            Drawable curBg = c.getBackground();
            if (!(curBg instanceof HeaderBoxDrawable)) {
                saveOrigBgOnce(c, curBg);
                c.setBackground(new HeaderBoxDrawable(c));
            }
            if (c instanceof ImageView) {
                ImageView iv = (ImageView) c;
                if (c.getTag(TAG_ORIG_IMG_ALPHA) == null) {
                    c.setTag(TAG_ORIG_IMG_ALPHA, Integer.valueOf(iv.getImageAlpha()));
                }
                if (iv.getImageAlpha() != 0) iv.setImageAlpha(0);
                if (iv.getColorFilter() != null) iv.setColorFilter(null);
            }
            if (c instanceof ViewGroup) {
                styleHeaderTree((ViewGroup) c, pal, dp, hideDividers, depth + 1);
            }
            return;
        }

        if (c instanceof EditText) {
            styleEditTextWithOpaqueBox((EditText) c, pal, boxFill, boxTxt);
            return;
        }

        if (BramsPrefs.isSuggestionDividerView(c, false)) {
            if (c instanceof ImageView && !hideDividers) {
                setIconTintIfChanged((ImageView) c, iconCol);
            }
            BramsPrefs.applySuggestionDividerVisibility(c, hideDividers);
            return;
        }

        if (c instanceof TextView) {
            TextView tv = (TextView) c;
            setTextColorIfChanged(tv, txtCol);
            BramsPrefs.applyTypefaceIfChanged(
                    tv, BramsResContext.resolveKeyboardTypeface(tv.getContext(), sSystemFont, 500));
            Drawable bg = c.getBackground();
            if (bg != null && !(bg instanceof HeaderPillDrawable)) {
                saveOrigBgOnce(c, bg);
                c.setBackground(new HeaderPillDrawable(c, true));
            }
        } else if (c instanceof ImageView) {
            setIconTintIfChanged((ImageView) c, iconCol);
        } else if (c instanceof ViewGroup) {
            Drawable bg = c.getBackground();
            if (bg != null
                    && !GBramsRamblerWave.isWave(bg)
                        && !GBramsWritingTools.isCard(bg)
                    && !(bg instanceof HeaderPillDrawable)
                    && !(bg instanceof HeaderBoxDrawable)
                    && !(bg instanceof HeaderBackdropDrawable)) {
                int pW = parentVg != null ? parentVg.getWidth() : 0;
                if (c.getVisibility() == View.VISIBLE && c.getHeight() > 0 && c.getHeight() <= 40f * dp
                        && pW > 0 && c.getWidth() < pW * 0.65f) {
                    saveOrigBgOnce(c, bg);
                    c.setBackground(new HeaderPillDrawable(c, true));
                } else if (bg instanceof ColorDrawable || (c.getVisibility() == View.VISIBLE && c.getHeight() > 0)) {
                    c.setBackground(null);
                }
            }
            styleHeaderTree((ViewGroup) c, pal, dp, hideDividers, depth + 1);
        }
    }

    private static void styleHeaderTree(ViewGroup vg, q0 pal, float dp, boolean hideDividers, int depth) {
        if (depth > 12) return;
        vg.setTag(TAG_BRAMS_MUTATED, Boolean.TRUE);
        for (int i = 0, n = vg.getChildCount(); i < n; i++) {
            styleHeaderNode(vg.getChildAt(i), vg, pal, dp, hideDividers, depth);
        }
    }

    private static void styleHeaderInnerSoftKey(ViewGroup vg, int txtCol, int iconCol) {
        styleHeaderInnerSoftKey(vg, txtCol, iconCol, false, false);
    }

    private static void styleHeaderInnerSoftKey(
            ViewGroup vg, int txtCol, int iconCol, boolean insideCandidate, boolean hideDividers) {
        for (int i = 0, n = vg.getChildCount(); i < n; i++) {
            View c = vg.getChildAt(i);
            if (c == null) continue;
            if (BramsPrefs.isSuggestionDividerView(c, insideCandidate)) {
                if (c instanceof ImageView && !hideDividers) {
                    setIconTintIfChanged((ImageView) c, iconCol);
                }
                BramsPrefs.applySuggestionDividerVisibility(c, hideDividers);
                continue;
            }
            if (c instanceof TextView) {
                TextView tv = (TextView) c;
                if (c.getAlpha() == 0f) c.setAlpha(1f);
                setTextColorIfChanged(tv, txtCol);
                Typeface curTf = tv.getTypeface();
                int w = (curTf != null && curTf.isBold()) ? 600 : 500;
                BramsPrefs.applyTypefaceIfChanged(
                        tv, BramsResContext.resolveKeyboardTypeface(tv.getContext(), sSystemFont, w));
            } else if (c instanceof ImageView) {
                if (c.getAlpha() == 0f) c.setAlpha(1f);
                if (c.getTranslationX() != 0f) c.setTranslationX(0f);
                if (c.getTranslationY() != 0f) c.setTranslationY(0f);
                setIconTintIfChanged((ImageView) c, iconCol);
            } else if (c instanceof ViewGroup) {
                if (c.getBackground() != null && !GBramsWritingTools.isCard(c.getBackground())) c.setBackground(null);
                styleHeaderInnerSoftKey((ViewGroup) c, txtCol, iconCol, insideCandidate, hideDividers);
            }
        }
    }

    private static void styleUtilityPanelTree(ViewGroup vg, q0 pal, int depth) {
        if (depth > 10) return;
        vg.setTag(TAG_BRAMS_MUTATED, Boolean.TRUE);
        int txtCol = H1.b(pal) | 0xFF000000;
        int iconCol = pal.r | 0xFF000000;
        int boxFill = resolveTranslateBoxFillColor(pal);
        int boxTxt = resolveTranslateBoxTextColor(pal, boxFill);

        for (int i = 0, n = vg.getChildCount(); i < n; i++) {
            View c = vg.getChildAt(i);
            if (c == null) continue;
            if (GBramsToolsPanelSkin.isToolsPanelClassName(c.getClass().getName())) {
                // Tools screen: theme-coloured tiles instead of stock Gboard plates.
                GBramsToolsPanelSkin.apply(c, new GBramsToolsPanelSkin.Colors(
                        boxFill, 0, boxTxt, boxTxt, -1f));
                continue;
            }
            if (c instanceof ViewGroup && BramsPrefs.isSoftKeyView(c)) {
                restoreSoftKeyInnerAlpha((ViewGroup) c);
            }
            if (isTranslateBoxView(c.getId(), c.getTag())) {
                c.setTag(TAG_BRAMS_MUTATED, Boolean.TRUE);
                if (c.getAlpha() < 0.99f) c.setAlpha(1.0f);
                Drawable curBg = c.getBackground();
                if (!(curBg instanceof HeaderBoxDrawable)) {
                    saveOrigBgOnce(c, curBg);
                    c.setBackground(new HeaderBoxDrawable(c));
                }
                if (c instanceof ImageView) {
                    ImageView iv = (ImageView) c;
                    if (c.getTag(TAG_ORIG_IMG_ALPHA) == null) {
                        c.setTag(TAG_ORIG_IMG_ALPHA, Integer.valueOf(iv.getImageAlpha()));
                    }
                    if (iv.getImageAlpha() != 0) iv.setImageAlpha(0);
                    if (iv.getColorFilter() != null) iv.setColorFilter(null);
                }
                if (c instanceof ViewGroup) {
                    styleUtilityPanelTree((ViewGroup) c, pal, depth + 1);
                }
                continue;
            }
            if (c instanceof EditText) {
                styleEditTextWithOpaqueBox((EditText) c, pal, boxFill, boxTxt);
                continue;
            }
            if (c.getVisibility() != View.VISIBLE) continue;
            if (c instanceof TextView) {
                TextView tv = (TextView) c;
                CharSequence cs = tv.getText();
                if (cs != null && cs.length() > 0 && Character.getType(Character.codePointAt(cs, 0)) != Character.OTHER_SYMBOL) {
                    setTextColorIfChanged(tv, txtCol);
                    BramsPrefs.applyTypefaceIfChanged(
                            tv, BramsResContext.resolveKeyboardTypeface(tv.getContext(), sSystemFont, 500));
                }
            } else if (c instanceof ImageView) {
                float dp = c.getResources().getDisplayMetrics().density;
                if (c.getWidth() <= 44f * dp && c.getHeight() <= 44f * dp) {
                    String cls = c.getClass().getName();
                    if (!cls.contains("Sticker") && !cls.contains("Gif")) {
                        setIconTintIfChanged((ImageView) c, iconCol);
                    }
                }
            } else if (c instanceof ViewGroup) {
                Drawable bg = c.getBackground();
                if (bg instanceof ColorDrawable && !c.getClass().getName().endsWith("CardView")) {
                    c.setBackground(null);
                }
                styleUtilityPanelTree((ViewGroup) c, pal, depth + 1);
            }
        }
    }

    public static boolean shouldInvalidateBodySyncOnBind(
            boolean inPopupOrFloating, boolean hadKeyBinding, boolean hadBramsMutated) {
        return !inPopupOrFloating && (hadKeyBinding || hadBramsMutated);
    }

    public static void onSoftKeyBind(View skv) {
        if (skv == null) return;
        skv.setTag(BramsPrefs.TAG_KIND_CACHE, null);
        Context ctx = skv.getContext();
        ensurePrefs(ctx);
        boolean inPopup = BramsPrefs.inPopupOrFloating(skv);
        if (inPopup) {
            q0 pal = getActiveBramsPalette(ctx);
            if (pal == null) return;
            skv.setTag(TAG_BRAMS_MUTATED, Boolean.TRUE);
            if (Build.VERSION.SDK_INT >= 23 && skv.getForeground() != null) skv.setForeground(null);
            if (!(skv.getBackground() instanceof PopupCapDrawable)) {
                skv.setBackground(new PopupCapDrawable(skv));
            }
            if (skv instanceof ViewGroup) {
                restoreSoftKeyInnerAlpha((ViewGroup) skv);
                boolean sel = skv.isPressed() || skv.isSelected();
                int leg = (sel ? pal.o : pal.x) | 0xFF000000;
                styleHeaderInnerSoftKey((ViewGroup) skv, leg, leg);
            }
        } else if (shouldInvalidateBodySyncOnBind(
                false, skv.getTag(TAG_KEY_BINDING) != null, skv.getTag(TAG_BRAMS_MUTATED) != null)) {
            sCachedSyncGen = -1;
            sCachedHdrStamp = 0;
            sCachedTopHdrStamp = 0;
            wakeLiveCanvas();
            View liveIv = sActiveInputViewRef != null ? sActiveInputViewRef.get() : null;
            if (liveIv != null) {
                liveIv.invalidate();
            }
        } else if (BramsPrefs.inHeader(skv)) {
            sCachedHdrStamp = 0;
            sCachedTopHdrStamp = 0;
        }
    }

    private static boolean hasFocusedEditSibling(View v) {
        if (v == null || !(v.getParent() instanceof ViewGroup)) return false;
        ViewGroup p = (ViewGroup) v.getParent();
        for (int i = 0, n = p.getChildCount(); i < n; i++) {
            View ch = p.getChildAt(i);
            if (ch instanceof EditText && (ch.isFocused() || ch.isActivated())) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasVisibleStyledEditSibling(View v) {
        if (v == null || !(v.getParent() instanceof ViewGroup)) return false;
        ViewGroup p = (ViewGroup) v.getParent();
        for (int i = 0, n = p.getChildCount(); i < n; i++) {
            View ch = p.getChildAt(i);
            if (ch != v && ch instanceof EditText
                    && ch.getVisibility() == View.VISIBLE
                    && ch.getWidth() > 2 && ch.getHeight() > 2
                    && ch.getBackground() instanceof HeaderBoxDrawable) {
                return true;
            }
        }
        return false;
    }

    private static final class HeaderBackdropDrawable extends Drawable {
        private final View view;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private final RectF rectF = new RectF();
        private final float[] radii = new float[8];

        HeaderBackdropDrawable(View view) {
            this.view = view;
        }

        @Override
        public void draw(Canvas canvas) {
            q0 pal = getActiveBramsPalette(view.getContext());
            if (pal == null) return;
            Rect b = getBounds();
            if (b.width() <= 0 || b.height() <= 0) return;
            float dp = view.getResources().getDisplayMetrics().density;
            int col = resolveHeaderBackdropColor(pal, sThemeMode);
            float rawTopR = sTopRadiusDp * dp;
            BramsCanvasView live = sLiveCanvas;
            float clampedTopR = (rawTopR > 0.5f && live != null) ? live.J1(0f) : rawTopR;
            float topR = resolveUnifiedTopCornerRadiusPx(rawTopR, clampedTopR);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(col);
            if (topR > 0.5f && view.getTop() <= Math.round(4f * dp)) {
                radii[0] = radii[1] = radii[2] = radii[3] = topR;
                radii[4] = radii[5] = radii[6] = radii[7] = 0f;
                rectF.set(b.left, b.top, b.right, b.bottom);
                path.reset();
                path.addRoundRect(rectF, radii, Path.Direction.CW);
                canvas.drawPath(path, paint);
            } else {
                canvas.drawRect(b, paint);
            }
        }

        @Override public void setAlpha(int alpha) {}
        @Override public void setColorFilter(ColorFilter cf) {}
        @Override public int getOpacity() { return sTopRadiusDp > 0 ? PixelFormat.TRANSLUCENT : PixelFormat.OPAQUE; }
    }

    private static final class HeaderBoxDrawable extends Drawable {
        private final View view;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        HeaderBoxDrawable(View view) {
            this.view = view;
        }

        @Override
        public void draw(Canvas canvas) {
            q0 pal = getActiveBramsPalette(view.getContext());
            if (pal == null) return;
            Rect b = getBounds();
            if (b.width() <= 2 || b.height() <= 2) return;
            boolean isQueryHolder = isTranslateQueryHolderBg(view.getId(), view.getTag());
            if (shouldSkipSiblingQueryHolderDraw(isQueryHolder, hasVisibleStyledEditSibling(view))) {
                return;
            }
            float dp = view.getResources().getDisplayMetrics().density;
            boolean active = view.isActivated() || view.isFocused() || hasFocusedEditSibling(view);
            int fill = resolveTranslateBoxFillColor(pal);
            int stroke = resolveTranslateBoxStrokeColor(pal, fill, active);

            if (view instanceof EditText) {
                EditText et = (EditText) view;
                int wantTxt = resolveTranslateBoxTextColor(pal, fill);
                int wantHint = resolveTranslateHintColor(wantTxt, fill);
                if (et.getCurrentTextColor() != wantTxt) {
                    setTextColorIfChanged(et, wantTxt);
                }
                ColorStateList hintCsl = et.getHintTextColors();
                if (hintCsl == null || hintCsl.getDefaultColor() != wantHint) {
                    et.setTag(TAG_APPLIED_HINT_COL, Integer.valueOf(wantHint));
                    et.setHintTextColor(wantHint);
                }
            }

            float inset = 1.0f * dp;
            float r = Math.min(b.height() * 0.34f, 12f * dp);

            paint.setStyle(Paint.Style.FILL);
            paint.setColor(fill);
            canvas.drawRoundRect(b.left + inset, b.top + inset, b.right - inset, b.bottom - inset, r, r, paint);

            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth((active ? 1.35f : 0.9f) * dp);
            paint.setColor(stroke);
            canvas.drawRoundRect(b.left + inset, b.top + inset, b.right - inset, b.bottom - inset, r, r, paint);
        }

        @Override public void setAlpha(int alpha) {}
        @Override public void setColorFilter(ColorFilter cf) {}
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
        @Override public boolean isStateful() { return true; }
        @Override protected boolean onStateChange(int[] state) { invalidateSelf(); return true; }
    }

    private static final class HeaderPillDrawable extends Drawable {
        private final View view;
        final boolean alwaysSubtle;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        HeaderPillDrawable(View view, boolean alwaysSubtle) {
            this.view = view;
            this.alwaysSubtle = alwaysSubtle;
        }

        @Override
        public void draw(Canvas canvas) {
            boolean active = view.isPressed() || view.isSelected();
            if (!active && !alwaysSubtle) return;
            q0 pal = getActiveBramsPalette(view.getContext());
            if (pal == null) return;
            Rect b = getBounds();
            float dp = view.getResources().getDisplayMetrics().density;
            float r = Math.min(b.height() * 0.48f, 16f * dp);
            int subtleFill = resolveTranslateBoxFillColor(pal);
            paint.setColor(active ? d.F(0.22f, pal.b, pal.k) : subtleFill);
            float inset = alwaysSubtle ? (1f * dp) : (3f * dp);
            canvas.drawRoundRect(b.left + inset, b.top + inset, b.right - inset, b.bottom - inset, r, r, paint);
        }

        @Override public void setAlpha(int alpha) {}
        @Override public void setColorFilter(ColorFilter cf) {}
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
        @Override public boolean isStateful() { return true; }
        @Override protected boolean onStateChange(int[] state) { invalidateSelf(); return true; }
    }

    private static final class PopupCapDrawable extends Drawable {
        private final View view;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private Boolean lastSelState;
        private q0 lastPal;

        PopupCapDrawable(View view) { this.view = view; }

        private void syncInnerLegendIfNeeded(q0 pal, boolean sel) {
            if (!(view instanceof ViewGroup) || pal == null) return;
            if (lastPal == pal && lastSelState != null && lastSelState.booleanValue() == sel) return;
            lastPal = pal;
            lastSelState = Boolean.valueOf(sel);
            int leg = (sel ? pal.o : pal.x) | 0xFF000000;
            styleHeaderInnerSoftKey((ViewGroup) view, leg, leg);
        }

        @Override
        public void draw(Canvas canvas) {
            q0 pal = getActiveBramsPalette(view.getContext());
            if (pal == null) return;
            Rect b = getBounds();
            float dp = view.getResources().getDisplayMetrics().density;
            boolean sel = view.isPressed() || view.isSelected();
            paint.setColor((sel ? pal.k : pal.v) | 0xFF000000);
            float ix = 2f * dp;
            float r = 7f * dp;
            canvas.drawRoundRect(b.left + ix, b.top + ix, b.right - ix, b.bottom - ix, r, r, paint);
            syncInnerLegendIfNeeded(pal, sel);
        }

        @Override public void setAlpha(int alpha) {}
        @Override public void setColorFilter(ColorFilter cf) {}
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
        @Override public boolean isStateful() { return true; }
        @Override
        protected boolean onStateChange(int[] state) {
            q0 pal = getActiveBramsPalette(view.getContext());
            syncInnerLegendIfNeeded(pal, view.isPressed() || view.isSelected());
            invalidateSelf();
            return true;
        }
    }

    private static void syncImeNavigationBar(View inputView, q0 pal) {
        try {
            int navCol = resolveImeNavigationBarColor(pal, sThemeMode);
            View root = inputView.getRootView();
            if (root instanceof ViewGroup && root != inputView) {
                paintNavBarFrame((ViewGroup) root, navCol, 0);
            }
            Window win = BramsPrefs.findImeWindow(inputView);
            if (win != null) {
                View prevRoot = sLastNavRootRef != null ? sLastNavRootRef.get() : null;
                boolean winMismatch = (Build.VERSION.SDK_INT >= 21) && (win.getNavigationBarColor() != navCol);
                if (navCol == sLastNavColor && root == prevRoot && !winMismatch) return;
                win.setNavigationBarColor(navCol);
                if (Build.VERSION.SDK_INT >= 29) {
                    win.setNavigationBarContrastEnforced(false);
                }
                if (Build.VERSION.SDK_INT >= 28) {
                    win.setNavigationBarDividerColor(0);
                }
                View decor = win.getDecorView();
                if (decor != null && Build.VERSION.SDK_INT >= 26) {
                    int vis = decor.getSystemUiVisibility();
                    if (!pal.a && !"amoled".equals(sThemeMode)) {
                        vis |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
                    } else {
                        vis &= ~View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
                    }
                    decor.setSystemUiVisibility(vis);
                }
                sLastNavColor = navCol;
                sLastNavRootRef = root != null ? new WeakReference<View>(root) : null;
            }
        } catch (Throwable ignore) {}
    }

    private static void paintNavBarFrame(ViewGroup vg, int navCol, int depth) {
        if (depth > 5) return;
        for (int i = 0, n = vg.getChildCount(); i < n; i++) {
            View c = vg.getChildAt(i);
            if (c == null) continue;
            String cls = c.getClass().getName();
            if (cls.endsWith("NavigationBarFrame")) {
                setBgColorIfChanged(c, navCol);
                return;
            }
            if (c instanceof ViewGroup && !cls.endsWith(".InputView")) {
                paintNavBarFrame((ViewGroup) c, navCol, depth + 1);
            }
        }
    }

    // =========================================================================
    // 6. THREAD-SAFE, SINGLE-WORKER LIFO THUMBNAIL SNAPSHOT ENGINE
    // =========================================================================

    public static String buildThumbKey(String themeId, String modeStr, String shapeId, int widthPx) {
        int bucketW = Math.max(224, Math.min(320, (widthPx / 16) * 16));
        return themeId + "|" + modeStr + "|" + effectiveKeycapIdForTheme(themeId, shapeId) + "|" + bucketW;
    }

    public static Bitmap getCachedThumb(String key) {
        synchronized (sThumbCache) {
            return sThumbCache.get(key);
        }
    }

    private static void putCachedThumb(String key, Bitmap bmp) {
        if (bmp == null) return;
        synchronized (sThumbCache) {
            Bitmap old = sThumbCache.put(key, bmp);
            if (old != null) sThumbBytes -= old.getByteCount();
            sThumbBytes += bmp.getByteCount();
            while (sThumbBytes > MAX_THUMB_BYTES && !sThumbCache.isEmpty()) {
                String eldest = sThumbCache.keySet().iterator().next();
                Bitmap rem = sThumbCache.remove(eldest);
                if (rem != null) sThumbBytes -= rem.getByteCount();
            }
        }
    }

    private static Handler mainHandler() {
        Handler h = sMainHandler;
        if (h == null) {
            h = new Handler(Looper.getMainLooper());
            sMainHandler = h;
        }
        return h;
    }

    private static void ensureThumbWorkerLocked() {
        if (sThumbWorkerStarted) return;
        sThumbWorkerStarted = true;
        Thread t = new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND);
                } catch (Throwable ignore) {}
                while (true) {
                    ThumbTask task;
                    boolean hasMoreAfterPop;
                    synchronized (sThumbQueue) {
                        while (true) {
                            while (sThumbQueue.isEmpty()) {
                                try {
                                    sThumbQueue.wait(30_000L);
                                } catch (InterruptedException ie) {
                                    sThumbWorkerStarted = false;
                                    return;
                                }
                                if (sThumbQueue.isEmpty()) {
                                    sThumbWorkerStarted = false;
                                    return;
                                }
                            }
                            long deferWait = sThumbDeferUntilUptimeMs - SystemClock.uptimeMillis();
                            if (deferWait <= 0L) {
                                break;
                            }
                            try {
                                sThumbQueue.wait(Math.min(deferWait, 350L));
                            } catch (InterruptedException ie) {
                                sThumbWorkerStarted = false;
                                return;
                            }
                        }
                        // LIFO pop: render the most recently scrolled-into-view card first!
                        task = sThumbQueue.remove(sThumbQueue.size() - 1);
                        hasMoreAfterPop = !sThumbQueue.isEmpty();
                    }
                    try {
                        if (getCachedThumb(task.key) == null) {
                            Bitmap bmp = renderRealBramsThumbnail(
                                    task.appCtx, task.themeId, task.modeStr, task.shapeId, task.widthPx);
                            if (bmp != null) {
                                putCachedThumb(task.key, bmp);
                            }
                        }
                    } catch (Throwable ignore) {
                    } finally {
                        if (!task.callbacks.isEmpty()) {
                            final ArrayList<Runnable> cbs = task.callbacks;
                            mainHandler().post(new Runnable() {
                                @Override
                                public void run() {
                                    for (int i = 0, n = cbs.size(); i < n; i++) {
                                        Runnable r = cbs.get(i);
                                        if (r != null) r.run();
                                    }
                                }
                            });
                        }
                    }
                    // Yield 6ms between offscreen thumbnails so 120Hz UI frames never starve on BRAMS_RENDER_LOCK
                    if (hasMoreAfterPop) {
                        try {
                            Thread.sleep(6L);
                        } catch (InterruptedException ie) {
                            sThumbWorkerStarted = false;
                            return;
                        }
                    }
                }
            }
        }, "brams-thumb");
        t.setDaemon(true);
        t.start();
    }

    public static void requestThumbAsync(
            final Context ctx, final String themeId, final String modeStr,
            final String shapeId, final int widthPx, final Runnable onReadyUi) {
        final String key = buildThumbKey(themeId, modeStr, shapeId, widthPx);
        if (getCachedThumb(key) != null) {
            if (onReadyUi != null) onReadyUi.run();
            return;
        }
        final Context appCtx = ctx.getApplicationContext() != null ? ctx.getApplicationContext() : ctx;
        synchronized (sThumbQueue) {
            ensureThumbWorkerLocked();
            for (int i = sThumbQueue.size() - 1; i >= 0; i--) {
                ThumbTask existing = sThumbQueue.get(i);
                if (existing.key.equals(key)) {
                    if (onReadyUi != null && existing.callbacks.size() < 4) {
                        existing.callbacks.add(onReadyUi);
                    }
                    // Promote to top of LIFO stack
                    sThumbQueue.remove(i);
                    sThumbQueue.add(existing);
                    sThumbQueue.notifyAll();
                    return;
                }
            }
            if (sThumbQueue.size() >= MAX_PENDING_THUMBS) {
                // Drop oldest scrolled-past request so offscreen cards never waste CPU/RAM!
                sThumbQueue.remove(0);
            }
            sThumbQueue.add(new ThumbTask(appCtx, key, themeId, modeStr, shapeId, widthPx, onReadyUi));
            sThumbQueue.notifyAll();
        }
    }

    /**
     * Thread-safe, memory-bounded thumbnail renderer reusing a single offscreen P1.a1 instance
     * under BRAMS_RENDER_LOCK and evicting non-active S0 procedural textures immediately after draw!
     */
    public static Bitmap renderRealBramsThumbnail(
            Context ctx, String themeId, String modeStr, String shapeId, int widthPx) {
        synchronized (BRAMS_RENDER_LOCK) {
            Context bCtx = BramsResContext.wrap(ctx);
            q0 pal = resolveBramsPalette(ctx, themeId, modeStr);
            if (pal == null) return null;

            warmPaletteTexturesLocked(pal);

            a1 preview = sSharedThumbView;
            if (preview == null) {
                preview = new a1(bCtx, true);
                preview.setLayerType(View.LAYER_TYPE_NONE, null);
                g1.a.getClass();
                preview.setLayout(g1.B(false, false));
                preview.setPreviewToolbar(false);
                preview.setHeightPercent(80);
                preview.setSpaceLabel("Brams");
                sSharedThumbView = preview;
            }

            syncBramsTypefaces(ctx, preview, sSystemFont);
            preview.setThemeWave(false);
            preview.W4 = null;
            preview.l0 = null;
            preview.setPalette(pal);

            String effShape = effectiveKeycapIdForTheme(themeId, shapeId);
            W.j.getClass();
            W wObj = com.brams.orig.Q2.d.q(effShape);
            if (wObj != null) preview.setCapShape(wObj);

            preview.setRgbMode("supimpa".equals(themeId) ? "cycle" : "off");
            preview.setBacklight(0.5f);
            preview.setCopperWear("eanasir".equals(themeId));
            preview.setBloodWear("keybill".equals(themeId));
            preview.setGardenWear("garden".equals(themeId));
            preview.setWearDemo((preview.getCopperWear() || preview.getBloodWear() || preview.getGardenWear()) ? Float.valueOf(0.6f) : null);

            int renderW = Math.max(224, Math.min(320, (widthPx / 16) * 16));
            preview.measure(
                    View.MeasureSpec.makeMeasureSpec(renderW, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
            int mw = Math.max(1, preview.getMeasuredWidth());
            int mh = Math.max(1, preview.getMeasuredHeight());
            preview.layout(0, 0, mw, mh);

            // Compact ARGB_8888 (~230KB/card) preserves 100% authentic ALPHA_8 glow (Supimpa) & ADD blend (Supimpa 2.0)!
            Bitmap bmp = Bitmap.createBitmap(mw, mh, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(bmp);
            c.drawColor(pal.b | 0xFF000000);
            preview.draw(c);

            if (pal.I || pal.H) {
                preview.X2.clear();
            }
            preview.W2.clear();

            // Evict thumbnail procedural textures so ONLY the active live theme's textures stay in RAM!
            q0 activePal = getActiveBramsPalette(ctx);
            retainTexturesForPaletteLocked(activePal);
            return bmp;
        }
    }
}
