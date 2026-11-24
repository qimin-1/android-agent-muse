package com.linyuan.app.data;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import static com.linyuan.app.data.DbTablesExtra.addColumnIfMissing;
import static com.linyuan.app.data.DbTablesExtra.backfillConfirmedRounds;
import static com.linyuan.app.data.DbTablesExtra.createGmInquiryTable;
import static com.linyuan.app.data.DbTablesExtra.createPerceptionTables;
import static com.linyuan.app.data.DbTablesExtra.createPhoneAggregateTables;
import static com.linyuan.app.data.DbTablesExtra.createPhoneEventsTable;
import static com.linyuan.app.data.DbTablesExtra.createPhoneNotificationsTable;
import static com.linyuan.app.data.DbTablesExtra.createScheduledTasksTable;
import static com.linyuan.app.data.DbTablesExtra.createTapScriptsTable;
import static com.linyuan.app.data.DbTablesExtra.createUserDocsTable;

/** AppDatabase 的建表与升级 DDL（从门面类拆出，只碰 SQLiteDatabase）。 */
final class DbSchema {

    private DbSchema() { }

    static void onCreate(SQLiteDatabase db) {
        createMessagesTable(db);

        DbAuxTables.createDshCompanionTables(db);

        createPhoneEventsTable(db);

        createPhoneAggregateTables(db);
        createPhoneNotificationsTable(db);

        createUserDocsTable(db);

        createTapScriptsTable(db);

        createPerceptionTables(db);
        createMemoryTables(db);

        createKnowledgeTables(db);
        DbAuxTables.createDiaryTable(db);
        DbAuxTables.createWebLinksTable(db);
        DbAuxTables.createWebLoginsTable(db);

        createGroupChatTables(db);

        createGmInquiryTable(db);

        try { createScheduledTasksTable(db); } catch (Exception e) {
            android.util.Log.w("VC_DB", "建 scheduled_tasks 表失败: " + e.getMessage());
        }

        createGmProvidersTable(db);

        DbAuxTables.createGmBasicInfoTable(db);
        DbAuxTables.createGmQaArchiveTable(db);

        DbAuxTables.createGmAgentMemoryTable(db);

        DbAuxTables.createGmMaterialPoolTable(db);

        DbAuxTables.createGmCitationsTable(db);
    }

