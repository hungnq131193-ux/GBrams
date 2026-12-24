package com.bramsgboard.mod;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.media.AudioManager;
import android.view.Gravity;
import android.view.View;
import android.view.animation.LinearInterpolator;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.lang.ref.WeakReference;
import java.util.Random;

/**
 * Tab 2 ("Cảm giác gõ") of GBrams 1.0.2 — Apple HIG unified acoustic & tactile settings:
 * 14 mechanical switches (0ms SoundPool), 3D spring physics, system haptics, key pop-up, and hold delay.
 */
public final class BramsSoundUi {
    private static final int MATCH = -1;
    private static final int WRAP = -2;

    public static final String PATH_SPEAKER_HIGH =
            "M155.51,24.81a8,8,0,0,0-8.42.88L77.25,80H32A16,16,0,0,0,16,96v64a16,16,0,0,0,16,16H77.25l69.84,54.31A8,8,0,0,0,160,224V32A8,8,0,0,0,155.51,24.81ZM32,96H72v64H32ZM144,207.64,88,164.09V91.91l56-43.55Zm54-106.08a40,40,0,0,1,0,52.88,8,8,0,0,1-12-10.58,24,24,0,0,0,0-31.72,8,8,0,0,1-12-10.58ZM248,128a79.9,79.9,0,0,1-20.37,53.34,8,8,0,0,1-11.92-10.67,64,64,0,0,0,0-85.33,8,8,0,1,1,11.92-10.67A79.83,79.83,0,0,1,248,128Z";
    public static final String PATH_SPEAKER_SIMPLE_HIGH =
            "M163.51,24.81a8,8,0,0,0-8.42.88L85.25,80H40A16,16,0,0,0,24,96v64a16,16,0,0,0,16,16H85.25l69.84,54.31A8,8,0,0,0,168,224V32A8,8,0,0,0,163.51,24.81ZM152,207.64,92.91,161.69A7.94,7.94,0,0,0,88,160H40V96H88a7.94,7.94,0,0,0,4.91-1.69L152,48.36ZM208,104v48a8,8,0,0,1-16,0V104a8,8,0,0,1,16,0Zm32-16v80a8,8,0,0,1-16,0V88a8,8,0,0,1,16,0Z";
    public static final String PATH_SPEAKER_SLASH =
            "M53.92,34.62A8,8,0,1,0,42.08,45.38L73.55,80H32A16,16,0,0,0,16,96v64a16,16,0,0,0,16,16H77.25l69.84,54.31A8,8,0,0,0,160,224V175.09l42.08,46.29a8,8,0,1,0,11.84-10.76ZM32,96H72v64H32ZM144,207.64,88,164.09V95.89l56,61.6Zm42-63.77a24,24,0,0,0,0-31.72,8,8,0,1,1,12-10.57,40,40,0,0,1,0,52.88,8,8,0,0,1-12-10.59Zm-80.16-76a8,8,0,0,1,1.4-11.23l39.85-31A8,8,0,0,1,160,32v74.83a8,8,0,0,1-16,0V48.36l-26.94,21A8,8,0,0,1,105.84,67.91ZM248,128a79.9,79.9,0,0,1-20.37,53.34,8,8,0,0,1-11.92-10.67,64,64,0,0,0,0-85.33,8,8,0,1,1,11.92-10.67A79.83,79.83,0,0,1,248,128Z";
    public static final String PATH_WAVEFORM =
            "M56,96v64a8,8,0,0,1-16,0V96a8,8,0,0,1,16,0ZM88,24a8,8,0,0,0-8,8V224a8,8,0,0,0,16,0V32A8,8,0,0,0,88,24Zm40,32a8,8,0,0,0-8,8V192a8,8,0,0,0,16,0V64A8,8,0,0,0,128,56Zm40,32a8,8,0,0,0-8,8v64a8,8,0,0,0,16,0V96A8,8,0,0,0,168,88Zm40-16a8,8,0,0,0-8,8v96a8,8,0,0,0,16,0V80A8,8,0,0,0,208,72Z";
    public static final String PATH_WARNING =
            "M236.8,188.09,149.35,36.22h0a24.76,24.76,0,0,0-42.7,0L19.2,188.09a23.51,23.51,0,0,0,0,23.72A24.35,24.35,0,0,0,40.55,224h174.9a24.35,24.35,0,0,0,21.33-12.19A23.51,23.51,0,0,0,236.8,188.09ZM222.93,203.8a8.5,8.5,0,0,1-7.48,4.2H40.55a8.5,8.5,0,0,1-7.48-4.2,7.59,7.59,0,0,1,0-7.72L120.52,44.21a8.75,8.75,0,0,1,15,0l87.45,151.87A7.59,7.59,0,0,1,222.93,203.8ZM120,144V104a8,8,0,0,1,16,0v40a8,8,0,0,1-16,0Zm20,36a12,12,0,1,1-12-12A12,12,0,0,1,140,180Z";

