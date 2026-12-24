package com.bramsgboard.mod;

import android.app.Dialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.text.TextUtils;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import com.liquidglass.kb.Prefs;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Unified Apple HIG sub-pages for GBrams 1.1.7:
 * Consolidates Personal Dictionary & Text Shortcuts, Learned Habit Statistics,
 * Clipboard, Voice Typing, Emoji & Expressions, Live Translate & Web Search,
 * Toolbar Extensions, One-Handed / Split / Physical Keyboard, and Privacy
 * into one consistent native Apple HIG interface (eliminating legacy Gboard screens).
 */
public final class GBramsToolsUi {
    public static final String PREF_FILE_SHORTCUTS = "gboard_text_shortcuts";
    public static final String PREF_FILE_PATCHES = "gboard_patches_settings";
    public static final String PREF_FILE_INCOGNITO = "gboard_manual_incognito";
    public static final String PREF_FILE_AI_WRITING_TOOLS = "gboard_ai_writing_tools";
    public static final String PREF_FILE_CLIPBOARD = "gboard_clipboard";
    public static final String PREF_FILE_CLIPBOARD_LIMIT = "gboard_clipboard_content_limit";

    public static final String PREF_CLIPBOARD_MIGRATED_133 = "brams_clipboard_migrated_v133";
    public static final String PREF_CLIPBOARD_MIGRATED_133_TOP10 = "brams_clipboard_migrated_v133_top10";
    public static final String KEY_CLIP_ENABLED = "pref_clipboard_enabled";
    public static final String KEY_CLIP_TTL_MS = "pref_clipboard_ttl_ms";
    public static final String KEY_CLIP_TTL_CUSTOM_MIN = "pref_clipboard_ttl_custom_minutes";
    public static final String KEY_CLIP_MAX_COUNT = "pref_clipboard_max_count";
    public static final String KEY_CLIP_MAX_COUNT_CUSTOM = "pref_clipboard_max_count_custom";
    public static final String KEY_CLIP_COLUMN_COUNT = "pref_clipboard_column_count";
    public static final String KEY_CLIP_CLEAR_ALL_BTN = "pref_clipboard_clear_all_button";
    public static final String KEY_CLIP_BACKSPACE_BTN = "pref_clipboard_backspace_button";
    public static final String KEY_CLIP_SAMSUNG_MODE = "pref_clipboard_samsung_mode";
    public static final String KEY_CLIP_SHOW_CREATION_TIME = "pref_clipboard_show_creation_time";
    public static final String KEY_CLIP_SHOW_COUNTDOWN = "pref_clipboard_show_countdown";
    public static final String KEY_CLIP_SHOW_ORDER_INDEX = "pref_clipboard_show_order_index";
    public static final String KEY_CLIP_TEXT_CHAR_LIMIT = "pref_clipboard_text_char_limit";
    public static final String GBOARD_KEY_CLIP_THRESHOLD_TIME = "clipboard_unpinned_item_threshold_time";

    public static final int CLIP_RETENTION_INFINITE = 0;
    public static final int CLIP_RETENTION_1H = 1;
    public static final int CLIP_RETENTION_24H = 2;
    public static final int CLIP_RETENTION_3D = 3;
    public static final int CLIP_RETENTION_7D = 4;
    public static final String[] CLIP_AUTO_DELETE_LABELS_VI = new String[]{
        "1 giờ", "24 giờ", "3 ngày", "7 ngày"
    };
    public static final String[] CLIP_MAX_COUNT_LABELS_VI = new String[]{
        "10", "20", "30", "50"
    };
    public static final int[] CLIP_MAX_COUNT_VALUES = new int[]{
        10, 20, 30, 50
    };
    public static final String[] CLIP_COLUMN_LABELS_VI = new String[]{
        "1 cột", "2 cột", "3 cột"
    };

    public static final String PREF_VOICE_DICTATION_MODE = "brams_voice_dictation_mode";
    public static final String PREF_VOICE_STREAMING_MIGRATED_132 = "brams_voice_streaming_v132";
    public static final String KEY_ADV_VOICE_ENABLED = "pref_advanced_voice_typing_enabled";
    public static final String KEY_ADV_VOICE_BACKEND = "pref_advanced_voice_backend";
    public static final String KEY_ADV_VOICE_DISABLE_BEEP = "pref_advanced_voice_disable_voice_beep";
    public static final String KEY_BT_MIC_OVERRIDE = "pref_use_bluetooth_microphone_override_enabled";
    public static final String KEY_AI_WRITING_TOOLS_ENABLED = "pref_ai_writing_tools_enabled";

    public static final int VOICE_MODE_STANDARD = 0;
    public static final int VOICE_MODE_ADVANCED = 1;
    public static final int VOICE_MODE_RAMBLER = 2;
    public static final String[] VOICE_MODE_LABELS_VI = new String[]{
        "Tiêu chuẩn", "Nâng cao", "AI Rambler"
    };

    public interface VoiceRuntimeBridge {
        void updateOfficialRamblerSelection(boolean enabled);
        void writePatchesVoiceConfig(Context ctx, boolean advEnabled, String backend);
        boolean readPatchesVoiceEnabled(Context ctx);
        boolean readDisableVoiceBeep(Context ctx);
        void writeDisableVoiceBeep(Context ctx, boolean disable);
        boolean readBluetoothMicOverride(Context ctx);
        void writeBluetoothMicOverride(Context ctx, boolean enabled);
        void ensureAiVoiceCommandsEnabled(Context ctx);
    }

    public static final String KEY_SC_ENABLED = "pref_text_shortcuts_enabled";
    public static final String KEY_SC_MODE = "pref_text_shortcuts_mode";
    public static final String KEY_SC_ENTRIES = "pref_text_shortcuts_entries";

    public static final String KEY_AP_COUNT_ENABLED = "pref_access_point_count_enabled";
    public static final String KEY_AP_COUNT_VALUE = "pref_access_point_count_value";
    public static final String KEY_HIDE_SUGGESTION_DIVIDERS = "pref_toolbar_round_chips_hide_suggestion_dividers";
    public static final int MIN_ACCESS_POINT_COUNT = 3;
    public static final int MAX_ACCESS_POINT_COUNT = 8;
    public static final int DEFAULT_ACCESS_POINT_COUNT = 6;
    public static final String[] ACCESS_POINT_COUNT_LABELS = new String[]{
        "3", "4", "5", "6", "7", "8"
    };

    private static volatile java.lang.reflect.Field sAccessPointsMaxField;
    private static volatile boolean sAccessPointsMaxFieldResolved;
    private static volatile Boolean sCachedHideSuggestionDividers;

    private static volatile Integer sCachedVoiceMode;
    private static volatile Boolean sCachedVoiceBtMic;
    private static volatile Boolean sCachedVoiceBeepDisabled;
    private static volatile java.lang.reflect.Method sRamblerUpdateMethod;
    private static volatile boolean sRamblerMethodResolved;
    private static volatile java.lang.reflect.Method sAdvVoiceWriteEnabledMethod;
    private static volatile java.lang.reflect.Method sAdvVoiceWriteBackendMethod;
    private static volatile java.lang.reflect.Method sAdvVoiceWriteBeepMethod;
    private static volatile boolean sAdvVoiceMethodsResolved;

    private static final VoiceRuntimeBridge PROD_VOICE_BRIDGE = new VoiceRuntimeBridge() {
        @Override
        public void updateOfficialRamblerSelection(boolean enabled) {
            try {
                if (!sRamblerMethodResolved) {
                    Class<?> cls = Class.forName(
                            "dev.jason.gboardpatches.extension.rambler.GboardRamblerOfficialSelectionRuntime");
                    sRamblerUpdateMethod = cls.getMethod("updateOfficialSelection", Boolean.TYPE);
                    sRamblerMethodResolved = true;
                }
                if (sRamblerUpdateMethod != null) {
                    sRamblerUpdateMethod.invoke(null, Boolean.valueOf(enabled));
                }
            } catch (Throwable ignore) {
                sRamblerMethodResolved = true;
            }
        }

        private void resolveAdvVoiceMethods() {
            if (sAdvVoiceMethodsResolved) return;
            try {
                Class<?> cls = Class.forName(
                        "dev.jason.gboardpatches.extension.advancedvoice.GboardAdvancedVoiceSettings");
                sAdvVoiceWriteEnabledMethod = cls.getMethod("writeEnabled", Context.class, Boolean.TYPE);
                sAdvVoiceWriteBackendMethod = cls.getMethod("writeBackend", Context.class, String.class);
                sAdvVoiceWriteBeepMethod = cls.getMethod("writeDisableVoiceBeep", Context.class, Boolean.TYPE);
            } catch (Throwable ignore) {}
            sAdvVoiceMethodsResolved = true;
        }

        @Override
        public void writePatchesVoiceConfig(Context ctx, boolean advEnabled, String backend) {
            if (ctx != null) {
                putSyncedBool(ctx, PREF_FILE_PATCHES, KEY_ADV_VOICE_ENABLED, advEnabled);
                putSyncedString(ctx, PREF_FILE_PATCHES, KEY_ADV_VOICE_BACKEND, backend);
                resolveAdvVoiceMethods();
                try {
                    if (sAdvVoiceWriteEnabledMethod != null) {
                        sAdvVoiceWriteEnabledMethod.invoke(null, ctx, Boolean.valueOf(advEnabled));
                    }
                    if (sAdvVoiceWriteBackendMethod != null) {
                        sAdvVoiceWriteBackendMethod.invoke(null, ctx, backend);
                    }
                } catch (Throwable ignore) {}
            }
        }

        @Override
        public boolean readPatchesVoiceEnabled(Context ctx) {
            return ctx == null || readSyncedBool(ctx, PREF_FILE_PATCHES, KEY_ADV_VOICE_ENABLED, true);
        }

        @Override
        public boolean readDisableVoiceBeep(Context ctx) {
            return ctx != null && readSyncedBool(ctx, PREF_FILE_PATCHES, KEY_ADV_VOICE_DISABLE_BEEP, false);
        }

        @Override
        public void writeDisableVoiceBeep(Context ctx, boolean disable) {
            if (ctx != null) {
                putSyncedBool(ctx, PREF_FILE_PATCHES, KEY_ADV_VOICE_DISABLE_BEEP, disable);
                resolveAdvVoiceMethods();
                try {
                    if (sAdvVoiceWriteBeepMethod != null) {
                        sAdvVoiceWriteBeepMethod.invoke(null, ctx, Boolean.valueOf(disable));
                    }
                } catch (Throwable ignore) {}
            }
        }

        @Override
        public boolean readBluetoothMicOverride(Context ctx) {
            return ctx != null && readSyncedBool(ctx, PREF_FILE_PATCHES, KEY_BT_MIC_OVERRIDE, false);
        }

        @Override
        public void writeBluetoothMicOverride(Context ctx, boolean enabled) {
            if (ctx != null) {
                putSyncedBool(ctx, PREF_FILE_PATCHES, KEY_BT_MIC_OVERRIDE, enabled);
            }
        }

        @Override
        public void ensureAiVoiceCommandsEnabled(Context ctx) {
            if (ctx != null) {
                putSyncedBool(ctx, PREF_FILE_AI_WRITING_TOOLS, KEY_AI_WRITING_TOOLS_ENABLED, true);
            }
        }
    };

    private static volatile VoiceRuntimeBridge sVoiceBridge = PROD_VOICE_BRIDGE;

    public static VoiceRuntimeBridge getVoiceRuntimeBridgeForTest() {
        return sVoiceBridge;
    }

    public static void setVoiceRuntimeBridgeForTest(VoiceRuntimeBridge bridge) {
        sVoiceBridge = (bridge != null) ? bridge : PROD_VOICE_BRIDGE;
    }

    public static void resetVoiceTestState() {
        sCachedVoiceMode = null;
        sCachedVoiceBtMic = null;
        sCachedVoiceBeepDisabled = null;
    }

    public static final String[] SC_MODE_LABELS_VI = new String[]{
        "Hiện gợi ý", "Tự bung khi Cách", "Cả hai"
    };
    public static final String[] ONE_HANDED_LABELS_VI = new String[]{
        "Tắt", "Tay trái", "Tay phải"
    };

    public static final class ShortcutEntry {
        public final String shortcut;
        public final String phrase;

        public ShortcutEntry(String shortcut, String phrase) {
            this.shortcut = shortcut != null ? shortcut : "";
            this.phrase = phrase != null ? phrase : "";
        }
    }

    private GBramsToolsUi() {}

    public static String routeForGboardHeader(int headerResId) {
        if (headerResId == GBramsEnginePrefs.HEADER_THEME) return "themes";
        if (headerResId == GBramsEnginePrefs.HEADER_LANGUAGE) return "lang";
        if (headerResId == GBramsEnginePrefs.HEADER_DICTIONARY || headerResId == 0x7f140a76) return "dict";
        if (headerResId == GBramsEnginePrefs.HEADER_CLIPBOARD) return "clipboard";
        if (headerResId == GBramsEnginePrefs.HEADER_VOICE
                || headerResId == 0x7f140a73
                || headerResId == 0x7f140a7f) {
            return "voice";
        }
        if (headerResId == GBramsEnginePrefs.HEADER_EXPRESSION) return "emoji";
        if (headerResId == GBramsEnginePrefs.HEADER_TRANSLATE) return "translate";
        if (headerResId == GBramsEnginePrefs.HEADER_PREFERENCES
                || headerResId == 0x7f140a77
                || headerResId == 0x7f140a7d) {
            return "layout_adv";
        }
        if (headerResId == GBramsEnginePrefs.HEADER_PRIVACY
                || headerResId == 0x7f140a69
                || headerResId == 0x7f140a72) {
            return "privacy";
        }
        return "typing";
    }

    public static void openUnifiedSubPageByRoute(final BramsSettingsActivity act, String route) {
        if (act == null || route == null) return;
        if ("themes".equals(route)) {
            act.switchToTab(0);
            return;
        }
        if ("sound".equals(route)) {
            act.switchToTab(1);
            return;
        }
        if ("lights".equals(route)) {
            act.switchToTab(2);
            return;
        }
        if ("typing".equals(route)) {
            act.switchToTab(3);
            return;
        }
        act.switchToTab(3);
        if ("lang".equals(route)) {
            act.openLanguageSettingsSubPage();
        } else if ("habit_stats".equals(route)) {
            openHabitStatsSubPage(act);
        } else if ("dict".equals(route)) {
            act.openSubPage("Bàn phím", "Từ điển & Gõ tắt", new BramsSettingsActivity.SubPageBuilder() {
                @Override
                public void populate(BramsSettingsActivity a, LinearLayout host) {
                    populateDictionaryPage(a, host);
                }
            });
        } else if ("clipboard".equals(route)) {
            act.openSubPage("Bàn phím", "Bảng nhớ tạm", new BramsSettingsActivity.SubPageBuilder() {
                @Override
                public void populate(BramsSettingsActivity a, LinearLayout host) {
                    populateClipboardPage(a, host);
                }
            });
        } else if ("notes".equals(route)) {
            act.openSubPage("Bàn phím", "Ghi chú", new BramsSettingsActivity.SubPageBuilder() {
                @Override
                public void populate(BramsSettingsActivity a, LinearLayout host) {
                    populateNotesPage(a, host);
                }
            });
        } else if (route.startsWith("note_edit:")) {
            long noteId = 0L;
            try { noteId = Long.parseLong(route.substring("note_edit:".length())); } catch (Throwable ignore) {}
            String prefill = null;
            try {
                android.content.Intent li = act.getIntent();
                if (li != null) {
                    prefill = li.getStringExtra("gbrams_note_prefill");
                    li.removeExtra("gbrams_note_prefill");
                }
            } catch (Throwable ignore) {}
            GBramsClipPanel.showNoteEditorDialog(act, noteId, prefill, new Runnable() {
                @Override public void run() { act.refreshActiveSubPageIfOpen(); }
            });
        } else if ("voice".equals(route)) {
            act.openSubPage("Bàn phím", "Nhập liệu giọng nói", new BramsSettingsActivity.SubPageBuilder() {
                @Override
                public void populate(BramsSettingsActivity a, LinearLayout host) {
                    populateVoicePage(a, host);
                }
            });
        } else if ("emoji".equals(route)) {
            act.openSubPage("Bàn phím", "Emoji, Nhãn dán & GIF", new BramsSettingsActivity.SubPageBuilder() {
                @Override
                public void populate(BramsSettingsActivity a, LinearLayout host) {
                    populateEmojiPage(a, host);
                }
            });
        } else if ("translate".equals(route)) {
            act.openSubPage("Bàn phím", "Dịch & Tìm kiếm nhanh", new BramsSettingsActivity.SubPageBuilder() {
                @Override
                public void populate(BramsSettingsActivity a, LinearLayout host) {
                    populateTranslatePage(a, host);
                }
            });
        } else if ("toolbar_tools".equals(route)) {
            act.openSubPage("Bàn phím", "Thanh công cụ & Thao tác nhanh", new BramsSettingsActivity.SubPageBuilder() {
                @Override
                public void populate(BramsSettingsActivity a, LinearLayout host) {
                    populateToolbarToolsPage(a, host);
                }
            });
        } else if ("layout_adv".equals(route)) {
            act.openSubPage("Bàn phím", "Một tay & Bàn phím rời", new BramsSettingsActivity.SubPageBuilder() {
                @Override
                public void populate(BramsSettingsActivity a, LinearLayout host) {
                    populateAdvancedLayoutPage(a, host);
                }
            });
        } else if ("privacy".equals(route)) {
            act.openSubPage("Bàn phím", "Quyền riêng tư", new BramsSettingsActivity.SubPageBuilder() {
                @Override
                public void populate(BramsSettingsActivity a, LinearLayout host) {
                    populatePrivacyPage(a, host);
                }
            });
        } else if ("donate".equals(route)) {
            act.openDonateSubPage();
        }
    }

    public static void openHabitStatsSubPage(final BramsSettingsActivity act) {
        if (act == null) return;
        String backLbl = act.getCurrentTabLabel();
        act.openSubPage(backLbl != null ? backLbl : "Bàn phím", "Dữ liệu thói quen đã học", new BramsSettingsActivity.SubPageBuilder() {
            @Override
            public void populate(BramsSettingsActivity a, LinearLayout host) {
                populateHabitStatsPage(a, host);
            }
        });
    }

    public static String formatHabitSummaryBadge(Context ctx) {
        GBramsSmartEngine.HabitStats st = GBramsSmartEngine.getLearnedHabitStats(ctx);
        int words = st.totalWords() + st.emailCount;
        if (words == 0 && st.contextPhraseCount == 0) {
            return st.analyzedSentenceCount > 0 ? (st.analyzedSentenceCount + " câu") : "Chưa có dữ liệu";
        }
        if (st.contextPhraseCount > 0) {
            return words + " từ · " + st.contextPhraseCount + " cụm";
        }
        return words + " từ";
    }

    // =========================================================================
    // 1. THỐNG KÊ THÓI QUEN ĐÃ HỌC (Item 5)
    // =========================================================================

    public static String[][] buildVocabularyStatRows(GBramsSmartEngine.HabitStats stats) {
        int totalW = stats != null ? stats.totalWords() : 0;
        int accW = stats != null ? stats.accentedWordCount : 0;
        int plainW = Math.max(0, totalW - accW);
        int freqW = stats != null ? stats.frequentWordCount : 0;
        return new String[][]{
            {"Tổng từ vựng đang lưu", totalW + " từ"},
            {"Từ có dấu Tiếng Việt", accW + " từ"},
            {"Từ không dấu & ngoại ngữ", plainW + " từ"},
            {"Từ gõ thường xuyên", freqW + " từ"}
        };
    }

