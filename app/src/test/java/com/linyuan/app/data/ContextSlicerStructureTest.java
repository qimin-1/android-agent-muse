package com.linyuan.app.data;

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
 * 锁住 r612：会话上下文切窗从 MainActivity 外提到 {@code data/ContextSlicer}。
 * 读最近 1000 条 → 去锚点 → 从最新往回按 token 预算保留（第一条无论多长都留）→
 * 允许时后台压缩 → 摘要在最前并改写成 user 角色。顺序与参数一处都不能变。
 */
public class ContextSlicerStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/data/ContextSlicer.java";

    private static final String MAIN_REL = "src/main/java/com/linyuan/app/MainActivity.java";

    private static final String BUILD = "    public List<AppDatabase.MessageItem> build(long excludeId, boolean allowCompaction) {";

    private static final String TRIM =
            "    private List<AppDatabase.MessageItem> trimToBudget(List<AppDatabase.MessageItem> recent, int budget) {";

    private static final String COMPACT =
            "    private void compactLater(List<AppDatabase.MessageItem> recent, AppSettings settings) {";

    private static final String SUMMARIES =
            "    private List<AppDatabase.MessageItem> withSummaries(List<AppDatabase.MessageItem> recent,";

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

    private static String bodyText(String sig) {
        List<String> lines = sourceLines();
        return String.join("\n", bodyAt(lines, signatureAt(lines, sig)));
    }

    private static int occurrences(String text, String needle) {
        int n = 0;
        int at = text.indexOf(needle);
        while (at >= 0) {
            n++;
            at = text.indexOf(needle, at + needle.length());
        }
        return n;
    }

    @Test
    public void buildReadsDropsTrimsCompactsThenSummarizes() {
        String b = bodyText(BUILD);
        assertTrue(b.contains("host.db().listRecentMessagesInConversation(host.conversationId(), 1000)"));
        assertTrue(b.contains("if (recent.get(i).id == excludeId) {"));
        assertTrue(b.contains("int budget = settings.shortTermBudgetTokens > 0 ? settings.shortTermBudgetTokens : 400000;"));
        assertTrue(b.contains("List<AppDatabase.MessageItem> keptRev = trimToBudget(recent, budget);"));
        assertTrue(b.contains("if (allowCompaction && settings.compactEnabled) {"));
        assertTrue(b.contains("compactLater(recent, settings);"));
        assertTrue(b.contains("return withSummaries(recent, keptRev);"));
        assertTrue("trim must run before compaction",
                b.indexOf("trimToBudget(recent, budget)") < b.indexOf("compactLater(recent, settings)"));
    }

    @Test
    public void trimKeepsNewestAndAlwaysLetsOneIn() {
        String b = bodyText(TRIM);
        assertTrue(b.contains("for (int i = recent.size() - 1; i >= 0; i--) {"));
        assertTrue(b.contains("int t = host.estimateTokens(recent.get(i).content);"));
        assertTrue(b.contains("if (used + t > budget && !keptRev.isEmpty()) {"));
        assertTrue(b.contains("keptRev.add(recent.get(i));"));
        assertTrue(b.contains("used += t;"));
        assertTrue(b.contains("Collections.reverse(keptRev);"));
    }

    @Test
    public void compactionRunsInBackgroundWithFortyMessages() {
        String b = bodyText(COMPACT);
        assertTrue(b.contains("final List<AppDatabase.MessageItem> forCompact = new ArrayList<>(recent);"));
        assertTrue(b.contains("final AppSettings st = settings;"));
        assertTrue(b.contains("final long compactConvId = host.conversationId();"));
        assertTrue(b.contains("host.runBg(() -> {"));
        assertTrue(b.contains("Compactor.compactIfNeeded(host.context(), st, host.db(), forCompact, 40, compactConvId);"));
        assertTrue(b.contains("catch (Exception ignored) {"));
    }

    @Test
    public void summariesBecomeUserRoleAheadOfKeptMessages() {
        String b = bodyText(SUMMARIES);
        assertTrue(b.contains("if (Compactor.ROLE_SUMMARY.equals(m.role)) {"));
        assertTrue(b.contains("new AppDatabase.MessageItem(m.id, \"user\","));
        assertTrue(b.contains("CompactionPrompt.summaryPrefix() + AiClient.stripMarkersPublic(m.content),"));
        assertTrue(b.contains("null, m.createdAt));"));
        assertTrue(b.contains("if (Compactor.ROLE_SUMMARY.equals(m.role)) {"));
        assertTrue(b.contains("alreadyUsed += host.estimateTokens(m.content);"));
    }

    @Test
    public void hostIsTheOnlyActivityCoupling() {
        String src = read(REL);
        assertFalse(src.contains("import com.linyuan.app.MainActivity"));
        assertFalse(src.contains("MainActivity.this"));
        assertTrue(src.contains("public interface Host {"));
        assertTrue(src.contains("long conversationId();"));
        assertTrue(src.contains("int estimateTokens(String text);"));
        assertTrue(src.contains("void runBg(Runnable task);"));
    }

    @Test
    public void mainActivityDelegatesAndDropsOldSlicer() {
        String src = read(MAIN_REL);
        String chatMedia = read("src/main/java/com/linyuan/app/MainChatMedia.java");
        assertTrue(src.contains("private final com.linyuan.app.data.ContextSlicer contextSlicer ="));
        assertEquals(3, occurrences(src, "contextSlicer.build("));
        assertEquals(5, occurrences(chatMedia, "host.contextSlice("));
        assertFalse(src.contains("buildContextByTokenBudget"));
        assertFalse(src.contains("private List<AppDatabase.MessageItem> buildContextByTokenBudget"));
    }

    @Test
    public void fileStaysLf() {
        assertTrue("ContextSlicer.java must stay LF", !read(REL).contains("\r\n"));
    }
}