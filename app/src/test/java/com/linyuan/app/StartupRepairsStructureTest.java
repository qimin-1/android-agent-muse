package com.linyuan.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

/**
 * 锁住第 336 轮把「只跑一次」的记忆/会话修补从 MainActivity 搬进 data/StartupRepairs：会话归属、记忆维度
 * 与画像归位、自述归位、辅助模型思考档位默认值、记忆向量回填、会话边界与伪造思考区块修补。
 *
 * <p>契约：每个方法自带 once 标记、成功才写；失败只记日志、下次启动重试；全部只依赖
 * SharedPreferences / AppDatabase / AppSettings / Executor，不碰 View；辅助档位必须在 loadSettings 前跑。
 */
public class StartupRepairsStructureTest {

    private static final String ACT_REL = "src/main/java/com/linyuan/app/MainActivity.java";

    private static final String REP_REL = "src/main/java/com/linyuan/app/data/StartupRepairs.java";

    private static final String[] SIGS = {
            "    private static List<Long> loadSessionBoundaries(SharedPreferences sp) {",
            "    public static void backfillConversationsOnce(AppDatabase db, SharedPreferences sp, long currentConversationId) {",
            "    public static void migrateMemoryDimsOnce(AppDatabase db, SharedPreferences sp, AppSettings settings) {",
            "    public static void backfillProfileStoreOnce(AppDatabase db, SharedPreferences sp) {",
            "    public static void migrateMisstoredSelfOnce(AppDatabase db, SharedPreferences sp) {",
            "    public static void migrateAuxThinkDefaultsOnce(SharedPreferences sp) {",
            "    public static void backfillMemoryEmbeddingsAsync(AppDatabase db, AppSettings settings, java.util.concurrent.Executor bg) {",
            "    public static void repairSplitSessionOnce(AppDatabase db, SharedPreferences sp) {",
            "    public static void repairFakeGmThinkingOnce(AppDatabase db, SharedPreferences sp) {",
    };

    private static List<String> cacheAct;

    private static List<String> cacheRep;

    private static synchronized List<String> actLines() {
        if (cacheAct == null) cacheAct = readLines(ACT_REL);
        return cacheAct;
    }

    private static synchronized List<String> repLines() {
        if (cacheRep == null) cacheRep = readLines(REP_REL);
        return cacheRep;
    }

