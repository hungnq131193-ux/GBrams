package com.bramsgboard.mod;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.ApplicationExitInfo;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.widget.Toast;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Keeps the last errors on the phone, so a crash can be reported with its cause. Never sent anywhere by itself. */
public final class GBramsCrashLog {
    private static final String FILE = "gbrams_errors.txt";
    static final int MAX_CHARS = 24000;
    private static final int TRACE_CHARS = 6000;
    private static volatile Context sCtx;

    private GBramsCrashLog() {}

    public static void install(Context ctx) {
        if (ctx == null || sCtx != null) return;
        sCtx = ctx;
        final Thread.UncaughtExceptionHandler next = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler() {
            @Override
            public void uncaughtException(Thread t, Throwable e) {
                note("CRASH " + t.getName(), e);
                if (next != null) next.uncaughtException(t, e);
            }
        });
    }

    /** Adds one error. Only the stack is kept, never what was typed. */
    public static synchronized void note(String where, Throwable e) {
        try {
            Context ctx = sCtx;
            if (ctx == null || e == null) return;
            File f = new File(ctx.getFilesDir(), FILE);
            String all = append(f.exists() ? text(new FileInputStream(f), MAX_CHARS) : "",
                    stamp(System.currentTimeMillis()) + " v" + AppleHigUi.GBRAMS_VERSION + " " + where + "\n" + stackOf(e));
            FileOutputStream out = new FileOutputStream(f);
            try {
                out.write(all.getBytes("UTF-8"));
            } finally {
                out.close();
            }
        } catch (Throwable ignore) {}
    }

    /** Newest first, cut at the limit. */
    static String append(String old, String entry) {
        String all = entry + "\n" + old;
        return all.length() > MAX_CHARS ? all.substring(0, MAX_CHARS) : all;
    }

    /** Exception messages may quote the user's text, so only types and frames are written. */
    static String stackOf(Throwable e) {
        StringWriter w = new StringWriter();
        PrintWriter out = new PrintWriter(w);
        for (int depth = 0; e != null && depth < 5; depth++, e = e.getCause()) {
            out.println((depth == 0 ? "" : "Caused by: ") + e.getClass().getName());
            StackTraceElement[] st = e.getStackTrace();
            for (int i = 0; i < st.length && i < 30; i++) out.println("  at " + st[i]);
        }
        out.flush();
        return w.toString();
    }

    private static String stamp(long time) {
        return new SimpleDateFormat("dd/MM HH:mm:ss", Locale.US).format(new Date(time));
    }

    private static String text(InputStream in, int max) throws java.io.IOException {
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while (out.size() < max && (n = in.read(buf)) > 0) out.write(buf, 0, n);
            return out.toString("UTF-8");
        } finally {
            in.close();
        }
    }

    /** Our own notes plus what Android remembers of earlier deaths of this app, native ones included. */
    static String report(Context ctx) {
        StringBuilder sb = new StringBuilder("GBrams ");
        try {
            sb.append(ctx.getPackageManager().getPackageInfo(ctx.getPackageName(), 0).versionName);
        } catch (Throwable ignore) {}
        sb.append(" | ").append(Build.MANUFACTURER).append(' ').append(Build.MODEL)
                .append(" | Android ").append(Build.VERSION.RELEASE).append("\n\n");
        int found = 0;
        try {
            File f = new File(ctx.getFilesDir(), FILE);
            if (f.exists()) {
                sb.append(text(new FileInputStream(f), MAX_CHARS)).append('\n');
                found++;
            }
        } catch (Throwable ignore) {}
        if (Build.VERSION.SDK_INT >= 30) {
            try {
                ActivityManager am = (ActivityManager) ctx.getSystemService(Context.ACTIVITY_SERVICE);
                for (ApplicationExitInfo i : am.getHistoricalProcessExitReasons(null, 0, 16)) {
                    int r = i.getReason();
                    if (r != ApplicationExitInfo.REASON_CRASH && r != ApplicationExitInfo.REASON_CRASH_NATIVE
                            && r != ApplicationExitInfo.REASON_ANR) continue;
                    found++;
                    sb.append(stamp(i.getTimestamp())).append(" Android: ")
                            .append(r == ApplicationExitInfo.REASON_CRASH ? "crash"
                                    : r == ApplicationExitInfo.REASON_ANR ? "ANR" : "native crash")
                            .append(' ').append(i.getProcessName()).append('\n');
                    InputStream trace = r == ApplicationExitInfo.REASON_CRASH ? null : i.getTraceInputStream();
                    if (trace != null) sb.append(readable(text(trace, TRACE_CHARS))).append('\n');
                }
            } catch (Throwable ignore) {}
        }
        return found == 0 ? null : sb.toString();
    }

    /** Native traces are binary; keep the runs of plain characters. */
    static String readable(String s) {
        return s.replaceAll("[^\\x20-\\x7E\\n]+", " ").replaceAll("(?: \\S{1,3}(?= ))+", " ").replaceAll(" {2,}", " ").trim();
    }

    public static void share(Activity act) {
        String report = report(act);
        if (report == null) {
            Toast.makeText(act, "Chưa ghi nhận lỗi nào.", Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            ((ClipboardManager) act.getSystemService(Context.CLIPBOARD_SERVICE))
                    .setPrimaryClip(ClipData.newPlainText("GBrams", report));
            act.startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain")
                    .putExtra(Intent.EXTRA_TEXT, report), "Gửi nhật ký lỗi"));
        } catch (Throwable t) {
            Toast.makeText(act, "Đã chép nhật ký lỗi, hãy dán để gửi.", Toast.LENGTH_LONG).show();
        }
    }
}
