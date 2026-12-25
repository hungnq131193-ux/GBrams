package com.bramsgboard.mod;

import android.app.Dialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Process;
import android.os.SystemClock;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import com.liquidglass.kb.LiquidBridge;
import com.liquidglass.kb.Prefs;
import com.liquidglass.kb.WaveGlass;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Unified Apple HIG Appearance Settings for the Liquid Glass engine in Tab 1 ("Giao diện").
 * Uses the exact same AppleHigUi Inset Grouped design language as all other GBrams tabs,
 * pins a full 4/5-row interactive Liquid Glass keyboard preview at the top, and provides a
 * native Apple HIG sub-page for long-press quick-edit key mappings (zero external Activities).
 */
public final class LiquidThemesUi {
    private static final int MATCH = -1;
    private static final int WRAP = -2;

    /** Exact 8 fine-tune sliders from com.liquidglass.kb.Prefs. */
    public static final String[] GLASS_SLIDERS = {
        Prefs.REFRACTION,
        Prefs.THICKNESS,
        Prefs.DEPTH,
        Prefs.DISPERSION,
        Prefs.FROST,
        Prefs.TINT,
        Prefs.EDGE,
        Prefs.JELLY
    };

    private static final String DEFAULT_LONG_EDIT_MAP = "a=1,c=4,x=3,v=5,z=2,y=6";
    private static final String[] ACTION_NAMES_VI = {
        "Không gán",
        "Chọn tất cả (Select All)",
        "Hoàn tác (Undo)",
        "Cắt (Cut)",
        "Sao chép (Copy)",
        "Dán (Paste)",
        "Làm lại (Redo)"
    };

    private LiquidThemesUi() {}

    /** Exact default values matching com.liquidglass.kb.Prefs.defInt(String). */
    public static int defaultSliderValue(String key) {
        if (Prefs.REFRACTION.equals(key)) return 70;
        if (Prefs.THICKNESS.equals(key)) return 53;
        if (Prefs.DEPTH.equals(key)) return 15;
        if (Prefs.DISPERSION.equals(key)) return 40;
        if (Prefs.FROST.equals(key)) return 45;
        if (Prefs.TINT.equals(key)) return 70;
        if (Prefs.EDGE.equals(key)) return 60;
        if (Prefs.JELLY.equals(key)) return 70;
        if (Prefs.STRENGTH.equals(key)) return 60;
        if (Prefs.STYLE.equals(key) || Prefs.AI_BACKEND.equals(key)) return 0;
        return 50;
    }

    /** Creates animated 5-blob backdrop so live glass keys refract real colors. */
    public static LiquidBlobBackdrop createBlobBackdrop(Context ctx, boolean dark) {
        int baseBg = dark ? 0xFF0B0D12 : 0xFFF1F3F7;
        return new LiquidBlobBackdrop(ctx, dark, baseBg);
    }

    public static void populateLiquidTab(final BramsSettingsActivity act, final LinearLayout host) {
        populateLiquidTab(act, host, act.prepareStickyTop());
    }

