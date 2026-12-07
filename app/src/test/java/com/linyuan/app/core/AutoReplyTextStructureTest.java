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
 * 锁住第 461 轮把 TaskPanel 的自动回复开关/触发记录/权限提示搬到 AutoReplyText：
 * 面板只负责状态色与点击接线，文案统一在 core 里维护。
 */
public class AutoReplyTextStructureTest {

    private static final String PANEL = "src/main/java/com/linyuan/app/ui/TaskPanel.java";

    /** r629 起自动回复的开关/权限/编辑器外提到这个类，文案消费方随之搬家；V3-013 起卡片在 TaskCardViews。 */
    private static final String EDITOR = "src/main/java/com/linyuan/app/ui/AutoReplyEditor.java";

    private static final String CARDS = "src/main/java/com/linyuan/app/ui/TaskCardViews.java";

    private static final String HELPER = "src/main/java/com/linyuan/app/core/AutoReplyText.java";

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
    public void panelDelegatesEveryAutoReplyText() {
        String src = read(PANEL) + "\n" + read(EDITOR) + "\n" + read(CARDS);
        assertEquals(34, count(src, "AutoReplyText."));
        String[] gone = {
            "已开启：在时段内收到微信消息会自动回复",
            "已关闭自动回复",
            "还没有触发过。",
            "\"最近一次：\"",
            "通知使用权、无障碍服务都已开启",
            "还缺：",
            "通知使用权（门铃）",
            "无障碍服务（我的手和眼睛）",
            "缺一个都不会生效",
            "权限都齐了",
            "还不能开启自动回复",
            "lin渊无障碍控制」并打开",
            "设置→无障碍",
            "\"新建 / 管理\"",
            "\"＋ 新建时段\"",
            "\"📱 \"",
            "\"（已暂停）\"",
            "\"（总开关关着）\"",
            "\"时段：\"",
            "当前在时段内",
            "\"删除这个回复时段？\"",
            "删除后这个时段不再触发自动回复",
            "\"暂停\"",
            "\"启用\"",
            "\"该时段已启用\"",
            "\"该时段已暂停\"",
            "\"已启用\"",
            "\"已暂停\"",
            "\"周\"",
            "\"清空\"",
            "\"每天\"",
            "\"工作日\"",
            "\"思考深度\"",
            "\"星期几\"",
            "\"从　\"",
            "\"到　\"",
            "这段期间收到微信消息会自动回复",
            "\"自动回复没能生效\"",
            "期间收到了微信消息",
        };
        for (String text : gone) {
            assertFalse("TaskPanel/AutoReplyEditor must delegate: " + text, src.contains(text));
        }
    }

    @Test
    public void helperOwnsEveryAutoReplyText() {
        String src = read(HELPER);
        assertFalse(src.contains("android."));
        assertFalse(src.contains("MainActivity"));
        String[] methods = {
            "enabledToast", "disabledToast", "neverTriggered", "lastTriggered",
            "permissionsReady", "missingPermissions", "permissionsAllGood",
            "cannotEnableTitle", "accessibilityListHint", "accessibilitySettingsHint",
            "newManageLabel", "newRuleButton", "cardTitle", "pausedSuffix", "whenLine",
            "deleteTitle", "deleteBody", "toggleLabel", "toggleToast", "taskToggleToast",
            "weekdayButton", "weekdayPickerTitle", "thinkPickerTitle", "quickClear",
            "quickEveryDay", "quickWorkday", "startDisplay", "endDisplay",
            "previewLine", "blockedTitle", "blockedBody",
        };
        for (String name : methods) {
            assertTrue("missing method: " + name,
                    src.contains("public static String " + name + "("));
        }
        assertTrue(src.contains("通知使用权（门铃）"));
        assertTrue(src.contains("无障碍服务（我的手和眼睛）"));
        assertTrue(src.contains("缺一个都不会生效"));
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