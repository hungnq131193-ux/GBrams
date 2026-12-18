package com.bramsgboard.mod;

import android.app.Dialog;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.SharedPreferences;
import android.graphics.Rect;
import android.inputmethodservice.InputMethodService;
import android.os.Build;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.view.Window;
import android.widget.ImageView;
import android.widget.TextView;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Locale;

/**
 * Shared device-protected preferences and Gboard view-inspection utilities for Brams Edition.
 */
public final class BramsPrefs {
    public static final String PREFS_NAME = "brams_gboard_prefs";

    /** Exact Gboard SoftKeyView primary child IDs (SoftKeyView.smali: 0x7f0b03c2 icon, 0x7f0b05f5 label, 0x7f0b06af number). */
    public static final int ID_PRIMARY_ICON = 0x7f0b03c2;
    public static final int ID_PRIMARY_LABEL = 0x7f0b05f5;
    /** Label under the emoji icon on Gboard's "😊 over ," key (the primary label is empty there). */
    public static final int ID_UNDER_ICON_LABEL = 0x7f0b05f6;
    public static final int ID_NUMBER_LABEL = 0x7f0b06af;
    public static final int ID_CANDIDATE_DIVIDER = 0x7f0b0156;

    public static final int SLOT_NONE = 0;
    public static final int SLOT_NUMBER_LABEL = 1;
    public static final int SLOT_PRIMARY_LABEL = 2;
    public static final int SLOT_FALLBACK = 3;

    static final int TAG_KIND_CACHE = 0x62720090;
    private static final int TAG_IS_SOFTKEY = 0x62720091;
    private static final int TAG_RES_ENTRY_NAME = 0x62720092;
    private static final int TAG_LOC_CACHE = 0x62720093;
    private static volatile SharedPreferences sPrefs;

    private static volatile boolean sSkdHandlesInit;
    private static Field sSoftKeyDefField;
    private static Field sSoftKeyIconsField;
    private static Field sSoftKeyIconLocsField;
    private static Method sActionLookupMethod;
    private static Object sPressActionEnum;
    private static Field sActionEntriesField;
    private static Field sKeyDataCodeField;
    private static Field sKeyDataPayloadField;

    private BramsPrefs() {}

    public static SharedPreferences get(Context context) {
        if (sPrefs != null) {
            return sPrefs;
        }
        if (context == null) {
            return null;
        }
        Context app = context.getApplicationContext();
        if (app == null) {
            app = context;
        }
        Context storageCtx = app;
        if (Build.VERSION.SDK_INT >= 24) {
            try {
                Context dp = app.createDeviceProtectedStorageContext();
                if (dp != null) {
                    storageCtx = dp;
                }
            } catch (Throwable ignore) {}
        }
        try {
            SharedPreferences sp = storageCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
            sPrefs = sp;
            return sp;
        } catch (Throwable ignore) {
            return null;
        }
    }

    public static boolean isSystemDark(Context context) {
        return BramsThemes.isSystemDarkLive(context);
    }

    public static InputMethodService findIms(Context context) {
        Context cur = context;
        int guard = 0;
        while (cur != null && guard++ < 16) {
            if (cur instanceof InputMethodService) {
                return (InputMethodService) cur;
            }
            if (cur instanceof ContextWrapper) {
                Context next = ((ContextWrapper) cur).getBaseContext();
                if (next == cur) {
                    break;
                }
                cur = next;
            } else {
                break;
            }
        }
        return null;
    }

    public static Window findImeWindow(View view) {
        if (view == null) {
            return null;
        }
        try {
            InputMethodService ims = findIms(view.getContext());
            if (ims != null) {
                Dialog dlg = ims.getWindow();
                if (dlg != null) {
                    return dlg.getWindow();
                }
            }
        } catch (Throwable ignore) {}
        return null;
    }

    public static boolean isSoftKeyView(View v) {
        if (v == null) {
            return false;
        }
        Object tag = v.getTag(TAG_IS_SOFTKEY);
        if (tag instanceof Boolean) {
            return ((Boolean) tag).booleanValue();
        }
        Class<?> cls = v.getClass();
        String n = cls.getName();
        boolean direct = isDirectSoftKeyClassName(n);
        boolean res = direct;
        if (!direct) {
            // Gboard subclasses (SplittableSoftKeyView = split/foldable space bar, EnterSoftKeyView,
            // ShadowedSoftKeyView) must be treated as keys too, otherwise no engine restyles them.
            Class<?> sup = cls.getSuperclass();
            for (int d = 0; sup != null && d < 6; d++, sup = sup.getSuperclass()) {
                if (isDirectSoftKeyClassName(sup.getName())) {
                    res = !isSplitGapSpacerPure(n, v.isEnabled(), v.getId());
                    break;
                }
            }
        }
        v.setTag(TAG_IS_SOFTKEY, Boolean.valueOf(res));
        return res;
    }

    /** Gboard's empty split-gap filler (SplittableSoftKeyView @id 0x7f0b28fd, android:enabled="false"). */
    public static final int ID_SPLIT_GAP_SPACER = 0x7f0b28fd;

    public static boolean isDirectSoftKeyClassName(String n) {
        return n != null && (n.endsWith(".SoftKeyView") || n.endsWith("$SoftKeyView"));
    }

