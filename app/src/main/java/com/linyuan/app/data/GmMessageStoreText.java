package com.linyuan.app.data;

/**
 * 群聊消息查询失败的日志文案（r575 收口）：按 DAO 方法名拼「X 失败: 原因」，
 * 两条读取入口用固定中文前缀。
 *
 * <p>本类只拼日志；`speaker='我'` 与 `LIKE '%轮结束%'` 这类 SQL 匹配值属于数据结构，留在 DAO。
 */
public final class GmMessageStoreText {

    private GmMessageStoreText() {
    }

    public static String failed(String operation, String message) {
        return operation + " 失败: " + message;
    }

    public static String loadMessagesFailed(String message) {
        return "读取群聊消息失败: " + message;
    }

    public static String loadWithThinkingFailed(String message) {
        return "读取含思考的消息失败: " + message;
    }
}