    public static Runnable populateLiquidTab(
            final BramsSettingsActivity act, final LinearLayout host, final LinearLayout sticky) {
        final Context ctx = act;
        final AppleHigUi.HigPalette p = act.hig;
        final boolean dark = p.dark;
        final float dp = p.dp;
        final SharedPreferences sp = Prefs.get(ctx);

        // 0. Pinned Full-Keyboard Interactive Liquid Glass Preview in Sticky Top Dock
        LinearLayout previewOuter = new LinearLayout(ctx);
        previewOuter.setOrientation(LinearLayout.VERTICAL);
        previewOuter.setPadding(p.px(16f), p.px(2f), p.px(16f), p.px(8f));

        LinearLayout previewCard = AppleHigUi.createInsetCard(p);
        previewCard.setPadding(p.px(8f), p.px(8f), p.px(8f), p.px(7f));
        final LiquidGlassRgbPreviewView preview = new LiquidGlassRgbPreviewView(ctx, dark, dp);
        final int initH = p.px(GBramsEnginePrefs.getBool(ctx, GBramsEnginePrefs.KEY_NUMBER_ROW, false) ? 190f : 168f);
        previewCard.addView(preview, new LinearLayout.LayoutParams(MATCH, initH));

        final TextView previewMeta = AppleHigUi.label(ctx, "", 11.5f, p.secondaryLabel, 0);
        previewMeta.setSingleLine(true);
        previewMeta.setGravity(Gravity.CENTER);
        previewMeta.setPadding(0, p.px(6f), 0, p.px(1f));
        previewCard.addView(previewMeta, new LinearLayout.LayoutParams(MATCH, WRAP));
        previewOuter.addView(previewCard, new LinearLayout.LayoutParams(MATCH, WRAP));
        sticky.addView(previewOuter, new LinearLayout.LayoutParams(MATCH, WRAP));

        final Runnable syncPreview = new Runnable() {
            @Override
            public void run() {
                act.setLiquidBackdropActive(true);
                int wantH = p.px(GBramsEnginePrefs.getBool(ctx, GBramsEnginePrefs.KEY_NUMBER_ROW, false) ? 190f : 168f);
                if (preview.getLayoutParams() != null && preview.getLayoutParams().height != wantH) {
                    preview.getLayoutParams().height = wantH;
                    preview.requestLayout();
                }
                previewMeta.setText("Xem trước bàn phím đầy đủ  ·  Kính lỏng");
                preview.wakePreview();
            }
        };
        syncPreview.run();

        // 1. HIỆU ỨNG KÍNH LỎNG (Apple HIG Inset Grouped Card)
        AppleHigUi.addSectionHeader(p, host, "Hiệu ứng kính lỏng");
        LinearLayout lookCard = AppleHigUi.createInsetCard(p);

        AppleHigUi.addSwitchRow(
                p, lookCard, AppleHigUi.IOS_BLUE, AppleHigUi.ICON_PALETTE,
                "Bàn phím kính lỏng",
                "Khung bàn phím, nắp phím và cửa sổ nổi trở thành thấu kính trong suốt",
                Prefs.b(ctx, Prefs.GLASS_ON),
                new AppleHigUi.ToggleListener() {
                    @Override
                    public void onToggle(boolean checked) {
                        if (sp != null) sp.edit().putBoolean(Prefs.GLASS_ON, checked).apply();
                        BramsThemes.setLiquidGlassToggleSaved(ctx, checked);
                        syncPreview.run();
                    }
                });

        boolean honorAvail = LiquidBridge.isHonorAvailable();
        if (honorAvail) {
            AppleHigUi.addSwitchRow(
                    p, lookCard, AppleHigUi.IOS_TEAL, AppleHigUi.ICON_SUN,
                    "Theo độ trong suốt hệ thống",
                    "Hiện tại: " + LiquidBridge.describeSystemGlass(ctx),
                    Prefs.b(ctx, Prefs.FOLLOW_SYSTEM),
                    liqToggle(sp, Prefs.FOLLOW_SYSTEM, syncPreview));
            AppleHigUi.addSwitchRow(
                    p, lookCard, AppleHigUi.IOS_INDIGO, AppleHigUi.ICON_FONT,
                    "Nhãn phím thích ứng",
                    "Tự đổi chữ sáng / tối theo nền ứng dụng phía sau",
                    Prefs.b(ctx, Prefs.ADAPT_COLOR),
                    liqToggle(sp, Prefs.ADAPT_COLOR, syncPreview));
            AppleHigUi.addSwitchRow(
                    p, lookCard, AppleHigUi.IOS_CYAN, AppleHigUi.ICON_SPARKLE,
                    "Làm mờ cửa sổ nền",
                    "Làm mờ nền phía sau theo đường viền kính",
                    Prefs.b(ctx, Prefs.WINDOW_BLUR),
                    liqToggle(sp, Prefs.WINDOW_BLUR, syncPreview));
        }

        AppleHigUi.addSwitchRow(
                p, lookCard, AppleHigUi.IOS_CYAN, AppleHigUi.ICON_KEYBOARD,
                "Phím kính nổi",
                "Mỗi nắp phím là một thấu kính khúc xạ độc lập",
                Prefs.b(ctx, Prefs.KEY_GLASS),
                liqToggle(sp, Prefs.KEY_GLASS, syncPreview));

        AppleHigUi.addSwitchRow(
                p, lookCard, AppleHigUi.IOS_PURPLE, AppleHigUi.ICON_SPARKLE,
                "Cửa sổ nổi bằng kính",
                "Áp dụng hiệu ứng kính cho popup phím nhấn và bảng chọn dấu",
                Prefs.b(ctx, Prefs.POPUP_GLASS),
                liqToggle(sp, Prefs.POPUP_GLASS, syncPreview));

        if (!honorAvail) {
            AppleHigUi.addSwitchRow(
                    p, lookCard, AppleHigUi.IOS_BLUE, AppleHigUi.ICON_PALETTE,
                    "Nền sóng dưới phím",
                    "Sóng trôi dưới phím kính (Android 13 trở lên), tự nghỉ sau 30 giây không gõ. Tắt để dùng nền làm mờ",
                    WaveGlass.isOn(ctx),
                    liqToggle(sp, WaveGlass.PREF, new Runnable() {
                        @Override
                        public void run() {
                            WaveGlass.refresh();
                            syncPreview.run();
                        }
                    }));
        }

        if (honorAvail || Prefs.b(ctx, Prefs.UNIVERSAL)) {
            AppleHigUi.addSwitchRow(
                    p, lookCard, AppleHigUi.IOS_ORANGE, AppleHigUi.ICON_MAGIC,
                    "Tương thích kính phổ quát",
                    "Vẽ kính như trên máy ngoài MagicOS, có nền sóng (tự khởi động lại bàn phím)",
                    Prefs.b(ctx, Prefs.UNIVERSAL),
                    new AppleHigUi.ToggleListener() {
                        @Override
                        public void onToggle(boolean checked) {
                            if (sp != null) sp.edit().putBoolean(Prefs.UNIVERSAL, checked).commit();
                            host.postDelayed(new Runnable() {
                                @Override
                                public void run() {
                                    Process.killProcess(Process.myPid());
                                }
                            }, 400L);
                        }
                    });
        }

        AppleHigUi.addSliderRow(
                p, lookCard, AppleHigUi.IOS_ORANGE, AppleHigUi.ICON_FONT,
                "Cỡ chữ trên phím", "%", 75, 130, BramsThemes.getLegendScalePct(ctx), null,
                new AppleHigUi.SliderListener() {
                    @Override
                    public void onProgress(int value, boolean fromUser) {
                        if (fromUser) {
                            BramsThemes.previewIntPref(BramsThemes.PREF_LEGEND_SCALE, value);
                            syncPreview.run();
                        }
                    }

                    @Override
                    public void onStop(int value) {
                        BramsThemes.setLegendScalePct(ctx, value);
                        act.onCrossTabAppearanceMutated();
                        syncPreview.run();
                    }
                });

        AppleHigUi.addSwitchRow(
                p, lookCard, AppleHigUi.IOS_INDIGO, AppleHigUi.ICON_FONT,
                "Phông chữ hệ thống",
                "Dùng phông chữ mặc định của thiết bị cho ký tự trên phím",
                GBramsEnginePrefs.isSystemFontUnified(ctx),
                new AppleHigUi.ToggleListener() {
                    @Override
                    public void onToggle(boolean checked) {
                        GBramsEnginePrefs.setSystemFontUnified(ctx, checked);
                        act.onSearchToggleMutated();
                        syncPreview.run();
                    }
                });

        AppleHigUi.addSwitchRow(
                p, lookCard, AppleHigUi.IOS_GRAY, AppleHigUi.ICON_KEYBOARD,
                "Phím trống",
                "Ẩn toàn bộ chữ, số, ký hiệu và biểu tượng trên phím",
                BramsThemes.isBlankKeys(ctx),
                new AppleHigUi.ToggleListener() {
                    @Override
                    public void onToggle(boolean checked) {
                        BramsThemes.setBlankKeys(ctx, checked);
                        act.onSearchToggleMutated();
                        syncPreview.run();
                    }
                });

        AppleHigUi.addNavigationRow(
                p, lookCard, AppleHigUi.IOS_INDIGO, AppleHigUi.ICON_SLIDERS,
                "Tinh chỉnh thông số thấu kính",
                "Khúc xạ, độ dày, tán sắc, độ mờ sương, màu nhuộm & độ lún",
                "8 thanh trượt",
                new Runnable() {
                    @Override
                    public void run() {
                        act.openSubPage("Giao diện", "Tinh chỉnh thấu kính", new BramsSettingsActivity.SubPageBuilder() {
                            @Override
                            public void populate(BramsSettingsActivity a, LinearLayout subHost) {
                                populateFineTuneGlassSubPage(a, subHost);
                            }
                        });
                    }
                });

        AppleHigUi.mountInsetCard(p, host, lookCard);

        // 2. TIỆN ÍCH MẶT KÍNH & PHÍM TẮT NHẤN GIỮ (Unified Apple HIG Card)
        AppleHigUi.addSectionHeader(p, host, "Tiện ích mặt kính");
        LinearLayout extraCard = AppleHigUi.createInsetCard(p);

        AppleHigUi.addSwitchRow(
                p, extraCard, AppleHigUi.IOS_GRAY, AppleHigUi.ICON_KEYBOARD,
                "Thanh dấu cách gọn",
                "Ẩn nhãn tên ngôn ngữ trên phím cách",
                Prefs.b(ctx, Prefs.HIDE_SPACE_LABEL),
                liqToggle(sp, Prefs.HIDE_SPACE_LABEL, syncPreview));

        AppleHigUi.addSwitchRow(
                p, extraCard, AppleHigUi.IOS_BLUE, AppleHigUi.ICON_HAND_TAP,
                "Phím tắt nhấn giữ (A/C/X/V/Z/Y)",
                "Nhấn giữ phím chữ để Chọn hết, Sao chép, Cắt, Dán, Hoàn tác, Làm lại",
                Prefs.b(ctx, Prefs.LONG_EDIT),
                liqToggle(sp, Prefs.LONG_EDIT, null));

        AppleHigUi.addNavigationRow(
                p, extraCard, AppleHigUi.IOS_PURPLE, AppleHigUi.ICON_SLIDERS,
                "Sơ đồ phím tắt nhấn giữ",
                "Tuỳ chỉnh phím chữ gán cho từng thao tác chỉnh sửa",
                "Tuỳ chỉnh",
                new Runnable() {
                    @Override
                    public void run() {
                        act.openSubPage("Giao diện", "Sơ đồ phím nhấn giữ", new BramsSettingsActivity.SubPageBuilder() {
                            @Override
                            public void populate(BramsSettingsActivity a, LinearLayout subHost) {
                                populateLongEditSubPage(a, subHost);
                            }
                        });
                    }
                });

        AppleHigUi.mountInsetCard(p, host, extraCard);
        AppleHigUi.addSectionFooter(
                p, host,
                "Chip dán nhanh nằm ở Bàn phím › Bảng nhớ tạm; Vuốt xuống để ẩn bàn phím nằm ở Bàn phím › Thanh công cụ & Thao tác nhanh — áp dụng cho mọi chế độ giao diện.");
        return syncPreview;
    }

