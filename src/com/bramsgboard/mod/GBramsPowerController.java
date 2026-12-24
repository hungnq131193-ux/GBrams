package com.bramsgboard.mod;

import android.app.Activity;
import android.app.AlarmManager;
import android.app.Application;
import android.app.PendingIntent;
import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import com.liquidglass.kb.LiquidBridge;
import java.lang.reflect.Method;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Strict on-demand power & background-execution controller for GBrams.
 *
 * Ensures GBrams runs ONLY when the keyboard window is visible on screen or its Settings UI
 * is in the foreground:
 *   - Blocks all periodic/telemetry/training/GC OS JobScheduler & WorkManager background wakeups.
 *   - Allows user-initiated dictionary/voice/content downloads ONLY while GBrams is active.
 *   - Immediately stops Liquid/Brams visual & sensor loops at 0ms on window hide, and suspends
 *     standby audio threads, receivers, and pending background jobs after a 3s grace window.
 *   - Never stops or unbinds Android's LatinIME InputMethodService, keeping 0ms keyboard summon intact.
 */
public final class GBramsPowerController {
    public static final long IDLE_SUSPEND_DELAY_MS = 3_000L;
    private static final int JOB_RESULT_SUCCESS = 1;

    private static final String[] BLOCKED_WORKER_TOKENS = {
        "DailyPingWorker",
        "PeriodicTaskWorker",
        "MaintenanceTaskWorker",
        "SuperpacksGcWorker",
        "ExpressionDataPrunePeriodicWorker",
        "DirectoryAutoCleanerTaskWorker",
        "EmojiKitchenDataCleanupWorker",
        "CleanupDynamicLanguagesPeriodicWorker",
        "MddMetadataCleanupWorker",
        "MDDTaskScheduler$Worker",
        "ImageFileCleanupWorker",
        "DiagnosticsWorker",
        "PeriodicWorker",
        "CleanupWorker",
        "AutoCleaner",
        "trainingcache"
    };

    private static volatile boolean sImeWindowVisible = false;
    private static final AtomicInteger sStartedActivities = new AtomicInteger(0);
    private static volatile long sLastInactiveUptimeMs = 0L;
    private static volatile boolean sLifecycleRegistered = false;
    private static volatile Context sAppContext;
    private static volatile Handler sMainHandler;

    private static final Runnable IDLE_SUSPEND_RUNNABLE = new Runnable() {
        @Override
        public void run() {
            if (shouldSuspendNow(
                    sImeWindowVisible,
                    sStartedActivities.get(),
                    SystemClock.uptimeMillis(),
                    sLastInactiveUptimeMs)) {
                performIdleSuspend();
            }
        }
    };

    private GBramsPowerController() {}

    private static Handler mainHandler() {
        Handler h = sMainHandler;
        if (h == null) {
            h = new Handler(Looper.getMainLooper());
            sMainHandler = h;
        }
        return h;
    }

    /** Pure check: true iff the IME keyboard window is visible OR any GBrams Activity is started. */
    public static boolean isKeyboardOrUiActive(boolean imeWindowVisible, int startedActivities) {
        return imeWindowVisible || startedActivities > 0;
    }

    public static boolean isActiveNow() {
        return isKeyboardOrUiActive(sImeWindowVisible, sStartedActivities.get());
    }

    /** Pure WorkManager gate: blocks telemetry/periodic/GC/training workers always; allows user downloads only while active. */
    public static boolean shouldAllowWorkManagerJob(String workerClassName, boolean active) {
        if (workerClassName == null || workerClassName.isEmpty()) {
            return false;
        }
        for (int i = 0; i < BLOCKED_WORKER_TOKENS.length; i++) {
            if (workerClassName.contains(BLOCKED_WORKER_TOKENS[i])) {
                return false;
            }
        }
        return active;
    }

    /** Pure Superpacks gate: blocks 4-hour periodic wakeups unconditionally; allows one-shot pack fetches only while active. */
    public static boolean shouldAllowSuperpacksJob(boolean isPeriodic, boolean active) {
        return !isPeriodic && active;
    }

