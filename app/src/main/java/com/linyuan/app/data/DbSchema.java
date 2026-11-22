package com.linyuan.app.data;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.linyuan.app.assistant.PersonaLibrary;

/** AppDatabase 的建表与升级 DDL（从门面类拆出，只碰 SQLiteDatabase）。 */
final class DbSchema {

    private DbSchema() { }

    static void onCreate(SQLiteDatabase db) {
        createMessagesTable(db);

        createDshCompanionTables(db);

        createPhoneEventsTable(db);

        createPhoneAggregateTables(db);
        createPhoneNotificationsTable(db);

        createUserDocsTable(db);

        createTapScriptsTable(db);

        createPerceptionTables(db);
        createMemoryTables(db);

        createKnowledgeTables(db);
        createDiaryTable(db);
        createWebLinksTable(db);
        createWebLoginsTable(db);

        createGroupChatTables(db);

        createGmInquiryTable(db);

        try { createScheduledTasksTable(db); } catch (Exception e) {
            android.util.Log.w("VC_DB", "建 scheduled_tasks 表失败: " + e.getMessage());
        }

        createGmProvidersTable(db);

        createGmBasicInfoTable(db);
        createGmQaArchiveTable(db);

        createGmAgentMemoryTable(db);

        createGmMaterialPoolTable(db);

        createGmCitationsTable(db);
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
            createDshCompanionTables(db);
            addColumnIfMissing(db, "messages", "kind", "INTEGER DEFAULT 0");
            addColumnIfMissing(db, "messages", "task_id", "TEXT");
        }

        if (oldVersion < 63) {
            // 网页登录账号记忆（2026-10-18）。升级路径上只放 O(1) DDL（v60 的教训）。
            createWebLoginsTable(db);
        }

        if (oldVersion < 62) {
            // 我做的网页存进 App（2026-10-17）。同 v60 的教训：升级路径上只放 O(1) DDL。
            createWebLinksTable(db);
        }

        if (oldVersion < 61) {
            // 日记表（2026-10-17）。升级路径上只做 O(1) 的 DDL ——
            // v60 那次就是在 onUpgrade 里塞了全表回填，把 MY_PACKAGE_REPLACED 广播
            // 拖成 ANR、进程被杀、事务回滚、user_version 卡住（见下面 v60 的注释）。
            createDiaryTable(db);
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

            try { createGmBasicInfoTable(db); } catch (Exception e) {
                android.util.Log.w("VC_DB", "v44 建基础信息库失败: " + e.getMessage());
            }
            try { createGmQaArchiveTable(db); } catch (Exception e) {
                android.util.Log.w("VC_DB", "v44 建用户信息库失败: " + e.getMessage());
            }

            try { db.execSQL("ALTER TABLE gm_rooms ADD COLUMN injected_basic_info TEXT"); }
            catch (Exception ignored) { }
        }
        if (oldVersion < 45) {

            try { createGmAgentMemoryTable(db); } catch (Exception e) {
                android.util.Log.w("VC_DB", "v45 建资料记忆表失败: " + e.getMessage());
            }
        }
        if (oldVersion < 46) {

            try { db.execSQL("ALTER TABLE gm_agent_memory ADD COLUMN drop_raw INTEGER DEFAULT 0"); }
            catch (Exception ignored) { }
        }
        if (oldVersion < 47) {

            try { createGmMaterialPoolTable(db); } catch (Exception e) {
                android.util.Log.w("VC_DB", "v47 建资料池失败: " + e.getMessage());
            }
        }
        if (oldVersion < 48) {

            try { createGmCitationsTable(db); } catch (Exception e) {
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
                upgradeCelebrityPrompts(db, ctx);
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


    static void createGmCitationsTable(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS gm_citations ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "room_id INTEGER NOT NULL,"
                + "member_name TEXT,"
                + "demand_room_id INTEGER,"
                + "demand_title TEXT,"
                + "demand_goal TEXT,"
                + "qa_archive_id INTEGER,"
                + "asker TEXT,"
                + "question TEXT,"
                + "answer TEXT,"
                + "created_at INTEGER NOT NULL,"
                + "is_read INTEGER DEFAULT 0)");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_gm_cite_room ON gm_citations(room_id, is_read)");
    }

    static void createGmMaterialPoolTable(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS gm_material_pool ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "room_id INTEGER NOT NULL,"
                + "owner TEXT,"
                + "source_tag TEXT,"
                + "content TEXT NOT NULL,"
                + "content_len INTEGER DEFAULT 0,"
                + "tokens INTEGER DEFAULT 0,"
                + "created_at INTEGER NOT NULL)");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_gm_pool_room ON gm_material_pool(room_id, id)");
    }

