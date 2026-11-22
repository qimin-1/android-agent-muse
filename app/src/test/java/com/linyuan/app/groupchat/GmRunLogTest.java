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
}