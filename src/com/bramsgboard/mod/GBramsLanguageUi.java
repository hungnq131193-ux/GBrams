package com.bramsgboard.mod;

import android.app.Dialog;
import android.content.Context;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import java.lang.ref.WeakReference;
import java.util.List;
import java.util.Locale;

/**
 * Apple HIG "Ngôn ngữ & Kiểu gõ" sub-page for GBrams 1.1.5:
 * - Flexible 1-language (locked single-language) OR multi-language (2..N languages) mode
 * - Instant Vietnamese Input Method chooser (Telex / Telex đơn giản / VNI) right when enabling
 *   or tapping Tiếng Việt, plus inline top segmented bar
 * - Automatic Globe switch-key restoration notice when 2+ languages are enabled
 */
public final class GBramsLanguageUi {
    private static WeakReference<Runnable> sResumeRefresh;

    private GBramsLanguageUi() {}

    public static void onActivityResume() {
        Runnable r = sResumeRefresh != null ? sResumeRefresh.get() : null;
        if (r != null) r.run();
    }

    public static boolean shouldOfferViMethodPicker(String tag) {
        if (tag == null) return false;
        String t = tag.trim().toLowerCase(Locale.ROOT);
        return "vi-vn".equals(t) || "vi".equals(t) || t.startsWith("vi-") || t.startsWith("vi_");
    }

    public static String formatViMethodBadgeLabel(String viMethodLabel) {
        String lbl = (viMethodLabel != null && !viMethodLabel.trim().isEmpty())
                ? viMethodLabel.trim()
                : "Telex";
        return lbl + " \u25be";
    }

    public static String describeViInputMethod(int methodId) {
        int norm = GBramsSmartEngine.normalizeViInputMethod(methodId);
        if (norm == GBramsSmartEngine.METHOD_SIMPLE_TELEX) {
            return "Giữ nguyên phím w đứng độc lập; chỉ biến đổi uw → ư, ow → ơ, aw → ă";
        }
        if (norm == GBramsSmartEngine.METHOD_VNI) {
            return "Bỏ dấu bằng phím số: 1 sắc · 2 huyền · 3 hỏi · 4 ngã · 5 nặng · 6 mũ · 7 móc · 8 trăng · 9 đ · 0 xoá dấu";
        }
        return "Chuẩn phổ thông: aa → â, aw → ă, ee → ê, oo → ô, ow → ơ, uw/w → ư, dd → đ, s/f/r/x/j/z";
    }

    public static boolean anyVietnameseEnabled(List<String> enabled) {
        if (enabled == null) return false;
        for (int i = 0; i < enabled.size(); i++) {
            if (shouldOfferViMethodPicker(enabled.get(i))) {
                return true;
            }
        }
        return false;
    }

    public static boolean shouldOfferJaLayoutPicker(String tag) {
        if (tag == null) return false;
        String t = tag.trim().toLowerCase(Locale.ROOT);
        return "ja-jp".equals(t) || "ja".equals(t) || t.startsWith("ja-") || t.startsWith("ja_");
    }

    public static boolean anyJapaneseEnabled(List<String> enabled) {
        if (enabled == null) return false;
        for (int i = 0; i < enabled.size(); i++) {
            if (shouldOfferJaLayoutPicker(enabled.get(i))) {
                return true;
            }
        }
        return false;
    }

    public static String formatJaLayoutBadgeLabel(String jaLayoutLabel) {
        String lbl = (jaLayoutLabel != null && !jaLayoutLabel.trim().isEmpty())
                ? jaLayoutLabel.trim()
                : "QWERTY";
        return lbl + " \u25be";
    }

    public static String describeJaKeyboardLayout(String layoutId) {
        String norm = GBramsSmartEngine.normalizeJaKeyboardLayout(layoutId);
        if (GBramsSmartEngine.JA_LAYOUT_12KEYS.equals(norm)) {
            return "Bàn phím 12 ô Kana (あ · か · さ) vuốt 4 hướng kiểu điện thoại Nhật Bản";
        }
        if (GBramsSmartEngine.JA_LAYOUT_GODAN.equals(norm)) {
            return "Bố cục 5 hàng nguyên âm A·I·U·E·O kết hợp cột phụ âm tốc ký";
        }
        if (GBramsSmartEngine.JA_LAYOUT_50KEYS.equals(norm)) {
            return "Bảng 50 âm Hiragana (Gojūon) đầy đủ trực quan trên màn hình";
        }
        if (GBramsSmartEngine.JA_LAYOUT_HANDWRITING.equals(norm)) {
            return "Vẽ nét chữ Kanji · Hiragana · Katakana trực tiếp bằng tay hoặc bút";
        }
        return "Chuẩn Gboard quốc tế: gõ chữ cái QWERTY (Romaji) tự ghép Hiragana & chuyển đổi Kanji";
    }

    public static boolean shouldOfferKoLayoutPicker(String tag) {
        if (tag == null) return false;
        String t = tag.trim().toLowerCase(Locale.ROOT);
        return "ko-kr".equals(t) || "ko".equals(t) || t.startsWith("ko-") || t.startsWith("ko_");
    }

    public static boolean anyKoreanEnabled(List<String> enabled) {
        if (enabled == null) return false;
        for (int i = 0; i < enabled.size(); i++) {
            if (shouldOfferKoLayoutPicker(enabled.get(i))) {
                return true;
            }
        }
        return false;
    }

    public static String formatKoLayoutBadgeLabel(String koLayoutLabel) {
        String lbl = (koLayoutLabel != null && !koLayoutLabel.trim().isEmpty())
                ? koLayoutLabel.trim()
                : "2-Bulsik";
        return lbl + " \u25be";
    }

    public static String describeKoKeyboardLayout(String layoutId) {
        String norm = GBramsSmartEngine.normalizeKoKeyboardLayout(layoutId);
        if (GBramsSmartEngine.KO_LAYOUT_SINGLE_VOWEL.equals(norm)) {
            return "Bàn phím đơn âm chuẩn Gboard (단모음): ㅂㅈㄷㄱㅅ ㅗㅐㅔ · gõ đúp nguyên âm để ghép ㅛㅕㅑㅠㅒㅖ";
        }
        if (GBramsSmartEngine.KO_LAYOUT_10KEY.equals(norm)) {
            return "Bàn phím 10 phím truyền thống (천지인 / 10키): ghép nét ㅣ · ㆍ · ㅡ và cụm phụ âm Hangul";
        }
        return "Chuẩn 2-Bulsik phổ thông (두벌식): phụ âm bên trái, nguyên âm bên phải chuẩn Gboard";
    }

    private static String subtitleForLangTag(Context ctx, String tag) {
        if (shouldOfferViMethodPicker(tag)) {
            return "Kiểu gõ: " + GBramsSmartEngine.getViInputMethodLabel(ctx) + " · Chạm để đổi kiểu gõ";
        }
        if (shouldOfferJaLayoutPicker(tag)) {
            return "Bố cục: " + GBramsSmartEngine.getJaKeyboardLayoutLabel(ctx) + " · Chạm để đổi QWERTY / Kana";
        }
        if (shouldOfferKoLayoutPicker(tag)) {
            return "Bố cục: " + GBramsSmartEngine.getKoKeyboardLayoutLabel(ctx) + " · Chạm để đổi 2-Bulsik / 단모음";
        }
        int idx = GBramsSmartEngine.findCatalogLangIndex(tag);
        if (idx >= 0) {
            return GBramsSmartEngine.CATALOG_LANG_SUBTITLES_VI[idx];
        }
        return tag;
    }