    private static WeakReference<Runnable> activeRefresh;

    private BramsSoundUi() {}

    public static void onActivityResume() {
        Runnable r = activeRefresh != null ? activeRefresh.get() : null;
        if (r != null) r.run();
    }

    public static void populateSoundTab(final BramsSettingsActivity act, LinearLayout host) {
        BramsSound.warmUp(act);
        final AppleHigUi.HigPalette p = act.hig;
        final SharedPreferences sp = act.sp;
        final AudioManager am = (AudioManager) act.getSystemService(Context.AUDIO_SERVICE);

        // 0. Audio muted warning banner (auto-hidden when normal)
        final LinearLayout warnBox = new LinearLayout(act);
        warnBox.setOrientation(LinearLayout.HORIZONTAL);
        warnBox.setGravity(Gravity.CENTER_VERTICAL);
        GradientDrawable warnBg = new GradientDrawable();
        warnBg.setCornerRadius(p.dp * 18f);
        warnBg.setColor(p.dark ? 0x2EFF9F0A : 0x1FFF9500);
        warnBox.setBackground(warnBg);
        int wp = p.px(14f);
        warnBox.setPadding(wp, p.px(11f), wp, p.px(11f));
        LinearLayout.LayoutParams wblp = new LinearLayout.LayoutParams(MATCH, WRAP);
        wblp.topMargin = p.px(10f);

        AppleHigUi.VectorGlyphView warnIcon = new AppleHigUi.VectorGlyphView(
                act, PATH_WARNING, p.dark ? 0xFFFFD60A : 0xFFD97706);
        LinearLayout.LayoutParams wilp = new LinearLayout.LayoutParams(p.px(20f), p.px(20f));
        wilp.rightMargin = p.px(10f);
        warnBox.addView(warnIcon, wilp);

        final TextView warnText = AppleHigUi.label(act, "", 13f, p.dark ? 0xFFFFE082 : 0xFF92400E, 0);
        warnBox.addView(warnText, new LinearLayout.LayoutParams(0, WRAP, 1f));
        warnBox.setVisibility(View.GONE);
        host.addView(warnBox, wblp);

        final Runnable refreshBanner = new Runnable() {
            @Override
            public void run() {
                if (!BramsSound.isEnabled(act)) {
                    warnBox.setVisibility(View.GONE);
                    return;
                }
                String msg = BramsSound.audioWarningMessage(act);
                if (msg != null) {
                    warnText.setText(msg);
                    warnBox.setVisibility(View.VISIBLE);
                } else {
                    warnBox.setVisibility(View.GONE);
                }
            }
        };
        activeRefresh = new WeakReference<Runnable>(refreshBanner);

        // 1. ÂM THANH BÀN PHÍM (Unified single source of truth — replaces stock Gboard sound & volume!)
        AppleHigUi.addSectionHeader(p, host, "Âm thanh bàn phím");
        LinearLayout audioCard = AppleHigUi.createInsetCard(p);

        final AppleHigUi.HigSwitchView[] masterSw = new AppleHigUi.HigSwitchView[1];
        masterSw[0] = AppleHigUi.addSwitchRow(
                p, audioCard, AppleHigUi.IOS_PINK, PATH_SPEAKER_HIGH,
                "Âm thanh bàn phím",
                null,
                BramsSound.isEnabled(act),
                new AppleHigUi.ToggleListener() {
                    @Override
                    public void onToggle(boolean checked) {
                        sp.edit().putBoolean(BramsSound.PREF_SOUND_ON, checked).apply();
                        GBramsEnginePrefs.putBool(act, GBramsEnginePrefs.KEY_GBOARD_SOUND, checked);
                        if (checked) {
                            BramsSound.playFx(act, BramsSound.FX_SWITCH);
                        }
                        refreshBanner.run();
                    }
                });

        AppleHigUi.addSliderRow(
                p, audioCard, AppleHigUi.IOS_ORANGE, PATH_SPEAKER_SIMPLE_HIGH,
                "Âm lượng phím", "%", 0, 100, BramsSound.currentVolumePct(act), null,
                new AppleHigUi.SliderListener() {
                    @Override
                    public void onProgress(int value, boolean fromUser) {
                        if (fromUser) BramsSound.previewVolumePct(value);
                    }
                    @Override
                    public void onStop(int value) {
                        sp.edit().putInt(BramsSound.PREF_VOLUME, value).apply();
                        if (am != null && am.getStreamVolume(AudioManager.STREAM_MUSIC) == 0 && value > 0) {
                            try {
                                int max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
                                am.setStreamVolume(AudioManager.STREAM_MUSIC, Math.max(1, max / 3), 0);
                            } catch (Throwable ignore) {}
                        }
                        BramsSound.playFx(act, BramsSound.FX_KEYCAP);
                        refreshBanner.run();
                    }
                });

        AppleHigUi.addSwitchRow(
                p, audioCard, AppleHigUi.IOS_RED, PATH_SPEAKER_SLASH,
                "Tắt tiếng khi để Im lặng / Rung",
                null,
                BramsSound.isMuteSilent(act),
                new AppleHigUi.ToggleListener() {
                    @Override
                    public void onToggle(boolean checked) {
                        sp.edit().putBoolean(BramsSound.PREF_MUTE_SILENT, checked).apply();
                        refreshBanner.run();
                    }
                });

        AppleHigUi.mountInsetCard(p, host, audioCard);

        // 2. BỘ SWITCH CƠ HỌC (14 LOẠI)
        AppleHigUi.addSectionHeader(p, host, "Bộ switch cơ học (14 loại)");
        LinearLayout swCard = AppleHigUi.createInsetCard(p);
        swCard.setPadding(p.px(10f), p.px(10f), p.px(10f), p.px(10f));
        populateSwitchGrid(act, p, sp, swCard, masterSw, refreshBanner);
        AppleHigUi.mountInsetCard(p, host, swCard);
        AppleHigUi.addSectionFooter(p, host, "Chạm vào từng switch để nghe thử 8 nhịp nhấn – nhả thực tế với độ trễ 0ms.");

        // 3. PHẢN HỒI XÚC GIÁC & ĐỘ NẢY VẬT LÝ (Unifies 3D Spring + Haptics + Key Pop-up + Hold Delay!)
        AppleHigUi.addSectionHeader(p, host, "Xúc giác & Vật lý phím");
        LinearLayout tactileCard = AppleHigUi.createInsetCard(p);

        final BramsLightsUi.SpringPreviewView springPreview = new BramsLightsUi.SpringPreviewView(act, p.dp);

        AppleHigUi.addSliderRow(
                p, tactileCard, AppleHigUi.IOS_BLUE, AppleHigUi.ICON_SPRING,
                "Độ nảy lò xo 3D", "%", 0, 100, BramsEffects.getKeySpring(act), null,
                new AppleHigUi.SliderListener() {
                    @Override
                    public void onProgress(int value, boolean fromUser) {
                        if (fromUser) BramsEffects.previewKeySpring(value);
                    }
                    @Override
                    public void onStop(int value) {
                        BramsEffects.setKeySpring(act, value);
                        springPreview.triggerBounce(act);
                    }
                });

        // Inline interactive 3D bounce tester row inside the same Inset Card!
        LinearLayout springRow = new LinearLayout(act);
        springRow.setOrientation(LinearLayout.HORIZONTAL);
        springRow.setGravity(Gravity.CENTER_VERTICAL);
        springRow.setPadding(p.px(57f), 0, p.px(14f), p.px(10f));

        TextView springHint = AppleHigUi.label(
                act, "Chạm hoặc nhấn giữ phím mẫu để cảm nhận tốc độ bật nảy 3D.", 12.5f, p.secondaryLabel, 0);
        springRow.addView(springHint, new LinearLayout.LayoutParams(0, WRAP, 1f));

        LinearLayout.LayoutParams splp = new LinearLayout.LayoutParams(p.px(68f), p.px(50f));
        splp.leftMargin = p.px(10f);
        springRow.addView(springPreview, splp);
        tactileCard.addView(springRow, new LinearLayout.LayoutParams(MATCH, WRAP));

        // System Haptics (Rung phản hồi) + Conditional Strength Slider
        final LinearLayout vibStrengthWrap = new LinearLayout(act);
        vibStrengthWrap.setOrientation(LinearLayout.VERTICAL);
        boolean vibInit = GBramsEnginePrefs.getBool(act, GBramsEnginePrefs.KEY_VIBRATE_ON, true);

        AppleHigUi.addSwitchRow(
                p, tactileCard, AppleHigUi.IOS_PURPLE, AppleHigUi.ICON_HAPTIC,
                "Rung phản hồi (Haptics)",
                null,
                vibInit,
                new AppleHigUi.ToggleListener() {
                    @Override
                    public void onToggle(boolean checked) {
                        GBramsEnginePrefs.putBool(act, GBramsEnginePrefs.KEY_VIBRATE_ON, checked);
                        vibStrengthWrap.setVisibility(checked ? View.VISIBLE : View.GONE);
                        if (checked) {
                            GBramsEnginePrefs.previewHapticTick(act, GBramsEnginePrefs.getVibrationDurationMs(act));
                        }
                    }
                });

        AppleHigUi.addSliderRow(
                p, vibStrengthWrap, AppleHigUi.IOS_INDIGO, AppleHigUi.ICON_GAUGE,
                "Cường độ rung", "%", 0, 100, GBramsEnginePrefs.getVibrationDurationMs(act), "Mặc định (25%)",
                new AppleHigUi.SliderListener() {
                    @Override
                    public void onProgress(int value, boolean fromUser) {}
                    @Override
                    public void onStop(int value) {
                        GBramsEnginePrefs.setVibrationDurationMs(act, value);
                        GBramsEnginePrefs.previewHapticTick(act, value);
                    }
                });
        vibStrengthWrap.setVisibility(vibInit ? View.VISIBLE : View.GONE);
        tactileCard.addView(vibStrengthWrap, new LinearLayout.LayoutParams(MATCH, WRAP));

        // Key Pop-up & Long-press Delay
        AppleHigUi.addSwitchRow(
                p, tactileCard, AppleHigUi.IOS_TEAL, AppleHigUi.ICON_KEYBOARD,
                "Phóng to ký tự khi nhấn",
                null,
                GBramsEnginePrefs.getBool(act, GBramsEnginePrefs.KEY_KEY_POPUP, false),
                new AppleHigUi.ToggleListener() {
                    @Override
                    public void onToggle(boolean checked) {
                        GBramsEnginePrefs.putBool(act, GBramsEnginePrefs.KEY_KEY_POPUP, checked);
                    }
                });

        AppleHigUi.addSliderRow(
                p, tactileCard, AppleHigUi.IOS_CYAN, AppleHigUi.ICON_CLOCK,
                "Độ trễ nhấn giữ phím", " ms", 100, 700, GBramsEnginePrefs.getLongPressDelayMs(act), null,
                new AppleHigUi.SliderListener() {
                    @Override
                    public void onProgress(int value, boolean fromUser) {}
                    @Override
                    public void onStop(int value) {
                        GBramsEnginePrefs.setLongPressDelayMs(act, value);
                    }
                });

        AppleHigUi.mountInsetCard(p, host, tactileCard);
        refreshBanner.run();
    }

