package com.bramsgboard.mod;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.inputmethodservice.InputMethodService;
import android.os.Build;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.preference.PreferenceManager;
import android.provider.Settings;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.InputMethodInfo;
import android.view.inputmethod.InputMethodManager;
import android.view.inputmethod.InputMethodSubtype;
import java.util.List;

/**
 * Unified preference & navigation bridge synchronizing GBrams visual/audio settings with
 * Gboard's live engine preferences (qvt) so zero duplicate or out-of-sync settings exist.
 */
public final class GBramsEnginePrefs {
    public interface Backend {
        boolean getBoolean(Context ctx, String key, boolean defVal);
        void putBoolean(Context ctx, String key, boolean val);
        int getStringInt(Context ctx, String key, int defVal);
        void putStringInt(Context ctx, String key, int val);
        String getString(Context ctx, String key, String defVal);
        void putString(Context ctx, String key, String val);
        void remove(Context ctx, String key);
        void requestResetInputView();
        InputConnection getActiveInputConnection(InputMethodService ims);
        EditorInfo getActiveEditorInfo(InputMethodService ims);
        Object extractSoftKeyDef(View v);
        int extractPrimaryIconResId(Object skd, int primaryIconLocId);
        int extractFirstPressKeycode(Object skd);
        String extractFirstPressPayload(Object skd);
        List<String[]> getEnabledGboardLanguages(Context ctx);
        String getCurrentGboardLanguageTag(Context ctx);
        void syncGboardEnabledLanguages(Context ctx, List<String> langTags, String activeTag);
        boolean stepGboardLanguage(Context ctx, boolean next);
    }

