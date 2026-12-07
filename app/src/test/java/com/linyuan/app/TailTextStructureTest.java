package com.linyuan.app;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import org.junit.Test;

/**
 * 锁住第 451 轮把最后一批 Activity 中文文案收口到 core helper 的结果：
 * 系统提示词默认人格、群聊导出格式、上下文用量面板、点击录制标签、打字通道外壳、
 * 搜索池状态、声纹超时与检索结果块都不再写在 MainActivity 里。
 */
public class TailTextStructureTest {

    private static final String MAIN = "src/main/java/com/linyuan/app/MainActivity.java";

    private static final String CORE = "src/main/java/com/linyuan/app/core/";

    private static File find(String rel) {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, rel);
            if (f.isFile()) return f;
            dir = dir.getParentFile();
        }
        fail(rel + " not found from " + new File("").getAbsolutePath());
        return null;
    }

    private static String read(String rel) {
        try {
            return new String(Files.readAllBytes(find(rel).toPath()), StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    @Test
    public void mainNoLongerFormatsTheseTexts() {
        // L-011：声纹采集、人格蒸馏、设置页表单外提到三个同包类，合起来看。
        String src = read(MAIN) + "\n" + read("src/main/java/com/linyuan/app/MemoryPromptAssembler.java")
                + "\n" + read("src/main/java/com/linyuan/app/VoiceprintPanel.java")
                + "\n" + read("src/main/java/com/linyuan/app/PersonaPanel.java")
                + "\n" + read("src/main/java/com/linyuan/app/SettingsFormPanel.java")
                + "\n" + read("src/main/java/com/linyuan/app/AssistantSupport.java");
        String[] gone = {
            "你是lin渊。回答自然、口语化",
            "[实体:",
            "[知识库 \" + head",
            "任意界面",
            "本应用",
            "? \"点位 \" + (index + 1)",
            "用户按了「清空重录」并确认",
            "池子状态：已启用 ",
            "池子状态：未启用（用上面的单密钥）",
            "声纹分析超时",
            "=== 群聊记录（多人讨论）===",
            "g.speaker == null ? \"成员\"",
            "用户本人的思维分身",
            "⌨️ 打字通道",
            "lin渊打字通道测试",
            "这个助手自己的三本记忆",
            "总占用: ",
            "剩余可用: ",
        };
        for (String text : gone) {
            assertFalse("MainActivity must delegate: " + text, src.contains(text));
        }
        String[] delegations = {
            "SystemPromptText.defaultPersonaPrompt()",
            "SystemPromptText.selfPersonaPrompt(",
            "SystemPromptText.selfPersonaRoleDesc()",
            "ContextBlockText.entityBlock(",
            "ContextUsageText.build(",
            "GmExportText.roleLabel(",
            "GmExportText.groupHeader()",
            "GmExportText.memberFallback()",
            "SettingsFeedbackText.searchProbeKeyword()",
            "SettingsFeedbackText.searchPoolActive(",
            "SettingsFeedbackText.searchPoolInactive()",
            "VoiceprintText.analyzeTimeoutLabel()",
        };
        for (String text : delegations) {
            assertTrue("missing delegation: " + text, src.contains(text));
        }
        // r636 起点位录制的标签文案随会话外提到 TapRecordingSession。
        String tap = read("src/main/java/com/linyuan/app/tools/TapRecordingSession.java");
        String[] tapDelegations = {
            "TapRecordingText.anyScreenLabel()",
            "TapRecordingText.thisAppLabel()",
            "TapRecordingText.pointLabel(index)",
            "TapRecordingText.pointLabelForApp(",
            "TapRecordingText.clearConfirmReason()",
        };
        for (String text : tapDelegations) {
            assertTrue("missing tap delegation: " + text, tap.contains(text));
        }
        String ime = read("src/main/java/com/linyuan/app/ui/ImeChannelDialog.java");
        String[] imeDelegations = {
            "ImeChannelText.panelTitle()",
            "ImeChannelText.closeButton()",
            "ImeChannelText.selfTestText()",
        };
        for (String text : imeDelegations) {
            assertTrue("missing IME delegation: " + text, ime.contains(text));
        }
        assertTrue(read("src/main/java/com/linyuan/app/data/KnowledgeSearch.java")
                .contains("com.linyuan.app.core.ContextBlockText.knowledgeBlock("));
    }

    @Test
    public void helpersStayPureAndExposeTheirApi() {
        String[] files = {
            "ContextBlockText.java",
            "ContextUsageText.java",
            "GmExportText.java",
            "SystemPromptText.java",
            "TapRecordingText.java",
            "ImeChannelText.java",
            "SettingsFeedbackText.java",
            "VoiceprintText.java",
        };
        for (String name : files) {
            String src = read(CORE + name);
            assertTrue(name + " must stay core-only", !src.contains("android."));
            assertFalse(name + " must not import Activity",
                    src.contains("import com.linyuan.app.MainActivity"));
        }
        String ctx = read(CORE + "ContextUsageText.java");
        assertTrue(ctx.contains("public static String build("));
        assertTrue(ctx.contains("Fmt.num("));
        assertTrue(read(CORE + "ContextBlockText.java")
                .contains("public static String entityBlock(String type, String name, String attributes)"));
        assertTrue(read(CORE + "ContextBlockText.java")
                .contains("public static String knowledgeBlock(String head, int chunkIndex, String chunk)"));
        assertTrue(read(CORE + "GmExportText.java").contains("public static String roleLabel(boolean user)"));
        assertTrue(read(CORE + "SystemPromptText.java")
                .contains("public static String selfPersonaPrompt(String personaName, String profile)"));
        assertTrue(read(CORE + "SettingsFeedbackText.java")
                .contains("public static String searchPoolActive(int keys, int cooldownSec)"));
        assertTrue(read(CORE + "VoiceprintText.java")
                .contains("public static String analyzeTimeoutLabel()"));
    }
}
