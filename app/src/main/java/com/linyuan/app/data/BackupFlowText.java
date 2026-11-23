package com.linyuan.app.data;

/**
 * 备份/恢复/分享三条路的进度、失败与分享文案（r593 收口）。
 *
 * <p>失败提示以「：」结尾，调用方直接拼异常信息。
 */
public final class BackupFlowText {

    private BackupFlowText() {
    }

    public static String exporting() {
        return "正在备份…";
    }

    public static String openOutputFailed() {
        return "打开所选文件失败";
    }

    public static String backupFailed() {
        return "备份失败：";
    }

    public static String restoring() {
        return "正在恢复…";
    }

    public static String restoreFailed() {
        return "恢复失败：";
    }

    public static String saveDialogFailed() {
        return "无法打开保存对话框：";
    }

    public static String generating() {
        return "正在生成备份…";
    }

    public static String generateFailed() {
        return "生成备份失败：";
    }

    public static String shareChooserTitle() {
        return "发送备份到微信/QQ（微信里发出后长按可收藏）";
    }

    public static String shareFailed() {
        return "分享失败：";
    }
}