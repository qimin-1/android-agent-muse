package com.linyuan.app.core;

/** 设置页初始化、打码与分区隐藏的诊断文案。 */
public final class SettingsLogText {

    private SettingsLogText() { }

    public static String pasteButtonInitFailed(Throwable error) {
        return "设置页输入框粘贴按钮初始化失败: " + error;
    }

    public static String secretMaskInitFailed(String message) {
        return "密钥打码初始化失败: " + message;
    }

    public static String amapSha1Failed(String message) {
        return "高德 SHA1 显示失败: " + message;
    }

    public static String basicSettingsHidden() {
        return "基础功能设置已整段隐藏";
    }

    public static String basicSettingsHideFailed(String message) {
        return "隐藏基础功能设置失败: " + message;
    }

    public static String sectionTitleMissing(String title) {
        return "找不到段标题：" + title;
    }

    public static String sectionHidden(String title, int start, int endInclusive) {
        return "隐藏段 [" + title + "] 子节点 " + start + "~" + endInclusive;
    }
}