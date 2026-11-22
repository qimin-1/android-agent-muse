package com.linyuan.app.groupchat;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/** 锁住 r474：唤醒锁/线程/线程池诊断日志改走 GmRunLog。 */
public class GmRunLogStructureTest {

    private static final Path MANAGER =
            Path.of("src/main/java/com/linyuan/app/groupchat/GroupChatManager.java");
    private static final Path HELPER =
            Path.of("src/main/java/com/linyuan/app/groupchat/GmRunLog.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void managerDelegatesAndDropsInlineLogs() throws IOException {
        String src = read(MANAGER);
        assertTrue(src.contains("GmRunLog.wakeAcquired()"));
        assertTrue(src.contains("GmRunLog.wakeAcquireFailed(e.getMessage())"));
        assertTrue(src.contains("GmRunLog.wakeReleased()"));
        assertTrue(src.contains("GmRunLog.wakeReleaseFailed(e.getMessage())"));
        assertTrue(src.contains("GmRunLog.threadStarted(roomId, this.discussPoolStat())"));
        assertTrue(src.contains("GmRunLog.threadDied(roomId, t)"));
        assertTrue(src.contains("GmRunLog.poolStat("));
        assertTrue(src.contains("GmRunLog.poolUnavailable()"));
        assertTrue(src.contains("GmRunLog.apiFail(err)"));
        assertTrue(src.contains("GmRunLog.repeatDrift(cur.name, res.repeatCount,"));
        assertTrue(src.contains("GmRunLog.repeatAdminReview(cur.name, speakLimits.repeatRetry + 1)"));
        assertTrue(src.contains("GmRunLog.toolFailAnomaly(res.toolFailCount)"));
        assertTrue(src.contains("GmRunLog.toolFailRetry(cur.name, res.toolFailCount,"));
        assertTrue(src.contains("GmRunLog.toolFailAdopted(cur.name)"));
        assertTrue(src.contains("GmRunLog.adminApprovedRetry(cur.name)"));
        assertTrue(src.contains("GmRunLog.takeoverExhausted(cur.name, takeoverCount)"));
        assertTrue(src.contains("GmRunLog.skipUnapproved(cur.name)"));
        assertTrue(src.contains("GmRunLog.archiveBackfillFailed(e.getMessage())"));
        assertTrue(src.contains("GmRunLog.inquiryReminderFailed(e.getMessage())"));
        assertTrue(src.contains("GmRunLog.assetsPromptMissing(nm, file)"));
        assertTrue(src.contains("GmRunLog.phantomHit(what)"));
        assertTrue(src.contains("GmRunLog.phantomCheckFailed(e.getMessage())"));
        assertTrue(src.contains("GmRunLog.failureNotifyFailed(ne.getMessage())"));
        assertTrue(src.contains("GmRunLog.feedbackNotifyFailed(ne.getMessage())"));
        assertTrue(src.contains("GmRunLog.endNotifyFailed(e.getMessage())"));
        assertTrue(src.contains("GmRunLog.adminReadBasicInfoFailed(e.getMessage())"));
        assertTrue(src.contains("GmRunLog.adminReadArchiveFailed(e.getMessage())"));
        assertTrue(src.contains("GmRunLog.orderEvalFailed(e.getMessage())"));
        assertTrue(src.contains("GmRunLog.repeatReviewFailed(e.getMessage())"));
        assertTrue(src.contains("GmRunLog.takeoverEventFailed(e.getMessage())"));
        assertTrue(src.contains("GmRunLog.failedRoleScanFailed(e.getMessage())"));
        assertTrue(src.contains("GmRunLog.resumePointFailed(e.getMessage())"));
        assertTrue(src.contains("GmRunLog.visionFailed(e.getMessage())"));
        assertTrue(src.contains("GmRunLog.minorityRestored(roomId, startRound, minority.size())"));
        assertTrue(src.contains("GmRunLog.autoResumed(roomId, r.lastRound)"));
        assertTrue(src.contains("GmRunLog.resumeAnchorRetry(roomId, failed.name, failed.id, anchor)"));
        assertTrue(src.contains("GmRunLog.forcedRestart(roomId)"));
        assertTrue(src.contains("GmRunLog.minorityActivated(roomId, round, minority.size(), orderedAll.size())"));
        assertTrue(src.contains("GmRunLog.breakpointInferred(roomId, inferredAnchor)"));
        assertTrue(src.contains("GmRunLog.breakpointResumed(roomId, rr0, resumeAfterMemberId)"));
        assertFalse(src.contains("\"已申请唤醒锁（熄屏后讨论继续）\""));
        assertFalse(src.contains("\"申请唤醒锁失败: \""));
        assertFalse(src.contains("\"已释放唤醒锁\""));
        assertFalse(src.contains("\"释放唤醒锁失败: \""));
        assertFalse(src.contains("\"讨论线程启动 room=\""));
        assertFalse(src.contains("\"讨论线程异常退出 room=\""));
        assertFalse(src.contains("\"讨论池 active=\""));
        assertFalse(src.contains("\"讨论池状态不可用\""));
        assertFalse(src.contains("\"角色调用失败：\""));
        assertFalse(src.contains("\"本轮生成循环（\""));
        assertFalse(src.contains("\"次生成循环，转管理员校验\""));
        assertFalse(src.contains("\"次工具调用失败\""));
        assertFalse(src.contains("\"工具反复失败且重跑用尽\""));
        assertFalse(src.contains("\"管理员/用户已批准重试「\""));
        assertFalse(src.contains("\"不再重复，跳过该角色\""));
        assertFalse(src.contains("\"反复失败且管理员未批准重试\""));
        assertFalse(src.contains("\"补档用户信息库失败: \""));
        assertFalse(src.contains("\"询问稿提醒失败: \""));
        assertFalse(src.contains("\"」的 assets 提示词: \""));
        assertFalse(src.contains("\"假完成复检命中（\""));
        assertFalse(src.contains("\"假完成复检失败（保留原回答）: \""));
        assertFalse(src.contains("\"失败通知发送异常: \""));
        assertFalse(src.contains("\"反馈通知发送异常: \""));
        assertFalse(src.contains("\"讨论结束通知失败: \""));
        assertFalse(src.contains("\"adminReadBasicInfo 读基础信息失败: \""));
        assertFalse(src.contains("\"adminReadBasicInfo 读信息库失败: \""));
        assertFalse(src.contains("\"管理员顺序评估失败: \""));
        assertFalse(src.contains("\"管理员核验生成循环失败: \""));
        assertFalse(src.contains("\"管理员接管失败事件出错: \""));
        assertFalse(src.contains("\"判定失败角色异常: \""));
        assertFalse(src.contains("\"推断续跑点失败: \""));
        assertFalse(src.contains("\"群聊图片识别失败: \""));
        assertFalse(src.contains("\"续跑恢复少数派续议 room=\""));
        assertFalse(src.contains("\"自动续跑被中断的讨论 room=\""));
        assertFalse(src.contains("\"续跑锚点=重试失败角色 room=\""));
        assertFalse(src.contains("\"上一场讨论迟迟未收尾，强制接管重启\""));
        assertFalse(src.contains("\"少数派续议激活 room=\""));
        assertFalse(src.contains("\"断点由消息历史推断 room=\""));
        assertFalse(src.contains("\"断点续跑 room=\""));
    }

