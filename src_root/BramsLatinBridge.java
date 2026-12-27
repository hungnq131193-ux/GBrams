import android.inputmethodservice.InputMethodService;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import com.bramsgboard.mod.BramsHaptics;
import com.bramsgboard.mod.BramsHook;
import com.bramsgboard.mod.BramsPrefs;
import com.bramsgboard.mod.BramsSound;
import com.bramsgboard.mod.BramsThemes;
import com.bramsgboard.mod.GBramsEnginePrefs;
import com.bramsgboard.mod.GBramsSmartEngine;
import com.google.android.apps.inputmethod.libs.latin5.LatinIme;
import com.google.android.libraries.inputmethod.metadata.ImeDef;
import com.google.android.libraries.inputmethod.metadata.KeyboardGroupDef;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Default-package static bridge connecting Gboard's LatinIme (in classes.dex) directly to
 * GBramsSmartEngine's native VietIme + Smart Auto-Correction + Habit Learner with zero reflection.
 */
public final class BramsLatinBridge {
    private static volatile WeakReference<LatinIme> sActiveImeRef;
    private static volatile boolean sCandidateTrailingSpacePending;
    private static volatile boolean sPeriodAutoSpacePending;
    private static volatile long sLastSpaceCommitUptimeMs;
    private static volatile int sLastActiveLang = GBramsSmartEngine.LANG_VI;

    private static final int KEYCODE_GLOBE_NEXT_LANG = -10011;
    private static final int KEYCODE_GLOBE_NEXT_LANG_ALL = -10197;

    private static final class SmartCandTag {
        final GBramsSmartEngine.CandidateItem item;

        SmartCandTag(GBramsSmartEngine.CandidateItem item) {
            this.item = item;
        }
    }

    private static final Runnable COMPOSING_FINISHER = new Runnable() {
        @Override
        public void run() {
            finishComposingAndHideCandidates();
        }
    };
    private static final Runnable CURSOR_COMPOSING_COMMITTER = new Runnable() {
        @Override
        public void run() {
            commitComposingKeepSuggestions();
        }
    };

    private BramsLatinBridge() {}

    public static boolean isWordSuggestionsHidden(LatinIme ime) {
        try {
            return ime != null && GBramsEnginePrefs.isHideWordSuggestions(ime.C);
        } catch (Throwable ignore) {
            return false;
        }
    }

    /**
     * Resolves active GBramsSmartEngine language across ALL Vietnamese & Latin keyboard subtypes:
     *   - LANG_VI (0) for Vietnamese (Telex / Simple Telex / VNI)
     *   - LANG_EN (1) for English / Latin QWERTY
     *   - -1 when in password/number/email/noDecoding fields or non-Latin scripts
     */
    public static int resolveSmartLang(LatinIme ime) {
        if (ime == null || ime.f) return -1;
        ImeDef def = ime.F;
        if (def == null) return -1;
        KeyboardGroupDef kg = def.h;
        if (kg == null || kg.c == null) return -1;

        EditorInfo ei = ime.H;
        int inputType = ei != null ? ei.inputType : 0x01;
        String privOpts = ei != null ? ei.privateImeOptions : null;
        return GBramsSmartEngine.resolveEffectiveLang(ime.C, def.e, kg.c, inputType, privOpts);
    }

    public static boolean isTelexActive(LatinIme ime) {
        return resolveSmartLang(ime) == GBramsSmartEngine.LANG_VI;
    }

    private static boolean isAnyComposing() {
        return GBramsSmartEngine.isComposing();
    }

    private static String currentComposed() {
        return GBramsSmartEngine.getCurrentComposedText();
    }

    private static String currentRaw() {
        return GBramsSmartEngine.getCurrentRawText();
    }

    private static void resetAllComposing() {
        GBramsSmartEngine.resetComposingState();
    }

    private static boolean canLearn(LatinIme ime) {
        if (ime == null || ime.f) return false;
        return GBramsSmartEngine.canLearnForEditor(ime.I /* incognito */, ime.H);
    }

    private static boolean isUriEditor(EditorInfo ei) {
        if (ei == null) return false;
        int it = ei.inputType;
        return (it & InputType_CLASS_MASK) == InputType_CLASS_TEXT
                && (it & InputType_VARIATION_MASK) == 0x0010 /* TYPE_TEXT_VARIATION_URI */;
    }

    private static boolean isIdentityOnlyEditor(LatinIme ime) {
        if (ime == null || ime.f || ime.H == null) return false;
        if (BramsThemes.isPasswordEditorInfo(ime.H) || !canLearn(ime)) return false;
        int it = ime.H.inputType;
        int cls = it & InputType_CLASS_MASK;
        int var = it & InputType_VARIATION_MASK;
        if (cls == 0x00000003 /* TYPE_CLASS_PHONE */) {
            return true;
        }
        return cls == InputType_CLASS_TEXT
                && (var == 0x0020 /* TYPE_TEXT_VARIATION_EMAIL_ADDRESS */
                        || var == 0x00d0 /* TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS */);
    }

    /**
     * Called directly from LatinIme.y(EditorInfo, ypu) to block stock Gboard Delight5 auto-correction
     * whenever GBramsSmartEngine owns VI/EN typing OR whenever GBrams Auto-Correct is set to MODE_OFF
     * (even on transliteration ImeDefs where 0x7f0b02ee previously bypassed pref_key_auto_correction!).
     */
    public static boolean isNativeAutoCorrectionBlocked(LatinIme ime) {
        try {
            if (ime == null) return false;
            int lang = resolveSmartLang(ime);
            int mode = GBramsSmartEngine.getAutoCorrectMode(ime.C);
            return GBramsSmartEngine.isNativeAutoCorrectionBlockedPure(lang, mode);
        } catch (Throwable ignore) {
            return false;
        }
    }

    public static void onActivate(LatinIme ime) {
        onActivate(ime, ime != null ? ime.H : null);
    }

    public static void onActivate(LatinIme ime, EditorInfo ei) {
        resetAllComposing();
        sCandidateTrailingSpacePending = false;
        sPeriodAutoSpacePending = false;
        sLastSpaceCommitUptimeMs = 0L;
        try {
            sActiveImeRef = ime != null ? new WeakReference<LatinIme>(ime) : null;
            BramsHook.setComposingFinisher(COMPOSING_FINISHER);
            BramsHook.setComposingCommitOnlyFinisher(CURSOR_COMPOSING_COMMITTER);
            if (ime != null && ime.C != null) {
                GBramsSmartEngine.syncOnEditorActivate(ime.C);
                GBramsSmartEngine.ensureInitializedAsync(ime.C);
            }
            int lang = resolveSmartLang(ime);
            if (lang >= 0) {
                sLastActiveLang = lang;
            }
            if (ime != null && ime.E != null && isWordSuggestionsHidden(ime)) {
                ime.E.a(Collections.emptyList(), null, false);
                ime.E.w(false);
            }
            EditorInfo effEi = ei != null ? ei : (ime != null ? ime.H : null);
            BramsThemes.noteEditorPackage(ime != null ? ime.C : null, effEi != null ? effEi.packageName : null);
            BramsThemes.setPasswordField(BramsThemes.isPasswordEditorInfo(effEi));
            BramsThemes.onKeyboardActivated();
            BramsSound.onKeyboardActivate(ime != null ? ime.C : null);
        } catch (Throwable ignore) {}
    }

