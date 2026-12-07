package com.linyuan.app.data;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;


/**
 * 库模型与建表基类（r631 从 {@link AppDatabase} 拆出）。
 *
 * <p>这里只放两件事：**表/行的数据类型**（静态成员类）与**打开数据库时的建表、升级、自愈 DDL**。
 * 拆分后调用方写 {@code AppDatabase.GmRoom} 依然合法 —— Java 的成员类型与静态字段会被子类继承，
 * 所以公开 API 一个字都没变，只是这些类型的「家」搬到了基类。
 */
public abstract class DbModels extends SQLiteOpenHelper implements DbModelTypesGm {

    private static final String DB_NAME = "voice_companion.db";

    protected static final int DB_VERSION = 64;

    private static volatile int sFtsState = 0;

    protected android.content.Context dbContext;

    protected DbModels(Context context) {
        super(context, DB_NAME, null, DB_VERSION);
        this.dbContext = context.getApplicationContext();
    }

    boolean ftsReady() {
        int st = sFtsState;
        if (st != 0) return st == 1;
        synchronized (DbModels.class) {
            if (sFtsState != 0) return sFtsState == 1;
            boolean ok;
            try {
                Cursor c = getReadableDatabase().rawQuery(
                        "SELECT 1 FROM sqlite_master WHERE type='table' AND name='messages_fts'", null);
                ok = c.moveToFirst();
                c.close();
            } catch (Exception e) {
                ok = false;
            }
            sFtsState = ok ? 1 : 2;
            return ok;
        }
    }

    @Override
    public void onConfigure(SQLiteDatabase db) {
        super.onConfigure(db);

        try { db.enableWriteAheadLogging(); } catch (Exception ignored) {}

        try {
            int oldVersion = db.getVersion();
            if (oldVersion > 0 && oldVersion < DB_VERSION) {
                DbUpgradeBackup.backupBeforeUpgrade(db, DB_VERSION);
            }
        } catch (Exception e) {
            android.util.Log.w("VC_DB", "升级前备份数据库失败: " + e.getMessage());
        }
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        DbSchema.onCreate(db);
    }

