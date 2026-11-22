package com.linyuan.app.data;

/** 记忆打分：列表展示分（带使用次数加成）与检索相关分（带向量相似度）。纯算术，便于单测。 */
public final class MemoryScoring {

    private MemoryScoring() { }

    public static double displayScore(double importance, long lastUsedAt, long createdAt, int useCount,
                                      double decaySetting, double weightImportanceSetting,
                                      double weightTimeSetting, long now) {
        long ageDays = (now - (lastUsedAt > 0 ? lastUsedAt : createdAt)) / 86400000L;
        double decay = decaySetting > 0 ? decaySetting : 0.95;
        double timeScore = Math.pow(decay, Math.max(0, ageDays)) * 10;
        double useBonus = Math.min(10, Math.log10(useCount + 1) * 5);
        double wImp = weightImportanceSetting > 0 ? weightImportanceSetting : 0.3;
        double wTime = weightTimeSetting > 0 ? weightTimeSetting : 0.2;
        double total = wImp + wTime + 0.25;
        return (importance * wImp + timeScore * wTime + useBonus * 0.25) / total;
    }

    public static double relevanceScore(double importance, double vecScore, long lastUsedAt, long createdAt,
                                        double decay, double weightImportance, double weightVector,
                                        double weightTime, long now) {
        long ageDays = (now - (lastUsedAt > 0 ? lastUsedAt : createdAt)) / 86400000L;
        double timeScore = Math.pow(decay, ageDays);
        return importance * weightImportance + vecScore * weightVector + timeScore * weightTime;
    }
}
