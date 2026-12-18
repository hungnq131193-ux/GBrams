package com.bramsgboard.mod;

import android.content.Context;
import android.content.SharedPreferences;
import com.liquidglass.kb.Prefs;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Complete, type-safe JSON Backup & Restore manager for GBrams 1.1.5:
 * - Captures & restores 100% of GBrams state across:
 *     1) brams_prefs ("brams_gboard_prefs": 236 themes, custom keycaps, 14 switches, 13 RGB modes,
 *        backlight, reflections, press color, spacebar gestures, languages, Telex/Simple Telex/VNI,
 *        Vietnamese tone rules, smart auto-correction)
 *     2) liquid_glass ("liquid_glass": LiquidGboard 18.6.3 toggles, 8 optical sliders & long-edit map)
 *     3) gboard_engine (live Gboard qvt preferences: number row, suggestion strip, hints, flick symbols,
 *        comma/period, switch key mode, auto-cap, double-space, glide, scrub delete, haptics, delay, font)
 *     4) gboard_patches & gboard_shortcuts ("gboard_patches_settings", "gboard_text_shortcuts")
 * - Preserves exact Java primitive wrapper types (boolean, int, float, long, string, string_set)
 *   so SharedPreferences.getInt / getFloat / getBoolean never suffer ClassCastException after restore.
 * - Backward-compatible with legacy "gboard.patches.backup" JSON files via safe reflection fallback.
 */
public final class GBramsBackupManager {
    public static final String FORMAT = "gbrams.backup";
    public static final String LEGACY_PATCHES_FORMAT = "gboard.patches.backup";
    public static final int SCHEMA_VERSION = 1;

    public static final String STORE_BRAMS = "brams_prefs";
    public static final String STORE_LIQUID = "liquid_glass";
    public static final String STORE_ENGINE = "gboard_engine";
    public static final String STORE_PATCHES = "gboard_patches";
    public static final String STORE_SHORTCUTS = "gboard_shortcuts";
    public static final String STORE_FOOTER_ORDER = "gboard_symbol_footer_order";
    public static final String STORE_CLIPBOARD = "gboard_clipboard";
    public static final String STORE_CLIPBOARD_LIMIT = "gboard_clipboard_content_limit";
    public static final String STORE_HABITS = "smart_habits";

    private static final String[] ENGINE_BOOL_KEYS = {
        GBramsEnginePrefs.KEY_NUMBER_ROW,
        GBramsEnginePrefs.KEY_SUGGESTION_STRIP,
        GBramsEnginePrefs.KEY_SHOW_SUGGESTIONS,
        GBramsEnginePrefs.KEY_SECONDARY_DIGITS,
        GBramsEnginePrefs.KEY_SECONDARY_SYMBOLS,
        GBramsEnginePrefs.KEY_FLICK_SYMBOLS,
        GBramsEnginePrefs.KEY_LANG_SWITCH,
        GBramsEnginePrefs.KEY_EMOJI_SWITCH,
        GBramsEnginePrefs.KEY_COMMA,
        GBramsEnginePrefs.KEY_PERIOD,
        GBramsEnginePrefs.KEY_AUTO_CORRECTION,
        GBramsEnginePrefs.KEY_AUTO_CAP,
        GBramsEnginePrefs.KEY_DOUBLE_SPACE_PERIOD,
        GBramsEnginePrefs.KEY_GLIDE,
        GBramsEnginePrefs.KEY_SCRUB_MOVE,
        GBramsEnginePrefs.KEY_SCRUB_DELETE,
        GBramsEnginePrefs.KEY_VIBRATE_ON,
        GBramsEnginePrefs.KEY_KEY_POPUP,
        GBramsEnginePrefs.KEY_SHOW_LAUNCHER_ICON,
        GBramsEnginePrefs.KEY_SYSTEM_FONT,
        GBramsEnginePrefs.KEY_KEY_BORDER,
        GBramsEnginePrefs.KEY_GBOARD_SOUND,
        GBramsEnginePrefs.KEY_VOICE_INPUT,
        GBramsEnginePrefs.KEY_ONDEVICE_VOICE,
        GBramsEnginePrefs.KEY_VOICE_AUTO_PUNCT,
        GBramsEnginePrefs.KEY_ENABLE_JETSON,
        GBramsEnginePrefs.KEY_ENHANCED_VOICE_TYPING,
        GBramsEnginePrefs.KEY_VOICE_AUTO_LANG_SWITCH,
        GBramsEnginePrefs.KEY_VOICE_DIRECT_DICTATION,
        GBramsEnginePrefs.KEY_USE_BLUETOOTH_MIC,
        GBramsEnginePrefs.KEY_AUTO_SHOW_TRANSLATE
    };

