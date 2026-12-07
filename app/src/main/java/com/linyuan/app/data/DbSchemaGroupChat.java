package com.linyuan.app.data;

import android.database.sqlite.SQLiteDatabase;

import static com.linyuan.app.data.DbTablesExtra.createGmInquiryTable;
import static com.linyuan.app.data.DbTablesExtra.createScheduledTasksTable;

/** v10..v41 群聊/记忆迁移块（V3-016 从 DbSchema 外提，DDL 与执行顺序逐字不变）。 */
final class DbSchemaGroupChat {

    private DbSchemaGroupChat() { }

/** v11..v48 的群聊/记忆迁移块（保持原有执行顺序）。 */
    static void applyV11ToV41GroupChat(SQLiteDatabase db, int oldVersion, android.content.Context ctx) {
        applyV10ToV24GroupChat(db, oldVersion);
        applyV23ToV18GroupChat(db, oldVersion, ctx);
        applyV15ToV11GroupChat(db, oldVersion);
    }

    /** v10..v24：房间/成员列与询问稿表。 */
    private static void applyV10ToV24GroupChat(SQLiteDatabase db, int oldVersion) {
        if (oldVersion < 10) {

            try { db.execSQL("ALTER TABLE gm_rooms ADD COLUMN global_prompt TEXT"); } catch (Exception ignored) {}
        }
        if (oldVersion < 30) {

            try { db.execSQL("ALTER TABLE gm_rooms ADD COLUMN lang_mode INTEGER DEFAULT 1"); }
            catch (Exception ignored) { }
        }
        if (oldVersion < 29) {

            try { db.execSQL("ALTER TABLE gm_members ADD COLUMN manual_standby INTEGER DEFAULT 0"); }
            catch (Exception ignored) { }
        }
        if (oldVersion < 28) {

            try { db.execSQL("ALTER TABLE gm_rooms ADD COLUMN speak_interval_max_sec INTEGER DEFAULT 0"); }
            catch (Exception ignored) { }
        }
        if (oldVersion < 27) {

            try { db.execSQL("ALTER TABLE gm_rooms ADD COLUMN last_round INTEGER DEFAULT 0"); }
            catch (Exception ignored) { }
            try { db.execSQL("ALTER TABLE gm_rooms ADD COLUMN last_member_id INTEGER DEFAULT 0"); }
            catch (Exception ignored) { }
        }
        if (oldVersion < 24) {

            try { db.execSQL("ALTER TABLE gm_rooms ADD COLUMN goal_mode INTEGER DEFAULT 0"); }
            catch (Exception ignored) { }
            try { db.execSQL("ALTER TABLE gm_rooms ADD COLUMN goal_text TEXT"); }
            catch (Exception ignored) { }
            try { createGmInquiryTable(db); } catch (Exception e) {
                android.util.Log.w("VC_DB", "v24 建询问稿表失败: " + e.getMessage());
            }
        }
    }

    /** v23..v18：归档列、定时任务/文档/阶段列与名人提示词迁移。 */
    private static void applyV23ToV18GroupChat(SQLiteDatabase db, int oldVersion, android.content.Context ctx) {
        if (oldVersion < 23) {

            try { db.execSQL("ALTER TABLE memories ADD COLUMN archived INTEGER DEFAULT 0"); }
            catch (Exception ignored) { }
        }
        if (oldVersion < 22) {

            try { createScheduledTasksTable(db); } catch (Exception e) {
                android.util.Log.w("VC_DB", "v22 建表失败: " + e.getMessage());
            }
        }
        if (oldVersion < 21) {

            GmDocStore.ensureTable(db);
        }
        if (oldVersion < 20) {

            try {
                db.execSQL("CREATE TABLE IF NOT EXISTS gm_docs ("
                        + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                        + "room_id INTEGER NOT NULL,"
                        + "title TEXT,"
                        + "content TEXT NOT NULL,"
                        + "model_name TEXT,"
                        + "created_at INTEGER NOT NULL)");
                db.execSQL("CREATE INDEX IF NOT EXISTS idx_gm_docs_room ON gm_docs(room_id, id)");
            } catch (Exception e) {
                android.util.Log.w("VC_DB", "v20 建表失败: " + e.getMessage());
            }
        }
        if (oldVersion < 19) {

            try { db.execSQL("ALTER TABLE gm_members ADD COLUMN phase INTEGER DEFAULT 0"); } catch (Exception ignored) { }
        }
        if (oldVersion < 18) {

            try {
                DbAuxTables.upgradeCelebrityPrompts(db, ctx);
            } catch (Exception e) {
                android.util.Log.w("VC_PERSONA", "v18 迁移失败: " + e.getMessage());
            }
        }
    }