    public static void onDeactivate(LatinIme ime) {
        boolean learnable = canLearn(ime);
        resetAllComposing();
        sCandidateTrailingSpacePending = false;
        sPeriodAutoSpacePending = false;
        sLastSpaceCommitUptimeMs = 0L;
        try {
            GBramsSmartEngine.onImeDeactivate(ime != null ? ime.C : null, sLastActiveLang, learnable);
            LatinIme cur = sActiveImeRef != null ? sActiveImeRef.get() : null;
            if (cur == null || cur == ime) {
                sActiveImeRef = null;
            }
            BramsThemes.setPasswordField(false);
            BramsThemes.onKeyboardDeactivated();
            BramsSound.onKeyboardDeactivate();
        } catch (Throwable ignore) {}
    }

    public static void finishComposingAndHideCandidates() {
        LatinIme ime = sActiveImeRef != null ? sActiveImeRef.get() : null;
        if (ime == null) return;
        try {
            if (isAnyComposing()) {
                commitLiteralComposing(ime);
            }
            ime.b(null);
            if (ime.E != null) {
                ime.E.j();
                ime.E.w(false);
            }
        } catch (Throwable ignore) {}
    }

    public static void commitComposingKeepSuggestions() {
        LatinIme ime = sActiveImeRef != null ? sActiveImeRef.get() : null;
        if (ime == null) return;
        try {
            boolean hide = isWordSuggestionsHidden(ime);
            if (isAnyComposing()) {
                resetAllComposing();
                if (ime.E != null) {
                    begin(ime);
                    ime.E.j();
                    if (hide) {
                        ime.E.w(false);
                    }
                    end(ime);
                }
            } else if (hide && ime.E != null) {
                ime.E.a(Collections.emptyList(), null, false);
                ime.E.w(false);
            }
        } catch (Throwable ignore) {}
    }

    public static void onFinishComposing(LatinIme ime) {
        if (isAnyComposing()) {
            resetAllComposing();
            if (ime != null && ime.E != null) {
                try {
                    ime.E.j();
                    ime.E.w(false);
                } catch (Throwable ignore) {}
            }
        }
    }

    public static void onSelectionChanged(LatinIme ime, pdl reason) {
        if (reason != null && (reason.i == pdk.b || reason.i == pdk.g
                || (reason.i == pdk.c && isAnyComposing()))) {
            return;
        }
        GBramsSmartEngine.clearPendingRevert();
        sPeriodAutoSpacePending = false;
        sLastSpaceCommitUptimeMs = 0L;
        if (isAnyComposing()) {
            resetAllComposing();
            if (ime != null && ime.E != null) {
                try {
                    ime.E.w(false);
                } catch (Throwable ignore) {}
            }
        }
        try {
            if (ime != null && ime.E != null) {
                pdx gc = ime.E.gc(48, 24, 0);
                boolean editorCleared = (gc == null || gc.b == null || gc.b.length() == 0 || gc.c == 0);
                if (editorCleared || (reason != null && reason.i != pdk.c)) {
                    GBramsSmartEngine.onEditorContextReset(ime.C, sLastActiveLang, canLearn(ime));
                }
                if (isTelexActive(ime) && gc != null && gc.b != null) {
                    GBramsSmartEngine.armRecomposeOnSelection(gc.b, gc.c, gc.d);
                } else {
                    GBramsSmartEngine.clearPendingRecompose();
                }
            } else {
                GBramsSmartEngine.clearPendingRecompose();
            }
        } catch (Throwable ignore) {
            GBramsSmartEngine.clearPendingRecompose();
        }
    }

    public static boolean onRequestCandidates(LatinIme ime, int count) {
        try {
            if (ime != null && ime.E != null && isWordSuggestionsHidden(ime)) {
                ime.E.a(Collections.emptyList(), null, false);
                ime.E.w(false);
                return true;
            }
            if (ime == null || ime.E == null) {
                return false;
            }
            int lang = resolveSmartLang(ime);
            boolean identityOnly = false;
            if (lang < 0) {
                if (!isIdentityOnlyEditor(ime)) {
                    return false;
                }
                identityOnly = true;
            } else {
                sLastActiveLang = lang;
            }
            View lastIv = BramsHook.getLastInputView();
            if (lastIv != null && lang >= 0) {
                GBramsSmartEngine.updateProximityFromInputView(lastIv, lang);
            }

            String composed = identityOnly ? "" : currentComposed();
            String raw = identityOnly ? "" : currentRaw();
            String committedBefore = extractCommittedBefore(ime, composed);
            List<GBramsSmartEngine.CandidateItem> items = identityOnly
                    ? GBramsSmartEngine.queryIdentityOnlyCandidates(committedBefore, count > 0 ? count : 6)
                    : GBramsSmartEngine.queryCandidates(
                            lang, composed, raw, committedBefore, count > 0 ? count : 6);

            if (items.isEmpty()) {
                ime.E.a(Collections.emptyList(), null, false);
                if (composed.isEmpty()) {
                    ime.E.w(false);
                }
                return true;
            }

            int acMode = GBramsSmartEngine.getAutoCorrectMode(ime.C);
            ArrayList<owu> list = new ArrayList<owu>(items.size());
            owu defaultCand = null;
            for (int i = 0; i < items.size(); i++) {
                GBramsSmartEngine.CandidateItem it = items.get(i);
                boolean isShortcutExpandHighlight = (i == 0
                        && it.isPrimaryHighlight
                        && GBramsSmartEngine.isTextShortcutsAutoExpandActive(ime.C));
                boolean allowHighlight = it.isPrimaryHighlight
                        && GBramsSmartEngine.shouldHighlightDefaultCandidatePure(
                                acMode, isShortcutExpandHighlight, it.replaceBeforeChars, it.commitText, composed);
                owr r = new owr();
                r.a = it.displayText;
                r.e = owt.a;
                r.g = allowHighlight;
                r.n = new SmartCandTag(it);
                owu built = r.a();
                list.add(built);
                if (allowHighlight && defaultCand == null && acMode != GBramsSmartEngine.MODE_OFF) {
                    defaultCand = built;
                }
            }
            ime.E.a(list, defaultCand, false);
            return true;
        } catch (Throwable ignore) {
            return false;
        }
    }

    public static boolean onSelectCandidate(LatinIme ime, owu cand, boolean commit) {
        try {
            if (cand == null || !(cand.n instanceof SmartCandTag)) {
                if (commit && cand != null && cand.a != null && ime != null) {
                    int fbLang = resolveSmartLang(ime);
                    if (fbLang < 0) fbLang = sLastActiveLang;
                    GBramsSmartEngine.feedCommittedTextForLearning(
                            fbLang >= 0 ? fbLang : GBramsSmartEngine.LANG_VI,
                            cand.a.toString() + " ",
                            canLearn(ime));
                }
                return false;
            }
            if (!commit || ime == null || ime.E == null) {
                return true;
            }
            GBramsSmartEngine.CandidateItem item = ((SmartCandTag) cand.n).item;
            int lang = resolveSmartLang(ime);
            if (lang < 0) lang = sLastActiveLang;

            resetAllComposing();
            boolean appendSpace = shouldAppendTrailingSpace(ime.H);

            begin(ime);
            applySingleShotCommit(ime, item.replaceBeforeChars,
                    appendSpace ? (item.commitText + " ") : item.commitText);
            sCandidateTrailingSpacePending = appendSpace;

            GBramsSmartEngine.onCandidatePickedForLearning(
                    lang, item, appendSpace ? " " : "", canLearn(ime));

            boolean hide = isWordSuggestionsHidden(ime);
            ime.E.w(!hide && appendSpace);
            ime.C(false, gae.a, 4);
            if (ime.y != null) {
                ime.y.h();
            }
            end(ime);
            return true;
        } catch (Throwable ignore) {
            return false;
        }
    }

    private static String extractCommittedBefore(LatinIme ime, String activeComposing) {
        try {
            pdx gc = ime.E.gc(96, 0, 0);
            if (gc == null || gc.b == null || gc.c <= 0) {
                return "";
            }
            GBramsSmartEngine.PrevContext ctx = GBramsSmartEngine.extractPrevContext(gc.b, gc.c, activeComposing);
            return ctx.committedBefore;
        } catch (Throwable ignore) {
            return "";
        }
    }

