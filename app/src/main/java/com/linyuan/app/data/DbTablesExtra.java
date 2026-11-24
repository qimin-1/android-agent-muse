package com.linyuan.app.data;

import android.database.sqlite.SQLiteDatabase;

/** 后期版本新增的表与回填（r624 从 DbSchema 外提，DDL 逐字不变）。 */
final class DbTablesExtra {

    private DbTablesExtra() { }

    static void backfillConfirmedRounds(SQLiteDatabase db) {
        try {
            db.execSQL("UPDATE gm_members SET confirmed_round=1 WHERE id IN ("
                    + "  SELECT m.id FROM gm_members m"
                    + "  WHERE EXISTS ("
                    + "    SELECT 1 FROM gm_messages g"
                    + "    WHERE g.member_id = m.id AND g.room_id = m.room_id"
                    + "      AND g.is_thought = 0 AND (g.kind IS NULL OR g.kind='chat')"
                    + "      AND g.id = (SELECT MAX(g2.id) FROM gm_messages g2"
                    + "                   WHERE g2.member_id = m.id AND g2.room_id = m.room_id"
                    + "                     AND g2.is_thought = 0 AND (g2.kind IS NULL OR g2.kind='chat'))"
                    + "      AND g.content LIKE '%@@CONFIRM:1%'"
                    + "  ))");
        } catch (Exception e) {
            android.util.Log.w("VC_DB", "backfillConfirmedRounds 失败: " + e.getMessage());
        }
    }

    static void addColumnIfMissing(SQLiteDatabase db, String table, String column, String decl) {
        try {
            db.execSQL("ALTER TABLE " + table + " ADD COLUMN " + column + " " + decl);
        } catch (Exception e) {

        }
    }

    static void createUserDocsTable(SQLiteDatabase db) {
        try {
            db.execSQL("CREATE TABLE IF NOT EXISTS user_docs ("
                    + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                    + "title TEXT,"
                    + "content TEXT NOT NULL,"
                    + "source TEXT,"
                    + "created_at INTEGER NOT NULL)");
            db.execSQL("CREATE INDEX IF NOT EXISTS idx_user_docs_created ON user_docs(created_at)");
        } catch (Exception e) {
            android.util.Log.w("VC_DB", "createUserDocsTable 失败: " + e.getMessage());
        }
    }

    static void createTapScriptsTable(SQLiteDatabase db) {
        try {
            db.execSQL("CREATE TABLE IF NOT EXISTS tap_scripts ("
                    + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                    + "label TEXT NOT NULL,"
                    + "package_name TEXT,"
                    + "activity_name TEXT,"
                    + "screen_hint TEXT,"
                    + "x_percent REAL NOT NULL,"
                    + "y_percent REAL NOT NULL,"
                    + "step_index INTEGER DEFAULT 0,"
                    + "flow_name TEXT,"
                    + "description TEXT,"
                    + "created_at INTEGER NOT NULL,"
                    + "used_count INTEGER DEFAULT 0)");
            db.execSQL("CREATE INDEX IF NOT EXISTS idx_tap_scripts_pkg ON tap_scripts(package_name)");
            db.execSQL("CREATE INDEX IF NOT EXISTS idx_tap_scripts_flow ON tap_scripts(flow_name, step_index)");
        } catch (Exception e) {
            android.util.Log.w("VC_DB", "createTapScriptsTable 失败: " + e.getMessage());
        }
    }

    static void createPhoneAggregateTables(SQLiteDatabase db) {
        try {

            db.execSQL("CREATE TABLE IF NOT EXISTS phone_buckets ("
                    + "bucket_ts INTEGER NOT NULL,"
                    + "app TEXT NOT NULL,"
                    + "fg_ms INTEGER DEFAULT 0,"
                    + "switches INTEGER DEFAULT 0,"
                    + "clicks INTEGER DEFAULT 0,"
                    + "scrolls INTEGER DEFAULT 0,"
                    + "PRIMARY KEY(bucket_ts, app))");
            db.execSQL("CREATE INDEX IF NOT EXISTS idx_phone_buckets_ts ON phone_buckets(bucket_ts)");

            db.execSQL("CREATE TABLE IF NOT EXISTS phone_snapshots ("
                    + "bucket_ts INTEGER PRIMARY KEY,"
                    + "battery INTEGER,"
                    + "charging INTEGER DEFAULT 0,"
                    + "foreground TEXT,"
                    + "lat REAL,"
                    + "lon REAL,"
                    + "place TEXT)");

            db.execSQL("CREATE TABLE IF NOT EXISTS phone_calls ("
                    + "ts INTEGER PRIMARY KEY,"
                    + "name TEXT,"
                    + "number TEXT,"
                    + "type INTEGER,"
                    + "dur INTEGER DEFAULT 0)");

            db.execSQL("CREATE TABLE IF NOT EXISTS phone_days ("
                    + "day TEXT NOT NULL,"
                    + "app TEXT NOT NULL,"
                    + "fg_ms INTEGER DEFAULT 0,"
                    + "switches INTEGER DEFAULT 0,"
                    + "clicks INTEGER DEFAULT 0,"
                    + "scrolls INTEGER DEFAULT 0,"
                    + "PRIMARY KEY(day, app))");
        } catch (Exception e) {
            android.util.Log.w("VC_DB", "建手机感知聚合表失败: " + e.getMessage());
        }
    }

