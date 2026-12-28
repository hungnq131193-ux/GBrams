import android.content.Context;
import android.inputmethodservice.InputMethodService;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import com.bramsgboard.mod.GBramsEnginePrefs;
import com.bramsgboard.mod.GBramsSmartEngine;
import com.google.android.libraries.inputmethod.metadata.ActionDef;
import com.google.android.libraries.inputmethod.metadata.SoftKeyDef;
import com.google.android.libraries.inputmethod.widgets.SoftKeyView;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/**
 * Default-package static bytecode bridge to Gboard's Preferences singleton (qvt + fdm),
 * active InputConnection wrapper (phr.u -> pdf), InputMethodEntryManager (pga / pev / peu),
 * and SoftKeyView/SoftKeyDef metadata.
 * Verified at build time against classes.dex + classes5.dex by Android D8 with zero reflection.
 */
public final class GBramsDefaultBridge implements GBramsEnginePrefs.Backend {
    private static volatile boolean sDefaultsSeeded;
    private static volatile Handler sMainHandler;
    private static volatile ExecutorService sLangSyncExec;
    private static volatile int sLangSyncSeq;
    /** Language picked in the app and not handed to Gboard yet; a later list repair must not lose it. */
    private static volatile String sPickedLangTag;

    private static qvt prefs(Context ctx) {
        qvt p = qvt.I(ctx);
        if (p != null && !sDefaultsSeeded) {
            sDefaultsSeeded = true;
            try {
                fdm.a(ctx.getApplicationContext() != null ? ctx.getApplicationContext() : ctx, p);
            } catch (Throwable ignore) {}
        }
        return p;
    }

    @Override
    public boolean getBoolean(Context ctx, String key, boolean defVal) {
        qvt p = prefs(ctx);
        return p != null ? p.k(key, defVal) : defVal;
    }

    @Override
    public void putBoolean(Context ctx, String key, boolean val) {
        qvt p = prefs(ctx);
        if (p != null) {
            p.f(key, val);
        }
    }

    @Override
    public int getStringInt(Context ctx, String key, int defVal) {
        qvt p = prefs(ctx);
        return p != null ? p.C(key, defVal) : defVal;
    }

    @Override
    public void putStringInt(Context ctx, String key, int val) {
        qvt p = prefs(ctx);
        if (p != null) {
            p.i(key, Integer.toString(val));
        }
    }

    @Override
    public String getString(Context ctx, String key, String defVal) {
        qvt p = prefs(ctx);
        return p != null ? p.d(key, defVal) : defVal;
    }

    @Override
    public void putString(Context ctx, String key, String val) {
        qvt p = prefs(ctx);
        if (p != null) {
            p.i(key, val);
        }
    }

    @Override
    public void remove(Context ctx, String key) {
        qvt p = prefs(ctx);
        if (p != null) {
            p.w(key);
        }
    }

    @Override
    public void requestResetInputView() {
        Runnable task = new Runnable() {
            @Override
            public void run() {
                try {
                    pjh.a();
                } catch (Throwable ignore) {}
                try {
                    InputMethodService ims = com.bramsgboard.mod.BramsHook.resolveIms(null);
                    if (ims instanceof phr) {
                        phr gims = (phr) ims;
                        gims.at(true);
                        if (!gims.isInputViewShown()) {
                            gims.as();
                        }
                    }
                } catch (Throwable ignore) {}
            }
        };
        if (Looper.myLooper() == Looper.getMainLooper()) {
            task.run();
        } else {
            mainHandler().post(task);
        }
    }

    @Override
    public InputConnection getActiveInputConnection(InputMethodService ims) {
        if (ims instanceof phr) {
            pdf u = ((phr) ims).u;
            if (u != null) {
                InputConnection ic = u.d();
                if (ic != null) return ic;
            }
        }
        return ims != null ? ims.getCurrentInputConnection() : null;
    }

    @Override
    public EditorInfo getActiveEditorInfo(InputMethodService ims) {
        if (ims instanceof phr) {
            pdf u = ((phr) ims).u;
            if (u != null) {
                EditorInfo ei = u.c();
                if (ei != null) return ei;
            }
        }
        return ims != null ? ims.getCurrentInputEditorInfo() : null;
    }

    @Override
    public Object extractSoftKeyDef(View v) {
        return (v instanceof SoftKeyView) ? ((SoftKeyView) v).e : null;
    }

    @Override
    public int extractPrimaryIconResId(Object skdObj, int primaryIconLocId) {
        if (!(skdObj instanceof SoftKeyDef)) return 0;
        SoftKeyDef skd = (SoftKeyDef) skdObj;
        return com.bramsgboard.mod.BramsPrefs.selectPrimaryIconFromArrays(skd.k, skd.l, primaryIconLocId);
    }

