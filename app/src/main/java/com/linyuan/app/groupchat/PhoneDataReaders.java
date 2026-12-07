package com.linyuan.app.groupchat;

import android.annotation.SuppressLint;
import android.app.usage.UsageStats;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.location.Address;
import android.location.Geocoder;
import android.location.Location;
import android.location.LocationManager;
import android.provider.CalendarContract;
import android.provider.CallLog;
import android.text.TextUtils;

import com.linyuan.app.core.SecretBox;
import com.linyuan.app.data.AppDatabase;
import com.linyuan.app.ui.PhoneAwarenessText;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** 手机数据的读取实现：定位、通话、计步、短信、日历与使用时长。 */
final class PhoneDataReaders {

    private static final String K_STEP_DAY = "step_day";
    private static final String K_STEP_BASE = "step_base";
    private static final String K_STEP_BASE_TS = "step_base_ts";
    private static final String K_STEP_LAST = "step_last_total";
    private static final String K_STEP_LAST_TS = "step_last_ts";

    private static volatile long cachedSteps = Long.MIN_VALUE;
    private static volatile long cachedStepsAt = 0L;

    private static final Map<String, String> PLACE_CACHE = new HashMap<>();

    private PhoneDataReaders() {
    }

    @SuppressLint("MissingPermission")
    static double[] preciseLocation(Context c) {
        try {
            if (!PhoneAwareness.hasLocationPermission(c)) {
                return null;
            }
            LocationManager lm = (LocationManager) c.getSystemService(Context.LOCATION_SERVICE);
            if (lm == null) {
                return null;
            }
            Location best = null;
            for (String p : new String[]{LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER,
                    LocationManager.PASSIVE_PROVIDER}) {
                try {
                    Location l = lm.getLastKnownLocation(p);
                    if (l == null) {
                        continue;
                    }
                    if (best == null || l.getTime() > best.getTime()) {
                        best = l;
                    }
                } catch (Throwable ignored) {
                }
            }
            if (best == null) {
                return null;
            }
            return new double[]{best.getLatitude(), best.getLongitude()};
        } catch (Throwable t) {
            return null;
        }
    }

