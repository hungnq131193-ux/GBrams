package com.bramsgboard.mod;

import android.app.Activity;
import android.app.ActivityOptions;
import android.app.Dialog;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.ClipData;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageInstaller;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.os.UserManager;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URI;
import java.net.URL;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.net.ssl.HttpsURLConnection;

/**
 * In-app OTA Update Checker & Installer for GBrams backed by GitHub Releases.
 * - Checks when BramsSettingsActivity opens, on manual tap, and at most once a day when the keyboard comes up.
 *   No job, alarm or service: a phone nobody types on never asks. A new version is told once, in the status bar.
 * - Strict URL, host, path, size & SHA-256 verification before launching Android's native PackageInstaller.
 */
public final class GBramsUpdater {
    public static final String OWNER = "hungnq131193-ux";
    public static final String REPO = "GBrams";
    public static final String LATEST_URL =
            "https://api.github.com/repos/" + OWNER + "/" + REPO + "/releases/latest";
    public static final String ACTION_INSTALL_STATUS = "com.bramsgboard.mod.ACTION_INSTALL_STATUS";
    public static final String FILE_PROVIDER_ROOT = "gbrams_updates";
    public static final long MAX_APK_BYTES = 250L * 1024L * 1024L;

    private static final int CONNECT_TIMEOUT_MS = 12000;
    private static final int READ_TIMEOUT_MS = 25000;
    private static final long AUTO_CHECK_COOLDOWN_MS = 3L * 60L * 1000L;

    private static volatile long sLastAutoCheckAt = 0L;
    private static volatile boolean sCheckInFlight = false;
    private static volatile String sDismissedVersionInSession = null;
    private static volatile ReleaseInfo sCachedLatest = null;
    private static volatile Activity sResumedActivity = null;
    private static volatile boolean sActivityPaused = false;
    private static volatile File sPendingInstallFile = null;
    private static volatile String sPendingFallbackUrl = null;
    private static volatile boolean sAwaitingUnknownSourcesGrant = false;
    private static volatile Dialog sActiveDialog = null;
    private static volatile boolean sCancelDownload = false;

    private GBramsUpdater() {}

    public static final class ReleaseInfo {
        public final String tag;
        public final String version;
        public final String apkName;
        public final String apkUrl;
        public final long apkSize;
        public final String sha256;
        public final String notes;
        public final String htmlUrl;

        public ReleaseInfo(
                String tag, String version, String apkName, String apkUrl,
                long apkSize, String sha256, String notes, String htmlUrl) {
            this.tag = tag;
            this.version = version;
            this.apkName = apkName;
            this.apkUrl = apkUrl;
            this.apkSize = apkSize;
            this.sha256 = sha256;
            this.notes = notes != null ? notes : "";
            this.htmlUrl = htmlUrl != null ? htmlUrl : "";
        }
    }

    /** Normalizes 'v1.0.2' or '1.0.2' -> '1.0.2', or returns null if invalid. */
    public static String normalizeVersion(String raw) {
        if (raw == null) return null;
        String s = raw.trim();
        if (s.startsWith("v") || s.startsWith("V")) {
            s = s.substring(1);
        }
        if (s.isEmpty()) return null;
        String[] parts = s.split("\\.", -1);
        if (parts.length < 2 || parts.length > 4) return null;
        StringBuilder norm = new StringBuilder();
        for (int i = 0; i < parts.length; i++) {
            String p = parts[i];
            if (p.isEmpty() || p.length() > 8) return null;
            for (int c = 0; c < p.length(); c++) {
                char ch = p.charAt(c);
                if (ch < '0' || ch > '9') return null;
            }
            int val;
            try {
                val = Integer.parseInt(p);
            } catch (NumberFormatException e) {
                return null;
            }
            if (i > 0) norm.append('.');
            norm.append(val);
        }
        return norm.toString();
    }

    public static int compareVersions(String a, String b) {
        String na = normalizeVersion(a);
        String nb = normalizeVersion(b);
        if (na == null && nb == null) return 0;
        if (na == null) return -1;
        if (nb == null) return 1;
        String[] pa = na.split("\\.");
        String[] pb = nb.split("\\.");
        int n = Math.max(pa.length, pb.length);
        for (int i = 0; i < n; i++) {
            int xa = i < pa.length ? Integer.parseInt(pa[i]) : 0;
            int xb = i < pb.length ? Integer.parseInt(pb[i]) : 0;
            if (xa != xb) return xa < xb ? -1 : 1;
        }
        return 0;
    }

    public static boolean isUpdateAvailable(String currentVersion, String remoteVersion) {
        return compareVersions(remoteVersion, currentVersion) > 0;
    }

    public static boolean shouldAutoPrompt(
            String currentVersion, ReleaseInfo rel, String dismissedVersionInSession) {
        if (rel == null || !isUpdateAvailable(currentVersion, rel.version)) {
            return false;
        }
        return dismissedVersionInSession == null || !dismissedVersionInSession.equals(rel.version);
    }

    /** Strict HTTPS GitHub release asset URL validator (prevents path traversal & untrusted hosts). */
    public static boolean validApkUrl(String url) {
        if (url == null || url.isEmpty()) return false;
        try {
            URI u = new URI(url);
            if (!"https".equalsIgnoreCase(u.getScheme())) return false;
            if (!"github.com".equalsIgnoreCase(u.getHost())) return false;
            if (u.getUserInfo() != null) return false;
            if (u.getPort() != -1 && u.getPort() != 443) return false;
            if (u.getRawQuery() != null || u.getRawFragment() != null) return false;
            String rawPath = u.getRawPath();
            if (rawPath == null || rawPath.indexOf('%') >= 0) return false;
            String[] rawSegs = rawPath.split("/");
            ArrayList<String> segs = new ArrayList<String>(6);
            for (int i = 0; i < rawSegs.length; i++) {
                if (rawSegs[i] != null && !rawSegs[i].isEmpty()) {
                    if ("..".equals(rawSegs[i]) || ".".equals(rawSegs[i])) return false;
                    segs.add(rawSegs[i]);
                }
            }
            if (segs.size() != 6) return false;
            if (!OWNER.equalsIgnoreCase(segs.get(0)) || !REPO.equalsIgnoreCase(segs.get(1))) return false;
            if (!"releases".equals(segs.get(2)) || !"download".equals(segs.get(3))) return false;
            String tag = segs.get(4);
            if (!(tag.startsWith("v") || tag.startsWith("V")) || normalizeVersion(tag) == null) return false;
            String fname = segs.get(5);
            return fname.startsWith("GBrams-") && fname.endsWith(".apk");
        } catch (Throwable t) {
            return false;
        }
    }

    private static boolean isValidSha256Hex(String s) {
        if (s == null || s.length() != 64) return false;
        for (int i = 0; i < 64; i++) {
            char c = s.charAt(i);
            boolean ok = (c >= '0' && c <= '9') || (c >= 'a' && c <= 'f') || (c >= 'A' && c <= 'F');
            if (!ok) return false;
        }
        return true;
    }