    private static AppleHigUi.ToggleListener liqToggle(
            final SharedPreferences sp, final String key, final Runnable after) {
        return new AppleHigUi.ToggleListener() {
            @Override
            public void onToggle(boolean checked) {
                if (sp != null) sp.edit().putBoolean(key, checked).apply();
                if (after != null) after.run();
            }
        };
    }

    public static void populateFineTuneGlassSubPage(final BramsSettingsActivity act, final LinearLayout host) {
        final Context ctx = act;
        final AppleHigUi.HigPalette p = act.hig;
        final SharedPreferences sp = Prefs.get(ctx);

        LinearLayout sticky = act.prepareStickyTop();
        LinearLayout previewWrap = new LinearLayout(ctx);
        previewWrap.setOrientation(LinearLayout.VERTICAL);
        previewWrap.setPadding(p.px(16f), p.px(2f), p.px(16f), p.px(8f));
        LinearLayout previewCard = AppleHigUi.createInsetCard(p);
        previewCard.setPadding(p.px(8f), p.px(8f), p.px(8f), p.px(8f));
        final LiquidGlassRgbPreviewView preview = new LiquidGlassRgbPreviewView(ctx, p.dark, p.dp);
        int hPx = p.px(GBramsEnginePrefs.getBool(ctx, GBramsEnginePrefs.KEY_NUMBER_ROW, false) ? 190f : 168f);
        previewCard.addView(preview, new LinearLayout.LayoutParams(MATCH, hPx));
        previewWrap.addView(previewCard, new LinearLayout.LayoutParams(MATCH, WRAP));
        sticky.addView(previewWrap, new LinearLayout.LayoutParams(MATCH, WRAP));

        AppleHigUi.addSectionHeader(p, host, "Quang học & Bề mặt kính");
        final LinearLayout card = AppleHigUi.createInsetCard(p);

        final String[][] sliderDefs = {
            {Prefs.REFRACTION, "Khúc xạ thấu kính"},
            {Prefs.THICKNESS, "Độ dày mặt kính"},
            {Prefs.DEPTH, "Độ sâu 3D"},
            {Prefs.DISPERSION, "Tán sắc cầu vồng ở viền"},
            {Prefs.FROST, "Độ mờ sương (Frost)"},
            {Prefs.TINT, "Độ đậm màu nhuộm"},
            {Prefs.EDGE, "Ánh sáng viền phím"},
            {Prefs.JELLY, "Độ lún đàn hồi khi nhấn"}
        };

        for (int i = 0; i < sliderDefs.length; i++) {
            final String key = sliderDefs[i][0];
            String title = sliderDefs[i][1];
            int initVal = sp != null ? sp.getInt(key, defaultSliderValue(key)) : defaultSliderValue(key);
            AppleHigUi.addSliderRow(
                    p, card, AppleHigUi.IOS_BLUE, AppleHigUi.ICON_SLIDERS,
                    title, "%", 0, 100, initVal, null,
                    new AppleHigUi.SliderListener() {
                        @Override
                        public void onProgress(int value, boolean fromUser) {
                            if (fromUser && sp != null) {
                                sp.edit().putInt(key, value).apply();
                                preview.wakePreview();
                            }
                        }

                        @Override
                        public void onStop(int value) {
                            if (sp != null) sp.edit().putInt(key, value).apply();
                            preview.wakePreview();
                        }
                    });
        }
        AppleHigUi.mountInsetCard(p, host, card);

        AppleHigUi.addSectionHeader(p, host, "Khôi phục mặc định");
        LinearLayout resetCard = AppleHigUi.createInsetCard(p);
        AppleHigUi.addNavigationRow(
                p, resetCard, AppleHigUi.IOS_RED, AppleHigUi.ICON_SPARKLE,
                "Đặt lại thông số kính về mặc định",
                "Khôi phục toàn bộ 8 thanh trượt quang học về mức chuẩn",
                "Đặt lại",
                new Runnable() {
                    @Override
                    public void run() {
                        if (sp != null) {
                            SharedPreferences.Editor ed = sp.edit();
                            for (int i = 0; i < GLASS_SLIDERS.length; i++) {
                                ed.remove(GLASS_SLIDERS[i]);
                            }
                            ed.apply();
                        }
                        Toast.makeText(ctx, "Đã đặt lại thông số kính về mặc định", Toast.LENGTH_SHORT).show();
                        act.openSubPage("Giao diện", "Tinh chỉnh thấu kính", new BramsSettingsActivity.SubPageBuilder() {
                            @Override
                            public void populate(BramsSettingsActivity a, LinearLayout subHost) {
                                populateFineTuneGlassSubPage(a, subHost);
                            }
                        });
                    }
                });
        AppleHigUi.mountInsetCard(p, host, resetCard);
    }

