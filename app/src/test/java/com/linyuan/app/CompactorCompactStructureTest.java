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
 * 锁住第 277 轮对 Compactor.compactIfNeeded 的拆分：原来 58 行里「找上一条摘要/断点 → 切老消息 →
 * 拼 transcript → 算阈值 → 调模型 → 写回摘要」连读，现在「拼 transcript」「算触发阈值」「写回摘要」
 * 各成一个方法。
 *
 * <p>长期记忆压缩是全应用的省钱闸门：摘要正文必须跳过 summary 角色与已进摘要的消息、正文少于 800 字
 * 不压、阈值默认取短期预算的 85%（再没有就 255000）、写回时必须带 "@@UPTO:" 断点标记且沿用旧摘要 id，
 * 否则下次会把同一段老消息再压一遍。
 */
public class CompactorCompactStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/data/Compactor.java";

    private static final String SIG = "    public static boolean compactIfNeeded(android.content.Context ctx, AppSettings settings,";

    private static final String SIG_TRANSCRIPT = "    private static String buildTranscript(List<AppDatabase.MessageItem> old, long uptoId) {";

    private static final String SIG_TRIGGER = "    private static int resolveTriggerTokens(AppSettings settings) {";

    private static final String SIG_WRITE = "    private static void writeSummary(AppDatabase db, AppDatabase.MessageItem prevSummary,";

    private static final String[] MAIN = {
            "if (!settings.compactEnabled) return false;",
            "try {",
            "if (allMessages == null || allMessages.size() <= keepRecentCount + 4) return false;",
            "AppDatabase.MessageItem prevSummary = null;",
            "for (AppDatabase.MessageItem m : allMessages) {",
            "if (ROLE_SUMMARY.equals(m.role)) prevSummary = m;",
            "}",
            "long uptoId = prevSummary == null ? 0 : parseUptoMarker(prevSummary.content);",
            "String priorSummary = prevSummary == null ? \"\" : stripUptoMarker(prevSummary.content);",
            "int cut = allMessages.size() - keepRecentCount;",
            "if (cut <= 0) return false;",
            "List<AppDatabase.MessageItem> old = new ArrayList<>(allMessages.subList(0, cut));",
            "long cutId = old.isEmpty() ? 0 : old.get(old.size() - 1).id;",
            "String transcript = buildTranscript(old, uptoId);",
            "if (transcript.length() < 800) return false;",
            "int estimated = estimateTokensCJK(transcript);",
            "int trigger = resolveTriggerTokens(settings);",
            "if (estimated < trigger) return false;",
            "android.util.Log.i(\"VC_COMPACT\", \"开始压缩：新增老消息约 \" + estimated + \" token（断点 upto=\" + uptoId + \"）\");",
            "String summary = summarize(settings, transcript, priorSummary);",
            "if (summary == null || summary.trim().isEmpty()) {",
            "android.util.Log.w(\"VC_COMPACT\", \"压缩失败（空结果），保留原样\");",
            "return false;",
            "}",
            "writeSummary(db, prevSummary, summary, cutId, conversationId);",
            "android.util.Log.i(\"VC_COMPACT\", \"压缩完成，摘要 \" + summary.length() + \" 字，断点推进到 \" + cutId);",
            "return true;",
            "} catch (Exception e) {",
            "android.util.Log.w(\"VC_COMPACT\", \"压缩异常：\" + e.getMessage());",
            "return false;",
            "}",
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
        fail("Compactor.java not found from " + new File("").getAbsolutePath());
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
    public void mainOnlyDrivesTheCompaction() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("compactIfNeeded must stay small (was 58 lines): " + b.size(), b.size() <= 42);
        assertEquals("compaction statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerBuildsTranscriptOrWritesIt() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("main must not build the transcript", all.contains("StringBuilder transcript"));
        assertFalse("main must not compose the upto marker", all.contains("@@UPTO:"));
        assertFalse("main must not pick the trigger inline", all.contains("shortTermBudgetTokens * 0.85"));
    }

    @Test
    public void helpersFollowTheMainMethodInOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_TRANSCRIPT, SIG_TRIGGER, SIG_WRITE}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void transcriptKeepsSkipGuardsAndFormat() {
        String b = bodyText(SIG_TRANSCRIPT);
        assertTrue(b.contains("if (ROLE_SUMMARY.equals(m.role)) continue;"));
        assertTrue(b.contains("if (uptoId > 0 && m.id <= uptoId) continue;"));
        assertTrue(b.contains("String content = AiClient.stripMarkersPublic(m.content);"));
        assertTrue(b.contains("if (content.isEmpty()) continue;"));
        assertTrue(b.contains("String who = \"user\".equals(m.role) ? \"用户\" : \"AI\";"));
        assertTrue(b.contains("transcript.append(\"[\").append(who).append(\"] \").append(content).append(\"\\n\");"));
        assertTrue(b.contains("return transcript.toString();"));
    }

    @Test
    public void triggerKeepsFallbackChain() {
        String b = bodyText(SIG_TRIGGER);
        assertTrue(b.contains("return settings.compactTriggerTokens > 0"));
        assertTrue(b.contains("? settings.compactTriggerTokens"));
        assertTrue(b.contains(": (settings.shortTermBudgetTokens > 0"));
        assertTrue(b.contains("? (int) (settings.shortTermBudgetTokens * 0.85) : 255000);"));
    }

    @Test
    public void writeKeepsMarkerAndUpdateOrInsert() {
        String b = bodyText(SIG_WRITE);
        assertTrue(b.contains("String marked = summary.trim() + \"\\n@@UPTO:\" + cutId;"));
        assertTrue(b.contains("db.updateMessageContent(prevSummary.id, marked);"));
        assertTrue(b.contains("db.insertMessage(ROLE_SUMMARY, marked, null, null, 0, conversationId);"));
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
        fail("Compactor.java not found");
    }
}