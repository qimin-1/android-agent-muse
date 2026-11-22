package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class BackupSummaryTest {

    @Test
    public void exportListsAllEightTablesInOrder() {
        String s = BackupSummary.exportMessage(new int[]{1, 2, 3, 4, 5, 6, 7, 8});
        assertTrue(s.startsWith("已备份：记忆 1 · 知识 2 · 对话 3 · 文档 4"));
        assertTrue(s.contains("档案 5 · 档案归档 6 · 日记 7 · 网页 8"));
        assertTrue(s.endsWith("—— 文件存在你刚选的位置，可直接拷去电脑/硬盘"));
    }

    @Test
    public void exportToleratesShortArray() {
        // 只有前四张表有数据（老版本导出）时，不能越界、也不能乱序
        String s = BackupSummary.exportMessage(new int[]{3, 0, 9, 1});
        assertTrue(s.contains("记忆 3 · 知识 0 · 对话 9 · 文档 1"));
        assertFalse(s.contains("档案"));
    }

    @Test
    public void exportNullArrayFallsBackToPlainText() {
        assertEquals("已备份", BackupSummary.exportMessage(null));
        assertEquals("已备份", BackupSummary.exportMessage(new int[0]));
    }

    @Test
    public void restoreAppendsSkipAndFailCounts() {
        String s = BackupSummary.restoreMessage(new int[]{1, 2, 3, 4, 5, 6, 7, 8, 9, 10});
        assertTrue(s.startsWith("已恢复：记忆 1"));
        assertTrue(s.endsWith("（跳过已存在 9，失败 10）"));
    }

    @Test
    public void restoreWithoutTailCountsOmitsParens() {
        String s = BackupSummary.restoreMessage(new int[]{1, 2, 3, 4, 5, 6, 7, 8});
        assertFalse(s.contains("跳过已存在"));
        assertTrue(s.startsWith("已恢复：记忆 1"));
    }

    @Test
    public void restoreNullFallsBackToPlainText() {
        assertEquals("已恢复", BackupSummary.restoreMessage(null));
        assertEquals("已恢复", BackupSummary.restoreMessage(new int[0]));
    }

    @Test
    public void labelsMatchTableOrder() {
        // 与 data/DbBackup 的 TABLES 顺序绑定；改了那边必须同步这里
        assertEquals(8, BackupSummary.LABELS.length);
        assertEquals("记忆", BackupSummary.LABELS[0]);
        assertEquals("知识", BackupSummary.LABELS[1]);
        assertEquals("对话", BackupSummary.LABELS[2]);
        assertEquals("文档", BackupSummary.LABELS[3]);
        assertEquals("档案", BackupSummary.LABELS[4]);
        assertEquals("档案归档", BackupSummary.LABELS[5]);
        assertEquals("日记", BackupSummary.LABELS[6]);
        assertEquals("网页", BackupSummary.LABELS[7]);
    }
}