    // Exact Gboard preference keys from res/0CM.xml, res/OjD.xml, res/J_u.xml
    public static final String KEY_NUMBER_ROW = "enable_number_row";
    public static final String KEY_SUGGESTION_STRIP = "show_suggestion_strip";
    public static final String KEY_SHOW_SUGGESTIONS = "show_suggestions";
    public static final String PREF_HIDE_WORD_SUGGESTIONS = "brams_hide_word_suggestions";
    public static final String PREF_COMMA_AUTO_SPACE = "brams_comma_auto_space";
    public static final String PREF_PERIOD_AUTO_SPACE = "brams_period_auto_space";
    public static final String PREF_SWITCH_KEY_MODE = "brams_switch_key_mode";
    public static final String KEY_SECONDARY_DIGITS = "enable_secondary_digits";
    public static final String KEY_SECONDARY_SYMBOLS = "enable_secondary_symbols";
    public static final String KEY_FLICK_SYMBOLS = "pref_enable_flick_symbols";
    public static final String KEY_LANG_SWITCH = "show_language_switch_key";
    public static final String KEY_EMOJI_SWITCH = "show_emoji_switch_key";
    public static final String KEY_COMMA = "show_comma_key";
    public static final String KEY_PERIOD = "show_period_key";
    public static final String KEY_AUTO_CORRECTION = "pref_key_auto_correction";
    public static final String KEY_AUTO_CAP = "enable_auto_capitalization";
    public static final String KEY_DOUBLE_SPACE_PERIOD = "enable_double_space_period";
    public static final String KEY_GLIDE = "enable_gesture_input";
    public static final String KEY_SCRUB_MOVE = "enable_scrub_move";
    public static final String KEY_SCRUB_DELETE = "enable_scrub_delete";
    public static final String KEY_VIBRATE_ON = "enable_vibrate_on_keypress";
    public static final String KEY_VIBRATION_MS = "vibration_duration";
    public static final String KEY_KEY_POPUP = "enable_popup_on_keypress";
    public static final String KEY_LONG_PRESS_DELAY = "key_long_press_delay";
    public static final String KEY_SHOW_LAUNCHER_ICON = "show_launcher_icon";
    public static final String KEY_SYSTEM_FONT = "use_system_font";
    public static final String KEY_KEY_BORDER = "enable_key_border";
    public static final String KEY_GBOARD_SOUND = "enable_sound_on_keypress";
    public static final String KEY_ONE_HANDED_MODE = "one_handed_mode";
    public static final String KEY_ONE_HANDED_FOLDABLE = "keyboard_mode_foldable_one_handed_mode";
    public static final String KEY_VOICE_INPUT = "enable_voice_input";
    public static final String KEY_ONDEVICE_VOICE = "enable_ondevice_voice";
    public static final String KEY_VOICE_AUTO_PUNCT = "enable_enhanced_voice_typing_auto_punctuation";
    public static final String KEY_ENABLE_JETSON = "enable_jetson";
    public static final String KEY_ENHANCED_VOICE_TYPING = "enable_enhanced_voice_typing";
    public static final String KEY_VOICE_AUTO_LANG_SWITCH = "enable_enhanced_voice_typing_automatic_language_switching";
    public static final String KEY_VOICE_DIRECT_DICTATION = "enable_global_direct_to_dictation";
    public static final String KEY_USE_BLUETOOTH_MIC = "use_bluetooth_mic";
    public static final String KEY_CLIPBOARD_OPT_IN = "clipboard_opt_in";
    public static final String KEY_CLIPBOARD_SCREENSHOT = "enable_screenshot_in_clipboard";
    public static final String KEY_INLINE_SUGGESTION = "pref_key_enable_inline_suggestion";
    public static final String KEY_FAST_ACCESS_BAR = "enable_fast_access_bar";
    public static final String KEY_TOOLBAR_EMOJI_BTN = "show_emoji_button_on_toolbar";
    public static final String KEY_EMOJI_SUGGESTION = "pref_key_enable_emoji_suggestion";
    public static final String KEY_STICKER_PREDICTION = "enable_sticker_predictions_while_typing";
    public static final String KEY_RECENT_EMOJI_SYMBOL = "pref_show_recent_emoji_in_symbol_keyboard";
    /** Gboard's own Emoji Kitchen switch: off removes the mixed-sticker row from the emoji panel. */
    public static final String KEY_EMOJI_KITCHEN = "enable_emoji_to_expression";
    static final String PREF_EMOJI_KITCHEN_SEEDED = "brams_emoji_kitchen_seeded_v143";
    public static final String KEY_AUTO_SHOW_TRANSLATE = "enable_auto_show_translate";
    public static final String KEY_PERSONALIZED_DICTS = "pref_key_use_personalized_dicts";
    public static final String KEY_SHORTCUTS_DICT = "enable_shortcuts_dictionary";
    public static final String KEY_SPLIT_DUP_KEYS = "split_with_duplicate_keys";
    public static final String KEY_FLOAT_MULTI_WINDOW = "float_keyboard_in_multi_window";
    public static final String KEY_PK_SUGGESTIONS = "show_floating_auto_correction_suggestions_on_pk";

    // Gboard SettingsActivity sub-page resource IDs (ENTER_PREF_HEADER)
    public static final int HEADER_LANGUAGE = 0x7f140a74;
    public static final int HEADER_PREFERENCES = 0x7f140a79;
    public static final int HEADER_CORRECTION = 0x7f140a6c;
    public static final int HEADER_VOICE = 0x7f140a81;
    public static final int HEADER_CLIPBOARD = 0x7f140a6b;
    public static final int HEADER_DICTIONARY = 0x7f140a6e;
    public static final int HEADER_EXPRESSION = 0x7f140a6f;
    public static final int HEADER_TRANSLATE = 0x7f140a80;
    public static final int HEADER_PRIVACY = 0x7f140a7a;
    public static final int HEADER_THEME = 0x7f140a7e;

    private static final String GBOARD_SETTINGS_CLS =
            "com.google.android.apps.inputmethod.latin.preference.SettingsActivity";
    private static final String PATCHES_SETTINGS_CLS =
            "dev.jason.gboardpatches.extension.settings.GboardPatchesSettingsActivity";
    private static final String LAUNCHER_CLS =
            "com.google.android.libraries.inputmethod.launcher.LauncherActivity";

    private static volatile Backend sBackend;
    private static volatile boolean sBackendResolved;
    private static volatile boolean sTestBackendActive;
    private static volatile Boolean sCachedCommaAutoSpace;
    private static volatile Boolean sCachedPeriodAutoSpace;

