package com.linyuan.app.groupchat;

import com.linyuan.app.core.SecretBox;
import com.linyuan.app.AssistantAccessibilityService;
import com.linyuan.app.PhoneNotificationListener;
import com.linyuan.app.ai.AiClient;
import com.linyuan.app.data.AppDatabase;
import com.linyuan.app.ui.PhoneAwarenessText;
import android.app.AppOpsManager;
import android.app.usage.UsageStats;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.location.Address;
import android.location.Geocoder;
import android.location.Location;
import android.location.LocationManager;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Process;
import android.provider.CalendarContract;
import android.provider.CallLog;
import android.provider.Settings;
import android.text.TextUtils;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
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
    private static final String K_LAST_CALL_TS = "last_call_ts";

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

    private static volatile long cachedSteps = Long.MIN_VALUE;
    private static volatile long cachedStepsAt = 0L;

    private static final long GAP_DEFAULT_MS = 500L;
    private static final long GAP_CLICK_MS = 700L;
    private static final long GAP_SCROLL_MS = 12000L;

    private static volatile AppDatabase sDb;
    private static final ExecutorService IO = Executors.newSingleThreadExecutor();
    private static final Map<String, Long> LAST_TS = new HashMap<>();
    private static final Map<String, String> LABEL_CACHE = new HashMap<>();
    private static volatile String foregroundPkg = "";
    static volatile String foregroundLabel = "";
    private static volatile String lastInAppStep = "";

    private static final Map<String, long[]> CUR = new HashMap<>();
    private static long curBucket = 0L;
    private static String sessionApp = null;
    private static long sessionStart = 0L;
    private static final Map<String, String> PLACE_CACHE = new HashMap<>();

    private static String K_STEP_DAY = "step_day";
    private static String K_STEP_BASE = "step_base";

    private static String K_STEP_BASE_TS = "step_base_ts";

    private static String K_STEP_LAST = "step_last_total";
    private static String K_STEP_LAST_TS = "step_last_ts";

    private PhoneAwareness() { }

    private static SharedPreferences prefs(Context c) {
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
            try { IO.submit(job).get(4, java.util.concurrent.TimeUnit.SECONDS); } catch (Throwable ignored) { }
        } else {
            IO.execute(job);
        }
    }

    private static AppDatabase db(Context c) {
        AppDatabase d = sDb;
        if (d == null) {
            synchronized (PhoneAwareness.class) {
                if (sDb == null) sDb = new AppDatabase(c.getApplicationContext());
                d = sDb;
            }
        }
        return d;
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
        IO.execute(() -> {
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
        IO.execute(() -> {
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
        IO.execute(() -> {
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
        try {
            if (!hasLocationPermission(c)) return null;
            LocationManager lm = (LocationManager) c.getSystemService(Context.LOCATION_SERVICE);
            if (lm == null) return null;
            Location best = null;
            for (String p : new String[]{LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER,
                    LocationManager.PASSIVE_PROVIDER}) {
                try {
                    Location l = lm.getLastKnownLocation(p);
                    if (l == null) continue;
                    if (best == null || l.getTime() > best.getTime()) best = l;
                } catch (Throwable ignored) { }
            }
            if (best == null) return null;
            return new double[]{best.getLatitude(), best.getLongitude()};
        } catch (Throwable t) { return null; }
    }

    private static String placeOf(Context c, double lat, double lon) {
        String key = String.format(Locale.US, "%.4f,%.4f", lat, lon);
        synchronized (PLACE_CACHE) {
            if (PLACE_CACHE.containsKey(key)) return PLACE_CACHE.get(key);
        }
        String place = null;
        try {
            if (Geocoder.isPresent()) {
                Geocoder g = new Geocoder(c, Locale.CHINA);
                List<Address> list = g.getFromLocation(lat, lon, 1);
                if (list != null && !list.isEmpty()) {
                    Address a = list.get(0);
                    StringBuilder sb = new StringBuilder();
                    if (!TextUtils.isEmpty(a.getAdminArea())) sb.append(a.getAdminArea());
                    if (!TextUtils.isEmpty(a.getLocality()) && !a.getLocality().equals(a.getAdminArea())) sb.append(a.getLocality());
                    if (!TextUtils.isEmpty(a.getSubLocality())) sb.append(a.getSubLocality());
                    if (sb.length() == 0 && !TextUtils.isEmpty(a.getFeatureName())) sb.append(a.getFeatureName());
                    if (sb.length() > 0) place = sb.toString();
                }
            }
        } catch (Throwable ignored) { }
        synchronized (PLACE_CACHE) {
            PLACE_CACHE.put(key, place);
        }
        return place;
    }

    private static void importCalls(Context c, AppDatabase d) {
        try {
            if (!hasCallLogPermission(c)) return;
            long nowMs = System.currentTimeMillis();
            long since = prefs(c).getLong(K_LAST_CALL_TS, 0L);
            if (since <= 0L) {

                since = nowMs - CALLS_KEEP_MS;
            } else {

                since = Math.max(0L, Math.min(since, nowMs - 6L * 3600L * 1000L));
            }
            android.database.Cursor cur = c.getContentResolver().query(
                    CallLog.Calls.CONTENT_URI,
                    new String[]{CallLog.Calls.DATE, CallLog.Calls.CACHED_NAME, CallLog.Calls.NUMBER,
                            CallLog.Calls.TYPE, CallLog.Calls.DURATION},
                    CallLog.Calls.DATE + ">?", new String[]{String.valueOf(since)},
                    CallLog.Calls.DATE + " ASC");
            if (cur == null) return;
            long max = since;
            int n = 0;
            try {
                while (cur.moveToNext()) {
                    long ts = cur.getLong(0);
                    String name = cur.getString(1);
                    String num = cur.getString(2);
                    int type = cur.getInt(3);
                    long dur = cur.getLong(4);
                    if (ts > max) max = ts;
                    d.insertPhoneCall(ts, SecretBox.seal(c, name), SecretBox.seal(c, num), type, dur);
                    n++;
                }
            } finally {
                cur.close();
            }

            if (n > 0) {
                prefs(c).edit().putLong(K_LAST_CALL_TS, max).apply();
                android.util.Log.i("VC_PHONE", PhoneAwarenessText.callImport(n, since));
            }
        } catch (Throwable t) {

            android.util.Log.w("VC_PHONE", PhoneAwarenessText.callImportFailed() + t);
        }
    }

    public static long stepsToday(Context c) {
        if (c == null) return STEP_NONE;
        long now = System.currentTimeMillis();
        if (cachedSteps != Long.MIN_VALUE && now - cachedStepsAt < 30_000L
                && sameDay(cachedStepsAt, now)) {
            return cachedSteps;
        }
        long total = readCounterOnce(c);
        long result;
        if (total == STEP_NONE || total == STEP_NO_PERM || total == STEP_PENDING) {
            result = total;
        } else {
            String today = dayKey(now);
            String baseDay = prefs(c).getString(K_STEP_DAY, null);
            long base = prefs(c).getLong(K_STEP_BASE, total);
            long lastSeen = prefs(c).getLong(K_STEP_LAST, -1L);
            long lastSeenAt = prefs(c).getLong(K_STEP_LAST_TS, 0L);
            if (!today.equals(baseDay)) {
                long startOfDay = PhoneText.startOfToday();

                boolean usable = lastSeen >= 0 && lastSeen <= total
                        && lastSeenAt >= startOfDay - 8L * 3600_000L;
                long newBase = usable ? lastSeen : total;
                base = newBase;
                prefs(c).edit().putString(K_STEP_DAY, today).putLong(K_STEP_BASE, newBase)
                        .putLong(K_STEP_BASE_TS, now).apply();
            } else if (total < base) {
                base = total;
                prefs(c).edit().putLong(K_STEP_BASE, total).putLong(K_STEP_BASE_TS, now).apply();
            }
            prefs(c).edit().putLong(K_STEP_LAST, total).putLong(K_STEP_LAST_TS, now).apply();
            result = Math.max(0L, total - base);
        }
        cachedSteps = result;
        cachedStepsAt = now;
        return result;
    }

    private static long readCounterOnce(Context c) {
        try {
            android.hardware.SensorManager sm =
                    (android.hardware.SensorManager) c.getSystemService(Context.SENSOR_SERVICE);
            if (sm == null) return STEP_NONE;
            android.hardware.Sensor counter = sm.getDefaultSensor(android.hardware.Sensor.TYPE_STEP_COUNTER);
            if (counter == null) return STEP_NONE;
            if (!hasActivityPermission(c)) return STEP_NO_PERM;
            final float[] got = new float[]{-1f};
            android.hardware.SensorEventListener lis = new android.hardware.SensorEventListener() {
                @Override public void onSensorChanged(android.hardware.SensorEvent e) {
                    if (e != null && e.values != null && e.values.length > 0 && got[0] < 0) {
                        got[0] = e.values[0];
                    }
                }
                @Override public void onAccuracyChanged(android.hardware.Sensor sensor, int accuracy) { }
            };

            sm.registerListener(lis, counter, android.hardware.SensorManager.SENSOR_DELAY_FASTEST);
            try {
                for (int i = 0; i < 20 && got[0] < 0; i++) Thread.sleep(50);
            } catch (InterruptedException ignored) {
            } finally {
                try { sm.unregisterListener(lis); } catch (Throwable ignored) { }
            }
            if (got[0] < 0) return STEP_PENDING;
            android.util.Log.i("VC_STEP", PhoneAwarenessText.stepsTotal(got[0]));
            return (long) got[0];
        } catch (Throwable t) {
            android.util.Log.w("VC_STEP", PhoneAwarenessText.stepsReadFailed() + t);
            return STEP_NONE;
        }
    }

    private static boolean sameDay(long a, long b) {
        return dayKey(a).equals(dayKey(b));
    }

    private static String dayKey(long ts) {
        return new java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new java.util.Date(ts));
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
        try {
            long ts = prefs(c).getLong(K_STEP_BASE_TS, 0L);
            if (ts <= 0L) return null;
            if (ts - PhoneText.startOfToday() < 5 * 60_000L) return null;
            return " (counting started at " + PhoneText.hhmm(ts) + ")";
        } catch (Throwable t) {
            return null;
        }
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
        if (c == null || !hasSmsPermission(c)) return null;
        List<String> out = new ArrayList<>();
        android.database.Cursor cur = null;
        try {
            cur = c.getContentResolver().query(android.net.Uri.parse("content://sms/inbox"),
                    new String[]{"address", "body", "date"},
                    "date>=?", new String[]{String.valueOf(PhoneText.startOfToday())}, "date DESC");
            if (cur == null) return out;
            while (cur.moveToNext() && out.size() < 4) {
                String addr = cur.getString(0);
                String body = cur.getString(1);
                long ts = cur.getLong(2);

                String who = addr == null ? "unknown number" : addr.trim();
                if (who.length() > 4) who = "number ending " + who.substring(who.length() - 4);
                out.add(PhoneText.hhmm(ts) + " " + who + ": " + PhoneText.shorten(body, 40));
            }
        } catch (Throwable ignored) {
        } finally {
            if (cur != null) try { cur.close(); } catch (Throwable ignored) { }
        }
        return out;
    }

    public static List<String> calendarSoon(Context c) {
        if (!hasCalendarPermission(c)) return null;
        List<String> out = new ArrayList<>();
        android.database.Cursor cur = null;
        try {
            long from = System.currentTimeMillis() - 3600_000L;
            Calendar end = Calendar.getInstance();
            end.add(Calendar.DAY_OF_YEAR, 1);
            end.set(Calendar.HOUR_OF_DAY, 12);
            end.set(Calendar.MINUTE, 0);
            cur = c.getContentResolver().query(CalendarContract.Instances.CONTENT_URI,
                    new String[]{"begin", "end", "title", "allDay"},
                    "begin>=? AND begin<=?", new String[]{String.valueOf(from), String.valueOf(end.getTimeInMillis())},
                    "begin ASC");
            if (cur == null) return out;
            while (cur.moveToNext() && out.size() < 5) {
                long b = cur.getLong(0);
                long e2 = cur.getLong(1);
                String title = cur.getString(2);
                boolean allDay = cur.getInt(3) == 1;
                StringBuilder sb = new StringBuilder();
                if (allDay) sb.append("all-day ");
                else sb.append(PhoneText.hhmm(b)).append(" ");
                sb.append(TextUtils.isEmpty(title) ? "(no title)" : PhoneText.shorten(title, 24));
                long mins = Math.max(0, (e2 - b) / 60000L);
                if (mins > 0) sb.append(" (").append(mins).append(" min)");
                out.add(sb.toString());
            }
        } catch (Throwable ignored) {
        } finally {
            if (cur != null) try { cur.close(); } catch (Throwable ignored) { }
        }
        return out;
    }

    public static String promptBlock(Context c, AppDatabase d) {
        return PhonePrompt.promptBlock(c, d, false);
    }

    /** assistant=true（助手侧，确有 manage_memory 工具）时保留原说法；主对话侧没有该工具，改成"在回复里说出来"。 */
    public static String promptBlock(Context c, AppDatabase d, boolean assistant) {
        return PhonePrompt.promptBlock(c, d, assistant);
    }

    public static String historyText(Context c, AppDatabase d, double hours, String appFilter, String mode) {
        if (c == null || d == null) return "Phone awareness is unavailable.";
        if (!enabled(c)) return "Phone awareness is currently turned off.";
        try {

            flushNow(c);
            long now = System.currentTimeMillis();
            double h = hours <= 0 ? 24 : Math.min(hours, 24 * 365);
            long from = now - (long) (h * 3600L * 1000L);
            String m = mode == null ? "" : mode.trim().toLowerCase(Locale.ROOT);
            StringBuilder sb = new StringBuilder();
            sb.append("Phone records (last ").append(PhoneText.windowText(h));
            if (appFilter != null && !appFilter.trim().isEmpty()) sb.append(", only ").append(appFilter.trim());
            sb.append("):\n");
            if ("calls".equals(m)) return historyCalls(c, d, sb, from);
            if ("notifications".equals(m)) return historyNotifications(c, d, sb, from);
            if ("timeline".equals(m)) return historyTimeline(d, sb, from, now, h, appFilter);

            return historyAppTotals(d, sb, from, now, appFilter);
        } catch (Throwable t) {
            return "Failed to read phone records: " + t.getMessage();
        }
    }

    private static String historyCalls(Context c, AppDatabase d, StringBuilder sb, long from) {
        if (!callsOn(c) || !hasCallLogPermission(c)) return "Call logging is off or lacks permission.";
        List<AppDatabase.PhoneCall> calls = d.listPhoneCalls(from, 60);
        if (calls.isEmpty()) return sb.append("(no calls in this window)").toString();
        for (AppDatabase.PhoneCall cl : calls) {
            sb.append("· ").append(PhoneText.fullDay(cl.ts)).append(" ").append(PhoneText.hhmm(cl.ts)).append(" ")
                    .append(callTypeText(cl.type)).append(PhoneText.callWho(cl));
            if (cl.dur > 0) sb.append(" call ").append(cl.dur).append("s");
            sb.append("\n");
        }
        return sb.toString();
    }

    private static String historyNotifications(Context c, AppDatabase d, StringBuilder sb, long from) {
        if (!notifOn(c)) return "Notification reading is currently off.";
        List<AppDatabase.PhoneNotification> ns = d.listPhoneNotifications(from, 200);
        if (ns.isEmpty()) return sb.append("(no notifications in this window)").toString();
        for (AppDatabase.PhoneNotification n : ns) {
            sb.append("· ").append(PhoneText.fullDay(n.ts)).append(" ").append(PhoneText.hhmm(n.ts)).append(" ").append(n.app);
            if (!TextUtils.isEmpty(n.title)) sb.append(" · ").append(n.title);
            if (!TextUtils.isEmpty(n.text)) sb.append(": ").append(n.text);
            sb.append("\n");
        }
        return sb.toString();
    }

    private static String historyTimeline(AppDatabase d, StringBuilder sb, long from, long now,
                                          double h, String appFilter) {
        long chunk = h <= 6 ? BUCKET_MS
                : (h <= 48 ? 30 * 60 * 1000L
                : (h <= 24 * 20 ? 3600L * 1000L : 24 * 3600L * 1000L));
        List<AppDatabase.PhoneBucketCell> cells = d.aggregatePhoneBuckets(from, now, chunk, appFilter, 400);
        if (cells.isEmpty()) return sb.append("(no records in this window)").toString();
        long curChunk = -1;
        for (AppDatabase.PhoneBucketCell cell : cells) {
            if (cell.bucketTs != curChunk) {
                if (curChunk >= 0) sb.append("\n");
                sb.append("· ").append(chunk >= 3600000L
                        ? PhoneText.fullDay(cell.bucketTs) + " " + PhoneText.hhmm(cell.bucketTs) : PhoneText.hhmm(cell.bucketTs)).append(": ");
                curChunk = cell.bucketTs;
            } else {
                sb.append(", ");
            }
            sb.append(PhoneText.cellText(cell));
        }
        sb.append("\n");
        sb.append(snapshotsLine(d, from, now));
        return sb.toString();
    }

    private static String historyAppTotals(AppDatabase d, StringBuilder sb, long from, long now, String appFilter) {
        List<AppDatabase.PhoneAppTotal> totals = d.phoneAppTotals(from, now, appFilter);
        if (totals.isEmpty()) return sb.append("(no records in this window)").toString();
        for (AppDatabase.PhoneAppTotal t : totals) {
            sb.append("· ").append(t.app).append(": ").append(PhoneText.durationText(t.fgMs));
            if (t.switches > 0) sb.append(", opened ").append(t.switches).append(" times");
            if (t.clicks > 0) sb.append(", ").append(t.clicks).append(" taps");
            if (t.scrolls > 0) sb.append(", ").append(t.scrolls).append(" scrolls");
            sb.append("\n");
        }
        sb.append(snapshotsLine(d, from, now));
        return sb.toString();
    }

    private static String snapshotsLine(AppDatabase d, long from, long to) {
        try {
            List<AppDatabase.PhoneSnapshot> snaps = d.listPhoneSnapshots(from, to, 400);
            if (snaps.isEmpty()) return "";
            LinkedHashMap<String, long[]> byPlace = new LinkedHashMap<>();
            int minBat = -1, maxBat = -1;
            for (AppDatabase.PhoneSnapshot s : snaps) {
                if (!TextUtils.isEmpty(s.place)) {
                    long[] v = byPlace.get(s.place);
                    if (v == null) { v = new long[]{0, s.ts}; byPlace.put(s.place, v); }
                    v[0]++;
                    if (s.ts > v[1]) v[1] = s.ts;
                } else if (s.lat != 0 || s.lon != 0) {
                    String k = String.format(Locale.US, "%.3f,%.3f", s.lat, s.lon);
                    long[] v = byPlace.get(k);
                    if (v == null) { v = new long[]{0, s.ts}; byPlace.put(k, v); }
                    v[0]++;
                }
                if (s.battery >= 0) {
                    if (minBat < 0 || s.battery < minBat) minBat = s.battery;
                    if (maxBat < 0 || s.battery > maxBat) maxBat = s.battery;
                }
            }
            StringBuilder sb = new StringBuilder();
            if (!byPlace.isEmpty()) {
                sb.append("Places: ");
                int i = 0;
                for (Map.Entry<String, long[]> e : byPlace.entrySet()) {
                    if (i > 0) sb.append(", ");
                    sb.append(e.getKey()).append(" (").append(e.getValue()[0]).append(" samples)");
                    if (++i >= 6) break;
                }
                sb.append("\n");
            }
            if (minBat >= 0) sb.append("Battery range: ").append(minBat).append("%–").append(maxBat).append("%\n");
            return sb.toString();
        } catch (Throwable t) {
            return "";
        }
    }

    public static int tokenCost(Context c, AppDatabase d) {
        try {
            return AiClient.estimateTokensText(promptBlock(c, d));
        } catch (Throwable t) {
            return 0;
        }
    }

    public static String statusText(Context c, AppDatabase d) {
        return PhoneStatus.statusText(c, d);
    }

    public static List<String[]> usageToday(Context c) {
        if (!hasUsageAccess(c)) return null;
        try {
            UsageStatsManager usm = (UsageStatsManager) c.getSystemService(Context.USAGE_STATS_SERVICE);
            if (usm == null) return null;
            Map<String, Long> byPkg = queryUsageMap(usm);
            List<Map.Entry<String, Long>> entries = new ArrayList<>(byPkg.entrySet());
            Collections.sort(entries, new Comparator<Map.Entry<String, Long>>() {
                @Override public int compare(Map.Entry<String, Long> a, Map.Entry<String, Long> b) {
                    return Long.compare(b.getValue(), a.getValue());
                }
            });
            List<String[]> out = new ArrayList<>();
            for (Map.Entry<String, Long> e : entries) {
                if (e.getValue() < 60000L) continue;
                out.add(new String[]{appLabel(c, e.getKey()), PhoneText.durationText(e.getValue())});
                if (out.size() >= 6) break;
            }
            return out;
        } catch (Throwable t) {
            return new ArrayList<>();
        }
    }

    public static long usageTotalToday(Context c) {
        if (!hasUsageAccess(c)) return -1L;
        try {
            UsageStatsManager usm = (UsageStatsManager) c.getSystemService(Context.USAGE_STATS_SERVICE);
            if (usm == null) return -1L;
            long total = 0L;
            for (Long v : queryUsageMap(usm).values()) total += v;
            return total;
        } catch (Throwable t) {
            return -1L;
        }
    }

    private static Map<String, Long> queryUsageMap(UsageStatsManager usm) {
        Map<String, Long> byPkg = new HashMap<>();
        try {
            Calendar cal = Calendar.getInstance();
            cal.set(Calendar.HOUR_OF_DAY, 0);
            cal.set(Calendar.MINUTE, 0);
            cal.set(Calendar.SECOND, 0);
            cal.set(Calendar.MILLISECOND, 0);
            List<UsageStats> list = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY,
                    cal.getTimeInMillis(), System.currentTimeMillis());
            if (list == null) return byPkg;

            for (UsageStats u : list) {
                if (u == null) continue;
                long t = u.getTotalTimeInForeground();
                if (t <= 0) continue;
                Long old = byPkg.get(u.getPackageName());
                if (old == null || t > old) byPkg.put(u.getPackageName(), t);
            }
        } catch (Throwable ignored) { }
        return byPkg;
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
