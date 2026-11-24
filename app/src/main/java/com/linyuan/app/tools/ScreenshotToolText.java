package com.linyuan.app.tools;

/**
 * take_screenshot 的提示、回执与日志文案（r557 收口）。
 *
 * <p>无障碍/相册/临时目录/系统未返回四种失败、保存到相册与临时目录两种模型说明、
 * 相册目录名、五条 VC_SHOT 日志都在这里。
 */
public final class ScreenshotToolText {

    private ScreenshotToolText() {
    }

    public static String noAccessibility() {
        return "现在截不了屏：需要在「设置 → 手机感知 → 无障碍设置」里打开本应用的无障碍服务"
                + "（截图靠它，免 root、只授权一次）。";
    }

    public static String galleryCreateBlocked() {
        return "没法在相册里创建截图文件（可能缺存储权限）。"
                + "可以退一步：告诉用户这次先存应用私有目录。";
    }

    public static String tempDirFailed() {
        return "建不了截图临时目录";
    }

    public static String screenshotEmpty() {
        return "系统没有返回截图（可能当前界面禁止截屏，例如支付/密码页面）";
    }

    public static String keptNote() {
        return "截图已保存到**系统相册**（就像用户自己按截屏键那样，他在图库/相册里能直接看到），"
                + "不会自动清理。画面也已直接给你看了 —— 基于你看到的内容回答，不要靠猜。";
    }

    public static String tempNote(int maxKeep) {
        return "截图只存在**应用临时目录**里（最多留 " + maxKeep + " 张、更早的自动删），"
                + "不会进相册、用户在图库里看不到。画面也已直接给你看了 —— 基于你看到的内容回答，不要靠猜。"
                + "如果用户其实是要**保存**这张图，告诉他这次没存进相册，需要的话重截一次保留版。";
    }

    public static String gallerySubdir() {
        return "lin渊";
    }

    public static String galleryCreateFailed(String message) {
        return "创建相册截图文件失败: " + message;
    }

    public static String savedToGallery(String uri) {
        return "已保存到系统相册: " + uri;
    }

    public static String galleryPlaceholderRemoved() {
        return "截图失败，已撤掉相册里的占位记录";
    }

    public static String galleryFinishFailed(String message) {
        return "收尾相册记录失败: " + message;
    }

    public static String tempPruned(int removed, int keep) {
        return "临时截图清理：删除 " + removed + " 张，保留最新 " + keep + " 张";
    }

    public static String tempPruneFailed(String message) {
        return "清理临时截图失败: " + message;
    }
}