    private static boolean shouldAppendTrailingSpace(EditorInfo ei) {
        if (ei == null) return true;
        int it = ei.inputType;
        if ((it & InputType_CLASS_MASK) != InputType_CLASS_TEXT) return false;
        int var = it & InputType_VARIATION_MASK;
        return var != 0x10 /* URI */ && var != 0x20 /* EMAIL */ && var != 0xd0 /* WEB_EMAIL */;
    }

    private static final int InputType_CLASS_MASK = 0x0000000f;
    private static final int InputType_CLASS_TEXT = 0x00000001;
    private static final int InputType_VARIATION_MASK = 0x00000ff0;

    /**
     * Passive observer on GoogleInputMethodService root event dispatch (phr.aw):
     * NEVER intercepts or modifies Gboard's native Voice / AccessPoints / Toolbar pipeline,
     * only dismisses our floating InputView suggestion capsule when native Voice or Toolbar panels open.
     */
    public static void onRootImeEventObserved(Object evObj) {
        try {
            if (!(evObj instanceof ohe)) return;
            ohe ev = (ohe) evObj;
            if (ev.b == null || ev.b.length == 0 || ev.b[0] == null) return;
            int code = ev.b[0].c;
            if (code <= -10000) {
                com.bramsgboard.mod.GBramsSuggestionBar.onNativeToolbarOrVoiceCodeObserved(code);
            }
        } catch (Throwable ignore) {}
    }

    public static boolean onPreEvent(LatinIme ime, ohe ev) {
        try {
            closeOpenBatch();
            if (ime == null || ev == null || ev.b == null || ev.b.length == 0 || ime.E == null) {
                return false;
            }
            qbc kd = ev.b[0];
            if (kd == null) return false;
            int code = kd.c;
            if (code <= -10000) {
                com.bramsgboard.mod.GBramsSuggestionBar.onNativeToolbarOrVoiceCodeObserved(code);
            }
            boolean isGlideEv = (ev.t != null && ev.t.length > 0) || code == -10028 || code == -10029;
            if (!isGlideEv) {
                if (code == KeyEvent.KEYCODE_SPACE
                        || (kd.e instanceof CharSequence && " ".equals(kd.e.toString()))) {
                    BramsHook.noteSpaceKeyEvent();
                } else if (code == KeyEvent.KEYCODE_DEL
                        || code >= 0
                        || code == -10043
                        || code == -10027
                        || code == -10009
                        || code == -10012
                        || code == -10013) {
                    BramsHook.noteTapKeyCommitted();
                }
            }

            int lang = resolveSmartLang(ime);
            // Skip wasted native Delight5 asyncPreemptiveDecode (-20003) when GBramsSmartEngine owns typing!
            if (code == -20003) {
                return lang >= 0;
            }

            if (!isAnyComposing()) {
                return false;
            }
            if (lang < 0) {
                resetAllComposing();
                return false;
            }

            if ((code <= -10050 && code >= -10054)
                    || (code <= -10061 && code >= -10063)
                    || (code <= -10133 && code >= -10141)
                    || code == -101116
                    || code == -10042
                    || code == -10217
                    || code == -700005
                    || (kd.e instanceof String && ((String) kd.e).length() > 1)) {
                commitLiteralComposing(ime);
            }
        } catch (Throwable ignore) {}
        return false;
    }

