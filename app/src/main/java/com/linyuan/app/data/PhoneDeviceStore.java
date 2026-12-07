package com.linyuan.app.data;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.linyuan.app.core.SecretBox;

import java.util.ArrayList;
import java.util.List;

/** phone_snapshots / phone_calls / phone_notifications 的读写（V3-017 从 PhoneStore 外提）。 */
final class PhoneDeviceStore {

    private PhoneDeviceStore() { }

    static void insertPhoneSnapshot(AppDatabase db, long bucketTs, int battery, int charging, String foreground,
                                    Double lat, Double lon, String place) {
        try {
            ContentValues v = new ContentValues();
            v.put("bucket_ts", bucketTs);
            if (battery >= 0) {
                v.put("battery", battery);
            }
            v.put("charging", charging);
            if (foreground != null) {
                v.put("foreground", foreground);
            }
            if (lat != null) {
                v.put("lat", lat);
            }
            if (lon != null) {
                v.put("lon", lon);
            }
            if (place != null) {
                v.put("place", place);
            }
            db.getWritableDatabase().insertWithOnConflict("phone_snapshots", null, v,
                    SQLiteDatabase.CONFLICT_REPLACE);
        } catch (Exception e) {
            android.util.Log.w("VC_DB", PhoneStoreText.writeSnapshotsFailed(e.getMessage()));
        }
    }

    static List<AppDatabase.PhoneSnapshot> listPhoneSnapshots(AppDatabase db, long fromTs, long toTs, int limit) {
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
            if (c != null) {
                try {
                    c.close();
                } catch (Exception ignored) {
                    // 关闭失败不影响结果
                }
            }
        }
        return out;
    }

    static void insertPhoneCall(AppDatabase db, long ts, String name, String number, int type, long dur) {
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

    static List<AppDatabase.PhoneCall> listPhoneCalls(AppDatabase db, long fromTs, int limit) {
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
            if (c != null) {
                try {
                    c.close();
                } catch (Exception ignored) {
                    // 关闭失败不影响结果
                }
            }
        }
        return out;
    }

    static void insertPhoneNotification(AppDatabase db, long ts, String app, String title, String text,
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

    static List<AppDatabase.PhoneNotification> listPhoneNotifications(AppDatabase db, long fromTs, int limit) {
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
            if (c != null) {
                try {
                    c.close();
                } catch (Exception ignored) {
                    // 关闭失败不影响结果
                }
            }
        }
        return out;
    }
}
