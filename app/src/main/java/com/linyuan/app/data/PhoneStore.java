package com.linyuan.app.data;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.linyuan.app.core.SecretBox;

import java.util.ArrayList;
import java.util.List;

/** phone_* 六张表的读写：事件、使用时长桶、日汇总、快照、通话、通知。 */
final class PhoneStore {

    private final AppDatabase db;

    PhoneStore(AppDatabase db) {
        this.db = db;
    }

    void insertPhoneEvent(long ts, String app, String kind, String detail) {
        try {
            ContentValues v = new ContentValues();
            v.put("ts", ts);
            v.put("app", app);
            v.put("kind", kind);
            v.put("detail", detail == null ? "" : detail);
            db.getWritableDatabase().insert("phone_events", null, v);
        } catch (Exception e) {
            android.util.Log.w("VC_DB", PhoneStoreText.writeEventsFailed(e.getMessage()));
        }
    }

    void prunePhoneEvents(int keep) {
        pruneTable("phone_events", keep);
    }

    List<AppDatabase.PhoneEvent> listRecentPhoneEvents(int limit) {
        List<AppDatabase.PhoneEvent> out = new ArrayList<>();
        Cursor c = null;
        try {
            c = db.getReadableDatabase().rawQuery(
                    "SELECT ts, app, kind, detail FROM phone_events ORDER BY id DESC LIMIT " + Math.max(1, limit),
                    null);
            while (c.moveToNext()) {
                AppDatabase.PhoneEvent e = new AppDatabase.PhoneEvent();
                e.ts = c.getLong(0);
                e.app = c.getString(1);
                e.kind = c.getString(2);
                e.detail = SecretBox.open(db.context(), c.getString(3));
                out.add(e);
            }
        } catch (Exception ignored) {
        } finally {
            if (c != null) c.close();
        }
        return out;
    }

    int[] countPhoneEventsToday() {
        int[] out = new int[3];
        Cursor c = null;
        try {
            java.util.Calendar cal = java.util.Calendar.getInstance();
            cal.set(java.util.Calendar.HOUR_OF_DAY, 0);
            cal.set(java.util.Calendar.MINUTE, 0);
            cal.set(java.util.Calendar.SECOND, 0);
            cal.set(java.util.Calendar.MILLISECOND, 0);
            c = db.getReadableDatabase().rawQuery(
                    "SELECT kind, COUNT(*) FROM phone_events WHERE ts>=? GROUP BY kind",
                    new String[]{String.valueOf(cal.getTimeInMillis())});
            while (c.moveToNext()) {
                String k = c.getString(0);
                int n = c.getInt(1);
                if ("switch".equals(k)) out[0] = n;
                else if ("click".equals(k)) out[1] = n;
                else if ("scroll".equals(k)) out[2] = n;
            }
        } catch (Exception e) {
            return null;
        } finally {
            if (c != null) c.close();
        }
        return out;
    }

    void clearPhoneEvents() {
        try {
            db.getWritableDatabase().execSQL("DELETE FROM phone_events");
        } catch (Exception ignored) { }
    }

    int countPhoneEvents() {
        Cursor c = null;
        try {
            c = db.getReadableDatabase().rawQuery("SELECT COUNT(*) FROM phone_events", null);
            return c.moveToFirst() ? c.getInt(0) : 0;
        } catch (Exception e) {
            return 0;
        } finally {
            if (c != null) c.close();
        }
    }

    void upsertPhoneBucket(long bucketTs, String app, long fgMs, long sw, long cl, long sc) {
        final String name = (app == null || app.trim().isEmpty()) ? PhoneStoreText.unknownApp() : app.trim();
        try {
            SQLiteDatabase wdb = db.getWritableDatabase();
            wdb.beginTransaction();
            try {
                Cursor c = wdb.rawQuery("SELECT 1 FROM phone_buckets WHERE bucket_ts=? AND app=? LIMIT 1",
                        new String[]{String.valueOf(bucketTs), name});
                boolean exists = c.moveToFirst();
                c.close();
                if (exists) {
                    wdb.execSQL("UPDATE phone_buckets SET fg_ms=fg_ms+?, switches=switches+?,"
                                    + " clicks=clicks+?, scrolls=scrolls+? WHERE bucket_ts=? AND app=?",
                            new Object[]{Long.valueOf(fgMs), Long.valueOf(sw), Long.valueOf(cl),
                                    Long.valueOf(sc), Long.valueOf(bucketTs), name});
                } else {
                    ContentValues v = new ContentValues();
                    v.put("bucket_ts", bucketTs);
                    v.put("app", name);
                    v.put("fg_ms", fgMs);
                    v.put("switches", sw);
                    v.put("clicks", cl);
                    v.put("scrolls", sc);
                    wdb.insert("phone_buckets", null, v);
                }
                wdb.setTransactionSuccessful();
            } finally {
                wdb.endTransaction();
            }
        } catch (Exception e) {
            android.util.Log.w("VC_DB", PhoneStoreText.writeBucketsFailed(e.getMessage()));
        }
    }

