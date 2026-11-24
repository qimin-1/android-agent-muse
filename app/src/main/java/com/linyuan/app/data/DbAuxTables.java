package com.linyuan.app.data;

import android.database.sqlite.SQLiteDatabase;

import com.linyuan.app.assistant.PersonaLibrary;

/**
 * 群聊档案 / 名人提示词升级 / 日记 / 网页 / DSH 的建表 DDL（L-010 从 DbSchema 外提）。
 *
 * <p>只碰 SQLiteDatabase；建表与迁移顺序仍由 {@link DbSchema} 决定。
 */
final class DbAuxTables {

    private DbAuxTables() { }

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
}
