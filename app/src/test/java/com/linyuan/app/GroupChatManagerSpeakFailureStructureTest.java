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
 * 锁住第 296 轮对 GroupChatManager.handleSpeakFailure 的拆分：原来 67 行里同时做「失败记账、失败通知、
 * 自动重试/管理员接管判定」，现在记账与通知各是一个方法，主方法只剩判定与返回。
 *
 * <p>失败处理的行为契约：能自动重试就先把房间挡住 waitMs；失败必须进聊天记录（⚠️ 系统消息）、异常表
 * （api_fail，限流/非限流与重试次数）、以及系统通知（标题空则「群聊」）；通知异常只记日志不能影响流程；
 * 自动重试用完则转管理员，接管次数到上限后跳过角色。
 */
public class GroupChatManagerSpeakFailureStructureTest {

    /** V3-031：失败判定主方法随讨论引擎搬到 GmDiscussionOps，记账与通知仍在管理器里。 */
    private static final String REL_OPS = "src/main/java/com/linyuan/app/groupchat/GmDiscussionOps.java";

    private static final String REL = "src/main/java/com/linyuan/app/groupchat/GroupChatManager.java";

    private static final String SIG = "    static FailureVerdict handleSpeakFailure(final GroupChatManager m,";

    private static final String SIG_RECORD = "   void recordSpeakFailure(long roomId, int round, AppDatabase.GmMember cur, String err,";

    private static final String SIG_NOTIFY = "   void notifySpeakFailure(long roomId, AppDatabase.GmMember cur, String errShown, String cardTip) {";

    private static List<String> cacheOps;

    private static synchronized List<String> opsSourceLines() {
        if (cacheOps != null) return cacheOps;
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, REL_OPS);
            if (f.isFile()) return cacheOps = readLines(f);
            dir = dir.getParentFile();
        }
        fail("GmDiscussionOps.java not found from " + new File("").getAbsolutePath());
        return null;
    }

    private static String opsBodyText(String sig) {
        List<String> lines = opsSourceLines();
        return String.join("\n", bodyAt(lines, signatureAt(lines, sig)));
    }

    private static List<String> cache;

    private static synchronized List<String> sourceLines() {
        if (cache != null) return cache;
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, REL);
            if (f.isFile()) return cache = readLines(f);
            dir = dir.getParentFile();
        }
        fail("GroupChatManager.java not found from " + new File("").getAbsolutePath());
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

    private static String bodyText(String sig) {
        List<String> lines = sourceLines();
        return String.join("\n", bodyAt(lines, signatureAt(lines, sig)));
    }

    @Test
    public void mainStaysUnderTheBar() {
        List<String> b = bodyAt(opsSourceLines(), signatureAt(opsSourceLines(), SIG));
        assertTrue("handleSpeakFailure must stay under the 55-line bar (was 67): " + b.size(), b.size() <= 50);
    }

    @Test
    public void mainNoLongerRecordsOrNotifies() {
        String all = opsBodyText(SIG);
        assertFalse("main must not insert chat message", all.contains("insertGmMessage("));
        assertFalse("main must not insert anomaly", all.contains("insertGmAnomaly("));
        assertFalse("main must not send notification", all.contains("ChatNotifier."));
        assertFalse("main must not build notify locals", all.contains("failRole"));
    }

    @Test
    public void helpersFollowTheMainMethodInOrder() {
        List<String> lines = sourceLines();
        int recordAt = signatureAt(lines, SIG_RECORD);
        int notifyAt = signatureAt(lines, SIG_NOTIFY);
        assertTrue("notify must follow record in the manager", notifyAt > recordAt);
    }

    @Test
    public void recordKeepsMessageAnomalyAndLog() {
        String b = bodyText(SIG_RECORD);
        assertTrue(b.contains("this.db.insertGmMessage(roomId, 0L, GmShellText.systemRole(), GmIcons.warn(),"));
        assertTrue(b.contains("GmFailureText.systemNotice(cur.name, err), false, \"system\", 0);"));
        assertTrue(b.contains("android.util.Log.w(\"VC_GM\", GmRunLog.speakFailed(roomId, cur.name, cooldownSec,"));
        assertTrue(b.contains("this.db.insertGmAnomaly(roomId, round, cur.id, cur.name, \"api_fail\","));
        assertTrue(b.contains("GmFailureText.anomalySummary(rateLimited, cooldownSec, retryCount, canAutoRetry),"));
        assertFalse("anomaly wording must live in GmFailureText", b.contains("自动重试已用完，转管理员"));
    }

    @Test
    public void notifyKeepsTitleFallbackAndSwallowsErrors() {
        String b = bodyText(SIG_NOTIFY);
        assertTrue(b.contains("final String failRole = cur.name;"));
        assertTrue(b.contains("final String failWhy = errShown;"));
        assertTrue(b.contains("com.linyuan.app.groupchat.ChatNotifier.notifyGroupFailure("));
        assertTrue(b.contains("GmShellText.roomTitle(roomForMsg == null ? null : roomForMsg.title),"));
        assertTrue(b.contains("failRole, GmNotifyText.failureBody(failWhy, cardTip));"));
        assertTrue(b.contains("android.util.Log.w(\"VC_GM\", GmRunLog.failureNotifyFailed(ne.getMessage()));"));
    }

    @Test
    public void mainKeepsRetryAndTakeoverFlow() {
        String b = opsBodyText(SIG);
        assertTrue(b.contains("m.ui.post(() -> {"));
        assertTrue(b.contains("m.renderChat();"));
        assertTrue(b.contains("m.refreshStartButton();"));
        assertTrue(b.contains("return new FailureVerdict(FailureVerdict.Kind.WAIT_THEN_RETRY, takeoverCount);"));
        assertTrue(b.contains("m.askAdminToHandleFailure(roomId, cur, round, errShown,"));
        assertTrue(b.contains("if (takeoverCount < MAX_ADMIN_TAKEOVER) {"));
        assertTrue(b.contains("AdminWait wait = m.awaitAdminRetryDecision(roomId);"));
        assertTrue(b.contains("return new FailureVerdict(FailureVerdict.Kind.RETRY, takeoverCount);"));
        assertTrue(b.contains("return new FailureVerdict(FailureVerdict.Kind.SKIP, takeoverCount);"));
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
        fail("GroupChatManager.java not found");
    }
}