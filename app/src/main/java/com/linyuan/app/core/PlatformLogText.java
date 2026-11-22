package com.linyuan.app.core;

/** 点击脚本、感知树、导出、平板布局与公告等平台辅助功能的诊断文案。 */
public final class PlatformLogText {

    private PlatformLogText() { }

    public static String tapScriptMainThreadSkipped() {
        return "awaitTapDeleteConfirm 在主线程上被调用，跳过";
    }

    public static String confirmDialogFailed(Throwable error) {
        return "确认框弹不出来: " + error;
    }

    public static String tapPointsCleared(String flow, int count, String reason) {
        return "clear flow=" + flow + " 删了 " + count + " 个点 —— " + reason;
    }

    public static String perceptionTreeOpenFailed(Throwable error) {
        return "打开感知树失败: " + error;
    }

    public static String mediaStoreWriteFailed(String message) {
        return "MediaStore 写入失败，试直接写: " + message;
    }

    public static String directWriteFailed(String message) {
        return "直接写入也失败: " + message;
    }

    public static String settingsRestoreFailed(Throwable error) {
        return "设置页还原失败: " + error;
    }

    public static String settingsTwoColumnFailed(Throwable error) {
        return "设置页两列布局失败（保持原样）: " + error;
    }

    public static String topNoticeFailed(String message) {
        return "顶部公告失败: " + message;
    }
}