    void insertPhoneSnapshot(long bucketTs, int battery, int charging, String foreground,
                                    Double lat, Double lon, String place) {
        try {
            ContentValues v = new ContentValues();
            v.put("bucket_ts", bucketTs);
            if (battery >= 0) v.put("battery", battery);
            v.put("charging", charging);
            if (foreground != null) v.put("foreground", foreground);
            if (lat != null) v.put("lat", lat);
            if (lon != null) v.put("lon", lon);
            if (place != null) v.put("place", place);
            db.getWritableDatabase().insertWithOnConflict("phone_snapshots", null, v,
                    SQLiteDatabase.CONFLICT_REPLACE);
        } catch (Exception e) {
            android.util.Log.w("VC_DB", PhoneStoreText.writeSnapshotsFailed(e.getMessage()));
        }
    }

    String latestPhonePlace() {
        Cursor c = null;
        try {
            long since = System.currentTimeMillis() - 12L * 3600L * 1000L;
            c = db.getReadableDatabase().rawQuery(
                    "SELECT place FROM phone_snapshots WHERE place IS NOT NULL AND place<>'' AND bucket_ts>=?"
                            + " ORDER BY bucket_ts DESC LIMIT 1",
                    new String[]{String.valueOf(since)});
            if (c.moveToFirst()) return SecretBox.open(db.context(), c.getString(0));
        } catch (Exception ignored) {
        } finally {
            if (c != null) try { c.close(); } catch (Exception ignored) { }
        }
        return null;
    }

    double[] latestPhoneCoords() {
        Cursor c = null;
        try {
            long since = System.currentTimeMillis() - 12L * 3600L * 1000L;
            c = db.getReadableDatabase().rawQuery(
                    "SELECT lat, lon FROM phone_snapshots WHERE lat IS NOT NULL AND bucket_ts>=?"
                            + " ORDER BY bucket_ts DESC LIMIT 1",
                    new String[]{String.valueOf(since)});
            if (c.moveToFirst()) return new double[]{c.getDouble(0), c.getDouble(1)};
        } catch (Exception ignored) {
        } finally {
            if (c != null) try { c.close(); } catch (Exception ignored) { }
        }
        return null;
    }

    List<AppDatabase.PhoneBucketCell> listPhoneBuckets(long fromTs, long toTs, int limit) {
        List<AppDatabase.PhoneBucketCell> out = new ArrayList<>();
        Cursor c = null;
        try {
            c = db.getReadableDatabase().rawQuery(
                    "SELECT bucket_ts, app, fg_ms, switches, clicks, scrolls FROM phone_buckets"
                            + " WHERE bucket_ts>=? AND bucket_ts<?"
                            + " ORDER BY bucket_ts DESC, fg_ms DESC LIMIT " + Math.max(1, limit),
                    new String[]{String.valueOf(fromTs), String.valueOf(toTs)});
            while (c.moveToNext()) out.add(bucketCellOf(c));
        } catch (Exception e) {
            android.util.Log.w("VC_DB", PhoneStoreText.readBucketsFailed(e.getMessage()));
        } finally {
            if (c != null) try { c.close(); } catch (Exception ignored) { }
        }
        return out;
    }