    private GBramsEnginePrefs() {}

    public static Backend getBackendForTest() {
        return sBackend;
    }

    public static void setBackendForTest(Backend mock) {
        synchronized (GBramsEnginePrefs.class) {
            sBackend = mock;
            sTestBackendActive = (mock != null);
            sBackendResolved = (mock != null);
        }
    }

    private static Backend backend() {
        if (!sBackendResolved) {
            synchronized (GBramsEnginePrefs.class) {
                if (!sBackendResolved) {
                    try {
                        sBackend = (Backend) Class.forName("GBramsDefaultBridge").newInstance();
                    } catch (Throwable ignore) {
                        sBackend = null;
                    }
                    sBackendResolved = true;
                }
            }
        }
        return sBackend;
    }

    private static SharedPreferences fallbackSp(Context ctx) {
        if (ctx == null) return null;
        Context target = ctx.getApplicationContext() != null ? ctx.getApplicationContext() : ctx;
        if (Build.VERSION.SDK_INT >= 24) {
            try {
                Context dp = target.createDeviceProtectedStorageContext();
                if (dp != null) target = dp;
            } catch (Throwable ignore) {}
        }
        try {
            return PreferenceManager.getDefaultSharedPreferences(target);
        } catch (Throwable ignore) {
            return null;
        }
    }

    public static boolean getBool(Context ctx, String key, boolean defVal) {
        if (ctx == null && !sTestBackendActive) return defVal;
        try {
            Backend b = backend();
            if (b != null) return b.getBoolean(ctx, key, defVal);
        } catch (Throwable ignore) {}
        SharedPreferences sp = fallbackSp(ctx);
        return sp != null ? sp.getBoolean(key, defVal) : defVal;
    }

    public static void putBool(Context ctx, String key, boolean val) {
        if (ctx == null && !sTestBackendActive) return;
        if (KEY_VIBRATE_ON.equals(key)) {
            BramsHaptics.invalidateStrengthCache();
        }
        try {
            Backend b = backend();
            if (b != null) {
                b.putBoolean(ctx, key, val);
                return;
            }
        } catch (Throwable ignore) {}
        SharedPreferences sp = fallbackSp(ctx);
        if (sp != null) sp.edit().putBoolean(key, val).apply();
    }

    public static int getStringInt(Context ctx, String key, int defVal) {
        if (ctx == null) return defVal;
        try {
            Backend b = backend();
            if (b != null) return b.getStringInt(ctx, key, defVal);
        } catch (Throwable ignore) {}
        SharedPreferences sp = fallbackSp(ctx);
        if (sp == null) return defVal;
        try {
            return Integer.parseInt(sp.getString(key, Integer.toString(defVal)));
        } catch (Throwable ignore) {
            return defVal;
        }
    }

    public static void putStringInt(Context ctx, String key, int val) {
        if (ctx == null) return;
        try {
            Backend b = backend();
            if (b != null) {
                b.putStringInt(ctx, key, val);
                return;
            }
        } catch (Throwable ignore) {}
        SharedPreferences sp = fallbackSp(ctx);
        if (sp != null) sp.edit().putString(key, Integer.toString(val)).apply();
    }

    public static String getString(Context ctx, String key, String defVal) {
        if (ctx == null || key == null) return defVal;
        try {
            Backend b = backend();
            if (b != null) return b.getString(ctx, key, defVal);
        } catch (Throwable ignore) {}
        SharedPreferences sp = fallbackSp(ctx);
        return sp != null ? sp.getString(key, defVal) : defVal;
    }

    public static void putString(Context ctx, String key, String val) {
        if (ctx == null || key == null) return;
        try {
            Backend b = backend();
            if (b != null) {
                b.putString(ctx, key, val);
                return;
            }
        } catch (Throwable ignore) {}
        SharedPreferences sp = fallbackSp(ctx);
        if (sp != null) sp.edit().putString(key, val).apply();
    }

