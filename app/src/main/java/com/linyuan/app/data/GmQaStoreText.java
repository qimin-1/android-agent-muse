package com.linyuan.app.data;

/**
 * 用户信息库（GmQaStore）的失败日志与需求前缀（r568 收口）。
 *
 * <p>14 个 DAO 方法统一用「方法名 失败: 」格式；补档日志没有空格需单列；
 * 「需求：/需求:」两种前缀与补档数量也在这里；改字只改一处。
 */
public final class GmQaStoreText {

    private GmQaStoreText() {
    }

    /** 统一的 DAO 失败日志：operation 通常是方法名。 */
    public static String failed(String operation, Object error) {
        return operation + " 失败: " + error;
    }

    public static String backfillFailed(Object error) {
        return "补档用户信息库失败: " + error;
    }

    public static String requirementPrefixFull() {
        return "需求：";
    }

    public static String requirementPrefixAscii() {
        return "需求:";
    }

    public static String backfillAdded(int count) {
        return "补档用户信息库：新增 " + count + " 组历史问答";
    }
}