    @SuppressWarnings("unchecked")
    public static ReleaseInfo parseRelease(String json) {
        if (json == null || json.isEmpty()) return null;
        try {
            Object rootObj = new MiniJson(json).parseValue();
            if (!(rootObj instanceof Map)) return null;
            Map<String, Object> o = (Map<String, Object>) rootObj;
            if (Boolean.TRUE.equals(o.get("draft")) || Boolean.TRUE.equals(o.get("prerelease"))) {
                return null;
            }
            String tag = asString(o.get("tag_name"));
            if (tag == null || !(tag.startsWith("v") || tag.startsWith("V"))) return null;
            String version = normalizeVersion(tag);
            if (version == null) return null;

            String htmlUrl = asString(o.get("html_url"));
            String expectedPage = "https://github.com/" + OWNER + "/" + REPO + "/releases/tag/" + tag;
            if (htmlUrl == null || !htmlUrl.equalsIgnoreCase(expectedPage)) return null;

            Object assetsObj = o.get("assets");
            if (!(assetsObj instanceof List)) return null;
            List<Object> assets = (List<Object>) assetsObj;

            String preferred1 = "GBrams-" + version + "-vi.apk";
            String preferred2 = "GBrams-" + version + ".apk";
            Map<String, Object> chosen = null;
            for (int pass = 0; pass < 3 && chosen == null; pass++) {
                for (int i = 0; i < assets.size(); i++) {
                    Object item = assets.get(i);
                    if (!(item instanceof Map)) continue;
                    Map<String, Object> a = (Map<String, Object>) item;
                    String name = asString(a.get("name"));
                    if (name == null) continue;
                    if (pass == 0 && preferred1.equals(name)) {
                        chosen = a;
                        break;
                    } else if (pass == 1 && preferred2.equals(name)) {
                        chosen = a;
                        break;
                    } else if (pass == 2 && name.startsWith("GBrams-") && name.endsWith(".apk")) {
                        chosen = a;
                        break;
                    }
                }
            }
            if (chosen == null) return null;

            String apkName = asString(chosen.get("name"));
            String apkUrl = asString(chosen.get("browser_download_url"));
            if (!validApkUrl(apkUrl)) return null;
            String wantPath = "/" + OWNER + "/" + REPO + "/releases/download/" + tag + "/" + apkName;
            URI parsedUri = new URI(apkUrl);
            if (!wantPath.equals(parsedUri.getPath())) return null;

            long size = asLong(chosen.get("size"), -1L);
            if (size <= 0L || size > MAX_APK_BYTES) return null;

            String sha = null;
            String digest = asString(chosen.get("digest"));
            if (digest != null && !digest.isEmpty()) {
                if (!digest.startsWith("sha256:")) return null;
                String hex = digest.substring("sha256:".length());
                if (!isValidSha256Hex(hex)) return null;
                sha = hex.toLowerCase(Locale.US);
            }

            String notes = asString(o.get("body"));
            if (notes == null) notes = "";
            notes = notes.trim();
            if (notes.length() > 1400) {
                notes = notes.substring(0, 1400) + "…";
            }
            return new ReleaseInfo(tag, version, apkName, apkUrl, size, sha, notes, htmlUrl);
        } catch (Throwable t) {
            return null;
        }
    }

    private static String asString(Object v) {
        return (v instanceof String) ? (String) v : null;
    }

    private static long asLong(Object v, long def) {
        if (v instanceof Number) return ((Number) v).longValue();
        return def;
    }

    public static String currentVersion(Context ctx) {
        if (ctx != null) {
            try {
                PackageInfo pi = ctx.getPackageManager().getPackageInfo(ctx.getPackageName(), 0);
                if (pi != null && pi.versionName != null && !pi.versionName.isEmpty()) {
                    return pi.versionName;
                }
            } catch (Throwable ignore) {}
        }
        return AppleHigUi.GBRAMS_VERSION;
    }

    public static ReleaseInfo getCachedLatest() {
        return sCachedLatest;
    }

