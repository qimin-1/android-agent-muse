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
 * 锁住第 458 轮把 MemoryPanel 的卡片元信息、侧别标签、筛选菜单与十维说明搬到 MemoryPanelText：
 * 面板只负责布局与筛选状态，文案统一在 core 里维护。
 */
public class MemoryPanelTextStructureTest {

    private static final String PANEL = "src/main/java/com/linyuan/app/ui/MemoryPanel.java";

    private static final String ARCHIVED = "src/main/java/com/linyuan/app/ui/MemoryArchivedDialog.java";

    private static final String HELPER = "src/main/java/com/linyuan/app/core/MemoryPanelText.java";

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
    public void panelDelegatesEveryMemoryText() {
        String src = read(PANEL) + "\n" + read(ARCHIVED);
        assertEquals(46, count(src, "MemoryPanelText."));
        String[] gone = {
            "已归档的记忆（",
            "🤖 助手·",
            "🪞 它的 · ",
            "👤 用户 · ",
            "已置顶",
            "⭐ ",
            "记忆（筛选）",
            "助手记忆（筛选）",
            "该叫他什么",
            "不筛选，把所有记忆",
        };
        for (String text : gone) {
            assertFalse("MemoryPanel must delegate: " + text, src.contains(text));
        }
    }

    @Test
    public void helperStaysPureAndCoversEveryLabel() {
        String src = read(HELPER);
        assertFalse(src.contains("android."));
        assertFalse(src.contains("MainActivity"));
        String[] stringMethods = {
            "archivedTitle", "archivedMeta", "categoryOrOther", "assistantStoreTag",
            "selfStoreTag", "userStoreTag", "cardMeta", "memoryFilterTitle",
            "assistantFilterTitle", "userDimHint",
        };
        for (String name : stringMethods) {
            assertTrue("missing method: " + name,
                    src.contains("public static String " + name + "("));
        }
        assertTrue(src.contains("public static String[] userFilterItems(String[] dims)"));
        assertTrue(src.contains("public static String[] userFilterSubs(String[] dims)"));
        assertTrue(src.contains("public static String[] assistantFilterItems()"));
        assertTrue(src.contains("public static String[] assistantFilterSubs()"));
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