    public static InputConnection resolveActiveInputConnection(InputMethodService ims) {
        if (ims == null) return null;
        try {
            Backend b = backend();
            if (b != null) {
                InputConnection ic = b.getActiveInputConnection(ims);
                if (ic != null) return ic;
            }
        } catch (Throwable ignore) {}
        try {
            return ims.getCurrentInputConnection();
        } catch (Throwable ignore) {
            return null;
        }
    }

    public static EditorInfo resolveActiveEditorInfo(InputMethodService ims) {
        if (ims == null) return null;
        try {
            Backend b = backend();
            if (b != null) {
                EditorInfo ei = b.getActiveEditorInfo(ims);
                if (ei != null) return ei;
            }
        } catch (Throwable ignore) {}
        try {
            return ims.getCurrentInputEditorInfo();
        } catch (Throwable ignore) {
            return null;
        }
    }

    public static void requestResetInputView() {
        try {
            Backend b = backend();
            if (b != null) {
                b.requestResetInputView();
            }
        } catch (Throwable ignore) {}
    }

    public static void removeKey(Context ctx, String key) {
        if (ctx == null && !sTestBackendActive) return;
        try {
            Backend b = backend();
            if (b != null) {
                b.remove(ctx, key);
                return;
            }
        } catch (Throwable ignore) {}
        SharedPreferences sp = fallbackSp(ctx);
        if (sp != null) sp.edit().remove(key).apply();
    }

    // =========================================================================
    // UNIFIED TWO-WAY SYNCHRONIZED PREFERENCES (ZERO GBOARD <-> BRAMS DRIFT!)
    // =========================================================================

    /**
     * Pure state mapper for "Ẩn gợi ý từ nhưng thanh công cụ vẫn hiện":
     * @return boolean[]{show_suggestions, show_suggestion_strip}
     */
    public static boolean[] computeSuggestionFlags(boolean hideWords, boolean currentToolbarEnabled) {
        return new boolean[]{!hideWords, hideWords ? true : currentToolbarEnabled};
    }

    public static boolean isHideWordSuggestions(Context ctx) {
        if (ctx == null) return false;
        SharedPreferences bsp = BramsPrefs.get(ctx);
        if (bsp != null && bsp.contains(PREF_HIDE_WORD_SUGGESTIONS)) {
            return bsp.getBoolean(PREF_HIDE_WORD_SUGGESTIONS, false);
        }
        return !getBool(ctx, KEY_SHOW_SUGGESTIONS, true);
    }

    public static void setHideWordSuggestions(Context ctx, boolean hideWords) {
        if (ctx == null) return;
        SharedPreferences bsp = BramsPrefs.get(ctx);
        if (bsp != null) {
            bsp.edit().putBoolean(PREF_HIDE_WORD_SUGGESTIONS, hideWords).apply();
        }
        boolean curStrip = getBool(ctx, KEY_SUGGESTION_STRIP, true);
        boolean[] flags = computeSuggestionFlags(hideWords, curStrip);
        putBool(ctx, KEY_SHOW_SUGGESTIONS, flags[0]);
        putBool(ctx, KEY_SUGGESTION_STRIP, flags[1]);
        BramsThemes.onAppearancePrefsChanged();
    }

    public static boolean isAutoSpaceAfterComma(Context ctx) {
        Boolean cached = sCachedCommaAutoSpace;
        if (cached != null) return cached.booleanValue();
        if (ctx == null) return true;
        SharedPreferences bsp = BramsPrefs.get(ctx);
        boolean enabled = bsp == null || bsp.getBoolean(PREF_COMMA_AUTO_SPACE, true);
        sCachedCommaAutoSpace = Boolean.valueOf(enabled);
        return enabled;
    }

    public static void setAutoSpaceAfterComma(Context ctx, boolean enabled) {
        sCachedCommaAutoSpace = Boolean.valueOf(enabled);
        if (ctx == null) return;
        SharedPreferences bsp = BramsPrefs.get(ctx);
        if (bsp != null) {
            bsp.edit().putBoolean(PREF_COMMA_AUTO_SPACE, enabled).apply();
        }
    }

