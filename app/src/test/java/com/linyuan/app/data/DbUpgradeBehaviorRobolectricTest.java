package com.linyuan.app.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.io.File;

/**
 * V3-071：数据库升级的行为护栏。
 *
 * <p>此前 DbSchemaLegacy 的升级链在单测里 0 行执行；这里用真实 SQLite 造一个
 * v59（以及 v63）的旧库，写入消息/记忆/知识/群聊数据，再走真实的
 * {@link DbModels#onConfigure}/{@link DbModels#onUpgrade} 升到当前版本，断言：
 * ① 旧数据还在；② 新列/新表真的建出来了；③ 升级前自动备份文件存在且可读。
 *
 * <p>为什么从 v59 开始：这是 v60 事故之后的结构，覆盖最近五步升级
 * （v59→60→61→62→63→64），也是现网用户最可能停留的版本区间。更早的版本由
 * 同一条链继续向下覆盖，但 v2..v58 的老表形状差异大，单独造库的收益低于成本。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class DbUpgradeBehaviorRobolectricTest {

    private Context ctx;
    private File dbFile;

    @Before
    public void setUp() {
        ctx = RuntimeEnvironment.getApplication();
        ctx.deleteDatabase("voice_companion.db");
        dbFile = ctx.getDatabasePath("voice_companion.db");
        File parent = dbFile.getParentFile();
        if (parent != null) parent.mkdirs();
    }

    @After
    public void tearDown() {
        ctx.deleteDatabase("voice_companion.db");
        File backup = DbUpgradeBackup.backupFileFor(dbFile, DbModels.DB_VERSION);
        if (backup.isFile()) backup.delete();
        File wal = new File(backup.getPath() + "-wal");
        if (wal.isFile()) wal.delete();
        File shm = new File(backup.getPath() + "-shm");
        if (shm.isFile()) shm.delete();
    }

    @Test
    public void upgradeFromV59PreservesDataAndAddsV64Columns() {
        createV59Database();
        AppDatabase helper = new AppDatabase(ctx);
        SQLiteDatabase db = helper.getWritableDatabase();
        try {
            assertEquals(64, db.getVersion());
            assertTrue("升级前应自动生成备份: " + dbFile, backupExists());
            assertEquals("hello", scalar(db, "SELECT content FROM messages WHERE id=1"));
            assertEquals("mem", scalar(db, "SELECT content FROM memories WHERE id=1"));
            assertEquals("chunk", scalar(db, "SELECT chunk FROM knowledge WHERE id=1"));
            assertEquals("room", scalar(db, "SELECT title FROM gm_rooms WHERE id=1"));
            assertEquals("甲", scalar(db, "SELECT name FROM gm_members WHERE id=1"));

            assertTrue(hasColumn(db, "messages", "kind"));
            assertTrue(hasColumn(db, "messages", "task_id"));
            assertTrue(hasColumn(db, "knowledge", "sent_at"));
            assertTrue(hasColumn(db, "gm_members", "confirmed_round"));
            assertTrue(hasTable(db, "web_logins"));
            assertTrue(hasTable(db, "web_links"));
            assertTrue(hasTable(db, "diary"));
        } finally {
            helper.close();
        }
    }

    @Test
    public void upgradeFromV63PreservesDataAndAddsKindAndTaskId() {
        createV63Database();
        AppDatabase helper = new AppDatabase(ctx);
        SQLiteDatabase db = helper.getWritableDatabase();
        try {
            assertEquals(64, db.getVersion());
            assertTrue(backupExists());
            assertEquals("v63-hello", scalar(db, "SELECT content FROM messages WHERE id=1"));
            assertTrue(hasColumn(db, "messages", "kind"));
            assertTrue(hasColumn(db, "messages", "task_id"));
        } finally {
            helper.close();
        }
    }

    @Test
    public void backupFileIsReadableAndContainsTheOldRow() {
        SQLiteDatabase raw = SQLiteDatabase.openOrCreateDatabase(dbFile, null);
        raw.execSQL("CREATE TABLE messages (id INTEGER PRIMARY KEY, content TEXT)");
        raw.execSQL("INSERT INTO messages (id, content) VALUES (1, 'before-upgrade')");
        raw.setVersion(59);

        File backup = DbUpgradeBackup.backupBeforeUpgrade(raw, DbModels.DB_VERSION);
        raw.close();

        assertNotNull("应生成备份文件", backup);
        assertTrue(backup.isFile());
        assertTrue("备份不能为空", backup.length() > 0);
        SQLiteDatabase copy = SQLiteDatabase.openDatabase(
                backup.getPath(), null, SQLiteDatabase.OPEN_READWRITE);
        try {
            assertEquals("before-upgrade", scalar(copy, "SELECT content FROM messages WHERE id=1"));
        } finally {
            copy.close();
        }
    }

    @Test
    public void secondBackupKeepsTheFirstSnapshot() {
        SQLiteDatabase raw = SQLiteDatabase.openOrCreateDatabase(dbFile, null);
        raw.execSQL("CREATE TABLE messages (id INTEGER PRIMARY KEY, content TEXT)");
        raw.execSQL("INSERT INTO messages (id, content) VALUES (1, 'first')");
        raw.setVersion(59);

        File first = DbUpgradeBackup.backupBeforeUpgrade(raw, DbModels.DB_VERSION);
        assertNotNull(first);
        raw.execSQL("INSERT INTO messages (id, content) VALUES (2, 'second')");
        File again = DbUpgradeBackup.backupBeforeUpgrade(raw, DbModels.DB_VERSION);
        raw.close();

        assertEquals("重启后应保留第一次的升级前快照", first.getPath(), again.getPath());
        SQLiteDatabase copy = SQLiteDatabase.openDatabase(
                first.getPath(), null, SQLiteDatabase.OPEN_READWRITE);
        try {
            assertEquals("1", scalar(copy, "SELECT COUNT(*) FROM messages"));
        } finally {
            copy.close();
        }
    }

    // ---------- fixtures ----------

    /** v59 的关键表（只造升级链会读写的列；群聊/知识/记忆都带真实数据）。 */
    private void createV59Database() {
        SQLiteDatabase db = SQLiteDatabase.openOrCreateDatabase(dbFile, null);
        db.execSQL("CREATE TABLE messages ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "role TEXT NOT NULL,"
                + "content TEXT NOT NULL,"
                + "audio_path TEXT,note TEXT,model TEXT,"
                + "total_tokens INTEGER DEFAULT 0,"
                + "asst INTEGER DEFAULT 0,"
                + "mem_done INTEGER DEFAULT 0,"
                + "conversation_id INTEGER,"
                + "created_at INTEGER NOT NULL)");
        db.execSQL("CREATE TABLE memories ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "content TEXT NOT NULL,category TEXT,"
                + "pinned INTEGER DEFAULT 0,"
                + "created_at INTEGER NOT NULL,"
                + "last_used_at INTEGER DEFAULT 0,"
                + "use_count INTEGER DEFAULT 0,"
                + "embedding BLOB,importance REAL DEFAULT 0.5,"
                + "store TEXT DEFAULT 'memory',archived INTEGER DEFAULT 0)");
        db.execSQL("CREATE TABLE knowledge ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "title TEXT,chunk TEXT NOT NULL,source TEXT,"
                + "chunk_index INTEGER DEFAULT 0,embedding BLOB,"
                + "created_at INTEGER NOT NULL)");
        createGmTables(db);
        db.execSQL("INSERT INTO messages "
                + "(id, role, content, total_tokens, asst, mem_done, conversation_id, created_at) "
                + "VALUES (1, 'user', 'hello', 0, 0, 0, 0, 123)");
        db.execSQL("INSERT INTO memories (id, content, category, created_at, store) "
                + "VALUES (1, 'mem', 'cat', 123, 'memory')");
        db.execSQL("INSERT INTO knowledge (id, title, chunk, source, chunk_index, created_at) "
                + "VALUES (1, 'title', 'chunk', 'src', 0, 123)");
        db.execSQL("INSERT INTO gm_rooms (id, title, created_at) VALUES (1, 'room', 123)");
        db.execSQL("INSERT INTO gm_members (id, room_id, name, active, confirmed_round, created_at) "
                + "VALUES (1, 1, '甲', 1, 0, 123)");
        db.setVersion(59);
        db.close();
    }

    /** v63 的 messages 已有 mem_done/asst，但还缺 v64 的 kind/task_id。 */
    private void createV63Database() {
        SQLiteDatabase db = SQLiteDatabase.openOrCreateDatabase(dbFile, null);
        db.execSQL("CREATE TABLE messages ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "role TEXT NOT NULL,content TEXT NOT NULL,"
                + "audio_path TEXT,note TEXT,model TEXT,"
                + "total_tokens INTEGER DEFAULT 0,"
                + "asst INTEGER DEFAULT 0,mem_done INTEGER DEFAULT 0,"
                + "conversation_id INTEGER,created_at INTEGER NOT NULL)");
        createGmTables(db);
        db.execSQL("INSERT INTO messages (id, role, content, created_at) "
                + "VALUES (1, 'user', 'v63-hello', 123)");
        db.setVersion(63);
        db.close();
    }

    /** 群聊两张表：升级链只读 members、只往 rooms 加列，最小可用形状即可。 */
    private void createGmTables(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE gm_rooms ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,title TEXT,"
                + "injected_basic_info TEXT,created_at INTEGER NOT NULL)");
        db.execSQL("CREATE TABLE gm_members ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "room_id INTEGER NOT NULL,name TEXT NOT NULL,"
                + "active INTEGER DEFAULT 1,confirmed_round INTEGER DEFAULT 0,"
                + "created_at INTEGER NOT NULL)");
    }

    // ---------- assertions ----------

    private boolean backupExists() {
        File backup = DbUpgradeBackup.backupFileFor(dbFile, DbModels.DB_VERSION);
        return backup.isFile() && backup.length() > 0;
    }

    private static String scalar(SQLiteDatabase db, String sql) {
        Cursor c = db.rawQuery(sql, null);
        try {
            return c.moveToFirst() ? c.getString(0) : null;
        } finally {
            c.close();
        }
    }

    private static boolean hasColumn(SQLiteDatabase db, String table, String column) {
        Cursor c = db.rawQuery("PRAGMA table_info(" + table + ")", null);
        try {
            while (c.moveToNext()) {
                if (column.equals(c.getString(c.getColumnIndexOrThrow("name")))) return true;
            }
            return false;
        } finally {
            c.close();
        }
    }

    private static boolean hasTable(SQLiteDatabase db, String table) {
        Cursor c = db.rawQuery(
                "SELECT 1 FROM sqlite_master WHERE type='table' AND name=?", new String[]{table});
        try {
            return c.moveToFirst();
        } finally {
            c.close();
        }
    }
}