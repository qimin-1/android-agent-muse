package com.linyuan.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

/**
 * 锁住 MainActivity 里「用户发一句话之后怎么起这一轮」的结构（第 161 轮把 83 行的 handleUserText
 * 拆成 26 行编排 + enterGeneratingState + runUserTurn 之后）。
 *
 * <p>这条链路整段都是真机行为（落库、唤醒锁、后台线程、请求梯子、TTS 收尾），JVM 里跑不出来，
 * 所以这里钉的是**结构与顺序**：界面必须先切到「生成中」再把活丢到后台；用户消息必须先落库
 * （后台线程要用它的 id 建上下文）；成功 / 暂停 / 失败三条路都必须回到 afterAiReply。
 * 顺序错了编译照样过、界面也「看起来」正常，但会出现「消息还没入库就去建上下文」或者
 * 「任务跑完了界面还停在生成中」这类问题。
 */
public class MainActivityHandleUserTextStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/MainActivity.java";
    private static final String SIG = "    private void handleUserText(String text) {";

    /** 2 个新私有方法，顺序 = 调用顺序。 */
    private static final String[] HELPER_SIGS = {
        "    private void enterGeneratingState() {",
        "    private void runUserTurn(long userMsgId, String interruptedCtx, float interruptedRatio,",
    };

    /** 多行签名的续行数（body() 要从真正的 `{` 之后开始数）。 */
    private static final int[] SIG_EXTRA_LINES = {0, 2};

    /** 每个方法必须留下的语句，一一对应 HELPER_SIGS。 */
    private static final String[][] REQUIRED = {
        {
            "renderAllMessages();",
            "statusText.setText(com.linyuan.app.core.ChatRunText.thinking());",
            "liveTranscript.setText(\"\");",
            "isGenerating = true;",
            "acquireChatWakeLock();",
            "generatingStop = new java.util.concurrent.atomic.AtomicBoolean(false);",
            "updateSendButtonMode();",
            "if (callSession().isActive()) FloatBallService.postLoading(true);",
        },
        {
            "AiClient.bindGenerationToken(stopToken);",
            "buildContextByTokenBudget(userMsgId)",
            "com.linyuan.app.core.InterruptedReplyContext",
            "AiClient.resetLiveToolLog();",
            "runChatLadder(userText, modelText, recent, stopToken)",
            "rememberContextTokens(fr.contextTokens);",
            "describeAiError(e)",
            "MemoryExtractor.mockReply(userText, new ArrayList<>())",
            "AiClient.takeLiveToolLog();",
            "AiClient.clearGenerationToken();",
        },
    };

    private static List<String> cache;

    private static synchronized List<String> sourceLines() {
        if (cache != null) return cache;
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, REL);
            if (f.isFile()) return cache = readLines(f);
            File f2 = new File(dir, "app/" + REL);
            if (f2.isFile()) return cache = readLines(f2);
            dir = dir.getParentFile();
        }
        fail("MainActivity.java not found from " + new File("").getAbsolutePath());
        return new ArrayList<String>();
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

    private static List<String> body(List<String> lines, String sig, int sigExtra) {
        int i = lines.indexOf(sig);
        assertTrue("method not found: " + sig, i >= 0);
        int depth = 0;
        boolean started = false;
        for (int j = i; j < lines.size(); j++) {
            String l = lines.get(j);
            depth += count(l, '{') - count(l, '}');
            if (l.contains("{")) started = true;
            if (started && depth == 0) return lines.subList(i + 1 + sigExtra, j);
        }
        throw new AssertionError("unterminated method: " + sig);
    }

    private static int count(String s, char c) {
        int n = 0;
        for (int i = 0; i < s.length(); i++) if (s.charAt(i) == c) n++;
        return n;
    }

    private static int countLines(List<String> lines, String exact) {
        int n = 0;
        for (String l : lines) if (l.equals(exact)) n++;
        return n;
    }

    /** 统计对本地方法的调用次数：不算声明，不算 a.b(...)，但 this.b(...) 算。 */
    private static int localCalls(List<String> lines, String name) {
        int n = 0;
        for (String l : lines) {
            int from = 0;
            while (true) {
                int at = l.indexOf(name + "(", from);
                if (at < 0) break;
                if (at == 0 || l.charAt(at - 1) != '.'
                        || (at >= 5 && "this.".equals(l.substring(at - 5, at)))) {
                    n++;
                }
                from = at + name.length();
            }
        }
        return n;
    }

    private static int indexOfFrom(List<String> lines, String needle, int from) {
        for (int i = from; i < lines.size(); i++) {
            if (lines.get(i).contains(needle)) return i;
        }
        return -1;
    }

    private static String nameOf(String sig) {
        String head = sig.trim();
        head = head.substring(0, head.indexOf('('));
        return head.substring(head.lastIndexOf(' ') + 1);
    }

    @Test
    public void orchestratorIsShortAndKeepsItsOrder() {
        List<String> body = body(sourceLines(), SIG, 0);
        assertTrue("handleUserText must stay small (was 83 lines): " + body.size(), body.size() <= 30);
        String[] order = {
            "if (text.trim().isEmpty()) return;",
            "if (isGenerating) {",
            "db.insertMessage(\"user\", text.trim(), null, null, 0, textConvId)",
            "enterGeneratingState();",
            "interruptedReplyText = null;",
            "showLiveProcess();",
            "com.linyuan.app.core.DurationMarker.strip(text).trim()",
            "inputModeHint()",
            "bgExecute(() -> runUserTurn(",
        };
        int from = 0;
        for (String needle : order) {
            int at = indexOfFrom(body, needle, from);
            assertTrue("out of order or missing in handleUserText: " + needle, at >= 0);
            from = at + 1;
        }
    }

    @Test
    public void everyHelperIsDeclaredOnceAndCalledOnce() {
        List<String> lines = sourceLines();
        for (String sig : HELPER_SIGS) {
            String name = nameOf(sig);
            assertEquals("declaration count for " + name, 1, countLines(lines, sig));
            assertEquals("call count for " + name, 2, localCalls(lines, name)); // 1 声明 + 1 调用
        }
    }

    @Test
    public void helpersAreDeclaredInCallOrder() {
        List<String> lines = sourceLines();
        int prev = lines.indexOf(SIG);
        assertTrue("handleUserText not found", prev >= 0);
        for (String sig : HELPER_SIGS) {
            int at = lines.indexOf(sig);
            assertTrue("helper not found after the orchestrator: " + sig, at > prev);
            prev = at;
        }
    }

    @Test
    public void eachHelperKeepsItsOriginalStatements() {
        List<String> lines = sourceLines();
        for (int i = 0; i < HELPER_SIGS.length; i++) {
            List<String> helperBody = body(lines, HELPER_SIGS[i], SIG_EXTRA_LINES[i]);
            for (String needle : REQUIRED[i]) {
                boolean found = false;
                for (String l : helperBody) if (l.contains(needle)) { found = true; break; }
                assertTrue(HELPER_SIGS[i].trim() + " lost: " + needle, found);
            }
        }
    }

    @Test
    public void enterGeneratingStateFlipsEveryFlagInOrder() {
        List<String> b = body(sourceLines(), HELPER_SIGS[0], 0);
        String[] order = {
            "renderAllMessages();",
            "statusText.setText(",
            "liveTranscript.setText(\"\");",
            "isGenerating = true;",
            "acquireChatWakeLock();",
            "generatingStop = new java.util.concurrent.atomic.AtomicBoolean(false);",
            "updateSendButtonMode();",
            "if (callSession().isActive()) FloatBallService.postLoading(true);",
        };
        int from = 0;
        for (String needle : order) {
            int at = indexOfFrom(b, needle, from);
            assertTrue("generating state broken: " + needle, at >= 0);
            from = at + 1;
        }
    }

    @Test
    public void runUserTurnHasExactlyThreeExitsBackToTheReply() {
        List<String> b = body(sourceLines(), HELPER_SIGS[1], SIG_EXTRA_LINES[1]);
        int paused = 0;
        int success = 0;
        int failure = 0;
        for (String l : b) {
            if (l.contains("afterAiReply(\"\", \"\", userText, null)")) paused++;
            if (l.contains("afterAiReply(frText, fr.reasoning, userText, null)")) success++;
            if (l.contains("afterAiReply(fallback.content, fallback.reasoning, userText, err)")) failure++;
        }
        assertEquals("paused exit", 1, paused);
        assertEquals("success exit", 1, success);
        assertEquals("failure exit", 1, failure);
        // 暂停分支有两条（梯子里返回 paused / 抛异常时 isAborted），都要真的 return 掉
        int returns = 0;
        for (String l : b) if (l.trim().equals("return;")) returns++;
        assertEquals("early returns", 2, returns);
    }

    @Test
    public void noNetworkWorkIsLeftInTheOrchestrator() {
        List<String> body = body(sourceLines(), SIG, 0);
        String[] moved = {
            "runChatLadder(",
            "buildContextByTokenBudget(",
            "AiClient.bindGenerationToken(",
            "describeAiError(",
            "MemoryExtractor.mockReply(",
        };
        for (String needle : moved) {
            assertTrue("background work must live in runUserTurn: " + needle,
                    indexOfFrom(body, needle, 0) < 0);
        }
    }

    @Test
    public void guardFactsAreUnchanged() {
        List<String> body = body(sourceLines(), SIG, 0);
        String[] facts = {
            "if (text.trim().isEmpty()) return;",
            "if (isGenerating) {",
            "toast(com.linyuan.app.core.ChatRunText.busyGenerating());",
            "db.insertMessage(\"user\", text.trim(), null, null, 0, textConvId)",
            "final java.util.concurrent.atomic.AtomicBoolean stopToken = generatingStop;",
        };
        for (String f : facts) {
            assertTrue("lost: " + f, indexOfFrom(body, f, 0) >= 0);
        }
    }
}