    static String placeOf(Context c, double lat, double lon) {
        String key = String.format(Locale.US, "%.4f,%.4f", lat, lon);
        synchronized (PLACE_CACHE) {
            if (PLACE_CACHE.containsKey(key)) {
                return PLACE_CACHE.get(key);
            }
        }
        String place = null;
        try {
            if (Geocoder.isPresent()) {
                Geocoder g = new Geocoder(c, Locale.CHINA);
                List<Address> list = g.getFromLocation(lat, lon, 1);
                if (list != null && !list.isEmpty()) {
                    Address a = list.get(0);
                    StringBuilder sb = new StringBuilder();
                    if (!TextUtils.isEmpty(a.getAdminArea())) {
                        sb.append(a.getAdminArea());
                    }
                    if (!TextUtils.isEmpty(a.getLocality()) && !a.getLocality().equals(a.getAdminArea())) {
                        sb.append(a.getLocality());
                    }
                    if (!TextUtils.isEmpty(a.getSubLocality())) {
                        sb.append(a.getSubLocality());
                    }
                    if (sb.length() == 0 && !TextUtils.isEmpty(a.getFeatureName())) {
                        sb.append(a.getFeatureName());
                    }
                    if (sb.length() > 0) {
                        place = sb.toString();
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        synchronized (PLACE_CACHE) {
            PLACE_CACHE.put(key, place);
        }
        return place;
    }

    static void importCalls(Context c, AppDatabase d) {
        try {
            if (!PhoneAwareness.hasCallLogPermission(c)) {
                return;
            }
            long nowMs = System.currentTimeMillis();
            long since = PhoneAwareness.prefs(c).getLong("last_call_ts", 0L);
            if (since <= 0L) {
                since = nowMs - PhoneAwareness.CALLS_KEEP_MS;
            } else {
                since = Math.max(0L, Math.min(since, nowMs - 6L * 3600L * 1000L));
            }
            android.database.Cursor cur = c.getContentResolver().query(
                    CallLog.Calls.CONTENT_URI,
                    new String[]{CallLog.Calls.DATE, CallLog.Calls.CACHED_NAME, CallLog.Calls.NUMBER,
                            CallLog.Calls.TYPE, CallLog.Calls.DURATION},
                    CallLog.Calls.DATE + ">?", new String[]{String.valueOf(since)},
                    CallLog.Calls.DATE + " ASC");
            if (cur == null) {
                return;
            }
            long max = since;
            int n = 0;
            try {
                while (cur.moveToNext()) {
                    long ts = cur.getLong(0);
                    String name = cur.getString(1);
                    String num = cur.getString(2);
                    int type = cur.getInt(3);
                    long dur = cur.getLong(4);
                    if (ts > max) {
                        max = ts;
                    }
                    d.insertPhoneCall(ts, SecretBox.seal(c, name), SecretBox.seal(c, num), type, dur);
                    n++;
                }
            } finally {
                cur.close();
            }

            if (n > 0) {
                PhoneAwareness.prefs(c).edit().putLong("last_call_ts", max).apply();
                android.util.Log.i("VC_PHONE", PhoneAwarenessText.callImport(n, since));
            }
        } catch (Throwable t) {
            android.util.Log.w("VC_PHONE", PhoneAwarenessText.callImportFailed() + t);
        }
    }

    static long stepsToday(Context c) {
        if (c == null) {
            return PhoneAwareness.STEP_NONE;
        }
        long now = System.currentTimeMillis();
        if (cachedSteps != Long.MIN_VALUE && now - cachedStepsAt < 30_000L
                && sameDay(cachedStepsAt, now)) {
            return cachedSteps;
        }
        long total = readCounterOnce(c);
        long result;
        if (total == PhoneAwareness.STEP_NONE || total == PhoneAwareness.STEP_NO_PERM
                || total == PhoneAwareness.STEP_PENDING) {
            result = total;
        } else {
            String today = dayKey(now);
            String baseDay = PhoneAwareness.prefs(c).getString(K_STEP_DAY, null);
            long base = PhoneAwareness.prefs(c).getLong(K_STEP_BASE, total);
            long lastSeen = PhoneAwareness.prefs(c).getLong(K_STEP_LAST, -1L);
            long lastSeenAt = PhoneAwareness.prefs(c).getLong(K_STEP_LAST_TS, 0L);
            if (!today.equals(baseDay)) {
                long startOfDay = PhoneText.startOfToday();

                boolean usable = lastSeen >= 0 && lastSeen <= total
                        && lastSeenAt >= startOfDay - 8L * 3600_000L;
                long newBase = usable ? lastSeen : total;
                base = newBase;
                PhoneAwareness.prefs(c).edit().putString(K_STEP_DAY, today).putLong(K_STEP_BASE, newBase)
                        .putLong(K_STEP_BASE_TS, now).apply();
            } else if (total < base) {
                base = total;
                PhoneAwareness.prefs(c).edit().putLong(K_STEP_BASE, total).putLong(K_STEP_BASE_TS, now).apply();
            }
            PhoneAwareness.prefs(c).edit().putLong(K_STEP_LAST, total).putLong(K_STEP_LAST_TS, now).apply();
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
            if (sm == null) {
                return PhoneAwareness.STEP_NONE;
            }
            android.hardware.Sensor counter = sm.getDefaultSensor(android.hardware.Sensor.TYPE_STEP_COUNTER);
            if (counter == null) {
                return PhoneAwareness.STEP_NONE;
            }
            if (!PhoneAwareness.hasActivityPermission(c)) {
                return PhoneAwareness.STEP_NO_PERM;
            }
            final float[] got = new float[]{-1f};
            android.hardware.SensorEventListener lis = new android.hardware.SensorEventListener() {
                @Override
                public void onSensorChanged(android.hardware.SensorEvent e) {
                    if (e != null && e.values != null && e.values.length > 0 && got[0] < 0) {
                        got[0] = e.values[0];
                    }
                }

                @Override
                public void onAccuracyChanged(android.hardware.Sensor sensor, int accuracy) {
                }
            };

            sm.registerListener(lis, counter, android.hardware.SensorManager.SENSOR_DELAY_FASTEST);
            try {
                for (int i = 0; i < 20 && got[0] < 0; i++) {
                    Thread.sleep(50);
                }
            } catch (InterruptedException ignored) {
            } finally {
                try {
                    sm.unregisterListener(lis);
                } catch (Throwable ignored) {
                }
            }
            if (got[0] < 0) {
                return PhoneAwareness.STEP_PENDING;
            }
            android.util.Log.i("VC_STEP", PhoneAwarenessText.stepsTotal(got[0]));
            return (long) got[0];
        } catch (Throwable t) {
            android.util.Log.w("VC_STEP", PhoneAwarenessText.stepsReadFailed() + t);
            return PhoneAwareness.STEP_NONE;
        }
    }

    private static boolean sameDay(long a, long b) {
        return dayKey(a).equals(dayKey(b));
    }

    private static String dayKey(long ts) {
        return new java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new java.util.Date(ts));
    }

    static String stepsSinceText(Context c) {
        try {
            long ts = PhoneAwareness.prefs(c).getLong(K_STEP_BASE_TS, 0L);
            if (ts <= 0L) {
                return null;
            }
            if (ts - PhoneText.startOfToday() < 5 * 60_000L) {
                return null;
            }
            return " (counting started at " + PhoneText.hhmm(ts) + ")";
        } catch (Throwable t) {
            return null;
        }
    }

    static List<String> smsToday(Context c) {
        if (c == null || !PhoneAwareness.hasSmsPermission(c)) {
            return null;
        }
        List<String> out = new ArrayList<>();
        android.database.Cursor cur = null;
        try {
            cur = c.getContentResolver().query(android.net.Uri.parse("content://sms/inbox"),
                    new String[]{"address", "body", "date"},
                    "date>=?", new String[]{String.valueOf(PhoneText.startOfToday())}, "date DESC");
            if (cur == null) {
                return out;
            }
            while (cur.moveToNext() && out.size() < 4) {
                String addr = cur.getString(0);
                String body = cur.getString(1);
                long ts = cur.getLong(2);

                String who = addr == null ? "unknown number" : addr.trim();
                if (who.length() > 4) {
                    who = "number ending " + who.substring(who.length() - 4);
                }
                out.add(PhoneText.hhmm(ts) + " " + who + ": " + PhoneText.shorten(body, 40));
            }
        } catch (Throwable ignored) {
        } finally {
            if (cur != null) {
                try {
                    cur.close();
                } catch (Throwable ignored) {
                }
            }
        }
        return out;
    }

    static List<String> calendarSoon(Context c) {
        if (!PhoneAwareness.hasCalendarPermission(c)) {
            return null;
        }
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
            if (cur == null) {
                return out;
            }
            while (cur.moveToNext() && out.size() < 5) {
                long b = cur.getLong(0);
                long e2 = cur.getLong(1);
                String title = cur.getString(2);
                boolean allDay = cur.getInt(3) == 1;
                StringBuilder sb = new StringBuilder();
                if (allDay) {
                    sb.append("all-day ");
                } else {
                    sb.append(PhoneText.hhmm(b)).append(" ");
                }
                sb.append(TextUtils.isEmpty(title) ? "(no title)" : PhoneText.shorten(title, 24));
                long mins = Math.max(0, (e2 - b) / 60000L);
                if (mins > 0) {
                    sb.append(" (").append(mins).append(" min)");
                }
                out.add(sb.toString());
            }
        } catch (Throwable ignored) {
        } finally {
            if (cur != null) {
                try {
                    cur.close();
                } catch (Throwable ignored) {
                }
            }
        }
        return out;
    }

    static List<String[]> usageToday(Context c) {
        if (!PhoneAwareness.hasUsageAccess(c)) {
            return null;
        }
        try {
            UsageStatsManager usm = (UsageStatsManager) c.getSystemService(Context.USAGE_STATS_SERVICE);
            if (usm == null) {
                return null;
            }
            Map<String, Long> byPkg = queryUsageMap(usm);
            List<Map.Entry<String, Long>> entries = new ArrayList<>(byPkg.entrySet());
            Collections.sort(entries, new Comparator<Map.Entry<String, Long>>() {
                @Override
                public int compare(Map.Entry<String, Long> a, Map.Entry<String, Long> b) {
                    return Long.compare(b.getValue(), a.getValue());
                }
            });
            List<String[]> out = new ArrayList<>();
            for (Map.Entry<String, Long> e : entries) {
                if (e.getValue() < 60000L) {
                    continue;
                }
                out.add(new String[]{PhoneAwareness.appLabel(c, e.getKey()), PhoneText.durationText(e.getValue())});
                if (out.size() >= 6) {
                    break;
                }
            }
            return out;
        } catch (Throwable t) {
            return new ArrayList<>();
        }
    }

    static long usageTotalToday(Context c) {
        if (!PhoneAwareness.hasUsageAccess(c)) {
            return -1L;
        }
        try {
            UsageStatsManager usm = (UsageStatsManager) c.getSystemService(Context.USAGE_STATS_SERVICE);
            if (usm == null) {
                return -1L;
            }
            long total = 0L;
            for (Long v : queryUsageMap(usm).values()) {
                total += v;
            }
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
            if (list == null) {
                return byPkg;
            }

            for (UsageStats u : list) {
                if (u == null) {
                    continue;
                }
                long t = u.getTotalTimeInForeground();
                if (t <= 0) {
                    continue;
                }
                Long old = byPkg.get(u.getPackageName());
                if (old == null || t > old) {
                    byPkg.put(u.getPackageName(), t);
                }
            }
        } catch (Throwable ignored) {
        }
        return byPkg;
    }
}