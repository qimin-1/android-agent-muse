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
 * 锁住第 214 轮与 r611 对知识库检索的拆分：MainActivity.loadKnowledgeContext 只做「库空即返回 →
 * 预算 → 收集 → 拼接」四步；关键词 8 条 / 向量补 5 条（相似度 ≥0.35）/ 预览强制纯关键词 /
 * 已命中不重复 / 第一条无论多长都放进去，这些规则整体搬进 {@code data/KnowledgeSearch}。
 *
 * <p>知识库注入决定「模型能不能看到用户导入的文档」：任何一处变动都会让检索悄悄变空或注入超预算。
 */
public class MainActivityKnowledgeContextStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/MemoryPromptAssembler.java";

    private static final String MAIN_REL = "src/main/java/com/linyuan/app/MainActivity.java";

    private static final String SEARCH_REL = "src/main/java/com/linyuan/app/data/KnowledgeSearch.java";

    private static final String SIG = "    List<String> loadKnowledgeContext(String queryText) {";

    private static final String SIG_BUDGET = "    int knowledgeContextBudget() {";

    private static final String SIG_HITS =
            "    public List<AppDatabase.KnowledgeItem> collect(String queryText, Set<Long> seen) {";

    private static final String SIG_APPEND =
            "    public void append(List<String> result, List<AppDatabase.KnowledgeItem> hits, int budget) {";

    private static final String[] MAIN = {
            "List<String> result = new ArrayList<>();",
            "try {",
            "int total = host.db().countKnowledge();",
            "if (total == 0) {",
            "return result;",
            "}",
            "int budget = knowledgeContextBudget();",
            "java.util.Set<Long> seen = new java.util.HashSet<>();",
            "List<AppDatabase.KnowledgeItem> hits = host.knowledgeSearch().collect(queryText, seen);",
            "host.knowledgeSearch().append(result, hits, budget);",
            "} catch (Exception e) {",
            "android.util.Log.w(\"VC_KB\", \"loadKnowledgeContext error: \" + e.getMessage());",
            "}",
            "return result;",
    };

    private static List<String> cache;

    private static synchronized List<String> sourceLines() {
        if (cache != null) return cache;
        return cache = readLines(find(REL));
    }

    private static File find(String rel) {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, rel);
            if (f.isFile()) return f;
            dir = dir.getParentFile();
        }
        fail(rel + " not found from " + new File("").getAbsolutePath());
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

    private static String read(String rel) {
        try {
            return new String(Files.readAllBytes(find(rel).toPath()), StandardCharsets.UTF_8);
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

    private static String bodyText(String rel, String sig) {
        List<String> lines = readLines(find(rel));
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
    public void budgetStaysRightAfterTheMainMethod() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        int at = signatureAt(lines, SIG_BUDGET);
        assertTrue("budget must follow the main method", at > prev);
    }

    @Test
    public void searchOwnsCollectThenAppend() {
        List<String> lines = readLines(find(SEARCH_REL));
        int collect = signatureAt(lines, SIG_HITS);
        int append = signatureAt(lines, SIG_APPEND);
        assertTrue("collect must come before append", append > collect);
    }

    @Test
    public void budgetKeepsFifthAndFloor() {
        String b = bodyText(REL, SIG_BUDGET);
        assertTrue(b.contains("KnowledgeBudget.fromMemoryStore(host.settings().memoryStoreBudgetTokens)"));
        assertFalse(b.contains(": 8000"));
        assertFalse(b.contains("/ 5"));
        assertFalse(b.contains("if (budget < 500)"));
    }

    @Test
    public void hitsKeepKeywordThenVectorWithDedupe() {
        String b = bodyText(SEARCH_REL, SIG_HITS);
        assertTrue(b.contains("host.db().searchKnowledgeLike(queryText.trim(), 8)"));
        assertTrue(b.contains("if (host.previewNoSideEffects()) {"));
        assertTrue(b.contains("host.markPreviewKnowledgeKeywordOnly();"));
        assertTrue(b.contains("AppSettings settings = host.settings();"));
        assertTrue(b.contains("if (!host.previewNoSideEffects() && settings.memoryUseVector"));
        assertTrue(b.contains("EmbeddingClient.embed(settings, queryText.trim())"));
        assertTrue(b.contains("if (k.embedding == null || seen.contains(k.id)) {"));
        assertTrue(b.contains("int n = Math.min(5, scored.size());"));
        assertTrue(b.contains("if (sim < 0.35d) {"));
        assertTrue(b.contains("hits.add(k);"));
        assertTrue(b.contains("seen.add(k.id);"));
        assertTrue(b.contains("return hits;"));
    }

    @Test
    public void appendKeepsFirstItemAndBudgetBreak() {
        String b = bodyText(SEARCH_REL, SIG_APPEND);
        assertTrue(b.contains("int used = 0;"));
        assertTrue(b.contains("int t = host.estimateTokens(k.chunk);"));
        assertTrue(b.contains("if (used + t > budget && !result.isEmpty()) {"));
        assertTrue(b.contains("k.title != null && !k.title.isEmpty()"));
        assertTrue(b.contains("com.linyuan.app.core.ImportStatusText.documentLabel();"));
        assertTrue(b.contains("result.add(com.linyuan.app.core.ContextBlockText.knowledgeBlock(head, k.chunkIndex, k.chunk));"));
        assertTrue(b.contains("used += t;"));
    }

    @Test
    public void searchDoesNotDependOnMainActivity() {
        String src = read(SEARCH_REL);
        assertFalse(src.contains("import com.linyuan.app.MainActivity"));
        assertFalse(src.contains("MainActivity.this"));
        assertTrue(src.contains("public interface Host {"));
        assertTrue(src.contains("boolean previewNoSideEffects();"));
        assertTrue(src.contains("int estimateTokens(String text);"));
    }

    @Test
    public void mainActivityDelegatesAndFileStaysCrlf() {
        String src = read(MAIN_REL);
        assertTrue(src.contains("private final com.linyuan.app.data.KnowledgeSearch knowledgeSearch ="));
        assertFalse(src.contains("private List<AppDatabase.KnowledgeItem> collectKnowledgeHits("));
        assertFalse(src.contains("private void appendKnowledgeHits("));
        assertTrue("MainActivity.java must stay CRLF", src.contains("\r\n"));
        assertEquals("no bare LF lines allowed in this file",
                src.split("\r\n", -1).length - 1, src.split("\n", -1).length - 1);
        assertFalse("KnowledgeSearch.java must stay LF", read(SEARCH_REL).contains("\r\n"));
    }
}