    public static boolean onKeyEvent(LatinIme ime, ohe ev) {
        try {
            if (ime == null || ev == null || ev.b == null || ev.b.length == 0 || ime.E == null) {
                return false;
            }
            if (sCandidateTrailingSpacePending) {
                sCandidateTrailingSpacePending = false;
                if (isCommaKeyEvent(ev) || isPeriodKeyEvent(ev)) {
                    stripTrailingCandidateSpaceBeforeComma(ime);
                }
            }
            if (sPeriodAutoSpacePending) {
                sPeriodAutoSpacePending = false;
                if (isPeriodKeyEvent(ev)) {
                    stripAutoSpaceBeforeSecondPeriod(ime);
                }
            }

            qbc kd = ev.b[0];
            if (kd == null) return false;
            int code = kd.c;
            if (code <= -10000) {
                com.bramsgboard.mod.GBramsSuggestionBar.onNativeToolbarOrVoiceCodeObserved(code);
            }
            boolean isGlideEv = (ev.t != null && ev.t.length > 0) || code == -10028 || code == -10029;
            if (!isGlideEv) {
                if (code == KeyEvent.KEYCODE_SPACE
                        || (kd.e instanceof CharSequence && " ".equals(kd.e.toString()))) {
                    BramsHook.noteSpaceKeyEvent();
                } else if (code == KeyEvent.KEYCODE_DEL
                        || code >= 0
                        || code == -10043
                        || code == -10027
                        || code == -10009
                        || code == -10012
                        || code == -10013) {
                    BramsHook.noteTapKeyCommitted();
                }
            }

            // Globe key: honor 1-language lock, or step cleanly across all enabled languages
            if ((code == KEYCODE_GLOBE_NEXT_LANG || code == KEYCODE_GLOBE_NEXT_LANG_ALL)
                    && ime.C != null) {
                commitLiteralComposing(ime);
                if (GBramsSmartEngine.isSingleLanguageLocked(ime.C)) {
                    return true;
                }
                GBramsSmartEngine.ensureGboardLanguagesSynced(ime.C);
                if (GBramsEnginePrefs.stepGboardLanguage(ime.C, true)) {
                    BramsHaptics.playLanguageSwipePulse(ime.C);
                    BramsThemes.onAppearancePrefsChanged();
                    return true;
                }
                GBramsSmartEngine.stepActiveEnabledLanguage(ime.C, true);
                sLastActiveLang = GBramsSmartEngine.getActiveTypingLang(ime.C);
                BramsHaptics.playLanguageSwipePulse(ime.C);
                BramsThemes.onAppearancePrefsChanged();
                return true;
            }

            int lang = resolveSmartLang(ime);
            if (lang < 0) {
                if (isAnyComposing()) {
                    resetAllComposing();
                }
                if (isIdentityOnlyEditor(ime) && (ev.u == null || ev.u.getAction() != KeyEvent.ACTION_UP)) {
                    int effLearnLang = sLastActiveLang >= 0 ? sLastActiveLang : GBramsSmartEngine.LANG_VI;
                    if (code == KeyEvent.KEYCODE_DEL) {
                        pdx idGc = ime.E.gc(64, 0, 0);
                        if (idGc != null && idGc.b != null && idGc.c > 0) {
                            GBramsSmartEngine.onCommittedBackspace(
                                    effLearnLang,
                                    idGc.b.subSequence(0, Math.min(idGc.c, idGc.b.length())),
                                    true);
                        }
                    } else if (code == KeyEvent.KEYCODE_SPACE) {
                        GBramsSmartEngine.feedCommittedTextForLearning(effLearnLang, " ", true);
                    } else if (code == KeyEvent.KEYCODE_ENTER || code == KeyEvent.KEYCODE_NUMPAD_ENTER) {
                        GBramsSmartEngine.feedCommittedTextForLearning(effLearnLang, "\n", true);
                    } else if (code == KeyEvent.KEYCODE_TAB) {
                        GBramsSmartEngine.feedCommittedTextForLearning(effLearnLang, " ", true);
                    } else {
                        char idCh = extractSingleChar(kd, code, ev.u);
                        if (idCh != 0) {
                            GBramsSmartEngine.feedCommittedTextForLearning(effLearnLang, String.valueOf(idCh), true);
                        }
                    }
                }
                return false;
            }
            sLastActiveLang = lang;

            // Ignore hardware keyboard ACTION_UP; commit active composing before Ctrl/Alt/Meta shortcuts
            if (ev.u != null) {
                if (ev.u.getAction() == KeyEvent.ACTION_UP) {
                    return false;
                }
                if (ev.u.isCtrlPressed() || ev.u.isAltPressed() || ev.u.isMetaPressed()) {
                    commitLiteralComposing(ime);
                    return false;
                }
            }

            // Glide typing gesture: commit active word first, then hand off gesture path
            if ((ev.t != null && ev.t.length > 0) || code == -10028 || code == -10029) {
                BramsThemes.wakeLiveCanvas();
                commitLiteralComposing(ime);
                return false;
            }

            // Backspace (KEYCODE_DEL = 67)
            if (code == KeyEvent.KEYCODE_DEL) {
                BramsThemes.wakeLiveCanvas();
                sLastSpaceCommitUptimeMs = 0L;
                if (isAnyComposing()) {
                    String after = GBramsSmartEngine.processComposingBackspace();
                    begin(ime);
                    ime.E.t(after, 1);
                    if (after.length() == 0) {
                        ime.E.w(false);
                        ime.C(false, gae.a, 4);
                        if (ime.y != null) {
                            ime.y.h();
                        }
                    } else {
                        ime.E.w(!isWordSuggestionsHidden(ime));
                    }
                    end(ime);
                    return true;
                }

                GBramsSmartEngine.clearPendingRecompose();
                // Instant 1-Backspace Auto-Correction Revert + Personal Habit Boost!
                pdx gc = ime.E.gc(64, 24, 0);
                if (gc != null && gc.b != null && gc.c == gc.d && gc.c > 0) {
                    CharSequence before = gc.b.subSequence(0, Math.min(gc.c, gc.b.length()));
                    GBramsSmartEngine.RevertAction rev = GBramsSmartEngine.tryRevertOnBackspace(before, canLearn(ime));
                    if (rev != null && rev.separatorOnly) {
                        // Two-step Backspace, step 1: remove only the space/punctuation after the corrected word.
                        int del = Math.min(rev.deleteBeforeChars, before.length());
                        begin(ime);
                        ime.E.j();
                        ime.E.g(del, 0);
                        if (lang == GBramsSmartEngine.LANG_VI) {
                            String keep = before.subSequence(0, before.length() - del).toString();
                            GBramsSmartEngine.armRecomposeOnSelection(keep, keep.length(), keep.length());
                        }
                        ime.E.w(false);
                        end(ime);
                        return true;
                    }
                    if (rev != null) {
                        begin(ime);
                        ime.E.j();
                        ime.E.g(rev.deleteBeforeChars, 0);
                        ime.E.d(rev.restoreText, 1);
                        if (lang == GBramsSmartEngine.LANG_VI && rev.restoreText != null
                                && rev.restoreText.indexOf(' ') < 0) {
                            GBramsSmartEngine.armRecomposeOnSelection(
                                    rev.restoreText, rev.restoreText.length(), rev.restoreText.length());
                        }
                        ime.E.w(false);
                        ime.C(false, gae.a, 4);
                        if (ime.y != null) {
                            ime.y.h();
                        }
                        end(ime);
                        return true;
                    }
                    // Notify SmartEngine that 1 committed character was deleted so N-gram buffer stays clean
                    // and user backspace+retype self-corrections are learned accurately!
                    GBramsSmartEngine.onCommittedBackspace(lang, before, canLearn(ime));
                    // Gate 1: synchronously arm syllable before deleted char at 0ms!
                    if (lang == GBramsSmartEngine.LANG_VI) {
                        GBramsSmartEngine.armRecomposeAfterBackspace(gc.b, gc.c, gc.d);
                    }
                }
                GBramsSmartEngine.clearPendingRevert();
                return false;
            }

            // Character / text / keycode events
            if (code >= 0 || code == -10043 || code == -10027 || code == -10009 || code == -10012 || code == -10013) {
                BramsThemes.wakeLiveCanvas();
                char ch = extractSingleChar(kd, code, ev.u);

                boolean replacedSelection = ch != 0 && !isAnyComposing()
                        && GBramsSmartEngine.isComposingCharForLang(ime.C, lang, ch)
                        && replaceSelectionBeforeComposing(ime);

                // Gate 2: live surrounding fallback before composing check (covers VNI digits & WebViews).
                // Not after replacing a selection: the new word must not glue onto the text before it.
                if (lang == GBramsSmartEngine.LANG_VI
                        && !replacedSelection
                        && !isAnyComposing()
                        && !GBramsSmartEngine.hasPendingRecompose()
                        && ch != 0
                        && ch != ' ') {
                    pdx liveGc = ime.E.gc(48, 24, 0);
                    if (liveGc != null && liveGc.b != null) {
                        GBramsSmartEngine.armRecomposeOnSelection(liveGc.b, liveGc.c, liveGc.d);
                    }
                }

                if (GBramsSmartEngine.isComposingCharForLang(ime.C, lang, ch)) {
                    sLastSpaceCommitUptimeMs = 0L;
                    View lastIv = BramsHook.getLastInputView();
                    if (lastIv != null) {
                        GBramsSmartEngine.updateProximityFromInputView(lastIv, lang);
                    }
                    int[] touchXY = new int[2];
                    BramsHook.resolveTouchForChar(ch, touchXY);
                    String before = extractCommittedBefore(ime, currentComposed());
                    GBramsSmartEngine.KeyProcessResult res = GBramsSmartEngine.processComposingKey(
                            lang, ch, touchXY[0], touchXY[1], before);
                    if (res.splitWordWithSpaceFirst) {
                        commitSmartOnSeparator(ime, lang, " ");
                        sLastSpaceCommitUptimeMs = SystemClock.uptimeMillis();
                        return true;
                    }

                    begin(ime);
                    if (res.replaceBeforeChars > 0 || res.replaceAfterChars > 0) {
                        ime.E.j();
                        ime.E.g(res.replaceBeforeChars, res.replaceAfterChars);
                    }
                    ime.E.t(res.composedText, 1);
                    if (ime.y != null && ime.y.x() == 2) {
                        ime.y.y(1, false);
                        ime.y.h();
                    }
                    ime.E.w(!isWordSuggestionsHidden(ime));
                    end(ime);
                    return true;
                }

                // Spacebar handling: Smart Auto-Correction + Text Shortcuts + Next-Word N-Gram Prediction + Double-Space Period
                if (code == KeyEvent.KEYCODE_SPACE || ch == ' ') {
                    long now = SystemClock.uptimeMillis();
                    if (isAnyComposing()) {
                        commitSmartOnSeparator(ime, lang, " ");
                        sLastSpaceCommitUptimeMs = now;
                        return true;
                    }
                    if (!isUriEditor(ime.H) && GBramsSmartEngine.isTextShortcutsAutoExpandActive(ime.C)) {
                        pdx scGc = ime.E.gc(64, 1, 0);
                        if (scGc != null && scGc.b != null && scGc.c == scGc.d && scGc.c > 0) {
                            CharSequence scBefore = scGc.b.subSequence(0, Math.min(scGc.c, scGc.b.length()));
                            GBramsSmartEngine.CommitDecision scDec =
                                    GBramsSmartEngine.tryExpandCommittedShortcutOnSeparator(lang, scBefore, " ");
                            if (scDec != null && scDec.replaceBeforeChars > 0) {
                                GBramsSmartEngine.clearPendingRecompose();
                                begin(ime);
                                ime.E.j();
                                ime.E.g(scDec.replaceBeforeChars, 0);
                                ime.E.d(scDec.committedWord + " ", 1);
                                ime.E.w(!isWordSuggestionsHidden(ime));
                                ime.C(false, gae.a, 4);
                                if (ime.y != null) {
                                    ime.y.h();
                                }
                                end(ime);
                                sLastSpaceCommitUptimeMs = now;
                                return true;
                            }
                        }
                    }
                    if (now - sLastSpaceCommitUptimeMs <= 500L
                            && GBramsEnginePrefs.getBool(ime.C, GBramsEnginePrefs.KEY_DOUBLE_SPACE_PERIOD, true)
                            && GBramsSmartEngine.shouldAllowCommaAutoSpaceForEditor(
                                    ime.H != null ? ime.H.inputType : 0x01,
                                    ime.H != null ? ime.H.privateImeOptions : null)) {
                        pdx gc = ime.E.gc(8, 1, 0);
                        if (gc != null && shouldConvertDoubleSpaceToPeriod(gc.b, gc.c, gc.d)) {
                            sLastSpaceCommitUptimeMs = 0L;
                            GBramsSmartEngine.clearPendingRevert();
                            begin(ime);
                            ime.E.j();
                            ime.E.g(1, 0);
                            ime.E.d(". ", 1);
                            GBramsSmartEngine.feedCommittedTextForLearning(lang, ". ", canLearn(ime));
                            ime.E.w(false);
                            ime.C(false, gae.a, 4);
                            if (ime.y != null) {
                                ime.y.h();
                            }
                            end(ime);
                            return true;
                        }
                    }
                    sLastSpaceCommitUptimeMs = now;
                    GBramsSmartEngine.clearPendingRevert();
                    GBramsSmartEngine.clearPendingRecompose();
                    ime.E.j();
                    GBramsSmartEngine.feedCommittedTextForLearning(lang, " ", canLearn(ime));
                    return false;
                }

                sLastSpaceCommitUptimeMs = 0L;

                // Sentence / clause punctuation while composing -> run Smart Auto-Correction (except inside emails/URLs)!
                if (isAnyComposing() && isAutoCorrectPunctuation(ch)) {
                    boolean isComma = (ch == ',' || ch == '\u060C');
                    boolean isPeriod = (ch == '.');
                    String beforeComp = extractCommittedBefore(ime, currentComposed());
                    boolean inEmailOrUrl = GBramsSmartEngine.isInsideEmailOrUrlTokenBeforeCursor(beforeComp);
                    boolean allowPunctSpace = !inEmailOrUrl
                            && (ime.H == null || GBramsSmartEngine.shouldAllowCommaAutoSpaceForEditor(
                                    ime.H.inputType, ime.H.privateImeOptions))
                            && !isUriEditor(ime.H);
                    boolean addPunctSpace = false;
                    if (isComma && allowPunctSpace && GBramsEnginePrefs.isAutoSpaceAfterComma(ime.C)) {
                        addPunctSpace = true;
                    } else if (isPeriod && allowPunctSpace && GBramsEnginePrefs.isAutoSpaceAfterPeriod(ime.C)) {
                        String preview = extractTextBeforeComposingForPeriod(ime, currentComposed());
                        addPunctSpace = GBramsSmartEngine.shouldInsertSpaceBeforePeriodCommit(
                                preview, preview.length(), preview.length());
                    }
                    String sep = addPunctSpace ? (String.valueOf(ch) + " ") : String.valueOf(ch);
                    commitSmartOnSeparator(ime, lang, sep, inEmailOrUrl);
                    if (isPeriod && addPunctSpace) {
                        sPeriodAutoSpacePending = true;
                    }
                    return true;
                }

                // Non-composing text shortcut expansion on sentence punctuation (e.g. "s1," -> "Số 1 Đại Cồ Việt, ")
                if (!isAnyComposing() && isAutoCorrectPunctuation(ch)
                        && !isUriEditor(ime.H) && GBramsSmartEngine.isTextShortcutsAutoExpandActive(ime.C)) {
                    pdx scGc = ime.E.gc(64, 1, 0);
                    if (scGc != null && scGc.b != null && scGc.c == scGc.d && scGc.c > 0) {
                        boolean isComma = (ch == ',' || ch == '\u060C');
                        boolean isPeriod = (ch == '.');
                        boolean allowPunctSpace = (ime.H == null || GBramsSmartEngine.shouldAllowCommaAutoSpaceForEditor(
                                ime.H.inputType, ime.H.privateImeOptions));
                        boolean addPunctSpace = (isComma && allowPunctSpace && GBramsEnginePrefs.isAutoSpaceAfterComma(ime.C))
                                || (isPeriod && allowPunctSpace && GBramsEnginePrefs.isAutoSpaceAfterPeriod(ime.C));
                        String sep = addPunctSpace ? (String.valueOf(ch) + " ") : String.valueOf(ch);
                        CharSequence scBefore = scGc.b.subSequence(0, Math.min(scGc.c, scGc.b.length()));
                        GBramsSmartEngine.CommitDecision scDec =
                                GBramsSmartEngine.tryExpandCommittedShortcutOnSeparator(lang, scBefore, sep);
                        if (scDec != null && scDec.replaceBeforeChars > 0) {
                            GBramsSmartEngine.clearPendingRecompose();
                            begin(ime);
                            ime.E.j();
                            ime.E.g(scDec.replaceBeforeChars, 0);
                            ime.E.d(scDec.committedWord + sep, 1);
                            ime.E.w(false);
                            ime.C(false, gae.a, 4);
                            if (ime.y != null) {
                                ime.y.h();
                            }
                            end(ime);
                            if (isPeriod && addPunctSpace) {
                                sPeriodAutoSpacePending = true;
                            }
                            return true;
                        }
                    }
                }

                // Other non-letter keys (Enter, digits, URLs, symbols, navigation) commit literal composing first
                GBramsSmartEngine.clearPendingRecompose();
                if ((kd.e instanceof CharSequence) || isCommitBoundaryKeycode(code)) {
                    commitLiteralComposing(ime);
                    if (ch != 0) {
                        GBramsSmartEngine.feedCommittedTextForLearning(lang, String.valueOf(ch), canLearn(ime));
                    } else if (code == KeyEvent.KEYCODE_ENTER || code == KeyEvent.KEYCODE_NUMPAD_ENTER) {
                        GBramsSmartEngine.feedCommittedTextForLearning(lang, "\n", canLearn(ime));
                    } else if (code == KeyEvent.KEYCODE_TAB) {
                        GBramsSmartEngine.feedCommittedTextForLearning(lang, " ", canLearn(ime));
                    }
                }
                return false;
            }

            if ((kd.e instanceof CharSequence)
                    || (code <= -10050 && code >= -10054)
                    || code == -10018
                    || code == -10024
                    || code == -700005) {
                commitLiteralComposing(ime);
            }
            return false;
        } catch (Throwable t) {
            com.bramsgboard.mod.GBramsCrashLog.note("key", t);
            // An edit had begun: close it, and do not let Gboard type the same key a second time.
            return closeOpenBatch();
        }
    }