    private static void populateSwitchGrid(
            final BramsSettingsActivity act,
            final AppleHigUi.HigPalette p,
            final SharedPreferences sp,
            LinearLayout container,
            final AppleHigUi.HigSwitchView[] masterSw,
            final Runnable refreshBanner) {
        final float dp = p.dp;
        final int count = BramsSound.PROFILES.length;
        final LinearLayout[] cardViews = new LinearLayout[count];
        final TextView[] nameViews = new TextView[count];
        final View[] dotViews = new View[count];
        final WaveformView[] waveViews = new WaveformView[count];

        final Runnable paintSelection = new Runnable() {
            @Override
            public void run() {
                int sel = BramsSound.profileIndex(BramsSound.currentProfile(act));
                int unselBg = (p.tertiary & 0x00FFFFFF) | 0x99000000;
                int selBg = (p.blue & 0x00FFFFFF) | (p.dark ? 0x2E000000 : 0x16000000);
                for (int i = 0; i < count; i++) {
                    boolean chosen = (i == sel);
                    GradientDrawable bg = new GradientDrawable();
                    bg.setCornerRadius(dp * 16f);
                    bg.setColor(chosen ? selBg : unselBg);
                    if (chosen) {
                        bg.setStroke(Math.max(1, p.px(1.6f)), p.blue);
                    }
                    RippleDrawable ripple = new RippleDrawable(
                            ColorStateList.valueOf((0x33FFFFFF & p.blue) | 0x20000000), bg, null);
                    cardViews[i].setBackground(ripple);
                    nameViews[i].setTextColor(chosen ? p.blue : p.label);
                    nameViews[i].setTypeface(AppleHigUi.cachedTypeface(chosen ? 1 : 0));
                    dotViews[i].setVisibility(chosen ? View.VISIBLE : View.GONE);
                }
            }
        };

        for (int row = 0; row < count; row += 2) {
            LinearLayout rowLayout = new LinearLayout(act);
            rowLayout.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(MATCH, WRAP);
            if (row > 0) rlp.topMargin = p.px(8f);

            for (int col = 0; col < 2; col++) {
                final int idx = row + col;
                if (idx >= count) {
                    rowLayout.addView(new View(act), new LinearLayout.LayoutParams(0, 1, 1f));
                    continue;
                }
                final String profId = BramsSound.PROFILES[idx];
                final String profName = BramsSound.PROFILE_LABELS_VI[idx];
                final int profColor = BramsSound.PROFILE_COLORS[idx];

                LinearLayout item = new LinearLayout(act);
                item.setOrientation(LinearLayout.VERTICAL);
                int p8 = p.px(8f);
                item.setPadding(p8, p8, p8, p8);
                item.setClickable(true);

                LinearLayout topRow = new LinearLayout(act);
                topRow.setOrientation(LinearLayout.HORIZONTAL);
                topRow.setGravity(Gravity.CENTER_VERTICAL);

                final SwitchStemView stem = new SwitchStemView(act, profColor, dp);
                LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(p.px(42f), p.px(42f));
                slp.rightMargin = p.px(8f);
                topRow.addView(stem, slp);

                final WaveformView wave = new WaveformView(act, profId, profColor, p.blue, p.secondaryLabel, dp);
                topRow.addView(wave, new LinearLayout.LayoutParams(0, p.px(34f), 1f));
                item.addView(topRow, new LinearLayout.LayoutParams(MATCH, WRAP));

                LinearLayout labelRow = new LinearLayout(act);
                labelRow.setOrientation(LinearLayout.HORIZONTAL);
                labelRow.setGravity(Gravity.CENTER_VERTICAL);
                labelRow.setPadding(p.px(2f), p.px(6f), p.px(2f), 0);

                View dot = new View(act);
                GradientDrawable dotBg = new GradientDrawable();
                dotBg.setShape(GradientDrawable.OVAL);
                dotBg.setColor(p.blue);
                dot.setBackground(dotBg);
                LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(p.px(6f), p.px(6f));
                dlp.rightMargin = p.px(6f);
                labelRow.addView(dot, dlp);

                TextView tvName = AppleHigUi.label(act, profName, 13f, p.label, 0);
                tvName.setSingleLine(true);
                labelRow.addView(tvName, new LinearLayout.LayoutParams(0, WRAP, 1f));
                item.addView(labelRow, new LinearLayout.LayoutParams(MATCH, WRAP));

                cardViews[idx] = item;
                nameViews[idx] = tvName;
                dotViews[idx] = dot;
                waveViews[idx] = wave;

                item.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        if (!BramsSound.isEnabled(act)) {
                            sp.edit().putBoolean(BramsSound.PREF_SOUND_ON, true).apply();
                            GBramsEnginePrefs.putBool(act, GBramsEnginePrefs.KEY_GBOARD_SOUND, true);
                            if (masterSw[0] != null) masterSw[0].setChecked(true, true);
                        }
                        BramsSound.selectProfileAndPreview(act, profId);
                        paintSelection.run();
                        for (int j = 0; j < count; j++) {
                            if (j != idx && waveViews[j] != null) waveViews[j].stopSweep();
                        }
                        stem.animateEightBeats();
                        wave.startSweep();
                        refreshBanner.run();
                    }
                });

                LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, WRAP, 1f);
                if (col == 0) clp.rightMargin = p.px(4f);
                else clp.leftMargin = p.px(4f);
                rowLayout.addView(item, clp);
            }
            container.addView(rowLayout, rlp);
        }
        paintSelection.run();
    }

    public static int blendColor(float ratio, int c1, int c2) {
        float inv = 1f - ratio;
        return Color.argb(
                Math.round(Color.alpha(c1) * inv + Color.alpha(c2) * ratio),
                Math.round(Color.red(c1) * inv + Color.red(c2) * ratio),
                Math.round(Color.green(c1) * inv + Color.green(c2) * ratio),
                Math.round(Color.blue(c1) * inv + Color.blue(c2) * ratio));
    }

    static final class SwitchStemView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int stemColor;
        private final int ledColor;
        private final float dp;
        private float press;
        private ValueAnimator anim;

        SwitchStemView(Context context, int stemColor, float dp) {
            super(context);
            this.stemColor = stemColor;
            this.dp = dp;
            this.ledColor = blendColor(0.55f, -15724528, -3620);
        }

        void animateEightBeats() {
            if (anim != null) anim.cancel();
            anim = ValueAnimator.ofFloat(0f, 8f);
            anim.setDuration(920L);
            anim.setInterpolator(new LinearInterpolator());
            anim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                @Override
                public void onAnimationUpdate(ValueAnimator va) {
                    float v = ((Float) va.getAnimatedValue()).floatValue();
                    float frac = v - (float) Math.floor(v);
                    press = (float) Math.sin(frac * Math.PI);
                    invalidate();
                }
            });
            anim.start();
        }

        @Override
        protected void onDetachedFromWindow() {
            if (anim != null) anim.cancel();
            press = 0f;
            super.onDetachedFromWindow();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float cx = getWidth() * 0.5f, cy = getHeight() * 0.5f;
            float size = Math.min(getWidth(), getHeight()) * 0.92f;
            float rOuter = size * 0.14f, half = size * 0.5f;
            paint.setColor(-15395563);
            canvas.drawRoundRect(cx - half, cy - half, cx + half, cy + half, rOuter, rOuter, paint);
            paint.setColor(-13882324);
            float halfIn = (0.84f * size) * 0.5f;
            canvas.drawRoundRect(cx - halfIn, cy - halfIn, cx + halfIn, cy + halfIn, rOuter, rOuter, paint);
            paint.setColor(Color.argb(34, 255, 255, 255));
            float lip = size * 0.05f;
            canvas.drawRoundRect(cx - halfIn, cy - halfIn, cx + halfIn, cy - halfIn + lip, rOuter, rOuter, paint);
            float ledHalfW = 0.13f * size;
            paint.setColor(ledColor);
            canvas.drawRoundRect(cx - ledHalfW, cy - halfIn + 0.07f * size, cx + ledHalfW, cy - halfIn + 0.17f * size, dp, dp, paint);
            float travel = press * size * 0.05f;
            float shroud = 0.19f * size;
            paint.setColor(blendColor(0.28f, stemColor, Color.BLACK));
            canvas.drawRoundRect(cx - shroud, cy - shroud + travel, cx + shroud, cy + shroud + travel, lip, lip, paint);
            float arm = 0.17f * size, barHalf = Math.max(1.4f * dp, 0.055f * size);
            paint.setColor(blendColor(0.18f * press, stemColor, Color.BLACK));
            canvas.drawRect(cx - arm, cy - barHalf + travel, cx + arm, cy + barHalf + travel, paint);
            canvas.drawRect(cx - barHalf, cy - arm + travel, cx + barHalf, cy + arm + travel, paint);
        }
    }

    static final class WaveformView extends View {
        private static final float[] PEAKS = {0.75f, 0.7f, 0.8f, 1.0f, 0.72f, 0.78f, 0.85f, 1.0f};
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float[] bars = new float[32];
        private final int activeColor;
        private final int idleColor;
        private final float dp;
        private boolean playing;
        private float progress = 1f;
        private ValueAnimator anim;

        WaveformView(Context context, String profileId, int switchColor, int accent, int subColor, float dp) {
            super(context);
            this.dp = dp;
            double lum = (0.299 * Color.red(switchColor) + 0.587 * Color.green(switchColor) + 0.114 * Color.blue(switchColor)) / 255.0;
            this.activeColor = lum < 0.12 ? accent : (switchColor | 0xFF000000);
            this.idleColor = Color.argb(90, Color.red(subColor), Color.green(subColor), Color.blue(subColor));
            Random rng = new Random((long) profileId.hashCode());
            float decay = ((profileId.hashCode() & 7) * 0.18f) + 0.9f;
            float step = 32f / 8f;
            for (int i = 0; i < 32; i++) {
                float v = 0.06f;
                for (int p = 0; p < 8; p++) {
                    float dt = i - (p * step);
                    if (dt >= 0f) v = Math.max(v, PEAKS[p] * (float) Math.exp(-dt / decay));
                }
                bars[i] = Math.max(0.06f, Math.min(1f, v * (0.75f + rng.nextFloat() * 0.25f)));
            }
        }

        void startSweep() {
            if (anim != null) anim.cancel();
            playing = true;
            progress = 0f;
            anim = ValueAnimator.ofFloat(0f, 1f);
            anim.setDuration(1180L);
            anim.setInterpolator(new LinearInterpolator());
            anim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                @Override
                public void onAnimationUpdate(ValueAnimator va) {
                    progress = ((Float) va.getAnimatedValue()).floatValue();
                    if (progress >= 0.999f) playing = false;
                    invalidate();
                }
            });
            anim.start();
        }

        void stopSweep() {
            if (anim != null) anim.cancel();
            if (playing) { playing = false; invalidate(); }
        }

        @Override protected void onDetachedFromWindow() { stopSweep(); super.onDetachedFromWindow(); }

        @Override
        protected void onDraw(Canvas canvas) {
            float w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;
            float slot = w / 32f, cy = h * 0.5f, minBarH = 2f * dp, barW = 0.6f * slot, r = 0.3f * slot;
            paint.setStyle(Paint.Style.FILL);
            for (int i = 0; i < 32; i++) {
                float bh = Math.max(minBarH, h * bars[i] * 0.92f);
                paint.setColor((playing && (i / 32f) <= progress) ? activeColor : idleColor);
                float left = (0.2f * slot) + (i * slot);
                canvas.drawRoundRect(left, cy - bh * 0.5f, left + barW, cy + bh * 0.5f, r, r, paint);
            }
            if (playing) {
                float x = w * progress;
                paint.setColor(activeColor);
                paint.setStrokeWidth(1.5f * dp);
                canvas.drawLine(x, 0f, x, h, paint);
            }
        }
    }

    public static Path parseSvgPath(String d) {
        Path p = new Path();
        if (d == null || d.isEmpty()) return p;
        int n = d.length(), i = 0;
        char cmd = 0;
        float cx = 0f, cy = 0f, sx = 0f, sy = 0f;
        float[] args = new float[8];

        while (i < n) {
            while (i < n && (d.charAt(i) <= ' ' || d.charAt(i) == ',')) i++;
            if (i >= n) break;
            char c = d.charAt(i);
            if ((c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z')) {
                cmd = c; i++;
                if (cmd == 'Z' || cmd == 'z') { p.close(); cx = sx; cy = sy; continue; }
            }
            int needed;
            switch (cmd) {
                case 'M': case 'm': case 'L': case 'l': needed = 2; break;
                case 'H': case 'h': case 'V': case 'v': needed = 1; break;
                case 'Q': case 'q': needed = 4; break;
                case 'C': case 'c': needed = 6; break;
                case 'A': case 'a': needed = 7; break;
                default: needed = 0; break;
            }
            if (needed == 0) break;
            for (int k = 0; k < needed; k++) {
                while (i < n && (d.charAt(i) <= ' ' || d.charAt(i) == ',')) i++;
                if ((cmd == 'A' || cmd == 'a') && (k == 3 || k == 4)) {
                    args[k] = (d.charAt(i) == '1') ? 1f : 0f;
                    i++;
                    continue;
                }
                int start = i;
                if (i < n && (d.charAt(i) == '+' || d.charAt(i) == '-')) i++;
                boolean hasDot = false;
                while (i < n) {
                    char ch = d.charAt(i);
                    if (ch >= '0' && ch <= '9') i++;
                    else if (ch == '.' && !hasDot) { hasDot = true; i++; }
                    else if ((ch == 'e' || ch == 'E') && i + 1 < n) {
                        i++;
                        if (d.charAt(i) == '+' || d.charAt(i) == '-') i++;
                    } else break;
                }
                args[k] = Float.parseFloat(d.substring(start, i));
            }
            switch (cmd) {
                case 'M': cx = args[0]; cy = args[1]; sx = cx; sy = cy; p.moveTo(cx, cy); cmd = 'L'; break;
                case 'm': cx += args[0]; cy += args[1]; sx = cx; sy = cy; p.moveTo(cx, cy); cmd = 'l'; break;
                case 'L': cx = args[0]; cy = args[1]; p.lineTo(cx, cy); break;
                case 'l': cx += args[0]; cy += args[1]; p.lineTo(cx, cy); break;
                case 'H': cx = args[0]; p.lineTo(cx, cy); break;
                case 'h': cx += args[0]; p.lineTo(cx, cy); break;
                case 'V': cy = args[0]; p.lineTo(cx, cy); break;
                case 'v': cy += args[0]; p.lineTo(cx, cy); break;
                case 'Q': p.quadTo(args[0], args[1], args[2], args[3]); cx = args[2]; cy = args[3]; break;
                case 'q': p.quadTo(cx + args[0], cy + args[1], cx + args[2], cy + args[3]); cx += args[2]; cy += args[3]; break;
                case 'C': p.cubicTo(args[0], args[1], args[2], args[3], args[4], args[5]); cx = args[4]; cy = args[5]; break;
                case 'c': p.cubicTo(cx + args[0], cy + args[1], cx + args[2], cy + args[3], cx + args[4], cy + args[5]); cx += args[4]; cy += args[5]; break;
                case 'A':
                case 'a': {
                    float nx = (cmd == 'a') ? cx + args[5] : args[5];
                    float ny = (cmd == 'a') ? cy + args[6] : args[6];
                    svgArcTo(p, cx, cy, args[0], args[1], args[2], args[3] != 0f, args[4] != 0f, nx, ny);
                    cx = nx; cy = ny;
                    break;
                }
            }
        }
        return p;
    }

    private static void svgArcTo(Path p, float x0, float y0, float rxIn, float ryIn, float phiDeg, boolean largeArc, boolean sweep, float x1, float y1) {
        double rx = Math.abs(rxIn), ry = Math.abs(ryIn);
        if (rx == 0 || ry == 0 || (x0 == x1 && y0 == y1)) { p.lineTo(x1, y1); return; }
        double phi = Math.toRadians(phiDeg % 360.0);
        double cosPhi = Math.cos(phi), sinPhi = Math.sin(phi);
        double dx2 = (x0 - x1) / 2.0, dy2 = (y0 - y1) / 2.0;
        double x1p = cosPhi * dx2 + sinPhi * dy2;
        double y1p = -sinPhi * dx2 + cosPhi * dy2;
        double rxSq = rx * rx, rySq = ry * ry, x1pSq = x1p * x1p, y1pSq = y1p * y1p;
        double radicant = (rxSq * rySq) - (rxSq * y1pSq) - (rySq * x1pSq);
        if (radicant < 0) {
            double ratio = Math.sqrt(1.0 - radicant / (rxSq * rySq));
            rx *= ratio; ry *= ratio; rxSq = rx * rx; rySq = ry * ry; radicant = 0;
        } else {
            radicant = Math.sqrt(radicant / (rxSq * y1pSq + rySq * x1pSq)) * (largeArc == sweep ? -1.0 : 1.0);
        }
        double cxp = radicant * rx / ry * y1p;
        double cyp = radicant * -ry / rx * x1p;
        double cx = cosPhi * cxp - sinPhi * cyp + (x0 + x1) / 2.0;
        double cy = sinPhi * cxp + cosPhi * cyp + (y0 + y1) / 2.0;
        double ux = (x1p - cxp) / rx, uy = (y1p - cyp) / ry;
        double vx = (-x1p - cxp) / rx, vy = (-y1p - cyp) / ry;
        double theta1 = Math.atan2(uy, ux);
        double dTheta = Math.atan2(ux * vy - uy * vx, ux * vx + uy * vy);
        if (!sweep && dTheta > 0) dTheta -= 2.0 * Math.PI;
        else if (sweep && dTheta < 0) dTheta += 2.0 * Math.PI;
        int segs = (int) Math.ceil(Math.abs(dTheta / (Math.PI / 2.0)));
        double delta = dTheta / segs;
        double t = (8.0 / 3.0) * Math.sin(delta / 4.0) * Math.sin(delta / 4.0) / Math.sin(delta / 2.0);
        double curX = x0, curY = y0;
        for (int s = 0; s < segs; s++) {
            double th0 = theta1 + s * delta, th1 = th0 + delta;
            double cos0 = Math.cos(th0), sin0 = Math.sin(th0), cos1 = Math.cos(th1), sin1 = Math.sin(th1);
            double epx = cx + rx * cosPhi * cos1 - ry * sinPhi * sin1;
            double epy = cy + rx * sinPhi * cos1 + ry * cosPhi * sin1;
            double dx0 = -rx * cosPhi * sin0 - ry * sinPhi * cos0;
            double dy0 = -rx * sinPhi * sin0 + ry * cosPhi * cos0;
            double dx1 = -rx * cosPhi * sin1 - ry * sinPhi * cos1;
            double dy1 = -rx * sinPhi * sin1 + ry * cosPhi * cos1;
            p.cubicTo((float) (curX + t * dx0), (float) (curY + t * dy0), (float) (epx - t * dx1), (float) (epy - t * dy1), (float) epx, (float) epy);
            curX = epx; curY = epy;
        }
    }
}