    /** Pure Brella federated training gate: always false. */
    public static boolean shouldAllowTrainingJob() {
        return false;
    }

    /** Pure idle-suspend timer gate. */
    public static boolean shouldSuspendNow(
            boolean imeWindowVisible, int startedActivities, long nowUptimeMs, long lastInactiveSinceMs) {
        if (isKeyboardOrUiActive(imeWindowVisible, startedActivities)) {
            return false;
        }
        return (nowUptimeMs - lastInactiveSinceMs) >= IDLE_SUSPEND_DELAY_MS;
    }

    public static void onApplicationCreate(Application app) {
        if (app == null) return;
        sAppContext = app;
        GBramsCrashLog.install(app);
        try {
            GBramsToolsUi.syncVoiceRuntimeOnStartup(app);
        } catch (Throwable ignore) {}
        ensureLifecycleRegistered(app);
        // Clean any persisted periodic OS jobs / alarms left over from previous APK versions
        cancelAllBackgroundJobs(app);
        cancelForceStopAlarm(app);
    }

    private static void ensureLifecycleRegistered(Context ctx) {
        if (sLifecycleRegistered || ctx == null) return;
        Context ac = ctx.getApplicationContext();
        if (ac != null) {
            sAppContext = ac;
        }
        if (!(ac instanceof Application)) return;
        synchronized (GBramsPowerController.class) {
            if (sLifecycleRegistered) return;
            sLifecycleRegistered = true;
            ((Application) ac).registerActivityLifecycleCallbacks(new Application.ActivityLifecycleCallbacks() {
                @Override
                public void onActivityStarted(Activity activity) {
                    sStartedActivities.incrementAndGet();
                    mainHandler().removeCallbacks(IDLE_SUSPEND_RUNNABLE);
                }

                @Override
                public void onActivityStopped(Activity activity) {
                    int rem = sStartedActivities.decrementAndGet();
                    if (rem < 0) {
                        sStartedActivities.set(0);
                        rem = 0;
                    }
                    if (!isKeyboardOrUiActive(sImeWindowVisible, rem)) {
                        scheduleIdleSuspend();
                    }
                }

                @Override public void onActivityCreated(Activity activity, Bundle savedInstanceState) {}
                @Override public void onActivityResumed(Activity activity) {}
                @Override public void onActivityPaused(Activity activity) {}
                @Override public void onActivitySaveInstanceState(Activity activity, Bundle outState) {}
                @Override public void onActivityDestroyed(Activity activity) {}
            });
        }
    }

    public static void onImeContextCreated(Context ctx) {
        ensureLifecycleRegistered(ctx);
        if (!isActiveNow()) {
            cancelAllBackgroundJobs(ctx);
        }
    }

    public static void onImeWindowShown(Context ctx) {
        ensureLifecycleRegistered(ctx);
        sImeWindowVisible = true;
        mainHandler().removeCallbacks(IDLE_SUSPEND_RUNNABLE);
    }

    public static void onImeWindowHidden(Context ctx) {
        ensureLifecycleRegistered(ctx);
        sImeWindowVisible = false;
        LiquidBridge.onKeyboardWindowHidden(BramsThemes.getLiveInputView());
        if (!isActiveNow()) {
            scheduleIdleSuspend();
        }
    }

    private static void scheduleIdleSuspend() {
        sLastInactiveUptimeMs = SystemClock.uptimeMillis();
        Handler h = mainHandler();
        h.removeCallbacks(IDLE_SUSPEND_RUNNABLE);
        h.postDelayed(IDLE_SUSPEND_RUNNABLE, IDLE_SUSPEND_DELAY_MS);
    }

    private static void performIdleSuspend() {
        Context ctx = sAppContext;
        if (ctx != null) {
            cancelAllBackgroundJobs(ctx);
        }
        GBramsSmartEngine.flushPendingHistoryAsync();
        BramsSound.suspendForBackground();
        BramsThemes.suspendForBackground();
        LiquidBridge.onKeyboardWindowHidden(BramsThemes.getLiveInputView());
    }

