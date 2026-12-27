package com.bramsgboard.mod;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.res.AssetFileDescriptor;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.SoundPool;
import android.os.Build;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Process;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.View;
import android.widget.TextView;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Ultra-low-latency Brams Keyboard typing sound engine (L1.J0, P1.D1)
 * for clean Gboard: 0ms finger-down/finger-up SoundPool via FastMixer.
 */
public final class BramsSound {
    public static final String PREF_SOUND_ON = "brams_sound_on";
    public static final String PREF_PROFILE = "brams_sound_profile";
    public static final String PREF_VOLUME = "brams_sound_vol";
    public static final String PREF_MUTE_SILENT = "brams_mute_silent";

    public static final int KIND_LETTER = 0;
    public static final int KIND_SPACE = 1;
    public static final int KIND_ENTER = 2;
    public static final int KIND_BACK = 3;
    public static final int KIND_MOD = 4;
    private static final String[] KIND_NAMES = {"letter", "space", "enter", "back", "mod"};

    public static final int FX_SWITCH = 1;
    public static final int FX_KEYCAP = 2;
    private static final String[] FX_NAMES = {"clipboard", "switch", "keycap"};

    public static final String[] PROFILES = {
        "mech", "thock", "pebble", "snip", "cherry", "spring", "fast",
        "cushioned", "mac", "lowprofile", "aluminum", "magnetic", "medium", "silent"
    };

    public static final String[] PROFILE_LABELS_VI = {
        "Cơ học", "Trầm", "Sỏi", "Cắt gọn", "Cổ điển", "Đàn hồi", "Nhanh",
        "Có đệm", "Mac", "Cấu hình thấp", "Nhôm", "Từ tính", "Vừa", "Êm"
    };

    public static final int[] PROFILE_COLORS = {
        -13734938, -7644629, -868050, -1644826, -2608597, -12603830, -4670268,
        -881230, -1013212, -14699096, -8403728, -6596112, -1450816, -10589576
    };

    private static final int[] PREVIEW_SEQ = {
        KIND_LETTER, KIND_LETTER, KIND_LETTER, KIND_SPACE,
        KIND_LETTER, KIND_LETTER, KIND_BACK, KIND_ENTER
    };

    private static final class ProfileBank {
        final String profile;
        final int[][] down;
        final int[][] up;

        ProfileBank(String profile, int[][] down, int[][] up) {
            this.profile = profile;
            this.down = down;
            this.up = up;
        }
    }

    private static final Object INIT_LOCK = new Object();
    private static final Object THREAD_LOCK = new Object();
    private static volatile Set<String> sBundledWavFiles;
    private static volatile boolean sInitScheduled;
    private static final AtomicInteger RNG_STATE = new AtomicInteger((int) System.nanoTime() | 1);
    private static volatile boolean initialized;
    private static Context appCtx;
    private static AudioManager audioManager;
    private static BroadcastReceiver ringerReceiver;
    private static boolean ringerReceiverRegistered;
    private static volatile SoundPool pool;
    private static volatile HandlerThread audioThread;
    private static volatile Handler audioHandler;
    private static final Set<Integer> loadedIds = Collections.synchronizedSet(new HashSet<Integer>());
    private static volatile ProfileBank activeBank;
    private static final int[] lastDownVariant = {-1, -1, -1, -1, -1};
    private static final int[] lastUpVariant = {-1, -1, -1, -1, -1};
    private static final int[] fxSamples = new int[3];

    private static volatile boolean sEnabled = true;
    private static volatile float sVolume = 0.75f;
    private static volatile int sVolumePct = 75;
    private static volatile boolean sMuteSilent = true;
    private static volatile String sWantedProfile = "mech";
    private static volatile boolean sRingerNormal = true;

    private static final boolean[] ptrActive = new boolean[16];
    private static final int[] ptrKind = new int[16];
    private static final long[] ptrDownAt = new long[16];
    private static final float[] ptrPitch = new float[16];

