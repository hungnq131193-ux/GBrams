package com.bramsgboard.mod;

import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.inputmethodservice.InputMethodService;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputConnection;
import android.widget.ImageView;
import android.widget.TextView;
import java.io.File;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * "Number row ⇄ frequent emoji row".
 *
 * When the 1–0 number row is shown above the letter keys, a quick horizontal swipe on it turns the row into
 * the user's most used emojis (Gboard's own emoji history + emojis picked from this row, topped up with
 * popular defaults). Tapping an emoji types it; swiping again brings the digits back.
 *
 * The row keeps the active appearance engine's own keycaps (Brams · Liquid · Gboard · Của tôi): only the digit
 * legends are hidden and the emojis are painted over the caps in InputView.dispatchDraw (post).
 */
public final class GBramsNumRowEmoji {
    public static final String PREF_ENABLED = "brams_numrow_emoji_swipe";
    public static final String PREF_USAGE = "brams_numrow_emoji_usage";

    public static final String[] DEFAULT_EMOJIS = {
        "😂", "❤️", "👍", "😍", "🙏", "😊", "😭", "🥰", "😘", "👌",
        "🤣", "😁", "🔥", "🥺", "😅", "👏", "💪", "🎉", "😢", "😎"
    };

    public static final float SWIPE_SLOP_DP = 22f;
    public static final float SWIPE_DOMINANCE = 1.4f;
    public static final long SWIPE_MAX_MS = 450L;
    public static final int MAX_USAGE_ENTRIES = 40;

    private static final int TAG_MASKED = 0x62720a11;
    private static final int TAG_ORIG_ALPHA = 0x62720a12;

    private static final int GESTURE_NONE = 0;
    /** Number mode: finger went down on a digit key, Gboard owns the press until a swipe is recognised. */
    private static final int GESTURE_TRACK_DIGITS = 1;
    /** We own the whole gesture (swipe recognised, or the row currently shows emojis). */
    private static final int GESTURE_CONSUME = 2;

    private static boolean sEmojiMode;
    private static int sGesture = GESTURE_NONE;
    private static int sPtrId = -1;
    private static float sDownX;
    private static float sDownY;
    private static long sDownTime;
    private static boolean sSwiped;
    private static int sPressedIdx = -1;
    private static boolean sDispatchingCancel;

    private static final ArrayList<WeakReference<View>> sRowKeys = new ArrayList<WeakReference<View>>(12);
    private static final ArrayList<WeakReference<View>> sMaskedLeaves = new ArrayList<WeakReference<View>>(24);
    private static float[] sKeyL = new float[0];
    private static float[] sKeyR = new float[0];
    private static float sRowT;
    private static float sRowB;
    private static int sScanStamp;
    private static WeakReference<View> sScanIv;

    private static volatile List<String> sRanked = null;
    private static volatile boolean sLoading;
    private static volatile long sLoadedAtMs;
    private static final Object USAGE_LOCK = new Object();

    private static final Paint EMOJI_PAINT = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final Paint PRESS_PAINT = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final Rect TMP = new Rect();
    private static final RectF TMPF = new RectF();
    private static final Paint.FontMetrics TMP_FM = new Paint.FontMetrics();

    private GBramsNumRowEmoji() {}

    // =========================================================================
    // PREFS
    // =========================================================================

    public static boolean isEnabled(Context ctx) {
        if (ctx == null) return true;
        try {
            SharedPreferences sp = BramsPrefs.get(ctx);
            return sp == null || sp.getBoolean(PREF_ENABLED, true);
        } catch (Throwable ignore) {
            return true;
        }
    }

    public static void setEnabled(Context ctx, boolean on) {
        if (ctx == null) return;
        SharedPreferences sp = BramsPrefs.get(ctx);
        if (sp != null) sp.edit().putBoolean(PREF_ENABLED, on).apply();
        if (!on) exitEmojiMode(BramsHook.getLastInputView());
    }

    public static boolean isEmojiModeActive() {
        return sEmojiMode;
    }

    public static boolean isDispatchingCancel() {
        return sDispatchingCancel;
    }

    /** Brams renderer: number-row key whose digit legend must not be painted (emoji drawn on top instead). */
    public static boolean isMaskedKey(View skv) {
        return sEmojiMode && skv != null && skv.getTag(TAG_MASKED) != null;
    }

    // =========================================================================
    // PURE HELPERS (unit-tested)
    // =========================================================================