    /** Pure: a SoftKeyView subclass instance that only fills the split-keyboard gap (never a real key). */
    public static boolean isSplitGapSpacerPure(String className, boolean enabled, int id) {
        if (id == ID_SPLIT_GAP_SPACER) return true;
        return !enabled && className != null && className.endsWith("SplittableSoftKeyView");
    }

    public static String resourceEntryNameLower(View v) {
        if (v == null) {
            return "";
        }
        int id = v.getId();
        if (id == View.NO_ID || id == 0) {
            return "";
        }
        Object cached = v.getTag(TAG_RES_ENTRY_NAME);
        if (cached instanceof String) {
            return (String) cached;
        }
        try {
            String n = v.getResources().getResourceEntryName(id);
            String res = n != null ? n.toLowerCase(Locale.ROOT) : "";
            v.setTag(TAG_RES_ENTRY_NAME, res);
            return res;
        } catch (Throwable ignore) {
            v.setTag(TAG_RES_ENTRY_NAME, "");
            return "";
        }
    }

    private static int resolveLocationFlags(View v) {
        if (v == null) return 0;
        ViewParent curParent = v.getParent();
        Object cached = v.getTag(TAG_LOC_CACHE);
        if (cached instanceof Object[]) {
            Object[] pair = (Object[]) cached;
            if (pair.length == 2 && pair[0] == curParent && pair[1] instanceof Integer) {
                return ((Integer) pair[1]).intValue();
            }
        }
        boolean header = computeInHeaderSlow(v);
        boolean cand = computeIsCandidateSlow(v);
        boolean popup = computeInPopupOrFloatingSlow(v);
        int flags = (header ? 1 : 0) | (cand ? 2 : 0) | (popup ? 4 : 0);
        if (curParent != null) {
            v.setTag(TAG_LOC_CACHE, new Object[]{curParent, Integer.valueOf(flags)});
        }
        return flags;
    }

    public static boolean inHeader(View v) {
        return (resolveLocationFlags(v) & 1) != 0;
    }

    private static boolean computeInHeaderSlow(View v) {
        ViewParent p = v != null ? v.getParent() : null;
        int guard = 0;
        while (p instanceof View && guard++ < 20) {
            View pv = (View) p;
            String idName = resourceEntryNameLower(pv);
            if ("keyboard_header_view_holder".equals(idName) || idName.contains("header")) {
                return true;
            }
            String cls = pv.getClass().getName();
            if (cls.contains(".header.") || cls.endsWith("HeaderViewImpl")) {
                return true;
            }
            if (cls.endsWith(".InputView")) {
                return false;
            }
            p = pv.getParent();
        }
        return false;
    }

    public static boolean isCandidate(View v) {
        return (resolveLocationFlags(v) & 2) != 0;
    }

    private static boolean computeIsCandidateSlow(View v) {
        ViewParent p = v != null ? v.getParent() : null;
        int guard = 0;
        while (p instanceof View && guard++ < 20) {
            String cls = p.getClass().getName();
            if (cls.contains("ReadingText")) {
                return false;
            }
            if (cls.contains("CandidatesHolder") || cls.contains("Candidate")) {
                return true;
            }
            if (cls.endsWith(".InputView")) {
                return false;
            }
            p = ((View) p).getParent();
        }
        return false;
    }

    public static boolean inPopupOrFloating(View v) {
        return (resolveLocationFlags(v) & 4) != 0;
    }

    private static boolean computeInPopupOrFloatingSlow(View v) {
        ViewParent p = v != null ? v.getParent() : null;
        boolean insideInputView = false;
        int guard = 0;
        while (p instanceof View && guard++ < 24) {
            String cls = p.getClass().getName();
            if (cls.contains("Popup") || cls.contains("Floating") || cls.contains("AccessPointDrag")) {
                return true;
            }
            if (cls.endsWith(".InputView")) {
                insideInputView = true;
                break;
            }
            p = ((View) p).getParent();
        }
        return !insideInputView;
    }

    private static void ensureSoftKeyHandles(ClassLoader cl) {
        if (sSkdHandlesInit || cl == null) return;
        synchronized (BramsPrefs.class) {
            if (sSkdHandlesInit) return;
            try {
                Class<?> skvCls = Class.forName("com.google.android.libraries.inputmethod.widgets.SoftKeyView", false, cl);
                Class<?> skdCls = Class.forName("com.google.android.libraries.inputmethod.metadata.SoftKeyDef", false, cl);
                Class<?> actCls = Class.forName("com.google.android.libraries.inputmethod.metadata.ActionDef", false, cl);
                Class<?> qaeCls = Class.forName("qae", false, cl);
                Class<?> qbcCls = Class.forName("qbc", false, cl);

                Field skdF = skvCls.getDeclaredField("e");
                Field iconsF = skdCls.getDeclaredField("k");
                Field iconLocsF = skdCls.getDeclaredField("l");
                Method lookupM = skdCls.getDeclaredMethod("g", qaeCls);
                Field entriesF = actCls.getDeclaredField("f");
                Field codeF = qbcCls.getDeclaredField("c");
                Field payloadF = qbcCls.getDeclaredField("e");
                skdF.setAccessible(true);
                iconsF.setAccessible(true);
                iconLocsF.setAccessible(true);
                lookupM.setAccessible(true);
                entriesF.setAccessible(true);
                codeF.setAccessible(true);
                payloadF.setAccessible(true);

                @SuppressWarnings({"unchecked", "rawtypes"})
                Object pressEnum = Enum.valueOf((Class<Enum>) qaeCls.asSubclass(Enum.class), "PRESS");

                sSoftKeyDefField = skdF;
                sSoftKeyIconsField = iconsF;
                sSoftKeyIconLocsField = iconLocsF;
                sActionLookupMethod = lookupM;
                sPressActionEnum = pressEnum;
                sActionEntriesField = entriesF;
                sKeyDataCodeField = codeF;
                sKeyDataPayloadField = payloadF;
            } catch (Throwable ignore) {
            } finally {
                sSkdHandlesInit = true;
            }
        }
    }

