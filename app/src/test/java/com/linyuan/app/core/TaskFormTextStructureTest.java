package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import org.junit.Test;

/**
 * 锁住第 462 轮把 TaskPanel 的任务/时段表单标签、校验提示与保存反馈搬到 TaskFormText：
 * 面板只负责取值、落库与刷新。
 */
public class TaskFormTextStructureTest {

    private static final String PANEL = "src/main/java/com/linyuan/app/ui/TaskPanel.java";

    /** r629 起自动回复的规则编辑器外提，表单文案的消费方随之分居两处。 */
    private static final String EDITOR = "src/main/java/com/linyuan/app/ui/AutoReplyEditor.java";
    private static final String EDITOR_VIEWS = "src/main/java/com/linyuan/app/ui/TaskEditorViews.java";
    private static final String CARDS = "src/main/java/com/linyuan/app/ui/TaskCardViews.java";

    private static final String HELPER = "src/main/java/com/linyuan/app/core/TaskFormText.java";

    private static File find(String rel) {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, rel);
            if (f.isFile()) {
                return f;
            }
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
    public void panelDelegatesEveryFormText() {
        String src = read(PANEL) + "\n" + read(EDITOR) + "\n" + read(EDITOR_VIEWS) + "\n" + read(CARDS);
        assertEquals(31, count(src, "TaskFormText."));
        String[] gone = {
            "\"至少选一天\"",
            "\"微信自动回复\"",
            "\"已创建时段：\"",
            "\"已保存\"",
            "\"还没有设定时段。\"",
            "\"还没有任务。\"",
            "\"请填「到点要做什么」\"",
            "\"已创建：\"",
            "\"跟随全局设置\"",
            "\"模型：\"",
            "\"思考深度：\"",
            "\"任务名称\"",
            "\"如：AI新闻早报\"",
            "\"到点要做什么\"",
            "写给 AI 的指令",
            "\"名称（随便起，方便你自己认）\"",
            "\"如：晚上回消息\"",
            "\"📱 微信自动回复\"",
            "\"⏰ 定时任务\"",
            "\"只在该结果值得提醒时才通知\"",
            "\"执行后发通知\"",
        };
        for (String text : gone) {
            assertFalse("TaskPanel/AutoReplyEditor must delegate: " + text, src.contains(text));
        }
    }

    @Test
    public void helperOwnsEveryFormText() {
        String src = read(HELPER);
        assertFalse(src.contains("android."));
        assertFalse(src.contains("MainActivity"));
        String[] methods = {
            "atLeastOneDay", "defaultRuleName", "ruleCreated", "saved", "ruleEmpty",
            "taskEmpty", "promptRequired", "created", "followGlobal", "modelButton",
            "thinkButton", "taskTitleLabel", "taskTitleHint", "taskPromptLabel",
            "taskPromptHint", "ruleNameLabel", "ruleNameHint",
            "typeAutoReply", "typeScheduledTask", "importantOnlySwitch", "notifySwitch",
        };
        for (String name : methods) {
            assertTrue("missing method: " + name,
                    src.contains("public static String " + name + "("));
        }
        assertTrue(src.contains("已创建时段："));
        assertTrue(src.contains("请填「到点要做什么」"));
        assertTrue(src.contains("跟随全局设置"));
    }

    private static int count(String s, String needle) {
        int n = 0;
        int at = 0;
        while ((at = s.indexOf(needle, at)) >= 0) {
            n++;
            at += needle.length();
        }
        return n;
    }
}