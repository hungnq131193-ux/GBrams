package com.bramsgboard.mod;

import android.app.AlertDialog;
import android.app.Dialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.text.InputFilter;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** AI Rambler part of the "Giọng nói" page. */
final class GBramsRamblerUi {
    private GBramsRamblerUi() {}

    private interface TextSink {
        void set(String value);
    }

    static final String[] STYLE_PRESETS = {"Tự nhiên", "Lịch sự", "Ngắn gọn"};
    static final String[] STYLE_PRESET_TEXTS = {
            "Viết tự nhiên như nhắn tin cho bạn bè, giữ nguyên cách xưng hô của tôi",
            "Viết lịch sự, đủ câu, đúng chính tả, phù hợp công việc",
            "Viết ngắn gọn, bỏ từ thừa, giữ đủ ý"
    };

    static void populate(final BramsSettingsActivity act, final LinearLayout host) {
        LinearLayout box = new LinearLayout(act);
        box.setOrientation(LinearLayout.VERTICAL);
        host.addView(box, new LinearLayout.LayoutParams(AppleHigUi.MATCH, AppleHigUi.WRAP));
        fill(act, box);
    }

    private static void fill(final BramsSettingsActivity act, final LinearLayout box) {
        box.removeAllViews();
        final AppleHigUi.HigPalette p = act.hig;
        final Runnable refresh = new Runnable() {
            @Override
            public void run() {
                if (!act.isFinishing()) fill(act, box);
            }
        };

        AppleHigUi.addSectionHeader(p, box, "AI Rambler: Nghe & Nhập");
        LinearLayout c = AppleHigUi.createInsetCard(p);
        toggle(p, c, AppleHigUi.IOS_BLUE, AppleHigUi.ICON_GLOBE, "Tự thử lại khi mạng yếu",
                "Gửi lại đoạn vừa nói nếu lần đầu chậm hoặc lỗi", GBramsRambler.KEY_RETRY);
        toggle(p, c, AppleHigUi.IOS_GREEN, AppleHigUi.ICON_MIC, "Giữ câu khi dừng sớm",
                "Câu ngắn hoặc bấm dừng nhanh vẫn được xử lý", GBramsRambler.KEY_KEEP_EARLY);
        toggle(p, c, AppleHigUi.IOS_INDIGO, AppleHigUi.ICON_MAGIC, "Sửa đoạn đang chọn",
                "Bôi đen đoạn chữ rồi nói cách muốn sửa", GBramsRambler.KEY_EDIT_SELECTION);
        toggle(p, c, AppleHigUi.IOS_TEAL, AppleHigUi.ICON_SPARKLE, "Hiểu ứng dụng đang mở",
                "Gửi tên ứng dụng, loại ô nhập và gợi ý trong ô cho Google", GBramsRambler.KEY_APP_CONTEXT);
        toggle(p, c, AppleHigUi.IOS_ORANGE, AppleHigUi.ICON_FONT, "Bung gõ tắt sau khi nói",
                "Dùng danh sách trong Từ điển cá nhân & Gõ tắt", GBramsRambler.KEY_SHORTCUTS);
        toggle(p, c, AppleHigUi.IOS_RED, AppleHigUi.ICON_MIC, "Nói \"gửi đi\" để gửi tin",
                "Ngắt nhịp rồi nói \"gửi đi\" hoặc \"gửi tin nhắn\" ở cuối", GBramsRambler.KEY_VOICE_SEND);
        AppleHigUi.mountInsetCard(p, box, c);
        AppleHigUi.addSectionFooter(p, box,
                "Các mục AI Rambler chỉ có tác dụng ở chế độ AI Rambler. Gửi bằng giọng nói cần ô nhập có nút Gửi trên bàn phím.");

        AppleHigUi.addSectionHeader(p, box, "AI Rambler: Dịch khi nói");
        c = AppleHigUi.createInsetCard(p);
        toggle(p, c, AppleHigUi.IOS_BLUE, AppleHigUi.ICON_GLOBE, "Dịch câu vừa nói",
                "Nói một thứ tiếng, ô nhập nhận thứ tiếng khác", GBramsRamblerTranslate.KEY_ON);
        final String lang = GBramsRambler.getText(act, GBramsRamblerTranslate.KEY_LANG);
        AppleHigUi.addNavigationRow(p, c, AppleHigUi.IOS_GREEN, AppleHigUi.ICON_GLOBE, "Dịch mọi ứng dụng sang", null,
                lang.isEmpty() ? "Không" : GBramsRamblerTranslate.langName(lang), new Runnable() {
                    @Override
                    public void run() {
                        pickLanguage(act, "Dịch mọi ứng dụng sang", "Không, chỉ các ứng dụng bên dưới", new TextSink() {
                            @Override
                            public void set(String v) {
                                GBramsRambler.setText(act, GBramsRamblerTranslate.KEY_LANG, v);
                                refresh.run();
                            }
                        });
                    }
                });
        toggle(p, c, AppleHigUi.IOS_INDIGO, AppleHigUi.ICON_FONT, "Giữ cả bản gốc",
                "Bản gốc ở trên, bản dịch ở dòng dưới", GBramsRamblerTranslate.KEY_BILINGUAL);
        for (Map.Entry<String, String> e : GBramsRamblerTranslate.getAppRules(act).entrySet()) {
            final String pkg = e.getKey();
            String v = e.getValue();
            boolean both = v.endsWith("+");
            String name = GBramsRamblerTranslate.langName(both ? v.substring(0, v.length() - 1) : v);
            AppleHigUi.addNavigationRow(p, c, AppleHigUi.IOS_PURPLE, AppleHigUi.ICON_SPARKLE, appLabel(act, pkg),
                    both ? name + " · kèm bản gốc" : name, "Sửa", new Runnable() {
                        @Override
                        public void run() {
                            editAppRule(act, pkg, refresh);
                        }
                    });
        }
        AppleHigUi.addNavigationRow(p, c, AppleHigUi.IOS_PURPLE, AppleHigUi.ICON_SPARKLE, "Chọn riêng cho ứng dụng",
                "Mỗi ứng dụng một ngôn ngữ", "Thêm", new Runnable() {
                    @Override
                    public void run() {
                        pickApp(act, new TextSink() {
                            @Override
                            public void set(String pkg) {
                                editAppRule(act, pkg, refresh);
                            }
                        });
                    }
                });
        AppleHigUi.mountInsetCard(p, box, c);
        AppleHigUi.addSectionFooter(p, box,
                "Chữ gốc vào ô nhập trước, bản dịch thay vào sau khoảng một giây, đừng di con trỏ trong lúc đó. "
                        + "Chạm \"Bản gốc\" để trả lại. Câu cần dịch được gửi tới Google Dịch.");

        AppleHigUi.addSectionHeader(p, box, "AI Rambler: Phong cách & Từ riêng");
        c = AppleHigUi.createInsetCard(p);
        final String style = GBramsRambler.getText(act, GBramsRambler.KEY_STYLE);
        AppleHigUi.addNavigationRow(p, c, AppleHigUi.IOS_BLUE, AppleHigUi.ICON_FONT, "Phong cách viết chung",
                style.isEmpty() ? "Để Rambler tự quyết định" : style, style.isEmpty() ? "Đặt" : "Sửa", new Runnable() {
                    @Override
                    public void run() {
                        editText(act, "Phong cách viết chung", "Mô tả cách viết bạn muốn", style,
                                GBramsRambler.MAX_STYLE_CHARS, true, new TextSink() {
                                    @Override
                                    public void set(String v) {
                                        GBramsRambler.setText(act, GBramsRambler.KEY_STYLE, v);
                                        refresh.run();
                                    }
                                });
                    }
                });
        for (Map.Entry<String, String> e : GBramsRambler.getAppStyles(act).entrySet()) {
            final String pkg = e.getKey();
            AppleHigUi.addNavigationRow(p, c, AppleHigUi.IOS_PURPLE, AppleHigUi.ICON_SPARKLE, appLabel(act, pkg),
                    e.getValue(), "Sửa", new Runnable() {
                        @Override
                        public void run() {
                            editAppStyle(act, pkg, refresh);
                        }
                    });
        }
        AppleHigUi.addNavigationRow(p, c, AppleHigUi.IOS_PURPLE, AppleHigUi.ICON_SPARKLE, "Phong cách theo ứng dụng",
                "Thay phong cách chung khi dùng ứng dụng đó", "Thêm", new Runnable() {
                    @Override
                    public void run() {
                        pickApp(act, new TextSink() {
                            @Override
                            public void set(String pkg) {
                                editAppStyle(act, pkg, refresh);
                            }
                        });
                    }
                });
        toggle(p, c, AppleHigUi.IOS_INDIGO, AppleHigUi.ICON_BOOK, "Dùng từ điển cá nhân",
                "Viết đúng tên riêng trong Gõ tắt và danh sách bên dưới", GBramsRambler.KEY_USE_DICT);
        final String words = GBramsRambler.getText(act, GBramsRambler.KEY_WORDS);
        AppleHigUi.addNavigationRow(p, c, AppleHigUi.IOS_GREEN, AppleHigUi.ICON_BOOK, "Từ cần viết đúng",
                words.isEmpty() ? "Tên người, tên công ty, thuật ngữ" : words, words.isEmpty() ? "Thêm" : "Sửa",
                new Runnable() {
                    @Override
                    public void run() {
                        editText(act, "Từ cần viết đúng", "Cách nhau bằng dấu phẩy", words,
                                GBramsRambler.MAX_WORDS_CHARS, false, new TextSink() {
                                    @Override
                                    public void set(String v) {
                                        GBramsRambler.setText(act, GBramsRambler.KEY_WORDS, v);
                                        refresh.run();
                                    }
                                });
                    }
                });
        AppleHigUi.mountInsetCard(p, box, c);
        AppleHigUi.addSectionFooter(p, box,
                "Phong cách và từ riêng được gửi cho Google cùng giọng nói. Cụm gõ tắt có số, email hoặc địa chỉ dài không bao giờ được gửi. "
                        + "Từ riêng không gửi ở ô mật khẩu và ô ẩn danh.");

        AppleHigUi.addSectionHeader(p, box, "AI Rambler: Sóng âm");
        c = AppleHigUi.createInsetCard(p);
        segment(p, c, "Kiểu", GBramsRamblerWave.STYLE_LABELS, GBramsRamblerWave.KEY_STYLE, GBramsRamblerWave.BARS);
        AppleHigUi.addInsetSeparator(p, c, false);
        segment(p, c, "Màu", GBramsRamblerWave.COLOR_LABELS, GBramsRamblerWave.KEY_COLOR, 0);
        AppleHigUi.mountInsetCard(p, box, c);
        AppleHigUi.addSectionFooter(p, box, "Cần Android 13 trở lên. \"Gốc\" là dải sáng có sẵn của Gboard, không đổi màu.");
    }