    private static LatinIme sBatchIme;

    private static void begin(LatinIme ime) {
        ime.E.b();
        sBatchIme = ime;
    }

    private static void end(LatinIme ime) {
        sBatchIme = null;
        ime.E.i();
    }

    /** An error between begin and end would leave the app's field frozen until the keyboard is reopened. */
    private static boolean closeOpenBatch() {
        LatinIme ime = sBatchIme;
        if (ime == null) return false;
        try {
            end(ime);
        } catch (Throwable ignore) {}
        return true;
    }

    private static char extractSingleChar(qbc kd, int code, KeyEvent keyEv) {
        if (kd.e instanceof String) {
            String s = (String) kd.e;
            if (s.length() == 1) {
                return s.charAt(0);
            }
        } else if (kd.e == null) {
            if (code >= KeyEvent.KEYCODE_A && code <= KeyEvent.KEYCODE_Z && keyEv != null) {
                int uni = keyEv.getUnicodeChar();
                if (uni > 0 && uni < 0x10000) {
                    return (char) uni;
                }
            }
            if (code >= KeyEvent.KEYCODE_0 && code <= KeyEvent.KEYCODE_9) {
                if (keyEv == null || (!keyEv.isShiftPressed() && !keyEv.isAltPressed())) {
                    return (char) ('0' + (code - KeyEvent.KEYCODE_0));
                }
            }
        }
        return 0;
    }

