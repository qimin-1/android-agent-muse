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
 * 锁住 MainActivity 里「一次单聊回复落地」的结构（第 160 轮把 87 行的 afterAiReply
 * 拆成 27 行编排 + 5 个私有方法之后）。
 *
 * <p>这条链路整段都是 Activity 真机行为（前台服务、通知、唤醒锁、TTS、Room），JVM 里造不出来，
 * 所以这里钉的是**结构与顺序**：收尾必须先把「正在生成」的痕迹清完再算完成；落库必须先算 stored
 * 再 insert，补写/蒸馏/刷新跟在后面；只有通话中才念出来。这些顺序错了编译照样过、
 * 界面也「看起来」正常，但一旦反过来就会出现「消息还没入库就去念」或者「念完又被清掉」。
 */
public class MainActivityAfterAiReplyStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/MainActivity.java";
    private static final String SIG =
            "    private void afterAiReply(String reply, String reasoning, String userText, String failure) {";

    /** 5 个新私有方法，顺序 = 调用顺序。 */
    private static final String[] HELPER_SIGS = {
        "    private void finishReplyUi() {",
        "    private void notifyReplyIfReady(String reply, String failure) {",
        "    private java.util.List<String> takeGeneratedImages() {",
        "    private long storeAssistantReply(String stored, String reply) {",
        "    private void playbackAfterReply(long id, String reply) {",
    };

    /** 每个方法必须留下的语句，一一对应 HELPER_SIGS。 */
    private static final String[][] REQUIRED = {
        {
            "if (!callSession().isActive()) releaseChatWakeLock();",
            "generatingStop = null;",
            "updateSendButtonMode();",
            "liveBubble().flushNow();",
            "removeLiveProcess();",
            "removeProgressBubble();",
            "pushIslandDone();",
            "WorkSound.play(this, WorkSound.EV_DONE, true)",
        },
        {
            "if (failure == null && reply != null && !reply.trim().isEmpty()) {",
            "ChatNotifier.isEnabled(getApplicationContext(), false)",
            "ChatNotifier.playAlertInApp(getApplicationContext(), false);",
            "ChatNotifier.notifyChatReply(getApplicationContext(), reply);",
        },
        {
            "java.util.List<String> genImgs;",
            "synchronized (lastGenImagePaths) {",
            "genImgs = new java.util.ArrayList<>(lastGenImagePaths);",
            "lastGenImagePaths.clear();",
            "return genImgs;",
        },
        {
            "if (!lastInjectedMemoryIds.isEmpty()) {",
            "db.touchMemory(mid)",
            "lastInjectedMemoryIds.clear();",
            "lastToolLog = \"\";",
            "lastGenImageModel = \"\";",
            "db.insertMessage(\"assistant\", stored, null,",
            "lastTotalTokens = 0;",
            "maybeAutoDistill();",
            "String backfill = buildSearchBackfill(reply);",
            "db.insertMessage(\"assistant\", backfill, null, null, 0, generatingConversationId);",
            "lastSearchSessionResults = null;",
            "loadMemoryUi();",
            "renderAllMessages();",
            "return id;",
        },
        {
            "statusText.setText(",
            "if (callSession().isActive()) {",
            "if (playback().finishStreamingSpeech()) {",
            "playback().synthesizeAndPlay(id, reply);",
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

    private static List<String> body(List<String> lines, String sig) {
        int i = lines.indexOf(sig);
        assertTrue("method not found: " + sig, i >= 0);
        int depth = 0;
        boolean started = false;
        for (int j = i; j < lines.size(); j++) {
            String l = lines.get(j);
            depth += count(l, '{') - count(l, '}');
            if (l.contains("{")) started = true;
            if (started && depth == 0) return lines.subList(i + 1, j);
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
    private static int occurrences(List<String> lines, String needle) {
        int n = 0;
        for (String l : lines) {
            int from = 0;
            while ((from = l.indexOf(needle, from)) >= 0) {
                n++;
                from += needle.length();
            }
        }
        return n;
    }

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
        List<String> body = body(sourceLines(), SIG);
        assertTrue("afterAiReply must stay small (was 87 lines): " + body.size(), body.size() <= 30);
        String[] order = {
            "finishReplyUi();",
            "notifyReplyIfReady(reply, failure);",
            "FloatBallService.postLoading(false);",
            "reply == null || reply.trim().isEmpty()",
            ".emptyReplyFallback(",
            "takeGeneratedImages()",
            "AssistantReplyStored.build(",
            "storeAssistantReply(stored, reply)",
            "toast(",
            "playbackAfterReply(id, reply)",
        };
        int from = 0;
        for (String needle : order) {
            int at = indexOfFrom(body, needle, from);
            assertTrue("out of order or missing in afterAiReply: " + needle, at >= 0);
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
        assertTrue("afterAiReply not found", prev >= 0);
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
            List<String> helperBody = body(lines, HELPER_SIGS[i]);
            for (String needle : REQUIRED[i]) {
                boolean found = false;
                for (String l : helperBody) if (l.contains(needle)) { found = true; break; }
                assertTrue(HELPER_SIGS[i].trim() + " lost: " + needle, found);
            }
        }
    }

    @Test
    public void finishReplyUiClearsEveryTraceBeforeDone() {
        List<String> b = body(sourceLines(), HELPER_SIGS[0]);
        // 两处 isGenerating = false（拆开写是原样：先关按钮再清尾，最后再兜一次）—— 少一处就是行为变化
        assertEquals("isGenerating must be cleared twice", 2, countLines(b, "        isGenerating = false;"));
        int wake = indexOfFrom(b, "releaseChatWakeLock();", 0);
        int done = indexOfFrom(b, "WorkSound.play(this, WorkSound.EV_DONE, true)", 0);
        int clear = indexOfFrom(b, "pushIslandDone();", 0);
        assertTrue("wake lock must be released first", wake >= 0 && wake < clear);
        assertTrue("the done sound must come last", done > clear);
    }

    @Test
    public void storeAssistantReplyKeepsStoreOrder() {
        List<String> b = body(sourceLines(), HELPER_SIGS[3]);
        String[] order = {
            "db.touchMemory(mid)",
            "lastInjectedMemoryIds.clear();",
            "lastToolLog = \"\";",
            "db.insertMessage(\"assistant\", stored, null,",
            "lastTotalTokens = 0;",
            "maybeAutoDistill();",
            "String backfill = buildSearchBackfill(reply);",
            "db.insertMessage(\"assistant\", backfill, null, null, 0, generatingConversationId);",
            "lastSearchSessionResults = null;",
            "loadMemoryUi();",
            "renderAllMessages();",
            "return id;",
        };
        int from = 0;
        for (String needle : order) {
            int at = indexOfFrom(b, needle, from);
            assertTrue("store order broken: " + needle, at >= 0);
            from = at + 1;
        }
    }

    @Test
    public void playbackOnlySpeaksDuringACall() {
        List<String> b = body(sourceLines(), HELPER_SIGS[4]);
        int status = indexOfFrom(b, "statusText.setText(", 0);
        int call = indexOfFrom(b, "if (callSession().isActive()) {", 0);
        int stream = indexOfFrom(b, "if (playback().finishStreamingSpeech()) {", 0);
        int speak = indexOfFrom(b, "playback().synthesizeAndPlay(id, reply);", 0);
        assertTrue("status text must be set before the call check", status >= 0 && status < call);
        assertTrue("streaming speech is the preferred path", stream > call && stream < speak);
        assertEquals("only one place may trigger speech", 1, occurrences(b, "synthesizeAndPlay("));
    }

    @Test
    public void guardFactsAreUnchanged() {
        List<String> lines = sourceLines();
        // 这三条决定「什么时候提醒 / 什么时候用兜底 / 什么时候放掉悬浮球 loading」
        String[] facts = {
            "if (failure == null && reply != null && !reply.trim().isEmpty()) {",
            ".emptyReplyFallback(lastToolLog != null && !lastToolLog.trim().isEmpty());",
            "FloatBallService.postLoading(false);",
            "settings == null ? null : settings.chatModel, lastTotalTokens,",
        };
        for (String f : facts) {
            boolean found = false;
            for (String l : lines) if (l.contains(f)) { found = true; break; }
            assertTrue("lost: " + f, found);
        }
    }
}
