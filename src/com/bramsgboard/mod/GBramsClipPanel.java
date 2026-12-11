package com.bramsgboard.mod;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.inputmethodservice.InputMethodService;
import android.os.Build;
import android.os.SystemClock;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.view.inputmethod.InputConnection;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Card-style clipboard panel shown over the keyboard whenever the stock clipboard keyboard opens:
 * three tabs (Ghi chú · Bảng nhớ tạm · Gõ tắt), full-width cards, floating add/manage buttons,
 * a bottom bar to hide the keyboard or go back to the keys. Tapping a card types its text.
 */
public final class GBramsClipPanel {

    public static final String PREF_PANEL_ENABLED = "gbrams_clip_panel_cards";
    public static final String PREF_NOTES = "gbrams_notes_v1";
    public static final String PREF_LAST_TAB = "gbrams_clip_panel_tab";
    static final String PANEL_TAG = "gbrams_clip_panel_root";
    /** RecyclerView id of the stock clipboard keyboard body (ClipboardKeyboard.l). */
    static final int ID_CLIPBOARD_LIST = 0x7f0b019c;

    public static final int TAB_NOTES = 0;
    public static final int TAB_CLIPBOARD = 1;
    public static final int TAB_SHORTCUTS = 2;
    static final String[] TAB_LABELS = {"GHI CHÚ", "BẢNG NHỚ TẠM", "GÕ TẮT"};

    /** Note colours: white (theme card), green, yellow, pink, blue. Index 0 means "use the theme card colour". */
    public static final int[] NOTE_COLORS = {0, 0xFF92D27C, 0xFFF9D47E, 0xFFF4B4C4, 0xFFA3CBF5};
    static final String[] NOTE_COLOR_NAMES = {"Mặc định", "Xanh lá", "Vàng", "Hồng", "Xanh dương"};

    private static final int ACCENT = 0xFF1A73E8;

    private static WeakReference<FrameLayout> sPanelRef;
    private static int sActiveTab = TAB_CLIPBOARD;

    private GBramsClipPanel() {}

    // =========================================================================
    // NOTES STORE (pure JSON helpers are unit-tested)
    // =========================================================================

    public static final class Note {
        public final long id;
        public final String text;
        public final int color;
        public final long ts;

        public Note(long id, String text, int color, long ts) {
            this.id = id;
            this.text = text != null ? text : "";
            this.color = color < 0 || color >= NOTE_COLORS.length ? 0 : color;
            this.ts = ts;
        }
    }

    /** Notes JSON: [{"id":1,"t":"text","c":2,"ts":123}] (hand-parsed so it also runs on a plain JVM). */
    public static List<Note> parseNotesJson(String json) {
        ArrayList<Note> out = new ArrayList<Note>();
        if (json == null || json.trim().isEmpty()) return out;
        int n = json.length();
        int idx = 0;
        while (idx < n) {
            int objStart = json.indexOf('{', idx);
            if (objStart < 0) break;
            int pos = objStart + 1;
            long id = 0L;
            long ts = 0L;
            int color = 0;
            String text = null;
            while (pos < n) {
                char ch = json.charAt(pos);
                if (ch == '}') {
                    pos++;
                    break;
                }
                if (ch != '"') {
                    pos++;
                    continue;
                }
                int[] io = new int[]{pos};
                String key = GBramsToolsUi.readJsonString(json, io);
                pos = io[0];
                while (pos < n && (Character.isWhitespace(json.charAt(pos)) || json.charAt(pos) == ':')) pos++;
                if (pos < n && json.charAt(pos) == '"') {
                    io[0] = pos;
                    String val = GBramsToolsUi.readJsonString(json, io);
                    pos = io[0];
                    if ("t".equals(key)) text = val;
                } else {
                    int vs = pos;
                    while (pos < n && json.charAt(pos) != ',' && json.charAt(pos) != '}') pos++;
                    long num = 0L;
                    try {
                        num = Long.parseLong(json.substring(vs, pos).trim());
                    } catch (Throwable ignore) {
                    }
                    if ("id".equals(key)) id = num;
                    else if ("ts".equals(key)) ts = num;
                    else if ("c".equals(key)) color = (int) num;
                }
            }
            if (text != null && !text.trim().isEmpty()) {
                out.add(new Note(id > 0 ? id : out.size() + 1, text, color, ts));
            }
            idx = pos;
        }
        return out;
    }

    public static String serializeNotes(List<Note> notes) {
        StringBuilder sb = new StringBuilder("[");
        boolean first = true;
        if (notes != null) {
            for (Note n : notes) {
                if (n == null || n.text.trim().isEmpty()) continue;
                if (!first) sb.append(',');
                first = false;
                sb.append("{\"id\":").append(n.id).append(",\"t\":");
                GBramsToolsUi.appendJsonEscaped(sb, n.text);
                sb.append(",\"c\":").append(n.color).append(",\"ts\":").append(n.ts).append('}');
            }
        }
        return sb.append(']').toString();
    }

    /** Inserts (id &lt;= 0) or replaces a note; newest edits move to the top. Returns the new list. */
    public static List<Note> upsertNotePure(List<Note> notes, long id, String text, int color, long nowMs) {
        ArrayList<Note> out = new ArrayList<Note>();
        long newId = id;
        if (newId <= 0) {
            long max = 0;
            if (notes != null) for (Note n : notes) max = Math.max(max, n.id);
            newId = Math.max(max + 1, nowMs);
        }
        out.add(new Note(newId, text, color, nowMs));
        if (notes != null) {
            for (Note n : notes) {
                if (n.id != newId) out.add(n);
            }
        }
        return out;
    }

    public static List<Note> removeNotePure(List<Note> notes, long id) {
        ArrayList<Note> out = new ArrayList<Note>();
        if (notes != null) for (Note n : notes) if (n.id != id) out.add(n);
        return out;
    }

    public static List<Note> loadNotes(Context ctx) {
        SharedPreferences sp = ctx != null ? BramsPrefs.get(ctx) : null;
        return parseNotesJson(sp != null ? sp.getString(PREF_NOTES, "") : "");
    }

    public static void saveNotes(Context ctx, List<Note> notes) {
        SharedPreferences sp = ctx != null ? BramsPrefs.get(ctx) : null;
        if (sp != null) sp.edit().putString(PREF_NOTES, serializeNotes(notes)).apply();
    }