    @Override
    public void onDowngrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        android.util.Log.w("VC_DB", AppDatabaseText.downgrade(oldVersion, newVersion));
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        DbSchema.onUpgrade(db, oldVersion, newVersion, dbContext);
    }

    void ensureUserDocsTable() {
        DbTablesExtra.createUserDocsTable(getWritableDatabase());
    }

    void ensureTapScriptsTable() {
        DbTablesExtra.createTapScriptsTable(getWritableDatabase());
    }

    void ensureGmPendingQuestionsTable() {
        try {
            getWritableDatabase().execSQL("CREATE TABLE IF NOT EXISTS gm_pending_questions ("
                    + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                    + "room_id INTEGER NOT NULL,"
                    + "member_id INTEGER NOT NULL,"
                    + "asker TEXT,"
                    + "question TEXT,"
                    + "options TEXT,"
                    + "multi INTEGER DEFAULT 0,"
                    + "status TEXT DEFAULT 'pending',"
                    + "created_at INTEGER NOT NULL)");
            getWritableDatabase().execSQL("CREATE INDEX IF NOT EXISTS idx_gm_pq_room ON gm_pending_questions(room_id, status)");
        } catch (Exception e) {
            android.util.Log.w("VC_DB", AppDatabaseText.ensurePendingQuestionsFailed(e.getMessage()));
        }
    }

    void ensureGmFeedbackTable() {
        try {
            getWritableDatabase().execSQL("CREATE TABLE IF NOT EXISTS gm_feedback ("
                    + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                    + "room_id INTEGER NOT NULL,"
                    + "member_id INTEGER NOT NULL,"
                    + "author TEXT,"
                    + "avatar TEXT,"
                    + "category TEXT DEFAULT 'issue',"
                    + "title TEXT,"
                    + "detail TEXT,"
                    + "context TEXT,"
                    + "status TEXT DEFAULT 'unread',"
                    + "created_at INTEGER NOT NULL)");
            getWritableDatabase().execSQL("CREATE INDEX IF NOT EXISTS idx_gm_fb_room ON gm_feedback(room_id, status)");
        } catch (Exception e) {
            android.util.Log.w("VC_DB", AppDatabaseText.ensureFeedbackFailed(e.getMessage()));
        }
    }

    void ensureAdminTables() {
        try {

            try { getWritableDatabase().execSQL("ALTER TABLE gm_members ADD COLUMN sort_order INTEGER DEFAULT 0"); } catch (Exception ignored) { }
            getWritableDatabase().execSQL("CREATE TABLE IF NOT EXISTS gm_admin_messages ("
                    + "id INTEGER PRIMARY KEY AUTOINCREMENT, room_id INTEGER NOT NULL,"
                    + "role TEXT, content TEXT, reasoning TEXT,"

                    + "read_by_user INTEGER DEFAULT 0, created_at INTEGER NOT NULL)");
            try { getWritableDatabase().execSQL("ALTER TABLE gm_admin_messages ADD COLUMN read_by_user INTEGER DEFAULT 0"); } catch (Exception ignored) { }

            try { getWritableDatabase().execSQL("ALTER TABLE gm_admin_messages ADD COLUMN tool_log TEXT"); } catch (Exception ignored) { }
            getWritableDatabase().execSQL("CREATE INDEX IF NOT EXISTS idx_gm_admin_room ON gm_admin_messages(room_id, id)");
            getWritableDatabase().execSQL("CREATE TABLE IF NOT EXISTS gm_admin_proposals ("
                    + "id INTEGER PRIMARY KEY AUTOINCREMENT, room_id INTEGER NOT NULL,"
                    + "kind TEXT, payload TEXT, summary TEXT,"
                    + "status TEXT DEFAULT 'pending', created_at INTEGER NOT NULL)");
            getWritableDatabase().execSQL("CREATE INDEX IF NOT EXISTS idx_gm_ap_room ON gm_admin_proposals(room_id, status)");
            getWritableDatabase().execSQL("CREATE TABLE IF NOT EXISTS gm_admin_config ("
                    + "room_id INTEGER PRIMARY KEY, base_url TEXT, api_key TEXT, model TEXT,"
                    + "context_limit INTEGER DEFAULT 0, think_level INTEGER DEFAULT -1,"

                    + "repeat_min_chars INTEGER DEFAULT 3000,"
                    + "repeat_len INTEGER DEFAULT 500,"
                    + "repeat_window INTEGER DEFAULT 2000,"
                    + "repeat_max INTEGER DEFAULT 3,"
                    + "tool_max_iter INTEGER DEFAULT 37,"
                    + "repeat_retry INTEGER DEFAULT 3)");

            for (String col : new String[]{
                    "repeat_min_chars INTEGER DEFAULT 3000",
                    "repeat_len INTEGER DEFAULT 500",
                    "repeat_window INTEGER DEFAULT 2000",
                    "repeat_max INTEGER DEFAULT 3",
                    "tool_max_iter INTEGER DEFAULT 37",
                    "repeat_retry INTEGER DEFAULT 3"}) {
                try { getWritableDatabase().execSQL("ALTER TABLE gm_admin_config ADD COLUMN " + col); }
                catch (Exception ignored) { }
            }

            getWritableDatabase().execSQL("CREATE TABLE IF NOT EXISTS gm_anomalies ("
                    + "id INTEGER PRIMARY KEY AUTOINCREMENT, room_id INTEGER NOT NULL,"
                    + "round INTEGER DEFAULT 0, member_id INTEGER DEFAULT 0, member_name TEXT,"
                    + "kind TEXT, detail TEXT, sample TEXT, created_at INTEGER NOT NULL)");
            getWritableDatabase().execSQL(
                    "CREATE INDEX IF NOT EXISTS idx_gm_anomaly_room ON gm_anomalies(room_id, id)");
        } catch (Exception e) {
            android.util.Log.w("VC_DB", AppDatabaseText.ensureAdminFailed(e.getMessage()));
        }
    }

    void ensureScheduledTasksTable() {
        try { DbTablesExtra.createScheduledTasksTable(getWritableDatabase()); } catch (Exception ignored) { }
    }
}