    /** Returns Gboard's bound SoftKeyDef object on a SoftKeyView via 0-reflection static bridge (with fallback). */
    public static Object extractSoftKeyDef(View v) {
        if (v == null || !isSoftKeyView(v)) return null;
        Object fast = GBramsEnginePrefs.extractSoftKeyDefFast(v);
        if (fast != null) return fast;
        try {
            ensureSoftKeyHandles(v.getClass().getClassLoader());
            Field f = sSoftKeyDefField;
            return f != null ? f.get(v) : null;
        } catch (Throwable ignore) {
            return null;
        }
    }

    private static Object extractFirstPressKeyData(Object skd) {
        if (skd == null || sActionLookupMethod == null || sPressActionEnum == null || sActionEntriesField == null) {
            return null;
        }
        try {
            Object actDef = sActionLookupMethod.invoke(skd, sPressActionEnum);
            if (actDef == null) return null;
            Object entries = sActionEntriesField.get(actDef);
            if (entries instanceof List) {
                List<?> list = (List<?>) entries;
                return list.isEmpty() ? null : list.get(0);
            }
            if (entries instanceof Object[]) {
                Object[] arr = (Object[]) entries;
                return arr.length == 0 ? null : arr[0];
            }
        } catch (Throwable ignore) {}
        return null;
    }

    public static int selectPrimaryIconFromArrays(List<?> icons, int[] locs, int primaryIconLocId) {
        if (icons == null || icons.isEmpty()) return 0;
        if (locs != null) {
            int lim = Math.min(locs.length, icons.size());
            for (int i = 0; i < lim; i++) {
                if (locs[i] == primaryIconLocId) {
                    Object item = icons.get(i);
                    return (item instanceof Integer) ? ((Integer) item).intValue() : 0;
                }
            }
            return 0;
        }
        Object first = icons.get(0);
        return (first instanceof Integer) ? ((Integer) first).intValue() : 0;
    }

    public static boolean hasVisiblePrimaryIcon(View v) {
        if (v == null) return false;
        View pIcon = v.findViewById(ID_PRIMARY_ICON);
        return (pIcon instanceof ImageView)
                && pIcon.getVisibility() == View.VISIBLE
                && ((ImageView) pIcon).getDrawable() != null;
    }

    public static boolean isPunctuationMainKey(String primaryText, boolean hasPrimaryIcon) {
        if (hasPrimaryIcon || primaryText == null) return false;
        String t = primaryText.trim();
        return ",".equals(t)
                || ".".equals(t)
                || "\u060C".equals(t)
                || "\u3001".equals(t)
                || "\u3002".equals(t)
                || "\u30fb".equals(t)
                || "\u30fc".equals(t);
    }

    /** Pure: true when tapping the key types a punctuation mark (so an icon on it only shows the long-press action). */
    public static boolean isPunctuationPress(int pressKeycode, String pressPayload) {
        if (pressPayload != null && !pressPayload.trim().isEmpty()) {
            return isPunctuationMainKey(pressPayload, false);
        }
        return pressKeycode == 55 || pressKeycode == 56; // KEYCODE_COMMA / KEYCODE_PERIOD
    }

    /**
     * Gboard draws the comma key as a small emoji icon on top with "," below it, and puts the "," in
     * {@link #ID_UNDER_ICON_LABEL} rather than in the primary label. Returns that label, or null on every other key
     * (a real emoji key keeps its icon only, because its tap does not type punctuation).
     */
    private static TextView findLabelUnderIcon(View v) {
        View lbl = v.findViewById(ID_UNDER_ICON_LABEL);
        if (!(lbl instanceof TextView) || lbl.getVisibility() != View.VISIBLE) return null;
        CharSequence cs = ((TextView) lbl).getText();
        if (!hasNonBlankText(cs) || !isPunctuationMainKey(cs.toString(), false)) return null;
        Object skd = extractSoftKeyDef(v);
        if (skd == null || !isPunctuationPress(
                GBramsEnginePrefs.extractFirstPressKeycodeFast(skd),
                GBramsEnginePrefs.extractFirstPressPayloadFast(skd))) {
            return null;
        }
        return (TextView) lbl;
    }

    /** The primary icon of a "small icon on top, punctuation below" key, or null when the key is not one. */
    public static ImageView findIconOverPunctuation(View v, TextView mainTv) {
        if (v == null || mainTv == null || !hasVisiblePrimaryIcon(v)) return null;
        CharSequence cs = mainTv.getText();
        if (cs == null || !isPunctuationMainKey(cs.toString(), false)) return null;
        Object skd = extractSoftKeyDef(v);
        if (skd == null || !isPunctuationPress(
                GBramsEnginePrefs.extractFirstPressKeycodeFast(skd),
                GBramsEnginePrefs.extractFirstPressPayloadFast(skd))) {
            return null;
        }
        return (ImageView) v.findViewById(ID_PRIMARY_ICON);
    }