    public static Note findNote(Context ctx, long id) {
        for (Note n : loadNotes(ctx)) if (n.id == id) return n;
        return null;
    }

    public static boolean isEnabled(Context ctx) {
        SharedPreferences sp = ctx != null ? BramsPrefs.get(ctx) : null;
        return sp == null || sp.getBoolean(PREF_PANEL_ENABLED, true);
    }

    public static void setEnabled(Context ctx, boolean enabled) {
        SharedPreferences sp = ctx != null ? BramsPrefs.get(ctx) : null;
        if (sp != null) sp.edit().putBoolean(PREF_PANEL_ENABLED, enabled).apply();
        if (!enabled) detach();
    }

    /** Pure: a holder swap belongs to the clipboard keyboard when its type name says so. */
    public static boolean isClipboardKeyboardTypePure(String typeName) {
        if (typeName == null) return false;
        String t = typeName.toLowerCase(Locale.ROOT);
        return t.contains("clipboard");
    }

    /** Pure: one-line preview for a card (collapses whitespace, caps length). */
    public static String previewTextPure(String text, int maxChars) {
        if (text == null) return "";
        String s = text.replace('\r', ' ').trim();
        if (s.length() > maxChars) s = s.substring(0, Math.max(0, maxChars - 1)) + "…";
        return s;
    }

    // =========================================================================
    // HOOK ENTRY (KeyboardViewHolder swap)
    // =========================================================================
    // =========================================================================
    // HOOK ENTRY
    // =========================================================================

    private static WeakReference<Object> sClipKeyboardRef;

    /** ClipboardKeyboard.e(): the stock clipboard keyboard became active (smali hook). */
    public static void onClipboardKeyboardActivated(Object clipboardKeyboard) {
        if (clipboardKeyboard != null) sClipKeyboardRef = new WeakReference<Object>(clipboardKeyboard);
        final View iv = BramsHook.getLastInputView();
        if (iv == null || !isEnabled(iv.getContext())) return;
        iv.post(new Runnable() {
            @Override public void run() {
                try {
                    if (sPanelRef == null || sPanelRef.get() == null) {
                        View body = iv.findViewById(BramsThemes.ID_BODY_HOLDER);
                        if (body != null) show(body);
                    }
                } catch (Throwable ignore) {
                }
            }
        });
    }

    /** ClipboardKeyboard.h(): the stock clipboard keyboard was deactivated (smali hook). */
    public static void onClipboardKeyboardDeactivated(Object clipboardKeyboard) {
        detach();
    }

    public static void onKeyboardHolderViewChanged(final View holder, Object keyboardTypeObj, final View newChild) {
        if (holder == null) return;
        int id = holder.getId();
        if (id != BramsThemes.ID_BODY_HOLDER) return;
        boolean clipType = newChild != null && isClipboardKeyboardTypePure(String.valueOf(keyboardTypeObj));
        if (!clipType && newChild != null) {
            try {
                clipType = newChild.findViewById(ID_CLIPBOARD_LIST) != null;
            } catch (Throwable ignore) {
            }
        }
        final boolean isClip = clipType;
        holder.post(new Runnable() {
            @Override
            public void run() {
                try {
                    if (isClip && isEnabled(holder.getContext())) {
                        show(holder);
                    } else {
                        detach();
                    }
                } catch (Throwable ignore) {
                }
            }
        });
    }

    public static void onWindowHidden() {
        detach();
    }

    public static boolean isPanelTag(Object tag) {
        return PANEL_TAG.equals(tag);
    }

    public static void detach() {
        FrameLayout p = sPanelRef != null ? sPanelRef.get() : null;
        sPanelRef = null;
        if (p != null) {
            ViewParent vp = p.getParent();
            if (vp instanceof ViewGroup) ((ViewGroup) vp).removeView(p);
        }
    }

    private static FrameLayout findInputViewHost(View from) {
        View iv = BramsHook.getLastInputView();
        if (iv instanceof FrameLayout && iv.isAttachedToWindow()) return (FrameLayout) iv;
        View cur = from;
        FrameLayout best = null;
        while (cur != null) {
            if (cur instanceof FrameLayout) best = (FrameLayout) cur;
            ViewParent vp = cur.getParent();
            cur = vp instanceof View ? (View) vp : null;
        }
        return best;
    }

    /** Pure geometry: panel rect = keyboard area (header + body) inside the InputView, clamped to the host. */
    static int[] computePanelRectPure(int hostW, int hostH, int areaLeft, int areaTop, int areaW, int areaH) {
        int l = Math.max(0, areaLeft);
        int t = Math.max(0, areaTop);
        int w = areaW > 0 ? Math.min(areaW, Math.max(0, hostW - l)) : hostW;
        int h = areaH > 0 ? Math.min(areaH, Math.max(0, hostH - t)) : 0;
        return new int[]{l, t, w, h};
    }

    private static void show(final View bodyHolder) {
        final FrameLayout host = findInputViewHost(bodyHolder);
        if (host == null) return;
        final Context ctx = host.getContext();
        View area = host.findViewById(BramsThemes.ID_KEYBOARD_AREA);
        if (area == null || area.getHeight() <= 0) area = bodyHolder;
        int[] hl = new int[2];
        int[] al = new int[2];
        host.getLocationInWindow(hl);
        area.getLocationInWindow(al);
        int[] r = computePanelRectPure(host.getWidth(), host.getHeight(),
                al[0] - hl[0], al[1] - hl[1], area.getWidth(), area.getHeight());
        if (r[2] <= 0 || r[3] <= dp(ctx, 120f)) {
            if (sShowRetries++ < 6) {
                host.postDelayed(new Runnable() {
                    @Override public void run() {
                        View body = host.findViewById(BramsThemes.ID_BODY_HOLDER);
                        show(body != null ? body : bodyHolder);
                    }
                }, 50L);
            }
            return;
        }
        sShowRetries = 0;
        detach();
        for (int i = host.getChildCount() - 1; i >= 0; i--) {
            View ch = host.getChildAt(i);
            if (ch != null && PANEL_TAG.equals(ch.getTag())) host.removeViewAt(i);
        }
        SharedPreferences sp = BramsPrefs.get(ctx);
        if (sp != null) sActiveTab = clampTab(sp.getInt(PREF_LAST_TAB, TAB_CLIPBOARD));
        sDark = GBramsSuggestionBar.resolvePalette(ctx).dark;

        PanelRoot panel = new PanelRoot(ctx, sDark ? C_CONTENT_DARK : C_CONTENT_LIGHT);
        panel.setTag(PANEL_TAG);
        panel.setClickable(true);
        panel.setFocusable(false);
        panel.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        if (Build.VERSION.SDK_INT >= 21) panel.setTranslationZ(dp(ctx, 40f));
        FrameLayout.LayoutParams flp = new FrameLayout.LayoutParams(r[2], r[3], Gravity.TOP | Gravity.LEFT);
        flp.leftMargin = r[0];
        flp.topMargin = r[1];
        host.addView(panel, flp);
        panel.bringToFront();
        sPanelRef = new WeakReference<FrameLayout>(panel);
        GBramsToolsUi.ingestSystemPrimaryClipIfNew(ctx);
        render(panel);
    }