    /** Cancels all pending OS JobScheduler wakeups in both default and WorkManager (API 34+) namespaces. */
    public static void cancelAllBackgroundJobs(Context ctx) {
        if (ctx == null) return;
        try {
            JobScheduler js = (JobScheduler) ctx.getSystemService(Context.JOB_SCHEDULER_SERVICE);
            if (js != null) {
                js.cancelAll();
                if (Build.VERSION.SDK_INT >= 34) {
                    try {
                        Method m = JobScheduler.class.getMethod("forNamespace", String.class);
                        Object nsJs = m.invoke(js, "androidx.work.systemjobscheduler");
                        if (nsJs instanceof JobScheduler) {
                            ((JobScheduler) nsJs).cancelAll();
                        }
                    } catch (Throwable ignore) {}
                }
            }
        } catch (Throwable ignore) {}
    }

    private static void cancelForceStopAlarm(Context ctx) {
        if (ctx == null) return;
        try {
            AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
            if (am == null) return;
            Intent intent = new Intent("ACTION_FORCE_STOP_RESCHEDULE");
            intent.setComponent(new ComponentName(
                    ctx, "androidx.work.impl.utils.ForceStopRunnable$BroadcastReceiver"));
            int flags = PendingIntent.FLAG_NO_CREATE
                    | (Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_IMMUTABLE : 0);
            PendingIntent pi = PendingIntent.getBroadcast(ctx, -1, intent, flags);
            if (pi != null) {
                am.cancel(pi);
                pi.cancel();
            }
        } catch (Throwable ignore) {}
    }

    /** Hooked in dac.i(dcm, int, JobInfo): returns true when blocked so caller returns immediately without scheduling. */
    public static boolean interceptWorkManagerJob(JobScheduler js, JobInfo job, String workerClassName) {
        if (js == null || job == null) return true;
        if (!shouldAllowWorkManagerJob(workerClassName, isActiveNow())) {
            try { js.cancel(job.getId()); } catch (Throwable ignore) {}
            return true;
        }
        return false;
    }

    /** Hooked in dac.i(dcm, int, JobInfo) for WorkManager SystemJobScheduler. */
    public static int scheduleWorkManagerJob(JobScheduler js, JobInfo job, String workerClassName) {
        if (js == null || job == null) return JOB_RESULT_SUCCESS;
        if (!shouldAllowWorkManagerJob(workerClassName, isActiveNow())) {
            try { js.cancel(job.getId()); } catch (Throwable ignore) {}
            return JOB_RESULT_SUCCESS;
        }
        return js.schedule(job);
    }

    /** Hooked in ukp.d(uem, int) for Superpacks 4-hour periodic JobScheduler wakeup. */
    public static int schedulePeriodicSuperpacksJob(JobScheduler js, JobInfo job) {
        if (js != null && job != null) {
            try { js.cancel(job.getId()); } catch (Throwable ignore) {}
        }
        return JOB_RESULT_SUCCESS;
    }

    /** Hooked in ukp.f(uek, int) for Superpacks one-shot download JobScheduler request. */
    public static int scheduleOneShotSuperpacksJob(JobScheduler js, JobInfo job) {
        if (js == null || job == null) return JOB_RESULT_SUCCESS;
        if (!shouldAllowSuperpacksJob(false, isActiveNow())) {
            try { js.cancel(job.getId()); } catch (Throwable ignore) {}
            return JOB_RESULT_SUCCESS;
        }
        return js.schedule(job);
    }

    /** Hooked in lyp.c(tzl, long) & lwo.a(Context, JobParameters) for Brella ML training jobs. */
    public static int scheduleBlockedTrainingJob(JobScheduler js, JobInfo job) {
        if (js != null && job != null) {
            try { js.cancel(job.getId()); } catch (Throwable ignore) {}
        }
        return JOB_RESULT_SUCCESS;
    }
}