    private static boolean isAutoCorrectPunctuation(char ch) {
        return ch == '.' || ch == ',' || ch == '\u060C' || ch == '?' || ch == '!' || ch == ';' || ch == ':';
    }

    /**
     * Typing over a highlighted range. Gboard keeps "selection active" (gao.o) from its last input
     * context reset; on Shift release LatinIme.p() then runs Delight5 recapitalizeSelection, which
     * writes the OLD selected text back over what was typed. Delete the selection the way Gboard
     * does (LatinIme.ag(): oxk.y(0, 0, "", ...) — an empty commitText is ignored when nothing is
     * composing) and reset the input context so gao.o is cleared before the first char composes.
     */
    private static boolean replaceSelectionBeforeComposing(LatinIme ime) {
        try {
            pdx gc = ime.E.gc(1, 1, 0);
            if (gc == null || gc.c == gc.d) return false;
            GBramsSmartEngine.clearPendingRecompose();
            GBramsSmartEngine.clearPendingRevert();
            begin(ime);
            try {
                ime.E.y(0, 0, "", "", "", "", "");
                ime.C(false, gae.a, 3);
            } finally {
                end(ime);
            }
            return true;
        } catch (Throwable ignore) {
            return false;
        }
    }

    /**
     * Smali guard in LatinIme.p() before Delight5 recapitalizeSelection (Shift release with a
     * selection). Keeps Gboard's "select text + Shift changes case" only while the editor really
     * has a selection and GBrams is not composing; otherwise clears the stale flag and resyncs.
     */
    public static boolean canRecapitalizeSelection(LatinIme ime) {
        try {
            if (ime == null || ime.E == null) return false;
            if (isAnyComposing()) {
                if (ime.y != null) ime.y.o = false;
                return false;
            }
            pdx gc = ime.E.gc(1, 1, 0);
            if (gc != null && gc.c != gc.d) {
                return true;
            }
            if (ime.y != null && ime.y.o) {
                ime.y.o = false;
                ime.C(false, gae.a, 3);
            }
            return false;
        } catch (Throwable ignore) {
            return false;
        }
    }

    private static boolean shouldConvertDoubleSpaceToPeriod(CharSequence text, int selStart, int selEnd) {
        if (text == null || selStart != selEnd || selStart < 2 || selStart > text.length()) {
            return false;
        }
        if (text.charAt(selStart - 1) != ' ') {
            return false;
        }
        char prev = text.charAt(selStart - 2);
        return Character.isLetterOrDigit(prev);
    }

    private static void commitSmartOnSeparator(LatinIme ime, int lang, String separator) {
        commitSmartOnSeparator(ime, lang, separator, false);
    }

    private static void commitSmartOnSeparator(LatinIme ime, int lang, String separator, boolean forceLiteral) {
        String composed = currentComposed();
        String committedBefore = extractCommittedBefore(ime, composed);

        boolean skipExistingSpace = false;
        if (" ".equals(separator) && GBramsSmartEngine.consumeRecomposedTrailingSpaceFlag()) {
            try {
                pdx afterGc = ime.E.gc(0, 2, 0);
                if (afterGc != null && afterGc.b != null && afterGc.c == afterGc.d
                        && afterGc.c >= 0 && afterGc.c < afterGc.b.length()
                        && afterGc.b.charAt(afterGc.c) == ' ') {
                    skipExistingSpace = true;
                }
            } catch (Throwable ignore) {}
        }

        GBramsSmartEngine.CommitDecision dec = GBramsSmartEngine.commitActiveComposingOnSeparator(
                separator, forceLiteral || isUriEditor(ime.H), committedBefore, canLearn(ime));

        begin(ime);
        applySingleShotCommit(ime, dec.replaceBeforeChars,
                skipExistingSpace ? dec.committedWord : (dec.committedWord + separator));
        if (skipExistingSpace) {
            ime.E.n(1, 1);
        }
        boolean showNextPreds = " ".equals(separator) && !isWordSuggestionsHidden(ime);
        ime.E.w(showNextPreds);
        ime.C(false, gae.a, 4);
        if (ime.y != null) {
            ime.y.h();
        }
        end(ime);
    }

    /**
     * 1.4.0: ends the composing word without the editor ever
     * deleting and re-inserting it. Plain path = setComposingText(word + separator) then
     * finishComposingText(): the editor only sees the separator appended to the composing span and
     * the underline span removed, so weak-composing editors (some messengers) no longer flash a
     * streak after Space. A direct commitText(word + " ") was tried in test1 and made those editors
     * replace the whole span, lighting up the entire word.
     * With replaceBefore > 0 (auto-correction / shortcut reaching into committed text) the 1.3.9
     * sequence is kept: clear composing, finish, delete the old chars, commit.
     */
    private static void applySingleShotCommit(LatinIme ime, int replaceBefore, String text) {
        for (String op : planSingleShotCommitPure(replaceBefore, text)) {
            switch (op.charAt(0)) {
                case 'T': ime.E.t(text, 1); break;
                case 'E': ime.E.t("", 1); break;
                case 'F': ime.E.j(); break;
                case 'G': ime.E.g(replaceBefore, 0); break;
                case 'C': ime.E.d(text, 1); break;
                default: break;
            }
        }
    }

    /**
     * Pure plan for {@link #applySingleShotCommit}: T = setComposingText(text), E = setComposingText(""),
     * F = finishComposingText, G = delete before, C = commitText(text).
     */
    public static String[] planSingleShotCommitPure(int replaceBefore, String text) {
        boolean hasText = text != null && !text.isEmpty();
        if (replaceBefore > 0) {
            return hasText ? new String[] {"E", "F", "G", "C"} : new String[] {"E", "F", "G"};
        }
        return hasText ? new String[] {"T", "F"} : new String[] {"E", "F"};
    }

    private static void commitLiteralComposing(LatinIme ime) {
        if (!isAnyComposing()) return;
        String composed = currentComposed();
        String committedBefore = extractCommittedBefore(ime, composed);
        GBramsSmartEngine.CommitDecision dec = GBramsSmartEngine.commitActiveComposingOnSeparator(
                "", true /*forceLiteral*/, committedBefore, canLearn(ime));
        begin(ime);
        if (!dec.committedWord.isEmpty() && !dec.committedWord.equals(composed)) {
            ime.E.t(dec.committedWord, 1);
        }
        ime.E.j();
        ime.E.w(false);
        ime.C(false, gae.a, 4);
        if (ime.y != null) {
            ime.y.h();
        }
        end(ime);
    }

    private static boolean isCommitBoundaryKeycode(int code) {
        return code == KeyEvent.KEYCODE_SPACE
                || code == KeyEvent.KEYCODE_ENTER
                || code == KeyEvent.KEYCODE_NUMPAD_ENTER
                || code == KeyEvent.KEYCODE_TAB
                || (code >= KeyEvent.KEYCODE_0 && code <= KeyEvent.KEYCODE_POUND)
                || (code >= KeyEvent.KEYCODE_DPAD_UP && code <= KeyEvent.KEYCODE_DPAD_RIGHT)
                || (code >= KeyEvent.KEYCODE_COMMA && code <= KeyEvent.KEYCODE_SLASH)
                || code == KeyEvent.KEYCODE_MINUS
                || code == KeyEvent.KEYCODE_EQUALS
                || code == KeyEvent.KEYCODE_LEFT_BRACKET
                || code == KeyEvent.KEYCODE_RIGHT_BRACKET
                || code == KeyEvent.KEYCODE_BACKSLASH
                || code == KeyEvent.KEYCODE_SEMICOLON
                || code == KeyEvent.KEYCODE_APOSTROPHE
                || code == KeyEvent.KEYCODE_GRAVE;
    }