    private static void toggle(final AppleHigUi.HigPalette p, LinearLayout card, int color, String icon,
                               String title, String sub, final String key) {
        AppleHigUi.addSwitchRow(p, card, color, icon, title, sub, GBramsRambler.isOn(p.ctx, key),
                new AppleHigUi.ToggleListener() {
                    @Override
                    public void onToggle(boolean checked) {
                        GBramsRambler.setOn(p.ctx, key, checked);
                    }
                });
    }

    private static void segment(final AppleHigUi.HigPalette p, LinearLayout card, String title, String[] labels,
                                final String key, int def) {
        LinearLayout box = new LinearLayout(p.ctx);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(p.px(16f), p.px(11f), p.px(14f), p.px(12f));
        TextView t = AppleHigUi.label(p.ctx, title, 15f, p.label, 1);
        t.setPadding(0, 0, 0, p.px(8f));
        box.addView(t);
        final SharedPreferences sp = BramsPrefs.get(p.ctx);
        int cur = sp != null ? sp.getInt(key, def) : def;
        if (cur < 0 || cur >= labels.length) cur = def;
        box.addView(AppleHigUi.createSegmentedControl(p, labels, cur, new AppleHigUi.SegmentListener() {
            @Override
            public void onSelect(int index) {
                if (sp == null) return;
                sp.edit().putInt(key, index).apply();
                GBramsRambler.reload(p.ctx);
            }
        }), new LinearLayout.LayoutParams(AppleHigUi.MATCH, AppleHigUi.WRAP));
        card.addView(box, new LinearLayout.LayoutParams(AppleHigUi.MATCH, AppleHigUi.WRAP));
    }