    List<AppDatabase.PhoneBucketCell> aggregatePhoneBuckets(long fromTs, long toTs, long chunkMs,
                                                       String appFilter, int limit) {
        List<AppDatabase.PhoneBucketCell> out = new ArrayList<>();
        Cursor c = null;
        long chunk = Math.max(chunkMs, 60000L);
        try {
            String where = "bucket_ts>=? AND bucket_ts<?";
            List<String> args = new ArrayList<>();
            args.add(String.valueOf(fromTs));
            args.add(String.valueOf(toTs));
            if (appFilter != null && !appFilter.trim().isEmpty()) {
                where += " AND app LIKE ?";
                args.add("%" + appFilter.trim() + "%");
            }

            c = db.getReadableDatabase().rawQuery(
                    "SELECT (bucket_ts/" + chunk + ")*" + chunk + " AS ch, app,"
                            + " SUM(fg_ms), SUM(switches), SUM(clicks), SUM(scrolls)"
                            + " FROM phone_buckets WHERE " + where
                            + " GROUP BY ch, app ORDER BY ch DESC, SUM(fg_ms) DESC LIMIT " + Math.max(1, limit),
                    args.toArray(new String[0]));
            while (c.moveToNext()) {
                AppDatabase.PhoneBucketCell cell = new AppDatabase.PhoneBucketCell();
                cell.bucketTs = c.getLong(0);
                cell.app = c.getString(1);
                cell.fgMs = c.getLong(2);
                cell.switches = c.getInt(3);
                cell.clicks = c.getInt(4);
                cell.scrolls = c.getInt(5);
                out.add(cell);
            }
        } catch (Exception e) {
            android.util.Log.w("VC_DB", PhoneStoreText.aggregateBucketsFailed(e.getMessage()));
        } finally {
            if (c != null) try { c.close(); } catch (Exception ignored) { }
        }
        return out;
    }

    List<AppDatabase.PhoneAppTotal> phoneAppTotals(long fromTs, long toTs, String appFilter) {
        java.util.LinkedHashMap<String, long[]> agg = new java.util.LinkedHashMap<>();
        String filter = (appFilter == null || appFilter.trim().isEmpty()) ? null : "%" + appFilter.trim() + "%";
        long bucketFrom = Math.max(fromTs, System.currentTimeMillis() - 7L * 24L * 3600L * 1000L);
        try {
            aggregateBuckets(agg, bucketFrom, toTs, filter);
            if (fromTs < bucketFrom) {
                aggregateDays(agg, fromTs, bucketFrom, filter);
            }
        } catch (Exception e) {
            android.util.Log.w("VC_DB", PhoneStoreText.appTotalsFailed(e.getMessage()));
        }
        return toTotals(agg);
    }

    /** 近 7 天的 15 分钟桶。 */
    private void aggregateBuckets(java.util.LinkedHashMap<String, long[]> agg,
                                  long bucketFrom, long toTs, String filter) {
        Cursor c = null;
        try {
            String where = "bucket_ts>=? AND bucket_ts<?";
            List<String> args = new ArrayList<>();
            args.add(String.valueOf(bucketFrom));
            args.add(String.valueOf(toTs));
            if (filter != null) { where += " AND app LIKE ?"; args.add(filter); }
            c = db.getReadableDatabase().rawQuery(
                    "SELECT app, SUM(fg_ms), SUM(switches), SUM(clicks), SUM(scrolls)"
                            + " FROM phone_buckets WHERE " + where + " GROUP BY app",
                    args.toArray(new String[0]));
            while (c.moveToNext()) {
                addTotal(agg, c.getString(0), c.getLong(1), c.getInt(2), c.getInt(3), c.getInt(4));
            }
        } finally {
            if (c != null) try { c.close(); } catch (Exception ignored) { }
        }
    }

