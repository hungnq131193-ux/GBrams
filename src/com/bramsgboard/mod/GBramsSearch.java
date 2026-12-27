package com.bramsgboard.mod;

import android.content.Context;
import android.content.SharedPreferences;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Apple HIG Spotlight-style In-App Function Search for GBrams 1.0.4:
 * - Indexes 40+ settings, sub-pages, 14 mechanical switches, 13 RGB effects, 18 keycap shapes,
 *   83 custom keycaps studio, LiquidGboard settings, Telex language tools, and OTA updater.
 * - Full Vietnamese diacritic-insensitive multi-token search with relevance ranking.
 * - Supports both instant 1-tap inline UISwitch toggling AND direct deep-navigation into any tab/subpage.
 */
public final class GBramsSearch {
    private static final int MATCH = -1;
    private static final int WRAP = -2;

    public interface BoolBinding {
        boolean get(Context ctx);
        void set(Context ctx, boolean val);
    }

    public interface NavAction {
        void open(BramsSettingsActivity act);
    }

    public interface ValueProvider {
        String currentValue(Context ctx);
    }

    public static final class SearchItem {
        public final String id;
        public final int badgeColor;
        public final String iconPath;
        public final String title;
        public final String breadcrumb;
        public final String keywords;
        public final BoolBinding toggle;
        public final ValueProvider valueProvider;
        public final NavAction action;

        final String normTitle;
        final String normBreadcrumb;
        final String normAll;

        SearchItem(
                String id,
                int badgeColor,
                String iconPath,
                String title,
                String breadcrumb,
                String keywords,
                BoolBinding toggle,
                ValueProvider valueProvider,
                NavAction action) {
            this.id = id;
            this.badgeColor = badgeColor;
            this.iconPath = iconPath;
            this.title = title;
            this.breadcrumb = breadcrumb;
            this.keywords = keywords != null ? keywords : "";
            this.toggle = toggle;
            this.valueProvider = valueProvider;
            this.action = action;

            this.normTitle = normalizeText(title);
            this.normBreadcrumb = normalizeText(breadcrumb);
            this.normAll = normalizeText(title + " " + breadcrumb + " " + this.keywords);
        }

        public boolean isToggle() {
            return toggle != null;
        }
    }

    private static final class ScoredItem {
        final SearchItem item;
        final int score;
        final int order;

        ScoredItem(SearchItem item, int score, int order) {
            this.item = item;
            this.score = score;
            this.order = order;
        }
    }

    private GBramsSearch() {}

    /** Normalizes Vietnamese & ASCII text (strips accents, converts đ/Đ -> d, collapses whitespace). */
    public static String normalizeText(String raw) {
        if (raw == null || raw.isEmpty()) return "";
        String lower = raw.toLowerCase(Locale.ROOT)
                .replace('\u0111', 'd')
                .replace('\u0110', 'd');
        String decomposed = Normalizer.normalize(lower, Normalizer.Form.NFD);
        StringBuilder sb = new StringBuilder(decomposed.length());
        boolean prevSpace = true;
        for (int i = 0, n = decomposed.length(); i < n; i++) {
            char ch = decomposed.charAt(i);
            int type = Character.getType(ch);
            if (type == Character.NON_SPACING_MARK
                    || type == Character.COMBINING_SPACING_MARK
                    || type == Character.ENCLOSING_MARK) {
                continue;
            }
            if (Character.isLetterOrDigit(ch)) {
                sb.append(ch);
                prevSpace = false;
            } else if (!prevSpace) {
                sb.append(' ');
                prevSpace = true;
            }
        }
        int len = sb.length();
        if (len > 0 && sb.charAt(len - 1) == ' ') {
            sb.setLength(len - 1);
        }
        return sb.toString();
    }

    public static List<SearchItem> search(List<SearchItem> catalog, String rawQuery) {
        if (catalog == null || catalog.isEmpty()) return Collections.emptyList();
        String normQ = normalizeText(rawQuery);
        if (normQ.isEmpty()) return Collections.emptyList();

        String[] tokens = normQ.split(" ");
        ArrayList<ScoredItem> matched = new ArrayList<ScoredItem>(16);

        for (int i = 0, n = catalog.size(); i < n; i++) {
            SearchItem it = catalog.get(i);
            boolean allPresent = true;
            for (int t = 0; t < tokens.length; t++) {
                String tok = tokens[t];
                if (!tok.isEmpty() && !it.normAll.contains(tok)) {
                    allPresent = false;
                    break;
                }
            }
            if (!allPresent) continue;

            int score = 10;
            if (it.normTitle.equals(normQ)) {
                score += 120;
            } else if (it.normTitle.startsWith(normQ)) {
                score += 90;
            } else if (it.normTitle.contains(normQ)) {
                score += 65;
            } else if (it.normBreadcrumb.contains(normQ)) {
                score += 30;
            }
            for (int t = 0; t < tokens.length; t++) {
                String tok = tokens[t];
                if (!tok.isEmpty() && it.normTitle.contains(tok)) {
                    score += 18;
                }
            }
            matched.add(new ScoredItem(it, score, i));
        }

        Collections.sort(matched, new Comparator<ScoredItem>() {
            @Override
            public int compare(ScoredItem a, ScoredItem b) {
                if (a.score != b.score) return b.score - a.score;
                return a.order - b.order;
            }
        });

        ArrayList<SearchItem> out = new ArrayList<SearchItem>(matched.size());
        for (int i = 0, n = matched.size(); i < n; i++) {
            out.add(matched.get(i).item);
        }
        return out;
    }

    private static String joinArray(String[] a, String[] b) {
        StringBuilder sb = new StringBuilder();
        if (a != null) {
            for (int i = 0; i < a.length; i++) sb.append(a[i]).append(' ');
        }
        if (b != null) {
            for (int i = 0; i < b.length; i++) sb.append(b[i]).append(' ');
        }
        return sb.toString();
    }