    public static boolean isAutoSpaceAfterPeriod(Context ctx) {
        Boolean cached = sCachedPeriodAutoSpace;
        if (cached != null) return cached.booleanValue();
        if (ctx == null) return true;
        SharedPreferences bsp = BramsPrefs.get(ctx);
        boolean enabled = bsp == null || bsp.getBoolean(PREF_PERIOD_AUTO_SPACE, true);
        sCachedPeriodAutoSpace = Boolean.valueOf(enabled);
        return enabled;
    }

    public static void setAutoSpaceAfterPeriod(Context ctx, boolean enabled) {
        sCachedPeriodAutoSpace = Boolean.valueOf(enabled);
        if (ctx == null) return;
        SharedPreferences bsp = BramsPrefs.get(ctx);
        if (bsp != null) {
            bsp.edit().putBoolean(PREF_PERIOD_AUTO_SPACE, enabled).apply();
        }
    }

    /** What long-pressing a letter key types. Gboard only supports symbols together with digits. */
    public static final int LONG_PRESS_NONE = 0;
    public static final int LONG_PRESS_DIGITS = 1;
    public static final int LONG_PRESS_DIGITS_AND_SYMBOLS = 2;
    public static final String[] LONG_PRESS_LABELS_VI = {"Tắt", "Số", "Số & ký hiệu"};

    public static int longPressModePure(boolean digits, boolean symbols) {
        if (symbols) return LONG_PRESS_DIGITS_AND_SYMBOLS;
        return digits ? LONG_PRESS_DIGITS : LONG_PRESS_NONE;
    }

    /** Read from Gboard itself, so the setting always tells what the keys really do. */
    public static int getLongPressMode(Context ctx) {
        return longPressModePure(getBool(ctx, KEY_SECONDARY_DIGITS, true), getBool(ctx, KEY_SECONDARY_SYMBOLS, false));
    }

    public static void setLongPressMode(Context ctx, int mode) {
        if (mode == LONG_PRESS_NONE) putBool(ctx, KEY_FLICK_SYMBOLS, false); // nothing left to flick
        putBool(ctx, KEY_SECONDARY_DIGITS, mode >= LONG_PRESS_DIGITS);
        putBool(ctx, KEY_SECONDARY_SYMBOLS, mode >= LONG_PRESS_DIGITS_AND_SYMBOLS);
        BramsThemes.onAppearancePrefsChanged();
    }

    public static boolean isFlickSymbols(Context ctx) {
        return getBool(ctx, KEY_FLICK_SYMBOLS, false);
    }

    /** Flicking types the long-press character, so turning it on also turns long-press digits on if needed. */
    public static void setFlickSymbols(Context ctx, boolean enabled) {
        putBool(ctx, KEY_FLICK_SYMBOLS, enabled);
        if (enabled && getLongPressMode(ctx) == LONG_PRESS_NONE) {
            setLongPressMode(ctx, LONG_PRESS_DIGITS);
        }
    }

    public static boolean isSystemFontUnified(Context ctx) {
        return BramsThemes.isSystemFont(ctx);
    }

    public static void setSystemFontUnified(Context ctx, boolean useSysFont) {
        BramsThemes.setSystemFont(ctx, useSysFont);
        putBool(ctx, KEY_SYSTEM_FONT, useSysFont);
        if (ctx != null && (BramsThemes.isGboardEngine(ctx) || BramsThemes.isMineEngine(ctx))) {
            if (BramsThemes.isMineEngine(ctx)) {
                GBramsMineTheme.notifyMineChanged();
            }
            requestResetInputView();
        }
    }

    private static final String PREF_GBOARD_BORDER_SEEDED = "brams_gboard_key_border_seeded_v1";

    public static boolean isGboardKeyBorderEnabled(Context ctx) {
        return getBool(ctx, KEY_KEY_BORDER, true);
    }