    private static int sShowRetries = 0;
    private static boolean sDark = false;

    static int clampTab(int t) {
        return t < TAB_NOTES || t > TAB_SHORTCUTS ? TAB_CLIPBOARD : t;
    }

    private static void selectTab(FrameLayout panel, int tab) {
        sActiveTab = clampTab(tab);
        SharedPreferences sp = BramsPrefs.get(panel.getContext());
        if (sp != null) sp.edit().putInt(PREF_LAST_TAB, sActiveTab).apply();
        render(panel);
    }

    // =========================================================================
    // RENDERING (every colour is painted by our own views: theme engines that clear
    // backgrounds or recolour text inside the InputView cannot make the panel see-through)
    // =========================================================================

    static final int C_TABBAR_LIGHT = 0xFFF5F6F8;
    static final int C_TABBAR_DARK = 0xFF202124;
    static final int C_CONTENT_LIGHT = 0xFFE9EBEE;
    static final int C_CONTENT_DARK = 0xFF121314;
    static final int C_CARD_LIGHT = 0xFFFFFFFF;
    static final int C_CARD_DARK = 0xFF2B2C30;
    static final int C_TEXT_LIGHT = 0xFF202124;
    static final int C_TEXT_DARK = 0xFFE8EAED;
    static final int C_BOTTOM = 0xFF1F2124;
    static final int C_BOTTOM_ICON = 0xFFC4C7CC;

