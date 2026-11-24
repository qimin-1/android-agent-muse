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
 * 锁住第 270 轮对 AiClient.streamTurn 的第二波拆分：在 r229 已把读流/分块交出去之后，
 * 再把「catch 里区分用户停止与中途断流」与「八个字段回填」各抽成一个方法。
 *
 * <p>主方法整条语句序列由 r229 的 {@code AiClientStreamTurnPumpStructureTest} 锁定，这里只补两件事：
 * ①主方法确实把这两段交出去了（不再内联判断、不再逐字段赋值）；②两个新方法各自保留原来的语义：
 * 用户停了 → stopped；中途 IOException 且已收到正文 → 不算失败只记日志；其余异常原样抛出。
 */
public class AiClientStreamTurnStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/ai/AiClient.java";

    private static final String SIG = "    private static StreamTurn streamTurn(AppSettings settings, String endpoint, JSONObject body,";

    private static final String SIG_FAIL = "    private static void handleStreamFailure(Exception e, final java.util.concurrent.atomic.AtomicBoolean stopFlag,";

    private static final String SIG_FILL = "    private static void fillTurnFromState(StreamTurn turn, StringBuilder contentBuf, StringBuilder reasoningBuf,";

    private static List<String> cache;

    private static synchronized List<String> sourceLines() {
        if (cache != null) return cache;
        return cache = mergedLines();
    }

    private static List<String> mergedLines() {
        List<String> out = new ArrayList<String>();
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, REL);
            if (f.isFile()) {
                out.addAll(normalized(readLines(f)));
                out.add("");
                out.addAll(normalized(readLines(new File(f.getParentFile(), "AiStreamIo.java"))));
                out.add("");
                out.addAll(normalized(readLines(new File(f.getParentFile(), "AiDocIo.java"))));
                return out;
            }
            dir = dir.getParentFile();
        }
        fail("AiClient.java not found from " + new File("").getAbsolutePath());
        return out;
    }

    /** 外提后的机械变换还原成拆分前的文本：去掉 AiClient. 前缀、补回 private。 */
    private static List<String> normalized(List<String> lines) {
        List<String> out = new ArrayList<String>();
        for (String l : lines) {
            String n = l.replace("AiClient.", "")
                    .replace("AiStreamIo.", "").replace("AiDocIo.", "");
            if (n.startsWith("    static ")) n = "    private static " + n.substring(11);
            out.add(n);
        }
        return out;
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

    private static int indexOfFrom(List<String> lines, String needle, int from) {
        for (int i = from; i < lines.size(); i++) {
            if (lines.get(i).contains(needle)) return i;
        }
        return -1;
    }

    private static String bodyText(String sig) {
        List<String> lines = sourceLines();
        return String.join("\n", bodyAt(lines, signatureAt(lines, sig)));
    }

    @Test
    public void mainDelegatesFailureAndFillInOrder() {
        List<String> lines = sourceLines();
        List<String> b = bodyAt(lines, signatureAt(lines, SIG));
        assertTrue("streamTurn must stay small (was 61 lines): " + b.size(), b.size() <= 44);
        int fail = indexOfFrom(b, "handleStreamFailure(e, stopFlag, turn, contentBuf);", 0);
        int fill = indexOfFrom(b, "fillTurnFromState(turn, contentBuf, reasoningBuf, finishReason, sawDone, sawFinish, usage);", 0);
        int diag = indexOfFrom(b, "logStreamDiag(st, iter, contentBuf);", 0);
        assertTrue("failure handling must be called from the catch", fail >= 0);
        assertTrue("state copy must follow the finally block", fill > fail);
        assertTrue("diag log must come after the copy", diag > fill);
    }

    @Test
    public void mainNoLongerBranchesOnFailureOrCopiesFields() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("main must not decide stopped", all.contains("turn.stopped = true;"));
        assertFalse("main must not judge truncation", all.contains("stalledMidStream"));
        assertFalse("main must not copy content", all.contains("turn.content = "));
        assertFalse("main must not copy usage", all.contains("turn.prompt = "));
    }

    private static List<String> panelLines() {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, "src/main/java/com/linyuan/app/ai/AiStreamIo.java");
            if (f.isFile()) return normalized(readLines(f));
            dir = dir.getParentFile();
        }
        fail("AiStreamIo.java not found");
        return null;
    }

    @Test
    public void helpersFollowTheMainMethodInOrder() {
        // L-012：三者一起外提到 AiStreamIo，顺序在面板内校验。
        List<String> panel = panelLines();
        int prev = panel.indexOf(SIG);
        assertTrue("streamTurn 必须在外提类里", prev >= 0);
        for (String sig : new String[]{SIG_FAIL, SIG_FILL}) {
            int at = panel.indexOf(sig);
            assertTrue("helper order changed: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void failureKeepsStopThenIoOnlyTruncation() {
        String b = bodyText(SIG_FAIL);
        assertTrue(b.contains("if (stopFlag != null && stopFlag.get()) {"));
        assertTrue(b.contains("turn.stopped = true;"));
        assertTrue(b.contains("boolean stalledMidStream = contentBuf.length() > 0"));
        assertTrue(b.contains("&& (e instanceof java.io.IOException);"));
        assertTrue(b.contains("if (!stalledMidStream) throw e;"));
        assertTrue(b.contains("StreamDiagText.streamBroke(e.getClass().getSimpleName(),"));
        assertTrue(b.contains("safeSnippet(String.valueOf(e.getMessage())), contentBuf.length()));"));
    }

    @Test
    public void fillKeepsAllEightFields() {
        String b = bodyText(SIG_FILL);
        assertTrue(b.contains("turn.content = contentBuf.toString();"));
        assertTrue(b.contains("turn.reasoning = reasoningBuf.toString();"));
        assertTrue(b.contains("turn.finishReason = finishReason[0];"));
        assertTrue(b.contains("turn.sawDone = sawDone[0];"));
        assertTrue(b.contains("turn.sawFinish = sawFinish[0];"));
        assertTrue(b.contains("turn.sawUsage = usage.sawUsage;"));
        assertTrue(b.contains("turn.prompt = usage.prompt;"));
        assertTrue(b.contains("turn.completion = usage.completion;"));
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
        fail("AiClient.java not found");
    }
}