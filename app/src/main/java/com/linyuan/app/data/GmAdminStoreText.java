package com.linyuan.app.data;

/**
 * 管理员配置类 SQLite 操作的失败日志（r586 收口）。
 *
 * <p>统一格式「操作名 失败: 原因」；回滚那条额外说明「顺序保持原样」，
 * 异常提问那条带长度/上限与截断后的样本。
 */
public final class GmAdminStoreText {

    private GmAdminStoreText() {
    }

    public static String getConfigFailed(String message) {
        return "getGmAdminConfig 失败: " + message;
    }

    public static String setConfigFailed(String message) {
        return "setGmAdminConfig 失败: " + message;
    }

    public static String insertAnomalyFailed(String message) {
        return "insertGmAnomaly 失败: " + message;
    }

    public static String listAnomaliesFailed(String message) {
        return "listGmAnomalies 失败: " + message;
    }

    public static String listMessagesFailed(String message) {
        return "listGmAdminMessages 失败: " + message;
    }

    public static String listPendingProposalsFailed(String message) {
        return "listPendingGmAdminProposals 失败: " + message;
    }

    public static String setMemberSortFailed(String message) {
        return "setGmMemberSortOrder 失败（已回滚，顺序保持原样）: " + message;
    }

    public static String listFeedbackFailed(String message) {
        return "listGmFeedback 失败: " + message;
    }

    public static String markFeedbackReadFailed(String message) {
        return "markGmFeedbackRead 失败: " + message;
    }

    public static String droppedQuestion(int length, int limit, String shown) {
        return "丢弃异常提问（长度 " + length + "，上限 " + limit + "）：" + shown;
    }

    public static String queryPendingQuestionsFailed(String message) {
        return "queryPendingQuestions 失败: " + message;
    }

    public static String sumRoomTokensFailed(String message) {
        return "sumGmRoomTokens 失败: " + message;
    }
}