    /** Pure: is (dx, dy) a deliberate horizontal swipe? */
    public static boolean isHorizontalSwipePure(float dx, float dy, float slopPx) {
        float ax = Math.abs(dx);
        return ax >= slopPx && ax >= SWIPE_DOMINANCE * Math.abs(dy);
    }

    /** Pure: index of the key column containing x (nearest column when x falls in a gap), -1 if empty. */
    public static int hitIndexPure(float[] lefts, float[] rights, float x) {
        if (lefts == null || rights == null) return -1;
        int n = Math.min(lefts.length, rights.length);
        int best = -1;
        float bestDist = Float.MAX_VALUE;
        for (int i = 0; i < n; i++) {
            if (x >= lefts[i] && x <= rights[i]) return i;
            float d = x < lefts[i] ? lefts[i] - x : x - rights[i];
            if (d < bestDist) {
                bestDist = d;
                best = i;
            }
        }
        return best;
    }

    /**
     * Pure: picks the number row out of the visible keys. Returns key indices sorted left→right, or null when the
     * keyboard has no number row above at least 10 letter keys (symbol pages, numpads, phone pads are ignored).
     */
    public static int[] pickNumberRowPure(String[] labels, float[] lefts, float[] tops, float[] heights, float rowTol) {
        if (labels == null || lefts == null || tops == null || heights == null) return null;
        int n = Math.min(Math.min(labels.length, lefts.length), Math.min(tops.length, heights.length));
        int letters = 0;
        float minLetterTop = Float.MAX_VALUE;
        ArrayList<Integer> digits = new ArrayList<Integer>();
        for (int i = 0; i < n; i++) {
            String s = labels[i] != null ? labels[i].trim() : "";
            if (s.length() != 1) continue;
            char c = s.charAt(0);
            if (c >= '0' && c <= '9') {
                digits.add(Integer.valueOf(i));
            } else if (Character.isLetter(c)) {
                letters++;
                minLetterTop = Math.min(minLetterTop, tops[i]);
            }
        }
        if (letters < 10 || digits.size() < 9) return null;
        // Group digit keys into rows; the number row is the top-most row holding >= 9 distinct digits.
        ArrayList<ArrayList<Integer>> rows = new ArrayList<ArrayList<Integer>>();
        for (Integer idx : digits) {
            ArrayList<Integer> target = null;
            for (ArrayList<Integer> r : rows) {
                if (Math.abs(tops[r.get(0).intValue()] - tops[idx.intValue()]) <= rowTol) {
                    target = r;
                    break;
                }
            }
            if (target == null) {
                target = new ArrayList<Integer>();
                rows.add(target);
            }
            target.add(idx);
        }
        ArrayList<Integer> best = null;
        for (ArrayList<Integer> r : rows) {
            boolean[] seen = new boolean[10];
            int distinct = 0;
            for (Integer idx : r) {
                int d = labels[idx.intValue()].trim().charAt(0) - '0';
                if (!seen[d]) {
                    seen[d] = true;
                    distinct++;
                }
            }
            if (distinct < 9) continue;
            float top = tops[r.get(0).intValue()];
            float h = heights[r.get(0).intValue()];
            if (top + h * 0.5f > minLetterTop) continue; // must sit above the letters
            if (best == null || top < tops[best.get(0).intValue()]) best = r;
        }
        if (best == null) return null;
        final float[] fl = lefts;
        Collections.sort(best, new Comparator<Integer>() {
            @Override
            public int compare(Integer a, Integer b) {
                return Float.compare(fl[a.intValue()], fl[b.intValue()]);
            }
        });
        int[] out = new int[best.size()];
        for (int i = 0; i < out.length; i++) out[i] = best.get(i).intValue();
        return out;
    }

    /**
     * Pure: ranks emojis by total use (Gboard history + this row), most recent first on ties, de-duplicated,
     * then tops the list up with defaults to at least {@code want} items.
     */
    public static List<String> rankEmojisPure(
            Map<String, long[]> gboardCountLast, Map<String, long[]> ownCountLast, String[] defaults, int want) {
        final HashMap<String, long[]> merged = new HashMap<String, long[]>();
        mergeInto(merged, gboardCountLast);
        mergeInto(merged, ownCountLast);
        ArrayList<String> keys = new ArrayList<String>(merged.keySet());
        Collections.sort(keys, new Comparator<String>() {
            @Override
            public int compare(String a, String b) {
                long[] x = merged.get(a);
                long[] y = merged.get(b);
                if (x[0] != y[0]) return x[0] > y[0] ? -1 : 1;
                if (x[1] != y[1]) return x[1] > y[1] ? -1 : 1;
                return a.compareTo(b);
            }
        });
        ArrayList<String> out = new ArrayList<String>(Math.max(want, keys.size()));
        for (String k : keys) {
            if (!out.contains(k)) out.add(k);
        }
        if (defaults != null) {
            for (int i = 0; i < defaults.length && out.size() < want; i++) {
                if (!out.contains(defaults[i])) out.add(defaults[i]);
            }
        }
        return out;
    }