    private static boolean isCommaKeyEvent(ohe ev) {
        if (ev == null || ev.b == null || ev.b.length != 1) return false;
        if (ev.t != null && ev.t.length > 0) return false;
        if (ev.u != null) {
            if (ev.u.getAction() == KeyEvent.ACTION_UP) return false;
            if (ev.u.isCtrlPressed() || ev.u.isAltPressed() || ev.u.isMetaPressed()) return false;
        }
        qbc kd = ev.b[0];
        if (kd == null) return false;
        if (kd.e instanceof CharSequence) {
            String s = kd.e.toString();
            return ",".equals(s) || "\u060C".equals(s);
        }
        if (kd.e == null && kd.c == KeyEvent.KEYCODE_COMMA) {
            if (ev.u != null) {
                int uni = ev.u.getUnicodeChar();
                return uni == ',' || (uni == 0 && !ev.u.isShiftPressed());
            }
            return true;
        }
        return false;
    }

    private static boolean isPeriodKeyEvent(ohe ev) {
        if (ev == null || ev.b == null || ev.b.length != 1) return false;
        if (ev.t != null && ev.t.length > 0) return false;
        if (ev.u != null) {
            if (ev.u.getAction() == KeyEvent.ACTION_UP) return false;
            if (ev.u.isCtrlPressed() || ev.u.isAltPressed() || ev.u.isMetaPressed()) return false;
        }
        qbc kd = ev.b[0];
        if (kd == null) return false;
        if (kd.e instanceof CharSequence) {
            return ".".equals(kd.e.toString());
        }
        if (kd.e == null && kd.c == KeyEvent.KEYCODE_PERIOD) {
            if (ev.u != null) {
                int uni = ev.u.getUnicodeChar();
                return uni == '.' || (uni == 0 && !ev.u.isShiftPressed());
            }
            return true;
        }
        return false;
    }

    private static String extractTextBeforeComposingForPeriod(LatinIme ime, String activeComposing) {
        String comp = activeComposing != null ? activeComposing : "";
        try {
            pdx gc = ime.E.gc(64, 0, 0);
            if (gc != null && gc.b != null && gc.c > 0) {
                String before = gc.b.subSequence(0, Math.min(gc.c, gc.b.length())).toString();
                if (!comp.isEmpty() && !before.endsWith(comp)) {
                    return before + comp;
                }
                return before;
            }
        } catch (Throwable ignore) {}
        return comp;
    }

    private static void stripAutoSpaceBeforeSecondPeriod(LatinIme ime) {
        try {
            pdx gc = ime.E.gc(8, 1, 0);
            if (gc == null || !GBramsSmartEngine.shouldStripAutoSpaceBeforeSecondPeriod(gc.b, gc.c, gc.d, true)) {
                return;
            }
            begin(ime);
            ime.E.g(1, 0);
            end(ime);
        } catch (Throwable ignore) {}
    }

    private static void stripTrailingCandidateSpaceBeforeComma(LatinIme ime) {
        try {
            pdx gc = ime.E.gc(4, 1, 0);
            if (gc == null || gc.b == null || gc.c != gc.d || gc.c < 2 || gc.c > gc.b.length()) {
                return;
            }
            if (gc.b.charAt(gc.c - 1) != ' ' || !Character.isLetter(gc.b.charAt(gc.c - 2))) {
                return;
            }
            begin(ime);
            ime.E.g(1, 0);
            end(ime);
        } catch (Throwable ignore) {}
    }

    /** Called right after LatinIme.K(ohe) commits a key via Gboard. */
    public static void onPostKeyCommitted(LatinIme ime, ohe ev) {
        try {
            if (ime == null || ime.E == null) {
                return;
            }
            if (!isWordSuggestionsHidden(ime) && ev != null && ev.b != null && ev.b.length > 0 && ev.b[0] != null) {
                char postCh = extractSingleChar(ev.b[0], ev.b[0].c, ev.u);
                if (postCh != 0 && !Character.isWhitespace(postCh)) {
                    int postLang = resolveSmartLang(ime);
                    if (postLang >= 0 && GBramsSmartEngine.isTextShortcutsSuggestActive(ime.C)) {
                        pdx scGc = ime.E.gc(64, 0, 0);
                        if (scGc != null && scGc.b != null && scGc.c > 0) {
                            CharSequence before = scGc.b.subSequence(0, Math.min(scGc.c, scGc.b.length()));
                            if (GBramsSmartEngine.hasCommittedShortcutMatch(ime.C, before)) {
                                ime.E.w(true);
                            }
                        }
                    } else if (postLang < 0 && isIdentityOnlyEditor(ime)) {
                        pdx idGc = ime.E.gc(96, 0, 0);
                        if (idGc != null && idGc.b != null && idGc.c > 0) {
                            CharSequence before = idGc.b.subSequence(0, Math.min(idGc.c, idGc.b.length()));
                            if (!GBramsSmartEngine.queryIdentityOnlyCandidates(before, 3).isEmpty()) {
                                ime.E.w(true);
                            }
                        }
                    }
                }
            }
            boolean isComma = isCommaKeyEvent(ev);
            boolean isPeriod = !isComma && isPeriodKeyEvent(ev);
            if (!isComma && !isPeriod) {
                return;
            }
            if (isComma && !GBramsEnginePrefs.isAutoSpaceAfterComma(ime.C)) {
                return;
            }
            if (isPeriod && !GBramsEnginePrefs.isAutoSpaceAfterPeriod(ime.C)) {
                return;
            }
            EditorInfo ei = ime.H;
            if (ei != null && !GBramsSmartEngine.shouldAllowCommaAutoSpaceForEditor(ei.inputType, ei.privateImeOptions)) {
                return;
            }
            pdx gc = ime.E.gc(64, 2, 0);
            if (gc == null) {
                return;
            }
            boolean insert = isComma
                    ? GBramsSmartEngine.shouldInsertSpaceAfterCommittedComma(gc.b, gc.c, gc.d)
                    : GBramsSmartEngine.shouldInsertSpaceAfterCommittedPeriod(gc.b, gc.c, gc.d);
            if (insert) {
                begin(ime);
                ime.E.d(" ", 1);
                if (ime.y != null) {
                    ime.y.h();
                }
                end(ime);
                if (isPeriod) {
                    sPeriodAutoSpacePending = true;
                }
            }
        } catch (Throwable ignore) {}
    }

