package com.linyuan.app.dsh;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class DshPairUiTextTest {

    @Test
    public void topBarAndHint() {
        assertEquals("扫码连接电脑", DshPairUiText.titleScan());
        assertEquals("手动输入", DshPairUiText.manualInput());
        assertEquals("对准电脑上的配对二维码", DshPairUiText.statusAlignQr());
        assertEquals("电脑上打开 dsh 设置 →「手机配对」→「显示配对二维码」\n"
                        + "扫码后在电脑上点「允许」；二维码 5 分钟内有效",
                DshPairUiText.hintScan());
    }

    @Test
    public void cameraErrors() {
        assertEquals("相机不可用", DshPairUiText.cameraUnavailable());
        assertEquals("没找到后置摄像头", DshPairUiText.noBackCamera());
        assertEquals("相机打开失败（2），可用手动输入", DshPairUiText.cameraOpenFailed(2));
        assertEquals("没有相机权限，可用手动输入", DshPairUiText.noCameraPermission());
        assertEquals("相机初始化失败：boom", DshPairUiText.cameraInitFailed("boom"));
        assertEquals("预览启动失败：timeout", DshPairUiText.previewStartFailed("timeout"));
        assertEquals("相机配置失败，可用手动输入", DshPairUiText.cameraConfigFailed());
        assertEquals("测试图片读不出来", DshPairUiText.testImageUnreadable());
        assertEquals("测试图片解码失败：bad", DshPairUiText.testImageDecodeFailed("bad"));
    }

    @Test
    public void certificateDownloadDialog() {
        assertEquals("这是证书下载码，要用浏览器打开", DshPairUiText.certDownloadStatus());
        assertEquals("这个码要用浏览器打开", DshPairUiText.certDownloadTitle());
        assertEquals("这是「CA 证书」的下载地址，不是配对码。\n\n"
                        + "点下面的按钮用浏览器打开它，下载并安装证书；"
                        + "装完把本 App 完全退掉（后台划掉）再打开，然后扫「局域网直连」那个码。",
                DshPairUiText.certDownloadMessage());
        assertEquals("用浏览器打开", DshPairUiText.openInBrowser());
        assertEquals("这台手机没有能打开网址的应用", DshPairUiText.noBrowserApp());
        assertEquals("继续扫", DshPairUiText.continueScan());
        assertEquals("这不是 lin渊 的配对二维码，或地址不是 HTTPS", DshPairUiText.notPairingQr());
    }

    @Test
    public void waitingAndFailureDialog() {
        assertEquals("等待电脑上点「允许」…", DshPairUiText.waitingAllow());
        assertEquals("配对失败", DshPairUiText.pairFailedStatus());
        assertEquals("配对没有完成", DshPairUiText.pairFailedTitle());
        assertEquals("未知错误", DshPairUiText.unknownError());
        assertEquals("重试", DshPairUiText.retry());
        assertEquals("已连接电脑", DshPairUiText.connected(""));
        assertEquals("已连接：客厅台式机", DshPairUiText.connected("客厅台式机"));
        assertEquals("没有相机权限，可用右上角「手动输入」", DshPairUiText.noCameraPermissionManual());
    }

    @Test
    public void manualInputDialog() {
        assertEquals("粘贴 dsh1://… 链接，或直接填配对码", DshPairUiText.manualHint());
        assertEquals("手动输入配对信息", DshPairUiText.manualTitle());
        assertEquals("连接", DshPairUiText.connectAction());
        assertEquals("格式不对：需要 dsh1:// 链接或至少 16 位的配对码", DshPairUiText.badManualFormat());
        assertEquals("把电脑屏幕上的二维码放进框内", DshPairUiText.scanTip());
    }
}