    public static String[][] buildContextPhraseStatRows(GBramsSmartEngine.HabitStats stats) {
        int phrases = stats != null ? stats.contextPhraseCount : 0;
        int starters = stats != null ? stats.sentenceStarterCount : 0;
        int strong = stats != null ? stats.strongContextCount : 0;
        int sentences = stats != null ? stats.analyzedSentenceCount : 0;
        String density = sentences > 0
                ? String.format(java.util.Locale.US, "%.1f cụm/câu", (float) phrases / sentences)
                : "0.0 cụm/câu";
        return new String[][]{
            {"Liên kết từ tiếp theo (N-gram)", phrases + " cụm"},
            {"Mẫu từ mở đầu câu", starters + " mẫu"},
            {"Ngữ cảnh lặp lại cao", strong + " cụm"},
            {"Mật độ học trung bình", density}
        };
    }

    public static void populateHabitStatsPage(final BramsSettingsActivity act, final LinearLayout host) {
        final AppleHigUi.HigPalette p = act.hig;
        final Context ctx = act;
        host.removeAllViews();

        final GBramsSmartEngine.HabitStats stats = GBramsSmartEngine.getLearnedHabitStats(ctx);
        if (!GBramsSmartEngine.isReady()) {
            GBramsSmartEngine.ensureInitializedAsync(ctx);
            host.postDelayed(new Runnable() {
                @Override
                public void run() {
                    if (!act.isFinishing() && GBramsSmartEngine.isReady()
                            && host.isShown() && !act.hasNestedSubPage()) {
                        populateHabitStatsPage(act, host);
                    }
                }
            }, 220L);
        }

        AppleHigUi.addSectionHeader(p, host, "Tổng quan dữ liệu học cá nhân (chạm để xem chi tiết)");
        LinearLayout sumCard = AppleHigUi.createInsetCard(p);
        addStatMetricRow(p, sumCard, AppleHigUi.IOS_RED, AppleHigUi.ICON_BOOK,
                "Từ vựng Tiếng Việt", stats.viWordCount + " từ",
                openHabitDetailAction(act, GBramsSmartEngine.HABIT_CAT_VI_WORDS, "Từ vựng Tiếng Việt"));
        addStatMetricRow(p, sumCard, AppleHigUi.IOS_BLUE, AppleHigUi.ICON_GLOBE,
                "Từ vựng Tiếng Anh", stats.enWordCount + " từ",
                openHabitDetailAction(act, GBramsSmartEngine.HABIT_CAT_EN_WORDS, "Từ vựng Tiếng Anh"));
        addStatMetricRow(p, sumCard, AppleHigUi.IOS_ORANGE, AppleHigUi.ICON_MAGIC,
                "Cặp lỗi tự sửa đã ghi nhớ", stats.userCorrectionCount + " cặp",
                openHabitDetailAction(act, GBramsSmartEngine.HABIT_CAT_USER_CORRECTIONS, "Cặp lỗi tự sửa đã học"));
        addStatMetricRow(p, sumCard, AppleHigUi.IOS_PURPLE, AppleHigUi.ICON_SPARKLE,
                "Cụm từ ngữ cảnh (N-gram)", stats.contextPhraseCount + " cụm",
                openHabitDetailAction(act, GBramsSmartEngine.HABIT_CAT_CONTEXT_PHRASES, "Cụm từ ngữ cảnh (N-gram)"));
        addStatMetricRow(p, sumCard, AppleHigUi.IOS_TEAL, AppleHigUi.ICON_CLIPBOARD,
                "Email & định danh cá nhân", stats.emailCount + " mục",
                openHabitDetailAction(act, GBramsSmartEngine.HABIT_CAT_EMAILS, "Email & định danh cá nhân"));
        addStatMetricRow(p, sumCard, AppleHigUi.IOS_GREEN, AppleHigUi.ICON_MAGIC,
                "Số câu đã phân tích", stats.analyzedSentenceCount + " câu",
                openHabitDetailAction(act, GBramsSmartEngine.HABIT_CAT_SENTENCES, "Số câu đã phân tích"));
        AppleHigUi.mountInsetCard(p, host, sumCard);
        AppleHigUi.addSectionFooter(
                p, host,
                "Chạm vào bất kỳ dòng nào để xem chi tiết các từ vựng, cụm ngữ cảnh hoặc cặp lỗi tự sửa đã học (có thể tìm kiếm và xoá lẻ từng mục). Toàn bộ dữ liệu chỉ lưu cục bộ trên máy.");

        AppleHigUi.addSectionHeader(p, host, "Từ vựng đã ghi nhớ");
        LinearLayout wordsCard = AppleHigUi.createInsetCard(p);
        String[][] vocabRows = buildVocabularyStatRows(stats);
        int[] vocabCols = new int[]{
            AppleHigUi.IOS_INDIGO, AppleHigUi.IOS_RED, AppleHigUi.IOS_BLUE, AppleHigUi.IOS_ORANGE
        };
        String[] vocabIcons = new String[]{
            AppleHigUi.ICON_BOOK, AppleHigUi.ICON_FONT, AppleHigUi.ICON_GLOBE, AppleHigUi.ICON_SPARKLE
        };
        String[] vocabCats = new String[]{
            GBramsSmartEngine.HABIT_CAT_ALL_WORDS,
            GBramsSmartEngine.HABIT_CAT_ACCENTED_WORDS,
            GBramsSmartEngine.HABIT_CAT_UNACCENTED_WORDS,
            GBramsSmartEngine.HABIT_CAT_FREQUENT_WORDS
        };
        for (int i = 0; i < vocabRows.length; i++) {
            addStatMetricRow(
                    p, wordsCard,
                    vocabCols[i % vocabCols.length],
                    vocabIcons[i % vocabIcons.length],
                    vocabRows[i][0], vocabRows[i][1],
                    openHabitDetailAction(act, vocabCats[i % vocabCats.length], vocabRows[i][0]));
        }
        AppleHigUi.mountInsetCard(p, host, wordsCard);

        AppleHigUi.addSectionHeader(p, host, "Cụm từ & Ngữ cảnh tiếp theo");
        LinearLayout phraseCard = AppleHigUi.createInsetCard(p);
        String[][] phraseRows = buildContextPhraseStatRows(stats);
        int[] phraseCols = new int[]{
            AppleHigUi.IOS_PURPLE, AppleHigUi.IOS_TEAL, AppleHigUi.IOS_GREEN, AppleHigUi.IOS_CYAN
        };
        String[] phraseIcons = new String[]{
            AppleHigUi.ICON_SPARKLE, AppleHigUi.ICON_KEYBOARD, AppleHigUi.ICON_MAGIC, AppleHigUi.ICON_GAUGE
        };
        String[] phraseCats = new String[]{
            GBramsSmartEngine.HABIT_CAT_CONTEXT_PHRASES,
            GBramsSmartEngine.HABIT_CAT_SENTENCE_STARTERS,
            GBramsSmartEngine.HABIT_CAT_STRONG_CONTEXTS,
            GBramsSmartEngine.HABIT_CAT_CONTEXT_PHRASES
        };
        for (int i = 0; i < phraseRows.length; i++) {
            addStatMetricRow(
                    p, phraseCard,
                    phraseCols[i % phraseCols.length],
                    phraseIcons[i % phraseIcons.length],
                    phraseRows[i][0], phraseRows[i][1],
                    openHabitDetailAction(act, phraseCats[i % phraseCats.length], phraseRows[i][0]));
        }
        AppleHigUi.mountInsetCard(p, host, phraseCard);

        AppleHigUi.addSectionHeader(p, host, "Quản lý dữ liệu");
        LinearLayout actionCard = AppleHigUi.createInsetCard(p);
        AppleHigUi.addNavigationRow(
                p, actionCard, AppleHigUi.IOS_RED, AppleHigUi.ICON_BOOK,
                "Xoá dữ liệu học thói quen",
                "Đặt lại toàn bộ từ vựng và cụm ngữ cảnh đã học về 0",
                "Đặt lại",
                new Runnable() {
                    @Override
                    public void run() {
                        GBramsTypingUi.showClearHabitConfirmDialog(act, null, new Runnable() {
                            @Override
                            public void run() {
                                populateHabitStatsPage(act, host);
                                GBramsTypingUi.onActivityResume();
                            }
                        });
                    }
                });
        AppleHigUi.mountInsetCard(p, host, actionCard);
    }

    private static Runnable openHabitDetailAction(
            final BramsSettingsActivity act, final String categoryKey, final String pageTitle) {
        return new Runnable() {
            @Override
            public void run() {
                act.openSubPage("Thói quen", pageTitle, new BramsSettingsActivity.SubPageBuilder() {
                    @Override
                    public void populate(BramsSettingsActivity a, LinearLayout subHost) {
                        populateHabitDetailSubPage(a, subHost, categoryKey, pageTitle);
                    }
                });
            }
        };
    }