    @Test
    public void helperOwnsTheLogShapes() throws IOException {
        String src = read(HELPER);
        assertTrue(src.contains("final class GmRunLog"));
        assertTrue(src.contains("static String wakeAcquired()"));
        assertTrue(src.contains("static String wakeAcquireFailed(String msg)"));
        assertTrue(src.contains("static String wakeReleased()"));
        assertTrue(src.contains("static String wakeReleaseFailed(String msg)"));
        assertTrue(src.contains("static String threadStarted(long roomId, String poolStat)"));
        assertTrue(src.contains("static String threadDied(long roomId, Throwable t)"));
        assertTrue(src.contains("static String poolStat(int discussActive, int discussMax, int queued,"));
        assertTrue(src.contains("static String poolUnavailable()"));
        assertTrue(src.contains("static String apiFail(String err)"));
        assertTrue(src.contains("static String repeatDrift(String role, int count, String sample, int next, int max)"));
        assertTrue(src.contains("static String repeatAdminReview(String role, int attempts)"));
        assertTrue(src.contains("static String toolFailAnomaly(int count)"));
        assertTrue(src.contains("static String toolFailRetry(String role, int count, int next, int max)"));
        assertTrue(src.contains("static String toolFailAdopted(String role)"));
        assertTrue(src.contains("static String adminApprovedRetry(String role)"));
        assertTrue(src.contains("static String takeoverExhausted(String role, int count)"));
        assertTrue(src.contains("static String skipUnapproved(String role)"));
        assertTrue(src.contains("static String archiveBackfillFailed(String msg)"));
        assertTrue(src.contains("static String inquiryReminderFailed(String msg)"));
        assertTrue(src.contains("static String assetsPromptMissing(String name, String file)"));
        assertTrue(src.contains("static String phantomHit(String what)"));
        assertTrue(src.contains("static String phantomCheckFailed(String msg)"));
        assertTrue(src.contains("static String failureNotifyFailed(String msg)"));
        assertTrue(src.contains("static String feedbackNotifyFailed(String msg)"));
        assertTrue(src.contains("static String endNotifyFailed(String msg)"));
        assertTrue(src.contains("static String adminReadBasicInfoFailed(String msg)"));
        assertTrue(src.contains("static String adminReadArchiveFailed(String msg)"));
        assertTrue(src.contains("static String orderEvalFailed(String msg)"));
        assertTrue(src.contains("static String repeatReviewFailed(String msg)"));
        assertTrue(src.contains("static String takeoverEventFailed(String msg)"));
        assertTrue(src.contains("static String failedRoleScanFailed(String msg)"));
        assertTrue(src.contains("static String resumePointFailed(String msg)"));
        assertTrue(src.contains("static String visionFailed(String msg)"));
        assertTrue(src.contains("static String minorityRestored(long roomId, int startRound, int minority)"));
        assertTrue(src.contains("static String autoResumed(long roomId, int lastRound)"));
        assertTrue(src.contains("static String resumeAnchorRetry(long roomId, String name, long id, long anchor)"));
        assertTrue(src.contains("static String forcedRestart(long roomId)"));
        assertTrue(src.contains("static String minorityActivated(long roomId, int round, int minority, int total)"));
        assertTrue(src.contains("static String breakpointInferred(long roomId, long anchor)"));
        assertTrue(src.contains("static String breakpointResumed(long roomId, int round, long afterMember)"));
        assertTrue(src.contains("已申请唤醒锁（熄屏后讨论继续）"));
        assertTrue(src.contains("讨论池 active="));
        assertFalse(src.contains("import android."));
    }
}