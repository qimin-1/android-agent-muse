package com.linyuan.app.core;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/** 锁住 r436：后台运行提示文案改走 BackgroundRunText。 */
public class BackgroundRunTextStructureTest {

    private static final Path ACTIVITY = Path.of("src/main/java/com/linyuan/app/MainActivity.java");
    /** V3-030：相关实现已外提。 */
    private static final Path MISC = Path.of("src/main/java/com/linyuan/app/MiscOps.java");
    private static final Path HELPER =
            Path.of("src/main/java/com/linyuan/app/core/BackgroundRunText.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void activityDelegatesBackgroundRunTexts() throws IOException {
        String src = read(ACTIVITY) + read(MISC);
        assertTrue(src.contains(
                "android.util.Log.i(\"VC_LIFE\", com.linyuan.app.core.BackgroundRunText.taskDropped(e.getMessage()));"));
        assertTrue(src.contains(
                "android.util.Log.i(\"VC_CHAT\", com.linyuan.app.core.BackgroundRunText.wakeLockAcquired());"));
        assertTrue(src.contains(
                "android.util.Log.w(\"VC_CHAT\", com.linyuan.app.core.BackgroundRunText.wakeLockFailed(e.getMessage()));"));
        assertTrue(src.contains(
                "android.util.Log.i(\"VC_CHAT\", com.linyuan.app.core.BackgroundRunText.wakeLockReleased());"));
        assertTrue(src.contains(
                "android.util.Log.i(\"VC_VOICEPRINT\", com.linyuan.app.core.BackgroundRunText.prewarmDone("
                        + "System.currentTimeMillis() - t0));"));
        assertTrue(src.contains(
                "android.util.Log.w(\"VC_VOICEPRINT\", com.linyuan.app.core.BackgroundRunText.prewarmFailed(t));"));

        assertFalse(src.contains("\"后台任务在 Activity 销毁后到达，已丢弃: \""));
        assertFalse(src.contains("\"已申请唤醒锁（熄屏/退后台时主对话继续生成）\""));
        assertFalse(src.contains("\"申请唤醒锁失败: \""));
        assertFalse(src.contains("\"已释放唤醒锁\""));
        assertFalse(src.contains("\"模型预热完成 \""));
        assertFalse(src.contains("\"模型预热失败（不影响功能，届时再加载）: \""));
    }

    @Test
    public void helperStaysPureJvm() throws IOException {
        String src = read(HELPER);
        assertTrue(src.contains("public static String wakeLockAcquired()"));
        assertTrue(src.contains("public static String wakeLockFailed(String message)"));
        assertTrue(src.contains("public static String wakeLockReleased()"));
        assertTrue(src.contains("public static String taskDropped(String message)"));
        assertTrue(src.contains("public static String prewarmDone(long elapsedMs)"));
        assertTrue(src.contains("public static String prewarmFailed(Throwable error)"));
        assertFalse(src.contains("import android."));
    }
}