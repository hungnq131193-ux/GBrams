package com.bramsgboard.mod;

import android.content.Context;
import android.content.SharedPreferences;
import android.inputmethodservice.InputMethodService;
import android.os.Handler;
import android.os.Looper;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.widget.Toast;

import org.json.JSONObject;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * AI Rambler options: network retry, early-stop guard, app context, selection editing, writing style,
 * personal words, shortcut expansion after dictation and "say it to send it".
 * Called from bytecode hooks, so every entry point must swallow its own failures and fall back to stock.
 */
public final class GBramsRambler {
    private GBramsRambler() {}

    public static final String KEY_RETRY = "rambler_retry";
    public static final String KEY_KEEP_EARLY = "rambler_keep_early";
    public static final String KEY_APP_CONTEXT = "rambler_app_context";
    public static final String KEY_EDIT_SELECTION = "rambler_edit_selection";
    public static final String KEY_STYLE = "rambler_style";
    public static final String KEY_APP_STYLES = "rambler_app_styles";
    public static final String KEY_USE_DICT = "rambler_use_dict";
    public static final String KEY_WORDS = "rambler_words";
    public static final String KEY_SHORTCUTS = "rambler_shortcuts";
    public static final String KEY_VOICE_SEND = "rambler_voice_send";

    static final int MAX_STYLE_CHARS = 500;
    static final int MAX_WORDS = 100;
    static final int MAX_WORDS_CHARS = 1500;
    private static final long SEND_DELAY_MS = 300L;

    private static final int F_RETRY = 1;
    private static final int F_EARLY = 2;
    private static final int F_APP = 4;
    private static final int F_SELECTION = 8;
    private static final int F_INSTRUCTION = 16;

    private static final HashMap<String, Integer> FLAGS = new HashMap<String, Integer>();
    static {
        FLAGS.put("agentic_dictation_enable_auto_parallel_retry", F_RETRY);
        FLAGS.put("agentic_dictation_ignore_start_of_speech", F_EARLY);
        FLAGS.put("agentic_dictation_enable_app_info_context", F_APP);
        FLAGS.put("jetson_enable_cursor_awareness", F_SELECTION);
        FLAGS.put("jetson_send_only_selected_text_if_present", F_SELECTION);
        FLAGS.put("agentic_dictation_enable_custom_instruction", F_INSTRUCTION);
    }

    /** Spoken commands, longest first so the whole phrase is removed. */
    private static final String[] SEND_PHRASES = {
            "gửi tin nhắn đi", "gửi tin nhắn", "gửi tin đi", "gửi tin", "gửi đi", "gửi luôn",
            "send the message", "send message", "send it"
    };

    /** -1 until preferences are readable; read on every flag lookup, so it stays one volatile int. */
    private static volatile int sMask = -1;
    private static volatile String sPackage = "";
    private static volatile boolean sPrivateField;
    private static volatile boolean sSendPending;
    private static volatile Context sCtx;
    /** New speech waiting to be translated once it is in the field, or null. */
    private static volatile String sTranslateChunk;

    // ---------------------------------------------------------------- settings

    public static boolean isOn(Context ctx, String key) {
        SharedPreferences sp = BramsPrefs.get(ctx);
        return sp != null ? sp.getBoolean(key, defaultOf(key)) : defaultOf(key);
    }

    /** Opt-in: app context tells Google which app is open, voice send can misfire, translation rewrites text. */
    static boolean defaultOf(String key) {
        return !KEY_APP_CONTEXT.equals(key) && !KEY_VOICE_SEND.equals(key)
                && !GBramsRamblerTranslate.KEY_ON.equals(key) && !GBramsRamblerTranslate.KEY_BILINGUAL.equals(key);
    }

    public static void setOn(Context ctx, String key, boolean on) {
        SharedPreferences sp = BramsPrefs.get(ctx);
        if (sp == null) return;
        sp.edit().putBoolean(key, on).apply();
        reload(ctx);
    }

    public static String getText(Context ctx, String key) {
        SharedPreferences sp = BramsPrefs.get(ctx);
        String v = sp != null ? sp.getString(key, "") : "";
        return v != null ? v : "";
    }

    public static void setText(Context ctx, String key, String value) {
        SharedPreferences sp = BramsPrefs.get(ctx);
        if (sp == null) return;
        sp.edit().putString(key, value != null ? value.trim() : "").apply();
        reload(ctx);
    }

    /** Package name to style text. */
    public static LinkedHashMap<String, String> getAppStyles(Context ctx) {
        return readMap(ctx, KEY_APP_STYLES);
    }