    /** v15..v11：内置成员默认标记、早期列与群聊服务商表（顺序不变）。 */
    private static void applyV15ToV11GroupChat(SQLiteDatabase db, int oldVersion) {
        if (oldVersion < 15) {

            try { db.execSQL("ALTER TABLE gm_members ADD COLUMN is_default INTEGER DEFAULT 0"); } catch (Exception ignored) {}

            try {
                String[] builtinNames = {
                    "总协调人","风险质疑者","数据核查员","理财规划师","副业变现顾问","职场参谋",
                    "健康顾问","生活管家","情感顾问","心理疏导师","文案写手","内容策划师",
                    "学习教练","科普翻译官","消费参谋","法律顾问",

                    "商业战略专家","财务风控专家","增长营销专家","内容运营策划专家","心理学家","数学家",
                    "连续创业者","法律合规专家","AI商业化落地专家","资料员","战略专家","反方质疑者","总结人"
                };
                for (String n : builtinNames) {
                    db.execSQL("UPDATE gm_members SET is_default = 1 WHERE name = ?", new Object[]{n});
                }
            } catch (Exception ignored) {}
        }
        applyV17GroupChatDefaults(db, oldVersion);
    }

    /** v17：早期内置成员补标（顺序不变）。 */
    private static void applyV17GroupChatDefaults(SQLiteDatabase db, int oldVersion) {
        if (oldVersion < 17) {

            try {
                String[] builtinNames = {

                    "总协调人","风险质疑者","数据核查员","理财规划师","副业变现顾问","职场参谋",
                    "健康顾问","生活管家","情感顾问","心理疏导师","文案写手","内容策划师",
                    "学习教练","科普翻译官","消费参谋","法律顾问",
                    "选品分析师","供应链采购","小红书运营","闲鱼卖家","电商运营","投流投放师",
                    "直播带货策划","私域社群运营","客服话术师","定价策略师",

                    "芒格式思维","费曼式思维","贝索斯式思维","乔布斯式思维",
                    "马斯克式思维","稻盛和夫式思维","巴菲特式思维","塔勒布式思维",

                    "商业战略专家","财务风控专家","增长营销专家","内容运营策划专家","心理学家","数学家",
                    "连续创业者","法律合规专家","AI商业化落地专家","资料员","战略专家","反方质疑者","总结人"
                };
                for (String n : builtinNames) {
                    db.execSQL("UPDATE gm_members SET is_default = 1 WHERE name = ?", new Object[]{n});
                }
            } catch (Exception ignored) {}
        }
        applyV16ToV11GroupChat(db, oldVersion);
    }

    /** v16..v11：早期内置成员补标与列、群聊服务商表（顺序不变）。 */
    private static void applyV16ToV11GroupChat(SQLiteDatabase db, int oldVersion) {
        if (oldVersion < 16) {

            try {
                String[] builtinNames = {
                    "总协调人","风险质疑者","数据核查员","理财规划师","副业变现顾问","职场参谋",
                    "健康顾问","生活管家","情感顾问","心理疏导师","文案写手","内容策划师",
                    "学习教练","科普翻译官","消费参谋","法律顾问",
                    "商业战略专家","财务风控专家","增长营销专家","内容运营策划专家","心理学家","数学家",
                    "连续创业者","法律合规专家","AI商业化落地专家","资料员","战略专家","反方质疑者","总结人"
                };
                for (String n : builtinNames) {
                    db.execSQL("UPDATE gm_members SET is_default = 1 WHERE name = ?", new Object[]{n});
                }
            } catch (Exception ignored) {}
        }
        if (oldVersion < 14) {
            try { db.execSQL("ALTER TABLE gm_rooms ADD COLUMN started INTEGER DEFAULT 0"); } catch (Exception ignored) {}
            try { db.execSQL("ALTER TABLE gm_members ADD COLUMN active INTEGER DEFAULT 1"); } catch (Exception ignored) {}
        }
        if (oldVersion < 13) {
            try { db.execSQL("ALTER TABLE gm_members ADD COLUMN think_level INTEGER DEFAULT 2"); } catch (Exception ignored) {}
        }
        if (oldVersion < 12) {

            try { db.execSQL("ALTER TABLE gm_rooms ADD COLUMN max_output_tokens INTEGER DEFAULT 110000"); } catch (Exception ignored) {}
        }
        if (oldVersion < 11) {
            try { db.execSQL("CREATE TABLE IF NOT EXISTS gm_providers ("
                    + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                    + "name TEXT NOT NULL,"
                    + "base_url TEXT NOT NULL,"
                    + "api_key TEXT,"
                    + "models TEXT,"
                    + "created_at INTEGER NOT NULL)"); } catch (Exception ignored) {}
        }
    }
}
