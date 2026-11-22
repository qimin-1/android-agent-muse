package com.linyuan.app.core;

/**
 * 模型请求失败时的错误归类与中文说明。
 *
 * 三处调用方（主对话、助手面板、流式重试）以前各写一份关键词表，口径不一致：
 * 主对话那份漏了 insufficient_quota，会把"额度用完"报成普通错误。这里统一成一份。
 */
public final class AiErrorText {

    private AiErrorText() {
    }

    /** 是否是限流/额度类错误（值得等一会儿重试，或换模型）。 */
    public static boolean isRateLimited(String message) {
        if (message == null) return false;
        String low = message.toLowerCase(java.util.Locale.ROOT);
        return low.contains("429") || low.contains("rate_limit") || low.contains("insufficient_quota")
                || low.contains("tpm") || low.contains("rpm");
    }

    /** 把异常转成一句给用户看的中文说明（带原始信息，方便排查）。 */
    public static String describe(Throwable e) {
        if (e == null) return "未知错误";
        String msg = e.getMessage() == null ? "" : e.getMessage().trim();
        String cls = e.getClass().getSimpleName();
        String low = msg.toLowerCase(java.util.Locale.ROOT);

        if (low.contains("401") || low.contains("invalid api key") || low.contains("unauthorized")
                || low.contains("invalid_api_key")) {
            return "鉴权失败（API Key 不对或已失效）：" + msg;
        }
        if (low.contains("404")) return "接口地址不对（404）：" + msg;
        if (isRateLimited(msg)) return "被限流（429）：" + msg;
        if (low.contains("timeout") || low.contains("timed out")) return "请求超时：" + msg;
        if (low.contains("unknownhost") || low.contains("unable to resolve host")) {
            return "域名解析不了（网络或地址写错）：" + msg;
        }
        if (low.contains("connection") || low.contains("socket") || low.contains("eof")) {
            return "连接被中断（网络不稳或服务商断流）：" + msg;
        }
        if (low.contains("json") || low.contains("expected")) {
            return "返回内容解析失败（服务商返回格式不对）：" + msg;
        }
        if (low.contains("unsupported") || low.contains("tool")) {
            return "该服务商/模型可能不支持工具调用：" + msg;
        }
        return msg.isEmpty() ? cls : cls + "：" + msg;
    }

    /** 云端接口不可用时的本地演示回复提示。 */
    public static String localDemoFallback(String failure) {
        return "AI接口失败，已用本地演示回复：" + failure;
    }
}