    public static final long STANDBY_RELEASE_MS = 3_000L;
    private static volatile long lastTouchSoundAt;
    private static volatile long lastAnySoundAt;
    private static volatile long lastPressAt;
    private static volatile boolean sKeyboardActive = false;
    private static volatile int previewToken;
    private static volatile int sActiveEntranceStreamId = 0;
    private static SharedPreferences.OnSharedPreferenceChangeListener prefListener;
    private static final Runnable STANDBY_RELEASE_RUNNABLE = new Runnable() {
        @Override
        public void run() {
            if (shouldReleaseStandbyPool(SystemClock.uptimeMillis(), lastAnySoundAt, sKeyboardActive)) {
                releasePoolStandby();
            }
        }
    };

    public static boolean shouldReleaseStandbyPool(long nowUptimeMs, long lastPlayUptimeMs, boolean keyboardActive) {
        if (keyboardActive) return false;
        return (nowUptimeMs - lastPlayUptimeMs) >= STANDBY_RELEASE_MS;
    }

    public static void releasePoolStandby() {
        synchronized (INIT_LOCK) {
            SoundPool sp = pool;
            pool = null;
            activeBank = null;
            loadedIds.clear();
            initialized = false;
            if (sp != null) {
                try {
                    sp.release();
                } catch (Throwable ignore) {}
            }
        }
    }

    /** Full background suspension when neither the keyboard nor Settings UI is active. */
    public static void suspendForBackground() {
        if (sKeyboardActive) return;
        stopEntranceFx();
        onAllPointersCancel();
        synchronized (INIT_LOCK) {
            synchronized (THREAD_LOCK) {
                Handler h = audioHandler;
                HandlerThread ht = audioThread;
                audioHandler = null;
                audioThread = null;
                sInitScheduled = false;
                if (h != null) {
                    h.removeCallbacksAndMessages(null);
                }
                if (ht != null) {
                    try {
                        if (Build.VERSION.SDK_INT >= 18) {
                            ht.quitSafely();
                        } else {
                            ht.quit();
                        }
                    } catch (Throwable ignore) {}
                }
            }
            unregisterRingerReceiverLocked();
            SoundPool sp = pool;
            pool = null;
            activeBank = null;
            loadedIds.clear();
            initialized = false;
            if (sp != null) {
                try {
                    sp.release();
                } catch (Throwable ignore) {}
            }
        }
    }

    private static Handler ensureAudioHandler() {
        Handler h = audioHandler;
        if (h != null) return h;
        synchronized (THREAD_LOCK) {
            if (audioHandler == null) {
                HandlerThread ht = new HandlerThread("brams-sound", Process.THREAD_PRIORITY_AUDIO);
                ht.start();
                audioThread = ht;
                audioHandler = new Handler(ht.getLooper());
            }
            return audioHandler;
        }
    }

    public static void ensureInitAsync(Context context) {
        if (context == null) return;
        if (initialized && pool != null) {
            ProfileBank b = activeBank;
            if (b != null && sWantedProfile.equals(b.profile)) {
                return;
            }
        }
        if (sInitScheduled) return;
        final Context ac = context.getApplicationContext() != null ? context.getApplicationContext() : context;
        sInitScheduled = true;
        ensureAudioHandler().post(new Runnable() {
            @Override
            public void run() {
                try {
                    if (sEnabled) {
                        ensureInit(ac);
                    }
                } finally {
                    sInitScheduled = false;
                }
            }
        });
    }

    public static void onKeyboardActivate(final Context context) {
        sKeyboardActive = true;
        Handler h = audioHandler;
        if (h != null) {
            h.removeCallbacks(STANDBY_RELEASE_RUNNABLE);
        }
        if (context == null) return;
        syncPrefsFromStorage(context);
        if (!sEnabled) return;
        if (pool == null || activeBank == null || !sWantedProfile.equals(activeBank.profile)) {
            ensureInitAsync(context);
        }
    }

    public static void onKeyboardDeactivate() {
        sKeyboardActive = false;
        onAllPointersCancel();
        Handler h = audioHandler;
        if (h != null && pool != null) {
            h.removeCallbacks(STANDBY_RELEASE_RUNNABLE);
            h.postDelayed(STANDBY_RELEASE_RUNNABLE, STANDBY_RELEASE_MS + 500L);
        }
    }

    private BramsSound() {}