    @Override
    public int extractFirstPressKeycode(Object skdObj) {
        if (!(skdObj instanceof SoftKeyDef)) return 0;
        ActionDef act = ((SoftKeyDef) skdObj).g(qae.a);
        if (act == null) return 0;
        List<?> entries = act.f;
        if (entries == null || entries.isEmpty()) return 0;
        Object first = entries.get(0);
        return (first instanceof qbc) ? ((qbc) first).c : 0;
    }

    @Override
    public String extractFirstPressPayload(Object skdObj) {
        if (!(skdObj instanceof SoftKeyDef)) return null;
        ActionDef act = ((SoftKeyDef) skdObj).g(qae.a);
        if (act == null) return null;
        List<?> entries = act.f;
        if (entries == null || entries.isEmpty()) return null;
        Object first = entries.get(0);
        if (first instanceof qbc) {
            Object p = ((qbc) first).e;
            if (p instanceof CharSequence) return p.toString();
        }
        return null;
    }

    private static Handler mainHandler() {
        Handler h = sMainHandler;
        if (h == null) {
            h = new Handler(Looper.getMainLooper());
            sMainHandler = h;
        }
        return h;
    }

    private static synchronized ExecutorService langSyncExec() {
        if (sLangSyncExec == null) {
            ThreadPoolExecutor tpe = new ThreadPoolExecutor(
                    1, 1, 5L, TimeUnit.SECONDS,
                    new LinkedBlockingQueue<Runnable>(),
                    new ThreadFactory() {
                        @Override
                        public Thread newThread(Runnable r) {
                            Thread t = new Thread(r, "gbrams-lang-sync");
                            t.setDaemon(true);
                            return t;
                        }
                    });
            tpe.allowCoreThreadTimeOut(true);
            sLangSyncExec = tpe;
        }
        return sLangSyncExec;
    }

    @Override
    public List<String[]> getEnabledGboardLanguages(Context ctx) {
        try {
            wns list = peu.a();
            if (list == null || list.isEmpty()) return Collections.emptyList();
            ArrayList<String[]> out = new ArrayList<String[]>(list.size());
            for (int i = 0, n = list.size(); i < n; i++) {
                Object obj = list.get(i);
                if (!(obj instanceof pev)) continue;
                pev entry = (pev) obj;
                sfc tagObj = entry.i();
                String tag = tagObj != null ? tagObj.toString() : null;
                if (tag == null || tag.isEmpty()) continue;
                CharSequence disp = null;
                try {
                    disp = entry.n(0);
                } catch (Throwable ignore) {}
                String variant = null;
                try {
                    variant = entry.q();
                } catch (Throwable ignore) {}
                out.add(new String[]{
                        tag,
                        disp != null ? disp.toString() : tag,
                        variant != null ? variant : ""
                });
            }
            return out;
        } catch (Throwable ignore) {
            return Collections.emptyList();
        }
    }

    @Override
    public String getCurrentGboardLanguageTag(Context ctx) {
        if (ctx == null) return null;
        try {
            pga mgr = pga.F(ctx);
            if (mgr == null) return null;
            pev cur = mgr.C();
            if (cur == null) return null;
            sfc tag = cur.i();
            return tag != null ? tag.toString() : null;
        } catch (Throwable ignore) {
            return null;
        }
    }

