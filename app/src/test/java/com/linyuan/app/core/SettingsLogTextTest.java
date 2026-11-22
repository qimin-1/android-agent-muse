package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** 设置页诊断文案的行为测试。 */
public class SettingsLogTextTest {

    @Test
    public void pasteButtonInitFailedKeepsError() {
        assertEquals("设置页输入框粘贴按钮初始化失败: java.lang.IllegalStateException: boom",
                SettingsLogText.pasteButtonInitFailed(new IllegalStateException("boom")));
    }

    @Test
    public void secretMaskInitFailedKeepsMessage() {
        assertEquals("密钥打码初始化失败: boom", SettingsLogText.secretMaskInitFailed("boom"));
    }

    @Test
    public void secretMaskInitFailedKeepsNullAsText() {
        assertEquals("密钥打码初始化失败: null", SettingsLogText.secretMaskInitFailed(null));
    }

    @Test
    public void amapSha1FailedKeepsMessage() {
        assertEquals("高德 SHA1 显示失败: boom", SettingsLogText.amapSha1Failed("boom"));
    }

    @Test
    public void amapSha1FailedKeepsNullAsText() {
        assertEquals("高德 SHA1 显示失败: null", SettingsLogText.amapSha1Failed(null));
    }

    @Test
    public void basicSettingsHiddenIsExact() {
        assertEquals("基础功能设置已整段隐藏", SettingsLogText.basicSettingsHidden());
    }

    @Test
    public void basicSettingsHideFailedKeepsMessage() {
        assertEquals("隐藏基础功能设置失败: boom",
                SettingsLogText.basicSettingsHideFailed("boom"));
    }

    @Test
    public void basicSettingsHideFailedKeepsNullAsText() {
        assertEquals("隐藏基础功能设置失败: null",
                SettingsLogText.basicSettingsHideFailed(null));
    }

    @Test
    public void sectionTitleMissingKeepsTitle() {
        assertEquals("找不到段标题：模型与 API", SettingsLogText.sectionTitleMissing("模型与 API"));
    }

    @Test
    public void sectionHiddenFormatsRange() {
        assertEquals("隐藏段 [模型与 API] 子节点 3~7",
                SettingsLogText.sectionHidden("模型与 API", 3, 7));
    }
}