    private static final boolean[] ENGINE_BOOL_DEFAULTS = {
        false, // KEY_NUMBER_ROW
        true,  // KEY_SUGGESTION_STRIP
        true,  // KEY_SHOW_SUGGESTIONS
        true,  // KEY_SECONDARY_DIGITS
        false, // KEY_SECONDARY_SYMBOLS
        false, // KEY_FLICK_SYMBOLS
        true,  // KEY_LANG_SWITCH
        false, // KEY_EMOJI_SWITCH
        true,  // KEY_COMMA
        true,  // KEY_PERIOD
        false, // KEY_AUTO_CORRECTION
        true,  // KEY_AUTO_CAP
        true,  // KEY_DOUBLE_SPACE_PERIOD
        true,  // KEY_GLIDE
        false, // KEY_SCRUB_MOVE
        true,  // KEY_SCRUB_DELETE
        true,  // KEY_VIBRATE_ON
        false, // KEY_KEY_POPUP
        true,  // KEY_SHOW_LAUNCHER_ICON
        false, // KEY_SYSTEM_FONT
        true,  // KEY_KEY_BORDER
        true,  // KEY_GBOARD_SOUND
        true,  // KEY_VOICE_INPUT
        true,  // KEY_ONDEVICE_VOICE
        true,  // KEY_VOICE_AUTO_PUNCT
        true,  // KEY_ENABLE_JETSON
        true,  // KEY_ENHANCED_VOICE_TYPING
        true,  // KEY_VOICE_AUTO_LANG_SWITCH
        false, // KEY_VOICE_DIRECT_DICTATION
        false, // KEY_USE_BLUETOOTH_MIC
        false  // KEY_AUTO_SHOW_TRANSLATE
    };

    public static final class ParsedBackup {
        public final String format;
        public final int schemaVersion;
        public final String appVersion;
        public final long exportedAtMs;
        public final Map<String, Map<String, Object>> stores;
        public final boolean isLegacyPatchesFormat;
        public final int totalEntries;

        ParsedBackup(
                String format,
                int schemaVersion,
                String appVersion,
                long exportedAtMs,
                Map<String, Map<String, Object>> stores,
                boolean isLegacyPatchesFormat,
                int totalEntries) {
            this.format = format;
            this.schemaVersion = schemaVersion;
            this.appVersion = appVersion;
            this.exportedAtMs = exportedAtMs;
            this.stores = stores;
            this.isLegacyPatchesFormat = isLegacyPatchesFormat;
            this.totalEntries = totalEntries;
        }
    }

    public static final class RestoreSummary {
        public final int restoredEntries;
        public final int restoredStores;
        public final String sourceVersion;

        RestoreSummary(int restoredEntries, int restoredStores, String sourceVersion) {
            this.restoredEntries = restoredEntries;
            this.restoredStores = restoredStores;
            this.sourceVersion = sourceVersion;
        }
    }

    private GBramsBackupManager() {}

    public static String suggestBackupFileName() {
        SimpleDateFormat sdf = new SimpleDateFormat("yyyyMMdd-HHmm", Locale.US);
        return "GBrams-backup-" + sdf.format(new Date()) + ".json";
    }

