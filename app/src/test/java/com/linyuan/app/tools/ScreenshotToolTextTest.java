package com.linyuan.app.tools;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** r557：锁定 take_screenshot 的失败提示、两种保存说明与 VC_SHOT 日志。 */
public class ScreenshotToolTextTest {

    @Test
    public void accessibilityAndGalleryFailures() {
        assertEquals("现在截不了屏：需要在「设置 → 手机感知 → 无障碍设置」里打开本应用的无障碍服务"
                + "（截图靠它，免 root、只授权一次）。", ScreenshotToolText.noAccessibility());
        assertEquals("没法在相册里创建截图文件（可能缺存储权限）。"
                + "可以退一步：告诉用户这次先存应用私有目录。", ScreenshotToolText.galleryCreateBlocked());
        assertEquals("建不了截图临时目录", ScreenshotToolText.tempDirFailed());
        assertEquals("系统没有返回截图（可能当前界面禁止截屏，例如支付/密码页面）",
                ScreenshotToolText.screenshotEmpty());
    }

    @Test
    public void notesExplainWhereItLives() {
        assertTrue(ScreenshotToolText.keptNote().contains("系统相册"));
        assertTrue(ScreenshotToolText.keptNote().contains("不会自动清理"));
        assertTrue(ScreenshotToolText.tempNote(20).contains("应用临时目录"));
        assertTrue(ScreenshotToolText.tempNote(20).contains("最多留 20 张"));
        assertTrue(ScreenshotToolText.tempNote(5).contains("最多留 5 张"));
        assertTrue(ScreenshotToolText.tempNote(20).contains("重截一次保留版"));
    }

    @Test
    public void galleryPathAndLogs() {
        assertEquals("lin渊", ScreenshotToolText.gallerySubdir());
        assertEquals("创建相册截图文件失败: boom", ScreenshotToolText.galleryCreateFailed("boom"));
        assertEquals("已保存到系统相册: content://media/1", ScreenshotToolText.savedToGallery("content://media/1"));
        assertEquals("截图失败，已撤掉相册里的占位记录", ScreenshotToolText.galleryPlaceholderRemoved());
        assertEquals("收尾相册记录失败: disk", ScreenshotToolText.galleryFinishFailed("disk"));
    }

    @Test
    public void pruneLogs() {
        assertEquals("临时截图清理：删除 3 张，保留最新 20 张", ScreenshotToolText.tempPruned(3, 20));
        assertEquals("临时截图清理：删除 0 张，保留最新 5 张", ScreenshotToolText.tempPruned(0, 5));
        assertEquals("清理临时截图失败: io", ScreenshotToolText.tempPruneFailed("io"));
    }

    @Test
    public void keptNoteMentionsVision() {
        assertTrue(ScreenshotToolText.keptNote().contains("基于你看到的内容回答"));
        assertTrue(ScreenshotToolText.keptNote().contains("不要靠猜"));
    }
}