    public static LinkedHashMap<Character, Integer> parseLongEditMap(String raw) {
        String src = (raw != null && !raw.trim().isEmpty()) ? raw.trim() : DEFAULT_LONG_EDIT_MAP;
        LinkedHashMap<Character, Integer> out = new LinkedHashMap<Character, Integer>();
        String[] parts = src.split(",");
        for (int i = 0; i < parts.length; i++) {
            String item = parts[i].trim();
            int eq = item.indexOf('=');
            if (eq != 1 || eq + 1 >= item.length()) continue;
            char ch = Character.toLowerCase(item.charAt(0));
            if (ch < 'a' || ch > 'z') continue;
            try {
                int actId = Integer.parseInt(item.substring(eq + 1).trim());
                if (actId >= 1 && actId <= 6) {
                    out.put(Character.valueOf(ch), Integer.valueOf(actId));
                }
            } catch (NumberFormatException ignore) {}
        }
        return out;
    }

    public static String encodeLongEditMap(Map<Character, Integer> map) {
        if (map == null || map.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<Character, Integer> e : map.entrySet()) {
            char ch = Character.toLowerCase(e.getKey().charValue());
            int v = e.getValue() != null ? e.getValue().intValue() : 0;
            if (ch >= 'a' && ch <= 'z' && v >= 1 && v <= 6) {
                if (sb.length() > 0) sb.append(',');
                sb.append(ch).append('=').append(v);
            }
        }
        return sb.toString();
    }