    /** 超出 7 天窗口的部分读按天归档表。 */
    private void aggregateDays(java.util.LinkedHashMap<String, long[]> agg,
                               long fromTs, long bucketFrom, String filter) {
        Cursor c = null;
        try {
            java.text.SimpleDateFormat df = new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US);
            String dFrom = df.format(new java.util.Date(fromTs));
            String dTo = df.format(new java.util.Date(bucketFrom));
            String w2 = "day>=? AND day<?";
            List<String> a2 = new ArrayList<>();
            a2.add(dFrom);
            a2.add(dTo);
            if (filter != null) { w2 += " AND app LIKE ?"; a2.add(filter); }
            c = db.getReadableDatabase().rawQuery(
                    "SELECT app, SUM(fg_ms), SUM(switches), SUM(clicks), SUM(scrolls)"
                            + " FROM phone_days WHERE " + w2 + " GROUP BY app",
                    a2.toArray(new String[0]));
            while (c.moveToNext()) {
                addTotal(agg, c.getString(0), c.getLong(1), c.getInt(2), c.getInt(3), c.getInt(4));
            }
        } finally {
            if (c != null) try { c.close(); } catch (Exception ignored) { }
        }
    }

    /** 合计按前台时长倒序，最多 30 个。 */
    private static List<AppDatabase.PhoneAppTotal> toTotals(java.util.LinkedHashMap<String, long[]> agg) {
        List<AppDatabase.PhoneAppTotal> out = new ArrayList<>();
        for (java.util.Map.Entry<String, long[]> e : agg.entrySet()) {
            AppDatabase.PhoneAppTotal t = new AppDatabase.PhoneAppTotal();
            t.app = e.getKey();
            t.fgMs = e.getValue()[0];
            t.switches = (int) e.getValue()[1];
            t.clicks = (int) e.getValue()[2];
            t.scrolls = (int) e.getValue()[3];
            out.add(t);
        }
        java.util.Collections.sort(out, new java.util.Comparator<AppDatabase.PhoneAppTotal>() {
            @Override public int compare(AppDatabase.PhoneAppTotal a, AppDatabase.PhoneAppTotal b) {
                return Long.compare(b.fgMs, a.fgMs);
            }
        });
        if (out.size() > 30) return new ArrayList<>(out.subList(0, 30));
        return out;
    }

    private static void addTotal(java.util.LinkedHashMap<String, long[]> agg, String app,
                                long fgMs, long sw, long cl, long sc) {
        String key = (app == null || app.trim().isEmpty()) ? PhoneStoreText.unknownApp() : app;
        long[] v = agg.get(key);
        if (v == null) { v = new long[4]; agg.put(key, v); }
        v[0] += fgMs; v[1] += sw; v[2] += cl; v[3] += sc;
    }

    private static AppDatabase.PhoneBucketCell bucketCellOf(Cursor c) {
        AppDatabase.PhoneBucketCell cell = new AppDatabase.PhoneBucketCell();
        cell.bucketTs = c.getLong(0);
        cell.app = c.getString(1);
        cell.fgMs = c.getLong(2);
        cell.switches = c.getInt(3);
        cell.clicks = c.getInt(4);
        cell.scrolls = c.getInt(5);
        return cell;
    }

    List<AppDatabase.PhoneSnapshot> listPhoneSnapshots(long fromTs, long toTs, int limit) {
        List<AppDatabase.PhoneSnapshot> out = new ArrayList<>();
        Cursor c = null;
        try {
            c = db.getReadableDatabase().rawQuery(
                    "SELECT bucket_ts, battery, charging, foreground, lat, lon, place FROM phone_snapshots"
                            + " WHERE bucket_ts>=? AND bucket_ts<? ORDER BY bucket_ts DESC LIMIT " + Math.max(1, limit),
                    new String[]{String.valueOf(fromTs), String.valueOf(toTs)});
            while (c.moveToNext()) {
                AppDatabase.PhoneSnapshot s = new AppDatabase.PhoneSnapshot();
                s.ts = c.getLong(0);
                s.battery = c.isNull(1) ? -1 : c.getInt(1);
                s.charging = c.getInt(2);
                s.foreground = c.getString(3);
                s.lat = c.isNull(4) ? 0 : c.getDouble(4);
                s.lon = c.isNull(5) ? 0 : c.getDouble(5);

                s.place = SecretBox.open(db.context(), c.getString(6));
                out.add(s);
            }
        } catch (Exception e) {
            android.util.Log.w("VC_DB", PhoneStoreText.readSnapshotsFailed(e.getMessage()));
        } finally {
            if (c != null) try { c.close(); } catch (Exception ignored) { }
        }
        return out;
    }

    void insertPhoneCall(long ts, String name, String number, int type, long dur) {
        try {
            ContentValues v = new ContentValues();
            v.put("ts", ts);
            v.put("name", name);
            v.put("number", number);
            v.put("type", type);
            v.put("dur", dur);
            db.getWritableDatabase().insertWithOnConflict("phone_calls", null, v,
                    SQLiteDatabase.CONFLICT_IGNORE);
        } catch (Exception e) {
            android.util.Log.w("VC_DB", PhoneStoreText.writeCallsFailed(e.getMessage()));
        }
    }

    List<AppDatabase.PhoneCall> listPhoneCalls(long fromTs, int limit) {
        List<AppDatabase.PhoneCall> out = new ArrayList<>();
        Cursor c = null;
        try {
            c = db.getReadableDatabase().rawQuery(
                    "SELECT ts, name, number, type, dur FROM phone_calls WHERE ts>=?"
                            + " ORDER BY ts DESC LIMIT " + Math.max(1, limit),
                    new String[]{String.valueOf(fromTs)});
            while (c.moveToNext()) {
                AppDatabase.PhoneCall cl = new AppDatabase.PhoneCall();
                cl.ts = c.getLong(0);
                cl.name = SecretBox.open(db.context(), c.getString(1));
                cl.number = SecretBox.open(db.context(), c.getString(2));
                cl.type = c.getInt(3);
                cl.dur = c.getLong(4);
                out.add(cl);
            }
        } catch (Exception e) {
            android.util.Log.w("VC_DB", PhoneStoreText.readCallsFailed(e.getMessage()));
        } finally {
            if (c != null) try { c.close(); } catch (Exception ignored) { }
        }
        return out;
    }

    void rollupAndPrunePhone(long bucketsKeepMs, long daysKeepMs, long callsKeepMs,
                                    long notifKeepMs, int keepEvents, int notifMaxRows) {
        try {
            long now = System.currentTimeMillis();
            long bucketCut = now - Math.max(bucketsKeepMs, 3600000L);
            java.text.SimpleDateFormat df = new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US);
            SQLiteDatabase wdb = db.getWritableDatabase();
            wdb.beginTransaction();
            try {

                rollupBucketsIntoDays(wdb, df, bucketCut);
                prunePhoneTables(wdb, df, now, daysKeepMs, callsKeepMs, notifKeepMs, keepEvents, notifMaxRows);
                wdb.setTransactionSuccessful();
            } finally {
                wdb.endTransaction();
            }
        } catch (Exception e) {
            android.util.Log.w("VC_DB", PhoneStoreText.rollupFailed(e.getMessage()));
        }
    }

    /** 把早于 bucketCut 的 15 分钟桶按「天 + 应用」并进 phone_days，然后删掉这些桶。 */
    private void rollupBucketsIntoDays(SQLiteDatabase wdb, java.text.SimpleDateFormat df, long bucketCut) {
        java.util.LinkedHashMap<String, long[]> agg = new java.util.LinkedHashMap<>();
        Cursor c = wdb.rawQuery("SELECT bucket_ts, app, fg_ms, switches, clicks, scrolls"
                + " FROM phone_buckets WHERE bucket_ts<?", new String[]{String.valueOf(bucketCut)});
        while (c.moveToNext()) {
            String day = df.format(new java.util.Date(c.getLong(0)));
            String app = c.getString(1);
            String key = day + "" + (app == null ? PhoneStoreText.unknownApp() : app);
            long[] v = agg.get(key);
            if (v == null) { v = new long[4]; agg.put(key, v); }
            v[0] += c.getLong(2); v[1] += c.getInt(3); v[2] += c.getInt(4); v[3] += c.getInt(5);
        }
        c.close();
        for (java.util.Map.Entry<String, long[]> e : agg.entrySet()) {
            int cut = e.getKey().indexOf('');
            String day = e.getKey().substring(0, cut);
            String app = e.getKey().substring(cut + 1);
            long[] v = e.getValue();
            Cursor ex = wdb.rawQuery("SELECT 1 FROM phone_days WHERE day=? AND app=? LIMIT 1",
                    new String[]{day, app});
            boolean has = ex.moveToFirst();
            ex.close();
            if (has) {
                wdb.execSQL("UPDATE phone_days SET fg_ms=fg_ms+?, switches=switches+?,"
                                + " clicks=clicks+?, scrolls=scrolls+? WHERE day=? AND app=?",
                        new Object[]{Long.valueOf(v[0]), Long.valueOf(v[1]), Long.valueOf(v[2]),
                                Long.valueOf(v[3]), day, app});
            } else {
                ContentValues cv = new ContentValues();
                cv.put("day", day);
                cv.put("app", app);
                cv.put("fg_ms", v[0]);
                cv.put("switches", v[1]);
                cv.put("clicks", v[2]);
                cv.put("scrolls", v[3]);
                wdb.insert("phone_days", null, cv);
            }
        }
        wdb.delete("phone_buckets", "bucket_ts<?", new String[]{String.valueOf(bucketCut)});
    }

    /** 按各自保留期清理五张表（events / notifications 按条数留）。 */
    private void prunePhoneTables(SQLiteDatabase wdb, java.text.SimpleDateFormat df, long now,
                                  long daysKeepMs, long callsKeepMs, long notifKeepMs,
                                  int keepEvents, int notifMaxRows) {
        wdb.delete("phone_days", "day<?", new String[]{df.format(new java.util.Date(now - Math.max(daysKeepMs, 86400000L)))});
        wdb.delete("phone_calls", "ts<?", new String[]{String.valueOf(now - Math.max(callsKeepMs, 86400000L))});
        wdb.delete("phone_snapshots", "bucket_ts<?", new String[]{String.valueOf(now - Math.max(daysKeepMs, 86400000L))});
        wdb.execSQL("DELETE FROM phone_events WHERE id NOT IN"
                + " (SELECT id FROM phone_events ORDER BY id DESC LIMIT " + Math.max(1, keepEvents) + ")");

        wdb.delete("phone_notifications", "ts<?",
                new String[]{String.valueOf(now - Math.max(notifKeepMs, 86400000L))});
        wdb.execSQL("DELETE FROM phone_notifications WHERE id NOT IN"
                + " (SELECT id FROM phone_notifications ORDER BY id DESC LIMIT " + Math.max(1, notifMaxRows) + ")");
    }

    int countPhoneAwarenessRows() {
        int n = 0;
        Cursor c = null;
        try {
            String[] tabs = {"phone_events", "phone_buckets", "phone_days", "phone_snapshots",
                    "phone_calls", "phone_notifications"};
            for (String t : tabs) {
                c = db.getReadableDatabase().rawQuery("SELECT COUNT(*) FROM " + t, null);
                if (c.moveToFirst()) n += c.getInt(0);
                c.close();
                c = null;
            }
        } catch (Exception ignored) {
        } finally {
            if (c != null) try { c.close(); } catch (Exception ignored) { }
        }
        return n;
    }

    void clearPhoneAwareness() {
        try {
            SQLiteDatabase wdb = db.getWritableDatabase();
            wdb.beginTransaction();
            try {
                for (String t : new String[]{"phone_events", "phone_buckets", "phone_days",
                        "phone_snapshots", "phone_calls", "phone_notifications"}) {
                    wdb.execSQL("DELETE FROM " + t);
                }
                wdb.setTransactionSuccessful();
            } finally {
                wdb.endTransaction();
            }
        } catch (Exception e) {
            android.util.Log.w("VC_DB", PhoneStoreText.clearFailed(e.getMessage()));
        }
    }

    void insertPhoneNotification(long ts, String app, String title, String text,
                                        String category, boolean ongoing) {
        try {
            ContentValues v = new ContentValues();
            v.put("ts", ts);
            v.put("app", app);
            v.put("title", title);
            v.put("text", text);
            v.put("category", category);
            v.put("ongoing", ongoing ? 1 : 0);
            db.getWritableDatabase().insert("phone_notifications", null, v);
        } catch (Exception e) {
            android.util.Log.w("VC_DB", PhoneStoreText.writeNotificationsFailed(e.getMessage()));
        }
    }

    List<AppDatabase.PhoneNotification> listPhoneNotifications(long fromTs, int limit) {
        List<AppDatabase.PhoneNotification> out = new ArrayList<>();
        Cursor c = null;
        try {
            c = db.getReadableDatabase().rawQuery(
                    "SELECT ts, app, title, text, category, ongoing FROM phone_notifications"
                            + " WHERE ts>=? ORDER BY ts DESC LIMIT " + Math.max(1, limit),
                    new String[]{String.valueOf(fromTs)});
            while (c.moveToNext()) {
                AppDatabase.PhoneNotification n = new AppDatabase.PhoneNotification();
                n.ts = c.getLong(0);
                n.app = c.getString(1);
                n.title = SecretBox.open(db.context(), c.getString(2));
                n.text = SecretBox.open(db.context(), c.getString(3));
                n.category = c.getString(4);
                n.ongoing = c.getInt(5) == 1;
                out.add(n);
            }
        } catch (Exception e) {
            android.util.Log.w("VC_DB", PhoneStoreText.readNotificationsFailed(e.getMessage()));
        } finally {
            if (c != null) try { c.close(); } catch (Exception ignored) { }
        }
        return out;
    }

    void prunePhoneNotifications(int keep) {
        pruneTable("phone_notifications", keep);
    }

    private void pruneTable(String table, int keep) {
        try {
            db.getWritableDatabase().execSQL("DELETE FROM " + table + " WHERE id NOT IN "
                    + "(SELECT id FROM " + table + " ORDER BY id DESC LIMIT " + Math.max(1, keep) + ")");
        } catch (Exception ignored) { }
    }

}