    static LinkedHashMap<String, String> readMap(Context ctx, String key) {
        LinkedHashMap<String, String> out = new LinkedHashMap<String, String>();
        String raw = getText(ctx, key);
        if (raw.isEmpty()) return out;
        try {
            JSONObject o = new JSONObject(raw);
            Iterator<String> it = o.keys();
            while (it.hasNext()) {
                String k = it.next();
                String v = o.optString(k, "").trim();
                if (!v.isEmpty()) out.put(k, v);
            }
        } catch (Throwable ignore) {}
        return out;
    }

    /** Empty value removes the app. */
    static void putInMap(Context ctx, String key, String pkg, String value) {
        LinkedHashMap<String, String> m = readMap(ctx, key);
        if (value == null || value.trim().isEmpty()) m.remove(pkg); else m.put(pkg, value.trim());
        setText(ctx, key, m.isEmpty() ? "" : new JSONObject(m).toString());
    }

    static void reload(Context ctx) {
        SharedPreferences sp = BramsPrefs.get(ctx);
        if (sp == null) return;
        int m = 0;
        if (isOn(ctx, KEY_RETRY)) m |= F_RETRY;
        if (isOn(ctx, KEY_KEEP_EARLY)) m |= F_EARLY;
        if (isOn(ctx, KEY_APP_CONTEXT)) m |= F_APP;
        if (isOn(ctx, KEY_EDIT_SELECTION)) m |= F_SELECTION;
        if (!getText(ctx, KEY_STYLE).isEmpty() || !getText(ctx, KEY_APP_STYLES).isEmpty()
                || (isOn(ctx, KEY_USE_DICT) && !collectWords(ctx).isEmpty())) {
            m |= F_INSTRUCTION;
        }
        sMask = m;
        GBramsRamblerWave.configure(sp);
    }

    // ---------------------------------------------------------------- hooks

    /** Flag reader hook. Only ever turns a flag on; a switch that is off leaves Gboard's own value. */
    public static Object overrideFlag(String name, Object value) {
        Integer bit = name != null ? FLAGS.get(name) : null;
        if (bit == null || !(value instanceof Boolean)) return value;
        try {
            if (sMask < 0) reload(null);
        } catch (Throwable ignore) {}
        return applyMask(bit, sMask, value);
    }

    static Object applyMask(int bit, int mask, Object value) {
        return mask > 0 && (mask & bit) != 0 ? Boolean.TRUE : value;
    }

    /** A dictation session is being prepared for this field. */
    public static void onSession(Context ctx, EditorInfo info) {
        try {
            if (ctx != null) sCtx = ctx.getApplicationContext() != null ? ctx.getApplicationContext() : ctx;
            sSendPending = false;
            sTranslateChunk = null;
            GBramsRamblerTranslate.clearUndo();
            sPackage = info != null && info.packageName != null ? info.packageName : "";
            sPrivateField = info != null && isPrivateField(info.inputType, info.imeOptions);
            reload(sCtx);
        } catch (Throwable ignore) {}
    }

    static boolean isPrivateField(int inputType, int imeOptions) {
        if ((imeOptions & 0x01000000) != 0) return true; // IME_FLAG_NO_PERSONALIZED_LEARNING
        int cls = inputType & 0x0000000f;
        int var = inputType & 0x00000ff0;
        return (cls == 1 && (var == 0x80 || var == 0x90 || var == 0xe0)) || (cls == 2 && var == 0x10);
    }

    /** Adds style and personal words to the instruction Gboard sends with the audio. */
    public static String customInstruction(String stock) {
        try {
            String style = getAppStyles(sCtx).get(sPackage);
            if (style == null) style = getText(sCtx, KEY_STYLE);
            Set<String> words = !sPrivateField && isOn(sCtx, KEY_USE_DICT)
                    ? collectWords(sCtx) : new LinkedHashSet<String>();
            return buildInstruction(stock, style, words);
        } catch (Throwable t) {
            return stock;
        }
    }

    static String buildInstruction(String stock, String style, Set<String> words) {
        StringBuilder sb = new StringBuilder(stock != null ? stock.trim() : "");
        String st = style != null ? style.trim() : "";
        if (!st.isEmpty()) {
            if (sb.length() > 0) sb.append('\n');
            sb.append("Writing style: ").append(st.length() > MAX_STYLE_CHARS ? st.substring(0, MAX_STYLE_CHARS) : st);
        }
        if (words != null && !words.isEmpty()) {
            StringBuilder list = new StringBuilder();
            int n = 0;
            for (String w : words) {
                if (n >= MAX_WORDS || list.length() + w.length() + 2 > MAX_WORDS_CHARS) break;
                if (n++ > 0) list.append(", ");
                list.append(w);
            }
            if (n > 0) {
                if (sb.length() > 0) sb.append('\n');
                sb.append("When these words are spoken, spell them exactly like this; never add them otherwise: ")
                        .append(list);
            }
        }
        return sb.toString();
    }

