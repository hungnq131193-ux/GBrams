package com.bramsgboard.mod;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.SystemClock;
import android.text.InputType;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import com.bramsgboard.smart.SmartNativeBridge;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Pattern;

/**
 * GBrams 1.1.2 Smart Auto-Correction, Contextual Suggestion & Habit Learning Engine.
 *
 * Provides:
 *   - Spatial key-proximity + prefix/trie language model suggestions for Vietnamese Telex & Latin QWERTY
 *   - 3-level smart auto-correction (Off / Modest 0.185 / Flexible 0.067) with bilingual foreign-word preservation
 *   - Multi-word N-gram & unigram personal habit learning (format 402 forgetting-curve history dictionary)
 *   - Instant 1-Backspace revert that restores the user's exact typed text and immediately learns the word
 */
public final class GBramsSmartEngine {
    public static final int LANG_VI = 0;
    public static final int LANG_EN = 1;

    public static final int METHOD_TELEX = 0;
    public static final int METHOD_SIMPLE_TELEX = 5;
    public static final int METHOD_VNI = 1;

    public static final int[] VI_METHOD_IDS = new int[]{
        METHOD_TELEX, METHOD_SIMPLE_TELEX, METHOD_VNI
    };
    public static final String[] VI_METHOD_LABELS_VI = new String[]{
        "Telex", "Telex đơn giản", "VNI"
    };
    public static final String JA_LAYOUT_QWERTY = "japanese_qwerty";
    public static final String JA_LAYOUT_12KEYS = "japanese_12keys_toggleflick";
    public static final String JA_LAYOUT_GODAN = "godan";
    public static final String JA_LAYOUT_50KEYS = "50keys";
    public static final String JA_LAYOUT_HANDWRITING = "handwriting";
    public static final String[] JA_LAYOUT_IDS = new String[]{
        JA_LAYOUT_QWERTY, JA_LAYOUT_12KEYS, JA_LAYOUT_GODAN, JA_LAYOUT_50KEYS, JA_LAYOUT_HANDWRITING
    };
    public static final String[] JA_LAYOUT_LABELS_VI = new String[]{
        "QWERTY", "12 phím", "Godan", "50 âm", "Viết tay"
    };
    public static final String KO_LAYOUT_2BULSIK = "korean_two_bulsik";
    public static final String KO_LAYOUT_SINGLE_VOWEL = "korean_single_vowel";
    public static final String KO_LAYOUT_10KEY = "korean_10key";
    public static final String[] KO_LAYOUT_IDS = new String[]{
        KO_LAYOUT_2BULSIK, KO_LAYOUT_SINGLE_VOWEL, KO_LAYOUT_10KEY
    };
    public static final String[] KO_LAYOUT_LABELS_VI = new String[]{
        "2-Bulsik", "Đơn âm (단모음)", "10 phím"
    };
    public static final String[] TYPING_LANG_LABELS_VI = new String[]{
        "Tiếng Việt", "Tiếng Anh (QWERTY)"
    };

    public static final String[] CATALOG_LANG_TAGS = new String[]{
        "vi-VN", "en-US", "zh-CN", "zh-TW", "ja-JP", "ko-KR",
        "fr-FR", "de-DE", "es-ES", "ru-RU", "th-TH", "id-ID",
        "pt-BR", "it-IT", "ar", "hi-IN",
        "ms-MY", "fil-PH", "km-KH", "lo-LA", "my-MM", "nl-NL",
        "pl-PL", "tr-TR", "uk-UA", "cs-CZ", "sv-SE", "da-DK",
        "fi-FI", "nb-NO", "el-GR", "he-IL", "fa-IR", "bn-BD",
        "ta-IN", "te-IN", "ur-PK", "ro-RO", "hu-HU", "bg-BG",
        "sr-RS", "hr-HR", "sk-SK", "ca-ES"
    };
    public static final String[] CATALOG_LANG_NAMES_VI = new String[]{
        "Tiếng Việt", "Tiếng Anh", "Tiếng Trung (Giản thể)", "Tiếng Trung (Phồn thể)",
        "Tiếng Nhật", "Tiếng Hàn", "Tiếng Pháp", "Tiếng Đức",
        "Tiếng Tây Ban Nha", "Tiếng Nga", "Tiếng Thái", "Tiếng Indonesia",
        "Tiếng Bồ Đào Nha", "Tiếng Ý", "Tiếng Ả Rập", "Tiếng Hindi",
        "Tiếng Mã Lai", "Tiếng Philippines", "Tiếng Khmer", "Tiếng Lào", "Tiếng Miến Điện", "Tiếng Hà Lan",
        "Tiếng Ba Lan", "Tiếng Thổ Nhĩ Kỳ", "Tiếng Ukraina", "Tiếng Séc", "Tiếng Thuỵ Điển", "Tiếng Đan Mạch",
        "Tiếng Phần Lan", "Tiếng Na Uy", "Tiếng Hy Lạp", "Tiếng Do Thái", "Tiếng Ba Tư", "Tiếng Bengal",
        "Tiếng Tamil", "Tiếng Telugu", "Tiếng Urdu", "Tiếng Romania", "Tiếng Hungary", "Tiếng Bulgaria",
        "Tiếng Serbia", "Tiếng Croatia", "Tiếng Slovak", "Tiếng Catalan"
    };
    public static final String[] CATALOG_LANG_SUBTITLES_VI = new String[]{
        "Telex · Telex đơn giản · VNI", "QWERTY quốc tế", "Pinyin (简体中文)", "Chú âm / Bính âm (繁體中文)",
        "QWERTY (Romaji) · 12 phím Kana · Godan (日本語)", "2-Bulsik · Đơn âm (단모음) · 10 phím (한국어)", "AZERTY / QWERTY (Français)", "QWERTZ (Deutsch)",
        "QWERTY (Español)", "ЙЦУКЕН (Русский)", "Kedmanee (ไทย)", "QWERTY (Bahasa Indonesia)",
        "QWERTY (Português)", "QWERTY (Italiano)", "العربية", "हिन्दी",
        "QWERTY (Bahasa Melayu)", "QWERTY (Filipino)", "ភាសាខ្មែរ", "ພາສາລາວ", "မြန်မာဘာသာ", "QWERTY (Nederlands)",
        "QWERTY (Polski)", "QWERTY (Türkçe)", "ЙЦУКЕН (Українська)", "QWERTZ (Čeština)", "QWERTY (Svenska)", "QWERTY (Dansk)",
        "QWERTY (Suomi)", "QWERTY (Norsk)", "Ελληνικά", "עברית", "فارسی", "বাংলা",
        "தமிழ்", "తెలుగు", "اردو", "QWERTY (Română)", "QWERTZ (Magyar)", "Български",
        "Српски", "QWERTZ (Hrvatski)", "QWERTZ (Slovenčina)", "QWERTY (Català)"
    };

    public static final int MODE_OFF = 0;
    public static final int MODE_MODEST = 1;
    public static final int MODE_AGGRESSIVE = 2;

    public static final String[] MODE_LABELS_VI = new String[]{
        "Tắt", "Vừa phải", "Linh hoạt"
    };

    public static final String PREF_ENABLED_LANGS = "brams_enabled_langs_v1";
    public static final String PREF_ACTIVE_LANG_TAG = "brams_active_lang_tag";
    public static final String PREF_ACTIVE_TYPING_LANG = "brams_active_typing_lang";
    public static final String PREF_VI_INPUT_METHOD = "brams_vi_input_method";
    public static final String PREF_JA_KEYBOARD_LAYOUT = "brams_ja_keyboard_layout";
    public static final String PREF_KO_KEYBOARD_LAYOUT = "brams_ko_keyboard_layout";
    public static final String PREF_VI_MARK_ANYWHERE = "brams_vi_mark_anywhere";
    public static final String PREF_VI_MODERN_STYLE = "brams_vi_modern_style";
    public static final String PREF_VI_AUTO_RECOVER = "brams_vi_auto_recover";
    public static final String PREF_VI_ENHANCED_TELEX = "brams_vi_enhanced_telex";
    public static final String PREF_VI_QUICK_PREFIX = "brams_vi_quick_prefix";
    public static final String PREF_VI_QUICK_SUFFIX = "brams_vi_quick_suffix";

    public static final String PREF_SMART_AUTOCORRECT_MODE = "brams_smart_autocorrect_mode_v2";
    public static final String PREF_SMART_SPELL_CHECK = "brams_smart_spell_check";
    public static final String PREF_SMART_HABIT_LEARNING = "brams_smart_habit_learning";
    public static final String PREF_WRONG_SPECIAL_COUNT = "brams_wrong_special_corr_count";
    public static final String PREF_NORMAL_SENTENCE_COUNT = "brams_normal_sentence_count";
    public static final String PREF_NON_ACCENT_SENTENCE_COUNT = "brams_non_accent_sentence_count";
    public static final String PREF_LEARNED_IDENTITIES = "brams_smart_learned_identities";

    private static final int MAX_WORD_LEN = 48;
    private static final int MAX_RESULTS = 18;
    private static final int MAX_PREV_WORDS = 7;
    private static final int OUT_CP_LEN = MAX_RESULTS * MAX_WORD_LEN;
    private static final int GRID_W = 32;
    private static final int GRID_H = 16;
    private static final int MAX_PROX_CHARS = 16;

    private static final int DICT_SOURCE_MAIN = 0;
    private static final int DICT_SOURCE_HISTORY = 2;
    private static final int DICT_SOURCE_ADDITIONAL = 3;

    private static final int UNIGRAM_BOOST_REVERT_OR_EMAIL = 250;
    private static final int UNIGRAM_NORMAL_PROB = 160;
    private static final int IME_FLAG_NO_PERSONALIZED_LEARNING = 0x01000000;
    private static final float AUTO_LANG_WEIGHT = -1.0f;
    private static final int ID_BODY_HOLDER = 0x7f0b05c8;
    private static final int MAX_PROXIMITY_KEYS = 60;

    private static final int[] EMPTY_INT = new int[0];
    private static final int[] SUGGEST_OPTIONS = new int[]{0, 0, 1, 0};
    private static final Pattern EMAIL_PATTERN = Pattern.compile(
            "^[A-Za-z0-9._%+\\-]+@[A-Za-z0-9.\\-]+\\.[A-Za-z]{2,}$");

    public interface NativeBackend {
        boolean ensureLoaded(
                int[] flatBlacklist, int[] blLengths, int blCount, String userBlacklistPath,
                int[] flatWhitelist, int[] wlLengths, int wlCount);
        void configureVietEngine(
                int methodId, boolean markAnywhere, boolean modernStyle,
                boolean spellCheckOn, boolean autoRecover, boolean enhancedTelex,
                boolean quickPrefix, boolean quickSuffix);
        void vietReset();
        int vietProcess(int codePoint);
        void vietPass(int codePoint);
        int vietBackspace();
        String vietGetProcessedString();
        boolean vietDidRestoreKeyStrokes();
        long openViMainDict(String packPath);
        long openSubDict(String packPath, long offset, long length);
        long openUpdatableDict(String filePath, long length);
        long createMemoryHistoryDict(String dictName, String localeStr, long nowEpochSec);
        int getFormatVersion(long dictPtr);
        boolean isCorrupted(long dictPtr);
        boolean needsGc(long dictPtr, boolean mindsBlock);
        boolean flushDict(long dictPtr, String filePath, boolean withGc);
        void closeDict(long dictPtr);
        long openSession(String localeStr, long dictPtr, long dictSize);
        void closeSession(long sessionPtr);
        long createProximity(
                String localeStr, int kbW, int kbH, int gridW, int gridH, int commonW, int commonH,
                int[] gridChars, int keyCount, int[] keyX, int[] keyY, int[] keyW, int[] keyH, int[] keyCodes);
        void releaseProximity(long proxPtr);
        int correctKeyTouch(long proxPtr, int x, int y, int codePoint, int[] rawCodes, int rawLen, long mainDictPtr);
        int getProbability(long dictPtr, int[] wordCodes);
        float calcNormalizedScore(int[] before, int[] after, int score);
        void querySuggestions(
                long dictPtr, long mainDictPtr, long proxPtr, long sessionPtr,
                int[] xCoords, int[] yCoords, int[] times, int[] pointerIds,
                int[] inputCodes, int inputSize, int[] suggestOptions,
                int[][] prevWords, boolean[] isBos,
                int[] outCount, int[] outCodePoints, int[] outScores, int[] outSpaceIdx,
                int[] outTypes, int[] outAutoCommitConf, int[] outWordsInPrefix,
                int[] outLmVsSpatial, float[] inOutLangWeight,
                boolean useProximity, int dictSourceType, boolean boostExact,
                int[] outFromType, boolean[] outIsApron, long deadlineMs);
        boolean addUnigram(long historyPtr, int[] wordCodes, int probability, int timestampSec);
        default boolean removeUnigram(long historyPtr, int[] wordCodes) { return false; }
        int nextHistoryWord(long dictPtr, int token, int[] outCodePoints, boolean[] outIsBos);
        void getWordProperty(
                long dictPtr, int[] wordCodes, boolean isBos,
                int[] outCodePoints, boolean[] outFlags, int[] outProbAndHist,
                ArrayList<int[]> outBigramTargets, ArrayList<int[]> outBigramAttrs,
                ArrayList<int[]> outShortcutTargets, ArrayList<Integer> outShortcutProbs);
        boolean addNgrams(long historyPtr, long sessionPtr, long[] mainDictPtrs, int[][] wordSeqCodes, int maxNgram, int timestampSec);
        long createAutoCorr(
                long sessionPtr, int[] xCoords, int[] yCoords, int[] times, int[] pointerIds,
                int[] rawCodes, int rawLen, int[] composedCodes,
                int thresholdMode, int viMethodId, int enhancedTelex, int modernStyle,
                int viSpellCheck, int quickPrefix, int quickSuffix,
                int[] suggestOptions, int[][] prevWords, int[] outCodes, float[] inOutLangWeight);
        boolean startAppendableCorr(long autoCorrPtr, long mainDictPtr, long proxPtr);
        void appendCorrInput(long autoCorrPtr, long proxPtr, long mainDictPtr, int x, int y, int rawCode);
        boolean wordExistsInAnyDict(
                long autoCorrPtr, long mainPtr, long addEnPtr, long histPtr,
                long baseCharViPtr, int[] composedCodes, int composedLen);
        boolean getAppendableCorrResult(
                long mainPtr, long autoCorrPtr, int[] composedCodes, int composedLen,
                int[] bsHistory, boolean hasBsHistory,
                int[] outCodes, int[] outScores, float[] inOutLangWeight,
                int[] outCount, int[] outSpecialFlags, boolean disableSpecial);
        void destroyAutoCorr(long autoCorrPtr);
        void addUserBlackWord(int[] codes, int len);
        void flushUserBlacklist(String userBlacklistPath);
        void reinitBlacklist(int[] flatBlacklist, int[] blLengths, int blCount, String userBlacklistPath);
    }

    private static final NativeBackend PROD_BACKEND = new NativeBackend() {
        @Override
        public boolean ensureLoaded(int[] fb, int[] bl, int bc, String ubp, int[] fw, int[] wl, int wc) {
            return SmartNativeBridge.ensureLoaded(fb, bl, bc, ubp, fw, wl, wc);
        }
        @Override
        public void configureVietEngine(int m, boolean ma, boolean ms, boolean sc, boolean ar, boolean et, boolean qp, boolean qs) {
            SmartNativeBridge.configureVietEngine(m, ma, ms, sc, ar, et, qp, qs);
        }
        @Override public void vietReset() { SmartNativeBridge.vietReset(); }
        @Override public int vietProcess(int cp) { return SmartNativeBridge.vietProcess(cp); }
        @Override public void vietPass(int cp) { SmartNativeBridge.vietPass(cp); }
        @Override public int vietBackspace() { return SmartNativeBridge.vietBackspace(); }
        @Override public String vietGetProcessedString() { return SmartNativeBridge.vietGetProcessedString(); }
        @Override public boolean vietDidRestoreKeyStrokes() { return SmartNativeBridge.vietDidRestoreKeyStrokes(); }
        @Override public long openViMainDict(String packPath) { return SmartNativeBridge.openViMainDict(packPath); }
        @Override public long openSubDict(String p, long off, long len) { return SmartNativeBridge.openSubDict(p, off, len); }
        @Override public long openUpdatableDict(String p, long len) { return SmartNativeBridge.openUpdatableDict(p, len); }
        @Override public long createMemoryHistoryDict(String n, String l, long ts) { return SmartNativeBridge.createMemoryHistoryDict(n, l, ts); }
        @Override public int getFormatVersion(long ptr) { return SmartNativeBridge.getFormatVersion(ptr); }
        @Override public boolean isCorrupted(long ptr) { return SmartNativeBridge.isCorrupted(ptr); }
        @Override public boolean needsGc(long ptr, boolean m) { return SmartNativeBridge.needsGc(ptr, m); }
        @Override public boolean flushDict(long ptr, String p, boolean gc) { return SmartNativeBridge.flushDict(ptr, p, gc); }
        @Override public void closeDict(long ptr) { SmartNativeBridge.closeDict(ptr); }
        @Override public long openSession(String l, long ptr, long sz) { return SmartNativeBridge.openSession(l, ptr, sz); }
        @Override public void closeSession(long s) { SmartNativeBridge.closeSession(s); }
        @Override
        public long createProximity(String l, int kw, int kh, int gw, int gh, int cw, int ch, int[] gc, int kc, int[] kx, int[] ky, int[] kws, int[] khs, int[] kcs) {
            return SmartNativeBridge.createProximity(l, kw, kh, gw, gh, cw, ch, gc, kc, kx, ky, kws, khs, kcs);
        }
        @Override public void releaseProximity(long p) { SmartNativeBridge.releaseProximity(p); }
        @Override public int correctKeyTouch(long p, int x, int y, int cp, int[] rc, int rl, long mp) { return SmartNativeBridge.correctKeyTouch(p, x, y, cp, rc, rl, mp); }
        @Override public int getProbability(long ptr, int[] wc) { return SmartNativeBridge.getProbability(ptr, wc); }
        @Override public float calcNormalizedScore(int[] b, int[] a, int sc) { return SmartNativeBridge.calcNormalizedScore(b, a, sc); }
        @Override
        public void querySuggestions(long dp, long mp, long pp, long sp, int[] xc, int[] yc, int[] tm, int[] pid, int[] ic, int isz, int[] so, int[][] pw, boolean[] bos, int[] oc, int[] ocp, int[] osc, int[] osi, int[] ot, int[] oac, int[] owp, int[] olm, float[] lw, boolean up, int dst, boolean be, int[] oft, boolean[] oia, long dl) {
            SmartNativeBridge.querySuggestions(dp, mp, pp, sp, xc, yc, tm, pid, ic, isz, so, pw, bos, oc, ocp, osc, osi, ot, oac, owp, olm, lw, up, dst, be, oft, oia, dl);
        }
        @Override public boolean addUnigram(long hp, int[] wc, int pr, int ts) { return SmartNativeBridge.addUnigram(hp, wc, pr, ts); }
        @Override public boolean removeUnigram(long hp, int[] wc) { return SmartNativeBridge.removeUnigram(hp, wc); }
        @Override public int nextHistoryWord(long dp, int tok, int[] ocp, boolean[] obos) {
            return SmartNativeBridge.nextHistoryWord(dp, tok, ocp, obos);
        }
        @Override
        public void getWordProperty(
                long dp, int[] wc, boolean bos, int[] ocp, boolean[] ofl, int[] oph,
                ArrayList<int[]> obt, ArrayList<int[]> oba, ArrayList<int[]> ost, ArrayList<Integer> osp) {
            SmartNativeBridge.getWordProperty(dp, wc, bos, ocp, ofl, oph, obt, oba, ost, osp);
        }
        @Override public boolean addNgrams(long hp, long sp, long[] mp, int[][] ws, int mn, int ts) { return SmartNativeBridge.addNgrams(hp, sp, mp, ws, mn, ts); }
        @Override
        public long createAutoCorr(long sp, int[] xc, int[] yc, int[] tm, int[] pid, int[] rc, int rl, int[] cc, int mode, int vm, int et, int ms, int vsc, int qp, int qs, int[] so, int[][] pw, int[] oc, float[] lw) {
            return SmartNativeBridge.createAutoCorr(sp, xc, yc, tm, pid, rc, rl, cc, mode, vm, et, ms, vsc, qp, qs, so, pw, oc, lw);
        }
        @Override public boolean startAppendableCorr(long acp, long mp, long pp) { return SmartNativeBridge.startAppendableCorr(acp, mp, pp); }
        @Override public void appendCorrInput(long acp, long pp, long mp, int x, int y, int rc) { SmartNativeBridge.appendCorrInput(acp, pp, mp, x, y, rc); }
        @Override public boolean wordExistsInAnyDict(long acp, long mp, long ep, long hp, long bcp, int[] cc, int cl) {
            return SmartNativeBridge.wordExistsInAnyDict(acp, mp, ep, hp, bcp, cc, cl);
        }
        @Override
        public boolean getAppendableCorrResult(long mp, long acp, int[] cc, int cl, int[] bsh, boolean hbsh, int[] oc, int[] osc, float[] lw, int[] ocnt, int[] osf, boolean ds) {
            return SmartNativeBridge.getAppendableCorrResult(mp, acp, cc, cl, bsh, hbsh, oc, osc, lw, ocnt, osf, ds);
        }
        @Override public void destroyAutoCorr(long acp) { SmartNativeBridge.destroyAutoCorr(acp); }
        @Override public void addUserBlackWord(int[] c, int l) { SmartNativeBridge.addUserBlackWord(c, l); }
        @Override public void flushUserBlacklist(String p) { SmartNativeBridge.flushUserBlacklist(p); }
        @Override public void reinitBlacklist(int[] fb, int[] bl, int bc, String p) { SmartNativeBridge.reinitBlacklist(fb, bl, bc, p); }
    };

    public static final class KeyProcessResult {
        public static final KeyProcessResult SPLIT_SPACE = new KeyProcessResult(true, "", "", 0, 0);
        public final boolean splitWordWithSpaceFirst;
        public final String composedText;
        public final String rawText;
        public final int replaceBeforeChars;
        public final int replaceAfterChars;

        public KeyProcessResult(boolean splitWordWithSpaceFirst, String composedText, String rawText) {
            this(splitWordWithSpaceFirst, composedText, rawText, 0, 0);
        }

        public KeyProcessResult(
                boolean splitWordWithSpaceFirst,
                String composedText,
                String rawText,
                int replaceBeforeChars,
                int replaceAfterChars) {
            this.splitWordWithSpaceFirst = splitWordWithSpaceFirst;
            this.composedText = composedText != null ? composedText : "";
            this.rawText = rawText != null ? rawText : "";
            this.replaceBeforeChars = Math.max(0, replaceBeforeChars);
            this.replaceAfterChars = Math.max(0, replaceAfterChars);
        }
    }

    public static final class PrevContext {
        public final String committedBefore;
        public final int[][] prevWords;
        public final boolean[] isBos;

        PrevContext(String committedBefore, int[][] prevWords, boolean[] isBos) {
            this.committedBefore = committedBefore;
            this.prevWords = prevWords;
            this.isBos = isBos;
        }
    }

    public static final class CandidateItem {
        public final String displayText;
        public final String commitText;
        public final int replaceBeforeChars;
        public final int score;
        public final boolean isPrimaryHighlight;

        public CandidateItem(String displayText, String commitText, int replaceBeforeChars, int score, boolean isPrimaryHighlight) {
            this.displayText = displayText;
            this.commitText = commitText;
            this.replaceBeforeChars = replaceBeforeChars;
            this.score = score;
            this.isPrimaryHighlight = isPrimaryHighlight;
        }
    }

    public static final class CommitDecision {
        public final String committedWord;
        public final int replaceBeforeChars;
        public final boolean wasAutoCorrected;

        public CommitDecision(String committedWord, int replaceBeforeChars, boolean wasAutoCorrected) {
            this.committedWord = committedWord;
            this.replaceBeforeChars = replaceBeforeChars;
            this.wasAutoCorrected = wasAutoCorrected;
        }
    }

    public static final class RevertAction {
        public final int deleteBeforeChars;
        public final String restoreText;
        /**
         * true = two-step mode, first Backspace after an auto-correction: only the separator typed after the
         * corrected word (space / ", " / ". " ...) is removed and the correction is KEPT; a second Backspace
         * right after that restores the originally typed text.
         */
        public final boolean separatorOnly;

        public RevertAction(int deleteBeforeChars, String restoreText) {
            this(deleteBeforeChars, restoreText, false);
        }

        public RevertAction(int deleteBeforeChars, String restoreText, boolean separatorOnly) {
            this.deleteBeforeChars = deleteBeforeChars;
            this.restoreText = restoreText;
            this.separatorOnly = separatorOnly;
        }
    }

    /** Off (default) = two-step Backspace; on = old behaviour (1st Backspace restores the typo). */
    public static final String PREF_BKSP_INSTANT_REVERT = "brams_bksp_instant_revert";

    public static boolean isInstantBackspaceRevert(Context ctx) {
        if (ctx == null) return false;
        try {
            SharedPreferences sp = BramsPrefs.get(ctx);
            return sp != null && sp.getBoolean(PREF_BKSP_INSTANT_REVERT, false);
        } catch (Throwable ignore) {
            return false;
        }
    }

    public static void setInstantBackspaceRevert(Context ctx, boolean instant) {
        if (ctx == null) return;
        SharedPreferences sp = BramsPrefs.get(ctx);
        if (sp != null) {
            sp.edit().putBoolean(PREF_BKSP_INSTANT_REVERT, instant).apply();
        }
    }

    /**
     * Pure: true when this Backspace should only strip the separator that followed an auto-corrected word
     * (keeping the correction) instead of restoring the original typed text.
     */
    public static boolean shouldStripSeparatorFirstPure(String separator, boolean instantRevert, boolean separatorAlreadyStripped) {
        if (instantRevert || separatorAlreadyStripped) return false;
        return separator != null && !separator.isEmpty();
    }

    public static final String HABIT_CAT_VI_WORDS = "vi_words";
    public static final String HABIT_CAT_EN_WORDS = "en_words";
    public static final String HABIT_CAT_ALL_WORDS = "all_words";
    public static final String HABIT_CAT_ACCENTED_WORDS = "accented_words";
    public static final String HABIT_CAT_UNACCENTED_WORDS = "unaccented_words";
    public static final String HABIT_CAT_FREQUENT_WORDS = "frequent_words";
    public static final String HABIT_CAT_CONTEXT_PHRASES = "context_phrases";
    public static final String HABIT_CAT_SENTENCE_STARTERS = "sentence_starters";
    public static final String HABIT_CAT_STRONG_CONTEXTS = "strong_contexts";
    public static final String HABIT_CAT_USER_CORRECTIONS = "user_corrections";
    public static final String HABIT_CAT_EMAILS = "emails";
    public static final String HABIT_CAT_SENTENCES = "sentences";
    private static final String PREF_USER_SELF_CORRECTIONS = "smart_user_self_corrections_v1";

    public static final class LearnedDetailItem {
        public final String primaryText;
        public final String secondaryMeta;
        public final int lang;
        public final String rawKey;
        public final int score;
        public final int count;
        public final int lastUsedSec;
        public final boolean deletable;

        public LearnedDetailItem(
                String primaryText,
                String secondaryMeta,
                int lang,
                String rawKey,
                int score,
                int count,
                int lastUsedSec,
                boolean deletable) {
            this.primaryText = primaryText;
            this.secondaryMeta = secondaryMeta;
            this.lang = lang;
            this.rawKey = rawKey;
            this.score = score;
            this.count = count;
            this.lastUsedSec = lastUsedSec;
            this.deletable = deletable;
        }
    }

    private static final class UserSelfCorrEntry {
        final String typoLower;
        String targetWord;
        int lang;
        int count;
        int lastUsedSec;

        UserSelfCorrEntry(String typoLower, String targetWord, int lang, int count, int lastUsedSec) {
            this.typoLower = typoLower;
            this.targetWord = targetWord;
            this.lang = lang;
            this.count = count;
            this.lastUsedSec = lastUsedSec;
        }
    }

    public static final class HabitStats {
        public final int viWordCount;
        public final int enWordCount;
        public final int accentedWordCount;
        public final int frequentWordCount;
        public final int contextPhraseCount;
        public final int sentenceStarterCount;
        public final int strongContextCount;
        public final int emailCount;
        public final int analyzedSentenceCount;
        public final int userCorrectionCount;
        public final List<String> topWords;
        public final List<String> topPhrases;

        public HabitStats(
                int viWordCount,
                int enWordCount,
                int accentedWordCount,
                int frequentWordCount,
                int contextPhraseCount,
                int sentenceStarterCount,
                int strongContextCount,
                int emailCount,
                int analyzedSentenceCount) {
            this(viWordCount, enWordCount, accentedWordCount, frequentWordCount,
                    contextPhraseCount, sentenceStarterCount, strongContextCount,
                    emailCount, analyzedSentenceCount, 0);
        }

        public HabitStats(
                int viWordCount,
                int enWordCount,
                int accentedWordCount,
                int frequentWordCount,
                int contextPhraseCount,
                int sentenceStarterCount,
                int strongContextCount,
                int emailCount,
                int analyzedSentenceCount,
                int userCorrectionCount) {
            this.viWordCount = viWordCount;
            this.enWordCount = enWordCount;
            this.accentedWordCount = accentedWordCount;
            this.frequentWordCount = frequentWordCount;
            this.contextPhraseCount = contextPhraseCount;
            this.sentenceStarterCount = sentenceStarterCount;
            this.strongContextCount = strongContextCount;
            this.emailCount = emailCount;
            this.analyzedSentenceCount = analyzedSentenceCount;
            this.userCorrectionCount = userCorrectionCount;
            this.topWords = Collections.<String>emptyList();
            this.topPhrases = Collections.<String>emptyList();
        }

        public int totalWords() {
            return viWordCount + enWordCount;
        }

        public int totalItems() {
            return viWordCount + enWordCount + contextPhraseCount + emailCount;
        }
    }

    private static final class PendingRevert {
        final int lang;
        final String originalInput;
        final String restoreFullText;
        final String committedWord;
        final String separator;
        final boolean wasSpecial;
        final boolean wasShortcut;
        final boolean separatorStripped;

        PendingRevert(int lang, String originalInput, String restoreFullText, String committedWord, String separator, boolean wasSpecial) {
            this(lang, originalInput, restoreFullText, committedWord, separator, wasSpecial, false);
        }

        PendingRevert(int lang, String originalInput, String restoreFullText, String committedWord, String separator, boolean wasSpecial, boolean wasShortcut) {
            this(lang, originalInput, restoreFullText, committedWord, separator, wasSpecial, wasShortcut, false);
        }

        PendingRevert(int lang, String originalInput, String restoreFullText, String committedWord, String separator,
                boolean wasSpecial, boolean wasShortcut, boolean separatorStripped) {
            this.separatorStripped = separatorStripped;
            this.lang = lang;
            this.originalInput = originalInput;
            this.restoreFullText = restoreFullText;
            this.committedWord = committedWord;
            this.separator = separator;
            this.wasSpecial = wasSpecial;
            this.wasShortcut = wasShortcut;
        }
    }

    private static final Object ENGINE_LOCK = new Object();
    private static volatile NativeBackend sBackend = PROD_BACKEND;
    private static volatile Context sAppCtx;
    private static volatile boolean sReady;
    private static volatile boolean sInitRunning;

    // Cached preferences
    private static volatile List<String> sCachedEnabledLangs;
    private static volatile String sCachedActiveLangTag;
    private static volatile Integer sCachedTypingLang;
    private static volatile String sLastSubtypeLangFamily;
    private static volatile Integer sCachedViMethod;
    private static volatile String sCachedJaLayout;
    private static volatile String sCachedKoLayout;
    private static volatile Boolean sCachedMarkAnywhere;
    private static volatile Boolean sCachedModernStyle;
    private static volatile Boolean sCachedAutoRecover;
    private static volatile Boolean sCachedEnhancedTelex;
    private static volatile Boolean sCachedQuickPrefix;
    private static volatile Boolean sCachedQuickSuffix;
    private static volatile Integer sCachedMode;
    private static volatile Boolean sCachedSpellCheck;
    private static volatile Boolean sCachedHabitLearning;
    private static volatile int sWrongSpecialCount;
    private static volatile int sNormalSentenceCount;
    private static volatile int sNonAccentSentenceCount;

    // Native handles (guarded by ENGINE_LOCK)
    private static long sViMainPtr;
    private static long sViSessionPtr;
    private static long sViAutoCorrSessionPtr;
    private static long sViSugCorrSessionPtr;
    private static long sBaseCharViPtr;
    private static long sEnMainPtr;
    private static long sEnSessionPtr;
    private static long sEnAutoCorrSessionPtr;
    private static long sEnSugCorrSessionPtr;
    private static long sViHistoryPtr;
    private static long sViHistSessionPtr;
    private static long sEnHistoryPtr;
    private static long sEnHistSessionPtr;
    private static String sViHistPath;
    private static String sEnHistPath;
    private static String sUserBlacklistPath;
    private static volatile boolean sHistoryDirty;

    // Proximity cache (guarded by ENGINE_LOCK) — sDefaultProxPtr is a full 27-key QWERTY+Space map
    private static long sDefaultProxPtr;
    private static long sProxPtr;
    private static int sProxW;
    private static int sProxH;
    private static int sProxSig;
    private static final int[] sDefaultKeyCenterX = new int[128];
    private static final int[] sDefaultKeyCenterY = new int[128];
    private static final int[] sLiveKeyCenterX = new int[128];
    private static final int[] sLiveKeyCenterY = new int[128];
    private static int sLiveCenterĐX;
    private static int sLiveCenterĐY;

    // Active word composing, touch & appendable auto-correction state (guarded by ENGINE_LOCK)
    private static int sComposingLang = LANG_VI;
    private static final StringBuilder sComposedBuf = new StringBuilder(64);
    private static final StringBuilder sRawBuf = new StringBuilder(64);
    private static final StringBuilder sOrigRawBuf = new StringBuilder(64);
    private static boolean sHadKeyCorrection;
    private static boolean sActiveAbbrevComposed;
    private static int sTelexEscapeLockPos = -1;
    private static long sActiveAutoCorrPtr;
    private static boolean sAppendableStarted;
    private static int sTouchLen;
    private static final int[] sTouchX = new int[MAX_WORD_LEN];
    private static final int[] sTouchY = new int[MAX_WORD_LEN];
    private static final int[] sTouchTimes = new int[MAX_WORD_LEN];
    private static final int[] sPointerIds = new int[MAX_WORD_LEN];
    private static final int[] sRawCodes = new int[MAX_WORD_LEN];
    private static int sBsLen;
    private static final int[] sBsHistory = new int[MAX_WORD_LEN * 2];
    private static boolean sHasBsHistory;

    private static final class PendingRecompose {
        final String word;
        final int beforeLen;
        final int afterLen;
        final String committedBeforeWord;
        final boolean hasSpaceAfterWord;

        PendingRecompose(String word, int beforeLen, int afterLen, String committedBeforeWord, boolean hasSpaceAfterWord) {
            this.word = word;
            this.beforeLen = beforeLen;
            this.afterLen = afterLen;
            this.committedBeforeWord = committedBeforeWord != null ? committedBeforeWord : "";
            this.hasSpaceAfterWord = hasSpaceAfterWord;
        }
    }

    // Habit learner buffer & pending backspace revert / tap re-compose (guarded by ENGINE_LOCK)
    private static final StringBuilder sSentenceBuf = new StringBuilder(128);
    private static final ArrayList<String> sClauseTokens = new ArrayList<String>(16);
    private static final LinkedHashMap<String, Integer> sOovSightings = new LinkedHashMap<String, Integer>(32);
    /** Set by commitResolvedWordLocked when the dictionaries held a plausible correction for the committed token. */
    private static boolean sLastCommitCorrectable = false;
    /** Uncorrectable unknown words must be typed this many times before they enter the personal dictionary. */
    private static final int OOV_LEARN_SIGHTINGS = 3;
    /**
     * Personal-history writes wait this long before they reach the native dictionary, so a word the user deletes
     * or reverts right away is simply dropped instead of being learned and evicted afterwards.
     */
    static final long HISTORY_LEARN_DELAY_MS = 25_000L;
    private static final class PendingHistoryWrite {
        final int lang;
        final String word;
        final int[][] ngram;
        final int unigramProb;
        final int unigramRepeats;
        final int timestampSec;
        final long dueMs;

        PendingHistoryWrite(int lang, String word, int[][] ngram, int unigramProb, int unigramRepeats,
                            int timestampSec, long dueMs) {
            this.lang = lang;
            this.word = word;
            this.ngram = ngram;
            this.unigramProb = unigramProb;
            this.unigramRepeats = unigramRepeats;
            this.timestampSec = timestampSec;
            this.dueMs = dueMs;
        }
    }
    private static final ArrayList<PendingHistoryWrite> sPendingHistoryWrites = new ArrayList<PendingHistoryWrite>(8);
    /**
     * The undo-of-autocorrect boost is written at once (the restored word must stay uncorrected right away); it is
     * remembered until its delay passes so that deleting the restored word as well takes the boost back out.
     */
    private static PendingHistoryWrite sUndoableBoost;
    /**
     * The last committed word tokens, learnable or not, kept across sentence ends: Backspace matches against them
     * to know which word is being corrected (sClauseTokens only holds words that fed the n-gram learner).
     */
    private static final ArrayList<String> sRecentTokens = new ArrayList<String>(4);
    private static final int MAX_RECENT_TOKENS = 4;
    private static final class LearnedIdentityEntry {
        final String keyLower;
        String displayValue;
        String kind;
        int count;
        int lastUsedSec;

        LearnedIdentityEntry(String keyLower, String displayValue, String kind, int count, int lastUsedSec) {
            this.keyLower = keyLower;
            this.displayValue = displayValue;
            this.kind = kind != null ? kind : "email";
            this.count = Math.max(1, count);
            this.lastUsedSec = Math.max(0, lastUsedSec);
        }
    }

    private static final LinkedHashMap<String, UserSelfCorrEntry> sUserSelfCorrections =
            new LinkedHashMap<String, UserSelfCorrEntry>(32);
    private static boolean sUserSelfCorrectionsLoaded;
    private static final LinkedHashMap<String, LearnedIdentityEntry> sLearnedIdentities =
            new LinkedHashMap<String, LearnedIdentityEntry>(32);
    private static boolean sLearnedIdentitiesLoaded;
    private static String sPendingDeletedTypo;
    private static int sPendingDeletedTypoLang = LANG_VI;
    private static long sPendingDeletedTypoAtMs;
    private static int sRealtimeCoveredLen;
    private static int sIdentityScannedLen;
    private static String sLastFlushedEmailStem = "";
    private static String sCarryIdentityContextWord = "";
    private static PendingRevert sPendingRevert;
    private static PendingRecompose sPendingRecompose;
    private static boolean sRecomposedTrailingSpace;

    // Text Shortcuts ("Gõ tắt") cache (guarded by ENGINE_LOCK)
    private static volatile boolean sShortcutsCacheValid;
    private static boolean sShortcutsTestOverride;
    private static boolean sShortcutsEnabled = true;
    private static int sShortcutsMode = 0; // 0=Suggest, 1=Expand on Space, 2=Both
    private static final LinkedHashMap<String, String> sShortcutsExact = new LinkedHashMap<String, String>();
    private static final LinkedHashMap<String, String> sShortcutsLower = new LinkedHashMap<String, String>();
    private static String sSuppressedShortcutToken;

    private GBramsSmartEngine() {}

    // =========================================================================
    // PREFERENCES & THRESHOLD MAPPING
    // =========================================================================

    /**
     * The native engine offers next to nothing at its own careful level, so it always answers at the flexible one and
     * GBramsTypoRepair decides which answers the chosen mode may use.
     */
    private static final int NATIVE_CORRECTION_MODE = MODE_AGGRESSIVE;

    public static float thresholdForMode(int mode) {
        switch (mode) {
            case MODE_OFF:
                return Float.MAX_VALUE;
            case MODE_MODEST:
                return 0.185f;
            case MODE_AGGRESSIVE:
            default:
                return 0.067f;
        }
    }

    public static int getAutoCorrectMode(Context ctx) {
        Integer cached = sCachedMode;
        if (cached != null) return cached.intValue();
        Context effCtx = ctx != null ? ctx : sAppCtx;
        if (effCtx == null) return MODE_AGGRESSIVE;
        SharedPreferences sp = BramsPrefs.get(effCtx);
        if (sp != null) {
            int m = clampMode(sp.getInt(PREF_SMART_AUTOCORRECT_MODE, MODE_AGGRESSIVE));
            if (!sp.contains(PREF_SMART_AUTOCORRECT_MODE)) {
                sp.edit().putInt(PREF_SMART_AUTOCORRECT_MODE, m).apply();
            }
            sCachedMode = Integer.valueOf(m);
            return m;
        }
        return MODE_AGGRESSIVE;
    }

    public static void setAutoCorrectMode(Context ctx, int mode) {
        int clamped = clampMode(mode);
        sCachedMode = Integer.valueOf(clamped);
        synchronized (ENGINE_LOCK) {
            destroyActiveAutoCorrLocked();
        }
        if (ctx != null) {
            SharedPreferences sp = BramsPrefs.get(ctx);
            if (sp != null) {
                sp.edit().putInt(PREF_SMART_AUTOCORRECT_MODE, clamped).apply();
            }
            // Keep stock Gboard Delight5 auto-correction permanently off so only GBramsSmartEngine runs
            GBramsEnginePrefs.putBool(ctx, GBramsEnginePrefs.KEY_AUTO_CORRECTION, false);
            GBramsEnginePrefs.putBool(ctx, "pref_key_pk_auto_correction", false);
        }
    }

    /**
     * Synchronously warms sAppCtx & sCachedMode at 0ms on editor activation and disables stock Delight5
     * auto-correction preferences so typed text never jumps to Delight5 candidates before async init finishes.
     */
    public static void syncOnEditorActivate(Context ctx) {
        if (ctx == null) return;
        Context storageCtx = resolveStorageContext(ctx);
        if (storageCtx != null) {
            sAppCtx = storageCtx;
            getAutoCorrectMode(storageCtx);
        } else {
            getAutoCorrectMode(ctx);
        }
        GBramsEnginePrefs.putBool(ctx, GBramsEnginePrefs.KEY_AUTO_CORRECTION, false);
        GBramsEnginePrefs.putBool(ctx, "pref_key_pk_auto_correction", false);
    }

    /**
     * Pure gate for LatinIme.y(EditorInfo, ypu): blocks Gboard's native Delight5 auto-correction
     * whenever GBramsSmartEngine owns VI/EN typing OR whenever the user has turned Auto-Correct OFF.
     */
    public static boolean isNativeAutoCorrectionBlockedPure(int resolvedSmartLang, int autoCorrectMode) {
        return resolvedSmartLang >= 0 || autoCorrectMode == MODE_OFF;
    }

    /**
     * Pure gate for Gboard's Candidate.isAutoCorrection (owr.g) and defaultCand:
     * When Auto-Correct is MODE_OFF (and the candidate is not an active auto-expanding text shortcut),
     * non-literal suggestions must NEVER be marked as defaultCand / auto-commit highlight.
     */
    public static boolean shouldHighlightDefaultCandidatePure(
            int autoCorrectMode,
            boolean isShortcutAutoExpand,
            int replaceBeforeChars,
            String commitText,
            String composedText) {
        if (isShortcutAutoExpand) {
            return true;
        }
        String comp = composedText != null ? composedText : "";
        boolean isLiteral = (replaceBeforeChars == 0) && comp.equals(commitText != null ? commitText : "");
        if (autoCorrectMode == MODE_OFF) {
            return false;
        }
        return isLiteral;
    }

    public static void invalidateTextShortcutsCache() {
        synchronized (ENGINE_LOCK) {
            if (!sShortcutsTestOverride) {
                sShortcutsCacheValid = false;
            }
            sSuppressedShortcutToken = null;
        }
    }

    public static void setTextShortcutsForTest(boolean enabled, int mode, Map<String, String> entries) {
        synchronized (ENGINE_LOCK) {
            sShortcutsExact.clear();
            sShortcutsLower.clear();
            if (entries != null && !entries.isEmpty()) {
                sShortcutsTestOverride = true;
                sShortcutsCacheValid = true;
                sShortcutsEnabled = enabled;
                sShortcutsMode = mode < 0 ? 0 : (mode > 2 ? 2 : mode);
                for (Map.Entry<String, String> en : entries.entrySet()) {
                    String k = en.getKey();
                    String v = en.getValue();
                    if (k != null && !k.isEmpty() && v != null && !v.isEmpty()) {
                        sShortcutsExact.put(k, v);
                        String lk = k.toLowerCase(Locale.ROOT);
                        if (!sShortcutsLower.containsKey(lk)) {
                            sShortcutsLower.put(lk, v);
                        }
                    }
                }
            } else if (!enabled && mode == 0) {
                sShortcutsTestOverride = false;
                sShortcutsCacheValid = false;
                sShortcutsEnabled = false;
                sShortcutsMode = 0;
            } else {
                sShortcutsTestOverride = true;
                sShortcutsCacheValid = true;
                sShortcutsEnabled = enabled;
                sShortcutsMode = mode < 0 ? 0 : (mode > 2 ? 2 : mode);
            }
            sSuppressedShortcutToken = null;
        }
    }

    private static void ensureShortcutsLoadedLocked(Context ctx) {
        if (sShortcutsTestOverride || sShortcutsCacheValid) {
            return;
        }
        Context effCtx = ctx != null ? ctx : sAppCtx;
        sShortcutsExact.clear();
        sShortcutsLower.clear();
        if (effCtx == null) {
            sShortcutsEnabled = false;
            sShortcutsMode = 0;
            sShortcutsCacheValid = true;
            return;
        }
        sShortcutsEnabled = GBramsToolsUi.isTextShortcutsEnabled(effCtx);
        sShortcutsMode = GBramsToolsUi.getTextShortcutsMode(effCtx);
        List<GBramsToolsUi.ShortcutEntry> list = GBramsToolsUi.loadTextShortcutsEntries(effCtx);
        for (int i = 0, n = list.size(); i < n; i++) {
            GBramsToolsUi.ShortcutEntry item = list.get(i);
            if (item != null && !item.shortcut.isEmpty() && !item.phrase.isEmpty()) {
                sShortcutsExact.put(item.shortcut, item.phrase);
                String lk = item.shortcut.toLowerCase(Locale.ROOT);
                if (!sShortcutsLower.containsKey(lk)) {
                    sShortcutsLower.put(lk, item.phrase);
                }
            }
        }
        sShortcutsCacheValid = true;
    }

    private static boolean isTextShortcutsSuggestActiveLocked(Context ctx) {
        ensureShortcutsLoadedLocked(ctx);
        return sShortcutsEnabled && !sShortcutsExact.isEmpty() && (sShortcutsMode == 0 || sShortcutsMode == 2);
    }

    private static boolean isTextShortcutsAutoExpandActiveLocked(Context ctx) {
        ensureShortcutsLoadedLocked(ctx);
        return sShortcutsEnabled && !sShortcutsExact.isEmpty() && (sShortcutsMode == 1 || sShortcutsMode == 2);
    }

    public static boolean isTextShortcutsSuggestActive(Context ctx) {
        synchronized (ENGINE_LOCK) {
            return isTextShortcutsSuggestActiveLocked(ctx);
        }
    }

    public static boolean isTextShortcutsAutoExpandActive(Context ctx) {
        synchronized (ENGINE_LOCK) {
            return isTextShortcutsAutoExpandActiveLocked(ctx);
        }
    }

    private static final class ShortcutMatch {
        final String phrase;
        final String matchedTrigger;
        final int replaceBeforeChars;

        ShortcutMatch(String phrase, String matchedTrigger, int replaceBeforeChars) {
            this.phrase = phrase;
            this.matchedTrigger = matchedTrigger;
            this.replaceBeforeChars = Math.max(0, replaceBeforeChars);
        }
    }

    private static boolean isLeadingShortcutWrapperPunct(char c) {
        return c == '(' || c == '[' || c == '{' || c == '"' || c == '\''
                || c == '\u201c' || c == '\u2018' || c == '<';
    }

    private static String stripLeadingShortcutWrapperPunct(String s) {
        if (s == null || s.isEmpty()) return "";
        int i = 0;
        int n = s.length();
        while (i < n && isLeadingShortcutWrapperPunct(s.charAt(i))) {
            i++;
        }
        return i == 0 ? s : s.substring(i);
    }

    private static String extractContiguousNonWhitespaceTail(String beforeStr) {
        if (beforeStr == null || beforeStr.isEmpty()) return "";
        int end = beforeStr.length();
        int start = end;
        int minScan = Math.max(0, end - 96);
        while (start > minScan && !Character.isWhitespace(beforeStr.charAt(start - 1))) {
            start--;
        }
        return start < end ? beforeStr.substring(start, end) : "";
    }

    private static boolean containsLetterOrDigit(String s) {
        if (s == null || s.isEmpty()) return false;
        for (int i = 0, n = s.length(); i < n; i++) {
            if (Character.isLetterOrDigit(s.charAt(i))) return true;
        }
        return false;
    }

    private static String matchSingleShortcutKeyLocked(String token) {
        if (token == null || token.isEmpty()) return null;
        String exact = sShortcutsExact.get(token);
        if (exact != null) return exact;
        String lower = sShortcutsLower.get(token.toLowerCase(Locale.ROOT));
        return lower != null ? applyShortcutCasePure(token, lower) : null;
    }

    /**
     * Carries the typed trigger's capitalisation onto a case-insensitive shortcut match:
     * "nc" → "nói chuyện", "Nc" → "Nói chuyện", "NC" → "NÓI CHUYỆN" (2+ letters, all upper).
     * Exact-case keys never reach here, so a user-defined "Nc" entry keeps its own phrase.
     */
    static String applyShortcutCasePure(String token, String phrase) {
        if (token == null || phrase == null || phrase.isEmpty()) return phrase;
        int letters = 0;
        int upper = 0;
        int firstLetter = -1;
        for (int i = 0, n = token.length(); i < n; i++) {
            char c = token.charAt(i);
            if (!Character.isLetter(c)) continue;
            if (firstLetter < 0) firstLetter = i;
            letters++;
            if (Character.isUpperCase(c)) upper++;
        }
        if (letters == 0 || upper == 0) return phrase;
        if (letters >= 2 && upper == letters) return phrase.toUpperCase(Locale.ROOT);
        if (!Character.isUpperCase(token.charAt(firstLetter))) return phrase;
        for (int i = 0, n = phrase.length(); i < n; i++) {
            char c = phrase.charAt(i);
            if (Character.isLetter(c)) {
                if (Character.isUpperCase(c)) return phrase;
                return phrase.substring(0, i) + Character.toUpperCase(c) + phrase.substring(i + 1);
            }
        }
        return phrase;
    }

    /**
     * Resolves 1-char, 2-char, and mixed digit/symbol + letter shortcuts across both committed prefix
     * ("00" in committedBefore + "h" in composed -> "00h" with replaceBeforeChars=2) and active composing
     * ("Oh", "o1" in VNI, "k"), while preventing suffix false-positives ("100k" never triggers "k").
     */
    private static ShortcutMatch resolveTextShortcutWithPrefixLocked(
            Context ctx, String beforeStr, String composed, String raw) {
        ensureShortcutsLoadedLocked(ctx);
        if (!sShortcutsEnabled || sShortcutsExact.isEmpty()) return null;
        String comp = composed != null ? composed : "";
        String rw = raw != null ? raw : "";
        String tailBefore = extractContiguousNonWhitespaceTail(beforeStr);
        String strippedBefore = stripLeadingShortcutWrapperPunct(tailBefore);

        if (!comp.isEmpty()) {
            // 1. Check full contiguous token: committed non-whitespace prefix + active composed/raw (e.g. "00" + "h", "@" + "gm")
            if (!tailBefore.isEmpty()) {
                String fullComp = tailBefore + comp;
                String p = matchSingleShortcutKeyLocked(fullComp);
                if (p != null && !p.equals(fullComp)) {
                    return new ShortcutMatch(p, fullComp, tailBefore.length());
                }
                if (!rw.isEmpty() && !rw.equals(comp)) {
                    String fullRaw = tailBefore + rw;
                    p = matchSingleShortcutKeyLocked(fullRaw);
                    if (p != null && !p.equals(fullComp)) {
                        return new ShortcutMatch(p, fullRaw, tailBefore.length());
                    }
                }
                if (!strippedBefore.isEmpty() && !strippedBefore.equals(tailBefore)) {
                    String stripComp = strippedBefore + comp;
                    p = matchSingleShortcutKeyLocked(stripComp);
                    if (p != null && !p.equals(stripComp)) {
                        return new ShortcutMatch(p, stripComp, strippedBefore.length());
                    }
                    if (!rw.isEmpty() && !rw.equals(comp)) {
                        String stripRaw = strippedBefore + rw;
                        p = matchSingleShortcutKeyLocked(stripRaw);
                        if (p != null && !p.equals(stripComp)) {
                            return new ShortcutMatch(p, stripRaw, strippedBefore.length());
                        }
                    }
                }
                // If preceding contiguous chars contain letters or digits (e.g. "100" before "k"),
                // do NOT match the trailing composing suffix alone!
                if (containsLetterOrDigit(strippedBefore)) {
                    return null;
                }
            }
            // 2. Standalone composing word (or after opening wrapper punct like "(Oh", "\"k")
            String p = matchSingleShortcutKeyLocked(comp);
            if (p != null && !p.equals(comp)) {
                return new ShortcutMatch(p, comp, 0);
            }
            if (!rw.isEmpty() && !rw.equals(comp)) {
                p = matchSingleShortcutKeyLocked(rw);
                if (p != null && !p.equals(comp)) {
                    return new ShortcutMatch(p, rw, 0);
                }
            }
            return null;
        }

        // 3. Non-composing committed token immediately before cursor (e.g. "s1", "0", "00", "00h")
        if (!tailBefore.isEmpty()) {
            String p = matchSingleShortcutKeyLocked(tailBefore);
            if (p != null && !p.equals(tailBefore)) {
                return new ShortcutMatch(p, tailBefore, tailBefore.length());
            }
            if (!strippedBefore.isEmpty() && !strippedBefore.equals(tailBefore)) {
                p = matchSingleShortcutKeyLocked(strippedBefore);
                if (p != null && !p.equals(strippedBefore)) {
                    return new ShortcutMatch(p, strippedBefore, strippedBefore.length());
                }
            }
        }
        return null;
    }

    public static boolean hasCommittedShortcutMatch(Context ctx, CharSequence beforeCursor) {
        if (beforeCursor == null || beforeCursor.length() == 0) return false;
        synchronized (ENGINE_LOCK) {
            if (!isTextShortcutsSuggestActiveLocked(ctx != null ? ctx : sAppCtx)) return false;
            return resolveTextShortcutWithPrefixLocked(
                    ctx != null ? ctx : sAppCtx, beforeCursor.toString(), "", "") != null;
        }
    }

    /** Case-insensitive fallback used by GboardTextShortcutsRuntime when SmartEngine is deferred (e.g. non-Latin/email). */
    public static String lookupTextShortcutFallback(Context ctx, String rawToken) {
        if (rawToken == null || rawToken.isEmpty()) return null;
        synchronized (ENGINE_LOCK) {
            ensureShortcutsLoadedLocked(ctx != null ? ctx : sAppCtx);
            if (!sShortcutsEnabled || sShortcutsExact.isEmpty()) return null;
            String p = matchSingleShortcutKeyLocked(rawToken);
            if (p != null && !p.equals(rawToken)) return p;
            String stripped = stripLeadingShortcutWrapperPunct(rawToken);
            if (!stripped.isEmpty() && !stripped.equals(rawToken)) {
                p = matchSingleShortcutKeyLocked(stripped);
                if (p != null && !p.equals(stripped)) {
                    return rawToken.substring(0, rawToken.length() - stripped.length()) + p;
                }
            }
            return null;
        }
    }

    private static boolean isShortcutExpansionSeparator(String sep) {
        if (sep == null || sep.isEmpty()) return false;
        char c = sep.charAt(0);
        return c == ' ' || c == '.' || c == ',' || c == '\u060C' || c == '?' || c == '!' || c == ';' || c == ':' || c == '\n';
    }

    /**
     * Expands a non-composing shortcut token immediately before cursor on Space/punctuation
     * (e.g. alphanumeric shortcuts like "s1", "0", "00", "@gm" or cursor placed after a shortcut).
     */
    public static CommitDecision tryExpandCommittedShortcutOnSeparator(
            int lang, CharSequence beforeCursor, String separator) {
        if (beforeCursor == null || beforeCursor.length() == 0 || !isShortcutExpansionSeparator(separator)) {
            return null;
        }
        synchronized (ENGINE_LOCK) {
            if (!isTextShortcutsAutoExpandActiveLocked(sAppCtx)) {
                sSuppressedShortcutToken = null;
                return null;
            }
            ShortcutMatch match = resolveTextShortcutWithPrefixLocked(sAppCtx, beforeCursor.toString(), "", "");
            if (match == null || match.replaceBeforeChars <= 0) {
                sSuppressedShortcutToken = null;
                return null;
            }
            if (sSuppressedShortcutToken != null && sSuppressedShortcutToken.equalsIgnoreCase(match.matchedTrigger)) {
                sSuppressedShortcutToken = null;
                return null;
            }
            sSuppressedShortcutToken = null;
            String sep = separator != null ? separator : "";
            sPendingRevert = new PendingRevert(lang, match.matchedTrigger, match.matchedTrigger, match.phrase, sep, false, true);
            resetComposingStateLocked();
            return new CommitDecision(match.phrase, match.replaceBeforeChars, true);
        }
    }

    public static String getAutoCorrectModeLabel(Context ctx) {
        return MODE_LABELS_VI[clampMode(getAutoCorrectMode(ctx))];
    }

    private static int clampMode(int mode) {
        if (mode < MODE_OFF) return MODE_OFF;
        if (mode > MODE_AGGRESSIVE) return MODE_AGGRESSIVE;
        return mode;
    }

    public static boolean isSmartSpellCheckEnabled(Context ctx) {
        Boolean cached = sCachedSpellCheck;
        if (cached != null) return cached.booleanValue();
        if (ctx == null) return true;
        SharedPreferences sp = BramsPrefs.get(ctx);
        boolean v = sp == null || sp.getBoolean(PREF_SMART_SPELL_CHECK, true);
        sCachedSpellCheck = Boolean.valueOf(v);
        return v;
    }

    public static void setSmartSpellCheckEnabled(Context ctx, boolean enabled) {
        sCachedSpellCheck = Boolean.valueOf(enabled);
        if (ctx != null) {
            SharedPreferences sp = BramsPrefs.get(ctx);
            if (sp != null) {
                sp.edit().putBoolean(PREF_SMART_SPELL_CHECK, enabled).apply();
            }
        }
        syncNativeVietOptions();
    }

    // =========================================================================
    // LANGUAGE ROUTING, VIETNAMESE INPUT METHODS & EDITOR FIELD ELIGIBILITY
    // =========================================================================

    public static int getActiveTypingLang(Context ctx) {
        Integer cached = sCachedTypingLang;
        if (cached != null) return cached.intValue();
        if (ctx == null) return LANG_VI;
        SharedPreferences sp = BramsPrefs.get(ctx);
        int lang = (sp != null && sp.getInt(PREF_ACTIVE_TYPING_LANG, LANG_VI) == LANG_EN) ? LANG_EN : LANG_VI;
        sCachedTypingLang = Integer.valueOf(lang);
        return lang;
    }

    public static void setActiveTypingLang(Context ctx, int lang) {
        int norm = (lang == LANG_EN) ? LANG_EN : LANG_VI;
        sCachedTypingLang = Integer.valueOf(norm);
        if (ctx != null) {
            SharedPreferences sp = BramsPrefs.get(ctx);
            if (sp != null) {
                sp.edit().putInt(PREF_ACTIVE_TYPING_LANG, norm).apply();
            }
            BramsThemes.onAppearancePrefsChanged();
        }
        resetComposingState();
    }

    public static int toggleActiveTypingLang(Context ctx) {
        int next = (getActiveTypingLang(ctx) == LANG_VI) ? LANG_EN : LANG_VI;
        setActiveTypingLang(ctx, next);
        return next;
    }

    public static int normalizeViInputMethod(int methodId) {
        if (methodId == METHOD_SIMPLE_TELEX) return METHOD_SIMPLE_TELEX;
        if (methodId == METHOD_VNI) return METHOD_VNI;
        return METHOD_TELEX;
    }

    public static int viMethodIndexForId(int methodId) {
        int norm = normalizeViInputMethod(methodId);
        if (norm == METHOD_SIMPLE_TELEX) return 1;
        if (norm == METHOD_VNI) return 2;
        return 0;
    }

    public static int getViInputMethod(Context ctx) {
        Integer cached = sCachedViMethod;
        if (cached != null) return cached.intValue();
        if (ctx == null) return METHOD_TELEX;
        SharedPreferences sp = BramsPrefs.get(ctx);
        int m = normalizeViInputMethod(sp != null ? sp.getInt(PREF_VI_INPUT_METHOD, METHOD_TELEX) : METHOD_TELEX);
        sCachedViMethod = Integer.valueOf(m);
        return m;
    }

    public static void setViInputMethod(Context ctx, int methodId) {
        int norm = normalizeViInputMethod(methodId);
        sCachedViMethod = Integer.valueOf(norm);
        if (ctx != null) {
            SharedPreferences sp = BramsPrefs.get(ctx);
            if (sp != null) {
                sp.edit().putInt(PREF_VI_INPUT_METHOD, norm).apply();
            }
            if (norm == METHOD_VNI && !GBramsEnginePrefs.getBool(ctx, GBramsEnginePrefs.KEY_NUMBER_ROW, false)) {
                GBramsEnginePrefs.putBool(ctx, GBramsEnginePrefs.KEY_NUMBER_ROW, true);
            }
            BramsThemes.onAppearancePrefsChanged();
        }
        resetComposingState();
        syncNativeVietOptions();
    }

    public static String getViInputMethodLabel(Context ctx) {
        return VI_METHOD_LABELS_VI[viMethodIndexForId(getViInputMethod(ctx))];
    }

    public static String normalizeJaKeyboardLayout(String raw) {
        if (raw == null) return JA_LAYOUT_QWERTY;
        String t = raw.trim().toLowerCase(Locale.ROOT);
        if (t.isEmpty() || "japanese_qwerty".equals(t) || "qwerty".equals(t) || "romaji".equals(t)) {
            return JA_LAYOUT_QWERTY;
        }
        if ("japanese_12keys_toggleflick".equals(t) || "12keys".equals(t) || "12key".equals(t) || "kana".equals(t)) {
            return JA_LAYOUT_12KEYS;
        }
        if ("godan".equals(t) || "ja_godan".equals(t)) {
            return JA_LAYOUT_GODAN;
        }
        if ("50keys".equals(t) || "ja_50keys".equals(t) || "gojuon".equals(t)) {
            return JA_LAYOUT_50KEYS;
        }
        if ("handwriting".equals(t) || "ime_ja_handwriting".equals(t)) {
            return JA_LAYOUT_HANDWRITING;
        }
        return JA_LAYOUT_QWERTY;
    }

    public static int jaLayoutIndexForId(String layoutId) {
        String norm = normalizeJaKeyboardLayout(layoutId);
        for (int i = 0; i < JA_LAYOUT_IDS.length; i++) {
            if (JA_LAYOUT_IDS[i].equals(norm)) {
                return i;
            }
        }
        return 0;
    }

    public static String getJaKeyboardLayout(Context ctx) {
        String cached = sCachedJaLayout;
        if (cached != null && !cached.isEmpty()) return cached;
        if (ctx == null) return JA_LAYOUT_QWERTY;
        SharedPreferences sp = BramsPrefs.get(ctx);
        String norm = normalizeJaKeyboardLayout(sp != null ? sp.getString(PREF_JA_KEYBOARD_LAYOUT, JA_LAYOUT_QWERTY) : JA_LAYOUT_QWERTY);
        sCachedJaLayout = norm;
        return norm;
    }

    public static String getJaKeyboardLayoutLabel(Context ctx) {
        return JA_LAYOUT_LABELS_VI[jaLayoutIndexForId(getJaKeyboardLayout(ctx))];
    }

    public static void setJaKeyboardLayout(Context ctx, String layoutId) {
        String norm = normalizeJaKeyboardLayout(layoutId);
        sCachedJaLayout = norm;
        if (ctx != null) {
            SharedPreferences sp = BramsPrefs.get(ctx);
            if (sp != null) {
                sp.edit().putString(PREF_JA_KEYBOARD_LAYOUT, norm).apply();
            }
            GBramsEnginePrefs.putBool(ctx, "japanese_first_time_user", false);
            GBramsEnginePrefs.putBool(ctx, "should_show_ja_setup_flow_again", false);
            List<String> enabled = getEnabledLanguages(ctx);
            if (enabled.contains("ja-JP")) {
                GBramsEnginePrefs.syncGboardEnabledLanguages(ctx, enabled, getActiveLanguageTag(ctx));
            }
            BramsThemes.onAppearancePrefsChanged();
        }
    }

    public static String normalizeKoKeyboardLayout(String raw) {
        if (raw == null) return KO_LAYOUT_2BULSIK;
        String t = raw.trim().toLowerCase(Locale.ROOT);
        if (t.isEmpty() || "korean_two_bulsik".equals(t) || "two_bulsik".equals(t)
                || "2bulsik".equals(t) || "2-bulsik".equals(t) || "dubeolsik".equals(t) || "두벌식".equals(t)) {
            return KO_LAYOUT_2BULSIK;
        }
        if ("korean_single_vowel".equals(t) || "single_vowel".equals(t) || "singlevowel".equals(t)
                || "danmoeum".equals(t) || "don_am".equals(t) || "단모음".equals(t)) {
            return KO_LAYOUT_SINGLE_VOWEL;
        }
        if ("korean_10key".equals(t) || "10key".equals(t) || "10_key".equals(t)
                || "cheonjiin".equals(t) || "10키".equals(t) || "천지인".equals(t)) {
            return KO_LAYOUT_10KEY;
        }
        return KO_LAYOUT_2BULSIK;
    }

    public static int koLayoutIndexForId(String layoutId) {
        String norm = normalizeKoKeyboardLayout(layoutId);
        for (int i = 0; i < KO_LAYOUT_IDS.length; i++) {
            if (KO_LAYOUT_IDS[i].equals(norm)) {
                return i;
            }
        }
        return 0;
    }

    public static String getKoKeyboardLayout(Context ctx) {
        String cached = sCachedKoLayout;
        if (cached != null && !cached.isEmpty()) return cached;
        if (ctx == null) return KO_LAYOUT_2BULSIK;
        SharedPreferences sp = BramsPrefs.get(ctx);
        String norm = normalizeKoKeyboardLayout(
                sp != null ? sp.getString(PREF_KO_KEYBOARD_LAYOUT, KO_LAYOUT_2BULSIK) : KO_LAYOUT_2BULSIK);
        sCachedKoLayout = norm;
        return norm;
    }

    public static String getKoKeyboardLayoutLabel(Context ctx) {
        return KO_LAYOUT_LABELS_VI[koLayoutIndexForId(getKoKeyboardLayout(ctx))];
    }

    public static void setKoKeyboardLayout(Context ctx, String layoutId) {
        String norm = normalizeKoKeyboardLayout(layoutId);
        sCachedKoLayout = norm;
        if (ctx != null) {
            SharedPreferences sp = BramsPrefs.get(ctx);
            if (sp != null) {
                sp.edit().putString(PREF_KO_KEYBOARD_LAYOUT, norm).apply();
            }
            List<String> enabled = getEnabledLanguages(ctx);
            if (enabled.contains("ko-KR")) {
                GBramsEnginePrefs.syncGboardEnabledLanguages(ctx, enabled, getActiveLanguageTag(ctx));
            }
            BramsThemes.onAppearancePrefsChanged();
        }
    }

    public static String resolveDesiredGboardVariantForTag(Context ctx, String rawTag) {
        String canon = canonicalizeLangTag(rawTag);
        if ("vi-VN".equals(canon)) {
            return "telex";
        }
        if ("ja-JP".equals(canon)) {
            return getJaKeyboardLayout(ctx);
        }
        if ("ko-KR".equals(canon)) {
            return getKoKeyboardLayout(ctx);
        }
        return null;
    }

    public static boolean doesExistingEntryMatchDesiredVariant(
            String canonicalTag, String existingVariant, String desiredVariant) {
        if (desiredVariant == null || desiredVariant.trim().isEmpty()) {
            return true;
        }
        if (existingVariant == null || existingVariant.trim().isEmpty()) {
            return false;
        }
        return desiredVariant.trim().equalsIgnoreCase(existingVariant.trim());
    }

    public static boolean isViMarkAnywhere(Context ctx) {
        Boolean cached = sCachedMarkAnywhere;
        if (cached != null) return cached.booleanValue();
        if (ctx == null) return true;
        SharedPreferences sp = BramsPrefs.get(ctx);
        boolean v = sp == null || sp.getBoolean(PREF_VI_MARK_ANYWHERE, true);
        sCachedMarkAnywhere = Boolean.valueOf(v);
        return v;
    }

    public static void setViMarkAnywhere(Context ctx, boolean enabled) {
        sCachedMarkAnywhere = Boolean.valueOf(enabled);
        persistBoolPref(ctx, PREF_VI_MARK_ANYWHERE, enabled);
        syncNativeVietOptions();
    }

    public static boolean isViModernStyle(Context ctx) {
        Boolean cached = sCachedModernStyle;
        if (cached != null) return cached.booleanValue();
        if (ctx == null) return false;
        SharedPreferences sp = BramsPrefs.get(ctx);
        boolean v = sp != null && sp.getBoolean(PREF_VI_MODERN_STYLE, false);
        sCachedModernStyle = Boolean.valueOf(v);
        return v;
    }

    public static void setViModernStyle(Context ctx, boolean enabled) {
        sCachedModernStyle = Boolean.valueOf(enabled);
        persistBoolPref(ctx, PREF_VI_MODERN_STYLE, enabled);
        syncNativeVietOptions();
    }

    public static boolean isViAutoRecover(Context ctx) {
        Boolean cached = sCachedAutoRecover;
        if (cached != null) return cached.booleanValue();
        if (ctx == null) return true;
        SharedPreferences sp = BramsPrefs.get(ctx);
        boolean v = sp == null || sp.getBoolean(PREF_VI_AUTO_RECOVER, true);
        sCachedAutoRecover = Boolean.valueOf(v);
        return v;
    }

    public static void setViAutoRecover(Context ctx, boolean enabled) {
        sCachedAutoRecover = Boolean.valueOf(enabled);
        persistBoolPref(ctx, PREF_VI_AUTO_RECOVER, enabled);
        syncNativeVietOptions();
    }

    public static boolean isViEnhancedTelex(Context ctx) {
        Boolean cached = sCachedEnhancedTelex;
        if (cached != null) return cached.booleanValue();
        if (ctx == null) return false;
        SharedPreferences sp = BramsPrefs.get(ctx);
        boolean v = sp != null && sp.getBoolean(PREF_VI_ENHANCED_TELEX, false);
        sCachedEnhancedTelex = Boolean.valueOf(v);
        return v;
    }

    public static void setViEnhancedTelex(Context ctx, boolean enabled) {
        sCachedEnhancedTelex = Boolean.valueOf(enabled);
        persistBoolPref(ctx, PREF_VI_ENHANCED_TELEX, enabled);
        syncNativeVietOptions();
    }

    public static boolean isViQuickPrefix(Context ctx) {
        Boolean cached = sCachedQuickPrefix;
        if (cached != null) return cached.booleanValue();
        if (ctx == null) return false;
        SharedPreferences sp = BramsPrefs.get(ctx);
        boolean v = sp != null && sp.getBoolean(PREF_VI_QUICK_PREFIX, false);
        sCachedQuickPrefix = Boolean.valueOf(v);
        return v;
    }

    public static void setViQuickPrefix(Context ctx, boolean enabled) {
        sCachedQuickPrefix = Boolean.valueOf(enabled);
        persistBoolPref(ctx, PREF_VI_QUICK_PREFIX, enabled);
        syncNativeVietOptions();
    }

    public static boolean isViQuickSuffix(Context ctx) {
        Boolean cached = sCachedQuickSuffix;
        if (cached != null) return cached.booleanValue();
        if (ctx == null) return false;
        SharedPreferences sp = BramsPrefs.get(ctx);
        boolean v = sp != null && sp.getBoolean(PREF_VI_QUICK_SUFFIX, false);
        sCachedQuickSuffix = Boolean.valueOf(v);
        return v;
    }

    public static void setViQuickSuffix(Context ctx, boolean enabled) {
        sCachedQuickSuffix = Boolean.valueOf(enabled);
        persistBoolPref(ctx, PREF_VI_QUICK_SUFFIX, enabled);
        syncNativeVietOptions();
    }

    private static void persistBoolPref(Context ctx, String key, boolean val) {
        Context target = ctx != null ? ctx : sAppCtx;
        if (target == null) return;
        SharedPreferences sp = BramsPrefs.get(target);
        if (sp != null) {
            sp.edit().putBoolean(key, val).apply();
        }
    }

    private static void syncNativeVietOptions() {
        synchronized (ENGINE_LOCK) {
            if (sReady) {
                syncNativeVietOptionsLocked();
            }
        }
    }

    private static void syncNativeVietOptionsLocked() {
        Context ctx = sAppCtx;
        sBackend.configureVietEngine(
                getViInputMethod(ctx),
                isViMarkAnywhere(ctx),
                isViModernStyle(ctx),
                isSmartSpellCheckEnabled(ctx),
                isViAutoRecover(ctx),
                isViEnhancedTelex(ctx),
                isViQuickPrefix(ctx),
                isViQuickSuffix(ctx));
    }

    public static String canonicalizeLangTag(String raw) {
        if (raw == null) return "";
        String t = raw.trim().replace('_', '-');
        if (t.isEmpty()) return "";
        String low = t.toLowerCase(Locale.ROOT);
        if ("vi".equals(low) || low.startsWith("vi-")) return "vi-VN";
        if ("en".equals(low) || "en-us".equals(low) || "zz".equals(low)) return "en-US";
        if ("zh".equals(low) || "zh-cn".equals(low) || low.startsWith("zh-hans")) return "zh-CN";
        if ("zh-tw".equals(low) || "zh-hk".equals(low) || low.startsWith("zh-hant")) return "zh-TW";
        if ("ja".equals(low) || low.startsWith("ja-")) return "ja-JP";
        if ("ko".equals(low) || low.startsWith("ko-")) return "ko-KR";
        if ("fr".equals(low) || low.startsWith("fr-")) return "fr-FR";
        if ("de".equals(low) || low.startsWith("de-")) return "de-DE";
        if ("es".equals(low) || low.startsWith("es-")) return "es-ES";
        if ("ru".equals(low) || low.startsWith("ru-")) return "ru-RU";
        if ("th".equals(low) || low.startsWith("th-")) return "th-TH";
        if ("id".equals(low) || "in".equals(low) || low.startsWith("id-") || low.startsWith("in-")) return "id-ID";
        if ("pt".equals(low) || low.startsWith("pt-")) return "pt-BR";
        if ("it".equals(low) || low.startsWith("it-")) return "it-IT";
        if ("ar".equals(low) || low.startsWith("ar-")) return "ar";
        if ("hi".equals(low) || low.startsWith("hi-")) return "hi-IN";
        if ("ms".equals(low) || low.startsWith("ms-")) return "ms-MY";
        if ("fil".equals(low) || "tl".equals(low) || low.startsWith("fil-") || low.startsWith("tl-")) return "fil-PH";
        if ("km".equals(low) || low.startsWith("km-")) return "km-KH";
        if ("lo".equals(low) || low.startsWith("lo-")) return "lo-LA";
        if ("my".equals(low) || low.startsWith("my-")) return "my-MM";
        if ("nl".equals(low) || low.startsWith("nl-")) return "nl-NL";
        if ("pl".equals(low) || low.startsWith("pl-")) return "pl-PL";
        if ("tr".equals(low) || low.startsWith("tr-")) return "tr-TR";
        if ("uk".equals(low) || low.startsWith("uk-")) return "uk-UA";
        if ("cs".equals(low) || low.startsWith("cs-")) return "cs-CZ";
        if ("sv".equals(low) || low.startsWith("sv-")) return "sv-SE";
        if ("da".equals(low) || low.startsWith("da-")) return "da-DK";
        if ("fi".equals(low) || low.startsWith("fi-")) return "fi-FI";
        if ("nb".equals(low) || "no".equals(low) || low.startsWith("nb-") || low.startsWith("no-")) return "nb-NO";
        if ("el".equals(low) || low.startsWith("el-")) return "el-GR";
        if ("he".equals(low) || "iw".equals(low) || low.startsWith("he-") || low.startsWith("iw-")) return "he-IL";
        if ("fa".equals(low) || low.startsWith("fa-")) return "fa-IR";
        if ("bn".equals(low) || low.startsWith("bn-")) return "bn-BD";
        if ("ta".equals(low) || low.startsWith("ta-")) return "ta-IN";
        if ("te".equals(low) || low.startsWith("te-")) return "te-IN";
        if ("ur".equals(low) || low.startsWith("ur-")) return "ur-PK";
        if ("ro".equals(low) || low.startsWith("ro-")) return "ro-RO";
        if ("hu".equals(low) || low.startsWith("hu-")) return "hu-HU";
        if ("bg".equals(low) || low.startsWith("bg-")) return "bg-BG";
        if ("sr".equals(low) || low.startsWith("sr-")) return "sr-RS";
        if ("hr".equals(low) || low.startsWith("hr-")) return "hr-HR";
        if ("sk".equals(low) || low.startsWith("sk-")) return "sk-SK";
        if ("ca".equals(low) || low.startsWith("ca-")) return "ca-ES";
        return t;
    }

    public static int findCatalogLangIndex(String tag) {
        String canon = canonicalizeLangTag(tag);
        if (canon.isEmpty()) return -1;
        for (int i = 0; i < CATALOG_LANG_TAGS.length; i++) {
            if (CATALOG_LANG_TAGS[i].equalsIgnoreCase(canon)) {
                return i;
            }
        }
        return -1;
    }

    public static String displayNameForLangTag(String tag, String fallbackName) {
        int idx = findCatalogLangIndex(tag);
        if (idx >= 0) return CATALOG_LANG_NAMES_VI[idx];
        if (fallbackName != null && !fallbackName.trim().isEmpty()) return fallbackName.trim();
        try {
            Locale loc = Locale.forLanguageTag(tag != null ? tag.replace('_', '-') : "");
            String dn = loc.getDisplayLanguage(new Locale("vi", "VN"));
            if (dn != null && !dn.isEmpty() && !dn.equalsIgnoreCase(tag)) {
                return Character.toUpperCase(dn.charAt(0)) + dn.substring(1);
            }
        } catch (Throwable ignore) {}
        return tag != null ? tag : "";
    }

    public static List<String> parseEnabledLanguageTags(String raw) {
        ArrayList<String> out = new ArrayList<String>(4);
        if (raw != null && !raw.trim().isEmpty()) {
            String[] parts = raw.split("[;,]");
            for (int i = 0; i < parts.length; i++) {
                String canon = canonicalizeLangTag(parts[i]);
                if (!canon.isEmpty() && !out.contains(canon)) {
                    out.add(canon);
                }
            }
        }
        if (out.isEmpty()) {
            out.add("vi-VN");
            out.add("en-US");
        }
        return Collections.unmodifiableList(out);
    }

    public static String serializeEnabledLanguageTags(List<String> tags) {
        List<String> norm = (tags == null || tags.isEmpty())
                ? parseEnabledLanguageTags(null)
                : tags;
        StringBuilder sb = new StringBuilder();
        ArrayList<String> seen = new ArrayList<String>(norm.size());
        for (int i = 0; i < norm.size(); i++) {
            String c = canonicalizeLangTag(norm.get(i));
            if (!c.isEmpty() && !seen.contains(c)) {
                seen.add(c);
                if (sb.length() > 0) sb.append(';');
                sb.append(c);
            }
        }
        return sb.length() > 0 ? sb.toString() : "vi-VN;en-US";
    }

    /** Returns updated immutable list, or null when refusing to disable the last remaining language. */
    public static List<String> toggleLanguageSelection(List<String> current, String rawTag) {
        String canon = canonicalizeLangTag(rawTag);
        if (canon.isEmpty()) return current;
        List<String> base = (current == null || current.isEmpty())
                ? parseEnabledLanguageTags(null)
                : current;
        ArrayList<String> next = new ArrayList<String>(base);
        if (next.contains(canon)) {
            if (next.size() <= 1) {
                return null;
            }
            next.remove(canon);
        } else {
            next.add(canon);
        }
        return Collections.unmodifiableList(next);
    }

    public static boolean canCycleEnabledLanguages(List<String> enabledTags) {
        return enabledTags != null && enabledTags.size() >= 2;
    }

    public static List<String> getEnabledLanguages(Context ctx) {
        List<String> cached = sCachedEnabledLangs;
        if (cached != null && !cached.isEmpty()) {
            return cached;
        }
        if (ctx == null) {
            return parseEnabledLanguageTags(null);
        }
        SharedPreferences sp = BramsPrefs.get(ctx);
        String raw = sp != null ? sp.getString(PREF_ENABLED_LANGS, null) : null;
        List<String> parsed;
        if (raw != null && !raw.trim().isEmpty()) {
            parsed = parseEnabledLanguageTags(raw);
        } else {
            List<String[]> gboardLive = GBramsEnginePrefs.getEnabledGboardLanguages(ctx);
            if (gboardLive != null && gboardLive.size() >= 2) {
                ArrayList<String> init = new ArrayList<String>(gboardLive.size());
                for (int i = 0; i < gboardLive.size(); i++) {
                    String c = canonicalizeLangTag(gboardLive.get(i)[0]);
                    if (!c.isEmpty() && !init.contains(c)) init.add(c);
                }
                parsed = init.isEmpty() ? parseEnabledLanguageTags(null) : Collections.unmodifiableList(init);
            } else {
                parsed = parseEnabledLanguageTags(null);
            }
        }
        sCachedEnabledLangs = parsed;
        return parsed;
    }

    /** Imports any extra languages added via Gboard's full 500+ language picker when user hasn't explicitly locked 1 language. */
    public static List<String> syncFromGboardSubtypesIfAdded(Context ctx) {
        List<String> cur = getEnabledLanguages(ctx);
        if (ctx == null) return cur;
        SharedPreferences sp = BramsPrefs.get(ctx);
        boolean hasExplicitPref = sp != null && sp.contains(PREF_ENABLED_LANGS);
        List<String[]> live = GBramsEnginePrefs.getEnabledGboardLanguages(ctx);
        if (live == null || live.isEmpty()) return cur;
        if (hasExplicitPref && cur.size() == 1 && live.size() <= 1) {
            return cur;
        }
        ArrayList<String> merged = new ArrayList<String>(cur);
        boolean added = false;
        for (int i = 0; i < live.size(); i++) {
            String c = canonicalizeLangTag(live.get(i)[0]);
            if (!c.isEmpty() && !merged.contains(c)) {
                if (!hasExplicitPref || live.size() > cur.size()) {
                    merged.add(c);
                    added = true;
                }
            }
        }
        if (added) {
            List<String> imm = Collections.unmodifiableList(merged);
            sCachedEnabledLangs = imm;
            if (sp != null) {
                sp.edit().putString(PREF_ENABLED_LANGS, serializeEnabledLanguageTags(imm)).apply();
            }
            return imm;
        }
        return cur;
    }

    public static boolean isSingleLanguageLocked(Context ctx) {
        return !canCycleEnabledLanguages(getEnabledLanguages(ctx));
    }

    public static String getActiveLanguageTag(Context ctx) {
        List<String> enabled = getEnabledLanguages(ctx);
        String liveGboard = GBramsEnginePrefs.getCurrentGboardLanguageTag(ctx);
        if (liveGboard != null && !liveGboard.isEmpty()) {
            String canonLive = canonicalizeLangTag(liveGboard);
            if (enabled.contains(canonLive)
                    && !(("vi-VN".equals(canonLive) || "en-US".equals(canonLive))
                            && GBramsEnginePrefs.countEnabledGboardSubtypes(ctx) <= 1)) {
                sCachedActiveLangTag = canonLive;
                return canonLive;
            }
        }
        String cached = sCachedActiveLangTag;
        if (cached != null && enabled.contains(cached)) {
            return cached;
        }
        if (ctx != null) {
            SharedPreferences sp = BramsPrefs.get(ctx);
            String saved = sp != null ? canonicalizeLangTag(sp.getString(PREF_ACTIVE_LANG_TAG, null)) : "";
            if (!saved.isEmpty() && enabled.contains(saved)) {
                sCachedActiveLangTag = saved;
                return saved;
            }
        }
        String byTyping = (getActiveTypingLang(ctx) == LANG_EN && enabled.contains("en-US"))
                ? "en-US"
                : (enabled.contains("vi-VN") ? "vi-VN" : enabled.get(0));
        sCachedActiveLangTag = byTyping;
        return byTyping;
    }

    public static void setEnabledLanguages(Context ctx, List<String> tags, String preferredActiveTag) {
        List<String> clean = parseEnabledLanguageTags(serializeEnabledLanguageTags(tags));
        sCachedEnabledLangs = clean;
        String active = preferredActiveTag != null ? canonicalizeLangTag(preferredActiveTag) : getActiveLanguageTag(ctx);
        if (active.isEmpty() || !clean.contains(active)) {
            active = clean.get(0);
        }
        sCachedActiveLangTag = active;
        if ("vi-VN".equals(active)) {
            setActiveTypingLang(ctx, LANG_VI);
        } else if ("en-US".equals(active)) {
            setActiveTypingLang(ctx, LANG_EN);
        } else {
            resetComposingState();
        }
        if (ctx != null) {
            SharedPreferences sp = BramsPrefs.get(ctx);
            if (sp != null) {
                sp.edit()
                        .putString(PREF_ENABLED_LANGS, serializeEnabledLanguageTags(clean))
                        .putString(PREF_ACTIVE_LANG_TAG, active)
                        .apply();
            }
            GBramsEnginePrefs.syncGboardEnabledLanguages(ctx, clean, active);
            int swMode = GBramsEnginePrefs.getSwitchKeyMode(ctx);
            boolean[] swFlags = BramsEffects.computeSwitchKeyFlags(swMode);
            GBramsEnginePrefs.putBool(ctx, GBramsEnginePrefs.KEY_LANG_SWITCH, swFlags[0] && clean.size() >= 2);
            BramsThemes.onAppearancePrefsChanged();
        }
    }

    public static void selectActiveLanguageTag(Context ctx, String rawTag) {
        String canon = canonicalizeLangTag(rawTag);
        if (canon.isEmpty()) return;
        List<String> enabled = getEnabledLanguages(ctx);
        if (!enabled.contains(canon)) {
            ArrayList<String> next = new ArrayList<String>(enabled);
            next.add(canon);
            setEnabledLanguages(ctx, next, canon);
            return;
        }
        sCachedActiveLangTag = canon;
        if ("vi-VN".equals(canon)) {
            setActiveTypingLang(ctx, LANG_VI);
        } else if ("en-US".equals(canon)) {
            setActiveTypingLang(ctx, LANG_EN);
        } else {
            resetComposingState();
        }
        if (ctx != null) {
            SharedPreferences sp = BramsPrefs.get(ctx);
            if (sp != null) {
                sp.edit().putString(PREF_ACTIVE_LANG_TAG, canon).apply();
            }
            GBramsEnginePrefs.syncGboardEnabledLanguages(ctx, enabled, canon);
            BramsThemes.onAppearancePrefsChanged();
        }
    }

    public static boolean needsGboardLanguageSync(
            List<String> desiredTags, List<String[]> liveGboardEntries) {
        return needsGboardLanguageSyncForVariants(desiredTags, liveGboardEntries, null);
    }

    public static boolean needsGboardLanguageSyncForVariants(
            List<String> desiredTags, List<String[]> liveGboardEntries, String wantJaVariant) {
        return needsGboardLanguageSyncForVariants(desiredTags, liveGboardEntries, wantJaVariant, null);
    }

    public static boolean needsGboardLanguageSyncForVariants(
            List<String> desiredTags, List<String[]> liveGboardEntries, String wantJaVariant, String wantKoVariant) {
        if (desiredTags == null || desiredTags.isEmpty()) return false;
        ArrayList<String> want = new ArrayList<String>(desiredTags.size());
        for (int i = 0; i < desiredTags.size(); i++) {
            String c = canonicalizeLangTag(desiredTags.get(i));
            if (!c.isEmpty() && !want.contains(c)) want.add(c);
        }
        if (want.isEmpty()) return false;
        if (liveGboardEntries == null || liveGboardEntries.isEmpty()) return true;
        String normJaWant = (wantJaVariant != null && !wantJaVariant.trim().isEmpty())
                ? normalizeJaKeyboardLayout(wantJaVariant)
                : null;
        String normKoWant = (wantKoVariant != null && !wantKoVariant.trim().isEmpty())
                ? normalizeKoKeyboardLayout(wantKoVariant)
                : null;
        ArrayList<String> have = new ArrayList<String>(liveGboardEntries.size());
        for (int i = 0; i < liveGboardEntries.size(); i++) {
            String[] pair = liveGboardEntries.get(i);
            if (pair == null || pair.length == 0) continue;
            String c = canonicalizeLangTag(pair[0]);
            if ("ja-JP".equals(c) && normJaWant != null && want.contains("ja-JP")) {
                String liveVar = pair.length >= 3 ? pair[2] : null;
                if (!doesExistingEntryMatchDesiredVariant("ja-JP", liveVar, normJaWant)) {
                    return true;
                }
            }
            if ("ko-KR".equals(c) && normKoWant != null && want.contains("ko-KR")) {
                String liveVar = pair.length >= 3 ? pair[2] : null;
                if (!doesExistingEntryMatchDesiredVariant("ko-KR", liveVar, normKoWant)) {
                    return true;
                }
            }
            if (!c.isEmpty() && !have.contains(c)) have.add(c);
        }
        if (have.size() != want.size()) return true;
        for (int i = 0; i < want.size(); i++) {
            if (!have.contains(want.get(i))) return true;
        }
        return false;
    }

    public static String cycleEnabledLanguageTag(
            List<String> enabledTags, String currentActiveTag, boolean forward) {
        List<String> list = (enabledTags == null || enabledTags.isEmpty())
                ? parseEnabledLanguageTags(null)
                : enabledTags;
        int n = list.size();
        if (n <= 1) return list.get(0);
        String cur = canonicalizeLangTag(currentActiveTag);
        int idx = 0;
        for (int i = 0; i < n; i++) {
            if (canonicalizeLangTag(list.get(i)).equals(cur)) {
                idx = i;
                break;
            }
        }
        int nextIdx = (idx + (forward ? 1 : (n - 1))) % n;
        return list.get(nextIdx);
    }

    public static String stepActiveEnabledLanguage(Context ctx, boolean forward) {
        List<String> enabled = getEnabledLanguages(ctx);
        String cur = getActiveLanguageTag(ctx);
        String next = cycleEnabledLanguageTag(enabled, cur, forward);
        selectActiveLanguageTag(ctx, next);
        return next;
    }

    /**
     * Which entry of the new list to activate, or -1 to leave Gboard's choice alone.
     * A language picked in the app wins; otherwise the language in use stays, even when its layout was replaced.
     */
    public static int pickActiveEntryIndex(
            String pickedTag, String currentTag, boolean currentStillListed, List<String> entryTags) {
        int picked = indexOfLanguage(entryTags, pickedTag);
        if (picked >= 0) return picked;
        return currentStillListed ? -1 : indexOfLanguage(entryTags, currentTag);
    }

    private static int indexOfLanguage(List<String> entryTags, String tag) {
        String canon = canonicalizeLangTag(tag);
        if (canon.isEmpty()) return -1;
        for (int i = 0; i < entryTags.size(); i++) {
            if (canon.equals(canonicalizeLangTag(entryTags.get(i)))) return i;
        }
        return -1;
    }

    public static void ensureGboardLanguagesSynced(Context ctx) {
        if (ctx == null) return;
        List<String> enabled = getEnabledLanguages(ctx);
        List<String[]> live = GBramsEnginePrefs.getEnabledGboardLanguages(ctx);
        if (needsGboardLanguageSyncForVariants(
                enabled, live, getJaKeyboardLayout(ctx), getKoKeyboardLayout(ctx))) {
            // Runs before Gboard has loaded its list too. Only repairs the list: the language in use is Gboard's own
            // memory, because the saved tag does not know about switches made with the globe key or the space bar.
            SharedPreferences sp = BramsPrefs.get(ctx);
            boolean everChosen = sp != null
                    && (sp.contains(PREF_ACTIVE_LANG_TAG) || sp.contains(PREF_ACTIVE_TYPING_LANG));
            GBramsEnginePrefs.syncGboardEnabledLanguages(ctx, enabled, everChosen ? null : getActiveLanguageTag(ctx));
        }
        int swMode = GBramsEnginePrefs.getSwitchKeyMode(ctx);
        boolean[] swFlags = BramsEffects.computeSwitchKeyFlags(swMode);
        boolean wantGlobe = swFlags[0] && enabled.size() >= 2;
        if (GBramsEnginePrefs.getBool(ctx, GBramsEnginePrefs.KEY_LANG_SWITCH, !wantGlobe) != wantGlobe) {
            GBramsEnginePrefs.putBool(ctx, GBramsEnginePrefs.KEY_LANG_SWITCH, wantGlobe);
        }
    }

    public static void reloadPrefsAfterRestore(Context ctx) {
        sCachedEnabledLangs = null;
        sCachedActiveLangTag = null;
        sCachedTypingLang = null;
        sCachedViMethod = null;
        sCachedJaLayout = null;
        sCachedKoLayout = null;
        sCachedMarkAnywhere = null;
        sCachedModernStyle = null;
        sCachedAutoRecover = null;
        sCachedEnhancedTelex = null;
        sCachedQuickPrefix = null;
        sCachedQuickSuffix = null;
        sCachedMode = null;
        sCachedSpellCheck = null;
        sCachedHabitLearning = null;
        invalidateTextShortcutsCache();
        resetComposingState();
        if (ctx != null) {
            Context storageCtx = resolveStorageContext(ctx);
            SharedPreferences sp = BramsPrefs.get(storageCtx);
            if (sp != null) {
                synchronized (ENGINE_LOCK) {
                    sWrongSpecialCount = sp.getInt(PREF_WRONG_SPECIAL_COUNT, sWrongSpecialCount);
                    sNormalSentenceCount = sp.getInt(PREF_NORMAL_SENTENCE_COUNT, sNormalSentenceCount);
                    sNonAccentSentenceCount = sp.getInt(PREF_NON_ACCENT_SENTENCE_COUNT, sNonAccentSentenceCount);
                }
            }
            getAutoCorrectMode(ctx);
            isSmartSpellCheckEnabled(ctx);
            isHabitLearningEnabled(ctx);
            int m = getViInputMethod(ctx);
            if (m == METHOD_VNI && !GBramsEnginePrefs.getBool(ctx, GBramsEnginePrefs.KEY_NUMBER_ROW, false)) {
                GBramsEnginePrefs.putBool(ctx, GBramsEnginePrefs.KEY_NUMBER_ROW, true);
            }
            List<String> enabled = getEnabledLanguages(ctx);
            String active = getActiveLanguageTag(ctx);
            GBramsEnginePrefs.syncGboardEnabledLanguages(ctx, enabled, active);
            ensureGboardLanguagesSynced(ctx);
        }
        syncNativeVietOptions();
    }

    public static String formatLanguageSummary(List<String> enabledTags, int activeTypingLang, String viMethodLabel) {
        List<String> list = (enabledTags == null || enabledTags.isEmpty())
                ? parseEnabledLanguageTags(null)
                : enabledTags;
        if (list.size() == 1) {
            String only = canonicalizeLangTag(list.get(0));
            if ("vi-VN".equals(only)) {
                return "Tiếng Việt (" + (viMethodLabel != null ? viMethodLabel : "Telex") + ")";
            }
            if ("en-US".equals(only)) {
                return "Tiếng Anh (QWERTY)";
            }
            return displayNameForLangTag(only, null);
        }
        String first = displayNameForLangTag(list.get(0), null);
        String second = displayNameForLangTag(list.get(1), null);
        if (list.size() == 2) {
            return first + " · " + second;
        }
        return first + " · " + second + " +" + (list.size() - 2);
    }

    public static String activeLanguageSummary(Context ctx) {
        List<String> enabled = getEnabledLanguages(ctx);
        if (enabled.size() == 1 && "ja-JP".equals(canonicalizeLangTag(enabled.get(0)))) {
            return "Tiếng Nhật (" + getJaKeyboardLayoutLabel(ctx) + ")";
        }
        if (enabled.size() == 1 && "ko-KR".equals(canonicalizeLangTag(enabled.get(0)))) {
            return "Tiếng Hàn (" + getKoKeyboardLayoutLabel(ctx) + ")";
        }
        return formatLanguageSummary(enabled, getActiveTypingLang(ctx), getViInputMethodLabel(ctx));
    }

    private static String trimUnicodeSpaces(String s) {
        if (s == null || s.isEmpty()) return "";
        int start = 0;
        int end = s.length();
        while (start < end) {
            char ch = s.charAt(start);
            if (ch <= 0x20 || Character.isWhitespace(ch) || Character.isSpaceChar(ch)) {
                start++;
            } else {
                break;
            }
        }
        while (end > start) {
            char ch = s.charAt(end - 1);
            if (ch <= 0x20 || Character.isWhitespace(ch) || Character.isSpaceChar(ch)) {
                end--;
            } else {
                break;
            }
        }
        return (start == 0 && end == s.length()) ? s : s.substring(start, end);
    }

    public static String resolveFallbackSpacebarLabelForActiveTag(
            String activeCanonTag, int activeTypingLang, int viInputMethod) {
        String canon = canonicalizeLangTag(activeCanonTag);
        if ("ja-JP".equals(canon)) return "日本語";
        if ("ko-KR".equals(canon)) return "한국어";
        if ("zh-CN".equals(canon)) return "简体中文";
        if ("zh-TW".equals(canon)) return "繁體中文";
        if ("th-TH".equals(canon)) return "ไทย";
        if ("ru-RU".equals(canon)) return "Русский";
        if ("en-US".equals(canon)) return "English";
        if (!canon.isEmpty() && !"vi-VN".equals(canon)) {
            return displayNameForLangTag(canon, null);
        }
        if (activeTypingLang == LANG_EN) {
            return "English";
        }
        return viInputMethod == METHOD_VNI ? "Tiếng Việt · VNI" : "Tiếng Việt";
    }

    public static String resolveDisplaySpacebarLabel(Context ctx, String gboardLabel) {
        if (gboardLabel != null) {
            String trimmed = trimUnicodeSpaces(gboardLabel);
            if (!trimmed.isEmpty()) {
                for (int i = 0; i < trimmed.length(); i++) {
                    char ch = trimmed.charAt(i);
                    if (ch >= 0x0370 && !(ch >= 0x1E00 && ch <= 0x1EFF) && !(ch >= 0x2000 && ch <= 0x206F)) {
                        // Preserve non-Latin script names & Japanese conversion prompts (日本語, 変換, 次候補, 한국어, 简体中文...)
                        return trimmed;
                    }
                }
                String norm = GBramsSearch.normalizeText(trimmed);
                boolean isViOrEnLabel = norm.startsWith("tieng viet")
                        || norm.startsWith("vietnamese")
                        || norm.startsWith("english")
                        || norm.startsWith("tieng anh")
                        || "qwerty".equals(norm)
                        || "telex".equals(norm)
                        || "vni".equals(norm);
                if (!isViOrEnLabel) {
                    // Preserve third-language Latin names (Français, Deutsch, Español, Italiano, Português, Indonesia...)
                    return trimmed;
                }
            }
        }
        if (ctx != null) {
            List<String> enabled = getEnabledLanguages(ctx);
            if (enabled.size() == 1) {
                String only = enabled.get(0);
                if ("en-US".equals(only)) return "English";
                if (!"vi-VN".equals(only)) return displayNameForLangTag(only, null);
            }
            String activeCanon = getActiveLanguageTag(ctx);
            if (!"vi-VN".equals(activeCanon) && !"en-US".equals(activeCanon)) {
                return resolveFallbackSpacebarLabelForActiveTag(
                        activeCanon, getActiveTypingLang(ctx), getViInputMethod(ctx));
            }
        }
        return resolveFallbackSpacebarLabelForActiveTag(
                null, getActiveTypingLang(ctx), getViInputMethod(ctx));
    }

    /**
     * Resolves active GBramsSmartEngine language across Vietnamese & English keyboard subtypes:
     *   - Supports every Vietnamese subtype ("vi-VN/qwerty", "vi-VN/telex", "vi-VN/vietnamese", "vi/qwertz", etc.)
     *   - Supports English subtypes ("en-US", "en-GB", "en", "zz")
     *   - Delegates all other languages (French, German, Spanish, Russian, Japanese, Korean, Chinese, Thai, Arabic, etc.)
     *     cleanly to Gboard's native decoder (-1) so their native dictionaries & layouts work 100% untouched!
     */
    public static int resolveEffectiveLang(
            Context ctx, String subtypeLocale, String subtypeVariant, int inputType, String privateImeOptions) {
        if (!shouldActivateForEditor(inputType, privateImeOptions)) {
            return -1;
        }
        String family = classifySubtypeFamily(subtypeLocale, subtypeVariant);
        if (family == null) {
            sLastSubtypeLangFamily = "other";
            return -1;
        }
        if (ctx != null) {
            List<String> enabled = getEnabledLanguages(ctx);
            if (enabled.size() == 1) {
                String only = enabled.get(0);
                if ("vi-VN".equals(only)) return LANG_VI;
                if ("en-US".equals(only)) return LANG_EN;
                return -1;
            }
        }
        String prevFamily = sLastSubtypeLangFamily;
        if (prevFamily == null) {
            sLastSubtypeLangFamily = family;
            if ("vi".equals(family) && ctx == null && sCachedTypingLang == null) {
                return LANG_VI;
            }
            if ("en".equals(family) && ctx == null && sCachedTypingLang == null) {
                return LANG_EN;
            }
        } else if (!prevFamily.equals(family)) {
            sLastSubtypeLangFamily = family;
            setActiveTypingLang(ctx, "vi".equals(family) ? LANG_VI : LANG_EN);
        }
        return getActiveTypingLang(ctx);
    }

    private static String classifySubtypeFamily(String langTag, String variant) {
        String lowLang = langTag != null ? langTag.toLowerCase(Locale.ROOT) : "";
        String lowVar = variant != null ? variant.toLowerCase(Locale.ROOT) : "";
        if ("handwriting".equals(lowVar) || "stroke".equals(lowVar) || "morse".equals(lowVar)) {
            return null;
        }
        if (lowLang.startsWith("vi")) {
            return "vi";
        }
        boolean latinVariant = "qwerty".equals(lowVar)
                || "qwertz".equals(lowVar)
                || "azerty".equals(lowVar)
                || "dvorak".equals(lowVar)
                || "colemak".equals(lowVar)
                || "pc".equals(lowVar)
                || "telex".equals(lowVar)
                || "vni".equals(lowVar)
                || "vietnamese".equals(lowVar);
        if (!latinVariant) {
            return null;
        }
        if (lowLang.isEmpty() || lowLang.startsWith("en") || lowLang.startsWith("zz")) {
            return "en";
        }
        return null;
    }

    public static boolean shouldActivateForEditor(int inputType, String privateImeOptions) {
        if (privateImeOptions != null && privateImeOptions.contains("noDecoding")) {
            return false;
        }
        int cls = inputType & InputType.TYPE_MASK_CLASS;
        if (cls != InputType.TYPE_CLASS_TEXT) {
            return false;
        }
        int var = inputType & InputType.TYPE_MASK_VARIATION;
        return var != InputType.TYPE_TEXT_VARIATION_PASSWORD
                && var != InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                && var != InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
                && var != InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
                && var != InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS;
    }

    public static boolean shouldAllowCommaAutoSpaceForEditor(int inputType, String privateImeOptions) {
        int cls = inputType & InputType.TYPE_MASK_CLASS;
        if (cls != InputType.TYPE_CLASS_TEXT) {
            return false;
        }
        int var = inputType & InputType.TYPE_MASK_VARIATION;
        return var != InputType.TYPE_TEXT_VARIATION_URI
                && var != InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
                && var != InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS
                && var != InputType.TYPE_TEXT_VARIATION_PASSWORD
                && var != InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                && var != InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
                && var != InputType.TYPE_TEXT_VARIATION_FILTER;
    }

    private static boolean isEligibleCharBeforeComma(char prevCh) {
        if (prevCh >= '0' && prevCh <= '9') {
            return false;
        }
        if (Character.isLetter(prevCh)) {
            return true;
        }
        return prevCh == ')'
                || prevCh == ']'
                || prevCh == '}'
                || prevCh == '"'
                || prevCh == '\''
                || prevCh == '\u201D'
                || prevCh == '\u2019'
                || prevCh == '\u00BB'
                || prevCh == '%';
    }

    private static boolean isUrlOrEmailTokenBeforeIndex(CharSequence text, int endExclusive) {
        int start = endExclusive;
        int minScan = Math.max(0, endExclusive - 64);
        while (start > minScan && !Character.isWhitespace(text.charAt(start - 1))) {
            start--;
        }
        int tokLen = endExclusive - start;
        if (tokLen <= 0) return false;
        for (int i = start; i < endExclusive; i++) {
            char c = text.charAt(i);
            if (c == '@' || c == '/' || c == ':') {
                return true;
            }
        }
        if (tokLen >= 4) {
            char c0 = Character.toLowerCase(text.charAt(start));
            char c1 = Character.toLowerCase(text.charAt(start + 1));
            char c2 = Character.toLowerCase(text.charAt(start + 2));
            char c3 = text.charAt(start + 3);
            if (c0 == 'w' && c1 == 'w' && c2 == 'w' && c3 == '.') {
                return true;
            }
            if (c0 == 'h' && c1 == 't' && c2 == 't' && Character.toLowerCase(c3) == 'p') {
                return true;
            }
        }
        return false;
    }

    public static boolean shouldInsertSpaceAfterCommittedComma(CharSequence surroundingText, int selStart, int selEnd) {
        if (surroundingText == null || selStart != selEnd || selStart < 2 || selStart > surroundingText.length()) {
            return false;
        }
        char comma = surroundingText.charAt(selStart - 1);
        if (comma != ',' && comma != '\u060C') {
            return false;
        }
        if (selStart < surroundingText.length() && Character.isWhitespace(surroundingText.charAt(selStart))) {
            return false;
        }
        char prevCh = surroundingText.charAt(selStart - 2);
        if (!isEligibleCharBeforeComma(prevCh)) {
            return false;
        }
        return !isUrlOrEmailTokenBeforeIndex(surroundingText, selStart - 1);
    }

    public static boolean shouldInsertSpaceBeforeCommaCommit(CharSequence surroundingText, int selStart, int selEnd) {
        if (surroundingText == null || selStart != selEnd || selStart < 1 || selStart > surroundingText.length()) {
            return false;
        }
        if (selStart < surroundingText.length() && Character.isWhitespace(surroundingText.charAt(selStart))) {
            return false;
        }
        char prevCh = surroundingText.charAt(selStart - 1);
        if (!isEligibleCharBeforeComma(prevCh)) {
            return false;
        }
        return !isUrlOrEmailTokenBeforeIndex(surroundingText, selStart);
    }

    private static boolean isDottedOrUrlTokenBeforeIndex(CharSequence text, int endExclusive) {
        int start = endExclusive;
        int minScan = Math.max(0, endExclusive - 64);
        while (start > minScan && !Character.isWhitespace(text.charAt(start - 1))) {
            start--;
        }
        int tokLen = endExclusive - start;
        if (tokLen <= 0) return false;
        for (int i = start; i < endExclusive; i++) {
            char c = text.charAt(i);
            if (c == '.' || c == '@' || c == '/' || c == ':' || c == '_') {
                return true;
            }
        }
        if (tokLen == 3 || tokLen == 4 || tokLen == 5) {
            String tok = text.subSequence(start, endExclusive).toString().toLowerCase(Locale.ROOT);
            if ("www".equals(tok) || "http".equals(tok) || "https".equals(tok) || "ftp".equals(tok)) {
                return true;
            }
        }
        return false;
    }

    public static boolean shouldInsertSpaceAfterCommittedPeriod(CharSequence surroundingText, int selStart, int selEnd) {
        if (surroundingText == null || selStart != selEnd || selStart < 2 || selStart > surroundingText.length()) {
            return false;
        }
        if (surroundingText.charAt(selStart - 1) != '.') {
            return false;
        }
        if (selStart < surroundingText.length() && Character.isWhitespace(surroundingText.charAt(selStart))) {
            return false;
        }
        char prevCh = surroundingText.charAt(selStart - 2);
        if (!isEligibleCharBeforeComma(prevCh)) {
            return false;
        }
        return !isDottedOrUrlTokenBeforeIndex(surroundingText, selStart - 1);
    }

    public static boolean shouldInsertSpaceBeforePeriodCommit(CharSequence surroundingText, int selStart, int selEnd) {
        if (surroundingText == null || selStart != selEnd || selStart < 1 || selStart > surroundingText.length()) {
            return false;
        }
        if (selStart < surroundingText.length() && Character.isWhitespace(surroundingText.charAt(selStart))) {
            return false;
        }
        char prevCh = surroundingText.charAt(selStart - 1);
        if (!isEligibleCharBeforeComma(prevCh)) {
            return false;
        }
        return !isDottedOrUrlTokenBeforeIndex(surroundingText, selStart);
    }

    public static boolean shouldStripAutoSpaceBeforeSecondPeriod(
            CharSequence surroundingText, int selStart, int selEnd, boolean periodAutoSpacePending) {
        if (!periodAutoSpacePending
                || surroundingText == null
                || selStart != selEnd
                || selStart < 3
                || selStart > surroundingText.length()) {
            return false;
        }
        return surroundingText.charAt(selStart - 1) == ' '
                && surroundingText.charAt(selStart - 2) == '.';
    }

    public static boolean isHabitLearningEnabled(Context ctx) {
        Boolean cached = sCachedHabitLearning;
        if (cached != null) return cached.booleanValue();
        if (ctx == null) return true;
        SharedPreferences sp = BramsPrefs.get(ctx);
        boolean v = sp == null || sp.getBoolean(PREF_SMART_HABIT_LEARNING, true);
        sCachedHabitLearning = Boolean.valueOf(v);
        return v;
    }

    public static void setHabitLearningEnabled(Context ctx, boolean enabled) {
        sCachedHabitLearning = Boolean.valueOf(enabled);
        if (ctx != null) {
            SharedPreferences sp = BramsPrefs.get(ctx);
            if (sp != null) {
                sp.edit().putBoolean(PREF_SMART_HABIT_LEARNING, enabled).apply();
            }
        }
        if (!enabled) {
            synchronized (ENGINE_LOCK) {
                sSentenceBuf.setLength(0);
            }
        }
    }

    public static boolean canLearnForEditor(boolean incognito, int inputType, int imeOptions) {
        if (incognito) return false;
        if ((imeOptions & IME_FLAG_NO_PERSONALIZED_LEARNING) != 0) return false;
        int cls = inputType & InputType.TYPE_MASK_CLASS;
        if (cls != InputType.TYPE_CLASS_TEXT) return false;
        int var = inputType & InputType.TYPE_MASK_VARIATION;
        return var != InputType.TYPE_TEXT_VARIATION_PASSWORD
                && var != InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                && var != InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD;
    }

    public static boolean canLearnForEditor(boolean incognito, EditorInfo ei) {
        if (ei == null) return !incognito;
        if (BramsThemes.isPasswordEditorInfo(ei)) return false;
        return canLearnForEditor(incognito, ei.inputType, ei.imeOptions);
    }

    // =========================================================================
    // ENGINE INITIALIZATION, ASSET EXTRACTION & PROXIMITY CACHE
    // =========================================================================

    private static Context resolveStorageContext(Context ctx) {
        if (ctx == null) return null;
        Context app = ctx.getApplicationContext() != null ? ctx.getApplicationContext() : ctx;
        if (Build.VERSION.SDK_INT >= 24) {
            try {
                Context dp = app.createDeviceProtectedStorageContext();
                if (dp != null) return dp;
            } catch (Throwable ignore) {}
        }
        return app;
    }

    public static void ensureInitializedAsync(final Context ctx) {
        if (ctx == null) return;
        final Context storageCtx = resolveStorageContext(ctx);
        sAppCtx = storageCtx;
        // Migrate legacy mode before disabling Gboard's old auto-correction flag
        getAutoCorrectMode(storageCtx);
        GBramsEnginePrefs.putBool(ctx, GBramsEnginePrefs.KEY_AUTO_CORRECTION, false);

        if (sReady || sInitRunning) return;
        synchronized (ENGINE_LOCK) {
            if (sReady || sInitRunning) return;
            sInitRunning = true;
        }
        Thread t = new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    initBlocking(storageCtx);
                    syncPendingHistoryFiles();
                } catch (Throwable err) {
                    android.util.Log.e("GBrams", "SmartEngine init error", err);
                } finally {
                    synchronized (ENGINE_LOCK) {
                        sInitRunning = false;
                    }
                }
            }
        }, "gbrams-smart-init");
        t.setDaemon(true);
        t.start();
    }

    private static void initBlocking(Context storageCtx) throws Exception {
        SharedPreferences sp = BramsPrefs.get(storageCtx);
        if (sp != null) {
            sWrongSpecialCount = sp.getInt(PREF_WRONG_SPECIAL_COUNT, 0);
            sNormalSentenceCount = sp.getInt(PREF_NORMAL_SENTENCE_COUNT, 0);
            sNonAccentSentenceCount = sp.getInt(PREF_NON_ACCENT_SENTENCE_COUNT, 0);
        }

        File dir = new File(storageCtx.getFilesDir(), "smart_ime");
        if (!dir.exists()) {
            dir.mkdirs();
        }
        File packFile = new File(dir, "smart_dict_pack.bin");
        if (!packFile.isFile() || packFile.length() != SmartNativeBridge.PACK_TOTAL_LEN) {
            File tmp = new File(dir, "smart_dict_pack.bin.tmp");
            InputStream in = storageCtx.getAssets().open("smart_ime/smart_dict_pack.bin");
            try {
                FileOutputStream out = new FileOutputStream(tmp);
                try {
                    byte[] buf = new byte[32768];
                    int r;
                    while ((r = in.read(buf)) > 0) {
                        out.write(buf, 0, r);
                    }
                    out.getFD().sync();
                } finally {
                    out.close();
                }
            } finally {
                in.close();
            }
            if (packFile.exists()) {
                packFile.delete();
            }
            tmp.renameTo(packFile);
        }

        ParsedWordList bl = readPackedWordList(
                packFile, SmartNativeBridge.OFF_BLACKLIST_TXT, (int) SmartNativeBridge.LEN_BLACKLIST_TXT);
        ParsedWordList wl = readPackedWordList(
                packFile, SmartNativeBridge.OFF_WHITELIST_TXT, (int) SmartNativeBridge.LEN_WHITELIST_TXT);
        String userBlPath = new File(dir, "user_blacklist.bin").getAbsolutePath();
        String viHistPath = new File(dir, "UserHistoryDictionary.vi.dict").getAbsolutePath();
        String enHistPath = new File(dir, "UserHistoryDictionary.en.dict").getAbsolutePath();
        String packPath = packFile.getAbsolutePath();

        synchronized (ENGINE_LOCK) {
            NativeBackend b = sBackend;
            if (!b.ensureLoaded(bl.flatCodes, bl.lengths, bl.count, userBlPath, wl.flatCodes, wl.lengths, wl.count)) {
                return;
            }
            sUserBlacklistPath = userBlPath;
            sViHistPath = viHistPath;
            sEnHistPath = enHistPath;

            sDefaultProxPtr = buildStandardQwertyProximityLocked(b);

            sViMainPtr = b.openViMainDict(packPath);
            if (sViMainPtr != 0L) {
                sViSessionPtr = b.openSession("vi", sViMainPtr, SmartNativeBridge.LEN_MAIN_VI);
                sViAutoCorrSessionPtr = b.openSession("vi", sViMainPtr, SmartNativeBridge.LEN_MAIN_VI);
                sViSugCorrSessionPtr = b.openSession("vi", sViMainPtr, SmartNativeBridge.LEN_MAIN_VI);
            }
            sBaseCharViPtr = openSubDictWithSliceFallback(
                    b, packFile, dir, "base_char_vi.dict",
                    SmartNativeBridge.OFF_BASE_CHAR_VI, SmartNativeBridge.LEN_BASE_CHAR_VI);
            sEnMainPtr = openSubDictWithSliceFallback(
                    b, packFile, dir, "additional_en.dict",
                    SmartNativeBridge.OFF_ADDITIONAL_EN, SmartNativeBridge.LEN_ADDITIONAL_EN);
            if (sEnMainPtr != 0L) {
                sEnSessionPtr = b.openSession("en", sEnMainPtr, SmartNativeBridge.LEN_ADDITIONAL_EN);
                sEnAutoCorrSessionPtr = b.openSession("en", sEnMainPtr, SmartNativeBridge.LEN_ADDITIONAL_EN);
                sEnSugCorrSessionPtr = b.openSession("en", sEnMainPtr, SmartNativeBridge.LEN_ADDITIONAL_EN);
            }

            sViHistoryPtr = openOrCreateHistoryLocked(b, new File(viHistPath), "UserHistoryDictionary.vi", "vi");
            if (sViHistoryPtr != 0L) {
                sViHistSessionPtr = b.openSession("vi", sViHistoryPtr, 0L);
            }
            sEnHistoryPtr = openOrCreateHistoryLocked(b, new File(enHistPath), "UserHistoryDictionary.en", "en");
            if (sEnHistoryPtr != 0L) {
                sEnHistSessionPtr = b.openSession("en", sEnHistoryPtr, 0L);
            }
            sReady = (sViMainPtr != 0L || sEnMainPtr != 0L);
            if (sReady) {
                syncNativeVietOptionsLocked();
            }
        }
    }

    private static long openSubDictWithSliceFallback(
            NativeBackend b, File packFile, File dir, String sliceName, long offset, long length) {
        long ptr = b.openSubDict(packFile.getAbsolutePath(), offset, length);
        if (ptr != 0L) return ptr;
        try {
            File sliceFile = new File(dir, sliceName);
            if (!sliceFile.isFile() || sliceFile.length() != length) {
                File tmp = new File(dir, sliceName + ".tmp");
                RandomAccessFile raf = new RandomAccessFile(packFile, "r");
                try {
                    raf.seek(offset);
                    FileOutputStream out = new FileOutputStream(tmp);
                    try {
                        byte[] buf = new byte[32768];
                        long rem = length;
                        while (rem > 0) {
                            int n = raf.read(buf, 0, (int) Math.min(buf.length, rem));
                            if (n <= 0) break;
                            out.write(buf, 0, n);
                            rem -= n;
                        }
                        out.getFD().sync();
                    } finally {
                        out.close();
                    }
                } finally {
                    raf.close();
                }
                if (sliceFile.exists()) sliceFile.delete();
                tmp.renameTo(sliceFile);
            }
            return b.openSubDict(sliceFile.getAbsolutePath(), 0L, length);
        } catch (Throwable ignore) {
            return 0L;
        }
    }

    private static void copyFileAtomic(File src, File dst) {
        if (src == null || dst == null || !src.isFile()) return;
        File tmp = new File(dst.getParentFile(), dst.getName() + ".cpy");
        java.io.FileInputStream in = null;
        FileOutputStream out = null;
        try {
            in = new java.io.FileInputStream(src);
            out = new FileOutputStream(tmp);
            byte[] buf = new byte[16384];
            int r;
            while ((r = in.read(buf)) > 0) {
                out.write(buf, 0, r);
            }
            out.getFD().sync();
            out.close();
            out = null;
            in.close();
            in = null;
            if (dst.exists()) {
                dst.delete();
            }
            if (!tmp.renameTo(dst)) {
                tmp.delete();
            }
        } catch (Throwable ignore) {
            tmp.delete();
        } finally {
            try { if (out != null) out.close(); } catch (Throwable ignore) {}
            try { if (in != null) in.close(); } catch (Throwable ignore) {}
        }
    }

    private static void writeBytesAtomic(File dst, byte[] data) throws Exception {
        File parent = dst.getParentFile();
        if (parent != null && !parent.exists()) {
            parent.mkdirs();
        }
        File tmp = new File(parent, dst.getName() + ".wtmp");
        FileOutputStream out = new FileOutputStream(tmp);
        try {
            out.write(data);
            out.getFD().sync();
        } finally {
            out.close();
        }
        if (dst.isFile() && dst.length() > 0L) {
            copyFileAtomic(dst, new File(parent, dst.getName() + ".bak"));
            dst.delete();
        }
        if (!tmp.renameTo(dst)) {
            copyFileAtomic(tmp, dst);
            tmp.delete();
        }
    }

    // -------------------------------------------------------------------------------------------------
    // Personal (history) dictionaries are format 402: the native engine writes them as a DIRECTORY
    // "<name>/<name>.header|.trie|.freq|..." and not as one file. Every path helper below accepts both
    // that directory form and a plain file (mock backend / legacy), so learned words really reach disk.
    // -------------------------------------------------------------------------------------------------

    static final String DICT_PACK_MAGIC = "GBD1";

    private static byte[] readAllBytesCompat(File f) throws java.io.IOException {
        java.io.FileInputStream in = new java.io.FileInputStream(f);
        try {
            java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream((int) Math.max(16L, f.length()));
            byte[] buf = new byte[16384];
            int r;
            while ((r = in.read(buf)) > 0) bos.write(buf, 0, r);
            return bos.toByteArray();
        } finally {
            in.close();
        }
    }

    /** True when a usable dictionary exists at f (non-empty file, or directory holding its header). */
    static boolean isDictPresent(File f) {
        if (f == null) return false;
        if (f.isFile()) return f.length() > 0L;
        return f.isDirectory() && new File(f, f.getName() + ".header").isFile();
    }

    static long dictOpenLength(File f) {
        if (f == null) return 0L;
        long len = f.length();
        return len > 0L ? len : 4096L;
    }

    /** Deletes a dictionary file or directory (recursively). */
    static void deleteDictPath(File f) {
        if (f == null || !f.exists()) return;
        if (f.isDirectory()) {
            File[] kids = f.listFiles();
            if (kids != null) {
                for (int i = 0; i < kids.length; i++) deleteDictPath(kids[i]);
            }
        }
        f.delete();
    }

    /** Renames a dictionary; for the directory form the inner "<name>.*" files are renamed too. */
    static boolean renameDictPath(File src, File dst) {
        if (src == null || dst == null || !src.exists()) return false;
        if (dst.exists()) deleteDictPath(dst);
        if (src.isFile()) return src.renameTo(dst);
        String from = src.getName();
        String to = dst.getName();
        File[] kids = src.listFiles();
        if (kids != null) {
            for (int i = 0; i < kids.length; i++) {
                String n = kids[i].getName();
                if (kids[i].isFile() && n.startsWith(from)) {
                    kids[i].renameTo(new File(src, to + n.substring(from.length())));
                }
            }
        }
        return src.renameTo(dst);
    }

    /**
     * Serializes a dictionary for Backup: plain files are returned as is; the directory form becomes
     * "GBD1" + repeated [suffix length][suffix utf8][data length][data] with suffix = file name minus dir name.
     */
    static byte[] packDictPath(File f, int maxBytes) {
        if (f == null) return null;
        try {
            if (f.isFile()) {
                long len = f.length();
                if (len <= 0L || len > maxBytes) return null;
                return readAllBytesCompat(f);
            }
            if (!isDictPresent(f)) return null;
            java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
            java.io.DataOutputStream out = new java.io.DataOutputStream(bos);
            out.write(DICT_PACK_MAGIC.getBytes(StandardCharsets.US_ASCII));
            File[] kids = f.listFiles();
            if (kids == null) return null;
            Arrays.sort(kids);
            String base = f.getName();
            for (int i = 0; i < kids.length; i++) {
                String n = kids[i].getName();
                if (!kids[i].isFile() || !n.startsWith(base)) continue;
                byte[] data = readAllBytesCompat(kids[i]);
                byte[] suffix = n.substring(base.length()).getBytes(StandardCharsets.UTF_8);
                out.writeInt(suffix.length);
                out.write(suffix);
                out.writeInt(data.length);
                out.write(data);
                if (out.size() > maxBytes) return null;
            }
            out.flush();
            return bos.toByteArray();
        } catch (Throwable err) {
            return null;
        }
    }

    /** Writes a Backup payload (packed directory or legacy single file) to target, replacing it. */
    static boolean unpackDictPath(byte[] payload, File target) {
        if (payload == null || payload.length < 6 || target == null) return false;
        File parent = target.getParentFile();
        if (parent != null && !parent.exists()) parent.mkdirs();
        File stage = new File(parent, target.getName() + ".unpk");
        deleteDictPath(stage);
        try {
            if (!new String(payload, 0, 4, StandardCharsets.US_ASCII).equals(DICT_PACK_MAGIC)) {
                FileOutputStream fo = new FileOutputStream(stage);
                try {
                    fo.write(payload);
                    fo.getFD().sync();
                } finally {
                    fo.close();
                }
            } else {
                if (!stage.mkdirs()) return false;
                java.io.DataInputStream in = new java.io.DataInputStream(
                        new java.io.ByteArrayInputStream(payload, 4, payload.length - 4));
                String base = stage.getName();
                boolean sawHeader = false;
                while (in.available() > 0) {
                    int sl = in.readInt();
                    if (sl < 0 || sl > 256) return false;
                    byte[] sb = new byte[sl];
                    in.readFully(sb);
                    String suffix = new String(sb, StandardCharsets.UTF_8);
                    if (suffix.indexOf('/') >= 0 || suffix.indexOf('\\') >= 0 || suffix.contains("..")) return false;
                    int dl = in.readInt();
                    if (dl < 0 || dl > payload.length) return false;
                    byte[] data = new byte[dl];
                    in.readFully(data);
                    FileOutputStream fo = new FileOutputStream(new File(stage, base + suffix));
                    try {
                        fo.write(data);
                        fo.getFD().sync();
                    } finally {
                        fo.close();
                    }
                    if (".header".equals(suffix)) sawHeader = true;
                }
                if (!sawHeader) return false;
            }
            if (isDictPresent(target)) {
                File bak = new File(target.getAbsolutePath() + ".bak");
                if (!renameDictPath(target, bak)) deleteDictPath(target);
            } else {
                deleteDictPath(target);
            }
            return renameDictPath(stage, target);
        } catch (Throwable err) {
            return false;
        } finally {
            deleteDictPath(stage);
        }
    }

    private static boolean flushDictAtomicLocked(NativeBackend b, long dictPtr, String targetPath, boolean withGc) {
        if (b == null || dictPtr == 0L || targetPath == null || targetPath.isEmpty()) return false;
        File target = new File(targetPath);
        File parent = target.getParentFile();
        if (parent != null && !parent.exists()) {
            parent.mkdirs();
        }
        File tmp = new File(targetPath + ".tmp");
        // The native writer cannot overwrite an existing dictionary directory: always start from nothing.
        deleteDictPath(tmp);
        boolean ok = b.flushDict(dictPtr, tmp.getAbsolutePath(), withGc);
        if (!ok || !isDictPresent(tmp)) {
            deleteDictPath(tmp);
            return false;
        }
        // Rotate with renames (metadata-only) instead of copying the whole previous dictionary + fsync while
        // ENGINE_LOCK is held: the copy stalled key handling on the main thread every flush. The new file is
        // fsynced later, outside the lock (syncPendingHistoryFiles); until then the previous good version stays
        // in .bak, which openOrCreateHistoryLocked already restores from if the new file is invalid.
        if (isDictPresent(target)) {
            File bak = new File(targetPath + ".bak");
            if (!renameDictPath(target, bak)) {
                deleteDictPath(target);
            }
        } else {
            deleteDictPath(target);
        }
        if (!renameDictPath(tmp, target)) {
            deleteDictPath(tmp);
            return false;
        }
        boolean ok2 = isDictPresent(target);
        if (ok2) {
            synchronized (PENDING_SYNC) {
                PENDING_SYNC.add(target.getAbsolutePath());
            }
        }
        return ok2;
    }

    private static final java.util.LinkedHashSet<String> PENDING_SYNC = new java.util.LinkedHashSet<String>();

    /** fsyncs dictionaries written by flushDictAtomicLocked. Must be called WITHOUT holding ENGINE_LOCK. */
    static void syncPendingHistoryFiles() {
        String[] paths;
        synchronized (PENDING_SYNC) {
            if (PENDING_SYNC.isEmpty()) return;
            paths = PENDING_SYNC.toArray(new String[0]);
            PENDING_SYNC.clear();
        }
        for (int i = 0; i < paths.length; i++) {
            java.io.RandomAccessFile raf = null;
            try {
                File f = new File(paths[i]);
                File[] list = f.isDirectory() ? f.listFiles() : new File[]{f};
                if (list == null) continue;
                for (int k = 0; k < list.length; k++) {
                    if (!list[k].isFile()) continue;
                    raf = new java.io.RandomAccessFile(list[k], "rw");
                    raf.getFD().sync();
                    raf.close();
                    raf = null;
                }
            } catch (Throwable ignore) {
            } finally {
                try { if (raf != null) raf.close(); } catch (Throwable ignore) {}
            }
        }
    }

    private static long openValidHistoryLocked(NativeBackend b, File f) {
        if (!isDictPresent(f)) return 0L;
        long ptr = b.openUpdatableDict(f.getAbsolutePath(), dictOpenLength(f));
        if (ptr == 0L) return 0L;
        if (b.getFormatVersion(ptr) == 402 && !b.isCorrupted(ptr)) return ptr;
        b.closeDict(ptr);
        return 0L;
    }

    private static long openOrCreateHistoryLocked(NativeBackend b, File file, String name, String locale) {
        long ptr = openValidHistoryLocked(b, file);
        if (ptr != 0L) return ptr;
        // Fall back to the previous good version, then to a leftover staging copy written by builds whose
        // flush never got past the ".tmp" stage (that is where their learned words still sit on disk).
        String[] fallbacks = {".bak", ".tmp"};
        for (int i = 0; i < fallbacks.length; i++) {
            File alt = new File(file.getAbsolutePath() + fallbacks[i]);
            long probe = openValidHistoryLocked(b, alt);
            if (probe == 0L) continue;
            b.closeDict(probe);
            deleteDictPath(file);
            if (renameDictPath(alt, file)) {
                long restored = openValidHistoryLocked(b, file);
                if (restored != 0L) return restored;
            }
        }
        long nowSec = Math.max(1L, System.currentTimeMillis() / 1000L);
        long memPtr = b.createMemoryHistoryDict(name, locale, nowSec);
        if (memPtr != 0L) {
            flushDictAtomicLocked(b, memPtr, file.getAbsolutePath(), false);
        }
        return memPtr;
    }

    private static final class ParsedWordList {
        final int[] flatCodes;
        final int[] lengths;
        final int count;

        ParsedWordList(int[] flatCodes, int[] lengths, int count) {
            this.flatCodes = flatCodes;
            this.lengths = lengths;
            this.count = count;
        }
    }

    private static ParsedWordList readPackedWordList(File packFile, long offset, int length) {
        if (length <= 0 || !packFile.isFile()) {
            return new ParsedWordList(EMPTY_INT, EMPTY_INT, 0);
        }
        try {
            byte[] raw = new byte[length];
            RandomAccessFile raf = new RandomAccessFile(packFile, "r");
            try {
                raf.seek(offset);
                raf.readFully(raw);
            } finally {
                raf.close();
            }
            String txt = new String(raw, StandardCharsets.UTF_8);
            String[] lines = txt.split("\\r?\\n");
            ArrayList<int[]> words = new ArrayList<int[]>(lines.length);
            int totalCps = 0;
            for (int i = 0; i < lines.length; i++) {
                String w = lines[i].trim();
                if (w.isEmpty() || w.startsWith("#")) continue;
                int[] cps = stringToCodePoints(w.toLowerCase(Locale.ROOT));
                if (cps.length > 0 && cps.length <= MAX_WORD_LEN) {
                    words.add(cps);
                    totalCps += cps.length;
                }
            }
            int[] flat = new int[totalCps];
            int[] lens = new int[words.size()];
            int pos = 0;
            for (int i = 0; i < words.size(); i++) {
                int[] cps = words.get(i);
                System.arraycopy(cps, 0, flat, pos, cps.length);
                lens[i] = cps.length;
                pos += cps.length;
            }
            return new ParsedWordList(flat, lens, words.size());
        } catch (Throwable ignore) {
            return new ParsedWordList(EMPTY_INT, EMPTY_INT, 0);
        }
    }

    public static boolean isReady() {
        return sReady;
    }

    private static long buildStandardQwertyProximityLocked(NativeBackend b) {
        Arrays.fill(sDefaultKeyCenterX, 0);
        Arrays.fill(sDefaultKeyCenterY, 0);
        Arrays.fill(sLiveKeyCenterX, 0);
        Arrays.fill(sLiveKeyCenterY, 0);
        sLiveCenterĐX = 0;
        sLiveCenterĐY = 0;

        final int kbW = 1080;
        final int kbH = 800;
        final int rowH = 190;
        final String row0 = "qwertyuiop";
        final String row1 = "asdfghjkl";
        final String row2 = "zxcvbnm";
        final int keyCount = row0.length() + row1.length() + row2.length() + 1; // 27 keys incl. Space

        int[] kx = new int[keyCount];
        int[] ky = new int[keyCount];
        int[] kw = new int[keyCount];
        int[] kh = new int[keyCount];
        int[] kc = new int[keyCount];
        int idx = 0;

        int w0 = kbW / 10; // 108
        for (int i = 0; i < row0.length(); i++) {
            char c = row0.charAt(i);
            kx[idx] = i * w0;
            ky[idx] = 10;
            kw[idx] = w0;
            kh[idx] = rowH;
            kc[idx] = c;
            sDefaultKeyCenterX[c] = kx[idx] + w0 / 2;
            sDefaultKeyCenterY[c] = ky[idx] + rowH / 2;
            idx++;
        }
        for (int i = 0; i < row1.length(); i++) {
            char c = row1.charAt(i);
            kx[idx] = 54 + i * w0;
            ky[idx] = 210;
            kw[idx] = w0;
            kh[idx] = rowH;
            kc[idx] = c;
            sDefaultKeyCenterX[c] = kx[idx] + w0 / 2;
            sDefaultKeyCenterY[c] = ky[idx] + rowH / 2;
            idx++;
        }
        for (int i = 0; i < row2.length(); i++) {
            char c = row2.charAt(i);
            kx[idx] = 162 + i * w0;
            ky[idx] = 410;
            kw[idx] = w0;
            kh[idx] = rowH;
            kc[idx] = c;
            sDefaultKeyCenterX[c] = kx[idx] + w0 / 2;
            sDefaultKeyCenterY[c] = ky[idx] + rowH / 2;
            idx++;
        }
        // Spacebar (code 32)
        kx[idx] = 270;
        ky[idx] = 610;
        kw[idx] = 540;
        kh[idx] = 180;
        kc[idx] = ' ';
        sDefaultKeyCenterX[' '] = 540;
        sDefaultKeyCenterY[' '] = 700;

        int[] grid = buildProximityGrid(kbW, kbH, GRID_W, GRID_H, kx, ky, kw, kh, kc);
        return b.createProximity("vi", kbW, kbH, GRID_W, GRID_H, w0, rowH, grid, keyCount, kx, ky, kw, kh, kc);
    }

    private static void lookupKeyCenterLocked(int lowerCode, int[] outXY) {
        if (lowerCode == '\u0111') {
            if (sLiveCenterĐX > 0 || sLiveCenterĐY > 0) {
                outXY[0] = sLiveCenterĐX;
                outXY[1] = sLiveCenterĐY;
                return;
            }
            lowerCode = 'd';
        }
        int base = baseAsciiForChar(lowerCode);
        if (base >= 0 && base < 128) {
            if (sLiveKeyCenterX[base] > 0 || sLiveKeyCenterY[base] > 0) {
                outXY[0] = sLiveKeyCenterX[base];
                outXY[1] = sLiveKeyCenterY[base];
                return;
            }
            if (sDefaultKeyCenterX[base] > 0 || sDefaultKeyCenterY[base] > 0) {
                outXY[0] = sDefaultKeyCenterX[base];
                outXY[1] = sDefaultKeyCenterY[base];
                return;
            }
        }
        outXY[0] = 540;
        outXY[1] = 300;
    }

    private static int baseAsciiForChar(int cp) {
        int low = Character.toLowerCase(cp);
        if ((low >= 'a' && low <= 'z') || low == ' ') {
            return low;
        }
        switch (low) {
            case '\u00e0': case '\u00e1': case '\u1ea3': case '\u00e3': case '\u1ea1':
            case '\u0103': case '\u1eb1': case '\u1eaf': case '\u1eb3': case '\u1eb5': case '\u1eb7':
            case '\u00e2': case '\u1ea7': case '\u1ea5': case '\u1ea9': case '\u1eab': case '\u1ead':
                return 'a';
            case '\u00e8': case '\u00e9': case '\u1ebb': case '\u1ebd': case '\u1eb9':
            case '\u00ea': case '\u1ec1': case '\u1ebf': case '\u1ec3': case '\u1ec5': case '\u1ec7':
                return 'e';
            case '\u00ec': case '\u00ed': case '\u1ec9': case '\u0129': case '\u1ecb':
                return 'i';
            case '\u00f2': case '\u00f3': case '\u1ecf': case '\u00f5': case '\u1ecd':
            case '\u00f4': case '\u1ed3': case '\u1ed1': case '\u1ed5': case '\u1ed7': case '\u1ed9':
            case '\u01a1': case '\u1edd': case '\u1edb': case '\u1edf': case '\u1ee1': case '\u1ee3':
                return 'o';
            case '\u00f9': case '\u00fa': case '\u1ee7': case '\u0169': case '\u1ee5':
            case '\u01b0': case '\u1eeb': case '\u1ee9': case '\u1eed': case '\u1eef': case '\u1ef1':
                return 'u';
            case '\u1ef3': case '\u00fd': case '\u1ef7': case '\u1ef9': case '\u1ef5':
                return 'y';
            case '\u0111':
                return 'd';
            default:
                return (low >= 0 && low < 128) ? low : 'a';
        }
    }

    public static void updateProximityFromInputView(View inputView, int lang) {
        if (!sReady || inputView == null) return;
        int kbW = inputView.getWidth();
        int kbH = inputView.getHeight();
        if (kbW <= 0 || kbH <= 0) return;

        View scanRoot = inputView;
        try {
            View body = inputView.findViewById(ID_BODY_HOLDER);
            if (body != null && body.getVisibility() == View.VISIBLE && body.getWidth() > 0 && body.getHeight() > 0) {
                scanRoot = body;
            }
        } catch (Throwable ignore) {}

        ArrayList<View> keyViews = new ArrayList<View>(44);
        collectBodySoftKeyViews(scanRoot, keyViews, 0);
        int n = keyViews.size();
        if (n < 10) return;

        float[] keyScale = new float[2];
        BramsPrefs.computeContainerScale(keyViews.get(0), inputView, keyScale);
        int[] relXY = new int[2];
        int[] rootLoc = null;
        int[] keyLoc = null;

        int[] kx = new int[MAX_PROXIMITY_KEYS];
        int[] ky = new int[MAX_PROXIMITY_KEYS];
        int[] kw = new int[MAX_PROXIMITY_KEYS];
        int[] kh = new int[MAX_PROXIMITY_KEYS];
        int[] kc = new int[MAX_PROXIMITY_KEYS];
        int count = 0;
        int letterCount = 0;
        int sumLetterW = 0;
        int sumLetterH = 0;
        int geomHash = (kbW * 31 + kbH) * 31 + lang;

        for (int i = 0; i < n; i++) {
            View kv = keyViews.get(i);
            int w = Math.round(kv.getWidth() * keyScale[0]);
            int h = Math.round(kv.getHeight() * keyScale[1]);
            if (w <= 4 || h <= 4) continue;
            int code = extractKeyPrimaryCode(kv);
            if (code <= 0) continue;

            int left;
            int top;
            if (computeDescendantOffsetInRoot(kv, inputView, relXY)) {
                left = Math.max(0, relXY[0]);
                top = Math.max(0, relXY[1]);
            } else {
                if (rootLoc == null) {
                    rootLoc = new int[2];
                    keyLoc = new int[2];
                    inputView.getLocationOnScreen(rootLoc);
                }
                kv.getLocationOnScreen(keyLoc);
                left = Math.max(0, keyLoc[0] - rootLoc[0]);
                top = Math.max(0, keyLoc[1] - rootLoc[1]);
            }

            // Deduplicate if Gboard retains a duplicate SoftKeyView for the same character
            int existingIdx = -1;
            for (int j = 0; j < count; j++) {
                if (kc[j] == code) {
                    existingIdx = j;
                    break;
                }
            }
            if (existingIdx >= 0) {
                if (w * h > kw[existingIdx] * kh[existingIdx]) {
                    kx[existingIdx] = left;
                    ky[existingIdx] = top;
                    kw[existingIdx] = w;
                    kh[existingIdx] = h;
                }
                continue;
            }
            if (count >= MAX_PROXIMITY_KEYS) break;

            kx[count] = left;
            ky[count] = top;
            kw[count] = w;
            kh[count] = h;
            kc[count] = code;
            if (code != ' ') {
                sumLetterW += w;
                sumLetterH += h;
                letterCount++;
            }
            geomHash = ((geomHash * 31 + code) * 31 + left) * 31 + top;
            count++;
        }
        if (letterCount < 10) return;

        synchronized (ENGINE_LOCK) {
            if (sProxPtr != 0L && sProxW == kbW && sProxH == kbH && sProxSig == geomHash) {
                return;
            }
            // Never swap the proximity map under a live correction session (e.g. shift state flipping after
            // the first capital letter): the session keeps the old native pointer until the word is committed.
            if (sProxPtr != 0L && shouldDeferProximityRebuildPure(sActiveAutoCorrPtr != 0L, sComposedBuf.length())) {
                return;
            }
        }

        kx = Arrays.copyOf(kx, count);
        ky = Arrays.copyOf(ky, count);
        kw = Arrays.copyOf(kw, count);
        kh = Arrays.copyOf(kh, count);
        kc = Arrays.copyOf(kc, count);
        int commonW = Math.max(1, sumLetterW / letterCount);
        int commonH = Math.max(1, sumLetterH / letterCount);
        int[] gridChars = buildProximityGrid(kbW, kbH, GRID_W, GRID_H, kx, ky, kw, kh, kc);

        synchronized (ENGINE_LOCK) {
            long newProx = sBackend.createProximity(
                    lang == LANG_VI ? "vi" : "en",
                    kbW, kbH, GRID_W, GRID_H, commonW, commonH,
                    gridChars, count, kx, ky, kw, kh, kc);
            if (newProx == 0L) {
                return;
            }
            if (sProxPtr != 0L) {
                sBackend.releaseProximity(sProxPtr);
            }
            sProxPtr = newProx;
            sProxW = kbW;
            sProxH = kbH;
            sProxSig = geomHash;
            Arrays.fill(sLiveKeyCenterX, 0);
            Arrays.fill(sLiveKeyCenterY, 0);
            sLiveCenterĐX = 0;
            sLiveCenterĐY = 0;
            for (int i = 0; i < count; i++) {
                int c = kc[i];
                int cx = kx[i] + kw[i] / 2;
                int cy = ky[i] + kh[i] / 2;
                if (c >= 0 && c < 128) {
                    sLiveKeyCenterX[c] = cx;
                    sLiveKeyCenterY[c] = cy;
                } else if (c == '\u0111') {
                    sLiveCenterĐX = cx;
                    sLiveCenterĐY = cy;
                }
            }
        }
    }

    private static boolean computeDescendantOffsetInRoot(View child, View root, int[] outXY) {
        float x = 0f;
        float y = 0f;
        View cur = child;
        int guard = 0;
        while (cur != null && cur != root && guard++ < 24) {
            if (BramsPrefs.isScaledKeyContainer(cur)) {
                x = BramsPrefs.scaleAboutPivot(x, cur.getPivotX(), cur.getScaleX());
                y = BramsPrefs.scaleAboutPivot(y, cur.getPivotY(), cur.getScaleY());
            }
            x += cur.getLeft() + cur.getTranslationX();
            y += cur.getTop() + cur.getTranslationY();
            android.view.ViewParent p = cur.getParent();
            if (!(p instanceof View)) {
                return false;
            }
            View pv = (View) p;
            x -= pv.getScrollX();
            y -= pv.getScrollY();
            cur = pv;
        }
        if (cur == root) {
            outXY[0] = Math.round(x);
            outXY[1] = Math.round(y);
            return true;
        }
        return false;
    }

    private static void collectBodySoftKeyViews(View v, ArrayList<View> out, int depth) {
        if (v == null || depth > 12 || v.getVisibility() != View.VISIBLE || v.getAlpha() <= 0.02f) {
            return;
        }
        if (BramsPrefs.isSoftKeyView(v) || v.getClass().getName().endsWith("SoftKeyView")) {
            if (!BramsPrefs.inHeader(v) && !BramsPrefs.isCandidate(v)) {
                out.add(v);
            }
            return;
        }
        if (v instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) v;
            for (int i = 0, c = vg.getChildCount(); i < c; i++) {
                collectBodySoftKeyViews(vg.getChildAt(i), out, depth + 1);
            }
        }
    }

    private static int extractKeyPrimaryCode(View kv) {
        Object skd = BramsPrefs.extractSoftKeyDef(kv);
        String payload = GBramsEnginePrefs.extractFirstPressPayloadFast(skd);
        int keycode = GBramsEnginePrefs.extractFirstPressKeycodeFast(skd);
        if (keycode == 62 /* KEYCODE_SPACE */ || " ".equals(payload)) {
            return ' ';
        }
        if (payload != null && payload.length() == 1) {
            char c = Character.toLowerCase(payload.charAt(0));
            if ((c >= 'a' && c <= 'z') || c == '\u0111') {
                return c;
            }
        }
        android.widget.TextView tv = BramsPrefs.findMainText(kv);
        if (tv != null && tv.getText() != null && tv.getText().length() == 1) {
            char c = Character.toLowerCase(tv.getText().charAt(0));
            if ((c >= 'a' && c <= 'z') || c == '\u0111') {
                return c;
            }
        }
        if ("space".equals(BramsPrefs.classifyKeyKind(kv))) {
            return ' ';
        }
        return 0;
    }

    public static int[] buildProximityGrid(
            int kbW, int kbH, int gridW, int gridH,
            int[] keyX, int[] keyY, int[] keyW, int[] keyH, int[] keyCodes) {
        int[] grid = new int[gridW * gridH * MAX_PROX_CHARS];
        Arrays.fill(grid, -1);
        if (kbW <= 0 || kbH <= 0 || keyCodes == null || keyCodes.length == 0) {
            return grid;
        }
        int keyCount = keyCodes.length;
        int sumW = 0;
        int sumH = 0;
        int nonSpaceCount = 0;
        for (int i = 0; i < keyCount; i++) {
            if (keyCodes[i] != ' ') {
                sumW += keyW[i];
                sumH += keyH[i];
                nonSpaceCount++;
            }
        }
        float avgW = nonSpaceCount > 0 ? (sumW / (float) nonSpaceCount) : (kbW / 10f);
        float avgH = nonSpaceCount > 0 ? (sumH / (float) nonSpaceCount) : (kbH / 4f);
        float radius = 1.75f * Math.max(avgW, avgH);
        float radiusSq = radius * radius;
        float cellW = kbW / (float) gridW;
        float cellH = kbH / (float) gridH;

        int[] candCodes = new int[keyCount];
        float[] candDistSq = new float[keyCount];

        for (int gy = 0; gy < gridH; gy++) {
            float cy = (gy + 0.5f) * cellH;
            for (int gx = 0; gx < gridW; gx++) {
                float cx = (gx + 0.5f) * cellW;
                int base = (gy * gridW + gx) * MAX_PROX_CHARS;
                int found = 0;
                for (int k = 0; k < keyCount; k++) {
                    float left = keyX[k];
                    float right = left + keyW[k];
                    float top = keyY[k];
                    float bottom = top + keyH[k];
                    float dx = cx < left ? (left - cx) : (cx > right ? (cx - right) : 0f);
                    float dy = cy < top ? (top - cy) : (cy > bottom ? (cy - bottom) : 0f);
                    float d2 = dx * dx + dy * dy;
                    if (d2 <= radiusSq) {
                        int ins = found;
                        while (ins > 0 && d2 < candDistSq[ins - 1]) {
                            candCodes[ins] = candCodes[ins - 1];
                            candDistSq[ins] = candDistSq[ins - 1];
                            ins--;
                        }
                        candCodes[ins] = keyCodes[k];
                        candDistSq[ins] = d2;
                        found++;
                    }
                }
                int lim = Math.min(found, MAX_PROX_CHARS);
                for (int s = 0; s < lim; s++) {
                    grid[base + s] = candCodes[s];
                }
            }
        }
        return grid;
    }

    // =========================================================================
    // LIVE NATIVE VIETIME COMPOSING, SUGGESTIONS & AUTO-CORRECTION
    // =========================================================================

    public static boolean isComposing() {
        synchronized (ENGINE_LOCK) {
            return sComposedBuf.length() > 0;
        }
    }

    public static String getCurrentComposedText() {
        synchronized (ENGINE_LOCK) {
            return sComposedBuf.toString();
        }
    }

    public static String getCurrentRawText() {
        synchronized (ENGINE_LOCK) {
            return sRawBuf.toString();
        }
    }

    public static boolean isComposingCharForLang(Context ctx, int lang, char ch) {
        if (ch == 0) return false;
        if (lang == LANG_VI) {
            if ((ch >= 'a' && ch <= 'z') || (ch >= 'A' && ch <= 'Z')
                    || ch == '\u0111' || ch == '\u0110'
                    || (ch >= '\u00c0' && ch <= '\u1ef9')) {
                return true;
            }
            if (ch >= '0' && ch <= '9' && getViInputMethod(ctx != null ? ctx : sAppCtx) == METHOD_VNI) {
                return isComposing() || hasPendingRecompose();
            }
            return false;
        }
        if ((ch >= 'a' && ch <= 'z') || (ch >= 'A' && ch <= 'Z')) {
            return true;
        }
        return ch == '\'' && isComposing();
    }

    public static void resetComposingState() {
        synchronized (ENGINE_LOCK) {
            resetComposingStateLocked();
        }
    }

    private static void resetComposingStateLocked() {
        if (sReady) {
            sBackend.vietReset();
        }
        destroyActiveAutoCorrLocked();
        sComposedBuf.setLength(0);
        sRawBuf.setLength(0);
        sOrigRawBuf.setLength(0);
        sHadKeyCorrection = false;
        sActiveAbbrevComposed = false;
        sTelexEscapeLockPos = -1;
        sPendingRecompose = null;
        sRecomposedTrailingSpace = false;
        sTouchLen = 0;
        sBsLen = 0;
        sHasBsHistory = false;
    }

    public static void clearPendingRevert() {
        synchronized (ENGINE_LOCK) {
            sPendingRevert = null;
        }
    }

    public static void clearPendingRecompose() {
        synchronized (ENGINE_LOCK) {
            sPendingRecompose = null;
        }
    }

    public static boolean hasPendingRecompose() {
        synchronized (ENGINE_LOCK) {
            return sPendingRecompose != null;
        }
    }

    public static boolean consumeRecomposedTrailingSpaceFlag() {
        synchronized (ENGINE_LOCK) {
            boolean v = sRecomposedTrailingSpace;
            sRecomposedTrailingSpace = false;
            return v;
        }
    }

    private static boolean isViOrAsciiLetter(char c) {
        return (c >= 'a' && c <= 'z')
                || (c >= 'A' && c <= 'Z')
                || c == '\u0111' || c == '\u0110'
                || (c >= '\u00c0' && c <= '\u1ef9');
    }

    private static boolean isTokenGlueBoundaryChar(char c, CharSequence text, int idx, boolean isAfter) {
        if (Character.isDigit(c) || c == '@' || c == '/' || c == ':' || c == '_' || c == '-') {
            return true;
        }
        if (c == '.') {
            if (isAfter) {
                return idx + 1 < text.length() && Character.isLetterOrDigit(text.charAt(idx + 1));
            }
            return idx > 0 && Character.isLetterOrDigit(text.charAt(idx - 1));
        }
        return false;
    }

    private static final String[] VALID_VI_ONSETS = new String[]{
        "ngh", "ng", "nh", "ch", "gh", "gi", "kh", "ph", "qu", "th", "tr",
        "b", "c", "d", "g", "h", "k", "l", "m", "n", "p", "r", "s", "t", "v", "x", ""
    };
    private static final String[] VALID_VI_NUCLEI = new String[]{
        "oai", "oao", "oay", "oeo", "uay", "uya", "uye", "uyu", "ieu", "yeu", "uoi", "uou",
        "ai", "ao", "au", "ay", "eo", "eu", "ia", "ie", "iu", "oa", "oe", "oi", "oo",
        "ua", "ue", "ui", "uo", "uu", "uy", "ye",
        "a", "e", "i", "o", "u", "y"
    };
    private static final String[] VALID_VI_CODAS = new String[]{
        "ng", "nh", "ch", "c", "m", "n", "p", "t", ""
    };

    public static String stripVietnameseAccents(String s) {
        if (s == null || s.isEmpty()) return "";
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0, n = s.length(); i < n; ) {
            int cp = s.codePointAt(i);
            i += Character.charCount(cp);
            int low = Character.toLowerCase(cp);
            if ((low >= '0' && low <= '9') || low == ' ' || low == '\'' || low == '-') {
                sb.append((char) low);
            } else {
                int base = baseAsciiForChar(low);
                sb.appendCodePoint((base >= 'a' && base <= 'z') ? base : low);
            }
        }
        return sb.toString();
    }

    private static String stripViDiacriticsLower(String s) {
        if (s == null || s.isEmpty()) return "";
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0, n = s.length(); i < n; ) {
            int cp = s.codePointAt(i);
            i += Character.charCount(cp);
            int base = baseAsciiForChar(cp);
            if (base >= 'a' && base <= 'z') {
                sb.append((char) base);
            } else {
                return "";
            }
        }
        return sb.toString();
    }

    private static boolean isValidSingleViBaseSyllable(String lowerAscii) {
        if (lowerAscii == null) return false;
        int len = lowerAscii.length();
        if (len < 1 || len > 7) return false;
        for (int i = 0; i < len; i++) {
            char c = lowerAscii.charAt(i);
            if (c < 'a' || c > 'z' || c == 'f' || c == 'j' || c == 'w' || c == 'z') {
                return false;
            }
        }
        if ("gi".equals(lowerAscii)) return true;
        for (int oi = 0; oi < VALID_VI_ONSETS.length; oi++) {
            String onset = VALID_VI_ONSETS[oi];
            if (!lowerAscii.startsWith(onset)) continue;
            String rem = lowerAscii.substring(onset.length());
            for (int ni = 0; ni < VALID_VI_NUCLEI.length; ni++) {
                String nuc = VALID_VI_NUCLEI[ni];
                if (!rem.startsWith(nuc)) continue;
                String tail = rem.substring(nuc.length());
                for (int ci = 0; ci < VALID_VI_CODAS.length; ci++) {
                    if (tail.equals(VALID_VI_CODAS[ci])) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static boolean isValidViSyllablePrefix(String lowerAscii) {
        if (lowerAscii == null) return false;
        int len = lowerAscii.length();
        if (len < 1 || len > 7) return false;
        for (int i = 0; i < len; i++) {
            char c = lowerAscii.charAt(i);
            if (c < 'a' || c > 'z' || c == 'f' || c == 'j' || c == 'w' || c == 'z') {
                return false;
            }
        }
        if (isValidSingleViBaseSyllable(lowerAscii)) return true;
        for (int oi = 0; oi < VALID_VI_ONSETS.length; oi++) {
            String onset = VALID_VI_ONSETS[oi];
            if (!onset.isEmpty() && onset.startsWith(lowerAscii)) {
                return true;
            }
            if (!lowerAscii.startsWith(onset)) continue;
            String rem = lowerAscii.substring(onset.length());
            if (rem.isEmpty()) return true;
            for (int ni = 0; ni < VALID_VI_NUCLEI.length; ni++) {
                String nuc = VALID_VI_NUCLEI[ni];
                if (nuc.startsWith(rem)) {
                    return true;
                }
                if (!rem.startsWith(nuc)) continue;
                String tail = rem.substring(nuc.length());
                for (int ci = 0; ci < VALID_VI_CODAS.length; ci++) {
                    String coda = VALID_VI_CODAS[ci];
                    if (!coda.isEmpty() && coda.startsWith(tail)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static boolean isEligibleViSyllableForRecomposeLocked(String word, boolean cursorAtWordEnd) {
        if (word == null || word.isEmpty() || word.length() > 8) return false;
        String baseLower = stripViDiacriticsLower(word);
        if (baseLower.isEmpty()) {
            return false;
        }
        if (hasVietnameseDiacritic(word)) {
            return true;
        }
        if (isValidSingleViBaseSyllable(baseLower)) {
            return true;
        }
        return cursorAtWordEnd && isValidViSyllablePrefix(baseLower);
    }

    /**
     * Gate 1 (synchronous post-Backspace re-attach): computes surrounding text immediately
     * after deleting 1 codePoint before a collapsed cursor and arms re-composition at 0ms
     * without waiting for asynchronous Android onUpdateSelection IPC.
     */
    public static boolean armRecomposeAfterBackspace(CharSequence surroundingBeforeDelete, int selStart, int selEnd) {
        synchronized (ENGINE_LOCK) {
            sPendingRecompose = null;
            if (!sReady || surroundingBeforeDelete == null || selStart != selEnd
                    || selStart < 1 || selStart > surroundingBeforeDelete.length()) {
                return false;
            }
            int cp = Character.codePointBefore(surroundingBeforeDelete, selStart);
            int delChars = Character.charCount(cp);
            int newCursor = selStart - delChars;
            if (newCursor < 1) {
                return false;
            }
            StringBuilder postDel = new StringBuilder(surroundingBeforeDelete.length() - delChars);
            postDel.append(surroundingBeforeDelete, 0, newCursor);
            postDel.append(surroundingBeforeDelete, selEnd, surroundingBeforeDelete.length());
            return armRecomposeOnSelection(postDel, newCursor, newCursor);
        }
    }

    /**
     * Arms lazy Vietnamese syllable re-composition when the user places a collapsed cursor
     * at the end or middle of a committed Vietnamese syllable (without mutating the editor yet).
     */
    public static boolean armRecomposeOnSelection(CharSequence surrounding, int selStart, int selEnd) {
        synchronized (ENGINE_LOCK) {
            sPendingRecompose = null;
            if (!sReady || surrounding == null || selStart != selEnd || selStart < 1 || selStart > surrounding.length()) {
                return false;
            }
            int len = surrounding.length();
            int ws = selStart;
            while (ws > 0 && isViOrAsciiLetter(surrounding.charAt(ws - 1))) {
                ws--;
            }
            int beforeLen = selStart - ws;
            if (beforeLen < 1 || beforeLen > 8) {
                return false;
            }
            int we = selEnd;
            while (we < len && isViOrAsciiLetter(surrounding.charAt(we))) {
                we++;
            }
            int afterLen = we - selEnd;
            if (beforeLen + afterLen > 8) {
                return false;
            }
            if (ws > 0 && isTokenGlueBoundaryChar(surrounding.charAt(ws - 1), surrounding, ws - 1, false)) {
                return false;
            }
            if (we < len && isTokenGlueBoundaryChar(surrounding.charAt(we), surrounding, we, true)) {
                return false;
            }
            String word = surrounding.subSequence(ws, we).toString();
            if (!isEligibleViSyllableForRecomposeLocked(word, afterLen == 0)) {
                return false;
            }
            String beforeWord = surrounding.subSequence(0, ws).toString();
            boolean spaceAfter = (we < len && surrounding.charAt(we) == ' ');
            sPendingRecompose = new PendingRecompose(word, beforeLen, afterLen, beforeWord, spaceAfter);
            return true;
        }
    }

    private static char viToneKeyForChar(char lowerCh, boolean vni) {
        switch (lowerCh) {
            case '\u00e1': case '\u1eaf': case '\u1ea5': case '\u00e9': case '\u1ebf': case '\u00ed':
            case '\u00f3': case '\u1ed1': case '\u1edb': case '\u00fa': case '\u1ee9': case '\u00fd':
                return vni ? '1' : 's';
            case '\u00e0': case '\u1eb1': case '\u1ea7': case '\u00e8': case '\u1ec1': case '\u00ec':
            case '\u00f2': case '\u1ed3': case '\u1edd': case '\u00f9': case '\u1eeb': case '\u1ef3':
                return vni ? '2' : 'f';
            case '\u1ea3': case '\u1eb3': case '\u1ea9': case '\u1ebb': case '\u1ec3': case '\u1ec9':
            case '\u1ecf': case '\u1ed5': case '\u1edf': case '\u1ee7': case '\u1eed': case '\u1ef7':
                return vni ? '3' : 'r';
            case '\u00e3': case '\u1eb5': case '\u1eab': case '\u1ebd': case '\u1ec5': case '\u0129':
            case '\u00f5': case '\u1ed7': case '\u1ee1': case '\u0169': case '\u1eef': case '\u1ef9':
                return vni ? '4' : 'x';
            case '\u1ea1': case '\u1eb7': case '\u1ead': case '\u1eb9': case '\u1ec7': case '\u1ecb':
            case '\u1ecd': case '\u1ed9': case '\u1ee3': case '\u1ee5': case '\u1ef1': case '\u1ef5':
                return vni ? '5' : 'j';
            default:
                return 0;
        }
    }

    private static String viShapeSuffixForChar(char lowerCh, boolean vni, boolean skipUhornBeforeOhorn) {
        switch (lowerCh) {
            case '\u0103': case '\u1eb1': case '\u1eaf': case '\u1eb3': case '\u1eb5': case '\u1eb7':
                return vni ? "8" : "w";
            case '\u00e2': case '\u1ea7': case '\u1ea5': case '\u1ea9': case '\u1eab': case '\u1ead':
                return vni ? "6" : "a";
            case '\u00ea': case '\u1ec1': case '\u1ebf': case '\u1ec3': case '\u1ec5': case '\u1ec7':
                return vni ? "6" : "e";
            case '\u00f4': case '\u1ed3': case '\u1ed1': case '\u1ed5': case '\u1ed7': case '\u1ed9':
                return vni ? "6" : "o";
            case '\u01a1': case '\u1edd': case '\u1edb': case '\u1edf': case '\u1ee1': case '\u1ee3':
                return vni ? "7" : "w";
            case '\u01b0': case '\u1eeb': case '\u1ee9': case '\u1eed': case '\u1eef': case '\u1ef1':
                return (!vni && skipUhornBeforeOhorn) ? "" : (vni ? "7" : "w");
            case '\u0111':
                return vni ? "9" : "d";
            default:
                return "";
        }
    }

    private static boolean isUhornChar(char lowerCh) {
        return lowerCh == '\u01b0' || lowerCh == '\u1eeb' || lowerCh == '\u1ee9'
                || lowerCh == '\u1eed' || lowerCh == '\u1eef' || lowerCh == '\u1ef1';
    }

    private static boolean isOhornChar(char lowerCh) {
        return lowerCh == '\u01a1' || lowerCh == '\u1edd' || lowerCh == '\u1edb'
                || lowerCh == '\u1edf' || lowerCh == '\u1ee1' || lowerCh == '\u1ee3';
    }

    private static String decomposeSyllableForVietIme(String word, int methodId) {
        boolean vni = (methodId == METHOD_VNI);
        StringBuilder sb = new StringBuilder(word.length() + 4);
        char toneKey = 0;
        int n = word.length();
        for (int i = 0; i < n; i++) {
            char orig = word.charAt(i);
            char low = Character.toLowerCase(orig);
            boolean upper = Character.isUpperCase(orig);
            char base = (char) baseAsciiForChar(low);
            char casedBase = upper ? Character.toUpperCase(base) : base;
            boolean nextIsOhorn = (i + 1 < n) && isUhornChar(low) && isOhornChar(Character.toLowerCase(word.charAt(i + 1)));
            sb.append(casedBase);
            String shape = viShapeSuffixForChar(low, vni, nextIsOhorn);
            if (!shape.isEmpty()) {
                sb.append(shape);
            }
            char tk = viToneKeyForChar(low, vni);
            if (tk != 0) {
                toneKey = tk;
            }
        }
        if (toneKey != 0) {
            sb.append(toneKey);
        }
        return sb.toString();
    }

    private static boolean isRecomposeModifierKey(char ch, int methodId) {
        if (methodId == METHOD_VNI) {
            return ch >= '0' && ch <= '9';
        }
        char low = Character.toLowerCase(ch);
        return low == 's' || low == 'f' || low == 'r' || low == 'x' || low == 'j'
                || low == 'z' || low == 'w' || low == 'd'
                || low == 'a' || low == 'e' || low == 'o';
    }

    private static boolean isToneOnlyModifierKey(char ch, int methodId) {
        if (methodId == METHOD_VNI) {
            return ch >= '1' && ch <= '5';
        }
        char low = Character.toLowerCase(ch);
        return low == 's' || low == 'f' || low == 'r' || low == 'x' || low == 'j';
    }

    private static int countViModifiers(String s) {
        if (s == null || s.isEmpty()) return 0;
        int count = 0;
        for (int i = 0, n = s.length(); i < n; i++) {
            char low = Character.toLowerCase(s.charAt(i));
            if (low < 128) continue;
            if (!viShapeSuffixForChar(low, false, false).isEmpty()) {
                count++;
            }
            if (viToneKeyForChar(low, false) != 0) {
                count++;
            }
        }
        return count;
    }

    private static boolean hasMatchingViModifier(String s, char lowKey) {
        for (int i = 0, n = s.length(); i < n; i++) {
            char low = Character.toLowerCase(s.charAt(i));
            if (low < 128) continue;
            if (lowKey == 'a' || lowKey == 'e' || lowKey == 'o' || lowKey == 'd' || lowKey == 'w') {
                if (viShapeSuffixForChar(low, false, false).indexOf(lowKey) >= 0) {
                    return true;
                }
            } else if (viToneKeyForChar(low, false) == lowKey) {
                return true;
            }
        }
        return false;
    }

    private static boolean isTelexEscapeTransition(String prevComp, String nextComp, char ch, int methodId) {
        if (methodId == METHOD_VNI || prevComp == null || nextComp == null || nextComp.isEmpty()) {
            return false;
        }
        char low = Character.toLowerCase(ch);
        boolean isVowelEscKey = (low == 'a' || low == 'e' || low == 'o');
        boolean isDKey = (low == 'd');
        boolean isToneOrHornKey = (low == 'w' || low == 's' || low == 'f' || low == 'r' || low == 'x' || low == 'j');
        if (!isVowelEscKey && !isDKey && !isToneOrHornKey) {
            return false;
        }
        int nLen = nextComp.length();
        if (nLen > prevComp.length() + 1 || !hasMatchingViModifier(prevComp, low)) {
            return false;
        }
        if (countViModifiers(nextComp) >= countViModifiers(prevComp)) {
            return false;
        }
        if (Character.toLowerCase(nextComp.charAt(nLen - 1)) != low) {
            return false;
        }
        return Character.toLowerCase(nextComp.charAt(nLen - 1)) == low;
    }

    private static boolean isRepeatedAsciiW(String s) {
        if (s == null || s.length() < 2) return false;
        for (int i = 0, n = s.length(); i < n; i++) {
            if (Character.toLowerCase(s.charAt(i)) != 'w') return false;
        }
        return true;
    }

    private static void passWordToVietImeLocked(String word) {
        sBackend.vietReset();
        if (word == null) return;
        int len = word.length();
        int idx = 0;
        while (idx < len) {
            int cp = word.codePointAt(idx);
            sBackend.vietPass(cp);
            idx += Character.charCount(cp);
        }
    }

    private static boolean passWordAndApplyKeyVietImeLocked(String word, char ch, String[] outComposed) {
        passWordToVietImeLocked(word);
        int proc;
        if (ch < 128) {
            proc = sBackend.vietProcess(ch);
        } else {
            sBackend.vietPass(ch);
            proc = 0;
        }
        String comp = (proc == 0) ? (word + ch) : sBackend.vietGetProcessedString();
        outComposed[0] = comp;
        int spRes = sBackend.vietProcess(32);
        boolean restored = (spRes != 0 && sBackend.vietDidRestoreKeyStrokes());
        // Re-populate live UkEngine state with VietIme.pass(word) + VietIme.process(ch) for subsequent keys
        passWordToVietImeLocked(word);
        if (ch < 128) {
            sBackend.vietProcess(ch);
        } else {
            sBackend.vietPass(ch);
        }
        if (restored) {
            return false;
        }
        if (sViMainPtr != 0L && hasVietnameseDiacritic(comp)) {
            int prob = sBackend.getProbability(sViMainPtr, stringToCodePoints(comp.toLowerCase(Locale.ROOT)));
            if (prob > 0) return true;
        }
        return true;
    }

    private static boolean checkReplayValidOnSpaceLocked(String rawCandidate, String[] outComposed) {
        String comp = replayUnikeyRawLocked(rawCandidate);
        outComposed[0] = comp;
        boolean restored = false;
        int spRes = sBackend.vietProcess(32);
        if (spRes != 0 && sBackend.vietDidRestoreKeyStrokes()) {
            restored = true;
        }
        replayUnikeyRawLocked(rawCandidate);
        if (restored) {
            return false;
        }
        if (sViMainPtr != 0L && hasVietnameseDiacritic(comp)) {
            int prob = sBackend.getProbability(sViMainPtr, stringToCodePoints(comp.toLowerCase(Locale.ROOT)));
            if (prob > 0) return true;
        }
        return !restored;
    }

    private static KeyProcessResult tryActivatePendingRecomposeLocked(
            PendingRecompose pending, char ch, CharSequence committedBefore) {
        int methodId = getViInputMethod(sAppCtx);
        if (!isRecomposeModifierKey(ch, methodId) && pending.afterLen > 0) {
            return null;
        }
        String baseRaw = decomposeSyllableForVietIme(pending.word, methodId);
        String directRaw = baseRaw + ch;
        String[] compOut = new String[1];
        // Native VietIme.pass(cp) + VietIme.process(ch) syllable state reconstruction
        boolean directOk = passWordAndApplyKeyVietImeLocked(pending.word, ch, compOut);
        String chosenRaw = directRaw;
        String chosenComp = compOut[0];

        // If user tapped an unaccented diphthong syllable ("tieng", "viet", "truong", "muon")
        // and typed a tone key ('s'/'f'/'r'/'x'/'j'), infer required vowel quality (iê / yê / ươ / uô) via MAIN_VI!
        if (!hasVietnameseDiacritic(pending.word) && isToneOnlyModifierKey(ch, methodId)) {
            boolean directInMain = directOk && sViMainPtr != 0L
                    && sBackend.getProbability(sViMainPtr, stringToCodePoints(chosenComp.toLowerCase(Locale.ROOT))) > 0;
            if (!directInMain) {
                ArrayList<String> altRaws = new ArrayList<String>(2);
                String lowWord = pending.word.toLowerCase(Locale.ROOT);
                boolean vni = (methodId == METHOD_VNI);
                int ieIdx = lowWord.indexOf("ie");
                if (ieIdx >= 0 && ieIdx + 2 < lowWord.length()) {
                    altRaws.add(pending.word.substring(0, ieIdx + 2) + (vni ? "6" : "e") + pending.word.substring(ieIdx + 2) + ch);
                }
                int yeIdx = lowWord.indexOf("ye");
                if (yeIdx >= 0 && yeIdx + 2 < lowWord.length()) {
                    altRaws.add(pending.word.substring(0, yeIdx + 2) + (vni ? "6" : "e") + pending.word.substring(yeIdx + 2) + ch);
                }
                int uoIdx = lowWord.indexOf("uo");
                if (uoIdx >= 0 && uoIdx + 2 < lowWord.length()) {
                    altRaws.add(pending.word.substring(0, uoIdx + 2) + (vni ? "7" : "w") + pending.word.substring(uoIdx + 2) + ch);
                    altRaws.add(pending.word.substring(0, uoIdx + 2) + (vni ? "6" : "o") + pending.word.substring(uoIdx + 2) + ch);
                }
                int bestProb = -1;
                for (int i = 0; i < altRaws.size(); i++) {
                    String candRaw = altRaws.get(i);
                    String[] altComp = new String[1];
                    if (checkReplayValidOnSpaceLocked(candRaw, altComp) && hasVietnameseDiacritic(altComp[0])) {
                        int p = sViMainPtr != 0L
                                ? sBackend.getProbability(sViMainPtr, stringToCodePoints(altComp[0].toLowerCase(Locale.ROOT)))
                                : 100;
                        if (p > bestProb) {
                            bestProb = p;
                            chosenRaw = candRaw;
                            chosenComp = altComp[0];
                        }
                    }
                }
                if (bestProb > 0) {
                    replayUnikeyRawLocked(chosenRaw);
                } else {
                    passWordAndApplyKeyVietImeLocked(pending.word, ch, compOut);
                }
            }
        }

        if (pending.afterLen > 0) {
            // When cursor was inside the middle of the word, only re-compose if the key modified a Vietnamese mark
            String baseBefore = stripViDiacriticsLower(pending.word);
            String baseAfter = stripViDiacriticsLower(chosenComp);
            if (chosenComp.equals(pending.word) || !baseBefore.equals(baseAfter)) {
                sBackend.vietReset();
                return null;
            }
        }

        sComposedBuf.setLength(0);
        sComposedBuf.append(chosenComp);
        sRawBuf.setLength(0);
        sRawBuf.append(chosenRaw);
        sOrigRawBuf.setLength(0);
        sOrigRawBuf.append(chosenRaw);
        sActiveAbbrevComposed = false;
        sTelexEscapeLockPos = isTelexEscapeTransition(pending.word, chosenComp, ch, methodId)
                ? sRawBuf.length()
                : -1;
        sRecomposedTrailingSpace = pending.hasSpaceAfterWord;
        sTouchLen = 0;
        sBsLen = 0;
        sHasBsHistory = false;
        CharSequence effBefore = !pending.committedBeforeWord.isEmpty() ? pending.committedBeforeWord : committedBefore;
        for (int i = 0; i < chosenRaw.length(); i++) {
            recordTouchAndAppendAutoCorrLocked(
                    LANG_VI, chosenRaw.charAt(i), chosenComp, chosenRaw, 0, 0, effBefore);
        }
        return new KeyProcessResult(false, chosenComp, chosenRaw, pending.beforeLen, pending.afterLen);
    }

    private static long effectiveProxPtrLocked() {
        return sProxPtr != 0L ? sProxPtr : sDefaultProxPtr;
    }

    private static void destroyActiveAutoCorrLocked() {
        if (sActiveAutoCorrPtr != 0L) {
            sBackend.destroyAutoCorr(sActiveAutoCorrPtr);
            sActiveAutoCorrPtr = 0L;
        }
        sAppendableStarted = false;
    }

    private static char correctKeyTouchLocked(char rawChar, String currentComposed, int touchX, int touchY) {
        if (!sReady || sHasBsHistory || sViMainPtr == 0L || touchX <= 0 || touchY <= 0) {
            return rawChar;
        }
        if (!((rawChar >= 'a' && rawChar <= 'z') || (rawChar >= 'A' && rawChar <= 'Z'))) {
            return rawChar;
        }
        if (currentComposed == null || currentComposed.isEmpty() || currentComposed.length() > 45) {
            return rawChar;
        }
        if (getAutoCorrectMode(sAppCtx) == MODE_OFF || !isSmartSpellCheckEnabled(sAppCtx)) {
            return rawChar;
        }
        long prox = effectiveProxPtrLocked();
        if (prox == 0L) {
            return rawChar;
        }
        int compLen = currentComposed.codePointCount(0, currentComposed.length());
        if (compLen <= 0 || compLen > 45) {
            return rawChar;
        }
        int[] compZero48 = toZeroPadded48(currentComposed);
        int lowerRaw = Character.toLowerCase(rawChar);
        int corrected = sBackend.correctKeyTouch(prox, touchX, touchY, lowerRaw, compZero48, compLen, sViMainPtr);
        if (corrected == ' ') {
            return ' ';
        }
        if (corrected >= 'a' && corrected <= 'z' && corrected != lowerRaw) {
            return Character.isUpperCase(rawChar) ? Character.toUpperCase((char) corrected) : (char) corrected;
        }
        return rawChar;
    }

    public static KeyProcessResult processComposingKey(
            int lang, char rawChar, int touchX, int touchY, CharSequence committedBefore) {
        synchronized (ENGINE_LOCK) {
            sPendingRevert = null;
            sSuppressedShortcutToken = null;
            if (sComposedBuf.length() > 0 && sComposingLang != lang) {
                resetComposingStateLocked();
            }
            sComposingLang = lang;
            boolean inEmailOrUrlCtx = isInsideEmailOrUrlTokenBeforeCursor(committedBefore);
            if (inEmailOrUrlCtx) {
                sPendingRecompose = null;
                if (sTelexEscapeLockPos < 0) {
                    sTelexEscapeLockPos = Math.max(1, sRawBuf.length() + 1);
                }
            }

            if (sComposedBuf.length() == 0 && sPendingRecompose != null) {
                PendingRecompose pending = sPendingRecompose;
                sPendingRecompose = null;
                if (lang == LANG_VI && sReady) {
                    KeyProcessResult recompRes = tryActivatePendingRecomposeLocked(pending, rawChar, committedBefore);
                    if (recompRes != null) {
                        return recompRes;
                    }
                }
            }

            char ch = rawChar;
            if (lang == LANG_VI && sComposedBuf.length() > 0 && sTelexEscapeLockPos < 0) {
                char corrected = correctKeyTouchLocked(rawChar, sComposedBuf.toString(), touchX, touchY);
                if (corrected == ' ') {
                    return KeyProcessResult.SPLIT_SPACE;
                }
                if (corrected != rawChar) {
                    sHadKeyCorrection = true;
                }
                ch = corrected;
            }
            if (sOrigRawBuf.length() < 128) {
                sOrigRawBuf.append(rawChar);
            }

            if (lang == LANG_VI) {
                if (sTelexEscapeLockPos > 0) {
                    if (sReady) {
                        sBackend.vietPass(ch);
                    }
                    if (sRawBuf.length() < 128) {
                        sRawBuf.append(ch);
                    }
                    sComposedBuf.append(ch);
                } else {
                    String prevComp = sComposedBuf.toString();
                    boolean wasAbbrev = sActiveAbbrevComposed;
                    if (sComposedBuf.length() == 0 && sReady) {
                        sBackend.vietReset();
                    }
                    int res = 0;
                    if (sReady && !wasAbbrev) {
                        if (ch < 128) {
                            res = sBackend.vietProcess(ch);
                        } else {
                            sBackend.vietPass(ch);
                            res = 0;
                        }
                    }
                    if (sRawBuf.length() < 128) {
                        sRawBuf.append(ch);
                    }
                    if (!wasAbbrev) {
                        if (res == 0) {
                            sComposedBuf.append(ch);
                        } else {
                            String proc = sBackend.vietGetProcessedString();
                            sComposedBuf.setLength(0);
                            sComposedBuf.append(proc);
                        }
                    }
                    if (sReady) {
                        String rawNow = sRawBuf.toString();
                        if (wasAbbrev) {
                            String nextAbbrev = tryComposeConsonantPrefixAbbrevLocked(rawNow, "");
                            if (nextAbbrev != null) {
                                sComposedBuf.setLength(0);
                                sComposedBuf.append(nextAbbrev);
                                sActiveAbbrevComposed = true;
                            } else {
                                String replayed = replayWithPrefixFallbackLocked(rawNow);
                                sComposedBuf.setLength(0);
                                sComposedBuf.append(replayed);
                                sActiveAbbrevComposed = false;
                                if (hasTrailingDoubleTelexUndo(rawNow.toLowerCase(Locale.ROOT))) {
                                    sTelexEscapeLockPos = sRawBuf.length();
                                }
                            }
                        } else {
                            String candAbbrev = tryComposeConsonantPrefixAbbrevLocked(rawNow, sComposedBuf.toString());
                            if (candAbbrev != null) {
                                sComposedBuf.setLength(0);
                                sComposedBuf.append(candAbbrev);
                                sActiveAbbrevComposed = true;
                            } else if (isTelexEscapeTransition(
                                    prevComp, sComposedBuf.toString(), ch, getViInputMethod(sAppCtx))) {
                                sTelexEscapeLockPos = sRawBuf.length();
                            }
                        }
                    } else if (wasAbbrev) {
                        sComposedBuf.append(ch);
                        sActiveAbbrevComposed = false;
                    }
                }
            } else {
                if (sComposedBuf.length() < 60) {
                    sComposedBuf.append(ch);
                    sRawBuf.append(ch);
                }
            }

            recordTouchAndAppendAutoCorrLocked(
                    lang, ch, sComposedBuf.toString(), sRawBuf.toString(), touchX, touchY, committedBefore);
            return new KeyProcessResult(false, sComposedBuf.toString(), sRawBuf.toString());
        }
    }

    private static void recordTouchAndAppendAutoCorrLocked(
            int lang, char ch, String currentComposed, String currentRaw,
            int touchX, int touchY, CharSequence committedBefore) {
        if (!sReady) return;
        int lowerRaw = Character.toLowerCase(ch);
        int effX = touchX;
        int effY = touchY;
        if (effX <= 0 && effY <= 0) {
            int[] center = new int[2];
            lookupKeyCenterLocked(lowerRaw, center);
            effX = center[0];
            effY = center[1];
        }
        if (sTouchLen < MAX_WORD_LEN) {
            int idx = sTouchLen++;
            sTouchX[idx] = effX;
            sTouchY[idx] = effY;
            sTouchTimes[idx] = idx == 0 ? 0 : (idx * 65);
            sPointerIds[idx] = 0;
            sRawCodes[idx] = lowerRaw;
        }
        if (sBsLen < sBsHistory.length) {
            sBsHistory[sBsLen++] = lowerRaw;
        }

        long mainPtr = (lang == LANG_VI) ? sViMainPtr : sEnMainPtr;
        long acSessPtr = (lang == LANG_VI) ? sViAutoCorrSessionPtr : sEnAutoCorrSessionPtr;
        if (mainPtr != 0L && acSessPtr != 0L) {
            int mode = getAutoCorrectMode(sAppCtx);
            long effProx = effectiveProxPtrLocked();
            if (mode == MODE_OFF || effProx == 0L) {
                destroyActiveAutoCorrLocked();
                return;
            }
            if (sTouchLen == 1 || sActiveAutoCorrPtr == 0L) {
                destroyActiveAutoCorrLocked();
                String rawLow = currentRaw != null ? currentRaw.toLowerCase(Locale.ROOT) : "";
                String compLow = currentComposed != null ? currentComposed.toLowerCase(Locale.ROOT) : "";
                int[] rawMinusOne48 = toMinusOnePadded48(rawLow);
                int[] compZero48 = toZeroPadded48(compLow);
                int rawCpLen = Math.max(1, Math.min(MAX_WORD_LEN, rawLow.isEmpty() ? sTouchLen : rawLow.codePointCount(0, rawLow.length())));
                int[] xPtrs = sTouchX;
                int[] yPtrs = sTouchY;
                int[] tPtrs = sTouchTimes;
                if (rawCpLen != sTouchLen) {
                    xPtrs = new int[MAX_WORD_LEN];
                    yPtrs = new int[MAX_WORD_LEN];
                    tPtrs = new int[MAX_WORD_LEN];
                    buildSynthesizedPointersLocked(rawMinusOne48, rawCpLen, xPtrs, yPtrs, tPtrs);
                }
                PrevContext prev = extractPrevContext(committedBefore, committedBefore != null ? committedBefore.length() : 0, "");
                int[] outScratch = new int[OUT_CP_LEN];
                float[] weight = new float[]{AUTO_LANG_WEIGHT};
                Context ctx = sAppCtx;
                boolean isVi = (lang == LANG_VI);
                sActiveAutoCorrPtr = sBackend.createAutoCorr(
                        acSessPtr, xPtrs, yPtrs, tPtrs, sPointerIds,
                        rawMinusOne48, rawCpLen, compZero48,
                        NATIVE_CORRECTION_MODE,
                        isVi ? getViInputMethod(ctx) : METHOD_VNI,
                        (isVi && isViEnhancedTelex(ctx)) ? 1 : 0,
                        (isVi && isViModernStyle(ctx)) ? 1 : 0,
                        (isVi && isSmartSpellCheckEnabled(ctx)) ? 1 : 0,
                        (isVi && isViQuickPrefix(ctx)) ? 1 : 0,
                        (isVi && isViQuickSuffix(ctx)) ? 1 : 0,
                        SUGGEST_OPTIONS, prev.prevWords, outScratch, weight);
                if (sActiveAutoCorrPtr != 0L) {
                    sAppendableStarted = sBackend.startAppendableCorr(sActiveAutoCorrPtr, mainPtr, effProx);
                }
            } else if (sAppendableStarted) {
                sBackend.appendCorrInput(sActiveAutoCorrPtr, effProx, mainPtr, effX, effY, lowerRaw);
            }
        }
    }

    public static String processComposingBackspace() {
        synchronized (ENGINE_LOCK) {
            if (sComposedBuf.length() == 0) {
                return "";
            }
            if (sRawBuf.length() > 0) {
                deleteLastCodePoint(sRawBuf);
            }
            if (sOrigRawBuf.length() > 0) {
                deleteLastCodePoint(sOrigRawBuf);
            }
            if (sComposingLang == LANG_VI && sReady) {
                if (sTelexEscapeLockPos > 0) {
                    if (sRawBuf.length() >= sTelexEscapeLockPos) {
                        deleteLastCodePoint(sComposedBuf);
                    } else {
                        sTelexEscapeLockPos = -1;
                        String remRaw = sRawBuf.toString();
                        if (remRaw.isEmpty()) {
                            sComposedBuf.setLength(0);
                            sBackend.vietReset();
                        } else {
                            String replayed = replayUnikeyRawLocked(remRaw);
                            sComposedBuf.setLength(0);
                            sComposedBuf.append(replayed);
                        }
                    }
                } else if (sActiveAbbrevComposed) {
                    String remRaw = sRawBuf.toString();
                    if (remRaw.isEmpty()) {
                        sComposedBuf.setLength(0);
                        sActiveAbbrevComposed = false;
                        sBackend.vietReset();
                    } else {
                        String nextAbbrev = tryComposeConsonantPrefixAbbrevLocked(remRaw, "");
                        if (nextAbbrev != null) {
                            sComposedBuf.setLength(0);
                            sComposedBuf.append(nextAbbrev);
                            sActiveAbbrevComposed = true;
                        } else {
                            String replayed = replayUnikeyRawLocked(remRaw);
                            sComposedBuf.setLength(0);
                            sComposedBuf.append(replayed);
                            sActiveAbbrevComposed = false;
                        }
                    }
                } else if (sBackend.vietBackspace() > 0) {
                    sComposedBuf.setLength(0);
                    sComposedBuf.append(sBackend.vietGetProcessedString());
                } else {
                    deleteLastCodePoint(sComposedBuf);
                }
            } else {
                deleteLastCodePoint(sComposedBuf);
            }
            sHadKeyCorrection = false;
            if (sTouchLen > 0) {
                sTouchLen--;
            }
            if (!sHasBsHistory && sBsLen > 1 && sBsLen < sBsHistory.length) {
                sBsHistory[sBsLen++] = -4;
            }
            sHasBsHistory = true;
            // Force fresh AutoCorrection session if user types more chars after Backspace (matches CorrectionThread.d)
            destroyActiveAutoCorrLocked();
            if (sComposedBuf.length() == 0) {
                if (sComposingLang == LANG_VI && sReady) {
                    sBackend.vietReset();
                }
                sRawBuf.setLength(0);
                sTouchLen = 0;
                sBsLen = 0;
                sHasBsHistory = false;
            }
            return sComposedBuf.toString();
        }
    }

    private static void deleteLastCodePoint(StringBuilder sb) {
        int len = sb.length();
        if (len <= 0) return;
        int cp = sb.codePointBefore(len);
        sb.delete(len - Character.charCount(cp), len);
    }

    public static List<CandidateItem> queryCandidates(
            int lang, String composed, String raw, CharSequence committedBefore, int maxCount) {
        String comp = composed != null ? composed : "";
        String rw = raw != null ? raw : comp;
        int limit = Math.max(3, Math.min(8, maxCount > 0 ? maxCount : 6));
        String beforeStr = committedBefore != null ? committedBefore.toString() : "";

        synchronized (ENGINE_LOCK) {
            if (!sReady) {
                return buildFallbackCandidates(beforeStr, comp, rw, limit);
            }

            PrevContext prev = extractPrevContext(beforeStr, beforeStr.length(), "");
            boolean isEmptyInput = comp.isEmpty();

            if (isEmptyInput) {
                ShortcutMatch committedSc = isTextShortcutsSuggestActiveLocked(sAppCtx)
                        ? resolveTextShortcutWithPrefixLocked(sAppCtx, beforeStr, "", "")
                        : null;
                if (!isHabitLearningEnabled(sAppCtx) && committedSc == null) {
                    return Collections.emptyList();
                }
                LinkedHashMap<String, CandidateItem> nextMap = new LinkedHashMap<String, CandidateItem>(8);
                if (committedSc != null) {
                    nextMap.put(
                            committedSc.replaceBeforeChars + ":" + committedSc.phrase.toLowerCase(Locale.ROOT),
                            new CandidateItem(
                                    committedSc.phrase,
                                    committedSc.phrase,
                                    committedSc.replaceBeforeChars,
                                    Integer.MAX_VALUE,
                                    false));
                }
                if (isHabitLearningEnabled(sAppCtx)) {
                    collectIdentityContextCandidatesLocked(beforeStr, nextMap);
                    collectIdentityPrefixCandidatesLocked(beforeStr, "", "", nextMap);
                }
                if (!isHabitLearningEnabled(sAppCtx)) {
                    return new ArrayList<CandidateItem>(nextMap.values());
                }
                if (prev.prevWords[0].length == 0 && nextMap.isEmpty()) {
                    return Collections.emptyList();
                }
                long histPtr = (lang == LANG_VI) ? sViHistoryPtr : sEnHistoryPtr;
                long histSess = (lang == LANG_VI) ? sViHistSessionPtr : sEnHistSessionPtr;
                long mainPtr = (lang == LANG_VI) ? sViMainPtr : sEnMainPtr;
                long mainSess = (lang == LANG_VI) ? sViSessionPtr : sEnSessionPtr;

                long effProx = effectiveProxPtrLocked();
                if (prev.prevWords[0].length > 0 && histPtr != 0L && histSess != 0L && mainPtr != 0L && effProx != 0L) {
                    collectSuggestionsLocked(
                            histPtr, mainPtr, effProx, histSess, "", beforeStr, prev,
                            false, DICT_SOURCE_HISTORY, false, 1.35f, nextMap);
                }
                if (prev.prevWords[0].length > 0 && nextMap.size() < 3 && mainPtr != 0L && mainSess != 0L && effProx != 0L) {
                    collectSuggestionsLocked(
                            mainPtr, mainPtr, effProx, mainSess, "", beforeStr, prev,
                            false, DICT_SOURCE_MAIN, false, 1.0f, nextMap);
                }
                ArrayList<CandidateItem> nextOut = new ArrayList<CandidateItem>(nextMap.values());
                if (nextOut.size() > 3) {
                    return new ArrayList<CandidateItem>(nextOut.subList(0, 3));
                }
                return nextOut;
            }

            LinkedHashMap<String, CandidateItem> merged = new LinkedHashMap<String, CandidateItem>(16);
            if (isHabitLearningEnabled(sAppCtx)) {
                collectIdentityPrefixCandidatesLocked(beforeStr, comp, rw, merged);
            }
            long mainPtr = (lang == LANG_VI) ? sViMainPtr : sEnMainPtr;
            long mainSess = (lang == LANG_VI) ? sViSessionPtr : sEnSessionPtr;
            long histPtr = (lang == LANG_VI) ? sViHistoryPtr : sEnHistoryPtr;
            long histSess = (lang == LANG_VI) ? sViHistSessionPtr : sEnHistSessionPtr;

            long effProx = effectiveProxPtrLocked();
            if (isHabitLearningEnabled(sAppCtx) && histPtr != 0L && histSess != 0L && mainPtr != 0L && effProx != 0L) {
                collectSuggestionsLocked(
                        histPtr, mainPtr, effProx, histSess, comp, beforeStr, prev,
                        true, DICT_SOURCE_HISTORY, true, 1.35f, merged);
                if (lang == LANG_VI && !rw.isEmpty() && !rw.equalsIgnoreCase(comp)) {
                    collectSuggestionsLocked(
                            histPtr, mainPtr, effProx, histSess, rw, beforeStr, prev,
                            true, DICT_SOURCE_HISTORY, false, 1.30f, merged);
                }
            }
            if (mainPtr != 0L && mainSess != 0L && effProx != 0L) {
                collectSuggestionsLocked(
                        mainPtr, mainPtr, effProx, mainSess, comp, beforeStr, prev,
                        true, DICT_SOURCE_MAIN, true, 1.0f, merged);
                if (lang == LANG_VI && !rw.isEmpty() && !rw.equalsIgnoreCase(comp)) {
                    collectSuggestionsLocked(
                            mainPtr, mainPtr, effProx, mainSess, rw, beforeStr, prev,
                            true, DICT_SOURCE_MAIN, false, 0.92f, merged);
                }
            }
            if (lang == LANG_VI && isSmartSpellCheckEnabled(sAppCtx) && sEnMainPtr != 0L && sEnSessionPtr != 0L && effProx != 0L && !rw.isEmpty()) {
                collectSuggestionsLocked(
                        sEnMainPtr, sEnMainPtr, effProx, sEnSessionPtr, rw, beforeStr, prev,
                        true, DICT_SOURCE_ADDITIONAL, true, 0.90f, merged);
            }
            // Offer full-phrase expansion suggestion for common Vietnamese abbreviations (e.g. Qtrọng -> Quan trọng)
            if (lang == LANG_VI && comp.length() >= 3) {
                String expSug = suggestAbbreviationExpansionLocked(comp);
                if (expSug != null && !expSug.equalsIgnoreCase(comp)) {
                    String expKey = "0:" + expSug.toLowerCase(Locale.ROOT);
                    if (!merged.containsKey(expKey)) {
                        merged.put(expKey, new CandidateItem(expSug, expSug, 0, 950, false));
                    }
                }
            }
            // Offer Viterbi Space-Miss Splitter suggestion for glued multi-syllable Vietnamese input (e.g. xinchao -> xin chào)
            if (lang == LANG_VI && (comp.length() >= 5 || rw.length() >= 5)
                    && !(sTelexEscapeLockPos > 0 && rw.equals(sRawBuf.toString()))) {
                String splitSug = trySplitSpaceMissViLocked(comp, rw);
                if (splitSug != null && !splitSug.equalsIgnoreCase(comp)) {
                    String splitKey = "0:" + splitSug.toLowerCase(Locale.ROOT);
                    if (!merged.containsKey(splitKey)) {
                        merged.put(splitKey, new CandidateItem(splitSug, splitSug, 0, 1200, false));
                    }
                }
            }
            // Populate typo / spatial / tone corrections into live suggestion strip via isolated transient session
            // (never touches sActiveAutoCorrPtr, which must stay intact for Spacebar commit!)
            if (effProx != 0L && comp.length() >= 2 && getAutoCorrectMode(sAppCtx) != MODE_OFF
                    && !(lang == LANG_VI && sTelexEscapeLockPos > 0 && rw.equals(sRawBuf.toString()))) {
                collectTransientAutoCorrCandidatesLocked(lang, comp, rw, prev, effProx, merged);
            }

            ArrayList<CandidateItem> ranked = new ArrayList<CandidateItem>(merged.values());
            Collections.sort(ranked, new java.util.Comparator<CandidateItem>() {
                @Override
                public int compare(CandidateItem a, CandidateItem b) {
                    return b.score - a.score;
                }
            });

            ArrayList<CandidateItem> out = new ArrayList<CandidateItem>(limit);
            ShortcutMatch scMatch = isTextShortcutsSuggestActiveLocked(sAppCtx)
                    ? resolveTextShortcutWithPrefixLocked(sAppCtx, beforeStr, comp, rw)
                    : null;
            String shortcutPhrase = scMatch != null ? scMatch.phrase : null;
            int shortcutReplaceBefore = scMatch != null ? scMatch.replaceBeforeChars : 0;
            boolean hasShortcutTop = (shortcutPhrase != null && !(shortcutReplaceBefore == 0 && shortcutPhrase.equals(comp)));
            boolean acOn = (getAutoCorrectMode(sAppCtx) != MODE_OFF);
            if (hasShortcutTop) {
                boolean highlightSc = (sShortcutsMode == 2);
                out.add(new CandidateItem(shortcutPhrase, shortcutPhrase, shortcutReplaceBefore, Integer.MAX_VALUE, highlightSc));
                if (out.size() < limit) {
                    out.add(new CandidateItem(comp, comp, 0, Integer.MAX_VALUE - 1, !highlightSc && acOn));
                }
            } else {
                out.add(new CandidateItem(comp, comp, 0, Integer.MAX_VALUE, acOn));
            }
            for (int i = 0; i < ranked.size() && out.size() < limit; i++) {
                CandidateItem it = ranked.get(i);
                if ((it.replaceBeforeChars == 0 && it.commitText.equals(comp))
                        || (hasShortcutTop && it.replaceBeforeChars == shortcutReplaceBefore
                                && it.commitText.equals(shortcutPhrase))) {
                    continue;
                }
                out.add(it);
            }
            if (lang == LANG_VI && !rw.isEmpty() && !rw.equals(comp)) {
                boolean hasRaw = false;
                for (int i = 0; i < out.size(); i++) {
                    if (out.get(i).replaceBeforeChars == 0 && out.get(i).commitText.equals(rw)) {
                        hasRaw = true;
                        break;
                    }
                }
                if (!hasRaw) {
                    if (out.size() >= limit) {
                        out.set(limit - 1, new CandidateItem(rw, rw, 0, 1, false));
                    } else {
                        out.add(new CandidateItem(rw, rw, 0, 1, false));
                    }
                }
            }
            return out;
        }
    }

    private static long buildReplayedAutoCorrLocked(
            long sessPtr, long mainPtr, long proxPtr, int lang, int mode,
            String rawStr, PrevContext prev) {
        if (sessPtr == 0L || mainPtr == 0L || proxPtr == 0L) return 0L;
        int[] xs;
        int[] ys;
        int[] rawCps;
        int count;
        if (sTouchLen > 0) {
            count = Math.min(MAX_WORD_LEN, sTouchLen);
            xs = sTouchX;
            ys = sTouchY;
            rawCps = sRawCodes;
        } else {
            String low = (rawStr != null ? rawStr : "").toLowerCase(Locale.ROOT);
            int[] cpArr = stringToCodePoints(low);
            if (cpArr.length == 0) return 0L;
            count = Math.min(MAX_WORD_LEN, cpArr.length);
            rawCps = new int[MAX_WORD_LEN];
            xs = new int[MAX_WORD_LEN];
            ys = new int[MAX_WORD_LEN];
            int[] tmp = new int[2];
            for (int i = 0; i < count; i++) {
                rawCps[i] = cpArr[i];
                lookupKeyCenterLocked(cpArr[i], tmp);
                xs[i] = tmp[0];
                ys[i] = tmp[1];
            }
        }
        int[] raw1 = new int[MAX_WORD_LEN];
        Arrays.fill(raw1, -1);
        raw1[0] = rawCps[0];
        int[] comp1 = new int[MAX_WORD_LEN];
        comp1[0] = rawCps[0];
        int[] x1 = new int[MAX_WORD_LEN];
        int[] y1 = new int[MAX_WORD_LEN];
        int[] t1 = new int[MAX_WORD_LEN];
        x1[0] = xs[0];
        y1[0] = ys[0];
        int[] outScratch = new int[OUT_CP_LEN];
        float[] weight = new float[]{AUTO_LANG_WEIGHT};
        Context ctx = sAppCtx;
        boolean isVi = (lang == LANG_VI);
        long ac = sBackend.createAutoCorr(
                sessPtr, x1, y1, t1, sPointerIds,
                raw1, 1, comp1,
                NATIVE_CORRECTION_MODE,
                isVi ? getViInputMethod(ctx) : METHOD_VNI,
                (isVi && isViEnhancedTelex(ctx)) ? 1 : 0,
                (isVi && isViModernStyle(ctx)) ? 1 : 0,
                (isVi && isSmartSpellCheckEnabled(ctx)) ? 1 : 0,
                (isVi && isViQuickPrefix(ctx)) ? 1 : 0,
                (isVi && isViQuickSuffix(ctx)) ? 1 : 0,
                SUGGEST_OPTIONS, prev.prevWords, outScratch, weight);
        if (ac == 0L) return 0L;
        if (!sBackend.startAppendableCorr(ac, mainPtr, proxPtr)) {
            sBackend.destroyAutoCorr(ac);
            return 0L;
        }
        for (int i = 1; i < count; i++) {
            sBackend.appendCorrInput(ac, proxPtr, mainPtr, xs[i], ys[i], rawCps[i]);
        }
        return ac;
    }

    private static void collectTransientAutoCorrCandidatesLocked(
            int lang, String comp, String rw, PrevContext prev, long effProx,
            LinkedHashMap<String, CandidateItem> dest) {
        long mainPtr = (lang == LANG_VI) ? sViMainPtr : sEnMainPtr;
        long sugSess = (lang == LANG_VI) ? sViSugCorrSessionPtr : sEnSugCorrSessionPtr;
        if (mainPtr == 0L || sugSess == 0L) return;
        String lowerComp = comp.toLowerCase(Locale.ROOT);
        int[] lowerCompCps = stringToCodePoints(lowerComp);
        if (lowerCompCps.length < 2 || lowerCompCps.length > 47) return;
        int mode = getAutoCorrectMode(sAppCtx);
        long tmpAc = buildReplayedAutoCorrLocked(
                sugSess, mainPtr, effProx, lang, mode, (rw != null && !rw.isEmpty()) ? rw : comp, prev);
        if (tmpAc == 0L) return;
        try {
            int[] compZero48 = toZeroPadded48(lowerComp);
            int[] outCodes = new int[OUT_CP_LEN];
            int[] outScores = new int[MAX_RESULTS];
            float[] inOutWeight = new float[]{AUTO_LANG_WEIGHT};
            int[] outCount = new int[1];
            int[] outSpecial = new int[MAX_RESULTS];
            sBackend.getAppendableCorrResult(
                    mainPtr, tmpAc, compZero48, lowerCompCps.length,
                    EMPTY_INT, false, outCodes, outScores, inOutWeight,
                    outCount, outSpecial, sWrongSpecialCount >= 10);
            int cnt = Math.min(MAX_RESULTS, Math.max(0, outCount[0]));
            for (int i = 0; i < cnt; i++) {
                String rawSug = extractSuggestionSlot(outCodes, i).trim();
                if (rawSug.isEmpty() || rawSug.equalsIgnoreCase(comp)) continue;
                String cased = applyInputCase(rawSug, comp);
                // Boost score above low-rank prefix noise while keeping higher-scoring corrections first
                int adjScore = Math.max(1, outScores[i]) + 200;
                CandidateItem item = new CandidateItem(cased, cased, 0, adjScore, false);
                String key = "0:" + cased.toLowerCase(Locale.ROOT);
                CandidateItem existing = dest.get(key);
                if (existing == null || item.score > existing.score) {
                    dest.put(key, item);
                }
            }
        } finally {
            sBackend.destroyAutoCorr(tmpAc);
        }
    }

    private static List<CandidateItem> buildFallbackCandidates(String beforeStr, String comp, String rw, int limit) {
        String c = comp != null ? comp : "";
        boolean acOn = (getAutoCorrectMode(sAppCtx) != MODE_OFF);
        LinkedHashMap<String, CandidateItem> outMap = new LinkedHashMap<String, CandidateItem>(8);
        if (isTextShortcutsSuggestActiveLocked(sAppCtx)) {
            ShortcutMatch sc = resolveTextShortcutWithPrefixLocked(sAppCtx, beforeStr, c, rw);
            if (sc != null) {
                outMap.put(
                        sc.replaceBeforeChars + ":" + sc.phrase.toLowerCase(Locale.ROOT),
                        new CandidateItem(sc.phrase, sc.phrase, sc.replaceBeforeChars, Integer.MAX_VALUE, false));
            }
        }
        if (isHabitLearningEnabled(sAppCtx)) {
            if (c.isEmpty()) {
                collectIdentityContextCandidatesLocked(beforeStr, outMap);
            }
            collectIdentityPrefixCandidatesLocked(beforeStr, c, rw, outMap);
        }
        if (!c.isEmpty()) {
            outMap.put("0:" + c.toLowerCase(Locale.ROOT), new CandidateItem(c, c, 0, 100, acOn && outMap.isEmpty()));
            if (rw != null && !rw.isEmpty() && !rw.equals(c)) {
                String rk = "0:" + rw.toLowerCase(Locale.ROOT);
                if (!outMap.containsKey(rk)) {
                    outMap.put(rk, new CandidateItem(rw, rw, 0, 50, false));
                }
            }
        }
        if (outMap.isEmpty()) return Collections.emptyList();
        ArrayList<CandidateItem> list = new ArrayList<CandidateItem>(outMap.values());
        return list.size() > limit ? new ArrayList<CandidateItem>(list.subList(0, limit)) : list;
    }

    /**
     * Queries learned personal identities (Emails, Phones, CCCD, MST, Bank STK) & text shortcuts
     * for dedicated Email / Phone / Number editors where Vietnamese Telex composing is disabled.
     */
    public static List<CandidateItem> queryIdentityOnlyCandidates(CharSequence beforeCursor, int maxCount) {
        String beforeStr = beforeCursor != null ? beforeCursor.toString() : "";
        if (beforeStr.isEmpty()) return Collections.emptyList();
        int limit = Math.max(2, Math.min(6, maxCount > 0 ? maxCount : 4));
        synchronized (ENGINE_LOCK) {
            LinkedHashMap<String, CandidateItem> outMap = new LinkedHashMap<String, CandidateItem>(8);
            if (isTextShortcutsSuggestActiveLocked(sAppCtx)) {
                ShortcutMatch sc = resolveTextShortcutWithPrefixLocked(sAppCtx, beforeStr, "", "");
                if (sc != null && sc.replaceBeforeChars > 0) {
                    outMap.put(
                            sc.replaceBeforeChars + ":" + sc.phrase.toLowerCase(Locale.ROOT),
                            new CandidateItem(sc.phrase, sc.phrase, sc.replaceBeforeChars, Integer.MAX_VALUE, false));
                }
            }
            if (isHabitLearningEnabled(sAppCtx)) {
                collectIdentityPrefixCandidatesLocked(beforeStr, "", "", outMap);
                if (outMap.isEmpty()) {
                    collectIdentityContextCandidatesLocked(beforeStr, outMap);
                }
            }
            if (outMap.isEmpty()) return Collections.emptyList();
            ArrayList<CandidateItem> list = new ArrayList<CandidateItem>(outMap.values());
            return list.size() > limit ? new ArrayList<CandidateItem>(list.subList(0, limit)) : list;
        }
    }

    private static void collectSuggestionsLocked(
            long dictPtr, long mainDictPtr, long proxPtr, long sessionPtr,
            String queryWord, String committedBefore, PrevContext prev,
            boolean useProx, int sourceType, boolean boostExact, float weightMul,
            LinkedHashMap<String, CandidateItem> dest) {
        if (dictPtr == 0L || mainDictPtr == 0L || proxPtr == 0L || sessionPtr == 0L) {
            return;
        }
        String lowerQuery = queryWord.toLowerCase(Locale.ROOT);
        int[] input48 = toMinusOnePadded48(lowerQuery);
        int inputLen = lowerQuery.isEmpty() ? 0 : Math.min(MAX_WORD_LEN, lowerQuery.codePointCount(0, lowerQuery.length()));

        int[] outCount = new int[1];
        int[] outCps = new int[OUT_CP_LEN];
        int[] outScores = new int[MAX_RESULTS];
        int[] outSpaceIdx = new int[MAX_RESULTS];
        int[] outTypes = new int[MAX_RESULTS];
        int[] outAutoConf = new int[MAX_RESULTS];
        int[] outWordsInPrefix = new int[MAX_RESULTS];
        int[] outLmSpatial = new int[1];
        float[] inOutWeight = new float[]{AUTO_LANG_WEIGHT};
        int[] outFromType = new int[MAX_RESULTS];
        boolean[] outIsApron = new boolean[MAX_RESULTS];
        long startUptimeMs = safeUptimeMillis();

        boolean hasTouch = (useProx && proxPtr != 0L && inputLen > 0);
        int[] xc;
        int[] yc;
        int[] tm;
        if (hasTouch) {
            if (sTouchLen == inputLen && sTouchX[0] > 0 && sTouchY[0] > 0) {
                xc = sTouchX;
                yc = sTouchY;
                tm = sTouchTimes;
            } else {
                xc = new int[MAX_WORD_LEN];
                yc = new int[MAX_WORD_LEN];
                tm = new int[MAX_WORD_LEN];
                buildSynthesizedPointersLocked(input48, inputLen, xc, yc, tm);
            }
        } else {
            xc = new int[MAX_WORD_LEN];
            yc = new int[MAX_WORD_LEN];
            tm = new int[MAX_WORD_LEN];
        }
        int[] pids = new int[MAX_WORD_LEN];

        sBackend.querySuggestions(
                dictPtr, mainDictPtr, proxPtr, sessionPtr,
                xc, yc, tm, pids, input48, inputLen, SUGGEST_OPTIONS,
                prev.prevWords, prev.isBos,
                outCount, outCps, outScores, outSpaceIdx, outTypes, outAutoConf,
                outWordsInPrefix, outLmSpatial, inOutWeight,
                hasTouch, sourceType, boostExact, outFromType, outIsApron, startUptimeMs);

        int count = Math.min(MAX_RESULTS, Math.max(0, outCount[0]));
        for (int i = 0; i < count; i++) {
            String rawSug = extractSuggestionSlot(outCps, i);
            if (rawSug.isEmpty()) continue;
            int adjScore = Math.round(outScores[i] * weightMul);
            int wip = outWordsInPrefix[i];
            CandidateItem item;
            if (wip > 0) {
                CandidateItem resolved = resolveCompoundCandidate(committedBefore, rawSug, wip, adjScore, false);
                String casedCommit = resolved.replaceBeforeChars == 0
                        ? applyInputCase(resolved.commitText, queryWord)
                        : resolved.commitText;
                String casedDisplay = resolved.replaceBeforeChars == 0
                        ? applyInputCase(resolved.displayText, queryWord)
                        : resolved.displayText;
                item = new CandidateItem(casedDisplay, casedCommit, resolved.replaceBeforeChars, adjScore, false);
            } else {
                String cased = queryWord.isEmpty() ? rawSug : applyInputCase(rawSug, queryWord);
                item = new CandidateItem(cased, cased, 0, adjScore, false);
            }
            String key = item.replaceBeforeChars + ":" + item.commitText.toLowerCase(Locale.ROOT);
            CandidateItem existing = dest.get(key);
            if (existing == null || item.score > existing.score) {
                dest.put(key, item);
            }
        }
    }

    private static void buildSynthesizedPointersLocked(
            int[] input48, int inputLen, int[] outX, int[] outY, int[] outTimes) {
        int rawScan = 0;
        int[] tmpCenter = new int[2];
        for (int i = 0; i < inputLen; i++) {
            int base = baseAsciiForChar(input48[i]);
            int matchedRaw = -1;
            for (int r = rawScan; r < sTouchLen; r++) {
                if (baseAsciiForChar(sRawCodes[r]) == base && (sTouchX[r] > 0 || sTouchY[r] > 0)) {
                    matchedRaw = r;
                    rawScan = r + 1;
                    break;
                }
            }
            if (matchedRaw >= 0) {
                outX[i] = sTouchX[matchedRaw];
                outY[i] = sTouchY[matchedRaw];
            } else {
                lookupKeyCenterLocked(input48[i], tmpCenter);
                outX[i] = tmpCenter[0];
                outY[i] = tmpCenter[1];
            }
            outTimes[i] = i == 0 ? 0 : (i * 65);
        }
    }

    public static CandidateItem resolveCompoundCandidate(
            CharSequence committedBefore, String fullSuggestion, int wordsInPrefix, int score, boolean highlight) {
        if (wordsInPrefix <= 0 || fullSuggestion == null) {
            String s = fullSuggestion != null ? fullSuggestion : "";
            return new CandidateItem(s, s, 0, score, highlight);
        }
        int spacePos = -1;
        int seenSpaces = 0;
        for (int i = 0; i < fullSuggestion.length(); i++) {
            if (fullSuggestion.charAt(i) == ' ') {
                seenSpaces++;
                if (seenSpaces == wordsInPrefix) {
                    spacePos = i;
                    break;
                }
            }
        }
        if (spacePos <= 0 || spacePos + 1 >= fullSuggestion.length()) {
            return new CandidateItem(fullSuggestion, fullSuggestion, 0, score, highlight);
        }
        String sugPrefix = fullSuggestion.substring(0, spacePos);
        String sugSuffix = fullSuggestion.substring(spacePos + 1);
        String before = committedBefore != null ? committedBefore.toString() : "";

        // Walk backward across trailing whitespace + wordsInPrefix words in committedBefore
        int end = before.length();
        int p = end;
        while (p > 0 && before.charAt(p - 1) == ' ') {
            p--;
        }
        if (p == end) {
            return new CandidateItem(sugSuffix, sugSuffix, 0, score, highlight);
        }
        for (int w = 0; w < wordsInPrefix; w++) {
            while (p > 0 && isWordTokenChar(before.charAt(p - 1))) {
                p--;
            }
            if (w + 1 < wordsInPrefix) {
                while (p > 0 && before.charAt(p - 1) == ' ') {
                    p--;
                }
            }
        }
        String editorPrefixTrimmed = before.substring(p).trim();
        if (editorPrefixTrimmed.isEmpty()) {
            return new CandidateItem(sugSuffix, sugSuffix, 0, score, highlight);
        }
        if (editorPrefixTrimmed.equalsIgnoreCase(sugPrefix)) {
            // Prefix already has exact Vietnamese diacritics -> only display & commit the suffix word!
            return new CandidateItem(sugSuffix, sugSuffix, 0, score, highlight);
        }
        // Prefix in editor was unaccented/typo (e.g. "ha " -> "hà nội"): preserve editor's initial capitalization!
        String casedPrefix = applyInputCase(sugPrefix, editorPrefixTrimmed);
        String fullUpgrade = casedPrefix + " " + sugSuffix;
        int replaceLen = end - p;
        return new CandidateItem(fullUpgrade, fullUpgrade, replaceLen, score, highlight);
    }

    public static CommitDecision commitActiveComposingOnSeparator(
            String separator, boolean forceLiteral, CharSequence committedBefore, boolean canLearn) {
        synchronized (ENGINE_LOCK) {
            if (sComposedBuf.length() == 0) {
                resetComposingStateLocked();
                return new CommitDecision("", 0, false);
            }
            int lang = sComposingLang;
            String origComp = sComposedBuf.toString();
            String preSpaceComp = origComp;
            String rawStr = sRawBuf.toString();

            if (!forceLiteral && isShortcutExpansionSeparator(separator) && isTextShortcutsAutoExpandActiveLocked(sAppCtx)) {
                String beforeStrForSc = committedBefore != null ? committedBefore.toString() : "";
                ShortcutMatch scMatch = resolveTextShortcutWithPrefixLocked(sAppCtx, beforeStrForSc, origComp, rawStr);
                if (scMatch != null) {
                    String trigger = scMatch.matchedTrigger;
                    if (sSuppressedShortcutToken != null && sSuppressedShortcutToken.equalsIgnoreCase(trigger)) {
                        sSuppressedShortcutToken = null;
                    } else {
                        sSuppressedShortcutToken = null;
                        String sep = separator != null ? separator : "";
                        resetComposingStateLocked();
                        sPendingRevert = new PendingRevert(lang, trigger, trigger, scMatch.phrase, sep, false, true);
                        if (canLearn && isHabitLearningEnabled(sAppCtx)) {
                            if (scMatch.replaceBeforeChars > 0) {
                                deleteTrailingLocked(scMatch.replaceBeforeChars);
                            }
                            appendCommittedLocked(lang, scMatch.phrase + sep);
                        }
                        return new CommitDecision(scMatch.phrase, scMatch.replaceBeforeChars, true);
                    }
                }
            }
            sSuppressedShortcutToken = null;
            String restoredWord = null;
            boolean didRestore = false;
            boolean wasAbbrev = sActiveAbbrevComposed;
            boolean wasTelexEscaped = (sTelexEscapeLockPos > 0) || (lang == LANG_VI && isRepeatedAsciiW(preSpaceComp));

            if (lang == LANG_VI && sReady) {
                if (!wasAbbrev && !wasTelexEscaped) {
                    int res = sBackend.vietProcess(32);
                    if (res != 0) {
                        String proc = sBackend.vietGetProcessedString();
                        if (proc != null && proc.length() > 1) {
                            String wordPart = proc.charAt(proc.length() - 1) == ' '
                                    ? proc.substring(0, proc.length() - 1)
                                    : proc;
                            if (sBackend.vietDidRestoreKeyStrokes()) {
                                didRestore = true;
                                restoredWord = wordPart;
                            } else {
                                preSpaceComp = wordPart;
                                restoredWord = wordPart;
                            }
                        }
                    }
                }
                sBackend.vietReset();
            }
            return commitResolvedWordLocked(
                    lang, preSpaceComp, rawStr, restoredWord, didRestore, wasAbbrev,
                    forceLiteral || wasTelexEscaped, separator, committedBefore, canLearn);
        }
    }

    public static CommitDecision commitOnSeparator(
            int lang, String composed, String raw, boolean isEscaped,
            String separator, CharSequence committedBefore, boolean canLearn) {
        synchronized (ENGINE_LOCK) {
            return commitResolvedWordLocked(
                    lang, composed, raw, null, false, false,
                    isEscaped, separator, committedBefore, canLearn);
        }
    }

    private static CommitDecision commitResolvedWordLocked(
            int lang, String composed, String raw, String restoredWord, boolean didRestore,
            boolean preserveAbbrev,
            boolean forceLiteral, String separator, CharSequence committedBefore, boolean canLearn) {
        String comp = composed != null ? composed : "";
        if (comp.isEmpty()) {
            resetComposingStateLocked();
            return new CommitDecision("", 0, false);
        }
        String sep = separator != null ? separator : "";
        String beforeStr = committedBefore != null ? committedBefore.toString() : "";

        sPendingRevert = null;
        sLastCommitCorrectable = false;
        int mode = getAutoCorrectMode(sAppCtx);
        boolean autoRecoverOn = isViAutoRecover(sAppCtx);
        String defaultFallback = (didRestore && autoRecoverOn && restoredWord != null && !restoredWord.isEmpty())
                ? restoredWord
                : comp;
        String finalWord = defaultFallback;
        int replaceBefore = 0;
        boolean autoCorrected = false;
        boolean wasSpecial = false;

        if (sReady && mode != MODE_OFF && !forceLiteral && isEligibleTokenForAutoCorrect(comp)) {
            String lowerComp = comp.toLowerCase(Locale.ROOT);
            int[] lowerCompCps = stringToCodePoints(lowerComp);
            long histPtr = (lang == LANG_VI) ? sViHistoryPtr : sEnHistoryPtr;
            long activeMainPtr = (lang == LANG_VI) ? sViMainPtr : sEnMainPtr;

            // 0. Check user's personally learned backspace+retype self-correction rules first!
            UserSelfCorrEntry userRule = lookupActiveUserSelfCorrectionLocked(lang, lowerComp, lowerCompCps, activeMainPtr);
            if (userRule != null && !userRule.targetWord.equalsIgnoreCase(comp)) {
                finalWord = applyInputCase(userRule.targetWord, comp);
                autoCorrected = !finalWord.equals(defaultFallback);
            } else {

            // 1. Never overwrite a word the user has personally learned in UserHistoryDictionary!
            boolean compInHistory = (histPtr != 0L && sBackend.getProbability(histPtr, lowerCompCps) > 0);
            boolean restoredInHistory = false;
            int[] lowerRestoredCps = null;
            if (restoredWord != null && !restoredWord.isEmpty()) {
                lowerRestoredCps = stringToCodePoints(restoredWord.toLowerCase(Locale.ROOT));
                restoredInHistory = (histPtr != 0L && sBackend.getProbability(histPtr, lowerRestoredCps) > 0);
            }

            if (compInHistory) {
                finalWord = comp;
            } else if (restoredInHistory) {
                finalWord = restoredWord;
            } else if (lang == LANG_VI && sViMainPtr != 0L) {
                boolean spellCheck = isSmartSpellCheckEnabled(sAppCtx);

                // 2. Bilingual foreign-word preservation (matches CorrectionThread.java:355-360):
                //    If Unikey restored raw keystrokes (e.g. "mảket" -> "market") and "market" is in main_vi or additional_en, keep "market"!
                boolean preservedRestoredForeign = false;
                if (spellCheck && restoredWord != null && lowerRestoredCps != null && lowerRestoredCps.length > 0
                        && sBackend.getProbability(sViMainPtr, lowerCompCps) <= 0) {
                    if (sBackend.getProbability(sViMainPtr, lowerRestoredCps) > 0
                            || (sEnMainPtr != 0L && sBackend.getProbability(sEnMainPtr, lowerRestoredCps) > 0)) {
                        finalWord = restoredWord;
                        preservedRestoredForeign = true;
                    }
                }

                if (!preservedRestoredForeign) {
                    int[] compZero48 = toZeroPadded48(lowerComp);
                    long effProxVi = effectiveProxPtrLocked();
                    PrevContext prevVi = extractPrevContext(beforeStr, beforeStr.length(), "");
                    CandidateItem histViBest = queryBestPersonalHistoryCandidateLocked(
                            LANG_VI, comp, raw, beforeStr, prevVi, effProxVi, defaultFallback, lowerCompCps, mode);

                    // Short consonant-prefix "abbreviations" ("bnaj" -> "bnạ") are far more often a slipped
                    // finger than a real shorthand: let the dictionary correct them, keep the abbreviation otherwise.
                    boolean exists = GBramsTypoRepair.isCasual(lowerComp)
                            || (preserveAbbrev && !isLikelyTypoAbbreviationPure(raw, suggestAbbreviationExpansionLocked(comp) != null));
                    if (!exists && mode == MODE_AGGRESSIVE) {
                        String splitPhrase = trySplitSpaceMissViLocked(defaultFallback, raw);
                        if (splitPhrase != null && !splitPhrase.equalsIgnoreCase(defaultFallback)) {
                            finalWord = splitPhrase;
                            autoCorrected = true;
                            exists = true;
                        }
                    }
                    if (!exists && sActiveAutoCorrPtr != 0L && lowerCompCps.length <= 47) {
                        long effAddEn = (spellCheck && sEnMainPtr != 0L) ? sEnMainPtr : sViMainPtr;
                        long effHist = sViHistoryPtr != 0L ? sViHistoryPtr : sViMainPtr;
                        long effBase = sBaseCharViPtr != 0L ? sBaseCharViPtr : sViMainPtr;
                        exists = sBackend.wordExistsInAnyDict(
                                sActiveAutoCorrPtr, sViMainPtr,
                                effAddEn, effHist, effBase,
                                compZero48, lowerCompCps.length);
                    } else if (!exists) {
                        exists = sBackend.getProbability(sViMainPtr, lowerCompCps) > 0
                                || (spellCheck && sEnMainPtr != 0L && sBackend.getProbability(sEnMainPtr, lowerCompCps) > 0);
                    }

                    // Contextual Vietnamese diacritic upgrade when an unaccented ASCII syllable exists in base/EN dict
                    // (e.g. learned personal bigram "quốc hưng" or compound phrase "cam on" -> "cảm ơn"):
                    if (exists && !autoCorrected && !preserveAbbrev && !hasAccentedLetter(comp)) {
                        boolean compInEn = spellCheck && sEnMainPtr != 0L
                                && sBackend.getProbability(sEnMainPtr, lowerCompCps) > 0;
                        boolean prevIsViContext = prevVi.prevWords[0].length > 0
                                && (hasAccentedLetter(codePointsToString(prevVi.prevWords[0], prevVi.prevWords[0].length))
                                        || !(spellCheck && sEnMainPtr != 0L
                                                && sBackend.getProbability(sEnMainPtr, prevVi.prevWords[0]) > 0));
                        boolean allowHistUpgrade = (histViBest != null)
                                && (histViBest.replaceBeforeChars > 0 || !compInEn || prevIsViContext);
                        if (allowHistUpgrade && hasAccentedLetter(histViBest.commitText) && histViBest.score >= 200
                                && matchesAsciiSpan(beforeStr, comp, histViBest)) {
                            finalWord = histViBest.replaceBeforeChars > 0
                                    ? histViBest.commitText
                                    : applyInputCase(histViBest.commitText, comp);
                            replaceBefore = histViBest.replaceBeforeChars;
                            autoCorrected = !finalWord.equals(defaultFallback) || replaceBefore > 0;
                        } else {
                            CandidateItem viCompound = queryContextualViCompoundUpgradeLocked(
                                    comp, beforeStr, prevVi, effProxVi);
                            if (viCompound != null) {
                                finalWord = viCompound.commitText;
                                replaceBefore = viCompound.replaceBeforeChars;
                                autoCorrected = !finalWord.equals(defaultFallback) || replaceBefore > 0;
                            }
                        }
                    }

                    // Ensure post-Backspace or direct separator commits create a fresh replayed AutoCorrection session
                    if (!exists && sActiveAutoCorrPtr == 0L && sViAutoCorrSessionPtr != 0L) {
                        if (effProxVi != 0L) {
                            sActiveAutoCorrPtr = buildReplayedAutoCorrLocked(
                                    sViAutoCorrSessionPtr, sViMainPtr, effProxVi, LANG_VI, mode,
                                    (raw != null && !raw.isEmpty()) ? raw : comp, prevVi);
                            sAppendableStarted = (sActiveAutoCorrPtr != 0L);
                        }
                    }

                    if (!exists && sActiveAutoCorrPtr != 0L) {
                        boolean useBs = sHasBsHistory && sBsLen > 2;
                        int[] bsArr = useBs ? Arrays.copyOf(sBsHistory, sBsLen) : EMPTY_INT;
                        int[] outCodes = new int[OUT_CP_LEN];
                        int[] outScores = new int[MAX_RESULTS];
                        float[] inOutWeight = new float[]{AUTO_LANG_WEIGHT};
                        int[] outCount = new int[1];
                        int[] outSpecial = new int[MAX_RESULTS];
                        boolean keepComposedWhenEmpty = sBackend.getAppendableCorrResult(
                                sViMainPtr, sActiveAutoCorrPtr, compZero48, lowerCompCps.length,
                                bsArr, useBs, outCodes, outScores, inOutWeight,
                                outCount, outSpecial, sWrongSpecialCount >= 10);
                        int cnt = Math.min(MAX_RESULTS, Math.max(0, outCount[0]));
                        int bestSlot = pickHighestScoreSlot(outCodes, outScores, cnt, defaultFallback);
                        String repair = pickRepairLocked(LANG_VI, lowerComp, raw, nativeAnswers(outCodes, cnt), mode);
                        int bestMainScore = bestSlot >= 0 && repair != null ? outScores[bestSlot] : Integer.MIN_VALUE;
                        if (histViBest != null && histViBest.score > bestMainScore) {
                            finalWord = histViBest.replaceBeforeChars > 0
                                    ? histViBest.commitText
                                    : applyInputCase(histViBest.commitText, comp);
                            replaceBefore = histViBest.replaceBeforeChars;
                            autoCorrected = !finalWord.equals(defaultFallback) || replaceBefore > 0;
                        } else if (repair != null && !repair.equalsIgnoreCase(defaultFallback)) {
                            finalWord = applyInputCase(repair, comp);
                            autoCorrected = !finalWord.equals(defaultFallback);
                            wasSpecial = bestSlot >= 0 && outSpecial[bestSlot] == 1
                                    && repair.equals(extractSuggestionSlot(outCodes, bestSlot).trim());
                        } else if (repair == null && !keepComposedWhenEmpty && autoRecoverOn && restoredWord != null && !restoredWord.isEmpty()) {
                            finalWord = restoredWord;
                        }
                    } else if (!exists && histViBest != null) {
                        finalWord = histViBest.replaceBeforeChars > 0
                                ? histViBest.commitText
                                : applyInputCase(histViBest.commitText, comp);
                        replaceBefore = histViBest.replaceBeforeChars;
                        autoCorrected = !finalWord.equals(defaultFallback) || replaceBefore > 0;
                    }

                    if (!autoCorrected && !exists && sViSessionPtr != 0L && effProxVi != 0L) {
                        LinkedHashMap<String, CandidateItem> cands = new LinkedHashMap<String, CandidateItem>(8);
                        if (isHabitLearningEnabled(sAppCtx) && sViHistoryPtr != 0L && sViHistSessionPtr != 0L) {
                            collectSuggestionsLocked(
                                    sViHistoryPtr, sViMainPtr, effProxVi, sViHistSessionPtr, comp, beforeStr, prevVi,
                                    true, DICT_SOURCE_HISTORY, false, 1.35f, cands);
                        }
                        collectSuggestionsLocked(
                                sViMainPtr, sViMainPtr, effProxVi, sViSessionPtr, comp, beforeStr, prevVi,
                                true, DICT_SOURCE_MAIN, false, 1.0f, cands);
                        if (raw != null && !raw.isEmpty() && !raw.equalsIgnoreCase(comp)) {
                            collectSuggestionsLocked(
                                    sViMainPtr, sViMainPtr, effProxVi, sViSessionPtr, raw, beforeStr, prevVi,
                                    true, DICT_SOURCE_MAIN, false, 0.95f, cands);
                        }
                        if (restoredWord != null && !restoredWord.isEmpty() && !restoredWord.equalsIgnoreCase(comp)) {
                            collectSuggestionsLocked(
                                    sViMainPtr, sViMainPtr, effProxVi, sViSessionPtr, restoredWord, beforeStr, prevVi,
                                    true, DICT_SOURCE_MAIN, false, 0.96f, cands);
                        }
                        CandidateItem best = pickBestCandidate(cands);
                        if (best != null && !best.commitText.equalsIgnoreCase(defaultFallback)) {
                            int[] candCps = stringToCodePoints(best.commitText.toLowerCase(Locale.ROOT));
                            float norm = sBackend.calcNormalizedScore(lowerCompCps, candCps, best.score);
                            boolean close = best.replaceBeforeChars > 0 || isRepairLocked(LANG_VI, lowerComp, raw, best.commitText, mode);
                            if (close && norm >= thresholdForMode(MODE_AGGRESSIVE)) sLastCommitCorrectable = true;
                            if (close && norm >= thresholdForMode(mode)) {
                                finalWord = best.replaceBeforeChars > 0
                                        ? best.commitText
                                        : applyInputCase(best.commitText, comp);
                                replaceBefore = best.replaceBeforeChars;
                                autoCorrected = !finalWord.equals(defaultFallback) || replaceBefore > 0;
                            }
                        }
                    }
                }
            } else if (lang == LANG_EN && sEnMainPtr != 0L) {
                boolean inEnDict = sBackend.getProbability(sEnMainPtr, lowerCompCps) > 0;
                long effProxEn = effectiveProxPtrLocked();
                PrevContext prevEn = extractPrevContext(beforeStr, beforeStr.length(), "");
                CandidateItem histEnBest = queryBestPersonalHistoryCandidateLocked(
                        LANG_EN, comp, raw, beforeStr, prevEn, effProxEn, comp, lowerCompCps, mode);
                if (!inEnDict && lowerCompCps.length <= 47) {
                    if (sActiveAutoCorrPtr == 0L && sEnAutoCorrSessionPtr != 0L && effProxEn != 0L) {
                        sActiveAutoCorrPtr = buildReplayedAutoCorrLocked(
                                sEnAutoCorrSessionPtr, sEnMainPtr, effProxEn, LANG_EN, mode,
                                (raw != null && !raw.isEmpty()) ? raw : comp, prevEn);
                        sAppendableStarted = (sActiveAutoCorrPtr != 0L);
                    }
                    if (sActiveAutoCorrPtr != 0L) {
                        int[] compZero48 = toZeroPadded48(lowerComp);
                        boolean useBs = sHasBsHistory && sBsLen > 2;
                        int[] bsArr = useBs ? Arrays.copyOf(sBsHistory, sBsLen) : EMPTY_INT;
                        int[] outCodes = new int[OUT_CP_LEN];
                        int[] outScores = new int[MAX_RESULTS];
                        float[] inOutWeight = new float[]{AUTO_LANG_WEIGHT};
                        int[] outCount = new int[1];
                        int[] outSpecial = new int[MAX_RESULTS];
                        sBackend.getAppendableCorrResult(
                                sEnMainPtr, sActiveAutoCorrPtr, compZero48, lowerCompCps.length,
                                bsArr, useBs, outCodes, outScores, inOutWeight,
                                outCount, outSpecial, false);
                        int cnt = Math.min(MAX_RESULTS, Math.max(0, outCount[0]));
                        int bestSlot = pickHighestScoreSlot(outCodes, outScores, cnt, comp);
                        String repair = pickRepairLocked(LANG_EN, lowerComp, raw, nativeAnswers(outCodes, cnt), mode);
                        int bestEnScore = bestSlot >= 0 && repair != null ? outScores[bestSlot] : Integer.MIN_VALUE;
                        if (histEnBest != null && histEnBest.score > bestEnScore) {
                            finalWord = histEnBest.replaceBeforeChars > 0
                                    ? histEnBest.commitText
                                    : applyInputCase(histEnBest.commitText, comp);
                            replaceBefore = histEnBest.replaceBeforeChars;
                            autoCorrected = !finalWord.equals(comp) || replaceBefore > 0;
                        } else if (repair != null) {
                            finalWord = applyInputCase(repair, comp);
                            autoCorrected = !finalWord.equals(comp);
                        }
                    } else if (histEnBest != null) {
                        finalWord = histEnBest.replaceBeforeChars > 0
                                ? histEnBest.commitText
                                : applyInputCase(histEnBest.commitText, comp);
                        replaceBefore = histEnBest.replaceBeforeChars;
                        autoCorrected = !finalWord.equals(comp) || replaceBefore > 0;
                    }
                }
                if (!autoCorrected && !inEnDict && sEnSessionPtr != 0L && effProxEn != 0L) {
                    LinkedHashMap<String, CandidateItem> cands = new LinkedHashMap<String, CandidateItem>(8);
                    if (isHabitLearningEnabled(sAppCtx) && sEnHistoryPtr != 0L && sEnHistSessionPtr != 0L) {
                        collectSuggestionsLocked(
                                sEnHistoryPtr, sEnMainPtr, effProxEn, sEnHistSessionPtr, comp, beforeStr, prevEn,
                                true, DICT_SOURCE_HISTORY, false, 1.35f, cands);
                    }
                    collectSuggestionsLocked(
                            sEnMainPtr, sEnMainPtr, effProxEn, sEnSessionPtr, comp, beforeStr, prevEn,
                            true, DICT_SOURCE_MAIN, false, 1.0f, cands);
                    CandidateItem best = pickBestCandidate(cands);
                    if (best != null && !best.commitText.equalsIgnoreCase(comp)) {
                        int[] candCps = stringToCodePoints(best.commitText.toLowerCase(Locale.ROOT));
                        float norm = sBackend.calcNormalizedScore(lowerCompCps, candCps, best.score);
                        boolean close = best.replaceBeforeChars > 0 || isRepairLocked(LANG_EN, lowerComp, raw, best.commitText, mode);
                        if (close && norm >= thresholdForMode(MODE_AGGRESSIVE)) sLastCommitCorrectable = true;
                        if (close && norm >= thresholdForMode(mode)) {
                            finalWord = best.replaceBeforeChars > 0
                                    ? best.commitText
                                    : applyInputCase(best.commitText, comp);
                            replaceBefore = best.replaceBeforeChars;
                            autoCorrected = !finalWord.equals(comp) || replaceBefore > 0;
                        }
                    }
                }
            }
            }
        }

        if (!autoCorrected && sHadKeyCorrection && !forceLiteral && mode != MODE_OFF
                && sOrigRawBuf.length() > 0 && !finalWord.equals(sOrigRawBuf.toString())) {
            String origTyped = sOrigRawBuf.toString();
            sPendingRevert = new PendingRevert(lang, origTyped, origTyped, finalWord, sep, false);
            autoCorrected = true;
        } else if (autoCorrected) {
            String userIntended = (sOrigRawBuf.length() > 0 && sHadKeyCorrection) ? sOrigRawBuf.toString() : defaultFallback;
            String restoreFull = userIntended;
            if (replaceBefore > 0 && beforeStr.length() >= replaceBefore) {
                restoreFull = beforeStr.substring(beforeStr.length() - replaceBefore) + userIntended;
            }
            sPendingRevert = new PendingRevert(lang, userIntended, restoreFull, finalWord, sep, wasSpecial);
        }

        destroyActiveAutoCorrLocked();
        sComposedBuf.setLength(0);
        sRawBuf.setLength(0);
        sOrigRawBuf.setLength(0);
        sHadKeyCorrection = false;
        sActiveAbbrevComposed = false;
        sTelexEscapeLockPos = -1;
        sTouchLen = 0;
        sBsLen = 0;
        sHasBsHistory = false;

        if (autoCorrected) sLastCommitCorrectable = false;
        if (canLearn && isHabitLearningEnabled(sAppCtx)) {
            learnCommittedRealtimeLocked(lang, finalWord, sep, replaceBefore, false);
        }
        sLastCommitCorrectable = false;

        return new CommitDecision(finalWord, replaceBefore, autoCorrected);
    }

    private static boolean matchesAsciiSpan(String beforeStr, String comp, CandidateItem item) {
        if (item == null) return false;
        String expectedAscii;
        if (item.replaceBeforeChars > 0) {
            if (beforeStr == null || beforeStr.length() < item.replaceBeforeChars) return false;
            expectedAscii = stripVietnameseAccents(
                    beforeStr.substring(beforeStr.length() - item.replaceBeforeChars) + comp);
        } else {
            expectedAscii = stripVietnameseAccents(comp);
        }
        return !expectedAscii.isEmpty() && expectedAscii.equals(stripVietnameseAccents(item.commitText));
    }

    private static CandidateItem queryBestPersonalHistoryCandidateLocked(
            int lang, String comp, String raw, String beforeStr, PrevContext prev,
            long effProx, String ignoreWord, int[] lowerCompCps, int mode) {
        if (!isHabitLearningEnabled(sAppCtx) || effProx == 0L || mode == MODE_OFF) {
            return null;
        }
        long histPtr = (lang == LANG_VI) ? sViHistoryPtr : sEnHistoryPtr;
        long histSess = (lang == LANG_VI) ? sViHistSessionPtr : sEnHistSessionPtr;
        long mainPtr = (lang == LANG_VI) ? sViMainPtr : sEnMainPtr;
        if (histPtr == 0L || histSess == 0L || mainPtr == 0L) {
            return null;
        }
        LinkedHashMap<String, CandidateItem> histMap = new LinkedHashMap<String, CandidateItem>(8);
        collectSuggestionsLocked(
                histPtr, mainPtr, effProx, histSess, comp, beforeStr, prev,
                true, DICT_SOURCE_HISTORY, false, 1.35f, histMap);
        if (lang == LANG_VI && raw != null && !raw.isEmpty() && !raw.equalsIgnoreCase(comp)) {
            collectSuggestionsLocked(
                    histPtr, mainPtr, effProx, histSess, raw, beforeStr, prev,
                    true, DICT_SOURCE_HISTORY, false, 1.30f, histMap);
        }
        CandidateItem best = null;
        for (CandidateItem item : histMap.values()) {
            if (item.replaceBeforeChars == 0 && ignoreWord != null && item.commitText.equalsIgnoreCase(ignoreWord)) {
                continue;
            }
            boolean asciiMatch = (lang == LANG_VI) && matchesAsciiSpan(beforeStr, comp, item);
            if (!asciiMatch) {
                int[] candCps = stringToCodePoints(item.commitText.toLowerCase(Locale.ROOT));
                float norm = sBackend.calcNormalizedScore(lowerCompCps, candCps, item.score);
                boolean closeTypoOfLearnedWord = item.score >= 175
                        && isEditDistanceAtMost(comp.toLowerCase(Locale.ROOT), item.commitText.toLowerCase(Locale.ROOT), 1);
                if (!closeTypoOfLearnedWord && norm < thresholdForMode(mode) * 0.80f) {
                    continue;
                }
            }
            if (best == null || item.score > best.score) {
                best = item;
            }
        }
        return best;
    }

    private static CandidateItem queryContextualViCompoundUpgradeLocked(
            String comp, String beforeStr, PrevContext prev, long effProx) {
        if (prev == null || prev.prevWords[0].length == 0 || effProx == 0L
                || sViMainPtr == 0L || sViSessionPtr == 0L) {
            return null;
        }
        CandidateItem best = null;
        if (isHabitLearningEnabled(sAppCtx) && sViHistoryPtr != 0L && sViHistSessionPtr != 0L) {
            best = scanCompoundUpgradeFromDictLocked(
                    sViHistoryPtr, sViMainPtr, effProx, sViHistSessionPtr,
                    comp, beforeStr, prev, DICT_SOURCE_HISTORY, 1.35f, best);
        }
        best = scanCompoundUpgradeFromDictLocked(
                sViMainPtr, sViMainPtr, effProx, sViSessionPtr,
                comp, beforeStr, prev, DICT_SOURCE_MAIN, 1.0f, best);
        return best;
    }

    private static CandidateItem scanCompoundUpgradeFromDictLocked(
            long dictPtr, long mainDictPtr, long proxPtr, long sessionPtr,
            String queryWord, String committedBefore, PrevContext prev,
            int sourceType, float weightMul, CandidateItem curBest) {
        String lowerQuery = queryWord.toLowerCase(Locale.ROOT);
        int[] input48 = toMinusOnePadded48(lowerQuery);
        int inputLen = lowerQuery.isEmpty() ? 0 : Math.min(MAX_WORD_LEN, lowerQuery.codePointCount(0, lowerQuery.length()));
        if (inputLen <= 0) return curBest;

        int[] outCount = new int[1];
        int[] outCps = new int[OUT_CP_LEN];
        int[] outScores = new int[MAX_RESULTS];
        int[] outSpaceIdx = new int[MAX_RESULTS];
        int[] outTypes = new int[MAX_RESULTS];
        int[] outAutoConf = new int[MAX_RESULTS];
        int[] outWordsInPrefix = new int[MAX_RESULTS];
        int[] outLmSpatial = new int[1];
        float[] inOutWeight = new float[]{AUTO_LANG_WEIGHT};
        int[] outFromType = new int[MAX_RESULTS];
        boolean[] outIsApron = new boolean[MAX_RESULTS];
        int[] xc = new int[MAX_WORD_LEN];
        int[] yc = new int[MAX_WORD_LEN];
        int[] tm = new int[MAX_WORD_LEN];
        int[] pids = new int[MAX_WORD_LEN];
        buildSynthesizedPointersLocked(input48, inputLen, xc, yc, tm);

        sBackend.querySuggestions(
                dictPtr, mainDictPtr, proxPtr, sessionPtr,
                xc, yc, tm, pids, input48, inputLen, SUGGEST_OPTIONS,
                prev.prevWords, prev.isBos,
                outCount, outCps, outScores, outSpaceIdx, outTypes, outAutoConf,
                outWordsInPrefix, outLmSpatial, inOutWeight,
                true, sourceType, false, outFromType, outIsApron, safeUptimeMillis());

        int count = Math.min(MAX_RESULTS, Math.max(0, outCount[0]));
        CandidateItem best = curBest;
        for (int i = 0; i < count; i++) {
            int wip = outWordsInPrefix[i];
            if (wip <= 0) continue; // Strictly require a true multi-word compound / bigram entry!
            String rawSug = extractSuggestionSlot(outCps, i).trim();
            if (rawSug.isEmpty() || !hasAccentedLetter(rawSug)) continue;
            int adjScore = Math.round(outScores[i] * weightMul);
            if (adjScore < 185) continue;
            CandidateItem resolved = resolveCompoundCandidate(committedBefore, rawSug, wip, adjScore, false);
            String casedCommit;
            if (resolved.replaceBeforeChars == 0) {
                if (!hasAccentedLetter(resolved.commitText)) continue;
                casedCommit = applyInputCase(resolved.commitText, queryWord);
            } else {
                int lastSp = resolved.commitText.lastIndexOf(' ');
                if (lastSp > 0 && lastSp + 1 < resolved.commitText.length()) {
                    casedCommit = resolved.commitText.substring(0, lastSp + 1)
                            + applyInputCase(resolved.commitText.substring(lastSp + 1), queryWord);
                } else {
                    casedCommit = resolved.commitText;
                }
            }
            CandidateItem cand = new CandidateItem(casedCommit, casedCommit, resolved.replaceBeforeChars, adjScore, false);
            if (!matchesAsciiSpan(committedBefore, queryWord, cand)) continue;
            if (best == null || cand.score > best.score) {
                best = cand;
            }
        }
        return best;
    }

    private static List<String> nativeAnswers(int[] outCodes, int count) {
        ArrayList<String> out = new ArrayList<String>(count);
        for (int i = 0; i < count; i++) {
            out.add(extractSuggestionSlot(outCodes, i).trim().toLowerCase(Locale.ROOT));
        }
        return out;
    }

    /**
     * What an unknown word becomes in this mode, or null to keep it. A word this mode would repair is not learned; any
     * other new word is, so names and slang stick.
     */
    private static String pickRepairLocked(int lang, String lowerComp, String raw, List<String> natives, int mode) {
        final long dict = lang == LANG_VI ? sViMainPtr : sEnMainPtr;
        GBramsTypoRepair.Words words = new GBramsTypoRepair.Words() {
            @Override
            public int commonness(String word) {
                return sBackend.getProbability(dict, stringToCodePoints(word));
            }
        };
        boolean vi = lang == LANG_VI;
        boolean telex = vi && getViInputMethod(sAppCtx) != METHOD_VNI;
        String keys = raw != null ? raw.toLowerCase(Locale.ROOT) : "";
        // "anh" typed on the English keyboard is Vietnamese, not a slip of "any".
        if (!vi && sViMainPtr != 0L && isSmartSpellCheckEnabled(sAppCtx)
                && sBackend.getProbability(sViMainPtr, stringToCodePoints(lowerComp)) >= GBramsTypoRepair.COMMON_FLEXIBLE) {
            return null;
        }
        String repair = GBramsTypoRepair.pick(lowerComp, keys, natives, vi, telex, mode != MODE_AGGRESSIVE, words);
        if (repair != null) sLastCommitCorrectable = true;
        return repair;
    }

    private static boolean isRepairLocked(int lang, String lowerComp, String raw, String candidate, int mode) {
        String low = candidate.toLowerCase(Locale.ROOT);
        return low.equals(pickRepairLocked(lang, lowerComp, raw, Collections.singletonList(low), mode));
    }

    private static int pickHighestScoreSlot(int[] outCodes, int[] outScores, int count, String ignoreWord) {
        int bestSlot = -1;
        int bestScore = Integer.MIN_VALUE;
        for (int i = 0; i < count; i++) {
            String s = extractSuggestionSlot(outCodes, i).trim();
            if (s.isEmpty()) continue;
            if (ignoreWord != null && s.equalsIgnoreCase(ignoreWord)) continue;
            int sc = outScores[i];
            if (bestSlot < 0 || sc >= bestScore) {
                bestScore = sc;
                bestSlot = i;
            }
        }
        return bestSlot;
    }

    private static CandidateItem pickBestCandidate(LinkedHashMap<String, CandidateItem> map) {
        CandidateItem best = null;
        for (CandidateItem item : map.values()) {
            if (best == null || item.score > best.score) {
                best = item;
            }
        }
        return best;
    }

    private static boolean isEligibleTokenForAutoCorrect(String word) {
        int n = word.length();
        if (n < 2 || n > 32) return false;
        for (int i = 0; i < n; i++) {
            char c = word.charAt(i);
            // API, VND, useState, eBay: capitals inside a word are typed on purpose.
            if (i > 0 && Character.isUpperCase(c)) return false;
            if ((c >= '0' && c <= '9') || c == '@' || c == '/' || c == ':' || c == '_' || c == '.') {
                return false;
            }
        }
        return true;
    }

    // =========================================================================
    // BACKSPACE REVERT & HABIT LEARNER (N-GRAM + FORGETTING CURVE)
    // =========================================================================

    public static RevertAction tryRevertOnBackspace(CharSequence surroundingBeforeCursor, boolean canLearn) {
        return tryRevertOnBackspace(surroundingBeforeCursor, canLearn, isInstantBackspaceRevert(sAppCtx));
    }

    public static RevertAction tryRevertOnBackspace(CharSequence surroundingBeforeCursor, boolean canLearn, boolean instantRevert) {
        synchronized (ENGINE_LOCK) {
            PendingRevert rev = sPendingRevert;
            sPendingRevert = null;
            if (rev == null || surroundingBeforeCursor == null) {
                return null;
            }
            String before = surroundingBeforeCursor.toString();
            String expectedSuffix = rev.committedWord + rev.separator;
            if (expectedSuffix.isEmpty() || !before.endsWith(expectedSuffix)) {
                return null;
            }

            if (rev.committedWord != null && !rev.committedWord.isEmpty()
                    && shouldStripSeparatorFirstPure(rev.separator, instantRevert, rev.separatorStripped)) {
                // Step 1: drop only the separator, keep the correction, stay armed for step 2.
                int sepLen = rev.separator.length();
                if (canLearn && isHabitLearningEnabled(sAppCtx) && sReady) {
                    deleteTrailingLocked(sepLen);
                }
                sPendingRevert = new PendingRevert(
                        rev.lang, rev.originalInput, rev.restoreFullText, rev.committedWord, "",
                        rev.wasSpecial, rev.wasShortcut, true);
                return new RevertAction(sepLen, "", true);
            }

            if (rev.wasShortcut) {
                sSuppressedShortcutToken = rev.restoreFullText;
                if (canLearn && isHabitLearningEnabled(sAppCtx) && sReady) {
                    deleteTrailingLocked(expectedSuffix.length());
                    sSentenceBuf.append(rev.restoreFullText);
                    sRealtimeCoveredLen = sSentenceBuf.length();
                }
                return new RevertAction(expectedSuffix.length(), rev.restoreFullText);
            }

            if (rev.wasSpecial && sWrongSpecialCount < 10) {
                sWrongSpecialCount++;
                persistIntPref(PREF_WRONG_SPECIAL_COUNT, sWrongSpecialCount);
            }

            if (canLearn && isHabitLearningEnabled(sAppCtx) && sReady) {
                ensureUserSelfCorrectionsLoadedLocked(sAppCtx);
                if (rev.originalInput != null) {
                    String lowOrig = rev.originalInput.toLowerCase(Locale.ROOT);
                    if (sUserSelfCorrections.remove(lowOrig) != null) {
                        persistUserSelfCorrectionsLocked(sAppCtx);
                    }
                }
                deleteTrailingLocked(expectedSuffix.length());
                String[] rejected = rev.committedWord.trim().isEmpty()
                        ? new String[0]
                        : rev.committedWord.trim().split("\\s+");
                for (String r : rejected) {
                    cancelPendingHistoryWriteLocked(rev.lang, stripOuterPunctuation(r).toLowerCase(Locale.ROOT));
                }
                for (int p = 0; p < Math.max(1, rejected.length) && !sClauseTokens.isEmpty(); p++) {
                    sClauseTokens.remove(sClauseTokens.size() - 1);
                }
                popRecentTokensLocked(Math.max(1, rejected.length));
                boostWordIntoHistoryLocked(rev.lang, rev.originalInput);
                sSentenceBuf.append(rev.restoreFullText);
                sRealtimeCoveredLen = sSentenceBuf.length();
            }

            return new RevertAction(expectedSuffix.length(), rev.restoreFullText);
        }
    }

    public static void onCandidatePickedForLearning(
            int lang, CandidateItem item, String separator, boolean canLearn) {
        if (item == null) return;
        synchronized (ENGINE_LOCK) {
            sPendingRevert = null;
            resetComposingStateLocked();
            if (canLearn && isHabitLearningEnabled(sAppCtx)) {
                learnCommittedRealtimeLocked(
                        lang, item.commitText, separator != null ? separator : "", item.replaceBeforeChars, true);
            }
        }
    }

    public static void feedCommittedTextForLearning(int lang, String committedText, boolean canLearn) {
        if (!canLearn || committedText == null || committedText.isEmpty()) return;
        synchronized (ENGINE_LOCK) {
            if (!isHabitLearningEnabled(sAppCtx)) return;
            appendCommittedLocked(lang, committedText);
            scanBufferedIdentitiesProgressivelyLocked(lang, false);
        }
    }

    public static void onEditorContextReset(Context ctx, int activeLang, boolean canLearn) {
        boolean needFlush = false;
        synchronized (ENGINE_LOCK) {
            sPendingRevert = null;
            resetComposingStateLocked();
            Context effCtx = ctx != null ? ctx : sAppCtx;
            if (canLearn && isHabitLearningEnabled(effCtx) && sSentenceBuf.length() > 0) {
                finalizeBufferedSentenceLocked(activeLang >= 0 ? activeLang : sComposingLang);
            }
            sSentenceBuf.setLength(0);
            sRealtimeCoveredLen = 0;
            sIdentityScannedLen = 0;
            sLastFlushedEmailStem = "";
            sCarryIdentityContextWord = "";
            sClauseTokens.clear();
            sRecentTokens.clear();
            sPendingDeletedTypo = null;
            drainDueHistoryWritesLocked(true);
            needFlush = sReady && sHistoryDirty;
        }
        if (needFlush) {
            long now = safeUptimeMillis();
            if (shouldFlushHistoryImmediately(false, true, now, sLastHistoryFlushUptimeMs)) {
                scheduleHistoryFlushAsync();
            }
        }
    }

    public static final long HISTORY_FLUSH_COALESCE_MS = 15_000L;
    private static final AtomicBoolean sFlushInFlight = new AtomicBoolean(false);
    private static volatile long sLastHistoryFlushUptimeMs = 0L;

    public static boolean shouldFlushHistoryImmediately(
            boolean forceNow, boolean historyDirty, long nowUptimeMs, long lastFlushUptimeMs) {
        if (!historyDirty) return false;
        if (forceNow || lastFlushUptimeMs <= 0L) return true;
        return (nowUptimeMs - lastFlushUptimeMs) >= HISTORY_FLUSH_COALESCE_MS;
    }

    public static void onImeDeactivate(Context ctx, int activeLang, boolean canLearn) {
        boolean needFlushNow = false;
        synchronized (ENGINE_LOCK) {
            sPendingRevert = null;
            resetComposingStateLocked();
            if (canLearn && isHabitLearningEnabled(ctx) && sReady && sSentenceBuf.length() > 0) {
                finalizeBufferedSentenceLocked(activeLang);
            }
            sSentenceBuf.setLength(0);
            sRealtimeCoveredLen = 0;
            sIdentityScannedLen = 0;
            sClauseTokens.clear();
            sRecentTokens.clear();
            drainDueHistoryWritesLocked(true);
            needFlushNow = sReady && sHistoryDirty;
        }
        if (needFlushNow) {
            scheduleHistoryFlushAsync();
        }
    }

    public static void flushPendingHistoryAsync() {
        boolean dirty;
        synchronized (ENGINE_LOCK) {
            if (sReady && sSentenceBuf.length() > 0 && isHabitLearningEnabled(sAppCtx)) {
                finalizeBufferedSentenceLocked(sComposingLang);
                sSentenceBuf.setLength(0);
                sRealtimeCoveredLen = 0;
                sClauseTokens.clear();
            }
            if (sReady) drainDueHistoryWritesLocked(true);
            dirty = sHistoryDirty && sReady;
        }
        if (dirty) {
            scheduleHistoryFlushAsync();
        }
    }

    /**
     * Synchronously commits any buffered sentence, flushes Vietnamese & English history dictionaries
     * atomically (with .bak safety), and commits sentence counters before Backup export or GitHub OTA install.
     */
    public static void flushLearnedHabitsNow(Context ctx) {
        Context effCtx = resolveStorageContext(ctx != null ? ctx : sAppCtx);
        synchronized (ENGINE_LOCK) {
            if (sReady) {
                drainDueHistoryWritesLocked(true);
                if (sSentenceBuf.length() > 0 && isHabitLearningEnabled(effCtx)) {
                    finalizeBufferedSentenceLocked(sComposingLang);
                }
                sSentenceBuf.setLength(0);
                sRealtimeCoveredLen = 0;
                sClauseTokens.clear();
                if (sViHistoryPtr != 0L && sViHistPath != null) {
                    boolean gc = sBackend.needsGc(sViHistoryPtr, true);
                    flushDictAtomicLocked(sBackend, sViHistoryPtr, sViHistPath, gc);
                }
                if (sEnHistoryPtr != 0L && sEnHistPath != null) {
                    boolean gc = sBackend.needsGc(sEnHistoryPtr, true);
                    flushDictAtomicLocked(sBackend, sEnHistoryPtr, sEnHistPath, gc);
                }
                sHistoryDirty = false;
                sLastHistoryFlushUptimeMs = safeUptimeMillis();
            }
            if (effCtx != null) {
                SharedPreferences sp = BramsPrefs.get(effCtx);
                if (sp != null) {
                    sp.edit()
                            .putInt(PREF_WRONG_SPECIAL_COUNT, sWrongSpecialCount)
                            .putInt(PREF_NORMAL_SENTENCE_COUNT, sNormalSentenceCount)
                            .putInt(PREF_NON_ACCENT_SENTENCE_COUNT, sNonAccentSentenceCount)
                            .putString(PREF_USER_SELF_CORRECTIONS, encodeUserSelfCorrectionsLocked())
                            .commit();
                }
            }
        }
        syncPendingHistoryFiles();
    }

    private static void ensureInitializedReady(Context ctx, long maxWaitMs) {
        if (sReady || ctx == null) return;
        ensureInitializedAsync(ctx);
        long deadline = safeUptimeMillis() + Math.max(50L, maxWaitMs);
        while (!sReady && sInitRunning && safeUptimeMillis() < deadline) {
            try {
                Thread.sleep(15L);
            } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
                break;
            }
        }
    }

    private static final char[] B64_ALPHABET =
            "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/".toCharArray();
    private static final int[] B64_INV = new int[128];
    static {
        Arrays.fill(B64_INV, -1);
        for (int i = 0; i < B64_ALPHABET.length; i++) {
            B64_INV[B64_ALPHABET[i]] = i;
        }
        B64_INV['='] = -2;
    }

    public static String encodeBase64Pure(byte[] data) {
        if (data == null || data.length == 0) return "";
        int len = data.length;
        StringBuilder sb = new StringBuilder(((len + 2) / 3) * 4);
        int i = 0;
        while (i < len) {
            int b0 = data[i++] & 0xFF;
            int b1 = (i < len) ? (data[i++] & 0xFF) : -1;
            int b2 = (i < len) ? (data[i++] & 0xFF) : -1;
            sb.append(B64_ALPHABET[b0 >>> 2]);
            if (b1 < 0) {
                sb.append(B64_ALPHABET[(b0 & 0x03) << 4]);
                sb.append("==");
            } else if (b2 < 0) {
                sb.append(B64_ALPHABET[((b0 & 0x03) << 4) | (b1 >>> 4)]);
                sb.append(B64_ALPHABET[(b1 & 0x0F) << 2]);
                sb.append('=');
            } else {
                sb.append(B64_ALPHABET[((b0 & 0x03) << 4) | (b1 >>> 4)]);
                sb.append(B64_ALPHABET[((b1 & 0x0F) << 2) | (b2 >>> 6)]);
                sb.append(B64_ALPHABET[b2 & 0x3F]);
            }
        }
        return sb.toString();
    }

    public static byte[] decodeBase64Pure(String b64) {
        if (b64 == null) return null;
        int n = b64.length();
        if (n == 0) return new byte[0];
        int[] quad = new int[4];
        int qLen = 0;
        java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream((n * 3) / 4 + 4);
        boolean seenPad = false;
        for (int i = 0; i < n; i++) {
            char c = b64.charAt(i);
            if (c == ' ' || c == '\n' || c == '\r' || c == '\t') continue;
            if (c >= 128) return null;
            int v = B64_INV[c];
            if (v == -1) return null;
            if (v == -2) {
                seenPad = true;
            } else if (seenPad) {
                return null;
            }
            quad[qLen++] = v;
            if (qLen == 4) {
                if (quad[0] < 0 || quad[1] < 0) return null;
                bos.write((quad[0] << 2) | (quad[1] >>> 4));
                if (quad[2] >= 0) {
                    bos.write(((quad[1] & 0x0F) << 4) | (quad[2] >>> 2));
                    if (quad[3] >= 0) {
                        bos.write(((quad[2] & 0x03) << 6) | quad[3]);
                    }
                } else if (quad[3] >= 0) {
                    return null;
                }
                qLen = 0;
            }
        }
        if (qLen != 0) return null;
        return bos.toByteArray();
    }

    private static File resolveHabitDirLocked(Context ctx) {
        if (sViHistPath != null) {
            File p = new File(sViHistPath).getParentFile();
            if (p != null) return p;
        }
        Context eff = resolveStorageContext(ctx != null ? ctx : sAppCtx);
        return eff != null ? new File(eff.getFilesDir(), "smart_ime") : null;
    }

    private static byte[] readDictWithBakFallback(File primary, int maxBytes) {
        if (primary == null) return null;
        byte[] out = packDictPath(primary, maxBytes);
        if (out == null) out = packDictPath(new File(primary.getAbsolutePath() + ".bak"), maxBytes);
        return out;
    }

    private static byte[] readCappedFileWithBakFallback(File primary, int maxBytes) {
        if (primary == null) return null;
        File candidate = (primary.isFile() && primary.length() > 0L)
                ? primary
                : new File(primary.getAbsolutePath() + ".bak");
        if (!candidate.isFile()) return null;
        long len = candidate.length();
        if (len <= 0L || len > maxBytes) return null;
        java.io.FileInputStream in = null;
        try {
            byte[] buf = new byte[(int) len];
            in = new java.io.FileInputStream(candidate);
            int off = 0;
            while (off < buf.length) {
                int r = in.read(buf, off, buf.length - off);
                if (r <= 0) break;
                off += r;
            }
            return off == buf.length ? buf : Arrays.copyOf(buf, off);
        } catch (Throwable ignore) {
            return null;
        } finally {
            try { if (in != null) in.close(); } catch (Throwable ignore) {}
        }
    }

    /** Exports learned Vietnamese & English history dictionaries, user blacklist, and habit counters for Backup. */
    public static Map<String, Object> exportHabitStore(Context ctx) {
        flushLearnedHabitsNow(ctx);
        Context effCtx = resolveStorageContext(ctx != null ? ctx : sAppCtx);
        synchronized (ENGINE_LOCK) {
            Map<String, Object> out = new LinkedHashMap<String, Object>();
            File dir = resolveHabitDirLocked(effCtx);
            if (dir != null) {
                File viF = sViHistPath != null ? new File(sViHistPath) : new File(dir, "UserHistoryDictionary.vi.dict");
                File enF = sEnHistPath != null ? new File(sEnHistPath) : new File(dir, "UserHistoryDictionary.en.dict");
                File blF = sUserBlacklistPath != null ? new File(sUserBlacklistPath) : new File(dir, "user_blacklist.bin");
                byte[] viBytes = readDictWithBakFallback(viF, 6 * 1024 * 1024);
                if (viBytes != null && viBytes.length > 0) {
                    out.put("vi_history_b64", encodeBase64Pure(viBytes));
                }
                byte[] enBytes = readDictWithBakFallback(enF, 6 * 1024 * 1024);
                if (enBytes != null && enBytes.length > 0) {
                    out.put("en_history_b64", encodeBase64Pure(enBytes));
                }
                byte[] blBytes = readCappedFileWithBakFallback(blF, 2 * 1024 * 1024);
                if (blBytes != null && blBytes.length > 0) {
                    out.put("user_blacklist_b64", encodeBase64Pure(blBytes));
                }
            }
            int wrongCnt = sWrongSpecialCount;
            int normCnt = sNormalSentenceCount;
            int nonAccCnt = sNonAccentSentenceCount;
            if (!sReady && effCtx != null) {
                SharedPreferences sp = BramsPrefs.get(effCtx);
                if (sp != null) {
                    wrongCnt = sp.getInt(PREF_WRONG_SPECIAL_COUNT, wrongCnt);
                    normCnt = sp.getInt(PREF_NORMAL_SENTENCE_COUNT, normCnt);
                    nonAccCnt = sp.getInt(PREF_NON_ACCENT_SENTENCE_COUNT, nonAccCnt);
                }
            }
            ensureUserSelfCorrectionsLoadedLocked(effCtx);
            ensureLearnedIdentitiesLoadedLocked(effCtx);
            out.put("wrong_special_count", Integer.valueOf(wrongCnt));
            out.put("normal_sentence_count", Integer.valueOf(normCnt));
            out.put("non_accent_sentence_count", Integer.valueOf(nonAccCnt));
            out.put("user_self_corrections", encodeUserSelfCorrectionsLocked());
            out.put("learned_identities", encodeLearnedIdentitiesLocked());
            return out;
        }
    }

    private static boolean validateRestoredHistoryCandidateLocked(File dir, String tmpName, byte[] payload) {
        if (dir == null || payload == null || payload.length < 6 || payload.length > 6 * 1024 * 1024) {
            return false;
        }
        if (!sReady) {
            return true;
        }
        File probe = new File(dir, tmpName);
        try {
            if (!unpackDictPath(payload, probe)) return false;
            long ptr = openValidHistoryLocked(sBackend, probe);
            if (ptr == 0L) return false;
            sBackend.closeDict(ptr);
            return true;
        } catch (Throwable err) {
            return false;
        } finally {
            deleteDictPath(probe);
            deleteDictPath(new File(probe.getAbsolutePath() + ".bak"));
        }
    }

    /** Atomically restores learned Vietnamese & English history dictionaries, user blacklist, and habit counters. */
    public static boolean restoreHabitStore(Context ctx, Map<String, Object> habitMap) {
        if (habitMap == null || habitMap.isEmpty()) return false;
        if (ctx != null && sInitRunning) {
            ensureInitializedReady(ctx, 1500L);
        }
        Context effCtx = resolveStorageContext(ctx != null ? ctx : sAppCtx);
        synchronized (ENGINE_LOCK) {
            File dir = resolveHabitDirLocked(effCtx);
            if (dir != null && !dir.exists()) {
                dir.mkdirs();
            }
            boolean applied = false;
            sPendingRevert = null;
            sSentenceBuf.setLength(0);
            sPendingHistoryWrites.clear();
            sUndoableBoost = null;
            sRecentTokens.clear();
            sHistoryDirty = false;

            Object viObj = habitMap.get("vi_history_b64");
            if (dir != null && viObj instanceof String && !((String) viObj).isEmpty()) {
                byte[] viBytes = decodeBase64Pure((String) viObj);
                if (validateRestoredHistoryCandidateLocked(dir, "vi_restore_probe.tmp", viBytes)) {
                    File viTarget = sViHistPath != null ? new File(sViHistPath) : new File(dir, "UserHistoryDictionary.vi.dict");
                    if (sReady) {
                        if (sViHistSessionPtr != 0L) {
                            sBackend.closeSession(sViHistSessionPtr);
                            sViHistSessionPtr = 0L;
                        }
                        if (sViHistoryPtr != 0L) {
                            sBackend.closeDict(sViHistoryPtr);
                            sViHistoryPtr = 0L;
                        }
                    }
                    try {
                        applied = unpackDictPath(viBytes, viTarget);
                    } catch (Throwable ignore) {}
                    if (sReady) {
                        sViHistoryPtr = openOrCreateHistoryLocked(sBackend, viTarget, "UserHistoryDictionary.vi", "vi");
                        if (sViHistoryPtr != 0L) {
                            sViHistSessionPtr = sBackend.openSession("vi", sViHistoryPtr, 0L);
                        }
                    }
                }
            }

            Object enObj = habitMap.get("en_history_b64");
            if (dir != null && enObj instanceof String && !((String) enObj).isEmpty()) {
                byte[] enBytes = decodeBase64Pure((String) enObj);
                if (validateRestoredHistoryCandidateLocked(dir, "en_restore_probe.tmp", enBytes)) {
                    File enTarget = sEnHistPath != null ? new File(sEnHistPath) : new File(dir, "UserHistoryDictionary.en.dict");
                    if (sReady) {
                        if (sEnHistSessionPtr != 0L) {
                            sBackend.closeSession(sEnHistSessionPtr);
                            sEnHistSessionPtr = 0L;
                        }
                        if (sEnHistoryPtr != 0L) {
                            sBackend.closeDict(sEnHistoryPtr);
                            sEnHistoryPtr = 0L;
                        }
                    }
                    try {
                        applied = unpackDictPath(enBytes, enTarget) || applied;
                    } catch (Throwable ignore) {}
                    if (sReady) {
                        sEnHistoryPtr = openOrCreateHistoryLocked(sBackend, enTarget, "UserHistoryDictionary.en", "en");
                        if (sEnHistoryPtr != 0L) {
                            sEnHistSessionPtr = sBackend.openSession("en", sEnHistoryPtr, 0L);
                        }
                    }
                }
            }

            Object blObj = habitMap.get("user_blacklist_b64");
            if (dir != null && blObj instanceof String && !((String) blObj).isEmpty()) {
                byte[] blBytes = decodeBase64Pure((String) blObj);
                if (blBytes != null && blBytes.length > 0 && blBytes.length <= 2 * 1024 * 1024) {
                    File blTarget = sUserBlacklistPath != null ? new File(sUserBlacklistPath) : new File(dir, "user_blacklist.bin");
                    try {
                        writeBytesAtomic(blTarget, blBytes);
                        applied = true;
                        if (sReady) {
                            File packFile = new File(dir, "smart_dict_pack.bin");
                            ParsedWordList bl = readPackedWordList(
                                    packFile, SmartNativeBridge.OFF_BLACKLIST_TXT, (int) SmartNativeBridge.LEN_BLACKLIST_TXT);
                            sBackend.reinitBlacklist(bl.flatCodes, bl.lengths, bl.count, blTarget.getAbsolutePath());
                        }
                    } catch (Throwable ignore) {}
                }
            }

            if (habitMap.get("wrong_special_count") instanceof Number) {
                sWrongSpecialCount = Math.max(0, ((Number) habitMap.get("wrong_special_count")).intValue());
                applied = true;
            }
            if (habitMap.get("normal_sentence_count") instanceof Number) {
                sNormalSentenceCount = Math.max(0, ((Number) habitMap.get("normal_sentence_count")).intValue());
                applied = true;
            }
            if (habitMap.get("non_accent_sentence_count") instanceof Number) {
                sNonAccentSentenceCount = Math.max(0, ((Number) habitMap.get("non_accent_sentence_count")).intValue());
                applied = true;
            }
            if (habitMap.get("user_self_corrections") instanceof String) {
                decodeUserSelfCorrectionsLocked((String) habitMap.get("user_self_corrections"));
                sUserSelfCorrectionsLoaded = true;
                applied = true;
            }
            if (habitMap.get("learned_identities") instanceof String) {
                decodeLearnedIdentitiesLocked((String) habitMap.get("learned_identities"));
                sLearnedIdentitiesLoaded = true;
                applied = true;
            }
            if (effCtx != null) {
                SharedPreferences sp = BramsPrefs.get(effCtx);
                if (sp != null) {
                    sp.edit()
                            .putInt(PREF_WRONG_SPECIAL_COUNT, sWrongSpecialCount)
                            .putInt(PREF_NORMAL_SENTENCE_COUNT, sNormalSentenceCount)
                            .putInt(PREF_NON_ACCENT_SENTENCE_COUNT, sNonAccentSentenceCount)
                            .putString(PREF_USER_SELF_CORRECTIONS, encodeUserSelfCorrectionsLocked())
                            .putString(PREF_LEARNED_IDENTITIES, encodeLearnedIdentitiesLocked())
                            .commit();
                }
            }
            return applied;
        }
    }

    private static void scheduleHistoryFlushAsync() {
        if (!sFlushInFlight.compareAndSet(false, true)) return;
        Thread flusher = new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    // A word learned while the file was being written is written too.
                    do {
                        flushDirtyHistoryToDisk();
                        syncPendingHistoryFiles();
                    } while (sHistoryDirty && sReady);
                } finally {
                    sFlushInFlight.set(false);
                }
            }
        }, "gbrams-smart-flush");
        flusher.setDaemon(true);
        flusher.start();
    }

    private static void flushDirtyHistoryToDisk() {
        synchronized (ENGINE_LOCK) {
            if (sReady) drainDueHistoryWritesLocked(true);
            if (!sHistoryDirty || !sReady) return;
            if (sViHistoryPtr != 0L && sViHistPath != null) {
                boolean gc = sBackend.needsGc(sViHistoryPtr, true);
                flushDictAtomicLocked(sBackend, sViHistoryPtr, sViHistPath, gc);
            }
            if (sEnHistoryPtr != 0L && sEnHistPath != null) {
                boolean gc = sBackend.needsGc(sEnHistoryPtr, true);
                flushDictAtomicLocked(sBackend, sEnHistoryPtr, sEnHistPath, gc);
            }
            sHistoryDirty = false;
            sLastHistoryFlushUptimeMs = safeUptimeMillis();
        }
    }

    public static void clearLearnedHabits(Context ctx) {
        Context storageCtx = resolveStorageContext(ctx != null ? ctx : sAppCtx);
        synchronized (ENGINE_LOCK) {
            sPendingRevert = null;
            sSentenceBuf.setLength(0);
            sRealtimeCoveredLen = 0;
            sIdentityScannedLen = 0;
            sLastFlushedEmailStem = "";
            sCarryIdentityContextWord = "";
            sClauseTokens.clear();
            sRecentTokens.clear();
            sPendingHistoryWrites.clear();
            sUndoableBoost = null;
            sOovSightings.clear();
            sUserSelfCorrections.clear();
            sUserSelfCorrectionsLoaded = true;
            sLearnedIdentities.clear();
            sLearnedIdentitiesLoaded = true;
            sPendingDeletedTypo = null;
            sWrongSpecialCount = 0;
            sNormalSentenceCount = 0;
            sNonAccentSentenceCount = 0;
            sHistoryDirty = false;

            if (storageCtx != null) {
                SharedPreferences sp = BramsPrefs.get(storageCtx);
                if (sp != null) {
                    sp.edit()
                            .putInt(PREF_WRONG_SPECIAL_COUNT, 0)
                            .putInt(PREF_NORMAL_SENTENCE_COUNT, 0)
                            .putInt(PREF_NON_ACCENT_SENTENCE_COUNT, 0)
                            .remove(PREF_USER_SELF_CORRECTIONS)
                            .remove(PREF_LEARNED_IDENTITIES)
                            .apply();
                }
            }

            if (!sReady) {
                if (storageCtx != null) {
                    File dir = new File(storageCtx.getFilesDir(), "smart_ime");
                    deleteDictPath(new File(dir, "UserHistoryDictionary.vi.dict"));
                    deleteDictPath(new File(dir, "UserHistoryDictionary.vi.dict.bak"));
                    deleteDictPath(new File(dir, "UserHistoryDictionary.vi.dict.tmp"));
                    deleteDictPath(new File(dir, "UserHistoryDictionary.en.dict"));
                    deleteDictPath(new File(dir, "UserHistoryDictionary.en.dict.bak"));
                    deleteDictPath(new File(dir, "UserHistoryDictionary.en.dict.tmp"));
                    new File(dir, "user_blacklist.bin").delete();
                    new File(dir, "user_blacklist.bin.bak").delete();
                }
                return;
            }
            NativeBackend b = sBackend;
            if (sViHistSessionPtr != 0L) {
                b.closeSession(sViHistSessionPtr);
                sViHistSessionPtr = 0L;
            }
            if (sViHistoryPtr != 0L) {
                b.closeDict(sViHistoryPtr);
                sViHistoryPtr = 0L;
            }
            if (sEnHistSessionPtr != 0L) {
                b.closeSession(sEnHistSessionPtr);
                sEnHistSessionPtr = 0L;
            }
            if (sEnHistoryPtr != 0L) {
                b.closeDict(sEnHistoryPtr);
                sEnHistoryPtr = 0L;
            }
            if (sViHistPath != null) {
                deleteDictPath(new File(sViHistPath));
                deleteDictPath(new File(sViHistPath + ".bak"));
                deleteDictPath(new File(sViHistPath + ".tmp"));
                sViHistoryPtr = openOrCreateHistoryLocked(b, new File(sViHistPath), "UserHistoryDictionary.vi", "vi");
                if (sViHistoryPtr != 0L) {
                    sViHistSessionPtr = b.openSession("vi", sViHistoryPtr, 0L);
                }
            }
            if (sEnHistPath != null) {
                deleteDictPath(new File(sEnHistPath));
                deleteDictPath(new File(sEnHistPath + ".bak"));
                deleteDictPath(new File(sEnHistPath + ".tmp"));
                sEnHistoryPtr = openOrCreateHistoryLocked(b, new File(sEnHistPath), "UserHistoryDictionary.en", "en");
                if (sEnHistoryPtr != 0L) {
                    sEnHistSessionPtr = b.openSession("en", sEnHistoryPtr, 0L);
                }
            }
            if (sUserBlacklistPath != null) {
                new File(sUserBlacklistPath).delete();
                new File(sUserBlacklistPath + ".bak").delete();
            }
        }
    }

    private static boolean isVietnameseInitialConsonant(char lower) {
        switch (lower) {
            case 'b': case 'c': case 'd': case 'g': case 'h': case 'k': case 'l': case 'm':
            case 'n': case 'p': case 'q': case 'r': case 's': case 't': case 'v': case 'x':
                return true;
            default:
                return false;
        }
    }

    private static boolean isAsciiVowelOrY(char lower) {
        return lower == 'a' || lower == 'e' || lower == 'i' || lower == 'o' || lower == 'u' || lower == 'y';
    }

    private static boolean isSingleSyllableViDigraph(String twoLower) {
        return "ch".equals(twoLower) || "gh".equals(twoLower) || "gi".equals(twoLower)
                || "kh".equals(twoLower) || "ng".equals(twoLower) || "nh".equals(twoLower)
                || "ph".equals(twoLower) || "qu".equals(twoLower) || "th".equals(twoLower)
                || "tr".equals(twoLower);
    }

    private static boolean isAbbrevPrefixDigraph(String twoLower) {
        return "ng".equals(twoLower) || "nh".equals(twoLower) || "th".equals(twoLower)
                || "tr".equals(twoLower) || "ch".equals(twoLower) || "kh".equals(twoLower)
                || "ph".equals(twoLower) || "gh".equals(twoLower);
    }

    private static boolean startsWithCommonEnglishCluster(String rawLower) {
        if (rawLower.length() < 2) return false;
        String p2 = rawLower.substring(0, 2);
        return "st".equals(p2) || "sp".equals(p2) || "sl".equals(p2) || "sw".equals(p2)
                || "sc".equals(p2) || "sk".equals(p2) || "sm".equals(p2) || "sn".equals(p2)
                || "bl".equals(p2) || "br".equals(p2) || "cl".equals(p2) || "cr".equals(p2)
                || "dr".equals(p2) || "fl".equals(p2) || "fr".equals(p2) || "gl".equals(p2)
                || "gr".equals(p2) || "pl".equals(p2) || "pr".equals(p2);
    }

    private static boolean hasVietnameseDiacritic(String s) {
        if (s == null) return false;
        for (int i = 0, n = s.length(); i < n; i++) {
            char c = s.charAt(i);
            if (c == '\u0111' || c == '\u0110' || (c >= '\u00c0' && c <= '\u1ef9')) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasExplicitViToneOrHorn(String composed) {
        if (composed == null) return false;
        for (int i = 0, n = composed.length(); i < n; i++) {
            char c = Character.toLowerCase(composed.charAt(i));
            if (c == '\u00ea' || c == '\u00f4' || c == '\u00e2') continue;
            if (c == '\u0111' || (c >= '\u00c0' && c <= '\u1ef9')) {
                return true;
            }
        }
        return false;
    }

    private static String replayUnikeyRawLocked(String rawSegment) {
        if (rawSegment == null || rawSegment.isEmpty()) return "";
        sBackend.vietReset();
        StringBuilder fb = new StringBuilder(rawSegment.length());
        for (int i = 0; i < rawSegment.length(); i++) {
            char ch = rawSegment.charAt(i);
            int res = ch < 128 ? sBackend.vietProcess(ch) : 0;
            if (ch >= 128) {
                sBackend.vietPass(ch);
            }
            if (res == 0) {
                fb.append(ch);
            } else {
                String proc = sBackend.vietGetProcessedString();
                fb.setLength(0);
                fb.append(proc);
            }
        }
        return fb.toString();
    }

    private static int resolveAbbrevSplitIndex(String rawLower) {
        if (rawLower.length() < 3) return -1;
        char c0 = rawLower.charAt(0);
        char c1 = rawLower.charAt(1);
        if (!isVietnameseInitialConsonant(c0)) return -1;
        String first2 = rawLower.substring(0, 2);
        if (!isSingleSyllableViDigraph(first2)) {
            if (!isAsciiVowelOrY(c1) && Character.isLetter(c1) && c1 != c0) {
                return 1;
            }
            return -1;
        }
        if (rawLower.length() >= 4 && isAbbrevPrefixDigraph(first2)) {
            char c2 = rawLower.charAt(2);
            if (!isAsciiVowelOrY(c2) && Character.isLetter(c2)
                    && !(first2.equals("ng") && c2 == 'h')) {
                return 2;
            }
        }
        return -1;
    }

    private static boolean hasTrailingDoubleTelexUndo(String rawLower) {
        int n = rawLower != null ? rawLower.length() : 0;
        if (n < 4) return false;
        char last = rawLower.charAt(n - 1);
        if (last != rawLower.charAt(n - 2)) return false;
        return last == 's' || last == 'f' || last == 'r' || last == 'x' || last == 'j' || last == 'w';
    }

    private static String replayWithPrefixFallbackLocked(String rawNow) {
        String low = rawNow.toLowerCase(Locale.ROOT);
        if (hasTrailingDoubleTelexUndo(low)) {
            return rawNow.substring(0, rawNow.length() - 1);
        }
        String full = replayUnikeyRawLocked(rawNow);
        int split = resolveAbbrevSplitIndex(low);
        if (split > 0 && split < rawNow.length()) {
            String tailReplayed = replayUnikeyRawLocked(rawNow.substring(split));
            replayUnikeyRawLocked(rawNow);
            if (!hasVietnameseDiacritic(tailReplayed) && tailReplayed.length() < rawNow.length() - split) {
                return rawNow.substring(0, split) + tailReplayed;
            }
        }
        return full;
    }

    /**
     * Composes Vietnamese consonant-prefix abbreviations such as "Qtrongj" -> "Qtrọng",
     * "qtrongj" -> "qtrọng", "bthuongwf" -> "bthường", "ngdungf" -> "ngdùng" when Unikey's
     * single-syllable onset parser skips the initial consonant cluster, while strictly
     * protecting all English words ("strong", "street", "smart", "start", "sport", "project").
     */
    private static String tryComposeConsonantPrefixAbbrevLocked(String raw, String normalComposed) {
        if (raw == null || raw.length() < 3 || raw.length() > 16) return null;
        if (normalComposed != null && !normalComposed.isEmpty() && hasVietnameseDiacritic(normalComposed)) {
            return null;
        }
        String rawLower = raw.toLowerCase(Locale.ROOT);
        if (hasTrailingDoubleTelexUndo(rawLower)) {
            return null;
        }
        int[] rawLowerCps = stringToCodePoints(rawLower);
        if (sViMainPtr != 0L && sBackend.getProbability(sViMainPtr, rawLowerCps) > 0) {
            return null;
        }
        if (sEnMainPtr != 0L && isSmartSpellCheckEnabled(sAppCtx)
                && sBackend.getProbability(sEnMainPtr, rawLowerCps) > 0) {
            return null;
        }
        int split = resolveAbbrevSplitIndex(rawLower);
        if (split <= 0 || split >= raw.length() - 1) {
            return null;
        }
        String tailRaw = raw.substring(split);
        String tailComp = replayUnikeyRawLocked(tailRaw);
        boolean restoredOnSpace = false;
        String postSpaceTail = tailComp;
        int spRes = sBackend.vietProcess(32);
        if (spRes != 0) {
            restoredOnSpace = sBackend.vietDidRestoreKeyStrokes();
            String proc = sBackend.vietGetProcessedString();
            if (proc != null && proc.length() > 1) {
                postSpaceTail = proc.charAt(proc.length() - 1) == ' '
                        ? proc.substring(0, proc.length() - 1)
                        : proc;
            }
        }
        replayUnikeyRawLocked(raw);

        if (restoredOnSpace || !hasVietnameseDiacritic(postSpaceTail)) {
            return null;
        }
        if (startsWithCommonEnglishCluster(rawLower) && !hasExplicitViToneOrHorn(postSpaceTail)) {
            return null;
        }
        String tailLower = postSpaceTail.toLowerCase(Locale.ROOT);
        if (sViMainPtr == 0L || sBackend.getProbability(sViMainPtr, stringToCodePoints(tailLower)) <= 0) {
            return null;
        }
        String out = raw.substring(0, split) + postSpaceTail;
        // "bnaj" is a slip, not shorthand. With correction off nobody would mend "bnạ" later, so do not make it.
        return getAutoCorrectMode(sAppCtx) == MODE_OFF
                && isLikelyTypoAbbreviationPure(raw, suggestAbbreviationExpansionLocked(out) != null) ? null : out;
    }

    private static String suggestAbbreviationExpansionLocked(String comp) {
        String low = comp.toLowerCase(Locale.ROOT);
        String phrase = null;
        if ("qtrọng".equals(low)) phrase = "quan trọng";
        else if ("vđề".equals(low)) phrase = "vấn đề";
        else if ("gđình".equals(low)) phrase = "gia đình";
        else if ("bthường".equals(low)) phrase = "bình thường";
        else if ("kquả".equals(low)) phrase = "kết quả";
        else if ("cviệc".equals(low)) phrase = "công việc";
        else if ("ctrình".equals(low)) phrase = "chương trình";
        else if ("nthế".equals(low)) phrase = "như thế";
        else if ("tgiới".equals(low)) phrase = "thế giới";
        else if ("xhội".equals(low)) phrase = "xã hội";
        else if ("ngdùng".equals(low)) phrase = "người dùng";
        else if ("đthoại".equals(low)) phrase = "điện thoại";
        else if ("đchỉ".equals(low)) phrase = "địa chỉ";
        return phrase != null ? applyInputCase(phrase, comp) : null;
    }

    private static final class ViterbiNode {
        final String lastWord;
        final String fullPhrase;
        final int score;
        final int sylCount;
        final int bgHits;

        ViterbiNode(String lastWord, String fullPhrase, int score, int sylCount, int bgHits) {
            this.lastWord = lastWord;
            this.fullPhrase = fullPhrase;
            this.score = score;
            this.sylCount = sylCount;
            this.bgHits = bgHits;
        }
    }

    private static String trySplitSpaceMissViLocked(String comp, String raw) {
        if (!sReady || sViMainPtr == 0L || sViSessionPtr == 0L || comp == null || comp.indexOf(' ') >= 0) {
            return null;
        }
        long effProx = effectiveProxPtrLocked();
        if (effProx == 0L) {
            return null;
        }
        String splitFromComp = !hasVietnameseDiacritic(comp)
                ? runViterbiSpaceMissOnAsciiLocked(comp, comp, effProx)
                : null;
        if (splitFromComp != null) {
            return splitFromComp;
        }
        if (raw != null && !raw.isEmpty() && !raw.equalsIgnoreCase(comp) && !hasVietnameseDiacritic(raw)) {
            return runViterbiSpaceMissOnAsciiLocked(raw, raw, effProx);
        }
        return null;
    }

    private static String runViterbiSpaceMissOnAsciiLocked(String asciiToken, String caseSource, long effProx) {
        String baseLower = stripViDiacriticsLower(asciiToken);
        int n = baseLower.length();
        if (n < 5 || n > 24) {
            return null;
        }
        if (isValidSingleViBaseSyllable(baseLower)) {
            return null;
        }
        int[] baseCps = stringToCodePoints(baseLower);
        if (sBackend.getProbability(sViMainPtr, baseCps) > 0) {
            return null;
        }
        if (sViHistoryPtr != 0L && sBackend.getProbability(sViHistoryPtr, baseCps) > 0) {
            return null;
        }
        if (isSmartSpellCheckEnabled(sAppCtx) && sEnMainPtr != 0L
                && sBackend.getProbability(sEnMainPtr, baseCps) > 0) {
            return null;
        }

        ViterbiNode[][] beam = new ViterbiNode[n + 1][3];
        int[] beamCnt = new int[n + 1];
        beam[0][0] = new ViterbiNode("", "", 0, 0, 0);
        beamCnt[0] = 1;

        int[] zero48 = new int[MAX_WORD_LEN];
        int[] q48 = new int[MAX_WORD_LEN];
        int[][] prevWords = new int[MAX_PREV_WORDS][];
        for (int k = 0; k < MAX_PREV_WORDS; k++) {
            prevWords[k] = EMPTY_INT;
        }
        boolean[] isBos = new boolean[MAX_PREV_WORDS];
        isBos[0] = true;
        int[] outCount = new int[1];
        int[] outCps = new int[OUT_CP_LEN];
        int[] outScores = new int[MAX_RESULTS];
        int[] outSpaceIdx = new int[MAX_RESULTS];
        int[] outTypes = new int[MAX_RESULTS];
        int[] outAutoConf = new int[MAX_RESULTS];
        int[] outWordsInPrefix = new int[MAX_RESULTS];
        int[] outLmSpatial = new int[1];
        float[] inOutWeight = new float[]{AUTO_LANG_WEIGHT};
        int[] outFromType = new int[MAX_RESULTS];
        boolean[] outIsApron = new boolean[MAX_RESULTS];

        String[] bestWords = new String[4];
        int[] bestSc = new int[4];
        int[] bestBg = new int[4];

        for (int i = 0; i < n; i++) {
            if (beamCnt[i] == 0) continue;
            for (int len = 2; len <= 7 && i + len <= n; len++) {
                int j = i + len;
                int rem = n - j;
                if (rem == 1) continue;
                String sub = baseLower.substring(i, j);
                if (!isValidSingleViBaseSyllable(sub)) continue;
                int[] subCps = stringToCodePoints(sub);
                int bp = sBaseCharViPtr != 0L ? sBackend.getProbability(sBaseCharViPtr, subCps) : -1;
                int mp = sBackend.getProbability(sViMainPtr, subCps);
                if (bp <= 0 && mp <= 0) continue;

                for (int pb = 0; pb < beamCnt[i]; pb++) {
                    ViterbiNode prevNode = beam[i][pb];
                    if (prevNode.sylCount >= 4) continue;
                    prevWords[0] = (i > 0) ? stringToCodePoints(prevNode.lastWord) : EMPTY_INT;

                    int bwCnt = 0;
                    int maxDPass = (sub.charAt(0) == 'd') ? 2 : 1;
                    for (int dPass = 0; dPass < maxDPass; dPass++) {
                        Arrays.fill(q48, -1);
                        for (int x = 0; x < subCps.length; x++) {
                            q48[x] = subCps[x];
                        }
                        if (dPass == 1) {
                            q48[0] = '\u0111';
                        }
                        outCount[0] = 0;
                        inOutWeight[0] = AUTO_LANG_WEIGHT;
                        sBackend.querySuggestions(
                                sViMainPtr, sViMainPtr, effProx, sViSessionPtr,
                                zero48, zero48, zero48, zero48,
                                q48, subCps.length, SUGGEST_OPTIONS,
                                prevWords, isBos,
                                outCount, outCps, outScores, outSpaceIdx, outTypes, outAutoConf,
                                outWordsInPrefix, outLmSpatial, inOutWeight,
                                false, DICT_SOURCE_MAIN, true, outFromType, outIsApron, -1L);
                        int cnt = Math.min(MAX_RESULTS, Math.max(0, outCount[0]));
                        for (int ci = cnt - 1; ci >= 0; ci--) {
                            String slotStr = extractSuggestionSlot(outCps, ci);
                            if (slotStr.isEmpty()) continue;
                            int sc = outScores[ci];
                            int wp = outWordsInPrefix[ci];
                            String candW = null;
                            int isBg = 0;

                            if (i > 0 && wp >= 1) {
                                int pLen = prevNode.lastWord.length();
                                if (slotStr.length() > pLen + 1
                                        && slotStr.regionMatches(true, 0, prevNode.lastWord, 0, pLen)
                                        && slotStr.charAt(pLen) == ' ') {
                                    String afterSp = slotStr.substring(pLen + 1);
                                    if (afterSp.indexOf(' ') < 0 && sub.equals(stripViDiacriticsLower(afterSp))) {
                                        candW = afterSp.toLowerCase(Locale.ROOT);
                                        sc += 65;
                                        isBg = 1;
                                    }
                                }
                            }
                            if (candW == null) {
                                int spIdx = slotStr.indexOf(' ');
                                if (spIdx < 0) {
                                    if (sub.equals(stripViDiacriticsLower(slotStr))) {
                                        candW = slotStr.toLowerCase(Locale.ROOT);
                                    }
                                } else if (rem >= 2 && spIdx > 0 && spIdx + 1 < slotStr.length()) {
                                    String firstPart = slotStr.substring(0, spIdx);
                                    String secondPart = slotStr.substring(spIdx + 1);
                                    if (secondPart.indexOf(' ') < 0) {
                                        String st1 = stripViDiacriticsLower(firstPart);
                                        String st2 = stripViDiacriticsLower(secondPart);
                                        if (sub.equals(st1) && st2.length() >= 2
                                                && j + st2.length() <= n && baseLower.startsWith(st2, j)) {
                                            candW = firstPart.toLowerCase(Locale.ROOT);
                                            sc += 45;
                                        }
                                    }
                                }
                            }
                            if (candW == null) continue;
                            int dup = -1;
                            for (int x = 0; x < bwCnt; x++) {
                                if (bestWords[x].equals(candW)) {
                                    dup = x;
                                    break;
                                }
                            }
                            if (dup >= 0) {
                                if (sc > bestSc[dup]) {
                                    bestSc[dup] = sc;
                                    bestBg[dup] |= isBg;
                                }
                            } else if (bwCnt < 4) {
                                bestWords[bwCnt] = candW;
                                bestSc[bwCnt] = sc;
                                bestBg[bwCnt] = isBg;
                                bwCnt++;
                            } else {
                                int minK = 0;
                                for (int x = 1; x < 4; x++) {
                                    if (bestSc[x] < bestSc[minK]) minK = x;
                                }
                                if (sc > bestSc[minK]) {
                                    bestWords[minK] = candW;
                                    bestSc[minK] = sc;
                                    bestBg[minK] = isBg;
                                }
                            }
                        }
                    }
                    if (mp > 0) {
                        int dup = -1;
                        for (int x = 0; x < bwCnt; x++) {
                            if (bestWords[x].equals(sub)) {
                                dup = x;
                                break;
                            }
                        }
                        if (dup < 0 && bwCnt < 3) {
                            bestWords[bwCnt] = sub;
                            bestSc[bwCnt] = mp;
                            bestBg[bwCnt] = 0;
                            bwCnt++;
                        }
                    }
                    if (bwCnt == 0) {
                        bestWords[0] = sub;
                        bestSc[0] = bp;
                        bestBg[0] = 0;
                        bwCnt = 1;
                    }

                    int splitPen = (i > 0) ? 215 : 0;
                    for (int bw = 0; bw < bwCnt; bw++) {
                        int candTotal = prevNode.score + bestSc[bw] + len * 18 - splitPen;
                        int candSyl = prevNode.sylCount + 1;
                        int candBg = prevNode.bgHits + bestBg[bw];
                        String nextPhrase = (i == 0) ? bestWords[bw] : (prevNode.fullPhrase + " " + bestWords[bw]);

                        int exIdx = -1;
                        for (int b = 0; b < beamCnt[j]; b++) {
                            if (beam[j][b].lastWord.equals(bestWords[bw])) {
                                exIdx = b;
                                break;
                            }
                        }
                        if (exIdx >= 0) {
                            if (candTotal > beam[j][exIdx].score) {
                                beam[j][exIdx] = new ViterbiNode(bestWords[bw], nextPhrase, candTotal, candSyl, candBg);
                            }
                        } else if (beamCnt[j] < 3) {
                            beam[j][beamCnt[j]++] = new ViterbiNode(bestWords[bw], nextPhrase, candTotal, candSyl, candBg);
                        } else {
                            int minSlot = 0;
                            for (int b = 1; b < 3; b++) {
                                if (beam[j][b].score < beam[j][minSlot].score) minSlot = b;
                            }
                            if (candTotal > beam[j][minSlot].score) {
                                beam[j][minSlot] = new ViterbiNode(bestWords[bw], nextPhrase, candTotal, candSyl, candBg);
                            }
                        }
                    }
                }
            }
        }

        if (beamCnt[n] == 0) {
            return null;
        }
        ViterbiNode win = beam[n][0];
        for (int b = 1; b < beamCnt[n]; b++) {
            if (beam[n][b].score > win.score) {
                win = beam[n][b];
            }
        }
        if (win.sylCount < 2) {
            return null;
        }
        if (n == 5) {
            if (win.sylCount != 2 || win.bgHits < 1 || win.score < 280) {
                return null;
            }
        } else if (win.sylCount >= 3) {
            if (win.bgHits < 1 || win.score < 300) {
                return null;
            }
        } else if (win.score < 210) {
            return null;
        }
        return applyInputCase(win.fullPhrase, caseSource);
    }

    private static boolean isControlDictToken(String w) {
        if (w == null || w.isEmpty()) return true;
        for (int i = 0; i < w.length(); i++) {
            char c = w.charAt(i);
            if (c <= 0x001F || c >= 0xFFF0) return true;
        }
        return false;
    }

    private static boolean hasAccentedLetter(String w) {
        if (w == null) return false;
        for (int i = 0, n = w.length(); i < n; i++) {
            char c = w.charAt(i);
            if (c > 127 && Character.isLetter(c)) return true;
        }
        return false;
    }

    /**
     * Counters layout: [0]=accentedWords, [1]=frequentWords, [2]=contextPhrases,
     * [3]=sentenceStarters, [4]=strongContexts, [5]=emails.
     */
    private static int scanHistoryDictLocked(long dictPtr, int[] counters) {
        if (dictPtr == 0L) return 0;
        int[] outCps = new int[MAX_WORD_LEN];
        boolean[] outBos = new boolean[1];
        int[] propCps = new int[MAX_WORD_LEN];
        boolean[] propFlags = new boolean[5];
        int[] propHist = new int[4];
        ArrayList<int[]> bgTargets = new ArrayList<int[]>();
        ArrayList<int[]> bgAttrs = new ArrayList<int[]>();
        ArrayList<int[]> scTargets = new ArrayList<int[]>();
        ArrayList<Integer> scProbs = new ArrayList<Integer>();

        int token = 0;
        int wordCount = 0;
        for (int guard = 0; guard < 4096; guard++) {
            Arrays.fill(outCps, 0);
            outBos[0] = false;
            token = sBackend.nextHistoryWord(dictPtr, token, outCps, outBos);
            boolean isBos = outBos[0];
            String w = codePointsToString(outCps, MAX_WORD_LEN);
            if (token == 0 && w.isEmpty() && !isBos) {
                break;
            }
            int[] queryCps = isBos ? EMPTY_INT : stringToCodePoints(w);
            Arrays.fill(propCps, 0);
            Arrays.fill(propFlags, false);
            Arrays.fill(propHist, 0);
            bgTargets.clear();
            bgAttrs.clear();
            scTargets.clear();
            scProbs.clear();
            sBackend.getWordProperty(
                    dictPtr, queryCps, isBos, propCps, propFlags, propHist,
                    bgTargets, bgAttrs, scTargets, scProbs);

            if (isBos) {
                for (int bi = 0; bi < bgTargets.size(); bi++) {
                    int[] tgtCps = bgTargets.get(bi);
                    String tgt = codePointsToString(tgtCps, tgtCps != null ? tgtCps.length : 0);
                    if (!isControlDictToken(tgt) && tgt.indexOf('@') < 0) {
                        counters[3]++;
                    }
                }
            } else if (!isControlDictToken(w)) {
                String histIdKind = classifyPersonalIdentityPure(w, "");
                if ("email".equals(histIdKind)) {
                    ensureLearnedIdentitiesLoadedLocked(sAppCtx);
                    String kLow = w.toLowerCase(Locale.ROOT);
                    if (!sLearnedIdentities.containsKey(kLow)) {
                        int ts = propHist[1];
                        int cnt = Math.max(1, propHist[3]);
                        sLearnedIdentities.put(kLow, new LearnedIdentityEntry(kLow, kLow, "email", cnt, ts));
                    }
                } else if (w.indexOf('@') > 0) {
                    // Reject bogus '@' tokens (e.g. icon@2x.png, price@100k) from both email and prose counts
                } else {
                    wordCount++;
                    if (hasAccentedLetter(w)) {
                        counters[0]++;
                    }
                    if (propHist[3] >= 2 || propHist[0] >= 175) {
                        counters[1]++;
                    }
                    for (int bi = 0; bi < bgTargets.size(); bi++) {
                        int[] tgtCps = bgTargets.get(bi);
                        String tgt = codePointsToString(tgtCps, tgtCps != null ? tgtCps.length : 0);
                        if (!isControlDictToken(tgt) && tgt.indexOf('@') < 0) {
                            counters[2]++;
                            int[] attr = bi < bgAttrs.size() ? bgAttrs.get(bi) : null;
                            if (attr != null && attr.length >= 4 && (attr[3] >= 2 || attr[0] >= 175)) {
                                counters[4]++;
                            }
                        }
                    }
                }
            }
            if (token == 0) {
                break;
            }
        }
        return wordCount;
    }

    /** Returns privacy-safe aggregate habit statistics across Vietnamese & English history dictionaries. */
    public static HabitStats getLearnedHabitStats(Context ctx) {
        if (!sReady && ctx != null) {
            ensureInitializedReady(ctx, 1500L);
        }
        synchronized (ENGINE_LOCK) {
            Context effCtx = ctx != null ? resolveStorageContext(ctx) : sAppCtx;
            int sentences = sNormalSentenceCount + sNonAccentSentenceCount;
            ensureUserSelfCorrectionsLoadedLocked(effCtx);
            int userCorrCount = sUserSelfCorrections.size();
            if (!sReady) {
                if (effCtx != null) {
                    SharedPreferences sp = BramsPrefs.get(effCtx);
                    if (sp != null) {
                        sentences = sp.getInt(PREF_NORMAL_SENTENCE_COUNT, 0)
                                + sp.getInt(PREF_NON_ACCENT_SENTENCE_COUNT, 0);
                    }
                }
                return new HabitStats(0, 0, 0, 0, 0, 0, 0, 0, sentences, userCorrCount);
            }
            if (sSentenceBuf.length() > 0 && isHabitLearningEnabled(effCtx)) {
                finalizeBufferedSentenceLocked(sComposingLang);
                sSentenceBuf.setLength(0);
                sRealtimeCoveredLen = 0;
                sClauseTokens.clear();
                sentences = sNormalSentenceCount + sNonAccentSentenceCount;
            }
            int[] counters = new int[6];
            ensureLearnedIdentitiesLoadedLocked(effCtx);
            int viWords = scanHistoryDictLocked(sViHistoryPtr, counters);
            int enWords = scanHistoryDictLocked(sEnHistoryPtr, counters);
            counters[5] = sLearnedIdentities.size();
            return new HabitStats(
                    viWords,
                    enWords,
                    counters[0],
                    counters[1],
                    counters[2],
                    counters[3],
                    counters[4],
                    counters[5],
                    sentences,
                    userCorrCount);
        }
    }

    // =========================================================================
    // USER SELF-CORRECTION LEARNING (BACKSPACE + RETYPE) & HABIT DETAIL VIEWER
    // =========================================================================

    public static void clearUserSelfCorrectionsForTest() {
        synchronized (ENGINE_LOCK) {
            sUserSelfCorrections.clear();
            sUserSelfCorrectionsLoaded = true;
            sPendingDeletedTypo = null;
        }
    }

    private static void ensureUserSelfCorrectionsLoadedLocked(Context ctx) {
        if (sUserSelfCorrectionsLoaded) return;
        sUserSelfCorrectionsLoaded = true;
        Context eff = ctx != null ? resolveStorageContext(ctx) : sAppCtx;
        if (eff == null) return;
        try {
            SharedPreferences sp = BramsPrefs.get(eff);
            if (sp != null) {
                decodeUserSelfCorrectionsLocked(sp.getString(PREF_USER_SELF_CORRECTIONS, ""));
            }
        } catch (Throwable ignore) {}
    }

    private static void persistUserSelfCorrectionsLocked(Context ctx) {
        Context eff = ctx != null ? resolveStorageContext(ctx) : sAppCtx;
        if (eff == null) return;
        try {
            SharedPreferences sp = BramsPrefs.get(eff);
            if (sp != null) {
                sp.edit().putString(PREF_USER_SELF_CORRECTIONS, encodeUserSelfCorrectionsLocked()).apply();
            }
        } catch (Throwable ignore) {}
    }

    private static String encodeUserSelfCorrectionsLocked() {
        if (sUserSelfCorrections.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        for (UserSelfCorrEntry e : sUserSelfCorrections.values()) {
            if (e == null || e.typoLower == null || e.targetWord == null) continue;
            if (sb.length() > 0) sb.append('\n');
            sb.append(e.typoLower.replace('\t', ' ').replace('\n', ' '))
                    .append('\t')
                    .append(e.targetWord.replace('\t', ' ').replace('\n', ' '))
                    .append('\t')
                    .append(e.lang)
                    .append('\t')
                    .append(e.count)
                    .append('\t')
                    .append(e.lastUsedSec);
        }
        return sb.toString();
    }

    private static void decodeUserSelfCorrectionsLocked(String raw) {
        sUserSelfCorrections.clear();
        if (raw == null || raw.trim().isEmpty()) return;
        String[] lines = raw.split("\\r?\\n");
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i].trim();
            if (line.isEmpty()) continue;
            String[] parts = line.split("\\t");
            if (parts.length < 2) continue;
            String typo = parts[0].trim().toLowerCase(Locale.ROOT);
            String target = parts[1].trim();
            if (typo.length() < 2 || target.length() < 2 || typo.equalsIgnoreCase(target)) continue;
            int lang = LANG_VI;
            int cnt = 1;
            int ts = 0;
            try { if (parts.length >= 3) lang = Integer.parseInt(parts[2].trim()); } catch (NumberFormatException ignore) {}
            try { if (parts.length >= 4) cnt = Math.max(1, Integer.parseInt(parts[3].trim())); } catch (NumberFormatException ignore) {}
            try { if (parts.length >= 5) ts = Math.max(0, Integer.parseInt(parts[4].trim())); } catch (NumberFormatException ignore) {}
            sUserSelfCorrections.put(typo, new UserSelfCorrEntry(typo, target, lang, cnt, ts));
        }
    }

    public static boolean isEditDistanceAtMost(String a, String b, int maxDist) {
        if (a == null || b == null) return false;
        int la = a.length();
        int lb = b.length();
        if (Math.abs(la - lb) > maxDist) return false;
        int[] prev = new int[lb + 1];
        int[] cur = new int[lb + 1];
        for (int j = 0; j <= lb; j++) prev[j] = j;
        for (int i = 1; i <= la; i++) {
            cur[0] = i;
            int rowMin = cur[0];
            char ca = a.charAt(i - 1);
            for (int j = 1; j <= lb; j++) {
                int cost = (ca == b.charAt(j - 1)) ? 0 : 1;
                int v = Math.min(Math.min(cur[j - 1] + 1, prev[j] + 1), prev[j - 1] + cost);
                cur[j] = v;
                if (v < rowMin) rowMin = v;
            }
            if (rowMin > maxDist) return false;
            int[] swap = prev;
            prev = cur;
            cur = swap;
        }
        return prev[lb] <= maxDist;
    }

    public static boolean isPlausibleUserSelfCorrection(String deletedTypo, String replacementWord) {
        if (deletedTypo == null || replacementWord == null) return false;
        String t = deletedTypo.trim().toLowerCase(Locale.ROOT);
        String r = replacementWord.trim().toLowerCase(Locale.ROOT);
        if (t.length() < 2 || r.length() < 2 || t.length() > 24 || r.length() > 24 || t.equals(r)) {
            return false;
        }
        if (!isLearnableProseWord(t) || !isLearnableProseWord(r)) return false;
        String tAscii = stripVietnameseAccents(t);
        String rAscii = stripVietnameseAccents(r);
        if (tAscii.equals(rAscii)) {
            return true;
        }
        if (isEditDistanceAtMost(t, r, 2) || isEditDistanceAtMost(tAscii, rAscii, 2)) {
            return baseAsciiForChar(t.charAt(0)) == baseAsciiForChar(r.charAt(0))
                    || t.charAt(t.length() - 1) == r.charAt(r.length() - 1);
        }
        return false;
    }

    /**
     * Notifies SmartEngine when the user manually presses Backspace on already-committed text:
     * 1. Trims sSentenceBuf so sentence learning never retains deleted words.
     * 2. Pops the deleted trailing token (sRecentTokens / sClauseTokens) so bogus bigrams ("đag -> đang") never form.
     * 3. Drops the token's still-queued history write and arms self-correction learning, even right after a
     *    sentence end and for typos the learner skipped.
     */
    public static void onCommittedBackspace(int lang, CharSequence beforeCursorBeforeDelete, boolean canLearn) {
        if (!canLearn || beforeCursorBeforeDelete == null || beforeCursorBeforeDelete.length() == 0) return;
        synchronized (ENGINE_LOCK) {
            if (!sReady || !isHabitLearningEnabled(sAppCtx)) return;
            deleteTrailingLocked(1);
            String before = beforeCursorBeforeDelete.toString();
            char deletedCh = before.charAt(before.length() - 1);
            if (!Character.isLetterOrDigit(deletedCh) || sRecentTokens.isEmpty()) {
                return;
            }
            String lastTok = sRecentTokens.get(sRecentTokens.size() - 1);
            if (!before.toLowerCase(Locale.ROOT).endsWith(lastTok)) return;
            sRecentTokens.remove(sRecentTokens.size() - 1);
            if (!sClauseTokens.isEmpty() && lastTok.equals(sClauseTokens.get(sClauseTokens.size() - 1))) {
                sClauseTokens.remove(sClauseTokens.size() - 1);
            }
            Integer seen = sOovSightings.get(lastTok);
            if (seen != null) {
                if (seen.intValue() <= 1) sOovSightings.remove(lastTok);
                else sOovSightings.put(lastTok, Integer.valueOf(seen.intValue() - 1));
            }
            cancelPendingHistoryWriteLocked(lang, lastTok);
            undoRecentBoostLocked(lang, lastTok);
            sPendingDeletedTypo = lastTok;
            sPendingDeletedTypoLang = lang;
            sPendingDeletedTypoAtMs = safeUptimeMillis();
        }
    }

    private static void maybeLearnUserSelfCorrectionOnCommitLocked(int lang, String committedCased, String committedLower) {
        String typo = sPendingDeletedTypo;
        sPendingDeletedTypo = null;
        if (typo == null || lang != sPendingDeletedTypoLang) return;
        if (safeUptimeMillis() - sPendingDeletedTypoAtMs > 12_000L) return;
        if (!isPlausibleUserSelfCorrection(typo, committedLower)) return;

        long mainPtr = (lang == LANG_VI) ? sViMainPtr : sEnMainPtr;
        int[] wc = stringToCodePoints(committedLower);
        long histPtr = (lang == LANG_VI) ? sViHistoryPtr : sEnHistoryPtr;
        boolean targetValid = hasAccentedLetter(committedLower)
                || (mainPtr != 0L && sBackend.getProbability(mainPtr, wc) > 0)
                || (histPtr != 0L && sBackend.getProbability(histPtr, wc) > 0);
        if (!targetValid) return;

        ensureUserSelfCorrectionsLoadedLocked(sAppCtx);
        int nowSec = (int) Math.max(1L, System.currentTimeMillis() / 1000L);
        UserSelfCorrEntry cur = sUserSelfCorrections.get(typo);
        String cleanTarget = committedCased.toLowerCase(Locale.ROOT);
        if (cur == null) {
            if (sUserSelfCorrections.size() >= 128) {
                String eldest = sUserSelfCorrections.keySet().iterator().next();
                sUserSelfCorrections.remove(eldest);
            }
            sUserSelfCorrections.put(typo, new UserSelfCorrEntry(typo, cleanTarget, lang, 1, nowSec));
        } else if (cur.targetWord.equalsIgnoreCase(cleanTarget)) {
            cur.count = Math.min(999, cur.count + 1);
            cur.lastUsedSec = nowSec;
        } else {
            cur.targetWord = cleanTarget;
            cur.count = 1;
            cur.lastUsedSec = nowSec;
        }
        persistUserSelfCorrectionsLocked(sAppCtx);
    }

    private static UserSelfCorrEntry lookupActiveUserSelfCorrectionLocked(
            int lang, String lowerComp, int[] lowerCompCps, long mainPtr) {
        if (!isHabitLearningEnabled(sAppCtx)) return null;
        ensureUserSelfCorrectionsLoadedLocked(sAppCtx);
        UserSelfCorrEntry e = sUserSelfCorrections.get(lowerComp);
        if (e == null || e.lang != lang) return null;
        boolean typoInMain = (mainPtr != 0L && sBackend.getProbability(mainPtr, lowerCompCps) > 0)
                || (lang == LANG_VI && sEnMainPtr != 0L && sBackend.getProbability(sEnMainPtr, lowerCompCps) > 0);
        if (typoInMain && e.count < 2) {
            return null;
        }
        return e;
    }

    private static String formatRelativeRecencyVi(int lastUsedSec) {
        if (lastUsedSec <= 0) return "";
        long nowSec = System.currentTimeMillis() / 1000L;
        long diff = nowSec - lastUsedSec;
        if (diff < 0 || diff < 3600L) return " · Vừa dùng";
        if (diff < 86400L) return " · Hôm nay";
        long days = diff / 86400L;
        if (days <= 30L) return " · " + days + " ngày trước";
        return "";
    }

    private static void collectHistoryDetailsFromDictLocked(
            long dictPtr, int dictLang, String cat, List<LearnedDetailItem> out) {
        if (dictPtr == 0L) return;
        String langLabel = (dictLang == LANG_VI) ? "Tiếng Việt" : "Tiếng Anh";
        int[] outCps = new int[MAX_WORD_LEN];
        boolean[] outBos = new boolean[1];
        int[] propCps = new int[MAX_WORD_LEN];
        boolean[] propFlags = new boolean[5];
        int[] propHist = new int[4];
        ArrayList<int[]> bgTargets = new ArrayList<int[]>();
        ArrayList<int[]> bgAttrs = new ArrayList<int[]>();
        ArrayList<int[]> scTargets = new ArrayList<int[]>();
        ArrayList<Integer> scProbs = new ArrayList<Integer>();

        int token = 0;
        for (int guard = 0; guard < 4096; guard++) {
            Arrays.fill(outCps, 0);
            outBos[0] = false;
            token = sBackend.nextHistoryWord(dictPtr, token, outCps, outBos);
            boolean isBos = outBos[0];
            String w = codePointsToString(outCps, MAX_WORD_LEN);
            if (token == 0 && w.isEmpty() && !isBos) break;

            int[] queryCps = isBos ? EMPTY_INT : stringToCodePoints(w);
            Arrays.fill(propCps, 0);
            Arrays.fill(propFlags, false);
            Arrays.fill(propHist, 0);
            bgTargets.clear();
            bgAttrs.clear();
            scTargets.clear();
            scProbs.clear();
            sBackend.getWordProperty(
                    dictPtr, queryCps, isBos, propCps, propFlags, propHist,
                    bgTargets, bgAttrs, scTargets, scProbs);

            if (isBos) {
                if (HABIT_CAT_SENTENCE_STARTERS.equals(cat) || HABIT_CAT_SENTENCES.equals(cat)) {
                    for (int bi = 0; bi < bgTargets.size(); bi++) {
                        int[] tgtCps = bgTargets.get(bi);
                        String tgt = codePointsToString(tgtCps, tgtCps != null ? tgtCps.length : 0);
                        if (isControlDictToken(tgt) || tgt.indexOf('@') >= 0) continue;
                        int[] attr = bi < bgAttrs.size() ? bgAttrs.get(bi) : null;
                        int sc = (attr != null && attr.length >= 1) ? attr[0] : 150;
                        int ts = (attr != null && attr.length >= 2) ? attr[1] : 0;
                        int cnt = (attr != null && attr.length >= 4) ? Math.max(1, attr[3]) : 1;
                        out.add(new LearnedDetailItem(
                                "Đầu câu \u2192 " + tgt,
                                langLabel + " · Lặp lại " + cnt + " lần · Độ tin cậy " + sc + formatRelativeRecencyVi(ts),
                                dictLang, tgt, sc, cnt, ts, false));
                    }
                }
            } else if (!isControlDictToken(w)) {
                String histIdKind = classifyPersonalIdentityPure(w, "");
                int prob = propHist[0];
                int ts = propHist[1];
                int cnt = Math.max(1, propHist[3]);
                boolean isFrequent = (propHist[3] >= 2 || prob >= 175);
                boolean hasAcc = hasAccentedLetter(w);

                if ("email".equals(histIdKind)) {
                    ensureLearnedIdentitiesLoadedLocked(sAppCtx);
                    String kLow = w.toLowerCase(Locale.ROOT);
                    if (!sLearnedIdentities.containsKey(kLow)) {
                        sLearnedIdentities.put(kLow, new LearnedIdentityEntry(kLow, kLow, "email", cnt, ts));
                    }
                } else if (w.indexOf('@') > 0) {
                    // Ignore non-email '@' tokens
                } else {
                    boolean matchWord = (HABIT_CAT_VI_WORDS.equals(cat) && dictLang == LANG_VI)
                            || (HABIT_CAT_EN_WORDS.equals(cat) && dictLang == LANG_EN)
                            || HABIT_CAT_ALL_WORDS.equals(cat)
                            || (HABIT_CAT_ACCENTED_WORDS.equals(cat) && hasAcc)
                            || (HABIT_CAT_UNACCENTED_WORDS.equals(cat) && !hasAcc)
                            || (HABIT_CAT_FREQUENT_WORDS.equals(cat) && isFrequent);
                    if (matchWord) {
                        String tier = prob >= 195 ? " · Ưu tiên rất cao" : (isFrequent ? " · Thường dùng" : "");
                        out.add(new LearnedDetailItem(
                                w,
                                langLabel + " · Ghi nhận " + cnt + " lần" + tier + formatRelativeRecencyVi(ts),
                                dictLang, w, prob, cnt, ts, true));
                    }

                    if (HABIT_CAT_CONTEXT_PHRASES.equals(cat) || HABIT_CAT_STRONG_CONTEXTS.equals(cat)) {
                        for (int bi = 0; bi < bgTargets.size(); bi++) {
                            int[] tgtCps = bgTargets.get(bi);
                            String tgt = codePointsToString(tgtCps, tgtCps != null ? tgtCps.length : 0);
                            if (isControlDictToken(tgt) || tgt.indexOf('@') >= 0) continue;
                            int[] attr = bi < bgAttrs.size() ? bgAttrs.get(bi) : null;
                            int bProb = (attr != null && attr.length >= 1) ? attr[0] : 150;
                            int bTs = (attr != null && attr.length >= 2) ? attr[1] : ts;
                            int bCnt = (attr != null && attr.length >= 4) ? Math.max(1, attr[3]) : 1;
                            boolean strong = (attr != null && attr.length >= 4 && (attr[3] >= 2 || attr[0] >= 175));
                            if (HABIT_CAT_STRONG_CONTEXTS.equals(cat) && !strong) continue;
                            out.add(new LearnedDetailItem(
                                    w + " \u2192 " + tgt,
                                    langLabel + " · Nối tiếp " + bCnt + " lần"
                                            + (bProb > 0 ? (" · Điểm " + bProb) : "")
                                            + formatRelativeRecencyVi(bTs),
                                    dictLang, w, bProb, bCnt, bTs, false));
                        }
                    }
                }
            }
            if (token == 0) break;
        }
    }

    /**
     * Queries detailed learned items for any tapped row in "Thói quen đã học", sorted by usage count & confidence.
     */
    public static List<LearnedDetailItem> queryLearnedHabitDetails(Context ctx, String categoryKey) {
        String cat = categoryKey != null ? categoryKey : HABIT_CAT_ALL_WORDS;
        if (!sReady && ctx != null) {
            ensureInitializedReady(ctx, 1500L);
        }
        synchronized (ENGINE_LOCK) {
            Context effCtx = ctx != null ? resolveStorageContext(ctx) : sAppCtx;
            ensureUserSelfCorrectionsLoadedLocked(effCtx);
            ensureLearnedIdentitiesLoadedLocked(effCtx);
            if (sSentenceBuf.length() > 0 && isHabitLearningEnabled(effCtx)) {
                finalizeBufferedSentenceLocked(sComposingLang);
                sSentenceBuf.setLength(0);
                sRealtimeCoveredLen = 0;
                sIdentityScannedLen = 0;
                sClauseTokens.clear();
            }

            ArrayList<LearnedDetailItem> list = new ArrayList<LearnedDetailItem>();
            if (HABIT_CAT_USER_CORRECTIONS.equals(cat)) {
                for (UserSelfCorrEntry e : sUserSelfCorrections.values()) {
                    String langLabel = (e.lang == LANG_VI) ? "Tiếng Việt" : "Tiếng Anh";
                    list.add(new LearnedDetailItem(
                            e.typoLower + " \u2192 " + e.targetWord,
                            langLabel + " · Tự sửa " + e.count + " lần" + formatRelativeRecencyVi(e.lastUsedSec),
                            e.lang, e.typoLower, 200 + e.count, e.count, e.lastUsedSec, true));
                }
            } else if (HABIT_CAT_EMAILS.equals(cat)) {
                if (sReady) {
                    collectHistoryDetailsFromDictLocked(sViHistoryPtr, LANG_VI, cat, list);
                    collectHistoryDetailsFromDictLocked(sEnHistoryPtr, LANG_EN, cat, list);
                    list.clear();
                }
                for (LearnedIdentityEntry idEnt : sLearnedIdentities.values()) {
                    list.add(new LearnedDetailItem(
                            idEnt.displayValue,
                            describeIdentityKindVi(idEnt.kind) + " · Dùng " + idEnt.count + " lần" + formatRelativeRecencyVi(idEnt.lastUsedSec),
                            LANG_VI, idEnt.keyLower, UNIGRAM_BOOST_REVERT_OR_EMAIL + idEnt.count, idEnt.count, idEnt.lastUsedSec, true));
                }
            } else {
                if (HABIT_CAT_SENTENCES.equals(cat)) {
                    int norm = sNormalSentenceCount;
                    int nonAcc = sNonAccentSentenceCount;
                    if (!sReady && effCtx != null) {
                        SharedPreferences sp = BramsPrefs.get(effCtx);
                        if (sp != null) {
                            norm = sp.getInt(PREF_NORMAL_SENTENCE_COUNT, norm);
                            nonAcc = sp.getInt(PREF_NON_ACCENT_SENTENCE_COUNT, nonAcc);
                        }
                    }
                    if (norm > 0) {
                        list.add(new LearnedDetailItem(
                                "Câu có dấu Tiếng Việt",
                                "Đã tách từ & huấn luyện N-gram cục bộ (không lưu nguyên văn đoạn chat)",
                                LANG_VI, "", 300, norm, 0, false));
                    }
                    if (nonAcc > 0) {
                        list.add(new LearnedDetailItem(
                                "Câu không dấu & Tiếng Anh",
                                "Đã phân tích cấu trúc từ nối tiếp cục bộ",
                                LANG_EN, "", 290, nonAcc, 0, false));
                    }
                }
                if (sReady) {
                    if (!HABIT_CAT_EN_WORDS.equals(cat)) {
                        collectHistoryDetailsFromDictLocked(sViHistoryPtr, LANG_VI, cat, list);
                    }
                    if (!HABIT_CAT_VI_WORDS.equals(cat) && !HABIT_CAT_ACCENTED_WORDS.equals(cat)) {
                        collectHistoryDetailsFromDictLocked(sEnHistoryPtr, LANG_EN, cat, list);
                    }
                }
            }

            Collections.sort(list, new java.util.Comparator<LearnedDetailItem>() {
                @Override
                public int compare(LearnedDetailItem a, LearnedDetailItem b) {
                    if (b.count != a.count) return b.count - a.count;
                    if (b.score != a.score) return b.score - a.score;
                    if (b.lastUsedSec != a.lastUsedSec) return b.lastUsedSec - a.lastUsedSec;
                    return a.primaryText.compareToIgnoreCase(b.primaryText);
                }
            });
            return list;
        }
    }

    /** Deletes a single learned unigram, email, or user self-correction pair from personal history. */
    public static boolean removeLearnedHabitItem(Context ctx, String categoryKey, int lang, String rawKey) {
        if (rawKey == null || rawKey.isEmpty()) return false;
        if (!sReady && ctx != null && !HABIT_CAT_USER_CORRECTIONS.equals(categoryKey)) {
            ensureInitializedReady(ctx, 1500L);
        }
        boolean removed = false;
        boolean needFlush = false;
        synchronized (ENGINE_LOCK) {
            Context effCtx = ctx != null ? resolveStorageContext(ctx) : sAppCtx;
            ensureUserSelfCorrectionsLoadedLocked(effCtx);
            ensureLearnedIdentitiesLoadedLocked(effCtx);
            String low = rawKey.toLowerCase(Locale.ROOT);
            if (HABIT_CAT_USER_CORRECTIONS.equals(categoryKey)) {
                if (sUserSelfCorrections.remove(low) != null) {
                    persistUserSelfCorrectionsLocked(effCtx);
                    removed = true;
                }
            } else if (HABIT_CAT_EMAILS.equals(categoryKey)) {
                if (sLearnedIdentities.remove(low) != null) {
                    persistLearnedIdentitiesLocked(effCtx);
                    removed = true;
                }
                if (sReady) {
                    int[] wc = stringToCodePoints(low);
                    if (wc.length > 0 && wc.length <= MAX_WORD_LEN) {
                        boolean rVi = sViHistoryPtr != 0L && sBackend.removeUnigram(sViHistoryPtr, wc);
                        boolean rEn = sEnHistoryPtr != 0L && sBackend.removeUnigram(sEnHistoryPtr, wc);
                        if (rVi || rEn) {
                            removed = true;
                            sHistoryDirty = true;
                            needFlush = true;
                        }
                    }
                }
            } else if (sReady) {
                long histPtr = (lang == LANG_EN) ? sEnHistoryPtr : sViHistoryPtr;
                int[] wc = stringToCodePoints(low);
                if (histPtr != 0L && wc.length > 0 && wc.length <= MAX_WORD_LEN) {
                    removed = sBackend.removeUnigram(histPtr, wc);
                    sOovSightings.remove(low);
                    if (removed) {
                        sHistoryDirty = true;
                        needFlush = true;
                    }
                }
            }
        }
        if (needFlush) {
            scheduleHistoryFlushAsync();
        }
        return removed;
    }

    public static void clearLearnedIdentitiesForTest() {
        synchronized (ENGINE_LOCK) {
            sLearnedIdentities.clear();
            sLearnedIdentitiesLoaded = true;
            sSentenceBuf.setLength(0);
            sRealtimeCoveredLen = 0;
            sIdentityScannedLen = 0;
            sLastFlushedEmailStem = "";
            sCarryIdentityContextWord = "";
            sClauseTokens.clear();
        }
    }

    private static void ensureLearnedIdentitiesLoadedLocked(Context ctx) {
        if (sLearnedIdentitiesLoaded) return;
        sLearnedIdentitiesLoaded = true;
        Context eff = ctx != null ? resolveStorageContext(ctx) : sAppCtx;
        if (eff == null) return;
        try {
            SharedPreferences sp = BramsPrefs.get(eff);
            if (sp != null) {
                decodeLearnedIdentitiesLocked(sp.getString(PREF_LEARNED_IDENTITIES, ""));
            }
        } catch (Throwable ignore) {}
    }

    private static void persistLearnedIdentitiesLocked(Context ctx) {
        Context eff = ctx != null ? resolveStorageContext(ctx) : sAppCtx;
        if (eff == null) return;
        try {
            SharedPreferences sp = BramsPrefs.get(eff);
            if (sp != null) {
                sp.edit().putString(PREF_LEARNED_IDENTITIES, encodeLearnedIdentitiesLocked()).apply();
            }
        } catch (Throwable ignore) {}
    }

    private static String encodeLearnedIdentitiesLocked() {
        if (sLearnedIdentities.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        for (LearnedIdentityEntry e : sLearnedIdentities.values()) {
            if (e == null || e.displayValue == null || e.displayValue.isEmpty()) continue;
            if (sb.length() > 0) sb.append('\n');
            sb.append(e.displayValue.replace('\t', ' ').replace('\n', ' '))
                    .append('\t')
                    .append(e.kind != null ? e.kind : "email")
                    .append('\t')
                    .append(e.count)
                    .append('\t')
                    .append(e.lastUsedSec);
        }
        return sb.toString();
    }

    private static void decodeLearnedIdentitiesLocked(String raw) {
        sLearnedIdentities.clear();
        if (raw == null || raw.trim().isEmpty()) return;
        String[] lines = raw.split("\\r?\\n");
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i].trim();
            if (line.isEmpty()) continue;
            String[] parts = line.split("\\t");
            if (parts.length < 2) continue;
            String disp = parts[0].trim();
            String kind = parts[1].trim();
            if (disp.isEmpty() || kind.isEmpty()) continue;
            int cnt = 1;
            int ts = 0;
            try { if (parts.length >= 3) cnt = Math.max(1, Integer.parseInt(parts[2].trim())); } catch (NumberFormatException ignore) {}
            try { if (parts.length >= 4) ts = Math.max(0, Integer.parseInt(parts[3].trim())); } catch (NumberFormatException ignore) {}
            String kLow = disp.toLowerCase(Locale.ROOT);
            sLearnedIdentities.put(kLow, new LearnedIdentityEntry(kLow, disp, kind, cnt, ts));
        }
    }

    public static String describeIdentityKindVi(String kind) {
        if ("phone".equals(kind)) return "Số điện thoại";
        if ("cccd".equals(kind)) return "Căn cước (CCCD)";
        if ("cmnd".equals(kind)) return "CMND";
        if ("tax".equals(kind)) return "Mã số thuế";
        if ("passport".equals(kind)) return "Hộ chiếu";
        if ("bank".equals(kind)) return "Số tài khoản";
        return "Email";
    }

    public static boolean isInsideEmailOrUrlTokenBeforeCursor(CharSequence committedBefore) {
        if (committedBefore == null || committedBefore.length() == 0) return false;
        int end = committedBefore.length();
        if (Character.isWhitespace(committedBefore.charAt(end - 1))) return false;
        int start = end;
        int minScan = Math.max(0, end - 128);
        while (start > minScan && !Character.isWhitespace(committedBefore.charAt(start - 1))) {
            start--;
        }
        String tail = committedBefore.subSequence(start, end).toString();
        if (tail.indexOf('@') >= 0 || tail.contains("://")) return true;
        String low = tail.toLowerCase(Locale.ROOT);
        return low.startsWith("www.") || low.startsWith("mailto:");
    }

    private static boolean isRejectedAssetOrCodeTld(String domainPart, String tldLower) {
        if (tldLower == null || tldLower.isEmpty()) return true;
        String[] badTlds = {
            "js", "ts", "jsx", "tsx", "css", "scss", "map", "json", "xml", "yml", "yaml",
            "tgz", "gz", "zip", "rar", "7z", "apk", "jar", "dex", "so", "dll", "exe",
            "py", "java", "kt", "smali", "md", "txt", "log", "sql", "db"
        };
        for (int i = 0; i < badTlds.length; i++) {
            if (badTlds[i].equals(tldLower)) return true;
        }
        String[] imgTlds = {"png", "jpg", "jpeg", "webp", "svg", "gif", "ico", "avif", "bmp"};
        for (int i = 0; i < imgTlds.length; i++) {
            if (imgTlds[i].equals(tldLower)) {
                int dot = domainPart.indexOf('.');
                if (dot > 0 && dot == domainPart.lastIndexOf('.')) {
                    String firstLbl = domainPart.substring(0, dot).toLowerCase(Locale.ROOT);
                    if (firstLbl.endsWith("x") && firstLbl.length() >= 2 && firstLbl.length() <= 4) {
                        boolean digits = true;
                        for (int k = 0; k < firstLbl.length() - 1; k++) {
                            char ch = firstLbl.charAt(k);
                            if (ch < '0' || ch > '9') { digits = false; break; }
                        }
                        if (digits) return true;
                    }
                }
                return true;
            }
        }
        return false;
    }

    public static boolean isStrictValidEmailPure(String s) {
        if (s == null) return false;
        int n = s.length();
        if (n < 6 || n > 128) return false;
        int at = s.indexOf('@');
        if (at <= 0 || at > 64 || s.indexOf('@', at + 1) >= 0) return false;

        if (s.charAt(0) == '.' || s.charAt(at - 1) == '.') return false;
        boolean prevDot = false;
        for (int i = 0; i < at; i++) {
            char c = s.charAt(i);
            if (c == '.') {
                if (prevDot) return false;
                prevDot = true;
            } else {
                prevDot = false;
                boolean ok = (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z')
                        || (c >= '0' && c <= '9') || c == '_' || c == '%' || c == '+' || c == '-';
                if (!ok) return false;
            }
        }

        String dom = s.substring(at + 1);
        if (dom.length() < 4 || dom.length() > 120 || dom.indexOf('.') <= 0) return false;
        String[] labels = dom.split("\\.", -1);
        if (labels.length < 2) return false;
        for (int i = 0; i < labels.length; i++) {
            String lb = labels[i];
            if (lb.isEmpty() || lb.length() > 63) return false;
            if (lb.charAt(0) == '-' || lb.charAt(lb.length() - 1) == '-') return false;
            for (int k = 0; k < lb.length(); k++) {
                char c = lb.charAt(k);
                boolean ok = (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z')
                        || (c >= '0' && c <= '9') || c == '-';
                if (!ok) return false;
            }
        }
        String tld = labels[labels.length - 1];
        if (tld.length() < 2 || tld.length() > 24) return false;
        for (int k = 0; k < tld.length(); k++) {
            char c = tld.charAt(k);
            if (!((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z'))) return false;
        }
        return !isRejectedAssetOrCodeTld(dom, tld.toLowerCase(Locale.ROOT));
    }

    private static String stripOuterPunctForIdentity(String raw) {
        if (raw == null || raw.isEmpty()) return "";
        int start = 0;
        int end = raw.length();
        while (start < end) {
            char c = raw.charAt(start);
            if (Character.isLetterOrDigit(c) || c == '.') break;
            if (c == '+' && start + 1 < end && Character.isDigit(raw.charAt(start + 1))) break;
            start++;
        }
        while (end > start && !Character.isLetterOrDigit(raw.charAt(end - 1))) {
            end--;
        }
        return start < end ? raw.substring(start, end) : "";
    }

    public static String normalizePersonalIdentityTokenPure(String rawToken, String kind) {
        String s = stripOuterPunctForIdentity(rawToken);
        if (s.isEmpty()) return "";
        if ("email".equals(kind)) {
            return s.toLowerCase(Locale.ROOT);
        }
        if ("phone".equals(kind)) {
            StringBuilder sb = new StringBuilder(s.length());
            for (int i = 0; i < s.length(); i++) {
                char c = s.charAt(i);
                if ((c >= '0' && c <= '9') || (c == '+' && i == 0)) sb.append(c);
            }
            return sb.toString();
        }
        if ("passport".equals(kind)) {
            return s.toUpperCase(Locale.ROOT);
        }
        if ("bank".equals(kind) || "cccd".equals(kind) || "cmnd".equals(kind)) {
            StringBuilder sb = new StringBuilder(s.length());
            for (int i = 0; i < s.length(); i++) {
                char c = s.charAt(i);
                if (c >= '0' && c <= '9') sb.append(c);
            }
            return sb.toString();
        }
        return s;
    }

    private static String matchContextKeywordCategory(String prevWordLower) {
        if (prevWordLower == null || prevWordLower.isEmpty()) return "";
        String p = stripOuterPunctuation(prevWordLower).toLowerCase(Locale.ROOT);
        if (p.isEmpty()) return "";
        if ("email".equals(p) || "mail".equals(p) || "gmail".equals(p) || "mailto".equals(p)) return "email";
        if ("sđt".equals(p) || "sdt".equals(p) || "phone".equals(p) || "tel".equals(p)
                || "đt".equals(p) || "thoại".equals(p) || "mobile".equals(p) || "hotline".equals(p)) return "phone";
        if ("cccd".equals(p) || "cước".equals(p)) return "cccd";
        if ("cmnd".equals(p) || "cmt".equals(p) || "cmtnd".equals(p)) return "cmnd";
        if ("mst".equals(p) || "thuế".equals(p) || "tax".equals(p)) return "tax";
        if ("passport".equals(p) || "chiếu".equals(p) || "hc".equals(p)) return "passport";
        if ("stk".equals(p) || "khoản".equals(p) || "tk".equals(p) || "bank".equals(p)
                || "mbbank".equals(p) || "mb".equals(p) || "vcb".equals(p) || "vietcombank".equals(p)
                || "techcombank".equals(p) || "tcb".equals(p) || "bidv".equals(p) || "vietinbank".equals(p)
                || "acb".equals(p) || "vpbank".equals(p) || "tpbank".equals(p) || "agribank".equals(p)
                || "sacombank".equals(p) || "hdbank".equals(p) || "vib".equals(p) || "shb".equals(p)
                || "msb".equals(p) || "ocb".equals(p) || "lpbank".equals(p) || "seabank".equals(p)) return "bank";
        return "";
    }

    public static String classifyPersonalIdentityPure(String rawToken, String prevWordLower) {
        String s = stripOuterPunctForIdentity(rawToken);
        if (s.isEmpty() || s.length() > 128) return null;
        String ctxCat = matchContextKeywordCategory(prevWordLower);

        if (s.indexOf('@') >= 0) {
            return isStrictValidEmailPure(s) ? "email" : null;
        }

        // Check 13-digit MST format: dddddddddd-ddd (VN province 01..96, branch 001..999)
        if (s.length() == 14 && s.charAt(10) == '-') {
            boolean allDigits = true;
            for (int i = 0; i < 14; i++) {
                if (i == 10) continue;
                char c = s.charAt(i);
                if (c < '0' || c > '9') { allDigits = false; break; }
            }
            if (allDigits) {
                int prov = (s.charAt(0) - '0') * 10 + (s.charAt(1) - '0');
                int branch = (s.charAt(11) - '0') * 100 + (s.charAt(12) - '0') * 10 + (s.charAt(13) - '0');
                if (prov >= 1 && prov <= 96 && branch >= 1 && branch <= 999) {
                    return "tax";
                }
            }
        }

        // Check Passport (context-gated): [A-Z] + 7..8 digits
        if ("passport".equals(ctxCat) && (s.length() == 8 || s.length() == 9)) {
            char c0 = Character.toUpperCase(s.charAt(0));
            if (c0 >= 'A' && c0 <= 'Z' && c0 != 'D' && c0 != 'F' && c0 != 'I' && c0 != 'O' && c0 != 'U' && c0 != 'W') {
                boolean restDigits = true;
                for (int i = 1; i < s.length(); i++) {
                    char c = s.charAt(i);
                    if (c < '0' || c > '9') { restDigits = false; break; }
                }
                if (restDigits) return "passport";
            }
        }

        // Extract digits with optional leading '+' and optional internal '.' or '-'
        boolean hasLeadingPlus = (s.charAt(0) == '+');
        StringBuilder digitsSb = new StringBuilder(s.length());
        for (int i = hasLeadingPlus ? 1 : 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= '0' && c <= '9') {
                digitsSb.append(c);
            } else if (c == '.' || c == '-') {
                continue;
            } else {
                return null;
            }
        }
        String d = digitsSb.toString();
        int dLen = d.length();
        if (dLen < 6 || dLen > 19) return null;

        // Check non-zero tail
        boolean anyNonZeroTail = false;
        for (int i = Math.min(3, dLen - 1); i < dLen; i++) {
            if (d.charAt(i) != '0') { anyNonZeroTail = true; break; }
        }
        if (!anyNonZeroTail) return null;

        // Bank Account (context-gated first so 10/11/12-digit bank accounts preceded by "STK" are labeled "Số tài khoản"!)
        if ("bank".equals(ctxCat) && !hasLeadingPlus && dLen >= 6 && dLen <= 19) {
            return "bank";
        }

        // Vietnamese & International Phone Numbers
        if (hasLeadingPlus) {
            if (d.startsWith("84") && (dLen == 11 || dLen == 12)) {
                String national = "0" + d.substring(2);
                if (isValidVnPhoneDigits(national)) return "phone";
            } else if (d.charAt(0) >= '1' && d.charAt(0) <= '9' && dLen >= 8 && dLen <= 14) {
                return "phone";
            }
            return null;
        }
        if ("phone".equals(ctxCat) && d.startsWith("84") && (dLen == 11 || dLen == 12)) {
            if (isValidVnPhoneDigits("0" + d.substring(2))) return "phone";
        }
        if (isValidVnPhoneDigits(d)) {
            return "phone";
        }

        // Tax ID 10 digits (context-gated)
        if ("tax".equals(ctxCat) && dLen == 10 && s.indexOf('.') < 0) {
            int prov = (d.charAt(0) - '0') * 10 + (d.charAt(1) - '0');
            if (prov >= 1 && prov <= 96) return "tax";
        }

        // CCCD 12 digits (VN province 001..096 + century/gender 0..3 standalone or 0..9 with context + non-zero 6-digit serial)
        if (dLen == 12 && s.indexOf('.') < 0 && s.indexOf('-') < 0) {
            int prov = (d.charAt(0) - '0') * 100 + (d.charAt(1) - '0') * 10 + (d.charAt(2) - '0');
            int genderCentury = d.charAt(3) - '0';
            int serial = Integer.parseInt(d.substring(6, 12));
            boolean validGender = "cccd".equals(ctxCat) ? (genderCentury >= 0 && genderCentury <= 9) : (genderCentury >= 0 && genderCentury <= 3);
            if (prov >= 1 && prov <= 96 && validGender && serial > 0) {
                return "cccd";
            }
        }

        // CMND 9 digits (context-gated)
        if ("cmnd".equals(ctxCat) && dLen == 9 && s.indexOf('.') < 0) {
            int prov = (d.charAt(0) - '0') * 10 + (d.charAt(1) - '0');
            if (prov >= 1 && prov <= 38) return "cmnd";
        }
        return null;
    }

    private static boolean isValidVnPhoneDigits(String d) {
        int n = d.length();
        if (n == 10 && d.charAt(0) == '0') {
            char c1 = d.charAt(1);
            char c2 = d.charAt(2);
            if (c1 == '3') return c2 >= '2' && c2 <= '9';
            if (c1 == '5') return c2 == '2' || c2 == '5' || c2 == '6' || c2 == '8' || c2 == '9';
            if (c1 == '7') return c2 == '0' || (c2 >= '6' && c2 <= '9');
            if (c1 == '8') return c2 >= '1' && c2 <= '9';
            if (c1 == '9') return c2 != '5';
            return false;
        }
        if (n == 11 && d.charAt(0) == '0' && d.charAt(1) == '2') {
            return d.charAt(2) >= '0' && d.charAt(2) <= '9';
        }
        return false;
    }

    private static void recordLearnedIdentityLocked(int lang, String rawToken, String kind, int nowSec) {
        String norm = normalizePersonalIdentityTokenPure(rawToken, kind);
        if (norm.isEmpty()) return;
        ensureLearnedIdentitiesLoadedLocked(sAppCtx);
        String kLow = norm.toLowerCase(Locale.ROOT);
        LearnedIdentityEntry cur = sLearnedIdentities.get(kLow);
        if (cur == null) {
            if (sLearnedIdentities.size() >= 128) {
                String eldest = sLearnedIdentities.keySet().iterator().next();
                sLearnedIdentities.remove(eldest);
            }
            sLearnedIdentities.put(kLow, new LearnedIdentityEntry(kLow, norm, kind, 1, nowSec));
        } else {
            cur.count = Math.min(999, cur.count + 1);
            cur.lastUsedSec = nowSec;
            cur.kind = kind;
            cur.displayValue = norm;
        }
        persistLearnedIdentitiesLocked(sAppCtx);

        // Mirror emails <= 48 codepoints into active history dictionary for backward compatibility
        if ("email".equals(kind)) {
            long histPtr = (lang == LANG_VI) ? sViHistoryPtr : sEnHistoryPtr;
            long histSess = (lang == LANG_VI) ? sViHistSessionPtr : sEnHistSessionPtr;
            long mainPtr = (lang == LANG_VI) ? sViMainPtr : sEnMainPtr;
            int[] emailCps = stringToCodePoints(kLow);
            if (histPtr != 0L && emailCps.length > 0 && emailCps.length <= MAX_WORD_LEN) {
                long[] mainPtrs = mainPtr != 0L ? new long[]{mainPtr} : new long[0];
                sBackend.addUnigram(histPtr, emailCps, UNIGRAM_BOOST_REVERT_OR_EMAIL, nowSec);
                int[][] emailSeq = new int[][]{stringToCodePoints("\u0010"), emailCps};
                sBackend.addNgrams(histPtr, histSess, mainPtrs, emailSeq, 2, nowSec);
                sBackend.addNgrams(histPtr, histSess, mainPtrs, emailSeq, 2, nowSec);
                sHistoryDirty = true;
            }
        }
    }

    private static void scanIdentitiesInTextSliceLocked(int lang, String textSlice, String initialPrevWord) {
        if (textSlice == null || textSlice.trim().isEmpty()) return;
        int nowSec = (int) Math.max(1L, System.currentTimeMillis() / 1000L);
        String prevWord = initialPrevWord != null ? initialPrevWord : "";
        String[] wsTokens = textSlice.trim().split("\\s+");
        for (int i = 0; i < wsTokens.length; i++) {
            String rawWs = wsTokens[i];
            if (rawWs.isEmpty()) continue;
            // Split comma/semicolon lists (e.g. "a@b.com,c@d.com" or "0901234567;") while keeping URLs intact
            String[] subTokens = (rawWs.contains("://")) ? new String[]{rawWs} : rawWs.split("[,;]+");
            for (int sIdx = 0; sIdx < subTokens.length; sIdx++) {
                String piece = subTokens[sIdx];
                if (piece.isEmpty()) continue;
                String candidate = piece;
                int colon = piece.indexOf(':');
                if (colon > 0 && colon < piece.length() - 1 && !piece.contains("://")) {
                    String inlineLabel = stripOuterPunctuation(piece.substring(0, colon)).toLowerCase(Locale.ROOT);
                    if (!inlineLabel.isEmpty()) {
                        prevWord = inlineLabel;
                    }
                    candidate = piece.substring(colon + 1);
                } else if (colon == piece.length() - 1 && colon > 0) {
                    String lbl = stripOuterPunctuation(piece.substring(0, colon)).toLowerCase(Locale.ROOT);
                    if (!lbl.isEmpty()) prevWord = lbl;
                    continue;
                }
                String kind = classifyPersonalIdentityPure(candidate, prevWord);
                if (kind != null) {
                    recordLearnedIdentityLocked(lang, candidate, kind, nowSec);
                    // Keep prevWord only if more items share the same comma list (e.g. "SĐT: 090..., 091..."), else clear
                    if (sIdx == subTokens.length - 1) {
                        prevWord = "";
                    }
                } else {
                    String cleanWord = stripOuterPunctuation(candidate).toLowerCase(Locale.ROOT);
                    if (!cleanWord.isEmpty()) {
                        prevWord = cleanWord;
                    }
                }
            }
        }
    }

    private static void scanBufferedIdentitiesProgressivelyLocked(int lang, boolean flushAll) {
        int len = sSentenceBuf.length();
        if (len <= sIdentityScannedLen) return;
        int scanEnd = flushAll ? len : -1;
        if (!flushAll) {
            for (int i = len - 1; i >= sIdentityScannedLen; i--) {
                if (Character.isWhitespace(sSentenceBuf.charAt(i))) {
                    scanEnd = i + 1;
                    break;
                }
            }
        }
        if (scanEnd <= sIdentityScannedLen) return;

        // Capture one preceding word before sIdentityScannedLen so context labels ("STK: " -> "89988889993 ") work across commits!
        String prevCtxWord = "";
        if (sIdentityScannedLen > 0) {
            int p = sIdentityScannedLen;
            while (p > 0 && Character.isWhitespace(sSentenceBuf.charAt(p - 1))) p--;
            int wEnd = p;
            while (p > 0 && !Character.isWhitespace(sSentenceBuf.charAt(p - 1))) p--;
            if (wEnd > p) {
                prevCtxWord = stripOuterPunctuation(sSentenceBuf.substring(p, wEnd)).toLowerCase(Locale.ROOT);
            }
        } else if (!sCarryIdentityContextWord.isEmpty()) {
            prevCtxWord = sCarryIdentityContextWord;
            sCarryIdentityContextWord = "";
        }
        String slice = sSentenceBuf.substring(sIdentityScannedLen, scanEnd);
        scanIdentitiesInTextSliceLocked(lang, slice, prevCtxWord);
        sIdentityScannedLen = scanEnd;
    }

    private static void collectIdentityContextCandidatesLocked(
            String beforeStr, LinkedHashMap<String, CandidateItem> dest) {
        if (beforeStr == null || beforeStr.isEmpty()) return;
        ensureLearnedIdentitiesLoadedLocked(sAppCtx);
        if (sReady && sLearnedIdentities.isEmpty()) {
            int[] dummy = new int[6];
            scanHistoryDictLocked(sViHistoryPtr, dummy);
            scanHistoryDictLocked(sEnHistoryPtr, dummy);
        }
        if (sLearnedIdentities.isEmpty()) return;

        int p = beforeStr.length();
        while (p > 0 && (beforeStr.charAt(p - 1) == ' ' || beforeStr.charAt(p - 1) == '\t' || beforeStr.charAt(p - 1) == ':')) {
            p--;
        }
        int wEnd = p;
        while (p > 0 && !Character.isWhitespace(beforeStr.charAt(p - 1))) {
            p--;
        }
        if (wEnd <= p) return;
        String wantKind = matchContextKeywordCategory(beforeStr.substring(p, wEnd));
        if (wantKind.isEmpty()) return;

        ArrayList<LearnedIdentityEntry> matches = new ArrayList<LearnedIdentityEntry>();
        for (LearnedIdentityEntry e : sLearnedIdentities.values()) {
            if (wantKind.equals(e.kind)) matches.add(e);
        }
        Collections.sort(matches, new java.util.Comparator<LearnedIdentityEntry>() {
            @Override
            public int compare(LearnedIdentityEntry a, LearnedIdentityEntry b) {
                if (b.count != a.count) return b.count - a.count;
                return b.lastUsedSec - a.lastUsedSec;
            }
        });
        for (int i = 0; i < matches.size() && i < 3; i++) {
            LearnedIdentityEntry e = matches.get(i);
            String key = "0:" + e.keyLower;
            dest.put(key, new CandidateItem(e.displayValue, e.displayValue, 0, 2_000_000 - i * 1000 + e.count * 10, false));
        }
    }

    private static void collectIdentityPrefixCandidatesLocked(
            String beforeStr, String comp, String raw, LinkedHashMap<String, CandidateItem> dest) {
        ensureLearnedIdentitiesLoadedLocked(sAppCtx);
        if (sReady && sLearnedIdentities.isEmpty()) {
            int[] dummy = new int[6];
            scanHistoryDictLocked(sViHistoryPtr, dummy);
            scanHistoryDictLocked(sEnHistoryPtr, dummy);
        }
        if (sLearnedIdentities.isEmpty()) return;

        String tailBefore = "";
        if (beforeStr != null && !beforeStr.isEmpty() && !Character.isWhitespace(beforeStr.charAt(beforeStr.length() - 1))) {
            int end = beforeStr.length();
            int start = end;
            int minScan = Math.max(0, end - 96);
            while (start > minScan && !Character.isWhitespace(beforeStr.charAt(start - 1))) {
                char prevCh = beforeStr.charAt(start - 1);
                if (prevCh == ':' || prevCh == ',' || prevCh == ';' || prevCh == '(' || prevCh == '<') break;
                start--;
            }
            tailBefore = beforeStr.substring(start, end);
        }
        int replaceLen = tailBefore.length();
        String effComp = (raw != null && !raw.isEmpty() && tailBefore.indexOf('@') >= 0) ? raw : comp;
        String fullPrefix = (tailBefore + (effComp != null ? effComp : "")).toLowerCase(Locale.ROOT);
        if (fullPrefix.length() < 3 && fullPrefix.indexOf('@') < 0) return;
        if (fullPrefix.length() < 2) return;

        ArrayList<LearnedIdentityEntry> matches = new ArrayList<LearnedIdentityEntry>();
        for (LearnedIdentityEntry e : sLearnedIdentities.values()) {
            if (e.keyLower.startsWith(fullPrefix) && !e.keyLower.equals(fullPrefix)) {
                matches.add(e);
            }
        }
        if (matches.isEmpty() && raw != null && !raw.equals(effComp)) {
            String altPrefix = (tailBefore + raw).toLowerCase(Locale.ROOT);
            for (LearnedIdentityEntry e : sLearnedIdentities.values()) {
                if (e.keyLower.startsWith(altPrefix) && !e.keyLower.equals(altPrefix)) {
                    matches.add(e);
                }
            }
        }
        if (matches.isEmpty()) return;
        Collections.sort(matches, new java.util.Comparator<LearnedIdentityEntry>() {
            @Override
            public int compare(LearnedIdentityEntry a, LearnedIdentityEntry b) {
                if (b.count != a.count) return b.count - a.count;
                return b.lastUsedSec - a.lastUsedSec;
            }
        });
        for (int i = 0; i < matches.size() && i < 3; i++) {
            LearnedIdentityEntry e = matches.get(i);
            String key = replaceLen + ":" + e.keyLower;
            dest.put(key, new CandidateItem(e.displayValue, e.displayValue, replaceLen, 2_000_000 - i * 1000 + e.count * 10, false));
        }
    }

    private static void deleteTrailingLocked(int count) {
        if (count <= 0 || sSentenceBuf.length() == 0) return;
        int nextLen = Math.max(0, sSentenceBuf.length() - count);
        sSentenceBuf.setLength(nextLen);
        if (sRealtimeCoveredLen > nextLen) {
            sRealtimeCoveredLen = nextLen;
        }
        if (sIdentityScannedLen > nextLen) {
            sIdentityScannedLen = nextLen;
        }
    }

    private static void finalizeBufferedSentenceLocked(int lang) {
        String pending = sSentenceBuf.toString();
        if (pending.trim().isEmpty()) return;
        scanBufferedIdentitiesProgressivelyLocked(lang, true);
        if (sRealtimeCoveredLen < pending.length()) {
            String unlearned = sRealtimeCoveredLen > 0 ? pending.substring(sRealtimeCoveredLen) : pending;
            if (!unlearned.trim().isEmpty()) {
                learnSentenceLocked(lang, unlearned);
                return;
            }
        }
        if (lang == LANG_VI || lang == LANG_EN) {
            boolean hasAnyWord = false;
            boolean hasDiacritic = false;
            String[] rawParts = pending.trim().split("\\s+");
            for (int i = 0; i < rawParts.length; i++) {
                String tok = stripOuterPunctuation(rawParts[i]);
                if (!isLearnableProseWord(tok)) continue;
                hasAnyWord = true;
                if (hasAccentedLetter(tok)) {
                    hasDiacritic = true;
                    break;
                }
            }
            if (hasAnyWord) {
                if (hasDiacritic) {
                    sNormalSentenceCount++;
                    persistIntPref(PREF_NORMAL_SENTENCE_COUNT, sNormalSentenceCount);
                } else {
                    sNonAccentSentenceCount++;
                    persistIntPref(PREF_NON_ACCENT_SENTENCE_COUNT, sNonAccentSentenceCount);
                }
            }
        }
    }

    private static void learnCommittedRealtimeLocked(
            int lang, String committedPhrase, String sep, int replaceBeforeChars, boolean explicitUserPick) {
        if (committedPhrase == null || committedPhrase.isEmpty()) return;
        if (replaceBeforeChars > 0) {
            String replacedTail = sSentenceBuf.length() >= replaceBeforeChars
                    ? sSentenceBuf.substring(sSentenceBuf.length() - replaceBeforeChars)
                    : sSentenceBuf.toString();
            deleteTrailingLocked(replaceBeforeChars);
            String trimmedReplaced = replacedTail.trim();
            if (!trimmedReplaced.isEmpty()) {
                String[] replacedWords = trimmedReplaced.split("\\s+");
                for (String r : replacedWords) {
                    cancelPendingHistoryWriteLocked(lang, stripOuterPunctuation(r).toLowerCase(Locale.ROOT));
                }
                for (int r = 0; r < replacedWords.length && !sClauseTokens.isEmpty(); r++) {
                    sClauseTokens.remove(sClauseTokens.size() - 1);
                }
                popRecentTokensLocked(replacedWords.length);
            }
        }

        boolean continuingNonWhitespaceToken = sSentenceBuf.length() > 0
                && !Character.isWhitespace(sSentenceBuf.charAt(sSentenceBuf.length() - 1));
        boolean hasTrailingSeparator = sep != null && !sep.isEmpty()
                && (Character.isWhitespace(sep.charAt(0)) || isSentenceBoundaryChar(sep.charAt(0)) || sep.charAt(0) == ',');

        long histPtr = (lang == LANG_VI) ? sViHistoryPtr : sEnHistoryPtr;
        long mainPtr = (lang == LANG_VI) ? sViMainPtr : sEnMainPtr;
        if (histPtr != 0L && !continuingNonWhitespaceToken && (hasTrailingSeparator || explicitUserPick)) {
            int nowSec = (int) Math.max(1L, System.currentTimeMillis() / 1000L);
            String[] parts = committedPhrase.trim().split("\\s+");
            for (int i = 0; i < parts.length; i++) {
                String tok = stripOuterPunctuation(parts[i]);
                if (tok.isEmpty()) continue;
                if (classifyPersonalIdentityPure(parts[i], "") != null || tok.indexOf('@') >= 0) {
                    continue;
                }
                if (!isLearnableProseWord(tok)) continue;
                String lower = tok.toLowerCase(Locale.ROOT);
                int[] wc = stringToCodePoints(lower);
                if (wc.length == 0 || wc.length > MAX_WORD_LEN) continue;

                maybeLearnUserSelfCorrectionOnCommitLocked(lang, tok, lower);
                pushRecentTokenLocked(lower);

                boolean inMainDicts = isInMainDictsLocked(lang, mainPtr, wc);
                boolean inHistory = sBackend.getProbability(histPtr, wc) > 0;
                boolean correctable = sLastCommitCorrectable && parts.length == 1;
                int seen = 0;
                if (!explicitUserPick && !inMainDicts && !inHistory) {
                    seen = bumpOovSightingLocked(lower);
                }
                int plan = decideLearnPlanPure(explicitUserPick, inMainDicts, inHistory, correctable, hasAccentedLetter(lower), seen);
                if (plan != LEARN_SKIP) {
                    // Like the reference engine, ordinary words are learned only through n-grams: the native
                    // history filter then decides whether the token is a real word. A direct unigram write is
                    // reserved for words the user clearly wants (explicit pick, or an uncorrectable word typed
                    // again and again); it is written twice so the forgetting curve makes it visible at once.
                    boolean directUnigram = plan == LEARN_NGRAM_AND_UNIGRAM && lower.length() >= 2;
                    String prevTok = sClauseTokens.isEmpty()
                            ? "\u000f"
                            : sClauseTokens.get(sClauseTokens.size() - 1);
                    int uniProb = Math.max(UNIGRAM_NORMAL_PROB, 165);
                    if (explicitUserPick) {
                        // A word picked by hand is wanted now: protect it from autocorrection at once.
                        applyHistoryWriteLocked(new PendingHistoryWrite(lang, lower,
                                new int[][]{stringToCodePoints(prevTok), wc}, uniProb, directUnigram ? 2 : 0, nowSec, 0L));
                    } else {
                        queueHistoryWriteLocked(lang, lower, prevTok, wc, uniProb, directUnigram ? 2 : 0, nowSec);
                    }
                    sClauseTokens.add(lower);
                    if (sClauseTokens.size() > 16) {
                        sClauseTokens.remove(0);
                    }
                }
            }
        }
        String chunk = committedPhrase + (sep != null ? sep : "");
        boolean wasFullyCovered = (sRealtimeCoveredLen == sSentenceBuf.length());
        appendCommittedLocked(lang, chunk);
        scanBufferedIdentitiesProgressivelyLocked(lang, false);
        if (wasFullyCovered && sSentenceBuf.length() > 0) {
            sRealtimeCoveredLen = sSentenceBuf.length();
        }
    }

    private static void appendCommittedLocked(int lang, String text) {
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (sSentenceBuf.length() == 0 && !sLastFlushedEmailStem.isEmpty()) {
                if (!Character.isWhitespace(c) && !isSentenceBoundaryChar(c)) {
                    sSentenceBuf.append(sLastFlushedEmailStem);
                    sRealtimeCoveredLen = sSentenceBuf.length();
                    sIdentityScannedLen = 0;
                }
                sLastFlushedEmailStem = "";
            }
            sSentenceBuf.append(c);
            boolean boundary = (c == '.' || c == '?' || c == '!' || c == '\n' || c == ';');
            if (boundary && !looksLikeIncompleteEmailOrDomain(sSentenceBuf)) {
                String savedStem = (c == '.') ? extractTrailingEmailStemOnPeriod(sSentenceBuf) : "";
                finalizeBufferedSentenceLocked(lang);
                sSentenceBuf.setLength(0);
                sRealtimeCoveredLen = 0;
                sIdentityScannedLen = 0;
                sLastFlushedEmailStem = savedStem;
                sCarryIdentityContextWord = "";
                sClauseTokens.clear();
            } else if (sSentenceBuf.length() >= 64 && Character.isWhitespace(c)) {
                String carryCtx = extractTrailingContextKeyword(sSentenceBuf);
                finalizeBufferedSentenceLocked(lang);
                sSentenceBuf.setLength(0);
                sRealtimeCoveredLen = 0;
                sIdentityScannedLen = 0;
                sLastFlushedEmailStem = "";
                sCarryIdentityContextWord = carryCtx;
                sClauseTokens.clear();
            }
        }
    }

    private static String extractTrailingContextKeyword(CharSequence buf) {
        int p = buf.length();
        while (p > 0 && (Character.isWhitespace(buf.charAt(p - 1)) || buf.charAt(p - 1) == ':')) {
            p--;
        }
        int wEnd = p;
        while (p > 0 && !Character.isWhitespace(buf.charAt(p - 1))) {
            p--;
        }
        if (wEnd <= p) return "";
        String clean = stripOuterPunctuation(buf.subSequence(p, wEnd).toString()).toLowerCase(Locale.ROOT);
        return !matchContextKeywordCategory(clean).isEmpty() ? clean : "";
    }

    private static String extractTrailingEmailStemOnPeriod(CharSequence buf) {
        int n = buf.length();
        if (n < 2 || buf.charAt(n - 1) != '.') return "";
        int start = n - 1;
        while (start > 0 && !Character.isWhitespace(buf.charAt(start - 1))) {
            char prev = buf.charAt(start - 1);
            if (prev == ':' || prev == ',' || prev == ';' || prev == '(' || prev == '<') break;
            start--;
        }
        int tokLen = (n - 1) - start;
        if (tokLen <= 0 || tokLen > 64) return "";
        for (int i = start; i < n - 1; i++) {
            char c = buf.charAt(i);
            boolean ok = (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z')
                    || (c >= '0' && c <= '9') || c == '.' || c == '_' || c == '%' || c == '+' || c == '-';
            if (!ok) return "";
        }
        return buf.subSequence(start, n).toString();
    }

    private static boolean looksLikeIncompleteEmailOrDomain(CharSequence buf) {
        int n = buf.length();
        if (n < 2 || buf.charAt(n - 1) != '.') return false;
        int start = n - 1;
        while (start > 0 && !Character.isWhitespace(buf.charAt(start - 1))) {
            start--;
        }
        int tokLen = (n - 1) - start;
        if (tokLen <= 0 || tokLen > 96) return false;
        boolean hasDigit = false;
        boolean hasLetter = false;
        boolean allPhoneChars = true;
        int digitsSinceSep = 0;
        for (int i = start; i < n - 1; i++) {
            char c = buf.charAt(i);
            if (c == '@') return true;
            if (c >= '0' && c <= '9') {
                hasDigit = true;
                digitsSinceSep++;
            } else if (c == '.' || c == '-') {
                digitsSinceSep = 0;
            } else if ((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z')) {
                hasLetter = true;
            }
            if (!((c >= '0' && c <= '9') || c == '.' || c == '-' || (c == '+' && i == start))) {
                allPhoneChars = false;
            }
        }
        // Keep dotted phone numbers ("090.123.4567") intact without blocking full numbers ("89988889993.") or ASCII prose ("ngay.")
        return allPhoneChars && hasDigit && !hasLetter && digitsSinceSep >= 1 && digitsSinceSep <= 4;
    }

    static boolean shouldDeferProximityRebuildPure(boolean liveCorrectionSession, int composingLen) {
        return liveCorrectionSession || composingLen > 0;
    }

    static final int LEARN_SKIP = 0;
    static final int LEARN_NGRAM_ONLY = 1;
    static final int LEARN_NGRAM_AND_UNIGRAM = 2;

    /**
     * Learning policy for one committed token.
     * Dictionary/history words and unknown words feed n-grams only; a direct unigram write happens only on an
     * explicit pick of an unknown word, or when an unknown word that the dictionaries cannot correct has been
     * typed {@link #OOV_LEARN_SIGHTINGS} times. A token the dictionaries could correct is never written directly,
     * so a repeated typo cannot switch autocorrection off for itself.
     */
    static int decideLearnPlanPure(boolean explicitUserPick, boolean inMainDicts, boolean inHistory,
                                   boolean correctable, boolean hasAccent, int oovSightings) {
        if (explicitUserPick) {
            return (inMainDicts || inHistory) ? LEARN_NGRAM_ONLY : LEARN_NGRAM_AND_UNIGRAM;
        }
        if (inMainDicts || inHistory) return LEARN_NGRAM_ONLY;
        if (correctable) return LEARN_SKIP;
        if (hasAccent && oovSightings < OOV_LEARN_SIGHTINGS) return LEARN_NGRAM_ONLY;
        if (oovSightings >= OOV_LEARN_SIGHTINGS) return LEARN_NGRAM_AND_UNIGRAM;
        return oovSightings >= 2 ? LEARN_NGRAM_ONLY : LEARN_SKIP;
    }

    /**
     * True when a consonant-prefix abbreviation ("bnaj" -> "bnạ") is more likely a typo than a shorthand:
     * one stray consonant in front of a syllable of at most three keystrokes, and not a known expansion.
     */
    static boolean isLikelyTypoAbbreviationPure(String raw, boolean knownExpansion) {
        if (knownExpansion || raw == null) return false;
        String low = raw.toLowerCase(Locale.ROOT);
        if (low.length() < 3) return false;
        int split = resolveAbbrevSplitIndex(low);
        if (split != 1) return false;
        return low.length() - split <= 3;
    }

    private static boolean isInMainDictsLocked(int lang, long mainPtr, int[] wc) {
        if (mainPtr != 0L && sBackend.getProbability(mainPtr, wc) > 0) return true;
        if (lang == LANG_VI && sEnMainPtr != 0L && sBackend.getProbability(sEnMainPtr, wc) > 0) return true;
        return lang == LANG_VI && sBaseCharViPtr != 0L && sBackend.getProbability(sBaseCharViPtr, wc) > 0;
    }

    private static int bumpOovSightingLocked(String lower) {
        Integer prevSeen = sOovSightings.get(lower);
        int nextSeen = (prevSeen == null ? 0 : prevSeen.intValue()) + 1;
        if (sOovSightings.size() >= 64 && !sOovSightings.containsKey(lower)) {
            String eldest = sOovSightings.keySet().iterator().next();
            sOovSightings.remove(eldest);
        }
        sOovSightings.put(lower, Integer.valueOf(nextSeen));
        return nextSeen;
    }

    private static void queueHistoryWriteLocked(int lang, String word, String prevTok, int[] wc,
                                                int unigramProb, int unigramRepeats, int nowSec) {
        drainDueHistoryWritesLocked(false);
        int[][] ngram = new int[][]{stringToCodePoints(prevTok), wc};
        sPendingHistoryWrites.add(new PendingHistoryWrite(lang, word, ngram, unigramProb, unigramRepeats, nowSec,
                safeUptimeMillis() + HISTORY_LEARN_DELAY_MS));
    }

    /** Writes queued history entries whose delay has passed (all of them when {@code all}). */
    private static void drainDueHistoryWritesLocked(boolean all) {
        if (sPendingHistoryWrites.isEmpty()) return;
        long now = safeUptimeMillis();
        while (!sPendingHistoryWrites.isEmpty()) {
            PendingHistoryWrite w = sPendingHistoryWrites.get(0);
            if (!all && w.dueMs > now) break;
            sPendingHistoryWrites.remove(0);
            applyHistoryWriteLocked(w);
        }
    }

    private static void applyHistoryWriteLocked(PendingHistoryWrite w) {
        long histPtr = (w.lang == LANG_VI) ? sViHistoryPtr : sEnHistoryPtr;
        if (!sReady || histPtr == 0L) return;
        long histSess = (w.lang == LANG_VI) ? sViHistSessionPtr : sEnHistSessionPtr;
        long mainPtr = (w.lang == LANG_VI) ? sViMainPtr : sEnMainPtr;
        for (int i = 0; i < w.unigramRepeats; i++) {
            sBackend.addUnigram(histPtr, w.ngram[1], w.unigramProb, w.timestampSec);
        }
        sBackend.addNgrams(histPtr, histSess, mainPtr != 0L ? new long[]{mainPtr} : new long[0],
                w.ngram, 2, w.timestampSec);
        sHistoryDirty = true;
    }

    /** Takes back a revert boost when the user deletes the restored word too, before the learn delay ran out. */
    private static void undoRecentBoostLocked(int lang, String word) {
        PendingHistoryWrite b = sUndoableBoost;
        sUndoableBoost = null;
        if (b == null || b.lang != lang || !b.word.equals(word) || safeUptimeMillis() > b.dueMs) return;
        long histPtr = (lang == LANG_VI) ? sViHistoryPtr : sEnHistoryPtr;
        if (histPtr != 0L && sBackend.removeUnigram(histPtr, b.ngram[1])) {
            sHistoryDirty = true;
        }
    }

    /** Drops the most recent queued write of {@code word}: the user deleted or reverted it before it was learned. */
    private static void cancelPendingHistoryWriteLocked(int lang, String word) {
        for (int i = sPendingHistoryWrites.size() - 1; i >= 0; i--) {
            PendingHistoryWrite w = sPendingHistoryWrites.get(i);
            if (w.lang == lang && w.word.equals(word)) {
                sPendingHistoryWrites.remove(i);
                return;
            }
        }
    }

    private static void pushRecentTokenLocked(String lower) {
        sRecentTokens.add(lower);
        if (sRecentTokens.size() > MAX_RECENT_TOKENS) sRecentTokens.remove(0);
    }

    private static void popRecentTokensLocked(int count) {
        for (int i = 0; i < count && !sRecentTokens.isEmpty(); i++) {
            sRecentTokens.remove(sRecentTokens.size() - 1);
        }
    }

    public static void drainPendingHistoryForTest() {
        synchronized (ENGINE_LOCK) {
            drainDueHistoryWritesLocked(true);
        }
    }

    private static void boostWordIntoHistoryLocked(int lang, String rawWord) {
        if (rawWord == null || rawWord.isEmpty()) return;
        if (rawWord.indexOf('@') >= 0 && !isStrictValidEmailPure(rawWord)) {
            return;
        }
        long histPtr = (lang == LANG_VI) ? sViHistoryPtr : sEnHistoryPtr;
        if (histPtr == 0L) return;

        int nowSec = (int) Math.max(1L, System.currentTimeMillis() / 1000L);
        String lower = rawWord.toLowerCase(Locale.ROOT);
        int[] lowerCps = stringToCodePoints(lower);
        if (lowerCps.length == 0 || lowerCps.length > MAX_WORD_LEN) return;
        String prevTok = sClauseTokens.isEmpty() ? "\u000f" : sClauseTokens.get(sClauseTokens.size() - 1);
        boolean wasInHistory = sBackend.getProbability(histPtr, lowerCps) > 0;
        PendingHistoryWrite boost = new PendingHistoryWrite(lang, lower,
                new int[][]{stringToCodePoints(prevTok), lowerCps}, UNIGRAM_BOOST_REVERT_OR_EMAIL, 1, nowSec,
                safeUptimeMillis() + HISTORY_LEARN_DELAY_MS);
        applyHistoryWriteLocked(boost);
        sUndoableBoost = wasInHistory ? null : boost;
        sClauseTokens.add(lower);
        pushRecentTokenLocked(lower);
    }

    private static void learnSentenceLocked(int lang, String sentence) {
        if (sentence == null) return;
        long histPtr = (lang == LANG_VI) ? sViHistoryPtr : sEnHistoryPtr;
        long histSess = (lang == LANG_VI) ? sViHistSessionPtr : sEnHistSessionPtr;
        long mainPtr = (lang == LANG_VI) ? sViMainPtr : sEnMainPtr;
        if (histPtr == 0L) return;

        String[] rawParts = sentence.trim().split("\\s+");
        ArrayList<String> cleanTokens = new ArrayList<String>(rawParts.length);
        int nowSec = (int) Math.max(1L, System.currentTimeMillis() / 1000L);
        long[] mainPtrs = mainPtr != 0L ? new long[]{mainPtr} : new long[0];
        boolean hasDiacritic = false;

        for (int i = 0; i < rawParts.length; i++) {
            String tok = stripOuterPunctuation(rawParts[i]);
            if (tok.isEmpty()) continue;

            if (classifyPersonalIdentityPure(rawParts[i], "") != null || rawParts[i].indexOf('@') >= 0) {
                continue;
            }

            if (!isLearnableProseWord(tok)) continue;
            for (int k = 0; k < tok.length(); k++) {
                char ch = tok.charAt(k);
                if (ch >= '\u00c0' && ch <= '\u1ef9') {
                    hasDiacritic = true;
                    break;
                }
            }
            String lower = tok.toLowerCase(Locale.ROOT);
            int[] wc = stringToCodePoints(lower);
            if (wc.length == 0 || wc.length > MAX_WORD_LEN) continue;
            boolean inMainDicts = isInMainDictsLocked(lang, mainPtr, wc);
            boolean inHistory = sBackend.getProbability(histPtr, wc) > 0;
            // Sentence-level replay only feeds n-grams: unigrams come from the native history filter.
            if (inMainDicts || inHistory || hasAccentedLetter(lower)) {
                cleanTokens.add(lower);
            }
        }

        if (cleanTokens.isEmpty()) return;

        if (lang == LANG_VI || lang == LANG_EN) {
            if (hasDiacritic) {
                sNormalSentenceCount++;
                persistIntPref(PREF_NORMAL_SENTENCE_COUNT, sNormalSentenceCount);
            } else {
                sNonAccentSentenceCount++;
                persistIntPref(PREF_NON_ACCENT_SENTENCE_COUNT, sNonAccentSentenceCount);
            }
        }

        // Prepend BOS marker "\u000f" and record sliding windows up to 5 words (maxNgram=2 for v402)
        ArrayList<int[]> seqCps = new ArrayList<int[]>(cleanTokens.size() + 1);
        seqCps.add(stringToCodePoints("\u000f"));
        for (int i = 0; i < cleanTokens.size(); i++) {
            int[] wc = stringToCodePoints(cleanTokens.get(i));
            if (wc.length > 0 && wc.length <= MAX_WORD_LEN) {
                seqCps.add(wc);
            }
        }
        int total = seqCps.size();
        for (int start = 0; start < total - 1; start++) {
            int end = Math.min(total, start + 5);
            int[][] window = new int[end - start][];
            for (int j = start; j < end; j++) {
                window[j - start] = seqCps.get(j);
            }
            sBackend.addNgrams(histPtr, histSess, mainPtrs, window, 2, nowSec);
            if (end == total) break;
        }
        sHistoryDirty = true;
    }

    private static String stripOuterPunctuation(String s) {
        int start = 0;
        int end = s.length();
        while (start < end && !Character.isLetterOrDigit(s.charAt(start))) {
            start++;
        }
        while (end > start && !Character.isLetterOrDigit(s.charAt(end - 1))) {
            end--;
        }
        return start < end ? s.substring(start, end) : "";
    }

    private static boolean isLearnableProseWord(String tok) {
        if (tok.isEmpty() || tok.length() > MAX_WORD_LEN) return false;
        boolean hasLetter = false;
        for (int i = 0; i < tok.length(); i++) {
            char c = tok.charAt(i);
            if (Character.isDigit(c) || c == '/' || c == ':' || c == '_') {
                return false;
            }
            if (Character.isLetter(c)) {
                hasLetter = true;
            }
        }
        return hasLetter;
    }

    /** Written while typing, sentence by sentence. Nothing on screen depends on them. */
    static boolean isTypingDataKey(String key) {
        return PREF_NORMAL_SENTENCE_COUNT.equals(key)
                || PREF_NON_ACCENT_SENTENCE_COUNT.equals(key)
                || PREF_WRONG_SPECIAL_COUNT.equals(key)
                || PREF_LEARNED_IDENTITIES.equals(key)
                || GBramsNumRowEmoji.PREF_USAGE.equals(key);
    }

    private static void persistIntPref(String key, int val) {
        Context ctx = sAppCtx;
        if (ctx == null) return;
        SharedPreferences sp = BramsPrefs.get(ctx);
        if (sp != null) {
            sp.edit().putInt(key, val).apply();
        }
    }

    // =========================================================================
    // PURE TEXT / CONTEXT / CODEPOINT UTILITIES
    // =========================================================================

    public static PrevContext extractPrevContext(
            CharSequence fullSurrounding, int selStart, String activeComposing) {
        int[][] prevWords = new int[MAX_PREV_WORDS][];
        for (int i = 0; i < MAX_PREV_WORDS; i++) {
            prevWords[i] = EMPTY_INT;
        }
        boolean[] isBos = new boolean[MAX_PREV_WORDS];

        if (fullSurrounding == null || selStart <= 0) {
            isBos[0] = true;
            return new PrevContext("", prevWords, isBos);
        }
        int end = Math.min(selStart, fullSurrounding.length());
        String sub = fullSurrounding.subSequence(0, end).toString();
        if (activeComposing != null && !activeComposing.isEmpty() && sub.endsWith(activeComposing)) {
            sub = sub.substring(0, sub.length() - activeComposing.length());
        }

        int p = sub.length();
        int slot = 0;
        while (p > 0 && slot < MAX_PREV_WORDS) {
            // Skip horizontal whitespace
            while (p > 0 && (sub.charAt(p - 1) == ' ' || sub.charAt(p - 1) == '\t')) {
                p--;
            }
            if (p <= 0) {
                if (slot > 0) {
                    isBos[slot - 1] = true;
                } else {
                    isBos[0] = true;
                }
                break;
            }
            char tail = sub.charAt(p - 1);
            if (isSentenceBoundaryChar(tail)) {
                if (slot > 0) {
                    isBos[slot - 1] = true;
                } else {
                    isBos[0] = true;
                }
                break;
            }
            if (!isWordTokenChar(tail)) {
                p--;
                continue;
            }
            int wordEnd = p;
            while (p > 0 && isWordTokenChar(sub.charAt(p - 1))) {
                p--;
            }
            String word = sub.substring(p, wordEnd).toLowerCase(Locale.ROOT);
            int[] cps = stringToCodePoints(word);
            if (cps.length > 0 && cps.length <= MAX_WORD_LEN) {
                prevWords[slot++] = cps;
            }
            if (p == 0 && slot > 0) {
                isBos[slot - 1] = true;
            }
        }
        return new PrevContext(sub, prevWords, isBos);
    }

    private static boolean isSentenceBoundaryChar(char c) {
        return c == '.' || c == '?' || c == '!' || c == '\n' || c == ';';
    }

    private static boolean isWordTokenChar(char c) {
        return Character.isLetterOrDigit(c) || c == '\'';
    }

    public static String applyInputCase(String suggestion, String userInput) {
        if (suggestion == null || suggestion.isEmpty() || userInput == null || userInput.isEmpty()) {
            return suggestion;
        }
        boolean firstUpper = false;
        boolean allUpper = true;
        int letterCount = 0;
        for (int i = 0; i < userInput.length(); i++) {
            char c = userInput.charAt(i);
            if (Character.isLetter(c)) {
                if (letterCount == 0) {
                    firstUpper = Character.isUpperCase(c);
                }
                if (!Character.isUpperCase(c)) {
                    allUpper = false;
                }
                letterCount++;
            }
        }
        if (letterCount == 0) return suggestion;
        if (allUpper && letterCount >= 2) {
            return suggestion.toUpperCase(Locale.ROOT);
        }
        if (firstUpper) {
            int firstCp = suggestion.codePointAt(0);
            int firstLen = Character.charCount(firstCp);
            return new String(Character.toChars(Character.toUpperCase(firstCp))) + suggestion.substring(firstLen);
        }
        return suggestion;
    }

    public static int[] stringToCodePoints(String s) {
        if (s == null || s.isEmpty()) return EMPTY_INT;
        int cpCount = s.codePointCount(0, s.length());
        int[] out = new int[cpCount];
        int idx = 0;
        for (int off = 0; off < s.length(); ) {
            int cp = s.codePointAt(off);
            out[idx++] = cp;
            off += Character.charCount(cp);
        }
        return out;
    }

    private static int[] toMinusOnePadded48(String s) {
        int[] arr = new int[MAX_WORD_LEN];
        Arrays.fill(arr, -1);
        if (s == null || s.isEmpty()) return arr;
        int idx = 0;
        for (int off = 0; off < s.length() && idx < MAX_WORD_LEN; ) {
            int cp = s.codePointAt(off);
            arr[idx++] = cp;
            off += Character.charCount(cp);
        }
        return arr;
    }

    private static int[] toZeroPadded48(String s) {
        int[] arr = new int[MAX_WORD_LEN];
        if (s == null || s.isEmpty()) return arr;
        int idx = 0;
        for (int off = 0; off < s.length() && idx < MAX_WORD_LEN; ) {
            int cp = s.codePointAt(off);
            arr[idx++] = cp;
            off += Character.charCount(cp);
        }
        return arr;
    }

    private static String extractSuggestionSlot(int[] outCodePoints, int slotIndex) {
        int base = slotIndex * MAX_WORD_LEN;
        int len = 0;
        while (len < MAX_WORD_LEN) {
            int cp = outCodePoints[base + len];
            if (cp <= 0) break;
            len++;
        }
        if (len == 0) return "";
        StringBuilder sb = new StringBuilder(len);
        for (int i = 0; i < len; i++) {
            sb.appendCodePoint(outCodePoints[base + i]);
        }
        return sb.toString();
    }

    private static long safeUptimeMillis() {
        try {
            return SystemClock.uptimeMillis();
        } catch (UnsatisfiedLinkError e) {
            return System.nanoTime() / 1000000L;
        }
    }

    public static String codePointsToString(int[] cps, int maxLen) {
        if (cps == null || cps.length == 0 || maxLen <= 0) return "";
        int lim = Math.min(cps.length, maxLen);
        StringBuilder sb = new StringBuilder(lim);
        for (int i = 0; i < lim; i++) {
            int cp = cps[i];
            if (cp <= 0) break;
            sb.appendCodePoint(cp);
        }
        return sb.toString();
    }

    // =========================================================================
    // JVM UNIT TEST HOOKS
    // =========================================================================

    public static void installMockReadyEngineForTest(NativeBackend mock) {
        synchronized (ENGINE_LOCK) {
            sBackend = mock;
            sAppCtx = null;
            sViMainPtr = mock.openViMainDict("mock_pack");
            sViSessionPtr = mock.openSession("vi", sViMainPtr, 1000L);
            sViAutoCorrSessionPtr = mock.openSession("vi", sViMainPtr, 1000L);
            sViSugCorrSessionPtr = mock.openSession("vi", sViMainPtr, 1000L);
            sBaseCharViPtr = mock.openSubDict("mock_pack", 1130496L, 100L);
            sEnMainPtr = mock.openSubDict("mock_pack", 1146880L, 1000L);
            sEnSessionPtr = mock.openSession("en", sEnMainPtr, 1000L);
            sEnAutoCorrSessionPtr = mock.openSession("en", sEnMainPtr, 1000L);
            sEnSugCorrSessionPtr = mock.openSession("en", sEnMainPtr, 1000L);
            sViHistoryPtr = mock.createMemoryHistoryDict("UserHistoryDictionary.vi", "vi", 1L);
            sViHistSessionPtr = mock.openSession("vi", sViHistoryPtr, 0L);
            sEnHistoryPtr = mock.createMemoryHistoryDict("UserHistoryDictionary.en", "en", 1L);
            sEnHistSessionPtr = mock.openSession("en", sEnHistoryPtr, 0L);
            sDefaultProxPtr = buildStandardQwertyProximityLocked(mock);
            sProxPtr = 0L;
            sWrongSpecialCount = 0;
            sNormalSentenceCount = 0;
            sNonAccentSentenceCount = 0;
            sSentenceBuf.setLength(0);
            sRealtimeCoveredLen = 0;
            sIdentityScannedLen = 0;
            sLastFlushedEmailStem = "";
            sCarryIdentityContextWord = "";
            sClauseTokens.clear();
            sRecentTokens.clear();
            sPendingHistoryWrites.clear();
            sUndoableBoost = null;
            sOovSightings.clear();
            sPendingRevert = null;
            sPendingRecompose = null;
            sRecomposedTrailingSpace = false;
            sComposedBuf.setLength(0);
            sRawBuf.setLength(0);
            sOrigRawBuf.setLength(0);
            sHadKeyCorrection = false;
            sActiveAbbrevComposed = false;
            sTelexEscapeLockPos = -1;
            sTouchLen = 0;
            sBsLen = 0;
            sHasBsHistory = false;
            sReady = true;
            syncNativeVietOptionsLocked();
        }
    }

    public static void resetBackendForTest() {
        synchronized (ENGINE_LOCK) {
            sReady = false;
            sBackend = PROD_BACKEND;
            sCachedEnabledLangs = null;
            sCachedActiveLangTag = null;
            sCachedTypingLang = null;
            sLastSubtypeLangFamily = null;
            sCachedViMethod = null;
            sCachedMarkAnywhere = null;
            sCachedModernStyle = null;
            sCachedAutoRecover = null;
            sCachedEnhancedTelex = null;
            sCachedQuickPrefix = null;
            sCachedQuickSuffix = null;
            sCachedMode = null;
            sCachedSpellCheck = null;
            sCachedHabitLearning = null;
            sViMainPtr = 0L;
            sViSessionPtr = 0L;
            sViAutoCorrSessionPtr = 0L;
            sViSugCorrSessionPtr = 0L;
            sBaseCharViPtr = 0L;
            sEnMainPtr = 0L;
            sEnSessionPtr = 0L;
            sEnAutoCorrSessionPtr = 0L;
            sEnSugCorrSessionPtr = 0L;
            sViHistoryPtr = 0L;
            sViHistSessionPtr = 0L;
            sEnHistoryPtr = 0L;
            sEnHistSessionPtr = 0L;
            sViHistPath = null;
            sEnHistPath = null;
            sUserBlacklistPath = null;
            sDefaultProxPtr = 0L;
            sProxPtr = 0L;
            sActiveAutoCorrPtr = 0L;
            sAppendableStarted = false;
            sComposedBuf.setLength(0);
            sRawBuf.setLength(0);
            sOrigRawBuf.setLength(0);
            sHadKeyCorrection = false;
            sActiveAbbrevComposed = false;
            sTelexEscapeLockPos = -1;
            sSentenceBuf.setLength(0);
            sRealtimeCoveredLen = 0;
            sIdentityScannedLen = 0;
            sLastFlushedEmailStem = "";
            sCarryIdentityContextWord = "";
            sClauseTokens.clear();
            sRecentTokens.clear();
            sPendingHistoryWrites.clear();
            sUndoableBoost = null;
            sOovSightings.clear();
            sPendingRevert = null;
            sPendingRecompose = null;
            sRecomposedTrailingSpace = false;
        }
    }

    public static int getNormalSentenceCountForTest() {
        return sNormalSentenceCount;
    }

    public static void bindHabitStorageDirForTest(
            File smartImeDir, NativeBackend mock, long viHistPtr, long enHistPtr) {
        installMockReadyEngineForTest(mock);
        synchronized (ENGINE_LOCK) {
            sViHistoryPtr = viHistPtr;
            sViHistSessionPtr = mock.openSession("vi", viHistPtr, 0L);
            sEnHistoryPtr = enHistPtr;
            sEnHistSessionPtr = mock.openSession("en", enHistPtr, 0L);
            sViHistPath = new File(smartImeDir, "UserHistoryDictionary.vi.dict").getAbsolutePath();
            sEnHistPath = new File(smartImeDir, "UserHistoryDictionary.en.dict").getAbsolutePath();
            sUserBlacklistPath = new File(smartImeDir, "user_blacklist.bin").getAbsolutePath();
        }
    }
}