    private static pev findExistingEnabledEntry(String canonicalTag, String desiredVariant) {
        try {
            wns curList = peu.a();
            if (curList == null) return null;
            for (int i = 0, n = curList.size(); i < n; i++) {
                Object obj = curList.get(i);
                if (!(obj instanceof pev)) continue;
                pev entry = (pev) obj;
                sfc tagObj = entry.i();
                if (tagObj != null) {
                    String c = GBramsSmartEngine.canonicalizeLangTag(tagObj.toString());
                    if (canonicalTag.equals(c)) {
                        String curVar = null;
                        try {
                            curVar = entry.q();
                        } catch (Throwable ignore) {}
                        if (GBramsSmartEngine.doesExistingEntryMatchDesiredVariant(canonicalTag, curVar, desiredVariant)) {
                            return entry;
                        }
                    }
                }
            }
        } catch (Throwable ignore) {}
        return null;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static pev resolveLanguageEntryBlocking(Context ctx, pga mgr, String tag) {
        String canon = GBramsSmartEngine.canonicalizeLangTag(tag);
        String desiredVariant = GBramsSmartEngine.resolveDesiredGboardVariantForTag(ctx, canon);
        pev existing = findExistingEnabledEntry(canon, desiredVariant);
        if (existing != null) return existing;
        try {
            sfc sTag = sfc.f(tag);
            if (sTag == null) return null;
            if (desiredVariant != null && !desiredVariant.isEmpty()) {
                try {
                    xqp fVar = mgr.g(sTag, desiredVariant);
                    if (fVar != null) {
                        Object v = ((Future) fVar).get(1500L, TimeUnit.MILLISECONDS);
                        if (v instanceof pev) return (pev) v;
                    }
                } catch (Throwable ignore) {}
            }
            xqp fut = mgr.e(sTag);
            if (fut != null) {
                Object v = ((Future) fut).get(1500L, TimeUnit.MILLISECONDS);
                if (v instanceof pev) return (pev) v;
            }
        } catch (Throwable ignore) {}
        return null;
    }

    private static String tagOf(pev entry) {
        sfc tag = entry != null ? entry.i() : null;
        return tag != null ? tag.toString() : "";
    }

    /** @param activeTag the language to switch to, or null to stay on the one in use */
    @Override
    public void syncGboardEnabledLanguages(Context ctx, final List<String> langTags, final String activeTag) {
        if (ctx == null || langTags == null || langTags.isEmpty()) return;
        final Context appCtx = ctx.getApplicationContext() != null ? ctx.getApplicationContext() : ctx;
        final ArrayList<String> copyTags = new ArrayList<String>(langTags);
        if (activeTag != null) sPickedLangTag = activeTag;
        final int seq = ++sLangSyncSeq;

        langSyncExec().execute(new Runnable() {
            @Override
            @SuppressWarnings({"unchecked", "rawtypes"})
            public void run() {
                if (seq != sLangSyncSeq) return;
                try {
                    final pga mgr = pga.F(appCtx);
                    if (mgr == null) return;
                    long deadline = SystemClock.uptimeMillis() + 2500L;
                    while (!mgr.t && SystemClock.uptimeMillis() < deadline) {
                        if (seq != sLangSyncSeq) return;
                        try { Thread.sleep(30L); } catch (InterruptedException ie) { return; }
                    }
                    if (!mgr.t || seq != sLangSyncSeq) return;

                    final ArrayList<pev> resolved = new ArrayList<pev>(copyTags.size());
                    final ArrayList<String> resolvedTags = new ArrayList<String>(copyTags.size());
                    for (int i = 0; i < copyTags.size(); i++) {
                        String t = copyTags.get(i);
                        String canon = GBramsSmartEngine.canonicalizeLangTag(t);
                        if ("ja-JP".equals(canon)) {
                            try {
                                qvt qp = prefs(appCtx);
                                if (qp != null) {
                                    qp.f("japanese_first_time_user", false);
                                    qp.f("should_show_ja_setup_flow_again", false);
                                }
                            } catch (Throwable ignore) {}
                        }
                        pev e = resolveLanguageEntryBlocking(appCtx, mgr, t);
                        // Too slow or failed: keep the entry Gboard already has, never drop an enabled language.
                        if (e == null) e = findExistingEnabledEntry(canon, null);
                        if (e != null && !resolved.contains(e)) {
                            resolved.add(e);
                            resolvedTags.add(tagOf(e));
                        }
                    }
                    if (resolved.isEmpty() || seq != sLangSyncSeq) return;
                    mainHandler().post(new Runnable() {
                        @Override
                        public void run() {
                            if (seq != sLangSyncSeq) return;
                            try {
                                if (mgr.t) {
                                    pev cur = mgr.C();
                                    int idx = GBramsSmartEngine.pickActiveEntryIndex(
                                            sPickedLangTag, tagOf(cur), cur != null && resolved.contains(cur), resolvedTags);
                                    sPickedLangTag = null;
                                    mgr.m((List) resolved);
                                    if (idx >= 0) {
                                        mgr.l(resolved.get(idx), pfi.c);
                                    }
                                    com.bramsgboard.mod.BramsThemes.onAppearancePrefsChanged();
                                }
                            } catch (Throwable ignore) {}
                        }
                    });
                } catch (Throwable ignore) {}
            }
        });
    }

    @Override
    public boolean stepGboardLanguage(Context ctx, boolean next) {
        if (ctx == null) return false;
        try {
            wns list = peu.a();
            if (list == null || list.size() < 2) return false;
            pga mgr = pga.F(ctx);
            if (mgr == null || !mgr.t) return false;
            sPickedLangTag = null; // the globe key is the newer choice
            return mgr.t(next, pfi.d);
        } catch (Throwable ignore) {
            return false;
        }
    }

    /**
     * Called directly from ClipboardContentProviderUtils.getUnpinnedItemTimeLimitInMilliSeconds (fqr.a)
     * so unpinned clipboard items honor GBrams retention settings (including Never Auto-Delete / Infinite).
     */
    public static long resolveClipboardTtlMs(Context ctx) {
        try {
            return com.bramsgboard.mod.GBramsToolsUi.resolveEffectiveStockClipWindowMs(ctx);
        } catch (Throwable ignore) {
            return Math.max(3_600_000L, System.currentTimeMillis());
        }
    }
}
