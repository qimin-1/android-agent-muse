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
 * 锁住第 205 轮对 GroupChatManager.startDiscussion 的拆分：原来 62 行里连做「三道启动闸门 →
 * 建 run 并复位 → 进场（占后台、亮运行态、落系统消息）→ 起讨论线程（含整段崩溃收尾）」，
 * 现在主方法只留 10 条编排，闸门/进场/线程/崩溃各成方法。
 *
 * <p>讨论启动是群聊最重的一条路径：重复启动要拦、上一场没收尾要等 20 次再强制接管、并行要有上限、
 * 线程崩了必须摘运行态并插系统消息。任何一处漏掉，群会卡在「讨论中」再也开不起来。
 */
public class GroupChatManagerStartDiscussionStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/groupchat/GroupChatManager.java";

    private static final String SIG = "   private void startDiscussion() {";

    private static final String SIG_ADMIT = "   private boolean admitDiscussionStart(long roomId) {";

    private static final String SIG_PREPARE = "   private void prepareDiscussionSession(long roomId) {";

    private static final String SIG_THREAD = "   private void startDiscussionThread(long roomId, final RoomRun run) {";

    private static final String SIG_CRASH = "   private void handleDiscussionCrash(long roomId, Throwable t) {";

    private static final String[] MAIN = {
            "long roomId = this.currentRoomId;",
            "if (roomId <= 0L) return;",
            "if (!admitDiscussionStart(roomId)) return;",
            "final RoomRun run = this.runOf(roomId);",
            "run.stop.set(false);",
            "run.awaitingInquiry = false;",
            "this.resetRoomBuf(roomId);",
            "this.detachLiveMemberCard();",
            "prepareDiscussionSession(roomId);",
            "startDiscussionThread(roomId, run);",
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
        int depth = 0;
        for (int j = decl; j < lines.size(); j++) {
            depth += count(lines.get(j), '{') - count(lines.get(j), '}');
            if (depth == 0) return lines.subList(decl + 1, j);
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
    public void mainOnlyAdmitsPreparesAndStarts() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("startDiscussion must stay small (was 62 lines): " + b.size(), b.size() <= 14);
        assertEquals("main statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerCarriesTheGatesOrTheThread() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("main must not toast", all.contains("showToast("));
        assertFalse("main must not write the system message", all.contains("insertGmMessage("));
        assertFalse("main must not run the loop", all.contains("runDiscussionLoop("));
        assertFalse("main must not submit work", all.contains("bgExecute("));
    }

    @Test
    public void helpersFollowTheMainMethodInPipelineOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_ADMIT, SIG_PREPARE, SIG_THREAD, SIG_CRASH}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void admitKeepsAllThreeGates() {
        String b = bodyText(SIG_ADMIT);
        assertTrue(b.contains("RoomRun priorRun = this.roomRuns.get(roomId);"));
        assertTrue(b.contains("if (priorRun != null && !priorRun.stop.get()) {"));
        assertTrue(b.contains("this.showToast(GmStartGate.busy());"));
        assertTrue(b.contains("int tries = this.pendingStartTries.merge(roomId, 1, Integer::sum);"));
        assertTrue(b.contains("if (GmStartGate.shouldWait(tries)) {"));
        assertTrue(b.contains("this.ui.postDelayed(this::startDiscussion, 300L);"));
        assertTrue(b.contains("GmRunLog.forcedRestart(roomId)"));
        assertTrue(b.contains("this.roomRuns.remove(roomId);"));
        assertTrue(b.contains("if (GmStartGate.atLimit(this.roomRuns.size(), MAX_PARALLEL_ROOMS)) {"));
        assertTrue(b.contains("GmStartGate.limitMessage("));
        assertTrue(b.contains("return true;"));
        assertEquals("admit must have three false exits", 3,
                b.split("return false;", -1).length - 1);
    }

    @Test
    public void prepareOccupiesWorkAndWritesTheBanner() {
        String b = bodyText(SIG_PREPARE);
        assertTrue(b.contains("this.beginBgWork(\"discuss\");"));
        assertTrue(b.contains("this.running = true;"));
        assertTrue(b.contains("this.runningRoomId = roomId;"));
        assertTrue(b.contains("this.refreshStartButton();"));
        assertTrue(b.contains("GmDiscussionText.startedBanner()"));
        assertTrue(b.contains("false, \"system\", 0);"));
        assertTrue(b.contains("this.renderChat();"));
    }

    @Test
    public void threadRunsTheLoopAndHandsCrashesOff() {
        String b = bodyText(SIG_THREAD);
        assertTrue(b.contains("this.bgExecute(this.discussExecutor, () -> {"));
        assertTrue(b.contains("GmRunLog.threadStarted(roomId, this.discussPoolStat())"));
        assertTrue(b.contains("try {"));
        assertTrue(b.contains("GmDiscussionOps.runDiscussionLoop(this, roomId, run);"));
        assertTrue(b.contains("} catch (Throwable t) {"));
        assertTrue(b.contains("handleDiscussionCrash(roomId, t);"));
    }

    @Test
    public void crashTearsDownEverything() {
        String b = bodyText(SIG_CRASH);
        assertTrue(b.contains("GmRunLog.threadDied(roomId, t)"));
        assertTrue(b.contains("try { this.roomRuns.remove(roomId); } catch (Throwable ignored) { }"));
        assertTrue(b.contains("try { this.endBgWork(\"discuss\"); } catch (Throwable ignored) { }"));
        assertTrue(b.contains("if (this.runningRoomId == roomId) {"));
        assertTrue(b.contains("this.running = false;"));
        assertTrue(b.contains("this.runningRoomId = 0L;"));
        assertTrue(b.contains("this.db.setGmRoomBlockedUntil(roomId, 0L);"));
        assertTrue(b.contains("this.ui.post(() -> this.resetRoomBuf(roomId));"));
        assertTrue(b.contains("GmRunNotices.crashNotice(String.valueOf(t))"));
    }

    @Test
    public void fileStaysCrlf() {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, REL);
            if (f.isFile()) {
                try {
                    String text = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
                    assertTrue("GroupChatManager.java must stay CRLF", text.contains("\r\n"));
                    assertEquals("no bare LF lines allowed in this file",
                            text.split("\r\n", -1).length - 1, text.split("\n", -1).length - 1);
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