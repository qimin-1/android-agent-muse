package com.linyuan.app.core;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/** 锁住 r433：思考档位文案改走 ThinkLevelText。 */
public class ThinkLevelTextStructureTest {

    private static final Path ACTIVITY = Path.of("src/main/java/com/linyuan/app/MainActivity.java");
    /** V3-030：相关实现已外提。 */
    private static final Path MISC = Path.of("src/main/java/com/linyuan/app/MiscOps.java");
    /** L-011：人格蒸馏区外提到 PersonaPanel。 */
    private static final Path PANEL = Path.of("src/main/java/com/linyuan/app/PersonaPanel.java");
    /** V3-081：记忆整理设置块外提到 MemorySettingsBinder。 */
    private static final Path BINDER = Path.of("src/main/java/com/linyuan/app/ui/MemorySettingsBinder.java");
    /** V3-082：压缩模型控件外提到 AuxSettingsBinder。 */
    private static final Path AUX = Path.of("src/main/java/com/linyuan/app/ui/AuxSettingsBinder.java");
    private static final Path HELPER = Path.of("src/main/java/com/linyuan/app/core/ThinkLevelText.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void activityDelegatesThinkLevelTexts() throws IOException {
        String src = read(ACTIVITY) + read(PANEL) + read(MISC) + read(BINDER) + read(AUX);
        assertTrue(src.contains("com.linyuan.app.core.ThinkLevelText.personaLabel()"));
        assertTrue(src.contains("ThinkLevelText.compactLabel()"));
        assertTrue(src.contains("ThinkLevelText.memoryLabel()"));
        assertTrue(src.contains("btn.setText(com.linyuan.app.core.ThinkLevelText.button("
                + "ReasoningNegotiator.levelName(lv)));"));
        assertTrue(src.contains("com.linyuan.app.core.ThinkLevelText.pickerTitle(label),"));
        assertTrue(src.contains("toast(com.linyuan.app.core.ThinkLevelText.applied("
                + "label, ReasoningNegotiator.levelName(which)));"));

        assertFalse(src.contains("\"🧠 思考档位：\""));
        assertFalse(src.contains("label + \" · 思考档位\""));
        assertFalse(src.contains("label + \"思考档位：\""));
        assertFalse(src.contains("\"记忆整理\");"));
    }

    @Test
    public void helperOwnsThinkLevelTexts() throws IOException {
        String src = read(HELPER);
        assertTrue(src.contains("public static String button(String levelName)"));
        assertTrue(src.contains("public static String pickerTitle(String label)"));
        assertTrue(src.contains("public static String applied(String label, String levelName)"));
        assertTrue(src.contains("public static String personaLabel()"));
        assertTrue(src.contains("public static String compactLabel()"));
        assertTrue(src.contains("public static String memoryLabel()"));
        assertTrue(src.contains("🧠 思考档位："));
        assertFalse(src.contains("import android."));
    }
}