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
 * 锁住第 225 轮对 AssistantPanel.startAssistantChat 的拆分：原来 58 行线程体里连做「绑生成令牌 →
 * 拼设置与提示词 → 带工具流式跑一轮 → 结果回填 → 暂停/截断文案 → 落库 → 失败兜底 → finally 复位」，
 * 现在主方法只起线程并三段调用。
 *
 * <p>助手面板一轮对话的收尾全靠这里的 finally：`busy`/`stopFlag`/`streamPhase` 必须复位、状态 tick 必须
 * 摘掉、生成令牌必须清、UI 线程里再重置 `streamingMsg` 并重绘；暂停与异常的文案不能互相覆盖。
 */
public class AssistantPanelStartAssistantChatStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/AssistantPanel.java";

    private static final String SIG = "    private void startAssistantChat(final AsstMsg am, final String sendText, final String promptText,";

    private static final String SIG_TURN =
            "    private void runAssistantTurn(final AsstMsg am, final String sendText, final String promptText,";

    private static final String SIG_RESULT =
            "    private void applyAssistantChatResult(final AsstMsg am, AiClient.ChatResult r,";

    private static final String SIG_OUTCOME =
            "    private void applyAssistantChatOutcome(final AsstMsg am, AiClient.ChatResult r) {";

    private static final String SIG_FAIL = "    private void handleAssistantChatFailure(final AsstMsg am, Throwable t) {";

    private static final String SIG_FINISH = "    private void finishAssistantChatTurn() {";

    private static final String[] MAIN = {
            "new Thread(() -> {",
            "AiClient.bindGenerationToken(stopFlag);",
            "final AsstTurnKit.StreamPainter listener = turnKit.new StreamPainter(am);",
            "try {",
            "runAssistantTurn(am, sendText, promptText, hist, imgB64, listener);",
            "} catch (Throwable t) {",
            "handleAssistantChatFailure(am, t);",
            "} finally {",
            "finishAssistantChatTurn();",
            "}",
            "}, \"assistant-chat\").start();",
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
        fail("AssistantPanel.java not found from " + new File("").getAbsolutePath());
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
    public void mainOnlyStartsThreadAndDelegates() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("startAssistantChat must stay small (was 58 lines): " + b.size(), b.size() <= 14);
        assertEquals("main statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerCarriesTheTurnBody() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("main must not build settings", all.contains("buildAssistantSettings("));
        assertFalse("main must not stream", all.contains("chatWithToolsStream("));
        assertFalse("main must not persist", all.contains("persist(am)"));
    }

    @Test
    public void helpersFollowTheMainMethodInPipelineOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_TURN, SIG_RESULT, SIG_OUTCOME, SIG_FAIL, SIG_FINISH}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void turnKeepsPromptAssemblyAndStreamArgs() {
        String b = bodyText(SIG_TURN);
        assertTrue(b.contains("act.buildAssistantSettings(model, baseUrl, apiKey, thinkLevel);"));
        assertTrue(b.contains("String sys = act.buildAssistantPrompt(promptText, rolePromptOf(activeAgent));"));
        assertTrue(b.contains("sys = sys + act.buildAssistantSubAgentBlock(activeAgent);"));
        assertTrue(b.contains("int maxIter = SubAgentRunner.maxIters(act);"));
        assertTrue(b.contains("AssistantToolHandler handler = new AssistantToolHandler(act, activeAgent);"));
        assertTrue(b.contains("JSONArray asstTools = buildAssistantToolsForTurn();"));
        assertTrue(b.contains("s, sys, hist, sendText, asstTools, handler, maxIter, listener,"));
        assertTrue(b.contains("applyAssistantChatResult(am, r, handler);"));
        assertTrue(b.contains("applyAssistantChatOutcome(am, r);"));
        assertTrue(b.contains("persist(am);"));
    }

    @Test
    public void resultKeepsFourFieldGuards() {
        String b = bodyText(SIG_RESULT);
        assertTrue(b.contains("if (r != null) {"));
        assertTrue(b.contains("am.text = r.content.trim();"));
        assertTrue(b.contains("am.thinking = r.reasoning;"));
        assertTrue(b.contains("am.toolLog = r.toolLog;"));
        assertTrue(b.contains("am.memoryLog = handler.memoryLog();"));
    }

    @Test
    public void outcomeKeepsPauseAndTruncationCopy() {
        String b = bodyText(SIG_OUTCOME);
        assertTrue(b.contains("boolean paused = stopFlag != null && stopFlag.get();"));
        assertTrue(b.contains("am.text = AssistantText.pausedNoContent();"));
        assertTrue(b.contains("am.text = AssistantText.noContent();"));
        assertTrue(b.contains("else if (r != null && r.truncated) {"));
        assertTrue(b.contains("am.text = am.text + AssistantText.truncatedSuffix(r.continueRounds);"));
    }

    @Test
    public void failureKeepsPausedBranchAndLog() {
        String b = bodyText(SIG_FAIL);
        assertTrue(b.contains("am.text = AssistantText.pausedShort();"));
        assertTrue(b.contains("persist(am);"));
        assertTrue(b.contains("am.text = friendlyError(t);"));
        assertTrue(b.contains("android.util.Log.w(TAG, AssistantText.chatFailedLog(String.valueOf(t)));"));
    }

    @Test
    public void finishResetsEverythingAndRepaints() {
        String b = bodyText(SIG_FINISH);
        assertTrue(b.contains("busy = false;"));
        assertTrue(b.contains("stopFlag = null;"));
        assertTrue(b.contains("streamPhase = null;"));
        assertTrue(b.contains("uiTicker.removeCallbacks(statusTick);"));
        assertTrue(b.contains("AiClient.clearGenerationToken();"));
        assertTrue(b.contains("if (act.isFinishing() || act.isDestroyed()) return;"));
        assertTrue(b.contains("streamingMsg = null;"));
        assertTrue(b.contains("updateSendBtnMode();"));
        assertTrue(b.contains("renderMsgs();"));
    }

    @Test
    public void fileStaysCrlf() {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, REL);
            if (f.isFile()) {
                try {
                    String text = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
                    assertTrue("AssistantPanel.java must stay CRLF", text.contains("\r\n"));
                    assertEquals("no bare LF lines allowed in this file",
                            text.split("\r\n", -1).length - 1, text.split("\n", -1).length - 1);
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
                return;
            }
            dir = dir.getParentFile();
        }
        fail("AssistantPanel.java not found");
    }
}