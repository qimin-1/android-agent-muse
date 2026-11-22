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
        assertFalse(src.contains("\"已申请唤醒锁（熄屏后讨论继续）\""));
        assertFalse(src.contains("\"申请唤醒锁失败: \""));
        assertFalse(src.contains("\"已释放唤醒锁\""));
        assertFalse(src.contains("\"释放唤醒锁失败: \""));
        assertFalse(src.contains("\"讨论线程启动 room=\""));
        assertFalse(src.contains("\"讨论线程异常退出 room=\""));
        assertFalse(src.contains("\"讨论池 active=\""));
        assertFalse(src.contains("\"讨论池状态不可用\""));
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
        assertTrue(src.contains("已申请唤醒锁（熄屏后讨论继续）"));
        assertTrue(src.contains("讨论池 active="));
        assertFalse(src.contains("import android."));
    }
}