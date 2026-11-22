package com.linyuan.app.core;

import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Arrays;

import static org.junit.Assert.assertEquals;

/**
 * 锁住主对话/助手两套系统提示词的整段输出（按开关组合取 SHA-256）：
 * 拆 build() 时任何一句、任何空行或空格变化都会让哈希对不上。
 */
public class SystemPromptTextTest {

    private static String sha256(String s) throws Exception {
        byte[] d = MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8));
        StringBuilder sb = new StringBuilder();
        for (byte b : d) sb.append(String.format("%02x", b));
        return sb.toString();
    }

    private static SystemPromptText.Input base() {
        SystemPromptText.Input in = new SystemPromptText.Input();
        in.timeLine = "【时间】10-24 12:00\n";
        in.basePrompt = "你是林渊，一个住在手机里的助手。";
        return in;
    }

    private static String digest(SystemPromptText.Input in) throws Exception {
        return sha256(SystemPromptText.build(in));
    }

    @Test
    public void memoryOffKeepsItsExactPrompt() throws Exception {
        assertEquals("305adf3a8e85c37301503e118e0097722028084e61b1c0b37de66575afbd08b0", digest(base()));
    }

    @Test
    public void mainChatWithEverythingOnKeepsItsExactPrompt() throws Exception {
        SystemPromptText.Input in = base();
        in.memoryEnabled = true;
        in.useMemoryTools = true;
        in.phoneBlock = "[当前手机状态] 已解锁 3 次。\n";
        in.longTermBlock = "【长期记忆】用户在做安卓应用。\n";
        in.selfBlock = "【自述】我是林渊。\n";
        in.pinnedNotes = "  永远用中文回答。  ";
        in.knowledgeHits = Arrays.asList("需求笔记.md - 第 3 节", "部署手册.md");
        in.perceptionSkeleton = "";
        in.dshPaired = true;
        in.dshServerLabel = "笔记本（192.0.2.9）";
        in.dshStateLabel = "已连接";
        in.phoneAwarenessEnabled = true;
        in.phoneAwarenessLocationOn = true;
        in.webSearchEnabled = true;
        assertEquals("6ece862614c14918f6fe58efa8d5e1cc7afe8230eed42094e349041ce779f27c", digest(in));
    }

    @Test
    public void mainChatWithoutMemoryToolsKeepsItsExactPrompt() throws Exception {
        SystemPromptText.Input in = base();
        in.memoryEnabled = true;
        in.useMemoryTools = false;
        in.longTermBlock = "【长期记忆】只有一条。\n";
        in.selfBlock = "【自述】空白。\n";
        in.phoneAwarenessEnabled = true;
        in.phoneAwarenessLocationOn = false;
        assertEquals("e3c431899c658800ac20d058456027137a148d89f7454f02223844b89a60f98a", digest(in));
    }

    @Test
    public void assistantWithSkeletonKeepsItsExactPrompt() throws Exception {
        SystemPromptText.Input in = base();
        in.memoryEnabled = true;
        in.assistant = true;
        in.orderBlock = "【序】偏好。\n";
        in.episodeBlock = "【事】做过什么。\n";
        in.judgeBlock = "【判】关键判断。\n";
        in.selfBlock = "【自述】助手。\n";
        in.knowledgeHits = Arrays.asList("one.md");
        in.perceptionSkeleton = "【感知树】\n· 工作\n  · 部署\n";
        in.webSearchEnabled = true;
        assertEquals("d4cf47136f159f98f46e111fb98d87dad8d19e17c8fc115be203d9060ef23293", digest(in));
    }

    @Test
    public void assistantWithoutMemoryKeepsItsExactPrompt() throws Exception {
        SystemPromptText.Input in = base();
        in.assistant = true;
        in.perceptionSkeleton = "【感知树】\n· 空\n";
        assertEquals("305adf3a8e85c37301503e118e0097722028084e61b1c0b37de66575afbd08b0", digest(in));
    }

    @Test
    public void nullFieldsAreTreatedAsEmptyExactly() throws Exception {
        SystemPromptText.Input in = new SystemPromptText.Input();
        in.timeLine = null;
        in.phoneBlock = null;
        in.basePrompt = null;
        in.knowledgeHits = null;
        in.perceptionSkeleton = null;
        assertEquals("36c99bc18ff8939d762303f5117a10ca42e6494a6e73eee2c105bb9e5a444c48", digest(in));
    }

    @Test
    public void defaultPersonaPromptIsExact() {
        assertEquals("你是lin渊。回答自然、口语化、适合朗读，通常1-3句话，不要出现markdown。",
                SystemPromptText.defaultPersonaPrompt());
    }

    @Test
    public void selfPersonaPromptKeepsNameAndProfile() {
        assertEquals("小渊的人格档案（自动蒸馏，随时间不断完善）：\n喜欢短句",
                SystemPromptText.selfPersonaPrompt("小渊", "喜欢短句"));
    }

    @Test
    public void selfPersonaRoleDescIsExact() {
        assertEquals("用户本人的思维分身（由对话自动蒸馏，默认不参与讨论）",
                SystemPromptText.selfPersonaRoleDesc());
    }
}
