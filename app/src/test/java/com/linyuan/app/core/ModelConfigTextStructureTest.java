package com.linyuan.app.core;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/** 锁住 r416：模型配置提示改走 ModelConfigText。 */
public class ModelConfigTextStructureTest {

    private static final Path ACTIVITY = Path.of("src/main/java/com/linyuan/app/MainActivity.java");
    /** L-011：人格蒸馏区外提到 PersonaPanel。 */
    private static final Path PANEL = Path.of("src/main/java/com/linyuan/app/PersonaPanel.java");
    /** V3-081：记忆整理设置块外提到 MemorySettingsBinder。 */
    private static final Path BINDER = Path.of("src/main/java/com/linyuan/app/ui/MemorySettingsBinder.java");
    /** V3-082：压缩模型保存外提到 AuxSettingsBinder。 */
    private static final Path AUX = Path.of("src/main/java/com/linyuan/app/ui/AuxSettingsBinder.java");
    private static final Path HELPER = Path.of("src/main/java/com/linyuan/app/core/ModelConfigText.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void activityDelegatesModelConfigTexts() throws IOException {
        String src = read(ACTIVITY) + read(PANEL) + read(BINDER) + read(AUX);
        assertTrue(src.contains("toast(com.linyuan.app.core.ModelConfigText.personaSaved());"));
        assertTrue(src.contains("host.toast(ModelConfigText.compactSaved());"));
        assertTrue(src.contains("host.toast(ModelConfigText.memorySaved());"));
        assertTrue(src.contains("toast(com.linyuan.app.core.ModelConfigText.noModelsHint());"));
        assertTrue(src.contains("toast(com.linyuan.app.core.ModelConfigText.taskWillUse(modelOut[0]));"));

        assertFalse(src.contains("\"蒸馏模型配置已保存\""));
        assertFalse(src.contains("\"压缩模型配置已保存\""));
        assertFalse(src.contains("\"记忆整理模型已保存\""));
        assertFalse(src.contains("\"这个服务商还没有填模型列表"));
        assertFalse(src.contains("\"这个任务将使用：\" + modelOut[0]"));
    }

    @Test
    public void helperOwnsModelConfigTexts() throws IOException {
        String src = read(HELPER);
        assertTrue(src.contains("public static String personaSaved()"));
        assertTrue(src.contains("public static String compactSaved()"));
        assertTrue(src.contains("public static String memorySaved()"));
        assertTrue(src.contains("public static String noModelsHint()"));
        assertTrue(src.contains("public static String taskWillUse(String model)"));
        assertTrue(src.contains("这个任务将使用"));
        assertFalse(src.contains("import android."));
    }
}