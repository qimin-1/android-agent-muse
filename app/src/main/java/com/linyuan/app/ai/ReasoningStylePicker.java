package com.linyuan.app.ai;

import org.json.JSONObject;

/** 思考风格选择：缓存 → 阶梯回退 → 写入请求体（V3-020 从 ReasoningNegotiator 外提）。 */
final class ReasoningStylePicker {

    private ReasoningStylePicker() { }

    static ReasoningNegotiator.Applied apply(JSONObject body, String baseUrl, String model,
                                             int level, int attempt) throws Exception {
        int lv = ReasoningNegotiator.clampLevel(level);
        if (lv < ReasoningNegotiator.LEVEL_LOW) {
            return null;
        }

        ReasoningNegotiator.Style style;
        int valueIndex = 0;

        if (attempt <= 0) {
            ReasoningStyleCache.Entry cached = ReasoningStyleCache.get(baseUrl, model);
            if (cached != null && !cached.isFailure()) {
                style = cached.style;
                valueIndex = cached.valueIndex;
            } else {
                style = ReasoningNegotiator.CANDIDATES[0];
            }
        } else {

            ReasoningStyleCache.Entry cached = ReasoningStyleCache.get(baseUrl, model);
            int baseStyle = 0;
            int baseValue = 0;
            if (cached != null && !cached.isFailure()) {
                baseStyle = ReasoningStyleCache.indexOf(cached.style);
                baseValue = cached.valueIndex;
            }
            int flat = baseStyle + baseValue * ReasoningNegotiator.CANDIDATES.length + attempt;
            int flatMax = ReasoningNegotiator.CANDIDATES.length
                    * Math.max(1, ReasoningNegotiator.ladderDepth(lv));
            if (flat >= flatMax) {
                return null;
            }
            style = ReasoningNegotiator.CANDIDATES[flat % ReasoningNegotiator.CANDIDATES.length];
            valueIndex = flat / ReasoningNegotiator.CANDIDATES.length;
        }

        style.apply(body, lv, valueIndex);
        return new ReasoningNegotiator.Applied(style, valueIndex);
    }
}