    public static String exportToJson(Context ctx) {
        if (ctx == null) throw new IllegalArgumentException("Context required");
        Map<String, Map<String, Object>> stores = new LinkedHashMap<String, Map<String, Object>>();

        // Flush any buffered/dirty learned habit data & counters into BramsPrefs + smart_ime/ before snapshotting!
        Map<String, Object> habitsSnap = GBramsSmartEngine.exportHabitStore(ctx);

        SharedPreferences bramsSp = BramsPrefs.get(ctx);
        stores.put(STORE_BRAMS, snapshotSharedPrefs(bramsSp));
        if (habitsSnap != null && !habitsSnap.isEmpty()) {
            stores.put(STORE_HABITS, habitsSnap);
        }

        SharedPreferences liqSp = null;
        try {
            liqSp = Prefs.get(ctx);
        } catch (Throwable ignore) {}
        stores.put(STORE_LIQUID, snapshotSharedPrefs(liqSp));

        Map<String, Object> engMap = new LinkedHashMap<String, Object>();
        for (int i = 0; i < ENGINE_BOOL_KEYS.length; i++) {
            String k = ENGINE_BOOL_KEYS[i];
            engMap.put(k, Boolean.valueOf(GBramsEnginePrefs.getBool(ctx, k, ENGINE_BOOL_DEFAULTS[i])));
        }
        int vibMs = GBramsEnginePrefs.getStringInt(ctx, GBramsEnginePrefs.KEY_VIBRATION_MS, -1);
        if (vibMs > 0) {
            engMap.put(GBramsEnginePrefs.KEY_VIBRATION_MS, Integer.toString(vibMs));
        }
        int lpDelay = GBramsEnginePrefs.getLongPressDelayMs(ctx);
        engMap.put(GBramsEnginePrefs.KEY_LONG_PRESS_DELAY, Integer.toString(lpDelay));
        stores.put(STORE_ENGINE, engMap);

        Context app = ctx.getApplicationContext() != null ? ctx.getApplicationContext() : ctx;
        Context dpApp = null;
        if (android.os.Build.VERSION.SDK_INT >= 24) {
            try {
                dpApp = app.createDeviceProtectedStorageContext();
            } catch (Throwable ignore) {}
        }
        try {
            Map<String, Object> patchesSnap = snapshotSharedPrefs(app.getSharedPreferences("gboard_patches_settings", 0));
            if (dpApp != null) {
                patchesSnap.putAll(snapshotSharedPrefs(dpApp.getSharedPreferences("gboard_patches_settings", 0)));
            }
            stores.put(STORE_PATCHES, patchesSnap);

            Map<String, Object> shortcutsSnap = snapshotSharedPrefs(app.getSharedPreferences("gboard_text_shortcuts", 0));
            if (dpApp != null) {
                shortcutsSnap.putAll(snapshotSharedPrefs(dpApp.getSharedPreferences("gboard_text_shortcuts", 0)));
            }
            stores.put(STORE_SHORTCUTS, shortcutsSnap);

            Map<String, Object> footerSnap = snapshotSharedPrefs(app.getSharedPreferences("gboard_symbol_footer_order", 0));
            if (dpApp != null) {
                footerSnap.putAll(snapshotSharedPrefs(dpApp.getSharedPreferences("gboard_symbol_footer_order", 0)));
            }
            stores.put(STORE_FOOTER_ORDER, footerSnap);

            Map<String, Object> clipSnap = snapshotSharedPrefs(app.getSharedPreferences(GBramsToolsUi.PREF_FILE_CLIPBOARD, 0));
            if (dpApp != null) {
                clipSnap.putAll(snapshotSharedPrefs(dpApp.getSharedPreferences(GBramsToolsUi.PREF_FILE_CLIPBOARD, 0)));
            }
            String pinnedJson = GBramsToolsUi.exportPinnedClipsForBackup(ctx);
            if (pinnedJson != null && !"[]".equals(pinnedJson)) {
                clipSnap.put("__gbrams_pinned_clips_json__", pinnedJson);
            }
            stores.put(STORE_CLIPBOARD, clipSnap);

            Map<String, Object> clipLimSnap = snapshotSharedPrefs(app.getSharedPreferences(GBramsToolsUi.PREF_FILE_CLIPBOARD_LIMIT, 0));
            if (dpApp != null) {
                clipLimSnap.putAll(snapshotSharedPrefs(dpApp.getSharedPreferences(GBramsToolsUi.PREF_FILE_CLIPBOARD_LIMIT, 0)));
            }
            stores.put(STORE_CLIPBOARD_LIMIT, clipLimSnap);
        } catch (Throwable ignore) {}

        return encodeStoresToJson(stores, GBramsUpdater.currentVersion(ctx), System.currentTimeMillis());
    }

