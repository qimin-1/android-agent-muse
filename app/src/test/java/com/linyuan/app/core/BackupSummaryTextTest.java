package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** r582：锁定八张表的显示名、两段首尾句与尾部计数。 */
public class BackupSummaryTextTest {

    @Test
    public void labelsInTableOrder() {
        String[] l = BackupSummaryText.labels();
        assertEquals(8, l.length);
        assertEquals("记忆", l[0]);
        assertEquals("档案归档", l[5]);
        assertEquals("网页", l[7]);
    }

    @Test
    public void exportTexts() {
        assertEquals("已备份", BackupSummaryText.exportedPlain());
        assertEquals("已备份：", BackupSummaryText.exportedHead());
        assertEquals(" —— 文件存在你刚选的位置，可直接拷去电脑/硬盘", BackupSummaryText.exportedHint());
    }

    @Test
    public void restoreTexts() {
        assertEquals("已恢复", BackupSummaryText.restoredPlain());
        assertEquals("已恢复：", BackupSummaryText.restoredHead());
        assertEquals("（跳过已存在 9，失败 10）", BackupSummaryText.skippedAndFailed(9, 10));
    }
}