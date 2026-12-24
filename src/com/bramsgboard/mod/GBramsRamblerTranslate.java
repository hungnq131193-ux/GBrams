package com.bramsgboard.mod;

import android.content.Context;
import android.inputmethodservice.InputMethodService;
import android.os.Handler;
import android.os.Looper;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.widget.Toast;

import java.util.LinkedHashMap;

/**
 * Speak one language, write another. The original text goes into the field first and is swapped for the
 * translation only while it still sits right before the cursor, so a slow or failed request never loses text.
 */
public final class GBramsRamblerTranslate {
    private GBramsRamblerTranslate() {}

    public static final String KEY_ON = "rambler_translate";
    /** "" = only the apps that have their own rule. */
    public static final String KEY_LANG = "rambler_translate_lang";
    public static final String KEY_BILINGUAL = "rambler_translate_both";
    /** JSON: package to language code, with a trailing "+" when the original is kept too. */
    public static final String KEY_APPS = "rambler_translate_apps";

    public static final String[] LANG_CODES = {
            "en", "vi", "zh-CN", "zh-TW", "ja", "ko", "fr", "de", "es", "pt", "ru", "th", "id", "hi", "ar"
    };
    public static final String[] LANG_NAMES = {
            "Tiếng Anh", "Tiếng Việt", "Tiếng Trung (giản thể)", "Tiếng Trung (phồn thể)", "Tiếng Nhật", "Tiếng Hàn",
            "Tiếng Pháp", "Tiếng Đức", "Tiếng Tây Ban Nha", "Tiếng Bồ Đào Nha", "Tiếng Nga", "Tiếng Thái",
            "Tiếng Indonesia", "Tiếng Hindi", "Tiếng Ả Rập"
    };

    static final int MAX_CHARS = 4500;
    private static final long SETTLE_MS = 600L;

    /** What is in the field after a translation and what to put back. Main thread only, except the null check. */
    private static final class Undo {
        EditorInfo field;
        String original;
        String translated;
        String lang;
        boolean showingOriginal;
        long changedAt;
    }

    private static volatile Undo sUndo;
    private static volatile int sSeq;

    public static String langName(String code) {
        for (int i = 0; i < LANG_CODES.length; i++) {
            if (LANG_CODES[i].equals(code)) return LANG_NAMES[i];
        }
        return code;
    }

    public static LinkedHashMap<String, String> getAppRules(Context ctx) {
        return GBramsRambler.readMap(ctx, KEY_APPS);
    }

    /** Language code (with "+" for bilingual) for this app, or null when nothing should be translated. */
    static String ruleFor(Context ctx, String pkg) {
        if (!GBramsRambler.isOn(ctx, KEY_ON)) return null;
        String app = getAppRules(ctx).get(pkg);
        if (app != null) return app;
        String lang = GBramsRambler.getText(ctx, KEY_LANG);
        if (lang.isEmpty()) return null;
        return GBramsRambler.isOn(ctx, KEY_BILINGUAL) ? lang + "+" : lang;
    }

    static void start(final InputMethodService ims, final EditorInfo field, final String original,
                      String rule, final boolean send) {
        if (ims == null || rule == null) return;
        if (original.isEmpty()) {
            toast(ims, "Đoạn này là sửa chữ có sẵn nên không dịch");
            return;
        }
        if (original.length() > MAX_CHARS) {
            toast(ims, send ? "Đoạn quá dài để dịch, tin chưa gửi" : "Đoạn quá dài để dịch");
            return;
        }
        final boolean both = rule.endsWith("+");
        final String lang = both ? rule.substring(0, rule.length() - 1) : rule;
        final int seq = ++sSeq;
        toast(ims, "Đang dịch sang " + langName(lang) + "…");
        Thread t = new Thread(new Runnable() {
            @Override
            public void run() {
                final String result = GBramsSuggestionBar.fetchTranslation(lang, original);
                new Handler(Looper.getMainLooper()).post(new Runnable() {
                    @Override
                    public void run() {
                        try {
                            if (seq == sSeq) apply(ims, field, original, result, lang, both, send);
                        } catch (Throwable ignore) {}
                    }
                });
            }
        }, "GBrams-VoiceTranslate");
        t.setDaemon(true);
        t.start();
    }

