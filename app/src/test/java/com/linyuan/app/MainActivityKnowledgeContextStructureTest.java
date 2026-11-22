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
 * 锁住第 214 轮对 MainActivity.loadKnowledgeContext 的拆分：原来 60 行里连做「库空即返回 → 预算 →
 * 关键词命中 8 条 → 向量补 5 条（相似度 ≥0.35）→ 按预算拼文本」，现在主方法只做守卫与三段调用。
 *
 * <p>知识库注入决定「模型能不能看到用户导入的文档」：预算最低 500 token、预览时强制纯关键词、
 * 向量只在非预览且开启时算、已命中的 id 不重复补、第一条无论多长都要放进去。任何一处变动都会让
 * 检索悄悄变空或注入超预算。
 */
public class MainActivityKnowledgeContextStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/MainActivity.java";

    private static final String SIG = "    private List<String> loadKnowledgeContext(String queryText) {";

    private static final String SIG_BUDGET = "    private int knowledgeContextBudget() {";

    private static final String SIG_HITS =
            "    private List<AppDatabase.KnowledgeItem> collectKnowledgeHits(String queryText, java.util.Set<Long> seen) {";

    private static final String SIG_APPEND =
            "    private void appendKnowledgeHits(List<String> result, List<AppDatabase.KnowledgeItem> hits, int budget) {";

    private static final String[] MAIN = {
            "List<String> result = new ArrayList<>();",
            "try {",
            "int total = db.countKnowledge();",
            "if (total == 0) return result;",
            "int budget = knowledgeContextBudget();",
            "java.util.Set<Long> seen = new java.util.HashSet<>();",
            "List<AppDatabase.KnowledgeItem> hits = collectKnowledgeHits(queryText, seen);",
            "appendKnowledgeHits(result, hits, budget);",
            "} catch (Exception e) {",
            "android.util.Log.w(\"VC_KB\", \"loadKnowledgeContext error: \" + e.getMessage());",
            "}",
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
    public void mainOnlyGuardsAndCallsThreeSteps() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("loadKnowledgeContext must stay small (was 60 lines): " + b.size(), b.size() <= 16);
        assertEquals("main statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerSearchesOrScores() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("main must not query keywords", all.contains("searchKnowledgeLike("));
        assertFalse("main must not embed", all.contains("EmbeddingClient.embed("));
        assertFalse("main must not format hits", all.contains("[知识库 "));
    }

    @Test
    public void helpersFollowTheMainMethodInPipelineOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_BUDGET, SIG_HITS, SIG_APPEND}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void budgetKeepsFifthAndFloor() {
        String b = bodyText(SIG_BUDGET);
        assertTrue(b.contains("KnowledgeBudget.fromMemoryStore(settings.memoryStoreBudgetTokens)"));
        assertFalse(b.contains(": 8000"));
        assertFalse(b.contains("/ 5"));
        assertFalse(b.contains("if (budget < 500)"));
    }

    @Test
    public void hitsKeepKeywordThenVectorWithDedupe() {
        String b = bodyText(SIG_HITS);
        assertTrue(b.contains("db.searchKnowledgeLike(queryText.trim(), 8)"));
        assertTrue(b.contains("for (AppDatabase.KnowledgeItem k : hits) seen.add(k.id);"));
        assertTrue(b.contains("if (previewNoSideEffects) previewKnowledgeKeywordOnly = true;"));
        assertTrue(b.contains("if (!previewNoSideEffects && settings.memoryUseVector"));
        assertTrue(b.contains("EmbeddingClient.embed(settings, queryText.trim())"));
        assertTrue(b.contains("if (k.embedding == null || seen.contains(k.id)) continue;"));
        assertTrue(b.contains("int n = Math.min(5, scored.size());"));
        assertTrue(b.contains("if (sim < 0.35d) continue;"));
        assertTrue(b.contains("hits.add(k);"));
        assertTrue(b.contains("seen.add(k.id);"));
        assertTrue(b.contains("return hits;"));
    }

    @Test
    public void appendKeepsFirstItemAndBudgetBreak() {
        String b = bodyText(SIG_APPEND);
        assertTrue(b.contains("int used = 0;"));
        assertTrue(b.contains("int t = estimateTokens(k.chunk);"));
        assertTrue(b.contains("if (used + t > budget && !result.isEmpty()) break;"));
        assertTrue(b.contains("k.title != null && !k.title.isEmpty() ? k.title : "
                + "com.linyuan.app.core.ImportStatusText.documentLabel()"));
        assertTrue(b.contains("result.add(com.linyuan.app.core.ContextBlockText.knowledgeBlock("
                + "head, k.chunkIndex, k.chunk));"));
        assertTrue(b.contains("used += t;"));
    }

    @Test
    public void fileStaysCrlf() {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, REL);
            if (f.isFile()) {
                try {
                    String text = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
                    assertTrue("MainActivity.java must stay CRLF", text.contains("\r\n"));
                    assertEquals("no bare LF lines allowed in this file",
                            text.split("\r\n", -1).length - 1, text.split("\n", -1).length - 1);
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
                return;
            }
            dir = dir.getParentFile();
        }
        fail("MainActivity.java not found");
    }
}