    private static Set<String> collectWords(Context ctx) {
        LinkedHashSet<String> out = new LinkedHashSet<String>();
        parseWords(getText(ctx, KEY_WORDS), out);
        if (GBramsToolsUi.isTextShortcutsEnabled(ctx)) {
            List<GBramsToolsUi.ShortcutEntry> entries = GBramsToolsUi.loadTextShortcutsEntries(ctx);
            for (int i = 0; entries != null && i < entries.size(); i++) {
                String ph = entries.get(i).phrase;
                if (isNameLike(ph)) out.add(ph.trim());
            }
        }
        return out;
    }

    static void parseWords(String raw, Set<String> out) {
        if (raw == null) return;
        for (String w : raw.split("[,;\\n]")) {
            String t = w.trim();
            if (!t.isEmpty() && t.length() <= 60) out.add(t);
        }
    }

    /**
     * Shortcut phrases often hold account numbers, phone numbers or addresses. Only short, digit-free phrases
     * containing a capital letter leave the phone.
     */
    static boolean isNameLike(String phrase) {
        if (phrase == null) return false;
        String t = phrase.trim();
        if (t.isEmpty() || t.length() > 40 || t.split("\\s+").length > 5) return false;
        boolean upper = false;
        for (int i = 0; i < t.length(); i++) {
            char c = t.charAt(i);
            if (Character.isDigit(c) || c == '@' || c == '/' || c == '\n') return false;
            if (Character.isUpperCase(c)) upper = true;
        }
        return upper;
    }

    /**
     * Final text, just before it is written to the field.
     * @param before text left of the cursor, {@code selected} and {@code after} likewise
     * @param insertOnly true when {@code text} is only the new speech, false when it is the whole merged text
     */
    public static String postProcess(
            String text, CharSequence before, CharSequence selected, CharSequence after, boolean insertOnly) {
        sSendPending = false;
        sTranslateChunk = null;
        if (text == null || text.isEmpty()) return text;
        String out = text;
        String left = before != null ? before.toString() : "";
        String right = after != null ? after.toString() : "";
        String picked = selected != null ? selected.toString() : "";
        try {
            if (isOn(sCtx, KEY_VOICE_SEND)) {
                String cut = stripSendCommand(out);
                if (cut != null && (insertOnly || (right.trim().isEmpty() && stripSendCommand(left) == null))) {
                    InputMethodService ims = BramsHook.resolveIms(sCtx);
                    EditorInfo ei = GBramsEnginePrefs.resolveActiveEditorInfo(ims);
                    if (ei != null && canSend(ei.imeOptions)) {
                        out = cut;
                        sSendPending = true;
                    } else if (ims != null) {
                        Toast.makeText(ims, "Ô nhập này không hỗ trợ gửi bằng giọng nói", Toast.LENGTH_SHORT).show();
                    }
                }
            }
            if (isOn(sCtx, KEY_SHORTCUTS)) {
                out = expandShortcuts(out, insertOnly ? null : left + " " + picked + " " + right, new Lookup() {
                    @Override
                    public String find(String token) {
                        return GBramsSmartEngine.lookupTextShortcutFallback(sCtx, token);
                    }
                });
            }
            if (!sPrivateField && GBramsRamblerTranslate.ruleFor(sCtx, sPackage) != null) {
                // Speaking over a selection edits that text, so it stays in its own language.
                sTranslateChunk = picked.isEmpty() ? newSpeech(out, left, right, insertOnly) : "";
            }
        } catch (Throwable ignore) {}
        // The hook compares references: a new object means Gboard's own cursor position no longer fits.
        return out.equals(text) ? text : out;
    }

    /** The part of the merged text that was just spoken, or "" when existing text was edited instead. */
    static String newSpeech(String merged, String left, String right, boolean insertOnly) {
        int a = 0;
        int b = merged.length();
        if (!insertOnly) {
            String l = trimEnd(left);
            String r = right.trim();
            String body = trimEnd(merged);
            if (!merged.startsWith(l) || !body.endsWith(r) || l.length() + r.length() > body.length()) return "";
            a = l.length();
            b = body.length() - r.length();
        }
        while (a < b && (Character.isWhitespace(merged.charAt(a)) || (!insertOnly && ".,;:!?".indexOf(merged.charAt(a)) >= 0))) a++;
        return trimEnd(merged.substring(a, b));
    }

