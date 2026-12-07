package com.linyuan.app.data;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import static com.linyuan.app.data.DbTablesExtra.addColumnIfMissing;
import static com.linyuan.app.data.DbTablesExtra.createPerceptionTables;
import static com.linyuan.app.data.DbTablesExtra.createTapScriptsTable;

/** DbSchema 的 v1..v64 迁移块（V3-016 从 DbSchema 外提，DDL 与执行顺序逐字不变）。 */
final class DbSchemaLegacy {

    private DbSchemaLegacy() { }

/** v61 之前的迁移块（保持原有执行顺序）。 */
    static void applyRecentVersions(SQLiteDatabase db, int oldVersion) {
        applyV64ToV59Migrations(db, oldVersion);
        applyV58ToV56Migrations(db, oldVersion);
        applyV55ToV2Migrations(db, oldVersion);
    }

    /** v64..v59：dsh 绑定、网页登录/收藏、日记、知识库发送时间与感知树。 */
    private static void applyV64ToV59Migrations(SQLiteDatabase db, int oldVersion) {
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
    }

    /** v58..v56：记忆整理标记、助手侧列与定时任务模型列。 */
    private static void applyV58ToV56Migrations(SQLiteDatabase db, int oldVersion) {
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
    }

    /** v55..v2：旧表建立与早期列（顺序不变）。 */
    private static void applyV55ToV2Migrations(SQLiteDatabase db, int oldVersion) {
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
    static void applyV2ToV9Schema(SQLiteDatabase db, int oldVersion) {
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
        applyV7ToV8Schema(db, oldVersion);
    }

    /** v7..v8：知识库与消息备注列（顺序不变）。 */
    private static void applyV7ToV8Schema(SQLiteDatabase db, int oldVersion) {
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
        applyV9Schema(db, oldVersion);
    }

    /** v9：群聊房间/成员/消息三张基础表（顺序不变）。 */
    private static void applyV9Schema(SQLiteDatabase db, int oldVersion) {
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
}