    private static int extractPrimaryIconResId(Object skd) {
        if (skd == null || sSoftKeyIconsField == null) return 0;
        try {
            Object iconsObj = sSoftKeyIconsField.get(skd);
            if (!(iconsObj instanceof List)) return 0;
            int[] locs = null;
            if (sSoftKeyIconLocsField != null) {
                Object locsObj = sSoftKeyIconLocsField.get(skd);
                if (locsObj instanceof int[]) {
                    locs = (int[]) locsObj;
                }
            }
            return selectPrimaryIconFromArrays((List<?>) iconsObj, locs, ID_PRIMARY_ICON);
        } catch (Throwable ignore) {
            return 0;
        }
    }

    /**
     * Deterministically resolves "emoji" or "language" role from Gboard SoftKeyDef PRESS metadata,
     * icon resource IDs (0x7f080572 / 0x7f0804a1 / 0x7f0805b8), OPEN_EXTENSION (-10058),
     * POLICY_TRANSPARENCY (-10108), view ID, and localized contentDescription.
     */
    public static String resolveSpecialKeyRoleWithIcon(
            int pressKeycode,
            String pressPayload,
            int iconResId,
            String idName,
            String cd,
            String primaryText,
            boolean hasVisibleIcon) {
        String pay = pressPayload != null ? pressPayload.toLowerCase(Locale.ROOT) : "";
        String id = idName != null ? idName : "";
        String desc = cd != null ? cd : "";
        String txt = primaryText != null ? primaryText.trim() : "";

        if (pressKeycode == 317) {
            return "emoji";
        }
        if (pressKeycode == -10011 || pressKeycode == -10197 || "globe".equals(pay)) {
            return "language";
        }
        if (pressKeycode < 0 && !pay.isEmpty() && !pay.contains("translate")) {
            if (pay.contains("iemojiorgifextension")
                    || pay.contains("smiley")
                    || pay.contains("emoji")
                    || pay.contains("emoticon")) {
                return "emoji";
            }
            if (pay.contains("language") || pay.contains("globe")) {
                return "language";
            }
        }
        // Strict punctuation/character guard: a key whose primary PRESS types ',' / '.' or a standard keycode
        // is NEVER an Emoji or Globe key, even if it carries a secondary corner smiley icon (0x7f0b03c3)!
        if ((pressKeycode > 0 && pressKeycode != 317)
                || ",".equals(pay)
                || ".".equals(pay)
                || "\u060C".equals(pay)
                || "\u3001".equals(pay)
                || "\u3002".equals(pay)
                || "\u30fb".equals(pay)
                || "\u30fc".equals(pay)
                || isPunctuationMainKey(txt, hasVisibleIcon)) {
            return null;
        }
        if (iconResId == 0x7f080572 || iconResId == 0x7f0804a1) {
            return "emoji";
        }
        if (iconResId == 0x7f0805b8) {
            return "language";
        }

        boolean iconLike = txt.isEmpty() || hasVisibleIcon;
        if (iconLike) {
            if (id.contains("emoji") || id.contains("smiley") || id.contains("emoticon")
                    || desc.contains("emoji") || desc.contains("smiley") || desc.contains("emoticon")
                    || desc.contains("biểu tượng cảm xúc") || desc.contains("bàn phím biểu tượng")
                    || desc.contains("mặt cười")) {
                return "emoji";
            }
            if (id.contains("language") || id.contains("globe")
                    || desc.contains("ngôn ngữ") || desc.contains("next language")) {
                return "language";
            }
        }
        return null;
    }

    public static String resolveSpecialKeyRole(
            int pressKeycode,
            String pressPayload,
            String idName,
            String cd,
            String primaryText,
            boolean hasVisibleIcon) {
        return resolveSpecialKeyRoleWithIcon(
                pressKeycode, pressPayload, 0, idName, cd, primaryText, hasVisibleIcon);
    }

    public static String detectSpecialKeyRole(
            View skv, String idName, String cd, String primaryText, boolean hasVisibleIcon) {
        int code = 0;
        String payloadStr = null;
        int iconResId = 0;
        Object skd = extractSoftKeyDef(skv);
        if (skd != null) {
            iconResId = GBramsEnginePrefs.extractPrimaryIconResIdFast(skd, ID_PRIMARY_ICON);
            code = GBramsEnginePrefs.extractFirstPressKeycodeFast(skd);
            payloadStr = GBramsEnginePrefs.extractFirstPressPayloadFast(skd);
            if (iconResId == 0 && code == 0 && payloadStr == null) {
                iconResId = extractPrimaryIconResId(skd);
                Object qbc = extractFirstPressKeyData(skd);
                if (qbc != null) {
                    try {
                        if (sKeyDataCodeField != null) code = sKeyDataCodeField.getInt(qbc);
                        if (sKeyDataPayloadField != null) {
                            Object p = sKeyDataPayloadField.get(qbc);
                            if (p instanceof CharSequence) payloadStr = p.toString();
                        }
                    } catch (Throwable ignore) {}
                }
            }
        }
        return resolveSpecialKeyRoleWithIcon(
                code, payloadStr, iconResId, idName, cd, primaryText, hasVisibleIcon);
    }