    static void createPhoneNotificationsTable(SQLiteDatabase db) {
        try {
            db.execSQL("CREATE TABLE IF NOT EXISTS phone_notifications ("
                    + "ts INTEGER NOT NULL,"
                    + "app TEXT,"
                    + "title TEXT,"
                    + "text TEXT,"
                    + "category TEXT,"
                    + "ongoing INTEGER DEFAULT 0,"
                    + "id INTEGER PRIMARY KEY AUTOINCREMENT)");
            db.execSQL("CREATE INDEX IF NOT EXISTS idx_phone_notif_ts ON phone_notifications(ts)");
        } catch (Exception e) {
            android.util.Log.w("VC_DB", "建 phone_notifications 失败: " + e.getMessage());
        }
    }

    static void createPhoneEventsTable(SQLiteDatabase db) {
        try {
            db.execSQL("CREATE TABLE IF NOT EXISTS phone_events ("
                    + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                    + "ts INTEGER NOT NULL,"
                    + "app TEXT,"
                    + "kind TEXT,"
                    + "detail TEXT)");
            db.execSQL("CREATE INDEX IF NOT EXISTS idx_phone_events_ts ON phone_events(ts)");
        } catch (Exception e) {
            android.util.Log.w("VC_DB", "建 phone_events 失败: " + e.getMessage());
        }
    }

    static void createGmInquiryTable(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS gm_inquiries ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "room_id INTEGER NOT NULL,"
                + "title TEXT,"
                + "items TEXT,"
                + "status TEXT DEFAULT 'pending',"
                + "created_at INTEGER NOT NULL)");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_gm_inquiries_room ON gm_inquiries(room_id, id)");
    }

    static void createScheduledTasksTable(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS scheduled_tasks ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "title TEXT,"
                + "prompt TEXT NOT NULL,"
                + "schedule_type INTEGER DEFAULT 1,"
                + "time_millis INTEGER DEFAULT 0,"
                + "day_of_week INTEGER DEFAULT 1,"
                + "conversation_start INTEGER DEFAULT 0,"
                + "enabled INTEGER DEFAULT 1,"
                + "last_run_at INTEGER DEFAULT 0,"
                + "run_count INTEGER DEFAULT 0,"
                + "fail_count INTEGER DEFAULT 0,"
                + "only_if_important INTEGER DEFAULT 0,"
                + "notify INTEGER DEFAULT 1,"

                + "model TEXT,"
                + "base_url TEXT,"
                + "api_key TEXT,"
                + "think_level INTEGER DEFAULT -1,"
                + "created_at INTEGER NOT NULL)");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_sched_enabled ON scheduled_tasks(enabled, id)");
    }

    static void createPerceptionTables(SQLiteDatabase db) {
        try {
            db.execSQL("CREATE TABLE IF NOT EXISTS perception_nodes ("
                    + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                    + "parent_id INTEGER DEFAULT 0,"
                    + "title TEXT NOT NULL,"
                    + "content TEXT DEFAULT '',"
                    + "created_at INTEGER NOT NULL,"
                    + "updated_at INTEGER NOT NULL)");
            db.execSQL("CREATE INDEX IF NOT EXISTS idx_perception_parent ON perception_nodes(parent_id)");

            db.execSQL("CREATE TABLE IF NOT EXISTS perception_archive ("
                    + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                    + "node_id INTEGER DEFAULT 0,"
                    + "parent_id INTEGER DEFAULT 0,"
                    + "path TEXT,"
                    + "title TEXT,"
                    + "content TEXT,"
                    + "subtree_json TEXT,"
                    + "deleted_at INTEGER NOT NULL)");
        } catch (Exception e) {
            android.util.Log.w("VC_DB", "建感知树表失败: " + e.getMessage());
        }
    }
}