    public static void ensureGboardKeyBorderSeeded(Context ctx) {
        if (ctx == null) return;
        try {
            SharedPreferences bsp = BramsPrefs.get(ctx);
            if (bsp != null && !bsp.getBoolean(PREF_GBOARD_BORDER_SEEDED, false)) {
                boolean cur = getBool(ctx, KEY_KEY_BORDER, true);
                putBool(ctx, KEY_KEY_BORDER, cur);
                bsp.edit().putBoolean(PREF_GBOARD_BORDER_SEEDED, true).apply();
            }
        } catch (Throwable ignore) {}
    }

    /** GBrams hides the Emoji Kitchen row by default; runs once so a later choice of the user is kept. */
    public static void ensureEmojiKitchenHiddenOnce(Context ctx) {
        if (ctx == null) return;
        try {
            SharedPreferences bsp = BramsPrefs.get(ctx);
            if (bsp != null && !bsp.getBoolean(PREF_EMOJI_KITCHEN_SEEDED, false)) {
                putBool(ctx, KEY_EMOJI_KITCHEN, false);
                bsp.edit().putBoolean(PREF_EMOJI_KITCHEN_SEEDED, true).apply();
            }
        } catch (Throwable ignore) {}
    }

    public static void setGboardKeyBorderEnabled(Context ctx, boolean enabled) {
        putBool(ctx, KEY_KEY_BORDER, enabled);
        if (ctx != null) {
            SharedPreferences bsp = BramsPrefs.get(ctx);
            if (bsp != null) bsp.edit().putBoolean(PREF_GBOARD_BORDER_SEEDED, true).apply();
        }
        BramsThemes.onAppearancePrefsChanged();
        requestResetInputView();
    }

    public static int getSwitchKeyMode(Context ctx) {
        if (ctx == null) return 0;
        SharedPreferences bsp = BramsPrefs.get(ctx);
        if (bsp != null && bsp.contains(PREF_SWITCH_KEY_MODE)) {
            int saved = bsp.getInt(PREF_SWITCH_KEY_MODE, 0);
            return saved < 0 ? 0 : (saved > 2 ? 2 : saved);
        }
        if (getBool(ctx, KEY_EMOJI_SWITCH, false)) {
            return 1;
        }
        return 0;
    }

    public static void setSwitchKeyMode(Context ctx, int mode) {
        int clamped = mode < 0 ? 0 : (mode > 2 ? 2 : mode);
        if (ctx != null) {
            SharedPreferences bsp = BramsPrefs.get(ctx);
            if (bsp != null) {
                bsp.edit().putInt(PREF_SWITCH_KEY_MODE, clamped).apply();
            }
        }
        boolean[] flags = BramsEffects.computeSwitchKeyFlags(clamped);
        boolean langKeyOn = flags[0] && (ctx == null || !GBramsSmartEngine.isSingleLanguageLocked(ctx));
        putBool(ctx, KEY_LANG_SWITCH, langKeyOn);
        putBool(ctx, KEY_EMOJI_SWITCH, flags[1]);
        BramsThemes.onAppearancePrefsChanged();
    }

    public static void reloadCachesAfterRestore(Context ctx) {
        sCachedCommaAutoSpace = null;
        sCachedPeriodAutoSpace = null;
        if (ctx != null) {
            isAutoSpaceAfterComma(ctx);
            isAutoSpaceAfterPeriod(ctx);
            setSwitchKeyMode(ctx, getSwitchKeyMode(ctx));
        }
    }

    public static int getPressColorSource(Context ctx) {
        return BramsEffects.resolvePressSource(
                BramsEffects.isReflectAccent(ctx),
                BramsEffects.isReflectApp(ctx));
    }

    public static void setPressColorSource(Context ctx, int src) {
        boolean[] flags = BramsEffects.computePressSourceFlags(src);
        SharedPreferences bsp = BramsPrefs.get(ctx);
        if (bsp != null) {
            bsp.edit()
                    .putBoolean(BramsEffects.PREF_REFLECT_ACCENT, flags[0])
                    .putBoolean(BramsEffects.PREF_REFLECT_APP, flags[1])
                    .apply();
        }
        BramsEffects.reloadPrefs(ctx);
        BramsThemes.onAppearancePrefsChanged();
    }