    public static boolean hasNonBlankText(CharSequence cs) {
        if (cs == null) return false;
        for (int i = 0, n = cs.length(); i < n; i++) {
            if (!Character.isWhitespace(cs.charAt(i))) return true;
        }
        return false;
    }

    /**
     * Pure priority resolver for SoftKeyView primary text:
     * 1. @id/0x7f0b06af (ID_NUMBER_LABEL) on numeric/dialpad keys ("0".."9") always wins over T9 "ABC"/"+"/" ".
     * 2. @id/0x7f0b05f5 (ID_PRIMARY_LABEL) wins on standard QWERTY/symbol keys when non-blank.
     * 3. Icon keys (Emoji / Globe / Backspace / Enter) with blank primary labels return SLOT_NONE so secondary hints never leak.
     * 4. Otherwise falls back to largest non-blank visible TextView.
     */
    public static int selectPrimaryLabelSlot(
            CharSequence numberLabelText, CharSequence primaryLabelText, boolean hasVisiblePrimaryIcon) {
        if (hasNonBlankText(numberLabelText)) {
            return SLOT_NUMBER_LABEL;
        }
        if (hasNonBlankText(primaryLabelText)) {
            return SLOT_PRIMARY_LABEL;
        }
        if (hasVisiblePrimaryIcon) {
            return SLOT_NONE;
        }
        return SLOT_FALLBACK;
    }

    /**
     * Finds the primary label TextView of a SoftKeyView without ever promoting a secondary hint
     * sub-label on icon keys (Emoji / Globe / Backspace / Enter) OR letting T9 sub-labels ("ABC", "+")
     * hijack numeric keypad digits ("0".."9" in @id/0x7f0b06af).
     */
    public static TextView findMainText(View v) {
        if (v instanceof TextView) {
            return (v.getVisibility() == View.VISIBLE && hasNonBlankText(((TextView) v).getText()))
                    ? (TextView) v
                    : null;
        }
        if (!(v instanceof ViewGroup)) {
            return null;
        }
        View numLbl = v.findViewById(ID_NUMBER_LABEL);
        CharSequence numCs = (numLbl instanceof TextView && numLbl.getVisibility() == View.VISIBLE)
                ? ((TextView) numLbl).getText()
                : null;

        View primaryLbl = v.findViewById(ID_PRIMARY_LABEL);
        CharSequence primCs = (primaryLbl instanceof TextView && primaryLbl.getVisibility() == View.VISIBLE)
                ? ((TextView) primaryLbl).getText()
                : null;

        View primaryIcon = v.findViewById(ID_PRIMARY_ICON);
        boolean hasIcon = primaryIcon instanceof ImageView
                && primaryIcon.getVisibility() == View.VISIBLE
                && ((ImageView) primaryIcon).getDrawable() != null;

        int slot = selectPrimaryLabelSlot(numCs, primCs, hasIcon);
        if (slot == SLOT_NUMBER_LABEL) {
            return (TextView) numLbl;
        }
        if (slot == SLOT_PRIMARY_LABEL) {
            TextView pTv = (TextView) primaryLbl;
            String trimmedPrim = primCs.toString().trim();
            if (trimmedPrim.length() > 1 || "+".equals(trimmedPrim)) {
                TextView bigFallback = findMainTextFallback((ViewGroup) v);
                if (bigFallback != null && bigFallback != pTv
                        && bigFallback.getTextSize() > pTv.getTextSize() * 1.2f) {
                    String fbTxt = bigFallback.getText().toString().trim();
                    if (fbTxt.length() == 1 && Character.isDigit(fbTxt.charAt(0))) {
                        return bigFallback;
                    }
                }
            }
            return pTv;
        }
        if (slot == SLOT_NONE) {
            return findLabelUnderIcon(v);
        }
        return findMainTextFallback((ViewGroup) v);
    }

    private static TextView findMainTextFallback(ViewGroup vg) {
        TextView best = null;
        for (int i = 0, n = vg.getChildCount(); i < n; i++) {
            View c = vg.getChildAt(i);
            if (c == null || c.getVisibility() != View.VISIBLE) {
                continue;
            }
            if (c instanceof TextView) {
                CharSequence cs = ((TextView) c).getText();
                if (hasNonBlankText(cs)) {
                    TextView tv = (TextView) c;
                    if (best == null || tv.getTextSize() > best.getTextSize()) {
                        best = tv;
                    }
                }
            } else if (c instanceof ViewGroup) {
                TextView tv = findMainTextFallback((ViewGroup) c);
                if (tv != null && (best == null || tv.getTextSize() > best.getTextSize())) {
                    best = tv;
                }
            }
        }
        return best;
    }