    public static void populateHabitDetailSubPage(
            final BramsSettingsActivity act,
            final LinearLayout host,
            final String categoryKey,
            final String pageTitle) {
        final AppleHigUi.HigPalette p = act.hig;
        host.removeAllViews();

        final List<GBramsSmartEngine.LearnedDetailItem> allItems =
                new ArrayList<GBramsSmartEngine.LearnedDetailItem>(
                        GBramsSmartEngine.queryLearnedHabitDetails(act, categoryKey));

        // Search input card
        LinearLayout searchCard = AppleHigUi.createInsetCard(p);
        final android.widget.EditText filterEt = new android.widget.EditText(act);
        filterEt.setHint("Tìm trong " + (pageTitle != null ? pageTitle.toLowerCase(java.util.Locale.ROOT) : "mục đã học") + "…");
        filterEt.setHintTextColor(p.tertiaryLabel);
        filterEt.setTextColor(p.label);
        filterEt.setTextSize(15f);
        filterEt.setSingleLine(true);
        filterEt.setBackground(null);
        filterEt.setPadding(p.px(16f), p.px(12f), p.px(16f), p.px(12f));
        searchCard.addView(filterEt, new LinearLayout.LayoutParams(AppleHigUi.MATCH, AppleHigUi.WRAP));
        AppleHigUi.mountInsetCard(p, host, searchCard);

        final TextView countHeaderTv = AppleHigUi.label(act, "", 13f, p.secondaryLabel, 1);
        countHeaderTv.setPadding(p.px(22f), p.px(10f), p.px(22f), p.px(6f));
        host.addView(countHeaderTv, new LinearLayout.LayoutParams(AppleHigUi.MATCH, AppleHigUi.WRAP));

        final LinearLayout listContainer = new LinearLayout(act);
        listContainer.setOrientation(LinearLayout.VERTICAL);
        host.addView(listContainer, new LinearLayout.LayoutParams(AppleHigUi.MATCH, AppleHigUi.WRAP));

        final int[] maxVisible = new int[]{100};
        final Runnable[] renderListRef = new Runnable[1];
        renderListRef[0] = new Runnable() {
            @Override
            public void run() {
                listContainer.removeAllViews();
                String q = filterEt.getText() != null
                        ? GBramsSearch.normalizeText(filterEt.getText().toString().trim())
                        : "";
                List<GBramsSmartEngine.LearnedDetailItem> filtered =
                        new ArrayList<GBramsSmartEngine.LearnedDetailItem>();
                for (int i = 0; i < allItems.size(); i++) {
                    GBramsSmartEngine.LearnedDetailItem it = allItems.get(i);
                    if (q.isEmpty()
                            || GBramsSearch.normalizeText(it.primaryText).contains(q)
                            || GBramsSearch.normalizeText(it.secondaryMeta).contains(q)) {
                        filtered.add(it);
                    }
                }
                countHeaderTv.setText("CHI TIẾT ĐÃ HỌC (" + filtered.size() + " MỤC)");
                if (filtered.isEmpty()) {
                    LinearLayout emptyCard = AppleHigUi.createInsetCard(p);
                    TextView emptyTv = AppleHigUi.label(
                            act,
                            allItems.isEmpty()
                                    ? "Chưa có dữ liệu ở mục này. Khi bạn gõ phím, chọn từ gợi ý hoặc sửa lại từ vừa gõ, hệ thống sẽ tự động học và hiển thị chi tiết tại đây."
                                    : "Không tìm thấy mục nào khớp với từ khoá tìm kiếm.",
                            14.2f, p.secondaryLabel, 0);
                    emptyTv.setPadding(p.px(16f), p.px(16f), p.px(16f), p.px(16f));
                    emptyCard.addView(emptyTv, new LinearLayout.LayoutParams(AppleHigUi.MATCH, AppleHigUi.WRAP));
                    AppleHigUi.mountInsetCard(p, listContainer, emptyCard);
                    return;
                }

                LinearLayout itemsCard = AppleHigUi.createInsetCard(p);
                int limit = Math.min(filtered.size(), maxVisible[0]);
                for (int i = 0; i < limit; i++) {
                    final GBramsSmartEngine.LearnedDetailItem item = filtered.get(i);
                    AppleHigUi.addInsetSeparator(p, itemsCard, false);
                    LinearLayout row = new LinearLayout(act);
                    row.setOrientation(LinearLayout.HORIZONTAL);
                    row.setGravity(Gravity.CENTER_VERTICAL);
                    row.setPadding(p.px(16f), p.px(11f), p.px(14f), p.px(11f));

                    LinearLayout textBox = new LinearLayout(act);
                    textBox.setOrientation(LinearLayout.VERTICAL);
                    TextView pTv = AppleHigUi.label(act, item.primaryText, 15.5f, p.label, 1);
                    TextView sTv = AppleHigUi.label(act, item.secondaryMeta, 12.5f, p.secondaryLabel, 0);
                    sTv.setPadding(0, p.px(2f), 0, 0);
                    textBox.addView(pTv);
                    textBox.addView(sTv);
                    row.addView(textBox, new LinearLayout.LayoutParams(0, AppleHigUi.WRAP, 1f));

                    if (item.deletable && item.rawKey != null && !item.rawKey.isEmpty()) {
                        TextView delBtn = AppleHigUi.label(act, "Xoá", 13f, AppleHigUi.IOS_RED, 1);
                        delBtn.setPadding(p.px(11f), p.px(6f), p.px(11f), p.px(6f));
                        android.graphics.drawable.GradientDrawable delBg = new android.graphics.drawable.GradientDrawable();
                        delBg.setCornerRadius(p.px(10f));
                        delBg.setColor(p.dark ? 0x33FF453A : 0x1FFF3B30);
                        delBtn.setBackground(delBg);
                        delBtn.setOnClickListener(new View.OnClickListener() {
                            @Override
                            public void onClick(View v) {
                                if (GBramsSmartEngine.removeLearnedHabitItem(act, categoryKey, item.lang, item.rawKey)) {
                                    allItems.remove(item);
                                    GBramsTypingUi.onActivityResume();
                                    renderListRef[0].run();
                                }
                            }
                        });
                        row.addView(delBtn, new LinearLayout.LayoutParams(AppleHigUi.WRAP, AppleHigUi.WRAP));
                    } else if (item.count > 0 && GBramsSmartEngine.HABIT_CAT_SENTENCES.equals(categoryKey)) {
                        TextView cntBadge = AppleHigUi.label(act, item.count + "", 15f, p.blue, 1);
                        row.addView(cntBadge, new LinearLayout.LayoutParams(AppleHigUi.WRAP, AppleHigUi.WRAP));
                    }
                    itemsCard.addView(row, new LinearLayout.LayoutParams(AppleHigUi.MATCH, AppleHigUi.WRAP));
                }
                if (filtered.size() > limit) {
                    AppleHigUi.addInsetSeparator(p, itemsCard, false);
                    TextView moreTv = AppleHigUi.label(
                            act, "Xem thêm " + (filtered.size() - limit) + " mục nữa…", 14.5f, p.blue, 1);
                    moreTv.setGravity(Gravity.CENTER);
                    moreTv.setPadding(p.px(16f), p.px(13f), p.px(16f), p.px(13f));
                    moreTv.setOnClickListener(new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            maxVisible[0] += 100;
                            renderListRef[0].run();
                        }
                    });
                    itemsCard.addView(moreTv, new LinearLayout.LayoutParams(AppleHigUi.MATCH, AppleHigUi.WRAP));
                }
                AppleHigUi.mountInsetCard(p, listContainer, itemsCard);
            }
        };

        filterEt.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(android.text.Editable s) {
                maxVisible[0] = 100;
                renderListRef[0].run();
            }
        });
        renderListRef[0].run();
    }

    private static void addStatMetricRow(
            AppleHigUi.HigPalette p,
            LinearLayout card,
            int badgeCol,
            String icon,
            String title,
            String val,
            final Runnable onClick) {
        TextView valTv = AppleHigUi.addNavigationRow(p, card, badgeCol, icon, title, null, val, onClick);
        if (valTv != null) {
            valTv.setTextColor(p.blue);
            valTv.setTypeface(AppleHigUi.cachedTypeface(1));
        }
    }

    public static boolean isSuggestionCalculatorEnabled(Context ctx) {
        if (ctx == null) return true;
        SharedPreferences ce = openCePrefs(ctx, PREF_FILE_PATCHES);
        SharedPreferences de = openDevicePrefs(ctx, PREF_FILE_PATCHES);
        if (de != null && de.contains(GBramsSuggestionBar.PREF_CALC_ENABLED)) {
            return de.getBoolean(GBramsSuggestionBar.PREF_CALC_ENABLED, true);
        }
        if (ce != null && ce.contains(GBramsSuggestionBar.PREF_CALC_ENABLED)) {
            return ce.getBoolean(GBramsSuggestionBar.PREF_CALC_ENABLED, true);
        }
        return readSyncedBool(ctx, PREF_FILE_PATCHES, GBramsSuggestionBar.PREF_QUICK_INSERT_ENABLED, true);
    }

    public static void setSuggestionCalculatorEnabled(Context ctx, boolean enabled) {
        putSyncedBool(ctx, PREF_FILE_PATCHES, GBramsSuggestionBar.PREF_QUICK_INSERT_ENABLED, enabled);
        putSyncedBool(ctx, PREF_FILE_PATCHES, GBramsSuggestionBar.PREF_CALC_ENABLED, enabled);
        if (!enabled) {
            GBramsSuggestionBar.onCalculatorWindowHidden();
        }
    }

    // =========================================================================
    // 2. TỪ ĐIỂN CÁ NHÂN & GÕ TẮT VĂN BẢN (100% Compatible JSON Store)
    // =========================================================================

    private static SharedPreferences openCePrefs(Context ctx, String name) {
        if (ctx == null) return null;
        Context app = ctx.getApplicationContext() != null ? ctx.getApplicationContext() : ctx;
        try {
            return app.getSharedPreferences(name, Context.MODE_PRIVATE);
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
            return app.getSharedPreferences(name, Context.MODE_PRIVATE);
        } catch (Throwable ignore) {
            return null;
        }
    }

    private static boolean readSyncedBool(Context ctx, String file, String key, boolean defVal) {
        SharedPreferences ce = openCePrefs(ctx, file);
        if (ce != null && ce.contains(key)) {
            return ce.getBoolean(key, defVal);
        }
        SharedPreferences de = openDevicePrefs(ctx, file);
        if (de != null && de.contains(key)) {
            return de.getBoolean(key, defVal);
        }
        return defVal;
    }

    private static void putSyncedBool(Context ctx, String file, String key, boolean val) {
        SharedPreferences ce = openCePrefs(ctx, file);
        if (ce != null) {
            ce.edit().putBoolean(key, val).commit();
        }
        SharedPreferences de = openDevicePrefs(ctx, file);
        if (de != null && de != ce) {
            de.edit().putBoolean(key, val).commit();
        }
    }

    private static int readSyncedInt(Context ctx, String file, String key, int defVal) {
        SharedPreferences ce = openCePrefs(ctx, file);
        if (ce != null && ce.contains(key)) {
            return ce.getInt(key, defVal);
        }
        SharedPreferences de = openDevicePrefs(ctx, file);
        if (de != null && de.contains(key)) {
            return de.getInt(key, defVal);
        }
        return defVal;
    }

    private static void putSyncedInt(Context ctx, String file, String key, int val) {
        SharedPreferences ce = openCePrefs(ctx, file);
        if (ce != null) {
            ce.edit().putInt(key, val).commit();
        }
        SharedPreferences de = openDevicePrefs(ctx, file);
        if (de != null && de != ce) {
            de.edit().putInt(key, val).commit();
        }
    }

    public static int clampAccessPointCount(int count) {
        return count < MIN_ACCESS_POINT_COUNT
                ? MIN_ACCESS_POINT_COUNT
                : (count > MAX_ACCESS_POINT_COUNT ? MAX_ACCESS_POINT_COUNT : count);
    }

    public static String formatAccessPointCountBadge(boolean enabled, int count) {
        return enabled ? (clampAccessPointCount(count) + " công cụ") : "Mặc định";
    }

    public static boolean isAccessPointCountEnabled(Context ctx) {
        return ctx != null && readSyncedBool(ctx, PREF_FILE_PATCHES, KEY_AP_COUNT_ENABLED, false);
    }

    public static int getAccessPointCountValue(Context ctx) {
        if (ctx == null) return DEFAULT_ACCESS_POINT_COUNT;
        return clampAccessPointCount(
                readSyncedInt(ctx, PREF_FILE_PATCHES, KEY_AP_COUNT_VALUE, DEFAULT_ACCESS_POINT_COUNT));
    }

    public static void setAccessPointCountEnabled(Context ctx, boolean enabled) {
        if (ctx == null) return;
        putSyncedBool(ctx, PREF_FILE_PATCHES, KEY_AP_COUNT_ENABLED, enabled);
        applyLiveAccessPointsBarCount(ctx);
    }

    public static void setAccessPointCountValue(Context ctx, int count) {
        if (ctx == null) return;
        putSyncedInt(ctx, PREF_FILE_PATCHES, KEY_AP_COUNT_VALUE, clampAccessPointCount(count));
        applyLiveAccessPointsBarCount(ctx);
    }

    private static void applyLiveAccessPointsBarCount(Context ctx) {
        int targetMax = isAccessPointCountEnabled(ctx) ? getAccessPointCountValue(ctx) : 5;
        View liveIv = BramsThemes.getLiveInputView();
        if (liveIv != null) {
            updateAccessPointsBarInTree(liveIv, targetMax, 0);
        }
        View hookIv = BramsHook.getLastInputView();
        if (hookIv != null && hookIv != liveIv) {
            updateAccessPointsBarInTree(hookIv, targetMax, 0);
        }
        BramsThemes.onAppearancePrefsChanged();
    }

    public static void invalidatePatchPrefsCache() {
        sCachedHideSuggestionDividers = null;
        sCachedVoiceMode = null;
        sCachedVoiceBtMic = null;
        sCachedVoiceBeepDisabled = null;
        GBramsSmartEngine.invalidateTextShortcutsCache();
    }

    private static boolean readShortcutBool(Context ctx, String key, boolean defVal) {
        SharedPreferences de = openDevicePrefs(ctx, PREF_FILE_SHORTCUTS);
        if (de != null && de.contains(key)) {
            return de.getBoolean(key, defVal);
        }
        SharedPreferences ce = openCePrefs(ctx, PREF_FILE_SHORTCUTS);
        if (ce != null && ce.contains(key)) {
            return ce.getBoolean(key, defVal);
        }
        return defVal;
    }

    private static int readShortcutInt(Context ctx, String key, int defVal) {
        SharedPreferences de = openDevicePrefs(ctx, PREF_FILE_SHORTCUTS);
        if (de != null && de.contains(key)) {
            return de.getInt(key, defVal);
        }
        SharedPreferences ce = openCePrefs(ctx, PREF_FILE_SHORTCUTS);
        if (ce != null && ce.contains(key)) {
            return ce.getInt(key, defVal);
        }
        return defVal;
    }

    private static String readShortcutString(Context ctx, String key, String defVal) {
        SharedPreferences de = openDevicePrefs(ctx, PREF_FILE_SHORTCUTS);
        if (de != null && de.contains(key)) {
            String v = de.getString(key, defVal);
            if (v != null && !v.isEmpty()) return v;
        }
        SharedPreferences ce = openCePrefs(ctx, PREF_FILE_SHORTCUTS);
        if (ce != null && ce.contains(key)) {
            String v = ce.getString(key, defVal);
            if (v != null) return v;
        }
        if (de != null && de.contains(key)) {
            String v = de.getString(key, defVal);
            return v != null ? v : defVal;
        }
        return defVal;
    }

    private static void putSyncedString(Context ctx, String file, String key, String val) {
        SharedPreferences ce = openCePrefs(ctx, file);
        if (ce != null) {
            ce.edit().putString(key, val).commit();
        }
        SharedPreferences de = openDevicePrefs(ctx, file);
        if (de != null && de != ce) {
            de.edit().putString(key, val).commit();
        }
    }

    public static boolean isTextShortcutsEnabled(Context ctx) {
        return ctx == null || readShortcutBool(ctx, KEY_SC_ENABLED, true);
    }

    public static void setTextShortcutsEnabled(Context ctx, boolean enabled) {
        if (ctx != null) {
            putSyncedBool(ctx, PREF_FILE_SHORTCUTS, KEY_SC_ENABLED, enabled);
        }
        notifyTextShortcutsChanged();
    }

    public static int getTextShortcutsMode(Context ctx) {
        if (ctx == null) return 0;
        int m = readShortcutInt(ctx, KEY_SC_MODE, 0);
        return m < 0 ? 0 : (m > 2 ? 2 : m);
    }

    public static void setTextShortcutsMode(Context ctx, int mode) {
        int clamped = mode < 0 ? 0 : (mode > 2 ? 2 : mode);
        if (ctx != null) {
            putSyncedInt(ctx, PREF_FILE_SHORTCUTS, KEY_SC_MODE, clamped);
        }
        notifyTextShortcutsChanged();
    }

    public static List<ShortcutEntry> loadTextShortcutsEntries(Context ctx) {
        if (ctx == null) return Collections.emptyList();
        return parseShortcutsJson(readShortcutString(ctx, KEY_SC_ENTRIES, ""));
    }

    public static void saveTextShortcutsEntries(Context ctx, List<ShortcutEntry> entries) {
        if (ctx != null) {
            putSyncedString(ctx, PREF_FILE_SHORTCUTS, KEY_SC_ENTRIES, encodeShortcutsJson(entries));
        }
        notifyTextShortcutsChanged();
    }

    public static boolean isHideSuggestionDividersEnabled(Context ctx) {
        Boolean cached = sCachedHideSuggestionDividers;
        if (cached != null) {
            return cached.booleanValue();
        }
        if (ctx == null) {
            return false;
        }
        boolean val = readSyncedBool(ctx, PREF_FILE_PATCHES, KEY_HIDE_SUGGESTION_DIVIDERS, false);
        sCachedHideSuggestionDividers = Boolean.valueOf(val);
        return val;
    }

    public static void setHideSuggestionDividersEnabled(Context ctx, boolean hide) {
        sCachedHideSuggestionDividers = Boolean.valueOf(hide);
        if (ctx == null) {
            return;
        }
        putSyncedBool(ctx, PREF_FILE_PATCHES, KEY_HIDE_SUGGESTION_DIVIDERS, hide);
        try {
            Class.forName("dev.jason.gboardpatches.extension.toolbarroundchips.GboardToolbarRoundChipsSettings")
                    .getMethod("invalidateCache")
                    .invoke(null);
        } catch (Throwable ignore) {}
        applyLiveSuggestionDividers(ctx, hide);
    }

    public static void applyLiveSuggestionDividers(Context ctx, boolean hide) {
        View liveIv = BramsThemes.getLiveInputView();
        if (liveIv != null) {
            BramsPrefs.syncSuggestionDividersInTree(liveIv, hide, false, 0);
            liveIv.invalidate();
        }
        View hookIv = BramsHook.getLastInputView();
        if (hookIv != null && hookIv != liveIv) {
            BramsPrefs.syncSuggestionDividersInTree(hookIv, hide, false, 0);
            hookIv.invalidate();
        }
        BramsThemes.onAppearancePrefsChanged();
    }

    private static void updateAccessPointsBarInTree(View root, int maxCount, int depth) {
        if (root == null || depth > 12) return;
        if ("com.google.android.libraries.inputmethod.accesspoint.widget.AccessPointsBar"
                .equals(root.getClass().getName())) {
            try {
                if (!sAccessPointsMaxFieldResolved) {
                    java.lang.reflect.Field f = root.getClass().getDeclaredField("m");
                    f.setAccessible(true);
                    sAccessPointsMaxField = f;
                    sAccessPointsMaxFieldResolved = true;
                }
                java.lang.reflect.Field f = sAccessPointsMaxField;
                if (f != null) {
                    f.setInt(root, maxCount);
                    root.requestLayout();
                    root.invalidate();
                }
            } catch (Throwable ignore) {
                sAccessPointsMaxFieldResolved = true;
            }
            return;
        }
        if (root instanceof android.view.ViewGroup) {
            android.view.ViewGroup vg = (android.view.ViewGroup) root;
            for (int i = 0, n = vg.getChildCount(); i < n; i++) {
                updateAccessPointsBarInTree(vg.getChildAt(i), maxCount, depth + 1);
            }
        }
    }

    private static void notifyTextShortcutsChanged() {
        GBramsSmartEngine.invalidateTextShortcutsCache();
        try {
            Class<?> cls = Class.forName(
                    "dev.jason.gboardpatches.extension.textshortcuts.GboardTextShortcutsSettings");
            cls.getMethod("invalidateCache").invoke(null);
        } catch (Throwable ignore) {}
    }

    public static boolean isValidShortcutKey(String s) {
        if (s == null || s.isEmpty() || s.length() > 64) return false;
        for (int i = 0; i < s.length(); i++) {
            if (Character.isWhitespace(s.charAt(i))) return false;
        }
        return true;
    }

    public static boolean isValidShortcutPhrase(String p) {
        return p != null && !p.trim().isEmpty() && p.length() <= 4000;
    }

    /** Pure-Java JSON parser for [{"s":"...","p":"..."}] (safe on both Android & host JVM tests). */
    public static List<ShortcutEntry> parseShortcutsJson(String json) {
        if (json == null || json.trim().isEmpty()) {
            return Collections.emptyList();
        }
        ArrayList<ShortcutEntry> out = new ArrayList<ShortcutEntry>();
        int idx = 0;
        int n = json.length();
        while (idx < n) {
            int objStart = json.indexOf('{', idx);
            if (objStart < 0) break;
            int pos = objStart + 1;
            String sVal = null;
            String pVal = null;
            while (pos < n) {
                while (pos < n && Character.isWhitespace(json.charAt(pos))) pos++;
                if (pos < n && json.charAt(pos) == '}') {
                    pos++;
                    break;
                }
                if (pos < n && json.charAt(pos) == ',') {
                    pos++;
                    continue;
                }
                if (pos >= n || json.charAt(pos) != '"') {
                    pos++;
                    continue;
                }
                int[] nextPos = new int[]{pos};
                String key = readJsonString(json, nextPos);
                pos = nextPos[0];
                while (pos < n && (Character.isWhitespace(json.charAt(pos)) || json.charAt(pos) == ':')) pos++;
                if (pos < n && json.charAt(pos) == '"') {
                    nextPos[0] = pos;
                    String val = readJsonString(json, nextPos);
                    pos = nextPos[0];
                    if ("s".equals(key)) sVal = val;
                    else if ("p".equals(key)) pVal = val;
                } else {
                    while (pos < n && json.charAt(pos) != ',' && json.charAt(pos) != '}') pos++;
                }
            }
            if (isValidShortcutKey(sVal) && isValidShortcutPhrase(pVal)) {
                out.add(new ShortcutEntry(sVal, pVal));
            }
            idx = pos;
        }
        return out;
    }

    static String readJsonString(String src, int[] ioPos) {
        int i = ioPos[0];
        int n = src.length();
        if (i >= n || src.charAt(i) != '"') return "";
        i++;
        StringBuilder sb = new StringBuilder();
        while (i < n) {
            char c = src.charAt(i++);
            if (c == '"') break;
            if (c == '\\' && i < n) {
                char esc = src.charAt(i++);
                switch (esc) {
                    case '"': sb.append('"'); break;
                    case '\\': sb.append('\\'); break;
                    case '/': sb.append('/'); break;
                    case 'n': sb.append('\n'); break;
                    case 'r': sb.append('\r'); break;
                    case 't': sb.append('\t'); break;
                    case 'b': sb.append('\b'); break;
                    case 'f': sb.append('\f'); break;
                    case 'u':
                        if (i + 4 <= n) {
                            try {
                                sb.append((char) Integer.parseInt(src.substring(i, i + 4), 16));
                                i += 4;
                            } catch (NumberFormatException ignore) {}
                        }
                        break;
                    default:
                        sb.append(esc);
                        break;
                }
            } else {
                sb.append(c);
            }
        }
        ioPos[0] = i;
        return sb.toString();
    }

    public static String encodeShortcutsJson(List<ShortcutEntry> list) {
        if (list == null || list.isEmpty()) return "[]";
        StringBuilder sb = new StringBuilder("[");
        boolean first = true;
        for (int i = 0; i < list.size(); i++) {
            ShortcutEntry e = list.get(i);
            if (e == null || !isValidShortcutKey(e.shortcut) || !isValidShortcutPhrase(e.phrase)) {
                continue;
            }
            if (!first) sb.append(',');
            first = false;
            sb.append("{\"s\":");
            appendJsonEscaped(sb, e.shortcut);
            sb.append(",\"p\":");
            appendJsonEscaped(sb, e.phrase);
            sb.append('}');
        }
        sb.append(']');
        return sb.toString();
    }

    static void appendJsonEscaped(StringBuilder sb, String s) {
        sb.append('"');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"': sb.append("\\\""); break;
                case '\\': sb.append("\\\\"); break;
                case '\n': sb.append("\\n"); break;
                case '\r': sb.append("\\r"); break;
                case '\t': sb.append("\\t"); break;
                default:
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", Integer.valueOf((int) c)));
                    } else {
                        sb.append(c);
                    }
                    break;
            }
        }
        sb.append('"');
    }

    public static void populateDictionaryPage(final BramsSettingsActivity act, final LinearLayout host) {
        final AppleHigUi.HigPalette p = act.hig;
        final Context ctx = act;

        AppleHigUi.addSectionHeader(p, host, "Từ điển & Gõ tắt thông minh");
        LinearLayout topCard = AppleHigUi.createInsetCard(p);

        AppleHigUi.addSwitchRow(
                p, topCard, AppleHigUi.IOS_INDIGO, AppleHigUi.ICON_BOOK,
                "Bật Gõ tắt văn bản",
                "Gõ cụm ký tự ngắn (VD: dc, sdt, stk) để bung thành câu đầy đủ",
                isTextShortcutsEnabled(ctx),
                new AppleHigUi.ToggleListener() {
                    @Override
                    public void onToggle(boolean checked) {
                        setTextShortcutsEnabled(ctx, checked);
                    }
                });

        AppleHigUi.addInsetSeparator(p, topCard, true);
        LinearLayout modeBox = new LinearLayout(ctx);
        modeBox.setOrientation(LinearLayout.VERTICAL);
        modeBox.setPadding(p.px(16f), p.px(11f), p.px(14f), p.px(12f));
        TextView mTitle = AppleHigUi.label(ctx, "Cách bung từ gõ tắt", 15f, p.label, 1);
        mTitle.setPadding(0, 0, 0, p.px(8f));
        modeBox.addView(mTitle);
        int curMode = getTextShortcutsMode(ctx);
        LinearLayout modeSeg = AppleHigUi.createSegmentedControl(
                p, SC_MODE_LABELS_VI, curMode,
                new AppleHigUi.SegmentListener() {
                    @Override
                    public void onSelect(int index) {
                        setTextShortcutsMode(ctx, index);
                    }
                });
        modeBox.addView(modeSeg, new LinearLayout.LayoutParams(AppleHigUi.MATCH, AppleHigUi.WRAP));
        topCard.addView(modeBox, new LinearLayout.LayoutParams(AppleHigUi.MATCH, AppleHigUi.WRAP));

        AppleHigUi.addSwitchRow(
                p, topCard, AppleHigUi.IOS_BLUE, AppleHigUi.ICON_SPARKLE,
                "Đồng bộ từ điển cá nhân hoá",
                "Kết hợp từ vựng riêng và từ tắt khi gợi ý trên thanh công cụ",
                GBramsEnginePrefs.getBool(ctx, GBramsEnginePrefs.KEY_PERSONALIZED_DICTS, true),
                new AppleHigUi.ToggleListener() {
                    @Override
                    public void onToggle(boolean checked) {
                        GBramsEnginePrefs.putBool(ctx, GBramsEnginePrefs.KEY_PERSONALIZED_DICTS, checked);
                        GBramsEnginePrefs.putBool(ctx, GBramsEnginePrefs.KEY_SHORTCUTS_DICT, checked);
                    }
                });

        AppleHigUi.mountInsetCard(p, host, topCard);

        AppleHigUi.addSectionHeader(p, host, "Danh sách từ gõ tắt");
        final LinearLayout listCard = AppleHigUi.createInsetCard(p);
        AppleHigUi.mountInsetCard(p, host, listCard);

        final Runnable[] rebuildListRef = new Runnable[1];
        rebuildListRef[0] = new Runnable() {
            @Override
            public void run() {
                listCard.removeAllViews();
                final List<ShortcutEntry> entries = loadTextShortcutsEntries(ctx);

                AppleHigUi.addNavigationRow(
                        p, listCard, AppleHigUi.IOS_GREEN, AppleHigUi.ICON_SPARKLE,
                        "Thêm từ gõ tắt mới",
                        "Tạo phím tắt nhanh cho địa chỉ, email, số tài khoản hoặc câu mẫu",
                        "Thêm",
                        new Runnable() {
                            @Override
                            public void run() {
                                showShortcutEditorDialog(act, entries, null, rebuildListRef[0]);
                            }
                        });

                for (int i = 0; i < entries.size(); i++) {
                    final ShortcutEntry item = entries.get(i);
                    AppleHigUi.addNavigationRow(
                            p, listCard, AppleHigUi.IOS_INDIGO, AppleHigUi.ICON_BOOK,
                            item.shortcut,
                            item.phrase,
                            "Sửa",
                            new Runnable() {
                                @Override
                                public void run() {
                                    showShortcutEditorDialog(act, entries, item, rebuildListRef[0]);
                                }
                            });
                }
            }
        };
        rebuildListRef[0].run();
        AppleHigUi.addSectionFooter(
                p, host,
                "Ngoài danh sách trên, bộ gõ Tiếng Việt của GBrams đã hỗ trợ sẵn các chữ viết tắt phổ thông như vđề, gđình, Qtrọng, bthường, ngdùng.");
    }

    private static void showShortcutEditorDialog(
            final BramsSettingsActivity act,
            final List<ShortcutEntry> currentList,
            final ShortcutEntry editingOrNull,
            final Runnable onChanged) {
        if (act == null || act.isFinishing()) return;
        final AppleHigUi.HigPalette p = act.hig;
        final Dialog dlg = new Dialog(act);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dlg.setCanceledOnTouchOutside(true);

        DisplayMetrics dm = act.getResources().getDisplayMetrics();
        int targetW = GBramsUpdater.computePopupWidthPx(dm.widthPixels, p.dp, 1.0f);

        LinearLayout card = new LinearLayout(act);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(p.px(20f), p.px(18f), p.px(20f), p.px(16f));
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(p.dp * 20f);
        bg.setColor(p.dark ? 0xFF1E1E22 : 0xFFFFFFFF);
        bg.setStroke(Math.max(1, Math.round(p.dp * 0.7f)), p.separator);
        card.setBackground(bg);

        card.addView(AppleHigUi.label(
                act, editingOrNull == null ? "Thêm từ gõ tắt" : "Sửa từ gõ tắt", 17f, p.label, 1));

        final EditText scEdit = buildHigInput(act, p, "Từ tắt không dấu cách (VD: 0h, 00h, dc, sdt)");
        scEdit.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        final EditText phEdit = buildHigInput(act, p, "Cụm từ đầy đủ sẽ thay thế");
        phEdit.setSingleLine(false);
        phEdit.setMaxLines(4);
        if (editingOrNull != null) {
            scEdit.setText(editingOrNull.shortcut);
            phEdit.setText(editingOrNull.phrase);
        }

        LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(AppleHigUi.MATCH, AppleHigUi.WRAP);
        lp1.topMargin = p.px(12f);
        card.addView(scEdit, lp1);

        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(AppleHigUi.MATCH, AppleHigUi.WRAP);
        lp2.topMargin = p.px(10f);
        lp2.bottomMargin = p.px(14f);
        card.addView(phEdit, lp2);

        LinearLayout btnRow = new LinearLayout(act);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);

        if (editingOrNull != null) {
            TextView delBtn = buildDialogButton(act, p, "Xoá", AppleHigUi.IOS_RED, false);
            delBtn.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    ArrayList<ShortcutEntry> next = new ArrayList<ShortcutEntry>();
                    for (int i = 0; i < currentList.size(); i++) {
                        ShortcutEntry e = currentList.get(i);
                        if (!e.shortcut.equals(editingOrNull.shortcut)) next.add(e);
                    }
                    saveTextShortcutsEntries(act, next);
                    dlg.dismiss();
                    if (onChanged != null) onChanged.run();
                }
            });
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(0, AppleHigUi.WRAP, 1f);
            dlp.rightMargin = p.px(8f);
            btnRow.addView(delBtn, dlp);
        }

        TextView cancelBtn = buildDialogButton(act, p, "Huỷ", p.secondaryLabel, false);
        cancelBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
            }
        });
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, AppleHigUi.WRAP, 1f);
        clp.rightMargin = p.px(8f);
        btnRow.addView(cancelBtn, clp);

        TextView saveBtn = buildDialogButton(act, p, "Lưu", p.blue, true);
        saveBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String k = scEdit.getText() != null ? scEdit.getText().toString().trim() : "";
                String ph = phEdit.getText() != null ? phEdit.getText().toString().trim() : "";
                if (!isValidShortcutKey(k)) {
                    Toast.makeText(act, "Từ tắt không được để trống hoặc chứa khoảng trắng", Toast.LENGTH_SHORT).show();
                    return;
                }
                if (!isValidShortcutPhrase(ph)) {
                    Toast.makeText(act, "Vui lòng nhập cụm từ đầy đủ", Toast.LENGTH_SHORT).show();
                    return;
                }
                LinkedHashMap<String, String> map = new LinkedHashMap<String, String>();
                for (int i = 0; i < currentList.size(); i++) {
                    ShortcutEntry e = currentList.get(i);
                    map.put(e.shortcut, e.phrase);
                }
                if (editingOrNull != null && !editingOrNull.shortcut.equals(k)) {
                    map.remove(editingOrNull.shortcut);
                }
                map.put(k, ph);
                ArrayList<ShortcutEntry> next = new ArrayList<ShortcutEntry>(map.size());
                for (Map.Entry<String, String> en : map.entrySet()) {
                    next.add(new ShortcutEntry(en.getKey(), en.getValue()));
                }
                saveTextShortcutsEntries(act, next);
                GBramsSmartEngine.feedCommittedTextForLearning(GBramsSmartEngine.LANG_VI, ph + ".", true);
                dlg.dismiss();
                if (onChanged != null) onChanged.run();
            }
        });
        btnRow.addView(saveBtn, new LinearLayout.LayoutParams(0, AppleHigUi.WRAP, 1f));
        card.addView(btnRow, new LinearLayout.LayoutParams(AppleHigUi.MATCH, AppleHigUi.WRAP));

        dlg.setContentView(card);
        Window w = dlg.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(0));
            w.setLayout(targetW, AppleHigUi.WRAP);
            w.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
        }
        dlg.show();
        scEdit.requestFocus();
    }

    static EditText buildHigInput(Context ctx, AppleHigUi.HigPalette p, String hint) {
        EditText et = new EditText(ctx);
        et.setHint(hint);
        et.setHintTextColor(p.secondaryLabel);
        et.setTextColor(p.label);
        et.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
        et.setSingleLine(true);
        et.setPadding(p.px(12f), p.px(10f), p.px(12f), p.px(10f));
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(p.dp * 10f);
        bg.setColor(p.tertiary);
        et.setBackground(bg);
        return et;
    }

    static TextView buildDialogButton(
            Context ctx, AppleHigUi.HigPalette p, String text, int color, boolean filled) {
        TextView tv = AppleHigUi.label(ctx, text, 14.5f, filled ? 0xFFFFFFFF : color, 1);
        tv.setGravity(Gravity.CENTER);
        tv.setSingleLine(true);
        tv.setEllipsize(TextUtils.TruncateAt.END);
        tv.setPadding(p.px(10f), p.px(10f), p.px(10f), p.px(10f));
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(p.dp * 10f);
        bg.setColor(filled ? color : p.tertiary);
        tv.setBackground(bg);
        return tv;
    }

    // =========================================================================
    // 3. BẢNG NHỚ TẠM (CLIPBOARD — RETENTION CONTROL & LIVE MANAGER)
    // =========================================================================

    public static final class ClipboardEntryItem {
        public final long id;
        public final String text;
        public final boolean pinned;
        public final int entityType;
        public final long timestampMs;
        public final String uri;

        public ClipboardEntryItem(
                long id, String text, boolean pinned, int entityType, long timestampMs, String uri) {
            this.id = id;
            this.text = text != null ? text : "";
            this.pinned = pinned;
            this.entityType = entityType;
            this.timestampMs = timestampMs;
            this.uri = uri;
        }
    }

    private static volatile boolean sClipRuntimeSeeded;

    public static int parseClipboardTtlModePure(String rawTtlPref, int customMinutes) {
        if (rawTtlPref == null || rawTtlPref.trim().isEmpty()) {
            return CLIP_RETENTION_INFINITE;
        }
        String t = rawTtlPref.trim();
        long ms;
        if ("custom".equalsIgnoreCase(t)) {
            ms = customMinutes <= 0 ? -1L : (customMinutes * 60_000L);
        } else {
            try {
                ms = Long.parseLong(t);
            } catch (NumberFormatException e) {
                return CLIP_RETENTION_INFINITE;
            }
        }
        if (ms < 0L) return CLIP_RETENTION_INFINITE;
        if (ms <= 5_400_000L) return CLIP_RETENTION_1H;
        if (ms <= 129_600_000L) return CLIP_RETENTION_24H;
        if (ms <= 432_000_000L) return CLIP_RETENTION_3D;
        return CLIP_RETENTION_7D;
    }

    public static String ttlPrefStringForModePure(int mode) {
        switch (mode) {
            case CLIP_RETENTION_1H:
                return "3600000";
            case CLIP_RETENTION_24H:
                return "86400000";
            case CLIP_RETENTION_3D:
                return "259200000";
            case CLIP_RETENTION_7D:
                return "604800000";
            case CLIP_RETENTION_INFINITE:
            default:
                return "-1";
        }
    }

    public static long ttlMillisForModePure(int mode) {
        switch (mode) {
            case CLIP_RETENTION_1H:
                return 3_600_000L;
            case CLIP_RETENTION_24H:
                return 86_400_000L;
            case CLIP_RETENTION_3D:
                return 259_200_000L;
            case CLIP_RETENTION_7D:
                return 604_800_000L;
            case CLIP_RETENTION_INFINITE:
            default:
                return -1L;
        }
    }

    public static long computeEffectiveStockClipWindowMsPure(long configuredTtlMs, long nowEpochMs) {
        long safeNow = Math.max(3_600_000L, nowEpochMs);
        if (configuredTtlMs < 0L) {
            return safeNow;
        }
        return Math.max(60_000L, Math.min(configuredTtlMs, safeNow));
    }

    public static void ensureClipboardDefaultsMigrated(Context ctx) {
        if (ctx == null) return;
        if (!sClipRuntimeSeeded) {
            sClipRuntimeSeeded = true;
            try {
                Context app = ctx.getApplicationContext() != null ? ctx.getApplicationContext() : ctx;
                Class.forName("dev.jason.gboardpatches.extension.clipboard.GboardClipboardSettings")
                        .getMethod("ensureDefaults", Context.class)
                        .invoke(null, app);
            } catch (Throwable ignore) {}
        }
        SharedPreferences bsp = BramsPrefs.get(ctx);
        boolean migrated = bsp != null && bsp.getBoolean(PREF_CLIPBOARD_MIGRATED_133, false);
        boolean migratedTop10 = bsp != null && bsp.getBoolean(PREF_CLIPBOARD_MIGRATED_133_TOP10, false);
        if (!migrated) {
            putSyncedBool(ctx, PREF_FILE_CLIPBOARD, KEY_CLIP_ENABLED, true);
            putSyncedString(ctx, PREF_FILE_CLIPBOARD, KEY_CLIP_TTL_MS, "-1");
            putSyncedBool(ctx, PREF_FILE_CLIPBOARD, KEY_CLIP_CLEAR_ALL_BTN, true);
            putSyncedBool(ctx, PREF_FILE_CLIPBOARD, KEY_CLIP_BACKSPACE_BTN, true);
            putSyncedBool(ctx, PREF_FILE_CLIPBOARD, KEY_CLIP_SHOW_CREATION_TIME, true);
            putSyncedBool(ctx, PREF_FILE_CLIPBOARD, KEY_CLIP_SHOW_ORDER_INDEX, true);
            putSyncedBool(ctx, PREF_FILE_CLIPBOARD, KEY_CLIP_SHOW_COUNTDOWN, false);
            putSyncedInt(ctx, PREF_FILE_CLIPBOARD_LIMIT, KEY_CLIP_TEXT_CHAR_LIMIT, 100000);
            GBramsEnginePrefs.removeKey(ctx, GBOARD_KEY_CLIP_THRESHOLD_TIME);
            if (bsp != null) {
                bsp.edit().putBoolean(PREF_CLIPBOARD_MIGRATED_133, true).apply();
            }
        }
        if (!migratedTop10) {
            putSyncedBool(ctx, PREF_FILE_CLIPBOARD, KEY_CLIP_ENABLED, true);
            putSyncedString(ctx, PREF_FILE_CLIPBOARD, KEY_CLIP_MAX_COUNT, "10");
            putSyncedInt(ctx, PREF_FILE_CLIPBOARD, KEY_CLIP_MAX_COUNT_CUSTOM, 10);
            GBramsEnginePrefs.putBool(ctx, GBramsEnginePrefs.KEY_CLIPBOARD_OPT_IN, true);
            GBramsEnginePrefs.putBool(ctx, "clipboard_opt_in_dialog_shown", true);
            GBramsEnginePrefs.removeKey(ctx, GBOARD_KEY_CLIP_THRESHOLD_TIME);
            if (bsp != null) {
                bsp.edit().putBoolean(PREF_CLIPBOARD_MIGRATED_133_TOP10, true).apply();
            }
            pruneExcessUnpinnedClipboardEntries(ctx, 10);
        }
    }

    public static int getClipboardRetentionMode(Context ctx) {
        if (ctx == null) return CLIP_RETENTION_INFINITE;
        ensureClipboardDefaultsMigrated(ctx);
        String raw = readSyncedString(ctx, PREF_FILE_CLIPBOARD, KEY_CLIP_TTL_MS, "-1");
        int customMin = readSyncedInt(ctx, PREF_FILE_CLIPBOARD, KEY_CLIP_TTL_CUSTOM_MIN, 60);
        return parseClipboardTtlModePure(raw, customMin);
    }

    public static void setClipboardRetentionMode(Context ctx, int mode) {
        if (ctx == null) return;
        ensureClipboardDefaultsMigrated(ctx);
        String ttlStr = ttlPrefStringForModePure(mode);
        putSyncedBool(ctx, PREF_FILE_CLIPBOARD, KEY_CLIP_ENABLED, true);
        putSyncedString(ctx, PREF_FILE_CLIPBOARD, KEY_CLIP_TTL_MS, ttlStr);
        putSyncedBool(ctx, PREF_FILE_CLIPBOARD, KEY_CLIP_SHOW_COUNTDOWN, mode != CLIP_RETENTION_INFINITE);
        GBramsEnginePrefs.removeKey(ctx, GBOARD_KEY_CLIP_THRESHOLD_TIME);
    }

    public static long resolveEffectiveStockClipWindowMs(Context ctx) {
        long now = System.currentTimeMillis();
        if (ctx == null) return computeEffectiveStockClipWindowMsPure(-1L, now);
        int mode = getClipboardRetentionMode(ctx);
        return computeEffectiveStockClipWindowMsPure(ttlMillisForModePure(mode), now);
    }

    private static String readSyncedString(Context ctx, String file, String key, String defVal) {
        SharedPreferences ce = openCePrefs(ctx, file);
        if (ce != null && ce.contains(key)) {
            String v = ce.getString(key, defVal);
            if (v != null) return v;
        }
        SharedPreferences de = openDevicePrefs(ctx, file);
        if (de != null && de.contains(key)) {
            String v = de.getString(key, defVal);
            if (v != null) return v;
        }
        return defVal;
    }

    public static int resolveClipboardMaxCountIndexPure(String raw, int customVal) {
        int val = 10;
        if (raw != null && !raw.trim().isEmpty()) {
            String t = raw.trim();
            if ("custom".equalsIgnoreCase(t)) {
                val = customVal;
            } else {
                try {
                    val = Integer.parseInt(t);
                } catch (Throwable ignore) {}
            }
        }
        if (val < 0) return CLIP_MAX_COUNT_VALUES.length - 1;
        if (val <= 10) return 0;
        if (val <= 20) return 1;
        if (val <= 30) return 2;
        return 3;
    }

    public static int getClipboardMaxCountIndex(Context ctx) {
        if (ctx == null) return 0;
        ensureClipboardDefaultsMigrated(ctx);
        String raw = readSyncedString(ctx, PREF_FILE_CLIPBOARD, KEY_CLIP_MAX_COUNT, "10");
        int customVal = readSyncedInt(ctx, PREF_FILE_CLIPBOARD, KEY_CLIP_MAX_COUNT_CUSTOM, 10);
        return resolveClipboardMaxCountIndexPure(raw, customVal);
    }

    public static int getClipboardMaxCountValue(Context ctx) {
        int idx = getClipboardMaxCountIndex(ctx);
        int clamped = idx < 0 ? 0 : (idx >= CLIP_MAX_COUNT_VALUES.length ? CLIP_MAX_COUNT_VALUES.length - 1 : idx);
        return CLIP_MAX_COUNT_VALUES[clamped];
    }

    public static void setClipboardMaxCountIndex(Context ctx, int idx) {
        if (ctx == null) return;
        int clamped = idx < 0 ? 0 : (idx >= CLIP_MAX_COUNT_VALUES.length ? CLIP_MAX_COUNT_VALUES.length - 1 : idx);
        int target = CLIP_MAX_COUNT_VALUES[clamped];
        putSyncedBool(ctx, PREF_FILE_CLIPBOARD, KEY_CLIP_ENABLED, true);
        if (target == 10) {
            putSyncedString(ctx, PREF_FILE_CLIPBOARD, KEY_CLIP_MAX_COUNT, "10");
        } else {
            putSyncedString(ctx, PREF_FILE_CLIPBOARD, KEY_CLIP_MAX_COUNT, "custom");
        }
        putSyncedInt(ctx, PREF_FILE_CLIPBOARD, KEY_CLIP_MAX_COUNT_CUSTOM, target);
        GBramsEnginePrefs.removeKey(ctx, GBOARD_KEY_CLIP_THRESHOLD_TIME);
        pruneExcessUnpinnedClipboardEntries(ctx, target);
    }

    public static int getClipboardColumnIndex(Context ctx) {
        if (ctx == null) return 1;
        ensureClipboardDefaultsMigrated(ctx);
        String raw = readSyncedString(ctx, PREF_FILE_CLIPBOARD, KEY_CLIP_COLUMN_COUNT, "2");
        if ("1".equals(raw)) return 0;
        if ("3".equals(raw)) return 2;
        return 1;
    }

    public static void setClipboardColumnIndex(Context ctx, int idx) {
        if (ctx == null) return;
        int cols = idx <= 0 ? 1 : (idx >= 2 ? 3 : 2);
        putSyncedString(ctx, PREF_FILE_CLIPBOARD, KEY_CLIP_COLUMN_COUNT, Integer.toString(cols));
    }

    public static String classifyClipboardSnippetKindPure(String text, int entityType) {
        if (text == null) return "text";
        String t = text.trim();
        if (t.isEmpty()) return "text";
        String low = t.toLowerCase(Locale.ROOT);
        if (low.startsWith("http://") || low.startsWith("https://") || low.startsWith("www.")) {
            return "url";
        }
        int atIdx = t.indexOf('@');
        if (t.indexOf(' ') < 0 && t.indexOf('\n') < 0 && atIdx > 0 && t.lastIndexOf('.') > atIdx + 1) {
            return "email";
        }
        StringBuilder digits = new StringBuilder();
        boolean hasPlus = false;
        boolean onlyPhoneChars = true;
        for (int i = 0; i < t.length(); i++) {
            char c = t.charAt(i);
            if (c >= '0' && c <= '9') {
                digits.append(c);
            } else if (c == '+' && i == 0) {
                hasPlus = true;
            } else if (c == ' ' || c == '.' || c == '-' || c == '(' || c == ')') {
                continue;
            } else {
                onlyPhoneChars = false;
                break;
            }
        }
        if (onlyPhoneChars && digits.length() >= 9 && digits.length() <= 13) {
            String d = digits.toString();
            if ((hasPlus && d.startsWith("84")) || d.startsWith("0")) {
                return "phone";
            }
        }
        if (entityType == 1) return "url";
        if (entityType == 2) return "email";
        if (entityType == 3) return "phone";
        return "text";
    }

    public static String describeClipboardKindBadgeVi(String kind) {
        if ("url".equals(kind)) return "Liên kết";
        if ("email".equals(kind)) return "Email";
        if ("phone".equals(kind)) return "Số điện thoại";
        return "Văn bản";
    }

    public static String encodePinnedClipsBackupJson(List<ClipboardEntryItem> list) {
        if (list == null || list.isEmpty()) return "[]";
        StringBuilder sb = new StringBuilder("[");
        boolean first = true;
        for (int i = 0; i < list.size(); i++) {
            ClipboardEntryItem e = list.get(i);
            if (e == null || !e.pinned || e.text == null || e.text.trim().isEmpty()) continue;
            if (!first) sb.append(',');
            first = false;
            sb.append("{\"t\":");
            appendJsonEscaped(sb, e.text);
            sb.append(",\"ts\":").append(e.timestampMs);
            sb.append(",\"et\":").append(e.entityType);
            sb.append('}');
        }
        sb.append(']');
        return sb.toString();
    }

    @SuppressWarnings("unchecked")
    public static List<ClipboardEntryItem> decodePinnedClipsBackupJson(String json) {
        if (json == null || json.trim().isEmpty()) return Collections.emptyList();
        ArrayList<ClipboardEntryItem> out = new ArrayList<ClipboardEntryItem>();
        try {
            Object parsed = new GBramsUpdater.MiniJson(json.trim()).parseValue();
            if (!(parsed instanceof List)) return out;
            List<?> arr = (List<?>) parsed;
            long baseId = System.currentTimeMillis();
            for (int i = 0; i < arr.size(); i++) {
                Object o = arr.get(i);
                if (!(o instanceof Map)) continue;
                Map<String, Object> m = (Map<String, Object>) o;
                String txt = m.get("t") instanceof String ? (String) m.get("t") : null;
                if (txt == null || txt.trim().isEmpty()) continue;
                long ts = m.get("ts") instanceof Number ? ((Number) m.get("ts")).longValue() : (baseId - i);
                int et = m.get("et") instanceof Number ? ((Number) m.get("et")).intValue() : 0;
                out.add(new ClipboardEntryItem(baseId + i, txt, true, et, ts, null));
            }
        } catch (Throwable ignore) {}
        return out;
    }

    private static Uri buildClipboardContentUri(Context ctx) {
        String pkg = ctx != null ? ctx.getPackageName() : "gboardsamsung.com.google.android.inputmethod.latin";
        return Uri.parse("content://" + pkg + ".clipboard_content/clips");
    }

    public static List<ClipboardEntryItem> queryClipboardEntries(Context ctx) {
        if (ctx == null) return Collections.emptyList();
        ArrayList<ClipboardEntryItem> pinnedList = new ArrayList<ClipboardEntryItem>();
        ArrayList<ClipboardEntryItem> recentList = new ArrayList<ClipboardEntryItem>();
        Cursor c = null;
        try {
            c = ctx.getContentResolver().query(
                    buildClipboardContentUri(ctx),
                    null, null, null,
                    "timestamp DESC");
            if (c != null) {
                int idxId = c.getColumnIndex("_id");
                int idxText = c.getColumnIndex("text");
                int idxType = c.getColumnIndex("item_type");
                int idxEntity = c.getColumnIndex("entity_type");
                int idxTs = c.getColumnIndex("timestamp");
                int idxUri = c.getColumnIndex("uri");
                while (c.moveToNext()) {
                    int itemType = idxType >= 0 ? c.getInt(idxType) : 0;
                    if ((itemType & 2) != 0) continue; // skip internal onboarding tip rows
                    long id = idxId >= 0 ? c.getLong(idxId) : 0L;
                    String text = idxText >= 0 ? c.getString(idxText) : "";
                    String uri = idxUri >= 0 ? c.getString(idxUri) : null;
                    if ((text == null || text.trim().isEmpty()) && (uri == null || uri.trim().isEmpty())) {
                        continue;
                    }
                    boolean pinned = (itemType & 1) != 0;
                    int entity = idxEntity >= 0 ? c.getInt(idxEntity) : 0;
                    long ts = idxTs >= 0 ? c.getLong(idxTs) : 0L;
                    ClipboardEntryItem item = new ClipboardEntryItem(
                            id, text != null ? text : "", pinned, entity, ts, uri);
                    if (pinned) {
                        pinnedList.add(item);
                    } else {
                        recentList.add(item);
                    }
                }
            }
        } catch (Throwable ignore) {
        } finally {
            if (c != null) {
                try { c.close(); } catch (Throwable ignore) {}
            }
        }
        ArrayList<ClipboardEntryItem> merged = new ArrayList<ClipboardEntryItem>(pinnedList.size() + recentList.size());
        merged.addAll(pinnedList);
        merged.addAll(recentList);
        return merged;
    }

    public static boolean insertClipboardEntry(Context ctx, String text, boolean pinned) {
        if (ctx == null || text == null || text.trim().isEmpty()) return false;
        String trimmed = text.trim();
        try {
            Uri baseUri = buildClipboardContentUri(ctx);
            List<ClipboardEntryItem> existing = queryClipboardEntries(ctx);
            long now = System.currentTimeMillis();
            for (int i = 0; i < existing.size(); i++) {
                ClipboardEntryItem it = existing.get(i);
                if (trimmed.equals(it.text)) {
                    ContentValues cv = new ContentValues();
                    cv.put("item_type", Integer.valueOf((pinned || it.pinned) ? 1 : 0));
                    cv.put("timestamp", Long.valueOf(now));
                    ctx.getContentResolver().update(ContentUris.withAppendedId(baseUri, it.id), cv, null, null);
                    return true;
                }
            }
            long newId = now;
            for (int guard = 0; guard < 16; guard++) {
                boolean clash = false;
                for (int i = 0; i < existing.size(); i++) {
                    if (existing.get(i).id == newId) {
                        clash = true;
                        newId++;
                        break;
                    }
                }
                if (!clash) break;
            }
            ContentValues cv = new ContentValues();
            cv.put("_id", Long.valueOf(newId));
            cv.put("text", trimmed);
            cv.put("html_text", "");
            cv.put("item_type", Integer.valueOf(pinned ? 1 : 0));
            cv.put("entity_type", Integer.valueOf(0));
            cv.put("timestamp", Long.valueOf(now));
            cv.put("sensitive", Integer.valueOf(0));
            ctx.getContentResolver().insert(baseUri, cv);
            if (!pinned) {
                pruneExcessUnpinnedClipboardEntries(ctx, getClipboardMaxCountValue(ctx));
            }
            return true;
        } catch (Throwable ignore) {
            return false;
        }
    }

    public static boolean setClipboardEntryPinned(Context ctx, long id, boolean pinned) {
        if (ctx == null) return false;
        try {
            ContentValues cv = new ContentValues();
            cv.put("item_type", Integer.valueOf(pinned ? 1 : 0));
            cv.put("timestamp", Long.valueOf(System.currentTimeMillis()));
            boolean ok = ctx.getContentResolver().update(
                    ContentUris.withAppendedId(buildClipboardContentUri(ctx), id), cv, null, null) > 0;
            if (ok && !pinned) {
                pruneExcessUnpinnedClipboardEntries(ctx, getClipboardMaxCountValue(ctx));
            }
            return ok;
        } catch (Throwable ignore) {
            return false;
        }
    }

    public static int pruneExcessUnpinnedClipboardEntries(Context ctx, int maxUnpinned) {
        if (ctx == null || maxUnpinned <= 0) return 0;
        int removed = 0;
        try {
            List<ClipboardEntryItem> all = queryClipboardEntries(ctx);
            int seenUnpinned = 0;
            for (int i = 0; i < all.size(); i++) {
                ClipboardEntryItem it = all.get(i);
                if (it.pinned) continue;
                seenUnpinned++;
                if (seenUnpinned > maxUnpinned) {
                    if (deleteClipboardEntry(ctx, it.id)) {
                        removed++;
                    }
                }
            }
        } catch (Throwable ignore) {}
        return removed;
    }

    public static void ingestSystemPrimaryClipIfNew(Context ctx) {
        if (ctx == null) return;
        try {
            if (!GBramsEnginePrefs.getBool(ctx, GBramsEnginePrefs.KEY_CLIPBOARD_OPT_IN, true)) {
                return;
            }
            ClipboardManager cm = (ClipboardManager) ctx.getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm == null || !cm.hasPrimaryClip()) return;
            ClipData cd = cm.getPrimaryClip();
            if (cd == null || cd.getItemCount() <= 0) return;
            ClipData.Item ci = cd.getItemAt(0);
            if (ci == null) return;
            CharSequence raw = ci.getText();
            if (raw == null) return;
            String trimmed = raw.toString().trim();
            if (trimmed.isEmpty() || trimmed.length() > 100000) return;
            List<ClipboardEntryItem> existing = queryClipboardEntries(ctx);
            for (int i = 0; i < existing.size(); i++) {
                if (trimmed.equals(existing.get(i).text)) {
                    return;
                }
            }
            insertClipboardEntry(ctx, trimmed, false);
        } catch (Throwable ignore) {}
    }

    public static boolean updateClipboardEntryText(Context ctx, long id, String newText, boolean pinned) {
        if (ctx == null || newText == null || newText.trim().isEmpty()) return false;
        try {
            ContentValues cv = new ContentValues();
            cv.put("text", newText.trim());
            cv.put("html_text", "");
            cv.put("item_type", Integer.valueOf(pinned ? 1 : 0));
            cv.put("timestamp", Long.valueOf(System.currentTimeMillis()));
            return ctx.getContentResolver().update(
                    ContentUris.withAppendedId(buildClipboardContentUri(ctx), id), cv, null, null) > 0;
        } catch (Throwable ignore) {
            return false;
        }
    }

    public static boolean deleteClipboardEntry(Context ctx, long id) {
        if (ctx == null) return false;
        try {
            return ctx.getContentResolver().delete(
                    ContentUris.withAppendedId(buildClipboardContentUri(ctx), id), null, null) > 0;
        } catch (Throwable ignore) {
            return false;
        }
    }

    public static int deleteAllUnpinnedClipboardEntries(Context ctx) {
        if (ctx == null) return 0;
        try {
            return ctx.getContentResolver().delete(
                    buildClipboardContentUri(ctx), "item_type = 0", null);
        } catch (Throwable ignore) {
            return 0;
        }
    }

    public static String exportPinnedClipsForBackup(Context ctx) {
        List<ClipboardEntryItem> all = queryClipboardEntries(ctx);
        ArrayList<ClipboardEntryItem> pinned = new ArrayList<ClipboardEntryItem>();
        for (int i = 0; i < all.size(); i++) {
            if (all.get(i).pinned && !all.get(i).text.trim().isEmpty()) {
                pinned.add(all.get(i));
            }
        }
        return encodePinnedClipsBackupJson(pinned);
    }

    public static int restorePinnedClipsFromBackup(Context ctx, String json) {
        List<ClipboardEntryItem> decoded = decodePinnedClipsBackupJson(json);
        int count = 0;
        for (int i = decoded.size() - 1; i >= 0; i--) {
            if (insertClipboardEntry(ctx, decoded.get(i).text, true)) {
                count++;
            }
        }
        return count;
    }

    public static String formatClipboardSummaryBadge(Context ctx) {
        List<ClipboardEntryItem> items = queryClipboardEntries(ctx);
        int pinned = 0;
        int recent = 0;
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i).pinned) pinned++;
            else recent++;
        }
        if (pinned == 0 && recent == 0) return "Chưa có mục nào";
        if (pinned > 0 && recent > 0) return pinned + " ghim · " + recent + " gần đây";
        return pinned > 0 ? (pinned + " đã ghim") : (recent + " gần đây");
    }

    public static void populateNotesPage(final BramsSettingsActivity act, final LinearLayout host) {
        final AppleHigUi.HigPalette p = act.hig;
        host.removeAllViews();
        AppleHigUi.addSectionHeader(p, host, "Ghi chú trong bảng nhớ tạm");
        LinearLayout card = AppleHigUi.createInsetCard(p);
        AppleHigUi.addNavigationRow(p, card, AppleHigUi.IOS_BLUE, AppleHigUi.ICON_COPY,
                "Thêm ghi chú", "Đoạn văn hay dùng: địa chỉ, số tài khoản, lời chào…", null,
                new Runnable() {
                    @Override public void run() {
                        GBramsClipPanel.showNoteEditorDialog(act, 0L, null, new Runnable() {
                            @Override public void run() { populateNotesPage(act, host); }
                        });
                    }
                });
        List<GBramsClipPanel.Note> notes = GBramsClipPanel.loadNotes(act);
        for (final GBramsClipPanel.Note n : notes) {
            int badge = n.color > 0 ? (GBramsClipPanel.NOTE_COLORS[n.color] & 0xFFFFFFFF) : AppleHigUi.IOS_GRAY;
            AppleHigUi.addNavigationRow(p, card, badge, AppleHigUi.ICON_COPY,
                    GBramsClipPanel.previewTextPure(n.text.replace('\n', ' '), 60), null, null,
                    new Runnable() {
                        @Override public void run() {
                            GBramsClipPanel.showNoteEditorDialog(act, n.id, null, new Runnable() {
                                @Override public void run() { populateNotesPage(act, host); }
                            });
                        }
                    });
        }
        AppleHigUi.mountInsetCard(p, host, card);
        AppleHigUi.addSectionFooter(p, host,
                "Mở bảng nhớ tạm trên bàn phím › tab Ghi chú, chạm vào thẻ để chèn. Nhấn giữ thẻ để sửa, đổi màu hoặc xoá.");
    }

    public static void populateClipboardPage(final BramsSettingsActivity act, final LinearLayout host) {
        final AppleHigUi.HigPalette p = act.hig;
        final Context ctx = act;
        final SharedPreferences liqSp = Prefs.get(ctx);
        ensureClipboardDefaultsMigrated(ctx);
        ingestSystemPrimaryClipIfNew(ctx);
        host.removeAllViews();
        final TextView[] summaryBadgeRef = new TextView[1];

        // 0. Bảng nhớ tạm dạng thẻ (Ghi chú · Bảng nhớ tạm · Gõ tắt)
        AppleHigUi.addSectionHeader(p, host, "Giao diện bảng nhớ tạm");
        LinearLayout styleCard = AppleHigUi.createInsetCard(p);
        AppleHigUi.addSwitchRow(
                p, styleCard, AppleHigUi.IOS_BLUE, AppleHigUi.ICON_CLIPBOARD,
                "Bảng nhớ tạm dạng thẻ",
                "3 tab Ghi chú · Bảng nhớ tạm · Gõ tắt, thẻ rộng, chạm để chèn",
                GBramsClipPanel.isEnabled(ctx),
                new AppleHigUi.ToggleListener() {
                    @Override
                    public void onToggle(boolean checked) {
                        GBramsClipPanel.setEnabled(ctx, checked);
                    }
                });
        AppleHigUi.addNavigationRow(p, styleCard, AppleHigUi.IOS_ORANGE, AppleHigUi.ICON_COPY,
                "Ghi chú", "Thêm, sửa, xoá ghi chú hiện trong tab Ghi chú", null,
                new Runnable() {
                    @Override public void run() { openUnifiedSubPageByRoute(act, "notes"); }
                });
        AppleHigUi.mountInsetCard(p, host, styleCard);

        // 1. Thời gian lưu trữ & Tắt tự động xoá sau 1 giờ
        AppleHigUi.addSectionHeader(p, host, "Thời gian lưu & Chống tự xoá");
        LinearLayout retCard = AppleHigUi.createInsetCard(p);

        final int initMode = getClipboardRetentionMode(ctx);
        final boolean initAutoDelete = (initMode != CLIP_RETENTION_INFINITE);
        final LinearLayout durationBox = new LinearLayout(ctx);
        durationBox.setOrientation(LinearLayout.VERTICAL);
        durationBox.setPadding(p.px(16f), p.px(10f), p.px(14f), p.px(12f));
        durationBox.setVisibility(initAutoDelete ? View.VISIBLE : View.GONE);

        TextView durTitle = AppleHigUi.label(ctx, "Tự động dọn mục chưa ghim sau", 14.5f, p.label, 0);
        durTitle.setPadding(0, 0, 0, p.px(8f));
        durationBox.addView(durTitle);
        int initSegIdx = initAutoDelete ? Math.max(0, Math.min(3, initMode - 1)) : 1; // default 24h when turned on
        LinearLayout durSeg = AppleHigUi.createSegmentedControl(
                p, CLIP_AUTO_DELETE_LABELS_VI, initSegIdx,
                new AppleHigUi.SegmentListener() {
                    @Override
                    public void onSelect(int index) {
                        setClipboardRetentionMode(ctx, index + 1);
                    }
                });
        durationBox.addView(durSeg, new LinearLayout.LayoutParams(AppleHigUi.MATCH, AppleHigUi.WRAP));

        AppleHigUi.addSwitchRow(
                p, retCard, AppleHigUi.IOS_GREEN, AppleHigUi.ICON_LOCK,
                "Tắt tự xoá sau 1 giờ",
                "Giữ các mục sao chép gần nhất (mặc định 10 mục) thay vì tự xoá sau 1 tiếng",
                !initAutoDelete,
                new AppleHigUi.ToggleListener() {
                    @Override
                    public void onToggle(boolean keepForever) {
                        if (keepForever) {
                            setClipboardRetentionMode(ctx, CLIP_RETENTION_INFINITE);
                            durationBox.setVisibility(View.GONE);
                        } else {
                            setClipboardRetentionMode(ctx, CLIP_RETENTION_24H);
                            durationBox.setVisibility(View.VISIBLE);
                            populateClipboardPage(act, host);
                        }
                    }
                });

        retCard.addView(durationBox, new LinearLayout.LayoutParams(AppleHigUi.MATCH, AppleHigUi.WRAP));

        AppleHigUi.addInsetSeparator(p, retCard, true);
        LinearLayout maxBox = new LinearLayout(ctx);
        maxBox.setOrientation(LinearLayout.VERTICAL);
        maxBox.setPadding(p.px(16f), p.px(11f), p.px(14f), p.px(12f));
        TextView maxTitle = AppleHigUi.label(ctx, "Số mục gần nhất lưu lại (không tính mục ghim)", 15f, p.label, 1);
        maxTitle.setPadding(0, 0, 0, p.px(8f));
        maxBox.addView(maxTitle);
        LinearLayout maxSeg = AppleHigUi.createSegmentedControl(
                p, CLIP_MAX_COUNT_LABELS_VI, getClipboardMaxCountIndex(ctx),
                new AppleHigUi.SegmentListener() {
                    @Override
                    public void onSelect(int index) {
                        setClipboardMaxCountIndex(ctx, index);
                        if (summaryBadgeRef[0] != null) {
                            summaryBadgeRef[0].setText(formatClipboardSummaryBadge(ctx));
                        }
                    }
                });
        maxBox.addView(maxSeg, new LinearLayout.LayoutParams(AppleHigUi.MATCH, AppleHigUi.WRAP));
        retCard.addView(maxBox, new LinearLayout.LayoutParams(AppleHigUi.MATCH, AppleHigUi.WRAP));
        AppleHigUi.mountInsetCard(p, host, retCard);

        // 2. Quản lý mục đã lưu & Mẫu câu ghim sẵn
        AppleHigUi.addSectionHeader(p, host, "Kho nội dung & Mẫu câu ghim sẵn");
        LinearLayout mgrCard = AppleHigUi.createInsetCard(p);
        summaryBadgeRef[0] = AppleHigUi.addNavigationRow(
                p, mgrCard, AppleHigUi.IOS_INDIGO, AppleHigUi.ICON_CLIPBOARD,
                "Quản lý mục đã lưu & Đã ghim",
                "Tìm kiếm, ghim cố định lên đầu, chỉnh sửa hoặc sao chép lại 1 chạm",
                formatClipboardSummaryBadge(ctx),
                new Runnable() {
                    @Override
                    public void run() {
                        openClipboardManagerSubPage(act);
                    }
                });
        AppleHigUi.addNavigationRow(
                p, mgrCard, AppleHigUi.IOS_BLUE, AppleHigUi.ICON_SPARKLE,
                "Thêm mẫu câu / Ghi chú ghim sẵn",
                "Tạo sẵn STK ngân hàng, địa chỉ, email hoặc câu mẫu vào thẳng bàn phím",
                "Thêm",
                new Runnable() {
                    @Override
                    public void run() {
                        showClipboardEntryEditorDialog(act, null, new Runnable() {
                            @Override
                            public void run() {
                                if (summaryBadgeRef[0] != null) {
                                    summaryBadgeRef[0].setText(formatClipboardSummaryBadge(ctx));
                                }
                            }
                        });
                    }
                });
        AppleHigUi.mountInsetCard(p, host, mgrCard);

        // 3. Hiển thị & Tiện ích khay nhớ tạm trên bàn phím
        AppleHigUi.addSectionHeader(p, host, "Khay nhớ tạm trên bàn phím");
        LinearLayout card = AppleHigUi.createInsetCard(p);

        AppleHigUi.addSwitchRow(
                p, card, AppleHigUi.IOS_ORANGE, AppleHigUi.ICON_CLIPBOARD,
                "Lưu lịch sử bảng nhớ tạm",
                "Tự động ghi lại các đoạn văn bản sao chép vào khay nhớ bàn phím",
                GBramsEnginePrefs.getBool(ctx, GBramsEnginePrefs.KEY_CLIPBOARD_OPT_IN, true),
                new AppleHigUi.ToggleListener() {
                    @Override
                    public void onToggle(boolean checked) {
                        GBramsEnginePrefs.putBool(ctx, GBramsEnginePrefs.KEY_CLIPBOARD_OPT_IN, checked);
                    }
                });

        AppleHigUi.addInsetSeparator(p, card, true);
        LinearLayout colBox = new LinearLayout(ctx);
        colBox.setOrientation(LinearLayout.VERTICAL);
        colBox.setPadding(p.px(16f), p.px(11f), p.px(14f), p.px(12f));
        TextView colTitle = AppleHigUi.label(ctx, "Bố cục hiển thị trong bàn phím", 15f, p.label, 1);
        colTitle.setPadding(0, 0, 0, p.px(8f));
        colBox.addView(colTitle);
        LinearLayout colSeg = AppleHigUi.createSegmentedControl(
                p, CLIP_COLUMN_LABELS_VI, getClipboardColumnIndex(ctx),
                new AppleHigUi.SegmentListener() {
                    @Override
                    public void onSelect(int index) {
                        setClipboardColumnIndex(ctx, index);
                    }
                });
        colBox.addView(colSeg, new LinearLayout.LayoutParams(AppleHigUi.MATCH, AppleHigUi.WRAP));
        card.addView(colBox, new LinearLayout.LayoutParams(AppleHigUi.MATCH, AppleHigUi.WRAP));

        AppleHigUi.addSwitchRow(
                p, card, AppleHigUi.IOS_BLUE, AppleHigUi.ICON_SPARKLE,
                "Chip dán nhanh trên thanh gợi ý",
                "Tự hiển thị mã xác thực, số điện thoại, email hoặc liên kết vừa chép",
                GBramsEnginePrefs.getBool(ctx, GBramsEnginePrefs.KEY_INLINE_SUGGESTION, true),
                new AppleHigUi.ToggleListener() {
                    @Override
                    public void onToggle(boolean checked) {
                        GBramsEnginePrefs.putBool(ctx, GBramsEnginePrefs.KEY_INLINE_SUGGESTION, checked);
                        if (liqSp != null) liqSp.edit().putBoolean(Prefs.SMART_CLIP, checked).apply();
                    }
                });

        AppleHigUi.addSwitchRow(
                p, card, AppleHigUi.IOS_PURPLE, AppleHigUi.ICON_MAGIC,
                "Tự tách SĐT, Email, Liên kết & Địa chỉ",
                "Tách riêng số điện thoại, đường dẫn và email từ đoạn văn bản dài để dán lẻ",
                !readSyncedBool(ctx, PREF_FILE_CLIPBOARD, KEY_CLIP_SAMSUNG_MODE, false),
                new AppleHigUi.ToggleListener() {
                    @Override
                    public void onToggle(boolean smartSplit) {
                        putSyncedBool(ctx, PREF_FILE_CLIPBOARD, KEY_CLIP_SAMSUNG_MODE, !smartSplit);
                    }
                });

        AppleHigUi.addSwitchRow(
                p, card, AppleHigUi.IOS_RED, AppleHigUi.ICON_CLIPBOARD,
                "Nút xoá nhanh mục chưa ghim trên bàn phím",
                "Hiện nút thùng rác trên thanh tiêu đề khay nhớ tạm để dọn 1 chạm",
                readSyncedBool(ctx, PREF_FILE_CLIPBOARD, KEY_CLIP_CLEAR_ALL_BTN, true),
                new AppleHigUi.ToggleListener() {
                    @Override
                    public void onToggle(boolean checked) {
                        putSyncedBool(ctx, PREF_FILE_CLIPBOARD, KEY_CLIP_CLEAR_ALL_BTN, checked);
                    }
                });

        AppleHigUi.addSwitchRow(
                p, card, AppleHigUi.IOS_CYAN, AppleHigUi.ICON_GAUGE,
                "Hiện thời gian sao chép & số thứ tự",
                "Hiển thị mốc giờ sao chép và thứ tự #1, #2 trên từng thẻ nhớ tạm",
                readSyncedBool(ctx, PREF_FILE_CLIPBOARD, KEY_CLIP_SHOW_CREATION_TIME, true),
                new AppleHigUi.ToggleListener() {
                    @Override
                    public void onToggle(boolean checked) {
                        putSyncedBool(ctx, PREF_FILE_CLIPBOARD, KEY_CLIP_SHOW_CREATION_TIME, checked);
                        putSyncedBool(ctx, PREF_FILE_CLIPBOARD, KEY_CLIP_SHOW_ORDER_INDEX, checked);
                    }
                });

        AppleHigUi.addSwitchRow(
                p, card, AppleHigUi.IOS_TEAL, AppleHigUi.ICON_PALETTE,
                "Lưu ảnh chụp màn hình gần đây",
                "Cho phép dán nhanh ảnh vừa chụp màn hình vào khung trò chuyện",
                GBramsEnginePrefs.getBool(ctx, GBramsEnginePrefs.KEY_CLIPBOARD_SCREENSHOT, false),
                new AppleHigUi.ToggleListener() {
                    @Override
                    public void onToggle(boolean checked) {
                        GBramsEnginePrefs.putBool(ctx, GBramsEnginePrefs.KEY_CLIPBOARD_SCREENSHOT, checked);
                    }
                });

        AppleHigUi.mountInsetCard(p, host, card);

        // 4. Dọn dẹp nhanh
        AppleHigUi.addSectionHeader(p, host, "Dọn dẹp bộ nhớ tạm");
        LinearLayout clearCard = AppleHigUi.createInsetCard(p);
        AppleHigUi.addNavigationRow(
                p, clearCard, AppleHigUi.IOS_ORANGE, AppleHigUi.ICON_CLIPBOARD,
                "Xoá tất cả mục chưa ghim",
                "Dọn sạch lịch sử gần đây, giữ nguyên 100% các mục đã ghim",
                "Dọn nhanh",
                new Runnable() {
                    @Override
                    public void run() {
                        int removed = deleteAllUnpinnedClipboardEntries(ctx);
                        if (summaryBadgeRef[0] != null) {
                            summaryBadgeRef[0].setText(formatClipboardSummaryBadge(ctx));
                        }
                        Toast.makeText(
                                ctx,
                                removed > 0 ? ("Đã xoá " + removed + " mục chưa ghim") : "Không có mục chưa ghim nào để xoá",
                                Toast.LENGTH_SHORT).show();
                    }
                });

        final TextView[] clipStateRef = new TextView[1];
        clipStateRef[0] = AppleHigUi.addNavigationRow(
                p, clearCard, AppleHigUi.IOS_RED, AppleHigUi.ICON_CLIPBOARD,
                "Xoá nội dung đang sao chép hiện tại",
                "Làm trống bộ nhớ tạm hiện hành của hệ thống",
                hasPrimaryClip(ctx) ? "Đang có dữ liệu" : "Đang trống",
                new Runnable() {
                    @Override
                    public void run() {
                        clearSystemClipboard(ctx);
                        if (clipStateRef[0] != null) clipStateRef[0].setText("Đang trống");
                        Toast.makeText(ctx, "Đã xoá nội dung bộ nhớ tạm hiện tại", Toast.LENGTH_SHORT).show();
                    }
                });
        AppleHigUi.mountInsetCard(p, host, clearCard);
        AppleHigUi.addSectionFooter(
                p, host,
                "Mẹo: Trong khay nhớ tạm trên bàn phím, chạm vào mục để dán ngay, nhấn giữ để ghim cố định lên đầu hoặc sửa/xoá. Các mục đã ghim sẽ được bảo toàn khi Sao lưu & Khôi phục.");
    }

    public static void openClipboardManagerSubPage(final BramsSettingsActivity act) {
        if (act == null) return;
        act.openSubPage("Bảng nhớ tạm", "Quản lý mục đã lưu", new BramsSettingsActivity.SubPageBuilder() {
            @Override
            public void populate(BramsSettingsActivity a, LinearLayout subHost) {
                populateClipboardManagerSubPage(a, subHost);
            }
        });
    }

    public static void populateClipboardManagerSubPage(final BramsSettingsActivity act, final LinearLayout host) {
        final AppleHigUi.HigPalette p = act.hig;
        ensureClipboardDefaultsMigrated(act);
        ingestSystemPrimaryClipIfNew(act);
        host.removeAllViews();

        // Add button + clear unpinned top action card
        LinearLayout topCard = AppleHigUi.createInsetCard(p);
        final Runnable[] reloadRef = new Runnable[1];
        AppleHigUi.addNavigationRow(
                p, topCard, AppleHigUi.IOS_GREEN, AppleHigUi.ICON_SPARKLE,
                "Thêm mẫu câu / Ghi chú ghim sẵn",
                "Tạo văn bản mẫu cố định (STK, địa chỉ, email, chữ ký…)",
                "Thêm",
                new Runnable() {
                    @Override
                    public void run() {
                        showClipboardEntryEditorDialog(act, null, reloadRef[0]);
                    }
                });
        AppleHigUi.mountInsetCard(p, host, topCard);

        // Search input + 4-way filter tabs
        LinearLayout filterCard = AppleHigUi.createInsetCard(p);
        final EditText searchEt = new EditText(act);
        searchEt.setHint("Tìm nội dung, SĐT, email, liên kết…");
        searchEt.setHintTextColor(p.tertiaryLabel);
        searchEt.setTextColor(p.label);
        searchEt.setTextSize(15f);
        searchEt.setSingleLine(true);
        searchEt.setBackground(null);
        searchEt.setPadding(p.px(16f), p.px(12f), p.px(16f), p.px(10f));
        filterCard.addView(searchEt, new LinearLayout.LayoutParams(AppleHigUi.MATCH, AppleHigUi.WRAP));

        AppleHigUi.addInsetSeparator(p, filterCard, false);
        LinearLayout tabWrap = new LinearLayout(act);
        tabWrap.setOrientation(LinearLayout.VERTICAL);
        tabWrap.setPadding(p.px(12f), p.px(10f), p.px(12f), p.px(10f));
        final int[] activeTab = new int[]{0}; // 0=All, 1=Pinned, 2=Recent, 3=Smart entities
        final Runnable[] renderRef = new Runnable[1];
        LinearLayout tabSeg = AppleHigUi.createSegmentedControl(
                p, new String[]{"Tất cả", "Đã ghim", "Gần đây", "SĐT/Link"}, 0,
                new AppleHigUi.SegmentListener() {
                    @Override
                    public void onSelect(int index) {
                        activeTab[0] = index;
                        if (renderRef[0] != null) renderRef[0].run();
                    }
                });
        tabWrap.addView(tabSeg, new LinearLayout.LayoutParams(AppleHigUi.MATCH, AppleHigUi.WRAP));
        filterCard.addView(tabWrap, new LinearLayout.LayoutParams(AppleHigUi.MATCH, AppleHigUi.WRAP));
        AppleHigUi.mountInsetCard(p, host, filterCard);

        final TextView countTv = AppleHigUi.label(act, "", 13f, p.secondaryLabel, 1);
        countTv.setPadding(p.px(22f), p.px(8f), p.px(22f), p.px(6f));
        host.addView(countTv, new LinearLayout.LayoutParams(AppleHigUi.MATCH, AppleHigUi.WRAP));

        final LinearLayout listHost = new LinearLayout(act);
        listHost.setOrientation(LinearLayout.VERTICAL);
        host.addView(listHost, new LinearLayout.LayoutParams(AppleHigUi.MATCH, AppleHigUi.WRAP));

        final List<ClipboardEntryItem> allItems = new ArrayList<ClipboardEntryItem>();
        final SimpleDateFormat sdf = new SimpleDateFormat("HH:mm · dd/MM", Locale.US);

        renderRef[0] = new Runnable() {
            @Override
            public void run() {
                listHost.removeAllViews();
                String q = searchEt.getText() != null
                        ? GBramsSearch.normalizeText(searchEt.getText().toString().trim())
                        : "";
                ArrayList<ClipboardEntryItem> filtered = new ArrayList<ClipboardEntryItem>();
                for (int i = 0; i < allItems.size(); i++) {
                    ClipboardEntryItem it = allItems.get(i);
                    String kind = classifyClipboardSnippetKindPure(it.text, it.entityType);
                    if (activeTab[0] == 1 && !it.pinned) continue;
                    if (activeTab[0] == 2 && it.pinned) continue;
                    if (activeTab[0] == 3 && "text".equals(kind)) continue;
                    String disp = !it.text.isEmpty() ? it.text : "[Ảnh chụp màn hình]";
                    if (!q.isEmpty()
                            && !GBramsSearch.normalizeText(disp).contains(q)
                            && !GBramsSearch.normalizeText(describeClipboardKindBadgeVi(kind)).contains(q)) {
                        continue;
                    }
                    filtered.add(it);
                }
                countTv.setText("DANH SÁCH NHỚ TẠM (" + filtered.size() + " MỤC)");
                if (filtered.isEmpty()) {
                    LinearLayout emptyCard = AppleHigUi.createInsetCard(p);
                    TextView emptyTv = AppleHigUi.label(
                            act,
                            allItems.isEmpty()
                                    ? "Khay nhớ tạm hiện đang trống. Hãy sao chép bất kỳ văn bản nào hoặc bấm \"Thêm mẫu câu / Ghi chú ghim sẵn\" ở trên."
                                    : "Không có mục nào khớp với bộ lọc hiện tại.",
                            14.2f, p.secondaryLabel, 0);
                    emptyTv.setPadding(p.px(16f), p.px(16f), p.px(16f), p.px(16f));
                    emptyCard.addView(emptyTv);
                    AppleHigUi.mountInsetCard(p, listHost, emptyCard);
                    return;
                }

                LinearLayout itemsCard = AppleHigUi.createInsetCard(p);
                int limit = Math.min(filtered.size(), 150);
                for (int i = 0; i < limit; i++) {
                    final ClipboardEntryItem item = filtered.get(i);
                    if (i > 0) AppleHigUi.addInsetSeparator(p, itemsCard, false);

                    LinearLayout itemBox = new LinearLayout(act);
                    itemBox.setOrientation(LinearLayout.VERTICAL);
                    itemBox.setPadding(p.px(16f), p.px(12f), p.px(14f), p.px(11f));

                    String dispText = !item.text.isEmpty() ? item.text : "[Ảnh chụp màn hình]";
                    TextView bodyTv = AppleHigUi.label(act, dispText, 15f, p.label, 0);
                    bodyTv.setMaxLines(4);
                    bodyTv.setEllipsize(TextUtils.TruncateAt.END);
                    itemBox.addView(bodyTv, new LinearLayout.LayoutParams(AppleHigUi.MATCH, AppleHigUi.WRAP));

                    String kind = classifyClipboardSnippetKindPure(item.text, item.entityType);
                    String timeStr = item.timestampMs > 0L ? sdf.format(new Date(item.timestampMs)) : "";
                    String meta = (item.pinned ? "★ Đã ghim cố định" : "Gần đây")
                            + " · " + describeClipboardKindBadgeVi(kind)
                            + (!timeStr.isEmpty() ? (" · " + timeStr) : "");
                    TextView metaTv = AppleHigUi.label(act, meta, 12.2f, item.pinned ? p.blue : p.secondaryLabel, 0);
                    metaTv.setPadding(0, p.px(4f), 0, p.px(8f));
                    itemBox.addView(metaTv);

                    LinearLayout actions = new LinearLayout(act);
                    actions.setOrientation(LinearLayout.HORIZONTAL);
                    actions.setGravity(Gravity.CENTER_VERTICAL);

                    actions.addView(buildClipChipBtn(act, p, item.pinned ? "Bỏ ghim" : "Ghim", p.blue, new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            if (setClipboardEntryPinned(act, item.id, !item.pinned)) {
                                reloadRef[0].run();
                            }
                        }
                    }));

                    if (!item.text.isEmpty()) {
                        View cpBtn = buildClipChipBtn(act, p, "Chép", AppleHigUi.IOS_GREEN, new View.OnClickListener() {
                            @Override
                            public void onClick(View v) {
                                try {
                                    ClipboardManager cm = (ClipboardManager) act.getSystemService(Context.CLIPBOARD_SERVICE);
                                    if (cm != null) {
                                        cm.setPrimaryClip(ClipData.newPlainText("GBrams", item.text));
                                        Toast.makeText(act, "Đã sao chép vào bộ nhớ tạm", Toast.LENGTH_SHORT).show();
                                    }
                                } catch (Throwable ignore) {}
                            }
                        });
                        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(AppleHigUi.WRAP, AppleHigUi.WRAP);
                        clp.leftMargin = p.px(8f);
                        actions.addView(cpBtn, clp);

                        View edBtn = buildClipChipBtn(act, p, "Sửa", AppleHigUi.IOS_INDIGO, new View.OnClickListener() {
                            @Override
                            public void onClick(View v) {
                                showClipboardEntryEditorDialog(act, item, reloadRef[0]);
                            }
                        });
                        LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(AppleHigUi.WRAP, AppleHigUi.WRAP);
                        elp.leftMargin = p.px(8f);
                        actions.addView(edBtn, elp);
                    }

                    View delBtn = buildClipChipBtn(act, p, "Xoá", AppleHigUi.IOS_RED, new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            if (deleteClipboardEntry(act, item.id)) {
                                reloadRef[0].run();
                            }
                        }
                    });
                    LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(AppleHigUi.WRAP, AppleHigUi.WRAP);
                    dlp.leftMargin = p.px(8f);
                    actions.addView(delBtn, dlp);

                    itemBox.addView(actions, new LinearLayout.LayoutParams(AppleHigUi.MATCH, AppleHigUi.WRAP));
                    itemsCard.addView(itemBox, new LinearLayout.LayoutParams(AppleHigUi.MATCH, AppleHigUi.WRAP));
                }
                AppleHigUi.mountInsetCard(p, listHost, itemsCard);
            }
        };

        reloadRef[0] = new Runnable() {
            @Override
            public void run() {
                allItems.clear();
                allItems.addAll(queryClipboardEntries(act));
                renderRef[0].run();
            }
        };

        searchEt.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(android.text.Editable s) {
                renderRef[0].run();
            }
        });
        reloadRef[0].run();
    }

    private static TextView buildClipChipBtn(
            Context ctx, AppleHigUi.HigPalette p, String label, int accentCol, View.OnClickListener listener) {
        TextView tv = AppleHigUi.label(ctx, label, 12.8f, accentCol, 1);
        tv.setPadding(p.px(11f), p.px(5.5f), p.px(11f), p.px(5.5f));
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(p.px(9f));
        int alphaBg = ((accentCol & 0x00FFFFFF) | (p.dark ? 0x2E000000 : 0x1A000000));
        bg.setColor(alphaBg);
        tv.setBackground(bg);
        tv.setOnClickListener(listener);
        return tv;
    }

    private static void showClipboardEntryEditorDialog(
            final BramsSettingsActivity act,
            final ClipboardEntryItem editingOrNull,
            final Runnable onSaved) {
        if (act == null || act.isFinishing()) return;
        final AppleHigUi.HigPalette p = act.hig;
        final Dialog dlg = new Dialog(act);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dlg.setCanceledOnTouchOutside(true);

        DisplayMetrics dm = act.getResources().getDisplayMetrics();
        int targetW = GBramsUpdater.computePopupWidthPx(dm.widthPixels, p.dp, 1.0f);

        LinearLayout card = new LinearLayout(act);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(p.px(20f), p.px(18f), p.px(20f), p.px(16f));
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(p.dp * 20f);
        bg.setColor(p.dark ? 0xFF1E1E22 : 0xFFFFFFFF);
        bg.setStroke(Math.max(1, Math.round(p.dp * 0.7f)), p.separator);
        card.setBackground(bg);

        card.addView(AppleHigUi.label(
                act, editingOrNull == null ? "Thêm mẫu câu nhớ tạm" : "Chỉnh sửa nội dung nhớ tạm", 17f, p.label, 1));

        final EditText bodyEdit = buildHigInput(act, p, "Nhập văn bản, STK, địa chỉ, email hoặc câu mẫu…");
        bodyEdit.setSingleLine(false);
        bodyEdit.setMinLines(3);
        bodyEdit.setMaxLines(6);
        bodyEdit.setGravity(Gravity.TOP | Gravity.START);
        if (editingOrNull != null) {
            bodyEdit.setText(editingOrNull.text);
        }
        LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(AppleHigUi.MATCH, AppleHigUi.WRAP);
        elp.topMargin = p.px(12f);
        elp.bottomMargin = p.px(10f);
        card.addView(bodyEdit, elp);

        final boolean[] pinChecked = new boolean[]{editingOrNull == null || editingOrNull.pinned};
        LinearLayout pinRow = new LinearLayout(act);
        pinRow.setOrientation(LinearLayout.HORIZONTAL);
        pinRow.setGravity(Gravity.CENTER_VERTICAL);
        pinRow.setPadding(0, p.px(4f), 0, p.px(12f));
        TextView pinLbl = AppleHigUi.label(act, "Ghim cố định lên đầu khay nhớ tạm", 14.5f, p.label, 0);
        pinRow.addView(pinLbl, new LinearLayout.LayoutParams(0, AppleHigUi.WRAP, 1f));
        final AppleHigUi.HigSwitchView pinSw = new AppleHigUi.HigSwitchView(p, pinChecked[0]);
        pinSw.setListener(new AppleHigUi.ToggleListener() {
            @Override
            public void onToggle(boolean checked) {
                pinChecked[0] = checked;
            }
        });
        pinRow.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pinSw.toggleFromUser();
            }
        });
        pinRow.addView(pinSw, new LinearLayout.LayoutParams(p.px(51f), p.px(31f)));
        card.addView(pinRow, new LinearLayout.LayoutParams(AppleHigUi.MATCH, AppleHigUi.WRAP));

        LinearLayout btnRow = new LinearLayout(act);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);

        TextView cancelBtn = buildDialogButton(act, p, "Huỷ", p.secondaryLabel, false);
        cancelBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
            }
        });
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, AppleHigUi.WRAP, 1f);
        clp.rightMargin = p.px(8f);
        btnRow.addView(cancelBtn, clp);

        TextView saveBtn = buildDialogButton(act, p, "Lưu", p.blue, true);
        saveBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String txt = bodyEdit.getText() != null ? bodyEdit.getText().toString().trim() : "";
                if (txt.isEmpty()) {
                    Toast.makeText(act, "Vui lòng nhập nội dung cần lưu", Toast.LENGTH_SHORT).show();
                    return;
                }
                boolean ok = (editingOrNull == null)
                        ? insertClipboardEntry(act, txt, pinChecked[0])
                        : updateClipboardEntryText(act, editingOrNull.id, txt, pinChecked[0]);
                if (!ok) {
                    Toast.makeText(act, "Không thể ghi vào khay nhớ tạm", Toast.LENGTH_SHORT).show();
                    return;
                }
                dlg.dismiss();
                if (onSaved != null) onSaved.run();
            }
        });
        btnRow.addView(saveBtn, new LinearLayout.LayoutParams(0, AppleHigUi.WRAP, 1f));
        card.addView(btnRow, new LinearLayout.LayoutParams(AppleHigUi.MATCH, AppleHigUi.WRAP));

        dlg.setContentView(card);
        Window w = dlg.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(0));
            w.setLayout(targetW, AppleHigUi.WRAP);
            w.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
        }
        dlg.show();
        bodyEdit.requestFocus();
    }

    private static boolean hasPrimaryClip(Context ctx) {
        try {
            ClipboardManager cm = (ClipboardManager) ctx.getSystemService(Context.CLIPBOARD_SERVICE);
            return cm != null && cm.hasPrimaryClip();
        } catch (Throwable ignore) {
            return false;
        }
    }

    private static void clearSystemClipboard(Context ctx) {
        try {
            ClipboardManager cm = (ClipboardManager) ctx.getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm == null) return;
            if (Build.VERSION.SDK_INT >= 28) {
                cm.clearPrimaryClip();
            } else {
                cm.setPrimaryClip(ClipData.newPlainText("", ""));
            }
        } catch (Throwable ignore) {}
    }

    // =========================================================================
    // 4. NHẬP LIỆU BẰNG GIỌNG NÓI (VOICE TYPING & AI RAMBLER)
    // =========================================================================

    public static boolean hasRecordAudioPermission(Context ctx) {
        if (ctx == null) return true;
        try {
            if (Build.VERSION.SDK_INT >= 23) {
                return ctx.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)
                        == android.content.pm.PackageManager.PERMISSION_GRANTED;
            }
            return true;
        } catch (Throwable ignore) {
            return true;
        }
    }

    public static int clampVoiceDictationMode(int mode) {
        if (mode < VOICE_MODE_STANDARD) return VOICE_MODE_STANDARD;
        if (mode > VOICE_MODE_RAMBLER) return VOICE_MODE_RAMBLER;
        return mode;
    }

    public static String describeVoiceDictationMode(int mode) {
        int norm = clampVoiceDictationMode(mode);
        if (norm == VOICE_MODE_RAMBLER) {
            return "AI Rambler: nói xong mới hiện chữ, vì máy chủ cần nghe hết câu để lọc từ thừa và sửa theo lệnh";
        }
        if (norm == VOICE_MODE_ADVANCED) {
            return "Nâng cao (khuyên dùng): chữ hiện ngay khi đang nói, tự thêm dấu câu";
        }
        return "Tiêu chuẩn: nhập văn bản bằng giọng nói truyền thống cơ bản";
    }

    public static int getVoiceDictationMode(Context ctx) {
        Integer cached = sCachedVoiceMode;
        if (cached != null) return cached.intValue();
        int resolved = VOICE_MODE_ADVANCED;
        if (ctx != null) {
            SharedPreferences bsp = BramsPrefs.get(ctx);
            if (bsp != null) {
                boolean migrated = bsp.getBoolean(PREF_VOICE_STREAMING_MIGRATED_132, false);
                if (!migrated) {
                    int prev = bsp.contains(PREF_VOICE_DICTATION_MODE)
                            ? clampVoiceDictationMode(bsp.getInt(PREF_VOICE_DICTATION_MODE, VOICE_MODE_ADVANCED))
                            : VOICE_MODE_ADVANCED;
                    resolved = (prev == VOICE_MODE_RAMBLER) ? VOICE_MODE_ADVANCED : prev;
                    bsp.edit()
                            .putBoolean(PREF_VOICE_STREAMING_MIGRATED_132, true)
                            .putInt(PREF_VOICE_DICTATION_MODE, resolved)
                            .apply();
                } else if (bsp.contains(PREF_VOICE_DICTATION_MODE)) {
                    resolved = clampVoiceDictationMode(bsp.getInt(PREF_VOICE_DICTATION_MODE, VOICE_MODE_ADVANCED));
                }
            }
        }
        sCachedVoiceMode = Integer.valueOf(resolved);
        return resolved;
    }

    public static void setVoiceDictationMode(Context ctx, int mode) {
        int clamped = clampVoiceDictationMode(mode);
        sCachedVoiceMode = Integer.valueOf(clamped);
        if (ctx != null) {
            SharedPreferences bsp = BramsPrefs.get(ctx);
            if (bsp != null) {
                bsp.edit()
                        .putBoolean(PREF_VOICE_STREAMING_MIGRATED_132, true)
                        .putInt(PREF_VOICE_DICTATION_MODE, clamped)
                        .apply();
            }
            SharedPreferences liqSp = Prefs.get(ctx);
            if (liqSp != null) {
                liqSp.edit().putBoolean(Prefs.RAMBLER, clamped == VOICE_MODE_RAMBLER).apply();
            }
        }
        boolean rambler = (clamped == VOICE_MODE_RAMBLER);
        boolean adv = (clamped != VOICE_MODE_STANDARD);
        GBramsEnginePrefs.putBool(ctx, GBramsEnginePrefs.KEY_ENABLE_JETSON, rambler);
        GBramsEnginePrefs.putBool(ctx, "pref_key_enable_jetson_in_toolbar", rambler);
        GBramsEnginePrefs.putBool(ctx, GBramsEnginePrefs.KEY_ENHANCED_VOICE_TYPING, adv);
        VoiceRuntimeBridge bridge = sVoiceBridge;
        if (bridge != null) {
            bridge.writePatchesVoiceConfig(ctx, adv, rambler ? "rambler" : "advanced");
            if (rambler) {
                bridge.ensureAiVoiceCommandsEnabled(ctx);
            }
            bridge.updateOfficialRamblerSelection(rambler);
        }
        if (ctx != null) {
            GBramsEnginePrefs.requestResetInputView();
        }
    }

    public static void syncVoiceRuntimeOnStartup(Context ctx) {
        int mode = getVoiceDictationMode(ctx);
        setVoiceDictationMode(ctx, mode);
    }

    public static boolean isVoiceBluetoothMicEnabled(Context ctx) {
        Boolean cached = sCachedVoiceBtMic;
        if (cached != null) return cached.booleanValue();
        boolean val = GBramsEnginePrefs.getBool(ctx, GBramsEnginePrefs.KEY_USE_BLUETOOTH_MIC, false);
        VoiceRuntimeBridge bridge = sVoiceBridge;
        if (!val && bridge != null && bridge.readBluetoothMicOverride(ctx)) {
            val = true;
        }
        sCachedVoiceBtMic = Boolean.valueOf(val);
        return val;
    }

    public static void setVoiceBluetoothMicEnabled(Context ctx, boolean enabled) {
        sCachedVoiceBtMic = Boolean.valueOf(enabled);
        GBramsEnginePrefs.putBool(ctx, GBramsEnginePrefs.KEY_USE_BLUETOOTH_MIC, enabled);
        VoiceRuntimeBridge bridge = sVoiceBridge;
        if (bridge != null) {
            bridge.writeBluetoothMicOverride(ctx, enabled);
        }
        if (ctx != null) {
            SharedPreferences liqSp = Prefs.get(ctx);
            if (liqSp != null) {
                liqSp.edit().putBoolean(Prefs.BT_MIC, !enabled).apply();
            }
        }
    }

    public static boolean isVoiceBeepDisabled(Context ctx) {
        Boolean cached = sCachedVoiceBeepDisabled;
        if (cached != null) return cached.booleanValue();
        VoiceRuntimeBridge bridge = sVoiceBridge;
        boolean val = bridge != null && bridge.readDisableVoiceBeep(ctx);
        sCachedVoiceBeepDisabled = Boolean.valueOf(val);
        return val;
    }

    public static void setVoiceBeepDisabled(Context ctx, boolean disabled) {
        sCachedVoiceBeepDisabled = Boolean.valueOf(disabled);
        VoiceRuntimeBridge bridge = sVoiceBridge;
        if (bridge != null) {
            bridge.writeDisableVoiceBeep(ctx, disabled);
        }
    }

    public static void populateVoicePage(final BramsSettingsActivity act, final LinearLayout host) {
        final AppleHigUi.HigPalette p = act.hig;
        final Context ctx = act;

        syncVoiceRuntimeOnStartup(ctx);

        AppleHigUi.addSectionHeader(p, host, "Chế độ nhập giọng nói & AI Rambler");
        LinearLayout modeCard = AppleHigUi.createInsetCard(p);

        AppleHigUi.addSwitchRow(
                p, modeCard, AppleHigUi.IOS_RED, AppleHigUi.ICON_MIC,
                "Bật nhập liệu bằng giọng nói",
                null,
                GBramsEnginePrefs.getBool(ctx, GBramsEnginePrefs.KEY_VOICE_INPUT, true),
                new AppleHigUi.ToggleListener() {
                    @Override
                    public void onToggle(boolean checked) {
                        GBramsEnginePrefs.putBool(ctx, GBramsEnginePrefs.KEY_VOICE_INPUT, checked);
                        GBramsEnginePrefs.requestResetInputView();
                    }
                });

        AppleHigUi.addInsetSeparator(p, modeCard, true);
        final TextView[] micPermBadgeRef = new TextView[1];
        micPermBadgeRef[0] = AppleHigUi.addNavigationRow(
                p, modeCard,
                hasRecordAudioPermission(ctx) ? AppleHigUi.IOS_GREEN : AppleHigUi.IOS_ORANGE,
                AppleHigUi.ICON_MIC,
                "Quyền truy cập Micro",
                "Cần thiết để thu âm cho cả 3 chế độ Tiêu chuẩn · Nâng cao · AI Rambler",
                hasRecordAudioPermission(ctx) ? "Đã cấp" : "Chạm để cấp",
                new Runnable() {
                    @Override
                    public void run() {
                        if (hasRecordAudioPermission(ctx)) {
                            if (micPermBadgeRef[0] != null) micPermBadgeRef[0].setText("Đã cấp");
                            Toast.makeText(ctx, "Quyền Micro đã được cấp sẵn sàng", Toast.LENGTH_SHORT).show();
                            return;
                        }
                        if (Build.VERSION.SDK_INT >= 23) {
                            try {
                                act.requestPermissions(new String[]{android.Manifest.permission.RECORD_AUDIO}, 7101);
                                return;
                            } catch (Throwable ignore) {}
                        }
                        try {
                            android.content.Intent it = new android.content.Intent(
                                    android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    android.net.Uri.fromParts("package", ctx.getPackageName(), null));
                            act.startActivity(it);
                        } catch (Throwable ignore) {}
                    }
                });

        AppleHigUi.addInsetSeparator(p, modeCard, true);
        LinearLayout modeBox = new LinearLayout(ctx);
        modeBox.setOrientation(LinearLayout.VERTICAL);
        modeBox.setPadding(p.px(16f), p.px(12f), p.px(14f), p.px(12f));
        modeBox.addView(AppleHigUi.label(ctx, "Chế độ nhận diện giọng nói", 15f, p.label, 1));
        int initMode = getVoiceDictationMode(ctx);
        final TextView modeDesc = AppleHigUi.label(
                ctx, describeVoiceDictationMode(initMode), 12.5f, p.secondaryLabel, 0);
        modeDesc.setPadding(0, p.px(3f), 0, p.px(9f));
        modeBox.addView(modeDesc);
        LinearLayout modeSeg = AppleHigUi.createSegmentedControl(
                p,
                VOICE_MODE_LABELS_VI,
                initMode,
                new AppleHigUi.SegmentListener() {
                    @Override
                    public void onSelect(int index) {
                        setVoiceDictationMode(ctx, index);
                        modeDesc.setText(describeVoiceDictationMode(index));
                    }
                });
        modeBox.addView(modeSeg, new LinearLayout.LayoutParams(AppleHigUi.MATCH, AppleHigUi.WRAP));
        modeCard.addView(modeBox, new LinearLayout.LayoutParams(AppleHigUi.MATCH, AppleHigUi.WRAP));
        AppleHigUi.mountInsetCard(p, host, modeCard);

        AppleHigUi.addSectionHeader(p, host, "Nhận diện thông minh & Thiết bị thu");
        LinearLayout card = AppleHigUi.createInsetCard(p);

        AppleHigUi.addSwitchRow(
                p, card, AppleHigUi.IOS_BLUE, AppleHigUi.ICON_SPARKLE,
                "Xử lý nhận diện nhanh trên thiết bị",
                "Giảm độ trễ khi đọc Tiếng Việt và ngoại ngữ",
                GBramsEnginePrefs.getBool(ctx, GBramsEnginePrefs.KEY_ONDEVICE_VOICE, true),
                new AppleHigUi.ToggleListener() {
                    @Override
                    public void onToggle(boolean checked) {
                        GBramsEnginePrefs.putBool(ctx, GBramsEnginePrefs.KEY_ONDEVICE_VOICE, checked);
                    }
                });

        AppleHigUi.addSwitchRow(
                p, card, AppleHigUi.IOS_GREEN, AppleHigUi.ICON_FONT,
                "Tự động điền dấu câu khi đọc",
                "Tự thêm dấu chấm, dấu phẩy theo nhịp nghỉ giọng nói",
                GBramsEnginePrefs.getBool(ctx, GBramsEnginePrefs.KEY_VOICE_AUTO_PUNCT, true),
                new AppleHigUi.ToggleListener() {
                    @Override
                    public void onToggle(boolean checked) {
                        GBramsEnginePrefs.putBool(ctx, GBramsEnginePrefs.KEY_VOICE_AUTO_PUNCT, checked);
                    }
                });

        AppleHigUi.addSwitchRow(
                p, card, AppleHigUi.IOS_TEAL, AppleHigUi.ICON_GLOBE,
                "Tự chuyển ngôn ngữ khi nói",
                "Tự nhận diện song ngữ Việt – Anh mà không cần đổi bàn phím thủ công",
                GBramsEnginePrefs.getBool(ctx, GBramsEnginePrefs.KEY_VOICE_AUTO_LANG_SWITCH, true),
                new AppleHigUi.ToggleListener() {
                    @Override
                    public void onToggle(boolean checked) {
                        GBramsEnginePrefs.putBool(ctx, GBramsEnginePrefs.KEY_VOICE_AUTO_LANG_SWITCH, checked);
                    }
                });

        AppleHigUi.addSwitchRow(
                p, card, AppleHigUi.IOS_ORANGE, AppleHigUi.ICON_MAGIC,
                "Nhập giọng nói liền mạch",
                "Tự động kích hoạt thu âm ngay khi bàn phím hiện lên",
                GBramsEnginePrefs.getBool(ctx, GBramsEnginePrefs.KEY_VOICE_DIRECT_DICTATION, false),
                new AppleHigUi.ToggleListener() {
                    @Override
                    public void onToggle(boolean checked) {
                        GBramsEnginePrefs.putBool(ctx, GBramsEnginePrefs.KEY_VOICE_DIRECT_DICTATION, checked);
                    }
                });

        AppleHigUi.addSwitchRow(
                p, card, AppleHigUi.IOS_PURPLE, AppleHigUi.ICON_SPEAKER,
                "Tắt tiếng bíp khi bấm Micro",
                "Im lặng khi bắt đầu và kết thúc thu âm giọng nói",
                isVoiceBeepDisabled(ctx),
                new AppleHigUi.ToggleListener() {
                    @Override
                    public void onToggle(boolean checked) {
                        setVoiceBeepDisabled(ctx, checked);
                    }
                });

        AppleHigUi.addSwitchRow(
                p, card, AppleHigUi.IOS_INDIGO, AppleHigUi.ICON_SPEAKER,
                "Thu âm qua Micro Bluetooth",
                "Cho phép dùng micro tai nghe không dây khi đang kết nối",
                isVoiceBluetoothMicEnabled(ctx),
                new AppleHigUi.ToggleListener() {
                    @Override
                    public void onToggle(boolean checked) {
                        setVoiceBluetoothMicEnabled(ctx, checked);
                    }
                });

        AppleHigUi.mountInsetCard(p, host, card);

        GBramsRamblerUi.populate(act, host);
    }

    // =========================================================================
    // 5. EMOJI, NHÃN DÁN & GIF
    // =========================================================================

    public static void populateEmojiPage(final BramsSettingsActivity act, final LinearLayout host) {
        final AppleHigUi.HigPalette p = act.hig;
        final Context ctx = act;

        AppleHigUi.addSectionHeader(p, host, "Biểu tượng cảm xúc & Nhãn dán");
        LinearLayout card = AppleHigUi.createInsetCard(p);

        AppleHigUi.addSwitchRow(
                p, card, AppleHigUi.IOS_YELLOW, AppleHigUi.ICON_SMILE,
                "Thanh chọn nhanh Emoji",
                "Hiện hàng biểu tượng cảm xúc truy cập nhanh phía trên bàn phím",
                GBramsEnginePrefs.getBool(ctx, GBramsEnginePrefs.KEY_FAST_ACCESS_BAR, false),
                new AppleHigUi.ToggleListener() {
                    @Override
                    public void onToggle(boolean checked) {
                        GBramsEnginePrefs.putBool(ctx, GBramsEnginePrefs.KEY_FAST_ACCESS_BAR, checked);
                    }
                });

        AppleHigUi.addSwitchRow(
                p, card, AppleHigUi.IOS_ORANGE, AppleHigUi.ICON_SPARKLE,
                "Nút Emoji trên thanh công cụ",
                "Giữ lối tắt mở nhanh bảng Emoji, GIF & Nhãn dán trên thanh gợi ý",
                GBramsEnginePrefs.getBool(ctx, GBramsEnginePrefs.KEY_TOOLBAR_EMOJI_BTN, true),
                new AppleHigUi.ToggleListener() {
                    @Override
                    public void onToggle(boolean checked) {
                        GBramsEnginePrefs.putBool(ctx, GBramsEnginePrefs.KEY_TOOLBAR_EMOJI_BTN, checked);
                    }
                });

        AppleHigUi.addSwitchRow(
                p, card, AppleHigUi.IOS_PINK, AppleHigUi.ICON_MAGIC,
                "Gợi ý Emoji khi đang gõ từ",
                "Đề xuất biểu tượng cảm xúc phù hợp với từ vừa nhập",
                GBramsEnginePrefs.getBool(ctx, GBramsEnginePrefs.KEY_EMOJI_SUGGESTION, true),
                new AppleHigUi.ToggleListener() {
                    @Override
                    public void onToggle(boolean checked) {
                        GBramsEnginePrefs.putBool(ctx, GBramsEnginePrefs.KEY_EMOJI_SUGGESTION, checked);
                    }
                });

        AppleHigUi.addSwitchRow(
                p, card, AppleHigUi.IOS_PURPLE, AppleHigUi.ICON_PALETTE,
                "Gợi ý Nhãn dán khi đang gõ",
                "Hiển thị nhãn dán biểu cảm liên quan trên thanh gợi ý",
                GBramsEnginePrefs.getBool(ctx, GBramsEnginePrefs.KEY_STICKER_PREDICTION, false),
                new AppleHigUi.ToggleListener() {
                    @Override
                    public void onToggle(boolean checked) {
                        GBramsEnginePrefs.putBool(ctx, GBramsEnginePrefs.KEY_STICKER_PREDICTION, checked);
                    }
                });

        AppleHigUi.addSwitchRow(
                p, card, AppleHigUi.IOS_TEAL, AppleHigUi.ICON_KEYBOARD,
                "Emoji gần đây trong bảng ký hiệu (?123)",
                "Hiện các Emoji vừa dùng ở hàng phụ của trang ký hiệu",
                GBramsEnginePrefs.getBool(ctx, GBramsEnginePrefs.KEY_RECENT_EMOJI_SYMBOL, true),
                new AppleHigUi.ToggleListener() {
                    @Override
                    public void onToggle(boolean checked) {
                        GBramsEnginePrefs.putBool(ctx, GBramsEnginePrefs.KEY_RECENT_EMOJI_SYMBOL, checked);
                    }
                });

        AppleHigUi.addSwitchRow(
                p, card, AppleHigUi.IOS_INDIGO, AppleHigUi.ICON_SPARKLE,
                "Ghép biểu tượng cảm xúc",
                "Hiện hàng nhãn dán ghép từ 2 Emoji ở đầu bảng Emoji, trong các ứng dụng nhận ảnh từ bàn phím",
                GBramsEnginePrefs.getBool(ctx, GBramsEnginePrefs.KEY_EMOJI_KITCHEN, false),
                new AppleHigUi.ToggleListener() {
                    @Override
                    public void onToggle(boolean checked) {
                        GBramsEnginePrefs.putBool(ctx, GBramsEnginePrefs.KEY_EMOJI_KITCHEN, checked);
                    }
                });

        AppleHigUi.mountInsetCard(p, host, card);
    }

    // =========================================================================
    // 6. DỊCH TRỰC TIẾP & TÌM KIẾM WEB
    // =========================================================================

    public static void populateTranslatePage(final BramsSettingsActivity act, final LinearLayout host) {
        final AppleHigUi.HigPalette p = act.hig;
        final Context ctx = act;
        final SharedPreferences patchSp = openDevicePrefs(ctx, PREF_FILE_PATCHES);

        AppleHigUi.addSectionHeader(p, host, "Dịch thuật & Tra cứu trực tiếp");
        LinearLayout card = AppleHigUi.createInsetCard(p);

        AppleHigUi.addSwitchRow(
                p, card, AppleHigUi.IOS_BLUE, AppleHigUi.ICON_TRANSLATE,
                "Tự đề xuất Dịch khi sao chép ngoại ngữ",
                "Tự nhận diện văn bản ngoại ngữ vừa sao chép và hiện nút Dịch / Chèn nhanh trên thanh gợi ý",
                GBramsSuggestionBar.isClipboardAutoTranslateEnabled(ctx),
                new AppleHigUi.ToggleListener() {
                    @Override
                    public void onToggle(boolean checked) {
                        GBramsSuggestionBar.setClipboardAutoTranslateEnabled(ctx, checked);
                    }
                });

        AppleHigUi.addSwitchRow(
                p, card, AppleHigUi.IOS_TEAL, AppleHigUi.ICON_GLOBE,
                "Cửa sổ Tìm kiếm Web nổi",
                "Cho phép mở khung tìm kiếm trực tiếp ngay trong bàn phím",
                readSyncedBool(ctx, PREF_FILE_PATCHES, "pref_floating_web_search_enabled", true),
                new AppleHigUi.ToggleListener() {
                    @Override
                    public void onToggle(boolean checked) {
                        putSyncedBool(ctx, PREF_FILE_PATCHES, "pref_floating_web_search_enabled", checked);
                    }
                });

        AppleHigUi.addNavigationRow(
                p, card, AppleHigUi.IOS_INDIGO, AppleHigUi.ICON_KEYBOARD,
                "Mở khung Gõ thử để dùng Dịch trực tiếp",
                "Chạm biểu tượng Dịch trên thanh công cụ bàn phím để dịch hai chiều ngay khi gõ",
                "Gõ thử",
                new Runnable() {
                    @Override
                    public void run() {
                        act.closeSubPage();
                        act.openTestDrawerForPreview();
                    }
                });

        AppleHigUi.mountInsetCard(p, host, card);
    }

    // =========================================================================
    // 7. THANH CÔNG CỤ & TIỆN ÍCH MỞ RỘNG (Replaces GboardPatchesSettingsActivity)
    // =========================================================================

    public static void populateToolbarToolsPage(final BramsSettingsActivity act, final LinearLayout host) {
        final AppleHigUi.HigPalette p = act.hig;
        final Context ctx = act;
        final SharedPreferences liqSp = Prefs.get(ctx);

        AppleHigUi.addSectionHeader(p, host, "Số lượng công cụ trên thanh công cụ");
        LinearLayout apCard = AppleHigUi.createInsetCard(p);
        final LinearLayout apCountBox = new LinearLayout(ctx);
        apCountBox.setOrientation(LinearLayout.VERTICAL);

        AppleHigUi.addSwitchRow(
                p, apCard, AppleHigUi.IOS_TEAL, AppleHigUi.ICON_SLIDERS,
                "Tuỳ chỉnh số lượng công cụ",
                "Tăng hoặc giảm số biểu tượng lối tắt hiển thị trên thanh công cụ",
                isAccessPointCountEnabled(ctx),
                new AppleHigUi.ToggleListener() {
                    @Override
                    public void onToggle(boolean checked) {
                        setAccessPointCountEnabled(ctx, checked);
                        apCountBox.setVisibility(checked ? View.VISIBLE : View.GONE);
                    }
                });

        AppleHigUi.addInsetSeparator(p, apCountBox, true);
        LinearLayout apSegWrap = new LinearLayout(ctx);
        apSegWrap.setOrientation(LinearLayout.VERTICAL);
        apSegWrap.setPadding(p.px(16f), p.px(10f), p.px(14f), p.px(12f));
        TextView apSegTitle = AppleHigUi.label(ctx, "Số công cụ hiển thị cùng lúc", 14.5f, p.label, 0);
        apSegTitle.setPadding(0, 0, 0, p.px(8f));
        apSegWrap.addView(apSegTitle);
        LinearLayout apSeg = AppleHigUi.createSegmentedControl(
                p,
                ACCESS_POINT_COUNT_LABELS,
                getAccessPointCountValue(ctx) - MIN_ACCESS_POINT_COUNT,
                new AppleHigUi.SegmentListener() {
                    @Override
                    public void onSelect(int index) {
                        setAccessPointCountValue(ctx, MIN_ACCESS_POINT_COUNT + index);
                    }
                });
        apSegWrap.addView(apSeg, new LinearLayout.LayoutParams(AppleHigUi.MATCH, AppleHigUi.WRAP));
        apCountBox.addView(apSegWrap, new LinearLayout.LayoutParams(AppleHigUi.MATCH, AppleHigUi.WRAP));
        apCountBox.setVisibility(isAccessPointCountEnabled(ctx) ? View.VISIBLE : View.GONE);
        apCard.addView(apCountBox, new LinearLayout.LayoutParams(AppleHigUi.MATCH, AppleHigUi.WRAP));
        AppleHigUi.mountInsetCard(p, host, apCard);

        AppleHigUi.addSectionHeader(p, host, "Giao diện Thanh gợi ý");
        LinearLayout barCard = AppleHigUi.createInsetCard(p);

        AppleHigUi.addSwitchRow(
                p, barCard, AppleHigUi.IOS_BLUE, AppleHigUi.ICON_SPARKLE,
                "Chip gợi ý bo tròn",
                "Hiển thị các ô từ gợi ý dạng viên thuốc bo tròn hiện đại",
                readSyncedBool(ctx, PREF_FILE_PATCHES, "pref_toolbar_round_chips_enabled", false),
                new AppleHigUi.ToggleListener() {
                    @Override
                    public void onToggle(boolean checked) {
                        putSyncedBool(ctx, PREF_FILE_PATCHES, "pref_toolbar_round_chips_enabled", checked);
                    }
                });

        AppleHigUi.addSwitchRow(
                p, barCard, AppleHigUi.IOS_CYAN, AppleHigUi.ICON_WAVE,
                "Chuyển động mượt khi đổi gợi ý",
                "Làm mượt chuyển tiếp chữ trên thanh gợi ý khi đang gõ nhanh",
                readSyncedBool(ctx, PREF_FILE_PATCHES, "pref_toolbar_round_chips_smooth_suggestions", true),
                new AppleHigUi.ToggleListener() {
                    @Override
                    public void onToggle(boolean checked) {
                        putSyncedBool(ctx, PREF_FILE_PATCHES, "pref_toolbar_round_chips_smooth_suggestions", checked);
                    }
                });

        AppleHigUi.addSwitchRow(
                p, barCard, AppleHigUi.IOS_GRAY, AppleHigUi.ICON_SLIDERS,
                "Ẩn vạch ngăn giữa các từ gợi ý",
                "Tạo thanh gợi ý liền mạch tối giản",
                isHideSuggestionDividersEnabled(ctx),
                new AppleHigUi.ToggleListener() {
                    @Override
                    public void onToggle(boolean checked) {
                        setHideSuggestionDividersEnabled(ctx, checked);
                    }
                });

        AppleHigUi.mountInsetCard(p, host, barCard);

        AppleHigUi.addSectionHeader(p, host, "Tiện ích thao tác nhanh");
        LinearLayout extCard = AppleHigUi.createInsetCard(p);

        AppleHigUi.addSwitchRow(
                p, extCard, AppleHigUi.IOS_PURPLE, AppleHigUi.ICON_PUZZLE,
                "Chèn nhanh & Máy tính trên thanh gợi ý",
                "Tự tính phép toán đồng bộ giao diện (VD: 125*8=) và chèn nhanh ngày giờ",
                isSuggestionCalculatorEnabled(ctx),
                new AppleHigUi.ToggleListener() {
                    @Override
                    public void onToggle(boolean checked) {
                        setSuggestionCalculatorEnabled(ctx, checked);
                    }
                });

        AppleHigUi.addSwitchRow(
                p, extCard, AppleHigUi.IOS_ORANGE, AppleHigUi.ICON_HAND_TAP,
                "Thao tác nhấn giữ nhanh trên bàn phím",
                "Hỗ trợ thao tác chọn văn bản, sao chép và dán nhanh",
                readSyncedBool(ctx, PREF_FILE_PATCHES, "pref_long_press_quick_actions_enabled", true),
                new AppleHigUi.ToggleListener() {
                    @Override
                    public void onToggle(boolean checked) {
                        putSyncedBool(ctx, PREF_FILE_PATCHES, "pref_long_press_quick_actions_enabled", checked);
                    }
                });

        AppleHigUi.addSwitchRow(
                p, extCard, AppleHigUi.IOS_GREEN, AppleHigUi.ICON_KEYBOARD,
                "Phím Enter gửi tin nhắn trong WhatsApp",
                "Đổi phím xuống dòng thành nút Gửi trực tiếp trong khung chat",
                readSyncedBool(ctx, PREF_FILE_PATCHES, "pref_long_press_quick_actions_whatsapp_enter_key", false),
                new AppleHigUi.ToggleListener() {
                    @Override
                    public void onToggle(boolean checked) {
                        putSyncedBool(ctx, PREF_FILE_PATCHES, "pref_long_press_quick_actions_whatsapp_enter_key", checked);
                    }
                });

        AppleHigUi.addSwitchRow(
                p, extCard, AppleHigUi.IOS_TEAL, AppleHigUi.ICON_SPRING,
                "Vuốt xuống bàn phím để ẩn nhanh",
                "Vuốt nhẹ xuống trên bàn phím hoặc thanh gợi ý để thu gọn (mọi chế độ giao diện)",
                readSyncedBool(ctx, PREF_FILE_PATCHES, "pref_swipe_down_dismiss_keyboard_enabled", false)
                        || (liqSp != null && liqSp.getBoolean(Prefs.SWIPE_DISMISS, false)),
                new AppleHigUi.ToggleListener() {
                    @Override
                    public void onToggle(boolean checked) {
                        putSyncedBool(ctx, PREF_FILE_PATCHES, "pref_swipe_down_dismiss_keyboard_enabled", checked);
                        if (liqSp != null) {
                            liqSp.edit().putBoolean(Prefs.SWIPE_DISMISS, checked).apply();
                        }
                    }
                });

        AppleHigUi.mountInsetCard(p, host, extCard);
    }

    // =========================================================================
    // 8. CHẾ ĐỘ MỘT TAY, BÀN PHÍM TÁCH & VẬT LÝ
    // =========================================================================

    public static void populateAdvancedLayoutPage(final BramsSettingsActivity act, final LinearLayout host) {
        final AppleHigUi.HigPalette p = act.hig;
        final Context ctx = act;

        AppleHigUi.addSectionHeader(p, host, "Chế độ gõ một tay");
        LinearLayout ohCard = AppleHigUi.createInsetCard(p);
        LinearLayout ohBox = new LinearLayout(ctx);
        ohBox.setOrientation(LinearLayout.VERTICAL);
        ohBox.setPadding(p.px(16f), p.px(12f), p.px(14f), p.px(12f));
        ohBox.addView(AppleHigUi.label(ctx, "Thu gọn bàn phím về một bên", 15f, p.label, 1));
        TextView ohSub = AppleHigUi.label(
                ctx, "Giúp ngón cái vươn tới mọi phím dễ dàng trên màn hình lớn", 12.5f, p.secondaryLabel, 0);
        ohSub.setPadding(0, p.px(2f), 0, p.px(8f));
        ohBox.addView(ohSub);

        int curOh = Math.max(0, Math.min(2, GBramsEnginePrefs.getStringInt(ctx, GBramsEnginePrefs.KEY_ONE_HANDED_MODE, 0)));
        LinearLayout ohSeg = AppleHigUi.createSegmentedControl(
                p, ONE_HANDED_LABELS_VI, curOh,
                new AppleHigUi.SegmentListener() {
                    @Override
                    public void onSelect(int index) {
                        GBramsEnginePrefs.putStringInt(ctx, GBramsEnginePrefs.KEY_ONE_HANDED_MODE, index);
                        GBramsEnginePrefs.putStringInt(ctx, GBramsEnginePrefs.KEY_ONE_HANDED_FOLDABLE, index);
                    }
                });
        ohBox.addView(ohSeg, new LinearLayout.LayoutParams(AppleHigUi.MATCH, AppleHigUi.WRAP));
        ohCard.addView(ohBox, new LinearLayout.LayoutParams(AppleHigUi.MATCH, AppleHigUi.WRAP));
        AppleHigUi.mountInsetCard(p, host, ohCard);

        AppleHigUi.addSectionHeader(p, host, "Màn hình gập, Chia đôi & Bàn phím vật lý");
        LinearLayout splitCard = AppleHigUi.createInsetCard(p);

        AppleHigUi.addSwitchRow(
                p, splitCard, AppleHigUi.IOS_TEAL, AppleHigUi.ICON_KEYBOARD,
                "Nhân đôi phím giữa khi tách bàn phím",
                "Giữ phím G/V ở cả hai nửa trái và phải trên màn hình gập / xoay ngang",
                GBramsEnginePrefs.getBool(ctx, GBramsEnginePrefs.KEY_SPLIT_DUP_KEYS, false),
                new AppleHigUi.ToggleListener() {
                    @Override
                    public void onToggle(boolean checked) {
                        GBramsEnginePrefs.putBool(ctx, GBramsEnginePrefs.KEY_SPLIT_DUP_KEYS, checked);
                    }
                });

        AppleHigUi.addSwitchRow(
                p, splitCard, AppleHigUi.IOS_BLUE, AppleHigUi.ICON_SLIDERS,
                "Bàn phím nổi khi chia đôi màn hình",
                "Tự chuyển sang bàn phím nổi gọn nhẹ trong chế độ đa cửa sổ",
                GBramsEnginePrefs.getBool(ctx, GBramsEnginePrefs.KEY_FLOAT_MULTI_WINDOW, false),
                new AppleHigUi.ToggleListener() {
                    @Override
                    public void onToggle(boolean checked) {
                        GBramsEnginePrefs.putBool(ctx, GBramsEnginePrefs.KEY_FLOAT_MULTI_WINDOW, checked);
                    }
                });

        AppleHigUi.addSwitchRow(
                p, splitCard, AppleHigUi.IOS_INDIGO, AppleHigUi.ICON_MAGIC,
                "Gợi ý sửa lỗi cho bàn phím vật lý",
                "Hiện thanh gợi ý nhỏ khi kết nối bàn phím cứng Bluetooth / USB",
                GBramsEnginePrefs.getBool(ctx, GBramsEnginePrefs.KEY_PK_SUGGESTIONS, true),
                new AppleHigUi.ToggleListener() {
                    @Override
                    public void onToggle(boolean checked) {
                        GBramsEnginePrefs.putBool(ctx, GBramsEnginePrefs.KEY_PK_SUGGESTIONS, checked);
                    }
                });

        AppleHigUi.mountInsetCard(p, host, splitCard);
    }

    // =========================================================================
    // 9. QUYỀN RIÊNG TƯ & AN TOÀN DỮ LIỆU
    // =========================================================================

    public static void populatePrivacyPage(final BramsSettingsActivity act, final LinearLayout host) {
        final AppleHigUi.HigPalette p = act.hig;
        final Context ctx = act;
        final SharedPreferences incogSp = openDevicePrefs(ctx, PREF_FILE_INCOGNITO);

        AppleHigUi.addSectionHeader(p, host, "Bảo vệ dữ liệu cá nhân");
        LinearLayout infoCard = AppleHigUi.createInsetCard(p);
        TextView desc = AppleHigUi.label(
                ctx,
                "GBrams xử lý gõ phím, sửa lỗi chính tả và học thói quen 100% ngoại tuyến ngay trên thiết bị. Toàn bộ dịch vụ thu thập nhật ký ngầm và đồng bộ đám mây đã được vô hiệu hoá hoàn toàn. Trong các ô mật khẩu hoặc chế độ Ẩn danh, bàn phím tự động ngừng ghi nhớ từ vựng.",
                13.5f, p.label, 0);
        desc.setLineSpacing(p.px(3f), 1.0f);
        desc.setPadding(p.px(16f), p.px(14f), p.px(16f), p.px(14f));
        infoCard.addView(desc);
        AppleHigUi.mountInsetCard(p, host, infoCard);

        AppleHigUi.addSectionHeader(p, host, "Chế độ Ẩn danh");
        LinearLayout ctrlCard = AppleHigUi.createInsetCard(p);

        AppleHigUi.addSwitchRow(
                p, ctrlCard, AppleHigUi.IOS_INDIGO, AppleHigUi.ICON_LOCK,
                "Nút Ẩn danh thủ công trên thanh công cụ",
                "Cho phép bật nhanh chế độ không lưu lịch sử gõ bất kỳ lúc nào",
                readSyncedBool(ctx, PREF_FILE_INCOGNITO, "pref_manual_incognito_feature_enabled", false),
                new AppleHigUi.ToggleListener() {
                    @Override
                    public void onToggle(boolean checked) {
                        putSyncedBool(ctx, PREF_FILE_INCOGNITO, "pref_manual_incognito_feature_enabled", checked);
                    }
                });

        AppleHigUi.mountInsetCard(p, host, ctrlCard);
        AppleHigUi.addSectionFooter(
                p, host,
                "Bật/tắt học thói quen, xem thống kê và xoá dữ liệu đã học tại Bàn phím › Gõ thông minh & Sửa lỗi › Dữ liệu thói quen đã học.");
    }
}
