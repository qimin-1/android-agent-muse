package com.linyuan.app.ai;

/**
 * 生图客户端的状态与错误文案（r589 收口）：密钥池两条、提示词为空、
 * 请求/HTTP/无图/无 url/下载/落盘七条失败，以及两条日志与空响应。
 */
public final class ImageGenText {

    private ImageGenText() {
    }

    public static String poolLoaded(int count) {
        return "生图密钥池已加载 " + count + " 个密钥";
    }

    public static String promptEmpty() {
        return "提示词为空";
    }

    public static String poolEmpty() {
        return "生图密钥池为空（内置池没加载？）";
    }

    public static String requestFailed(String message) {
        return "请求异常：" + message;
    }

    public static String httpError(int code, String detail) {
        return "HTTP " + code + "：" + detail;
    }

    public static String noImage(String detail) {
        return "返回里没有图片：" + detail;
    }

    public static String base64SaveFailed() {
        return "base64 图片落盘失败";
    }

    public static String noUrl(String detail) {
        return "返回里没有 url：" + detail;
    }

    public static String downloadFailed(String message) {
        return "下载失败: " + message;
    }

    public static String localSaveFailed() {
        return "图片下到本地失败（URL 到手了但下载不成功）";
    }

    public static String emptyResponse() {
        return "(空响应)";
    }

    public static String base64SaveLog(String message) {
        return "base64 落盘失败: " + message;
    }
}