    private static List<String> readLines(String rel) {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, rel);
            if (f.isFile()) {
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
            dir = dir.getParentFile();
        }
        fail(rel + " not found from " + new File("").getAbsolutePath());
        return null;
    }

    private static int at(List<String> lines, String sig) {
        int hit = -1;
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i).equals(sig)) {
                if (hit >= 0) fail("duplicate: " + sig.trim());
                hit = i;
            }
        }
        assertTrue("not found: " + sig.trim(), hit >= 0);
        return hit;
    }

    private static String body(List<String> lines, String sig) {
        int open = at(lines, sig);
        int depth = 0;
        for (int j = open; j < lines.size(); j++) {
            depth += count(lines.get(j), '{') - count(lines.get(j), '}');
            if (depth == 0) return String.join("\n", lines.subList(open + 1, j));
        }
        throw new AssertionError("unterminated: " + sig.trim());
    }

    private static int count(String s, char c) {
        int n = 0;
        for (int i = 0; i < s.length(); i++) if (s.charAt(i) == c) n++;
        return n;
    }

    @Test
    public void mainActivityDelegatesAllNineRepairs() {
        String all = String.join("\n", actLines());
        assertTrue(all.contains("StartupRepairs.migrateAuxThinkDefaultsOnce(getSharedPreferences(PREFS, MODE_PRIVATE));"));
        assertTrue(all.contains("StartupRepairs.migrateMemoryDimsOnce(db, getSharedPreferences(PREFS, MODE_PRIVATE), settings);"));
        assertTrue(all.contains("StartupRepairs.repairFakeGmThinkingOnce(db, getSharedPreferences(PREFS, MODE_PRIVATE));"));
        assertTrue(all.contains("StartupRepairs.repairSplitSessionOnce(db, getSharedPreferences(PREFS, MODE_PRIVATE));"));
        assertTrue(all.contains("StartupRepairs.backfillProfileStoreOnce(db, getSharedPreferences(PREFS, MODE_PRIVATE));"));
        assertTrue(all.contains("StartupRepairs.migrateMisstoredSelfOnce(db, getSharedPreferences(PREFS, MODE_PRIVATE));"));
        assertTrue(all.contains("StartupRepairs.backfillMemoryEmbeddingsAsync(db, settings, executor);"));
        assertEquals("two call sites: restore + lazy retry", 2,
                countOccurrences(all, "StartupRepairs.backfillConversationsOnce(db, getSharedPreferences(PREFS, MODE_PRIVATE), currentConversationId);"));
        assertTrue(all.contains("import com.linyuan.app.data.StartupRepairs;"));
    }

    @Test
    public void mainActivityNoLongerDefinesTheRepairs() {
        String all = String.join("\n", actLines());
        for (String gone : new String[]{"private void migrateMemoryDimsOnce()", "private void repairFakeGmThinkingOnce()",
                "private void repairSplitSessionOnce()", "private void backfillConversationsOnce()",
                "private List<Long> loadSessionBoundaries()", "private void backfillMemoryEmbeddingsAsync()",
                "private void backfillProfileStoreOnce()", "private void migrateMisstoredSelfOnce()",
                "private void migrateAuxThinkDefaultsOnce()"}) {
            assertFalse(gone, all.contains(gone));
        }
    }

    @Test
    public void repairsKeepDeclarationOrder() {
        List<String> r = repLines();
        int prev = -1;
        for (String sig : SIGS) {
            int p = at(r, sig);
            assertTrue("order changed at: " + sig.trim(), p > prev);
            prev = p;
        }
        assertTrue(String.join("\n", r).contains("public final class StartupRepairs {"));
    }

    @Test
    public void everyRepairWritesItsOnceFlagOnlyAfterWork() {
        List<String> r = repLines();
        String[] flags = {"msg_conversation_backfill_v1", "memory_dims_v1", "memory_budget_merge_v1",
                "memory_extract_maxtok_v1", "memory_profile_store_backfill_v1", "memory_self_store_fix_v1",
                "aux_think_default_medium_v1", "session_split_repair_v1", "gm_fake_thinking_repair_v1"};
        String all = String.join("\n", r);
        for (String f : flags) {
            assertTrue("missing flag " + f, all.contains("\"" + f + "\""));
        }
        assertTrue("once flags written", countOccurrences(all, "sp.edit().putBoolean(FLAG, true)") >= 6);
        String async = body(r, "    public static void backfillMemoryEmbeddingsAsync(AppDatabase db, AppSettings settings, java.util.concurrent.Executor bg) {");
        assertTrue(async.contains("bg.execute(() -> {"));
        assertFalse("async repair must not use the Activity field", async.contains("bgExecute("));
    }

    @Test
    public void dimensionMigrationKeepsLegacyDefaults() {
        String b = body(repLines(), "    public static void migrateMemoryDimsOnce(AppDatabase db, SharedPreferences sp, AppSettings settings) {");
        assertTrue(b.contains("if (cur == 2000 || cur == 3000) {"));
        assertTrue(b.contains("sp.edit().putInt(\"memoryExtractMaxTokens\", 110000).apply();"));
        assertTrue(b.contains("if (sp.getInt(\"memoryStoreBudgetTokens\", 0) == 300000) {"));
        assertTrue(b.contains("sp.edit().putInt(\"memoryStoreBudgetTokens\", 350000).apply();"));
        assertTrue(b.contains("int moved = db.migrateUserDimToLongTerm();"));
        assertTrue(b.contains("int self = db.migrateSelfDim();"));
    }

    @Test
    public void auxThinkDefaultsOnlyRewriteTheOldZero() {
        String b = body(repLines(), "    public static void migrateAuxThinkDefaultsOnce(SharedPreferences sp) {");
        assertTrue(b.contains("for (String k : new String[]{\"personaThinkLevel\", \"memoryThinkLevel\", \"compactThinkLevel\"}) {"));
        assertTrue(b.contains("if (sp.getInt(k, 0) == ReasoningNegotiator.LEVEL_OFF) {"));
        assertTrue(b.contains("ed.putInt(k, ReasoningNegotiator.LEVEL_MEDIUM);"));
    }

    @Test
    public void vectorBackfillKeepsBatchCapsAndPacing() {
        String b = body(repLines(), "    public static void backfillMemoryEmbeddingsAsync(AppDatabase db, AppSettings settings, java.util.concurrent.Executor bg) {");
        assertTrue(b.contains("if (!settings.memoryUseVector) return;"));
        assertTrue(b.contains("int missing = db.countMemoriesWithoutEmbedding();"));
        assertTrue(b.contains("for (int batch = 0; batch < 20; batch++) {"));
        assertTrue(b.contains("List<AppDatabase.MemoryItem> todo = db.listMemoriesWithoutEmbedding(20);"));
        assertTrue(b.contains("db.updateMemoryEmbedding(m.id, EmbeddingClient.floatsToBytes(vec));"));
        assertTrue(b.contains("try { Thread.sleep(300); } catch (InterruptedException ignored) { break; }"));
        assertTrue(b.contains("if (okThisBatch == 0) break;"));
    }

    @Test
    public void sessionAndThinkingRepairsKeepTheirJudgements() {
        String split = body(repLines(), "    public static void repairSplitSessionOnce(AppDatabase db, SharedPreferences sp) {");
        assertTrue(split.contains("if (b == null || b <= 1) continue;"));
        assertTrue(split.contains("\"assistant\".equals(db.getMessageRole(b))"));
        assertTrue(split.contains("\"user\".equals(db.getMessageRole(b - 1))"));
        assertTrue(split.contains("nb = b - 1;"));
        assertTrue(split.contains("sp.edit().putString(\"sessionBoundaries\", sb.toString())"));
        String fake = body(repLines(), "    public static void repairFakeGmThinkingOnce(AppDatabase db, SharedPreferences sp) {");
        assertTrue(fake.contains("int ti = raw.indexOf(\"@@THINKING:\");"));
        assertTrue(fake.contains("boolean truncatedPreview = th.length() == 81 && th.endsWith(\"…\");"));
        assertTrue(fake.contains("boolean duplicateOfSpeech = !th.isEmpty() && th.equals(speech);"));
        assertTrue(fake.contains("db.updateGmMessageContent(mid, patched.trim());"));
    }

    @Test
    public void repairsDoNotTouchViews() {
        String all = String.join("\n", repLines());
        assertTrue(all.contains("private StartupRepairs() { }"));
        assertFalse(all.contains("extends Activity"));
        assertFalse(all.contains("Activity activity"));
        assertFalse(all.contains("View "));
        assertFalse(all.contains("toast("));
        assertFalse(all.contains("runOnUiThread"));
    }

    @Test
    public void filesKeepOneConsistentLineEnding() {
        for (String rel : new String[]{ACT_REL, REP_REL}) {
            File dir = new File("").getAbsoluteFile();
            boolean found = false;
            for (int i = 0; i < 10 && dir != null; i++) {
                File f = new File(dir, rel);
                if (f.isFile()) {
                    try {
                        String text = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
                        int crlf = text.split("\r\n", -1).length - 1;
                        int lf = text.split("\n", -1).length - 1;
                        if (crlf > 0) assertEquals("no bare LF allowed when CRLF is used: " + rel, crlf, lf);
                        else assertEquals("no stray CR when LF is used: " + rel, 0, text.split("\r", -1).length - 1);
                    } catch (Exception e) {
                        throw new RuntimeException(e);
                    }
                    found = true;
                    break;
                }
                dir = dir.getParentFile();
            }
            assertTrue(rel + " not found", found);
        }
    }

    private static int countOccurrences(String haystack, String needle) {
        int n = 0;
        int i = 0;
        while ((i = haystack.indexOf(needle, i)) >= 0) {
            n++;
            i += needle.length();
        }
        return n;
    }
}