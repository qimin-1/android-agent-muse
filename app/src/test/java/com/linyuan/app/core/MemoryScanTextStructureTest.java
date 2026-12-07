package com.linyuan.app.core;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/** 锁住 r399：记忆扫描状态文案改走 MemoryScanText。 */
public class MemoryScanTextStructureTest {

    private static final Path ACTIVITY = Path.of("src/main/java/com/linyuan/app/MainActivity.java");
    /** V3-030：相关实现已外提。 */
    private static final Path MISC = Path.of("src/main/java/com/linyuan/app/MiscOps.java");
    /** V3-081：记忆整理设置块外提到 MemorySettingsBinder。 */
    private static final Path BINDER = Path.of("src/main/java/com/linyuan/app/ui/MemorySettingsBinder.java");
    private static final Path HELPER = Path.of("src/main/java/com/linyuan/app/core/MemoryScanText.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void activityDelegatesMemoryScanTexts() throws IOException {
        String src = read(ACTIVITY) + read(MISC) + read(BINDER);
        assertTrue(src.contains("MemoryScanText.emptyStatus()"));
        assertTrue(src.contains("host.toast(MemoryScanText.emptyToast());"));
        assertTrue(src.contains("MemoryScanText.startStatus(convs.size())"));
        assertTrue(src.contains("host.toast(MemoryScanText.startToast(convs.size()));"));
        assertTrue(src.contains("MemoryScanText.doneStatus(!err.isEmpty())"));
        assertTrue(src.contains("host.toast(MemoryScanText.doneToast(!err.isEmpty()));"));
        assertTrue(src.contains("v.setText(MemoryScanText.lastError(when, err));"));
        assertFalse(src.contains("\"没有待整理的对话（全部都已处理）\""));
        assertFalse(src.contains("\"没有待整理的对话\""));
        assertFalse(src.contains("\"开始扫描 \" + convs.size()"));
        assertFalse(src.contains("\"已开始扫描 \" + convs.size()"));
        assertFalse(src.contains("err.isEmpty() ? \"扫描完成（全部已整理）\""));
        assertFalse(src.contains("err.isEmpty() ? \"历史对话扫描完成\""));
        assertFalse(src.contains("\"上次整理失败（\" + when"));
        assertTrue(src.contains(
                "com.linyuan.app.core.MemoryScanText.storeBanner(added, updated)"));
        assertFalse(src.contains("\"已记住 \" + added + \" 条、更新 \""));
        assertFalse(src.contains("? \"已记住 \" + added + \" 条、更新 \""));
    }

    @Test
    public void helperOwnsMemoryScanTexts() throws IOException {
        String src = read(HELPER);
        assertTrue(src.contains("public static String emptyStatus()"));
        assertTrue(src.contains("public static String emptyToast()"));
        assertTrue(src.contains("public static String startStatus(int count)"));
        assertTrue(src.contains("public static String startToast(int count)"));
        assertTrue(src.contains("public static String doneStatus(boolean hasError)"));
        assertTrue(src.contains("public static String doneToast(boolean hasError)"));
        assertTrue(src.contains("public static String lastError(String when, String err)"));
        assertTrue(src.contains("public static String storeBanner(int added, int updated)"));
        assertTrue(src.contains("上次整理失败（"));
        assertTrue(src.contains("历史对话扫描完成"));
        assertFalse(src.contains("import android."));
    }
}