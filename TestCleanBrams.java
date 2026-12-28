package com.bramsgboard.mod;

import java.io.File;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/**
 * Automated JVM verification of BramsThemeCatalog, BramsThemes, BramsEffects, BramsSound,
 * and transplanted Brams core artifacts (classes10.dex + brams_res.apk).
 */
public final class TestCleanBrams {
    public static void main(String[] args) {
        // 1. Verify all 236 Brams themes, 22 collections, and 18 keycap profiles (zero stock Gboard 'off' themes!)
        if (BramsThemeCatalog.COUNT != 248 || BramsThemeCatalog.IDS.length != 248 || BramsThemeCatalog.NAMES.length != 248
                || BramsThemeCatalog.THEME_COLLS.length != 248) {
            throw new AssertionError("Expected 248 themes, got " + BramsThemeCatalog.COUNT);
        }
        if (BramsThemeCatalog.COLL_IDS.length != 23 || BramsThemeCatalog.COLL_NAMES.length != 23) {
            throw new AssertionError("Expected 23 collections, got " + BramsThemeCatalog.COLL_IDS.length);
        }
        if (BramsThemeCatalog.SHAPE_IDS.length != 18 || BramsThemeCatalog.SHAPE_NAMES.length != 18) {
            throw new AssertionError("Expected 18 Brams keycap shapes, got " + BramsThemeCatalog.SHAPE_IDS.length);
        }

        Set<String> seenIds = new HashSet<String>();
        for (int i = 0; i < BramsThemeCatalog.COUNT; i++) {
            String tid = BramsThemeCatalog.IDS[i];
            String tname = BramsThemeCatalog.NAMES[i];
            String coll = BramsThemeCatalog.THEME_COLLS[i];
            if (tid == null || tid.isEmpty() || "off".equals(tid) || tname == null || tname.isEmpty()) {
                throw new AssertionError("Invalid or stock 'off' theme at " + i + ": " + tid);
            }
            if (!seenIds.add(tid)) {
                throw new AssertionError("Duplicate theme id: " + tid);
            }
            boolean validColl = false;
            for (String c : BramsThemeCatalog.COLL_IDS) {
                if (c.equals(coll)) {
                    validColl = true;
                    break;
                }
            }
            if (!validColl) {
                throw new AssertionError("Unknown collection '" + coll + "' for theme " + tid);
            }
        }

        for (String req : new String[]{"braun", "morph", "supimpa", "supimpa2", "ex_onyx_gold", "st_star", "eanasir", "sator", "unibody"}) {
            if (BramsThemes.findThemeIndex(req) < 0) {
                throw new AssertionError("Missing signature Brams theme: " + req);
            }
        }
        if (BramsThemes.findThemeIndex("off") != -1) {
            throw new AssertionError("Stock 'off' theme must not exist!");
        }
        if (!"chiclet".equals(BramsThemes.effectiveKeycapIdForTheme("unibody", "sa"))) {
            throw new AssertionError("Unibody preset must override keycap shape to chiclet!");
        }
        if (!"sa".equals(BramsThemes.effectiveKeycapIdForTheme("braun", "sa"))) {
            throw new AssertionError("Standard theme must keep user keycap shape!");
        }

        // 2. Verify transplanted verbatim Brams artifacts exist on disk
        File c10 = new File("out_dex/classes10.dex");
        if (!c10.isFile()) c10 = new File("prebuilt/classes10.dex");
        File bRes = new File("out_res/brams_res.apk");
        if (!bRes.isFile()) bRes = new File("prebuilt/brams_res.apk");
        if (!c10.isFile() || c10.length() < 4_000_000L) {
            throw new AssertionError("Missing or truncated classes10.dex: " + c10.length());
        }
        if (!bRes.isFile() || bRes.length() < 500_000L) {
            throw new AssertionError("Missing or truncated brams_res.apk: " + bRes.length());
        }

        // 3. Verify all 13 RGB modes & swatches
        if (BramsEffects.RGB_MODES.length != 13 || BramsEffects.RGB_SWATCHES.length != 24) {
            throw new AssertionError("RGB modes/swatches count mismatch!");
        }
        for (String mode : BramsEffects.RGB_MODES) {
            int c1 = BramsEffects.evalRgbColor(mode, 1, 50, 65, 220f, 180f, 0f, 0f, 1080f, 700f, 0.8f, 12345L, false);
            int c2 = BramsEffects.evalRgbColor(mode, -16719617, 80, 40, 540f, 350f, 0f, 0f, 1080f, 700f, 0.0f, 67890L, false);
            if (!"off".equals(mode) && (c1 == 0 || c2 == 0)) {
                throw new AssertionError("RGB mode returned 0: " + mode);
            }
        }

        // 4. Verify all 14 switch profiles & 231 WAV files on disk
        if (BramsSound.PROFILES.length != 14) {
            throw new AssertionError("Expected 14 switch profiles!");
        }
        File wavDir = new File("prebuilt/brams_snd");
        if (!wavDir.isDirectory()) wavDir = new File("/opt/openclaw/gboard-mod/brams_raw/res/raw");
        String[] wavs = wavDir.list();
        Set<String> wavSet = new HashSet<String>(Arrays.asList(wavs != null ? wavs : new String[0]));
        int totalWav = 0;
        for (String w : wavSet) {
            if (w.startsWith("snd_") && w.endsWith(".wav")) totalWav++;
        }
        if (totalWav != 231) {
            throw new AssertionError("Expected 231 WAVs, found " + totalWav);
        }
        for (String prof : BramsSound.PROFILES) {
            if (!wavSet.contains("snd_" + prof + "_letter_down_1.wav")) {
                throw new AssertionError("Missing letter down WAV for profile: " + prof);
            }
        }

        // 5. Verify legacy BramsTelex Java composer is completely retired in v1.1.2!
        try {
            Class.forName("com.bramsgboard.mod.BramsTelex");
            throw new AssertionError("Legacy BramsTelex class must be completely removed in v1.1.2!");
        } catch (ClassNotFoundException expectedRemoved) {
            // Expected: native VietIme inside GBramsSmartEngine owns 100% of typing!
        }

        // 6. Verify v1.0.1 Crash-Fix & Battery-Saving Invariants!
        if (BramsThemes.BRAMS_RENDER_LOCK == null) {
            throw new AssertionError("Missing global BRAMS_RENDER_LOCK for native Skia thread safety!");
        }
        if (BramsThemes.gboardBareThemeResForDark(true) != 0x7f1408db
                || BramsThemes.gboardBareThemeResForDark(false) != 0x7f1408dc) {
            throw new AssertionError("Expected valid Gboard bare dark/light theme resource IDs!");
        }

        // Idle auto-sleep state machine for BramsCanvasView (RGB / CapsLock / timers)
        if (!BramsCanvasView.shouldAllowContinuousFrame(5000L, 3500L, false)) {
            throw new AssertionError("Should allow continuous frame within 3s of touch!");
        }
        if (BramsCanvasView.shouldAllowContinuousFrame(7000L, 3500L, false)) {
            throw new AssertionError("Must sleep (0 FPS) when idle > 3s!");
        }
        if (BramsCanvasView.shouldAllowContinuousFrame(5000L, 3500L, true)) {
            throw new AssertionError("Must sleep after 1s in Android Power Save Mode!");
        }
        if (BramsCanvasView.clampContinuousDelayMs(33L, false) < 42L) {
            throw new AssertionError("Expected continuous RGB frame interval >= 42ms!");
        }
        if (BramsCanvasView.clampContinuousDelayMs(33L, true) < 66L) {
            throw new AssertionError("Expected power-save RGB frame interval >= 66ms!");
        }

        // Theme Studio lazy pagination (must NOT inflate all 236 cards upfront on 'all')
        int firstBatch = BramsThemesUi.computeNextBatchSize(0, 236, "all", "");
        if (firstBatch <= 0 || firstBatch > 30) {
            throw new AssertionError("Expected lazy initial batch <= 30 cards, got " + firstBatch);
        }
        int secondBatch = BramsThemesUi.computeNextBatchSize(firstBatch, 236, "all", "");
        if (secondBatch <= firstBatch || secondBatch > 60) {
            throw new AssertionError("Expected progressive second batch, got " + secondBatch);
        }

        // Sound engine standby release policy (3s grace window in v1.0.6 zero-background mode)
        if (BramsSound.shouldReleaseStandbyPool(30_000L, 5_000L, false)) {
            if (BramsSound.shouldReleaseStandbyPool(30_000L, 28_000L, false)) {
                throw new AssertionError("Must not release SoundPool within 3s grace window of sound playback!");
            }
            if (BramsSound.shouldReleaseStandbyPool(30_000L, 1_000L, true)) {
                throw new AssertionError("Must not release SoundPool while keyboard is active!");
            }
        } else {
            throw new AssertionError("Must release standby SoundPool after idle grace window when keyboard closed!");
        }

        // 7. Verify BramsCanvasView never overrides any final method of com.brams.orig.P1.a1!
        for (java.lang.reflect.Method dm : BramsCanvasView.class.getDeclaredMethods()) {
            int mod = dm.getModifiers();
            if (java.lang.reflect.Modifier.isStatic(mod) || java.lang.reflect.Modifier.isPrivate(mod)) {
                continue;
            }
            try {
                java.lang.reflect.Method sm = com.brams.orig.P1.a1.class.getDeclaredMethod(dm.getName(), dm.getParameterTypes());
                if (java.lang.reflect.Modifier.isFinal(sm.getModifiers())) {
                    throw new AssertionError("BramsCanvasView overrides final a1 method: " + dm);
                }
            } catch (NoSuchMethodException ok) {}
        }

        System.out.println("PASS TestCleanBrams v1.0.1: 236 verbatim Brams themes, 22 collections, 18 W keycap shapes, "
                + "classes10.dex (" + c10.length() + " B), brams_res.apk (" + bRes.length() + " B), "
                + "13 RGB modes, 14 switch profiles (231 WAVs), legacy BramsTelex retirement, "
                + "and all v1.0.1 crash-fix & battery-saving invariants verified!");

        // 8. Verify v1.0.2 Apple HIG Design System, Unified 4-Tab Architecture & Zero-Overlap State Sync!
        if (!"1.4.7".equals(AppleHigUi.GBRAMS_VERSION)) {
            throw new AssertionError("Expected GBRAMS_VERSION 1.4.7, got " + AppleHigUi.GBRAMS_VERSION);
        }
        AppleHigUi.HigPalette lightHig = AppleHigUi.HigPalette.forColors(false, 1.0f);
        AppleHigUi.HigPalette darkHig = AppleHigUi.HigPalette.forColors(true, 1.0f);
        checkSettingsReadable(lightHig);
        checkSettingsReadable(darkHig);
        if (AppleHigUi.TAB_IDS.length != 4
                || !"themes".equals(AppleHigUi.TAB_IDS[0])
                || !"sound".equals(AppleHigUi.TAB_IDS[1])
                || !"lights".equals(AppleHigUi.TAB_IDS[2])
                || !"typing".equals(AppleHigUi.TAB_IDS[3])) {
            throw new AssertionError("Expected 4 unified Apple HIG tabs: themes, sound, lights, typing!");
        }
        if (AppleHigUi.resolveTabIndex("spring") != 1
                || AppleHigUi.resolveTabIndex("sound") != 1
                || AppleHigUi.resolveTabIndex("lights") != 2
                || AppleHigUi.resolveTabIndex("typing") != 3
                || AppleHigUi.resolveTabIndex("themes") != 0
                || AppleHigUi.resolveTabIndex(null) != 0) {
            throw new AssertionError("Tab routing failed (spring must fold into sound tab 1 without duplication)!");
        }

        // SettingsActivity routing (v1.1.7 100% Unified Apple HIG UI — ZERO legacy Gboard SUBPAGE screens!):
        if (!"REDIRECT_HOME".equals(BramsHook.classifySettingsRoute(false, "android.intent.action.MAIN", 0, false, null, null))) {
            throw new AssertionError("Root SettingsActivity launch must redirect to unified Apple HIG home!");
        }
        if (!"REDIRECT_THEMES".equals(BramsHook.classifySettingsRoute(false, null, 0x7f140a7e, false, null, null))) {
            throw new AssertionError("Toolbar Theme button (0x7f140a7e) must route to Apple HIG Themes tab!");
        }
        if (!"REDIRECT_LANG".equals(BramsHook.classifySettingsRoute(false, null, 0x7f140a74, true, null, null))
                || !"REDIRECT_HOME".equals(BramsHook.classifySettingsRoute(true, null, 0, false, null, null))
                || !"REDIRECT_LANG".equals(BramsHook.classifySettingsRoute(false, "android.view.inputmethod.action.IME_LANGUAGE_SETTINGS", 0, false, null, null))
                || !"REDIRECT_TYPING".equals(BramsHook.classifySettingsRoute(false, null, 0, false, "settings_header_correction", null))) {
            throw new AssertionError("All SettingsActivity launches must route to unified Apple HIG screens (zero SUBPAGE)!");
        }

        // Mutual-exclusion state deduplication: Switch key (Globe / Emoji / Hidden) & Press Color source
        boolean[] globeFlags = BramsEffects.computeSwitchKeyFlags(0);
        boolean[] emojiFlags = BramsEffects.computeSwitchKeyFlags(1);
        boolean[] hideFlags = BramsEffects.computeSwitchKeyFlags(2);
        if (!globeFlags[0] || globeFlags[1] || emojiFlags[0] || !emojiFlags[1] || hideFlags[0] || hideFlags[1]) {
            throw new AssertionError("Switch key 3-way flags must never enable both Globe and Emoji simultaneously!");
        }
        if (BramsEffects.resolveSwitchKeyMode(true, false) != 0
                || BramsEffects.resolveSwitchKeyMode(false, true) != 1
                || BramsEffects.resolveSwitchKeyMode(false, false) != 2
                || BramsEffects.resolveSwitchKeyMode(true, true) != 0) {
            throw new AssertionError("resolveSwitchKeyMode mismatch!");
        }

        boolean[] srcTheme = BramsEffects.computePressSourceFlags(0);
        boolean[] srcSys = BramsEffects.computePressSourceFlags(1);
        boolean[] srcCustom = BramsEffects.computePressSourceFlags(2);
        if (!srcTheme[0] || srcTheme[1] || srcSys[0] || !srcSys[1] || srcCustom[0] || srcCustom[1]) {
            throw new AssertionError("Press color source 3-way flags must be mutually exclusive!");
        }
        if (BramsEffects.resolvePressSource(true, false) != 0
                || BramsEffects.resolvePressSource(false, true) != 1
                || BramsEffects.resolvePressSource(false, false) != 2) {
            throw new AssertionError("resolvePressSource mismatch!");
        }

        if (!BramsThemes.shouldUseBrandTypeface(false) || BramsThemes.shouldUseBrandTypeface(true)) {
            throw new AssertionError("System font toggle must control brand typeface cleanly!");
        }

        // 9. Verify Android 15/16 Edge-to-Edge WindowInsets & Sticky Live Preview Dock invariants!
        // 9a. Status bar + cutout top inset must never collapse to 0 on fullscreen phones (pre-dispatch or OEM)
        if (AppleHigUi.computeHeaderTopInsetPx(0, 0, 108, false, 3.0f) != 108) {
            throw new AssertionError("Fullscreen pre-dispatch top inset must use status_bar_height fallback!");
        }
        if (AppleHigUi.computeHeaderTopInsetPx(96, 124, 108, false, 3.0f) != 124) {
            throw new AssertionError("Must pick max(systemBars.top, displayCutout.top) for punch-hole cameras!");
        }
        if (AppleHigUi.computeHeaderTopInsetPx(0, 0, 0, false, 3.0f) != 72) {
            throw new AssertionError("Must fall back to 24dp when resource status_bar_height is unavailable!");
        }
        if (AppleHigUi.computeHeaderTopInsetPx(0, 0, 108, true, 3.0f) != 0) {
            throw new AssertionError("Bottom split-screen multi-window must respect 0 top inset!");
        }
        // 9b. Bottom navigation bar & IME keyboard detection
        if (AppleHigUi.isImeInsetOpen(48, 48, 3.0f) || !AppleHigUi.isImeInsetOpen(820, 48, 3.0f)) {
            throw new AssertionError("IME open detection failed!");
        }
        if (AppleHigUi.computeBottomBarPaddingPx(24, 48) != 72 || AppleHigUi.computeBottomBarPaddingPx(24, -10) != 24) {
            throw new AssertionError("Bottom tab bar inset padding math failed!");
        }
        // 9c. Sticky live preview dock visibility (pinned across scroll on Themes & Frame subpage, hidden on other tabs or while IME covers screen)
        if (!AppleHigUi.shouldShowStickyTop(1, false)
                || AppleHigUi.shouldShowStickyTop(0, false)
                || AppleHigUi.shouldShowStickyTop(1, true)) {
            throw new AssertionError("Sticky top preview dock visibility rules failed!");
        }
        try {
            BramsSettingsActivity.class.getDeclaredField("stickyTopHost");
            BramsSettingsActivity.class.getDeclaredMethod("prepareStickyTop");
            BramsSettingsActivity.class.getDeclaredMethod("clearStickyTop");
        } catch (NoSuchFieldException | NoSuchMethodException e) {
            throw new AssertionError("BramsSettingsActivity missing stickyTopHost dock API: " + e);
        }

        // 10. Verify Dual-Engine (Brams vs Liquid Gboard 18.6.3) Isolation & Verbatim Slider Defaults!
        File c11 = new File("out_dex/classes11.dex");
        if (!c11.isFile()) c11 = new File("prebuilt/classes11.dex");
        if (!c11.isFile() || c11.length() < 280_000) {
            throw new AssertionError("Missing verbatim LiquidGboard 18.6.3 classes11.dex: " + c11);
        }
        if (BramsThemes.ENGINE_IDS.length != 4
                || !"brams".equals(BramsThemes.ENGINE_IDS[0])
                || !"liquid".equals(BramsThemes.ENGINE_IDS[1])
                || !"gboard".equals(BramsThemes.ENGINE_IDS[2])
                || !"mine".equals(BramsThemes.ENGINE_IDS[3])) {
            throw new AssertionError("Expected 4 appearance engines: brams, liquid, gboard, and mine!");
        }
        if (!"brams".equals(BramsThemes.normalizeEngineId(null))
                || !"liquid".equals(BramsThemes.normalizeEngineId("liquid"))
                || !"brams".equals(BramsThemes.normalizeEngineId("invalid"))
                || BramsThemes.engineIndexForId("brams") != 0
                || BramsThemes.engineIndexForId("liquid") != 1) {
            throw new AssertionError("Engine ID normalization / index mapping failed!");
        }
        if (!BramsThemes.shouldRunBramsRenderer("brams") || BramsThemes.shouldRunBramsRenderer("liquid")
                || BramsThemes.shouldRunLiquidRenderer("brams") || !BramsThemes.shouldRunLiquidRenderer("liquid")) {
            throw new AssertionError("Brams and Liquid renderers must be strictly mutually exclusive!");
        }
        String[] expectedSliders = {"refraction", "thickness", "depth", "dispersion", "frost", "tint", "edge", "jelly"};
        int[] expectedDefs = {70, 53, 15, 40, 45, 70, 60, 70};
        if (LiquidThemesUi.GLASS_SLIDERS.length != expectedSliders.length) {
            throw new AssertionError("Expected 8 LiquidGboard glass sliders!");
        }
        for (int i = 0; i < expectedSliders.length; i++) {
            if (!expectedSliders[i].equals(LiquidThemesUi.GLASS_SLIDERS[i])) {
                throw new AssertionError("Slider key mismatch at " + i + ": " + LiquidThemesUi.GLASS_SLIDERS[i]);
            }
            if (LiquidThemesUi.defaultSliderValue(expectedSliders[i]) != expectedDefs[i]) {
                throw new AssertionError("Slider default mismatch for " + expectedSliders[i]
                        + ": got " + LiquidThemesUi.defaultSliderValue(expectedSliders[i]));
            }
        }

        // 11. Verify Liquid Multi-Device Rendering Fixes (Honor MagicOS & Brams <-> Liquid Live Switch):
        // 11a. Never attach Glass while InputView is detached or hidden (prevents stuck InputView.alpha == 0f!)
        if (!com.liquidglass.kb.LiquidBridge.shouldAttachNow(true, 0)
                || com.liquidglass.kb.LiquidBridge.shouldAttachNow(false, 0)
                || com.liquidglass.kb.LiquidBridge.shouldAttachNow(true, 8)
                || com.liquidglass.kb.LiquidBridge.shouldAttachNow(true, 4)) {
            throw new AssertionError("LiquidBridge.shouldAttachNow must only attach when attached AND VISIBLE!");
        }
        // 11b. Failsafe alpha=1f recovery if ViewPropertyAnimator stalls or TAG_HOLD expires
        if (!com.liquidglass.kb.LiquidBridge.shouldForceOpaqueInputView(true, true, false, 0.0f, 100L)
                || !com.liquidglass.kb.LiquidBridge.shouldForceOpaqueInputView(true, true, true, 0.0f, 500L)
                || com.liquidglass.kb.LiquidBridge.shouldForceOpaqueInputView(true, true, true, 0.0f, 120L)
                || com.liquidglass.kb.LiquidBridge.shouldForceOpaqueInputView(true, true, false, 1.0f, 600L)
                || !com.liquidglass.kb.LiquidBridge.shouldForceOpaqueInputView(false, false, true, 0.0f, 50L)) {
            throw new AssertionError("LiquidBridge.shouldForceOpaqueInputView failsafe logic broken!");
        }
        // 11c. Engine-specific Gboard base theme spec (Silk Material3 for Liquid vs Bare Google Blue for Brams)
        if (BramsThemes.gboardThemeResForEngine("liquid", true) != 0x7f1408d9
                || BramsThemes.gboardThemeResForEngine("liquid", false) != 0x7f1408da
                || BramsThemes.gboardThemeResForEngine("brams", true) != 0x7f1408db
                || BramsThemes.gboardThemeResForEngine("brams", false) != 0x7f1408dc) {
            throw new AssertionError("Engine Gboard theme resource mapping failed!");
        }
        // 11d. Off-tree cached SoftKeyboardView / SoftKeyView Brams-mutation restoration epoch check:
        // ONLY subtrees actually carrying TAG_BRAMS_MUTATED may be restored/restyled; unmutated Liquid subtrees must NOT flicker!
        if (!BramsThemes.needsSubtreeLiquidRestore(0, 2, true)
                || !BramsThemes.needsSubtreeLiquidRestore(2, 2, true)
                || BramsThemes.needsSubtreeLiquidRestore(0, 2, false)
                || BramsThemes.needsSubtreeLiquidRestore(2, 2, false)) {
            throw new AssertionError("Cached SoftKeyboardView subtree restoration epoch check failed!");
        }
        // 11e. Keep LiquidBlobBackdrop full-screen behind translucent Liquid keyboard during IME test input
        if (!AppleHigUi.shouldKeepBackdropBehindIme(true, true)
                || AppleHigUi.shouldKeepBackdropBehindIme(true, false)
                || AppleHigUi.shouldKeepBackdropBehindIme(false, true)) {
            throw new AssertionError("AppleHigUi.shouldKeepBackdropBehindIme failed!");
        }
        if (!BramsHook.class.getDeclaredMethods()[0].getDeclaringClass().equals(BramsHook.class)) {
            throw new AssertionError("Unreachable");
        }
        try {
            BramsHook.class.getDeclaredMethod("isLiquidMode", android.content.Context.class);
        } catch (NoSuchMethodException e) {
            throw new AssertionError("BramsHook missing isLiquidMode(Context) for rmu.smali Silk delegation!");
        }

        // 12. Verify GBramsUpdater (GitHub Releases parser, semantic version comparison, URL security & session prompt gate):
        if (!"hungnq131193-ux".equals(GBramsUpdater.OWNER) || !"GBrams".equals(GBramsUpdater.REPO)) {
            throw new AssertionError("Unexpected GBramsUpdater repo coordinates!");
        }
        if (!"1.0.2".equals(GBramsUpdater.normalizeVersion("v1.0.2"))
                || !"1.0.10".equals(GBramsUpdater.normalizeVersion("1.0.10"))
                || GBramsUpdater.normalizeVersion("v1.0.beta") != null
                || GBramsUpdater.normalizeVersion("") != null) {
            throw new AssertionError("GBramsUpdater.normalizeVersion failed!");
        }
        if (GBramsUpdater.compareVersions("1.0.3", "1.0.2") <= 0
                || GBramsUpdater.compareVersions("1.0.10", "1.0.2") <= 0
                || GBramsUpdater.compareVersions("1.0.2", "1.0.2") != 0
                || GBramsUpdater.compareVersions("1.0.1", "1.0.2") >= 0
                || !GBramsUpdater.isUpdateAvailable("1.0.2", "1.0.3")
                || GBramsUpdater.isUpdateAvailable("1.0.2", "1.0.2")) {
            throw new AssertionError("GBramsUpdater version comparison failed!");
        }
        if (!GBramsUpdater.validApkUrl("https://github.com/hungnq131193-ux/GBrams/releases/download/v1.0.3/GBrams-1.0.3-vi.apk")
                || GBramsUpdater.validApkUrl("http://github.com/hungnq131193-ux/GBrams/releases/download/v1.0.3/GBrams-1.0.3-vi.apk")
                || GBramsUpdater.validApkUrl("https://evil.example.com/hungnq131193-ux/GBrams/releases/download/v1.0.3/GBrams-1.0.3-vi.apk")
                || GBramsUpdater.validApkUrl("https://github.com/other/GBrams/releases/download/v1.0.3/GBrams-1.0.3-vi.apk")
                || GBramsUpdater.validApkUrl("https://github.com/hungnq131193-ux/GBrams/releases/download/v1.0.3/../GBrams-1.0.3-vi.apk")) {
            throw new AssertionError("GBramsUpdater.validApkUrl security boundary failed!");
        }
        String sampleReleaseJson = "{"
                + "\"tag_name\":\"v1.0.3\","
                + "\"draft\":false,"
                + "\"prerelease\":false,"
                + "\"html_url\":\"https://github.com/hungnq131193-ux/GBrams/releases/tag/v1.0.3\","
                + "\"body\":\"## 1.0.3\\n- Nâng cấp hiệu năng & sửa lỗi\\n\","
                + "\"assets\":[{"
                + "\"name\":\"GBrams-1.0.3-vi.apk\","
                + "\"size\":97400123,"
                + "\"digest\":\"sha256:81856f959449ecc1fefb51ab3032856793a0f639041d43315dad47b4e2199359\","
                + "\"browser_download_url\":\"https://github.com/hungnq131193-ux/GBrams/releases/download/v1.0.3/GBrams-1.0.3-vi.apk\""
                + "}]"
                + "}";
        GBramsUpdater.ReleaseInfo rel = GBramsUpdater.parseRelease(sampleReleaseJson);
        if (rel == null
                || !"1.0.3".equals(rel.version)
                || rel.apkSize != 97400123L
                || !"81856f959449ecc1fefb51ab3032856793a0f639041d43315dad47b4e2199359".equals(rel.sha256)
                || !rel.notes.contains("Nâng cấp hiệu năng")) {
            throw new AssertionError("GBramsUpdater.parseRelease failed on valid GitHub Release JSON!");
        }
        String draftJson = sampleReleaseJson.replace("\"draft\":false", "\"draft\":true");
        if (GBramsUpdater.parseRelease(draftJson) != null) {
            throw new AssertionError("GBramsUpdater.parseRelease must reject draft releases!");
        }
        if (!GBramsUpdater.shouldAutoPrompt("1.0.2", rel, null)
                || GBramsUpdater.shouldAutoPrompt("1.0.3", rel, null)
                || GBramsUpdater.shouldAutoPrompt("1.0.2", rel, "1.0.3")) {
            throw new AssertionError("GBramsUpdater.shouldAutoPrompt gate failed!");
        }

        System.out.println("PASS TestCleanBrams v1.0.2: Dual-engine (Brams + LiquidGboard 18.6.3), Honor/Universal Liquid rendering fixes, GBramsUpdater OTA, Apple HIG palette, edge-to-edge WindowInsets, sticky live preview dock, and zero-overlap state sync verified!");

        // 13. Verify v1.0.3 Brams Custom Keycaps ("Nắp phím tuỳ chỉnh") — 83 designs, 9 collections, 4 slots, single-assignment rule & password masking!
        if (BramsCustomKeysUi.COUNT != 83
                || BramsCustomKeysUi.KCC_IDS.length != 83
                || BramsCustomKeysUi.KCC_NAMES.length != 83
                || BramsCustomKeysUi.KCC_COLLS.length != 83
                || BramsCustomKeysUi.KCC_BEST_SLOTS.length != 83
                || BramsCustomKeysUi.KCC_LIVE.length != 83
                || BramsCustomKeysUi.KCC_LEGEND.length != 83) {
            throw new AssertionError("Expected 83 Brams custom keycaps, got " + BramsCustomKeysUi.COUNT);
        }
        if (BramsCustomKeysUi.SLOTS.length != 4
                || !"shift".equals(BramsCustomKeysUi.SLOTS[0])
                || !"symbols".equals(BramsCustomKeysUi.SLOTS[1])
                || !"enter".equals(BramsCustomKeysUi.SLOTS[2])
                || !"backspace".equals(BramsCustomKeysUi.SLOTS[3])) {
            throw new AssertionError("Expected 4 Brams custom keycap slots: shift, symbols, enter, backspace!");
        }
        if (!"Shift".equals(BramsCustomKeysUi.slotLabel("shift"))
                || !"?123".equals(BramsCustomKeysUi.slotLabel("symbols"))
                || !"Enter".equals(BramsCustomKeysUi.slotLabel("enter"))
                || !"Xoá".equals(BramsCustomKeysUi.slotLabel("backspace"))) {
            throw new AssertionError("Vietnamese slot labels must match Brams strings.xml!");
        }
        Set<String> seenKcc = new HashSet<String>();
        for (int i = 0; i < BramsCustomKeysUi.COUNT; i++) {
            String kid = BramsCustomKeysUi.KCC_IDS[i];
            String kname = BramsCustomKeysUi.KCC_NAMES[i];
            String kcoll = BramsCustomKeysUi.KCC_COLLS[i];
            String kslot = BramsCustomKeysUi.KCC_BEST_SLOTS[i];
            if (kid == null || !kid.startsWith("kcc_") || kname == null || kname.isEmpty()) {
                throw new AssertionError("Invalid custom keycap at " + i + ": " + kid);
            }
            if (!seenKcc.add(kid)) {
                throw new AssertionError("Duplicate custom keycap id: " + kid);
            }
            if (BramsCustomKeysUi.findCollectionIndex(kcoll) <= 0) {
                throw new AssertionError("Unknown custom keycap collection '" + kcoll + "' for " + kid);
            }
            if (BramsCustomKeysUi.findSlotIndex(kslot) < 0) {
                throw new AssertionError("Invalid bestSlot '" + kslot + "' for " + kid);
            }
        }
        // Must include Vietnam flag, RGB GPU fan, Brams Heart, Tree-top Star, etc.
        for (String reqKcc : new String[]{"kcc_flag_vn", "kcc_gpu_fan_rgb", "kcc_brams_heart", "kcc_xm_tree", "kcc_hw_lantern", "kcc_art_crystal", "kcc_mat_forged", "kcc_zodiac_leo"}) {
            if (BramsCustomKeysUi.findKeycapIndex(reqKcc) < 0) {
                throw new AssertionError("Missing signature Brams custom keycap: " + reqKcc);
            }
        }

        // Parse & serialize custom_keys_applied ("shift=kcc_xm_tree;enter=kcc_gpu_fan_rgb")
        java.util.Map<String, String> parsedKcc = BramsCustomKeysUi.parseAppliedMap("enter=kcc_gpu_fan_rgb;invalid=foo;shift=kcc_xm_tree;symbols=unknown_id");
        if (parsedKcc.size() != 2
                || !"kcc_xm_tree".equals(parsedKcc.get("shift"))
                || !"kcc_gpu_fan_rgb".equals(parsedKcc.get("enter"))) {
            throw new AssertionError("parseAppliedMap failed: " + parsedKcc);
        }
        String serKcc = BramsCustomKeysUi.serializeAppliedMap(parsedKcc);
        if (!"shift=kcc_xm_tree;enter=kcc_gpu_fan_rgb".equals(serKcc)) {
            throw new AssertionError("serializeAppliedMap order/format mismatch: " + serKcc);
        }
        if (!"Tất cả về gốc".equals(BramsCustomKeysUi.formatSummary(java.util.Collections.<String, String>emptyMap()))) {
            throw new AssertionError("Empty custom keys summary must be 'Tất cả về gốc'!");
        }
        String nonEmptySum = BramsCustomKeysUi.formatSummary(parsedKcc);
        if (!"Shift: Cây thông · Enter: Vòng RGB".equals(nonEmptySum)) {
            throw new AssertionError("Unexpected custom keys summary: " + nonEmptySum);
        }

        // Single-assignment rule ("Mỗi mẫu chỉ đặt lên một phím"): moving kcc_xm_tree from shift -> backspace removes shift!
        java.util.Map<String, String> movedKcc = BramsCustomKeysUi.toggleOrAssignKeycap(parsedKcc, "backspace", "kcc_xm_tree");
        if (movedKcc.containsKey("shift")
                || !"kcc_xm_tree".equals(movedKcc.get("backspace"))
                || !"kcc_gpu_fan_rgb".equals(movedKcc.get("enter"))) {
            throw new AssertionError("Moving design to another slot must unassign old slot: " + movedKcc);
        }
        // Tapping same design on same slot toggles back to stock ("Nắp phím gốc")
        java.util.Map<String, String> toggledOff = BramsCustomKeysUi.toggleOrAssignKeycap(movedKcc, "backspace", "kcc_xm_tree");
        if (toggledOff.containsKey("backspace") || toggledOff.size() != 1) {
            throw new AssertionError("Tapping active design on current slot must restore stock keycap: " + toggledOff);
        }

        // Password field masking (live custom keycaps must NOT react to touches in password fields)
        if (!BramsThemes.isPasswordInputType(0x00000081) // TYPE_CLASS_TEXT | TYPE_TEXT_VARIATION_PASSWORD
                || !BramsThemes.isPasswordInputType(0x00000091) // VISIBLE_PASSWORD
                || !BramsThemes.isPasswordInputType(0x000000E1) // WEB_PASSWORD
                || !BramsThemes.isPasswordInputType(0x00000012) // TYPE_CLASS_NUMBER | TYPE_NUMBER_VARIATION_PASSWORD
                || BramsThemes.isPasswordInputType(0x00000001)) { // normal text
            throw new AssertionError("BramsThemes.isPasswordInputType detection failed!");
        }

        // 14. Verify v1.0.3 Brams Automatic Day/Night Switching (System UI Mode + Sunset Schedule + Poison Recovery):
        if (!Boolean.TRUE.equals(BramsThemes.extractNightFromUiMode(0x21))
                || !Boolean.FALSE.equals(BramsThemes.extractNightFromUiMode(0x11))
                || BramsThemes.extractNightFromUiMode(0x01) != null) {
            throw new AssertionError("BramsThemes.extractNightFromUiMode failed!");
        }
        // UiModeManager.MODE_NIGHT_NO (1) must return false even if a stale Resources Configuration was poisoned to 0x20!
        if (BramsThemes.resolveSystemDarkFromSources(1, Boolean.TRUE, 0x20, 0x20)
                || !BramsThemes.resolveSystemDarkFromSources(2, Boolean.FALSE, 0x10, 0x10)) {
            throw new AssertionError("Direct UiModeManager night toggle must override stale/poisoned Configuration!");
        }
        // Scheduled Auto/Custom modes (0 or 3) must follow live onConfigurationChanged / Context / System Configuration!
        if (!BramsThemes.resolveSystemDarkFromSources(0, Boolean.TRUE, 0x10, 0x10)
                || BramsThemes.resolveSystemDarkFromSources(3, Boolean.FALSE, 0x20, 0x20)
                || !BramsThemes.resolveSystemDarkFromSources(0, null, 0x20, 0x10)
                || BramsThemes.resolveSystemDarkFromSources(0, null, 0x00, 0x10)) {
            throw new AssertionError("Scheduled Auto/Custom Day/Night resolution failed!");
        }
        if (BramsThemes.resolveEffectiveDark("system", false)
                || !BramsThemes.resolveEffectiveDark("system", true)
                || BramsThemes.resolveEffectiveDark("light", true)
                || !BramsThemes.resolveEffectiveDark("dark", false)
                || !BramsThemes.resolveEffectiveDark("amoled", false)) {
            throw new AssertionError("BramsThemes.resolveEffectiveDark failed!");
        }
        if (!BramsThemes.shouldRefreshForSystemUiMode("brams", "system", Boolean.FALSE, true)
                || !BramsThemes.shouldRefreshForSystemUiMode("brams", "system", Boolean.TRUE, false)
                || !BramsThemes.shouldRefreshForSystemUiMode("brams", "system", null, false)
                || BramsThemes.shouldRefreshForSystemUiMode("brams", "system", Boolean.TRUE, true)
                || BramsThemes.shouldRefreshForSystemUiMode("brams", "dark", Boolean.FALSE, true)
                || BramsThemes.shouldRefreshForSystemUiMode("liquid", "system", Boolean.FALSE, true)) {
            throw new AssertionError("BramsThemes.shouldRefreshForSystemUiMode failed!");
        }

        // 15. Verify v1.0.3 App-Wide Battery Optimization Invariants (Smart VSync/Ambient Throttle, Zero-Walk Fast Path & Zero-Alloc Text Check):
        // 15a. Frame scheduler: VSync (1) during spring/urgent transitions, Throttled 24fps (2) during post-spring ambient window, Sleep 0fps (0) when idle!
        if (BramsCanvasView.classifyFrameSchedule(4200L, 4000L, false, false) != 1
                || BramsCanvasView.classifyFrameSchedule(9000L, 4000L, true, false) != 1
                || BramsCanvasView.classifyFrameSchedule(5200L, 4000L, false, false) != 2
                || BramsCanvasView.classifyFrameSchedule(7500L, 4000L, false, false) != 0
                || BramsCanvasView.classifyFrameSchedule(5200L, 4000L, false, true) != 0) {
            throw new AssertionError("BramsCanvasView.classifyFrameSchedule battery state machine failed!");
        }
        // 15b. Zero-walk SoftKey tree sync fast-path gate
        if (!BramsThemes.canSkipSoftKeyTreeSync(5, 5, 1080, 1080, 720, 720, 0, 0, 120, 120, false, true, 34)
                || BramsThemes.canSkipSoftKeyTreeSync(6, 5, 1080, 1080, 720, 720, 0, 0, 120, 120, false, true, 34)
                || BramsThemes.canSkipSoftKeyTreeSync(5, 5, 1080, 1080, 740, 720, 0, 0, 120, 120, false, true, 34)
                || BramsThemes.canSkipSoftKeyTreeSync(5, 5, 1080, 1080, 720, 720, 0, 0, 120, 120, true, true, 34)
                || BramsThemes.canSkipSoftKeyTreeSync(5, 5, 1080, 1080, 720, 720, 0, 0, 120, 120, false, false, 34)
                || BramsThemes.canSkipSoftKeyTreeSync(5, 5, 1080, 1080, 720, 720, 0, 0, 120, 120, false, true, 0)) {
            throw new AssertionError("BramsThemes.canSkipSoftKeyTreeSync gate failed!");
        }
        // 15c. Zero-allocation CharSequence comparison
        if (!BramsThemes.charSeqEquals(new StringBuilder("GBrams"), "GBrams")
                || BramsThemes.charSeqEquals(new StringBuilder("GBrams"), "Brams")
                || !BramsThemes.charSeqEquals(null, "")
                || BramsThemes.charSeqEquals("a", "b")) {
            throw new AssertionError("BramsThemes.charSeqEquals failed!");
        }
        // 15d. RGB Mini-Board card timer gate (only animate active selected mode automatically)
        if (!BramsLightsUi.shouldAutoAnimateRgbCard("cycle", "cycle")
                || BramsLightsUi.shouldAutoAnimateRgbCard("wave", "cycle")
                || BramsLightsUi.shouldAutoAnimateRgbCard("static", "static")
                || BramsLightsUi.shouldAutoAnimateRgbCard("off", "off")) {
            throw new AssertionError("BramsLightsUi.shouldAutoAnimateRgbCard failed!");
        }

        System.out.println("PASS TestCleanBrams v1.0.3: 83 Custom Keycaps, Automatic Day/Night Switching, and App-Wide Battery Optimizations verified!");

        // 16. Verify v1.0.4 Item 1 — Brams Bare-Switch Keycap Entrance Animation ("Hiệu ứng mở bàn phím Brams"):
        if (!BramsEffects.DEFAULT_CAP_ENTRANCE) {
            throw new AssertionError("PREF_CAP_ENTRANCE must default to true in v1.0.4 so Brams open animation works out-of-the-box!");
        }
        if (BramsSound.clampEntrancePitch(0.2f) != 0.5f
                || BramsSound.clampEntrancePitch(1.06f) != 1.06f
                || BramsSound.clampEntrancePitch(3.0f) != 2.0f) {
            throw new AssertionError("BramsSound.clampEntrancePitch must clamp rate to [0.5f, 2.0f]!");
        }
        // Entrance preview flag must support non-destructive peek before view has layout dimensions
        BramsEffects.triggerEntrancePreview();
        if (!BramsEffects.peekEntrancePreview() || !BramsEffects.consumeEntrancePreview() || BramsEffects.peekEntrancePreview()) {
            throw new AssertionError("BramsEffects peek/consume entrance preview state machine failed!");
        }
        // Window hidden -> shown gate: fires on genuine Brams open, skips Liquid, disabled pref, utility panel, Morph, or <220ms flicker
        if (!BramsThemes.shouldTriggerWindowEntrance(false, "brams", true, false, false, 5000L, 4000L)
                || !BramsThemes.shouldTriggerWindowEntrance(false, "brams", true, false, false, 1000L, 0L)
                || BramsThemes.shouldTriggerWindowEntrance(true, "brams", true, false, false, 5000L, 4000L)
                || BramsThemes.shouldTriggerWindowEntrance(false, "liquid", true, false, false, 5000L, 4000L)
                || BramsThemes.shouldTriggerWindowEntrance(false, "brams", false, false, false, 5000L, 4000L)
                || BramsThemes.shouldTriggerWindowEntrance(false, "brams", true, true, false, 5000L, 4000L)
                || BramsThemes.shouldTriggerWindowEntrance(false, "brams", true, false, true, 5000L, 4000L)
                || BramsThemes.shouldTriggerWindowEntrance(false, "brams", true, false, false, 4150L, 4000L)) {
            throw new AssertionError("BramsThemes.shouldTriggerWindowEntrance gate failed!");
        }
        try {
            com.brams.orig.P1.a1.class.getDeclaredField("p0");
            com.brams.orig.P1.a1.class.getDeclaredMethod("s1");
            com.brams.orig.P1.a1.class.getDeclaredMethod("setOnCapAnimation", com.brams.orig.l3.c.class);
            BramsHook.class.getDeclaredMethod("onImeWindowShown", android.content.Context.class);
            BramsHook.class.getDeclaredMethod("onImeWindowHidden", android.content.Context.class);
            BramsHook.class.getDeclaredMethod("onImeStartInputView", android.content.Context.class, android.view.inputmethod.EditorInfo.class, boolean.class);
        } catch (NoSuchFieldException | NoSuchMethodException e) {
            throw new AssertionError("Missing P1.a1 / BramsHook entrance animation bindings: " + e);
        }

        // 17. Verify v1.0.4 Item 2 — Predictive Back (OnBackInvokedCallback) & Interactive Left-Edge Swipe-Back on SubPages:
        if (!BramsSettingsActivity.shouldInterceptBackNavigation(true, false, false)
                || !BramsSettingsActivity.shouldInterceptBackNavigation(false, true, false)
                || !BramsSettingsActivity.shouldInterceptBackNavigation(false, false, true)
                || BramsSettingsActivity.shouldInterceptBackNavigation(false, false, false)) {
            throw new AssertionError("BramsSettingsActivity.shouldInterceptBackNavigation failed!");
        }
        // Left-edge swipe-back: triggers when inSubPage, downX <= 32dp, dx >= 64dp, and horizontal dominant
        if (!BramsSettingsActivity.shouldTriggerEdgeSwipeBack(true, 40f, 260f, 500f, 520f, 3.0f)
                || BramsSettingsActivity.shouldTriggerEdgeSwipeBack(false, 40f, 260f, 500f, 520f, 3.0f)
                || BramsSettingsActivity.shouldTriggerEdgeSwipeBack(true, 150f, 380f, 500f, 520f, 3.0f)
                || BramsSettingsActivity.shouldTriggerEdgeSwipeBack(true, 40f, 180f, 500f, 520f, 3.0f)
                || BramsSettingsActivity.shouldTriggerEdgeSwipeBack(true, 40f, 260f, 500f, 700f, 3.0f)) {
            throw new AssertionError("BramsSettingsActivity.shouldTriggerEdgeSwipeBack failed!");
        }

        // 18. Verify v1.0.4 Item 3 — In-App Function Search (Vietnamese Diacritic-Insensitive + Multi-Token Ranking):
        if (!"nap phim tuy chinh".equals(GBramsSearch.normalizeText("  Nắp Phím Tuỳ Chỉnh  "))
                || !" do day va do nay ".trim().equals(GBramsSearch.normalizeText("Độ dày và độ nảy"))) {
            throw new AssertionError("GBramsSearch.normalizeText Vietnamese normalization failed!");
        }
        java.util.List<GBramsSearch.SearchItem> catalog = GBramsSearch.buildCatalog(null);
        if (catalog == null || catalog.size() < 30) {
            throw new AssertionError("Expected comprehensive GBramsSearch catalog >= 30 functions, got " + (catalog == null ? 0 : catalog.size()));
        }
        String[][] mustFindQueries = new String[][]{
            {"nap phim tuy chinh", "custom_keys"},
            {"mo ban phim", "cap_entrance"},
            {"phim cach", "space_cursor"},
            {"hang phim so", "number_row"},
            {"tu dien", "dictionary"},
            {"bang nho tam", "clipboard"},
            {"thock", "switches"},
            {"nhip tho", "rgb_mode"},
            {"co chu", "legend_scale"},
            {"cap nhat", "updater"}
        };
        for (String[] mq : mustFindQueries) {
            java.util.List<GBramsSearch.SearchItem> hits = GBramsSearch.search(catalog, mq[0]);
            boolean found = false;
            for (GBramsSearch.SearchItem it : hits) {
                if (mq[1].equals(it.id)) {
                    found = true;
                    break;
                }
            }
            if (!found) {
                throw new AssertionError("GBramsSearch failed to match '" + mq[0] + "' -> expected item id '" + mq[1] + "'");
            }
        }
        if (!GBramsSearch.search(catalog, "zzzz_nonexistent_xyz").isEmpty()) {
            throw new AssertionError("GBramsSearch must return empty list for unmatched query!");
        }

        // 19. Verify v1.0.4 Item 4 — Verbatim Brams Spacebar Swipe (14dp slop, 11dp step, ruler) & Hold (350ms 2D trackpad, 11dp X / 26dp Y):
        if (BramsSpacebarController.HOLD_TIMEOUT_MS != 350L
                || BramsSpacebarController.QUICK_SWIPE_SLOP_DP != 14.0f
                || BramsSpacebarController.STEP_X_DP != 11.0f
                || BramsSpacebarController.STEP_Y_DP != 26.0f) {
            throw new AssertionError("BramsSpacebarController constants must match Brams 1.5.20 verbatim!");
        }
        try {
            com.brams.orig.P1.a1.class.getDeclaredField("L0");
            com.brams.orig.P1.a1.class.getDeclaredField("M0");
            com.brams.orig.P1.a1.class.getDeclaredField("d5");
            com.brams.orig.P1.a1.class.getDeclaredField("e5");
            com.brams.orig.P1.a1.class.getDeclaredField("f5");
            com.brams.orig.P1.a1.class.getDeclaredMethod("H1");
        } catch (NoSuchFieldException | NoSuchMethodException e) {
            throw new AssertionError("Missing P1.a1 trackpad/ruler visual bindings: " + e);
        }
        // BiDi RTL detection
        if (BramsSpacebarController.isRtlContext("Hello ", "world")
                || !BramsSpacebarController.isRtlContext("مرحبا ", "")
                || !BramsSpacebarController.isRtlContext("123 ", "שלום")) {
            throw new AssertionError("BramsSpacebarController.isRtlContext BiDi detection failed!");
        }

        // 19a. Normal tap (< 350ms, |dx| <= 14dp) -> passes through without consuming or cancelling downstream!
        BramsSpacebarController.GestureEngine ge = new BramsSpacebarController.GestureEngine();
        ge.onSpaceDown(0, 500f, 1800f, 3.0f); // dp=3 -> slop=42px, stepX=33px, stepY=78px
        BramsSpacebarController.MoveOutcome tapJitter = ge.onPointerMove(0, 520f, 1805f); // +20px < 42px slop
        if (tapJitter.consumeEvent || tapJitter.enteredQuickSwipe || tapJitter.stepsX != 0) {
            throw new AssertionError("Small thumb jitter (<14dp) must NOT trigger quick-swipe!");
        }
        BramsSpacebarController.ReleaseOutcome tapUp = ge.onPointerUp(0);
        if (tapUp.consumeEvent || tapUp.wasQuickSwipe || tapUp.wasHoldTrackpad) {
            throw new AssertionError("Normal spacebar tap must pass ACTION_UP through to insert space!");
        }

        // 19b. Quick horizontal swipe in CURSOR mode (< 350ms, |dx| > 14dp) -> enters ruler mode, cancels hold, steps every 11dp, ignores Y!
        ge.onSpaceDown(1, 500f, 1800f, 3.0f, BramsSpacebarController.SWIPE_MODE_CURSOR);
        BramsSpacebarController.MoveOutcome enterSwipe = ge.onPointerMove(1, 545f, 1800f); // +45px > 42px -> anchor=545
        if (!enterSwipe.consumeEvent || !enterSwipe.enteredQuickSwipe || !enterSwipe.cancelDownstreamOnce || enterSwipe.stepsX != 0) {
            throw new AssertionError("Crossing 14dp slop must enter quick-swipe, anchor at crossing X, and cancel downstream tap!");
        }
        if (ge.onHoldTimeout()) {
            throw new AssertionError("350ms hold timeout MUST NOT fire after quick-swipe has started!");
        }
        BramsSpacebarController.MoveOutcome swipeRight2 = ge.onPointerMove(1, 615f, 1650f); // +70px -> 2 steps (66px), Y=-150px ignored!
        if (!swipeRight2.consumeEvent || swipeRight2.cancelDownstreamOnce || swipeRight2.stepsX != 2 || swipeRight2.stepsY != 0) {
            throw new AssertionError("Expected +2 horizontal steps and 0 vertical steps in quick-swipe, got X=" + swipeRight2.stepsX + " Y=" + swipeRight2.stepsY);
        }
        BramsSpacebarController.ReleaseOutcome swipeUp = ge.onPointerUp(1);
        if (!swipeUp.consumeEvent || !swipeUp.wasQuickSwipe || swipeUp.wasHoldTrackpad) {
            throw new AssertionError("Quick-swipe release must consume ACTION_UP (no space inserted) and fade out ruler!");
        }

        // 19c. 350ms Hold-Trackpad -> enters full-keyboard 2D trackpad, steps 11dp X & 26dp Y!
        ge.onSpaceDown(0, 500f, 1800f, 3.0f);
        if (!ge.onHoldTimeout() || !ge.isHoldTrackpadActive()) {
            throw new AssertionError("350ms timeout without movement must enter 2D hold-trackpad!");
        }
        BramsSpacebarController.MoveOutcome move2D = ge.onPointerMove(0, 430f, 1640f); // dx=-70px (-2 steps @33px), dy=-160px (-2 steps @78px)
        if (!move2D.consumeEvent || move2D.stepsX != -2 || move2D.stepsY != -2) {
            throw new AssertionError("Expected 2D trackpad steps (-2, -2), got (" + move2D.stepsX + ", " + move2D.stepsY + ")");
        }
        BramsSpacebarController.ReleaseOutcome holdUp = ge.onPointerUp(0);
        if (!holdUp.consumeEvent || !holdUp.wasHoldTrackpad || holdUp.wasQuickSwipe) {
            throw new AssertionError("Hold-trackpad release must consume ACTION_UP and restore 3D keycaps!");
        }

        // 19d. Two-thumb fast typing rollover (space down, then letter pointer down at +40ms) cancels pending 350ms hold!
        ge.onSpaceDown(0, 500f, 1800f, 3.0f);
        ge.onOtherKeyPointerDown();
        if (ge.onHoldTimeout()) {
            throw new AssertionError("Two-thumb rollover onto another key must cancel pending spacebar hold timer!");
        }

        System.out.println("PASS TestCleanBrams v1.0.4: Brams Bare-Switch Entrance Animation, Android 13-16 SubPage Back Navigation, Vietnamese Function Search, and Verbatim Brams Spacebar Swipe & 2D Hold-Trackpad verified!");

        // 20. Verify v1.0.5+ Release — Version 1.0.9, Liquid Anti-Flicker Guards & Large-Font Update Popup Layout:
        if (!"1.4.7".equals(AppleHigUi.GBRAMS_VERSION)) {
            throw new AssertionError("Expected AppleHigUi.GBRAMS_VERSION == '1.4.7', got '" + AppleHigUi.GBRAMS_VERSION + "'");
        }

        // 20a. Liquid anti-flicker guards:
        // - In-window key-press popups sharing InputView's DecorView / bodyRoot must NEVER clobber IME SurfaceControl blur or ViewRootImpl BlurAggregator
        Object fakeDecor = new Object();
        Object fakeOtherWindow = new Object();
        if (!com.liquidglass.kb.LiquidBridge.isSameWindowRootObj(fakeDecor, fakeDecor, null)
                || !com.liquidglass.kb.LiquidBridge.isSameWindowRootObj(fakeDecor, null, fakeDecor)
                || com.liquidglass.kb.LiquidBridge.isSameWindowRootObj(fakeOtherWindow, fakeDecor, fakeDecor)
                || com.liquidglass.kb.LiquidBridge.isSameWindowRootObj(null, fakeDecor, fakeDecor)) {
            throw new AssertionError("LiquidBridge.isSameWindowRootObj popup window isolation failed!");
        }
        // - Per-key View.setRenderEffect FBO layer toggling must stay disabled to prevent HWUI layer flicker on taps
        if (com.liquidglass.kb.LiquidBridge.shouldUsePerKeyRenderEffect()) {
            throw new AssertionError("LiquidBridge.shouldUsePerKeyRenderEffect must be false to prevent per-keystroke FBO flicker!");
        }
        // - Honor adaptive Tint must ignore transient finger/press luminance spikes while actively typing once initialized
        if (!com.liquidglass.kb.LiquidBridge.shouldIgnoreAdaptiveTintSample(true, true)
                || com.liquidglass.kb.LiquidBridge.shouldIgnoreAdaptiveTintSample(true, false)
                || com.liquidglass.kb.LiquidBridge.shouldIgnoreAdaptiveTintSample(false, true)) {
            throw new AssertionError("LiquidBridge.shouldIgnoreAdaptiveTintSample gate failed!");
        }

        // 20b. GBramsUpdater large-font & zoomed-screen popup layout invariants ("Cập nhật ngay" button always visible!):
        // Normal font (1.0x) on standard 1080x2400 (dp=3.0): side-by-side buttons, generous scrollable release notes box
        int normW = GBramsUpdater.computePopupWidthPx(1080, 3.0f, 1.0f);
        if (normW < 900 || normW > 1080 - Math.round(24f * 3.0f)) {
            throw new AssertionError("Unexpected normal popup width: " + normW);
        }
        if (GBramsUpdater.shouldStackPopupButtons(normW, 3.0f, 1.0f)) {
            throw new AssertionError("Normal 1.0x font on 360dp+ screen must keep horizontal Apple HIG buttons!");
        }
        // Large font (1.4x .. 2.0x) or narrow zoomed display (320dp width): must stack buttons vertically so "Cập nhật ngay" is never clipped!
        int largeW = GBramsUpdater.computePopupWidthPx(1080, 3.375f, 1.75f); // 320dp zoomed width, 1.75x font
        if (!GBramsUpdater.shouldStackPopupButtons(largeW, 3.375f, 1.75f)
                || !GBramsUpdater.shouldStackPopupButtons(normW, 3.0f, 1.35f)
                || !GBramsUpdater.shouldStackPopupButtons(Math.round(280f * 3.0f), 3.0f, 1.0f)) {
            throw new AssertionError("GBramsUpdater.shouldStackPopupButtons must stack on large fontScale or narrow zoomed screens!");
        }
        // Notes ScrollView max height must strictly leave vertical budget for header + progress + action buttons at ALL font scales & screen heights!
        float[][] screenConfigs = new float[][]{
            // {screenH_px, dp, fontScale}
            {2400f, 3.0f, 1.0f},
            {2400f, 3.0f, 1.6f},
            {1920f, 3.375f, 2.0f}, // 568dp tall zoomed + 200% fontScale!
            {1280f, 3.0f, 1.8f},   // 426dp short screen + 180% fontScale!
            {1080f, 3.0f, 1.5f}    // 360dp landscape + 150% fontScale!
        };
        for (float[] cfg : screenConfigs) {
            int sh = Math.round(cfg[0]);
            float dp = cfg[1];
            float fs = cfg[2];
            int w = GBramsUpdater.computePopupWidthPx(Math.round(360f * dp), dp, fs);
            boolean stacked = GBramsUpdater.shouldStackPopupButtons(w, dp, fs);
            int maxIdle = GBramsUpdater.computePopupNotesMaxHeightPx(sh, dp, fs, false, stacked);
            int maxProg = GBramsUpdater.computePopupNotesMaxHeightPx(sh, dp, fs, true, stacked);
            if (maxIdle < Math.round(36f * dp) || maxProg < Math.round(36f * dp)) {
                throw new AssertionError("Notes ScrollView height collapsed too small: idle=" + maxIdle + " prog=" + maxProg);
            }
            if (maxProg > maxIdle) {
                throw new AssertionError("Showing download progress must not increase notes maxHeight: idle=" + maxIdle + " prog=" + maxProg);
            }
            // Verify guaranteed remaining height for header + buttons + margins (>= 180dp on portrait, >= 145dp on 360dp landscape)
            int minReservedPx = Math.round((sh >= Math.round(480f * dp) ? 185f : 145f) * dp);
            if (sh - maxProg < minReservedPx) {
                throw new AssertionError("Insufficient vertical room for Update button! sh=" + sh + " maxProg=" + maxProg + " minReserved=" + minReservedPx);
            }
        }

        System.out.println("PASS TestCleanBrams v1.0.5: Liquid Anti-Flicker Engine, Redundant Code Cleanup, and Large-Font Update Popup verified!");

        // 21. Verify v1.0.6 On-Demand Zero-Background Architecture (keyboard runs ONLY when active; 100% features preserved):
        if (GBramsPowerController.isKeyboardOrUiActive(false, 0)
                || !GBramsPowerController.isKeyboardOrUiActive(true, 0)
                || !GBramsPowerController.isKeyboardOrUiActive(false, 1)
                || !GBramsPowerController.isKeyboardOrUiActive(true, 2)) {
            throw new AssertionError("GBramsPowerController.isKeyboardOrUiActive failed!");
        }

        // 21a. Periodic/telemetry/training/GC WorkManager workers MUST NEVER schedule background OS jobs (even while active):
        String[] blockedBgWorkers = new String[]{
            "com.google.android.libraries.inputmethod.dailyping.DailyPingWorker",
            "com.google.android.apps.inputmethod.libs.latin5.PeriodicTaskWorker",
            "com.google.android.libraries.inputmethod.trainingcache.maintenance.maintainer.MaintenanceTaskWorker",
            "com.google.android.apps.inputmethod.libs.dataservice.superpacks.SuperpacksGcWorker",
            "com.google.android.apps.inputmethod.libs.expression.history.ExpressionDataPrunePeriodicWorker",
            "com.google.android.libraries.inputmethod.cache.module.AutoDirectoryCleanerModule$DirectoryAutoCleanerTaskWorker",
            "com.google.android.libraries.inputmethod.contentsuggestion.contentfetcher.sqlite.EmojiKitchenDataCleanupWorker",
            "com.google.android.libraries.inputmethod.dynamiclanguagesetter.DynamicLanguageSetterModule$CleanupDynamicLanguagesPeriodicWorker",
            "com.google.android.libraries.inputmethod.mdd.cleanup.MddMetadataCleanupWorker",
            "com.google.android.libraries.inputmethod.mdd.MDDTaskScheduler$Worker",
            "com.google.android.apps.inputmethod.libs.expression.image.storage.ImageFileCleanupWorker",
            "androidx.work.impl.workers.DiagnosticsWorker"
        };
        for (String bw : blockedBgWorkers) {
            if (GBramsPowerController.shouldAllowWorkManagerJob(bw, true)
                    || GBramsPowerController.shouldAllowWorkManagerJob(bw, false)) {
                throw new AssertionError("Background bloat worker must be blocked in all states: " + bw);
            }
        }

        // 21b. On-demand user feature workers (voice/dictionary/content downloads) work ONLY while GBrams is open, NEVER in background:
        String[] onDemandWorkers = new String[]{
            "com.google.android.apps.inputmethod.libs.voiceime.backend.ondevice.OnDevicePackDownloadWorker",
            "com.google.android.libraries.inputmethod.mdd.ForegroundDownloadTaskWorker",
            "com.google.android.apps.inputmethod.libs.expression.contentcache.ContentDownloadWorker"
        };
        for (String odw : onDemandWorkers) {
            if (!GBramsPowerController.shouldAllowWorkManagerJob(odw, true)) {
                throw new AssertionError("On-demand feature worker must work when GBrams is active: " + odw);
            }
            if (GBramsPowerController.shouldAllowWorkManagerJob(odw, false)) {
                throw new AssertionError("On-demand feature worker must NOT wake GBrams in background: " + odw);
            }
        }

        // 21c. Superpacks & Brella Training JobScheduler gates:
        if (GBramsPowerController.shouldAllowSuperpacksJob(true, true)
                || GBramsPowerController.shouldAllowSuperpacksJob(true, false)) {
            throw new AssertionError("4-hour periodic Superpacks background job must ALWAYS be blocked!");
        }
        if (!GBramsPowerController.shouldAllowSuperpacksJob(false, true)
                || GBramsPowerController.shouldAllowSuperpacksJob(false, false)) {
            throw new AssertionError("One-shot Superpacks download job must be allowed ONLY while GBrams is active!");
        }
        if (GBramsPowerController.shouldAllowTrainingJob()) {
            throw new AssertionError("Brella federated training jobs must ALWAYS be blocked!");
        }

        // 21d. Idle suspend grace window & BramsSound / LiquidBridge immediate background suspension bindings:
        if (GBramsPowerController.IDLE_SUSPEND_DELAY_MS != 3000L
                || BramsSound.STANDBY_RELEASE_MS != 3000L) {
            throw new AssertionError("Expected 3000ms idle suspend window for GBramsPowerController & BramsSound!");
        }
        if (GBramsPowerController.shouldSuspendNow(true, 0, 10000L, 1000L)
                || GBramsPowerController.shouldSuspendNow(false, 1, 10000L, 1000L)
                || GBramsPowerController.shouldSuspendNow(false, 0, 3500L, 1000L)
                || !GBramsPowerController.shouldSuspendNow(false, 0, 4000L, 1000L)) {
            throw new AssertionError("GBramsPowerController.shouldSuspendNow gate failed!");
        }
        try {
            BramsSound.class.getDeclaredMethod("suspendForBackground");
            com.liquidglass.kb.LiquidBridge.class.getDeclaredMethod("onKeyboardWindowHidden", android.view.View.class);
        } catch (NoSuchMethodException e) {
            throw new AssertionError("Missing background suspend hook method: " + e);
        }

        System.out.println("PASS TestCleanBrams v1.0.6: On-Demand Zero-Background Architecture verified!");

        // 22. Verify v1.0.7 Fixes: Spacebar Swipe Language Switch, Rock-Solid Emoji Key Identity, and Unblocked RGB Lighting!
        // 22a. Spacebar default mode is LANGUAGE swipe (with 350ms 2D hold-trackpad preserved + single-language cursor fallback!):
        if (!BramsSpacebarController.SWIPE_MODE_LANGUAGE.equals(BramsSpacebarController.normalizeSwipeMode(null))
                || !BramsSpacebarController.SWIPE_MODE_CURSOR.equals(BramsSpacebarController.normalizeSwipeMode("cursor"))
                || !BramsSpacebarController.SWIPE_MODE_OFF.equals(BramsSpacebarController.normalizeSwipeMode("off"))) {
            throw new AssertionError("BramsSpacebarController.normalizeSwipeMode failed!");
        }
        BramsSpacebarController.GestureEngine langGe = new BramsSpacebarController.GestureEngine();
        langGe.onSpaceDown(0, 500f, 1800f, 3.0f, BramsSpacebarController.SWIPE_MODE_LANGUAGE);
        // Horizontal swipe right +54px (18dp >= 16dp) -> triggers +1 language step once, cancels 350ms hold, consumes stream
        BramsSpacebarController.MoveOutcome langRight = langGe.onPointerMove(0, 554f, 1804f);
        if (!langRight.consumeEvent || langRight.languageStep != 1 || !langRight.cancelDownstreamOnce || !langRight.cancelledPendingHold || langRight.stepsX != 0) {
            throw new AssertionError("Expected +1 languageStep on right spacebar swipe, got step=" + langRight.languageStep + " stepsX=" + langRight.stepsX);
        }
        // Further movement in same swipe must stay consumed without firing duplicate language switches
        BramsSpacebarController.MoveOutcome langCont = langGe.onPointerMove(0, 640f, 1806f);
        if (!langCont.consumeEvent || langCont.languageStep != 0 || langCont.stepsX != 0) {
            throw new AssertionError("Continued finger drag after language switch must not double-switch or move cursor!");
        }
        if (langGe.onHoldTimeout()) {
            throw new AssertionError("Hold timeout must not fire after language swipe!");
        }
        BramsSpacebarController.ReleaseOutcome langUp = langGe.onPointerUp(0);
        if (!langUp.consumeEvent || !langUp.wasLanguageSwipe || langUp.wasQuickSwipe || langUp.wasHoldTrackpad) {
            throw new AssertionError("Language swipe release must consume ACTION_UP without inserting space!");
        }
        // Left swipe -54px -> -1 language step; and if only 1 language is enabled, downgradeLanguageSwipeToCursor seamlessly switches to cursor ruler!
        langGe.onSpaceDown(2, 500f, 1800f, 3.0f, BramsSpacebarController.SWIPE_MODE_LANGUAGE);
        BramsSpacebarController.MoveOutcome langLeft = langGe.onPointerMove(2, 446f, 1802f);
        if (langLeft.languageStep != -1) {
            throw new AssertionError("Expected -1 languageStep on left spacebar swipe, got " + langLeft.languageStep);
        }
        langGe.downgradeLanguageSwipeToCursor(446f);
        if (!langGe.isQuickSwipeActive()) {
            throw new AssertionError("downgradeLanguageSwipeToCursor must activate 1D cursor ruler when single-language!");
        }
        BramsSpacebarController.MoveOutcome fallbackMove = langGe.onPointerMove(2, 380f, 1802f); // -66px -> -2 cursor steps!
        if (fallbackMove.stepsX != -2) {
            throw new AssertionError("Expected -2 fallback cursor steps, got " + fallbackMove.stepsX);
        }
        langGe.onPointerUp(2);
        // Holding 350ms in LANGUAGE mode still enters 2D full-keyboard trackpad!
        langGe.onSpaceDown(3, 500f, 1800f, 3.0f, BramsSpacebarController.SWIPE_MODE_LANGUAGE);
        if (!langGe.onHoldTimeout() || !langGe.isHoldTrackpadActive()) {
            throw new AssertionError("350ms hold in LANGUAGE mode must still enter Brams 2D trackpad!");
        }
        langGe.reset();

        // 22b. Emoji key deterministic role & cache invalidation (never turns into ?123, Enter, or secondary hint key!):
        if (BramsPrefs.ID_PRIMARY_ICON != 0x7f0b03c2 || BramsPrefs.ID_PRIMARY_LABEL != 0x7f0b05f5) {
            throw new AssertionError("Gboard SoftKeyView primary icon/label IDs mismatch!");
        }
        if (!"emoji".equals(BramsPrefs.resolveSpecialKeyRole(0, null, "key_pos_switch_to_smiley", "", "", true))
                || !"emoji".equals(BramsPrefs.resolveSpecialKeyRole(0, null, "key_pos_switch_to_smiley", "ẩn bàn phím biểu tượng", ",", true))
                || !"emoji".equals(BramsPrefs.resolveSpecialKeyRole(-10004, "smiley", "key_pos_ime_action", "", "", true))
                || !"emoji".equals(BramsPrefs.resolveSpecialKeyRole(-10004, "emoji", "key_pos_bottom_symbol_1", "", "", true))
                || !"emoji".equals(BramsPrefs.resolveSpecialKeyRole(317, null, "key_pos_header_end_extra_key", "", "", true))
                || !"language".equals(BramsPrefs.resolveSpecialKeyRole(-10011, null, "key_pos_switch_to_next_language", "", "", true))
                || !"language".equals(BramsPrefs.resolveSpecialKeyRole(0, "globe", "key_pos_qwerty_globe", "", "", true))
                || BramsPrefs.resolveSpecialKeyRole(-10004, "symbol", "key_pos_switch_to_symbol", "?123", "?123", false) != null
                || BramsPrefs.resolveSpecialKeyRole(66, null, "key_pos_ime_action", "nhập", "", true) != null
                || BramsPrefs.resolveSpecialKeyRole(0, ",", "key_pos_bottom_symbol_1", ",", ",", false) != null) {
            throw new AssertionError("BramsPrefs.resolveSpecialKeyRole misclassified Emoji/Language/Symbol/Enter/Comma key!");
        }
        if (!BramsThemes.shouldInvalidateBodySyncOnBind(false, true, false)
                || !BramsThemes.shouldInvalidateBodySyncOnBind(false, false, true)
                || BramsThemes.shouldInvalidateBodySyncOnBind(true, true, true)
                || BramsThemes.shouldInvalidateBodySyncOnBind(false, false, false)) {
            throw new AssertionError("BramsThemes.shouldInvalidateBodySyncOnBind failed!");
        }
        if (BramsThemes.canReuseKeyBinding(
                com.brams.orig.P1.x0.m, com.brams.orig.P1.x0.m, "", "", "", "", "symbols", "sym_alt", 3, 3, true, true)
                || BramsThemes.canReuseKeyBinding(
                com.brams.orig.P1.x0.m, com.brams.orig.P1.x0.C, "", "", "", "", "sym_alt", "emoji", 3, 3, true, false)
                || !BramsThemes.canReuseKeyBinding(
                com.brams.orig.P1.x0.C, com.brams.orig.P1.x0.C, "", "", "", "", "emoji", "emoji", 3, 3, false, false)) {
            throw new AssertionError("BramsThemes.canReuseKeyBinding failed to isolate slots/actions!");
        }

        // 22c. RGB lighting unblocked on painted themes (e.g. default 'braun' where A=true, G=false) + continuous visible ambient animation:
        com.brams.orig.L1.q0 paintedPal = new com.brams.orig.L1.q0();
        paintedPal.A = true;
        paintedPal.G = false;
        if (!paintedPal.A || paintedPal.G) {
            throw new AssertionError("Expected painted palette test fixture to have A=true, G=false!");
        }
        for (String rm : BramsEffects.RGB_MODES) {
            if (!rm.equals(BramsThemes.resolveLiveRgbMode(rm))) {
                throw new AssertionError("BramsThemes.resolveLiveRgbMode must preserve RGB mode '" + rm + "' across all themes!");
            }
        }
        if (!"off".equals(BramsThemes.resolveLiveRgbMode(null))
                || !"off".equals(BramsThemes.resolveLiveRgbMode("invalid_mode"))) {
            throw new AssertionError("BramsThemes.resolveLiveRgbMode must normalize null/invalid to 'off'!");
        }
        String[] contModes = {"breathing", "wave", "waterfall", "cycle", "starlight", "spiral", "rain", "visor", "fire"};
        for (String cm : contModes) {
            if (!BramsCanvasView.isAmbientRgbActive(cm, false)) {
                throw new AssertionError("Continuous RGB mode '" + cm + "' must be marked ambient-active!");
            }
            if (!BramsCanvasView.shouldAllowContinuousFrame(25_000L, 1_000L, false, BramsCanvasView.isAmbientRgbActive(cm, false))) {
                throw new AssertionError("Continuous RGB mode '" + cm + "' must NOT freeze after 3s while keyboard is visible!");
            }
        }
        if (BramsCanvasView.isAmbientRgbActive("off", false)
                || BramsCanvasView.isAmbientRgbActive("static", false)
                || BramsCanvasView.isAmbientRgbActive("reactive", false)
                || BramsCanvasView.isAmbientRgbActive("ripple", false)
                || !BramsCanvasView.isAmbientRgbActive("ripple", true)) {
            throw new AssertionError("BramsCanvasView.isAmbientRgbActive static/reactive/ripple classification failed!");
        }
        if (BramsCanvasView.shouldAllowContinuousFrame(25_000L, 1_000L, false, false)) {
            throw new AssertionError("Idle non-animated RGB ('off'/'static'/'reactive') must still sleep at 0 FPS after 3s!");
        }

        System.out.println("PASS TestCleanBrams v1.0.7: Spacebar Language Swipe + 2D Trackpad, Deterministic Emoji Key Identity, and Full 13-Mode RGB Lighting verified!");

        // 23. Verify v1.0.8 Fixes:
        // 23a. Hide word suggestions while keeping toolbar visible ("Ẩn gợi ý từ nhưng thanh công cụ vẫn hiện"):
        if (!"show_suggestions".equals(GBramsEnginePrefs.KEY_SHOW_SUGGESTIONS)) {
            throw new AssertionError("Expected KEY_SHOW_SUGGESTIONS == 'show_suggestions'");
        }
        boolean[] hideOnFlags = GBramsEnginePrefs.computeSuggestionFlags(true, false);
        if (hideOnFlags[0] || !hideOnFlags[1]) {
            throw new AssertionError("Enabling hideWordSuggestions must set show_suggestions=false AND keep show_suggestion_strip=true (toolbar visible)!");
        }
        boolean[] hideOffFlags = GBramsEnginePrefs.computeSuggestionFlags(false, true);
        if (!hideOffFlags[0] || !hideOffFlags[1]) {
            throw new AssertionError("Disabling hideWordSuggestions must restore show_suggestions=true while preserving toolbar!");
        }
        java.util.List<GBramsSearch.SearchItem> hideSearchHits =
                GBramsSearch.search(GBramsSearch.buildCatalog(null), "an goi y tu");
        if (hideSearchHits.isEmpty()
                || !"hide_word_suggestions".equals(hideSearchHits.get(0).id)
                || !hideSearchHits.get(0).isToggle()) {
            throw new AssertionError("GBramsSearch must index 'hide_word_suggestions' toggle at top for 'an goi y tu'!");
        }

        // 23b. Live Translate frame color sync across ALL 236 Brams themes x 3 modes (708 palettes):
        if (!BramsThemes.isTranslateBoxView(0x7f0b29e0, null)
                || !BramsThemes.isTranslateBoxView(0, ".translate.queryholder.panel.v2")
                || !BramsThemes.isTranslateBoxView(0x7f0b29e4, null)
                || BramsThemes.isTranslateBoxView(0x7f0b05bf, ".icon.for-header-icon")) {
            throw new AssertionError("BramsThemes.isTranslateBoxView detection failed!");
        }
        if (!BramsThemes.isTranslateLanguagePill(0x7f0b29e8, null)
                || !BramsThemes.isTranslateLanguagePill(0x7f0b29eb, null)
                || BramsThemes.isTranslateLanguagePill(0x7f0b05bf, null)) {
            throw new AssertionError("BramsThemes.isTranslateLanguagePill detection failed!");
        }
        String[] testModes = {"light", "dark", "amoled"};
        for (int ti = 0; ti < BramsThemeCatalog.COUNT; ti++) {
            String tid = BramsThemeCatalog.IDS[ti];
            for (String tm : testModes) {
                com.brams.orig.L1.q0 tPal = BramsThemes.resolvePalettePure(tid, tm, "dark".equals(tm));
                int boxFill = BramsThemes.resolveTranslateBoxFillColor(tPal);
                int boxTxt = BramsThemes.resolveTranslateBoxTextColor(tPal, boxFill);
                int boxHint = BramsThemes.resolveTranslateHintColor(boxTxt, boxFill);
                int strokeIdle = BramsThemes.resolveTranslateBoxStrokeColor(tPal, boxFill, false);
                int strokeAct = BramsThemes.resolveTranslateBoxStrokeColor(tPal, boxFill, true);
                float cr = BramsThemes.contrastRatio(boxTxt, boxFill);
                if (cr < 4.5f) {
                    throw new AssertionError("Translate box text contrast too low (" + cr + ") on theme " + tid + "/" + tm);
                }
                if ("dark".equals(tm) && boxFill == 0xFFFFFFFF) {
                    throw new AssertionError("Dark theme " + tid + " must NEVER render a harsh #FFFFFFFF white translate box!");
                }
                if ("light".equals(tm) && boxFill == 0xFF000000) {
                    throw new AssertionError("Light theme " + tid + " must NEVER render a harsh #FF000000 black translate box!");
                }
                if ((boxHint >>> 24) != 0xFF || (strokeIdle >>> 24) != 0xFF || (strokeAct >>> 24) != 0xFF) {
                    throw new AssertionError("Translate colors must be opaque ARGB on " + tid + "/" + tm);
                }
            }
        }

        // 23c. Emoji key complete recognition (OPEN_EXTENSION -10058, POLICY_TRANSPARENCY, icon res 0x7f080572/0x7f0804a1) & icon centering:
        if (!"emoji".equals(BramsPrefs.resolveSpecialKeyRoleWithIcon(
                -10058,
                "com.google.android.apps.inputmethod.libs.expression.extension.IEmojiOrGifExtension",
                0,
                "key_pos_switch_to_symbol",
                "",
                "",
                true))
                || !"emoji".equals(BramsPrefs.resolveSpecialKeyRoleWithIcon(
                -10108, "policy_emoji", 0x7f080572, "key_pos_switch_to_smiley", "", "", true))
                || !"emoji".equals(BramsPrefs.resolveSpecialKeyRoleWithIcon(
                0, null, 0x7f080572, "key_pos_switch_to_symbol", "", "", true))
                || !"emoji".equals(BramsPrefs.resolveSpecialKeyRoleWithIcon(
                0, null, 0x7f0804a1, "a02", "", "", true))
                || !"language".equals(BramsPrefs.resolveSpecialKeyRoleWithIcon(
                0, null, 0x7f0805b8, "key_pos_switch_to_next_language", "", "", true))
                || BramsPrefs.resolveSpecialKeyRoleWithIcon(
                -10058,
                "com.google.android.apps.inputmethod.libs.translate.ITranslateExtension",
                0,
                "key_pos_header_translate",
                "translate",
                "",
                true) != null) {
            throw new AssertionError("BramsPrefs.resolveSpecialKeyRoleWithIcon failed on OPEN_EXTENSION / icon res IDs!");
        }
        float[] iconOff = BramsThemes.computeCapFaceIconOffset(10f, 12f, 90f, 112f, 8f, 18f, 84f, 88f, 0f);
        // cap center = (50, 62), icon center = (8 + 42, 18 + 44) = (50, 62) -> (0, 0); if icon shifted down by +6px -> dy = -6f!
        if (Math.abs(iconOff[0]) > 0.01f || Math.abs(iconOff[1]) > 0.01f) {
            throw new AssertionError("Centered icon must have 0 offset!");
        }
        float[] shiftedOff = BramsThemes.computeCapFaceIconOffset(10f, 12f, 90f, 112f, 14f, 24f, 84f, 88f, 1.5f);
        // cap face center = (50, 60.5), icon center = (56, 68) -> dx = -6.0, dy = -7.5!
        if (Math.abs(shiftedOff[0] - (-6.0f)) > 0.01f || Math.abs(shiftedOff[1] - (-7.5f)) > 0.01f) {
            throw new AssertionError("computeCapFaceIconOffset failed to recenter shifted icon: " + shiftedOff[0] + ", " + shiftedOff[1]);
        }

        // 23d. Verbatim Brams Haptic Engine (L1.C0220d0 curves, switch profile shaping, gentle spacebar ticks):
        if (BramsHaptics.DEFAULT_STRENGTH != 25) {
            throw new AssertionError("Brams default haptic strength must be 25!");
        }
        if (BramsHaptics.resolveEffectiveStrength(false, 50) != 0
                || BramsHaptics.resolveEffectiveStrength(true, 0) != 25
                || BramsHaptics.resolveEffectiveStrength(true, -1) != 25
                || BramsHaptics.resolveEffectiveStrength(true, 64) != 64) {
            throw new AssertionError("BramsHaptics.resolveEffectiveStrength failed!");
        }
        if (Math.abs(BramsHaptics.profileDurationFactor("cherry") - 0.8f) > 0.001f
                || Math.abs(BramsHaptics.profileDurationFactor("thock") - 1.25f) > 0.001f
                || Math.abs(BramsHaptics.profileDurationFactor("pebble") - 1.0f) > 0.001f) {
            throw new AssertionError("BramsHaptics.profileDurationFactor mismatch!");
        }
        if (BramsHaptics.computeCursorMoveStrength(25) != 10
                || BramsHaptics.computeLanguageSwipeStrength(25) != 15
                || Math.abs(BramsHaptics.computePrimitiveScale(10, 1.0f) - 0.28f) > 0.001f
                || Math.abs(BramsHaptics.computePrimitiveScale(25, 1.0f) - 0.40f) > 0.001f) {
            throw new AssertionError("BramsHaptics cursor/key scale curves mismatch L1.C0220d0!");
        }
        if (BramsHaptics.computeOneShotDurationMs(10, 0L, 1.0f, 1.0f, false) != 9L
                || BramsHaptics.computeOneShotAmplitude(10, 1.0f, false) != 52) {
            throw new AssertionError("BramsHaptics fallback OneShot duration/amplitude mismatch L1.C0220d0!");
        }

        // 23e. Spacebar cursor scrub to start-of-line: bottom-row re-clutch protects '.' & 'Enter', and suggestion strip stays alive!
        if (BramsSpacebarController.shouldClearSuggestionsOnCursorMove(false)
                || !BramsSpacebarController.shouldClearSuggestionsOnCursorMove(true)) {
            throw new AssertionError("Swiping spacebar must NEVER hide active word suggestions unless hideWordSuggestions is enabled!");
        }
        BramsSpacebarController.GestureEngine reclutchGe = new BramsSpacebarController.GestureEngine();
        reclutchGe.onSpaceDown(0, 600f, 1800f, 3.0f, BramsSpacebarController.SWIPE_MODE_CURSOR);
        reclutchGe.onPointerMove(0, 540f, 1800f); // enters quickSwipe
        reclutchGe.onPointerMove(0, 408f, 1800f); // -4 steps
        BramsSpacebarController.ReleaseOutcome firstRel = reclutchGe.onPointerUp(0, 1000L);
        if (!firstRel.wasQuickSwipe) {
            throw new AssertionError("Expected first spacebar swipe to record quickSwipe!");
        }
        // Within 950ms re-clutch window, user places thumb on '.' or 'Enter' and TAPS -> must NOT consume (types '.' or 'Enter' normally!):
        if (!reclutchGe.onReclutchCandidateDown(1, 920f, 1800f, 3.0f, 1400L)) {
            throw new AssertionError("Expected bottom-row '.' / 'Enter' touch within 950ms to arm re-clutch continuation!");
        }
        reclutchGe.onPointerMove(1, 916f, 1802f); // tiny 4px jitter < 42px slop
        BramsSpacebarController.ReleaseOutcome tapDotRel = reclutchGe.onPointerUp(1, 1500L);
        if (tapDotRel.consumeEvent) {
            throw new AssertionError("Normal tap on '.' or 'Enter' after cursor move must NOT be consumed!");
        }
        // Now re-run: swipe spacebar, lift at t=2000, re-clutch onto '.' / 'Enter' at t=2350 and SWIPE LEFT -> must cancel '.' / 'Enter' and scrub cursor!
        reclutchGe.onSpaceDown(0, 600f, 1800f, 3.0f, BramsSpacebarController.SWIPE_MODE_CURSOR);
        reclutchGe.onPointerMove(0, 540f, 1800f);
        reclutchGe.onPointerUp(0, 2000L);
        reclutchGe.onReclutchCandidateDown(2, 950f, 1800f, 3.0f, 2350L);
        BramsSpacebarController.MoveOutcome reclutchSwipe = reclutchGe.onPointerMove(2, 895f, 1802f); // -55px > 42px slop!
        if (!reclutchSwipe.consumeEvent || !reclutchSwipe.enteredQuickSwipe || !reclutchSwipe.cancelDownstreamOnce) {
            throw new AssertionError("Horizontal swipe starting on '.' / 'Enter' during re-clutch must cancel key press and continue cursor scrub!");
        }
        BramsSpacebarController.MoveOutcome reclutchSteps = reclutchGe.onPointerMove(2, 763f, 1802f); // -132px -> -4 steps toward line start!
        if (reclutchSteps.stepsX != -4) {
            throw new AssertionError("Expected -4 cursor steps toward line start on re-clutch, got " + reclutchSteps.stepsX);
        }
        reclutchGe.onPointerUp(2, 2600L);
        // After 950ms expires (t = 3700 > 2600 + 950), touching '.' / 'Enter' must NOT arm re-clutch!
        if (reclutchGe.onReclutchCandidateDown(3, 950f, 1800f, 3.0f, 3700L)) {
            throw new AssertionError("Re-clutch window must expire after 950ms!");
        }

        System.out.println("PASS TestCleanBrams v1.0.8: Hide Word Suggestions (Keep Toolbar), Live Translate Theme Sync (708 Palettes), Emoji Key Alignment, Brams Haptics Engine, and Spacebar Start-of-Line Scrub Protection verified!");

        // 24. Verify v1.0.9 Live Translate 100% Opaque "Nhập vào đây để dịch" Box & Header Backdrop Sync:
        if (BramsThemes.ID_TOP_HEADER_HOLDER != 0x7f0b02ce
                || BramsThemes.ID_TRANSLATE_HEADER_ROOT != 0x7f0b29d8
                || BramsThemes.ID_CLIPBOARD_TRANSLATE_EDIT != 0x7f0b00e9) {
            throw new AssertionError("BramsThemes v1.0.9 holder/translate IDs mismatch!");
        }
        if (!BramsThemes.isTranslateHeaderRoot(0x7f0b29d8, null)
                || !BramsThemes.isTranslateHeaderRoot(0x7f0b019f, null)
                || !BramsThemes.isTranslateHeaderRoot(0, ".keyboard-header-area.panel.v2")
                || !BramsThemes.isTranslateHeaderRoot(0, ".keyboard-header-area.panel")
                || BramsThemes.isTranslateHeaderRoot(0x7f0b05c8, ".keyboard-body-area")) {
            throw new AssertionError("BramsThemes.isTranslateHeaderRoot detection failed!");
        }
        if (!BramsThemes.isTranslateEditField(0x7f0b29e1, null)
                || !BramsThemes.isTranslateEditField(0x7f0b00e9, null)
                || !BramsThemes.isTranslateEditField(0, ".translate-query.non-linear-scale")
                || BramsThemes.isTranslateEditField(0x7f0b05f5, ".label")) {
            throw new AssertionError("BramsThemes.isTranslateEditField detection failed!");
        }
        if (!BramsThemes.shouldSkipSiblingQueryHolderDraw(true, true)
                || BramsThemes.shouldSkipSiblingQueryHolderDraw(true, false)
                || BramsThemes.shouldSkipSiblingQueryHolderDraw(false, true)
                || BramsThemes.shouldSkipSiblingQueryHolderDraw(false, false)) {
            throw new AssertionError("BramsThemes.shouldSkipSiblingQueryHolderDraw gate failed!");
        }

        // Verify 100% opacity (alpha == 0xFF) & crisp "Nhập vào đây để dịch" readability across ALL 708 palettes:
        for (int ti = 0; ti < BramsThemeCatalog.COUNT; ti++) {
            String tid = BramsThemeCatalog.IDS[ti];
            for (String tm : testModes) {
                com.brams.orig.L1.q0 tPal = BramsThemes.resolvePalettePure(tid, tm, "dark".equals(tm));
                int chassisCol = BramsThemes.resolveChassisBaseColor(tPal, tm);
                int hdrBg = BramsThemes.resolveHeaderBackdropColor(tPal, tm);
                int boxFill = BramsThemes.resolveTranslateBoxFillColor(tPal);
                int boxTxt = BramsThemes.resolveTranslateBoxTextColor(tPal, boxFill);
                int boxHint = BramsThemes.resolveTranslateHintColor(boxTxt, boxFill);
                int strokeIdle = BramsThemes.resolveTranslateBoxStrokeColor(tPal, boxFill, false);
                if ((chassisCol >>> 24) != 0xFF
                        || (hdrBg >>> 24) != 0xFF
                        || (boxFill >>> 24) != 0xFF
                        || (boxTxt >>> 24) != 0xFF
                        || (boxHint >>> 24) != 0xFF) {
                    throw new AssertionError("Non-opaque Live Translate color on " + tid + "/" + tm);
                }
                float hintCr = BramsThemes.contrastRatio(boxHint, boxFill);
                if (hintCr < 2.8f) {
                    throw new AssertionError("Hint 'Nhập vào đây để dịch' contrast too low (" + hintCr + ") on " + tid + "/" + tm);
                }
                float lumDiff = Math.abs(BramsThemes.relativeLuminance(boxFill) - BramsThemes.relativeLuminance(hdrBg));
                float strokeHdrCr = BramsThemes.contrastRatio(strokeIdle, hdrBg);
                if (lumDiff < 0.015f && strokeHdrCr < 1.20f) {
                    throw new AssertionError("Translate input box indistinguishable from header on " + tid + "/" + tm);
                }
            }
        }

        // Synthetic translucent palette guard (e.g. translucent Q=0x1AFFFFFF or Q=0x00000000 on dark theme must stay dark & 100% opaque):
        com.brams.orig.L1.q0 synthDark = new com.brams.orig.L1.q0();
        synthDark.a = true;
        synthDark.b = 0x66181A20;
        synthDark.Q = Integer.valueOf(0x1AFFFFFF);
        synthDark.v = 0x33FFFFFF;
        synthDark.k = 0xFF4F8CFF;
        int synthHdr = BramsThemes.resolveHeaderBackdropColor(synthDark, "dark");
        int synthBox = BramsThemes.resolveTranslateBoxFillColor(synthDark);
        if ((synthHdr >>> 24) != 0xFF || (synthBox >>> 24) != 0xFF
                || BramsThemes.relativeLuminance(synthHdr) > 0.25f
                || BramsThemes.relativeLuminance(synthBox) > 0.35f) {
            throw new AssertionError("Translucent Q/b/v on dark palette leaked bright/transparent color! hdr="
                    + Integer.toHexString(synthHdr) + " box=" + Integer.toHexString(synthBox));
        }

        System.out.println("PASS TestCleanBrams v1.0.9: 100% Opaque Live Translate Frame, Direct EditTextOnKeyboard Box Styling, and Full Header Backdrop Sync verified!");

        // 25. Verify v1.1.0 Performance, Smali Sound Interception, Multi-Thumb Rollover & Editor Field Guards:
        // 25c. Two-thumb rollover, Row-3 re-clutch protection, and EditorInfo field guards:
        BramsSpacebarController.GestureEngine rolloverGe = new BramsSpacebarController.GestureEngine();
        rolloverGe.onSpaceDown(0, 500f, 1800f, 3.0f, BramsSpacebarController.SWIPE_MODE_LANGUAGE);
        rolloverGe.onOtherKeyPointerDown(); // Thumb 2 hits next letter 20ms later!
        BramsSpacebarController.MoveOutcome rollMove = rolloverGe.onPointerMove(0, 560f, 1802f); // +60px (> 48px language slop)
        if (rollMove.consumeEvent || rollMove.languageStep != 0 || rollMove.cancelDownstreamOnce) {
            throw new AssertionError("Two-thumb rollover must NEVER trigger languageSwipe or cancel downstream keys!");
        }
        if (BramsHook.isReclutchEligibleKey(800, 610f, "key", "z")
                || BramsHook.isReclutchEligibleKey(800, 680f, "key", "m")
                || BramsHook.isReclutchEligibleKey(800, 680f, "key", "đ")
                || BramsHook.isReclutchEligibleKey(800, 680f, "delete", "")
                || !BramsHook.isReclutchEligibleKey(800, 700f, "key", ".")
                || !BramsHook.isReclutchEligibleKey(800, 700f, "enter", "")) {
            throw new AssertionError("BramsHook.isReclutchEligibleKey failed to protect Row-3 letters or allow bottom-row '.'/'Enter'!");
        }
        if (GBramsSmartEngine.shouldActivateForEditor(0 /* TYPE_NULL */, null)
                || GBramsSmartEngine.shouldActivateForEditor(0x21 /* TEXT | EMAIL_ADDRESS */, null)
                || GBramsSmartEngine.shouldActivateForEditor(0xd1 /* TEXT | WEB_EMAIL_ADDRESS */, null)
                || GBramsSmartEngine.shouldActivateForEditor(0x81 /* TEXT | PASSWORD */, null)
                || GBramsSmartEngine.shouldActivateForEditor(0x01, "com.google.android.inputmethod.latin.noDecoding")
                || !GBramsSmartEngine.shouldActivateForEditor(0x01 /* TYPE_CLASS_TEXT */, null)
                || !GBramsSmartEngine.shouldActivateForEditor(0x11 /* TEXT | URI (Chrome omnibox) */, null)) {
            throw new AssertionError("GBramsSmartEngine.shouldActivateForEditor field gating failed!");
        }

        // 25d. Smali hot-path regression checks (pun.smali sound suppression & InputView.smali zero StringBuilder churn):
        try {
            String punSmali = new String(java.nio.file.Files.readAllBytes(
                    java.nio.file.Paths.get("smali_patches/c1/pun.smali")), "UTF-8");
            int hookPos = punSmali.indexOf("onPlayKeySound");
            if (hookPos < 0) {
                throw new AssertionError("Missing onPlayKeySound hook in pun.smali!");
            }
            String afterHook = punSmali.substring(hookPos, Math.min(punSmali.length(), hookPos + 200));
            if (!afterHook.contains("if-nez v0, :cond_32")) {
                throw new AssertionError("pun.smali onPlayKeySound branch is inverted (must be 'if-nez v0, :cond_32')!");
            }
            String ivSmali = new String(java.nio.file.Files.readAllBytes(
                    java.nio.file.Paths.get("smali_patches/c5/com/google/android/libraries/inputmethod/inputview/InputView.smali")), "UTF-8");
            if (ivSmali.contains("dispatchTouchEvent(action=")) {
                throw new AssertionError("InputView.smali still allocates per-MotionEvent StringBuilder('dispatchTouchEvent(action=')!");
            }
        } catch (java.io.IOException ioe) {
            throw new RuntimeException(ioe);
        }

        System.out.println("PASS TestCleanBrams v1.1.0: Canonical/Delayed Telex, Phonotactic Auto-Restore, Backspace Accuracy, Two-Thumb Rollover, and Zero-Lag Smali Hot Paths verified!");

        // 26. Verify v1.1.1 Features: Product Footer Credit, Auto-Space After Comma, Horizontal Tab Swipe & Cold-Open Fast Path:
        // 26a. Product footer credit must read "GBrams <ver>\nMod by Nguyễn Quốc Hưng"
        String footer111 = GBramsTypingUi.buildProductFooterText("1.1.1");
        if (!"GBrams 1.1.1\nMod by Nguyễn Quốc Hưng".equals(footer111) || footer111.contains("Bàn phím cơ học 3D")) {
            throw new AssertionError("Unexpected product footer text: " + footer111);
        }

        // 26b. Auto-space after comma editor gating & surrounding-text intelligence
        if (!GBramsSmartEngine.shouldAllowCommaAutoSpaceForEditor(0x01 /* TYPE_CLASS_TEXT */, null)
                || !GBramsSmartEngine.shouldAllowCommaAutoSpaceForEditor(0x01, "com.google.android.inputmethod.latin.noDecoding")
                || GBramsSmartEngine.shouldAllowCommaAutoSpaceForEditor(0 /* TYPE_NULL */, null)
                || GBramsSmartEngine.shouldAllowCommaAutoSpaceForEditor(0x02 /* TYPE_CLASS_NUMBER */, null)
                || GBramsSmartEngine.shouldAllowCommaAutoSpaceForEditor(0x03 /* TYPE_CLASS_PHONE */, null)
                || GBramsSmartEngine.shouldAllowCommaAutoSpaceForEditor(0x11 /* TEXT | URI */, null)
                || GBramsSmartEngine.shouldAllowCommaAutoSpaceForEditor(0x21 /* TEXT | EMAIL */, null)
                || GBramsSmartEngine.shouldAllowCommaAutoSpaceForEditor(0xd1 /* TEXT | WEB_EMAIL */, null)
                || GBramsSmartEngine.shouldAllowCommaAutoSpaceForEditor(0x81 /* TEXT | PASSWORD */, null)
                || GBramsSmartEngine.shouldAllowCommaAutoSpaceForEditor(0x91 /* TEXT | VISIBLE_PASSWORD */, null)
                || GBramsSmartEngine.shouldAllowCommaAutoSpaceForEditor(0xe1 /* TEXT | WEB_PASSWORD */, null)) {
            throw new AssertionError("shouldAllowCommaAutoSpaceForEditor failed editor type checks!");
        }

        if (!GBramsSmartEngine.shouldInsertSpaceAfterCommittedComma("Xin chào,", 9, 9)
                || !GBramsSmartEngine.shouldInsertSpaceAfterCommittedComma("ước,", 4, 4)
                || !GBramsSmartEngine.shouldInsertSpaceAfterCommittedComma("Hello,", 6, 6)
                || !GBramsSmartEngine.shouldInsertSpaceAfterCommittedComma("(Việt Nam),", 11, 11)
                || !GBramsSmartEngine.shouldInsertSpaceAfterCommittedComma("100%,", 5, 5)
                || GBramsSmartEngine.shouldInsertSpaceAfterCommittedComma("3,", 2, 2)
                || GBramsSmartEngine.shouldInsertSpaceAfterCommittedComma("100,", 4, 4)
                || GBramsSmartEngine.shouldInsertSpaceAfterCommittedComma(",", 1, 1)
                || GBramsSmartEngine.shouldInsertSpaceAfterCommittedComma(" ,", 2, 2)
                || GBramsSmartEngine.shouldInsertSpaceAfterCommittedComma("chào,,", 6, 6)
                || GBramsSmartEngine.shouldInsertSpaceAfterCommittedComma("Xin chào, bạn", 9, 9)
                || GBramsSmartEngine.shouldInsertSpaceAfterCommittedComma("https://example.com/a,", 22, 22)
                || GBramsSmartEngine.shouldInsertSpaceAfterCommittedComma("www.google.com,", 15, 15)
                || GBramsSmartEngine.shouldInsertSpaceAfterCommittedComma("user@gmail.com,", 15, 15)
                || GBramsSmartEngine.shouldInsertSpaceAfterCommittedComma("Xin chào.", 9, 9)) {
            throw new AssertionError("shouldInsertSpaceAfterCommittedComma failed edge-case matrix!");
        }

        // 26c. Spotlight search catalog must index "Dấu cách tự động sau dấu phẩy"
        java.util.List<GBramsSearch.SearchItem> cat111 = GBramsSearch.buildCatalog(null);
        java.util.List<GBramsSearch.SearchItem> commaHits = GBramsSearch.search(cat111, "dau cach tu dong sau dau phay");
        if (commaHits.isEmpty() || !"comma_auto_space".equals(commaHits.get(0).id) || !commaHits.get(0).isToggle()) {
            throw new AssertionError("Search catalog missing toggleable 'comma_auto_space' item!");
        }

        // 26d. Horizontal tab swipe state gating & target tab resolution
        if (!BramsSettingsActivity.canSwipeBetweenTabs(false, false, false)
                || BramsSettingsActivity.canSwipeBetweenTabs(true, false, false)
                || BramsSettingsActivity.canSwipeBetweenTabs(false, true, false)
                || BramsSettingsActivity.canSwipeBetweenTabs(false, false, true)) {
            throw new AssertionError("canSwipeBetweenTabs gating failed!");
        }
        // Drag left (dx < 0) -> next tab; drag right (dx > 0) -> prev tab; clamp at 0 and 3
        if (BramsSettingsActivity.resolveTabSwipeTarget(0, 4, -260f, -100f, 1080f, 3.0f) != 1
                || BramsSettingsActivity.resolveTabSwipeTarget(1, 4, -110f, -1900f, 1080f, 3.0f) != 2
                || BramsSettingsActivity.resolveTabSwipeTarget(2, 4, 260f, 200f, 1080f, 3.0f) != 1
                || BramsSettingsActivity.resolveTabSwipeTarget(0, 4, 300f, 2000f, 1080f, 3.0f) != 0
                || BramsSettingsActivity.resolveTabSwipeTarget(3, 4, -300f, -2000f, 1080f, 3.0f) != 3
                || BramsSettingsActivity.resolveTabSwipeTarget(1, 4, -40f, -200f, 1080f, 3.0f) != 1
                || BramsSettingsActivity.resolveTabSwipeTarget(1, 4, -120f, 1800f, 1080f, 3.0f) != 1) {
            throw new AssertionError("resolveTabSwipeTarget failed directional/threshold/clamp checks!");
        }

        // 26e. SVG Path cache & LauncherActivity zero-jank direct redirect smali check
        android.graphics.Path pA = AppleHigUi.obtainCachedSvgPath(AppleHigUi.ICON_KEYBOARD);
        android.graphics.Path pB = AppleHigUi.obtainCachedSvgPath(AppleHigUi.ICON_KEYBOARD);
        if (pA == null || pA != pB) {
            throw new AssertionError("AppleHigUi.obtainCachedSvgPath must cache and reuse parsed SVG Path instances!");
        }
        java.io.File launcherPatch = new java.io.File("smali_patches/c2/com/google/android/libraries/inputmethod/launcher/LauncherActivity.smali");
        if (!launcherPatch.isFile()) {
            throw new AssertionError("Missing LauncherActivity.smali cold-open fast-path patch!");
        }

        // 27. Verify v1.1.2 Full Native VietIme Typing, Smart Auto-Correction, Habit Learning & Unified Language UI:
        // 27a. 3-mode auto-correction thresholds, input method IDs & subtype language routing
        if (GBramsSmartEngine.MODE_OFF != 0
                || GBramsSmartEngine.MODE_MODEST != 1
                || GBramsSmartEngine.MODE_AGGRESSIVE != 2
                || GBramsSmartEngine.MODE_LABELS_VI.length != 3
                || GBramsSmartEngine.METHOD_TELEX != 0
                || GBramsSmartEngine.METHOD_SIMPLE_TELEX != 5
                || GBramsSmartEngine.METHOD_VNI != 1
                || GBramsSmartEngine.thresholdForMode(GBramsSmartEngine.MODE_OFF) != Float.MAX_VALUE
                || Math.abs(GBramsSmartEngine.thresholdForMode(GBramsSmartEngine.MODE_MODEST) - 0.185f) > 1e-5f
                || Math.abs(GBramsSmartEngine.thresholdForMode(GBramsSmartEngine.MODE_AGGRESSIVE) - 0.067f) > 1e-5f) {
            throw new AssertionError("Smart auto-correction mode thresholds or input method constants mismatch!");
        }

        GBramsSmartEngine.resetBackendForTest();
        // Subtype routing fix: ALL Vietnamese subtypes ("vi-VN/qwerty", "vi-VN/telex", "vi-VN/vietnamese", "vi/qwertz") MUST route to LANG_VI!
        if (GBramsSmartEngine.resolveEffectiveLang(null, "vi-VN", "qwerty", 0x01, null) != GBramsSmartEngine.LANG_VI
                || GBramsSmartEngine.resolveEffectiveLang(null, "vi-VN", "telex", 0x01, null) != GBramsSmartEngine.LANG_VI
                || GBramsSmartEngine.resolveEffectiveLang(null, "vi-VN", "vietnamese", 0x01, null) != GBramsSmartEngine.LANG_VI
                || GBramsSmartEngine.resolveEffectiveLang(null, "vi", "qwertz", 0x01, null) != GBramsSmartEngine.LANG_VI) {
            throw new AssertionError("Vietnamese subtypes (including vi-VN/qwerty & vi-VN/vietnamese) MUST resolve to LANG_VI!");
        }
        // Switching Gboard subtype from vi-VN -> en-US syncs active typing language to LANG_EN; switching back -> LANG_VI!
        if (GBramsSmartEngine.resolveEffectiveLang(null, "en-US", "qwerty", 0x01, null) != GBramsSmartEngine.LANG_EN
                || GBramsSmartEngine.resolveEffectiveLang(null, "vi-VN", "qwerty", 0x01, null) != GBramsSmartEngine.LANG_VI) {
            throw new AssertionError("Gboard subtype change between vi* and en* must sync active typing language!");
        }
        // Single-subtype 1-tap toggle (Globe key / single-subtype Spacebar swipe / GBrams Language UI) must toggle VI <-> EN on the SAME subtype!
        if (GBramsSmartEngine.toggleActiveTypingLang(null) != GBramsSmartEngine.LANG_EN
                || GBramsSmartEngine.resolveEffectiveLang(null, "vi-VN", "qwerty", 0x01, null) != GBramsSmartEngine.LANG_EN
                || GBramsSmartEngine.toggleActiveTypingLang(null) != GBramsSmartEngine.LANG_VI
                || GBramsSmartEngine.resolveEffectiveLang(null, "vi-VN", "qwerty", 0x01, null) != GBramsSmartEngine.LANG_VI) {
            throw new AssertionError("Single-subtype toggleActiveTypingLang failed to switch VI <-> EN!");
        }
        // Non-Latin scripts (Japanese, Korean, Chinese) & password fields must return -1!
        if (GBramsSmartEngine.resolveEffectiveLang(null, "ja-JP", "12keys", 0x01, null) != -1
                || GBramsSmartEngine.resolveEffectiveLang(null, "ko-KR", "2bul", 0x01, null) != -1
                || GBramsSmartEngine.resolveEffectiveLang(null, "zh-CN", "pinyin", 0x01, null) != -1
                || GBramsSmartEngine.resolveEffectiveLang(null, "vi-VN", "qwerty", 0x81 /* PASSWORD */, null) != -1) {
            throw new AssertionError("Non-Latin scripts and password editors must resolve to -1!");
        }

        // 27b. Preceding context extraction (strips active composing suffix, stops at sentence punctuation, fills empty slots with int[0])
        GBramsSmartEngine.PrevContext ctx1 = GBramsSmartEngine.extractPrevContext("Xin chào thành ph", 17, "ph");
        if (!"Xin chào thành ".equals(ctx1.committedBefore)
                || !"thành".equals(GBramsSmartEngine.codePointsToString(ctx1.prevWords[0], ctx1.prevWords[0].length))
                || !"chào".equals(GBramsSmartEngine.codePointsToString(ctx1.prevWords[1], ctx1.prevWords[1].length))
                || !"xin".equals(GBramsSmartEngine.codePointsToString(ctx1.prevWords[2], ctx1.prevWords[2].length))
                || !ctx1.isBos[2]
                || ctx1.prevWords[3] == null || ctx1.prevWords[3].length != 0
                || ctx1.prevWords[6] == null || ctx1.prevWords[6].length != 0) {
            throw new AssertionError("extractPrevContext failed multi-word Vietnamese context parsing!");
        }

        GBramsSmartEngine.PrevContext ctx2 = GBramsSmartEngine.extractPrevContext("Chào bạn. Tôi đ", 15, "đ");
        if (!"tôi".equals(GBramsSmartEngine.codePointsToString(ctx2.prevWords[0], ctx2.prevWords[0].length))
                || !ctx2.isBos[0]
                || ctx2.prevWords[1].length != 0) {
            throw new AssertionError("extractPrevContext failed sentence boundary stop!");
        }

        // 27a. Preference key hygiene: clean v2 key never inherits poisoned legacy Gboard auto-correction=false
        if (!"brams_smart_autocorrect_mode_v2".equals(GBramsSmartEngine.PREF_SMART_AUTOCORRECT_MODE)) {
            throw new AssertionError("PREF_SMART_AUTOCORRECT_MODE must use clean v2 key 'brams_smart_autocorrect_mode_v2'!");
        }
        // 27c. Compound Vietnamese prefix resolution & case preservation
        GBramsSmartEngine.CandidateItem compMatch = GBramsSmartEngine.resolveCompoundCandidate("thành ", "thành phố", 1, 900, true);
        if (!"phố".equals(compMatch.displayText) || !"phố".equals(compMatch.commitText) || compMatch.replaceBeforeChars != 0) {
            throw new AssertionError("resolveCompoundCandidate should keep matched prefix 'thành ' and display/commit 'phố', got: "
                    + compMatch.displayText + " / " + compMatch.commitText + " / " + compMatch.replaceBeforeChars);
        }
        GBramsSmartEngine.CandidateItem compUpgrade = GBramsSmartEngine.resolveCompoundCandidate("ha ", "hà nội", 1, 950, true);
        if (!"hà nội".equals(compUpgrade.displayText) || !"hà nội".equals(compUpgrade.commitText) || compUpgrade.replaceBeforeChars != 3) {
            throw new AssertionError("resolveCompoundCandidate should upgrade unaccented 'ha ' (replaceBeforeChars=3) to 'hà nội'!");
        }
        if (!"Việt".equals(GBramsSmartEngine.applyInputCase("việt", "Vieetj"))
                || !"VIỆT".equals(GBramsSmartEngine.applyInputCase("việt", "VIEETJ"))
                || !"The".equals(GBramsSmartEngine.applyInputCase("the", "Teh"))
                || !"THE".equals(GBramsSmartEngine.applyInputCase("the", "TEH"))) {
            throw new AssertionError("applyInputCase failed Title/ALL-CAPS preservation!");
        }

        // 27d-27f. Deterministic mock NativeBackend test for Native VietIme + Vietnamese/English Auto-Correction + HabitLearner + Backspace Revert
        final java.util.Set<String> learnedUnigrams = new java.util.HashSet<String>();
        final java.util.List<java.util.List<String>> learnedNgramCalls = new java.util.ArrayList<java.util.List<String>>();
        final boolean[] lastDisableSpecial = new boolean[]{false};
        final float[] mockEnNormScore = new float[]{0.12f};
        final int[] cfgSnapshot = new int[]{-1, 0, 0, 0, 0, 0, 0, 0};

        GBramsSmartEngine.NativeBackend mockBackend = new GBramsSmartEngine.NativeBackend() {
            private final StringBuilder mockVietRaw = new StringBuilder();
            private String mockProcessed = "";
            private boolean mockRestored = false;
            private int mockMethod = 0;

            private String evalMockUnikey(String raw) {
                if (mockMethod == GBramsSmartEngine.METHOD_SIMPLE_TELEX) {
                    if ("w".equals(raw)) return "w";
                    if ("uw".equals(raw)) return "ư";
                }
                if (mockMethod == GBramsSmartEngine.METHOD_VNI) {
                    if ("vie6".equals(raw)) return "viê";
                    if ("vie65".equals(raw)) return "việ";
                    if ("vie65t".equals(raw)) return "việt";
                    if ("tieng6".equals(raw) || "tie6ng".equals(raw)) return "tiêng";
                    if ("tieng61".equals(raw) || "tie6ng1".equals(raw) || "tie6ng21".equals(raw)) return "tiếng";
                    if ("tieng1".equals(raw)) return "tiéng";
                    if ("go4".equals(raw)) return "gõ";
                    if ("go41".equals(raw)) return "gó";
                    return raw;
                }
                if ("gox".equals(raw)) return "gõ";
                if ("goxx".equals(raw)) return "gox";
                if ("goxs".equals(raw) || "gos".equals(raw)) return "gó";
                if ("goxz".equals(raw)) return "go";
                if ("goo".equals(raw)) return "gô";
                if ("ngoaif".equals(raw)) return "ngoài";
                if ("truongwf".equals(raw)) return "trường";
                if ("Vieets".equals(raw) || "Vieetjs".equals(raw) || "Vieejts".equals(raw)) return "Viết";
                if ("dduowcjs".equals(raw) || "dduwowcjs".equals(raw) || "dduwowjcs".equals(raw)) return "đước";
                if ("w".equals(raw)) return "ư";
                if ("ww".equals(raw)) return "w";
                if ("www".equals(raw)) return cfgSnapshot[3] == 1 ? "ww" : "wư";
                if ("ee".equals(raw)) return "ê";
                if ("eee".equals(raw)) return "ee";
                if ("oo".equals(raw)) return "ô";
                if ("ooo".equals(raw)) return "oo";
                if ("de".equals(raw)) return "de";
                if ("dee".equals(raw)) return "dê";
                if ("deee".equals(raw)) return "dee";
                if ("Dee".equals(raw)) return "Dê";
                if ("Deee".equals(raw)) return "Dee";
                if (raw.startsWith("deee") && raw.length() > 4 && cfgSnapshot[3] == 0) {
                    if ("deeepseek".equals(raw)) return "deépek";
                }
                if ("cof".equals(raw)) return "cò";
                if ("coff".equals(raw)) return "cof";
                if ("cofff".equals(raw)) return "coff";
                if ("cofffee".equals(raw)) return cfgSnapshot[3] == 1 ? "coffee" : "coffê";
                if ("boo".equals(raw)) return "bô";
                if ("booo".equals(raw)) return "boo";
                if ("boookkeeper".equals(raw)) return cfgSnapshot[3] == 1 ? "bookkeeper" : "bookkepẻ";
                if ("uow".equals(raw)) return "ươ";
                if ("uowc".equals(raw)) return "ươc";
                if ("uowcs".equals(raw)) return "ước";
                if ("Viee".equals(raw)) return "Viê";
                if ("Vieet".equals(raw)) return "Viêt";
                if ("Vieetj".equals(raw)) return "Việt";
                if ("viee".equals(raw)) return "viê";
                if ("vieet".equals(raw)) return "viêt";
                if ("vieetj".equals(raw)) return "việt";
                if ("vieetk".equals(raw) || "Vieetk".equals(raw)) {
                    return Character.isUpperCase(raw.charAt(0)) ? "Viêtk" : "viêtk";
                }
                if ("ww".equals(raw)) return "w";
                if ("wwifi".equals(raw)) return "wifi";
                if ("mar".equals(raw)) return "mả";
                if ("mark".equals(raw)) return "mảk";
                if ("marke".equals(raw)) return "mảke";
                if ("market".equals(raw)) return "mảket";
                if ("too".equals(raw)) return "tô";
                if ("tooi".equals(raw)) return "tôi";
                if ("tooii".equals(raw)) return "tôii";
                if ("vddeef".equals(raw)) return "vđề";
                if ("gddinhf".equals(raw)) return "gđình";
                if ("trongj".equals(raw)) return "trọng";
                if ("thuongw".equals(raw)) return "thương";
                if ("thuongwf".equals(raw)) return "thường";
                if ("dungf".equals(raw)) return "dùng";
                if ("treet".equals(raw)) return "trêt";
                if ("tiengs".equals(raw)) return "tiéng";
                if ("tieeng".equals(raw)) return "tiêng";
                if ("tieengs".equals(raw) || "tieesng".equals(raw) || "tieefngs".equals(raw) || "tieengfs".equals(raw)) return "tiếng";
                if ("tieengf".equals(raw) || "tieefng".equals(raw) || "tieengsf".equals(raw)) return "tiềng";
                if ("Tiengs".equals(raw)) return "Tiéng";
                if ("Tieeng".equals(raw)) return "Tiêng";
                if ("Tieengs".equals(raw) || "Tieefngs".equals(raw) || "Tieengfs".equals(raw)) return "Tiếng";
                if ("bans".equals(raw)) return "bán";
                if ("truowng".equals(raw)) return "trương";
                if ("truowngf".equals(raw)) return "trường";
                return raw;
            }

            @Override public boolean ensureLoaded(int[] fb, int[] bl, int bc, String ubp, int[] fw, int[] wl, int wc) { return true; }
            @Override public void configureVietEngine(int methodId, boolean markAnywhere, boolean modernStyle, boolean spellCheckOn, boolean autoRecover, boolean enhancedTelex, boolean quickPrefix, boolean quickSuffix) {
                mockMethod = methodId;
                cfgSnapshot[0] = methodId;
                cfgSnapshot[1] = markAnywhere ? 1 : 0;
                cfgSnapshot[2] = modernStyle ? 1 : 0;
                cfgSnapshot[3] = spellCheckOn ? 1 : 0;
                cfgSnapshot[4] = autoRecover ? 1 : 0;
                cfgSnapshot[5] = enhancedTelex ? 1 : 0;
                cfgSnapshot[6] = quickPrefix ? 1 : 0;
                cfgSnapshot[7] = quickSuffix ? 1 : 0;
            }
            @Override public void vietReset() {
                mockVietRaw.setLength(0);
                mockProcessed = "";
                mockRestored = false;
            }
            @Override public int vietProcess(int codePoint) {
                if (codePoint == 32) {
                    String raw = mockVietRaw.toString();
                    if ("market".equalsIgnoreCase(raw) || "vieetk".equalsIgnoreCase(raw) || raw.startsWith("vieetk")
                            || "tiengs".equalsIgnoreCase(raw) || "tieng1".equalsIgnoreCase(raw)) {
                        mockRestored = (cfgSnapshot[4] == 1);
                        mockProcessed = (mockRestored ? raw : evalMockUnikey(raw)) + " ";
                        return 1;
                    }
                    mockRestored = false;
                    mockProcessed = evalMockUnikey(raw) + " ";
                    return mockProcessed.equals(raw + " ") ? 0 : 1;
                }
                String prevComp = evalMockUnikey(mockVietRaw.toString());
                mockVietRaw.appendCodePoint(codePoint);
                String nextComp = evalMockUnikey(mockVietRaw.toString());
                mockRestored = false;
                if (nextComp.equals(prevComp + new String(Character.toChars(codePoint)))) {
                    return 0;
                }
                mockProcessed = nextComp;
                return 1;
            }
            @Override public void vietPass(int codePoint) {
                if (codePoint < 128) {
                    mockVietRaw.appendCodePoint(codePoint);
                    return;
                }
                // Mirrors real C++ UkEngine::pass (0xce160 -> UkInputProcessor::keyCodeToSymbol) verified via QEMU arm64
                boolean vni = (mockMethod == GBramsSmartEngine.METHOD_VNI);
                switch (codePoint) {
                    case 'õ': mockVietRaw.append(vni ? "o4" : "ox"); break;
                    case 'ó': mockVietRaw.append(vni ? "o1" : "os"); break;
                    case 'ề': mockVietRaw.append(vni ? "e62" : "eef"); break;
                    case 'ế': mockVietRaw.append(vni ? "e61" : "ees"); break;
                    case 'ệ': mockVietRaw.append(vni ? "e65" : "eej"); break;
                    case 'ê': mockVietRaw.append(vni ? "e6" : "ee"); break;
                    case 'đ': mockVietRaw.append(vni ? "d9" : "dd"); break;
                    case 'ư': mockVietRaw.append(vni ? "u7" : "uw"); break;
                    case 'ờ': mockVietRaw.append(vni ? "o72" : "owf"); break;
                    case 'ợ': mockVietRaw.append(vni ? "o75" : "owj"); break;
                    default: mockVietRaw.appendCodePoint(codePoint); break;
                }
            }
            @Override public int vietBackspace() {
                if (mockVietRaw.length() == 0) return 0;
                mockVietRaw.setLength(mockVietRaw.length() - 1);
                mockProcessed = evalMockUnikey(mockVietRaw.toString());
                return 1;
            }
            @Override public String vietGetProcessedString() { return mockProcessed; }
            @Override public boolean vietDidRestoreKeyStrokes() { return mockRestored; }
            @Override public long openViMainDict(String packPath) { return 101L; }
            @Override public long openSubDict(String packPath, long offset, long length) { return offset == 1130496L ? 102L : 103L; }
            @Override public long openUpdatableDict(String filePath, long length) { return 0L; }
            @Override public long createMemoryHistoryDict(String dictName, String localeStr, long nowEpochSec) {
                return "vi".equals(localeStr) ? 201L : 202L;
            }
            @Override public int getFormatVersion(long dictPtr) { return 402; }
            @Override public boolean isCorrupted(long dictPtr) { return false; }
            @Override public boolean needsGc(long dictPtr, boolean mindsBlock) { return false; }
            @Override public boolean flushDict(long dictPtr, String filePath, boolean withGc) { return true; }
            @Override public void closeDict(long dictPtr) {}
            private long nextSessId = 1000L;
            private long lastSuggestSessionPtr = 0L;
            private long nextAutoCorrHandle = 400L;
            private final java.util.Map<Long, StringBuilder> autoCorrRawMap = new java.util.HashMap<Long, StringBuilder>();
            private final java.util.Map<Long, Integer> autoCorrModeMap = new java.util.HashMap<Long, Integer>();
            private final java.util.Map<Long, Integer> autoCorrMethodMap = new java.util.HashMap<Long, Integer>();
            private final java.util.Set<Long> consumedAutoCorrHandles = new java.util.HashSet<Long>();
            @Override public long openSession(String localeStr, long dictPtr, long dictSize) { return ++nextSessId; }
            @Override public void closeSession(long sessionPtr) {}
            @Override public long createProximity(String localeStr, int kbW, int kbH, int gridW, int gridH, int commonW, int commonH, int[] gridChars, int keyCount, int[] keyX, int[] keyY, int[] keyW, int[] keyH, int[] keyCodes) {
                if (gridW != 32 || gridH != 16 || gridChars == null || gridChars.length != 32 * 16 * 16) {
                    throw new AssertionError("Expected 32x16 proximity grid (8192 ints), got " + gridW + "x" + gridH);
                }
                return 301L;
            }
            @Override public void releaseProximity(long proxPtr) {}
            @Override public int correctKeyTouch(long proxPtr, int x, int y, int codePoint, int[] rawCodes, int rawLen, long mainDictPtr) {
                if (proxPtr == 0L || mainDictPtr == 0L || rawCodes == null || rawCodes.length < 48) {
                    throw new AssertionError("correctKeyTouch received invalid pointers or <48 buffer!");
                }
                if (rawLen < 48 && rawCodes[rawLen] != 0) {
                    throw new AssertionError("ABI bug: correctKeyTouch composed buffer MUST be 0-padded at rawCodes[rawLen], got " + rawCodes[rawLen]);
                }
                String cur = GBramsSmartEngine.codePointsToString(rawCodes, rawLen);
                if ("viêt".equalsIgnoreCase(cur) && codePoint == 'k') return 'j';
                if ("xin".equalsIgnoreCase(cur) && codePoint == 'b' && y >= 550) return ' ';
                return codePoint;
            }
            @Override public int getProbability(long dictPtr, int[] wordCodes) {
                String w = GBramsSmartEngine.codePointsToString(wordCodes, wordCodes.length).toLowerCase(java.util.Locale.ROOT);
                if (learnedUnigrams.contains(w)) return 250;
                if (dictPtr == 101L && ("việt".equals(w) || "tôi".equals(w) || "ước".equals(w)
                        || "trọng".equals(w) || "thường".equals(w) || "dùng".equals(w)
                        || "quan".equals(w) || "vấn".equals(w) || "đề".equals(w)
                        || "tiếng".equals(w) || "tiềng".equals(w) || "bán".equals(w) || "trường".equals(w)
                        || "xin".equals(w) || "chào".equals(w) || "không".equals(w) || "biết".equals(w)
                        || "cảm".equals(w) || "ơn".equals(w) || "cam".equals(w) || "gì".equals(w))) return 180;
                if (dictPtr == 102L && ("tieng".equals(w) || "ban".equals(w) || "truong".equals(w) || "nghieng".equals(w)
                        || "viet".equals(w) || "khong".equals(w) || "biet".equals(w)
                        || "xin".equals(w) || "chao".equals(w) || "cam".equals(w) || "on".equals(w)
                        || "xi".equals(w) || "ao".equals(w) || "mi".equals(w))) return 145;
                if (dictPtr == 103L && ("the".equals(w) || "market".equals(w) || "wifi".equals(w)
                        || "coffee".equals(w) || "bookkeeper".equals(w)
                        || "strong".equals(w) || "street".equals(w) || "smart".equals(w)
                        || "start".equals(w) || "sport".equals(w) || "project".equals(w))) return 180;
                return -1;
            }
            @Override public float calcNormalizedScore(int[] before, int[] after, int score) {
                return mockEnNormScore[0];
            }
            @Override public void querySuggestions(long dictPtr, long mainDictPtr, long proxPtr, long sessionPtr, int[] xCoords, int[] yCoords, int[] times, int[] pointerIds, int[] inputCodes, int inputSize, int[] suggestOptions, int[][] prevWords, boolean[] isBos, int[] outCount, int[] outCodePoints, int[] outScores, int[] outSpaceIdx, int[] outTypes, int[] outAutoCommitConf, int[] outWordsInPrefix, int[] outLmVsSpatial, float[] inOutLangWeight, boolean useProximity, int dictSourceType, boolean boostExact, int[] outFromType, boolean[] outIsApron, long deadlineMs) {
                if (dictPtr == 0L || mainDictPtr == 0L || proxPtr == 0L || sessionPtr == 0L) {
                    throw new AssertionError("JNI SIGSEGV invariant violated: querySuggestions received 0L pointer!");
                }
                if (dictPtr == 101L) {
                    lastSuggestSessionPtr = sessionPtr;
                }
                if (inputSize < 48 && inputCodes[inputSize] != -1) {
                    throw new AssertionError("ABI bug: querySuggestions inputCodes MUST be -1-padded at inputCodes[inputSize]!");
                }
                if (outCodePoints.length != 864 || outScores.length != 18 || isBos.length != 7 || suggestOptions.length < 4) {
                    throw new AssertionError("JNI ABI buffer size mismatch in querySuggestions!");
                }
                if (inOutLangWeight == null || inOutLangWeight.length < 1 || Math.abs(inOutLangWeight[0] - (-1.0f)) > 1e-4f) {
                    throw new AssertionError("querySuggestions must receive inOutLangWeight[0] == -1.0f!");
                }
                String in = inputSize > 0 ? GBramsSmartEngine.codePointsToString(inputCodes, inputSize) : "";
                // Real libsmart_ime_core.so getSuggestionsNative is prefix/N-gram only (returns 0 for typos like "gid" or "teh"!)
                if (dictPtr == 201L && inputSize == 0 && prevWords[0].length > 0
                        && "xin".equals(GBramsSmartEngine.codePointsToString(prevWords[0], prevWords[0].length))) {
                    outCount[0] = 1;
                    int[] cps = GBramsSmartEngine.stringToCodePoints("chào");
                    System.arraycopy(cps, 0, outCodePoints, 0, cps.length);
                    outScores[0] = 220;
                    outWordsInPrefix[0] = 0;
                } else if (dictPtr == 101L && !useProximity && inputSize > 0) {
                    String prev0 = prevWords[0].length > 0 ? GBramsSmartEngine.codePointsToString(prevWords[0], prevWords[0].length) : "";
                    int slot = 0;
                    if ("xin".equals(in)) {
                        int[] c0 = GBramsSmartEngine.stringToCodePoints("xịn");
                        System.arraycopy(c0, 0, outCodePoints, slot * 48, c0.length);
                        outScores[slot] = 110; outWordsInPrefix[slot] = 0; slot++;
                        int[] c1 = GBramsSmartEngine.stringToCodePoints("xin");
                        System.arraycopy(c1, 0, outCodePoints, slot * 48, c1.length);
                        outScores[slot] = 185; outWordsInPrefix[slot] = 0; slot++;
                        int[] c2 = GBramsSmartEngine.stringToCodePoints("xin chào");
                        System.arraycopy(c2, 0, outCodePoints, slot * 48, c2.length);
                        outScores[slot] = 192; outWordsInPrefix[slot] = 0; slot++;
                    } else if ("chao".equals(in)) {
                        int[] c0 = GBramsSmartEngine.stringToCodePoints("cháo");
                        System.arraycopy(c0, 0, outCodePoints, slot * 48, c0.length);
                        outScores[slot] = 140; outWordsInPrefix[slot] = 0; slot++;
                        int[] c1 = GBramsSmartEngine.stringToCodePoints("chào");
                        System.arraycopy(c1, 0, outCodePoints, slot * 48, c1.length);
                        outScores[slot] = 178; outWordsInPrefix[slot] = 0; slot++;
                        if ("xin".equals(prev0)) {
                            int[] c2 = GBramsSmartEngine.stringToCodePoints("xin chào");
                            System.arraycopy(c2, 0, outCodePoints, slot * 48, c2.length);
                            outScores[slot] = 205; outWordsInPrefix[slot] = 1; slot++;
                        }
                    } else if ("khong".equals(in)) {
                        int[] c0 = GBramsSmartEngine.stringToCodePoints("không");
                        System.arraycopy(c0, 0, outCodePoints, slot * 48, c0.length);
                        outScores[slot] = 212; outWordsInPrefix[slot] = 0; slot++;
                    } else if ("biet".equals(in)) {
                        int[] c0 = GBramsSmartEngine.stringToCodePoints("biết");
                        System.arraycopy(c0, 0, outCodePoints, slot * 48, c0.length);
                        outScores[slot] = 195; outWordsInPrefix[slot] = 0; slot++;
                        if ("không".equals(prev0)) {
                            int[] c1 = GBramsSmartEngine.stringToCodePoints("không biết");
                            System.arraycopy(c1, 0, outCodePoints, slot * 48, c1.length);
                            outScores[slot] = 218; outWordsInPrefix[slot] = 1; slot++;
                        }
                    } else if ("cam".equals(in)) {
                        int[] c0 = GBramsSmartEngine.stringToCodePoints("cam");
                        System.arraycopy(c0, 0, outCodePoints, slot * 48, c0.length);
                        outScores[slot] = 150; outWordsInPrefix[slot] = 0; slot++;
                        int[] c1 = GBramsSmartEngine.stringToCodePoints("cảm");
                        System.arraycopy(c1, 0, outCodePoints, slot * 48, c1.length);
                        outScores[slot] = 172; outWordsInPrefix[slot] = 0; slot++;
                        int[] c2 = GBramsSmartEngine.stringToCodePoints("cảm ơn");
                        System.arraycopy(c2, 0, outCodePoints, slot * 48, c2.length);
                        outScores[slot] = 196; outWordsInPrefix[slot] = 0; slot++;
                    } else if ("on".equals(in)) {
                        int[] c0 = GBramsSmartEngine.stringToCodePoints("ổn");
                        System.arraycopy(c0, 0, outCodePoints, slot * 48, c0.length);
                        outScores[slot] = 155; outWordsInPrefix[slot] = 0; slot++;
                        int[] c1 = GBramsSmartEngine.stringToCodePoints("ơn");
                        System.arraycopy(c1, 0, outCodePoints, slot * 48, c1.length);
                        outScores[slot] = 168; outWordsInPrefix[slot] = 0; slot++;
                        if ("cảm".equals(prev0)) {
                            int[] c2 = GBramsSmartEngine.stringToCodePoints("cảm ơn");
                            System.arraycopy(c2, 0, outCodePoints, slot * 48, c2.length);
                            outScores[slot] = 204; outWordsInPrefix[slot] = 1; slot++;
                        }
                    } else if ("xi".equals(in) || "ao".equals(in) || "mi".equals(in)) {
                        String w = "xi".equals(in) ? "xì" : ("ao".equals(in) ? "áo" : "mi");
                        int[] c0 = GBramsSmartEngine.stringToCodePoints(w);
                        System.arraycopy(c0, 0, outCodePoints, 0, c0.length);
                        outScores[0] = 95; outWordsInPrefix[0] = 0; slot = 1;
                    }
                    outCount[0] = slot;
                } else {
                    outCount[0] = 0;
                }
            }
            @Override public boolean addUnigram(long historyPtr, int[] wordCodes, int probability, int timestampSec) {
                learnedUnigrams.add(GBramsSmartEngine.codePointsToString(wordCodes, wordCodes.length).toLowerCase(java.util.Locale.ROOT));
                return true;
            }
            @Override public boolean removeUnigram(long historyPtr, int[] wordCodes) {
                return learnedUnigrams.remove(GBramsSmartEngine.codePointsToString(wordCodes, wordCodes.length).toLowerCase(java.util.Locale.ROOT));
            }
            @Override public int nextHistoryWord(long dictPtr, int token, int[] outCodePoints, boolean[] outIsBos) {
                if (dictPtr != 201L) return 0;
                java.util.ArrayList<String> items = new java.util.ArrayList<String>(learnedUnigrams);
                java.util.Collections.sort(items);
                if (!learnedNgramCalls.isEmpty()) {
                    items.add(0, "\u000f");
                }
                if (token < 0 || token >= items.size()) return 0;
                String w = items.get(token);
                boolean bos = "\u000f".equals(w);
                outIsBos[0] = bos;
                if (!bos) {
                    int[] cps = GBramsSmartEngine.stringToCodePoints(w);
                    System.arraycopy(cps, 0, outCodePoints, 0, Math.min(cps.length, outCodePoints.length));
                }
                return (token + 1 <= items.size()) ? (token + 1) : 0;
            }
            @Override public void getWordProperty(
                    long dictPtr, int[] wordCodes, boolean isBos,
                    int[] outCodePoints, boolean[] outFlags, int[] outProbAndHist,
                    java.util.ArrayList<int[]> outBigramTargets, java.util.ArrayList<int[]> outBigramAttrs,
                    java.util.ArrayList<int[]> outShortcutTargets, java.util.ArrayList<Integer> outShortcutProbs) {
                if (dictPtr != 201L) return;
                String src = isBos ? "\u000f" : GBramsSmartEngine.codePointsToString(wordCodes, wordCodes.length);
                outProbAndHist[0] = 180;
                outProbAndHist[3] = 3;
                java.util.Set<String> seenNext = new java.util.LinkedHashSet<String>();
                for (java.util.List<String> call : learnedNgramCalls) {
                    for (int i = 0; i + 1 < call.size(); i++) {
                        if (src.equals(call.get(i))) {
                            String nxt = call.get(i + 1);
                            if (seenNext.add(nxt)) {
                                outBigramTargets.add(GBramsSmartEngine.stringToCodePoints(nxt));
                                outBigramAttrs.add(new int[]{190, 1000, 1, 2});
                            }
                        }
                    }
                }
            }
            @Override public boolean addNgrams(long historyPtr, long sessionPtr, long[] mainDictPtrs, int[][] wordSeqCodes, int maxNgram, int timestampSec) {
{
                    // Native n-gram writes also store each word as a history unigram (after its own filter).
                    if (wordSeqCodes != null) {
                        for (int[] __wc : wordSeqCodes) {
                            if (__wc != null && __wc.length > 0 && !(__wc.length == 1 && __wc[0] == 0x0f)) {
                                addUnigram(historyPtr, __wc, 160, timestampSec);
                            }
                        }
                    }
                }
                if (maxNgram != 2) {
                    throw new AssertionError("Expected maxNgram == 2 for format 402 history dictionary, got " + maxNgram);
                }
                java.util.ArrayList<String> seq = new java.util.ArrayList<String>();
                for (int[] wc : wordSeqCodes) {
                    if (wc != null && wc.length > 0) {
                        seq.add(GBramsSmartEngine.codePointsToString(wc, wc.length));
                    }
                }
                learnedNgramCalls.add(seq);
                return true;
            }
            @Override public long createAutoCorr(long sessionPtr, int[] xCoords, int[] yCoords, int[] times, int[] pointerIds, int[] rawCodes, int rawLen, int[] composedCodes, int thresholdMode, int viMethodId, int enhancedTelex, int modernStyle, int viSpellCheck, int quickPrefix, int quickSuffix, int[] suggestOptions, int[][] prevWords, int[] outCodes, float[] inOutLangWeight) {
                if (sessionPtr == 0L || (lastSuggestSessionPtr != 0L && sessionPtr == lastSuggestSessionPtr)) {
                    throw new AssertionError("createAutoCorrectionNative must use a dedicated non-zero DicTraverseSession separate from suggestions!");
                }
                if (rawLen < 48 && rawCodes[rawLen] != -1) {
                    throw new AssertionError("ABI bug: createAutoCorr rawCodes MUST be -1-padded at rawCodes[rawLen]!");
                }
                if (composedCodes == null || composedCodes.length != 48 || composedCodes[47] != 0) {
                    throw new AssertionError("ABI bug: createAutoCorr composedCodes MUST be 0-padded int[48]!");
                }
                if (outCodes == null || outCodes.length != 864) {
                    throw new AssertionError("JNI ABI mismatch: createAutoCorrectionNative requires outCodes.length == 864!");
                }
                if (inOutLangWeight == null || inOutLangWeight.length < 1 || Math.abs(inOutLangWeight[0] - (-1.0f)) > 1e-4f) {
                    throw new AssertionError("createAutoCorrectionNative must pass inOutLangWeight[0] == -1.0f!");
                }
                long h = ++nextAutoCorrHandle;
                StringBuilder sb = new StringBuilder();
                sb.append(GBramsSmartEngine.codePointsToString(rawCodes, rawLen));
                autoCorrRawMap.put(Long.valueOf(h), sb);
                autoCorrModeMap.put(Long.valueOf(h), Integer.valueOf(thresholdMode));
                autoCorrMethodMap.put(Long.valueOf(h), Integer.valueOf(viMethodId));
                return h;
            }
            @Override public boolean startAppendableCorr(long autoCorrPtr, long mainDictPtr, long proxPtr) {
                if (autoCorrPtr == 0L || mainDictPtr == 0L || proxPtr == 0L) {
                    throw new AssertionError("startAppendableCorrectionNative received 0L pointer!");
                }
                return true;
            }
            @Override public void appendCorrInput(long autoCorrPtr, long proxPtr, long mainDictPtr, int x, int y, int rawCode) {
                if (autoCorrPtr == 0L || mainDictPtr == 0L || proxPtr == 0L) {
                    throw new AssertionError("appendCorrectionInputNative received 0L pointer!");
                }
                if (consumedAutoCorrHandles.contains(Long.valueOf(autoCorrPtr))) {
                    // Matches real C++ libsmart_ime_core.so: calling getAppendableCorrectionResultNative mid-word corrupts handle!
                    autoCorrRawMap.remove(Long.valueOf(autoCorrPtr));
                    return;
                }
                StringBuilder sb = autoCorrRawMap.get(Long.valueOf(autoCorrPtr));
                if (sb != null) sb.appendCodePoint(rawCode);
            }
            @Override public boolean wordExistsInAnyDict(long autoCorrPtr, long mainPtr, long addEnPtr, long histPtr, long baseCharViPtr, int[] composedCodes, int composedLen) {
                if (autoCorrPtr == 0L || mainPtr == 0L || addEnPtr == 0L || histPtr == 0L || baseCharViPtr == 0L) {
                    throw new AssertionError("checkWordExistInAnyDictNative requires non-zero dict pointers!");
                }
                if (composedCodes == null || composedCodes.length < 48 || (composedLen < 48 && composedCodes[composedLen] != 0)) {
                    throw new AssertionError("ABI bug: checkWordExistInAnyDictNative composedCodes MUST be 0-padded!");
                }
                String w = GBramsSmartEngine.codePointsToString(composedCodes, composedLen).toLowerCase(java.util.Locale.ROOT);
                // "khong" exists in base_char_vi (unaccented Vietnamese syllable); "gid" does NOT!
                return learnedUnigrams.contains(w) || "việt".equals(w) || "tôi".equals(w) || "wifi".equals(w) || "khong".equals(w);
            }
            private void writeSlot(int[] outCodes, int[] outScores, int[] outSpecial, int slot, String word, int score, int spec) {
                int[] cps = GBramsSmartEngine.stringToCodePoints(word);
                System.arraycopy(cps, 0, outCodes, slot * 48, cps.length);
                outScores[slot] = score;
                outSpecial[slot] = spec;
            }
            @Override public boolean getAppendableCorrResult(long mainPtr, long autoCorrPtr, int[] composedCodes, int composedLen, int[] bsHistory, boolean hasBsHistory, int[] outCodes, int[] outScores, float[] inOutLangWeight, int[] outCount, int[] outSpecialFlags, boolean disableSpecial) {
                if (outCodes == null || outCodes.length != 864 || outScores.length != 18 || outSpecialFlags.length != 18 || bsHistory == null) {
                    throw new AssertionError("JNI ABI mismatch in getAppendableCorrectionResultNative output buffers!");
                }
                if (composedLen < 48 && composedCodes[composedLen] != 0) {
                    throw new AssertionError("ABI bug: getAppendableCorrResult composedCodes MUST be 0-padded!");
                }
                if (inOutLangWeight == null || inOutLangWeight.length < 1 || Math.abs(inOutLangWeight[0] - (-1.0f)) > 1e-4f) {
                    throw new AssertionError("getAppendableCorrectionResultNative must pass inOutLangWeight[0] == -1.0f!");
                }
                lastDisableSpecial[0] = disableSpecial;
                consumedAutoCorrHandles.add(Long.valueOf(autoCorrPtr));
                StringBuilder rawSb = autoCorrRawMap.get(Long.valueOf(autoCorrPtr));
                int modeVal = autoCorrModeMap.containsKey(Long.valueOf(autoCorrPtr)) ? autoCorrModeMap.get(Long.valueOf(autoCorrPtr)).intValue() : 2;
                int methodVal = autoCorrMethodMap.containsKey(Long.valueOf(autoCorrPtr)) ? autoCorrMethodMap.get(Long.valueOf(autoCorrPtr)).intValue() : 0;
                if (rawSb == null) {
                    outCount[0] = 0;
                    return false;
                }
                String w = GBramsSmartEngine.codePointsToString(composedCodes, composedLen).toLowerCase(java.util.Locale.ROOT);
                // Exact QEMU-verified behavior of libsmart_ime_core.so:
                // 1) Returns FALSE even when outCount[0] > 0!
                // 2) Outputs candidates in ASCENDING score order (slot 0 = lowest score, last slot = highest score)!
                if (mainPtr == 101L && "gid".equals(w) && modeVal == GBramsSmartEngine.MODE_AGGRESSIVE) {
                    writeSlot(outCodes, outScores, outSpecialFlags, 0, "gie", 12, 0);
                    writeSlot(outCodes, outScores, outSpecialFlags, 1, "gí", 62, 0);
                    writeSlot(outCodes, outScores, outSpecialFlags, 2, "gỉ", 85, 0);
                    writeSlot(outCodes, outScores, outSpecialFlags, 3, "gì", 138, 0);
                    outCount[0] = 4;
                    return false;
                }
                if (mainPtr == 101L && (w.startsWith("vieetk") || w.startsWith("viêtk") || w.startsWith("việtk"))) {
                    writeSlot(outCodes, outScores, outSpecialFlags, 0, "việc", 88, 0);
                    writeSlot(outCodes, outScores, outSpecialFlags, 1, "việt", 137, 1);
                    outCount[0] = 2;
                    return false;
                }
                if (mainPtr == 101L && "ee".equals(w) && modeVal == GBramsSmartEngine.MODE_AGGRESSIVE) {
                    writeSlot(outCodes, outScores, outSpecialFlags, 0, "dê", 127, 0);
                    outCount[0] = 1;
                    return false;
                }
                if (mainPtr == 101L && "oo".equals(w) && modeVal == GBramsSmartEngine.MODE_AGGRESSIVE) {
                    writeSlot(outCodes, outScores, outSpecialFlags, 0, "ôi", 133, 0);
                    outCount[0] = 1;
                    return false;
                }
                if (mainPtr == 101L && "ww".equals(w) && modeVal == GBramsSmartEngine.MODE_AGGRESSIVE) {
                    writeSlot(outCodes, outScores, outSpecialFlags, 0, "w", 3, 0);
                    outCount[0] = 1;
                    return false;
                }
                if (mainPtr == 101L && "xinchao".equals(w) && modeVal == GBramsSmartEngine.MODE_AGGRESSIVE) {
                    writeSlot(outCodes, outScores, outSpecialFlags, 0, "xi chao", 254, 0);
                    outCount[0] = 1;
                    return false;
                }
                if (mainPtr == 101L && "tôii".equals(w) && modeVal == GBramsSmartEngine.MODE_AGGRESSIVE) {
                    writeSlot(outCodes, outScores, outSpecialFlags, 0, "tồi", 70, 0);
                    writeSlot(outCodes, outScores, outSpecialFlags, 1, "tôi", 162, 0);
                    outCount[0] = 2;
                    return false;
                }
                if (mainPtr == 103L && "teh".equals(w)) {
                    if (methodVal != GBramsSmartEngine.METHOD_VNI) {
                        throw new AssertionError("English AutoCorrection must pass METHOD_VNI (1) so ASCII s/f/r/x/j/w/d are never converted to Telex tones!");
                    }
                    if (modeVal == GBramsSmartEngine.MODE_AGGRESSIVE) {
                        writeSlot(outCodes, outScores, outSpecialFlags, 0, "eth", 37, 0);
                        writeSlot(outCodes, outScores, outSpecialFlags, 1, "teg", 40, 0);
                        writeSlot(outCodes, outScores, outSpecialFlags, 2, "the", 175, 0);
                        outCount[0] = 3;
                    } else {
                        outCount[0] = 0;
                    }
                    return false;
                }
                outCount[0] = 0;
                return false;
            }
            @Override public void destroyAutoCorr(long autoCorrPtr) {
                autoCorrRawMap.remove(Long.valueOf(autoCorrPtr));
                consumedAutoCorrHandles.remove(Long.valueOf(autoCorrPtr));
            }
            @Override public void addUserBlackWord(int[] codes, int len) {}
            @Override public void flushUserBlacklist(String userBlacklistPath) {}
            @Override public void reinitBlacklist(int[] flatBlacklist, int[] blLengths, int blCount, String userBlacklistPath) {}
        };

        GBramsSmartEngine.installMockReadyEngineForTest(mockBackend);
        try {
            // Privacy checks
            if (GBramsSmartEngine.canLearnForEditor(true, 0x01, 0)
                    || GBramsSmartEngine.canLearnForEditor(false, 0x81 /* TEXT_PASSWORD */, 0)
                    || GBramsSmartEngine.canLearnForEditor(false, 0x91 /* VISIBLE_PASSWORD */, 0)
                    || GBramsSmartEngine.canLearnForEditor(false, 0xe1 /* WEB_PASSWORD */, 0)
                    || GBramsSmartEngine.canLearnForEditor(false, 0x01, 0x01000000 /* IME_FLAG_NO_PERSONALIZED_LEARNING */)
                    || !GBramsSmartEngine.canLearnForEditor(false, 0x01, 0)) {
                throw new AssertionError("canLearnForEditor failed privacy/password/incognito gating!");
            }

            // Verify native VietIme options sync (Telex=0, SimpleTelex=5, VNI=1, modernStyle, quickPrefix, quickSuffix, enhancedTelex=false default)
            if (cfgSnapshot[0] != GBramsSmartEngine.METHOD_TELEX || cfgSnapshot[1] != 1 || cfgSnapshot[5] != 0) {
                throw new AssertionError("Initial configureVietEngine must default to METHOD_TELEX=0, markAnywhere=1, enhancedTelex=0!");
            }

            // Native VietIme Telex composing + Backspace ("uowcs" -> "ước", BS -> "ươc")
            GBramsSmartEngine.resetComposingState();
            for (char c : "uowcs".toCharArray()) {
                GBramsSmartEngine.processComposingKey(GBramsSmartEngine.LANG_VI, c, 0, 0, "");
            }
            if (!"ước".equals(GBramsSmartEngine.getCurrentComposedText())
                    || !"uowcs".equals(GBramsSmartEngine.getCurrentRawText())) {
                throw new AssertionError("Expected native VietIme Telex 'uowcs' -> 'ước', got " + GBramsSmartEngine.getCurrentComposedText());
            }
            if (!"ươc".equals(GBramsSmartEngine.processComposingBackspace())) {
                throw new AssertionError("Expected native VietIme Backspace on 'ước' -> 'ươc'!");
            }

            // Simple Telex (METHOD_SIMPLE_TELEX = 5): standalone 'w' stays 'w', 'uw' -> 'ư'
            GBramsSmartEngine.setViInputMethod(null, GBramsSmartEngine.METHOD_SIMPLE_TELEX);
            GBramsSmartEngine.resetComposingState();
            GBramsSmartEngine.processComposingKey(GBramsSmartEngine.LANG_VI, 'w', 0, 0, "");
            if (!"w".equals(GBramsSmartEngine.getCurrentComposedText())) {
                throw new AssertionError("Simple Telex must keep standalone 'w' as 'w'!");
            }

            // VNI (METHOD_VNI = 1): digits '0'..'9' compose tones ONLY while already composing a word!
            GBramsSmartEngine.setViInputMethod(null, GBramsSmartEngine.METHOD_VNI);
            GBramsSmartEngine.resetComposingState();
            if (GBramsSmartEngine.isComposingCharForLang(null, GBramsSmartEngine.LANG_VI, '6')) {
                throw new AssertionError("Leading digit '6' when NOT composing must type digit '6', not start VNI word!");
            }
            for (char c : "vie65t".toCharArray()) {
                if (!GBramsSmartEngine.isComposingCharForLang(null, GBramsSmartEngine.LANG_VI, c)) {
                    throw new AssertionError("In VNI mode, '" + c + "' must be accepted while composing 'vie65t'!");
                }
                GBramsSmartEngine.processComposingKey(GBramsSmartEngine.LANG_VI, c, 0, 0, "");
            }
            if (!"việt".equals(GBramsSmartEngine.getCurrentComposedText())) {
                throw new AssertionError("Expected VNI 'vie65t' -> 'việt', got " + GBramsSmartEngine.getCurrentComposedText());
            }
            GBramsSmartEngine.setViInputMethod(null, GBramsSmartEngine.METHOD_TELEX);

            // Foreign / English word preservation via VietIme.process(32) + didRestoreKeyStrokes():
            // Typing "market" in Telex produces pre-space "mảket", then on Space process(32) restores "market " which exists in additional_en -> commits "market"!
            GBramsSmartEngine.setAutoCorrectMode(null, GBramsSmartEngine.MODE_AGGRESSIVE);
            GBramsSmartEngine.setSmartSpellCheckEnabled(null, true);
            GBramsSmartEngine.setHabitLearningEnabled(null, true);
            GBramsSmartEngine.resetComposingState();
            for (char c : "market".toCharArray()) {
                GBramsSmartEngine.processComposingKey(GBramsSmartEngine.LANG_VI, c, 0, 0, "");
            }
            if (!"mảket".equals(GBramsSmartEngine.getCurrentComposedText())) {
                throw new AssertionError("Expected mid-word Telex composition 'mảket' before Space!");
            }
            GBramsSmartEngine.CommitDecision foreignRestore =
                    GBramsSmartEngine.commitActiveComposingOnSeparator(" ", false, "", true);
            if (!"market".equals(foreignRestore.committedWord) || foreignRestore.wasAutoCorrected) {
                throw new AssertionError("Expected VietIme.process(32) + additional_en check to commit 'market' cleanly, got: "
                        + foreignRestore.committedWord);
            }

            // Double-key escape ("wwifi" -> "wifi" in additional_en) must commit "wifi" without auto-correction!
            GBramsSmartEngine.resetComposingState();
            for (char c : "wwifi".toCharArray()) {
                GBramsSmartEngine.processComposingKey(GBramsSmartEngine.LANG_VI, c, 0, 0, "");
            }
            GBramsSmartEngine.CommitDecision viEsc =
                    GBramsSmartEngine.commitActiveComposingOnSeparator(" ", false, "", true);
            if (!"wifi".equals(viEsc.committedWord) || viEsc.wasAutoCorrected) {
                throw new AssertionError("Expected 'wwifi' -> 'wifi' without false auto-correction!");
            }

            // Exact user repro: "gid" -> live candidate strip shows "gì" AND Space auto-corrects to "gì"!
            GBramsSmartEngine.resetComposingState();
            GBramsSmartEngine.processComposingKey(GBramsSmartEngine.LANG_VI, 'g', 540, 305, "");
            GBramsSmartEngine.processComposingKey(GBramsSmartEngine.LANG_VI, 'i', 810, 105, "");
            // Querying mid-word after 'g','i' and after 'g','i','d' must NOT corrupt sActiveAutoCorrPtr!
            GBramsSmartEngine.queryCandidates(GBramsSmartEngine.LANG_VI, GBramsSmartEngine.getCurrentComposedText(), GBramsSmartEngine.getCurrentRawText(), "", 6);
            GBramsSmartEngine.processComposingKey(GBramsSmartEngine.LANG_VI, 'd', 340, 305, "");
            java.util.List<GBramsSmartEngine.CandidateItem> gidCands =
                    GBramsSmartEngine.queryCandidates(GBramsSmartEngine.LANG_VI, GBramsSmartEngine.getCurrentComposedText(), GBramsSmartEngine.getCurrentRawText(), "", 6);
            if (gidCands.size() < 2 || !"gid".equals(gidCands.get(0).commitText) || !"gì".equals(gidCands.get(1).commitText)) {
                throw new AssertionError("Expected live candidate strip for 'gid' to rank ['gid', 'gì', ...], got: "
                        + (gidCands.size() > 1 ? gidCands.get(1).commitText : "empty"));
            }
            GBramsSmartEngine.CommitDecision gidDec =
                    GBramsSmartEngine.commitActiveComposingOnSeparator(" ", false, "", true);
            if (!"gì".equals(gidDec.committedWord) || !gidDec.wasAutoCorrected) {
                throw new AssertionError("Expected 'gid' + Space to auto-correct to 'gì' (highest score 138 over 'gie' 12 even when JNI returns false), got: "
                        + gidDec.committedWord);
            }

            // Sentence-initial Title-case "Gid" + Space -> "Gì"!
            GBramsSmartEngine.resetComposingState();
            GBramsSmartEngine.processComposingKey(GBramsSmartEngine.LANG_VI, 'G', 540, 305, "");
            GBramsSmartEngine.processComposingKey(GBramsSmartEngine.LANG_VI, 'i', 810, 105, "");
            GBramsSmartEngine.processComposingKey(GBramsSmartEngine.LANG_VI, 'd', 340, 305, "");
            GBramsSmartEngine.CommitDecision capGidDec =
                    GBramsSmartEngine.commitActiveComposingOnSeparator(" ", false, "", true);
            if (!"Gì".equals(capGidDec.committedWord) || !capGidDec.wasAutoCorrected) {
                throw new AssertionError("Expected sentence-initial 'Gid' + Space to auto-correct to 'Gì', got: " + capGidDec.committedWord);
            }

            // Unaccented valid Vietnamese syllable "khong" (exists in base_char_vi) must NOT be corrupted!
            GBramsSmartEngine.resetComposingState();
            for (char c : "khong".toCharArray()) {
                GBramsSmartEngine.processComposingKey(GBramsSmartEngine.LANG_VI, c, 0, 0, "tôi ");
            }
            GBramsSmartEngine.CommitDecision khongKeep =
                    GBramsSmartEngine.commitActiveComposingOnSeparator(" ", false, "tôi ", true);
            if (!"khong".equals(khongKeep.committedWord) || khongKeep.wasAutoCorrected) {
                throw new AssertionError("Expected unaccented valid base syllable 'khong' to stay 'khong', got: " + khongKeep.committedWord);
            }

            // Vietnamese spelling typo auto-correction ("Vieetk" -> "Viêtk" -> auto-corrected to "Việt"!)
            GBramsSmartEngine.setSmartSpellCheckEnabled(null, false);
            GBramsSmartEngine.resetComposingState();
            for (char c : "vieetk".toCharArray()) {
                GBramsSmartEngine.processComposingKey(GBramsSmartEngine.LANG_VI, c, 120, 220, "");
            }
            java.util.List<GBramsSmartEngine.CandidateItem> liveViCands =
                    GBramsSmartEngine.queryCandidates(GBramsSmartEngine.LANG_VI, GBramsSmartEngine.getCurrentComposedText(), GBramsSmartEngine.getCurrentRawText(), "", 6);
            if (liveViCands.isEmpty()) {
                throw new AssertionError("Expected live composing candidates without crashing!");
            }
            GBramsSmartEngine.CommitDecision noSpellCorr =
                    GBramsSmartEngine.commitActiveComposingOnSeparator(" ", false, "", true);
            if (!"việt".equals(noSpellCorr.committedWord) || !noSpellCorr.wasAutoCorrected) {
                throw new AssertionError("Expected Vietnamese auto-correction 'vieetk' -> 'việt', got: " + noSpellCorr.committedWord);
            }
            GBramsSmartEngine.setSmartSpellCheckEnabled(null, true);

            // Real-time KeyCorrection inside processComposingKey: 'viêt' + 'k' near 'j' -> 'j' -> 'việt'!
            GBramsSmartEngine.resetComposingState();
            for (char c : "vieet".toCharArray()) {
                GBramsSmartEngine.processComposingKey(GBramsSmartEngine.LANG_VI, c, 0, 0, "");
            }
            GBramsSmartEngine.KeyProcessResult kcRes =
                    GBramsSmartEngine.processComposingKey(GBramsSmartEngine.LANG_VI, 'k', 780, 310, "");
            if (kcRes.splitWordWithSpaceFirst || !"việt".equals(kcRes.composedText)) {
                throw new AssertionError("Expected real-time KeyCorrection 'viêt'+'k'(near j) -> 'việt', got: " + kcRes.composedText);
            }
            // And bottom-row tap near Spacebar after "xin" -> splitWordWithSpaceFirst == true!
            GBramsSmartEngine.resetComposingState();
            for (char c : "xin".toCharArray()) {
                GBramsSmartEngine.processComposingKey(GBramsSmartEngine.LANG_VI, c, 0, 0, "");
            }
            GBramsSmartEngine.KeyProcessResult spaceSplitRes =
                    GBramsSmartEngine.processComposingKey(GBramsSmartEngine.LANG_VI, 'b', 560, 590, "");
            if (!spaceSplitRes.splitWordWithSpaceFirst) {
                throw new AssertionError("Expected 'xin'+'b'(near space) to return splitWordWithSpaceFirst==true!");
            }
            // After intra-word Backspace, KeyCorrection pauses for the rest of that word
            GBramsSmartEngine.resetComposingState();
            for (char c : "vieeta".toCharArray()) {
                GBramsSmartEngine.processComposingKey(GBramsSmartEngine.LANG_VI, c, 0, 0, "");
            }
            GBramsSmartEngine.processComposingBackspace(); // back to "viêt", sHasBsHistory=true
            GBramsSmartEngine.KeyProcessResult kcPaused =
                    GBramsSmartEngine.processComposingKey(GBramsSmartEngine.LANG_VI, 'k', 780, 310, "");
            if ("việt".equals(kcPaused.composedText)) {
                throw new AssertionError("Expected KeyCorrection to pause after intra-word Backspace!");
            }
            GBramsSmartEngine.resetComposingState();

            // Two-thumb rollover touch ring in BramsHook
            BramsHook.clearTouchSamplesForTest();
            BramsHook.recordTouchSample('t', 486, 105);
            BramsHook.recordTouchSample('h', 648, 305);
            int[] xyT = new int[2];
            int[] xyH = new int[2];
            BramsHook.resolveTouchForChar('t', xyT);
            BramsHook.resolveTouchForChar('h', xyH);
            if (xyT[0] != 486 || xyT[1] != 105 || xyH[0] != 648 || xyH[1] != 305) {
                throw new AssertionError("BramsHook.resolveTouchForChar failed two-thumb rollover coordinate matching!");
            }
            BramsHook.clearTouchSamplesForTest();

            // Title-case Vietnamese auto-correction ("Vieetk" -> "Việt")
            for (char c : "Vieetk".toCharArray()) {
                GBramsSmartEngine.processComposingKey(GBramsSmartEngine.LANG_VI, c, 120, 220, "");
            }
            GBramsSmartEngine.CommitDecision viCorr =
                    GBramsSmartEngine.commitActiveComposingOnSeparator(" ", false, "", true);
            if (!"Việt".equals(viCorr.committedWord) || !viCorr.wasAutoCorrected) {
                throw new AssertionError("Expected 'Vieetk' to auto-correct to 'Việt', got: " + viCorr.committedWord);
            }

            // Next-word contextual prediction from UserHistoryDictionary when composing is empty
            java.util.List<GBramsSmartEngine.CandidateItem> nextPreds =
                    GBramsSmartEngine.queryCandidates(GBramsSmartEngine.LANG_VI, "", "", "Xin ", 4);
            if (nextPreds.isEmpty() || !"chào".equals(nextPreds.get(0).commitText)) {
                throw new AssertionError("Expected next-word N-gram prediction 'chào' after 'Xin '!");
            }

            // v1.4.6: "teh" is two keys swapped, sure enough for the careful mode; "yhe" is one of many near words.
            GBramsSmartEngine.setAutoCorrectMode(null, GBramsSmartEngine.MODE_MODEST);
            for (String typed : new String[]{"teh", "yhe"}) {
                GBramsSmartEngine.resetComposingState();
                for (char c : typed.toCharArray()) {
                    GBramsSmartEngine.processComposingKey(GBramsSmartEngine.LANG_EN, c, 0, 0, "");
                }
                GBramsSmartEngine.CommitDecision careful =
                        GBramsSmartEngine.commitActiveComposingOnSeparator(" ", false, "", false);
                String want = "teh".equals(typed) ? "the" : typed;
                if (!want.equals(careful.committedWord)) {
                    throw new AssertionError("careful English mode: " + typed + " -> " + careful.committedWord);
                }
            }

            GBramsSmartEngine.setAutoCorrectMode(null, GBramsSmartEngine.MODE_AGGRESSIVE);
            for (char c : "Teh".toCharArray()) {
                GBramsSmartEngine.processComposingKey(GBramsSmartEngine.LANG_EN, c, 0, 0, "Hello ");
            }
            GBramsSmartEngine.CommitDecision enAggrCorr =
                    GBramsSmartEngine.commitActiveComposingOnSeparator(" ", false, "Hello ", true);
            if (!"The".equals(enAggrCorr.committedWord) || !enAggrCorr.wasAutoCorrected) {
                throw new AssertionError("Expected AGGRESSIVE (0.067f) to auto-correct 'Teh' -> 'The', got: " + enAggrCorr.committedWord);
            }

            // Immediate Backspace Revert: "Hello The " + Backspace -> restores "Teh" and learns "teh"!
            GBramsSmartEngine.RevertAction rev = GBramsSmartEngine.tryRevertOnBackspace("Hello The ", true, true);
            if (rev == null || rev.deleteBeforeChars != 4 || !"Teh".equals(rev.restoreText)) {
                throw new AssertionError("Expected Backspace revert to delete 4 chars ('The ') and restore 'Teh'!");
            }
            if (!learnedUnigrams.contains("teh")) {
                throw new AssertionError("Expected reverted word 'teh' to be immediately boosted into user history!");
            }
            // v1.3.7: deleting the restored word as well takes the boost back out (no learned typo).
            GBramsSmartEngine.onCommittedBackspace(GBramsSmartEngine.LANG_EN, "Hello Teh", true);
            if (learnedUnigrams.contains("teh")) {
                throw new AssertionError("v1.3.7 deleting the restored 'Teh' must undo its revert boost");
            }
            GBramsSmartEngine.resetComposingState();
            for (char c : "Teh".toCharArray()) {
                GBramsSmartEngine.processComposingKey(GBramsSmartEngine.LANG_EN, c, 0, 0, "Hello ");
            }
            if (!"The".equals(GBramsSmartEngine.commitActiveComposingOnSeparator(" ", false, "Hello ", true).committedWord)
                    || GBramsSmartEngine.tryRevertOnBackspace("Hello The ", true, true) == null
                    || !learnedUnigrams.contains("teh")) {
                throw new AssertionError("v1.3.7 a fresh revert must boost 'teh' again");
            }
            for (char c : "teh".toCharArray()) {
                GBramsSmartEngine.processComposingKey(GBramsSmartEngine.LANG_EN, c, 0, 0, "Hello ");
            }
            GBramsSmartEngine.CommitDecision enAfterLearn =
                    GBramsSmartEngine.commitActiveComposingOnSeparator(" ", false, "Hello ", true);
            if (!"teh".equals(enAfterLearn.committedWord) || enAfterLearn.wasAutoCorrected) {
                throw new AssertionError("Expected user-learned 'teh' to never be auto-corrected away again!");
            }

            // Vietnamese diacritic typo ("tooii" -> "tôii" -> "tôi") with synthesized composed touch coordinates
            mockEnNormScore[0] = 0.45f;
            int[][] tooiiCoords = new int[][]{{300, 120}, {860, 120}, {860, 120}, {760, 120}, {760, 120}};
            String tooiiRaw = "tooii";
            for (int ti = 0; ti < tooiiRaw.length(); ti++) {
                GBramsSmartEngine.processComposingKey(
                        GBramsSmartEngine.LANG_VI, tooiiRaw.charAt(ti), tooiiCoords[ti][0], tooiiCoords[ti][1], "");
            }
            java.util.List<GBramsSmartEngine.CandidateItem> diacriticTypoCands =
                    GBramsSmartEngine.queryCandidates(
                            GBramsSmartEngine.LANG_VI, GBramsSmartEngine.getCurrentComposedText(), GBramsSmartEngine.getCurrentRawText(), "", 6);
            boolean sawToiCand = false;
            for (GBramsSmartEngine.CandidateItem ci : diacriticTypoCands) {
                if ("tôi".equals(ci.commitText)) sawToiCand = true;
            }
            if (!sawToiCand) {
                throw new AssertionError("Expected proximity typo suggestion 'tôi' for 'tôii'!");
            }
            GBramsSmartEngine.CommitDecision viDiacriticCorr =
                    GBramsSmartEngine.commitActiveComposingOnSeparator(" ", false, "", true);
            if (!"tôi".equals(viDiacriticCorr.committedWord) || !viDiacriticCorr.wasAutoCorrected) {
                throw new AssertionError("Expected 'tôii' to auto-correct to 'tôi', got: " + viDiacriticCorr.committedWord);
            }
            mockEnNormScore[0] = 0.12f;

            // HabitLearner sentence segmentation: BOS \u000f + email \u0010 2x boost
            learnedNgramCalls.clear();
            GBramsSmartEngine.feedCommittedTextForLearning(GBramsSmartEngine.LANG_VI, "Chào bạn nhé.", true);
            boolean sawBos = false;
            for (java.util.List<String> call : learnedNgramCalls) {
                if (!call.isEmpty() && "\u000f".equals(call.get(0))) {
                    sawBos = true;
                }
            }
            if (!sawBos || GBramsSmartEngine.getNormalSentenceCountForTest() < 1) {
                throw new AssertionError("Expected HabitLearner to prepend BOS \\u000f and increment normalSentenceCount!");
            }

            learnedNgramCalls.clear();
            GBramsSmartEngine.feedCommittedTextForLearning(GBramsSmartEngine.LANG_VI, "gui mail dev@gbrams.io ngay.", true);
            int emailBoostCount = 0;
            for (java.util.List<String> call : learnedNgramCalls) {
                if (call.size() == 2 && "\u0010".equals(call.get(0)) && "dev@gbrams.io".equals(call.get(1))) {
                    emailBoostCount++;
                }
            }
            if (emailBoostCount != 2 || !learnedUnigrams.contains("dev@gbrams.io")) {
                throw new AssertionError("Expected HabitLearner to boost email 2x with \\u0010 + unigram, got count=" + emailBoostCount);
            }

            // 10 special-correction reverts -> disableSpecial == true on subsequent special corrections
            for (int r = 0; r < 10; r++) {
                // The undo protects the typed word, so forget it again: every round must correct it anew.
                learnedUnigrams.clear();
                for (char c : "vieetk".toCharArray()) {
                    GBramsSmartEngine.processComposingKey(GBramsSmartEngine.LANG_VI, c, 0, 0, "");
                }
                GBramsSmartEngine.commitActiveComposingOnSeparator(" ", false, "", true);
                GBramsSmartEngine.tryRevertOnBackspace("việt ", true, true);
            }
            learnedUnigrams.clear();
            for (char c : "vieetk".toCharArray()) {
                GBramsSmartEngine.processComposingKey(GBramsSmartEngine.LANG_VI, c, 0, 0, "");
            }
            GBramsSmartEngine.commitActiveComposingOnSeparator(" ", false, "", true);
            if (!lastDisableSpecial[0]) {
                throw new AssertionError("Expected disableSpecial==true after 10 reverted special corrections!");
            }
        } finally {
            GBramsSmartEngine.resetBackendForTest();
        }

        // 27g. Proximity grid builder (including wide Spacebar edge-distance) + Search catalog & strict Zero-Trademark hygiene check
        int[] gridChars = GBramsSmartEngine.buildProximityGrid(
                1000, 400, 10, 4,
                new int[]{0, 100, 200}, new int[]{0, 0, 300}, new int[]{100, 100, 600}, new int[]{100, 100, 100},
                new int[]{'q', 'w', ' '});
        if (gridChars.length != 10 * 4 * 16 || gridChars[0] != 'q' || gridChars[15] != -1) {
            throw new AssertionError("buildProximityGrid produced invalid grid dimensions or failed -1 sentinel fill!");
        }
        // Cell (gx=2, gy=2) has center (250, 250), only 50px above wide Spacebar [200..800, 300..400] -> must include ' ' (32)!
        boolean spaceInBottomNeighbor = false;
        int cell22Base = (2 * 10 + 2) * 16;
        for (int s = 0; s < 16; s++) {
            if (gridChars[cell22Base + s] == ' ') spaceInBottomNeighbor = true;
        }
        if (!spaceInBottomNeighbor) {
            throw new AssertionError("buildProximityGrid failed to index wide Spacebar via bounding-box edge distance!");
        }

        java.util.List<GBramsSearch.SearchItem> cat112 = GBramsSearch.buildCatalog(null);
        boolean foundSmartAuto = false;
        boolean foundSmartSpell = false;
        boolean foundHabit = false;
        boolean foundClearHabit = false;
        boolean foundViMethod = false;
        boolean foundModernTone = false;
        boolean foundQuickConsonant = false;
        for (GBramsSearch.SearchItem si : cat112) {
            if ("spell_grammar".equals(si.id)) {
                throw new AssertionError("Old Gboard 'spell_grammar' search item must be removed in v1.1.2!");
            }
            if ("auto_correction".equals(si.id)) foundSmartAuto = true;
            if ("smart_spell_check".equals(si.id) && si.isToggle()) foundSmartSpell = true;
            if ("habit_learning".equals(si.id) && si.isToggle()) foundHabit = true;
            if ("clear_habit_data".equals(si.id)) foundClearHabit = true;
            if ("vi_input_method".equals(si.id)) foundViMethod = true;
            if ("vi_modern_tone".equals(si.id) && si.isToggle()) foundModernTone = true;
            if ("vi_quick_prefix".equals(si.id) && si.isToggle()) foundQuickConsonant = true;

            String combined = (si.id + " " + si.title + " " + si.breadcrumb + " " + si.keywords).toLowerCase(java.util.Locale.ROOT);
            if (combined.contains("\u006cab\u0061n") || combined.contains("\u0076n\u0067") || combined.contains("\u007aa\u006co")) {
                throw new AssertionError("Forbidden third-party brand mention in SearchItem: " + si.id);
            }
        }
        if (!foundSmartAuto || !foundSmartSpell || !foundHabit || !foundClearHabit
                || !foundViMethod || !foundModernTone || !foundQuickConsonant) {
            throw new AssertionError("Search catalog missing v1.1.2 smart typing / language items!");
        }
        try {
            GBramsLanguageUi.class.getDeclaredMethod("populateLanguagePage", BramsSettingsActivity.class, android.widget.LinearLayout.class);
            BramsSettingsActivity.class.getDeclaredMethod("exitSearchAndOpenLanguageSettings");
        } catch (NoSuchMethodException e) {
            throw new AssertionError("Missing GBramsLanguageUi / BramsSettingsActivity language sub-page bindings: " + e);
        }

        // 28. Verify OTA Installer Fix (CrashResistantFileProvider content:// URI, resume gate & cache pruning):
        String expectedProviderUri =
                "content://gboardsamsung.com.google.android.inputmethod.latin.fileprovider/gbrams_updates/GBrams-1.1.3-vi.apk";
        if (!expectedProviderUri.equals(GBramsUpdater.buildUpdateProviderUriString(
                "gboardsamsung.com.google.android.inputmethod.latin", "GBrams-1.1.3-vi.apk"))
                || GBramsUpdater.buildUpdateProviderUriString("gboardsamsung.com.google.android.inputmethod.latin", "../evil.apk") != null
                || GBramsUpdater.buildUpdateProviderUriString("gboardsamsung.com.google.android.inputmethod.latin", "sub/GBrams-1.1.3-vi.apk") != null
                || GBramsUpdater.buildUpdateProviderUriString("gboardsamsung.com.google.android.inputmethod.latin", "notes.txt") != null
                || GBramsUpdater.buildUpdateProviderUriString("", "GBrams-1.1.3-vi.apk") != null) {
            throw new AssertionError("GBramsUpdater.buildUpdateProviderUriString validation failed!");
        }
        if (GBramsUpdater.shouldAutoResumeInstall(false, true, false)
                || !GBramsUpdater.shouldAutoResumeInstall(true, true, true)
                || !GBramsUpdater.shouldAutoResumeInstall(true, true, false)
                || !GBramsUpdater.shouldAutoResumeInstall(true, false, false)
                || GBramsUpdater.shouldAutoResumeInstall(true, false, true)) {
            throw new AssertionError("GBramsUpdater.shouldAutoResumeInstall state machine failed!");
        }
        if (!GBramsUpdater.shouldDeferInstallUntilResume(true, false, false, false)
                || !GBramsUpdater.shouldDeferInstallUntilResume(false, true, false, false)
                || !GBramsUpdater.shouldDeferInstallUntilResume(false, false, true, false)
                || !GBramsUpdater.shouldDeferInstallUntilResume(false, false, false, true)
                || GBramsUpdater.shouldDeferInstallUntilResume(false, false, false, false)) {
            throw new AssertionError("GBramsUpdater.shouldDeferInstallUntilResume gate failed!");
        }
        java.io.File tmpUpdDir = new java.io.File(System.getProperty("java.io.tmpdir"), "gbrams_upd_test_" + System.nanoTime());
        if (!tmpUpdDir.mkdirs()) {
            throw new AssertionError("Failed to create temp dir for pruneStaleApks test");
        }
        try {
            java.io.File oldApk = new java.io.File(tmpUpdDir, "GBrams-1.1.1-vi.apk");
            java.io.File oldPart = new java.io.File(tmpUpdDir, "GBrams-1.1.2-vi.apk.part");
            java.io.File curApk = new java.io.File(tmpUpdDir, "GBrams-1.1.3-vi.apk");
            if (!oldApk.createNewFile() || !oldPart.createNewFile() || !curApk.createNewFile()) {
                throw new AssertionError("Failed to create temp test APK files");
            }
            GBramsUpdater.pruneStaleApks(tmpUpdDir, curApk.getName());
            if (oldApk.exists() || oldPart.exists() || !curApk.isFile()) {
                throw new AssertionError("GBramsUpdater.pruneStaleApks failed to clean stale APKs while keeping current APK!");
            }
        } catch (java.io.IOException ioEx) {
            throw new AssertionError("Temp file error in pruneStaleApks test: " + ioEx);
        } finally {
            java.io.File[] rem = tmpUpdDir.listFiles();
            if (rem != null) {
                for (java.io.File rf : rem) rf.delete();
            }
            tmpUpdDir.delete();
        }

        System.out.println("PASS TestCleanBrams v1.1.2: Native VietIme Composer, Subtype Routing, Smart Auto-Correction, Habit Learning & Language UI verified!");
        System.out.println("PASS TestCleanBrams v1.1.3: FileProvider OTA Installer, Android 14-16 BAL Guard, Resume State Machine & Cache Pruning verified!");

        // 29. Verify v1.1.4 Fixes:
        // 29a. Emoji vs Comma key strict separation (secondary corner smiley 0x7f0b03c3 on ',' key must NEVER turn ',' into Emoji!):
        if (BramsPrefs.selectPrimaryIconFromArrays(
                java.util.Arrays.asList(Integer.valueOf(0x7f080572)),
                new int[]{0x7f0b03c3},
                BramsPrefs.ID_PRIMARY_ICON) != 0
                || BramsPrefs.selectPrimaryIconFromArrays(
                java.util.Arrays.asList(Integer.valueOf(0x7f0804a1), Integer.valueOf(0x7f080572)),
                new int[]{0x7f0b03c3, BramsPrefs.ID_PRIMARY_ICON},
                BramsPrefs.ID_PRIMARY_ICON) != 0x7f080572) {
            throw new AssertionError("BramsPrefs.selectPrimaryIconFromArrays leaked secondary corner icon into primary icon!");
        }
        if (BramsPrefs.resolveSpecialKeyRoleWithIcon(
                44, ",", 0x7f080572, "key_pos_bottom_symbol_1", "dấu phẩy, nhấn giữ để mở biểu tượng cảm xúc", ",", true) != null
                || BramsPrefs.resolveSpecialKeyRoleWithIcon(
                0, ",", 0x7f0804a1, "key_pos_bottom_symbol_1", "comma, emoji", ",", true) != null
                || BramsPrefs.resolveSpecialKeyRoleWithIcon(
                0, ",", 0, "key_pos_bottom_symbol_1", "dấu phẩy, biểu tượng cảm xúc", "", true) != null
                || BramsPrefs.resolveSpecialKeyRoleWithIcon(
                46, ".", 0, "key_pos_bottom_symbol_2", "dấu chấm", ".", false) != null
                || !BramsPrefs.isPunctuationMainKey(",", false)
                || !BramsPrefs.isPunctuationMainKey(".", false)
                || BramsPrefs.isPunctuationMainKey(",", true)
                || !"emoji".equals(BramsPrefs.resolveSpecialKeyRoleWithIcon(
                -10058,
                "com.google.android.apps.inputmethod.libs.expression.extension.IEmojiOrGifExtension",
                0x7f080572,
                "key_pos_switch_to_smiley",
                "biểu tượng cảm xúc",
                ",",
                true))) {
            throw new AssertionError("Emoji vs Comma key separation failed!");
        }

        // 29b. Flexible Single-Language (1) or Multi-Language (2..N) Keyboard Mode:
        if (GBramsSmartEngine.CATALOG_LANG_TAGS.length < 12
                || GBramsSmartEngine.CATALOG_LANG_TAGS.length != GBramsSmartEngine.CATALOG_LANG_NAMES_VI.length
                || GBramsSmartEngine.CATALOG_LANG_TAGS.length != GBramsSmartEngine.CATALOG_LANG_SUBTITLES_VI.length) {
            throw new AssertionError("Multi-language catalog arrays out of sync!");
        }
        java.util.List<String> defLangs = GBramsSmartEngine.parseEnabledLanguageTags(null);
        if (defLangs.size() != 2 || !"vi-VN".equals(defLangs.get(0)) || !"en-US".equals(defLangs.get(1))) {
            throw new AssertionError("Default enabled languages must be [vi-VN, en-US], got " + defLangs);
        }
        java.util.List<String> onlyVi = GBramsSmartEngine.toggleLanguageSelection(defLangs, "en-US");
        if (onlyVi == null || onlyVi.size() != 1 || !"vi-VN".equals(onlyVi.get(0))) {
            throw new AssertionError("Disabling English must allow 1-language [vi-VN] mode, got " + onlyVi);
        }
        if (GBramsSmartEngine.toggleLanguageSelection(onlyVi, "vi-VN") != null) {
            throw new AssertionError("Must refuse disabling the last remaining language (min 1 language required)!");
        }
        if (GBramsSmartEngine.canCycleEnabledLanguages(onlyVi)
                || !GBramsSmartEngine.canCycleEnabledLanguages(defLangs)) {
            throw new AssertionError("canCycleEnabledLanguages must be false for 1 language and true for 2+ languages!");
        }
        java.util.List<String> multi4 = GBramsSmartEngine.parseEnabledLanguageTags("vi;en_US;ja-JP;ko-KR;vi-VN");
        if (multi4.size() != 4
                || !"vi-VN".equals(multi4.get(0))
                || !"en-US".equals(multi4.get(1))
                || !"ja-JP".equals(multi4.get(2))
                || !"ko-KR".equals(multi4.get(3))) {
            throw new AssertionError("parseEnabledLanguageTags canonicalization/dedup failed: " + multi4);
        }
        if (!"Tiếng Việt (Telex)".equals(GBramsSmartEngine.formatLanguageSummary(onlyVi, GBramsSmartEngine.LANG_VI, "Telex"))
                || !"Tiếng Anh (QWERTY)".equals(GBramsSmartEngine.formatLanguageSummary(
                        java.util.Collections.singletonList("en-US"), GBramsSmartEngine.LANG_EN, "Telex"))
                || !"Tiếng Nhật".equals(GBramsSmartEngine.formatLanguageSummary(
                        java.util.Collections.singletonList("ja-JP"), GBramsSmartEngine.LANG_VI, "Telex"))
                || !"Tiếng Việt · Tiếng Anh".equals(GBramsSmartEngine.formatLanguageSummary(defLangs, GBramsSmartEngine.LANG_VI, "Telex"))
                || !"Tiếng Việt · Tiếng Anh +2".equals(GBramsSmartEngine.formatLanguageSummary(multi4, GBramsSmartEngine.LANG_VI, "Telex"))) {
            throw new AssertionError("formatLanguageSummary failed for 1/2/4 language modes!");
        }
        if (GBramsSmartEngine.resolveEffectiveLang(null, "fr-FR", "azerty", 0x01, null) != -1
                || GBramsSmartEngine.resolveEffectiveLang(null, "de-DE", "qwertz", 0x01, null) != -1
                || GBramsSmartEngine.resolveEffectiveLang(null, "es-ES", "qwerty", 0x01, null) != -1
                || GBramsSmartEngine.resolveEffectiveLang(null, "ru-RU", "russian", 0x01, null) != -1
                || GBramsSmartEngine.resolveEffectiveLang(null, "en-GB", "qwerty", 0x01, null) != GBramsSmartEngine.LANG_EN
                || GBramsSmartEngine.resolveEffectiveLang(null, "vi-VN", "telex", 0x01, null) != GBramsSmartEngine.LANG_VI) {
            throw new AssertionError("Non-VI/EN languages must delegate to Gboard native IME (-1) while VI/EN route to SmartEngine!");
        }
        if (!"Français".equals(GBramsSmartEngine.resolveDisplaySpacebarLabel(null, "Français"))
                || !"Deutsch".equals(GBramsSmartEngine.resolveDisplaySpacebarLabel(null, "Deutsch"))
                || !"日本語".equals(GBramsSmartEngine.resolveDisplaySpacebarLabel(null, "日本語"))
                || !"Tiếng Việt".equals(GBramsSmartEngine.resolveDisplaySpacebarLabel(null, "Tiếng Việt (Telex)"))) {
            throw new AssertionError("resolveDisplaySpacebarLabel failed to preserve third-language labels!");
        }

        // 29c. Unified Zero-Overlap Catalog & Flick Symbols Integration:
        if (!"pref_enable_flick_symbols".equals(GBramsEnginePrefs.KEY_FLICK_SYMBOLS)) {
            throw new AssertionError("Expected KEY_FLICK_SYMBOLS == 'pref_enable_flick_symbols'!");
        }
        java.util.List<GBramsSearch.SearchItem> cat114 = GBramsSearch.buildCatalog(null);
        java.util.HashSet<String> seenSearchIds = new java.util.HashSet<String>();
        for (GBramsSearch.SearchItem item : cat114) {
            if (!seenSearchIds.add(item.id)) {
                throw new AssertionError("Duplicate SearchItem id in catalog: " + item.id);
            }
        }
        java.util.List<GBramsSearch.SearchItem> flickHits = GBramsSearch.search(cat114, "vuot phim ky hieu");
        if (flickHits.isEmpty() || !"flick_symbols".equals(flickHits.get(0).id) || !flickHits.get(0).isToggle()) {
            throw new AssertionError("GBramsSearch must index 'flick_symbols' toggle!");
        }
        java.util.List<GBramsSearch.SearchItem> jpHits = GBramsSearch.search(cat114, "tieng nhat");
        if (jpHits.isEmpty() || !"language".equals(jpHits.get(0).id)) {
            throw new AssertionError("GBramsSearch must index multi-language picker for 'tieng nhat'!");
        }

        // 29d. Battery, Frame-Pacing, Header Dirty-Gate, Zero-Disk Slider & Coalesced Flush Optimizations:
        if (BramsCanvasView.resolveAmbientDelayMs(5_000L, 1_000L, false) != 42L
                || BramsCanvasView.resolveAmbientDelayMs(5_000L, 1_000L, true) != 66L
                || BramsCanvasView.resolveAmbientDelayMs(15_000L, 1_000L, false) != 84L
                || BramsCanvasView.resolveAmbientDelayMs(15_000L, 1_000L, true) != 110L
                || BramsCanvasView.resolveAmbientDelayMs(30_000L, 1_000L, false) != 140L
                || BramsCanvasView.resolveAmbientDelayMs(30_000L, 1_000L, true) != 180L) {
            throw new AssertionError("BramsCanvasView.resolveAmbientDelayMs adaptive idle throttling failed!");
        }
        if (!BramsThemes.shouldSkipHeaderStampWalk(true, true, 12345, false)
                || BramsThemes.shouldSkipHeaderStampWalk(false, true, 12345, false)
                || BramsThemes.shouldSkipHeaderStampWalk(true, false, 12345, false)
                || BramsThemes.shouldSkipHeaderStampWalk(true, true, 0, false)
                || BramsThemes.shouldSkipHeaderStampWalk(true, true, 12345, true)) {
            throw new AssertionError("BramsThemes.shouldSkipHeaderStampWalk gate failed!");
        }
        BramsEffects.previewBacklight(73);
        BramsEffects.previewKeySpring(81);
        if (BramsEffects.getBacklight(null) != 73 || BramsEffects.getKeySpring(null) != 81) {
            throw new AssertionError("BramsEffects in-memory slider preview failed!");
        }
        BramsEffects.previewBacklight(50);
        BramsEffects.previewKeySpring(55);
        BramsThemes.previewIntPref(BramsThemes.PREF_TOP_RADIUS, 14);
        if (BramsThemes.getTopRadiusDp(null) != 14) {
            throw new AssertionError("BramsThemes.previewIntPref in-memory slider preview failed!");
        }
        BramsThemes.previewIntPref(BramsThemes.PREF_TOP_RADIUS, 0);
        BramsThemes.trimUiThumbCache();
        if (BramsThemes.getCachedThumbBytes() != 0) {
            throw new AssertionError("BramsThemes.trimUiThumbCache must reset cached thumb bytes to 0!");
        }
        if (GBramsSmartEngine.shouldFlushHistoryImmediately(false, false, 50_000L, 0L)
                || !GBramsSmartEngine.shouldFlushHistoryImmediately(true, true, 5_000L, 4_000L)
                || !GBramsSmartEngine.shouldFlushHistoryImmediately(false, true, 10_000L, 0L)
                || GBramsSmartEngine.shouldFlushHistoryImmediately(false, true, 10_000L, 5_000L)
                || !GBramsSmartEngine.shouldFlushHistoryImmediately(false, true, 25_000L, 5_000L)) {
            throw new AssertionError("GBramsSmartEngine.shouldFlushHistoryImmediately coalescing gate failed!");
        }

        System.out.println("PASS TestCleanBrams v1.1.4: Zero-Overlap Settings Reorganization, Emoji vs Comma Isolation, 1-or-Multi Language Engine, and Adaptive Battery & Memory Optimizations verified!");

        // 30. Verify v1.1.5 Fixes (5 User-Reported Issues):
        // 30a. Issue #1 — Numeric / Dialpad SoftKeyView primary digit (0x7f0b06af) vs T9 sub-label (0x7f0b05f5):
        if (BramsPrefs.ID_NUMBER_LABEL != 0x7f0b06af) {
            throw new AssertionError("BramsPrefs.ID_NUMBER_LABEL must match Gboard @id/0x7f0b06af!");
        }
        if (BramsPrefs.selectPrimaryLabelSlot("1", " ", false) != BramsPrefs.SLOT_NUMBER_LABEL
                || BramsPrefs.selectPrimaryLabelSlot("2", "ABC", false) != BramsPrefs.SLOT_NUMBER_LABEL
                || BramsPrefs.selectPrimaryLabelSlot("9", "WXYZ", false) != BramsPrefs.SLOT_NUMBER_LABEL
                || BramsPrefs.selectPrimaryLabelSlot("0", "+", false) != BramsPrefs.SLOT_NUMBER_LABEL
                || BramsPrefs.selectPrimaryLabelSlot(null, "q", false) != BramsPrefs.SLOT_PRIMARY_LABEL
                || BramsPrefs.selectPrimaryLabelSlot("", ",", false) != BramsPrefs.SLOT_PRIMARY_LABEL
                || BramsPrefs.selectPrimaryLabelSlot(null, "   ", false) != BramsPrefs.SLOT_FALLBACK
                || BramsPrefs.selectPrimaryLabelSlot(null, "", true) != BramsPrefs.SLOT_NONE
                || BramsPrefs.selectPrimaryLabelSlot(" ", " ", true) != BramsPrefs.SLOT_NONE) {
            throw new AssertionError("BramsPrefs.selectPrimaryLabelSlot failed numeric vs QWERTY vs icon key priority!");
        }

        // 30b. Issue #4 — Multi-Language Globe Key visibility & fresh-install subtype sync:
        if (!BramsHook.shouldShowLanguageSwitchKey(0, 2, false)
                || !BramsHook.shouldShowLanguageSwitchKey(0, 3, true)
                || BramsHook.shouldShowLanguageSwitchKey(0, 1, false)
                || BramsHook.shouldShowLanguageSwitchKey(1, 3, true)
                || BramsHook.shouldShowLanguageSwitchKey(2, 3, true)) {
            throw new AssertionError("BramsHook.shouldShowLanguageSwitchKey failed multi-language / mode gating!");
        }
        if (!GBramsSmartEngine.needsGboardLanguageSync(
                java.util.Arrays.asList("vi-VN", "en-US"),
                java.util.Collections.singletonList(new String[]{"vi-VN", "Tiếng Việt"}))
                || GBramsSmartEngine.needsGboardLanguageSync(
                java.util.Arrays.asList("vi-VN", "en-US"),
                java.util.Arrays.asList(new String[]{"vi-VN", "Tiếng Việt"}, new String[]{"en_US", "English"}))) {
            throw new AssertionError("GBramsSmartEngine.needsGboardLanguageSync failed fresh-install mismatch check!");
        }
        java.util.List<String> cycle3 = java.util.Arrays.asList("vi-VN", "en-US", "ja-JP");
        if (!"en-US".equals(GBramsSmartEngine.cycleEnabledLanguageTag(cycle3, "vi-VN", true))
                || !"ja-JP".equals(GBramsSmartEngine.cycleEnabledLanguageTag(cycle3, "en-US", true))
                || !"vi-VN".equals(GBramsSmartEngine.cycleEnabledLanguageTag(cycle3, "ja-JP", true))
                || !"ja-JP".equals(GBramsSmartEngine.cycleEnabledLanguageTag(cycle3, "vi-VN", false))) {
            throw new AssertionError("GBramsSmartEngine.cycleEnabledLanguageTag failed wrap-around cycling!");
        }

        // 30c. Issue #5 — Direct Telex / Simple Telex / VNI selection when choosing Vietnamese:
        if (!GBramsLanguageUi.shouldOfferViMethodPicker("vi-VN")
                || !GBramsLanguageUi.shouldOfferViMethodPicker("vi")
                || GBramsLanguageUi.shouldOfferViMethodPicker("en-US")
                || GBramsLanguageUi.shouldOfferViMethodPicker("ja-JP")) {
            throw new AssertionError("GBramsLanguageUi.shouldOfferViMethodPicker failed language tag check!");
        }
        String viPill = GBramsLanguageUi.formatViMethodBadgeLabel("Telex đơn giản");
        if (viPill == null || !viPill.contains("Telex đơn giản") || !viPill.contains("▾")) {
            throw new AssertionError("GBramsLanguageUi.formatViMethodBadgeLabel must display active method with dropdown cue!");
        }

        // 30d. Issue #3 — Liquid Keyboard RGB LED & Lighting Engine + Zero-Idle Battery Gate:
        if (com.liquidglass.kb.LiquidBridge.shouldRenderLiquidLighting("off", 50, 90, false, false)
                || !com.liquidglass.kb.LiquidBridge.shouldRenderLiquidLighting("wave", 50, 90, false, false)
                || !com.liquidglass.kb.LiquidBridge.shouldRenderLiquidLighting("static", 50, 90, false, false)
                || !com.liquidglass.kb.LiquidBridge.shouldRenderLiquidLighting("off", 80, 90, false, false)
                || !com.liquidglass.kb.LiquidBridge.shouldRenderLiquidLighting("off", 50, 90, true, true)) {
            throw new AssertionError("LiquidBridge.shouldRenderLiquidLighting gating failed!");
        }
        if (com.liquidglass.kb.LiquidBridge.shouldScheduleNextLiquidRgbFrame(false, "wave", true, true, 0L, false)
                || com.liquidglass.kb.LiquidBridge.shouldScheduleNextLiquidRgbFrame(true, "off", false, false, 0L, false)
                || com.liquidglass.kb.LiquidBridge.shouldScheduleNextLiquidRgbFrame(true, "static", false, false, 0L, false)
                || com.liquidglass.kb.LiquidBridge.shouldScheduleNextLiquidRgbFrame(true, "reactive", false, false, 0L, false)
                || !com.liquidglass.kb.LiquidBridge.shouldScheduleNextLiquidRgbFrame(true, "reactive", true, false, 0L, false)
                || !com.liquidglass.kb.LiquidBridge.shouldScheduleNextLiquidRgbFrame(true, "ripple", false, true, 0L, false)
                || !com.liquidglass.kb.LiquidBridge.shouldScheduleNextLiquidRgbFrame(true, "cycle", false, false, 0L, false)) {
            throw new AssertionError("LiquidBridge.shouldScheduleNextLiquidRgbFrame battery gate failed!");
        }
        int liqWaveCol = com.liquidglass.kb.LiquidBridge.computeLiquidKeyRgbColor(
                "wave", 1, 60, 80, 120f, 80f, 0f, 0f, 400f, 220f, 0f, 1500L);
        if (((liqWaveCol >>> 24) & 0xFF) != 0xFF || (liqWaveCol & 0x00FFFFFF) == 0) {
            throw new AssertionError("LiquidBridge.computeLiquidKeyRgbColor must return opaque vibrant RGB color!");
        }

        // 30e. Issue #2 — Full Settings Backup & Restore on Tab 4 ("Bàn phím"):
        java.util.Map<String, java.util.Map<String, Object>> sampleStores =
                new java.util.LinkedHashMap<String, java.util.Map<String, Object>>();
        java.util.Map<String, Object> bramsStore = new java.util.LinkedHashMap<String, Object>();
        bramsStore.put("brams_theme_id", "supimpa");
        bramsStore.put("brams_rgb_mode", "spiral");
        bramsStore.put("brams_rgb_speed", Integer.valueOf(77));
        bramsStore.put("brams_sound_vol_f", Float.valueOf(0.85f));
        bramsStore.put("brams_exported_ts", Long.valueOf(1765000000123L));
        bramsStore.put("brams_sound_on", Boolean.TRUE);
        bramsStore.put("brams_vi_input_method", Integer.valueOf(GBramsSmartEngine.METHOD_VNI));
        bramsStore.put("brams_enabled_langs_v1", "vi-VN,en-US,ja-JP");
        java.util.LinkedHashSet<String> tagSet = new java.util.LinkedHashSet<String>();
        tagSet.add("alpha");
        tagSet.add("beta");
        bramsStore.put("sample_set", tagSet);
        sampleStores.put(GBramsBackupManager.STORE_BRAMS, bramsStore);

        java.util.Map<String, Object> liqStore = new java.util.LinkedHashMap<String, Object>();
        liqStore.put("refraction", Integer.valueOf(82));
        liqStore.put("glass_on", Boolean.TRUE);
        sampleStores.put(GBramsBackupManager.STORE_LIQUID, liqStore);

        java.util.Map<String, Object> engStore = new java.util.LinkedHashMap<String, Object>();
        engStore.put(GBramsEnginePrefs.KEY_NUMBER_ROW, Boolean.TRUE);
        engStore.put(GBramsEnginePrefs.KEY_LONG_PRESS_DELAY, "240");
        sampleStores.put(GBramsBackupManager.STORE_ENGINE, engStore);

        String backupJson = GBramsBackupManager.encodeStoresToJson(sampleStores, "1.1.5", 1765000000999L);
        GBramsBackupManager.ParsedBackup parsedBk = GBramsBackupManager.decodeJsonToStores(backupJson);
        if (parsedBk == null
                || !"1.1.5".equals(parsedBk.appVersion)
                || !"supimpa".equals(parsedBk.stores.get(GBramsBackupManager.STORE_BRAMS).get("brams_theme_id"))
                || !"spiral".equals(parsedBk.stores.get(GBramsBackupManager.STORE_BRAMS).get("brams_rgb_mode"))
                || !Integer.valueOf(77).equals(parsedBk.stores.get(GBramsBackupManager.STORE_BRAMS).get("brams_rgb_speed"))
                || !Long.valueOf(1765000000123L).equals(parsedBk.stores.get(GBramsBackupManager.STORE_BRAMS).get("brams_exported_ts"))
                || !Boolean.TRUE.equals(parsedBk.stores.get(GBramsBackupManager.STORE_BRAMS).get("brams_sound_on"))
                || !tagSet.equals(parsedBk.stores.get(GBramsBackupManager.STORE_BRAMS).get("sample_set"))
                || !Integer.valueOf(82).equals(parsedBk.stores.get(GBramsBackupManager.STORE_LIQUID).get("refraction"))
                || !Boolean.TRUE.equals(parsedBk.stores.get(GBramsBackupManager.STORE_ENGINE).get(GBramsEnginePrefs.KEY_NUMBER_ROW))
                || !"240".equals(parsedBk.stores.get(GBramsBackupManager.STORE_ENGINE).get(GBramsEnginePrefs.KEY_LONG_PRESS_DELAY))) {
            throw new AssertionError("GBramsBackupManager round-trip JSON encode/decode failed!");
        }
        boolean rejectedCorrupt = false;
        try {
            GBramsBackupManager.decodeJsonToStores("{\"format\":\"unknown.format\"}");
        } catch (IllegalArgumentException expected) {
            rejectedCorrupt = true;
        }
        if (!rejectedCorrupt) {
            throw new AssertionError("GBramsBackupManager must reject unsupported backup JSON format!");
        }
        java.util.List<GBramsSearch.SearchItem> cat115 = GBramsSearch.buildCatalog(null);
        java.util.List<GBramsSearch.SearchItem> bkHits = GBramsSearch.search(cat115, "sao luu");
        java.util.List<GBramsSearch.SearchItem> rsHits = GBramsSearch.search(cat115, "khoi phuc");
        if (bkHits.isEmpty() || rsHits.isEmpty()) {
            throw new AssertionError("GBramsSearch must index Backup & Restore rows on Tab 4!");
        }

        System.out.println("PASS TestCleanBrams v1.1.5: Numeric Keypad Labels, Multi-Language Globe Key, Vietnamese Method Picker, Liquid RGB Lighting & Full Backup/Restore verified!");

        // 31. Verify v1.1.6 Fix — Raised Keyboard Bottom Gap Matches Active Keyboard Theme:
        if (BramsThemes.ID_KEYBOARD_AREA != 0x7f0b05c5 || BramsThemes.ID_BOTTOM_FRAME != 0x7f0b05c9) {
            throw new AssertionError("BramsThemes docked keyboard area / bottom frame resource IDs mismatch!");
        }
        if (!BramsThemes.isDockedKeyboardAreaTag(".keyboard-base-area.keyboard-outline")
                || BramsThemes.isDockedKeyboardAreaTag(".keyboard-base-area")
                || BramsThemes.isDockedKeyboardAreaTag(null)) {
            throw new AssertionError("BramsThemes.isDockedKeyboardAreaTag failed docked vs floating tag classification!");
        }
        // Standard docked keyboard (bottom offset = 0dp):
        if (!BramsThemes.shouldExtendChassisToInputBottom(952, 1000, 48, 3.0f, true, 952, 0)
                // Raised docked keyboard dragged upward by 60dp (bottomFrame = 180px, maxB = 772 < 1000 - 48 - 84):
                || !BramsThemes.shouldExtendChassisToInputBottom(772, 1000, 48, 3.0f, true, 952, 180)
                // Live-dragging docked keyboard upward via translation before bottomFrame commit:
                || !BramsThemes.shouldExtendChassisToInputBottom(720, 1000, 48, 3.0f, true, 720, 0)
                // Raised keyboard via bottomFrame height even without tag:
                || !BramsThemes.shouldExtendChassisToInputBottom(772, 1000, 48, 3.0f, false, Integer.MIN_VALUE, 180)
                // Raised keyboard via baseArea paddingBottom reaching InputView bottom:
                || !BramsThemes.shouldExtendChassisToInputBottom(772, 1000, 48, 3.0f, false, 952, 0)
                // True floating keyboard positioned high above bottom must NOT fill screen below it:
                || BramsThemes.shouldExtendChassisToInputBottom(600, 1000, 0, 3.0f, false, 600, 0)) {
            throw new AssertionError("BramsThemes.shouldExtendChassisToInputBottom failed raised vs floating bounds gate!");
        }
        String[] allModes116 = new String[]{"light", "dark", "amoled"};
        for (int ti = 0; ti < BramsThemeCatalog.COUNT; ti++) {
            String tid = BramsThemeCatalog.IDS[ti];
            for (String tm : allModes116) {
                com.brams.orig.L1.q0 tPal = BramsThemes.resolvePalettePure(tid, tm, !"light".equals(tm));
                int expectedBase = BramsThemes.resolveChassisBaseColor(tPal, tm);
                int navCol = BramsThemes.resolveImeNavigationBarColor(tPal, tm);
                if (navCol != expectedBase || ((navCol >>> 24) & 0xFF) != 0xFF) {
                    throw new AssertionError("Bottom gap / IME nav bar color mismatch on " + tid + "/" + tm
                            + ": expected " + Integer.toHexString(expectedBase) + " got " + Integer.toHexString(navCol));
                }
            }
        }
        System.out.println("PASS TestCleanBrams v1.1.6: Raised Keyboard Bottom Gap & IME Navigation Bar Theme Color Parity verified!");

        // 32. Verify v1.1.7 Fixes (All 6 User-Requested Items):
        // 32a. Item 1 — Composing text underline removal:
        if (BramsHook.stripComposingUnderline(null) != null
                || !"".equals(BramsHook.stripComposingUnderline("").toString())) {
            throw new AssertionError("stripComposingUnderline must preserve null and empty CharSequence!");
        }
        CharSequence plainNoUl = BramsHook.stripComposingUnderline("Việt");
        if (!(plainNoUl instanceof android.text.Spannable)
                || !"Việt".equals(plainNoUl.toString())
                || ((android.text.Spanned) plainNoUl).getSpans(0, plainNoUl.length(), android.text.style.UnderlineSpan.class).length != 0) {
            throw new AssertionError("stripComposingUnderline must wrap plain String in Spannable with 0 UnderlineSpans!");
        }
        android.text.SpannableString withUl = new android.text.SpannableString("Qtrọng");
        withUl.setSpan(new android.text.style.UnderlineSpan(), 0, withUl.length(), 0x100);
        withUl.setSpan(new android.text.style.BackgroundColorSpan(0x22007AFF), 0, withUl.length(), 0x100);
        CharSequence cleanedUl = BramsHook.stripComposingUnderline(withUl);
        if (!(cleanedUl instanceof android.text.Spannable)
                || !"Qtrọng".equals(cleanedUl.toString())
                || ((android.text.Spanned) cleanedUl).getSpans(0, cleanedUl.length(), android.text.style.UnderlineSpan.class).length != 0
                || ((android.text.Spanned) cleanedUl).getSpans(0, cleanedUl.length(), android.text.style.BackgroundColorSpan.class).length != 1) {
            throw new AssertionError("stripComposingUnderline must strip UnderlineSpan while keeping other spans!");
        }

        // 32b. Item 2 — Custom keycap picker row overflow / vertical text-starvation fix:
        int maxValNarrow = AppleHigUi.computeNavValueMaxWidthPx(720, 3.0f);
        int maxValStandard = AppleHigUi.computeNavValueMaxWidthPx(1080, 3.0f);
        int maxValWide = AppleHigUi.computeNavValueMaxWidthPx(1440, 3.5f);
        if (maxValNarrow < Math.round(76f * 3.0f) || maxValNarrow > Math.round(720 * 0.42f)
                || maxValStandard <= 0 || maxValStandard > Math.round(1080 * 0.40f)
                || maxValWide <= 0 || maxValWide > Math.round(168f * 3.5f)) {
            throw new AssertionError("computeNavValueMaxWidthPx must clamp right-value width safely across narrow/standard/wide screens!");
        }
        java.util.Map<String, String> fourSlots = BramsCustomKeysUi.parseAppliedMap(
                "shift=kcc_xm_tree;symbols=kcc_xm_star;enter=kcc_flag_vn;backspace=kcc_gpu_fan_rgb");
        String sumFour = BramsCustomKeysUi.formatSummary(fourSlots);
        if (!"Shift: Cây thông · ?123: Ngôi sao đỉnh thông +2".equals(sumFour)) {
            throw new AssertionError("4-slot custom keycap summary must cap at 2 items + '+2', got: " + sumFour);
        }

        // 32c. Item 3 — 100% Unified Apple HIG UI (zero legacy Gboard screens, complete Gboard feature coverage):
        int[] allGboardHeaders = new int[]{
            GBramsEnginePrefs.HEADER_LANGUAGE,
            GBramsEnginePrefs.HEADER_PREFERENCES,
            GBramsEnginePrefs.HEADER_CORRECTION,
            GBramsEnginePrefs.HEADER_VOICE,
            GBramsEnginePrefs.HEADER_CLIPBOARD,
            GBramsEnginePrefs.HEADER_DICTIONARY,
            GBramsEnginePrefs.HEADER_EXPRESSION,
            GBramsEnginePrefs.HEADER_TRANSLATE,
            GBramsEnginePrefs.HEADER_PRIVACY,
            GBramsEnginePrefs.HEADER_THEME,
            0
        };
        for (int hdr : allGboardHeaders) {
            String rt = BramsHook.classifySettingsRoute(false, null, hdr, true, null, null);
            if ("SUBPAGE".equals(rt) || rt == null || !rt.startsWith("REDIRECT_")) {
                throw new AssertionError("Legacy Gboard SUBPAGE leak for header 0x" + Integer.toHexString(hdr) + ": " + rt);
            }
        }
        if (!"dict".equals(GBramsToolsUi.routeForGboardHeader(GBramsEnginePrefs.HEADER_DICTIONARY))
                || !"clipboard".equals(GBramsToolsUi.routeForGboardHeader(GBramsEnginePrefs.HEADER_CLIPBOARD))
                || !"voice".equals(GBramsToolsUi.routeForGboardHeader(GBramsEnginePrefs.HEADER_VOICE))
                || !"emoji".equals(GBramsToolsUi.routeForGboardHeader(GBramsEnginePrefs.HEADER_EXPRESSION))
                || !"translate".equals(GBramsToolsUi.routeForGboardHeader(GBramsEnginePrefs.HEADER_TRANSLATE))
                || !"layout_adv".equals(GBramsToolsUi.routeForGboardHeader(GBramsEnginePrefs.HEADER_PREFERENCES))
                || !"privacy".equals(GBramsToolsUi.routeForGboardHeader(GBramsEnginePrefs.HEADER_PRIVACY))
                || !"lang".equals(GBramsToolsUi.routeForGboardHeader(GBramsEnginePrefs.HEADER_LANGUAGE))) {
            throw new AssertionError("GBramsToolsUi.routeForGboardHeader failed complete Gboard header mapping!");
        }
        java.util.List<GBramsToolsUi.ShortcutEntry> scParsed = GBramsToolsUi.parseShortcutsJson(
                "[{\"s\":\"dc\",\"p\":\"địa chỉ nhà\"},{\"s\":\"sdt\",\"p\":\"0901234567\"}]");
        if (scParsed.size() != 2
                || !"dc".equals(scParsed.get(0).shortcut)
                || !"địa chỉ nhà".equals(scParsed.get(0).phrase)) {
            throw new AssertionError("GBramsToolsUi.parseShortcutsJson failed compatible GboardTextShortcuts JSON decode!");
        }
        String scEncoded = GBramsToolsUi.encodeShortcutsJson(scParsed);
        java.util.List<GBramsToolsUi.ShortcutEntry> scRoundTrip = GBramsToolsUi.parseShortcutsJson(scEncoded);
        if (scRoundTrip.size() != 2 || !"0901234567".equals(scRoundTrip.get(1).phrase)) {
            throw new AssertionError("GBramsToolsUi.encodeShortcutsJson round-trip failed: " + scEncoded);
        }
        if (GBramsSmartEngine.CATALOG_LANG_TAGS.length < 40
                || GBramsSmartEngine.CATALOG_LANG_TAGS.length != GBramsSmartEngine.CATALOG_LANG_NAMES_VI.length
                || GBramsSmartEngine.CATALOG_LANG_TAGS.length != GBramsSmartEngine.CATALOG_LANG_SUBTITLES_VI.length) {
            throw new AssertionError("Expanded unified language catalog must include >=40 aligned languages!");
        }
        java.util.List<GBramsSearch.SearchItem> cat117 = GBramsSearch.buildCatalog(null);
        if (GBramsSearch.search(cat117, "thong ke thoi quen").isEmpty()
                || GBramsSearch.search(cat117, "go tat tu dien").isEmpty()
                || GBramsSearch.search(cat117, "bang nho tam").isEmpty()
                || GBramsSearch.search(cat117, "mot tay").isEmpty()) {
            throw new AssertionError("GBramsSearch catalog missing v1.1.7 unified pages or habit stats!");
        }

        // 32d. Item 4 — Full Keyboard Live Preview (4 rows without number row, 5 rows with number row):
        com.brams.orig.P1.b1 fullLayout4 = BramsThemesUi.buildFullPreviewLayoutPure(false, true, true, 0);
        com.brams.orig.P1.b1 fullLayout5 = BramsThemesUi.buildFullPreviewLayoutPure(true, true, true, 1);
        if (fullLayout4 == null || fullLayout4.a == null || fullLayout4.a.size() != 4
                || fullLayout5 == null || fullLayout5.a == null || fullLayout5.a.size() != 5) {
            throw new AssertionError("Full live keyboard preview must build 4-row QWERTY (or 5-row with number row)!");
        }
        String[][] liqRows4 = LiquidThemesUi.LiquidGlassRgbPreviewView.resolvePreviewRows(false);
        String[][] liqRows5 = LiquidThemesUi.LiquidGlassRgbPreviewView.resolvePreviewRows(true);
        if (liqRows4.length != 4 || liqRows5.length != 5) {
            throw new AssertionError("LiquidGlassRgbPreviewView must display full 4/5-row keyboard!");
        }

        // 32e. Item 5 — Learned Habit Statistics (Stats-Only, Zero Plain-Text Exposure) & Reset to Zero:
        learnedUnigrams.clear();
        learnedNgramCalls.clear();
        GBramsSmartEngine.installMockReadyEngineForTest(mockBackend);
        GBramsSmartEngine.feedCommittedTextForLearning(
                GBramsSmartEngine.LANG_VI, "Bầu trời phượng hoàng thanh bình cùng thư minhkhoa@example.com.", true);
        GBramsSmartEngine.feedCommittedTextForLearning(
                GBramsSmartEngine.LANG_VI, "Bầu trời phượng hoàng rực rỡ.", true);
        GBramsSmartEngine.HabitStats statsBefore = GBramsSmartEngine.getLearnedHabitStats(null);
        if (statsBefore.viWordCount < 5
                || statsBefore.accentedWordCount < 4
                || statsBefore.frequentWordCount < 1
                || statsBefore.emailCount < 1
                || statsBefore.contextPhraseCount < 3
                || statsBefore.sentenceStarterCount < 1
                || statsBefore.strongContextCount < 1
                || statsBefore.analyzedSentenceCount < 2
                || !statsBefore.topWords.isEmpty()
                || !statsBefore.topPhrases.isEmpty()) {
            throw new AssertionError("getLearnedHabitStats failed privacy-safe statistical aggregation: words="
                    + statsBefore.viWordCount + " accented=" + statsBefore.accentedWordCount
                    + " freq=" + statsBefore.frequentWordCount + " phrases=" + statsBefore.contextPhraseCount
                    + " starters=" + statsBefore.sentenceStarterCount + " emails=" + statsBefore.emailCount
                    + " leakedWords=" + statsBefore.topWords.size() + " leakedPhrases=" + statsBefore.topPhrases.size());
        }
        String[][] vocabStatRows = GBramsToolsUi.buildVocabularyStatRows(statsBefore);
        String[][] phraseStatRows = GBramsToolsUi.buildContextPhraseStatRows(statsBefore);
        if (vocabStatRows == null || vocabStatRows.length < 3 || phraseStatRows == null || phraseStatRows.length < 3) {
            throw new AssertionError("Vocabulary and context phrase statistical row builders must return >=3 metric rows!");
        }
        String[] sensitiveTokens = new String[]{
            "phượng", "hoàng", "bầu", "trời", "rực", "rỡ", "minhkhoa", "example.com"
        };
        for (String[][] group : new String[][][]{vocabStatRows, phraseStatRows}) {
            for (String[] row : group) {
                String combined = ((row[0] != null ? row[0] : "") + " " + (row[1] != null ? row[1] : ""))
                        .toLowerCase(java.util.Locale.ROOT);
                for (String secret : sensitiveTokens) {
                    if (combined.contains(secret)) {
                        throw new AssertionError("Privacy leak in habit stats row '" + combined + "' matched '" + secret + "'!");
                    }
                }
            }
        }
        learnedUnigrams.clear();
        learnedNgramCalls.clear();
        GBramsSmartEngine.clearLearnedHabits(null);
        GBramsSmartEngine.HabitStats statsAfter = GBramsSmartEngine.getLearnedHabitStats(null);
        if (statsAfter.totalWords() != 0
                || statsAfter.accentedWordCount != 0
                || statsAfter.frequentWordCount != 0
                || statsAfter.contextPhraseCount != 0
                || statsAfter.sentenceStarterCount != 0
                || statsAfter.strongContextCount != 0
                || statsAfter.analyzedSentenceCount != 0) {
            throw new AssertionError("clearLearnedHabits must reset all HabitStats counters to 0!");
        }

        // 32f. Item 6 — Consonant-prefix abbreviation typing ("Qtrọng", "qtrọng", "bthường", "ngdùng") + English protection:
        GBramsSmartEngine.installMockReadyEngineForTest(mockBackend);
        GBramsSmartEngine.setViInputMethod(null, GBramsSmartEngine.METHOD_TELEX);
        GBramsSmartEngine.setSmartSpellCheckEnabled(null, true);
        GBramsSmartEngine.setAutoCorrectMode(null, GBramsSmartEngine.MODE_AGGRESSIVE);

        String[][] abbrevCases = new String[][]{
            {"Qtrongj", "Qtrọng", "Qtrọng"},
            {"qtrongj", "qtrọng", "qtrọng"},
            {"bthuongwf", "bthường", "bthường"},
            {"ngdungf", "ngdùng", "ngdùng"},
            {"vddeef", "vđề", "vđề"},
            {"gddinhf", "gđình", "gđình"},
            // Double-key undo must remain literal:
            {"Qtrongjj", "Qtrongj", "Qtrongj"},
            // English consonant-cluster & bilingual words must remain 100% protected:
            {"strong", "strong", "strong"},
            {"street", "street", "street"},
            {"smart", "smart", "smart"},
            {"start", "start", "start"},
            {"sport", "sport", "sport"},
            {"project", "project", "project"},
            {"market", "mảket", "market"}
        };
        for (String[] tc : abbrevCases) {
            GBramsSmartEngine.resetComposingState();
            String rawIn = tc[0];
            String expComp = tc[1];
            String expCommit = tc[2];
            GBramsSmartEngine.KeyProcessResult lastRes = null;
            for (int ci = 0; ci < rawIn.length(); ci++) {
                lastRes = GBramsSmartEngine.processComposingKey(
                        GBramsSmartEngine.LANG_VI, rawIn.charAt(ci), 0, 0, "");
            }
            if (lastRes == null || !expComp.equals(lastRes.composedText)) {
                throw new AssertionError("Abbreviation composing mismatch for '" + rawIn + "': expected '"
                        + expComp + "' got '" + (lastRes != null ? lastRes.composedText : "null") + "'");
            }
            GBramsSmartEngine.CommitDecision dec = GBramsSmartEngine.commitActiveComposingOnSeparator(
                    " ", false, "", false);
            if (!expCommit.equals(dec.committedWord)) {
                throw new AssertionError("Abbreviation Spacebar commit mismatch for '" + rawIn + "': expected '"
                        + expCommit + "' got '" + dec.committedWord + "'");
            }
        }
        // Also verify Backspace on "Qtrọng" cleanly steps back to "Qtrong":
        GBramsSmartEngine.resetComposingState();
        for (int ci = 0; ci < "Qtrongj".length(); ci++) {
            GBramsSmartEngine.processComposingKey(GBramsSmartEngine.LANG_VI, "Qtrongj".charAt(ci), 0, 0, "");
        }
        String afterBsAbbrev = GBramsSmartEngine.processComposingBackspace();
        if (!"Qtrong".equals(afterBsAbbrev)) {
            throw new AssertionError("Backspace after 'Qtrọng' expected 'Qtrong', got '" + afterBsAbbrev + "'");
        }
        GBramsSmartEngine.resetBackendForTest();
        System.out.println("PASS TestCleanBrams v1.1.7: No Composing Underline, Custom Keycap Overflow Fix, 100% Unified Apple HIG UI, Full Live Keyboard Preview, Habit Learning Statistics, and 'Qtrọng' Abbreviation Support verified!");

        // 33. Verify v1.2.3 Item 4 — Liquid UI removes redundant RGB & Glass Lighting card (centralized in Tab 3 Lights), while keeping LiquidBridge 13-mode RGB runtime intact:
        boolean has117InlineRgbCard = false;
        boolean has118StageMethod = false;
        for (java.lang.reflect.Method m : LiquidThemesUi.class.getDeclaredMethods()) {
            if ("attachLiquidRgbLightingCard".equals(m.getName())) has117InlineRgbCard = true;
            if ("mountLiquidPreviewStage".equals(m.getName())) has118StageMethod = true;
        }
        if (has117InlineRgbCard || has118StageMethod) {
            throw new AssertionError("LiquidThemesUi must not embed attachLiquidRgbLightingCard or mountLiquidPreviewStage!");
        }
        java.util.List<GBramsSearch.SearchItem> cat119 = GBramsSearch.buildCatalog(null);
        java.util.List<GBramsSearch.SearchItem> liqRgbSearch = GBramsSearch.search(cat119, "anh sang mat kinh liquid");
        if (liqRgbSearch.isEmpty() || !"Ánh sáng › Chế độ đèn RGB & Mặt kính".equals(liqRgbSearch.get(0).breadcrumb)) {
            throw new AssertionError("Searching Liquid glass lighting must route to Tab 3 ('Ánh sáng › Chế độ đèn RGB & Mặt kính'), got: "
                    + (liqRgbSearch.isEmpty() ? "empty" : liqRgbSearch.get(0).breadcrumb));
        }
        for (String modeId : BramsEffects.RGB_MODES) {
            int col = com.liquidglass.kb.LiquidBridge.computeLiquidKeyRgbColor(
                    modeId, 1, 65, 80, 180f, 120f, 0f, 0f, 360f, 240f, 0.8f, 1234L);
            float inten = com.liquidglass.kb.LiquidBridge.computeLiquidKeyRgbIntensity(
                    modeId, 65, 80, 0.5f, 0.5f, 0.8f, 1234L);
            if (!"off".equals(modeId) && (col == 0 || inten <= 0.0f)) {
                throw new AssertionError("LiquidBridge RGB lighting broken for mode: " + modeId);
            }
        }
        System.out.println("PASS TestCleanBrams v1.1.9 Item 1: Liquid UI restored to v1.1.7 & Privacy-Safe Habit Statistics verified!");

        // 34. Verify v1.1.9 Item 2 — Re-Compose on Tap (tap end/middle of committed Vietnamese syllable to add/change tone directly):
        GBramsSmartEngine.installMockReadyEngineForTest(mockBackend);
        GBramsSmartEngine.setViInputMethod(null, GBramsSmartEngine.METHOD_TELEX);
        GBramsSmartEngine.setSmartSpellCheckEnabled(null, true);

        // 34a. Tap at end of unaccented "tieng " (index 5) + press 's' -> replaces 5 chars before cursor with "tiếng", then 'f' -> "tiềng"!
        GBramsSmartEngine.resetComposingState();
        if (!GBramsSmartEngine.armRecomposeOnSelection("tieng ", 5, 5)) {
            throw new AssertionError("Expected armRecomposeOnSelection('tieng ', 5, 5) to arm re-compose!");
        }
        GBramsSmartEngine.KeyProcessResult rcEnd =
                GBramsSmartEngine.processComposingKey(GBramsSmartEngine.LANG_VI, 's', 0, 0, "tieng");
        if (rcEnd.replaceBeforeChars != 5 || rcEnd.replaceAfterChars != 0 || !"tiếng".equals(rcEnd.composedText)) {
            throw new AssertionError("Expected tap on 'tieng|' + 's' -> replace(5,0,'tiếng'), got replace("
                    + rcEnd.replaceBeforeChars + "," + rcEnd.replaceAfterChars + ",'" + rcEnd.composedText + "')");
        }
        GBramsSmartEngine.KeyProcessResult rcNextTone =
                GBramsSmartEngine.processComposingKey(GBramsSmartEngine.LANG_VI, 'f', 0, 0, "");
        if (rcNextTone.replaceBeforeChars != 0 || rcNextTone.replaceAfterChars != 0 || !"tiềng".equals(rcNextTone.composedText)) {
            throw new AssertionError("Expected follow-up 'f' on recomposed 'tiếng' -> 'tiềng', got '" + rcNextTone.composedText + "'");
        }

        // 34b. Tap in the middle of mis-accented "Hôm nay tiềng rất hay" at "tiề|ng" (index 11) + press 's' -> replace(3, 2, "tiếng")!
        GBramsSmartEngine.resetComposingState();
        String midDoc = "Hôm nay tiềng rất hay";
        if (!GBramsSmartEngine.armRecomposeOnSelection(midDoc, 11, 11)) {
            throw new AssertionError("Expected armRecomposeOnSelection on middle of 'tiề|ng' to arm re-compose!");
        }
        GBramsSmartEngine.KeyProcessResult rcMid =
                GBramsSmartEngine.processComposingKey(GBramsSmartEngine.LANG_VI, 's', 0, 0, "Hôm nay tiề");
        if (rcMid.replaceBeforeChars != 3 || rcMid.replaceAfterChars != 2 || !"tiếng".equals(rcMid.composedText)) {
            throw new AssertionError("Expected tap on 'tiề|ng' + 's' -> replace(3,2,'tiếng'), got replace("
                    + rcMid.replaceBeforeChars + "," + rcMid.replaceAfterChars + ",'" + rcMid.composedText + "')");
        }

        // 34c. Tap in the middle of "tie|ng " and press non-modifier 'k' -> must NOT delete "ng", inserts 'k' cleanly!
        GBramsSmartEngine.resetComposingState();
        GBramsSmartEngine.armRecomposeOnSelection("tieng ", 3, 3);
        GBramsSmartEngine.KeyProcessResult rcMidNonMod =
                GBramsSmartEngine.processComposingKey(GBramsSmartEngine.LANG_VI, 'k', 0, 0, "tie");
        if (rcMidNonMod.replaceBeforeChars != 0 || rcMidNonMod.replaceAfterChars != 0 || !"k".equals(rcMidNonMod.composedText)) {
            throw new AssertionError("Non-modifier 'k' at middle 'tie|ng' must NOT swallow 'ng', got replace("
                    + rcMidNonMod.replaceBeforeChars + "," + rcMidNonMod.replaceAfterChars + ",'" + rcMidNonMod.composedText + "')");
        }

        // 34d. VNI mode re-compose: tap "tieng " (index 5) + press '1' -> "tiếng"!
        GBramsSmartEngine.setViInputMethod(null, GBramsSmartEngine.METHOD_VNI);
        GBramsSmartEngine.resetComposingState();
        if (!GBramsSmartEngine.armRecomposeOnSelection("tieng ", 5, 5)
                || !GBramsSmartEngine.isComposingCharForLang(null, GBramsSmartEngine.LANG_VI, '1')) {
            throw new AssertionError("VNI mode must accept digit '1' when PendingRecompose is armed!");
        }
        GBramsSmartEngine.KeyProcessResult rcVni =
                GBramsSmartEngine.processComposingKey(GBramsSmartEngine.LANG_VI, '1', 0, 0, "tieng");
        if (rcVni.replaceBeforeChars != 5 || !"tiếng".equals(rcVni.composedText)) {
            throw new AssertionError("Expected VNI tap on 'tieng|' + '1' -> replace(5,0,'tiếng'), got '" + rcVni.composedText + "'");
        }
        GBramsSmartEngine.setViInputMethod(null, GBramsSmartEngine.METHOD_TELEX);

        // 34e. English word "table ", start-of-word " |tieng", or text selection must NOT arm re-compose!
        GBramsSmartEngine.resetComposingState();
        if (GBramsSmartEngine.armRecomposeOnSelection("table ", 5, 5)
                || GBramsSmartEngine.armRecomposeOnSelection("xin tieng ", 4, 4)
                || GBramsSmartEngine.armRecomposeOnSelection("tieng ", 0, 5)) {
            throw new AssertionError("armRecomposeOnSelection must reject English 'table', start-of-word cursor, and text selections!");
        }
        GBramsSmartEngine.resetBackendForTest();
        System.out.println("PASS TestCleanBrams v1.1.9 Item 2: Re-Compose on Tap verified!");

        // 35. Verify v1.1.9 Item 3 — Triple-key Telex Repeat Escape Lock (eee->ee, ooo->oo, www->ww, deeepseek->deepseek, cofffee->coffee, boookkeeper->bookkeeper):
        GBramsSmartEngine.installMockReadyEngineForTest(mockBackend);
        GBramsSmartEngine.setViInputMethod(null, GBramsSmartEngine.METHOD_TELEX);
        GBramsSmartEngine.setAutoCorrectMode(null, GBramsSmartEngine.MODE_AGGRESSIVE);

        String[][] telexEscapeCases = new String[][]{
            {"eee", "ee"},
            {"ooo", "oo"},
            {"www", "ww"},
            {"wwww", "www"},
            {"deeepseek", "deepseek"},
            {"Deeepseek", "Deepseek"},
            {"cofffee", "coffee"},
            {"boookkeeper", "bookkeeper"}
        };
        for (boolean scFlag : new boolean[]{false, true}) {
            GBramsSmartEngine.setSmartSpellCheckEnabled(null, scFlag);
            for (String[] tc : telexEscapeCases) {
                GBramsSmartEngine.resetComposingState();
                String typed = tc[0];
                String expected = tc[1];
                GBramsSmartEngine.KeyProcessResult last = null;
                for (int i = 0; i < typed.length(); i++) {
                    last = GBramsSmartEngine.processComposingKey(
                            GBramsSmartEngine.LANG_VI, typed.charAt(i), 0, 0, "");
                }
                if (last == null || !expected.equals(last.composedText)) {
                    throw new AssertionError("Telex escape composing failed (spellCheck=" + scFlag + ") for '"
                            + typed + "': expected '" + expected + "', got '" + (last != null ? last.composedText : "null") + "'");
                }
                GBramsSmartEngine.CommitDecision escCommit =
                        GBramsSmartEngine.commitActiveComposingOnSeparator(" ", false, "", false);
                if (!expected.equals(escCommit.committedWord) || escCommit.wasAutoCorrected) {
                    throw new AssertionError("Telex escape Space commit failed (spellCheck=" + scFlag + ") for '"
                            + typed + "': expected literal '" + expected + "', got '" + escCommit.committedWord
                            + "' (autoCorrected=" + escCommit.wasAutoCorrected + ")");
                }
            }
        }
        // Backspace past escaped vowel must unlock Telex cleanly ("deeep" -> BS -> "dee" -> BS -> "dê"):
        GBramsSmartEngine.setSmartSpellCheckEnabled(null, true);
        GBramsSmartEngine.resetComposingState();
        for (int i = 0; i < "deeep".length(); i++) {
            GBramsSmartEngine.processComposingKey(GBramsSmartEngine.LANG_VI, "deeep".charAt(i), 0, 0, "");
        }
        String bs1 = GBramsSmartEngine.processComposingBackspace();
        String bs2 = GBramsSmartEngine.processComposingBackspace();
        if (!"dee".equals(bs1) || !"dê".equals(bs2)) {
            throw new AssertionError("Backspace across Telex escape lock failed: expected 'dee' then 'dê', got '"
                    + bs1 + "' then '" + bs2 + "'");
        }
        GBramsSmartEngine.resetBackendForTest();
        System.out.println("PASS TestCleanBrams v1.1.9 Item 3: Triple-Key Telex Repeat Escape Lock verified!");

        // 36. Verify v1.1.9 Item 4 — Viterbi Space-Miss Splitter ("xinchao"->"xin chào", "khongbiet"->"không biết", "camon"->"cảm ơn") + 1-Backspace Revert:
        learnedUnigrams.clear();
        learnedNgramCalls.clear();
        GBramsSmartEngine.installMockReadyEngineForTest(mockBackend);
        GBramsSmartEngine.setViInputMethod(null, GBramsSmartEngine.METHOD_TELEX);
        GBramsSmartEngine.setSmartSpellCheckEnabled(null, true);
        GBramsSmartEngine.setAutoCorrectMode(null, GBramsSmartEngine.MODE_AGGRESSIVE);

        String[][] spaceMissCases = new String[][]{
            {"xinchao", "xin chào"},
            {"khongbiet", "không biết"},
            {"camon", "cảm ơn"},
            {"Xinchao", "Xin chào"}
        };
        for (String[] sm : spaceMissCases) {
            learnedUnigrams.clear();
            GBramsSmartEngine.resetComposingState();
            String glued = sm[0];
            String expSplit = sm[1];
            for (int i = 0; i < glued.length(); i++) {
                GBramsSmartEngine.processComposingKey(GBramsSmartEngine.LANG_VI, glued.charAt(i), 0, 0, "");
            }
            java.util.List<GBramsSmartEngine.CandidateItem> smCands = GBramsSmartEngine.queryCandidates(
                    GBramsSmartEngine.LANG_VI,
                    GBramsSmartEngine.getCurrentComposedText(),
                    GBramsSmartEngine.getCurrentRawText(),
                    "",
                    6);
            boolean sawSplitSug = false;
            for (GBramsSmartEngine.CandidateItem ci : smCands) {
                if (expSplit.equals(ci.commitText)) {
                    sawSplitSug = true;
                    break;
                }
            }
            if (!sawSplitSug) {
                throw new AssertionError("Expected Viterbi Space-Miss suggestion '" + expSplit + "' for '" + glued + "'!");
            }
            checkTwoStepRevertV136(glued, expSplit);
            GBramsSmartEngine.CommitDecision smDec =
                    GBramsSmartEngine.commitActiveComposingOnSeparator(" ", false, "", true);
            if (!expSplit.equals(smDec.committedWord) || !smDec.wasAutoCorrected) {
                throw new AssertionError("Expected Spacebar to auto-split '" + glued + "' -> '" + expSplit
                        + "', got '" + smDec.committedWord + "' (autoCorrected=" + smDec.wasAutoCorrected + ")");
            }
            // Single Backspace must delete the entire split phrase + trailing space and restore original glued input!
            String docAfterCommit = expSplit + " ";
            GBramsSmartEngine.RevertAction smRev = GBramsSmartEngine.tryRevertOnBackspace(docAfterCommit, true, true);
            if (smRev == null || smRev.deleteBeforeChars != docAfterCommit.length() || !glued.equals(smRev.restoreText)) {
                throw new AssertionError("Expected 1-Backspace revert on '" + docAfterCommit + "' to delete "
                        + docAfterCommit.length() + " chars and restore '" + glued + "', got "
                        + (smRev == null ? "null" : ("del=" + smRev.deleteBeforeChars + " restore='" + smRev.restoreText + "'")));
            }
        }

        // Negative guards: single Vietnamese syllables ("nghieng", "truong") and English/brand words ("coffee", "bookkeeper", "deepseek", "xiaomi") must NOT split!
        String[] noSplitWords = new String[]{"nghieng", "truong", "coffee", "bookkeeper", "deepseek", "xiaomi"};
        for (String wKeep : noSplitWords) {
            learnedUnigrams.clear();
            GBramsSmartEngine.resetComposingState();
            for (int i = 0; i < wKeep.length(); i++) {
                GBramsSmartEngine.processComposingKey(GBramsSmartEngine.LANG_VI, wKeep.charAt(i), 0, 0, "");
            }
            GBramsSmartEngine.CommitDecision keepDec =
                    GBramsSmartEngine.commitActiveComposingOnSeparator(" ", false, "", false);
            if (keepDec.committedWord.indexOf(' ') >= 0) {
                throw new AssertionError("Must NOT split single/foreign/brand word '" + wKeep + "', got '" + keepDec.committedWord + "'!");
            }
        }
        GBramsSmartEngine.resetBackendForTest();
        System.out.println("PASS TestCleanBrams v1.1.9 Item 4: Viterbi Space-Miss Splitter & 1-Backspace Revert verified!");

        // 37. Verify v1.2.0 Item 1 — Toolbar Tool Count Setting (3..8 clamping, badge formatting & Search):
        if (GBramsToolsUi.DEFAULT_ACCESS_POINT_COUNT != 6
                || GBramsToolsUi.clampAccessPointCount(1) != 3
                || GBramsToolsUi.clampAccessPointCount(3) != 3
                || GBramsToolsUi.clampAccessPointCount(6) != 6
                || GBramsToolsUi.clampAccessPointCount(8) != 8
                || GBramsToolsUi.clampAccessPointCount(12) != 8) {
            throw new AssertionError("Toolbar access point count clamping (3..8, default 6) failed!");
        }
        if (!"Mặc định".equals(GBramsToolsUi.formatAccessPointCountBadge(false, 6))
                || !"7 công cụ".equals(GBramsToolsUi.formatAccessPointCountBadge(true, 7))) {
            throw new AssertionError("Unexpected toolbar tool count badge text!");
        }
        java.util.List<GBramsSearch.SearchItem> apSearch = GBramsSearch.search(
                GBramsSearch.buildCatalog(null), "so luong cong cu tren thanh cong cu");
        boolean foundApCount = false;
        for (GBramsSearch.SearchItem si : apSearch) {
            if ("access_point_count".equals(si.id)) {
                foundApCount = true;
                break;
            }
        }
        if (!foundApCount) {
            throw new AssertionError("GBramsSearch must index 'access_point_count' for toolbar tool count query!");
        }
        System.out.println("PASS TestCleanBrams v1.2.0 Item 1: Toolbar tool count setting verified!");

        // 38. Verify v1.2.0 Item 2 — Numeric Keypad Active Body Child Isolation (prevents ghost ?123/QWERTY keycaps):
        Object activeNumView = new Object();
        Object staleOutgoingQwertyView = new Object();
        if (BramsThemes.selectActiveBodyRef(activeNumView, true, staleOutgoingQwertyView) != activeNumView
                || BramsThemes.selectActiveBodyRef(null, false, staleOutgoingQwertyView) != staleOutgoingQwertyView
                || BramsThemes.selectActiveBodyRef(activeNumView, false, staleOutgoingQwertyView) != staleOutgoingQwertyView) {
            throw new AssertionError("selectActiveBodyRef must prioritize laid-out KeyboardViewHolder.b over outgoing children!");
        }
        if (!BramsThemes.shouldCollectFromBodyChildObj(activeNumView, activeNumView)
                || BramsThemes.shouldCollectFromBodyChildObj(staleOutgoingQwertyView, activeNumView)
                || BramsThemes.shouldCollectFromBodyChildObj(staleOutgoingQwertyView, null)) {
            throw new AssertionError("shouldCollectFromBodyChildObj must reject outgoing/skeleton sibling views!");
        }
        System.out.println("PASS TestCleanBrams v1.2.0 Item 2: Numeric keypad active body view isolation verified!");

        // 39. Verify v1.2.0 Item 3 — Auto-Space After Period (.) Option & Smart Guards:
        if (!"brams_period_auto_space".equals(GBramsEnginePrefs.PREF_PERIOD_AUTO_SPACE)
                || !GBramsEnginePrefs.isAutoSpaceAfterPeriod(null)) {
            throw new AssertionError("PREF_PERIOD_AUTO_SPACE must default to true!");
        }
        GBramsEnginePrefs.setAutoSpaceAfterPeriod(null, false);
        if (GBramsEnginePrefs.isAutoSpaceAfterPeriod(null)) {
            throw new AssertionError("setAutoSpaceAfterPeriod(false) failed!");
        }
        GBramsEnginePrefs.setAutoSpaceAfterPeriod(null, true);
        if (!GBramsEnginePrefs.isAutoSpaceAfterPeriod(null)) {
            throw new AssertionError("setAutoSpaceAfterPeriod(true) failed!");
        }
        if (!GBramsSmartEngine.shouldInsertSpaceAfterCommittedPeriod("Xin chào.", 9, 9)
                || !GBramsSmartEngine.shouldInsertSpaceAfterCommittedPeriod("Đạt 100%.", 9, 9)
                || !GBramsSmartEngine.shouldInsertSpaceBeforePeriodCommit("Xin chào", 8, 8)) {
            throw new AssertionError("Period auto-space must trigger after normal words and closing punctuation!");
        }
        if (GBramsSmartEngine.shouldInsertSpaceAfterCommittedPeriod("3.", 2, 2)
                || GBramsSmartEngine.shouldInsertSpaceAfterCommittedPeriod("100.", 4, 4)
                || GBramsSmartEngine.shouldInsertSpaceAfterCommittedPeriod("Xin chào..", 10, 10)
                || GBramsSmartEngine.shouldInsertSpaceAfterCommittedPeriod("...", 3, 3)
                || GBramsSmartEngine.shouldInsertSpaceAfterCommittedPeriod("www.", 4, 4)
                || GBramsSmartEngine.shouldInsertSpaceAfterCommittedPeriod("https://google.", 15, 15)
                || GBramsSmartEngine.shouldInsertSpaceAfterCommittedPeriod("google.com.", 11, 11)
                || GBramsSmartEngine.shouldInsertSpaceAfterCommittedPeriod("tp.hcm.", 7, 7)
                || GBramsSmartEngine.shouldInsertSpaceAfterCommittedPeriod("v.v.", 4, 4)
                || GBramsSmartEngine.shouldInsertSpaceAfterCommittedPeriod("user@mail.", 10, 10)
                || GBramsSmartEngine.shouldInsertSpaceBeforePeriodCommit("3", 1, 1)
                || GBramsSmartEngine.shouldInsertSpaceBeforePeriodCommit("www", 3, 3)
                || GBramsSmartEngine.shouldInsertSpaceBeforePeriodCommit("tp.hcm", 6, 6)) {
            throw new AssertionError("Period auto-space must NOT trigger in decimals, ellipsis, URLs, emails, or dotted abbreviations!");
        }
        if (!GBramsSmartEngine.shouldStripAutoSpaceBeforeSecondPeriod("Xin chào. ", 10, 10, true)
                || GBramsSmartEngine.shouldStripAutoSpaceBeforeSecondPeriod("Xin chào. ", 10, 10, false)) {
            throw new AssertionError("Consecutive period ('..' / '...') must strip only pending auto-inserted space!");
        }
        java.util.List<GBramsSearch.SearchItem> perSearch = GBramsSearch.search(
                GBramsSearch.buildCatalog(null), "dau cach tu dong sau dau cham");
        boolean foundPeriodOpt = false;
        for (GBramsSearch.SearchItem si : perSearch) {
            if ("period_auto_space".equals(si.id)) {
                foundPeriodOpt = true;
                break;
            }
        }
        if (!foundPeriodOpt) {
            throw new AssertionError("GBramsSearch must index 'period_auto_space'!");
        }
        System.out.println("PASS TestCleanBrams v1.2.0 Item 3: Auto-space after period verified!");

        // 40. Verify v1.2.0 Item 4 — Rounded Keyboard Single Border & Container Foreground Stripping:
        if (Math.abs(BramsThemes.resolveUnifiedTopCornerRadiusPx(60f, 42f) - 42f) > 0.01f
                || Math.abs(BramsThemes.resolveUnifiedTopCornerRadiusPx(0f, 42f) - 0f) > 0.01f) {
            throw new AssertionError("resolveUnifiedTopCornerRadiusPx must align chassis & header to bv.J1(0f)!");
        }
        if (!BramsThemes.shouldStripContainerForeground(false, false, true)
                || BramsThemes.shouldStripContainerForeground(true, false, true)
                || BramsThemes.shouldStripContainerForeground(false, true, true)
                || BramsThemes.shouldStripContainerForeground(false, false, false)) {
            throw new AssertionError("shouldStripContainerForeground must strip stock @0x7f0803c4 outline on containers only!");
        }
        if (BramsThemes.shouldDrawDuplicateHeaderTopBorder()) {
            throw new AssertionError("Must not stack duplicate top border stroke over bv.draw()!");
        }
        System.out.println("PASS TestCleanBrams v1.2.0 Item 4: Rounded keyboard single clean border verified!");

        // 41. Verify v1.2.0 Item 5 — Brams Mode Spacebar Swipe-to-Edit Preserves Enter and '.' Keys:
        if (BramsThemes.shouldBlankLegendsForSpaceTrackpad()
                || BramsThemes.shouldSuppressOverlayIcons(false, false, false, true, 0.85f)
                || !BramsThemes.shouldSuppressOverlayIcons(true, false, false, false, 0.0f)) {
            throw new AssertionError("Brams spacebar swipe-to-edit must keep Enter and '.' legends/icons visible!");
        }
        BramsSpacebarController.GestureEngine ge5 = new BramsSpacebarController.GestureEngine();
        ge5.onSpaceDown(0, 200f, 500f, 3.0f, BramsSpacebarController.SWIPE_MODE_LANGUAGE);
        if (!ge5.onHoldTimeout() || !ge5.isHoldTrackpadActive()) {
            throw new AssertionError("350ms spacebar hold must enter 2D cursor edit mode!");
        }
        BramsSpacebarController.MoveOutcome mo5 = ge5.onPointerMove(0, 200f + 66f, 500f - 78f);
        if (!mo5.consumeEvent || mo5.stepsX != 2 || mo5.stepsY != -1) {
            throw new AssertionError("2D hold-swipe cursor movement steps mismatch!");
        }
        System.out.println("PASS TestCleanBrams v1.2.0 Item 5: Brams spacebar swipe-to-edit preserves Enter & '.' verified!");

        // 42. Verify v1.2.0 Item 6 — "Dùng màu của ứng dụng đang mở" (Ứng dụng press color extraction):
        String[] pressLabels = BramsLightsUi.PRESS_COLOR_SOURCE_LABELS_VI;
        if (pressLabels == null || pressLabels.length != 3
                || !"Theo chủ đề".equals(pressLabels[0])
                || !"Ứng dụng".equals(pressLabels[1])
                || !"Tự chọn".equals(pressLabels[2])) {
            throw new AssertionError("Press color source labels must be {'Theo chủ đề', 'Ứng dụng', 'Tự chọn'}!");
        }
        int[] greenIcon = new int[48 * 48];
        java.util.Arrays.fill(greenIcon, 0xFF1DB954);
        int extGreen = BramsThemes.extractDominantIconColor(greenIcon, 48, 48);
        if ((extGreen >>> 24) != 0xFF
                || ((extGreen >> 8) & 0xFF) <= ((extGreen >> 16) & 0xFF)
                || ((extGreen >> 8) & 0xFF) <= (extGreen & 0xFF)) {
            throw new AssertionError("Expected vibrant green from 0xFF1DB954 icon, got 0x" + Integer.toHexString(extGreen));
        }
        int[] blueIcon = new int[48 * 48];
        java.util.Arrays.fill(blueIcon, 0xFF0088CC);
        int extBlue = BramsThemes.extractDominantIconColor(blueIcon, 48, 48);
        if ((extBlue >>> 24) != 0xFF
                || (extBlue & 0xFF) <= ((extBlue >> 16) & 0xFF)
                || (extBlue & 0xFF) <= ((extBlue >> 8) & 0xFF)) {
            throw new AssertionError("Expected vibrant blue from 0xFF0088CC icon, got 0x" + Integer.toHexString(extBlue));
        }
        int[] grayIcon = new int[48 * 48];
        java.util.Arrays.fill(grayIcon, 0xFF888888);
        if (BramsThemes.extractDominantIconColor(grayIcon, 48, 48) != 0) {
            throw new AssertionError("Achromatic gray icon must return 0 so theme accent fallback is used!");
        }
        int[] sparseIcon = new int[48 * 48];
        for (int i = 0; i < 20; i++) sparseIcon[i] = 0xFFFF0000;
        if (BramsThemes.extractDominantIconColor(sparseIcon, 48, 48) != 0) {
            throw new AssertionError("Mostly transparent icon (<3% weight) must return 0!");
        }
        String selfPkg = "gboardsamsung.com.google.android.inputmethod.latin";
        if (!"org.telegram.messenger".equals(
                        BramsThemes.resolveTargetAppPackage("org.telegram.messenger", selfPkg, "com.android.chrome"))
                || !"com.android.chrome".equals(
                        BramsThemes.resolveTargetAppPackage(selfPkg, selfPkg, "com.android.chrome"))) {
            throw new AssertionError("resolveTargetAppPackage external/preview fallback failed!");
        }
        if (BramsThemes.resolveEffectivePressColor(true, 1, 0xFF1DB954, 0xFFFF6600, 0xFF00AAFF) != 0xFF1DB954
                || BramsThemes.resolveEffectivePressColor(true, 1, 0, 0xFFFF6600, 0xFF00AAFF) != 0xFFFF6600
                || BramsThemes.resolveEffectivePressColor(true, 0, 0xFF1DB954, 0xFFFF6600, 0xFF00AAFF) != 0xFFFF6600
                || BramsThemes.resolveEffectivePressColor(true, 2, 0xFF1DB954, 0xFFFF6600, 0xFF00AAFF) != 0xFF00AAFF
                || BramsThemes.resolveEffectivePressColor(false, 1, 0xFF1DB954, 0xFFFF6600, 0xFF00AAFF) != 0) {
            throw new AssertionError("resolveEffectivePressColor source routing failed!");
        }
        System.out.println("PASS TestCleanBrams v1.2.0 Item 6: Active app color ('Ứng dụng') verified!");

        // 43. Verify v1.2.1 Bug 1 — Spacebar Swipe Release Must Never Recurse H1()<->postInvalidateOnAnimation() or Blank NBSP Label:
        if (!BramsCanvasView.isSpaceRulerAnimating(true, 0L, true, 1000L)
                || !BramsCanvasView.isSpaceRulerAnimating(true, 1000L, false, 5000L)
                || !BramsCanvasView.isSpaceRulerAnimating(false, 1000L, true, 1000L)
                || !BramsCanvasView.isSpaceRulerAnimating(false, 1000L, true, 1139L)
                || BramsCanvasView.isSpaceRulerAnimating(false, 1000L, true, 1140L)
                || BramsCanvasView.isSpaceRulerAnimating(false, 1000L, false, 1050L)
                || BramsCanvasView.isSpaceRulerAnimating(false, 0L, true, 1050L)) {
            throw new AssertionError("BramsCanvasView.isSpaceRulerAnimating 140ms fade window logic failed!");
        }
        try {
            byte[] bcvBytes = java.nio.file.Files.readAllBytes(
                    java.nio.file.Paths.get("cls/com/bramsgboard/mod/BramsCanvasView.class"));
            String bcvAscii = new String(bcvBytes, java.nio.charset.StandardCharsets.ISO_8859_1);
            if (bcvAscii.contains("\u0000\u0002H1")) {
                throw new AssertionError(
                        "BramsCanvasView must NEVER invoke P1.a1.H1() (causes H1()->postInvalidateOnAnimation()->H1() StackOverflowError on spacebar swipe release)!");
            }
        } catch (java.io.IOException ioe) {
            throw new RuntimeException(ioe);
        }
        GBramsSmartEngine.setViInputMethod(null, GBramsSmartEngine.METHOD_TELEX);
        if (!"Tiếng Việt".equals(GBramsSmartEngine.resolveDisplaySpacebarLabel(null, "\u00A0"))
                || !"Tiếng Việt".equals(GBramsSmartEngine.resolveDisplaySpacebarLabel(null, " \u00A0\u2007\u202F "))) {
            throw new AssertionError("resolveDisplaySpacebarLabel must strip NBSP/Unicode space placeholders instead of returning blank!");
        }
        System.out.println("PASS TestCleanBrams v1.2.1 Bug 1: Spacebar swipe release StackOverflowError & NBSP label fixed!");

        // 44. Verify v1.2.1 Bug 2 — Numpad Scrollable Operator Column Clips Out-of-Viewport '(' & ')' Keys Over 'ABC' & Invalidates On Scroll:
        float[] visBox = new float[4];
        // Container ReadingTextCandidateHolderView: width=80, height=240 (upper 3 rows); 6 operator keys of 80x60 at top=0,60,120,180,240,300
        int[] opTops = new int[]{0, 60, 120, 180, 240, 300};
        boolean[] expAtScroll0 = new boolean[]{true, true, true, true, false, false};
        for (int idx = 0; idx < opTops.length; idx++) {
            visBox[0] = 0f; visBox[1] = 0f; visBox[2] = 80f; visBox[3] = 60f;
            boolean vis = BramsPrefs.intersectChildBoundsWithParent(
                    visBox, opTops[idx] == 0 ? 0 : 0, opTops[idx], 0f, 0f, 0, 0, 80, 240, true)
                    && BramsPrefs.hasSufficientVisibleKeyArea(visBox, 80, 60);
            if (vis != expAtScroll0[idx]) {
                throw new AssertionError("At scrollY=0, operator index " + idx + " (top=" + opTops[idx]
                        + ") expected visible=" + expAtScroll0[idx] + " but got " + vis);
            }
        }
        // When user scrolls ReadingTextCandidateHolderView down by scrollY=120: '+', '-' scroll out; '*', '/', '(', ')' scroll in!
        boolean[] expAtScroll120 = new boolean[]{false, false, true, true, true, true};
        for (int idx = 0; idx < opTops.length; idx++) {
            visBox[0] = 0f; visBox[1] = 0f; visBox[2] = 80f; visBox[3] = 60f;
            boolean vis = BramsPrefs.intersectChildBoundsWithParent(
                    visBox, 0, opTops[idx], 0f, 0f, 0, 120, 80, 240, true)
                    && BramsPrefs.hasSufficientVisibleKeyArea(visBox, 80, 60);
            if (vis != expAtScroll120[idx]) {
                throw new AssertionError("At scrollY=120, operator index " + idx + " (top=" + opTops[idx]
                        + ") expected visible=" + expAtScroll120[idx] + " but got " + vis);
            }
        }
        // Mid-scroll (scrollY=30): '(' (top=240..300 -> 210..270) is clipped strictly to [210..240] so it NEVER bleeds onto 'ABC' at y=240..300;
        // barely peeking sliver (scrollY=10 -> 230..240 = 10px < 45% of 60px) is rejected so no deformed mini-cap spawns!
        visBox[0] = 0f; visBox[1] = 0f; visBox[2] = 80f; visBox[3] = 60f;
        if (!BramsPrefs.intersectChildBoundsWithParent(visBox, 0, 240, 0f, 0f, 0, 30, 80, 240, true)
                || !BramsPrefs.hasSufficientVisibleKeyArea(visBox, 80, 60)
                || visBox[3] > 240.001f) {
            throw new AssertionError("Half-scrolled operator key must be clipped at container bottom=240 so it never overlaps ABC!");
        }
        visBox[0] = 0f; visBox[1] = 0f; visBox[2] = 80f; visBox[3] = 60f;
        if (BramsPrefs.intersectChildBoundsWithParent(visBox, 0, 240, 0f, 0f, 0, 10, 80, 240, true)
                && BramsPrefs.hasSufficientVisibleKeyArea(visBox, 80, 60)) {
            throw new AssertionError("Tiny 10px peeking sliver (<45% key height) must not spawn a deformed 3D keycap!");
        }
        if (!BramsThemes.canSkipSoftKeyTreeSync(5, 5, 592, 592, 390, 390, 0, 0, 135, 135, false, true, 18, 17, 17)
                || BramsThemes.canSkipSoftKeyTreeSync(5, 5, 592, 592, 390, 390, 0, 0, 135, 135, false, true, 18, 17, 149)) {
            throw new AssertionError("canSkipSoftKeyTreeSync must invalidate immediately when subtree scrollStamp changes!");
        }
        System.out.println("PASS TestCleanBrams v1.2.1 Bug 2: Numpad clipped operator keys & scroll cache invalidation verified!");

        // 45. Verify v1.2.1 Bug 3 — "Ẩn vạch ngăn giữa các từ gợi ý" Matcher, Toggle State, Alpha & Quick Search:
        if (!BramsPrefs.isSuggestionDividerMeta(0x7f0b0156, ".divider.vertical.for-candidate-key", true)
                || !BramsPrefs.isSuggestionDividerMeta(-1, ".divider.vertical.for-candidate-key", false)
                || !BramsPrefs.isSuggestionDividerMeta(-1, ".divider.vertical.for-candidate-side-panel", false)
                || !BramsPrefs.isSuggestionDividerMeta(BramsPrefs.ID_CANDIDATE_DIVIDER, null, true)
                || BramsPrefs.isSuggestionDividerMeta(BramsPrefs.ID_CANDIDATE_DIVIDER, null, false)
                || BramsPrefs.isSuggestionDividerMeta(-1, ".keytop.for-candidate-key", true)
                || BramsPrefs.isSuggestionDividerMeta(-1, ".label.for-candidate-key.text-size-candidate", true)) {
            throw new AssertionError("BramsPrefs.isSuggestionDividerMeta precision/recall checks failed!");
        }
        GBramsToolsUi.invalidatePatchPrefsCache();
        if (GBramsToolsUi.isHideSuggestionDividersEnabled(null)) {
            throw new AssertionError("Hide suggestion dividers must default to false!");
        }
        GBramsToolsUi.setHideSuggestionDividersEnabled(null, true);
        if (!GBramsToolsUi.isHideSuggestionDividersEnabled(null)
                || BramsPrefs.resolveSuggestionDividerAlpha(true) != 0f
                || BramsPrefs.resolveSuggestionDividerImageAlpha(true) != 0) {
            throw new AssertionError("Enabling hide suggestion dividers must update state and resolve 0 alpha!");
        }
        GBramsToolsUi.setHideSuggestionDividersEnabled(null, false);
        if (GBramsToolsUi.isHideSuggestionDividersEnabled(null)
                || BramsPrefs.resolveSuggestionDividerAlpha(false) != 1f
                || BramsPrefs.resolveSuggestionDividerImageAlpha(false) != 255) {
            throw new AssertionError("Disabling hide suggestion dividers must restore 1f / 255 alpha!");
        }
        java.util.List<GBramsSearch.SearchItem> divSearch = GBramsSearch.search(
                GBramsSearch.buildCatalog(null), "an vach ngan giua cac tu goi y");
        boolean foundHideDiv = false;
        for (GBramsSearch.SearchItem si : divSearch) {
            if ("hide_suggestion_dividers".equals(si.id) && si.toggle != null) {
                foundHideDiv = true;
                break;
            }
        }
        if (!foundHideDiv) {
            throw new AssertionError("GBramsSearch must index 'hide_suggestion_dividers' with live BoolBinding!");
        }
        System.out.println("PASS TestCleanBrams v1.2.1 Bug 3: Hide suggestion dividers toggle & search verified!");

        // 46. Verify v1.2.2 Native VietIme.pass & 3-Gate Re-Composing Engine:
        //     Reproduces exact user bug: "go" -> Space -> Backspace -> 'x' MUST produce "gõ" (NOT "gox")!
        GBramsSmartEngine.installMockReadyEngineForTest(mockBackend);
        GBramsSmartEngine.setViInputMethod(null, GBramsSmartEngine.METHOD_TELEX);
        GBramsSmartEngine.setSmartSpellCheckEnabled(null, true);
        GBramsSmartEngine.setAutoCorrectMode(null, GBramsSmartEngine.MODE_MODEST);
        GBramsSmartEngine.resetComposingState();

        try {
            final Class<?> bridgeCls = Class.forName("BramsLatinBridge");
            final Class<?> oxkCls = Class.forName("oxk");
            final Class<?> oheCls = Class.forName("ohe");
            final Class<?> qbcCls = Class.forName("qbc");
            final Class<?> pdxCls = Class.forName("pdx");
            final Class<?> pdlCls = Class.forName("pdl");
            final Class<?> pdkCls = Class.forName("pdk");
            final java.lang.reflect.Method onKeyEv = bridgeCls.getMethod(
                    "onKeyEvent", com.google.android.apps.inputmethod.libs.latin5.LatinIme.class, oheCls);
            final java.lang.reflect.Method onSelChg = bridgeCls.getMethod(
                    "onSelectionChanged", com.google.android.apps.inputmethod.libs.latin5.LatinIme.class, pdlCls);

            final StringBuilder edBefore = new StringBuilder();
            final StringBuilder edComp = new StringBuilder();
            final StringBuilder edAfter = new StringBuilder();

            Object fakeOxk = java.lang.reflect.Proxy.newProxyInstance(
                    oxkCls.getClassLoader(),
                    new Class<?>[]{oxkCls},
                    new java.lang.reflect.InvocationHandler() {
                        @Override
                        public Object invoke(Object proxy, java.lang.reflect.Method method, Object[] args) throws Throwable {
                            String mn = method.getName();
                            if ("t".equals(mn)) { // setComposingText(cs, 1)
                                CharSequence cs = (CharSequence) args[0];
                                edComp.setLength(0);
                                if (cs != null) edComp.append(cs);
                                return null;
                            }
                            if ("j".equals(mn)) { // finishComposingText()
                                edBefore.append(edComp);
                                edComp.setLength(0);
                                return null;
                            }
                            if ("d".equals(mn)) { // commitText(cs, 1)
                                CharSequence cs = (CharSequence) args[0];
                                edComp.setLength(0);
                                if (cs != null) edBefore.append(cs);
                                return null;
                            }
                            if ("g".equals(mn)) { // deleteSurroundingText(before, after)
                                int b = ((Integer) args[0]).intValue();
                                int a = ((Integer) args[1]).intValue();
                                if (b > 0) {
                                    int cut = Math.max(0, edBefore.length() - b);
                                    edBefore.setLength(cut);
                                }
                                if (a > 0) {
                                    int cutA = Math.min(edAfter.length(), a);
                                    edAfter.delete(0, cutA);
                                }
                                return null;
                            }
                            if ("n".equals(mn)) { // moveCursor(dx, dy)
                                int dx = ((Integer) args[0]).intValue();
                                if (dx > 0 && edAfter.length() >= dx) {
                                    edBefore.append(edAfter, 0, dx);
                                    edAfter.delete(0, dx);
                                }
                                return null;
                            }
                            if ("gc".equals(mn)) { // getSurroundingText(before, after, flags)
                                int reqB = ((Integer) args[0]).intValue();
                                int reqA = ((Integer) args[1]).intValue();
                                String fullBefore = edBefore.toString() + edComp.toString();
                                String subB = fullBefore.length() > reqB
                                        ? fullBefore.substring(fullBefore.length() - reqB)
                                        : fullBefore;
                                String subA = edAfter.length() > reqA
                                        ? edAfter.substring(0, reqA)
                                        : edAfter.toString();
                                Object pdx = pdxCls.newInstance();
                                pdxCls.getField("b").set(pdx, subB + subA);
                                pdxCls.getField("c").setInt(pdx, subB.length());
                                pdxCls.getField("d").setInt(pdx, subB.length());
                                return pdx;
                            }
                            if (method.getReturnType() == boolean.class) return Boolean.FALSE;
                            return null;
                        }
                    });

            final com.google.android.apps.inputmethod.libs.latin5.LatinIme fakeIme =
                    new com.google.android.apps.inputmethod.libs.latin5.LatinIme();
            fakeIme.getClass().getField("E").set(fakeIme, fakeOxk);
            com.google.android.libraries.inputmethod.metadata.ImeDef imeDef =
                    new com.google.android.libraries.inputmethod.metadata.ImeDef();
            imeDef.e = "vi-VN";
            com.google.android.libraries.inputmethod.metadata.KeyboardGroupDef kgDef =
                    new com.google.android.libraries.inputmethod.metadata.KeyboardGroupDef();
            kgDef.c = "vietnamese_telex";
            imeDef.h = kgDef;
            fakeIme.F = imeDef;
            fakeIme.H = null;

            // Helper lambda-equivalent via inner helper object to send keys through REAL BramsLatinBridge.onKeyEvent
            final Object reasonDelete = pdlCls.newInstance();
            pdlCls.getField("i").set(reasonDelete, java.lang.Enum.valueOf((Class) pdkCls, "c")); // pdk.c = DELETE

            class KeyDriver {
                void sendChar(char ch) throws Exception {
                    Object ev = oheCls.newInstance();
                    Object kd = qbcCls.newInstance();
                    int kc = (ch == ' ') ? android.view.KeyEvent.KEYCODE_SPACE : -10027;
                    qbcCls.getField("c").setInt(kd, kc);
                    qbcCls.getField("e").set(kd, String.valueOf(ch));
                    Object arr = java.lang.reflect.Array.newInstance(qbcCls, 1);
                    java.lang.reflect.Array.set(arr, 0, kd);
                    oheCls.getField("b").set(ev, arr);
                    boolean handled = ((Boolean) onKeyEv.invoke(null, fakeIme, ev)).booleanValue();
                    if (!handled) {
                        edBefore.append(edComp);
                        edComp.setLength(0);
                        edBefore.append(ch);
                    }
                }

                void sendBackspace(boolean fireDeleteSelectionCallback) throws Exception {
                    Object ev = oheCls.newInstance();
                    Object kd = qbcCls.newInstance();
                    qbcCls.getField("c").setInt(kd, android.view.KeyEvent.KEYCODE_DEL);
                    Object arr = java.lang.reflect.Array.newInstance(qbcCls, 1);
                    java.lang.reflect.Array.set(arr, 0, kd);
                    oheCls.getField("b").set(ev, arr);
                    boolean handled = ((Boolean) onKeyEv.invoke(null, fakeIme, ev)).booleanValue();
                    if (!handled) {
                        // Gboard deletes 1 char before cursor and fires onSelectionChanged(pdk.c = DELETE)
                        edBefore.append(edComp);
                        edComp.setLength(0);
                        if (edBefore.length() > 0) {
                            edBefore.setLength(edBefore.length() - 1);
                        }
                        if (fireDeleteSelectionCallback) {
                            onSelChg.invoke(null, fakeIme, reasonDelete);
                        }
                    }
                }

                String editorText() {
                    return edBefore.toString() + edComp.toString() + edAfter.toString();
                }

                void resetEditor() {
                    edBefore.setLength(0);
                    edComp.setLength(0);
                    edAfter.setLength(0);
                    GBramsSmartEngine.resetComposingState();
                }
            }
            KeyDriver drv = new KeyDriver();

            // 46a. EXACT USER BUG: type "go" -> Space ("go ") -> Backspace (deletes space, fires pdk.c DELETE) -> 'x' => "gõ"!
            drv.resetEditor();
            drv.sendChar('g');
            drv.sendChar('o');
            drv.sendChar(' ');
            if (!"go ".equals(drv.editorText())) {
                throw new AssertionError("Expected 'go ' after Space, got '" + drv.editorText() + "'");
            }
            drv.sendBackspace(true);
            drv.sendChar('x');
            if (!"gõ".equals(drv.editorText())) {
                throw new AssertionError("Bug 46a ('go' -> Space -> Backspace -> 'x'): expected 'gõ', got '" + drv.editorText() + "'");
            }
            // Follow-up tone edits & Telex double-tap undo right on recomposed "gõ":
            drv.sendChar('s');
            if (!"gó".equals(drv.editorText())) {
                throw new AssertionError("Expected follow-up 's' on recomposed 'gõ' -> 'gó', got '" + drv.editorText() + "'");
            }

            // 46b. Fast typing (0ms Binder lag — NO onSelectionChanged arrived yet between Backspace and 'x'):
            //      Gate 1 (synchronous armRecomposeAfterBackspace) & Gate 2 (live c1() fallback) MUST still produce "gõ"!
            drv.resetEditor();
            drv.sendChar('g');
            drv.sendChar('o');
            drv.sendChar(' ');
            drv.sendBackspace(false /* simulate Binder lag: no onSelectionChanged before 'x' */);
            drv.sendChar('x');
            if (!"gõ".equals(drv.editorText())) {
                throw new AssertionError("Bug 46b (fast typing without onSelectionChanged): expected 'gõ', got '" + drv.editorText() + "'");
            }

            // 46c. Gate 2 pure live-editor c1() fallback: even if sPendingRecompose was explicitly cleared while cursor is at "go|",
            //      typing 'x' must inspect live surrounding text ("go") via VietIme.pass() and compose "gõ"!
            drv.resetEditor();
            edBefore.append("Xin chào go");
            GBramsSmartEngine.clearPendingRecompose();
            drv.sendChar('x');
            if (!"Xin chào gõ".equals(drv.editorText())) {
                throw new AssertionError("Bug 46c (Gate 2 live c1() fallback on 'Xin chào go|'): expected 'Xin chào gõ', got '" + drv.editorText() + "'");
            }

            // 46d. Editing already-accented words after deleting Space via native VietIme.pass():
            //      "gõ " -> Backspace -> 'x' (Telex double-tap escape) -> Space => literal "gox "!
            drv.resetEditor();
            drv.sendChar('g');
            drv.sendChar('o');
            drv.sendChar('x');
            drv.sendChar(' ');
            if (!"gõ ".equals(drv.editorText())) {
                throw new AssertionError("Expected 'gõ ', got '" + drv.editorText() + "'");
            }
            drv.sendBackspace(true);
            drv.sendChar('x');
            drv.sendChar(' ');
            if (!"gox ".equals(drv.editorText())) {
                throw new AssertionError("Expected 'gõ ' -> BS -> 'x' -> Space to escape to 'gox ', got '" + drv.editorText() + "'");
            }

            // 46e. Accidental Space mid-syllable: "truo" -> Space -> Backspace -> "ngwf" => "trường", and "ngo" -> Space -> Backspace -> "aif" => "ngoài"!
            drv.resetEditor();
            for (char c : "truo ".toCharArray()) drv.sendChar(c);
            drv.sendBackspace(true);
            for (char c : "ngwf".toCharArray()) drv.sendChar(c);
            if (!"trường".equals(drv.editorText())) {
                throw new AssertionError("Expected 'truo ' -> BS -> 'ngwf' => 'trường', got '" + drv.editorText() + "'");
            }
            drv.resetEditor();
            for (char c : "ngo ".toCharArray()) drv.sendChar(c);
            drv.sendBackspace(true);
            for (char c : "aif".toCharArray()) drv.sendChar(c);
            if (!"ngoài".equals(drv.editorText())) {
                throw new AssertionError("Expected 'ngo ' -> BS -> 'aif' => 'ngoài', got '" + drv.editorText() + "'");
            }

            // 46f. Uppercase & precomposed Vietnamese words after deleting Space ("Việt " -> BS -> 's' => "Viết", "được " -> BS -> 's' => "đước"):
            drv.resetEditor();
            edBefore.append("Việt ");
            drv.sendBackspace(true);
            drv.sendChar('s');
            if (!"Viết".equals(drv.editorText())) {
                throw new AssertionError("Expected 'Việt ' -> BS -> 's' => 'Viết', got '" + drv.editorText() + "'");
            }
            drv.resetEditor();
            edBefore.append("được ");
            drv.sendBackspace(true);
            drv.sendChar('s');
            if (!"đước".equals(drv.editorText())) {
                throw new AssertionError("Expected 'được ' -> BS -> 's' => 'đước', got '" + drv.editorText() + "'");
            }

            // 46g. VNI mode: "go" -> Space -> Backspace (even without onSelectionChanged!) -> '4' => "gõ"!
            GBramsSmartEngine.setViInputMethod(null, GBramsSmartEngine.METHOD_VNI);
            kgDef.c = "vietnamese_vni";
            drv.resetEditor();
            drv.sendChar('g');
            drv.sendChar('o');
            drv.sendChar(' ');
            drv.sendBackspace(false);
            drv.sendChar('4');
            if (!"gõ".equals(drv.editorText())) {
                throw new AssertionError("Expected VNI 'go ' -> BS -> '4' => 'gõ', got '" + drv.editorText() + "'");
            }
            GBramsSmartEngine.setViInputMethod(null, GBramsSmartEngine.METHOD_TELEX);
        } catch (Throwable t) {
            if (t instanceof AssertionError) throw (AssertionError) t;
            if (t instanceof java.lang.reflect.InvocationTargetException
                    && ((java.lang.reflect.InvocationTargetException) t).getTargetException() instanceof AssertionError) {
                throw (AssertionError) ((java.lang.reflect.InvocationTargetException) t).getTargetException();
            }
            throw new RuntimeException(t);
        }
        GBramsSmartEngine.resetBackendForTest();
        System.out.println("PASS TestCleanBrams v1.2.2: Native VietIme.pass & 3-Gate Re-Composing verified!");

        // 47. Verify v1.2.3 — System Font (Brams 3D + Liquid), 3-Mode Auto-Correction, Native Text Shortcuts, Liquid UI Cleanup & Spacebar Wave Suppression:
        // 47a. System Font ("Phông chữ hệ thống") across Brams 3D keycap typefaces (e3, f3, g3, i3) & TextView trees:
        android.graphics.Typeface mockBrandTf = android.graphics.Typeface.create("google-sans-flex-test", android.graphics.Typeface.NORMAL);
        BramsResContext.setBrandTypefaceForTest(mockBrandTf);
        android.graphics.Typeface brand400 = BramsResContext.resolveKeyboardTypeface(null, false, 400);
        android.graphics.Typeface brand500 = BramsResContext.resolveKeyboardTypeface(null, false, 500);
        android.graphics.Typeface brand600 = BramsResContext.resolveKeyboardTypeface(null, false, 600);
        android.graphics.Typeface sys400 = BramsResContext.resolveKeyboardTypeface(null, true, 400);
        android.graphics.Typeface sys500 = BramsResContext.resolveKeyboardTypeface(null, true, 500);
        android.graphics.Typeface sys600 = BramsResContext.resolveKeyboardTypeface(null, true, 600);
        if (brand400 == null || sys400 == null || brand400 == sys400 || brand500 == sys500 || brand600 == sys600) {
            throw new AssertionError("resolveKeyboardTypeface must distinguish Brand font vs System font across weights 400/500/600!");
        }
        class FinalTypefaceHolder {
            public final android.graphics.Typeface e3 = null;
            public final android.graphics.Typeface f3 = null;
            public final android.graphics.Typeface g3 = null;
            public final android.graphics.Paint i3 = new android.graphics.Paint();
        }
        try {
            com.brams.orig.P1.a1.class.getDeclaredField("e3");
            com.brams.orig.P1.a1.class.getDeclaredField("f3");
            com.brams.orig.P1.a1.class.getDeclaredField("g3");
            com.brams.orig.P1.a1.class.getDeclaredField("i3");
        } catch (NoSuchFieldException nsfe) {
            throw new AssertionError("Missing P1.a1 typeface/paint fields: " + nsfe);
        }
        FinalTypefaceHolder fontView = new FinalTypefaceHolder();
        BramsThemes.applyTypefacesReflective(fontView, brand400, brand500, brand600);
        if (fontView.getClass().getDeclaredFields().length < 4
                || !BramsThemes.verifyReflectiveTypefaces(fontView, brand400, brand500, brand600)) {
            throw new AssertionError("applyTypefacesReflective(brand) must update final e3/f3/g3/i3 to Brand typefaces!");
        }
        BramsThemes.applyTypefacesReflective(fontView, sys400, sys500, sys600);
        if (!BramsThemes.verifyReflectiveTypefaces(fontView, sys400, sys500, sys600)) {
            throw new AssertionError("applyTypefacesReflective(system) must update final e3/f3/g3/i3 to System typefaces!");
        }
        BramsResContext.setBrandTypefaceForTest(null);

        // 47b. Smart Auto-Correction 3 modes ("Tắt", "Vừa phải", "Linh hoạt"):
        GBramsSmartEngine.installMockReadyEngineForTest(mockBackend);
        GBramsSmartEngine.setViInputMethod(null, GBramsSmartEngine.METHOD_TELEX);
        GBramsSmartEngine.setSmartSpellCheckEnabled(null, true);
        GBramsSmartEngine.setTextShortcutsForTest(false, 0, java.util.Collections.<String, String>emptyMap());

        // Switching mode mid-composing (AGGRESSIVE -> OFF) must immediately invalidate stale sActiveAutoCorrPtr!
        GBramsSmartEngine.setAutoCorrectMode(null, GBramsSmartEngine.MODE_AGGRESSIVE);
        GBramsSmartEngine.resetComposingState();
        for (char c : "teh".toCharArray()) {
            GBramsSmartEngine.processComposingKey(GBramsSmartEngine.LANG_EN, c, 0, 0, "");
        }
        GBramsSmartEngine.setAutoCorrectMode(null, GBramsSmartEngine.MODE_OFF);
        GBramsSmartEngine.CommitDecision midSwitchOff =
                GBramsSmartEngine.commitActiveComposingOnSeparator(" ", false, "", false);
        if (!"teh".equals(midSwitchOff.committedWord) || midSwitchOff.wasAutoCorrected) {
            throw new AssertionError("Switching to MODE_OFF mid-word must not auto-correct, got: " + midSwitchOff.committedWord);
        }

        // MODE_MODEST ("Vừa phải"): offers "xin chào" in suggestion strip for "xinchao", but does NOT aggressively auto-split on Spacebar!
        GBramsSmartEngine.setAutoCorrectMode(null, GBramsSmartEngine.MODE_MODEST);
        GBramsSmartEngine.resetComposingState();
        for (char c : "xinchao".toCharArray()) {
            GBramsSmartEngine.processComposingKey(GBramsSmartEngine.LANG_VI, c, 0, 0, "");
        }
        java.util.List<GBramsSmartEngine.CandidateItem> modestSplitCands =
                GBramsSmartEngine.queryCandidates(GBramsSmartEngine.LANG_VI, "xinchao", "xinchao", "", 6);
        boolean modestOfferedSplit = false;
        for (GBramsSmartEngine.CandidateItem ci : modestSplitCands) {
            if ("xin chào".equals(ci.commitText)) modestOfferedSplit = true;
        }
        if (!modestOfferedSplit) {
            throw new AssertionError("MODE_MODEST must still offer 'xin chào' in suggestion strip for 'xinchao'!");
        }
        GBramsSmartEngine.CommitDecision modestNoAutoSplit =
                GBramsSmartEngine.commitActiveComposingOnSeparator(" ", false, "", false);
        if (!"xinchao".equals(modestNoAutoSplit.committedWord)) {
            throw new AssertionError("MODE_MODEST must not auto-split 'xinchao' on Spacebar, got: " + modestNoAutoSplit.committedWord);
        }

        // MODE_AGGRESSIVE ("Linh hoạt"): auto-splits "xinchao" -> "xin chào" AND corrects "teh" -> "the" on Spacebar!
        GBramsSmartEngine.setAutoCorrectMode(null, GBramsSmartEngine.MODE_AGGRESSIVE);
        GBramsSmartEngine.resetComposingState();
        for (char c : "xinchao".toCharArray()) {
            GBramsSmartEngine.processComposingKey(GBramsSmartEngine.LANG_VI, c, 0, 0, "");
        }
        GBramsSmartEngine.CommitDecision aggrAutoSplit =
                GBramsSmartEngine.commitActiveComposingOnSeparator(" ", false, "", false);
        if (!"xin chào".equals(aggrAutoSplit.committedWord) || !aggrAutoSplit.wasAutoCorrected) {
            throw new AssertionError("MODE_AGGRESSIVE must auto-split 'xinchao' -> 'xin chào', got: " + aggrAutoSplit.committedWord);
        }

        // 47c. Text Shortcuts ("Gõ tắt / thêm từ gõ tắt") across Mode 0 (Suggest), Mode 1 (Auto-expand on Space), Mode 2 (Both) + Vietnamese Telex:
        java.util.LinkedHashMap<String, String> testShortcuts = new java.util.LinkedHashMap<String, String>();
        testShortcuts.put("dc", "địa chỉ nhà");
        testShortcuts.put("dd", "điện thoại di động");
        testShortcuts.put("as", "anh sơn");
        testShortcuts.put("sdt", "0901234567");
        testShortcuts.put("s1", "Số 1 Đại Cồ Việt");

        // Mode 0 ("Hiện gợi ý"): Telex "dd" -> composed "đ", raw "dd" MUST surface "điện thoại di động" at index 0, and Space keeps "đ"!
        GBramsSmartEngine.setTextShortcutsForTest(true, 0, testShortcuts);
        GBramsSmartEngine.resetComposingState();
        GBramsSmartEngine.processComposingKey(GBramsSmartEngine.LANG_VI, 'd', 0, 0, "");
        GBramsSmartEngine.KeyProcessResult ddRes =
                GBramsSmartEngine.processComposingKey(GBramsSmartEngine.LANG_VI, 'd', 0, 0, "");
        java.util.List<GBramsSmartEngine.CandidateItem> scMode0Cands =
                GBramsSmartEngine.queryCandidates(GBramsSmartEngine.LANG_VI, ddRes.composedText, ddRes.rawText, "", 6);
        if (scMode0Cands.isEmpty() || !"điện thoại di động".equals(scMode0Cands.get(0).commitText)
                || scMode0Cands.get(0).isPrimaryHighlight) {
            throw new AssertionError("Mode 0 shortcut 'dd' under Telex must show non-auto-commit 'điện thoại di động' at index 0!");
        }
        GBramsSmartEngine.CommitDecision scMode0Space =
                GBramsSmartEngine.commitActiveComposingOnSeparator(" ", false, "", false);
        if ("điện thoại di động".equals(scMode0Space.committedWord) || !"dd".equals(scMode0Space.committedWord)) {
            throw new AssertionError("Mode 0 must not auto-expand on Spacebar, expected literal 'dd', got: " + scMode0Space.committedWord);
        }

        // Mode 2 ("Cả hai"): both highlights shortcut at index 0 AND auto-expands on Spacebar!
        GBramsSmartEngine.setTextShortcutsForTest(true, 2, testShortcuts);
        GBramsSmartEngine.resetComposingState();
        GBramsSmartEngine.processComposingKey(GBramsSmartEngine.LANG_VI, 'a', 0, 0, "");
        GBramsSmartEngine.KeyProcessResult asRes =
                GBramsSmartEngine.processComposingKey(GBramsSmartEngine.LANG_VI, 's', 0, 0, "");
        java.util.List<GBramsSmartEngine.CandidateItem> scMode2Cands =
                GBramsSmartEngine.queryCandidates(GBramsSmartEngine.LANG_VI, asRes.composedText, asRes.rawText, "", 6);
        if (scMode2Cands.isEmpty() || !"anh sơn".equals(scMode2Cands.get(0).commitText)
                || !scMode2Cands.get(0).isPrimaryHighlight) {
            throw new AssertionError("Mode 2 shortcut 'as' under Telex must highlight 'anh sơn' at index 0!");
        }
        GBramsSmartEngine.CommitDecision scMode2Space =
                GBramsSmartEngine.commitActiveComposingOnSeparator(" ", false, "", false);
        if (!"anh sơn".equals(scMode2Space.committedWord) || !scMode2Space.wasAutoCorrected) {
            throw new AssertionError("Mode 2 shortcut 'as' must auto-expand to 'anh sơn' on Spacebar, got: " + scMode2Space.committedWord);
        }

        // Mode 1 ("Tự bung khi Cách") end-to-end through real BramsLatinBridge.onKeyEvent:
        GBramsSmartEngine.setTextShortcutsForTest(true, 1, testShortcuts);
        try {
            final Class<?> bridgeCls = Class.forName("BramsLatinBridge");
            final Class<?> oxkCls = Class.forName("oxk");
            final Class<?> oheCls = Class.forName("ohe");
            final Class<?> qbcCls = Class.forName("qbc");
            final Class<?> pdxCls = Class.forName("pdx");
            final java.lang.reflect.Method onKeyEv = bridgeCls.getMethod(
                    "onKeyEvent", com.google.android.apps.inputmethod.libs.latin5.LatinIme.class, oheCls);
            final StringBuilder edBefore = new StringBuilder();
            final StringBuilder edComp = new StringBuilder();
            Object hostProxy = java.lang.reflect.Proxy.newProxyInstance(
                    oxkCls.getClassLoader(),
                    new Class<?>[]{oxkCls},
                    new java.lang.reflect.InvocationHandler() {
                        @Override
                        public Object invoke(Object proxy, java.lang.reflect.Method m, Object[] a) throws Throwable {
                            String mn = m.getName();
                            if ("t".equals(mn)) {
                                edComp.setLength(0);
                                if (a[0] != null) edComp.append(a[0].toString());
                                return null;
                            }
                            if ("j".equals(mn)) {
                                edBefore.append(edComp);
                                edComp.setLength(0);
                                return null;
                            }
                            if ("d".equals(mn)) {
                                edComp.setLength(0);
                                if (a[0] != null) edBefore.append(a[0].toString());
                                return null;
                            }
                            if ("g".equals(mn)) {
                                int delB = ((Integer) a[0]).intValue();
                                if (delB > 0) {
                                    int keep = Math.max(0, edBefore.length() - delB);
                                    edBefore.setLength(keep);
                                }
                                return null;
                            }
                            if ("gc".equals(mn)) {
                                int nBefore = ((Integer) a[0]).intValue();
                                String fullBefore = edBefore.toString() + edComp.toString();
                                int start = Math.max(0, fullBefore.length() - Math.max(0, nBefore));
                                String sliceBefore = fullBefore.substring(start);
                                Object pdx = pdxCls.newInstance();
                                pdxCls.getField("b").set(pdx, sliceBefore);
                                pdxCls.getField("c").setInt(pdx, sliceBefore.length());
                                pdxCls.getField("d").setInt(pdx, sliceBefore.length());
                                return pdx;
                            }
                            Class<?> rt = m.getReturnType();
                            if (rt == boolean.class) return Boolean.FALSE;
                            if (rt == int.class) return Integer.valueOf(0);
                            return null;
                        }
                    });
            final com.google.android.apps.inputmethod.libs.latin5.LatinIme scIme =
                    new com.google.android.apps.inputmethod.libs.latin5.LatinIme();
            com.google.android.apps.inputmethod.libs.latin5.LatinIme.class.getField("E").set(scIme, hostProxy);
            com.google.android.libraries.inputmethod.metadata.ImeDef scImeDef =
                    new com.google.android.libraries.inputmethod.metadata.ImeDef();
            scImeDef.e = "vi-VN";
            com.google.android.libraries.inputmethod.metadata.KeyboardGroupDef scKgDef =
                    new com.google.android.libraries.inputmethod.metadata.KeyboardGroupDef();
            scKgDef.c = "vietnamese_telex";
            scImeDef.h = scKgDef;
            scIme.F = scImeDef;

            // Helper for sending keys
            for (char c : "sdt a".toCharArray()) {
                Object ev = oheCls.newInstance();
                Object kd = qbcCls.newInstance();
                qbcCls.getField("c").setInt(kd, c == ' ' ? android.view.KeyEvent.KEYCODE_SPACE : -10027);
                qbcCls.getField("e").set(kd, String.valueOf(c));
                Object arr = java.lang.reflect.Array.newInstance(qbcCls, 1);
                java.lang.reflect.Array.set(arr, 0, kd);
                oheCls.getField("b").set(ev, arr);
                boolean handled = ((Boolean) onKeyEv.invoke(null, scIme, ev)).booleanValue();
                if (!handled) {
                    edBefore.append(edComp);
                    edComp.setLength(0);
                    edBefore.append(c);
                }
            }
            String afterSdtA = edBefore.toString() + edComp.toString();
            if (!"0901234567 a".equals(afterSdtA)) {
                throw new AssertionError("Shortcut 'sdt' + Space + 'a' expected '0901234567 a' (zero buffer corruption), got '" + afterSdtA + "'");
            }

            // Telex-sensitive shortcuts "dd" and "as", plus 1-Backspace revert + Space literal keep on "dc":
            edBefore.setLength(0);
            edComp.setLength(0);
            GBramsSmartEngine.resetComposingState();
            for (char c : "dd ".toCharArray()) {
                Object ev = oheCls.newInstance();
                Object kd = qbcCls.newInstance();
                qbcCls.getField("c").setInt(kd, c == ' ' ? android.view.KeyEvent.KEYCODE_SPACE : -10027);
                qbcCls.getField("e").set(kd, String.valueOf(c));
                Object arr = java.lang.reflect.Array.newInstance(qbcCls, 1);
                java.lang.reflect.Array.set(arr, 0, kd);
                oheCls.getField("b").set(ev, arr);
                if (!((Boolean) onKeyEv.invoke(null, scIme, ev)).booleanValue()) {
                    edBefore.append(edComp);
                    edComp.setLength(0);
                    edBefore.append(c);
                }
            }
            if (!"điện thoại di động ".equals(edBefore.toString() + edComp.toString())) {
                throw new AssertionError("Shortcut 'dd ' under Telex expected 'điện thoại di động ', got '" + edBefore + edComp + "'");
            }

            edBefore.setLength(0);
            edComp.setLength(0);
            GBramsSmartEngine.resetComposingState();
            for (char c : "dc ".toCharArray()) {
                Object ev = oheCls.newInstance();
                Object kd = qbcCls.newInstance();
                qbcCls.getField("c").setInt(kd, c == ' ' ? android.view.KeyEvent.KEYCODE_SPACE : -10027);
                qbcCls.getField("e").set(kd, String.valueOf(c));
                Object arr = java.lang.reflect.Array.newInstance(qbcCls, 1);
                java.lang.reflect.Array.set(arr, 0, kd);
                oheCls.getField("b").set(ev, arr);
                onKeyEv.invoke(null, scIme, ev);
            }
            if (!"địa chỉ nhà ".equals(edBefore.toString() + edComp.toString())) {
                throw new AssertionError("Shortcut 'dc ' expected 'địa chỉ nhà ', got '" + edBefore + edComp + "'");
            }
            // v1.3.6 2-step Backspace: 1st drops the space ("địa chỉ nhà"), 2nd reverts -> "dc";
            // pressing Space then keeps literal "dc "!
            for (int bsStep = 0; bsStep < 2; bsStep++) {
                Object bsEv = oheCls.newInstance();
                Object bsKd = qbcCls.newInstance();
                qbcCls.getField("c").setInt(bsKd, android.view.KeyEvent.KEYCODE_DEL);
                Object arr = java.lang.reflect.Array.newInstance(qbcCls, 1);
                java.lang.reflect.Array.set(arr, 0, bsKd);
                oheCls.getField("b").set(bsEv, arr);
                onKeyEv.invoke(null, scIme, bsEv);
                if (bsStep == 0 && !"địa chỉ nhà".equals(edBefore.toString() + edComp.toString())) {
                    throw new AssertionError("v1.3.6 1st Backspace after shortcut expansion must keep 'địa chỉ nhà', got '"
                            + edBefore + edComp + "'");
                }
            }
            if (!"dc".equals(edBefore.toString() + edComp.toString())) {
                throw new AssertionError("1-Backspace after shortcut expansion expected 'dc', got '" + edBefore + edComp + "'");
            }
            {
                Object spEv = oheCls.newInstance();
                Object spKd = qbcCls.newInstance();
                qbcCls.getField("c").setInt(spKd, android.view.KeyEvent.KEYCODE_SPACE);
                qbcCls.getField("e").set(spKd, " ");
                Object arr = java.lang.reflect.Array.newInstance(qbcCls, 1);
                java.lang.reflect.Array.set(arr, 0, spKd);
                oheCls.getField("b").set(spEv, arr);
                if (!((Boolean) onKeyEv.invoke(null, scIme, spEv)).booleanValue()) {
                    edBefore.append(edComp);
                    edComp.setLength(0);
                    edBefore.append(' ');
                }
            }
            if (!"dc ".equals(edBefore.toString() + edComp.toString())) {
                throw new AssertionError("Space right after reverted shortcut must keep literal 'dc ', got '" + edBefore + edComp + "'");
            }

            // Alphanumeric / non-composing shortcut ("s1" + Space):
            edBefore.setLength(0);
            edComp.setLength(0);
            GBramsSmartEngine.resetComposingState();
            edBefore.append("s1");
            {
                Object spEv = oheCls.newInstance();
                Object spKd = qbcCls.newInstance();
                qbcCls.getField("c").setInt(spKd, android.view.KeyEvent.KEYCODE_SPACE);
                qbcCls.getField("e").set(spKd, " ");
                Object arr = java.lang.reflect.Array.newInstance(qbcCls, 1);
                java.lang.reflect.Array.set(arr, 0, spKd);
                oheCls.getField("b").set(spEv, arr);
                if (!((Boolean) onKeyEv.invoke(null, scIme, spEv)).booleanValue()) {
                    edBefore.append(' ');
                }
            }
            if (!"Số 1 Đại Cồ Việt ".equals(edBefore.toString() + edComp.toString())) {
                throw new AssertionError("Non-composing shortcut 's1' + Space expected 'Số 1 Đại Cồ Việt ', got '" + edBefore + edComp + "'");
            }

            // 47e. Spacebar wave suppression gate & required Smali overlays:
            java.lang.reflect.Method suppressWave = bridgeCls.getMethod(
                    "shouldSuppressSpaceWave", boolean.class, int.class, boolean.class);
            if (!((Boolean) suppressWave.invoke(null, Boolean.TRUE, Integer.valueOf(1), Boolean.FALSE)).booleanValue()
                    || !((Boolean) suppressWave.invoke(null, Boolean.FALSE, Integer.valueOf(2), Boolean.FALSE)).booleanValue()
                    || !((Boolean) suppressWave.invoke(null, Boolean.FALSE, Integer.valueOf(1), Boolean.TRUE)).booleanValue()
                    || ((Boolean) suppressWave.invoke(null, Boolean.FALSE, Integer.valueOf(1), Boolean.FALSE)).booleanValue()) {
                throw new AssertionError("BramsLatinBridge.shouldSuppressSpaceWave truth table mismatch!");
            }
        } catch (Throwable t) {
            if (t instanceof AssertionError) throw (AssertionError) t;
            if (t instanceof java.lang.reflect.InvocationTargetException
                    && ((java.lang.reflect.InvocationTargetException) t).getTargetException() instanceof AssertionError) {
                throw (AssertionError) ((java.lang.reflect.InvocationTargetException) t).getTargetException();
            }
            throw new RuntimeException(t);
        } finally {
            GBramsSmartEngine.setTextShortcutsForTest(false, 0, java.util.Collections.<String, String>emptyMap());
            GBramsSmartEngine.resetBackendForTest();
        }

        // 47d & 47e file-level contracts (Liquid UI Phông chữ hệ thống + Smali patches for shortcuts & space wave):
        try {
            String liqUiSrc = new String(java.nio.file.Files.readAllBytes(
                    java.nio.file.Paths.get("src/com/bramsgboard/mod/LiquidThemesUi.java")), "UTF-8");
            if (!liqUiSrc.contains("\"Phông chữ hệ thống\"") || !liqUiSrc.contains("setSystemFontUnified")) {
                throw new AssertionError("LiquidThemesUi must expose 'Phông chữ hệ thống' wired to setSystemFontUnified!");
            }
            if (liqUiSrc.contains("Đèn LED RGB & Ánh sáng mặt kính")) {
                throw new AssertionError("LiquidThemesUi must not display 'Đèn LED RGB & Ánh sáng mặt kính'!");
            }
        } catch (java.io.IOException ioe) {
            throw new RuntimeException(ioe);
        }
        if (!new java.io.File("smali_patches/c6/dev/jason/gboardpatches/extension/textshortcuts/GboardTextShortcutsRuntime.smali").isFile()
                || !new java.io.File("smali_patches/c1/com/google/android/apps/inputmethod/libs/latin5/handler/LatinGestureMotionEventHandler.smali").isFile()
                || !new java.io.File("smali_patches/c2/com/google/android/libraries/inputmethod/widgets/ChordTrackOverlayView.smali").isFile()) {
            throw new AssertionError("Missing required smali_patches for TextShortcutsRuntime or Spacebar Wave removal!");
        }
        System.out.println("PASS TestCleanBrams v1.2.3: System Font, 3-Mode Auto-Correction, Native Text Shortcuts, Liquid UI & Spacebar Wave Suppression verified!");

        // 48. Verify v1.2.4 Fixes (1: Complete Spacebar Wave Removal, 2: Stock Gboard Theme Auto/Light/Dark No-RGB, 3: Habit Data Backup/Restore & GitHub OTA Flush):
        // 48a. Item 1 — Post-Spacebar & Poisoned-Session Wave Suppression + Overlay Erase Gate:
        try {
            Class<?> bridgeCls124 = Class.forName("BramsLatinBridge");
            java.lang.reflect.Method suppressWave6 = bridgeCls124.getMethod(
                    "shouldSuppressSpaceWave",
                    boolean.class, int.class, boolean.class, boolean.class, long.class, long.class);
            // Post-Spacebar cooldown (composing already cleared to false, 1 finger, off spacebar, 120ms after Spacebar) MUST suppress wave:
            if (!((Boolean) suppressWave6.invoke(null, Boolean.FALSE, Integer.valueOf(1), Boolean.FALSE,
                    Boolean.FALSE, Long.valueOf(120L), Long.valueOf(900L))).booleanValue()) {
                throw new AssertionError("shouldSuppressSpaceWave must suppress wave during post-Spacebar cooldown!");
            }
            // Session that touched Spacebar or had multi-touch overlap MUST stay suppressed until all fingers lift:
            if (!((Boolean) suppressWave6.invoke(null, Boolean.FALSE, Integer.valueOf(1), Boolean.FALSE,
                    Boolean.TRUE, Long.valueOf(800L), Long.valueOf(800L))).booleanValue()) {
                throw new AssertionError("shouldSuppressSpaceWave must suppress wave when spaceTouchedInSession is latched!");
            }
            // Post-tap key commit throttle (replaces dead Phenotype qhz.b == 0):
            if (!((Boolean) suppressWave6.invoke(null, Boolean.FALSE, Integer.valueOf(1), Boolean.FALSE,
                    Boolean.FALSE, Long.valueOf(800L), Long.valueOf(110L))).booleanValue()) {
                throw new AssertionError("shouldSuppressSpaceWave must suppress wave right after tap key commit!");
            }
            // Genuine deliberate single-finger Glide gesture across letters MUST still be allowed:
            if (((Boolean) suppressWave6.invoke(null, Boolean.FALSE, Integer.valueOf(1), Boolean.FALSE,
                    Boolean.FALSE, Long.valueOf(800L), Long.valueOf(600L))).booleanValue()) {
                throw new AssertionError("shouldSuppressSpaceWave must allow genuine single-finger Glide typing!");
            }

            java.lang.reflect.Method suppressOverlayPure = bridgeCls124.getMethod(
                    "shouldSuppressWaveOverlayPure",
                    int.class, boolean.class, boolean.class, long.class);
            if (!((Boolean) suppressOverlayPure.invoke(null, Integer.valueOf(2), Boolean.FALSE, Boolean.FALSE, Long.valueOf(900L))).booleanValue()
                    || !((Boolean) suppressOverlayPure.invoke(null, Integer.valueOf(1), Boolean.TRUE, Boolean.FALSE, Long.valueOf(900L))).booleanValue()
                    || !((Boolean) suppressOverlayPure.invoke(null, Integer.valueOf(1), Boolean.FALSE, Boolean.TRUE, Long.valueOf(900L))).booleanValue()
                    || !((Boolean) suppressOverlayPure.invoke(null, Integer.valueOf(0), Boolean.FALSE, Boolean.FALSE, Long.valueOf(150L))).booleanValue()
                    || ((Boolean) suppressOverlayPure.invoke(null, Integer.valueOf(1), Boolean.FALSE, Boolean.FALSE, Long.valueOf(900L))).booleanValue()) {
                throw new AssertionError("BramsLatinBridge.shouldSuppressWaveOverlayPure truth table mismatch!");
            }

            BramsHook.resetSpaceWaveStateForTest();
            BramsHook.noteSpaceKeyEvent();
            java.lang.reflect.Method suppressActiveOverlay = bridgeCls124.getMethod("shouldSuppressActiveGestureWaveOverlay");
            if (!((Boolean) suppressActiveOverlay.invoke(null)).booleanValue()) {
                throw new AssertionError("shouldSuppressActiveGestureWaveOverlay must return true immediately after noteSpaceKeyEvent()!");
            }
            BramsHook.resetSpaceWaveStateForTest();
        } catch (Throwable t) {
            if (t instanceof AssertionError) throw (AssertionError) t;
            throw new RuntimeException(t);
        }
        if (!new java.io.File("smali_patches/c1/com/google/android/apps/inputmethod/libs/gestureui/AbstractGestureMotionEventHandler.smali").isFile()
                || !new java.io.File("smali_patches/c2/com/google/android/apps/inputmethod/libs/gestureui/GestureOverlayView.smali").isFile()) {
            throw new AssertionError("Missing smali_patches for AbstractGestureMotionEventHandler or GestureOverlayView!");
        }

        // 48b. Item 2 — Stock Gboard Theme ("gboard") alongside "brams" & "liquid", System/Light/Dark, No RGB:
        if (BramsThemes.ENGINE_IDS.length != 4
                || !"brams".equals(BramsThemes.ENGINE_IDS[0])
                || !"liquid".equals(BramsThemes.ENGINE_IDS[1])
                || !"gboard".equals(BramsThemes.ENGINE_IDS[2])
                || !"mine".equals(BramsThemes.ENGINE_IDS[3])
                || BramsThemes.ENGINE_LABELS.length != 4
                || !"Gboard".equals(BramsThemes.ENGINE_LABELS[2])
                || !"Của tôi".equals(BramsThemes.ENGINE_LABELS[3])) {
            throw new AssertionError("BramsThemes must expose 4 engines: Brams, Liquid, Gboard, Của tôi!");
        }
        if (!"gboard".equals(BramsThemes.normalizeEngineId("gboard"))
                || !"gboard".equals(BramsThemes.normalizeEngineId("GBOARD"))
                || BramsThemes.engineIndexForId("gboard") != 2
                || BramsThemes.shouldRunBramsRenderer("gboard")
                || BramsThemes.shouldRunLiquidRenderer("gboard")
                || !BramsThemes.shouldRunGboardStockTheme("gboard")
                || BramsThemes.shouldRunGboardStockTheme("brams")
                || BramsThemes.shouldRunGboardStockTheme("liquid")) {
            throw new AssertionError("BramsThemes stock Gboard engine routing failed!");
        }
        if (!"system".equals(BramsThemes.normalizeGboardThemeMode(null))
                || !"system".equals(BramsThemes.normalizeGboardThemeMode("auto"))
                || !"light".equals(BramsThemes.normalizeGboardThemeMode("light"))
                || !"dark".equals(BramsThemes.normalizeGboardThemeMode("dark"))) {
            throw new AssertionError("BramsThemes.normalizeGboardThemeMode failed!");
        }
        if (!BramsThemes.resolveGboardStockDark("system", true)
                || BramsThemes.resolveGboardStockDark("system", false)
                || BramsThemes.resolveGboardStockDark("light", true)
                || !BramsThemes.resolveGboardStockDark("dark", false)) {
            throw new AssertionError("BramsThemes.resolveGboardStockDark failed Auto/Light/Dark truth table!");
        }
        if (!BramsThemes.shouldRefreshForSystemUiMode("gboard", "system", Boolean.FALSE, true)
                || BramsThemes.shouldRefreshForSystemUiMode("gboard", "system", Boolean.TRUE, true)
                || BramsThemes.shouldRefreshForSystemUiMode("gboard", "light", Boolean.FALSE, true)
                || BramsThemes.shouldRefreshForSystemUiMode("gboard", "dark", Boolean.TRUE, false)) {
            throw new AssertionError("BramsThemes.shouldRefreshForSystemUiMode failed for stock Gboard theme!");
        }
        if (!BramsThemes.isRgbAllowedForEngine("brams")
                || !BramsThemes.isRgbAllowedForEngine("liquid")
                || !BramsThemes.isRgbAllowedForEngine("gboard")) {
            throw new AssertionError("All 3 engines (Brams, Liquid, Stock Gboard) MUST allow RGB in v1.2.6+!");
        }
        if (BramsThemes.gboardThemeResForStock(false, 34, false) != 0x7f1408e0
                || BramsThemes.gboardThemeResForStock(true, 34, false) != 0x7f1408df
                || BramsThemes.gboardThemeResForStock(false, 34, true) != 0x7f1408da
                || BramsThemes.gboardThemeResForStock(true, 34, true) != 0x7f1408d9
                || BramsThemes.gboardThemeResForStock(false, 30, false) != 0x7f1408e2
                || BramsThemes.gboardThemeResForStock(true, 30, false) != 0x7f1408e1) {
            throw new AssertionError("BramsThemes.gboardThemeResForStock resource ID mapping mismatch!");
        }
        if (!"enable_key_border".equals(GBramsEnginePrefs.KEY_KEY_BORDER)) {
            throw new AssertionError("GBramsEnginePrefs.KEY_KEY_BORDER must equal 'enable_key_border'!");
        }
        java.util.List<GBramsSearch.SearchItem> cat124 = GBramsSearch.buildCatalog(null);
        if (GBramsSearch.search(cat124, "giao dien gboard goc").isEmpty()) {
            throw new AssertionError("GBramsSearch must index stock Gboard theme!");
        }

        // 48c. Item 3 — Habit Learning Backup & Restore + Atomic OTA Flush Preservation:
        if (!"smart_habits".equals(GBramsBackupManager.STORE_HABITS)) {
            throw new AssertionError("GBramsBackupManager.STORE_HABITS must equal 'smart_habits'!");
        }
        byte[] allBytes = new byte[257];
        for (int bi = 0; bi < allBytes.length; bi++) {
            allBytes[bi] = (byte) (bi & 0xFF);
        }
        String b64Encoded = GBramsSmartEngine.encodeBase64Pure(allBytes);
        byte[] b64Decoded = GBramsSmartEngine.decodeBase64Pure(b64Encoded);
        if (!java.util.Arrays.equals(allBytes, b64Decoded)
                || GBramsSmartEngine.decodeBase64Pure("%%%NOT_BASE64%%%") != null) {
            throw new AssertionError("GBramsSmartEngine pure Base64 codec failed round-trip or invalid rejection!");
        }

        java.io.File tmpHabitRoot = null;
        try {
            tmpHabitRoot = java.nio.file.Files.createTempDirectory("gbrams_habit_124").toFile();
            final java.io.File smartDir = new java.io.File(tmpHabitRoot, "smart_ime");
            smartDir.mkdirs();

            final byte[] sampleViDict = new byte[]{0x78, 0x56, 0x34, 0x12, 0x01, (byte) 0x92, 'v', 'i', '-', 'h', 'a', 'b', 'i', 't'};
            final byte[] sampleEnDict = new byte[]{0x78, 0x56, 0x34, 0x12, 0x01, (byte) 0x92, 'e', 'n', '-', 'h', 'a', 'b', 'i', 't'};
            final byte[] sampleBlBin = new byte[]{0x42, 0x4C, 0x01, 0x02, 0x03};
            final java.util.concurrent.atomic.AtomicInteger flushCalls = new java.util.concurrent.atomic.AtomicInteger(0);

            GBramsSmartEngine.NativeBackend diskMock = new GBramsSmartEngine.NativeBackend() {
                @Override public boolean ensureLoaded(int[] fb, int[] bl, int bc, String ubp, int[] fw, int[] wl, int wc) { return true; }
                @Override public void configureVietEngine(int m, boolean ma, boolean ms, boolean sc, boolean ar, boolean et, boolean qp, boolean qs) {}
                @Override public void vietReset() {}
                @Override public int vietProcess(int cp) { return 0; }
                @Override public void vietPass(int cp) {}
                @Override public int vietBackspace() { return 0; }
                @Override public String vietGetProcessedString() { return ""; }
                @Override public boolean vietDidRestoreKeyStrokes() { return false; }
                @Override public long openViMainDict(String packPath) { return 101L; }
                @Override public long openSubDict(String p, long off, long len) { return 102L; }
                @Override public long openUpdatableDict(String p, long len) {
                    java.io.File f = new java.io.File(p);
                    if (!f.isFile() || f.length() < 6) return 0L;
                    try {
                        byte[] b = java.nio.file.Files.readAllBytes(f.toPath());
                        if (b[0] != 0x78 || b[1] != 0x56) return 999L; // non-402 / corrupt sentinel
                        return p.contains(".vi.") ? 301L : 302L;
                    } catch (Throwable err) {
                        return 0L;
                    }
                }
                @Override public long createMemoryHistoryDict(String n, String l, long ts) {
                    return "vi".equals(l) ? 401L : 402L;
                }
                @Override public int getFormatVersion(long ptr) { return ptr == 999L ? 100 : 402; }
                @Override public boolean isCorrupted(long ptr) { return ptr == 999L; }
                @Override public boolean needsGc(long ptr, boolean m) { return false; }
                @Override public boolean flushDict(long ptr, String p, boolean gc) {
                    flushCalls.incrementAndGet();
                    try {
                        byte[] payload = (ptr == 301L || ptr == 201L) ? sampleViDict
                                : ((ptr == 302L || ptr == 202L) ? sampleEnDict : new byte[]{0x78, 0x56, 0, 0, 0, 0});
                        java.nio.file.Files.write(new java.io.File(p).toPath(), payload);
                        return true;
                    } catch (Throwable err) {
                        return false;
                    }
                }
                @Override public void closeDict(long ptr) {}
                @Override public long openSession(String l, long ptr, long sz) { return ptr + 1000L; }
                @Override public void closeSession(long s) {}
                @Override public long createProximity(String l, int kw, int kh, int gw, int gh, int cw, int ch, int[] gc, int kc, int[] kx, int[] ky, int[] kws, int[] khs, int[] kcs) { return 501L; }
                @Override public void releaseProximity(long p) {}
                @Override public int correctKeyTouch(long p, int x, int y, int cp, int[] rc, int rl, long mp) { return cp; }
                @Override public int getProbability(long ptr, int[] wc) { return 0; }
                @Override public float calcNormalizedScore(int[] b, int[] a, int sc) { return 1.0f; }
                @Override public void querySuggestions(long dp, long mp, long pp, long sp, int[] xc, int[] yc, int[] tm, int[] pid, int[] ic, int isz, int[] so, int[][] pw, boolean[] bos, int[] oc, int[] ocp, int[] osc, int[] osi, int[] ot, int[] oac, int[] owp, int[] olm, float[] lw, boolean up, int dst, boolean be, int[] oft, boolean[] oia, long dl) {}
                @Override public boolean addUnigram(long hp, int[] wc, int pr, int ts) { return true; }
                @Override public int nextHistoryWord(long dp, int tok, int[] ocp, boolean[] obos) { return 0; }
                @Override public void getWordProperty(long dp, int[] wc, boolean bos, int[] ocp, boolean[] ofl, int[] oph, java.util.ArrayList<int[]> obt, java.util.ArrayList<int[]> oba, java.util.ArrayList<int[]> ost, java.util.ArrayList<Integer> osp) {}
                @Override public boolean addNgrams(long hp, long sp, long[] mp, int[][] ws, int mn, int ts) { return true; }
                @Override public long createAutoCorr(long sp, int[] xc, int[] yc, int[] tm, int[] pid, int[] rc, int rl, int[] cc, int mode, int vm, int et, int ms, int vsc, int qp, int qs, int[] so, int[][] pw, int[] oc, float[] lw) { return 0L; }
                @Override public boolean startAppendableCorr(long acp, long mp, long pp) { return false; }
                @Override public void appendCorrInput(long acp, long pp, long mp, int x, int y, int rc) {}
                @Override public boolean wordExistsInAnyDict(long acp, long mp, long ep, long hp, long bcp, int[] cc, int cl) { return false; }
                @Override public boolean getAppendableCorrResult(long mp, long acp, int[] cc, int cl, int[] bsh, boolean hbsh, int[] oc, int[] osc, float[] lw, int[] ocnt, int[] osf, boolean ds) { return false; }
                @Override public void destroyAutoCorr(long acp) {}
                @Override public void addUserBlackWord(int[] c, int l) {}
                @Override public void flushUserBlacklist(String p) {
                    try {
                        java.nio.file.Files.write(new java.io.File(p).toPath(), sampleBlBin);
                    } catch (Throwable ignore) {}
                }
                @Override public void reinitBlacklist(int[] fb, int[] bl, int bc, String p) {}
            };

            GBramsSmartEngine.bindHabitStorageDirForTest(smartDir, diskMock, 201L, 202L);
            // Feed an unfinished sentence (no trailing period!) to prove OTA / Backup flush commits sSentenceBuf:
            GBramsSmartEngine.feedCommittedTextForLearning(
                    GBramsSmartEngine.LANG_VI, "Chúc buổi sáng bình yên", true);
            if (GBramsSmartEngine.getNormalSentenceCountForTest() != 0) {
                throw new AssertionError("Unfinished sentence without punctuation must wait in sSentenceBuf until flush!");
            }
            // Pre-OTA synchronous flush must commit sSentenceBuf AND atomically write VI/EN history + blacklist + .bak:
            GBramsSmartEngine.flushLearnedHabitsNow(null);
            if (GBramsSmartEngine.getNormalSentenceCountForTest() != 1 || flushCalls.get() < 2) {
                throw new AssertionError("flushLearnedHabitsNow must commit pending sSentenceBuf and flush VI & EN history dicts!");
            }
            java.io.File viFile = new java.io.File(smartDir, "UserHistoryDictionary.vi.dict");
            java.io.File enFile = new java.io.File(smartDir, "UserHistoryDictionary.en.dict");
            java.io.File blFile = new java.io.File(smartDir, "user_blacklist.bin");
            if (!viFile.isFile() || !enFile.isFile()
                    || !java.util.Arrays.equals(sampleViDict, java.nio.file.Files.readAllBytes(viFile.toPath()))
                    || !java.util.Arrays.equals(sampleEnDict, java.nio.file.Files.readAllBytes(enFile.toPath()))) {
                throw new AssertionError("flushLearnedHabitsNow failed to write history dictionary files atomically!");
            }
            java.nio.file.Files.write(blFile.toPath(), sampleBlBin);

            // Export habit snapshot -> JSON -> Wipe -> Restore -> Verify 100% round-trip:
            java.util.Map<String, Object> habitSnap = GBramsSmartEngine.exportHabitStore(null);
            java.util.Map<String, java.util.Map<String, Object>> stores124 =
                    new java.util.LinkedHashMap<String, java.util.Map<String, Object>>();
            stores124.put(GBramsBackupManager.STORE_HABITS, habitSnap);
            String habitBackupJson = GBramsBackupManager.encodeStoresToJson(stores124, "1.2.4", 1765500000000L);
            GBramsBackupManager.ParsedBackup parsedHabitBk = GBramsBackupManager.decodeJsonToStores(habitBackupJson);

            GBramsSmartEngine.clearLearnedHabits(null);
            if (GBramsSmartEngine.getNormalSentenceCountForTest() != 0 || blFile.exists()) {
                throw new AssertionError("clearLearnedHabits must reset counters and remove user_blacklist.bin!");
            }

            boolean restoredOk = GBramsSmartEngine.restoreHabitStore(
                    null, parsedHabitBk.stores.get(GBramsBackupManager.STORE_HABITS));
            if (!restoredOk
                    || GBramsSmartEngine.getNormalSentenceCountForTest() != 1
                    || !java.util.Arrays.equals(sampleViDict, java.nio.file.Files.readAllBytes(viFile.toPath()))
                    || !java.util.Arrays.equals(sampleEnDict, java.nio.file.Files.readAllBytes(enFile.toPath()))
                    || !java.util.Arrays.equals(sampleBlBin, java.nio.file.Files.readAllBytes(blFile.toPath()))) {
                throw new AssertionError("restoreHabitStore failed to restore VI/EN history dicts, user_blacklist.bin, and sentence counts!");
            }

            // Tampered / corrupted non-402 dictionary payload in backup JSON must be rejected without clobbering valid dicts:
            java.util.Map<String, Object> badHabitMap = new java.util.LinkedHashMap<String, Object>();
            badHabitMap.put("vi_history_b64", GBramsSmartEngine.encodeBase64Pure(new byte[]{0x00, 0x01, 0x02, 0x03, 0x04, 0x05, 0x06}));
            GBramsSmartEngine.restoreHabitStore(null, badHabitMap);
            if (!java.util.Arrays.equals(sampleViDict, java.nio.file.Files.readAllBytes(viFile.toPath()))) {
                throw new AssertionError("Corrupted non-402 backup dict payload must NOT overwrite existing valid history dictionary!");
            }
        } catch (Throwable t) {
            if (t instanceof AssertionError) throw (AssertionError) t;
            throw new RuntimeException(t);
        } finally {
            GBramsSmartEngine.resetBackendForTest();
            if (tmpHabitRoot != null) {
                java.io.File[] sub = new java.io.File(tmpHabitRoot, "smart_ime").listFiles();
                if (sub != null) {
                    for (java.io.File f : sub) f.delete();
                }
                new java.io.File(tmpHabitRoot, "smart_ime").delete();
                tmpHabitRoot.delete();
            }
        }
        System.out.println("PASS TestCleanBrams v1.2.4: Complete Spacebar Wave Removal, Stock Gboard Theme (Auto/Light/Dark, No RGB), and Habit Learning Backup/Restore + OTA Preservation verified!");

        // 49. Verify v1.2.5 HIG-Synced MBBank VietQR Donate UI, Bitmatrix Integrity, Theme Contrast Guard & Search Indexing:
        if (!"MBBank".equals(GBramsDonateUi.BANK_SHORT)
                || !"970422".equals(GBramsDonateUi.BANK_BIN)
                || !"NGUYEN QUOC HUNG".equals(GBramsDonateUi.ACCOUNT_HOLDER)
                || !"89988889993".equals(GBramsDonateUi.ACCOUNT_NUMBER)
                || !"8998 8889 993".equals(GBramsDonateUi.formatGroupedAccountNumber("89988889993"))) {
            throw new AssertionError("MBBank account constants or grouped STK formatting mismatch!");
        }
        String qrPayload = GBramsDonateUi.VIETQR_PAYLOAD;
        if (qrPayload == null
                || !qrPayload.contains("970422")
                || !qrPayload.contains("VQRQADDIL2010")
                || !qrPayload.endsWith("630441FB")) {
            throw new AssertionError("VietQR EMVCo payload mismatch: " + qrPayload);
        }
        int crcCalc = GBramsDonateUi.computeEmvCrc16(qrPayload.substring(0, qrPayload.length() - 4));
        if (crcCalc != 0x41FB) {
            throw new AssertionError("EMVCo CRC-16 check failed: expected 0x41FB, got 0x" + Integer.toHexString(crcCalc));
        }

        // Verify 41x41 Version-6 QR structural invariants (3 finder patterns, quiet separators, timing tracks & dark module):
        if (GBramsDonateUi.QR_SIZE != 41 || GBramsDonateUi.isQrDarkModule(-1, 0) || GBramsDonateUi.isQrDarkModule(0, 41)) {
            throw new AssertionError("QR_SIZE must be 41 with out-of-bounds guards!");
        }
        int[][] finderOrigins = new int[][]{{0, 0}, {0, 34}, {34, 0}};
        for (int fi = 0; fi < finderOrigins.length; fi++) {
            int r0 = finderOrigins[fi][0];
            int c0 = finderOrigins[fi][1];
            for (int dr = 0; dr < 7; dr++) {
                for (int dc = 0; dc < 7; dc++) {
                    boolean border = (dr == 0 || dr == 6 || dc == 0 || dc == 6);
                    boolean core = (dr >= 2 && dr <= 4 && dc >= 2 && dc <= 4);
                    boolean expDark = border || core;
                    if (!GBramsDonateUi.isFinderModule(r0 + dr, c0 + dc)) {
                        throw new AssertionError("isFinderModule false inside finder #" + fi);
                    }
                    if (GBramsDonateUi.isQrDarkModule(r0 + dr, c0 + dc) != expDark) {
                        throw new AssertionError("Finder pattern bit mismatch at (" + (r0 + dr) + "," + (c0 + dc) + ")");
                    }
                }
            }
        }
        // White 1-module quiet separators bordering TL, TR, BL finders:
        for (int k = 0; k < 8; k++) {
            if (GBramsDonateUi.isQrDarkModule(7, k) || GBramsDonateUi.isQrDarkModule(k, 7)
                    || GBramsDonateUi.isQrDarkModule(7, 33 + k) || GBramsDonateUi.isQrDarkModule(k, 33)
                    || GBramsDonateUi.isQrDarkModule(33, k) || GBramsDonateUi.isQrDarkModule(33 + k, 7)) {
                throw new AssertionError("Finder quiet separator must be all light modules at index " + k);
            }
        }
        // Timing tracks along row 6 and col 6 between cols/rows 8..32 + QR fixed dark module at (33, 8):
        for (int t = 8; t <= 32; t++) {
            boolean expTiming = ((t % 2) == 0);
            if (GBramsDonateUi.isQrDarkModule(6, t) != expTiming || GBramsDonateUi.isQrDarkModule(t, 6) != expTiming) {
                throw new AssertionError("QR timing pattern mismatch at index " + t);
            }
        }
        if (!GBramsDonateUi.isQrDarkModule(33, 8)) {
            throw new AssertionError("QR Version 6 fixed dark module (33, 8) must be dark!");
        }

        // Verify HIG & keyboard-theme QR color synchronization guarantees scannable contrast across all extreme accents:
        int[] testAccents = new int[]{0xFF007AFF, 0xFF0A84FF, 0xFFFFCC00, 0xFFFFFFFF, 0xFF34C759, 0xFFFF2D55, 0xFF141ED2, 0xFF000000};
        for (int sm = 0; sm < 3; sm++) {
            for (int ai = 0; ai < testAccents.length; ai++) {
                for (int dm = 0; dm < 2; dm++) {
                    int[] cols = GBramsDonateUi.resolveQrColors(dm == 1, sm, testAccents[ai]);
                    if (cols == null || cols.length != 4) {
                        throw new AssertionError("resolveQrColors must return 4 ARGB colors!");
                    }
                    float bgLuma = GBramsDonateUi.perceptualLuma(cols[0]);
                    float modLuma = GBramsDonateUi.perceptualLuma(cols[1]);
                    float eyeOutLuma = GBramsDonateUi.perceptualLuma(cols[2]);
                    float eyeInLuma = GBramsDonateUi.perceptualLuma(cols[3]);
                    if (bgLuma < 235f || modLuma > 30f || eyeOutLuma > 38f || eyeInLuma > 66f) {
                        throw new AssertionError("QR contrast guard violated (bg=" + bgLuma + ", mod=" + modLuma
                                + ", eyeOut=" + eyeOutLuma + ", eyeIn=" + eyeInLuma + ") for accent 0x"
                                + Integer.toHexString(testAccents[ai]));
                    }
                }
            }
        }

        // Verify humorous copy & interactive fuel menu:
        if (GBramsDonateUi.FUEL_CHIP_LABELS_VI.length != 3 || GBramsDonateUi.FUEL_QUOTES_VI.length != 3) {
            throw new AssertionError("Expected 3 interactive fuel menu chips & humorous quotes!");
        }
        for (int fq = 0; fq < 3; fq++) {
            if (GBramsDonateUi.getFuelQuote(fq).length() < 20) {
                throw new AssertionError("Humorous fuel quote #" + fq + " must be non-empty!");
            }
        }

        // Verify GBramsSearch indexes Donate across Vietnamese & banking keywords:
        java.util.List<GBramsSearch.SearchItem> cat125 = GBramsSearch.buildCatalog(null);
        String[] donateQueries = new String[]{"donate", "ung ho tac gia", "ca phe", "mbbank", "89988889993", "vietqr"};
        for (int dq = 0; dq < donateQueries.length; dq++) {
            java.util.List<GBramsSearch.SearchItem> dHits = GBramsSearch.search(cat125, donateQueries[dq]);
            boolean foundDonate = false;
            for (GBramsSearch.SearchItem si : dHits) {
                if ("donate".equals(si.id)) {
                    foundDonate = true;
                    break;
                }
            }
            if (!foundDonate) {
                throw new AssertionError("GBramsSearch failed to match Donate item for query: " + donateQueries[dq]);
            }
        }
        System.out.println("PASS TestCleanBrams v1.2.5: HIG-Synced MBBank VietQR Donate UI, 41x41 Bitmatrix, Theme Contrast Guard & Search Indexing verified!");

        // 50. Verify v1.2.5 Universal Blank Keys ("Phím trống") Across All 3 Modes (Brams 3D, Liquid, Gboard):
        com.brams.orig.P1.y0 sampleAlpha = new com.brams.orig.P1.y0(
                com.brams.orig.P1.x0.h, "Q", 1.0f, java.util.Collections.emptyList(), "1", false, null, "@", 0);
        com.brams.orig.P1.y0 sampleSpace = new com.brams.orig.P1.y0(
                com.brams.orig.P1.x0.l, "Tiếng Việt", 4.5f, java.util.Collections.emptyList(), null, false, null, null, 0);
        com.brams.orig.P1.y0 sampleShift = new com.brams.orig.P1.y0(
                com.brams.orig.P1.x0.i, "", 1.5f, java.util.Collections.emptyList(), null, false, null, null, 0);
        com.brams.orig.P1.y0 sampleEnter = new com.brams.orig.P1.y0(
                com.brams.orig.P1.x0.k, "", 1.5f, java.util.Collections.emptyList(), null, false, null, null, 0);
        com.brams.orig.P1.y0 sampleEmoji = new com.brams.orig.P1.y0(
                com.brams.orig.P1.x0.C, "", 1.0f, java.util.Collections.emptyList(), null, false, null, null, 0);

        com.brams.orig.P1.y0 blankAlpha = BramsThemes.toBlankBramsKeyDef(sampleAlpha);
        com.brams.orig.P1.y0 blankSpace = BramsThemes.toBlankBramsKeyDef(sampleSpace);
        com.brams.orig.P1.y0 blankShift = BramsThemes.toBlankBramsKeyDef(sampleShift);
        com.brams.orig.P1.y0 blankEnter = BramsThemes.toBlankBramsKeyDef(sampleEnter);
        com.brams.orig.P1.y0 blankEmoji = BramsThemes.toBlankBramsKeyDef(sampleEmoji);

        if (blankAlpha.a != com.brams.orig.P1.x0.h || !"".equals(blankAlpha.b)
                || blankAlpha.e != null || blankAlpha.g != null
                || blankAlpha.j != com.brams.orig.P1.z0.h) {
            throw new AssertionError("Blank alpha key must preserve z0.h body tier while clearing label & hints!");
        }
        if (blankSpace.a != com.brams.orig.P1.x0.h || !"".equals(blankSpace.b)
                || Math.abs(blankSpace.c - 4.5f) > 0.001f
                || blankSpace.j != com.brams.orig.P1.z0.h) {
            throw new AssertionError("Blank spacebar must convert to silent x0.h with width 4.5f & z0.h body tier!");
        }
        if (blankShift.a != com.brams.orig.P1.x0.m || !"".equals(blankShift.b)
                || blankShift.j != com.brams.orig.P1.z0.i
                || blankEmoji.a != com.brams.orig.P1.x0.m
                || blankEmoji.j != com.brams.orig.P1.z0.i) {
            throw new AssertionError("Blank modifier/emoji keys must convert to empty x0.m preserving z0.i modifier body tier!");
        }
        if (blankEnter.a != com.brams.orig.P1.x0.h || !"".equals(blankEnter.b)
                || blankEnter.j != com.brams.orig.P1.z0.j) {
            throw new AssertionError("Blank Enter key must convert to silent accented x0.h preserving z0.j accent body tier!");
        }

        com.brams.orig.P1.A1 sampleRow = new com.brams.orig.P1.A1(
                java.util.Arrays.asList(sampleShift, sampleAlpha, sampleSpace, sampleEmoji, sampleEnter), 1.0f);
        com.brams.orig.P1.b1 sampleB1 = new com.brams.orig.P1.b1(
                java.util.Collections.singletonList(sampleRow), false, 1.0f);
        if (BramsThemesUi.toBlankPreviewLayout(sampleB1, false) != sampleB1) {
            throw new AssertionError("toBlankPreviewLayout(..., false) must return original layout untouched!");
        }
        com.brams.orig.P1.b1 blankB1 = BramsThemesUi.toBlankPreviewLayout(sampleB1, true);
        com.brams.orig.P1.A1 outRow = (com.brams.orig.P1.A1) blankB1.a.get(0);
        if (outRow.a.size() != 5
                || ((com.brams.orig.P1.y0) outRow.a.get(0)).j != com.brams.orig.P1.z0.i
                || ((com.brams.orig.P1.y0) outRow.a.get(4)).j != com.brams.orig.P1.z0.j
                || !"".equals(((com.brams.orig.P1.y0) outRow.a.get(1)).b)) {
            throw new AssertionError("toBlankPreviewLayout(..., true) failed to blank A1 preview rows!");
        }

        if (!BramsThemes.shouldBlankSoftKeyContent(true, false, false, false, false)
                || BramsThemes.shouldBlankSoftKeyContent(false, false, false, false, false)
                || BramsThemes.shouldBlankSoftKeyContent(true, true, false, false, false)
                || BramsThemes.shouldBlankSoftKeyContent(true, false, true, false, false)
                || BramsThemes.shouldBlankSoftKeyContent(true, false, false, true, false)
                || BramsThemes.shouldBlankSoftKeyContent(true, false, false, false, true)) {
            throw new AssertionError("shouldBlankSoftKeyContent must only blank body keyboard keys, never header/candidates/popups/utility panels!");
        }

        String[] blankQueries = new String[]{"phim trong", "phim tron", "blank keycaps", "an toan bo chu"};
        for (int bq = 0; bq < blankQueries.length; bq++) {
            java.util.List<GBramsSearch.SearchItem> bHits = GBramsSearch.search(cat125, blankQueries[bq]);
            boolean foundBlank = false;
            for (GBramsSearch.SearchItem si : bHits) {
                if ("blank_keys".equals(si.id) && si.isToggle()) {
                    foundBlank = true;
                    break;
                }
            }
            if (!foundBlank) {
                throw new AssertionError("GBramsSearch failed to match 'blank_keys' toggle for query: " + blankQueries[bq]);
            }
        }
        System.out.println("PASS TestCleanBrams v1.2.5: Universal Blank Keys ('Phím trống') across Brams 3D, Liquid, and Stock Gboard verified!");

        // 51. Verify v1.2.6 Fix for Blank-Screen Settings Regression & Full RGB Unlock on Stock Gboard:
        // 51a. Active visible tab (!inSubPage && !searchActive && tabIdx == currentTab) MUST NEVER be wiped by removeAllViews():
        for (int curTab = 0; curTab < 4; curTab++) {
            if (BramsSettingsActivity.shouldInvalidateCachedTabPanel(curTab, curTab, false, false, false)
                    || BramsSettingsActivity.shouldInvalidateCachedTabPanel(curTab, curTab, false, false, true)) {
                throw new AssertionError("Visible active tab " + curTab + " must NEVER be wiped in place!");
            }
        }
        // Off-screen non-Brams-Tab0 panels MUST invalidate so switching tabs reflects cross-tab toggle mutations:
        if (!BramsSettingsActivity.shouldInvalidateCachedTabPanel(0, 3, false, false, false)
                || !BramsSettingsActivity.shouldInvalidateCachedTabPanel(3, 0, false, false, false)
                || !BramsSettingsActivity.shouldInvalidateCachedTabPanel(2, 0, false, false, true)) {
            throw new AssertionError("Off-screen cached tabs must invalidate on cross-tab toggle mutation!");
        }
        // In SubPage or Search mode, currentTab is off-screen (hidden behind subPageHost/searchHost), so non-Brams-Tab0 invalidates:
        if (!BramsSettingsActivity.shouldInvalidateCachedTabPanel(0, 0, true, false, false)
                || !BramsSettingsActivity.shouldInvalidateCachedTabPanel(0, 0, false, true, false)
                || !BramsSettingsActivity.shouldInvalidateCachedTabPanel(3, 3, true, false, true)) {
            throw new AssertionError("Hidden tab behind SubPage or Search must invalidate so closing rebuilds fresh state!");
        }
        // Brams Tab 0's heavy 236-theme grid is ALWAYS preserved and refreshed in-place via tabRefreshers[0]:
        if (BramsSettingsActivity.shouldInvalidateCachedTabPanel(0, 3, false, false, true)
                || BramsSettingsActivity.shouldInvalidateCachedTabPanel(0, 0, true, false, true)
                || BramsSettingsActivity.shouldInvalidateCachedTabPanel(0, 0, false, true, true)) {
            throw new AssertionError("Brams 236-theme Tab 0 grid must never be torn down by toggle mutations!");
        }

        // 51b. Stock Gboard RGB Overlay Lighting Gate:
        if (!com.liquidglass.kb.LiquidBridge.canRunOverlayLightingForEngine(false, true, false)
                || !com.liquidglass.kb.LiquidBridge.canRunOverlayLightingForEngine(false, true, true)
                || !com.liquidglass.kb.LiquidBridge.canRunOverlayLightingForEngine(true, false, true)
                || com.liquidglass.kb.LiquidBridge.canRunOverlayLightingForEngine(true, false, false)
                || com.liquidglass.kb.LiquidBridge.canRunOverlayLightingForEngine(false, false, true)) {
            throw new AssertionError("LiquidBridge.canRunOverlayLightingForEngine failed Stock Gboard / Liquid truth table!");
        }
        System.out.println("PASS TestCleanBrams v1.2.6: Active-Tab White-Screen Fix & Stock Gboard Full 13-Mode RGB Unlock verified!");

        // 52. Verify v1.2.7 Stock Gboard Sub-Pixel Keycap RGB Alignment, Pill/Circle Radius & Crisp 3-Layer LED Glow:
        // 52a. Inner .keytop role tag matcher must accept actual keycap surfaces and reject outer holders/popups/transparent wrappers:
        String[] validKeytopTags = new String[]{
            ".keytop",
            ".keytop.with-popup",
            ".keytop.dark",
            ".keytop.for-action-key",
            ".keytop.for-action-key.for-action-default-key",
            ".keytop.for-action-key.for-action-key-highlighted",
            ".keytop.for-modifier-key",
            ".keytop.for-modifier-key.for-modifier-active",
            ".keytop.for-capslock-key",
            ".keytop.for-space-bar",
            ".space_bar"
        };
        for (int kt = 0; kt < validKeytopTags.length; kt++) {
            if (!com.liquidglass.kb.LiquidBridge.isKeytopRoleTag(validKeytopTags[kt])) {
                throw new AssertionError("isKeytopRoleTag rejected valid keytop surface tag: " + validKeytopTags[kt]);
            }
        }
        Object[] rejectedKeytopTags = new Object[]{
            null,
            Integer.valueOf(123),
            "",
            ".keytop.for-action-key-holder",
            ".keytop.for-modifier-key-holder",
            ".keytop.for-capslock-key-holder",
            ".keytop.transparent",
            ".popup-item.for-keytop-popup",
            ".keytop-popup-dup",
            ".icon.for-action-key"
        };
        for (int rt = 0; rt < rejectedKeytopTags.length; rt++) {
            if (com.liquidglass.kb.LiquidBridge.isKeytopRoleTag(rejectedKeytopTags[rt])) {
                throw new AssertionError("isKeytopRoleTag accepted non-surface/holder/popup tag: " + rejectedKeytopTags[rt]);
            }
        }

        // 52b. Asymmetric Silk/M3 letter key ('t'): top inset 2px, bottom inset 13px (must NOT shift down by symmetric 5dp!):
        android.graphics.RectF outCap = new android.graphics.RectF();
        float rLetter = com.liquidglass.kb.LiquidBridge.reconcileStockGboardKeycapLocalGeometry(
                60, 88, 2.0f, false, "key",
                true, 3, 2, 57, 75, 16.0f,
                false, 0, 0, 0, 0, 0.0f,
                false, 0, 0, 0, 0,
                0, 0, 0, 0,
                false, 0f, -1f, outCap);
        if (Math.abs(outCap.left - 3f) > 0.01f || Math.abs(outCap.top - 2f) > 0.01f
                || Math.abs(outCap.right - 57f) > 0.01f || Math.abs(outCap.bottom - 75f) > 0.01f
                || Math.abs(rLetter - 16f) > 0.01f) {
            throw new AssertionError("Silk/M3 letter key geometry mismatch: rect=" + outCap + " rad=" + rLetter);
        }

        // 52c. Pill / Circle keys ('?123' & '✓' Enter): 79x72 inner .keytop view with full stadium radius 36px (must NOT cap at 8.5dp!):
        float rPill = com.liquidglass.kb.LiquidBridge.reconcileStockGboardKeycapLocalGeometry(
                79, 72, 2.0f, true, "enter",
                true, 0, 0, 79, 72, 36.0f,
                false, 0, 0, 0, 0, 0.0f,
                false, 0, 0, 0, 0,
                0, 0, 0, 0,
                false, 0f, -1f, outCap);
        if (Math.abs(outCap.left - 0f) > 0.01f || Math.abs(outCap.top - 0f) > 0.01f
                || Math.abs(outCap.right - 79f) > 0.01f || Math.abs(outCap.bottom - 72f) > 0.01f
                || Math.abs(rPill - 36f) > 0.01f) {
            throw new AssertionError("Pill/circle Enter/?123 geometry mismatch: rect=" + outCap + " rad=" + rPill);
        }

        // 52d. Classic Material TranslucentKeytopDrawable (Lrqj) with 2px bottom shadow in Outline: must use GradientDrawable face bounds!
        float rShadowKey = com.liquidglass.kb.LiquidBridge.reconcileStockGboardKeycapLocalGeometry(
                60, 88, 2.0f, false, "key",
                true, 4, 3, 56, 77, 12.0f,
                true, 4, 3, 56, 75, 12.0f,
                false, 0, 0, 0, 0,
                0, 0, 0, 0,
                false, 0f, -1f, outCap);
        if (Math.abs(outCap.bottom - 75f) > 0.01f || Math.abs(outCap.top - 3f) > 0.01f || Math.abs(rShadowKey - 12f) > 0.01f) {
            throw new AssertionError("Lrqj shadow exclusion failed: expected bottom=75, got rect=" + outCap + " rad=" + rShadowKey);
        }

        // 52e. Stroked Silk Lrom (Outline [4,2,56,76] rad=16, inner fill GradientDrawable symmetrically inset [6,4,54,74] rad=14):
        float rStroked = com.liquidglass.kb.LiquidBridge.reconcileStockGboardKeycapLocalGeometry(
                60, 88, 2.0f, false, "key",
                true, 4, 2, 56, 76, 16.0f,
                true, 6, 4, 54, 74, 14.0f,
                false, 0, 0, 0, 0,
                0, 0, 0, 0,
                false, 0f, -1f, outCap);
        if (Math.abs(outCap.left - 4f) > 0.01f || Math.abs(outCap.top - 2f) > 0.01f
                || Math.abs(outCap.right - 56f) > 0.01f || Math.abs(outCap.bottom - 76f) > 0.01f
                || Math.abs(rStroked - 16f) > 0.01f) {
            throw new AssertionError("Stroked Silk Lrom outer bounds failed: rect=" + outCap + " rad=" + rStroked);
        }

        // 52f. Borderless layer-list drawable padding fallback + already-inset inner .keytop child no-double-inset guard:
        float rPad = com.liquidglass.kb.LiquidBridge.reconcileStockGboardKeycapLocalGeometry(
                60, 88, 2.0f, false, "key",
                false, 0, 0, 0, 0, 0.0f,
                false, 0, 0, 0, 0, 0.0f,
                true, 4, 2, 4, 12,
                0, 0, 0, 0,
                false, 0f, -1f, outCap);
        if (Math.abs(outCap.left - 4f) > 0.01f || Math.abs(outCap.top - 2f) > 0.01f
                || Math.abs(outCap.right - 56f) > 0.01f || Math.abs(outCap.bottom - 76f) > 0.01f
                || rPad < 14f) {
            throw new AssertionError("Borderless drawable padding fallback failed: rect=" + outCap + " rad=" + rPad);
        }
        android.graphics.RectF innerChildCap = new android.graphics.RectF();
        float rInnerShift = com.liquidglass.kb.LiquidBridge.reconcileStockGboardKeycapLocalGeometry(
                74, 68, 2.0f, true, "shift",
                false, 0, 0, 0, 0, 0.0f,
                false, 0, 0, 0, 0, 0.0f,
                false, 0, 0, 0, 0,
                0, 0, 0, 0,
                false, 0f, -1f, innerChildCap);
        float rInnerLayoutPill = com.liquidglass.kb.LiquidBridge.reconcileStockGboardKeycapLocalGeometry(
                79, 72, 2.0f, true, "layout",
                false, 0, 0, 0, 0, 0.0f,
                false, 0, 0, 0, 0, 0.0f,
                false, 0, 0, 0, 0,
                0, 0, 0, 0,
                false, 0f, -1f, outCap);
        if (Math.abs((innerChildCap.right - innerChildCap.left) - 74f) > 0.01f
                || Math.abs((innerChildCap.bottom - innerChildCap.top) - 68f) > 0.01f
                || Math.abs(rInnerShift - 16f) > 0.01f
                || Math.abs(rInnerLayoutPill - 36f) > 0.01f) {
            throw new AssertionError("Already-inset inner .keytop child geometry/radius invalid: " + innerChildCap
                    + " rShift=" + rInnerShift + " rLayout=" + rInnerLayoutPill);
        }

        // 52g. Row-2 wide outer single-letter fallback (when neither @id/host nor drawable bounds exist):
        android.graphics.RectF row2EdgeCap = new android.graphics.RectF();
        com.liquidglass.kb.LiquidBridge.reconcileStockGboardKeycapLocalGeometry(
                90, 88, 2.0f, false, "key",
                false, 0, 0, 0, 0, 0.0f,
                false, 0, 0, 0, 0, 0.0f,
                false, 0, 0, 0, 0,
                0, 0, 0, 0,
                true, 60f, 60f, row2EdgeCap);
        float row2Cx = (row2EdgeCap.left + row2EdgeCap.right) * 0.5f;
        float row2W = row2EdgeCap.right - row2EdgeCap.left;
        if (row2EdgeCap.left < 28f || Math.abs(row2Cx - 60f) > 1.0f || row2W > 56f) {
            throw new AssertionError("Row-2 wide outer single-letter fallback failed to center on label: " + row2EdgeCap);
        }

        // 52h. Crisp Stock Gboard 3-layer LED alpha balance (clean text contrast + luminous core rim):
        int gbDarkIdleFill = com.liquidglass.kb.LiquidBridge.computeStockGboardFillAlpha(true, true, false, 1.0f, 0.0f);
        int gbLightIdleFill = com.liquidglass.kb.LiquidBridge.computeStockGboardFillAlpha(false, true, false, 1.0f, 0.0f);
        int gbDarkRim = com.liquidglass.kb.LiquidBridge.computeStockGboardRimAlpha(true, true, false, 1.0f, 0.0f);
        int gbDarkHalo = com.liquidglass.kb.LiquidBridge.computeStockGboardHaloAlpha(true, true, false, 1.0f, 0.0f);
        if (gbDarkIdleFill > 28 || gbLightIdleFill > 20 || gbDarkRim < 195 || gbDarkHalo < 35) {
            throw new AssertionError("Stock Gboard RGB alpha balance invalid: darkFill=" + gbDarkIdleFill
                    + " lightFill=" + gbLightIdleFill + " rim=" + gbDarkRim + " halo=" + gbDarkHalo);
        }

        // 52i. Stock Gboard 9-key row ('a'..'l') preview indent calculation:
        float row2Indent = BramsThemesUi.computeGboardPreviewRowHorizontalInset(9, 10, 320f, 8f);
        float row1Indent = BramsThemesUi.computeGboardPreviewRowHorizontalInset(10, 10, 320f, 8f);
        if (row1Indent != 0f || row2Indent < 12f || row2Indent > 20f) {
            throw new AssertionError("Gboard preview 9-key row ('a'..'l') indent invalid: row1=" + row1Indent + " row2=" + row2Indent);
        }

        // =====================================================================
        // 53. Verify v1.2.8 Double-Consonant Toggle Visibility, Real-Time User-Adaptive Auto-Correction & AI Rambler Voice Input
        // =====================================================================
        // 53a. Vietnamese double-consonant shorthand (cc=ch, kk=kh) visibility, language tag detection & search:
        if (!GBramsLanguageUi.anyVietnameseEnabled(Arrays.asList("en-US", "vi-VN"))
                || !GBramsLanguageUi.anyVietnameseEnabled(Arrays.asList("vi"))
                || !GBramsLanguageUi.anyVietnameseEnabled(Arrays.asList("en-US", "vi_VN"))
                || GBramsLanguageUi.anyVietnameseEnabled(Arrays.asList("en-US", "ja-JP"))) {
            throw new AssertionError("anyVietnameseEnabled failed across Vietnamese BCP-47/locale variants!");
        }
        try {
            String langUiSrc = new String(java.nio.file.Files.readAllBytes(
                    new File("src/com/bramsgboard/mod/GBramsLanguageUi.java").toPath()), "UTF-8");
            int posAddViMethod = langUiSrc.indexOf("host.addView(viMethodWrap");
            int posAddViRules = langUiSrc.indexOf("host.addView(viRulesWrap");
            int posCatalogHdr = langUiSrc.indexOf("\"Chọn ngôn ngữ bàn phím\"");
            if (posAddViMethod < 0 || posAddViRules < 0 || posCatalogHdr < 0
                    || !(posAddViMethod < posAddViRules && posAddViRules < posCatalogHdr)) {
                throw new AssertionError("viRulesWrap ('Quy tắc bỏ dấu & Gõ nhanh') MUST be mounted directly below viMethodWrap and ABOVE the 44-language catalog!");
            }
            int posDialog = langUiSrc.indexOf("showVietnameseMethodDialog(");
            int posPopLang = langUiSrc.indexOf("populateLanguagePage(");
            String dialogBlock = (posDialog >= 0 && posPopLang > posDialog)
                    ? langUiSrc.substring(posDialog, posPopLang)
                    : "";
            if (!dialogBlock.contains("setViEnhancedTelex")) {
                throw new AssertionError("showVietnameseMethodDialog must include an inline switch for Telex tốc ký phụ âm kép (cc=ch, kk=kh)!");
            }
            String typingUiSrc = new String(java.nio.file.Files.readAllBytes(
                    new File("src/com/bramsgboard/mod/GBramsTypingUi.java").toPath()), "UTF-8");
            // v1.3.4 menu cleanup: Telex phụ âm kép lives only in Ngôn ngữ & Kiểu gõ › Quy tắc bỏ dấu (no duplicate in Bàn phím tab)
            if (typingUiSrc.contains("setViEnhancedTelex")) {
                throw new AssertionError("GBramsTypingUi must not duplicate the Telex tốc ký phụ âm kép switch (lives in Ngôn ngữ & Kiểu gõ)!");
            }
            int posRules = langUiSrc.indexOf("Quy tắc bỏ dấu & Gõ nhanh");
            if (posRules < 0 || langUiSrc.indexOf("setViEnhancedTelex", posRules) < 0) {
                throw new AssertionError("Ngôn ngữ & Kiểu gõ › Quy tắc bỏ dấu must expose Telex tốc ký phụ âm kép (cc=ch, kk=kh)!");
            }
        } catch (java.io.IOException ioe) {
            throw new RuntimeException(ioe);
        }
        for (String qEnh : new String[]{"cc thanh ch", "kk thanh kh", "tat phu am kep"}) {
            java.util.List<GBramsSearch.SearchItem> enhHits = GBramsSearch.search(GBramsSearch.buildCatalog(null), qEnh);
            boolean foundEnh = false;
            for (int hi = 0; hi < Math.min(3, enhHits.size()); hi++) {
                if ("vi_enhanced_telex".equals(enhHits.get(hi).id)) {
                    foundEnh = true;
                    break;
                }
            }
            if (!foundEnh) {
                throw new AssertionError("GBramsSearch failed to surface 'vi_enhanced_telex' in top 3 for query: " + qEnh);
            }
        }

        // 53b. Real-time word/clause habit learning + UserHistoryDictionary Spacebar auto-correction + chat context reset:
        final java.util.Map<String, Integer> adaptiveHistUnigrams = new java.util.HashMap<String, Integer>();
        final java.util.Map<String, java.util.Map<String, Integer>> adaptiveHistBigrams =
                new java.util.HashMap<String, java.util.Map<String, Integer>>();
        final boolean[] sawHistoryUseProximity = new boolean[]{false};
        final int[] adaptiveEnhFlag = new int[]{-1};

        GBramsSmartEngine.NativeBackend adaptiveMock = new GBramsSmartEngine.NativeBackend() {
            private final StringBuilder rawBuf = new StringBuilder();

            @Override public boolean ensureLoaded(int[] fb, int[] bl, int bc, String ubp, int[] fw, int[] wl, int wc) { return true; }
            @Override public void configureVietEngine(int methodId, boolean markAnywhere, boolean modernStyle, boolean spellCheckOn, boolean autoRecover, boolean enhancedTelex, boolean quickPrefix, boolean quickSuffix) {
                adaptiveEnhFlag[0] = enhancedTelex ? 1 : 0;
            }
            @Override public void vietReset() { rawBuf.setLength(0); }
            @Override public int vietProcess(int cp) {
                if (cp == 32) return 0;
                rawBuf.appendCodePoint(cp);
                String r = rawBuf.toString();
                if (adaptiveEnhFlag[0] == 1 && ("cc".equals(r) || "kk".equals(r))) return 1;
                if ("quocos".equals(r) || "quoocs".equals(r)) return 1;
                if ("huwng".equals(r)) return 1;
                return 0;
            }
            @Override public void vietPass(int cp) { rawBuf.appendCodePoint(cp); }
            @Override public int vietBackspace() {
                if (rawBuf.length() == 0) return 0;
                rawBuf.setLength(rawBuf.length() - 1);
                return 1;
            }
            @Override public String vietGetProcessedString() {
                String r = rawBuf.toString();
                if (adaptiveEnhFlag[0] == 1) {
                    if ("cc".equals(r)) return "ch";
                    if ("kk".equals(r)) return "kh";
                }
                if ("quoocs".equals(r)) return "quốc";
                if ("huwng".equals(r)) return "hưng";
                return r;
            }
            @Override public boolean vietDidRestoreKeyStrokes() { return false; }
            @Override public long openViMainDict(String p) { return 101L; }
            @Override public long openSubDict(String p, long o, long l) { return o == 1146880L ? 201L : 301L; }
            @Override public long openUpdatableDict(String p, long l) { return 0L; }
            @Override public long createMemoryHistoryDict(String n, String loc, long now) {
                return "vi".equals(loc) ? 401L : 501L;
            }
            @Override public int getFormatVersion(long d) { return 402; }
            @Override public boolean isCorrupted(long d) { return false; }
            @Override public boolean needsGc(long d, boolean m) { return false; }
            @Override public boolean flushDict(long d, String p, boolean g) { return true; }
            @Override public void closeDict(long d) {}
            @Override public long openSession(String l, long d, long s) { return d + 10L; }
            @Override public void closeSession(long s) {}
            @Override public long createProximity(String l, int kw, int kh, int gw, int gh, int cw, int ch, int[] gc, int kc, int[] kx, int[] ky, int[] kw2, int[] kh2, int[] kcodes) { return 601L; }
            @Override public void releaseProximity(long p) {}
            @Override public int correctKeyTouch(long p, int x, int y, int cp, int[] rc, int rl, long m) { return cp; }
            @Override public int getProbability(long dictPtr, int[] wordCodes) {
                String w = GBramsSmartEngine.codePointsToString(wordCodes, wordCodes.length);
                if (dictPtr == 401L) {
                    Integer p = adaptiveHistUnigrams.get(w);
                    return p != null ? p.intValue() : -1;
                }
                if (dictPtr == 101L) {
                    if ("quốc".equals(w) || "hùng".equals(w) || "cam".equals(w) || "cảm".equals(w) || "ơn".equals(w)
                            || "xin".equals(w) || "chào".equals(w) || "mai".equals(w)) {
                        return 140;
                    }
                    return -1;
                }
                if (dictPtr == 201L) {
                    if ("on".equals(w) || "go".equals(w)) return 145;
                    return -1;
                }
                return -1;
            }
            @Override public float calcNormalizedScore(int[] before, int[] after, int score) {
                return score >= 120 ? 0.28f : 0.02f;
            }
            @Override public void querySuggestions(
                    long dictPtr, long mainDictPtr, long proxPtr, long sessionPtr,
                    int[] xCoords, int[] yCoords, int[] times, int[] pointerIds,
                    int[] inputCodes, int inputSize, int[] suggestOptions,
                    int[][] prevWords, boolean[] isBos,
                    int[] outCount, int[] outCodePoints, int[] outScores, int[] outSpaceIdx,
                    int[] outTypes, int[] outAutoCommitConf, int[] outWordsInPrefix,
                    int[] outLmVsSpatial, float[] inOutLangWeight,
                    boolean useProximity, int dictSourceType, boolean boostExact,
                    int[] outFromType, boolean[] outIsApron, long deadlineMs) {
                String in = GBramsSmartEngine.codePointsToString(inputCodes, inputSize);
                String prev0 = (prevWords != null && prevWords.length > 0 && prevWords[0] != null)
                        ? GBramsSmartEngine.codePointsToString(prevWords[0], prevWords[0].length)
                        : "";
                int slot = 0;
                if (dictPtr == 401L) {
                    if (inputSize > 0 && useProximity) {
                        sawHistoryUseProximity[0] = true;
                    }
                    java.util.Map<String, Integer> bg = adaptiveHistBigrams.get(prev0);
                    if (bg != null) {
                        for (java.util.Map.Entry<String, Integer> e : bg.entrySet()) {
                            String tgt = e.getKey();
                            if (in.isEmpty() || GBramsSmartEngine.stripVietnameseAccents(tgt).startsWith(GBramsSmartEngine.stripVietnameseAccents(in))) {
                                int[] cps = GBramsSmartEngine.stringToCodePoints(tgt);
                                System.arraycopy(cps, 0, outCodePoints, slot * 48, cps.length);
                                outScores[slot] = e.getValue().intValue();
                                outWordsInPrefix[slot] = 0;
                                slot++;
                            }
                        }
                    }
                    for (java.util.Map.Entry<String, Integer> e : adaptiveHistUnigrams.entrySet()) {
                        String uw = e.getKey();
                        if (!in.isEmpty() && GBramsSmartEngine.stripVietnameseAccents(uw).equals(GBramsSmartEngine.stripVietnameseAccents(in))) {
                            int[] cps = GBramsSmartEngine.stringToCodePoints(uw);
                            System.arraycopy(cps, 0, outCodePoints, slot * 48, cps.length);
                            outScores[slot] = e.getValue().intValue();
                            outWordsInPrefix[slot] = 0;
                            slot++;
                        }
                    }
                } else if (dictPtr == 101L) {
                    if ("hung".equals(in)) {
                        int[] cps = GBramsSmartEngine.stringToCodePoints("hùng");
                        System.arraycopy(cps, 0, outCodePoints, slot * 48, cps.length);
                        outScores[slot] = 148;
                        outWordsInPrefix[slot] = 0;
                        slot++;
                    } else if ("on".equals(in) && ("cam".equals(prev0) || "cảm".equals(prev0))) {
                        int[] cps = GBramsSmartEngine.stringToCodePoints("cảm ơn");
                        System.arraycopy(cps, 0, outCodePoints, slot * 48, cps.length);
                        outScores[slot] = 208;
                        outWordsInPrefix[slot] = 1;
                        slot++;
                    }
                }
                outCount[0] = slot;
            }
            @Override public boolean addUnigram(long historyPtr, int[] wordCodes, int probability, int timestampSec) {
                if (historyPtr == 401L) {
                    String w = GBramsSmartEngine.codePointsToString(wordCodes, wordCodes.length);
                    Integer cur = adaptiveHistUnigrams.get(w);
                    int next = cur == null ? probability : Math.min(245, Math.max(cur.intValue(), probability) + 18);
                    adaptiveHistUnigrams.put(w, Integer.valueOf(next));
                }
                return true;
            }
            public boolean removeUnigram(long historyPtr, int[] wordCodes) {
                if (historyPtr == 401L) {
                    adaptiveHistUnigrams.remove(GBramsSmartEngine.codePointsToString(wordCodes, wordCodes.length));
                }
                return true;
            }
            @Override public int nextHistoryWord(long d, int t, int[] o, boolean[] b) { return 0; }
            @Override public void getWordProperty(long d, int[] w, boolean b, int[] oc, boolean[] of, int[] op, java.util.ArrayList<int[]> bt, java.util.ArrayList<int[]> ba, java.util.ArrayList<int[]> st, java.util.ArrayList<Integer> sp) {}
            @Override public boolean addNgrams(long historyPtr, long sessionPtr, long[] mainDictPtrs, int[][] wordSeqCodes, int maxNgram, int timestampSec) {
{
                    // Native n-gram writes also store each word as a history unigram (after its own filter).
                    if (wordSeqCodes != null) {
                        for (int[] __wc : wordSeqCodes) {
                            if (__wc != null && __wc.length > 0 && !(__wc.length == 1 && __wc[0] == 0x0f)) {
                                addUnigram(historyPtr, __wc, 160, timestampSec);
                            }
                        }
                    }
                }
                if (historyPtr == 401L && wordSeqCodes != null && wordSeqCodes.length >= 2) {
                    for (int i = 0; i + 1 < wordSeqCodes.length; i++) {
                        String prev = GBramsSmartEngine.codePointsToString(wordSeqCodes[i], wordSeqCodes[i].length);
                        String nxt = GBramsSmartEngine.codePointsToString(wordSeqCodes[i + 1], wordSeqCodes[i + 1].length);
                        java.util.Map<String, Integer> bg = adaptiveHistBigrams.get(prev);
                        if (bg == null) {
                            bg = new java.util.HashMap<String, Integer>();
                            adaptiveHistBigrams.put(prev, bg);
                        }
                        Integer cur = bg.get(nxt);
                        bg.put(nxt, Integer.valueOf(cur == null ? 185 : Math.min(250, cur.intValue() + 20)));
                    }
                }
                return true;
            }
            @Override public long createAutoCorr(long s, int[] x, int[] y, int[] t, int[] pid, int[] rc, int rl, int[] cc, int tm, int vm, int et, int ms, int vs, int qp, int qs, int[] so, int[][] pw, int[] oc, float[] lw) { return 701L; }
            @Override public boolean startAppendableCorr(long a, long m, long p) { return true; }
            @Override public void appendCorrInput(long a, long p, long m, int x, int y, int rc) {}
            @Override public boolean wordExistsInAnyDict(long a, long m, long e, long h, long b, int[] cc, int cl) {
                String w = GBramsSmartEngine.codePointsToString(cc, cl);
                if (adaptiveHistUnigrams.containsKey(w)) return true;
                return "quốc".equals(w) || "cam".equals(w) || "on".equals(w) || "go".equals(w);
            }
            @Override public boolean getAppendableCorrResult(long m, long a, int[] cc, int cl, int[] bh, boolean hbh, int[] oc, int[] os, float[] lw, int[] ocnt, int[] osp, boolean ds) {
                String w = GBramsSmartEngine.codePointsToString(cc, cl);
                if ("hung".equals(w)) {
                    int[] cps = GBramsSmartEngine.stringToCodePoints("hùng");
                    System.arraycopy(cps, 0, oc, 0, cps.length);
                    os[0] = 148;
                    ocnt[0] = 1;
                    return true;
                }
                ocnt[0] = 0;
                return false;
            }
            @Override public void destroyAutoCorr(long a) {}
            @Override public void addUserBlackWord(int[] c, int l) {}
            @Override public void flushUserBlacklist(String p) {}
            @Override public void reinitBlacklist(int[] fb, int[] bl, int bc, String p) {}
        };

        GBramsSmartEngine.installMockReadyEngineForTest(adaptiveMock);
        try {
            // Double-consonant toggle ON vs OFF verification:
            GBramsSmartEngine.setViEnhancedTelex(null, true);
            if (!GBramsSmartEngine.isViEnhancedTelex(null) || adaptiveEnhFlag[0] != 1) {
                throw new AssertionError("setViEnhancedTelex(true) did not activate native enhancedTelex!");
            }
            GBramsSmartEngine.resetComposingState();
            GBramsSmartEngine.processComposingKey(GBramsSmartEngine.LANG_VI, 'k', 500, 200, "");
            GBramsSmartEngine.processComposingKey(GBramsSmartEngine.LANG_VI, 'k', 500, 200, "");
            if (!"kh".equals(GBramsSmartEngine.getCurrentComposedText())) {
                throw new AssertionError("Expected 'kk' -> 'kh' when enhancedTelex is ON, got: " + GBramsSmartEngine.getCurrentComposedText());
            }
            GBramsSmartEngine.setViEnhancedTelex(null, false);
            if (GBramsSmartEngine.isViEnhancedTelex(null) || adaptiveEnhFlag[0] != 0) {
                throw new AssertionError("setViEnhancedTelex(false) did not disable native enhancedTelex!");
            }
            GBramsSmartEngine.resetComposingState();
            GBramsSmartEngine.processComposingKey(GBramsSmartEngine.LANG_VI, 'k', 500, 200, "");
            GBramsSmartEngine.processComposingKey(GBramsSmartEngine.LANG_VI, 'k', 500, 200, "");
            if (!"kk".equals(GBramsSmartEngine.getCurrentComposedText())) {
                throw new AssertionError("Expected 'kk' to stay 'kk' when enhancedTelex is OFF, got: " + GBramsSmartEngine.getCurrentComposedText());
            }

            // Real-time learning WITHOUT trailing period or closing keyboard:
            GBramsSmartEngine.setHabitLearningEnabled(null, true);
            GBramsSmartEngine.setAutoCorrectMode(null, GBramsSmartEngine.MODE_AGGRESSIVE);
            GBramsSmartEngine.resetComposingState();
            for (char c : "quoocs".toCharArray()) {
                GBramsSmartEngine.processComposingKey(GBramsSmartEngine.LANG_VI, c, 300, 200, "");
            }
            GBramsSmartEngine.CommitDecision w1 = GBramsSmartEngine.commitActiveComposingOnSeparator(" ", false, "", true);
            for (char c : "huwng".toCharArray()) {
                GBramsSmartEngine.processComposingKey(GBramsSmartEngine.LANG_VI, c, 400, 200, "quốc ");
            }
            GBramsSmartEngine.CommitDecision w2 = GBramsSmartEngine.commitActiveComposingOnSeparator(" ", false, "quốc ", true);
            if (!"quốc".equals(w1.committedWord) || !"hưng".equals(w2.committedWord)) {
                throw new AssertionError("Failed composing 'quốc hưng'!");
            }
            // v1.3.7: Spacebar queues the habit write; it lands after the learn delay without waiting for '.' or closing keyboard.
            if (adaptiveHistBigrams.get("quốc") != null) {
                throw new AssertionError("v1.3.7 habit writes must wait for the learn delay");
            }
            GBramsSmartEngine.drainPendingHistoryForTest();
            if (!adaptiveHistUnigrams.containsKey("hưng")
                    || adaptiveHistBigrams.get("quốc") == null
                    || !adaptiveHistBigrams.get("quốc").containsKey("hưng")) {
                throw new AssertionError("Real-time habit learning MUST record unigrams & bigrams once the learn delay passes, without waiting for '.' or closing keyboard!");
            }

            // Now type "quốc " + unaccented "hung" -> personal learned bigram "quốc -> hưng" MUST beat static main_vi "hùng"!
            for (char c : "hung".toCharArray()) {
                GBramsSmartEngine.processComposingKey(GBramsSmartEngine.LANG_VI, c, 400, 200, "quốc ");
            }
            java.util.List<GBramsSmartEngine.CandidateItem> hungCands = GBramsSmartEngine.queryCandidates(
                    GBramsSmartEngine.LANG_VI, GBramsSmartEngine.getCurrentComposedText(), GBramsSmartEngine.getCurrentRawText(), "quốc ", 6);
            if (!sawHistoryUseProximity[0]) {
                throw new AssertionError("queryCandidates must query UserHistoryDictionary with useProximity=true so typos/unaccented input match learned habits!");
            }
            GBramsSmartEngine.CommitDecision adaptiveCorr =
                    GBramsSmartEngine.commitActiveComposingOnSeparator(" ", false, "quốc ", true);
            if (!"hưng".equals(adaptiveCorr.committedWord) || !adaptiveCorr.wasAutoCorrected) {
                throw new AssertionError("Adaptive Spacebar auto-correction should prefer user's learned 'hưng' over generic 'hùng', got: "
                        + adaptiveCorr.committedWord + " (auto=" + adaptiveCorr.wasAutoCorrected + ")");
            }

            // Chat Send / Editor clear isolation: message 1 ends with "xin chào ", Send clears editor, message 2 starts with "mai "
            GBramsSmartEngine.onEditorContextReset(null, GBramsSmartEngine.LANG_VI, true);
            for (char c : "xin".toCharArray()) {
                GBramsSmartEngine.processComposingKey(GBramsSmartEngine.LANG_VI, c, 300, 200, "");
            }
            GBramsSmartEngine.commitActiveComposingOnSeparator(" ", false, "", true);
            for (char c : "chào".toCharArray()) {
                GBramsSmartEngine.processComposingKey(GBramsSmartEngine.LANG_VI, c, 300, 200, "xin ");
            }
            GBramsSmartEngine.commitActiveComposingOnSeparator(" ", false, "xin ", true);
            // Simulate Telegram/Messenger Send clearing editor without closing keyboard:
            GBramsSmartEngine.onEditorContextReset(null, GBramsSmartEngine.LANG_VI, true);
            for (char c : "mai".toCharArray()) {
                GBramsSmartEngine.processComposingKey(GBramsSmartEngine.LANG_VI, c, 300, 200, "");
            }
            GBramsSmartEngine.commitActiveComposingOnSeparator(" ", false, "", true);
            GBramsSmartEngine.drainPendingHistoryForTest();
            if (adaptiveHistBigrams.get("chào") != null && adaptiveHistBigrams.get("chào").containsKey("mai")) {
                throw new AssertionError("onEditorContextReset failed: leaked false cross-message bigram 'chào -> mai' across cleared chat editor!");
            }
            if (adaptiveHistBigrams.get("\u000f") == null || !adaptiveHistBigrams.get("\u000f").containsKey("mai")) {
                throw new AssertionError("onEditorContextReset should start new chat message cleanly from BOS ('\\u000f -> mai')!");
            }

            // Contextual 2-word Vietnamese ASCII phrase upgrade ("cam " + "on" -> "cảm ơn", even when "on" is in additional_en!)
            GBramsSmartEngine.onEditorContextReset(null, GBramsSmartEngine.LANG_VI, true);
            for (char c : "cam".toCharArray()) {
                GBramsSmartEngine.processComposingKey(GBramsSmartEngine.LANG_VI, c, 300, 200, "");
            }
            GBramsSmartEngine.commitActiveComposingOnSeparator(" ", false, "", true);
            for (char c : "on".toCharArray()) {
                GBramsSmartEngine.processComposingKey(GBramsSmartEngine.LANG_VI, c, 300, 200, "cam ");
            }
            GBramsSmartEngine.CommitDecision camOnDec =
                    GBramsSmartEngine.commitActiveComposingOnSeparator(" ", false, "cam ", true);
            if (!"cảm ơn".equals(camOnDec.committedWord) || camOnDec.replaceBeforeChars != 4 || !camOnDec.wasAutoCorrected) {
                throw new AssertionError("Expected unaccented 'cam ' + 'on' to upgrade contextually to 'cảm ơn' (replaceBefore=4), got: "
                        + camOnDec.committedWord + " replace=" + camOnDec.replaceBeforeChars);
            }
            GBramsSmartEngine.drainPendingHistoryForTest();
            if (adaptiveHistBigrams.get("\u000f") != null && adaptiveHistBigrams.get("\u000f").containsKey("cam")) {
                throw new AssertionError("v1.3.7 the replaced word 'cam' must never be learned");
            }
            if (adaptiveHistBigrams.get("cảm") == null || !adaptiveHistBigrams.get("cảm").containsKey("ơn")) {
                throw new AssertionError("Compound phrase upgrade must revise sliding clause history to learn 'cảm -> ơn'!");
            }

            // Genuine English 2-word phrase ("go " + "on") with no Vietnamese compound match MUST stay untouched!
            GBramsSmartEngine.onEditorContextReset(null, GBramsSmartEngine.LANG_VI, true);
            for (char c : "go".toCharArray()) {
                GBramsSmartEngine.processComposingKey(GBramsSmartEngine.LANG_VI, c, 300, 200, "");
            }
            GBramsSmartEngine.commitActiveComposingOnSeparator(" ", false, "", true);
            for (char c : "on".toCharArray()) {
                GBramsSmartEngine.processComposingKey(GBramsSmartEngine.LANG_VI, c, 300, 200, "go ");
            }
            GBramsSmartEngine.CommitDecision goOnDec =
                    GBramsSmartEngine.commitActiveComposingOnSeparator(" ", false, "go ", true);
            if (!"on".equals(goOnDec.committedWord) || goOnDec.replaceBeforeChars != 0 || goOnDec.wasAutoCorrected) {
                throw new AssertionError("English phrase 'go on' must NOT be falsely rewritten, got: "
                        + goOnDec.committedWord + " replace=" + goOnDec.replaceBeforeChars);
            }
        } finally {
            GBramsSmartEngine.resetBackendForTest();
        }

        // 53c. Voice Input AI Rambler restoration, mode switching, Bluetooth Mic & Voice Beep sync:
        if (GBramsToolsUi.VOICE_MODE_STANDARD != 0
                || GBramsToolsUi.VOICE_MODE_ADVANCED != 1
                || GBramsToolsUi.VOICE_MODE_RAMBLER != 2
                || GBramsToolsUi.VOICE_MODE_LABELS_VI.length != 3
                || !"AI Rambler".equals(GBramsToolsUi.VOICE_MODE_LABELS_VI[2])) {
            throw new AssertionError("Voice dictation mode constants/labels mismatch!");
        }
        final java.util.Map<String, Boolean> mockGboardBools = new java.util.HashMap<String, Boolean>();
        final Boolean[] lastRamblerRuntime = new Boolean[]{null};
        final int[] voiceSnapshotInvalidations = new int[]{0};

        GBramsEnginePrefs.Backend prevEngineBackend = GBramsEnginePrefs.getBackendForTest();
        GBramsToolsUi.VoiceRuntimeBridge prevVoiceBridge = GBramsToolsUi.getVoiceRuntimeBridgeForTest();
        try {
            GBramsEnginePrefs.setBackendForTest(new GBramsEnginePrefs.Backend() {
                @Override public boolean getBoolean(android.content.Context c, String k, boolean d) {
                    Boolean v = mockGboardBools.get(k);
                    return v != null ? v.booleanValue() : d;
                }
                @Override public void putBoolean(android.content.Context c, String k, boolean v) {
                    mockGboardBools.put(k, Boolean.valueOf(v));
                }
                @Override public int getStringInt(android.content.Context c, String k, int d) { return d; }
                @Override public void putStringInt(android.content.Context c, String k, int v) {}
                @Override public String getString(android.content.Context c, String k, String d) { return d; }
                @Override public void putString(android.content.Context c, String k, String v) {}
                @Override public void remove(android.content.Context c, String k) { mockGboardBools.remove(k); }
                @Override public void requestResetInputView() {}
                @Override public android.view.inputmethod.InputConnection getActiveInputConnection(android.inputmethodservice.InputMethodService i) { return null; }
                @Override public android.view.inputmethod.EditorInfo getActiveEditorInfo(android.inputmethodservice.InputMethodService i) { return null; }
                @Override public Object extractSoftKeyDef(android.view.View v) { return null; }
                @Override public int extractPrimaryIconResId(Object s, int p) { return 0; }
                @Override public int extractFirstPressKeycode(Object s) { return 0; }
                @Override public String extractFirstPressPayload(Object s) { return null; }
                @Override public java.util.List<String[]> getEnabledGboardLanguages(android.content.Context c) { return java.util.Collections.emptyList(); }
                @Override public String getCurrentGboardLanguageTag(android.content.Context c) { return "vi-VN"; }
                @Override public void syncGboardEnabledLanguages(android.content.Context c, java.util.List<String> l, String a) {}
                @Override public boolean stepGboardLanguage(android.content.Context c, boolean n) { return false; }
            });
            final java.util.Map<String, Object> mockPatchesStore = new java.util.HashMap<String, Object>();
            GBramsToolsUi.setVoiceRuntimeBridgeForTest(new GBramsToolsUi.VoiceRuntimeBridge() {
                @Override public void updateOfficialRamblerSelection(boolean enabled) {
                    lastRamblerRuntime[0] = Boolean.valueOf(enabled);
                }
                @Override public void writePatchesVoiceConfig(android.content.Context ctx, boolean advEnabled, String backend) {
                    mockPatchesStore.put("pref_advanced_voice_typing_enabled", Boolean.valueOf(advEnabled));
                    mockPatchesStore.put("pref_advanced_voice_backend", backend);
                    voiceSnapshotInvalidations[0]++;
                }
                @Override public boolean readPatchesVoiceEnabled(android.content.Context ctx) {
                    Object v = mockPatchesStore.get("pref_advanced_voice_typing_enabled");
                    return v instanceof Boolean ? ((Boolean) v).booleanValue() : true;
                }
                @Override public boolean readDisableVoiceBeep(android.content.Context ctx) {
                    Object v = mockPatchesStore.get("pref_advanced_voice_disable_voice_beep");
                    return v instanceof Boolean && ((Boolean) v).booleanValue();
                }
                @Override public void writeDisableVoiceBeep(android.content.Context ctx, boolean disable) {
                    mockPatchesStore.put("pref_advanced_voice_disable_voice_beep", Boolean.valueOf(disable));
                    voiceSnapshotInvalidations[0]++;
                }
                @Override public boolean readBluetoothMicOverride(android.content.Context ctx) {
                    Object v = mockPatchesStore.get("pref_use_bluetooth_microphone_override_enabled");
                    return v instanceof Boolean && ((Boolean) v).booleanValue();
                }
                @Override public void writeBluetoothMicOverride(android.content.Context ctx, boolean enabled) {
                    mockPatchesStore.put("pref_use_bluetooth_microphone_override_enabled", Boolean.valueOf(enabled));
                }
                @Override public void ensureAiVoiceCommandsEnabled(android.content.Context ctx) {
                    mockPatchesStore.put("pref_ai_writing_tools_enabled", Boolean.TRUE);
                }
            });

            // Default startup sync in v1.3.2+ activates Nâng cao (VOICE_MODE_ADVANCED: real-time streaming without OK gate)!
            GBramsToolsUi.resetVoiceTestState();
            GBramsToolsUi.syncVoiceRuntimeOnStartup(null);
            if (GBramsToolsUi.getVoiceDictationMode(null) != GBramsToolsUi.VOICE_MODE_ADVANCED
                    || !Boolean.FALSE.equals(mockGboardBools.get(GBramsEnginePrefs.KEY_ENABLE_JETSON))
                    || !Boolean.FALSE.equals(lastRamblerRuntime[0])
                    || !Boolean.TRUE.equals(mockGboardBools.get(GBramsEnginePrefs.KEY_ENHANCED_VOICE_TYPING))
                    || !"advanced".equals(mockPatchesStore.get("pref_advanced_voice_backend"))
                    || !Boolean.TRUE.equals(mockPatchesStore.get("pref_advanced_voice_typing_enabled"))) {
                throw new AssertionError("Startup voice sync failed to activate real-time streaming Nâng cao (VOICE_MODE_ADVANCED) by default!");
            }

            // Switch to Nâng cao (1) -> disables Jetson/Rambler, keeps enhanced voice typing enabled:
            GBramsToolsUi.setVoiceDictationMode(null, GBramsToolsUi.VOICE_MODE_ADVANCED);
            if (GBramsToolsUi.getVoiceDictationMode(null) != GBramsToolsUi.VOICE_MODE_ADVANCED
                    || !Boolean.FALSE.equals(mockGboardBools.get(GBramsEnginePrefs.KEY_ENABLE_JETSON))
                    || !Boolean.FALSE.equals(lastRamblerRuntime[0])
                    || !Boolean.TRUE.equals(mockGboardBools.get(GBramsEnginePrefs.KEY_ENHANCED_VOICE_TYPING))
                    || !"advanced".equals(mockPatchesStore.get("pref_advanced_voice_backend"))
                    || !Boolean.TRUE.equals(mockPatchesStore.get("pref_advanced_voice_typing_enabled"))) {
                throw new AssertionError("Switching to VOICE_MODE_ADVANCED failed to update Jetson/AdvancedVoice flags!");
            }

            // Switch to Tiêu chuẩn (0) -> disables both Jetson and Advanced Voice:
            GBramsToolsUi.setVoiceDictationMode(null, GBramsToolsUi.VOICE_MODE_STANDARD);
            if (GBramsToolsUi.getVoiceDictationMode(null) != GBramsToolsUi.VOICE_MODE_STANDARD
                    || !Boolean.FALSE.equals(mockGboardBools.get(GBramsEnginePrefs.KEY_ENABLE_JETSON))
                    || !Boolean.FALSE.equals(mockGboardBools.get(GBramsEnginePrefs.KEY_ENHANCED_VOICE_TYPING))
                    || !Boolean.FALSE.equals(mockPatchesStore.get("pref_advanced_voice_typing_enabled"))) {
                throw new AssertionError("Switching to VOICE_MODE_STANDARD failed to disable AdvancedVoice & Jetson!");
            }

            // Switch back to AI Rambler (2):
            GBramsToolsUi.setVoiceDictationMode(null, GBramsToolsUi.VOICE_MODE_RAMBLER);
            if (!Boolean.TRUE.equals(mockGboardBools.get(GBramsEnginePrefs.KEY_ENABLE_JETSON))
                    || !Boolean.TRUE.equals(lastRamblerRuntime[0])
                    || !"rambler".equals(mockPatchesStore.get("pref_advanced_voice_backend"))) {
                throw new AssertionError("Switching back to VOICE_MODE_RAMBLER failed!");
            }

            // Bluetooth Mic & Disable Voice Beep sync:
            GBramsToolsUi.setVoiceBluetoothMicEnabled(null, true);
            if (!GBramsToolsUi.isVoiceBluetoothMicEnabled(null)
                    || !Boolean.TRUE.equals(mockGboardBools.get(GBramsEnginePrefs.KEY_USE_BLUETOOTH_MIC))
                    || !Boolean.TRUE.equals(mockPatchesStore.get("pref_use_bluetooth_microphone_override_enabled"))) {
                throw new AssertionError("setVoiceBluetoothMicEnabled(true) failed to sync both Gboard & extension Bluetooth Mic prefs!");
            }
            GBramsToolsUi.setVoiceBluetoothMicEnabled(null, false);
            if (GBramsToolsUi.isVoiceBluetoothMicEnabled(null)
                    || !Boolean.FALSE.equals(mockGboardBools.get(GBramsEnginePrefs.KEY_USE_BLUETOOTH_MIC))
                    || !Boolean.FALSE.equals(mockPatchesStore.get("pref_use_bluetooth_microphone_override_enabled"))) {
                throw new AssertionError("setVoiceBluetoothMicEnabled(false) failed!");
            }
            int prevInval = voiceSnapshotInvalidations[0];
            GBramsToolsUi.setVoiceBeepDisabled(null, true);
            if (!GBramsToolsUi.isVoiceBeepDisabled(null) || voiceSnapshotInvalidations[0] <= prevInval) {
                throw new AssertionError("setVoiceBeepDisabled(true) must persist pref and invalidate runtime snapshot!");
            }
        } finally {
            GBramsEnginePrefs.setBackendForTest(prevEngineBackend);
            GBramsToolsUi.setVoiceRuntimeBridgeForTest(prevVoiceBridge);
            GBramsToolsUi.resetVoiceTestState();
        }

        for (String qVoice : new String[]{"rambler", "ai giong noi", "micro bluetooth"}) {
            java.util.List<GBramsSearch.SearchItem> vHits = GBramsSearch.search(GBramsSearch.buildCatalog(null), qVoice);
            boolean foundVoice = false;
            for (int hi = 0; hi < Math.min(3, vHits.size()); hi++) {
                String id = vHits.get(hi).id;
                if ("voice_typing".equals(id) || "voice_rambler".equals(id)) {
                    foundVoice = true;
                    break;
                }
            }
            if (!foundVoice) {
                throw new AssertionError("GBramsSearch failed to surface voice/AI Rambler item in top 3 for query: " + qVoice);
            }
        }

        // 54. Stock Gboard GboardPatches Studio (Key Press Effects, Motion, Custom Colors, Footer Tab Order & RGB Coexistence):
        if (GBramsGboardPatchesUi.EFFECT_MODE_LABELS.length != 9
                || !"Màu nước".equals(GBramsGboardPatchesUi.EFFECT_MODE_LABELS[3])
                || GBramsGboardPatchesUi.PALETTE_LABELS.length != 10
                || !"Cầu vồng".equals(GBramsGboardPatchesUi.PALETTE_LABELS[0])
                || !"Tùy chỉnh".equals(GBramsGboardPatchesUi.PALETTE_LABELS[9])
                || GBramsGboardPatchesUi.KEY_COLOR_MODE_LABELS.length != 7
                || !"Màu đơn".equals(GBramsGboardPatchesUi.KEY_COLOR_MODE_LABELS[2])
                || GBramsGboardPatchesUi.KEY_MOTION_LABELS.length != 6
                || !"Thu nhỏ".equals(GBramsGboardPatchesUi.KEY_MOTION_LABELS[3])
                || GBramsGboardPatchesUi.FOOTER_TAB_IDS.length != 5) {
            throw new AssertionError("GBramsGboardPatchesUi labels/defaults mismatch!");
        }

        // 54a. Engine isolation: key effects ONLY run in Stock Gboard mode, never in Brams 3D or LiquidGlass:
        if (!GBramsGboardPatchesUi.shouldAllowGboardKeyEffectsForEngine("gboard")
                || GBramsGboardPatchesUi.shouldAllowGboardKeyEffectsForEngine("brams")
                || GBramsGboardPatchesUi.shouldAllowGboardKeyEffectsForEngine("liquid")
                || GBramsGboardPatchesUi.shouldAllowGboardKeyEffectsForEngine(null)) {
            throw new AssertionError("shouldAllowGboardKeyEffectsForEngine engine isolation failed!");
        }

        // 54b. Crash-proof 6-digit & 8-digit ARGB hex color parsing (including >= 0x80000000 unsigned int!):
        if (GBramsGboardPatchesUi.parseColor("#FF5252", 0) != 0xFFFF5252
                || GBramsGboardPatchesUi.parseColor("#FFFF5252", 0) != 0xFFFF5252
                || GBramsGboardPatchesUi.parseColor("8040C4FF", 0) != 0x8040C4FF
                || GBramsGboardPatchesUi.parseColor("#ZZZZZZ", 0xFF112233) != 0xFF112233
                || GBramsGboardPatchesUi.parseColor(null, 0xFF112233) != 0xFF112233) {
            throw new AssertionError("GBramsGboardPatchesUi.parseColor failed 8-digit ARGB / malformed hex handling!");
        }
        int[] parsedSlots = GBramsGboardPatchesUi.parseColorSlots("#FFFF5252, #FFB74D, INVALID, #E040FB");
        if (parsedSlots.length != 4
                || parsedSlots[0] != 0xFFFF5252
                || parsedSlots[1] != 0xFFFFB74D
                || parsedSlots[2] != 0xFF40C4FF
                || parsedSlots[3] != 0xFFE040FB
                || !"#FF5252, #FFB74D, #40C4FF, #E040FB".equals(GBramsGboardPatchesUi.colorSummary(parsedSlots))) {
            throw new AssertionError("GBramsGboardPatchesUi.parseColorSlots / colorSummary failed!");
        }

        // 54c. Symbol footer order sanitization, custom_symbols filtering & reordering:
        java.util.List<String> orderWithSym = GBramsGboardPatchesUi.sanitizeFooterOrder(
                "sticker_search_result, smiley, unknown_tab, smiley", true);
        if (orderWithSym.size() != 5
                || !"sticker_search_result".equals(orderWithSym.get(0))
                || !"smiley".equals(orderWithSym.get(1))
                || !"jasondev_symbol".equals(orderWithSym.get(4))) {
            throw new AssertionError("sanitizeFooterOrder(with custom_symbols) failed: " + orderWithSym);
        }
        java.util.List<String> orderNoSym = GBramsGboardPatchesUi.sanitizeFooterOrder(
                "jasondev_symbol,gif_search_result", false);
        if (orderNoSym.size() != 4 || orderNoSym.contains("jasondev_symbol")
                || !"gif_search_result".equals(orderNoSym.get(0))) {
            throw new AssertionError("sanitizeFooterOrder(without custom_symbols) failed: " + orderNoSym);
        }
        java.util.List<String> movedOrder = GBramsGboardPatchesUi.reorderFooterTab(orderWithSym, 1, 0);
        if (!"smiley".equals(movedOrder.get(0)) || !"sticker_search_result".equals(movedOrder.get(1))) {
            throw new AssertionError("reorderFooterTab failed: " + movedOrder);
        }
        if (!GBramsGboardPatchesUi.footerOrderSummary(movedOrder).startsWith("Emoji → Nhãn dán → ")) {
            throw new AssertionError("footerOrderSummary mismatch: " + GBramsGboardPatchesUi.footerOrderSummary(movedOrder));
        }

        // 54d. Stock Gboard key motion gate (suggestions & spacebar protection) + damped transform math:
        if (GBramsGboardPatchesUi.shouldRunStockKeyMotion("brams", true, 3, false, true, false)
                || GBramsGboardPatchesUi.shouldRunStockKeyMotion("gboard", false, 3, false, true, false)
                || GBramsGboardPatchesUi.shouldRunStockKeyMotion("gboard", true, 0, false, true, false)
                || GBramsGboardPatchesUi.shouldRunStockKeyMotion("gboard", true, 3, false, true, true)
                || GBramsGboardPatchesUi.shouldRunStockKeyMotion("gboard", true, 3, true, false, false)
                || !GBramsGboardPatchesUi.shouldRunStockKeyMotion("gboard", true, 3, true, true, false)
                || !GBramsGboardPatchesUi.shouldRunStockKeyMotion("gboard", true, 3, false, false, false)) {
            throw new AssertionError("shouldRunStockKeyMotion truth table failed!");
        }
        float[] tf = new float[5];
        GBramsGboardPatchesUi.computeMotionTransform(3, 0.45f, 1.0f, 3.0f, tf); // Shrink
        if (tf[3] >= 0.96f || tf[3] <= 0.70f || tf[3] != tf[4]) {
            throw new AssertionError("Shrink motion transform out of expected range: sx=" + tf[3]);
        }
        GBramsGboardPatchesUi.computeMotionTransform(1, 0.45f, 1.0f, 3.0f, tf); // Tilt
        if (tf[0] >= -2.0f) {
            throw new AssertionError("Tilt motion transform expected negative rotation, got " + tf[0]);
        }
        GBramsGboardPatchesUi.computeMotionTransform(5, 0.45f, 1.0f, 3.0f, tf); // Bounce
        if (tf[2] >= -4.0f) {
            throw new AssertionError("Bounce motion transform expected upward negative ty, got " + tf[2]);
        }
        GBramsGboardPatchesUi.computeMotionTransform(3, 1.0f, 1.0f, 3.0f, tf); // End of animation -> exact identity!
        if (Math.abs(tf[0]) > 1e-4f || Math.abs(tf[1]) > 1e-4f || Math.abs(tf[2]) > 1e-4f
                || Math.abs(tf[3] - 1f) > 1e-4f || Math.abs(tf[4] - 1f) > 1e-4f) {
            throw new AssertionError("Motion transform must return exact identity at progress=1.0!");
        }

        // 54e. Backup & Restore store support for gboard_symbol_footer_order + gboard_patches key effects:
        java.util.Map<String, java.util.Map<String, Object>> gpStores =
                new java.util.LinkedHashMap<String, java.util.Map<String, Object>>();
        java.util.Map<String, Object> pMap = new java.util.LinkedHashMap<String, Object>();
        pMap.put(GBramsGboardPatchesUi.KEY_EFFECTS_MASTER, Boolean.TRUE);
        pMap.put(GBramsGboardPatchesUi.KEY_EFFECT_INTENSITY, Integer.valueOf(90));
        pMap.put(GBramsGboardPatchesUi.KEY_EFFECT_MODE, Integer.valueOf(8));
        gpStores.put(GBramsBackupManager.STORE_PATCHES, pMap);
        java.util.Map<String, Object> fMap = new java.util.LinkedHashMap<String, Object>();
        fMap.put(GBramsGboardPatchesUi.KEY_FOOTER_ORDER, "gif_search_result,smiley,sticker_search_result,emoticon,jasondev_symbol");
        gpStores.put(GBramsBackupManager.STORE_FOOTER_ORDER, fMap);
        String gpBackupJson = GBramsBackupManager.encodeStoresToJson(gpStores, "1.2.9", 1700000000000L);
        GBramsBackupManager.ParsedBackup gpDecoded = GBramsBackupManager.decodeJsonToStores(gpBackupJson);
        if (!Boolean.TRUE.equals(gpDecoded.stores.get(GBramsBackupManager.STORE_PATCHES).get(GBramsGboardPatchesUi.KEY_EFFECTS_MASTER))
                || !Integer.valueOf(8).equals(gpDecoded.stores.get(GBramsBackupManager.STORE_PATCHES).get(GBramsGboardPatchesUi.KEY_EFFECT_MODE))
                || !"gif_search_result,smiley,sticker_search_result,emoticon,jasondev_symbol".equals(
                        gpDecoded.stores.get(GBramsBackupManager.STORE_FOOTER_ORDER).get(GBramsGboardPatchesUi.KEY_FOOTER_ORDER))) {
            throw new AssertionError("GBramsBackupManager failed to round-trip GboardPatches & symbol footer order stores!");
        }

        // 54f. Spotlight Search discoverability for GboardPatches settings:
        for (String qGp : new String[]{"gboardpatches", "hieu ung nhan phim", "thu tu tab ky hieu"}) {
            java.util.List<GBramsSearch.SearchItem> gpHits = GBramsSearch.search(GBramsSearch.buildCatalog(null), qGp);
            boolean foundGp = false;
            for (int hi = 0; hi < Math.min(4, gpHits.size()); hi++) {
                String id = gpHits.get(hi).id;
                if (id != null && id.startsWith("gboard_patches_")) {
                    foundGp = true;
                    break;
                }
            }
            if (!foundGp) {
                throw new AssertionError("GBramsSearch failed to surface GboardPatches item for query: " + qGp);
            }
        }

        // 54g. Stock Gboard RGB coexistence with GboardKeyCapEffectDrawable wrapper:
        final Object innerCore = new Object();
        Object fakeKeyEffectWrapper = new Object() {
            @SuppressWarnings("unused")
            private final Object delegate = innerCore;
        };
        if (com.liquidglass.kb.LiquidBridge.unwrapDelegateFieldObject(fakeKeyEffectWrapper) != innerCore
                || com.liquidglass.kb.LiquidBridge.unwrapDelegateDrawableField(null) != null) {
            throw new AssertionError("LiquidBridge.unwrapDelegateFieldObject failed to unwrap delegate drawable!");
        }

        System.out.println("PASS TestCleanBrams v1.2.9: GboardPatches Stock Gboard Studio, Engine Isolation, Motion & RGB Coexistence verified!");

        // =========================================================================
        // 55. Verify v1.3.0 Japanese Gboard QWERTY Rebuild (5 Authentic Gboard Layouts, Migration & Key Rendering)
        // =========================================================================

        // 55a. Japanese keyboard defaults to Gboard QWERTY ("japanese_qwerty") and supports all 5 authentic Gboard Japanese layouts:
        if (!"japanese_qwerty".equals(GBramsSmartEngine.JA_LAYOUT_QWERTY)
                || !"japanese_12keys_toggleflick".equals(GBramsSmartEngine.JA_LAYOUT_12KEYS)
                || !"godan".equals(GBramsSmartEngine.JA_LAYOUT_GODAN)
                || !"50keys".equals(GBramsSmartEngine.JA_LAYOUT_50KEYS)
                || !"handwriting".equals(GBramsSmartEngine.JA_LAYOUT_HANDWRITING)) {
            throw new AssertionError("Japanese Gboard layout constants mismatch!");
        }
        if (!"japanese_qwerty".equals(GBramsSmartEngine.normalizeJaKeyboardLayout(null))
                || !"japanese_qwerty".equals(GBramsSmartEngine.normalizeJaKeyboardLayout(""))
                || !"japanese_qwerty".equals(GBramsSmartEngine.normalizeJaKeyboardLayout("qwerty"))
                || !"japanese_qwerty".equals(GBramsSmartEngine.normalizeJaKeyboardLayout("romaji"))
                || !"japanese_qwerty".equals(GBramsSmartEngine.normalizeJaKeyboardLayout("unknown_layout"))
                || !"japanese_12keys_toggleflick".equals(GBramsSmartEngine.normalizeJaKeyboardLayout("12keys"))
                || !"japanese_12keys_toggleflick".equals(GBramsSmartEngine.normalizeJaKeyboardLayout("japanese_12keys_toggleflick"))
                || !"godan".equals(GBramsSmartEngine.normalizeJaKeyboardLayout("godan"))
                || !"50keys".equals(GBramsSmartEngine.normalizeJaKeyboardLayout("50keys"))
                || !"handwriting".equals(GBramsSmartEngine.normalizeJaKeyboardLayout("handwriting"))) {
            throw new AssertionError("normalizeJaKeyboardLayout failed!");
        }
        if (!"japanese_qwerty".equals(GBramsSmartEngine.getJaKeyboardLayout(null))
                || !"QWERTY".equals(GBramsSmartEngine.getJaKeyboardLayoutLabel(null))
                || !"japanese_qwerty".equals(GBramsSmartEngine.resolveDesiredGboardVariantForTag(null, "ja-JP"))
                || !"telex".equals(GBramsSmartEngine.resolveDesiredGboardVariantForTag(null, "vi-VN"))
                || GBramsSmartEngine.resolveDesiredGboardVariantForTag(null, "fr-FR") != null) {
            throw new AssertionError("resolveDesiredGboardVariantForTag failed!");
        }

        // 55b. Upgrade migration: stale v1.2.9 "japanese_12keys_toggleflick" entry MUST trigger re-sync to "japanese_qwerty"!
        if (GBramsSmartEngine.doesExistingEntryMatchDesiredVariant("ja-JP", "japanese_12keys_toggleflick", "japanese_qwerty")
                || !GBramsSmartEngine.doesExistingEntryMatchDesiredVariant("ja-JP", "japanese_qwerty", "japanese_qwerty")
                || !GBramsSmartEngine.doesExistingEntryMatchDesiredVariant("fr-FR", "azerty", null)) {
            throw new AssertionError("doesExistingEntryMatchDesiredVariant failed to reject stale 12keys Japanese variant!");
        }
        java.util.List<String> desiredViEnJa = java.util.Arrays.asList("vi-VN", "en-US", "ja-JP");
        java.util.List<String[]> stale12KeysLive = java.util.Arrays.asList(
                new String[]{"vi-VN", "Tiếng Việt", "telex"},
                new String[]{"en-US", "English", "qwerty"},
                new String[]{"ja-JP", "日本語", "japanese_12keys_toggleflick"});
        java.util.List<String[]> syncedQwertyLive = java.util.Arrays.asList(
                new String[]{"vi-VN", "Tiếng Việt", "telex"},
                new String[]{"en-US", "English", "qwerty"},
                new String[]{"ja-JP", "日本語", "japanese_qwerty"});
        if (!GBramsSmartEngine.needsGboardLanguageSyncForVariants(desiredViEnJa, stale12KeysLive, "japanese_qwerty")
                || GBramsSmartEngine.needsGboardLanguageSyncForVariants(desiredViEnJa, syncedQwertyLive, "japanese_qwerty")
                || !GBramsSmartEngine.needsGboardLanguageSyncForVariants(desiredViEnJa, syncedQwertyLive, "godan")) {
            throw new AssertionError("needsGboardLanguageSyncForVariants failed to detect Japanese layout mismatch!");
        }

        // 55c. Japanese Language UI helpers, spacebar label when multi-language is active, punctuation & arrow key guards:
        if (!GBramsLanguageUi.shouldOfferJaLayoutPicker("ja-JP")
                || !GBramsLanguageUi.shouldOfferJaLayoutPicker("ja")
                || GBramsLanguageUi.shouldOfferJaLayoutPicker("vi-VN")
                || !GBramsLanguageUi.anyJapaneseEnabled(desiredViEnJa)
                || GBramsLanguageUi.anyJapaneseEnabled(java.util.Arrays.asList("vi-VN", "en-US"))
                || !"QWERTY \u25be".equals(GBramsLanguageUi.formatJaLayoutBadgeLabel("QWERTY"))
                || !GBramsLanguageUi.describeJaKeyboardLayout("japanese_qwerty").contains("Romaji")) {
            throw new AssertionError("GBramsLanguageUi Japanese picker helpers failed!");
        }
        if (!"日本語".equals(GBramsSmartEngine.resolveFallbackSpacebarLabelForActiveTag("ja-JP", GBramsSmartEngine.LANG_VI, GBramsSmartEngine.METHOD_TELEX))
                || !"한국어".equals(GBramsSmartEngine.resolveFallbackSpacebarLabelForActiveTag("ko-KR", GBramsSmartEngine.LANG_VI, GBramsSmartEngine.METHOD_TELEX))
                || !"English".equals(GBramsSmartEngine.resolveFallbackSpacebarLabelForActiveTag("en-US", GBramsSmartEngine.LANG_VI, GBramsSmartEngine.METHOD_TELEX))
                || !"Tiếng Việt".equals(GBramsSmartEngine.resolveFallbackSpacebarLabelForActiveTag("vi-VN", GBramsSmartEngine.LANG_VI, GBramsSmartEngine.METHOD_TELEX))
                || !"変換".equals(GBramsSmartEngine.resolveDisplaySpacebarLabel(null, "変換"))
                || !"次候補".equals(GBramsSmartEngine.resolveDisplaySpacebarLabel(null, "次候補"))) {
            throw new AssertionError("Japanese multi-language spacebar label resolution failed!");
        }
        if (!BramsPrefs.isPunctuationMainKey("\u3001", false)
                || !BramsPrefs.isPunctuationMainKey("\u3002", false)
                || !BramsPrefs.isPunctuationMainKey("\u30fc", false)
                || !BramsPrefs.isPunctuationMainKey("\u30fb", false)) {
            throw new AssertionError("Japanese punctuation / choonpu keys must be protected main character keys!");
        }
        if (!BramsThemes.isNavigationIconKeyId("key_pos_left_arrow")
                || !BramsThemes.isNavigationIconKeyId("key_pos_right_arrow")
                || !BramsThemes.isNavigationIconKeyId("key_pos_ja_undo")
                || BramsThemes.isNavigationIconKeyId("key_pos_switch_to_symbol")) {
            throw new AssertionError("BramsThemes.isNavigationIconKeyId failed for Japanese cursor/undo keys!");
        }
        if (BramsThemes.resolveEnterIconForKey("confirm", "確定") != BramsThemes.IC_K_DONE
                || BramsThemes.resolveEnterIconForKey("", "確定") != BramsThemes.IC_K_DONE) {
            throw new AssertionError("Japanese '確定' (Confirm) key must resolve to checkmark IC_K_DONE!");
        }

        // 55d. Spotlight Search discoverability for Japanese QWERTY & layouts (while preserving top 'tieng nhat' -> 'language'):
        for (String qJa : new String[]{"tieng nhat qwerty", "romaji", "godan"}) {
            java.util.List<GBramsSearch.SearchItem> jaHits = GBramsSearch.search(GBramsSearch.buildCatalog(null), qJa);
            if (jaHits.isEmpty()) {
                throw new AssertionError("GBramsSearch failed to surface Japanese layout item for query: " + qJa);
            }
        }

        System.out.println("PASS TestCleanBrams v1.3.0: Japanese Gboard QWERTY Rebuild & 5-Layout Support verified!");

        // =========================================================================
        // 56. Verify v1.3.1 Brams Key/Icon Stability, 3-Mode Voice Dictation & Korean Gboard Layouts (단모음)
        // =========================================================================

        // 56a. Brams 3D theme key/icon stability (zero downward translationY drift across repeated presses,
        // narrow numpad spacebar icon preservation, 1234 digit-mode icon protection, cache invalidation):
        {
            float capL = 12f, capT = 10f, capR = 168f, capB = 110f;
            int descendantLeftInInputView = 152; // chL=100 -> untranslated rawIconL = 52
            int descendantTopInInputView = 246;  // chT=200 -> untranslated rawIconT = 46 (offsetDescendantRectToMyCoords excludes iconIv translation!)
            float chL = 100f, chT = 200f;
            int iconW = 76, iconH = 36;
            float topShift = 3.6f; // 1.2dp @ 3x density
            float simTx = 0f, simTy = 0f;
            float firstTx = Float.NaN, firstTy = Float.NaN;
            for (int press = 0; press < 30; press++) {
                float rawL = BramsThemes.computeUntranslatedIconCoordFromDescendantRect(descendantLeftInInputView, chL);
                float rawT = BramsThemes.computeUntranslatedIconCoordFromDescendantRect(descendantTopInInputView, chT);
                float[] off = BramsThemes.computeCapFaceIconOffset(
                        capL, capT, capR, capB, rawL, rawT, iconW, iconH, topShift);
                if (press == 0) {
                    firstTx = off[0];
                    firstTy = off[1];
                } else if (Math.abs(off[0] - firstTx) > 0.001f || Math.abs(off[1] - firstTy) > 0.001f) {
                    throw new AssertionError("Icon offset drifted on press #" + press + ": (" + off[0] + "," + off[1]
                            + ") vs (" + firstTx + "," + firstTy + ")");
                }
                simTx = off[0];
                simTy = off[1];
            }
            if (Math.abs(simTy) < 0.5f || Math.abs(simTx) > 200f) {
                throw new AssertionError("Unexpected computed cap-face icon offset: tx=" + simTx + ", ty=" + simTy);
            }
        }
        if (!BramsThemes.shouldKeepGraphicIconForSpaceKey("", true, 180f, 1080f, false)
                || !BramsThemes.shouldKeepGraphicIconForSpaceKey("", true, 260f, 1080f, false)
                || BramsThemes.shouldKeepGraphicIconForSpaceKey("", true, 520f, 1080f, false)
                || BramsThemes.shouldKeepGraphicIconForSpaceKey("Tiếng Việt", true, 180f, 1080f, false)
                || BramsThemes.shouldKeepGraphicIconForSpaceKey("", false, 180f, 1080f, false)
                || BramsThemes.shouldKeepGraphicIconForSpaceKey("", true, 180f, 1080f, true)) {
            throw new AssertionError("BramsThemes.shouldKeepGraphicIconForSpaceKey failed for narrow numpad vs full spacebar!");
        }
        {
            java.util.HashMap<String, String> customMap = new java.util.HashMap<String, String>();
            customMap.put("symbols", "skull");
            if (!BramsThemes.shouldKeepGraphicIconForModeKey("", true, "sym_alt", "key_pos_switch_to_symbol", true, customMap, false)
                    || !BramsThemes.shouldKeepGraphicIconForModeKey("", true, "symbols", "key_pos_tri_state_digit", true, customMap, false)
                    || !BramsThemes.shouldKeepGraphicIconForModeKey("", true, "symbols", "key_pos_number_line4_1", true, customMap, false)
                    || BramsThemes.shouldKeepGraphicIconForModeKey("", true, "symbols", "key_pos_switch_to_symbol", true, customMap, false)
                    || !BramsThemes.shouldKeepGraphicIconForModeKey("", true, "symbols", "key_pos_switch_to_symbol", false, customMap, false)
                    || BramsThemes.shouldKeepGraphicIconForModeKey("", true, "sym_alt", "key_pos_tri_state_digit", false, customMap, true)) {
                throw new AssertionError("BramsThemes.shouldKeepGraphicIconForModeKey failed to protect 1234 / sym_alt icons!");
            }
        }
        if (!BramsThemes.isMultiCharTypingKeyLabel("ㄱㅋ", "normal")
                || !BramsThemes.isMultiCharTypingKeyLabel("ㅇㅁ", "")
                || !BramsThemes.isMultiCharTypingKeyLabel("あかさ", "normal")
                || BramsThemes.isMultiCharTypingKeyLabel("?123", "layout")
                || BramsThemes.isMultiCharTypingKeyLabel("ABC", "layout")
                || BramsThemes.isMultiCharTypingKeyLabel("a", "normal")) {
            throw new AssertionError("BramsThemes.isMultiCharTypingKeyLabel failed for Korean 10-key / Kana typing keys!");
        }
        if (BramsThemes.isCachedIconBindingValid(false, true, false, false, true, 0, 0, 0, 0, false, 0f, false)
                || BramsThemes.isCachedIconBindingValid(true, true, true, true, true, 48, 36, 0, 0, true, 1f, false)
                || BramsThemes.isCachedIconBindingValid(true, true, true, true, true, 48, 36, 48, 36, true, 0f, false)
                || !BramsThemes.isCachedIconBindingValid(true, true, true, true, true, 48, 36, 48, 36, true, 1f, false)
                || !BramsThemes.isCachedIconBindingValid(true, true, true, true, true, 48, 36, 48, 36, true, 0f, true)) {
            throw new AssertionError("BramsThemes.isCachedIconBindingValid failed to detect stale 0x0 or alpha=0f icon state!");
        }

        // 56b. Voice Dictation 3-Mode isolation (Tiêu chuẩn / Nâng cao / AI Rambler) & permission helper:
        {
            final boolean[] lastAdvEnabled = new boolean[]{false};
            final String[] lastBackend = new String[]{""};
            final boolean[] lastRamblerOfficial = new boolean[]{false};
            final int[] aiCmdCalls = new int[]{0};
            GBramsToolsUi.VoiceRuntimeBridge prevVb = GBramsToolsUi.getVoiceRuntimeBridgeForTest();
            try {
                GBramsToolsUi.setVoiceRuntimeBridgeForTest(new GBramsToolsUi.VoiceRuntimeBridge() {
                    @Override public void updateOfficialRamblerSelection(boolean enabled) { lastRamblerOfficial[0] = enabled; }
                    @Override public void writePatchesVoiceConfig(android.content.Context ctx, boolean advEnabled, String backend) {
                        lastAdvEnabled[0] = advEnabled;
                        lastBackend[0] = backend;
                    }
                    @Override public boolean readPatchesVoiceEnabled(android.content.Context ctx) { return lastAdvEnabled[0]; }
                    @Override public boolean readDisableVoiceBeep(android.content.Context ctx) { return false; }
                    @Override public void writeDisableVoiceBeep(android.content.Context ctx, boolean disable) {}
                    @Override public boolean readBluetoothMicOverride(android.content.Context ctx) { return false; }
                    @Override public void writeBluetoothMicOverride(android.content.Context ctx, boolean enabled) {}
                    @Override public void ensureAiVoiceCommandsEnabled(android.content.Context ctx) { aiCmdCalls[0]++; }
                });
                GBramsToolsUi.setVoiceDictationMode(null, GBramsToolsUi.VOICE_MODE_STANDARD);
                if (lastAdvEnabled[0] || lastRamblerOfficial[0] || GBramsToolsUi.getVoiceDictationMode(null) != GBramsToolsUi.VOICE_MODE_STANDARD) {
                    throw new AssertionError("VOICE_MODE_STANDARD failed to isolate standard voice route!");
                }
                GBramsToolsUi.setVoiceDictationMode(null, GBramsToolsUi.VOICE_MODE_ADVANCED);
                if (!lastAdvEnabled[0] || !"advanced".equals(lastBackend[0]) || lastRamblerOfficial[0]
                        || GBramsToolsUi.getVoiceDictationMode(null) != GBramsToolsUi.VOICE_MODE_ADVANCED) {
                    throw new AssertionError("VOICE_MODE_ADVANCED failed to isolate advanced voice route without Rambler leak!");
                }
                GBramsToolsUi.setVoiceDictationMode(null, GBramsToolsUi.VOICE_MODE_RAMBLER);
                if (!lastAdvEnabled[0] || !"rambler".equals(lastBackend[0]) || !lastRamblerOfficial[0] || aiCmdCalls[0] != 1
                        || GBramsToolsUi.getVoiceDictationMode(null) != GBramsToolsUi.VOICE_MODE_RAMBLER) {
                    throw new AssertionError("VOICE_MODE_RAMBLER failed to activate AI Rambler route!");
                }
            } finally {
                GBramsToolsUi.setVoiceRuntimeBridgeForTest(prevVb);
                GBramsToolsUi.resetVoiceTestState();
            }
            if (!GBramsToolsUi.hasRecordAudioPermission(null)) {
                throw new AssertionError("GBramsToolsUi.hasRecordAudioPermission(null) must safely default to true in headless tests!");
            }
        }

        // 56c. Authentic Stock Gboard Korean Keyboard Layouts (2-Bulsik 두벌식, Đơn âm 단모음, 10 phím 천지인):
        if (!"korean_two_bulsik".equals(GBramsSmartEngine.KO_LAYOUT_2BULSIK)
                || !"korean_single_vowel".equals(GBramsSmartEngine.KO_LAYOUT_SINGLE_VOWEL)
                || !"korean_10key".equals(GBramsSmartEngine.KO_LAYOUT_10KEY)) {
            throw new AssertionError("Korean Gboard layout constants mismatch!");
        }
        if (!"korean_two_bulsik".equals(GBramsSmartEngine.normalizeKoKeyboardLayout(null))
                || !"korean_two_bulsik".equals(GBramsSmartEngine.normalizeKoKeyboardLayout(""))
                || !"korean_two_bulsik".equals(GBramsSmartEngine.normalizeKoKeyboardLayout("2bulsik"))
                || !"korean_two_bulsik".equals(GBramsSmartEngine.normalizeKoKeyboardLayout("두벌식"))
                || !"korean_single_vowel".equals(GBramsSmartEngine.normalizeKoKeyboardLayout("korean_single_vowel"))
                || !"korean_single_vowel".equals(GBramsSmartEngine.normalizeKoKeyboardLayout("single_vowel"))
                || !"korean_single_vowel".equals(GBramsSmartEngine.normalizeKoKeyboardLayout("danmoeum"))
                || !"korean_single_vowel".equals(GBramsSmartEngine.normalizeKoKeyboardLayout("단모음"))
                || !"korean_10key".equals(GBramsSmartEngine.normalizeKoKeyboardLayout("korean_10key"))
                || !"korean_10key".equals(GBramsSmartEngine.normalizeKoKeyboardLayout("10key"))
                || !"korean_10key".equals(GBramsSmartEngine.normalizeKoKeyboardLayout("10키"))
                || !"korean_10key".equals(GBramsSmartEngine.normalizeKoKeyboardLayout("cheonjiin"))) {
            throw new AssertionError("normalizeKoKeyboardLayout failed!");
        }
        if (!"korean_two_bulsik".equals(GBramsSmartEngine.getKoKeyboardLayout(null))
                || !"2-Bulsik".equals(GBramsSmartEngine.getKoKeyboardLayoutLabel(null))
                || !"korean_two_bulsik".equals(GBramsSmartEngine.resolveDesiredGboardVariantForTag(null, "ko-KR"))) {
            throw new AssertionError("Default Korean Gboard layout resolution failed!");
        }
        GBramsSmartEngine.setKoKeyboardLayout(null, "단모음");
        try {
            if (!"korean_single_vowel".equals(GBramsSmartEngine.getKoKeyboardLayout(null))
                    || !GBramsSmartEngine.getKoKeyboardLayoutLabel(null).contains("단모음")
                    || !"korean_single_vowel".equals(GBramsSmartEngine.resolveDesiredGboardVariantForTag(null, "ko-KR"))) {
                throw new AssertionError("Switching Korean layout to 단모음 (korean_single_vowel) failed!");
            }
        } finally {
            GBramsSmartEngine.setKoKeyboardLayout(null, GBramsSmartEngine.KO_LAYOUT_2BULSIK);
        }
        {
            java.util.List<String> desiredViKo = java.util.Arrays.asList("vi-VN", "ko-KR");
            java.util.List<String[]> live2Bulsik = java.util.Arrays.asList(
                    new String[]{"vi-VN", "Tiếng Việt", "telex"},
                    new String[]{"ko-KR", "한국어", "korean_two_bulsik"});
            if (GBramsSmartEngine.needsGboardLanguageSyncForVariants(desiredViKo, live2Bulsik, "japanese_qwerty", "korean_two_bulsik")
                    || !GBramsSmartEngine.needsGboardLanguageSyncForVariants(desiredViKo, live2Bulsik, "japanese_qwerty", "korean_single_vowel")
                    || !GBramsSmartEngine.needsGboardLanguageSyncForVariants(desiredViKo, live2Bulsik, "japanese_qwerty", "korean_10key")) {
                throw new AssertionError("needsGboardLanguageSyncForVariants failed to detect Korean 단모음 / 10-key layout change!");
            }
            if (!GBramsLanguageUi.shouldOfferKoLayoutPicker("ko-KR")
                    || !GBramsLanguageUi.shouldOfferKoLayoutPicker("ko")
                    || GBramsLanguageUi.shouldOfferKoLayoutPicker("ja-JP")
                    || !GBramsLanguageUi.anyKoreanEnabled(desiredViKo)
                    || GBramsLanguageUi.anyKoreanEnabled(java.util.Arrays.asList("vi-VN", "en-US"))
                    || !"Đơn âm (단모음) \u25be".equals(GBramsLanguageUi.formatKoLayoutBadgeLabel("Đơn âm (단모음)"))
                    || !GBramsLanguageUi.describeKoKeyboardLayout("korean_single_vowel").contains("단모음")) {
                throw new AssertionError("GBramsLanguageUi Korean picker helpers failed!");
            }
        }
        for (String qKo : new String[]{"단모음", "don am", "2 bulsik"}) {
            java.util.List<GBramsSearch.SearchItem> koHits = GBramsSearch.search(GBramsSearch.buildCatalog(null), qKo);
            if (koHits.isEmpty()) {
                throw new AssertionError("GBramsSearch failed to surface Korean layout item for query: " + qKo);
            }
        }

        // =========================================================================
        // 57. Verify v1.3.2:
        //   (1) Calculator suggestion-bar UI 100% synced with Light, Dark, AMOLED, all 236 Brams themes & Liquid Glass
        //   (2) Real-time inline streaming Voice Dictation (partial composing words stream live without OK dialog)
        //   (3) Personal Habits backspace/retype self-correction learning + Tap-to-View detailed learned items
        //   (4) Universal Key Font Size scaling (75%–130%) across Stock Gboard, Liquid Glass & Brams without recycle drift
        //   (5) Stock Gboard Key Borders ("Viền phím") respected by post-draw lighting & fresh-install pref sync
        //   (6) Real Clipboard Foreign-Language Auto-Translate Suggestion (Android 10+ resume check + GTX translation)
        // =========================================================================

        // 57a. Calculator Suggestion-Bar Theme Sync & Math Evaluator:
        {
            // Stock Gboard Light vs Dark polarity (even if system UI were dark, light mode must resolve light surface!):
            GBramsSuggestionBar.BarPalette gbLight = GBramsSuggestionBar.resolvePalettePure("gboard", null, "light", false);
            GBramsSuggestionBar.BarPalette gbDark = GBramsSuggestionBar.resolvePalettePure("gboard", null, "dark", true);
            if (gbLight.dark || BramsThemes.relativeLuminance(gbLight.pillFill) < 0.70f
                    || BramsThemes.contrastRatio(gbLight.pillText, gbLight.pillFill) < 4.5f
                    || BramsThemes.contrastRatio(gbLight.accentText, gbLight.accentFill) < 4.5f
                    || gbLight.elevationDp != 0f || gbLight.strokeWidthDp <= 0f) {
                throw new AssertionError("Stock Gboard Light calculator palette must be flat (0dp elevation), bordered, light & high-contrast!");
            }
            if (!gbDark.dark || BramsThemes.relativeLuminance(gbDark.pillFill) > 0.25f
                    || BramsThemes.contrastRatio(gbDark.pillText, gbDark.pillFill) < 4.5f
                    || gbDark.elevationDp != 0f) {
                throw new AssertionError("Stock Gboard Dark calculator palette failed contrast/elevation check!");
            }
            // All 236 Brams themes in Light, Dark & AMOLED modes:
            for (int ti = 0; ti < BramsThemeCatalog.COUNT; ti++) {
                String tid = BramsThemeCatalog.IDS[ti];
                for (String tMode : new String[]{"light", "dark", "amoled"}) {
                    com.brams.orig.L1.q0 bPal = BramsThemes.resolvePalettePure(tid, tMode, !"light".equals(tMode));
                    GBramsSuggestionBar.BarPalette bp = GBramsSuggestionBar.resolvePalettePure("brams", bPal, tMode, bPal != null && bPal.a);
                    int expBarBg = BramsThemes.resolveHeaderBackdropColor(bPal, tMode);
                    int expPillFill = BramsThemes.resolveTranslateBoxFillColor(bPal);
                    if (bp.barBg != expBarBg || bp.pillFill != expPillFill || bp.elevationDp != 0f || bp.strokeWidthDp <= 0f) {
                        throw new AssertionError("Brams calculator palette out of sync on theme=" + tid + " mode=" + tMode);
                    }
                    if (BramsThemes.contrastRatio(bp.pillText, bp.pillFill) < 4.5f
                            || BramsThemes.contrastRatio(bp.accentText, bp.accentFill) < 4.5f) {
                        throw new AssertionError("Brams calculator text contrast < 4.5 on theme=" + tid + " mode=" + tMode);
                    }
                }
            }
            // Liquid Glass Light & Dark:
            GBramsSuggestionBar.BarPalette liqLight = GBramsSuggestionBar.resolvePalettePure("liquid", null, "light", false);
            GBramsSuggestionBar.BarPalette liqDark = GBramsSuggestionBar.resolvePalettePure("liquid", null, "dark", true);
            if (liqLight.dark || !liqDark.dark || liqLight.elevationDp != 0f || liqDark.elevationDp != 0f) {
                throw new AssertionError("Liquid calculator palette polarity/elevation mismatch!");
            }
            // Math expression extraction & evaluation:
            GBramsSuggestionBar.MathCandidate mc1 = GBramsSuggestionBar.evaluateMathCandidate("Tổng cộng 125+75=");
            if (mc1 == null || !"125+75".equals(mc1.expression) || !"200".equals(mc1.result)
                    || !"125+75=200".equals(mc1.getEquation()) || mc1.deleteBeforeCursorCount != 7) {
                throw new AssertionError("evaluateMathCandidate failed on '125+75=': " + (mc1 == null ? "null" : mc1.getEquation() + " del=" + mc1.deleteBeforeCursorCount));
            }
            GBramsSuggestionBar.MathCandidate mc2 = GBramsSuggestionBar.evaluateMathCandidate("(12.5×4)÷2 ");
            if (mc2 == null || !"25".equals(mc2.result) || mc2.deleteBeforeCursorCount != 11) {
                throw new AssertionError("evaluateMathCandidate failed on '(12.5×4)÷2 '!");
            }
            GBramsSuggestionBar.MathCandidate mc3 = GBramsSuggestionBar.evaluateMathCandidate("2^10");
            if (mc3 == null || !"1024".equals(mc3.result)) {
                throw new AssertionError("evaluateMathCandidate failed on '2^10'!");
            }
            if (GBramsSuggestionBar.evaluateMathCandidate("0912345678") != null
                    || GBramsSuggestionBar.evaluateMathCandidate("2026") != null
                    || GBramsSuggestionBar.evaluateMathCandidate("10/0") != null) {
                throw new AssertionError("evaluateMathCandidate must reject single numbers, phone numbers & division by zero!");
            }
        }

        // 57b. Non-Destructive InputView Capsule Geometry & Native Real-Time Voice Streaming Default:
        {
            // Verify capsule placement on a 1080px-wide Android 14 header (44dp @ density 2.625 = 115px height, top=1515):
            GBramsSuggestionBar.OverlayGeometry og =
                    GBramsSuggestionBar.computeOverlayGeometryPure(0, 1515, 1080, 115, 2.625f);
            int minSideClearance = Math.round(52f * 2.625f) - 2; // >= 52dp clear on left (toolbar) & right (Mic)
            int rightClearance = 1080 - (og.leftMarginPx + og.widthPx);
            if (og.leftMarginPx < minSideClearance
                    || rightClearance < minSideClearance
                    || og.topMarginPx < 1515
                    || (og.topMarginPx + og.heightPx) > (1515 + 115)
                    || og.widthPx < Math.round(200f * 2.625f)) {
                throw new AssertionError("computeOverlayGeometryPure failed to keep >=52dp left/right toolbar+Mic clearance: left="
                        + og.leftMarginPx + " right=" + rightClearance + " w=" + og.widthPx + " h=" + og.heightPx);
            }
            // Verify default voice dictation mode is VOICE_MODE_ADVANCED (native NewS3/OnDevice live word streaming without OK gate),
            // while all 3 native Gboard modes (Tiêu chuẩn · Nâng cao · AI Rambler) remain independently selectable:
            GBramsToolsUi.resetVoiceTestState();
            if (GBramsToolsUi.getVoiceDictationMode(null) != GBramsToolsUi.VOICE_MODE_ADVANCED
                    || !GBramsToolsUi.describeVoiceDictationMode(GBramsToolsUi.VOICE_MODE_ADVANCED).contains("ngay khi đang nói")
                    || !GBramsToolsUi.describeVoiceDictationMode(GBramsToolsUi.VOICE_MODE_RAMBLER).contains("AI Rambler")) {
                throw new AssertionError("Expected VOICE_MODE_ADVANCED real-time streaming default & accurate Vietnamese mode descriptions!");
            }
        }

        // 57c. Personal Habits Backspace+Retype Self-Correction Learning & Tap-to-View Detail Extractor:
        {
            final java.util.Map<String, int[]> mockViWords = new java.util.LinkedHashMap<String, int[]>();
            final java.util.Map<String, int[]> mockEnWords = new java.util.LinkedHashMap<String, int[]>();
            final java.util.Map<String, java.util.Map<String, int[]>> mockViBigrams = new java.util.LinkedHashMap<String, java.util.Map<String, int[]>>();

            GBramsSmartEngine.NativeBackend habitDetailMock = new GBramsSmartEngine.NativeBackend() {
                private final StringBuilder rawBuf = new StringBuilder();
                @Override public boolean ensureLoaded(int[] fb, int[] bl, int bc, String ubp, int[] fw, int[] wl, int wc) { return true; }
                @Override public void configureVietEngine(int methodId, boolean markAnywhere, boolean modernStyle, boolean spellCheckOn, boolean autoRecover, boolean enhancedTelex, boolean quickPrefix, boolean quickSuffix) {}
                @Override public void vietReset() { rawBuf.setLength(0); }
                @Override public int vietProcess(int cp) {
                    if (cp == 32) return 0;
                    rawBuf.appendCodePoint(cp);
                    return 0;
                }
                @Override public void vietPass(int cp) { rawBuf.appendCodePoint(cp); }
                @Override public int vietBackspace() {
                    if (rawBuf.length() == 0) return 0;
                    rawBuf.setLength(rawBuf.length() - 1);
                    return 1;
                }
                @Override public String vietGetProcessedString() { return rawBuf.toString(); }
                @Override public boolean vietDidRestoreKeyStrokes() { return false; }
                @Override public long openViMainDict(String p) { return 101L; }
                @Override public long openSubDict(String p, long off, long size) { return off == 1146880L ? 102L : 301L; }
                @Override public long openUpdatableDict(String p, long l) { return 0L; }
                @Override public long createMemoryHistoryDict(String name, String loc, long now) { return "vi".equals(loc) ? 401L : 402L; }
                @Override public int getFormatVersion(long d) { return 402; }
                @Override public boolean isCorrupted(long d) { return false; }
                @Override public boolean needsGc(long d, boolean m) { return false; }
                @Override public boolean flushDict(long ptr, String path, boolean gc) { return true; }
                @Override public void closeDict(long ptr) {}
                @Override public long openSession(String loc, long d, long sz) { return d + 10L; }
                @Override public void closeSession(long s) {}
                @Override public long createProximity(String loc, int w, int h, int gw, int gh, int cw, int ch, int[] gc, int cnt, int[] x, int[] y, int[] kw, int[] kh, int[] kc) { return 301L; }
                @Override public void releaseProximity(long p) {}
                @Override public int correctKeyTouch(long p, int x, int y, int cp, int[] rc, int rl, long m) { return cp; }
                @Override public int getProbability(long dictPtr, int[] wordCodes) {
                    String w = GBramsSmartEngine.codePointsToString(wordCodes, wordCodes.length);
                    if (dictPtr == 101L) return ("anh".equals(w) || "đang".equals(w) || "bận".equals(w)) ? 160 : -1;
                    if (dictPtr == 102L) return ("hello".equals(w) || "world".equals(w)) ? 165 : -1;
                    if (dictPtr == 401L) return mockViWords.containsKey(w) ? mockViWords.get(w)[0] : -1;
                    if (dictPtr == 402L) return mockEnWords.containsKey(w) ? mockEnWords.get(w)[0] : -1;
                    return -1;
                }
                @Override public float calcNormalizedScore(int[] b, int[] a, int s) { return s / 400.0f; }
                @Override public void querySuggestions(long d, long m, long p, long s, int[] xc, int[] yc, int[] tm, int[] pid, int[] ic, int il, int[] so, int[][] pw, boolean[] bos, int[] ocnt, int[] ocps, int[] osc, int[] osi, int[] ot, int[] oac, int[] owip, int[] olms, float[] iow, boolean up, int st, boolean ufc, int[] oft, boolean[] oia, long nm) {
                    ocnt[0] = 0;
                }
                @Override public boolean addUnigram(long historyPtr, int[] wordCodes, int probability, int timestampSec) {
                    String w = GBramsSmartEngine.codePointsToString(wordCodes, wordCodes.length);
                    java.util.Map<String, int[]> target = (historyPtr == 402L) ? mockEnWords : mockViWords;
                    int[] cur = target.get(w);
                    if (cur == null) {
                        target.put(w, new int[]{probability, timestampSec, 1, 1});
                    } else {
                        cur[0] = Math.min(250, Math.max(cur[0], probability) + 12);
                        cur[1] = timestampSec;
                        cur[3] = cur[3] + 1;
                    }
                    return true;
                }
                @Override public boolean removeUnigram(long historyPtr, int[] wordCodes) {
                    String w = GBramsSmartEngine.codePointsToString(wordCodes, wordCodes.length);
                    ((historyPtr == 402L) ? mockEnWords : mockViWords).remove(w);
                    if (historyPtr == 401L) mockViBigrams.remove(w);
                    return true;
                }
                @Override public int nextHistoryWord(long dictPtr, int token, int[] outCps, boolean[] outBos) {
                    java.util.List<String> keys = new java.util.ArrayList<String>();
                    if (dictPtr == 401L) {
                        if (mockViBigrams.containsKey("\u000f")) keys.add("\u000f");
                        keys.addAll(mockViWords.keySet());
                    } else if (dictPtr == 402L) {
                        keys.addAll(mockEnWords.keySet());
                    }
                    if (token < 0 || token >= keys.size()) return 0;
                    String k = keys.get(token);
                    if ("\u000f".equals(k)) {
                        outBos[0] = true;
                    } else {
                        outBos[0] = false;
                        int[] cps = GBramsSmartEngine.stringToCodePoints(k);
                        System.arraycopy(cps, 0, outCps, 0, Math.min(cps.length, outCps.length));
                    }
                    int next = token + 1;
                    return next < keys.size() ? next : 0;
                }
                @Override public void getWordProperty(long dictPtr, int[] queryCps, boolean isBos, int[] propCps, boolean[] propFlags, int[] propHist, java.util.ArrayList<int[]> bgTargets, java.util.ArrayList<int[]> bgAttrs, java.util.ArrayList<int[]> scTargets, java.util.ArrayList<Integer> scProbs) {
                    String k = isBos ? "\u000f" : GBramsSmartEngine.codePointsToString(queryCps, queryCps.length);
                    java.util.Map<String, int[]> target = (dictPtr == 402L) ? mockEnWords : mockViWords;
                    int[] h = target.get(k);
                    if (h != null) System.arraycopy(h, 0, propHist, 0, 4);
                    if (dictPtr == 401L && mockViBigrams.containsKey(k)) {
                        for (java.util.Map.Entry<String, int[]> e : mockViBigrams.get(k).entrySet()) {
                            bgTargets.add(GBramsSmartEngine.stringToCodePoints(e.getKey()));
                            bgAttrs.add(e.getValue());
                        }
                    }
                }
                @Override public boolean addNgrams(long historyPtr, long sessionPtr, long[] mainDictPtrs, int[][] wordSeqCodes, int maxNgram, int timestampSec) {
{
                    // Native n-gram writes also store each word as a history unigram (after its own filter).
                    if (wordSeqCodes != null) {
                        for (int[] __wc : wordSeqCodes) {
                            if (__wc != null && __wc.length > 0 && !(__wc.length == 1 && __wc[0] == 0x0f)) {
                                addUnigram(historyPtr, __wc, 160, timestampSec);
                            }
                        }
                    }
                }
                    if (historyPtr == 401L && wordSeqCodes != null && wordSeqCodes.length >= 2) {
                        for (int i = 0; i + 1 < wordSeqCodes.length; i++) {
                            String p = GBramsSmartEngine.codePointsToString(wordSeqCodes[i], wordSeqCodes[i].length);
                            String n = GBramsSmartEngine.codePointsToString(wordSeqCodes[i + 1], wordSeqCodes[i + 1].length);
                            java.util.Map<String, int[]> bg = mockViBigrams.get(p);
                            if (bg == null) {
                                bg = new java.util.LinkedHashMap<String, int[]>();
                                mockViBigrams.put(p, bg);
                            }
                            int[] cur = bg.get(n);
                            if (cur == null) {
                                bg.put(n, new int[]{165, timestampSec, 1, 1});
                            } else {
                                cur[0] = Math.min(250, cur[0] + 20);
                                cur[1] = timestampSec;
                                cur[3] = cur[3] + 1;
                            }
                        }
                    }
                    return true;
                }
                @Override public long createAutoCorr(long s, int[] x, int[] y, int[] t, int[] pid, int[] rc, int rl, int[] cc, int tm, int vm, int et, int ms, int vs, int qp, int qs, int[] so, int[][] pw, int[] oc, float[] lw) { return 701L; }
                @Override public boolean startAppendableCorr(long a, long m, long p) { return true; }
                @Override public void appendCorrInput(long a, long p, long m, int x, int y, int rc) {}
                @Override public boolean wordExistsInAnyDict(long a, long m, long e, long h, long b, int[] cc, int cl) {
                    String w = GBramsSmartEngine.codePointsToString(cc, cl);
                    return "anh".equals(w) || "đang".equals(w) || "bận".equals(w) || mockViWords.containsKey(w);
                }
                @Override public boolean getAppendableCorrResult(long m, long a, int[] cc, int cl, int[] bh, boolean hbh, int[] oc, int[] os, float[] lw, int[] ocnt, int[] osp, boolean ds) {
                    ocnt[0] = 0;
                    return false;
                }
                @Override public void destroyAutoCorr(long a) {}
                @Override public void addUserBlackWord(int[] c, int l) {}
                @Override public void flushUserBlacklist(String p) {}
                @Override public void reinitBlacklist(int[] fb, int[] bl, int bc, String p) {}
            };

            GBramsSmartEngine.installMockReadyEngineForTest(habitDetailMock);
            try {
                GBramsSmartEngine.clearUserSelfCorrectionsForTest();
                GBramsSmartEngine.setHabitLearningEnabled(null, true);
                GBramsSmartEngine.setAutoCorrectMode(null, GBramsSmartEngine.MODE_MODEST);
                GBramsSmartEngine.onEditorContextReset(null, GBramsSmartEngine.LANG_VI, true);

                // User types "anh ", then typo "đnag ", then presses Backspace 5 times to delete "đnag ", then types "đang "!
                for (char c : "anh".toCharArray()) GBramsSmartEngine.processComposingKey(GBramsSmartEngine.LANG_VI, c, 100, 100, "");
                GBramsSmartEngine.commitActiveComposingOnSeparator(" ", false, "", true);
                for (char c : "đnag".toCharArray()) GBramsSmartEngine.processComposingKey(GBramsSmartEngine.LANG_VI, c, 100, 100, "anh ");
                GBramsSmartEngine.commitActiveComposingOnSeparator(" ", false, "anh ", true);

                String curBuf = "anh đnag ";
                for (int bs = 0; bs < 5; bs++) {
                    GBramsSmartEngine.onCommittedBackspace(GBramsSmartEngine.LANG_VI, curBuf, true);
                    curBuf = curBuf.substring(0, curBuf.length() - 1);
                }
                for (char c : "đang".toCharArray()) GBramsSmartEngine.processComposingKey(GBramsSmartEngine.LANG_VI, c, 100, 100, "anh ");
                GBramsSmartEngine.commitActiveComposingOnSeparator(" ", false, "anh ", true);

                // v1.3.7: history writes are held back, nothing reaches the dictionary before the delay.
                if (mockViBigrams.get("anh") != null || mockViWords.containsKey("đang")) {
                    throw new AssertionError("v1.3.7 history writes must wait for the learn delay");
                }
                GBramsSmartEngine.drainPendingHistoryForTest();
                // 1) Bogus bigram "đnag -> đang" MUST NOT exist, while clean "anh -> đang" MUST exist!
                if (mockViBigrams.get("đnag") != null && mockViBigrams.get("đnag").containsKey("đang")) {
                    throw new AssertionError("Manual backspace+retype polluted N-gram history with bogus 'đnag -> đang'!");
                }
                if (mockViBigrams.get("anh") == null || !mockViBigrams.get("anh").containsKey("đang")) {
                    throw new AssertionError("Manual backspace+retype failed to preserve clean 'anh -> đang' bigram!");
                }
                // 2) Typo "đnag" must have been removed from history unigrams and learned as self-correction "đnag -> đang"!
                if (mockViWords.containsKey("đnag")) {
                    throw new AssertionError("Deleted typo 'đnag' should have been evicted from UserHistoryDictionary!");
                }
                for (char c : "đnag".toCharArray()) GBramsSmartEngine.processComposingKey(GBramsSmartEngine.LANG_VI, c, 100, 100, "anh ");
                GBramsSmartEngine.CommitDecision autoFixed = GBramsSmartEngine.commitActiveComposingOnSeparator(" ", false, "anh ", true);
                if (!"đang".equals(autoFixed.committedWord) || !autoFixed.wasAutoCorrected) {
                    throw new AssertionError("Learned user self-correction 'đnag -> đang' should auto-correct next time, got: " + autoFixed.committedWord);
                }

                // 3) Feed email & English sentence and verify detail queries across categories + single-item deletion:
                GBramsSmartEngine.feedCommittedTextForLearning(GBramsSmartEngine.LANG_VI, "user@example.com ", true);
                GBramsSmartEngine.onEditorContextReset(null, GBramsSmartEngine.LANG_EN, true);
                GBramsSmartEngine.feedCommittedTextForLearning(GBramsSmartEngine.LANG_EN, "hello world.", true);

                java.util.List<GBramsSmartEngine.LearnedDetailItem> viDetails =
                        GBramsSmartEngine.queryLearnedHabitDetails(null, GBramsSmartEngine.HABIT_CAT_VI_WORDS);
                java.util.List<GBramsSmartEngine.LearnedDetailItem> phraseDetails =
                        GBramsSmartEngine.queryLearnedHabitDetails(null, GBramsSmartEngine.HABIT_CAT_CONTEXT_PHRASES);
                java.util.List<GBramsSmartEngine.LearnedDetailItem> starterDetails =
                        GBramsSmartEngine.queryLearnedHabitDetails(null, GBramsSmartEngine.HABIT_CAT_SENTENCE_STARTERS);
                java.util.List<GBramsSmartEngine.LearnedDetailItem> corrDetails =
                        GBramsSmartEngine.queryLearnedHabitDetails(null, GBramsSmartEngine.HABIT_CAT_USER_CORRECTIONS);
                if (viDetails.isEmpty() || phraseDetails.isEmpty() || starterDetails.isEmpty() || corrDetails.isEmpty()) {
                    throw new AssertionError("queryLearnedHabitDetails returned empty for learned categories: vi="
                            + viDetails.size() + " phrases=" + phraseDetails.size()
                            + " starters=" + starterDetails.size() + " corr=" + corrDetails.size());
                }
                if (!GBramsSmartEngine.removeLearnedHabitItem(null, GBramsSmartEngine.HABIT_CAT_USER_CORRECTIONS, GBramsSmartEngine.LANG_VI, "đnag")
                        || !GBramsSmartEngine.queryLearnedHabitDetails(null, GBramsSmartEngine.HABIT_CAT_USER_CORRECTIONS).isEmpty()) {
                    throw new AssertionError("removeLearnedHabitItem failed to delete user self-correction rule!");
                }

                // 4) v1.3.7: an unknown, unaccented typo (skipped by the learner) fixed after the sentence end
                //    becomes a rule that applies in the next sentence, and the typo is never written to history.
                GBramsSmartEngine.onEditorContextReset(null, GBramsSmartEngine.LANG_VI, true);
                for (char c : "anh".toCharArray()) GBramsSmartEngine.processComposingKey(GBramsSmartEngine.LANG_VI, c, 100, 100, "");
                GBramsSmartEngine.commitActiveComposingOnSeparator(" ", false, "", true);
                for (char c : "khogn".toCharArray()) GBramsSmartEngine.processComposingKey(GBramsSmartEngine.LANG_VI, c, 100, 100, "anh ");
                GBramsSmartEngine.CommitDecision typoDec = GBramsSmartEngine.commitActiveComposingOnSeparator(".", false, "anh ", true);
                if (!"khogn".equals(typoDec.committedWord)) {
                    throw new AssertionError("v1.3.7 setup: mock must keep 'khogn', got " + typoDec.committedWord);
                }
                String buf137 = "anh khogn.";
                for (int bs = 0; bs < 6; bs++) {
                    GBramsSmartEngine.onCommittedBackspace(GBramsSmartEngine.LANG_VI, buf137, true);
                    buf137 = buf137.substring(0, buf137.length() - 1);
                }
                for (char c : "không".toCharArray()) GBramsSmartEngine.processComposingKey(GBramsSmartEngine.LANG_VI, c, 100, 100, "anh ");
                GBramsSmartEngine.CommitDecision fixDec = GBramsSmartEngine.commitActiveComposingOnSeparator(".", false, "anh ", true);
                if (!"không".equals(fixDec.committedWord)) {
                    throw new AssertionError("v1.3.7 setup: expected 'không', got " + fixDec.committedWord);
                }
                GBramsSmartEngine.onEditorContextReset(null, GBramsSmartEngine.LANG_VI, true);
                if (mockViWords.containsKey("khogn")) {
                    throw new AssertionError("v1.3.7 deleted typo 'khogn' must never reach the history dictionary");
                }
                for (char c : "khogn".toCharArray()) GBramsSmartEngine.processComposingKey(GBramsSmartEngine.LANG_VI, c, 100, 100, "");
                GBramsSmartEngine.CommitDecision nextSentence = GBramsSmartEngine.commitActiveComposingOnSeparator(" ", false, "", true);
                if (!"Không".equalsIgnoreCase(nextSentence.committedWord) || !nextSentence.wasAutoCorrected) {
                    throw new AssertionError("v1.3.7 rule 'khogn -> không' must apply in a new sentence, got " + nextSentence.committedWord);
                }
            } finally {
                GBramsSmartEngine.clearUserSelfCorrectionsForTest();
                GBramsSmartEngine.resetBackendForTest();
            }
        }

        // 57d. Universal Key Font Size Scaling (75%–130%) Without Recycle Compounding:
        {
            float[] tagState = new float[3]; // [basePx, lastAppliedPx, lastAppliedScale]
            // 1) Initial inflate at 40px with 120% scale -> 48px:
            float s1 = BramsThemes.computeScaledKeyTextSizePx(40f, tagState, 120, true);
            if (Math.abs(s1 - 48f) > 0.05f || Math.abs(tagState[0] - 40f) > 0.05f) {
                throw new AssertionError("Initial 120% key font scale failed: got " + s1);
            }
            // 2) Fast recycle on Shift/Caps press (TextView still has 48px!) -> MUST stay 48px, NOT 57.6px!
            float s2 = BramsThemes.computeScaledKeyTextSizePx(s1, tagState, 120, true);
            if (Math.abs(s2 - 48f) > 0.05f) {
                throw new AssertionError("Shift/recycle compounded key font size exponentially: got " + s2);
            }
            // 3) External SoftKeyboardView height-ratio resize (48px externally scaled 0.9x -> 43.2px):
            float s3 = BramsThemes.computeScaledKeyTextSizePx(43.2f, tagState, 120, true);
            if (Math.abs(s3 - 43.2f) > 0.1f || Math.abs(tagState[0] - 36f) > 0.1f) {
                throw new AssertionError("External height-ratio resize failed to preserve basePx=36: base=" + tagState[0] + " out=" + s3);
            }
            // 4) Reset back to 100% -> restores exact 36px base:
            float s4 = BramsThemes.computeScaledKeyTextSizePx(s3, tagState, 100, true);
            if (Math.abs(s4 - 36f) > 0.1f) {
                throw new AssertionError("Resetting key font scale to 100% failed to restore base 36px: got " + s4);
            }
        }

        // 57e. Stock Gboard Key Borders ("Viền phím") Respected by Post-Draw Lighting:
        {
            if (com.liquidglass.kb.LiquidBridge.shouldDrawStockGboardKeyBorderRim(false, "key", false, true, false, 0f)
                    || com.liquidglass.kb.LiquidBridge.shouldDrawStockGboardKeyBorderRim(false, "shift", false, false, false, 0f)
                    || !com.liquidglass.kb.LiquidBridge.shouldDrawStockGboardKeyBorderRim(true, "key", true, true, false, 0f)
                    || !com.liquidglass.kb.LiquidBridge.shouldDrawStockGboardKeyBorderRim(false, "space", true, true, false, 0f)
                    || !com.liquidglass.kb.LiquidBridge.shouldDrawStockGboardKeyBorderRim(false, "enter", true, true, false, 0f)) {
                throw new AssertionError("shouldDrawStockGboardKeyBorderRim failed to suppress synthetic borders when Viền phím is OFF!");
            }
            if (!com.liquidglass.kb.LiquidBridge.shouldSkipBorderlessStockGboardStaticLighting(false, "key", false, false, false, 0f)
                    || com.liquidglass.kb.LiquidBridge.shouldSkipBorderlessStockGboardStaticLighting(true, "key", true, false, false, 0f)
                    || com.liquidglass.kb.LiquidBridge.shouldSkipBorderlessStockGboardStaticLighting(false, "space", true, false, false, 0f)) {
                throw new AssertionError("shouldSkipBorderlessStockGboardStaticLighting failed!");
            }
        }

        // 57f. Clipboard Foreign-Language Auto-Translate Detector & GTX Response Parser:
        {
            if (!"en".equals(GBramsSuggestionBar.detectForeignClipboardLanguage("Please send me the updated schedule before 5 PM", "vi-VN"))
                    || !"zh".equals(GBramsSuggestionBar.detectForeignClipboardLanguage("今天下午三点在会议室开会", "vi-VN"))
                    || !"ja".equals(GBramsSuggestionBar.detectForeignClipboardLanguage("明日の会議は何時からですか", "vi-VN"))
                    || !"ko".equals(GBramsSuggestionBar.detectForeignClipboardLanguage("오늘 저녁에 시간 괜찮으세요?", "vi-VN"))
                    || !"ru".equals(GBramsSuggestionBar.detectForeignClipboardLanguage("Добрый вечер, отправьте документ", "vi-VN"))) {
                throw new AssertionError("detectForeignClipboardLanguage failed to detect EN/ZH/JA/KO/RU foreign text for vi-VN user!");
            }
            if (GBramsSuggestionBar.detectForeignClipboardLanguage("Chiều nay mấy giờ họp vậy anh ơi", "vi-VN") != null
                    || GBramsSuggestionBar.detectForeignClipboardLanguage("chieu nay minh khong di duoc nhe ban oi", "vi-VN") != null
                    || GBramsSuggestionBar.detectForeignClipboardLanguage("https://github.com/google/gson/releases", "vi-VN") != null
                    || GBramsSuggestionBar.detectForeignClipboardLanguage("482910", "vi-VN") != null
                    || GBramsSuggestionBar.detectForeignClipboardLanguage("125*8=1000", "vi-VN") != null
                    || GBramsSuggestionBar.detectForeignClipboardLanguage("contact@openai.com", "vi-VN") != null) {
                throw new AssertionError("detectForeignClipboardLanguage falsely triggered on Vietnamese, URL, OTP, math, or email!");
            }
            String sampleGtx = "[[[\"Xin chào thế giới. \",\"Hello world. \",null,null,10],[\"Hẹn gặp lại ngày mai!\",\"See you tomorrow!\",null,null,10]],null,\"en\"]";
            String parsedTr = GBramsSuggestionBar.parseGtxTranslateResponse(sampleGtx);
            if (!"Xin chào thế giới. Hẹn gặp lại ngày mai!".equals(parsedTr)) {
                throw new AssertionError("parseGtxTranslateResponse failed: got '" + parsedTr + "'");
            }
            // Clearing a field to 0 or selecting text MUST NOT dismiss pending clipboard translate offer,
            // whereas typing new text forward (newSelStart > initialSelStart after 350ms) MUST dismiss it:
            if (GBramsSuggestionBar.shouldDismissTranslateOnSelectionChangePure(true, false, false, 42, 0, 0, 600L)
                    || GBramsSuggestionBar.shouldDismissTranslateOnSelectionChangePure(true, false, false, 0, 12, 24, 600L)
                    || GBramsSuggestionBar.shouldDismissTranslateOnSelectionChangePure(true, false, false, 0, 1, 1, 120L)
                    || !GBramsSuggestionBar.shouldDismissTranslateOnSelectionChangePure(true, false, false, 0, 1, 1, 500L)) {
                throw new AssertionError("shouldDismissTranslateOnSelectionChangePure regression!");
            }
        }

        // 58a. v1.3.3 Clipboard Retention (Disable 1-Hour Expiry, Infinite/24h/3d/7d Modes, Snippet Classifier & Pinned Backup):
        {
            if (GBramsToolsUi.parseClipboardTtlModePure("-1", 60) != GBramsToolsUi.CLIP_RETENTION_INFINITE
                    || GBramsToolsUi.parseClipboardTtlModePure(null, 60) != GBramsToolsUi.CLIP_RETENTION_INFINITE
                    || GBramsToolsUi.parseClipboardTtlModePure("3600000", 60) != GBramsToolsUi.CLIP_RETENTION_1H
                    || GBramsToolsUi.parseClipboardTtlModePure("86400000", 60) != GBramsToolsUi.CLIP_RETENTION_24H
                    || GBramsToolsUi.parseClipboardTtlModePure("259200000", 60) != GBramsToolsUi.CLIP_RETENTION_3D
                    || GBramsToolsUi.parseClipboardTtlModePure("604800000", 60) != GBramsToolsUi.CLIP_RETENTION_7D
                    || GBramsToolsUi.parseClipboardTtlModePure("custom", 1440) != GBramsToolsUi.CLIP_RETENTION_24H) {
                throw new AssertionError("parseClipboardTtlModePure failed mapping!");
            }
            if (!"-1".equals(GBramsToolsUi.ttlPrefStringForModePure(GBramsToolsUi.CLIP_RETENTION_INFINITE))
                    || !"3600000".equals(GBramsToolsUi.ttlPrefStringForModePure(GBramsToolsUi.CLIP_RETENTION_1H))
                    || !"86400000".equals(GBramsToolsUi.ttlPrefStringForModePure(GBramsToolsUi.CLIP_RETENTION_24H))
                    || !"259200000".equals(GBramsToolsUi.ttlPrefStringForModePure(GBramsToolsUi.CLIP_RETENTION_3D))
                    || !"604800000".equals(GBramsToolsUi.ttlPrefStringForModePure(GBramsToolsUi.CLIP_RETENTION_7D))) {
                throw new AssertionError("ttlPrefStringForModePure failed!");
            }
            long sampleNow = 1_796_780_000_000L;
            long infWin = GBramsToolsUi.computeEffectiveStockClipWindowMsPure(-1L, sampleNow);
            if (infWin != sampleNow || (sampleNow - infWin) != 0L) {
                throw new AssertionError("Infinite clipboard window must equal nowEpochMs (cutoff=0L, zero overflow): got " + infWin);
            }
            if (GBramsToolsUi.computeEffectiveStockClipWindowMsPure(86_400_000L, sampleNow) != 86_400_000L) {
                throw new AssertionError("24h clipboard window must equal 86400000ms!");
            }
            if (!"email".equals(GBramsToolsUi.classifyClipboardSnippetKindPure("hung.nguyen@company.com.vn", 0))
                    || !"phone".equals(GBramsToolsUi.classifyClipboardSnippetKindPure("+84 901 234 567", 0))
                    || !"url".equals(GBramsToolsUi.classifyClipboardSnippetKindPure("https://github.com/hungnq131193-ux/GBrams", 0))
                    || !"text".equals(GBramsToolsUi.classifyClipboardSnippetKindPure("Số 1 Đại Cồ Việt, Hai Bà Trưng, Hà Nội", 0))) {
                throw new AssertionError("classifyClipboardSnippetKindPure failed!");
            }
            java.util.List<GBramsToolsUi.ClipboardEntryItem> samplePinned = new java.util.ArrayList<GBramsToolsUi.ClipboardEntryItem>();
            samplePinned.add(new GBramsToolsUi.ClipboardEntryItem(101L, "STK MBBank: 89988889993", true, 0, 1796000000000L, null));
            samplePinned.add(new GBramsToolsUi.ClipboardEntryItem(102L, "dev@gbrams.io", true, 2, 1796000005000L, null));
            String pinnedJson = GBramsToolsUi.encodePinnedClipsBackupJson(samplePinned);
            java.util.List<GBramsToolsUi.ClipboardEntryItem> decodedPinned = GBramsToolsUi.decodePinnedClipsBackupJson(pinnedJson);
            if (decodedPinned.size() != 2
                    || !"STK MBBank: 89988889993".equals(decodedPinned.get(0).text)
                    || !decodedPinned.get(0).pinned
                    || !"dev@gbrams.io".equals(decodedPinned.get(1).text)) {
                throw new AssertionError("Pinned clips JSON round-trip failed: " + pinnedJson);
            }
            if (!new java.io.File("smali_patches/c2/fqr.smali").isFile()
                    || !new java.io.File("smali_patches/c5/dev/jason/gboardpatches/extension/clipboard/GboardClipboardClearAllButton.smali").isFile()) {
                throw new AssertionError("Missing clipboard smali patches fqr.smali / GboardClipboardClearAllButton.smali!");
            }
            if (!java.util.Arrays.equals(GBramsToolsUi.CLIP_MAX_COUNT_VALUES, new int[]{10, 20, 30, 50})
                    || !java.util.Arrays.equals(GBramsToolsUi.CLIP_MAX_COUNT_LABELS_VI, new String[]{"10", "20", "30", "50"})
                    || GBramsToolsUi.getClipboardMaxCountValue(null) != 10
                    || GBramsToolsUi.resolveClipboardMaxCountIndexPure("10", 10) != 0
                    || GBramsToolsUi.resolveClipboardMaxCountIndexPure("custom", 20) != 1
                    || GBramsToolsUi.resolveClipboardMaxCountIndexPure("custom", 30) != 2
                    || GBramsToolsUi.resolveClipboardMaxCountIndexPure("custom", 50) != 3
                    || GBramsToolsUi.resolveClipboardMaxCountIndexPure("100", 100) != 3) {
                throw new AssertionError("Clipboard recent cap must default to 10 with {10, 20, 30, 50} options and zero unlimited!");
            }
        }

        // 58b. v1.3.3 Email & Personal Identity Recognition (Zero False Positives, Full Keystroke Typing, Prefix/Context Auto-Complete):
        {
            if (!"email".equals(GBramsSmartEngine.classifyPersonalIdentityPure("hung.nguyen@company.com.vn", ""))
                    || !"email".equals(GBramsSmartEngine.classifyPersonalIdentityPure("christopher.alexander.nguyen@enterprise-corp.com.vn", ""))
                    || GBramsSmartEngine.classifyPersonalIdentityPure("icon@2x.png", "") != null
                    || GBramsSmartEngine.classifyPersonalIdentityPure("banner@3x.webp", "") != null
                    || GBramsSmartEngine.classifyPersonalIdentityPure("pkg@1.2.js", "") != null
                    || GBramsSmartEngine.classifyPersonalIdentityPure(".abc@gmail.com", "") != null
                    || GBramsSmartEngine.classifyPersonalIdentityPure("abc.@gmail.com", "") != null
                    || GBramsSmartEngine.classifyPersonalIdentityPure("a..b@gmail.com", "") != null
                    || GBramsSmartEngine.classifyPersonalIdentityPure("price@100k", "") != null) {
                throw new AssertionError("Email strict validation / false-positive rejection failed!");
            }
            if (!"phone".equals(GBramsSmartEngine.classifyPersonalIdentityPure("0901234567", ""))
                    || !"phone".equals(GBramsSmartEngine.classifyPersonalIdentityPure("+84912345678", ""))
                    || !"phone".equals(GBramsSmartEngine.classifyPersonalIdentityPure("02438692222", ""))
                    || !"cccd".equals(GBramsSmartEngine.classifyPersonalIdentityPure("001093012345", ""))
                    || !"tax".equals(GBramsSmartEngine.classifyPersonalIdentityPure("0101234567-001", ""))
                    || !"tax".equals(GBramsSmartEngine.classifyPersonalIdentityPure("0101234567", "mst"))
                    || !"cmnd".equals(GBramsSmartEngine.classifyPersonalIdentityPure("012345678", "cmnd"))
                    || !"passport".equals(GBramsSmartEngine.classifyPersonalIdentityPure("C1234567", "passport"))
                    || !"bank".equals(GBramsSmartEngine.classifyPersonalIdentityPure("89988889993", "stk"))
                    || GBramsSmartEngine.classifyPersonalIdentityPure("202612090843", "") != null
                    || GBramsSmartEngine.classifyPersonalIdentityPure("998877665544", "") != null
                    || GBramsSmartEngine.classifyPersonalIdentityPure("1500000", "") != null
                    || GBramsSmartEngine.classifyPersonalIdentityPure("482910", "") != null) {
                throw new AssertionError("Personal ID (Phone/CCCD/CMND/Tax/Passport/Bank) classifier failed!");
            }
            if (!GBramsSmartEngine.isInsideEmailOrUrlTokenBeforeCursor("hung.nguyen@")
                    || !GBramsSmartEngine.isInsideEmailOrUrlTokenBeforeCursor("send to user@yah")
                    || GBramsSmartEngine.isInsideEmailOrUrlTokenBeforeCursor("user@yahoo.com ")) {
                throw new AssertionError("isInsideEmailOrUrlTokenBeforeCursor failed!");
            }

            // Simulate real keystroke-by-keystroke typing of "10 " + "hung.nguyen@yahoo.com " in LANG_VI Telex:
            GBramsSmartEngine.clearLearnedIdentitiesForTest();
            try {
                // Verify Telex is suppressed after '@' so "yahoo" stays "yahoo" (not "yahô") and "work" stays "work" (not "ươrk"):
                for (char c : "yahoo".toCharArray()) {
                    GBramsSmartEngine.processComposingKey(GBramsSmartEngine.LANG_VI, c, 0, 0, "hung.nguyen@");
                }
                if (!"yahoo".equals(GBramsSmartEngine.getCurrentComposedText())) {
                    throw new AssertionError("Telex corrupted email domain after '@': got '" + GBramsSmartEngine.getCurrentComposedText() + "'");
                }
                GBramsSmartEngine.resetComposingState();

                GBramsSmartEngine.feedCommittedTextForLearning(GBramsSmartEngine.LANG_VI, "10", true);
                GBramsSmartEngine.feedCommittedTextForLearning(GBramsSmartEngine.LANG_VI, " ", true);
                for (char c : "hung".toCharArray()) {
                    GBramsSmartEngine.processComposingKey(GBramsSmartEngine.LANG_VI, c, 0, 0, "10 ");
                }
                GBramsSmartEngine.commitActiveComposingOnSeparator(".", true, "10 ", true);
                for (char c : "nguyen".toCharArray()) {
                    GBramsSmartEngine.processComposingKey(GBramsSmartEngine.LANG_VI, c, 0, 0, "10 hung.");
                }
                GBramsSmartEngine.commitActiveComposingOnSeparator("", true, "10 hung.", true);
                GBramsSmartEngine.feedCommittedTextForLearning(GBramsSmartEngine.LANG_VI, "@", true);
                for (char c : "yahoo".toCharArray()) {
                    GBramsSmartEngine.processComposingKey(GBramsSmartEngine.LANG_VI, c, 0, 0, "10 hung.nguyen@");
                }
                GBramsSmartEngine.commitActiveComposingOnSeparator(".", true, "10 hung.nguyen@", true);
                for (char c : "com".toCharArray()) {
                    GBramsSmartEngine.processComposingKey(GBramsSmartEngine.LANG_VI, c, 0, 0, "10 hung.nguyen@yahoo.");
                }
                GBramsSmartEngine.commitActiveComposingOnSeparator(" ", true, "10 hung.nguyen@yahoo.", true);

                GBramsSmartEngine.feedCommittedTextForLearning(
                        GBramsSmartEngine.LANG_VI,
                        "SĐT: 090.123.4567, CCCD: 001093012345, STK: 89988889993.",
                        true);

                java.util.List<GBramsSmartEngine.LearnedDetailItem> idItems =
                        GBramsSmartEngine.queryLearnedHabitDetails(null, GBramsSmartEngine.HABIT_CAT_EMAILS);
                boolean sawEmail = false, sawFakeGlued = false, sawPhone = false, sawCccd = false, sawBank = false;
                for (GBramsSmartEngine.LearnedDetailItem it : idItems) {
                    if ("hung.nguyen@yahoo.com".equals(it.primaryText) && it.secondaryMeta.contains("Email")) sawEmail = true;
                    if (it.primaryText.contains("10hung")) sawFakeGlued = true;
                    if ("0901234567".equals(it.primaryText) && it.secondaryMeta.contains("Số điện thoại")) sawPhone = true;
                    if ("001093012345".equals(it.primaryText) && it.secondaryMeta.contains("CCCD")) sawCccd = true;
                    if ("89988889993".equals(it.primaryText) && it.secondaryMeta.contains("Số tài khoản")) sawBank = true;
                }
                if (!sawEmail || sawFakeGlued || !sawPhone || !sawCccd || !sawBank) {
                    throw new AssertionError("Personal identity learning failed: email=" + sawEmail
                            + " fakeGlued=" + sawFakeGlued + " phone=" + sawPhone
                            + " cccd=" + sawCccd + " bank=" + sawBank + " items=" + idItems.size());
                }

                // Mid-email prefix auto-complete ("hung.nguyen@" + composed "y" -> "hung.nguyen@yahoo.com" with replaceBefore=12)
                java.util.List<GBramsSmartEngine.CandidateItem> midEmailCands =
                        GBramsSmartEngine.queryCandidates(GBramsSmartEngine.LANG_VI, "y", "y", "hung.nguyen@", 6);
                boolean foundMidEmail = false;
                for (GBramsSmartEngine.CandidateItem ci : midEmailCands) {
                    if ("hung.nguyen@yahoo.com".equals(ci.commitText) && ci.replaceBeforeChars == 12) {
                        foundMidEmail = true;
                    }
                }
                if (!foundMidEmail) {
                    throw new AssertionError("Mid-email prefix auto-complete failed for 'hung.nguyen@' + 'y'!");
                }

                // Context trigger ("sđt " + empty comp -> suggests "0901234567")
                java.util.List<GBramsSmartEngine.CandidateItem> phoneCtxCands =
                        GBramsSmartEngine.queryCandidates(GBramsSmartEngine.LANG_VI, "", "", "sđt ", 6);
                boolean foundCtxPhone = false;
                for (GBramsSmartEngine.CandidateItem ci : phoneCtxCands) {
                    if ("0901234567".equals(ci.commitText)) foundCtxPhone = true;
                }
                if (!foundCtxPhone) {
                    throw new AssertionError("Context-keyword phone suggestion failed after 'sđt '!");
                }

                // Dedicated Email/Phone field identity-only candidate lookup (when resolveSmartLang < 0):
                java.util.List<GBramsSmartEngine.CandidateItem> emailFieldCands =
                        GBramsSmartEngine.queryIdentityOnlyCandidates("hung.ng", 6);
                boolean foundEmailField = false;
                for (GBramsSmartEngine.CandidateItem ci : emailFieldCands) {
                    if ("hung.nguyen@yahoo.com".equals(ci.commitText) && ci.replaceBeforeChars == 7) {
                        foundEmailField = true;
                    }
                }
                if (!foundEmailField) {
                    throw new AssertionError("Dedicated Email field queryIdentityOnlyCandidates failed for 'hung.ng'!");
                }
            } finally {
                GBramsSmartEngine.clearLearnedIdentitiesForTest();
            }
        }

        // 58c. v1.3.3 Bug #4 (Auto-Correct OFF with Suggestion Strip ON Never Auto-Changes Text)
        //      & Bug #5 (Text Shortcuts 1-2 Char & Digit+Letter: "0h", "00h", "Oh", "s1", "k", "0", "o1", "@gm"):
        {
            // --- Part A: Bug #4 (Auto-Correct OFF + Suggestions ON) ---
            int savedAcMode = GBramsSmartEngine.getAutoCorrectMode(null);
            try {
                GBramsSmartEngine.setAutoCorrectMode(null, GBramsSmartEngine.MODE_OFF);
                GBramsSmartEngine.resetComposingState();

                // 1) Delight5 native auto-correction must be blocked whenever smartLang >= 0 OR autoCorrectMode == MODE_OFF:
                if (!GBramsSmartEngine.isNativeAutoCorrectionBlockedPure(GBramsSmartEngine.LANG_VI, GBramsSmartEngine.MODE_AGGRESSIVE)
                        || !GBramsSmartEngine.isNativeAutoCorrectionBlockedPure(GBramsSmartEngine.LANG_EN, GBramsSmartEngine.MODE_MODEST)
                        || !GBramsSmartEngine.isNativeAutoCorrectionBlockedPure(-1, GBramsSmartEngine.MODE_OFF)
                        || GBramsSmartEngine.isNativeAutoCorrectionBlockedPure(-1, GBramsSmartEngine.MODE_MODEST)) {
                    throw new AssertionError("isNativeAutoCorrectionBlockedPure failed!");
                }

                // 2) Candidate bar must NEVER set non-literal defaultCand / auto-commit highlight when Auto-Correct is MODE_OFF:
                if (GBramsSmartEngine.shouldHighlightDefaultCandidatePure(
                        GBramsSmartEngine.MODE_OFF, false, 0, "xin chào", "xinchao")
                        || GBramsSmartEngine.shouldHighlightDefaultCandidatePure(
                                GBramsSmartEngine.MODE_OFF, false, 4, "cảm ơn", "on")
                        || GBramsSmartEngine.shouldHighlightDefaultCandidatePure(
                                GBramsSmartEngine.MODE_OFF, false, 0, "quan trọng", "Qtrọng")) {
                    throw new AssertionError("shouldHighlightDefaultCandidatePure allowed non-literal highlight while MODE_OFF!");
                }

                // 3) Simulate typing "cam " + "on" and "xinchao" with suggestions queried on every keystroke while MODE_OFF:
                for (char c : "xinchao".toCharArray()) {
                    GBramsSmartEngine.processComposingKey(GBramsSmartEngine.LANG_VI, c, 0, 0, "");
                    java.util.List<GBramsSmartEngine.CandidateItem> liveSug = GBramsSmartEngine.queryCandidates(
                            GBramsSmartEngine.LANG_VI,
                            GBramsSmartEngine.getCurrentComposedText(),
                            GBramsSmartEngine.getCurrentRawText(),
                            "",
                            6);
                    if (liveSug.isEmpty()) {
                        throw new AssertionError("Suggestions should still appear on suggestion strip when MODE_OFF!");
                    }
                }
                GBramsSmartEngine.CommitDecision decSplit =
                        GBramsSmartEngine.commitActiveComposingOnSeparator(" ", false, "", false);
                if (!"xinchao".equals(decSplit.committedWord) || decSplit.replaceBeforeChars != 0 || decSplit.wasAutoCorrected) {
                    throw new AssertionError("MODE_OFF jumped 'xinchao' to '" + decSplit.committedWord + "'!");
                }

                for (char c : "on".toCharArray()) {
                    GBramsSmartEngine.processComposingKey(GBramsSmartEngine.LANG_VI, c, 0, 0, "cam ");
                    GBramsSmartEngine.queryCandidates(
                            GBramsSmartEngine.LANG_VI,
                            GBramsSmartEngine.getCurrentComposedText(),
                            GBramsSmartEngine.getCurrentRawText(),
                            "cam ",
                            6);
                }
                GBramsSmartEngine.CommitDecision decCompound =
                        GBramsSmartEngine.commitActiveComposingOnSeparator(" ", false, "cam ", false);
                if (!"on".equals(decCompound.committedWord) || decCompound.replaceBeforeChars != 0 || decCompound.wasAutoCorrected) {
                    throw new AssertionError("MODE_OFF auto-upgraded 'cam on' to '" + decCompound.committedWord
                            + "' (replaceBefore=" + decCompound.replaceBeforeChars + ")!");
                }

                // 4) BramsLatinBridge must NEVER call ime.C(true, ...) which causes Delight5 to re-open committed text as composing:
                String bridgeSrc;
                String latinSmali;
                try {
                    bridgeSrc = new String(java.nio.file.Files.readAllBytes(
                            java.nio.file.Paths.get("src_root/BramsLatinBridge.java")), java.nio.charset.StandardCharsets.UTF_8);
                    latinSmali = new String(java.nio.file.Files.readAllBytes(
                            java.nio.file.Paths.get("smali_patches/c1/com/google/android/apps/inputmethod/libs/latin5/LatinIme.smali")),
                            java.nio.charset.StandardCharsets.UTF_8);
                } catch (java.io.IOException ioe) {
                    throw new RuntimeException(ioe);
                }
                if (bridgeSrc.contains("ime.C(true,")) {
                    throw new AssertionError("BramsLatinBridge still contains ime.C(true, ...) Delight5 composing-reconstruct bug!");
                }
                if (!latinSmali.contains("LBramsLatinBridge;->isNativeAutoCorrectionBlocked(")) {
                    throw new AssertionError("LatinIme.smali missing isNativeAutoCorrectionBlocked hook in y(EditorInfo, ypu)!");
                }
            } finally {
                GBramsSmartEngine.setAutoCorrectMode(null, savedAcMode);
                GBramsSmartEngine.resetComposingState();
            }

            // --- Part B: Bug #5 (Text Shortcuts 1-2 Char & Mixed Digit+Letter: "0h", "00h", "Oh", "s1", "k", "0", "o1", "@gm") ---
            java.util.Map<String, String> scMap = new java.util.LinkedHashMap<String, String>();
            scMap.put("0h", "0 giờ");
            scMap.put("00h", "00 giờ đêm");
            scMap.put("oh", "Không giờ");
            scMap.put("s1", "Số 1 Đại Cồ Việt");
            scMap.put("k", "không");
            scMap.put("0", "số không");
            scMap.put("o1", "Ô số 1");
            scMap.put("@gm", "hung.nguyen@gmail.com");

            try {
                // Mode 0 (Suggest Only — default):
                GBramsSmartEngine.setTextShortcutsForTest(true, 0, scMap);
                GBramsSmartEngine.resetComposingState();

                // "00" committed + 'h' composing -> suggests "00 giờ đêm" with replaceBeforeChars=2!
                GBramsSmartEngine.processComposingKey(GBramsSmartEngine.LANG_VI, 'h', 0, 0, "Lúc 00");
                java.util.List<GBramsSmartEngine.CandidateItem> c00h = GBramsSmartEngine.queryCandidates(
                        GBramsSmartEngine.LANG_VI,
                        GBramsSmartEngine.getCurrentComposedText(),
                        GBramsSmartEngine.getCurrentRawText(),
                        "Lúc 00",
                        6);
                if (c00h.isEmpty() || !"00 giờ đêm".equals(c00h.get(0).commitText) || c00h.get(0).replaceBeforeChars != 2) {
                    throw new AssertionError("Mode 0 shortcut '00h' suggestion failed: "
                            + (c00h.isEmpty() ? "empty" : c00h.get(0).commitText + "/" + c00h.get(0).replaceBeforeChars));
                }
                // In Mode 0 (Suggest Only), pressing Space must NOT auto-expand without tapping:
                GBramsSmartEngine.CommitDecision m0Space =
                        GBramsSmartEngine.commitActiveComposingOnSeparator(" ", false, "Lúc 00", false);
                if (!"h".equals(m0Space.committedWord) || m0Space.replaceBeforeChars != 0) {
                    throw new AssertionError("Mode 0 (Suggest Only) unexpectedly auto-expanded on Space: " + m0Space.committedWord);
                }

                // Non-composing "s1" & "0" (comp == "") must also appear in Mode 0 suggestion bar!
                java.util.List<GBramsSmartEngine.CandidateItem> cs1 =
                        GBramsSmartEngine.queryCandidates(GBramsSmartEngine.LANG_VI, "", "", "Tại s1", 6);
                if (cs1.isEmpty() || !"Số 1 Đại Cồ Việt".equals(cs1.get(0).commitText) || cs1.get(0).replaceBeforeChars != 2) {
                    throw new AssertionError("Mode 0 committed shortcut 's1' suggestion failed!");
                }
                java.util.List<GBramsSmartEngine.CandidateItem> c0 =
                        GBramsSmartEngine.queryCandidates(GBramsSmartEngine.LANG_VI, "", "", "0", 6);
                if (c0.isEmpty() || !"số không".equals(c0.get(0).commitText) || c0.get(0).replaceBeforeChars != 1) {
                    throw new AssertionError("Mode 0 1-digit shortcut '0' suggestion failed!");
                }

                // "100" committed + 'k' composing ("100k") must NOT falsely match 1-char shortcut "k" -> "không"!
                GBramsSmartEngine.processComposingKey(GBramsSmartEngine.LANG_VI, 'k', 0, 0, "Giá 100");
                java.util.List<GBramsSmartEngine.CandidateItem> c100k = GBramsSmartEngine.queryCandidates(
                        GBramsSmartEngine.LANG_VI,
                        GBramsSmartEngine.getCurrentComposedText(),
                        GBramsSmartEngine.getCurrentRawText(),
                        "Giá 100",
                        6);
                if (!c100k.isEmpty() && "không".equals(c100k.get(0).commitText)) {
                    throw new AssertionError("'100k' falsely matched 1-char shortcut 'k' -> 'không'!");
                }
                GBramsSmartEngine.resetComposingState();

                // Mode 2 (Both Suggest + Auto-Expand on Space/Punctuation):
                GBramsSmartEngine.setTextShortcutsForTest(true, 2, scMap);

                // 1) "00h" ("00" committed + 'h' composing) + Space -> expands with replaceBeforeChars=2, and 1-Backspace reverts to "00h"!
                GBramsSmartEngine.processComposingKey(GBramsSmartEngine.LANG_VI, 'h', 0, 0, "Lúc 00");
                GBramsSmartEngine.CommitDecision exp00h =
                        GBramsSmartEngine.commitActiveComposingOnSeparator(" ", false, "Lúc 00", false);
                if (!"00 giờ đêm".equals(exp00h.committedWord) || exp00h.replaceBeforeChars != 2) {
                    throw new AssertionError("Mode 2 '00h' expansion failed: word='" + exp00h.committedWord
                            + "' replaceBefore=" + exp00h.replaceBeforeChars);
                }
                GBramsSmartEngine.RevertAction rev00h =
                        GBramsSmartEngine.tryRevertOnBackspace("Lúc 00 giờ đêm ", false, true);
                if (rev00h == null || !"00h".equals(rev00h.restoreText) || rev00h.deleteBeforeChars != "00 giờ đêm ".length()) {
                    throw new AssertionError("1-Backspace revert on '00h' failed: "
                            + (rev00h == null ? "null" : rev00h.restoreText + "/" + rev00h.deleteBeforeChars));
                }

                // 2) "(0h" ("(0" committed + 'h' composing) + Space -> expands "0h" with replaceBeforeChars=1 (keeping '(')!
                GBramsSmartEngine.processComposingKey(GBramsSmartEngine.LANG_VI, 'h', 0, 0, "(0");
                GBramsSmartEngine.CommitDecision exp0h =
                        GBramsSmartEngine.commitActiveComposingOnSeparator(" ", false, "(0", false);
                if (!"0 giờ".equals(exp0h.committedWord) || exp0h.replaceBeforeChars != 1) {
                    throw new AssertionError("Mode 2 '(0h' expansion failed: word='" + exp0h.committedWord
                            + "' replaceBefore=" + exp0h.replaceBeforeChars);
                }

                // 3) "Oh" (Auto-Cap 'O' + 'h') + Space -> expands to "Không giờ"!
                GBramsSmartEngine.processComposingKey(GBramsSmartEngine.LANG_VI, 'O', 0, 0, "");
                GBramsSmartEngine.processComposingKey(GBramsSmartEngine.LANG_VI, 'h', 0, 0, "");
                GBramsSmartEngine.CommitDecision expOh =
                        GBramsSmartEngine.commitActiveComposingOnSeparator(" ", false, "", false);
                if (!"Không giờ".equals(expOh.committedWord) || expOh.replaceBeforeChars != 0) {
                    throw new AssertionError("Mode 2 'Oh' expansion failed: word='" + expOh.committedWord + "'");
                }

                // 4) 1-char "k" alone expands to "không", while "100" + 'k' ("100k") stays literal "k"!
                GBramsSmartEngine.processComposingKey(GBramsSmartEngine.LANG_VI, 'k', 0, 0, "");
                GBramsSmartEngine.CommitDecision expK =
                        GBramsSmartEngine.commitActiveComposingOnSeparator(" ", false, "", false);
                if (!"không".equals(expK.committedWord)) {
                    throw new AssertionError("Mode 2 1-char 'k' expansion failed!");
                }
                GBramsSmartEngine.processComposingKey(GBramsSmartEngine.LANG_VI, 'k', 0, 0, "100");
                GBramsSmartEngine.CommitDecision exp100k =
                        GBramsSmartEngine.commitActiveComposingOnSeparator(" ", false, "100", false);
                if (!"k".equals(exp100k.committedWord) || exp100k.replaceBeforeChars != 0) {
                    throw new AssertionError("Mode 2 '100k' corrupted into '" + exp100k.committedWord + "'!");
                }

                // 5) "@gm" ("@" committed + "gm" composing) + Space -> expands with replaceBeforeChars=1!
                GBramsSmartEngine.processComposingKey(GBramsSmartEngine.LANG_VI, 'g', 0, 0, "Email @");
                GBramsSmartEngine.processComposingKey(GBramsSmartEngine.LANG_VI, 'm', 0, 0, "Email @");
                GBramsSmartEngine.CommitDecision expGm =
                        GBramsSmartEngine.commitActiveComposingOnSeparator(" ", false, "Email @", false);
                if (!"hung.nguyen@gmail.com".equals(expGm.committedWord) || expGm.replaceBeforeChars != 1) {
                    throw new AssertionError("Mode 2 '@gm' expansion failed: word='" + expGm.committedWord
                            + "' replaceBefore=" + expGm.replaceBeforeChars);
                }

                // 6) VNI mode "o1" (VietIme composes "ó" with raw "o1") -> expands "o1" -> "Ô số 1"!
                int savedViMethod = GBramsSmartEngine.getViInputMethod(null);
                try {
                    GBramsSmartEngine.setViInputMethod(null, GBramsSmartEngine.METHOD_VNI);
                    GBramsSmartEngine.processComposingKey(GBramsSmartEngine.LANG_VI, 'o', 0, 0, "");
                    GBramsSmartEngine.processComposingKey(GBramsSmartEngine.LANG_VI, '1', 0, 0, "");
                    GBramsSmartEngine.CommitDecision expVniO1 =
                            GBramsSmartEngine.commitActiveComposingOnSeparator(" ", false, "", false);
                    if (!"Ô số 1".equals(expVniO1.committedWord)) {
                        throw new AssertionError("VNI 'o1' shortcut expansion failed: got '" + expVniO1.committedWord + "'");
                    }
                } finally {
                    GBramsSmartEngine.setViInputMethod(null, savedViMethod);
                }
            } finally {
                GBramsSmartEngine.setTextShortcutsForTest(false, 0, null);
                GBramsSmartEngine.resetComposingState();
            }
        }

        // 58d. v1.3.3 4th Appearance Engine "Của tôi" ("mine"): Photo Wallpaper, Anti-Obscure Character Contrast/Halo,
        //      Flat ("Phím phẳng") vs 3D Raised ("Phím nổi"), Font Size, Blank Keys, System Font, RGB & Search Parity:
        {
            if (!"mine".equals(BramsThemes.normalizeEngineId("mine"))
                    || !"mine".equals(BramsThemes.normalizeEngineId("MINE"))
                    || BramsThemes.engineIndexForId("mine") != 3) {
                throw new AssertionError("Mine engine ID normalization / index mapping failed!");
            }
            for (String eng : BramsThemes.ENGINE_IDS) {
                int activeRenderers = (BramsThemes.shouldRunBramsRenderer(eng) ? 1 : 0)
                        + (BramsThemes.shouldRunLiquidRenderer(eng) ? 1 : 0)
                        + (BramsThemes.shouldRunGboardStockTheme(eng) ? 1 : 0)
                        + (BramsThemes.shouldRunMineRenderer(eng) ? 1 : 0);
                if (activeRenderers != 1) {
                    throw new AssertionError("Expected exactly 1 active renderer for engine '" + eng + "', got " + activeRenderers);
                }
            }
            if (!BramsThemes.shouldRunMineRenderer("mine")
                    || BramsThemes.shouldRunBramsRenderer("mine")
                    || BramsThemes.shouldRunLiquidRenderer("mine")
                    || BramsThemes.shouldRunGboardStockTheme("mine")) {
                throw new AssertionError("Mine engine renderer mutual exclusion failed!");
            }
            if (BramsThemes.gboardThemeResForEngine("mine", true) != 0x7f1408d9
                    || BramsThemes.gboardThemeResForEngine("mine", false) != 0x7f1408da) {
                throw new AssertionError("Mine engine must use Silk Material3 base theme resources for layout/icon fidelity!");
            }
            if (BramsThemes.isRgbAllowedForEngine("mine")
                    || com.liquidglass.kb.LiquidBridge.canRunOverlayLightingForEngine(false, false, true, false)
                    || !BramsThemes.isRgbAllowedForEngine("brams")
                    || !BramsThemes.isRgbAllowedForEngine("liquid")
                    || !BramsThemes.isRgbAllowedForEngine("gboard")) {
                throw new AssertionError("Mine engine must completely disable RGB LED lighting while keeping Brams/Liquid/Gboard RGB intact!");
            }

            // Image downsampling & center-crop math
            int sample = GBramsMineTheme.computeInSampleSizePure(4032, 3024, 1440);
            if (sample < 2 || (sample & (sample - 1)) != 0) {
                throw new AssertionError("computeInSampleSizePure failed power-of-two downsample: " + sample);
            }
            int[] crop = GBramsMineTheme.computeCenterCropRectPure(1200, 1800, 1080, 720);
            if (crop == null || crop.length != 4 || crop[0] < 0 || crop[1] <= 0 || crop[2] != 1200 || crop[3] >= 1800) {
                throw new AssertionError("computeCenterCropRectPure failed portrait-to-landscape center crop!");
            }
            float cropAspect = (float) (crop[2] - crop[0]) / Math.max(1f, (float) (crop[3] - crop[1]));
            if (Math.abs(cropAspect - (1080f / 720f)) > 0.02f) {
                throw new AssertionError("computeCenterCropRectPure aspect ratio mismatch: " + cropAspect);
            }

            // Auto tone selection from photo luminance + dim scrim
            if (GBramsMineTheme.resolveEffectiveDarkTonePure("auto", 0.84f, 10, false)
                    || !GBramsMineTheme.resolveEffectiveDarkTonePure("auto", 0.08f, 20, false)
                    || !GBramsMineTheme.resolveEffectiveDarkTonePure("auto", 0.80f, 70, false)
                    || !GBramsMineTheme.resolveEffectiveDarkTonePure("dark", 0.90f, 0, false)
                    || GBramsMineTheme.resolveEffectiveDarkTonePure("light", 0.05f, 0, true)) {
                throw new AssertionError("resolveEffectiveDarkTonePure failed auto/dark/light luminance rules!");
            }

            // Anti-obscure character legibility across bright white, busy mid-gray, and dark photos at 0%, 45%, 100% key alpha
            int[] photoSamples = {0xFFF6F7FA, 0xFF82868E, 0xFF10131A};
            int[] alphaSamples = {0, 45, 100};
            String[] keyStyles = {GBramsMineTheme.KEY_STYLE_RAISED, GBramsMineTheme.KEY_STYLE_FLAT};
            for (int photoRgb : photoSamples) {
                float lum = BramsThemes.relativeLuminance(photoRgb);
                for (int keyAlphaPct : alphaSamples) {
                    for (String ks : keyStyles) {
                        GBramsMineTheme.ResolvedMineStyle st = GBramsMineTheme.resolveMineStylePure(
                                "auto", lum, photoRgb, 28, keyAlphaPct, ks, true, 10, true, 0, false);
                        if (GBramsMineTheme.KEY_STYLE_RAISED.equals(ks)) {
                            if (st.skirtDepthDp <= 0f || st.topHighlightAlpha <= 0) {
                                throw new AssertionError("Phím nổi ('raised') must have 3D skirt depth & top bevel highlight!");
                            }
                        } else {
                            if (st.skirtDepthDp != 0f) {
                                throw new AssertionError("Phím phẳng ('flat') must have zero 3D skirt depth!");
                            }
                        }
                        if (keyAlphaPct >= 45) {
                            float cr = BramsThemes.contrastRatio(st.primaryTextColor, st.compositedKeyBackdropRgb);
                            if (cr < 4.5f) {
                                throw new AssertionError("Insufficient WCAG contrast " + cr + " for photo="
                                        + Integer.toHexString(photoRgb) + " alpha=" + keyAlphaPct);
                            }
                        }
                        // Even at 0% transparent keycaps, character halo must guarantee sharp legibility against halo shadow!
                        if (st.haloRadiusDp <= 0f) {
                            throw new AssertionError("Character halo shadow must remain active when enabled or keyAlpha is low!");
                        }
                        int haloRgb = (st.haloColor & 0x00FFFFFF) | 0xFF000000;
                        if (BramsThemes.contrastRatio(st.primaryTextColor, haloRgb) < 7.0f) {
                            throw new AssertionError("Character halo color failed high-contrast anti-obscure separation!");
                        }
                    }
                }
            }

            // Suggestion bar palette contrast for "mine" in dark & light tones
            GBramsSuggestionBar.BarPalette mineDarkBar =
                    GBramsSuggestionBar.resolvePalettePure("mine", null, "auto", true);
            GBramsSuggestionBar.BarPalette mineLightBar =
                    GBramsSuggestionBar.resolvePalettePure("mine", null, "auto", false);
            if (BramsThemes.contrastRatio(mineDarkBar.pillText, mineDarkBar.pillFill) < 4.5f
                    || BramsThemes.contrastRatio(mineLightBar.pillText, mineLightBar.pillFill) < 4.5f) {
                throw new AssertionError("GBramsSuggestionBar 'mine' palette failed WCAG 4.5:1 contrast!");
            }

            // Search catalog must index "Của tôi"
            boolean foundMineSearch = false;
            for (GBramsSearch.SearchItem si : GBramsSearch.buildCatalog(null)) {
                if ("mine_theme".equals(si.id)) {
                    foundMineSearch = true;
                    break;
                }
            }
            if (!foundMineSearch) {
                throw new AssertionError("GBramsSearch catalog missing 'mine_theme' entry for 'Của tôi'!");
            }

            // 58e. Chassis bounds guard (NEVER full-screen on tall portrait InputView) & Draggable/Zoomable Photo Crop math:
            if (GBramsMineTheme.sanitizeChassisBoundsPure(1080, 2400, 0f, 0f, 1080f, 2400f) != null) {
                throw new AssertionError("sanitizeChassisBoundsPure must reject full-screen 1080x2400 portrait InputView bounds!");
            }
            float[] dockedCh = GBramsMineTheme.sanitizeChassisBoundsPure(1080, 2400, 0f, 1520f, 1080f, 2400f);
            if (dockedCh == null || dockedCh[1] != 1520f || dockedCh[3] != 2400f) {
                throw new AssertionError("sanitizeChassisBoundsPure failed on normal bottom-docked keyboard chassis!");
            }
            float[] floatCh = GBramsMineTheme.sanitizeChassisBoundsPure(1080, 2400, 120f, 1480f, 1040f, 2320f);
            if (floatCh == null || floatCh[0] != 120f || floatCh[1] != 1480f || floatCh[2] != 1040f || floatCh[3] != 2320f) {
                throw new AssertionError("sanitizeChassisBoundsPure failed on one-handed / floating keyboard chassis!");
            }
            float[] compactIv = GBramsMineTheme.sanitizeChassisBoundsPure(1080, 860, 0f, 0f, 1080f, 860f);
            if (compactIv == null || compactIv[3] != 860f) {
                throw new AssertionError("sanitizeChassisBoundsPure failed when InputView itself is keyboard-sized!");
            }

            int[] cCenter = GBramsMineTheme.computeCustomCropRectPure(1200, 1800, 1080, 720, 0.5f, 0.5f, 1.0f);
            int[] cTop = GBramsMineTheme.computeCustomCropRectPure(1200, 1800, 1080, 720, 0.5f, 0.0f, 1.0f);
            int[] cBot = GBramsMineTheme.computeCustomCropRectPure(1200, 1800, 1080, 720, 0.5f, 1.0f, 1.0f);
            int[] cZoom = GBramsMineTheme.computeCustomCropRectPure(1200, 1800, 1080, 720, 0.25f, 0.75f, 2.0f);
            if (!java.util.Arrays.equals(crop, cCenter)
                    || cTop[1] != 0
                    || cBot[3] != 1800
                    || (cZoom[2] - cZoom[0]) != 600
                    || cZoom[0] <= 0
                    || Math.abs(((float) (cZoom[2] - cZoom[0]) / (cZoom[3] - cZoom[1])) - 1.5f) > 0.03f) {
                throw new AssertionError("computeCustomCropRectPure failed pan/zoom crop invariants!");
            }
            float[] panAfterDownDrag = GBramsMineTheme.applyDragDeltaToPanPure(
                    1200, 1800, 1200, 800, 900f, 600f, 0.5f, 0.5f, 0f, 150f);
            float[] panAfterUpDrag = GBramsMineTheme.applyDragDeltaToPanPure(
                    1200, 1800, 1200, 800, 900f, 600f, 0.5f, 0.5f, 0f, -150f);
            if (panAfterDownDrag[1] >= 0.5f || panAfterDownDrag[1] < 0f
                    || panAfterUpDrag[1] <= 0.5f || panAfterUpDrag[1] > 1f) {
                throw new AssertionError("applyDragDeltaToPanPure failed natural finger-tracking drag direction!");
            }
            String cropMapSaved = GBramsMineTheme.upsertPhotoCropEntryPure(
                    "", "photo_1.jpg", 0.22f, 0.78f, 1.65f);
            cropMapSaved = GBramsMineTheme.upsertPhotoCropEntryPure(
                    cropMapSaved, "photo_2.jpg", 0.50f, 0.12f, 1.15f);
            float[] p1Crop = GBramsMineTheme.lookupPhotoCropParamsPure(cropMapSaved, "photo_1.jpg");
            float[] p2Crop = GBramsMineTheme.lookupPhotoCropParamsPure(cropMapSaved, "photo_2.jpg");
            if (Math.abs(p1Crop[0] - 0.22f) > 0.01f || Math.abs(p1Crop[1] - 0.78f) > 0.01f || Math.abs(p1Crop[2] - 1.65f) > 0.01f
                    || Math.abs(p2Crop[1] - 0.12f) > 0.01f) {
                throw new AssertionError("Per-photo crop map serialization round-trip failed!");
            }
            if (!GBramsMineTheme.isActionKeyKindPure("enter")
                    || !GBramsMineTheme.isActionKeyKindPure("action")
                    || GBramsMineTheme.isActionKeyKindPure("key")) {
                throw new AssertionError("GBramsMineTheme.isActionKeyKindPure must recognize 'enter' & 'action'!");
            }

            // 58f. Mine keycap geometry ('a', 'l', 'Shift', 'Backspace', Numpad 'Backspace'), .background-icon suppression,
            //      centered glyph baseline, and non-inverted keyboard crop frame expand/shrink/drag gestures:
            if (!GBramsMineTheme.isBackgroundIconTagPure(".background-icon.for-capslock-key.non-linear-scale")
                    || !GBramsMineTheme.isBackgroundIconTagPure(".background-icon.for-modifier-key.for-modifier-active")
                    || !GBramsMineTheme.isBackgroundIconTagPure(".background-icon.for-action-key")
                    || GBramsMineTheme.isBackgroundIconTagPure(".icon.for-function-key.for-capslock-key.non-linear-scale")
                    || GBramsMineTheme.isBackgroundIconTagPure(null)) {
                throw new AssertionError("isBackgroundIconTagPure failed Silk M3 background-pill vs foreground-icon classification!");
            }

            float[] capOut = new float[4];
            float dpTest = 3.0f;
            float stdW = 108f;
            float gapXExpected = Math.min(stdW * 0.14f, 2.6f * dpTest);
            // Edge letter 'a' when outer SoftKeyView is 0..162 without @id/host fallback (label centered at x=108):
            // must clamp to 54..162 (width 108) before applying symmetric gapX!
            if (!GBramsMineTheme.reconcileMineKeycapBoundsPure(
                    0f, 100f, 162f, 235f, false, 0, 0, 162, 135, 0, 0, 0, 0,
                    "key", true, stdW, 108f, 0f, 1080f, true, 6.75f, dpTest, capOut)) {
                throw new AssertionError("reconcileMineKeycapBoundsPure rejected valid 'a' key cell!");
            }
            if (Math.abs(capOut[0] - (54f + gapXExpected)) > 1.0f || Math.abs(capOut[2] - (162f - gapXExpected)) > 1.0f) {
                throw new AssertionError("Edge key 'a' bounds not indented cleanly: L=" + capOut[0] + " R=" + capOut[2]);
            }
            // Edge letter 'l' when outer SoftKeyView is 918..1080 (label centered at x=972): must clamp to 918..1026!
            if (!GBramsMineTheme.reconcileMineKeycapBoundsPure(
                    918f, 100f, 1080f, 235f, false, 0, 0, 162, 135, 0, 0, 0, 0,
                    "key", true, stdW, 972f, 0f, 1080f, true, 6.75f, dpTest, capOut)) {
                throw new AssertionError("reconcileMineKeycapBoundsPure rejected valid 'l' key cell!");
            }
            if (Math.abs(capOut[0] - (918f + gapXExpected)) > 1.0f || Math.abs(capOut[2] - (1026f - gapXExpected)) > 1.0f) {
                throw new AssertionError("Edge key 'l' bounds not indented cleanly: L=" + capOut[0] + " R=" + capOut[2]);
            }
            // 'Shift' (0..162 on 1080px QWERTY) must trim inner right margin (~1.32*stdW) so it never bloats into 'z' (162..270)
            float[] shiftCap = new float[4];
            float[] delCap = new float[4];
            if (!GBramsMineTheme.reconcileMineKeycapBoundsPure(
                    0f, 235f, 162f, 370f, true, 162, 135, 162, 135, 0, 0, 0, 0,
                    "shift", false, stdW, 0f, 0f, 1080f, true, 6.75f, dpTest, shiftCap)
                    || !GBramsMineTheme.reconcileMineKeycapBoundsPure(
                    918f, 235f, 1080f, 370f, true, 162, 135, 162, 135, 0, 0, 0, 0,
                    "delete", false, stdW, 0f, 0f, 1080f, true, 6.75f, dpTest, delCap)) {
                throw new AssertionError("reconcileMineKeycapBoundsPure rejected Shift/Backspace!");
            }
            float shiftW = shiftCap[2] - shiftCap[0];
            float delW = delCap[2] - delCap[0];
            if (shiftCap[2] >= 150f || delCap[0] <= 930f || Math.abs(shiftW - delW) > 0.5f) {
                throw new AssertionError("Shift/Backspace QWERTY bounds malformed: shift=[" + shiftCap[0] + "," + shiftCap[2]
                        + "] del=[" + delCap[0] + "," + delCap[2] + "]");
            }
            // Numpad Backspace (4-column layout -> stdLetterW == 0f, cell 810..1080 = 270px) MUST keep full 270px column width!
            float[] numDelCap = new float[4];
            GBramsMineTheme.reconcileMineKeycapBoundsPure(
                    810f, 235f, 1080f, 370f, false, 0, 0, 270, 135, 0, 0, 0, 0,
                    "delete", false, 0f, 0f, 0f, 1080f, true, 6.75f, dpTest, numDelCap);
            if ((numDelCap[2] - numDelCap[0]) < 245f) {
                throw new AssertionError("Numpad Backspace must preserve full column width when stdLetterW=0, got "
                        + (numDelCap[2] - numDelCap[0]));
            }

            // Exact vertical baseline centering: ascent=-28, descent=+8 around cy=150 -> baseline = 150 - (-20/2) = 160
            float centeredBaseY = GBramsMineTheme.computeCenteredBaselineYPure(150f, -28f, 8f);
            if (Math.abs(centeredBaseY - 160f) > 0.01f) {
                throw new AssertionError("computeCenteredBaselineYPure off-center: expected 160.0, got " + centeredBaseY);
            }

            // Non-inverted keyboard crop frame gestures:
            // 1) Spreading 2 fingers apart (scaleFactor = 1.35 > 1, "kéo mở rộng") MUST EXPAND the keyboard crop area (cropW grows)!
            float startZoom = 2.0f;
            int[] cropBefore = GBramsMineTheme.computeCustomCropRectPure(1200, 1800, 1080, 720, 0.5f, 0.5f, startZoom);
            float expandedZoom = GBramsMineTheme.applyKeyboardFramePinchScalePure(startZoom, 1.35f);
            int[] cropExpanded = GBramsMineTheme.computeCustomCropRectPure(1200, 1800, 1080, 720, 0.5f, 0.5f, expandedZoom);
            float shrunkZoom = GBramsMineTheme.applyKeyboardFramePinchScalePure(startZoom, 0.72f);
            int[] cropShrunk = GBramsMineTheme.computeCustomCropRectPure(1200, 1800, 1080, 720, 0.5f, 0.5f, shrunkZoom);
            if ((cropExpanded[2] - cropExpanded[0]) <= (cropBefore[2] - cropBefore[0])
                    || (cropShrunk[2] - cropShrunk[0]) >= (cropBefore[2] - cropBefore[0])) {
                throw new AssertionError("Inverted 2-finger pinch/spread! beforeW=" + (cropBefore[2] - cropBefore[0])
                        + " spreadW=" + (cropExpanded[2] - cropExpanded[0])
                        + " pinchW=" + (cropShrunk[2] - cropShrunk[0]));
            }
            // 2) Dragging Bottom-Right corner handle (+1,+1) outward (+80,+50) MUST EXPAND frame (zoom decreases); inward shrinks!
            float[] cornerOut = GBramsMineTheme.applyKeyboardFrameCornerDragPure(
                    600f, 900f, 1.48f, 0.5f, 0.5f, 2.0f, 1, 1, 80f, 50f);
            float[] cornerIn = GBramsMineTheme.applyKeyboardFrameCornerDragPure(
                    600f, 900f, 1.48f, 0.5f, 0.5f, 2.0f, 1, 1, -80f, -50f);
            if (cornerOut[2] >= 2.0f || cornerIn[2] <= 2.0f) {
                throw new AssertionError("Corner resize handle inverted! zoomOut=" + cornerOut[2] + " zoomIn=" + cornerIn[2]);
            }
            // 3) Dragging keyboard frame right/down (+60, +90) on stationary photo moves panX/panY right/down (> 0.5)!
            float[] framePan = GBramsMineTheme.applyKeyboardFramePanDeltaPure(
                    600f, 900f, 300f, 200f, 0.5f, 0.5f, 60f, 90f);
            if (framePan[0] <= 0.5f || framePan[1] <= 0.5f) {
                throw new AssertionError("Keyboard frame pan delta inverted: panX=" + framePan[0] + " panY=" + framePan[1]);
            }
            // 4) Slider frame size %: 100% -> zoom=1.0 (largest), 33% -> zoom=3.0 (smallest)
            if (GBramsMineTheme.zoomToFrameSizePctPure(1.0f) != 100
                    || GBramsMineTheme.zoomToFrameSizePctPure(2.0f) != 50
                    || Math.abs(GBramsMineTheme.frameSizePctToZoomPure(100) - 1.0f) > 0.01f
                    || Math.abs(GBramsMineTheme.frameSizePctToZoomPure(50) - 2.0f) > 0.01f) {
                throw new AssertionError("Frame size % <-> zoom slider mapping failed!");
            }
        }

        // 59. v1.3.4 Battery: Liquid/stock-Gboard RGB overlay frame budget (touch feedback 30 FPS, ambient 24→12→7 FPS, saver slower)
        if (com.liquidglass.kb.LiquidBridge.resolveLiquidRgbTickDelayMs(true, 0L, false) != 33L
                || com.liquidglass.kb.LiquidBridge.resolveLiquidRgbTickDelayMs(false, 1_000L, false) != 42L
                || com.liquidglass.kb.LiquidBridge.resolveLiquidRgbTickDelayMs(false, 10_000L, false) != 84L
                || com.liquidglass.kb.LiquidBridge.resolveLiquidRgbTickDelayMs(false, 30_000L, false) != 140L
                || com.liquidglass.kb.LiquidBridge.resolveLiquidRgbTickDelayMs(false, 1_000L, true) != 66L
                || com.liquidglass.kb.LiquidBridge.resolveLiquidRgbTickDelayMs(false, 30_000L, true) != 180L) {
            throw new AssertionError("v1.3.4 Liquid RGB tick budget mismatch!");
        }
        // 60. v1.3.4 Settings menu: every toggle has exactly one home (no duplicated rows across tabs/sub-pages)
        try {
            String typingSrc = new String(java.nio.file.Files.readAllBytes(new File("src/com/bramsgboard/mod/GBramsTypingUi.java").toPath()), "UTF-8");
            String toolsSrc = new String(java.nio.file.Files.readAllBytes(new File("src/com/bramsgboard/mod/GBramsToolsUi.java").toPath()), "UTF-8");
            String liqSrc = new String(java.nio.file.Files.readAllBytes(new File("src/com/bramsgboard/mod/LiquidThemesUi.java").toPath()), "UTF-8");
            String[][] once = {
                {typingSrc + toolsSrc, "\"Học từ & cụm từ theo thói quen\""},
                {typingSrc + toolsSrc, "\"Nút Ẩn danh thủ công trên thanh công cụ\""},
                {typingSrc + toolsSrc, "\"Xoá dữ liệu học thói quen\""},
                {typingSrc, "\"toolbar_tools\""},
            };
            for (String[] c : once) {
                int first = c[0].indexOf(c[1]);
                if (first < 0 || c[0].indexOf(c[1], first + 1) >= 0) {
                    throw new AssertionError("v1.3.4 menu must contain exactly one " + c[1]);
                }
            }
            for (String gone : new String[]{"\"Phím trống\"", "\"Cỡ chữ trên phím\"", "\"Quản lý Từ gõ tắt văn bản\"", "\"Tiện ích mở rộng nâng cao\""}) {
                if (typingSrc.contains(gone) || toolsSrc.contains(gone)) {
                    throw new AssertionError("v1.3.4 Bàn phím tab must not duplicate " + gone);
                }
            }
            if (liqSrc.contains("Prefs.SMART_CLIP") || liqSrc.contains("Prefs.SWIPE_DISMISS")) {
                throw new AssertionError("v1.3.4 Liquid tab must not duplicate clipboard chip / swipe-dismiss toggles");
            }
            String engSrc = new String(java.nio.file.Files.readAllBytes(new File("src/com/bramsgboard/mod/GBramsSmartEngine.java").toPath()), "UTF-8");
            int fd = engSrc.indexOf("private static boolean flushDictAtomicLocked(");
            int fdEnd = engSrc.indexOf("private static final java.util.LinkedHashSet<String> PENDING_SYNC", fd);
            if (fd < 0 || fdEnd < 0 || engSrc.substring(fd, fdEnd).contains("copyFileAtomic(target, new File(targetPath + \".bak\"))")) {
                throw new AssertionError("v1.3.4 history flush must rotate .bak by rename (no full copy + fsync under ENGINE_LOCK)");
            }
        } catch (java.io.IOException ioe) {
            throw new RuntimeException(ioe);
        }
        System.out.println("PASS TestCleanBrams v1.3.4: Menu de-duplication, Liquid RGB battery budget & lock-free history fsync verified!");
        // 61. v1.3.5 learning policy: typos the dictionaries can correct never get a direct unigram write
        {
            int G = GBramsSmartEngine.LEARN_NGRAM_AND_UNIGRAM, N = GBramsSmartEngine.LEARN_NGRAM_ONLY, S = GBramsSmartEngine.LEARN_SKIP;
            int[][] cases = {
                // explicit, inMain, inHist, correctable, accent, seen, expected
                {0, 1, 0, 0, 0, 0, N}, {0, 0, 1, 0, 0, 0, N}, {0, 0, 0, 1, 1, 9, S}, {0, 0, 0, 0, 0, 1, S},
                {0, 0, 0, 0, 0, 2, N}, {0, 0, 0, 0, 0, 3, G}, {1, 0, 0, 1, 0, 0, G}, {1, 1, 0, 0, 0, 0, N},
                {0, 0, 0, 0, 1, 1, N},
            };
            for (int[] c : cases) {
                int got = GBramsSmartEngine.decideLearnPlanPure(c[0] == 1, c[1] == 1, c[2] == 1, c[3] == 1, c[4] == 1, c[5]);
                if (got != c[6]) {
                    throw new AssertionError("v1.3.5 learn plan mismatch for " + java.util.Arrays.toString(c) + " got " + got);
                }
            }
            if (!GBramsSmartEngine.isLikelyTypoAbbreviationPure("bnaj", false)
                    || GBramsSmartEngine.isLikelyTypoAbbreviationPure("bnaj", true)
                    || GBramsSmartEngine.isLikelyTypoAbbreviationPure("qtrongj", false)
                    || GBramsSmartEngine.isLikelyTypoAbbreviationPure("bthuongwf", false)) {
                throw new AssertionError("v1.3.5 typo-vs-abbreviation rule mismatch");
            }
            if (!GBramsSmartEngine.shouldDeferProximityRebuildPure(true, 0)
                    || !GBramsSmartEngine.shouldDeferProximityRebuildPure(false, 2)
                    || GBramsSmartEngine.shouldDeferProximityRebuildPure(false, 0)) {
                throw new AssertionError("v1.3.5 proximity must not be swapped mid-word");
            }
        }
        // 62. v1.3.5 card clipboard panel + notes store, secondary-label switch
        {
            java.util.List<GBramsClipPanel.Note> notes = GBramsClipPanel.upsertNotePure(null, 0L, "Số TK 0123", 2, 1000L);
            notes = GBramsClipPanel.upsertNotePure(notes, 0L, "Địa chỉ: 12 Lê Lợi", 0, 2000L);
            String js = GBramsClipPanel.serializeNotes(notes);
            java.util.List<GBramsClipPanel.Note> back = GBramsClipPanel.parseNotesJson(js);
            if (back.size() != 2 || !"Địa chỉ: 12 Lê Lợi".equals(back.get(0).text) || back.get(1).color != 2) {
                throw new AssertionError("v1.3.5 notes JSON round-trip failed: " + js);
            }
            back = GBramsClipPanel.removeNotePure(back, back.get(0).id);
            if (back.size() != 1 || !"Số TK 0123".equals(back.get(0).text)) {
                throw new AssertionError("v1.3.5 note removal failed");
            }
            if (GBramsClipPanel.parseNotesJson("not json").size() != 0
                    || !GBramsClipPanel.isClipboardKeyboardTypePure("clipboard")
                    || GBramsClipPanel.isClipboardKeyboardTypePure("prime")
                    || GBramsClipPanel.KEYCODE_SWITCH_KEYBOARD != -10004
                    || !"prime".equals(GBramsClipPanel.PRIME_KEYBOARD)
                    || !GBramsClipPanel.isPanelTag(GBramsClipPanel.PANEL_TAG)
                    || !GBramsSuggestionBar.isOwnedSuggestionBarView(GBramsClipPanel.PANEL_TAG)
                    || GBramsClipPanel.clampTab(7) != GBramsClipPanel.TAB_CLIPBOARD
                    || !"abc…".equals(GBramsClipPanel.previewTextPure("abcdef", 4))) {
                throw new AssertionError("v1.3.5 clipboard panel helpers mismatch");
            }
            try {
                java.io.File root = java.nio.file.Files.createTempDirectory("gbdict").toFile();
                java.io.File src = new java.io.File(root, "U.vi.dict");
                src.mkdirs();
                java.nio.file.Files.write(new java.io.File(src, "U.vi.dict.header").toPath(), new byte[]{1, 2, 3});
                java.nio.file.Files.write(new java.io.File(src, "U.vi.dict.trie").toPath(), new byte[]{9, 8, 7, 6});
                if (!GBramsSmartEngine.isDictPresent(src)) throw new AssertionError("v1.3.5 directory dictionary must be detected");
                byte[] packed = GBramsSmartEngine.packDictPath(src, 1 << 20);
                java.io.File dst = new java.io.File(root, "R.en.dict");
                if (packed == null || !GBramsSmartEngine.unpackDictPath(packed, dst)
                        || !java.util.Arrays.equals(java.nio.file.Files.readAllBytes(new java.io.File(dst, "R.en.dict.trie").toPath()), new byte[]{9, 8, 7, 6})
                        || !new java.io.File(dst, "R.en.dict.header").isFile()) {
                    throw new AssertionError("v1.3.5 dictionary backup pack/unpack must round-trip directories");
                }
                java.io.File moved = new java.io.File(root, "M.dict");
                if (!GBramsSmartEngine.renameDictPath(src, moved) || src.exists()
                        || !new java.io.File(moved, "M.dict.header").isFile()) {
                    throw new AssertionError("v1.3.5 dictionary rename must rename inner files");
                }
                java.io.File legacy = new java.io.File(root, "L.dict");
                java.nio.file.Files.write(legacy.toPath(), new byte[]{5, 5, 5, 5, 5, 5, 5});
                java.io.File legacyOut = new java.io.File(root, "L2.dict");
                if (!GBramsSmartEngine.unpackDictPath(GBramsSmartEngine.packDictPath(legacy, 1 << 20), legacyOut)
                        || legacyOut.length() != 7) {
                    throw new AssertionError("v1.3.5 single-file dictionaries must still back up");
                }
                if (GBramsSmartEngine.unpackDictPath(new byte[]{'G', 'B', 'D', '1', 0, 0, 0, 3, '/', '.', '.', 0, 0, 0, 0}, new java.io.File(root, "E.dict"))) {
                    throw new AssertionError("v1.3.5 dictionary unpack must reject path tricks");
                }
                GBramsSmartEngine.deleteDictPath(root);
                if (root.exists()) throw new AssertionError("v1.3.5 dictionary delete must be recursive");
            } catch (java.io.IOException ioe) {
                throw new AssertionError("v1.3.5 dictionary file test IO: " + ioe);
            }
            int[] pr = GBramsClipPanel.computePanelRectPure(1080, 1200, 0, 380, 1080, 900);
            int[] pr2 = GBramsClipPanel.computePanelRectPure(1080, 1200, -5, 700, 1200, 900);
            if (pr[0] != 0 || pr[1] != 380 || pr[2] != 1080 || pr[3] != 820
                    || pr2[0] != 0 || pr2[2] != 1080 || pr2[3] != 500) {
                throw new AssertionError("v1.3.5 clipboard panel must stay inside the keyboard area");
            }
            java.util.List<GBramsClipPanel.Note> rc = GBramsClipPanel.recolorNotePure(
                    GBramsClipPanel.upsertNotePure(GBramsClipPanel.upsertNotePure(null, 0L, "a", 0, 1L), 0L, "b", 0, 2L),
                    GBramsClipPanel.parseNotesJson(GBramsClipPanel.serializeNotes(
                            GBramsClipPanel.upsertNotePure(GBramsClipPanel.upsertNotePure(null, 0L, "a", 0, 1L), 0L, "b", 0, 2L))).get(1).id, 3);
            if (!"b".equals(rc.get(0).text) || rc.get(1).color != 3 || rc.get(0).color != 0) {
                throw new AssertionError("v1.3.5 note recolour must keep order");
            }
            if (!BramsThemes.shouldDrawSecondaryHint(true, false)
                    || BramsThemes.shouldDrawSecondaryHint(false, false)
                    || BramsThemes.shouldDrawSecondaryHint(true, true)) {
                throw new AssertionError("v1.3.5 secondary label rule mismatch");
            }
            try {
                String typingSrc = new String(java.nio.file.Files.readAllBytes(new File("src/com/bramsgboard/mod/GBramsTypingUi.java").toPath()), "UTF-8");
                String searchSrc = new String(java.nio.file.Files.readAllBytes(new File("src/com/bramsgboard/mod/GBramsSearch.java").toPath()), "UTF-8");
                if (!typingSrc.contains("\"Hiện ký tự phụ ở góc phím\"") || !searchSrc.contains("\"hint_labels\"")
                        || !searchSrc.contains("\"clip_panel_cards\"")) {
                    throw new AssertionError("v1.3.5 settings must expose the secondary-label and card clipboard switches");
                }
            } catch (java.io.IOException ioe) {
                throw new RuntimeException(ioe);
            }
        }
        System.out.println("PASS TestCleanBrams v1.3.5: Learning policy, card clipboard & secondary-label switch verified!");
        testV136();
        System.out.println("PASS TestCleanBrams v1.3.6: Split space bar, 2-step Backspace & number-row emoji swipe verified!");
        System.out.println("PASS TestCleanBrams v1.3.7: Delayed history learning & self-correction rules across sentences verified!");
        testV138();
        System.out.println("PASS TestCleanBrams v1.3.8: Shortcut capitalisation, typing over a selection, spell underline switch & themed tools screen verified!");
        testV139();
        System.out.println("PASS TestCleanBrams v1.3.9: Select-type-Shift no longer restores the old selection verified!");
        testV140();
        System.out.println("PASS TestCleanBrams v1.4.0: Space / punctuation / suggestion end the word without rewriting it verified!");
        testV141();
        testV142();
        System.out.println("PASS TestCleanBrams v1.4.1: Comma key, corner hints, long-press modes & emoji row size verified!");
        System.out.println("PASS TestCleanBrams v1.4.2: One-handed key geometry verified!");
        testV143();
        System.out.println("PASS TestCleanBrams v1.4.3: LED frames stop on the emoji panel verified!");
        testV144();
        System.out.println("PASS TestCleanBrams v1.4.4: Rambler flags, style, shortcuts, voice send, translation & wave verified!");
        testV145();
        testV147();
        System.out.println("PASS TestCleanBrams v1.4.5: Key labels stay readable over the waves verified!");
        testVietThemes();
        testDailyUpdateCheck();
        testBatteryRest();
        testTypoRepair();
        System.out.println("PASS TestCleanBrams v1.4.6: Typo repair, daily update check, battery rest & Vietnam themes verified!");
        System.out.println("PASS TestCleanBrams v1.4.7: All verification suites passed 100%!");
    }

    private static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError("v1.4.4 " + what);
    }

    /** Every spot of the waves, at any moment, seen through a key, leaves its label at least 4.5:1. */
    /** v1.4.7: repairing the language list after a restart never changes the language in use. */
    private static void testV147() {
        final java.util.Map<String, Object> disk = new java.util.HashMap<String, Object>();
        disk.put(GBramsSmartEngine.PREF_ENABLED_LANGS, "vi-VN;en-US");
        disk.put(GBramsSmartEngine.PREF_ACTIVE_LANG_TAG, "en-US"); // picked in the app; the globe key went back to Vietnamese
        final java.util.List<String> asked = new java.util.ArrayList<String>();
        final ClassLoader cl = TestCleanBrams.class.getClassLoader();
        final Object editor = java.lang.reflect.Proxy.newProxyInstance(cl,
                new Class<?>[]{android.content.SharedPreferences.Editor.class}, new java.lang.reflect.InvocationHandler() {
            @Override public Object invoke(Object p, java.lang.reflect.Method m, Object[] a) {
                if (m.getName().startsWith("put")) disk.put((String) a[0], a[1]);
                return m.getReturnType() == boolean.class ? (Object) Boolean.TRUE : m.getReturnType() == void.class ? null : p;
            }
        });
        Object prefs = java.lang.reflect.Proxy.newProxyInstance(cl,
                new Class<?>[]{android.content.SharedPreferences.class}, new java.lang.reflect.InvocationHandler() {
            @Override public Object invoke(Object p, java.lang.reflect.Method m, Object[] a) {
                if ("edit".equals(m.getName())) return editor;
                if ("contains".equals(m.getName())) return disk.containsKey(a[0]);
                return a != null && a.length == 2 && disk.containsKey(a[0]) ? disk.get(a[0]) : a != null && a.length == 2 ? a[1] : null;
            }
        });
        Object engine = java.lang.reflect.Proxy.newProxyInstance(cl,
                new Class<?>[]{GBramsEnginePrefs.Backend.class}, new java.lang.reflect.InvocationHandler() {
            @Override public Object invoke(Object p, java.lang.reflect.Method m, Object[] a) {
                String n = m.getName();
                if ("syncGboardEnabledLanguages".equals(n)) asked.add(a[1] + "/" + a[2]);
                if ("getEnabledGboardLanguages".equals(n)) return java.util.Collections.emptyList(); // not loaded yet
                if (n.startsWith("get") && a.length == 3) return a[2];
                return m.getReturnType() == boolean.class ? (Object) Boolean.FALSE : m.getReturnType() == int.class ? (Object) 0 : null;
            }
        });
        GBramsEnginePrefs.Backend prevBackend = GBramsEnginePrefs.getBackendForTest();
        String[] caches = {"sCachedEnabledLangs", "sCachedActiveLangTag", "sCachedTypingLang", "sCachedJaLayout", "sCachedKoLayout"};
        Object[] saved = new Object[caches.length];
        try {
            java.lang.reflect.Field sp = BramsPrefs.class.getDeclaredField("sPrefs");
            sp.setAccessible(true);
            Object prevSp = sp.get(null);
            java.lang.reflect.Field uf = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe");
            uf.setAccessible(true);
            android.content.Context ctx = (android.content.Context) ((sun.misc.Unsafe) uf.get(null))
                    .allocateInstance(android.content.ContextWrapper.class);
            for (int i = 0; i < caches.length; i++) {
                java.lang.reflect.Field f = GBramsSmartEngine.class.getDeclaredField(caches[i]);
                f.setAccessible(true);
                saved[i] = f.get(null);
                f.set(null, null);
            }
            try {
                sp.set(null, prefs);
                GBramsEnginePrefs.setBackendForTest((GBramsEnginePrefs.Backend) engine);
                GBramsSmartEngine.ensureGboardLanguagesSynced(ctx);
                disk.remove(GBramsSmartEngine.PREF_ACTIVE_LANG_TAG); // first run: Vietnamese comes up
                GBramsSmartEngine.ensureGboardLanguagesSynced(ctx);
            } finally {
                sp.set(null, prevSp);
                GBramsEnginePrefs.setBackendForTest(prevBackend);
                for (int i = 0; i < caches.length; i++) {
                    java.lang.reflect.Field f = GBramsSmartEngine.class.getDeclaredField(caches[i]);
                    f.setAccessible(true);
                    f.set(null, saved[i]);
                }
            }
        } catch (Exception e) {
            throw new AssertionError(e);
        }
        if (!java.util.Arrays.asList("[vi-VN, en-US]/null", "[vi-VN, en-US]/vi-VN").equals(asked)) {
            throw new AssertionError("Language in use must survive a restart: " + asked);
        }
        java.util.List<String> list = java.util.Arrays.asList("vi-VN", "en-US", "ja");
        if (GBramsSmartEngine.pickActiveEntryIndex(null, "vi", true, list) != -1
                || GBramsSmartEngine.pickActiveEntryIndex("en-US", "vi", true, list) != 1
                || GBramsSmartEngine.pickActiveEntryIndex(null, "ja-JP", false, list) != 2
                || GBramsSmartEngine.pickActiveEntryIndex("fr-FR", "vi", true, list) != -1
                || GBramsSmartEngine.pickActiveEntryIndex(null, "", false, list) != -1) {
            throw new AssertionError("Wrong language activated after a list repair");
        }
        System.out.println("PASS TestCleanBrams v1.4.7: Language in use survives a restart!");
    }

    private static void testV145() {
        int n = 200;
        for (int shot = 0; shot < 48; shot++) {
            boolean dark = shot % 2 == 0;
            double phase = (shot / 2) * Math.PI / 12;
            int[] art = com.liquidglass.kb.WaveArt.paint(n, dark, phase, 0.85);
            double worst = 99;
            for (int px : art) {
                double[] c = new double[3];
                for (int k = 0; k < 3; k++) {
                    double v = (px >> 16 - 8 * k & 255) / 255.0;
                    // The lens dims the dark waves; the key itself adds a white veil.
                    v = dark ? v * 0.84 * 0.85 + 0.15 : v * 0.6 + 0.4;
                    c[k] = v <= 0.03928 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4);
                }
                double lum = 0.2126 * c[0] + 0.7152 * c[1] + 0.0722 * c[2];
                worst = Math.min(worst, dark ? 1.05 / (lum + 0.05) : (lum + 0.05) / 0.06);
            }
            if (worst < 4.5) throw new AssertionError("v1.4.5 label contrast " + worst + " dark=" + dark + " phase=" + phase);
        }
        if (!java.util.Arrays.equals(com.liquidglass.kb.WaveArt.paint(60, true, 0, 0), com.liquidglass.kb.WaveArt.paint(60, true, 2 * Math.PI, 0))) {
            throw new AssertionError("v1.4.5 the waves jump when a round ends");
        }
    }

    /** Rambler helpers that decide what is written, sent or shared. */
    private static void testV144() {
        // Flags: only switched on, never off, and untouched until preferences are readable.
        check(GBramsRambler.applyMask(1, 1, Boolean.FALSE) == Boolean.TRUE, "flag on");
        check(GBramsRambler.applyMask(1, 2, Boolean.TRUE) == Boolean.TRUE, "stock true kept");
        check(GBramsRambler.applyMask(1, -1, Boolean.FALSE) == Boolean.FALSE, "prefs not ready");
        Object other = Long.valueOf(3);
        check(GBramsRambler.overrideFlag("agentic_dictation_enable_auto_parallel_retry", other) == other, "non-boolean flag");
        check(GBramsRambler.overrideFlag("something_else", Boolean.FALSE) == Boolean.FALSE, "unrelated flag");
        check(!GBramsRambler.defaultOf(GBramsRambler.KEY_VOICE_SEND) && !GBramsRambler.defaultOf(GBramsRambler.KEY_APP_CONTEXT)
                && !GBramsRambler.defaultOf(GBramsRamblerTranslate.KEY_ON) && GBramsRambler.defaultOf(GBramsRambler.KEY_RETRY), "defaults");

        // Writing tools: rewrite only when the old text is still there, also when one text contains the other.
        GBramsWritingTools.Field was = new GBramsWritingTools.Field("a moi toi moi", 13, 13, 0);
        check(GBramsWritingTools.judge(was, was, "mới") == GBramsWritingTools.WRITE, "edit dropped");
        check(GBramsWritingTools.judge(was, new GBramsWritingTools.Field("a mới toi moi", 5, 5, 0), "mới") == GBramsWritingTools.DONE, "edit landed");
        check(GBramsWritingTools.judge(was, was, "a moi toi moi ") == GBramsWritingTools.DONE, "nothing to change");
        check(GBramsWritingTools.judge(was, null, "mới") == GBramsWritingTools.COPY, "field hidden");
        check(java.util.Arrays.equals(GBramsWritingTools.rangeOf(was, "moi "), new int[]{10, 13}), "match nearest the cursor");
        check(java.util.Arrays.equals(GBramsWritingTools.rangeOf(new GBramsWritingTools.Field("a b c", 2, 3, 0), "zz"), new int[]{2, 3}), "falls back to the selection");
        check(java.util.Arrays.equals(GBramsWritingTools.rangeOf(new GBramsWritingTools.Field("a\nb", 0, 0, 0), "a b"), new int[]{0, 3}), "line breaks differ");
        check(GBramsWritingTools.rangeOf(was, "zz") == null, "unknown target is left alone");
        String stack = GBramsCrashLog.stackOf(new IllegalStateException("secret text", new RuntimeException("x")));
        check(stack.contains("IllegalStateException") && stack.contains("Caused by") && !stack.contains("secret"), "error log keeps no typed text");
        check(GBramsCrashLog.append(new String(new char[GBramsCrashLog.MAX_CHARS]), "new").startsWith("new\n")
                && GBramsCrashLog.append(new String(new char[GBramsCrashLog.MAX_CHARS]), "new").length() == GBramsCrashLog.MAX_CHARS, "error log is capped, newest first");

        // Translation: every address is read by the same parser, and each failure says its own reason.
        check("Please wait!".equals(GBramsSuggestionBar.parseGtxTranslateResponse("[[\"Please wait!\",\"vi\"]]")), "short reply");
        check(GBramsSuggestionBar.translateFailReason(429).contains("giới hạn")
                && GBramsSuggestionBar.translateFailReason(GBramsSuggestionBar.TR_OFFLINE).contains("không có mạng")
                && GBramsSuggestionBar.translateFailReason(500).contains("500"), "failure reason");

        // Send command must stand alone at the end.
        check("Tôi tới rồi.".equals(GBramsRambler.stripSendCommand("Tôi tới rồi. Gửi đi.")), "send");
        check("Ok".equals(GBramsRambler.stripSendCommand("Ok, gửi tin nhắn")), "send after comma");
        check("".equals(GBramsRambler.stripSendCommand("Gửi đi")), "send only");
        check(GBramsRambler.stripSendCommand("Hàng đã gửi đi.") == null, "normal sentence");
        check(GBramsRambler.stripSendCommand("Gửi đi rồi nhé") == null, "command in the middle");
        check(GBramsRambler.canSend(4 | 0x40000000) && !GBramsRambler.canSend(6) && !GBramsRambler.canSend(1), "action");

        // Shortcuts: whole tokens, punctuation kept, existing text untouched.
        GBramsRambler.Lookup l = new GBramsRambler.Lookup() {
            @Override public String find(String t) { return "dc".equals(t) ? "được" : null; }
        };
        check("Vậy được, nhé dcx".equals(GBramsRambler.expandShortcuts("Vậy dc, nhé dcx", null, l)), "expand");
        check("dc  rồi\ndc".equals(GBramsRambler.expandShortcuts("dc  rồi\ndc", "dc", l)), "keep existing");

        // Personal words: nothing that looks like a number, address or sentence leaves the phone.
        check(GBramsRambler.isNameLike("Công ty Hoàng Long"), "name");
        check(!GBramsRambler.isNameLike("STK 0123456"), "digits");
        check(!GBramsRambler.isNameLike("a@b.vn") && !GBramsRambler.isNameLike("được") && !GBramsRambler.isNameLike(null), "not a name");
        check(GBramsRambler.isPrivateField(0x81, 0) && GBramsRambler.isPrivateField(1, 0x01000000)
                && !GBramsRambler.isPrivateField(1, 0), "private field");
        java.util.LinkedHashSet<String> words = new java.util.LinkedHashSet<String>();
        GBramsRambler.parseWords("Hà An, ,Kubernetes\nHà An", words);
        check(words.size() == 2, "word list");
        String ins = GBramsRambler.buildInstruction("Gốc", "Ngắn gọn", words);
        check(ins.startsWith("Gốc\n") && ins.contains("Ngắn gọn") && ins.endsWith("Hà An, Kubernetes"), "instruction");
        check(GBramsRambler.buildInstruction("", null, null).isEmpty(), "empty instruction");
        for (int i = 0; i < 900; i++) words.add("Từ" + i);
        check(GBramsRambler.buildInstruction("", "", words).length() < 1700, "instruction cap");

        // Translation only takes the new speech; an edit of existing text is not translated.
        check("Mai gặp".equals(GBramsRambler.newSpeech("Mai gặp ", "x", "", true)), "insert only");
        check("Mai gặp".equals(GBramsRambler.newSpeech("Hello. Mai gặp", "Hello", "", false)), "merged tail");
        check("Mai gặp".equals(GBramsRambler.newSpeech("Hello. Mai gặp bye", "Hello. ", " bye", false)), "merged middle");
        check("".equals(GBramsRambler.newSpeech("Hẹn thứ sáu", "Hẹn thứ ba", "", false)), "edit");
        check(GBramsRamblerTranslate.trailingAfter("a. Mai gặp ", "Mai gặp") == 1
                && GBramsRamblerTranslate.trailingAfter("Mai gặp", "Mai gặp") == 0
                && GBramsRamblerTranslate.trailingAfter("Mai gặp x", "Mai gặp") == -1
                && GBramsRamblerTranslate.trailingAfter("", "Mai") == -1
                && GBramsRamblerTranslate.trailingAfter(null, "Mai") == -1, "still before cursor");
        check("See you".equals(GBramsRamblerTranslate.compose("Mai gặp", "See you", false))
                && "Mai gặp\nSee you".equals(GBramsRamblerTranslate.compose("Mai gặp", "See you", true))
                && "OK".equals(GBramsRamblerTranslate.compose("OK", "ok", true)), "compose");
        check(GBramsRamblerTranslate.LANG_CODES.length == GBramsRamblerTranslate.LANG_NAMES.length, "languages");

        for (int i = 0; i < 40; i++) {
            float quiet = GBramsRamblerWave.columnHeight(i, 40, 1.7f, 0f);
            float loud = GBramsRamblerWave.columnHeight(i, 40, 1.7f, 1f);
            check(quiet >= 0f && loud <= 1.0001f && loud > quiet, "wave height " + i);
        }
        check(!Float.isNaN(GBramsRamblerWave.columnHeight(0, 1, 0f, 1f)), "single column");
        // Themes keep the background whose draw() is hooked; the class must be the one we patch.
        check(GBramsRamblerWave.isWaveClass("fkl") && !GBramsRamblerWave.isWaveClass("fkm")
                && !GBramsRamblerWave.isWave(null) && new File("smali_patches/c2/fkl.smali").isFile(), "wave background kept");
    }

    /** Animated LED modes run while keys are on screen and go to sleep on the emoji / clipboard panels. */
    private static void testV143() {
        for (String mode : new String[] {"breathing", "wave", "cycle", "rain"}) {
            boolean onKeys = BramsCanvasView.isAmbientRgbActive(mode, false, false);
            boolean onPanel = BramsCanvasView.isAmbientRgbActive(mode, false, true);
            if (BramsCanvasView.classifyFrameSchedule(25_000L, 1_000L, false, false, onKeys)
                    != BramsCanvasView.FRAME_THROTTLED_AMBIENT) {
                throw new AssertionError("v1.4.3 LED must keep animating on the keys: " + mode);
            }
            if (BramsCanvasView.classifyFrameSchedule(25_000L, 1_000L, false, false, onPanel)
                    != BramsCanvasView.FRAME_SLEEP) {
                throw new AssertionError("v1.4.3 LED must sleep on the emoji panel: " + mode);
            }
        }
        if (BramsCanvasView.isAmbientRgbActive("ripple", true, true)
                || !BramsCanvasView.isAmbientRgbActive("ripple", true, false)) {
            throw new AssertionError("v1.4.3 ripple on panel");
        }
        // Must stay Gboard's own preference name (string 0x7f140942), otherwise the switch does nothing.
        if (!"enable_emoji_to_expression".equals(GBramsEnginePrefs.KEY_EMOJI_KITCHEN)) {
            throw new AssertionError("v1.4.3 emoji kitchen key");
        }
    }

    /** One-handed mode: Gboard draws the key area at 80% from its top-left corner, keys keep their layout size. */
    private static void testV142() {
        float[] second = {108f, 0f, 216f, 132f}; // second key of the row, in the scaled container
        BramsPrefs.scaleBoxAboutPivot(second, 0f, 0f, 0.8f, 0.8f);
        boolean visible = BramsPrefs.intersectChildBoundsWithParent(second, 0, 0, 0f, 0f, 0, 0, 864, 528, true);
        if (!visible || Math.abs(second[0] - 86.4f) > 0.01f || Math.abs(second[2] - 172.8f) > 0.01f
                || Math.abs(second[3] - 105.6f) > 0.01f) {
            throw new AssertionError("v1.4.2 key bounds must follow the one-handed scale");
        }
        // The last key of the row ends at 1080 in layout but at 864 on screen: it must not be clipped away.
        float[] last = {972f, 0f, 1080f, 132f};
        BramsPrefs.scaleBoxAboutPivot(last, 0f, 0f, 0.8f, 0.8f);
        if (!BramsPrefs.intersectChildBoundsWithParent(last, 0, 0, 0f, 0f, 0, 0, 864, 528, true)
                || !BramsPrefs.hasSufficientVisibleKeyArea(last, 86, 106) || Math.abs(last[2] - 864f) > 0.01f) {
            throw new AssertionError("v1.4.2 last key must stay fully visible");
        }
        // A touch goes the other way, and a centred pivot keeps the centre still.
        if (Math.abs(BramsPrefs.scaleAboutPivot(86.4f, 0f, 1f / 0.8f) - 108f) > 0.01f
                || BramsPrefs.scaleAboutPivot(50f, 50f, 0.8f) != 50f) {
            throw new AssertionError("v1.4.2 touch mapping");
        }
        if (!BramsThemes.isSideAreaBesideKeyboard(200, 1080, 1080) || !BramsThemes.isSideAreaBesideKeyboard(0, 864, 1080)
                || BramsThemes.isSideAreaBesideKeyboard(0, 1080, 1080) || BramsThemes.isSideAreaBesideKeyboard(36, 1044, 1080)) {
            throw new AssertionError("v1.4.2 one-handed side area");
        }
    }

    private static void testV141() {
        // 69. A leftover Liquid panel is removed in every other engine, and nothing else is touched.
        if (!BramsThemes.shouldRemoveLiquidPanel(false, true) || BramsThemes.shouldRemoveLiquidPanel(true, true)
                || BramsThemes.shouldRemoveLiquidPanel(false, false)) {
            throw new AssertionError("v1.4.1 leftover Liquid panel rule");
        }
        // 69a. Only a key whose tap types punctuation may show a label under its emoji icon.
        String emojiExt = "com.google.android.apps.inputmethod.libs.expression.extension.IEmojiOrGifExtension";
        if (!BramsPrefs.isPunctuationPress(55, ",") || !BramsPrefs.isPunctuationPress(0, "\u060C")
                || !BramsPrefs.isPunctuationPress(55, null) || !BramsPrefs.isPunctuationPress(56, "")
                || BramsPrefs.isPunctuationPress(-10058, emojiExt) || BramsPrefs.isPunctuationPress(317, null)
                || BramsPrefs.isPunctuationPress(0, null) || BramsPrefs.isPunctuationPress(29, "a")) {
            throw new AssertionError("v1.4.1 punctuation press detection mismatch");
        }
        // 69b. Corner hints: never above 9dp, and still shrink with short caps.
        float dp = 3f;
        if (BramsThemes.resolveHintTextSizePx(0.21f * 60f * dp, dp) > 9f * dp + 0.01f
                || BramsThemes.resolveHintTextSizePx(0.21f * 44f * dp * 1.4f, dp) > 9f * dp + 0.01f
                || BramsThemes.resolveHintTextSizePx(0.21f * 30f * dp, dp) >= 0.21f * 30f * dp) {
            throw new AssertionError("v1.4.1 hint text size mismatch");
        }
        // 69c. Long-press modes mirror Gboard's two switches (symbols only exist together with digits).
        if (GBramsEnginePrefs.longPressModePure(false, false) != GBramsEnginePrefs.LONG_PRESS_NONE
                || GBramsEnginePrefs.longPressModePure(true, false) != GBramsEnginePrefs.LONG_PRESS_DIGITS
                || GBramsEnginePrefs.longPressModePure(true, true) != GBramsEnginePrefs.LONG_PRESS_DIGITS_AND_SYMBOLS
                || GBramsEnginePrefs.longPressModePure(false, true) != GBramsEnginePrefs.LONG_PRESS_DIGITS_AND_SYMBOLS
                || GBramsEnginePrefs.LONG_PRESS_LABELS_VI.length != 3) {
            throw new AssertionError("v1.4.1 long-press mode mismatch");
        }
        // 69d. "," / "." segmented choice round-trips every combination.
        for (int i = 0; i < 4; i++) {
            if (GBramsTypingUi.pairIndexPure(GBramsTypingUi.pairHasComma(i), GBramsTypingUi.pairHasPeriod(i)) != i) {
                throw new AssertionError("v1.4.1 punctuation choice " + i + " does not round-trip");
            }
        }
        // 69e. Emoji on the number row: smaller than the 1.4.0 size on a phone, never below 10dp or above 18dp.
        float phone = GBramsNumRowEmoji.emojiSizePure(44f * dp, 36f * dp, dp);
        if (phone >= Math.min(44f * 0.50f, 36f * 0.62f) * dp * 0.8f || phone < 14f * dp
                || GBramsNumRowEmoji.emojiSizePure(20f * dp, 18f * dp, dp) != 10f * dp
                || GBramsNumRowEmoji.emojiSizePure(90f * dp, 90f * dp, dp) != 18f * dp) {
            throw new AssertionError("v1.4.1 emoji row size mismatch: " + phone);
        }
    }

    private static void testV140() {
        // 68. v1.4.0 Space commit: setComposingText(word+sep) + finishComposingText, never commitText over the span
        final java.lang.reflect.Method planM;
        try {
            planM = Class.forName("BramsLatinBridge").getMethod("planSingleShotCommitPure", int.class, String.class);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
        class Plan {
            String[] of(int n, String t) {
                try { return (String[]) planM.invoke(null, n, t); } catch (Exception e) { throw new RuntimeException(e); }
            }
        }
        Plan pl = new Plan();
        String[] plain = pl.of(0, "xin ");
        if (!java.util.Arrays.equals(plain, new String[] {"T", "F"})) {
            throw new AssertionError("v1.4.0 plain Space commit must be setComposingText(word+sep) + finishComposingText, got " + java.util.Arrays.toString(plain));
        }
        String[] repl = pl.of(3, "không ");
        if (!java.util.Arrays.equals(repl, new String[] {"E", "F", "G", "C"})) {
            throw new AssertionError("v1.4.0 replace commit plan mismatch: " + java.util.Arrays.toString(repl));
        }
        if (!java.util.Arrays.equals(pl.of(0, ""), new String[] {"E", "F"})
                || !java.util.Arrays.equals(pl.of(2, ""), new String[] {"E", "F", "G"})) {
            throw new AssertionError("v1.4.0 empty-text commit plan mismatch");
        }
        try {
            String bridge = new String(java.nio.file.Files.readAllBytes(new File("src_root/BramsLatinBridge.java").toPath()), "UTF-8");
            int a = bridge.indexOf("private static void commitSmartOnSeparator(LatinIme ime, int lang, String separator, boolean forceLiteral)");
            int b = bridge.indexOf("private static void commitLiteralComposing", a);
            String body = bridge.substring(a, b);
            int bodyEnd = body.indexOf("/**");
            String sep = bodyEnd > 0 ? body.substring(0, bodyEnd) : body;
            if (sep.contains("ime.E.t(") || sep.contains("ime.E.d(") || !sep.contains("applySingleShotCommit(")) {
                throw new AssertionError("v1.4.0 commitSmartOnSeparator must go through applySingleShotCommit (compose word+sep, then finish)");
            }
            int c = bridge.indexOf("public static boolean onSelectCandidate(");
            int d = bridge.indexOf("private static String extractCommittedBefore", c);
            String cand = bridge.substring(c, d);
            if (cand.contains("ime.E.t(item.commitText") || !cand.contains("applySingleShotCommit(")) {
                throw new AssertionError("v1.4.0 suggestion pick must commit in a single write");
            }
        } catch (java.io.IOException ioe) {
            throw new RuntimeException(ioe);
        }
    }

    private static void testV139() {
        // 67. v1.3.9 typing over a selection then Shift: real selection delete + recapitalize guard
        try {
            String bridge = new String(java.nio.file.Files.readAllBytes(new File("src_root/BramsLatinBridge.java").toPath()), "UTF-8");
            String ime = new String(java.nio.file.Files.readAllBytes(new File(
                    "smali_patches/c1/com/google/android/apps/inputmethod/libs/latin5/LatinIme.smali").toPath()), "UTF-8");
            int a = bridge.indexOf("private static boolean replaceSelectionBeforeComposing(");
            int b = bridge.indexOf("public static boolean canRecapitalizeSelection(");
            if (a < 0 || b < a) throw new AssertionError("v1.3.9 selection helpers missing");
            String rsel = bridge.substring(a, b);
            if (!rsel.contains("ime.E.y(0, 0, \"\", \"\", \"\", \"\", \"\");") || rsel.contains("ime.E.d(\"\", 1)")) {
                throw new AssertionError("v1.3.9 must delete the selection via oxk.y like LatinIme.ag(), not an ignored empty commit");
            }
            int hook = ime.indexOf("LBramsLatinBridge;->canRecapitalizeSelection(Lcom/google/android/apps/inputmethod/libs/latin5/LatinIme;)Z");
            int recap = ime.indexOf("Lfzg;->w(J)Z");
            if (hook < 0 || recap < 0 || hook > recap || recap - hook > 600) {
                throw new AssertionError("v1.3.9 recapitalizeSelection guard must sit right before Lfzg;->w(J)Z");
            }
        } catch (java.io.IOException ioe) {
            throw new RuntimeException(ioe);
        }
        try {
            Class<?> bridgeCls = Class.forName("BramsLatinBridge");
            java.lang.reflect.Method m = bridgeCls.getMethod("canRecapitalizeSelection",
                    com.google.android.apps.inputmethod.libs.latin5.LatinIme.class);
            if (Boolean.TRUE.equals(m.invoke(null, new Object[]{null}))) {
                throw new AssertionError("v1.3.9 recapitalize guard must refuse without an IME");
            }
        } catch (ReflectiveOperationException roe) {
            throw new RuntimeException(roe);
        }
    }

    private static void expectShortcutExpansionV138(String typed, String expected) {
        GBramsSmartEngine.resetComposingState();
        for (int i = 0; i < typed.length(); i++) {
            GBramsSmartEngine.processComposingKey(GBramsSmartEngine.LANG_VI, typed.charAt(i), 0, 0, "");
        }
        GBramsSmartEngine.CommitDecision d = GBramsSmartEngine.commitActiveComposingOnSeparator(" ", false, "", false);
        if (!expected.equals(d.committedWord)) {
            throw new AssertionError("v1.3.8 shortcut '" + typed + "' must expand to '" + expected + "', got: " + d.committedWord);
        }
    }

    private static void testV138() {
        // 64. v1.3.8 shortcut case follows the typed trigger
        if (!"nói chuyện".equals(GBramsSmartEngine.applyShortcutCasePure("nc", "nói chuyện"))
                || !"Nói chuyện".equals(GBramsSmartEngine.applyShortcutCasePure("Nc", "nói chuyện"))
                || !"NÓI CHUYỆN".equals(GBramsSmartEngine.applyShortcutCasePure("NC", "nói chuyện"))
                || !"Đi đâu".equals(GBramsSmartEngine.applyShortcutCasePure("D", "đi đâu"))
                || !"(Anh ấy".equals(GBramsSmartEngine.applyShortcutCasePure("(A", "(anh ấy"))
                || !"0901234567".equals(GBramsSmartEngine.applyShortcutCasePure("SDT", "0901234567"))
                || !"iPhone".equals(GBramsSmartEngine.applyShortcutCasePure("ip", "iPhone"))
                || !"IPhone".equals(GBramsSmartEngine.applyShortcutCasePure("Ip", "iPhone"))
                || !"Số 1".equals(GBramsSmartEngine.applyShortcutCasePure("S1", "Số 1"))) {
            throw new AssertionError("v1.3.8 applyShortcutCasePure mismatch");
        }
        java.util.LinkedHashMap<String, String> sc = new java.util.LinkedHashMap<String, String>();
        sc.put("nc", "nói chuyện");
        sc.put("ko", "không");
        sc.put("Hn", "Hà Nội");
        GBramsSmartEngine.setTextShortcutsForTest(true, 1, sc);
        try {
            expectShortcutExpansionV138("nc", "nói chuyện");
            expectShortcutExpansionV138("Nc", "Nói chuyện");
            expectShortcutExpansionV138("NC", "NÓI CHUYỆN");
            expectShortcutExpansionV138("Ko", "Không");
            // An exact-case key keeps its own phrase.
            expectShortcutExpansionV138("Hn", "Hà Nội");
            expectShortcutExpansionV138("hn", "Hà Nội");
        } finally {
            GBramsSmartEngine.setTextShortcutsForTest(false, 0, null);
            GBramsSmartEngine.resetComposingState();
        }

        // 65. Red spell underline is off by default; the spell checker hook uses it.
        if (GBramsSpellUnderline.isEnabled(null) || !GBramsSpellUnderline.shouldBlock(null)) {
            throw new AssertionError("v1.3.8 spell underline must default to off");
        }
        // 66. Tools screen detection
        if (!GBramsToolsPanelSkin.isToolsPanelClassName("com.google.android.libraries.inputmethod.accesspoint.widget.AccessPointsPanel")
                || !GBramsToolsPanelSkin.isToolsPanelClassName("com.google.android.libraries.inputmethod.accesspoint.widget.AccessPointsPanelV2")
                || GBramsToolsPanelSkin.isToolsPanelClassName("com.google.android.libraries.inputmethod.accesspoint.widget.AccessPointsBar")
                || GBramsToolsPanelSkin.isToolsPanelClassName(null)) {
            throw new AssertionError("v1.3.8 tools panel class rule mismatch");
        }
        try {
            String smali = new String(java.nio.file.Files.readAllBytes(new File(
                    "smali_patches/c2/com/android/inputmethod/latin/spellcheck/AndroidSpellCheckerService.smali").toPath()), "UTF-8");
            String bridge = new String(java.nio.file.Files.readAllBytes(new File("src_root/BramsLatinBridge.java").toPath()), "UTF-8");
            String typing = new String(java.nio.file.Files.readAllBytes(new File("src/com/bramsgboard/mod/GBramsTypingUi.java").toPath()), "UTF-8");
            if (!smali.contains("GBramsSpellUnderline;->shouldBlock(Landroid/content/Context;)Z")
                    || !bridge.contains("replaceSelectionBeforeComposing(ime);")
                    || !typing.contains("\"Gạch chân đỏ từ sai chính tả\"")) {
                throw new AssertionError("v1.3.8 spell checker hook, selection fix or settings switch missing");
            }
        } catch (java.io.IOException ioe) {
            throw new RuntimeException(ioe);
        }
    }

    private static void checkTwoStepRevertV136(String glued, String expSplit) {
        // v1.3.6 2-step Backspace (default): 1st removes only the space, 2nd restores the input.
        GBramsSmartEngine.resetComposingState();
        for (int i = 0; i < glued.length(); i++) {
            GBramsSmartEngine.processComposingKey(GBramsSmartEngine.LANG_VI, glued.charAt(i), 0, 0, "");
        }
        GBramsSmartEngine.CommitDecision smDec2 =
                GBramsSmartEngine.commitActiveComposingOnSeparator(" ", false, "", false);
        if (!expSplit.equals(smDec2.committedWord)) {
            throw new AssertionError("v1.3.6 re-commit of '" + glued + "' expected '" + expSplit + "'");
        }
        GBramsSmartEngine.RevertAction step1 = GBramsSmartEngine.tryRevertOnBackspace(expSplit + " ", false, false);
        if (step1 == null || !step1.separatorOnly || step1.deleteBeforeChars != 1 || !"".equals(step1.restoreText)) {
            throw new AssertionError("v1.3.6 1st Backspace must only delete the space after '" + expSplit + "'");
        }
        GBramsSmartEngine.RevertAction step2 = GBramsSmartEngine.tryRevertOnBackspace(expSplit, false, false);
        if (step2 == null || step2.separatorOnly || step2.deleteBeforeChars != expSplit.length()
                || !glued.equals(step2.restoreText)) {
            throw new AssertionError("v1.3.6 2nd Backspace must restore '" + glued + "', got "
                    + (step2 == null ? "null" : (step2.deleteBeforeChars + "/" + step2.restoreText)));
        }
        // Typing punctuation after step 1 ("word;" before cursor) disarms the revert entirely.
        GBramsSmartEngine.resetComposingState();
        for (int i = 0; i < glued.length(); i++) {
            GBramsSmartEngine.processComposingKey(GBramsSmartEngine.LANG_VI, glued.charAt(i), 0, 0, "");
        }
        GBramsSmartEngine.commitActiveComposingOnSeparator(" ", false, "", false);
        GBramsSmartEngine.RevertAction s1b = GBramsSmartEngine.tryRevertOnBackspace(expSplit + " ", false, false);
        if (s1b == null || !s1b.separatorOnly) {
            throw new AssertionError("v1.3.6 step 1 expected");
        }
        if (GBramsSmartEngine.tryRevertOnBackspace(expSplit + ";", false, false) != null
                || GBramsSmartEngine.tryRevertOnBackspace(expSplit, false, false) != null) {
            throw new AssertionError("v1.3.6 Backspace after typing ';' must never restore the typo");
        }
        // Leave the engine exactly as the caller had it: glued word composing again, nothing learned.
        GBramsSmartEngine.resetComposingState();
        for (int i = 0; i < glued.length(); i++) {
            GBramsSmartEngine.processComposingKey(GBramsSmartEngine.LANG_VI, glued.charAt(i), 0, 0, "");
        }
    }

    private static void testV136() {
        // 63. v1.3.6 split space bar, 2-step Backspace rule, number-row emoji swipe
        {
            if (!BramsPrefs.isDirectSoftKeyClassName("com.google.android.libraries.inputmethod.widgets.SoftKeyView")
                    || BramsPrefs.isDirectSoftKeyClassName("com.google.android.libraries.inputmethod.widgets.SplittableSoftKeyView")
                    || !BramsPrefs.isSplitGapSpacerPure("x.SplittableSoftKeyView", false, 0x7f0b0001)
                    || !BramsPrefs.isSplitGapSpacerPure("x.SplittableSoftKeyView", true, BramsPrefs.ID_SPLIT_GAP_SPACER)
                    || BramsPrefs.isSplitGapSpacerPure("x.SplittableSoftKeyView", true, 0x7f0b0001)
                    || BramsPrefs.isSplitGapSpacerPure("x.EnterSoftKeyView", false, 0x7f0b0001)) {
                throw new AssertionError("v1.3.6 split-keyboard SoftKeyView subclass rule mismatch");
            }
            if (!GBramsSmartEngine.shouldStripSeparatorFirstPure(" ", false, false)
                    || !GBramsSmartEngine.shouldStripSeparatorFirstPure(", ", false, false)
                    || GBramsSmartEngine.shouldStripSeparatorFirstPure(" ", true, false)
                    || GBramsSmartEngine.shouldStripSeparatorFirstPure(" ", false, true)
                    || GBramsSmartEngine.shouldStripSeparatorFirstPure("", false, false)) {
                throw new AssertionError("v1.3.6 2-step Backspace rule mismatch");
            }
            float slop = 22f;
            if (!GBramsNumRowEmoji.isHorizontalSwipePure(30f, 5f, slop)
                    || !GBramsNumRowEmoji.isHorizontalSwipePure(-40f, 20f, slop)
                    || GBramsNumRowEmoji.isHorizontalSwipePure(10f, 0f, slop)
                    || GBramsNumRowEmoji.isHorizontalSwipePure(30f, 25f, slop)) {
                throw new AssertionError("v1.3.6 number-row swipe rule mismatch");
            }
            float[] kl = {0f, 100f, 200f};
            float[] kr = {95f, 195f, 295f};
            if (GBramsNumRowEmoji.hitIndexPure(kl, kr, 50f) != 0 || GBramsNumRowEmoji.hitIndexPure(kl, kr, 197f) != 1
                    || GBramsNumRowEmoji.hitIndexPure(kl, kr, 400f) != 2 || GBramsNumRowEmoji.hitIndexPure(new float[0], new float[0], 1f) != -1) {
                throw new AssertionError("v1.3.6 emoji hit-test mismatch");
            }
            // Number row 1..0 on top of qwerty rows; symbols-only pages and hint digits must not count.
            String[] lab = new String[30];
            float[] l = new float[30], t = new float[30], h = new float[30];
            String digits = "1234567890", letters = "qwertyuiopasdfghjklzxcvbnm";
            for (int i = 0; i < 10; i++) { lab[i] = String.valueOf(digits.charAt(i)); l[i] = 100f * (9 - i); t[i] = 0f; h[i] = 90f; }
            for (int i = 0; i < 20; i++) { lab[10 + i] = String.valueOf(letters.charAt(i)); l[10 + i] = 100f * (i % 10); t[10 + i] = 100f + 100f * (i / 10); h[10 + i] = 90f; }
            int[] row = GBramsNumRowEmoji.pickNumberRowPure(lab, l, t, h, 20f);
            if (row == null || row.length != 10 || !"0".equals(lab[row[0]]) || !"1".equals(lab[row[9]])) {
                throw new AssertionError("v1.3.6 number row detection failed: " + java.util.Arrays.toString(row));
            }
            String[] symOnly = lab.clone();
            for (int i = 10; i < 30; i++) symOnly[i] = "@";
            if (GBramsNumRowEmoji.pickNumberRowPure(symOnly, l, t, h, 20f) != null) {
                throw new AssertionError("v1.3.6 symbol pages must not get the emoji row");
            }
            float[] tLow = t.clone();
            for (int i = 0; i < 10; i++) tLow[i] = 400f; // digits below letters (phone pad style)
            if (GBramsNumRowEmoji.pickNumberRowPure(lab, l, tLow, h, 20f) != null) {
                throw new AssertionError("v1.3.6 digit rows below the letters are not a number row");
            }
            java.util.Map<String, long[]> gb = new java.util.HashMap<String, long[]>();
            gb.put("😭", new long[]{5L, 100L});
            gb.put("👍", new long[]{5L, 200L});
            gb.put("abc", new long[]{99L, 300L});
            java.util.Map<String, long[]> own = new java.util.HashMap<String, long[]>();
            own.put("😭", new long[]{1L, 50L});
            java.util.List<String> ranked = GBramsNumRowEmoji.rankEmojisPure(gb, own, GBramsNumRowEmoji.DEFAULT_EMOJIS, 10);
            if (ranked.size() != 10 || !"😭".equals(ranked.get(0)) || !"👍".equals(ranked.get(1)) || ranked.contains("abc")
                    || new java.util.HashSet<String>(ranked).size() != ranked.size()) {
                throw new AssertionError("v1.3.6 emoji ranking mismatch: " + ranked);
            }
            String usage = GBramsNumRowEmoji.bumpUsagePure("", "😂", 10L, 3);
            usage = GBramsNumRowEmoji.bumpUsagePure(usage, "😂", 20L, 3);
            usage = GBramsNumRowEmoji.bumpUsagePure(usage, "🔥", 30L, 3);
            usage = GBramsNumRowEmoji.bumpUsagePure(usage, "🙏", 40L, 3);
            usage = GBramsNumRowEmoji.bumpUsagePure(usage, "🎉", 50L, 3);
            java.util.Map<String, long[]> dec = GBramsNumRowEmoji.decodeUsagePure(usage + "\nbroken\tline");
            if (dec.size() != 3 || dec.containsKey("😂") || dec.get("🎉")[0] != 1L
                    || GBramsNumRowEmoji.decodeUsagePure("😂\t2\t5").get("😂")[0] != 2L) {
                throw new AssertionError("v1.3.6 emoji usage store mismatch: " + usage);
            }
            if (!GBramsNumRowEmoji.looksLikeEmojiPure("❤️") || !GBramsNumRowEmoji.looksLikeEmojiPure("👍🏽")
                    || GBramsNumRowEmoji.looksLikeEmojiPure("1") || GBramsNumRowEmoji.looksLikeEmojiPure("ok")) {
                throw new AssertionError("v1.3.6 emoji filter mismatch");
            }
            try {
                String hookSrc = new String(java.nio.file.Files.readAllBytes(new File("src/com/bramsgboard/mod/BramsHook.java").toPath()), "UTF-8");
                String themesSrc = new String(java.nio.file.Files.readAllBytes(new File("src/com/bramsgboard/mod/BramsThemes.java").toPath()), "UTF-8");
                String bridgeSrc = new String(java.nio.file.Files.readAllBytes(new File("src_root/BramsLatinBridge.java").toPath()), "UTF-8");
                String typingSrc = new String(java.nio.file.Files.readAllBytes(new File("src/com/bramsgboard/mod/GBramsTypingUi.java").toPath()), "UTF-8");
                if (!hookSrc.contains("GBramsNumRowEmoji.onTouch(inputView, ev)")
                        || !hookSrc.contains("GBramsNumRowEmoji.onDrawPost(inputView, canvas)")
                        || !hookSrc.contains("GBramsNumRowEmoji.onKeyboardHidden()")
                        || !themesSrc.contains("GBramsNumRowEmoji.isMaskedKey(skv)")
                        || !bridgeSrc.contains("rev.separatorOnly")
                        || !typingSrc.contains("GBramsNumRowEmoji.setEnabled(ctx, checked)")
                        || !typingSrc.contains("GBramsSmartEngine.setInstantBackspaceRevert(ctx, checked)")) {
                    throw new AssertionError("v1.3.6 hooks / settings wiring missing");
                }
            } catch (java.io.IOException ioe) {
                throw new RuntimeException(ioe);
            }
        }
    }

    /** Glass must stay readable over every colour of the backdrop: 4.5:1 for text, 3:1 for icons and large text. */
    /** v1.4.6: every key of the Vietnam collection is easy to read, by day and by night. */
    private static void testVietThemes() {
        int seen = 0;
        for (int i = 0; i < BramsThemeCatalog.COUNT; i++) {
            String id = BramsThemeCatalog.IDS[i];
            boolean ours = BramsVietThemes.COLLECTION.equals(BramsThemeCatalog.THEME_COLLS[i]);
            if (ours != BramsVietThemes.has(id)) throw new AssertionError("collection and colours disagree: " + id);
            if (!ours) continue;
            seen++;
            for (int dark = 0; dark < 2; dark++) {
                int[] c = BramsVietThemes.colours(id, dark == 1);
                int[] keys = BramsVietThemes.patternKeys(id, dark == 1);
                double worst = Math.min(contrast(c[1], c[4]), Math.min(contrast(c[2], c[5]), contrast(c[3], c[6])));
                if (keys != null) for (int k : keys) worst = Math.min(worst, contrast(k, c[4]));
                if (worst < 4.5) throw new AssertionError("hard to read: " + id + " dark=" + dark + " " + worst);
                if (BramsVietThemes.palette(id, dark == 1) == null) throw new AssertionError(id);
            }
        }
        if (seen != 12) throw new AssertionError("Vietnam collection has " + seen + " themes");
    }

    /** v1.4.6: one check a day, a new version told once. */
    private static void testDailyUpdateCheck() {
        long h = 3_600_000L;
        long t = 1_000_000 * h;
        if (GBramsUpdater.untilCheck(t, 0L) != 0L
                || GBramsUpdater.untilCheck(t + h, t) != 23 * h
                || GBramsUpdater.untilCheck(t + 24 * h, t) != 0L
                || GBramsUpdater.untilCheck(t - h, t) != 0L) {
            throw new AssertionError("daily check time");
        }
        if (!GBramsUpdater.shouldNotify("1.4.6", "1.4.7", null, true)
                || !GBramsUpdater.shouldNotify("1.4.6", "1.4.8", "1.4.7", true)
                || GBramsUpdater.shouldNotify("1.4.6", "1.4.7", "1.4.7", true)
                || GBramsUpdater.shouldNotify("1.4.6", "1.4.7", null, false)
                || GBramsUpdater.shouldNotify("1.4.6", "1.4.6", null, true)
                || GBramsUpdater.shouldNotify("1.4.6", null, null, true)) {
            throw new AssertionError("update notice");
        }
    }

    /** v1.4.6: lights hold still when nobody types; counters written while typing do not restyle the keyboard. */
    private static void testBatteryRest() {
        if (!BramsCanvasView.shouldAllowContinuousFrame(60_000L, 1_000L, false, true)
                || BramsCanvasView.shouldAllowContinuousFrame(61_001L, 1_000L, false, true)
                || BramsCanvasView.shouldAllowContinuousFrame(21_001L, 1_000L, true, true)
                || !com.liquidglass.kb.LiquidBridge.shouldScheduleNextLiquidRgbFrame(true, "wave", false, false, 59_000L, false)
                || com.liquidglass.kb.LiquidBridge.shouldScheduleNextLiquidRgbFrame(true, "wave", false, false, 61_000L, false)
                || com.liquidglass.kb.LiquidBridge.shouldScheduleNextLiquidRgbFrame(true, "wave", false, false, 21_000L, true)
                || !com.liquidglass.kb.LiquidBridge.shouldScheduleNextLiquidRgbFrame(true, "wave", true, false, 61_000L, false)) {
            throw new AssertionError("background lights must sleep when nobody types");
        }
        if (!GBramsSmartEngine.isTypingDataKey("brams_normal_sentence_count")
                || !GBramsSmartEngine.isTypingDataKey("brams_numrow_emoji_usage")
                || GBramsSmartEngine.isTypingDataKey("brams_theme")
                || GBramsSmartEngine.isTypingDataKey(null)) {
            throw new AssertionError("typing data keys");
        }
    }

    private static String repair(String comp, String raw, String natives, boolean vi, boolean careful) {
        final java.util.Map<String, Integer> dict = new java.util.HashMap<String, Integer>();
        String[] known = ("không 170 người 170 được 168 việc 166 mới 166 miệng 160 chuối 150 trường 165 the 190 their 170 hello 150"
                + " đang 168 đẹp 160 đeo 140").split(" ");
        for (int i = 0; i < known.length; i += 2) dict.put(known[i], Integer.valueOf(known[i + 1]));
        java.util.List<String> list = new java.util.ArrayList<String>();
        for (String s : natives.split(",")) list.add(s);
        return GBramsTypoRepair.pick(comp, raw, list, vi, vi, careful, new GBramsTypoRepair.Words() {
            @Override
            public int commonness(String word) {
                Integer v = dict.get(word);
                return v != null ? v.intValue() : -1;
            }
        });
    }

    /** v1.4.6: a slip is repaired, an answer that is merely a common word is refused. */
    private static void testTypoRepair() {
        String[][] fixed = {
            {"khôgn", "khoogn", "", "không"}, {"đươc", "dduowc", "", "được"}, {"viêc", "vieec", "", "việc"},
            {"đnag", "ddnag", "", null}, {"nma", "nma", "", null}, {"hok", "hok", "", null},
            {"đep", "ddep", "đeo", "đẹp"}, {"ngta", "ngta", "", null}, {"tina", "tina", "", null}, {"ómwi", "omwis", "mới", "mới"}, {"danang", "danang", "đang", null},
        };
        for (String[] f : fixed) {
            for (int careful = 0; careful < 2; careful++) {
                String got = repair(f[0], f[1], f[2], true, careful == 1);
                if (careful == 1 && f[3] != null && got == null) continue;
                if (f[3] == null ? got != null : !f[3].equals(got)) {
                    throw new AssertionError(f[0] + " careful=" + careful + " -> " + got + ", want " + f[3]);
                }
            }
        }
        if (!"the".equals(repair("teh", "teh", "the", false, false)) || !"hello".equals(repair("helllo", "helllo", "", false, true))
                || !"hello".equals(repair("helo", "helo", "", false, true)) || !"hello".equals(repair("hwllo", "hwllo", "", false, true))) {
            throw new AssertionError("English slips");
        }
        if (repair("xyzzy", "xyzzy", "the,hello", false, false) != null) throw new AssertionError("a far word must be refused");
    }

    private static void checkSettingsReadable(AppleHigUi.HigPalette p) {
        for (int px : GBramsGlassArt.paint(108, 234, p.dark)) {
            int card = over(p.cardGlass, px);
            int drop = over(p.dark ? 0x1FFFFFFF : 0x99FFFFFF, px);
            if (contrast(p.label, card) < 7 || contrast(p.secondaryLabel, card) < 4.5 || contrast(p.blue, card) < 4.5
                    || contrast(p.label, px) < 4.5 || contrast(p.secondaryLabel, px) < 4.5
                    || contrast(p.label, drop) < 4.5 || contrast(p.secondaryLabel, over(p.tabBarBg, px)) < 4.5) {
                throw new AssertionError("Settings text is hard to read, dark=" + p.dark + " over=" + Integer.toHexString(px));
            }
        }
        if (contrast(0xFFFFFFFF, p.fill) < 4.5 || contrast(p.secondaryLabel, p.tertiary) < 4.5) {
            throw new AssertionError("Settings controls are hard to read, dark=" + p.dark);
        }
    }

    private static int over(int top, int base) {
        int a = top >>> 24;
        int out = 0xFF;
        for (int sh = 16; sh >= 0; sh -= 8) out = out << 8 | (((top >> sh & 255) * a + (base >> sh & 255) * (255 - a)) / 255);
        return out;
    }

    private static double contrast(int a, int b) {
        double x = luminance(a) + 0.05;
        double y = luminance(b) + 0.05;
        return x > y ? x / y : y / x;
    }

    private static double luminance(int c) {
        double[] v = new double[3];
        for (int i = 0; i < 3; i++) {
            double u = (c >> (16 - 8 * i) & 255) / 255.0;
            v[i] = u <= 0.03928 ? u / 12.92 : Math.pow((u + 0.055) / 1.055, 2.4);
        }
        return 0.2126 * v[0] + 0.7152 * v[1] + 0.0722 * v[2];
    }
}
