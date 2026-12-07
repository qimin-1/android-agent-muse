package com.linyuan.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.Test;

/**
 * 锁住第 232 轮对 DbSchema.onCreate 的拆分：原来 173 行里把 messages / memories+entities+fts /
 * knowledge / 群聊四表 / gm_providers 的 DDL 全内联，现在按主题抽成 5 个私有方法，onCreate 只剩顺序。
 *
 * <p>建表顺序在 SQLite 上不重要，但列定义一个字都不能错：老库升级后 EF 迁移也靠这些列名。结构测试
 * 钉住每张表的关键列、索引与「fts5 失败要吞异常」的既有语义。
 */
public class DbSchemaOnCreateStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/data/DbSchema.java";

    private static final String SIG = "    static void onCreate(SQLiteDatabase db) {";

    private static final String SIG_MESSAGES = "    private static void createMessagesTable(SQLiteDatabase db) {";

    private static final String SIG_MEMORY = "    private static void createMemoryTables(SQLiteDatabase db) {";

    private static final String SIG_KNOWLEDGE = "    private static void createKnowledgeTables(SQLiteDatabase db) {";

    private static final String SIG_GROUP = "    private static void createGroupChatTables(SQLiteDatabase db) {";

    private static final String SIG_PROVIDERS = "    private static void createGmProvidersTable(SQLiteDatabase db) {";

    private static final String[] MAIN = {
            "createMessagesTable(db);",
            "DbAuxTables.createDshCompanionTables(db);",
            "createPhoneEventsTable(db);",
            "createPhoneAggregateTables(db);",
            "createPhoneNotificationsTable(db);",
            "createUserDocsTable(db);",
            "createTapScriptsTable(db);",
            "createPerceptionTables(db);",
            "createMemoryTables(db);",
            "createKnowledgeTables(db);",
            "DbAuxTables.createDiaryTable(db);",
            "DbAuxTables.createWebLinksTable(db);",
            "DbAuxTables.createWebLoginsTable(db);",
            "createGroupChatTables(db);",
            "createGmInquiryTable(db);",
            "try { createScheduledTasksTable(db); } catch (Exception e) {",
            "android.util.Log.w(\"VC_DB\", \"建 scheduled_tasks 表失败: \" + e.getMessage());",
            "}",
            "createGmProvidersTable(db);",
            "DbAuxTables.createGmBasicInfoTable(db);",
            "DbAuxTables.createGmQaArchiveTable(db);",
            "DbAuxTables.createGmAgentMemoryTable(db);",
            "DbAuxTables.createGmMaterialPoolTable(db);",
            "DbAuxTables.createGmCitationsTable(db);",
    };

    private static List<String> cache;

    private static synchronized List<String> sourceLines() {
        if (cache != null) return cache;
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, REL);
            if (f.isFile()) return cache = readLines(f);
            dir = dir.getParentFile();
        }
        fail("DbSchema.java not found from " + new File("").getAbsolutePath());
        return null;
    }

    private static List<String> readLines(File f) {
        try {
            String text = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
            List<String> out = new ArrayList<String>();
            for (String line : text.split("\n", -1)) {
                out.add(line.endsWith("\r") ? line.substring(0, line.length() - 1) : line);
            }
            return out;
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private static int signatureAt(List<String> lines, String sig) {
        int hit = -1;
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i).equals(sig)) {
                if (hit >= 0) fail("signature appears more than once: " + sig.trim());
                hit = i;
            }
        }
        assertTrue("method not found: " + sig.trim(), hit >= 0);
        return hit;
    }

    private static List<String> bodyAt(List<String> lines, int decl) {
        int open = decl;
        while (!lines.get(open).trim().endsWith("{")) open++;
        int depth = 0;
        for (int j = open; j < lines.size(); j++) {
            depth += count(lines.get(j), '{') - count(lines.get(j), '}');
            if (depth == 0) return lines.subList(open + 1, j);
        }
        throw new AssertionError("unterminated method at line " + (decl + 1));
    }

    private static int count(String s, char c) {
        int n = 0;
        for (int i = 0; i < s.length(); i++) if (s.charAt(i) == c) n++;
        return n;
    }

    private static List<String> statements(List<String> body) {
        List<String> out = new ArrayList<String>();
        for (String l : body) if (!l.trim().isEmpty()) out.add(l.trim());
        return out;
    }

    private static String bodyText(String sig) {
        List<String> lines = sourceLines();
        return String.join("\n", bodyAt(lines, signatureAt(lines, sig)));
    }

    @Test
    public void onCreateOnlySequencesTheBuilders() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("onCreate must stay small (was 173 lines): " + b.size(), b.size() <= 42);
        assertEquals("onCreate statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void onCreateNoLongerHoldsDdl() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("onCreate must not hold DDL", all.contains("CREATE TABLE"));
        assertFalse("onCreate must not hold indexes", all.contains("CREATE INDEX"));
    }

    @Test
    public void buildersFollowOnCreateInOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_MESSAGES, SIG_MEMORY, SIG_KNOWLEDGE, SIG_GROUP, SIG_PROVIDERS}) {
            int at = signatureAt(lines, sig);
            assertTrue("builder must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void messagesTableKeepsColumnsAndIndex() {
        String b = bodyText(SIG_MESSAGES);
        assertTrue(b.contains("CREATE TABLE messages ("));
        for (String col : new String[]{"role TEXT NOT NULL", "content TEXT NOT NULL", "audio_path TEXT",
                "mem_done INTEGER DEFAULT 0", "conversation_id INTEGER", "kind INTEGER DEFAULT 0",
                "task_id TEXT", "created_at INTEGER NOT NULL"}) {
            assertTrue("messages must keep column: " + col, b.contains(col));
        }
        assertTrue(b.contains("CREATE INDEX IF NOT EXISTS idx_messages_conv ON messages(conversation_id, id)"));
    }

    @Test
    public void memoryTablesKeepEmbeddingStoreAndFts() {
        String b = bodyText(SIG_MEMORY);
        assertTrue(b.contains("CREATE TABLE memories ("));
        for (String col : new String[]{"embedding BLOB", "importance REAL DEFAULT 0.5",
                "store TEXT DEFAULT 'memory'", "archived INTEGER DEFAULT 0"}) {
            assertTrue("memories must keep column: " + col, b.contains(col));
        }
        assertTrue(b.contains("CREATE TABLE entities ("));
        assertTrue(b.contains("CREATE INDEX IF NOT EXISTS idx_entities_name ON entities(name)"));
        assertTrue(b.contains("memories_fts USING fts5(content, category, tokenize='unicode61')"));
        assertTrue(b.contains("messages_fts USING fts5(content, tokenize='unicode61')"));
        assertEquals("fts failures must stay swallowed", 2,
                b.split("catch \\(Exception ignored\\) \\{\\}", -1).length - 1);
    }

    @Test
    public void knowledgeTableKeepsSentAt() {
        String b = bodyText(SIG_KNOWLEDGE);
        assertTrue(b.contains("CREATE TABLE IF NOT EXISTS knowledge ("));
        assertTrue(b.contains("sent_at INTEGER DEFAULT 0"));
        assertTrue(b.contains("idx_knowledge_title ON knowledge(title)"));
        assertTrue(b.contains("knowledge_fts USING fts5(chunk, tokenize='unicode61')"));
    }

    @Test
    public void groupChatTablesKeepFourTablesAndIndexes() {
        String b = bodyText(SIG_GROUP)
                + bodyText("    private static void createGmRoomTable(SQLiteDatabase db) {")
                + bodyText("    private static void createGmMemberTable(SQLiteDatabase db) {")
                + bodyText("    private static void createGmMessageAndDocTables(SQLiteDatabase db) {");
        for (String t : new String[]{"gm_rooms", "gm_members", "gm_messages", "gm_docs"}) {
            assertTrue("must create " + t, b.contains("CREATE TABLE IF NOT EXISTS " + t + " ("));
        }
        assertTrue(b.contains("speak_interval_max_sec INTEGER DEFAULT 120"));
        assertTrue(b.contains("injected_basic_info TEXT"));
        assertTrue(b.contains("confirmed_round INTEGER DEFAULT 0"));
        assertTrue(b.contains("completion_tokens INTEGER DEFAULT 0"));
        assertTrue(b.contains("idx_gm_members_room ON gm_members(room_id)"));
        assertTrue(b.contains("idx_gm_messages_room ON gm_messages(room_id, id)"));
        assertTrue(b.contains("idx_gm_docs_room ON gm_docs(room_id, id)"));
    }

    @Test
    public void providersTableKeepsColumns() {
        String b = bodyText(SIG_PROVIDERS);
        assertTrue(b.contains("CREATE TABLE IF NOT EXISTS gm_providers ("));
        assertTrue(b.contains("base_url TEXT NOT NULL"));
        assertTrue(b.contains("models TEXT"));
    }

    @Test
    public void fileStaysCrlf() {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, REL);
            if (f.isFile()) {
                try {
                    String text = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
                    assertTrue("DbSchema.java must stay CRLF", text.contains("\r\n"));
                    assertEquals("no bare LF lines allowed in this file",
                            text.split("\r\n", -1).length - 1, text.split("\n", -1).length - 1);
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
                return;
            }
            dir = dir.getParentFile();
        }
        fail("DbSchema.java not found");
    }
}