    public static void showVietnameseMethodDialog(
            final BramsSettingsActivity act, final Runnable onSelectedCallback) {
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
        card.setPadding(p.px(18f), p.px(18f), p.px(18f), p.px(14f));
        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setCornerRadius(p.dp * 20f);
        cardBg.setColor(p.dark ? 0xFF1E1E22 : 0xFFFFFFFF);
        cardBg.setStroke(Math.max(1, Math.round(p.dp * 0.7f)), p.separator);
        card.setBackground(cardBg);

        TextView title = AppleHigUi.label(act, "Chọn kiểu gõ Tiếng Việt", 17.5f, p.label, 1);
        card.addView(title);

        TextView sub = AppleHigUi.label(
                act,
                "Chọn phương thức bỏ dấu áp dụng ngay cho bàn phím Tiếng Việt:",
                13f, p.secondaryLabel, 0);
        sub.setPadding(0, p.px(4f), 0, p.px(12f));
        card.addView(sub);

        final int curMethod = GBramsSmartEngine.getViInputMethod(act);
        for (int i = 0; i < GBramsSmartEngine.VI_METHOD_IDS.length; i++) {
            final int methodId = GBramsSmartEngine.VI_METHOD_IDS[i];
            final String methodLabel = GBramsSmartEngine.VI_METHOD_LABELS_VI[i];
            final boolean chosen = (methodId == curMethod);

            LinearLayout optRow = new LinearLayout(act);
            optRow.setOrientation(LinearLayout.HORIZONTAL);
            optRow.setGravity(Gravity.CENTER_VERTICAL);
            optRow.setPadding(p.px(12f), p.px(11f), p.px(12f), p.px(11f));
            optRow.setClickable(true);

            GradientDrawable optBg = new GradientDrawable();
            optBg.setCornerRadius(p.dp * 12f);
            optBg.setColor(chosen
                    ? ((p.blue & 0x00FFFFFF) | (p.dark ? 0x2E000000 : 0x16000000))
                    : (p.tertiary));
            if (chosen) {
                optBg.setStroke(Math.max(1, p.px(1.5f)), p.blue);
            }
            optRow.setBackground(optBg);

            LinearLayout col = new LinearLayout(act);
            col.setOrientation(LinearLayout.VERTICAL);
            col.addView(AppleHigUi.label(
                    act, methodLabel, 15.5f, chosen ? p.blue : p.label, chosen ? 1 : 0));
            TextView descTv = AppleHigUi.label(
                    act, describeViInputMethod(methodId), 12f, p.secondaryLabel, 0);
            descTv.setPadding(0, p.px(2f), p.px(6f), 0);
            col.addView(descTv);
            optRow.addView(col, new LinearLayout.LayoutParams(0, AppleHigUi.WRAP, 1f));

            if (chosen) {
                AppleHigUi.VectorGlyphView chk = new AppleHigUi.VectorGlyphView(
                        act, AppleHigUi.ICON_CHECK, p.blue);
                LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(p.px(18f), p.px(18f));
                clp.leftMargin = p.px(8f);
                optRow.addView(chk, clp);
            }

            optRow.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    BramsSound.playFx(act, BramsSound.FX_SWITCH);
                    GBramsSmartEngine.setViInputMethod(act, methodId);
                    GBramsSmartEngine.selectActiveLanguageTag(act, "vi-VN");
                    dlg.dismiss();
                    if (onSelectedCallback != null) onSelectedCallback.run();
                    GBramsTypingUi.onActivityResume();
                    Toast.makeText(act, "Đã chọn kiểu gõ Tiếng Việt: " + methodLabel, Toast.LENGTH_SHORT).show();
                }
            });

            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(AppleHigUi.MATCH, AppleHigUi.WRAP);
            if (i > 0) rlp.topMargin = p.px(8f);
            card.addView(optRow, rlp);
        }

        LinearLayout enhRow = new LinearLayout(act);
        enhRow.setOrientation(LinearLayout.HORIZONTAL);
        enhRow.setGravity(Gravity.CENTER_VERTICAL);
        enhRow.setPadding(p.px(12f), p.px(10f), p.px(10f), p.px(10f));
        GradientDrawable enhBg = new GradientDrawable();
        enhBg.setCornerRadius(p.dp * 12f);
        enhBg.setColor(p.tertiary);
        enhRow.setBackground(enhBg);

        LinearLayout enhCol = new LinearLayout(act);
        enhCol.setOrientation(LinearLayout.VERTICAL);
        enhCol.addView(AppleHigUi.label(
                act, "Telex tốc ký phụ âm kép (cc=ch, kk=kh)", 14.5f, p.label, 0));
        TextView enhSub = AppleHigUi.label(
                act, "Gõ cc=ch, gg=gi, kk=kh, nn=ng, pp=ph, qq=qu, tt=th, uu=ươ",
                11.8f, p.secondaryLabel, 0);
        enhSub.setPadding(0, p.px(2f), p.px(6f), 0);
        enhCol.addView(enhSub);
        enhRow.addView(enhCol, new LinearLayout.LayoutParams(0, AppleHigUi.WRAP, 1f));

        final AppleHigUi.HigSwitchView dlgEnhSw = new AppleHigUi.HigSwitchView(
                p, GBramsSmartEngine.isViEnhancedTelex(act));
        dlgEnhSw.setClickable(true);
        dlgEnhSw.setListener(new AppleHigUi.ToggleListener() {
            @Override
            public void onToggle(boolean checked) {
                GBramsSmartEngine.setViEnhancedTelex(act, checked);
                if (onSelectedCallback != null) onSelectedCallback.run();
                GBramsTypingUi.onActivityResume();
            }
        });
        dlgEnhSw.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlgEnhSw.toggleFromUser();
            }
        });
        LinearLayout.LayoutParams dlgSwLp = new LinearLayout.LayoutParams(p.px(51f), p.px(31f));
        dlgSwLp.leftMargin = p.px(8f);
        enhRow.addView(dlgEnhSw, dlgSwLp);
        enhRow.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlgEnhSw.toggleFromUser();
            }
        });
        LinearLayout.LayoutParams enhLp = new LinearLayout.LayoutParams(AppleHigUi.MATCH, AppleHigUi.WRAP);
        enhLp.topMargin = p.px(10f);
        card.addView(enhRow, enhLp);

        TextView closeBtn = AppleHigUi.label(act, "Đóng", 15f, p.blue, 1);
        closeBtn.setGravity(Gravity.CENTER);
        closeBtn.setPadding(p.px(12f), p.px(12f), p.px(12f), p.px(4f));
        closeBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
            }
        });
        LinearLayout.LayoutParams closeLp = new LinearLayout.LayoutParams(AppleHigUi.MATCH, AppleHigUi.WRAP);
        closeLp.topMargin = p.px(6f);
        card.addView(closeBtn, closeLp);

        dlg.setContentView(card);
        Window w = dlg.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(0));
            w.setLayout(targetW, AppleHigUi.WRAP);
        }
        dlg.show();
    }

    public static void showJapaneseLayoutDialog(
            final BramsSettingsActivity act, final Runnable onSelectedCallback) {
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
        card.setPadding(p.px(18f), p.px(18f), p.px(18f), p.px(14f));
        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setCornerRadius(p.dp * 20f);
        cardBg.setColor(p.dark ? 0xFF1E1E22 : 0xFFFFFFFF);
        cardBg.setStroke(Math.max(1, Math.round(p.dp * 0.7f)), p.separator);
        card.setBackground(cardBg);

        card.addView(AppleHigUi.label(act, "Chọn bố cục bàn phím Tiếng Nhật", 17.5f, p.label, 1));
        TextView sub = AppleHigUi.label(
                act,
                "Bàn phím Tiếng Nhật chuẩn Gboard (mặc định QWERTY Romaji):",
                13f, p.secondaryLabel, 0);
        sub.setPadding(0, p.px(4f), 0, p.px(12f));
        card.addView(sub);

        final String curLayout = GBramsSmartEngine.getJaKeyboardLayout(act);
        for (int i = 0; i < GBramsSmartEngine.JA_LAYOUT_IDS.length; i++) {
            final String layoutId = GBramsSmartEngine.JA_LAYOUT_IDS[i];
            final String layoutLabel = GBramsSmartEngine.JA_LAYOUT_LABELS_VI[i];
            final boolean chosen = layoutId.equals(curLayout);

            LinearLayout optRow = new LinearLayout(act);
            optRow.setOrientation(LinearLayout.HORIZONTAL);
            optRow.setGravity(Gravity.CENTER_VERTICAL);
            optRow.setPadding(p.px(12f), p.px(10f), p.px(12f), p.px(10f));
            optRow.setClickable(true);

            GradientDrawable optBg = new GradientDrawable();
            optBg.setCornerRadius(p.dp * 12f);
            optBg.setColor(chosen
                    ? ((p.blue & 0x00FFFFFF) | (p.dark ? 0x2E000000 : 0x16000000))
                    : (p.tertiary));
            if (chosen) {
                optBg.setStroke(Math.max(1, p.px(1.5f)), p.blue);
            }
            optRow.setBackground(optBg);

            LinearLayout col = new LinearLayout(act);
            col.setOrientation(LinearLayout.VERTICAL);
            col.addView(AppleHigUi.label(
                    act, layoutLabel, 15.5f, chosen ? p.blue : p.label, chosen ? 1 : 0));
            TextView descTv = AppleHigUi.label(
                    act, describeJaKeyboardLayout(layoutId), 12f, p.secondaryLabel, 0);
            descTv.setPadding(0, p.px(2f), p.px(6f), 0);
            col.addView(descTv);
            optRow.addView(col, new LinearLayout.LayoutParams(0, AppleHigUi.WRAP, 1f));

            if (chosen) {
                AppleHigUi.VectorGlyphView chk = new AppleHigUi.VectorGlyphView(
                        act, AppleHigUi.ICON_CHECK, p.blue);
                LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(p.px(18f), p.px(18f));
                clp.leftMargin = p.px(8f);
                optRow.addView(chk, clp);
            }

            optRow.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    BramsSound.playFx(act, BramsSound.FX_SWITCH);
                    GBramsSmartEngine.setJaKeyboardLayout(act, layoutId);
                    GBramsSmartEngine.selectActiveLanguageTag(act, "ja-JP");
                    dlg.dismiss();
                    if (onSelectedCallback != null) onSelectedCallback.run();
                    GBramsTypingUi.onActivityResume();
                    Toast.makeText(act, "Đã chọn bố cục Tiếng Nhật: " + layoutLabel, Toast.LENGTH_SHORT).show();
                }
            });

            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(AppleHigUi.MATCH, AppleHigUi.WRAP);
            if (i > 0) rlp.topMargin = p.px(8f);
            card.addView(optRow, rlp);
        }

        TextView closeBtn = AppleHigUi.label(act, "Đóng", 15f, p.blue, 1);
        closeBtn.setGravity(Gravity.CENTER);
        closeBtn.setPadding(p.px(12f), p.px(12f), p.px(12f), p.px(4f));
        closeBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
            }
        });
        LinearLayout.LayoutParams closeLp = new LinearLayout.LayoutParams(AppleHigUi.MATCH, AppleHigUi.WRAP);
        closeLp.topMargin = p.px(6f);
        card.addView(closeBtn, closeLp);

        dlg.setContentView(card);
        Window w = dlg.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(0));
            w.setLayout(targetW, AppleHigUi.WRAP);
        }
        dlg.show();
    }

    public static void showKoreanLayoutDialog(
            final BramsSettingsActivity act, final Runnable onSelectedCallback) {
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
        card.setPadding(p.px(18f), p.px(18f), p.px(18f), p.px(14f));
        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setCornerRadius(p.dp * 20f);
        cardBg.setColor(p.dark ? 0xFF1E1E22 : 0xFFFFFFFF);
        cardBg.setStroke(Math.max(1, Math.round(p.dp * 0.7f)), p.separator);
        card.setBackground(cardBg);

        card.addView(AppleHigUi.label(act, "Chọn bố cục bàn phím Tiếng Hàn", 17.5f, p.label, 1));
        TextView sub = AppleHigUi.label(
                act,
                "Đầy đủ 3 bố cục Tiếng Hàn chuẩn Gboard gốc (2-Bulsik, Đơn âm 단모음, 10 phím):",
                13f, p.secondaryLabel, 0);
        sub.setPadding(0, p.px(4f), 0, p.px(12f));
        card.addView(sub);

        final String curLayout = GBramsSmartEngine.getKoKeyboardLayout(act);
        for (int i = 0; i < GBramsSmartEngine.KO_LAYOUT_IDS.length; i++) {
            final String layoutId = GBramsSmartEngine.KO_LAYOUT_IDS[i];
            final String layoutLabel = GBramsSmartEngine.KO_LAYOUT_LABELS_VI[i];
            final boolean chosen = layoutId.equals(curLayout);

            LinearLayout optRow = new LinearLayout(act);
            optRow.setOrientation(LinearLayout.HORIZONTAL);
            optRow.setGravity(Gravity.CENTER_VERTICAL);
            optRow.setPadding(p.px(12f), p.px(10f), p.px(12f), p.px(10f));
            optRow.setClickable(true);

            GradientDrawable optBg = new GradientDrawable();
            optBg.setCornerRadius(p.dp * 12f);
            optBg.setColor(chosen
                    ? ((p.blue & 0x00FFFFFF) | (p.dark ? 0x2E000000 : 0x16000000))
                    : (p.tertiary));
            if (chosen) {
                optBg.setStroke(Math.max(1, p.px(1.5f)), p.blue);
            }
            optRow.setBackground(optBg);

            LinearLayout col = new LinearLayout(act);
            col.setOrientation(LinearLayout.VERTICAL);
            col.addView(AppleHigUi.label(
                    act, layoutLabel, 15.5f, chosen ? p.blue : p.label, chosen ? 1 : 0));
            TextView descTv = AppleHigUi.label(
                    act, describeKoKeyboardLayout(layoutId), 12f, p.secondaryLabel, 0);
            descTv.setPadding(0, p.px(2f), p.px(6f), 0);
            col.addView(descTv);
            optRow.addView(col, new LinearLayout.LayoutParams(0, AppleHigUi.WRAP, 1f));

            if (chosen) {
                AppleHigUi.VectorGlyphView chk = new AppleHigUi.VectorGlyphView(
                        act, AppleHigUi.ICON_CHECK, p.blue);
                LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(p.px(18f), p.px(18f));
                clp.leftMargin = p.px(8f);
                optRow.addView(chk, clp);
            }

            optRow.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    BramsSound.playFx(act, BramsSound.FX_SWITCH);
                    GBramsSmartEngine.setKoKeyboardLayout(act, layoutId);
                    GBramsSmartEngine.selectActiveLanguageTag(act, "ko-KR");
                    dlg.dismiss();
                    if (onSelectedCallback != null) onSelectedCallback.run();
                    GBramsTypingUi.onActivityResume();
                    Toast.makeText(act, "Đã chọn bố cục Tiếng Hàn: " + layoutLabel, Toast.LENGTH_SHORT).show();
                }
            });

            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(AppleHigUi.MATCH, AppleHigUi.WRAP);
            if (i > 0) rlp.topMargin = p.px(8f);
            card.addView(optRow, rlp);
        }

        TextView closeBtn = AppleHigUi.label(act, "Đóng", 15f, p.blue, 1);
        closeBtn.setGravity(Gravity.CENTER);
        closeBtn.setPadding(p.px(12f), p.px(12f), p.px(12f), p.px(4f));
        closeBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
            }
        });
        LinearLayout.LayoutParams closeLp = new LinearLayout.LayoutParams(AppleHigUi.MATCH, AppleHigUi.WRAP);
        closeLp.topMargin = p.px(6f);
        card.addView(closeBtn, closeLp);

        dlg.setContentView(card);
        Window w = dlg.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(0));
            w.setLayout(targetW, AppleHigUi.WRAP);
        }
        dlg.show();
    }

    public static void populateLanguagePage(final BramsSettingsActivity act, final LinearLayout host) {
        final AppleHigUi.HigPalette p = act.hig;
        final Context ctx = act;

        // Ensure Gboard's live InputMethodEntryManager is synced on entry
        GBramsSmartEngine.syncFromGboardSubtypesIfAdded(ctx);
        GBramsSmartEngine.ensureGboardLanguagesSynced(ctx);

        // 1. NGÔN NGỮ ĐANG BẬT (1 ngôn ngữ cố định hoặc N ngôn ngữ xoay vòng)
        AppleHigUi.addSectionHeader(p, host, "Ngôn ngữ đang bật");
        final LinearLayout enabledCard = AppleHigUi.createInsetCard(p);
        AppleHigUi.mountInsetCard(p, host, enabledCard);

        final TextView modeFooter = AppleHigUi.label(ctx, "", 12.5f, p.secondaryLabel, 0);
        modeFooter.setLineSpacing(p.px(2f), 1.0f);
        modeFooter.setPadding(p.px(16f), p.px(2f), p.px(16f), p.px(6f));
        host.addView(modeFooter, new LinearLayout.LayoutParams(AppleHigUi.MATCH, AppleHigUi.WRAP));

        // 2. KIỂU GÕ TIẾNG VIỆT (TELEX / TELEX ĐƠN GIẢN / VNI) — placed right below active languages!
        final LinearLayout viMethodWrap = new LinearLayout(ctx);
        viMethodWrap.setOrientation(LinearLayout.VERTICAL);
        AppleHigUi.addSectionHeader(p, viMethodWrap, "Kiểu gõ Tiếng Việt");
        final LinearLayout methodCard = AppleHigUi.createInsetCard(p);
        final LinearLayout methodBox = new LinearLayout(ctx);
        methodBox.setOrientation(LinearLayout.VERTICAL);
        methodBox.setPadding(p.px(16f), p.px(12f), p.px(14f), p.px(12f));
        methodCard.addView(methodBox, new LinearLayout.LayoutParams(AppleHigUi.MATCH, AppleHigUi.WRAP));
        AppleHigUi.mountInsetCard(p, viMethodWrap, methodCard);
        host.addView(viMethodWrap, new LinearLayout.LayoutParams(AppleHigUi.MATCH, AppleHigUi.WRAP));

        // 3. QUY TẮC BỎ DẤU & TỐC KÝ TIẾNG VIỆT — placed directly below Kiểu gõ Tiếng Việt so it is never buried under 44 languages!
        final LinearLayout viRulesWrap = new LinearLayout(ctx);
        viRulesWrap.setOrientation(LinearLayout.VERTICAL);
        AppleHigUi.addSectionHeader(p, viRulesWrap, "Quy tắc bỏ dấu & Gõ nhanh");
        LinearLayout rulesCard = AppleHigUi.createInsetCard(p);

        AppleHigUi.addSwitchRow(
                p, rulesCard, AppleHigUi.IOS_BLUE, AppleHigUi.ICON_KEYBOARD,
                "Bỏ dấu tự do",
                "Cho phép đặt dấu thanh ở bất kỳ vị trí nào trong âm tiết",
                GBramsSmartEngine.isViMarkAnywhere(ctx),
                new AppleHigUi.ToggleListener() {
                    @Override
                    public void onToggle(boolean checked) {
                        GBramsSmartEngine.setViMarkAnywhere(ctx, checked);
                    }
                });

        AppleHigUi.addSwitchRow(
                p, rulesCard, AppleHigUi.IOS_INDIGO, AppleHigUi.ICON_FONT,
                "Đặt dấu kiểu mới (oà, uý)",
                "Dùng hoà, thuý thay cho quy tắc cũ hòa, thúy",
                GBramsSmartEngine.isViModernStyle(ctx),
                new AppleHigUi.ToggleListener() {
                    @Override
                    public void onToggle(boolean checked) {
                        GBramsSmartEngine.setViModernStyle(ctx, checked);
                    }
                });

        AppleHigUi.addSwitchRow(
                p, rulesCard, AppleHigUi.IOS_GREEN, AppleHigUi.ICON_MAGIC,
                "Tự khôi phục phím từ nước ngoài",
                "Tự trả lại chuỗi phím gốc khi từ không hợp âm tiết Tiếng Việt",
                GBramsSmartEngine.isViAutoRecover(ctx),
                new AppleHigUi.ToggleListener() {
                    @Override
                    public void onToggle(boolean checked) {
                        GBramsSmartEngine.setViAutoRecover(ctx, checked);
                    }
                });

        final AppleHigUi.HigSwitchView viEnhancedSw = AppleHigUi.addSwitchRow(
                p, rulesCard, AppleHigUi.IOS_TEAL, AppleHigUi.ICON_SPARKLE,
                "Telex tốc ký phụ âm kép (cc=ch, kk=kh)",
                "Cho phép gõ cc=ch, gg=gi, kk=kh, nn=ng, pp=ph, qq=qu, tt=th, uu=ươ",
                GBramsSmartEngine.isViEnhancedTelex(ctx),
                new AppleHigUi.ToggleListener() {
                    @Override
                    public void onToggle(boolean checked) {
                        GBramsSmartEngine.setViEnhancedTelex(ctx, checked);
                        GBramsTypingUi.onActivityResume();
                    }
                });

        AppleHigUi.addSwitchRow(
                p, rulesCard, AppleHigUi.IOS_ORANGE, AppleHigUi.ICON_HAND_TAP,
                "Gõ nhanh phụ âm đầu",
                "Gõ f, j, w thay cho ph, gi, qu (ví dụ: wá → quá)",
                GBramsSmartEngine.isViQuickPrefix(ctx),
                new AppleHigUi.ToggleListener() {
                    @Override
                    public void onToggle(boolean checked) {
                        GBramsSmartEngine.setViQuickPrefix(ctx, checked);
                    }
                });

        AppleHigUi.addSwitchRow(
                p, rulesCard, AppleHigUi.IOS_PURPLE, AppleHigUi.ICON_HAND_TAP,
                "Gõ nhanh phụ âm cuối",
                "Gõ g, h, k thay cho ng, nh, ch (ví dụ: ảh → ảnh)",
                GBramsSmartEngine.isViQuickSuffix(ctx),
                new AppleHigUi.ToggleListener() {
                    @Override
                    public void onToggle(boolean checked) {
                        GBramsSmartEngine.setViQuickSuffix(ctx, checked);
                    }
                });

        AppleHigUi.mountInsetCard(p, viRulesWrap, rulesCard);
        host.addView(viRulesWrap, new LinearLayout.LayoutParams(AppleHigUi.MATCH, AppleHigUi.WRAP));

        // 3b. BỐ CỤC BÀN PHÍM TIẾNG NHẬT (QWERTY ROMAJI / 12 PHÍM KANA / GODAN / 50 ÂM / VIẾT TAY)
        final LinearLayout jaLayoutWrap = new LinearLayout(ctx);
        jaLayoutWrap.setOrientation(LinearLayout.VERTICAL);
        AppleHigUi.addSectionHeader(p, jaLayoutWrap, "Bố cục bàn phím Tiếng Nhật");
        final LinearLayout jaLayoutCard = AppleHigUi.createInsetCard(p);
        final LinearLayout jaLayoutBox = new LinearLayout(ctx);
        jaLayoutBox.setOrientation(LinearLayout.VERTICAL);
        jaLayoutBox.setPadding(p.px(16f), p.px(12f), p.px(14f), p.px(12f));
        jaLayoutCard.addView(jaLayoutBox, new LinearLayout.LayoutParams(AppleHigUi.MATCH, AppleHigUi.WRAP));
        AppleHigUi.mountInsetCard(p, jaLayoutWrap, jaLayoutCard);
        host.addView(jaLayoutWrap, new LinearLayout.LayoutParams(AppleHigUi.MATCH, AppleHigUi.WRAP));

        // 3c. BỐ CỤC BÀN PHÍM TIẾNG HÀN (2-BULSIK 두벌식 / ĐƠN ÂM 단모음 / 10 PHÍM 10키)
        final LinearLayout koLayoutWrap = new LinearLayout(ctx);
        koLayoutWrap.setOrientation(LinearLayout.VERTICAL);
        AppleHigUi.addSectionHeader(p, koLayoutWrap, "Bố cục bàn phím Tiếng Hàn");
        final LinearLayout koLayoutCard = AppleHigUi.createInsetCard(p);
        final LinearLayout koLayoutBox = new LinearLayout(ctx);
        koLayoutBox.setOrientation(LinearLayout.VERTICAL);
        koLayoutBox.setPadding(p.px(16f), p.px(12f), p.px(14f), p.px(12f));
        koLayoutCard.addView(koLayoutBox, new LinearLayout.LayoutParams(AppleHigUi.MATCH, AppleHigUi.WRAP));
        AppleHigUi.mountInsetCard(p, koLayoutWrap, koLayoutCard);
        host.addView(koLayoutWrap, new LinearLayout.LayoutParams(AppleHigUi.MATCH, AppleHigUi.WRAP));

        // 4. CHỌN NGÔN NGỮ BÀN PHÍM (Tìm nhanh + Bật/tắt 1 hoặc nhiều ngôn ngữ)
        AppleHigUi.addSectionHeader(p, host, "Chọn ngôn ngữ bàn phím");
        LinearLayout catalogCard = AppleHigUi.createInsetCard(p);

        LinearLayout filterWrap = new LinearLayout(ctx);
        filterWrap.setOrientation(LinearLayout.HORIZONTAL);
        filterWrap.setGravity(Gravity.CENTER_VERTICAL);
        filterWrap.setPadding(p.px(14f), p.px(10f), p.px(14f), p.px(8f));

        LinearLayout filterPill = new LinearLayout(ctx);
        filterPill.setOrientation(LinearLayout.HORIZONTAL);
        filterPill.setGravity(Gravity.CENTER_VERTICAL);
        GradientDrawable fpBg = new GradientDrawable();
        fpBg.setCornerRadius(p.dp * 10f);
        fpBg.setColor(p.tertiary);
        filterPill.setBackground(fpBg);
        filterPill.setPadding(p.px(10f), p.px(2f), p.px(10f), p.px(2f));

        AppleHigUi.VectorGlyphView searchIc = new AppleHigUi.VectorGlyphView(ctx, AppleHigUi.ICON_SEARCH, p.secondaryLabel);
        LinearLayout.LayoutParams silp = new LinearLayout.LayoutParams(p.px(15f), p.px(15f));
        silp.rightMargin = p.px(8f);
        filterPill.addView(searchIc, silp);

        final EditText langFilterEdit = new EditText(ctx);
        langFilterEdit.setHint("Tìm ngôn ngữ (Việt, Anh, Nhật, Hàn, Trung, Pháp…)");
        langFilterEdit.setTextColor(p.label);
        langFilterEdit.setHintTextColor(p.secondaryLabel);
        langFilterEdit.setTextSize(14f);
        langFilterEdit.setSingleLine(true);
        langFilterEdit.setBackground(null);
        langFilterEdit.setPadding(0, p.px(6f), 0, p.px(6f));
        filterPill.addView(langFilterEdit, new LinearLayout.LayoutParams(0, AppleHigUi.WRAP, 1f));
        filterWrap.addView(filterPill, new LinearLayout.LayoutParams(AppleHigUi.MATCH, AppleHigUi.WRAP));
        catalogCard.addView(filterWrap, new LinearLayout.LayoutParams(AppleHigUi.MATCH, AppleHigUi.WRAP));

        final int catCount = GBramsSmartEngine.CATALOG_LANG_TAGS.length;
        final LinearLayout[] catRows = new LinearLayout[catCount];
        final View[] catSeps = new View[catCount];
        final TextView[] catSubViews = new TextView[catCount];
        final AppleHigUi.HigSwitchView[] catSwitches = new AppleHigUi.HigSwitchView[catCount];
        final String[] catNormSearch = new String[catCount];
        final boolean[] suppressSwitchCallbacks = new boolean[]{false};

        final Runnable[] rebuildAllRef = new Runnable[1];

        for (int i = 0; i < catCount; i++) {
            final int idx = i;
            final String tag = GBramsSmartEngine.CATALOG_LANG_TAGS[i];
            final String nameVi = GBramsSmartEngine.CATALOG_LANG_NAMES_VI[i];
            final String subVi = GBramsSmartEngine.CATALOG_LANG_SUBTITLES_VI[i];
            catNormSearch[i] = GBramsSearch.normalizeText(nameVi + " " + subVi + " " + tag);

            View sep = AppleHigUi.newGap(p);
            catalogCard.addView(sep, new LinearLayout.LayoutParams(AppleHigUi.MATCH, p.px(3f)));
            catSeps[i] = sep;

            LinearLayout row = new LinearLayout(ctx);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setMinimumHeight(p.px(48f));
            row.setPadding(p.px(16f), p.px(9f), p.px(14f), p.px(9f));
            AppleHigUi.applyRowRipple(ctx, row, p);

            int badgeCol = "vi-VN".equals(tag)
                    ? AppleHigUi.IOS_RED
                    : ("en-US".equals(tag) ? AppleHigUi.IOS_BLUE : AppleHigUi.IOS_TEAL);
            FrameLayout badge = AppleHigUi.createSquircleBadge(p, badgeCol, AppleHigUi.ICON_GLOBE);
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(p.px(AppleHigUi.BADGE_DP), p.px(AppleHigUi.BADGE_DP));
            blp.rightMargin = p.px(12f);
            row.addView(badge, blp);

            LinearLayout textCol = new LinearLayout(ctx);
            textCol.setOrientation(LinearLayout.VERTICAL);
            textCol.addView(AppleHigUi.label(ctx, nameVi, 15.5f, p.label, 1));
            TextView subTv = AppleHigUi.label(ctx, subVi, 12.5f, p.secondaryLabel, 0);
            subTv.setPadding(0, p.px(2f), p.px(8f), 0);
            textCol.addView(subTv);
            catSubViews[i] = subTv;
            row.addView(textCol, new LinearLayout.LayoutParams(0, AppleHigUi.WRAP, 1f));

            boolean initOn = GBramsSmartEngine.getEnabledLanguages(ctx).contains(tag);
            final AppleHigUi.HigSwitchView sw = new AppleHigUi.HigSwitchView(p, initOn);
            catSwitches[i] = sw;
            sw.setClickable(true);
            sw.setListener(new AppleHigUi.ToggleListener() {
                @Override
                public void onToggle(boolean checked) {
                    if (suppressSwitchCallbacks[0]) return;
                    List<String> cur = GBramsSmartEngine.getEnabledLanguages(ctx);
                    boolean hasNow = cur.contains(tag);
                    if (checked == hasNow) return;
                    List<String> updated = GBramsSmartEngine.toggleLanguageSelection(cur, tag);
                    if (updated == null) {
                        suppressSwitchCallbacks[0] = true;
                        sw.setChecked(true, true);
                        suppressSwitchCallbacks[0] = false;
                        Toast.makeText(ctx, "Cần bật ít nhất 1 ngôn ngữ cho bàn phím", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    GBramsSmartEngine.setEnabledLanguages(ctx, updated, checked ? tag : null);
                    if (rebuildAllRef[0] != null) rebuildAllRef[0].run();
                    GBramsTypingUi.onActivityResume();
                    if (checked && shouldOfferViMethodPicker(tag)) {
                        showVietnameseMethodDialog(act, rebuildAllRef[0]);
                    } else if (checked && shouldOfferJaLayoutPicker(tag)) {
                        showJapaneseLayoutDialog(act, rebuildAllRef[0]);
                    } else if (checked && shouldOfferKoLayoutPicker(tag)) {
                        showKoreanLayoutDialog(act, rebuildAllRef[0]);
                    }
                }
            });
            sw.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    sw.toggleFromUser();
                }
            });
            LinearLayout.LayoutParams swLp = new LinearLayout.LayoutParams(p.px(51f), p.px(31f));
            swLp.leftMargin = p.px(8f);
            row.addView(sw, swLp);

            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (shouldOfferViMethodPicker(tag) && GBramsSmartEngine.getEnabledLanguages(ctx).contains(tag)) {
                        BramsSound.playFx(ctx, BramsSound.FX_SWITCH);
                        GBramsSmartEngine.selectActiveLanguageTag(ctx, tag);
                        showVietnameseMethodDialog(act, rebuildAllRef[0]);
                    } else if (shouldOfferJaLayoutPicker(tag) && GBramsSmartEngine.getEnabledLanguages(ctx).contains(tag)) {
                        BramsSound.playFx(ctx, BramsSound.FX_SWITCH);
                        GBramsSmartEngine.selectActiveLanguageTag(ctx, tag);
                        showJapaneseLayoutDialog(act, rebuildAllRef[0]);
                    } else if (shouldOfferKoLayoutPicker(tag) && GBramsSmartEngine.getEnabledLanguages(ctx).contains(tag)) {
                        BramsSound.playFx(ctx, BramsSound.FX_SWITCH);
                        GBramsSmartEngine.selectActiveLanguageTag(ctx, tag);
                        showKoreanLayoutDialog(act, rebuildAllRef[0]);
                    } else {
                        sw.toggleFromUser();
                    }
                }
            });
            catalogCard.addView(row, new LinearLayout.LayoutParams(AppleHigUi.MATCH, AppleHigUi.WRAP));
            catRows[idx] = row;
        }

        AppleHigUi.addNavigationRow(
                p, catalogCard, AppleHigUi.IOS_INDIGO, AppleHigUi.ICON_GLOBE,
                "Thêm ngôn ngữ khác theo mã quốc tế",
                "Nhập mã ngôn ngữ chuẩn (VD: eo, la, is, ka, mn, uz, af…) để bật trực tiếp",
                "Thêm mã",
                new Runnable() {
                    @Override
                    public void run() {
                        showCustomLanguageCodeDialog(act, rebuildAllRef[0]);
                    }
                });

        AppleHigUi.mountInsetCard(p, host, catalogCard);

        langFilterEdit.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override
            public void afterTextChanged(Editable s) {
                String q = GBramsSearch.normalizeText(s != null ? s.toString() : "");
                for (int i = 0; i < catCount; i++) {
                    boolean vis = q.isEmpty() || catNormSearch[i].contains(q);
                    catRows[i].setVisibility(vis ? View.VISIBLE : View.GONE);
                    catSeps[i].setVisibility(vis ? View.VISIBLE : View.GONE);
                }
            }
        });

        rebuildAllRef[0] = new Runnable() {
            @Override
            public void run() {
                List<String> enabled = GBramsSmartEngine.syncFromGboardSubtypesIfAdded(ctx);
                String activeTag = GBramsSmartEngine.getActiveLanguageTag(ctx);
                boolean hasVi = anyVietnameseEnabled(enabled);
                boolean hasJa = anyJapaneseEnabled(enabled);
                boolean hasKo = anyKoreanEnabled(enabled);
                String viMethodLabel = GBramsSmartEngine.getViInputMethodLabel(ctx);
                String jaLayoutLabel = GBramsSmartEngine.getJaKeyboardLayoutLabel(ctx);
                String koLayoutLabel = GBramsSmartEngine.getKoKeyboardLayoutLabel(ctx);
                if (viEnhancedSw != null) {
                    viEnhancedSw.setChecked(GBramsSmartEngine.isViEnhancedTelex(ctx), false);
                }

                suppressSwitchCallbacks[0] = true;
                for (int i = 0; i < catCount; i++) {
                    String cTag = GBramsSmartEngine.CATALOG_LANG_TAGS[i];
                    boolean isOn = enabled.contains(cTag);
                    catSwitches[i].setChecked(isOn, false);
                    if (shouldOfferViMethodPicker(cTag) && catSubViews[i] != null) {
                        catSubViews[i].setText(isOn
                                ? ("Đang chọn: " + viMethodLabel + " · Chạm vào dòng để đổi Telex / VNI")
                                : GBramsSmartEngine.CATALOG_LANG_SUBTITLES_VI[i]);
                    } else if (shouldOfferJaLayoutPicker(cTag) && catSubViews[i] != null) {
                        catSubViews[i].setText(isOn
                                ? ("Đang chọn: " + jaLayoutLabel + " · Chạm vào dòng để đổi QWERTY / Kana")
                                : GBramsSmartEngine.CATALOG_LANG_SUBTITLES_VI[i]);
                    } else if (shouldOfferKoLayoutPicker(cTag) && catSubViews[i] != null) {
                        catSubViews[i].setText(isOn
                                ? ("Đang chọn: " + koLayoutLabel + " · Chạm vào dòng để đổi 2-Bulsik / 단모음")
                                : GBramsSmartEngine.CATALOG_LANG_SUBTITLES_VI[i]);
                    }
                }
                suppressSwitchCallbacks[0] = false;

                // Rebuild inline Vietnamese input-method segmented card so it stays 100% synced
                viMethodWrap.setVisibility(hasVi ? View.VISIBLE : View.GONE);
                viRulesWrap.setVisibility(hasVi ? View.VISIBLE : View.GONE);
                if (hasVi) {
                    methodBox.removeAllViews();
                    TextView methodTitle = AppleHigUi.label(ctx, "Phương thức bỏ dấu", 15f, p.label, 1);
                    methodBox.addView(methodTitle);
                    int curMethod = GBramsSmartEngine.getViInputMethod(ctx);
                    final TextView methodDesc = AppleHigUi.label(
                            ctx, describeViInputMethod(curMethod), 12.5f, p.secondaryLabel, 0);
                    methodDesc.setPadding(0, p.px(3f), 0, p.px(9f));
                    methodBox.addView(methodDesc);
                    LinearLayout methodSeg = AppleHigUi.createSegmentedControl(
                            p,
                            GBramsSmartEngine.VI_METHOD_LABELS_VI,
                            GBramsSmartEngine.viMethodIndexForId(curMethod),
                            new AppleHigUi.SegmentListener() {
                                @Override
                                public void onSelect(int index) {
                                    int chosen = GBramsSmartEngine.VI_METHOD_IDS[index];
                                    GBramsSmartEngine.setViInputMethod(ctx, chosen);
                                    methodDesc.setText(describeViInputMethod(chosen));
                                    rebuildAllRef[0].run();
                                    GBramsTypingUi.onActivityResume();
                                }
                            });
                    methodBox.addView(methodSeg, new LinearLayout.LayoutParams(AppleHigUi.MATCH, AppleHigUi.WRAP));
                }

                // Rebuild inline Japanese keyboard layout segmented card (QWERTY Romaji default!)
                jaLayoutWrap.setVisibility(hasJa ? View.VISIBLE : View.GONE);
                if (hasJa) {
                    jaLayoutBox.removeAllViews();
                    TextView jaTitle = AppleHigUi.label(ctx, "Kiểu bàn phím Tiếng Nhật (日本語)", 15f, p.label, 1);
                    jaLayoutBox.addView(jaTitle);
                    String curJaLayout = GBramsSmartEngine.getJaKeyboardLayout(ctx);
                    final TextView jaDesc = AppleHigUi.label(
                            ctx, describeJaKeyboardLayout(curJaLayout), 12.5f, p.secondaryLabel, 0);
                    jaDesc.setPadding(0, p.px(3f), 0, p.px(9f));
                    jaLayoutBox.addView(jaDesc);
                    LinearLayout jaSeg = AppleHigUi.createSegmentedControl(
                            p,
                            GBramsSmartEngine.JA_LAYOUT_LABELS_VI,
                            GBramsSmartEngine.jaLayoutIndexForId(curJaLayout),
                            new AppleHigUi.SegmentListener() {
                                @Override
                                public void onSelect(int index) {
                                    String chosen = GBramsSmartEngine.JA_LAYOUT_IDS[index];
                                    GBramsSmartEngine.setJaKeyboardLayout(ctx, chosen);
                                    jaDesc.setText(describeJaKeyboardLayout(chosen));
                                    rebuildAllRef[0].run();
                                    GBramsTypingUi.onActivityResume();
                                }
                            });
                    jaLayoutBox.addView(jaSeg, new LinearLayout.LayoutParams(AppleHigUi.MATCH, AppleHigUi.WRAP));
                }

                // Rebuild inline Korean keyboard layout segmented card (2-Bulsik / Đơn âm 단모음 / 10 phím)
                koLayoutWrap.setVisibility(hasKo ? View.VISIBLE : View.GONE);
                if (hasKo) {
                    koLayoutBox.removeAllViews();
                    TextView koTitle = AppleHigUi.label(ctx, "Kiểu bàn phím Tiếng Hàn (한국어)", 15f, p.label, 1);
                    koLayoutBox.addView(koTitle);
                    String curKoLayout = GBramsSmartEngine.getKoKeyboardLayout(ctx);
                    final TextView koDesc = AppleHigUi.label(
                            ctx, describeKoKeyboardLayout(curKoLayout), 12.5f, p.secondaryLabel, 0);
                    koDesc.setPadding(0, p.px(3f), 0, p.px(9f));
                    koLayoutBox.addView(koDesc);
                    LinearLayout koSeg = AppleHigUi.createSegmentedControl(
                            p,
                            GBramsSmartEngine.KO_LAYOUT_LABELS_VI,
                            GBramsSmartEngine.koLayoutIndexForId(curKoLayout),
                            new AppleHigUi.SegmentListener() {
                                @Override
                                public void onSelect(int index) {
                                    String chosen = GBramsSmartEngine.KO_LAYOUT_IDS[index];
                                    GBramsSmartEngine.setKoKeyboardLayout(ctx, chosen);
                                    koDesc.setText(describeKoKeyboardLayout(chosen));
                                    rebuildAllRef[0].run();
                                    GBramsTypingUi.onActivityResume();
                                }
                            });
                    koLayoutBox.addView(koSeg, new LinearLayout.LayoutParams(AppleHigUi.MATCH, AppleHigUi.WRAP));
                }

                enabledCard.removeAllViews();
                final boolean multi = enabled.size() >= 2;
                for (int i = 0; i < enabled.size(); i++) {
                    final String tag = enabled.get(i);
                    final boolean isActive = tag.equalsIgnoreCase(activeTag);
                    final boolean isViRow = shouldOfferViMethodPicker(tag);
                    final boolean isJaRow = shouldOfferJaLayoutPicker(tag);
                    final boolean isKoRow = shouldOfferKoLayoutPicker(tag);
                    if (i > 0) {
                        AppleHigUi.addInsetSeparator(p, enabledCard, true);
                    }
                    LinearLayout row = new LinearLayout(ctx);
                    row.setOrientation(LinearLayout.HORIZONTAL);
                    row.setGravity(Gravity.CENTER_VERTICAL);
                    row.setMinimumHeight(p.px(50f));
                    row.setPadding(p.px(16f), p.px(10f), p.px(14f), p.px(10f));
                    row.setClickable(true);
                    AppleHigUi.applyRowRipple(ctx, row, p);

                    FrameLayout badge = AppleHigUi.createSquircleBadge(
                            p,
                            isActive ? AppleHigUi.IOS_BLUE : AppleHigUi.IOS_GRAY,
                            isActive ? AppleHigUi.ICON_CHECK : AppleHigUi.ICON_GLOBE);
                    LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(p.px(AppleHigUi.BADGE_DP), p.px(AppleHigUi.BADGE_DP));
                    blp.rightMargin = p.px(12f);
                    row.addView(badge, blp);

                    LinearLayout textCol = new LinearLayout(ctx);
                    textCol.setOrientation(LinearLayout.VERTICAL);
                    textCol.addView(AppleHigUi.label(
                            ctx,
                            GBramsSmartEngine.displayNameForLangTag(tag, null),
                            16f,
                            p.label,
                            isActive ? 1 : 0));
                    TextView subTv = AppleHigUi.label(ctx, subtitleForLangTag(ctx, tag), 12.5f, p.secondaryLabel, 0);
                    subTv.setPadding(0, p.px(2f), p.px(6f), 0);
                    textCol.addView(subTv);
                    row.addView(textCol, new LinearLayout.LayoutParams(0, AppleHigUi.WRAP, 1f));

                    if (isViRow) {
                        TextView viMethodPill = AppleHigUi.label(
                                ctx, formatViMethodBadgeLabel(viMethodLabel), 12f, p.blue, 1);
                        GradientDrawable pillBg = new GradientDrawable();
                        pillBg.setCornerRadius(p.dp * 8f);
                        pillBg.setColor((p.blue & 0x00FFFFFF) | (p.dark ? 0x2E000000 : 0x18000000));
                        viMethodPill.setBackground(pillBg);
                        viMethodPill.setPadding(p.px(8f), p.px(4f), p.px(8f), p.px(4f));
                        viMethodPill.setOnClickListener(new View.OnClickListener() {
                            @Override
                            public void onClick(View v) {
                                BramsSound.playFx(ctx, BramsSound.FX_SWITCH);
                                GBramsSmartEngine.selectActiveLanguageTag(ctx, tag);
                                showVietnameseMethodDialog(act, rebuildAllRef[0]);
                            }
                        });
                        row.addView(viMethodPill, new LinearLayout.LayoutParams(AppleHigUi.WRAP, AppleHigUi.WRAP));
                    } else if (isJaRow) {
                        TextView jaLayoutPill = AppleHigUi.label(
                                ctx, formatJaLayoutBadgeLabel(jaLayoutLabel), 12f, p.blue, 1);
                        GradientDrawable pillBg = new GradientDrawable();
                        pillBg.setCornerRadius(p.dp * 8f);
                        pillBg.setColor((p.blue & 0x00FFFFFF) | (p.dark ? 0x2E000000 : 0x18000000));
                        jaLayoutPill.setBackground(pillBg);
                        jaLayoutPill.setPadding(p.px(8f), p.px(4f), p.px(8f), p.px(4f));
                        jaLayoutPill.setOnClickListener(new View.OnClickListener() {
                            @Override
                            public void onClick(View v) {
                                BramsSound.playFx(ctx, BramsSound.FX_SWITCH);
                                GBramsSmartEngine.selectActiveLanguageTag(ctx, tag);
                                showJapaneseLayoutDialog(act, rebuildAllRef[0]);
                            }
                        });
                        row.addView(jaLayoutPill, new LinearLayout.LayoutParams(AppleHigUi.WRAP, AppleHigUi.WRAP));
                    } else if (isKoRow) {
                        TextView koLayoutPill = AppleHigUi.label(
                                ctx, formatKoLayoutBadgeLabel(koLayoutLabel), 12f, p.blue, 1);
                        GradientDrawable pillBg = new GradientDrawable();
                        pillBg.setCornerRadius(p.dp * 8f);
                        pillBg.setColor((p.blue & 0x00FFFFFF) | (p.dark ? 0x2E000000 : 0x18000000));
                        koLayoutPill.setBackground(pillBg);
                        koLayoutPill.setPadding(p.px(8f), p.px(4f), p.px(8f), p.px(4f));
                        koLayoutPill.setOnClickListener(new View.OnClickListener() {
                            @Override
                            public void onClick(View v) {
                                BramsSound.playFx(ctx, BramsSound.FX_SWITCH);
                                GBramsSmartEngine.selectActiveLanguageTag(ctx, tag);
                                showKoreanLayoutDialog(act, rebuildAllRef[0]);
                            }
                        });
                        row.addView(koLayoutPill, new LinearLayout.LayoutParams(AppleHigUi.WRAP, AppleHigUi.WRAP));
                    } else if (isActive || multi) {
                        TextView statusPill = AppleHigUi.label(
                                ctx,
                                isActive ? "Đang gõ" : "Chạm để gõ",
                                12f,
                                isActive ? p.blue : p.secondaryLabel,
                                isActive ? 1 : 0);
                        if (isActive) {
                            GradientDrawable pillBg = new GradientDrawable();
                            pillBg.setCornerRadius(p.dp * 8f);
                            pillBg.setColor((p.blue & 0x00FFFFFF) | (p.dark ? 0x2E000000 : 0x18000000));
                            statusPill.setBackground(pillBg);
                            statusPill.setPadding(p.px(8f), p.px(3f), p.px(8f), p.px(3f));
                        } else {
                            statusPill.setPadding(p.px(4f), 0, p.px(4f), 0);
                        }
                        row.addView(statusPill, new LinearLayout.LayoutParams(AppleHigUi.WRAP, AppleHigUi.WRAP));
                    }

                    final AppleHigUi.HigSwitchView sw = new AppleHigUi.HigSwitchView(p, true);
                    sw.setClickable(true);
                    sw.setListener(new AppleHigUi.ToggleListener() {
                        @Override
                        public void onToggle(boolean checked) {
                            if (checked) return;
                            List<String> cur = GBramsSmartEngine.getEnabledLanguages(ctx);
                            List<String> next = GBramsSmartEngine.toggleLanguageSelection(cur, tag);
                            if (next == null) {
                                sw.setChecked(true, true);
                                Toast.makeText(ctx, "Cần bật ít nhất 1 ngôn ngữ cho bàn phím", Toast.LENGTH_SHORT).show();
                                return;
                            }
                            GBramsSmartEngine.setEnabledLanguages(ctx, next, null);
                            rebuildAllRef[0].run();
                            GBramsTypingUi.onActivityResume();
                        }
                    });
                    sw.setOnClickListener(new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            sw.toggleFromUser();
                        }
                    });
                    LinearLayout.LayoutParams swLp = new LinearLayout.LayoutParams(p.px(51f), p.px(31f));
                    swLp.leftMargin = p.px(8f);
                    row.addView(sw, swLp);

                    row.setOnClickListener(new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            BramsSound.playFx(ctx, BramsSound.FX_SWITCH);
                            GBramsSmartEngine.selectActiveLanguageTag(ctx, tag);
                            rebuildAllRef[0].run();
                            GBramsTypingUi.onActivityResume();
                            if (isViRow) {
                                showVietnameseMethodDialog(act, rebuildAllRef[0]);
                            } else if (isJaRow) {
                                showJapaneseLayoutDialog(act, rebuildAllRef[0]);
                            } else if (isKoRow) {
                                showKoreanLayoutDialog(act, rebuildAllRef[0]);
                            }
                        }
                    });
                    enabledCard.addView(row, new LinearLayout.LayoutParams(AppleHigUi.MATCH, AppleHigUi.WRAP));
                }

                // Helpful 1-tap Globe key restore if user enabled 2+ languages while switch key was set to Emoji/Hidden
                int swKeyMode = GBramsEnginePrefs.getSwitchKeyMode(ctx);
                if (multi && swKeyMode != 0) {
                    String curSwName = swKeyMode == 1 ? "Emoji" : "Ẩn";
                    AppleHigUi.addNavigationRow(
                            p, enabledCard, AppleHigUi.IOS_TEAL, AppleHigUi.ICON_GLOBE,
                            "Hiện phím Quả địa cầu cạnh phím cách",
                            "Đang đặt là \"" + curSwName + "\" — chạm để bật lại phím Quả địa cầu",
                            "Bật ngay",
                            new Runnable() {
                                @Override
                                public void run() {
                                    GBramsEnginePrefs.setSwitchKeyMode(ctx, 0);
                                    act.onSearchToggleMutated();
                                    rebuildAllRef[0].run();
                                    Toast.makeText(ctx, "Đã hiện phím Quả địa cầu cạnh phím cách", Toast.LENGTH_SHORT).show();
                                }
                            });
                }

                if (!multi) {
                    modeFooter.setText(
                            "Chế độ 1 ngôn ngữ cố định: bàn phím luôn giữ nguyên ngôn ngữ này; vuốt ngang phím cách sẽ trượt con trỏ mượt thay vì đổi ngôn ngữ.");
                } else {
                    modeFooter.setText(
                            "Đang bật " + enabled.size() + " ngôn ngữ: chạm vào tên ngôn ngữ để gõ ngay, hoặc dùng phím Quả địa cầu / vuốt ngang phím cách để chuyển vòng tròn.");
                }
            }
        };

        sResumeRefresh = new WeakReference<Runnable>(rebuildAllRef[0]);
        rebuildAllRef[0].run();
    }

    private static void showCustomLanguageCodeDialog(
            final BramsSettingsActivity act, final Runnable onAdded) {
        if (act == null || act.isFinishing()) return;
        final AppleHigUi.HigPalette p = act.hig;
        final Dialog dlg = new Dialog(act);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dlg.setCanceledOnTouchOutside(true);

        DisplayMetrics dm = act.getResources().getDisplayMetrics();
        int targetW = GBramsUpdater.computePopupWidthPx(dm.widthPixels, p.dp, 1.0f);

        LinearLayout card = new LinearLayout(act);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(p.px(20f), p.px(18f), p.px(20f), p.px(16f));
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(p.dp * 20f);
        bg.setColor(p.dark ? 0xFF1E1E22 : 0xFFFFFFFF);
        bg.setStroke(Math.max(1, Math.round(p.dp * 0.7f)), p.separator);
        card.setBackground(bg);

        card.addView(AppleHigUi.label(act, "Thêm ngôn ngữ theo mã quốc tế", 17f, p.label, 1));
        TextView sub = AppleHigUi.label(
                act,
                "Nhập mã ngôn ngữ chuẩn BCP-47 (ví dụ: eo, la, is, ka, mn, uz, af, sw):",
                13f, p.secondaryLabel, 0);
        sub.setPadding(0, p.px(4f), 0, p.px(10f));
        card.addView(sub);

        final EditText input = new EditText(act);
        input.setHint("Mã ngôn ngữ (VD: is, ka, eo)");
        input.setHintTextColor(p.secondaryLabel);
        input.setTextColor(p.label);
        input.setTextSize(14.5f);
        input.setSingleLine(true);
        input.setPadding(p.px(12f), p.px(10f), p.px(12f), p.px(10f));
        GradientDrawable ibg = new GradientDrawable();
        ibg.setCornerRadius(p.dp * 10f);
        ibg.setColor(p.tertiary);
        input.setBackground(ibg);
        card.addView(input, new LinearLayout.LayoutParams(AppleHigUi.MATCH, AppleHigUi.WRAP));

        LinearLayout btnRow = new LinearLayout(act);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams brLp = new LinearLayout.LayoutParams(AppleHigUi.MATCH, AppleHigUi.WRAP);
        brLp.topMargin = p.px(14f);

        TextView cancelBtn = AppleHigUi.label(act, "Huỷ", 14.5f, p.secondaryLabel, 1);
        cancelBtn.setGravity(Gravity.CENTER);
        cancelBtn.setPadding(p.px(10f), p.px(10f), p.px(10f), p.px(10f));
        GradientDrawable cbg = new GradientDrawable();
        cbg.setCornerRadius(p.dp * 10f);
        cbg.setColor(p.tertiary);
        cancelBtn.setBackground(cbg);
        cancelBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
            }
        });
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, AppleHigUi.WRAP, 1f);
        clp.rightMargin = p.px(8f);
        btnRow.addView(cancelBtn, clp);

        TextView addBtn = AppleHigUi.label(act, "Bật ngôn ngữ", 14.5f, 0xFFFFFFFF, 1);
        addBtn.setGravity(Gravity.CENTER);
        addBtn.setPadding(p.px(10f), p.px(10f), p.px(10f), p.px(10f));
        GradientDrawable abg = new GradientDrawable();
        abg.setCornerRadius(p.dp * 10f);
        abg.setColor(p.fill);
        addBtn.setBackground(abg);
        addBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String raw = input.getText() != null ? input.getText().toString().trim() : "";
                String canon = GBramsSmartEngine.canonicalizeLangTag(raw);
                if (canon.length() < 2 || canon.length() > 12 || canon.indexOf(' ') >= 0) {
                    Toast.makeText(act, "Mã ngôn ngữ không hợp lệ", Toast.LENGTH_SHORT).show();
                    return;
                }
                List<String> cur = GBramsSmartEngine.getEnabledLanguages(act);
                if (!cur.contains(canon)) {
                    List<String> next = GBramsSmartEngine.toggleLanguageSelection(cur, canon);
                    if (next != null) {
                        GBramsSmartEngine.setEnabledLanguages(act, next, canon);
                    }
                } else {
                    GBramsSmartEngine.selectActiveLanguageTag(act, canon);
                }
                dlg.dismiss();
                if (onAdded != null) onAdded.run();
                GBramsTypingUi.onActivityResume();
            }
        });
        btnRow.addView(addBtn, new LinearLayout.LayoutParams(0, AppleHigUi.WRAP, 1f));
        card.addView(btnRow, brLp);

        dlg.setContentView(card);
        Window w = dlg.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(0));
            w.setLayout(targetW, AppleHigUi.WRAP);
        }
        dlg.show();
    }
}
