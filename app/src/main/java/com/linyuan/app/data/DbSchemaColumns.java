package com.linyuan.app.data;

import android.database.sqlite.SQLiteDatabase;

/** v26..v43 列迁移块（V3-016 从 DbSchema 外提，SQL 与执行顺序逐字不变）。 */
final class DbSchemaColumns {

    private DbSchemaColumns() { }

/** v42..v55 的列/表迁移块（保持原有执行顺序）。 */
    static void applyV42ToV55Columns(SQLiteDatabase db, int oldVersion) {
        applyV26ToV32Columns(db, oldVersion);
        applyV33ToV37Columns(db, oldVersion);
        applyV38ToV42Columns(db, oldVersion);
    }

    /** v26..v32：导出列、旧表清理与思考/语言模式迁移。 */
    private static void applyV26ToV32Columns(SQLiteDatabase db, int oldVersion) {
        if (oldVersion < 26) {

            try { db.execSQL("ALTER TABLE gm_rooms ADD COLUMN export_state TEXT DEFAULT 'idle'"); } catch (Exception ignored) { }
            try { db.execSQL("ALTER TABLE gm_rooms ADD COLUMN export_note TEXT"); } catch (Exception ignored) { }
        }
        if (oldVersion < 31) {

            try { db.execSQL("DROP TABLE IF EXISTS gm_role_memory"); } catch (Exception ignored) { }
        }
        if (oldVersion < 32) {

            try {
                db.execSQL("UPDATE gm_members SET think_level = CASE think_level"
                        + " WHEN 1 THEN 2 WHEN 2 THEN 4 ELSE think_level END");
            } catch (Exception e) {
                android.util.Log.w("VC_DB", "v32 思考档位迁移失败: " + e.getMessage());
            }

            try {
                db.execSQL("UPDATE gm_rooms SET lang_mode=3 WHERE lang_mode=1");
            } catch (Exception e) {
                android.util.Log.w("VC_DB", "v32 语言模式迁移失败: " + e.getMessage());
            }
        }
    }

    /** v33..v37：模型列、目标模式/发言间隔默认值、假提问清理与管理员两表。 */
    private static void applyV33ToV37Columns(SQLiteDatabase db, int oldVersion) {
        if (oldVersion < 33) {

            try { db.execSQL("ALTER TABLE messages ADD COLUMN model TEXT"); }
            catch (Exception e) { android.util.Log.w("VC_DB", "v33 加 model 列失败: " + e.getMessage()); }
        }
        if (oldVersion < 34) {

            try { db.execSQL("UPDATE gm_rooms SET goal_mode=1"); }
            catch (Exception e) { android.util.Log.w("VC_DB", "v34 默认开启目标模式失败: " + e.getMessage()); }
        }
        if (oldVersion < 35) {

            try { db.execSQL("UPDATE gm_rooms SET speak_interval_max_sec=120 WHERE speak_interval_max_sec<=0"); }
            catch (Exception e) { android.util.Log.w("VC_DB", "v35 发言间隔默认值迁移失败: " + e.getMessage()); }
        }
        applyV36ToV37Columns(db, oldVersion);
    }

    /** v36..v37：假提问清理、成员排序列与管理员两表。 */
    private static void applyV36ToV37Columns(SQLiteDatabase db, int oldVersion) {
        if (oldVersion < 36) {

            try {
                int n = db.delete("gm_pending_questions", "status='pending'", null);
                if (n > 0) {
                    android.util.Log.w("VC_DB", "v36：清理 " + n + " 条旧文本解析遗留的假提问"
                            + "（它们永远不会被回答，会一直挂在待答列表里）");
                }
            } catch (Exception e) {
                android.util.Log.w("VC_DB", "v36 清理假提问失败: " + e.getMessage());
            }
        }
        if (oldVersion < 37) {

            try { db.execSQL("ALTER TABLE gm_members ADD COLUMN sort_order INTEGER DEFAULT 0"); }
            catch (Exception ignored) { }

            try {
                db.execSQL("CREATE TABLE IF NOT EXISTS gm_admin_messages ("
                        + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                        + "room_id INTEGER NOT NULL,"
                        + "role TEXT,"
                        + "content TEXT,"
                        + "reasoning TEXT,"
                        + "created_at INTEGER NOT NULL)");
                db.execSQL("CREATE INDEX IF NOT EXISTS idx_gm_admin_room ON gm_admin_messages(room_id, id)");
            } catch (Exception ignored) { }

            try {
                db.execSQL("CREATE TABLE IF NOT EXISTS gm_admin_proposals ("
                        + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                        + "room_id INTEGER NOT NULL,"
                        + "kind TEXT,"
                        + "payload TEXT,"
                        + "summary TEXT,"
                        + "status TEXT DEFAULT 'pending',"
                        + "created_at INTEGER NOT NULL)");
                db.execSQL("CREATE INDEX IF NOT EXISTS idx_gm_ap_room ON gm_admin_proposals(room_id, status)");
            } catch (Exception ignored) { }
        }
    }

