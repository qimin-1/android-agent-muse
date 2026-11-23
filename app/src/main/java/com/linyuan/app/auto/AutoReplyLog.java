package com.linyuan.app.auto;

/**
 * Log lines for the auto-reply service.
 *
 * <p>Same rationale as {@link AutoReplyText}: the diagnostics carry the actual state
 * (rule model, injection failures, search fallbacks, pruned screenshots) and are
 * easier to keep accurate next to their unit test (r524).
 */
public final class AutoReplyLog {

    private AutoReplyLog() { }

    public static String exception(Throwable t) {
        return "自动回复异常: " + t;
    }

    public static String ruleModel(String model, int thinkLevel) {
        return "本轮使用时段规则自己的模型：" + model + "（思考档位 " + thinkLevel + "）";
    }

    public static String ruleModelFailed(Throwable t) {
        return "应用规则模型失败（继续用全局设置）: " + t;
    }

    public static String result(String reply) {
        return "本轮结果: " + reply;
    }

    public static String writeFailed(Throwable t) {
        return "写库失败: " + t;
    }

    public static String injectMemoryFailed(Throwable t) {
        return "注入长期记忆失败: " + t;
    }

    public static String injectEntityFailed(Throwable t) {
        return "注入实体记忆失败: " + t;
    }

    public static String injectKnowledgeFailed(Throwable t) {
        return "注入知识库失败: " + t;
    }

    public static String injectStoreFailed(String store, Throwable t) {
        return "注入 " + store + " 失败: " + t;
    }

    public static String buildToolsFailed(Throwable t) {
        return "构建工具失败: " + t;
    }

    public static String toolCall(String name, String args, String preview) {
        return "工具 " + name + "(" + args + ") → " + preview;
    }

    public static String searchMemoryFailed(Throwable t) {
        return "search_memory 失败: " + t;
    }

    public static String keywordMemoryFailed(Throwable t) {
        return "关键词搜记忆失败: " + t;
    }

    public static String keywordKnowledgeFailed(Throwable t) {
        return "关键词搜知识库失败: " + t;
    }

    public static String vectorUnavailable(Throwable t) {
        return "向量检索不可用（将只用关键词）: " + t;
    }

    public static String vectorMemoryFailed(Throwable t) {
        return "向量搜记忆失败: " + t;
    }

    public static String vectorKnowledgeFailed(Throwable t) {
        return "向量搜知识库失败: " + t;
    }

    public static String pruned(int deleted, int maxKeep) {
        return "清理临时截图 " + deleted + " 张（保留最新 " + maxKeep + "）";
    }

    public static String recordBlockedFailed(Throwable error) {
        return "记录拦截失败: " + error;
    }

    public static String notifyBlockedFailed(Throwable error) {
        return "发提醒通知失败: " + error;
    }
}