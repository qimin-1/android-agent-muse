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
 * 锁住第 457–460 轮把 TaskPanel 的频率/星期/时间摘要、字段标签与时间选择器文案搬到 TaskScheduleText：
 * 面板只负责布局与交互，文案统一在 core 里维护。
 */
public class TaskScheduleTextStructureTest {

    private static final String PANEL = "src/main/java/com/linyuan/app/ui/TaskPanel.java";

    /** r629 起自动回复的规则编辑器外提，时间/星期文案的消费方随之分居两处。 */
    private static final String EDITOR = "src/main/java/com/linyuan/app/ui/AutoReplyEditor.java";
    private static final String EDITOR_VIEWS = "src/main/java/com/linyuan/app/ui/TaskEditorViews.java";

    private static final String HELPER = "src/main/java/com/linyuan/app/core/TaskScheduleText.java";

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
    public void panelDelegatesEveryScheduleText() {
        String src = read(PANEL) + "\n" + read(EDITOR) + "\n" + read(EDITOR_VIEWS);
        assertEquals(21, count(src, "TaskScheduleText."));
        String[] gone = {
            "只执行一次：",
            "\"频率：\"",
            "\"星期：\"",
            "\"小时（0-23）\"",
            "\"分钟（0-59）\"",
            "多少分钟后执行",
            "\"执行频率\"",
            "\"从几点开始\"",
            "\"选择开始时间\"",
            "\"到几点结束\"",
            "\"选择结束时间\"",
            "\"哪几天\"",
            "%02d 点",
            "%02d 分",
            "\"（小时）\"",
            "\"（分钟）\"",
        };
        for (String text : gone) {
            assertFalse("TaskPanel/AutoReplyEditor must delegate: " + text, src.contains(text));
        }
    }

    @Test
    public void helperStaysPureAndCoversLabels() {
        String src = read(HELPER);
        assertFalse(src.contains("android."));
        assertFalse(src.contains("MainActivity"));
        String[] stringMethods = {
            "frequencyButton", "frequencyPickerTitle", "weekdayButton", "scheduleText",
            "hourLabel", "hourExample", "minuteLabel", "minuteExample",
            "delayLabel", "delayExample", "hourPickerTitle", "minutePickerTitle",
            "startLabel", "startHint", "endLabel", "endHint", "daysLabel",
        };
        for (String name : stringMethods) {
            assertTrue("missing method: " + name,
                    src.contains("public static String " + name + "("));
        }
        assertTrue(src.contains("public static String[] frequencyNames("));
        assertTrue(src.contains("public static String[] weekdayNames("));
        assertTrue(src.contains("public static String[] hourItems("));
        assertTrue(src.contains("public static String[] minuteItems("));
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