package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** 维护与睡眠整理文案的行为测试。 */
public class MaintenanceLogTextTest {

    @Test
    public void memoryRestoredFormatsCount() {
        assertEquals("已恢复被误归档的记忆 3 条", MaintenanceLogText.memoryRestored(3));
    }

    @Test
    public void memoryRestoreFailedKeepsMessage() {
        assertEquals("修复误归档失败: boom", MaintenanceLogText.memoryRestoreFailed("boom"));
    }

    @Test
    public void memoryRestoreFailedKeepsNullAsText() {
        assertEquals("修复误归档失败: null", MaintenanceLogText.memoryRestoreFailed(null));
    }

    @Test
    public void searchLimitRaisedIsExact() {
        assertEquals("搜索每分钟上限由旧默认 6 抬到 30", MaintenanceLogText.searchLimitRaised());
    }

    @Test
    public void searchLimitRaiseFailedKeepsMessage() {
        assertEquals("抬升搜索每分钟上限失败: boom",
                MaintenanceLogText.searchLimitRaiseFailed("boom"));
    }

    @Test
    public void groupWebEnabledFormatsCount() {
        assertEquals("已为 2 个群聊角色打开联网", MaintenanceLogText.groupWebEnabled(2));
    }

    @Test
    public void groupWebEnableFailedKeepsMessage() {
        assertEquals("打开群聊联网失败: boom", MaintenanceLogText.groupWebEnableFailed("boom"));
    }

    @Test
    public void orphanRowsCleanedFormatsCount() {
        assertEquals("清理已删群聊的孤儿数据：7 行", MaintenanceLogText.orphanRowsCleaned(7));
    }

    @Test
    public void orphanCleanFailedKeepsMessage() {
        assertEquals("清理孤儿数据失败: boom", MaintenanceLogText.orphanCleanFailed("boom"));
    }

    @Test
    public void orphanCleanFailedKeepsNullAsText() {
        assertEquals("清理孤儿数据失败: null", MaintenanceLogText.orphanCleanFailed(null));
    }

    @Test
    public void sleepArchiveDoneFormatsCount() {
        assertEquals("睡眠整理：归档 5 条", MaintenanceLogText.sleepArchiveDone(5));
    }

    @Test
    public void sleepArchiveFailedKeepsMessage() {
        assertEquals("睡眠整理失败: boom", MaintenanceLogText.sleepArchiveFailed("boom"));
    }
}