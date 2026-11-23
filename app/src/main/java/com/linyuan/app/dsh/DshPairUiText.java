package com.linyuan.app.dsh;

/**
 * 扫码配对页的标题、状态、相机错误与证书提示（r547 收口）。
 *
 * <p>这一页既要引导用户把二维码放进框内，又要在相机/权限/证书/配对四类失败时给出可照做的
 * 下一步；同一句话会在多个回调里出现，统一从这里取。
 */
public final class DshPairUiText {

    private DshPairUiText() {
    }

    // ==== 顶栏与底部提示 ====

    public static String titleScan() {
        return "扫码连接电脑";
    }

    public static String manualInput() {
        return "手动输入";
    }

    public static String statusAlignQr() {
        return "对准电脑上的配对二维码";
    }

    public static String hintScan() {
        return "电脑上打开 dsh 设置 →「手机配对」→「显示配对二维码」\n扫码后在电脑上点「允许」；二维码 5 分钟内有效";
    }

    // ==== 相机错误 ====

    public static String cameraUnavailable() {
        return "相机不可用";
    }

    public static String noBackCamera() {
        return "没找到后置摄像头";
    }

    public static String cameraOpenFailed(int error) {
        return "相机打开失败（" + error + "），可用手动输入";
    }

    public static String noCameraPermission() {
        return "没有相机权限，可用手动输入";
    }

    public static String cameraInitFailed(String message) {
        return "相机初始化失败：" + message;
    }

    public static String previewStartFailed(String message) {
        return "预览启动失败：" + message;
    }

    public static String cameraConfigFailed() {
        return "相机配置失败，可用手动输入";
    }

    public static String testImageUnreadable() {
        return "测试图片读不出来";
    }

    public static String testImageDecodeFailed(String message) {
        return "测试图片解码失败：" + message;
    }

    // ==== 扫到证书下载码 ====

    public static String certDownloadStatus() {
        return "这是证书下载码，要用浏览器打开";
    }

    public static String certDownloadTitle() {
        return "这个码要用浏览器打开";
    }

    public static String certDownloadMessage() {
        return "这是「CA 证书」的下载地址，不是配对码。\n\n"
                + "点下面的按钮用浏览器打开它，下载并安装证书；"
                + "装完把本 App 完全退掉（后台划掉）再打开，然后扫「局域网直连」那个码。";
    }

    public static String openInBrowser() {
        return "用浏览器打开";
    }

    public static String noBrowserApp() {
        return "这台手机没有能打开网址的应用";
    }

    public static String continueScan() {
        return "继续扫";
    }

    public static String notPairingQr() {
        return "这不是 lin渊 的配对二维码，或地址不是 HTTPS";
    }

    // ==== 等待与失败 ====

    public static String waitingAllow() {
        return "等待电脑上点「允许」…";
    }

    public static String pairFailedStatus() {
        return "配对失败";
    }

    public static String pairFailedTitle() {
        return "配对没有完成";
    }

    public static String unknownError() {
        return "未知错误";
    }

    public static String retry() {
        return "重试";
    }

    public static String connected(String serverName) {
        return "已连接" + (serverName.isEmpty() ? "电脑" : "：" + serverName);
    }

    public static String noCameraPermissionManual() {
        return "没有相机权限，可用右上角「手动输入」";
    }

    // ==== 手动输入 ====

    public static String manualHint() {
        return "粘贴 dsh1://… 链接，或直接填配对码";
    }

    public static String manualTitle() {
        return "手动输入配对信息";
    }

    public static String connectAction() {
        return "连接";
    }

    public static String badManualFormat() {
        return "格式不对：需要 dsh1:// 链接或至少 16 位的配对码";
    }

    public static String scanTip() {
        return "把电脑屏幕上的二维码放进框内";
    }
}