    /**
     * Classifies a SoftKeyView into: "space", "delete", "shift", "enter", "layout", or "key".
     */
    public static String classifyKeyKind(View v) {
        if (v == null) {
            return "key";
        }
        CharSequence cdCs = v.getContentDescription();
        Object skd = extractSoftKeyDef(v);
        Object cached = v.getTag(TAG_KIND_CACHE);
        if (cached instanceof Object[]) {
            Object[] triple = (Object[]) cached;
            if (triple.length == 3 && skd == triple[2] && charSeqRefOrTextEquals(cdCs, triple[1])) {
                return (String) triple[0];
            }
        }
        String cd = cdCs != null ? cdCs.toString().toLowerCase(Locale.ROOT) : "";
        String id = resourceEntryNameLower(v);
        boolean hasPrimaryIcon = hasVisiblePrimaryIcon(v);
        String primaryLblStr = "";
        TextView pLbl = findMainText(v);
        boolean iconOverPunctuation = findIconOverPunctuation(v, pLbl) != null;
        if (!hasPrimaryIcon && pLbl != null) {
            CharSequence lcs = pLbl.getText();
            if (lcs != null) primaryLblStr = lcs.toString().trim();
        }
        String specialRole = detectSpecialKeyRole(v, id, cd, primaryLblStr, hasPrimaryIcon);
        String kind;
        if ("emoji".equals(specialRole) || "language".equals(specialRole)) {
            kind = "layout";
        } else if (iconOverPunctuation || isPunctuationMainKey(primaryLblStr, hasPrimaryIcon)) {
            kind = "key";
        } else if (id.contains("space") || "space".equals(cd) || cd.contains("phím cách") || cd.contains("spacebar")) {
            kind = "space";
        } else if (id.contains("del") || cd.contains("delete") || cd.contains("backspace") || cd.contains("xóa")) {
            kind = "delete";
        } else if (id.contains("shift") || cd.startsWith("shift") || cd.contains("caps lock") || cd.contains("viết hoa")) {
            kind = "shift";
        } else if (id.contains("enter") || id.endsWith("ime_action")
                || "enter".equals(cd) || "search".equals(cd) || "send".equals(cd)
                || "done".equals(cd) || "next".equals(cd) || "go".equals(cd) || "previous".equals(cd)
                || cd.contains("nhập") || cd.contains("tìm kiếm") || cd.contains("gửi") || cd.contains("xong") || cd.contains("tiếp")) {
            kind = "enter";
        } else if (id.contains("switch") || id.contains("symbol") || id.contains("emoji")
                || id.contains("smiley") || id.contains("emoticon") || id.contains("language")
                || id.contains("globe") || cd.contains("symbols") || "letters".equals(cd)
                || cd.contains("emoji") || cd.contains("biểu tượng") || cd.contains("ký hiệu")
                || cd.contains("switch to") || cd.contains("next language") || cd.contains("ngôn ngữ")
                || cd.contains("numbers") || cd.contains("bàn phím số")) {
            kind = "layout";
        } else {
            kind = "key";
        }
        v.setTag(TAG_KIND_CACHE, new Object[]{kind, cdCs, skd});
        return kind;
    }

    private static boolean charSeqRefOrTextEquals(CharSequence a, Object bObj) {
        if (a == bObj) return true;
        if (!(bObj instanceof CharSequence)) return a == null || a.length() == 0;
        CharSequence b = (CharSequence) bObj;
        if (a == null) return b.length() == 0;
        int n = a.length();
        if (n != b.length()) return false;
        if (a instanceof String && b instanceof String) return a.equals(b);
        for (int i = 0; i < n; i++) {
            if (a.charAt(i) != b.charAt(i)) return false;
        }
        return true;
    }

    /**
     * Fast top-down hit-test in root (InputView) coordinates to find the touched SoftKeyView in 0ms.
     */
    /**
     * {@link #findSoftKeyAt(View, float, float)} for ACTION_MOVE: while the finger stays on {@code last} (almost every
     * move sample) only that key's parents are checked instead of searching the whole keyboard again.
     */
    public static View findSoftKeyAt(View root, float x, float y, View last) {
        return isPointOnKey(root, last, x, y) ? last : findSoftKeyAt(root, x, y);
    }

    /**
     * One-handed mode shrinks the whole key area with setScaleX/Y on its container while every key keeps its full
     * layout size, so any key position measured in the InputView has to go through that scale. A key's own scale
     * (press animation) is not a container scale and is handled where the key is drawn.
     */
    public static boolean isScaledKeyContainer(View v) {
        if (v == null) return false;
        float sx = v.getScaleX();
        float sy = v.getScaleY();
        if ((sx == 1f && sy == 1f) || sx <= 0.01f || sy <= 0.01f) return false;
        View cur = v;
        for (int d = 0; cur != null && d < 8; d++) {
            if (isSoftKeyView(cur)) return false;
            cur = cur.getParent() instanceof View ? (View) cur.getParent() : null;
        }
        return true;
    }

    public static float scaleAboutPivot(float value, float pivot, float scale) {
        return pivot + (value - pivot) * scale;
    }

    /** Total container scale between {@code child} and {@code stopAtAncestor}: 1 unless e.g. one-handed mode is on. */
    public static void computeContainerScale(View child, View stopAtAncestor, float[] outScaleXY) {
        outScaleXY[0] = 1f;
        outScaleXY[1] = 1f;
        View cur = child;
        for (int d = 0; cur != null && cur != stopAtAncestor && d < 24; d++) {
            if (isScaledKeyContainer(cur)) {
                outScaleXY[0] *= cur.getScaleX();
                outScaleXY[1] *= cur.getScaleY();
            }
            cur = cur.getParent() instanceof View ? (View) cur.getParent() : null;
        }
    }