    public static List<SearchItem> buildCatalog(final Context ctxOrNull) {
        ArrayList<SearchItem> list = new ArrayList<SearchItem>(44);

        final NavAction toTab0 = tabNav(0);
        final NavAction toTab1 = tabNav(1);
        final NavAction toTab2 = tabNav(2);
        final NavAction toTab3 = tabNav(3);

        final NavAction toCustomKeys = new NavAction() {
            @Override
            public void open(BramsSettingsActivity act) {
                act.exitSearchAndOpenCustomKeys();
            }
        };
        final NavAction toFrameTypo = new NavAction() {
            @Override
            public void open(BramsSettingsActivity act) {
                act.exitSearchAndOpenFrameTypography();
            }
        };

        String shapeKeywords = joinArray(BramsThemeCatalog.SHAPE_IDS, BramsThemeCatalog.SHAPE_NAMES);
        String switchKeywords = joinArray(BramsSound.PROFILES, BramsSound.PROFILE_LABELS_VI);
        String rgbKeywords = joinArray(BramsEffects.RGB_MODES, BramsEffects.RGB_LABELS_VI);
        String langCatalogKeywords = joinArray(GBramsSmartEngine.CATALOG_LANG_NAMES_VI, GBramsSmartEngine.CATALOG_LANG_TAGS);

        // --- TAB 1: GIAO DIỆN, NẮP PHÍM TUỲ CHỈNH & KHUNG KÝ TỰ ---
        list.add(new SearchItem(
                "custom_keys", AppleHigUi.IOS_PURPLE, AppleHigUi.ICON_PUZZLE,
                "Nắp phím tuỳ chỉnh (83 mẫu 3D)",
                "Giao diện › Hiển thị & Kiểu dáng phím",
                "custom keycaps nap phim shift enter xoa ?123 co viet nam fan brams card do hoa gpu cung hoang dao",
                null,
                new ValueProvider() {
                    @Override public String currentValue(Context c) {
                        return c != null ? BramsCustomKeysUi.currentSummary(c) : "83 mẫu";
                    }
                },
                toCustomKeys));

        list.add(new SearchItem(
                "engine", AppleHigUi.IOS_BLUE, AppleHigUi.ICON_PALETTE,
                "Chế độ giao diện Brams / Liquid / Gboard / Của tôi",
                "Giao diện › Bộ dựng hình bàn phím",
                "appearance engine brams 3d mechanical liquidgboard kinh long trong suot blur gboard goc stock cua toi anh nen ca nhan",
                null,
                new ValueProvider() {
                    @Override public String currentValue(Context c) {
                        if (c == null) return "Brams";
                        if (BramsThemes.isLiquidEngine(c)) return "Liquid";
                        if (BramsThemes.isGboardEngine(c)) return "Gboard";
                        if (BramsThemes.isMineEngine(c)) return "Của tôi";
                        return "Brams";
                    }
                },
                toTab0));

        list.add(new SearchItem(
                "mine_theme", AppleHigUi.IOS_PINK, AppleHigUi.ICON_PALETTE,
                "Giao diện Của tôi (Ảnh nền cá nhân & Phím nổi / phẳng)",
                "Giao diện › Chế độ Của tôi",
                "cua toi mine anh nen hinh nen ca nhan thu vien anh phim noi 3d phim phang chong chim chu vien bong ky tu lam mo nen",
                null,
                new ValueProvider() {
                    @Override public String currentValue(Context c) {
                        return c != null ? GBramsMineTheme.summaryText(c) : "Ảnh cá nhân";
                    }
                },
                new NavAction() {
                    @Override public void open(BramsSettingsActivity act) {
                        if (!BramsThemes.isMineEngine(act)) {
                            BramsThemes.setAppearanceEngine(act, GBramsMineTheme.ENGINE_ID);
                        }
                        act.exitSearchAndSwitchTab(0);
                    }
                }));

        list.add(new SearchItem(
                "gboard_stock_theme", AppleHigUi.IOS_GREEN, AppleHigUi.ICON_KEYBOARD,
                "Giao diện Gboard gốc (Sáng / Tối / RGB)",
                "Giao diện › Chế độ Gboard",
                "giao dien gboard goc stock theme material 3 sang toi theo he thong vien phim rgb led",
                null,
                new ValueProvider() {
                    @Override public String currentValue(Context c) {
                        if (c == null) return "Theo hệ thống";
                        int idx = BramsThemes.gboardModeIndexForId(BramsThemes.getGboardThemeMode(c));
                        return BramsThemes.GBOARD_MODE_LABELS_VI[idx];
                    }
                },
                new NavAction() {
                    @Override public void open(BramsSettingsActivity act) {
                        if (!BramsThemes.isGboardEngine(act)) {
                            BramsThemes.setAppearanceEngine(act, "gboard");
                        }
                        act.exitSearchAndSwitchTab(0);
                    }
                }));

        list.add(new SearchItem(
                "theme_mode", AppleHigUi.IOS_ORANGE, AppleHigUi.ICON_SUN,
                "Chế độ Sáng / Tối / Tự động / OLED",
                "Giao diện › Hiển thị & Kiểu dáng phím",
                "dark mode light mode amoled giao dien toi sang tu dong ban dem",
                null, null, toTab0));

        list.add(new SearchItem(
                "keycap_shape", AppleHigUi.IOS_TEAL, AppleHigUi.ICON_KEYBOARD,
                "Dáng nắp phím 3D (18 kiểu)",
                "Giao diện › Hiển thị & Kiểu dáng phím",
                "profile keycap shape kieu dang phim " + shapeKeywords,
                null, null, toTab0));

        list.add(new SearchItem(
                "themes_catalog", AppleHigUi.IOS_PINK, AppleHigUi.ICON_PALETTE,
                "Bộ sưu tập 248 chủ đề Brams",
                "Giao diện › Bộ sưu tập chủ đề",
                "theme chu de mau sac braun morph supimpa unibody onyx pocket eanasir viet nam sen gom lua son mai hoi an ha long ruong ca phe mui ne tet hue dong ho",
                null,
                new ValueProvider() {
                    @Override public String currentValue(Context c) {
                        return c != null ? BramsThemes.summaryText(c) : "248 chủ đề";
                    }
                },
                toTab0));

        list.add(new SearchItem(
                "frame_typo", AppleHigUi.IOS_INDIGO, AppleHigUi.ICON_SLIDERS,
                "Định dạng khung & Khoảng cách phím",
                "Giao diện › Khung & Ký tự",
                "bo goc khung tren top radius khoang cach phim ngang doc gap",
                null, null, toFrameTypo));

        list.add(new SearchItem(
                "legend_scale", AppleHigUi.IOS_ORANGE, AppleHigUi.ICON_FONT,
                "Cỡ chữ trên phím",
                "Giao diện › Cỡ chữ trên phím (75%–130%)",
                "font size co chu phong to thu nho chu cai legend scale gboard liquid brams",
                null,
                new ValueProvider() {
                    @Override public String currentValue(Context c) {
                        return c != null ? (BramsThemes.getLegendScalePct(c) + "%") : "";
                    }
                },
                new NavAction() {
                    @Override public void open(BramsSettingsActivity act) {
                        if (BramsThemes.isLiquidEngine(act) || BramsThemes.isGboardEngine(act) || BramsThemes.isMineEngine(act)) {
                            act.exitSearchAndSwitchTab(0);
                        } else {
                            act.exitSearchAndOpenFrameTypography();
                        }
                    }
                }));

        list.add(new SearchItem(
                "system_font", AppleHigUi.IOS_INDIGO, AppleHigUi.ICON_FONT,
                "Phông chữ hệ thống",
                "Giao diện › Khung & Ký tự / Liquid / Của tôi",
                "font he thong system typeface chu mac dinh phong chu liquid cua toi",
                new BoolBinding() {
                    @Override public boolean get(Context c) { return GBramsEnginePrefs.isSystemFontUnified(c); }
                    @Override public void set(Context c, boolean v) { GBramsEnginePrefs.setSystemFontUnified(c, v); }
                },
                null,
                new NavAction() {
                    @Override public void open(BramsSettingsActivity act) {
                        if (BramsThemes.isLiquidEngine(act) || BramsThemes.isGboardEngine(act) || BramsThemes.isMineEngine(act)) {
                            act.exitSearchAndSwitchTab(0);
                        } else {
                            act.exitSearchAndOpenFrameTypography();
                        }
                    }
                }));

        list.add(new SearchItem(
                "legend_caps", AppleHigUi.IOS_GREEN, AppleHigUi.ICON_FONT,
                "Luôn in hoa ký tự phím",
                "Giao diện › Khung & Ký tự",
                "uppercase chu in hoa legend caps",
                bramsBool(BramsThemes.PREF_LEGEND_CAPS, false),
                null, toFrameTypo));

        list.add(new SearchItem(
                "blank_keys", AppleHigUi.IOS_GRAY, AppleHigUi.ICON_KEYBOARD,
                "Phím trống (Ẩn toàn bộ hiển thị trên phím)",
                "Giao diện › Mọi chế độ (Brams · Liquid · Gboard · Của tôi)",
                "phim trong phim tron blank keycaps an toan bo chu so ky hieu bieu tuong tren phim stealth cua toi",
                new BoolBinding() {
                    @Override public boolean get(Context c) { return BramsThemes.isBlankKeys(c); }
                    @Override public void set(Context c, boolean v) { BramsThemes.setBlankKeys(c, v); }
                },
                null,
                new NavAction() {
                    @Override public void open(BramsSettingsActivity act) {
                        if (BramsThemes.isLiquidEngine(act) || BramsThemes.isGboardEngine(act) || BramsThemes.isMineEngine(act)) {
                            act.exitSearchAndSwitchTab(0);
                        } else {
                            act.exitSearchAndOpenFrameTypography();
                        }
                    }
                }));

        list.add(new SearchItem(
                "theme_wave", AppleHigUi.IOS_PURPLE, AppleHigUi.ICON_SPARKLE,
                "Hiệu ứng sóng khi đổi chủ đề",
                "Giao diện › Khung & Ký tự",
                "theme wave chuyen canh chu de",
                bramsBool(BramsThemes.PREF_THEME_WAVE, true),
                null, toFrameTypo));

        list.add(new SearchItem(
                "liquid_glass", AppleHigUi.IOS_CYAN, AppleHigUi.ICON_DROP,
                "Tinh chỉnh kính lỏng LiquidGboard",
                "Giao diện › Chế độ Liquid",
                "liquid glass khuc xa do day do sau tan sac do mo suong mau nhuom do lun phim kinh vuot xuong de an",
                null, null,
                new NavAction() {
                    @Override public void open(BramsSettingsActivity act) {
                        if (!BramsThemes.isLiquidEngine(act)) {
                            BramsThemes.setAppearanceEngine(act, "liquid");
                        }
                        act.exitSearchAndSwitchTab(0);
                    }
                }));

        list.add(new SearchItem(
                "liquid_rgb", AppleHigUi.IOS_GREEN, AppleHigUi.ICON_RAINBOW,
                "Đèn LED RGB & Ánh sáng mặt kính Liquid",
                "Ánh sáng › Chế độ đèn RGB & Mặt kính",
                "liquid rgb led anh sang mat kinh den nen phim kinh gon song chu ky quang pho " + rgbKeywords,
                null, null, toTab2));

        // --- TAB 2: CẢM GIÁC GÕ, ÂM THANH SWITCH & XÚC GIÁC ---
        list.add(new SearchItem(
                "sound_on", AppleHigUi.IOS_PINK, AppleHigUi.ICON_SPEAKER,
                "Âm thanh bàn phím",
                "Cảm giác gõ › Âm thanh bàn phím",
                "tieng go phim am thanh switch key sound audio",
                new BoolBinding() {
                    @Override public boolean get(Context c) { return BramsSound.isEnabled(c); }
                    @Override public void set(Context c, boolean v) {
                        SharedPreferences sp = BramsPrefs.get(c);
                        if (sp != null) sp.edit().putBoolean(BramsSound.PREF_SOUND_ON, v).apply();
                        GBramsEnginePrefs.putBool(c, GBramsEnginePrefs.KEY_GBOARD_SOUND, v);
                    }
                },
                null, toTab1));

        list.add(new SearchItem(
                "sound_vol", AppleHigUi.IOS_ORANGE, AppleHigUi.ICON_SPEAKER_LOW,
                "Âm lượng phím",
                "Cảm giác gõ › Âm thanh bàn phím",
                "volume to nho am luong go phim",
                null,
                new ValueProvider() {
                    @Override public String currentValue(Context c) {
                        return c != null ? (BramsSound.currentVolumePct(c) + "%") : "";
                    }
                },
                toTab1));

        list.add(new SearchItem(
                "mute_silent", AppleHigUi.IOS_RED, AppleHigUi.ICON_MUTE,
                "Tắt tiếng khi để Im lặng / Rung",
                "Cảm giác gõ › Âm thanh bàn phím",
                "mute silent im lang che do rung",
                bramsBool(BramsSound.PREF_MUTE_SILENT, true),
                null, toTab1));

        list.add(new SearchItem(
                "switches", AppleHigUi.IOS_BLUE, AppleHigUi.ICON_WAVE,
                "Bộ switch cơ học (14 loại)",
                "Cảm giác gõ › Bộ switch cơ học",
                "mechanical switch tieng phim co " + switchKeywords,
                null, null, toTab1));

        list.add(new SearchItem(
                "key_spring", AppleHigUi.IOS_BLUE, AppleHigUi.ICON_SPRING,
                "Độ nảy lò xo 3D",
                "Cảm giác gõ › Xúc giác & Vật lý phím",
                "key spring vat ly phim do nay dan hoi bounce",
                null,
                new ValueProvider() {
                    @Override public String currentValue(Context c) {
                        return c != null ? (BramsEffects.getKeySpring(c) + "%") : "";
                    }
                },
                toTab1));

        list.add(new SearchItem(
                "haptics", AppleHigUi.IOS_PURPLE, AppleHigUi.ICON_HAPTIC,
                "Rung phản hồi (Haptics) & Cường độ rung",
                "Cảm giác gõ › Xúc giác & Vật lý phím",
                "vibrate rung khi nhan phim cuong do rung xuc giac",
                engineBool(GBramsEnginePrefs.KEY_VIBRATE_ON, true),
                null, toTab1));

        list.add(new SearchItem(
                "key_popup", AppleHigUi.IOS_TEAL, AppleHigUi.ICON_KEYBOARD,
                "Phóng to ký tự khi nhấn",
                "Cảm giác gõ › Xúc giác & Vật lý phím",
                "popup on keypress xem truoc phim nhan",
                engineBool(GBramsEnginePrefs.KEY_KEY_POPUP, false),
                null, toTab1));

        list.add(new SearchItem(
                "long_press_delay", AppleHigUi.IOS_CYAN, AppleHigUi.ICON_CLOCK,
                "Độ trễ nhấn giữ phím",
                "Cảm giác gõ › Xúc giác & Vật lý phím",
                "long press delay thoi gian nhan giu ms",
                null,
                new ValueProvider() {
                    @Override public String currentValue(Context c) {
                        return c != null ? (GBramsEnginePrefs.getLongPressDelayMs(c) + " ms") : "";
                    }
                },
                toTab1));

        // --- TAB 3: ÁNH SÁNG, 13 CHẾ ĐỘ RGB & HIỆU ỨNG MỞ BÀN PHÍM ---
        list.add(new SearchItem(
                "cap_entrance", AppleHigUi.IOS_PURPLE, AppleHigUi.ICON_SPARKLE,
                "Hiệu ứng lắp nắp phím khi mở",
                "Ánh sáng › Quang học & Lắp nắp phím",
                "hieu ung mo ban phim brams entrance animation switch co hoc sap nap phim",
                new BoolBinding() {
                    @Override public boolean get(Context c) { return BramsEffects.isCapEntrance(c); }
                    @Override public void set(Context c, boolean v) {
                        SharedPreferences sp = BramsPrefs.get(c);
                        if (sp != null) sp.edit().putBoolean(BramsEffects.PREF_CAP_ENTRANCE, v).apply();
                        if (v) BramsEffects.triggerEntrancePreview();
                    }
                },
                null, toTab2));

        list.add(new SearchItem(
                "backlight", AppleHigUi.IOS_YELLOW, AppleHigUi.ICON_LIGHTBULB,
                "Độ sáng ký tự & Độ đậm phím chức năng",
                "Ánh sáng › Đèn nền bàn phím",
                "backlight den nen ban phim do sang chu painted opacity",
                null,
                new ValueProvider() {
                    @Override public String currentValue(Context c) {
                        return c != null ? (BramsEffects.getBacklight(c) + "%") : "";
                    }
                },
                toTab2));

        list.add(new SearchItem(
                "rgb_mode", AppleHigUi.IOS_GREEN, AppleHigUi.ICON_RAINBOW,
                "Chế độ đèn RGB (13 hiệu ứng)",
                "Ánh sáng › Chế độ đèn RGB",
                "led rgb mau sac toc do hieu ung anh sang " + rgbKeywords,
                null, null, toTab2));

        list.add(new SearchItem(
                "reflections", AppleHigUi.IOS_ORANGE, AppleHigUi.ICON_SUN,
                "Hắt sáng cạnh phím",
                "Ánh sáng › Quang học & Lắp nắp phím",
                "key reflections phan chieu anh sang canh phim cuong do hat sang",
                bramsBool(BramsEffects.PREF_REFLECTIONS, true),
                null, toTab2));

        list.add(new SearchItem(
                "press_color", AppleHigUi.IOS_PINK, AppleHigUi.ICON_HAND_TAP,
                "Đổi màu phím đang nhấn",
                "Ánh sáng › Quang học & Lắp nắp phím",
                "press color mau khi nhan phim nguon mau nhan ung dung dung mau cua ung dung dang mo",
                bramsBool(BramsEffects.PREF_PRESS_COLOR_ON, false),
                null, toTab2));

        final NavAction toGboardPatchesLights = new NavAction() {
            @Override
            public void open(BramsSettingsActivity act) {
                if (!BramsThemes.isGboardEngine(act)) {
                    BramsThemes.setAppearanceEngine(act, "gboard");
                }
                act.exitSearchAndSwitchTab(2);
            }
        };

        String gpEffectsKeywords = joinArray(GBramsGboardPatchesUi.EFFECT_MODE_LABELS, GBramsGboardPatchesUi.KEY_COLOR_MODE_LABELS)
                + " " + joinArray(GBramsGboardPatchesUi.KEY_MOTION_LABELS, GBramsGboardPatchesUi.PALETTE_LABELS);

        list.add(new SearchItem(
                "gboard_patches_effects", AppleHigUi.IOS_PINK, AppleHigUi.ICON_MAGIC,
                "Hiệu ứng nhấn phím GboardPatches",
                "Ánh sáng › GboardPatches (Bàn phím Gboard gốc)",
                "gboardpatches gboard patches hieu ung nhan phim cuong do kieu hieu ung bang mau mau phim khi nhan chuyen dong phim chuyen dong tren goi y " + gpEffectsKeywords,
                new BoolBinding() {
                    @Override public boolean get(Context c) {
                        return GBramsGboardPatchesUi.isEffectsMasterEnabled(c);
                    }
                    @Override public void set(Context c, boolean v) {
                        GBramsGboardPatchesUi.putSyncedBool(
                                c, GBramsGboardPatchesUi.PREF_FILE_PATCHES, GBramsGboardPatchesUi.KEY_EFFECTS_MASTER, v);
                    }
                },
                null,
                toGboardPatchesLights));

        list.add(new SearchItem(
                "gboard_patches_footer_order", AppleHigUi.IOS_YELLOW, AppleHigUi.ICON_SMILE,
                "Thứ tự tab ký hiệu (Emoji / GIF / Nhãn dán)",
                "Ánh sáng › GboardPatches (Bàn phím Gboard gốc)",
                "gboardpatches thu tu tab ky hieu sap xep emoji gif nhan dan emoticon ky hieu mo rong jasondev",
                null,
                new ValueProvider() {
                    @Override public String currentValue(Context c) {
                        return GBramsGboardPatchesUi.footerOrderSummary(GBramsGboardPatchesUi.readFooterOrder(c));
                    }
                },
                new NavAction() {
                    @Override public void open(BramsSettingsActivity act) {
                        if (!BramsThemes.isGboardEngine(act)) {
                            BramsThemes.setAppearanceEngine(act, "gboard");
                        }
                        act.exitSearchAndSwitchTab(2);
                        GBramsGboardPatchesUi.openFooterOrderSubPage(act);
                    }
                }));

        // --- TAB 4: BÀN PHÍM, NGÔN NGỮ TELEX, CỬ CHỈ PHÍM CÁCH & CÔNG CỤ ---
        list.add(new SearchItem(
                "space_cursor", AppleHigUi.IOS_TEAL, AppleHigUi.ICON_SPRING,
                "Cử chỉ phím cách Brams (Đổi ngôn ngữ / Con trỏ)",
                "Bàn phím › Cử chỉ & Điều khiển con trỏ",
                "phim cach spacebar vuot doi ngon ngu chuyen ngon ngu language swipe con tro cursor thuoc truot ban di chuot 2 chieu trackpad giu 350ms",
                new BoolBinding() {
                    @Override public boolean get(Context c) { return BramsSpacebarController.isEnabled(c); }
                    @Override public void set(Context c, boolean v) { BramsSpacebarController.setEnabled(c, v); }
                },
                null, toTab3));

        final NavAction toLangSettings = new NavAction() {
            @Override
            public void open(BramsSettingsActivity act) {
                act.exitSearchAndOpenLanguageSettings();
            }
        };

        list.add(new SearchItem(
                "language", AppleHigUi.IOS_BLUE, AppleHigUi.ICON_GLOBE,
                "Ngôn ngữ & Kiểu gõ (1 hoặc nhiều ngôn ngữ)",
                "Bàn phím › Ngôn ngữ & Kiểu gõ",
                "language 1 ngon ngu da ngon ngu song ngu bo go telex vni qwerty " + langCatalogKeywords,
                null,
                new ValueProvider() {
                    @Override public String currentValue(Context c) {
                        return c != null ? GBramsEnginePrefs.activeLanguageSummary(c) : "Tiếng Việt (Telex)";
                    }
                },
                toLangSettings));

        list.add(new SearchItem(
                "vi_input_method", AppleHigUi.IOS_BLUE, AppleHigUi.ICON_KEYBOARD,
                "Kiểu gõ Tiếng Việt (Telex / Telex đơn giản / VNI)",
                "Bàn phím › Ngôn ngữ & Kiểu gõ",
                "kieu go phuong thuc bo dau telex telex don gian vni phim so",
                null,
                new ValueProvider() {
                    @Override public String currentValue(Context c) {
                        return GBramsSmartEngine.getViInputMethodLabel(c);
                    }
                },
                toLangSettings));

        list.add(new SearchItem(
                "vi_mark_anywhere", AppleHigUi.IOS_BLUE, AppleHigUi.ICON_KEYBOARD,
                "Bỏ dấu tự do",
                "Bàn phím › Ngôn ngữ & Kiểu gõ",
                "bo dau tu do dat dau thanh bat ky vi tri",
                new BoolBinding() {
                    @Override public boolean get(Context c) { return GBramsSmartEngine.isViMarkAnywhere(c); }
                    @Override public void set(Context c, boolean v) { GBramsSmartEngine.setViMarkAnywhere(c, v); }
                },
                null, toLangSettings));

        list.add(new SearchItem(
                "vi_modern_tone", AppleHigUi.IOS_INDIGO, AppleHigUi.ICON_FONT,
                "Đặt dấu kiểu mới (oà, uý)",
                "Bàn phím › Ngôn ngữ & Kiểu gõ",
                "bo dau kieu moi dat dau kieu moi hoa thuy oa uy",
                new BoolBinding() {
                    @Override public boolean get(Context c) { return GBramsSmartEngine.isViModernStyle(c); }
                    @Override public void set(Context c, boolean v) { GBramsSmartEngine.setViModernStyle(c, v); }
                },
                null, toLangSettings));

        list.add(new SearchItem(
                "vi_auto_recover", AppleHigUi.IOS_GREEN, AppleHigUi.ICON_MAGIC,
                "Tự khôi phục phím từ nước ngoài",
                "Bàn phím › Ngôn ngữ & Kiểu gõ",
                "tu khoi phuc phim tu nuoc ngoai tra lai phim goc tieng anh",
                new BoolBinding() {
                    @Override public boolean get(Context c) { return GBramsSmartEngine.isViAutoRecover(c); }
                    @Override public void set(Context c, boolean v) { GBramsSmartEngine.setViAutoRecover(c, v); }
                },
                null, toLangSettings));

        list.add(new SearchItem(
                "vi_enhanced_telex", AppleHigUi.IOS_TEAL, AppleHigUi.ICON_SPARKLE,
                "Telex tốc ký phụ âm kép (cc=ch, kk=kh)",
                "Bàn phím › Ngôn ngữ & Kiểu gõ",
                "telex toc ky phu am kep go cc thanh ch kk thanh kh tat phu am kep cc ch gg gi kk kh nn ng pp ph qq qu tt th uu uo",
                new BoolBinding() {
                    @Override public boolean get(Context c) { return GBramsSmartEngine.isViEnhancedTelex(c); }
                    @Override public void set(Context c, boolean v) { GBramsSmartEngine.setViEnhancedTelex(c, v); }
                },
                null, toLangSettings));

        list.add(new SearchItem(
                "vi_quick_prefix", AppleHigUi.IOS_ORANGE, AppleHigUi.ICON_HAND_TAP,
                "Gõ nhanh phụ âm đầu (f/j/w → ph/gi/qu)",
                "Bàn phím › Ngôn ngữ & Kiểu gõ",
                "go nhanh phu am dau go tat phu am dau f ph j gi w qu",
                new BoolBinding() {
                    @Override public boolean get(Context c) { return GBramsSmartEngine.isViQuickPrefix(c); }
                    @Override public void set(Context c, boolean v) { GBramsSmartEngine.setViQuickPrefix(c, v); }
                },
                null, toLangSettings));

        list.add(new SearchItem(
                "vi_quick_suffix", AppleHigUi.IOS_PURPLE, AppleHigUi.ICON_HAND_TAP,
                "Gõ nhanh phụ âm cuối (g/h/k → ng/nh/ch)",
                "Bàn phím › Ngôn ngữ & Kiểu gõ",
                "go nhanh phu am cuoi go tat phu am cuoi g ng h nh k ch",
                new BoolBinding() {
                    @Override public boolean get(Context c) { return GBramsSmartEngine.isViQuickSuffix(c); }
                    @Override public void set(Context c, boolean v) { GBramsSmartEngine.setViQuickSuffix(c, v); }
                },
                null, toLangSettings));

        list.add(new SearchItem(
                "japanese_keyboard_layout", AppleHigUi.IOS_RED, AppleHigUi.ICON_GLOBE,
                "Bố cục Romaji & Kana (QWERTY / 12 phím / Godan)",
                "Bàn phím › Ngôn ngữ & Kiểu gõ",
                "tieng nhat nhat ban japanese qwerty romaji kana hiragana kanji 12 phim godan 50 am viet tay bo cuc",
                null,
                new ValueProvider() {
                    @Override public String currentValue(Context c) {
                        return GBramsSmartEngine.getJaKeyboardLayoutLabel(c);
                    }
                },
                toLangSettings));

        list.add(new SearchItem(
                "korean_keyboard_layout", AppleHigUi.IOS_TEAL, AppleHigUi.ICON_GLOBE,
                "Bố cục Hangul (2-Bulsik / Đơn âm 단모음 / 10 phím)",
                "Bàn phím › Ngôn ngữ & Kiểu gõ",
                "tieng han han quoc korean hangul 2 bulsik two bulsik dubeolsik 두벌식 don am nguyen am don single vowel danmoeum 단모음 10 phim 10key cheonjiin 10키 천지인",
                null,
                new ValueProvider() {
                    @Override public String currentValue(Context c) {
                        return GBramsSmartEngine.getKoKeyboardLayoutLabel(c);
                    }
                },
                toLangSettings));

        list.add(new SearchItem(
                "dictionary", AppleHigUi.IOS_INDIGO, AppleHigUi.ICON_BOOK,
                "Từ điển cá nhân & Gõ tắt",
                "Bàn phím › Ngôn ngữ & Nhập liệu",
                "personal dictionary tu dien go tat shortcut viet tat them tu tat",
                null, null, gboardHeaderNav(GBramsEnginePrefs.HEADER_DICTIONARY)));

        list.add(new SearchItem(
                "number_row", AppleHigUi.IOS_TEAL, AppleHigUi.ICON_NUMBERS,
                "Hàng phím số (1–0)",
                "Bàn phím › Bố cục phím",
                "number row day so hang so tren cung 1234567890",
                engineBool(GBramsEnginePrefs.KEY_NUMBER_ROW, false),
                null, toTab3));

        list.add(new SearchItem(
                "numrow_emoji_swipe", AppleHigUi.IOS_YELLOW, AppleHigUi.ICON_SPARKLE,
                "Vuốt hàng số để mở emoji hay dùng",
                "Bàn phím › Bố cục phím",
                "vuot hang so emoji hay dung thuong dung bieu tuong cam xuc number row swipe emoji",
                new BoolBinding() {
                    @Override public boolean get(Context c) { return GBramsNumRowEmoji.isEnabled(c); }
                    @Override public void set(Context c, boolean v) { GBramsNumRowEmoji.setEnabled(c, v); }
                },
                null, toTab3));

        list.add(new SearchItem(
                "suggestion_strip", AppleHigUi.IOS_CYAN, AppleHigUi.ICON_SPARKLE,
                "Hiện thanh gợi ý & công cụ",
                "Bàn phím › Thanh gợi ý & Công cụ",
                "suggestion strip thanh cong cu goi y tu",
                engineBool(GBramsEnginePrefs.KEY_SUGGESTION_STRIP, true),
                null, toTab3));

        list.add(new SearchItem(
                "hide_word_suggestions", AppleHigUi.IOS_INDIGO, AppleHigUi.ICON_MAGIC,
                "Ẩn gợi ý từ (Giữ thanh công cụ)",
                "Bàn phím › Thanh gợi ý & Công cụ",
                "an goi y tu hide word suggestions giu thanh cong cu tat tu goi y",
                new BoolBinding() {
                    @Override public boolean get(Context c) { return GBramsEnginePrefs.isHideWordSuggestions(c); }
                    @Override public void set(Context c, boolean v) { GBramsEnginePrefs.setHideWordSuggestions(c, v); }
                },
                null, toTab3));

        list.add(new SearchItem(
                "hide_suggestion_dividers", AppleHigUi.IOS_GRAY, AppleHigUi.ICON_SLIDERS,
                "Ẩn vạch ngăn giữa các từ gợi ý",
                "Bàn phím › Thanh gợi ý & Công cụ › Thanh công cụ & Thao tác nhanh",
                "hide suggestion dividers an vach ngan giua cac tu goi y thanh goi y lien mach",
                new BoolBinding() {
                    @Override public boolean get(Context c) { return GBramsToolsUi.isHideSuggestionDividersEnabled(c); }
                    @Override public void set(Context c, boolean v) { GBramsToolsUi.setHideSuggestionDividersEnabled(c, v); }
                },
                null,
                new NavAction() {
                    @Override public void open(BramsSettingsActivity act) {
                        act.exitSearchMode();
                        GBramsToolsUi.openUnifiedSubPageByRoute(act, "toolbar_tools");
                    }
                }));

        list.add(new SearchItem(
                "access_point_count", AppleHigUi.IOS_TEAL, AppleHigUi.ICON_SLIDERS,
                "Số lượng công cụ trên thanh công cụ",
                "Bàn phím › Thanh gợi ý & Công cụ › Thanh công cụ & Thao tác nhanh",
                "access point count so luong cong cu tren thanh cong cu bieu tuong thanh cong cu 3 4 5 6 7 8",
                null,
                new ValueProvider() {
                    @Override public String currentValue(Context c) {
                        return c != null
                                ? GBramsToolsUi.formatAccessPointCountBadge(
                                        GBramsToolsUi.isAccessPointCountEnabled(c),
                                        GBramsToolsUi.getAccessPointCountValue(c))
                                : "Mặc định";
                    }
                },
                new NavAction() {
                    @Override public void open(BramsSettingsActivity act) {
                        act.exitSearchMode();
                        GBramsToolsUi.openUnifiedSubPageByRoute(act, "toolbar_tools");
                    }
                }));

        list.add(new SearchItem(
                "hint_labels", AppleHigUi.IOS_TEAL, AppleHigUi.ICON_FONT,
                "Hiện ký tự phụ ở góc phím",
                "Bàn phím › Bố cục phím",
                "ky tu phu ky hieu phu so nho goc phim an hien hint label secondary an ky tu phu",
                new BoolBinding() {
                    @Override public boolean get(Context c) { return BramsThemes.isHintLabelsVisible(c); }
                    @Override public void set(Context c, boolean v) { BramsThemes.setHintLabelsVisible(c, v); }
                },
                null, toTab3));

        list.add(new SearchItem(
                "long_press_keys", AppleHigUi.IOS_ORANGE, AppleHigUi.ICON_HAND_TAP,
                "Nhấn giữ phím chữ để nhập",
                "Bàn phím › Bố cục phím",
                "secondary digits symbols nhan giu phim de nhap so ky hieu phu @#&",
                null,
                new ValueProvider() {
                    @Override public String currentValue(Context c) {
                        return GBramsEnginePrefs.LONG_PRESS_LABELS_VI[GBramsEnginePrefs.getLongPressMode(c)];
                    }
                },
                toTab3));

        list.add(new SearchItem(
                "flick_symbols", AppleHigUi.IOS_BLUE, AppleHigUi.ICON_SPRING,
                "Vuốt xuống để nhập ký tự phụ",
                "Bàn phím › Bố cục phím",
                "flick symbols vuot phim ky hieu nhanh vuot xuong nhap so",
                new BoolBinding() {
                    @Override public boolean get(Context c) { return GBramsEnginePrefs.isFlickSymbols(c); }
                    @Override public void set(Context c, boolean v) { GBramsEnginePrefs.setFlickSymbols(c, v); }
                },
                null, toTab3));

        list.add(new SearchItem(
                "comma_period", AppleHigUi.IOS_GRAY, AppleHigUi.ICON_KEYBOARD,
                "Phím dấu câu cạnh phím cách",
                "Bàn phím › Bố cục phím",
                "comma period dau phay dau cham canh phim cach",
                null, null, toTab3));

        list.add(new SearchItem(
                "switch_key", AppleHigUi.IOS_BLUE, AppleHigUi.ICON_GLOBE,
                "Phím chuyển nhanh cạnh phím cách",
                "Bàn phím › Bố cục phím",
                "qua dia cau globe key emoji switch key an phim ngon ngu",
                null, null, toTab3));

        list.add(new SearchItem(
                "auto_correction", AppleHigUi.IOS_BLUE, AppleHigUi.ICON_MAGIC,
                "Tự động sửa từ",
                "Bàn phím › Gõ thông minh & Sửa lỗi",
                "auto correction tu dong sua tu sua loi chinh ta vua phai linh hoat tat",
                null,
                new ValueProvider() {
                    @Override public String currentValue(Context c) {
                        return GBramsSmartEngine.getAutoCorrectModeLabel(c);
                    }
                },
                toTab3));

        list.add(new SearchItem(
                "smart_spell_check", AppleHigUi.IOS_BLUE, AppleHigUi.ICON_MAGIC,
                "Kiểm tra chính tả thông minh",
                "Bàn phím › Gõ thông minh & Sửa lỗi",
                "spell check kiem tra chinh ta giu nguyen tu tieng anh viet tat song ngu",
                new BoolBinding() {
                    @Override public boolean get(Context c) { return GBramsSmartEngine.isSmartSpellCheckEnabled(c); }
                    @Override public void set(Context c, boolean v) { GBramsSmartEngine.setSmartSpellCheckEnabled(c, v); }
                },
                null, toTab3));

        list.add(new SearchItem(
                "spell_underline", AppleHigUi.IOS_RED, AppleHigUi.ICON_MAGIC,
                "Gạch chân đỏ từ sai chính tả",
                "Bàn phím › Gõ thông minh & Sửa lỗi",
                "gach chan do sai chinh ta spell underline red squiggle kiem tra chinh ta he thong",
                new BoolBinding() {
                    @Override public boolean get(Context c) { return GBramsSpellUnderline.isEnabled(c); }
                    @Override public void set(Context c, boolean v) { GBramsSpellUnderline.setEnabled(c, v); }
                },
                null, toTab3));

        list.add(new SearchItem(
                "habit_learning", AppleHigUi.IOS_PURPLE, AppleHigUi.ICON_SPARKLE,
                "Học từ & cụm từ theo thói quen",
                "Bàn phím › Gõ thông minh & Sửa lỗi",
                "habit learning hoc tu cum tu thoi quen su dung ngu canh goi y tu tiep theo hoan tac xoa",
                new BoolBinding() {
                    @Override public boolean get(Context c) { return GBramsSmartEngine.isHabitLearningEnabled(c); }
                    @Override public void set(Context c, boolean v) { GBramsSmartEngine.setHabitLearningEnabled(c, v); }
                },
                null, toTab3));

        list.add(new SearchItem(
                "bksp_instant_revert", AppleHigUi.IOS_ORANGE, AppleHigUi.ICON_MAGIC,
                "Xoá 1 lần là hoàn tác tự sửa",
                "Bàn phím › Gõ thông minh & Sửa lỗi",
                "xoa hoan tac tu sua backspace undo autocorrect dau cach tra lai tu goc",
                new BoolBinding() {
                    @Override public boolean get(Context c) { return GBramsSmartEngine.isInstantBackspaceRevert(c); }
                    @Override public void set(Context c, boolean v) { GBramsSmartEngine.setInstantBackspaceRevert(c, v); }
                },
                null, toTab3));

        list.add(new SearchItem(
                "auto_cap", AppleHigUi.IOS_GREEN, AppleHigUi.ICON_FONT,
                "Tự động viết hoa",
                "Bàn phím › Gõ thông minh & Sửa lỗi",
                "auto capitalization viet hoa dau cau",
                engineBool(GBramsEnginePrefs.KEY_AUTO_CAP, true),
                null, toTab3));

        list.add(new SearchItem(
                "double_space", AppleHigUi.IOS_INDIGO, AppleHigUi.ICON_KEYBOARD,
                "Phím tắt \".\" (Nhấn đúp cách)",
                "Bàn phím › Gõ thông minh & Cử chỉ",
                "double space period nhan dup phim cach ra dau cham",
                engineBool(GBramsEnginePrefs.KEY_DOUBLE_SPACE_PERIOD, true),
                null, toTab3));

        list.add(new SearchItem(
                "comma_auto_space", AppleHigUi.IOS_TEAL, AppleHigUi.ICON_KEYBOARD,
                "Dấu cách tự động sau dấu phẩy",
                "Bàn phím › Gõ thông minh & Sửa lỗi",
                "comma space auto space dau cach tu dong sau dau phay khoang trang phay",
                new BoolBinding() {
                    @Override public boolean get(Context c) { return GBramsEnginePrefs.isAutoSpaceAfterComma(c); }
                    @Override public void set(Context c, boolean v) { GBramsEnginePrefs.setAutoSpaceAfterComma(c, v); }
                },
                null, toTab3));

        list.add(new SearchItem(
                "period_auto_space", AppleHigUi.IOS_TEAL, AppleHigUi.ICON_KEYBOARD,
                "Dấu cách tự động sau dấu chấm",
                "Bàn phím › Gõ thông minh & Sửa lỗi",
                "period space auto space dau cach tu dong sau dau cham khoang trang cham",
                new BoolBinding() {
                    @Override public boolean get(Context c) { return GBramsEnginePrefs.isAutoSpaceAfterPeriod(c); }
                    @Override public void set(Context c, boolean v) { GBramsEnginePrefs.setAutoSpaceAfterPeriod(c, v); }
                },
                null, toTab3));

        list.add(new SearchItem(
                "glide_typing", AppleHigUi.IOS_CYAN, AppleHigUi.ICON_WAVE,
                "Trượt để nhập (Glide Typing)",
                "Bàn phím › Cử chỉ & Điều khiển con trỏ",
                "glide typing vuot chu nhap lieu cu chi",
                engineBool(GBramsEnginePrefs.KEY_GLIDE, true),
                null, toTab3));

        list.add(new SearchItem(
                "scrub_delete", AppleHigUi.IOS_PINK, AppleHigUi.ICON_HAND_TAP,
                "Trượt phím Xóa để xóa cả từ",
                "Bàn phím › Cử chỉ & Điều khiển con trỏ",
                "scrub delete vuot phim xoa backspace",
                engineBool(GBramsEnginePrefs.KEY_SCRUB_DELETE, true),
                null, toTab3));

        list.add(new SearchItem(
                "habit_stats", AppleHigUi.IOS_INDIGO, AppleHigUi.ICON_BOOK,
                "Dữ liệu thói quen đã học",
                "Bàn phím › Gõ thông minh & Sửa lỗi",
                "thong ke thoi quen da hoc tu vung da hoc cum tu ngu canh ngram lich su go",
                null,
                new ValueProvider() {
                    @Override public String currentValue(Context c) {
                        return c != null ? GBramsToolsUi.formatHabitSummaryBadge(c) : "";
                    }
                },
                new NavAction() {
                    @Override public void open(BramsSettingsActivity act) {
                        act.exitSearchAndSwitchTab(3);
                        GBramsToolsUi.openHabitStatsSubPage(act);
                    }
                }));

        list.add(new SearchItem(
                "clear_habit_data", AppleHigUi.IOS_RED, AppleHigUi.ICON_BOOK,
                "Xoá dữ liệu học thói quen",
                "Bàn phím › Gõ thông minh & Sửa lỗi › Dữ liệu thói quen đã học",
                "clear reset xoa du lieu hoc thoi quen dat lai tu vung ca nhan",
                null, null,
                new NavAction() {
                    @Override public void open(BramsSettingsActivity act) {
                        act.exitSearchAndSwitchTab(3);
                        GBramsTypingUi.showClearHabitConfirmDialog(act, null);
                    }
                }));

        list.add(new SearchItem(
                "clip_panel_cards", AppleHigUi.IOS_BLUE, AppleHigUi.ICON_CLIPBOARD,
                "Bảng nhớ tạm dạng thẻ (Ghi chú · Bảng nhớ tạm · Gõ tắt)",
                "Bàn phím › Bảng nhớ tạm",
                "bang nho tam dang the ghi chu note go tat clipboard tab the rong",
                new BoolBinding() {
                    @Override public boolean get(Context c) { return GBramsClipPanel.isEnabled(c); }
                    @Override public void set(Context c, boolean v) { GBramsClipPanel.setEnabled(c, v); }
                },
                null, gboardHeaderNav(GBramsEnginePrefs.HEADER_CLIPBOARD)));

        list.add(new SearchItem(
                "clipboard", AppleHigUi.IOS_ORANGE, AppleHigUi.ICON_CLIPBOARD,
                "Bảng nhớ tạm & Mẫu câu ghim sẵn",
                "Bàn phím › Thanh gợi ý & Công cụ",
                "clipboard sao chep copy paste dan lich su nho tam tat tu xoa 1 gio 10 muc gan nhat gioi han so luong ghim co dinh mau cau so cot",
                null,
                new ValueProvider() {
                    @Override public String currentValue(Context c) {
                        if (c == null) return "";
                        int m = GBramsToolsUi.getClipboardRetentionMode(c);
                        return m == GBramsToolsUi.CLIP_RETENTION_INFINITE
                                ? (GBramsToolsUi.getClipboardMaxCountValue(c) + " mục gần nhất")
                                : "Tự dọn";
                    }
                },
                gboardHeaderNav(GBramsEnginePrefs.HEADER_CLIPBOARD)));

        list.add(new SearchItem(
                "voice_typing", AppleHigUi.IOS_RED, AppleHigUi.ICON_MIC,
                "Nhập liệu bằng giọng nói",
                "Bàn phím › Ngôn ngữ & Nhập liệu",
                "voice typing micro doc van ban giong noi rambler ai giong noi nhap giong noi ai micro bluetooth tat tieng bip",
                null, null, gboardHeaderNav(GBramsEnginePrefs.HEADER_VOICE)));

        list.add(new SearchItem(
                "voice_rambler", AppleHigUi.IOS_PURPLE, AppleHigUi.ICON_SPARKLE,
                "Chế độ giọng nói AI Rambler",
                "Bàn phím › Ngôn ngữ & Nhập liệu › Nhập liệu bằng giọng nói",
                "rambler ai rambler jetson ai giong noi nhap giong noi ai ra lenh giong noi",
                null,
                new ValueProvider() {
                    @Override public String currentValue(Context c) {
                        int m = GBramsToolsUi.getVoiceDictationMode(c);
                        return GBramsToolsUi.VOICE_MODE_LABELS_VI[m];
                    }
                },
                gboardHeaderNav(GBramsEnginePrefs.HEADER_VOICE)));

        list.add(new SearchItem(
                "rambler_translate", AppleHigUi.IOS_BLUE, AppleHigUi.ICON_GLOBE,
                "Dịch câu vừa nói (AI Rambler)",
                "Bàn phím › Ngôn ngữ & Nhập liệu › Nhập liệu bằng giọng nói",
                "dich khi noi dich giong noi noi tieng viet ra tieng anh voice translate song ngu rambler",
                null, null, gboardHeaderNav(GBramsEnginePrefs.HEADER_VOICE)));

        list.add(new SearchItem(
                "rambler_style", AppleHigUi.IOS_PURPLE, AppleHigUi.ICON_FONT,
                "Phong cách viết & Từ riêng (AI Rambler)",
                "Bàn phím › Ngôn ngữ & Nhập liệu › Nhập liệu bằng giọng nói",
                "phong cach viet theo ung dung tu dien ca nhan ten rieng rambler tu can viet dung",
                null, null, gboardHeaderNav(GBramsEnginePrefs.HEADER_VOICE)));

        list.add(new SearchItem(
                "rambler_options", AppleHigUi.IOS_GREEN, AppleHigUi.ICON_MIC,
                "Thử lại, sửa đoạn chọn, nói để gửi (AI Rambler)",
                "Bàn phím › Ngôn ngữ & Nhập liệu › Nhập liệu bằng giọng nói",
                "tu thu lai mang yeu dung som sua doan dang chon ngu canh ung dung go tat sau khi noi gui di gui tin bang giong noi rambler",
                null, null, gboardHeaderNav(GBramsEnginePrefs.HEADER_VOICE)));

        list.add(new SearchItem(
                "rambler_wave", AppleHigUi.IOS_TEAL, AppleHigUi.ICON_SPARKLE,
                "Sóng âm khi nói (AI Rambler)",
                "Bàn phím › Ngôn ngữ & Nhập liệu › Nhập liệu bằng giọng nói",
                "song am rambler cot song cham hieu ung giong noi mau song",
                null, null, gboardHeaderNav(GBramsEnginePrefs.HEADER_VOICE)));

        list.add(new SearchItem(
                "emoji_gif", AppleHigUi.IOS_YELLOW, AppleHigUi.ICON_SMILE,
                "Emoji, Nhãn dán & GIF",
                "Bàn phím › Ngôn ngữ & Nhập liệu",
                "emoji sticker gif bieu tuong cam xuc nhan dan ghep emoji kitchen",
                null, null, gboardHeaderNav(GBramsEnginePrefs.HEADER_EXPRESSION)));

        list.add(new SearchItem(
                "translate", AppleHigUi.IOS_BLUE, AppleHigUi.ICON_TRANSLATE,
                "Dịch & Tìm kiếm nhanh",
                "Bàn phím › Thanh gợi ý & Công cụ",
                "google translate dich ngon ngu truc tiep",
                null, null, gboardHeaderNav(GBramsEnginePrefs.HEADER_TRANSLATE)));

        list.add(new SearchItem(
                "extensions", AppleHigUi.IOS_PURPLE, AppleHigUi.ICON_PUZZLE,
                "Thanh công cụ & Thao tác nhanh",
                "Bàn phím › Thanh gợi ý & Công cụ",
                "tien ich mo rong may tinh nhanh calculator thanh cong cu so luong cong cu chip bo tron nhan giu nhanh vuot xuong an ban phim swipe dismiss whatsapp enter",
                null, null,
                new NavAction() {
                    @Override public void open(BramsSettingsActivity act) {
                        act.exitSearchMode();
                        GBramsEnginePrefs.openAdvancedExtensions(act);
                    }
                }));

        list.add(new SearchItem(
                "crash_log", AppleHigUi.IOS_ORANGE, AppleHigUi.ICON_CLIPBOARD,
                "Nhật ký lỗi",
                "Bàn phím › Hệ thống & Quyền riêng tư",
                "nhat ky loi bao loi crash dung dot ngot tat vang app",
                null, null,
                new NavAction() {
                    @Override public void open(BramsSettingsActivity act) {
                        GBramsCrashLog.share(act);
                    }
                }));

        list.add(new SearchItem(
                "backup_export", AppleHigUi.IOS_BLUE, AppleHigUi.ICON_CLOUD_DOWNLOAD,
                "Sao lưu cài đặt & thói quen (.json)",
                "Bàn phím › Sao lưu & Khôi phục cài đặt",
                "sao luu cai dat du lieu hoc thoi quen xuat tep backup export json luu cau hinh chu de",
                null, null,
                new NavAction() {
                    @Override public void open(BramsSettingsActivity act) {
                        act.exitSearchAndSwitchTab(3);
                        act.startBackupExport();
                    }
                }));

        list.add(new SearchItem(
                "backup_restore", AppleHigUi.IOS_GREEN, AppleHigUi.ICON_SPARKLE,
                "Khôi phục cài đặt & thói quen (.json)",
                "Bàn phím › Sao lưu & Khôi phục cài đặt",
                "khoi phuc cai dat du lieu hoc thoi quen nhap tep restore import json nap cau hinh",
                null, null,
                new NavAction() {
                    @Override public void open(BramsSettingsActivity act) {
                        act.exitSearchAndSwitchTab(3);
                        act.startBackupImport();
                    }
                }));

        list.add(new SearchItem(
                "one_handed", AppleHigUi.IOS_GRAY, AppleHigUi.ICON_SLIDERS,
                "Chế độ một tay & Bàn phím rời",
                "Bàn phím › Bố cục phím",
                "one handed mode mot tay do cao ban phim chia doi ban phim vat ly phong to emoji",
                null, null, gboardHeaderNav(GBramsEnginePrefs.HEADER_PREFERENCES)));

        list.add(new SearchItem(
                "launcher_icon", AppleHigUi.IOS_GREEN, AppleHigUi.ICON_KEYBOARD,
                "Biểu tượng trên Màn hình chính",
                "Bàn phím › Hệ thống & Quyền riêng tư",
                "launcher icon an hien bieu tuong ung dung man hinh chinh",
                new BoolBinding() {
                    @Override public boolean get(Context c) { return GBramsEnginePrefs.isLauncherIconEnabled(c); }
                    @Override public void set(Context c, boolean v) { GBramsEnginePrefs.setLauncherIconEnabled(c, v); }
                },
                null, toTab3));

        list.add(new SearchItem(
                "privacy", AppleHigUi.IOS_GRAY, AppleHigUi.ICON_LOCK,
                "Quyền riêng tư",
                "Bàn phím › Hệ thống & Quyền riêng tư",
                "privacy bao mat du lieu an danh incognito nut an danh thu cong khong luu lich su",
                null, null, gboardHeaderNav(GBramsEnginePrefs.HEADER_PRIVACY)));

        list.add(new SearchItem(
                "updater", AppleHigUi.IOS_BLUE, AppleHigUi.ICON_CLOUD_DOWNLOAD,
                "Kiểm tra cập nhật",
                "Bàn phím › Hệ thống & Quyền riêng tư",
                "update cap nhat phien ban moi github releases ota",
                null,
                new ValueProvider() {
                    @Override public String currentValue(Context c) {
                        return c != null ? ("v" + GBramsUpdater.currentVersion(c)) : "";
                    }
                },
                new NavAction() {
                    @Override public void open(BramsSettingsActivity act) {
                        act.exitSearchAndSwitchTab(3);
                        GBramsUpdater.checkManual(act, null);
                    }
                }));

        list.add(new SearchItem(
                "donate", AppleHigUi.IOS_ORANGE, AppleHigUi.ICON_COFFEE,
                "Ủng hộ tác giả (Mời cà phê ☕)",
                "Bàn phím › Ủng hộ tác giả",
                "donate ung ho tac gia moi ca phe coffee tra sua pho mbbank mb bank vietqr qr napas 89988889993 nguyen quoc hung nuoi tac gia",
                null,
                new ValueProvider() {
                    @Override public String currentValue(Context c) {
                        return GBramsDonateUi.BANK_SHORT;
                    }
                },
                new NavAction() {
                    @Override public void open(BramsSettingsActivity act) {
                        act.exitSearchAndOpenDonate();
                    }
                }));

        list.add(new SearchItem(
                "test_keyboard", AppleHigUi.IOS_BLUE, AppleHigUi.ICON_KEYBOARD,
                "Gõ thử bàn phím trực tiếp",
                "Thanh tiêu đề › Gõ thử",
                "test keyboard go thu nhap thu xem truoc ban phim",
                null, null,
                new NavAction() {
                    @Override public void open(BramsSettingsActivity act) {
                        act.exitSearchMode();
                        act.openTestDrawerForPreview();
                    }
                }));

        return list;
    }