    public static void populateLongEditSubPage(final BramsSettingsActivity act, final LinearLayout host) {
        final Context ctx = act;
        final AppleHigUi.HigPalette p = act.hig;
        final SharedPreferences sp = Prefs.get(ctx);

        AppleHigUi.addSectionHeader(p, host, "Cấu hình chung");
        LinearLayout topCard = AppleHigUi.createInsetCard(p);
        AppleHigUi.addSwitchRow(
                p, topCard, AppleHigUi.IOS_BLUE, AppleHigUi.ICON_HAND_TAP,
                "Bật phím tắt nhấn giữ",
                "Hiện thao tác chỉnh sửa nhanh khi nhấn giữ trên phím chữ đã gán",
                Prefs.b(ctx, Prefs.LONG_EDIT),
                liqToggle(sp, Prefs.LONG_EDIT, null));
        AppleHigUi.addSwitchRow(
                p, topCard, AppleHigUi.IOS_INDIGO, AppleHigUi.ICON_SLIDERS,
                "Ưu tiên đặt ở vị trí đầu popup",
                "Đặt nút thao tác lên trước các ký tự dấu phụ khi nhấn giữ",
                sp != null && sp.getBoolean(Prefs.LONG_EDIT_FIRST, false),
                liqToggle(sp, Prefs.LONG_EDIT_FIRST, null));
        AppleHigUi.mountInsetCard(p, host, topCard);

        AppleHigUi.addSectionHeader(p, host, "Sơ đồ phím chữ đang gán");
        final LinearLayout mapCard = AppleHigUi.createInsetCard(p);
        AppleHigUi.mountInsetCard(p, host, mapCard);

        final Runnable[] rebuildRef = new Runnable[1];
        rebuildRef[0] = new Runnable() {
            @Override
            public void run() {
                mapCard.removeAllViews();
                String raw = sp != null ? sp.getString(Prefs.LONG_EDIT_MAP, DEFAULT_LONG_EDIT_MAP) : DEFAULT_LONG_EDIT_MAP;
                final LinkedHashMap<Character, Integer> current = parseLongEditMap(raw);
                for (Map.Entry<Character, Integer> entry : current.entrySet()) {
                    final char keyChar = entry.getKey().charValue();
                    final int actIdx = entry.getValue().intValue();
                    String actLabel = (actIdx >= 1 && actIdx < ACTION_NAMES_VI.length) ? ACTION_NAMES_VI[actIdx] : "";
                    AppleHigUi.addNavigationRow(
                            p, mapCard, AppleHigUi.IOS_PURPLE, AppleHigUi.ICON_KEYBOARD,
                            "Phím " + Character.toUpperCase(keyChar),
                            actLabel,
                            "Đổi",
                            new Runnable() {
                                @Override
                                public void run() {
                                    showLongEditActionPicker(act, sp, current, keyChar, rebuildRef[0]);
                                }
                            });
                }
            }
        };
        rebuildRef[0].run();

        AppleHigUi.addSectionHeader(p, host, "Quản lý sơ đồ");
        LinearLayout manageCard = AppleHigUi.createInsetCard(p);
        AppleHigUi.addNavigationRow(
                p, manageCard, AppleHigUi.IOS_GREEN, AppleHigUi.ICON_SPARKLE,
                "Gán thêm phím chữ khác (A–Z)",
                "Chọn một phím chữ bất kỳ để gán thao tác chỉnh sửa",
                "Thêm",
                new Runnable() {
                    @Override
                    public void run() {
                        String raw = sp != null ? sp.getString(Prefs.LONG_EDIT_MAP, DEFAULT_LONG_EDIT_MAP) : DEFAULT_LONG_EDIT_MAP;
                        showLongEditLetterPicker(act, sp, parseLongEditMap(raw), rebuildRef[0]);
                    }
                });
        AppleHigUi.addNavigationRow(
                p, manageCard, AppleHigUi.IOS_RED, AppleHigUi.ICON_BOOK,
                "Khôi phục sơ đồ chuẩn (A/C/X/V/Z/Y)",
                "A Chọn hết · C Sao chép · X Cắt · V Dán · Z Hoàn tác · Y Làm lại",
                "Mặc định",
                new Runnable() {
                    @Override
                    public void run() {
                        if (sp != null) {
                            sp.edit().putString(Prefs.LONG_EDIT_MAP, DEFAULT_LONG_EDIT_MAP).apply();
                        }
                        rebuildRef[0].run();
                        Toast.makeText(ctx, "Đã khôi phục sơ đồ A/C/X/V/Z/Y mặc định", Toast.LENGTH_SHORT).show();
                    }
                });
        AppleHigUi.mountInsetCard(p, host, manageCard);
    }

