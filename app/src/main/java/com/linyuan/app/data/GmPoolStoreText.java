package com.linyuan.app.data;

/**
 * 群资料库（GmPoolStore）的读写日志与额度拒绝提示（r601 收口）。
 */
public final class GmPoolStoreText {

    private GmPoolStoreText() {
    }

    public static String agentMemoryGetFailed(String message) {
        return "getGmAgentMemory 失败: " + message;
    }

    public static String overQuota(int tok, int cap) {
        return "压缩结论超资料额度被拒：" + tok + " > " + cap;
    }

    public static String agentMemorySetFailed(String message) {
        return "setGmAgentMemory 失败: " + message;
    }

    public static String insertFailed(String message) {
        return "insertGmPoolItem 失败: " + message;
    }

    public static String searchFailed(String message) {
        return "searchGmPool 失败: " + message;
    }

    public static String fetchContentFailed(String message) {
        return "fetchGmPoolContent 失败: " + message;
    }
}