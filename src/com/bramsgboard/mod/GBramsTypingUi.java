package com.bramsgboard.mod;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.provider.Settings;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.inputmethod.InputMethodManager;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.ref.WeakReference;

/**
 * Tab 4 ("Bàn phím") of GBrams 1.0.2 — Apple HIG unified keyboard, language, layout,
 * smart typing, gesture, and tool settings (eliminating Gboard vs Brams fragmentation).
 */
public final class GBramsTypingUi {
    private static WeakReference<Runnable> sResumeRefresh;

    private GBramsTypingUi() {}

    public static void onActivityResume() {
        Runnable r = sResumeRefresh != null ? sResumeRefresh.get() : null;
        if (r != null) r.run();
    }

    public static String buildProductFooterText(String version) {
        String ver = (version != null && !version.isEmpty()) ? version : AppleHigUi.GBRAMS_VERSION;
        return "GBrams " + ver + "\nMod by Nguyễn Quốc Hưng";
    }

    public static void populateTypingTab(final BramsSettingsActivity act, final LinearLayout host) {
        final AppleHigUi.HigPalette p = act.hig;
        final Context ctx = act;

        // 0. Optional IME Activation / Default-Selection Callout (shown only if GBrams isn't active IME)
        final LinearLayout setupHost = new LinearLayout(ctx);
        setupHost.setOrientation(LinearLayout.VERTICAL);
        host.addView(setupHost, new LinearLayout.LayoutParams(AppleHigUi.MATCH, AppleHigUi.WRAP));

        // 1. NGÔN NGỮ & NHẬP LIỆU (cách đưa chữ vào: kiểu gõ, gõ tắt, giọng nói, emoji)
        AppleHigUi.addSectionHeader(p, host, "Ngôn ngữ & Nhập liệu");
        LinearLayout langCard = AppleHigUi.createInsetCard(p);
        final TextView langVal = AppleHigUi.addNavigationRow(
                p, langCard, AppleHigUi.IOS_BLUE, AppleHigUi.ICON_GLOBE,
                "Ngôn ngữ & Kiểu gõ",
                "Chọn 1 hoặc nhiều ngôn ngữ · Telex · VNI · Đa hệ chữ",
                GBramsEnginePrefs.activeLanguageSummary(ctx),
                new Runnable() {
                    @Override
                    public void run() {
                        act.openLanguageSettingsSubPage();
                    }
                });
        AppleHigUi.addNavigationRow(
                p, langCard, AppleHigUi.IOS_INDIGO, AppleHigUi.ICON_BOOK,
                "Từ điển cá nhân & Gõ tắt",
                "Quản lý từ gõ tắt nhanh và từ vựng riêng",
                "Gõ tắt",
                new Runnable() {
                    @Override
                    public void run() {
                        GBramsToolsUi.openUnifiedSubPageByRoute(act, "dict");
                    }
                });
        AppleHigUi.addNavigationRow(
                p, langCard, AppleHigUi.IOS_RED, AppleHigUi.ICON_MIC,
                "Nhập liệu bằng giọng nói",
                null,
                null,
                new Runnable() {
                    @Override
                    public void run() {
                        GBramsEnginePrefs.openGboardSubPage(ctx, GBramsEnginePrefs.HEADER_VOICE);
                    }
                });
        AppleHigUi.addNavigationRow(
                p, langCard, AppleHigUi.IOS_YELLOW, AppleHigUi.ICON_SMILE,
                "Emoji, Nhãn dán & GIF",
                null,
                null,
                new Runnable() {
                    @Override
                    public void run() {
                        GBramsEnginePrefs.openGboardSubPage(ctx, GBramsEnginePrefs.HEADER_EXPRESSION);
                    }
                });
        AppleHigUi.mountInsetCard(p, host, langCard);
        AppleHigUi.addSectionFooter(
                p, host,
                "Tích hợp nhân gõ Tiếng Việt mới (Telex, Telex đơn giản, VNI), tự động sửa lỗi chính tả theo vị trí chạm và học thói quen sử dụng cá nhân.");

        // 2. BỐ CỤC & KÝ HIỆU TRÊN PHÍM (cỡ chữ / phím trống nằm ở tab Giao diện của từng chế độ)
        AppleHigUi.addSectionHeader(p, host, "Bố cục & Ký hiệu trên phím");
        LinearLayout layoutCard = AppleHigUi.createInsetCard(p);

        AppleHigUi.addSwitchRow(
                p, layoutCard, AppleHigUi.IOS_TEAL, AppleHigUi.ICON_NUMBERS,
                "Hàng phím số (1–0)",
                null,
                GBramsEnginePrefs.getBool(ctx, GBramsEnginePrefs.KEY_NUMBER_ROW, false),
                new AppleHigUi.ToggleListener() {
                    @Override
                    public void onToggle(boolean checked) {
                        GBramsEnginePrefs.putBool(ctx, GBramsEnginePrefs.KEY_NUMBER_ROW, checked);
                    }
                });

        AppleHigUi.addSwitchRow(
                p, layoutCard, AppleHigUi.IOS_YELLOW, AppleHigUi.ICON_SPARKLE,
                "Vuốt hàng số để mở emoji hay dùng",
                "Khi bật hàng phím số: vuốt ngang hàng 1–0 để đổi thành hàng emoji dùng nhiều nhất, "
                        + "chạm để chèn, vuốt lại để về hàng số",
                GBramsNumRowEmoji.isEnabled(ctx),
                new AppleHigUi.ToggleListener() {
                    @Override
                    public void onToggle(boolean checked) {
                        GBramsNumRowEmoji.setEnabled(ctx, checked);
                    }
                });

        AppleHigUi.addSwitchRow(
                p, layoutCard, AppleHigUi.IOS_TEAL, AppleHigUi.ICON_FONT,
                "Hiện ký tự phụ trên phím",
                "Số và ký hiệu nhỏ ở góc phím. Tắt để phím gọn hơn, nhấn giữ vẫn nhập được",
                BramsThemes.isHintLabelsVisible(ctx),
                new AppleHigUi.ToggleListener() {
                    @Override
                    public void onToggle(boolean checked) {
                        BramsThemes.setHintLabelsVisible(ctx, checked);
                    }
                });

        final AppleHigUi.HigSwitchView digitSw = AppleHigUi.addSwitchRow(
                p, layoutCard, AppleHigUi.IOS_ORANGE, AppleHigUi.ICON_HAND_TAP,
                "Nhấn giữ phím để nhập số",
                null,
                GBramsEnginePrefs.isDigitHintsUnified(ctx),
                new AppleHigUi.ToggleListener() {
                    @Override
                    public void onToggle(boolean checked) {
                        GBramsEnginePrefs.setDigitHintsUnified(ctx, checked);
                    }
                });

        final AppleHigUi.HigSwitchView symSw = AppleHigUi.addSwitchRow(
                p, layoutCard, AppleHigUi.IOS_PURPLE, AppleHigUi.ICON_FONT,
                "Nhấn giữ phím để nhập ký hiệu",
                null,
                GBramsEnginePrefs.isSymbolHintsUnified(ctx),
                new AppleHigUi.ToggleListener() {
                    @Override
                    public void onToggle(boolean checked) {
                        GBramsEnginePrefs.setSymbolHintsUnified(ctx, checked);
                    }
                });

        AppleHigUi.addSwitchRow(
                p, layoutCard, AppleHigUi.IOS_BLUE, AppleHigUi.ICON_SPRING,
                "Vuốt phím để nhập ký hiệu nhanh",
                "Vuốt nhẹ xuống trên phím chữ để nhập ngay số hoặc ký hiệu phụ",
                GBramsEnginePrefs.getBool(ctx, GBramsEnginePrefs.KEY_FLICK_SYMBOLS, false),
                new AppleHigUi.ToggleListener() {
                    @Override
                    public void onToggle(boolean checked) {
                        GBramsEnginePrefs.putBool(ctx, GBramsEnginePrefs.KEY_FLICK_SYMBOLS, checked);
                        if (checked
                                && !GBramsEnginePrefs.isDigitHintsUnified(ctx)
                                && !GBramsEnginePrefs.isSymbolHintsUnified(ctx)) {
                            GBramsEnginePrefs.setDigitHintsUnified(ctx, true);
                            if (digitSw != null) digitSw.setChecked(true, true);
                        }
                    }
                });

        AppleHigUi.addSwitchRow(
                p, layoutCard, AppleHigUi.IOS_GRAY, AppleHigUi.ICON_KEYBOARD,
                "Phím dấu phẩy (,)",
                null,
                GBramsEnginePrefs.getBool(ctx, GBramsEnginePrefs.KEY_COMMA, true),
                new AppleHigUi.ToggleListener() {
                    @Override
                    public void onToggle(boolean checked) {
                        GBramsEnginePrefs.putBool(ctx, GBramsEnginePrefs.KEY_COMMA, checked);
                    }
                });

        AppleHigUi.addSwitchRow(
                p, layoutCard, AppleHigUi.IOS_GRAY, AppleHigUi.ICON_KEYBOARD,
                "Phím dấu chấm (.)",
                null,
                GBramsEnginePrefs.getBool(ctx, GBramsEnginePrefs.KEY_PERIOD, true),
                new AppleHigUi.ToggleListener() {
                    @Override
                    public void onToggle(boolean checked) {
                        GBramsEnginePrefs.putBool(ctx, GBramsEnginePrefs.KEY_PERIOD, checked);
                    }
                });

        // Unified 3-Way Switch Key Control (replaces Gboard's 2 conflicting toggles!)
        AppleHigUi.addInsetSeparator(p, layoutCard, true);
        LinearLayout swKeyBox = new LinearLayout(ctx);
        swKeyBox.setOrientation(LinearLayout.VERTICAL);
        swKeyBox.setPadding(p.px(16f), p.px(11f), p.px(14f), p.px(12f));
        TextView swKeyTitle = AppleHigUi.label(ctx, "Phím chuyển nhanh cạnh phím cách", 15f, p.label, 0);
        swKeyTitle.setPadding(0, 0, 0, p.px(8f));
        swKeyBox.addView(swKeyTitle);
        LinearLayout swSeg = AppleHigUi.createSegmentedControl(
                p,
                new String[]{"Quả địa cầu", "Emoji", "Ẩn"},
                GBramsEnginePrefs.getSwitchKeyMode(ctx),
                new AppleHigUi.SegmentListener() {
                    @Override
                    public void onSelect(int index) {
                        GBramsEnginePrefs.setSwitchKeyMode(ctx, index);
                    }
                });
        swKeyBox.addView(swSeg, new LinearLayout.LayoutParams(AppleHigUi.MATCH, AppleHigUi.WRAP));
        layoutCard.addView(swKeyBox, new LinearLayout.LayoutParams(AppleHigUi.MATCH, AppleHigUi.WRAP));

        AppleHigUi.addNavigationRow(
                p, layoutCard, AppleHigUi.IOS_GRAY, AppleHigUi.ICON_SLIDERS,
                "Chế độ một tay & Bàn phím rời",
                "Một tay, bàn phím gập, phóng to emoji & bàn phím vật lý",
                null,
                new Runnable() {
                    @Override
                    public void run() {
                        GBramsEnginePrefs.openGboardSubPage(ctx, GBramsEnginePrefs.HEADER_PREFERENCES);
                    }
                });

        AppleHigUi.mountInsetCard(p, host, layoutCard);
        AppleHigUi.addSectionFooter(
                p, host,
                "Các tùy chọn ký hiệu phụ được đồng bộ trực tiếp giữa bộ giải mã và lớp vẽ nắp phím 3D.");

        // 3. THANH GỢI Ý & CÔNG CỤ (mọi thứ hiển thị phía trên bàn phím)
        AppleHigUi.addSectionHeader(p, host, "Thanh gợi ý & Công cụ");
        LinearLayout barCard = AppleHigUi.createInsetCard(p);

        final AppleHigUi.HigSwitchView stripSw = AppleHigUi.addSwitchRow(
                p, barCard, AppleHigUi.IOS_CYAN, AppleHigUi.ICON_SPARKLE,
                "Hiện thanh gợi ý & công cụ",
                null,
                GBramsEnginePrefs.getBool(ctx, GBramsEnginePrefs.KEY_SUGGESTION_STRIP, true),
                new AppleHigUi.ToggleListener() {
                    @Override
                    public void onToggle(boolean checked) {
                        GBramsEnginePrefs.putBool(ctx, GBramsEnginePrefs.KEY_SUGGESTION_STRIP, checked);
                    }
                });

        AppleHigUi.addSwitchRow(
                p, barCard, AppleHigUi.IOS_INDIGO, AppleHigUi.ICON_MAGIC,
                "Ẩn gợi ý từ",
                "Giữ nguyên thanh công cụ truy cập nhanh phía trên",
                GBramsEnginePrefs.isHideWordSuggestions(ctx),
                new AppleHigUi.ToggleListener() {
                    @Override
                    public void onToggle(boolean checked) {
                        GBramsEnginePrefs.setHideWordSuggestions(ctx, checked);
                        if (checked && stripSw != null) {
                            stripSw.setChecked(true, true);
                        }
                    }
                });

        AppleHigUi.addNavigationRow(
                p, barCard, AppleHigUi.IOS_TEAL, AppleHigUi.ICON_SLIDERS,
                "Thanh công cụ & Thao tác nhanh",
                "Số công cụ (3–8), kiểu chip gợi ý, máy tính nhanh, nhấn giữ & vuốt ẩn bàn phím",
                GBramsToolsUi.formatAccessPointCountBadge(
                        GBramsToolsUi.isAccessPointCountEnabled(ctx),
                        GBramsToolsUi.getAccessPointCountValue(ctx)),
                new Runnable() {
                    @Override
                    public void run() {
                        GBramsToolsUi.openUnifiedSubPageByRoute(act, "toolbar_tools");
                    }
                });

        AppleHigUi.addNavigationRow(
                p, barCard, AppleHigUi.IOS_ORANGE, AppleHigUi.ICON_CLIPBOARD,
                "Bảng nhớ tạm",
                null,
                null,
                new Runnable() {
                    @Override
                    public void run() {
                        GBramsEnginePrefs.openGboardSubPage(ctx, GBramsEnginePrefs.HEADER_CLIPBOARD);
                    }
                });
        AppleHigUi.addNavigationRow(
                p, barCard, AppleHigUi.IOS_BLUE, AppleHigUi.ICON_TRANSLATE,
                "Dịch & Tìm kiếm nhanh",
                "Đề xuất dịch khi sao chép ngoại ngữ · cửa sổ tìm kiếm nổi",
                null,
                new Runnable() {
                    @Override
                    public void run() {
                        GBramsEnginePrefs.openGboardSubPage(ctx, GBramsEnginePrefs.HEADER_TRANSLATE);
                    }
                });
        AppleHigUi.mountInsetCard(p, host, barCard);

        // 4. GÕ THÔNG MINH & SỬA LỖI (Telex phụ âm kép nằm trong Ngôn ngữ & Kiểu gõ › Quy tắc bỏ dấu)
        AppleHigUi.addSectionHeader(p, host, "Gõ thông minh & Sửa lỗi");
        LinearLayout smartCard = AppleHigUi.createInsetCard(p);

        LinearLayout autoCorrBox = new LinearLayout(ctx);
        autoCorrBox.setOrientation(LinearLayout.VERTICAL);
        autoCorrBox.setPadding(p.px(16f), p.px(12f), p.px(14f), p.px(12f));
        TextView autoCorrTitle = AppleHigUi.label(ctx, "Tự động sửa từ thông minh", 15f, p.label, 0);
        autoCorrBox.addView(autoCorrTitle);
        TextView autoCorrSub = AppleHigUi.label(
                ctx,
                "Tự sửa lỗi gõ sai & dấu Tiếng Việt theo ngữ cảnh câu",
                12.5f,
                p.secondaryLabel,
                0);
        autoCorrSub.setPadding(0, p.px(2f), 0, p.px(8f));
        autoCorrBox.addView(autoCorrSub);
        LinearLayout autoCorrSeg = AppleHigUi.createSegmentedControl(
                p,
                GBramsSmartEngine.MODE_LABELS_VI,
                GBramsSmartEngine.getAutoCorrectMode(ctx),
                new AppleHigUi.SegmentListener() {
                    @Override
                    public void onSelect(int index) {
                        GBramsSmartEngine.setAutoCorrectMode(ctx, index);
                    }
                });
        autoCorrBox.addView(autoCorrSeg, new LinearLayout.LayoutParams(AppleHigUi.MATCH, AppleHigUi.WRAP));
        smartCard.addView(autoCorrBox, new LinearLayout.LayoutParams(AppleHigUi.MATCH, AppleHigUi.WRAP));

        AppleHigUi.addSwitchRow(
                p, smartCard, AppleHigUi.IOS_BLUE, AppleHigUi.ICON_MAGIC,
                "Kiểm tra chính tả thông minh",
                "Giữ nguyên từ tiếng Anh & từ viết tắt khi gõ Tiếng Việt",
                GBramsSmartEngine.isSmartSpellCheckEnabled(ctx),
                new AppleHigUi.ToggleListener() {
                    @Override
                    public void onToggle(boolean checked) {
                        GBramsSmartEngine.setSmartSpellCheckEnabled(ctx, checked);
                    }
                });

        AppleHigUi.addSwitchRow(
                p, smartCard, AppleHigUi.IOS_RED, AppleHigUi.ICON_MAGIC,
                "Gạch chân đỏ từ sai chính tả",
                "Tắt (mặc định): ô nhập không còn gạch đỏ dưới từ, kể cả từ tiếng Việt. "
                        + "Áp dụng khi GBrams là trình kiểm tra chính tả của hệ thống; mở lại ô nhập để thấy thay đổi",
                GBramsSpellUnderline.isEnabled(ctx),
                new AppleHigUi.ToggleListener() {
                    @Override
                    public void onToggle(boolean checked) {
                        GBramsSpellUnderline.setEnabled(ctx, checked);
                    }
                });

        AppleHigUi.addSwitchRow(
                p, smartCard, AppleHigUi.IOS_ORANGE, AppleHigUi.ICON_MAGIC,
                "Xoá 1 lần là hoàn tác tự sửa",
                "Tắt (mặc định): sau khi tự sửa, nhấn Xoá lần 1 chỉ xoá dấu cách và giữ từ đã sửa "
                        + "(gõ tiếp ; , . ngay được); nhấn Xoá lần 2 mới trả lại từ gõ gốc",
                GBramsSmartEngine.isInstantBackspaceRevert(ctx),
                new AppleHigUi.ToggleListener() {
                    @Override
                    public void onToggle(boolean checked) {
                        GBramsSmartEngine.setInstantBackspaceRevert(ctx, checked);
                    }
                });

        AppleHigUi.addSwitchRow(
                p, smartCard, AppleHigUi.IOS_GREEN, AppleHigUi.ICON_FONT,
                "Tự động viết hoa",
                null,
                GBramsEnginePrefs.getBool(ctx, GBramsEnginePrefs.KEY_AUTO_CAP, true),
                new AppleHigUi.ToggleListener() {
                    @Override
                    public void onToggle(boolean checked) {
                        GBramsEnginePrefs.putBool(ctx, GBramsEnginePrefs.KEY_AUTO_CAP, checked);
                    }
                });

        AppleHigUi.addSwitchRow(
                p, smartCard, AppleHigUi.IOS_INDIGO, AppleHigUi.ICON_KEYBOARD,
                "Phím tắt \".\" (Nhấn đúp cách)",
                null,
                GBramsEnginePrefs.getBool(ctx, GBramsEnginePrefs.KEY_DOUBLE_SPACE_PERIOD, true),
                new AppleHigUi.ToggleListener() {
                    @Override
                    public void onToggle(boolean checked) {
                        GBramsEnginePrefs.putBool(ctx, GBramsEnginePrefs.KEY_DOUBLE_SPACE_PERIOD, checked);
                    }
                });

        AppleHigUi.addSwitchRow(
                p, smartCard, AppleHigUi.IOS_TEAL, AppleHigUi.ICON_KEYBOARD,
                "Dấu cách tự động sau dấu phẩy",
                "Tự thêm dấu cách ngay sau khi gõ dấu phẩy (,)",
                GBramsEnginePrefs.isAutoSpaceAfterComma(ctx),
                new AppleHigUi.ToggleListener() {
                    @Override
                    public void onToggle(boolean checked) {
                        GBramsEnginePrefs.setAutoSpaceAfterComma(ctx, checked);
                    }
                });

        AppleHigUi.addSwitchRow(
                p, smartCard, AppleHigUi.IOS_TEAL, AppleHigUi.ICON_KEYBOARD,
                "Dấu cách tự động sau dấu chấm",
                "Tự thêm dấu cách ngay sau khi gõ dấu chấm (.)",
                GBramsEnginePrefs.isAutoSpaceAfterPeriod(ctx),
                new AppleHigUi.ToggleListener() {
                    @Override
                    public void onToggle(boolean checked) {
                        GBramsEnginePrefs.setAutoSpaceAfterPeriod(ctx, checked);
                    }
                });

        AppleHigUi.addSwitchRow(
                p, smartCard, AppleHigUi.IOS_PURPLE, AppleHigUi.ICON_SPARKLE,
                "Học từ & cụm từ theo thói quen",
                "Tự học cách dùng từ cá nhân & hoàn tác tức thì khi nhấn Xoá",
                GBramsSmartEngine.isHabitLearningEnabled(ctx),
                new AppleHigUi.ToggleListener() {
                    @Override
                    public void onToggle(boolean checked) {
                        GBramsSmartEngine.setHabitLearningEnabled(ctx, checked);
                    }
                });

        final TextView[] habitStatsValRef = new TextView[1];
        habitStatsValRef[0] = AppleHigUi.addNavigationRow(
                p, smartCard, AppleHigUi.IOS_INDIGO, AppleHigUi.ICON_BOOK,
                "Dữ liệu thói quen đã học",
                "Xem thống kê từ vựng, cụm ngữ cảnh đã ghi nhớ & xoá dữ liệu học",
                GBramsToolsUi.formatHabitSummaryBadge(ctx),
                new Runnable() {
                    @Override
                    public void run() {
                        GBramsToolsUi.openHabitStatsSubPage(act);
                    }
                });

        AppleHigUi.mountInsetCard(p, host, smartCard);

        // 5. CỬ CHỈ & ĐIỀU KHIỂN CON TRỎ
        AppleHigUi.addSectionHeader(p, host, "Cử chỉ & Điều khiển con trỏ");
        LinearLayout gestureCard = AppleHigUi.createInsetCard(p);

        LinearLayout spaceBox = new LinearLayout(ctx);
        spaceBox.setOrientation(LinearLayout.VERTICAL);
        spaceBox.setPadding(p.px(16f), p.px(12f), p.px(14f), p.px(12f));
        TextView spaceTitle = AppleHigUi.label(ctx, "Cử chỉ phím cách Brams", 15f, p.label, 0);
        spaceBox.addView(spaceTitle);
        TextView spaceSub = AppleHigUi.label(
                ctx,
                "Vuốt ngang nhanh đổi ngôn ngữ hoặc trượt thước · Giữ 350ms bật bàn di chuột 2 chiều",
                12.5f,
                p.secondaryLabel,
                0);
        spaceSub.setPadding(0, p.px(2f), 0, p.px(8f));
        spaceBox.addView(spaceSub);
        LinearLayout spaceSeg = AppleHigUi.createSegmentedControl(
                p,
                BramsSpacebarController.SWIPE_MODE_LABELS_VI,
                BramsSpacebarController.swipeModeIndex(BramsSpacebarController.getSwipeMode(ctx)),
                new AppleHigUi.SegmentListener() {
                    @Override
                    public void onSelect(int index) {
                        BramsSpacebarController.setSwipeMode(ctx, BramsSpacebarController.SWIPE_MODE_IDS[index]);
                    }
                });
        spaceBox.addView(spaceSeg, new LinearLayout.LayoutParams(AppleHigUi.MATCH, AppleHigUi.WRAP));
        gestureCard.addView(spaceBox, new LinearLayout.LayoutParams(AppleHigUi.MATCH, AppleHigUi.WRAP));

        AppleHigUi.addSwitchRow(
                p, gestureCard, AppleHigUi.IOS_CYAN, AppleHigUi.ICON_WAVE,
                "Trượt để nhập (Glide Typing)",
                null,
                GBramsEnginePrefs.getBool(ctx, GBramsEnginePrefs.KEY_GLIDE, true),
                new AppleHigUi.ToggleListener() {
                    @Override
                    public void onToggle(boolean checked) {
                        GBramsEnginePrefs.putBool(ctx, GBramsEnginePrefs.KEY_GLIDE, checked);
                    }
                });

        AppleHigUi.addSwitchRow(
                p, gestureCard, AppleHigUi.IOS_PINK, AppleHigUi.ICON_HAND_TAP,
                "Trượt phím Xóa để xóa cả từ",
                null,
                GBramsEnginePrefs.getBool(ctx, GBramsEnginePrefs.KEY_SCRUB_DELETE, true),
                new AppleHigUi.ToggleListener() {
                    @Override
                    public void onToggle(boolean checked) {
                        GBramsEnginePrefs.putBool(ctx, GBramsEnginePrefs.KEY_SCRUB_DELETE, checked);
                    }
                });

        AppleHigUi.mountInsetCard(p, host, gestureCard);

        // 6. SAO LƯU & KHÔI PHỤC CÀI ĐẶT (100% Full GBrams + Liquid + Engine State)
        AppleHigUi.addSectionHeader(p, host, "Sao lưu & Khôi phục cài đặt");
        LinearLayout backupCard = AppleHigUi.createInsetCard(p);

        AppleHigUi.addNavigationRow(
                p, backupCard, AppleHigUi.IOS_BLUE, AppleHigUi.ICON_CLOUD_DOWNLOAD,
                "Sao lưu cài đặt & thói quen ra tệp",
                "Lưu chủ đề, âm phím, LED RGB, ngôn ngữ, kiểu gõ & dữ liệu học thói quen (.json)",
                "Xuất tệp",
                new Runnable() {
                    @Override
                    public void run() {
                        act.startBackupExport();
                    }
                });

        AppleHigUi.addNavigationRow(
                p, backupCard, AppleHigUi.IOS_GREEN, AppleHigUi.ICON_SPARKLE,
                "Khôi phục cài đặt & thói quen từ tệp",
                "Nhập tệp sao lưu (.json), khôi phục cài đặt & dữ liệu học thói quen ngay lập tức",
                "Nhập tệp",
                new Runnable() {
                    @Override
                    public void run() {
                        act.startBackupImport();
                    }
                });

        AppleHigUi.mountInsetCard(p, host, backupCard);
        AppleHigUi.addSectionFooter(
                p, host,
                "Tệp sao lưu chứa trọn vẹn cài đặt Brams 3D, kính lỏng Liquid, giao diện Của tôi, mục ghim bảng nhớ tạm, bộ switch, đèn RGB, kiểu gõ Tiếng Việt và bố cục phím.");

        // 7. HỆ THỐNG & QUYỀN RIÊNG TƯ
        AppleHigUi.addSectionHeader(p, host, "Hệ thống & Quyền riêng tư");
        LinearLayout sysCard = AppleHigUi.createInsetCard(p);

        AppleHigUi.addSwitchRow(
                p, sysCard, AppleHigUi.IOS_GREEN, AppleHigUi.ICON_KEYBOARD,
                "Biểu tượng trên Màn hình chính",
                null,
                GBramsEnginePrefs.isLauncherIconEnabled(ctx),
                new AppleHigUi.ToggleListener() {
                    @Override
                    public void onToggle(boolean checked) {
                        GBramsEnginePrefs.setLauncherIconEnabled(ctx, checked);
                    }
                });

        AppleHigUi.addNavigationRow(
                p, sysCard, AppleHigUi.IOS_GRAY, AppleHigUi.ICON_LOCK,
                "Quyền riêng tư",
                "Chế độ Ẩn danh · dữ liệu chỉ lưu trên máy",
                null,
                new Runnable() {
                    @Override
                    public void run() {
                        GBramsEnginePrefs.openGboardSubPage(ctx, GBramsEnginePrefs.HEADER_PRIVACY);
                    }
                });

        final TextView[] updValRef = new TextView[1];
        GBramsUpdater.ReleaseInfo cachedRel = GBramsUpdater.getCachedLatest();
        String curVer = GBramsUpdater.currentVersion(ctx);
        String initUpdRight = (cachedRel != null && GBramsUpdater.isUpdateAvailable(curVer, cachedRel.version))
                ? ("Có bản " + cachedRel.version)
                : ("v" + curVer);
        updValRef[0] = AppleHigUi.addNavigationRow(
                p, sysCard, AppleHigUi.IOS_BLUE, AppleHigUi.ICON_CLOUD_DOWNLOAD,
                "Kiểm tra cập nhật",
                "Tải & cập nhật trực tiếp từ GitHub Releases",
                initUpdRight,
                new Runnable() {
                    @Override
                    public void run() {
                        if (ctx instanceof BramsSettingsActivity) {
                            GBramsUpdater.checkManual((BramsSettingsActivity) ctx, updValRef[0]);
                        }
                    }
                });

        AppleHigUi.mountInsetCard(p, host, sysCard);

        // 8. ỦNG HỘ TÁC GIẢ (HIG-Synchronized MBBank VietQR & Humorous Coffee Station)
        AppleHigUi.addSectionHeader(p, host, "Ủng hộ tác giả");
        LinearLayout donateCard = AppleHigUi.createInsetCard(p);
        AppleHigUi.addNavigationRow(
                p, donateCard, AppleHigUi.IOS_ORANGE, AppleHigUi.ICON_COFFEE,
                "Nuôi tác giả ly cà phê ☕",
                "App 0đ, 0 quảng cáo — tiếp thêm caffeine để ra bản mới đều tay",
                GBramsDonateUi.BANK_SHORT,
                new Runnable() {
                    @Override
                    public void run() {
                        act.openDonateSubPage();
                    }
                });
        AppleHigUi.mountInsetCard(p, host, donateCard);

        // Clean Apple HIG Product Footer
        TextView about = AppleHigUi.label(
                ctx,
                buildProductFooterText(GBramsUpdater.currentVersion(ctx)),
                12f, p.secondaryLabel, 0);
        about.setGravity(Gravity.CENTER);
        about.setLineSpacing(p.px(2f), 1.0f);
        about.setPadding(p.px(16f), p.px(20f), p.px(16f), p.px(12f));
        about.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                BramsSound.playFx(ctx, BramsSound.FX_SWITCH);
                act.openDonateSubPage();
            }
        });
        host.addView(about, new LinearLayout.LayoutParams(AppleHigUi.MATCH, AppleHigUi.WRAP));

        final Runnable refreshDynamic = new Runnable() {
            @Override
            public void run() {
                String summary = GBramsEnginePrefs.activeLanguageSummary(ctx);
                langVal.setText(summary);
                langVal.setVisibility(View.VISIBLE);
                if (habitStatsValRef[0] != null) {
                    habitStatsValRef[0].setText(GBramsToolsUi.formatHabitSummaryBadge(ctx));
                    habitStatsValRef[0].setVisibility(View.VISIBLE);
                }
                populateSetupBannerIfNeeded(p, setupHost);
            }
        };
        sResumeRefresh = new WeakReference<Runnable>(refreshDynamic);
        refreshDynamic.run();
    }

    public static void populateSetupBannerIfNeeded(final AppleHigUi.HigPalette p, LinearLayout host) {
        host.removeAllViews();
        final Context ctx = p.ctx;
        final boolean enabled = GBramsEnginePrefs.isImeEnabled(ctx);
        final boolean selected = enabled && GBramsEnginePrefs.isImeSelected(ctx);
        if (enabled && selected) return;

        LinearLayout card = AppleHigUi.createInsetCard(p);
        card.setPadding(p.px(16f), p.px(14f), p.px(16f), p.px(14f));

        TextView title = AppleHigUi.label(
                ctx,
                !enabled ? "Bật GBrams trong Cài đặt Hệ thống" : "Chọn GBrams làm bàn phím mặc định",
                15.5f, p.label, 1);
        card.addView(title);

        TextView sub = AppleHigUi.label(
                ctx,
                !enabled
                        ? "Cấp quyền bàn phím ảo để bắt đầu sử dụng GBrams."
                        : "GBrams đã bật nhưng chưa được chọn làm bàn phím đang gõ.",
                13f, p.secondaryLabel, 0);
        sub.setPadding(0, p.px(4f), 0, p.px(10f));
        card.addView(sub);

        TextView actionBtn = AppleHigUi.label(
                ctx, !enabled ? "Mở Cài đặt Bàn phím" : "Đổi bàn phím ngay", 14.5f, 0xFFFFFFFF, 1);
        actionBtn.setGravity(Gravity.CENTER);
        actionBtn.setPadding(p.px(16f), p.px(10f), p.px(16f), p.px(10f));
        android.graphics.drawable.GradientDrawable btnBg = new android.graphics.drawable.GradientDrawable();
        btnBg.setCornerRadius(p.dp * 10f);
        btnBg.setColor(p.blue);
        actionBtn.setBackground(btnBg);
        actionBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                try {
                    if (!enabled) {
                        Intent it = new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS);
                        it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                        ctx.startActivity(it);
                    } else {
                        InputMethodManager imm = (InputMethodManager) ctx.getSystemService(Context.INPUT_METHOD_SERVICE);
                        if (imm != null) imm.showInputMethodPicker();
                    }
                } catch (Throwable ignore) {}
            }
        });
        card.addView(actionBtn, new LinearLayout.LayoutParams(AppleHigUi.MATCH, AppleHigUi.WRAP));

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(AppleHigUi.MATCH, AppleHigUi.WRAP);
        lp.topMargin = p.px(8f);
        lp.bottomMargin = p.px(4f);
        host.addView(card, lp);
    }

    public static void showClearHabitConfirmDialog(final BramsSettingsActivity act, final TextView statusLabel) {
        showClearHabitConfirmDialog(act, statusLabel, null);
    }

    public static void showClearHabitConfirmDialog(
            final BramsSettingsActivity act, final TextView statusLabel, final Runnable afterCleared) {
        if (act == null || act.isFinishing()) return;
        final AppleHigUi.HigPalette p = act.hig != null ? act.hig : AppleHigUi.HigPalette.fromContext(act);
        final Dialog dlg = new Dialog(act);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dlg.setCanceledOnTouchOutside(true);

        DisplayMetrics dm = act.getResources().getDisplayMetrics();
        float fontScale = act.getResources().getConfiguration() != null
                ? act.getResources().getConfiguration().fontScale
                : 1.0f;
        int targetW = GBramsUpdater.computePopupWidthPx(dm.widthPixels, p.dp, fontScale);

        LinearLayout card = new LinearLayout(act);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(p.px(20f), p.px(18f), p.px(20f), p.px(16f));
        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setCornerRadius(p.dp * 20f);
        cardBg.setColor(p.dark ? 0xFF1E1E22 : 0xFFFFFFFF);
        cardBg.setStroke(Math.max(1, Math.round(p.dp * 0.7f)), p.separator);
        card.setBackground(cardBg);

        TextView title = AppleHigUi.label(act, "Xoá dữ liệu học thói quen?", 17f, p.label, 1);
        card.addView(title);

        TextView body = AppleHigUi.label(
                act,
                "Toàn bộ từ vựng cá nhân và ngữ cảnh câu đã học trên thiết bị sẽ được đặt lại về trạng thái ban đầu.",
                13.5f, p.secondaryLabel, 0);
        body.setLineSpacing(p.px(2f), 1.0f);
        body.setPadding(0, p.px(8f), 0, p.px(16f));
        card.addView(body);

        LinearLayout btnRow = new LinearLayout(act);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);

        TextView cancelBtn = AppleHigUi.label(act, "Huỷ", 15f, p.label, 1);
        cancelBtn.setGravity(Gravity.CENTER);
        cancelBtn.setPadding(p.px(12f), p.px(11f), p.px(12f), p.px(11f));
        GradientDrawable cancelBg = new GradientDrawable();
        cancelBg.setCornerRadius(p.dp * 12f);
        cancelBg.setColor(p.dark ? 0xFF2C2C30 : 0xFFEFEFF4);
        cancelBtn.setBackground(cancelBg);
        cancelBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
            }
        });

        TextView confirmBtn = AppleHigUi.label(act, "Xoá dữ liệu", 15f, 0xFFFFFFFF, 1);
        confirmBtn.setGravity(Gravity.CENTER);
        confirmBtn.setPadding(p.px(12f), p.px(11f), p.px(12f), p.px(11f));
        GradientDrawable confirmBg = new GradientDrawable();
        confirmBg.setCornerRadius(p.dp * 12f);
        confirmBg.setColor(AppleHigUi.IOS_RED);
        confirmBtn.setBackground(confirmBg);
        confirmBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                GBramsSmartEngine.clearLearnedHabits(act);
                if (statusLabel != null) {
                    statusLabel.setText("Đã xoá");
                }
                if (afterCleared != null) {
                    afterCleared.run();
                }
                dlg.dismiss();
            }
        });

        LinearLayout.LayoutParams lpCancel = new LinearLayout.LayoutParams(0, AppleHigUi.WRAP, 1f);
        lpCancel.rightMargin = p.px(8f);
        btnRow.addView(cancelBtn, lpCancel);
        btnRow.addView(confirmBtn, new LinearLayout.LayoutParams(0, AppleHigUi.WRAP, 1f));
        card.addView(btnRow, new LinearLayout.LayoutParams(AppleHigUi.MATCH, AppleHigUi.WRAP));

        dlg.setContentView(card);
        Window w = dlg.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(0));
            w.setLayout(targetW, AppleHigUi.WRAP);
        }
        dlg.show();
    }

    public static void handleBackupActivityResult(
            final BramsSettingsActivity act, int requestCode, int resultCode, Intent data) {
        if (act == null || act.isFinishing() || resultCode != Activity.RESULT_OK || data == null) {
            return;
        }
        Uri uri = data.getData();
        if (uri == null) return;

        if (requestCode == BramsSettingsActivity.REQ_EXPORT_BACKUP) {
            try {
                String json = GBramsBackupManager.exportToJson(act);
                byte[] utf8 = json.getBytes("UTF-8");
                OutputStream os = act.getContentResolver().openOutputStream(uri, "wt");
                if (os == null) {
                    os = act.getContentResolver().openOutputStream(uri);
                }
                if (os == null) {
                    throw new IllegalStateException("Không thể ghi vào tệp đích");
                }
                try {
                    os.write(utf8);
                    os.flush();
                } finally {
                    try { os.close(); } catch (Throwable ignore) {}
                }
                GBramsBackupManager.ParsedBackup check = GBramsBackupManager.decodeJsonToStores(json);
                BramsSound.playFx(act, BramsSound.FX_SWITCH);
                showBackupStatusDialog(
                        act,
                        "Đã sao lưu thành công",
                        "Đã xuất trọn vẹn " + check.totalEntries
                                + " mục cài đặt & dữ liệu học thói quen (Giao diện, Âm phím, Đèn RGB, Ngôn ngữ, Kiểu gõ, Từ vựng đã học & Bố cục) ra tệp JSON.",
                        false,
                        null);
            } catch (Throwable err) {
                showBackupStatusDialog(
                        act,
                        "Sao lưu thất bại",
                        "Không thể ghi tệp sao lưu: " + (err.getMessage() != null ? err.getMessage() : err.getClass().getSimpleName()),
                        false,
                        null);
            }
        } else if (requestCode == BramsSettingsActivity.REQ_IMPORT_BACKUP) {
            try {
                InputStream is = act.getContentResolver().openInputStream(uri);
                if (is == null) {
                    throw new IllegalStateException("Không thể đọc tệp đã chọn");
                }
                ByteArrayOutputStream bos = new ByteArrayOutputStream(8192);
                try {
                    byte[] buf = new byte[8192];
                    int total = 0;
                    int n;
                    while ((n = is.read(buf)) >= 0) {
                        total += n;
                        if (total > 24 * 1024 * 1024) {
                            throw new IllegalArgumentException("Tệp vượt quá giới hạn 24 MB");
                        }
                        bos.write(buf, 0, n);
                    }
                } finally {
                    try { is.close(); } catch (Throwable ignore) {}
                }
                final String rawJson = new String(bos.toByteArray(), "UTF-8");
                final GBramsBackupManager.ParsedBackup preview = GBramsBackupManager.decodeJsonToStores(rawJson);
                String body = preview.isLegacyPatchesFormat
                        ? "Tệp sao lưu định dạng tiện ích mở rộng đã sẵn sàng khôi phục."
                        : ("Phiên bản tệp: GBrams " + (!preview.appVersion.isEmpty() ? preview.appVersion : "1.x")
                                + "\nSố mục sao lưu: " + preview.totalEntries
                                + (preview.stores.containsKey(GBramsBackupManager.STORE_HABITS)
                                        ? "\nDữ liệu học thói quen: Có bản sao lưu từ vựng & ngữ cảnh"
                                        : "")
                                + "\n\nToàn bộ chủ đề, âm phím, LED RGB, ngôn ngữ, kiểu gõ, dữ liệu học thói quen và bố cục sẽ được áp dụng ngay lập tức.");
                showBackupStatusDialog(
                        act,
                        "Khôi phục cài đặt GBrams?",
                        body,
                        true,
                        new Runnable() {
                            @Override
                            public void run() {
                                try {
                                    GBramsBackupManager.RestoreSummary res =
                                            GBramsBackupManager.restoreFromJson(act, rawJson);
                                    BramsSound.playFx(act, BramsSound.FX_SWITCH);
                                    act.refreshCurrentTab();
                                    Toast.makeText(
                                            act,
                                            "Đã khôi phục " + res.restoredEntries + " mục cài đặt thành công!",
                                            Toast.LENGTH_SHORT).show();
                                } catch (Throwable restoreErr) {
                                    showBackupStatusDialog(
                                            act,
                                            "Khôi phục thất bại",
                                            "Không thể áp dụng tệp sao lưu: "
                                                    + (restoreErr.getMessage() != null
                                                            ? restoreErr.getMessage()
                                                            : restoreErr.getClass().getSimpleName()),
                                            false,
                                            null);
                                }
                            }
                        });
            } catch (Throwable err) {
                showBackupStatusDialog(
                        act,
                        "Tệp sao lưu không hợp lệ",
                        "Vui lòng chọn đúng tệp sao lưu (.json) được xuất từ GBrams.\nChi tiết: "
                                + (err.getMessage() != null ? err.getMessage() : err.getClass().getSimpleName()),
                        false,
                        null);
            }
        }
    }

    private static void showBackupStatusDialog(
            final BramsSettingsActivity act,
            String titleText,
            String bodyText,
            boolean confirmRestore,
            final Runnable onConfirm) {
        if (act == null || act.isFinishing()) return;
        final AppleHigUi.HigPalette p = act.hig != null ? act.hig : AppleHigUi.HigPalette.fromContext(act);
        final Dialog dlg = new Dialog(act);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dlg.setCanceledOnTouchOutside(!confirmRestore);

        DisplayMetrics dm = act.getResources().getDisplayMetrics();
        float fontScale = act.getResources().getConfiguration() != null
                ? act.getResources().getConfiguration().fontScale
                : 1.0f;
        int targetW = GBramsUpdater.computePopupWidthPx(dm.widthPixels, p.dp, fontScale);

        LinearLayout card = new LinearLayout(act);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(p.px(20f), p.px(18f), p.px(20f), p.px(16f));
        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setCornerRadius(p.dp * 20f);
        cardBg.setColor(p.dark ? 0xFF1E1E22 : 0xFFFFFFFF);
        cardBg.setStroke(Math.max(1, Math.round(p.dp * 0.7f)), p.separator);
        card.setBackground(cardBg);

        TextView title = AppleHigUi.label(act, titleText, 17f, p.label, 1);
        card.addView(title);

        TextView body = AppleHigUi.label(act, bodyText, 13.5f, p.secondaryLabel, 0);
        body.setLineSpacing(p.px(2f), 1.0f);
        body.setPadding(0, p.px(8f), 0, p.px(16f));
        card.addView(body);

        if (confirmRestore) {
            LinearLayout btnRow = new LinearLayout(act);
            btnRow.setOrientation(LinearLayout.HORIZONTAL);

            TextView cancelBtn = AppleHigUi.label(act, "Huỷ", 15f, p.label, 1);
            cancelBtn.setGravity(Gravity.CENTER);
            cancelBtn.setPadding(p.px(12f), p.px(11f), p.px(12f), p.px(11f));
            GradientDrawable cancelBg = new GradientDrawable();
            cancelBg.setCornerRadius(p.dp * 12f);
            cancelBg.setColor(p.dark ? 0xFF2C2C30 : 0xFFEFEFF4);
            cancelBtn.setBackground(cancelBg);
            cancelBtn.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    dlg.dismiss();
                }
            });

            TextView okBtn = AppleHigUi.label(act, "Khôi phục ngay", 15f, 0xFFFFFFFF, 1);
            okBtn.setGravity(Gravity.CENTER);
            okBtn.setPadding(p.px(12f), p.px(11f), p.px(12f), p.px(11f));
            GradientDrawable okBg = new GradientDrawable();
            okBg.setCornerRadius(p.dp * 12f);
            okBg.setColor(p.blue);
            okBtn.setBackground(okBg);
            okBtn.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    dlg.dismiss();
                    if (onConfirm != null) onConfirm.run();
                }
            });

            LinearLayout.LayoutParams lpCancel = new LinearLayout.LayoutParams(0, AppleHigUi.WRAP, 1f);
            lpCancel.rightMargin = p.px(8f);
            btnRow.addView(cancelBtn, lpCancel);
            btnRow.addView(okBtn, new LinearLayout.LayoutParams(0, AppleHigUi.WRAP, 1f));
            card.addView(btnRow, new LinearLayout.LayoutParams(AppleHigUi.MATCH, AppleHigUi.WRAP));
        } else {
            TextView doneBtn = AppleHigUi.label(act, "Đóng", 15f, 0xFFFFFFFF, 1);
            doneBtn.setGravity(Gravity.CENTER);
            doneBtn.setPadding(p.px(12f), p.px(11f), p.px(12f), p.px(11f));
            GradientDrawable doneBg = new GradientDrawable();
            doneBg.setCornerRadius(p.dp * 12f);
            doneBg.setColor(p.blue);
            doneBtn.setBackground(doneBg);
            doneBtn.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    dlg.dismiss();
                }
            });
            card.addView(doneBtn, new LinearLayout.LayoutParams(AppleHigUi.MATCH, AppleHigUi.WRAP));
        }

        dlg.setContentView(card);
        Window w = dlg.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(0));
            w.setLayout(targetW, AppleHigUi.WRAP);
        }
        dlg.show();
    }
}