    private static int fastRandInt() {
        int x = RNG_STATE.get();
        x ^= (x << 13);
        x ^= (x >>> 17);
        x ^= (x << 5);
        if (x == 0) x = 0x5DEECE66;
        RNG_STATE.lazySet(x);
        return x & 0x7FFFFFFF;
    }

    private static float fastRandFloat() {
        return (fastRandInt() & 0xFFFF) / 65535.0f;
    }

    public static int profileIndex(String id) {
        if (id != null) {
            for (int i = 0; i < PROFILES.length; i++) {
                if (PROFILES[i].equals(id)) {
                    return i;
                }
            }
        }
        return 0;
    }

    public static String currentProfile(Context context) {
        if (!initialized && context != null) {
            syncPrefsFromStorage(context);
        }
        return PROFILES[profileIndex(sWantedProfile)];
    }

    public static int currentVolumePct(Context context) {
        if (!initialized && context != null) {
            syncPrefsFromStorage(context);
        }
        return sVolumePct;
    }

    public static void previewVolumePct(int pct) {
        int v = Math.max(0, Math.min(100, pct));
        sVolumePct = v;
        sVolume = v / 100.0f;
    }

    public static boolean isEnabled(Context context) {
        if (!initialized && context != null) {
            syncPrefsFromStorage(context);
        }
        return sEnabled;
    }

    public static boolean isMuteSilent(Context context) {
        if (!initialized && context != null) {
            syncPrefsFromStorage(context);
        }
        return sMuteSilent;
    }

    public static String summaryText(Context context) {
        if (!isEnabled(context)) {
            return "Tắt âm thanh";
        }
        int idx = profileIndex(currentProfile(context));
        return PROFILE_LABELS_VI[idx] + " · âm lượng " + currentVolumePct(context) + "%";
    }

    public static void reloadPrefsAfterRestore(Context context) {
        if (context == null) return;
        syncPrefsFromStorage(context);
        if (sEnabled) {
            ensureInitAsync(context);
        }
    }

    private static void syncPrefsFromStorage(Context context) {
        try {
            SharedPreferences sp = BramsPrefs.get(context);
            if (sp == null) {
                return;
            }
            sEnabled = sp.getBoolean(PREF_SOUND_ON, true);
            int v = Math.max(0, Math.min(100, sp.getInt(PREF_VOLUME, 75)));
            sVolumePct = v;
            sVolume = v / 100.0f;
            sMuteSilent = sp.getBoolean(PREF_MUTE_SILENT, true);
            String prof = sp.getString(PREF_PROFILE, "mech");
            sWantedProfile = PROFILES[profileIndex(prof)];
        } catch (Throwable ignore) {}
    }

    private static void updateRingerState() {
        AudioManager am = audioManager;
        if (am != null) {
            try {
                sRingerNormal = (am.getRingerMode() == AudioManager.RINGER_MODE_NORMAL);
            } catch (Throwable ignore) {}
        }
    }

