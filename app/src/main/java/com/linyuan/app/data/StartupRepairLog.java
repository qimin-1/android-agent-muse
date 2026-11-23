package com.linyuan.app.data;

/**
 * 启动期一次性迁移/修补的日志文案（r538 收口）。
 *
 * <p>全部是 Logcat 文本：会话归属回填、记忆维度迁移、画像/自述归位、向量回填、会话边界与伪造思考区块。
 * 「失败（下次启动重试）」是约定后缀，排查启动问题时按它搜日志。
 */
public final class StartupRepairLog {

    private StartupRepairLog() {
    }

    public static String convBackfillDone(int messages, int ranges) {
        return "会话归属回填完成：" + messages + " 条 / " + ranges + " 段";
    }

    public static String convBackfillFailed(String reason) {
        return "会话归属回填失败（下次启动重试）: " + reason;
    }

    public static String memoryExtractRaised(int from) {
        return "记忆提取额度 " + from + " → 110000（老的过小默认值）";
    }

    public static String memoryDimsMigrated(int moved, int self) {
        return "记忆维度迁移：用户侧 " + moved + " 条归入长期记忆，自述 " + self + " 条归入十维";
    }

    public static String memoryDimsFailed(String reason) {
        return "记忆维度迁移失败（下次启动重试）: " + reason;
    }

    public static String profileBackfillDone(int moved) {
        return "画像归位完成：" + moved + " 条从长期记忆挪到用户画像";
    }

    public static String profileBackfillFailed(String reason) {
        return "画像归位失败（下次启动重试）: " + reason;
    }

    public static String selfBackfillDone(int moved) {
        return "自述归位完成：" + moved + " 条从长期记忆挪到自述（store=self）";
    }

    public static String selfBackfillFailed(String reason) {
        return "自述归位失败（下次启动重试）: " + reason;
    }

    public static String noEmbeddingGap() {
        return "记忆向量无缺口，无需回填";
    }

    public static String embeddingMissing(int missing) {
        return "发现 " + missing + " 条记忆缺向量，开始后台补算";
    }

    public static String embeddingBatchFailed(String reason) {
        return "补向量失败（本批中止，下次启动再试）: " + reason;
    }

    public static String embeddingDone(int done, int failed, int remaining) {
        return "向量回填结束：成功 " + done + " 条，失败 " + failed
                + "，剩余 " + remaining + " 条";
    }

    public static String embeddingError(String reason) {
        return "向量回填异常（下次启动重试）: " + reason;
    }

    public static String sessionBoundariesFixed(int moved, CharSequence boundaries) {
        return "修正被拆散的一问一答边界 " + moved + " 处 → " + boundaries;
    }

    public static String sessionBoundaryCheckFailed(String reason) {
        return "会话边界自检失败: " + reason;
    }

    public static String fakeThinkingCleaned(int fixed) {
        return "清理伪造的思考区块 " + fixed + " 处";
    }

    public static String fakeThinkingCleanFailed(String reason) {
        return "清理伪造思考区块失败: " + reason;
    }
}