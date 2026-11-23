package com.linyuan.app.data;

/**
 * 文档写入知识库的日志与用户回执（r573 收口）：分片向量失败、写入/补录/回填三条链路、
 * 截断标记与批量附件包裹前缀。
 *
 * <p>日志走 Android Log（带冒号 + 原始异常消息），toast 走 Host；改文案只改一处。
 */
public final class DocKnowledgeWriterText {

    private DocKnowledgeWriterText() {
    }

    public static String embedFailLog(String message) {
        return "知识库分片算向量失败（该片将无向量，仅关键词可搜）: " + message;
    }

    public static String savedLog(String title, int chunks) {
        return "文档已写入知识库: " + title + " (" + chunks + " 块)";
    }

    public static String savedToast(String title, int chunks) {
        return "已记入知识库：" + title + "（" + chunks + " 块），以后提问会自动检索";
    }

    public static String writeFailLog(String message) {
        return "写入知识库失败: " + message;
    }

    public static String truncatedMark() {
        return "（文档过长已截断）";
    }

    public static String repairDoneLog(int docs) {
        return "历史文档补录完成，共 " + docs + " 份";
    }

    public static String repairToast(int docs) {
        return "已把以前发过的 " + docs + " 份文档补进知识库（以后提问会自动检索）";
    }

    public static String repairFailLog(String message) {
        return "补录失败: " + message;
    }

    public static String backfillDoneLog(int rows) {
        return "回填文档发送时间完成，改了 " + rows + " 行";
    }

    public static String backfillFailLog(String message) {
        return "回填文档发送时间失败: " + message;
    }

    public static String wrapperOpen() {
        return "【文档：";
    }

    public static String silentFailLog(String message) {
        return "silent 写入失败: " + message;
    }
}