    private static void editAppStyle(final BramsSettingsActivity act, final String pkg, final Runnable refresh) {
        String cur = GBramsRambler.getAppStyles(act).get(pkg);
        editText(act, appLabel(act, pkg), "Để trống rồi Lưu để xoá", cur, GBramsRambler.MAX_STYLE_CHARS, true,
                new TextSink() {
                    @Override
                    public void set(String v) {
                        GBramsRambler.putInMap(act, GBramsRambler.KEY_APP_STYLES, pkg, v);
                        refresh.run();
                    }
                });
    }

    private static void editAppRule(final BramsSettingsActivity act, final String pkg, final Runnable refresh) {
        boolean exists = GBramsRamblerTranslate.getAppRules(act).containsKey(pkg);
        pickLanguage(act, appLabel(act, pkg), exists ? "Xoá lựa chọn riêng" : null, new TextSink() {
            @Override
            public void set(final String code) {
                if (code.isEmpty()) {
                    GBramsRambler.putInMap(act, GBramsRamblerTranslate.KEY_APPS, pkg, "");
                    refresh.run();
                    return;
                }
                pick(act, GBramsRamblerTranslate.langName(code), new String[]{"Chỉ bản dịch", "Kèm bản gốc"},
                        new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(DialogInterface d, int which) {
                                GBramsRambler.putInMap(act, GBramsRamblerTranslate.KEY_APPS, pkg,
                                        which == 1 ? code + "+" : code);
                                refresh.run();
                            }
                        });
            }
        });
    }

    private static void pickLanguage(BramsSettingsActivity act, String title, String noneLabel, final TextSink sink) {
        final int shift = noneLabel != null ? 1 : 0;
        String[] items = new String[GBramsRamblerTranslate.LANG_NAMES.length + shift];
        if (shift == 1) items[0] = noneLabel;
        System.arraycopy(GBramsRamblerTranslate.LANG_NAMES, 0, items, shift, items.length - shift);
        pick(act, title, items, new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface d, int which) {
                sink.set(which < shift ? "" : GBramsRamblerTranslate.LANG_CODES[which - shift]);
            }
        });
    }

    private static void pick(BramsSettingsActivity act, String title, String[] items, DialogInterface.OnClickListener l) {
        if (act.isFinishing()) return;
        new AlertDialog.Builder(act, act.hig.dark
                ? android.R.style.Theme_DeviceDefault_Dialog_Alert
                : android.R.style.Theme_DeviceDefault_Light_Dialog_Alert)
                .setTitle(title).setItems(items, l).setNegativeButton("Huỷ", null).show();
    }

    /** Labels are read off the UI thread: a phone can have a few hundred launcher apps. */
    private static void pickApp(final BramsSettingsActivity act, final TextSink sink) {
        new Thread(new Runnable() {
            @Override
            public void run() {
                final List<String[]> apps = new ArrayList<String[]>();
                try {
                    PackageManager pm = act.getPackageManager();
                    HashSet<String> seen = new HashSet<String>();
                    List<ResolveInfo> found = pm.queryIntentActivities(
                            new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0);
                    for (ResolveInfo r : found) {
                        String pkg = r.activityInfo.packageName;
                        if (seen.add(pkg)) apps.add(new String[]{String.valueOf(r.loadLabel(pm)), pkg});
                    }
                    final Collator order = Collator.getInstance(new Locale("vi"));
                    Collections.sort(apps, new Comparator<String[]>() {
                        @Override
                        public int compare(String[] a, String[] b) {
                            return order.compare(a[0], b[0]);
                        }
                    });
                } catch (Throwable ignore) {}
                act.runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        String[] names = new String[apps.size()];
                        for (int i = 0; i < names.length; i++) names[i] = apps.get(i)[0];
                        pick(act, "Chọn ứng dụng", names, new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(DialogInterface d, int which) {
                                sink.set(apps.get(which)[1]);
                            }
                        });
                    }
                });
            }
        }, "GBrams-AppList").start();
    }

    private static String appLabel(Context ctx, String pkg) {
        try {
            PackageManager pm = ctx.getPackageManager();
            return String.valueOf(pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)));
        } catch (Throwable t) {
            return pkg;
        }
    }

    private static void editText(final BramsSettingsActivity act, String title, String hint, String value,
                                 int maxChars, boolean presets, final TextSink sink) {
        if (act.isFinishing()) return;
        final AppleHigUi.HigPalette p = act.hig;
        final Dialog dlg = new Dialog(act);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout card = new LinearLayout(act);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(p.px(20f), p.px(18f), p.px(20f), p.px(16f));
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(p.dp * 20f);
        bg.setColor(p.dark ? 0xFF1E1E22 : 0xFFFFFFFF);
        card.setBackground(bg);
        card.addView(AppleHigUi.label(act, title, 17f, p.label, 1));

        final EditText edit = GBramsToolsUi.buildHigInput(act, p, hint);
        edit.setSingleLine(false);
        edit.setMaxLines(6);
        edit.setMinLines(2);
        edit.setGravity(Gravity.TOP | Gravity.START);
        edit.setFilters(new InputFilter[]{new InputFilter.LengthFilter(maxChars)});
        if (value != null) edit.setText(value);
        card.addView(edit, row(p));

        if (presets) {
            LinearLayout chips = new LinearLayout(act);
            for (int i = 0; i < STYLE_PRESETS.length; i++) {
                final String text = STYLE_PRESET_TEXTS[i];
                TextView chip = GBramsToolsUi.buildDialogButton(act, p, STYLE_PRESETS[i], p.blue, false);
                chip.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        edit.setText(text);
                        edit.setSelection(edit.length());
                    }
                });
                chips.addView(chip, cell(p, i > 0));
            }
            card.addView(chips, row(p));
        }

        LinearLayout buttons = new LinearLayout(act);
        TextView cancel = GBramsToolsUi.buildDialogButton(act, p, "Huỷ", p.secondaryLabel, false);
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
            }
        });
        buttons.addView(cancel, cell(p, false));
        TextView save = GBramsToolsUi.buildDialogButton(act, p, "Lưu", p.blue, true);
        save.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
                sink.set(edit.getText().toString());
            }
        });
        buttons.addView(save, cell(p, true));
        card.addView(buttons, row(p));

        dlg.setContentView(card);
        Window w = dlg.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(0));
            w.setLayout(GBramsUpdater.computePopupWidthPx(
                    act.getResources().getDisplayMetrics().widthPixels, p.dp, 1.0f), AppleHigUi.WRAP);
            w.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
        }
        dlg.show();
        edit.requestFocus();
        edit.setSelection(edit.length());
    }

    private static LinearLayout.LayoutParams row(AppleHigUi.HigPalette p) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(AppleHigUi.MATCH, AppleHigUi.WRAP);
        lp.topMargin = p.px(12f);
        return lp;
    }

    private static LinearLayout.LayoutParams cell(AppleHigUi.HigPalette p, boolean gap) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, AppleHigUi.WRAP, 1f);
        if (gap) lp.leftMargin = p.px(8f);
        return lp;
    }
}
