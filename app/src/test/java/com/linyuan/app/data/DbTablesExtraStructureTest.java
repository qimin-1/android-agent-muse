package com.linyuan.app.data;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import org.junit.Test;

/**
 * 锁住 r624：后期新增表与确认轮回填从 {@code data/DbSchema} 外提到 {@code data/DbTablesExtra}。
 * DDL 与回填 SQL 必须逐字保留；DbSchema 通过静态导入保持调用点不变；AppDatabase/DbModels 的三处
 * ensure* 直接调新类。
 */
public class DbTablesExtraStructureTest {

    private static final String SCHEMA = "src/main/java/com/linyuan/app/data/DbSchema.java";

    private static final String EXTRA = "src/main/java/com/linyuan/app/data/DbTablesExtra.java";

    private static final String DB = "src/main/java/com/linyuan/app/data/AppDatabase.java";

    /** r631 起 ensure* / onCreate 之类的建表入口搬到 DbModels 基类。 */
    private static final String MODELS = "src/main/java/com/linyuan/app/data/DbModels.java";

    private static String read(String rel) {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, rel);
            if (f.isFile()) {
                try {
                    return new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
            }
            dir = dir.getParentFile();
        }
        fail(rel + " not found from " + new File("").getAbsolutePath());
        return "";
    }

    @Test
    public void schemaDelegatesViaStaticImports() {
        String schema = read(SCHEMA);
        assertFalse(schema.contains("static void createUserDocsTable"));
        assertFalse(schema.contains("static void backfillConfirmedRounds"));
        assertTrue(schema.contains("import static com.linyuan.app.data.DbTablesExtra.createUserDocsTable;"));
        assertTrue(schema.contains("import static com.linyuan.app.data.DbTablesExtra.addColumnIfMissing;"));
        // 调用点保持裸名，onCreate 的语句顺序不受影响
        assertTrue(schema.contains("createUserDocsTable(db);"));
        assertTrue(schema.contains("addColumnIfMissing(db,"));
    }

    @Test
    public void extraKeepsAllTenEntries() {
        String extra = read(EXTRA);
        for (String method : new String[]{"backfillConfirmedRounds", "addColumnIfMissing", "createUserDocsTable",
                "createTapScriptsTable", "createPhoneAggregateTables", "createPhoneNotificationsTable",
                "createPhoneEventsTable", "createGmInquiryTable", "createScheduledTasksTable",
                "createPerceptionTables"}) {
            assertTrue(method + " missing", extra.contains("static void " + method + "("));
        }
    }

    @Test
    public void ddlAndBackfillAreByteIdentical() {
        String extra = read(EXTRA);
        assertTrue(extra.contains("CREATE TABLE IF NOT EXISTS user_docs ("));
        assertTrue(extra.contains("CREATE TABLE IF NOT EXISTS scheduled_tasks ("));
        assertTrue(extra.contains("CREATE TABLE IF NOT EXISTS perception_archive ("));
        assertTrue(extra.contains("CREATE INDEX IF NOT EXISTS idx_sched_enabled ON scheduled_tasks(enabled, id)"));
        assertTrue(extra.contains("UPDATE gm_members SET confirmed_round=1 WHERE id IN ("));
        assertTrue(extra.contains("AND g.content LIKE '%@@CONFIRM:1%'"));
    }

    @Test
    public void appDatabaseCallsTheNewOwner() {
        String db = read(DB) + "\n" + read(MODELS);
        assertFalse(db.contains("DbSchema.createUserDocsTable"));
        assertFalse(db.contains("DbSchema.createTapScriptsTable"));
        assertFalse(db.contains("DbSchema.createScheduledTasksTable"));
        assertTrue(db.contains("DbTablesExtra.createUserDocsTable("));
        assertTrue(db.contains("DbTablesExtra.createTapScriptsTable("));
        assertTrue(db.contains("DbTablesExtra.createScheduledTasksTable("));
    }
}