    private static void mergeInto(HashMap<String, long[]> dst, Map<String, long[]> src) {
        if (src == null) return;
        for (Map.Entry<String, long[]> e : src.entrySet()) {
            String k = e.getKey();
            long[] v = e.getValue();
            if (k == null || k.trim().isEmpty() || v == null || v.length < 2 || !looksLikeEmojiPure(k)) continue;
            long[] cur = dst.get(k);
            if (cur == null) {
                dst.put(k, new long[] {Math.max(0L, v[0]), v[1]});
            } else {
                cur[0] += Math.max(0L, v[0]);
                cur[1] = Math.max(cur[1], v[1]);
            }
        }
    }

    /** Pure: rejects plain text / digits that must never show up as an "emoji". */
    public static boolean looksLikeEmojiPure(String s) {
        if (s == null || s.isEmpty() || s.length() > 32) return false;
        for (int i = 0; i < s.length(); ) {
            int cp = s.codePointAt(i);
            i += Character.charCount(cp);
            if (cp >= 0x1F000 || (cp >= 0x2190 && cp <= 0x2BFF) || (cp >= 0x2300 && cp <= 0x23FF)
                    || cp == 0x00A9 || cp == 0x00AE || cp == 0x3030 || cp == 0x303D || cp == 0x3297 || cp == 0x3299) {
                return true;
            }
        }
        return false;
    }

    /** Pure: "emoji\tcount\tlastMs" lines → map. Bad lines are skipped. */
    public static LinkedHashMap<String, long[]> decodeUsagePure(String raw) {
        LinkedHashMap<String, long[]> out = new LinkedHashMap<String, long[]>();
        if (raw == null || raw.isEmpty()) return out;
        String[] lines = raw.split("\n");
        for (String line : lines) {
            String[] parts = line.split("\t");
            if (parts.length != 3 || parts[0].isEmpty()) continue;
            try {
                out.put(parts[0], new long[] {Long.parseLong(parts[1]), Long.parseLong(parts[2])});
            } catch (NumberFormatException ignore) {
            }
        }
        return out;
    }