    public static void populateSearchResults(
            final BramsSettingsActivity act,
            final LinearLayout host,
            String rawQuery) {
        final AppleHigUi.HigPalette p = act.hig;
        host.removeAllViews();

        List<SearchItem> catalog = buildCatalog(act);
        List<SearchItem> hits = search(catalog, rawQuery);

        if (hits.isEmpty()) {
            TextView empty = AppleHigUi.label(
                    act,
                    "Không tìm thấy chức năng phù hợp cho “" + (rawQuery != null ? rawQuery.trim() : "") + "”.",
                    14.5f, p.secondaryLabel, 0);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(p.px(16f), p.px(36f), p.px(16f), p.px(36f));
            host.addView(empty, new LinearLayout.LayoutParams(MATCH, WRAP));
            return;
        }

        AppleHigUi.addSectionHeader(p, host, "Kết quả tìm kiếm (" + hits.size() + ")");
        LinearLayout card = AppleHigUi.createInsetCard(p);

        for (int i = 0, n = hits.size(); i < n; i++) {
            final SearchItem item = hits.get(i);
            if (item.isToggle()) {
                addHybridToggleSearchRow(act, p, card, item);
            } else {
                String rightVal = item.valueProvider != null ? item.valueProvider.currentValue(act) : null;
                AppleHigUi.addNavigationRow(
                        p, card, item.badgeColor, item.iconPath,
                        item.title, item.breadcrumb, rightVal,
                        new Runnable() {
                            @Override
                            public void run() {
                                if (item.action != null) {
                                    item.action.open(act);
                                }
                            }
                        });
            }
        }
        AppleHigUi.mountInsetCard(p, host, card);
        AppleHigUi.addSectionFooter(
                p, host,
                "Chạm vào công tắc để bật/tắt nhanh, hoặc chạm vào tên mục để đi tới màn hình chi tiết.");
    }