    private static boolean isPointOnKey(View root, View key, float x, float y) {
        if (key == null || root == null || key == root) return false;
        float left = 0f;
        float top = 0f;
        float w = key.getWidth();
        float h = key.getHeight();
        View cur = key;
        while (cur != root) {
            if (cur.getVisibility() != View.VISIBLE || cur.getAlpha() <= 0.01f) return false;
            if (isScaledKeyContainer(cur)) {
                left = scaleAboutPivot(left, cur.getPivotX(), cur.getScaleX());
                top = scaleAboutPivot(top, cur.getPivotY(), cur.getScaleY());
                w *= cur.getScaleX();
                h *= cur.getScaleY();
            }
            left += cur.getLeft() + cur.getTranslationX();
            top += cur.getTop() + cur.getTranslationY();
            Object parent = cur.getParent();
            if (!(parent instanceof View)) return false;
            cur = (View) parent;
            left -= cur.getScrollX();
            top -= cur.getScrollY();
        }
        return x > left && y > top && x < left + w && y < top + h;
    }

    public static View findSoftKeyAt(View root, float x, float y) {
        if (!(root instanceof ViewGroup)) {
            return isSoftKeyView(root) ? root : null;
        }
        ViewGroup vg = (ViewGroup) root;
        View activeBody = (vg.getId() == BramsThemes.ID_BODY_HOLDER && vg.getChildCount() > 1)
                ? BramsThemes.resolveActiveBodyKeyboardView(vg)
                : null;
        for (int i = vg.getChildCount() - 1; i >= 0; i--) {
            View child = vg.getChildAt(i);
            if (child == null || child.getVisibility() != View.VISIBLE || child.getAlpha() <= 0.01f) {
                continue;
            }
            if (activeBody != null && !BramsThemes.shouldCollectFromBodyChildObj(child, activeBody)) {
                continue;
            }
            float cx = x + vg.getScrollX() - child.getLeft() - child.getTranslationX();
            float cy = y + vg.getScrollY() - child.getTop() - child.getTranslationY();
            if (isScaledKeyContainer(child)) {
                cx = scaleAboutPivot(cx, child.getPivotX(), 1f / child.getScaleX());
                cy = scaleAboutPivot(cy, child.getPivotY(), 1f / child.getScaleY());
            }
            if (cx < 0f || cy < 0f || cx > child.getWidth() || cy > child.getHeight()) {
                continue;
            }
            if (isSoftKeyView(child)) {
                return child;
            }
            if (child instanceof ViewGroup) {
                View hit = findSoftKeyAt(child, cx, cy);
                if (hit != null) {
                    return hit;
                }
            }
        }
        return null;
    }

    /**
     * Transforms [left, top, right, bottom] from child-local coordinates into parent-local coordinates,
     * applying child translation, parent scroll offset, and parent viewport clipping (when clipChildren == true).
     */
    public static boolean intersectChildBoundsWithParent(
            float[] visLRTB,
            int childLeft,
            int childTop,
            float transX,
            float transY,
            int scrollX,
            int scrollY,
            int parentW,
            int parentH,
            boolean clipChildren) {
        if (visLRTB == null || visLRTB.length < 4) return false;
        float dx = childLeft + transX - scrollX;
        float dy = childTop + transY - scrollY;
        visLRTB[0] += dx;
        visLRTB[1] += dy;
        visLRTB[2] += dx;
        visLRTB[3] += dy;
        if (clipChildren && parentW > 0 && parentH > 0) {
            if (visLRTB[0] < 0f) visLRTB[0] = 0f;
            if (visLRTB[1] < 0f) visLRTB[1] = 0f;
            if (visLRTB[2] > parentW) visLRTB[2] = parentW;
            if (visLRTB[3] > parentH) visLRTB[3] = parentH;
        }
        return (visLRTB[2] - visLRTB[0]) > 2f && (visLRTB[3] - visLRTB[1]) > 2f;
    }

    public static void scaleBoxAboutPivot(float[] box, float pivotX, float pivotY, float scaleX, float scaleY) {
        box[0] = scaleAboutPivot(box[0], pivotX, scaleX);
        box[1] = scaleAboutPivot(box[1], pivotY, scaleY);
        box[2] = scaleAboutPivot(box[2], pivotX, scaleX);
        box[3] = scaleAboutPivot(box[3], pivotY, scaleY);
    }

    /**
     * Rejects keys clipped down to a tiny sliver (< 45% of their own width/height), such as out-of-viewport
     * operator keys ('(' & ')') in Gboard's scrollable numpad ReadingTextCandidateHolderView.
     */
    public static boolean hasSufficientVisibleKeyArea(float[] visLRTB, int childW, int childH) {
        if (visLRTB == null || visLRTB.length < 4 || childW <= 0 || childH <= 0) return false;
        float minW = Math.max(4f, childW * 0.45f);
        float minH = Math.max(4f, childH * 0.45f);
        return (visLRTB[2] - visLRTB[0]) >= minW && (visLRTB[3] - visLRTB[1]) >= minH;
    }