    /** v38..v42：管理员配置/异常表与后续列（顺序不变）。 */
    private static void applyV38ToV42Columns(SQLiteDatabase db, int oldVersion) {
        if (oldVersion < 38) {

            try { db.execSQL("ALTER TABLE gm_admin_messages ADD COLUMN tool_log TEXT"); }
            catch (Exception ignored) { }
            try {
                db.execSQL("CREATE TABLE IF NOT EXISTS gm_admin_config ("
                        + "room_id INTEGER PRIMARY KEY,"
                        + "base_url TEXT,"
                        + "api_key TEXT,"
                        + "model TEXT,"
                        + "context_limit INTEGER DEFAULT 0,"
                        + "think_level INTEGER DEFAULT -1)");
            } catch (Exception ignored) { }
        }
        if (oldVersion < 39) {

            try { db.execSQL("ALTER TABLE gm_admin_config ADD COLUMN repeat_min_chars INTEGER DEFAULT 3000"); }
            catch (Exception ignored) { }
            try { db.execSQL("ALTER TABLE gm_admin_config ADD COLUMN repeat_len INTEGER DEFAULT 500"); }
            catch (Exception ignored) { }
            try { db.execSQL("ALTER TABLE gm_admin_config ADD COLUMN repeat_window INTEGER DEFAULT 2000"); }
            catch (Exception ignored) { }
            try { db.execSQL("ALTER TABLE gm_admin_config ADD COLUMN repeat_max INTEGER DEFAULT 3"); }
            catch (Exception ignored) { }
            try { db.execSQL("ALTER TABLE gm_admin_config ADD COLUMN tool_max_iter INTEGER DEFAULT 37"); }
            catch (Exception ignored) { }
            try { db.execSQL("ALTER TABLE gm_admin_config ADD COLUMN repeat_retry INTEGER DEFAULT 3"); }
            catch (Exception ignored) { }
        }
        if (oldVersion < 40) {

            try {
                db.execSQL("CREATE TABLE IF NOT EXISTS gm_anomalies ("
                        + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                        + "room_id INTEGER NOT NULL,"
                        + "round INTEGER DEFAULT 0,"
                        + "member_id INTEGER DEFAULT 0,"
                        + "member_name TEXT,"
                        + "kind TEXT,"
                        + "detail TEXT,"
                        + "sample TEXT,"
                        + "created_at INTEGER NOT NULL)");
            } catch (Exception ignored) { }
            try { db.execSQL("CREATE INDEX IF NOT EXISTS idx_gm_anomaly_room ON gm_anomalies(room_id, id)"); }
            catch (Exception ignored) { }
        }
        applyV41ToV42Columns(db, oldVersion);
    }

    /** v41..v42：工具轮数抬升与两处列（顺序不变）。 */
    private static void applyV41ToV42Columns(SQLiteDatabase db, int oldVersion) {
        if (oldVersion < 41) {

            try {
                android.content.ContentValues v = new android.content.ContentValues();
                v.put("tool_max_iter", 37);
                int n = db.update("gm_admin_config", v, "tool_max_iter IN (20, 35)", null);
                if (n > 0) {
                    android.util.Log.i("VC_DB", "v41：把 " + n
                            + " 个房间的工具轮数从老默认值抬到 37");
                }
            } catch (Exception ignored) { }
        }
        if (oldVersion < 43) {

            try { db.execSQL("ALTER TABLE gm_rooms ADD COLUMN no_interval INTEGER DEFAULT 0"); }
            catch (Exception e) { android.util.Log.w("VC_DB", "v43 加 no_interval 列失败: " + e.getMessage()); }
        }
        if (oldVersion < 42) {

            try { db.execSQL("ALTER TABLE messages ADD COLUMN total_tokens INTEGER DEFAULT 0"); }
            catch (Exception e) { android.util.Log.w("VC_DB", "v42 加 total_tokens 列失败: " + e.getMessage()); }
        }
    }
}