    static String trimEnd(String s) {
        int n = s.length();
        while (n > 0 && Character.isWhitespace(s.charAt(n - 1))) n--;
        return s.substring(0, n);
    }

    interface Lookup {
        String find(String token);
    }

    /** Expands whole tokens only. Tokens that were already in the field are left as the user wrote them. */
    static String expandShortcuts(String text, CharSequence existing, Lookup lookup) {
        Set<String> skip = new HashSet<String>();
        if (existing != null) {
            for (String t : existing.toString().split("\\s+")) skip.add(core(t));
        }
        StringBuilder sb = new StringBuilder(text.length() + 32);
        int i = 0;
        int n = text.length();
        while (i < n) {
            int s = i;
            while (i < n && Character.isWhitespace(text.charAt(i))) i++;
            sb.append(text, s, i);
            s = i;
            while (i < n && !Character.isWhitespace(text.charAt(i))) i++;
            if (s == i) continue;
            String token = text.substring(s, i);
            String c = core(token);
            String phrase = c.isEmpty() || skip.contains(c) ? null : lookup.find(c);
            if (phrase == null) {
                sb.append(token);
            } else {
                int at = token.indexOf(c);
                sb.append(token, 0, at).append(phrase).append(token, at + c.length(), token.length());
            }
        }
        return sb.toString();
    }

    /** Token without the punctuation dictation puts around it. */
    private static String core(String token) {
        int a = 0;
        int b = token.length();
        while (a < b && "\"'([{“‘".indexOf(token.charAt(a)) >= 0) a++;
        while (b > a && ".,;:!?…\"')]}”’".indexOf(token.charAt(b - 1)) >= 0) b--;
        return token.substring(a, b);
    }

    /**
     * Text without a trailing send command, or null when there is none. The command must stand alone after
     * punctuation or a line break: "hàng đã gửi đi" is a normal sentence.
     */
    static String stripSendCommand(String text) {
        if (text == null) return null;
        int end = text.length();
        while (end > 0 && (Character.isWhitespace(text.charAt(end - 1)) || ".!…".indexOf(text.charAt(end - 1)) >= 0)) end--;
        String low = text.substring(0, end).toLowerCase(Locale.ROOT);
        if (low.length() != end) return null;
        for (String p : SEND_PHRASES) {
            if (!low.endsWith(p)) continue;
            int at = end - p.length();
            int k = at;
            while (k > 0 && (text.charAt(k - 1) == ' ' || text.charAt(k - 1) == '\u00a0')) k--;
            if (k > 0 && ".,;:!?…\n".indexOf(text.charAt(k - 1)) < 0) return null;
            String head = text.substring(0, k);
            int h = head.length();
            while (h > 0 && (Character.isWhitespace(head.charAt(h - 1)) || ",;:".indexOf(head.charAt(h - 1)) >= 0)) h--;
            return head.substring(0, h);
        }
        return null;
    }

    static boolean canSend(int imeOptions) {
        return (imeOptions & EditorInfo.IME_MASK_ACTION) == EditorInfo.IME_ACTION_SEND;
    }

    /** The text is in the field: translate it and / or press the field's own Send action. */
    public static void afterCommit() {
        final boolean send = sSendPending;
        final String chunk = sTranslateChunk;
        sSendPending = false;
        sTranslateChunk = null;
        if (!send && chunk == null) return;
        try {
            InputMethodService ims = BramsHook.resolveIms(sCtx);
            EditorInfo field = GBramsEnginePrefs.resolveActiveEditorInfo(ims);
            if (field == null) return;
            if (chunk != null && !(send && chunk.isEmpty())) {
                GBramsRamblerTranslate.start(ims, field, chunk, GBramsRamblerTranslate.ruleFor(sCtx, sPackage), send);
            } else {
                sendSoon(ims, field);
            }
        } catch (Throwable ignore) {}
    }

    static void sendSoon(final InputMethodService ims, final EditorInfo field) {
        new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
            @Override
            public void run() {
                try {
                    if (!sameField(GBramsEnginePrefs.resolveActiveEditorInfo(ims), field)) return;
                    InputConnection ic = GBramsEnginePrefs.resolveActiveInputConnection(ims);
                    if (ic != null) ic.performEditorAction(EditorInfo.IME_ACTION_SEND);
                } catch (Throwable ignore) {}
            }
        }, SEND_DELAY_MS);
    }

    /** A keyboard reload hands out a new EditorInfo for the same field, so compare what identifies the field. */
    static boolean sameField(EditorInfo a, EditorInfo b) {
        return a != null && b != null && a.fieldId == b.fieldId && a.inputType == b.inputType
                && (a.packageName == null ? b.packageName == null : a.packageName.equals(b.packageName));
    }
}