    /** Automatic non-blocking update check when user opens BramsSettingsActivity. */
    public static void checkOnAppOpen(final BramsSettingsActivity act) {
        if (act == null || act.isFinishing()) return;
        NotificationManager nm = (NotificationManager) act.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) nm.cancel(NOTICE_ID);
        long now = SystemClock.uptimeMillis();
        if (sCheckInFlight) return;
        if (sLastAutoCheckAt > 0L && (now - sLastAutoCheckAt) < AUTO_CHECK_COOLDOWN_MS) {
            ReleaseInfo cached = sCachedLatest;
            if (shouldAutoPrompt(currentVersion(act), cached, sDismissedVersionInSession)) {
                showUpdatePopup(act, cached);
            }
            return;
        }
        sLastAutoCheckAt = now;
        runCheckAsync(act, false, null);
    }

    static final long DAILY_CHECK_MS = 24L * 60L * 60L * 1000L;
    static final long RETRY_CHECK_MS = 30L * 60L * 1000L;
    public static final String EXTRA_SHOW_UPDATE = "gbrams_show_update";
    public static final int REQUEST_NOTIFICATIONS = 7102;
    private static final String POST_NOTIFICATIONS = "android.permission.POST_NOTIFICATIONS";
    private static final String STORE = "gbrams_update";
    private static final String KEY_CHECKED_AT = "checked_at";
    private static final String KEY_TOLD = "told_version";
    private static final String KEY_ASKED = "asked_notifications";
    private static final String CHANNEL = "gbrams_update";
    private static final int NOTICE_ID = 7146;
    /** Wall clock; 0 until the stored time has been read. */
    private static volatile long sNextDailyAt = 0L;

    /** How long until the next daily check; 0 = now. A clock set back counts as due. */
    static long untilCheck(long now, long checkedAt) {
        if (checkedAt <= 0L || now < checkedAt) return 0L;
        return Math.max(0L, checkedAt + DAILY_CHECK_MS - now);
    }

    static boolean shouldNotify(String current, String latest, String told, boolean allowed) {
        return allowed && latest != null && !latest.equals(told) && isUpdateAvailable(current, latest);
    }

    private static SharedPreferences store(Context ctx) {
        return ctx.getSharedPreferences(STORE, Context.MODE_PRIVATE);
    }

    private static void noteChecked(Context ctx) {
        long now = System.currentTimeMillis();
        sNextDailyAt = now + DAILY_CHECK_MS;
        store(ctx).edit().putLong(KEY_CHECKED_AT, now).apply();
    }

    /** Called each time the keyboard comes up; nearly always returns after one comparison. */
    public static void onKeyboardShown(Context context) {
        final long now = System.currentTimeMillis();
        long wait = sNextDailyAt - now;
        if ((wait > 0L && wait <= DAILY_CHECK_MS) || sCheckInFlight) return;
        UserManager um = (UserManager) context.getSystemService(Context.USER_SERVICE);
        if (um != null && !um.isUserUnlocked()) return;
        final Context app = context.getApplicationContext() != null ? context.getApplicationContext() : context;
        // Failing or not, the next try is no sooner than this.
        sNextDailyAt = now + RETRY_CHECK_MS;
        Thread t = new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    long left = untilCheck(now, store(app).getLong(KEY_CHECKED_AT, 0L));
                    if (left > 0L) {
                        sNextDailyAt = now + left;
                        return;
                    }
                    ReleaseInfo rel = parseRelease(fetchTextHttps(LATEST_URL));
                    noteChecked(app);
                    if (rel == null) return;
                    sCachedLatest = rel;
                    tellOnce(app, rel);
                } catch (Throwable ignore) {
                }
            }
        }, "gbrams-daily-update");
        t.setDaemon(true);
        t.setPriority(Thread.MIN_PRIORITY);
        t.start();
    }

    private static void tellOnce(Context ctx, ReleaseInfo rel) {
        NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        SharedPreferences sp = store(ctx);
        String current = currentVersion(ctx);
        if (nm == null || !shouldNotify(current, rel.version, sp.getString(KEY_TOLD, null), nm.areNotificationsEnabled())) {
            return;
        }
        NotificationChannel ch = new NotificationChannel(CHANNEL, "Bản cập nhật GBrams", NotificationManager.IMPORTANCE_DEFAULT);
        ch.setSound(null, null);
        nm.createNotificationChannel(ch);
        Intent open = new Intent(ctx, BramsSettingsActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                .putExtra(EXTRA_SHOW_UPDATE, true);
        PendingIntent tap = PendingIntent.getActivity(
                ctx, NOTICE_ID, open, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        nm.notify(NOTICE_ID, new Notification.Builder(ctx, CHANNEL)
                .setSmallIcon(android.R.drawable.stat_sys_download_done)
                .setContentTitle("Có GBrams " + rel.version)
                .setContentText("Đang dùng " + current + ". Chạm để xem và cập nhật.")
                .setContentIntent(tap)
                .setAutoCancel(true)
                .build());
        sp.edit().putString(KEY_TOLD, rel.version).apply();
    }

    /** The notice was tapped: show the update even if it was put off earlier. */
    public static void prepareFromIntent(Intent intent) {
        if (intent == null || !intent.getBooleanExtra(EXTRA_SHOW_UPDATE, false)) return;
        // Reopened from the recent apps list: the same old tap, not a new one.
        if ((intent.getFlags() & Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) != 0) return;
        intent.removeExtra(EXTRA_SHOW_UPDATE);
        sDismissedVersionInSession = null;
        sLastAutoCheckAt = 0L;
    }

    /** Android 13+ hides notices until allowed; asks a single time. */
    public static void askNotificationsOnce(Activity act) {
        if (Build.VERSION.SDK_INT < 33 || act.checkSelfPermission(POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) return;
        SharedPreferences sp = store(act);
        if (sp.getBoolean(KEY_ASKED, false)) return;
        sp.edit().putBoolean(KEY_ASKED, true).apply();
        act.requestPermissions(new String[]{POST_NOTIFICATIONS}, REQUEST_NOTIFICATIONS);
    }

    /** Manual update check triggered from Settings row. */
    public static void checkManual(final BramsSettingsActivity act, final TextView statusLabel) {
        if (act == null || act.isFinishing()) return;
        if (statusLabel != null) {
            statusLabel.setText("Đang kiểm tra…");
        }
        runCheckAsync(act, true, statusLabel);
    }

    private static void runCheckAsync(
            final BramsSettingsActivity act, final boolean manual, final TextView statusLabel) {
        if (sCheckInFlight && !manual) return;
        sCheckInFlight = true;
        final Handler ui = new Handler(Looper.getMainLooper());
        Thread t = new Thread(new Runnable() {
            @Override
            public void run() {
                ReleaseInfo parsed = null;
                String errMsg = null;
                try {
                    String json = fetchTextHttps(LATEST_URL);
                    parsed = parseRelease(json);
                    if (parsed != null) {
                        sCachedLatest = parsed;
                        noteChecked(act);
                    } else {
                        errMsg = "Chưa có bản phát hành mới trên GitHub.";
                    }
                } catch (Throwable ex) {
                    errMsg = "Không thể kết nối GitHub (" + ex.getClass().getSimpleName() + ").";
                } finally {
                    sCheckInFlight = false;
                }
                final ReleaseInfo rel = parsed;
                final String err = errMsg;
                ui.post(new Runnable() {
                    @Override
                    public void run() {
                        if (act.isFinishing() || act.isDestroyed()) return;
                        String cur = currentVersion(act);
                        if (statusLabel != null) {
                            if (rel != null && isUpdateAvailable(cur, rel.version)) {
                                statusLabel.setText("Có bản " + rel.version);
                            } else {
                                statusLabel.setText("v" + cur);
                            }
                        }
                        if (rel != null && isUpdateAvailable(cur, rel.version)) {
                            if (manual || shouldAutoPrompt(cur, rel, sDismissedVersionInSession)) {
                                showUpdatePopup(act, rel);
                            }
                        } else if (manual) {
                            if (rel != null) {
                                showInfoDialog(
                                        act,
                                        "Đã là bản mới nhất",
                                        "Bạn đang sử dụng GBrams " + cur + " — phiên bản mới nhất hiện tại.");
                            } else {
                                showInfoDialog(
                                        act,
                                        "Kiểm tra cập nhật",
                                        err != null ? err : "Bạn đang sử dụng GBrams " + cur + ".");
                            }
                        }
                    }
                });
            }
        }, "gbrams-update-check");
        t.setDaemon(true);
        t.start();
    }

    private static boolean isAllowedRedirectHost(String host) {
        if (host == null) return false;
        String h = host.toLowerCase(Locale.US);
        return "github.com".equals(h)
                || "api.github.com".equals(h)
                || h.endsWith(".githubusercontent.com")
                || "githubusercontent.com".equals(h);
    }

    private static HttpsURLConnection openFollowingHttps(String startUrl, String acceptHeader) throws IOException {
        String current = startUrl;
        for (int hop = 0; hop < 6; hop++) {
            URL u = new URL(current);
            if (!"https".equalsIgnoreCase(u.getProtocol()) || !isAllowedRedirectHost(u.getHost())) {
                throw new IOException("Blocked redirect host: " + u.getHost());
            }
            HttpsURLConnection c = (HttpsURLConnection) u.openConnection();
            c.setInstanceFollowRedirects(false);
            c.setConnectTimeout(CONNECT_TIMEOUT_MS);
            c.setReadTimeout(READ_TIMEOUT_MS);
            c.setRequestProperty("User-Agent", "GBrams-Updater");
            if (acceptHeader != null) {
                c.setRequestProperty("Accept", acceptHeader);
            }
            int code = c.getResponseCode();
            if (code == 301 || code == 302 || code == 303 || code == 307 || code == 308) {
                String loc = c.getHeaderField("Location");
                c.disconnect();
                if (loc == null || loc.isEmpty()) throw new IOException("Empty redirect");
                URL nextUrl = new URL(u, loc);
                current = nextUrl.toExternalForm();
                continue;
            }
            if (code != 200) {
                c.disconnect();
                throw new IOException("HTTP " + code);
            }
            return c;
        }
        throw new IOException("Too many redirects");
    }

    private static String fetchTextHttps(String url) throws IOException {
        HttpsURLConnection c = openFollowingHttps(url, "application/vnd.github+json");
        InputStream in = null;
        try {
            in = new BufferedInputStream(c.getInputStream());
            ByteArrayOutputStream bos = new ByteArrayOutputStream(8192);
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) >= 0) {
                bos.write(buf, 0, n);
                if (bos.size() > 2 * 1024 * 1024) throw new IOException("JSON response too large");
            }
            return bos.toString("UTF-8");
        } finally {
            if (in != null) try { in.close(); } catch (Throwable ignore) {}
            c.disconnect();
        }
    }

    private static File getUpdatesDir(Context ctx) {
        File dir = new File(ctx.getCacheDir(), "updates");
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }

    /** Builds strict FileProvider content:// URI for an OTA APK stored in cache/updates/. */
    public static String buildUpdateProviderUriString(String packageName, String apkFileName) {
        if (packageName == null || apkFileName == null) return null;
        String pkg = packageName.trim();
        if (pkg.isEmpty() || pkg.indexOf('/') >= 0 || pkg.indexOf('\\') >= 0) return null;
        if (!apkFileName.startsWith("GBrams-") || !apkFileName.endsWith(".apk")) return null;
        if (apkFileName.indexOf('/') >= 0
                || apkFileName.indexOf('\\') >= 0
                || apkFileName.indexOf('%') >= 0
                || apkFileName.contains("..")) {
            return null;
        }
        return "content://" + pkg + ".fileprovider/" + FILE_PROVIDER_ROOT + "/" + apkFileName;
    }

    /** Removes older cached GBrams-*.apk / .part files so cache/updates/ stays lean. */
    public static void pruneStaleApks(File updatesDir, String keepFileName) {
        if (updatesDir == null || !updatesDir.isDirectory()) return;
        File[] files = updatesDir.listFiles();
        if (files == null) return;
        for (int i = 0; i < files.length; i++) {
            File f = files[i];
            if (f == null || !f.isFile()) continue;
            String n = f.getName();
            if (keepFileName != null && keepFileName.equals(n)) continue;
            if (n.startsWith("GBrams-") && (n.endsWith(".apk") || n.endsWith(".part"))) {
                f.delete();
            }
        }
    }

    /** True when onResume should auto-launch a pending downloaded APK without causing an Unknown-Sources loop. */
    public static boolean shouldAutoResumeInstall(
            boolean hasPendingFile, boolean canInstallPackages, boolean awaitingPermissionGrant) {
        if (!hasPendingFile) return false;
        return canInstallPackages || !awaitingPermissionGrant;
    }

    /** True when installApk was triggered while the host Activity is unavailable or backgrounded (e.g. screen off). */
    public static boolean shouldDeferInstallUntilResume(
            boolean activityNull, boolean finishing, boolean destroyed, boolean backgrounded) {
        return activityNull || finishing || destroyed || backgrounded;
    }

    private static String computeSha256Hex(File f) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        InputStream in = new BufferedInputStream(new FileInputStream(f));
        try {
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) >= 0) {
                md.update(buf, 0, n);
            }
        } finally {
            try { in.close(); } catch (Throwable ignore) {}
        }
        return toHex(md.digest());
    }

    private static String toHex(byte[] digest) {
        StringBuilder sb = new StringBuilder(digest.length * 2);
        for (int i = 0; i < digest.length; i++) {
            sb.append(String.format(Locale.US, "%02x", Integer.valueOf(digest[i] & 0xFF)));
        }
        return sb.toString();
    }

    private interface DownloadCallback {
        void onProgress(long downloadedBytes, long totalBytes);
        void onSuccess(File verifiedApk);
        void onError(String message);
    }

    private static void downloadApkAsync(
            final Context appCtx, final ReleaseInfo rel, final DownloadCallback cb) {
        sCancelDownload = false;
        final Handler ui = new Handler(Looper.getMainLooper());
        Thread t = new Thread(new Runnable() {
            @Override
            public void run() {
                File dir = getUpdatesDir(appCtx);
                final File dest = new File(dir, "GBrams-" + rel.version + "-vi.apk");
                File part = new File(dir, dest.getName() + ".part");
                try {
                    if (dest.isFile() && dest.length() == rel.apkSize) {
                        if (rel.sha256 == null || rel.sha256.equalsIgnoreCase(computeSha256Hex(dest))) {
                            pruneStaleApks(dir, dest.getName());
                            ui.post(new Runnable() {
                                @Override
                                public void run() { cb.onSuccess(dest); }
                            });
                            return;
                        }
                    }
                    if (!validApkUrl(rel.apkUrl)) {
                        throw new IOException("URL tải APK không hợp lệ");
                    }
                    part.delete();
                    HttpsURLConnection c = openFollowingHttps(rel.apkUrl, "application/octet-stream");
                    InputStream in = null;
                    OutputStream out = null;
                    try {
                        in = new BufferedInputStream(c.getInputStream(), 65536);
                        out = new BufferedOutputStream(new FileOutputStream(part), 65536);
                        MessageDigest md = rel.sha256 != null ? MessageDigest.getInstance("SHA-256") : null;
                        byte[] buf = new byte[65536];
                        long total = 0L;
                        long lastUiAt = 0L;
                        int n;
                        while ((n = in.read(buf)) >= 0) {
                            if (sCancelDownload) {
                                throw new IOException("Đã hủy tải xuống");
                            }
                            out.write(buf, 0, n);
                            if (md != null) md.update(buf, 0, n);
                            total += n;
                            if (total > rel.apkSize) {
                                throw new IOException("Dung lượng tệp vượt mức dự kiến");
                            }
                            long now = SystemClock.uptimeMillis();
                            if (now - lastUiAt >= 90L || total == rel.apkSize) {
                                lastUiAt = now;
                                final long curBytes = total;
                                ui.post(new Runnable() {
                                    @Override
                                    public void run() { cb.onProgress(curBytes, rel.apkSize); }
                                });
                            }
                        }
                        out.flush();
                        out.close();
                        out = null;
                        if (total != rel.apkSize) {
                            throw new IOException("Tải chưa đủ dung lượng (" + total + "/" + rel.apkSize + ")");
                        }
                        if (md != null) {
                            String gotHex = toHex(md.digest());
                            if (!gotHex.equalsIgnoreCase(rel.sha256)) {
                                throw new IOException("Mã kiểm tra SHA-256 không khớp");
                            }
                        }
                        dest.delete();
                        if (!part.renameTo(dest)) {
                            throw new IOException("Không thể lưu tệp cập nhật");
                        }
                        pruneStaleApks(dir, dest.getName());
                        ui.post(new Runnable() {
                            @Override
                            public void run() { cb.onSuccess(dest); }
                        });
                    } finally {
                        if (out != null) try { out.close(); } catch (Throwable ignore) {}
                        if (in != null) try { in.close(); } catch (Throwable ignore) {}
                        c.disconnect();
                    }
                } catch (final Throwable ex) {
                    part.delete();
                    ui.post(new Runnable() {
                        @Override
                        public void run() {
                            if (!sCancelDownload) {
                                cb.onError(ex.getMessage() != null ? ex.getMessage() : "Lỗi tải bản cập nhật");
                            }
                        }
                    });
                }
            }
        }, "gbrams-apk-dl");
        t.setDaemon(true);
        t.start();
    }

    /** Resumes pending APK installation once Activity returns to foreground or Unknown Sources is granted. */
    public static void onActivityResume(Activity act) {
        if (act == null) return;
        sResumedActivity = act;
        sActivityPaused = false;
        File pending = sPendingInstallFile;
        boolean hasPending = pending != null && pending.isFile();
        if (!hasPending) {
            sPendingInstallFile = null;
            sAwaitingUnknownSourcesGrant = false;
            return;
        }
        boolean canInstall = Build.VERSION.SDK_INT < 26 || act.getPackageManager().canRequestPackageInstalls();
        if (shouldAutoResumeInstall(true, canInstall, sAwaitingUnknownSourcesGrant)) {
            sPendingInstallFile = null;
            sAwaitingUnknownSourcesGrant = false;
            installApk(act, pending, sPendingFallbackUrl);
        }
    }

    public static void onActivityPause(Activity act) {
        if (act != null && sResumedActivity == act) {
            sResumedActivity = null;
            sActivityPaused = true;
        }
    }

    /** Handles PackageInstaller commit callback delivered to BramsSettingsActivity. */
    public static boolean handleInstallStatusIntent(Activity act, Intent intent) {
        if (act == null || intent == null || !ACTION_INSTALL_STATUS.equals(intent.getAction())) {
            return false;
        }
        int status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, -999);
        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            Intent confirm = intent.getParcelableExtra(Intent.EXTRA_INTENT);
            if (confirm != null) {
                confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                try {
                    act.startActivity(confirm);
                } catch (Throwable t) {
                    openBrowserFallback(act, sPendingFallbackUrl);
                }
            }
            return true;
        }
        if (status > PackageInstaller.STATUS_SUCCESS) {
            String msg = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE);
            Toast.makeText(
                    act,
                    "Không thể cài tự động" + (msg != null ? " (" + msg + ")" : "") + " — đang mở trình duyệt.",
                    Toast.LENGTH_LONG).show();
            openBrowserFallback(act, sPendingFallbackUrl);
            return true;
        }
        return status == PackageInstaller.STATUS_SUCCESS;
    }

    private static void openBrowserFallback(Context ctx, String url) {
        if (ctx == null || url == null || url.isEmpty()) return;
        try {
            Intent it = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(it);
        } catch (Throwable ignore) {}
    }

    public static void installApk(final Activity act, final File apkFile, final String fallbackUrl) {
        if (apkFile == null || !apkFile.isFile()) return;
        if (act != null) {
            try {
                GBramsSmartEngine.flushLearnedHabitsNow(act);
            } catch (Throwable ignore) {}
        }
        sPendingFallbackUrl = fallbackUrl;
        boolean actNull = act == null;
        boolean finishing = !actNull && act.isFinishing();
        boolean destroyed = !actNull && Build.VERSION.SDK_INT >= 17 && act.isDestroyed();
        boolean backgrounded = !actNull && sActivityPaused && sResumedActivity != act;
        if (shouldDeferInstallUntilResume(actNull, finishing, destroyed, backgrounded)) {
            sPendingInstallFile = apkFile;
            sAwaitingUnknownSourcesGrant = false;
            return;
        }

        if (Build.VERSION.SDK_INT >= 26 && !act.getPackageManager().canRequestPackageInstalls()) {
            sPendingInstallFile = apkFile;
            sAwaitingUnknownSourcesGrant = true;
            Toast.makeText(
                    act,
                    "Hãy bật \"Cho phép từ nguồn này\" rồi bấm Quay lại để cài GBrams mới.",
                    Toast.LENGTH_LONG).show();
            try {
                Intent perm = new Intent(
                        Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:" + act.getPackageName()));
                act.startActivity(perm);
                return;
            } catch (Throwable ignore) {
                sAwaitingUnknownSourcesGrant = false;
            }
        }

        sPendingInstallFile = null;
        sAwaitingUnknownSourcesGrant = false;

        // Primary path: direct foreground system PackageInstaller via CrashResistantFileProvider
        // (0ms UI-thread I/O, zero PendingIntent/Android 14-16 BAL blocks, universal across OneUI/HyperOS/Pixel)
        String providerUriStr = buildUpdateProviderUriString(act.getPackageName(), apkFile.getName());
        if (providerUriStr != null) {
            try {
                Uri contentUri = Uri.parse(providerUriStr);
                Intent viewIntent = new Intent(Intent.ACTION_VIEW);
                viewIntent.setDataAndType(contentUri, "application/vnd.android.package-archive");
                viewIntent.setClipData(ClipData.newRawUri("", contentUri));
                viewIntent.putExtra(Intent.EXTRA_NOT_UNKNOWN_SOURCE, true);
                viewIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                        | Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_CLEAR_TOP);
                act.startActivity(viewIntent);
                return;
            } catch (Throwable ignoreAndTrySession) {}
        }

        commitSessionAsync(act, apkFile, fallbackUrl);
    }

    private static void commitSessionAsync(final Activity act, final File apkFile, final String fallbackUrl) {
        final Context appCtx = act.getApplicationContext();
        final Handler ui = new Handler(Looper.getMainLooper());
        Thread t = new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    GBramsSmartEngine.flushLearnedHabitsNow(appCtx);
                } catch (Throwable ignore) {}
                PackageInstaller installer = appCtx.getPackageManager().getPackageInstaller();
                PackageInstaller.SessionParams params =
                        new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
                params.setAppPackageName(appCtx.getPackageName());
                params.setSize(apkFile.length());

                PackageInstaller.Session session = null;
                try {
                    int sessionId = installer.createSession(params);
                    session = installer.openSession(sessionId);
                    InputStream in = new BufferedInputStream(new FileInputStream(apkFile), 65536);
                    OutputStream out = session.openWrite("gbrams_update.apk", 0, apkFile.length());
                    try {
                        byte[] buf = new byte[65536];
                        int n;
                        while ((n = in.read(buf)) >= 0) {
                            out.write(buf, 0, n);
                        }
                        session.fsync(out);
                    } finally {
                        try { out.close(); } catch (Throwable ignore) {}
                        try { in.close(); } catch (Throwable ignore) {}
                    }

                    Intent cbIntent = new Intent(appCtx, BramsSettingsActivity.class);
                    cbIntent.setAction(ACTION_INSTALL_STATUS);
                    cbIntent.setPackage(appCtx.getPackageName());
                    cbIntent.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
                    int flags = PendingIntent.FLAG_UPDATE_CURRENT;
                    if (Build.VERSION.SDK_INT >= 31) {
                        flags |= PendingIntent.FLAG_MUTABLE;
                    }
                    PendingIntent pi = null;
                    if (Build.VERSION.SDK_INT >= 34) {
                        try {
                            Bundle opts = ActivityOptions.makeBasic()
                                    .setPendingIntentCreatorBackgroundActivityStartMode(
                                            ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED)
                                    .toBundle();
                            pi = PendingIntent.getActivity(appCtx, 0x6762, cbIntent, flags, opts);
                        } catch (Throwable ignore) {}
                    }
                    if (pi == null) {
                        pi = PendingIntent.getActivity(appCtx, 0x6762, cbIntent, flags);
                    }
                    session.commit(pi.getIntentSender());
                    session.close();
                } catch (Throwable err) {
                    if (session != null) {
                        try { session.abandon(); } catch (Throwable ignore) {}
                    }
                    ui.post(new Runnable() {
                        @Override
                        public void run() {
                            openBrowserFallback(act, fallbackUrl);
                        }
                    });
                }
            }
        }, "gbrams-pkg-session");
        t.setDaemon(true);
        t.start();
    }

    private static String formatMb(long bytes) {
        return String.format(Locale.US, "%.1f MB", Double.valueOf(bytes / (1024.0 * 1024.0)));
    }

    /** Shows Apple HIG iOS-style Update Popup Dialog with live download progress & 1-tap install. */
    public static void showUpdatePopup(final BramsSettingsActivity act, final ReleaseInfo rel) {
        if (act == null || rel == null || act.isFinishing()) return;
        // Seen here, so the status bar need not repeat it.
        store(act).edit().putString(KEY_TOLD, rel.version).apply();
        try {
            if (sActiveDialog != null && sActiveDialog.isShowing()) {
                sActiveDialog.dismiss();
            }
        } catch (Throwable ignore) {}

        final AppleHigUi.HigPalette p = act.hig != null ? act.hig : AppleHigUi.HigPalette.fromContext(act);
        final Dialog dlg = new Dialog(act);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dlg.setCanceledOnTouchOutside(false);

        final DisplayMetrics dm = act.getResources().getDisplayMetrics();
        final float fontScale = act.getResources().getConfiguration() != null
                ? act.getResources().getConfiguration().fontScale
                : 1.0f;
        final int targetW = computePopupWidthPx(dm.widthPixels, p.dp, fontScale);
        final boolean stackBtns = shouldStackPopupButtons(targetW, p.dp, fontScale);

        LinearLayout card = new LinearLayout(act);
        card.setOrientation(LinearLayout.VERTICAL);
        int padH = p.px(stackBtns ? 16f : 20f);
        card.setPadding(padH, p.px(18f), padH, p.px(16f));
        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setCornerRadius(p.dp * 20f);
        cardBg.setColor(p.dark ? 0xFF1E1E22 : 0xFFFFFFFF);
        cardBg.setStroke(Math.max(1, Math.round(p.dp * 0.7f)), p.separator);
        card.setBackground(cardBg);

        // Top badge + Title
        LinearLayout topRow = new LinearLayout(act);
        topRow.setOrientation(LinearLayout.HORIZONTAL);
        topRow.setGravity(Gravity.CENTER_VERTICAL);

        FrameLayout badge = new FrameLayout(act);
        GradientDrawable badgeBg = new GradientDrawable();
        badgeBg.setCornerRadius(p.dp * 10f);
        badgeBg.setColor(AppleHigUi.IOS_BLUE);
        badge.setBackground(badgeBg);
        AppleHigUi.VectorGlyphView glyph = new AppleHigUi.VectorGlyphView(
                act, AppleHigUi.ICON_CLOUD_DOWNLOAD, 0xFFFFFFFF);
        FrameLayout.LayoutParams glp = new FrameLayout.LayoutParams(p.px(20f), p.px(20f), Gravity.CENTER);
        badge.addView(glyph, glp);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(p.px(36f), p.px(36f));
        blp.rightMargin = p.px(12f);
        topRow.addView(badge, blp);

        LinearLayout titleCol = new LinearLayout(act);
        titleCol.setOrientation(LinearLayout.VERTICAL);
        TextView title = popupLabel(act, "Có bản mới GBrams " + rel.version, 17.5f, fontScale, p.label, 2, false);
        title.setMaxLines(2);
        title.setEllipsize(TextUtils.TruncateAt.END);
        titleCol.addView(title);
        TextView meta = popupLabel(
                act,
                "Đang dùng: " + currentVersion(act) + " · " + formatMb(rel.apkSize),
                12.5f, fontScale, p.secondaryLabel, 0, false);
        meta.setMaxLines(2);
        meta.setEllipsize(TextUtils.TruncateAt.END);
        meta.setPadding(0, p.px(2f), 0, 0);
        titleCol.addView(meta);
        topRow.addView(titleCol, new LinearLayout.LayoutParams(0, AppleHigUi.WRAP, 1f));
        card.addView(topRow, new LinearLayout.LayoutParams(AppleHigUi.MATCH, AppleHigUi.WRAP));

        // Progress Track + Status Label (created before notesScroll so notesScroll's dynamic height cap knows its visibility)
        final LinearLayout progWrap = new LinearLayout(act);
        progWrap.setOrientation(LinearLayout.VERTICAL);
        progWrap.setVisibility(View.GONE);

        // Release notes box (strictly height-capped so action buttons NEVER get pushed off-screen on large fontScale!)
        String notesText = !rel.notes.isEmpty()
                ? rel.notes
                : "Bản cập nhật mới đã sẵn sàng để tải về và cài đặt trực tiếp.";
        final ScrollView notesScroll = new ScrollView(act) {
            @Override
            protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
                int curScreenH = getResources().getDisplayMetrics().heightPixels;
                int cap = computePopupNotesMaxHeightPx(
                        curScreenH, p.dp, fontScale, progWrap.getVisibility() == View.VISIBLE, stackBtns);
                int mode = MeasureSpec.getMode(heightMeasureSpec);
                int size = MeasureSpec.getSize(heightMeasureSpec);
                int capped = MeasureSpec.makeMeasureSpec(
                        mode == MeasureSpec.UNSPECIFIED ? cap : Math.min(size, cap),
                        MeasureSpec.AT_MOST);
                super.onMeasure(widthMeasureSpec, capped);
            }
        };
        notesScroll.setVerticalScrollBarEnabled(true);
        notesScroll.setScrollbarFadingEnabled(false);
        GradientDrawable notesBg = new GradientDrawable();
        notesBg.setCornerRadius(p.dp * 12f);
        notesBg.setColor(p.tertiary);
        notesScroll.setBackground(notesBg);
        TextView notesTv = popupLabel(act, notesText, 13.5f, fontScale, p.label, 0, true);
        notesTv.setLineSpacing(p.px(2.5f), 1.0f);
        notesTv.setPadding(p.px(12f), p.px(10f), p.px(12f), p.px(10f));
        notesScroll.addView(notesTv, new FrameLayout.LayoutParams(AppleHigUi.MATCH, AppleHigUi.WRAP));
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(AppleHigUi.MATCH, AppleHigUi.WRAP);
        nlp.topMargin = p.px(12f);
        card.addView(notesScroll, nlp);

        LinearLayout.LayoutParams pwLp = new LinearLayout.LayoutParams(AppleHigUi.MATCH, AppleHigUi.WRAP);
        pwLp.topMargin = p.px(12f);

        final FrameLayout barTrack = new FrameLayout(act);
        GradientDrawable trackBg = new GradientDrawable();
        trackBg.setCornerRadius(p.dp * 4f);
        trackBg.setColor(p.tertiary);
        barTrack.setBackground(trackBg);

        final View barFill = new View(act);
        GradientDrawable fillBg = new GradientDrawable();
        fillBg.setCornerRadius(p.dp * 4f);
        fillBg.setColor(p.fill);
        barFill.setBackground(fillBg);
        barTrack.addView(barFill, new FrameLayout.LayoutParams(0, p.px(6f)));
        progWrap.addView(barTrack, new LinearLayout.LayoutParams(AppleHigUi.MATCH, p.px(6f)));

        final TextView statusTv = popupLabel(act, "Đang chuẩn bị tải…", 12f, fontScale, p.secondaryLabel, 0, false);
        statusTv.setMaxLines(2);
        statusTv.setEllipsize(TextUtils.TruncateAt.END);
        statusTv.setPadding(0, p.px(6f), 0, 0);
        progWrap.addView(statusTv);
        card.addView(progWrap, pwLp);

        // Action Buttons Row (horizontal on normal screens, full-width vertical stack on large fontScale / narrow display zoom!)
        LinearLayout btnRow = new LinearLayout(act);
        btnRow.setOrientation(stackBtns ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams brLp = new LinearLayout.LayoutParams(AppleHigUi.MATCH, AppleHigUi.WRAP);
        brLp.topMargin = p.px(14f);

        final TextView laterBtn = popupLabel(act, "Để sau", 15f, fontScale, p.label, 1, false);
        laterBtn.setSingleLine(true);
        laterBtn.setEllipsize(TextUtils.TruncateAt.END);
        laterBtn.setGravity(Gravity.CENTER);
        laterBtn.setPadding(p.px(12f), p.px(11f), p.px(12f), p.px(11f));
        GradientDrawable laterBg = new GradientDrawable();
        laterBg.setCornerRadius(p.dp * 12f);
        laterBg.setColor(p.tertiary);
        laterBtn.setBackground(laterBg);

        final TextView updateBtn = popupLabel(act, "Cập nhật ngay", 15f, fontScale, 0xFFFFFFFF, 1, false);
        updateBtn.setSingleLine(true);
        updateBtn.setEllipsize(TextUtils.TruncateAt.END);
        updateBtn.setGravity(Gravity.CENTER);
        updateBtn.setPadding(p.px(12f), p.px(11f), p.px(12f), p.px(11f));
        final GradientDrawable updBg = new GradientDrawable();
        updBg.setCornerRadius(p.dp * 12f);
        updBg.setColor(p.fill);
        updateBtn.setBackground(updBg);

        final boolean[] downloading = {false};
        final File[] readyApk = {null};

        laterBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                sCancelDownload = true;
                sDismissedVersionInSession = rel.version;
                dlg.dismiss();
            }
        });

        updateBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (downloading[0]) return;
                if (readyApk[0] != null && readyApk[0].isFile()) {
                    progWrap.setVisibility(View.VISIBLE);
                    statusTv.setTextColor(p.secondaryLabel);
                    statusTv.setText("Đang mở trình cài đặt Android…");
                    installApk(act, readyApk[0], rel.apkUrl);
                    return;
                }
                downloading[0] = true;
                progWrap.setVisibility(View.VISIBLE);
                notesScroll.requestLayout();
                statusTv.setTextColor(p.secondaryLabel);
                statusTv.setText("Đang kết nối GitHub Releases…");
                updateBtn.setText("Đang tải…");
                updateBtn.setAlpha(0.65f);
                laterBtn.setText("Hủy");

                downloadApkAsync(act.getApplicationContext(), rel, new DownloadCallback() {
                    @Override
                    public void onProgress(long downloadedBytes, long totalBytes) {
                        int pct = totalBytes > 0 ? (int) ((downloadedBytes * 100L) / totalBytes) : 0;
                        int trackW = barTrack.getWidth();
                        if (trackW > 0) {
                            ViewGroup.LayoutParams lp = barFill.getLayoutParams();
                            lp.width = Math.max(p.px(6f), (int) ((trackW * (long) pct) / 100L));
                            barFill.setLayoutParams(lp);
                        }
                        statusTv.setText(
                                "Đang tải… " + pct + "% (" + formatMb(downloadedBytes) + " / " + formatMb(totalBytes) + ")");
                    }

                    @Override
                    public void onSuccess(File verifiedApk) {
                        downloading[0] = false;
                        readyApk[0] = verifiedApk;
                        ViewGroup.LayoutParams lp = barFill.getLayoutParams();
                        lp.width = barTrack.getWidth() > 0 ? barTrack.getWidth() : AppleHigUi.MATCH;
                        barFill.setLayoutParams(lp);
                        statusTv.setTextColor(p.secondaryLabel);
                        statusTv.setText("Đã tải xong — đang mở trình cài đặt Android…");
                        updateBtn.setAlpha(1.0f);
                        updateBtn.setText("Cài đặt ngay");
                        laterBtn.setText("Đóng");
                        installApk(act, verifiedApk, rel.apkUrl);
                    }

                    @Override
                    public void onError(String message) {
                        downloading[0] = false;
                        statusTv.setTextColor(AppleHigUi.IOS_RED);
                        statusTv.setText(message);
                        updateBtn.setAlpha(1.0f);
                        updateBtn.setText("Thử lại");
                        laterBtn.setText("Để sau");
                    }
                });
            }
        });

        if (stackBtns) {
            LinearLayout.LayoutParams bUpd = new LinearLayout.LayoutParams(AppleHigUi.MATCH, AppleHigUi.WRAP);
            bUpd.bottomMargin = p.px(8f);
            LinearLayout.LayoutParams bLater = new LinearLayout.LayoutParams(AppleHigUi.MATCH, AppleHigUi.WRAP);
            btnRow.addView(updateBtn, bUpd);
            btnRow.addView(laterBtn, bLater);
        } else {
            LinearLayout.LayoutParams b1 = new LinearLayout.LayoutParams(0, AppleHigUi.WRAP, 1f);
            b1.rightMargin = p.px(8f);
            LinearLayout.LayoutParams b2 = new LinearLayout.LayoutParams(0, AppleHigUi.WRAP, 1.25f);
            btnRow.addView(laterBtn, b1);
            btnRow.addView(updateBtn, b2);
        }
        card.addView(btnRow, brLp);

        dlg.setContentView(card);
        Window win = dlg.getWindow();
        if (win != null) {
            win.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            win.setLayout(targetW, WindowManager.LayoutParams.WRAP_CONTENT);
        }
        sActiveDialog = dlg;
        dlg.show();
    }

    public static int computePopupWidthPx(int screenWidthPx, float dp, float fontScale) {
        float safeDp = dp > 0f ? dp : 1f;
        float fs = fontScale > 0f ? fontScale : 1f;
        int marginPx = Math.round((fs >= 1.25f ? 24f : 36f) * safeDp);
        int capPx = Math.round((fs >= 1.25f ? 388f : 356f) * safeDp);
        return Math.max(Math.round(220f * safeDp), Math.min(screenWidthPx - marginPx, capPx));
    }

    public static boolean shouldStackPopupButtons(int dialogWidthPx, float dp, float fontScale) {
        float safeDp = dp > 0f ? dp : 1f;
        return fontScale >= 1.25f || dialogWidthPx < Math.round(310f * safeDp);
    }

    public static float clampPopupChromeScale(float fontScale) {
        if (fontScale <= 0f) return 1.0f;
        return Math.max(0.85f, Math.min(1.30f, fontScale));
    }

    public static float clampPopupNotesScale(float fontScale) {
        if (fontScale <= 0f) return 1.0f;
        return Math.max(0.85f, Math.min(1.42f, fontScale));
    }

    public static int computePopupNotesMaxHeightPx(
            int screenHeightPx, float dp, float fontScale, boolean progressVisible, boolean stackedButtons) {
        float safeDp = dp > 0f ? dp : 1f;
        float cs = clampPopupChromeScale(fontScale);
        int usableH = Math.round(screenHeightPx * 0.84f);
        float chromeDp = 68f + (60f * cs) + ((stackedButtons ? 106f : 52f) * cs)
                + (progressVisible ? (46f * cs) : 0f);
        int reservedInCardPx = Math.round(chromeDp * safeDp);
        int minTotalReservedPx = Math.round((screenHeightPx >= Math.round(480f * safeDp) ? 195f : 155f) * safeDp);
        int avail = Math.min(usableH - reservedInCardPx, screenHeightPx - minTotalReservedPx);
        int hardCap = Math.round(screenHeightPx * 0.44f);
        return Math.max(Math.round(36f * safeDp), Math.min(avail, hardCap));
    }

    private static TextView popupLabel(
            Context ctx, String str, float baseSp, float fontScale, int color, int weight, boolean isNotes) {
        TextView tv = AppleHigUi.label(ctx, str, baseSp, color, weight);
        float scale = isNotes ? clampPopupNotesScale(fontScale) : clampPopupChromeScale(fontScale);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_DIP, baseSp * scale);
        return tv;
    }

    private static void showInfoDialog(Activity act, String titleStr, String bodyStr) {
        if (act == null || act.isFinishing()) return;
        final AppleHigUi.HigPalette p = AppleHigUi.HigPalette.fromContext(act);
        final float fontScale = act.getResources().getConfiguration() != null
                ? act.getResources().getConfiguration().fontScale
                : 1.0f;
        final Dialog dlg = new Dialog(act);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout card = new LinearLayout(act);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(p.px(20f), p.px(18f), p.px(20f), p.px(16f));
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(p.dp * 18f);
        bg.setColor(p.dark ? 0xFF1E1E22 : 0xFFFFFFFF);
        bg.setStroke(Math.max(1, Math.round(p.dp * 0.7f)), p.separator);
        card.setBackground(bg);

        TextView t = popupLabel(act, titleStr, 17f, fontScale, p.label, 2, false);
        t.setMaxLines(2);
        t.setEllipsize(TextUtils.TruncateAt.END);
        card.addView(t);

        ScrollView bodyScroll = new ScrollView(act) {
            @Override
            protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
                int cap = computePopupNotesMaxHeightPx(
                        getResources().getDisplayMetrics().heightPixels, p.dp, fontScale, false, false);
                int mode = MeasureSpec.getMode(heightMeasureSpec);
                int size = MeasureSpec.getSize(heightMeasureSpec);
                int capped = MeasureSpec.makeMeasureSpec(
                        mode == MeasureSpec.UNSPECIFIED ? cap : Math.min(size, cap),
                        MeasureSpec.AT_MOST);
                super.onMeasure(widthMeasureSpec, capped);
            }
        };
        TextView b = popupLabel(act, bodyStr, 14f, fontScale, p.secondaryLabel, 0, true);
        b.setLineSpacing(p.px(2f), 1.0f);
        b.setPadding(0, p.px(8f), 0, p.px(8f));
        bodyScroll.addView(b, new FrameLayout.LayoutParams(AppleHigUi.MATCH, AppleHigUi.WRAP));
        LinearLayout.LayoutParams bslp = new LinearLayout.LayoutParams(AppleHigUi.MATCH, AppleHigUi.WRAP);
        bslp.bottomMargin = p.px(10f);
        card.addView(bodyScroll, bslp);

        TextView ok = popupLabel(act, "Đóng", 15f, fontScale, 0xFFFFFFFF, 1, false);
        ok.setSingleLine(true);
        ok.setGravity(Gravity.CENTER);
        ok.setPadding(p.px(12f), p.px(10f), p.px(12f), p.px(10f));
        GradientDrawable okBg = new GradientDrawable();
        okBg.setCornerRadius(p.dp * 12f);
        okBg.setColor(p.fill);
        ok.setBackground(okBg);
        ok.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { dlg.dismiss(); }
        });
        card.addView(ok, new LinearLayout.LayoutParams(AppleHigUi.MATCH, AppleHigUi.WRAP));

        dlg.setContentView(card);
        Window win = dlg.getWindow();
        if (win != null) {
            win.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            DisplayMetrics dm = act.getResources().getDisplayMetrics();
            win.setLayout(computePopupWidthPx(dm.widthPixels, p.dp, fontScale), WindowManager.LayoutParams.WRAP_CONTENT);
        }
        dlg.show();
    }

    /** Zero-dependency RFC-8259 JSON parser (runs identically on Android ART and host JVM tests). */
    static final class MiniJson {
        private final String s;
        private int p;

        MiniJson(String s) {
            this.s = s;
        }

        private void skipWs() {
            int n = s.length();
            while (p < n) {
                char c = s.charAt(p);
                if (c == ' ' || c == '\t' || c == '\r' || c == '\n') p++;
                else break;
            }
        }

        Object parseValue() {
            skipWs();
            if (p >= s.length()) throw new IllegalArgumentException("EOF");
            char c = s.charAt(p);
            if (c == '{') return parseObject();
            if (c == '[') return parseArray();
            if (c == '"') return parseString();
            if (c == 't' && s.startsWith("true", p)) { p += 4; return Boolean.TRUE; }
            if (c == 'f' && s.startsWith("false", p)) { p += 5; return Boolean.FALSE; }
            if (c == 'n' && s.startsWith("null", p)) { p += 4; return null; }
            return parseNumber();
        }

        private Map<String, Object> parseObject() {
            p++; // '{'
            LinkedHashMap<String, Object> map = new LinkedHashMap<String, Object>();
            skipWs();
            if (p < s.length() && s.charAt(p) == '}') { p++; return map; }
            while (true) {
                skipWs();
                if (p >= s.length() || s.charAt(p) != '"') throw new IllegalArgumentException("Expected key");
                String key = parseString();
                skipWs();
                if (p >= s.length() || s.charAt(p) != ':') throw new IllegalArgumentException("Expected :");
                p++;
                Object val = parseValue();
                map.put(key, val);
                skipWs();
                if (p >= s.length()) throw new IllegalArgumentException("Unclosed {");
                char ch = s.charAt(p++);
                if (ch == '}') return map;
                if (ch != ',') throw new IllegalArgumentException("Expected , or }");
            }
        }

        private List<Object> parseArray() {
            p++; // '['
            ArrayList<Object> list = new ArrayList<Object>();
            skipWs();
            if (p < s.length() && s.charAt(p) == ']') { p++; return list; }
            while (true) {
                list.add(parseValue());
                skipWs();
                if (p >= s.length()) throw new IllegalArgumentException("Unclosed [");
                char ch = s.charAt(p++);
                if (ch == ']') return list;
                if (ch != ',') throw new IllegalArgumentException("Expected , or ]");
            }
        }

        private String parseString() {
            p++; // '"'
            StringBuilder sb = new StringBuilder();
            int n = s.length();
            while (p < n) {
                char c = s.charAt(p++);
                if (c == '"') return sb.toString();
                if (c == '\\') {
                    if (p >= n) throw new IllegalArgumentException("Bad escape");
                    char e = s.charAt(p++);
                    switch (e) {
                        case '"': sb.append('"'); break;
                        case '\\': sb.append('\\'); break;
                        case '/': sb.append('/'); break;
                        case 'b': sb.append('\b'); break;
                        case 'f': sb.append('\f'); break;
                        case 'n': sb.append('\n'); break;
                        case 'r': sb.append('\r'); break;
                        case 't': sb.append('\t'); break;
                        case 'u':
                            if (p + 4 > n) throw new IllegalArgumentException("Bad \\u");
                            sb.append((char) Integer.parseInt(s.substring(p, p + 4), 16));
                            p += 4;
                            break;
                        default:
                            sb.append(e);
                            break;
                    }
                } else {
                    sb.append(c);
                }
            }
            throw new IllegalArgumentException("Unclosed string");
        }

        private Number parseNumber() {
            int start = p;
            int n = s.length();
            boolean isFloat = false;
            if (p < n && (s.charAt(p) == '-' || s.charAt(p) == '+')) p++;
            while (p < n) {
                char c = s.charAt(p);
                if (c >= '0' && c <= '9') p++;
                else if (c == '.' || c == 'e' || c == 'E' || c == '+' || c == '-') { isFloat = true; p++; }
                else break;
            }
            String sub = s.substring(start, p);
            return isFloat ? Double.valueOf(Double.parseDouble(sub)) : Long.valueOf(Long.parseLong(sub));
        }
    }
}