    private static Map<String, Object> snapshotSharedPrefs(SharedPreferences sp) {
        Map<String, Object> out = new LinkedHashMap<String, Object>();
        if (sp == null) return out;
        Map<String, ?> all = sp.getAll();
        if (all == null || all.isEmpty()) return out;
        ArrayList<String> keys = new ArrayList<String>(all.keySet());
        Collections.sort(keys);
        for (int i = 0; i < keys.size(); i++) {
            String k = keys.get(i);
            if (k == null) continue;
            Object v = all.get(k);
            if (v instanceof Boolean || v instanceof Integer || v instanceof Long
                    || v instanceof Float || v instanceof String) {
                out.put(k, v);
            } else if (v instanceof Set) {
                LinkedHashSet<String> copy = new LinkedHashSet<String>();
                for (Object item : (Set<?>) v) {
                    if (item instanceof String) copy.add((String) item);
                }
                out.put(k, copy);
            }
        }
        return out;
    }

    @SuppressWarnings("unchecked")
    public static String encodeStoresToJson(
            Map<String, Map<String, Object>> stores, String appVersion, long exportedAtMs) {
        StringBuilder sb = new StringBuilder(4096);
        sb.append("{\n");
        sb.append("  \"format\": ");
        appendJsonString(sb, FORMAT);
        sb.append(",\n  \"schemaVersion\": ").append(SCHEMA_VERSION);
        sb.append(",\n  \"appVersion\": ");
        appendJsonString(sb, appVersion != null ? appVersion : AppleHigUi.GBRAMS_VERSION);
        sb.append(",\n  \"exportedAtMs\": ").append(exportedAtMs);
        sb.append(",\n  \"stores\": {\n");

        if (stores != null) {
            ArrayList<String> storeNames = new ArrayList<String>(stores.keySet());
            for (int si = 0; si < storeNames.size(); si++) {
                String sName = storeNames.get(si);
                Map<String, Object> entries = stores.get(sName);
                if (si > 0) sb.append(",\n");
                sb.append("    ");
                appendJsonString(sb, sName);
                sb.append(": {");
                if (entries != null && !entries.isEmpty()) {
                    ArrayList<String> keys = new ArrayList<String>(entries.keySet());
                    Collections.sort(keys);
                    boolean wroteAny = false;
                    for (int ki = 0; ki < keys.size(); ki++) {
                        String key = keys.get(ki);
                        Object val = entries.get(key);
                        if (key == null || val == null) continue;
                        if (wroteAny) sb.append(",");
                        sb.append("\n      ");
                        appendJsonString(sb, key);
                        sb.append(": ");
                        appendTypedValueJson(sb, val);
                        wroteAny = true;
                    }
                    if (wroteAny) sb.append("\n    ");
                }
                sb.append("}");
            }
        }
        sb.append("\n  }\n}\n");
        return sb.toString();
    }

    private static void appendTypedValueJson(StringBuilder sb, Object val) {
        if (val instanceof Boolean) {
            sb.append("{\"t\":\"b\",\"v\":").append(((Boolean) val).booleanValue() ? "true" : "false").append("}");
        } else if (val instanceof Integer) {
            sb.append("{\"t\":\"i\",\"v\":").append(((Integer) val).intValue()).append("}");
        } else if (val instanceof Long) {
            sb.append("{\"t\":\"l\",\"v\":").append(((Long) val).longValue()).append("}");
        } else if (val instanceof Float || val instanceof Double) {
            float fv = ((Number) val).floatValue();
            if (Float.isNaN(fv) || Float.isInfinite(fv)) fv = 0f;
            sb.append("{\"t\":\"f\",\"v\":").append(Float.toString(fv)).append("}");
        } else if (val instanceof String) {
            sb.append("{\"t\":\"s\",\"v\":");
            appendJsonString(sb, (String) val);
            sb.append("}");
        } else if (val instanceof Set) {
            sb.append("{\"t\":\"ss\",\"v\":[");
            ArrayList<String> sorted = new ArrayList<String>();
            for (Object item : (Set<?>) val) {
                if (item instanceof String) sorted.add((String) item);
            }
            Collections.sort(sorted);
            for (int i = 0; i < sorted.size(); i++) {
                if (i > 0) sb.append(",");
                appendJsonString(sb, sorted.get(i));
            }
            sb.append("]}");
        } else {
            sb.append("{\"t\":\"s\",\"v\":");
            appendJsonString(sb, String.valueOf(val));
            sb.append("}");
        }
    }