    private static void ensureRingerReceiverLocked() {
        if (appCtx == null) return;
        try {
            if (audioManager == null) {
                audioManager = (AudioManager) appCtx.getSystemService(Context.AUDIO_SERVICE);
            }
            updateRingerState();
            if (!ringerReceiverRegistered) {
                if (ringerReceiver == null) {
                    ringerReceiver = new BroadcastReceiver() {
                        @Override
                        public void onReceive(Context ctx, Intent intent) {
                            updateRingerState();
                        }
                    };
                }
                IntentFilter filter = new IntentFilter(AudioManager.RINGER_MODE_CHANGED_ACTION);
                if (Build.VERSION.SDK_INT >= 33) {
                    appCtx.registerReceiver(ringerReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
                } else {
                    appCtx.registerReceiver(ringerReceiver, filter);
                }
                ringerReceiverRegistered = true;
            }
        } catch (Throwable ignore) {}
    }

    private static void unregisterRingerReceiverLocked() {
        if (!ringerReceiverRegistered || appCtx == null || ringerReceiver == null) return;
        ringerReceiverRegistered = false;
        try {
            appCtx.unregisterReceiver(ringerReceiver);
        } catch (Throwable ignore) {}
    }

    private static void reloadProfileAsync(final String want) {
        synchronized (INIT_LOCK) {
            ProfileBank nowBank = activeBank;
            if (nowBank == null || !want.equals(nowBank.profile)) {
                loadProfileLocked(want);
            }
        }
    }

    private static void initPrefListenerLocked() {
        try {
            SharedPreferences sp = BramsPrefs.get(appCtx);
            if (sp != null) {
                prefListener = new SharedPreferences.OnSharedPreferenceChangeListener() {
                    @Override
                    public void onSharedPreferenceChanged(SharedPreferences prefs, String key) {
                        if (GBramsSmartEngine.isTypingDataKey(key)) return;
                        if (key == null || key.startsWith("brams_")) {
                            syncPrefsFromStorage(appCtx);
                            if (!sEnabled) {
                                releasePoolStandby();
                                return;
                            }
                            final String want = sWantedProfile;
                            ProfileBank cur = activeBank;
                            if (audioHandler != null && pool != null && (cur == null || !want.equals(cur.profile))) {
                                audioHandler.post(new Runnable() {
                                    @Override
                                    public void run() {
                                        reloadProfileAsync(want);
                                    }
                                });
                            }
                        }
                    }
                };
                sp.registerOnSharedPreferenceChangeListener(prefListener);
            }
        } catch (Throwable ignore) {}
    }

    private static void doEnsureInitLocked(Context context) {
        if (appCtx == null) {
            Context ac = context.getApplicationContext();
            appCtx = ac != null ? ac : context;
        }
        syncPrefsFromStorage(appCtx);
        ensureRingerReceiverLocked();
        if (prefListener == null) {
            initPrefListenerLocked();
        }
        if (!sEnabled) {
            return;
        }
        ensureAudioHandler();
        if (pool == null) {
            AudioAttributes attrs = new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .setFlags(AudioAttributes.FLAG_LOW_LATENCY)
                    .build();
            SoundPool sp = new SoundPool.Builder()
                    .setMaxStreams(8)
                    .setAudioAttributes(attrs)
                    .build();
            sp.setOnLoadCompleteListener(new SoundPool.OnLoadCompleteListener() {
                @Override
                public void onLoadComplete(SoundPool soundPool, int sampleId, int status) {
                    if (status == 0) {
                        loadedIds.add(Integer.valueOf(sampleId));
                    }
                }
            });
            pool = sp;
            loadFxLocked();
        }
        ProfileBank cur = activeBank;
        String wanted = sWantedProfile;
        if (cur == null || !wanted.equals(cur.profile)) {
            loadProfileLocked(wanted);
        }
        initialized = true;
    }

    public static void ensureInit(Context context) {
        if (initialized && pool != null) {
            ProfileBank b = activeBank;
            if (b != null && sWantedProfile.equals(b.profile)) {
                return;
            }
        }
        if (context == null) {
            return;
        }
        synchronized (INIT_LOCK) {
            doEnsureInitLocked(context);
        }
    }

    private static int tryLoadAfd(SoundPool sp, String assetPath) {
        AssetFileDescriptor afd = null;
        try {
            afd = appCtx.getAssets().openFd(assetPath);
            return sp.load(afd, 1);
        } catch (Throwable ignore) {
            return 0;
        } finally {
            if (afd != null) {
                try { afd.close(); } catch (Throwable ignore) {}
            }
        }
    }

    private static int tryLoadCachedFile(SoundPool sp, String assetPath, String fileName) {
        InputStream in = null;
        try {
            in = appCtx.getAssets().open(assetPath);
            Context dpCtx = Build.VERSION.SDK_INT >= 24 ? appCtx.createDeviceProtectedStorageContext() : appCtx;
            File dir = new File(dpCtx.getCacheDir(), "brams_snd_cache");
            if (!dir.exists()) {
                dir.mkdirs();
            }
            File out = new File(dir, fileName);
            if (!out.exists() || out.length() == 0) {
                FileOutputStream fos = new FileOutputStream(out);
                byte[] buf = new byte[8192];
                int r;
                while ((r = in.read(buf)) > 0) {
                    fos.write(buf, 0, r);
                }
                fos.close();
            }
            return sp.load(out.getAbsolutePath(), 1);
        } catch (Throwable ignore) {
            return 0;
        } finally {
            if (in != null) {
                try { in.close(); } catch (Throwable ignore) {}
            }
        }
    }

    private static int loadAssetSampleLocked(String fileName) {
        SoundPool sp = pool;
        if (sp == null || appCtx == null) {
            return 0;
        }
        String assetPath = "brams_snd/" + fileName;
        int id = tryLoadAfd(sp, assetPath);
        if (id != 0) {
            return id;
        }
        return tryLoadCachedFile(sp, assetPath, fileName);
    }

    private static void loadFxLocked() {
        for (int i = 0; i < FX_NAMES.length; i++) {
            fxSamples[i] = loadAssetSampleLocked("snd_fx_" + FX_NAMES[i] + ".wav");
        }
    }

    private static Set<String> ensureBundledWavIndexLocked() {
        Set<String> cached = sBundledWavFiles;
        if (cached != null) return cached;
        if (appCtx == null) return null;
        try {
            String[] names = appCtx.getAssets().list("brams_snd");
            if (names != null && names.length > 0) {
                HashSet<String> set = new HashSet<String>(names.length * 2);
                Collections.addAll(set, names);
                sBundledWavFiles = set;
                return set;
            }
        } catch (Throwable ignore) {}
        return null;
    }

    private static int[] loadSeriesLocked(String profile, String kindName, String dir) {
        Set<String> wavSet = ensureBundledWavIndexLocked();
        ArrayList<Integer> list = new ArrayList<Integer>(4);
        for (int idx = 1; idx <= 8; idx++) {
            String fn = "snd_" + profile + "_" + kindName + "_" + dir + "_" + idx + ".wav";
            if (wavSet != null && !wavSet.contains(fn)) {
                break;
            }
            int id = loadAssetSampleLocked(fn);
            if (id == 0) {
                break;
            }
            list.add(Integer.valueOf(id));
        }
        int[] arr = new int[list.size()];
        for (int i = 0; i < list.size(); i++) {
            arr[i] = list.get(i).intValue();
        }
        return arr;
    }

    private static void loadProfileLocked(String profile) {
        SoundPool sp = pool;
        if (sp == null) {
            return;
        }
        ProfileBank old = activeBank;
        int[][] nextDown = new int[5][];
        int[][] nextUp = new int[5][];
        for (int k = 0; k < 5; k++) {
            lastDownVariant[k] = -1;
            lastUpVariant[k] = -1;
            nextDown[k] = loadSeriesLocked(profile, KIND_NAMES[k], "down");
            nextUp[k] = loadSeriesLocked(profile, KIND_NAMES[k], "up");
        }
        activeBank = new ProfileBank(profile, nextDown, nextUp);
        if (old != null) {
            for (int k = 0; k < 5; k++) {
                if (old.down[k] != null) {
                    for (int id : old.down[k]) {
                        if (id != 0) {
                            sp.unload(id);
                            loadedIds.remove(Integer.valueOf(id));
                        }
                    }
                }
                if (old.up[k] != null) {
                    for (int id : old.up[k]) {
                        if (id != 0) {
                            sp.unload(id);
                            loadedIds.remove(Integer.valueOf(id));
                        }
                    }
                }
            }
        }
    }

    private static boolean allProfileLoaded() {
        ProfileBank b = activeBank;
        if (b == null) {
            return false;
        }
        for (int k = 0; k < 5; k++) {
            int[] d = b.down[k];
            if (d != null) {
                for (int id : d) {
                    if (id != 0 && !loadedIds.contains(Integer.valueOf(id))) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    public static void warmUp(Context context) {
        if (context == null) {
            return;
        }
        try {
            syncPrefsFromStorage(context);
            if (sEnabled) {
                ensureInitAsync(context);
            }
        } catch (Throwable ignore) {}
    }

    public static int classifyKey(View view, int keyCode) {
        if (keyCode == KeyEvent.KEYCODE_SPACE || keyCode == 62) {
            return KIND_SPACE;
        }
        if (keyCode == KeyEvent.KEYCODE_DEL || keyCode == KeyEvent.KEYCODE_FORWARD_DEL || keyCode == 67) {
            return KIND_BACK;
        }
        if (keyCode == KeyEvent.KEYCODE_ENTER || keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER || keyCode == 66 || keyCode == -10018) {
            return KIND_ENTER;
        }
        if (keyCode == KeyEvent.KEYCODE_SHIFT_LEFT || keyCode == KeyEvent.KEYCODE_SHIFT_RIGHT || keyCode == KeyEvent.KEYCODE_CAPS_LOCK) {
            return KIND_MOD;
        }
        if (view != null) {
            if (BramsPrefs.isCandidate(view) || BramsPrefs.inHeader(view)) {
                return KIND_MOD;
            }
            String k = BramsPrefs.classifyKeyKind(view);
            if ("space".equals(k)) return KIND_SPACE;
            if ("delete".equals(k)) return KIND_BACK;
            if ("enter".equals(k)) return KIND_ENTER;
            if ("shift".equals(k) || "layout".equals(k)) return KIND_MOD;
            TextView tv = BramsPrefs.findMainText(view);
            if (tv != null) {
                CharSequence cs = tv.getText();
                if (hasMoreThanOneTrimmedChar(cs)) {
                    return KIND_MOD;
                }
            }
        }
        return KIND_LETTER;
    }

    private static boolean hasMoreThanOneTrimmedChar(CharSequence cs) {
        if (cs == null) return false;
        int start = 0;
        int end = cs.length();
        while (start < end && cs.charAt(start) <= ' ') start++;
        while (end > start && cs.charAt(end - 1) <= ' ') end--;
        return (end - start) > 1;
    }

    private static int pickVariant(int[] bank, int[] lastArr, int kind) {
        if (bank == null || bank.length == 0) {
            return 0;
        }
        if (bank.length == 1) {
            return loadedIds.contains(Integer.valueOf(bank[0])) ? bank[0] : 0;
        }
        int last = lastArr[kind];
        int idx = fastRandInt() % (bank.length - 1);
        if (last >= 0 && idx >= last) {
            idx++;
        }
        for (int attempt = 0; attempt < bank.length; attempt++) {
            int candIdx = (idx + attempt) % bank.length;
            int id = bank[candIdx];
            if (id != 0 && loadedIds.contains(Integer.valueOf(id))) {
                lastArr[kind] = candIdx;
                return id;
            }
        }
        return 0;
    }

    private static int fireSample(int sampleId, float vol, float rate, int priority) {
        SoundPool sp = pool;
        if (sp == null || sampleId == 0) {
            return 0;
        }
        lastAnySoundAt = SystemClock.uptimeMillis();
        return sp.play(sampleId, vol, vol, priority, 0, rate);
    }

    public static float clampEntrancePitch(float rate) {
        if (Float.isNaN(rate) || rate < 0.5f) return 0.5f;
        if (rate > 2.0f) return 2.0f;
        return rate;
    }

    public static int playKeycapEntrance(Context context, float rate) {
        try {
            ensureInit(context);
            if (!sEnabled || sVolume <= 0.001f) {
                return 0;
            }
            if (sMuteSilent && !sRingerNormal) {
                return 0;
            }
            int id = fxSamples[FX_KEYCAP];
            if (id != 0 && loadedIds.contains(Integer.valueOf(id))) {
                int sid = fireSample(id, Math.min(1.0f, sVolume), clampEntrancePitch(rate), 1);
                sActiveEntranceStreamId = sid;
                return sid;
            }
        } catch (Throwable ignore) {}
        return 0;
    }

    public static void stopEntranceFx() {
        int sid = sActiveEntranceStreamId;
        sActiveEntranceStreamId = 0;
        if (sid != 0) {
            SoundPool sp = pool;
            if (sp != null) {
                try {
                    sp.stop(sid);
                } catch (Throwable ignore) {}
            }
        }
    }

    private static float playDownInternal(Context context, int kind, boolean ignoreMute) {
        if (!initialized || pool == null) {
            if (context != null) {
                syncPrefsFromStorage(context);
                if (sEnabled || ignoreMute) {
                    ensureInitAsync(context);
                }
            }
            if (!initialized || pool == null) {
                return 0f;
            }
        }
        if (!ignoreMute) {
            if (!sEnabled || sVolume <= 0.001f) {
                return 0f;
            }
            if (sMuteSilent && !sRingerNormal) {
                return 0f;
            }
        }
        ProfileBank bank = activeBank;
        if (bank == null) {
            return 0f;
        }
        int k = (kind >= 0 && kind < 5) ? kind : KIND_LETTER;
        int sample = pickVariant(bank.down[k], lastDownVariant, k);
        if (sample == 0 && k != KIND_LETTER) {
            sample = pickVariant(bank.down[KIND_LETTER], lastDownVariant, KIND_LETTER);
        }
        if (sample == 0) {
            return 0f;
        }
        long now = SystemClock.uptimeMillis();
        long dt = now - lastPressAt;
        lastPressAt = now;
        float speedShift = (dt < 75L) ? 0.014f : ((dt < 130L) ? 0.007f : 0.0f);
        float rate = 0.976f + (fastRandFloat() * 0.048f) + speedShift;
        float vJitter = 0.94f + (fastRandFloat() * 0.06f);
        float vol = Math.min(1.0f, Math.max(0.01f, (ignoreMute ? Math.max(sVolume, 0.65f) : sVolume) * vJitter));
        fireSample(sample, vol, rate, 2);
        return rate;
    }

    private static void playUpInternal(int kind, long heldMs, float downPitch, boolean ignoreMute) {
        if (!ignoreMute) {
            if (!sEnabled || sVolume <= 0.001f) {
                return;
            }
            if (sMuteSilent && !sRingerNormal) {
                return;
            }
        }
        ProfileBank bank = activeBank;
        if (bank == null) {
            return;
        }
        int k = (kind >= 0 && kind < 5) ? kind : KIND_LETTER;
        int sample = pickVariant(bank.up[k], lastUpVariant, k);
        if (sample == 0 && k != KIND_LETTER) {
            sample = pickVariant(bank.up[KIND_LETTER], lastUpVariant, KIND_LETTER);
        }
        if (sample == 0) {
            return;
        }
        float atten = (heldMs < 55L) ? 0.68f : ((heldMs < 130L) ? 0.78f : 0.85f);
        float baseVol = ignoreMute ? Math.max(sVolume, 0.65f) : sVolume;
        float vol = Math.min(1.0f, Math.max(0.01f, baseVol * atten * (0.95f + fastRandFloat() * 0.05f)));
        float baseRate = (downPitch > 0.5f) ? (downPitch * 1.012f) : (0.985f + fastRandFloat() * 0.035f);
        float rate = Math.min(1.08f, Math.max(0.92f, baseRate));
        fireSample(sample, vol, rate, 1);
    }

    /**
     * Called directly from InputView.dispatchTouchEvent on ACTION_DOWN / ACTION_POINTER_DOWN (0ms lag).
     */
    public static void onPointerDown(Context context, int pointerId, View keyView) {
        if (keyView == null) {
            return;
        }
        onPointerDownByKind(context, pointerId, classifyKey(keyView, 0));
    }

    public static void onPointerDownByKind(Context context, int pointerId, int kind) {
        try {
            int slot = (pointerId >= 0 && pointerId < 16) ? pointerId : 0;
            long now = SystemClock.uptimeMillis();
            lastTouchSoundAt = now;
            float pitch = playDownInternal(context, kind, false);
            ptrActive[slot] = (pitch > 0f);
            ptrKind[slot] = kind;
            ptrDownAt[slot] = now;
            ptrPitch[slot] = pitch;
        } catch (Throwable ignore) {}
    }

    /**
     * Called directly from InputView.dispatchTouchEvent on ACTION_UP / ACTION_POINTER_UP / ACTION_CANCEL.
     */
    public static void onPointerUp(int pointerId) {
        try {
            int slot = (pointerId >= 0 && pointerId < 16) ? pointerId : 0;
            if (!ptrActive[slot]) {
                return;
            }
            ptrActive[slot] = false;
            long now = SystemClock.uptimeMillis();
            long held = Math.max(10L, now - ptrDownAt[slot]);
            playUpInternal(ptrKind[slot], held, ptrPitch[slot], false);
        } catch (Throwable ignore) {}
    }

    public static void onAllPointersCancel() {
        for (int i = 0; i < 16; i++) {
            ptrActive[i] = false;
        }
    }

    /**
     * Hooked in pun.g(View, int) (PressEffectPlayerImpl.playSound):
     * - When Brams sound is enabled, returns true to suppress stock Gboard AudioManager click!
     * - Also acts as key-repeat fallback (e.g. holding Backspace) if >95ms since direct touch down.
     */
    public static boolean interceptStockKeySound(Context context, View view, int keyCode) {
        try {
            if (!initialized && context != null) {
                syncPrefsFromStorage(context);
                if (sEnabled) {
                    ensureInitAsync(context);
                }
            }
            if (!sEnabled) {
                return false;
            }
            long now = SystemClock.uptimeMillis();
            if (now - lastTouchSoundAt > 95L && initialized && pool != null) {
                int kind = classifyKey(view, keyCode);
                playDownInternal(context, kind, false);
            }
            return true;
        } catch (Throwable ignore) {
            return false;
        }
    }

    public static void playFx(Context context, int fxType) {
        try {
            ensureInit(context);
            if (!sEnabled || sVolume <= 0.001f) {
                return;
            }
            if (sMuteSilent && !sRingerNormal) {
                return;
            }
            if (fxType < 0 || fxType >= fxSamples.length) {
                return;
            }
            int id = fxSamples[fxType];
            if (id != 0 && loadedIds.contains(Integer.valueOf(id))) {
                fireSample(id, Math.min(1.0f, sVolume * 0.92f), 1.0f, 1);
            }
        } catch (Throwable ignore) {}
    }

    public static void selectProfileAndPreview(final Context context, final String profileId) {
        if (context == null) {
            return;
        }
        final String clean = PROFILES[profileIndex(profileId)];
        sWantedProfile = clean;
        try {
            SharedPreferences sp = BramsPrefs.get(context);
            if (sp != null) {
                sp.edit().putString(PREF_PROFILE, clean).apply();
            }
        } catch (Throwable ignore) {}
        ensureInit(context);
        final int token = ++previewToken;
        final Handler h = audioHandler;
        if (h == null) {
            return;
        }
        h.post(new Runnable() {
            @Override
            public void run() {
                reloadProfileAsync(clean);
                waitAndPlaySequence(context, token, 0);
            }
        });
    }

    private static void waitAndPlaySequence(final Context context, final int token, final int attempt) {
        if (token != previewToken) {
            return;
        }
        final Handler h = audioHandler;
        if (h == null) {
            return;
        }
        if (!allProfileLoaded() && attempt < 25) {
            h.postDelayed(new Runnable() {
                @Override
                public void run() {
                    waitAndPlaySequence(context, token, attempt + 1);
                }
            }, 12L);
            return;
        }
        long delay = 0L;
        for (int i = 0; i < PREVIEW_SEQ.length; i++) {
            final int kind = PREVIEW_SEQ[i];
            final long dDown = delay;
            final long hold = (kind == KIND_SPACE) ? 58L : 46L;
            h.postDelayed(new Runnable() {
                @Override
                public void run() {
                    if (token != previewToken) return;
                    final float pitch = playDownInternal(context, kind, true);
                    h.postDelayed(new Runnable() {
                        @Override
                        public void run() {
                            if (token != previewToken) return;
                            playUpInternal(kind, hold, pitch, true);
                        }
                    }, hold);
                }
            }, dDown);
            delay += (i == 3) ? 115L : 88L;
        }
    }

    public static String audioWarningMessage(Context context) {
        if (context == null) {
            return null;
        }
        try {
            AudioManager am = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
            if (am == null) {
                return null;
            }
            int ringer = am.getRingerMode();
            if (isMuteSilent(context) && ringer != AudioManager.RINGER_MODE_NORMAL) {
                return "Điện thoại đang ở chế độ Im lặng/Rung — hãy tắt mục \"Tắt tiếng ở chế độ im lặng\" bên dưới hoặc bật chuông để nghe tiếng phím.";
            }
            int mediaVol = am.getStreamVolume(AudioManager.STREAM_MUSIC);
            if (mediaVol == 0) {
                return "Âm lượng Phương tiện (Media) của máy đang bằng 0 — hãy tăng âm lượng Media để nghe tiếng phím.";
            }
        } catch (Throwable ignore) {}
        return null;
    }
}
