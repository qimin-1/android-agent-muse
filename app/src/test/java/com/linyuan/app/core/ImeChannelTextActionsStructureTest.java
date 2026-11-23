package com.linyuan.app.core;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/** 锁住 r385/r608：打字通道动作文案与顺序留在 ImeChannelText + ui/ImeChannelDialog。 */
public class ImeChannelTextActionsStructureTest {

    private static final Path DIALOG =
            Path.of("src/main/java/com/linyuan/app/ui/ImeChannelDialog.java");
    private static final Path HELPER =
            Path.of("src/main/java/com/linyuan/app/core/ImeChannelText.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void activityDelegatesLabelsAndKeepsRunnableOrder() throws IOException {
        String src = read(DIALOG);
        assertTrue(src.contains("ImeChannelText.actions("));
        assertTrue(src.contains("runnables.add(() -> ImeSwitcher.openImeSettings(host.activity()));"));
        assertTrue(src.contains("runnables.add(this::retryGrant);"));
        assertTrue(src.contains("runnables.add(this::toggleRestore);"));
        assertTrue(src.contains("runnables.add(this::switchBackNow);"));
        assertTrue(src.contains("runnables.add(this::testChannel);"));
        assertFalse(src.contains("actions.add(\"去开启打字通道\")"));
        assertFalse(src.contains("actions.add(\"立即切回我的输入法\")"));
        assertFalse(src.contains("改成：打完不切回"));
    }

    @Test
    public void helperOwnsAllActionLabels() throws IOException {
        String src = read(HELPER);
        assertTrue(src.contains("public static List<String> actions(boolean enabled, boolean canSilent, boolean restoreAfterTyping)"));
        assertTrue(src.contains("去开启打字通道"));
        assertTrue(src.contains("重新尝试自动切换授权"));
        assertTrue(src.contains("改成：打完不切回"));
        assertTrue(src.contains("改成：打完自动切回"));
        assertTrue(src.contains("立即切回我的输入法"));
        assertTrue(src.contains("测试一下能不能打进去"));
        assertFalse(src.contains("import android."));
    }
}