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
 * 锁住第 264 轮对 AutoReply.onNotification 的拆分：原来 63 行是一条「拦截链」——开关 → 是否 WX →
 * 主对话 → 通话 → 时段 → 忙 → 无障碍 → 通知使用权 → 抢占用位 → 起服务，每级都带日志/事件/提示三条副产物。
 * 现在让路（主对话+通话）、权限缺失、起服务各成一个方法。
 *
 * <p>顺序就是产品语义：用户在主对话里不能被抢手机、通话中不能被打断、时段外不回复、上一次还在跑就不排队、
 * 无障碍被 ColorOS 撤销时要指路重开。任何一级提前/推迟都会让 WX 消息在错误的时候把手机抢走。
 */
public class AutoReplyNotificationStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/groupchat/AutoReply.java";

    private static final String SIG = "    public static void onNotification(Context ctx, String pkg) {";

    private static final String SIG_CTX = "    private static boolean blockedByUserContext(Context ctx) {";

    private static final String SIG_PERM = "    private static boolean blockedByPermissions(Context ctx) {";

    private static final String SIG_START = "    private static void startReplyService(Context ctx) {";

    private static final String[] MAIN = {
            "if (ctx == null) return;",
            "try {",
            "if (!enabled(ctx)) return;",
            "if (!isWeChat(pkg)) return;",
            "if (blockedByUserContext(ctx)) return;",
            "if (!inTimeWindow(ctx, System.currentTimeMillis())) {",
            "android.util.Log.i(\"VC_AUTOREPLY\", AutoReplyFlowText.outOfWindowLog());",
            "rememberEvent(ctx, AutoReplyFlowText.outOfWindowEvent());",
            "return;",
            "}",
            "if (busy) {",
            "android.util.Log.i(\"VC_AUTOREPLY\", AutoReplyFlowText.busyLog());",
            "return;",
            "}",
            "if (blockedByPermissions(ctx)) return;",
            "startReplyService(ctx);",
            "} catch (Throwable t) {",
            "android.util.Log.w(\"VC_AUTOREPLY\", AutoReplyFlowText.notificationError(t));",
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
        fail("AutoReply.java not found from " + new File("").getAbsolutePath());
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
    public void mainKeepsGuardOrder() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("onNotification must stay small (was 63 lines): " + b.size(), b.size() <= 26);
        assertEquals("main statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerToastsOrMarksBlocked() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("main must not toast", all.contains("toastBlocked("));
        assertFalse("main must not mark blocked", all.contains("AutoReplyNotice.markBlocked("));
        assertFalse("main must not start the service", all.contains("AutoReplyService.start("));
        assertFalse("main must not acquire the slot", all.contains("tryAcquire("));
    }

    @Test
    public void helpersFollowTheMainMethodInGuardOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_CTX, SIG_PERM, SIG_START}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void userContextKeepsBothBlockersAndCopy() {
        String b = bodyText(SIG_CTX);
        assertTrue(b.contains("if (userInMainChat) {"));
        assertTrue(b.contains("rememberEvent(ctx, AutoReplyFlowText.inMainChatEvent());"));
        assertTrue(b.contains("toastBlocked(ctx, AutoReplyFlowText.inMainChatToast());"));
        assertTrue(b.contains("if (callActive) {"));
        assertTrue(b.contains("toastBlocked(ctx, AutoReplyFlowText.inCallToast());"));
        assertTrue(b.contains("return false;"));
    }

    @Test
    public void permissionsKeepAccessibilityGuidance() {
        String b = bodyText(SIG_PERM);
        assertTrue(b.contains("AutoReplyNotice.markBlocked(ctx, AutoReplyFlowText.blockedNoAccessibility());"));
        assertTrue(b.contains("toastBlocked(ctx, AutoReplyFlowText.accessibilityRevokedToast());"));
        assertTrue(b.contains("AutoReplyNotice.markBlocked(ctx, AutoReplyFlowText.blockedNoNotif());"));
        assertTrue(b.contains("return false;"));
    }

    @Test
    public void startKeepsAcquireAndFailureRelease() {
        String b = bodyText(SIG_START);
        assertTrue(b.contains("if (!tryAcquire(AutoReplyFlowText.triggerWeChat())) return;"));
        assertTrue(b.contains("AutoReplyService.start(ctx);"));
        assertTrue(b.contains("rememberEvent(ctx, AutoReplyFlowText.triggeredEvent());"));
        assertTrue(b.contains("String reason = String.valueOf(t.getMessage());"));
        assertTrue(b.contains("release(AutoReplyFlowText.serviceFailRelease(reason));"));
        assertTrue(b.contains("android.util.Log.w(\"VC_AUTOREPLY\", AutoReplyFlowText.serviceFailLog(t));"));
        assertTrue(b.contains("rememberEvent(ctx, AutoReplyFlowText.serviceFailEvent(reason));"));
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
        fail("AutoReply.java not found");
    }
}