    private static void render(final FrameLayout panel) {
        final Context ctx = panel.getContext();
        final boolean dark = sDark;
        final int text = dark ? C_TEXT_DARK : C_TEXT_LIGHT;
        panel.removeAllViews();

        LinearLayout col = new LinearLayout(ctx);
        col.setOrientation(LinearLayout.VERTICAL);
        panel.addView(col, new FrameLayout.LayoutParams(-1, -1));

        // ---- Tab bar: back arrow + GHI CHÚ / BẢNG NHỚ TẠM / GÕ TẮT
        Block top = new Block(ctx, dark ? C_TABBAR_DARK : C_TABBAR_LIGHT, dark ? 0x33FFFFFF : 0x1F000000);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        col.addView(top, new LinearLayout.LayoutParams(-1, dp(ctx, 48f)));
        IconView back = new IconView(ctx, IconView.BACK, text, 0);
        back.setContentDescription("Quay lại bàn phím");
        back.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { backToKeys(); }
        });
        top.addView(back, new LinearLayout.LayoutParams(dp(ctx, 52f), -1));
        for (int i = 0; i < TAB_LABELS.length; i++) {
            final int tab = i;
            TabCell cell = new TabCell(ctx, TAB_LABELS[i], text, i == sActiveTab);
            cell.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (tab != sActiveTab) selectTab(panel, tab);
                }
            });
            top.addView(cell, new LinearLayout.LayoutParams(0, -1, i == TAB_CLIPBOARD ? 1.35f : 1f));
        }
        View rightPad = new View(ctx);
        top.addView(rightPad, new LinearLayout.LayoutParams(dp(ctx, 8f), 1));

        // ---- Content: scrolling cards + floating buttons
        final FrameLayout body = new FrameLayout(ctx);
        col.addView(body, new LinearLayout.LayoutParams(-1, 0, 1f));
        ScrollView scroll = new ScrollView(ctx);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        body.addView(scroll, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout list = new LinearLayout(ctx);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(dp(ctx, 10f), dp(ctx, 10f), dp(ctx, 10f), dp(ctx, 140f));
        scroll.addView(list, new FrameLayout.LayoutParams(-1, -2));
        int count;
        if (sActiveTab == TAB_NOTES) count = fillNotes(panel, body, list);
        else if (sActiveTab == TAB_SHORTCUTS) count = fillShortcuts(panel, body, list);
        else count = fillClipboard(panel, body, list);
        if (count == 0) {
            LockedText empty = new LockedText(ctx);
            empty.setText(emptyText(sActiveTab));
            empty.paintTextColor(dark ? 0xFF9AA0A6 : 0xFF5F6368);
            empty.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(dp(ctx, 28f), dp(ctx, 30f), dp(ctx, 28f), dp(ctx, 8f));
            list.addView(empty, new LinearLayout.LayoutParams(-1, -2));
        }

        LinearLayout fabs = new LinearLayout(ctx);
        fabs.setOrientation(LinearLayout.VERTICAL);
        fabs.setGravity(Gravity.CENTER_HORIZONTAL);
        FrameLayout.LayoutParams fl = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.RIGHT);
        fl.rightMargin = dp(ctx, 16f);
        fl.bottomMargin = dp(ctx, 12f);
        body.addView(fabs, fl);
        IconView manage = new IconView(ctx, IconView.OPEN_EXTERNAL, ACCENT, dark ? 0xFF3C4043 : 0xFFFFFFFF);
        manage.setContentDescription("Mở trang quản lý");
        manage.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { openManager(ctx, sActiveTab); }
        });
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(dp(ctx, 52f), dp(ctx, 52f));
        mlp.bottomMargin = dp(ctx, 12f);
        fabs.addView(manage, mlp);
        IconView add = new IconView(ctx, IconView.PLUS, 0xFFFFFFFF, ACCENT);
        add.setContentDescription(sActiveTab == TAB_SHORTCUTS ? "Thêm gõ tắt" : "Thêm ghi chú");
        add.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (sActiveTab == TAB_SHORTCUTS) openManager(ctx, TAB_SHORTCUTS);
                else openNoteEditor(ctx, 0L, currentSelectionText());
            }
        });
        fabs.addView(add, new LinearLayout.LayoutParams(dp(ctx, 56f), dp(ctx, 56f)));

        // ---- Bottom bar: hide keyboard (left) + back to keys (right)
        Block bottom = new Block(ctx, C_BOTTOM, 0);
        bottom.setOrientation(LinearLayout.HORIZONTAL);
        bottom.setGravity(Gravity.CENTER_VERTICAL);
        col.addView(bottom, new LinearLayout.LayoutParams(-1, dp(ctx, 46f)));
        IconView hide = new IconView(ctx, IconView.CHEVRON_DOWN, C_BOTTOM_ICON, 0);
        hide.setContentDescription("Ẩn bàn phím");
        hide.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                InputMethodService ims = BramsHook.resolveIms(ctx);
                if (ims != null) {
                    try { ims.requestHideSelf(0); } catch (Throwable ignore) {}
                }
            }
        });
        bottom.addView(hide, new LinearLayout.LayoutParams(dp(ctx, 64f), -1));
        bottom.addView(new View(ctx), new LinearLayout.LayoutParams(0, 1, 1f));
        IconView kb = new IconView(ctx, IconView.KEYBOARD, C_BOTTOM_ICON, 0);
        kb.setContentDescription("Bàn phím");
        kb.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { backToKeys(); }
        });
        bottom.addView(kb, new LinearLayout.LayoutParams(dp(ctx, 64f), -1));
    }

    static String emptyText(int tab) {
        if (tab == TAB_NOTES) return "Chưa có ghi chú. Nhấn + để lưu đoạn văn hay dùng (địa chỉ, số tài khoản, lời chào…).";
        if (tab == TAB_SHORTCUTS) return "Chưa có gõ tắt. Nhấn + để thêm, ví dụ \"dc\" → \"địa chỉ\".";
        return "Bảng nhớ tạm trống. Văn bản bạn sao chép sẽ hiện ở đây.";
    }

    private static int cardFill(int noteColor) {
        if (noteColor > 0 && noteColor < NOTE_COLORS.length) return NOTE_COLORS[noteColor];
        return sDark ? C_CARD_DARK : C_CARD_LIGHT;
    }

    private static int cardText(int noteColor) {
        if (noteColor > 0 && noteColor < NOTE_COLORS.length) return 0xFF202124;
        return sDark ? C_TEXT_DARK : C_TEXT_LIGHT;
    }

    private static int fillNotes(final FrameLayout panel, final FrameLayout body, LinearLayout list) {
        final Context ctx = panel.getContext();
        List<Note> notes = loadNotes(ctx);
        for (final Note n : notes) {
            CardText card = new CardText(ctx, null, n.text, cardFill(n.color), cardText(n.color), sDark);
            card.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { commitText(n.text); }
            });
            card.setOnLongClickListener(new View.OnLongClickListener() {
                @Override public boolean onLongClick(View v) {
                    showSheet(body, n.text, new String[]{"Sửa ghi chú", "Đổi màu", "Xoá"}, true, new SheetAction() {
                        @Override public void run(int which, int color) {
                            if (which == 0) {
                                openNoteEditor(ctx, n.id, null);
                            } else if (which == 1) {
                                saveNotes(ctx, recolorNotePure(loadNotes(ctx), n.id, color));
                                render(panel);
                            } else if (which == 2) {
                                saveNotes(ctx, removeNotePure(loadNotes(ctx), n.id));
                                render(panel);
                            }
                        }
                    });
                    return true;
                }
            });
            list.addView(card, cardLp(ctx));
        }
        return notes.size();
    }

    private static int fillClipboard(final FrameLayout panel, final FrameLayout body, LinearLayout list) {
        final Context ctx = panel.getContext();
        List<GBramsToolsUi.ClipboardEntryItem> items = GBramsToolsUi.queryClipboardEntries(ctx);
        int shown = 0;
        for (final GBramsToolsUi.ClipboardEntryItem it : items) {
            if (it.text == null || it.text.trim().isEmpty()) continue;
            CardText card = new CardText(ctx, it.pinned ? "ĐÃ GHIM" : null, it.text, cardFill(0), cardText(0), sDark);
            card.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { commitText(it.text); }
            });
            card.setOnLongClickListener(new View.OnLongClickListener() {
                @Override public boolean onLongClick(View v) {
                    showSheet(body, it.text, new String[]{"Lưu vào Ghi chú", it.pinned ? "Bỏ ghim" : "Ghim lên đầu", "Xoá"},
                            false, new SheetAction() {
                                @Override public void run(int which, int color) {
                                    if (which == 0) {
                                        saveNotes(ctx, upsertNotePure(loadNotes(ctx), 0L, it.text, 0, System.currentTimeMillis()));
                                        toast(ctx, "Đã lưu vào Ghi chú");
                                    } else if (which == 1) {
                                        GBramsToolsUi.setClipboardEntryPinned(ctx, it.id, !it.pinned);
                                    } else if (which == 2) {
                                        GBramsToolsUi.deleteClipboardEntry(ctx, it.id);
                                    }
                                    render(panel);
                                }
                            });
                    return true;
                }
            });
            list.addView(card, cardLp(ctx));
            shown++;
            if (shown >= 80) break;
        }
        return shown;
    }

    private static int fillShortcuts(final FrameLayout panel, final FrameLayout body, LinearLayout list) {
        final Context ctx = panel.getContext();
        List<GBramsToolsUi.ShortcutEntry> entries = GBramsToolsUi.loadTextShortcutsEntries(ctx);
        int shown = 0;
        for (final GBramsToolsUi.ShortcutEntry e : entries) {
            if (e == null || e.phrase.isEmpty()) continue;
            CardText card = new CardText(ctx, e.shortcut, e.phrase, cardFill(0), cardText(0), sDark);
            card.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { commitText(e.phrase); }
            });
            card.setOnLongClickListener(new View.OnLongClickListener() {
                @Override public boolean onLongClick(View v) {
                    showSheet(body, e.shortcut + " → " + e.phrase, new String[]{"Sửa gõ tắt"}, false, new SheetAction() {
                        @Override public void run(int which, int color) {
                            if (which == 0) openManager(ctx, TAB_SHORTCUTS);
                        }
                    });
                    return true;
                }
            });
            list.addView(card, cardLp(ctx));
            shown++;
        }
        return shown;
    }

    /** Pure: recolour one note in place (keeps order and timestamp). */
    public static List<Note> recolorNotePure(List<Note> notes, long id, int color) {
        ArrayList<Note> out = new ArrayList<Note>();
        if (notes != null) {
            for (Note n : notes) out.add(n.id == id ? new Note(n.id, n.text, color, n.ts) : n);
        }
        return out;
    }

    // =========================================================================
    // IN-PANEL ACTION SHEET (no popup windows: always renders inside the keyboard)
    // =========================================================================

    private interface SheetAction {
        /** which = index of the tapped row (-1 = dismissed); color = chosen note colour for the colour row. */
        void run(int which, int color);
    }

    private static void showSheet(final FrameLayout body, String title, String[] rows, boolean withColors,
                                  final SheetAction action) {
        final Context ctx = body.getContext();
        final boolean dark = sDark;
        final PanelRoot scrim = new PanelRoot(ctx, 0x66000000);
        scrim.setTag(PANEL_TAG);
        scrim.setClickable(true);
        body.addView(scrim, new FrameLayout.LayoutParams(-1, -1));
        scrim.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { body.removeView(scrim); }
        });
        Block sheet = new Block(ctx, dark ? C_TABBAR_DARK : 0xFFFFFFFF, 0);
        sheet.setRadius(dp(ctx, 14f));
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setClickable(true);
        sheet.setPadding(0, dp(ctx, 6f), 0, dp(ctx, 6f));
        FrameLayout.LayoutParams slp = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
        slp.leftMargin = dp(ctx, 10f);
        slp.rightMargin = dp(ctx, 10f);
        slp.bottomMargin = dp(ctx, 10f);
        scrim.addView(sheet, slp);
        int text = dark ? C_TEXT_DARK : C_TEXT_LIGHT;
        LockedText head = new LockedText(ctx);
        head.setText(previewTextPure(title, 120));
        head.paintTextColor(dark ? 0xFF9AA0A6 : 0xFF5F6368);
        head.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        head.setMaxLines(2);
        head.setEllipsize(TextUtils.TruncateAt.END);
        head.setPadding(dp(ctx, 18f), dp(ctx, 8f), dp(ctx, 18f), dp(ctx, 6f));
        sheet.addView(head, new LinearLayout.LayoutParams(-1, -2));
        for (int i = 0; i < rows.length; i++) {
            final int which = i;
            if (withColors && i == 1) {
                LinearLayout dots = new LinearLayout(ctx);
                dots.setOrientation(LinearLayout.HORIZONTAL);
                dots.setGravity(Gravity.CENTER_VERTICAL);
                dots.setPadding(dp(ctx, 18f), 0, dp(ctx, 18f), 0);
                for (int c = 0; c < NOTE_COLORS.length; c++) {
                    final int color = c;
                    IconView dot = new IconView(ctx, IconView.DOT, dark ? 0x55FFFFFF : 0x33000000,
                            c == 0 ? (dark ? C_CARD_DARK : 0xFFFFFFFF) : NOTE_COLORS[c]);
                    dot.setContentDescription(NOTE_COLOR_NAMES[c]);
                    dot.setOnClickListener(new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            body.removeView(scrim);
                            action.run(which, color);
                        }
                    });
                    LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(dp(ctx, 40f), dp(ctx, 40f));
                    dlp.rightMargin = dp(ctx, 10f);
                    dots.addView(dot, dlp);
                }
                sheet.addView(dots, new LinearLayout.LayoutParams(-1, dp(ctx, 52f)));
                continue;
            }
            LockedText row = new LockedText(ctx);
            row.setText(rows[i]);
            boolean danger = "Xoá".equals(rows[i]);
            row.paintTextColor(danger ? 0xFFD93025 : text);
            row.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(ctx, 18f), 0, dp(ctx, 18f), 0);
            row.setClickable(true);
            row.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    body.removeView(scrim);
                    action.run(which, 0);
                }
            });
            sheet.addView(row, new LinearLayout.LayoutParams(-1, dp(ctx, 48f)));
        }
    }

    private static void toast(Context ctx, String msg) {
        try {
            Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show();
        } catch (Throwable ignore) {
        }
    }

    // =========================================================================
    // ACTIONS
    // =========================================================================

    private static void commitText(String text) {
        if (text == null || text.isEmpty()) return;
        View iv = BramsHook.getLastInputView();
        InputMethodService ims = iv != null ? BramsHook.resolveIms(iv.getContext()) : null;
        InputConnection ic = ims != null ? GBramsEnginePrefs.resolveActiveInputConnection(ims) : null;
        if (ic == null) return;
        try {
            ic.beginBatchEdit();
            try {
                ic.finishComposingText();
                ic.commitText(text, 1);
            } finally {
                ic.endBatchEdit();
            }
        } catch (Throwable ignore) {
        }
    }

    private static String currentSelectionText() {
        try {
            View iv = BramsHook.getLastInputView();
            InputMethodService ims = iv != null ? BramsHook.resolveIms(iv.getContext()) : null;
            InputConnection ic = ims != null ? GBramsEnginePrefs.resolveActiveInputConnection(ims) : null;
            CharSequence sel = ic != null ? ic.getSelectedText(0) : null;
            return sel != null ? sel.toString() : null;
        } catch (Throwable ignore) {
            return null;
        }
    }

    /** Stock clipboard header back key: SWITCH_KEYBOARD (-10004) with payload "prime". */
    static final int KEYCODE_SWITCH_KEYBOARD = -10004;
    static final String PRIME_KEYBOARD = "prime";
    /** View id of that back softkey in the stock clipboard header (used only as a fallback). */
    static final int ID_CLIPBOARD_BACK_KEY = 0x7f0b0cc4;

    /** Returns to the letter keyboard exactly like the stock clipboard's back key. */
    static void backToKeys() {
        View iv = BramsHook.getLastInputView();
        detach();
        if (dispatchSwitchToPrime()) return;
        if (!(iv instanceof ViewGroup)) return;
        View target = iv.findViewById(ID_CLIPBOARD_BACK_KEY);
        if (target == null || target.getWidth() <= 0) return;
        final ViewGroup root = (ViewGroup) iv;
        int[] rl = new int[2];
        int[] tl = new int[2];
        root.getLocationInWindow(rl);
        target.getLocationInWindow(tl);
        final float x = tl[0] - rl[0] + target.getWidth() / 2f;
        final float y = tl[1] - rl[1] + target.getHeight() / 2f;
        final long down = SystemClock.uptimeMillis();
        try {
            MotionEvent ev = MotionEvent.obtain(down, down, MotionEvent.ACTION_DOWN, x, y, 0);
            root.dispatchTouchEvent(ev);
            ev.recycle();
        } catch (Throwable ignore) {
        }
        root.postDelayed(new Runnable() {
            @Override public void run() {
                try {
                    long now = SystemClock.uptimeMillis();
                    MotionEvent ev = MotionEvent.obtain(down, now, MotionEvent.ACTION_UP, x, y, 0);
                    root.dispatchTouchEvent(ev);
                    ev.recycle();
                } catch (Throwable ignore) {
                }
            }
        }, 45L);
    }

    /** keyboard.A (IKeyboardDelegate).N(Event.e(SWITCH_KEYBOARD, "prime")) via reflection on the live clipboard keyboard. */
    private static boolean dispatchSwitchToPrime() {
        Object kb = sClipKeyboardRef != null ? sClipKeyboardRef.get() : null;
        if (kb == null) return false;
        try {
            java.lang.reflect.Field fA = null;
            for (Class<?> c = kb.getClass(); c != null && fA == null; c = c.getSuperclass()) {
                try {
                    fA = c.getDeclaredField("A");
                } catch (NoSuchFieldException ignore) {
                }
            }
            if (fA == null) return false;
            fA.setAccessible(true);
            Object delegate = fA.get(kb);
            if (delegate == null) return false;
            ClassLoader cl = kb.getClass().getClassLoader();
            Class<?> evCls = Class.forName("ohe", false, cl);
            java.lang.reflect.Method mk = evCls.getDeclaredMethod("e", int.class, Object.class);
            mk.setAccessible(true);
            Object ev = mk.invoke(null, KEYCODE_SWITCH_KEYBOARD, PRIME_KEYBOARD);
            java.lang.reflect.Method send = null;
            for (Class<?> c = delegate.getClass(); c != null && send == null; c = c.getSuperclass()) {
                for (java.lang.reflect.Method m : c.getDeclaredMethods()) {
                    Class<?>[] pt = m.getParameterTypes();
                    if ("N".equals(m.getName()) && pt.length == 1 && pt[0] == evCls) {
                        send = m;
                        break;
                    }
                }
            }
            if (send == null) {
                Class<?> ifc = Class.forName("pkz", false, cl);
                send = ifc.getMethod("N", evCls);
            }
            send.setAccessible(true);
            send.invoke(delegate, ev);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    // =========================================================================
    // SELF-PAINTED VIEWS
    // =========================================================================

    /** FrameLayout that paints its own fill in draw(): survives setBackground(null) from theme engines. */
    static final class PanelRoot extends FrameLayout {
        private final int fill;
        private boolean ready;

        PanelRoot(Context ctx, int fill) {
            super(ctx);
            this.fill = fill;
            setWillNotDraw(false);
            ready = true;
        }

        @Override public void draw(android.graphics.Canvas canvas) {
            canvas.drawColor(fill);
            super.draw(canvas);
        }

        @Override public void setAlpha(float alpha) {
            if (!ready) super.setAlpha(alpha);
        }
    }

    /** LinearLayout with a self-painted fill, optional bottom hairline and corner radius. */
    static final class Block extends LinearLayout {
        private final android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final int fill;
        private final int line;
        private float radius;

        Block(Context ctx, int fill, int line) {
            super(ctx);
            this.fill = fill;
            this.line = line;
            setWillNotDraw(false);
        }

        void setRadius(float r) {
            radius = r;
        }

        @Override public void draw(android.graphics.Canvas c) {
            paint.setStyle(android.graphics.Paint.Style.FILL);
            paint.setColor(fill);
            if (radius > 0f) {
                c.drawRoundRect(0f, 0f, getWidth(), getHeight(), radius, radius, paint);
            } else {
                c.drawRect(0f, 0f, getWidth(), getHeight(), paint);
            }
            if ((line >>> 24) != 0) {
                paint.setColor(line);
                float h = Math.max(1f, getResources().getDisplayMetrics().density * 0.7f);
                c.drawRect(0f, getHeight() - h, getWidth(), getHeight(), paint);
            }
            super.draw(c);
        }
    }

    /** TextView whose colour can only be changed by the panel itself. */
    static class LockedText extends TextView {
        private boolean ready;
        private boolean own;

        LockedText(Context ctx) {
            super(ctx);
            ready = true;
            setIncludeFontPadding(false);
        }

        void paintTextColor(int c) {
            own = true;
            super.setTextColor(c);
            own = false;
        }

        @Override public void setTextColor(int color) {
            if (!ready || own) super.setTextColor(color);
        }

        @Override public void setTextColor(android.content.res.ColorStateList colors) {
            if (!ready || own) super.setTextColor(colors);
        }
    }

    /** Tab label with the blue underline of the selected tab. */
    static final class TabCell extends LockedText {
        private final android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final boolean selected;

        TabCell(Context ctx, String label, int color, boolean selected) {
            super(ctx);
            this.selected = selected;
            setText(label);
            paintTextColor(selected ? color : ((color & 0x00FFFFFF) | 0xB3000000));
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
            setTypeface(Typeface.create("sans-serif", selected ? Typeface.BOLD : Typeface.NORMAL));
            setSingleLine(true);
            setEllipsize(TextUtils.TruncateAt.END);
            setGravity(Gravity.CENTER);
            setPadding(dp(ctx, 4f), 0, dp(ctx, 4f), 0);
            setClickable(true);
            if (Build.VERSION.SDK_INT >= 26) {
                setEllipsize(null);
                setAutoSizeTextTypeUniformWithConfiguration(10, 15, 1, TypedValue.COMPLEX_UNIT_SP);
            }
        }

        @Override protected void onDraw(android.graphics.Canvas c) {
            super.onDraw(c);
            if (selected) {
                paint.setColor(ACCENT);
                float h = 3f * getResources().getDisplayMetrics().density;
                c.drawRect(0f, getHeight() - h, getWidth(), getHeight(), paint);
            }
        }
    }

    /** Full-width rounded card with soft shadow, optional small label line above the text. */
    static final class CardText extends LockedText {
        private final android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final int fill;
        private final boolean dark;

        CardText(Context ctx, String label, String text, int fill, int textColor, boolean dark) {
            super(ctx);
            this.fill = fill;
            this.dark = dark;
            String body = previewTextPure(text, 500);
            if (label != null && !label.isEmpty()) {
                android.text.SpannableStringBuilder sb = new android.text.SpannableStringBuilder();
                sb.append(label);
                sb.setSpan(new android.text.style.StyleSpan(Typeface.BOLD), 0, label.length(), 0);
                sb.setSpan(new android.text.style.RelativeSizeSpan(0.78f), 0, label.length(), 0);
                sb.setSpan(new android.text.style.ForegroundColorSpan(ACCENT), 0, label.length(), 0);
                sb.append('\n').append(body);
                setText(sb);
            } else {
                setText(body);
            }
            paintTextColor(textColor);
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f);
            setLineSpacing(dp(ctx, 2f), 1f);
            setMaxLines(3);
            setEllipsize(TextUtils.TruncateAt.END);
            setMinHeight(dp(ctx, 54f));
            setGravity(Gravity.CENTER_VERTICAL | Gravity.LEFT);
            setPadding(dp(ctx, 18f), dp(ctx, 14f), dp(ctx, 18f), dp(ctx, 14f));
            setClickable(true);
            setLongClickable(true);
            setWillNotDraw(false);
        }

        @Override protected void onDraw(android.graphics.Canvas c) {
            float d = getResources().getDisplayMetrics().density;
            float r = 5f * d;
            paint.setStyle(android.graphics.Paint.Style.FILL);
            if (!dark) {
                paint.setColor(0x14000000);
                c.drawRoundRect(0f, 1.2f * d, getWidth(), getHeight(), r, r, paint);
            }
            paint.setColor(isPressed() ? blend(fill, dark ? 0xFFFFFFFF : 0xFF000000, 0.08f) : fill);
            c.drawRoundRect(0f, 0f, getWidth(), getHeight() - (dark ? 0f : 1.2f * d), r, r, paint);
            super.onDraw(c);
        }

        @Override protected void drawableStateChanged() {
            super.drawableStateChanged();
            invalidate();
        }
    }

    /** Vector-style icons drawn with Canvas (no glyph or font dependency). */
    static final class IconView extends View {
        static final int BACK = 1;
        static final int CHEVRON_DOWN = 2;
        static final int KEYBOARD = 3;
        static final int OPEN_EXTERNAL = 4;
        static final int PLUS = 5;
        static final int DOT = 6;

        private final android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.Path path = new android.graphics.Path();
        private final int kind;
        private final int ink;
        private final int circle;

        IconView(Context ctx, int kind, int ink, int circleFill) {
            super(ctx);
            this.kind = kind;
            this.ink = ink;
            this.circle = circleFill;
            setClickable(true);
            setWillNotDraw(false);
            if (circleFill != 0 && Build.VERSION.SDK_INT >= 21 && kind != DOT) {
                setLayerType(View.LAYER_TYPE_SOFTWARE, null);
            }
        }

        @Override protected void drawableStateChanged() {
            super.drawableStateChanged();
            invalidate();
        }

        @Override protected void onDraw(android.graphics.Canvas c) {
            float d = getResources().getDisplayMetrics().density;
            float w = getWidth();
            float h = getHeight();
            float cx = w / 2f;
            float cy = h / 2f;
            if (circle != 0) {
                float rad = Math.min(w, h) / 2f - (kind == DOT ? 2f * d : 4f * d);
                paint.setStyle(android.graphics.Paint.Style.FILL);
                paint.setColor(circle);
                if (kind != DOT) paint.setShadowLayer(3.5f * d, 0f, 1.5f * d, 0x40000000);
                c.drawCircle(cx, cy, rad, paint);
                paint.clearShadowLayer();
                if (kind == DOT) {
                    paint.setStyle(android.graphics.Paint.Style.STROKE);
                    paint.setStrokeWidth(1.2f * d);
                    paint.setColor(ink);
                    c.drawCircle(cx, cy, rad, paint);
                    return;
                }
            } else if (isPressed()) {
                paint.setStyle(android.graphics.Paint.Style.FILL);
                paint.setColor((ink & 0x00FFFFFF) | 0x22000000);
                c.drawCircle(cx, cy, Math.min(w, h) / 2f - 4f * d, paint);
            }
            paint.setStyle(android.graphics.Paint.Style.STROKE);
            paint.setStrokeCap(android.graphics.Paint.Cap.ROUND);
            paint.setStrokeJoin(android.graphics.Paint.Join.ROUND);
            paint.setStrokeWidth(2.1f * d);
            paint.setColor(ink);
            float s = 9f * d;
            path.reset();
            switch (kind) {
                case BACK:
                    path.moveTo(cx + s, cy);
                    path.lineTo(cx - s, cy);
                    path.moveTo(cx - s + 6.5f * d, cy - 6.5f * d);
                    path.lineTo(cx - s, cy);
                    path.lineTo(cx - s + 6.5f * d, cy + 6.5f * d);
                    break;
                case CHEVRON_DOWN:
                    path.moveTo(cx - s, cy - 4f * d);
                    path.lineTo(cx, cy + 5f * d);
                    path.lineTo(cx + s, cy - 4f * d);
                    break;
                case KEYBOARD: {
                    float kw = 12f * d;
                    float kh = 8f * d;
                    paint.setStrokeWidth(1.8f * d);
                    c.drawRoundRect(cx - kw, cy - kh, cx + kw, cy + kh, 2.5f * d, 2.5f * d, paint);
                    paint.setStyle(android.graphics.Paint.Style.FILL);
                    float step = 4.6f * d;
                    float dot = 1.1f * d;
                    for (int row = 0; row < 2; row++) {
                        for (int k = 0; k < 5; k++) {
                            c.drawCircle(cx - 2f * step + k * step, cy - 3.6f * d + row * 3.8f * d, dot, paint);
                        }
                    }
                    paint.setStyle(android.graphics.Paint.Style.STROKE);
                    c.drawLine(cx - 5f * d, cy + 4.6f * d, cx + 5f * d, cy + 4.6f * d, paint);
                    return;
                }
                case OPEN_EXTERNAL: {
                    float b = 8f * d;
                    path.moveTo(cx - 1f * d, cy - b);
                    path.lineTo(cx - b, cy - b);
                    path.lineTo(cx - b, cy + b);
                    path.lineTo(cx + b, cy + b);
                    path.lineTo(cx + b, cy + 1f * d);
                    path.moveTo(cx + 2.5f * d, cy - b - 0.5f * d);
                    path.lineTo(cx + b + 0.5f * d, cy - b - 0.5f * d);
                    path.lineTo(cx + b + 0.5f * d, cy - 2.5f * d);
                    path.moveTo(cx + b + 0.5f * d, cy - b - 0.5f * d);
                    path.lineTo(cx, cy);
                    break;
                }
                case PLUS:
                    paint.setStrokeWidth(2.6f * d);
                    path.moveTo(cx - s, cy);
                    path.lineTo(cx + s, cy);
                    path.moveTo(cx, cy - s);
                    path.lineTo(cx, cy + s);
                    break;
                default:
                    return;
            }
            c.drawPath(path, paint);
        }
    }

    private static int blend(int a, int b, float t) {
        int ar = (a >> 16) & 0xFF, ag = (a >> 8) & 0xFF, ab = a & 0xFF;
        int br = (b >> 16) & 0xFF, bg = (b >> 8) & 0xFF, bb = b & 0xFF;
        return 0xFF000000 | (Math.round(ar + (br - ar) * t) << 16) | (Math.round(ag + (bg - ag) * t) << 8)
                | Math.round(ab + (bb - ab) * t);
    }

    private static LinearLayout.LayoutParams cardLp(Context ctx) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = dp(ctx, 10f);
        return lp;
    }

    private static int dp(Context ctx, float v) {
        float d = (ctx != null && ctx.getResources() != null) ? ctx.getResources().getDisplayMetrics().density : 2.75f;
        return Math.round(v * d);
    }


    private static void openManager(Context ctx, int tab) {
        try {
            Intent it = new Intent(ctx, BramsSettingsActivity.class);
            it.putExtra("section", "typing");
            it.putExtra("gbrams_open_route", tab == TAB_SHORTCUTS ? "dict" : (tab == TAB_NOTES ? "notes" : "clipboard"));
            it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            ctx.startActivity(it);
        } catch (Throwable ignore) {
        }
    }

    private static void openNoteEditor(Context ctx, long id, String prefill) {
        try {
            Intent it = new Intent(ctx, BramsSettingsActivity.class);
            it.putExtra("section", "typing");
            it.putExtra("gbrams_open_route", "note_edit:" + id);
            if (prefill != null && !prefill.isEmpty()) it.putExtra("gbrams_note_prefill", prefill);
            it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            ctx.startActivity(it);
        } catch (Throwable ignore) {
        }
    }

    /** Note editor dialog, shown inside the settings activity so the keyboard can type into it. */
    public static void showNoteEditorDialog(final Activity act, final long id, String prefill, final Runnable onSaved) {
        if (act == null) return;
        final Note existing = id > 0 ? findNote(act, id) : null;
        final int[] color = {existing != null ? existing.color : 0};
        LinearLayout box = new LinearLayout(act);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(act, 20f);
        box.setPadding(pad, dp(act, 8f), pad, 0);
        final EditText et = new EditText(act);
        et.setMinLines(3);
        et.setGravity(Gravity.TOP | Gravity.LEFT);
        et.setHint("Nội dung ghi chú");
        String init = existing != null ? existing.text : (prefill != null ? prefill : "");
        et.setText(init);
        et.setSelection(et.getText().length());
        box.addView(et, new LinearLayout.LayoutParams(-1, -2));
        final LinearLayout colors = new LinearLayout(act);
        colors.setOrientation(LinearLayout.HORIZONTAL);
        colors.setPadding(0, dp(act, 10f), 0, 0);
        box.addView(colors, new LinearLayout.LayoutParams(-1, -2));
        final Runnable[] paint = new Runnable[1];
        paint[0] = new Runnable() {
            @Override public void run() {
                colors.removeAllViews();
                for (int i = 0; i < NOTE_COLORS.length; i++) {
                    final int idx = i;
                    View dot = new View(act);
                    GradientDrawable gd = new GradientDrawable();
                    gd.setShape(GradientDrawable.OVAL);
                    gd.setColor(i == 0 ? 0xFFFFFFFF : NOTE_COLORS[i]);
                    gd.setStroke(dp(act, idx == color[0] ? 3f : 1f), idx == color[0] ? ACCENT : 0x55000000);
                    dot.setBackground(gd);
                    dot.setContentDescription(NOTE_COLOR_NAMES[i]);
                    dot.setOnClickListener(new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            color[0] = idx;
                            paint[0].run();
                        }
                    });
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(act, 30f), dp(act, 30f));
                    lp.rightMargin = dp(act, 12f);
                    colors.addView(dot, lp);
                }
            }
        };
        paint[0].run();
        AlertDialog.Builder b = new AlertDialog.Builder(act);
        b.setTitle(existing != null ? "Sửa ghi chú" : "Ghi chú mới");
        b.setView(box);
        b.setPositiveButton("Lưu", new DialogInterface.OnClickListener() {
            @Override public void onClick(DialogInterface d, int w) {
                String t = et.getText() != null ? et.getText().toString() : "";
                if (t.trim().isEmpty()) return;
                saveNotes(act, upsertNotePure(loadNotes(act), id, t, color[0], System.currentTimeMillis()));
                Toast.makeText(act, "Đã lưu ghi chú — mở Bảng nhớ tạm › Ghi chú để chèn", Toast.LENGTH_SHORT).show();
                if (onSaved != null) onSaved.run();
            }
        });
        if (existing != null) {
            b.setNeutralButton("Xoá", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int w) {
                    saveNotes(act, removeNotePure(loadNotes(act), id));
                    if (onSaved != null) onSaved.run();
                }
            });
        }
        b.setNegativeButton("Huỷ", null);
        AlertDialog dlg = b.create();
        dlg.show();
        et.requestFocus();
    }

}