    /** Pure: bumps one emoji and keeps only the {@code max} most recently used entries. */
    public static String bumpUsagePure(String raw, String emoji, long nowMs, int max) {
        LinkedHashMap<String, long[]> m = decodeUsagePure(raw);
        if (emoji != null && !emoji.isEmpty() && emoji.indexOf('\t') < 0 && emoji.indexOf('\n') < 0) {
            long[] cur = m.get(emoji);
            if (cur == null) m.put(emoji, new long[] {1L, nowMs});
            else {
                cur[0] = Math.min(cur[0] + 1L, 1_000_000L);
                cur[1] = nowMs;
            }
        }
        ArrayList<Map.Entry<String, long[]>> list = new ArrayList<Map.Entry<String, long[]>>(m.entrySet());
        Collections.sort(list, new Comparator<Map.Entry<String, long[]>>() {
            @Override
            public int compare(Map.Entry<String, long[]> a, Map.Entry<String, long[]> b) {
                return Long.compare(b.getValue()[1], a.getValue()[1]);
            }
        });
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < list.size() && i < max; i++) {
            Map.Entry<String, long[]> e = list.get(i);
            if (sb.length() > 0) sb.append('\n');
            sb.append(e.getKey()).append('\t').append(e.getValue()[0]).append('\t').append(e.getValue()[1]);
        }
        return sb.toString();
    }

    // =========================================================================
    // EMOJI SOURCES
    // =========================================================================

    private static List<String> currentEmojis() {
        List<String> r = sRanked;
        if (r != null && !r.isEmpty()) return r;
        ArrayList<String> d = new ArrayList<String>(DEFAULT_EMOJIS.length);
        Collections.addAll(d, DEFAULT_EMOJIS);
        return d;
    }

    /** Re-reads Gboard's emoji history (expression-history.db) + own usage off the UI thread. */
    public static void refreshRankingAsync(final Context ctx) {
        if (ctx == null || sLoading) return;
        final Context app = ctx.getApplicationContext() != null ? ctx.getApplicationContext() : ctx;
        sLoading = true;
        Thread t = new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    Map<String, long[]> gb = readGboardEmojiHistory(app);
                    Map<String, long[]> own;
                    synchronized (USAGE_LOCK) {
                        SharedPreferences sp = BramsPrefs.get(app);
                        own = decodeUsagePure(sp != null ? sp.getString(PREF_USAGE, "") : "");
                    }
                    sRanked = Collections.unmodifiableList(rankEmojisPure(gb, own, DEFAULT_EMOJIS, 20));
                    sLoadedAtMs = SystemClock.uptimeMillis();
                } catch (Throwable ignore) {
                } finally {
                    sLoading = false;
                }
                View iv = BramsHook.getLastInputView();
                if (iv != null && sEmojiMode) iv.postInvalidate();
            }
        }, "GBramsEmojiRow");
        t.setPriority(Thread.MIN_PRIORITY);
        t.start();
    }

    private static Map<String, long[]> readGboardEmojiHistory(Context ctx) {
        HashMap<String, long[]> out = new HashMap<String, long[]>();
        ArrayList<File> candidates = new ArrayList<File>(4);
        try {
            File f = ctx.getDatabasePath("expression-history.db");
            if (f != null) {
                candidates.add(f);
                File dir = f.getParentFile();
                File[] all = dir != null ? dir.listFiles() : null;
                if (all != null) {
                    for (File x : all) {
                        String nm = x.getName();
                        if (nm.endsWith(".db") && nm.contains("expression") && !x.equals(f)) candidates.add(x);
                    }
                }
            }
        } catch (Throwable ignore) {
        }
        for (File f : candidates) {
            if (f == null || !f.isFile() || !f.canRead()) continue;
            SQLiteDatabase db = null;
            Cursor c = null;
            try {
                db = SQLiteDatabase.openDatabase(f.getPath(), null,
                        SQLiteDatabase.OPEN_READONLY | SQLiteDatabase.NO_LOCALIZED_COLLATORS);
                c = db.rawQuery("SELECT emoji, SUM(shares), MAX(last_event_millis) FROM emoji_shares "
                        + "GROUP BY emoji ORDER BY SUM(shares) DESC LIMIT 60", null);
                while (c.moveToNext()) {
                    String e = c.getString(0);
                    if (e == null) continue;
                    long[] cur = out.get(e);
                    long cnt = c.getLong(1);
                    long last = c.getLong(2);
                    if (cur == null) out.put(e, new long[] {cnt, last});
                    else {
                        cur[0] += cnt;
                        cur[1] = Math.max(cur[1], last);
                    }
                }
                if (!out.isEmpty()) break;
            } catch (Throwable ignore) {
            } finally {
                try {
                    if (c != null) c.close();
                } catch (Throwable ignore) {
                }
                try {
                    if (db != null) db.close();
                } catch (Throwable ignore) {
                }
            }
        }
        return out;
    }

    private static void recordUse(Context ctx, String emoji) {
        if (ctx == null) return;
        synchronized (USAGE_LOCK) {
            SharedPreferences sp = BramsPrefs.get(ctx);
            if (sp == null) return;
            String next = bumpUsagePure(sp.getString(PREF_USAGE, ""), emoji, System.currentTimeMillis(), MAX_USAGE_ENTRIES);
            sp.edit().putString(PREF_USAGE, next).apply();
        }
        // The visible order is kept stable while the row is open (no jumping under the finger);
        // the new ranking is applied the next time the row is opened.
    }

    // =========================================================================
    // LIFECYCLE
    // =========================================================================

    public static void onKeyboardHidden() {
        View iv = BramsHook.getLastInputView();
        exitEmojiMode(iv);
        sGesture = GESTURE_NONE;
        sPtrId = -1;
    }

    public static void onKeyboardShown(Context ctx) {
        if (ctx == null || !isEnabled(ctx)) return;
        long now = SystemClock.uptimeMillis();
        if (sRanked == null || now - sLoadedAtMs > 60_000L) {
            refreshRankingAsync(ctx);
        }
    }

    private static void enterEmojiMode(View iv) {
        if (iv == null) return;
        sEmojiMode = true;
        refreshRankingAsync(iv.getContext());
        applyMasks(iv);
        BramsThemes.onAppearancePrefsChanged();
        iv.invalidate();
    }

    public static void exitEmojiMode(View iv) {
        boolean was = sEmojiMode;
        sEmojiMode = false;
        sPressedIdx = -1;
        restoreMasks();
        if (was) {
            BramsThemes.onAppearancePrefsChanged();
            if (iv != null) iv.invalidate();
        }
    }

    // =========================================================================
    // NUMBER ROW SCAN + LEGEND MASKING
    // =========================================================================

    /** Rescans the number row when the layout moved; returns false when there is no number row now. */
    private static boolean ensureRow(View iv) {
        if (!(iv instanceof ViewGroup)) return false;
        int stamp = computeRowStamp(iv);
        View lastIv = sScanIv != null ? sScanIv.get() : null;
        if (lastIv == iv && stamp == sScanStamp && stamp != 0 && !sRowKeys.isEmpty()) {
            return true;
        }
        ArrayList<View> keys = new ArrayList<View>(48);
        collectKeys((ViewGroup) iv, iv, keys, 0);
        int n = keys.size();
        String[] labels = new String[n];
        float[] l = new float[n];
        float[] t = new float[n];
        float[] h = new float[n];
        float[] r = new float[n];
        float[] b = new float[n];
        for (int i = 0; i < n; i++) {
            View k = keys.get(i);
            TextView tv = BramsPrefs.findMainText(k);
            CharSequence cs = tv != null ? tv.getText() : null;
            labels[i] = cs != null ? cs.toString() : "";
            if (BramsPrefs.computeClippedRectInAncestor(k, iv, TMP)) {
                l[i] = TMP.left;
                t[i] = TMP.top;
                r[i] = TMP.right;
                b[i] = TMP.bottom;
                h[i] = TMP.height();
            } else {
                labels[i] = "";
            }
        }
        float dp = iv.getResources().getDisplayMetrics().density;
        int[] idx = pickNumberRowPure(labels, l, t, h, 12f * dp);
        ArrayList<WeakReference<View>> prev = new ArrayList<WeakReference<View>>(sRowKeys);
        sRowKeys.clear();
        if (idx == null) {
            sKeyL = new float[0];
            sKeyR = new float[0];
            sScanIv = new WeakReference<View>(iv);
            sScanStamp = stamp;
            if (!prev.isEmpty()) restoreMasks(prev);
            return false;
        }
        sKeyL = new float[idx.length];
        sKeyR = new float[idx.length];
        float top = Float.MAX_VALUE;
        float bot = -Float.MAX_VALUE;
        for (int i = 0; i < idx.length; i++) {
            int k = idx[i];
            sRowKeys.add(new WeakReference<View>(keys.get(k)));
            sKeyL[i] = l[k];
            sKeyR[i] = r[k];
            top = Math.min(top, t[k]);
            bot = Math.max(bot, b[k]);
        }
        sRowT = top;
        sRowB = bot;
        sScanIv = new WeakReference<View>(iv);
        sScanStamp = computeRowStamp(iv); // fingerprint of the NEW row, so the next frame hits the cache
        if (sEmojiMode) {
            boolean same = prev.size() == sRowKeys.size();
            for (int i = 0; same && i < prev.size(); i++) {
                same = prev.get(i).get() == sRowKeys.get(i).get();
            }
            if (!same) {
                restoreMasks(prev);
                applyMasks(iv);
                BramsThemes.onAppearancePrefsChanged();
            }
        }
        return true;
    }

    /** Cheap layout fingerprint of the cached row (positions + attachment) to avoid tree walks per frame. */
    private static final float[] TMP_SCALE = {1f, 1f};

    private static int computeRowStamp(View iv) {
        if (sRowKeys.isEmpty()) return iv.getWidth() * 31 + iv.getHeight() + 7;
        int h = iv.getWidth() * 31 + iv.getHeight();
        for (int i = 0; i < sRowKeys.size(); i++) {
            View k = sRowKeys.get(i).get();
            if (k == null || !k.isAttachedToWindow() || !k.isShown() || k.isLayoutRequested()) return 0;
            if (i == 0) {
                BramsPrefs.computeContainerScale(k, iv, TMP_SCALE);
                h = (h * 31 + Float.floatToIntBits(TMP_SCALE[0])) * 31 + Float.floatToIntBits(TMP_SCALE[1]);
            }
            h = h * 31 + k.getLeft();
            h = h * 31 + k.getTop();
            h = h * 31 + k.getWidth();
            h = h * 31 + k.getHeight();
            View p = (View) (k.getParent() instanceof View ? k.getParent() : null);
            if (p != null) {
                h = h * 31 + p.getTop();
                h = h * 31 + p.getLeft();
            }
        }
        return h == 0 ? 1 : h;
    }

    private static void collectKeys(ViewGroup vg, View iv, ArrayList<View> out, int depth) {
        if (depth > 12) return;
        for (int i = 0, n = vg.getChildCount(); i < n; i++) {
            View c = vg.getChildAt(i);
            if (c == null || c.getVisibility() != View.VISIBLE || c.getWidth() <= 4 || c.getHeight() <= 4) continue;
            if (BramsPrefs.isSoftKeyView(c)) {
                if (!BramsPrefs.inHeader(c) && !BramsPrefs.isCandidate(c)
                        && BramsPrefs.isVisibleWithinAncestors(c, iv)) {
                    out.add(c);
                }
            } else if (c instanceof ViewGroup) {
                collectKeys((ViewGroup) c, iv, out, depth + 1);
            }
        }
    }

    private static void applyMasks(View iv) {
        if (iv == null) return;
        if (!ensureRowNoMask(iv)) return;
        boolean bramsDrawsLegends = BramsThemes.shouldRunBramsRenderer(BramsThemes.getAppearanceEngine(iv.getContext()));
        for (int i = 0; i < sRowKeys.size(); i++) {
            View k = sRowKeys.get(i).get();
            if (k == null) continue;
            k.setTag(TAG_MASKED, Boolean.TRUE);
            if (!bramsDrawsLegends && k instanceof ViewGroup) {
                maskLeaves((ViewGroup) k, 0);
            }
            k.invalidate();
        }
    }

    /** ensureRow without re-entering applyMasks (used while entering emoji mode). */
    private static boolean ensureRowNoMask(View iv) {
        boolean was = sEmojiMode;
        sEmojiMode = false;
        try {
            return ensureRow(iv);
        } finally {
            sEmojiMode = was;
        }
    }

    private static void maskLeaves(ViewGroup vg, int depth) {
        if (depth > 6) return;
        for (int i = 0, n = vg.getChildCount(); i < n; i++) {
            View c = vg.getChildAt(i);
            if (c == null) continue;
            if (c instanceof TextView || c instanceof ImageView) {
                if (c.getTag(TAG_ORIG_ALPHA) == null) {
                    c.setTag(TAG_ORIG_ALPHA, Float.valueOf(c.getAlpha()));
                    sMaskedLeaves.add(new WeakReference<View>(c));
                }
                if (c.getAlpha() != 0f) c.setAlpha(0f);
            } else if (c instanceof ViewGroup) {
                maskLeaves((ViewGroup) c, depth + 1);
            }
        }
    }

    private static void restoreMasks() {
        restoreMasks(sRowKeys);
    }

    private static void restoreMasks(List<WeakReference<View>> keys) {
        for (int i = 0; i < sMaskedLeaves.size(); i++) {
            View c = sMaskedLeaves.get(i).get();
            if (c == null) continue;
            Object o = c.getTag(TAG_ORIG_ALPHA);
            c.setTag(TAG_ORIG_ALPHA, null);
            if (o instanceof Float) {
                // Another engine pass may have changed the alpha meanwhile; only undo our own 0.
                if (c.getAlpha() == 0f) c.setAlpha(((Float) o).floatValue());
            }
        }
        sMaskedLeaves.clear();
        for (int i = 0; i < keys.size(); i++) {
            View k = keys.get(i).get();
            if (k != null) {
                k.setTag(TAG_MASKED, null);
                k.invalidate();
            }
        }
    }

    // =========================================================================
    // TOUCH
    // =========================================================================

    /**
     * Called first from InputView.dispatchTouchEvent. Returns true when the event belongs to the number/emoji
     * row gesture and must not reach Gboard.
     */
    public static boolean onTouch(View iv, MotionEvent ev) {
        if (iv == null || ev == null || sDispatchingCancel) return false;
        int action = ev.getActionMasked();
        try {
            if (action == MotionEvent.ACTION_DOWN) {
                sGesture = GESTURE_NONE;
                sPtrId = -1;
                sSwiped = false;
                sPressedIdx = -1;
                Context ctx = iv.getContext();
                if (!isEnabled(ctx)) {
                    if (sEmojiMode) exitEmojiMode(iv);
                    return false;
                }
                if (!sEmojiMode && !GBramsEnginePrefs.getBool(ctx, GBramsEnginePrefs.KEY_NUMBER_ROW, false)) {
                    return false; // no number row configured: zero cost for everyone else
                }
                float x = ev.getX();
                float y = ev.getY();
                if (!ensureRow(iv)) {
                    return false;
                }
                if (y < sRowT || y > sRowB || x < sKeyL[0] - 4f || x > sKeyR[sKeyR.length - 1] + 4f) {
                    return false;
                }
                sPtrId = ev.getPointerId(0);
                sDownX = x;
                sDownY = y;
                sDownTime = ev.getEventTime();
                if (sEmojiMode) {
                    sGesture = GESTURE_CONSUME;
                    sPressedIdx = hitIndexPure(sKeyL, sKeyR, x);
                    View key = keyAt(sPressedIdx);
                    BramsSound.onPointerDown(ctx, sPtrId, key);
                    BramsHaptics.playKeyPress(ctx, key);
                    iv.invalidate();
                    return true;
                }
                sGesture = GESTURE_TRACK_DIGITS;
                return false;
            }
            if (sGesture == GESTURE_NONE) return false;

            if (action == MotionEvent.ACTION_POINTER_DOWN) {
                if (sGesture == GESTURE_TRACK_DIGITS) {
                    sGesture = GESTURE_NONE; // multi-finger typing: leave everything to Gboard
                    return false;
                }
                return true;
            }

            int pi = ev.findPointerIndex(sPtrId);
            if (action == MotionEvent.ACTION_MOVE) {
                if (pi < 0) return sGesture == GESTURE_CONSUME;
                float dx = ev.getX(pi) - sDownX;
                float dy = ev.getY(pi) - sDownY;
                float slop = SWIPE_SLOP_DP * iv.getResources().getDisplayMetrics().density;
                if (sGesture == GESTURE_TRACK_DIGITS) {
                    if (ev.getEventTime() - sDownTime > SWIPE_MAX_MS) {
                        sGesture = GESTURE_NONE; // long-press popup territory: Gboard keeps it
                        return false;
                    }
                    if (isHorizontalSwipePure(dx, dy, slop)) {
                        cancelDownstream(iv, ev);
                        sGesture = GESTURE_CONSUME;
                        sSwiped = true;
                        BramsHaptics.playLanguageSwipePulse(iv.getContext());
                        enterEmojiMode(iv);
                        return true;
                    }
                    return false;
                }
                // GESTURE_CONSUME
                if (!sSwiped && isHorizontalSwipePure(dx, dy, slop)) {
                    sSwiped = true;
                    sPressedIdx = -1;
                    BramsSound.onAllPointersCancel();
                    BramsHaptics.playLanguageSwipePulse(iv.getContext());
                    exitEmojiMode(iv);
                } else if (!sSwiped && sPressedIdx >= 0) {
                    int now = hitIndexPure(sKeyL, sKeyR, ev.getX(pi));
                    boolean inside = ev.getY(pi) >= sRowT - slop && ev.getY(pi) <= sRowB + slop;
                    int next = inside ? now : -1;
                    if (next != sPressedIdx && next < 0) {
                        sPressedIdx = -1;
                        iv.invalidate();
                    }
                }
                return true;
            }

            if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_POINTER_UP) {
                int upId = ev.getPointerId(ev.getActionIndex());
                if (upId != sPtrId) {
                    boolean consumed = sGesture == GESTURE_CONSUME;
                    if (action == MotionEvent.ACTION_UP) sGesture = GESTURE_NONE;
                    return consumed;
                }
                int g = sGesture;
                // Other fingers of a consumed gesture stay with us until the final ACTION_UP.
                sGesture = (g == GESTURE_CONSUME && action == MotionEvent.ACTION_POINTER_UP) ? GESTURE_CONSUME : GESTURE_NONE;
                sPtrId = -1;
                if (g != GESTURE_CONSUME) return false;
                BramsSound.onPointerUp(upId);
                if (!sSwiped && sEmojiMode && sPressedIdx >= 0) {
                    List<String> emojis = currentEmojis();
                    if (sPressedIdx < emojis.size()) {
                        commitEmoji(iv, emojis.get(sPressedIdx));
                    }
                }
                sPressedIdx = -1;
                iv.invalidate();
                return true;
            }

            if (action == MotionEvent.ACTION_CANCEL) {
                int g = sGesture;
                sGesture = GESTURE_NONE;
                sPressedIdx = -1;
                if (g == GESTURE_CONSUME) {
                    BramsSound.onAllPointersCancel();
                    iv.invalidate();
                    return true;
                }
                return false;
            }
        } catch (Throwable ignore) {
            sGesture = GESTURE_NONE;
        }
        return sGesture == GESTURE_CONSUME;
    }

    private static View keyAt(int idx) {
        if (idx < 0 || idx >= sRowKeys.size()) return null;
        return sRowKeys.get(idx).get();
    }

    /** Tells Gboard (and the engines' press visuals) that the digit press was cancelled. */
    private static void cancelDownstream(View iv, MotionEvent src) {
        MotionEvent c = MotionEvent.obtain(src);
        c.setAction(MotionEvent.ACTION_CANCEL);
        try {
            sDispatchingCancel = true;
            iv.dispatchTouchEvent(c);
        } catch (Throwable ignore) {
        } finally {
            sDispatchingCancel = false;
            c.recycle();
        }
        try {
            BramsHook.cancelKeyFeedback(iv);
        } catch (Throwable ignore) {
        }
    }

    private static void commitEmoji(View iv, String emoji) {
        if (emoji == null || emoji.isEmpty()) return;
        Context ctx = iv.getContext();
        InputMethodService ims = BramsHook.resolveIms(ctx);
        InputConnection ic = ims != null ? GBramsEnginePrefs.resolveActiveInputConnection(ims) : null;
        if (ic == null) return;
        // Close any Vietnamese/Latin word in progress through the bridge so its state stays in sync.
        BramsHook.finishComposingForSpacebar();
        GBramsSmartEngine.clearPendingRevert();
        GBramsSmartEngine.clearPendingRecompose();
        try {
            ic.beginBatchEdit();
            try {
                ic.finishComposingText();
                ic.commitText(emoji, 1);
            } finally {
                ic.endBatchEdit();
            }
        } catch (Throwable ignore) {
        }
        recordUse(ctx, emoji);
    }

    // =========================================================================
    // DRAW (InputView.dispatchDraw post)
    // =========================================================================

    /** Pure: emoji text size for a number-row key, about as tall as the digit it replaces. */
    public static float emojiSizePure(float rowH, float keyW, float dp) {
        return Math.max(10f * dp, Math.min(18f * dp, Math.min(rowH * 0.36f, keyW * 0.46f)));
    }

    public static void onDrawPost(View iv, Canvas canvas) {
        if (!sEmojiMode || iv == null || canvas == null) return;
        try {
            if (!ensureRow(iv)) return;
            List<String> emojis = currentEmojis();
            int n = Math.min(sKeyL.length, emojis.size());
            if (n <= 0) return;
            float rowH = sRowB - sRowT;
            float dp = iv.getResources().getDisplayMetrics().density;
            boolean bramsCaps = BramsThemes.shouldRunBramsRenderer(BramsThemes.getAppearanceEngine(iv.getContext()));
            if (!bramsCaps) {
                // Stock-view engines may rebind/restyle labels; keep the digits hidden under the emojis.
                for (int i = 0; i < sRowKeys.size(); i++) {
                    View k = sRowKeys.get(i).get();
                    if (k instanceof ViewGroup) {
                        if (k.getTag(TAG_MASKED) == null) k.setTag(TAG_MASKED, Boolean.TRUE);
                        maskLeaves((ViewGroup) k, 0);
                    }
                }
            }
            // Brams/Mine 3D caps put the face slightly above the cell centre.
            float faceShift = bramsCaps ? -1.5f * dp : 0f;
            float cy = (sRowT + sRowB) * 0.5f + faceShift;
            for (int i = 0; i < n; i++) {
                float w = sKeyR[i] - sKeyL[i];
                float size = emojiSizePure(rowH, w, dp);
                EMOJI_PAINT.setTextSize(size);
                EMOJI_PAINT.setTextAlign(Paint.Align.CENTER);
                float cx = (sKeyL[i] + sKeyR[i]) * 0.5f;
                if (i == sPressedIdx) {
                    PRESS_PAINT.setColor(0x33808080);
                    float r = Math.min(w, rowH) * 0.38f;
                    TMPF.set(cx - r, cy - r, cx + r, cy + r);
                    canvas.drawRoundRect(TMPF, r * 0.45f, r * 0.45f, PRESS_PAINT);
                }
                Paint.FontMetrics fm = TMP_FM;
                EMOJI_PAINT.getFontMetrics(fm);
                float baseline = cy - (fm.ascent + fm.descent) * 0.5f;
                canvas.drawText(emojis.get(i), cx, baseline, EMOJI_PAINT);
            }
        } catch (Throwable ignore) {
        }
    }
}
