package com.linyuan.app.ai;

/** 截图送入模型链路的诊断日志文案。 */
public final class ImageLogText {

    private ImageLogText() { }

    public static String found(String path) {
        return "发现截图，准备送进模型: " + path;
    }

    public static String readFailed(String path) {
        return "图片读取/编码失败，AI 看不到画面: " + path;
    }

    public static String toolResultNotJson(String message) {
        return "工具结果不是合法 JSON，无法取图: " + message;
    }

    public static String attachedToMain(int b64Len) {
        return "截图已原生送进主模型 b64len=" + b64Len;
    }

    public static String mainAttachFailed(Throwable t) {
        return "主模型附图失败: " + t;
    }

    public static String auxDescribed(int descLen) {
        return "截图走辅助视觉模型 descLen=" + descLen;
    }

    public static String auxFailed(Throwable t) {
        return "辅助视觉模型识图失败: " + t;
    }
}