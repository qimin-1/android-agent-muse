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
 * 锁住第 216 轮对 MainActivity.loadMemoryContents 的拆分：原来 57 行里连做「开关/预算 → 取全部记忆 →
 * 查询向量 → 排序（置顶/用户维/时间衰减）→ 三池预算填充 → 实体块 → 知识库合并」，现在主方法只留
 * 守卫、预算、四段调用。
 *
 * <p>长期记忆是每轮都注入的：排序必须先置顶再用户维再打分降序、三池（memory/user/self）各自独立预算、
 * 单池第一条无论多长都要进（`used > 0`）、实体块要跳过 "null" 字符串属性。任一处变动都会让记忆注入
 * 变空或超预算。
 */
public class MainActivityMemoryContentsStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/MemoryPromptAssembler.java";

    private static final String SIG = "    List<String> loadMemoryContents(String queryText) {";

    private static final String SIG_SORT =
            "    private void sortMemoriesForInjection(List<AppDatabase.MemoryItem> items, String queryText) {";

    private static final String SIG_ITEMS =
            "    private void appendMemoryItems(List<String> result, List<AppDatabase.MemoryItem> items,";

    private static final String SIG_ENTITY = "    private void appendEntityBlock(List<String> result) {";

    private static final String[] MAIN = {
            "List<String> result = new ArrayList<>();",
            "if (!host.settings().memoryEnabled) {",
            "return result;",
            "}",
            "int budgetMemory = host.longTermBudget();",
            "int budgetUser = budgetMemory;",
            "int budgetSelf = host.settings().selfStoreBudgetTokens > 0",
            "? host.settings().selfStoreBudgetTokens : 100000;",
            "List<AppDatabase.MemoryItem> items = host.db().listAllMemoriesWithEmbeddings(1000);",
            "sortMemoriesForInjection(items, queryText);",
            "appendMemoryItems(result, items, budgetMemory, budgetUser, budgetSelf);",
            "appendEntityBlock(result);",
            "List<String> kb = loadKnowledgeContext(queryText);",
            "result.addAll(kb);",
            "return result;",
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
        fail("MainActivity.java not found from " + new File("").getAbsolutePath());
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
    public void mainOnlyGuardsBudgetsAndCallsFourSteps() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("loadMemoryContents must stay small (was 57 lines): " + b.size(), b.size() <= 18);
        assertEquals("main statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerSortsOrFills() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("main must not embed", all.contains("EmbeddingClient.embed("));
        assertFalse("main must not sort", all.contains("Collections.sort("));
        assertFalse("main must not format memories", all.contains("result.add(\"[\""));
        assertFalse("main must not touch entities", all.contains("[实体:"));
    }

    @Test
    public void helpersFollowTheMainMethodInPipelineOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_SORT, SIG_ITEMS, SIG_ENTITY}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void sortKeepsPinnedThenUserDimThenScore() {
        String b = bodyText(SIG_SORT);
        assertTrue(b.contains("if (host.settings().memoryUseVector && queryText != null && !queryText.trim().isEmpty()) {"));
        assertTrue(b.contains("queryVec = EmbeddingClient.embed(host.settings(), queryText.trim());"));
        assertTrue(b.contains(
                "com.linyuan.app.core.EmbeddingLogText.memoryQueryVectorFailed(e.getMessage())"));
        assertTrue(b.contains("host.settings().memoryTimeDecay > 0 ? host.settings().memoryTimeDecay : 0.95"));
        assertTrue(b.contains("if (a.pinned != b.pinned) {"));
        assertTrue(b.contains("return a.pinned ? -1 : 1;"));
        assertTrue(b.contains("if (aProfile != bProfile) {"));
        assertTrue(b.contains("return aProfile ? -1 : 1;"));
        assertTrue(b.contains("return Double.compare(scoreB, scoreA);"));
    }

    @Test
    public void itemsKeepThreePoolsAndFirstAlwaysIn() {
        String b = bodyText(SIG_ITEMS);
        assertTrue(b.contains("int usedMemory = 0;"));
        assertTrue(b.contains("int usedUser = 0;"));
        assertTrue(b.contains("int usedSelf = 0;"));
        assertTrue(b.contains("String store = item.store == null ? \"memory\" : item.store;"));
        assertTrue(b.contains("if (\"user\".equals(store)) {"));
        assertTrue(b.contains("used = usedUser;"));
        assertTrue(b.contains("else if (\"self\".equals(store)) {"));
        assertTrue(b.contains("used = usedSelf;"));
        assertTrue(b.contains("used = usedMemory;"));
        assertTrue(b.contains("cap = budgetMemory;"));
        assertTrue(b.contains("if (used + t > cap && used > 0) {"));
        assertTrue(b.contains("continue;"));
        assertTrue(b.contains("result.add(\"[\" + item.category + \"] \" + item.content);"));
        assertTrue(b.contains("host.db().touchMemory(item.id);"));
        assertTrue(b.contains("usedUser += t;"));
        assertTrue(b.contains("usedSelf += t;"));
        assertTrue(b.contains("usedMemory += t;"));
    }

    @Test
    public void entityBlockKeepsNullAttributeGuard() {
        String b = bodyText(SIG_ENTITY);
        assertTrue(b.contains("if (host.settings().entityEnabled) {"));
        assertTrue(b.contains("List<AppDatabase.EntityItem> entities = host.db().listEntities(100);"));
        assertTrue(b.contains("ContextBlockText.entityBlock("
                + "ent.type, ent.name, ent.attributes)"));
        assertFalse(b.contains("!ent.attributes.equals(\"null\")"));
        assertFalse(b.contains("\" — \" + ent.attributes"));
        assertTrue(b.contains("host.db().touchEntity(ent.id);"));
    }

    @Test
    public void fileStaysCrlf() {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, REL);
            if (f.isFile()) {
                try {
                    String text = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
                    assertTrue("MemoryPromptAssembler.java must stay LF", !text.contains("\r\n"));
                    assertEquals("no stray CR when LF is used", 0, text.split("\r", -1).length - 1);
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
                return;
            }
            dir = dir.getParentFile();
        }
        fail("MemoryPromptAssembler.java not found");
    }
}