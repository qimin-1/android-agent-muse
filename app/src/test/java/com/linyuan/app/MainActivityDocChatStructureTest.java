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
 * 锁住第 190 轮对 MainActivity.handleUserTextWithDoc 的拆分：原来 73 行里连做「生成态守卫 →
 * 预算裁剪拼正文 → 后台请求（工具流式/降级）→ 失败兜底落库」，现在主方法只做状态与编排，
 * 细节分给 buildDocTurn / runDocChat / handleDocChatFailure。
 *
 * <p>带文档提问是主对话最容易出错的一条链路：文档超预算要裁、模型不支持工具要降级、流式失败要退非流式、
 * 全失败还要把已经执行过的工具日志带回历史。任何一级漏掉，用户看到的就是「文档发出去没回复」。
 */
public class MainActivityDocChatStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/MainChatMedia.java";

    private static final String SIG =
            "    void handleUserTextWithDoc(String prompt, String docContent, boolean truncated) {";

    private static final String[] MAIN = {
            "if (host.isGenerating()) {",
            "host.toast(ChatRunText.busyGenerating());",
            "return;",
            "}",
            "host.setGenerating(true);",
            "host.acquireChatWakeLock();",
            "host.setGeneratingStop(new AtomicBoolean(false));",
            "host.updateSendButtonMode();",
            "final String userText = prompt;",
            "final DocTurn turn = buildDocTurn(prompt, docContent);",
            "if (host.callActive()) {",
            "host.setCallLoading(true);",
            "}",
            "host.showLiveProcess();",
            "host.setLiveStatus(ChatRunText.liveAnalyzingDocument());",
            "host.runInBackground(() -> {",
            "try {",
            "List<AppDatabase.MessageItem> recent = host.contextSlice(turn.msgAnchor);",
            "host.setLiveStatus(ChatRunText.liveGenerating());",
            "AiClient.resetLiveToolLog();",
            "AiClient.ChatResult result = runDocChat(recent, turn, userText);",
            "final AiClient.ChatResult fr = result;",
            "host.setLastToolLog(fr.toolLog == null ? \"\" : fr.toolLog);",
            "host.setLastTotalTokens(fr.totalTokens);",
            "host.rememberContextTokens(fr.contextTokens);",
            "host.runOnUi(() -> host.afterAiReply(fr.content, fr.reasoning, userText, null));",
            "} catch (Exception e) {",
            "handleDocChatFailure(e, userText);",
            "}",
            "});",
    };

    private static final String[] HELPERS = {"buildDocTurn", "runDocChat", "handleDocChatFailure"};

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

    private static int declIndex(List<String> lines, String name) {
        int hit = -1;
        for (int i = 0; i < lines.size(); i++) {
            String t = lines.get(i).trim();
            if (t.startsWith("private ") && t.contains(" " + name + "(")) {
                if (hit >= 0) fail("helper declared twice: " + name);
                hit = i;
            }
        }
        assertTrue("helper not found: " + name, hit >= 0);
        return hit;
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

    private static String bodyText(String name) {
        List<String> lines = sourceLines();
        return String.join("\n", bodyAt(lines, declIndex(lines, name)));
    }

    @Test
    public void mainKeepsOnlyStateAndOrchestration() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("handleUserTextWithDoc must stay small (was 73 lines): " + b.size(), b.size() <= 36);
        assertEquals("main statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerCarriesTheRequestLadder() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("main must not call the models", all.contains("chatWithToolsStream("));
        assertFalse("main must not build the fallback reply", all.contains("mockReply("));
        assertFalse("main must not trim documents", all.contains("trimToBudget("));
    }

    @Test
    public void everyHelperIsDeclaredOnce() {
        List<String> lines = sourceLines();
        for (String name : HELPERS) {
            int decl = 0;
            for (String l : lines) {
                String t = l.trim();
                if (t.startsWith("private ") && t.contains(" " + name + "(")) decl++;
            }
            assertEquals("decl count for " + name, 1, decl);
        }
    }

    @Test
    public void helpersFollowTheMainMethodInPipelineOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String name : HELPERS) {
            int at = declIndex(lines, name);
            assertTrue(name + " must be declared after the previous step", at > prev);
            prev = at;
        }
    }

    @Test
    public void docTurnHolderExists() {
        String all = String.join("\n", sourceLines());
        assertTrue("DocTurn holder missing", all.contains("static final class DocTurn"));
        assertTrue(all.contains("final String modelText;"));
        assertTrue(all.contains("final long msgAnchor;"));
        assertTrue(all.contains("final String fullUser;"));
    }

    @Test
    public void buildDocTurnKeepsBudgetAndPromptShape() {
        String b = bodyText("buildDocTurn");
        assertTrue(b.contains("final String modelText = host.inputModeHint() + prompt;"));
        assertTrue(b.contains("final long msgAnchor = host.db().getMaxMessageId();"));
        assertTrue(b.contains("final String modeHint = host.inputModeHint();"));
        assertTrue(b.contains("host.trimToBudget(docContent,"));
        assertTrue(b.contains("host.settings().shortTermBudgetTokens > 0 ? host.settings().shortTermBudgetTokens : 300000);"));
        assertTrue(b.contains("ImportStatusText.uploadedDocBlock(docTrim)"));
        assertTrue(b.contains("return new DocTurn(modelText, msgAnchor, fullUser);"));
    }

    @Test
    public void runDocChatKeepsTheFallbackLadder() {
        String b = bodyText("runDocChat");
        assertTrue(b.contains("if (host.mainChatUsesTools()) {"));
        assertTrue(b.contains("AiClient.chatWithToolsStream(host.settings(), systemPrompt, recent, turn.fullUser,"));
        assertTrue(b.contains("catch (AiClient.ToolsUnsupportedException te) {"));
        assertTrue(b.contains("result = AiClient.chat(host.settings(), turn.modelText, host.loadMemoryContents(userText), recent);"));
        assertTrue(b.contains("catch (Exception se) {"));
        assertTrue(b.contains("doc stream failed, fallback: "));
        assertTrue(b.contains("result = AiClient.chatWithTools(host.settings(), systemPrompt, recent, turn.fullUser,"));
    }

    @Test
    public void failureKeepsToolLogAndLandsInHistory() {
        String b = bodyText("handleDocChatFailure");
        assertTrue(b.contains("String err = describeAiError(e);"));
        assertTrue(b.contains("host.setLiveStatus(ChatRunText.liveRequestFailed(err));"));
        assertTrue(b.contains("MemoryExtractor.mockReply(userText, new ArrayList<>())"));
        assertTrue(b.contains("fallback.toolLog = AiClient.takeLiveToolLog();"));
        assertTrue(b.contains("host.runOnUi(() -> host.afterAiReply(fallback.content, fallback.reasoning, userText, err));"));
    }

    @Test
    public void fileStaysCrlf() {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, REL);
            if (f.isFile()) {
                try {
                    String text = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
                    assertTrue("MainChatMedia.java must stay LF", !text.contains("\r\n"));
                    assertEquals("no stray CR when LF is used", 0, text.split("\r", -1).length - 1);
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
                return;
            }
            dir = dir.getParentFile();
        }
        fail("MainChatMedia.java not found");
    }
}