    /**
     * Walks up from child to stopAtAncestor, clipping child bounds against every intermediate ViewGroup
     * viewport (accounting for scrollX/scrollY, translationX/Y, and getClipChildren()).
     */
    public static boolean computeClippedRectInAncestor(View child, View stopAtAncestor, Rect outRect) {
        if (child == null) return false;
        int cw = child.getWidth();
        int ch = child.getHeight();
        if (cw <= 0 || ch <= 0) return false;
        float[] box = new float[]{0f, 0f, cw, ch};
        float fullW = cw;
        float fullH = ch;
        View cur = child;
        int guard = 0;
        while (cur != stopAtAncestor && guard++ < 24) {
            ViewParent vp = cur.getParent();
            if (!(vp instanceof ViewGroup)) {
                break;
            }
            ViewGroup vg = (ViewGroup) vp;
            boolean clip = (Build.VERSION.SDK_INT < 18) || vg.getClipChildren();
            if (isScaledKeyContainer(cur)) {
                scaleBoxAboutPivot(box, cur.getPivotX(), cur.getPivotY(), cur.getScaleX(), cur.getScaleY());
                fullW *= cur.getScaleX();
                fullH *= cur.getScaleY();
            }
            if (!intersectChildBoundsWithParent(
                    box,
                    cur.getLeft(),
                    cur.getTop(),
                    cur.getTranslationX(),
                    cur.getTranslationY(),
                    vg.getScrollX(),
                    vg.getScrollY(),
                    vg.getWidth(),
                    vg.getHeight(),
                    clip)) {
                return false;
            }
            cur = vg;
        }
        if (!hasSufficientVisibleKeyArea(box, Math.round(fullW), Math.round(fullH))) {
            return false;
        }
        if (outRect != null) {
            outRect.set(
                    Math.round(box[0]),
                    Math.round(box[1]),
                    Math.round(box[2]),
                    Math.round(box[3]));
        }
        return true;
    }

    public static boolean isVisibleWithinAncestors(View child, View stopAtAncestor) {
        return computeClippedRectInAncestor(child, stopAtAncestor, null);
    }

    /**
     * Exact matcher for Gboard suggestion-strip vertical dividers:
     * - style_0x7f150754 / layout_0x7f0e0025 tag ".divider.vertical.for-candidate-key"
     * - style_0x7f1504a0 tag ".divider.vertical.for-candidate-side-panel"
     * - @id/id_0x7f0b0156 ONLY when inside a candidate view/holder (avoids AppCompat abc_ menu collisions).
     */
    public static boolean isSuggestionDividerMeta(int viewId, Object tagObj, boolean insideCandidate) {
        if (tagObj instanceof CharSequence) {
            String tagStr = tagObj.toString();
            if (tagStr.contains(".divider.vertical.for-candidate")) {
                return true;
            }
        }
        return insideCandidate && viewId == ID_CANDIDATE_DIVIDER;
    }

    public static boolean isSuggestionDividerView(View v, boolean insideCandidate) {
        if (v == null) return false;
        return isSuggestionDividerMeta(v.getId(), v.getTag(), insideCandidate || isCandidate(v));
    }

    public static float resolveSuggestionDividerAlpha(boolean hideDividers) {
        return hideDividers ? 0f : 1f;
    }

    public static int resolveSuggestionDividerImageAlpha(boolean hideDividers) {
        return hideDividers ? 0 : 255;
    }

    public static void applySuggestionDividerVisibility(View v, boolean hideDividers) {
        if (v == null) return;
        float targetAlpha = resolveSuggestionDividerAlpha(hideDividers);
        if (v.getAlpha() != targetAlpha) {
            v.setAlpha(targetAlpha);
        }
        if (v instanceof ImageView) {
            ImageView iv = (ImageView) v;
            int imgAlpha = resolveSuggestionDividerImageAlpha(hideDividers);
            if (iv.getImageAlpha() != imgAlpha) {
                iv.setImageAlpha(imgAlpha);
            }
        }
    }

    public static void syncSuggestionDividersInTree(View root, boolean hideDividers, boolean insideCandidate, int depth) {
        if (root == null || depth > 14) return;
        boolean candHere = insideCandidate || isCandidate(root);
        if (isSuggestionDividerMeta(root.getId(), root.getTag(), candHere)) {
            applySuggestionDividerVisibility(root, hideDividers);
            return;
        }
        if (root instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) root;
            for (int i = 0, n = vg.getChildCount(); i < n; i++) {
                syncSuggestionDividersInTree(vg.getChildAt(i), hideDividers, candHere, depth + 1);
            }
        }
    }

    public static boolean hasPrivateUseIconGlyph(CharSequence cs) {
        if (cs == null || cs.length() == 0) return false;
        int cp = Character.codePointAt(cs, 0);
        return (cp >= 0xE000 && cp <= 0xF8FF) || cp >= 0xF0000;
    }

    public static void applyTypefaceIfChanged(TextView tv, android.graphics.Typeface tf) {
        if (tv == null || tf == null) return;
        if (hasPrivateUseIconGlyph(tv.getText())) return;
        if (tv.getTypeface() != tf) {
            tv.setTypeface(tf);
        }
    }

    public static void applyKeyboardTypefaceInTree(View root, boolean useSystemFont, int depth) {
        if (root == null || depth > 14) return;
        if (root instanceof TextView) {
            TextView tv = (TextView) root;
            android.graphics.Typeface cur = tv.getTypeface();
            int weight = (cur != null && cur.isBold()) ? 600 : 500;
            android.graphics.Typeface target = BramsResContext.resolveKeyboardTypeface(
                    tv.getContext(), useSystemFont, weight);
            applyTypefaceIfChanged(tv, target);
            return;
        }
        if (root instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) root;
            for (int i = 0, n = vg.getChildCount(); i < n; i++) {
                applyKeyboardTypefaceInTree(vg.getChildAt(i), useSystemFont, depth + 1);
            }
        }
    }
}