    private static void appendJsonString(StringBuilder sb, String s) {
        sb.append('"');
        if (s != null) {
            for (int i = 0, n = s.length(); i < n; i++) {
                char c = s.charAt(i);
                switch (c) {
                    case '"': sb.append("\\\""); break;
                    case '\\': sb.append("\\\\"); break;
                    case '\b': sb.append("\\b"); break;
                    case '\f': sb.append("\\f"); break;
                    case '\n': sb.append("\\n"); break;
                    case '\r': sb.append("\\r"); break;
                    case '\t': sb.append("\\t"); break;
                    default:
                        if (c < 0x20) {
                            sb.append(String.format(Locale.US, "\\u%04x", Integer.valueOf((int) c)));
                        } else {
                            sb.append(c);
                        }
                        break;
                }
            }
        }
        sb.append('"');
    }

    @SuppressWarnings("unchecked")
    public static ParsedBackup decodeJsonToStores(String rawJson) {
        if (rawJson == null) {
            throw new IllegalArgumentException("Tệp sao lưu trống");
        }
        String cleaned = rawJson.trim();
        if (!cleaned.isEmpty() && cleaned.charAt(0) == '\uFEFF') {
            cleaned = cleaned.substring(1).trim();
        }
        if (cleaned.isEmpty()) {
            throw new IllegalArgumentException("Tệp sao lưu trống");
        }

        Object rootObj;
        try {
            rootObj = new GBramsUpdater.MiniJson(cleaned).parseValue();
        } catch (Throwable err) {
            throw new IllegalArgumentException("Định dạng JSON không hợp lệ", err);
        }
        if (!(rootObj instanceof Map)) {
            throw new IllegalArgumentException("Cấu trúc sao lưu không hợp lệ");
        }
        Map<String, Object> root = (Map<String, Object>) rootObj;
        Object fmtObj = root.get("format");
        String fmt = fmtObj instanceof String ? (String) fmtObj : "";

        if (LEGACY_PATCHES_FORMAT.equals(fmt)) {
            return new ParsedBackup(
                    LEGACY_PATCHES_FORMAT, 2, "legacy", 0L,
                    Collections.<String, Map<String, Object>>emptyMap(), true, 1);
        }
        if (!FORMAT.equals(fmt)) {
            throw new IllegalArgumentException("Tệp không phải bản sao lưu của GBrams");
        }

        int schema = root.get("schemaVersion") instanceof Number
                ? ((Number) root.get("schemaVersion")).intValue()
                : -1;
        if (schema < 1 || schema > SCHEMA_VERSION) {
            throw new IllegalArgumentException("Phiên bản tệp sao lưu không được hỗ trợ: " + schema);
        }

        String appVer = root.get("appVersion") instanceof String ? (String) root.get("appVersion") : "";
        long exportedMs = root.get("exportedAtMs") instanceof Number
                ? ((Number) root.get("exportedAtMs")).longValue()
                : 0L;

        Object storesObj = root.get("stores");
        if (!(storesObj instanceof Map)) {
            throw new IllegalArgumentException("Thiếu dữ liệu stores trong tệp sao lưu");
        }
        Map<String, Object> rawStores = (Map<String, Object>) storesObj;
        Map<String, Map<String, Object>> decodedStores = new LinkedHashMap<String, Map<String, Object>>();
        int totalEntries = 0;

        for (Map.Entry<String, Object> se : rawStores.entrySet()) {
            String storeName = se.getKey();
            if (storeName == null || !(se.getValue() instanceof Map)) continue;
            Map<String, Object> rawEntries = (Map<String, Object>) se.getValue();
            Map<String, Object> parsedEntries = new LinkedHashMap<String, Object>();
            for (Map.Entry<String, Object> ee : rawEntries.entrySet()) {
                String k = ee.getKey();
                if (k == null || !(ee.getValue() instanceof Map)) continue;
                Object typed = decodeTypedEntry((Map<String, Object>) ee.getValue());
                if (typed != null) {
                    parsedEntries.put(k, typed);
                    totalEntries++;
                }
            }
            decodedStores.put(storeName, parsedEntries);
        }
        if (decodedStores.isEmpty()) {
            throw new IllegalArgumentException("Tệp sao lưu không chứa mục cài đặt nào");
        }
        return new ParsedBackup(fmt, schema, appVer, exportedMs, decodedStores, false, totalEntries);
    }