    public static int getVibrationDurationMs(Context ctx) {
        int raw = getStringInt(ctx, KEY_VIBRATION_MS, -1);
        return raw <= 0 ? 0 : Math.min(100, raw);
    }

    public static void setVibrationDurationMs(Context ctx, int ms) {
        BramsHaptics.invalidateStrengthCache();
        if (ms <= 0) {
            removeKey(ctx, KEY_VIBRATION_MS);
        } else {
            putStringInt(ctx, KEY_VIBRATION_MS, Math.min(100, ms));
        }
    }

    public static InputConnection getActiveInputConnection(InputMethodService ims) {
        if (ims == null) return null;
        try {
            Backend b = backend();
            if (b != null) {
                InputConnection ic = b.getActiveInputConnection(ims);
                if (ic != null) return ic;
            }
        } catch (Throwable ignore) {}
        try {
            return ims.getCurrentInputConnection();
        } catch (Throwable ignore) {
            return null;
        }
    }

    public static EditorInfo getActiveEditorInfo(InputMethodService ims) {
        if (ims == null) return null;
        try {
            Backend b = backend();
            if (b != null) {
                EditorInfo ei = b.getActiveEditorInfo(ims);
                if (ei != null) return ei;
            }
        } catch (Throwable ignore) {}
        try {
            return ims.getCurrentInputEditorInfo();
        } catch (Throwable ignore) {
            return null;
        }
    }

    public static Object extractSoftKeyDefFast(View v) {
        if (v == null) return null;
        Backend b = backend();
        return b != null ? b.extractSoftKeyDef(v) : null;
    }

    public static int extractPrimaryIconResIdFast(Object skd, int primaryIconLocId) {
        if (skd == null) return 0;
        Backend b = backend();
        return b != null ? b.extractPrimaryIconResId(skd, primaryIconLocId) : 0;
    }

    public static int extractFirstPressKeycodeFast(Object skd) {
        if (skd == null) return 0;
        Backend b = backend();
        return b != null ? b.extractFirstPressKeycode(skd) : 0;
    }

    public static String extractFirstPressPayloadFast(Object skd) {
        if (skd == null) return null;
        Backend b = backend();
        return b != null ? b.extractFirstPressPayload(skd) : null;
    }

    public static List<String[]> getEnabledGboardLanguages(Context ctx) {
        if (ctx == null) return java.util.Collections.emptyList();
        try {
            Backend b = backend();
            if (b != null) {
                List<String[]> res = b.getEnabledGboardLanguages(ctx);
                if (res != null) return res;
            }
        } catch (Throwable ignore) {}
        return java.util.Collections.emptyList();
    }

    public static String getCurrentGboardLanguageTag(Context ctx) {
        if (ctx == null) return null;
        try {
            Backend b = backend();
            if (b != null) return b.getCurrentGboardLanguageTag(ctx);
        } catch (Throwable ignore) {}
        return null;
    }

    public static void syncGboardEnabledLanguages(Context ctx, List<String> langTags, String activeTag) {
        if (ctx == null || langTags == null || langTags.isEmpty()) return;
        try {
            Backend b = backend();
            if (b != null) b.syncGboardEnabledLanguages(ctx, langTags, activeTag);
        } catch (Throwable ignore) {}
    }

    public static boolean stepGboardLanguage(Context ctx, boolean next) {
        if (ctx == null) return false;
        try {
            Backend b = backend();
            if (b != null) return b.stepGboardLanguage(ctx, next);
        } catch (Throwable ignore) {}
        return false;
    }

    public static void previewHapticTick(Context ctx, int ms) {
        BramsHaptics.previewStrength(ctx, ms);
    }

    public static int getLongPressDelayMs(Context ctx) {
        int v = getStringInt(ctx, KEY_LONG_PRESS_DELAY, 300);
        if (v <= 0) return 300;
        return Math.max(100, Math.min(700, v));
    }

    public static void setLongPressDelayMs(Context ctx, int ms) {
        int snapped = Math.max(100, Math.min(700, Math.round(ms / 10f) * 10));
        putStringInt(ctx, KEY_LONG_PRESS_DELAY, snapped);
    }

