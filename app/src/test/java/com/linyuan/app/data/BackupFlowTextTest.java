package com.linyuan.app.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** r593：锁定备份/恢复/分享三条路的进度与失败文案。 */
public class BackupFlowTextTest {

    @Test
    public void progressTexts() {
        assertEquals("正在备份…", BackupFlowText.exporting());
        assertEquals("正在恢复…", BackupFlowText.restoring());
        assertEquals("正在生成备份…", BackupFlowText.generating());
    }

    @Test
    public void failurePrefixesEndWithColon() {
        assertEquals("备份失败：", BackupFlowText.backupFailed());
        assertEquals("恢复失败：", BackupFlowText.restoreFailed());
        assertEquals("生成备份失败：", BackupFlowText.generateFailed());
        assertEquals("分享失败：", BackupFlowText.shareFailed());
        assertEquals("无法打开保存对话框：", BackupFlowText.saveDialogFailed());
    }

    @Test
    public void openOutputFailedIsPlainMessage() {
        assertEquals("打开所选文件失败", BackupFlowText.openOutputFailed());
        assertTrue(BackupFlowText.backupFailed().endsWith("："));
    }

    @Test
    public void shareChooserMentionsWechat() {
        assertEquals("发送备份到微信/QQ（微信里发出后长按可收藏）", BackupFlowText.shareChooserTitle());
    }
}