    private static void showLongEditLetterPicker(
            final BramsSettingsActivity act,
            final SharedPreferences sp,
            final LinkedHashMap<Character, Integer> current,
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
        card.setPadding(p.px(18f), p.px(18f), p.px(18f), p.px(14f));
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(p.dp * 20f);
        bg.setColor(p.dark ? 0xFF1E1E22 : 0xFFFFFFFF);
        bg.setStroke(Math.max(1, Math.round(p.dp * 0.7f)), p.separator);
        card.setBackground(bg);

        card.addView(AppleHigUi.label(act, "Chọn phím chữ cần gán", 17f, p.label, 1));
        TextView sub = AppleHigUi.label(act, "Chạm vào một chữ cái để chọn thao tác:", 13f, p.secondaryLabel, 0);
        sub.setPadding(0, p.px(4f), 0, p.px(10f));
        card.addView(sub);

        String[] gridRows = {"QWERTYUIOP", "ASDFGHJKL", "ZXCVBNM"};
        for (int r = 0; r < gridRows.length; r++) {
            LinearLayout row = new LinearLayout(act);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER);
            String letters = gridRows[r];
            for (int c = 0; c < letters.length(); c++) {
                final char lower = Character.toLowerCase(letters.charAt(c));
                TextView btn = AppleHigUi.label(act, String.valueOf(letters.charAt(c)), 13.5f,
                        current.containsKey(Character.valueOf(lower)) ? p.blue : p.label, 1);
                btn.setGravity(Gravity.CENTER);
                btn.setPadding(0, p.px(8f), 0, p.px(8f));
                GradientDrawable kbg = new GradientDrawable();
                kbg.setCornerRadius(p.dp * 8f);
                kbg.setColor(p.tertiary);
                btn.setBackground(kbg);
                btn.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        dlg.dismiss();
                        showLongEditActionPicker(act, sp, current, lower, onSaved);
                    }
                });
                LinearLayout.LayoutParams klp = new LinearLayout.LayoutParams(0, WRAP, 1f);
                klp.leftMargin = p.px(2f);
                klp.rightMargin = p.px(2f);
                row.addView(btn, klp);
            }
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(MATCH, WRAP);
            rlp.bottomMargin = p.px(6f);
            card.addView(row, rlp);
        }

        dlg.setContentView(card);
        Window w = dlg.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(0));
            w.setLayout(targetW, WRAP);
        }
        dlg.show();
    }

    private static void showLongEditActionPicker(
            final BramsSettingsActivity act,
            final SharedPreferences sp,
            final LinkedHashMap<Character, Integer> current,
            final char keyChar,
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
        card.setPadding(p.px(18f), p.px(18f), p.px(18f), p.px(14f));
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(p.dp * 20f);
        bg.setColor(p.dark ? 0xFF1E1E22 : 0xFFFFFFFF);
        bg.setStroke(Math.max(1, Math.round(p.dp * 0.7f)), p.separator);
        card.setBackground(bg);

        card.addView(AppleHigUi.label(
                act, "Thao tác cho phím " + Character.toUpperCase(keyChar), 17f, p.label, 1));
        int curAct = current.containsKey(Character.valueOf(keyChar))
                ? current.get(Character.valueOf(keyChar)).intValue()
                : 0;

        for (int i = 0; i < ACTION_NAMES_VI.length; i++) {
            final int actId = i;
            boolean sel = (i == curAct);
            TextView opt = AppleHigUi.label(
                    act,
                    i == 0 ? "Gỡ phím tắt khỏi phím này" : ACTION_NAMES_VI[i],
                    14.5f,
                    i == 0 ? AppleHigUi.IOS_RED : (sel ? p.blue : p.label),
                    sel ? 1 : 0);
            opt.setPadding(p.px(12f), p.px(10f), p.px(12f), p.px(10f));
            GradientDrawable obg = new GradientDrawable();
            obg.setCornerRadius(p.dp * 10f);
            obg.setColor(sel ? ((p.blue & 0x00FFFFFF) | 0x22000000) : p.tertiary);
            opt.setBackground(obg);
            opt.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (actId == 0) {
                        current.remove(Character.valueOf(keyChar));
                    } else {
                        current.put(Character.valueOf(keyChar), Integer.valueOf(actId));
                    }
                    if (sp != null) {
                        sp.edit().putString(Prefs.LONG_EDIT_MAP, encodeLongEditMap(current)).apply();
                    }
                    dlg.dismiss();
                    if (onSaved != null) onSaved.run();
                }
            });
            LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(MATCH, WRAP);
            olp.topMargin = p.px(6f);
            card.addView(opt, olp);
        }

        dlg.setContentView(card);
        Window w = dlg.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(0));
            w.setLayout(targetW, WRAP);
        }
        dlg.show();
    }

    /** Full 4/5-row interactive translucent Liquid-glass keyboard previewing live RGB LED, press glow & ripples. */
    public static final class LiquidGlassRgbPreviewView extends View implements Runnable {
        private static final String[][] ROWS_4 = {
            {"Q", "W", "E", "R", "T", "Y", "U", "I", "O", "P"},
            {"A", "S", "D", "F", "G", "H", "J", "K", "L"},
            {"⇧", "Z", "X", "C", "V", "B", "N", "M", "⌫"},
            {"?123", ",", "🌐", "GBrams", ".", "⏎"}
        };
        private static final String[][] ROWS_5 = {
            {"1", "2", "3", "4", "5", "6", "7", "8", "9", "0"},
            {"Q", "W", "E", "R", "T", "Y", "U", "I", "O", "P"},
            {"A", "S", "D", "F", "G", "H", "J", "K", "L"},
            {"⇧", "Z", "X", "C", "V", "B", "N", "M", "⌫"},
            {"?123", ",", "🌐", "GBrams", ".", "⏎"}
        };

        public static String[][] resolvePreviewRows(boolean numberRow) {
            return numberRow ? ROWS_5 : ROWS_4;
        }

        private final boolean dark;
        private final float dp;
        private final Paint fillP = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint strokeP = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint txtP = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();
        private final RectF inner = new RectF();
        private boolean attached;
        private long wakeMs;
        private float tapX = -1f;
        private float tapY = -1f;
        private long tapAtMs;

        public LiquidGlassRgbPreviewView(Context ctx, boolean dark, float dp) {
            super(ctx);
            this.dark = dark;
            this.dp = dp;
            setTag("gbrams_no_tab_swipe");
            txtP.setTextAlign(Paint.Align.CENTER);
            txtP.setTypeface(AppleHigUi.cachedTypeface(1));
        }

        public void wakePreview() {
            wakeMs = SystemClock.uptimeMillis();
            removeCallbacks(this);
            if (attached && isShown()) {
                postOnAnimation(this);
            } else {
                invalidate();
            }
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            if (event == null) return false;
            int a = event.getActionMasked();
            if (a == MotionEvent.ACTION_DOWN || a == MotionEvent.ACTION_MOVE) {
                tapX = event.getX();
                tapY = event.getY();
                tapAtMs = SystemClock.uptimeMillis();
                if (a == MotionEvent.ACTION_DOWN) {
                    BramsSound.playFx(getContext(), BramsSound.FX_SWITCH);
                }
                wakePreview();
                return true;
            }
            return super.onTouchEvent(event);
        }

        @Override
        protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            attached = true;
            wakeMs = SystemClock.uptimeMillis();
            postOnAnimation(this);
        }

        @Override
        protected void onDetachedFromWindow() {
            attached = false;
            removeCallbacks(this);
            super.onDetachedFromWindow();
        }

        @Override
        public void run() {
            if (!attached || !isShown()) return;
            invalidate();
            long now = SystemClock.uptimeMillis();
            String mode = BramsEffects.getRgbMode(getContext());
            boolean animTap = (now - tapAtMs) < 760L;
            boolean dyn = !"off".equals(mode) && !"static".equals(mode);
            if (animTap || (dyn && (now - wakeMs) < 9000L)) {
                postDelayed(this, 42L);
            }
        }

        private static float keyWeight(int rowIdx, int rowCount, String lbl) {
            int fromBottom = (rowCount - 1) - rowIdx;
            if (fromBottom == 1) {
                if ("⇧".equals(lbl) || "⌫".equals(lbl)) return 1.45f;
                return 1.0f;
            }
            if (fromBottom == 0) {
                if ("?123".equals(lbl) || "⏎".equals(lbl)) return 1.45f;
                if ("GBrams".equals(lbl)) return 4.1f;
                return 1.0f;
            }
            return 1.0f;
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float w = getWidth();
            float h = getHeight();
            if (w <= 0f || h <= 0f) return;
            Context ctx = getContext();
            long now = SystemClock.uptimeMillis();
            txtP.setTypeface(BramsResContext.resolveKeyboardTypeface(
                    ctx, GBramsEnginePrefs.isSystemFontUnified(ctx), 500));

            boolean numRow = GBramsEnginePrefs.getBool(ctx, GBramsEnginePrefs.KEY_NUMBER_ROW, false);
            String[][] rows = resolvePreviewRows(numRow);
            int rowCount = rows.length;

            String mode = BramsEffects.getRgbMode(ctx);
            int rgbCol = BramsEffects.getRgbColor(ctx);
            int speed = BramsEffects.getRgbSpeed(ctx);
            int bl = BramsEffects.getBacklight(ctx);
            boolean pressOn = BramsEffects.isPressColorOn(ctx);
            int[] activePal = BramsThemes.resolveActivePalette(ctx);
            int fallbackAcc = (activePal != null && activePal.length > BramsThemes.C_KEY_ACCENT)
                    ? (activePal[BramsThemes.C_KEY_ACCENT] | 0xFF000000)
                    : 0xFF3F7FFF;
            int pressCol = BramsThemes.resolvePressColorForContext(ctx, fallbackAcc);

            rect.set(0f, 0f, w, h);
            fillP.setStyle(Paint.Style.FILL);
            fillP.setColor(dark ? 0x4810131A : 0x52FFFFFF);
            canvas.drawRoundRect(rect, 12f * dp, 12f * dp, fillP);
            strokeP.setStyle(Paint.Style.STROKE);
            strokeP.setStrokeWidth(dp);
            strokeP.setColor(dark ? 0x30FFFFFF : 0x66FFFFFF);
            canvas.drawRoundRect(rect, 12f * dp, 12f * dp, strokeP);

            float padX = 6f * dp;
            float padY = 6f * dp;
            float innerW = w - padX * 2f;
            float innerH = h - padY * 2f;
            float gapX = 3.6f * dp;
            float gapY = 4.2f * dp;
            float rowH = (innerH - gapY * (rowCount - 1)) / rowCount;
            float kr = Math.min(6.5f * dp, rowH * 0.36f);

            for (int r = 0; r < rowCount; r++) {
                String[] rowKeys = rows[r];
                int fromBottom = (rowCount - 1) - r;
                float top = padY + r * (rowH + gapY);
                float inset = (fromBottom == 2) ? innerW * 0.045f : 0f;
                float availW = innerW - inset * 2f;
                float totalUnits = 0f;
                for (int c = 0; c < rowKeys.length; c++) {
                    totalUnits += keyWeight(r, rowCount, rowKeys[c]);
                }
                float unitW = (availW - gapX * (rowKeys.length - 1)) / Math.max(1f, totalUnits);
                float curX = padX + inset;

                for (int c = 0; c < rowKeys.length; c++) {
                    String lbl = rowKeys[c];
                    float kw = unitW * keyWeight(r, rowCount, lbl);
                    rect.set(curX, top, curX + kw, top + rowH);
                    float cx = rect.centerX();
                    float cy = rect.centerY();

                    fillP.setColor(dark ? 0x2EFFFFFF : 0x68FFFFFF);
                    canvas.drawRoundRect(rect, kr, kr, fillP);

                    float tapAge = (tapAtMs > 0L) ? (now - tapAtMs) : 9999f;
                    float dist = (tapX >= 0f) ? (float) Math.hypot(cx - tapX, cy - tapY) : 9999f;
                    float pressMix = (tapAge >= 0f && tapAge < 420f && dist < kw * 0.85f)
                            ? (1f - tapAge / 420f)
                            : 0f;
                    float react = pressMix;
                    if ("ripple".equals(mode) && tapAge >= 0f && tapAge < 740f) {
                        float prog = tapAge / 740f;
                        float ring = 1f - Math.abs(dist - prog * innerW) / Math.max(24f, innerW * 0.25f);
                        if (ring > 0f) react = Math.max(react, ring * (1f - prog));
                    } else if ("reactive".equals(mode) && tapAge >= 900f) {
                        int autoIdx = (int) ((now / 460L) % 10L);
                        if (r == (numRow ? 1 : 0) && c == autoIdx) react = 1f - ((now % 460L) / 460f);
                    }

                    int kCol = LiquidBridge.computeLiquidKeyRgbColor(
                            mode, rgbCol, speed, bl, cx, cy, padX, padY, innerW, innerH, react, now);
                    float nx = (cx - padX) / Math.max(1f, innerW);
                    float ny = (cy - padY) / Math.max(1f, innerH);
                    float inten = LiquidBridge.computeLiquidKeyRgbIntensity(mode, speed, bl, nx, ny, react, now);
                    if (pressOn && pressMix > 0.02f) {
                        kCol = BramsEffects.lerpColor(pressMix * 0.88f, kCol, pressCol);
                        inten = Math.max(inten, pressMix * 0.95f);
                    }

                    if (inten > 0.02f && (!"off".equals(mode) || bl != 50 || pressMix > 0.02f)) {
                        int fa = Math.min(180, Math.round(56f * inten + pressMix * 36f));
                        int ra = Math.min(245, Math.round(188f * inten + pressMix * 44f));
                        fillP.setColor((fa << 24) | (kCol & 0x00FFFFFF));
                        canvas.drawRoundRect(rect, kr, kr, fillP);
                        inner.set(rect);
                        inner.inset(0.6f * dp, 0.6f * dp);
                        strokeP.setStrokeWidth(1.3f * dp);
                        strokeP.setColor((ra << 24) | (kCol & 0x00FFFFFF));
                        canvas.drawRoundRect(inner, Math.max(1f, kr - 0.6f * dp), Math.max(1f, kr - 0.6f * dp), strokeP);
                    } else {
                        strokeP.setStrokeWidth(0.8f * dp);
                        strokeP.setColor(dark ? 0x38FFFFFF : 0x78FFFFFF);
                        canvas.drawRoundRect(rect, kr, kr, strokeP);
                    }

                    if (!BramsThemes.isBlankKeys(ctx)) {
                        int glyphCol = dark ? 0xF2FFFFFF : 0xDE15161C;
                        if ("\uD83C\uDF10".equals(lbl)) {
                            float gr = Math.min(kw, rowH) * 0.24f;
                            strokeP.setStyle(Paint.Style.STROKE);
                            strokeP.setStrokeWidth(Math.max(1.0f, 1.15f * dp));
                            strokeP.setColor(glyphCol);
                            canvas.drawCircle(cx, cy, gr, strokeP);
                            inner.set(cx - gr * 0.50f, cy - gr, cx + gr * 0.50f, cy + gr);
                            canvas.drawOval(inner, strokeP);
                            canvas.drawLine(cx - gr, cy, cx + gr, cy, strokeP);
                        } else {
                            txtP.setColor(glyphCol);
                            float fontMul = BramsThemes.getLegendScalePct(ctx) / 100.0f;
                            if ("GBrams".equals(lbl) || "?123".equals(lbl)) {
                                txtP.setTextSize(9.5f * dp * fontMul);
                            } else {
                                txtP.setTextSize(11f * dp * fontMul);
                            }
                            float baseline = cy - (txtP.descent() + txtP.ascent()) * 0.5f;
                            canvas.drawText(lbl, cx, baseline, txtP);
                        }
                    }
                    curX += kw + gapX;
                }
            }
        }
    }

    /** Verbatim animated 5-blob radial gradient backdrop from LiquidGboard 18.6.3 SettingsActivity.BlobView. */
    public static final class LiquidBlobBackdrop extends View {
        private static final int[] DARK_COLS = {-12616449, -6071041, -14628944, -41073, -24001};
        private static final int[] LIGHT_COLS = {-9461505, -3957761, -8395822, -24641, -12150};
        private static final float[] SPEED = {0.11f, 0.08f, 0.13f, 0.09f, 0.07f};
        private static final float[] PHASE = {0.0f, 1.7f, 3.1f, 4.4f, 5.2f};

        private final int base;
        private final Shader[] shaders = new Shader[DARK_COLS.length];
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Matrix m = new Matrix();
        private final long t0 = SystemClock.uptimeMillis();
        private long activeSinceMs = SystemClock.uptimeMillis();
        private boolean running = false;

        private final Runnable tick = new Runnable() {
            @Override
            public void run() {
                if (!running || !isShown()) return;
                invalidate();
                if (SystemClock.uptimeMillis() - activeSinceMs <= 12_000L) {
                    postDelayed(this, 80L);
                }
            }
        };

        LiquidBlobBackdrop(Context ctx, boolean dark, int baseColor) {
            super(ctx);
            this.base = baseColor;
            int[] cols = dark ? DARK_COLS : LIGHT_COLS;
            int alpha = dark ? 150 : 190;
            for (int i = 0; i < cols.length; i++) {
                int rgb = cols[i] & 0x00FFFFFF;
                shaders[i] = new RadialGradient(
                        0f, 0f, 1f,
                        new int[]{(alpha << 24) | rgb, ((alpha / 2) << 24) | rgb, rgb},
                        new float[]{0f, 0.5f, 1f},
                        Shader.TileMode.CLAMP);
            }
        }

        public void setRunning(boolean run) {
            running = run;
            removeCallbacks(tick);
            if (run && getVisibility() == View.VISIBLE) {
                activeSinceMs = SystemClock.uptimeMillis();
                post(tick);
            }
        }

        public void notifyActivityTouch() {
            if (running && getVisibility() == View.VISIBLE) {
                long now = SystemClock.uptimeMillis();
                boolean wasAsleep = (now - activeSinceMs) > 12_000L;
                activeSinceMs = now;
                if (wasAsleep) {
                    removeCallbacks(tick);
                    post(tick);
                }
            }
        }

        @Override
        protected void onDetachedFromWindow() {
            running = false;
            removeCallbacks(tick);
            super.onDetachedFromWindow();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            canvas.drawColor(base);
            float t = (SystemClock.uptimeMillis() - t0) / 1000f;
            float w = getWidth();
            float h = getHeight();
            if (w <= 0f || h <= 0f) return;
            float max = Math.max(w, h);
            for (int i = 0; i < shaders.length; i++) {
                double ang = (SPEED[i] * t * 2.0 * Math.PI) + PHASE[i];
                float cx = (((float) Math.sin(ang) * 0.38f) + 0.5f) * w;
                float cy = (((float) Math.cos(0.7 * ang + i) * 0.3f) + 0.5f) * h;
                float rad = (((float) Math.sin(0.5 * ang + i) * 0.08f) + 0.3f) * max;
                m.reset();
                m.postScale(rad, rad);
                m.postTranslate(cx, cy);
                shaders[i].setLocalMatrix(m);
                paint.setShader(shaders[i]);
                canvas.drawCircle(cx, cy, rad, paint);
            }
        }
    }
}
