package com.linyuan.app.dsh;

/**
 * 电脑端配对流程的用户提示（r542 收口）。
 *
 * <p>扫码后的每一步都可能失败：证书没装、电脑拒绝、二维码过期、轮询太频繁。
 * 这些话说给用户照做，改动必须同步真机配对验证。
 */
public final class DshPairingText {

    private DshPairingText() {
    }

    /** 自签证书没装时的完整指引（含系统安装路径与验证方法）。 */
    public static String caTrustGuide() {
        return "电脑用的是自签证书，这台手机还没信任它。\n\n"
                + "注意：光把证书文件下载下来不算装好，还要走一遍系统安装——\n"
                + "设置 → 密码与安全 → 系统安全 → 凭据存储 → 从存储设备安装证书 → 选「CA 证书」"
                + "（不是「VPN 和应用用户证书」，也不是「WLAN 证书」）→ 仍然安装 → 从「下载」里挑那个 .crt。\n\n"
                + "装完把本 App 完全退掉（后台划掉）再打开，然后重新扫配对码。\n\n"
                + "想确认装没装上：凭据存储 → 信任的证书 → 「用户」标签页，能看到 DSH Companion LAN CA 就是装好了。";
    }

    public static String connectFailed(String message, Throwable t) {
        return "连不上电脑：" + (message == null ? t.getClass().getSimpleName() : message);
    }

    public static String payloadIncomplete() {
        return "电脑返回的配对信息不完整";
    }

    public static String unknownStatus() {
        return "电脑返回了未知的配对状态";
    }

    public static String rejected() {
        return "电脑端拒绝了这次配对。";
    }

    public static String revoked() {
        return "这次配对已被电脑取消。";
    }

    public static String approvalExpired() {
        return "电脑端没有在 3 分钟内确认，配对已失效，请重新生成二维码。";
    }

    public static String invalidCredential() {
        return "配对凭据无效，请重新扫码。";
    }

    public static String approvalPollTooFast() {
        return "等待电脑确认时请求太频繁，请稍后重试。";
    }

    public static String approvalReconnect() {
        return "等待电脑确认时连接中断，仍在重试…";
    }

    public static String approvalNotConfirmed() {
        return "电脑端没有确认配对，请重试。";
    }

    public static String approvalTimeout() {
        return "电脑端没有确认配对，已超时，请重新生成二维码。";
    }

    public static String qrExpiredUsed() {
        return "二维码已过期或已被使用。请在电脑的设置页重新点「显示配对二维码」。";
    }

    public static String scanRateLimited() {
        return "尝试得太频繁了，等一分钟再扫。";
    }

    public static String pendingRequests() {
        return "电脑上还有没确认的配对请求，请先在电脑上允许或拒绝。";
    }

    public static String entryForbidden() {
        return "电脑端的配对入口拒绝了这次请求。";
    }

    public static String noEndpoint() {
        return "电脑端没有配对接口，确认 dsh 插件已启动。";
    }

    public static String serverError(int http) {
        return "电脑端出错了（HTTP " + http + "）。";
    }

    public static String failed(int http, String code) {
        return "配对失败（HTTP " + http + (code.isEmpty() ? "" : " · " + code) + "）";
    }
}