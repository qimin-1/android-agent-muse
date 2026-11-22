package com.linyuan.app.groupchat;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** r474：唤醒锁/线程/线程池诊断日志的措辞。 */
public class GmRunLogTest {

    @Test
    public void wakeLockLifecycle() {
        assertEquals("已申请唤醒锁（熄屏后讨论继续）", GmRunLog.wakeAcquired());
        assertEquals("申请唤醒锁失败: boom", GmRunLog.wakeAcquireFailed("boom"));
        assertEquals("已释放唤醒锁", GmRunLog.wakeReleased());
        assertEquals("释放唤醒锁失败: boom", GmRunLog.wakeReleaseFailed("boom"));
    }

    @Test
    public void wakeLockFailuresKeepNullLiteral() {
        assertEquals("申请唤醒锁失败: null", GmRunLog.wakeAcquireFailed(null));
        assertEquals("释放唤醒锁失败: null", GmRunLog.wakeReleaseFailed(null));
    }

    @Test
    public void threadStartedCarriesRoomAndPool() {
        assertEquals("讨论线程启动 room=7 | x",
                GmRunLog.threadStarted(7L, "x"));
    }

    @Test
    public void threadDiedCarriesThrowable() {
        String msg = GmRunLog.threadDied(7L, new IllegalStateException("boom"));
        assertEquals("讨论线程异常退出 room=7 : java.lang.IllegalStateException: boom", msg);
    }

    @Test
    public void poolStatShapeIsStable() {
        assertEquals("讨论池 active=2/4 queued=1 | 后台池 active=3/6 | 在跑房间=5",
                GmRunLog.poolStat(2, 4, 1, 3, 6, 5));
    }

    @Test
    public void poolUnavailableIsReadable() {
        assertTrue(GmRunLog.poolUnavailable().contains("讨论池状态不可用"));
    }

    @Test
    public void apiFailKeepsUnknownLiteral() {
        assertEquals("角色调用失败：boom", GmRunLog.apiFail("boom"));
        assertEquals("角色调用失败：未知", GmRunLog.apiFail(null));
    }

    @Test
    public void repeatDriftAndAdminReview() {
        assertEquals("「架构师」本轮生成循环（3 次 × 重复片段），丢弃并原参数重跑第 1/2 次",
                GmRunLog.repeatDrift("架构师", 3, "重复片段", 1, 2));
        assertEquals("「架构师」连续 3 次生成循环，转管理员校验",
                GmRunLog.repeatAdminReview("架构师", 3));
    }

    @Test
    public void toolFailFamily() {
        assertEquals("本轮有 2 次工具调用失败", GmRunLog.toolFailAnomaly(2));
        assertEquals("「架构师」本轮有 2 次工具调用失败，丢弃产出重跑第 1/3 次",
                GmRunLog.toolFailRetry("架构师", 2, 1, 3));
        assertEquals("「架构师」工具反复失败且重跑用尽，照常采信本轮产出（不阻塞讨论）",
                GmRunLog.toolFailAdopted("架构师"));
    }

    @Test
    public void peripheralFailuresKeepPrefixes() {
        assertEquals("补档用户信息库失败: boom", GmRunLog.archiveBackfillFailed("boom"));
        assertEquals("询问稿提醒失败: boom", GmRunLog.inquiryReminderFailed("boom"));
        assertEquals("失败通知发送异常: boom", GmRunLog.failureNotifyFailed("boom"));
        assertEquals("反馈通知发送异常: boom", GmRunLog.feedbackNotifyFailed("boom"));
        assertEquals("讨论结束通知失败: boom", GmRunLog.endNotifyFailed("boom"));
    }

    @Test
    public void assetsPromptMissingCarriesNameAndFile() {
        assertEquals("读不到角色「架构师」的 assets 提示词: prompts/a.md",
                GmRunLog.assetsPromptMissing("架构师", "prompts/a.md"));
    }

    @Test
    public void phantomFamily() {
        assertEquals("假完成复检命中（说了但没存）：正文说做了，库里没有对应记录",
                GmRunLog.phantomHit("说了但没存"));
        assertEquals("假完成复检失败（保留原回答）: boom", GmRunLog.phantomCheckFailed("boom"));
    }

    @Test
    public void adminSubsystemFailuresKeepPrefixes() {
        assertEquals("adminReadBasicInfo 读基础信息失败: boom", GmRunLog.adminReadBasicInfoFailed("boom"));
        assertEquals("adminReadBasicInfo 读信息库失败: boom", GmRunLog.adminReadArchiveFailed("boom"));
        assertEquals("管理员顺序评估失败: boom", GmRunLog.orderEvalFailed("boom"));
        assertEquals("管理员核验生成循环失败: boom", GmRunLog.repeatReviewFailed("boom"));
        assertEquals("管理员接管失败事件出错: boom", GmRunLog.takeoverEventFailed("boom"));
    }

    @Test
    public void resumeAndVisionFailures() {
        assertEquals("判定失败角色异常: boom", GmRunLog.failedRoleScanFailed("boom"));
        assertEquals("推断续跑点失败: boom", GmRunLog.resumePointFailed("boom"));
        assertEquals("群聊图片识别失败: boom", GmRunLog.visionFailed("boom"));
    }

    @Test
    public void resumeFamilyLogs() {
        assertEquals("续跑恢复少数派续议 room=7 round=3 minority=2",
                GmRunLog.minorityRestored(7L, 3, 2));
        assertEquals("自动续跑被中断的讨论 room=7 round=5", GmRunLog.autoResumed(7L, 5));
        assertEquals("续跑锚点=重试失败角色 room=7 failed=架构师(id=3) anchor=42",
                GmRunLog.resumeAnchorRetry(7L, "架构师", 3L, 42L));
    }

    @Test
    public void minorityAndRestartLogs() {
        assertEquals("room=7 上一场讨论迟迟未收尾，强制接管重启", GmRunLog.forcedRestart(7L));
        assertEquals("少数派续议激活 room=7 round=4 minority=2/9",
                GmRunLog.minorityActivated(7L, 4, 2, 9));
    }

    @Test
    public void breakpointFamilyLogs() {
        assertEquals("断点由消息历史推断 room=7 anchor=42（本次之前跑的讨论没有断点字段）",
                GmRunLog.breakpointInferred(7L, 42L));
        assertEquals("断点续跑 room=7 round=4 afterMember=3",
                GmRunLog.breakpointResumed(7L, 4, 3L));
    }

    @Test
    public void miscRunLogs() {
        assertEquals("后台任务在 shutdown 后到达，已丢弃: boom",
                GmRunLog.bgTaskDiscarded("boom"));
        assertEquals("轮末发现 2 条顺序类反馈，交给管理员分析 room=7",
                GmRunLog.orderFeedbackDiscovered(2, 7L));
        assertEquals("角色请求失败 room=7 role=架构师 cooldown=30s rateLimited=true"
                        + " canAutoRetry=false retry=1 : HTTP 429",
                GmRunLog.speakFailed(7L, "架构师", 30, true, false, 1, "HTTP 429"));
    }

    @Test
    public void adminDecisionLogs() {
        assertEquals("管理员/用户已批准重试「架构师」，重新发起请求",
                GmRunLog.adminApprovedRetry("架构师"));
        assertEquals("「架构师」本轮已让管理员接管 2 次，不再重复，跳过该角色",
                GmRunLog.takeoverExhausted("架构师", 2));
        assertEquals("「架构师」反复失败且管理员未批准重试，跳过该角色",
                GmRunLog.skipUnapproved("架构师"));
    }
}