    private static void createMessagesTable(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE messages ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "role TEXT NOT NULL,"
                + "content TEXT NOT NULL,"
                + "audio_path TEXT,"
                + "note TEXT,"

                + "model TEXT,"

                + "total_tokens INTEGER DEFAULT 0,"

                + "asst INTEGER DEFAULT 0,"
                + "mem_done INTEGER DEFAULT 0,"
                + "conversation_id INTEGER,"
                + "kind INTEGER DEFAULT 0,"
                + "task_id TEXT,"
                + "created_at INTEGER NOT NULL)");
        try { db.execSQL("CREATE INDEX IF NOT EXISTS idx_messages_conv ON messages(conversation_id, id)"); } catch (Exception ignored) {}
    }

    private static void createMemoryTables(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE memories ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "content TEXT NOT NULL,"
                + "category TEXT,"
                + "pinned INTEGER DEFAULT 0,"
                + "created_at INTEGER NOT NULL,"
                + "last_used_at INTEGER DEFAULT 0,"
                + "use_count INTEGER DEFAULT 0,"
                + "embedding BLOB,"
                + "importance REAL DEFAULT 0.5,"
                + "store TEXT DEFAULT 'memory',"
                + "archived INTEGER DEFAULT 0)");
        db.execSQL("CREATE TABLE entities ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "name TEXT NOT NULL,"
                + "type TEXT NOT NULL,"
                + "attributes TEXT,"
                + "created_at INTEGER NOT NULL,"
                + "last_used_at INTEGER DEFAULT 0,"
                + "use_count INTEGER DEFAULT 0)");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_entities_name ON entities(name)");

        try { db.execSQL("CREATE VIRTUAL TABLE IF NOT EXISTS memories_fts USING fts5(content, category, tokenize='unicode61')"); } catch (Exception ignored) {}
        try { db.execSQL("CREATE VIRTUAL TABLE IF NOT EXISTS messages_fts USING fts5(content, tokenize='unicode61')"); } catch (Exception ignored) {}
    }

    private static void createKnowledgeTables(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS knowledge ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "title TEXT,"
                + "chunk TEXT NOT NULL,"
                + "source TEXT,"
                + "chunk_index INTEGER DEFAULT 0,"
                + "embedding BLOB,"
                + "created_at INTEGER NOT NULL,"
                // sent_at = 用户**发送这份文档**的时间（跟对话解耦：删对话也不影响它）。
                // created_at 是"切块入库"的时间（补录时会变成今天），两者不是一回事。
                + "sent_at INTEGER DEFAULT 0)");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_knowledge_title ON knowledge(title)");
        try { db.execSQL("CREATE VIRTUAL TABLE IF NOT EXISTS knowledge_fts USING fts5(chunk, tokenize='unicode61')"); } catch (Exception ignored) {}
    }

    private static void createGroupChatTables(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS gm_rooms ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "title TEXT,"
                + "context_limit INTEGER DEFAULT 1000000,"
                + "max_output_tokens INTEGER DEFAULT 110000,"
                + "max_total_msgs INTEGER DEFAULT 0,"
                + "speak_interval_sec INTEGER DEFAULT 30,"
                + "blocked_until INTEGER DEFAULT 0,"
                + "global_prompt TEXT,"
                + "started INTEGER DEFAULT 0,"
                + "export_state TEXT DEFAULT 'idle',"
                + "export_note TEXT,"
                + "last_round INTEGER DEFAULT 0,"
                + "last_member_id INTEGER DEFAULT 0,"
                + "speak_interval_max_sec INTEGER DEFAULT 120,"

                + "no_interval INTEGER DEFAULT 0,"

                + "goal_mode INTEGER DEFAULT 1,"
                + "goal_text TEXT,"
                + "lang_mode INTEGER DEFAULT 1,"

                + "injected_basic_info TEXT,"
                + "created_at INTEGER NOT NULL)");
        db.execSQL("CREATE TABLE IF NOT EXISTS gm_members ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "room_id INTEGER NOT NULL,"
                + "name TEXT NOT NULL,"
                + "avatar TEXT,"
                + "role_desc TEXT,"
                + "prompt TEXT,"
                + "model TEXT,"
                + "base_url TEXT,"
                + "api_key TEXT,"
                + "can_search INTEGER DEFAULT 0,"
                + "max_msgs INTEGER DEFAULT 0,"
                + "used_msgs INTEGER DEFAULT 0,"
                + "used_tokens INTEGER DEFAULT 0,"
                + "last_spoke_at INTEGER DEFAULT 0,"
                + "injected INTEGER DEFAULT 0,"
                + "sort_order INTEGER DEFAULT 0,"
                + "think_level INTEGER DEFAULT 2,"
                + "active INTEGER DEFAULT 1,"
                + "phase INTEGER DEFAULT 0,"
                + "manual_standby INTEGER DEFAULT 0,"

                + "confirmed_round INTEGER DEFAULT 0,"
                + "is_default INTEGER DEFAULT 0,"
                + "created_at INTEGER NOT NULL)");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_gm_members_room ON gm_members(room_id)");
        db.execSQL("CREATE TABLE IF NOT EXISTS gm_messages ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "room_id INTEGER NOT NULL,"
                + "member_id INTEGER DEFAULT 0,"
                + "speaker TEXT,"
                + "avatar TEXT,"
                + "content TEXT NOT NULL,"
                + "is_thought INTEGER DEFAULT 0,"
                + "kind TEXT DEFAULT 'chat',"
                + "tokens INTEGER DEFAULT 0,"

                + "prompt_tokens INTEGER DEFAULT 0,"

                + "completion_tokens INTEGER DEFAULT 0,"

                + "gen_ms INTEGER DEFAULT 0,"
                + "created_at INTEGER NOT NULL)");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_gm_messages_room ON gm_messages(room_id, id)");

        db.execSQL("CREATE TABLE IF NOT EXISTS gm_docs ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "room_id INTEGER NOT NULL,"
                + "title TEXT,"
                + "content TEXT NOT NULL,"
                + "model_name TEXT,"
                + "created_at INTEGER NOT NULL)");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_gm_docs_room ON gm_docs(room_id, id)");
    }

    private static void createGmProvidersTable(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS gm_providers ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "name TEXT NOT NULL,"
                + "base_url TEXT NOT NULL,"
                + "api_key TEXT,"
                + "models TEXT,"
                + "created_at INTEGER NOT NULL)");
    }

    static void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion, android.content.Context ctx) {
        applyRecentVersions(db, oldVersion);
        applyV2ToV9Schema(db, oldVersion);
        applyV11ToV41GroupChat(db, oldVersion, ctx);
        applyV42ToV55Columns(db, oldVersion);
        applyV49ToV54Tables(db, oldVersion);
    }

    /** v61 之前的迁移块（保持原有执行顺序）。 */
    private static void applyRecentVersions(SQLiteDatabase db, int oldVersion) {
        if (oldVersion < 64) {
            // 手机 ↔ 电脑 dsh：每个手机对话 1:1 绑一个电脑会话，任务卡单独存。
            // 升级路径只做 O(1) DDL（v60 的教训）。
            DbAuxTables.createDshCompanionTables(db);
            addColumnIfMissing(db, "messages", "kind", "INTEGER DEFAULT 0");
            addColumnIfMissing(db, "messages", "task_id", "TEXT");
        }

        if (oldVersion < 63) {
            // 网页登录账号记忆（2026-10-18）。升级路径上只放 O(1) DDL（v60 的教训）。
            DbAuxTables.createWebLoginsTable(db);
        }

        if (oldVersion < 62) {
            // 我做的网页存进 App（2026-10-17）。同 v60 的教训：升级路径上只放 O(1) DDL。
            DbAuxTables.createWebLinksTable(db);
        }

        if (oldVersion < 61) {
            // 日记表（2026-10-17）。升级路径上只做 O(1) 的 DDL ——
            // v60 那次就是在 onUpgrade 里塞了全表回填，把 MY_PACKAGE_REPLACED 广播
            // 拖成 ANR、进程被杀、事务回滚、user_version 卡住（见下面 v60 的注释）。
            DbAuxTables.createDiaryTable(db);
        }

        if (oldVersion < 60) {
            // 知识库文档的"发送时间"（2026-10-17）：卡片上要显示用户**发文档**的时间，
            // 而不是切块入库的时间（补录后入库时间会变成今天，看着像"我刚发的"）。
            // 存在 knowledge 自己这一列里 —— 不从 messages 取，删对话也不会丢。
            //
            // 这里**只加列，不做回填**。曾经在这里写过
            // "UPDATE knowledge SET sent_at = (关联子查询扫 messages)"，那是
            // 1077 行 × 全表 LIKE 扫描（messages 正文 3.5 MB）≈ 3.8 GB 的读：
            // 真机跑满 60 秒 → 把 MY_PACKAGE_REPLACED 广播拖成 ANR 超时 → 进程被杀 →
            // 整个 onUpgrade 事务回滚 → user_version 永远停在 59，列永远加不上。
            // 升级路径上只能有 O(1) 的 DDL。回填在 MainActivity 的后台任务里做
            //（见 backfillKnowledgeSentAtOnce：5 条消息、每份文档一条 UPDATE，走 title 索引）。
            addColumnIfMissing(db, "knowledge", "sent_at", "INTEGER DEFAULT 0");
        }

        if (oldVersion < 59) {
            createPerceptionTables(db);
        }

        if (oldVersion < 58) {
            // 记忆整理标记：这条消息有没有被"记忆整理模型"看过。
            // 旧消息一律标成"已处理" —— 用户明确不要升级后自动全量补扫
            //（想补扫去设置里点按钮，按对话逐个来）。
            try { db.execSQL("ALTER TABLE messages ADD COLUMN mem_done INTEGER DEFAULT 0"); } catch (Exception ignored) { }
            try { db.execSQL("UPDATE messages SET mem_done = 1"); } catch (Exception ignored) { }
        }

        if (oldVersion < 57) {
            try { db.execSQL("ALTER TABLE messages ADD COLUMN asst INTEGER DEFAULT 0"); } catch (Exception ignored) { }
        }

        if (oldVersion < 56) {

            try { db.execSQL("ALTER TABLE scheduled_tasks ADD COLUMN model TEXT"); }
            catch (Exception ignored) { }
            try { db.execSQL("ALTER TABLE scheduled_tasks ADD COLUMN base_url TEXT"); }
            catch (Exception ignored) { }
            try { db.execSQL("ALTER TABLE scheduled_tasks ADD COLUMN api_key TEXT"); }
            catch (Exception ignored) { }
            try { db.execSQL("ALTER TABLE scheduled_tasks ADD COLUMN think_level INTEGER DEFAULT -1"); }
            catch (Exception ignored) { }
            android.util.Log.i("VC_DB", "v56：定时任务已支持独立模型/服务商/思考档位");
        }
        if (oldVersion < 55) {

            try { createTapScriptsTable(db); } catch (Exception e) {
                android.util.Log.w("VC_DB", "v55 建点击脚本表失败: " + e.getMessage());
            }
        }
        if (oldVersion < 44) {

            try { DbAuxTables.createGmBasicInfoTable(db); } catch (Exception e) {
                android.util.Log.w("VC_DB", "v44 建基础信息库失败: " + e.getMessage());
            }
            try { DbAuxTables.createGmQaArchiveTable(db); } catch (Exception e) {
                android.util.Log.w("VC_DB", "v44 建用户信息库失败: " + e.getMessage());
            }

            try { db.execSQL("ALTER TABLE gm_rooms ADD COLUMN injected_basic_info TEXT"); }
            catch (Exception ignored) { }
        }
        if (oldVersion < 45) {

            try { DbAuxTables.createGmAgentMemoryTable(db); } catch (Exception e) {
                android.util.Log.w("VC_DB", "v45 建资料记忆表失败: " + e.getMessage());
            }
        }
        if (oldVersion < 46) {

            try { db.execSQL("ALTER TABLE gm_agent_memory ADD COLUMN drop_raw INTEGER DEFAULT 0"); }
            catch (Exception ignored) { }
        }
        if (oldVersion < 47) {

            try { DbAuxTables.createGmMaterialPoolTable(db); } catch (Exception e) {
                android.util.Log.w("VC_DB", "v47 建资料池失败: " + e.getMessage());
            }
        }
        if (oldVersion < 48) {

            try { DbAuxTables.createGmCitationsTable(db); } catch (Exception e) {
                android.util.Log.w("VC_DB", "v48 建引用台账失败: " + e.getMessage());
            }
        }
        if (oldVersion < 2) {
            try { db.execSQL("ALTER TABLE memories ADD COLUMN last_used_at INTEGER DEFAULT 0"); } catch (Exception ignored) {}
            try { db.execSQL("ALTER TABLE memories ADD COLUMN use_count INTEGER DEFAULT 0"); } catch (Exception ignored) {}
        }
    }

    /** v2 之前的建表/列块（保持原有执行顺序）。 */
    private static void applyV2ToV9Schema(SQLiteDatabase db, int oldVersion) {
        if (oldVersion < 3) {
            try { db.execSQL("ALTER TABLE memories ADD COLUMN embedding BLOB"); } catch (Exception ignored) {}
            try { db.execSQL("ALTER TABLE memories ADD COLUMN importance REAL DEFAULT 0.5"); } catch (Exception ignored) {}
        }
        if (oldVersion < 4) {
            try { db.execSQL("CREATE TABLE IF NOT EXISTS entities ("
                    + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                    + "name TEXT NOT NULL,"
                    + "type TEXT NOT NULL,"
                    + "attributes TEXT,"
                    + "created_at INTEGER NOT NULL,"
                    + "last_used_at INTEGER DEFAULT 0,"
                    + "use_count INTEGER DEFAULT 0)"); } catch (Exception ignored) {}
            try { db.execSQL("CREATE INDEX IF NOT EXISTS idx_entities_name ON entities(name)"); } catch (Exception ignored) {}
        }
        if (oldVersion < 5) {
            try { db.execSQL("CREATE VIRTUAL TABLE IF NOT EXISTS memories_fts USING fts5(content, category, tokenize='unicode61')"); } catch (Exception ignored) {}
            try {
                Cursor c = db.rawQuery("SELECT id, content, category FROM memories", null);
                while (c.moveToNext()) {
                    ContentValues cv = new ContentValues();
                    cv.put("rowid", c.getLong(0));
                    cv.put("content", c.getString(1));
                    cv.put("category", c.getString(2));
                    try { db.insert("memories_fts", null, cv); } catch (Exception ignored) {}
                }
                c.close();
            } catch (Exception ignored) {}
        }
        if (oldVersion < 6) {
            try { db.execSQL("ALTER TABLE memories ADD COLUMN store TEXT DEFAULT 'memory'"); } catch (Exception ignored) {}
            try { db.execSQL("CREATE VIRTUAL TABLE IF NOT EXISTS messages_fts USING fts5(content, tokenize='unicode61')"); } catch (Exception ignored) {}
            try {
                Cursor mc = db.rawQuery("SELECT id, content FROM messages", null);
                while (mc.moveToNext()) {
                    ContentValues cv = new ContentValues();
                    cv.put("rowid", mc.getLong(0));
                    cv.put("content", mc.getString(1));
                    try { db.insert("messages_fts", null, cv); } catch (Exception ignored) {}
                }
                mc.close();
            } catch (Exception ignored) {}
        }
        if (oldVersion < 7) {
            try { db.execSQL("CREATE TABLE IF NOT EXISTS knowledge ("
                    + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                    + "title TEXT,"
                    + "chunk TEXT NOT NULL,"
                    + "source TEXT,"
                    + "chunk_index INTEGER DEFAULT 0,"
                    + "embedding BLOB,"
                    + "created_at INTEGER NOT NULL)"); } catch (Exception ignored) {}
            try { db.execSQL("CREATE INDEX IF NOT EXISTS idx_knowledge_title ON knowledge(title)"); } catch (Exception ignored) {}
            try { db.execSQL("CREATE VIRTUAL TABLE IF NOT EXISTS knowledge_fts USING fts5(chunk, tokenize='unicode61')"); } catch (Exception ignored) {}
        }
        if (oldVersion < 8) {
            try { db.execSQL("ALTER TABLE messages ADD COLUMN note TEXT"); } catch (Exception ignored) {}
        }
        if (oldVersion < 9) {

            try { db.execSQL("CREATE TABLE IF NOT EXISTS gm_rooms ("
                    + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                    + "title TEXT,"
                    + "context_limit INTEGER DEFAULT 1000000,"
                    + "max_output_tokens INTEGER DEFAULT 110000,"
                    + "max_total_msgs INTEGER DEFAULT 0,"
                    + "speak_interval_sec INTEGER DEFAULT 30,"
                    + "blocked_until INTEGER DEFAULT 0,"
                    + "global_prompt TEXT,"
                    + "created_at INTEGER NOT NULL)"); } catch (Exception ignored) {}
            try { db.execSQL("CREATE TABLE IF NOT EXISTS gm_members ("
                    + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                    + "room_id INTEGER NOT NULL,"
                    + "name TEXT NOT NULL,"
                    + "avatar TEXT,"
                    + "role_desc TEXT,"
                    + "prompt TEXT,"
                    + "model TEXT,"
                    + "base_url TEXT,"
                    + "api_key TEXT,"
                    + "can_search INTEGER DEFAULT 0,"
                    + "max_msgs INTEGER DEFAULT 0,"
                    + "used_msgs INTEGER DEFAULT 0,"
                    + "used_tokens INTEGER DEFAULT 0,"
                    + "last_spoke_at INTEGER DEFAULT 0,"
                    + "injected INTEGER DEFAULT 0,"
                    + "sort_order INTEGER DEFAULT 0,"
                    + "created_at INTEGER NOT NULL)"); } catch (Exception ignored) {}
            try { db.execSQL("CREATE INDEX IF NOT EXISTS idx_gm_members_room ON gm_members(room_id)"); } catch (Exception ignored) {}
            try { db.execSQL("CREATE TABLE IF NOT EXISTS gm_messages ("
                    + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                    + "room_id INTEGER NOT NULL,"
                    + "member_id INTEGER DEFAULT 0,"
                    + "speaker TEXT,"
                    + "avatar TEXT,"
                    + "content TEXT NOT NULL,"
                    + "is_thought INTEGER DEFAULT 0,"
                    + "kind TEXT DEFAULT 'chat',"
                    + "tokens INTEGER DEFAULT 0,"
                    + "prompt_tokens INTEGER DEFAULT 0,"
                    + "completion_tokens INTEGER DEFAULT 0,"
                    + "gen_ms INTEGER DEFAULT 0,"
                    + "created_at INTEGER NOT NULL)"); } catch (Exception ignored) {}
            try { db.execSQL("CREATE INDEX IF NOT EXISTS idx_gm_messages_room ON gm_messages(room_id, id)"); } catch (Exception ignored) {}
        }
    }

    /** v11..v48 的群聊/记忆迁移块（保持原有执行顺序）。 */
    private static void applyV11ToV41GroupChat(SQLiteDatabase db, int oldVersion, android.content.Context ctx) {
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

    /** v42..v55 的列/表迁移块（保持原有执行顺序）。 */
    private static void applyV42ToV55Columns(SQLiteDatabase db, int oldVersion) {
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

    /** v49..v54 的建表块（保持原有执行顺序）。 */
    private static void applyV49ToV54Tables(SQLiteDatabase db, int oldVersion) {
        if (oldVersion < 49) {

            try { db.execSQL("ALTER TABLE messages ADD COLUMN conversation_id INTEGER"); }
            catch (Exception e) { android.util.Log.w("VC_DB", "v49 加 conversation_id 列失败: " + e.getMessage()); }
            try { db.execSQL("CREATE INDEX IF NOT EXISTS idx_messages_conv ON messages(conversation_id, id)"); }
            catch (Exception e) { android.util.Log.w("VC_DB", "v49 建会话索引失败: " + e.getMessage()); }
        }
        if (oldVersion < 50) {

            createPhoneEventsTable(db);
        }
        if (oldVersion < 51) {

            createPhoneAggregateTables(db);
        }
        if (oldVersion < 52) {

            createPhoneNotificationsTable(db);
        }
        if (oldVersion < 53) {

            createUserDocsTable(db);
        }
        if (oldVersion < 54) {

            addColumnIfMissing(db, "gm_members", "confirmed_round", "INTEGER DEFAULT 0");
            backfillConfirmedRounds(db);
        }
    }

    }