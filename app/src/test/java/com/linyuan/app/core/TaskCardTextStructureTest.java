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
 * 锁住第 465 轮把 TaskPanel 的定时任务卡片标题/正文/状态/模型/删除确认搬到 TaskCardText：
 * 面板只负责排版与点击接线。
 */
public class TaskCardTextStructureTest {

    private static final String PANEL = "src/main/java/com/linyuan/app/ui/TaskCardViews.java";

    private static final String HELPER = "src/main/java/com/linyuan/app/core/TaskCardText.java";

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
    public void panelDelegatesEveryTaskCardText() {
        String src = read(PANEL);
        assertEquals(7, count(src, "TaskCardText."));
        String[] gone = {
            "\"⏰ \"",
            "\"定时任务\"",
            "\"要做的事：\"",
            "\"已执行 \"",
            "连续失败 ",
            "仅在有内容时提醒",
            "\"🤖 \"",
            "\"全局模型\"",
            "\"关\", \"低\", \"中\", \"高\", \"最高\"",
            "\"删除这个定时任务？\"",
            "删除后不会再执行",
            "\"　·　下次：\"",
        };
        for (String text : gone) {
            assertFalse("TaskPanel must delegate: " + text, src.contains(text));
        }
    }

    @Test
    public void helperOwnsEveryTaskCardText() {
        String src = read(HELPER);
        assertFalse(src.contains("android."));
        assertFalse(src.contains("MainActivity"));
        String[] methods = {
            "titleFallback", "title", "promptLine", "statusLine", "modelLine",
            "thinkLevelName", "deleteTitle", "deleteBody", "nextSuffix",
        };
        for (String name : methods) {
            assertTrue("missing method: " + name,
                    src.contains("public static String " + name + "("));
        }
        assertTrue(src.contains("已执行 "));
        assertTrue(src.contains("仅在有内容时提醒"));
        assertTrue(src.contains("删除后不会再执行"));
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