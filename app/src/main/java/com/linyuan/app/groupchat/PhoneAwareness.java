package com.linyuan.app.groupchat;

import com.linyuan.app.core.SecretBox;
import com.linyuan.app.AssistantAccessibilityService;
import com.linyuan.app.PhoneNotificationListener;
import com.linyuan.app.ai.AiClient;
import com.linyuan.app.data.AppDatabase;
import com.linyuan.app.ui.PhoneAwarenessText;
import android.app.AppOpsManager;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Process;
import android.provider.CallLog;
import android.provider.Settings;
import android.text.TextUtils;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class PhoneAwareness {

    private static final String PREFS = "phone_awareness";
    private static final String K_ENABLED = "enabled";
    private static final String K_IDLE = "idle_log";
    private static final String K_LOCATION = "location";
    private static final String K_CALLS = "calls";
    private static final String K_NOTIF = "notif";
    private static final String K_SESSION_APP = "session_app";
    private static final String K_SESSION_START = "session_start";
    private static final String K_BUCKET = "cur_bucket";

    public static final long BUCKET_MS = 5L * 60L * 1000L;

    public static final long BUCKETS_KEEP_MS = 7L * 24L * 3600L * 1000L;

    public static final long DAYS_KEEP_MS = 365L * 24L * 3600L * 1000L;
    public static final long CALLS_KEEP_MS = 365L * 24L * 3600L * 1000L;
    public static final long NOTIF_KEEP_MS = 365L * 24L * 3600L * 1000L;

    public static final int NOTIF_MAX_ROWS = 20000;

    public static final int KEEP_EVENTS = 200;

    public static final int PROMPT_TOKEN_CAP = 20000;

    public static final long STEP_NONE = -1L;

    public static final long STEP_PENDING = -2L;

    public static final long STEP_NO_PERM = -3L;

    private static final long GAP_DEFAULT_MS = 500L;
    private static final long GAP_CLICK_MS = 700L;
    private static final long GAP_SCROLL_MS = 12000L;

    private static volatile AppDatabase sDb;
    private static volatile Context sDbOwner;
    private static volatile ExecutorService sIo = Executors.newSingleThreadExecutor();

    /** 测试钩子：换成同线程执行器，让落库与汇总在断言前同步完成（默认是单线程异步）。 */
    static void setIoForTest(ExecutorService e) {
        sIo = e;
    }
    private static final Map<String, Long> LAST_TS = new HashMap<>();
    private static final Map<String, String> LABEL_CACHE = new HashMap<>();
    private static volatile String foregroundPkg = "";
    static volatile String foregroundLabel = "";
    private static volatile String lastInAppStep = "";

    private static final Map<String, long[]> CUR = new HashMap<>();
    private static long curBucket = 0L;
    private static String sessionApp = null;
    private static long sessionStart = 0L;

    private PhoneAwareness() { }

    static SharedPreferences prefs(Context c) {
        return c.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static boolean enabled(Context c) { return prefs(c).getBoolean(K_ENABLED, true); }
    public static void setEnabled(Context c, boolean v) { prefs(c).edit().putBoolean(K_ENABLED, v).apply(); }

    public static boolean idleLog(Context c) { return prefs(c).getBoolean(K_IDLE, true); }
    public static void setIdleLog(Context c, boolean v) { prefs(c).edit().putBoolean(K_IDLE, v).apply(); }

    public static boolean locationOn(Context c) { return prefs(c).getBoolean(K_LOCATION, true); }
    public static void setLocationOn(Context c, boolean v) { prefs(c).edit().putBoolean(K_LOCATION, v).apply(); }

    public static boolean callsOn(Context c) { return prefs(c).getBoolean(K_CALLS, true); }
    public static void setCallsOn(Context c, boolean v) { prefs(c).edit().putBoolean(K_CALLS, v).apply(); }

    public static boolean notifOn(Context c) { return prefs(c).getBoolean(K_NOTIF, true); }
    public static void setNotifOn(Context c, boolean v) { prefs(c).edit().putBoolean(K_NOTIF, v).apply(); }

    public static boolean hasUsageAccess(Context c) {
        try {
            AppOpsManager am = (AppOpsManager) c.getSystemService(Context.APP_OPS_SERVICE);
            if (am == null) return false;
            int mode = Build.VERSION.SDK_INT >= 29
                    ? am.unsafeCheckOpNoThrow("android:get_usage_stats", Process.myUid(), c.getPackageName())
                    : am.checkOpNoThrow("android:get_usage_stats", Process.myUid(), c.getPackageName());
            return mode == AppOpsManager.MODE_ALLOWED;
        } catch (Throwable t) { return false; }
    }

    public static boolean hasLocationPermission(Context c) {
        try {
            return c.checkSelfPermission("android.permission.ACCESS_FINE_LOCATION") == PackageManager.PERMISSION_GRANTED
                    || c.checkSelfPermission("android.permission.ACCESS_COARSE_LOCATION") == PackageManager.PERMISSION_GRANTED;
        } catch (Throwable t) { return false; }
    }

    public static boolean hasCallLogPermission(Context c) {
        try { return c.checkSelfPermission("android.permission.READ_CALL_LOG") == PackageManager.PERMISSION_GRANTED; }
        catch (Throwable t) { return false; }
    }

    public static boolean hasCalendarPermission(Context c) {
        try { return c.checkSelfPermission("android.permission.READ_CALENDAR") == PackageManager.PERMISSION_GRANTED; }
        catch (Throwable t) { return false; }
    }

    public static void openUsageAccessSettings(Context c) { openSettings(c, "android.settings.USAGE_ACCESS_SETTINGS"); }
    public static void openAccessibilitySettings(Context c) { openSettings(c, Settings.ACTION_ACCESSIBILITY_SETTINGS); }
    public static void openNotificationSettings(Context c) { PhoneNotificationListener.openSettings(c); }

    public static void openAppDetailSettings(Context c) {
        try {
            Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
            i.setData(android.net.Uri.parse("package:" + c.getPackageName()));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            c.startActivity(i);
        } catch (Throwable t) { openSettings(c, Settings.ACTION_SETTINGS); }
    }

    private static void openSettings(Context c, String action) {
        try {
            Intent i = new Intent(action);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            c.startActivity(i);
        } catch (Throwable t) {
            try {
                Intent i = new Intent(Settings.ACTION_SETTINGS);
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                c.startActivity(i);
            } catch (Throwable ignored) { }
        }
    }

    public static boolean accessibilityOn() { return AssistantAccessibilityService.isEnabled(); }

    public static void setForegroundPkg(String pkg) { foregroundPkg = pkg == null ? "" : pkg; }

    public static void noteForeground(Context ctx, String app) {
        if (ctx == null || TextUtils.isEmpty(app)) return;
        if (!enabled(ctx)) return;
        if (!idleLog(ctx) && !ctx.getPackageName().equals(foregroundPkg)) return;
        synchronized (PhoneAwareness.class) {
            long now = System.currentTimeMillis();
            resumeIfNeeded(ctx);
            maybeFlush(ctx, now, false);
            if (sessionApp != null && now > sessionStart) {
                add(sessionApp, Math.min(now - sessionStart, BUCKET_MS), 0L, 0L, 0L);
            }
            add(app, 0L, 1L, 0L, 0L);
            sessionApp = app;
            sessionStart = now;
            foregroundLabel = app;
            prefs(ctx).edit().putString(K_SESSION_APP, app).putLong(K_SESSION_START, now).apply();
        }
    }

    public static void noteClick(Context ctx) {
        if (ctx == null || !enabled(ctx)) return;
        synchronized (PhoneAwareness.class) {
            resumeIfNeeded(ctx);
            add(currentApp(), 0L, 0L, 1L, 0L);
            maybeFlush(ctx, System.currentTimeMillis(), false);
        }
    }

    public static void noteScroll(Context ctx) {
        if (ctx == null || !enabled(ctx)) return;
        synchronized (PhoneAwareness.class) {
            resumeIfNeeded(ctx);
            add(currentApp(), 0L, 0L, 0L, 1L);
            maybeFlush(ctx, System.currentTimeMillis(), false);
        }
    }

    private static String currentApp() {
        if (sessionApp != null) return sessionApp;
        return TextUtils.isEmpty(foregroundLabel) ? PhoneAwarenessText.unknownApp() : foregroundLabel;
    }

    private static void add(String app, long fgMs, long sw, long cl, long sc) {
        long[] v = CUR.get(app);
        if (v == null) { v = new long[4]; CUR.put(app, v); }
        v[0] += fgMs; v[1] += sw; v[2] += cl; v[3] += sc;
    }

    static void resumeIfNeeded(Context ctx) {
        long now = System.currentTimeMillis();
        long b = now / BUCKET_MS * BUCKET_MS;
        if (curBucket == 0L) {
            long saved = prefs(ctx).getLong(K_BUCKET, 0L);
            curBucket = b;
            if (saved == b) {
                String app = prefs(ctx).getString(K_SESSION_APP, null);
                long st = prefs(ctx).getLong(K_SESSION_START, 0L);
                if (!TextUtils.isEmpty(app) && st >= b && st <= now) {
                    sessionApp = app;
                    sessionStart = st;
                    foregroundLabel = app;
                }
            }
        }
    }

    static void maybeFlush(Context ctx, long now, boolean force) {
        if (ctx == null) return;
        long b = now / BUCKET_MS * BUCKET_MS;
        if (curBucket == 0L) curBucket = b;
        if (b == curBucket && !force) return;
        doFlush(ctx, curBucket, false);
    }

    static void flushNow(Context ctx) {
        if (ctx == null) return;
        synchronized (PhoneAwareness.class) {
            resumeIfNeeded(ctx);
            long b = System.currentTimeMillis() / BUCKET_MS * BUCKET_MS;
            if (curBucket == 0L) curBucket = b;
            doFlush(ctx, curBucket, true);
        }
    }

    private static void doFlush(Context ctx, long flushing, boolean wait) {
        long now = System.currentTimeMillis();
        long b = now / BUCKET_MS * BUCKET_MS;
        final Map<String, long[]> rows = new HashMap<>(CUR);
        if (sessionApp != null && now > sessionStart) {
            long delta = Math.min(now - sessionStart, BUCKET_MS);
            long[] v = rows.get(sessionApp);
            if (v == null) { v = new long[4]; rows.put(sessionApp, v); }
            v[0] += delta;
            sessionStart = now;
        }
        CUR.clear();
        curBucket = b;
        final String fgAt = TextUtils.isEmpty(foregroundLabel) ? null : foregroundLabel;
        final Context app = ctx.getApplicationContext();
        prefs(ctx).edit().putLong(K_BUCKET, b)
                .putString(K_SESSION_APP, sessionApp)
                .putLong(K_SESSION_START, sessionStart).apply();
        Runnable job = () -> {
            try {
                AppDatabase d = db(app);
                for (Map.Entry<String, long[]> e : rows.entrySet()) {
                    long[] v = e.getValue();
                    if (v[0] <= 0 && v[1] <= 0 && v[2] <= 0 && v[3] <= 0) continue;
                    d.upsertPhoneBucket(flushing, e.getKey(), v[0], v[1], v[2], v[3]);
                }
                int[] bat = batteryPair(app);
                double[] loc = locationOn(app) ? preciseLocation(app) : null;
                String place = loc == null ? null : placeOf(app, loc[0], loc[1]);
                d.insertPhoneSnapshot(flushing, bat[0], bat[1], fgAt,
                        loc == null ? null : loc[0], loc == null ? null : loc[1], place);
                if (callsOn(app)) importCalls(app, d);
                d.rollupAndPrunePhone(BUCKETS_KEEP_MS, DAYS_KEEP_MS, CALLS_KEEP_MS, NOTIF_KEEP_MS,
                        KEEP_EVENTS, NOTIF_MAX_ROWS);
            } catch (Throwable ignored) { }
        };
        if (wait) {
            try { sIo.submit(job).get(4, java.util.concurrent.TimeUnit.SECONDS); } catch (Throwable ignored) { }
        } else {
            sIo.execute(job);
        }
    }

    /** 落库实例按 Application 归属：换了 Application（单测每个用例一个）就重建，避免用旧实例。 */
    private static AppDatabase db(Context c) {
        Context app = c.getApplicationContext();
        AppDatabase d = sDb;
        if (d != null && sDbOwner == app) {
            return d;
        }
        synchronized (PhoneAwareness.class) {
            if (sDb == null || sDbOwner != app) {
                sDb = new AppDatabase(app);
                sDbOwner = app;
            }
            return sDb;
        }
    }

    public static void recordEvent(final Context ctx, final String app, final String kind, final String detail) {
        if (ctx == null || !enabled(ctx)) return;
        if (!idleLog(ctx) && !ctx.getPackageName().equals(foregroundPkg)) return;
        final long now = System.currentTimeMillis();
        long gap = GAP_DEFAULT_MS;
        if ("click".equals(kind)) gap = GAP_CLICK_MS;
        else if ("scroll".equals(kind)) gap = GAP_SCROLL_MS;
        synchronized (LAST_TS) {
            Long last = LAST_TS.get(kind);
            if (last != null && now - last < gap) return;
            LAST_TS.put(kind, now);
        }
        final String appLabel = TextUtils.isEmpty(app) ? PhoneAwarenessText.unknownApp() : app;
        final String det = PhoneText.shorten(detail, 40);
        sIo.execute(() -> {
            try {
                AppDatabase d = db(ctx);
                d.insertPhoneEvent(now, appLabel, kind, SecretBox.seal(ctx, det));
                d.prunePhoneEvents(KEEP_EVENTS);
            } catch (Throwable ignored) { }
        });
    }

    public static void noteInAppStep(Context ctx, String step) {
        if (ctx == null || !enabled(ctx) || TextUtils.isEmpty(step)) return;
        final String s = PhoneText.shorten(step, 60);
        long now = System.currentTimeMillis();
        synchronized (LAST_TS) {
            Long last = LAST_TS.get("inapp");
            if (s.equals(lastInAppStep) && last != null && now - last < 60_000L) return;
            lastInAppStep = s;
            LAST_TS.put("inapp", now);
        }
        sIo.execute(() -> {
            try {
                AppDatabase d = db(ctx);
                d.insertPhoneEvent(now, PhoneAwarenessText.selfApp(), "inapp", SecretBox.seal(ctx, s));
                d.prunePhoneEvents(KEEP_EVENTS);
            } catch (Throwable ignored) { }
        });
    }

    public static void recordNotification(final Context ctx, final String app, final String title,
                                          final String text, final String category,
                                          final boolean ongoing, final long postTime) {
        if (ctx == null || !enabled(ctx) || !notifOn(ctx)) return;
        sIo.execute(() -> {
            try {
                AppDatabase d = db(ctx);
                d.insertPhoneNotification(postTime > 0 ? postTime : System.currentTimeMillis(),
                        app, SecretBox.seal(ctx, PhoneText.shorten(title, 40)), SecretBox.seal(ctx, PhoneText.shorten(text, 60)),
                        category, ongoing);
                d.prunePhoneNotifications(NOTIF_MAX_ROWS);
            } catch (Throwable ignored) { }
        });
    }

    public static String appLabel(Context c, String pkg) {
        if (TextUtils.isEmpty(pkg)) return null;
        synchronized (LABEL_CACHE) {
            String hit = LABEL_CACHE.get(pkg);
            if (hit != null) return hit;
        }
        String label = pkg;
        try {
            PackageManager pm = c.getPackageManager();
            ApplicationInfo ai = pm.getApplicationInfo(pkg, 0);
            CharSequence cs = pm.getApplicationLabel(ai);
            if (!TextUtils.isEmpty(cs)) label = cs.toString();
        } catch (Throwable ignored) { }
        synchronized (LABEL_CACHE) {
            LABEL_CACHE.put(pkg, label);
        }
        return label;
    }

    private static int[] batteryPair(Context c) {
        int[] out = new int[]{-1, 0};
        try {
            Intent b = c.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            if (b == null) return out;
            int level = b.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
            int scale = b.getIntExtra(BatteryManager.EXTRA_SCALE, -1);
            int status = b.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
            if (level >= 0 && scale > 0) out[0] = (int) (level * 100L / scale);
            out[1] = (status == BatteryManager.BATTERY_STATUS_CHARGING
                    || status == BatteryManager.BATTERY_STATUS_FULL) ? 1 : 0;
        } catch (Throwable ignored) { }
        return out;
    }

    public static String batteryText(Context c) {
        int[] b = batteryPair(c);
        if (b[0] < 0) return b[1] == 1 ? PhoneAwarenessText.charging() : null;
        return b[0] + "%" + (b[1] == 1 ? PhoneAwarenessText.chargingSuffix() : "");
    }

    private static double[] preciseLocation(Context c) {
        return PhoneDataReaders.preciseLocation(c);
    }

    private static String placeOf(Context c, double lat, double lon) {
        return PhoneDataReaders.placeOf(c, lat, lon);
    }

    private static void importCalls(Context c, AppDatabase d) {
        PhoneDataReaders.importCalls(c, d);
    }

    public static long stepsToday(Context c) {
        return PhoneDataReaders.stepsToday(c);
    }

    public static boolean hasActivityPermission(Context c) {
        try {
            return c.checkSelfPermission("android.permission.ACTIVITY_RECOGNITION")
                    == PackageManager.PERMISSION_GRANTED;
        } catch (Throwable t) {
            return false;
        }
    }

    public static String stepsSinceText(Context c) {
        return PhoneDataReaders.stepsSinceText(c);
    }

    public static String networkText(Context c) {
        try {
            android.net.ConnectivityManager cm =
                    (android.net.ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) return null;
            android.net.Network n = cm.getActiveNetwork();
            if (n == null) return "no network";
            android.net.NetworkCapabilities cap = cm.getNetworkCapabilities(n);
            if (cap == null) return "no network";
            if (cap.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI)) return "WiFi";
            if (cap.hasTransport(android.net.NetworkCapabilities.TRANSPORT_CELLULAR)) return "cellular";
            if (cap.hasTransport(android.net.NetworkCapabilities.TRANSPORT_VPN)) return "VPN";
            if (cap.hasTransport(android.net.NetworkCapabilities.TRANSPORT_ETHERNET)) return "ethernet";
            return "connected";
        } catch (Throwable t) {
            return null;
        }
    }

    public static boolean hasSmsPermission(Context c) {
        try { return c.checkSelfPermission("android.permission.READ_SMS") == PackageManager.PERMISSION_GRANTED; }
        catch (Throwable t) { return false; }
    }

    public static List<String> smsToday(Context c) {
        return PhoneDataReaders.smsToday(c);
    }

    public static List<String> calendarSoon(Context c) {
        return PhoneDataReaders.calendarSoon(c);
    }

    public static String promptBlock(Context c, AppDatabase d) {
        return PhonePrompt.promptBlock(c, d, false);
    }

    /** assistant=true（助手侧，确有 manage_memory 工具）时保留原说法；主对话侧没有该工具，改成"在回复里说出来"。 */
    public static String promptBlock(Context c, AppDatabase d, boolean assistant) {
        return PhonePrompt.promptBlock(c, d, assistant);
    }

    public static String historyText(Context c, AppDatabase d, double hours, String appFilter, String mode) {
        return PhoneHistory.historyText(c, d, hours, appFilter, mode);
    }

    public static int tokenCost(Context c, AppDatabase d) { return PhoneHistory.tokenCost(c, d); }

    public static String statusText(Context c, AppDatabase d) { return PhoneStatus.statusText(c, d); }

    public static List<String[]> usageToday(Context c) {
        return PhoneDataReaders.usageToday(c);
    }

    public static long usageTotalToday(Context c) {
        return PhoneDataReaders.usageTotalToday(c);
    }

    /** 通话类型文案（依赖 android.provider.CallLog 常量，留在本类以保持 PhoneText 无 Android 依赖）。 */
    static String callTypeText(int type) {
        switch (type) {
            case CallLog.Calls.INCOMING_TYPE: return "incoming";
            case CallLog.Calls.OUTGOING_TYPE: return "outgoing";
            case CallLog.Calls.MISSED_TYPE: return "missed";
            case CallLog.Calls.REJECTED_TYPE: return "rejected";
            default: return "call";
        }
    }
}