    public static boolean isLauncherIconEnabled(Context ctx) {
        return getBool(ctx, KEY_SHOW_LAUNCHER_ICON, true);
    }

    public static void setLauncherIconEnabled(Context ctx, boolean enabled) {
        putBool(ctx, KEY_SHOW_LAUNCHER_ICON, enabled);
        if (ctx == null) return;
        try {
            PackageManager pm = ctx.getPackageManager();
            if (pm != null) {
                ComponentName cn = new ComponentName(ctx.getPackageName(), LAUNCHER_CLS);
                pm.setComponentEnabledSetting(
                        cn,
                        enabled ? PackageManager.COMPONENT_ENABLED_STATE_DEFAULT
                                : PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                        PackageManager.DONT_KILL_APP);
            }
        } catch (Throwable ignore) {}
    }

    // =========================================================================
    // IME STATUS & SEAMLESS SUB-SCREEN NAVIGATION
    // =========================================================================

    public static boolean isImeEnabled(Context ctx) {
        if (ctx == null) return true;
        try {
            InputMethodManager imm = (InputMethodManager) ctx.getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm == null) return true;
            String pkg = ctx.getPackageName();
            List<InputMethodInfo> list = imm.getEnabledInputMethodList();
            if (list != null) {
                for (int i = 0; i < list.size(); i++) {
                    if (pkg.equals(list.get(i).getPackageName())) return true;
                }
            }
            return false;
        } catch (Throwable ignore) {
            return true;
        }
    }

    public static boolean isImeSelected(Context ctx) {
        if (ctx == null) return true;
        try {
            String cur = Settings.Secure.getString(ctx.getContentResolver(), Settings.Secure.DEFAULT_INPUT_METHOD);
            return cur == null || cur.startsWith(ctx.getPackageName() + "/");
        } catch (Throwable ignore) {
            return true;
        }
    }

    public static String activeLanguageSummary(Context ctx) {
        return GBramsSmartEngine.activeLanguageSummary(ctx);
    }

    public static int countEnabledGboardSubtypes(Context ctx) {
        if (ctx == null) return 1;
        try {
            InputMethodManager imm = (InputMethodManager) ctx.getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm == null) return 1;
            String pkg = ctx.getPackageName();
            List<InputMethodInfo> imis = imm.getEnabledInputMethodList();
            if (imis != null) {
                for (int i = 0; i < imis.size(); i++) {
                    InputMethodInfo imi = imis.get(i);
                    if (pkg.equals(imi.getPackageName())) {
                        List<InputMethodSubtype> subs = imm.getEnabledInputMethodSubtypeList(imi, true);
                        return subs != null ? Math.max(1, subs.size()) : 1;
                    }
                }
            }
        } catch (Throwable ignore) {}
        return 1;
    }

    public static void openGboardSubPage(Context ctx, int headerResId) {
        if (ctx == null) return;
        String route = GBramsToolsUi.routeForGboardHeader(headerResId);
        if (ctx instanceof BramsSettingsActivity) {
            GBramsToolsUi.openUnifiedSubPageByRoute((BramsSettingsActivity) ctx, route);
            return;
        }
        try {
            Intent it = new Intent(ctx, BramsSettingsActivity.class);
            if ("themes".equals(route)) {
                it.putExtra("section", "themes");
            } else {
                it.putExtra("section", "typing");
                it.putExtra("gbrams_open_route", route);
            }
            it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            ctx.startActivity(it);
        } catch (Throwable ignore) {}
    }

    public static void openAdvancedExtensions(Context ctx) {
        if (ctx == null) return;
        if (ctx instanceof BramsSettingsActivity) {
            GBramsToolsUi.openUnifiedSubPageByRoute((BramsSettingsActivity) ctx, "toolbar_tools");
            return;
        }
        try {
            Intent it = new Intent(ctx, BramsSettingsActivity.class);
            it.putExtra("section", "typing");
            it.putExtra("gbrams_open_route", "toolbar_tools");
            it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            ctx.startActivity(it);
        } catch (Throwable ignore) {}
    }
}
