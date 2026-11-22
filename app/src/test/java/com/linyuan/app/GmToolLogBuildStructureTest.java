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
 * 锁住第 310 轮对 GmToolLog.build 的拆分：原来 70 行一段走完「扫消息取 @@TOOLS 段、分调用行/资料行、按 token
 * 预算截断资料正文、拼超预算提示」，现在取行、截断、提示各成一个方法，主方法只剩早退判断与转交。
 *
 * <p>工具日志契约：只认非 system 且含 @@TOOLS: 的消息；先剥尾部最终标记与 @@THINKING: 之后再按行分，行首「└」
 * 记资料、其余记调用；无调用也无资料、或无资料、或只要调用时都返回空 dropped；预算
 * TOOLS_DETAIL_TOKEN_CAP 减去已用摘要 token；保留最早能放下的资料行，后面的移入共享资料池并给出提示。
 */
public class GmToolLogBuildStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/groupchat/GmToolLog.java";

    private static final String SIG = "   static Result build(List<AppDatabase.GmMessage> own, boolean onlyCalls, long digestTok) {";

    private static final String SIG_COLLECT = "   private static void collectToolLines(List<AppDatabase.GmMessage> own, StringBuilder calls,";

    private static final String SIG_CAP = "   private static Result capToolDetails(StringBuilder calls, StringBuilder details, long cap) {";

    private static final String SIG_NOTICE = "   private static void appendDroppedNotice(StringBuilder out, long cap, int keptLines, long retainedTok,";

    private static final String[] MAIN = {
            "if (own == null) return Result.empty();",
            "StringBuilder calls = new StringBuilder();",
            "StringBuilder details = new StringBuilder();",
            "collectToolLines(own, calls, details);",
            "if (calls.length() == 0 && details.length() == 0) return Result.empty();",
            "if (details.length() == 0) return new Result(calls.toString(), Collections.<String>emptyList(), 0, 0L);",
            "if (onlyCalls) return new Result(calls.toString(), Collections.<String>emptyList(), 0, 0L);",
            "long cap = AiClient.TOOLS_DETAIL_TOKEN_CAP - Math.max(0L, digestTok);",
            "if (cap <= 0L) return new Result(calls.toString(), Collections.<String>emptyList(), 0, 0L);",
            "return capToolDetails(calls, details, cap);",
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
        fail("GmToolLog.java not found from " + new File("").getAbsolutePath());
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
    public void mainOnlyChecksAndDelegates() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("build must stay small (was 70 lines): " + b.size(), b.size() <= 18);
        assertEquals("tool log build statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerLoops() {
        String all = bodyText(SIG);
        assertFalse("main must not scan messages", all.contains("@@TOOLS:"));
        assertFalse("main must not cap lines", all.contains("estimateTokensText"));
        assertFalse("main must not build notices", all.contains("移入共享资料池"));
    }

    @Test
    public void helpersFollowTheMainMethodInOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_COLLECT, SIG_CAP, SIG_NOTICE}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void collectKeepsMarkerParsing() {
        String b = bodyText(SIG_COLLECT);
        assertTrue(b.contains("if (\"system\".equals(m.kind) || m.content == null) continue;"));
        assertTrue(b.contains("int oi = m.content.indexOf(\"@@TOOLS:\");"));
        assertTrue(b.contains("String tools = m.content.substring(oi + \"@@TOOLS:\".length());"));
        assertTrue(b.contains("tools = AiClient.stripFinalMarkers(tools).trim();"));
        assertTrue(b.contains("int lateTi = tools.indexOf(\"@@THINKING:\");"));
        assertTrue(b.contains("if (lateTi >= 0) tools = tools.substring(0, lateTi).trim();"));
        assertTrue(b.contains("if (tools.isEmpty()) continue;"));
        assertTrue(b.contains("for (String raw : tools.split(\"\\n\")) {"));
        assertTrue(b.contains("if (line.startsWith(\"\u2514\")) {"));
        assertTrue(b.contains("details.append(\"- (#\").append(m.seq).append(\") \").append(line).append(\"\\n\");"));
    }

    @Test
    public void capKeepsBudgetRules() {
        String b = bodyText(SIG_CAP);
        assertTrue(b.contains("List<String> dropped = new ArrayList<>();"));
        assertTrue(b.contains("int cost = AiClient.estimateTokensText(ln);"));
        assertTrue(b.contains("if (!full && kept.length() == 0 && cost > cap) {"));
        assertTrue(b.contains("int keepChars = (int) (cap / 2);"));
        assertTrue(b.contains("String head = ln.length() > keepChars ? ln.substring(0, keepChars) : ln;"));
        assertTrue(b.contains("（这条资料单条超预算，已截断）"));
        assertTrue(b.contains("retainedTok = AiClient.estimateTokensText(kept.toString());"));
        assertTrue(b.contains("if (!full && retainedTok + cost <= cap) {"));
        assertTrue(b.contains("retainedTok += cost;"));
        assertTrue(b.contains("appendDroppedNotice(out, cap, keptLines, retainedTok, droppedCount);"));
        assertTrue(b.contains("return new Result(out.toString(), dropped, droppedCount, retainedTok);"));
    }

    @Test
    public void noticeKeepsPoolHint() {
        String b = bodyText(SIG_NOTICE);
        assertTrue(b.contains("out.append(\"…（你自己查到的资料正文累计超过 \").append(cap / 10000)"));
        assertTrue(b.contains("append(\" 万 token 预算，此处保留最早的 \").append(keptLines)"));
        assertTrue(b.contains("append(\" 条 ≈ \").append(retainedTok).append(\" token；后面的 \").append(droppedCount)"));
        assertTrue(b.contains("已**移入共享资料池**（不是丢弃）——"));
        assertTrue(b.contains("search_material_pool"));
        assertTrue(b.contains("fetch_material_pool"));
    }

    @Test
    public void fileKeepsOneConsistentLineEnding() {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, REL);
            if (f.isFile()) {
                try {
                    String text = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
                    int crlf = text.split("\r\n", -1).length - 1;
                    int lf = text.split("\n", -1).length - 1;
                    if (crlf > 0) assertEquals("no bare LF lines allowed when CRLF is used", crlf, lf);
                    else assertEquals("no stray CR when LF is used", 0, text.split("\r", -1).length - 1);
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
                return;
            }
            dir = dir.getParentFile();
        }
        fail("GmToolLog.java not found");
    }
}