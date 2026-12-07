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
 * 锁住第 231 轮对 AiClient.chatWithToolsStream 的局部拆分：主循环里四段「策略性分支」搬成具名方法
 * （续写、换参数风格重试、后台探测思考、只说不做纠正、无正文兜底），循环骨架与 12 个累计器仍留在主方法。
 *
 * <p>这一轮刻意**不**把整个循环体拆走：它有 6 个出口、共享十余个可变累计器，硬拆属于重写而不是搬移
 * （ARCHITECTURE §5）。因此本测试只钉两件事：①主方法不再内联这五段逻辑；②五段逻辑的判定与文案仍在。
 */
public class AiClientChatWithToolsStreamStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/ai/AiClient.java";

    private static final String SIG = "    public static ChatResult chatWithToolsStream(AppSettings settings, String systemPrompt,";

    private static final String SIG_CONTINUE = "    private static boolean startContinuation(String content, boolean roundCut, boolean producedNew,";

    private static final String SIG_RETRY = "    private static ReasoningNegotiator.Applied retryReasoningStyle(AppSettings settings, JSONObject body,";

    private static final String SIG_PROBE = "    private static void probeMissingReasoning(AppSettings settings, StringBuilder contentBuf, String reasoning) {";

    private static final String SIG_NUDGE = "    private static boolean nudgeReplyIfNeeded(String content, String toolLog, boolean sendTools,";

    private static final String SIG_FALLBACK = "    private static void applyNoContentFallback(AppSettings settings, String systemPrompt, String userText,";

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
                out.addAll(normalized(readLines(new File(f.getParentFile(), "AiChatStream.java"))));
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

    /** 四个重载共用首行，按第四行是不是最终签名挑出真正的方法体。 */
    private static int mainDecl(List<String> lines) {
        String sig = "    private static ChatResult run(AppSettings settings, String systemPrompt,";
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i).equals(sig)) return i;
        }
        fail("AiChatStream.run not found");
        return -1;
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

    private static String mainText() {
        List<String> lines = sourceLines();
        return String.join("\n", bodyAt(lines, mainDecl(lines)));
    }

    private static int indexInMain(String needle) {
        int idx = mainText().indexOf(needle);
        assertTrue("main must call " + needle, idx >= 0);
        return idx;
    }

    @Test
    public void mainNoLongerInlinesTheFiveStrategyBlocks() {
        String all = mainText();
        assertFalse("retry decision must live in the helper", all.contains("ReasoningNegotiator.shouldRetry("));
        assertFalse("probe must live in the helper", all.contains("probeReasoningAsync("));
        assertFalse("continuation branch must live in the helper", all.contains("continueRounds[0]++"));
        assertFalse("continue notice must live in the helper", all.contains("listener.onContinue("));
        assertFalse("nudge decision must live in the helper", all.contains("ReplyNudge.decide("));
        assertFalse("no-content fallback must live in the helper", all.contains("concludeWithoutTools("));
    }

    @Test
    public void mainStillDrivesTheLoopWithTheFiveCallsInOrder() {
        int retry = indexInMain("retryReasoningStyle(settings, body, td.contentBuf,");
        int probe = indexInMain("probeMissingReasoning(settings, td.contentBuf, reasoning);");
        int round = indexInMain("evaluateRound(td, carry, completeConfirmed, continueRounds, maxContinues,");
        int fallback = indexInMain("finishFallback(settings, systemPrompt, userText, tools, handler, stopFlag,");
        assertTrue(retry < probe);
        assertTrue(probe < round);
        assertTrue(round < fallback);

        List<String> eval = bodyAt(sourceLines(), signatureAt(sourceLines(),
                "    private static RoundStep evaluateRound(TurnData td, StringBuilder carry, boolean[] completeConfirmed,"));
        String evalText = String.join("\n", eval);
        int cont = evalText.indexOf("startContinuation(");
        int nudge = evalText.indexOf("nudgeReplyIfNeeded(");
        assertTrue("continuation must come before nudge", cont >= 0 && nudge > cont);
    }

    @Test
    public void mainStaysALoopAndUnderTheDocumentedCeiling() {
        List<String> lines = sourceLines();
        List<String> b = bodyAt(lines, mainDecl(lines));
        assertTrue("chatWithToolsStream is the documented dense exception; keep it <= 140 lines: " + b.size(),
                b.size() <= 140);
        String all = String.join("\n", b);
        assertTrue("the iteration loop must stay in the main method", all.contains("for (int iter = 0; iter < iterations; iter++)"));
        assertTrue("stop flag must stay checked each round", all.contains("if (stopFlag != null && stopFlag.get()) {"));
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
    public void helpersFollowTheMainMethodInPipelineOrder() {
        // L-012：续写/纠偏/收尾链外提到 AiStreamIo，顺序在面板内校验；仍留在 AiClient 的跳过。
        List<String> panel = panelLines();
        int prev = -1;
        for (String sig : new String[]{SIG_CONTINUE, SIG_RETRY, SIG_PROBE, SIG_NUDGE, SIG_FALLBACK}) {
            int at = panel.indexOf(sig);
            if (at < 0) continue;
            assertTrue("helper order changed: " + sig.trim(), at > prev);
            prev = at;
        }
        assertTrue("startContinuation 必须在外提类里", panel.indexOf(SIG_CONTINUE) >= 0);
    }

    @Test
    public void continuationKeepsBudgetAndCopy() {
        String b = bodyText(SIG_CONTINUE);
        assertTrue(b.contains("if (!(roundCut && continueRounds[0] < maxContinues"));
        assertTrue(b.contains("&& (producedNew || continueRounds[0] == 0))) {"));
        assertTrue(b.contains("continueRounds[0]++;"));
        assertTrue(b.contains("StreamDiagText.truncated(finishReason[0], sawDone[0],"));
        assertTrue(b.contains("content.length(), continueRounds[0]));"));
        assertTrue(b.contains("listener.onContinue(com.linyuan.app.core.StreamRunText.continueNotice(continueRounds[0]));"));
        assertTrue(b.contains("carry.append(content);"));
        assertTrue(b.contains("addContinueMessages(messages, content);"));
    }

    @Test
    public void retryKeepsGateAndLog() {
        String b = bodyText(SIG_RETRY);
        assertTrue(b.contains("if (contentBuf.length() == 0"));
        assertTrue(b.contains("ReasoningNegotiator.shouldRetry(thinkingLevelOf(settings), reasoning.length(),"));
        assertTrue(b.contains("floatAttempt, chatBase(settings), chatModel(settings))"));
        assertTrue(b.contains("thinkingLevelOf(settings), floatAttempt + 1);"));
        assertTrue(b.contains("StreamDiagText.reasoningRetry(next.style.id, floatAttempt + 2)"));
        assertTrue(b.contains("return next;"));
        assertTrue(b.contains("return null;"));
    }

    @Test
    public void probeKeepsTwoConditionsAndCopy() {
        String b = bodyText(SIG_PROBE);
        assertTrue(b.contains("if (contentBuf.length() > 0 && reasoning.isEmpty()"));
        assertTrue(b.contains("&& thinkingLevelOf(settings) >= ReasoningNegotiator.LEVEL_LOW)"));
        assertTrue(b.contains("StreamDiagText.reasoningProbe()"));
        assertTrue(b.contains("probeReasoningAsync(chatBase(settings), chatKey(settings), chatModel(settings),"));
    }

    @Test
    public void nudgeKeepsDecisionLogAndAnswerAccounting() {
        String b = bodyText(SIG_NUDGE);
        assertTrue(b.contains("ReplyNudge.Kind nudge = ReplyNudge.decide(content, toolLog, sendTools,"));
        assertTrue(b.contains("hasHandler, toolsEmpty, nudgedThisTurn[0]);"));
        assertTrue(b.contains("if (nudge == ReplyNudge.Kind.NONE) return false;"));
        assertTrue(b.contains("nudgedThisTurn[0]++;"));
        assertTrue(b.contains("if (ReplyNudge.logsAsWarning(nudge)) {"));
        assertTrue(b.contains("listener.onRoundDiscarded(note);"));
        assertTrue(b.contains("addNudgeMessages(messages, nudge, content);"));
        assertTrue(b.contains("if (ReplyNudge.countsTowardAnswer(nudge)) {"));
        assertTrue(b.contains("contentAll.append(content);"));
        assertTrue(b.contains("return true;"));
    }

    @Test
    public void fallbackKeepsGuardAndForcedConclusion() {
        String b = bodyText(SIG_FALLBACK);
        assertTrue(b.contains("if (contentAll.toString().trim().isEmpty()"));
        assertTrue(b.contains("&& tools != null && tools.length() > 0 && handler != null"));
        assertTrue(b.contains("&& (stopFlag == null || !stopFlag.get())) {"));
        assertTrue(b.contains("String forced = concludeWithoutTools(settings, systemPrompt, userText, toolLog);"));
        assertTrue(b.contains("if (!forced.isEmpty()) contentAll.append(forced);"));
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