    private static void apply(InputMethodService ims, EditorInfo field, String original, String result,
                              String lang, boolean both, boolean send) {
        if (result.isEmpty()) {
            toast(ims, (send ? "Chưa dịch được, tin chưa gửi: " : "Chưa dịch được: ")
                    + GBramsSuggestionBar.lastTranslateFailReason());
            return;
        }
        String out = compose(original, result, both);
        if (!out.equals(original) && !swap(ims, field, original, out)) {
            toast(ims, send ? "Ô nhập đã thay đổi nên không dịch, tin chưa gửi" : "Ô nhập đã thay đổi nên không dịch");
            return;
        }
        if (send) {
            GBramsRambler.sendSoon(ims, field);
        } else if (!out.equals(original)) {
            Undo u = new Undo();
            u.field = field;
            u.original = original;
            u.translated = out;
            u.lang = lang;
            u.changedAt = BramsHook.safeUptimeMillis();
            sUndo = u;
            GBramsSuggestionBar.renderVoiceUndoBar();
        }
    }

    static String compose(String original, String result, boolean both) {
        if (result.trim().equalsIgnoreCase(original.trim())) return original;
        return both ? original + "\n" + result : result;
    }

    /** Whitespace characters after {@code tail} at the end of {@code before} (0-2), or -1 if it is not there. */
    static int trailingAfter(CharSequence before, String tail) {
        if (before == null || tail.isEmpty()) return -1;
        String b = before.toString();
        for (int ws = 0; ws <= 2; ws++) {
            int end = b.length() - ws;
            if (end < tail.length()) return -1;
            if (b.startsWith(tail, end - tail.length())) return ws;
            if (!Character.isWhitespace(b.charAt(end - 1))) return -1;
        }
        return -1;
    }

    private static boolean swap(InputMethodService ims, EditorInfo field, String from, String to) {
        if (!GBramsRambler.sameField(GBramsEnginePrefs.resolveActiveEditorInfo(ims), field)) return false;
        InputConnection ic = GBramsEnginePrefs.resolveActiveInputConnection(ims);
        if (ic == null) return false;
        CharSequence before = ic.getTextBeforeCursor(from.length() + 2, 0);
        int ws = trailingAfter(before, from);
        if (ws < 0) return false;
        CharSequence sel = ic.getSelectedText(0);
        if (sel != null && sel.length() > 0) return false;
        String gap = before.toString().substring(before.length() - ws);
        ic.beginBatchEdit();
        try {
            ic.finishComposingText();
            ic.deleteSurroundingText(from.length() + ws, 0);
            ic.commitText(to + gap, 1);
        } finally {
            ic.endBatchEdit();
        }
        return true;
    }

    // ---------------------------------------------------------------- undo bar

    static String undoLabel() {
        Undo u = sUndo;
        if (u == null) return null;
        return u.showingOriginal ? "Đang hiện bản gốc" : "Đã dịch sang " + langName(u.lang);
    }

    static String undoAction() {
        Undo u = sUndo;
        return u != null && u.showingOriginal ? "Bản dịch" : "Bản gốc";
    }

    static void toggleOriginal() {
        Undo u = sUndo;
        if (u == null) return;
        try {
            InputMethodService ims = BramsHook.resolveIms(null);
            String from = u.showingOriginal ? u.original : u.translated;
            String to = u.showingOriginal ? u.translated : u.original;
            if (ims == null || !swap(ims, u.field, from, to)) {
                clearUndo();
                return;
            }
            u.showingOriginal = !u.showingOriginal;
            u.changedAt = BramsHook.safeUptimeMillis();
            GBramsSuggestionBar.renderVoiceUndoBar();
        } catch (Throwable t) {
            clearUndo();
        }
    }

    /** Typing or moving the cursor away ends the offer; our own edit is ignored while the field settles. */
    static void onSelectionChanged() {
        Undo u = sUndo;
        if (u == null || BramsHook.safeUptimeMillis() - u.changedAt < SETTLE_MS) return;
        try {
            InputConnection ic = GBramsEnginePrefs.resolveActiveInputConnection(BramsHook.resolveIms(null));
            String cur = u.showingOriginal ? u.original : u.translated;
            if (ic != null && trailingAfter(ic.getTextBeforeCursor(cur.length() + 2, 0), cur) >= 0) return;
        } catch (Throwable ignore) {}
        clearUndo();
    }

    static void clearUndo() {
        if (sUndo == null) return;
        sUndo = null;
        GBramsSuggestionBar.hideVoiceUndoBar();
    }

    private static void toast(Context ctx, String msg) {
        try {
            Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show();
        } catch (Throwable ignore) {}
    }
}