    static void createGmAgentMemoryTable(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS gm_agent_memory ("
                + "room_id INTEGER NOT NULL,"
                + "member_id INTEGER NOT NULL,"
                + "content TEXT,"

                + "drop_raw INTEGER DEFAULT 0,"
                + "updated_at INTEGER DEFAULT 0,"
                + "PRIMARY KEY (room_id, member_id))");
    }

    static void createGmBasicInfoTable(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS gm_basic_info ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "title TEXT NOT NULL,"
                + "content TEXT NOT NULL,"
                + "category TEXT,"
                + "sort_order INTEGER DEFAULT 0,"
                + "created_at INTEGER NOT NULL,"
                + "updated_at INTEGER DEFAULT 0)");
    }

    static void createGmQaArchiveTable(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS gm_qa_archive ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "room_id INTEGER,"
                + "room_title TEXT,"
                + "room_goal TEXT,"
                + "asker TEXT,"
                + "question TEXT NOT NULL,"
                + "options TEXT,"
                + "answer TEXT,"
                + "answered INTEGER DEFAULT 0,"
                + "created_at INTEGER NOT NULL,"
                + "answered_at INTEGER DEFAULT 0)");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_gm_qa_room ON gm_qa_archive(room_id, id)");
    }

    static void upgradeCelebrityPrompts(SQLiteDatabase db, android.content.Context ctx) {
        if (ctx == null) {
            android.util.Log.w("VC_PERSONA", "迁移时没有 context，跳过名人档案升级");
            return;
        }
        for (String[] p : PersonaLibrary.CELEBRITY_PERSONAS) {
            String archive = PersonaLibrary.loadPersona(ctx, p[3]);
            if (archive.isEmpty()) continue;
            String prompt = PersonaLibrary.buildPersonaPrompt(p[0], archive);
            db.execSQL("UPDATE gm_members SET prompt = ? WHERE name = ?", new Object[]{prompt, p[0]});
        }
        android.util.Log.i("VC_PERSONA", "名人思维角色提示词已升级为真蒸馏档案");
    }

    /**
     * 日记表（2026-10-17 用户需求）：用户自己讲述的经历，主对话整理成文后存在这里，
     * 在文档库「日记」页签里看。
     *
     * <p>单独一张表，不和 knowledge 混：知识库是"发给 AI 看的资料"（切块 + 向量，提问时检索），
     * 日记是"用户自己的经历"（整篇存放，不参与检索）。混在一张表里，知识库页签会把日记
     * 也当成一份文档列出来，两边都说不清。
     */
    static void createDiaryTable(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS diary ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "title TEXT,"
                + "content TEXT NOT NULL,"
                + "created_at INTEGER NOT NULL,"
                + "updated_at INTEGER DEFAULT 0)");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_diary_created ON diary(created_at)");
    }

    /**
     * 降级：装回旧版本时**不抛异常**（2026-10-17 补）。
     *
     * <p>默认实现是抛 `SQLiteDowngradeFailedException` —— 而本项目有两个装在同一台手机上的变体
     * （原版 / 公开副本 linyuan-muse），applicationId 和库名完全相同，旧变体的 DB_VERSION 低一格。
     * 装上去就是"降级"，默认行为会让 App 一开库就崩（桌面点开即退，看着像闪退）。
     *
     * <p>放行是安全的：本库所有建表都是 IF NOT EXISTS、加列都带默认值，
     * 旧代码看到不认识的多余表/列（diary / sent_at / perception_*）会直接无视；
     * `user_version` 由 SQLiteOpenHelper 在回调之后统一写成旧版本号，
     * 之后升回新版照常走 v61 的 O(1) DDL（createDiaryTable 幂等），用户数据不丢。
     */
    /**
     * 我自己做的网页（2026-10-17 用户需求）：用户把自己的网页地址交给助手存下来，
     * 主对话「＋」弹窗里点一下就在 App 内置浏览器里打开。
     *
     * <p>为什么必须存在 App 自己的库里：用户原来的做法是把网页「添加到手机桌面」，
     * 但那是浏览器给的快捷方式，**每次重启手机就被系统清空了**。存进这里之后
     * 重启不丢、换机跟着备份走、也不依赖任何浏览器。
     *
     * <p>单独一张表、不进知识库：它不是"发给 AI 看的资料"，是用户自己的一排快捷入口。
     */
    static void createWebLinksTable(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS web_links ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "title TEXT,"
                + "url TEXT NOT NULL,"
                + "created_at INTEGER NOT NULL,"
                + "sort_order INTEGER DEFAULT 0)");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_web_links_sort ON web_links(sort_order, id)");
    }

    /**
     * 网页登录账号记忆（2026-10-18 用户要求）。
     *
     * <p>用户原话：「里面有输入的密码、登录密码、用户名称……我如果输入一次，下一次再进入的时候
     * 看能不能记住，像正常的浏览器一样，会有一个预输入的显示，点击它就会自动输入进去」。
     *
     * <p>为什么要自己存：实测查证过——`WebSettings.setSavePassword` 自 API 18 起已废弃、
     * 且在该版本以上**默认就是 false 且不再弹保存密码框**；现代 Android 把这件事交给了
     * 系统自动填充服务。而本机（ColorOS）的自动填充是「密码本」（com.coloros.codebook），
     * 实测它**接管不了我们 App 里的 WebView**（登录成功、无保存弹窗、重开无预填）。
     * 所以只能在 App 自己这里做。
     *
     * <p>密码用 {@link SecretBox}（Android Keystore AES/GCM）加密后落库，不存明文。
     * <p>**这张表故意不进 {@link #BACKUP_TABLES}**：备份是明文 JSON、还会被分享出去，
     * 把登录凭据写进去等于把密码落到文件里 —— 那比"换机要重登"严重得多。
     */
    static void createWebLoginsTable(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS web_logins ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "host TEXT NOT NULL,"
                + "username TEXT,"
                + "password TEXT,"
                + "created_at INTEGER NOT NULL,"
                + "use_count INTEGER DEFAULT 0)");
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS idx_web_logins_host ON web_logins(host)");
    }

    /**
     * 手机 ↔ 笔记本 dsh 智能体（2026-10-20）。
     * conversation_bindings：手机对话 ↔ 电脑会话 1:1；dsh_tasks：任务状态与结果。
     * 任务卡本身是 messages 里 kind=1 的一行（task_id 指向 dsh_tasks.request_id），
     * 这样它跟聊天记录同序、能跟着"删对话"一起删，又不会被当作普通消息喂给手机模型。
     */
    static void createDshCompanionTables(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS conversation_bindings ("
                + "conversation_id INTEGER PRIMARY KEY,"
                + "dsh_session_id TEXT NOT NULL,"
                + "title TEXT,"
                + "created_at INTEGER NOT NULL,"
                + "updated_at INTEGER NOT NULL)");
        db.execSQL("CREATE TABLE IF NOT EXISTS dsh_tasks ("
                + "request_id TEXT PRIMARY KEY,"
                + "dsh_task_id TEXT,"
                + "dsh_session_id TEXT,"
                + "conversation_id INTEGER NOT NULL,"
                + "title TEXT,"
                + "prompt TEXT,"
                + "status TEXT NOT NULL,"
                + "result TEXT,"
                + "error TEXT,"
                + "created_at INTEGER NOT NULL,"
                + "updated_at INTEGER NOT NULL)");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_dsh_tasks_conv ON dsh_tasks(conversation_id, created_at)");
    }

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