    private static void addHybridToggleSearchRow(
            final BramsSettingsActivity act,
            final AppleHigUi.HigPalette p,
            LinearLayout card,
            final SearchItem item) {
        AppleHigUi.addInsetSeparator(p, card, true);

        LinearLayout row = new LinearLayout(act);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(p.px(50f));
        row.setPadding(p.px(16f), p.px(10f), p.px(14f), p.px(10f));
        row.setClickable(true);
        AppleHigUi.applyRowRipple(act, row, p);

        FrameLayout badge = AppleHigUi.createSquircleBadge(p, item.badgeColor, item.iconPath);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(p.px(AppleHigUi.BADGE_DP), p.px(AppleHigUi.BADGE_DP));
        blp.rightMargin = p.px(12f);
        row.addView(badge, blp);

        LinearLayout textCol = new LinearLayout(act);
        textCol.setOrientation(LinearLayout.VERTICAL);
        textCol.addView(AppleHigUi.label(act, item.title, 16f, p.label, 1));
        if (item.breadcrumb != null && !item.breadcrumb.isEmpty()) {
            TextView sub = AppleHigUi.label(act, item.breadcrumb, 12.5f, p.secondaryLabel, 0);
            sub.setPadding(0, p.px(2f), p.px(8f), 0);
            textCol.addView(sub);
        }
        row.addView(textCol, new LinearLayout.LayoutParams(0, WRAP, 1f));

        boolean initChecked = false;
        try {
            initChecked = item.toggle.get(act);
        } catch (Throwable ignore) {}

        final AppleHigUi.HigSwitchView sw = new AppleHigUi.HigSwitchView(p, initChecked);
        sw.setClickable(true);
        sw.setListener(new AppleHigUi.ToggleListener() {
            @Override
            public void onToggle(boolean checked) {
                try {
                    item.toggle.set(act, checked);
                    act.onSearchToggleMutated();
                } catch (Throwable ignore) {}
            }
        });
        sw.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                sw.toggleFromUser();
            }
        });
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(p.px(51f), p.px(31f));
        slp.leftMargin = p.px(8f);
        row.addView(sw, slp);

        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                BramsSound.playFx(act, BramsSound.FX_SWITCH);
                if (item.action != null) {
                    item.action.open(act);
                }
            }
        });
        card.addView(row, new LinearLayout.LayoutParams(MATCH, WRAP));
    }

    private static NavAction tabNav(final int tabIdx) {
        return new NavAction() {
            @Override
            public void open(BramsSettingsActivity act) {
                act.exitSearchAndSwitchTab(tabIdx);
            }
        };
    }

    private static NavAction gboardHeaderNav(final int headerResId) {
        return new NavAction() {
            @Override
            public void open(BramsSettingsActivity act) {
                act.exitSearchAndSwitchTab(3);
                GBramsEnginePrefs.openGboardSubPage(act, headerResId);
            }
        };
    }

    private static BoolBinding bramsBool(final String key, final boolean defVal) {
        return new BoolBinding() {
            @Override
            public boolean get(Context c) {
                SharedPreferences sp = BramsPrefs.get(c);
                return sp != null ? sp.getBoolean(key, defVal) : defVal;
            }
            @Override
            public void set(Context c, boolean v) {
                SharedPreferences sp = BramsPrefs.get(c);
                if (sp != null) sp.edit().putBoolean(key, v).apply();
            }
        };
    }

    private static BoolBinding engineBool(final String key, final boolean defVal) {
        return new BoolBinding() {
            @Override
            public boolean get(Context c) {
                return GBramsEnginePrefs.getBool(c, key, defVal);
            }
            @Override
            public void set(Context c, boolean v) {
                GBramsEnginePrefs.putBool(c, key, v);
            }
        };
    }
}
