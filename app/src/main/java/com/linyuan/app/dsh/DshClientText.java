package com.linyuan.app.dsh;

/**
 * 电脑端长连接的状态明细与错误文案（r537 收口）。
 *
 * <p>这些字符串会直接进状态弹窗、任务卡与 Logcat：连接态明细、HTTPS 限制、令牌与配对失效、
 * RPC 超时与任务终态默认文本。改字必须同步改测试。
 */
public final class DshClientText {

    private DshClientText() {
    }

    // ==== 连接态明细 ====

    public static String unpairedDetail() {
        return "还没有配对电脑";
    }

    public static String disabledDetail() {
        return "电脑连接已在手机上关闭";
    }

    public static String idleDetail() {
        return "已断开";
    }

    public static String reconnecting(int seconds) {
        return "连接断开，" + seconds + " 秒后重连";
    }

    public static String connecting(String base) {
        return "正在连接 " + base;
    }

    public static String revokedDetail() {
        return "电脑端已移除这台手机的配对，请重新扫码";
    }

    // ==== 配对 / 连接错误 ====

    public static String httpsOnly(String base) {
        return "只允许 HTTPS 连接：" + base;
    }

    public static String tokenReadFailed() {
        return "配对令牌读取失败，请重新配对";
    }

    public static String connectFailed() {
        return "连接失败";
    }

    public static String pairExpired(int code) {
        return "配对已失效（HTTP " + code + "），请重新扫码";
    }

    public static String connectFailedLog(String msg, int code) {
        return "连接失败: " + msg + " code=" + code;
    }

    // ==== RPC / 帧 ====

    public static String rpcTimeout() {
        return "电脑端没有响应（超时）";
    }

    public static String sendFailed(String reason) {
        return "发送失败：" + reason;
    }

    public static String frameFailed(String type, String reason) {
        return "处理帧失败 " + type + ": " + reason;
    }

    public static String remoteError() {
        return "电脑端返回错误";
    }

    // ==== 任务终态 ====

    public static String taskFailed() {
        return "任务失败";
    }

    public static String taskCancelled() {
        return "任务已取消";
    }

    public static String taskDone() {
        return "任务已完成";
    }
}