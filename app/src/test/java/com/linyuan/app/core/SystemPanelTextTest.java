package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** 后台权限与签名信息文案的行为测试。 */
public class SystemPanelTextTest {

    @Test
    public void backgroundReadyIsExact() {
        assertEquals("后台运行已就绪（熄屏不中断）", SystemPanelText.backgroundReady());
    }

    @Test
    public void overlayHintIsExact() {
        assertEquals("请开启「显示在其他应用上层」，返回后再点一次本按钮设置熄屏",
                SystemPanelText.overlayHint());
    }

    @Test
    public void overlayManualIsExact() {
        assertEquals("请手动到 设置→应用→lin渊→悬浮窗 开启", SystemPanelText.overlayManual());
    }

    @Test
    public void sha1BlockKeepsFingerprintAndPackage() {
        assertEquals("本机签名 SHA1：\nAA:BB\n包名：com.example.muse",
                SystemPanelText.sha1Block("AA:BB", "com.example.muse"));
    }

    @Test
    public void sha1BlockKeepsNullAsText() {
        assertEquals("本机签名 SHA1：\nnull\n包名：null",
                SystemPanelText.sha1Block(null, null));
    }

    @Test
    public void sha1CopiedIsExact() {
        assertEquals("已复制 SHA1", SystemPanelText.sha1Copied());
    }

    @Test
    public void overlayConfirmTitleIsExact() {
        assertEquals("开启后台运行", SystemPanelText.overlayConfirmTitle());
    }

    @Test
    public void overlayConfirmBodyIsExact() {
        assertEquals("需要先允许「显示在其他应用上层」。", SystemPanelText.overlayConfirmBody());
    }

    @Test
    public void overlayConfirmButtonIsExact() {
        assertEquals("去开启", SystemPanelText.overlayConfirmButton());
    }
}