    private static Object decodeTypedEntry(Map<String, Object> entry) {
        Object tObj = entry.get("t");
        Object vObj = entry.get("v");
        if (!(tObj instanceof String) || vObj == null) return null;
        String t = (String) tObj;
        if ("b".equals(t)) {
            return (vObj instanceof Boolean) ? vObj : Boolean.valueOf("true".equalsIgnoreCase(String.valueOf(vObj)));
        } else if ("i".equals(t)) {
            if (vObj instanceof Number) return Integer.valueOf(((Number) vObj).intValue());
            try { return Integer.valueOf(Integer.parseInt(String.valueOf(vObj))); } catch (Throwable ignore) { return null; }
        } else if ("l".equals(t)) {
            if (vObj instanceof Number) return Long.valueOf(((Number) vObj).longValue());
            try { return Long.valueOf(Long.parseLong(String.valueOf(vObj))); } catch (Throwable ignore) { return null; }
        } else if ("f".equals(t)) {
            if (vObj instanceof Number) return Float.valueOf(((Number) vObj).floatValue());
            try { return Float.valueOf(Float.parseFloat(String.valueOf(vObj))); } catch (Throwable ignore) { return null; }
        } else if ("s".equals(t)) {
            return vObj instanceof String ? vObj : String.valueOf(vObj);
        } else if ("ss".equals(t) && vObj instanceof List) {
            LinkedHashSet<String> set = new LinkedHashSet<String>();
            for (Object item : (List<?>) vObj) {
                if (item instanceof String) set.add((String) item);
            }
            return set;
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    private static void writeStoreToSharedPrefs(SharedPreferences sp, Map<String, Object> entries, boolean clearFirst) {
        if (sp == null || entries == null) return;
        SharedPreferences.Editor ed = sp.edit();
        if (clearFirst) {
            ed.clear();
        }
        for (Map.Entry<String, Object> e : entries.entrySet()) {
            String k = e.getKey();
            Object v = e.getValue();
            if (k == null || v == null) continue;
            if (v instanceof Boolean) {
                ed.putBoolean(k, ((Boolean) v).booleanValue());
            } else if (v instanceof Integer) {
                ed.putInt(k, ((Integer) v).intValue());
            } else if (v instanceof Long) {
                ed.putLong(k, ((Long) v).longValue());
            } else if (v instanceof Float) {
                ed.putFloat(k, ((Float) v).floatValue());
            } else if (v instanceof String) {
                ed.putString(k, (String) v);
            } else if (v instanceof Set) {
                ed.putStringSet(k, (Set<String>) v);
            }
        }
        ed.commit();
    }

    public static RestoreSummary restoreFromJson(Context ctx, String rawJson) {
        if (ctx == null) throw new IllegalArgumentException("Context required");
        ParsedBackup parsed = decodeJsonToStores(rawJson);

        if (parsed.isLegacyPatchesFormat) {
            try {
                Class<?> mgrCls = Class.forName("dev.jason.gboardpatches.extension.backuprestore.GboardPatchesBackupManager");
                mgrCls.getMethod("restoreBackup", Context.class, String.class).invoke(null, ctx, rawJson);
                return new RestoreSummary(1, 1, "Gboard Patches");
            } catch (Throwable err) {
                throw new IllegalArgumentException("Không thể nhập tệp sao lưu định dạng cũ", err);
            }
        }

        int appliedStores = 0;
        int appliedEntries = 0;

        Map<String, Object> bramsMap = parsed.stores.get(STORE_BRAMS);
        if (bramsMap != null) {
            writeStoreToSharedPrefs(BramsPrefs.get(ctx), bramsMap, true);
            appliedStores++;
            appliedEntries += bramsMap.size();
        }

        Map<String, Object> liqMap = parsed.stores.get(STORE_LIQUID);
        if (liqMap != null) {
            try {
                writeStoreToSharedPrefs(Prefs.get(ctx), liqMap, true);
                appliedStores++;
                appliedEntries += liqMap.size();
            } catch (Throwable ignore) {}
        }

        Map<String, Object> engMap = parsed.stores.get(STORE_ENGINE);
        if (engMap != null) {
            for (int i = 0; i < ENGINE_BOOL_KEYS.length; i++) {
                String k = ENGINE_BOOL_KEYS[i];
                Object v = engMap.get(k);
                if (v instanceof Boolean) {
                    boolean bv = ((Boolean) v).booleanValue();
                    if (GBramsEnginePrefs.KEY_SHOW_LAUNCHER_ICON.equals(k)) {
                        GBramsEnginePrefs.setLauncherIconEnabled(ctx, bv);
                    } else {
                        GBramsEnginePrefs.putBool(ctx, k, bv);
                    }
                }
            }
            Object vibObj = engMap.get(GBramsEnginePrefs.KEY_VIBRATION_MS);
            if (vibObj instanceof String) {
                try {
                    GBramsEnginePrefs.setVibrationDurationMs(ctx, Integer.parseInt((String) vibObj));
                } catch (Throwable ignore) {}
            } else if (vibObj instanceof Number) {
                GBramsEnginePrefs.setVibrationDurationMs(ctx, ((Number) vibObj).intValue());
            } else {
                GBramsEnginePrefs.removeKey(ctx, GBramsEnginePrefs.KEY_VIBRATION_MS);
            }

            Object lpObj = engMap.get(GBramsEnginePrefs.KEY_LONG_PRESS_DELAY);
            if (lpObj instanceof String) {
                try {
                    GBramsEnginePrefs.setLongPressDelayMs(ctx, Integer.parseInt((String) lpObj));
                } catch (Throwable ignore) {}
            } else if (lpObj instanceof Number) {
                GBramsEnginePrefs.setLongPressDelayMs(ctx, ((Number) lpObj).intValue());
            }
            appliedStores++;
            appliedEntries += engMap.size();
        }

        Context app = ctx.getApplicationContext() != null ? ctx.getApplicationContext() : ctx;
        Map<String, Object> patchesMap = parsed.stores.get(STORE_PATCHES);
        if (patchesMap != null && !patchesMap.isEmpty()) {
            try {
                writeStoreToSharedPrefs(app.getSharedPreferences("gboard_patches_settings", 0), patchesMap, false);
                if (android.os.Build.VERSION.SDK_INT >= 24) {
                    try {
                        Context dp = app.createDeviceProtectedStorageContext();
                        if (dp != null) {
                            writeStoreToSharedPrefs(dp.getSharedPreferences("gboard_patches_settings", 0), patchesMap, false);
                        }
                    } catch (Throwable ignore) {}
                }
                appliedStores++;
                appliedEntries += patchesMap.size();
            } catch (Throwable ignore) {}
        }
        Map<String, Object> shortcutsMap = parsed.stores.get(STORE_SHORTCUTS);
        if (shortcutsMap != null && !shortcutsMap.isEmpty()) {
            try {
                writeStoreToSharedPrefs(app.getSharedPreferences("gboard_text_shortcuts", 0), shortcutsMap, false);
                if (android.os.Build.VERSION.SDK_INT >= 24) {
                    try {
                        Context dp = app.createDeviceProtectedStorageContext();
                        if (dp != null) {
                            writeStoreToSharedPrefs(dp.getSharedPreferences("gboard_text_shortcuts", 0), shortcutsMap, false);
                        }
                    } catch (Throwable ignore) {}
                }
                GBramsSmartEngine.invalidateTextShortcutsCache();
                try {
                    Class.forName("dev.jason.gboardpatches.extension.textshortcuts.GboardTextShortcutsSettings")
                            .getMethod("invalidateCache").invoke(null);
                } catch (Throwable ignore) {}
                appliedStores++;
                appliedEntries += shortcutsMap.size();
            } catch (Throwable ignore) {}
        }

        Map<String, Object> footerMap = parsed.stores.get(STORE_FOOTER_ORDER);
        if (footerMap != null && !footerMap.isEmpty()) {
            try {
                writeStoreToSharedPrefs(app.getSharedPreferences("gboard_symbol_footer_order", 0), footerMap, false);
                if (android.os.Build.VERSION.SDK_INT >= 24) {
                    try {
                        Context dp = app.createDeviceProtectedStorageContext();
                        if (dp != null) {
                            writeStoreToSharedPrefs(dp.getSharedPreferences("gboard_symbol_footer_order", 0), footerMap, false);
                        }
                    } catch (Throwable ignore) {}
                }
                GBramsGboardPatchesUi.invalidateFooterOrderRuntime();
                appliedStores++;
                appliedEntries += footerMap.size();
            } catch (Throwable ignore) {}
        }

        Map<String, Object> clipMap = parsed.stores.get(STORE_CLIPBOARD);
        if (clipMap != null && !clipMap.isEmpty()) {
            try {
                Map<String, Object> cleanClipPrefs = new LinkedHashMap<String, Object>(clipMap);
                Object pinnedJsonObj = cleanClipPrefs.remove("__gbrams_pinned_clips_json__");
                writeStoreToSharedPrefs(app.getSharedPreferences(GBramsToolsUi.PREF_FILE_CLIPBOARD, 0), cleanClipPrefs, false);
                if (android.os.Build.VERSION.SDK_INT >= 24) {
                    try {
                        Context dp = app.createDeviceProtectedStorageContext();
                        if (dp != null) {
                            writeStoreToSharedPrefs(dp.getSharedPreferences(GBramsToolsUi.PREF_FILE_CLIPBOARD, 0), cleanClipPrefs, false);
                        }
                    } catch (Throwable ignore) {}
                }
                if (pinnedJsonObj instanceof String) {
                    GBramsToolsUi.restorePinnedClipsFromBackup(ctx, (String) pinnedJsonObj);
                }
                GBramsEnginePrefs.removeKey(ctx, GBramsToolsUi.GBOARD_KEY_CLIP_THRESHOLD_TIME);
                appliedStores++;
                appliedEntries += clipMap.size();
            } catch (Throwable ignore) {}
        }

        Map<String, Object> clipLimMap = parsed.stores.get(STORE_CLIPBOARD_LIMIT);
        if (clipLimMap != null && !clipLimMap.isEmpty()) {
            try {
                writeStoreToSharedPrefs(app.getSharedPreferences(GBramsToolsUi.PREF_FILE_CLIPBOARD_LIMIT, 0), clipLimMap, false);
                if (android.os.Build.VERSION.SDK_INT >= 24) {
                    try {
                        Context dp = app.createDeviceProtectedStorageContext();
                        if (dp != null) {
                            writeStoreToSharedPrefs(dp.getSharedPreferences(GBramsToolsUi.PREF_FILE_CLIPBOARD_LIMIT, 0), clipLimMap, false);
                        }
                    } catch (Throwable ignore) {}
                }
                appliedStores++;
                appliedEntries += clipLimMap.size();
            } catch (Throwable ignore) {}
        }

        // Restore learned habit dictionaries (VI/EN format-402 history + user blacklist + sentence counters)
        Map<String, Object> habitsMap = parsed.stores.get(STORE_HABITS);
        if (habitsMap != null && !habitsMap.isEmpty()) {
            if (GBramsSmartEngine.restoreHabitStore(ctx, habitsMap)) {
                appliedStores++;
                appliedEntries += habitsMap.size();
            }
        }

        // Reload 100% of in-memory caches immediately without requiring process restart
        BramsEffects.reloadPrefs(ctx);
        BramsSound.reloadPrefsAfterRestore(ctx);
        BramsHaptics.invalidateStrengthCache();
        BramsSpacebarController.reloadPrefsAfterRestore(ctx);
        GBramsEnginePrefs.reloadCachesAfterRestore(ctx);
        GBramsSmartEngine.reloadPrefsAfterRestore(ctx);
        GBramsToolsUi.invalidatePatchPrefsCache();
        GBramsGboardPatchesUi.invalidateRuntimeCache();
        GBramsToolsUi.applyLiveSuggestionDividers(ctx, GBramsToolsUi.isHideSuggestionDividersEnabled(ctx));
        BramsThemes.reloadAllPrefsAfterRestore(ctx);

        return new RestoreSummary(appliedEntries, appliedStores, parsed.appVersion);
    }
}