    /** Fallback when Delight5 is inactive (e.g. Live Translate 'noDecoding') and K(ohe) would return false. */
    public static boolean onUnhandledKeyFallback(LatinIme ime, ohe ev) {
        try {
            if (ime == null || ime.E == null) {
                return false;
            }
            boolean isComma = isCommaKeyEvent(ev);
            boolean isPeriod = !isComma && isPeriodKeyEvent(ev);
            if (!isComma && !isPeriod) {
                return false;
            }
            if (isComma && !GBramsEnginePrefs.isAutoSpaceAfterComma(ime.C)) {
                return false;
            }
            if (isPeriod && !GBramsEnginePrefs.isAutoSpaceAfterPeriod(ime.C)) {
                return false;
            }
            EditorInfo ei = ime.H;
            if (ei != null && !GBramsSmartEngine.shouldAllowCommaAutoSpaceForEditor(ei.inputType, ei.privateImeOptions)) {
                return false;
            }
            pdx gc = ime.E.gc(64, 2, 0);
            if (gc == null) {
                return false;
            }
            if (isComma && GBramsSmartEngine.shouldInsertSpaceBeforeCommaCommit(gc.b, gc.c, gc.d)) {
                Object raw = ev.b[0].e;
                String comma = (raw instanceof CharSequence && "\u060C".equals(raw.toString())) ? "\u060C " : ", ";
                begin(ime);
                ime.E.j();
                ime.E.d(comma, 1);
                if (ime.y != null) {
                    ime.y.h();
                }
                end(ime);
                return true;
            }
            if (isPeriod && GBramsSmartEngine.shouldInsertSpaceBeforePeriodCommit(gc.b, gc.c, gc.d)) {
                begin(ime);
                ime.E.j();
                ime.E.d(". ", 1);
                if (ime.y != null) {
                    ime.y.h();
                }
                end(ime);
                sPeriodAutoSpacePending = true;
                return true;
            }
        } catch (Throwable ignore) {}
        return false;
    }

    /** True when BramsLatinBridge owns active VI/EN input so GboardTextShortcutsRuntime must not mutate InputConnection pre-IME. */
    public static boolean shouldDeferTextShortcutsToSmartEngine() {
        try {
            LatinIme ime = sActiveImeRef != null ? sActiveImeRef.get() : null;
            return resolveSmartLang(ime) >= 0;
        } catch (Throwable ignore) {
            return false;
        }
    }

    public static final long POST_SPACE_WAVE_COOLDOWN_MS = 450L;
    public static final long POST_TAP_WAVE_COOLDOWN_MS = 220L;

    /** Backward-compatible 3-arg overload delegating to full Spacebar wave suppression predicate. */
    public static boolean shouldSuppressSpaceWave(
            boolean isComposingWord, int activePointerCount, boolean anyPointerOnSpace) {
        return shouldSuppressSpaceWave(isComposingWord, activePointerCount, anyPointerOnSpace, false, -1L, -1L);
    }

    /**
     * Complete pure predicate for suppressing Gboard's Glide wave trail during AND after pressing Spacebar,
     * multi-thumb overlap, or rapid tap typing (when Phenotype min_tap_gesture_interval qhz.b == 0).
     */
    public static boolean shouldSuppressSpaceWave(
            boolean isComposingWord,
            int activePointerCount,
            boolean anyPointerOnSpace,
            boolean spaceTouchedInSession,
            long sinceLastSpaceMs,
            long sinceLastTapCommitMs) {
        if (isComposingWord || activePointerCount > 1 || anyPointerOnSpace || spaceTouchedInSession) {
            return true;
        }
        if (sinceLastSpaceMs >= 0L && sinceLastSpaceMs < POST_SPACE_WAVE_COOLDOWN_MS) {
            return true;
        }
        if (sinceLastTapCommitMs >= 0L && sinceLastTapCommitMs < POST_TAP_WAVE_COOLDOWN_MS) {
            return true;
        }
        return false;
    }

    /** Pure predicate for erasing/skipping GestureOverlayView's 1000ms residual wave trail during & after Spacebar. */
    public static boolean shouldSuppressWaveOverlayPure(
            int activePointerCount,
            boolean anyPointerOnSpace,
            boolean spaceTouchedInSession,
            long sinceLastSpaceMs) {
        if (activePointerCount > 1 || anyPointerOnSpace || spaceTouchedInSession) {
            return true;
        }
        return sinceLastSpaceMs >= 0L && sinceLastSpaceMs < POST_SPACE_WAVE_COOLDOWN_MS;
    }

    /** Called by GestureOverlayView.onDraw(Canvas) to erase & skip drawing residual wave trail on/after Spacebar. */
    public static boolean shouldSuppressActiveGestureWaveOverlay() {
        try {
            long now = BramsHook.safeUptimeMillis();
            return shouldSuppressWaveOverlayPure(
                    BramsHook.getActivePointerCount(),
                    BramsHook.isAnyPointerOnSpace(),
                    BramsHook.isSpaceTouchedInCurrentSession(),
                    BramsHook.millisSinceLastSpaceEvent(now));
        } catch (Throwable ignore) {
            return false;
        }
    }

    /** Called by AbstractGestureMotionEventHandler.t() & LatinGestureMotionEventHandler.t() before spawning wave trail. */
    public static boolean shouldSuppressSpaceWaveGesture(
            View keyboardView, android.util.SparseArray<?> downViews) {
        try {
            boolean composing = isAnyComposing();
            int downSize = downViews != null ? downViews.size() : 0;
            int ptrCount = Math.max(downSize, BramsHook.getActivePointerCount());
            boolean onSpace = BramsHook.isAnyPointerOnSpace();
            if (!onSpace && downViews != null) {
                for (int i = 0; i < downSize; i++) {
                    Object v = downViews.valueAt(i);
                    if (v instanceof View && "space".equals(BramsPrefs.classifyKeyKind((View) v))) {
                        onSpace = true;
                        break;
                    }
                }
            }
            if (!onSpace) {
                View root = BramsHook.getLastInputView();
                if (root == null) root = keyboardView;
                if (root != null) {
                    View curKey = BramsPrefs.findSoftKeyAt(root, BramsHook.getLastTouchX(), BramsHook.getLastTouchY());
                    if (curKey != null && "space".equals(BramsPrefs.classifyKeyKind(curKey))) {
                        onSpace = true;
                    }
                }
            }
            long now = BramsHook.safeUptimeMillis();
            return shouldSuppressSpaceWave(
                    composing,
                    ptrCount,
                    onSpace,
                    BramsHook.isSpaceTouchedInCurrentSession(),
                    BramsHook.millisSinceLastSpaceEvent(now),
                    BramsHook.millisSinceLastTapCommit(now));
        } catch (Throwable ignore) {
            return false;
        }
    }

    /** Suppresses BasicMotionEventHandler's 2-finger ChordTrackOverlayView line wave onto Spacebar. */
    public static boolean shouldSuppressChordTrackOverlay() {
        return true;
    }

    /** AgenticDictationExtension.onVoiceText(): last look at Rambler's text before it is written. */
    public static String onRamblerText(String text, pdx around, boolean insertOnly) {
        try {
            return com.bramsgboard.mod.GBramsRambler.postProcess(text,
                    around != null ? around.n() : null,
                    around != null ? around.l() : null,
                    around != null ? around.m() : null,
                    insertOnly);
        } catch (Throwable t) {
            return text;
        }
    }

    /** Writing tools panel: a result was tapped. The handler may be null, in which case Gboard does nothing. */
    public static void onWritingToolsTap(htv handler, hno item) {
        try {
            CharSequence original = handler != null ? handler.B() : null;
            if (original == null && handler != null) original = handler.A();
            com.bramsgboard.mod.GBramsWritingTools.onUse(original, item.e != null ? item.e : item.c);
        } catch (Throwable ignore) {}
    }

    /** GenAiEditExtension.K(): every write of Writing tools, undo included, goes through here instead of Gboard. */
    public static boolean onWritingToolsWrite(pdx original, pdx revised) {
        try {
            return com.bramsgboard.mod.GBramsWritingTools.replace(
                    original.b, revised.b, original.n().length(), original.m().length());
        } catch (Throwable t) {
            com.bramsgboard.mod.GBramsCrashLog.note("writing tools: write", t);
            return false;
        }
    }

    /** Anything Gboard throws after the tap (undo chips, statistics): the text is already in, keep the keyboard alive. */
    public static void onWritingToolsError(Throwable t) {
        com.bramsgboard.mod.GBramsCrashLog.note("writing tools: after tap", t);
    }
}
