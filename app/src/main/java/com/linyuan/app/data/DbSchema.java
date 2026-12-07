package com.linyuan.app.data;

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
        createGmRoomTable(db);
        createGmMemberTable(db);
        createGmMessageAndDocTables(db);
    }

    /** gm_rooms 及其全部列。 */
    private static void createGmRoomTable(SQLiteDatabase db) {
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
    }

    /** gm_members 及其索引。 */
    private static void createGmMemberTable(SQLiteDatabase db) {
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
    }

    /** gm_messages 与 gm_docs 及其索引。 */
    private static void createGmMessageAndDocTables(SQLiteDatabase db) {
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
        DbSchemaLegacy.applyRecentVersions(db, oldVersion);
        DbSchemaLegacy.applyV2ToV9Schema(db, oldVersion);
        DbSchemaGroupChat.applyV11ToV41GroupChat(db, oldVersion, ctx);
        DbSchemaColumns.applyV42ToV55Columns(db, oldVersion);
        applyV49ToV54Tables(db, oldVersion);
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